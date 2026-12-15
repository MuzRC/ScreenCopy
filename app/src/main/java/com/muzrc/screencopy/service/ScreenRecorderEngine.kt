package com.muzrc.screencopy.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.DisplayMetrics
import android.util.Log
import android.view.Surface
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.muzrc.screencopy.data.AudioSourceMode
import com.muzrc.screencopy.data.PreparedVideoOutput
import com.muzrc.screencopy.data.RecorderSettings
import com.muzrc.screencopy.data.VideoBitrate
import com.muzrc.screencopy.data.VideoOrientation
import com.muzrc.screencopy.data.VideoResolution
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class ScreenRecorderEngine(
    private val context: Context,
    private val mediaProjection: MediaProjection,
    private val settings: RecorderSettings,
    private val output: PreparedVideoOutput,
    private val onExternalStop: () -> Unit
) {

    companion object {
        private const val TAG = "ScreenRecorderEngine"
        private const val VIDEO_MIME = MediaFormat.MIMETYPE_VIDEO_AVC
        private const val AUDIO_MIME = MediaFormat.MIMETYPE_AUDIO_AAC
        private const val AUDIO_SAMPLE_RATE = 44100
        private const val AUDIO_BITRATE = 128_000
        private const val IFRAME_INTERVAL_SEC = 1
        private const val TIMEOUT_US = 10_000L
    }

    private val isRunning = AtomicBoolean(false)
    private val isPaused = AtomicBoolean(false)
    private val stopRequested = AtomicBoolean(false)

    private val pauseStartUs = AtomicLong(0L)
    private val totalPausedUs = AtomicLong(0L)
    private val bytesWritten = AtomicLong(0L)
    private val videoFramesWritten = AtomicLong(0L)

    private val muxerLock = Any()
    @Volatile private var muxerStarted = false
    @Volatile private var videoTrackIndex = -1
    @Volatile private var audioTrackIndex = -1
    @Volatile private var audioEnabled = false
    @Volatile private var audioChannelCount = 1

    private var outputPfd: ParcelFileDescriptor? = null
    private var mediaMuxer: MediaMuxer? = null
    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var inputSurface: Surface? = null
    private var virtualDisplay: VirtualDisplay? = null

    private var micRecord: AudioRecord? = null
    private var internalRecord: AudioRecord? = null

    private var videoDrainThread: Thread? = null
    private var audioCaptureThread: Thread? = null
    private var audioDrainThread: Thread? = null

    private var projectionCallback: MediaProjection.Callback? = null

    private var videoWidth = 1080
    private var videoHeight = 1920
    private var screenDensity = 320

    var actualAudioMode: AudioSourceMode = AudioSourceMode.NONE
        private set

    fun start(): Boolean {
        if (!isRunning.compareAndSet(false, true)) return false
        stopRequested.set(false)
        isPaused.set(false)
        totalPausedUs.set(0L)
        pauseStartUs.set(0L)
        bytesWritten.set(0L)
        videoFramesWritten.set(0L)

        try {
            computeDimensions()
            prepareMuxer()
            prepareVideoEncoder()
            prepareAudioPipelineIfNeeded()

            val callback = object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.i(TAG, "MediaProjection stopped by system.")
                    if (isRunning.get() && !stopRequested.get()) {
                        onExternalStop()
                    }
                }
            }
            projectionCallback = callback
            mediaProjection.registerCallback(callback, Handler(Looper.getMainLooper()))

            virtualDisplay = mediaProjection.createVirtualDisplay(
                "ScreenCopyDisplay",
                videoWidth,
                videoHeight,
                screenDensity,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                inputSurface,
                null,
                null
            )

            videoEncoder?.start()
            videoDrainThread = Thread(::runVideoDrainLoop, "ScreenCopy-VideoDrain").apply { start() }

            if (audioEnabled) {
                audioEncoder?.start()
                audioDrainThread = Thread(::runAudioDrainLoop, "ScreenCopy-AudioDrain").apply { start() }
                audioCaptureThread = Thread(::runAudioCaptureLoop, "ScreenCopy-AudioCap").apply { start() }
            }

            return true
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start ScreenRecorderEngine", t)
            stopAndRelease()
            return false
        }
    }

    fun setPaused(paused: Boolean) {
        if (!isRunning.get()) return
        val nowUs = System.nanoTime() / 1000L
        if (paused && isPaused.compareAndSet(false, true)) {
            pauseStartUs.set(nowUs)
        } else if (!paused && isPaused.compareAndSet(true, false)) {
            val start = pauseStartUs.getAndSet(0L)
            if (start > 0L && nowUs > start) {
                totalPausedUs.addAndGet(nowUs - start)
            }
            requestVideoKeyFrame()
        }
    }

    fun getEstimatedBytesWritten(): Long = bytesWritten.get()

    fun hasWrittenMedia(): Boolean = videoFramesWritten.get() > 0L && bytesWritten.get() > 0L

    fun stopAndRelease(): Boolean {
        if (!stopRequested.compareAndSet(false, true)) {
            return hasWrittenMedia()
        }
        isRunning.set(false)
        isPaused.set(false)

        runCatching { videoEncoder?.signalEndOfInputStream() }
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { micRecord?.stop() }
        runCatching { internalRecord?.stop() }

        runCatching { audioCaptureThread?.join(1500) }
        runCatching { audioDrainThread?.join(1500) }
        runCatching { videoDrainThread?.join(2500) }

        audioCaptureThread = null
        audioDrainThread = null
        videoDrainThread = null

        runCatching { micRecord?.release() }
        micRecord = null
        runCatching { internalRecord?.release() }
        internalRecord = null

        runCatching { audioEncoder?.stop() }
        runCatching { audioEncoder?.release() }
        audioEncoder = null

        runCatching { videoEncoder?.stop() }
        runCatching { videoEncoder?.release() }
        videoEncoder = null

        runCatching { inputSurface?.release() }
        inputSurface = null

        synchronized(muxerLock) {
            if (muxerStarted) {
                runCatching { mediaMuxer?.stop() }
                    .onFailure { Log.w(TAG, "MediaMuxer stop warning: ${it.message}") }
            }
            runCatching { mediaMuxer?.release() }
            mediaMuxer = null
            muxerStarted = false
        }

        runCatching { outputPfd?.close() }
        outputPfd = null

        projectionCallback?.let { cb ->
            runCatching { mediaProjection.unregisterCallback(cb) }
        }
        projectionCallback = null
        runCatching { mediaProjection.stop() }

        return hasWrittenMedia()
    }

    private fun computeDimensions() {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val rawW: Int
        val rawH: Int

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            rawW = bounds.width()
            rawH = bounds.height()
            screenDensity = context.resources.displayMetrics.densityDpi
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            rawW = metrics.widthPixels
            rawH = metrics.heightPixels
            screenDensity = metrics.densityDpi
        }

        val currentIsLandscape = rawW > rawH
        val targetLandscape = when (settings.orientation) {
            VideoOrientation.AUTO -> currentIsLandscape
            VideoOrientation.PORTRAIT -> false
            VideoOrientation.LANDSCAPE -> true
        }

        val baseShort = min(rawW, rawH).coerceAtLeast(360)
        val baseLong = max(rawW, rawH).coerceAtLeast(640)
        val aspect = baseLong.toDouble() / baseShort.toDouble()

        val desiredShort = when (settings.resolution) {
            VideoResolution.NATIVE -> baseShort
            else -> min(baseShort, settings.resolution.targetShortEdge)
        }
        val desiredLong = (desiredShort * aspect).roundToInt()

        val w = if (targetLandscape) desiredLong else desiredShort
        val h = if (targetLandscape) desiredShort else desiredLong

        // Pastikan genap gandaan 16 supaya serasi dengan semua encoder perkakasan
        videoWidth = ((w / 16) * 16).coerceAtLeast(320)
        videoHeight = ((h / 16) * 16).coerceAtLeast(320)
    }

    private fun resolveVideoBitrate(): Int {
        if (settings.bitrate != VideoBitrate.AUTO) {
            return settings.bitrate.bps
        }
        val shortEdge = min(videoWidth, videoHeight)
        val isHighFps = settings.frameRate.fps >= 60
        return when {
            shortEdge <= 720 -> if (isHighFps) 7_000_000 else 4_500_000
            shortEdge <= 1080 -> if (isHighFps) 12_000_000 else 8_000_000
            else -> if (isHighFps) 16_000_000 else 11_000_000
        }
    }

    private fun prepareMuxer() {
        mediaMuxer = if (output.mediaStoreUri != null) {
            val pfd = context.contentResolver.openFileDescriptor(output.mediaStoreUri, "rw")
                ?: throw IllegalStateException("Gagal membuka destinasi MediaStore.")
            outputPfd = pfd
            MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        } else {
            val file = output.legacyFile
                ?: throw IllegalStateException("Fail destinasi rakaman tiada.")
            MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        }
    }

    private fun prepareVideoEncoder() {
        val format = MediaFormat.createVideoFormat(VIDEO_MIME, videoWidth, videoHeight).apply {
            setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
            )
            setInteger(MediaFormat.KEY_BIT_RATE, resolveVideoBitrate())
            setInteger(MediaFormat.KEY_FRAME_RATE, settings.frameRate.fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, IFRAME_INTERVAL_SEC)
        }

        val codec = MediaCodec.createEncoderByType(VIDEO_MIME)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        inputSurface = codec.createInputSurface()
        videoEncoder = codec
    }

    @SuppressLint("MissingPermission")
    private fun prepareAudioPipelineIfNeeded() {
        val requested = settings.audioMode
        if (requested == AudioSourceMode.NONE) {
            audioEnabled = false
            actualAudioMode = AudioSourceMode.NONE
            return
        }

        val hasMicPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMicPerm) {
            Log.w(TAG, "Izin RECORD_AUDIO tiada — rakaman diteruskan tanpa audio.")
            audioEnabled = false
            actualAudioMode = AudioSourceMode.NONE
            return
        }

        val canInternal = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val effectiveMode = when (requested) {
            AudioSourceMode.INTERNAL -> if (canInternal) AudioSourceMode.INTERNAL else AudioSourceMode.NONE
            AudioSourceMode.MIC_AND_INTERNAL -> if (canInternal) AudioSourceMode.MIC_AND_INTERNAL else AudioSourceMode.MIC
            AudioSourceMode.MIC -> AudioSourceMode.MIC
            AudioSourceMode.NONE -> AudioSourceMode.NONE
        }

        if (effectiveMode == AudioSourceMode.NONE) {
            audioEnabled = false
            actualAudioMode = AudioSourceMode.NONE
            return
        }

        try {
            val useStereo = effectiveMode == AudioSourceMode.INTERNAL ||
                effectiveMode == AudioSourceMode.MIC_AND_INTERNAL
            audioChannelCount = if (useStereo) 2 else 1

            if (effectiveMode == AudioSourceMode.MIC || effectiveMode == AudioSourceMode.MIC_AND_INTERNAL) {
                val micChannelMask = AudioFormat.CHANNEL_IN_MONO
                val minBuf = AudioRecord.getMinBufferSize(
                    AUDIO_SAMPLE_RATE,
                    micChannelMask,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                val rec = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    AUDIO_SAMPLE_RATE,
                    micChannelMask,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
                if (rec.state == AudioRecord.STATE_INITIALIZED) {
                    micRecord = rec
                } else {
                    rec.release()
                }
            }

            if ((effectiveMode == AudioSourceMode.INTERNAL || effectiveMode == AudioSourceMode.MIC_AND_INTERNAL) &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
            ) {
                val captureConfig = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()

                val audioFormat = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(AUDIO_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                    .build()

                val minBuf = AudioRecord.getMinBufferSize(
                    AUDIO_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(8192)

                val rec = AudioRecord.Builder()
                    .setAudioFormat(audioFormat)
                    .setBufferSizeInBytes(minBuf * 2)
                    .setAudioPlaybackCaptureConfig(captureConfig)
                    .build()

                if (rec.state == AudioRecord.STATE_INITIALIZED) {
                    internalRecord = rec
                } else {
                    rec.release()
                }
            }

            val finalMode = when {
                micRecord != null && internalRecord != null -> AudioSourceMode.MIC_AND_INTERNAL
                internalRecord != null -> AudioSourceMode.INTERNAL
                micRecord != null -> AudioSourceMode.MIC
                else -> AudioSourceMode.NONE
            }

            if (finalMode == AudioSourceMode.NONE) {
                audioEnabled = false
                actualAudioMode = AudioSourceMode.NONE
                return
            }

            audioChannelCount = if (finalMode == AudioSourceMode.MIC) 1 else 2

            val aacFormat = MediaFormat.createAudioFormat(
                AUDIO_MIME,
                AUDIO_SAMPLE_RATE,
                audioChannelCount
            ).apply {
                setInteger(
                    MediaFormat.KEY_AAC_PROFILE,
                    MediaCodecInfo.CodecProfileLevel.AACObjectLC
                )
                setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }

            val codec = MediaCodec.createEncoderByType(AUDIO_MIME)
            codec.configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            audioEncoder = codec
            audioEnabled = true
            actualAudioMode = finalMode
        } catch (t: Throwable) {
            Log.e(TAG, "Gagal sediakan saluran audio, teruskan video sahaja.", t)
            runCatching { micRecord?.release() }
            runCatching { internalRecord?.release() }
            runCatching { audioEncoder?.release() }
            micRecord = null
            internalRecord = null
            audioEncoder = null
            audioEnabled = false
            actualAudioMode = AudioSourceMode.NONE
        }
    }

    private fun tryStartMuxerLocked() {
        if (muxerStarted) return
        val videoReady = videoTrackIndex >= 0
        val audioReady = !audioEnabled || audioTrackIndex >= 0
        if (videoReady && audioReady) {
            mediaMuxer?.start()
            muxerStarted = true
            requestVideoKeyFrame()
        }
    }

    private fun requestVideoKeyFrame() {
        runCatching {
            val params = Bundle().apply {
                putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0)
            }
            videoEncoder?.setParameters(params)
        }
    }

    private fun runVideoDrainLoop() {
        val codec = videoEncoder ?: return
        val bufferInfo = MediaCodec.BufferInfo()
        var basePtsUs = -1L
        var lastWrittenPtsUs = -1L
        var waitingKeyFrameAfterResume = false

        while (true) {
            val outputIndex = try {
                codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
            } catch (t: Throwable) {
                Log.w(TAG, "Video dequeue ended: ${t.message}")
                break
            }

            when {
                outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!isRunning.get() && stopRequested.get()) {
                        // Terus tunggu EOS atau keluar selepas isyarat tamat
                    }
                }

                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        if (videoTrackIndex < 0) {
                            videoTrackIndex = mediaMuxer?.addTrack(codec.outputFormat) ?: -1
                            tryStartMuxerLocked()
                        }
                    }
                }

                outputIndex >= 0 -> {
                    val encodedData = codec.getOutputBuffer(outputIndex)
                    val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                    val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0

                    if (!isConfig && encodedData != null && bufferInfo.size > 0) {
                        if (isPaused.get()) {
                            waitingKeyFrameAfterResume = true
                        } else if (muxerStarted) {
                            val isKeyFrame = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                            if (waitingKeyFrameAfterResume && !isKeyFrame) {
                                // Langkau bingkai bukan keyframe sebaik sambung semula
                            } else {
                                waitingKeyFrameAfterResume = false
                                val adjustedRaw = bufferInfo.presentationTimeUs - totalPausedUs.get()
                                if (basePtsUs < 0L) {
                                    basePtsUs = adjustedRaw
                                }
                                var pts = (adjustedRaw - basePtsUs).coerceAtLeast(0L)
                                if (pts <= lastWrittenPtsUs) {
                                    pts = lastWrittenPtsUs + 1L
                                }
                                lastWrittenPtsUs = pts

                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)

                                val writeInfo = MediaCodec.BufferInfo().apply {
                                    set(bufferInfo.offset, bufferInfo.size, pts, bufferInfo.flags)
                                }

                                synchronized(muxerLock) {
                                    if (muxerStarted && videoTrackIndex >= 0) {
                                        runCatching {
                                            mediaMuxer?.writeSampleData(videoTrackIndex, encodedData, writeInfo)
                                            bytesWritten.addAndGet(bufferInfo.size.toLong())
                                            videoFramesWritten.incrementAndGet()
                                        }
                                    }
                                }
                            }
                        }
                    }

                    codec.releaseOutputBuffer(outputIndex, false)
                    if (isEos) break
                }
            }
        }
    }

    private fun runAudioCaptureLoop() {
        val codec = audioEncoder ?: return
        val mic = micRecord
        val internal = internalRecord

        val samplesPerFrame = 1024
        val outShorts = ShortArray(samplesPerFrame * audioChannelCount)
        val micBuf = ShortArray(samplesPerFrame)
        val internalBuf = ShortArray(samplesPerFrame * 2)
        val outBytes = ByteArray(outShorts.size * 2)
        var totalFramesFed = 0L

        runCatching { mic?.startRecording() }
        runCatching { internal?.startRecording() }

        try {
            while (isRunning.get() && !stopRequested.get()) {
                var validSamples = 0

                when (actualAudioMode) {
                    AudioSourceMode.MIC -> {
                        val read = mic?.read(micBuf, 0, samplesPerFrame) ?: 0
                        if (read > 0) {
                            validSamples = read
                            System.arraycopy(micBuf, 0, outShorts, 0, read)
                        }
                    }

                    AudioSourceMode.INTERNAL -> {
                        val read = internal?.read(internalBuf, 0, samplesPerFrame * 2) ?: 0
                        if (read > 0) {
                            validSamples = read / 2
                            System.arraycopy(internalBuf, 0, outShorts, 0, validSamples * 2)
                        }
                    }

                    AudioSourceMode.MIC_AND_INTERNAL -> {
                        val readInt = internal?.read(internalBuf, 0, samplesPerFrame * 2) ?: 0
                        val readMic = mic?.read(micBuf, 0, samplesPerFrame) ?: 0
                        val framesInt = if (readInt > 0) readInt / 2 else 0
                        val framesMic = if (readMic > 0) readMic else 0
                        validSamples = max(framesInt, framesMic)
                        for (i in 0 until validSamples) {
                            val m = if (i < framesMic) micBuf[i].toInt() else 0
                            val l = if (i < framesInt) internalBuf[i * 2].toInt() else 0
                            val r = if (i < framesInt) internalBuf[i * 2 + 1].toInt() else 0
                            outShorts[i * 2] = (l + m).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                            outShorts[i * 2 + 1] = (r + m).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        }
                    }

                    AudioSourceMode.NONE -> break
                }

                if (validSamples <= 0) {
                    Thread.sleep(5)
                    continue
                }

                if (isPaused.get()) {
                    continue
                }

                val totalShorts = validSamples * audioChannelCount
                val byteCount = totalShorts * 2
                ByteBuffer.wrap(outBytes, 0, byteCount)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asShortBuffer()
                    .put(outShorts, 0, totalShorts)

                val inputIndex = try {
                    codec.dequeueInputBuffer(TIMEOUT_US)
                } catch (_: Throwable) {
                    break
                }

                if (inputIndex >= 0) {
                    val inputBuf = codec.getInputBuffer(inputIndex)
                    if (inputBuf != null) {
                        inputBuf.clear()
                        val copyLen = min(byteCount, inputBuf.remaining())
                        inputBuf.put(outBytes, 0, copyLen)
                        val ptsUs = (totalFramesFed * 1_000_000L) / AUDIO_SAMPLE_RATE
                        codec.queueInputBuffer(inputIndex, 0, copyLen, ptsUs, 0)
                        totalFramesFed += validSamples
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Audio capture loop ended: ${t.message}")
        } finally {
            runCatching {
                val inputIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                if (inputIndex >= 0) {
                    val ptsUs = (totalFramesFed * 1_000_000L) / AUDIO_SAMPLE_RATE
                    codec.queueInputBuffer(
                        inputIndex,
                        0,
                        0,
                        ptsUs,
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                    )
                }
            }
        }
    }

    private fun runAudioDrainLoop() {
        val codec = audioEncoder ?: return
        val bufferInfo = MediaCodec.BufferInfo()
        var lastAudioPtsUs = -1L

        while (true) {
            val outputIndex = try {
                codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
            } catch (t: Throwable) {
                Log.w(TAG, "Audio drain ended: ${t.message}")
                break
            }

            when {
                outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!isRunning.get() && stopRequested.get()) {
                        // Tunggu EOS dari audio capture thread
                    }
                }

                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        if (audioTrackIndex < 0) {
                            audioTrackIndex = mediaMuxer?.addTrack(codec.outputFormat) ?: -1
                            tryStartMuxerLocked()
                        }
                    }
                }

                outputIndex >= 0 -> {
                    val encodedData = codec.getOutputBuffer(outputIndex)
                    val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                    val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0

                    if (!isConfig && encodedData != null && bufferInfo.size > 0 && muxerStarted) {
                        var pts = bufferInfo.presentationTimeUs.coerceAtLeast(0L)
                        if (pts <= lastAudioPtsUs) {
                            pts = lastAudioPtsUs + 1L
                        }
                        lastAudioPtsUs = pts

                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)

                        val writeInfo = MediaCodec.BufferInfo().apply {
                            set(bufferInfo.offset, bufferInfo.size, pts, bufferInfo.flags)
                        }

                        synchronized(muxerLock) {
                            if (muxerStarted && audioTrackIndex >= 0) {
                                runCatching {
                                    mediaMuxer?.writeSampleData(audioTrackIndex, encodedData, writeInfo)
                                    bytesWritten.addAndGet(bufferInfo.size.toLong())
                                }
                            }
                        }
                    }

                    codec.releaseOutputBuffer(outputIndex, false)
                    if (isEos) break
                }
            }
        }
    }
}
