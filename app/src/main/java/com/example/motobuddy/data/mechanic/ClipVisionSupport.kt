package com.example.motobuddy.data.mechanic

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.io.FileOutputStream
import java.nio.FloatBuffer
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Shared MobileCLIP-S0 ONNX runtime and tensor preprocessing helper used across
 * Motorcycle Identification ([BikePhotoRecognizer]) and Visual Part Diagnostics ([WearInspectionEngine]).
 */
internal object ClipVisionSupport {

    @Volatile
    private var cachedOrtSession: OrtSession? = null
    private val sessionLock = Any()

    fun getVisionSession(context: Context): OrtSession? {
        cachedOrtSession?.let { return it }
        synchronized(sessionLock) {
            cachedOrtSession?.let { return it }
            return try {
                val modelFile = File(context.filesDir, "vision_model.onnx")
                if (!modelFile.exists() || modelFile.length() < 1_000_000L) {
                    context.assets.open("vision_model.onnx").use { input ->
                        FileOutputStream(modelFile).use { output -> input.copyTo(output) }
                    }
                }
                val env = OrtEnvironment.getEnvironment()
                val session = env.createSession(modelFile.absolutePath)
                cachedOrtSession = session
                session
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * Runs MobileCLIP-S0 (`vision_model.onnx`) on [bitmap] and returns the L2-normalized 512-dim embedding.
     */
    fun encodeBitmapNormalized(context: Context, bitmap: Bitmap): FloatArray? {
        val session = getVisionSession(context) ?: return null
        return try {
            val env = OrtEnvironment.getEnvironment()
            val inputName = session.inputNames.first()
            val tensorFloats = preprocessBitmapToClipTensor(bitmap)
            OnnxTensor.createTensor(env, FloatBuffer.wrap(tensorFloats), longArrayOf(1L, 3L, 256L, 256L)).use { tensor ->
                session.run(mapOf(inputName to tensor)).use { res ->
                    l2Normalize(extractFirstFloatEmbedding(res[0].value))
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Exact MobileCLIP-S0 preprocessor:
     * Resize shortest edge to 256, center-crop 256x256, RGB float32 CHW scaled [0.0..1.0].
     */
    fun preprocessBitmapToClipTensor(src: Bitmap): FloatArray {
        val w = src.width.coerceAtLeast(1)
        val h = src.height.coerceAtLeast(1)
        val scale = 256f / minOf(w, h)
        val nw = (w * scale).roundToInt().coerceAtLeast(256)
        val nh = (h * scale).roundToInt().coerceAtLeast(256)
        val resized = Bitmap.createScaledBitmap(src, nw, nh, true)
        val left = ((nw - 256) / 2).coerceAtLeast(0)
        val top = ((nh - 256) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(resized, left, top, 256, 256)

        val pixels = IntArray(256 * 256)
        cropped.getPixels(pixels, 0, 256, 0, 0, 256, 256)

        val chw = FloatArray(3 * 256 * 256)
        val planeSize = 256 * 256
        for (i in 0 until planeSize) {
            val c = pixels[i]
            chw[i] = ((c shr 16) and 0xFF) / 255f
            chw[planeSize + i] = ((c shr 8) and 0xFF) / 255f
            chw[2 * planeSize + i] = (c and 0xFF) / 255f
        }
        return chw
    }

    fun l2Normalize(v: FloatArray): FloatArray {
        var sq = 0.0
        for (x in v) sq += x * x
        val inv = (1.0 / sqrt(sq).coerceAtLeast(1e-8)).toFloat()
        return FloatArray(v.size) { v[it] * inv }
    }

    fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        val limit = minOf(a.size, b.size)
        for (i in 0 until limit) s += a[i] * b[i]
        return s
    }

    private fun extractFirstFloatEmbedding(value: Any?): FloatArray {
        return when (value) {
            is Array<*> -> {
                val first = value[0]
                when (first) {
                    is FloatArray -> first.copyOf()
                    is Array<*> -> (first[0] as FloatArray).copyOf()
                    else -> error("Unexpected nested tensor")
                }
            }
            is FloatArray -> value.copyOf()
            else -> error("Unexpected ONNX output type")
        }
    }
}
