package com.example.util

import android.content.Context
import com.example.data.AccessPermission
import com.example.data.AccessRole
import com.example.data.Employee
import com.example.data.UserRole
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class CachedLoginIdentity(
    val id: String,
    val loginId: String,
    val displayName: String,
    val phone: String,
    val isAdminPortal: Boolean,
    val role: String,
    val permission: String,
    val branchId: String,
    val branchName: String,
    val passwordHash: String,
    val enabled: Boolean,
    val orgName: String = "",
    val apkDownloadUrl: String = "",
    val channelId: String = "",
    val sessionKey: String = ""
)

/**
 * Private on-device lookup cache storing ONLY salted PBKDF2 password hashes
 * (never plaintext passwords) plus remote single-document Cloud Firestore lookup
 * so Employee ID / Admin ID login works reliably both on the same device and across
 * employees' own devices.
 */
object LoginDirectoryCache {
    private const val PREFS_NAME = "shiftguard_login_directory"
    private const val KEY_ENTRIES = "entries_json"
    private const val KEY_APK_URL = "apk_download_url"
    private const val KEY_ACTIVE_LOGIN_ID = "active_login_id"
    private const val KEY_ACTIVE_IS_ADMIN = "active_is_admin"

    fun saveActiveSession(context: Context, identity: CachedLoginIdentity) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_ACTIVE_LOGIN_ID, identity.loginId.trim())
            .putBoolean(KEY_ACTIVE_IS_ADMIN, identity.isAdminPortal)
            .apply()
    }

    fun loadActiveSession(context: Context): CachedLoginIdentity? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loginId = prefs.getString(KEY_ACTIVE_LOGIN_ID, null)?.trim().orEmpty()
        if (loginId.isEmpty()) return null
        val isAdmin = prefs.getBoolean(KEY_ACTIVE_IS_ADMIN, false)
        val match = readAll(context).firstOrNull {
            it.isAdminPortal == isAdmin && it.loginId.equals(loginId, ignoreCase = true) && it.enabled
        }
        if (match == null) clearActiveSession(context)
        return match
    }

    fun clearActiveSession(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(KEY_ACTIVE_LOGIN_ID)
            .remove(KEY_ACTIVE_IS_ADMIN)
            .apply()
    }

    fun saveApkDownloadUrl(context: Context, rawUrl: String) {
        val safe = ExternalActions.sanitizeWebUrl(rawUrl)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_APK_URL, safe).apply()
    }

    fun getLastApkDownloadUrl(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return ExternalActions.sanitizeWebUrl(prefs.getString(KEY_APK_URL, "").orEmpty())
    }

    fun syncFromState(
        context: Context,
        employees: List<Employee>,
        roles: List<AccessRole>,
        orgName: String = "",
        apkDownloadUrl: String = ""
    ) {
        val safeApkUrl = ExternalActions.sanitizeWebUrl(apkDownloadUrl)
        if (safeApkUrl.isNotEmpty()) saveApkDownloadUrl(context, safeApkUrl)
        val entries = mutableListOf<CachedLoginIdentity>()
        employees.filter { it.employeeCode.isNotBlank() && it.loginPasswordHash.isNotBlank() }.forEach { e ->
            entries.add(
                CachedLoginIdentity(
                    id = e.id,
                    loginId = e.employeeCode.trim(),
                    displayName = e.fullName.trim(),
                    phone = e.phone.trim(),
                    isAdminPortal = false,
                    role = UserRole.EMPLOYEE.name,
                    permission = AccessPermission.BRANCH_EDITOR.name,
                    branchId = e.branchId,
                    branchName = e.branchName,
                    passwordHash = e.loginPasswordHash,
                    enabled = e.loginEnabled && e.active,
                    orgName = orgName,
                    apkDownloadUrl = safeApkUrl
                )
            )
        }
        roles.filter { it.loginId.isNotBlank() && it.loginPasswordHash.isNotBlank() }.forEach { r ->
            entries.add(
                CachedLoginIdentity(
                    id = r.id,
                    loginId = r.loginId.trim(),
                    displayName = r.name.trim(),
                    phone = r.phone.trim(),
                    isAdminPortal = true,
                    role = r.role,
                    permission = r.permission,
                    branchId = r.assignedBranchId,
                    branchName = r.assignedBranchName,
                    passwordHash = r.loginPasswordHash,
                    enabled = r.loginEnabled,
                    orgName = orgName,
                    apkDownloadUrl = safeApkUrl
                )
            )
        }
        writeAll(context, entries)
    }

    fun authenticate(
        context: Context,
        loginId: String,
        rawPassword: String,
        isAdminPortal: Boolean
    ): Result<CachedLoginIdentity> {
        val cleanId = loginId.trim()
        val cleanPwd = rawPassword.trim()
        if (cleanId.isEmpty() || cleanPwd.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter both Login ID and Password."))
        }
        val list = readAll(context)
        val match = list.firstOrNull {
            it.isAdminPortal == isAdminPortal && it.loginId.equals(cleanId, ignoreCase = true)
        } ?: return Result.failure(
            IllegalArgumentException(
                if (isAdminPortal) "Admin Login ID not found. Create one in Branches & Admin > Access & SOS first."
                else "Employee ID not found. Create one in Employee Login first."
            )
        )
        if (!match.enabled) {
            return Result.failure(IllegalArgumentException("This login account is currently disabled by Admin."))
        }
        if (!CredentialManagerUtil.verifyPassword(cleanPwd, match.passwordHash)) {
            return Result.failure(IllegalArgumentException("Incorrect password. Ask Admin to reset and resend on WhatsApp."))
        }
        return Result.success(match)
    }

    /**
     * Exact single-document Firestore lookup in /loginDirectory/{loginKey} so employees
     * and branch managers can log in from their own phones using the exact ID and
     * Password sent on WhatsApp. List/enumeration is strictly denied in firestore.rules.
     */
    suspend fun authenticateRemote(
        context: Context,
        databaseId: String,
        loginId: String,
        rawPassword: String,
        isAdminPortal: Boolean
    ): Result<CachedLoginIdentity> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = loginId.trim()
            val cleanPwd = rawPassword.trim()
            require(cleanId.isNotEmpty() && cleanPwd.isNotEmpty()) {
                "Enter both Login ID and Password."
            }
            val key = CredentialManagerUtil.loginDirectoryKey(cleanId, isAdminPortal)
            require(key.length >= 5) {
                "Enter a valid ${if (isAdminPortal) "Admin Login ID" else "Employee ID"}."
            }
            val snap = try {
                val db = FirebaseFirestore.getInstance(databaseId)
                db.collection("loginDirectory").document(key).get().await()
            } catch (e: FirebaseFirestoreException) {
                val msg = when (e.code) {
                    FirebaseFirestoreException.Code.UNAVAILABLE,
                    FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                        "Internet connection required to verify your login. Please connect to the internet and try again."
                    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "Login service access was denied. Please update the app or contact your Admin."
                    else ->
                        "Could not reach login server (${e.code.name}). Please check your internet and try again."
                }
                throw IllegalStateException(msg, e)
            }
            if (!snap.exists()) {
                throw IllegalArgumentException(
                    if (isAdminPortal) {
                        "Admin Login ID '$cleanId' was not found. Ask the Owner to open Employee Login > Sync Logins to Cloud while signed in with Google."
                    } else {
                        "Employee ID '$cleanId' was not found. Ask your Admin to open Employee Login > Sync Logins to Cloud while signed in with Google."
                    }
                )
            }
            val enabled = snap.getBoolean("enabled") ?: false
            if (!enabled) {
                throw IllegalArgumentException("This login account is currently disabled by Admin.")
            }
            val storedHash = snap.getString("passwordHash").orEmpty()
            if (!CredentialManagerUtil.verifyPassword(cleanPwd, storedHash)) {
                throw IllegalArgumentException("Incorrect password. Enter the exact password sent on WhatsApp (no extra spaces).")
            }
            val safeApk = ExternalActions.sanitizeWebUrl(snap.getString("apkDownloadUrl").orEmpty())
            val sessionKey = CredentialManagerUtil.deviceSessionKey(cleanId, cleanPwd, isAdminPortal)
            val sessionSnap = try {
                val db = FirebaseFirestore.getInstance(databaseId)
                db.collection("deviceSessions").document(sessionKey).get().await()
            } catch (e: FirebaseFirestoreException) {
                val msg = when (e.code) {
                    FirebaseFirestoreException.Code.UNAVAILABLE,
                    FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                        "Internet connection required to activate live multi-device sync. Please check your connection and try again."
                    else ->
                        "Could not verify multi-device session (${e.code.name}). Ask Admin to re-save your password."
                }
                throw IllegalStateException(msg, e)
            }
            if (!sessionSnap.exists()) {
                throw IllegalStateException(
                    "Your ID & Password matched, but Multi-Device Live Sync isn't enabled for '$cleanId' yet. Ask your Admin to open Employee Login, tap 'Reset / Send WA' on your name, and save once."
                )
            }
            if (!(sessionSnap.getBoolean("enabled") ?: false)) {
                throw IllegalArgumentException("This login account is currently disabled by Admin.")
            }
            val channelId = sessionSnap.getString("channelId").orEmpty()
            if (channelId.length != 64) {
                throw IllegalStateException("Live sync channel is not ready for this account. Ask Admin to sync logins again.")
            }
            val finalApk = ExternalActions.sanitizeWebUrl(sessionSnap.getString("apkDownloadUrl").orEmpty()).ifBlank { safeApk }
            val identity = CachedLoginIdentity(
                id = sessionSnap.getString("entityId").orEmpty().ifBlank { snap.getString("entityId").orEmpty().ifBlank { key } },
                loginId = sessionSnap.getString("loginId").orEmpty().ifBlank { snap.getString("loginId").orEmpty().ifBlank { cleanId.uppercase() } },
                displayName = sessionSnap.getString("displayName").orEmpty().ifBlank { snap.getString("displayName").orEmpty().ifBlank { cleanId.uppercase() } },
                phone = "",
                isAdminPortal = sessionSnap.getBoolean("isAdminPortal") ?: (snap.getBoolean("isAdminPortal") ?: isAdminPortal),
                role = sessionSnap.getString("role").orEmpty().ifBlank { snap.getString("role").orEmpty().ifBlank { UserRole.EMPLOYEE.name } },
                permission = sessionSnap.getString("permission").orEmpty().ifBlank { snap.getString("permission").orEmpty().ifBlank { AccessPermission.BRANCH_EDITOR.name } },
                branchId = sessionSnap.getString("branchId").orEmpty().ifBlank { snap.getString("branchId").orEmpty() },
                branchName = sessionSnap.getString("branchName").orEmpty().ifBlank { snap.getString("branchName").orEmpty() },
                passwordHash = storedHash,
                enabled = true,
                orgName = sessionSnap.getString("orgName").orEmpty().ifBlank { snap.getString("orgName").orEmpty() },
                apkDownloadUrl = finalApk,
                channelId = channelId,
                sessionKey = sessionKey
            )
            upsertIdentity(context, identity)
            if (finalApk.isNotEmpty()) saveApkDownloadUrl(context, finalApk)
            identity
        }
    }

    /**
     * Re-checks whether an active credential-bound session is still enabled in Cloud Firestore.
     * Returns true if valid (or unreachable offline), false ONLY if explicitly revoked/deleted.
     */
    suspend fun isRemoteSessionStillActive(
        databaseId: String,
        sessionKey: String
    ): Boolean = withContext(Dispatchers.IO) {
        if (sessionKey.length != 64) return@withContext true
        try {
            val db = FirebaseFirestore.getInstance(databaseId)
            val snap = db.collection("deviceSessions").document(sessionKey).get().await()
            snap.exists() && (snap.getBoolean("enabled") ?: false) && snap.getString("channelId").orEmpty().length == 64
        } catch (_: Exception) {
            true
        }
    }

    fun upsertIdentity(context: Context, identity: CachedLoginIdentity) {
        if (identity.loginId.isBlank() || identity.passwordHash.isBlank()) return
        val existing = readAll(context).toMutableList()
        existing.removeAll {
            it.isAdminPortal == identity.isAdminPortal && (
                (identity.id.isNotBlank() && it.id == identity.id) ||
                    it.loginId.equals(identity.loginId, ignoreCase = true)
                )
        }
        existing.add(identity)
        writeAll(context, existing)
    }

    fun upsertEmployee(
        context: Context,
        id: String,
        employeeCode: String,
        fullName: String,
        phone: String,
        branchId: String,
        branchName: String,
        passwordHash: String,
        enabled: Boolean,
        orgName: String = "",
        apkDownloadUrl: String = ""
    ) {
        val cleanId = employeeCode.trim()
        if (cleanId.isEmpty() || passwordHash.isBlank()) return
        upsertIdentity(
            context,
            CachedLoginIdentity(
                id = id.trim().ifEmpty { "emp_${cleanId.lowercase()}" },
                loginId = cleanId,
                displayName = fullName.trim().ifBlank { cleanId },
                phone = phone.trim(),
                isAdminPortal = false,
                role = UserRole.EMPLOYEE.name,
                permission = AccessPermission.BRANCH_EDITOR.name,
                branchId = branchId,
                branchName = branchName,
                passwordHash = passwordHash,
                enabled = enabled,
                orgName = orgName,
                apkDownloadUrl = ExternalActions.sanitizeWebUrl(apkDownloadUrl)
            )
        )
    }

    fun upsertAdminRole(
        context: Context,
        role: AccessRole,
        orgName: String = "",
        apkDownloadUrl: String = ""
    ) {
        val cleanId = role.loginId.trim()
        if (cleanId.isEmpty() || role.loginPasswordHash.isBlank()) return
        upsertIdentity(
            context,
            CachedLoginIdentity(
                id = role.id.ifBlank { "adm_${cleanId.lowercase()}" },
                loginId = cleanId,
                displayName = role.name.trim().ifBlank { cleanId },
                phone = role.phone.trim(),
                isAdminPortal = true,
                role = role.role,
                permission = role.permission,
                branchId = role.assignedBranchId,
                branchName = role.assignedBranchName,
                passwordHash = role.loginPasswordHash,
                enabled = role.loginEnabled,
                orgName = orgName,
                apkDownloadUrl = ExternalActions.sanitizeWebUrl(apkDownloadUrl)
            )
        )
    }

    fun removeEntry(context: Context, id: String, isAdminPortal: Boolean) {
        if (id.isBlank()) return
        val existing = readAll(context).filterNot { it.isAdminPortal == isAdminPortal && it.id == id }
        writeAll(context, existing)
    }

    fun countAccounts(context: Context): Pair<Int, Int> {
        val list = readAll(context)
        return list.count { !it.isAdminPortal && it.enabled } to list.count { it.isAdminPortal && it.enabled }
    }

    private fun writeAll(context: Context, entries: List<CachedLoginIdentity>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("loginId", e.loginId)
                    put("displayName", e.displayName)
                    put("phone", e.phone)
                    put("isAdminPortal", e.isAdminPortal)
                    put("role", e.role)
                    put("permission", e.permission)
                    put("branchId", e.branchId)
                    put("branchName", e.branchName)
                    put("passwordHash", e.passwordHash)
                    put("enabled", e.enabled)
                    put("orgName", e.orgName)
                    put("apkDownloadUrl", e.apkDownloadUrl)
                    put("channelId", e.channelId)
                    put("sessionKey", e.sessionKey)
                }
            )
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }

    private fun readAll(context: Context): List<CachedLoginIdentity> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        CachedLoginIdentity(
                            id = o.optString("id"),
                            loginId = o.optString("loginId"),
                            displayName = o.optString("displayName"),
                            phone = o.optString("phone"),
                            isAdminPortal = o.optBoolean("isAdminPortal", false),
                            role = o.optString("role", UserRole.EMPLOYEE.name),
                            permission = o.optString("permission", AccessPermission.VIEW_ONLY.name),
                            branchId = o.optString("branchId"),
                            branchName = o.optString("branchName"),
                            passwordHash = o.optString("passwordHash"),
                            enabled = o.optBoolean("enabled", true),
                            orgName = o.optString("orgName"),
                            apkDownloadUrl = o.optString("apkDownloadUrl"),
                            channelId = o.optString("channelId"),
                            sessionKey = o.optString("sessionKey")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
