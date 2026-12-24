package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActiveSessionRole
import com.example.data.ApprovalStatus
import com.example.data.Branch
import com.example.data.SiteVisit
import com.example.data.VisitChecklistItem
import com.example.data.VisitStatus
import com.example.data.formatDateTime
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
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.TealSoft
import com.example.ui.theme.TealWater
import com.example.util.GpsReading
import com.example.util.LocationHelper
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SiteVisitScreen(
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    checklists: List<VisitChecklistItem>,
    visits: List<SiteVisit>,
    onStartVisit: (SiteVisit) -> Unit,
    onCompleteVisit: (
        visit: SiteVisit,
        endOdometerKm: Double,
        endPhotoPath: String,
        endLat: Double,
        endLng: Double,
        checklistResults: List<String>,
        remarks: String
    ) -> Unit,
    onDeleteVisit: (String) -> Unit,
    onAddChecklistItem: (VisitChecklistItem) -> Unit,
    onDeleteChecklistItem: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeVisitToEnd by remember { mutableStateOf<SiteVisit?>(null) }
    var showAddChecklist by remember { mutableStateOf(false) }

    val totalKm = remember(visits) { visits.sumOf { it.distanceKm } }
    val inProgressCount = remember(visits) { visits.count { it.visitStatus == VisitStatus.IN_PROGRESS.name } }

    // Start Visit form state
    var selectedBranch by remember(branches, activeRole) {
        mutableStateOf(
            if (activeRole.isBranchRestricted) branches.firstOrNull { it.id == activeRole.assignedBranchId }
            else branches.firstOrNull()
        )
    }
    var visitorName by remember { mutableStateOf("") }
    var purpose by remember { mutableStateOf("Routine Branch Inspection") }
    var startMeterText by remember { mutableStateOf("") }
    var startPhotoPath by remember { mutableStateOf("") }
    var startGps by remember { mutableStateOf<GpsReading?>(null) }
    var isLocating by remember { mutableStateOf(false) }

    val fetchStartGps: () -> Unit = {
        scope.launch {
            isLocating = true
            LocationHelper.fetchCurrentLocation(context)
                .onSuccess { startGps = it }
                .onFailure { onShowMessage(it.message ?: "GPS unavailable") }
            isLocating = false
        }
    }
    val locPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) fetchStartGps() else onShowMessage("Location permission denied.")
    }

    val branchChecklistCount = remember(checklists, selectedBranch) {
        val bid = selectedBranch?.id.orEmpty()
        checklists.count { bid.isBlank() || it.branchId == bid || it.branchId.isBlank() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Visits & KM") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Checklists (${checklists.size})") })
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiTile(
                            label = "Total Visits",
                            value = visits.size.toString(),
                            icon = Icons.Outlined.DirectionsCar,
                            accent = SapphirePrimary,
                            accentBg = SapphireSoft,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            label = "In Progress",
                            value = inProgressCount.toString(),
                            icon = Icons.Outlined.Flag,
                            accent = AmberWarning,
                            accentBg = AmberSoft,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            label = "Auto KM",
                            value = String.format(Locale.US, "%.1f", totalKm),
                            icon = Icons.Outlined.Route,
                            accent = EmeraldSuccess,
                            accentBg = EmeraldSoft,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (activeRole.canAddOrEdit) {
                    item {
                        ErpCard {
                            SectionHeader("Start Site Visit", "Log start meter reading, photo & live GPS")
                            Spacer(Modifier.height(8.dp))
                            if (branches.isNotEmpty()) {
                                PickerDropdownField(
                                    label = "Branch to Visit",
                                    selectedLabel = selectedBranch?.name ?: "Select Branch",
                                    items = if (activeRole.isBranchRestricted) listOfNotNull(selectedBranch) else branches,
                                    itemLabel = { it.name },
                                    onSelect = { selectedBranch = it }
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = visitorName,
                                    onValueChange = { visitorName = it },
                                    label = { Text("Officer / Visitor *") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = startMeterText,
                                    onValueChange = { startMeterText = it },
                                    label = { Text("Start Meter (KM) *") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = purpose,
                                onValueChange = { purpose = it },
                                label = { Text("Visit Purpose") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    if (LocationHelper.hasLocationPermission(context)) fetchStartGps()
                                    else locPerm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                },
                                enabled = !isLocating,
                                modifier = Modifier.fillMaxWidth().testTag("visit_start_gps_button")
                            ) {
                                if (isLocating) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    startGps?.let { "GPS: ${LocationHelper.formatCoords(it.latitude, it.longitude)}" }
                                        ?: "Capture Start Live GPS"
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            PhotoCaptureField(
                                label = "Start Odometer Photo",
                                photoPath = startPhotoPath,
                                folder = "site_visits",
                                prefix = "visit_start_meter",
                                onPhotoChanged = { startPhotoPath = it },
                                onError = onShowMessage
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "$branchChecklistCount checklist item(s) linked to this branch will appear on End Visit.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val startKm = startMeterText.toDoubleOrNull()
                                    if (visitorName.isBlank() || startKm == null) {
                                        onShowMessage("Enter officer name and valid start meter reading.")
                                        return@Button
                                    }
                                    onStartVisit(
                                        SiteVisit(
                                            branchId = selectedBranch?.id ?: activeRole.assignedBranchId,
                                            branchName = selectedBranch?.name ?: activeRole.assignedBranchName.ifBlank { "Site" },
                                            visitorName = visitorName.trim(),
                                            purpose = purpose.trim(),
                                            startOdometerKm = startKm,
                                            startPhotoPath = startPhotoPath,
                                            startLat = startGps?.latitude ?: 0.0,
                                            startLng = startGps?.longitude ?: 0.0
                                        )
                                    )
                                    visitorName = ""
                                    startMeterText = ""
                                    startPhotoPath = ""
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("start_site_visit_button")
                            ) {
                                Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Start Site Visit")
                            }
                        }
                    }
                }

                item {
                    SectionHeader("Site Visit Log", "${visits.size} records · ${String.format(Locale.US, "%.1f", totalKm)} km total")
                }

                if (visits.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Route,
                            title = "No site visits logged",
                            body = "Start a visit with meter reading to auto-calculate distance KM and verify branch checklists."
                        )
                    }
                } else {
                    items(visits, key = { it.id }) { visit ->
                        val isActive = visit.visitStatus == VisitStatus.IN_PROGRESS.name
                        val hasStartCoords = visit.startLat != 0.0 || visit.startLng != 0.0
                        val checkedCount = visit.checklistResults.count { it.startsWith("✓") }

                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("${visit.branchName} · ${visit.visitorName}", style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                                    if (visit.purpose.isNotBlank()) {
                                        Text(visit.purpose, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    }
                                    Text("Started: ${formatDateTime(visit.startTimeMs)}", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                    if (isActive) {
                                        Text(
                                            "Start Meter: ${String.format(Locale.US, "%.1f", visit.startOdometerKm)} km",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TealWater
                                        )
                                    } else {
                                        Text(
                                            "Meter: ${String.format(Locale.US, "%.1f", visit.startOdometerKm)} → ${String.format(Locale.US, "%.1f", visit.endOdometerKm)} km (${String.format(Locale.US, "%.1f", visit.distanceKm)} km)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = EmeraldSuccess
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                        if (!isActive) {
                                            StatusPill(
                                                text = "${String.format(Locale.US, "%.1f", visit.distanceKm)} km",
                                                color = TealWater,
                                                background = TealSoft
                                            )
                                        }
                                        if (visit.checklistResults.isNotEmpty()) {
                                            StatusPill(
                                                text = "Checklist $checkedCount/${visit.checklistResults.size}",
                                                color = SapphirePrimary,
                                                background = SapphireSoft
                                            )
                                        }
                                    }
                                }
                                StatusPill(
                                    text = if (isActive) "Active" else ApprovalStatus.fromRaw(visit.approvalStatus).label,
                                    color = when {
                                        isActive -> AmberWarning
                                        visit.approvalStatus == ApprovalStatus.APPROVED.name -> EmeraldSuccess
                                        visit.approvalStatus == ApprovalStatus.DECLINED.name -> CrimsonAlert
                                        else -> SapphirePrimary
                                    },
                                    background = when {
                                        isActive -> AmberSoft
                                        visit.approvalStatus == ApprovalStatus.APPROVED.name -> EmeraldSoft
                                        visit.approvalStatus == ApprovalStatus.DECLINED.name -> CrimsonSoft
                                        else -> SapphireSoft
                                    }
                                )
                            }
                            if (visit.remarks.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("Remarks: ${visit.remarks}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (isActive && activeRole.canAddOrEdit) {
                                        Button(
                                            onClick = { activeVisitToEnd = visit },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("end_visit_button_${visit.id}")
                                        ) {
                                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("End Visit & Checklist")
                                        }
                                    }
                                    if (hasStartCoords) {
                                        IconButton(onClick = {
                                            LocationHelper.openInGoogleMaps(context, visit.startLat, visit.startLng, visit.branchName)
                                        }) {
                                            Icon(Icons.Outlined.Map, contentDescription = "Open GPS on Google Maps", tint = SapphirePrimary)
                                        }
                                    }
                                }
                                if (activeRole.canAddOrEdit) {
                                    IconButton(onClick = { onDeleteVisit(visit.id) }) {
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
                        title = "Branch Visit Checklists",
                        subtitle = "Customize inspection items per branch",
                        trailing = if (activeRole.canAddOrEdit) {
                            {
                                OutlinedButton(
                                    onClick = { showAddChecklist = true },
                                    modifier = Modifier.testTag("add_checklist_item_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Item")
                                }
                            }
                        } else null
                    )
                }

                if (checklists.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Checklist,
                            title = "No checklist items yet",
                            body = "Add items like Guard Uniform Check, Fire Extinguisher, Register Audit, or CCTV Status."
                        )
                    }
                } else {
                    items(checklists, key = { it.id }) { item ->
                        ErpCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(item.branchName.ifBlank { "All Branches" }, SapphirePrimary, SapphireSoft)
                                        if (item.required) {
                                            StatusPill("Required", AmberWarning, AmberSoft)
                                        }
                                    }
                                }
                                if (activeRole.canAddOrEdit) {
                                    IconButton(onClick = { onDeleteChecklistItem(item.id) }) {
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

    activeVisitToEnd?.let { visit ->
        val applicableItems = remember(checklists, visit.branchId) {
            checklists.filter { it.branchId == visit.branchId || it.branchId.isBlank() }
        }
        val checkedStates = remember(visit.id, applicableItems) {
            mutableStateListOf<Boolean>().apply { repeat(applicableItems.size) { add(true) } }
        }
        var endMeterText by remember(visit.id) { mutableStateOf("") }
        var endPhotoPath by remember(visit.id) { mutableStateOf("") }
        var endGps by remember(visit.id) { mutableStateOf<GpsReading?>(null) }
        var endRemarks by remember(visit.id) { mutableStateOf("") }
        var endLocating by remember(visit.id) { mutableStateOf(false) }

        val endKmVal = endMeterText.toDoubleOrNull()
        val autoKm = if (endKmVal != null && endKmVal >= visit.startOdometerKm) {
            endKmVal - visit.startOdometerKm
        } else 0.0

        val doEndGps: () -> Unit = {
            scope.launch {
                endLocating = true
                LocationHelper.fetchCurrentLocation(context)
                    .onSuccess { endGps = it }
                    .onFailure { onShowMessage(it.message ?: "GPS unavailable") }
                endLocating = false
            }
        }
        val endPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
            val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (granted) doEndGps()
        }

        AlertDialog(
            onDismissRequest = { activeVisitToEnd = null },
            containerColor = Color.White,
            title = { Text("End Visit · ${visit.branchName}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Start Meter: ${String.format(Locale.US, "%.1f", visit.startOdometerKm)} km",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                    OutlinedTextField(
                        value = endMeterText,
                        onValueChange = { endMeterText = it },
                        label = { Text("End Meter Reading (KM) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    StatusPill(
                        text = "Auto Distance: ${String.format(Locale.US, "%.2f", autoKm)} km",
                        color = if (endKmVal != null && endKmVal >= visit.startOdometerKm) EmeraldSuccess else AmberWarning,
                        background = if (endKmVal != null && endKmVal >= visit.startOdometerKm) EmeraldSoft else AmberSoft
                    )
                    OutlinedButton(
                        onClick = {
                            if (LocationHelper.hasLocationPermission(context)) doEndGps()
                            else endPerm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        },
                        enabled = !endLocating,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(endGps?.let { "GPS Locked: ${LocationHelper.formatCoords(it.latitude, it.longitude)}" } ?: "Capture End Live GPS")
                    }
                    PhotoCaptureField(
                        label = "End Odometer Photo",
                        photoPath = endPhotoPath,
                        folder = "site_visits",
                        prefix = "visit_end_meter",
                        onPhotoChanged = { endPhotoPath = it },
                        onError = onShowMessage
                    )
                    if (applicableItems.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Branch Visit Checklist", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                        applicableItems.forEachIndexed { idx, item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = checkedStates.getOrElse(idx) { false },
                                    onCheckedChange = { checkedStates[idx] = it }
                                )
                                Text(item.title, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = endRemarks,
                        onValueChange = { endRemarks = it },
                        label = { Text("Visit Summary / Remarks") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (endKmVal == null || endKmVal < visit.startOdometerKm) {
                            onShowMessage("End meter reading must be >= start meter reading (${visit.startOdometerKm}).")
                            return@Button
                        }
                        val results = applicableItems.mapIndexed { idx, item ->
                            val mark = if (checkedStates.getOrElse(idx) { false }) "✓" else "✗"
                            "$mark ${item.title}"
                        }
                        onCompleteVisit(
                            visit,
                            endKmVal,
                            endPhotoPath,
                            endGps?.latitude ?: 0.0,
                            endGps?.longitude ?: 0.0,
                            results,
                            endRemarks
                        )
                        activeVisitToEnd = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess)
                ) { Text("Complete & Submit") }
            },
            dismissButton = { TextButton(onClick = { activeVisitToEnd = null }) { Text("Cancel") } }
        )
    }

    if (showAddChecklist) {
        var title by remember { mutableStateOf("") }
        var branch by remember { mutableStateOf(branches.firstOrNull()) }
        var required by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddChecklist = false },
            containerColor = Color.White,
            title = { Text("Add Visit Checklist Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Checklist Item Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (branches.isNotEmpty()) {
                        PickerDropdownField(
                            label = "Assign to Branch",
                            selectedLabel = branch?.name ?: "All Branches",
                            items = listOf(Branch(id = "", name = "All Branches")) + branches,
                            itemLabel = { it.name },
                            onSelect = { branch = if (it.id.isBlank()) null else it }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = required, onCheckedChange = { required = it })
                        Text("Mark as Required Check", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onAddChecklistItem(
                            VisitChecklistItem(
                                branchId = branch?.id.orEmpty(),
                                branchName = branch?.name ?: "All Branches",
                                title = title.trim(),
                                required = required
                            )
                        )
                        showAddChecklist = false
                    }
                }) { Text("Save Item") }
            },
            dismissButton = { TextButton(onClick = { showAddChecklist = false }) { Text("Cancel") } }
        )
    }
}
