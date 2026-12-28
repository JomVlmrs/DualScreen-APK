package com.example.capture

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import android.view.Surface
import java.io.File
import java.nio.ByteBuffer
import java.util.Arrays
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real OBS-grade MediaCodec + Multi-Bus AudioRecord (Mic/Aux + Android AudioPlaybackCapture) +
 * DSP Filter Chain (Sync Offset, Noise Gate, Compressor, Mono Downmix, Soft Limiter) + MediaMuxer engine.
 */
class MediaCodecRecorderEngine(
    private val context: Context,
    private val outputUri: Uri,
    private val outputPfd: ParcelFileDescriptor?,
    private val width: Int,
    private val height: Int,
    private val fps: Int,
    private val videoBitrateMbps: Int,
    private val audioBitrateKbps: Int,
    private val requestedSampleRate: Int,
    private val encoderPreference: String,
    private val keyframeIntervalSec: Int = 2,
    private val includeMic: Boolean,
    private val includeInternalAudio: Boolean = false,
    private val requestedStereo: Boolean = true,
    private val mediaProjection: MediaProjection? = null,
    private val preferredMicDevice: AudioDeviceInfo? = null
) {
    var resolvedEncoderLabel: String = "H.264 AVC"
        private set

    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var micRecord: AudioRecord? = null
    private var sysRecord: AudioRecord? = null
    private var inputSurface: Surface? = null
    private var muxer: MediaMuxer? = null
    private var fallbackTempFile: File? = null

    private val muxerLock = Object()
    private var videoTrackIndex: Int = -1
    private var audioTrackIndex: Int = -1

    @Volatile
    private var muxerStarted: Boolean = false

    @Volatile
    private var stopRequested: Boolean = false

    @Volatile
    private var isPaused: Boolean = false

    @Volatile
    private var pauseStartedNs: Long = 0L

    @Volatile
    private var pausedDurationUs: Long = 0L

    private var firstVideoPtsUs: Long = -1L
    private var lastVideoPtsUs: Long = -1L
    private var lastAudioPtsUs: Long = -1L
    private var videoSamplesWritten: Long = 0L
    private var audioTrackEnabled: Boolean = false
    private var actualSampleRate: Int = requestedSampleRate
    private var encodedChannelCount: Int = 2

    private var videoThread: Thread? = null
    private var audioThread: Thread? = null

    private var smoothedMicPeak: Float = 0f
    private var smoothedSysPeakL: Float = 0f
    private var smoothedSysPeakR: Float = 0f
    private var smoothedMasterPeakL: Float = 0f
    private var smoothedMasterPeakR: Float = 0f

    @SuppressLint("MissingPermission")
    fun prepare(): Surface {
        val useHevc = (encoderPreference.contains("265") || encoderPreference.contains("HEVC")) &&
            DeviceCapabilities.supportsHevcEncoder()

        val videoMime = if (useHevc) {
            resolvedEncoderLabel = "H.265 HEVC"
            MediaFormat.MIMETYPE_VIDEO_HEVC
        } else {
            resolvedEncoderLabel = "H.264 AVC"
            MediaFormat.MIMETYPE_VIDEO_AVC
        }

        val vCodec = createAndConfigureVideoCodec(videoMime)
        videoEncoder = vCodec
        val surface = vCodec.createInputSurface()
        inputSurface = surface

        audioTrackEnabled = if (includeMic || includeInternalAudio) {
            setupAudioCaptureAndCodec()
        } else {
            false
        }

        muxer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && outputPfd != null) {
            MediaMuxer(outputPfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        } else {
            val tmp = File.createTempFile("ds_rec_", ".mp4", context.cacheDir)
            fallbackTempFile = tmp
            MediaMuxer(tmp.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        }

        return surface
    }

    private fun createAndConfigureVideoCodec(mime: String): MediaCodec {
        val codec = runCatching { MediaCodec.createEncoderByType(mime) }.getOrElse {
            resolvedEncoderLabel = "H.264 AVC"
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        }

        val formatWithCbr = MediaFormat.createVideoFormat(mime, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, videoBitrateMbps * 1_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, keyframeIntervalSec.coerceIn(1, 5))
            setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)
        }

        try {
            codec.configure(formatWithCbr, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        } catch (_: Exception) {
            val basicFormat = MediaFormat.createVideoFormat(mime, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, videoBitrateMbps * 1_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, keyframeIntervalSec.coerceIn(1, 5))
            }
            codec.configure(basicFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        }
        return codec
    }

    @SuppressLint("MissingPermission")
    private fun setupAudioCaptureAndCodec(): Boolean {
        val candidateRates = listOf(requestedSampleRate, 48000, 44100).distinct()
        var chosenRate = 48000
        var minMicBuf = -1
        for (rate in candidateRates) {
            val size = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (size > 0) {
                chosenRate = rate
                minMicBuf = size
                break
            }
        }
        if (minMicBuf <= 0) return false
        actualSampleRate = chosenRate

        val bufferSize = (minMicBuf * 2).coerceAtLeast(4096)

        if (includeMic) {
            val record = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    chosenRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
            }.getOrNull()
            if (record != null && record.state == AudioRecord.STATE_INITIALIZED) {
                if (preferredMicDevice != null) {
                    runCatching { record.setPreferredDevice(preferredMicDevice) }
                }
                micRecord = record
            } else {
                runCatching { record?.release() }
            }
        }

        val mp = mediaProjection
        if (includeInternalAudio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && mp != null) {
            val playbackRecord = runCatching {
                val cfg = AudioPlaybackCaptureConfiguration.Builder(mp)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .excludeUid(Process.myUid())
                    .build()

                val minSysBuf = AudioRecord.getMinBufferSize(
                    chosenRate,
                    AudioFormat.CHANNEL_IN_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                val fmt = AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(chosenRate)
                    .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                    .build()

                AudioRecord.Builder()
                    .setAudioFormat(fmt)
                    .setBufferSizeInBytes(minSysBuf * 2)
                    .setAudioPlaybackCaptureConfig(cfg)
                    .build()
            }.getOrNull()

            if (playbackRecord != null && playbackRecord.state == AudioRecord.STATE_INITIALIZED) {
                sysRecord = playbackRecord
            } else {
                runCatching { playbackRecord?.release() }
            }
        }

        if (micRecord == null && sysRecord == null) {
            return false
        }

        val targetChannels = if (requestedStereo) 2 else 1
        var aCodec = tryCreateAudioCodec(chosenRate, targetChannels, bufferSize)
        if (aCodec != null) {
            encodedChannelCount = targetChannels
        } else if (targetChannels == 2) {
            aCodec = tryCreateAudioCodec(chosenRate, 1, bufferSize)
            if (aCodec != null) encodedChannelCount = 1
        }

        if (aCodec == null) {
            runCatching { micRecord?.release() }
            runCatching { sysRecord?.release() }
            micRecord = null
            sysRecord = null
            return false
        }

        audioEncoder = aCodec
        return true
    }

    private fun tryCreateAudioCodec(sampleRate: Int, channelCount: Int, bufferSize: Int): MediaCodec? {
        val aFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channelCount).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, audioBitrateKbps * 1000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, maxOf(16384, bufferSize * 4))
        }
        return runCatching {
            MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
        }.getOrNull()
    }

    fun start() {
        stopRequested = false
        videoEncoder?.start()
        if (audioTrackEnabled) {
            audioEncoder?.start()
            micRecord?.startRecording()
            sysRecord?.startRecording()
        }

        CaptureStateHolder.update {
            it.copy(
                isMicActive = micRecord != null,
                isSysAudioActive = sysRecord != null
            )
        }

        videoThread = Thread({ runVideoDrainLoop() }, "DualScreen-VideoEnc").apply { start() }
        if (audioTrackEnabled) {
            audioThread = Thread({ runAudioLoop() }, "DualScreen-AudioEnc").apply { start() }
        }
    }

    fun setPaused(paused: Boolean) {
        if (isPaused == paused) return
        if (paused) {
            pauseStartedNs = System.nanoTime()
            isPaused = true
        } else {
            val deltaUs = ((System.nanoTime() - pauseStartedNs) / 1000L).coerceAtLeast(0L)
            pausedDurationUs += deltaUs
            isPaused = false
            runCatching {
                videoEncoder?.setParameters(
                    Bundle().apply {
                        putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0)
                    }
                )
            }
        }
    }

    fun stopAndRelease(): Boolean {
        stopRequested = true

        if (isPaused) {
            val deltaUs = ((System.nanoTime() - pauseStartedNs) / 1000L).coerceAtLeast(0L)
            pausedDurationUs += deltaUs
            isPaused = false
        }

        runCatching { videoEncoder?.signalEndOfInputStream() }
        synchronized(muxerLock) {
            muxerLock.notifyAll()
        }

        runCatching { audioThread?.join(2500L) }
        runCatching { videoThread?.join(2500L) }
        audioThread = null
        videoThread = null

        runCatching { micRecord?.stop() }
        runCatching { micRecord?.release() }
        micRecord = null

        runCatching { sysRecord?.stop() }
        runCatching { sysRecord?.release() }
        sysRecord = null

        runCatching { audioEncoder?.stop() }
        runCatching { audioEncoder?.release() }
        audioEncoder = null

        runCatching { videoEncoder?.stop() }
        runCatching { videoEncoder?.release() }
        videoEncoder = null

        runCatching { inputSurface?.release() }
        inputSurface = null

        val hadFrames = muxerStarted && videoSamplesWritten > 0L
        synchronized(muxerLock) {
            muxer?.let { m ->
                if (muxerStarted) {
                    runCatching { m.stop() }
                }
                runCatching { m.release() }
            }
            muxer = null
            muxerStarted = false
        }

        fallbackTempFile?.let { tmp ->
            if (hadFrames && tmp.exists() && tmp.length() > 0L) {
                runCatching {
                    context.contentResolver.openOutputStream(outputUri)?.use { out ->
                        tmp.inputStream().use { input -> input.copyTo(out) }
                    }
                }
            }
            runCatching { tmp.delete() }
            fallbackTempFile = null
        }

        return hadFrames
    }

    private fun runVideoDrainLoop() {
        val codec = videoEncoder ?: return
        val bufferInfo = MediaCodec.BufferInfo()

        while (!stopRequested) {
            if (drainCodecOnce(codec, bufferInfo, isVideo = true, timeoutUs = 10_000L)) {
                break
            }
        }

        val deadlineMs = SystemClock.elapsedRealtime() + 1800L
        while (SystemClock.elapsedRealtime() < deadlineMs) {
            val eos = drainCodecOnce(codec, bufferInfo, isVideo = true, timeoutUs = 10_000L)
            if (eos) break
        }
    }

    private fun runAudioLoop() {
        val codec = audioEncoder ?: return
        val mRec = micRecord
        val sRec = sysRecord
        val bufferInfo = MediaCodec.BufferInfo()

        val chunkFrames = 1024
        val micRaw = ShortArray(chunkFrames)
        val sysRawStereo = ShortArray(chunkFrames * 2)
        val mixFloatL = FloatArray(chunkFrames)
        val mixFloatR = FloatArray(chunkFrames)
        val pcmBytes = ByteArray(chunkFrames * encodedChannelCount * 2)

        // Sync-offset delay ring buffer (up to 500ms) for Mic / System alignment
        val maxDelaySamples = (actualSampleRate / 2).coerceAtLeast(chunkFrames)
        val micDelayRing = FloatArray(maxDelaySamples)
        var micRingWriteIdx = 0

        var totalSamplesPerChannelEncoded = 0L
        var lastMeterPostMs = 0L
        // OBS-compatible Voice DSP plugin state (80Hz High-Pass + Presence Shelf + Auto-Duck)
        var micHpPrevIn = 0f
        var micHpPrevOut = 0f
        var micLpState = 0f
        var duckGainSmoothed = 1.0f

        while (!stopRequested) {
            var frameCount = chunkFrames
            var hasMicSamples = false
            var hasSysSamples = false

            if (mRec != null) {
                val read = mRec.read(micRaw, 0, chunkFrames)
                if (read <= 0) {
                    drainCodecOnce(codec, bufferInfo, isVideo = false, timeoutUs = 0L)
                    continue
                }
                frameCount = read
                hasMicSamples = true
            }

            if (sRec != null) {
                val sysReadShorts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    sRec.read(sysRawStereo, 0, frameCount * 2, AudioRecord.READ_NON_BLOCKING)
                } else {
                    sRec.read(sysRawStereo, 0, frameCount * 2)
                }
                if (sysReadShorts > 0) {
                    hasSysSamples = true
                    if (sysReadShorts < frameCount * 2) {
                        Arrays.fill(sysRawStereo, sysReadShorts, frameCount * 2, 0.toShort())
                    }
                } else {
                    Arrays.fill(sysRawStereo, 0, frameCount * 2, 0.toShort())
                }
                if (!hasMicSamples && !hasSysSamples) {
                    // Pace silent system-only clock smoothly at ~21ms per 1024 frames
                    SystemClock.sleep((frameCount * 1000L / actualSampleRate).coerceIn(5L, 22L))
                }
            }

            if (isPaused) {
                drainCodecOnce(codec, bufferInfo, isVideo = false, timeoutUs = 0L)
                continue
            }

            val st = CaptureStateHolder.state.value

            // ---- 1. Process Mic / Aux Bus (+ OBS Audio DSP Plugins) ----
            val micMuted = !hasMicSamples || st.isMicMutedQuick || st.isMasterMuted
            val micGain = st.micGain.coerceIn(0f, 1.5f)
            var micSumSq = 0.0
            var micMaxAbs = 0f
            var micSpeechActive = false

            if (micMuted || micGain <= 0.01f) {
                Arrays.fill(mixFloatL, 0, frameCount, 0f)
                Arrays.fill(mixFloatR, 0, frameCount, 0f)
            } else {
                var rawSumSq = 0.0
                for (i in 0 until frameCount) {
                    val s = micRaw[i].toDouble()
                    rawSumSq += s * s
                }
                val rawRms = sqrt(rawSumSq / frameCount)
                micSpeechActive = rawRms > 190.0
                val gateFactor = if (st.micNoiseGate && rawRms < 75.0) 0.08f else 1.0f
                val compGain = if (st.micCompressor && rawRms > 4100.0) {
                    val ratio = (4100.0 + (rawRms - 4100.0) / 3.5) / rawRms
                    (ratio * 1.30).toFloat()
                } else if (st.micCompressor) {
                    1.28f
                } else {
                    1.0f
                }
                val totalMicGain = micGain * gateFactor * compGain
                val delaySamples = ((st.micSyncOffsetMs.coerceIn(0, 500) * actualSampleRate) / 1000)
                    .coerceIn(0, maxDelaySamples - 1)

                for (i in 0 until frameCount) {
                    var sample = micRaw[i] * totalMicGain
                    if (st.voiceHighPassEnabled) {
                        val hp = 0.985f * (micHpPrevOut + sample - micHpPrevIn)
                        micHpPrevIn = sample
                        micHpPrevOut = hp
                        sample = hp
                    }
                    if (st.voiceClarityEqEnabled) {
                        micLpState += 0.14f * (sample - micLpState)
                        sample += (sample - micLpState) * 0.20f
                    }
                    if (st.micLimiter) {
                        sample = softLimit(sample)
                    }
                    micDelayRing[micRingWriteIdx] = sample
                    val delayedSample = if (delaySamples > 0) {
                        val rIdx = (micRingWriteIdx - delaySamples + maxDelaySamples) % maxDelaySamples
                        micDelayRing[rIdx]
                    } else {
                        sample
                    }
                    micRingWriteIdx = (micRingWriteIdx + 1) % maxDelaySamples

                    mixFloatL[i] = delayedSample
                    mixFloatR[i] = delayedSample
                    val a = abs(delayedSample)
                    if (a > micMaxAbs) micMaxAbs = a
                    micSumSq += delayedSample.toDouble() * delayedSample.toDouble()
                }
            }

            // Smooth sidechain auto-ducking target for YouTube storytelling (ducks game audio -8dB while talking)
            val targetDuck = if (st.storytellingAutoDuckEnabled && micSpeechActive && !micMuted) 0.38f else 1.0f
            val duckRate = if (targetDuck < duckGainSmoothed) 0.30f else 0.06f
            duckGainSmoothed += (targetDuck - duckGainSmoothed) * duckRate

            // ---- 2. Process System / Device Audio Bus ----
            val sysMuted = !hasSysSamples || st.isSysMuted || st.isMasterMuted
            val sysGain = st.sysGain.coerceIn(0f, 1.5f)
            var sysSumSqL = 0.0
            var sysSumSqR = 0.0
            var sysMaxL = 0f
            var sysMaxR = 0f

            if (!sysMuted && sysGain > 0.01f) {
                var sysRawSq = 0.0
                for (i in 0 until frameCount) {
                    val l = sysRawStereo[i * 2].toDouble()
                    val r = sysRawStereo[i * 2 + 1].toDouble()
                    sysRawSq += (l * l + r * r) * 0.5
                }
                val sysRms = sqrt(sysRawSq / frameCount)
                val gate = if (st.sysNoiseGate && sysRms < 60.0) 0.08f else 1.0f
                val comp = if (st.sysCompressor && sysRms > 4500.0) {
                    ((4500.0 + (sysRms - 4500.0) / 3.0) / sysRms * 1.25).toFloat()
                } else {
                    1.0f
                }
                val effSysGain = sysGain * gate * comp * duckGainSmoothed

                for (i in 0 until frameCount) {
                    var l = sysRawStereo[i * 2] * effSysGain
                    var r = sysRawStereo[i * 2 + 1] * effSysGain
                    if (st.sysMonoDownmix) {
                        val m = (l + r) * 0.5f
                        l = m
                        r = m
                    }
                    if (st.sysLimiter) {
                        l = softLimit(l)
                        r = softLimit(r)
                    }
                    mixFloatL[i] += l
                    mixFloatR[i] += r
                    val al = abs(l)
                    val ar = abs(r)
                    if (al > sysMaxL) sysMaxL = al
                    if (ar > sysMaxR) sysMaxR = ar
                    sysSumSqL += l.toDouble() * l.toDouble()
                    sysSumSqR += r.toDouble() * r.toDouble()
                }
            }

            // ---- 3. Master Bus Mix, DSP & Encoding ----
            val masterMuted = st.isMasterMuted || st.masterGain <= 0.01f
            val masterGain = if (masterMuted) 0f else st.masterGain.coerceIn(0f, 1.5f)
            val useMonoOut = encodedChannelCount == 1 || st.masterMonoDownmix

            var masterSumSqL = 0.0
            var masterSumSqR = 0.0
            var masterMaxL = 0f
            var masterMaxR = 0f

            for (i in 0 until frameCount) {
                var outL = mixFloatL[i] * masterGain
                var outR = mixFloatR[i] * masterGain
                if (useMonoOut) {
                    val mono = (outL + outR) * 0.5f
                    outL = mono
                    outR = mono
                }
                if (st.masterLimiter) {
                    outL = softLimit(outL)
                    outR = softLimit(outR)
                }
                val sL = outL.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                val sR = outR.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())

                if (encodedChannelCount == 2) {
                    val base = i * 4
                    pcmBytes[base] = (sL and 0xFF).toByte()
                    pcmBytes[base + 1] = ((sL ushr 8) and 0xFF).toByte()
                    pcmBytes[base + 2] = (sR and 0xFF).toByte()
                    pcmBytes[base + 3] = ((sR ushr 8) and 0xFF).toByte()
                } else {
                    val base = i * 2
                    pcmBytes[base] = (sL and 0xFF).toByte()
                    pcmBytes[base + 1] = ((sL ushr 8) and 0xFF).toByte()
                }

                val al = abs(sL).toFloat()
                val ar = abs(sR).toFloat()
                if (al > masterMaxL) masterMaxL = al
                if (ar > masterMaxR) masterMaxR = ar
                masterSumSqL += sL.toDouble() * sL.toDouble()
                masterSumSqR += sR.toDouble() * sR.toDouble()
            }

            val now = SystemClock.elapsedRealtime()
            if (now - lastMeterPostMs >= 90L) {
                lastMeterPostMs = now
                postLiveMultiBusMeters(
                    frameCount = frameCount,
                    micSumSq = micSumSq, micMax = micMaxAbs, micMuted = micMuted,
                    sysSumSqL = sysSumSqL, sysSumSqR = sysSumSqR, sysMaxL = sysMaxL, sysMaxR = sysMaxR, sysMuted = sysMuted,
                    masterSumSqL = masterSumSqL, masterSumSqR = masterSumSqR, masterMaxL = masterMaxL, masterMaxR = masterMaxR
                )
            }

            val byteLen = frameCount * encodedChannelCount * 2
            val frameStrideBytes = encodedChannelCount * 2
            var offset = 0
            while (offset < byteLen && !stopRequested) {
                val inputIndex = codec.dequeueInputBuffer(10_000L)
                if (inputIndex >= 0) {
                    val inputBuf = codec.getInputBuffer(inputIndex)
                    if (inputBuf != null) {
                        inputBuf.clear()
                        val toCopy = minOf(byteLen - offset, inputBuf.remaining())
                        inputBuf.put(pcmBytes, offset, toCopy)
                        val chunkPtsUs = (totalSamplesPerChannelEncoded * 1_000_000L) / actualSampleRate
                        codec.queueInputBuffer(inputIndex, 0, toCopy, chunkPtsUs, 0)
                        totalSamplesPerChannelEncoded += (toCopy / frameStrideBytes)
                        offset += toCopy
                    } else {
                        codec.queueInputBuffer(inputIndex, 0, 0, 0L, 0)
                        break
                    }
                } else {
                    drainCodecOnce(codec, bufferInfo, isVideo = false, timeoutUs = 0L)
                }
            }

            while (!stopRequested) {
                val idx = codec.dequeueOutputBuffer(bufferInfo, 0L)
                if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) break
                handleDequeuedOutput(codec, idx, bufferInfo, isVideo = false)
            }
        }

        val eosIndex = runCatching { codec.dequeueInputBuffer(20_000L) }.getOrDefault(-1)
        if (eosIndex >= 0) {
            val eosPtsUs = (totalSamplesPerChannelEncoded * 1_000_000L) / actualSampleRate
            runCatching {
                codec.queueInputBuffer(
                    eosIndex,
                    0,
                    0,
                    eosPtsUs,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                )
            }
        }

        val deadlineMs = SystemClock.elapsedRealtime() + 800L
        while (SystemClock.elapsedRealtime() < deadlineMs) {
            if (drainCodecOnce(codec, bufferInfo, isVideo = false, timeoutUs = 10_000L)) {
                break
            }
        }
    }

    private fun softLimit(sample: Float): Float {
        val norm = sample / 32767.0f
        return if (abs(norm) <= 0.85f) {
            sample
        } else {
            (tanh(norm.toDouble()) * 32100.0).toFloat()
        }
    }

    private fun postLiveMultiBusMeters(
        frameCount: Int,
        micSumSq: Double,
        micMax: Float,
        micMuted: Boolean,
        sysSumSqL: Double,
        sysSumSqR: Double,
        sysMaxL: Float,
        sysMaxR: Float,
        sysMuted: Boolean,
        masterSumSqL: Double,
        masterSumSqR: Double,
        masterMaxL: Float,
        masterMaxR: Float
    ) {
        val micRms = sqrt(micSumSq / frameCount)
        val micDb = if (!micMuted && micRms > 1.0) (20.0 * log10(micRms / 32767.0)).toFloat().coerceIn(-60f, 0f) else -60f
        val micNorm = if (micMuted) 0f else ((micDb + 60f) / 60f).coerceIn(0f, 1f)
        val micPeakNorm = if (!micMuted && micMax > 1f) (((20.0 * log10(micMax / 32767.0)).toFloat() + 60f) / 60f).coerceIn(0f, 1f) else 0f
        smoothedMicPeak = if (micMuted) 0f else if (micPeakNorm > smoothedMicPeak) micPeakNorm else smoothedMicPeak * 0.90f
        val micSigStatus = when {
            micMuted -> SignalStatus.OFF
            micPeakNorm >= 0.93f -> SignalStatus.CLIPPING
            micNorm >= 0.14f -> SignalStatus.ACTIVE
            else -> SignalStatus.SILENCE
        }

        val sysNormL = if (sysMuted) 0f else rmsToNorm(sqrt(sysSumSqL / frameCount))
        val sysNormR = if (sysMuted) 0f else rmsToNorm(sqrt(sysSumSqR / frameCount))
        val sysPeakL = if (sysMuted) 0f else peakToNorm(sysMaxL)
        val sysPeakR = if (sysMuted) 0f else peakToNorm(sysMaxR)
        smoothedSysPeakL = if (sysMuted) 0f else if (sysPeakL > smoothedSysPeakL) sysPeakL else smoothedSysPeakL * 0.90f
        smoothedSysPeakR = if (sysMuted) 0f else if (sysPeakR > smoothedSysPeakR) sysPeakR else smoothedSysPeakR * 0.90f
        val sysRmsAvg = sqrt(((sysSumSqL + sysSumSqR) * 0.5) / frameCount)
        val sysDb = if (!sysMuted && sysRmsAvg > 1.0) (20.0 * log10(sysRmsAvg / 32767.0)).toFloat().coerceIn(-60f, 0f) else -60f

        val mNormL = rmsToNorm(sqrt(masterSumSqL / frameCount))
        val mNormR = rmsToNorm(sqrt(masterSumSqR / frameCount))
        val mPeakL = peakToNorm(masterMaxL)
        val mPeakR = peakToNorm(masterMaxR)
        smoothedMasterPeakL = if (mPeakL > smoothedMasterPeakL) mPeakL else smoothedMasterPeakL * 0.90f
        smoothedMasterPeakR = if (mPeakR > smoothedMasterPeakR) mPeakR else smoothedMasterPeakR * 0.90f
        val mRmsAvg = sqrt(((masterSumSqL + masterSumSqR) * 0.5) / frameCount)
        val mDb = if (mRmsAvg > 1.0) (20.0 * log10(mRmsAvg / 32767.0)).toFloat().coerceIn(-60f, 0f) else -60f

        CaptureStateHolder.update {
            it.copy(
                micDbNormalized = micNorm,
                micLeftNormalized = micNorm,
                micRightNormalized = micNorm,
                micPeakNormalized = smoothedMicPeak,
                micPeakLeftNormalized = smoothedMicPeak,
                micPeakRightNormalized = smoothedMicPeak,
                micDbValue = micDb,
                signalStatus = micSigStatus,
                sysLeftNormalized = sysNormL,
                sysRightNormalized = sysNormR,
                sysPeakLeftNormalized = smoothedSysPeakL,
                sysPeakRightNormalized = smoothedSysPeakR,
                sysDbValue = sysDb,
                masterLeftNormalized = mNormL,
                masterRightNormalized = mNormR,
                masterPeakLeftNormalized = smoothedMasterPeakL,
                masterPeakRightNormalized = smoothedMasterPeakR,
                masterDbValue = mDb
            )
        }
    }

    private fun rmsToNorm(rms: Double): Float {
        if (rms <= 1.0) return 0f
        val db = (20.0 * log10(rms / 32767.0)).toFloat().coerceIn(-60f, 0f)
        return ((db + 60f) / 60f).coerceIn(0f, 1f)
    }

    private fun peakToNorm(peak: Float): Float {
        if (peak <= 1f) return 0f
        val db = (20.0 * log10(peak / 32767.0)).toFloat().coerceIn(-60f, 0f)
        return ((db + 60f) / 60f).coerceIn(0f, 1f)
    }

    private fun drainCodecOnce(
        codec: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        isVideo: Boolean,
        timeoutUs: Long
    ): Boolean {
        val outIndex = runCatching { codec.dequeueOutputBuffer(bufferInfo, timeoutUs) }
            .getOrDefault(MediaCodec.INFO_TRY_AGAIN_LATER)
        if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
            return false
        }
        return handleDequeuedOutput(codec, outIndex, bufferInfo, isVideo)
    }

    private fun handleDequeuedOutput(
        codec: MediaCodec,
        outIndex: Int,
        bufferInfo: MediaCodec.BufferInfo,
        isVideo: Boolean
    ): Boolean {
        if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            val newFormat = codec.outputFormat
            synchronized(muxerLock) {
                val m = muxer
                if (m != null) {
                    if (isVideo && videoTrackIndex < 0) {
                        videoTrackIndex = m.addTrack(newFormat)
                    } else if (!isVideo && audioTrackIndex < 0) {
                        audioTrackIndex = m.addTrack(newFormat)
                    }
                    if (!muxerStarted && videoTrackIndex >= 0 && (!audioTrackEnabled || audioTrackIndex >= 0)) {
                        m.start()
                        muxerStarted = true
                        muxerLock.notifyAll()
                    }
                }
            }
            return false
        }

        if (outIndex < 0) return false

        val encodedData: ByteBuffer? = codec.getOutputBuffer(outIndex)
        val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
        val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0

        if (!isConfig && bufferInfo.size > 0 && encodedData != null && !(isVideo && isPaused)) {
            encodedData.position(bufferInfo.offset)
            encodedData.limit(bufferInfo.offset + bufferInfo.size)

            synchronized(muxerLock) {
                while (!muxerStarted && !stopRequested) {
                    runCatching { muxerLock.wait(25L) }
                }
                val m = muxer
                val trackIdx = if (isVideo) videoTrackIndex else audioTrackIndex
                if (muxerStarted && m != null && trackIdx >= 0) {
                    if (isVideo) {
                        if (firstVideoPtsUs < 0L) {
                            firstVideoPtsUs = bufferInfo.presentationTimeUs
                        }
                        val rebased = (bufferInfo.presentationTimeUs - firstVideoPtsUs - pausedDurationUs)
                            .coerceAtLeast(0L)
                        val monotonic = maxOf(lastVideoPtsUs + 1L, rebased)
                        lastVideoPtsUs = monotonic
                        bufferInfo.presentationTimeUs = monotonic
                        runCatching {
                            m.writeSampleData(trackIdx, encodedData, bufferInfo)
                            videoSamplesWritten++
                        }
                    } else {
                        val monotonic = maxOf(lastAudioPtsUs + 1L, bufferInfo.presentationTimeUs.coerceAtLeast(0L))
                        lastAudioPtsUs = monotonic
                        bufferInfo.presentationTimeUs = monotonic
                        runCatching {
                            m.writeSampleData(trackIdx, encodedData, bufferInfo)
                        }
                    }
                }
            }
        }

        runCatching { codec.releaseOutputBuffer(outIndex, false) }
        return isEos
    }
}
