package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ActiveSessionRole
import com.example.data.ApprovalStatus
import com.example.data.AttendanceLog
import com.example.data.AttendanceRegularization
import com.example.data.AttendanceStatus
import com.example.data.Employee
import com.example.data.LeaveRequest
import com.example.data.WorkShift
import com.example.data.dateKeyMatchesRange
import com.example.data.formatDurationHoursMins
import com.example.data.formatTimeOnly
import com.example.data.todayDateKey
import com.example.ui.components.ErpCard
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TealSoft
import com.example.ui.theme.TealWater
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private enum class DayCellState(val shortLabel: String, val color: Color, val bg: Color) {
    PRESENT("Present", EmeraldSuccess, EmeraldSoft),
    ON_DUTY("On Duty", SapphirePrimary, SapphireSoft),
    HALF_DAY("Half Day", AmberWarning, AmberSoft),
    SHORT_DUTY("Short", CrimsonAlert, CrimsonSoft),
    LATE("Late", AmberWarning, AmberSoft),
    ON_LEAVE("Leave", TealWater, TealSoft),
    REG_PENDING("Reg Pending", AmberWarning, AmberSoft),
    ABSENT("Absent", CrimsonAlert, CrimsonSoft),
    FUTURE("—", SlateMuted, Color.Transparent)
}

@Composable
fun AttendanceCalendarTab(
    activeRole: ActiveSessionRole,
    employees: List<Employee>,
    shifts: List<WorkShift>,
    logs: List<AttendanceLog>,
    regularizations: List<AttendanceRegularization>,
    leaveRequests: List<LeaveRequest>,
    onRequestRegularizationForDate: (dateKey: String, employee: Employee?) -> Unit
) {
    val todayKey = remember { todayDateKey() }
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedDateKey by remember { mutableStateOf(todayKey) }
    var filterEmployee by remember(employees) { mutableStateOf<Employee?>(null) }

    val monthCal = remember(monthOffset) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
    }
    val monthTitle = remember(monthCal) {
        SimpleDateFormat("MMMM yyyy", Locale.US).format(monthCal.time)
    }
    val yearNum = monthCal.get(Calendar.YEAR)
    val monthNum = monthCal.get(Calendar.MONTH) + 1
    val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val leadingBlanks = (monthCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)

    val filteredLogs = remember(logs, filterEmployee) {
        val emp = filterEmployee
        if (emp == null) logs else logs.filter { it.employeeId == emp.id || it.employeeName.equals(emp.fullName, true) }
    }
    val filteredRegs = remember(regularizations, filterEmployee) {
        val emp = filterEmployee
        if (emp == null) regularizations else regularizations.filter { it.employeeId == emp.id || it.employeeName.equals(emp.fullName, true) }
    }
    val filteredLeaves = remember(leaveRequests, filterEmployee) {
        val emp = filterEmployee
        if (emp == null) leaveRequests else leaveRequests.filter { it.employeeId == emp.id || it.employeeName.equals(emp.fullName, true) }
    }

    fun dateKeyForDay(day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", yearNum, monthNum, day)

    fun stateForDay(dk: String): DayCellState {
        val dayLogs = filteredLogs.filter { it.dateKey == dk }
        if (dayLogs.isNotEmpty()) {
            return when {
                dayLogs.any { it.punchOutMs == 0L } -> DayCellState.ON_DUTY
                dayLogs.any { it.status == AttendanceStatus.PRESENT.name || it.status == AttendanceStatus.COMPLETED.name } -> DayCellState.PRESENT
                dayLogs.any { it.status == AttendanceStatus.LATE.name } -> DayCellState.LATE
                dayLogs.any { it.status == AttendanceStatus.HALF_DAY.name } -> DayCellState.HALF_DAY
                else -> DayCellState.SHORT_DUTY
            }
        }
        val approvedLeave = filteredLeaves.any {
            it.status == ApprovalStatus.APPROVED.name && dateKeyMatchesRange(dk, it.fromDate, it.toDate)
        }
        if (approvedLeave) return DayCellState.ON_LEAVE
        val pendingReg = filteredRegs.any { it.dateKey == dk && it.status == ApprovalStatus.PENDING.name }
        if (pendingReg) return DayCellState.REG_PENDING
        return if (dk > todayKey) DayCellState.FUTURE else DayCellState.ABSENT
    }

    val monthSummary = remember(yearNum, monthNum, daysInMonth, filteredLogs, filteredLeaves, filteredRegs) {
        var present = 0
        var half = 0
        var short = 0
        var leave = 0
        var regPending = 0
        var absent = 0
        for (d in 1..daysInMonth) {
            when (stateForDay(dateKeyForDay(d))) {
                DayCellState.PRESENT, DayCellState.ON_DUTY, DayCellState.LATE -> present++
                DayCellState.HALF_DAY -> half++
                DayCellState.SHORT_DUTY -> short++
                DayCellState.ON_LEAVE -> leave++
                DayCellState.REG_PENDING -> regPending++
                DayCellState.ABSENT -> absent++
                DayCellState.FUTURE -> Unit
            }
        }
        listOf(present, half, short, leave, regPending, absent)
    }

    val dayLogs = remember(filteredLogs, selectedDateKey) { filteredLogs.filter { it.dateKey == selectedDateKey } }
    val dayRegs = remember(filteredRegs, selectedDateKey) { filteredRegs.filter { it.dateKey == selectedDateKey } }
    val dayLeaves = remember(filteredLeaves, selectedDateKey) {
        filteredLeaves.filter { dateKeyMatchesRange(selectedDateKey, it.fromDate, it.toDate) }
    }
    val selectedDayState = stateForDay(selectedDateKey)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (employees.isNotEmpty()) {
            item {
                PickerDropdownField(
                    label = "Filter Employee",
                    selectedLabel = filterEmployee?.fullName ?: "All Employees (Team Calendar)",
                    items = listOf(Employee(id = "", fullName = "All Employees (Team Calendar)")) + employees,
                    itemLabel = { it.fullName },
                    onSelect = { chosen -> filterEmployee = chosen.takeIf { it.id.isNotBlank() } }
                )
            }
        }

        // Month Header + Calendar Card
        item {
            ErpCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { monthOffset -= 1 }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous Month", tint = SlateNavy900)
                    }
                    Text(monthTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateNavy900)
                    IconButton(onClick = { monthOffset += 1 }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next Month", tint = SlateNavy900)
                    }
                }
                Spacer(Modifier.height(6.dp))
                // Day-of-week header
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                        Text(
                            d,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SlateMuted
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                val totalSlots = leadingBlanks + daysInMonth
                val rows = (totalSlots + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 0 until 7) {
                                val slot = r * 7 + c
                                val dayNum = slot - leadingBlanks + 1
                                if (dayNum in 1..daysInMonth) {
                                    val dk = dateKeyForDay(dayNum)
                                    val st = stateForDay(dk)
                                    val isSelected = dk == selectedDateKey
                                    val isToday = dk == todayKey
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (st == DayCellState.FUTURE) SurfaceWhite else st.bg,
                                        border = when {
                                            isSelected -> BorderStroke(2.dp, SapphirePrimary)
                                            isToday -> BorderStroke(1.dp, SlateNavy900)
                                            else -> BorderStroke(0.5.dp, BorderHairline)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { selectedDateKey = dk }
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize().padding(2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                dayNum.toString(),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (st == DayCellState.FUTURE) SlateMuted else SlateNavy900
                                            )
                                            if (st != DayCellState.FUTURE) {
                                                Box(
                                                    modifier = Modifier
                                                        .padding(top = 2.dp)
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(st.color)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f).aspectRatio(1f))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // Legend + Month Counts
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    LegendDot("Present ${monthSummary[0]}", EmeraldSuccess)
                    LegendDot("Half ${monthSummary[1]}", AmberWarning)
                    LegendDot("Short ${monthSummary[2]}", CrimsonAlert)
                }
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    LegendDot("Leave ${monthSummary[3]}", TealWater)
                    LegendDot("Reg ${monthSummary[4]}", SapphirePrimary)
                    LegendDot("Absent ${monthSummary[5]}", CrimsonAlert)
                }
            }
        }

        // Day View Report Card
        item {
            val niceDate = remember(selectedDateKey) {
                runCatching {
                    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(selectedDateKey)
                    if (parsed != null) SimpleDateFormat("EEE, dd-MMM-yyyy", Locale.US).format(parsed) else selectedDateKey
                }.getOrDefault(selectedDateKey)
            }
            val firstIn = dayLogs.minByOrNull { it.punchInMs }?.punchInMs ?: 0L
            val lastOut = dayLogs.filter { it.punchOutMs > 0L }.maxByOrNull { it.punchOutMs }?.punchOutMs ?: 0L
            val totalMins = dayLogs.sumOf { log ->
                if (log.punchOutMs > 0L) log.durationMinutes else ((System.currentTimeMillis() - log.punchInMs).coerceAtLeast(0L) / 60_000L)
            }
            ErpCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Day View Report", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        Text(niceDate, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateNavy900)
                    }
                    StatusPill(
                        text = selectedDayState.shortLabel,
                        color = selectedDayState.color,
                        background = if (selectedDayState.bg == Color.Transparent) SapphireSoft else selectedDayState.bg
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    DayMetricCol("Time In", if (firstIn > 0L) formatTimeOnly(firstIn) else "-:-")
                    DayMetricCol("Time Out", if (lastOut > 0L) formatTimeOnly(lastOut) else "-:-")
                    DayMetricCol("In-Hrs", if (totalMins > 0L) formatDurationHoursMins(totalMins) else "-:-")
                }

                if (dayLogs.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    dayLogs.forEach { log ->
                        val shiftHrs = shifts.firstOrNull { it.id == log.shiftId }?.dutyHours ?: 8.0
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SapphireSoft.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(log.employeeName, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                    StatusPill(log.status.replace('_', ' '), SapphirePrimary, SurfaceWhite)
                                }
                                Text(
                                    "${log.branchName} · ${log.shiftName} (${shiftHrs}h duty)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                                Text(
                                    "In: ${formatTimeOnly(log.punchInMs)} · Out: ${if (log.punchOutMs > 0L) formatTimeOnly(log.punchOutMs) else "On Duty"} · Worked: ${formatDurationHoursMins(log.durationMinutes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateNavy900
                                )
                                if (log.punchInLat != 0.0 || log.punchInLng != 0.0) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(13.dp), tint = EmeraldSuccess)
                                        Text(
                                            String.format(Locale.US, "GPS In: %.4f, %.4f", log.punchInLat, log.punchInLng),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateMuted
                                        )
                                    }
                                }
                                if (log.punchInSelfiePath.isNotBlank() || log.punchOutSelfiePath.isNotBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                                        SelfieThumb(log.punchInSelfiePath, "In")
                                        SelfieThumb(log.punchOutSelfiePath, "Out")
                                    }
                                }
                            }
                        }
                    }
                }

                if (dayLeaves.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    dayLeaves.forEach { lv ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TealSoft,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.BeachAccess, contentDescription = null, tint = TealWater, modifier = Modifier.size(18.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${lv.employeeName} · ${lv.leaveType}", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                    Text("${lv.fromDate} → ${lv.toDate} (${lv.totalDays}d) · ${lv.status}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                }
                            }
                        }
                    }
                }

                if (dayRegs.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    dayRegs.forEach { rg ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AmberSoft,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(18.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Regularization · ${rg.employeeName}", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                    Text(
                                        "${rg.requestedInTime} – ${rg.requestedOutTime} · Mgr: ${rg.reportingManagerName.ifBlank { "Reporting Manager" }} · ${rg.status}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMuted
                                    )
                                }
                            }
                        }
                    }
                }

                val canRequestReg = activeRole.canAddOrEdit &&
                    selectedDateKey <= todayKey &&
                    (selectedDayState == DayCellState.ABSENT || selectedDayState == DayCellState.SHORT_DUTY || selectedDayState == DayCellState.HALF_DAY)
                if (canRequestReg) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onRequestRegularizationForDate(selectedDateKey, filterEmployee) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("calendar_request_reg_button")
                    ) {
                        Icon(Icons.Outlined.EditCalendar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Request Attendance Regularization")
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SlateNavy900)
    }
}

@Composable
private fun DayMetricCol(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = SlateNavy900)
    }
}

@Composable
fun SelfieThumb(path: String, label: String, modifier: Modifier = Modifier) {
    if (path.isBlank()) return
    val bmp = remember(path) {
        runCatching {
            val f = File(path)
            if (!f.exists()) null
            else {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
            }
        }.getOrNull()
    } ?: return
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Image(
            bitmap = bmp,
            contentDescription = "$label GPS Selfie",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(8.dp))
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
    }
}
