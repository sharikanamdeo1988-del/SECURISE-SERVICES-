package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ActiveSessionRole
import com.example.data.AppMode
import com.example.data.AttendanceLog
import com.example.data.Branch
import com.example.data.ComplaintTicket
import com.example.data.GatePass
import com.example.data.OnboardingRecord
import com.example.data.PanicAlert
import com.example.data.PatrolLog
import com.example.data.PayslipRecord
import com.example.data.SiteVisit
import com.example.data.TankerLog
import com.example.data.TicketStatus
import com.example.data.VisitStatus
import com.example.data.ApprovalStatus
import com.example.data.todayDateKey
import com.example.ui.components.BrandLogoBadge
import com.example.ui.components.ErpCard
import com.example.ui.components.KpiTile
import com.example.ui.components.SectionHeader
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
import com.example.ui.theme.SlateNavy800
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TealSoft
import com.example.ui.theme.TealWater

enum class ErpNavTarget {
    ATTENDANCE, PATROL, SITE_VISITS, APPROVALS, WATER, GATE_PASS, VEHICLES, ONBOARDING, FEEDBACK_CHAT, TICKETS, PAYROLL, REPORTS, ADMIN_BRANCHES, DIRECTORY
}

@Composable
fun HomeDashboardScreen(
    orgName: String,
    appMode: AppMode,
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    attendance: List<AttendanceLog>,
    patrolLogs: List<PatrolLog>,
    siteVisits: List<SiteVisit>,
    tankers: List<TankerLog>,
    gatePasses: List<GatePass>,
    onboardingRecords: List<OnboardingRecord>,
    complaintTickets: List<ComplaintTicket>,
    payslips: List<PayslipRecord>,
    panicAlerts: List<PanicAlert>,
    isSeeding: Boolean,
    onSeedStarter: () -> Unit,
    onNavigate: (ErpNavTarget) -> Unit,
    onTriggerPanic: () -> Unit,
    onOpenRoleSwitcher: () -> Unit
) {
    val today = todayDateKey()
    val onDutyCount = attendance.count { it.punchOutMs == 0L }
    val todayPatrols = patrolLogs.count { it.dateKey == today }
    val todayTankers = tankers.count { it.dateKey == today }
    val todayLiters = tankers.filter { it.dateKey == today }.sumOf { it.capacityLiters }
    val pendingPasses = gatePasses.count { it.approvalStatus == ApprovalStatus.PENDING.name }
    val pendingOnboarding = onboardingRecords.count { it.status == "PENDING_APPROVAL" }
    val pendingVisits = siteVisits.count {
        it.visitStatus == VisitStatus.COMPLETED.name && it.approvalStatus == ApprovalStatus.PENDING.name
    }
    val totalPendingApprovals = pendingPasses + pendingOnboarding + pendingVisits
    val openTicketsCount = complaintTickets.count {
        it.status == TicketStatus.OPEN.name || it.status == TicketStatus.ASSIGNED.name || it.status == TicketStatus.IN_PROGRESS.name
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Command Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(SlateNavy900, SlateNavy800, if (appMode == AppMode.ADMIN) SapphirePrimary else TealWater)))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = "${appMode.label} · ${activeRole.role.label}",
                            color = Color.White,
                            background = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.clickable(onClick = onOpenRoleSwitcher)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonAlert,
                            modifier = Modifier
                                .clickable(onClick = onTriggerPanic)
                                .testTag("home_panic_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("SOS", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BrandLogoBadge(
                            modifier = Modifier.size(width = 68.dp, height = 58.dp),
                            cornerRadius = 12.dp,
                            innerPadding = 3.dp,
                            borderColor = Color.White.copy(alpha = 0.5f)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(orgName, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Text(
                                "${activeRole.assignedBranchName.ifBlank { "All Branches" }} · ${activeRole.permission.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                    if (panicAlerts.isNotEmpty()) {
                        val latest = panicAlerts.first()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonAlert.copy(alpha = 0.25f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Last SOS: ${latest.triggeredBy} · ${latest.branchName} → ${latest.emergencyPhone}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // First-time Starter Setup prompt
        if (branches.isEmpty() && activeRole.canAddOrEdit) {
            item {
                ErpCard(containerColor = SapphireSoft, borderColor = SapphirePrimary.copy(alpha = 0.3f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = SapphirePrimary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Initialize Site Setup", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                            Text(
                                "Create sample branches, 4 shifts, night patrol checkpoints, motor schedules & client roles in one tap.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onSeedStarter,
                        enabled = !isSeeding,
                        modifier = Modifier.fillMaxWidth().testTag("load_starter_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary)
                    ) {
                        if (isSeeding) {
                            CircularProgressIndicator(Modifier.size(18.dp), Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (isSeeding) "Setting up..." else "Load Starter Setup")
                    }
                }
            }
        }

        // Live KPI Grid
        item {
            SectionHeader("Today's Snapshot", "Live synced across branches")
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile(
                    label = "On Duty Now",
                    value = onDutyCount.toString(),
                    icon = Icons.Outlined.FactCheck,
                    accent = EmeraldSuccess,
                    accentBg = EmeraldSoft,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(ErpNavTarget.ATTENDANCE) }
                )
                KpiTile(
                    label = "Night Patrols",
                    value = todayPatrols.toString(),
                    icon = Icons.Outlined.Nightlight,
                    accent = SapphirePrimary,
                    accentBg = SapphireSoft,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(ErpNavTarget.PATROL) }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile(
                    label = "Tankers (${todayLiters / 1000}k L)",
                    value = todayTankers.toString(),
                    icon = Icons.Outlined.LocalShipping,
                    accent = TealWater,
                    accentBg = TealSoft,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(ErpNavTarget.WATER) }
                )
                KpiTile(
                    label = "Pending Passes",
                    value = pendingPasses.toString(),
                    icon = Icons.Outlined.Shield,
                    accent = AmberWarning,
                    accentBg = AmberSoft,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(ErpNavTarget.GATE_PASS) }
                )
            }
        }

        // Quick Module Tiles
        item {
            SectionHeader(
                title = if (appMode == AppMode.ADMIN) "Admin Control Modules" else "Employee Field Modules",
                subtitle = "Tap any workflow to open"
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModuleQuickTile(Icons.Outlined.FactCheck, "Punch & Shifts", "In/Out & shift setup", EmeraldSuccess, EmeraldSoft, Modifier.weight(1f)) {
                        onNavigate(ErpNavTarget.ATTENDANCE)
                    }
                    ModuleQuickTile(Icons.Outlined.Nightlight, "Night Patrolling", "Checkpoints & logs", SapphirePrimary, SapphireSoft, Modifier.weight(1f)) {
                        onNavigate(ErpNavTarget.PATROL)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModuleQuickTile(Icons.Outlined.WaterDrop, "Tankers & Motors", "Trips, levels, timers", TealWater, TealSoft, Modifier.weight(1f)) {
                        onNavigate(ErpNavTarget.WATER)
                    }
                    ModuleQuickTile(Icons.Outlined.Shield, "Gate Pass", "WhatsApp approval", AmberWarning, AmberSoft, Modifier.weight(1f)) {
                        onNavigate(ErpNavTarget.GATE_PASS)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModuleQuickTile(Icons.Outlined.DirectionsCar, "Vehicle Verify", "Live plate photo OCR", SapphirePrimary, SapphireSoft, Modifier.weight(1f)) {
                        onNavigate(ErpNavTarget.VEHICLES)
                    }
                    ModuleQuickTile(
                        Icons.Outlined.Badge,
                        "Pre-Onboarding",
                        if (pendingOnboarding > 0) "$pendingOnboarding pending approval" else "Docs, sign & ID card",
                        if (pendingOnboarding > 0) AmberWarning else SlateNavy900,
                        if (pendingOnboarding > 0) AmberSoft else SapphireSoft,
                        Modifier.weight(1f)
                    ) {
                        onNavigate(ErpNavTarget.ONBOARDING)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModuleQuickTile(Icons.Outlined.Route, "Site Visits & KM", "Auto odometer & checklist", TealWater, TealSoft, Modifier.weight(1f)) {
                        onNavigate(ErpNavTarget.SITE_VISITS)
                    }
                    ModuleQuickTile(
                        Icons.Outlined.Approval,
                        "Approvals Panel",
                        if (totalPendingApprovals > 0) "$totalPendingApprovals pending review" else "Passes, joining & visits",
                        if (totalPendingApprovals > 0) AmberWarning else SapphirePrimary,
                        if (totalPendingApprovals > 0) AmberSoft else SapphireSoft,
                        Modifier.weight(1f)
                    ) {
                        onNavigate(ErpNavTarget.APPROVALS)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModuleQuickTile(Icons.Outlined.Forum, "Feedback & Chat", "Client live ratings & chat", SapphirePrimary, SapphireSoft, Modifier.weight(1f)) {
                        onNavigate(ErpNavTarget.FEEDBACK_CHAT)
                    }
                    ModuleQuickTile(
                        Icons.Outlined.ConfirmationNumber,
                        "Complaint Tickets",
                        if (openTicketsCount > 0) "$openTicketsCount active tickets" else "Step-wise reply & track",
                        if (openTicketsCount > 0) CrimsonAlert else AmberWarning,
                        if (openTicketsCount > 0) CrimsonSoft else AmberSoft,
                        Modifier.weight(1f)
                    ) {
                        onNavigate(ErpNavTarget.TICKETS)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModuleQuickTile(
                        Icons.Outlined.Payments,
                        "Payroll & Payslips",
                        if (payslips.isNotEmpty()) "${payslips.size} PDFs · PF/ESIC auto" else "Auto compliance PDF",
                        EmeraldSuccess,
                        EmeraldSoft,
                        Modifier.weight(1f)
                    ) {
                        onNavigate(ErpNavTarget.PAYROLL)
                    }
                    ModuleQuickTile(Icons.Outlined.Call, "Branch Directory", "Direct call staff", TealWater, TealSoft, Modifier.weight(1f)) {
                        onNavigate(ErpNavTarget.DIRECTORY)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (activeRole.canDownloadReports) {
                        ModuleQuickTile(Icons.Outlined.PictureAsPdf, "Reports Center", "9 PDF & Excel exports", CrimsonAlert, CrimsonSoft, Modifier.weight(1f)) {
                            onNavigate(ErpNavTarget.REPORTS)
                        }
                    } else {
                        ModuleQuickTile(Icons.Outlined.AdminPanelSettings, "Access Info", activeRole.permission.label, SlateMuted, SapphireSoft, Modifier.weight(1f)) {
                            onOpenRoleSwitcher()
                        }
                    }
                    ModuleQuickTile(Icons.Outlined.AdminPanelSettings, "Access & Roles", activeRole.role.label, SlateNavy900, SapphireSoft, Modifier.weight(1f)) {
                        onOpenRoleSwitcher()
                    }
                }
                if (appMode == AppMode.ADMIN) {
                    OutlinedButton(
                        onClick = { onNavigate(ErpNavTarget.ADMIN_BRANCHES) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Branches, Permissions, Emergency SOS & APK Share")
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleQuickTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    tintBg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tintBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Text(title, style = MaterialTheme.typography.titleSmall, color = SlateNavy900, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateMuted, maxLines = 1)
        }
    }
}
