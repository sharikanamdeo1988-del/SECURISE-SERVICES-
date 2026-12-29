package com.example.data

import com.example.util.CredentialManagerUtil
import com.example.util.ExternalActions
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ErpRepository(
    private val db: FirebaseFirestore,
    private val sessionChannelId: String? = null,
    private val isCredentialSession: Boolean = false
) : ErpDataSource {

    private val auth = Firebase.auth
    private val syncManager = OrgSyncManager(db)

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to manage organization settings.")
    }

    private fun userCol(uid: String, sub: String) =
        db.collection("users").document(uid).collection(sub)

    private fun channelCol(channelId: String, sub: String) =
        db.collection("orgSync").document(channelId).collection(sub)

    private suspend fun resolveChannelId(): String {
        if (isCredentialSession) {
            val ch = sessionChannelId.orEmpty()
            require(ch.length == 64 && ch.all { it in '0'..'9' || it in 'a'..'f' }) {
                "Multi-Device sync session is missing or expired. Please sign in again."
            }
            return ch
        }
        return syncManager.ensureOwnerChannel(requireUserId())
    }

    private fun sanitizeDocId(raw: String): String {
        val clean = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return clean.take(128).ifBlank { "device_${System.currentTimeMillis()}" }
    }

    private inline fun <reified T : Any> observeChannelCol(
        sub: String,
        orderByField: String? = null,
        descending: Boolean = true
    ): Flow<List<T>> = flow {
        val channelId = resolveChannelId()
        val path = "orgSync/$channelId/$sub"
        val baseQuery: Query = if (orderByField != null) {
            channelCol(channelId, sub).orderBy(
                orderByField,
                if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING
            )
        } else {
            channelCol(channelId, sub)
        }
        emitAll(
            baseQuery.snapshots()
                .map { snap ->
                    snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null) handleFirestoreError(toLog, OperationType.LIST, path)
                    throw error
                }
        )
    }

    private inline fun <reified T : Any> observeOwnerCol(
        sub: String,
        orderByField: String? = null,
        descending: Boolean = true
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/$sub"
        val baseQuery: Query = if (orderByField != null) {
            userCol(uid, sub).orderBy(
                orderByField,
                if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING
            )
        } else {
            userCol(uid, sub)
        }
        emitAll(
            baseQuery.snapshots()
                .map { snap ->
                    snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeOrgSettings(): Flow<OrgSettings?> = flow {
        val ref = if (isCredentialSession) {
            channelCol(resolveChannelId(), "settings").document("org")
        } else {
            userCol(requireUserId(), "settings").document("org")
        }
        emitAll(
            ref.snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(OrgSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null) handleFirestoreError(toLog, OperationType.GET, ref.path)
                    throw error
                }
        )
    }

    // Master collections (Owner observes private /users/{uid}; employees read live /orgSync/{channelId})
    override fun observeDepartments(): Flow<List<Department>> =
        if (isCredentialSession) observeChannelCol("departments", "createdAt", false)
        else observeOwnerCol("departments", "createdAt", false)

    override fun observeDesignations(): Flow<List<Designation>> =
        if (isCredentialSession) observeChannelCol("designations", "createdAt", false)
        else observeOwnerCol("designations", "createdAt", false)

    override fun observeBranches(): Flow<List<Branch>> =
        if (isCredentialSession) observeChannelCol("branches", "createdAt", false)
        else observeOwnerCol("branches", "createdAt", false)

    override fun observeAccessRoles(): Flow<List<AccessRole>> =
        if (isCredentialSession) flowOf(emptyList())
        else observeOwnerCol("accessRoles", "createdAt", false)

    override fun observeEmployees(): Flow<List<Employee>> =
        if (isCredentialSession) observeChannelCol("employees", "createdAt", false)
        else observeOwnerCol("employees", "createdAt", false)

    override fun observeShifts(): Flow<List<WorkShift>> =
        if (isCredentialSession) observeChannelCol("shifts", "createdAt", false)
        else observeOwnerCol("shifts", "createdAt", false)

    override fun observePatrolAreas(): Flow<List<PatrolArea>> =
        if (isCredentialSession) observeChannelCol("patrolAreas", "createdAt", false)
        else observeOwnerCol("patrolAreas", "createdAt", false)

    override fun observeVisitChecklists(): Flow<List<VisitChecklistItem>> =
        if (isCredentialSession) observeChannelCol("visitChecklists", "createdAt", false)
        else observeOwnerCol("visitChecklists", "createdAt", false)

    override fun observeWaterSchedules(): Flow<List<WaterSchedule>> =
        if (isCredentialSession) observeChannelCol("waterSchedules", "createdAt", false)
        else observeOwnerCol("waterSchedules", "createdAt", false)

    override fun observeVehicles(): Flow<List<RegisteredVehicle>> =
        if (isCredentialSession) observeChannelCol("vehicles", "createdAt", true)
        else observeOwnerCol("vehicles", "createdAt", true)

    override fun observePayslips(): Flow<List<PayslipRecord>> =
        if (isCredentialSession) observeChannelCol("payslips", "generatedAtMs", true)
        else observeOwnerCol("payslips", "generatedAtMs", true)

    // Operational collections — ALWAYS live via /orgSync/{channelId} so Admin monitors all phones in real time!
    override fun observeAttendance(): Flow<List<AttendanceLog>> = observeChannelCol("attendance", "punchInMs", true)
    override fun observePatrolLogs(): Flow<List<PatrolLog>> = observeChannelCol("patrolLogs", "checkInMs", true)
    override fun observeSiteVisits(): Flow<List<SiteVisit>> = observeChannelCol("siteVisits", "startTimeMs", true)
    override fun observeTankers(): Flow<List<TankerLog>> = observeChannelCol("tankers", "timeInMs", true)
    override fun observeWaterLogs(): Flow<List<WaterMotorLog>> = observeChannelCol("waterLogs", "createdAt", true)
    override fun observeGatePasses(): Flow<List<GatePass>> = observeChannelCol("gatePasses", "timeInMs", true)
    override fun observeOnboarding(): Flow<List<OnboardingRecord>> = observeChannelCol("onboarding", "createdAt", true)
    override fun observePanicAlerts(): Flow<List<PanicAlert>> = observeChannelCol("panicAlerts", "triggeredAtMs", true)
    override fun observeClientFeedback(): Flow<List<ClientFeedback>> = observeChannelCol("clientFeedback", "createdAtMs", true)
    override fun observeChatMessages(): Flow<List<ChatMessage>> = observeChannelCol("chatMessages", "sentAtMs", false)
    override fun observeComplaintTickets(): Flow<List<ComplaintTicket>> = observeChannelCol("complaintTickets", "createdAtMs", true)
    override fun observeRegularizations(): Flow<List<AttendanceRegularization>> = observeChannelCol("regularizations", "createdAtMs", true)
    override fun observeLeaveRequests(): Flow<List<LeaveRequest>> = observeChannelCol("leaveRequests", "createdAtMs", true)
    override fun observeDeviceSessions(): Flow<List<EmployeeDeviceSession>> = observeChannelCol("employeeSessions", "lastSeenMs", true)

    private suspend fun safeOwnerWrite(
        op: OperationType,
        pathHint: String,
        block: suspend (uid: String, channelId: String) -> Unit
    ): Result<Unit> {
        return try {
            if (isCredentialSession) {
                throw IllegalStateException("Only the Organization Admin (signed in with Google) can change this setting.")
            }
            val uid = requireUserId()
            val channelId = syncManager.ensureOwnerChannel(uid)
            block(uid, channelId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, pathHint)
            Result.failure(e)
        }
    }

    private suspend fun safeChannelWrite(
        op: OperationType,
        pathHint: String,
        block: suspend (channelId: String) -> Unit
    ): Result<Unit> {
        return try {
            val channelId = resolveChannelId()
            block(channelId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, pathHint)
            Result.failure(e)
        }
    }

    private suspend fun deleteMasterDoc(sub: String, docId: String): Result<Unit> =
        safeOwnerWrite(OperationType.DELETE, "$sub/$docId") { uid, channelId ->
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            userCol(uid, sub).document(docId).delete().await()
            syncManager.mirrorMasterDocDelete(channelId, sub, docId)
        }

    private suspend fun deleteChannelDoc(sub: String, docId: String): Result<Unit> =
        safeOwnerWrite(OperationType.DELETE, "orgSync/$sub/$docId") { _, channelId ->
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            channelCol(channelId, sub).document(docId).delete().await()
        }

    // --- Org Settings ---
    override suspend fun saveOrgSettings(
        orgName: String,
        emergencyPhone: String,
        emergencyLabel: String,
        apkDownloadUrl: String
    ): Result<Unit> = safeOwnerWrite(OperationType.WRITE, "settings/org") { uid, channelId ->
        val ref = userCol(uid, "settings").document("org")
        val existing = ref.get().await()
        val cleanOrg = orgName.trim().take(120).ifBlank { "ShiftGuard ERP" }
        val cleanPhone = emergencyPhone.trim().take(30)
        val cleanLabel = emergencyLabel.trim().take(80).ifBlank { "Control Room Helpline" }
        val cleanUrl = ExternalActions.sanitizeWebUrl(apkDownloadUrl)
        require(cleanPhone.length >= 3) { "Enter a valid emergency contact number." }
        val fullPayload = mapOf(
            "orgName" to cleanOrg,
            "emergencyPhone" to cleanPhone,
            "emergencyLabel" to cleanLabel,
            "apkDownloadUrl" to cleanUrl,
            "syncChannelId" to channelId,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing.exists()) {
            ref.update(
                mapOf(
                    "orgName" to cleanOrg,
                    "emergencyPhone" to cleanPhone,
                    "emergencyLabel" to cleanLabel,
                    "apkDownloadUrl" to cleanUrl,
                    "syncChannelId" to channelId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.set(fullPayload).await()
        }
        runCatching {
            db.collection("orgSyncMeta").document(channelId).update(
                mapOf("orgName" to cleanOrg, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }
        syncManager.mirrorMasterDocSet(channelId, "settings", "org", fullPayload)
    }

    private suspend fun upsertLoginDirectoryEntry(
        uid: String,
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
        passwordHash: String,
        enabled: Boolean
    ) {
        val cleanHash = passwordHash.trim().take(200)
        if (!cleanHash.startsWith("pbkdf2$")) return
        val key = CredentialManagerUtil.loginDirectoryKey(loginId, isAdminPortal)
        if (key.length < 5) return
        val safeUrl = ExternalActions.sanitizeWebUrl(apkDownloadUrl)
        val ref = db.collection("loginDirectory").document(key)
        val existing = ref.get().await()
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
            "passwordHash" to cleanHash,
            "enabled" to enabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing.exists()) {
            if (existing.getString("ownerUid") == uid) {
                ref.update(common - "ownerUid").await()
            } else {
                throw IllegalStateException("Login ID '$loginId' is already in use by another organization. Tap Auto-Generate for a unique ID.")
            }
        } else {
            ref.set(common + ("createdAt" to FieldValue.serverTimestamp())).await()
        }
    }

    private suspend fun deleteLoginDirectoryEntry(uid: String, loginId: String, isAdminPortal: Boolean) {
        val key = CredentialManagerUtil.loginDirectoryKey(loginId, isAdminPortal)
        if (key.length < 5) return
        runCatching {
            val ref = db.collection("loginDirectory").document(key)
            val snap = ref.get().await()
            if (snap.exists() && snap.getString("ownerUid") == uid) {
                ref.delete().await()
            }
        }
    }

    private suspend fun loadOrgSummary(uid: String): Pair<String, String> = runCatching {
        val snap = userCol(uid, "settings").document("org").get().await()
        val org = snap.getString("orgName")?.ifBlank { "ShiftGuard ERP" } ?: "ShiftGuard ERP"
        val apk = snap.getString("apkDownloadUrl").orEmpty()
        org to apk
    }.getOrDefault("ShiftGuard ERP" to "")

    // --- Departments & Designations ---
    override suspend fun addDepartment(d: Department): Result<Unit> = safeOwnerWrite(OperationType.CREATE, "departments") { uid, channelId ->
        require(d.name.isNotBlank()) { "Department name is required." }
        val docRef = userCol(uid, "departments").document()
        val payload = mapOf(
            "name" to d.name.trim().take(100),
            "code" to d.code.trim().uppercase(Locale.US).take(30),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        syncManager.mirrorMasterDocSet(channelId, "departments", docRef.id, payload)
    }

    override suspend fun deleteDepartment(id: String) = deleteMasterDoc("departments", id)

    override suspend fun addDesignation(d: Designation): Result<Unit> = safeOwnerWrite(OperationType.CREATE, "designations") { uid, channelId ->
        require(d.name.isNotBlank()) { "Designation name is required." }
        val docRef = userCol(uid, "designations").document()
        val payload = mapOf(
            "name" to d.name.trim().take(100),
            "departmentName" to d.departmentName.trim().take(100),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        syncManager.mirrorMasterDocSet(channelId, "designations", docRef.id, payload)
    }

    override suspend fun deleteDesignation(id: String) = deleteMasterDoc("designations", id)

    // --- Branches ---
    override suspend fun addBranch(b: Branch): Result<Unit> = safeOwnerWrite(OperationType.CREATE, "branches") { uid, channelId ->
        require(b.name.isNotBlank()) { "Branch name is required." }
        val docRef = userCol(uid, "branches").document()
        val payload = mapOf(
            "name" to b.name.trim().take(120),
            "code" to b.code.trim().take(30).ifBlank { "BR" },
            "address" to b.address.trim().take(250),
            "city" to b.city.trim().take(80),
            "supervisorName" to b.supervisorName.trim().take(100),
            "supervisorPhone" to b.supervisorPhone.trim().take(30),
            "latitude" to b.latitude.coerceIn(-90.0, 90.0),
            "longitude" to b.longitude.coerceIn(-180.0, 180.0),
            "radiusMeters" to b.radiusMeters.coerceIn(0L, 50000L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        syncManager.mirrorMasterDocSet(channelId, "branches", docRef.id, payload)
    }

    override suspend fun deleteBranch(id: String) = deleteMasterDoc("branches", id)

    // --- Access Roles (Owner-only credential store + deviceSessions binding) ---
    override suspend fun addAccessRole(r: AccessRole, rawPassword: String?): Result<Unit> =
        safeOwnerWrite(OperationType.CREATE, "accessRoles") { uid, channelId ->
            require(r.name.isNotBlank()) { "Name is required." }
            val docRef = userCol(uid, "accessRoles").document()
            val cleanLoginId = r.loginId.trim().take(60)
            val cleanHash = r.loginPasswordHash.take(200)
            val sessionKey = if (cleanLoginId.isNotBlank() && !rawPassword.isNullOrBlank()) {
                CredentialManagerUtil.deviceSessionKey(cleanLoginId, rawPassword, isAdminPortal = true)
            } else ""
            docRef.set(
                mapOf(
                    "name" to r.name.trim().take(120),
                    "email" to r.email.trim().take(160),
                    "phone" to r.phone.trim().take(30),
                    "role" to UserRole.fromRaw(r.role).name,
                    "permission" to AccessPermission.fromRaw(r.permission).name,
                    "assignedBranchId" to r.assignedBranchId.take(128),
                    "assignedBranchName" to r.assignedBranchName.take(120),
                    "loginId" to cleanLoginId,
                    "loginPasswordHash" to cleanHash,
                    "activeSessionKey" to sessionKey,
                    "loginEnabled" to r.loginEnabled,
                    "passwordUpdatedAtMs" to r.passwordUpdatedAtMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (cleanLoginId.isNotBlank() && cleanHash.startsWith("pbkdf2$")) {
                val (org, apk) = loadOrgSummary(uid)
                upsertLoginDirectoryEntry(
                    uid, docRef.id, cleanLoginId, r.name, true, r.role, r.permission,
                    r.assignedBranchId, r.assignedBranchName, org, apk, cleanHash, r.loginEnabled
                )
                if (sessionKey.length == 64) {
                    syncManager.upsertDeviceSession(
                        uid, channelId, sessionKey, docRef.id, cleanLoginId, r.name, true,
                        r.role, r.permission, r.assignedBranchId, r.assignedBranchName,
                        org, apk, r.loginEnabled
                    )
                }
            }
        }

    override suspend fun updateAccessRolePermission(id: String, permission: AccessPermission): Result<Unit> =
        safeOwnerWrite(OperationType.UPDATE, "accessRoles/$id") { uid, channelId ->
            val ref = userCol(uid, "accessRoles").document(id)
            ref.update(mapOf("permission" to permission.name, "updatedAt" to FieldValue.serverTimestamp())).await()
            val snap = runCatching { ref.get().await() }.getOrNull() ?: return@safeOwnerWrite
            val loginId = snap.getString("loginId").orEmpty()
            val hash = snap.getString("loginPasswordHash").orEmpty()
            val sessionKey = snap.getString("activeSessionKey").orEmpty()
            val (org, apk) = loadOrgSummary(uid)
            val enabled = snap.getBoolean("loginEnabled") ?: true
            if (loginId.isNotBlank() && hash.startsWith("pbkdf2$")) {
                upsertLoginDirectoryEntry(
                    uid, id, loginId, snap.getString("name").orEmpty(), true,
                    snap.getString("role").orEmpty(), permission.name,
                    snap.getString("assignedBranchId").orEmpty(),
                    snap.getString("assignedBranchName").orEmpty(),
                    org, apk, hash, enabled
                )
            }
            if (sessionKey.length == 64) {
                syncManager.updateExistingDeviceSessionMeta(
                    uid, channelId, sessionKey, id, loginId, snap.getString("name").orEmpty(), true,
                    snap.getString("role").orEmpty(), permission.name,
                    snap.getString("assignedBranchId").orEmpty(),
                    snap.getString("assignedBranchName").orEmpty(),
                    org, apk, enabled
                )
            }
        }

    override suspend fun updateAccessRoleCredentials(
        id: String,
        loginId: String,
        phone: String,
        passwordHash: String?,
        loginEnabled: Boolean,
        rawPassword: String?
    ): Result<Unit> = safeOwnerWrite(OperationType.UPDATE, "accessRoles/$id") { uid, channelId ->
        require(loginId.isNotBlank()) { "Login ID is required." }
        val ref = userCol(uid, "accessRoles").document(id)
        val prev = runCatching { ref.get().await() }.getOrNull()
        val oldLoginId = prev?.getString("loginId").orEmpty()
        val oldSessionKey = prev?.getString("activeSessionKey").orEmpty()
        val cleanLoginId = loginId.trim().take(60)
        val newSessionKey = when {
            !rawPassword.isNullOrBlank() -> CredentialManagerUtil.deviceSessionKey(cleanLoginId, rawPassword, true)
            oldLoginId.equals(cleanLoginId, ignoreCase = true) -> oldSessionKey
            else -> ""
        }
        val updates = mutableMapOf<String, Any>(
            "loginId" to cleanLoginId,
            "phone" to phone.trim().take(30),
            "loginEnabled" to loginEnabled,
            "activeSessionKey" to newSessionKey,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!passwordHash.isNullOrBlank()) {
            updates["loginPasswordHash"] = passwordHash.take(200)
            updates["passwordUpdatedAtMs"] = System.currentTimeMillis()
        }
        ref.update(updates).await()
        if (oldLoginId.isNotBlank() && !oldLoginId.equals(cleanLoginId, ignoreCase = true)) {
            deleteLoginDirectoryEntry(uid, oldLoginId, isAdminPortal = true)
        }
        if (oldSessionKey.length == 64 && oldSessionKey != newSessionKey) {
            syncManager.deleteDeviceSessionDoc(uid, oldSessionKey)
        }
        val finalHash = passwordHash?.takeIf { it.isNotBlank() } ?: prev?.getString("loginPasswordHash").orEmpty()
        if (prev != null) {
            val (org, apk) = loadOrgSummary(uid)
            val name = prev.getString("name").orEmpty()
            val role = prev.getString("role").orEmpty()
            val perm = prev.getString("permission").orEmpty()
            val bId = prev.getString("assignedBranchId").orEmpty()
            val bName = prev.getString("assignedBranchName").orEmpty()
            if (finalHash.startsWith("pbkdf2$")) {
                upsertLoginDirectoryEntry(uid, id, cleanLoginId, name, true, role, perm, bId, bName, org, apk, finalHash, loginEnabled)
            }
            if (newSessionKey.length == 64) {
                syncManager.upsertDeviceSession(uid, channelId, newSessionKey, id, cleanLoginId, name, true, role, perm, bId, bName, org, apk, loginEnabled)
            }
        }
    }

    override suspend fun deleteAccessRole(id: String): Result<Unit> =
        safeOwnerWrite(OperationType.DELETE, "accessRoles/$id") { uid, channelId ->
            val ref = userCol(uid, "accessRoles").document(id)
            val prev = runCatching { ref.get().await() }.getOrNull()
            val oldLoginId = prev?.getString("loginId").orEmpty()
            val oldSessionKey = prev?.getString("activeSessionKey").orEmpty()
            ref.delete().await()
            if (oldLoginId.isNotBlank()) deleteLoginDirectoryEntry(uid, oldLoginId, isAdminPortal = true)
            if (oldSessionKey.length == 64) syncManager.deleteDeviceSessionDoc(uid, oldSessionKey)
            runCatching { channelCol(channelId, "employeeSessions").document(sanitizeDocId(id)).delete().await() }
        }

    // --- Employees ---
    override suspend fun addEmployee(e: Employee, rawPassword: String?): Result<Unit> =
        safeOwnerWrite(OperationType.CREATE, "employees") { uid, channelId ->
            require(e.fullName.isNotBlank()) { "Employee name is required." }
            val docRef = userCol(uid, "employees").document()
            val cleanCode = e.employeeCode.trim().take(40).ifBlank { "EMP-${System.currentTimeMillis() % 10000}" }
            val cleanHash = e.loginPasswordHash.take(200)
            val sessionKey = if (!rawPassword.isNullOrBlank()) {
                CredentialManagerUtil.deviceSessionKey(cleanCode, rawPassword, isAdminPortal = false)
            } else ""
            val payload = mapOf(
                "employeeCode" to cleanCode,
                "fullName" to e.fullName.trim().take(120),
                "departmentName" to e.departmentName.trim().take(100),
                "designation" to e.designation.trim().take(100).ifBlank { "Staff" },
                "phone" to e.phone.trim().take(30),
                "email" to e.email.trim().take(160),
                "branchId" to e.branchId.take(128),
                "branchName" to e.branchName.take(120),
                "shiftId" to e.shiftId.take(128),
                "shiftName" to e.shiftName.take(100),
                "active" to e.active,
                "loginPasswordHash" to cleanHash,
                "activeSessionKey" to sessionKey,
                "loginEnabled" to e.loginEnabled,
                "passwordUpdatedAtMs" to e.passwordUpdatedAtMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            syncManager.mirrorMasterDocSet(channelId, "employees", docRef.id, payload)
            if (cleanHash.startsWith("pbkdf2$")) {
                val (org, apk) = loadOrgSummary(uid)
                upsertLoginDirectoryEntry(
                    uid, docRef.id, cleanCode, e.fullName, false,
                    UserRole.EMPLOYEE.name, AccessPermission.BRANCH_EDITOR.name,
                    e.branchId, e.branchName, org, apk, cleanHash, e.loginEnabled && e.active
                )
                if (sessionKey.length == 64) {
                    syncManager.upsertDeviceSession(
                        uid, channelId, sessionKey, docRef.id, cleanCode, e.fullName, false,
                        UserRole.EMPLOYEE.name, AccessPermission.BRANCH_EDITOR.name,
                        e.branchId, e.branchName, org, apk, e.loginEnabled && e.active
                    )
                }
            }
        }

    override suspend fun updateEmployeeCredentials(
        id: String,
        employeeCode: String,
        phone: String,
        passwordHash: String?,
        loginEnabled: Boolean,
        rawPassword: String?
    ): Result<Unit> = safeOwnerWrite(OperationType.UPDATE, "employees/$id") { uid, channelId ->
        require(employeeCode.isNotBlank()) { "Employee ID is required." }
        val ref = userCol(uid, "employees").document(id)
        val prev = runCatching { ref.get().await() }.getOrNull()
        val oldCode = prev?.getString("employeeCode").orEmpty()
        val oldSessionKey = prev?.getString("activeSessionKey").orEmpty()
        val cleanCode = employeeCode.trim().take(40)
        val newSessionKey = when {
            !rawPassword.isNullOrBlank() -> CredentialManagerUtil.deviceSessionKey(cleanCode, rawPassword, false)
            oldCode.equals(cleanCode, ignoreCase = true) -> oldSessionKey
            else -> ""
        }
        val updates = mutableMapOf<String, Any>(
            "employeeCode" to cleanCode,
            "phone" to phone.trim().take(30),
            "loginEnabled" to loginEnabled,
            "activeSessionKey" to newSessionKey,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!passwordHash.isNullOrBlank()) {
            updates["loginPasswordHash"] = passwordHash.take(200)
            updates["passwordUpdatedAtMs"] = System.currentTimeMillis()
        }
        ref.update(updates).await()
        syncManager.mirrorMasterDocUpdate(channelId, "employees", id, updates)
        if (oldCode.isNotBlank() && !oldCode.equals(cleanCode, ignoreCase = true)) {
            deleteLoginDirectoryEntry(uid, oldCode, isAdminPortal = false)
        }
        if (oldSessionKey.length == 64 && oldSessionKey != newSessionKey) {
            syncManager.deleteDeviceSessionDoc(uid, oldSessionKey)
        }
        val finalHash = passwordHash?.takeIf { it.isNotBlank() } ?: prev?.getString("loginPasswordHash").orEmpty()
        if (prev != null) {
            val (org, apk) = loadOrgSummary(uid)
            val isActive = prev.getBoolean("active") ?: true
            val name = prev.getString("fullName").orEmpty()
            val bId = prev.getString("branchId").orEmpty()
            val bName = prev.getString("branchName").orEmpty()
            if (finalHash.startsWith("pbkdf2$")) {
                upsertLoginDirectoryEntry(
                    uid, id, cleanCode, name, false,
                    UserRole.EMPLOYEE.name, AccessPermission.BRANCH_EDITOR.name,
                    bId, bName, org, apk, finalHash, loginEnabled && isActive
                )
            }
            if (newSessionKey.length == 64) {
                syncManager.upsertDeviceSession(
                    uid, channelId, newSessionKey, id, cleanCode, name, false,
                    UserRole.EMPLOYEE.name, AccessPermission.BRANCH_EDITOR.name,
                    bId, bName, org, apk, loginEnabled && isActive
                )
            }
        }
    }

    override suspend fun deleteEmployee(id: String): Result<Unit> =
        safeOwnerWrite(OperationType.DELETE, "employees/$id") { uid, channelId ->
            val ref = userCol(uid, "employees").document(id)
            val prev = runCatching { ref.get().await() }.getOrNull()
            val oldCode = prev?.getString("employeeCode").orEmpty()
            val oldSessionKey = prev?.getString("activeSessionKey").orEmpty()
            ref.delete().await()
            syncManager.mirrorMasterDocDelete(channelId, "employees", id)
            if (oldCode.isNotBlank()) deleteLoginDirectoryEntry(uid, oldCode, isAdminPortal = false)
            if (oldSessionKey.length == 64) syncManager.deleteDeviceSessionDoc(uid, oldSessionKey)
            runCatching { channelCol(channelId, "employeeSessions").document(sanitizeDocId(id)).delete().await() }
        }

    // --- Shifts ---
    override suspend fun addShift(s: WorkShift): Result<Unit> = safeOwnerWrite(OperationType.CREATE, "shifts") { uid, channelId ->
        require(s.name.isNotBlank()) { "Shift name is required." }
        val duty = if (s.dutyHours > 0.0) s.dutyHours else calculateDutyHours(s.startTime, s.endTime)
        val docRef = userCol(uid, "shifts").document()
        val payload = mapOf(
            "name" to s.name.trim().take(80),
            "startTime" to s.startTime.trim().take(20),
            "endTime" to s.endTime.trim().take(20),
            "dutyHours" to duty.coerceIn(0.0, 24.0),
            "graceMinutes" to s.graceMinutes.coerceIn(0L, 240L),
            "nightShift" to s.nightShift,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        syncManager.mirrorMasterDocSet(channelId, "shifts", docRef.id, payload)
    }

    override suspend fun deleteShift(id: String) = deleteMasterDoc("shifts", id)

    // --- Attendance (Live shared via /orgSync/{channelId}) ---
    override suspend fun punchIn(
        employeeId: String,
        employeeName: String,
        departmentName: String,
        designation: String,
        branchId: String,
        branchName: String,
        shiftId: String,
        shiftName: String,
        notes: String,
        status: AttendanceStatus,
        lat: Double,
        lng: Double,
        distanceMeters: Long,
        geofenceOk: Boolean,
        selfiePath: String
    ): Result<Unit> = safeChannelWrite(OperationType.CREATE, "attendance") { channelId ->
        require(employeeName.isNotBlank()) { "Employee name required." }
        val now = System.currentTimeMillis()
        channelCol(channelId, "attendance").document().set(
            mapOf(
                "employeeId" to employeeId.take(128),
                "employeeName" to employeeName.trim().take(120),
                "departmentName" to departmentName.trim().take(100),
                "designation" to designation.trim().take(100),
                "branchId" to branchId.take(128),
                "branchName" to branchName.take(120),
                "shiftId" to shiftId.take(128),
                "shiftName" to shiftName.take(100),
                "dateKey" to todayDateKey(now),
                "punchInMs" to now,
                "punchOutMs" to 0L,
                "durationMinutes" to 0L,
                "status" to status.name,
                "notes" to notes.trim().take(300),
                "punchInLat" to lat.coerceIn(-90.0, 90.0),
                "punchInLng" to lng.coerceIn(-180.0, 180.0),
                "punchInDistanceMeters" to distanceMeters.coerceIn(-1L, 10_000_000L),
                "punchInGeofenceOk" to geofenceOk,
                "punchInSelfiePath" to selfiePath.take(500),
                "punchOutLat" to 0.0,
                "punchOutLng" to 0.0,
                "punchOutDistanceMeters" to -1L,
                "punchOutGeofenceOk" to true,
                "punchOutSelfiePath" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun punchOut(
        log: AttendanceLog,
        notes: String,
        lat: Double,
        lng: Double,
        distanceMeters: Long,
        geofenceOk: Boolean,
        selfiePath: String,
        shiftDutyHours: Double
    ): Result<Unit> = safeChannelWrite(OperationType.UPDATE, "attendance/${log.id}") { channelId ->
        val now = System.currentTimeMillis()
        val mins = ((now - log.punchInMs).coerceAtLeast(0L) / 60_000L)
        val autoStatus = evaluateDutyStatus(mins, shiftDutyHours)
        channelCol(channelId, "attendance").document(log.id).update(
            mapOf(
                "punchOutMs" to now,
                "durationMinutes" to mins,
                "status" to autoStatus.name,
                "notes" to notes.trim().take(300),
                "punchOutLat" to lat.coerceIn(-90.0, 90.0),
                "punchOutLng" to lng.coerceIn(-180.0, 180.0),
                "punchOutDistanceMeters" to distanceMeters.coerceIn(-1L, 10_000_000L),
                "punchOutGeofenceOk" to geofenceOk,
                "punchOutSelfiePath" to selfiePath.take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deleteAttendance(id: String) = deleteChannelDoc("attendance", id)

    // --- Night Patrolling ---
    override suspend fun addPatrolArea(a: PatrolArea): Result<Unit> = safeOwnerWrite(OperationType.CREATE, "patrolAreas") { uid, channelId ->
        require(a.name.isNotBlank()) { "Patrol area name is required." }
        val docRef = userCol(uid, "patrolAreas").document()
        val payload = mapOf(
            "name" to a.name.trim().take(120),
            "code" to a.code.trim().take(40).ifBlank { "CP" },
            "branchId" to a.branchId.take(128),
            "branchName" to a.branchName.take(120),
            "description" to a.description.trim().take(300),
            "expectedRounds" to a.expectedRounds.coerceIn(1L, 100L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        syncManager.mirrorMasterDocSet(channelId, "patrolAreas", docRef.id, payload)
    }

    override suspend fun deletePatrolArea(id: String) = deleteMasterDoc("patrolAreas", id)

    override suspend fun logPatrolCheckIn(p: PatrolLog): Result<Unit> = safeChannelWrite(OperationType.CREATE, "patrolLogs") { channelId ->
        require(p.areaName.isNotBlank()) { "Checkpoint area is required." }
        val now = if (p.checkInMs > 0L) p.checkInMs else System.currentTimeMillis()
        channelCol(channelId, "patrolLogs").document().set(
            mapOf(
                "areaId" to p.areaId.take(128),
                "areaName" to p.areaName.trim().take(120),
                "branchId" to p.branchId.take(128),
                "branchName" to p.branchName.take(120),
                "guardName" to p.guardName.trim().take(120).ifBlank { "Guard" },
                "shiftName" to p.shiftName.trim().take(100),
                "dateKey" to todayDateKey(now),
                "checkInMs" to now,
                "status" to PatrolStatus.fromRaw(p.status).name,
                "remarks" to p.remarks.trim().take(400),
                "photoPath" to p.photoPath.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deletePatrolLog(id: String) = deleteChannelDoc("patrolLogs", id)

    // --- Site Visit Checklists & Visits ---
    override suspend fun addVisitChecklistItem(item: VisitChecklistItem): Result<Unit> =
        safeOwnerWrite(OperationType.CREATE, "visitChecklists") { uid, channelId ->
            require(item.title.isNotBlank()) { "Checklist item title is required." }
            val docRef = userCol(uid, "visitChecklists").document()
            val payload = mapOf(
                "branchId" to item.branchId.take(128),
                "branchName" to item.branchName.take(120),
                "title" to item.title.trim().take(200),
                "required" to item.required,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            syncManager.mirrorMasterDocSet(channelId, "visitChecklists", docRef.id, payload)
        }

    override suspend fun deleteVisitChecklistItem(id: String) = deleteMasterDoc("visitChecklists", id)

    override suspend fun startSiteVisit(v: SiteVisit): Result<Unit> =
        safeChannelWrite(OperationType.CREATE, "siteVisits") { channelId ->
            require(v.visitorName.isNotBlank()) { "Visitor / Officer name is required." }
            val now = if (v.startTimeMs > 0L) v.startTimeMs else System.currentTimeMillis()
            channelCol(channelId, "siteVisits").document().set(
                mapOf(
                    "branchId" to v.branchId.take(128),
                    "branchName" to v.branchName.take(120),
                    "visitorName" to v.visitorName.trim().take(120),
                    "purpose" to v.purpose.trim().take(250),
                    "dateKey" to todayDateKey(now),
                    "startTimeMs" to now,
                    "endTimeMs" to 0L,
                    "startOdometerKm" to v.startOdometerKm.coerceIn(0.0, 9_999_999.0),
                    "endOdometerKm" to 0.0,
                    "distanceKm" to 0.0,
                    "startPhotoPath" to v.startPhotoPath.take(500),
                    "endPhotoPath" to "",
                    "startLat" to v.startLat.coerceIn(-90.0, 90.0),
                    "startLng" to v.startLng.coerceIn(-180.0, 180.0),
                    "endLat" to 0.0,
                    "endLng" to 0.0,
                    "checklistResults" to v.checklistResults.take(40).map { it.take(200) },
                    "remarks" to v.remarks.trim().take(400),
                    "visitStatus" to VisitStatus.IN_PROGRESS.name,
                    "approvalStatus" to ApprovalStatus.PENDING.name,
                    "approvalNote" to "",
                    "approvedBy" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun completeSiteVisit(
        visit: SiteVisit,
        endOdometerKm: Double,
        endPhotoPath: String,
        endLat: Double,
        endLng: Double,
        checklistResults: List<String>,
        remarks: String
    ): Result<Unit> = safeChannelWrite(OperationType.UPDATE, "siteVisits/${visit.id}") { channelId ->
        val safeEnd = endOdometerKm.coerceIn(0.0, 9_999_999.0)
        val distance = (safeEnd - visit.startOdometerKm).coerceAtLeast(0.0)
        val roundedDist = kotlin.math.round(distance * 100.0) / 100.0
        channelCol(channelId, "siteVisits").document(visit.id).update(
            mapOf(
                "endTimeMs" to System.currentTimeMillis(),
                "endOdometerKm" to safeEnd,
                "distanceKm" to roundedDist,
                "endPhotoPath" to endPhotoPath.take(500),
                "endLat" to endLat.coerceIn(-90.0, 90.0),
                "endLng" to endLng.coerceIn(-180.0, 180.0),
                "checklistResults" to checklistResults.take(40).map { it.take(200) },
                "remarks" to remarks.trim().take(400),
                "visitStatus" to VisitStatus.COMPLETED.name,
                "approvalStatus" to ApprovalStatus.PENDING.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun updateSiteVisitApproval(
        id: String,
        status: ApprovalStatus,
        approvedBy: String,
        note: String
    ): Result<Unit> = safeChannelWrite(OperationType.UPDATE, "siteVisits/$id") { channelId ->
        channelCol(channelId, "siteVisits").document(id).update(
            mapOf(
                "approvalStatus" to status.name,
                "approvedBy" to approvedBy.trim().take(120),
                "approvalNote" to note.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deleteSiteVisit(id: String) = deleteChannelDoc("siteVisits", id)

    // --- Water Tankers ---
    override suspend fun addTankerLog(t: TankerLog): Result<Unit> = safeChannelWrite(OperationType.CREATE, "tankers") { channelId ->
        require(t.vehicleNo.trim().length >= 2) { "Enter a valid tanker vehicle number." }
        require(t.vendorName.isNotBlank()) { "Vendor name is required." }
        val timeIn = if (t.timeInMs > 0L) t.timeInMs else System.currentTimeMillis()
        channelCol(channelId, "tankers").document().set(
            mapOf(
                "vehicleNo" to t.vehicleNo.trim().uppercase(Locale.US).take(40),
                "vendorName" to t.vendorName.trim().take(120),
                "capacityLiters" to t.capacityLiters.coerceIn(0L, 200000L),
                "branchId" to t.branchId.take(128),
                "branchName" to t.branchName.take(120),
                "dateKey" to (t.dateKey.ifBlank { todayDateKey(timeIn) }),
                "timeInMs" to timeIn,
                "timeOutMs" to t.timeOutMs.coerceAtLeast(0L),
                "driverName" to t.driverName.trim().take(120),
                "tripNumber" to t.tripNumber.coerceIn(1L, 500L),
                "remarks" to t.remarks.trim().take(400),
                "photoPath" to t.photoPath.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun markTankerTimeOut(id: String): Result<Unit> =
        safeChannelWrite(OperationType.UPDATE, "tankers/$id") { channelId ->
            channelCol(channelId, "tankers").document(id).update(
                mapOf("timeOutMs" to System.currentTimeMillis(), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    override suspend fun deleteTanker(id: String) = deleteChannelDoc("tankers", id)

    // --- Water Level & Motor ---
    override suspend fun addWaterMotorLog(w: WaterMotorLog): Result<Unit> = safeChannelWrite(OperationType.CREATE, "waterLogs") { channelId ->
        val now = System.currentTimeMillis()
        val runtime = if (w.motorStartMs > 0L && w.motorEndMs >= w.motorStartMs) {
            ((w.motorEndMs - w.motorStartMs) / 60_000L)
        } else w.motorRuntimeMinutes.coerceAtLeast(0L)
        channelCol(channelId, "waterLogs").document().set(
            mapOf(
                "branchId" to w.branchId.take(128),
                "branchName" to w.branchName.take(120),
                "dateKey" to todayDateKey(now),
                "checkTimeLabel" to w.checkTimeLabel.trim().take(40).ifBlank { currentTimeLabel(now) },
                "levelPercent" to w.levelPercent.coerceIn(0L, 100L),
                "levelStatus" to WaterLevelStatus.fromRaw(w.levelStatus).name,
                "motorStartMs" to w.motorStartMs.coerceAtLeast(0L),
                "motorEndMs" to w.motorEndMs.coerceAtLeast(0L),
                "motorRuntimeMinutes" to runtime,
                "assistantName" to w.assistantName.trim().take(120).ifBlank { "Assistant" },
                "remarks" to w.remarks.trim().take(400),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun stopMotor(log: WaterMotorLog): Result<Unit> =
        safeChannelWrite(OperationType.UPDATE, "waterLogs/${log.id}") { channelId ->
            val end = System.currentTimeMillis()
            val runtime = if (log.motorStartMs > 0L) ((end - log.motorStartMs).coerceAtLeast(0L) / 60_000L) else 0L
            channelCol(channelId, "waterLogs").document(log.id).update(
                mapOf(
                    "motorEndMs" to end,
                    "motorRuntimeMinutes" to runtime,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun deleteWaterLog(id: String) = deleteChannelDoc("waterLogs", id)

    override suspend fun addWaterSchedule(s: WaterSchedule): Result<Unit> = safeOwnerWrite(OperationType.CREATE, "waterSchedules") { uid, channelId ->
        require(s.label.isNotBlank()) { "Schedule label is required." }
        val docRef = userCol(uid, "waterSchedules").document()
        val payload = mapOf(
            "branchId" to s.branchId.take(128),
            "branchName" to s.branchName.take(120),
            "label" to s.label.trim().take(120),
            "startTime" to s.startTime.trim().take(20),
            "endTime" to s.endTime.trim().take(20),
            "enabled" to s.enabled,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        syncManager.mirrorMasterDocSet(channelId, "waterSchedules", docRef.id, payload)
    }

    override suspend fun toggleWaterSchedule(id: String, enabled: Boolean): Result<Unit> =
        safeOwnerWrite(OperationType.UPDATE, "waterSchedules/$id") { uid, channelId ->
            val updates = mapOf("enabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())
            userCol(uid, "waterSchedules").document(id).update(updates).await()
            syncManager.mirrorMasterDocUpdate(channelId, "waterSchedules", id, updates)
        }

    override suspend fun deleteWaterSchedule(id: String) = deleteMasterDoc("waterSchedules", id)

    // --- Gate Passes & Visitors ---
    override suspend fun createGatePass(g: GatePass): Result<Unit> = safeChannelWrite(OperationType.CREATE, "gatePasses") { channelId ->
        require(g.visitorName.isNotBlank()) { "Visitor name is required." }
        val now = if (g.timeInMs > 0L) g.timeInMs else System.currentTimeMillis()
        val code = g.passCode.ifBlank { "GP-${(1000..9999).random()}" }
        channelCol(channelId, "gatePasses").document().set(
            mapOf(
                "passCode" to code.take(40),
                "passType" to GatePassType.fromRaw(g.passType).name,
                "visitorName" to g.visitorName.trim().take(120),
                "visitorPhone" to g.visitorPhone.trim().take(30),
                "company" to g.company.trim().take(120),
                "purpose" to g.purpose.trim().take(300),
                "vehicleNo" to g.vehicleNo.trim().uppercase(Locale.US).take(40),
                "hostName" to g.hostName.trim().take(120),
                "hostPhone" to g.hostPhone.trim().take(30),
                "branchId" to g.branchId.take(128),
                "branchName" to g.branchName.take(120),
                "dateKey" to todayDateKey(now),
                "timeInMs" to now,
                "timeOutMs" to 0L,
                "approvalStatus" to ApprovalStatus.fromRaw(g.approvalStatus).name,
                "approvalNote" to g.approvalNote.trim().take(300),
                "photoPath" to g.photoPath.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun updateGatePassStatus(id: String, status: ApprovalStatus, note: String): Result<Unit> =
        safeChannelWrite(OperationType.UPDATE, "gatePasses/$id") { channelId ->
            channelCol(channelId, "gatePasses").document(id).update(
                mapOf(
                    "approvalStatus" to status.name,
                    "approvalNote" to note.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun checkOutGatePass(id: String): Result<Unit> =
        safeChannelWrite(OperationType.UPDATE, "gatePasses/$id") { channelId ->
            channelCol(channelId, "gatePasses").document(id).update(
                mapOf("timeOutMs" to System.currentTimeMillis(), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    override suspend fun deleteGatePass(id: String) = deleteChannelDoc("gatePasses", id)

    // --- Registered Vehicles ---
    override suspend fun addVehicle(v: RegisteredVehicle): Result<Unit> = safeOwnerWrite(OperationType.CREATE, "vehicles") { uid, channelId ->
        val raw = v.plateNumber.trim().uppercase(Locale.US)
        val norm = normalizePlate(raw)
        require(norm.length >= 2) { "Enter a valid vehicle number." }
        val docRef = userCol(uid, "vehicles").document()
        val payload = mapOf(
            "plateNumber" to raw.take(40),
            "normalizedPlate" to norm.take(40),
            "ownerName" to v.ownerName.trim().take(120),
            "vehicleType" to v.vehicleType.trim().take(60),
            "branchId" to v.branchId.take(128),
            "branchName" to v.branchName.take(120),
            "authorized" to v.authorized,
            "remarks" to v.remarks.trim().take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        syncManager.mirrorMasterDocSet(channelId, "vehicles", docRef.id, payload)
    }

    override suspend fun deleteVehicle(id: String) = deleteMasterDoc("vehicles", id)

    // --- Onboarding ---
    override suspend fun saveOnboarding(r: OnboardingRecord): Result<Unit> =
        safeChannelWrite(OperationType.CREATE, "onboarding") { channelId ->
            require(r.fullName.isNotBlank()) { "Full name is required." }
            val code = r.employeeCode.ifBlank { "SG-${SimpleDateFormat("yyMM", Locale.US).format(Date())}-${(100..999).random()}" }
            channelCol(channelId, "onboarding").document().set(
                mapOf(
                    "employeeCode" to code.take(40),
                    "fullName" to r.fullName.trim().take(120),
                    "phone" to r.phone.trim().take(30),
                    "email" to r.email.trim().take(160),
                    "departmentName" to r.departmentName.trim().take(100),
                    "designation" to r.designation.trim().take(100),
                    "branchId" to r.branchId.take(128),
                    "branchName" to r.branchName.take(120),
                    "bloodGroup" to r.bloodGroup.trim().take(20),
                    "dob" to r.dob.trim().take(30),
                    "prevCompany" to r.prevCompany.trim().take(140),
                    "prevRole" to r.prevRole.trim().take(100),
                    "prevExperience" to r.prevExperience.trim().take(60),
                    "leavingReason" to r.leavingReason.trim().take(250),
                    "aadhaarNo" to r.aadhaarNo.trim().take(30),
                    "panNo" to r.panNo.trim().uppercase(Locale.US).take(30),
                    "uanNo" to r.uanNo.trim().take(40),
                    "esicNo" to r.esicNo.trim().take(40),
                    "familyMembers" to r.familyMembers.take(15).map { it.take(160) },
                    "rel1Name" to r.rel1Name.trim().take(120),
                    "rel1Phone" to r.rel1Phone.trim().take(30),
                    "rel1Address" to r.rel1Address.trim().take(250),
                    "rel2Name" to r.rel2Name.trim().take(120),
                    "rel2Phone" to r.rel2Phone.trim().take(30),
                    "rel2Address" to r.rel2Address.trim().take(250),
                    "bankHolder" to r.bankHolder.trim().take(120),
                    "bankAccount" to r.bankAccount.trim().take(50),
                    "bankIfsc" to r.bankIfsc.trim().uppercase(Locale.US).take(30),
                    "bankName" to r.bankName.trim().take(120),
                    "aadhaarPhotoPath" to r.aadhaarPhotoPath.take(500),
                    "panPhotoPath" to r.panPhotoPath.take(500),
                    "educationPhotoPath" to r.educationPhotoPath.take(500),
                    "policePhotoPath" to r.policePhotoPath.take(500),
                    "bankPhotoPath" to r.bankPhotoPath.take(500),
                    "profilePhotoPath" to r.profilePhotoPath.take(500),
                    "empSigPath" to r.empSigPath.take(500),
                    "officerSigPath" to r.officerSigPath.take(500),
                    "status" to OnboardingStatus.fromRaw(r.status).name,
                    "approvedBy" to r.approvedBy.trim().take(120),
                    "remarks" to r.remarks.trim().take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun updateOnboardingStatus(
        record: OnboardingRecord,
        newStatus: OnboardingStatus,
        approvedBy: String,
        remarks: String
    ): Result<Unit> = safeOwnerWrite(OperationType.UPDATE, "onboarding/${record.id}") { uid, channelId ->
        channelCol(channelId, "onboarding").document(record.id).update(
            mapOf(
                "status" to newStatus.name,
                "approvedBy" to approvedBy.trim().take(120),
                "remarks" to remarks.trim().take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (newStatus == OnboardingStatus.APPROVED) {
            val empRef = userCol(uid, "employees").document()
            val empPayload = mapOf(
                "employeeCode" to record.employeeCode.take(40),
                "fullName" to record.fullName.take(120),
                "departmentName" to record.departmentName.take(100),
                "designation" to record.designation.take(100),
                "phone" to record.phone.take(30),
                "email" to record.email.take(160),
                "branchId" to record.branchId.take(128),
                "branchName" to record.branchName.take(120),
                "shiftId" to "",
                "shiftName" to "General",
                "active" to true,
                "loginPasswordHash" to "",
                "activeSessionKey" to "",
                "loginEnabled" to true,
                "passwordUpdatedAtMs" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            empRef.set(empPayload).await()
            syncManager.mirrorMasterDocSet(channelId, "employees", empRef.id, empPayload)
        }
    }

    override suspend fun deleteOnboarding(id: String) = deleteChannelDoc("onboarding", id)

    // --- Panic Alert ---
    override suspend fun logPanicAlert(
        triggeredBy: String,
        roleLabel: String,
        branchName: String,
        emergencyPhone: String,
        note: String
    ): Result<Unit> = safeChannelWrite(OperationType.CREATE, "panicAlerts") { channelId ->
        channelCol(channelId, "panicAlerts").document().set(
            mapOf(
                "triggeredBy" to triggeredBy.trim().take(120),
                "roleLabel" to roleLabel.trim().take(80),
                "branchName" to branchName.trim().take(120),
                "emergencyPhone" to emergencyPhone.trim().take(30),
                "alertNote" to note.trim().take(300),
                "triggeredAtMs" to System.currentTimeMillis(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- Client Live Feedback ---
    override suspend fun addClientFeedback(f: ClientFeedback): Result<Unit> =
        safeChannelWrite(OperationType.CREATE, "clientFeedback") { channelId ->
            require(f.message.isNotBlank()) { "Feedback comment is required." }
            val now = if (f.createdAtMs > 0L) f.createdAtMs else System.currentTimeMillis()
            channelCol(channelId, "clientFeedback").document().set(
                mapOf(
                    "branchId" to f.branchId.take(128),
                    "branchName" to f.branchName.take(120),
                    "clientName" to f.clientName.trim().take(120).ifBlank { "Client" },
                    "clientRole" to f.clientRole.trim().take(80),
                    "category" to f.category.trim().take(80).ifBlank { "Service Quality" },
                    "rating" to f.rating.coerceIn(1L, 5L),
                    "message" to f.message.trim().take(600),
                    "createdAtMs" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun deleteClientFeedback(id: String) = deleteChannelDoc("clientFeedback", id)

    // --- Authorised Person Direct Chat ---
    override suspend fun sendChatMessage(m: ChatMessage): Result<Unit> =
        safeChannelWrite(OperationType.CREATE, "chatMessages") { channelId ->
            require(m.text.isNotBlank()) { "Message cannot be empty." }
            val now = if (m.sentAtMs > 0L) m.sentAtMs else System.currentTimeMillis()
            channelCol(channelId, "chatMessages").document().set(
                mapOf(
                    "branchId" to m.branchId.take(128),
                    "branchName" to m.branchName.take(120),
                    "senderName" to m.senderName.trim().take(120).ifBlank { "User" },
                    "senderRole" to m.senderRole.trim().take(80),
                    "text" to m.text.trim().take(800),
                    "sentAtMs" to now,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun deleteChatMessage(id: String) = deleteChannelDoc("chatMessages", id)

    // --- Complaint Tickets & Step-wise Replies ---
    override suspend fun createComplaintTicket(t: ComplaintTicket): Result<Unit> =
        safeChannelWrite(OperationType.CREATE, "complaintTickets") { channelId ->
            require(t.subject.isNotBlank()) { "Ticket subject is required." }
            val now = if (t.createdAtMs > 0L) t.createdAtMs else System.currentTimeMillis()
            val code = t.ticketCode.ifBlank { "TKT-${(1000..9999).random()}" }
            val initStep = encodeTicketStep(
                TicketStep(now, t.raisedBy.ifBlank { "Client" }, t.raisedByRole, TicketStatus.OPEN.name, "Ticket raised: ${t.description.ifBlank { t.subject }}")
            )
            channelCol(channelId, "complaintTickets").document().set(
                mapOf(
                    "ticketCode" to code.take(40),
                    "branchId" to t.branchId.take(128),
                    "branchName" to t.branchName.take(120),
                    "category" to t.category.trim().take(80).ifBlank { "Security Service" },
                    "priority" to TicketPriority.fromRaw(t.priority).name,
                    "subject" to t.subject.trim().take(160),
                    "description" to t.description.trim().take(800),
                    "raisedBy" to t.raisedBy.trim().take(120).ifBlank { "Client" },
                    "raisedByRole" to t.raisedByRole.trim().take(80),
                    "assignedTo" to t.assignedTo.trim().take(120),
                    "status" to TicketStatus.OPEN.name,
                    "photoPath" to t.photoPath.take(500),
                    "steps" to listOf(initStep),
                    "createdAtMs" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun addTicketReply(
        ticket: ComplaintTicket,
        newStatus: TicketStatus,
        authorName: String,
        authorRole: String,
        replyText: String,
        assignedTo: String
    ): Result<Unit> = safeChannelWrite(OperationType.UPDATE, "complaintTickets/${ticket.id}") { channelId ->
        require(replyText.isNotBlank()) { "Reply message is required." }
        val step = encodeTicketStep(
            TicketStep(System.currentTimeMillis(), authorName.ifBlank { "Admin" }, authorRole, newStatus.name, replyText.trim())
        )
        val updatedSteps = (ticket.steps + step).takeLast(50)
        channelCol(channelId, "complaintTickets").document(ticket.id).update(
            mapOf(
                "status" to newStatus.name,
                "assignedTo" to assignedTo.trim().take(120),
                "steps" to updatedSteps,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deleteComplaintTicket(id: String) = deleteChannelDoc("complaintTickets", id)

    // --- Payslips & Statutory Compliance ---
    private fun payslipToMap(p: PayslipRecord): Map<String, Any> {
        val now = if (p.generatedAtMs > 0L) p.generatedAtMs else System.currentTimeMillis()
        val slipNo = p.slipNumber.ifBlank { "PAY-${p.monthKey.replace("-", "")}-${(100..999).random()}" }
        return mapOf(
            "slipNumber" to slipNo.take(40),
            "monthKey" to p.monthKey.trim().take(20),
            "employeeId" to p.employeeId.take(128),
            "employeeCode" to p.employeeCode.trim().take(40),
            "employeeName" to p.employeeName.trim().take(120),
            "departmentName" to p.departmentName.trim().take(100),
            "designation" to p.designation.trim().take(100),
            "branchId" to p.branchId.take(128),
            "branchName" to p.branchName.take(120),
            "bankName" to p.bankName.trim().take(120),
            "bankAccount" to p.bankAccount.trim().take(50),
            "bankIfsc" to p.bankIfsc.trim().uppercase(Locale.US).take(30),
            "panNo" to p.panNo.trim().uppercase(Locale.US).take(30),
            "uanNo" to p.uanNo.trim().take(40),
            "esicNo" to p.esicNo.trim().take(40),
            "totalMonthDays" to p.totalMonthDays.coerceIn(1L, 31L),
            "payableDays" to p.payableDays.coerceIn(0.0, 31.0),
            "workedHours" to p.workedHours.coerceIn(0.0, 744.0),
            "overtimeHours" to p.overtimeHours.coerceIn(0.0, 400.0),
            "basicPay" to p.basicPay.coerceIn(0.0, 10_000_000.0),
            "hra" to p.hra.coerceIn(0.0, 10_000_000.0),
            "conveyance" to p.conveyance.coerceIn(0.0, 10_000_000.0),
            "specialAllowance" to p.specialAllowance.coerceIn(0.0, 10_000_000.0),
            "overtimePay" to p.overtimePay.coerceIn(0.0, 10_000_000.0),
            "grossEarnings" to p.grossEarnings.coerceIn(0.0, 20_000_000.0),
            "pfEnabled" to p.pfEnabled,
            "pfEmployee" to p.pfEmployee.coerceIn(0.0, 5_000_000.0),
            "pfEmployer" to p.pfEmployer.coerceIn(0.0, 5_000_000.0),
            "esicEnabled" to p.esicEnabled,
            "esicEmployee" to p.esicEmployee.coerceIn(0.0, 5_000_000.0),
            "esicEmployer" to p.esicEmployer.coerceIn(0.0, 5_000_000.0),
            "professionalTax" to p.professionalTax.coerceIn(0.0, 100_000.0),
            "tds" to p.tds.coerceIn(0.0, 5_000_000.0),
            "advanceDeduction" to p.advanceDeduction.coerceIn(0.0, 5_000_000.0),
            "totalDeductions" to p.totalDeductions.coerceIn(0.0, 20_000_000.0),
            "netPay" to p.netPay.coerceIn(0.0, 20_000_000.0),
            "generatedBy" to p.generatedBy.trim().take(120),
            "generatedAtMs" to now,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    override suspend fun savePayslip(p: PayslipRecord): Result<Unit> =
        safeOwnerWrite(OperationType.CREATE, "payslips") { uid, channelId ->
            require(p.employeeName.isNotBlank()) { "Employee name is required." }
            val docRef = userCol(uid, "payslips").document()
            val payload = payslipToMap(p)
            docRef.set(payload).await()
            syncManager.mirrorMasterDocSet(channelId, "payslips", docRef.id, payload)
        }

    override suspend fun savePayslipsBatch(list: List<PayslipRecord>): Result<Unit> =
        safeOwnerWrite(OperationType.CREATE, "payslips/batch") { uid, channelId ->
            val batch = db.batch()
            val mirrorList = mutableListOf<Pair<String, Map<String, Any>>>()
            list.take(40).forEach { p ->
                val ref = userCol(uid, "payslips").document()
                val payload = payslipToMap(p)
                batch.set(ref, payload)
                mirrorList.add(ref.id to payload)
            }
            batch.commit().await()
            mirrorList.forEach { (id, payload) ->
                syncManager.mirrorMasterDocSet(channelId, "payslips", id, payload)
            }
        }

    override suspend fun deletePayslip(id: String) = deleteMasterDoc("payslips", id)

    // --- Attendance Regularization Requests ---
    override suspend fun submitRegularization(r: AttendanceRegularization): Result<Unit> =
        safeChannelWrite(OperationType.CREATE, "regularizations") { channelId ->
            require(r.employeeName.isNotBlank()) { "Employee name is required." }
            require(r.dateKey.isNotBlank()) { "Date is required." }
            require(r.reason.isNotBlank()) { "Reason is required." }
            val now = if (r.createdAtMs > 0L) r.createdAtMs else System.currentTimeMillis()
            channelCol(channelId, "regularizations").document().set(
                mapOf(
                    "employeeId" to r.employeeId.take(128),
                    "employeeName" to r.employeeName.trim().take(120),
                    "departmentName" to r.departmentName.trim().take(100),
                    "designation" to r.designation.trim().take(100),
                    "branchId" to r.branchId.take(128),
                    "branchName" to r.branchName.take(120),
                    "shiftId" to r.shiftId.take(128),
                    "shiftName" to r.shiftName.trim().take(100).ifBlank { "General Shift" },
                    "dateKey" to r.dateKey.trim().take(20),
                    "requestedInTime" to r.requestedInTime.trim().take(20),
                    "requestedOutTime" to r.requestedOutTime.trim().take(20),
                    "reason" to r.reason.trim().take(400),
                    "reportingManagerName" to r.reportingManagerName.trim().take(120),
                    "status" to ApprovalStatus.PENDING.name,
                    "approvedBy" to "",
                    "approverNote" to "",
                    "createdAtMs" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun updateRegularizationStatus(
        reg: AttendanceRegularization,
        status: ApprovalStatus,
        approvedBy: String,
        note: String
    ): Result<Unit> = safeChannelWrite(OperationType.UPDATE, "regularizations/${reg.id}") { channelId ->
        val cleanApprover = approvedBy.trim().take(120)
        val cleanNote = note.trim().take(300)
        channelCol(channelId, "regularizations").document(reg.id).update(
            mapOf(
                "status" to status.name,
                "approvedBy" to cleanApprover,
                "approverNote" to cleanNote,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (status == ApprovalStatus.APPROVED) {
            val inMs = parseDateKeyTimeToMs(reg.dateKey, reg.requestedInTime)
            var outMs = parseDateKeyTimeToMs(reg.dateKey, reg.requestedOutTime)
            if (outMs <= inMs) outMs += 24L * 3_600_000L
            val mins = ((outMs - inMs) / 60_000L).coerceAtLeast(0L)
            channelCol(channelId, "attendance").document().set(
                mapOf(
                    "employeeId" to reg.employeeId.take(128),
                    "employeeName" to reg.employeeName.trim().take(120),
                    "departmentName" to reg.departmentName.trim().take(100),
                    "designation" to reg.designation.trim().take(100),
                    "branchId" to reg.branchId.take(128),
                    "branchName" to reg.branchName.take(120),
                    "shiftId" to reg.shiftId.take(128),
                    "shiftName" to reg.shiftName.trim().take(100).ifBlank { "General Shift" },
                    "dateKey" to reg.dateKey.trim().take(20),
                    "punchInMs" to inMs,
                    "punchOutMs" to outMs,
                    "durationMinutes" to mins,
                    "status" to AttendanceStatus.PRESENT.name,
                    "notes" to "Regularized & approved by $cleanApprover. ${reg.reason}".take(300),
                    "punchInLat" to 0.0,
                    "punchInLng" to 0.0,
                    "punchInDistanceMeters" to -1L,
                    "punchInGeofenceOk" to true,
                    "punchInSelfiePath" to "",
                    "punchOutLat" to 0.0,
                    "punchOutLng" to 0.0,
                    "punchOutDistanceMeters" to -1L,
                    "punchOutGeofenceOk" to true,
                    "punchOutSelfiePath" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    override suspend fun deleteRegularization(id: String) = deleteChannelDoc("regularizations", id)

    // --- Leave Requests ---
    override suspend fun submitLeaveRequest(l: LeaveRequest): Result<Unit> =
        safeChannelWrite(OperationType.CREATE, "leaveRequests") { channelId ->
            require(l.employeeName.isNotBlank()) { "Employee name is required." }
            require(l.fromDate.isNotBlank() && l.toDate.isNotBlank()) { "Select leave dates." }
            require(l.reason.isNotBlank()) { "Leave reason is required." }
            val now = if (l.createdAtMs > 0L) l.createdAtMs else System.currentTimeMillis()
            val days = countLeaveDays(l.fromDate, l.toDate).coerceIn(1L, 365L)
            channelCol(channelId, "leaveRequests").document().set(
                mapOf(
                    "employeeId" to l.employeeId.take(128),
                    "employeeName" to l.employeeName.trim().take(120),
                    "departmentName" to l.departmentName.trim().take(100),
                    "designation" to l.designation.trim().take(100),
                    "branchId" to l.branchId.take(128),
                    "branchName" to l.branchName.take(120),
                    "leaveType" to l.leaveType.trim().take(60).ifBlank { "Casual Leave" },
                    "fromDate" to l.fromDate.trim().take(20),
                    "toDate" to l.toDate.trim().take(20),
                    "totalDays" to days,
                    "reason" to l.reason.trim().take(400),
                    "reportingManagerName" to l.reportingManagerName.trim().take(120),
                    "status" to ApprovalStatus.PENDING.name,
                    "approvedBy" to "",
                    "approverNote" to "",
                    "createdAtMs" to now,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun updateLeaveStatus(
        id: String,
        status: ApprovalStatus,
        approvedBy: String,
        note: String
    ): Result<Unit> = safeChannelWrite(OperationType.UPDATE, "leaveRequests/$id") { channelId ->
        channelCol(channelId, "leaveRequests").document(id).update(
            mapOf(
                "status" to status.name,
                "approvedBy" to approvedBy.trim().take(120),
                "approverNote" to note.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deleteLeaveRequest(id: String) = deleteChannelDoc("leaveRequests", id)

    // --- Live Multi-Device Presence & Monitoring ---
    override suspend fun reportDevicePresence(
        entityId: String,
        loginId: String,
        displayName: String,
        role: String,
        branchId: String,
        branchName: String,
        deviceModel: String,
        onDuty: Boolean,
        lastAction: String,
        sessionActive: Boolean
    ): Result<Unit> = safeChannelWrite(OperationType.WRITE, "employeeSessions") { channelId ->
        val docId = sanitizeDocId(entityId.ifBlank { loginId })
        val ref = channelCol(channelId, "employeeSessions").document(docId)
        val snap = runCatching { ref.get().await() }.getOrNull()
        val now = System.currentTimeMillis()
        val common = mapOf(
            "displayName" to displayName.trim().take(120).ifBlank { loginId.take(60) },
            "role" to UserRole.fromRaw(role).name,
            "branchId" to branchId.take(128),
            "branchName" to branchName.take(120),
            "deviceModel" to deviceModel.trim().take(120),
            "lastSeenMs" to now,
            "onDuty" to onDuty,
            "lastAction" to lastAction.trim().take(200),
            "sessionActive" to sessionActive,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (snap != null && snap.exists()) {
            ref.update(common).await()
        } else {
            ref.set(
                common + mapOf(
                    "entityId" to entityId.take(128),
                    "loginId" to loginId.trim().take(60).ifBlank { docId.take(60) },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    override suspend fun deleteDeviceSession(id: String) = deleteChannelDoc("employeeSessions", id)

    // --- Optional Starter Setup ---
    override suspend fun seedStarterSetup(): Result<Unit> = safeOwnerWrite(OperationType.WRITE, "starterSeed") { uid, channelId ->
        suspend fun putMaster(sub: String, payload: Map<String, Any>, fixedId: String? = null): String {
            val ref = if (fixedId != null) userCol(uid, sub).document(fixedId) else userCol(uid, sub).document()
            ref.set(payload).await()
            syncManager.mirrorMasterDocSet(channelId, sub, ref.id, payload)
            return ref.id
        }
        val branchAId = putMaster(
            "branches",
            mapOf(
                "name" to "HQ Industrial Campus", "code" to "HQ-01",
                "address" to "Plot 14, Sector 62", "city" to "Noida",
                "supervisorName" to "Rajesh Verma", "supervisorPhone" to "+919876543210",
                "latitude" to 28.6279, "longitude" to 77.3649, "radiusMeters" to 150L,
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val branchBId = putMaster(
            "branches",
            mapOf(
                "name" to "West Logistics Hub", "code" to "WL-02",
                "address" to "NH-48 Logistics Park", "city" to "Gurugram",
                "supervisorName" to "Sunil Nair", "supervisorPhone" to "+919811223344",
                "latitude" to 28.4595, "longitude" to 77.0266, "radiusMeters" to 200L,
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        listOf("Security" to "SEC", "Housekeeping" to "HK", "Operations" to "OPS", "Maintenance" to "MNT").forEach { (name, code) ->
            putMaster(
                "departments",
                mapOf("name" to name, "code" to code, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())
            )
        }
        listOf(
            "Security Guard" to "Security",
            "Security Supervisor" to "Security",
            "Field Officer" to "Operations",
            "Housekeeping Staff" to "Housekeeping",
            "Site Manager" to "Operations"
        ).forEach { (name, dept) ->
            putMaster(
                "designations",
                mapOf("name" to name, "departmentName" to dept, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())
            )
        }
        listOf(
            Triple("Morning Shift", "06:00", "14:00") to false,
            Triple("General Shift", "09:00", "18:00") to false,
            Triple("Evening Shift", "14:00", "22:00") to false,
            Triple("Night Shift", "22:00", "06:00") to true
        ).forEach { (triple, isNight) ->
            putMaster(
                "shifts",
                mapOf(
                    "name" to triple.first, "startTime" to triple.second, "endTime" to triple.third,
                    "dutyHours" to calculateDutyHours(triple.second, triple.third),
                    "graceMinutes" to 15L, "nightShift" to isNight,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        listOf("Guard Uniform & ID Check", "Attendance Register Verified", "CCTV & Gate Camera Working", "Fire Extinguisher Pressure Check").forEach { title ->
            putMaster(
                "visitChecklists",
                mapOf(
                    "branchId" to branchAId, "branchName" to "HQ Industrial Campus",
                    "title" to title, "required" to true,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        listOf("Main Gate Checkpoint", "Warehouse Perimeter", "Diesel Generator Yard", "Basement Parking Deck").forEachIndexed { idx, name ->
            putMaster(
                "patrolAreas",
                mapOf(
                    "name" to name, "code" to "CP-0${idx + 1}",
                    "branchId" to branchAId, "branchName" to "HQ Industrial Campus",
                    "description" to "Scheduled night verification point", "expectedRounds" to 4L,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        listOf(
            Triple("Morning Fill Cycle", "06:00", "07:30"),
            Triple("Evening Fill Cycle", "18:00", "19:30")
        ).forEach { (label, st, et) ->
            putMaster(
                "waterSchedules",
                mapOf(
                    "branchId" to branchAId, "branchName" to "HQ Industrial Campus",
                    "label" to label, "startTime" to st, "endTime" to et, "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        userCol(uid, "accessRoles").document().set(
            mapOf(
                "name" to "HQ Client Representative", "email" to "client@campus.example", "phone" to "+919820011223",
                "role" to UserRole.CLIENT.name, "permission" to AccessPermission.VIEW_AND_DOWNLOAD.name,
                "assignedBranchId" to branchAId, "assignedBranchName" to "HQ Industrial Campus",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        userCol(uid, "accessRoles").document().set(
            mapOf(
                "name" to "West Hub Manager", "email" to "manager@westhub.example", "phone" to "+919830044556",
                "role" to UserRole.MANAGER.name, "permission" to AccessPermission.BRANCH_EDITOR.name,
                "assignedBranchId" to branchBId, "assignedBranchName" to "West Logistics Hub",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        putMaster(
            "settings",
            mapOf(
                "orgName" to "ShiftGuard ERP",
                "emergencyPhone" to "112",
                "emergencyLabel" to "Emergency Control Desk",
                "apkDownloadUrl" to "",
                "syncChannelId" to channelId,
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ),
            fixedId = "org"
        )
    }

    override suspend fun syncLoginDirectory(
        orgName: String,
        apkDownloadUrl: String,
        employees: List<Employee>,
        roles: List<AccessRole>
    ): Result<Unit> = safeOwnerWrite(OperationType.WRITE, "loginDirectory") { uid, channelId ->
        val failures = mutableListOf<String>()
        employees.filter { it.employeeCode.isNotBlank() && it.loginPasswordHash.startsWith("pbkdf2$") }.forEach { e ->
            runCatching {
                upsertLoginDirectoryEntry(
                    uid = uid,
                    entityId = e.id,
                    loginId = e.employeeCode,
                    displayName = e.fullName,
                    isAdminPortal = false,
                    role = UserRole.EMPLOYEE.name,
                    permission = AccessPermission.BRANCH_EDITOR.name,
                    branchId = e.branchId,
                    branchName = e.branchName,
                    orgName = orgName,
                    apkDownloadUrl = apkDownloadUrl,
                    passwordHash = e.loginPasswordHash,
                    enabled = e.loginEnabled && e.active
                )
                if (e.activeSessionKey.length == 64) {
                    syncManager.updateExistingDeviceSessionMeta(
                        uid, channelId, e.activeSessionKey, e.id, e.employeeCode, e.fullName, false,
                        UserRole.EMPLOYEE.name, AccessPermission.BRANCH_EDITOR.name,
                        e.branchId, e.branchName, orgName, apkDownloadUrl, e.loginEnabled && e.active
                    )
                }
            }.onFailure { err ->
                failures.add("${e.employeeCode}: ${err.message ?: "sync failed"}")
            }
        }
        roles.filter { it.loginId.isNotBlank() && it.loginPasswordHash.startsWith("pbkdf2$") }.forEach { r ->
            runCatching {
                upsertLoginDirectoryEntry(
                    uid = uid,
                    entityId = r.id,
                    loginId = r.loginId,
                    displayName = r.name,
                    isAdminPortal = true,
                    role = r.role,
                    permission = r.permission,
                    branchId = r.assignedBranchId,
                    branchName = r.assignedBranchName,
                    orgName = orgName,
                    apkDownloadUrl = apkDownloadUrl,
                    passwordHash = r.loginPasswordHash,
                    enabled = r.loginEnabled
                )
                if (r.activeSessionKey.length == 64) {
                    syncManager.updateExistingDeviceSessionMeta(
                        uid, channelId, r.activeSessionKey, r.id, r.loginId, r.name, true,
                        r.role, r.permission, r.assignedBranchId, r.assignedBranchName,
                        orgName, apkDownloadUrl, r.loginEnabled
                    )
                }
            }.onFailure { err ->
                failures.add("${r.loginId}: ${err.message ?: "sync failed"}")
            }
        }
        if (failures.isNotEmpty()) {
            throw IllegalStateException("Could not sync ${failures.size} login(s): ${failures.first()}")
        }
    }
}

fun normalizePlate(raw: String): String =
    raw.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")

fun todayDateKey(timeMs: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMs))

fun currentTimeLabel(timeMs: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("hh:mm a", Locale.US).format(Date(timeMs))

fun formatDateTime(timeMs: Long): String =
    if (timeMs <= 0L) "—" else SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(timeMs))

fun formatTimeOnly(timeMs: Long): String =
    if (timeMs <= 0L) "—" else SimpleDateFormat("hh:mm a", Locale.US).format(Date(timeMs))
