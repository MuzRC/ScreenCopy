package com.muzrc.screencopy.data

enum class VideoResolution(
    val label: String,
    val shortLabel: String,
    val targetShortEdge: Int
) {
    HD_720("720p (HD)", "720p", 720),
    FHD_1080("1080p (FHD)", "1080p", 1080),
    NATIVE("Ikut Skrin Asal", "Asal", 0);

    companion object {
        fun fromName(name: String?): VideoResolution =
            entries.firstOrNull { it.name == name } ?: FHD_1080
    }
}

enum class FrameRate(
    val fps: Int,
    val label: String,
    val shortLabel: String
) {
    FPS_30(30, "30 FPS (Jimat Saiz)", "30fps"),
    FPS_60(60, "60 FPS (Lebih Licin)", "60fps");

    companion object {
        fun fromName(name: String?): FrameRate =
            entries.firstOrNull { it.name == name } ?: FPS_30
    }
}

enum class VideoBitrate(
    val bps: Int,
    val label: String
) {
    AUTO(0, "Auto (Seimbang)"),
    MEDIUM(6_000_000, "Sederhana (6 Mbps)"),
    HIGH(12_000_000, "Tinggi (12 Mbps)");

    companion object {
        fun fromName(name: String?): VideoBitrate =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class VideoOrientation(val label: String) {
    AUTO("Auto (Ikut Posisi Semasa)"),
    PORTRAIT("Potret"),
    LANDSCAPE("Landskap");

    companion object {
        fun fromName(name: String?): VideoOrientation =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class AudioSourceMode(
    val label: String,
    val shortLabel: String,
    val description: String,
    val requiresMicPermission: Boolean,
    val requiresAndroid10: Boolean
) {
    NONE(
        label = "Senyap (Tiada Audio)",
        shortLabel = "Senyap",
        description = "Rakam paparan skrin sahaja tanpa bunyi.",
        requiresMicPermission = false,
        requiresAndroid10 = false
    ),
    MIC(
        label = "Mikrofon (Suara Luar)",
        shortLabel = "Mikrofon",
        description = "Tangkap suara melalui mikrofon telefon.",
        requiresMicPermission = true,
        requiresAndroid10 = false
    ),
    INTERNAL(
        label = "Audio Dalaman (Internal)",
        shortLabel = "Internal",
        description = "Sedut bunyi sistem, permainan, atau video (Android 10+).",
        requiresMicPermission = true,
        requiresAndroid10 = true
    ),
    MIC_AND_INTERNAL(
        label = "Mic + Audio Dalaman",
        shortLabel = "Mic + Internal",
        description = "Gabung suara mikrofon dan bunyi sistem serentak (Android 10+).",
        requiresMicPermission = true,
        requiresAndroid10 = true
    );

    companion object {
        fun fromName(name: String?): AudioSourceMode =
            entries.firstOrNull { it.name == name } ?: INTERNAL
    }
}

enum class CountdownOption(
    val seconds: Int,
    val label: String,
    val shortLabel: String
) {
    NONE(0, "Tiada", "0s"),
    SEC_3(3, "3 Saat", "3s"),
    SEC_5(5, "5 Saat", "5s");

    companion object {
        fun fromName(name: String?): CountdownOption =
            entries.firstOrNull { it.name == name } ?: SEC_3
    }
}

data class RecorderSettings(
    val language: AppLanguage = AppLanguage.BM,
    val resolution: VideoResolution = VideoResolution.FHD_1080,
    val frameRate: FrameRate = FrameRate.FPS_30,
    val bitrate: VideoBitrate = VideoBitrate.AUTO,
    val orientation: VideoOrientation = VideoOrientation.AUTO,
    val audioMode: AudioSourceMode = AudioSourceMode.INTERNAL,
    val countdown: CountdownOption = CountdownOption.SEC_3,
    val autoMinimize: Boolean = true,
    val floatingButtonEnabled: Boolean = true,
    val hideFloatingWhileRecording: Boolean = false,
    val invisibleDoubleTapStop: Boolean = true,
    val stopOnScreenOff: Boolean = false,
    val lastUpdateCheckMs: Long = 0L
)

enum class RecordingStatus {
    IDLE,
    COUNTDOWN,
    RECORDING,
    PAUSED,
    STOPPING
}

data class RecordingUiState(
    val status: RecordingStatus = RecordingStatus.IDLE,
    val countdownRemaining: Int = 0,
    val elapsedMs: Long = 0L,
    val estimatedSizeBytes: Long = 0L,
    val activeAudioMode: AudioSourceMode = AudioSourceMode.NONE,
    val lastSavedName: String? = null,
    val errorMessage: String? = null
)

data class RecordingItem(
    val id: Long,
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long
)
