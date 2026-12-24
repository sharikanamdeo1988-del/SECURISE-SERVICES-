package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.GppBad
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.ActiveSessionRole
import com.example.data.Branch
import com.example.data.RegisteredVehicle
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
import com.example.util.PlateMatcher
import com.example.util.PlateVerificationResult
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun VehicleVerifyScreen(
    activeRole: ActiveSessionRole,
    branches: List<Branch>,
    vehicles: List<RegisteredVehicle>,
    onAddVehicle: (RegisteredVehicle) -> Unit,
    onDeleteVehicle: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showAdd by remember { mutableStateOf(false) }
    var isScanning by remember { mutableStateOf(false) }
    var manualPlate by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<PlateVerificationResult?>(null) }
    var pendingFile by remember { mutableStateOf<File?>(null) }

    fun runOcr(uri: Uri) {
        isScanning = true
        result = null
        scope.launch {
            val res = PlateMatcher.verifyImage(context, uri, vehicles)
            isScanning = false
            res.onSuccess {
                result = it
                if (it.detectedText.isBlank()) {
                    onShowMessage("No clear text found on photo. Try closer angle or check manually.")
                }
            }.onFailure {
                onShowMessage("OCR scan failed: ${it.localizedMessage ?: "Try another photo"}")
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingFile
        if (ok && file != null && file.exists()) runOcr(Uri.fromFile(file))
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val (file, uri) = ExternalActions.createCameraOutputUri(context, "vehicle")
            pendingFile = file
            cameraLauncher.launch(uri)
        } else {
            onShowMessage("Camera permission required to click live vehicle photo.")
        }
    }
    val pickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runOcr(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ErpCard {
                SectionHeader(
                    "Live Vehicle Verification",
                    "Click a live photo to OCR the number plate & verify against allowed vehicles"
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                val (file, uri) = ExternalActions.createCameraOutputUri(context, "vehicle")
                                pendingFile = file
                                cameraLauncher.launch(uri)
                            } else {
                                permLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        enabled = !isScanning,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("verify_vehicle_camera_button")
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Live Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isScanning,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualPlate,
                        onValueChange = { manualPlate = it.uppercase() },
                        label = { Text("Or enter plate manually") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (manualPlate.isNotBlank()) {
                                result = PlateMatcher.verifyManualPlate(manualPlate, vehicles)
                            }
                        },
                        modifier = Modifier.height(52.dp)
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = "Verify")
                    }
                }

                if (isScanning) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Reading number plate with on-device OCR...", style = MaterialTheme.typography.bodySmall)
                    }
                }

                result?.let { r ->
                    Spacer(Modifier.height(12.dp))
                    val matched = r.matchedVehicle
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (matched != null) EmeraldSoft else CrimsonSoft,
                        border = BorderStroke(1.5.dp, if (matched != null) EmeraldSuccess else CrimsonAlert),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    if (matched != null) Icons.Outlined.Verified else Icons.Outlined.GppBad,
                                    contentDescription = null,
                                    tint = if (matched != null) EmeraldSuccess else CrimsonAlert
                                )
                                Text(
                                    if (matched != null) {
                                        if (r.exactMatch) "REGISTERED & ALLOWED" else "CLOSE MATCH — VERIFY"
                                    } else "NOT REGISTERED",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (matched != null) EmeraldSuccess else CrimsonAlert
                                )
                            }
                            if (matched != null) {
                                Text("Plate: ${matched.plateNumber}", style = MonoCodeStyle, color = SlateNavy900)
                                Text("Owner: ${matched.ownerName} · ${matched.vehicleType}", style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                                Text("Branch: ${matched.branchName}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            } else {
                                Text(
                                    "Detected text: ${r.detectedText.ifBlank { "None" }.take(120)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateNavy900
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Registered Allowed Vehicles",
                subtitle = "${vehicles.size} authorized vehicles in system",
                trailing = if (activeRole.canAddOrEdit) {
                    {
                        OutlinedButton(onClick = { showAdd = true }, modifier = Modifier.testTag("add_vehicle_button")) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Vehicle")
                        }
                    }
                } else null
            )
        }

        if (vehicles.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.DirectionsCar,
                    title = "No vehicles registered",
                    body = "Add allowed vehicles here so live photo verification can match them automatically."
                )
            }
        } else {
            items(vehicles, key = { it.id }) { v ->
                ErpCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(v.plateNumber, SapphirePrimary, SapphireSoft)
                                Text(v.vehicleType, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                            Text(v.ownerName, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                            Text(v.branchName, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                        if (activeRole.canAddOrEdit) {
                            IconButton(onClick = { onDeleteVehicle(v.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var plate by remember { mutableStateOf("") }
        var owner by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("Car") }
        var remarks by remember { mutableStateOf("") }
        var branch by remember { mutableStateOf(branches.firstOrNull()) }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = Color.White,
            title = { Text("Add Authorized Vehicle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = plate, onValueChange = { plate = it.uppercase() }, label = { Text("Vehicle Number *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = owner, onValueChange = { owner = it }, label = { Text("Owner / Driver Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    PickerDropdownField(
                        label = "Vehicle Type",
                        selectedLabel = type,
                        items = listOf("Car", "Two-Wheeler", "Tanker", "Truck", "Van", "Pickup"),
                        itemLabel = { it },
                        onSelect = { type = it }
                    )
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
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (plate.isNotBlank() && owner.isNotBlank()) {
                        onAddVehicle(
                            RegisteredVehicle(
                                plateNumber = plate,
                                ownerName = owner,
                                vehicleType = type,
                                branchId = branch?.id.orEmpty(),
                                branchName = branch?.name ?: "Main Site",
                                authorized = true,
                                remarks = remarks
                            )
                        )
                        showAdd = false
                    }
                }) { Text("Save Vehicle") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}
