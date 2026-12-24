package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.OnboardingRecord
import java.io.File
import java.io.FileOutputStream

object IdCardGenerator {

    fun exportIdCardPdf(
        context: Context,
        orgName: String,
        emergencyPhone: String,
        record: OnboardingRecord
    ): Result<File> = runCatching {
        val dir = File(context.filesDir, "idcards").apply { mkdirs() }
        val safeCode = record.employeeCode.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "ID_CARD_$safeCode.pdf")

        // Standard CR80 aspect scaled for crisp print (600 x 380 pt)
        val w = 600
        val h = 380
        val doc = PdfDocument()

        val logoBmp = loadLogoBitmap(context)

        // Page 1: Front of ID Card
        val frontPage = doc.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create())
        drawFront(frontPage.canvas, w.toFloat(), h.toFloat(), orgName, emergencyPhone, record, logoBmp)
        doc.finishPage(frontPage)

        // Page 2: Back of ID Card with Terms & Field Officer Signature
        val backPage = doc.startPage(PdfDocument.PageInfo.Builder(w, h, 2).create())
        drawBack(backPage.canvas, w.toFloat(), h.toFloat(), orgName, emergencyPhone, record, logoBmp)
        doc.finishPage(backPage)

        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        ExternalActions.shareFile(context, uri, "application/pdf", "Share Employee ID Card (${record.fullName})")
        file
    }

    private fun drawFront(
        c: Canvas,
        w: Float,
        h: Float,
        orgName: String,
        emergencyPhone: String,
        r: OnboardingRecord,
        logoBmp: Bitmap?
    ) {
        c.drawColor(Color.WHITE)
        val headerPaint = Paint().apply { color = Color.parseColor("#0F172A") }
        val accentPaint = Paint().apply { color = Color.parseColor("#1D4ED8") }
        c.drawRect(0f, 0f, w, 92f, headerPaint)
        c.drawRect(0f, 92f, w, 100f, accentPaint)

        drawLogoBadge(c, logoBmp, RectF(w - 110f, 12f, w - 24f, 82f))

        val orgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 24f; isFakeBoldText = true
        }
        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1"); textSize = 12f
        }
        c.drawText(orgName.uppercase(), 28f, 44f, orgPaint)
        c.drawText("AUTHORIZED EMPLOYEE IDENTITY CARD · ${r.branchName}", 28f, 68f, tagPaint)

        // Photo Frame
        val photoRect = RectF(28f, 126f, 168f, 294f)
        val bgPaint = Paint().apply { color = Color.parseColor("#E2E8F0") }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#1D4ED8"); style = Paint.Style.STROKE; strokeWidth = 3f
        }
        c.drawRoundRect(photoRect, 12f, 12f, bgPaint)
        val photoBmp = loadBitmap(r.profilePhotoPath)
        if (photoBmp != null) {
            c.drawBitmap(photoBmp, null, photoRect, null)
        } else {
            val initPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A"); textSize = 48f; isFakeBoldText = true; textAlign = Paint.Align.CENTER
            }
            val initials = r.fullName.split(" ").filter { it.isNotBlank() }.take(2)
                .joinToString("") { it.take(1).uppercase() }.ifBlank { "SG" }
            c.drawText(initials, photoRect.centerX(), photoRect.centerY() + 16f, initPaint)
        }
        c.drawRoundRect(photoRect, 12f, 12f, borderPaint)

        // Details
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 24f; isFakeBoldText = true
        }
        val rolePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8"); textSize = 15f; isFakeBoldText = true
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B"); textSize = 11f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 13.5f; isFakeBoldText = true
        }

        val lx = 196f
        c.drawText(r.fullName, lx, 150f, namePaint)
        c.drawText(r.designation.ifBlank { "Operations Staff" }, lx, 174f, rolePaint)

        val rows = listOf(
            "EMPLOYEE ID" to r.employeeCode,
            "BRANCH" to r.branchName,
            "MOBILE" to r.phone,
            "BLOOD GROUP" to r.bloodGroup.ifBlank { "N/A" },
            "STATUS" to if (r.status == "APPROVED") "VERIFIED & ACTIVE" else r.status
        )
        var ry = 204f
        rows.forEach { (k, v) ->
            c.drawText(k, lx, ry, labelPaint)
            c.drawText(v, lx + 115f, ry, valPaint)
            ry += 22f
        }

        // Footer Band
        val footerPaint = Paint().apply { color = Color.parseColor("#F1F5F9") }
        c.drawRect(0f, h - 56f, w, h, footerPaint)
        val emPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DC2626"); textSize = 11.5f; isFakeBoldText = true
        }
        c.drawText("EMERGENCY SOS: ${emergencyPhone.ifBlank { "112" }}", 28f, h - 24f, emPaint)

        val sigHint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155"); textSize = 10f; textAlign = Paint.Align.RIGHT
        }
        val officerBmp = loadBitmap(r.officerSigPath)
        if (officerBmp != null) {
            c.drawBitmap(officerBmp, null, RectF(w - 165f, h - 54f, w - 28f, h - 20f), null)
        }
        c.drawText("Field Officer Signature", w - 28f, h - 9f, sigHint)
    }

    private fun drawBack(
        c: Canvas,
        w: Float,
        h: Float,
        orgName: String,
        emergencyPhone: String,
        r: OnboardingRecord,
        logoBmp: Bitmap?
    ) {
        c.drawColor(Color.WHITE)
        val headerPaint = Paint().apply { color = Color.parseColor("#1E293B") }
        c.drawRect(0f, 0f, w, 56f, headerPaint)
        drawLogoBadge(c, logoBmp, RectF(w - 76f, 6f, w - 24f, 50f))
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 16f; isFakeBoldText = true
        }
        c.drawText("TERMS & CONDITIONS · ${r.employeeCode}", 28f, 35f, titlePaint)

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155"); textSize = 11.5f
        }
        val terms = listOf(
            "1. This identity card is the property of $orgName and is non-transferable.",
            "2. Employees must wear this card visibly while on assigned branch premises.",
            "3. In case of loss or damage, report immediately to the Site Supervisor / Admin.",
            "4. Emergency helpline: ${emergencyPhone.ifBlank { "112" }} · Branch: ${r.branchName}.",
            "5. If found, please return to the nearest $orgName branch office."
        )
        var ty = 92f
        terms.forEach { line ->
            c.drawText(line, 28f, ty, bodyPaint)
            ty += 24f
        }

        // Statutory summary
        val statBg = Paint().apply { color = Color.parseColor("#F8FAFC") }
        val statBorder = Paint().apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE }
        c.drawRoundRect(28f, 214f, w - 28f, 286f, 8f, 8f, statBg)
        c.drawRoundRect(28f, 214f, w - 28f, 286f, 8f, 8f, statBorder)
        val statPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 11f
        }
        c.drawText("Relative Contact: ${r.rel1Name} (${r.rel1Phone})", 44f, 240f, statPaint)
        c.drawText("UAN: ${r.uanNo.ifBlank { "—" }}   ·   ESIC: ${r.esicNo.ifBlank { "—" }}   ·   DOB: ${r.dob.ifBlank { "—" }}", 44f, 266f, statPaint)

        // Signatures row
        val sigLine = Paint().apply { color = Color.parseColor("#64748B"); strokeWidth = 1f }
        c.drawLine(28f, 344f, 228f, 344f, sigLine)
        c.drawLine(w - 228f, 344f, w - 28f, 344f, sigLine)

        loadBitmap(r.empSigPath)?.let {
            c.drawBitmap(it, null, RectF(34f, 296f, 222f, 342f), null)
        }
        loadBitmap(r.officerSigPath)?.let {
            c.drawBitmap(it, null, RectF(w - 222f, 296f, w - 34f, 342f), null)
        }

        val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569"); textSize = 10.5f; isFakeBoldText = true
        }
        c.drawText("Employee Signature", 28f, 362f, capPaint)
        c.drawText("Authorized Field Officer (${r.approvedBy.ifBlank { "Admin" }})", w - 228f, 362f, capPaint)
    }

    private fun drawLogoBadge(c: Canvas, logoBmp: Bitmap?, box: RectF) {
        if (logoBmp == null) return
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        c.drawRoundRect(box, 6f, 6f, bg)
        val pad = 4f
        val availW = (box.width() - pad * 2).coerceAtLeast(1f)
        val availH = (box.height() - pad * 2).coerceAtLeast(1f)
        val ratio = logoBmp.width.toFloat() / logoBmp.height.toFloat().coerceAtLeast(1f)
        val drawW: Float
        val drawH: Float
        if (availW / availH > ratio) {
            drawH = availH
            drawW = availH * ratio
        } else {
            drawW = availW
            drawH = availW / ratio
        }
        val left = box.centerX() - drawW / 2f
        val top = box.centerY() - drawH / 2f
        c.drawBitmap(logoBmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun loadLogoBitmap(context: Context): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        BitmapFactory.decodeResource(context.resources, R.drawable.securise_logo, opts)
    }.getOrNull()

    private fun loadBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        return runCatching {
            val f = File(path)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        }.getOrNull()
    }
}
