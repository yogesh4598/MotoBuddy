package com.example.motobuddy.data.mechanic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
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
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class WearTarget(val label: String) {
    TYRE("Tyre Tread"),
    CHAIN("Drive Chain")
}

data class WearInspectionResult(
    val target: WearTarget,
    val conditionLabel: String,
    val healthScore: Int,
    val isWarning: Boolean,
    val findings: String,
    val recommendedAction: String,
    val source: String
)

/**
 * Computer Vision Tyre Tread & Drive Chain Wear Photo Scanner.
 * Extracts Sobel gradient depth contrast, center-vs-shoulder tread balance, and HSV rust
 * chromaticity on-device, then pairs with the Python AI backend (/inspect-wear) with instant offline fallback.
 */
object WearInspectionEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    suspend fun inspectPhoto(
        context: Context,
        uri: Uri,
        target: WearTarget,
        motoModel: String
    ): WearInspectionResult = withContext(Dispatchers.IO) {
        val bitmap = decodeScaledBitmap(context, uri, 220)
            ?: return@withContext WearInspectionResult(
                target = target,
                conditionLabel = "UNREADABLE IMAGE",
                healthScore = 0,
                isWarning = true,
                findings = "Unable to decode selected photo.",
                recommendedAction = "Choose a crisp, well-lit close-up photo.",
                source = "error"
            )

        val w = bitmap.width
        val h = bitmap.height
        val total = (w * h).coerceAtLeast(1)
        val pixels = IntArray(total)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val lum = FloatArray(total)
        var darkRubber = 0
        var rustCount = 0
        val hsv = FloatArray(3)

        for (i in 0 until total) {
            val c = pixels[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            val yVal = 0.299f * r + 0.587f * g + 0.114f * b
            lum[i] = yVal
            if (yVal < 78f) darkRubber++

            Color.colorToHSV(c, hsv)
            // Rust / dry oxidation hue: reddish-orange-brown (10..42 deg) with noticeable saturation
            if (hsv[0] in 8f..42f && hsv[1] in 0.28f..0.92f && hsv[2] in 0.18f..0.78f) {
                rustCount++
            }
        }

        // Compute Sobel edge magnitude overall and center vs shoulder
        var edgeSum = 0.0
        var centerEdgeSum = 0.0
        var centerCount = 0
        var shoulderEdgeSum = 0.0
        var shoulderCount = 0

        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val gx = -lum[(y - 1) * w + (x - 1)] + lum[(y - 1) * w + (x + 1)] -
                    2f * lum[y * w + (x - 1)] + 2f * lum[y * w + (x + 1)] -
                    lum[(y + 1) * w + (x - 1)] + lum[(y + 1) * w + (x + 1)]
                val gy = -lum[(y - 1) * w + (x - 1)] - 2f * lum[(y - 1) * w + x] - lum[(y - 1) * w + (x + 1)] +
                    lum[(y + 1) * w + (x - 1)] + 2f * lum[(y + 1) * w + x] + lum[(y + 1) * w + (x + 1)]
                val mag = sqrt((gx * gx + gy * gy).toDouble()) / 4.0
                edgeSum += mag

                val normX = x.toFloat() / w.toFloat()
                if (normX in 0.34f..0.66f) {
                    centerEdgeSum += mag
                    centerCount++
                } else {
                    shoulderEdgeSum += mag
                    shoulderCount++
                }
            }
        }

        val edgeCount = ((w - 2) * (h - 2)).coerceAtLeast(1)
        val edgeDensity = edgeSum / edgeCount
        val centerEdge = centerEdgeSum / centerCount.coerceAtLeast(1)
        val shoulderEdge = shoulderEdgeSum / shoulderCount.coerceAtLeast(1)
        val darkRatio = darkRubber.toDouble() / total
        val rustRatio = rustCount.toDouble() / total

        val b64 = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }

        // Try backend AI inspection first
        try {
            val token = AuthManager(context).getAuthToken()
            if (!token.isNullOrBlank()) {
                val payload = JSONObject().apply {
                    put("target", target.name)
                    put("edgeDensity", edgeDensity)
                    put("darkRatio", darkRatio)
                    put("rustRatio", rustRatio)
                    put("centerEdgeDensity", centerEdge)
                    put("shoulderEdgeDensity", shoulderEdge)
                    put("motorcycleModel", motoModel)
                    put("imageBase64", b64)
                }.toString()

                val req = Request.Builder()
                    .url("${ApiConstants.BASE_URL}api/v1/mechanic/inspect_wear.php")
                    .addHeader("Authorization", "Bearer $token")
                    .post(payload.toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val root = JSONObject(resp.body?.string().orEmpty())
                        val data = root.optJSONObject("data")
                        if (root.optBoolean("success") && data != null) {
                            return@withContext WearInspectionResult(
                                target = target,
                                conditionLabel = data.optString("conditionLabel", "INSPECTED"),
                                healthScore = data.optInt("healthScore", 70),
                                isWarning = data.optBoolean("isWarning", false),
                                findings = data.optString("findings", ""),
                                recommendedAction = data.optString("recommendedAction", ""),
                                source = data.optString("source", "ai_backend")
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Fall through to on-device CV classification
        }

        classifyLocally(target, edgeDensity, centerEdge, shoulderEdge, darkRatio, rustRatio, motoModel)
    }

    private fun classifyLocally(
        target: WearTarget,
        edgeDensity: Double,
        centerEdge: Double,
        shoulderEdge: Double,
        darkRatio: Double,
        rustRatio: Double,
        motoModel: String
    ): WearInspectionResult {
        if (target == WearTarget.TYRE) {
            val grooveStrength = (edgeDensity / 18.0).coerceIn(0.0, 1.35)
            val centerRatio = (centerEdge / shoulderEdge.coerceAtLeast(1.0)).coerceIn(0.45, 1.15)
            val score = ((grooveStrength * 58.0 * centerRatio) + (darkRatio * 34.0))
                .roundToInt()
                .coerceIn(18, 96)

            return when {
                score >= 72 -> WearInspectionResult(
                    target = target,
                    conditionLabel = "GOOD TREAD",
                    healthScore = score,
                    isWarning = false,
                    findings = "Strong groove depth contrast (${edgeDensity.roundToInt()} edge index) & healthy center tread on $motoModel.",
                    recommendedAction = "Tread looks healthy. Maintain 29–33 PSI cold pressure and check periodically for nails.",
                    source = "on_device_cv"
                )
                score >= 48 -> WearInspectionResult(
                    target = target,
                    conditionLabel = "MODERATE WEAR",
                    healthScore = score,
                    isWarning = false,
                    findings = "Moderate center flattening detected (score $score%). Water drainage channels are wearing.",
                    recommendedAction = "Plan tyre replacement within ~2,000–3,000 km and take extra caution in rain.",
                    source = "on_device_cv"
                )
                else -> WearInspectionResult(
                    target = target,
                    conditionLabel = "REPLACE SOON",
                    healthScore = score,
                    isWarning = true,
                    findings = "Low groove depth contrast (${edgeDensity.roundToInt()} edge index) signals a worn/squared center tread.",
                    recommendedAction = "Check physical TWI wear bars right away and replace before long highway or monsoon rides.",
                    source = "on_device_cv"
                )
            }
        } else {
            val rustPct = (rustRatio * 100.0).roundToInt()
            val score = (80 + (edgeDensity * 0.55).roundToInt() - (rustRatio * 285.0).roundToInt())
                .coerceIn(16, 96)

            return when {
                rustPct >= 13 || score < 50 -> WearInspectionResult(
                    target = target,
                    conditionLabel = "RUST / DRY CHAIN",
                    healthScore = score,
                    isWarning = true,
                    findings = "Detected ~$rustPct% oxidation/rust chromaticity along side plates & dry rollers.",
                    recommendedAction = "Clean chain with chain cleaner, scrub oxidation, apply heavy lube, and verify 25–30mm slack.",
                    source = "on_device_cv"
                )
                score < 74 -> WearInspectionResult(
                    target = target,
                    conditionLabel = "NEEDS LUBRICATION",
                    healthScore = score,
                    isWarning = false,
                    findings = "Mild surface dryness (~$rustPct% oxidation tone). Rollers need fresh lubrication.",
                    recommendedAction = "Clean and re-lube drive chain within the next 150–250 km.",
                    source = "on_device_cv"
                )
                else -> WearInspectionResult(
                    target = target,
                    conditionLabel = "WELL LUBRICATED",
                    healthScore = score,
                    isWarning = false,
                    findings = "Clean metallic/lubricated roller profile with low surface rust (~$rustPct%).",
                    recommendedAction = "Chain condition looks great. Keep relubing every 500 km.",
                    source = "on_device_cv"
                )
            }
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return null
                val scale = maxDim.toFloat() / maxOf(raw.width, raw.height).coerceAtLeast(1)
                if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * scale).roundToInt().coerceAtLeast(1),
                        (raw.height * scale).roundToInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    raw
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
