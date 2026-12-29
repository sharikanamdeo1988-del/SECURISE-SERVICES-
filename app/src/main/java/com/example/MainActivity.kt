package com.example

import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.isPlaceholderWebClientId
import com.example.auth.performSignOut
import com.example.data.AccessPermission
import com.example.data.ActiveSessionRole
import com.example.data.AppMode
import com.example.data.EmployeeDeviceSession
import com.example.data.ErpRepository
import com.example.data.LocalErpDataSource
import com.example.data.UserRole
import com.example.ui.components.BrandLogoBadge
import com.example.ui.components.PanicAlarmDialog
import com.example.ui.components.RoleAndModeSheet
import com.example.ui.screens.AdminBranchesScreen
import com.example.ui.screens.ApprovalsScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EmployeeLoginsScreen
import com.example.ui.screens.ErpNavTarget
import com.example.ui.screens.FeedbackChatScreen
import com.example.ui.screens.GatePassScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PatrolScreen
import com.example.ui.screens.PayrollScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SiteVisitScreen
import com.example.ui.screens.TicketsScreen
import com.example.ui.screens.VehicleVerifyScreen
import com.example.ui.screens.WaterScreen
import com.example.ui.theme.CanvasSteel
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.ShiftGuardTheme
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.SurfaceWhite
import com.example.util.CachedLoginIdentity
import com.example.util.ExternalActions
import com.example.util.LoginDirectoryCache
import com.example.viewmodel.ErpViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class ShellScreen(
    val title: String,
    val selectedIcon: ImageVector? = null,
    val unselectedIcon: ImageVector? = null,
    val testTag: String
) {
    HOME("Command", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_home"),
    ATTENDANCE("Shifts", Icons.Filled.FactCheck, Icons.Outlined.FactCheck, "nav_attendance"),
    WATER("Water", Icons.Filled.WaterDrop, Icons.Outlined.WaterDrop, "nav_water"),
    GATE("Gate Pass", Icons.Filled.Shield, Icons.Outlined.Shield, "nav_gate"),
    REPORTS("Reports", Icons.Filled.PictureAsPdf, Icons.Outlined.PictureAsPdf, "nav_reports"),
    PATROL("Night Patrolling", null, null, "screen_patrol"),
    SITE_VISITS("Site Visits & KM", null, null, "screen_site_visits"),
    APPROVALS("Approvals Panel", null, null, "screen_approvals"),
    VEHICLES("Vehicle Verify", null, null, "screen_vehicles"),
    ONBOARDING("Onboarding & ID", Icons.Outlined.Badge, Icons.Outlined.Badge, "screen_onboarding"),
    FEEDBACK_CHAT("Feedback & Chat", null, null, "screen_feedback_chat"),
    TICKETS("Complaint Tickets", null, null, "screen_tickets"),
    PAYROLL("Payroll & Payslips", null, null, "screen_payroll"),
    EMPLOYEE_LOGINS("Employee Logins", null, null, "screen_employee_logins"),
    ADMIN_BRANCHES("Admin & Access", Icons.Outlined.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "screen_admin")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShiftGuardTheme {
                ShiftGuardRoot()
            }
        }
    }
}

@Composable
private fun ShiftGuardRoot() {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.applicationContext.getSharedPreferences("shiftguard_prefs", Context.MODE_PRIVATE)
    }
    var currentUser by remember { mutableStateOf(runCatching { Firebase.auth.currentUser }.getOrNull()) }
    var credentialIdentity by remember {
        mutableStateOf(
            if (currentUser == null) LoginDirectoryCache.loadActiveSession(context) else null
        )
    }

    LaunchedEffect(Unit) {
        // Remove any legacy unauthenticated offline bypass flag so only Google or ID/Password unlocks the app.
        if (prefs.getBoolean("offline_mode_enabled", false)) {
            prefs.edit().putBoolean("offline_mode_enabled", false).apply()
        }
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                credentialIdentity = null
                LoginDirectoryCache.clearActiveSession(context)
            }
        }
        val registered = runCatching {
            Firebase.auth.addAuthStateListener(listener)
            true
        }.getOrDefault(false)
        onDispose {
            if (registered) runCatching { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    val isPlaceholderConfig = remember(context) { isPlaceholderWebClientId(context) }

    LaunchedEffect(credentialIdentity, isPlaceholderConfig) {
        val c = credentialIdentity
        if (c != null && !isPlaceholderConfig && c.channelId.length != 64) {
            // Clear stale local-only pre-sync sessions so user re-logs in once and connects live to the cloud org.
            LoginDirectoryCache.clearActiveSession(context)
            credentialIdentity = null
        }
    }

    val user = currentUser
    val cred = credentialIdentity
    when {
        cred != null && (cred.channelId.length == 64 || isPlaceholderConfig) -> {
            val mappedRole = UserRole.fromRaw(cred.role)
            val mappedPerm = AccessPermission.fromRaw(cred.permission)
            val targetMode = if (cred.isAdminPortal) AppMode.ADMIN else AppMode.EMPLOYEE
            val credUseCloud = cred.channelId.length == 64 && !isPlaceholderConfig
            key("cred_${cred.loginId}_${cred.isAdminPortal}_${cred.channelId.take(8)}") {
                ErpAppShell(
                    sessionKey = "cred_${cred.loginId}_${cred.isAdminPortal}_${cred.channelId.take(8)}",
                    useCloud = credUseCloud,
                    isCredentialSession = true,
                    sessionChannelId = cred.channelId.takeIf { it.length == 64 },
                    credentialIdentity = cred,
                    userDisplayName = "${cred.displayName} (${cred.loginId})",
                    initialModeOverride = targetMode,
                    initialRoleOverride = ActiveSessionRole(
                        label = cred.displayName,
                        role = mappedRole,
                        permission = mappedPerm,
                        assignedBranchId = cred.branchId,
                        assignedBranchName = cred.branchName.ifBlank { if (mappedRole == UserRole.SUPER_ADMIN) "All Branches" else "Assigned Site" }
                    ),
                    onExitOffline = {
                        LoginDirectoryCache.clearActiveSession(context)
                        credentialIdentity = null
                    },
                    onSwitchToEmployeeLogin = { identity ->
                        LoginDirectoryCache.saveActiveSession(context, identity)
                        credentialIdentity = identity
                    }
                )
            }
        }
        user != null -> {
            key("cloud_${user.uid}") {
                ErpAppShell(
                    sessionKey = "cloud_${user.uid}",
                    useCloud = true,
                    isCredentialSession = false,
                    sessionChannelId = null,
                    credentialIdentity = null,
                    userDisplayName = user.displayName?.takeIf { it.isNotBlank() } ?: user.email ?: "Admin",
                    ownerEmail = user.email.orEmpty(),
                    initialModeOverride = null,
                    initialRoleOverride = null,
                    onExitOffline = {},
                    onSwitchToEmployeeLogin = { identity ->
                        LoginDirectoryCache.saveActiveSession(context, identity)
                        credentialIdentity = identity
                    }
                )
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = {
                    LoginDirectoryCache.clearActiveSession(context)
                    credentialIdentity = null
                    currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                },
                onCredentialLogin = { identity ->
                    LoginDirectoryCache.saveActiveSession(context, identity)
                    credentialIdentity = identity
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ErpAppShell(
    sessionKey: String,
    useCloud: Boolean,
    isCredentialSession: Boolean = false,
    sessionChannelId: String? = null,
    credentialIdentity: CachedLoginIdentity? = null,
    userDisplayName: String,
    ownerEmail: String = "",
    initialModeOverride: AppMode? = null,
    initialRoleOverride: ActiveSessionRole? = null,
    onExitOffline: () -> Unit,
    onSwitchToEmployeeLogin: (CachedLoginIdentity) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: ErpViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dataSource = if (useCloud) {
                    val dbId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    ErpRepository(
                        db = db,
                        sessionChannelId = sessionChannelId,
                        isCredentialSession = isCredentialSession
                    )
                } else {
                    LocalErpDataSource(app)
                }
                ErpViewModel(dataSource)
            }
        }
    )

    val appMode by vm.appMode.collectAsStateWithLifecycle()
    val activeRole by vm.activeRole.collectAsStateWithLifecycle()
    val selectedBranchId by vm.selectedBranchId.collectAsStateWithLifecycle()
    val isSeeding by vm.isSeeding.collectAsStateWithLifecycle()
    val snackMsg by vm.message.collectAsStateWithLifecycle()

    val settings by vm.orgSettings.collectAsStateWithLifecycle()
    val departments by vm.departments.collectAsStateWithLifecycle()
    val designations by vm.designations.collectAsStateWithLifecycle()
    val branches by vm.branches.collectAsStateWithLifecycle()
    val accessRoles by vm.accessRoles.collectAsStateWithLifecycle()
    val employees by vm.employees.collectAsStateWithLifecycle()
    val shifts by vm.shifts.collectAsStateWithLifecycle()
    val attendance by vm.attendance.collectAsStateWithLifecycle()
    val patrolAreas by vm.patrolAreas.collectAsStateWithLifecycle()
    val patrolLogs by vm.patrolLogs.collectAsStateWithLifecycle()
    val visitChecklists by vm.visitChecklists.collectAsStateWithLifecycle()
    val siteVisits by vm.siteVisits.collectAsStateWithLifecycle()
    val tankers by vm.tankers.collectAsStateWithLifecycle()
    val waterLogs by vm.waterLogs.collectAsStateWithLifecycle()
    val waterSchedules by vm.waterSchedules.collectAsStateWithLifecycle()
    val gatePasses by vm.gatePasses.collectAsStateWithLifecycle()
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val onboarding by vm.onboardingRecords.collectAsStateWithLifecycle()
    val panicAlerts by vm.panicAlerts.collectAsStateWithLifecycle()
    val clientFeedback by vm.clientFeedback.collectAsStateWithLifecycle()
    val chatMessages by vm.chatMessages.collectAsStateWithLifecycle()
    val complaintTickets by vm.complaintTickets.collectAsStateWithLifecycle()
    val payslips by vm.payslips.collectAsStateWithLifecycle()
    val regularizations by vm.regularizations.collectAsStateWithLifecycle()
    val leaveRequests by vm.leaveRequests.collectAsStateWithLifecycle()
    val deviceSessions by vm.deviceSessions.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (initialModeOverride != null) vm.setAppMode(initialModeOverride)
        if (initialRoleOverride != null) vm.setActiveRole(initialRoleOverride)
    }

    val deviceModelLabel = remember {
        "${Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }} ${Build.MODEL.orEmpty()}".trim().ifBlank { "Android Phone" }
    }
    val presenceSessionId = remember(credentialIdentity) {
        if (credentialIdentity == null) ""
        else "${if (credentialIdentity.isAdminPortal) "adm" else "emp"}_${credentialIdentity.id.ifBlank { credentialIdentity.loginId }.replace(Regex("[^A-Za-z0-9_-]"), "_")}"
    }
    val isUserOnDuty = remember(attendance, credentialIdentity) {
        if (credentialIdentity == null) false
        else attendance.any {
            it.punchOutMs == 0L && (
                (credentialIdentity.id.isNotBlank() && it.employeeId == credentialIdentity.id) ||
                    it.employeeName.equals(credentialIdentity.displayName, ignoreCase = true)
                )
        }
    }

    // Check remote revocation for logged-in employee/manager phones
    LaunchedEffect(isCredentialSession, useCloud, credentialIdentity?.sessionKey) {
        if (isCredentialSession && useCloud && credentialIdentity != null && credentialIdentity.sessionKey.length == 64) {
            val dbId = context.getString(R.string.firestore_database_id)
            val stillActive = LoginDirectoryCache.isRemoteSessionStillActive(dbId, credentialIdentity.sessionKey)
            if (!stillActive) {
                vm.showMessage("Your login was disabled or reset by Admin. Please sign in again.")
                onExitOffline()
            }
        }
    }

    // Report live device presence for Admin's multi-user monitor
    LaunchedEffect(isCredentialSession, useCloud, credentialIdentity?.loginId, isUserOnDuty, branches.size) {
        if (isCredentialSession && useCloud && credentialIdentity != null && presenceSessionId.isNotBlank()) {
            val resolvedBranch = credentialIdentity.branchName.ifBlank {
                branches.firstOrNull { it.id == credentialIdentity.branchId }?.name ?: "Assigned Site"
            }
            vm.reportDevicePresence(
                EmployeeDeviceSession(
                    id = presenceSessionId,
                    entityId = presenceSessionId,
                    loginId = credentialIdentity.loginId,
                    displayName = credentialIdentity.displayName,
                    role = credentialIdentity.role,
                    branchId = credentialIdentity.branchId,
                    branchName = resolvedBranch,
                    deviceModel = deviceModelLabel,
                    onDuty = isUserOnDuty,
                    sessionActive = true,
                    lastAction = if (isUserOnDuty) "On Duty (Punched In)" else "Online",
                    lastSeenMs = System.currentTimeMillis()
                )
            )
        }
    }

    val orgName = settings?.orgName?.ifBlank { "ShiftGuard ERP" } ?: "ShiftGuard ERP"
    val apkDownloadUrl = settings?.apkDownloadUrl.orEmpty()
    val emergencyPhone = settings?.emergencyPhone?.ifBlank { "112" } ?: "112"
    val emergencyLabel = settings?.emergencyLabel?.ifBlank { "Emergency Helpline" } ?: "Emergency Helpline"
    var lastCloudSyncSignature by remember { mutableStateOf("") }

    LaunchedEffect(employees, accessRoles, orgName, apkDownloadUrl, useCloud, isCredentialSession) {
        if (!isCredentialSession && (employees.isNotEmpty() || accessRoles.isNotEmpty() || apkDownloadUrl.isNotBlank())) {
            LoginDirectoryCache.syncFromState(context, employees, accessRoles, orgName, apkDownloadUrl)
            if (useCloud && (employees.isNotEmpty() || accessRoles.isNotEmpty())) {
                val sig = buildString {
                    append(orgName).append('|').append(apkDownloadUrl).append('|')
                    employees.forEach {
                        append(it.employeeCode).append(':')
                            .append(it.loginPasswordHash.hashCode()).append(':')
                            .append(it.activeSessionKey.take(8)).append(':')
                            .append(it.loginEnabled).append(';')
                    }
                    append('|')
                    accessRoles.forEach {
                        append(it.loginId).append(':')
                            .append(it.loginPasswordHash.hashCode()).append(':')
                            .append(it.activeSessionKey.take(8)).append(':')
                            .append(it.loginEnabled).append(';')
                    }
                }
                if (sig != lastCloudSyncSignature) {
                    lastCloudSyncSignature = sig
                    vm.syncLoginDirectoryToCloud()
                }
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackMsg) {
        val m = snackMsg
        if (m != null) {
            snackbarHostState.showSnackbar(m)
            vm.clearMessage()
        }
    }

    var currentScreen by rememberSaveable { mutableStateOf(ShellScreen.HOME) }
    var adminInitialTab by remember { mutableIntStateOf(0) }
    var attendanceInitialTab by remember { mutableIntStateOf(0) }
    var showPanicDialog by remember { mutableStateOf(false) }
    var showRoleSheet by remember { mutableStateOf(false) }
    var showBranchMenu by remember { mutableStateOf(false) }

    if (currentScreen != ShellScreen.HOME) {
        BackHandler { currentScreen = ShellScreen.HOME }
    }

    val effectiveBranchId = if (activeRole.isBranchRestricted) activeRole.assignedBranchId else selectedBranchId
    val effectiveBranchLabel = if (effectiveBranchId.isBlank()) "All Branches"
        else branches.firstOrNull { it.id == effectiveBranchId }?.name ?: activeRole.assignedBranchName.ifBlank { "Branch" }

    val canSwitchRole = !isCredentialSession || activeRole.role == UserRole.SUPER_ADMIN
    val isEmployeeScoped = isCredentialSession && credentialIdentity != null && activeRole.role == UserRole.EMPLOYEE

    // Apply branch scoping automatically for Client/Manager or selected branch filter, plus personal scoping for Employee logins
    val fEmployees = remember(employees, effectiveBranchId, isEmployeeScoped, credentialIdentity) {
        val branchFiltered = if (effectiveBranchId.isBlank()) employees else employees.filter { it.branchId == effectiveBranchId }
        if (isEmployeeScoped && credentialIdentity != null) {
            branchFiltered.filter {
                it.id == credentialIdentity.id || it.employeeCode.equals(credentialIdentity.loginId, ignoreCase = true)
            }.ifEmpty { branchFiltered }
        } else branchFiltered
    }
    val fAttendance = remember(attendance, effectiveBranchId, isEmployeeScoped, credentialIdentity) {
        val branchFiltered = if (effectiveBranchId.isBlank()) attendance else attendance.filter { it.branchId == effectiveBranchId }
        if (isEmployeeScoped && credentialIdentity != null) {
            branchFiltered.filter {
                (credentialIdentity.id.isNotBlank() && it.employeeId == credentialIdentity.id) ||
                    it.employeeName.equals(credentialIdentity.displayName, ignoreCase = true)
            }
        } else branchFiltered
    }
    val fPatrolAreas = remember(patrolAreas, effectiveBranchId) { if (effectiveBranchId.isBlank()) patrolAreas else patrolAreas.filter { it.branchId == effectiveBranchId } }
    val fPatrolLogs = remember(patrolLogs, effectiveBranchId) { if (effectiveBranchId.isBlank()) patrolLogs else patrolLogs.filter { it.branchId == effectiveBranchId } }
    val fChecklists = remember(visitChecklists, effectiveBranchId) {
        if (effectiveBranchId.isBlank()) visitChecklists
        else visitChecklists.filter { it.branchId == effectiveBranchId || it.branchId.isBlank() }
    }
    val fSiteVisits = remember(siteVisits, effectiveBranchId) {
        if (effectiveBranchId.isBlank()) siteVisits else siteVisits.filter { it.branchId == effectiveBranchId }
    }
    val fTankers = remember(tankers, effectiveBranchId) { if (effectiveBranchId.isBlank()) tankers else tankers.filter { it.branchId == effectiveBranchId } }
    val fWaterLogs = remember(waterLogs, effectiveBranchId) { if (effectiveBranchId.isBlank()) waterLogs else waterLogs.filter { it.branchId == effectiveBranchId } }
    val fSchedules = remember(waterSchedules, effectiveBranchId) { if (effectiveBranchId.isBlank()) waterSchedules else waterSchedules.filter { it.branchId == effectiveBranchId } }
    val fPasses = remember(gatePasses, effectiveBranchId) { if (effectiveBranchId.isBlank()) gatePasses else gatePasses.filter { it.branchId == effectiveBranchId } }
    val fVehicles = remember(vehicles, effectiveBranchId) { if (effectiveBranchId.isBlank()) vehicles else vehicles.filter { it.branchId == effectiveBranchId } }
    val fOnboarding = remember(onboarding, effectiveBranchId) { if (effectiveBranchId.isBlank()) onboarding else onboarding.filter { it.branchId == effectiveBranchId } }
    val fFeedback = remember(clientFeedback, effectiveBranchId) { if (effectiveBranchId.isBlank()) clientFeedback else clientFeedback.filter { it.branchId == effectiveBranchId || it.branchId.isBlank() } }
    val fChat = remember(chatMessages, effectiveBranchId) { if (effectiveBranchId.isBlank()) chatMessages else chatMessages.filter { it.branchId == effectiveBranchId || it.branchId.isBlank() } }
    val fTickets = remember(complaintTickets, effectiveBranchId) { if (effectiveBranchId.isBlank()) complaintTickets else complaintTickets.filter { it.branchId == effectiveBranchId } }
    val fPayslips = remember(payslips, effectiveBranchId, isEmployeeScoped, credentialIdentity) {
        val branchFiltered = if (effectiveBranchId.isBlank()) payslips else payslips.filter { it.branchId == effectiveBranchId }
        if (isEmployeeScoped && credentialIdentity != null) {
            branchFiltered.filter {
                (credentialIdentity.id.isNotBlank() && it.employeeId == credentialIdentity.id) ||
                    it.employeeName.equals(credentialIdentity.displayName, ignoreCase = true)
            }
        } else branchFiltered
    }
    val fRegularizations = remember(regularizations, effectiveBranchId, isEmployeeScoped, credentialIdentity) {
        val branchFiltered = if (effectiveBranchId.isBlank()) regularizations else regularizations.filter { it.branchId == effectiveBranchId }
        if (isEmployeeScoped && credentialIdentity != null) {
            branchFiltered.filter {
                (credentialIdentity.id.isNotBlank() && it.employeeId == credentialIdentity.id) ||
                    it.employeeName.equals(credentialIdentity.displayName, ignoreCase = true)
            }
        } else branchFiltered
    }
    val fLeaveRequests = remember(leaveRequests, effectiveBranchId, isEmployeeScoped, credentialIdentity) {
        val branchFiltered = if (effectiveBranchId.isBlank()) leaveRequests else leaveRequests.filter { it.branchId == effectiveBranchId }
        if (isEmployeeScoped && credentialIdentity != null) {
            branchFiltered.filter {
                (credentialIdentity.id.isNotBlank() && it.employeeId == credentialIdentity.id) ||
                    it.employeeName.equals(credentialIdentity.displayName, ignoreCase = true)
            }
        } else branchFiltered
    }
    val approverManagers = remember(accessRoles, userDisplayName) {
        (accessRoles.map { it.name }.filter { it.isNotBlank() } + listOf(userDisplayName)).distinct()
    }

    val primaryNav = remember(appMode) {
        if (appMode == AppMode.ADMIN) {
            listOf(ShellScreen.HOME, ShellScreen.ATTENDANCE, ShellScreen.WATER, ShellScreen.GATE, ShellScreen.REPORTS)
        } else {
            listOf(ShellScreen.HOME, ShellScreen.ATTENDANCE, ShellScreen.WATER, ShellScreen.GATE)
        }
    }

    val navigateTarget: (ErpNavTarget) -> Unit = { target ->
        when (target) {
            ErpNavTarget.ATTENDANCE -> {
                attendanceInitialTab = 0
                currentScreen = ShellScreen.ATTENDANCE
            }
            ErpNavTarget.ATTENDANCE_CALENDAR -> {
                attendanceInitialTab = 1
                currentScreen = ShellScreen.ATTENDANCE
            }
            ErpNavTarget.ATTENDANCE_REQUESTS -> {
                attendanceInitialTab = 2
                currentScreen = ShellScreen.ATTENDANCE
            }
            ErpNavTarget.PATROL -> currentScreen = ShellScreen.PATROL
            ErpNavTarget.SITE_VISITS -> currentScreen = ShellScreen.SITE_VISITS
            ErpNavTarget.APPROVALS -> currentScreen = ShellScreen.APPROVALS
            ErpNavTarget.WATER -> currentScreen = ShellScreen.WATER
            ErpNavTarget.GATE_PASS -> currentScreen = ShellScreen.GATE
            ErpNavTarget.VEHICLES -> currentScreen = ShellScreen.VEHICLES
            ErpNavTarget.ONBOARDING -> currentScreen = ShellScreen.ONBOARDING
            ErpNavTarget.FEEDBACK_CHAT -> currentScreen = ShellScreen.FEEDBACK_CHAT
            ErpNavTarget.TICKETS -> currentScreen = ShellScreen.TICKETS
            ErpNavTarget.PAYROLL -> currentScreen = ShellScreen.PAYROLL
            ErpNavTarget.REPORTS -> currentScreen = ShellScreen.REPORTS
            ErpNavTarget.EMPLOYEE_LOGINS -> currentScreen = ShellScreen.EMPLOYEE_LOGINS
            ErpNavTarget.ADMIN_BRANCHES -> {
                adminInitialTab = 0
                currentScreen = ShellScreen.ADMIN_BRANCHES
            }
            ErpNavTarget.DIRECTORY -> {
                adminInitialTab = 1
                currentScreen = ShellScreen.ADMIN_BRANCHES
            }
        }
    }

    // Immediate credential cache sync wrappers so newly created IDs/passwords work for login instantaneously.
    val createEmployeeAndCache: (com.example.data.Employee, String?) -> Unit = { emp, rawPassword ->
        vm.addEmployee(emp, rawPassword)
        if (emp.loginPasswordHash.isNotBlank()) {
            LoginDirectoryCache.upsertEmployee(
                context = context,
                id = emp.id,
                employeeCode = emp.employeeCode,
                fullName = emp.fullName,
                phone = emp.phone,
                branchId = emp.branchId,
                branchName = emp.branchName,
                passwordHash = emp.loginPasswordHash,
                enabled = emp.loginEnabled && emp.active,
                orgName = orgName,
                apkDownloadUrl = apkDownloadUrl
            )
        }
    }
    val updateEmployeeCredsAndCache: (com.example.data.Employee, String, String, String?, Boolean, String?) -> Unit =
        { emp, newCode, newPhone, pwdHash, enabled, rawPassword ->
            vm.updateEmployeeCredentials(emp.id, newCode, newPhone, pwdHash, enabled, rawPassword)
            val hashToCache = pwdHash?.takeIf { it.isNotBlank() } ?: emp.loginPasswordHash
            if (hashToCache.isNotBlank()) {
                LoginDirectoryCache.upsertEmployee(
                    context = context,
                    id = emp.id,
                    employeeCode = newCode,
                    fullName = emp.fullName,
                    phone = newPhone,
                    branchId = emp.branchId,
                    branchName = emp.branchName,
                    passwordHash = hashToCache,
                    enabled = enabled && emp.active,
                    orgName = orgName,
                    apkDownloadUrl = apkDownloadUrl
                )
            }
        }
    val updateEmployeeCredsByIdAndCache: (String, String, String, String?, Boolean, String?) -> Unit =
        { id, newCode, newPhone, pwdHash, enabled, rawPassword ->
            val emp = employees.firstOrNull { it.id == id }
            if (emp != null) updateEmployeeCredsAndCache(emp, newCode, newPhone, pwdHash, enabled, rawPassword)
            else vm.updateEmployeeCredentials(id, newCode, newPhone, pwdHash, enabled, rawPassword)
        }
    val deleteEmployeeAndCache: (String) -> Unit = { id ->
        vm.deleteEmployee(id)
        LoginDirectoryCache.removeEntry(context, id, isAdminPortal = false)
    }
    val addRoleAndCache: (com.example.data.AccessRole, String?) -> Unit = { r, rawPassword ->
        vm.addAccessRole(r, rawPassword)
        if (r.loginPasswordHash.isNotBlank()) {
            LoginDirectoryCache.upsertAdminRole(context, r, orgName, apkDownloadUrl)
        }
    }
    val updateRoleCredsByIdAndCache: (String, String, String, String?, Boolean, String?) -> Unit =
        { id, loginId, phone, pwdHash, enabled, rawPassword ->
            vm.updateAccessRoleCredentials(id, loginId, phone, pwdHash, enabled, rawPassword)
            val role = accessRoles.firstOrNull { it.id == id }
            val hashToCache = pwdHash?.takeIf { it.isNotBlank() } ?: role?.loginPasswordHash.orEmpty()
            if (role != null && hashToCache.isNotBlank()) {
                LoginDirectoryCache.upsertAdminRole(
                    context,
                    role.copy(loginId = loginId, phone = phone, loginPasswordHash = hashToCache, loginEnabled = enabled),
                    orgName,
                    apkDownloadUrl
                )
            }
        }
    val deleteRoleAndCache: (String) -> Unit = { id ->
        vm.deleteAccessRole(id)
        LoginDirectoryCache.removeEntry(context, id, isAdminPortal = true)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val screenBody: @Composable (Modifier) -> Unit = { mod ->
            Box(modifier = mod.fillMaxSize().background(CanvasSteel)) {
                when (currentScreen) {
                    ShellScreen.HOME -> HomeDashboardScreen(
                        orgName = orgName,
                        userDisplayName = userDisplayName,
                        useCloud = useCloud,
                        appMode = appMode,
                        activeRole = activeRole,
                        branches = branches,
                        attendance = fAttendance,
                        regularizations = fRegularizations,
                        leaveRequests = fLeaveRequests,
                        patrolLogs = fPatrolLogs,
                        siteVisits = fSiteVisits,
                        tankers = fTankers,
                        gatePasses = fPasses,
                        onboardingRecords = fOnboarding,
                        complaintTickets = fTickets,
                        payslips = fPayslips,
                        panicAlerts = panicAlerts,
                        deviceSessions = deviceSessions,
                        isCredentialSession = isCredentialSession,
                        isSeeding = isSeeding,
                        onSeedStarter = vm::seedStarterSetup,
                        onNavigate = navigateTarget,
                        onTriggerPanic = { showPanicDialog = true },
                        onOpenRoleSwitcher = { if (canSwitchRole) showRoleSheet = true },
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.ATTENDANCE -> AttendanceScreen(
                        initialTab = attendanceInitialTab,
                        activeRole = activeRole,
                        branches = branches,
                        employees = fEmployees,
                        shifts = shifts,
                        logs = fAttendance,
                        regularizations = fRegularizations,
                        leaveRequests = fLeaveRequests,
                        approverManagers = approverManagers,
                        onPunchIn = vm::punchIn,
                        onPunchOut = vm::punchOut,
                        onDeleteAttendance = vm::deleteAttendance,
                        onAddShift = vm::addShift,
                        onDeleteShift = vm::deleteShift,
                        onSubmitRegularization = vm::submitRegularization,
                        onDeleteRegularization = vm::deleteRegularization,
                        onSubmitLeave = vm::submitLeaveRequest,
                        onDeleteLeave = vm::deleteLeaveRequest,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.PATROL -> PatrolScreen(
                        activeRole = activeRole,
                        branches = branches,
                        areas = fPatrolAreas,
                        logs = fPatrolLogs,
                        onAddArea = vm::addPatrolArea,
                        onDeleteArea = vm::deletePatrolArea,
                        onLogCheckIn = vm::logPatrolCheckIn,
                        onDeleteLog = vm::deletePatrolLog,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.SITE_VISITS -> SiteVisitScreen(
                        activeRole = activeRole,
                        branches = branches,
                        checklists = fChecklists,
                        visits = fSiteVisits,
                        onStartVisit = vm::startSiteVisit,
                        onCompleteVisit = vm::completeSiteVisit,
                        onDeleteVisit = vm::deleteSiteVisit,
                        onAddChecklistItem = vm::addVisitChecklistItem,
                        onDeleteChecklistItem = vm::deleteVisitChecklistItem,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.APPROVALS -> ApprovalsScreen(
                        activeRole = activeRole,
                        approverName = userDisplayName,
                        gatePasses = fPasses,
                        onboardingRecords = fOnboarding,
                        siteVisits = fSiteVisits,
                        regularizations = fRegularizations,
                        leaveRequests = fLeaveRequests,
                        onApproveGatePass = vm::updateGatePassStatus,
                        onApproveOnboarding = vm::updateOnboardingStatus,
                        onApproveSiteVisit = vm::updateSiteVisitApproval,
                        onApproveRegularization = vm::updateRegularizationStatus,
                        onApproveLeave = vm::updateLeaveStatus
                    )
                    ShellScreen.WATER -> WaterScreen(
                        activeRole = activeRole,
                        branches = branches,
                        tankers = fTankers,
                        waterLogs = fWaterLogs,
                        schedules = fSchedules,
                        onAddTanker = vm::addTankerLog,
                        onTankerTimeOut = vm::markTankerTimeOut,
                        onDeleteTanker = vm::deleteTanker,
                        onAddWaterLog = vm::addWaterMotorLog,
                        onStopMotor = vm::stopMotor,
                        onDeleteWaterLog = vm::deleteWaterLog,
                        onAddSchedule = vm::addWaterSchedule,
                        onToggleSchedule = vm::toggleWaterSchedule,
                        onDeleteSchedule = vm::deleteWaterSchedule,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.GATE -> GatePassScreen(
                        orgName = orgName,
                        activeRole = activeRole,
                        branches = branches,
                        passes = fPasses,
                        onCreatePass = { gp, sendWa ->
                            vm.createGatePass(gp) { created ->
                                if (sendWa) ExternalActions.sendGatePassViaWhatsApp(context, created, orgName)
                            }
                        },
                        onUpdateStatus = { id, status -> vm.updateGatePassStatus(id, status) },
                        onCheckOut = vm::checkOutGatePass,
                        onDelete = vm::deleteGatePass,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.VEHICLES -> VehicleVerifyScreen(
                        activeRole = activeRole,
                        branches = branches,
                        vehicles = fVehicles,
                        onAddVehicle = vm::addVehicle,
                        onDeleteVehicle = vm::deleteVehicle,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.ONBOARDING -> OnboardingScreen(
                        orgName = orgName,
                        emergencyPhone = emergencyPhone,
                        apkDownloadUrl = apkDownloadUrl,
                        activeRole = activeRole,
                        branches = branches,
                        employees = employees,
                        records = fOnboarding,
                        onSubmit = vm::saveOnboarding,
                        onUpdateStatus = vm::updateOnboardingStatus,
                        onCreateEmployee = createEmployeeAndCache,
                        onUpdateEmployeeCredentials = updateEmployeeCredsAndCache,
                        onDelete = vm::deleteOnboarding,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.FEEDBACK_CHAT -> FeedbackChatScreen(
                        activeRole = activeRole,
                        userDisplayName = userDisplayName,
                        branches = branches,
                        employees = fEmployees,
                        feedbackList = fFeedback,
                        chatMessages = fChat,
                        onAddFeedback = vm::addClientFeedback,
                        onDeleteFeedback = vm::deleteClientFeedback,
                        onSendMessage = vm::sendChatMessage,
                        onDeleteMessage = vm::deleteChatMessage,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.TICKETS -> TicketsScreen(
                        activeRole = activeRole,
                        userDisplayName = userDisplayName,
                        branches = branches,
                        tickets = fTickets,
                        onCreateTicket = vm::createComplaintTicket,
                        onAddReply = vm::addTicketReply,
                        onDeleteTicket = vm::deleteComplaintTicket,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.PAYROLL -> PayrollScreen(
                        orgName = orgName,
                        activeRole = activeRole,
                        userDisplayName = userDisplayName,
                        branches = branches,
                        employees = fEmployees,
                        attendance = fAttendance,
                        onboarding = fOnboarding,
                        payslips = fPayslips,
                        onSavePayslip = vm::savePayslip,
                        onSavePayslipsBatch = vm::savePayslipsBatch,
                        onDeletePayslip = vm::deletePayslip,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.REPORTS -> ReportsScreen(
                        orgName = orgName,
                        branchLabel = effectiveBranchLabel,
                        activeRole = activeRole,
                        branches = branches,
                        departments = departments,
                        designations = designations,
                        employees = employees,
                        attendance = if (activeRole.isBranchRestricted) fAttendance else attendance,
                        patrolLogs = fPatrolLogs,
                        siteVisits = fSiteVisits,
                        tankers = fTankers,
                        waterLogs = fWaterLogs,
                        gatePasses = fPasses,
                        onboarding = fOnboarding,
                        payslips = fPayslips,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.EMPLOYEE_LOGINS -> EmployeeLoginsScreen(
                        orgName = orgName,
                        useCloud = useCloud,
                        apkDownloadUrl = apkDownloadUrl,
                        activeRole = activeRole,
                        branches = branches,
                        departments = departments,
                        designations = designations,
                        employees = fEmployees,
                        deviceSessions = deviceSessions,
                        isCredentialSession = isCredentialSession,
                        onSaveApkUrl = vm::saveApkDownloadUrl,
                        onSyncToCloud = { vm.syncLoginDirectoryToCloud(manual = true) },
                        onCreateEmployee = createEmployeeAndCache,
                        onUpdateCredentials = updateEmployeeCredsAndCache,
                        onDeleteDeviceSession = vm::deleteDeviceSession,
                        onSwitchToEmployeeLogin = onSwitchToEmployeeLogin,
                        onShowMessage = vm::showMessage
                    )
                    ShellScreen.ADMIN_BRANCHES -> AdminBranchesScreen(
                        initialTab = adminInitialTab,
                        activeRole = activeRole,
                        settings = settings,
                        departments = departments,
                        designations = designations,
                        branches = branches,
                        roles = accessRoles,
                        employees = fEmployees,
                        panicAlerts = panicAlerts,
                        useCloud = useCloud,
                        isCredentialSession = isCredentialSession,
                        ownerEmail = ownerEmail,
                        connectedDeviceCount = deviceSessions.count { it.sessionActive },
                        onDutyDeviceCount = deviceSessions.count { it.sessionActive && it.onDuty },
                        onOpenEmployeeLogins = { currentScreen = ShellScreen.EMPLOYEE_LOGINS },
                        onSaveSettings = vm::saveOrgSettings,
                        onAddDepartment = vm::addDepartment,
                        onDeleteDepartment = vm::deleteDepartment,
                        onAddDesignation = vm::addDesignation,
                        onDeleteDesignation = vm::deleteDesignation,
                        onAddBranch = vm::addBranch,
                        onDeleteBranch = vm::deleteBranch,
                        onAddRole = addRoleAndCache,
                        onUpdateRolePerm = vm::updateAccessRolePermission,
                        onUpdateRoleCredentials = updateRoleCredsByIdAndCache,
                        onDeleteRole = deleteRoleAndCache,
                        onAddEmployee = createEmployeeAndCache,
                        onUpdateEmployeeCredentials = updateEmployeeCredsByIdAndCache,
                        onDeleteEmployee = deleteEmployeeAndCache,
                        onShowMessage = vm::showMessage
                    )
                }
            }
        }

        Scaffold(
            containerColor = CanvasSteel,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceWhite),
                    navigationIcon = {
                        if (currentScreen != ShellScreen.HOME) {
                            IconButton(onClick = { currentScreen = ShellScreen.HOME }) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = SlateNavy900)
                            }
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (currentScreen == ShellScreen.HOME) {
                                BrandLogoBadge(
                                    modifier = Modifier.size(width = 42.dp, height = 36.dp),
                                    cornerRadius = 8.dp,
                                    innerPadding = 2.dp
                                )
                            }
                            Column {
                                Text(
                                    if (currentScreen == ShellScreen.HOME) orgName else currentScreen.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = SlateNavy900,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box {
                                    Text(
                                        effectiveBranchLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SapphirePrimary,
                                        modifier = Modifier.clickable(enabled = !activeRole.isBranchRestricted && branches.isNotEmpty()) {
                                            showBranchMenu = true
                                        }
                                    )
                                    DropdownMenu(expanded = showBranchMenu, onDismissRequest = { showBranchMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text("All Branches") },
                                            onClick = { vm.selectBranchFilter(""); showBranchMenu = false }
                                        )
                                        branches.forEach { b ->
                                            DropdownMenuItem(
                                                text = { Text(b.name) },
                                                onClick = { vm.selectBranchFilter(b.id); showBranchMenu = false }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        if (canSwitchRole) {
                            IconButton(onClick = { showRoleSheet = true }) {
                                Icon(Icons.Outlined.SwapHoriz, contentDescription = stringResource(R.string.cd_switch_role), tint = SapphirePrimary)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonAlert,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showPanicDialog = true }
                                .testTag("topbar_panic_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = stringResource(R.string.cd_panic_button), tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("SOS", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            }
                        }
                        IconButton(onClick = {
                            if (isCredentialSession && credentialIdentity != null && useCloud && presenceSessionId.isNotBlank()) {
                                vm.reportDevicePresence(
                                    EmployeeDeviceSession(
                                        id = presenceSessionId,
                                        entityId = presenceSessionId,
                                        loginId = credentialIdentity.loginId,
                                        displayName = credentialIdentity.displayName,
                                        role = credentialIdentity.role,
                                        branchId = credentialIdentity.branchId,
                                        branchName = credentialIdentity.branchName.ifBlank { effectiveBranchLabel },
                                        deviceModel = deviceModelLabel,
                                        onDuty = isUserOnDuty,
                                        sessionActive = false,
                                        lastAction = "Signed out",
                                        lastSeenMs = System.currentTimeMillis()
                                    )
                                )
                                onExitOffline()
                            } else if (isCredentialSession) {
                                onExitOffline()
                            } else if (useCloud) {
                                performSignOut(credentialManager, scope)
                            } else {
                                onExitOffline()
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = stringResource(R.string.cd_sign_out), tint = SlateMuted)
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = SurfaceWhite, tonalElevation = 1.dp) {
                        primaryNav.forEach { dest ->
                            val selected = currentScreen == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentScreen = dest },
                                icon = {
                                    Icon(
                                        (if (selected) dest.selectedIcon else dest.unselectedIcon) ?: Icons.Outlined.Dashboard,
                                        contentDescription = dest.title
                                    )
                                },
                                label = { Text(dest.title, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SapphirePrimary,
                                    selectedTextColor = SapphirePrimary,
                                    indicatorColor = SapphireSoft,
                                    unselectedIconColor = SlateMuted,
                                    unselectedTextColor = SlateMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (useRail) {
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    NavigationRail(
                        containerColor = SurfaceWhite,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        primaryNav.forEach { dest ->
                            val selected = currentScreen == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentScreen = dest },
                                icon = {
                                    Icon(
                                        (if (selected) dest.selectedIcon else dest.unselectedIcon) ?: Icons.Outlined.Dashboard,
                                        contentDescription = dest.title
                                    )
                                },
                                label = { Text(dest.title) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                    screenBody(Modifier.weight(1f))
                }
            } else {
                screenBody(Modifier.padding(innerPadding))
            }
        }
    }

    if (showPanicDialog) {
        PanicAlarmDialog(
            emergencyPhone = emergencyPhone,
            emergencyLabel = emergencyLabel,
            branchName = effectiveBranchLabel,
            onConfirmAlert = { note -> vm.triggerPanicAlert(userDisplayName, note) },
            onDismiss = { showPanicDialog = false }
        )
    }

    if (showRoleSheet) {
        RoleAndModeSheet(
            appMode = appMode,
            activeRole = activeRole,
            configuredRoles = accessRoles,
            onSelectMode = vm::setAppMode,
            onSelectRole = vm::setActiveRole,
            onDismiss = { showRoleSheet = false }
        )
    }
}
