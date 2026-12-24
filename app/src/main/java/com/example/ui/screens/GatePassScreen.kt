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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.ActiveSessionRole
import com.example.data.ApprovalStatus
import com.example.data.Branch
import com.example.data.GatePass
import com.example.data.GatePassType
import com.example.data.formatDateTime
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.PhotoCaptureField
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
import com.example.ui.theme.WhatsAppGreen
import com.example.util.ExternalActions

@Composable
fun GatePassScreen(
    orgName: String,
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    passes: List<GatePass>,
    onCreatePass: (GatePass, sendWhatsAppAfter: Boolean) -> Unit,
    onUpdateStatus: (String, ApprovalStatus) -> Unit,
    onCheckOut: (String) -> Unit,
    onDelete: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var filterType by remember { mutableStateOf<GatePassType?>(null) }
    var showCreate by remember { mutableStateOf(false) }

    val filtered = remember(passes, filterType) {
        if (filterType == null) passes else passes.filter { it.passType == filterType!!.name }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Gate Pass & Visitor Register",
                subtitle = "WhatsApp approval — no app download required for hosts",
                trailing = if (activeRole.canAddOrEdit) {
                    {
                        Button(onClick = { showCreate = true }, modifier = Modifier.testTag("create_gate_pass_button")) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Pass")
                        }
                    }
                } else null
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterType == null,
                        onClick = { filterType = null },
                        label = { Text("All (${passes.size})") }
                    )
                }
                items(GatePassType.entries) { type ->
                    FilterChip(
                        selected = filterType == type,
                        onClick = { filterType = type },
                        label = { Text(type.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.Shield,
                    title = "No gate passes found",
                    body = "Create a Visitor, Vendor, Works, or Delivery pass and send directly to the host on WhatsApp."
                )
            }
        } else {
            items(filtered, key = { it.id }) { pass ->
                val status = ApprovalStatus.fromRaw(pass.approvalStatus)
                ErpCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(pass.passCode, SapphirePrimary, SapphireSoft)
                                Text(pass.passType, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                            Text(pass.visitorName, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                            Text("Mobile: ${pass.visitorPhone}${if (pass.company.isNotBlank()) " · ${pass.company}" else ""}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            Text("Meeting: ${pass.hostName} (${pass.hostPhone})", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                            Text("Purpose: ${pass.purpose}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            if (pass.vehicleNo.isNotBlank()) {
                                Text("Vehicle: ${pass.vehicleNo}", style = MonoCodeStyle, color = SlateNavy900)
                            }
                            Text(
                                "In: ${formatDateTime(pass.timeInMs)}${if (pass.timeOutMs > 0L) " · Out: ${formatDateTime(pass.timeOutMs)}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                        }
                        StatusPill(
                            text = status.label,
                            color = when (status) {
                                ApprovalStatus.APPROVED -> EmeraldSuccess
                                ApprovalStatus.DECLINED -> CrimsonAlert
                                ApprovalStatus.PENDING -> AmberWarning
                            },
                            background = when (status) {
                                ApprovalStatus.APPROVED -> EmeraldSoft
                                ApprovalStatus.DECLINED -> CrimsonSoft
                                ApprovalStatus.PENDING -> AmberSoft
                            }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { ExternalActions.sendGatePassViaWhatsApp(context, pass, orgName) },
                            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp", maxLines = 1)
                        }
                        if (activeRole.canAddOrEdit) {
                            OutlinedButton(
                                onClick = { onUpdateStatus(pass.id, ApprovalStatus.APPROVED) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldSuccess),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Outlined.Check, contentDescription = "Approve", modifier = Modifier.size(16.dp))
                            }
                            OutlinedButton(
                                onClick = { onUpdateStatus(pass.id, ApprovalStatus.DECLINED) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = "Decline", modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    if (activeRole.canAddOrEdit) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (pass.timeOutMs == 0L && status == ApprovalStatus.APPROVED) {
                                TextButton(onClick = { onCheckOut(pass.id) }) { Text("Mark Exit / Check-Out") }
                            } else Spacer(Modifier.width(1.dp))
                            IconButton(onClick = { onDelete(pass.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var passType by remember { mutableStateOf(GatePassType.VISITOR) }
        var visitorName by remember { mutableStateOf("") }
        var visitorPhone by remember { mutableStateOf("") }
        var company by remember { mutableStateOf("") }
        var purpose by remember { mutableStateOf("") }
        var vehicleNo by remember { mutableStateOf("") }
        var hostName by remember { mutableStateOf("") }
        var hostPhone by remember { mutableStateOf("") }
        var photoPath by remember { mutableStateOf("") }
        var branch by remember { mutableStateOf(branches.firstOrNull()) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = Color.White,
            title = { Text("Create Gate Pass") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GatePassType.entries) { t ->
                            FilterChip(selected = passType == t, onClick = { passType = t }, label = { Text(t.label) })
                        }
                    }
                    OutlinedTextField(value = visitorName, onValueChange = { visitorName = it }, label = { Text("Visitor / Driver Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = visitorPhone, onValueChange = { visitorPhone = it }, label = { Text("Visitor Mobile *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company / Vendor (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = purpose, onValueChange = { purpose = it }, label = { Text("Purpose / Material Details *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vehicleNo, onValueChange = { vehicleNo = it.uppercase() }, label = { Text("Vehicle No (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hostName, onValueChange = { hostName = it }, label = { Text("Meeting Person Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hostPhone, onValueChange = { hostPhone = it }, label = { Text("Meeting Person WhatsApp No *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (branches.isNotEmpty()) {
                        PickerDropdownField(
                            label = "Branch",
                            selectedLabel = branch?.name ?: "Select Branch",
                            items = branches,
                            itemLabel = { it.name },
                            onSelect = { branch = it }
                        )
                    }
                    PhotoCaptureField(
                        label = "Visitor Photo",
                        photoPath = photoPath,
                        folder = "docs",
                        prefix = "visitor",
                        onPhotoChanged = { photoPath = it },
                        onError = onShowMessage
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                    onClick = {
                        if (visitorName.isNotBlank() && hostName.isNotBlank() && hostPhone.isNotBlank()) {
                            val code = "GP-${(1000..9999).random()}"
                            val gp = GatePass(
                                passCode = code,
                                passType = passType.name,
                                visitorName = visitorName,
                                visitorPhone = visitorPhone,
                                company = company,
                                purpose = purpose.ifBlank { passType.label },
                                vehicleNo = vehicleNo,
                                hostName = hostName,
                                hostPhone = hostPhone,
                                branchId = branch?.id.orEmpty(),
                                branchName = branch?.name ?: "Main Site",
                                timeInMs = System.currentTimeMillis(),
                                approvalStatus = ApprovalStatus.PENDING.name,
                                photoPath = photoPath
                            )
                            onCreatePass(gp, true)
                            showCreate = false
                        } else {
                            onShowMessage("Fill Visitor Name, Meeting Person & WhatsApp No.")
                        }
                    }
                ) { Text("Save & Send WhatsApp") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}
