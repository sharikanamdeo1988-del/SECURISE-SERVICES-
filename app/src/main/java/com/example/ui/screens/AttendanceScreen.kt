package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveSessionRole
import com.example.data.AttendanceLog
import com.example.data.AttendanceStatus
import com.example.data.Branch
import com.example.data.Employee
import com.example.data.WorkShift
import com.example.data.calculateDutyHours
import com.example.data.formatDateTime
import com.example.data.formatDurationHoursMins
import com.example.data.todayDateKey
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.KpiTile
import com.example.ui.components.PhotoCaptureField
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
import com.example.util.GpsReading
import com.example.util.LocationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AttendanceScreen(
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    employees: List<Employee>,
    shifts: List<WorkShift>,
    logs: List<AttendanceLog>,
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
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var showAddShift by remember { mutableStateOf(false) }
    var pendingPunchOutLog by remember { mutableStateOf<AttendanceLog?>(null) }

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
    var selfiePath by remember { mutableStateOf("") }
    var liveGps by remember { mutableStateOf<GpsReading?>(null) }
    var isLocating by remember { mutableStateOf(false) }
    var gpsMessage by remember { mutableStateOf("") }

    val branchDistMeters = remember(liveGps, selectedBranch) {
        val g = liveGps
        val b = selectedBranch
        if (g != null && b != null && (b.latitude != 0.0 || b.longitude != 0.0)) {
            LocationHelper.distanceMeters(g.latitude, g.longitude, b.latitude, b.longitude)
        } else -1L
    }
    val isWithinRadius = remember(branchDistMeters, selectedBranch) {
        val b = selectedBranch
        if (branchDistMeters < 0L || b == null || b.radiusMeters <= 0L) true
        else branchDistMeters <= b.radiusMeters
    }

    val fetchPunchGps: () -> Unit = {
        scope.launch {
            isLocating = true
            gpsMessage = "Reading live GPS..."
            LocationHelper.fetchCurrentLocation(context)
                .onSuccess {
                    liveGps = it
                    gpsMessage = "GPS locked: ${LocationHelper.formatCoords(it.latitude, it.longitude)}"
                }
                .onFailure {
                    gpsMessage = it.message ?: "GPS unavailable"
                    onShowMessage(gpsMessage)
                }
            isLocating = false
        }
    }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) fetchPunchGps() else onShowMessage("Location permission denied.")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Punch In / Out") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Shifts (${shifts.size})") })
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live Total Punch Hours Summary
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiTile(
                            label = "On Duty",
                            value = onDutyCount.toString(),
                            icon = Icons.Outlined.FactCheck,
                            accent = EmeraldSuccess,
                            accentBg = EmeraldSoft,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            label = "Today Hours",
                            value = formatDurationHoursMins(todayTotalMins),
                            icon = Icons.Outlined.Timer,
                            accent = SapphirePrimary,
                            accentBg = SapphireSoft,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            label = "Total Hours",
                            value = formatDurationHoursMins(allTotalMins),
                            icon = Icons.Outlined.Schedule,
                            accent = SlateNavy900,
                            accentBg = SapphireSoft,
                            modifier = Modifier.weight(1f)
                        )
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
                                StatusPill(
                                    text = "$onDutyCount On Duty",
                                    color = EmeraldSuccess,
                                    background = EmeraldSoft
                                )
                            }
                            Spacer(Modifier.height(12.dp))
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
                                    label = { Text("Employee Name") },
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

                            // Live GPS & Radius Verification
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (LocationHelper.hasLocationPermission(context)) {
                                            fetchPunchGps()
                                        } else {
                                            locPermLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        }
                                    },
                                    enabled = !isLocating,
                                    modifier = Modifier.weight(1f).testTag("punch_gps_button")
                                ) {
                                    if (isLocating) {
                                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (liveGps != null) "Refresh Live GPS" else "Capture Live GPS")
                                }
                                if (branchDistMeters >= 0L) {
                                    StatusPill(
                                        text = if (isWithinRadius) "In (${branchDistMeters}m)" else "Out (${branchDistMeters}m)",
                                        color = if (isWithinRadius) EmeraldSuccess else CrimsonAlert,
                                        background = if (isWithinRadius) EmeraldSoft else CrimsonSoft
                                    )
                                }
                            }
                            if (gpsMessage.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(gpsMessage, style = MaterialTheme.typography.bodySmall, color = if (isWithinRadius) SlateMuted else CrimsonAlert)
                            }
                            Spacer(Modifier.height(8.dp))

                            // Live Selfie Capture
                            PhotoCaptureField(
                                label = "Live Selfie (Punch In)",
                                photoPath = selfiePath,
                                folder = "attendance",
                                prefix = "punch_in_selfie",
                                onPhotoChanged = { selfiePath = it },
                                onError = onShowMessage
                            )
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
                                FilterChip(
                                    selected = !markLate,
                                    onClick = { markLate = false },
                                    label = { Text("On Time") }
                                )
                                FilterChip(
                                    selected = markLate,
                                    onClick = { markLate = true },
                                    label = { Text("Mark Late") }
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val empName = selectedEmp?.fullName ?: customEmpName.trim()
                                    if (empName.isNotBlank()) {
                                        val g = liveGps
                                        onPunchIn(
                                            selectedEmp?.id.orEmpty(),
                                            empName,
                                            selectedEmp?.departmentName.orEmpty(),
                                            selectedEmp?.designation.orEmpty(),
                                            selectedBranch?.id ?: activeRole.assignedBranchId,
                                            selectedBranch?.name ?: activeRole.assignedBranchName.ifBlank { "Main Site" },
                                            selectedShift?.id.orEmpty(),
                                            selectedShift?.name ?: "General Shift",
                                            punchNotes,
                                            if (markLate) AttendanceStatus.LATE else AttendanceStatus.ON_DUTY,
                                            g?.latitude ?: 0.0,
                                            g?.longitude ?: 0.0,
                                            branchDistMeters,
                                            isWithinRadius,
                                            selfiePath
                                        )
                                        punchNotes = ""
                                        customEmpName = ""
                                        selfiePath = ""
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("punch_in_button")
                            ) {
                                Icon(Icons.Outlined.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Punch In Now")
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
                            body = "Use Punch In with live GPS and selfie to track shifts and total duty hours."
                        )
                    }
                } else {
                    items(logs, key = { it.id }) { log ->
                        val isActive = log.punchOutMs == 0L
                        val displayMins = if (isActive) {
                            ((nowMs - log.punchInMs).coerceAtLeast(0L) / 60_000L)
                        } else log.durationMinutes
                        val deptDesig = listOf(log.departmentName, log.designation).filter { it.isNotBlank() }.joinToString(" · ")

                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(log.employeeName, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                    Text(
                                        listOf(deptDesig, log.branchName, log.shiftName).filter { it.isNotBlank() }.joinToString(" · "),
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
                                            StatusPill("Selfie ✓", SapphirePrimary, SapphireSoft)
                                        }
                                    }
                                }
                                StatusPill(
                                    text = if (isActive) "On Duty" else log.status.replace('_', ' '),
                                    color = when {
                                        isActive -> EmeraldSuccess
                                        log.status == "LATE" -> AmberWarning
                                        else -> SapphirePrimary
                                    },
                                    background = when {
                                        isActive -> EmeraldSoft
                                        log.status == "LATE" -> AmberSoft
                                        else -> SapphireSoft
                                    }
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
                                            Text("Punch Out")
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
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Shift Time & Duty Hours",
                        subtitle = "Configure timings, auto duty hours & overnight shifts",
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

    pendingPunchOutLog?.let { outLog ->
        var outNotes by remember(outLog.id) { mutableStateOf(outLog.notes) }
        var outSelfie by remember(outLog.id) { mutableStateOf("") }
        var outGps by remember(outLog.id) { mutableStateOf<GpsReading?>(null) }
        var outLocating by remember(outLog.id) { mutableStateOf(false) }
        val targetBranch = remember(branches, outLog.branchId) { branches.firstOrNull { it.id == outLog.branchId } }
        val outDist = remember(outGps, targetBranch) {
            val g = outGps
            val b = targetBranch
            if (g != null && b != null && (b.latitude != 0.0 || b.longitude != 0.0)) {
                LocationHelper.distanceMeters(g.latitude, g.longitude, b.latitude, b.longitude)
            } else -1L
        }
        val outGeoOk = targetBranch == null || targetBranch.radiusMeters <= 0L || outDist < 0L || outDist <= targetBranch.radiusMeters
        val doOutGps: () -> Unit = {
            scope.launch {
                outLocating = true
                LocationHelper.fetchCurrentLocation(context)
                    .onSuccess { outGps = it }
                    .onFailure { onShowMessage(it.message ?: "GPS unavailable") }
                outLocating = false
            }
        }
        val outPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
            val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (granted) doOutGps()
        }

        AlertDialog(
            onDismissRequest = { pendingPunchOutLog = null },
            containerColor = Color.White,
            title = { Text("Punch Out · ${outLog.employeeName}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val elapsed = ((System.currentTimeMillis() - outLog.punchInMs).coerceAtLeast(0L) / 60_000L)
                    Text("Elapsed Duty Time: ${formatDurationHoursMins(elapsed)}", style = MaterialTheme.typography.titleSmall, color = SapphirePrimary)
                    OutlinedButton(
                        onClick = {
                            if (LocationHelper.hasLocationPermission(context)) doOutGps()
                            else outPerm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        },
                        enabled = !outLocating,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                outLocating -> "Reading GPS..."
                                outDist >= 0L -> "GPS Locked (${outDist}m)"
                                outGps != null -> "GPS Locked"
                                else -> "Capture Punch-Out GPS"
                            }
                        )
                    }
                    PhotoCaptureField(
                        label = "Live Selfie (Punch Out)",
                        photoPath = outSelfie,
                        folder = "attendance",
                        prefix = "punch_out_selfie",
                        onPhotoChanged = { outSelfie = it },
                        onError = onShowMessage
                    )
                    OutlinedTextField(
                        value = outNotes,
                        onValueChange = { outNotes = it },
                        label = { Text("Handover / Exit Notes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPunchOut(
                            outLog,
                            outNotes,
                            outGps?.latitude ?: 0.0,
                            outGps?.longitude ?: 0.0,
                            outDist,
                            outGeoOk,
                            outSelfie
                        )
                        pendingPunchOutLog = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) { Text("Confirm Punch Out") }
            },
            dismissButton = { TextButton(onClick = { pendingPunchOutLog = null }) { Text("Cancel") } }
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
