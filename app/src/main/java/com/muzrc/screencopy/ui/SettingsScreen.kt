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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muzrc.screencopy.BuildConfig
import com.muzrc.screencopy.data.AudioSourceMode
import com.muzrc.screencopy.data.CountdownOption
import com.muzrc.screencopy.data.FrameRate
import com.muzrc.screencopy.data.RecorderSettings
import com.muzrc.screencopy.data.RecordingRepository
import com.muzrc.screencopy.data.VideoBitrate
import com.muzrc.screencopy.data.VideoOrientation
import com.muzrc.screencopy.data.VideoResolution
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
    onBack: () -> Unit,
    onSetResolution: (VideoResolution) -> Unit,
    onSetFrameRate: (FrameRate) -> Unit,
    onSetBitrate: (VideoBitrate) -> Unit,
    onSetOrientation: (VideoOrientation) -> Unit,
    onSetAudioMode: (AudioSourceMode) -> Unit,
    onSetCountdown: (CountdownOption) -> Unit,
    onSetAutoMinimize: (Boolean) -> Unit,
    onToggleFloatingButton: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onCheckUpdate: () -> Unit,
    onStartUpdateDownload: () -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onInstallUpdateApk: () -> Unit,
    onDeleteDownloadedApk: () -> Unit
) {
    var activeDialog by remember { mutableStateOf<SettingsDialogType?>(null) }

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
                            contentDescription = "Kembali",
                            tint = TextPrimary
                        )
                    }
                },
                title = {
                    Text(
                        text = "Tetapan",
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
            // A. Tetapan Video
            SettingsSectionCard(title = "Tetapan Video") {
                SettingsValueRow(
                    title = "Resolusi",
                    value = settings.resolution.label,
                    onClick = { activeDialog = SettingsDialogType.RESOLUTION }
                )
                SettingsDivider()
                SettingsValueRow(
                    title = "Kadar Bingkai (FPS)",
                    value = settings.frameRate.label,
                    onClick = { activeDialog = SettingsDialogType.FRAME_RATE }
                )
                SettingsDivider()
                SettingsValueRow(
                    title = "Kualiti / Bitrate",
                    value = settings.bitrate.label,
                    onClick = { activeDialog = SettingsDialogType.BITRATE }
                )
                SettingsDivider()
                SettingsValueRow(
                    title = "Orientasi Skrin",
                    value = settings.orientation.label,
                    onClick = { activeDialog = SettingsDialogType.ORIENTATION }
                )
            }

            // B. Tetapan Audio & Kelakuan
            SettingsSectionCard(title = "Audio & Kelakuan Rakaman") {
                SettingsValueRow(
                    title = "Sumber Audio",
                    value = settings.audioMode.label,
                    subtitle = "Sesetengah app ber-DRM sekat audio dalaman secara automatik.",
                    onClick = { activeDialog = SettingsDialogType.AUDIO_MODE }
                )
                SettingsDivider()
                SettingsValueRow(
                    title = "Kiraan Detik (Countdown)",
                    value = settings.countdown.label,
                    onClick = { activeDialog = SettingsDialogType.COUNTDOWN }
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Auto-Minimize",
                    subtitle = "Turun ke latar belakang secara automatik apabila mula rakam dari app.",
                    checked = settings.autoMinimize,
                    onCheckedChange = onSetAutoMinimize
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = "Butang Terapung (Floating)",
                    subtitle = "Kekal terapung di skrin supaya senang tekan Mula, Jeda atau Stop dari mana-mana app.",
                    checked = settings.floatingButtonEnabled,
                    onCheckedChange = onToggleFloatingButton
                )
            }

            // C. Storan & Semakan Izin
            SettingsSectionCard(title = "Storan & Status Izin") {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        text = "Folder Simpanan Video",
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
                    title = "Notifikasi",
                    granted = permissions.hasNotifications,
                    onFix = onRequestNotificationPermission
                )
                SettingsDivider()
                PermissionDiagnosticRow(
                    title = "Mikrofon / Audio",
                    granted = permissions.hasMicrophone,
                    onFix = onRequestMicPermission
                )
                SettingsDivider()
                PermissionDiagnosticRow(
                    title = "Papar Atas App Lain (Butang Terapung)",
                    granted = permissions.hasOverlay,
                    onFix = onRequestOverlayPermission
                )
                SettingsDivider()
                PermissionDiagnosticRow(
                    title = "Pasang APK Kemaskini",
                    granted = permissions.hasInstallPackages,
                    onFix = onRequestInstallPermission
                )
            }

            // D. Kad Kemaskini Manual 5-Keadaan
            ManualUpdateCard(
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
                text = "ScreenCopy v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • Musa Bin Sarudin",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 8.dp)
            )
        }
    }

    // Dialog Pilihan Radio
    when (activeDialog) {
        SettingsDialogType.RESOLUTION -> {
            SingleChoiceDialog(
                title = "Pilih Resolusi",
                items = VideoResolution.entries,
                selected = settings.resolution,
                labelProvider = { it.label },
                onSelect = {
                    onSetResolution(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        SettingsDialogType.FRAME_RATE -> {
            SingleChoiceDialog(
                title = "Pilih Kadar Bingkai",
                items = FrameRate.entries,
                selected = settings.frameRate,
                labelProvider = { it.label },
                onSelect = {
                    onSetFrameRate(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        SettingsDialogType.BITRATE -> {
            SingleChoiceDialog(
                title = "Pilih Kualiti / Bitrate",
                items = VideoBitrate.entries,
                selected = settings.bitrate,
                labelProvider = { it.label },
                onSelect = {
                    onSetBitrate(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        SettingsDialogType.ORIENTATION -> {
            SingleChoiceDialog(
                title = "Pilih Orientasi",
                items = VideoOrientation.entries,
                selected = settings.orientation,
                labelProvider = { it.label },
                onSelect = {
                    onSetOrientation(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null }
            )
        }

        SettingsDialogType.AUDIO_MODE -> {
            AudioModeDialog(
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
                title = "Kiraan Detik Sebelum Rakam",
                items = CountdownOption.entries,
                selected = settings.countdown,
                labelProvider = { it.label },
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
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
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
            text = if (granted) "Lulus" else "Benarkan →",
            style = MaterialTheme.typography.labelMedium,
            color = dotColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ManualUpdateCard(
    updateState: UpdateUiState,
    lastCheckMs: Long,
    onCheckUpdate: () -> Unit,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: () -> Unit,
    onDeleteAndRecheck: () -> Unit
) {
    SettingsSectionCard(title = "Kemaskini Aplikasi") {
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
                        text = "Versi Semasa: v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (lastCheckMs > 0L) {
                    Text(
                        text = formatLastChecked(lastCheckMs),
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
                // 1. Sedia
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
                        Text("Semak Kemaskini", fontWeight = FontWeight.Bold)
                    }
                }

                // 2. Menyemak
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
                        Text("Menyemak rilis terkini...")
                    }
                }

                // 3. Ada Versi Baru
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
                                    text = "Versi Baru: v${info.versionName}",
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
                            Text("Muat Turun Kemaskini", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 4. Sedang Muat Turun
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
                                text = "Memuat turun v${updateState.updateInfo?.versionName ?: "..."}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(
                                onClick = onCancelDownload,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Batal", color = RecordRed, fontWeight = FontWeight.Bold)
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
                            text = "Berjalan di latar belakang walau skrin padam.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }

                // 5. Muat Turun Selesai -> Butang Install APK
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
                            text = "Fail APK v${updateState.downloadedVersionName ?: "baru"} sedia dipasang",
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
                            Text("Pasang APK (Install)", fontWeight = FontWeight.Bold)
                        }

                        OutlinedIconButton(
                            onClick = onDeleteAndRecheck,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Padam fail muat turun",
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
                Text("Tutup", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun AudioModeDialog(
    selected: AudioSourceMode,
    onSelect: (AudioSourceMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        titleContentColor = TextPrimary,
        title = { Text("Sumber Audio", fontWeight = FontWeight.Bold) },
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
                                text = mode.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (supported) TextPrimary else TextSecondary.copy(alpha = 0.5f)
                            )
                            Text(
                                text = if (supported) mode.description else "Memerlukan Android 10 ke atas.",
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
                Text("Tutup", color = TextSecondary)
            }
        }
    )
}

private fun formatLastChecked(timestampMs: Long): String {
    val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
    return "Semak: ${fmt.format(Date(timestampMs))}"
}
