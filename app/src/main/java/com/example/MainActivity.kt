package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.downloader.DownloadState
import com.example.downloader.DownloaderViewModel
import com.example.downloader.Platform
import com.example.downloader.history.DownloadHistoryEntity
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val viewModel: DownloaderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val currentTab by viewModel.mainNavigationTab.collectAsState()

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        SleekBottomNavigation(
                            selectedTab = currentTab,
                            onTabSelected = { viewModel.setMainNavigationTab(it) }
                        )
                    }
                ) { innerPadding ->
                    MainScreen(
                        viewModel = viewModel,
                        currentTab = currentTab,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun MainScreen(
    viewModel: DownloaderViewModel,
    currentTab: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SleekBg)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Sleek Interface Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "MediaFlow",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = SleekTextPrimary,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "HUB DE DESCARGAS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SleekTextSecondary,
                    letterSpacing = 1.5.sp
                )
            }

            // Person icon representing dynamic theme avatar state
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SleekActivePillBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "👤",
                    color = SleekDarkPurpleText,
                    fontSize = 18.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Multi-view navigation switchboard safely transitioning
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = {
                fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
            },
            label = "ScreenSwitchAnimation",
            modifier = Modifier.weight(1f)
        ) { index ->
            when (index) {
                0 -> DownloaderHubTab(viewModel = viewModel)
                1 -> SleekFilesView(viewModel = viewModel)
                2 -> SleekHistoryView(viewModel = viewModel)
                3 -> SleekSettingsView()
                else -> DownloaderHubTab(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun DownloaderHubTab(viewModel: DownloaderViewModel) {
    val downloadState by viewModel.downloadState.collectAsState()
    val activeTab by viewModel.activeTab.collectAsState()
    val videoUrl by viewModel.videoUrl.collectAsState()
    val selectedPlatform by viewModel.selectedPlatform.collectAsState()

    val selectedVideoQuality by viewModel.selectedVideoQuality.collectAsState()
    val selectedAudioQuality by viewModel.selectedAudioQuality.collectAsState()

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    AnimatedContent(
        targetState = downloadState,
        transitionSpec = {
            fadeIn(animationSpec = tween(250)) togetherWith fadeOut(animationSpec = tween(250))
        },
        label = "DownloadStateAnimation",
        modifier = Modifier.fillMaxSize()
    ) { state ->
        when (state) {
            is DownloadState.Idle -> {
                SleekInputFormView(
                    activeTab = activeTab,
                    videoUrl = videoUrl,
                    selectedPlatform = selectedPlatform,
                    selectedVideoQuality = selectedVideoQuality,
                    selectedAudioQuality = selectedAudioQuality,
                    onTabSelected = { viewModel.setActiveTab(it) },
                    onUrlChanged = { viewModel.setVideoUrl(it) },
                    onPlatformSelected = { viewModel.setPlatform(it) },
                    onVideoQualitySelected = { viewModel.setVideoQuality(it) },
                    onAudioQualitySelected = { viewModel.setAudioQuality(it) },
                    onPasteClick = {
                        val text = clipboardManager.getText()?.text ?: ""
                        if (text.isNotEmpty()) {
                            viewModel.setVideoUrl(text)
                        }
                    },
                    onDownloadClick = {
                        if (activeTab == 0) {
                            viewModel.prepareVideoDownload(context)
                        } else {
                            viewModel.prepareAudioDownload(context)
                        }
                    }
                )
            }
            is DownloadState.PreConfirmation -> {
                SleekConfirmationView(
                    preState = state,
                    onConfirmClick = {
                        viewModel.confirmDownload(context, state)
                    },
                    onCancelClick = {
                        viewModel.resetState()
                    }
                )
            }
            is DownloadState.Analyzing -> {
                SleekProgressView(
                    statusMessage = state.statusMessage,
                    percent = null,
                    speedText = "",
                    sizeText = "",
                    etaText = "",
                    isAudio = activeTab == 1,
                    onCancelClick = { viewModel.resetState() }
                )
            }
            is DownloadState.Downloading -> {
                SleekProgressView(
                    statusMessage = "Descargando flujos...",
                    percent = state.percent,
                    speedText = state.speedText,
                    sizeText = state.downloadedSizeText,
                    etaText = state.etaText,
                    isAudio = state.isAudio,
                    onCancelClick = { viewModel.resetState() }
                )
            }
            is DownloadState.Completed -> {
                SleekCompletedView(
                    title = state.title,
                    fileUri = state.fileUri,
                    isAudio = state.isAudio,
                    onBackClick = { viewModel.resetState() }
                )
            }
            is DownloadState.Error -> {
                SleekErrorView(
                    errorMessage = state.message,
                    onBackClick = { viewModel.resetState() }
                )
            }
        }
    }
}

@Composable
fun SleekInputFormView(
    activeTab: Int,
    videoUrl: String,
    selectedPlatform: Platform,
    selectedVideoQuality: String,
    selectedAudioQuality: String,
    onTabSelected: (Int) -> Unit,
    onUrlChanged: (String) -> Unit,
    onPlatformSelected: (Platform) -> Unit,
    onVideoQualitySelected: (String) -> Unit,
    onAudioQualitySelected: (String) -> Unit,
    onPasteClick: () -> Unit,
    onDownloadClick: () -> Unit
) {
    val videoQualities = listOf("1080p", "720p", "480p", "360p")
    val audioQualities = listOf("320kbps", "256kbps", "192kbps", "128kbps")

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Tab row switcher (Media - MP3 tabs)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SleekTabTrackBg)
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (activeTab == 0) MaterialTheme.colorScheme.background else Color.Transparent)
                        .clickable { onTabSelected(0) }
                        .padding(vertical = 10.dp)
                        .testTag("tab_video"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Descargador Video",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (activeTab == 0) SleekTextPrimary else SleekTextSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (activeTab == 1) MaterialTheme.colorScheme.background else Color.Transparent)
                        .clickable { onTabSelected(1) }
                        .padding(vertical = 10.dp)
                        .testTag("tab_audio"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Converter MP3",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (activeTab == 1) SleekTextPrimary else SleekTextSecondary
                    )
                }
            }
        }

        // Card containing form data
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SleekPurpleLightBg),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, SleekLightGreyBorder.copy(alpha = 0.3f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    if (activeTab == 0) {
                        Text(
                            text = "Selecciona Plataforma",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SleekTextSecondary,
                            modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
                        )

                        // Platforms selection grid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Platform.values().forEach { platform ->
                                val isSelected = selectedPlatform == platform
                                val brandColor = when (platform) {
                                    Platform.YOUTUBE -> ColorYouTube
                                    Platform.TIKTOK -> ColorTikTok
                                    Platform.FACEBOOK -> ColorFacebook
                                    Platform.INSTAGRAM -> ColorInstagram
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .alpha(if (isSelected) 1.0f else 0.45f)
                                        .clickable { onPlatformSelected(platform) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (isSelected) brandColor.copy(alpha = 0.12f) else SleekBg)
                                            .border(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) brandColor else SleekLightGreyBorder.copy(alpha = 0.5f),
                                                shape = RoundedCornerShape(16.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val platformIcon = when (platform) {
                                            Platform.YOUTUBE -> "▶"
                                            Platform.TIKTOK -> "🎵"
                                            Platform.FACEBOOK -> "ⓕ"
                                            Platform.INSTAGRAM -> "📷"
                                        }
                                        Text(
                                            text = platformIcon,
                                            fontSize = 20.sp,
                                            color = if (isSelected) brandColor else SleekTextSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = platform.displayName,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SleekTextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        // YouTube audio extraction locked row representation
                        Text(
                            text = "Plataforma de Audio",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SleekTextSecondary,
                            modifier = Modifier.padding(bottom = 10.dp, start = 4.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(ColorYouTube.copy(alpha = 0.1f))
                                .border(1.dp, ColorYouTube.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "🔴 YouTube Extractions",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ColorYouTube
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "— Solo extracción MP3",
                                    fontSize = 11.sp,
                                    color = SleekTextSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Dynamic Quality Selector Row
                    Text(
                        text = "SELECCIONAR CALIDAD",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SleekPurplePrimary,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val currentQualities = if (activeTab == 0) videoQualities else audioQualities
                        val selectedQuality = if (activeTab == 0) selectedVideoQuality else selectedAudioQuality

                        currentQualities.forEach { quality ->
                            val isQualitySelected = selectedQuality == quality
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isQualitySelected) SleekPurplePrimary else Color.White)
                                    .border(
                                        width = 1.dp,
                                        color = if (isQualitySelected) SleekPurplePrimary else SleekLightGreyBorder,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        if (activeTab == 0) {
                                            onVideoQualitySelected(quality)
                                        } else {
                                            onAudioQualitySelected(quality)
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = quality,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isQualitySelected) Color.White else SleekTextPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "PEGAR ENLACE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SleekPurplePrimary,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
                    )

                    // Paste link text box with integrated clipboard action
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        OutlinedTextField(
                            value = videoUrl,
                            onValueChange = onUrlChanged,
                            placeholder = {
                                Text(
                                    text = if (activeTab == 0) {
                                        "https://www.${selectedPlatform.displayName.lowercase()}.com/..."
                                    } else {
                                        "https://www.youtube.com/watch?v=..."
                                    },
                                    fontSize = 13.sp,
                                    color = SleekTextSecondary.copy(alpha = 0.6f)
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = SleekTextPrimary,
                                unfocusedTextColor = SleekTextPrimary,
                                focusedBorderColor = SleekPurplePrimary,
                                unfocusedBorderColor = SleekLightGreyBorder,
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("url_text_field"),
                            singleLine = true
                        )

                        IconButton(
                            onClick = onPasteClick,
                            modifier = Modifier
                                .testTag("paste_button")
                                .padding(end = 8.dp)
                        ) {
                            Text(
                                text = "📋",
                                fontSize = 18.sp,
                                color = SleekPurplePrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Quality Status format badge indicator
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.5f))
                            .border(1.dp, SleekLightGreyBorder.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (activeTab == 0) "🎬" else "🎵",
                                fontSize = 16.sp,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text(
                                text = "Salida Programada",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = SleekTextSecondary
                            )
                        }
                        Text(
                            text = if (activeTab == 0) "MP4 (${selectedVideoQuality})" else "MP3 (${selectedAudioQuality})",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SleekPurplePrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Download initiation button
                    Button(
                        onClick = onDownloadClick,
                        colors = ButtonDefaults.buttonColors(containerColor = SleekPurplePrimary),
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("download_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "⇩",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Comenzar Descarga",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Active optimization speed information banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SleekActivePillBg),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(SleekAccentPurple),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⚡",
                            color = SleekDarkPurpleText,
                            fontSize = 20.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "Modo Turbo Activo",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SleekDarkPurpleText
                        )
                        Text(
                            text = "Descargas instantáneas multiproceso activadas",
                            fontSize = 11.sp,
                            color = SleekDarkPurpleText.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SleekConfirmationView(
    preState: DownloadState.PreConfirmation,
    onConfirmClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SleekPurpleLightBg),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, SleekLightGreyBorder.copy(alpha = 0.3f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("confirmation_view")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Confirmation Header Title
            Text(
                text = "Confirmación de Descarga",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = SleekTextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Verifica los detalles del archivo multimedia",
                fontSize = 12.sp,
                color = SleekTextSecondary,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            // Dynamic video player thumbnail mockup with modern brush styling
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                SleekPurplePrimary,
                                SleekAccentPurple,
                                ColorYouTube.copy(alpha = 0.75f)
                            )
                        )
                    )
                    .border(1.dp, SleekLightGreyBorder.copy(alpha = 0.3f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                // Background design stripes
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (preState.isAudio) "🎵" else "▶",
                            fontSize = 28.sp,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Miniatura del Video",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }

                // Small absolute overlay format badge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${preState.format} • ${preState.quality}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                // Platform watermark overlay badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when (preState.platform) {
                                Platform.YOUTUBE -> ColorYouTube
                                Platform.TIKTOK -> ColorTikTok
                                Platform.FACEBOOK -> ColorFacebook
                                Platform.INSTAGRAM -> ColorInstagram
                            }
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = preState.platform.displayName,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Metadata card section
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, SleekLightGreyBorder.copy(alpha = 0.15f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "NOMBRE DEL VIDEO:",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SleekPurplePrimary,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = preState.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SleekTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                    )

                    HorizontalDivider(color = SleekLightGreyBorder.copy(alpha = 0.2f), thickness = 1.dp)

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Formato", fontSize = 11.sp, color = SleekTextSecondary)
                            Text(preState.format, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SleekTextPrimary)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Calidad", fontSize = 11.sp, color = SleekTextSecondary)
                            Text(preState.quality, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SleekPurplePrimary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Tamaño Estimado", fontSize = 11.sp, color = SleekTextSecondary)
                            Text(
                                text = if (preState.isAudio) "~4.5 MB" else "~32.0 MB",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SleekTextPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Download triggers
            Button(
                onClick = onConfirmClick,
                colors = ButtonDefaults.buttonColors(containerColor = SleekPurplePrimary),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_download_button")
            ) {
                Text("Confirmar y Descargar", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onCancelClick,
                border = BorderStroke(1.dp, SleekLightGreyBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SleekTextSecondary),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("cancel_confirm_button")
            ) {
                Text("Editar Enlace / Volver", fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun SleekProgressView(
    statusMessage: String,
    percent: Int?,
    speedText: String,
    sizeText: String,
    etaText: String,
    isAudio: Boolean,
    onCancelClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SleekPurpleLightBg),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, SleekLightGreyBorder.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("progress_view")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(100.dp)
            ) {
                CircularProgressIndicator(
                    progress = { if (percent != null) percent / 100f else 0.2f },
                    modifier = Modifier.fillMaxSize(),
                    color = SleekPurplePrimary,
                    strokeWidth = 6.dp,
                    trackColor = SleekLightGreyBorder.copy(alpha = 0.4f),
                )
                Text(
                    text = if (percent != null) "$percent%" else "•••",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = SleekTextPrimary
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = statusMessage,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = SleekTextPrimary,
                textAlign = TextAlign.Center
            )

            if (percent != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("Tamaño", fontSize = 11.sp, color = SleekTextSecondary)
                        Text(sizeText, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SleekTextPrimary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Velocidad", fontSize = 11.sp, color = SleekTextSecondary)
                        Text(speedText, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SleekPurplePrimary)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Tiempo", fontSize = 11.sp, color = SleekTextSecondary)
                        Text(etaText, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SleekTextPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedButton(
                onClick = onCancelClick,
                border = BorderStroke(1.dp, SleekLightGreyBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SleekTextSecondary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("cancel_button")
            ) {
                Text("Cancelar Descarga", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SleekCompletedView(
    title: String,
    fileUri: Uri?,
    isAudio: Boolean,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current

    Card(
        colors = CardDefaults.cardColors(containerColor = SleekPurpleLightBg),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, SleekLightGreyBorder.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("completed_view")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(SuccessGreen.copy(alpha = 0.15f))
                    .border(1.dp, SuccessGreen, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("✓", color = SuccessGreen, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "¡Descarga Exitosa!",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = SuccessGreen
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = title,
                fontSize = 13.sp,
                color = SleekTextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (isAudio) "Guardado en Descargas/Music/" else "Guardado en Descargas/Movies/",
                fontSize = 11.sp,
                color = SleekTextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onBackClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SleekLightGreyBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("back_button")
                ) {
                    Text("Volver", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SleekTextPrimary)
                }

                Button(
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                val folderUri = if (isAudio) {
                                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
                                } else {
                                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                                }
                                setDataAndType(Uri.fromFile(folderUri), "*/*")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: java.lang.Exception) {
                            val genericIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                                type = "*/*"
                                addCategory(Intent.CATEGORY_OPENABLE)
                            }
                            val chooser = Intent.createChooser(genericIntent, "Ver Archivos").apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(chooser)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SleekPurplePrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("open_files_button")
                ) {
                    Text("Ver Archivo", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun SleekErrorView(
    errorMessage: String,
    onBackClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SleekPurpleLightBg),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("error_view")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(ErrorRed.copy(alpha = 0.15f))
                    .border(1.dp, ErrorRed, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("⚠️", fontSize = 28.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Error de Descarga",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = ErrorRed
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = errorMessage,
                fontSize = 12.sp,
                color = SleekTextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onBackClick,
                colors = ButtonDefaults.buttonColors(containerColor = SleekPurplePrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("back_button")
            ) {
                Text("Intentar de nuevo", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
fun SleekHistoryView(viewModel: DownloaderViewModel) {
    val historyList by viewModel.downloadHistoryList.collectAsState()
    val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("history_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Historial de descargas",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SleekTextPrimary
            )

            if (historyList.isNotEmpty()) {
                Text(
                    text = "Limpiar Todo",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ErrorRed,
                    modifier = Modifier
                        .clickable { viewModel.clearAllHistory() }
                        .padding(8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (historyList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📂", fontSize = 48.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Aún no hay descargas registradas.",
                        color = SleekTextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(historyList) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SleekPurpleLightBg),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_item_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (item.format == "MP3") InfoPurple.copy(alpha = 0.15f)
                                            else SleekAccentPurple.copy(alpha = 0.3f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (item.format == "MP3") "🎵" else "🎬",
                                        fontSize = 18.sp
                                    )
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column {
                                    Text(
                                        text = item.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SleekTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    when (item.platform.lowercase()) {
                                                        "youtube" -> ColorYouTube.copy(alpha = 0.15f)
                                                        "tiktok" -> ColorTikTok.copy(alpha = 0.15f)
                                                        "facebook" -> ColorFacebook.copy(alpha = 0.15f)
                                                        else -> ColorInstagram.copy(alpha = 0.15f)
                                                    }
                                                )
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = item.platform,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = when (item.platform.lowercase()) {
                                                    "youtube" -> ColorYouTube
                                                    "tiktok" -> ColorTikTok
                                                    "facebook" -> ColorFacebook
                                                    else -> ColorInstagram
                                                }
                                            )
                                        }

                                        Text(
                                            text = "${item.format} • ${item.quality}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = SleekPurplePrimary
                                        )

                                        Text(
                                            text = dateFormat.format(Date(item.timestamp)),
                                            fontSize = 10.sp,
                                            color = SleekTextSecondary
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { viewModel.deleteHistoryItem(item.id) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Text("✕", color = ErrorRed.copy(alpha = 0.7f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SleekFilesView(viewModel: DownloaderViewModel) {
    // Shows user completed logs files in a responsive user inventory with option to play
    val historyList by viewModel.downloadHistoryList.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("files_screen")
    ) {
        Text(
            text = "Mis Archivos Descargados",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = SleekTextPrimary,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        val completedFiles = historyList.filter { it.title.isNotEmpty() }

        if (completedFiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📁", fontSize = 48.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Aún no has guardado ningún archivo.",
                        color = SleekTextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(completedFiles) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SleekLightGreyBorder.copy(alpha = 0.15f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SleekActivePillBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = if (item.format == "MP3") "🎵" else "🎬", fontSize = 20.sp)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SleekTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Ruta: Descargas/" + (if (item.format == "MP3") "Music" else "Movies"),
                                        fontSize = 11.sp,
                                        color = SleekTextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        try {
                                            val genericIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                                                type = if (item.format == "MP3") "audio/*" else "video/*"
                                                addCategory(Intent.CATEGORY_OPENABLE)
                                            }
                                            val chooser = Intent.createChooser(genericIntent, "Abrir Archivo").apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(chooser)
                                        } catch (_: java.lang.Exception) {}
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SleekPurpleLightBg),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                ) {
                                    Text("Abrir Archivo", color = SleekDarkPurpleText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = {
                                        try {
                                            val shareIntent = Intent().apply {
                                                action = Intent.ACTION_SEND
                                                type = if (item.format == "MP3") "audio/*" else "video/*"
                                                putExtra(Intent.EXTRA_TEXT, "¡He descargado ${item.title} usando MediaFlow!")
                                            }
                                            val chooser = Intent.createChooser(shareIntent, "Compartir con").apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(chooser)
                                        } catch (_: java.lang.Exception) {}
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SleekPurplePrimary),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                ) {
                                    Text("Compartir", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SleekSettingsView() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen")
    ) {
        Text(
            text = "Ajustes de MediaFlow",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = SleekTextPrimary,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = SleekPurpleLightBg),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Ajustes de Almacenamiento",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SleekDarkPurpleText
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "✓ Guardar videos en Carpeta Movies/Descargador",
                    fontSize = 11.sp,
                    color = SleekTextSecondary
                )
                Text(
                    text = "✓ Guardar MP3 en Carpeta Music/Descargador",
                    fontSize = 11.sp,
                    color = SleekTextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = SleekPurpleLightBg),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Información del Desarrollador",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = SleekDarkPurpleText
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Versión: 1.0.4 Premium",
                    fontSize = 11.sp,
                    color = SleekTextSecondary
                )
                Text(
                    text = "Aceleración de velocidad: Modo Turbo 3x Activado",
                    fontSize = 11.sp,
                    color = SleekTextSecondary
                )
            }
        }
    }
}

@Composable
fun SleekBottomNavigation(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    NavigationBar(
        containerColor = SleekPurpleLightBg,
        tonalElevation = 0.dp,
        modifier = Modifier.navigationBarsPadding()
    ) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = { onTabSelected(0) },
            icon = { Text("🏠", fontSize = 18.sp) },
            label = { Text("Inicio", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = SleekDarkPurpleText,
                selectedTextColor = SleekDarkPurpleText,
                indicatorColor = SleekActivePillBg,
                unselectedIconColor = SleekTextSecondary,
                unselectedTextColor = SleekTextSecondary
            )
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = { onTabSelected(1) },
            icon = { Text("📂", fontSize = 18.sp) },
            label = { Text("Archivos", fontSize = 11.sp) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = SleekDarkPurpleText,
                selectedTextColor = SleekDarkPurpleText,
                indicatorColor = SleekActivePillBg,
                unselectedIconColor = SleekTextSecondary,
                unselectedTextColor = SleekTextSecondary
            )
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = { onTabSelected(2) },
            icon = { Text("⏱", fontSize = 18.sp) },
            label = { Text("Historial", fontSize = 11.sp) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = SleekDarkPurpleText,
                selectedTextColor = SleekDarkPurpleText,
                indicatorColor = SleekActivePillBg,
                unselectedIconColor = SleekTextSecondary,
                unselectedTextColor = SleekTextSecondary
            )
        )
        NavigationBarItem(
            selected = selectedTab == 3,
            onClick = { onTabSelected(3) },
            icon = { Text("⚙", fontSize = 18.sp) },
            label = { Text("Ajustes", fontSize = 11.sp) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = SleekDarkPurpleText,
                selectedTextColor = SleekDarkPurpleText,
                indicatorColor = SleekActivePillBg,
                unselectedIconColor = SleekTextSecondary,
                unselectedTextColor = SleekTextSecondary
            )
        )
    }
}
