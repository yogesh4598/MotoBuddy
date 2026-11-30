package com.example.motobuddy

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.LongBuffer
import kotlin.math.abs
import kotlin.math.sqrt

class DiagClipPrototypeBuilderTest {

    @Test
    fun buildAndValidateDiagnosticClipPrototypes() {
        val scratchDir = File("C:/Users/SCAD LAB/.gemini/antigravity/brain/21b9fa12-fe39-4940-aa60-3abe9ac2b06e/scratch/clip")
        val diagDir = File(scratchDir, "diag_refs")
        val datasetFile = File(diagDir, "diag_dataset.json")
        val textFile = File(scratchDir, "text_model.onnx")
        val tokensFile = File(diagDir, "diag_prompt_tokens.bin")
        val assetsDir = if (File("src/main").exists()) File("src/main/assets") else File("app/src/main/assets")
        assetsDir.mkdirs()

        if (datasetFile.exists() && textFile.exists() && tokensFile.exists()) {
            val env = OrtEnvironment.getEnvironment()
            val textSession = env.createSession(textFile.absolutePath)
            val textInputName = textSession.inputNames.first()

            val tokenBytes = tokensFile.readBytes()
            val tokBuf = ByteBuffer.wrap(tokenBytes).order(ByteOrder.LITTLE_ENDIAN)
            val numPrompts = tokBuf.int
            val seqLen = tokBuf.int
            val allTokens = LongArray(numPrompts * seqLen) { tokBuf.long }

            val promptVecs = ArrayList<FloatArray>(numPrompts)
            for (p in 0 until numPrompts) {
                val row = LongArray(seqLen) { idx -> allTokens[p * seqLen + idx] }
                OnnxTensor.createTensor(env, LongBuffer.wrap(row), longArrayOf(1L, seqLen.toLong())).use { t ->
                    textSession.run(mapOf(textInputName to t)).use { res ->
                        promptVecs.add(l2Normalize(extractFirstFloatEmbedding(res[0].value)))
                    }
                }
            }
            val embDim = promptVecs.first().size
            val records = JsonParser.parseString(datasetFile.readText()).asJsonArray

            val labelsArray = JsonArray()
            val classVecs = ArrayList<FloatArray>(records.size())
            var promptOffset = 0
            for (i in 0 until records.size()) {
                val obj = records.get(i).asJsonObject
                val pCount = obj.get("promptCount").asInt
                val mean = FloatArray(embDim)
                for (k in 0 until pCount) {
                    val v = promptVecs[promptOffset + k]
                    for (d in 0 until embDim) mean[d] += v[d]
                }
                promptOffset += pCount
                val vecIdx = classVecs.size
                classVecs.add(l2Normalize(mean))

                labelsArray.add(JsonObject().apply {
                    addProperty("target", obj.get("target").asString)
                    addProperty("conditionId", obj.get("conditionId").asString)
                    addProperty("conditionLabel", obj.get("conditionLabel").asString)
                    addProperty("healthScore", obj.get("healthScore").asInt)
                    addProperty("isWarning", obj.get("isWarning").asBoolean)
                    addProperty("maintenanceCategory", obj.get("maintenanceCategory").asString)
                    addProperty("vecIdx", vecIdx)
                })
            }

            val matrixBuf = ByteBuffer.allocate(8 + classVecs.size * embDim * 4).order(ByteOrder.LITTLE_ENDIAN)
            matrixBuf.putInt(classVecs.size)
            matrixBuf.putInt(embDim)
            classVecs.forEach { v -> v.forEach { f -> matrixBuf.putFloat(f) } }

            File(assetsDir, "mobileclip_diag_vecs.bin").writeBytes(matrixBuf.array())
            File(assetsDir, "mobileclip_diag_labels.json").writeText(GsonBuilder().create().toJson(labelsArray))
            textSession.close()
            env.close()
            println("SAVED_DIAG_ASSETS: vecs=${classVecs.size}x$embDim bytes=${matrixBuf.capacity()}")
        }

        // Verify bundled diagnostic assets exist and are unit-norm normalized vectors
        val vecFile = File(assetsDir, "mobileclip_diag_vecs.bin")
        val lblFile = File(assetsDir, "mobileclip_diag_labels.json")
        assertTrue("mobileclip_diag_vecs.bin must exist in assets", vecFile.exists())
        assertTrue("mobileclip_diag_labels.json must exist in assets", lblFile.exists())

        val buf = ByteBuffer.wrap(vecFile.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val count = buf.int
        val dim = buf.int
        assertEquals(20, count)
        assertEquals(512, dim)
        for (i in 0 until count) {
            var normSq = 0.0
            for (d in 0 until dim) {
                val x = buf.float
                normSq += x * x
            }
            assertTrue("Prototype $i must be unit normalized", abs(normSq - 1.0) < 1e-3)
        }

        val labels = JsonParser.parseString(lblFile.readText()).asJsonArray
        assertEquals(20, labels.size())
    }

    private fun extractFirstFloatEmbedding(value: Any?): FloatArray {
        return when (value) {
            is Array<*> -> {
                val first = value[0]
                when (first) {
                    is FloatArray -> first.copyOf()
                    is Array<*> -> (first[0] as FloatArray).copyOf()
                    else -> error("Unexpected nested tensor: ${first?.javaClass}")
                }
            }
            is FloatArray -> value.copyOf()
            else -> error("Unexpected ONNX output: ${value?.javaClass}")
        }
    }

    private fun l2Normalize(v: FloatArray): FloatArray {
        var sq = 0.0
        for (x in v) sq += x * x
        val inv = (1.0 / sqrt(sq).coerceAtLeast(1e-8)).toFloat()
        return FloatArray(v.size) { v[it] * inv }
    }
}
