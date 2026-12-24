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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccessPermission
import com.example.data.AccessRole
import com.example.data.ActiveSessionRole
import com.example.data.Branch
import com.example.data.Employee
import com.example.data.OrgSettings
import com.example.data.PanicAlert
import com.example.data.UserRole
import com.example.data.formatDateTime
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.util.ExternalActions

@Composable
fun AdminBranchesScreen(
    initialTab: Int = 0,
    activeRole: ActiveSessionRole,
    settings: OrgSettings?,
    branches: List<Branch>,
    roles: List<AccessRole>,
    employees: List<Employee>,
    panicAlerts: List<PanicAlert>,
    onSaveSettings: (orgName: String, emergencyPhone: String, emergencyLabel: String) -> Unit,
    onAddBranch: (Branch) -> Unit,
    onDeleteBranch: (String) -> Unit,
    onAddRole: (AccessRole) -> Unit,
    onUpdateRolePerm: (String, AccessPermission) -> Unit,
    onDeleteRole: (String) -> Unit,
    onAddEmployee: (Employee) -> Unit,
    onDeleteEmployee: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    var showAddBranch by remember { mutableStateOf(false) }
    var showAddRole by remember { mutableStateOf(false) }
    var showAddEmp by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Branches") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Directory") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Access & SOS") })
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Branches & Sites",
                        subtitle = "${branches.size} registered sites",
                        trailing = if (activeRole.role == UserRole.SUPER_ADMIN) {
                            {
                                OutlinedButton(onClick = { showAddBranch = true }) {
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
                            body = "Add site branches to organize employees, tankers, shifts & client reports."
                        )
                    }
                } else {
                    items(branches, key = { it.id }) { b ->
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(b.code, SapphirePrimary, SapphireSoft)
                                        Text(b.name, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                    }
                                    Text("${b.address}, ${b.city}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    if (b.supervisorName.isNotBlank()) {
                                        Text("Supervisor: ${b.supervisorName} (${b.supervisorPhone})", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                    }
                                }
                                if (b.supervisorPhone.isNotBlank()) {
                                    IconButton(onClick = { ExternalActions.dialPhone(context, b.supervisorPhone) }) {
                                        Icon(Icons.Outlined.Call, contentDescription = stringResource(R.string.cd_call_employee), tint = EmeraldSuccess)
                                    }
                                }
                                if (activeRole.role == UserRole.SUPER_ADMIN) {
                                    IconButton(onClick = { onDeleteBranch(b.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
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
                        trailing = if (activeRole.canAddOrEdit) {
                            {
                                OutlinedButton(onClick = { showAddEmp = true }) {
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
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(e.fullName, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                    Text("${e.designation} · ${e.branchName}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    Text(e.phone, style = MonoCodeStyle, color = SapphirePrimary)
                                }
                                Button(
                                    onClick = { ExternalActions.dialPhone(context, e.phone) },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Outlined.Call, contentDescription = stringResource(R.string.cd_call_employee), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Call")
                                }
                                if (activeRole.role == UserRole.SUPER_ADMIN) {
                                    IconButton(onClick = { onDeleteEmployee(e.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                var orgName by remember(settings) { mutableStateOf(settings?.orgName ?: "ShiftGuard ERP") }
                var sosPhone by remember(settings) { mutableStateOf(settings?.emergencyPhone ?: "112") }
                var sosLabel by remember(settings) { mutableStateOf(settings?.emergencyLabel ?: "Control Room Helpline") }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Emergency Panic Number & APK Sharing
                    item {
                        ErpCard {
                            SectionHeader("Emergency Panic Alarm Number", "Updated number dialed when anyone taps SOS")
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = orgName, onValueChange = { orgName = it }, label = { Text("Organization Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = sosLabel, onValueChange = { sosLabel = it }, label = { Text("Emergency Contact Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = sosPhone, onValueChange = { sosPhone = it }, label = { Text("Emergency Mobile Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { onSaveSettings(orgName, sosPhone, sosLabel) },
                                enabled = activeRole.role == UserRole.SUPER_ADMIN,
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                                modifier = Modifier.fillMaxWidth().testTag("save_sos_settings_button")
                            ) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Emergency & Org Settings")
                            }
                        }
                    }

                    // Easy APK Share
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

                    // Client / Manager Permissions
                    item {
                        SectionHeader(
                            title = "Client & Manager Access Matrix",
                            subtitle = "Assign View Only, Reports Download, or Branch Add/Edit",
                            trailing = if (activeRole.role == UserRole.SUPER_ADMIN) {
                                {
                                    OutlinedButton(onClick = { showAddRole = true }) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Role")
                                    }
                                }
                            } else null
                        )
                    }

                    items(roles, key = { it.id }) { role ->
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(role.name, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                    Text("${UserRole.fromRaw(role.role).label} · ${role.assignedBranchName}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    Spacer(Modifier.height(6.dp))
                                    PickerDropdownField(
                                        label = "Permission",
                                        selectedLabel = AccessPermission.fromRaw(role.permission).label,
                                        items = AccessPermission.entries,
                                        itemLabel = { it.label },
                                        onSelect = {
                                            if (activeRole.role == UserRole.SUPER_ADMIN) {
                                                onUpdateRolePerm(role.id, it)
                                            }
                                        }
                                    )
                                }
                                if (activeRole.role == UserRole.SUPER_ADMIN) {
                                    IconButton(onClick = { onDeleteRole(role.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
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
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("BR-${branches.size + 1}") }
        var addr by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("") }
        var supName by remember { mutableStateOf("") }
        var supPhone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddBranch = false },
            containerColor = Color.White,
            title = { Text("Add Branch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Branch Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = supName, onValueChange = { supName = it }, label = { Text("Supervisor Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = supPhone, onValueChange = { supPhone = it }, label = { Text("Supervisor Mobile") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onAddBranch(Branch(name = name, code = code, address = addr, city = city, supervisorName = supName, supervisorPhone = supPhone))
                        showAddBranch = false
                    }
                }) { Text("Save Branch") }
            },
            dismissButton = { TextButton(onClick = { showAddBranch = false }) { Text("Cancel") } }
        )
    }

    if (showAddEmp) {
        var name by remember { mutableStateOf("") }
        var desig by remember { mutableStateOf("Security Guard") }
        var phone by remember { mutableStateOf("") }
        var branch by remember { mutableStateOf(branches.firstOrNull()) }
        AlertDialog(
            onDismissRequest = { showAddEmp = false },
            containerColor = Color.White,
            title = { Text("Add Employee to Directory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desig, onValueChange = { desig = it }, label = { Text("Designation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (branches.isNotEmpty()) {
                        PickerDropdownField("Branch", branch?.name ?: "Select Branch", branches, { it.name }, { branch = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && phone.isNotBlank()) {
                        onAddEmployee(Employee(fullName = name, designation = desig, phone = phone, branchId = branch?.id.orEmpty(), branchName = branch?.name ?: "Main Site"))
                        showAddEmp = false
                    }
                }) { Text("Save Staff") }
            },
            dismissButton = { TextButton(onClick = { showAddEmp = false }) { Text("Cancel") } }
        )
    }

    if (showAddRole) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(UserRole.CLIENT) }
        var perm by remember { mutableStateOf(AccessPermission.VIEW_AND_DOWNLOAD) }
        var branch by remember { mutableStateOf(branches.firstOrNull()) }
        AlertDialog(
            onDismissRequest = { showAddRole = false },
            containerColor = Color.White,
            title = { Text("Add Client / Manager Access") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    PickerDropdownField("Role", role.label, listOf(UserRole.CLIENT, UserRole.MANAGER, UserRole.SUPER_ADMIN), { it.label }, { role = it })
                    PickerDropdownField("Permission", perm.label, AccessPermission.entries, { it.label }, { perm = it })
                    if (branches.isNotEmpty()) {
                        PickerDropdownField("Assigned Branch", branch?.name ?: "All Branches", branches, { it.name }, { branch = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onAddRole(
                            AccessRole(
                                name = name, email = email, phone = phone,
                                role = role.name, permission = perm.name,
                                assignedBranchId = branch?.id.orEmpty(),
                                assignedBranchName = branch?.name ?: "All Branches"
                            )
                        )
                        showAddRole = false
                    }
                }) { Text("Save Access") }
            },
            dismissButton = { TextButton(onClick = { showAddRole = false }) { Text("Cancel") } }
        )
    }
}
