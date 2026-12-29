package com.example.data

import com.example.util.CredentialManagerUtil
import com.example.util.ExternalActions
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * Manages the Owner's 256-bit unguessable multi-device sync channel (/orgSync/{channelId}),
 * idempotent mirroring of existing Owner data, and SHA-256 credential-bound /deviceSessions
 * documents so multiple employees on separate phones connect live to one single Admin app.
 */
internal class OrgSyncManager(private val db: FirebaseFirestore) {

    private val mutex = Mutex()
    @Volatile private var cachedUid: String? = null
    @Volatile private var cachedChannelId: String? = null
    @Volatile private var migratedChannelId: String? = null

    private fun userCol(uid: String, sub: String) =
        db.collection("users").document(uid).collection(sub)

    private fun channelCol(channelId: String, sub: String) =
        db.collection("orgSync").document(channelId).collection(sub)

    suspend fun ensureOwnerChannel(uid: String): String {
        val current = cachedChannelId
        if (cachedUid == uid && current != null && current.length == 64) {
            return current
        }
        return mutex.withLock {
            val recheck = cachedChannelId
            if (cachedUid == uid && recheck != null && recheck.length == 64) {
                return@withLock recheck
            }
            val settingsRef = userCol(uid, "settings").document("org")
            val snap = settingsRef.get().await()
            val existingChannel = snap.getString("syncChannelId").orEmpty()
            val orgName = snap.getString("orgName")?.ifBlank { "ShiftGuard ERP" } ?: "ShiftGuard ERP"
            val channelId = if (existingChannel.length == 64 && existingChannel.all { it in '0'..'9' || it in 'a'..'f' }) {
                existingChannel
            } else {
                CredentialManagerUtil.generateChannelId()
            }

            // Ensure /orgSyncMeta/{channelId} exists so Firestore isChannelOwner() succeeds.
            val metaRef = db.collection("orgSyncMeta").document(channelId)
            val metaSnap = runCatching { metaRef.get().await() }.getOrNull()
            if (metaSnap == null || !metaSnap.exists()) {
                metaRef.set(
                    mapOf(
                        "ownerUid" to uid,
                        "orgName" to orgName.take(120),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Persist syncChannelId privately on /users/{uid}/settings/org.
            if (existingChannel != channelId) {
                if (snap.exists()) {
                    settingsRef.update(
                        mapOf(
                            "syncChannelId" to channelId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    settingsRef.set(
                        mapOf(
                            "orgName" to orgName.take(120),
                            "emergencyPhone" to "112",
                            "emergencyLabel" to "Control Room Helpline",
                            "apkDownloadUrl" to "",
                            "syncChannelId" to channelId,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            cachedUid = uid
            cachedChannelId = channelId
            if (migratedChannelId != channelId) {
                migratedChannelId = channelId
                runCatching { mirrorExistingDataToChannel(uid, channelId) }
            }
            channelId
        }
    }

    /**
     * One-time idempotent mirror so any existing Owner data created before multi-device sync
     * is immediately available inside /orgSync/{channelId} without duplicating or losing records.
     * Strips private password hashes and session keys before copying employees/settings.
     */
    suspend fun mirrorExistingDataToChannel(uid: String, channelId: String) {
        val masterCols = listOf(
            "settings", "departments", "designations", "branches", "shifts",
            "employees", "patrolAreas", "visitChecklists", "waterSchedules",
            "vehicles", "payslips"
        )
        val opCols = listOf(
            "attendance", "patrolLogs", "siteVisits", "tankers", "waterLogs",
            "gatePasses", "onboarding", "panicAlerts", "clientFeedback",
            "chatMessages", "complaintTickets", "regularizations", "leaveRequests"
        )
        for (col in masterCols + opCols) {
            runCatching {
                val srcSnap = userCol(uid, col).get().await()
                for (doc in srcSnap.documents) {
                    val dstRef = channelCol(channelId, col).document(doc.id)
                    val dstSnap = runCatching { dstRef.get().await() }.getOrNull()
                    if (dstSnap != null && dstSnap.exists()) continue
                    val data = doc.data?.toMutableMap() ?: continue
                    if (col == "employees") {
                        data.remove("loginPasswordHash")
                        data.remove("activeSessionKey")
                    }
                    if (col == "settings") {
                        data.remove("syncChannelId")
                    }
                    if (!data.containsKey("createdAt")) {
                        data["createdAt"] = FieldValue.serverTimestamp()
                    }
                    if (col !in setOf("panicAlerts", "chatMessages") && !data.containsKey("updatedAt")) {
                        data["updatedAt"] = FieldValue.serverTimestamp()
                    }
                    runCatching { dstRef.set(data).await() }
                }
            }
        }
    }

    suspend fun mirrorMasterDocSet(channelId: String, sub: String, docId: String, payload: Map<String, Any>) {
        val safe = payload.toMutableMap()
        if (sub == "employees") {
            safe.remove("loginPasswordHash")
            safe.remove("activeSessionKey")
        }
        if (sub == "settings") {
            safe.remove("syncChannelId")
        }
        runCatching { channelCol(channelId, sub).document(docId).set(safe).await() }
    }

    suspend fun mirrorMasterDocUpdate(channelId: String, sub: String, docId: String, updates: Map<String, Any>, fallbackFull: Map<String, Any>? = null) {
        val safeUpdates = updates.toMutableMap()
        if (sub == "employees") {
            safeUpdates.remove("loginPasswordHash")
            safeUpdates.remove("activeSessionKey")
        }
        if (sub == "settings") {
            safeUpdates.remove("syncChannelId")
        }
        if (safeUpdates.isEmpty()) return
        val ref = channelCol(channelId, sub).document(docId)
        val ok = runCatching { ref.update(safeUpdates).await(); true }.getOrDefault(false)
        if (!ok && fallbackFull != null) {
            mirrorMasterDocSet(channelId, sub, docId, fallbackFull)
        }
    }

    suspend fun mirrorMasterDocDelete(channelId: String, sub: String, docId: String) {
        runCatching { channelCol(channelId, sub).document(docId).delete().await() }
    }

    suspend fun upsertDeviceSession(
        uid: String,
        channelId: String,
        sessionKey: String,
        entityId: String,
        loginId: String,
        displayName: String,
        isAdminPortal: Boolean,
        role: String,
        permission: String,
        branchId: String,
        branchName: String,
        orgName: String,
        apkDownloadUrl: String,
        enabled: Boolean
    ) {
        if (sessionKey.length != 64 || channelId.length != 64) return
        val ref = db.collection("deviceSessions").document(sessionKey)
        val existing = ref.get().await()
        val safeUrl = ExternalActions.sanitizeWebUrl(apkDownloadUrl)
        val common = mapOf(
            "ownerUid" to uid,
            "entityId" to entityId.take(128),
            "loginId" to loginId.trim().take(60),
            "displayName" to displayName.trim().take(120).ifBlank { loginId.trim().take(60) },
            "isAdminPortal" to isAdminPortal,
            "role" to UserRole.fromRaw(role).name,
            "permission" to AccessPermission.fromRaw(permission).name,
            "branchId" to branchId.take(128),
            "branchName" to branchName.take(120),
            "orgName" to orgName.trim().take(120).ifBlank { "ShiftGuard ERP" },
            "apkDownloadUrl" to safeUrl,
            "channelId" to channelId,
            "enabled" to enabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing.exists()) {
            if (existing.getString("ownerUid") == uid) {
                ref.update(common - "ownerUid" - "channelId").await()
            } else {
                throw IllegalStateException("This Login ID & Password conflicts with another organization. Please regenerate a new password.")
            }
        } else {
            ref.set(common + ("createdAt" to FieldValue.serverTimestamp())).await()
        }
    }

    suspend fun deleteDeviceSessionDoc(uid: String, sessionKey: String) {
        if (sessionKey.length != 64) return
        runCatching {
            val ref = db.collection("deviceSessions").document(sessionKey)
            val snap = ref.get().await()
            if (snap.exists() && snap.getString("ownerUid") == uid) {
                ref.delete().await()
            }
        }
    }

    suspend fun updateExistingDeviceSessionMeta(
        uid: String,
        channelId: String,
        sessionKey: String,
        entityId: String,
        loginId: String,
        displayName: String,
        isAdminPortal: Boolean,
        role: String,
        permission: String,
        branchId: String,
        branchName: String,
        orgName: String,
        apkDownloadUrl: String,
        enabled: Boolean
    ) {
        if (sessionKey.length != 64) return
        runCatching {
            upsertDeviceSession(
                uid, channelId, sessionKey, entityId, loginId, displayName,
                isAdminPortal, role, permission, branchId, branchName,
                orgName, apkDownloadUrl, enabled
            )
        }
    }
}
