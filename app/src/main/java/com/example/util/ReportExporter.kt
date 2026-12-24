package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.data.AttendanceLog
import com.example.data.GatePass
import com.example.data.OnboardingRecord
import com.example.data.PatrolLog
import com.example.data.TankerLog
import com.example.data.WaterMotorLog
import com.example.data.formatDateTime
import com.example.data.formatTimeOnly
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    fun buildAttendanceReport(orgName: String, branchLabel: String, logs: List<AttendanceLog>): ReportTable {
        val totalMins = logs.sumOf { it.durationMinutes }
        val active = logs.count { it.punchOutMs == 0L }
        return ReportTable(
            title = "Employee Attendance Report",
            subtitle = "$orgName · Branch: $branchLabel · Generated ${timestampNow()}",
            fileSlug = "attendance_report",
            kpis = listOf(
                "Total Records" to logs.size.toString(),
                "Currently On Duty" to active.toString(),
                "Total Hours" to String.format(Locale.US, "%.1f hrs", totalMins / 60.0)
            ),
            headers = listOf("Date", "Employee", "Branch", "Shift", "Punch In", "Punch Out", "Mins", "Status"),
            columnWeights = listOf(1.1f, 1.8f, 1.5f, 1.2f, 1.1f, 1.1f, 0.7f, 1.1f),
            rows = logs.map {
                listOf(
                    it.dateKey,
                    it.employeeName,
                    it.branchName,
                    it.shiftName,
                    formatTimeOnly(it.punchInMs),
                    if (it.punchOutMs > 0L) formatTimeOnly(it.punchOutMs) else "Active",
                    it.durationMinutes.toString(),
                    it.status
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

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 18f; isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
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

            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 66f, headerBg)
            canvas.drawText(table.title, MARGIN, 32f, titlePaint)
            canvas.drawText(table.subtitle, MARGIN, 50f, subPaint)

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
     * Generates a genuine Excel SpreadsheetML (.xls) file that opens cleanly in Microsoft Excel,
     * WPS Office, and Google Sheets with bold headers, title banner, and escaped cells.
     */
    fun exportAndShareExcel(context: Context, table: ReportTable): Result<File> = runCatching {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "${table.fileSlug}_${fileStamp()}.xls")

        val sb = StringBuilder()
        sb.append("""<?xml version="1.0"?>""").append('\n')
        sb.append("""<?mso-application progid="Excel.Sheet"?>""").append('\n')
        sb.append(
            """<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet"
 xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">
 <Styles>
  <Style ss:ID="Title"><Font ss:Bold="1" ss:Size="14" ss:Color="#0F172A"/></Style>
  <Style ss:ID="Header"><Font ss:Bold="1" ss:Color="#FFFFFF"/><Interior ss:Color="#0F172A" ss:Pattern="Solid"/></Style>
  <Style ss:ID="Body"><Font ss:Size="10"/></Style>
 </Styles>
 <Worksheet ss:Name="${xmlEscape(table.title.take(28))}">
  <Table>"""
        ).append('\n')

        sb.append("""   <Row><Cell ss:StyleID="Title"><Data ss:Type="String">${xmlEscape(table.title)}</Data></Cell></Row>""").append('\n')
        sb.append("""   <Row><Cell ss:StyleID="Body"><Data ss:Type="String">${xmlEscape(table.subtitle)}</Data></Cell></Row>""").append('\n')
        sb.append("   <Row/>\n")

        sb.append("   <Row>")
        table.headers.forEach { h ->
            sb.append("""<Cell ss:StyleID="Header"><Data ss:Type="String">${xmlEscape(h)}</Data></Cell>""")
        }
        sb.append("</Row>\n")

        table.rows.forEach { row ->
            sb.append("   <Row>")
            row.forEach { cell ->
                sb.append("""<Cell ss:StyleID="Body"><Data ss:Type="String">${xmlEscape(cell)}</Data></Cell>""")
            }
            sb.append("</Row>\n")
        }

        sb.append("  </Table>\n </Worksheet>\n</Workbook>")

        file.writeText(sb.toString(), Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        ExternalActions.shareFile(context, uri, "application/vnd.ms-excel", "Share ${table.title} (Excel)")
        file
    }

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
