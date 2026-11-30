package com.example.motobuddy.tracking

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Environment
import androidx.core.content.FileProvider
import com.example.motobuddy.data.model.RideTelemetrySummary
import com.example.motobuddy.data.model.RideTrackPoint
import com.example.motobuddy.mapping.OsmRouteProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class GpxExportResult(
    val success: Boolean,
    val fileName: String = "",
    val savedPath: String = "",
    val shareLaunched: Boolean = false,
    val message: String = ""
)

object RideTrackEngine {

    /**
     * Computes roll angle in degrees from rotation vector or accelerometer fallback.
     * Negative values denote left bank, positive denote right bank (after upright calibration).
     */
    fun computeRawRollDeg(values: FloatArray, sensorType: Int): Float? {
        if (values.size < 3) return null
        return try {
            if (sensorType == Sensor.TYPE_ROTATION_VECTOR) {
                val rotMatrix = FloatArray(9)
                val orientation = FloatArray(3)
                SensorManager.getRotationMatrixFromVector(rotMatrix, values)
                SensorManager.getOrientation(rotMatrix, orientation)
                Math.toDegrees(orientation[2].toDouble()).toFloat().coerceIn(-80f, 80f)
            } else {
                val ax = values[0]
                val ay = values[1]
                val az = values[2]
                val denom = sqrt((ay * ay + az * az).toDouble()).coerceAtLeast(0.001)
                Math.toDegrees(atan2(-ax.toDouble(), denom)).toFloat().coerceIn(-80f, 80f)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun shouldRecordPoint(
        lastPoint: RideTrackPoint?,
        lat: Double,
        lon: Double,
        nowMs: Long
    ): Boolean {
        if (lastPoint == null) return true
        val movedMeters = OsmRouteProvider.haversineKm(lastPoint.latitude, lastPoint.longitude, lat, lon) * 1000.0
        val elapsedMs = nowMs - lastPoint.timestampMs
        return movedMeters >= 12.0 || elapsedMs >= 5_000L
    }

    fun formatElapsedTime(totalSeconds: Long): String {
        val safeSecs = totalSeconds.coerceAtLeast(0L)
        val hours = safeSecs / 3600L
        val mins = (safeSecs % 3600L) / 60L
        val secs = safeSecs % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun buildSummary(
        points: List<RideTrackPoint>,
        durationMins: Double,
        distanceKm: Double,
        fallbackMaxSpeedKmH: Int,
        recordedPeakLeftLeanDeg: Float = 0f,
        recordedPeakRightLeanDeg: Float = 0f
    ): RideTelemetrySummary {
        if (points.isEmpty()) {
            val avg = if (durationMins > 0.0) (distanceKm / (durationMins / 60.0)).roundToInt() else 0
            return RideTelemetrySummary(
                maxLeftLeanDeg = (recordedPeakLeftLeanDeg * 10f).roundToInt() / 10f,
                maxRightLeanDeg = (recordedPeakRightLeanDeg * 10f).roundToInt() / 10f,
                avgSpeedKmH = avg,
                maxSpeedKmH = fallbackMaxSpeedKmH
            )
        }

        var maxLeft = recordedPeakLeftLeanDeg
        var maxRight = recordedPeakRightLeanDeg
        var maxSpeed = fallbackMaxSpeedKmH.toDouble()
        var speedSum = 0.0
        var speedSamples = 0

        val altitudes = points.map { it.altitudeMeters }.filter { it.isFinite() && it != 0.0 }
        var minAlt = altitudes.minOrNull()?.roundToInt() ?: 0
        var maxAlt = altitudes.maxOrNull()?.roundToInt() ?: 0
        var elevGain = 0.0
        var prevStableAlt: Double? = null

        points.forEach { pt ->
            if (pt.leanAngleDeg < 0f) {
                val left = abs(pt.leanAngleDeg)
                if (left > maxLeft) maxLeft = left
            } else if (pt.leanAngleDeg > 0f) {
                if (pt.leanAngleDeg > maxRight) maxRight = pt.leanAngleDeg
            }

            if (pt.speedKmH > maxSpeed) maxSpeed = pt.speedKmH
            if (pt.speedKmH > 0.0) {
                speedSum += pt.speedKmH
                speedSamples++
            }

            if (pt.altitudeMeters.isFinite() && pt.altitudeMeters != 0.0) {
                val prev = prevStableAlt
                if (prev == null) {
                    prevStableAlt = pt.altitudeMeters
                } else {
                    val delta = pt.altitudeMeters - prev
                    if (delta >= 2.5) {
                        elevGain += delta
                        prevStableAlt = pt.altitudeMeters
                    } else if (delta <= -2.5) {
                        prevStableAlt = pt.altitudeMeters
                    }
                }
            }
        }

        if (minAlt == 0 && maxAlt == 0 && points.any { it.altitudeMeters == 0.0 }) {
            minAlt = 0
            maxAlt = 0
        }

        val computedAvg = when {
            durationMins > 0.05 && distanceKm > 0.05 -> (distanceKm / (durationMins / 60.0)).roundToInt()
            speedSamples > 0 -> (speedSum / speedSamples).roundToInt()
            else -> 0
        }

        return RideTelemetrySummary(
            maxLeftLeanDeg = (maxLeft * 10f).roundToInt() / 10f,
            maxRightLeanDeg = (maxRight * 10f).roundToInt() / 10f,
            elevationGainMeters = elevGain.roundToInt(),
            minAltitudeMeters = minAlt,
            maxAltitudeMeters = maxAlt,
            avgSpeedKmH = computedAvg,
            maxSpeedKmH = maxSpeed.roundToInt(),
            trackPoints = points
        )
    }

    fun buildGpxXml(
        tripTitle: String,
        bikeName: String,
        summary: RideTelemetrySummary
    ): String {
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val sb = StringBuilder()
        sb.appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        sb.appendLine("<gpx version=\"1.1\" creator=\"MotoBuddy Android\" xmlns=\"http://www.topografix.com/GPX/1/1\">")
        sb.appendLine("  <metadata>")
        sb.appendLine("    <name>${escapeXml(tripTitle)}</name>")
        sb.appendLine("    <desc>${escapeXml("Bike: $bikeName | Max Left: ${summary.maxLeftLeanDeg} deg | Max Right: ${summary.maxRightLeanDeg} deg | Elev Gain: +${summary.elevationGainMeters} m")}</desc>")
        val firstTs = summary.trackPoints.firstOrNull()?.timestampMs ?: System.currentTimeMillis()
        sb.appendLine("    <time>${isoFmt.format(Date(firstTs))}</time>")
        sb.appendLine("  </metadata>")
        sb.appendLine("  <trk>")
        sb.appendLine("    <name>${escapeXml(tripTitle)}</name>")
        sb.appendLine("    <trkseg>")
        summary.trackPoints.forEach { pt ->
            sb.appendLine(
                String.format(
                    Locale.US,
                    "      <trkpt lat=\"%.6f\" lon=\"%.6f\">",
                    pt.latitude,
                    pt.longitude
                )
            )
            sb.appendLine(String.format(Locale.US, "        <ele>%.1f</ele>", pt.altitudeMeters))
            sb.appendLine("        <time>${isoFmt.format(Date(pt.timestampMs))}</time>")
            sb.appendLine(
                String.format(
                    Locale.US,
                    "        <extensions><speed_kmh>%.1f</speed_kmh><lean_deg>%.1f</lean_deg></extensions>",
                    pt.speedKmH,
                    pt.leanAngleDeg
                )
            )
            sb.appendLine("      </trkpt>")
        }
        sb.appendLine("    </trkseg>")
        sb.appendLine("  </trk>")
        sb.appendLine("</gpx>")
        return sb.toString()
    }

    fun exportAndShareGpx(
        context: Context,
        tripTitle: String,
        bikeName: String,
        summary: RideTelemetrySummary
    ): GpxExportResult {
        if (summary.trackPoints.isEmpty()) {
            return GpxExportResult(success = false, message = "No GPS track points recorded for this trip.")
        }
        return try {
            val gpxContent = buildGpxXml(tripTitle, bikeName, summary)
            val fileName = buildExportFileName(tripTitle, "gpx")

            val cacheDir = File(context.cacheDir, "tracks").apply { mkdirs() }
            val cacheFile = File(cacheDir, fileName)
            cacheFile.writeText(gpxContent, Charsets.UTF_8)

            val extDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { File(it, "tracks") }
            extDir?.mkdirs()
            val savedFile = if (extDir != null) File(extDir, fileName).apply { writeText(gpxContent, Charsets.UTF_8) } else cacheFile

            val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/gpx+xml"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, "MotoBuddy GPX Track: $tripTitle")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Export GPX Track").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching { context.startActivity(chooser) }.isSuccess

            GpxExportResult(
                success = true,
                fileName = fileName,
                savedPath = savedFile.absolutePath,
                shareLaunched = launched,
                message = "Saved $fileName (${summary.trackPoints.size} pts)"
            )
        } catch (e: Exception) {
            GpxExportResult(success = false, message = e.message ?: "Failed to export GPX track")
        }
    }

    /**
     * Composites a captured MapLibre snapshot with Strava-inspired ride telemetry into a shareable PNG card.
     */
    fun exportAndShareRideMapCard(
        context: Context,
        mapBitmap: Bitmap,
        tripTitle: String,
        bikeName: String,
        displayDate: String,
        distanceText: String,
        timeText: String,
        topSpeedText: String,
        maxLeftLeanDeg: Float,
        maxRightLeanDeg: Float
    ): GpxExportResult {
        return try {
            val cardWidth = mapBitmap.width.coerceAtLeast(1080)
            val aspect = mapBitmap.height.toFloat() / mapBitmap.width.coerceAtLeast(1).toFloat()
            val mapHeight = (cardWidth * aspect).roundToInt().coerceIn(540, 1200)
            val footerHeight = 250
            val cardBitmap = Bitmap.createBitmap(cardWidth, mapHeight + footerHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(cardBitmap)

            canvas.drawColor(Color.parseColor("#0B0F14"))
            val srcRect = Rect(0, 0, mapBitmap.width, mapBitmap.height)
            val dstRect = Rect(0, 0, cardWidth, mapHeight)
            canvas.drawBitmap(mapBitmap, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))

            // Strava-orange accent strip separating map image from footer metrics
            val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FC4C02")
            }
            canvas.drawRect(0f, mapHeight.toFloat(), cardWidth.toFloat(), (mapHeight + 6).toFloat(), stripePaint)

            val pad = 44f
            val baseFooterY = mapHeight + 52f

            val badgeText = "MOTOBUDDY"
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 22f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val badgeWidth = badgePaint.measureText(badgeText) + 34f
            val badgeRect = RectF(cardWidth - pad - badgeWidth, baseFooterY - 30f, cardWidth - pad, baseFooterY + 12f)
            canvas.drawRoundRect(badgeRect, 12f, 12f, stripePaint)
            canvas.drawText(badgeText, badgeRect.left + 17f, baseFooterY - 2f, badgePaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val safeTitle = truncateToWidth(tripTitle, titlePaint, cardWidth - pad * 2f - badgeWidth - 20f)
            canvas.drawText(safeTitle, pad, baseFooterY, titlePaint)

            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#9BA8B4")
                textSize = 23f
            }
            canvas.drawText("$displayDate  •  $bikeName", pad, baseFooterY + 34f, subPaint)

            val colWidth = (cardWidth - pad * 2f) / 4f
            val labelY = mapHeight + 148f
            val valueY = mapHeight + 196f

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#8A97A6")
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val stats = listOf(
                Triple("DISTANCE", distanceText, "#FC4C02"),
                Triple("TIME TAKEN", timeText, "#FFFFFF"),
                Triple("TOP SPEED", topSpeedText, "#00D4FF"),
                Triple("MAX LEAN", "${maxLeftLeanDeg}°L / ${maxRightLeanDeg}°R", "#FF8A00")
            )
            stats.forEachIndexed { idx, (label, value, hexColor) ->
                val x = pad + colWidth * idx
                canvas.drawText(label, x, labelY, labelPaint)
                val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor(hexColor)
                    textSize = if (idx == 3) 26f else 32f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText(value, x, valueY, valPaint)
            }

            val fileName = buildExportFileName(tripTitle, "png")
            val cacheDir = File(context.cacheDir, "ride_cards").apply { mkdirs() }
            val cacheFile = File(cacheDir, fileName)
            FileOutputStream(cacheFile).use { out ->
                cardBitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }

            val extDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)?.let { File(it, "MotoBuddy") }
            extDir?.mkdirs()
            val savedFile = if (extDir != null) {
                File(extDir, fileName).apply {
                    FileOutputStream(this).use { out ->
                        cardBitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                    }
                }
            } else cacheFile
            cardBitmap.recycle()

            val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_TEXT, "$tripTitle • Distance Covered: $distanceText • Time: $timeText • Top Speed: $topSpeedText")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share Ride Map Card").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching { context.startActivity(chooser) }.isSuccess

            GpxExportResult(
                success = true,
                fileName = fileName,
                savedPath = savedFile.absolutePath,
                shareLaunched = launched,
                message = "Saved Ride Map Card ($fileName)"
            )
        } catch (e: Exception) {
            GpxExportResult(success = false, message = e.message ?: "Failed to capture ride map card")
        }
    }

    internal fun buildExportFileName(tripTitle: String, extension: String): String {
        val safeName = tripTitle
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "motobuddy_ride" }
            .take(40)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${safeName}_${stamp}.$extension"
    }

    private fun truncateToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.length > 3 && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return "$trimmed…"
    }

    private fun escapeXml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
