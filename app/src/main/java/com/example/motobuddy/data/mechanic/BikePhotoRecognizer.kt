package com.example.motobuddy.data.mechanic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.remote.ApiConstants
import com.google.gson.JsonParser
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class BikeCandidate(
    val make: String,
    val model: String,
    val confidence: Float
)

data class BikeDetectionResult(
    val make: String,
    val model: String,
    val confidence: Float,
    val localPhotoUri: Uri,
    val source: String,
    val matchReason: String = "",
    val alternatives: List<BikeCandidate> = emptyList()
)

private data class ClipBikeEntry(
    val make: String,
    val model: String,
    val protoVec: FloatArray,
    val refVecs: List<FloatArray>,
    val tokens: List<String>,
    val brandKey: String
)

private data class ClipIndex(
    val globalMean: FloatArray,
    val embDim: Int,
    val bikes: List<ClipBikeEntry>
)

/**
 * Genuine On-Device Deep Neural Vision + Multi-Pass OCR Motorcycle Identifier.
 *
 * Uses Apple MobileCLIP-S0 (`vision_model.onnx` via ONNX Runtime Android) with
 * mean-centered multi-viewpoint (left + right flipped) k-NN + prototype similarity
 * over real motorcycle reference images, fused with 4-pass Google ML Kit OCR for tank badges.
 */
object BikePhotoRecognizer {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedClipIndex: ClipIndex? = null

    private val lock = Any()

    private val extraModelTokens: Map<String, List<String>> = mapOf(
        "Himalayan 411" to listOf("himalayan", "411", "ls410"),
        "Himalayan 450" to listOf("himalayan 450", "sherpa 450", "hanle", "kamet"),
        "Classic 350" to listOf("classic", "classic 350", "halcyon", "signals"),
        "Meteor 350" to listOf("meteor", "fireball", "stellar", "supernova"),
        "Hunter 350" to listOf("hunter", "hunter 350", "dapper", "rebel"),
        "Bullet 350" to listOf("bullet", "bullet 350", "electra"),
        "Interceptor 650" to listOf("interceptor", "int650", "650"),
        "Continental GT 650" to listOf("continental", "gt 650", "gt650"),
        "Duke 390" to listOf("duke 390", "390 duke"),
        "Duke 200" to listOf("duke 200", "200 duke", "200"),
        "RC 390" to listOf("rc 390", "rc390"),
        "390 Adventure" to listOf("390 adventure", "adventure 390"),
        "R15 V4" to listOf("r15", "r15m", "r15 v4", "yzf"),
        "MT-15" to listOf("mt-15", "mt15", "mt 15"),
        "FZ-S FI" to listOf("fzs", "fz-s", "fz16", "fz"),
        "Ninja 300" to listOf("ninja 300", "ninja300"),
        "Ninja 400" to listOf("ninja 400", "ninja 650", "ninja"),
        "H'ness CB350" to listOf("cb350", "h'ness", "hness", "highness"),
        "CB300R" to listOf("cb300r", "cb300f", "cb300"),
        "CBR 250R" to listOf("cbr", "cbr250", "cbr650"),
        "Pulsar NS200" to listOf("ns200", "ns 200", "pulsar"),
        "Dominar 400" to listOf("dominar", "dominar 400"),
        "Apache RR 310" to listOf("rr310", "rr 310"),
        "Apache RTR 200" to listOf("apache", "rtr 200", "rtr"),
        "Speed 400" to listOf("speed 400", "triumph"),
        "Xpulse 200" to listOf("xpulse", "xpulse 200"),
        "Gixxer SF 250" to listOf("gixxer", "sf 250"),
        "G 310 GS" to listOf("g310", "310 gs", "g 310"),
        "Sportster / X440" to listOf("x440", "sportster", "harley"),
        "Jawa 42" to listOf("jawa", "jawa 42", "perak"),
        "Splendor Plus" to listOf("splendor", "splendor plus", "hf deluxe"),
        "Shine 125" to listOf("shine", "shine 125", "sp 125", "sp125", "unicorn"),
        "Activa 6G" to listOf("activa", "activa 6g", "activa 125", "dio"),
        "Pulsar 150" to listOf("pulsar 150", "pulsar 125", "n160", "220f", "platina"),
        "Raider 125" to listOf("raider", "raider 125"),
        "Apache RTR 160 4V" to listOf("rtr 160", "apache 160", "rtr 160 4v"),
        "Ntorq 125" to listOf("ntorq", "ntorq 125"),
        "Access 125" to listOf("access", "access 125", "burgman"),
        "RS 457" to listOf("rs 457", "rs457", "tuono 457", "aprilia"),
        "SR 160" to listOf("sr 160", "sr160", "sr 125", "sxr 160"),
        "Guerrilla 450" to listOf("guerrilla 450", "guerrilla", "grr 450"),
        "Super Meteor 650" to listOf("super meteor 650", "super meteor", "sm650"),
        "Pulsar N250" to listOf("pulsar n250", "n250", "f250"),
        "Pulsar RS200" to listOf("pulsar rs200", "rs200", "rs 200"),
        "Avenger Cruise 220" to listOf("avenger cruise 220", "avenger 220", "avenger"),
        "Ronin" to listOf("ronin", "tvs ronin"),
        "Jupiter 125" to listOf("jupiter 125", "tvs jupiter", "jupiter"),
        "Karizma XMR" to listOf("karizma xmr", "karizma", "xmr"),
        "Xtreme 160R 4V" to listOf("xtreme 160r 4v", "xtreme 160r", "xtreme"),
        "CB350RS" to listOf("cb350rs", "350rs"),
        "CB200X" to listOf("cb200x", "nx200", "hornet 2.0"),
        "V-Strom SX" to listOf("v-strom sx", "v-strom", "vstrom", "sx 250"),
        "Gixxer 155" to listOf("gixxer 155", "gixxer 150", "gixxer sf 155"),
        "FZ-X" to listOf("fz-x", "fzx"),
        "Aerox 155" to listOf("aerox 155", "aerox", "nvx 155"),
        "250 Adventure" to listOf("250 adventure", "adventure 250", "adv 250"),
        "Scrambler 400 X" to listOf("scrambler 400 x", "scrambler 400", "400 x"),
        "Z900" to listOf("z900", "kawasaki z900", "z650"),
        "Adventure" to listOf("yezdi adventure", "yezdi"),
        "Monster" to listOf("ducati monster", "monster 937", "ducati")
    )

    suspend fun detectBikeFromUri(context: Context, sourceUri: Uri): BikeDetectionResult = withContext(Dispatchers.IO) {
        val savedFile = File(context.filesDir, "bike_photo.jpg")
        val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
        val decodedBitmap = rawBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }

        val scaledBitmap = if (decodedBitmap != null) {
            val maxDim = 960
            val ratio = minOf(maxDim.toFloat() / decodedBitmap.width, maxDim.toFloat() / decodedBitmap.height, 1f)
            val w = (decodedBitmap.width * ratio).toInt().coerceAtLeast(1)
            val h = (decodedBitmap.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decodedBitmap, w, h, true)
        } else null

        val jpegBytes = ByteArrayOutputStream().use { out ->
            if (scaledBitmap != null) {
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            } else if (rawBytes != null) {
                out.write(rawBytes)
            }
            out.toByteArray()
        }
        FileOutputStream(savedFile).use { it.write(jpegBytes) }
        val localUri = Uri.fromFile(savedFile)

        // 1. Real filename from ContentResolver
        val displayFilename = resolveDisplayName(context, sourceUri)

        // 2. Multi-pass Google ML Kit OCR on tank badges/fairings
        val ocrText = runMultiPassBikeOcr(scaledBitmap)

        // 3. Optional Cloud Gemini Vision (ONLY if user's backend has GEMINI_API_KEY configured)
        tryCloudGeminiIfConfigured(context, jpegBytes, displayFilename, ocrText, localUri)?.let {
            return@withContext it
        }

        // 4. Genuine On-Device MobileCLIP-S0 Vision Transformer + OCR Fusion
        classifyWithMobileClipAndOcr(context, scaledBitmap, displayFilename, ocrText, localUri)
    }

    private fun tryCloudGeminiIfConfigured(
        context: Context,
        jpegBytes: ByteArray,
        filename: String,
        ocrText: String,
        localUri: Uri
    ): BikeDetectionResult? {
        return try {
            val token = AuthManager(context).getAuthToken() ?: return null
            val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
            val payload = JSONObject().apply {
                put("imageBase64", b64)
                put("filename", filename)
                put("ocrText", ocrText)
            }.toString()

            val req = Request.Builder()
                .url("${ApiConstants.BASE_URL}api/v1/mechanic/identify_bike.php")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val root = JSONObject(resp.body?.string().orEmpty())
                val d = root.optJSONObject("data") ?: return null
                val src = d.optString("source", "")
                // ONLY accept backend result when genuine Gemini Vision API ran
                if (!root.optBoolean("success") || src != "gemini_vision") return null
                val mk = d.optString("make")
                val md = d.optString("model")
                if (mk.isBlank() || md.isBlank()) return null
                val altsArr = d.optJSONArray("alternatives")
                val alts = buildList {
                    if (altsArr != null) {
                        for (i in 0 until altsArr.length()) {
                            val obj = altsArr.optJSONObject(i) ?: continue
                            val amk = obj.optString("make")
                            val amd = obj.optString("model")
                            if (amk.isNotBlank() && amd.isNotBlank()) {
                                add(BikeCandidate(amk, amd, obj.optDouble("confidence", 0.5).toFloat()))
                            }
                        }
                    }
                }
                BikeDetectionResult(
                    make = mk,
                    model = md,
                    confidence = d.optDouble("confidence", 0.92).toFloat(),
                    localPhotoUri = localUri,
                    source = "gemini_vision",
                    matchReason = d.optString("matchReason", "Cloud Vision AI"),
                    alternatives = alts
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun matchCatalogByOcrOrFilename(ocrText: String, filename: String): Triple<String, String, String>? {
        val cleanOcr = ocrText.lowercase(Locale.US).replace(Regex("[^a-z0-9\\s\\-']"), " ")
        val cleanFile = filename.lowercase(Locale.US).replace(Regex("[^a-z0-9\\s\\-']"), " ")
        val fileIsRealName = cleanFile.isNotBlank() && cleanFile.trim().toLongOrNull() == null

        var bestMatch: Triple<String, String, String>? = null
        var bestScore = 0f

        for (spec in BikeSpecsCatalog.specs) {
            val tokens = (extraModelTokens[spec.model].orEmpty() + spec.aliases + spec.model.lowercase(Locale.US))
                .distinct()
            val brandKey = spec.make.lowercase(Locale.US)
            var score = 0f
            var tag = ""

            for (tok in tokens) {
                val sim = fuzzyTokenScore(cleanOcr, tok)
                if (sim >= 0.85) {
                    val candScore = (sim * 0.30).toFloat() + (tok.length.coerceAtMost(14) * 0.005f)
                    if (candScore > score) {
                        score = candScore
                        tag = "Badge OCR '${tok.uppercase(Locale.US)}'"
                    }
                }
            }
            if (cleanOcr.contains(brandKey) && score > 0f) {
                score += 0.08f
            }

            if (fileIsRealName) {
                val matchingFileTok = tokens
                    .filter { fuzzyTokenScore(cleanFile, it) >= 0.85 }
                    .maxByOrNull { it.length }
                if (matchingFileTok != null) {
                    val fileScore = 0.24f + (matchingFileTok.length.coerceAtMost(14) * 0.005f)
                    if (fileScore > score) {
                        score = fileScore
                        if (tag.isBlank()) tag = "Filename Metadata"
                    }
                }
            }

            if (score > bestScore) {
                bestScore = score
                bestMatch = Triple(spec.make, spec.model, tag)
            }
        }
        return if (bestScore >= 0.24f) bestMatch else null
    }

    private fun classifyWithMobileClipAndOcr(
        context: Context,
        bitmap: Bitmap?,
        filename: String,
        ocrText: String,
        localUri: Uri
    ): BikeDetectionResult {
        val index = loadClipIndex(context)
        val sessionReady = ClipVisionSupport.getVisionSession(context) != null
        val catalogHit = matchCatalogByOcrOrFilename(ocrText, filename)

        if (bitmap == null || index == null || !sessionReady) {
            if (catalogHit != null) {
                return BikeDetectionResult(
                    make = catalogHit.first,
                    model = catalogHit.second,
                    confidence = 0.78f,
                    localPhotoUri = localUri,
                    source = "catalog_ocr_fallback",
                    matchReason = "Catalog Match (${catalogHit.third})"
                )
            }
            return BikeDetectionResult(
                make = "Unidentified",
                model = "Vision Model Unavailable",
                confidence = 0f,
                localPhotoUri = localUri,
                source = "insufficient_evidence",
                matchReason = "Vision model unavailable and no motorcycle badge text was readable."
            )
        }

        // Compute upright + horizontally mirrored embeddings (handles left/right facing bike photos!)
        fun runVision(bmp: Bitmap): FloatArray {
            val rawNorm = ClipVisionSupport.encodeBitmapNormalized(context, bmp)
                ?: return FloatArray(index.embDim)
            val centered = FloatArray(index.embDim) { d -> rawNorm[d] - index.globalMean[d] }
            return ClipVisionSupport.l2Normalize(centered)
        }

        val queryOrig = runVision(bitmap)
        val mirrorMat = Matrix().apply { preScale(-1f, 1f) }
        val flippedBmp = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, mirrorMat, true)
        val queryFlip = runVision(flippedBmp)

        val cleanOcr = ocrText.lowercase(Locale.US).replace(Regex("[^a-z0-9\\s\\-']"), " ")
        val cleanFile = filename.lowercase(Locale.US).replace(Regex("[^a-z0-9\\s\\-']"), " ")
        val fileIsRealName = cleanFile.isNotBlank() && cleanFile.trim().toLongOrNull() == null

        val rawScored = index.bikes.map { entry ->
            // 1. Real neural visual similarity (MobileCLIP-S0 k-NN + class centroid)
            val visualScore = if (entry.refVecs.isNotEmpty()) {
                val topSims = entry.refVecs
                    .map { ref -> maxOf(ClipVisionSupport.dot(queryOrig, ref), ClipVisionSupport.dot(queryFlip, ref)) }
                    .sortedDescending()
                val topKAvg = topSims.take(2).average().toFloat()
                val protoSim = 0.5f * (ClipVisionSupport.dot(queryOrig, entry.protoVec) + ClipVisionSupport.dot(queryFlip, entry.protoVec))
                0.65f * topKAvg + 0.35f * protoSim
            } else {
                0.5f * (ClipVisionSupport.dot(queryOrig, entry.protoVec) + ClipVisionSupport.dot(queryFlip, entry.protoVec))
            }

            // 2. OCR & Metadata bonus
            var ocrBonus = 0f
            var ocrTag: String? = null
            for (tok in entry.tokens) {
                val sim = fuzzyTokenScore(cleanOcr, tok)
                if (sim >= 0.82 && sim * 0.24f > ocrBonus) {
                    ocrBonus = (sim * 0.24).toFloat()
                    ocrTag = tok.uppercase(Locale.US)
                }
            }
            if (cleanOcr.contains(entry.brandKey)) {
                ocrBonus += 0.08f
                if (ocrTag == null) ocrTag = entry.make
            }

            var fileBonus = 0f
            if (fileIsRealName) {
                if (entry.tokens.any { fuzzyTokenScore(cleanFile, it) >= 0.85 }) {
                    fileBonus = 0.16f
                } else if (cleanFile.contains(entry.brandKey)) {
                    fileBonus = 0.06f
                }
            }

            val finalScore = visualScore + ocrBonus + fileBonus
            Triple(entry, finalScore, Triple(visualScore, ocrTag, fileBonus > 0f))
        }.sortedByDescending { it.second }

        // Softmax confidence calibration over top candidates (temperature = 0.08)
        val maxLogit = rawScored.first().second
        val temp = 0.08f
        val expScores = rawScored.map { exp(((it.second - maxLogit) / temp).coerceIn(-20f, 0f).toDouble()) }
        val sumExp = expScores.sum().coerceAtLeast(1e-6)

        val topEntry = rawScored.first().first
        val (topVisualSim, ocrTag, hadFileHit) = rawScored.first().third
        val calibratedTopConf = ((expScores[0] / sumExp).toFloat()).coerceIn(0.32f, 0.97f)

        val reason = buildString {
            append("MobileCLIP Vision AI")
            if (ocrTag != null) append(" + Badge OCR '$ocrTag'")
            else if (hadFileHit) append(" + Filename Metadata")
        }

        val alternatives = rawScored.drop(1)
            .take(3)
            .mapIndexed { idx, triple ->
                val p = ((expScores[idx + 1] / sumExp).toFloat()).coerceIn(0.05f, calibratedTopConf - 0.03f)
                BikeCandidate(triple.first.make, triple.first.model, p)
            }

        val isFlatBitmap = isFlatOrUnlitBitmap(bitmap)
        if (ocrTag == null && !hadFileHit && catalogHit == null && (isFlatBitmap || topVisualSim < 0.14f)) {
            return BikeDetectionResult(
                make = "Unidentified",
                model = "Motorcycle Not Confirmed",
                confidence = 0f,
                localPhotoUri = localUri,
                source = "insufficient_evidence",
                matchReason = if (isFlatBitmap) {
                    "Image is too dark, washed out, or lacks surface detail. Capture a sharp full-profile bike photo."
                } else {
                    "No tank/fairing badge detected and visual match confidence is below strict threshold. Try a clearer side profile."
                },
                alternatives = emptyList()
            )
        }

        // Support newly added Indian-road catalog bikes (not yet in the 30-photo CLIP binary) when OCR/filename explicitly identifies them
        val indexedModels = index.bikes.map { "${it.make} ${it.model}".lowercase(Locale.US) }.toSet()
        if (catalogHit != null) {
            val hitKey = "${catalogHit.first} ${catalogHit.second}".lowercase(Locale.US)
            val topKey = "${topEntry.make} ${topEntry.model}".lowercase(Locale.US)
            if (hitKey !in indexedModels && ocrTag == null && !hadFileHit) {
                val clipAlts = listOf(BikeCandidate(topEntry.make, topEntry.model, calibratedTopConf.coerceAtMost(0.72f))) +
                    alternatives.take(2)
                return BikeDetectionResult(
                    make = catalogHit.first,
                    model = catalogHit.second,
                    confidence = 0.88f,
                    localPhotoUri = localUri,
                    source = "mobileclip_onnx",
                    matchReason = "MobileCLIP Vision AI + ${catalogHit.third}",
                    alternatives = clipAlts
                )
            }
            if (hitKey == topKey && ocrTag == null && !hadFileHit) {
                return BikeDetectionResult(
                    make = topEntry.make,
                    model = topEntry.model,
                    confidence = maxOf(calibratedTopConf, 0.86f),
                    localPhotoUri = localUri,
                    source = "mobileclip_onnx",
                    matchReason = "MobileCLIP Vision AI + ${catalogHit.third}",
                    alternatives = alternatives
                )
            }
        }

        return BikeDetectionResult(
            make = topEntry.make,
            model = topEntry.model,
            confidence = calibratedTopConf,
            localPhotoUri = localUri,
            source = "mobileclip_onnx",
            matchReason = reason,
            alternatives = alternatives
        )
    }

    private fun loadClipIndex(context: Context): ClipIndex? {
        cachedClipIndex?.let { return it }
        synchronized(lock) {
            cachedClipIndex?.let { return it }
            return try {
                val vecBytes = context.assets.open("mobileclip_bike_vecs.bin").use { it.readBytes() }
                val buf = ByteBuffer.wrap(vecBytes).order(ByteOrder.LITTLE_ENDIAN)
                val numVecs = buf.int
                val embDim = buf.int
                val allVecs = Array(numVecs) { FloatArray(embDim) { buf.float } }

                val labelsJson = context.assets.open("mobileclip_bike_labels.json").bufferedReader().use { it.readText() }
                val arr = JsonParser.parseString(labelsJson).asJsonArray

                var globalMean = FloatArray(embDim)
                val bikes = ArrayList<ClipBikeEntry>(arr.size())
                for (i in 0 until arr.size()) {
                    val obj = arr.get(i).asJsonObject
                    val make = obj.get("make").asString
                    val model = obj.get("model").asString
                    val protoIdx = obj.get("protoIdx").asInt
                    val gIdx = obj.get("globalMeanIdx").asInt
                    globalMean = allVecs[gIdx]
                    val refIndicesArr = obj.getAsJsonArray("refIndices")
                    val refs = ArrayList<FloatArray>(refIndicesArr.size())
                    for (j in 0 until refIndicesArr.size()) {
                        refs.add(allVecs[refIndicesArr.get(j).asInt])
                    }
                    val tokens = extraModelTokens[model] ?: listOf(model.lowercase(Locale.US))
                    bikes.add(
                        ClipBikeEntry(
                            make = make,
                            model = model,
                            protoVec = allVecs[protoIdx],
                            refVecs = refs,
                            tokens = tokens,
                            brandKey = make.lowercase(Locale.US)
                        )
                    )
                }
                val index = ClipIndex(globalMean, embDim, bikes)
                cachedClipIndex = index
                index
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        } catch (_: Exception) {
        }
        return uri.lastPathSegment.orEmpty()
    }

    private suspend fun runMultiPassBikeOcr(bitmap: Bitmap?): String {
        if (bitmap == null) return ""
        val collected = mutableListOf<String>()

        recognizeText(bitmap).takeIf { it.isNotBlank() }?.let { collected.add(it) }

        val cw = (bitmap.width * 0.58f).roundToInt().coerceAtLeast(100)
        val ch = (bitmap.height * 0.56f).roundToInt().coerceAtLeast(100)
        val cx = ((bitmap.width - cw) / 2).coerceAtLeast(0)
        val cy = ((bitmap.height - ch) / 2).coerceAtLeast(0)
        if (cw <= bitmap.width && ch <= bitmap.height) {
            val crop = Bitmap.createBitmap(bitmap, cx, cy, cw, ch)
            val zoomed = Bitmap.createScaledBitmap(crop, min(cw * 2, 1200), min(ch * 2, 1200), true)
            recognizeText(zoomed).takeIf { it.isNotBlank() }?.let { collected.add(it) }
            for (angle in listOf(-12f, 12f)) {
                val matrix = Matrix().apply { postRotate(angle) }
                val rotated = Bitmap.createBitmap(zoomed, 0, 0, zoomed.width, zoomed.height, matrix, true)
                recognizeText(rotated).takeIf { it.isNotBlank() }?.let { collected.add(it) }
            }
        }
        return collected.joinToString(" | ")
    }

    private suspend fun recognizeText(bmp: Bitmap): String = suspendCancellableCoroutine { cont ->
        try {
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val image = InputImage.fromBitmap(bmp, 0)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text.orEmpty())
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
        } catch (_: Exception) {
            if (cont.isActive) cont.resume("")
        }
    }

    private fun fuzzyTokenScore(haystack: String, needle: String): Double {
        if (haystack.isBlank()) return 0.0
        if (needle.length <= 2) {
            return if (Regex("\\b${Regex.escape(needle)}\\b").containsMatchIn(haystack)) 1.0 else 0.0
        }
        if (haystack.contains(needle)) return 1.0
        val words = haystack.split(Regex("\\s+")).filter { it.length >= 3 }
        var best = 0.0
        for (w in words) {
            val sim = similarity(w, needle)
            if (sim >= 0.80 && sim > best) best = sim
        }
        return best
    }

    private fun similarity(a: String, b: String): Double {
        val maxLen = maxOf(a.length, b.length)
        if (maxLen == 0) return 1.0
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = i - 1
            dp[0] = i
            for (j in 1..b.length) {
                val cur = dp[j]
                dp[j] = if (a[i - 1] == b[j - 1]) prev else 1 + minOf(prev, dp[j], dp[j - 1])
                prev = cur
            }
        }
        return 1.0 - (dp[b.length].toDouble() / maxLen.toDouble())
    }

    private fun isFlatOrUnlitBitmap(bitmap: Bitmap): Boolean {
        if (bitmap.width < 60 || bitmap.height < 60) return true
        val small = Bitmap.createScaledBitmap(bitmap, 48, 48, true)
        val pixels = IntArray(48 * 48)
        small.getPixels(pixels, 0, 48, 0, 0, 48, 48)
        val lum = DoubleArray(pixels.size)
        var sum = 0.0
        for (i in pixels.indices) {
            val c = pixels[i]
            val l = 0.299 * android.graphics.Color.red(c) +
                0.587 * android.graphics.Color.green(c) +
                0.114 * android.graphics.Color.blue(c)
            lum[i] = l
            sum += l
        }
        val mean = sum / lum.size
        var varSum = 0.0
        for (l in lum) {
            val d = l - mean
            varSum += d * d
        }
        val std = sqrt(varSum / lum.size)
        return std < 8.5 || (mean < 22.0 && std < 18.0) || (mean > 236.0 && std < 18.0)
    }
}
