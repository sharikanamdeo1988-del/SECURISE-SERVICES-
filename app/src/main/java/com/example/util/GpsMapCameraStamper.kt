package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.location.Geocoder
import android.media.ExifInterface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GpsStampInfo(
    val actionLabel: String, // "PUNCH IN" or "PUNCH OUT"
    val employeeName: String,
    val shiftName: String,
    val branchName: String,
    val addressLine: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val distanceMeters: Long,
    val withinRadius: Boolean,
    val timestampMs: Long
)

object GpsMapCameraStamper {

    suspend fun resolveAddress(context: Context, lat: Double, lng: Double): String =
        withContext(Dispatchers.IO) {
            if (lat == 0.0 && lng == 0.0) return@withContext "Location Unavailable"
            runCatching {
                val geocoder = Geocoder(context, Locale.getDefault())
                @Suppress("DEPRECATION")
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    var result: String? = null
                    val latch = java.util.concurrent.CountDownLatch(1)
                    geocoder.getFromLocation(lat, lng, 1) { addresses ->
                        result = addresses.firstOrNull()?.getAddressLine(0)
                        latch.countDown()
                    }
                    latch.await(2500L, java.util.concurrent.TimeUnit.MILLISECONDS)
                    if (!result.isNullOrBlank()) return@runCatching result!!
                    emptyList()
                } else {
                    geocoder.getFromLocation(lat, lng, 1).orEmpty()
                }
                val addr = list.firstOrNull()
                addr?.getAddressLine(0)?.takeIf { it.isNotBlank() }
                    ?: listOfNotNull(addr?.subLocality, addr?.locality, addr?.adminArea).joinToString(", ")
            }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: "GPS: ${LocationHelper.formatCoords(lat, lng)}"
        }

    suspend fun stampAndSaveSelfie(
        context: Context,
        sourceFile: File,
        info: GpsStampInfo,
        prefix: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = decodeOrientedBitmap(sourceFile, maxDim = 1280)
                ?: error("Could not read captured photo.")
            val mutable = raw.copy(Bitmap.Config.ARGB_8888, true)
            if (mutable != raw) raw.recycle()

            val canvas = Canvas(mutable)
            val w = mutable.width.toFloat()
            val h = mutable.height.toFloat()
            val scale = (w / 720f).coerceIn(0.6f, 2.0f)

            // Top thin badge strip
            val topBadgeH = 44f * scale
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (info.actionLabel.contains("OUT")) {
                    Color.argb(220, 220, 38, 38)
                } else {
                    Color.argb(220, 5, 150, 105)
                }
            }
            val topPad = 16f * scale
            val badgeRect = RectF(topPad, topPad, topPad + 210f * scale, topPad + topBadgeH)
            canvas.drawRoundRect(badgeRect, 10f * scale, 10f * scale, badgeBg)
            val topText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f * scale
                isFakeBoldText = true
            }
            canvas.drawText("GPS ${info.actionLabel} ✓", badgeRect.left + 14f * scale, badgeRect.top + 28f * scale, topText)

            // Geofence status pill top-right
            val geoText = when {
                info.distanceMeters < 0L -> "GPS LIVE"
                info.withinRadius -> "IN RADIUS (${info.distanceMeters}m)"
                else -> "OUT (${info.distanceMeters}m)"
            }
            val geoPillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when {
                    info.distanceMeters < 0L -> Color.argb(210, 29, 78, 216)
                    info.withinRadius -> Color.argb(220, 5, 150, 105)
                    else -> Color.argb(220, 217, 119, 6)
                }
            }
            val geoTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 14f * scale
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val pillW = (geoTextPaint.measureText(geoText) + 28f * scale).coerceAtLeast(110f * scale)
            val pillRect = RectF(w - topPad - pillW, topPad, w - topPad, topPad + topBadgeH)
            canvas.drawRoundRect(pillRect, 10f * scale, 10f * scale, geoPillBg)
            canvas.drawText(geoText, pillRect.centerX(), pillRect.top + 27f * scale, geoTextPaint)

            // Bottom GPS Map Camera translucent overlay card
            val margin = 14f * scale
            val cardH = 176f * scale
            val cardRect = RectF(margin, h - cardH - margin, w - margin, h - margin)
            val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 15, 23, 42) }
            val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = 1.5f * scale
            }
            canvas.drawRoundRect(cardRect, 14f * scale, 14f * scale, cardBg)
            canvas.drawRoundRect(cardRect, 14f * scale, 14f * scale, cardStroke)

            // Left mini-map grid widget with geofence ring & pin
            val mapSize = cardH - 24f * scale
            val mapRect = RectF(
                cardRect.left + 12f * scale,
                cardRect.top + 12f * scale,
                cardRect.left + 12f * scale + mapSize,
                cardRect.bottom - 12f * scale
            )
            drawMiniMapPinBox(canvas, mapRect, info.withinRadius, scale)

            // Right telemetry lines
            val tx = mapRect.right + 14f * scale
            val maxTw = (cardRect.right - 14f * scale - tx).coerceAtLeast(120f)
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f * scale
                isFakeBoldText = true
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                textSize = 13.5f * scale
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#93C5FD")
                textSize = 12.5f * scale
                isFakeBoldText = true
            }
            val stampDate = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(Date(info.timestampMs))
            var ty = cardRect.top + 30f * scale

            canvas.drawText(
                TextUtils.ellipsize(info.branchName.ifBlank { "Live Site Location" }, titlePaint, maxTw, TextUtils.TruncateAt.END).toString(),
                tx, ty, titlePaint
            )
            ty += 22f * scale
            canvas.drawText(
                TextUtils.ellipsize(info.addressLine, bodyPaint, maxTw, TextUtils.TruncateAt.END).toString(),
                tx, ty, bodyPaint
            )
            ty += 21f * scale
            canvas.drawText(
                TextUtils.ellipsize(
                    "Lat ${String.format(Locale.US, "%.5f", info.latitude)}  ·  Lng ${String.format(Locale.US, "%.5f", info.longitude)}",
                    metaPaint, maxTw, TextUtils.TruncateAt.END
                ).toString(),
                tx, ty, metaPaint
            )
            ty += 21f * scale
            val accLabel = if (info.accuracyMeters > 0f) "±${info.accuracyMeters.toInt()}m" else "Live"
            canvas.drawText(
                TextUtils.ellipsize("Time: $stampDate ($accLabel)", bodyPaint, maxTw, TextUtils.TruncateAt.END).toString(),
                tx, ty, bodyPaint
            )
            ty += 21f * scale
            canvas.drawText(
                TextUtils.ellipsize("${info.employeeName} · ${info.shiftName}", bodyPaint, maxTw, TextUtils.TruncateAt.END).toString(),
                tx, ty, bodyPaint
            )
            ty += 20f * scale
            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#34D399")
                textSize = 11.5f * scale
                isFakeBoldText = true
            }
            canvas.drawText("SHIFTGUARD GPS MAP CAMERA · VERIFIED", tx, ty, brandPaint)

            val outDir = File(context.filesDir, "attendance_selfies").apply { mkdirs() }
            val outFile = File(outDir, "${prefix}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out ->
                mutable.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            mutable.recycle()
            outFile.absolutePath
        }
    }

    private fun drawMiniMapPinBox(c: Canvas, rect: RectF, withinRadius: Boolean, scale: Float) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E3A5F") }
        c.drawRoundRect(rect, 10f * scale, 10f * scale, bg)
        c.save()
        val clipPath = Path().apply { addRoundRect(rect, 10f * scale, 10f * scale, Path.Direction.CW) }
        c.clipPath(clipPath)

        // Subtle street grid lines
        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, 148, 163, 184)
            strokeWidth = 1f * scale
        }
        val step = rect.width() / 5f
        for (i in 1..4) {
            c.drawLine(rect.left + i * step, rect.top, rect.left + i * step, rect.bottom, grid)
            c.drawLine(rect.left, rect.top + i * step, rect.right, rect.top + i * step, grid)
        }
        val road = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 226, 232, 240)
            strokeWidth = 3f * scale
        }
        c.drawLine(rect.left, rect.top + rect.height() * 0.65f, rect.right, rect.top + rect.height() * 0.28f, road)
        c.drawLine(rect.left + rect.width() * 0.25f, rect.top, rect.left + rect.width() * 0.72f, rect.bottom, road)

        // Geofence ring
        val ringFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (withinRadius) Color.argb(70, 16, 185, 129) else Color.argb(70, 245, 158, 11)
        }
        val ringStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (withinRadius) Color.parseColor("#34D399") else Color.parseColor("#FBBF24")
            style = Paint.Style.STROKE
            strokeWidth = 2f * scale
        }
        c.drawCircle(rect.centerX(), rect.centerY(), rect.width() * 0.28f, ringFill)
        c.drawCircle(rect.centerX(), rect.centerY(), rect.width() * 0.28f, ringStroke)

        // Red map pin marker
        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") }
        val pinDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        c.drawCircle(rect.centerX(), rect.centerY() - 6f * scale, 10f * scale, pinPaint)
        val tri = Path().apply {
            moveTo(rect.centerX() - 8f * scale, rect.centerY() - 2f * scale)
            lineTo(rect.centerX() + 8f * scale, rect.centerY() - 2f * scale)
            lineTo(rect.centerX(), rect.centerY() + 12f * scale)
            close()
        }
        c.drawPath(tri, pinPaint)
        c.drawCircle(rect.centerX(), rect.centerY() - 6f * scale, 4f * scale, pinDot)
        c.restore()

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * scale
        }
        c.drawRoundRect(rect, 10f * scale, 10f * scale, border)
    }

    private fun decodeOrientedBitmap(file: File, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (longest / sample > maxDim) sample *= 2
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null
        val exifOrientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val degrees = when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return decoded
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated != decoded) decoded.recycle()
        return rotated
    }
}
