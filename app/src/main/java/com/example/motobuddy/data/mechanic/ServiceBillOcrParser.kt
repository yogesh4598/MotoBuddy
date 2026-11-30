package com.example.motobuddy.data.mechanic

import android.content.Context
import android.net.Uri
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.remote.ApiConstants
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
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class ParsedServiceBill(
    val title: String,
    val category: String,
    val date: String,
    val odometerKm: Int,
    val totalCost: String,
    val notes: String,
    val rawOcrText: String
)

/**
 * On-Device Google ML Kit OCR + Structured Service Invoice Extractor.
 */
object ServiceBillOcrParser {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    suspend fun extractBillFromUri(
        context: Context,
        uri: Uri,
        currentOdometer: Int
    ): ParsedServiceBill = withContext(Dispatchers.IO) {
        val rawText = recognizeTextOnDevice(context, uri)

        // Try backend AI parser first, fallback cleanly to local parser
        if (rawText.isNotBlank()) {
            val remote = tryParseRemote(context, rawText, currentOdometer)
            if (remote != null) {
                return@withContext remote.copy(rawOcrText = rawText)
            }
        }
        parseReceiptTextLocally(rawText, currentOdometer)
    }

    private suspend fun recognizeTextOnDevice(context: Context, uri: Uri): String =
        suspendCancellableCoroutine { cont ->
            try {
                val image = InputImage.fromFilePath(context, uri)
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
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

    private fun tryParseRemote(
        context: Context,
        ocrText: String,
        currentOdometer: Int
    ): ParsedServiceBill? {
        return try {
            val token = AuthManager(context).getAuthToken() ?: return null
            val payload = JSONObject().apply {
                put("ocrText", ocrText)
                put("currentOdometer", currentOdometer)
            }.toString()

            val req = Request.Builder()
                .url("${ApiConstants.BASE_URL}api/v1/mechanic/parse_bill.php")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val root = JSONObject(resp.body?.string().orEmpty())
                val d = root.optJSONObject("data") ?: return null
                if (!root.optBoolean("success")) return null
                ParsedServiceBill(
                    title = d.optString("title", "Workshop Periodic Service"),
                    category = d.optString("category", "General Service"),
                    date = d.optString("date", "Today"),
                    odometerKm = d.optInt("odometerKm", currentOdometer),
                    totalCost = d.optString("totalCost", ""),
                    notes = d.optString("notes", ""),
                    rawOcrText = ocrText
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun parseReceiptTextLocally(rawText: String, currentOdometer: Int): ParsedServiceBill {
        val clean = rawText.trim()
        val lower = clean.lowercase(Locale.US)

        val categoryRules = listOf(
            Triple(listOf("engine oil", "15w50", "10w40", "10w50", "motul", "oil filter", "synthetic oil"), "Engine Oil & Filter Service", "Engine Oil"),
            Triple(listOf("brake pad", "brake shoe", "caliper", "dot 4", "dot4", "brake fluid", "disc pad"), "Brake Pad / Fluid Service", "Brakes"),
            Triple(listOf("chain", "sprocket", "lube", "tension"), "Chain & Sprocket Service", "Chain Lube"),
            Triple(listOf("tyre", "tire", "puncture", "wheel balancing"), "Tyre / Wheel Service", "Tyres"),
            Triple(listOf("battery", "stator", "rectifier", "fuse"), "Battery & Electrical Service", "Battery"),
            Triple(listOf("air filter", "spark plug", "throttle body", "injector"), "Air Intake & Ignition Tune-up", "Air Filter"),
            Triple(listOf("fork seal", "fork oil", "clutch plate", "cable"), "Suspension / Clutch Service", "General Service")
        )

        var title = "Workshop Periodic Service"
        var category = "General Service"
        val matchedKeywords = mutableListOf<String>()

        for ((kws, t, cat) in categoryRules) {
            val hits = kws.filter { lower.contains(it) }
            if (hits.isNotEmpty()) {
                if (category == "General Service") {
                    title = t
                    category = cat
                }
                matchedKeywords.addAll(hits)
            }
        }

        // Odometer extraction
        var odoKm = currentOdometer
        val odoRegexes = listOf(
            Regex("""(?:odo|odometer|mileage|km\s*reading|kms?)[\s:.\-]*([0-9][0-9,]{2,6})"""),
            Regex("""\b([0-9]{4,6})\s*(?:km|kms)\b""")
        )
        for (rx in odoRegexes) {
            val m = rx.find(lower)
            val parsed = m?.groupValues?.getOrNull(1)?.replace(",", "")?.toIntOrNull()
            if (parsed != null && parsed in 100..350000) {
                odoKm = parsed
                break
            }
        }

        // Total cost extraction
        var costStr = ""
        val costRegexes = listOf(
            Regex("""(?:grand\s*total|net\s*amount|total\s*amount|total\s*payable|total|amount)[\s:.\-]*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""),
            Regex("""(?:rs\.?|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
        )
        val amounts = mutableListOf<Double>()
        for (rx in costRegexes) {
            rx.findAll(lower).forEach { match ->
                val v = match.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                if (v != null && v in 50.0..200000.0) amounts.add(v)
            }
        }
        val maxCost = amounts.maxOrNull()
        if (maxCost != null) {
            costStr = "₹${maxCost.roundToInt()}"
        }

        // Date extraction
        val dateRegex = Regex("""\b(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}|\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\s+\d{2,4})\b""")
        val dateStr = dateRegex.find(lower)?.groupValues?.getOrNull(1)
            ?.replaceFirstChar { it.uppercase() } ?: "Today"

        val partsText = matchedKeywords.distinct().take(4).joinToString(", ")
        val notes = buildList {
            if (partsText.isNotEmpty()) add("Items: $partsText")
            if (costStr.isNotEmpty()) add("Bill Total: $costStr")
            if (isEmpty() && clean.isNotEmpty()) add(clean.lines().first().take(60))
        }.joinToString(" · ")

        return ParsedServiceBill(
            title = title,
            category = category,
            date = dateStr,
            odometerKm = odoKm,
            totalCost = costStr,
            notes = if (notes.isBlank()) "Scanned from service invoice" else notes,
            rawOcrText = clean
        )
    }
}
