package com.example.pdfreader.service

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class ModelDownloadStatus {
    object Ready : ModelDownloadStatus()
    data class Failed(val error: String?) : ModelDownloadStatus()
}

class TranslationService {

    private val options = TranslatorOptions.Builder()
        .setSourceLanguage(TranslateLanguage.ENGLISH)
        .setTargetLanguage(TranslateLanguage.KOREAN)
        .build()

    private val translator = Translation.getClient(options)

    fun ensureModelDownloaded(): Flow<ModelDownloadStatus> = callbackFlow {
        val conditions = DownloadConditions.Builder().build()

        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                trySend(ModelDownloadStatus.Ready)
                close()
            }
            .addOnFailureListener { e ->
                trySend(ModelDownloadStatus.Failed(e.message))
                close()
            }

        awaitClose()
    }

    suspend fun translate(englishText: String): String {
        return suspendCancellableCoroutine { continuation ->
            translator.translate(englishText)
                .addOnSuccessListener { result ->
                    continuation.resume(result)
                }
                .addOnFailureListener { e ->
                    continuation.resumeWithException(e)
                }
        }
    }

    fun close() {
        translator.close()
    }
}
