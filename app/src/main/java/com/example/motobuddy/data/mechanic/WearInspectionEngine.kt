package com.example.motobuddy.data.mechanic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class WearTarget(
    val label: String,
    val subtitle: String,
    val maintenanceCategory: String
) {
    TYRE("Tyre Tread", "Tread groove depth & center wear", "Tyres"),
    CHAIN("Drive Chain", "Roller lubrication, rust & link wear", "Chain Lube"),
    SPARK_PLUG("Spark Plug", "Tan vs carbon-soot vs wet oil deposits", "Spark Plug / Ignition"),
    BRAKE_DISC_PAD("Brake Rotor & Pads", "Disc scoring, rust & friction lining", "Brakes"),
    FORK_SEAL("Fork Oil Seal", "Oil streaks, dust wiper & stanchion leak", "Suspension"),
    DASHBOARD_LIGHT("Dashboard Lights", "ABS, Check Engine (MIL), Coolant & Oil", "Electrical / ECU")
}

data class WearInspectionResult(
    val target: WearTarget,
    val conditionId: String = "",
    val conditionLabel: String,
    val healthScore: Int,
    val isWarning: Boolean,
    val findings: String,
    val recommendedAction: String,
    val source: String,
    val confidencePercent: Int = 0,
    val suggestedChatPrompt: String = ""
)

internal data class DiagPrototypeEntry(
    val targetName: String,
    val conditionId: String,
    val conditionLabel: String,
    val healthScore: Int,
    val isWarning: Boolean,
    val maintenanceCategory: String,
    val vec: FloatArray
)

internal data class CvPixelSignals(
    val edgeDensity: Double,
    val centerEdge: Double,
    val shoulderEdge: Double,
    val darkRatio: Double,
    val rustRatio: Double,
    val redAlertRatio: Double,
    val amberAlertRatio: Double,
    val whiteChalkRatio: Double,
    val wetGlossRatio: Double,
    val lumaMean: Double = 128.0,
    val lumaStdDev: Double = 45.0
)

/**
 * Multi-modal On-Device Visual Diagnostics Engine powered by MobileCLIP-S0 (`vision_model.onnx`),
 * Sobel/HSV computer vision signals, ML Kit warning-light OCR, and [BikeSpecsCatalog].
 */
object WearInspectionEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedDiagPrototypes: List<DiagPrototypeEntry>? = null
    private val indexLock = Any()

    suspend fun inspectPhoto(
        context: Context,
        uri: Uri,
        target: WearTarget,
        motoModel: String
    ): WearInspectionResult = withContext(Dispatchers.IO) {
        val clipBmp = decodeScaledBitmap(context, uri, 512)
            ?: return@withContext WearInspectionResult(
                target = target,
                conditionId = "UNREADABLE",
                conditionLabel = "UNREADABLE IMAGE",
                healthScore = 0,
                isWarning = true,
                findings = "Unable to decode selected photo.",
                recommendedAction = "Choose a crisp, well-lit close-up photo.",
                source = "error"
            )

        val cvBmp = scaleDownIfNeeded(clipBmp, 220)
        val cv = extractCvSignals(cvBmp)

        if (isPoorQualityImage(clipBmp.width, clipBmp.height, cv)) {
            return@withContext WearInspectionResult(
                target = target,
                conditionId = "POOR_IMAGE_QUALITY",
                conditionLabel = "POOR IMAGE QUALITY — RETAKE",
                healthScore = 0,
                isWarning = true,
                findings = "Captured photo is too dark, washed out, or lacks clear visual detail (Sobel edge ${cv.edgeDensity.roundToInt()}).",
                recommendedAction = "Capture a sharp, well-lit close-up of your ${target.label.lowercase(Locale.US)} before acting on a score.",
                source = "quality_gate"
            )
        }

        val ocrHint = if (target == WearTarget.DASHBOARD_LIGHT) runDashOcr(clipBmp) else ""

        // 1. Run MobileCLIP-S0 ONNX Vision Transformer (full frame + 68% center-crop average)
        val prototypes = loadDiagPrototypes(context).filter { it.targetName == target.name }
        val clipQuery = computeMultiScaleClipEmbedding(context, clipBmp)

        val spec = BikeSpecsCatalog.findSpec("", motoModel)
        val localResult = if (clipQuery != null && prototypes.isNotEmpty()) {
            classifyWithClipAndCv(
                target = target,
                queryVec = clipQuery,
                prototypes = prototypes,
                cv = cv,
                ocrHint = ocrHint,
                spec = spec,
                motoModel = motoModel
            )
        } else {
            classifyWithCvFallback(target, cv, ocrHint, spec, motoModel)
        }

        // 2. Encode scaled JPEG for optional backend / Gemini Vision fusion
        val b64 = ByteArrayOutputStream().use { out ->
            cvBmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }

        try {
            val token = AuthManager(context).getAuthToken()
            if (!token.isNullOrBlank()) {
                val payload = JSONObject().apply {
                    put("target", target.name)
                    put("edgeDensity", cv.edgeDensity)
                    put("darkRatio", cv.darkRatio)
                    put("rustRatio", cv.rustRatio)
                    put("centerEdgeDensity", cv.centerEdge)
                    put("shoulderEdgeDensity", cv.shoulderEdge)
                    put("lumaStdDev", cv.lumaStdDev)
                    put("motorcycleModel", motoModel)
                    put("clipConditionId", localResult.conditionId)
                    put("clipConditionLabel", localResult.conditionLabel)
                    put("clipHealthScore", localResult.healthScore)
                    put("clipConfidence", localResult.confidencePercent / 100.0)
                    put("ocrHint", ocrHint)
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
                        val remoteSrc = data?.optString("source", "").orEmpty()
                        // Prefer backend only when cloud Gemini Vision ran; otherwise keep richer on-device MobileCLIP verdict
                        if (root.optBoolean("success") && data != null && remoteSrc == "gemini_vision") {
                            val cId = data.optString("conditionId", localResult.conditionId)
                            return@withContext localResult.copy(
                                conditionId = cId,
                                conditionLabel = data.optString("conditionLabel", localResult.conditionLabel),
                                healthScore = data.optInt("healthScore", localResult.healthScore),
                                isWarning = data.optBoolean("isWarning", localResult.isWarning),
                                findings = data.optString("findings", localResult.findings),
                                recommendedAction = data.optString("recommendedAction", localResult.recommendedAction),
                                source = "gemini_vision"
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Keep on-device ONNX MobileCLIP classification
        }

        localResult
    }

    private fun computeMultiScaleClipEmbedding(context: Context, bmp: Bitmap): FloatArray? {
        val full = ClipVisionSupport.encodeBitmapNormalized(context, bmp) ?: return null
        val cw = (bmp.width * 0.68f).roundToInt().coerceAtLeast(100)
        val ch = (bmp.height * 0.68f).roundToInt().coerceAtLeast(100)
        if (cw >= bmp.width || ch >= bmp.height) return full

        val cx = ((bmp.width - cw) / 2).coerceAtLeast(0)
        val cy = ((bmp.height - ch) / 2).coerceAtLeast(0)
        val centerCrop = Bitmap.createBitmap(bmp, cx, cy, cw, ch)
        val centerEmb = ClipVisionSupport.encodeBitmapNormalized(context, centerCrop) ?: return full

        val blended = FloatArray(full.size) { i -> 0.55f * full[i] + 0.45f * centerEmb[i] }
        return ClipVisionSupport.l2Normalize(blended)
    }

    private fun classifyWithClipAndCv(
        target: WearTarget,
        queryVec: FloatArray,
        prototypes: List<DiagPrototypeEntry>,
        cv: CvPixelSignals,
        ocrHint: String,
        spec: BikeMaintenanceSpec,
        motoModel: String
    ): WearInspectionResult {
        val ocrLower = ocrHint.lowercase(Locale.US)
        val rawLogits = prototypes.map { proto ->
            val sim = ClipVisionSupport.dot(queryVec, proto.vec)
            val signalBoost = computeSignalBoost(target, proto.conditionId, cv, ocrLower)
            proto to (sim + signalBoost)
        }.sortedByDescending { it.second }

        val maxLogit = rawLogits.first().second
        val temp = 0.055f
        val expVals = rawLogits.map { exp(((it.second - maxLogit) / temp).coerceIn(-20f, 0f).toDouble()) }
        val sumExp = expVals.sum().coerceAtLeast(1e-6)
        val topConfPct = (((expVals.first() / sumExp) * 100.0).roundToInt()).coerceIn(38, 97)
        val bestProto = rawLogits.first().first

        val dynamicHealth = computeDynamicHealth(bestProto, cv)
        val guidance = buildConditionGuidance(target, bestProto.conditionId, cv, ocrHint, spec, motoModel)

        return WearInspectionResult(
            target = target,
            conditionId = bestProto.conditionId,
            conditionLabel = bestProto.conditionLabel,
            healthScore = dynamicHealth,
            isWarning = bestProto.isWarning,
            findings = guidance.first,
            recommendedAction = guidance.second,
            source = "mobileclip_onnx",
            confidencePercent = topConfPct,
            suggestedChatPrompt = guidance.third
        )
    }

    internal fun computeSignalBoost(
        target: WearTarget,
        conditionId: String,
        cv: CvPixelSignals,
        ocrLower: String
    ): Float {
        return when (target) {
            WearTarget.TYRE -> when (conditionId) {
                "GOOD_TREAD" -> if (cv.edgeDensity >= 18.0) 0.045f else -0.02f
                "BALD_WORN" -> if (cv.edgeDensity < 10.5 || cv.centerEdge < cv.shoulderEdge * 0.65) 0.05f else 0f
                else -> 0f
            }
            WearTarget.CHAIN -> when (conditionId) {
                "RUSTY_WORN" -> (cv.rustRatio * 0.45).toFloat().coerceIn(0f, 0.09f)
                "WELL_LUBRICATED" -> if (cv.rustRatio < 0.04) 0.03f else -0.04f
                else -> 0f
            }
            WearTarget.SPARK_PLUG -> when (conditionId) {
                "CARBON_FOULED" -> if (cv.darkRatio > 0.36 && cv.wetGlossRatio < 0.08) 0.04f else 0f
                "OIL_FOULED" -> if (cv.wetGlossRatio >= 0.08 && cv.darkRatio > 0.30) 0.055f else 0f
                "OVERHEATED_LEAN" -> if (cv.whiteChalkRatio >= 0.16) 0.05f else 0f
                "NORMAL_TAN" -> if (cv.rustRatio in 0.04..0.28 && cv.darkRatio < 0.36) 0.035f else 0f
                else -> 0f
            }
            WearTarget.BRAKE_DISC_PAD -> when (conditionId) {
                "SCORED_ROTOR" -> ((cv.rustRatio * 0.35) + if (cv.edgeDensity > 24.0) 0.025 else 0.0).toFloat()
                "HEALTHY_ROTOR" -> if (cv.rustRatio < 0.05 && cv.whiteChalkRatio < 0.35) 0.025f else 0f
                else -> 0f
            }
            WearTarget.FORK_SEAL -> when (conditionId) {
                "LEAKING_OIL_SEAL" -> if (cv.wetGlossRatio >= 0.07 || cv.darkRatio >= 0.35) 0.045f else 0f
                "DRY_CLEAN_FORK" -> if (cv.wetGlossRatio < 0.05) 0.025f else 0f
                else -> 0f
            }
            WearTarget.DASHBOARD_LIGHT -> when (conditionId) {
                "ABS_WARNING" -> {
                    val ocrHit = if (ocrLower.contains("abs")) 0.14f else 0f
                    val colorHit = if (cv.amberAlertRatio >= 0.008) 0.035f else 0f
                    ocrHit + colorHit
                }
                "CHECK_ENGINE" -> {
                    val ocrHit = if (listOf("mil", "check", "fi", "ecu", "engine").any { ocrLower.contains(it) }) 0.10f else 0f
                    val colorHit = if (cv.amberAlertRatio >= 0.01) 0.04f else 0f
                    ocrHit + colorHit
                }
                "COOLANT_OVERHEAT" -> {
                    val ocrHit = if (listOf("temp", "hot", "coolant", "hi").any { ocrLower.contains(it) }) 0.10f else 0f
                    val colorHit = if (cv.redAlertRatio >= 0.01) 0.04f else 0f
                    ocrHit + colorHit
                }
                "OIL_PRESSURE" -> {
                    val ocrHit = if (ocrLower.contains("oil")) 0.10f else 0f
                    val colorHit = if (cv.redAlertRatio >= 0.012) 0.045f else 0f
                    ocrHit + colorHit
                }
                "NORMAL_DASH" -> if (cv.redAlertRatio < 0.004 && cv.amberAlertRatio < 0.004 && !listOf("abs", "check", "oil", "temp").any { ocrLower.contains(it) }) 0.05f else 0f
                else -> 0f
            }
        }
    }

    private fun computeDynamicHealth(proto: DiagPrototypeEntry, cv: CvPixelSignals): Int {
        return when (proto.conditionId) {
            "GOOD_TREAD" -> (78 + (cv.edgeDensity * 0.55)).roundToInt().coerceIn(74, 96)
            "MODERATE_WEAR" -> (52 + (cv.edgeDensity * 0.45)).roundToInt().coerceIn(46, 69)
            "BALD_WORN" -> (22 + (cv.edgeDensity * 0.5)).roundToInt().coerceIn(16, 40)
            "WELL_LUBRICATED" -> (86 - (cv.rustRatio * 120.0)).roundToInt().coerceIn(76, 96)
            "NEEDS_LUBE" -> (64 - (cv.rustRatio * 90.0)).roundToInt().coerceIn(48, 72)
            "RUSTY_WORN" -> (40 - (cv.rustRatio * 120.0)).roundToInt().coerceIn(15, 44)
            else -> proto.healthScore
        }
    }

    internal fun buildConditionGuidance(
        target: WearTarget,
        conditionId: String,
        cv: CvPixelSignals,
        ocrHint: String,
        spec: BikeMaintenanceSpec,
        motoModel: String
    ): Triple<String, String, String> {
        val rustPct = (cv.rustRatio * 100.0).roundToInt()
        return when (conditionId) {
            "GOOD_TREAD" -> Triple(
                "MobileCLIP Vision + Sobel texture (${cv.edgeDensity.roundToInt()} index) show deep tread grooves & balanced shoulder wear on $motoModel.",
                "Tread looks healthy. Keep cold pressures at ${spec.coldTyrePsiFront} PSI Front / ${spec.coldTyrePsiRear} PSI Rear (${spec.model}).",
                ""
            )
            "MODERATE_WEAR" -> Triple(
                "MobileCLIP detected moderate center tread flattening (Sobel index ${cv.edgeDensity.roundToInt()}). Wet-grip drainage grooves are narrowing.",
                "Maintain ${spec.coldTyrePsiFront}F / ${spec.coldTyrePsiRear}R PSI cold and plan replacement in ~2,000–3,000 km.",
                "rear tyre center tread looks moderately worn on $motoModel"
            )
            "BALD_WORN" -> Triple(
                "MobileCLIP identified shallow/bald tread grooves (edge contrast ${cv.edgeDensity.roundToInt()}) nearing TWI wear bars.",
                "Inspect physical TWI bars immediately and replace before wet/highway rides. Target ${spec.coldTyrePsiFront}F / ${spec.coldTyrePsiRear}R PSI on fresh rubber (Rear Axle torque: ${spec.torqueSpecs.firstOrNull()?.torqueNm ?: "check manual"}).",
                "tyre tread is worn smooth near wear bars and loosing grip"
            )
            "WELL_LUBRICATED" -> Triple(
                "MobileCLIP detected clean lubricated rollers with minimal surface rust (~$rustPct% oxidation tone).",
                "Chain looks healthy. Maintain ${spec.chainSlackMm} slack and lube every ${spec.chainIntervalKm} km.",
                ""
            )
            "NEEDS_LUBE" -> Triple(
                "MobileCLIP classified dry/dusty chain rollers (~$rustPct% oxidation tone) lacking fresh oil film.",
                "Clean with O-ring safe cleaner, dry 10 min, apply chain lube, and set slack to ${spec.chainSlackMm}.",
                "drive chain looks dry and needs cleaning and lubrication"
            )
            "RUSTY_WORN" -> Triple(
                "MobileCLIP + HSV detected heavy oxidation (~$rustPct% rust hue) and stiff/dry links.",
                "Scrub oxidation thoroughly, inspect sprocket teeth for hooking, lube heavily, and verify ${spec.chainSlackMm} slack (Rear Axle: ${spec.torqueSpecs.firstOrNull()?.torqueNm ?: "spec torque"}).",
                "drive chain is rusty dry and slapping with stiff links"
            )
            "NORMAL_TAN" -> Triple(
                "MobileCLIP classified healthy light tan/brown ceramic deposits — air-fuel combustion looks clean on $motoModel.",
                "No fouling detected. Re-verify plug gap for ${spec.sparkPlugSpec} before reinstalling (${spec.torqueSpecs.getOrNull(3)?.torqueNm ?: "hand-tight + 1/4 turn"}).",
                ""
            )
            "CARBON_FOULED" -> Triple(
                "MobileCLIP detected dry black carbon soot deposits across electrode & shell — signals overly rich mixture or choked intake.",
                "Replace/clean spark plug (${spec.sparkPlugSpec}), inspect air filter for clogging, and check FI/choke.",
                "spark plug is black carbon fouled and engine misfires at idle"
            )
            "OIL_FOULED" -> Triple(
                "MobileCLIP + specular gloss analysis detected wet dark oil deposits on the spark plug electrode — oil is entering the combustion chamber.",
                "Check oil level immediately (${spec.engineOilGrade}) and inspect piston rings, valve stem seals & breather blow-by.",
                "spark plug is wet oil fouled and exhaust has blue smoke"
            )
            "OVERHEATED_LEAN" -> Triple(
                "MobileCLIP detected chalky white/blistered insulator tip — indicates lean combustion or excessive cylinder head heat.",
                "Check intake rubber boot for vacuum air leaks, verify fuel flow, and use exact ${spec.sparkPlugSpec} heat range.",
                "spark plug looks white chalky overheated and engine runs too hot"
            )
            "HEALTHY_ROTOR" -> Triple(
                "MobileCLIP Vision shows smooth swept rotor surface & adequate pad thickness on $motoModel.",
                "Keep brake fluid topped with ${spec.brakeFluidType} and inspect pads every ${spec.brakeIntervalKm} km.",
                ""
            )
            "SCORED_ROTOR" -> Triple(
                "MobileCLIP + surface texture detected heavy circular rotor grooving/scoring or oxidation (~$rustPct% rust).",
                "Inspect brake pads immediately for metal backing contact and verify caliper slide pins move freely (${spec.brakeFluidType} flush recommended; caliper bolts: ${spec.torqueSpecs.getOrNull(2)?.torqueNm ?: "spec torque"}).",
                "metal grinding and scoring grooves on front brake disc rotor"
            )
            "WORN_PADS" -> Triple(
                "MobileCLIP identified critically thin brake pad friction material inside caliper gap.",
                "DO NOT RIDE HARD — replace brake pads before lining drops < 1.5 mm, clean pistons, and top up sealed ${spec.brakeFluidType}.",
                "brake pads look paper thin and squealing when braking"
            )
            "DRY_CLEAN_FORK" -> Triple(
                "MobileCLIP Vision shows a dry, oil-free fork stanchion & clean dust wiper seal on $motoModel.",
                "Suspension seal looks intact. Wipe road dust off chrome tubes after wet/trail rides.",
                ""
            )
            "LEAKING_OIL_SEAL" -> Triple(
                "MobileCLIP + wet gloss signal detected greasy oil rings/streaks along the front fork stanchion & dust boot.",
                "Blown fork oil seal! Clean any oil near the brake disc/caliper immediately with brake cleaner and replace both fork seals + fork oil.",
                "oil leaking down front fork stanchion from blown fork seal"
            )
            "ABS_WARNING" -> Triple(
                "MobileCLIP + Cluster OCR${if (ocrHint.isNotBlank()) " ('${ocrHint.take(20)}')" else ""} detected an active ABS warning indicator.",
                "Hydraulic braking still works, but ABS modulation is disabled. Clean front/rear wheel speed sensors & tone rings and check battery (${spec.batterySpec}).",
                "abs warning light stays glowing on dashboard while riding"
            )
            "CHECK_ENGINE" -> Triple(
                "MobileCLIP + Cluster OCR detected an amber Check Engine / MIL warning lamp on your $motoModel console.",
                "Check loose fuel cap, spark plug cap, battery clamps (${spec.batterySpec}) & read OBD/FI blink codes if idling feels rough.",
                "check engine MIL light came on and bike sputters slightly"
            )
            "COOLANT_OVERHEAT" -> Triple(
                "MobileCLIP detected a glowing red coolant temperature overheat warning icon (${spec.coolantSpec}).",
                "PULL OVER & SWITCH OFF ENGINE IMMEDIATELY. Wait 30 min before checking reservoir/radiator fan fuse.",
                "red coolant overheating warning light on dashboard"
            )
            "OIL_PRESSURE" -> Triple(
                "MobileCLIP detected a red Low Oil Pressure warning icon on your instrument cluster.",
                "SWITCH OFF ENGINE AT ONCE to avoid seizure! Check sight-glass level and top up with ${spec.engineOilGrade} (${spec.engineOilCapacity}).",
                "red oil pressure warning light is glowing on dashboard"
            )
            else -> Triple(
                "MobileCLIP Vision scanned $motoModel instrument cluster: normal display with no red/amber fault warnings detected.",
                "All indicator lights appear normal. Keep regular checks on ${spec.engineOilGrade} and ${spec.coldTyrePsiFront}F/${spec.coldTyrePsiRear}R PSI.",
                ""
            )
        }
    }

    private fun classifyWithCvFallback(
        target: WearTarget,
        cv: CvPixelSignals,
        ocrHint: String,
        spec: BikeMaintenanceSpec,
        motoModel: String
    ): WearInspectionResult {
        val condId = when (target) {
            WearTarget.TYRE -> when {
                cv.edgeDensity >= 18.0 -> "GOOD_TREAD"
                cv.edgeDensity >= 11.0 -> "MODERATE_WEAR"
                else -> "BALD_WORN"
            }
            WearTarget.CHAIN -> when {
                cv.rustRatio >= 0.13 -> "RUSTY_WORN"
                cv.rustRatio >= 0.05 -> "NEEDS_LUBE"
                else -> "WELL_LUBRICATED"
            }
            WearTarget.SPARK_PLUG -> when {
                cv.whiteChalkRatio >= 0.18 -> "OVERHEATED_LEAN"
                cv.wetGlossRatio >= 0.08 && cv.darkRatio > 0.30 -> "OIL_FOULED"
                cv.darkRatio > 0.38 -> "CARBON_FOULED"
                else -> "NORMAL_TAN"
            }
            WearTarget.BRAKE_DISC_PAD -> if (cv.rustRatio >= 0.10) "SCORED_ROTOR" else "HEALTHY_ROTOR"
            WearTarget.FORK_SEAL -> if (cv.wetGlossRatio >= 0.08) "LEAKING_OIL_SEAL" else "DRY_CLEAN_FORK"
            WearTarget.DASHBOARD_LIGHT -> {
                val lower = ocrHint.lowercase(Locale.US)
                when {
                    lower.contains("abs") -> "ABS_WARNING"
                    lower.contains("oil") -> "OIL_PRESSURE"
                    lower.contains("temp") -> "COOLANT_OVERHEAT"
                    cv.redAlertRatio >= 0.015 -> "COOLANT_OVERHEAT"
                    cv.amberAlertRatio >= 0.015 -> "CHECK_ENGINE"
                    else -> "NORMAL_DASH"
                }
            }
        }
        val proto = DiagPrototypeEntry(
            targetName = target.name,
            conditionId = condId,
            conditionLabel = condId.replace('_', ' '),
            healthScore = if (condId in setOf("GOOD_TREAD", "WELL_LUBRICATED", "NORMAL_TAN", "HEALTHY_ROTOR", "DRY_CLEAN_FORK", "NORMAL_DASH")) 84 else 34,
            isWarning = condId !in setOf("GOOD_TREAD", "MODERATE_WEAR", "WELL_LUBRICATED", "NEEDS_LUBE", "NORMAL_TAN", "HEALTHY_ROTOR", "DRY_CLEAN_FORK", "NORMAL_DASH"),
            maintenanceCategory = target.maintenanceCategory,
            vec = FloatArray(0)
        )
        val guidance = buildConditionGuidance(target, condId, cv, ocrHint, spec, motoModel)
        return WearInspectionResult(
            target = target,
            conditionId = proto.conditionId,
            conditionLabel = proto.conditionLabel,
            healthScore = computeDynamicHealth(proto, cv),
            isWarning = proto.isWarning,
            findings = guidance.first,
            recommendedAction = guidance.second,
            source = "on_device_cv",
            suggestedChatPrompt = guidance.third
        )
    }

    private fun extractCvSignals(bitmap: Bitmap): CvPixelSignals {
        val w = bitmap.width
        val h = bitmap.height
        val total = (w * h).coerceAtLeast(1)
        val pixels = IntArray(total)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val lum = FloatArray(total)
        var darkCount = 0
        var rustCount = 0
        var redAlert = 0
        var amberAlert = 0
        var whiteChalk = 0
        var wetGloss = 0
        val hsv = FloatArray(3)

        for (i in 0 until total) {
            val c = pixels[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            val yVal = 0.299f * r + 0.587f * g + 0.114f * b
            lum[i] = yVal
            if (yVal < 78f) darkCount++

            Color.colorToHSV(c, hsv)
            val hue = hsv[0]
            val sat = hsv[1]
            val valBright = hsv[2]
            if (hue in 8f..42f && sat in 0.28f..0.92f && valBright in 0.18f..0.78f) rustCount++
            if ((hue <= 14f || hue >= 344f) && sat >= 0.72f && valBright >= 0.68f) redAlert++
            if (hue in 24f..54f && sat >= 0.70f && valBright >= 0.70f) amberAlert++
            if (sat <= 0.14f && valBright >= 0.84f) whiteChalk++
            if (sat <= 0.22f && valBright in 0.10f..0.32f) wetGloss++
        }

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

        var lumSum = 0.0
        for (i in 0 until total) lumSum += lum[i]
        val lumaMean = lumSum / total
        var lumVarSum = 0.0
        for (i in 0 until total) {
            val d = lum[i] - lumaMean
            lumVarSum += d * d
        }
        val lumaStdDev = sqrt(lumVarSum / total)

        val edgeCount = ((w - 2) * (h - 2)).coerceAtLeast(1)
        return CvPixelSignals(
            edgeDensity = edgeSum / edgeCount,
            centerEdge = centerEdgeSum / centerCount.coerceAtLeast(1),
            shoulderEdge = shoulderEdgeSum / shoulderCount.coerceAtLeast(1),
            darkRatio = darkCount.toDouble() / total,
            rustRatio = rustCount.toDouble() / total,
            redAlertRatio = redAlert.toDouble() / total,
            amberAlertRatio = amberAlert.toDouble() / total,
            whiteChalkRatio = whiteChalk.toDouble() / total,
            wetGlossRatio = wetGloss.toDouble() / total,
            lumaMean = lumaMean,
            lumaStdDev = lumaStdDev
        )
    }

    internal fun isPoorQualityImage(width: Int, height: Int, cv: CvPixelSignals): Boolean {
        if (width < 60 || height < 60) return true
        if (cv.lumaMean < 22.0 && cv.lumaStdDev < 18.0) return true
        if (cv.lumaMean > 236.0 && cv.lumaStdDev < 18.0) return true
        return cv.lumaStdDev < 8.5 || cv.edgeDensity < 2.2
    }

    private fun loadDiagPrototypes(context: Context): List<DiagPrototypeEntry> {
        cachedDiagPrototypes?.let { return it }
        synchronized(indexLock) {
            cachedDiagPrototypes?.let { return it }
            return try {
                val vecBytes = context.assets.open("mobileclip_diag_vecs.bin").use { it.readBytes() }
                val buf = ByteBuffer.wrap(vecBytes).order(ByteOrder.LITTLE_ENDIAN)
                val count = buf.int
                val dim = buf.int
                val vectors = Array(count) { FloatArray(dim) { buf.float } }

                val labelsJson = context.assets.open("mobileclip_diag_labels.json").bufferedReader().use { it.readText() }
                val arr = JsonParser.parseString(labelsJson).asJsonArray
                val list = ArrayList<DiagPrototypeEntry>(arr.size())
                for (i in 0 until arr.size()) {
                    val obj = arr.get(i).asJsonObject
                    val vIdx = obj.get("vecIdx").asInt
                    list.add(
                        DiagPrototypeEntry(
                            targetName = obj.get("target").asString,
                            conditionId = obj.get("conditionId").asString,
                            conditionLabel = obj.get("conditionLabel").asString,
                            healthScore = obj.get("healthScore").asInt,
                            isWarning = obj.get("isWarning").asBoolean,
                            maintenanceCategory = obj.get("maintenanceCategory").asString,
                            vec = vectors[vIdx]
                        )
                    )
                }
                cachedDiagPrototypes = list
                list
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private suspend fun runDashOcr(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        try {
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val image = InputImage.fromBitmap(bitmap, 0)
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

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return null
                scaleDownIfNeeded(raw, maxDim)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownIfNeeded(raw: Bitmap, maxDim: Int): Bitmap {
        val scale = maxDim.toFloat() / maxOf(raw.width, raw.height).coerceAtLeast(1)
        return if (scale < 1f) {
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
}
