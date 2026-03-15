package com.example.pdfreader.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

class TtsService(private val context: Context) {

    private var ttsEn: TextToSpeech? = null
    private var ttsKo: TextToSpeech? = null

    private val utteranceChannel = Channel<String>(Channel.UNLIMITED)

    @Volatile
    private var currentUtteranceId: String? = null

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String) {}
        override fun onDone(utteranceId: String) {
            utteranceChannel.trySend(utteranceId)
        }
        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String) {
            utteranceChannel.trySend(utteranceId)
        }
        override fun onError(utteranceId: String, errorCode: Int) {
            utteranceChannel.trySend(utteranceId)
        }
    }

    suspend fun initialize(): Boolean = suspendCancellableCoroutine { continuation ->
        var readyCount = 0
        var hasResumed = false

        fun checkReady() {
            readyCount++
            if (readyCount == 2 && !hasResumed) {
                hasResumed = true
                continuation.resume(ttsEn != null && ttsKo != null)
            }
        }

        ttsEn = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsEn?.language = Locale.US
                ttsEn?.setOnUtteranceProgressListener(utteranceListener)
            } else {
                ttsEn = null
            }
            checkReady()
        }

        ttsKo = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsKo?.language = Locale("ko", "KR")
                ttsKo?.setOnUtteranceProgressListener(utteranceListener)
            } else {
                ttsKo = null
            }
            checkReady()
        }
    }

    suspend fun speakAndAwait(text: String, locale: Locale) {
        val engine = (if (locale == Locale.US) ttsEn else ttsKo) ?: return
        val utteranceId = UUID.randomUUID().toString()
        currentUtteranceId = utteranceId

        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)

        for (completedId in utteranceChannel) {
            if (completedId == utteranceId) break
        }
        currentUtteranceId = null
    }

    // 즉시 TTS를 멈추고 speakAndAwait 코루틴도 즉시 해제
    fun stopImmediate() {
        val id = currentUtteranceId
        ttsEn?.stop()
        ttsKo?.stop()
        // onDone()이 호출되지 않으므로 수동으로 채널에 신호 전송
        if (id != null) {
            utteranceChannel.trySend(id)
        }
    }

    fun shutdown() {
        ttsEn?.shutdown()
        ttsEn = null
        ttsKo?.shutdown()
        ttsKo = null
        utteranceChannel.close()
    }
}
