package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.Branch
import com.example.data.evaluateDutyStatus
import com.example.data.formatDurationHoursMins
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.SurfaceTint
import com.example.util.ExternalActions
import com.example.util.GpsMapCameraStamper
import com.example.util.GpsReading
import com.example.util.GpsStampInfo
import com.example.util.LocationHelper
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GpsPunchPayload(
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Long,
    val geofenceOk: Boolean,
    val stampedSelfiePath: String,
    val notes: String
)

/**
 * Mandatory 3-step GPS Map Camera dialog for Selfie Punch In and Punch Out:
 *   1. Automatically captures live GPS & reverse-geocodes address (blocks selfie until GPS locks).
 *   2. Launches camera, stamps real GPS Map Camera overlay card onto the selfie image.
 *   3. Displays stamped preview & submits Punch In / Punch Out (with shift duty-hour evaluation preview on Punch Out).
 */
@Composable
fun GpsMapCameraDialog(
    isPunchOut: Boolean,
    employeeName: String,
    shiftName: String,
    shiftDutyHours: Double,
    elapsedMinutes: Long = 0L,
    branch: Branch?,
    initialNotes: String = "",
    onDismiss: () -> Unit,
    onSubmit: (GpsPunchPayload) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val actionLabel = if (isPunchOut) "PUNCH OUT" else "PUNCH IN"

    var gpsReading by remember { mutableStateOf<GpsReading?>(null) }
    var resolvedAddress by remember { mutableStateOf("") }
    var isLocating by remember { mutableStateOf(false) }
    var locationError by remember { mutableStateOf("") }
    var isStamping by remember { mutableStateOf(false) }
    var stampedPath by remember { mutableStateOf("") }
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }
    var notes by remember { mutableStateOf(initialNotes) }

    val distanceMeters = remember(gpsReading, branch) {
        val g = gpsReading
        if (g != null && branch != null && (branch.latitude != 0.0 || branch.longitude != 0.0)) {
            LocationHelper.distanceMeters(g.latitude, g.longitude, branch.latitude, branch.longitude)
        } else -1L
    }
    val withinRadius = remember(distanceMeters, branch) {
        if (distanceMeters < 0L || branch == null || branch.radiusMeters <= 0L) true
        else distanceMeters <= branch.radiusMeters
    }

    val acquireGps: () -> Unit = {
        scope.launch {
            isLocating = true
            locationError = ""
            LocationHelper.fetchCurrentLocation(context)
                .onSuccess { reading ->
                    gpsReading = reading
                    resolvedAddress = GpsMapCameraStamper.resolveAddress(context, reading.latitude, reading.longitude)
                }
                .onFailure { err ->
                    locationError = err.message ?: "Unable to lock live GPS."
                }
            isLocating = false
        }
    }

    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val ok = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) acquireGps() else locationError = "Location permission is required before selfie punch."
    }

    // Automatically request live GPS location on dialog open!
    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
            acquireGps()
        } else {
            locPermLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val rawFile = pendingCaptureFile
        val gps = gpsReading
        if (ok && rawFile != null && rawFile.exists() && gps != null) {
            scope.launch {
                isStamping = true
                val info = GpsStampInfo(
                    actionLabel = actionLabel,
                    employeeName = employeeName,
                    shiftName = shiftName,
                    branchName = branch?.name ?: "Site Location",
                    addressLine = resolvedAddress.ifBlank { LocationHelper.formatCoords(gps.latitude, gps.longitude) },
                    latitude = gps.latitude,
                    longitude = gps.longitude,
                    accuracyMeters = gps.accuracyMeters,
                    distanceMeters = distanceMeters,
                    withinRadius = withinRadius,
                    timestampMs = System.currentTimeMillis()
                )
                GpsMapCameraStamper.stampAndSaveSelfie(
                    context = context,
                    sourceFile = rawFile,
                    info = info,
                    prefix = if (isPunchOut) "gps_out" else "gps_in"
                ).onSuccess { saved ->
                    stampedPath = saved
                }.onFailure { err ->
                    onShowMessage("Failed to stamp GPS photo: ${err.localizedMessage}")
                }
                isStamping = false
            }
        }
    }

    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val (file, uri) = ExternalActions.createCameraOutputUri(context, if (isPunchOut) "raw_out" else "raw_in")
            pendingCaptureFile = file
            cameraLauncher.launch(uri)
        } else {
            onShowMessage("Camera permission is required to capture GPS selfie.")
        }
    }

    val launchCamera: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            val (file, uri) = ExternalActions.createCameraOutputUri(context, if (isPunchOut) "raw_out" else "raw_in")
            pendingCaptureFile = file
            cameraLauncher.launch(uri)
        } else {
            camPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val gpsLocked = gpsReading != null
    val selfieReady = stampedPath.isNotBlank()
    val stampedBmp = remember(stampedPath) {
        if (stampedPath.isNotBlank() && File(stampedPath).exists()) BitmapFactory.decodeFile(stampedPath) else null
    }
    val liveClock = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date()) }
    val expectedStatus = remember(elapsedMinutes, shiftDutyHours) {
        evaluateDutyStatus(elapsedMinutes, shiftDutyHours)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isPunchOut) CrimsonSoft else EmeraldSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.CameraAlt,
                        contentDescription = null,
                        tint = if (isPunchOut) CrimsonAlert else EmeraldSuccess,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        "GPS Map Camera · ${if (isPunchOut) "Punch Out" else "Punch In"}",
                        style = MaterialTheme.typography.titleMedium,
                        color = SlateNavy900
                    )
                    Text(
                        "$employeeName · $shiftName (${shiftDutyHours}h)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Step indicators
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StepBadge("1. GPS Mark", done = gpsLocked, active = !gpsLocked, modifier = Modifier.weight(1f))
                    StepBadge("2. Selfie", done = selfieReady, active = gpsLocked && !selfieReady, modifier = Modifier.weight(1f))
                    StepBadge("3. Submit", done = false, active = selfieReady, modifier = Modifier.weight(1f))
                }

                // Punch-Out Duty Hours Preview
                if (isPunchOut) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SapphireSoft,
                        border = BorderStroke(1.dp, SapphirePrimary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Worked: ${formatDurationHoursMins(elapsedMinutes)}", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                                Text("Assigned shift duty: ${shiftDutyHours}h", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                            StatusPill(
                                text = "Auto: ${expectedStatus.label}",
                                color = if (expectedStatus.name == "PRESENT") EmeraldSuccess else AmberWarning,
                                background = if (expectedStatus.name == "PRESENT") EmeraldSoft else AmberSoft
                            )
                        }
                    }
                }

                // Step 1: Automatic Live GPS Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (gpsLocked) EmeraldSoft else SurfaceTint,
                    border = BorderStroke(1.dp, if (gpsLocked) EmeraldSuccess.copy(alpha = 0.45f) else BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (isLocating) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = SapphirePrimary)
                                } else {
                                    Icon(
                                        if (gpsLocked) Icons.Outlined.CheckCircle else Icons.Outlined.MyLocation,
                                        contentDescription = null,
                                        tint = if (gpsLocked) EmeraldSuccess else SapphirePrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    when {
                                        isLocating -> "Auto-locking live GPS..."
                                        gpsLocked -> "Live GPS Location Marked"
                                        else -> "Waiting for Live GPS"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SlateNavy900
                                )
                            }
                            if (distanceMeters >= 0L) {
                                StatusPill(
                                    text = if (withinRadius) "In (${distanceMeters}m)" else "Out (${distanceMeters}m)",
                                    color = if (withinRadius) EmeraldSuccess else AmberWarning,
                                    background = Color.White
                                )
                            }
                        }

                        val reading = gpsReading
                        if (reading != null) {
                            Text(
                                resolvedAddress.ifBlank { LocationHelper.formatCoords(reading.latitude, reading.longitude) },
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateNavy900
                            )
                            Text(
                                "Lat/Lng: ${LocationHelper.formatCoords(reading.latitude, reading.longitude)} · $liveClock",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = acquireGps) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Re-mark GPS")
                                }
                                TextButton(onClick = {
                                    LocationHelper.openInGoogleMaps(context, reading.latitude, reading.longitude, branch?.name ?: "Punch Location")
                                }) {
                                    Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("View Map")
                                }
                            }
                        } else if (locationError.isNotBlank()) {
                            Text(locationError, style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
                            OutlinedButton(
                                onClick = {
                                    if (LocationHelper.hasLocationPermission(context)) acquireGps()
                                    else locPermLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry GPS Lock")
                            }
                        }
                    }
                }

                // Step 2: GPS Selfie Camera (locked until GPS marked!)
                if (!gpsLocked) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AmberSoft,
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(20.dp))
                            Text(
                                "Selfie camera unlocks automatically once your live GPS location is marked.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateNavy900
                            )
                        }
                    }
                } else {
                    if (isStamping) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(color = SapphirePrimary)
                                Text("Stamping GPS Map watermark...", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                        }
                    } else if (stampedBmp != null) {
                        Image(
                            bitmap = stampedBmp.asImageBitmap(),
                            contentDescription = "GPS Map Camera Selfie Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                    OutlinedButton(
                        onClick = launchCamera,
                        enabled = !isStamping,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("take_gps_selfie_button")
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (selfieReady) "Retake GPS Selfie" else "Take GPS Selfie Now")
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (isPunchOut) "Handover / Exit Remarks" else "Punch-In Remarks (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val g = gpsReading ?: return@Button
                    onSubmit(
                        GpsPunchPayload(
                            latitude = g.latitude,
                            longitude = g.longitude,
                            distanceMeters = distanceMeters,
                            geofenceOk = withinRadius,
                            stampedSelfiePath = stampedPath,
                            notes = notes.trim()
                        )
                    )
                },
                enabled = gpsLocked && selfieReady && !isStamping,
                colors = ButtonDefaults.buttonColors(containerColor = if (isPunchOut) CrimsonAlert else EmeraldSuccess),
                modifier = Modifier.testTag("submit_gps_punch_button")
            ) {
                Text(if (isPunchOut) "Submit Punch Out" else "Submit Punch In")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun StepBadge(label: String, done: Boolean, active: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = when {
            done -> EmeraldSoft
            active -> SapphireSoft
            else -> SurfaceTint
        },
        border = BorderStroke(
            1.dp,
            when {
                done -> EmeraldSuccess.copy(alpha = 0.5f)
                active -> SapphirePrimary.copy(alpha = 0.5f)
                else -> BorderHairline
            }
        )
    ) {
        Box(modifier = Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            Text(
                text = if (done) "✓ $label" else label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = when {
                    done -> EmeraldSuccess
                    active -> SapphirePrimary
                    else -> SlateMuted
                },
                maxLines = 1
            )
        }
    }
}
