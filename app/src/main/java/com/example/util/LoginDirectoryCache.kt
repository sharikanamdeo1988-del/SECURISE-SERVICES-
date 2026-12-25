package com.example.util

import android.content.Context
import com.example.data.AccessPermission
import com.example.data.AccessRole
import com.example.data.Employee
import com.example.data.UserRole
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
    val enabled: Boolean
)

/**
 * Private on-device lookup cache storing ONLY salted PBKDF2 password hashes
 * (never plaintext passwords) so Employee ID / Admin ID login works directly
 * from the sign-in screen after an admin creates accounts.
 */
object LoginDirectoryCache {
    private const val PREFS_NAME = "shiftguard_login_directory"
    private const val KEY_ENTRIES = "entries_json"

    fun syncFromState(
        context: Context,
        employees: List<Employee>,
        roles: List<AccessRole>
    ) {
        val arr = JSONArray()
        employees.filter { it.employeeCode.isNotBlank() && it.loginPasswordHash.isNotBlank() }.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("loginId", e.employeeCode.trim())
                    put("displayName", e.fullName.trim())
                    put("phone", e.phone.trim())
                    put("isAdminPortal", false)
                    put("role", UserRole.EMPLOYEE.name)
                    put("permission", AccessPermission.BRANCH_EDITOR.name)
                    put("branchId", e.branchId)
                    put("branchName", e.branchName)
                    put("passwordHash", e.loginPasswordHash)
                    put("enabled", e.loginEnabled && e.active)
                }
            )
        }
        roles.filter { it.loginId.isNotBlank() && it.loginPasswordHash.isNotBlank() }.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("loginId", r.loginId.trim())
                    put("displayName", r.name.trim())
                    put("phone", r.phone.trim())
                    put("isAdminPortal", true)
                    put("role", r.role)
                    put("permission", r.permission)
                    put("branchId", r.assignedBranchId)
                    put("branchName", r.assignedBranchName)
                    put("passwordHash", r.loginPasswordHash)
                    put("enabled", r.loginEnabled)
                }
            )
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_ENTRIES, arr.toString()).apply()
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

    fun upsertEmployee(
        context: Context,
        id: String,
        employeeCode: String,
        fullName: String,
        phone: String,
        branchId: String,
        branchName: String,
        passwordHash: String,
        enabled: Boolean
    ) {
        val cleanId = employeeCode.trim()
        if (cleanId.isEmpty() || passwordHash.isBlank()) return
        val existing = readAll(context).toMutableList()
        val keyId = id.trim()
        existing.removeAll {
            (!it.isAdminPortal) && (
                (keyId.isNotEmpty() && it.id == keyId) ||
                    it.loginId.equals(cleanId, ignoreCase = true)
                )
        }
        existing.add(
            CachedLoginIdentity(
                id = keyId.ifEmpty { "emp_${cleanId.lowercase()}" },
                loginId = cleanId,
                displayName = fullName.trim().ifBlank { cleanId },
                phone = phone.trim(),
                isAdminPortal = false,
                role = UserRole.EMPLOYEE.name,
                permission = AccessPermission.BRANCH_EDITOR.name,
                branchId = branchId,
                branchName = branchName,
                passwordHash = passwordHash,
                enabled = enabled
            )
        )
        writeAll(context, existing)
    }

    fun upsertAdminRole(
        context: Context,
        role: AccessRole
    ) {
        val cleanId = role.loginId.trim()
        if (cleanId.isEmpty() || role.loginPasswordHash.isBlank()) return
        val existing = readAll(context).toMutableList()
        existing.removeAll {
            it.isAdminPortal && (
                (role.id.isNotBlank() && it.id == role.id) ||
                    it.loginId.equals(cleanId, ignoreCase = true)
                )
        }
        existing.add(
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
                enabled = role.loginEnabled
            )
        )
        writeAll(context, existing)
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
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
