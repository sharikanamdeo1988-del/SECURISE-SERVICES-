package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.FileProvider
import com.example.data.GatePass
import com.example.data.formatDateTime
import java.io.File
import java.io.FileOutputStream

object ExternalActions {

    fun sanitizeWebUrl(raw: String): String {
        val clean = raw.trim().take(500)
        if (clean.isEmpty()) return ""
        val withScheme = if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
            clean
        } else if (clean.contains(".") && !clean.contains(":")) {
            "https://$clean"
        } else {
            return ""
        }
        val uri = runCatching { Uri.parse(withScheme) }.getOrNull() ?: return ""
        val scheme = uri.scheme?.lowercase() ?: return ""
        if (scheme != "https" && scheme != "http") return ""
        if (uri.host.isNullOrBlank()) return ""
        return withScheme
    }

    fun openUrl(context: Context, rawUrl: String): Boolean {
        val safeUrl = sanitizeWebUrl(rawUrl)
        if (safeUrl.isEmpty()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cb.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun dialPhone(context: Context, phone: String): Boolean {
        val cleaned = phone.trim().filter { it.isDigit() || it == '+' }
        if (cleaned.isEmpty()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun triggerPanicVibration(context: Context) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 280, 120, 280, 120, 400), -1)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(500)
            }
        }
    }

    fun sendGatePassViaWhatsApp(context: Context, pass: GatePass, orgName: String) {
        val message = buildString {
            appendLine("*$orgName — Gate Pass Approval Request*")
            appendLine("Pass Code: *${pass.passCode}*")
            appendLine("Type: ${pass.passType}")
            appendLine("Visitor: *${pass.visitorName}* (${pass.visitorPhone})")
            if (pass.company.isNotBlank()) appendLine("Company/Vendor: ${pass.company}")
            if (pass.vehicleNo.isNotBlank()) appendLine("Vehicle No: ${pass.vehicleNo}")
            appendLine("Purpose: ${pass.purpose}")
            appendLine("Branch: ${pass.branchName}")
            appendLine("Meeting With: ${pass.hostName}")
            appendLine("Entry Time: ${formatDateTime(pass.timeInMs)}")
            appendLine()
            appendLine("No app download or login needed.")
            appendLine("Please reply to this WhatsApp message:")
            appendLine("✅ *APPROVE ${pass.passCode}*")
            appendLine("❌ *DECLINE ${pass.passCode}*")
        }

        val digits = pass.hostPhone.filter { it.isDigit() }
        val normalizedPhone = when {
            digits.length == 10 -> "91$digits"
            digits.isNotEmpty() -> digits
            else -> ""
        }

        // First try direct WhatsApp deep link so it lands directly in host's chat
        if (normalizedPhone.isNotEmpty()) {
            val encoded = Uri.encode(message)
            val waUrl = "https://api.whatsapp.com/send?phone=$normalizedPhone&text=$encoded"
            val directIntent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (directIntent.resolveActivity(context.packageManager) != null) {
                runCatching {
                    context.startActivity(directIntent)
                    return
                }
            }
        }

        // Fallback to plain ACTION_SEND targeting WhatsApp or system chooser
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedWa = runCatching {
            context.startActivity(sendIntent)
            true
        }.getOrDefault(false)
        if (!launchedWa) {
            val fallback = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                },
                "Send Gate Pass Approval"
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun sendEmergencyWhatsApp(context: Context, emergencyPhone: String, msg: String) {
        val digits = emergencyPhone.filter { it.isDigit() }
        val phone = if (digits.length == 10) "91$digits" else digits
        if (phone.isNotEmpty()) {
            val url = "https://api.whatsapp.com/send?phone=$phone&text=${Uri.encode(msg)}"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) return
        }
        val share = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
            },
            "Send Emergency SOS Alert"
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(share) }
    }

    fun sendEmployeeCredentialsViaWhatsApp(
        context: Context,
        orgName: String,
        employeeName: String,
        employeeId: String,
        rawPassword: String,
        phone: String,
        branchName: String,
        designation: String,
        apkDownloadUrl: String = ""
    ) {
        val safeUrl = sanitizeWebUrl(apkDownloadUrl)
        val msg = buildString {
            appendLine("*$orgName — Employee App Login Details*")
            appendLine("Hello *$employeeName*,")
            appendLine("Your Employee Login credentials are ready:")
            appendLine()
            appendLine("Employee ID: $employeeId")
            appendLine("Password: $rawPassword")
            if (designation.isNotBlank()) appendLine("Designation: $designation")
            if (branchName.isNotBlank()) appendLine("Branch: $branchName")
            appendLine()
            if (safeUrl.isNotEmpty()) {
                appendLine("*Download App (APK):*")
                appendLine(safeUrl)
            } else {
                appendLine("*App Download:*")
                appendLine("Ask Admin to share the ShiftGuard ERP APK file on WhatsApp.")
            }
            appendLine()
            appendLine("*How to Login:*")
            appendLine("1. Download & install the $orgName app")
            appendLine("2. Open the app and tap the *Employee* tab")
            appendLine("3. Enter the exact Employee ID and Password above")
            appendLine("Please keep your password confidential.")
        }
        sendWhatsAppText(context, phone, msg, "Send Employee Login Details")
    }

    fun sendAdminCredentialsViaWhatsApp(
        context: Context,
        orgName: String,
        name: String,
        roleLabel: String,
        loginId: String,
        rawPassword: String,
        phone: String,
        branchName: String,
        permissionLabel: String,
        apkDownloadUrl: String = ""
    ) {
        val safeUrl = sanitizeWebUrl(apkDownloadUrl)
        val msg = buildString {
            appendLine("*$orgName — Admin Panel Login Details*")
            appendLine("Hello *$name*,")
            appendLine("Your *$roleLabel* panel credentials are ready:")
            appendLine()
            appendLine("Login ID: $loginId")
            appendLine("Password: $rawPassword")
            appendLine("Access: $permissionLabel")
            if (branchName.isNotBlank()) appendLine("Branch: $branchName")
            appendLine()
            if (safeUrl.isNotEmpty()) {
                appendLine("*Download App (APK):*")
                appendLine(safeUrl)
            } else {
                appendLine("*App Download:*")
                appendLine("Ask Admin to share the ShiftGuard ERP APK file on WhatsApp.")
            }
            appendLine()
            appendLine("*How to Login:*")
            appendLine("1. Download & install the $orgName app")
            appendLine("2. Open the app and tap the *Admin ID* tab")
            appendLine("3. Enter the exact Login ID and Password above")
            appendLine("Please keep your password confidential.")
        }
        sendWhatsAppText(context, phone, msg, "Send Admin Login Details")
    }

    private fun sendWhatsAppText(context: Context, phone: String, message: String, chooserTitle: String) {
        val digits = phone.filter { it.isDigit() }
        val normalizedPhone = when {
            digits.length == 10 -> "91$digits"
            digits.isNotEmpty() -> digits
            else -> ""
        }
        if (normalizedPhone.isNotEmpty()) {
            val waUrl = "https://api.whatsapp.com/send?phone=$normalizedPhone&text=${Uri.encode(message)}"
            val directIntent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (directIntent.resolveActivity(context.packageManager) != null) {
                runCatching {
                    context.startActivity(directIntent)
                    return
                }
            }
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedWa = runCatching {
            context.startActivity(sendIntent)
            true
        }.getOrDefault(false)
        if (!launchedWa) {
            val fallback = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                },
                chooserTitle
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun shareFile(context: Context, uri: Uri, mimeType: String, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun shareInstalledApk(context: Context): Result<File> = runCatching {
        val src = File(context.applicationInfo.sourceDir)
        val outDir = File(context.cacheDir, "apk").apply { mkdirs() }
        val dst = File(outDir, "ShiftGuard-ERP.apk")
        src.inputStream().use { input ->
            FileOutputStream(dst).use { output -> input.copyTo(output) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dst)
        shareFile(context, uri, "application/vnd.android.package-archive", "Share ShiftGuard ERP APK")
        dst
    }

    fun createCameraOutputUri(context: Context, prefix: String): Pair<File, Uri> {
        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun copyUriToInternalFile(context: Context, uri: Uri, folder: String, prefix: String): String? = runCatching {
        val dir = File(context.filesDir, folder).apply { mkdirs() }
        val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output -> input.copyTo(output) }
        } ?: return null
        outFile.absolutePath
    }.getOrNull()

    fun saveSignatureBitmap(context: Context, bitmap: Bitmap, prefix: String): String? = runCatching {
        val dir = File(context.filesDir, "signatures").apply { mkdirs() }
        val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        outFile.absolutePath
    }.getOrNull()
}
