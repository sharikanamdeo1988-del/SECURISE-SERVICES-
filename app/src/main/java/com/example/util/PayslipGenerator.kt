package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.PayslipRecord
import com.example.data.amountInWordsIndian
import com.example.data.formatDateTime
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object PayslipGenerator {

    private const val PAGE_W = 595 // A4 Portrait pt
    private const val PAGE_H = 842
    private const val MARGIN = 32f

    fun exportPayslipPdf(
        context: Context,
        orgName: String,
        payslip: PayslipRecord
    ): Result<File> = runCatching {
        val dir = File(context.filesDir, "payslips").apply { mkdirs() }
        val safeEmp = payslip.employeeCode.ifBlank { payslip.employeeName }
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .take(28)
        val safeMonth = payslip.monthKey.replace(Regex("[^0-9-]"), "_")
        val file = File(dir, "PAYSLIP_${safeEmp}_${safeMonth}.pdf")

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
        val logoBmp = loadLogoBitmap(context)
        drawPayslipPage(page.canvas, PAGE_W.toFloat(), PAGE_H.toFloat(), orgName, payslip, logoBmp)
        doc.finishPage(page)

        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        ExternalActions.shareFile(
            context,
            uri,
            "application/pdf",
            "Share Payslip - ${payslip.employeeName} (${payslip.monthKey})"
        )
        file
    }

    private fun drawPayslipPage(
        c: Canvas,
        w: Float,
        h: Float,
        orgName: String,
        p: PayslipRecord,
        logoBmp: Bitmap?
    ) {
        c.drawColor(Color.WHITE)

        val navy = Color.parseColor("#0F172A")
        val slate = Color.parseColor("#1E293B")
        val blue = Color.parseColor("#1D4ED8")
        val softBlue = Color.parseColor("#EFF6FF")
        val blueBorder = Color.parseColor("#BFDBFE")
        val softGray = Color.parseColor("#F8FAFC")
        val zebraGray = Color.parseColor("#F1F5F9")
        val borderGray = Color.parseColor("#CBD5E1")
        val green = Color.parseColor("#059669")
        val greenSoft = Color.parseColor("#ECFDF5")
        val muted = Color.parseColor("#475569")

        val headerPaint = Paint().apply { color = navy }
        val accentPaint = Paint().apply { color = blue }
        val softPaint = Paint().apply { color = softGray }
        val zebraPaint = Paint().apply { color = zebraGray }
        val boxStroke = Paint().apply { color = borderGray; style = Paint.Style.STROKE; strokeWidth = 0.9f }
        val blueBoxFill = Paint().apply { color = softBlue }
        val blueBoxStroke = Paint().apply { color = blueBorder; style = Paint.Style.STROKE; strokeWidth = 1f }
        val greenFill = Paint().apply { color = greenSoft }
        val greenStroke = Paint().apply { color = green; style = Paint.Style.STROKE; strokeWidth = 1.2f }
        val thPaint = Paint().apply { color = slate }

        val orgTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 18f; isFakeBoldText = true
        }
        val subWhitePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1"); textSize = 10f
        }
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 10.5f; isFakeBoldText = true
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted; textSize = 9f
        }
        val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 9.5f; isFakeBoldText = true
        }
        val thTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 9.5f; isFakeBoldText = true
        }
        val rightValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 9.5f; textAlign = Paint.Align.RIGHT
        }
        val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 10f; isFakeBoldText = true; textAlign = Paint.Align.RIGHT
        }

        // Top Header Band
        c.drawRect(0f, 0f, w, 92f, headerPaint)
        c.drawRect(0f, 92f, w, 98f, accentPaint)
        drawLogoBadge(c, logoBmp, RectF(w - MARGIN - 80f, 14f, w - MARGIN, 78f))

        val maxTitleW = w - MARGIN * 2 - 96f
        c.drawText(
            TextUtils.ellipsize(orgName.uppercase(Locale.US), orgTitlePaint, maxTitleW, TextUtils.TruncateAt.END).toString(),
            MARGIN, 38f, orgTitlePaint
        )
        c.drawText("STATUTORY SALARY PAYSLIP · MONTH: ${p.monthKey}", MARGIN, 58f, subWhitePaint)
        c.drawText("Slip No: ${p.slipNumber.ifBlank { "AUTO" }}  ·  Branch: ${p.branchName.ifBlank { "All Branches" }}", MARGIN, 76f, subWhitePaint)

        // Employee & Compliance Details Card
        var y = 114f
        val contentW = w - MARGIN * 2
        val empBox = RectF(MARGIN, y, w - MARGIN, y + 126f)
        c.drawRoundRect(empBox, 8f, 8f, softPaint)
        c.drawRoundRect(empBox, 8f, 8f, boxStroke)

        c.drawText("EMPLOYEE & STATUTORY COMPLIANCE DETAILS", MARGIN + 12f, y + 18f, sectionTitlePaint)
        c.drawLine(MARGIN + 10f, y + 25f, w - MARGIN - 10f, y + 25f, boxStroke)

        val col1X = MARGIN + 12f
        val col1ValX = MARGIN + 98f
        val col2X = MARGIN + contentW / 2f + 10f
        val col2ValX = col2X + 88f
        val halfMax = contentW / 2f - 108f

        val leftRows = listOf(
            "Employee Name" to p.employeeName,
            "Employee Code" to p.employeeCode.ifBlank { "—" },
            "Department" to p.departmentName.ifBlank { "—" },
            "Designation" to p.designation.ifBlank { "—" },
            "Branch / Site" to p.branchName.ifBlank { "—" }
        )
        val rightRows = listOf(
            "PAN Number" to p.panNo.ifBlank { "—" },
            "UAN (PF No)" to p.uanNo.ifBlank { "—" },
            "ESIC Number" to p.esicNo.ifBlank { "—" },
            "Bank Name" to p.bankName.ifBlank { "—" },
            "A/C · IFSC" to listOf(p.bankAccount, p.bankIfsc).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "—" }
        )

        var ry = y + 43f
        for (i in leftRows.indices) {
            c.drawText(leftRows[i].first, col1X, ry, labelPaint)
            c.drawText(
                TextUtils.ellipsize(leftRows[i].second, valPaint, halfMax, TextUtils.TruncateAt.END).toString(),
                col1ValX, ry, valPaint
            )
            c.drawText(rightRows[i].first, col2X, ry, labelPaint)
            c.drawText(
                TextUtils.ellipsize(rightRows[i].second, valPaint, halfMax, TextUtils.TruncateAt.END).toString(),
                col2ValX, ry, valPaint
            )
            ry += 18f
        }

        // Attendance Summary Strip
        y += 140f
        val stripGap = 8f
        val stripItems = listOf(
            "Month Days" to p.totalMonthDays.toString(),
            "Payable Days" to fmtNum(p.payableDays),
            "Worked Hours" to "${fmtNum(p.workedHours)} hrs",
            "Overtime Hours" to "${fmtNum(p.overtimeHours)} hrs"
        )
        val cardW = (contentW - stripGap * (stripItems.size - 1)) / stripItems.size
        stripItems.forEachIndexed { idx, (lbl, v) ->
            val left = MARGIN + idx * (cardW + stripGap)
            val rect = RectF(left, y, left + cardW, y + 46f)
            c.drawRoundRect(rect, 6f, 6f, blueBoxFill)
            c.drawRoundRect(rect, 6f, 6f, blueBoxStroke)
            val vPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = blue; textSize = 13f; isFakeBoldText = true
            }
            c.drawText(v, left + 10f, y + 22f, vPaint)
            c.drawText(lbl, left + 10f, y + 37f, labelPaint)
        }

        // Earnings vs Deductions Table
        y += 64f
        val halfW = contentW / 2f
        val tableTop = y
        c.drawRect(MARGIN, y, w - MARGIN, y + 26f, thPaint)
        c.drawText("EARNINGS", MARGIN + 10f, y + 17f, thTextPaint)
        val rightTh = Paint(thTextPaint).apply { textAlign = Paint.Align.RIGHT }
        c.drawText("AMOUNT (INR)", MARGIN + halfW - 10f, y + 17f, rightTh)
        c.drawText("STATUTORY DEDUCTIONS", MARGIN + halfW + 10f, y + 17f, thTextPaint)
        c.drawText("AMOUNT (INR)", w - MARGIN - 10f, y + 17f, rightTh)
        y += 26f

        val earnings = listOf(
            "Basic Salary" to p.basicPay,
            "House Rent Allowance (HRA)" to p.hra,
            "Conveyance Allowance" to p.conveyance,
            "Special Allowance" to p.specialAllowance,
            "Overtime Pay" to p.overtimePay
        )
        val deductions = listOf(
            (if (p.pfEnabled) "PF Employee (12%)" else "PF Employee (Exempt)") to p.pfEmployee,
            (if (p.esicEnabled) "ESIC Employee (0.75%)" else "ESIC Employee (Exempt)") to p.esicEmployee,
            "Professional Tax (PT)" to p.professionalTax,
            "TDS (Income Tax)" to p.tds,
            "Advance / Loan Deduction" to p.advanceDeduction
        )

        val rowH = 24f
        for (i in earnings.indices) {
            if (i % 2 == 1) c.drawRect(MARGIN, y, w - MARGIN, y + rowH, zebraPaint)
            c.drawText(earnings[i].first, MARGIN + 10f, y + 16f, labelPaint.apply { color = navy })
            c.drawText(fmtInr(earnings[i].second), MARGIN + halfW - 10f, y + 16f, rightValPaint)
            c.drawText(deductions[i].first, MARGIN + halfW + 10f, y + 16f, labelPaint.apply { color = navy })
            c.drawText(fmtInr(deductions[i].second), w - MARGIN - 10f, y + 16f, rightValPaint)
            y += rowH
            c.drawLine(MARGIN, y, w - MARGIN, y, boxStroke)
        }
        labelPaint.color = muted

        // Table Totals Row
        c.drawRect(MARGIN, y, w - MARGIN, y + 28f, blueBoxFill)
        val totLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = navy; textSize = 10f; isFakeBoldText = true }
        c.drawText("TOTAL GROSS EARNINGS", MARGIN + 10f, y + 18f, totLabel)
        c.drawText(fmtInr(p.grossEarnings), MARGIN + halfW - 10f, y + 18f, rightBoldPaint)
        c.drawText("TOTAL DEDUCTIONS", MARGIN + halfW + 10f, y + 18f, totLabel)
        c.drawText(fmtInr(p.totalDeductions), w - MARGIN - 10f, y + 18f, rightBoldPaint)
        y += 28f

        // Outer table borders and center divider
        c.drawRect(MARGIN, tableTop, w - MARGIN, y, boxStroke)
        c.drawLine(MARGIN + halfW, tableTop, MARGIN + halfW, y, boxStroke)

        // Employer Compliance Contributions Box
        y += 18f
        val compBox = RectF(MARGIN, y, w - MARGIN, y + 66f)
        c.drawRoundRect(compBox, 8f, 8f, softPaint)
        c.drawRoundRect(compBox, 8f, 8f, boxStroke)
        c.drawText("EMPLOYER STATUTORY COMPLIANCE CONTRIBUTIONS (FOR COMPLIANCE RECORD)", MARGIN + 12f, y + 18f, sectionTitlePaint)
        c.drawLine(MARGIN + 10f, y + 25f, w - MARGIN - 10f, y + 25f, boxStroke)
        val erItems = listOf(
            "Employer PF (13%)" to fmtInr(p.pfEmployer),
            "Employer ESIC (3.25%)" to fmtInr(p.esicEmployer),
            "Total Cost to Company" to fmtInr(p.grossEarnings + p.pfEmployer + p.esicEmployer)
        )
        val eColW = contentW / 3f
        erItems.forEachIndexed { idx, (lbl, v) ->
            val ex = MARGIN + 12f + idx * eColW
            c.drawText(lbl, ex, y + 40f, labelPaint)
            c.drawText(v, ex, y + 55f, valPaint)
        }

        // Net Payable Highlight Banner
        y += 84f
        val netRect = RectF(MARGIN, y, w - MARGIN, y + 74f)
        c.drawRoundRect(netRect, 10f, 10f, greenFill)
        c.drawRoundRect(netRect, 10f, 10f, greenStroke)
        val netCaption = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = green; textSize = 10f; isFakeBoldText = true }
        val netAmountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy; textSize = 22f; isFakeBoldText = true; textAlign = Paint.Align.RIGHT
        }
        val wordsPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = slate; textSize = 9.5f; isFakeBoldText = true }
        c.drawText("NET PAYABLE SALARY (TAKE HOME)", MARGIN + 16f, y + 24f, netCaption)
        c.drawText(fmtInr(p.netPay), w - MARGIN - 16f, y + 34f, netAmountPaint)
        val words = "In Words: ${amountInWordsIndian(p.netPay)}"
        c.drawText(
            TextUtils.ellipsize(words, wordsPaint, contentW - 32f, TextUtils.TruncateAt.END).toString(),
            MARGIN + 16f, y + 56f, wordsPaint
        )

        // Notes / Compliance Notice
        y += 96f
        val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 8.5f }
        c.drawText("• This is a computer-generated statutory payslip produced by $orgName (ShiftGuard ERP).", MARGIN, y, notePaint)
        c.drawText("• PF & ESIC deductions follow Indian statutory wage ceilings and active employee eligibility toggles.", MARGIN, y + 14f, notePaint)
        c.drawText("• Generated by: ${p.generatedBy.ifBlank { "Authorized Admin" }} on ${formatDateTime(p.generatedAtMs)}.", MARGIN, y + 28f, notePaint)

        // Signature Footer
        val sigY = h - 108f
        c.drawLine(MARGIN, sigY, MARGIN + 190f, sigY, boxStroke)
        c.drawLine(w - MARGIN - 190f, sigY, w - MARGIN, sigY, boxStroke)
        c.drawText("Employee Signature", MARGIN, sigY + 15f, labelPaint)
        c.drawText("Authorized Signatory ($orgName)", w - MARGIN - 190f, sigY + 15f, labelPaint)

        // Page Footer
        c.drawLine(MARGIN, h - 42f, w - MARGIN, h - 42f, boxStroke)
        c.drawText("ShiftGuard ERP · Confidential Payroll Document · ${p.slipNumber}", MARGIN, h - 24f, notePaint)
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

    private fun fmtInr(v: Double): String = "Rs. %,.2f".format(Locale.US, v)

    private fun fmtNum(v: Double): String =
        if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)
}
