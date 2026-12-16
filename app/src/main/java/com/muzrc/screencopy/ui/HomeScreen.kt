package com.muzrc.screencopy.ui

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muzrc.screencopy.data.AppLanguage
import com.muzrc.screencopy.data.AppStrings
import com.muzrc.screencopy.data.AudioSourceMode
import com.muzrc.screencopy.data.RecorderSettings
import com.muzrc.screencopy.data.RecordingItem
import com.muzrc.screencopy.data.RecordingRepository
import com.muzrc.screencopy.data.RecordingStatus
import com.muzrc.screencopy.data.RecordingUiState
import com.muzrc.screencopy.data.StringsProvider
import com.muzrc.screencopy.data.localizedDescription
import com.muzrc.screencopy.data.localizedLabel
import com.muzrc.screencopy.data.localizedShortLabel
import com.muzrc.screencopy.ui.theme.AccentAmber
import com.muzrc.screencopy.ui.theme.AccentBlue
import com.muzrc.screencopy.ui.theme.AccentGreen
import com.muzrc.screencopy.ui.theme.BgDark
import com.muzrc.screencopy.ui.theme.OutlineSubtle
import com.muzrc.screencopy.ui.theme.RecordRed
import com.muzrc.screencopy.ui.theme.SurfaceDark
import com.muzrc.screencopy.ui.theme.SurfaceElevated
import com.muzrc.screencopy.ui.theme.TextPrimary
import com.muzrc.screencopy.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    settings: RecorderSettings,
    recordingState: RecordingUiState,
    isFloatingActive: Boolean,
    recordings: List<RecordingItem>,
    isLoadingRecordings: Boolean,
    onOpenSettings: () -> Unit,
    onSelectAudioMode: (AudioSourceMode) -> Unit,
    onCycleCountdown: () -> Unit,
    onToggleFloatingQuick: () -> Unit,
    onStartRecording: () -> Unit,
    onPauseResume: () -> Unit,
    onStopRecording: () -> Unit,
    onRefreshRecordings: () -> Unit,
    onPlayRecording: (RecordingItem) -> Unit,
    onShareRecording: (RecordingItem) -> Unit,
    onDeleteRecording: (RecordingItem) -> Unit,
    onDismissBanner: () -> Unit
) {
    val lang = settings.language
    val s = StringsProvider.of(lang)
    var showAudioSheet by remember { mutableStateOf(false) }
    var itemToDelete by remember { mutableStateOf<RecordingItem?>(null) }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BgDark,
                    titleContentColor = TextPrimary
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(RecordRed)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "ScreenCopy",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefreshRecordings) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = s.refresh,
                            tint = TextSecondary
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = s.settings,
                            tint = TextPrimary
                        )
                    }
                }
            )
        },
        bottomBar = {
            BottomControlDock(
                strings = s,
                recordingState = recordingState,
                onStartRecording = onStartRecording,
                onPauseResume = onPauseResume,
                onStopRecording = onStopRecording
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            StatusChipBar(
                settings = settings,
                strings = s,
                isFloatingActive = isFloatingActive,
                isRecordingBusy = recordingState.status != RecordingStatus.IDLE,
                onClickVideo = onOpenSettings,
                onClickAudio = { showAudioSheet = true },
                onClickCountdown = onCycleCountdown,
                onClickFloating = onToggleFloatingQuick
            )

            if (recordingState.errorMessage != null || recordingState.lastSavedName != null) {
                StatusFeedbackBanner(
                    strings = s,
                    isError = recordingState.errorMessage != null,
                    message = recordingState.errorMessage
                        ?: "${s.savedBannerPrefix}: ${recordingState.lastSavedName}",
                    onDismiss = onDismissBanner
                )
            }

            if (recordingState.status != RecordingStatus.IDLE) {
                ActiveRecordingCard(
                    state = recordingState,
                    lang = lang,
                    strings = s,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = s.recentRecordingsTitle(recordings.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = RecordingRepository.DISPLAY_FOLDER_PATH,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary.copy(alpha = 0.75f)
                )
            }

            if (isLoadingRecordings && recordings.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = AccentBlue,
                        modifier = Modifier.size(30.dp),
                        strokeWidth = 3.dp
                    )
                }
            } else if (recordings.isEmpty()) {
                EmptyRecordingsView(
                    strings = s,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 20.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items = recordings, key = { it.id }) { item ->
                        RecordingListCard(
                            item = item,
                            strings = s,
                            onPlay = { onPlayRecording(item) },
                            onShare = { onShareRecording(item) },
                            onDelete = { itemToDelete = item }
                        )
                    }
                }
            }
        }
    }

    if (showAudioSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAudioSheet = false },
            sheetState = sheetState,
            containerColor = SurfaceDark,
            contentColor = TextPrimary
        ) {
            QuickAudioBottomSheetContent(
                lang = lang,
                strings = s,
                selectedMode = settings.audioMode,
                onSelect = { mode ->
                    onSelectAudioMode(mode)
                    showAudioSheet = false
                }
            )
        }
    }

    itemToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            containerColor = SurfaceDark,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text(s.deleteDialogTitle) },
            text = {
                Text(s.deleteDialogMessage(target.displayName))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRecording(target)
                        itemToDelete = null
                    }
                ) {
                    Text(s.delete, color = RecordRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text(s.cancel, color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun StatusChipBar(
    settings: RecorderSettings,
    strings: AppStrings,
    isFloatingActive: Boolean,
    isRecordingBusy: Boolean,
    onClickVideo: () -> Unit,
    onClickAudio: () -> Unit,
    onClickCountdown: () -> Unit,
    onClickFloating: () -> Unit
) {
    val lang = settings.language
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatusPillChip(
            icon = Icons.Rounded.Videocam,
            label = "${settings.resolution.localizedShortLabel(lang)} • ${settings.frameRate.shortLabel}",
            accent = AccentBlue,
            enabled = !isRecordingBusy,
            onClick = onClickVideo
        )
        StatusPillChip(
            icon = audioIconFor(settings.audioMode),
            label = settings.audioMode.localizedShortLabel(lang),
            accent = if (settings.audioMode == AudioSourceMode.NONE) TextSecondary else AccentGreen,
            enabled = !isRecordingBusy,
            onClick = onClickAudio
        )
        StatusPillChip(
            icon = Icons.Rounded.Timer,
            label = settings.countdown.shortLabel,
            accent = AccentAmber,
            enabled = !isRecordingBusy,
            onClick = onClickCountdown
        )
        StatusPillChip(
            icon = Icons.Rounded.Layers,
            label = if (isFloatingActive) strings.floatingChipOn else strings.floatingChipOff,
            accent = if (isFloatingActive) RecordRed else TextSecondary,
            enabled = true,
            onClick = onClickFloating
        )
    }
}

@Composable
private fun StatusPillChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .border(1.dp, OutlineSubtle, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) accent else TextSecondary.copy(alpha = 0.5f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) TextPrimary else TextSecondary.copy(alpha = 0.6f),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun StatusFeedbackBanner(
    strings: AppStrings,
    isError: Boolean,
    message: String,
    onDismiss: () -> Unit
) {
    val bg = if (isError) Color(0xFF3B1519) else Color(0xFF103220)
    val accent = if (isError) RecordRed else AccentGreen

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = message,
            color = TextPrimary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = strings.close,
                tint = TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun ActiveRecordingCard(
    state: RecordingUiState,
    lang: AppLanguage,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val badgeColor = when (state.status) {
        RecordingStatus.RECORDING -> RecordRed
        RecordingStatus.PAUSED, RecordingStatus.COUNTDOWN -> AccentAmber
        RecordingStatus.STOPPING -> AccentBlue
        RecordingStatus.IDLE -> TextSecondary
    }
    val statusTitle = when (state.status) {
        RecordingStatus.COUNTDOWN -> strings.statusCountdown(state.countdownRemaining)
        RecordingStatus.RECORDING -> strings.statusRecording
        RecordingStatus.PAUSED -> strings.statusPaused
        RecordingStatus.STOPPING -> strings.statusStopping
        RecordingStatus.IDLE -> strings.ready
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(badgeColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = statusTitle,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Text(
                    text = state.activeAudioMode.localizedShortLabel(lang),
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = if (state.status == RecordingStatus.COUNTDOWN) {
                        "00:0${state.countdownRemaining}"
                    } else {
                        formatTimer(state.elapsedMs)
                    },
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    color = TextPrimary
                )

                Text(
                    text = strings.estimateSize(formatFileSize(state.estimatedSizeBytes)),
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentBlue
                )
            }
        }
    }
}

@Composable
private fun RecordingListCard(
    item: RecordingItem,
    strings: AppStrings,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, OutlineSubtle.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoThumbnailBox(uriString = item.uriString)

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${formatTimer(item.durationMs)} • ${formatFileSize(item.sizeBytes)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentBlue
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatDateAdded(item.dateAddedSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPlay, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = strings.playAction,
                        tint = AccentGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = strings.shareAction,
                        tint = AccentBlue,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = strings.deleteAction,
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoThumbnailBox(uriString: String) {
    val context = LocalContext.current
    var bitmap by remember(uriString) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(uriString) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(uri, Size(192, 192), null)
                } else {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        retriever.getFrameAtTime(0)
                    } finally {
                        runCatching { retriever.release() }
                    }
                }
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .size(width = 62.dp, height = 62.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Videocam,
                contentDescription = null,
                tint = TextSecondary.copy(alpha = 0.7f),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun EmptyRecordingsView(
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(SurfaceDark)
                .border(1.dp, OutlineSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.RadioButtonChecked,
                contentDescription = null,
                tint = RecordRed.copy(alpha = 0.85f),
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = strings.emptyRecordingsTitle,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = strings.emptyRecordingsBody(RecordingRepository.DISPLAY_FOLDER_PATH),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BottomControlDock(
    strings: AppStrings,
    recordingState: RecordingUiState,
    onStartRecording: () -> Unit,
    onPauseResume: () -> Unit,
    onStopRecording: () -> Unit
) {
    Surface(
        color = SurfaceDark,
        tonalElevation = 4.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.7f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (recordingState.status) {
                    RecordingStatus.IDLE -> {
                        Button(
                            onClick = onStartRecording,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RecordRed,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 15.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FiberManualRecord,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.startRecording,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    RecordingStatus.COUNTDOWN -> {
                        Button(
                            onClick = onStopRecording,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SurfaceElevated,
                                contentColor = TextPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 15.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.cancelCountdown(recordingState.countdownRemaining),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    RecordingStatus.RECORDING,
                    RecordingStatus.PAUSED -> {
                        val isPaused = recordingState.status == RecordingStatus.PAUSED
                        Button(
                            onClick = onPauseResume,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPaused) AccentAmber else SurfaceElevated,
                                contentColor = if (isPaused) Color(0xFF1E1B08) else TextPrimary
                            ),
                            contentPadding = PaddingValues(vertical = 15.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isPaused) strings.resume else strings.pause,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Button(
                            onClick = onStopRecording,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RecordRed,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(vertical = 15.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.stop,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    RecordingStatus.STOPPING -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = SurfaceElevated,
                                disabledContentColor = TextSecondary
                            ),
                            contentPadding = PaddingValues(vertical = 15.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = AccentBlue
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.savingVideo,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAudioBottomSheetContent(
    lang: AppLanguage,
    strings: AppStrings,
    selectedMode: AudioSourceMode,
    onSelect: (AudioSourceMode) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            text = strings.chooseAudioTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = strings.drmAudioNote,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))

        AudioSourceMode.entries.forEach { mode ->
            val supported = !mode.requiresAndroid10 || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = supported) { onSelect(mode) }
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selectedMode == mode,
                    onClick = if (supported) { { onSelect(mode) } } else null,
                    enabled = supported
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mode.localizedLabel(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (supported) TextPrimary else TextSecondary.copy(alpha = 0.5f)
                    )
                    Text(
                        text = if (supported) mode.localizedDescription(lang) else strings.requiresAndroid10,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary.copy(alpha = if (supported) 0.9f else 0.5f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

private fun audioIconFor(mode: AudioSourceMode): ImageVector {
    return when (mode) {
        AudioSourceMode.NONE -> Icons.Rounded.VolumeOff
        AudioSourceMode.MIC -> Icons.Rounded.Mic
        AudioSourceMode.INTERNAL,
        AudioSourceMode.MIC_AND_INTERNAL -> Icons.Rounded.GraphicEq
    }
}

internal fun formatTimer(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

internal fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    }
}

private fun formatDateAdded(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val fmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return fmt.format(Date(epochSec * 1000L))
}
