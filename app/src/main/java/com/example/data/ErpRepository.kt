package com.example.data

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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ErpRepository(private val db: FirebaseFirestore) : ErpDataSource {

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync ERP records.")
    }

    private fun userCol(uid: String, sub: String) =
        db.collection("users").document(uid).collection(sub)

    private inline fun <reified T : Any> observeSubcollection(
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
        val uid = requireUserId()
        val path = "users/$uid/settings/org"
        emitAll(
            userCol(uid, "settings").document("org")
                .snapshots()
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
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeDepartments(): Flow<List<Department>> = observeSubcollection("departments", "createdAt", false)
    override fun observeDesignations(): Flow<List<Designation>> = observeSubcollection("designations", "createdAt", false)
    override fun observeBranches(): Flow<List<Branch>> = observeSubcollection("branches", "createdAt", false)
    override fun observeAccessRoles(): Flow<List<AccessRole>> = observeSubcollection("accessRoles", "createdAt", false)
    override fun observeEmployees(): Flow<List<Employee>> = observeSubcollection("employees", "createdAt", false)
    override fun observeShifts(): Flow<List<WorkShift>> = observeSubcollection("shifts", "createdAt", false)
    override fun observeAttendance(): Flow<List<AttendanceLog>> = observeSubcollection("attendance", "punchInMs", true)
    override fun observePatrolAreas(): Flow<List<PatrolArea>> = observeSubcollection("patrolAreas", "createdAt", false)
    override fun observePatrolLogs(): Flow<List<PatrolLog>> = observeSubcollection("patrolLogs", "checkInMs", true)
    override fun observeVisitChecklists(): Flow<List<VisitChecklistItem>> = observeSubcollection("visitChecklists", "createdAt", false)
    override fun observeSiteVisits(): Flow<List<SiteVisit>> = observeSubcollection("siteVisits", "startTimeMs", true)
    override fun observeTankers(): Flow<List<TankerLog>> = observeSubcollection("tankers", "timeInMs", true)
    override fun observeWaterLogs(): Flow<List<WaterMotorLog>> = observeSubcollection("waterLogs", "createdAt", true)
    override fun observeWaterSchedules(): Flow<List<WaterSchedule>> = observeSubcollection("waterSchedules", "createdAt", false)
    override fun observeGatePasses(): Flow<List<GatePass>> = observeSubcollection("gatePasses", "timeInMs", true)
    override fun observeVehicles(): Flow<List<RegisteredVehicle>> = observeSubcollection("vehicles", "createdAt", true)
    override fun observeOnboarding(): Flow<List<OnboardingRecord>> = observeSubcollection("onboarding", "createdAt", true)
    override fun observePanicAlerts(): Flow<List<PanicAlert>> = observeSubcollection("panicAlerts", "triggeredAtMs", true)
    override fun observeClientFeedback(): Flow<List<ClientFeedback>> = observeSubcollection("clientFeedback", "createdAtMs", true)
    override fun observeChatMessages(): Flow<List<ChatMessage>> = observeSubcollection("chatMessages", "sentAtMs", false)
    override fun observeComplaintTickets(): Flow<List<ComplaintTicket>> = observeSubcollection("complaintTickets", "createdAtMs", true)
    override fun observePayslips(): Flow<List<PayslipRecord>> = observeSubcollection("payslips", "generatedAtMs", true)
    override fun observeRegularizations(): Flow<List<AttendanceRegularization>> = observeSubcollection("regularizations", "createdAtMs", true)
    override fun observeLeaveRequests(): Flow<List<LeaveRequest>> = observeSubcollection("leaveRequests", "createdAtMs", true)

    private suspend fun safeWrite(
        op: OperationType,
        pathHint: String,
        block: suspend (uid: String) -> Unit
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            block(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, pathHint)
            Result.failure(e)
        }
    }

    private suspend fun deleteDoc(sub: String, docId: String): Result<Unit> =
        safeWrite(OperationType.DELETE, "users/${auth.currentUser?.uid ?: "anon"}/$sub/$docId") { uid ->
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            userCol(uid, sub).document(docId).delete().await()
        }

    // --- Org Settings ---
    override suspend fun saveOrgSettings(
        orgName: String,
        emergencyPhone: String,
        emergencyLabel: String,
        apkDownloadUrl: String
    ): Result<Unit> = safeWrite(OperationType.WRITE, "settings/org") { uid ->
        val ref = userCol(uid, "settings").document("org")
        val existing = ref.get().await()
        val cleanOrg = orgName.trim().take(120).ifBlank { "ShiftGuard ERP" }
        val cleanPhone = emergencyPhone.trim().take(30)
        val cleanLabel = emergencyLabel.trim().take(80).ifBlank { "Control Room Helpline" }
        val cleanUrl = com.example.util.ExternalActions.sanitizeWebUrl(apkDownloadUrl)
        require(cleanPhone.length >= 3) { "Enter a valid emergency contact number." }
        if (existing.exists()) {
            ref.update(
                mapOf(
                    "orgName" to cleanOrg,
                    "emergencyPhone" to cleanPhone,
                    "emergencyLabel" to cleanLabel,
                    "apkDownloadUrl" to cleanUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "orgName" to cleanOrg,
                    "emergencyPhone" to cleanPhone,
                    "emergencyLabel" to cleanLabel,
                    "apkDownloadUrl" to cleanUrl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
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
        val key = com.example.util.CredentialManagerUtil.loginDirectoryKey(loginId, isAdminPortal)
        if (key.length < 5) return
        val safeUrl = com.example.util.ExternalActions.sanitizeWebUrl(apkDownloadUrl)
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
        val key = com.example.util.CredentialManagerUtil.loginDirectoryKey(loginId, isAdminPortal)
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
    override suspend fun addDepartment(d: Department): Result<Unit> = safeWrite(OperationType.CREATE, "departments") { uid ->
        require(d.name.isNotBlank()) { "Department name is required." }
        userCol(uid, "departments").document().set(
            mapOf(
                "name" to d.name.trim().take(100),
                "code" to d.code.trim().uppercase(Locale.US).take(30),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deleteDepartment(id: String) = deleteDoc("departments", id)

    override suspend fun addDesignation(d: Designation): Result<Unit> = safeWrite(OperationType.CREATE, "designations") { uid ->
        require(d.name.isNotBlank()) { "Designation name is required." }
        userCol(uid, "designations").document().set(
            mapOf(
                "name" to d.name.trim().take(100),
                "departmentName" to d.departmentName.trim().take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deleteDesignation(id: String) = deleteDoc("designations", id)

    // --- Branches ---
    override suspend fun addBranch(b: Branch): Result<Unit> = safeWrite(OperationType.CREATE, "branches") { uid ->
        require(b.name.isNotBlank()) { "Branch name is required." }
        userCol(uid, "branches").document().set(
            mapOf(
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
        ).await()
    }

    override suspend fun deleteBranch(id: String) = deleteDoc("branches", id)

    // --- Access Roles ---
    override suspend fun addAccessRole(r: AccessRole): Result<Unit> = safeWrite(OperationType.CREATE, "accessRoles") { uid ->
        require(r.name.isNotBlank()) { "Name is required." }
        val docRef = userCol(uid, "accessRoles").document()
        val cleanLoginId = r.loginId.trim().take(60)
        val cleanHash = r.loginPasswordHash.take(200)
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
        }
    }

    override suspend fun updateAccessRolePermission(id: String, permission: AccessPermission): Result<Unit> =
        safeWrite(OperationType.UPDATE, "accessRoles/$id") { uid ->
            val ref = userCol(uid, "accessRoles").document(id)
            ref.update(
                mapOf(
                    "permission" to permission.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val snap = runCatching { ref.get().await() }.getOrNull()
            val loginId = snap?.getString("loginId").orEmpty()
            val hash = snap?.getString("loginPasswordHash").orEmpty()
            if (snap != null && loginId.isNotBlank() && hash.startsWith("pbkdf2$")) {
                val (org, apk) = loadOrgSummary(uid)
                upsertLoginDirectoryEntry(
                    uid, id, loginId, snap.getString("name").orEmpty(), true,
                    snap.getString("role").orEmpty(), permission.name,
                    snap.getString("assignedBranchId").orEmpty(),
                    snap.getString("assignedBranchName").orEmpty(),
                    org, apk, hash, snap.getBoolean("loginEnabled") ?: true
                )
            }
        }

    override suspend fun updateAccessRoleCredentials(
        id: String,
        loginId: String,
        phone: String,
        passwordHash: String?,
        loginEnabled: Boolean
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "accessRoles/$id") { uid ->
        require(loginId.isNotBlank()) { "Login ID is required." }
        val ref = userCol(uid, "accessRoles").document(id)
        val prev = runCatching { ref.get().await() }.getOrNull()
        val oldLoginId = prev?.getString("loginId").orEmpty()
        val cleanLoginId = loginId.trim().take(60)
        val updates = mutableMapOf<String, Any>(
            "loginId" to cleanLoginId,
            "phone" to phone.trim().take(30),
            "loginEnabled" to loginEnabled,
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
        val finalHash = passwordHash?.takeIf { it.isNotBlank() } ?: prev?.getString("loginPasswordHash").orEmpty()
        if (prev != null && finalHash.startsWith("pbkdf2$")) {
            val (org, apk) = loadOrgSummary(uid)
            upsertLoginDirectoryEntry(
                uid, id, cleanLoginId, prev.getString("name").orEmpty(), true,
                prev.getString("role").orEmpty(), prev.getString("permission").orEmpty(),
                prev.getString("assignedBranchId").orEmpty(),
                prev.getString("assignedBranchName").orEmpty(),
                org, apk, finalHash, loginEnabled
            )
        }
    }

    override suspend fun deleteAccessRole(id: String): Result<Unit> =
        safeWrite(OperationType.DELETE, "accessRoles/$id") { uid ->
            val ref = userCol(uid, "accessRoles").document(id)
            val prev = runCatching { ref.get().await() }.getOrNull()
            val oldLoginId = prev?.getString("loginId").orEmpty()
            ref.delete().await()
            if (oldLoginId.isNotBlank()) deleteLoginDirectoryEntry(uid, oldLoginId, isAdminPortal = true)
        }

    // --- Employees ---
    override suspend fun addEmployee(e: Employee): Result<Unit> = safeWrite(OperationType.CREATE, "employees") { uid ->
        require(e.fullName.isNotBlank()) { "Employee name is required." }
        val docRef = userCol(uid, "employees").document()
        val cleanCode = e.employeeCode.trim().take(40).ifBlank { "EMP-${System.currentTimeMillis() % 10000}" }
        val cleanHash = e.loginPasswordHash.take(200)
        docRef.set(
            mapOf(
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
                "loginEnabled" to e.loginEnabled,
                "passwordUpdatedAtMs" to e.passwordUpdatedAtMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (cleanHash.startsWith("pbkdf2$")) {
            val (org, apk) = loadOrgSummary(uid)
            upsertLoginDirectoryEntry(
                uid, docRef.id, cleanCode, e.fullName, false,
                UserRole.EMPLOYEE.name, AccessPermission.BRANCH_EDITOR.name,
                e.branchId, e.branchName, org, apk, cleanHash, e.loginEnabled && e.active
            )
        }
    }

    override suspend fun updateEmployeeCredentials(
        id: String,
        employeeCode: String,
        phone: String,
        passwordHash: String?,
        loginEnabled: Boolean
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "employees/$id") { uid ->
        require(employeeCode.isNotBlank()) { "Employee ID is required." }
        val ref = userCol(uid, "employees").document(id)
        val prev = runCatching { ref.get().await() }.getOrNull()
        val oldCode = prev?.getString("employeeCode").orEmpty()
        val cleanCode = employeeCode.trim().take(40)
        val updates = mutableMapOf<String, Any>(
            "employeeCode" to cleanCode,
            "phone" to phone.trim().take(30),
            "loginEnabled" to loginEnabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!passwordHash.isNullOrBlank()) {
            updates["loginPasswordHash"] = passwordHash.take(200)
            updates["passwordUpdatedAtMs"] = System.currentTimeMillis()
        }
        ref.update(updates).await()
        if (oldCode.isNotBlank() && !oldCode.equals(cleanCode, ignoreCase = true)) {
            deleteLoginDirectoryEntry(uid, oldCode, isAdminPortal = false)
        }
        val finalHash = passwordHash?.takeIf { it.isNotBlank() } ?: prev?.getString("loginPasswordHash").orEmpty()
        if (prev != null && finalHash.startsWith("pbkdf2$")) {
            val (org, apk) = loadOrgSummary(uid)
            val isActive = prev.getBoolean("active") ?: true
            upsertLoginDirectoryEntry(
                uid, id, cleanCode, prev.getString("fullName").orEmpty(), false,
                UserRole.EMPLOYEE.name, AccessPermission.BRANCH_EDITOR.name,
                prev.getString("branchId").orEmpty(), prev.getString("branchName").orEmpty(),
                org, apk, finalHash, loginEnabled && isActive
            )
        }
    }

    override suspend fun deleteEmployee(id: String): Result<Unit> =
        safeWrite(OperationType.DELETE, "employees/$id") { uid ->
            val ref = userCol(uid, "employees").document(id)
            val prev = runCatching { ref.get().await() }.getOrNull()
            val oldCode = prev?.getString("employeeCode").orEmpty()
            ref.delete().await()
            if (oldCode.isNotBlank()) deleteLoginDirectoryEntry(uid, oldCode, isAdminPortal = false)
        }

    // --- Shifts ---
    override suspend fun addShift(s: WorkShift): Result<Unit> = safeWrite(OperationType.CREATE, "shifts") { uid ->
        require(s.name.isNotBlank()) { "Shift name is required." }
        val duty = if (s.dutyHours > 0.0) s.dutyHours else calculateDutyHours(s.startTime, s.endTime)
        userCol(uid, "shifts").document().set(
            mapOf(
                "name" to s.name.trim().take(80),
                "startTime" to s.startTime.trim().take(20),
                "endTime" to s.endTime.trim().take(20),
                "dutyHours" to duty.coerceIn(0.0, 24.0),
                "graceMinutes" to s.graceMinutes.coerceIn(0L, 240L),
                "nightShift" to s.nightShift,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deleteShift(id: String) = deleteDoc("shifts", id)

    // --- Attendance ---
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
    ): Result<Unit> = safeWrite(OperationType.CREATE, "attendance") { uid ->
        require(employeeName.isNotBlank()) { "Employee name required." }
        val now = System.currentTimeMillis()
        userCol(uid, "attendance").document().set(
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
    ): Result<Unit> =
        safeWrite(OperationType.UPDATE, "attendance/${log.id}") { uid ->
            val now = System.currentTimeMillis()
            val mins = ((now - log.punchInMs).coerceAtLeast(0L) / 60_000L)
            val autoStatus = evaluateDutyStatus(mins, shiftDutyHours)
            userCol(uid, "attendance").document(log.id).update(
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

    override suspend fun deleteAttendance(id: String) = deleteDoc("attendance", id)

    // --- Night Patrolling ---
    override suspend fun addPatrolArea(a: PatrolArea): Result<Unit> = safeWrite(OperationType.CREATE, "patrolAreas") { uid ->
        require(a.name.isNotBlank()) { "Patrol area name is required." }
        userCol(uid, "patrolAreas").document().set(
            mapOf(
                "name" to a.name.trim().take(120),
                "code" to a.code.trim().take(40).ifBlank { "CP" },
                "branchId" to a.branchId.take(128),
                "branchName" to a.branchName.take(120),
                "description" to a.description.trim().take(300),
                "expectedRounds" to a.expectedRounds.coerceIn(1L, 100L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deletePatrolArea(id: String) = deleteDoc("patrolAreas", id)

    override suspend fun logPatrolCheckIn(p: PatrolLog): Result<Unit> = safeWrite(OperationType.CREATE, "patrolLogs") { uid ->
        require(p.areaName.isNotBlank()) { "Checkpoint area is required." }
        val now = if (p.checkInMs > 0L) p.checkInMs else System.currentTimeMillis()
        userCol(uid, "patrolLogs").document().set(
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

    override suspend fun deletePatrolLog(id: String) = deleteDoc("patrolLogs", id)

    // --- Site Visit Checklists & Visits ---
    override suspend fun addVisitChecklistItem(item: VisitChecklistItem): Result<Unit> =
        safeWrite(OperationType.CREATE, "visitChecklists") { uid ->
            require(item.title.isNotBlank()) { "Checklist item title is required." }
            userCol(uid, "visitChecklists").document().set(
                mapOf(
                    "branchId" to item.branchId.take(128),
                    "branchName" to item.branchName.take(120),
                    "title" to item.title.trim().take(200),
                    "required" to item.required,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun deleteVisitChecklistItem(id: String) = deleteDoc("visitChecklists", id)

    override suspend fun startSiteVisit(v: SiteVisit): Result<Unit> =
        safeWrite(OperationType.CREATE, "siteVisits") { uid ->
            require(v.visitorName.isNotBlank()) { "Visitor / Officer name is required." }
            val now = if (v.startTimeMs > 0L) v.startTimeMs else System.currentTimeMillis()
            userCol(uid, "siteVisits").document().set(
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
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "siteVisits/${visit.id}") { uid ->
        val safeEnd = endOdometerKm.coerceIn(0.0, 9_999_999.0)
        val distance = (safeEnd - visit.startOdometerKm).coerceAtLeast(0.0)
        val roundedDist = kotlin.math.round(distance * 100.0) / 100.0
        userCol(uid, "siteVisits").document(visit.id).update(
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
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "siteVisits/$id") { uid ->
        userCol(uid, "siteVisits").document(id).update(
            mapOf(
                "approvalStatus" to status.name,
                "approvedBy" to approvedBy.trim().take(120),
                "approvalNote" to note.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deleteSiteVisit(id: String) = deleteDoc("siteVisits", id)

    // --- Water Tankers ---
    override suspend fun addTankerLog(t: TankerLog): Result<Unit> = safeWrite(OperationType.CREATE, "tankers") { uid ->
        require(t.vehicleNo.trim().length >= 2) { "Enter a valid tanker vehicle number." }
        require(t.vendorName.isNotBlank()) { "Vendor name is required." }
        val timeIn = if (t.timeInMs > 0L) t.timeInMs else System.currentTimeMillis()
        userCol(uid, "tankers").document().set(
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
        safeWrite(OperationType.UPDATE, "tankers/$id") { uid ->
            userCol(uid, "tankers").document(id).update(
                mapOf(
                    "timeOutMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun deleteTanker(id: String) = deleteDoc("tankers", id)

    // --- Water Level & Motor ---
    override suspend fun addWaterMotorLog(w: WaterMotorLog): Result<Unit> = safeWrite(OperationType.CREATE, "waterLogs") { uid ->
        val now = System.currentTimeMillis()
        val runtime = if (w.motorStartMs > 0L && w.motorEndMs >= w.motorStartMs) {
            ((w.motorEndMs - w.motorStartMs) / 60_000L)
        } else w.motorRuntimeMinutes.coerceAtLeast(0L)
        userCol(uid, "waterLogs").document().set(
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
        safeWrite(OperationType.UPDATE, "waterLogs/${log.id}") { uid ->
            val end = System.currentTimeMillis()
            val runtime = if (log.motorStartMs > 0L) ((end - log.motorStartMs).coerceAtLeast(0L) / 60_000L) else 0L
            userCol(uid, "waterLogs").document(log.id).update(
                mapOf(
                    "motorEndMs" to end,
                    "motorRuntimeMinutes" to runtime,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun deleteWaterLog(id: String) = deleteDoc("waterLogs", id)

    override suspend fun addWaterSchedule(s: WaterSchedule): Result<Unit> = safeWrite(OperationType.CREATE, "waterSchedules") { uid ->
        require(s.label.isNotBlank()) { "Schedule label is required." }
        userCol(uid, "waterSchedules").document().set(
            mapOf(
                "branchId" to s.branchId.take(128),
                "branchName" to s.branchName.take(120),
                "label" to s.label.trim().take(120),
                "startTime" to s.startTime.trim().take(20),
                "endTime" to s.endTime.trim().take(20),
                "enabled" to s.enabled,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun toggleWaterSchedule(id: String, enabled: Boolean): Result<Unit> =
        safeWrite(OperationType.UPDATE, "waterSchedules/$id") { uid ->
            userCol(uid, "waterSchedules").document(id).update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun deleteWaterSchedule(id: String) = deleteDoc("waterSchedules", id)

    // --- Gate Passes & Visitors ---
    override suspend fun createGatePass(g: GatePass): Result<Unit> = safeWrite(OperationType.CREATE, "gatePasses") { uid ->
        require(g.visitorName.isNotBlank()) { "Visitor name is required." }
        val now = if (g.timeInMs > 0L) g.timeInMs else System.currentTimeMillis()
        val code = g.passCode.ifBlank { "GP-${(1000..9999).random()}" }
        userCol(uid, "gatePasses").document().set(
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
        safeWrite(OperationType.UPDATE, "gatePasses/$id") { uid ->
            userCol(uid, "gatePasses").document(id).update(
                mapOf(
                    "approvalStatus" to status.name,
                    "approvalNote" to note.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun checkOutGatePass(id: String): Result<Unit> =
        safeWrite(OperationType.UPDATE, "gatePasses/$id") { uid ->
            userCol(uid, "gatePasses").document(id).update(
                mapOf(
                    "timeOutMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun deleteGatePass(id: String) = deleteDoc("gatePasses", id)

    // --- Registered Vehicles ---
    override suspend fun addVehicle(v: RegisteredVehicle): Result<Unit> = safeWrite(OperationType.CREATE, "vehicles") { uid ->
        val raw = v.plateNumber.trim().uppercase(Locale.US)
        val norm = normalizePlate(raw)
        require(norm.length >= 2) { "Enter a valid vehicle number." }
        userCol(uid, "vehicles").document().set(
            mapOf(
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
        ).await()
    }

    override suspend fun deleteVehicle(id: String) = deleteDoc("vehicles", id)

    // --- Onboarding ---
    override suspend fun saveOnboarding(r: OnboardingRecord): Result<Unit> =
        safeWrite(OperationType.CREATE, "onboarding") { uid ->
            require(r.fullName.isNotBlank()) { "Full name is required." }
            val code = r.employeeCode.ifBlank { "SG-${SimpleDateFormat("yyMM", Locale.US).format(Date())}-${(100..999).random()}" }
            userCol(uid, "onboarding").document().set(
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
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "onboarding/${record.id}") { uid ->
        userCol(uid, "onboarding").document(record.id).update(
            mapOf(
                "status" to newStatus.name,
                "approvedBy" to approvedBy.trim().take(120),
                "remarks" to remarks.trim().take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (newStatus == OnboardingStatus.APPROVED) {
            userCol(uid, "employees").document().set(
                mapOf(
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
                    "loginEnabled" to true,
                    "passwordUpdatedAtMs" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    override suspend fun deleteOnboarding(id: String) = deleteDoc("onboarding", id)

    // --- Panic Alert ---
    override suspend fun logPanicAlert(
        triggeredBy: String,
        roleLabel: String,
        branchName: String,
        emergencyPhone: String,
        note: String
    ): Result<Unit> = safeWrite(OperationType.CREATE, "panicAlerts") { uid ->
        userCol(uid, "panicAlerts").document().set(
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
        safeWrite(OperationType.CREATE, "clientFeedback") { uid ->
            require(f.message.isNotBlank()) { "Feedback comment is required." }
            val now = if (f.createdAtMs > 0L) f.createdAtMs else System.currentTimeMillis()
            userCol(uid, "clientFeedback").document().set(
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

    override suspend fun deleteClientFeedback(id: String) = deleteDoc("clientFeedback", id)

    // --- Authorised Person Direct Chat ---
    override suspend fun sendChatMessage(m: ChatMessage): Result<Unit> =
        safeWrite(OperationType.CREATE, "chatMessages") { uid ->
            require(m.text.isNotBlank()) { "Message cannot be empty." }
            val now = if (m.sentAtMs > 0L) m.sentAtMs else System.currentTimeMillis()
            userCol(uid, "chatMessages").document().set(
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

    override suspend fun deleteChatMessage(id: String) = deleteDoc("chatMessages", id)

    // --- Complaint Tickets & Step-wise Replies ---
    override suspend fun createComplaintTicket(t: ComplaintTicket): Result<Unit> =
        safeWrite(OperationType.CREATE, "complaintTickets") { uid ->
            require(t.subject.isNotBlank()) { "Ticket subject is required." }
            val now = if (t.createdAtMs > 0L) t.createdAtMs else System.currentTimeMillis()
            val code = t.ticketCode.ifBlank { "TKT-${(1000..9999).random()}" }
            val initStep = encodeTicketStep(
                TicketStep(now, t.raisedBy.ifBlank { "Client" }, t.raisedByRole, TicketStatus.OPEN.name, "Ticket raised: ${t.description.ifBlank { t.subject }}")
            )
            userCol(uid, "complaintTickets").document().set(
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
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "complaintTickets/${ticket.id}") { uid ->
        require(replyText.isNotBlank()) { "Reply message is required." }
        val step = encodeTicketStep(
            TicketStep(System.currentTimeMillis(), authorName.ifBlank { "Admin" }, authorRole, newStatus.name, replyText.trim())
        )
        val updatedSteps = (ticket.steps + step).takeLast(50)
        userCol(uid, "complaintTickets").document(ticket.id).update(
            mapOf(
                "status" to newStatus.name,
                "assignedTo" to assignedTo.trim().take(120),
                "steps" to updatedSteps,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deleteComplaintTicket(id: String) = deleteDoc("complaintTickets", id)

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
        safeWrite(OperationType.CREATE, "payslips") { uid ->
            require(p.employeeName.isNotBlank()) { "Employee name is required." }
            userCol(uid, "payslips").document().set(payslipToMap(p)).await()
        }

    override suspend fun savePayslipsBatch(list: List<PayslipRecord>): Result<Unit> =
        safeWrite(OperationType.CREATE, "payslips/batch") { uid ->
            val batch = db.batch()
            list.take(40).forEach { p ->
                val ref = userCol(uid, "payslips").document()
                batch.set(ref, payslipToMap(p))
            }
            batch.commit().await()
        }

    override suspend fun deletePayslip(id: String) = deleteDoc("payslips", id)

    // --- Attendance Regularization Requests ---
    override suspend fun submitRegularization(r: AttendanceRegularization): Result<Unit> =
        safeWrite(OperationType.CREATE, "regularizations") { uid ->
            require(r.employeeName.isNotBlank()) { "Employee name is required." }
            require(r.dateKey.isNotBlank()) { "Date is required." }
            require(r.reason.isNotBlank()) { "Reason is required." }
            val now = if (r.createdAtMs > 0L) r.createdAtMs else System.currentTimeMillis()
            userCol(uid, "regularizations").document().set(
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
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "regularizations/${reg.id}") { uid ->
        val cleanApprover = approvedBy.trim().take(120)
        val cleanNote = note.trim().take(300)
        userCol(uid, "regularizations").document(reg.id).update(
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
            userCol(uid, "attendance").document().set(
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

    override suspend fun deleteRegularization(id: String) = deleteDoc("regularizations", id)

    // --- Leave Requests ---
    override suspend fun submitLeaveRequest(l: LeaveRequest): Result<Unit> =
        safeWrite(OperationType.CREATE, "leaveRequests") { uid ->
            require(l.employeeName.isNotBlank()) { "Employee name is required." }
            require(l.fromDate.isNotBlank() && l.toDate.isNotBlank()) { "Select leave dates." }
            require(l.reason.isNotBlank()) { "Leave reason is required." }
            val now = if (l.createdAtMs > 0L) l.createdAtMs else System.currentTimeMillis()
            val days = countLeaveDays(l.fromDate, l.toDate).coerceIn(1L, 365L)
            userCol(uid, "leaveRequests").document().set(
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
    ): Result<Unit> = safeWrite(OperationType.UPDATE, "leaveRequests/$id") { uid ->
        userCol(uid, "leaveRequests").document(id).update(
            mapOf(
                "status" to status.name,
                "approvedBy" to approvedBy.trim().take(120),
                "approverNote" to note.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun deleteLeaveRequest(id: String) = deleteDoc("leaveRequests", id)

    // --- Optional Starter Setup (only when user taps "Load Starter Setup") ---
    override suspend fun seedStarterSetup(): Result<Unit> = safeWrite(OperationType.WRITE, "starterSeed") { uid ->
        val branchA = userCol(uid, "branches").document()
        val branchB = userCol(uid, "branches").document()
        branchA.set(
            mapOf(
                "name" to "HQ Industrial Campus", "code" to "HQ-01",
                "address" to "Plot 14, Sector 62", "city" to "Noida",
                "supervisorName" to "Rajesh Verma", "supervisorPhone" to "+919876543210",
                "latitude" to 28.6279, "longitude" to 77.3649, "radiusMeters" to 150L,
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        branchB.set(
            mapOf(
                "name" to "West Logistics Hub", "code" to "WL-02",
                "address" to "NH-48 Logistics Park", "city" to "Gurugram",
                "supervisorName" to "Sunil Nair", "supervisorPhone" to "+919811223344",
                "latitude" to 28.4595, "longitude" to 77.0266, "radiusMeters" to 200L,
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        listOf("Security" to "SEC", "Housekeeping" to "HK", "Operations" to "OPS", "Maintenance" to "MNT").forEach { (name, code) ->
            userCol(uid, "departments").document().set(
                mapOf("name" to name, "code" to code, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }
        listOf(
            "Security Guard" to "Security",
            "Security Supervisor" to "Security",
            "Field Officer" to "Operations",
            "Housekeeping Staff" to "Housekeeping",
            "Site Manager" to "Operations"
        ).forEach { (name, dept) ->
            userCol(uid, "designations").document().set(
                mapOf("name" to name, "departmentName" to dept, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }
        val shiftDefs = listOf(
            Triple("Morning Shift", "06:00", "14:00") to false,
            Triple("General Shift", "09:00", "18:00") to false,
            Triple("Evening Shift", "14:00", "22:00") to false,
            Triple("Night Shift", "22:00", "06:00") to true
        )
        shiftDefs.forEach { (triple, isNight) ->
            userCol(uid, "shifts").document().set(
                mapOf(
                    "name" to triple.first, "startTime" to triple.second, "endTime" to triple.third,
                    "dutyHours" to calculateDutyHours(triple.second, triple.third),
                    "graceMinutes" to 15L, "nightShift" to isNight,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        listOf("Guard Uniform & ID Check", "Attendance Register Verified", "CCTV & Gate Camera Working", "Fire Extinguisher Pressure Check").forEach { title ->
            userCol(uid, "visitChecklists").document().set(
                mapOf(
                    "branchId" to branchA.id, "branchName" to "HQ Industrial Campus",
                    "title" to title, "required" to true,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        listOf("Main Gate Checkpoint", "Warehouse Perimeter", "Diesel Generator Yard", "Basement Parking Deck").forEachIndexed { idx, name ->
            userCol(uid, "patrolAreas").document().set(
                mapOf(
                    "name" to name, "code" to "CP-0${idx + 1}",
                    "branchId" to branchA.id, "branchName" to "HQ Industrial Campus",
                    "description" to "Scheduled night verification point", "expectedRounds" to 4L,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        listOf(
            Triple("Morning Fill Cycle", "06:00", "07:30"),
            Triple("Evening Fill Cycle", "18:00", "19:30")
        ).forEach { (label, st, et) ->
            userCol(uid, "waterSchedules").document().set(
                mapOf(
                    "branchId" to branchA.id, "branchName" to "HQ Industrial Campus",
                    "label" to label, "startTime" to st, "endTime" to et, "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        userCol(uid, "accessRoles").document().set(
            mapOf(
                "name" to "HQ Client Representative", "email" to "client@campus.example", "phone" to "+919820011223",
                "role" to UserRole.CLIENT.name, "permission" to AccessPermission.VIEW_AND_DOWNLOAD.name,
                "assignedBranchId" to branchA.id, "assignedBranchName" to "HQ Industrial Campus",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        userCol(uid, "accessRoles").document().set(
            mapOf(
                "name" to "West Hub Manager", "email" to "manager@westhub.example", "phone" to "+919830044556",
                "role" to UserRole.MANAGER.name, "permission" to AccessPermission.BRANCH_EDITOR.name,
                "assignedBranchId" to branchB.id, "assignedBranchName" to "West Logistics Hub",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        userCol(uid, "settings").document("org").set(
            mapOf(
                "orgName" to "ShiftGuard ERP",
                "emergencyPhone" to "112",
                "emergencyLabel" to "Emergency Control Desk",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override suspend fun syncLoginDirectory(
        orgName: String,
        apkDownloadUrl: String,
        employees: List<Employee>,
        roles: List<AccessRole>
    ): Result<Unit> = safeWrite(OperationType.WRITE, "loginDirectory") { uid ->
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
