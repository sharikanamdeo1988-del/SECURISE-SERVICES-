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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.data.TankerLog
import com.example.data.WaterLevelStatus
import com.example.data.WaterMotorLog
import com.example.data.WaterSchedule
import com.example.data.currentTimeLabel
import com.example.data.formatDateTime
import com.example.data.todayDateKey
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.KpiTile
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
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.TealSoft
import com.example.ui.theme.TealWater

@Composable
fun WaterScreen(
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    tankers: List<TankerLog>,
    waterLogs: List<WaterMotorLog>,
    schedules: List<WaterSchedule>,
    onAddTanker: (TankerLog) -> Unit,
    onTankerTimeOut: (String) -> Unit,
    onDeleteTanker: (String) -> Unit,
    onAddWaterLog: (WaterMotorLog) -> Unit,
    onStopMotor: (WaterMotorLog) -> Unit,
    onDeleteWaterLog: (String) -> Unit,
    onAddSchedule: (WaterSchedule) -> Unit,
    onToggleSchedule: (String, Boolean) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddTanker by remember { mutableStateOf(false) }
    var showAddSchedule by remember { mutableStateOf(false) }
    val today = todayDateKey()

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Tankers") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Level & Motor") })
        }

        if (selectedTab == 0) {
            val todayList = tankers.filter { it.dateKey == today }
            val totalLiters = todayList.sumOf { it.capacityLiters }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile("Today Trips", todayList.size.toString(), Icons.Outlined.LocalShipping, TealWater, TealSoft, Modifier.weight(1f))
                        KpiTile("Total Volume", "%,d L".format(totalLiters), Icons.Outlined.WaterDrop, EmeraldSuccess, EmeraldSoft, Modifier.weight(1f))
                    }
                }
                item {
                    SectionHeader(
                        title = "Daily Water Tankers",
                        subtitle = "Auto Time-In & automatic trip counting",
                        trailing = if (activeRole.canAddOrEdit) {
                            {
                                Button(
                                    onClick = { showAddTanker = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = TealWater),
                                    modifier = Modifier.testTag("add_tanker_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Tanker")
                                }
                            }
                        } else null
                    )
                }

                if (tankers.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.LocalShipping,
                            title = "No tankers logged yet",
                            body = "Tap Add Tanker to capture photo, capacity, vendor & auto Time-In."
                        )
                    }
                } else {
                    items(tankers, key = { it.id }) { t ->
                        val active = t.timeOutMs == 0L
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill("Trip #${t.tripNumber}", TealWater, TealSoft)
                                        Text(t.vehicleNo, style = MonoCodeStyle, color = SlateNavy900)
                                    }
                                    Text("${t.vendorName} · %,d L".format(t.capacityLiters), style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                    Text("${t.branchName} · In: ${formatDateTime(t.timeInMs)}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    if (!active) {
                                        Text("Out: ${formatDateTime(t.timeOutMs)}", style = MaterialTheme.typography.bodySmall, color = EmeraldSuccess)
                                    }
                                    if (t.photoPath.isNotBlank()) {
                                        Text("Tanker photo attached", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                                    }
                                }
                                StatusPill(
                                    text = if (active) "Inside" else "Completed",
                                    color = if (active) AmberWarning else EmeraldSuccess,
                                    background = if (active) AmberSoft else EmeraldSoft
                                )
                            }
                            if (activeRole.canAddOrEdit) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (active) {
                                        OutlinedButton(onClick = { onTankerTimeOut(t.id) }) {
                                            Text("Mark Time-Out")
                                        }
                                    } else Spacer(Modifier.width(1.dp))
                                    IconButton(onClick = { onDeleteTanker(t.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            var levelSlider by remember { mutableFloatStateOf(60f) }
            var assistantName by remember { mutableStateOf("") }
            var remarks by remember { mutableStateOf("") }
            var branch by remember(branches) { mutableStateOf(branches.firstOrNull()) }

            val derivedStatus = when {
                levelSlider < 25f -> WaterLevelStatus.LOW
                levelSlider < 85f -> WaterLevelStatus.NORMAL
                levelSlider < 98f -> WaterLevelStatus.FULL
                else -> WaterLevelStatus.OVERFLOW
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeRole.canAddOrEdit) {
                    item {
                        ErpCard {
                            SectionHeader("Assistant Water Level & Motor", "Time check: ${currentTimeLabel()}")
                            Spacer(Modifier.height(6.dp))
                            if (branches.isNotEmpty()) {
                                PickerDropdownField(
                                    label = "Branch",
                                    selectedLabel = branch?.name ?: "Select Branch",
                                    items = branches,
                                    itemLabel = { it.name },
                                    onSelect = { branch = it }
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Tank Water Level: ${levelSlider.toInt()}%", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                StatusPill(
                                    derivedStatus.label,
                                    color = if (derivedStatus == WaterLevelStatus.LOW || derivedStatus == WaterLevelStatus.OVERFLOW) CrimsonAlert else TealWater,
                                    background = if (derivedStatus == WaterLevelStatus.LOW || derivedStatus == WaterLevelStatus.OVERFLOW) CrimsonSoft else TealSoft
                                )
                            }
                            Slider(value = levelSlider, onValueChange = { levelSlider = it }, valueRange = 0f..100f)
                            OutlinedTextField(
                                value = assistantName,
                                onValueChange = { assistantName = it },
                                label = { Text("Assistant Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = remarks,
                                onValueChange = { remarks = it },
                                label = { Text("Remarks (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        onAddWaterLog(
                                            WaterMotorLog(
                                                branchId = branch?.id.orEmpty(),
                                                branchName = branch?.name ?: "Main Site",
                                                checkTimeLabel = currentTimeLabel(),
                                                levelPercent = levelSlider.toLong(),
                                                levelStatus = derivedStatus.name,
                                                assistantName = assistantName.ifBlank { activeRole.label },
                                                remarks = remarks
                                            )
                                        )
                                        remarks = ""
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Log Level Only")
                                }
                                Button(
                                    onClick = {
                                        onAddWaterLog(
                                            WaterMotorLog(
                                                branchId = branch?.id.orEmpty(),
                                                branchName = branch?.name ?: "Main Site",
                                                checkTimeLabel = currentTimeLabel(),
                                                levelPercent = levelSlider.toLong(),
                                                levelStatus = derivedStatus.name,
                                                motorStartMs = System.currentTimeMillis(),
                                                assistantName = assistantName.ifBlank { activeRole.label },
                                                remarks = remarks
                                            )
                                        )
                                        remarks = ""
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = TealWater),
                                    modifier = Modifier.weight(1f).testTag("start_motor_button")
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Start Motor")
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Scheduled Pump Operations",
                        trailing = if (activeRole.canAddOrEdit) {
                            {
                                OutlinedButton(onClick = { showAddSchedule = true }) {
                                    Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Time")
                                }
                            }
                        } else null
                    )
                }

                if (schedules.isEmpty()) {
                    item {
                        ErpCard {
                            Text("No pump schedules set yet. Add Morning/Evening run windows.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                    }
                } else {
                    items(schedules, key = { it.id }) { s ->
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.label, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                    Text("${s.startTime} – ${s.endTime} · ${s.branchName}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                }
                                if (activeRole.canAddOrEdit) {
                                    Switch(checked = s.enabled, onCheckedChange = { onToggleSchedule(s.id, it) })
                                    IconButton(onClick = { onDeleteSchedule(s.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }

                item { SectionHeader("Water & Motor Runtime Logs", "${waterLogs.size} checks") }

                items(waterLogs, key = { it.id }) { w ->
                    val motorRunning = w.motorStartMs > 0L && w.motorEndMs == 0L
                    ErpCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${w.branchName} · Level ${w.levelPercent}%", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                Text("Check: ${w.checkTimeLabel} · By: ${w.assistantName}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                if (w.motorStartMs > 0L) {
                                    Text(
                                        if (motorRunning) "Motor started ${formatDateTime(w.motorStartMs)}"
                                        else "Runtime: ${w.motorRuntimeMinutes} min",
                                        style = MonoCodeStyle,
                                        color = if (motorRunning) TealWater else EmeraldSuccess
                                    )
                                }
                            }
                            StatusPill(
                                text = if (motorRunning) "RUNNING" else w.levelStatus,
                                color = if (motorRunning) TealWater else SlateNavy900,
                                background = if (motorRunning) TealSoft else EmeraldSoft
                            )
                        }
                        if (activeRole.canAddOrEdit) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (motorRunning) {
                                    Button(
                                        onClick = { onStopMotor(w) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Stop Motor & Calculate")
                                    }
                                } else Spacer(Modifier.width(1.dp))
                                IconButton(onClick = { onDeleteWaterLog(w.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddTanker) {
        val autoTimeIn = remember { System.currentTimeMillis() }
        val nextTrip = remember(tankers, today) { (tankers.count { it.dateKey == today } + 1).toLong() }
        var vehicleNo by remember { mutableStateOf("") }
        var vendorName by remember { mutableStateOf("") }
        var capacity by remember { mutableStateOf("10000") }
        var driver by remember { mutableStateOf("") }
        var remarks by remember { mutableStateOf("") }
        var photoPath by remember { mutableStateOf("") }
        var branch by remember { mutableStateOf(branches.firstOrNull()) }

        AlertDialog(
            onDismissRequest = { showAddTanker = false },
            containerColor = Color.White,
            title = { Text("Add Water Tanker (Trip #$nextTrip)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill("Auto Time-In: ${formatDateTime(autoTimeIn)}", TealWater, TealSoft)
                    OutlinedTextField(value = vehicleNo, onValueChange = { vehicleNo = it.uppercase() }, label = { Text("Vehicle No (e.g. DL01AB1234)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vendorName, onValueChange = { vendorName = it }, label = { Text("Vendor Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = capacity, onValueChange = { capacity = it.filter(Char::isDigit) }, label = { Text("Capacity (L)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = driver, onValueChange = { driver = it }, label = { Text("Driver") }, singleLine = true, modifier = Modifier.weight(1f))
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
                    OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    PhotoCaptureField(
                        label = "Tanker Photo",
                        photoPath = photoPath,
                        folder = "docs",
                        prefix = "tanker",
                        onPhotoChanged = { photoPath = it },
                        onError = onShowMessage
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (vehicleNo.isNotBlank() && vendorName.isNotBlank()) {
                        onAddTanker(
                            TankerLog(
                                vehicleNo = vehicleNo,
                                vendorName = vendorName,
                                capacityLiters = capacity.toLongOrNull() ?: 10000L,
                                branchId = branch?.id.orEmpty(),
                                branchName = branch?.name ?: "Main Site",
                                dateKey = today,
                                timeInMs = autoTimeIn,
                                driverName = driver,
                                tripNumber = nextTrip,
                                remarks = remarks,
                                photoPath = photoPath
                            )
                        )
                        showAddTanker = false
                    }
                }) { Text("Save Tanker") }
            },
            dismissButton = { TextButton(onClick = { showAddTanker = false }) { Text("Cancel") } }
        )
    }

    if (showAddSchedule) {
        var label by remember { mutableStateOf("") }
        var start by remember { mutableStateOf("06:00") }
        var end by remember { mutableStateOf("07:30") }
        var branch by remember { mutableStateOf(branches.firstOrNull()) }

        AlertDialog(
            onDismissRequest = { showAddSchedule = false },
            containerColor = Color.White,
            title = { Text("Add Motor Schedule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Schedule Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("Start") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("End") }, singleLine = true, modifier = Modifier.weight(1f))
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
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (label.isNotBlank()) {
                        onAddSchedule(
                            WaterSchedule(
                                branchId = branch?.id.orEmpty(),
                                branchName = branch?.name ?: "Main Site",
                                label = label,
                                startTime = start,
                                endTime = end,
                                enabled = true
                            )
                        )
                        showAddSchedule = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddSchedule = false }) { Text("Cancel") } }
        )
    }
}
