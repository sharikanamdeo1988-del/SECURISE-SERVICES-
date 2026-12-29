package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CorporateFare
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccessPermission
import com.example.data.AccessRole
import com.example.data.ActiveSessionRole
import com.example.data.Branch
import com.example.data.Department
import com.example.data.Designation
import com.example.data.Employee
import com.example.data.OrgSettings
import com.example.data.PanicAlert
import com.example.data.UserRole
import com.example.data.formatDateTime
import com.example.ui.components.CredentialEditorDialog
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
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.TealSoft
import com.example.ui.theme.TealWater
import com.example.util.CredentialManagerUtil
import com.example.util.ExternalActions
import com.example.util.LocationHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminBranchesScreen(
    initialTab: Int = 0,
    activeRole: ActiveSessionRole,
    settings: OrgSettings?,
    departments: List<Department>,
    designations: List<Designation>,
    branches: List<Branch>,
    roles: List<AccessRole>,
    employees: List<Employee>,
    panicAlerts: List<PanicAlert>,
    useCloud: Boolean = false,
    isCredentialSession: Boolean = false,
    ownerEmail: String = "",
    connectedDeviceCount: Int = 0,
    onDutyDeviceCount: Int = 0,
    onOpenEmployeeLogins: () -> Unit = {},
    onSaveSettings: (orgName: String, emergencyPhone: String, emergencyLabel: String, apkDownloadUrl: String) -> Unit,
    onAddDepartment: (Department) -> Unit,
    onDeleteDepartment: (String) -> Unit,
    onAddDesignation: (Designation) -> Unit,
    onDeleteDesignation: (String) -> Unit,
    onAddBranch: (Branch) -> Unit,
    onDeleteBranch: (String) -> Unit,
    onAddRole: (AccessRole, String?) -> Unit,
    onUpdateRolePerm: (String, AccessPermission) -> Unit,
    onUpdateRoleCredentials: (id: String, loginId: String, phone: String, passwordHash: String?, loginEnabled: Boolean, rawPassword: String?) -> Unit,
    onDeleteRole: (String) -> Unit,
    onAddEmployee: (Employee, String?) -> Unit,
    onUpdateEmployeeCredentials: (id: String, employeeCode: String, phone: String, passwordHash: String?, loginEnabled: Boolean, rawPassword: String?) -> Unit,
    onDeleteEmployee: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val currentOrgName = settings?.orgName?.ifBlank { "ShiftGuard ERP" } ?: "ShiftGuard ERP"
    val currentApkUrl = settings?.apkDownloadUrl.orEmpty()
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    val canOwnerSuperAdmin = !isCredentialSession && activeRole.role == UserRole.SUPER_ADMIN
    val canOwnerAddOrEdit = !isCredentialSession && activeRole.canAddOrEdit

    var showAddBranch by remember { mutableStateOf(false) }
    var showAddRole by remember { mutableStateOf(false) }
    var showAddEmp by remember { mutableStateOf(false) }
    var showAddDept by remember { mutableStateOf(false) }
    var showAddDesig by remember { mutableStateOf(false) }
    var editingEmpCred by remember { mutableStateOf<Employee?>(null) }
    var editingRoleCred by remember { mutableStateOf<AccessRole?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Branches") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Directory") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Depts & Roles") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Access & SOS") })
        }

        if (isCredentialSession) {
            Surface(
                color = SapphireSoft,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = SapphirePrimary, modifier = Modifier.size(18.dp))
                    Text(
                        "Connected live to the Admin Panel. Sign in with the Owner Google account to add/delete branches, staff, or login IDs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateNavy900
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Branches & Geofence Sites",
                        subtitle = "${branches.size} sites with live GPS coordinates & radius",
                        trailing = if (canOwnerSuperAdmin) {
                            {
                                OutlinedButton(
                                    onClick = { showAddBranch = true },
                                    modifier = Modifier.testTag("add_branch_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Branch")
                                }
                            }
                        } else null
                    )
                }
                if (branches.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Business,
                            title = "No branches yet",
                            body = "Add site branches with live GPS coordinates and attendance radius."
                        )
                    }
                } else {
                    items(branches, key = { it.id }) { b ->
                        val hasCoords = b.latitude != 0.0 || b.longitude != 0.0
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(b.code, SapphirePrimary, SapphireSoft)
                                        Text(b.name, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                    }
                                    Text("${b.address}, ${b.city}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    if (b.supervisorName.isNotBlank()) {
                                        Text("Supervisor: ${b.supervisorName} (${b.supervisorPhone})", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        StatusPill(
                                            text = if (hasCoords) "GPS ${LocationHelper.formatCoords(b.latitude, b.longitude)}" else "GPS not set",
                                            color = if (hasCoords) TealWater else SlateMuted,
                                            background = if (hasCoords) TealSoft else SapphireSoft
                                        )
                                        StatusPill(
                                            text = "Radius ${b.radiusMeters}m",
                                            color = EmeraldSuccess,
                                            background = EmeraldSoft
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    if (hasCoords) {
                                        IconButton(onClick = {
                                            LocationHelper.openInGoogleMaps(context, b.latitude, b.longitude, b.name)
                                        }) {
                                            Icon(Icons.Outlined.Map, contentDescription = "Open in Google Maps", tint = SapphirePrimary)
                                        }
                                    }
                                    if (b.supervisorPhone.isNotBlank()) {
                                        IconButton(onClick = { ExternalActions.dialPhone(context, b.supervisorPhone) }) {
                                            Icon(Icons.Outlined.Call, contentDescription = stringResource(R.string.cd_call_employee), tint = EmeraldSuccess)
                                        }
                                    }
                                    if (canOwnerSuperAdmin) {
                                        IconButton(onClick = { onDeleteBranch(b.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Branch Employee Directory",
                        subtitle = "Direct call option for assigned staff",
                        trailing = if (canOwnerAddOrEdit) {
                            {
                                OutlinedButton(
                                    onClick = { showAddEmp = true },
                                    modifier = Modifier.testTag("add_staff_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Staff")
                                }
                            }
                        } else null
                    )
                }
                if (employees.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Call,
                            title = "Directory is empty",
                            body = "Add employees here or approve pre-onboarding records to auto-list staff with direct calling."
                        )
                    }
                } else {
                    items(employees, key = { it.id }) { e ->
                        val meta = listOf(e.departmentName, e.designation, e.branchName)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        val hasCred = e.loginPasswordHash.isNotBlank()
                        val empNeedsSync = useCloud && hasCred && e.loginEnabled && e.active && e.activeSessionKey.length != 64
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(e.fullName, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                    Text(meta, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    Text(e.phone, style = MonoCodeStyle, color = SapphirePrimary)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        StatusPill(
                                            text = "ID: ${e.employeeCode.ifBlank { "Unset" }}",
                                            color = SapphirePrimary,
                                            background = SapphireSoft
                                        )
                                        StatusPill(
                                            text = when {
                                                !hasCred -> "No Password"
                                                !e.loginEnabled || !e.active -> "Disabled"
                                                empNeedsSync -> "Re-save Pwd to Sync"
                                                useCloud && e.activeSessionKey.length == 64 -> "Multi-Device Ready"
                                                else -> "Login Active"
                                            },
                                            color = when {
                                                !hasCred || empNeedsSync -> AmberWarning
                                                e.loginEnabled && e.active -> EmeraldSuccess
                                                else -> CrimsonAlert
                                            },
                                            background = when {
                                                !hasCred || empNeedsSync -> AmberSoft
                                                e.loginEnabled && e.active -> EmeraldSoft
                                                else -> CrimsonSoft
                                            }
                                        )
                                    }
                                }
                                if (canOwnerSuperAdmin) {
                                    IconButton(onClick = { onDeleteEmployee(e.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { ExternalActions.dialPhone(context, e.phone) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Call, contentDescription = stringResource(R.string.cd_call_employee), modifier = Modifier.size(16.dp), tint = EmeraldSuccess)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Call", color = EmeraldSuccess)
                                }
                                if (canOwnerAddOrEdit) {
                                    Button(
                                        onClick = { editingEmpCred = e },
                                        colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1.3f).testTag("emp_login_wa_${e.id}")
                                    ) {
                                        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (hasCred) "Edit Login / WA" else "Set Login / WA")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Departments",
                        subtitle = "${departments.size} configured departments",
                        trailing = if (canOwnerAddOrEdit) {
                            {
                                OutlinedButton(
                                    onClick = { showAddDept = true },
                                    modifier = Modifier.testTag("add_department_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Dept")
                                }
                            }
                        } else null
                    )
                }
                if (departments.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.CorporateFare,
                            title = "No departments added",
                            body = "Add Security, Housekeeping, Operations, Maintenance, or custom departments."
                        )
                    }
                } else {
                    items(departments, key = { it.id }) { d ->
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatusPill(d.code.ifBlank { "DEPT" }, SapphirePrimary, SapphireSoft)
                                    Text(d.name, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                }
                                if (canOwnerAddOrEdit) {
                                    IconButton(onClick = { onDeleteDepartment(d.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    SectionHeader(
                        title = "Designations",
                        subtitle = "${designations.size} job roles linked to departments",
                        trailing = if (canOwnerAddOrEdit) {
                            {
                                OutlinedButton(
                                    onClick = { showAddDesig = true },
                                    modifier = Modifier.testTag("add_designation_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Role")
                                }
                            }
                        } else null
                    )
                }
                if (designations.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Badge,
                            title = "No designations added",
                            body = "Add multiple designations like Guard, Supervisor, Field Officer, Driver, or Manager."
                        )
                    }
                } else {
                    items(designations, key = { it.id }) { ds ->
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ds.name, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                    Text(
                                        ds.departmentName.ifBlank { "All Departments" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateMuted
                                    )
                                }
                                if (canOwnerAddOrEdit) {
                                    IconButton(onClick = { onDeleteDesignation(ds.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                var orgName by remember(settings) { mutableStateOf(settings?.orgName ?: "ShiftGuard ERP") }
                var sosPhone by remember(settings) { mutableStateOf(settings?.emergencyPhone ?: "112") }
                var sosLabel by remember(settings) { mutableStateOf(settings?.emergencyLabel ?: "Control Room Helpline") }
                var apkUrl by remember(settings) { mutableStateOf(settings?.apkDownloadUrl.orEmpty()) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ErpCard {
                            SectionHeader("Organization, SOS & APK Link", "Emergency number dialed on SOS & APK link sent in WhatsApp logins")
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = orgName, onValueChange = { orgName = it }, label = { Text("Organization Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = sosLabel, onValueChange = { sosLabel = it }, label = { Text("Emergency Contact Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = sosPhone, onValueChange = { sosPhone = it }, label = { Text("Emergency Mobile Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = apkUrl,
                                onValueChange = { apkUrl = it },
                                label = { Text("App / APK Download Link (WhatsApp)") },
                                placeholder = { Text("https://.../ShiftGuard-ERP.apk") },
                                leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                modifier = Modifier.fillMaxWidth().testTag("admin_settings_apk_url_input")
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val raw = apkUrl.trim()
                                    val safe = ExternalActions.sanitizeWebUrl(raw)
                                    if (raw.isNotEmpty() && safe.isEmpty()) {
                                        onShowMessage("Enter a valid https:// APK download link.")
                                    } else {
                                        onSaveSettings(orgName, sosPhone, sosLabel, safe)
                                        apkUrl = safe
                                    }
                                },
                                enabled = canOwnerSuperAdmin,
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                                modifier = Modifier.fillMaxWidth().testTag("save_sos_settings_button")
                            ) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Org, SOS & APK Link")
                            }
                        }
                    }

                    item {
                        ErpCard(containerColor = SapphireSoft, borderColor = SapphirePrimary.copy(alpha = 0.25f)) {
                            SectionHeader("Easy APK Share & Distribution", "Send the installed ShiftGuard ERP APK directly to guards & staff")
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    ExternalActions.shareInstalledApk(context)
                                        .onFailure { onShowMessage("APK share unavailable in this preview: ${it.localizedMessage}") }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("share_apk_button")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.cd_share_apk), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Share APK File")
                            }
                        }
                    }

                    item {
                        val superAdminEmail = stringResource(R.string.super_admin_email)
                        val isPrimaryOwner = !isCredentialSession && ownerEmail.equals(superAdminEmail, ignoreCase = true)
                        val readyRoleCount = roles.count {
                            it.loginId.isNotBlank() && it.loginPasswordHash.isNotBlank() && it.loginEnabled &&
                                (!useCloud || it.activeSessionKey.length == 64)
                        }
                        val needSyncRoleCount = roles.count {
                            it.loginId.isNotBlank() && it.loginPasswordHash.isNotBlank() && it.loginEnabled &&
                                useCloud && it.activeSessionKey.length != 64
                        }
                        ErpCard(
                            containerColor = Color.White,
                            borderColor = EmeraldSuccess.copy(alpha = 0.35f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    if (isPrimaryOwner) Icons.Outlined.VerifiedUser else Icons.Outlined.Devices,
                                    contentDescription = stringResource(R.string.cd_cloud_database),
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            if (isPrimaryOwner) "Primary Super Admin" else "Multi-Device Admin Panel",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = SlateNavy900
                                        )
                                        StatusPill(
                                            text = if (useCloud) "Cloud DB Live" else "Offline",
                                            color = if (useCloud) EmeraldSuccess else AmberWarning,
                                            background = if (useCloud) EmeraldSoft else AmberSoft
                                        )
                                    }
                                    if (ownerEmail.isNotBlank()) {
                                        Text(ownerEmail, style = MonoCodeStyle, color = SapphirePrimary)
                                    }
                                    Text(
                                        "${branches.size} Branch${if (branches.size == 1) "" else "es"} · ${employees.size} Staff · $connectedDeviceCount Phone${if (connectedDeviceCount == 1) "" else "s"} Online · $onDutyDeviceCount On Duty · $readyRoleCount Admin ID${if (readyRoleCount == 1) "" else "s"} Synced" +
                                            if (needSyncRoleCount > 0) " · $needSyncRoleCount Need Re-save" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (needSyncRoleCount > 0) AmberWarning else SlateMuted
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    if (useCloud) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                    contentDescription = null,
                                    tint = if (useCloud) EmeraldSuccess else AmberWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    if (useCloud) "Every ID & Password created here syncs to Cloud Firestore for all employee phones."
                                    else "Offline mode: connect with Google Sign-In to sync across employee phones.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateMuted
                                )
                            }
                            if (canOwnerAddOrEdit) {
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { showAddEmp = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("super_admin_create_emp_login_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Create Employee ID & Password")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onOpenEmployeeLogins,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_open_live_devices_button")
                            ) {
                                Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Live Devices & Employee Logins")
                            }
                        }
                    }

                    if (!isCredentialSession) {
                        item {
                            SectionHeader(
                                title = "Client & Manager Access Matrix",
                                subtitle = "Assign View Only, Reports Download, or Branch Add/Edit",
                                trailing = if (canOwnerSuperAdmin) {
                                    {
                                        OutlinedButton(
                                            onClick = { showAddRole = true },
                                            modifier = Modifier.testTag("add_admin_role_button")
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Add Role")
                                        }
                                    }
                                } else null
                            )
                        }

                        items(roles, key = { it.id }) { role ->
                            val hasCred = role.loginId.isNotBlank() && role.loginPasswordHash.isNotBlank()
                            val needsResaveForSync = useCloud && hasCred && role.loginEnabled && role.activeSessionKey.length != 64
                            ErpCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(role.name, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                        Text("${UserRole.fromRaw(role.role).label} · ${role.assignedBranchName}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                        if (role.phone.isNotBlank()) {
                                            Text(role.phone, style = MonoCodeStyle, color = SapphirePrimary)
                                        }
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            StatusPill(
                                                text = "ID: ${role.loginId.ifBlank { "Not Set" }}",
                                                color = SapphirePrimary,
                                                background = SapphireSoft
                                            )
                                            StatusPill(
                                                text = when {
                                                    !hasCred -> "No Password"
                                                    !role.loginEnabled -> "Disabled"
                                                    needsResaveForSync -> "Re-save Pwd to Sync"
                                                    useCloud && role.activeSessionKey.length == 64 -> "Multi-Device Ready"
                                                    else -> "Login Active"
                                                },
                                                color = when {
                                                    !hasCred || needsResaveForSync -> AmberWarning
                                                    role.loginEnabled -> EmeraldSuccess
                                                    else -> CrimsonAlert
                                                },
                                                background = when {
                                                    !hasCred || needsResaveForSync -> AmberSoft
                                                    role.loginEnabled -> EmeraldSoft
                                                    else -> CrimsonSoft
                                                }
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        PickerDropdownField(
                                            label = "Permission",
                                            selectedLabel = AccessPermission.fromRaw(role.permission).label,
                                            items = AccessPermission.entries,
                                            itemLabel = { it.label },
                                            onSelect = {
                                                if (canOwnerSuperAdmin) {
                                                    onUpdateRolePerm(role.id, it)
                                                }
                                            }
                                        )
                                    }
                                    if (canOwnerSuperAdmin) {
                                        IconButton(onClick = { onDeleteRole(role.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                        }
                                    }
                                }
                                if (canOwnerSuperAdmin) {
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = { editingRoleCred = role },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (needsResaveForSync) AmberWarning else EmeraldSuccess
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("role_login_wa_${role.id}")
                                    ) {
                                        Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            when {
                                                needsResaveForSync -> "Re-save Password for Multi-Device Sync"
                                                hasCred -> "Edit Admin Login / Send WhatsApp"
                                                else -> "Generate Admin Login / Send WhatsApp"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (panicAlerts.isNotEmpty()) {
                        item { SectionHeader("Panic Alert History", "${panicAlerts.size} recorded SOS triggers") }
                        items(panicAlerts.take(10), key = { it.id }) { a ->
                            ErpCard(containerColor = CrimsonSoft, borderColor = CrimsonAlert.copy(alpha = 0.25f)) {
                                Text("${a.triggeredBy} (${a.roleLabel})", style = MaterialTheme.typography.titleSmall, color = CrimsonAlert)
                                Text("${a.branchName} · Dialed ${a.emergencyPhone} · ${formatDateTime(a.triggeredAtMs)}", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                if (a.alertNote.isNotBlank()) Text(a.alertNote, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddBranch) {
        val scope = rememberCoroutineScope()
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("BR-${branches.size + 1}") }
        var addr by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("") }
        var supName by remember { mutableStateOf("") }
        var supPhone by remember { mutableStateOf("") }
        var latText by remember { mutableStateOf("") }
        var lngText by remember { mutableStateOf("") }
        var radiusText by remember { mutableStateOf("150") }
        var isLocating by remember { mutableStateOf(false) }
        var gpsStatus by remember { mutableStateOf("") }

        val fetchLiveGps: () -> Unit = {
            scope.launch {
                isLocating = true
                gpsStatus = "Acquiring live GPS fix..."
                LocationHelper.fetchCurrentLocation(context)
                    .onSuccess { reading ->
                        latText = String.format(java.util.Locale.US, "%.6f", reading.latitude)
                        lngText = String.format(java.util.Locale.US, "%.6f", reading.longitude)
                        gpsStatus = "Live GPS captured (±${reading.accuracyMeters.toInt()}m)"
                    }
                    .onFailure { err ->
                        gpsStatus = err.message ?: "GPS unavailable"
                    }
                isLocating = false
            }
        }

        val locPermLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { perms ->
            val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (granted) fetchLiveGps() else gpsStatus = "Location permission denied."
        }

        AlertDialog(
            onDismissRequest = { showAddBranch = false },
            containerColor = Color.White,
            title = { Text("Add Branch with Live GPS") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Branch Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = supName, onValueChange = { supName = it }, label = { Text("Supervisor Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = supPhone, onValueChange = { supPhone = it }, label = { Text("Supervisor Mobile") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (LocationHelper.hasLocationPermission(context)) {
                                    fetchLiveGps()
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
                            modifier = Modifier.weight(1f).testTag("capture_branch_gps_button")
                        ) {
                            if (isLocating) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (isLocating) "Locating..." else "Use Live GPS")
                        }
                        val parsedLat = latText.toDoubleOrNull() ?: 0.0
                        val parsedLng = lngText.toDoubleOrNull() ?: 0.0
                        if (parsedLat != 0.0 || parsedLng != 0.0) {
                            IconButton(onClick = {
                                LocationHelper.openInGoogleMaps(context, parsedLat, parsedLng, name.ifBlank { "Branch Location" })
                            }) {
                                Icon(Icons.Outlined.LocationOn, contentDescription = "Open in Google Maps", tint = SapphirePrimary)
                            }
                        }
                    }
                    if (gpsStatus.isNotBlank()) {
                        Text(gpsStatus, style = MaterialTheme.typography.bodySmall, color = TealWater)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = { latText = it },
                            label = { Text("Latitude") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lngText,
                            onValueChange = { lngText = it },
                            label = { Text("Longitude") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = radiusText,
                        onValueChange = { radiusText = it.filter(Char::isDigit) },
                        label = { Text("Geofence Radius (meters)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onAddBranch(
                            Branch(
                                name = name,
                                code = code,
                                address = addr,
                                city = city,
                                supervisorName = supName,
                                supervisorPhone = supPhone,
                                latitude = latText.toDoubleOrNull() ?: 0.0,
                                longitude = lngText.toDoubleOrNull() ?: 0.0,
                                radiusMeters = (radiusText.toLongOrNull() ?: 150L).coerceIn(10L, 50000L)
                            )
                        )
                        showAddBranch = false
                    }
                }) { Text("Save Branch") }
            },
            dismissButton = { TextButton(onClick = { showAddBranch = false }) { Text("Cancel") } }
        )
    }

    if (showAddDept) {
        var deptName by remember { mutableStateOf("") }
        var deptCode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDept = false },
            containerColor = Color.White,
            title = { Text("Add Department") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = deptName, onValueChange = { deptName = it }, label = { Text("Department Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = deptCode, onValueChange = { deptCode = it }, label = { Text("Short Code (e.g. SEC)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (deptName.isNotBlank()) {
                        onAddDepartment(Department(name = deptName, code = deptCode.ifBlank { deptName.take(3) }))
                        showAddDept = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDept = false }) { Text("Cancel") } }
        )
    }

    if (showAddDesig) {
        var desigName by remember { mutableStateOf("") }
        var selectedDept by remember { mutableStateOf(departments.firstOrNull()?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showAddDesig = false },
            containerColor = Color.White,
            title = { Text("Add Designation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = desigName, onValueChange = { desigName = it }, label = { Text("Designation Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (departments.isNotEmpty()) {
                        PickerDropdownField(
                            label = "Department",
                            selectedLabel = selectedDept.ifBlank { "All Departments" },
                            items = listOf(Department(name = "All Departments")) + departments,
                            itemLabel = { it.name },
                            onSelect = { selectedDept = if (it.name == "All Departments") "" else it.name }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (desigName.isNotBlank()) {
                        onAddDesignation(Designation(name = desigName, departmentName = selectedDept))
                        showAddDesig = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDesig = false }) { Text("Cancel") } }
        )
    }

    if (showAddEmp) {
        var name by remember { mutableStateOf("") }
        var empId by remember { mutableStateOf(CredentialManagerUtil.generateEmployeeId("", employees.size + 1)) }
        var empPwd by remember { mutableStateOf(CredentialManagerUtil.generateStrongPassword(8)) }
        var showPwd by remember { mutableStateOf(true) }
        var deptName by remember { mutableStateOf(departments.firstOrNull()?.name.orEmpty()) }
        var desig by remember { mutableStateOf(designations.firstOrNull()?.name ?: "Security Guard") }
        var phone by remember { mutableStateOf("") }
        var branch by remember { mutableStateOf(branches.firstOrNull()) }
        val filteredDesigs = remember(designations, deptName) {
            if (deptName.isBlank()) designations
            else designations.filter { it.departmentName.isBlank() || it.departmentName.equals(deptName, ignoreCase = true) }
                .ifEmpty { designations }
        }

        val submitEmployee: (Boolean) -> Unit = { sendWa ->
            val cleanName = name.trim()
            val cleanPhone = phone.trim()
            val cleanId = empId.trim().ifBlank { CredentialManagerUtil.generateEmployeeId(cleanName, employees.size + 1) }
            val cleanPwd = empPwd.trim().ifBlank { CredentialManagerUtil.generateStrongPassword(8) }
            if (cleanName.isNotBlank() && cleanPhone.isNotBlank()) {
                val hash = CredentialManagerUtil.hashPassword(cleanPwd)
                onAddEmployee(
                    Employee(
                        employeeCode = cleanId,
                        fullName = cleanName,
                        departmentName = deptName,
                        designation = desig,
                        phone = cleanPhone,
                        branchId = branch?.id.orEmpty(),
                        branchName = branch?.name ?: "Main Site",
                        loginPasswordHash = hash,
                        loginEnabled = true,
                        passwordUpdatedAtMs = System.currentTimeMillis()
                    ),
                    cleanPwd
                )
                if (sendWa) {
                    ExternalActions.sendEmployeeCredentialsViaWhatsApp(
                        context = context,
                        orgName = currentOrgName,
                        employeeName = cleanName,
                        employeeId = cleanId,
                        rawPassword = cleanPwd,
                        phone = cleanPhone,
                        branchName = branch?.name ?: "Main Site",
                        designation = desig,
                        apkDownloadUrl = currentApkUrl
                    )
                }
                showAddEmp = false
            } else {
                onShowMessage("Enter employee name and mobile number.")
            }
        }

        AlertDialog(
            onDismissRequest = { showAddEmp = false },
            containerColor = Color.White,
            title = { Text("Add Employee & Auto Login") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile Number (WhatsApp) *") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                    if (departments.isNotEmpty()) {
                        PickerDropdownField(
                            label = "Department",
                            selectedLabel = deptName.ifBlank { "Select Department" },
                            items = departments,
                            itemLabel = { it.name },
                            onSelect = { deptName = it.name }
                        )
                    } else {
                        OutlinedTextField(value = deptName, onValueChange = { deptName = it }, label = { Text("Department") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    if (filteredDesigs.isNotEmpty()) {
                        PickerDropdownField(
                            label = "Designation",
                            selectedLabel = desig.ifBlank { "Select Designation" },
                            items = filteredDesigs,
                            itemLabel = { it.name },
                            onSelect = { desig = it.name }
                        )
                    } else {
                        OutlinedTextField(value = desig, onValueChange = { desig = it }, label = { Text("Designation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    if (branches.isNotEmpty()) {
                        PickerDropdownField("Branch", branch?.name ?: "Select Branch", branches, { it.name }, { branch = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = empId,
                            onValueChange = { empId = it.trim().uppercase() },
                            label = { Text("Employee Login ID") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { empId = CredentialManagerUtil.generateEmployeeId(name, employees.size + 1) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(52.dp)
                        ) { Icon(Icons.Outlined.Autorenew, contentDescription = "Auto ID", modifier = Modifier.size(18.dp)) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = empPwd,
                            onValueChange = { empPwd = it },
                            label = { Text("Auto Password") },
                            singleLine = true,
                            visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPwd = !showPwd }) {
                                    Icon(if (showPwd) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = "Toggle password")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { empPwd = CredentialManagerUtil.generateStrongPassword(8); showPwd = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(52.dp)
                        ) { Icon(Icons.Outlined.Autorenew, contentDescription = "Auto Password", modifier = Modifier.size(18.dp)) }
                    }
                    Button(
                        onClick = { submitEmployee(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save & Send on WhatsApp")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { submitEmployee(false) }) { Text("Save Staff") }
            },
            dismissButton = { TextButton(onClick = { showAddEmp = false }) { Text("Cancel") } }
        )
    }

    if (showAddRole) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(UserRole.MANAGER) }
        var perm by remember { mutableStateOf(AccessPermission.BRANCH_EDITOR) }
        var branch by remember { mutableStateOf(branches.firstOrNull()) }
        var loginId by remember { mutableStateOf(CredentialManagerUtil.generateAdminLoginId("MGR", "")) }
        var pwd by remember { mutableStateOf(CredentialManagerUtil.generateStrongPassword(8)) }
        var showPwd by remember { mutableStateOf(true) }

        val submitRole: (Boolean) -> Unit = { sendWa ->
            val cleanName = name.trim()
            val cleanPhone = phone.trim()
            val prefix = when (role) {
                UserRole.SUPER_ADMIN -> "ADM"
                UserRole.MANAGER -> "MGR"
                UserRole.CLIENT -> "CLT"
                UserRole.EMPLOYEE -> "EMP"
            }
            val cleanId = loginId.trim().ifBlank { CredentialManagerUtil.generateAdminLoginId(prefix, cleanName) }
            val cleanPwd = pwd.trim().ifBlank { CredentialManagerUtil.generateStrongPassword(8) }
            if (cleanName.isNotBlank() && (!sendWa || cleanPhone.isNotBlank())) {
                val hash = CredentialManagerUtil.hashPassword(cleanPwd)
                onAddRole(
                    AccessRole(
                        name = cleanName,
                        email = email.trim(),
                        phone = cleanPhone,
                        role = role.name,
                        permission = perm.name,
                        assignedBranchId = branch?.id.orEmpty(),
                        assignedBranchName = branch?.name ?: "All Branches",
                        loginId = cleanId,
                        loginPasswordHash = hash,
                        loginEnabled = true,
                        passwordUpdatedAtMs = System.currentTimeMillis()
                    ),
                    cleanPwd
                )
                if (sendWa) {
                    ExternalActions.sendAdminCredentialsViaWhatsApp(
                        context = context,
                        orgName = currentOrgName,
                        name = cleanName,
                        roleLabel = role.label,
                        loginId = cleanId,
                        rawPassword = cleanPwd,
                        phone = cleanPhone,
                        branchName = branch?.name ?: "All Branches",
                        permissionLabel = perm.label,
                        apkDownloadUrl = currentApkUrl
                    )
                }
                showAddRole = false
            } else {
                onShowMessage("Enter name and mobile number for WhatsApp delivery.")
            }
        }

        AlertDialog(
            onDismissRequest = { showAddRole = false },
            containerColor = Color.White,
            title = { Text("Add Admin / Manager Login") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile Number (WhatsApp) *") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    PickerDropdownField("Role", role.label, listOf(UserRole.SUPER_ADMIN, UserRole.MANAGER, UserRole.CLIENT), { it.label }, {
                        role = it
                        val pfx = when (it) {
                            UserRole.SUPER_ADMIN -> "ADM"
                            UserRole.MANAGER -> "MGR"
                            else -> "CLT"
                        }
                        loginId = CredentialManagerUtil.generateAdminLoginId(pfx, name)
                    })
                    PickerDropdownField("Permission", perm.label, AccessPermission.entries, { it.label }, { perm = it })
                    if (branches.isNotEmpty()) {
                        PickerDropdownField("Assigned Branch", branch?.name ?: "All Branches", branches, { it.name }, { branch = it })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = loginId,
                            onValueChange = { loginId = it.trim().uppercase() },
                            label = { Text("Admin Login ID") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val pfx = when (role) {
                                    UserRole.SUPER_ADMIN -> "ADM"
                                    UserRole.MANAGER -> "MGR"
                                    else -> "CLT"
                                }
                                loginId = CredentialManagerUtil.generateAdminLoginId(pfx, name)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(52.dp)
                        ) { Icon(Icons.Outlined.Autorenew, contentDescription = "Auto ID", modifier = Modifier.size(18.dp)) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = pwd,
                            onValueChange = { pwd = it },
                            label = { Text("Auto Password") },
                            singleLine = true,
                            visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPwd = !showPwd }) {
                                    Icon(if (showPwd) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = "Toggle password")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { pwd = CredentialManagerUtil.generateStrongPassword(8); showPwd = true },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(52.dp)
                        ) { Icon(Icons.Outlined.Autorenew, contentDescription = "Auto Password", modifier = Modifier.size(18.dp)) }
                    }
                    Button(
                        onClick = { submitRole(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save & Send on WhatsApp")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { submitRole(false) }) { Text("Save Access") }
            },
            dismissButton = { TextButton(onClick = { showAddRole = false }) { Text("Cancel") } }
        )
    }

    editingEmpCred?.let { emp ->
        CredentialEditorDialog(
            title = "Employee Login & WhatsApp",
            idLabel = "Employee ID",
            displayName = emp.fullName,
            subtitle = listOf(emp.designation, emp.branchName).filter { it.isNotBlank() }.joinToString(" · "),
            initialLoginId = emp.employeeCode,
            initialPhone = emp.phone,
            initialEnabled = emp.loginEnabled,
            hasExistingPassword = emp.loginPasswordHash.isNotBlank(),
            initialApkUrl = currentApkUrl,
            onGenerateId = { CredentialManagerUtil.generateEmployeeId(emp.fullName, employees.size + 1) },
            onDismiss = { editingEmpCred = null },
            onSave = { newId, newPhone, rawPwd, hash, enabled, sendWa, updatedApkUrl ->
                val finalApk = updatedApkUrl.ifBlank { currentApkUrl }
                if (updatedApkUrl != currentApkUrl && updatedApkUrl.isNotBlank() && activeRole.role == UserRole.SUPER_ADMIN) {
                    onSaveSettings(
                        currentOrgName,
                        settings?.emergencyPhone ?: "112",
                        settings?.emergencyLabel ?: "Control Room Helpline",
                        updatedApkUrl
                    )
                }
                onUpdateEmployeeCredentials(emp.id, newId, newPhone, hash, enabled, rawPwd)
                if (sendWa && !rawPwd.isNullOrBlank()) {
                    ExternalActions.sendEmployeeCredentialsViaWhatsApp(
                        context = context,
                        orgName = currentOrgName,
                        employeeName = emp.fullName,
                        employeeId = newId,
                        rawPassword = rawPwd,
                        phone = newPhone,
                        branchName = emp.branchName,
                        designation = emp.designation,
                        apkDownloadUrl = finalApk
                    )
                }
                editingEmpCred = null
            }
        )
    }

    editingRoleCred?.let { r ->
        val roleObj = UserRole.fromRaw(r.role)
        val permObj = AccessPermission.fromRaw(r.permission)
        val prefix = when (roleObj) {
            UserRole.SUPER_ADMIN -> "ADM"
            UserRole.MANAGER -> "MGR"
            else -> "CLT"
        }
        CredentialEditorDialog(
            title = "Admin Panel Login & WhatsApp",
            idLabel = "Login ID",
            displayName = r.name,
            subtitle = "${roleObj.label} · ${permObj.label} · ${r.assignedBranchName}",
            initialLoginId = r.loginId,
            initialPhone = r.phone,
            initialEnabled = r.loginEnabled,
            hasExistingPassword = r.loginPasswordHash.isNotBlank(),
            initialApkUrl = currentApkUrl,
            onGenerateId = { CredentialManagerUtil.generateAdminLoginId(prefix, r.name) },
            onDismiss = { editingRoleCred = null },
            onSave = { newId, newPhone, rawPwd, hash, enabled, sendWa, updatedApkUrl ->
                val finalApk = updatedApkUrl.ifBlank { currentApkUrl }
                if (updatedApkUrl != currentApkUrl && updatedApkUrl.isNotBlank() && activeRole.role == UserRole.SUPER_ADMIN) {
                    onSaveSettings(
                        currentOrgName,
                        settings?.emergencyPhone ?: "112",
                        settings?.emergencyLabel ?: "Control Room Helpline",
                        updatedApkUrl
                    )
                }
                onUpdateRoleCredentials(r.id, newId, newPhone, hash, enabled, rawPwd)
                if (sendWa && !rawPwd.isNullOrBlank()) {
                    ExternalActions.sendAdminCredentialsViaWhatsApp(
                        context = context,
                        orgName = currentOrgName,
                        name = r.name,
                        roleLabel = roleObj.label,
                        loginId = newId,
                        rawPassword = rawPwd,
                        phone = newPhone,
                        branchName = r.assignedBranchName,
                        permissionLabel = permObj.label,
                        apkDownloadUrl = finalApk
                    )
                }
                editingRoleCred = null
            }
        )
    }
}
