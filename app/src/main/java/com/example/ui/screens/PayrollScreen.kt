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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ActiveSessionRole
import com.example.data.AttendanceLog
import com.example.data.Branch
import com.example.data.Employee
import com.example.data.OnboardingRecord
import com.example.data.PayslipRecord
import com.example.data.computePayslip
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.KpiTile
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TealSoft
import com.example.ui.theme.TealWater
import com.example.util.PayslipGenerator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun PayrollScreen(
    orgName: String,
    activeRole: ActiveSessionRole,
    userDisplayName: String,
    branches: List<Branch>,
    employees: List<Employee>,
    attendance: List<AttendanceLog>,
    onboarding: List<OnboardingRecord>,
    payslips: List<PayslipRecord>,
    onSavePayslip: (PayslipRecord) -> Unit,
    onSavePayslipsBatch: (List<PayslipRecord>) -> Unit,
    onDeletePayslip: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab, containerColor = SurfaceWhite) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Auto-Generate") },
                modifier = Modifier.testTag("tab_payroll_generate")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Payslips (${payslips.size})") },
                modifier = Modifier.testTag("tab_payroll_slips")
            )
        }

        if (selectedTab == 0) {
            AutoGenerateTab(
                orgName = orgName,
                activeRole = activeRole,
                userDisplayName = userDisplayName,
                branches = branches,
                employees = employees,
                attendance = attendance,
                onboarding = onboarding,
                onSavePayslip = onSavePayslip,
                onSavePayslipsBatch = onSavePayslipsBatch,
                onSwitchToList = { selectedTab = 1 },
                onShowMessage = onShowMessage
            )
        } else {
            PayslipsListTab(
                orgName = orgName,
                activeRole = activeRole,
                payslips = payslips,
                onDeletePayslip = onDeletePayslip,
                onShowMessage = onShowMessage
            )
        }
    }
}

@Composable
private fun AutoGenerateTab(
    orgName: String,
    activeRole: ActiveSessionRole,
    userDisplayName: String,
    branches: List<Branch>,
    employees: List<Employee>,
    attendance: List<AttendanceLog>,
    onboarding: List<OnboardingRecord>,
    onSavePayslip: (PayslipRecord) -> Unit,
    onSavePayslipsBatch: (List<PayslipRecord>) -> Unit,
    onSwitchToList: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val defaultMonth = remember { SimpleDateFormat("yyyy-MM", Locale.US).format(Date()) }
    var monthKey by remember { mutableStateOf(defaultMonth) }
    var branchId by remember(activeRole) {
        mutableStateOf(if (activeRole.isBranchRestricted) activeRole.assignedBranchId else branches.firstOrNull()?.id ?: "")
    }
    val branchEmployees = remember(employees, branchId) {
        employees.filter { branchId.isBlank() || it.branchId == branchId }
    }
    var selectedEmp by remember(branchEmployees) { mutableStateOf(branchEmployees.firstOrNull()) }

    // Salary structure & statutory compliance inputs
    var basicStr by remember { mutableStateOf("12000") }
    var hraStr by remember { mutableStateOf("4000") }
    var convStr by remember { mutableStateOf("1500") }
    var specialStr by remember { mutableStateOf("1500") }
    var otRateStr by remember { mutableStateOf("100") }
    var pfEnabled by remember { mutableStateOf(true) }
    var pfPercentStr by remember { mutableStateOf("12") }
    var pfCapStr by remember { mutableStateOf("15000") }
    var esicEnabled by remember { mutableStateOf(true) }
    var ptStr by remember { mutableStateOf("200") }
    var tdsStr by remember { mutableStateOf("0") }
    var advanceStr by remember { mutableStateOf("0") }
    var useFullMonthIfNoLogs by remember { mutableStateOf(true) }

    // Bank/Statutory overrides auto-filled from OnboardingRecord
    var panNo by remember { mutableStateOf("") }
    var uanNo by remember { mutableStateOf("") }
    var esicNo by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("") }
    var bankAccount by remember { mutableStateOf("") }
    var bankIfsc by remember { mutableStateOf("") }

    LaunchedEffect(selectedEmp, onboarding) {
        val emp = selectedEmp ?: return@LaunchedEffect
        val match = onboarding.firstOrNull {
            (emp.employeeCode.isNotBlank() && it.employeeCode.equals(emp.employeeCode, ignoreCase = true)) ||
                it.fullName.equals(emp.fullName, ignoreCase = true)
        }
        panNo = match?.panNo.orEmpty()
        uanNo = match?.uanNo.orEmpty()
        esicNo = match?.esicNo.orEmpty()
        bankName = match?.bankName.orEmpty()
        bankAccount = match?.bankAccount.orEmpty()
        bankIfsc = match?.bankIfsc.orEmpty()
    }

    val daysInMonth = remember(monthKey) { resolveDaysInMonth(monthKey) }

    fun buildSlipForEmployee(emp: Employee): PayslipRecord {
        val logs = attendance.filter {
            it.dateKey.startsWith(monthKey) &&
                (it.employeeId == emp.id || it.employeeName.equals(emp.fullName, ignoreCase = true))
        }
        val loggedDays = logs.map { it.dateKey }.distinct().size.toDouble()
        val workedHrs = kotlin.math.round((logs.sumOf { it.durationMinutes } / 60.0) * 10.0) / 10.0
        val payableDays = if (loggedDays > 0.0) loggedDays else if (useFullMonthIfNoLogs) daysInMonth.toDouble() else 0.0
        val ratio = if (daysInMonth > 0) (payableDays / daysInMonth.toDouble()).coerceIn(0.0, 1.0) else 1.0
        val otHours = if (loggedDays > 0.0) (workedHrs - loggedDays * 8.0).coerceAtLeast(0.0) else 0.0
        val otRate = otRateStr.toDoubleOrNull() ?: 0.0
        val onb = onboarding.firstOrNull {
            (emp.employeeCode.isNotBlank() && it.employeeCode.equals(emp.employeeCode, ignoreCase = true)) ||
                it.fullName.equals(emp.fullName, ignoreCase = true)
        }
        val isSelected = selectedEmp?.id == emp.id
        val now = System.currentTimeMillis()
        val codeTag = emp.employeeCode.ifBlank { emp.id.take(6).uppercase(Locale.US).ifBlank { "EMP" } }
        val base = PayslipRecord(
            slipNumber = "SLP-$monthKey-$codeTag",
            monthKey = monthKey,
            employeeId = emp.id,
            employeeCode = emp.employeeCode,
            employeeName = emp.fullName,
            departmentName = emp.departmentName,
            designation = emp.designation,
            branchId = emp.branchId,
            branchName = emp.branchName,
            bankName = if (isSelected) bankName else onb?.bankName.orEmpty(),
            bankAccount = if (isSelected) bankAccount else onb?.bankAccount.orEmpty(),
            bankIfsc = if (isSelected) bankIfsc else onb?.bankIfsc.orEmpty(),
            panNo = if (isSelected) panNo else onb?.panNo.orEmpty(),
            uanNo = if (isSelected) uanNo else onb?.uanNo.orEmpty(),
            esicNo = if (isSelected) esicNo else onb?.esicNo.orEmpty(),
            totalMonthDays = daysInMonth.toLong(),
            payableDays = payableDays,
            workedHours = workedHrs,
            overtimeHours = kotlin.math.round(otHours * 10.0) / 10.0,
            basicPay = kotlin.math.round(((basicStr.toDoubleOrNull() ?: 0.0) * ratio) * 100.0) / 100.0,
            hra = kotlin.math.round(((hraStr.toDoubleOrNull() ?: 0.0) * ratio) * 100.0) / 100.0,
            conveyance = kotlin.math.round(((convStr.toDoubleOrNull() ?: 0.0) * ratio) * 100.0) / 100.0,
            specialAllowance = kotlin.math.round(((specialStr.toDoubleOrNull() ?: 0.0) * ratio) * 100.0) / 100.0,
            overtimePay = kotlin.math.round((otHours * otRate) * 100.0) / 100.0,
            pfEnabled = pfEnabled,
            esicEnabled = esicEnabled,
            professionalTax = ptStr.toDoubleOrNull() ?: 0.0,
            tds = tdsStr.toDoubleOrNull() ?: 0.0,
            advanceDeduction = advanceStr.toDoubleOrNull() ?: 0.0,
            generatedBy = userDisplayName,
            generatedAtMs = now
        )
        return computePayslip(
            base = base,
            pfPercent = pfPercentStr.toDoubleOrNull() ?: 12.0,
            pfCapWage = pfCapStr.toDoubleOrNull() ?: 15000.0
        )
    }

    val previewSlip = remember(
        selectedEmp, monthKey, attendance, onboarding,
        basicStr, hraStr, convStr, specialStr, otRateStr,
        pfEnabled, pfPercentStr, pfCapStr, esicEnabled, ptStr, tdsStr, advanceStr,
        useFullMonthIfNoLogs, panNo, uanNo, esicNo, bankName, bankAccount, bankIfsc
    ) {
        selectedEmp?.let(::buildSlipForEmployee)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ErpCard {
                Text("Payroll Period & Branch", style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = monthKey,
                        onValueChange = { monthKey = it },
                        label = { Text("Month (YYYY-MM)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                    if (!activeRole.isBranchRestricted && branches.isNotEmpty()) {
                        val bLabel = if (branchId.isBlank()) "All Branches"
                        else branches.firstOrNull { it.id == branchId }?.name ?: "Branch"
                        PickerDropdownField(
                            label = "Branch",
                            selectedLabel = bLabel,
                            items = listOf(Branch(id = "", name = "All Branches")) + branches,
                            itemLabel = { it.name },
                            onSelect = { branchId = it.id },
                            modifier = Modifier.weight(1.1f)
                        )
                    }
                }
                if (branchEmployees.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    PickerDropdownField(
                        label = "Employee (Single Payslip Preview)",
                        selectedLabel = selectedEmp?.let { "${it.fullName} (${it.designation})" } ?: "Select Employee",
                        items = branchEmployees,
                        itemLabel = { "${it.fullName} · ${it.branchName}" },
                        onSelect = { selectedEmp = it }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Use full month if no punch logs", style = MaterialTheme.typography.bodyMedium, color = SlateNavy900)
                        Text("Otherwise prorate strictly by logged attendance days", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    Switch(checked = useFullMonthIfNoLogs, onCheckedChange = { useFullMonthIfNoLogs = it })
                }
            }
        }

        item {
            ErpCard {
                Text("Earnings & Statutory Compliance Rules", style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Basic (Rs)", basicStr, { basicStr = it }, Modifier.weight(1f))
                    NumField("HRA (Rs)", hraStr, { hraStr = it }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("Conveyance", convStr, { convStr = it }, Modifier.weight(1f))
                    NumField("Special Allow.", specialStr, { specialStr = it }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("OT Rate/Hr", otRateStr, { otRateStr = it }, Modifier.weight(1f))
                    NumField("Prof. Tax (PT)", ptStr, { ptStr = it }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("TDS (Rs)", tdsStr, { tdsStr = it }, Modifier.weight(1f))
                    NumField("Advance Ded.", advanceStr, { advanceStr = it }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("PF Compliance (Emp % + Er +1%)", style = MaterialTheme.typography.bodyMedium, color = SlateNavy900)
                    Switch(checked = pfEnabled, onCheckedChange = { pfEnabled = it })
                }
                if (pfEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField("PF %", pfPercentStr, { pfPercentStr = it }, Modifier.weight(1f))
                        NumField("PF Wage Cap", pfCapStr, { pfCapStr = it }, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ESIC Compliance (0.75% Emp / 3.25% Er)", style = MaterialTheme.typography.bodyMedium, color = SlateNavy900)
                        Text("Applies automatically when Gross ≤ Rs 21,000", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                    Switch(checked = esicEnabled, onCheckedChange = { esicEnabled = it })
                }
            }
        }

        if (previewSlip != null) {
            item {
                ErpCard {
                    Text("Auto-Pulled Statutory & Bank Info", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                    Text("Linked from Pre-Onboarding; editable before export", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(panNo, { panNo = it }, label = { Text("PAN No") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(uanNo, { uanNo = it }, label = { Text("UAN (PF)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(esicNo, { esicNo = it }, label = { Text("ESIC No") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(bankName, { bankName = it }, label = { Text("Bank Name") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(bankAccount, { bankAccount = it }, label = { Text("Account No") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(bankIfsc, { bankIfsc = it }, label = { Text("IFSC") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            }

            item {
                ErpCard(containerColor = SapphireSoft, borderColor = SapphirePrimary.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Live Compliance Preview", style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                        StatusPill(
                            text = "${fmtDays(previewSlip.payableDays)}/${previewSlip.totalMonthDays} Days",
                            color = SapphirePrimary,
                            background = SurfaceWhite
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    PreviewLine("Worked / OT Hours", "${fmtDays(previewSlip.workedHours)}h / ${fmtDays(previewSlip.overtimeHours)}h")
                    PreviewLine("Gross Earnings", formatInr(previewSlip.grossEarnings))
                    PreviewLine("PF Employee / Employer", "${formatInr(previewSlip.pfEmployee)} / ${formatInr(previewSlip.pfEmployer)}")
                    PreviewLine("ESIC Employee / Employer", "${formatInr(previewSlip.esicEmployee)} / ${formatInr(previewSlip.esicEmployer)}")
                    PreviewLine("PT + TDS + Advance", formatInr(previewSlip.professionalTax + previewSlip.tds + previewSlip.advanceDeduction))
                    PreviewLine("Total Deductions", formatInr(previewSlip.totalDeductions))
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Net Payable Salary", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = EmeraldSuccess)
                        Text(formatInr(previewSlip.netPay), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = EmeraldSuccess)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (!activeRole.canAddOrEdit) {
                                onShowMessage("View-only role cannot generate payslips.")
                                return@Button
                            }
                            onSavePayslip(previewSlip)
                            PayslipGenerator.exportPayslipPdf(context, orgName, previewSlip)
                                .onFailure { onShowMessage("PDF error: ${it.localizedMessage}") }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("generate_single_payslip_button")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate & Download Payslip PDF")
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = {
                    if (!activeRole.canAddOrEdit) {
                        onShowMessage("View-only role cannot run bulk payroll.")
                        return@OutlinedButton
                    }
                    if (branchEmployees.isEmpty()) {
                        onShowMessage("No employees in this branch to generate payslips.")
                        return@OutlinedButton
                    }
                    val batch = branchEmployees.map(::buildSlipForEmployee)
                    onSavePayslipsBatch(batch)
                    onSwitchToList()
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bulk_generate_payslips_button")
            ) {
                Icon(Icons.Outlined.AutoMode, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Auto-Generate All Branch Staff (${branchEmployees.size})")
            }
        }
    }
}

@Composable
private fun PayslipsListTab(
    orgName: String,
    activeRole: ActiveSessionRole,
    payslips: List<PayslipRecord>,
    onDeletePayslip: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val totalNet = payslips.sumOf { it.netPay }
    val totalCompliance = payslips.sumOf { it.pfEmployee + it.esicEmployee + it.pfEmployer + it.esicEmployer }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiTile("Net Payout", formatInrShort(totalNet), Icons.Outlined.Payments, EmeraldSuccess, EmeraldSoft, Modifier.weight(1f))
                KpiTile("PF+ESIC Comp.", formatInrShort(totalCompliance), Icons.Outlined.ReceiptLong, TealWater, TealSoft, Modifier.weight(1f))
            }
        }

        item { SectionHeader("Generated Payslips", "${payslips.size} records · Tap PDF to download/share") }

        if (payslips.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "No payslips generated yet",
                    body = "Use the Auto-Generate tab to build compliant payslips with PF, ESIC, PT, TDS, and OT."
                )
            }
        } else {
            items(payslips, key = { it.id.ifBlank { it.slipNumber } }) { p ->
                ErpCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.employeeName, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                            Text(
                                "${p.monthKey} · ${p.branchName} · ${fmtDays(p.payableDays)}/${p.totalMonthDays} days",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                        StatusPill(text = formatInr(p.netPay), color = EmeraldSuccess, background = EmeraldSoft)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Gross: ${formatInr(p.grossEarnings)}  ·  PF: ${formatInr(p.pfEmployee)}  ·  ESIC: ${formatInr(p.esicEmployee)}  ·  Ded: ${formatInr(p.totalDeductions)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                PayslipGenerator.exportPayslipPdf(context, orgName, p)
                                    .onFailure { onShowMessage("PDF export failed: ${it.localizedMessage}") }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download PDF")
                        }
                        if (activeRole.canAddOrEdit && p.id.isNotBlank()) {
                            IconButton(onClick = { onDeletePayslip(p.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete payslip", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { s -> onChange(s.filter { it.isDigit() || it == '.' }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

@Composable
private fun PreviewLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = SlateNavy900)
    }
}

private fun resolveDaysInMonth(monthKey: String): Int {
    val parts = monthKey.split("-")
    if (parts.size != 2) return 30
    val y = parts[0].toIntOrNull() ?: return 30
    val m = (parts[1].toIntOrNull() ?: return 30).coerceIn(1, 12)
    return Calendar.getInstance().apply {
        set(Calendar.YEAR, y)
        set(Calendar.MONTH, m - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }.getActualMaximum(Calendar.DAY_OF_MONTH)
}

private fun formatInr(v: Double): String = "₹%,.2f".format(Locale.US, v)
private fun formatInrShort(v: Double): String = "₹%,.0f".format(Locale.US, v)
private fun fmtDays(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)
