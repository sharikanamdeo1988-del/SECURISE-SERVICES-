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
import com.example.data.AttendanceLog
import com.example.data.GatePass
import com.example.data.OnboardingRecord
import com.example.data.PatrolLog
import com.example.data.PayslipRecord
import com.example.data.SiteVisit
import com.example.data.TankerLog
import com.example.data.WaterMotorLog
import com.example.data.formatDateTime
import com.example.data.formatDurationHoursMins
import com.example.data.formatTimeOnly
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ReportTable(
    val title: String,
    val subtitle: String,
    val fileSlug: String,
    val kpis: List<Pair<String, String>>,
    val headers: List<String>,
    val columnWeights: List<Float>,
    val rows: List<List<String>>
)

object ReportExporter {

    private const val PAGE_WIDTH = 842 // A4 Landscape in pt
    private const val PAGE_HEIGHT = 595
    private const val MARGIN = 32f

    fun buildAttendanceReport(
        orgName: String,
        branchLabel: String,
        logs: List<AttendanceLog>,
        filterSummary: String = ""
    ): ReportTable {
        val totalMins = logs.sumOf { it.durationMinutes }
        val active = logs.count { it.punchOutMs == 0L }
        val uniqueEmp = logs.map { it.employeeName.lowercase(Locale.US) }.distinct().size
        val subtitleFilter = if (filterSummary.isNotBlank()) " · $filterSummary" else ""
        return ReportTable(
            title = "Employee Attendance Report",
            subtitle = "$orgName · Branch: $branchLabel$subtitleFilter · Generated ${timestampNow()}",
            fileSlug = "attendance_report",
            kpis = listOf(
                "Total Records" to logs.size.toString(),
                "Employees" to uniqueEmp.toString(),
                "On Duty" to active.toString(),
                "Total Hours" to formatDurationHoursMins(totalMins)
            ),
            headers = listOf("Date", "Employee", "Dept / Desig", "Branch", "Shift", "In / Out", "Hours", "Geo / Status"),
            columnWeights = listOf(0.95f, 1.5f, 1.4f, 1.25f, 1.0f, 1.35f, 0.75f, 1.2f),
            rows = logs.map {
                val roleMeta = listOf(it.departmentName, it.designation).filter { s -> s.isNotBlank() }.joinToString(" · ").ifBlank { "—" }
                val inOut = "${formatTimeOnly(it.punchInMs)} - ${if (it.punchOutMs > 0L) formatTimeOnly(it.punchOutMs) else "Active"}"
                val geoTag = when {
                    it.punchInDistanceMeters >= 0L -> if (it.punchInGeofenceOk) "In (${it.punchInDistanceMeters}m)" else "Out (${it.punchInDistanceMeters}m)"
                    else -> it.status
                }
                listOf(
                    it.dateKey,
                    it.employeeName,
                    roleMeta,
                    it.branchName,
                    it.shiftName,
                    inOut,
                    if (it.punchOutMs > 0L) formatDurationHoursMins(it.durationMinutes) else "Active",
                    "$geoTag · ${it.status}"
                )
            }
        )
    }

    fun buildSiteVisitReport(orgName: String, branchLabel: String, visits: List<SiteVisit>): ReportTable {
        val totalKm = visits.sumOf { it.distanceKm }
        val completed = visits.count { it.visitStatus == "COMPLETED" }
        val approved = visits.count { it.approvalStatus == "APPROVED" }
        return ReportTable(
            title = "Site Visits & Meter KM Report",
            subtitle = "$orgName · Branch: $branchLabel · Generated ${timestampNow()}",
            fileSlug = "site_visits_km_report",
            kpis = listOf(
                "Total Visits" to visits.size.toString(),
                "Completed" to completed.toString(),
                "Approved" to approved.toString(),
                "Total Distance" to String.format(Locale.US, "%.1f km", totalKm)
            ),
            headers = listOf("Date", "Branch", "Officer", "Purpose", "Start KM", "End KM", "Total KM", "Checklist", "Approval"),
            columnWeights = listOf(0.95f, 1.3f, 1.2f, 1.2f, 0.85f, 0.85f, 0.85f, 1.1f, 0.95f),
            rows = visits.map {
                val doneCount = it.checklistResults.count { c -> c.startsWith("✓") || c.startsWith("[OK]") }
                val checkSummary = if (it.checklistResults.isEmpty()) "—" else "$doneCount/${it.checklistResults.size} OK"
                listOf(
                    it.dateKey,
                    it.branchName,
                    it.visitorName,
                    it.purpose.ifBlank { "—" },
                    String.format(Locale.US, "%.1f", it.startOdometerKm),
                    if (it.endTimeMs > 0L) String.format(Locale.US, "%.1f", it.endOdometerKm) else "Active",
                    if (it.endTimeMs > 0L) String.format(Locale.US, "%.1f", it.distanceKm) else "—",
                    checkSummary,
                    it.approvalStatus
                )
            }
        )
    }

    fun buildPatrolReport(orgName: String, branchLabel: String, logs: List<PatrolLog>): ReportTable {
        val issues = logs.count { it.status == "ISSUE_REPORTED" }
        return ReportTable(
            title = "Night Patrolling Report",
            subtitle = "$orgName · Branch: $branchLabel · Generated ${timestampNow()}",
            fileSlug = "night_patrolling_report",
            kpis = listOf(
                "Check-Ins" to logs.size.toString(),
                "Verified" to (logs.size - issues).toString(),
                "Issues Flagged" to issues.toString()
            ),
            headers = listOf("Date", "Checkpoint Area", "Branch", "Guard", "Shift", "Time", "Status", "Remarks"),
            columnWeights = listOf(1.0f, 1.7f, 1.4f, 1.3f, 1.0f, 1.0f, 1.0f, 1.8f),
            rows = logs.map {
                listOf(
                    it.dateKey,
                    it.areaName,
                    it.branchName,
                    it.guardName,
                    it.shiftName.ifBlank { "Night" },
                    formatTimeOnly(it.checkInMs),
                    it.status.replace('_', ' '),
                    it.remarks.ifBlank { "—" }
                )
            }
        )
    }

    fun buildTankerReport(orgName: String, branchLabel: String, logs: List<TankerLog>): ReportTable {
        val totalLiters = logs.sumOf { it.capacityLiters }
        val vendors = logs.map { it.vendorName.lowercase(Locale.US) }.distinct().size
        return ReportTable(
            title = "Water Tanker Management Report",
            subtitle = "$orgName · Branch: $branchLabel · Generated ${timestampNow()}",
            fileSlug = "water_tanker_report",
            kpis = listOf(
                "Total Trips" to logs.size.toString(),
                "Total Volume" to "%,d L".format(Locale.US, totalLiters),
                "Vendors" to vendors.toString()
            ),
            headers = listOf("Date", "Trip #", "Vehicle No", "Vendor", "Capacity (L)", "Branch", "Time In", "Time Out"),
            columnWeights = listOf(1.0f, 0.7f, 1.3f, 1.7f, 1.1f, 1.5f, 1.1f, 1.1f),
            rows = logs.map {
                listOf(
                    it.dateKey,
                    "#${it.tripNumber}",
                    it.vehicleNo,
                    it.vendorName,
                    "%,d".format(Locale.US, it.capacityLiters),
                    it.branchName,
                    formatTimeOnly(it.timeInMs),
                    if (it.timeOutMs > 0L) formatTimeOnly(it.timeOutMs) else "Inside"
                )
            }
        )
    }

    fun buildWaterMotorReport(orgName: String, branchLabel: String, logs: List<WaterMotorLog>): ReportTable {
        val runtime = logs.sumOf { it.motorRuntimeMinutes }
        return ReportTable(
            title = "Water Level & Motor Runtime Report",
            subtitle = "$orgName · Branch: $branchLabel · Generated ${timestampNow()}",
            fileSlug = "water_motor_report",
            kpis = listOf(
                "Checks Logged" to logs.size.toString(),
                "Motor Runtime" to "$runtime min",
                "Low Alerts" to logs.count { it.levelStatus == "LOW" }.toString()
            ),
            headers = listOf("Date", "Check Time", "Branch", "Level %", "Status", "Motor Start", "Motor End", "Mins"),
            columnWeights = listOf(1.0f, 1.0f, 1.6f, 0.9f, 1.0f, 1.1f, 1.1f, 0.8f),
            rows = logs.map {
                listOf(
                    it.dateKey,
                    it.checkTimeLabel,
                    it.branchName,
                    "${it.levelPercent}%",
                    it.levelStatus,
                    formatTimeOnly(it.motorStartMs),
                    if (it.motorEndMs > 0L) formatTimeOnly(it.motorEndMs) else if (it.motorStartMs > 0L) "Running" else "—",
                    it.motorRuntimeMinutes.toString()
                )
            }
        )
    }

    fun buildGatePassReport(
        orgName: String,
        branchLabel: String,
        passes: List<GatePass>,
        visitorsOnly: Boolean
    ): ReportTable {
        val filtered = if (visitorsOnly) passes.filter { it.passType == "VISITOR" } else passes
        return ReportTable(
            title = if (visitorsOnly) "Visitor Visit Report" else "Gate Pass Register Report",
            subtitle = "$orgName · Branch: $branchLabel · Generated ${timestampNow()}",
            fileSlug = if (visitorsOnly) "visitor_visit_report" else "gate_pass_report",
            kpis = listOf(
                "Total Entries" to filtered.size.toString(),
                "Approved" to filtered.count { it.approvalStatus == "APPROVED" }.toString(),
                "Pending" to filtered.count { it.approvalStatus == "PENDING" }.toString(),
                "Declined" to filtered.count { it.approvalStatus == "DECLINED" }.toString()
            ),
            headers = listOf("Code", "Type", "Visitor", "Phone", "Host", "Branch", "In Time", "Status"),
            columnWeights = listOf(1.0f, 0.9f, 1.5f, 1.2f, 1.4f, 1.4f, 1.1f, 1.0f),
            rows = filtered.map {
                listOf(
                    it.passCode,
                    it.passType,
                    it.visitorName,
                    it.visitorPhone,
                    it.hostName,
                    it.branchName,
                    formatDateTime(it.timeInMs),
                    it.approvalStatus
                )
            }
        )
    }

    fun buildOnboardingReport(orgName: String, branchLabel: String, records: List<OnboardingRecord>): ReportTable {
        return ReportTable(
            title = "Employee Pre-Joining Details Report",
            subtitle = "$orgName · Branch: $branchLabel · Generated ${timestampNow()}",
            fileSlug = "employee_pre_joining_report",
            kpis = listOf(
                "Total Records" to records.size.toString(),
                "Approved" to records.count { it.status == "APPROVED" }.toString(),
                "Pending" to records.count { it.status == "PENDING_APPROVAL" }.toString()
            ),
            headers = listOf("Emp ID", "Full Name", "Designation", "Mobile", "Aadhaar", "PAN", "UAN / ESIC", "Bank / IFSC", "Status"),
            columnWeights = listOf(1.1f, 1.4f, 1.1f, 1.1f, 1.2f, 1.0f, 1.3f, 1.4f, 1.0f),
            rows = records.map {
                listOf(
                    it.employeeCode,
                    it.fullName,
                    it.designation,
                    it.phone,
                    it.aadhaarNo,
                    it.panNo,
                    listOf(it.uanNo, it.esicNo).filter { s -> s.isNotBlank() }.joinToString(" / ").ifBlank { "—" },
                    "${it.bankName} (${it.bankIfsc})",
                    it.status.replace('_', ' ')
                )
            }
        )
    }

    fun buildPayrollReport(orgName: String, branchLabel: String, payslips: List<PayslipRecord>): ReportTable {
        val totalGross = payslips.sumOf { it.grossEarnings }
        val totalPfEsic = payslips.sumOf { it.pfEmployee + it.esicEmployee + it.pfEmployer + it.esicEmployer }
        val totalNet = payslips.sumOf { it.netPay }
        return ReportTable(
            title = "Payroll & Compliance Summary Report",
            subtitle = "$orgName · Branch: $branchLabel · Generated ${timestampNow()}",
            fileSlug = "payroll_compliance_report",
            kpis = listOf(
                "Total Slips" to payslips.size.toString(),
                "Total Gross" to "Rs. %,.0f".format(Locale.US, totalGross),
                "PF+ESIC Comp." to "Rs. %,.0f".format(Locale.US, totalPfEsic),
                "Total Net Pay" to "Rs. %,.0f".format(Locale.US, totalNet)
            ),
            headers = listOf("Month", "Emp Code", "Employee", "Branch", "Days", "Gross", "PF/ESIC (Emp)", "Other Ded", "Net Pay"),
            columnWeights = listOf(0.85f, 0.95f, 1.45f, 1.25f, 0.65f, 1.0f, 1.05f, 0.9f, 1.05f),
            rows = payslips.map {
                val otherDed = it.professionalTax + it.tds + it.advanceDeduction
                listOf(
                    it.monthKey,
                    it.employeeCode.ifBlank { "—" },
                    it.employeeName,
                    it.branchName,
                    if (it.payableDays % 1.0 == 0.0) it.payableDays.toLong().toString() else String.format(Locale.US, "%.1f", it.payableDays),
                    "%,.0f".format(Locale.US, it.grossEarnings),
                    "%,.0f".format(Locale.US, it.pfEmployee + it.esicEmployee),
                    "%,.0f".format(Locale.US, otherDed),
                    "%,.0f".format(Locale.US, it.netPay)
                )
            }
        )
    }

    fun exportAndSharePdf(context: Context, table: ReportTable): Result<File> = runCatching {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "${table.fileSlug}_${fileStamp()}.pdf")
        val doc = PdfDocument()

        val headerBg = Paint().apply { color = Color.parseColor("#0F172A") }
        val tableHeaderBg = Paint().apply { color = Color.parseColor("#1E293B") }
        val zebraPaint = Paint().apply { color = Color.parseColor("#F1F5F9") }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 0.8f }
        val kpiBg = Paint().apply { color = Color.parseColor("#EFF6FF") }
        val kpiStroke = Paint().apply {
            color = Color.parseColor("#BFDBFE")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        val logoBmp = loadLogoBitmap(context)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 18f; isFakeBoldText = true
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1"); textSize = 9.5f
        }
        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 8.5f; isFakeBoldText = true
        }
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A"); textSize = 8f
        }
        val kpiValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8"); textSize = 13f; isFakeBoldText = true
        }
        val kpiLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569"); textSize = 8f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B"); textSize = 8f
        }

        val contentWidth = PAGE_WIDTH - MARGIN * 2
        val totalWeight = table.columnWeights.sum().coerceAtLeast(1f)
        val colWidths = table.columnWeights.map { (it / totalWeight) * contentWidth }

        val rowHeight = 20f
        val rowsPerFirstPage = 16
        val rowsPerNextPage = 21

        val chunks = if (table.rows.isEmpty()) {
            listOf(emptyList())
        } else {
            val result = mutableListOf<List<List<String>>>()
            var idx = 0
            result.add(table.rows.subList(0, minOf(rowsPerFirstPage, table.rows.size)))
            idx += rowsPerFirstPage
            while (idx < table.rows.size) {
                val end = minOf(idx + rowsPerNextPage, table.rows.size)
                result.add(table.rows.subList(idx, end))
                idx = end
            }
            result
        }

        chunks.forEachIndexed { pageIndex, pageRows ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 68f, headerBg)
            val logoBox = RectF(PAGE_WIDTH - MARGIN - 68f, 7f, PAGE_WIDTH - MARGIN, 61f)
            drawLogoBadge(canvas, logoBmp, logoBox)

            val maxHeaderTextW = contentWidth - 82f
            val clippedTitle = TextUtils.ellipsize(table.title, titlePaint, maxHeaderTextW, TextUtils.TruncateAt.END).toString()
            val clippedSub = TextUtils.ellipsize(table.subtitle, subPaint, maxHeaderTextW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(clippedTitle, MARGIN, 32f, titlePaint)
            canvas.drawText(clippedSub, MARGIN, 51f, subPaint)

            var y = 84f
            if (pageIndex == 0 && table.kpis.isNotEmpty()) {
                val gap = 10f
                val cardW = (contentWidth - gap * (table.kpis.size - 1)) / table.kpis.size
                table.kpis.forEachIndexed { i, (label, value) ->
                    val left = MARGIN + i * (cardW + gap)
                    canvas.drawRoundRect(left, y, left + cardW, y + 44f, 6f, 6f, kpiBg)
                    canvas.drawRoundRect(left, y, left + cardW, y + 44f, 6f, 6f, kpiStroke)
                    canvas.drawText(value, left + 10f, y + 22f, kpiValPaint)
                    canvas.drawText(label, left + 10f, y + 36f, kpiLabelPaint)
                }
                y += 58f
            }

            // Table Header
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f, tableHeaderBg)
            var x = MARGIN
            table.headers.forEachIndexed { i, header ->
                canvas.drawText(header, x + 5f, y + 15f, thPaint)
                x += colWidths[i]
            }
            y += 24f

            if (pageRows.isEmpty()) {
                canvas.drawText("No records found for this filter.", MARGIN + 8f, y + 20f, cellPaint)
            } else {
                pageRows.forEachIndexed { rowIdx, row ->
                    if (rowIdx % 2 == 1) {
                        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, zebraPaint)
                    }
                    x = MARGIN
                    row.forEachIndexed { colIdx, rawText ->
                        val maxW = (colWidths.getOrElse(colIdx) { 60f } - 8f).coerceAtLeast(16f)
                        val clipped = TextUtils.ellipsize(rawText, cellPaint, maxW, TextUtils.TruncateAt.END).toString()
                        canvas.drawText(clipped, x + 5f, y + 13f, cellPaint)
                        x += colWidths.getOrElse(colIdx) { 60f }
                    }
                    y += rowHeight
                    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                }
            }

            canvas.drawText(
                "ShiftGuard ERP · Page ${pageIndex + 1} of ${chunks.size}",
                MARGIN,
                PAGE_HEIGHT - 16f,
                footerPaint
            )
            doc.finishPage(page)
        }

        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        ExternalActions.shareFile(context, uri, "application/pdf", "Share ${table.title} (PDF)")
        file
    }

    /**
     * Generates a genuine OOXML Excel workbook (.xlsx) that embeds the official logo PNG
     * (xl/media/logo.png) and opens cleanly in Microsoft Excel, WPS Office, and Google Sheets.
     */
    fun exportAndShareExcel(context: Context, table: ReportTable): Result<File> = runCatching {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "${table.fileSlug}_${fileStamp()}.xlsx")

        val logoBytes = context.resources.openRawResource(R.drawable.securise_logo).use { it.readBytes() }
        val sheetName = xmlEscape(table.title.replace(Regex("[\\\\/*?:\\[\\]]"), " ").trim().take(28).ifBlank { "Report" })

        val colCount = maxOf(table.headers.size, 2)
        val lastCol = colLetter(colCount - 1)
        val kpiText = table.kpis.joinToString("   |   ") { "${it.first}: ${it.second}" }

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="png" ContentType="image/png"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  <Override PartName="/xl/drawings/drawing1.xml" ContentType="application/vnd.openxmlformats-officedocument.drawing+xml"/>
</Types>"""

        val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="$sheetName" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val workbookRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="5">
    <font><sz val="10"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
    <font><b/><sz val="14"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
    <font><sz val="9.5"/><color rgb="FF475569"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="9.5"/><color rgb="FF1D4ED8"/><name val="Calibri"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0F172A"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFCBD5E1"/></left>
      <right style="thin"><color rgb="FFCBD5E1"/></right>
      <top style="thin"><color rgb="FFCBD5E1"/></top>
      <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="7">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment vertical="center"/></xf>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment vertical="center"/></xf>
    <xf numFmtId="0" fontId="3" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="4" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment vertical="center"/></xf>
  </cellXfs>
  <cellStyles count="1">
    <cellStyle name="Normal" xfId="0" builtinId="0"/>
  </cellStyles>
</styleSheet>"""

        val sheetXml = StringBuilder().apply {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""").append('\n')
            append(
                """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
 xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">"""
            ).append('\n')
            append("""  <sheetViews><sheetView workbookViewId="0"/></sheetViews>""").append('\n')
            append("""  <sheetFormatPr defaultRowHeight="18"/>""").append('\n')
            append("  <cols>\n")
            for (c in 0 until colCount) {
                val baseW = (table.columnWeights.getOrElse(c) { 1.2f } * 13f).coerceAtLeast(13f)
                val colW = if (c == 0) maxOf(baseW, 16f) else baseW
                append("""    <col min="${c + 1}" max="${c + 1}" width="${String.format(Locale.US, "%.1f", colW)}" customWidth="1"/>""").append('\n')
            }
            append("  </cols>\n")
            append("  <sheetData>\n")

            // Rows 1-3 reserve height for the embedded logo in column A, title/subtitle/KPIs start at column B
            append("""    <row r="1" ht="24" customHeight="1">${inlineCell("B1", table.title, 1)}</row>""").append('\n')
            append("""    <row r="2" ht="20" customHeight="1">${inlineCell("B2", table.subtitle, 2)}</row>""").append('\n')
            append("""    <row r="3" ht="20" customHeight="1">${inlineCell("B3", kpiText, 6)}</row>""").append('\n')
            append("""    <row r="4" ht="10" customHeight="1"/>""").append('\n')

            // Row 5: Styled header row
            append("""    <row r="5" ht="24" customHeight="1">""")
            table.headers.forEachIndexed { colIdx, h ->
                append(inlineCell("${colLetter(colIdx)}5", h, 3))
            }
            append("</row>\n")

            // Row 6+: Data rows with zebra striping
            table.rows.forEachIndexed { rowIdx, row ->
                val excelRow = 6 + rowIdx
                val styleId = if (rowIdx % 2 == 1) 5 else 4
                append("""    <row r="$excelRow" ht="20" customHeight="1">""")
                row.forEachIndexed { colIdx, cellVal ->
                    append(inlineCell("${colLetter(colIdx)}$excelRow", cellVal, styleId))
                }
                append("</row>\n")
            }

            append("  </sheetData>\n")
            if (colCount > 2) {
                append("""  <mergeCells count="3">""").append('\n')
                append("""    <mergeCell ref="B1:${lastCol}1"/>""").append('\n')
                append("""    <mergeCell ref="B2:${lastCol}2"/>""").append('\n')
                append("""    <mergeCell ref="B3:${lastCol}3"/>""").append('\n')
                append("  </mergeCells>\n")
            }
            append("""  <pageMargins left="0.4" right="0.4" top="0.5" bottom="0.5" header="0.2" footer="0.2"/>""").append('\n')
            append("""  <drawing r:id="rId1"/>""").append('\n')
            append("</worksheet>")
        }.toString()

        val sheetRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawing1.xml"/>
</Relationships>"""

        val drawingXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<xdr:wsDr xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing"
          xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <xdr:oneCellAnchor>
    <xdr:from>
      <xdr:col>0</xdr:col>
      <xdr:colOff>47625</xdr:colOff>
      <xdr:row>0</xdr:row>
      <xdr:rowOff>47625</xdr:rowOff>
    </xdr:from>
    <xdr:ext cx="762000" cy="661360"/>
    <xdr:pic>
      <xdr:nvPicPr>
        <xdr:cNvPr id="1" name="CompanyLogo"/>
        <xdr:cNvPicPr><a:picLocks noChangeAspect="1"/></xdr:cNvPicPr>
      </xdr:nvPicPr>
      <xdr:blipFill>
        <a:blip r:embed="rId1"/>
        <a:stretch><a:fillRect/></a:stretch>
      </xdr:blipFill>
      <xdr:spPr>
        <a:xfrm>
          <a:off x="0" y="0"/>
          <a:ext cx="762000" cy="661360"/>
        </a:xfrm>
        <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
      </xdr:spPr>
    </xdr:pic>
    <xdr:clientData/>
  </xdr:oneCellAnchor>
</xdr:wsDr>"""

        val drawingRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/logo.png"/>
</Relationships>"""

        ZipOutputStream(FileOutputStream(file)).use { zip ->
            fun putText(entryName: String, content: String) {
                zip.putNextEntry(ZipEntry(entryName))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            putText("[Content_Types].xml", contentTypesXml)
            putText("_rels/.rels", rootRelsXml)
            putText("xl/workbook.xml", workbookXml)
            putText("xl/_rels/workbook.xml.rels", workbookRelsXml)
            putText("xl/styles.xml", stylesXml)
            putText("xl/worksheets/sheet1.xml", sheetXml)
            putText("xl/worksheets/_rels/sheet1.xml.rels", sheetRelsXml)
            putText("xl/drawings/drawing1.xml", drawingXml)
            putText("xl/drawings/_rels/drawing1.xml.rels", drawingRelsXml)
            zip.putNextEntry(ZipEntry("xl/media/logo.png"))
            zip.write(logoBytes)
            zip.closeEntry()
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        ExternalActions.shareFile(
            context,
            uri,
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "Share ${table.title} (Excel)"
        )
        file
    }

    private fun inlineCell(ref: String, text: String, styleId: Int): String =
        """<c r="$ref" s="$styleId" t="inlineStr"><is><t xml:space="preserve">${xmlEscape(text)}</t></is></c>"""

    private fun colLetter(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.insert(0, ('A' + (i % 26)))
            i = (i / 26) - 1
        }
        return sb.toString()
    }

    private fun drawLogoBadge(canvas: Canvas, logoBmp: Bitmap?, box: RectF) {
        if (logoBmp == null) return
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(box, 6f, 6f, bg)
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
        canvas.drawBitmap(logoBmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun loadLogoBitmap(context: Context): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inScaled = false }
        BitmapFactory.decodeResource(context.resources, R.drawable.securise_logo, opts)
    }.getOrNull()

    private fun xmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun timestampNow(): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())

    private fun fileStamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
}
