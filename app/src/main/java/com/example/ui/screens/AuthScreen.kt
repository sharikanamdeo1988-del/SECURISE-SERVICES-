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
import androidx.compose.material.icons.outlined.Cloud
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
    onContinueOffline: () -> Unit,
    onCredentialLogin: (CachedLoginIdentity) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isPlaceholderConfig = remember(context) { isPlaceholderWebClientId(context) }
    val (empAccountCount, adminAccountCount) = remember(context) { LoginDirectoryCache.countAccounts(context) }
    val savedApkUrl = remember(context) { LoginDirectoryCache.getLastApkDownloadUrl(context) }

    // 0 = Employee ID, 1 = Admin ID, 2 = Cloud / Device Setup
    var authTab by remember { mutableIntStateOf(if (empAccountCount > 0) 0 else 2) }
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

            // Main Auth Card with Employee ID / Admin ID / Cloud selector
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceWhite,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 3-way login mode switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF1F5F9))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuthModePill(
                            label = "Employee",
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
                        AuthModePill(
                            label = "Cloud",
                            icon = Icons.Outlined.Cloud,
                            selected = authTab == 2,
                            testTag = "auth_tab_cloud",
                            modifier = Modifier.weight(1f)
                        ) {
                            authTab = 2
                            credError = null
                        }
                    }

                    when (authTab) {
                        0, 1 -> {
                            val isAdminPortal = authTab == 1
                            val portalCount = if (isAdminPortal) adminAccountCount else empAccountCount
                            Text(
                                if (isAdminPortal) "Admin Panel Login" else "Employee App Login",
                                style = MaterialTheme.typography.titleLarge,
                                color = SlateNavy900
                            )
                            Text(
                                if (isAdminPortal) {
                                    "Sign in with the Admin / Manager Login ID & Password sent to your WhatsApp."
                                } else {
                                    "Sign in with your Employee ID & Password sent to your WhatsApp."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted,
                                textAlign = TextAlign.Center
                            )

                            if (portalCount == 0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = SapphireSoft,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        when {
                                            !isPlaceholderConfig && isAdminPortal ->
                                                "Enter the Admin Login ID & Password sent to your WhatsApp (works across phones when created in Cloud Mode)."
                                            !isPlaceholderConfig ->
                                                "Enter the Employee ID & Password sent to your WhatsApp (works across phones when created in Cloud Mode)."
                                            isAdminPortal ->
                                                "No Admin IDs found on this device. Open the Cloud tab to enter as Owner and generate Admin Login IDs under Branches & Admin > Access & SOS."
                                            else ->
                                                "No Employee IDs found on this device. Open the Cloud tab to enter as Admin and create Employee IDs under Employee Login."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SapphirePrimary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = EmeraldSoft,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "$portalCount active ${if (isAdminPortal) "Admin/Manager" else "Employee"} account${if (portalCount == 1) "" else "s"} ready for instant sign-in.",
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
                                    val localResult = LoginDirectoryCache.authenticate(
                                        context = context,
                                        loginId = cleanId,
                                        rawPassword = cleanPwd,
                                        isAdminPortal = isAdminPortal
                                    )
                                    localResult.onSuccess { identity ->
                                        credError = null
                                        passwordInput = ""
                                        onCredentialLogin(identity)
                                    }.onFailure { localErr ->
                                        if (isPlaceholderConfig) {
                                            credError = localErr.message ?: "Invalid credentials."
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
                                                    credLoading = false
                                                    credError = remoteErr.message ?: localErr.message ?: "Invalid credentials."
                                                }
                                            }
                                        }
                                    }
                                },
                                enabled = !credLoading,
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
                                    Text("Checking Login...")
                                } else {
                                    Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (isAdminPortal) "Sign In to Admin Panel" else "Sign In as Employee",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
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
                        }

                        2 -> {
                            Text(
                                stringResource(R.string.auth_headline),
                                style = MaterialTheme.typography.titleLarge,
                                color = SlateNavy900
                            )
                            Text(
                                if (isPlaceholderConfig) {
                                    "This APK build runs in instant on-device mode without Google Cloud setup. Enter below to use all ERP modules, reports, and ID cards."
                                } else {
                                    stringResource(R.string.auth_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted,
                                textAlign = TextAlign.Center
                            )

                            if (!errorMessage.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = CrimsonSoft,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            errorMessage.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CrimsonAlert
                                        )
                                        Button(
                                            onClick = onContinueOffline,
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = SlateNavy900),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("error_continue_offline_button")
                                        ) {
                                            Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Open App Offline (This Device)")
                                        }
                                    }
                                }
                            } else if (isPlaceholderConfig) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = SapphireSoft,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Google Cloud Sync isn't configured in this APK build. Tap below to enter immediately and save data on this device.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SapphirePrimary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (isPlaceholderConfig) {
                                Button(
                                    onClick = onContinueOffline,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("continue_offline_button")
                                ) {
                                    Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Enter App (This Device)",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                OutlinedButton(
                                    onClick = startGoogleSignIn,
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("google_sign_in_button")
                                ) {
                                    Text(
                                        stringResource(R.string.auth_sign_in_google),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            } else {
                                Button(
                                    onClick = startGoogleSignIn,
                                    enabled = !isLoading,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("google_sign_in_button")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Signing in...")
                                    } else {
                                        Text(
                                            stringResource(R.string.auth_sign_in_google),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = onContinueOffline,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("continue_offline_button")
                                ) {
                                    Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Continue Offline (This Device)",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            Text(
                                stringResource(R.string.auth_security_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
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
