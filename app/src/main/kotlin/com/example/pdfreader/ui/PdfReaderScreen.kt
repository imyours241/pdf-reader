package com.example.pdfreader.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pdfreader.model.PlaybackState
import com.example.pdfreader.viewmodel.PdfReaderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    viewModel: PdfReaderViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            val fileName = it.lastPathSegment?.substringAfterLast("/")
            viewModel.onPdfSelected(it, fileName)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.dismissError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PDF 리더") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // PDF 선택 버튼
            Button(
                onClick = {
                    if (uiState.playbackState == PlaybackState.IDLE ||
                        uiState.playbackState == PlaybackState.PDF_LOADED
                    ) {
                        pdfPickerLauncher.launch(arrayOf("application/pdf"))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = uiState.playbackState == PlaybackState.IDLE ||
                        uiState.playbackState == PlaybackState.PDF_LOADED
            ) {
                Text(
                    text = if (uiState.pdfFileName != null) "📄 ${uiState.pdfFileName}" else "PDF 파일 선택",
                    maxLines = 1
                )
            }

            // 모델 다운로드 표시
            AnimatedVisibility(visible = uiState.isModelDownloading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(
                        text = uiState.modelDownloadMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            // 진행률 표시
            AnimatedVisibility(visible = uiState.totalSentences > 0) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "진행",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${uiState.currentSentenceIndex + 1} / ${uiState.totalSentences}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = {
                            if (uiState.totalSentences > 0)
                                (uiState.currentSentenceIndex + 1).toFloat() / uiState.totalSentences
                            else 0f
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 현재 문장 표시 카드
            AnimatedVisibility(
                visible = uiState.currentEnglishText.isNotEmpty() ||
                        uiState.playbackState == PlaybackState.PLAYING ||
                        uiState.playbackState == PlaybackState.PAUSED
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 영어 원문
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "English",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = uiState.currentEnglishText.ifEmpty { "..." },
                                style = MaterialTheme.typography.bodyLarge,
                                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight
                            )
                        }

                        // 구분선
                        androidx.compose.material3.HorizontalDivider()

                        // 한국어 번역
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "한국어",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = uiState.currentKoreanText.ifEmpty { "..." },
                                style = MaterialTheme.typography.bodyLarge,
                                fontStyle = FontStyle.Italic
                            )
                        }
                    }
                }
            }

            // 빈 상태 안내
            AnimatedVisibility(
                visible = uiState.playbackState == PlaybackState.IDLE
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "PDF 파일을 선택하면\n영어 문장을 한 문장씩 읽어드립니다.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // 컨트롤 버튼 영역
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                // 시작 버튼 (IDLE, PDF_LOADED 상태)
                AnimatedVisibility(
                    visible = uiState.playbackState == PlaybackState.IDLE ||
                            uiState.playbackState == PlaybackState.PDF_LOADED
                ) {
                    Button(
                        onClick = { viewModel.onStartPressed() },
                        enabled = uiState.playbackState == PlaybackState.PDF_LOADED &&
                                !uiState.isModelDownloading,
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text("시작", modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }

                // 중지 버튼 (PLAYING 상태)
                AnimatedVisibility(
                    visible = uiState.playbackState == PlaybackState.PLAYING
                ) {
                    Button(
                        onClick = { viewModel.onPausePressed() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text("중지", modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }

                // 재시작 버튼 (PAUSED 상태)
                AnimatedVisibility(
                    visible = uiState.playbackState == PlaybackState.PAUSED
                ) {
                    Button(
                        onClick = { viewModel.onResumePressed() },
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text("재시작", modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }

                // 종료 버튼 (PLAYING, PAUSED 상태)
                AnimatedVisibility(
                    visible = uiState.playbackState == PlaybackState.PLAYING ||
                            uiState.playbackState == PlaybackState.PAUSED
                ) {
                    OutlinedButton(
                        onClick = { viewModel.onEndPressed() },
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text("종료", modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
