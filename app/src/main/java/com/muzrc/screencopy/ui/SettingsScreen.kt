package com.muzrc.screencopy.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muzrc.screencopy.BuildConfig
import com.muzrc.screencopy.data.AppLanguage
import com.muzrc.screencopy.data.AppStrings
import com.muzrc.screencopy.data.AudioSourceMode
import com.muzrc.screencopy.data.CountdownOption
import com.muzrc.screencopy.data.ErrorLogger
import com.muzrc.screencopy.data.FrameRate
import com.muzrc.screencopy.data.RecorderSettings
import com.muzrc.screencopy.data.RecordingRepository
import com.muzrc.screencopy.data.StringsProvider
import com.muzrc.screencopy.data.VideoBitrate
import com.muzrc.screencopy.data.VideoOrientation
import com.muzrc.screencopy.data.VideoResolution
import com.muzrc.screencopy.data.localizedDescription
import com.muzrc.screencopy.data.localizedLabel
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
import com.muzrc.screencopy.update.UpdateStage
import com.muzrc.screencopy.update.UpdateUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsDialogType {
    RESOLUTION,
    FRAME_RATE,
    BITRATE,
    ORIENTATION,
    AUDIO_MODE,
    COUNTDOWN
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: RecorderSettings,
    permissions: PermissionStatus,
    updateState: UpdateUiState,
    errorLogText: String,
    errorLogCount: Int,
    onBack: () -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetResolution: (VideoResolution) -> Unit,
    onSetFrameRate: (FrameRate) -> Unit,
    onSetBitrate: (VideoBitrate) -> Unit,
    onSetOrientation: (VideoOrientation) -> Unit,
    onSetAudioMode: (AudioSourceMode) -> Unit,
    onSetCountdown: (CountdownOption) -> Unit,
    onSetAutoMinimize: (Boolean) -> Unit,
    onToggleFloatingButton: (Boolean) -> Unit,
    onSetHideFloatingWhileRecording: (Boolean) -> Unit,
    onSetInvisibleDoubleTapStop: (Boolean) -> Unit,
    onSetStopOnScreenOff: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onCopyErrorLog: () -> Unit,
    onClearErrorLog: () -> Unit,
    onCheckUpdate: () -> Unit,
    onStartUpdateDownload: () -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onInstallUpdateApk: () -> Unit,
    onDeleteDownloadedApk: () -> Unit
) {
    val lang = settings.language
    val s = StringsProvider.of(lang)
    var activeDialog by remember { mutableStateOf<SettingsDialogType?>(null) }
    var showLogDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BgDark,
                    titleContentColor = TextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = s.back,
                            tint = TextPrimary
                        )
                    }
                },
                title = {
                    Text(
                        text = s.settingsTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 0. Suis Dwibahasa (BM / English)
            SettingsSectionCard(title = s.sectionLanguage) {
                BilingualSwitchRow(
                    language = lang,
                    strings = s,
                    onSetLanguage = onSetLanguage
                )
            }

            // A. Tetapan Video
            SettingsSectionCard(title = s.sectionVideo) {
                SettingsValueRow(
                    title = s.resolutionTitle,
                    value = settings.resolution.localizedLabel(lang),
                    onClick = { activeDialog = SettingsDialogType.RESOLUTION }
                )
                SettingsDivider()
                SettingsValueRow(
                    title = s.fpsTitle,
                    value = settings.frameRate.localizedLabel(lang),
                    onClick = { activeDialog = SettingsDialogType.FRAME_RATE }
                )
                SettingsDivider()
                SettingsValueRow(
                    title = s.bitrateTitle,
                    value = settings.bitrate.localizedLabel(lang),
                    onClick = { activeDialog = SettingsDialogType.BITRATE }
                )
                SettingsDivider()
                SettingsValueRow(
                    title = s.orientationTitle,
                    value = settings.orientation.localizedLabel(lang),
                    onClick = { activeDialog = SettingsDialogType.ORIENTATION }
                )
            }

            // B. Tetapan Audio & Kelakuan
            SettingsSectionCard(title = s.sectionAudioBehavior) {
                SettingsValueRow(
                    title = s.audioSourceTitle,
                    value = settings.audioMode.localizedLabel(lang),
                    subtitle = s.drmAudioNote,
                    onClick = { activeDialog = SettingsDialogType.AUDIO_MODE }
                )
                SettingsDivider()
                SettingsValueRow(
                    title = s.countdownTitle,
                    value = settings.countdown.localizedLabel(lang),
                    onClick = { activeDialog = SettingsDialogType.COUNTDOWN }
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = s.autoMinimizeTitle,
                    subtitle = s.autoMinimizeSubtitle,
                    checked = settings.autoMinimize,
                    onCheckedChange = onSetAutoMinimize
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = s.floatingButtonTitle,
                    subtitle = s.floatingButtonSubtitle,
                    checked = settings.floatingButtonEnabled,
                    onCheckedChange = onToggleFloatingButton
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = s.hideFloatingTitle,
                    subtitle = s.hideFloatingSubtitle,
                    checked = settings.hideFloatingWhileRecording,
                    enabled = settings.floatingButtonEnabled,
                    onCheckedChange = onSetHideFloatingWhileRecording
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = s.invisibleDoubleTapTitle,
                    subtitle = s.invisibleDoubleTapSubtitle,
                    checked = settings.invisibleDoubleTapStop,
                    enabled = settings.floatingButtonEnabled && settings.hideFloatingWhileRecording,
                    onCheckedChange = onSetInvisibleDoubleTapStop
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = s.stopOnScreenOffTitle,
                    subtitle = s.stopOnScreenOffSubtitle,
                    checked = settings.stopOnScreenOff,
                    onCheckedChange = onSetStopOnScreenOff
                )
            }

            // C. Storan & Semakan Izin
            SettingsSectionCard(title = s.sectionStoragePermissions) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        text = s.videoFolderTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = RecordingRepository.DISPLAY_FOLDER_PATH,
                        style = MaterialTheme.typography.bodySmall,
                        color = AccentBlue
                    )
                }
                SettingsDivider()
                PermissionDiagnosticRow(
                    title = s.permNotifications,
                    granted = permissions.hasNotifications,
                    strings = s,
                    onFix = onRequestNotificationPermission
                )
                SettingsDivider()
                PermissionDiagnosticRow(
                    title = s.permMicrophone,
                    granted = permissions.hasMicrophone,
                    strings = s,
                    onFix = onRequestMicPermission
                )
                SettingsDivider()
                PermissionDiagnosticRow(
                    title = s.permOverlay,
                    granted = permissions.hasOverlay,
                    strings = s,
                    onFix = onRequestOverlayPermission
                )
                SettingsDivider()
                PermissionDiagnosticRow(
                    title = s.permInstallApk,
                    granted = permissions.hasInstallPackages,
                    strings = s,
                    onFix = onRequestInstallPermission
                )
            }

            // D. Kad Diagnostik & Log Ralat
            ErrorLogCard(
                strings = s,
                entryCount = errorLogCount,
                onViewLog = { showLogDialog = true },
                onCopyLog = onCopyErrorLog,
                onClearLog = onClearErrorLog
            )

            // E. Kad Kemaskini Manual 5-Keadaan
            ManualUpdateCard(
                strings = s,
                updateState = updateState,
                lastCheckMs = settings.lastUpdateCheckMs,
                onCheckUpdate = onCheckUpdate,
                onStartDownload = onStartUpdateDownload,
                onCancelDownload = onCancelUpdateDownload,
                onInstallApk = onInstallUpdateApk,
                onDeleteAndRecheck = onDeleteDownloadedApk
            )

            // Kredit Pencipta & Versi
            Text(
                text = s.footerCredit(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 8.dp)
            )
        }
    }

    if (showLogDialog) {
        val displayBody = remember(errorLogText) {
            val header = ErrorLogger.getDeviceHeader()
            if (errorLogText.isBlank()) {
                "$header\n(${s.errorLogEmpty})"
            } else {
                "$header\n$errorLogText"
            }
        }
        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            containerColor = SurfaceDark,
            titleContentColor = TextPrimary,
            title = {
                Text(
                    text = s.logDialogTitle,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 380.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BgDark)
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    SelectionContainer {
                        Text(
                            text = displayBody,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = TextPrimary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onCopyErrorLog) {
                    Text(s.copyLogButton, color = AccentBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (errorLogCount > 0) {
                        TextButton(onClick = onClearErrorLog) {
                            Text(s.clearLogButton, color = RecordRed)
                        }
                    }
                    TextButton(onClick = { showLogDialog = false }) {
                        Text(s.close, color = TextSecondary)
                    }
                }
            }
        )
    }

    when (activeDialog) {
        SettingsDialogType.RESOLUTION -> {
            SingleChoiceDialog(
                title = s.dialogResolutionTitle,
                closeLabel = s.close,
                items = VideoResolution.entries,
                selected = settings.resolution,
                labelProvider = { it.localizedLabel(lang) },
                onSelect = {
                    onSetResolution(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        SettingsDialogType.FRAME_RATE -> {
            SingleChoiceDialog(
                title = s.dialogFpsTitle,
                closeLabel = s.close,
                items = FrameRate.entries,
                selected = settings.frameRate,
                labelProvider = { it.localizedLabel(lang) },
                onSelect = {
                    onSetFrameRate(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        SettingsDialogType.BITRATE -> {
            SingleChoiceDialog(
                title = s.dialogBitrateTitle,
                closeLabel = s.close,
                items = VideoBitrate.entries,
                selected = settings.bitrate,
                labelProvider = { it.localizedLabel(lang) },
                onSelect = {
                    onSetBitrate(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        SettingsDialogType.ORIENTATION -> {
            SingleChoiceDialog(
                title = s.dialogOrientationTitle,
                closeLabel = s.close,
                items = VideoOrientation.entries,
                selected = settings.orientation,
                labelProvider = { it.localizedLabel(lang) },
                onSelect = {
                    onSetOrientation(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        SettingsDialogType.AUDIO_MODE -> {
            AudioModeDialog(
                lang = lang,
                strings = s,
                selected = settings.audioMode,
                onSelect = {
                    onSetAudioMode(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        SettingsDialogType.COUNTDOWN -> {
            SingleChoiceDialog(
                title = s.dialogCountdownTitle,
                closeLabel = s.close,
                items = CountdownOption.entries,
                selected = settings.countdown,
                labelProvider = { it.localizedLabel(lang) },
                onSelect = {
                    onSetCountdown(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        null -> Unit
    }
}

@Composable
private fun ErrorLogCard(
    strings: AppStrings,
    entryCount: Int,
    onViewLog: () -> Unit,
    onCopyLog: () -> Unit,
    onClearLog: () -> Unit
) {
    SettingsSectionCard(title = strings.sectionErrorLog) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.BugReport,
                    contentDescription = null,
                    tint = if (entryCount > 0) AccentAmber else AccentBlue,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.errorLogTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (entryCount > 0) strings.errorLogCount(entryCount) else strings.errorLogEmpty,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onViewLog,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.viewLogButton, color = TextPrimary, fontSize = 13.sp)
                }

                Button(
                    onClick = onCopyLog,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SurfaceElevated,
                        contentColor = AccentBlue
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.copyLogButton, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }

                OutlinedIconButton(
                    onClick = onClearLog,
                    enabled = entryCount > 0,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = strings.clearLogButton,
                        tint = if (entryCount > 0) RecordRed else TextSecondary.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BilingualSwitchRow(
    language: AppLanguage,
    strings: AppStrings,
    onSetLanguage: (AppLanguage) -> Unit
) {
    val isEnglish = language == AppLanguage.EN
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onSetLanguage(if (isEnglish) AppLanguage.BM else AppLanguage.EN)
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Language,
            contentDescription = null,
            tint = AccentBlue,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = strings.bilingualSwitchTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = strings.bilingualSwitchSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = AppLanguage.BM.shortLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (!isEnglish) FontWeight.Bold else FontWeight.Normal,
                color = if (!isEnglish) AccentBlue else TextSecondary
            )
            Switch(
                checked = isEnglish,
                onCheckedChange = { checked ->
                    onSetLanguage(if (checked) AppLanguage.EN else AppLanguage.BM)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AccentBlue,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = SurfaceElevated
                )
            )
            Text(
                text = AppLanguage.EN.shortLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isEnglish) FontWeight.Bold else FontWeight.Normal,
                color = if (isEnglish) AccentBlue else TextSecondary
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = AccentBlue,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceDark)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, OutlineSubtle.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            ) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = OutlineSubtle.copy(alpha = 0.55f),
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
private fun SettingsValueRow(
    title: String,
    value: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = AccentBlue,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = RecordRed,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceElevated
            )
        )
    }
}

@Composable
private fun PermissionDiagnosticRow(
    title: String,
    granted: Boolean,
    strings: AppStrings,
    onFix: () -> Unit
) {
    val dotColor = if (granted) AccentGreen else AccentAmber
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted, onClick = onFix)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (granted) strings.permGranted else strings.permAllowAction,
            style = MaterialTheme.typography.labelMedium,
            color = dotColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ManualUpdateCard(
    strings: AppStrings,
    updateState: UpdateUiState,
    lastCheckMs: Long,
    onCheckUpdate: () -> Unit,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: () -> Unit,
    onDeleteAndRecheck: () -> Unit
) {
    SettingsSectionCard(title = strings.sectionAppUpdate) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.currentVersionLabel(BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (lastCheckMs > 0L) {
                    Text(
                        text = strings.lastCheckedLabel(formatLastCheckedTime(lastCheckMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            if (updateState.errorMessage != null) {
                Text(
                    text = updateState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = RecordRed
                )
            } else if (updateState.statusMessage != null && updateState.stage == UpdateStage.IDLE) {
                Text(
                    text = updateState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = AccentGreen
                )
            }

            when (updateState.stage) {
                UpdateStage.IDLE -> {
                    Button(
                        onClick = onCheckUpdate,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentBlue,
                            contentColor = Color(0xFF082F49)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.checkUpdateButton, fontWeight = FontWeight.Bold)
                    }
                }

                UpdateStage.CHECKING -> {
                    Button(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = SurfaceElevated,
                            disabledContentColor = TextSecondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = AccentBlue
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(strings.checkingUpdateButton)
                    }
                }

                UpdateStage.AVAILABLE -> {
                    val info = updateState.updateInfo
                    if (info != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = strings.newVersionLabel(info.versionName),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AccentGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                if (info.sizeBytes > 0L) {
                                    Text(
                                        text = formatFileSize(info.sizeBytes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Text(
                                text = info.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }

                        Button(
                            onClick = onStartDownload,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentBlue,
                                contentColor = Color(0xFF082F49)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.downloadUpdateButton, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                UpdateStage.DOWNLOADING -> {
                    val fraction = (updateState.progressPercent / 100f).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceElevated)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.downloadingVersionLabel(
                                    updateState.updateInfo?.versionName ?: "..."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = onCancelDownload,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(strings.cancel, color = RecordRed, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (updateState.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = AccentBlue,
                                trackColor = BgDark
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = AccentBlue,
                                trackColor = BgDark
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val sizeProgress = if (updateState.totalBytes > 0L) {
                                "${formatFileSize(updateState.downloadedBytes)} / ${formatFileSize(updateState.totalBytes)} (${updateState.progressPercent}%)"
                            } else {
                                formatFileSize(updateState.downloadedBytes)
                            }
                            Text(
                                text = sizeProgress,
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentBlue
                            )
                            if (updateState.speedBytesPerSec > 0L) {
                                Text(
                                    text = "${formatFileSize(updateState.speedBytesPerSec)}/s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Text(
                            text = strings.backgroundDownloadNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                UpdateStage.READY_TO_INSTALL -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF103220))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = AccentGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.apkReadyBanner(
                                updateState.downloadedVersionName ?: "new"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onInstallApk,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentGreen,
                                contentColor = Color(0xFF052E16)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.InstallMobile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.installApkButton, fontWeight = FontWeight.Bold)
                        }

                        OutlinedIconButton(
                            onClick = onDeleteAndRecheck,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = strings.deleteDownloadedDesc,
                                tint = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    closeLabel: String,
    items: List<T>,
    selected: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        titleContentColor = TextPrimary,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(item) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = item == selected,
                            onClick = { onSelect(item) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = labelProvider(item),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(closeLabel, color = TextSecondary)
            }
        }
    )
}

@Composable
private fun AudioModeDialog(
    lang: AppLanguage,
    strings: AppStrings,
    selected: AudioSourceMode,
    onSelect: (AudioSourceMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        titleContentColor = TextPrimary,
        title = { Text(strings.dialogAudioTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                AudioSourceMode.entries.forEach { mode ->
                    val supported = !mode.requiresAndroid10 || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = supported) { onSelect(mode) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = mode == selected,
                            onClick = if (supported) { { onSelect(mode) } } else null,
                            enabled = supported
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = mode.localizedLabel(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (supported) TextPrimary else TextSecondary.copy(alpha = 0.5f)
                            )
                            Text(
                                text = if (supported) mode.localizedDescription(lang) else strings.requiresAndroid10,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary.copy(alpha = if (supported) 0.9f else 0.5f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.close, color = TextSecondary)
            }
        }
    )
}

private fun formatLastCheckedTime(timestampMs: Long): String {
    val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
    return fmt.format(Date(timestampMs))
}
