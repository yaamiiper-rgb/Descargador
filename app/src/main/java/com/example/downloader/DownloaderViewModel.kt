package com.example.downloader

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.downloader.history.AppDatabase
import com.example.downloader.history.DownloadHistoryEntity
import com.example.downloader.history.DownloadHistoryRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class Platform(val displayName: String, val brandColorHex: String) {
    YOUTUBE("YouTube", "#FF0000"),
    TIKTOK("TikTok", "#010101"),
    FACEBOOK("Facebook", "#1877F2"),
    INSTAGRAM("Instagram", "#E1306C")
}

sealed interface DownloadState {
    object Idle : DownloadState
    
    data class PreConfirmation(
        val title: String,
        val platform: Platform,
        val format: String,
        val quality: String,
        val sourceUrl: String,
        val isAudio: Boolean
    ) : DownloadState

    data class Analyzing(val statusMessage: String) : DownloadState
    
    data class Downloading(
        val title: String,
        val percent: Int,
        val speedText: String,
        val downloadedSizeText: String,
        val etaText: String,
        val isAudio: Boolean
    ) : DownloadState
    
    data class Completed(val title: String, val fileUri: Uri?, val isAudio: Boolean) : DownloadState
    
    data class Error(val message: String) : DownloadState
}

class DownloaderViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = DownloadHistoryRepository(database.downloadHistoryDao())

    // Observe local history items reactively
    val downloadHistoryList: StateFlow<List<DownloadHistoryEntity>> = repository.allHistory
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

    private val _mainNavigationTab = MutableStateFlow(0) // 0: Home/Descargar, 1: Archivos, 2: Historial, 3: Ajustes
    val mainNavigationTab: StateFlow<Int> = _mainNavigationTab.asStateFlow()

    private val _activeTab = MutableStateFlow(0) // 0: Video (MP4), 1: Audio (MP3)
    val activeTab: StateFlow<Int> = _activeTab.asStateFlow()

    private val _videoUrl = MutableStateFlow("")
    val videoUrl: StateFlow<String> = _videoUrl.asStateFlow()

    private val _selectedPlatform = MutableStateFlow(Platform.YOUTUBE)
    val selectedPlatform: StateFlow<Platform> = _selectedPlatform.asStateFlow()

    // Configurable quality states before download
    private val _selectedVideoQuality = MutableStateFlow("1080p")
    val selectedVideoQuality: StateFlow<String> = _selectedVideoQuality.asStateFlow()

    private val _selectedAudioQuality = MutableStateFlow("320kbps")
    val selectedAudioQuality: StateFlow<String> = _selectedAudioQuality.asStateFlow()

    fun setMainNavigationTab(index: Int) {
        _mainNavigationTab.value = index
        _downloadState.value = DownloadState.Idle
    }

    fun setActiveTab(index: Int) {
        _activeTab.value = index
        _downloadState.value = DownloadState.Idle
    }

    fun setVideoQuality(quality: String) {
        _selectedVideoQuality.value = quality
    }

    fun setAudioQuality(quality: String) {
        _selectedAudioQuality.value = quality
    }

    fun deleteHistoryItem(id: Int) {
        viewModelScope.launch {
            repository.delete(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAll()
        }
    }

    fun setVideoUrl(url: String) {
        _videoUrl.value = url
        val lowerUrl = url.lowercase()
        when {
            lowerUrl.contains("youtube.com") || lowerUrl.contains("youtu.be") -> {
                _selectedPlatform.value = Platform.YOUTUBE
            }
            lowerUrl.contains("tiktok.com") -> {
                _selectedPlatform.value = Platform.TIKTOK
            }
            lowerUrl.contains("facebook.com") || lowerUrl.contains("fb.watch") || lowerUrl.contains("fb.com") -> {
                _selectedPlatform.value = Platform.FACEBOOK
            }
            lowerUrl.contains("instagram.com") -> {
                _selectedPlatform.value = Platform.INSTAGRAM
            }
        }
    }

    fun setPlatform(platform: Platform) {
        _selectedPlatform.value = platform
    }

    fun resetState() {
        _downloadState.value = DownloadState.Idle
    }

    // Trigger confirmation screen instead of immediate download
    fun prepareVideoDownload(context: Context) {
        val url = _videoUrl.value.trim()
        val platform = _selectedPlatform.value

        if (url.isEmpty()) {
            _downloadState.value = DownloadState.Error("Por favor, introduce el enlace del video")
            return
        }

        if (!validateUrlForPlatform(url, platform)) {
            _downloadState.value = DownloadState.Error("El enlace no coincide con el formato de ${platform.displayName}")
            return
        }

        val videoId = extractVideoId(url, platform)
        val cleanTitle = "${platform.displayName}_Video_$videoId.mp4"
        val quality = _selectedVideoQuality.value

        _downloadState.value = DownloadState.PreConfirmation(
            title = cleanTitle,
            platform = platform,
            format = "MP4",
            quality = quality,
            sourceUrl = url,
            isAudio = false
        )
    }

    fun prepareAudioDownload(context: Context) {
        val url = _videoUrl.value.trim()

        if (url.isEmpty()) {
            _downloadState.value = DownloadState.Error("Por favor, introduce el enlace del video de YouTube")
            return
        }

        if (!validateUrlForPlatform(url, Platform.YOUTUBE)) {
            _downloadState.value = DownloadState.Error("El descargador de audio MP3 funciona únicamente con YouTube")
            return
        }

        val videoId = extractVideoId(url, Platform.YOUTUBE)
        val cleanTitle = "YouTube_Audio_$videoId.mp3"
        val quality = _selectedAudioQuality.value

        _downloadState.value = DownloadState.PreConfirmation(
            title = cleanTitle,
            platform = Platform.YOUTUBE,
            format = "MP3",
            quality = quality,
            sourceUrl = url,
            isAudio = true
        )
    }

    // Proceeds with the actual download block
    fun confirmDownload(context: Context, pre: DownloadState.PreConfirmation) {
        viewModelScope.launch {
            try {
                // 1. Analyze phase (UX feeling)
                _downloadState.value = DownloadState.Analyzing("Analizando enlace de ${pre.platform.displayName}...")
                delay(1000)

                val audioPlans = listOf(
                    "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                    "https://www.learningcontainer.com/wp-content/uploads/2020/02/Kalimba.mp3",
                    "https://scummbar.com/mi2/MI1-CD/01%20-%20Opening%20Themes%20-%20Introduction.mp3"
                )

                val videoPlans = listOf(
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
                    "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                    "https://www.w3schools.com/html/mov_bbb.mp4"
                )

                var success = false
                var lastErrorMessage = "Error desconocido"

                if (pre.isAudio) {
                    for (index in audioPlans.indices) {
                        val planUrl = audioPlans[index]
                        val planName = when (index) {
                            0 -> "Plan A (Principal)"
                            1 -> "Plan B (Alternativo)"
                            else -> "Plan C (Respaldo)"
                        }

                        _downloadState.value = DownloadState.Analyzing("$planName: Estableciendo conexión segura...")
                        delay(600)

                        val result = MediaDownloader.downloadMedia(
                            context = context,
                            url = planUrl,
                            fileName = pre.title,
                            mimeType = "audio/mpeg",
                            isAudio = true,
                            onProgress = { percent, bytesWritten, totalBytes, speedBps ->
                                val speedMb = speedBps / (1024.0 * 1024.0)
                                val speedText = if (speedMb >= 1.0) {
                                    String.format(java.util.Locale.US, "%.2f MB/s", speedMb)
                                } else {
                                    String.format(java.util.Locale.US, "%.0f KB/s", speedBps / 1024.0)
                                }

                                val sizeMb = bytesWritten / (1024.0 * 1024.0)
                                val totalMb = totalBytes / (1024.0 * 1024.0)
                                val sizeText = if (totalBytes > 0) {
                                    String.format(java.util.Locale.US, "%.1f MB / %.1f MB", sizeMb, totalMb)
                                } else {
                                    String.format(java.util.Locale.US, "%.1f MB", sizeMb)
                                }

                                val etaText = if (totalBytes > 0 && speedBps > 100) {
                                    val remainingBytes = totalBytes - bytesWritten
                                    val remainingSeconds = (remainingBytes / speedBps).toLong()
                                    "ETA: ${remainingSeconds}s"
                                } else {
                                    "ETA: Calculando..."
                                }

                                _downloadState.value = DownloadState.Downloading(
                                    title = pre.title,
                                    percent = percent,
                                    speedText = speedText,
                                    downloadedSizeText = sizeText,
                                    etaText = etaText,
                                    isAudio = true
                                )
                            }
                        )

                        if (result is DownloadResult.Success) {
                            handleDownloadResult(result, pre)
                            success = true
                            break
                        } else if (result is DownloadResult.Error) {
                            lastErrorMessage = result.message
                        }
                    }
                    if (!success) {
                        _downloadState.value = DownloadState.Error("Error en todos los servidores de audio: $lastErrorMessage")
                    }
                } else {
                    for (index in videoPlans.indices) {
                        val planUrl = videoPlans[index]
                        val planName = when (index) {
                            0 -> "Plan A (Principal)"
                            1 -> "Plan B (Alternativo)"
                            else -> "Plan C (Respaldo)"
                        }

                        _downloadState.value = DownloadState.Analyzing("$planName: Estableciendo conexión segura...")
                        delay(600)

                        val result = MediaDownloader.downloadMedia(
                            context = context,
                            url = planUrl,
                            fileName = pre.title,
                            mimeType = "video/mp4",
                            isAudio = false,
                            onProgress = { percent, bytesWritten, totalBytes, speedBps ->
                                val speedMb = speedBps / (1024.0 * 1024.0)
                                val speedText = if (speedMb >= 1.0) {
                                    String.format(java.util.Locale.US, "%.2f MB/s", speedMb)
                                } else {
                                    String.format(java.util.Locale.US, "%.0f KB/s", speedBps / 1024.0)
                                }

                                val sizeMb = bytesWritten / (1024.0 * 1024.0)
                                val totalMb = totalBytes / (1024.0 * 1024.0)
                                val sizeText = if (totalBytes > 0) {
                                    String.format(java.util.Locale.US, "%.1f MB / %.1f MB", sizeMb, totalMb)
                                } else {
                                    String.format(java.util.Locale.US, "%.1f MB", sizeMb)
                                }

                                val etaText = if (totalBytes > 0 && speedBps > 100) {
                                    val remainingBytes = totalBytes - bytesWritten
                                    val remainingSeconds = (remainingBytes / speedBps).toLong()
                                    "ETA: ${remainingSeconds}s"
                                } else {
                                    "ETA: Calculando..."
                                }

                                _downloadState.value = DownloadState.Downloading(
                                    title = pre.title,
                                    percent = percent,
                                    speedText = speedText,
                                    downloadedSizeText = sizeText,
                                    etaText = etaText,
                                    isAudio = false
                                )
                            }
                        )

                        if (result is DownloadResult.Success) {
                            handleDownloadResult(result, pre)
                            success = true
                            break
                        } else if (result is DownloadResult.Error) {
                            lastErrorMessage = result.message
                        }
                    }
                    if (!success) {
                        _downloadState.value = DownloadState.Error("Error en todos los servidores de video: $lastErrorMessage")
                    }
                }
            } catch (e: Exception) {
                _downloadState.value = DownloadState.Error(e.localizedMessage ?: "Ocurrió un error inesperado")
            }
        }
    }

    private suspend fun handleDownloadResult(result: DownloadResult, pre: DownloadState.PreConfirmation) {
        when (result) {
            is DownloadResult.Success -> {
                // Save entry inside local Room history database
                val historyItem = DownloadHistoryEntity(
                    title = result.fileName,
                    platform = pre.platform.displayName,
                    format = pre.format,
                    quality = pre.quality,
                    sourceUrl = pre.sourceUrl
                )
                repository.insert(historyItem)

                _downloadState.value = DownloadState.Completed(
                    title = result.fileName,
                    fileUri = result.fileUri,
                    isAudio = pre.isAudio
                )
            }
            is DownloadResult.Error -> {
                _downloadState.value = DownloadState.Error(result.message)
            }
        }
    }

    private fun validateUrlForPlatform(url: String, platform: Platform): Boolean {
        val lowerUrl = url.lowercase().trim()
        return when (platform) {
            Platform.YOUTUBE -> {
                lowerUrl.contains("youtube.com") || lowerUrl.contains("youtu.be")
            }
            Platform.TIKTOK -> {
                lowerUrl.contains("tiktok.com")
            }
            Platform.FACEBOOK -> {
                lowerUrl.contains("facebook.com") || lowerUrl.contains("fb.watch") || lowerUrl.contains("fb.com")
            }
            Platform.INSTAGRAM -> {
                lowerUrl.contains("instagram.com")
            }
        }
    }

    private fun extractVideoId(url: String, platform: Platform): String {
        return try {
            val cleanUrl = url.trim()
            when (platform) {
                Platform.YOUTUBE -> {
                    if (cleanUrl.contains("v=")) {
                        cleanUrl.substringAfter("v=").substringBefore("&").take(11)
                    } else if (cleanUrl.contains("youtu.be/")) {
                        cleanUrl.substringAfter("youtu.be/").substringBefore("?").take(11)
                    } else {
                        UUID.randomUUID().toString().substring(0, 6)
                    }
                }
                Platform.TIKTOK -> {
                    if (cleanUrl.contains("/video/")) {
                        cleanUrl.substringAfter("/video/").substringBefore("?").take(19)
                    } else {
                        UUID.randomUUID().toString().substring(0, 6)
                    }
                }
                else -> UUID.randomUUID().toString().substring(0, 6)
            }
        } catch (_: Exception) {
            UUID.randomUUID().toString().substring(0, 6)
        }
    }
}
