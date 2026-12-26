package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.util.CredentialManagerUtil
import com.example.util.ExternalActions

/**
 * Reusable dialog to auto-generate, edit, toggle, save, and directly send
 * Employee ID or Admin Panel Login ID + Password + APK Download Link via WhatsApp.
 */
@Composable
fun CredentialEditorDialog(
    title: String,
    idLabel: String,
    displayName: String,
    subtitle: String,
    initialLoginId: String,
    initialPhone: String,
    initialEnabled: Boolean,
    hasExistingPassword: Boolean,
    initialApkUrl: String = "",
    onGenerateId: () -> String,
    onDismiss: () -> Unit,
    onSave: (
        loginId: String,
        phone: String,
        rawPassword: String?,
        passwordHash: String?,
        enabled: Boolean,
        sendWhatsApp: Boolean,
        apkDownloadUrl: String
    ) -> Unit
) {
    var loginId by remember {
        mutableStateOf(initialLoginId.ifBlank { onGenerateId() })
    }
    var phone by remember { mutableStateOf(initialPhone) }
    var rawPassword by remember {
        mutableStateOf(if (hasExistingPassword) "" else CredentialManagerUtil.generateStrongPassword(8))
    }
    var apkUrl by remember { mutableStateOf(initialApkUrl) }
    var showPassword by remember { mutableStateOf(true) }
    var enabled by remember { mutableStateOf(initialEnabled) }
    var validationError by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Key, contentDescription = null, tint = SapphirePrimary)
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(shape = RoundedCornerShape(10.dp), color = SapphireSoft, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(displayName, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                        if (subtitle.isNotBlank()) {
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                        }
                    }
                }

                // Login ID / Employee ID + Auto-generate
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = loginId,
                        onValueChange = { loginId = it.trim().uppercase() },
                        label = { Text("$idLabel *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("credential_id_input")
                    )
                    OutlinedButton(
                        onClick = { loginId = onGenerateId() },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(52.dp).testTag("credential_auto_id_button")
                    ) {
                        Icon(Icons.Outlined.Autorenew, contentDescription = "Auto Generate ID", modifier = Modifier.size(18.dp))
                    }
                }

                // WhatsApp Mobile Number
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number (WhatsApp) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().testTag("credential_phone_input")
                )

                // Password + Auto-generate + Show/Hide
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = rawPassword,
                        onValueChange = { rawPassword = it },
                        label = {
                            Text(if (hasExistingPassword) "New Password (optional)" else "Password *")
                        },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("credential_password_input")
                    )
                    OutlinedButton(
                        onClick = {
                            rawPassword = CredentialManagerUtil.generateStrongPassword(8)
                            showPassword = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(52.dp).testTag("credential_auto_pwd_button")
                    ) {
                        Icon(Icons.Outlined.Autorenew, contentDescription = "Auto Generate Password", modifier = Modifier.size(18.dp))
                    }
                }

                Text(
                    if (hasExistingPassword) {
                        "Passwords are saved securely hashed. Leave blank to keep existing password, or tap the refresh icon to generate a new password to send on WhatsApp."
                    } else {
                        "Password is auto-generated and saved securely hashed. Tap Save & Send WhatsApp to deliver directly to the mobile number above."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Login Access Enabled", style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                        Text(
                            if (enabled) "User can sign in immediately" else "Sign in blocked until enabled",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted
                        )
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                // Optional APK download link included automatically in WhatsApp message
                OutlinedTextField(
                    value = apkUrl,
                    onValueChange = { apkUrl = it },
                    label = { Text("App / APK Download Link (optional)") },
                    placeholder = { Text("https://.../ShiftGuard-ERP.apk") },
                    leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth().testTag("credential_apk_url_input")
                )
                Text(
                    "Included in the WhatsApp message so the user can download and install the app directly.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )

                if (validationError.isNotBlank()) {
                    Text(validationError, style = MaterialTheme.typography.bodySmall, color = Color(0xFFDC2626))
                }

                // Direct Save & Send via WhatsApp CTA
                Button(
                    onClick = {
                        val cleanId = loginId.trim()
                        val cleanPhone = phone.trim()
                        val cleanPwd = rawPassword.trim()
                        val rawApk = apkUrl.trim()
                        val safeApk = ExternalActions.sanitizeWebUrl(rawApk)
                        when {
                            cleanId.isEmpty() -> validationError = "$idLabel is required."
                            cleanPhone.isEmpty() -> validationError = "Mobile number is required for WhatsApp delivery."
                            !hasExistingPassword && cleanPwd.length < 6 -> validationError = "Password must be at least 6 characters."
                            cleanPwd.isEmpty() -> validationError = "Tap Auto Generate or enter a password to send on WhatsApp."
                            cleanPwd.length < 6 -> validationError = "Password must be at least 6 characters."
                            rawApk.isNotEmpty() && safeApk.isEmpty() -> validationError = "Enter a valid https:// APK download link."
                            else -> {
                                validationError = ""
                                val hash = CredentialManagerUtil.hashPassword(cleanPwd)
                                onSave(cleanId, cleanPhone, cleanPwd, hash, enabled, true, safeApk)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("credential_save_send_wa_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save & Send on WhatsApp")
                }

                if (hasExistingPassword) {
                    Surface(shape = RoundedCornerShape(8.dp), color = EmeraldSoft, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Note: Only the new password typed or generated above can be sent on WhatsApp.",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateNavy900,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanId = loginId.trim()
                    val cleanPwd = rawPassword.trim()
                    val rawApk = apkUrl.trim()
                    val safeApk = ExternalActions.sanitizeWebUrl(rawApk)
                    when {
                        cleanId.isEmpty() -> validationError = "$idLabel is required."
                        !hasExistingPassword && cleanPwd.length < 6 -> validationError = "Password must be at least 6 characters."
                        cleanPwd.isNotEmpty() && cleanPwd.length < 6 -> validationError = "Password must be at least 6 characters."
                        rawApk.isNotEmpty() && safeApk.isEmpty() -> validationError = "Enter a valid https:// APK download link."
                        else -> {
                            validationError = ""
                            val hash = if (cleanPwd.isNotEmpty()) CredentialManagerUtil.hashPassword(cleanPwd) else null
                            onSave(cleanId, phone.trim(), cleanPwd.ifBlank { null }, hash, enabled, false, safeApk)
                        }
                    }
                },
                modifier = Modifier.testTag("credential_save_only_button")
            ) { Text("Save Only") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
