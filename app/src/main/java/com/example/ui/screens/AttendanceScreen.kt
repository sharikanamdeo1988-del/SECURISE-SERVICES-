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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Schedule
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveSessionRole
import com.example.data.AttendanceLog
import com.example.data.AttendanceStatus
import com.example.data.Branch
import com.example.data.Employee
import com.example.data.WorkShift
import com.example.data.formatDateTime
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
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
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    employees: List<Employee>,
    shifts: List<WorkShift>,
    logs: List<AttendanceLog>,
    onPunchIn: (empId: String, empName: String, branchId: String, branchName: String, shiftId: String, shiftName: String, notes: String, status: AttendanceStatus) -> Unit,
    onPunchOut: (AttendanceLog) -> Unit,
    onDeleteAttendance: (String) -> Unit,
    onAddShift: (WorkShift) -> Unit,
    onDeleteShift: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var showAddShift by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val clockText = remember(nowMs) { SimpleDateFormat("hh:mm:ss a", Locale.US).format(Date(nowMs)) }
    val dateText = remember(nowMs) { SimpleDateFormat("EEEE, dd MMM yyyy", Locale.US).format(Date(nowMs)) }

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
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Punch In / Out") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Shifts (${shifts.size})") })
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                                    text = "${logs.count { it.punchOutMs == 0L }} On Duty",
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
                                    itemLabel = { "${it.fullName} (${it.designation})" },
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
                                    itemLabel = { it.name },
                                    onSelect = { selectedBranch = it },
                                    modifier = Modifier.weight(1f)
                                )
                                PickerDropdownField(
                                    label = "Shift",
                                    selectedLabel = selectedShift?.name ?: "General Shift",
                                    items = shifts,
                                    itemLabel = { "${it.name} (${it.startTime}-${it.endTime})" },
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
                                        onPunchIn(
                                            selectedEmp?.id.orEmpty(),
                                            empName,
                                            selectedBranch?.id ?: activeRole.assignedBranchId,
                                            selectedBranch?.name ?: activeRole.assignedBranchName.ifBlank { "Main Site" },
                                            selectedShift?.id.orEmpty(),
                                            selectedShift?.name ?: "General Shift",
                                            punchNotes,
                                            if (markLate) AttendanceStatus.LATE else AttendanceStatus.ON_DUTY
                                        )
                                        punchNotes = ""
                                        customEmpName = ""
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
                    SectionHeader("Attendance Log", "${logs.size} recorded entries")
                }

                if (logs.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.FactCheck,
                            title = "No attendance logged yet",
                            body = "Use Punch In above to start tracking shifts and duty hours."
                        )
                    }
                } else {
                    items(logs, key = { it.id }) { log ->
                        val isActive = log.punchOutMs == 0L
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(log.employeeName, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                    Text("${log.branchName} · ${log.shiftName}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    Text("In: ${formatDateTime(log.punchInMs)}", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                    if (!isActive) {
                                        Text(
                                            "Out: ${formatDateTime(log.punchOutMs)} · ${log.durationMinutes} min",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateMuted
                                        )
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
                                            onClick = { onPunchOut(log) },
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
                        title = "Multiple Shift Management",
                        subtitle = "Configure day, evening & night shifts",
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
                            body = "Add Morning, General, Evening, or Night shifts."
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
                                        "${shift.startTime} – ${shift.endTime} · Grace ${shift.graceMinutes} min",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMuted
                                    )
                                }
                                if (shift.nightShift) {
                                    StatusPill("Night", SapphirePrimary, SapphireSoft)
                                }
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

    if (showAddShift) {
        var name by remember { mutableStateOf("") }
        var start by remember { mutableStateOf("06:00") }
        var end by remember { mutableStateOf("14:00") }
        var grace by remember { mutableStateOf("15") }
        var isNight by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddShift = false },
            containerColor = Color.White,
            title = { Text("Add Work Shift") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Shift Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("Start (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("End (HH:mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = grace, onValueChange = { grace = it.filter(Char::isDigit) }, label = { Text("Grace Minutes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isNight, onCheckedChange = { isNight = it })
                        Text("Night Patrolling / Overnight Shift", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onAddShift(
                            WorkShift(
                                name = name,
                                startTime = start,
                                endTime = end,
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
