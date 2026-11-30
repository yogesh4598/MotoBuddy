package com.example.motobuddy

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.sqrt

class ClipPrototypeBuilderTest {

    private data class RefPairEmb(val orig: FloatArray, val flip: FloatArray)

    @Test
    fun buildAndBenchmarkMobileClipPrototypes() {
        val scratchDir = File("C:/Users/SCAD LAB/.gemini/antigravity/brain/21b9fa12-fe39-4940-aa60-3abe9ac2b06e/scratch/clip")
        val refsDir = File(scratchDir, "clean_refs")
        val datasetFile = File(refsDir, "dataset_aug.json")
        if (!datasetFile.exists()) {
            println("Skipping ClipPrototypeBuilderTest: dataset_aug.json not found.")
            return
        }

        val visionFile = File(scratchDir, "vision_model.onnx")
        val textFile = File(scratchDir, "text_model.onnx")
        val tokensFile = File(refsDir, "prompt_tokens.bin")

        val env = OrtEnvironment.getEnvironment()
        val visionSession = env.createSession(visionFile.absolutePath)
        val textSession = env.createSession(textFile.absolutePath)

        val visionInputName = visionSession.inputNames.first()
        val textInputName = textSession.inputNames.first()

        fun embedImage(f: File): FloatArray {
            val fBytes = f.readBytes()
            val fb = ByteBuffer.wrap(fBytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            val floats = FloatArray(fb.remaining())
            fb.get(floats)
            return OnnxTensor.createTensor(env, FloatBuffer.wrap(floats), longArrayOf(1L, 3L, 256L, 256L)).use { imgT ->
                visionSession.run(mapOf(visionInputName to imgT)).use { res ->
                    l2Normalize(extractFirstFloatEmbedding(res[0].value))
                }
            }
        }

        // 1. Embed text prompts
        val tokenBytes = tokensFile.readBytes()
        val tokBuf = ByteBuffer.wrap(tokenBytes).order(ByteOrder.LITTLE_ENDIAN)
        val numPrompts = tokBuf.int
        val seqLen = tokBuf.int
        val allPromptTokens = LongArray(numPrompts * seqLen) { tokBuf.long }

        val textEmbeds = ArrayList<FloatArray>(numPrompts)
        for (p in 0 until numPrompts) {
            val row = LongArray(seqLen) { idx -> allPromptTokens[p * seqLen + idx] }
            OnnxTensor.createTensor(env, LongBuffer.wrap(row), longArrayOf(1L, seqLen.toLong())).use { t ->
                textSession.run(mapOf(textInputName to t)).use { res ->
                    textEmbeds.add(l2Normalize(extractFirstFloatEmbedding(res[0].value)))
                }
            }
        }
        val embDim = textEmbeds.first().size

        // 2. Embed all augmented image pairs
        val datasetArr = JsonParser.parseString(datasetFile.readText()).asJsonArray
        val bikeCount = datasetArr.size()
        val bikeMakes = ArrayList<String>()
        val bikeModels = ArrayList<String>()
        val bikePairs = ArrayList<List<RefPairEmb>>()
        val bikeTextProto = ArrayList<FloatArray>()

        var promptOffset = 0
        for (i in 0 until bikeCount) {
            val obj = datasetArr.get(i).asJsonObject
            val make = obj.get("make").asString
            val model = obj.get("model").asString
            val pCount = obj.get("promptCount").asInt
            val refArr = obj.getAsJsonArray("refPairs")

            val tMean = FloatArray(embDim)
            for (k in 0 until pCount) {
                val e = textEmbeds[promptOffset + k]
                for (d in 0 until embDim) tMean[d] += e[d]
            }
            promptOffset += pCount
            bikeTextProto.add(l2Normalize(tMean))

            val pairs = ArrayList<RefPairEmb>()
            for (j in 0 until refArr.size()) {
                val pObj = refArr.get(j).asJsonObject
                val fOrig = File(refsDir, pObj.get("orig").asString)
                val fFlip = File(refsDir, pObj.get("flip").asString)
                if (fOrig.exists() && fFlip.exists()) {
                    pairs.add(RefPairEmb(embedImage(fOrig), embedImage(fFlip)))
                }
            }
            bikeMakes.add(make)
            bikeModels.add(model)
            bikePairs.add(pairs)
        }

        // 3. Global Mean Centering across all reference photos
        val allRaw = bikePairs.flatten().flatMap { listOf(it.orig, it.flip) }
        val globalMean = FloatArray(embDim)
        allRaw.forEach { e -> for (d in 0 until embDim) globalMean[d] += e[d] }
        for (d in 0 until embDim) globalMean[d] /= allRaw.size.coerceAtLeast(1).toFloat()

        fun centerNorm(e: FloatArray): FloatArray = l2Normalize(FloatArray(embDim) { d -> e[d] - globalMean[d] })

        // Strict Leave-One-Photo-Out Evaluation (both orig & flip of held-out photo excluded!)
        var totalEval = 0
        var top1Model = 0
        var top3Model = 0
        var top1Make = 0

        for (i in 0 until bikeCount) {
            val pairs = bikePairs[i]
            if (pairs.size < 2) continue
            for (holdIdx in pairs.indices) {
                val queryOrig = centerNorm(pairs[holdIdx].orig)
                val queryFlip = centerNorm(pairs[holdIdx].flip)
                totalEval++

                val ranked = (0 until bikeCount).map { c ->
                    val trainPairs = if (c == i) pairs.filterIndexed { idx, _ -> idx != holdIdx } else bikePairs[c]
                    if (trainPairs.isEmpty()) {
                        c to -1f
                    } else {
                        val refVecs = trainPairs.flatMap { listOf(centerNorm(it.orig), centerNorm(it.flip)) }
                        val sum = FloatArray(embDim)
                        refVecs.forEach { e -> for (d in 0 until embDim) sum[d] += e[d] }
                        val centroid = l2Normalize(sum)

                        // Match upright + flipped query against all left+right ref vectors (top-2 avg kNN + centroid)
                        val qVecs = listOf(queryOrig, queryFlip)
                        val allSims = refVecs.map { r -> maxOf(dot(queryOrig, r), dot(queryFlip, r)) }
                            .sortedDescending()
                        val topKAvg = allSims.take(2).average().toFloat()
                        val cenSim = qVecs.map { dot(it, centroid) }.average().toFloat()
                        c to (0.65f * topKAvg + 0.35f * cenSim)
                    }
                }.sortedByDescending { it.second }

                if (ranked[0].first == i) top1Model++
                if (ranked.take(3).any { it.first == i }) top3Model++
                if (bikeMakes[ranked[0].first] == bikeMakes[i]) top1Make++
            }
        }

        println("AUGMENTED BENCHMARK ($totalEval strict unseen photos across $bikeCount bikes, ${allRaw.size} aug refs):")
        println("  Model Top-1: $top1Model/$totalEval (${(top1Model * 100.0 / totalEval).toInt()}%)")
        println("  Model Top-3: $top3Model/$totalEval (${(top3Model * 100.0 / totalEval).toInt()}%)")
        println("  Make  Top-1: $top1Make/$totalEval (${(top1Make * 100.0 / totalEval).toInt()}%)")

        // 4. Write compact mobileclip_bike_vecs.bin + mobileclip_bike_labels.json into app/src/main/assets/
        val assetsDir = if (File("src/main").exists()) File("src/main/assets") else File("app/src/main/assets")
        assetsDir.mkdirs()

        val labelsArray = JsonArray()
        val allVecs = ArrayList<FloatArray>()
        val globalMeanIdx = allVecs.size
        allVecs.add(globalMean)

        for (i in 0 until bikeCount) {
            val refCentered = bikePairs[i].flatMap { listOf(centerNorm(it.orig), centerNorm(it.flip)) }
            val sum = FloatArray(embDim)
            refCentered.forEach { e -> for (d in 0 until embDim) sum[d] += e[d] }
            val protoVec = if (refCentered.isNotEmpty()) l2Normalize(sum) else centerNorm(bikeTextProto[i])

            val protoIdx = allVecs.size
            allVecs.add(protoVec)

            val refIndices = JsonArray()
            refCentered.forEach { v ->
                refIndices.add(allVecs.size)
                allVecs.add(v)
            }

            labelsArray.add(JsonObject().apply {
                addProperty("make", bikeMakes[i])
                addProperty("model", bikeModels[i])
                addProperty("protoIdx", protoIdx)
                addProperty("globalMeanIdx", globalMeanIdx)
                add("refIndices", refIndices)
            })
        }

        val matrixBuf = ByteBuffer.allocate(8 + allVecs.size * embDim * 4).order(ByteOrder.LITTLE_ENDIAN)
        matrixBuf.putInt(allVecs.size)
        matrixBuf.putInt(embDim)
        allVecs.forEach { v -> v.forEach { f -> matrixBuf.putFloat(f) } }
        File(assetsDir, "mobileclip_bike_vecs.bin").writeBytes(matrixBuf.array())

        File(assetsDir, "mobileclip_bike_labels.json").writeText(GsonBuilder().create().toJson(labelsArray))
        visionFile.copyTo(File(assetsDir, "vision_model.onnx"), overwrite = true)

        visionSession.close()
        textSession.close()
        env.close()
        println("SAVED_ASSETS: vecs=${allVecs.size}x$embDim bytes=${matrixBuf.capacity()}")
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

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in a.indices) s += a[i] * b[i]
        return s
    }
}
