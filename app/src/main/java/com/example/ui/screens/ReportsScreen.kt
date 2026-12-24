package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.ActiveSessionRole
import com.example.data.AttendanceLog
import com.example.data.Branch
import com.example.data.Department
import com.example.data.Designation
import com.example.data.Employee
import com.example.data.GatePass
import com.example.data.OnboardingRecord
import com.example.data.PatrolLog
import com.example.data.PayslipRecord
import com.example.data.SiteVisit
import com.example.data.TankerLog
import com.example.data.WaterMotorLog
import com.example.data.formatDurationHoursMins
import com.example.ui.components.BrandLogoBadge
import com.example.ui.components.ErpCard
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.ReportActionButtons
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.util.ReportExporter
import com.example.util.ReportTable

private data class ReportEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val count: Int,
    val builder: () -> ReportTable
)

@Composable
fun ReportsScreen(
    orgName: String,
    branchLabel: String,
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    departments: List<Department>,
    designations: List<Designation>,
    employees: List<Employee>,
    attendance: List<AttendanceLog>,
    patrolLogs: List<PatrolLog>,
    siteVisits: List<SiteVisit>,
    tankers: List<TankerLog>,
    waterLogs: List<WaterMotorLog>,
    gatePasses: List<GatePass>,
    onboarding: List<OnboardingRecord>,
    payslips: List<PayslipRecord>,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val canDownload = activeRole.canDownloadReports

    // Attendance interactive filter state
    var singleEmployeeMode by remember { mutableStateOf(false) }
    var filterBranch by remember(activeRole) {
        mutableStateOf(if (activeRole.isBranchRestricted) activeRole.assignedBranchId else "")
    }
    var filterDept by remember { mutableStateOf("") }
    var filterDesig by remember { mutableStateOf("") }
    var filterEmployee by remember { mutableStateOf("") }
    var filterMonth by remember { mutableStateOf("") }
    var filterDate by remember { mutableStateOf("") }

    val availableBranches = remember(branches, activeRole) {
        if (activeRole.isBranchRestricted) branches.filter { it.id == activeRole.assignedBranchId }
        else branches
    }
    val monthOptions = remember(attendance) {
        val fromLogs = attendance.mapNotNull { it.dateKey.take(7).takeIf { m -> m.length == 7 } }
        (listOf("") + fromLogs.distinct().sortedDescending())
    }
    val employeeNames = remember(employees, attendance, filterBranch) {
        val fromDir = employees
            .filter { filterBranch.isBlank() || it.branchId == filterBranch }
            .map { it.fullName }
        val fromLogs = attendance
            .filter { filterBranch.isBlank() || it.branchId == filterBranch }
            .map { it.employeeName }
        (fromDir + fromLogs).filter { it.isNotBlank() }.distinct().sorted()
    }
    val deptOptions = remember(departments, attendance) {
        (departments.map { it.name } + attendance.map { it.departmentName })
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    val desigOptions = remember(designations, attendance) {
        (designations.map { it.name } + attendance.map { it.designation })
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    val filteredAttendance = remember(attendance, filterBranch, filterDept, filterDesig, singleEmployeeMode, filterEmployee, filterMonth, filterDate) {
        attendance.filter { log ->
            (filterBranch.isBlank() || log.branchId == filterBranch) &&
                (filterDept.isBlank() || log.departmentName.equals(filterDept, ignoreCase = true)) &&
                (filterDesig.isBlank() || log.designation.equals(filterDesig, ignoreCase = true)) &&
                (!singleEmployeeMode || filterEmployee.isBlank() || log.employeeName.equals(filterEmployee, ignoreCase = true)) &&
                (filterMonth.isBlank() || log.dateKey.startsWith(filterMonth)) &&
                (filterDate.isBlank() || log.dateKey == filterDate.trim())
        }
    }
    val filteredTotalMins = remember(filteredAttendance) { filteredAttendance.sumOf { it.durationMinutes } }
    val selectedBranchName = remember(filterBranch, branches, branchLabel) {
        if (filterBranch.isBlank()) "All Branches"
        else branches.firstOrNull { it.id == filterBranch }?.name ?: branchLabel
    }
    val filterSummaryText = remember(singleEmployeeMode, filterEmployee, filterDept, filterDesig, filterMonth, filterDate) {
        buildList {
            if (singleEmployeeMode && filterEmployee.isNotBlank()) add("Emp: $filterEmployee")
            else add("Full Branch")
            if (filterDept.isNotBlank()) add("Dept: $filterDept")
            if (filterDesig.isNotBlank()) add("Desig: $filterDesig")
            if (filterDate.isNotBlank()) add("Date: $filterDate")
            else if (filterMonth.isNotBlank()) add("Month: $filterMonth")
        }.joinToString(" · ")
    }

    val entries = listOf(
        ReportEntry(
            "Site Visits & Meter KM Report",
            "Branch visits, start/end odometer KM & checklist status",
            Icons.Outlined.Route,
            siteVisits.size
        ) { ReportExporter.buildSiteVisitReport(orgName, branchLabel, siteVisits) },
        ReportEntry(
            "Night Patrolling Report",
            "Located area check-ins, guards, issues & remarks",
            Icons.Outlined.Nightlight,
            patrolLogs.size
        ) { ReportExporter.buildPatrolReport(orgName, branchLabel, patrolLogs) },
        ReportEntry(
            "Water Tanker Management Report",
            "Auto trip count, vehicle no, vendor & capacity",
            Icons.Outlined.LocalShipping,
            tankers.size
        ) { ReportExporter.buildTankerReport(orgName, branchLabel, tankers) },
        ReportEntry(
            "Water Level & Motor Report",
            "Assistant time checks & pump runtime calculation",
            Icons.Outlined.WaterDrop,
            waterLogs.size
        ) { ReportExporter.buildWaterMotorReport(orgName, branchLabel, waterLogs) },
        ReportEntry(
            "Visit / Visitor Register Report",
            "Visitor-only entry records & host approvals",
            Icons.Outlined.Groups,
            gatePasses.count { it.passType == "VISITOR" }
        ) { ReportExporter.buildGatePassReport(orgName, branchLabel, gatePasses, visitorsOnly = true) },
        ReportEntry(
            "Gate Pass Report (All Types)",
            "Visitor, Vendor, Works & Delivery passes",
            Icons.Outlined.Shield,
            gatePasses.size
        ) { ReportExporter.buildGatePassReport(orgName, branchLabel, gatePasses, visitorsOnly = false) },
        ReportEntry(
            "Employee Pre-Joining Details Report",
            "Aadhaar, PAN, UAN, ESIC, bank & approval status",
            Icons.Outlined.Badge,
            onboarding.size
        ) { ReportExporter.buildOnboardingReport(orgName, branchLabel, onboarding) },
        ReportEntry(
            "Payroll & Compliance Summary Report",
            "Gross, PF, ESIC, PT, TDS, Advance & Net Pay",
            Icons.Outlined.ReceiptLong,
            payslips.size
        ) { ReportExporter.buildPayrollReport(orgName, branchLabel, payslips) }
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ErpCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BrandLogoBadge(
                        modifier = Modifier.size(width = 66.dp, height = 56.dp),
                        cornerRadius = 10.dp,
                        innerPadding = 3.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Reports Center (PDF & Excel)",
                            style = MaterialTheme.typography.titleMedium,
                            color = SlateNavy900
                        )
                        Text(
                            "Branch scope: $branchLabel · Branded with official logo",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }
                }
            }
        }

        if (!canDownload) {
            item {
                ErpCard(containerColor = AmberSoft, borderColor = AmberWarning.copy(alpha = 0.4f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = AmberWarning)
                        Text(
                            "Your active role (${activeRole.permission.label}) is View Only. Ask Super Admin to enable report downloads.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateNavy900
                        )
                    }
                }
            }
        }

        // Dedicated Custom Attendance Export Card
        item {
            ErpCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.FactCheck, contentDescription = null, tint = SapphirePrimary, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Employee Attendance Report (Custom Filter)", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                        Text("Full branch or separate employee by month, date, dept & role", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !singleEmployeeMode,
                        onClick = { singleEmployeeMode = false },
                        label = { Text("Full Branch") }
                    )
                    FilterChip(
                        selected = singleEmployeeMode,
                        onClick = { singleEmployeeMode = true },
                        label = { Text("Single Employee") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PickerDropdownField(
                        label = "Branch",
                        selectedLabel = selectedBranchName,
                        items = if (activeRole.isBranchRestricted) availableBranches else listOf(Branch(id = "", name = "All Branches")) + availableBranches,
                        itemLabel = { it.name },
                        onSelect = { filterBranch = it.id },
                        modifier = Modifier.weight(1f)
                    )
                    PickerDropdownField(
                        label = "Month",
                        selectedLabel = filterMonth.ifBlank { "All Months" },
                        items = monthOptions,
                        itemLabel = { it.ifBlank { "All Months" } },
                        onSelect = { filterMonth = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PickerDropdownField(
                        label = "Department",
                        selectedLabel = filterDept.ifBlank { "All Depts" },
                        items = listOf("") + deptOptions,
                        itemLabel = { it.ifBlank { "All Depts" } },
                        onSelect = { filterDept = it },
                        modifier = Modifier.weight(1f)
                    )
                    PickerDropdownField(
                        label = "Designation",
                        selectedLabel = filterDesig.ifBlank { "All Roles" },
                        items = listOf("") + desigOptions,
                        itemLabel = { it.ifBlank { "All Roles" } },
                        onSelect = { filterDesig = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (singleEmployeeMode) {
                    Spacer(Modifier.height(8.dp))
                    PickerDropdownField(
                        label = "Select Employee",
                        selectedLabel = filterEmployee.ifBlank { "All Employees" },
                        items = listOf("") + employeeNames,
                        itemLabel = { it.ifBlank { "All Employees" } },
                        onSelect = { filterEmployee = it }
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = filterDate,
                    onValueChange = { filterDate = it },
                    label = { Text("Exact Date (YYYY-MM-DD, optional)") },
                    singleLine = true,
                    trailingIcon = if (filterDate.isNotBlank()) {
                        {
                            IconButton(onClick = { filterDate = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Clear date")
                            }
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        text = "${filteredAttendance.size} rows match",
                        color = SapphirePrimary,
                        background = SapphireSoft
                    )
                    StatusPill(
                        text = "Total ${formatDurationHoursMins(filteredTotalMins)}",
                        color = EmeraldSuccess,
                        background = EmeraldSoft
                    )
                }
                Spacer(Modifier.height(10.dp))
                ReportActionButtons(
                    enabled = canDownload,
                    onPdf = {
                        val table = ReportExporter.buildAttendanceReport(orgName, selectedBranchName, filteredAttendance, filterSummaryText)
                        ReportExporter.exportAndSharePdf(context, table)
                            .onFailure { onShowMessage("PDF export failed: ${it.localizedMessage}") }
                    },
                    onExcel = {
                        val table = ReportExporter.buildAttendanceReport(orgName, selectedBranchName, filteredAttendance, filterSummaryText)
                        ReportExporter.exportAndShareExcel(context, table)
                            .onFailure { onShowMessage("Excel export failed: ${it.localizedMessage}") }
                    }
                )
            }
        }

        item { SectionHeader("Other Operational Reports", "${entries.size} exports (PDF & Excel)") }

        items(entries) { entry ->
            ErpCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(entry.icon, contentDescription = null, tint = SapphirePrimary, modifier = Modifier.size(26.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.title, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                        Text("${entry.subtitle} · ${entry.count} rows", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                }
                Spacer(Modifier.height(10.dp))
                ReportActionButtons(
                    enabled = canDownload,
                    onPdf = {
                        ReportExporter.exportAndSharePdf(context, entry.builder())
                            .onFailure { onShowMessage("PDF export failed: ${it.localizedMessage}") }
                    },
                    onExcel = {
                        ReportExporter.exportAndShareExcel(context, entry.builder())
                            .onFailure { onShowMessage("Excel export failed: ${it.localizedMessage}") }
                    }
                )
            }
        }
    }
}
