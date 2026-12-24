package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.EmergencyShare
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AccessPermission
import com.example.data.AccessRole
import com.example.data.ActiveSessionRole
import com.example.data.AppMode
import com.example.data.UserRole
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.util.ExternalActions

@Composable
fun PanicAlarmDialog(
    emergencyPhone: String,
    emergencyLabel: String,
    branchName: String,
    onConfirmAlert: (note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var note by remember { mutableStateOf("") }
    val targetPhone = emergencyPhone.ifBlank { "112" }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(CrimsonSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(30.dp))
            }
        },
        title = {
            Text("Emergency Panic Alarm", color = CrimsonAlert, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Pressing Call Emergency will log this SOS alert and open the dialer to call your configured helpline immediately.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateNavy900
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonSoft,
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(emergencyLabel.ifBlank { "Emergency Helpline" }, style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                        Text(targetPhone, style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = SlateNavy900)
                        Text("Branch: ${branchName.ifBlank { "All Sites" }}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Optional location / situation note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        onConfirmAlert(note)
                        ExternalActions.sendEmergencyWhatsApp(
                            context,
                            targetPhone,
                            "🚨 EMERGENCY SOS ALERT!\nBranch: ${branchName.ifBlank { "Active Site" }}\nNote: ${note.ifBlank { "Immediate help requested!" }}"
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                ) {
                    Icon(Icons.Outlined.EmergencyShare, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Also Send WhatsApp SOS")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    ExternalActions.triggerPanicVibration(context)
                    onConfirmAlert(note)
                    ExternalActions.dialPhone(context, targetPhone)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                modifier = Modifier.testTag("panic_call_confirm_button")
            ) {
                Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Call Emergency Now")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleAndModeSheet(
    appMode: AppMode,
    activeRole: ActiveSessionRole,
    configuredRoles: List<AccessRole>,
    onSelectMode: (AppMode) -> Unit,
    onSelectRole: (ActiveSessionRole) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Switch Workspace Mode", style = MaterialTheme.typography.titleLarge, color = SlateNavy900)
            Text(
                "Operate the separate Employee App or Admin Panel, or preview branch-scoped Client/Manager permissions.",
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppMode.entries.forEach { mode ->
                    val selected = appMode == mode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                onSelectMode(mode)
                                onDismiss()
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) SapphireSoft else Color.White,
                        border = BorderStroke(1.5.dp, if (selected) SapphirePrimary else BorderHairline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                if (mode == AppMode.ADMIN) Icons.Outlined.AdminPanelSettings else Icons.Outlined.Badge,
                                contentDescription = null,
                                tint = if (selected) SapphirePrimary else SlateMuted
                            )
                            Text(
                                mode.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) SapphirePrimary else SlateNavy900
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = BorderHairline, modifier = Modifier.padding(vertical = 4.dp))
            Text("Active Access Profile", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)

            RoleOptionRow(
                title = "Super Admin",
                subtitle = "Full access · All branches, reports, edit & settings",
                selected = activeRole.role == UserRole.SUPER_ADMIN,
                onClick = {
                    onSelectRole(
                        ActiveSessionRole(
                            label = "Super Admin",
                            role = UserRole.SUPER_ADMIN,
                            permission = AccessPermission.FULL_ACCESS,
                            assignedBranchId = "",
                            assignedBranchName = "All Branches"
                        )
                    )
                    onDismiss()
                }
            )
            RoleOptionRow(
                title = "Employee / Guard",
                subtitle = "Punch in/out, patrol, tankers, gate pass & pre-onboarding",
                selected = activeRole.role == UserRole.EMPLOYEE,
                onClick = {
                    onSelectRole(
                        ActiveSessionRole(
                            label = "Field Employee",
                            role = UserRole.EMPLOYEE,
                            permission = AccessPermission.BRANCH_EDITOR,
                            assignedBranchId = "",
                            assignedBranchName = "Assigned Site"
                        )
                    )
                    onSelectMode(AppMode.EMPLOYEE)
                    onDismiss()
                }
            )

            configuredRoles.forEach { acc ->
                val r = UserRole.fromRaw(acc.role)
                val p = AccessPermission.fromRaw(acc.permission)
                RoleOptionRow(
                    title = "${acc.name} (${r.label})",
                    subtitle = "${p.label} · ${acc.assignedBranchName.ifBlank { "All Branches" }}",
                    selected = activeRole.label == acc.name && activeRole.assignedBranchId == acc.assignedBranchId,
                    onClick = {
                        onSelectRole(
                            ActiveSessionRole(
                                label = acc.name,
                                role = r,
                                permission = p,
                                assignedBranchId = acc.assignedBranchId,
                                assignedBranchName = acc.assignedBranchName
                            )
                        )
                        onDismiss()
                    }
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun RoleOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) SapphireSoft else Color.White,
        border = BorderStroke(1.dp, if (selected) SapphirePrimary else BorderHairline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (selected) SapphirePrimary else SlateNavy900)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        }
    }
}
