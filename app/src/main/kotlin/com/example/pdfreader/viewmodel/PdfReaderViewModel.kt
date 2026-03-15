package com.example.pdfreader.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pdfreader.model.PlaybackState
import com.example.pdfreader.model.ReaderUiState
import com.example.pdfreader.service.ModelDownloadStatus
import com.example.pdfreader.service.PdfTextExtractor
import com.example.pdfreader.service.TranslationService
import com.example.pdfreader.service.TtsService
import com.example.pdfreader.util.SentenceSplitter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class PdfReaderViewModel(application: Application) : AndroidViewModel(application) {

    private val pdfExtractor = PdfTextExtractor(application)
    private val translationService = TranslationService()
    private val ttsService = TtsService(application)

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var sentences: List<String> = emptyList()
    private val translationCache = mutableMapOf<Int, String>()
    private var playbackJob: Job? = null

    @Volatile
    private var shouldContinue = false

    init {
        viewModelScope.launch {
            ttsService.initialize()
        }
    }

    fun onPdfSelected(uri: Uri, fileName: String?) {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(errorMessage = null) }

                val rawText = withContext(Dispatchers.IO) {
                    pdfExtractor.extractText(uri)
                }
                val parsed = withContext(Dispatchers.Default) {
                    SentenceSplitter.split(rawText)
                }

                if (parsed.isEmpty()) {
                    _uiState.update { it.copy(errorMessage = "PDF에서 텍스트를 추출할 수 없습니다.") }
                    return@launch
                }

                sentences = parsed
                translationCache.clear()

                _uiState.update {
                    it.copy(
                        playbackState = PlaybackState.PDF_LOADED,
                        pdfFileName = fileName ?: "선택된 파일",
                        totalSentences = parsed.size,
                        currentSentenceIndex = 0,
                        currentEnglishText = "",
                        currentKoreanText = "",
                        isModelDownloading = true,
                        modelDownloadMessage = "번역 모델 준비 중..."
                    )
                }

                translationService.ensureModelDownloaded().collect { status ->
                    when (status) {
                        is ModelDownloadStatus.Ready -> {
                            _uiState.update {
                                it.copy(isModelDownloading = false, modelDownloadMessage = "")
                            }
                        }
                        is ModelDownloadStatus.Failed -> {
                            _uiState.update {
                                it.copy(
                                    isModelDownloading = false,
                                    modelDownloadMessage = "",
                                    errorMessage = "번역 모델 다운로드 실패: ${status.error}"
                                )
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "PDF 읽기 실패: ${e.message}") }
            }
        }
    }

    fun onStartPressed() {
        shouldContinue = true
        _uiState.update { it.copy(playbackState = PlaybackState.PLAYING) }
        startPlaybackFrom(_uiState.value.currentSentenceIndex)
    }

    fun onPausePressed() {
        shouldContinue = false
        ttsService.stopImmediate()
        _uiState.update { it.copy(playbackState = PlaybackState.PAUSED) }
    }

    fun onResumePressed() {
        shouldContinue = true
        _uiState.update { it.copy(playbackState = PlaybackState.PLAYING) }
        startPlaybackFrom(_uiState.value.currentSentenceIndex)
    }

    fun onEndPressed() {
        shouldContinue = false
        playbackJob?.cancel()
        ttsService.stopImmediate()
        sentences = emptyList()
        translationCache.clear()
        _uiState.update { ReaderUiState() }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun startPlaybackFrom(startIndex: Int) {
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            for (i in startIndex until sentences.size) {
                if (!shouldContinue) {
                    _uiState.update { it.copy(currentSentenceIndex = i) }
                    break
                }

                val englishSentence = sentences[i]

                val koreanSentence = translationCache.getOrPut(i) {
                    try {
                        translationService.translate(englishSentence)
                    } catch (e: Exception) {
                        englishSentence
                    }
                }

                _uiState.update {
                    it.copy(
                        currentSentenceIndex = i,
                        currentEnglishText = englishSentence,
                        currentKoreanText = koreanSentence
                    )
                }

                ttsService.speakAndAwait(englishSentence, Locale.US)

                if (!shouldContinue) {
                    _uiState.update { it.copy(currentSentenceIndex = i) }
                    break
                }

                ttsService.speakAndAwait(koreanSentence, Locale("ko", "KR"))
            }

            if (shouldContinue) {
                _uiState.update {
                    it.copy(
                        playbackState = PlaybackState.PDF_LOADED,
                        currentSentenceIndex = 0,
                        currentEnglishText = "",
                        currentKoreanText = ""
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        translationService.close()
        ttsService.shutdown()
    }
}
