package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ActiveSessionRole
import com.example.data.Branch
import com.example.data.Department
import com.example.data.Designation
import com.example.data.Employee
import com.example.data.EmployeeDeviceSession
import com.example.data.UserRole
import com.example.ui.components.CredentialEditorDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.SurfaceWhite
import com.example.R
import com.example.util.CachedLoginIdentity
import com.example.util.CredentialManagerUtil
import com.example.util.ExternalActions
import com.example.util.LoginDirectoryCache
import kotlinx.coroutines.launch

private data class IssuedCredentialBanner(
    val fullName: String,
    val employeeId: String,
    val phone: String,
    val branchName: String,
    val designation: String,
    val oneTimePassword: String,
    val apkUrl: String = ""
)

private enum class LoginFilter(val label: String) {
    ALL("All"), READY("Login Ready"), NEED_PASSWORD("Need Password"), DISABLED("Disabled")
}

@Composable
fun EmployeeLoginsScreen(
    orgName: String,
    useCloud: Boolean,
    apkDownloadUrl: String,
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    departments: List<Department>,
    designations: List<Designation>,
    employees: List<Employee>,
    deviceSessions: List<EmployeeDeviceSession> = emptyList(),
    isCredentialSession: Boolean = false,
    onSaveApkUrl: (String) -> Unit,
    onSyncToCloud: () -> Unit = {},
    onCreateEmployee: (Employee, String?) -> Unit,
    onUpdateCredentials: (Employee, String, String, String?, Boolean, String?) -> Unit,
    onDeleteDeviceSession: (String) -> Unit = {},
    onSwitchToEmployeeLogin: (CachedLoginIdentity) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(LoginFilter.ALL) }
    var apkLinkInput by remember(apkDownloadUrl) { mutableStateOf(apkDownloadUrl) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var showTestDialog by remember { mutableStateOf(false) }
    var testPrefillId by remember { mutableStateOf("") }
    // Strictly in-memory one-time banner so newly issued password can be resent or tested immediately.
    var lastIssued by remember { mutableStateOf<IssuedCredentialBanner?>(null) }

    val readyCount = remember(employees, useCloud) {
        employees.count {
            it.loginPasswordHash.isNotBlank() && it.loginEnabled && it.active &&
                (!useCloud || it.activeSessionKey.length == 64)
        }
    }
    val needPwdCount = remember(employees, useCloud) {
        employees.count {
            it.loginPasswordHash.isBlank() || (useCloud && it.activeSessionKey.length != 64)
        }
    }
    val activeSessions = remember(deviceSessions) {
        deviceSessions.filter { it.sessionActive }.sortedByDescending { it.lastSeenMs }
    }
    val showDeviceMonitor = !isCredentialSession || activeRole.role == UserRole.SUPER_ADMIN
    val canDeleteSessions = !isCredentialSession && activeRole.role == UserRole.SUPER_ADMIN
    val canManageLogins = !isCredentialSession && activeRole.canAddOrEdit

    val filteredEmployees = remember(employees, searchQuery, activeFilter, useCloud) {
        val q = searchQuery.trim()
        employees.filter { emp ->
            val matchesFilter = when (activeFilter) {
                LoginFilter.ALL -> true
                LoginFilter.READY -> emp.loginPasswordHash.isNotBlank() && emp.loginEnabled && emp.active &&
                    (!useCloud || emp.activeSessionKey.length == 64)
                LoginFilter.NEED_PASSWORD -> emp.loginPasswordHash.isBlank() || (useCloud && emp.activeSessionKey.length != 64)
                LoginFilter.DISABLED -> !emp.loginEnabled || !emp.active
            }
            val matchesSearch = q.isEmpty() ||
                emp.fullName.contains(q, ignoreCase = true) ||
                emp.employeeCode.contains(q, ignoreCase = true) ||
                emp.phone.contains(q, ignoreCase = true) ||
                emp.branchName.contains(q, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // KPI Summary Strip
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LoginStatBox("Live Phones", activeSessions.size.toString(), EmeraldSuccess, EmeraldSoft, Modifier.weight(1f))
                LoginStatBox("Cloud Ready", readyCount.toString(), SapphirePrimary, SapphireSoft, Modifier.weight(1f))
                LoginStatBox("Need Sync", needPwdCount.toString(), AmberWarning, AmberSoft, Modifier.weight(1f))
            }
        }

        // Live Connected Devices Monitor (Owner / Super Admin)
        if (showDeviceMonitor) {
            item {
                ErpCard(
                    containerColor = SurfaceWhite,
                    borderColor = if (activeSessions.isNotEmpty()) EmeraldSuccess.copy(alpha = 0.35f) else BorderHairline
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(CircleShape).background(EmeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Devices, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Live Active Devices (${activeSessions.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = SlateNavy900
                            )
                            Text(
                                "${activeSessions.count { it.onDuty }} currently On Duty across employee phones",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                    }
                    if (activeSessions.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "No employee phones logged in yet. Share the APK & ID/Password on WhatsApp to monitor all staff live here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val now = System.currentTimeMillis()
                            activeSessions.take(25).forEach { sess ->
                                val ageMs = (now - sess.lastSeenMs).coerceAtLeast(0L)
                                val dotColor = when {
                                    ageMs < 10 * 60_000L -> EmeraldSuccess
                                    ageMs < 24 * 3_600_000L -> AmberWarning
                                    else -> SlateMuted
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, BorderHairline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(dotColor))
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    sess.displayName.ifBlank { sess.loginId },
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = SlateNavy900,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (sess.onDuty) {
                                                    StatusPill("On Duty", EmeraldSuccess, EmeraldSoft)
                                                }
                                            }
                                            Text(
                                                "${sess.loginId} · ${sess.branchName.ifBlank { "All Branches" }}",
                                                style = MonoCodeStyle,
                                                color = SapphirePrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = SlateMuted, modifier = Modifier.size(12.dp))
                                                Text(
                                                    "${sess.deviceModel.ifBlank { "Android Phone" }} · ${sess.lastAction.ifBlank { "Active" }} · ${formatRelativeAgo(ageMs)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SlateMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (canDeleteSessions) {
                                            IconButton(onClick = { onDeleteDeviceSession(sess.id) }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove device session", tint = CrimsonAlert, modifier = Modifier.size(18.dp))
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

        // APK Download Link & Cloud Login Sync Status Card
        item {
            ErpCard(
                containerColor = if (useCloud) SapphireSoft else AmberSoft,
                borderColor = (if (useCloud) SapphirePrimary else AmberWarning).copy(alpha = 0.25f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        if (useCloud) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = if (useCloud) EmeraldSuccess else AmberWarning,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        if (useCloud) {
                            "Live Multi-Device Sync On: ${activeSessions.size} phone${if (activeSessions.size == 1) "" else "s"} connected to your organization."
                        } else {
                            "Offline Mode: logins work on this phone only — sign in with Google Cloud for other phones."
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SlateNavy900
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = apkLinkInput,
                    onValueChange = { apkLinkInput = it },
                    label = { Text("APK Download Link (sent in WhatsApp)") },
                    placeholder = { Text("https://.../ShiftGuard-ERP.apk") },
                    leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().testTag("employee_logins_apk_link_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val raw = apkLinkInput.trim()
                            val safe = ExternalActions.sanitizeWebUrl(raw)
                            if (raw.isNotEmpty() && safe.isEmpty()) {
                                onShowMessage("Enter a valid https:// APK download link.")
                            } else {
                                onSaveApkUrl(safe)
                                apkLinkInput = safe
                                LoginDirectoryCache.saveApkDownloadUrl(context, safe)
                            }
                        },
                        enabled = canManageLogins,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("save_apk_link_button")
                    ) {
                        Text("Save Link", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            ExternalActions.shareInstalledApk(context)
                                .onFailure { onShowMessage("APK file share unavailable: ${it.localizedMessage}") }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.1f).height(48.dp).testTag("employee_logins_share_apk_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share APK File", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share APK", maxLines = 1)
                    }
                }
                if (useCloud && canManageLogins) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onSyncToCloud,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sync_logins_cloud_button")
                    ) {
                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sync All Logins to Cloud Now", maxLines = 1)
                    }
                }
                if (isCredentialSession) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Live Monitor View: sign in with the Owner Google account to create or reset login IDs.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
            }
        }

        // Primary Actions: Create Employee Login & Test Employee Login
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canManageLogins) {
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                        modifier = Modifier.weight(1.25f).height(48.dp).testTag("create_employee_login_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Login", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = {
                        testPrefillId = lastIssued?.employeeId ?: employees.firstOrNull { it.loginPasswordHash.isNotBlank() }?.employeeCode.orEmpty()
                        showTestDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("test_employee_login_button")
                ) {
                    Icon(Icons.Outlined.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test Login", maxLines = 1)
                }
            }
        }

        // One-time banner after creating / resetting credentials (held in RAM only)
        lastIssued?.let { issued ->
            val effectiveBannerApk = issued.apkUrl.ifBlank { apkDownloadUrl }
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldSoft,
                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(20.dp))
                                Text("Login Ready for ${issued.fullName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = SlateNavy900)
                            }
                            IconButton(onClick = { lastIssued = null }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = SlateMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = SurfaceWhite, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Employee ID: ${issued.employeeId}", style = MonoCodeStyle, color = SlateNavy900)
                                Text("Password: ${issued.oneTimePassword}", style = MonoCodeStyle, color = SapphirePrimary)
                                Text(
                                    if (effectiveBannerApk.isNotBlank()) "APK Link included: $effectiveBannerApk"
                                    else "No APK link saved yet — tap Share APK below or paste a link above.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (effectiveBannerApk.isNotBlank()) EmeraldSuccess else SlateMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    ExternalActions.sendEmployeeCredentialsViaWhatsApp(
                                        context = context,
                                        orgName = orgName,
                                        employeeName = issued.fullName,
                                        employeeId = issued.employeeId,
                                        rawPassword = issued.oneTimePassword,
                                        phone = issued.phone,
                                        branchName = issued.branchName,
                                        designation = issued.designation,
                                        apkDownloadUrl = effectiveBannerApk
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1.2f).height(48.dp).testTag("banner_resend_wa_button")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Send on WA", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    ExternalActions.shareInstalledApk(context)
                                        .onFailure { onShowMessage("APK file share unavailable: ${it.localizedMessage}") }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("banner_share_apk_button")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share APK", maxLines = 1)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    val copyText = buildString {
                                        appendLine("$orgName — Employee Login")
                                        appendLine("Employee ID: ${issued.employeeId}")
                                        appendLine("Password: ${issued.oneTimePassword}")
                                        if (effectiveBannerApk.isNotBlank()) appendLine("Download APK: $effectiveBannerApk")
                                        appendLine("Open app -> Employee tab -> Enter ID & Password.")
                                    }
                                    ExternalActions.copyToClipboard(context, "Employee Login", copyText)
                                    onShowMessage("Login details copied to clipboard.")
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("banner_copy_creds_button")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    testPrefillId = issued.employeeId
                                    showTestDialog = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("banner_test_login_button")
                            ) {
                                Text("Try Login", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Search & Filter
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search name, Employee ID, or phone") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("employee_login_search_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LoginFilter.entries) { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        }

        if (filteredEmployees.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.Key,
                    title = if (employees.isEmpty()) "No employee logins yet" else "No matching employees",
                    body = "Tap Create Login above to auto-generate an Employee ID & Password and send it straight to their WhatsApp."
                )
            }
        } else {
            items(filteredEmployees, key = { it.id.ifBlank { it.employeeCode } }) { emp ->
                val hasPassword = emp.loginPasswordHash.isNotBlank()
                val isEnabled = emp.loginEnabled && emp.active
                val needsResaveForSync = useCloud && hasPassword && isEnabled && emp.activeSessionKey.length != 64
                val statusLabel = when {
                    !hasPassword -> "Need Password"
                    !isEnabled -> "Disabled"
                    needsResaveForSync -> "Re-save Pwd to Sync"
                    emp.activeSessionKey.length == 64 -> "Multi-Device Ready"
                    else -> "Login Ready"
                }
                val statusColor = when {
                    !hasPassword || needsResaveForSync -> AmberWarning
                    isEnabled -> EmeraldSuccess
                    else -> CrimsonAlert
                }
                val statusBg = when {
                    !hasPassword || needsResaveForSync -> AmberSoft
                    isEnabled -> EmeraldSoft
                    else -> CrimsonSoft
                }

                ErpCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(CircleShape).background(SapphireSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                emp.fullName.firstOrNull()?.uppercaseChar()?.toString() ?: "E",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SapphirePrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(emp.fullName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = SlateNavy900, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${emp.designation.ifBlank { "Staff" }} · ${emp.branchName.ifBlank { "Main Site" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "ID: ${emp.employeeCode.ifBlank { "Not set" }}  •  ${emp.phone.ifBlank { "No phone" }}",
                                style = MonoCodeStyle,
                                color = SlateNavy900,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(statusLabel, statusColor, statusBg)
                    }

                    if (canManageLogins) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { editingEmployee = emp },
                                colors = ButtonDefaults.buttonColors(containerColor = if (hasPassword) SapphirePrimary else EmeraldSuccess),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("edit_emp_login_${emp.employeeCode}")
                            ) {
                                Icon(
                                    if (hasPassword) Icons.Outlined.Key else Icons.AutoMirrored.Outlined.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (hasPassword) "Reset / Send WA" else "Create Pwd & WA", maxLines = 1)
                            }
                            if (emp.phone.isNotBlank()) {
                                IconButton(onClick = { ExternalActions.dialPhone(context, emp.phone) }) {
                                    Icon(Icons.Outlined.Call, contentDescription = "Call ${emp.fullName}", tint = SapphirePrimary)
                                }
                            }
                            if (hasPassword) {
                                Switch(
                                    checked = emp.loginEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateCredentials(emp, emp.employeeCode, emp.phone, null, enabled, null)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateEmployeeLoginDialog(
            branches = branches,
            departments = departments,
            designations = designations,
            sequenceHint = employees.size + 1,
            initialApkUrl = apkDownloadUrl,
            onDismiss = { showCreateDialog = false },
            onSave = { emp, rawPassword, safeApkUrl, sendWa ->
                showCreateDialog = false
                if (safeApkUrl != apkDownloadUrl && safeApkUrl.isNotBlank()) {
                    onSaveApkUrl(safeApkUrl)
                    LoginDirectoryCache.saveApkDownloadUrl(context, safeApkUrl)
                }
                val finalApk = safeApkUrl.ifBlank { apkDownloadUrl }
                onCreateEmployee(emp, rawPassword)
                lastIssued = IssuedCredentialBanner(
                    fullName = emp.fullName,
                    employeeId = emp.employeeCode,
                    phone = emp.phone,
                    branchName = emp.branchName,
                    designation = emp.designation,
                    oneTimePassword = rawPassword,
                    apkUrl = finalApk
                )
                if (sendWa) {
                    ExternalActions.sendEmployeeCredentialsViaWhatsApp(
                        context = context,
                        orgName = orgName,
                        employeeName = emp.fullName,
                        employeeId = emp.employeeCode,
                        rawPassword = rawPassword,
                        phone = emp.phone,
                        branchName = emp.branchName,
                        designation = emp.designation,
                        apkDownloadUrl = finalApk
                    )
                } else {
                    onShowMessage("Employee Login created: ${emp.employeeCode}")
                }
            }
        )
    }

    editingEmployee?.let { emp ->
        CredentialEditorDialog(
            title = "Employee Login & WhatsApp",
            idLabel = "Employee ID",
            displayName = emp.fullName,
            subtitle = "${emp.designation.ifBlank { "Staff" }} · ${emp.branchName.ifBlank { "Main Site" }}",
            initialLoginId = emp.employeeCode,
            initialPhone = emp.phone,
            initialEnabled = emp.loginEnabled,
            hasExistingPassword = emp.loginPasswordHash.isNotBlank(),
            initialApkUrl = apkDownloadUrl,
            onGenerateId = { CredentialManagerUtil.generateEmployeeId(emp.fullName, employees.size + 1) },
            onDismiss = { editingEmployee = null },
            onSave = { newId, newPhone, rawPwd, pwdHash, enabled, sendWa, updatedApkUrl ->
                editingEmployee = null
                if (updatedApkUrl != apkDownloadUrl && updatedApkUrl.isNotBlank()) {
                    onSaveApkUrl(updatedApkUrl)
                    LoginDirectoryCache.saveApkDownloadUrl(context, updatedApkUrl)
                }
                val finalApk = updatedApkUrl.ifBlank { apkDownloadUrl }
                onUpdateCredentials(emp, newId, newPhone, pwdHash, enabled, rawPwd)
                if (!rawPwd.isNullOrBlank()) {
                    lastIssued = IssuedCredentialBanner(
                        fullName = emp.fullName,
                        employeeId = newId,
                        phone = newPhone,
                        branchName = emp.branchName,
                        designation = emp.designation,
                        oneTimePassword = rawPwd,
                        apkUrl = finalApk
                    )
                }
                if (sendWa && !rawPwd.isNullOrBlank()) {
                    ExternalActions.sendEmployeeCredentialsViaWhatsApp(
                        context = context,
                        orgName = orgName,
                        employeeName = emp.fullName,
                        employeeId = newId,
                        rawPassword = rawPwd,
                        phone = newPhone,
                        branchName = emp.branchName,
                        designation = emp.designation,
                        apkDownloadUrl = finalApk
                    )
                }
            }
        )
    }

    if (showTestDialog) {
        TestEmployeeLoginDialog(
            initialEmployeeId = testPrefillId,
            useCloud = useCloud,
            onDismiss = { showTestDialog = false },
            onVerified = { identity ->
                showTestDialog = false
                onSwitchToEmployeeLogin(identity)
            }
        )
    }
}

@Composable
private fun LoginStatBox(label: String, value: String, tint: Color, bg: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(14.dp), color = bg, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = tint)
            Text(label, style = MaterialTheme.typography.labelSmall, color = SlateNavy900, maxLines = 1)
        }
    }
}

private fun formatRelativeAgo(ageMs: Long): String {
    val mins = ageMs / 60_000L
    return when {
        mins < 1L -> "Just now"
        mins < 60L -> "${mins}m ago"
        mins < 1440L -> "${mins / 60L}h ago"
        else -> "${mins / 1440L}d ago"
    }
}

@Composable
private fun CreateEmployeeLoginDialog(
    branches: List<Branch>,
    departments: List<Department>,
    designations: List<Designation>,
    sequenceHint: Int,
    initialApkUrl: String,
    onDismiss: () -> Unit,
    onSave: (Employee, String, String, Boolean) -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var selectedBranch by remember(branches) { mutableStateOf(branches.firstOrNull()) }
    var selectedDept by remember(departments) { mutableStateOf(departments.firstOrNull()?.name.orEmpty()) }
    var selectedDesig by remember(designations) { mutableStateOf(designations.firstOrNull()?.name.orEmpty()) }
    var employeeId by remember { mutableStateOf(CredentialManagerUtil.generateEmployeeId("EMP", sequenceHint)) }
    var password by remember { mutableStateOf(CredentialManagerUtil.generateStrongPassword(8)) }
    var apkUrl by remember { mutableStateOf(initialApkUrl) }
    var showPassword by remember { mutableStateOf(true) }
    var loginEnabled by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Badge, contentDescription = null, tint = SapphirePrimary)
                Text("Create Employee Login", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        if (employeeId.startsWith("EMP-EM")) {
                            employeeId = CredentialManagerUtil.generateEmployeeId(it, sequenceHint)
                        }
                    },
                    label = { Text("Employee Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_emp_login_name")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number (WhatsApp) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().testTag("new_emp_login_phone")
                )
                if (branches.isNotEmpty()) {
                    PickerDropdownField("Branch", selectedBranch?.name ?: "Select Branch", branches, { it.name }, { selectedBranch = it })
                }
                if (departments.isNotEmpty()) {
                    PickerDropdownField("Department", selectedDept.ifBlank { "Select Dept" }, departments.map { it.name }, { it }, { selectedDept = it })
                }
                if (designations.isNotEmpty()) {
                    PickerDropdownField("Designation", selectedDesig.ifBlank { "Select Role" }, designations.map { it.name }, { it }, { selectedDesig = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = employeeId,
                        onValueChange = { employeeId = it.trim().uppercase() },
                        label = { Text("Employee ID *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("new_emp_login_id")
                    )
                    OutlinedButton(
                        onClick = { employeeId = CredentialManagerUtil.generateEmployeeId(fullName.ifBlank { "EM" }, sequenceHint) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Outlined.Autorenew, contentDescription = "Auto-generate Employee ID", modifier = Modifier.size(18.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password *") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("new_emp_login_password")
                    )
                    OutlinedButton(
                        onClick = {
                            password = CredentialManagerUtil.generateStrongPassword(8)
                            showPassword = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Outlined.Autorenew, contentDescription = "Auto-generate Password", modifier = Modifier.size(18.dp))
                    }
                }
                OutlinedTextField(
                    value = apkUrl,
                    onValueChange = { apkUrl = it },
                    label = { Text("APK Download Link (optional)") },
                    placeholder = { Text("https://.../ShiftGuard-ERP.apk") },
                    leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().testTag("new_emp_login_apk_url")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Allow Login Immediately", style = MaterialTheme.typography.bodyMedium, color = SlateNavy900)
                    Switch(checked = loginEnabled, onCheckedChange = { loginEnabled = it })
                }
                if (error.isNotBlank()) {
                    Text(error, style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
                }
                Button(
                    onClick = {
                        val cleanName = fullName.trim()
                        val cleanPhone = phone.trim()
                        val cleanId = employeeId.trim().uppercase()
                        val cleanPwd = password.trim()
                        val rawApk = apkUrl.trim()
                        val safeApk = ExternalActions.sanitizeWebUrl(rawApk)
                        when {
                            cleanName.isEmpty() -> error = "Enter employee name."
                            cleanPhone.isEmpty() -> error = "Enter mobile number for WhatsApp."
                            cleanId.isEmpty() -> error = "Employee ID is required."
                            cleanPwd.length < 6 -> error = "Password must be at least 6 characters."
                            rawApk.isNotEmpty() && safeApk.isEmpty() -> error = "Enter a valid https:// APK download link."
                            else -> {
                                error = ""
                                onSave(
                                    Employee(
                                        employeeCode = cleanId,
                                        fullName = cleanName,
                                        departmentName = selectedDept,
                                        designation = selectedDesig.ifBlank { "Staff" },
                                        phone = cleanPhone,
                                        branchId = selectedBranch?.id.orEmpty(),
                                        branchName = selectedBranch?.name ?: "Main Site",
                                        shiftName = "General",
                                        active = true,
                                        loginPasswordHash = CredentialManagerUtil.hashPassword(cleanPwd),
                                        loginEnabled = loginEnabled,
                                        passwordUpdatedAtMs = System.currentTimeMillis()
                                    ),
                                    cleanPwd,
                                    safeApk,
                                    true
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_emp_save_send_wa_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save & Send on WhatsApp")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = fullName.trim()
                    val cleanId = employeeId.trim().uppercase()
                    val cleanPwd = password.trim()
                    val rawApk = apkUrl.trim()
                    val safeApk = ExternalActions.sanitizeWebUrl(rawApk)
                    when {
                        cleanName.isEmpty() -> error = "Enter employee name."
                        cleanId.isEmpty() -> error = "Employee ID is required."
                        cleanPwd.length < 6 -> error = "Password must be at least 6 characters."
                        rawApk.isNotEmpty() && safeApk.isEmpty() -> error = "Enter a valid https:// APK download link."
                        else -> {
                            error = ""
                            onSave(
                                Employee(
                                    employeeCode = cleanId,
                                    fullName = cleanName,
                                    departmentName = selectedDept,
                                    designation = selectedDesig.ifBlank { "Staff" },
                                    phone = phone.trim(),
                                    branchId = selectedBranch?.id.orEmpty(),
                                    branchName = selectedBranch?.name ?: "Main Site",
                                    shiftName = "General",
                                    active = true,
                                    loginPasswordHash = CredentialManagerUtil.hashPassword(cleanPwd),
                                    loginEnabled = loginEnabled,
                                    passwordUpdatedAtMs = System.currentTimeMillis()
                                ),
                                cleanPwd,
                                safeApk,
                                false
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("create_emp_save_only_button")
            ) { Text("Save Only") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TestEmployeeLoginDialog(
    initialEmployeeId: String,
    useCloud: Boolean,
    onDismiss: () -> Unit,
    onVerified: (CachedLoginIdentity) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var idInput by remember { mutableStateOf(initialEmployeeId) }
    var pwdInput by remember { mutableStateOf("") }
    var showPwd by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Login, contentDescription = null, tint = SapphirePrimary)
                Text("Test Employee Login", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter the exact Employee ID & Password sent on WhatsApp to verify and sign in as that employee.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted
                )
                OutlinedTextField(
                    value = idInput,
                    onValueChange = { idInput = it.trim().uppercase() },
                    label = { Text("Employee ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("test_login_id_field")
                )
                OutlinedTextField(
                    value = pwdInput,
                    onValueChange = { pwdInput = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPwd = !showPwd }) {
                            Icon(
                                if (showPwd) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showPwd) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("test_login_pwd_field")
                )
                if (error.isNotBlank()) {
                    Text(error, style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !checking,
                onClick = {
                    if (!useCloud) {
                        LoginDirectoryCache.authenticate(context, idInput, pwdInput, isAdminPortal = false)
                            .onSuccess { identity ->
                                error = ""
                                onVerified(identity)
                            }
                            .onFailure { localErr ->
                                error = localErr.message ?: "Invalid Employee ID or Password."
                            }
                    } else {
                        checking = true
                        error = ""
                        scope.launch {
                            val dbId = context.getString(R.string.firestore_database_id)
                            LoginDirectoryCache.authenticateRemote(
                                context = context,
                                databaseId = dbId,
                                loginId = idInput,
                                rawPassword = pwdInput,
                                isAdminPortal = false
                            ).onSuccess { identity ->
                                checking = false
                                error = ""
                                onVerified(identity)
                            }.onFailure { remoteErr ->
                                checking = false
                                error = remoteErr.message ?: "Invalid Employee ID or Password."
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("test_login_verify_button")
            ) {
                if (checking) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text(if (checking) "Checking..." else "Verify & Login")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
