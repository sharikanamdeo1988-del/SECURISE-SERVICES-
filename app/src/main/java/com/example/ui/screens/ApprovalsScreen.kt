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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ActiveSessionRole
import com.example.data.ApprovalStatus
import com.example.data.AttendanceRegularization
import com.example.data.GatePass
import com.example.data.LeaveRequest
import com.example.data.OnboardingRecord
import com.example.data.OnboardingStatus
import com.example.data.SiteVisit
import com.example.data.VisitStatus
import com.example.data.formatDateTime
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.KpiTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.TealSoft
import com.example.ui.theme.TealWater
import java.util.Locale

private sealed class RejectTarget {
    data class GatePassTarget(val pass: GatePass) : RejectTarget()
    data class OnboardingTarget(val record: OnboardingRecord) : RejectTarget()
    data class SiteVisitTarget(val visit: SiteVisit) : RejectTarget()
    data class RegularizationTarget(val reg: AttendanceRegularization) : RejectTarget()
    data class LeaveTarget(val leave: LeaveRequest) : RejectTarget()
}

@Composable
fun ApprovalsScreen(
    activeRole: ActiveSessionRole,
    approverName: String,
    gatePasses: List<GatePass>,
    onboardingRecords: List<OnboardingRecord>,
    siteVisits: List<SiteVisit>,
    regularizations: List<AttendanceRegularization>,
    leaveRequests: List<LeaveRequest>,
    onApproveGatePass: (id: String, status: ApprovalStatus, note: String) -> Unit,
    onApproveOnboarding: (record: OnboardingRecord, status: OnboardingStatus, approvedBy: String, remarks: String) -> Unit,
    onApproveSiteVisit: (id: String, status: ApprovalStatus, approvedBy: String, note: String) -> Unit,
    onApproveRegularization: (reg: AttendanceRegularization, status: ApprovalStatus, approvedBy: String, note: String) -> Unit,
    onApproveLeave: (id: String, status: ApprovalStatus, approvedBy: String, note: String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingOnly by remember { mutableStateOf(true) }
    var rejectTarget by remember { mutableStateOf<RejectTarget?>(null) }

    val canApprove = activeRole.canApprove
    val pendingPasses = gatePasses.count { it.approvalStatus == ApprovalStatus.PENDING.name }
    val pendingOnboarding = onboardingRecords.count { it.status == OnboardingStatus.PENDING_APPROVAL.name }
    val pendingVisits = siteVisits.count {
        it.visitStatus == VisitStatus.COMPLETED.name && it.approvalStatus == ApprovalStatus.PENDING.name
    }
    val pendingRegs = regularizations.count { it.status == ApprovalStatus.PENDING.name }
    val pendingLeaves = leaveRequests.count { it.status == ApprovalStatus.PENDING.name }

    val shownPasses = if (pendingOnly) gatePasses.filter { it.approvalStatus == ApprovalStatus.PENDING.name } else gatePasses
    val shownOnboarding = if (pendingOnly) onboardingRecords.filter { it.status == OnboardingStatus.PENDING_APPROVAL.name } else onboardingRecords
    val shownVisits = if (pendingOnly) {
        siteVisits.filter { it.visitStatus == VisitStatus.COMPLETED.name && it.approvalStatus == ApprovalStatus.PENDING.name }
    } else siteVisits
    val shownRegs = if (pendingOnly) regularizations.filter { it.status == ApprovalStatus.PENDING.name } else regularizations
    val shownLeaves = if (pendingOnly) leaveRequests.filter { it.status == ApprovalStatus.PENDING.name } else leaveRequests

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                KpiTile("Passes", pendingPasses.toString(), Icons.Outlined.Shield, AmberWarning, AmberSoft, Modifier.width(108.dp)) { selectedTab = 0 }
            }
            item {
                KpiTile("Joining", pendingOnboarding.toString(), Icons.Outlined.Badge, SapphirePrimary, SapphireSoft, Modifier.width(108.dp)) { selectedTab = 1 }
            }
            item {
                KpiTile("Visits", pendingVisits.toString(), Icons.Outlined.Route, TealWater, TealSoft, Modifier.width(108.dp)) { selectedTab = 2 }
            }
            item {
                KpiTile("Reg Req", pendingRegs.toString(), Icons.Outlined.EditCalendar, SapphirePrimary, SapphireSoft, Modifier.width(108.dp)) { selectedTab = 3 }
            }
            item {
                KpiTile("Leaves", pendingLeaves.toString(), Icons.Outlined.BeachAccess, EmeraldSuccess, EmeraldSoft, Modifier.width(108.dp)) { selectedTab = 4 }
            }
        }

        if (!canApprove) {
            ErpCard(
                modifier = Modifier.padding(horizontal = 16.dp),
                containerColor = AmberSoft,
                borderColor = AmberWarning.copy(alpha = 0.4f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = AmberWarning)
                    Text(
                        "Approvals are restricted to authorised roles (Super Admin / Reporting Manager). Current role: ${activeRole.role.label}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateNavy900
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Gate ($pendingPasses)") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Joining ($pendingOnboarding)") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Visits ($pendingVisits)") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Reg ($pendingRegs)") })
            Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("Leave ($pendingLeaves)") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = pendingOnly, onClick = { pendingOnly = true }, label = { Text("Pending Queue") })
                    FilterChip(selected = !pendingOnly, onClick = { pendingOnly = false }, label = { Text("All History") })
                }
            }

            when (selectedTab) {
                0 -> {
                    item { SectionHeader("Gate Pass Approvals", "${shownPasses.size} visitor/vendor/delivery entries") }
                    if (shownPasses.isEmpty()) {
                        item {
                            EmptyStatePanel(Icons.Outlined.FactCheck, "No gate passes here", "Pending visitor, vendor, works, and delivery approvals will appear here.")
                        }
                    } else {
                        items(shownPasses, key = { it.id }) { gp ->
                            ErpCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${gp.visitorName} (${gp.passType})", style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                        Text("${gp.branchName} · Host: ${gp.hostName} (${gp.hostPhone})", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                        Text("Purpose: ${gp.purpose.ifBlank { "Visit" }} · ${formatDateTime(gp.timeInMs)}", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                    }
                                    StatusPill(
                                        text = ApprovalStatus.fromRaw(gp.approvalStatus).label,
                                        color = approvalColor(gp.approvalStatus),
                                        background = approvalBg(gp.approvalStatus)
                                    )
                                }
                                if (canApprove && gp.approvalStatus == ApprovalStatus.PENDING.name) {
                                    Spacer(Modifier.height(10.dp))
                                    ApprovalButtonRow(
                                        onApprove = { onApproveGatePass(gp.id, ApprovalStatus.APPROVED, "Approved by $approverName") },
                                        onDecline = { rejectTarget = RejectTarget.GatePassTarget(gp) },
                                        approveTag = "approve_gp_${gp.id}"
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item { SectionHeader("Pre-Onboarding Approvals", "${shownOnboarding.size} employee joining forms") }
                    if (shownOnboarding.isEmpty()) {
                        item {
                            EmptyStatePanel(Icons.Outlined.Badge, "No onboarding approvals", "Submitted pre-onboarding records appear here for ID card approval.")
                        }
                    } else {
                        items(shownOnboarding, key = { it.id }) { rec ->
                            ErpCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(rec.fullName, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                        Text(
                                            listOf(rec.departmentName, rec.designation, rec.branchName).filter { it.isNotBlank() }.joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateMuted
                                        )
                                        Text("ID: ${rec.employeeCode} · Ph: ${rec.phone}", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                        Text("Bank: ${rec.bankName} · Aadhaar: ${rec.aadhaarNo.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    }
                                    StatusPill(
                                        text = OnboardingStatus.fromRaw(rec.status).label,
                                        color = when (rec.status) {
                                            OnboardingStatus.APPROVED.name -> EmeraldSuccess
                                            OnboardingStatus.REJECTED.name -> CrimsonAlert
                                            else -> AmberWarning
                                        },
                                        background = when (rec.status) {
                                            OnboardingStatus.APPROVED.name -> EmeraldSoft
                                            OnboardingStatus.REJECTED.name -> CrimsonSoft
                                            else -> AmberSoft
                                        }
                                    )
                                }
                                if (canApprove && rec.status == OnboardingStatus.PENDING_APPROVAL.name) {
                                    Spacer(Modifier.height(10.dp))
                                    ApprovalButtonRow(
                                        onApprove = { onApproveOnboarding(rec, OnboardingStatus.APPROVED, approverName, "Verified & approved") },
                                        onDecline = { rejectTarget = RejectTarget.OnboardingTarget(rec) },
                                        approveTag = "approve_ob_${rec.id}"
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item { SectionHeader("Site Visit Approvals", "${shownVisits.size} inspection & KM claims") }
                    if (shownVisits.isEmpty()) {
                        item {
                            EmptyStatePanel(Icons.Outlined.Route, "No site visits awaiting approval", "Completed site visits with meter readings & checklists appear here.")
                        }
                    } else {
                        items(shownVisits, key = { it.id }) { v ->
                            val checkedCount = v.checklistResults.count { it.startsWith("✓") }
                            ErpCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${v.branchName} · ${v.visitorName}", style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                        Text(v.purpose.ifBlank { "Site Inspection" }, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                        Text(
                                            "Meter: ${String.format(Locale.US, "%.1f", v.startOdometerKm)} → ${String.format(Locale.US, "%.1f", v.endOdometerKm)} km (${String.format(Locale.US, "%.1f", v.distanceKm)} km)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TealWater
                                        )
                                        if (v.checklistResults.isNotEmpty()) {
                                            Text("Checklist: $checkedCount/${v.checklistResults.size} passed", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                        }
                                    }
                                    StatusPill(
                                        text = ApprovalStatus.fromRaw(v.approvalStatus).label,
                                        color = approvalColor(v.approvalStatus),
                                        background = approvalBg(v.approvalStatus)
                                    )
                                }
                                if (canApprove && v.visitStatus == VisitStatus.COMPLETED.name && v.approvalStatus == ApprovalStatus.PENDING.name) {
                                    Spacer(Modifier.height(10.dp))
                                    ApprovalButtonRow(
                                        onApprove = { onApproveSiteVisit(v.id, ApprovalStatus.APPROVED, approverName, "Visit & KM verified") },
                                        onDecline = { rejectTarget = RejectTarget.SiteVisitTarget(v) },
                                        approveTag = "approve_sv_${v.id}"
                                    )
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item { SectionHeader("Attendance Regularization", "Approving automatically marks employee Present") }
                    if (shownRegs.isEmpty()) {
                        item {
                            EmptyStatePanel(Icons.Outlined.EditCalendar, "No regularization requests", "Attendance regularization requests from employees appear here for Reporting Manager approval.")
                        }
                    } else {
                        items(shownRegs, key = { it.id }) { rg ->
                            ErpCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${rg.employeeName} · ${rg.dateKey}", style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                        Text(
                                            "${rg.shiftName} (${rg.requestedInTime} – ${rg.requestedOutTime}) · ${rg.branchName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SapphirePrimary
                                        )
                                        Text("Reason: ${rg.reason}", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                        if (rg.reportingManagerName.isNotBlank()) {
                                            Text("Reporting Mgr: ${rg.reportingManagerName}", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                        }
                                    }
                                    StatusPill(
                                        text = ApprovalStatus.fromRaw(rg.status).label,
                                        color = approvalColor(rg.status),
                                        background = approvalBg(rg.status)
                                    )
                                }
                                if (canApprove && rg.status == ApprovalStatus.PENDING.name) {
                                    Spacer(Modifier.height(10.dp))
                                    ApprovalButtonRow(
                                        onApprove = { onApproveRegularization(rg, ApprovalStatus.APPROVED, approverName, "Attendance regularized & marked Present") },
                                        onDecline = { rejectTarget = RejectTarget.RegularizationTarget(rg) },
                                        approveTag = "approve_reg_${rg.id}"
                                    )
                                }
                            }
                        }
                    }
                }

                4 -> {
                    item { SectionHeader("Leave Request Approvals", "Approved leaves reflect on the Attendance Calendar") }
                    if (shownLeaves.isEmpty()) {
                        item {
                            EmptyStatePanel(Icons.Outlined.BeachAccess, "No leave requests", "Employee leave applications appear here for Reporting Manager approval.")
                        }
                    } else {
                        items(shownLeaves, key = { it.id }) { lv ->
                            ErpCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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
                                    }
                                    StatusPill(
                                        text = ApprovalStatus.fromRaw(lv.status).label,
                                        color = approvalColor(lv.status),
                                        background = approvalBg(lv.status)
                                    )
                                }
                                if (canApprove && lv.status == ApprovalStatus.PENDING.name) {
                                    Spacer(Modifier.height(10.dp))
                                    ApprovalButtonRow(
                                        onApprove = { onApproveLeave(lv.id, ApprovalStatus.APPROVED, approverName, "Leave approved") },
                                        onDecline = { rejectTarget = RejectTarget.LeaveTarget(lv) },
                                        approveTag = "approve_lv_${lv.id}"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    rejectTarget?.let { target ->
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            containerColor = Color.White,
            title = { Text("Decline / Reject with Reason") },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Reason / Remarks") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val reason = note.trim().ifBlank { "Declined by $approverName" }
                        when (target) {
                            is RejectTarget.GatePassTarget -> onApproveGatePass(target.pass.id, ApprovalStatus.DECLINED, reason)
                            is RejectTarget.OnboardingTarget -> onApproveOnboarding(target.record, OnboardingStatus.REJECTED, approverName, reason)
                            is RejectTarget.SiteVisitTarget -> onApproveSiteVisit(target.visit.id, ApprovalStatus.DECLINED, approverName, reason)
                            is RejectTarget.RegularizationTarget -> onApproveRegularization(target.reg, ApprovalStatus.DECLINED, approverName, reason)
                            is RejectTarget.LeaveTarget -> onApproveLeave(target.leave.id, ApprovalStatus.DECLINED, approverName, reason)
                        }
                        rejectTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) { Text("Confirm Decline") }
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ApprovalButtonRow(
    onApprove: () -> Unit,
    onDecline: () -> Unit,
    approveTag: String
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onApprove,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).testTag(approveTag)
        ) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Approve")
        }
        OutlinedButton(
            onClick = onDecline,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Decline")
        }
    }
}

private fun approvalColor(raw: String): Color = when (raw) {
    ApprovalStatus.APPROVED.name -> EmeraldSuccess
    ApprovalStatus.DECLINED.name -> CrimsonAlert
    else -> AmberWarning
}

private fun approvalBg(raw: String): Color = when (raw) {
    ApprovalStatus.APPROVED.name -> EmeraldSoft
    ApprovalStatus.DECLINED.name -> CrimsonSoft
    else -> AmberSoft
}
