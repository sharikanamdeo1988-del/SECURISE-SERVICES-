package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.isPlaceholderWebClientId
import com.example.auth.onGoogleSignInClicked
import com.example.ui.components.BrandLogoBadge
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CanvasSteel
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy800
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.SurfaceWhite
import com.example.util.CachedLoginIdentity
import com.example.util.ExternalActions
import com.example.util.LoginDirectoryCache
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onCredentialLogin: (CachedLoginIdentity) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isPlaceholderConfig = remember(context) { isPlaceholderWebClientId(context) }
    val (empAccountCount, adminAccountCount) = remember(context) { LoginDirectoryCache.countAccounts(context) }
    val savedApkUrl = remember(context) { LoginDirectoryCache.getLastApkDownloadUrl(context) }

    // 0 = Employee ID (default), 1 = Admin ID
    var authTab by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var loginIdInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var credLoading by remember { mutableStateOf(false) }
    var credError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (!isPlaceholderConfig) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val startGoogleSignIn: () -> Unit = {
        isLoading = true
        errorMessage = null
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = { isLoading = false }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasSteel)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Brand Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(SlateNavy900, SlateNavy800, SapphirePrimary)))
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BrandLogoBadge(
                        modifier = Modifier.size(width = 80.dp, height = 68.dp),
                        cornerRadius = 12.dp,
                        innerPadding = 3.dp,
                        borderColor = Color.White.copy(alpha = 0.5f)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            stringResource(R.string.brand_tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Crisp module badges
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    FeatureBadge(Icons.Outlined.FactCheck, "GPS Selfie", Modifier.weight(1f))
                    FeatureBadge(Icons.Outlined.Nightlight, "Night Patrol", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    FeatureBadge(Icons.Outlined.WaterDrop, "Tanker Logs", Modifier.weight(1f))
                    FeatureBadge(Icons.Outlined.DirectionsCar, "Gate & OCR", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    FeatureBadge(Icons.Outlined.Badge, "ID & Payslip", Modifier.weight(1f))
                    FeatureBadge(Icons.Outlined.PictureAsPdf, "PDF / Excel", Modifier.weight(1f))
                }
            }

            // Strictly gated Auth Card: ONLY Employee ID / Admin ID + Password OR free Google Sign-In
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceWhite,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val isAdminPortal = authTab == 1
                    val portalCount = if (isAdminPortal) adminAccountCount else empAccountCount

                    // Clean 2-way credential switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF1F5F9))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuthModePill(
                            label = "Employee ID",
                            icon = Icons.Outlined.Badge,
                            selected = authTab == 0,
                            testTag = "auth_tab_employee",
                            modifier = Modifier.weight(1f)
                        ) {
                            authTab = 0
                            credError = null
                        }
                        AuthModePill(
                            label = "Admin ID",
                            icon = Icons.Outlined.AdminPanelSettings,
                            selected = authTab == 1,
                            testTag = "auth_tab_admin",
                            modifier = Modifier.weight(1f)
                        ) {
                            authTab = 1
                            credError = null
                        }
                    }

                    Text(
                        if (isAdminPortal) "Admin Panel Login" else "Employee App Login",
                        style = MaterialTheme.typography.titleLarge,
                        color = SlateNavy900
                    )
                    Text(
                        if (isAdminPortal) {
                            "Sign in with your Admin Login ID & Password or Google account."
                        } else {
                            "Sign in with the Employee ID & Password sent on WhatsApp, or use Google Sign-In."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                        textAlign = TextAlign.Center
                    )

                    if (portalCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EmeraldSoft,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "$portalCount active ${if (isAdminPortal) "Admin/Manager" else "Employee"} account${if (portalCount == 1) "" else "s"} ready on this phone.",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSuccess,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = loginIdInput,
                        onValueChange = { loginIdInput = it.trim().uppercase() },
                        label = { Text(if (isAdminPortal) "Admin Login ID" else "Employee ID") },
                        placeholder = { Text(if (isAdminPortal) "e.g. MGR-RAJ402" else "e.g. EMP-RS1042") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("credential_login_id_field")
                    )
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("credential_login_password_field")
                    )

                    if (!credError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CrimsonSoft,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                credError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonAlert,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val cleanId = loginIdInput.trim()
                            val cleanPwd = passwordInput.trim()
                            if (cleanId.isEmpty() || cleanPwd.isEmpty()) {
                                credError = "Enter both Login ID and Password."
                                return@Button
                            }
                            errorMessage = null
                            if (isPlaceholderConfig) {
                                LoginDirectoryCache.authenticate(
                                    context = context,
                                    loginId = cleanId,
                                    rawPassword = cleanPwd,
                                    isAdminPortal = isAdminPortal
                                ).onSuccess { identity ->
                                    credError = null
                                    passwordInput = ""
                                    onCredentialLogin(identity)
                                }.onFailure { localErr ->
                                    credError = "This APK lacks cloud config (placeholder build). Install the APK built from AI Studio or add GOOGLE_SERVICES_JSON & DEBUG_KEYSTORE_BASE64 in GitHub Secrets. (${localErr.message ?: "ID not on device"})"
                                }
                            } else {
                                credLoading = true
                                credError = null
                                scope.launch {
                                    val dbId = context.getString(R.string.firestore_database_id)
                                    LoginDirectoryCache.authenticateRemote(
                                        context = context,
                                        databaseId = dbId,
                                        loginId = cleanId,
                                        rawPassword = cleanPwd,
                                        isAdminPortal = isAdminPortal
                                    ).onSuccess { identity ->
                                        credLoading = false
                                        credError = null
                                        passwordInput = ""
                                        onCredentialLogin(identity)
                                    }.onFailure { remoteErr ->
                                        val msg = remoteErr.message.orEmpty()
                                        val isAuthRejection = msg.contains("Wrong", ignoreCase = true) ||
                                            msg.contains("disabled", ignoreCase = true) ||
                                            msg.contains("not found", ignoreCase = true) ||
                                            msg.contains("re-save", ignoreCase = true) ||
                                            msg.contains("Reset", ignoreCase = true)
                                        val cachedFallback = if (!isAuthRejection) {
                                            LoginDirectoryCache.authenticate(
                                                context = context,
                                                loginId = cleanId,
                                                rawPassword = cleanPwd,
                                                isAdminPortal = isAdminPortal
                                            ).getOrNull()?.takeIf { it.channelId.length == 64 }
                                        } else null
                                        credLoading = false
                                        if (cachedFallback != null) {
                                            credError = null
                                            passwordInput = ""
                                            onCredentialLogin(cachedFallback)
                                        } else {
                                            credError = msg.ifBlank { "Unable to verify login. Check internet connection." }
                                        }
                                    }
                                }
                            }
                        },
                        enabled = !credLoading && !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAdminPortal) SlateNavy900 else SapphirePrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("credential_login_submit_button")
                    ) {
                        if (credLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Verifying Login...")
                        } else {
                            Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isAdminPortal) "Sign In to Admin Panel" else "Sign In as Employee",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    // Always-visible OR divider + free Google Sign-In
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = BorderHairline)
                        Text("OR", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                        HorizontalDivider(modifier = Modifier.weight(1f), color = BorderHairline)
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CrimsonSoft,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonAlert,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else if (isPlaceholderConfig) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SapphireSoft,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "This APK was built with placeholder Firebase config. Export/build the APK from AI Studio, or add GOOGLE_SERVICES_JSON & DEBUG_KEYSTORE_BASE64 in GitHub Secrets and rebuild.",
                                style = MaterialTheme.typography.labelSmall,
                                color = SapphirePrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = startGoogleSignIn,
                        enabled = !isLoading && !credLoading,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, SapphirePrimary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = SapphirePrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Signing in with Google...", color = SapphirePrimary)
                        } else {
                            Icon(
                                Icons.Outlined.AdminPanelSettings,
                                contentDescription = null,
                                tint = SapphirePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.auth_sign_in_google),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = SapphirePrimary
                            )
                        }
                    }

                    if (savedApkUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = { ExternalActions.openUrl(context, savedApkUrl) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("auth_download_apk_button")
                        ) {
                            Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Download Latest App (APK)")
                        }
                    }

                    Text(
                        stringResource(R.string.auth_super_admin_hint, stringResource(R.string.super_admin_email)),
                        style = MaterialTheme.typography.labelSmall,
                        color = SapphirePrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        "Protected access: Sign in with your Google account or authorized ID & Password.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthModePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) SurfaceWhite else Color.Transparent,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) SapphirePrimary else SlateMuted,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) SlateNavy900 else SlateMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FeatureBadge(icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(SapphireSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = SapphirePrimary, modifier = Modifier.size(15.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = SlateNavy900,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
