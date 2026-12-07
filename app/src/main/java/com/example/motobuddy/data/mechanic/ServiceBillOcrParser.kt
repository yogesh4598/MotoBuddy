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
    val rawOcrText: String,
    val matchedCategories: List<String> = listOf(category),
    val isUpcomingService: Boolean = false,
    val nextDueOdometerKm: Int? = null,
    val hasExtractableSignals: Boolean = true
)

/**
 * On-Device Google ML Kit OCR + Structured Service Invoice Extractor.
 * Supports multi-component bills and distinguishes Previous Completed vs Upcoming Service bills.
 */
object ServiceBillOcrParser {

    val allBillCategories = listOf(
        "Engine Oil",
        "Chain Lube",
        "Brakes",
        "Air Filter",
        "Tyres",
        "Battery",
        "Suspension",
        "General Service"
    )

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
                val cat = d.optString("category", "General Service")
                val catsArr = d.optJSONArray("matchedCategories")
                val cats = buildList {
                    if (catsArr != null) {
                        for (i in 0 until catsArr.length()) {
                            catsArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                    if (isEmpty()) add(cat)
                }.distinct()
                val nextDue = d.optInt("nextDueOdometerKm", -1).let { if (it > 0) it else null }
                ParsedServiceBill(
                    title = d.optString("title", "Workshop Periodic Service"),
                    category = cat,
                    date = d.optString("date", "Today"),
                    odometerKm = d.optInt("odometerKm", currentOdometer),
                    totalCost = d.optString("totalCost", ""),
                    notes = d.optString("notes", ""),
                    rawOcrText = ocrText,
                    matchedCategories = cats,
                    isUpcomingService = d.optBoolean("isUpcomingService", false),
                    nextDueOdometerKm = nextDue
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
            Triple(listOf("engine oil", "15w50", "15w-50", "10w40", "10w-40", "10w50", "10w-50", "10w30", "motul", "oil filter", "synthetic oil", "periodic service", "full service"), "Engine Oil & Filter Service", "Engine Oil"),
            Triple(listOf("chain", "sprocket", "lube", "tension", "chain slack"), "Chain & Sprocket Service", "Chain Lube"),
            Triple(listOf("brake pad", "brake shoe", "caliper", "dot 4", "dot4", "brake fluid", "disc pad", "rotor", "brakes"), "Brake Pad / Fluid Service", "Brakes"),
            Triple(listOf("air filter", "spark plug", "throttle body", "injector", "ignition", "plug"), "Air Intake & Ignition Tune-up", "Air Filter"),
            Triple(listOf("tyre", "tire", "puncture", "wheel balancing", "tread"), "Tyre / Wheel Service", "Tyres"),
            Triple(listOf("battery", "stator", "rectifier", "fuse", "charging"), "Battery & Electrical Service", "Battery"),
            Triple(listOf("fork seal", "fork oil", "shock", "suspension"), "Suspension / Fork Service", "Suspension")
        )

        var title = "Workshop Periodic Service"
        var primaryCategory = "General Service"
        val matchedKeywords = mutableListOf<String>()
        val matchedCategories = mutableListOf<String>()

        for ((kws, t, cat) in categoryRules) {
            val hits = kws.filter { lower.contains(it) }
            if (hits.isNotEmpty()) {
                if (primaryCategory == "General Service") {
                    title = t
                    primaryCategory = cat
                }
                matchedCategories.add(cat)
                matchedKeywords.addAll(hits)
            }
        }
        if (matchedCategories.isEmpty()) matchedCategories.add("General Service")
        if (matchedCategories.size > 1) {
            title = "Multi-Point Workshop Service (${matchedCategories.size} items)"
        }

        // Next / Upcoming due odometer detection
        val nextDueRegexes = listOf(
            Regex("""(?:next\s*(?:service|oil|maintenance|due)\s*(?:due|date|odo|odometer|km)?|upcoming\s*(?:service|due)\s*(?:at|on|@|km)?|(?:service|oil)\s*due\s*(?:at|on|@|km)?|due\s*(?:at|on|@|km))[\s:.\-@]*([0-9][0-9,]{2,6})"""),
            Regex("""([0-9][0-9,]{2,6})\s*km\s*(?:due|next)""")
        )
        var nextDueOdo: Int? = null
        for (rx in nextDueRegexes) {
            val m = rx.find(lower)
            val parsed = m?.groupValues?.getOrNull(1)?.replace(",", "")?.toIntOrNull()
            if (parsed != null && parsed in 100..400000) {
                nextDueOdo = parsed
                break
            }
        }

        // Current / completed odometer extraction
        var odoKm = currentOdometer.coerceAtLeast(0)
        var explicitOdoFound = false
        val odoRegexes = listOf(
            Regex("""(?:odo|odometer|mileage|km\s*reading|kms?\s*run|present\s*km)[\s:.\-]*([0-9][0-9,]{2,6})"""),
            Regex("""\b([0-9]{3,6})\s*(?:km|kms)\b""")
        )
        for (rx in odoRegexes) {
            val m = rx.find(lower)
            val parsed = m?.groupValues?.getOrNull(1)?.replace(",", "")?.toIntOrNull()
            if (parsed != null && parsed in 50..400000 && parsed != nextDueOdo) {
                odoKm = parsed
                explicitOdoFound = true
                break
            }
        }

        val upcomingCue = listOf("upcoming", "next service", "service due", "due at", "reminder", "estimate", "scheduled", "appointment")
            .any { lower.contains(it) }
        val paidCue = listOf("paid", "tax invoice", "cash memo", "receipt", "grand total", "gst")
            .any { lower.contains(it) }
        val isUpcoming = upcomingCue && !paidCue && (nextDueOdo != null || odoKm >= currentOdometer)
        if (isUpcoming && odoKm == currentOdometer && nextDueOdo != null) {
            odoKm = nextDueOdo
        }

        // Total cost extraction (strictly exclude odometer km/cc/ml/psi numbers)
        var costStr = ""
        val costRegexes = listOf(
            Regex("""(?:grand\s*total|net\s*amount|total\s*amount|total\s*payable|total\s*due|subtotal|amount\s*due|total|amount|est(?:imate)?)[\s:.\-]*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?!\s*(?:km|kms|cc|ml|psi)\b)"""),
            Regex("""(?:rs\.?|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?!\s*(?:km|kms)\b)""")
        )
        val amounts = mutableListOf<Double>()
        for (rx in costRegexes) {
            rx.findAll(lower).forEach { match ->
                val v = match.groupValues.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
                val rounded = v?.roundToInt()
                if (v != null && v in 50.0..200000.0 && rounded != odoKm && rounded != nextDueOdo) {
                    amounts.add(v)
                }
            }
        }
        val maxCost = amounts.maxOrNull()
        if (maxCost != null) {
            costStr = "₹${maxCost.roundToInt()}"
        }

        val hasSignals = matchedKeywords.isNotEmpty() || amounts.isNotEmpty() || nextDueOdo != null || explicitOdoFound
        val dateRegex = Regex("""\b(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}|\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\s+\d{2,4})\b""")
        val dateStr = dateRegex.find(lower)?.groupValues?.getOrNull(1)
            ?.replaceFirstChar { it.uppercase() } ?: "Today"

        val partsText = matchedKeywords.distinct().take(5).joinToString(", ")
        val notes = buildList {
            if (!hasSignals) {
                add("No service line items, odometer, or amount recognized")
            } else if (isUpcoming) {
                add("Upcoming Due Service")
            } else {
                add("Completed Service Bill")
            }
            if (partsText.isNotEmpty()) add("Items: $partsText")
            if (costStr.isNotEmpty()) add("Total: $costStr")
            if (nextDueOdo != null && !isUpcoming) add("Next Due @ $nextDueOdo km")
            if (isEmpty() && clean.isNotEmpty()) add(clean.lines().first().take(60))
        }.joinToString(" · ")

        return ParsedServiceBill(
            title = title,
            category = primaryCategory,
            date = dateStr,
            odometerKm = odoKm,
            totalCost = costStr,
            notes = if (notes.isBlank()) "Scanned from service bill" else notes,
            rawOcrText = clean,
            matchedCategories = matchedCategories.distinct(),
            isUpcomingService = isUpcoming,
            nextDueOdometerKm = nextDueOdo,
            hasExtractableSignals = hasSignals
        )
    }
}
