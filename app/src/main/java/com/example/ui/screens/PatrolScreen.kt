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
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveSessionRole
import com.example.data.Branch
import com.example.data.PatrolArea
import com.example.data.PatrolLog
import com.example.data.PatrolStatus
import com.example.data.formatDateTime
import com.example.data.todayDateKey
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.PhotoCaptureField
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900

@Composable
fun PatrolScreen(
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    areas: List<PatrolArea>,
    logs: List<PatrolLog>,
    onAddArea: (PatrolArea) -> Unit,
    onDeleteArea: (String) -> Unit,
    onLogCheckIn: (PatrolLog) -> Unit,
    onDeleteLog: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddArea by remember { mutableStateOf(false) }

    var selectedArea by remember(areas) { mutableStateOf(areas.firstOrNull()) }
    var guardName by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var photoPath by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(PatrolStatus.VERIFIED) }

    val today = todayDateKey()

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Patrol Logs") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Areas (${areas.size})") })
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeRole.canAddOrEdit) {
                    item {
                        ErpCard {
                            SectionHeader("Log Night Patrol Check-In", "Verify located checkpoints with photo proof")
                            Spacer(Modifier.height(8.dp))
                            PickerDropdownField(
                                label = "Checkpoint Area",
                                selectedLabel = selectedArea?.name ?: "Add areas in Areas tab first",
                                items = areas,
                                itemLabel = { "${it.code} · ${it.name} (${it.branchName})" },
                                onSelect = { selectedArea = it }
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = guardName,
                                onValueChange = { guardName = it },
                                label = { Text("Guard / Patrol Officer Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = status == PatrolStatus.VERIFIED,
                                    onClick = { status = PatrolStatus.VERIFIED },
                                    label = { Text("All Clear") }
                                )
                                FilterChip(
                                    selected = status == PatrolStatus.ISSUE_REPORTED,
                                    onClick = { status = PatrolStatus.ISSUE_REPORTED },
                                    label = { Text("Issue Found") }
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = remarks,
                                onValueChange = { remarks = it },
                                label = { Text("Observation / Remarks") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            PhotoCaptureField(
                                label = "Checkpoint Proof Photo",
                                photoPath = photoPath,
                                folder = "docs",
                                prefix = "patrol",
                                onPhotoChanged = { photoPath = it },
                                onError = onShowMessage
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val area = selectedArea
                                    if (area == null) {
                                        onShowMessage("Add at least one patrol area first.")
                                    } else {
                                        onLogCheckIn(
                                            PatrolLog(
                                                areaId = area.id,
                                                areaName = area.name,
                                                branchId = area.branchId,
                                                branchName = area.branchName,
                                                guardName = guardName.ifBlank { activeRole.label },
                                                shiftName = "Night Shift",
                                                status = status.name,
                                                remarks = remarks,
                                                photoPath = photoPath
                                            )
                                        )
                                        remarks = ""
                                        photoPath = ""
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("patrol_checkin_button")
                            ) {
                                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Submit Patrol Check-In")
                            }
                        }
                    }
                }

                item {
                    SectionHeader("Patrol History", "${logs.count { it.dateKey == today }} check-ins today")
                }

                if (logs.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Nightlight,
                            title = "No patrol check-ins yet",
                            body = "Select a checkpoint area and log your night round."
                        )
                    }
                } else {
                    items(logs, key = { it.id }) { log ->
                        val isIssue = log.status == PatrolStatus.ISSUE_REPORTED.name
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(log.areaName, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                    Text("${log.branchName} · Guard: ${log.guardName}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    Text(formatDateTime(log.checkInMs), style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                    if (log.remarks.isNotBlank()) {
                                        Text(log.remarks, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    }
                                    if (log.photoPath.isNotBlank()) {
                                        Text("Photo proof attached", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                                    }
                                }
                                StatusPill(
                                    text = if (isIssue) "Issue" else "Verified",
                                    color = if (isIssue) AmberWarning else EmeraldSuccess,
                                    background = if (isIssue) AmberSoft else EmeraldSoft
                                )
                            }
                            if (activeRole.canAddOrEdit) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    IconButton(onClick = { onDeleteLog(log.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Patrol Located Areas",
                        subtitle = "Add or remove multiple night patrolling zones",
                        trailing = if (activeRole.canAddOrEdit) {
                            {
                                OutlinedButton(onClick = { showAddArea = true }, modifier = Modifier.testTag("add_patrol_area_button")) {
                                    Icon(Icons.Outlined.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Area")
                                }
                            }
                        } else null
                    )
                }

                if (areas.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.AddLocationAlt,
                            title = "No checkpoints added",
                            body = "Add multiple located areas such as Main Gate, Parking, Generator Yard, and Perimeter."
                        )
                    }
                } else {
                    items(areas, key = { it.id }) { area ->
                        val todayRounds = logs.count { it.areaId == area.id && it.dateKey == today }
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(area.code, SapphirePrimary, SapphireSoft)
                                        Text(area.name, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                    }
                                    Text(area.branchName, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    Text(
                                        "Today: $todayRounds / ${area.expectedRounds} rounds",
                                        style = MonoCodeStyle,
                                        color = if (todayRounds >= area.expectedRounds) EmeraldSuccess else SlateNavy900
                                    )
                                }
                                if (activeRole.canAddOrEdit) {
                                    IconButton(onClick = { onDeleteArea(area.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddArea) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("CP-${areas.size + 1}") }
        var desc by remember { mutableStateOf("") }
        var rounds by remember { mutableStateOf("4") }
        var branch by remember { mutableStateOf(branches.firstOrNull()) }

        AlertDialog(
            onDismissRequest = { showAddArea = false },
            containerColor = Color.White,
            title = { Text("Add Patrol Area") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Area / Checkpoint Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = rounds, onValueChange = { rounds = it.filter(Char::isDigit) }, label = { Text("Rounds/Night") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    if (branches.isNotEmpty()) {
                        PickerDropdownField(
                            label = "Branch",
                            selectedLabel = branch?.name ?: "Select Branch",
                            items = branches,
                            itemLabel = { it.name },
                            onSelect = { branch = it }
                        )
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Location Description") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onAddArea(
                            PatrolArea(
                                name = name,
                                code = code,
                                branchId = branch?.id.orEmpty(),
                                branchName = branch?.name ?: "Main Site",
                                description = desc,
                                expectedRounds = rounds.toLongOrNull() ?: 4L
                            )
                        )
                        showAddArea = false
                    }
                }) { Text("Add Area") }
            },
            dismissButton = { TextButton(onClick = { showAddArea = false }) { Text("Cancel") } }
        )
    }
}
