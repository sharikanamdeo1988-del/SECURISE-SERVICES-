package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveSessionRole
import com.example.data.AttendanceLog
import com.example.data.AttendanceRegularization
import com.example.data.AttendanceStatus
import com.example.data.Branch
import com.example.data.Employee
import com.example.data.LeaveRequest
import com.example.data.WorkShift
import com.example.data.calculateDutyHours
import com.example.data.formatDateTime
import com.example.data.formatDurationHoursMins
import com.example.data.todayDateKey
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.GpsMapCameraDialog
import com.example.ui.components.KpiTile
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AttendanceScreen(
    initialTab: Int = 0,
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    employees: List<Employee>,
    shifts: List<WorkShift>,
    logs: List<AttendanceLog>,
    regularizations: List<AttendanceRegularization>,
    leaveRequests: List<LeaveRequest>,
    approverManagers: List<String>,
    onPunchIn: (
        empId: String,
        empName: String,
        departmentName: String,
        designation: String,
        branchId: String,
        branchName: String,
        shiftId: String,
        shiftName: String,
        notes: String,
        status: AttendanceStatus,
        lat: Double,
        lng: Double,
        distanceMeters: Long,
        geofenceOk: Boolean,
        selfiePath: String
    ) -> Unit,
    onPunchOut: (
        log: AttendanceLog,
        notes: String,
        lat: Double,
        lng: Double,
        distanceMeters: Long,
        geofenceOk: Boolean,
        selfiePath: String
    ) -> Unit,
    onDeleteAttendance: (String) -> Unit,
    onAddShift: (WorkShift) -> Unit,
    onDeleteShift: (String) -> Unit,
    onSubmitRegularization: (AttendanceRegularization) -> Unit,
    onDeleteRegularization: (String) -> Unit,
    onSubmitLeave: (LeaveRequest) -> Unit,
    onDeleteLeave: (String) -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var showAddShift by remember { mutableStateOf(false) }
    var showPunchInCamera by remember { mutableStateOf(false) }
    var pendingPunchOutLog by remember { mutableStateOf<AttendanceLog?>(null) }
    var calendarRegTarget by remember { mutableStateOf<Pair<String, Employee?>?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val clockText = remember(nowMs) { SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date(nowMs)) }
    val dateText = remember(nowMs) { SimpleDateFormat("EEEE, dd MMM yyyy", Locale.US).format(Date(nowMs)) }
    val todayKey = remember(nowMs) { todayDateKey(nowMs) }

    val onDutyCount = logs.count { it.punchOutMs == 0L }
    val todayTotalMins = logs.filter { it.dateKey == todayKey }.sumOf { log ->
        if (log.punchOutMs > 0L) log.durationMinutes else ((nowMs - log.punchInMs).coerceAtLeast(0L) / 60_000L)
    }
    val allTotalMins = logs.sumOf { log ->
        if (log.punchOutMs > 0L) log.durationMinutes else ((nowMs - log.punchInMs).coerceAtLeast(0L) / 60_000L)
    }

    var selectedEmp by remember(employees) { mutableStateOf(employees.firstOrNull()) }
    var customEmpName by remember { mutableStateOf("") }
    var selectedBranch by remember(branches, activeRole) {
        mutableStateOf(
            if (activeRole.isBranchRestricted) branches.firstOrNull { it.id == activeRole.assignedBranchId }
            else branches.firstOrNull()
        )
    }
    var selectedShift by remember(shifts) { mutableStateOf(shifts.firstOrNull()) }
    var markLate by remember { mutableStateOf(false) }
    var punchNotes by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Punch", maxLines = 1) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Calendar", maxLines = 1) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Requests", maxLines = 1) })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Shifts", maxLines = 1) })
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KpiTile("On Duty", onDutyCount.toString(), Icons.Outlined.FactCheck, EmeraldSuccess, EmeraldSoft, Modifier.weight(1f))
                            KpiTile("Today Hrs", formatDurationHoursMins(todayTotalMins), Icons.Outlined.Timer, SapphirePrimary, SapphireSoft, Modifier.weight(1f))
                            KpiTile("Total Hrs", formatDurationHoursMins(allTotalMins), Icons.Outlined.Schedule, SlateNavy900, SapphireSoft, Modifier.weight(1f))
                        }
                    }

                    if (activeRole.canAddOrEdit) {
                        item {
                            ErpCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(clockText, style = MonoMetricStyle, color = SapphirePrimary)
                                        Text(dateText, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    }
                                    StatusPill("$onDutyCount On Duty", EmeraldSuccess, EmeraldSoft)
                                }
                                Spacer(Modifier.height(10.dp))
                                if (employees.isNotEmpty()) {
                                    PickerDropdownField(
                                        label = "Employee",
                                        selectedLabel = selectedEmp?.fullName ?: "Select Employee",
                                        items = employees,
                                        itemLabel = {
                                            val role = listOf(it.departmentName, it.designation).filter { s -> s.isNotBlank() }.joinToString(" · ")
                                            if (role.isNotBlank()) "${it.fullName} ($role)" else it.fullName
                                        },
                                        onSelect = { selectedEmp = it }
                                    )
                                } else {
                                    OutlinedTextField(
                                        value = customEmpName,
                                        onValueChange = { customEmpName = it },
                                        label = { Text("Employee Name *") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    PickerDropdownField(
                                        label = "Branch",
                                        selectedLabel = selectedBranch?.name ?: activeRole.assignedBranchName.ifBlank { "General" },
                                        items = if (activeRole.isBranchRestricted) listOfNotNull(selectedBranch) else branches,
                                        itemLabel = { "${it.name} (${it.radiusMeters}m)" },
                                        onSelect = { selectedBranch = it },
                                        modifier = Modifier.weight(1f)
                                    )
                                    PickerDropdownField(
                                        label = "Shift",
                                        selectedLabel = selectedShift?.name ?: "General Shift",
                                        items = shifts,
                                        itemLabel = { "${it.name} (${it.dutyHours}h)" },
                                        onSelect = { selectedShift = it },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = punchNotes,
                                    onValueChange = { punchNotes = it },
                                    label = { Text("Remarks (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 6.dp)
                                ) {
                                    FilterChip(selected = !markLate, onClick = { markLate = false }, label = { Text("On Time") })
                                    FilterChip(selected = markLate, onClick = { markLate = true }, label = { Text("Mark Late") })
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Auto GPS lock → Selfie unlocked → Stamped GPS Map Camera photo required to Punch In.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted
                                )
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        val empName = selectedEmp?.fullName ?: customEmpName.trim()
                                        if (empName.isBlank()) {
                                            onShowMessage("Please select or enter an employee name first.")
                                        } else {
                                            showPunchInCamera = true
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("punch_in_button")
                                ) {
                                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open GPS Selfie Punch In")
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader("Attendance Log", "${logs.size} entries · Total ${formatDurationHoursMins(allTotalMins)}")
                    }

                    if (logs.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Outlined.FactCheck,
                                title = "No attendance logged yet",
                                body = "Use GPS Selfie Punch In to lock live location, stamp your photo, and track duty hours."
                            )
                        }
                    } else {
                        items(logs, key = { it.id }) { log ->
                            val isActive = log.punchOutMs == 0L
                            val displayMins = if (isActive) {
                                ((nowMs - log.punchInMs).coerceAtLeast(0L) / 60_000L)
                            } else log.durationMinutes
                            val deptDesig = listOf(log.departmentName, log.designation).filter { it.isNotBlank() }.joinToString(" · ")
                            val shiftHrs = shifts.firstOrNull { it.id == log.shiftId }?.dutyHours ?: 8.0

                            ErpCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(log.employeeName, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                        Text(
                                            listOf(deptDesig, log.branchName, "${log.shiftName} (${shiftHrs}h)").filter { it.isNotBlank() }.joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateMuted
                                        )
                                        Text("In: ${formatDateTime(log.punchInMs)}", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                        if (!isActive) {
                                            Text(
                                                "Out: ${formatDateTime(log.punchOutMs)} · Total: ${formatDurationHoursMins(displayMins)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SapphirePrimary
                                            )
                                        } else {
                                            Text(
                                                "Live Elapsed: ${formatDurationHoursMins(displayMins)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = EmeraldSuccess
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                            if (log.punchInDistanceMeters >= 0L) {
                                                StatusPill(
                                                    text = if (log.punchInGeofenceOk) "GPS In ${log.punchInDistanceMeters}m" else "Outside ${log.punchInDistanceMeters}m",
                                                    color = if (log.punchInGeofenceOk) EmeraldSuccess else CrimsonAlert,
                                                    background = if (log.punchInGeofenceOk) EmeraldSoft else CrimsonSoft
                                                )
                                            }
                                            if (log.punchInSelfiePath.isNotBlank() || log.punchOutSelfiePath.isNotBlank()) {
                                                StatusPill("GPS Selfie ✓", SapphirePrimary, SapphireSoft)
                                            }
                                        }
                                        if (log.punchInSelfiePath.isNotBlank() || log.punchOutSelfiePath.isNotBlank()) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                                                SelfieThumb(log.punchInSelfiePath, "In")
                                                SelfieThumb(log.punchOutSelfiePath, "Out")
                                            }
                                        }
                                    }
                                    val (stColor, stBg) = attendanceStatusStyle(isActive, log.status)
                                    StatusPill(
                                        text = if (isActive) "On Duty" else log.status.replace('_', ' '),
                                        color = stColor,
                                        background = stBg
                                    )
                                }
                                if (activeRole.canAddOrEdit) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (isActive) {
                                            Button(
                                                onClick = { pendingPunchOutLog = log },
                                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.testTag("punch_out_button_${log.id}")
                                            ) {
                                                Icon(Icons.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Punch Out (GPS Selfie)")
                                            }
                                        } else {
                                            Spacer(Modifier.width(1.dp))
                                        }
                                        IconButton(onClick = { onDeleteAttendance(log.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> AttendanceCalendarTab(
                activeRole = activeRole,
                employees = employees,
                shifts = shifts,
                logs = logs,
                regularizations = regularizations,
                leaveRequests = leaveRequests,
                onRequestRegularizationForDate = { dk, emp ->
                    calendarRegTarget = dk to (emp ?: selectedEmp)
                }
            )

            2 -> AttendanceRequestsTab(
                activeRole = activeRole,
                branches = branches,
                employees = employees,
                shifts = shifts,
                approverManagers = approverManagers,
                regularizations = regularizations,
                leaveRequests = leaveRequests,
                onSubmitRegularization = onSubmitRegularization,
                onDeleteRegularization = onDeleteRegularization,
                onSubmitLeave = onSubmitLeave,
                onDeleteLeave = onDeleteLeave
            )

            3 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "Shift Time & Duty Hours",
                            subtitle = "Used to auto-mark Present / Half Day / Short Duty at Punch Out",
                            trailing = if (activeRole.canAddOrEdit) {
                                {
                                    OutlinedButton(onClick = { showAddShift = true }, modifier = Modifier.testTag("add_shift_button")) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Shift")
                                    }
                                }
                            } else null
                        )
                    }

                    if (shifts.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Outlined.Schedule,
                                title = "No shifts configured",
                                body = "Add Morning, General, Evening, or Night shifts with duty hours."
                            )
                        }
                    } else {
                        items(shifts, key = { it.id }) { shift ->
                            ErpCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (shift.nightShift) {
                                                Icon(Icons.Outlined.Nightlight, contentDescription = null, tint = SapphirePrimary, modifier = Modifier.size(16.dp))
                                            }
                                            Text(shift.name, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                        }
                                        Text(
                                            "${shift.startTime} – ${shift.endTime} · ${shift.dutyHours}h duty · Grace ${shift.graceMinutes}m",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateMuted
                                        )
                                    }
                                    StatusPill("${shift.dutyHours}h", SapphirePrimary, SapphireSoft)
                                    if (activeRole.canAddOrEdit) {
                                        IconButton(onClick = { onDeleteShift(shift.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPunchInCamera) {
        val empName = selectedEmp?.fullName ?: customEmpName.trim()
        GpsMapCameraDialog(
            isPunchOut = false,
            employeeName = empName,
            shiftName = selectedShift?.name ?: "General Shift",
            shiftDutyHours = selectedShift?.dutyHours ?: 8.0,
            branch = selectedBranch,
            initialNotes = punchNotes,
            onDismiss = { showPunchInCamera = false },
            onSubmit = { payload ->
                onPunchIn(
                    selectedEmp?.id.orEmpty(),
                    empName,
                    selectedEmp?.departmentName.orEmpty(),
                    selectedEmp?.designation.orEmpty(),
                    selectedBranch?.id ?: activeRole.assignedBranchId,
                    selectedBranch?.name ?: activeRole.assignedBranchName.ifBlank { "Main Site" },
                    selectedShift?.id.orEmpty(),
                    selectedShift?.name ?: "General Shift",
                    payload.notes,
                    if (markLate) AttendanceStatus.LATE else AttendanceStatus.ON_DUTY,
                    payload.latitude,
                    payload.longitude,
                    payload.distanceMeters,
                    payload.geofenceOk,
                    payload.stampedSelfiePath
                )
                punchNotes = ""
                customEmpName = ""
                showPunchInCamera = false
            },
            onShowMessage = onShowMessage
        )
    }

    pendingPunchOutLog?.let { outLog ->
        val targetBranch = remember(branches, outLog.branchId) { branches.firstOrNull { it.id == outLog.branchId } }
        val shiftDuty = remember(shifts, outLog.shiftId) { shifts.firstOrNull { it.id == outLog.shiftId }?.dutyHours ?: 8.0 }
        val elapsed = ((System.currentTimeMillis() - outLog.punchInMs).coerceAtLeast(0L) / 60_000L)
        GpsMapCameraDialog(
            isPunchOut = true,
            employeeName = outLog.employeeName,
            shiftName = outLog.shiftName,
            shiftDutyHours = shiftDuty,
            elapsedMinutes = elapsed,
            branch = targetBranch,
            initialNotes = outLog.notes,
            onDismiss = { pendingPunchOutLog = null },
            onSubmit = { payload ->
                onPunchOut(
                    outLog,
                    payload.notes,
                    payload.latitude,
                    payload.longitude,
                    payload.distanceMeters,
                    payload.geofenceOk,
                    payload.stampedSelfiePath
                )
                pendingPunchOutLog = null
            },
            onShowMessage = onShowMessage
        )
    }

    calendarRegTarget?.let { (dk, emp) ->
        RegularizationRequestDialog(
            branches = branches,
            employees = employees,
            shifts = shifts,
            approverManagers = approverManagers,
            initialDateKey = dk,
            initialEmployee = emp,
            onDismiss = { calendarRegTarget = null },
            onSubmit = {
                onSubmitRegularization(it)
                calendarRegTarget = null
            }
        )
    }

    if (showAddShift) {
        var name by remember { mutableStateOf("") }
        var start by remember { mutableStateOf("06:00") }
        var end by remember { mutableStateOf("14:00") }
        var dutyHoursText by remember { mutableStateOf("8.0") }
        var grace by remember { mutableStateOf("15") }
        var isNight by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddShift = false },
            containerColor = Color.White,
            title = { Text("Add Shift & Duty Hours") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Shift Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = start,
                            onValueChange = {
                                start = it
                                dutyHoursText = calculateDutyHours(it, end).toString()
                            },
                            label = { Text("Start (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = end,
                            onValueChange = {
                                end = it
                                dutyHoursText = calculateDutyHours(start, it).toString()
                            },
                            label = { Text("End (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dutyHoursText,
                            onValueChange = { dutyHoursText = it },
                            label = { Text("Duty Hours") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = grace,
                            onValueChange = { grace = it.filter(Char::isDigit) },
                            label = { Text("Grace Mins") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isNight, onCheckedChange = { isNight = it })
                        Text("Night Patrolling / Overnight Shift", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        val duty = dutyHoursText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: calculateDutyHours(start, end)
                        onAddShift(
                            WorkShift(
                                name = name,
                                startTime = start,
                                endTime = end,
                                dutyHours = duty,
                                graceMinutes = grace.toLongOrNull() ?: 15L,
                                nightShift = isNight
                            )
                        )
                        showAddShift = false
                    }
                }) { Text("Save Shift") }
            },
            dismissButton = { TextButton(onClick = { showAddShift = false }) { Text("Cancel") } }
        )
    }
}

private fun attendanceStatusStyle(isActive: Boolean, status: String): Pair<Color, Color> = when {
    isActive -> EmeraldSuccess to EmeraldSoft
    status == AttendanceStatus.PRESENT.name || status == AttendanceStatus.COMPLETED.name -> EmeraldSuccess to EmeraldSoft
    status == AttendanceStatus.LATE.name || status == AttendanceStatus.HALF_DAY.name -> AmberWarning to AmberSoft
    status == AttendanceStatus.SHORT_DUTY.name -> CrimsonAlert to CrimsonSoft
    else -> SapphirePrimary to SapphireSoft
}
