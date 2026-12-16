package com.muzrc.screencopy.data

enum class AppLanguage(
    val code: String,
    val displayName: String,
    val shortLabel: String
) {
    BM("ms", "Bahasa Melayu", "BM"),
    EN("en", "English", "EN");

    companion object {
        fun fromName(name: String?): AppLanguage =
            entries.firstOrNull { it.name == name } ?: BM
    }
}

data class AppStrings(
    // Common
    val back: String,
    val close: String,
    val cancel: String,
    val delete: String,
    val refresh: String,
    val settings: String,
    val ready: String,

    // Home Screen
    val floatingChipOn: String,
    val floatingChipOff: String,
    val savedBannerPrefix: String,
    val recentRecordingsTitle: (Int) -> String,
    val emptyRecordingsTitle: String,
    val emptyRecordingsBody: (String) -> String,
    val statusCountdown: (Int) -> String,
    val statusRecording: String,
    val statusPaused: String,
    val statusStopping: String,
    val estimateSize: (String) -> String,
    val playAction: String,
    val shareAction: String,
    val deleteAction: String,
    val deleteDialogTitle: String,
    val deleteDialogMessage: (String) -> String,
    val startRecording: String,
    val cancelCountdown: (Int) -> String,
    val pause: String,
    val resume: String,
    val stop: String,
    val savingVideo: String,
    val chooseAudioTitle: String,
    val drmAudioNote: String,
    val requiresAndroid10: String,

    // Settings Screen
    val settingsTitle: String,
    val sectionLanguage: String,
    val bilingualSwitchTitle: String,
    val bilingualSwitchSubtitle: String,
    val sectionVideo: String,
    val resolutionTitle: String,
    val fpsTitle: String,
    val bitrateTitle: String,
    val orientationTitle: String,
    val sectionAudioBehavior: String,
    val audioSourceTitle: String,
    val countdownTitle: String,
    val autoMinimizeTitle: String,
    val autoMinimizeSubtitle: String,
    val floatingButtonTitle: String,
    val floatingButtonSubtitle: String,
    val hideFloatingTitle: String,
    val hideFloatingSubtitle: String,
    val invisibleDoubleTapTitle: String,
    val invisibleDoubleTapSubtitle: String,
    val stopOnScreenOffTitle: String,
    val stopOnScreenOffSubtitle: String,
    val sectionStoragePermissions: String,
    val videoFolderTitle: String,
    val permNotifications: String,
    val permMicrophone: String,
    val permOverlay: String,
    val permInstallApk: String,
    val permGranted: String,
    val permAllowAction: String,
    val sectionErrorLog: String,
    val errorLogTitle: String,
    val errorLogEmpty: String,
    val errorLogCount: (Int) -> String,
    val viewLogButton: String,
    val copyLogButton: String,
    val clearLogButton: String,
    val logDialogTitle: String,
    val sectionAppUpdate: String,
    val currentVersionLabel: (String) -> String,
    val lastCheckedLabel: (String) -> String,
    val checkUpdateButton: String,
    val checkingUpdateButton: String,
    val newVersionLabel: (String) -> String,
    val downloadUpdateButton: String,
    val downloadingVersionLabel: (String) -> String,
    val backgroundDownloadNote: String,
    val apkReadyBanner: (String) -> String,
    val installApkButton: String,
    val deleteDownloadedDesc: String,
    val dialogResolutionTitle: String,
    val dialogFpsTitle: String,
    val dialogBitrateTitle: String,
    val dialogOrientationTitle: String,
    val dialogAudioTitle: String,
    val dialogCountdownTitle: String,
    val footerCredit: (String, Int) -> String,

    // MainActivity Toasts & Intents
    val toastMicRequired: (String) -> String,
    val toastOverlayRequired: String,
    val toastInstallPermRequired: String,
    val toastApkNotFound: String,
    val toastInstallerFailed: String,
    val toastNoVideoPlayer: String,
    val toastLogCopied: String,
    val toastLogCleared: String,
    val toastDoubleTapStopped: String,
    val shareRecordingChooser: String,

    // Floating Overlay & Notification
    val floatingStart: String,
    val floatingStop: String,
    val floatingPause: String,
    val floatingResume: String,
    val floatingClose: String,
    val floatingSaving: String,
    val floatingNotifTitle: String,
    val floatingNotifText: String,
    val floatingNotifHideAction: String,
    val floatingChannelName: String,
    val floatingChannelDesc: String,

    // ScreenRecordService Notifications & Errors
    val recPreparingTitle: String,
    val recPreparingText: String,
    val recCountdownTitle: (Int) -> String,
    val recCountdownText: String,
    val recLivePaused: String,
    val recLiveRecording: String,
    val recLiveAudioPrefix: (String) -> String,
    val recSavedTitle: String,
    val recErrMissingData: String,
    val recErrProjectionFailed: String,
    val recErrEngineFailed: String,
    val recErrEngineFailedDetail: (String) -> String,
    val recErrTooShort: String,
    val recChannelActiveName: String,
    val recChannelActiveDesc: String,
    val recChannelSavedName: String,
    val recChannelSavedDesc: String,

    // Update System Messages & Notifications
    val updUpToDateDefault: String,
    val updUpToDateWithVersion: (String) -> String,
    val updCheckFailed: String,
    val updReadyStatus: (String) -> String,
    val updCancelledStatus: String,
    val updDeletedStatus: String,
    val updInvalidUrl: String,
    val updDownloadFailed: (String) -> String,
    val updTryAgain: String,
    val updHttpError: (Int) -> String,
    val updEmptyBody: String,
    val updIncompleteDownload: (Long, Long) -> String,
    val updEmptyApk: String,
    val updIntegrityFailed: String,
    val updApkCorrupt: String,
    val updApkSizeInvalid: String,
    val updInstallPermMissing: String,
    val updNotifDownloadingTitle: (String) -> String,
    val updNotifDownloadedOnly: (String) -> String,
    val updNotifReadyTitle: (String) -> String,
    val updNotifReadyText: String,
    val updChannelProgressName: String,
    val updChannelProgressDesc: String,
    val updChannelReadyName: String,
    val updChannelReadyDesc: String,
    val updDefaultNotes: String,
    val updFallbackNotes: (String) -> String
)

object StringsProvider {

    private val malay = AppStrings(
        back = "Kembali",
        close = "Tutup",
        cancel = "Batal",
        delete = "Padam",
        refresh = "Muat Semula",
        settings = "Tetapan",
        ready = "Sedia",

        floatingChipOn = "Terapung: On",
        floatingChipOff = "Terapung: Off",
        savedBannerPrefix = "Disimpan",
        recentRecordingsTitle = { count -> "Rakaman Terkini ($count)" },
        emptyRecordingsTitle = "Belum ada rakaman lagi",
        emptyRecordingsBody = { folder ->
            "Tekan butang Mula Rakam di bawah atau gunakan butang terapung di skrin. Video akan disimpan terus ke $folder."
        },
        statusCountdown = { sec -> "Bermula dalam $sec saat..." },
        statusRecording = "Sedang Merakam",
        statusPaused = "Rakaman Dijeda",
        statusStopping = "Menyimpan Video...",
        estimateSize = { size -> "Anggaran: $size" },
        playAction = "Main",
        shareAction = "Kongsi",
        deleteAction = "Padam",
        deleteDialogTitle = "Padam Rakaman?",
        deleteDialogMessage = { name ->
            "Fail \"$name\" akan dipadam secara kekal daripada storan peranti."
        },
        startRecording = "Mula Rakam",
        cancelCountdown = { sec -> "Batal (${sec}s)" },
        pause = "Jeda",
        resume = "Sambung",
        stop = "Berhenti",
        savingVideo = "Menyimpan Video...",
        chooseAudioTitle = "Pilih Sumber Audio",
        drmAudioNote = "Sesetengah app ber-DRM sekat audio dalaman secara automatik.",
        requiresAndroid10 = "Memerlukan Android 10 ke atas.",

        settingsTitle = "Tetapan",
        sectionLanguage = "Bahasa Aplikasi",
        bilingualSwitchTitle = "Mod Dwibahasa (BM / English)",
        bilingualSwitchSubtitle = "Aktifkan suis untuk tukar paparan aplikasi ke Bahasa Inggeris serta-merta.",
        sectionVideo = "Tetapan Video",
        resolutionTitle = "Resolusi",
        fpsTitle = "Kadar Bingkai (FPS)",
        bitrateTitle = "Kualiti / Bitrate",
        orientationTitle = "Orientasi Skrin",
        sectionAudioBehavior = "Audio & Kelakuan Rakaman",
        audioSourceTitle = "Sumber Audio",
        countdownTitle = "Kiraan Detik (Countdown)",
        autoMinimizeTitle = "Auto-Minimize",
        autoMinimizeSubtitle = "Turun ke latar belakang secara automatik apabila mula rakam dari app.",
        floatingButtonTitle = "Butang Terapung (Floating)",
        floatingButtonSubtitle = "Kekal terapung di skrin supaya senang tekan Mula, Jeda atau Stop dari mana-mana app.",
        hideFloatingTitle = "Sembunyi Butang Masa Rakam",
        hideFloatingSubtitle = "Butang terapung ghaib semasa merakam supaya video 100% bersih dan muncul semula selepas berhenti.",
        invisibleDoubleTapTitle = "Zon Double-Tap Halimunan",
        invisibleDoubleTapSubtitle = "Ketik 2 kali laju pada kedudukan terakhir butang di tepi skrin untuk hentikan rakaman. Jika dimatikan, sentuhan tembus 100%.",
        stopOnScreenOffTitle = "Henti Bila Skrin Padam",
        stopOnScreenOffSubtitle = "Tekan butang kuasa untuk padam skrin bagi menghentikan dan menyimpan rakaman secara automatik.",
        sectionStoragePermissions = "Storan & Status Izin",
        videoFolderTitle = "Folder Simpanan Video",
        permNotifications = "Notifikasi",
        permMicrophone = "Mikrofon / Audio",
        permOverlay = "Papar Atas App Lain (Butang Terapung)",
        permInstallApk = "Pasang APK Kemaskini",
        permGranted = "Lulus",
        permAllowAction = "Benarkan →",
        sectionErrorLog = "Diagnostik & Log Ralat",
        errorLogTitle = "Rekod Log Ralat Aplikasi",
        errorLogEmpty = "Tiada rekod log lagi.",
        errorLogCount = { count -> "$count entri log direkodkan (buka Tetapan untuk salin)." },
        viewLogButton = "Lihat Log",
        copyLogButton = "Salin",
        clearLogButton = "Padam",
        logDialogTitle = "Log Diagnostik ScreenCopy",
        sectionAppUpdate = "Kemaskini Aplikasi",
        currentVersionLabel = { ver -> "Versi Semasa: v$ver" },
        lastCheckedLabel = { time -> "Semak: $time" },
        checkUpdateButton = "Semak Kemaskini",
        checkingUpdateButton = "Menyemak rilis terkini...",
        newVersionLabel = { ver -> "Versi Baru: v$ver" },
        downloadUpdateButton = "Muat Turun Kemaskini",
        downloadingVersionLabel = { ver -> "Memuat turun v$ver" },
        backgroundDownloadNote = "Berjalan di latar belakang walau skrin padam.",
        apkReadyBanner = { ver -> "Fail APK v$ver sedia dipasang" },
        installApkButton = "Pasang APK (Install)",
        deleteDownloadedDesc = "Padam fail muat turun",
        dialogResolutionTitle = "Pilih Resolusi",
        dialogFpsTitle = "Pilih Kadar Bingkai",
        dialogBitrateTitle = "Pilih Kualiti / Bitrate",
        dialogOrientationTitle = "Pilih Orientasi",
        dialogAudioTitle = "Sumber Audio",
        dialogCountdownTitle = "Kiraan Detik Sebelum Rakam",
        footerCredit = { ver, code -> "ScreenCopy v$ver (Build $code) • Musa Bin Sarudin" },

        toastMicRequired = { mode -> "Izin mikrofon diperlukan untuk mod $mode." },
        toastOverlayRequired = "Sila benarkan izin 'Papar atas app lain' untuk butang terapung.",
        toastInstallPermRequired = "Sila benarkan 'Pasang aplikasi tidak diketahui' untuk ScreenCopy.",
        toastApkNotFound = "Fail APK kemaskini tidak dijumpai.",
        toastInstallerFailed = "Gagal membuka pemasang APK.",
        toastNoVideoPlayer = "Tiada pemain video ditemui.",
        toastLogCopied = "Log ralat disalin ke papan keratan.",
        toastLogCleared = "Rekod log ralat telah dikosongkan.",
        toastDoubleTapStopped = "Rakaman dihentikan (Double-Tap).",
        shareRecordingChooser = "Kongsi Rakaman",

        floatingStart = "Mula",
        floatingStop = "Stop",
        floatingPause = "Jeda",
        floatingResume = "Sambung",
        floatingClose = "Tutup",
        floatingSaving = "Simpan",
        floatingNotifTitle = "Butang Terapung ScreenCopy Aktif",
        floatingNotifText = "Ketik butang di skrin untuk mula atau henti rakaman.",
        floatingNotifHideAction = "Tutup Butang",
        floatingChannelName = "Butang Terapung",
        floatingChannelDesc = "Mengekalkan butang terapung ScreenCopy di atas skrin.",

        recPreparingTitle = "Menyediakan rakaman...",
        recPreparingText = "Sila tunggu sebentar",
        recCountdownTitle = { sec -> "Rakaman bermula dalam $sec..." },
        recCountdownText = "Tekan Berhenti untuk batal",
        recLivePaused = "Dijeda",
        recLiveRecording = "Sedang Merakam",
        recLiveAudioPrefix = { label -> "Audio: $label" },
        recSavedTitle = "Rakaman disimpan",
        recErrMissingData = "Data izin rakaman skrin tidak lengkap.",
        recErrProjectionFailed = "Gagal memulakan sesi MediaProjection.",
        recErrEngineFailed = "Enjin rakaman gagal dimulakan pada peranti ini.",
        recErrEngineFailedDetail = { detail -> "Enjin gagal: $detail (Semak Log Ralat di Tetapan)" },
        recErrTooShort = "Rakaman terlalu pendek atau tiada bingkai video sempat disimpan.",
        recChannelActiveName = "Rakaman Skrin Aktif",
        recChannelActiveDesc = "Kawalan dan pemasa semasa rakaman skrin berjalan.",
        recChannelSavedName = "Rakaman Disimpan",
        recChannelSavedDesc = "Makluman apabila fail video selesai disimpan ke Galeri.",

        updUpToDateDefault = "Aplikasi sudah berada pada versi terkini.",
        updUpToDateWithVersion = { ver -> "Anda sudah menggunakan versi terkini (v$ver)." },
        updCheckFailed = "Gagal menyemak kemaskini. Sila pastikan sambungan internet aktif atau rilis sudah tersedia.",
        updReadyStatus = { ver -> "Fail APK v$ver sedia dipasang." },
        updCancelledStatus = "Muat turun dibatalkan.",
        updDeletedStatus = "Fail muat turun kemaskini telah dipadam.",
        updInvalidUrl = "Pautan muat turun APK tidak sah.",
        updDownloadFailed = { err -> "Muat turun terganggu: $err" },
        updTryAgain = "Sila cuba lagi.",
        updHttpError = { code -> "Pelayan memulangkan kod HTTP $code" },
        updEmptyBody = "Kandungan muat turun kosong.",
        updIncompleteDownload = { dl, total -> "Muat turun tidak lengkap ($dl / $total bait)." },
        updEmptyApk = "Fail APK yang dimuat turun kosong.",
        updIntegrityFailed = "Semakan integriti gagal: fail APK rosak atau bukan untuk ScreenCopy.",
        updApkCorrupt = "Fail APK rosak atau tidak sah untuk aplikasi ini.",
        updApkSizeInvalid = "Saiz fail APK tidak sah.",
        updInstallPermMissing = "Izin pemasangan aplikasi tidak diketahui belum dibenarkan.",
        updNotifDownloadingTitle = { ver -> "Memuat turun ScreenCopy v$ver" },
        updNotifDownloadedOnly = { size -> "$size dimuat turun..." },
        updNotifReadyTitle = { ver -> "Kemaskini v$ver sedia" },
        updNotifReadyText = "Tekan untuk buka Tetapan dan pasang APK.",
        updChannelProgressName = "Muat Turun Kemaskini",
        updChannelProgressDesc = "Menunjukkan kemajuan muat turun APK kemaskini di latar belakang.",
        updChannelReadyName = "Kemaskini Sedia Dipasang",
        updChannelReadyDesc = "Makluman apabila fail APK kemaskini selesai dimuat turun.",
        updDefaultNotes = "- Penambahbaikan kestabilan dan prestasi aplikasi.",
        updFallbackNotes = { ver -> "- Kemaskini baharu ScreenCopy v$ver." }
    )

    private val english = AppStrings(
        back = "Back",
        close = "Close",
        cancel = "Cancel",
        delete = "Delete",
        refresh = "Refresh",
        settings = "Settings",
        ready = "Ready",

        floatingChipOn = "Floating: On",
        floatingChipOff = "Floating: Off",
        savedBannerPrefix = "Saved",
        recentRecordingsTitle = { count -> "Recent Recordings ($count)" },
        emptyRecordingsTitle = "No recordings yet",
        emptyRecordingsBody = { folder ->
            "Tap Start Recording below or use the floating button on screen. Videos are saved directly to $folder."
        },
        statusCountdown = { sec -> "Starting in $sec sec..." },
        statusRecording = "Recording",
        statusPaused = "Paused",
        statusStopping = "Saving Video...",
        estimateSize = { size -> "Est: $size" },
        playAction = "Play",
        shareAction = "Share",
        deleteAction = "Delete",
        deleteDialogTitle = "Delete Recording?",
        deleteDialogMessage = { name ->
            "File \"$name\" will be permanently deleted from device storage."
        },
        startRecording = "Start Recording",
        cancelCountdown = { sec -> "Cancel (${sec}s)" },
        pause = "Pause",
        resume = "Resume",
        stop = "Stop",
        savingVideo = "Saving Video...",
        chooseAudioTitle = "Select Audio Source",
        drmAudioNote = "Some DRM-protected apps automatically block internal audio capture.",
        requiresAndroid10 = "Requires Android 10 or higher.",

        settingsTitle = "Settings",
        sectionLanguage = "App Language",
        bilingualSwitchTitle = "Bilingual Switch (BM / English)",
        bilingualSwitchSubtitle = "Turn off to switch back to Bahasa Melayu immediately.",
        sectionVideo = "Video Settings",
        resolutionTitle = "Resolution",
        fpsTitle = "Frame Rate (FPS)",
        bitrateTitle = "Quality / Bitrate",
        orientationTitle = "Screen Orientation",
        sectionAudioBehavior = "Audio & Recording Behavior",
        audioSourceTitle = "Audio Source",
        countdownTitle = "Countdown Timer",
        autoMinimizeTitle = "Auto-Minimize",
        autoMinimizeSubtitle = "Automatically minimize app to background when recording starts.",
        floatingButtonTitle = "Floating Control Button",
        floatingButtonSubtitle = "Stay floating on screen for quick Start, Pause, or Stop from any app.",
        hideFloatingTitle = "Hide Button While Recording",
        hideFloatingSubtitle = "Floating button disappears during recording for a 100% clean video, and reappears when stopped.",
        invisibleDoubleTapTitle = "Invisible Double-Tap Zone",
        invisibleDoubleTapSubtitle = "Double-tap quickly on the button's last edge position to stop recording. Turn off for 100% touch-through.",
        stopOnScreenOffTitle = "Stop When Screen Turns Off",
        stopOnScreenOffSubtitle = "Press the power button to turn off the screen and automatically stop & save the recording.",
        sectionStoragePermissions = "Storage & Permissions",
        videoFolderTitle = "Video Output Folder",
        permNotifications = "Notifications",
        permMicrophone = "Microphone / Audio",
        permOverlay = "Display Over Other Apps (Floating)",
        permInstallApk = "Install Update APKs",
        permGranted = "Granted",
        permAllowAction = "Allow →",
        sectionErrorLog = "Diagnostics & Error Log",
        errorLogTitle = "Application Error Log",
        errorLogEmpty = "No log entries yet.",
        errorLogCount = { count -> "$count log entries recorded (copy and share to diagnose)." },
        viewLogButton = "View Log",
        copyLogButton = "Copy",
        clearLogButton = "Clear",
        logDialogTitle = "ScreenCopy Diagnostic Log",
        sectionAppUpdate = "App Update",
        currentVersionLabel = { ver -> "Current Version: v$ver" },
        lastCheckedLabel = { time -> "Checked: $time" },
        checkUpdateButton = "Check for Updates",
        checkingUpdateButton = "Checking latest release...",
        newVersionLabel = { ver -> "New Version: v$ver" },
        downloadUpdateButton = "Download Update",
        downloadingVersionLabel = { ver -> "Downloading v$ver" },
        backgroundDownloadNote = "Continues downloading in background even with screen off.",
        apkReadyBanner = { ver -> "APK v$ver is ready to install" },
        installApkButton = "Install APK",
        deleteDownloadedDesc = "Delete downloaded file",
        dialogResolutionTitle = "Select Resolution",
        dialogFpsTitle = "Select Frame Rate",
        dialogBitrateTitle = "Select Quality / Bitrate",
        dialogOrientationTitle = "Select Orientation",
        dialogAudioTitle = "Audio Source",
        dialogCountdownTitle = "Countdown Before Recording",
        footerCredit = { ver, code -> "ScreenCopy v$ver (Build $code) • Musa Bin Sarudin" },

        toastMicRequired = { mode -> "Microphone permission is required for $mode mode." },
        toastOverlayRequired = "Please allow 'Display over other apps' for the floating button.",
        toastInstallPermRequired = "Please allow 'Install unknown apps' for ScreenCopy.",
        toastApkNotFound = "Update APK file not found.",
        toastInstallerFailed = "Failed to open APK installer.",
        toastNoVideoPlayer = "No video player found.",
        toastLogCopied = "Error log copied to clipboard.",
        toastLogCleared = "Error log cleared.",
        toastDoubleTapStopped = "Recording stopped (Double-Tap).",
        shareRecordingChooser = "Share Recording",

        floatingStart = "Start",
        floatingStop = "Stop",
        floatingPause = "Pause",
        floatingResume = "Resume",
        floatingClose = "Close",
        floatingSaving = "Saving",
        floatingNotifTitle = "ScreenCopy Floating Button Active",
        floatingNotifText = "Tap the floating button on screen to start or stop recording.",
        floatingNotifHideAction = "Hide Button",
        floatingChannelName = "Floating Control",
        floatingChannelDesc = "Keeps the ScreenCopy floating button active over other apps.",

        recPreparingTitle = "Preparing recording...",
        recPreparingText = "Please wait a moment",
        recCountdownTitle = { sec -> "Recording starts in $sec..." },
        recCountdownText = "Tap Stop to cancel",
        recLivePaused = "Paused",
        recLiveRecording = "Recording",
        recLiveAudioPrefix = { label -> "Audio: $label" },
        recSavedTitle = "Recording saved",
        recErrMissingData = "Screen capture permission data is incomplete.",
        recErrProjectionFailed = "Failed to start MediaProjection session.",
        recErrEngineFailed = "Recording engine failed to start on this device.",
        recErrEngineFailedDetail = { detail -> "Engine failed: $detail (Check Error Log in Settings)" },
        recErrTooShort = "Recording was too short or no video frames were captured.",
        recChannelActiveName = "Active Screen Recording",
        recChannelActiveDesc = "Live timer and controls while screen recording is active.",
        recChannelSavedName = "Recording Saved",
        recChannelSavedDesc = "Notification when a recorded video is saved to Gallery.",

        updUpToDateDefault = "App is already on the latest version.",
        updUpToDateWithVersion = { ver -> "You are already on the latest version (v$ver)." },
        updCheckFailed = "Failed to check for updates. Make sure internet is active or a release is available.",
        updReadyStatus = { ver -> "APK v$ver is ready to install." },
        updCancelledStatus = "Download cancelled.",
        updDeletedStatus = "Downloaded update file deleted.",
        updInvalidUrl = "Invalid APK download URL.",
        updDownloadFailed = { err -> "Download failed: $err" },
        updTryAgain = "Please try again.",
        updHttpError = { code -> "Server returned HTTP $code" },
        updEmptyBody = "Download response body is empty.",
        updIncompleteDownload = { dl, total -> "Incomplete download ($dl / $total bytes)." },
        updEmptyApk = "Downloaded APK file is empty.",
        updIntegrityFailed = "Integrity check failed: APK is corrupted or not for ScreenCopy.",
        updApkCorrupt = "APK file is corrupted or invalid for this app.",
        updApkSizeInvalid = "Invalid APK file size.",
        updInstallPermMissing = "Permission to install unknown apps has not been granted.",
        updNotifDownloadingTitle = { ver -> "Downloading ScreenCopy v$ver" },
        updNotifDownloadedOnly = { size -> "$size downloaded..." },
        updNotifReadyTitle = { ver -> "Update v$ver ready" },
        updNotifReadyText = "Tap to open Settings and install APK.",
        updChannelProgressName = "Update Download",
        updChannelProgressDesc = "Shows background APK update download progress.",
        updChannelReadyName = "Update Ready to Install",
        updChannelReadyDesc = "Notifies when the update APK has finished downloading.",
        updDefaultNotes = "- Stability and performance improvements.",
        updFallbackNotes = { ver -> "- New ScreenCopy v$ver update." }
    )

    fun of(language: AppLanguage): AppStrings = when (language) {
        AppLanguage.BM -> malay
        AppLanguage.EN -> english
    }
}

fun VideoResolution.localizedLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.BM -> label
    AppLanguage.EN -> when (this) {
        VideoResolution.HD_720 -> "720p (HD)"
        VideoResolution.FHD_1080 -> "1080p (FHD)"
        VideoResolution.NATIVE -> "Native Screen"
    }
}

fun VideoResolution.localizedShortLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.BM -> shortLabel
    AppLanguage.EN -> when (this) {
        VideoResolution.HD_720 -> "720p"
        VideoResolution.FHD_1080 -> "1080p"
        VideoResolution.NATIVE -> "Native"
    }
}

fun FrameRate.localizedLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.BM -> label
    AppLanguage.EN -> when (this) {
        FrameRate.FPS_30 -> "30 FPS (Smaller Size)"
        FrameRate.FPS_60 -> "60 FPS (Smoother)"
    }
}

fun VideoBitrate.localizedLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.BM -> label
    AppLanguage.EN -> when (this) {
        VideoBitrate.AUTO -> "Auto (Balanced)"
        VideoBitrate.MEDIUM -> "Medium (6 Mbps)"
        VideoBitrate.HIGH -> "High (12 Mbps)"
    }
}

fun VideoOrientation.localizedLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.BM -> label
    AppLanguage.EN -> when (this) {
        VideoOrientation.AUTO -> "Auto (Follow Current)"
        VideoOrientation.PORTRAIT -> "Portrait"
        VideoOrientation.LANDSCAPE -> "Landscape"
    }
}

fun AudioSourceMode.localizedLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.BM -> label
    AppLanguage.EN -> when (this) {
        AudioSourceMode.NONE -> "Mute (No Audio)"
        AudioSourceMode.MIC -> "Microphone (External)"
        AudioSourceMode.INTERNAL -> "Internal Audio"
        AudioSourceMode.MIC_AND_INTERNAL -> "Mic + Internal Audio"
    }
}

fun AudioSourceMode.localizedShortLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.BM -> shortLabel
    AppLanguage.EN -> when (this) {
        AudioSourceMode.NONE -> "Mute"
        AudioSourceMode.MIC -> "Mic"
        AudioSourceMode.INTERNAL -> "Internal"
        AudioSourceMode.MIC_AND_INTERNAL -> "Mic + Internal"
    }
}

fun AudioSourceMode.localizedDescription(lang: AppLanguage): String = when (lang) {
    AppLanguage.BM -> description
    AppLanguage.EN -> when (this) {
        AudioSourceMode.NONE -> "Record screen video only without sound."
        AudioSourceMode.MIC -> "Capture voice from the device microphone."
        AudioSourceMode.INTERNAL -> "Capture system, game, or media audio (Android 10+)."
        AudioSourceMode.MIC_AND_INTERNAL -> "Mix microphone and internal audio together (Android 10+)."
    }
}

fun CountdownOption.localizedLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.BM -> label
    AppLanguage.EN -> when (this) {
        CountdownOption.NONE -> "None"
        CountdownOption.SEC_3 -> "3 Seconds"
        CountdownOption.SEC_5 -> "5 Seconds"
    }
}
