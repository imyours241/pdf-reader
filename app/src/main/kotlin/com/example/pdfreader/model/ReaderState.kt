package com.example.pdfreader.model

enum class PlaybackState {
    IDLE,
    PDF_LOADED,
    PLAYING,
    PAUSED
}

data class ReaderUiState(
    val playbackState: PlaybackState = PlaybackState.IDLE,
    val pdfFileName: String? = null,
    val currentSentenceIndex: Int = 0,
    val totalSentences: Int = 0,
    val currentEnglishText: String = "",
    val currentKoreanText: String = "",
    val isModelDownloading: Boolean = false,
    val modelDownloadMessage: String = "",
    val errorMessage: String? = null
)
