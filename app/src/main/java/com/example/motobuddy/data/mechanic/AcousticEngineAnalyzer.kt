package com.example.motobuddy.data.mechanic

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Base64
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.remote.ApiConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class AcousticAnalysisResult(
    val condition: String,
    val displayName: String,
    val severity: String,
    val confidence: Float,
    val peakFreqHz: Double,
    val spectralCentroidHz: Double,
    val impulseScore: Double,
    val summary: String,
    val recommendedChecks: List<String>,
    val source: String
) {
    /** Converts an acoustic diagnostic scan into a targeted prompt for AI Mechanic chat. */
    fun toMechanicPrompt(): String = when (condition) {
        "VALVE_TAPPET_TICK" -> "engine is making a ticking and tappet noise at idle (${peakFreqHz.toInt()} Hz)"
        "TIMING_CHAIN_RATTLE" -> "timing chain rattle chatter from engine block (${peakFreqHz.toInt()} Hz)"
        "CLUTCH_BEARING_WHINE" -> "clutch bearing whining sound from engine (${peakFreqHz.toInt()} Hz)"
        "EXHAUST_LEAK_MISFIRE" -> "exhaust header gasket leak and engine misfiring at idle"
        else -> "engine acoustic scan shows $displayName (${peakFreqHz.toInt()} Hz) - any checks needed?"
    }
}

/**
 * Acoustic Engine Noise Analyzer (Section 1.1):
 * Records 4 seconds of 16kHz 16-bit mono PCM audio via AudioRecord, streams live
 * waveform amplitude to the UI, and runs spectral + impulse diagnostics on the
 * Python scipy/numpy backend (/analyze-engine-audio) with on-device DFT fallback.
 */
object AcousticEngineAnalyzer {

    private const val SAMPLE_RATE = 16000
    private const val RECORD_SECONDS = 4

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    @SuppressLint("MissingPermission")
    suspend fun recordAndAnalyze(
        context: Context,
        motoModel: String,
        onAmplitudeSample: (Float) -> Unit,
        onProgress: (Float) -> Unit
    ): AcousticAnalysisResult = withContext(Dispatchers.IO) {
        val totalSamples = SAMPLE_RATE * RECORD_SECONDS
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val pcmBuffer = ShortArray(totalSamples)
        var recorded = 0

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )

        try {
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                return@withContext AcousticAnalysisResult(
                    condition = "MIC_ERROR",
                    displayName = "Microphone Unavailable",
                    severity = "ADVISORY",
                    confidence = 0f,
                    peakFreqHz = 0.0,
                    spectralCentroidHz = 0.0,
                    impulseScore = 0.0,
                    summary = "Could not initialize audio hardware. Ensure no other app is locking the microphone.",
                    recommendedChecks = listOf("Check microphone permission and close background call/recorder apps."),
                    source = "hardware"
                )
            }

            recorder.startRecording()
            val chunk = ShortArray(1024)
            while (recorded < totalSamples) {
                val readCount = recorder.read(chunk, 0, min(chunk.size, totalSamples - recorded))
                if (readCount <= 0) break
                System.arraycopy(chunk, 0, pcmBuffer, recorded, readCount)
                recorded += readCount

                var peak = 0
                for (i in 0 until readCount) {
                    val v = abs(chunk[i].toInt())
                    if (v > peak) peak = v
                }
                val normAmp = (peak / 18000f).coerceIn(0.04f, 1f)
                val pct = (recorded.toFloat() / totalSamples.toFloat()).coerceIn(0f, 1f)
                withContext(Dispatchers.Main) {
                    onAmplitudeSample(normAmp)
                    onProgress(pct)
                }
            }
        } finally {
            try {
                recorder.stop()
            } catch (_: Exception) {
            }
            recorder.release()
        }

        val usedSamples = if (recorded > 0) pcmBuffer.copyOf(recorded) else pcmBuffer
        val wavBytes = encodeWav(usedSamples, SAMPLE_RATE)

        // Try Python scipy/numpy FFT backend first
        val remote = tryAnalyzeRemote(context, wavBytes, motoModel)
        if (remote != null) return@withContext remote

        // On-device DSP DFT + impulse fallback
        analyzeLocally(usedSamples, SAMPLE_RATE, motoModel)
    }

    private fun tryAnalyzeRemote(
        context: Context,
        wavBytes: ByteArray,
        motoModel: String
    ): AcousticAnalysisResult? {
        return try {
            val token = AuthManager(context).getAuthToken() ?: return null
            val b64 = Base64.encodeToString(wavBytes, Base64.NO_WRAP)
            val payload = JSONObject().apply {
                put("audioBase64", b64)
                put("motorcycleModel", motoModel)
            }.toString()

            val req = Request.Builder()
                .url("${ApiConstants.BASE_URL}api/v1/mechanic/analyze_audio.php")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val root = JSONObject(resp.body?.string().orEmpty())
                if (!root.optBoolean("success")) return null
                val d = root.optJSONObject("data") ?: return null
                val checksArr = d.optJSONArray("recommendedChecks")
                val checks = buildList {
                    if (checksArr != null) {
                        for (i in 0 until checksArr.length()) {
                            add(checksArr.optString(i))
                        }
                    }
                }
                AcousticAnalysisResult(
                    condition = d.optString("condition", "HEALTHY_IDLE"),
                    displayName = d.optString("displayName", "Engine Idle Analysis"),
                    severity = d.optString("severity", "OPTIMAL"),
                    confidence = d.optDouble("confidence", 0.78).toFloat(),
                    peakFreqHz = d.optDouble("peakFreqHz", 0.0),
                    spectralCentroidHz = d.optDouble("spectralCentroidHz", 0.0),
                    impulseScore = d.optDouble("impulseScore", 0.0),
                    summary = d.optString("summary", ""),
                    recommendedChecks = checks,
                    source = "python_scipy_fft"
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun analyzeLocally(
        samples: ShortArray,
        sr: Int,
        motoModel: String
    ): AcousticAnalysisResult {
        if (samples.size < sr / 4) {
            return AcousticAnalysisResult(
                condition = "INSUFFICIENT_AUDIO",
                displayName = "Short Audio Sample",
                severity = "ADVISORY",
                confidence = 0f,
                peakFreqHz = 0.0,
                spectralCentroidHz = 0.0,
                impulseScore = 0.0,
                summary = "Recording too short. Hold phone ~30 cm from engine block for the full 4 seconds.",
                recommendedChecks = listOf("Keep engine idling cleanly while scanning."),
                source = "on_device_dsp"
            )
        }

        val norm = FloatArray(samples.size) { samples[it] / 32768f }
        var sumSq = 0.0
        var peakAmp = 0.0
        var zc = 0
        var clippedCount = 0
        for (i in norm.indices) {
            val v = norm[i].toDouble()
            sumSq += v * v
            val av = abs(v)
            if (av > peakAmp) peakAmp = av
            if (av >= 0.98) clippedCount++
            if (i > 0 && ((norm[i] >= 0f) != (norm[i - 1] >= 0f))) zc++
        }
        val rms = sqrt(sumSq / norm.size) + 1e-8
        if (rms < 0.004) {
            return AcousticAnalysisResult(
                condition = "SIGNAL_TOO_QUIET",
                displayName = "Quiet / Silence Detected",
                severity = "ADVISORY",
                confidence = 0f,
                peakFreqHz = 0.0,
                spectralCentroidHz = 0.0,
                impulseScore = 0.0,
                summary = "Audio level was too quiet (silence or ambient room noise). Hold microphone closer (~30 cm) to the cylinder block while idling.",
                recommendedChecks = listOf("Re-scan with engine running above ambient noise."),
                source = "on_device_dsp"
            )
        }
        val clippedRatio = clippedCount.toDouble() / norm.size
        if (clippedRatio > 0.20) {
            return AcousticAnalysisResult(
                condition = "AUDIO_CLIPPED",
                displayName = "Audio Distorted / Clipped",
                severity = "ADVISORY",
                confidence = 0f,
                peakFreqHz = 0.0,
                spectralCentroidHz = 0.0,
                impulseScore = 0.0,
                summary = "Audio clipped (${(clippedRatio * 100.0).roundToInt()}% saturated samples from exhaust blast or wind). Move mic ~40 cm away from exhaust.",
                recommendedChecks = listOf("Hold mic ~35–40 cm sideways from engine casing away from wind."),
                source = "on_device_dsp"
            )
        }

        val crestFactor = peakAmp / rms
        val zcr = zc.toDouble() / norm.size

        // Check short-time frame RMS variance for misfire / exhaust puffing
        val frameLen = (0.05 * sr).toInt().coerceAtLeast(256)
        val nFrames = norm.size / frameLen
        val frameRms = DoubleArray(nFrames) { f ->
            var s = 0.0
            val offset = f * frameLen
            for (k in 0 until frameLen) {
                val x = norm[offset + k].toDouble()
                s += x * x
            }
            sqrt(s / frameLen)
        }
        val meanFrameRms = frameRms.average().coerceAtLeast(1e-8)
        val stdFrameRms = sqrt(frameRms.map { (it - meanFrameRms) * (it - meanFrameRms) }.average())
        val rmsCv = stdFrameRms / meanFrameRms

        // Estimate dominant frequency bin via Goertzel probe frequencies across 50Hz..5500Hz
        val sliceLen = min(4096, norm.size)
        val probeFreqs = listOf(60.0, 110.0, 220.0, 450.0, 950.0, 1600.0, 2400.0, 3400.0, 4600.0)
        var maxEnergy = -1.0
        var peakHz = 110.0
        var weightedHzSum = 0.0
        var energySum = 0.0
        var highEnergy = 0.0
        var lowEnergy = 0.0

        for (fHz in probeFreqs) {
            val e = goertzelPower(norm, sliceLen, sr, fHz)
            weightedHzSum += fHz * e
            energySum += e
            if (e > maxEnergy) {
                maxEnergy = e
                peakHz = fHz
            }
            if (fHz <= 180.0) lowEnergy += e
            if (fHz >= 2400.0) highEnergy += e
        }
        val centroid = weightedHzSum / energySum.coerceAtLeast(1e-8)
        val highRatio = highEnergy / energySum.coerceAtLeast(1e-8)
        val lowRatio = lowEnergy / energySum.coerceAtLeast(1e-8)
        val impulseScore = ((crestFactor * 0.9) + (highRatio * 6.0)).coerceIn(0.5, 10.0)

        return when {
            crestFactor >= 5.2 && highRatio >= 0.25 -> AcousticAnalysisResult(
                condition = "VALVE_TAPPET_TICK",
                displayName = "Valve Tappet Ticking / Clatter",
                severity = "CAUTION",
                confidence = 0.81f,
                peakFreqHz = peakHz,
                spectralCentroidHz = centroid.roundToInt().toDouble(),
                impulseScore = (impulseScore * 10.0).roundToInt() / 10.0,
                summary = "Sharp high-frequency metallic impulses detected on $motoModel (~${peakHz.toInt()} Hz). Indicates possible loose valve tappet clearance or low top-end oil.",
                recommendedChecks = listOf(
                    "Verify engine oil sight-glass level immediately.",
                    "Inspect valve tappet clearances when engine is cold.",
                    "Check cam chain tensioner operation."
                ),
                source = "on_device_dsp"
            )
            rmsCv >= 0.36 && lowRatio >= 0.30 -> AcousticAnalysisResult(
                condition = "EXHAUST_LEAK_MISFIRE",
                displayName = "Exhaust Leak / Irregular Idle",
                severity = "CRITICAL",
                confidence = 0.80f,
                peakFreqHz = peakHz,
                spectralCentroidHz = centroid.roundToInt().toDouble(),
                impulseScore = (impulseScore * 10.0).roundToInt() / 10.0,
                summary = "Irregular combustion amplitude pulses detected on $motoModel. May signal an exhaust header leak or ignition misfire.",
                recommendedChecks = listOf(
                    "Check exhaust flange nuts & copper gasket on cold engine.",
                    "Inspect spark plug cap and ignition lead."
                ),
                source = "on_device_dsp"
            )
            zcr >= 0.18 && highRatio >= 0.30 -> AcousticAnalysisResult(
                condition = "TIMING_CHAIN_RATTLE",
                displayName = "Timing / Cam Chain Rattle",
                severity = "CAUTION",
                confidence = 0.77f,
                peakFreqHz = peakHz,
                spectralCentroidHz = centroid.roundToInt().toDouble(),
                impulseScore = (impulseScore * 10.0).roundToInt() / 10.0,
                summary = "Sustained mid-high metallic chatter detected on $motoModel (centroid ${centroid.toInt()} Hz), consistent with a loose cam chain.",
                recommendedChecks = listOf(
                    "Inspect automatic cam chain tensioner plunger.",
                    "Avoid hard revving until timing side rattle is checked."
                ),
                source = "on_device_dsp"
            )
            else -> AcousticAnalysisResult(
                condition = "HEALTHY_IDLE",
                displayName = "Smooth Engine Idle",
                severity = "OPTIMAL",
                confidence = 0.84f,
                peakFreqHz = peakHz,
                spectralCentroidHz = centroid.roundToInt().toDouble(),
                impulseScore = (impulseScore * 10.0).roundToInt() / 10.0,
                summary = "Balanced combustion rhythm and valvetrain acoustics detected on $motoModel (centroid ${centroid.toInt()} Hz).",
                recommendedChecks = listOf(
                    "Engine acoustics appear healthy. Keep regular oil intervals."
                ),
                source = "on_device_dsp"
            )
        }
    }

    private fun goertzelPower(samples: FloatArray, count: Int, sr: Int, targetHz: Double): Double {
        val k = (0.5 + (count * targetHz) / sr).toInt()
        val omega = (2.0 * PI * k) / count
        val coeff = 2.0 * cos(omega)
        var q1 = 0.0
        var q2 = 0.0
        for (i in 0 until count) {
            val q0 = coeff * q1 - q2 + samples[i].toDouble()
            q2 = q1
            q1 = q0
        }
        val real = q1 - q2 * cos(omega)
        val imag = q2 * sin(omega)
        return real * real + imag * imag
    }

    private fun encodeWav(pcm: ShortArray, sampleRate: Int): ByteArray {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16) // PCM subchunk size
            putShort(1.toShort()) // PCM format
            putShort(1.toShort()) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // Byte rate
            putShort(2.toShort()) // Block align
            putShort(16.toShort()) // Bits per sample
            put("data".toByteArray())
            putInt(dataSize)
        }.array()

        val pcmBytes = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) pcmBytes.putShort(s)

        return ByteArrayOutputStream(44 + dataSize).apply {
            write(header)
            write(pcmBytes.array())
        }.toByteArray()
    }
}
