package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.theme.BorderStrong
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.SurfaceTint
import com.example.util.ExternalActions
import java.io.File

@Composable
fun PhotoCaptureField(
    label: String,
    photoPath: String,
    folder: String,
    prefix: String,
    onPhotoChanged: (String) -> Unit,
    onError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var pendingCaptureFile by remember { mutableStateOf<File?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingCaptureFile
        if (success && file != null && file.exists()) {
            val saved = ExternalActions.copyUriToInternalFile(context, Uri.fromFile(file), folder, prefix)
            if (saved != null) onPhotoChanged(saved)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val (file, uri) = ExternalActions.createCameraOutputUri(context, prefix)
            pendingCaptureFile = file
            cameraLauncher.launch(uri)
        } else {
            onError("Camera permission is needed to click live photos.")
        }
    }

    val pickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val saved = ExternalActions.copyUriToInternalFile(context, uri, folder, prefix)
            if (saved != null) onPhotoChanged(saved)
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (photoPath.isNotBlank()) EmeraldSoft else SurfaceTint,
        border = BorderStroke(1.dp, if (photoPath.isNotBlank()) EmeraldSuccess.copy(alpha = 0.4f) else BorderStrong),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val bmp = remember(photoPath) {
                if (photoPath.isNotBlank() && File(photoPath).exists()) {
                    BitmapFactory.decodeFile(photoPath)
                } else null
            }
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = SlateMuted)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                Text(
                    if (photoPath.isNotBlank()) "Photo attached" else "Tap Camera or Gallery",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (photoPath.isNotBlank()) EmeraldSuccess else SlateMuted
                )
            }
            IconButton(
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        val (file, uri) = ExternalActions.createCameraOutputUri(context, prefix)
                        pendingCaptureFile = file
                        cameraLauncher.launch(uri)
                    } else {
                        permLauncher.launch(Manifest.permission.CAMERA)
                    }
                }
            ) {
                Icon(Icons.Outlined.CameraAlt, contentDescription = stringResource(R.string.cd_capture_photo), tint = SlateNavy900)
            }
            IconButton(
                onClick = {
                    pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = stringResource(R.string.cd_pick_photo), tint = SlateNavy900)
            }
            if (photoPath.isNotBlank()) {
                IconButton(onClick = { onPhotoChanged("") }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_remove_photo), tint = CrimsonAlert)
                }
            }
        }
    }
}

@Composable
fun SignaturePadField(
    title: String,
    savedPath: String,
    prefix: String,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Draw, contentDescription = null, tint = SlateNavy900, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                if (savedPath.isNotBlank()) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
                }
            }
            TextButton(onClick = {
                strokes.clear()
                activeStroke = emptyList()
                onSaved("")
            }) {
                Text("Clear", color = CrimsonAlert)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .border(1.dp, BorderStrong, RoundedCornerShape(12.dp))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset -> activeStroke = listOf(offset) },
                        onDrag = { change, _ ->
                            change.consume()
                            activeStroke = activeStroke + change.position
                        },
                        onDragEnd = {
                            if (activeStroke.size > 1) {
                                strokes.add(activeStroke)
                                val bmp = renderSignatureBitmap(strokes, size.width.coerceAtLeast(320), size.height.coerceAtLeast(120))
                                ExternalActions.saveSignatureBitmap(context, bmp, prefix)?.let(onSaved)
                            }
                            activeStroke = emptyList()
                        }
                    )
                }
        ) {
            val savedBmp = remember(savedPath) {
                if (savedPath.isNotBlank() && File(savedPath).exists()) BitmapFactory.decodeFile(savedPath) else null
            }
            if (strokes.isEmpty() && activeStroke.isEmpty() && savedBmp != null) {
                Image(
                    bitmap = savedBmp.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(6.dp)
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeStyle = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    (strokes + listOf(activeStroke)).forEach { pts ->
                        if (pts.size > 1) {
                            val path = Path().apply {
                                moveTo(pts.first().x, pts.first().y)
                                pts.drop(1).forEach { lineTo(it.x, it.y) }
                            }
                            drawPath(path, color = SlateNavy900, style = strokeStyle)
                        }
                    }
                }
                if (strokes.isEmpty() && activeStroke.isEmpty()) {
                    Text(
                        "Sign inside this box with finger",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
    }
}

private fun renderSignatureBitmap(strokes: List<List<Offset>>, width: Int, height: Int): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(AndroidColor.WHITE)
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#0F172A")
        strokeWidth = 6f
        style = AndroidPaint.Style.STROKE
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }
    strokes.forEach { pts ->
        if (pts.size > 1) {
            val path = AndroidPath().apply {
                moveTo(pts.first().x, pts.first().y)
                pts.drop(1).forEach { lineTo(it.x, it.y) }
            }
            canvas.drawPath(path, paint)
        }
    }
    return bmp
}

@Composable
fun ReportActionButtons(
    enabled: Boolean,
    onPdf: () -> Unit,
    onExcel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onPdf,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
        ) {
            Text("PDF", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.width(2.dp))
        OutlinedButton(
            onClick = onExcel,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldSuccess)
        ) {
            Text("Excel", style = MaterialTheme.typography.labelLarge)
        }
    }
}
