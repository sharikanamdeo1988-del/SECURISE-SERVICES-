package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import com.example.data.UserRole
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ActiveSessionRole
import com.example.data.AppMode
import com.example.data.ApprovalStatus
import com.example.data.AttendanceLog
import com.example.data.AttendanceRegularization
import com.example.data.AttendanceStatus
import com.example.data.Branch
import com.example.data.ComplaintTicket
import com.example.data.EmployeeDeviceSession
import com.example.data.GatePass
import com.example.data.LeaveRequest
import com.example.data.OnboardingRecord
import com.example.data.PanicAlert
import com.example.data.PatrolLog
import com.example.data.PayslipRecord
import com.example.data.SiteVisit
import com.example.data.TankerLog
import com.example.data.TicketStatus
import com.example.data.VisitStatus
import com.example.data.dateKeyMatchesRange
import com.example.data.formatDurationHoursMins
import com.example.data.formatTimeOnly
import com.example.data.todayDateKey
import com.example.ui.components.ErpCard
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TealWater
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class ErpNavTarget {
    ATTENDANCE, ATTENDANCE_CALENDAR, ATTENDANCE_REQUESTS,
    PATROL, SITE_VISITS, APPROVALS, WATER, GATE_PASS, VEHICLES,
    ONBOARDING, FEEDBACK_CHAT, TICKETS, PAYROLL, REPORTS,
    EMPLOYEE_LOGINS, ADMIN_BRANCHES, DIRECTORY
}

private val SoftIconDisc = Color(0xFFE7ECF3)
private val PatternStrokeColor = Color(0xFFDDE3EC)
private val AccentRedCheck = Color(0xFFEF4444)

@Composable
fun HomeDashboardScreen(
    orgName: String,
    userDisplayName: String,
    useCloud: Boolean,
    appMode: AppMode,
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    attendance: List<AttendanceLog>,
    regularizations: List<AttendanceRegularization>,
    leaveRequests: List<LeaveRequest>,
    patrolLogs: List<PatrolLog>,
    siteVisits: List<SiteVisit>,
    tankers: List<TankerLog>,
    gatePasses: List<GatePass>,
    onboardingRecords: List<OnboardingRecord>,
    complaintTickets: List<ComplaintTicket>,
    payslips: List<PayslipRecord>,
    panicAlerts: List<PanicAlert>,
    deviceSessions: List<EmployeeDeviceSession> = emptyList(),
    isCredentialSession: Boolean = false,
    isSeeding: Boolean,
    onSeedStarter: () -> Unit,
    onNavigate: (ErpNavTarget) -> Unit,
    onTriggerPanic: () -> Unit,
    onOpenRoleSwitcher: () -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    var dateOffset by remember { mutableIntStateOf(0) }
    val selectedCal = remember(dateOffset) {
        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, dateOffset) }
    }
    val selectedDateKey = remember(selectedCal) { todayDateKey(selectedCal.timeInMillis) }
    val selectedDateLabel = remember(selectedCal) {
        SimpleDateFormat("EEE, dd-MMM-yyyy", Locale.US).format(selectedCal.time)
    }

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good Morning"
            hour < 17 -> "Good Afternoon"
            else -> "Good Evening"
        }
    }
    val shortName = remember(userDisplayName) {
        userDisplayName.trim().substringBefore(" ").ifBlank { "Admin" }
    }
    val avatarInitial = remember(shortName) { shortName.firstOrNull()?.uppercaseChar()?.toString() ?: "S" }

    val dayLogs = remember(attendance, selectedDateKey) { attendance.filter { it.dateKey == selectedDateKey } }
    val firstInMs = dayLogs.minByOrNull { it.punchInMs }?.punchInMs ?: 0L
    val lastOutMs = dayLogs.filter { it.punchOutMs > 0L }.maxByOrNull { it.punchOutMs }?.punchOutMs ?: 0L
    val totalDayMins = dayLogs.sumOf { log ->
        if (log.punchOutMs > 0L) log.durationMinutes
        else ((System.currentTimeMillis() - log.punchInMs).coerceAtLeast(0L) / 60_000L)
    }
    val onApprovedLeave = leaveRequests.any {
        it.status == ApprovalStatus.APPROVED.name && dateKeyMatchesRange(selectedDateKey, it.fromDate, it.toDate)
    }
    val hasPendingReg = regularizations.any { it.dateKey == selectedDateKey && it.status == ApprovalStatus.PENDING.name }
    val dayStatusHeadline = when {
        dayLogs.any { it.punchOutMs == 0L } -> "On Duty"
        dayLogs.any { it.status == AttendanceStatus.PRESENT.name || it.status == AttendanceStatus.COMPLETED.name } -> "Present"
        dayLogs.any { it.status == AttendanceStatus.HALF_DAY.name } -> "Half Day"
        dayLogs.any { it.status == AttendanceStatus.LATE.name } -> "Late Present"
        dayLogs.any { it.status == AttendanceStatus.SHORT_DUTY.name } -> "Short Duty"
        onApprovedLeave -> "On Leave"
        hasPendingReg -> "Reg. Pending"
        else -> "Not Marked"
    }
    val dayStatusSub = when {
        dayLogs.isNotEmpty() -> "${dayLogs.size} punch record${if (dayLogs.size > 1) "s" else ""} · Tap to open Calendar"
        onApprovedLeave -> "Approved leave logged · Tap to view"
        hasPendingReg -> "Awaiting manager approval"
        else -> "Tap Selfie Punch or Regularize attendance"
    }

    val pendingPasses = gatePasses.count { it.approvalStatus == ApprovalStatus.PENDING.name }
    val pendingOnboarding = onboardingRecords.count { it.status == "PENDING_APPROVAL" }
    val pendingVisits = siteVisits.count {
        it.visitStatus == VisitStatus.COMPLETED.name && it.approvalStatus == ApprovalStatus.PENDING.name
    }
    val pendingRegs = regularizations.count { it.status == ApprovalStatus.PENDING.name }
    val pendingLeaves = leaveRequests.count { it.status == ApprovalStatus.PENDING.name }
    val totalPendingApprovals = pendingPasses + pendingOnboarding + pendingVisits + pendingRegs + pendingLeaves
    val openTicketsCount = complaintTickets.count {
        it.status == TicketStatus.OPEN.name || it.status == TicketStatus.ASSIGNED.name || it.status == TicketStatus.IN_PROGRESS.name
    }

    val canSwitchRole = !isCredentialSession || activeRole.role == UserRole.SUPER_ADMIN
    val activeDevices = remember(deviceSessions) { deviceSessions.filter { it.sessionActive } }
    val onDutyDevicesCount = remember(activeDevices) { activeDevices.count { it.onDuty } }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Color(0xFFF6F8FC)),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Greeting Header (matching reference screenshot)
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(SlateNavy900)
                        .clickable(enabled = canSwitchRole, onClick = onOpenRoleSwitcher),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        avatarInitial,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).clickable(enabled = canSwitchRole, onClick = onOpenRoleSwitcher)
                ) {
                    Text(greeting, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                    Text(
                        shortName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = SlateNavy900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Notification Bell with Red Count Badge
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onNavigate(ErpNavTarget.APPROVALS) }
                        .testTag("home_notifications_bell"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Notifications,
                        contentDescription = "Pending Approvals",
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(28.dp)
                    )
                    if (totalPendingApprovals > 0) {
                        val badgeText = if (totalPendingApprovals > 99) "99+" else totalPendingApprovals.toString()
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-2).dp, y = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AccentRedCheck)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(badgeText, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // First-time starter setup banner
        if (branches.isEmpty() && activeRole.canAddOrEdit) {
            item {
                ErpCard(containerColor = SapphireSoft, borderColor = SapphirePrimary.copy(alpha = 0.3f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = SapphirePrimary)
                        Column(Modifier.weight(1f)) {
                            Text("Initialize Site Setup", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                            Text("Load sample branches, shifts, checklists & patrol points.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onSeedStarter,
                        enabled = !isSeeding,
                        modifier = Modifier.fillMaxWidth().testTag("load_starter_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary)
                    ) {
                        if (isSeeding) {
                            CircularProgressIndicator(Modifier.size(16.dp), Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (isSeeding) "Setting up..." else "Load Starter Setup")
                    }
                }
            }
        }

        // Live Multi-User Monitor pill card for Admin / Owner
        if (canSwitchRole && useCloud) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigate(ErpNavTarget.EMPLOYEE_LOGINS) }
                        .testTag("home_live_device_monitor_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFDCFCE7)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Devices, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Live Multi-User Monitor",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = SlateNavy900
                            )
                            Text(
                                "${activeDevices.size} Device${if (activeDevices.size == 1) "" else "s"} Connected · $onDutyDevicesCount On Duty Now",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldSuccess
                            )
                        }
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Open device monitor", tint = SlateMuted, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 2. Date Stepper Attendance Summary Card (matching reference screenshot)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                border = BorderStroke(1.2.dp, Color(0xFFD5DEE8)),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth().clickable { onNavigate(ErpNavTarget.ATTENDANCE_CALENDAR) }
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Icon(
                        Icons.Outlined.HourglassEmpty,
                        contentDescription = null,
                        tint = SlateMuted,
                        modifier = Modifier.align(Alignment.TopEnd).size(20.dp)
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            IconButton(onClick = { dateOffset -= 1 }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Previous Day", tint = SlateNavy900, modifier = Modifier.size(20.dp))
                            }
                            Text(
                                selectedDateLabel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SlateNavy900,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(onClick = { dateOffset += 1 }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Next Day", tint = SlateNavy900, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            SummaryTimeCol("Time In", if (firstInMs > 0L) formatTimeOnly(firstInMs) else "-:-")
                            SummaryTimeCol("Time Out", if (lastOutMs > 0L) formatTimeOnly(lastOutMs) else "-:-")
                            SummaryTimeCol("In-Hrs", if (totalDayMins > 0L) formatDurationHoursMins(totalDayMins) else "-:-")
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                dayStatusHeadline,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = when (dayStatusHeadline) {
                                    "Present", "On Duty" -> EmeraldSuccess
                                    "Half Day", "Late Present", "Reg. Pending" -> Color(0xFFD97706)
                                    "On Leave" -> TealWater
                                    "Short Duty" -> CrimsonAlert
                                    else -> SlateNavy900
                                }
                            )
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = "Refresh status",
                                tint = SlateMuted,
                                modifier = Modifier.size(18.dp).clickable { dateOffset = 0 }
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(dayStatusSub, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                }
            }
        }

        // 3. Patterned 3x2 Circular Punch & Action Grid Card (matching reference screenshot)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                border = BorderStroke(1.dp, Color(0xFFE3E8EF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Subtle geometric line-art doodle background matching reference card
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val step = 76.dp.toPx()
                        var y = 18.dp.toPx()
                        var row = 0
                        while (y < size.height + 20f) {
                            var x = if (row % 2 == 0) 14.dp.toPx() else 42.dp.toPx()
                            while (x < size.width) {
                                when (((x + y) / 40f).toInt() % 3) {
                                    0 -> drawRoundRect(
                                        color = PatternStrokeColor,
                                        topLeft = Offset(x, y),
                                        size = Size(28.dp.toPx(), 18.dp.toPx()),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                        style = Stroke(width = 1.4.dp.toPx())
                                    )
                                    1 -> drawCircle(
                                        color = PatternStrokeColor,
                                        radius = 12.dp.toPx(),
                                        center = Offset(x + 12f, y + 10f),
                                        style = Stroke(width = 1.4.dp.toPx())
                                    )
                                    else -> drawLine(
                                        color = PatternStrokeColor,
                                        start = Offset(x, y + 14.dp.toPx()),
                                        end = Offset(x + 22.dp.toPx(), y),
                                        strokeWidth = 1.4.dp.toPx()
                                    )
                                }
                                x += step
                            }
                            y += 58.dp.toPx()
                            row++
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            CircleActionTile(
                                label = "Selfie Punch",
                                icon = Icons.Outlined.CameraAlt,
                                showCheck = true,
                                testTag = "home_tile_selfie_punch",
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.ATTENDANCE) }
                            CircleActionTile(
                                label = "Calendar",
                                icon = Icons.Outlined.CalendarMonth,
                                showCheck = true,
                                testTag = "home_tile_calendar",
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.ATTENDANCE_CALENDAR) }
                            CircleActionTile(
                                label = "Team Punch",
                                icon = Icons.Outlined.Groups,
                                showCheck = true,
                                testTag = "home_tile_team",
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.DIRECTORY) }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            CircleActionTile(
                                label = "Regularize",
                                icon = Icons.Outlined.EditCalendar,
                                showCheck = true,
                                testTag = "home_tile_regularize",
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.ATTENDANCE_REQUESTS) }
                            CircleActionTile(
                                label = "Apply Leave",
                                icon = Icons.Outlined.BeachAccess,
                                showCheck = true,
                                testTag = "home_tile_leave",
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.ATTENDANCE_REQUESTS) }
                            CircleActionTile(
                                label = "Sync Status",
                                icon = Icons.Outlined.Sync,
                                showCheck = false,
                                testTag = "home_tile_sync",
                                modifier = Modifier.weight(1f)
                            ) {
                                val modeText = if (useCloud) "Cloud Firestore synced live" else "Offline local device mode active"
                                onShowMessage("$modeText · ${attendance.size} punch logs · ${branches.size} branches")
                            }
                        }
                    }
                }
            }
        }

        // 4. Side-by-side Work & Travel Cards (matching reference screenshot)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Work Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.2.dp, Color(0xFFDCE3EC)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Work", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = SlateNavy900)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            SmallCircleTile(
                                label = "Requests",
                                icon = Icons.AutoMirrored.Outlined.Send,
                                accentTint = AccentRedCheck,
                                badgeCount = pendingRegs + pendingLeaves,
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.ATTENDANCE_REQUESTS) }
                            SmallCircleTile(
                                label = "Approvals",
                                icon = Icons.Outlined.CheckCircle,
                                accentTint = AccentRedCheck,
                                badgeCount = totalPendingApprovals,
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.APPROVALS) }
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            SmallCircleTile(
                                label = "Tickets",
                                icon = Icons.Outlined.ConfirmationNumber,
                                accentTint = AccentRedCheck,
                                badgeCount = openTicketsCount,
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.TICKETS) }
                            SmallCircleTile(
                                label = "Payroll",
                                icon = Icons.Outlined.Payments,
                                accentTint = AccentRedCheck,
                                badgeCount = 0,
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.PAYROLL) }
                        }
                    }
                }

                // Travel Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.2.dp, Color(0xFFDCE3EC)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Travel", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = SlateNavy900)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            SmallCircleTile(
                                label = "Visit Plan",
                                icon = Icons.Outlined.LocationOn,
                                accentTint = AccentRedCheck,
                                badgeCount = 0,
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.SITE_VISITS) }
                            SmallCircleTile(
                                label = "Vehicle",
                                icon = Icons.Outlined.DirectionsCar,
                                accentTint = AccentRedCheck,
                                badgeCount = 0,
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.VEHICLES) }
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            SmallCircleTile(
                                label = "Gate Pass",
                                icon = Icons.Outlined.Shield,
                                accentTint = AccentRedCheck,
                                badgeCount = pendingPasses,
                                modifier = Modifier.weight(1f)
                            ) { onNavigate(ErpNavTarget.GATE_PASS) }
                            SmallCircleTile(
                                label = "Report",
                                icon = Icons.Outlined.BarChart,
                                accentTint = AccentRedCheck,
                                badgeCount = 0,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (activeRole.canDownloadReports) onNavigate(ErpNavTarget.REPORTS)
                                else onOpenRoleSwitcher()
                            }
                        }
                    }
                }
            }
        }

        // 5. Additional Operations Card (keeps every ERP module 1-tap reachable)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Site Operations · ${activeRole.assignedBranchName.ifBlank { orgName }}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SlateNavy900,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        SmallCircleTile("Patrol", Icons.Outlined.Nightlight, AccentRedCheck, patrolLogs.count { it.dateKey == todayDateKey() }, Modifier.weight(1f)) {
                            onNavigate(ErpNavTarget.PATROL)
                        }
                        SmallCircleTile("Water", Icons.Outlined.WaterDrop, TealWater, tankers.count { it.dateKey == todayDateKey() }, Modifier.weight(1f)) {
                            onNavigate(ErpNavTarget.WATER)
                        }
                        SmallCircleTile("Joining", Icons.Outlined.Badge, AccentRedCheck, pendingOnboarding, Modifier.weight(1f)) {
                            onNavigate(ErpNavTarget.ONBOARDING)
                        }
                        SmallCircleTile("Chat", Icons.Outlined.Forum, SapphirePrimary, 0, Modifier.weight(1f)) {
                            onNavigate(ErpNavTarget.FEEDBACK_CHAT)
                        }
                    }
                    if (appMode == AppMode.ADMIN || activeRole.canAddOrEdit || payslips.isNotEmpty() || panicAlerts.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SapphireSoft,
                            border = BorderStroke(1.dp, SapphirePrimary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onNavigate(ErpNavTarget.EMPLOYEE_LOGINS) }
                                .testTag("home_employee_login_button")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Outlined.Key, contentDescription = null, tint = SapphirePrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Employee Login & WhatsApp",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = SapphirePrimary
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SoftIconDisc,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onNavigate(ErpNavTarget.ADMIN_BRANCHES) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null, tint = SlateNavy900, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Branches & Admin", style = MaterialTheme.typography.labelMedium, color = SlateNavy900)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFFEE2E2),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onTriggerPanic)
                                    .testTag("home_panic_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.WarningAmber, contentDescription = "SOS", tint = AccentRedCheck, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("SOS", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = AccentRedCheck)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryTimeCol(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = SlateNavy900)
    }
}

@Composable
private fun CircleActionTile(
    label: String,
    icon: ImageVector,
    showCheck: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(SoftIconDisc),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = SlateNavy900, modifier = Modifier.size(28.dp))
            }
            if (showCheck) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-6).dp, y = (-6).dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(SurfaceWhite)
                        .padding(1.5.dp)
                        .clip(CircleShape)
                        .background(AccentRedCheck),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = SlateNavy900,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SmallCircleTile(
    label: String,
    icon: ImageVector,
    accentTint: Color,
    badgeCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size(54.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(SoftIconDisc),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = SlateNavy900, modifier = Modifier.size(24.dp))
            }
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentTint)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        if (badgeCount > 99) "99+" else badgeCount.toString(),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp),
            color = SlateNavy900,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
