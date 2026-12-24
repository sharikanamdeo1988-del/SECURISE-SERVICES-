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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.ApprovalStatus
import com.example.data.AttendanceRegularization
import com.example.data.Branch
import com.example.data.Employee
import com.example.data.LeaveRequest
import com.example.data.WorkShift
import com.example.data.countLeaveDays
import com.example.data.todayDateKey
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.TealWater

@Composable
fun AttendanceRequestsTab(
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    employees: List<Employee>,
    shifts: List<WorkShift>,
    approverManagers: List<String>,
    regularizations: List<AttendanceRegularization>,
    leaveRequests: List<LeaveRequest>,
    onSubmitRegularization: (AttendanceRegularization) -> Unit,
    onDeleteRegularization: (String) -> Unit,
    onSubmitLeave: (LeaveRequest) -> Unit,
    onDeleteLeave: (String) -> Unit
) {
    var showRegDialog by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf("ALL") }

    val shownRegs = if (mode == "LEAVE") emptyList() else regularizations
    val shownLeaves = if (mode == "REG") emptyList() else leaveRequests

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeRole.canAddOrEdit) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showRegDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("apply_reg_button")
                    ) {
                        Icon(Icons.Outlined.EditCalendar, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Regularize")
                    }
                    OutlinedButton(
                        onClick = { showLeaveDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("apply_leave_button")
                    ) {
                        Icon(Icons.Outlined.BeachAccess, contentDescription = null, modifier = Modifier.size(16.dp), tint = TealWater)
                        Spacer(Modifier.width(6.dp))
                        Text("Apply Leave", color = TealWater)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == "ALL", onClick = { mode = "ALL" }, label = { Text("All") })
                FilterChip(selected = mode == "REG", onClick = { mode = "REG" }, label = { Text("Regularize (${regularizations.size})") })
                FilterChip(selected = mode == "LEAVE", onClick = { mode = "LEAVE" }, label = { Text("Leaves (${leaveRequests.size})") })
            }
        }

        if (mode != "LEAVE") {
            item {
                SectionHeader("Attendance Regularization", "Approved requests auto-mark Present")
            }
            if (shownRegs.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.EditCalendar,
                        title = "No regularization requests",
                        body = "Missed a punch? Send a regularization request to your Reporting Manager."
                    )
                }
            } else {
                items(shownRegs, key = { "reg_${it.id}" }) { r ->
                    ErpCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${r.employeeName} · ${r.dateKey}", style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                Text(
                                    "${r.shiftName} (${r.requestedInTime} – ${r.requestedOutTime}) · ${r.branchName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SapphirePrimary
                                )
                                Text("Reason: ${r.reason}", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                if (r.reportingManagerName.isNotBlank()) {
                                    Text("Reporting Mgr: ${r.reportingManagerName}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                }
                                if (r.approvedBy.isNotBlank()) {
                                    Text("Reviewed by ${r.approvedBy}: ${r.approverNote}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                }
                            }
                            StatusPill(
                                text = ApprovalStatus.fromRaw(r.status).label,
                                color = reqStatusColor(r.status),
                                background = reqStatusBg(r.status)
                            )
                        }
                        if (activeRole.canAddOrEdit && r.status == ApprovalStatus.PENDING.name) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { onDeleteRegularization(r.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (mode != "REG") {
            item {
                SectionHeader("Leave Requests", "Approved leaves appear on Attendance Calendar")
            }
            if (shownLeaves.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.BeachAccess,
                        title = "No leave requests",
                        body = "Apply for Casual, Sick, Earned, or Comp Off leave with Reporting Manager approval."
                    )
                }
            } else {
                items(shownLeaves, key = { "lv_${it.id}" }) { lv ->
                    ErpCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${lv.employeeName} · ${lv.leaveType}", style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                Text(
                                    "${lv.fromDate} → ${lv.toDate} (${lv.totalDays} day${if (lv.totalDays > 1L) "s" else ""}) · ${lv.branchName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TealWater
                                )
                                Text("Reason: ${lv.reason}", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                if (lv.reportingManagerName.isNotBlank()) {
                                    Text("Reporting Mgr: ${lv.reportingManagerName}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                }
                                if (lv.approvedBy.isNotBlank()) {
                                    Text("Reviewed by ${lv.approvedBy}: ${lv.approverNote}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                }
                            }
                            StatusPill(
                                text = ApprovalStatus.fromRaw(lv.status).label,
                                color = reqStatusColor(lv.status),
                                background = reqStatusBg(lv.status)
                            )
                        }
                        if (activeRole.canAddOrEdit && lv.status == ApprovalStatus.PENDING.name) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { onDeleteLeave(lv.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRegDialog) {
        RegularizationRequestDialog(
            branches = branches,
            employees = employees,
            shifts = shifts,
            approverManagers = approverManagers,
            initialDateKey = todayDateKey(),
            initialEmployee = employees.firstOrNull(),
            onDismiss = { showRegDialog = false },
            onSubmit = {
                onSubmitRegularization(it)
                showRegDialog = false
            }
        )
    }

    if (showLeaveDialog) {
        LeaveRequestDialog(
            branches = branches,
            employees = employees,
            approverManagers = approverManagers,
            onDismiss = { showLeaveDialog = false },
            onSubmit = {
                onSubmitLeave(it)
                showLeaveDialog = false
            }
        )
    }
}

@Composable
fun RegularizationRequestDialog(
    branches: List<Branch>,
    employees: List<Employee>,
    shifts: List<WorkShift>,
    approverManagers: List<String>,
    initialDateKey: String,
    initialEmployee: Employee?,
    onDismiss: () -> Unit,
    onSubmit: (AttendanceRegularization) -> Unit
) {
    var selEmp by remember { mutableStateOf(initialEmployee ?: employees.firstOrNull()) }
    var customEmpName by remember { mutableStateOf(initialEmployee?.fullName.orEmpty()) }
    var selBranch by remember { mutableStateOf(branches.firstOrNull { it.id == selEmp?.branchId } ?: branches.firstOrNull()) }
    var selShift by remember { mutableStateOf(shifts.firstOrNull()) }
    var dateKey by remember { mutableStateOf(initialDateKey) }
    var inTime by remember { mutableStateOf(selShift?.startTime ?: "09:00") }
    var outTime by remember { mutableStateOf(selShift?.endTime ?: "18:00") }
    var mgrName by remember { mutableStateOf(approverManagers.firstOrNull().orEmpty()) }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Attendance Regularization") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (employees.isNotEmpty()) {
                    PickerDropdownField(
                        label = "Employee",
                        selectedLabel = selEmp?.fullName ?: "Select Employee",
                        items = employees,
                        itemLabel = { it.fullName },
                        onSelect = { e ->
                            selEmp = e
                            branches.firstOrNull { it.id == e.branchId }?.let { selBranch = it }
                        }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PickerDropdownField(
                        label = "Branch",
                        selectedLabel = selBranch?.name ?: "Main Site",
                        items = branches,
                        itemLabel = { it.name },
                        onSelect = { selBranch = it },
                        modifier = Modifier.weight(1f)
                    )
                    PickerDropdownField(
                        label = "Shift",
                        selectedLabel = selShift?.name ?: "General",
                        items = shifts,
                        itemLabel = { "${it.name} (${it.dutyHours}h)" },
                        onSelect = { s ->
                            selShift = s
                            inTime = s.startTime
                            outTime = s.endTime
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = dateKey,
                    onValueChange = { dateKey = it },
                    label = { Text("Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = inTime,
                        onValueChange = { inTime = it },
                        label = { Text("In (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = outTime,
                        onValueChange = { outTime = it },
                        label = { Text("Out (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (approverManagers.isNotEmpty()) {
                    PickerDropdownField(
                        label = "Reporting Manager",
                        selectedLabel = mgrName.ifBlank { "Select Manager" },
                        items = approverManagers,
                        itemLabel = { it },
                        onSelect = { mgrName = it }
                    )
                } else {
                    OutlinedTextField(
                        value = mgrName,
                        onValueChange = { mgrName = it },
                        label = { Text("Reporting Manager") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (e.g. Missed punch / GPS issue) *") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val empName = selEmp?.fullName ?: customEmpName.trim()
                    if (empName.isNotBlank() && dateKey.isNotBlank() && reason.isNotBlank()) {
                        onSubmit(
                            AttendanceRegularization(
                                employeeId = selEmp?.id.orEmpty(),
                                employeeName = empName,
                                departmentName = selEmp?.departmentName.orEmpty(),
                                designation = selEmp?.designation.orEmpty(),
                                branchId = selBranch?.id.orEmpty(),
                                branchName = selBranch?.name ?: "Main Site",
                                shiftId = selShift?.id.orEmpty(),
                                shiftName = selShift?.name ?: "General Shift",
                                dateKey = dateKey.trim(),
                                requestedInTime = inTime.trim().ifBlank { "09:00" },
                                requestedOutTime = outTime.trim().ifBlank { "18:00" },
                                reason = reason.trim(),
                                reportingManagerName = mgrName.trim()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary)
            ) { Text("Send Request") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun LeaveRequestDialog(
    branches: List<Branch>,
    employees: List<Employee>,
    approverManagers: List<String>,
    onDismiss: () -> Unit,
    onSubmit: (LeaveRequest) -> Unit
) {
    val leaveTypes = remember { listOf("Casual Leave", "Sick Leave", "Earned Leave", "Comp Off", "Unpaid Leave") }
    var selEmp by remember { mutableStateOf(employees.firstOrNull()) }
    var customEmpName by remember { mutableStateOf("") }
    var selBranch by remember { mutableStateOf(branches.firstOrNull { it.id == selEmp?.branchId } ?: branches.firstOrNull()) }
    var leaveType by remember { mutableStateOf(leaveTypes.first()) }
    var fromDate by remember { mutableStateOf(todayDateKey()) }
    var toDate by remember { mutableStateOf(todayDateKey()) }
    var mgrName by remember { mutableStateOf(approverManagers.firstOrNull().orEmpty()) }
    var reason by remember { mutableStateOf("") }

    val totalDays = remember(fromDate, toDate) { countLeaveDays(fromDate, toDate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Apply Leave") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (employees.isNotEmpty()) {
                    PickerDropdownField(
                        label = "Employee",
                        selectedLabel = selEmp?.fullName ?: "Select Employee",
                        items = employees,
                        itemLabel = { it.fullName },
                        onSelect = { e ->
                            selEmp = e
                            branches.firstOrNull { it.id == e.branchId }?.let { selBranch = it }
                        }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PickerDropdownField(
                        label = "Branch",
                        selectedLabel = selBranch?.name ?: "Main Site",
                        items = branches,
                        itemLabel = { it.name },
                        onSelect = { selBranch = it },
                        modifier = Modifier.weight(1f)
                    )
                    PickerDropdownField(
                        label = "Leave Type",
                        selectedLabel = leaveType,
                        items = leaveTypes,
                        itemLabel = { it },
                        onSelect = { leaveType = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fromDate,
                        onValueChange = { fromDate = it },
                        label = { Text("From (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = toDate,
                        onValueChange = { toDate = it },
                        label = { Text("To (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                StatusPill("Total Leave Days: $totalDays", TealWater, Color(0xFFE0F2FE))
                if (approverManagers.isNotEmpty()) {
                    PickerDropdownField(
                        label = "Reporting Manager",
                        selectedLabel = mgrName.ifBlank { "Select Manager" },
                        items = approverManagers,
                        itemLabel = { it },
                        onSelect = { mgrName = it }
                    )
                } else {
                    OutlinedTextField(
                        value = mgrName,
                        onValueChange = { mgrName = it },
                        label = { Text("Reporting Manager") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason *") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val empName = selEmp?.fullName ?: customEmpName.trim()
                    if (empName.isNotBlank() && fromDate.isNotBlank() && toDate.isNotBlank() && reason.isNotBlank()) {
                        onSubmit(
                            LeaveRequest(
                                employeeId = selEmp?.id.orEmpty(),
                                employeeName = empName,
                                departmentName = selEmp?.departmentName.orEmpty(),
                                designation = selEmp?.designation.orEmpty(),
                                branchId = selBranch?.id.orEmpty(),
                                branchName = selBranch?.name ?: "Main Site",
                                leaveType = leaveType,
                                fromDate = fromDate.trim(),
                                toDate = toDate.trim(),
                                totalDays = totalDays,
                                reason = reason.trim(),
                                reportingManagerName = mgrName.trim()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TealWater)
            ) { Text("Submit Leave") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun reqStatusColor(raw: String): Color = when (raw) {
    ApprovalStatus.APPROVED.name -> EmeraldSuccess
    ApprovalStatus.DECLINED.name -> CrimsonAlert
    else -> AmberWarning
}

private fun reqStatusBg(raw: String): Color = when (raw) {
    ApprovalStatus.APPROVED.name -> EmeraldSoft
    ApprovalStatus.DECLINED.name -> CrimsonSoft
    else -> AmberSoft
}
