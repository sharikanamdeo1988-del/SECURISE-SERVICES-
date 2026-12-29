package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Strictly on-device offline ERP data store used ONLY when the user explicitly selects
 * Offline Device Mode (e.g., in standalone APK builds without Google Services configured).
 * Never calls Firebase Auth or Firestore.
 */
class LocalErpDataSource(context: Context) : ErpDataSource {

    private val storeFile = File(context.applicationContext.filesDir, "local_erp_store.json")

    private val settingsFlow = MutableStateFlow<OrgSettings?>(null)
    private val departmentsFlow = MutableStateFlow<List<Department>>(emptyList())
    private val designationsFlow = MutableStateFlow<List<Designation>>(emptyList())
    private val branchesFlow = MutableStateFlow<List<Branch>>(emptyList())
    private val rolesFlow = MutableStateFlow<List<AccessRole>>(emptyList())
    private val employeesFlow = MutableStateFlow<List<Employee>>(emptyList())
    private val shiftsFlow = MutableStateFlow<List<WorkShift>>(emptyList())
    private val attendanceFlow = MutableStateFlow<List<AttendanceLog>>(emptyList())
    private val patrolAreasFlow = MutableStateFlow<List<PatrolArea>>(emptyList())
    private val patrolLogsFlow = MutableStateFlow<List<PatrolLog>>(emptyList())
    private val visitChecklistsFlow = MutableStateFlow<List<VisitChecklistItem>>(emptyList())
    private val siteVisitsFlow = MutableStateFlow<List<SiteVisit>>(emptyList())
    private val tankersFlow = MutableStateFlow<List<TankerLog>>(emptyList())
    private val waterLogsFlow = MutableStateFlow<List<WaterMotorLog>>(emptyList())
    private val waterSchedulesFlow = MutableStateFlow<List<WaterSchedule>>(emptyList())
    private val gatePassesFlow = MutableStateFlow<List<GatePass>>(emptyList())
    private val vehiclesFlow = MutableStateFlow<List<RegisteredVehicle>>(emptyList())
    private val onboardingFlow = MutableStateFlow<List<OnboardingRecord>>(emptyList())
    private val panicAlertsFlow = MutableStateFlow<List<PanicAlert>>(emptyList())
    private val feedbackFlow = MutableStateFlow<List<ClientFeedback>>(emptyList())
    private val chatFlow = MutableStateFlow<List<ChatMessage>>(emptyList())
    private val ticketsFlow = MutableStateFlow<List<ComplaintTicket>>(emptyList())
    private val payslipsFlow = MutableStateFlow<List<PayslipRecord>>(emptyList())
    private val regularizationsFlow = MutableStateFlow<List<AttendanceRegularization>>(emptyList())
    private val leaveRequestsFlow = MutableStateFlow<List<LeaveRequest>>(emptyList())
    private val deviceSessionsFlow = MutableStateFlow<List<EmployeeDeviceSession>>(emptyList())

    init {
        loadFromDisk()
    }

    private fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(16)

    override fun observeOrgSettings(): Flow<OrgSettings?> = settingsFlow.asStateFlow()
    override fun observeDepartments(): Flow<List<Department>> = departmentsFlow.asStateFlow()
    override fun observeDesignations(): Flow<List<Designation>> = designationsFlow.asStateFlow()
    override fun observeBranches(): Flow<List<Branch>> = branchesFlow.asStateFlow()
    override fun observeAccessRoles(): Flow<List<AccessRole>> = rolesFlow.asStateFlow()
    override fun observeEmployees(): Flow<List<Employee>> = employeesFlow.asStateFlow()
    override fun observeShifts(): Flow<List<WorkShift>> = shiftsFlow.asStateFlow()
    override fun observeAttendance(): Flow<List<AttendanceLog>> = attendanceFlow.asStateFlow()
    override fun observePatrolAreas(): Flow<List<PatrolArea>> = patrolAreasFlow.asStateFlow()
    override fun observePatrolLogs(): Flow<List<PatrolLog>> = patrolLogsFlow.asStateFlow()
    override fun observeVisitChecklists(): Flow<List<VisitChecklistItem>> = visitChecklistsFlow.asStateFlow()
    override fun observeSiteVisits(): Flow<List<SiteVisit>> = siteVisitsFlow.asStateFlow()
    override fun observeTankers(): Flow<List<TankerLog>> = tankersFlow.asStateFlow()
    override fun observeWaterLogs(): Flow<List<WaterMotorLog>> = waterLogsFlow.asStateFlow()
    override fun observeWaterSchedules(): Flow<List<WaterSchedule>> = waterSchedulesFlow.asStateFlow()
    override fun observeGatePasses(): Flow<List<GatePass>> = gatePassesFlow.asStateFlow()
    override fun observeVehicles(): Flow<List<RegisteredVehicle>> = vehiclesFlow.asStateFlow()
    override fun observeOnboarding(): Flow<List<OnboardingRecord>> = onboardingFlow.asStateFlow()
    override fun observePanicAlerts(): Flow<List<PanicAlert>> = panicAlertsFlow.asStateFlow()
    override fun observeClientFeedback(): Flow<List<ClientFeedback>> = feedbackFlow.asStateFlow()
    override fun observeChatMessages(): Flow<List<ChatMessage>> = chatFlow.asStateFlow()
    override fun observeComplaintTickets(): Flow<List<ComplaintTicket>> = ticketsFlow.asStateFlow()
    override fun observePayslips(): Flow<List<PayslipRecord>> = payslipsFlow.asStateFlow()
    override fun observeRegularizations(): Flow<List<AttendanceRegularization>> = regularizationsFlow.asStateFlow()
    override fun observeLeaveRequests(): Flow<List<LeaveRequest>> = leaveRequestsFlow.asStateFlow()
    override fun observeDeviceSessions(): Flow<List<EmployeeDeviceSession>> = deviceSessionsFlow.asStateFlow()

    override suspend fun saveOrgSettings(orgName: String, emergencyPhone: String, emergencyLabel: String, apkDownloadUrl: String): Result<Unit> = runCatching {
        val cleanPhone = emergencyPhone.trim().take(30)
        require(cleanPhone.length >= 3) { "Enter a valid emergency contact number." }
        val cleanUrl = com.example.util.ExternalActions.sanitizeWebUrl(apkDownloadUrl)
        settingsFlow.value = OrgSettings(
            id = "org",
            orgName = orgName.trim().take(120).ifBlank { "ShiftGuard ERP" },
            emergencyPhone = cleanPhone,
            emergencyLabel = emergencyLabel.trim().take(80).ifBlank { "Control Room Helpline" },
            apkDownloadUrl = cleanUrl
        )
        persistToDisk()
    }

    override suspend fun addDepartment(d: Department): Result<Unit> = runCatching {
        require(d.name.isNotBlank()) { "Department name is required." }
        departmentsFlow.value = departmentsFlow.value + d.copy(id = newId(), name = d.name.trim(), code = d.code.trim().uppercase(Locale.US))
        persistToDisk()
    }

    override suspend fun deleteDepartment(id: String): Result<Unit> = runCatching {
        departmentsFlow.value = departmentsFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun addDesignation(d: Designation): Result<Unit> = runCatching {
        require(d.name.isNotBlank()) { "Designation name is required." }
        designationsFlow.value = designationsFlow.value + d.copy(id = newId(), name = d.name.trim(), departmentName = d.departmentName.trim())
        persistToDisk()
    }

    override suspend fun deleteDesignation(id: String): Result<Unit> = runCatching {
        designationsFlow.value = designationsFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun addBranch(b: Branch): Result<Unit> = runCatching {
        require(b.name.isNotBlank()) { "Branch name is required." }
        branchesFlow.value = branchesFlow.value + b.copy(
            id = newId(),
            name = b.name.trim().take(120),
            code = b.code.trim().take(30).ifBlank { "BR" }
        )
        persistToDisk()
    }

    override suspend fun deleteBranch(id: String): Result<Unit> = runCatching {
        branchesFlow.value = branchesFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun addAccessRole(r: AccessRole, rawPassword: String?): Result<Unit> = runCatching {
        require(r.name.isNotBlank()) { "Name is required." }
        rolesFlow.value = rolesFlow.value + r.copy(id = newId(), name = r.name.trim())
        persistToDisk()
    }

    override suspend fun updateAccessRolePermission(id: String, permission: AccessPermission): Result<Unit> = runCatching {
        rolesFlow.value = rolesFlow.value.map { if (it.id == id) it.copy(permission = permission.name) else it }
        persistToDisk()
    }

    override suspend fun updateAccessRoleCredentials(
        id: String,
        loginId: String,
        phone: String,
        passwordHash: String?,
        loginEnabled: Boolean,
        rawPassword: String?
    ): Result<Unit> = runCatching {
        require(loginId.isNotBlank()) { "Login ID is required." }
        rolesFlow.value = rolesFlow.value.map { r ->
            if (r.id == id) {
                r.copy(
                    loginId = loginId.trim(),
                    phone = phone.trim(),
                    loginPasswordHash = if (!passwordHash.isNullOrBlank()) passwordHash else r.loginPasswordHash,
                    loginEnabled = loginEnabled,
                    passwordUpdatedAtMs = if (!passwordHash.isNullOrBlank()) System.currentTimeMillis() else r.passwordUpdatedAtMs
                )
            } else r
        }
        persistToDisk()
    }

    override suspend fun deleteAccessRole(id: String): Result<Unit> = runCatching {
        rolesFlow.value = rolesFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun addEmployee(e: Employee, rawPassword: String?): Result<Unit> = runCatching {
        require(e.fullName.isNotBlank()) { "Employee name is required." }
        employeesFlow.value = employeesFlow.value + e.copy(
            id = newId(),
            employeeCode = e.employeeCode.ifBlank { "EMP-${System.currentTimeMillis() % 10000}" },
            fullName = e.fullName.trim()
        )
        persistToDisk()
    }

    override suspend fun updateEmployeeCredentials(
        id: String,
        employeeCode: String,
        phone: String,
        passwordHash: String?,
        loginEnabled: Boolean,
        rawPassword: String?
    ): Result<Unit> = runCatching {
        require(employeeCode.isNotBlank()) { "Employee ID is required." }
        employeesFlow.value = employeesFlow.value.map { e ->
            if (e.id == id) {
                e.copy(
                    employeeCode = employeeCode.trim(),
                    phone = phone.trim(),
                    loginPasswordHash = if (!passwordHash.isNullOrBlank()) passwordHash else e.loginPasswordHash,
                    loginEnabled = loginEnabled,
                    passwordUpdatedAtMs = if (!passwordHash.isNullOrBlank()) System.currentTimeMillis() else e.passwordUpdatedAtMs
                )
            } else e
        }
        persistToDisk()
    }

    override suspend fun deleteEmployee(id: String): Result<Unit> = runCatching {
        employeesFlow.value = employeesFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun addShift(s: WorkShift): Result<Unit> = runCatching {
        require(s.name.isNotBlank()) { "Shift name is required." }
        val duty = if (s.dutyHours > 0.0) s.dutyHours else calculateDutyHours(s.startTime, s.endTime)
        shiftsFlow.value = shiftsFlow.value + s.copy(id = newId(), name = s.name.trim(), dutyHours = duty)
        persistToDisk()
    }

    override suspend fun deleteShift(id: String): Result<Unit> = runCatching {
        shiftsFlow.value = shiftsFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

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
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val entry = AttendanceLog(
            id = newId(),
            employeeId = employeeId,
            employeeName = employeeName.trim(),
            departmentName = departmentName.trim(),
            designation = designation.trim(),
            branchId = branchId,
            branchName = branchName,
            shiftId = shiftId,
            shiftName = shiftName,
            dateKey = todayDateKey(now),
            punchInMs = now,
            status = status.name,
            notes = notes.trim(),
            punchInLat = lat,
            punchInLng = lng,
            punchInDistanceMeters = distanceMeters,
            punchInGeofenceOk = geofenceOk,
            punchInSelfiePath = selfiePath
        )
        attendanceFlow.value = listOf(entry) + attendanceFlow.value
        persistToDisk()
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
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val mins = ((now - log.punchInMs).coerceAtLeast(0L) / 60_000L)
        val autoStatus = evaluateDutyStatus(mins, shiftDutyHours)
        attendanceFlow.value = attendanceFlow.value.map {
            if (it.id == log.id) it.copy(
                punchOutMs = now,
                durationMinutes = mins,
                status = autoStatus.name,
                notes = notes,
                punchOutLat = lat,
                punchOutLng = lng,
                punchOutDistanceMeters = distanceMeters,
                punchOutGeofenceOk = geofenceOk,
                punchOutSelfiePath = selfiePath
            ) else it
        }
        persistToDisk()
    }

    override suspend fun deleteAttendance(id: String): Result<Unit> = runCatching {
        attendanceFlow.value = attendanceFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun addPatrolArea(a: PatrolArea): Result<Unit> = runCatching {
        patrolAreasFlow.value = patrolAreasFlow.value + a.copy(id = newId(), name = a.name.trim(), code = a.code.ifBlank { "CP" })
        persistToDisk()
    }

    override suspend fun deletePatrolArea(id: String): Result<Unit> = runCatching {
        patrolAreasFlow.value = patrolAreasFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun logPatrolCheckIn(p: PatrolLog): Result<Unit> = runCatching {
        val now = if (p.checkInMs > 0L) p.checkInMs else System.currentTimeMillis()
        patrolLogsFlow.value = listOf(p.copy(id = newId(), dateKey = todayDateKey(now), checkInMs = now)) + patrolLogsFlow.value
        persistToDisk()
    }

    override suspend fun deletePatrolLog(id: String): Result<Unit> = runCatching {
        patrolLogsFlow.value = patrolLogsFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun addVisitChecklistItem(item: VisitChecklistItem): Result<Unit> = runCatching {
        require(item.title.isNotBlank()) { "Checklist item title is required." }
        visitChecklistsFlow.value = visitChecklistsFlow.value + item.copy(id = newId(), title = item.title.trim())
        persistToDisk()
    }

    override suspend fun deleteVisitChecklistItem(id: String): Result<Unit> = runCatching {
        visitChecklistsFlow.value = visitChecklistsFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun startSiteVisit(v: SiteVisit): Result<Unit> = runCatching {
        require(v.visitorName.isNotBlank()) { "Visitor / Officer name is required." }
        val now = if (v.startTimeMs > 0L) v.startTimeMs else System.currentTimeMillis()
        siteVisitsFlow.value = listOf(
            v.copy(
                id = newId(),
                dateKey = todayDateKey(now),
                startTimeMs = now,
                visitStatus = VisitStatus.IN_PROGRESS.name,
                approvalStatus = ApprovalStatus.PENDING.name
            )
        ) + siteVisitsFlow.value
        persistToDisk()
    }

    override suspend fun completeSiteVisit(
        visit: SiteVisit,
        endOdometerKm: Double,
        endPhotoPath: String,
        endLat: Double,
        endLng: Double,
        checklistResults: List<String>,
        remarks: String
    ): Result<Unit> = runCatching {
        val dist = kotlin.math.round((endOdometerKm - visit.startOdometerKm).coerceAtLeast(0.0) * 100.0) / 100.0
        siteVisitsFlow.value = siteVisitsFlow.value.map {
            if (it.id == visit.id) it.copy(
                endTimeMs = System.currentTimeMillis(),
                endOdometerKm = endOdometerKm,
                distanceKm = dist,
                endPhotoPath = endPhotoPath,
                endLat = endLat,
                endLng = endLng,
                checklistResults = checklistResults,
                remarks = remarks,
                visitStatus = VisitStatus.COMPLETED.name,
                approvalStatus = ApprovalStatus.PENDING.name
            ) else it
        }
        persistToDisk()
    }

    override suspend fun updateSiteVisitApproval(
        id: String,
        status: ApprovalStatus,
        approvedBy: String,
        note: String
    ): Result<Unit> = runCatching {
        siteVisitsFlow.value = siteVisitsFlow.value.map {
            if (it.id == id) it.copy(approvalStatus = status.name, approvedBy = approvedBy, approvalNote = note) else it
        }
        persistToDisk()
    }

    override suspend fun deleteSiteVisit(id: String): Result<Unit> = runCatching {
        siteVisitsFlow.value = siteVisitsFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun addTankerLog(t: TankerLog): Result<Unit> = runCatching {
        val timeIn = if (t.timeInMs > 0L) t.timeInMs else System.currentTimeMillis()
        tankersFlow.value = listOf(
            t.copy(
                id = newId(),
                vehicleNo = t.vehicleNo.trim().uppercase(Locale.US),
                dateKey = t.dateKey.ifBlank { todayDateKey(timeIn) },
                timeInMs = timeIn
            )
        ) + tankersFlow.value
        persistToDisk()
    }

    override suspend fun markTankerTimeOut(id: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        tankersFlow.value = tankersFlow.value.map { if (it.id == id) it.copy(timeOutMs = now) else it }
        persistToDisk()
    }

    override suspend fun deleteTanker(id: String): Result<Unit> = runCatching {
        tankersFlow.value = tankersFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun addWaterMotorLog(w: WaterMotorLog): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        waterLogsFlow.value = listOf(
            w.copy(id = newId(), dateKey = todayDateKey(now), checkTimeLabel = w.checkTimeLabel.ifBlank { currentTimeLabel(now) })
        ) + waterLogsFlow.value
        persistToDisk()
    }

    override suspend fun stopMotor(log: WaterMotorLog): Result<Unit> = runCatching {
        val end = System.currentTimeMillis()
        val runtime = if (log.motorStartMs > 0L) ((end - log.motorStartMs).coerceAtLeast(0L) / 60_000L) else 0L
        waterLogsFlow.value = waterLogsFlow.value.map {
            if (it.id == log.id) it.copy(motorEndMs = end, motorRuntimeMinutes = runtime) else it
        }
        persistToDisk()
    }

    override suspend fun deleteWaterLog(id: String): Result<Unit> = runCatching {
        waterLogsFlow.value = waterLogsFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun addWaterSchedule(s: WaterSchedule): Result<Unit> = runCatching {
        waterSchedulesFlow.value = waterSchedulesFlow.value + s.copy(id = newId())
        persistToDisk()
    }

    override suspend fun toggleWaterSchedule(id: String, enabled: Boolean): Result<Unit> = runCatching {
        waterSchedulesFlow.value = waterSchedulesFlow.value.map { if (it.id == id) it.copy(enabled = enabled) else it }
        persistToDisk()
    }

    override suspend fun deleteWaterSchedule(id: String): Result<Unit> = runCatching {
        waterSchedulesFlow.value = waterSchedulesFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun createGatePass(g: GatePass): Result<Unit> = runCatching {
        val now = if (g.timeInMs > 0L) g.timeInMs else System.currentTimeMillis()
        gatePassesFlow.value = listOf(
            g.copy(id = newId(), passCode = g.passCode.ifBlank { "GP-${(1000..9999).random()}" }, dateKey = todayDateKey(now), timeInMs = now)
        ) + gatePassesFlow.value
        persistToDisk()
    }

    override suspend fun updateGatePassStatus(id: String, status: ApprovalStatus, note: String): Result<Unit> = runCatching {
        gatePassesFlow.value = gatePassesFlow.value.map {
            if (it.id == id) it.copy(approvalStatus = status.name, approvalNote = note) else it
        }
        persistToDisk()
    }

    override suspend fun checkOutGatePass(id: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        gatePassesFlow.value = gatePassesFlow.value.map { if (it.id == id) it.copy(timeOutMs = now) else it }
        persistToDisk()
    }

    override suspend fun deleteGatePass(id: String): Result<Unit> = runCatching {
        gatePassesFlow.value = gatePassesFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun addVehicle(v: RegisteredVehicle): Result<Unit> = runCatching {
        val raw = v.plateNumber.trim().uppercase(Locale.US)
        vehiclesFlow.value = listOf(v.copy(id = newId(), plateNumber = raw, normalizedPlate = normalizePlate(raw))) + vehiclesFlow.value
        persistToDisk()
    }

    override suspend fun deleteVehicle(id: String): Result<Unit> = runCatching {
        vehiclesFlow.value = vehiclesFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun saveOnboarding(r: OnboardingRecord): Result<Unit> = runCatching {
        val code = r.employeeCode.ifBlank { "SG-${SimpleDateFormat("yyMM", Locale.US).format(Date())}-${(100..999).random()}" }
        onboardingFlow.value = listOf(r.copy(id = newId(), employeeCode = code)) + onboardingFlow.value
        persistToDisk()
    }

    override suspend fun updateOnboardingStatus(
        record: OnboardingRecord,
        newStatus: OnboardingStatus,
        approvedBy: String,
        remarks: String
    ): Result<Unit> = runCatching {
        onboardingFlow.value = onboardingFlow.value.map {
            if (it.id == record.id) it.copy(status = newStatus.name, approvedBy = approvedBy, remarks = remarks) else it
        }
        if (newStatus == OnboardingStatus.APPROVED) {
            employeesFlow.value = employeesFlow.value + Employee(
                id = newId(),
                employeeCode = record.employeeCode,
                fullName = record.fullName,
                departmentName = record.departmentName,
                designation = record.designation,
                phone = record.phone,
                email = record.email,
                branchId = record.branchId,
                branchName = record.branchName,
                shiftName = "General",
                active = true
            )
        }
        persistToDisk()
    }

    override suspend fun deleteOnboarding(id: String): Result<Unit> = runCatching {
        onboardingFlow.value = onboardingFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun logPanicAlert(
        triggeredBy: String,
        roleLabel: String,
        branchName: String,
        emergencyPhone: String,
        note: String
    ): Result<Unit> = runCatching {
        panicAlertsFlow.value = listOf(
            PanicAlert(
                id = newId(),
                triggeredBy = triggeredBy,
                roleLabel = roleLabel,
                branchName = branchName,
                emergencyPhone = emergencyPhone,
                alertNote = note,
                triggeredAtMs = System.currentTimeMillis()
            )
        ) + panicAlertsFlow.value
        persistToDisk()
    }

    override suspend fun addClientFeedback(f: ClientFeedback): Result<Unit> = runCatching {
        require(f.message.isNotBlank()) { "Feedback comment is required." }
        val now = if (f.createdAtMs > 0L) f.createdAtMs else System.currentTimeMillis()
        feedbackFlow.value = listOf(f.copy(id = newId(), createdAtMs = now)) + feedbackFlow.value
        persistToDisk()
    }

    override suspend fun deleteClientFeedback(id: String): Result<Unit> = runCatching {
        feedbackFlow.value = feedbackFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun sendChatMessage(m: ChatMessage): Result<Unit> = runCatching {
        require(m.text.isNotBlank()) { "Message cannot be empty." }
        val now = if (m.sentAtMs > 0L) m.sentAtMs else System.currentTimeMillis()
        chatFlow.value = chatFlow.value + m.copy(id = newId(), sentAtMs = now)
        persistToDisk()
    }

    override suspend fun deleteChatMessage(id: String): Result<Unit> = runCatching {
        chatFlow.value = chatFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun createComplaintTicket(t: ComplaintTicket): Result<Unit> = runCatching {
        require(t.subject.isNotBlank()) { "Ticket subject is required." }
        val now = if (t.createdAtMs > 0L) t.createdAtMs else System.currentTimeMillis()
        val code = t.ticketCode.ifBlank { "TKT-${(1000..9999).random()}" }
        val initStep = encodeTicketStep(
            TicketStep(now, t.raisedBy.ifBlank { "Client" }, t.raisedByRole, TicketStatus.OPEN.name, "Ticket raised: ${t.description.ifBlank { t.subject }}")
        )
        ticketsFlow.value = listOf(
            t.copy(id = newId(), ticketCode = code, status = TicketStatus.OPEN.name, steps = listOf(initStep), createdAtMs = now)
        ) + ticketsFlow.value
        persistToDisk()
    }

    override suspend fun addTicketReply(
        ticket: ComplaintTicket,
        newStatus: TicketStatus,
        authorName: String,
        authorRole: String,
        replyText: String,
        assignedTo: String
    ): Result<Unit> = runCatching {
        val step = encodeTicketStep(
            TicketStep(System.currentTimeMillis(), authorName.ifBlank { "Admin" }, authorRole, newStatus.name, replyText.trim())
        )
        ticketsFlow.value = ticketsFlow.value.map {
            if (it.id == ticket.id) it.copy(status = newStatus.name, assignedTo = assignedTo, steps = (it.steps + step).takeLast(50))
            else it
        }
        persistToDisk()
    }

    override suspend fun deleteComplaintTicket(id: String): Result<Unit> = runCatching {
        ticketsFlow.value = ticketsFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun savePayslip(p: PayslipRecord): Result<Unit> = runCatching {
        val now = if (p.generatedAtMs > 0L) p.generatedAtMs else System.currentTimeMillis()
        val slipNo = p.slipNumber.ifBlank { "PAY-${p.monthKey.replace("-", "")}-${(100..999).random()}" }
        payslipsFlow.value = listOf(p.copy(id = newId(), slipNumber = slipNo, generatedAtMs = now)) + payslipsFlow.value
        persistToDisk()
    }

    override suspend fun savePayslipsBatch(list: List<PayslipRecord>): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val created = list.map { p ->
            val slipNo = p.slipNumber.ifBlank { "PAY-${p.monthKey.replace("-", "")}-${(100..999).random()}" }
            p.copy(id = newId(), slipNumber = slipNo, generatedAtMs = now)
        }
        payslipsFlow.value = created + payslipsFlow.value
        persistToDisk()
    }

    override suspend fun deletePayslip(id: String): Result<Unit> = runCatching {
        payslipsFlow.value = payslipsFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun submitRegularization(r: AttendanceRegularization): Result<Unit> = runCatching {
        require(r.employeeName.isNotBlank() && r.dateKey.isNotBlank() && r.reason.isNotBlank()) { "Fill all required regularization fields." }
        val now = if (r.createdAtMs > 0L) r.createdAtMs else System.currentTimeMillis()
        regularizationsFlow.value = listOf(r.copy(id = newId(), status = ApprovalStatus.PENDING.name, createdAtMs = now)) + regularizationsFlow.value
        persistToDisk()
    }

    override suspend fun updateRegularizationStatus(
        reg: AttendanceRegularization,
        status: ApprovalStatus,
        approvedBy: String,
        note: String
    ): Result<Unit> = runCatching {
        regularizationsFlow.value = regularizationsFlow.value.map {
            if (it.id == reg.id) it.copy(status = status.name, approvedBy = approvedBy, approverNote = note) else it
        }
        if (status == ApprovalStatus.APPROVED) {
            val inMs = parseDateKeyTimeToMs(reg.dateKey, reg.requestedInTime)
            var outMs = parseDateKeyTimeToMs(reg.dateKey, reg.requestedOutTime)
            if (outMs <= inMs) outMs += 24L * 3_600_000L
            val mins = ((outMs - inMs) / 60_000L).coerceAtLeast(0L)
            val entry = AttendanceLog(
                id = newId(),
                employeeId = reg.employeeId,
                employeeName = reg.employeeName,
                departmentName = reg.departmentName,
                designation = reg.designation,
                branchId = reg.branchId,
                branchName = reg.branchName,
                shiftId = reg.shiftId,
                shiftName = reg.shiftName.ifBlank { "General Shift" },
                dateKey = reg.dateKey,
                punchInMs = inMs,
                punchOutMs = outMs,
                durationMinutes = mins,
                status = AttendanceStatus.PRESENT.name,
                notes = "Regularized & approved by $approvedBy. ${reg.reason}"
            )
            attendanceFlow.value = listOf(entry) + attendanceFlow.value
        }
        persistToDisk()
    }

    override suspend fun deleteRegularization(id: String): Result<Unit> = runCatching {
        regularizationsFlow.value = regularizationsFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun submitLeaveRequest(l: LeaveRequest): Result<Unit> = runCatching {
        require(l.employeeName.isNotBlank() && l.fromDate.isNotBlank() && l.toDate.isNotBlank() && l.reason.isNotBlank()) { "Fill all required leave fields." }
        val now = if (l.createdAtMs > 0L) l.createdAtMs else System.currentTimeMillis()
        val days = countLeaveDays(l.fromDate, l.toDate).coerceIn(1L, 365L)
        leaveRequestsFlow.value = listOf(l.copy(id = newId(), totalDays = days, status = ApprovalStatus.PENDING.name, createdAtMs = now)) + leaveRequestsFlow.value
        persistToDisk()
    }

    override suspend fun updateLeaveStatus(
        id: String,
        status: ApprovalStatus,
        approvedBy: String,
        note: String
    ): Result<Unit> = runCatching {
        leaveRequestsFlow.value = leaveRequestsFlow.value.map {
            if (it.id == id) it.copy(status = status.name, approvedBy = approvedBy, approverNote = note) else it
        }
        persistToDisk()
    }

    override suspend fun deleteLeaveRequest(id: String): Result<Unit> = runCatching {
        leaveRequestsFlow.value = leaveRequestsFlow.value.filterNot { it.id == id }
        persistToDisk()
    }

    override suspend fun seedStarterSetup(): Result<Unit> = runCatching {
        val branchA = Branch(newId(), "HQ Industrial Campus", "HQ-01", "Plot 14, Sector 62", "Noida", "Rajesh Verma", "+919876543210", latitude = 28.6279, longitude = 77.3649, radiusMeters = 150L)
        val branchB = Branch(newId(), "West Logistics Hub", "WL-02", "NH-48 Logistics Park", "Gurugram", "Sunil Nair", "+919811223344", latitude = 28.4595, longitude = 77.0266, radiusMeters = 200L)
        branchesFlow.value = branchesFlow.value + listOf(branchA, branchB)
        departmentsFlow.value = departmentsFlow.value + listOf(
            Department(newId(), "Security", "SEC"),
            Department(newId(), "Housekeeping", "HK"),
            Department(newId(), "Operations", "OPS"),
            Department(newId(), "Maintenance", "MNT")
        )
        designationsFlow.value = designationsFlow.value + listOf(
            Designation(newId(), "Security Guard", "Security"),
            Designation(newId(), "Security Supervisor", "Security"),
            Designation(newId(), "Field Officer", "Operations"),
            Designation(newId(), "Housekeeping Staff", "Housekeeping"),
            Designation(newId(), "Site Manager", "Operations")
        )
        shiftsFlow.value = shiftsFlow.value + listOf(
            WorkShift(newId(), "Morning Shift", "06:00", "14:00", dutyHours = 8.0, graceMinutes = 15L, nightShift = false),
            WorkShift(newId(), "General Shift", "09:00", "18:00", dutyHours = 9.0, graceMinutes = 15L, nightShift = false),
            WorkShift(newId(), "Evening Shift", "14:00", "22:00", dutyHours = 8.0, graceMinutes = 15L, nightShift = false),
            WorkShift(newId(), "Night Shift", "22:00", "06:00", dutyHours = 8.0, graceMinutes = 15L, nightShift = true)
        )
        visitChecklistsFlow.value = visitChecklistsFlow.value + listOf(
            "Guard Uniform & ID Check",
            "Attendance Register Verified",
            "CCTV & Gate Camera Working",
            "Fire Extinguisher Pressure Check"
        ).map { VisitChecklistItem(newId(), branchA.id, branchA.name, it, true) }
        patrolAreasFlow.value = patrolAreasFlow.value + listOf(
            "Main Gate Checkpoint", "Warehouse Perimeter", "Diesel Generator Yard", "Basement Parking Deck"
        ).mapIndexed { i, n -> PatrolArea(newId(), n, "CP-0${i + 1}", branchA.id, branchA.name, "Night verification point", 4L) }
        waterSchedulesFlow.value = waterSchedulesFlow.value + listOf(
            WaterSchedule(newId(), branchA.id, branchA.name, "Morning Fill Cycle", "06:00", "07:30", true),
            WaterSchedule(newId(), branchA.id, branchA.name, "Evening Fill Cycle", "18:00", "19:30", true)
        )
        rolesFlow.value = rolesFlow.value + listOf(
            AccessRole(newId(), "HQ Client Representative", "client@campus.example", "+919820011223", UserRole.CLIENT.name, AccessPermission.VIEW_AND_DOWNLOAD.name, branchA.id, branchA.name),
            AccessRole(newId(), "West Hub Manager", "manager@westhub.example", "+919830044556", UserRole.MANAGER.name, AccessPermission.BRANCH_EDITOR.name, branchB.id, branchB.name)
        )
        if (settingsFlow.value == null) {
            settingsFlow.value = OrgSettings("org", "ShiftGuard ERP", "112", "Emergency Control Desk")
        }
        persistToDisk()
    }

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
    ): Result<Unit> = Result.success(Unit)

    override suspend fun deleteDeviceSession(id: String): Result<Unit> = runCatching {
        deviceSessionsFlow.value = deviceSessionsFlow.value.filterNot { it.id == id }
    }

    override suspend fun syncLoginDirectory(
        orgName: String,
        apkDownloadUrl: String,
        employees: List<Employee>,
        roles: List<AccessRole>
    ): Result<Unit> = Result.success(Unit)

    private fun persistToDisk() {
        runCatching {
            val root = JSONObject()
            settingsFlow.value?.let { s ->
                root.put("settings", JSONObject().apply {
                    put("orgName", s.orgName)
                    put("emergencyPhone", s.emergencyPhone)
                    put("emergencyLabel", s.emergencyLabel)
                    put("apkDownloadUrl", s.apkDownloadUrl)
                })
            }
            root.put("departments", JSONArray(departmentsFlow.value.map {
                JSONObject().apply { put("id", it.id); put("name", it.name); put("code", it.code) }
            }))
            root.put("designations", JSONArray(designationsFlow.value.map {
                JSONObject().apply { put("id", it.id); put("name", it.name); put("departmentName", it.departmentName) }
            }))
            root.put("branches", JSONArray(branchesFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("name", it.name); put("code", it.code)
                    put("address", it.address); put("city", it.city)
                    put("supervisorName", it.supervisorName); put("supervisorPhone", it.supervisorPhone)
                    put("latitude", it.latitude); put("longitude", it.longitude); put("radiusMeters", it.radiusMeters)
                }
            }))
            root.put("roles", JSONArray(rolesFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("name", it.name); put("email", it.email); put("phone", it.phone)
                    put("role", it.role); put("permission", it.permission)
                    put("assignedBranchId", it.assignedBranchId); put("assignedBranchName", it.assignedBranchName)
                    put("loginId", it.loginId); put("loginPasswordHash", it.loginPasswordHash)
                    put("loginEnabled", it.loginEnabled); put("passwordUpdatedAtMs", it.passwordUpdatedAtMs)
                }
            }))
            root.put("employees", JSONArray(employeesFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("employeeCode", it.employeeCode); put("fullName", it.fullName)
                    put("departmentName", it.departmentName); put("designation", it.designation)
                    put("phone", it.phone); put("email", it.email)
                    put("branchId", it.branchId); put("branchName", it.branchName)
                    put("shiftId", it.shiftId); put("shiftName", it.shiftName); put("active", it.active)
                    put("loginPasswordHash", it.loginPasswordHash); put("loginEnabled", it.loginEnabled)
                    put("passwordUpdatedAtMs", it.passwordUpdatedAtMs)
                }
            }))
            root.put("shifts", JSONArray(shiftsFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("name", it.name); put("startTime", it.startTime)
                    put("endTime", it.endTime); put("dutyHours", it.dutyHours)
                    put("graceMinutes", it.graceMinutes); put("nightShift", it.nightShift)
                }
            }))
            root.put("attendance", JSONArray(attendanceFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("employeeId", it.employeeId); put("employeeName", it.employeeName)
                    put("departmentName", it.departmentName); put("designation", it.designation)
                    put("branchId", it.branchId); put("branchName", it.branchName)
                    put("shiftId", it.shiftId); put("shiftName", it.shiftName); put("dateKey", it.dateKey)
                    put("punchInMs", it.punchInMs); put("punchOutMs", it.punchOutMs)
                    put("durationMinutes", it.durationMinutes); put("status", it.status); put("notes", it.notes)
                    put("punchInLat", it.punchInLat); put("punchInLng", it.punchInLng)
                    put("punchInDistanceMeters", it.punchInDistanceMeters); put("punchInGeofenceOk", it.punchInGeofenceOk)
                    put("punchInSelfiePath", it.punchInSelfiePath)
                    put("punchOutLat", it.punchOutLat); put("punchOutLng", it.punchOutLng)
                    put("punchOutDistanceMeters", it.punchOutDistanceMeters); put("punchOutGeofenceOk", it.punchOutGeofenceOk)
                    put("punchOutSelfiePath", it.punchOutSelfiePath)
                }
            }))
            root.put("patrolAreas", JSONArray(patrolAreasFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("name", it.name); put("code", it.code)
                    put("branchId", it.branchId); put("branchName", it.branchName)
                    put("description", it.description); put("expectedRounds", it.expectedRounds)
                }
            }))
            root.put("patrolLogs", JSONArray(patrolLogsFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("areaId", it.areaId); put("areaName", it.areaName)
                    put("branchId", it.branchId); put("branchName", it.branchName)
                    put("guardName", it.guardName); put("shiftName", it.shiftName); put("dateKey", it.dateKey)
                    put("checkInMs", it.checkInMs); put("status", it.status); put("remarks", it.remarks); put("photoPath", it.photoPath)
                }
            }))
            root.put("visitChecklists", JSONArray(visitChecklistsFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("branchId", it.branchId); put("branchName", it.branchName)
                    put("title", it.title); put("required", it.required)
                }
            }))
            root.put("siteVisits", JSONArray(siteVisitsFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("branchId", it.branchId); put("branchName", it.branchName)
                    put("visitorName", it.visitorName); put("purpose", it.purpose); put("dateKey", it.dateKey)
                    put("startTimeMs", it.startTimeMs); put("endTimeMs", it.endTimeMs)
                    put("startOdometerKm", it.startOdometerKm); put("endOdometerKm", it.endOdometerKm); put("distanceKm", it.distanceKm)
                    put("startPhotoPath", it.startPhotoPath); put("endPhotoPath", it.endPhotoPath)
                    put("startLat", it.startLat); put("startLng", it.startLng)
                    put("endLat", it.endLat); put("endLng", it.endLng)
                    put("checklistResults", JSONArray(it.checklistResults))
                    put("remarks", it.remarks); put("visitStatus", it.visitStatus)
                    put("approvalStatus", it.approvalStatus); put("approvalNote", it.approvalNote); put("approvedBy", it.approvedBy)
                }
            }))
            root.put("tankers", JSONArray(tankersFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("vehicleNo", it.vehicleNo); put("vendorName", it.vendorName)
                    put("capacityLiters", it.capacityLiters); put("branchId", it.branchId); put("branchName", it.branchName)
                    put("dateKey", it.dateKey); put("timeInMs", it.timeInMs); put("timeOutMs", it.timeOutMs)
                    put("driverName", it.driverName); put("tripNumber", it.tripNumber); put("remarks", it.remarks); put("photoPath", it.photoPath)
                }
            }))
            root.put("waterLogs", JSONArray(waterLogsFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("branchId", it.branchId); put("branchName", it.branchName)
                    put("dateKey", it.dateKey); put("checkTimeLabel", it.checkTimeLabel); put("levelPercent", it.levelPercent)
                    put("levelStatus", it.levelStatus); put("motorStartMs", it.motorStartMs); put("motorEndMs", it.motorEndMs)
                    put("motorRuntimeMinutes", it.motorRuntimeMinutes); put("assistantName", it.assistantName); put("remarks", it.remarks)
                }
            }))
            root.put("waterSchedules", JSONArray(waterSchedulesFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("branchId", it.branchId); put("branchName", it.branchName)
                    put("label", it.label); put("startTime", it.startTime); put("endTime", it.endTime); put("enabled", it.enabled)
                }
            }))
            root.put("gatePasses", JSONArray(gatePassesFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("passCode", it.passCode); put("passType", it.passType)
                    put("visitorName", it.visitorName); put("visitorPhone", it.visitorPhone); put("company", it.company)
                    put("purpose", it.purpose); put("vehicleNo", it.vehicleNo); put("hostName", it.hostName)
                    put("hostPhone", it.hostPhone); put("branchId", it.branchId); put("branchName", it.branchName)
                    put("dateKey", it.dateKey); put("timeInMs", it.timeInMs); put("timeOutMs", it.timeOutMs)
                    put("approvalStatus", it.approvalStatus); put("approvalNote", it.approvalNote); put("photoPath", it.photoPath)
                }
            }))
            root.put("vehicles", JSONArray(vehiclesFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("plateNumber", it.plateNumber); put("normalizedPlate", it.normalizedPlate)
                    put("ownerName", it.ownerName); put("vehicleType", it.vehicleType)
                    put("branchId", it.branchId); put("branchName", it.branchName); put("authorized", it.authorized); put("remarks", it.remarks)
                }
            }))
            root.put("onboarding", JSONArray(onboardingFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("employeeCode", it.employeeCode); put("fullName", it.fullName)
                    put("phone", it.phone); put("email", it.email); put("departmentName", it.departmentName); put("designation", it.designation)
                    put("branchId", it.branchId); put("branchName", it.branchName); put("bloodGroup", it.bloodGroup)
                    put("dob", it.dob); put("prevCompany", it.prevCompany); put("prevRole", it.prevRole)
                    put("prevExperience", it.prevExperience); put("leavingReason", it.leavingReason)
                    put("aadhaarNo", it.aadhaarNo); put("panNo", it.panNo); put("uanNo", it.uanNo); put("esicNo", it.esicNo)
                    put("familyMembers", JSONArray(it.familyMembers))
                    put("rel1Name", it.rel1Name); put("rel1Phone", it.rel1Phone); put("rel1Address", it.rel1Address)
                    put("rel2Name", it.rel2Name); put("rel2Phone", it.rel2Phone); put("rel2Address", it.rel2Address)
                    put("bankHolder", it.bankHolder); put("bankAccount", it.bankAccount); put("bankIfsc", it.bankIfsc); put("bankName", it.bankName)
                    put("aadhaarPhotoPath", it.aadhaarPhotoPath); put("panPhotoPath", it.panPhotoPath)
                    put("educationPhotoPath", it.educationPhotoPath); put("policePhotoPath", it.policePhotoPath)
                    put("bankPhotoPath", it.bankPhotoPath); put("profilePhotoPath", it.profilePhotoPath)
                    put("empSigPath", it.empSigPath); put("officerSigPath", it.officerSigPath)
                    put("status", it.status); put("approvedBy", it.approvedBy); put("remarks", it.remarks)
                }
            }))
            root.put("panicAlerts", JSONArray(panicAlertsFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("triggeredBy", it.triggeredBy); put("roleLabel", it.roleLabel)
                    put("branchName", it.branchName); put("emergencyPhone", it.emergencyPhone)
                    put("alertNote", it.alertNote); put("triggeredAtMs", it.triggeredAtMs)
                }
            }))
            root.put("clientFeedback", JSONArray(feedbackFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("branchId", it.branchId); put("branchName", it.branchName)
                    put("clientName", it.clientName); put("clientRole", it.clientRole); put("category", it.category)
                    put("rating", it.rating); put("message", it.message); put("createdAtMs", it.createdAtMs)
                }
            }))
            root.put("chatMessages", JSONArray(chatFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("branchId", it.branchId); put("branchName", it.branchName)
                    put("senderName", it.senderName); put("senderRole", it.senderRole)
                    put("text", it.text); put("sentAtMs", it.sentAtMs)
                }
            }))
            root.put("complaintTickets", JSONArray(ticketsFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("ticketCode", it.ticketCode); put("branchId", it.branchId)
                    put("branchName", it.branchName); put("category", it.category); put("priority", it.priority)
                    put("subject", it.subject); put("description", it.description); put("raisedBy", it.raisedBy)
                    put("raisedByRole", it.raisedByRole); put("assignedTo", it.assignedTo); put("status", it.status)
                    put("photoPath", it.photoPath); put("steps", JSONArray(it.steps)); put("createdAtMs", it.createdAtMs)
                }
            }))
            root.put("payslips", JSONArray(payslipsFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("slipNumber", it.slipNumber); put("monthKey", it.monthKey)
                    put("employeeId", it.employeeId); put("employeeCode", it.employeeCode); put("employeeName", it.employeeName)
                    put("departmentName", it.departmentName); put("designation", it.designation)
                    put("branchId", it.branchId); put("branchName", it.branchName)
                    put("bankName", it.bankName); put("bankAccount", it.bankAccount); put("bankIfsc", it.bankIfsc)
                    put("panNo", it.panNo); put("uanNo", it.uanNo); put("esicNo", it.esicNo)
                    put("totalMonthDays", it.totalMonthDays); put("payableDays", it.payableDays)
                    put("workedHours", it.workedHours); put("overtimeHours", it.overtimeHours)
                    put("basicPay", it.basicPay); put("hra", it.hra); put("conveyance", it.conveyance)
                    put("specialAllowance", it.specialAllowance); put("overtimePay", it.overtimePay)
                    put("grossEarnings", it.grossEarnings); put("pfEnabled", it.pfEnabled)
                    put("pfEmployee", it.pfEmployee); put("pfEmployer", it.pfEmployer)
                    put("esicEnabled", it.esicEnabled); put("esicEmployee", it.esicEmployee)
                    put("esicEmployer", it.esicEmployer); put("professionalTax", it.professionalTax)
                    put("tds", it.tds); put("advanceDeduction", it.advanceDeduction)
                    put("totalDeductions", it.totalDeductions); put("netPay", it.netPay)
                    put("generatedBy", it.generatedBy); put("generatedAtMs", it.generatedAtMs)
                }
            }))
            root.put("regularizations", JSONArray(regularizationsFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("employeeId", it.employeeId); put("employeeName", it.employeeName)
                    put("departmentName", it.departmentName); put("designation", it.designation)
                    put("branchId", it.branchId); put("branchName", it.branchName)
                    put("shiftId", it.shiftId); put("shiftName", it.shiftName); put("dateKey", it.dateKey)
                    put("requestedInTime", it.requestedInTime); put("requestedOutTime", it.requestedOutTime)
                    put("reason", it.reason); put("reportingManagerName", it.reportingManagerName)
                    put("status", it.status); put("approvedBy", it.approvedBy); put("approverNote", it.approverNote)
                    put("createdAtMs", it.createdAtMs)
                }
            }))
            root.put("leaveRequests", JSONArray(leaveRequestsFlow.value.map {
                JSONObject().apply {
                    put("id", it.id); put("employeeId", it.employeeId); put("employeeName", it.employeeName)
                    put("departmentName", it.departmentName); put("designation", it.designation)
                    put("branchId", it.branchId); put("branchName", it.branchName)
                    put("leaveType", it.leaveType); put("fromDate", it.fromDate); put("toDate", it.toDate)
                    put("totalDays", it.totalDays); put("reason", it.reason); put("reportingManagerName", it.reportingManagerName)
                    put("status", it.status); put("approvedBy", it.approvedBy); put("approverNote", it.approverNote)
                    put("createdAtMs", it.createdAtMs)
                }
            }))
            storeFile.writeText(root.toString(), Charsets.UTF_8)
        }
    }

    private fun loadFromDisk() {
        if (!storeFile.exists()) return
        runCatching {
            val root = JSONObject(storeFile.readText(Charsets.UTF_8))
            root.optJSONObject("settings")?.let { o ->
                settingsFlow.value = OrgSettings(
                    "org",
                    o.optString("orgName", "ShiftGuard ERP"),
                    o.optString("emergencyPhone"),
                    o.optString("emergencyLabel"),
                    o.optString("apkDownloadUrl")
                )
            }
            departmentsFlow.value = root.optJSONArray("departments").mapObjects { o ->
                Department(o.optString("id"), o.optString("name"), o.optString("code"))
            }
            designationsFlow.value = root.optJSONArray("designations").mapObjects { o ->
                Designation(o.optString("id"), o.optString("name"), o.optString("departmentName"))
            }
            branchesFlow.value = root.optJSONArray("branches").mapObjects { o ->
                Branch(
                    o.optString("id"), o.optString("name"), o.optString("code"), o.optString("address"),
                    o.optString("city"), o.optString("supervisorName"), o.optString("supervisorPhone"),
                    o.optDouble("latitude", 0.0), o.optDouble("longitude", 0.0), o.optLong("radiusMeters", 100L)
                )
            }
            rolesFlow.value = root.optJSONArray("roles").mapObjects { o ->
                AccessRole(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    email = o.optString("email"),
                    phone = o.optString("phone"),
                    role = o.optString("role"),
                    permission = o.optString("permission"),
                    assignedBranchId = o.optString("assignedBranchId"),
                    assignedBranchName = o.optString("assignedBranchName"),
                    loginId = o.optString("loginId"),
                    loginPasswordHash = o.optString("loginPasswordHash"),
                    activeSessionKey = o.optString("activeSessionKey"),
                    loginEnabled = o.optBoolean("loginEnabled", true),
                    passwordUpdatedAtMs = o.optLong("passwordUpdatedAtMs", 0L)
                )
            }
            employeesFlow.value = root.optJSONArray("employees").mapObjects { o ->
                Employee(
                    id = o.optString("id"),
                    employeeCode = o.optString("employeeCode"),
                    fullName = o.optString("fullName"),
                    departmentName = o.optString("departmentName"),
                    designation = o.optString("designation"),
                    phone = o.optString("phone"),
                    email = o.optString("email"),
                    branchId = o.optString("branchId"),
                    branchName = o.optString("branchName"),
                    shiftId = o.optString("shiftId"),
                    shiftName = o.optString("shiftName"),
                    active = o.optBoolean("active", true),
                    loginPasswordHash = o.optString("loginPasswordHash"),
                    activeSessionKey = o.optString("activeSessionKey"),
                    loginEnabled = o.optBoolean("loginEnabled", true),
                    passwordUpdatedAtMs = o.optLong("passwordUpdatedAtMs", 0L)
                )
            }
            shiftsFlow.value = root.optJSONArray("shifts").mapObjects { o ->
                WorkShift(
                    o.optString("id"), o.optString("name"), o.optString("startTime"), o.optString("endTime"),
                    o.optDouble("dutyHours", 8.0), o.optLong("graceMinutes", 15L), o.optBoolean("nightShift", false)
                )
            }
            attendanceFlow.value = root.optJSONArray("attendance").mapObjects { o ->
                AttendanceLog(
                    id = o.optString("id"), employeeId = o.optString("employeeId"), employeeName = o.optString("employeeName"),
                    departmentName = o.optString("departmentName"), designation = o.optString("designation"),
                    branchId = o.optString("branchId"), branchName = o.optString("branchName"),
                    shiftId = o.optString("shiftId"), shiftName = o.optString("shiftName"),
                    dateKey = o.optString("dateKey"), punchInMs = o.optLong("punchInMs"),
                    punchOutMs = o.optLong("punchOutMs"), durationMinutes = o.optLong("durationMinutes"),
                    status = o.optString("status"), notes = o.optString("notes"),
                    punchInLat = o.optDouble("punchInLat", 0.0), punchInLng = o.optDouble("punchInLng", 0.0),
                    punchInDistanceMeters = o.optLong("punchInDistanceMeters", -1L),
                    punchInGeofenceOk = o.optBoolean("punchInGeofenceOk", true),
                    punchInSelfiePath = o.optString("punchInSelfiePath"),
                    punchOutLat = o.optDouble("punchOutLat", 0.0), punchOutLng = o.optDouble("punchOutLng", 0.0),
                    punchOutDistanceMeters = o.optLong("punchOutDistanceMeters", -1L),
                    punchOutGeofenceOk = o.optBoolean("punchOutGeofenceOk", true),
                    punchOutSelfiePath = o.optString("punchOutSelfiePath")
                )
            }
            patrolAreasFlow.value = root.optJSONArray("patrolAreas").mapObjects { o ->
                PatrolArea(o.optString("id"), o.optString("name"), o.optString("code"), o.optString("branchId"), o.optString("branchName"), o.optString("description"), o.optLong("expectedRounds", 4L))
            }
            patrolLogsFlow.value = root.optJSONArray("patrolLogs").mapObjects { o ->
                PatrolLog(o.optString("id"), o.optString("areaId"), o.optString("areaName"), o.optString("branchId"), o.optString("branchName"), o.optString("guardName"), o.optString("shiftName"), o.optString("dateKey"), o.optLong("checkInMs"), o.optString("status"), o.optString("remarks"), o.optString("photoPath"))
            }
            visitChecklistsFlow.value = root.optJSONArray("visitChecklists").mapObjects { o ->
                VisitChecklistItem(o.optString("id"), o.optString("branchId"), o.optString("branchName"), o.optString("title"), o.optBoolean("required", true))
            }
            siteVisitsFlow.value = root.optJSONArray("siteVisits").mapObjects { o ->
                val crArr = o.optJSONArray("checklistResults")
                val cr = if (crArr != null) (0 until crArr.length()).map { crArr.optString(it) } else emptyList()
                SiteVisit(
                    id = o.optString("id"), branchId = o.optString("branchId"), branchName = o.optString("branchName"),
                    visitorName = o.optString("visitorName"), purpose = o.optString("purpose"), dateKey = o.optString("dateKey"),
                    startTimeMs = o.optLong("startTimeMs"), endTimeMs = o.optLong("endTimeMs"),
                    startOdometerKm = o.optDouble("startOdometerKm", 0.0), endOdometerKm = o.optDouble("endOdometerKm", 0.0),
                    distanceKm = o.optDouble("distanceKm", 0.0),
                    startPhotoPath = o.optString("startPhotoPath"), endPhotoPath = o.optString("endPhotoPath"),
                    startLat = o.optDouble("startLat", 0.0), startLng = o.optDouble("startLng", 0.0),
                    endLat = o.optDouble("endLat", 0.0), endLng = o.optDouble("endLng", 0.0),
                    checklistResults = cr, remarks = o.optString("remarks"),
                    visitStatus = o.optString("visitStatus", VisitStatus.IN_PROGRESS.name),
                    approvalStatus = o.optString("approvalStatus", ApprovalStatus.PENDING.name),
                    approvalNote = o.optString("approvalNote"), approvedBy = o.optString("approvedBy")
                )
            }
            tankersFlow.value = root.optJSONArray("tankers").mapObjects { o ->
                TankerLog(o.optString("id"), o.optString("vehicleNo"), o.optString("vendorName"), o.optLong("capacityLiters"), o.optString("branchId"), o.optString("branchName"), o.optString("dateKey"), o.optLong("timeInMs"), o.optLong("timeOutMs"), o.optString("driverName"), o.optLong("tripNumber", 1L), o.optString("remarks"), o.optString("photoPath"))
            }
            waterLogsFlow.value = root.optJSONArray("waterLogs").mapObjects { o ->
                WaterMotorLog(o.optString("id"), o.optString("branchId"), o.optString("branchName"), o.optString("dateKey"), o.optString("checkTimeLabel"), o.optLong("levelPercent"), o.optString("levelStatus"), o.optLong("motorStartMs"), o.optLong("motorEndMs"), o.optLong("motorRuntimeMinutes"), o.optString("assistantName"), o.optString("remarks"))
            }
            waterSchedulesFlow.value = root.optJSONArray("waterSchedules").mapObjects { o ->
                WaterSchedule(o.optString("id"), o.optString("branchId"), o.optString("branchName"), o.optString("label"), o.optString("startTime"), o.optString("endTime"), o.optBoolean("enabled", true))
            }
            gatePassesFlow.value = root.optJSONArray("gatePasses").mapObjects { o ->
                GatePass(o.optString("id"), o.optString("passCode"), o.optString("passType"), o.optString("visitorName"), o.optString("visitorPhone"), o.optString("company"), o.optString("purpose"), o.optString("vehicleNo"), o.optString("hostName"), o.optString("hostPhone"), o.optString("branchId"), o.optString("branchName"), o.optString("dateKey"), o.optLong("timeInMs"), o.optLong("timeOutMs"), o.optString("approvalStatus"), o.optString("approvalNote"), o.optString("photoPath"))
            }
            vehiclesFlow.value = root.optJSONArray("vehicles").mapObjects { o ->
                RegisteredVehicle(o.optString("id"), o.optString("plateNumber"), o.optString("normalizedPlate"), o.optString("ownerName"), o.optString("vehicleType"), o.optString("branchId"), o.optString("branchName"), o.optBoolean("authorized", true), o.optString("remarks"))
            }
            onboardingFlow.value = root.optJSONArray("onboarding").mapObjects { o ->
                val famArr = o.optJSONArray("familyMembers")
                val fam = if (famArr != null) (0 until famArr.length()).map { famArr.optString(it) } else emptyList()
                OnboardingRecord(
                    id = o.optString("id"), employeeCode = o.optString("employeeCode"), fullName = o.optString("fullName"),
                    phone = o.optString("phone"), email = o.optString("email"),
                    departmentName = o.optString("departmentName"), designation = o.optString("designation"),
                    branchId = o.optString("branchId"), branchName = o.optString("branchName"),
                    bloodGroup = o.optString("bloodGroup"), dob = o.optString("dob"),
                    prevCompany = o.optString("prevCompany"), prevRole = o.optString("prevRole"),
                    prevExperience = o.optString("prevExperience"), leavingReason = o.optString("leavingReason"),
                    aadhaarNo = o.optString("aadhaarNo"), panNo = o.optString("panNo"),
                    uanNo = o.optString("uanNo"), esicNo = o.optString("esicNo"),
                    familyMembers = fam,
                    rel1Name = o.optString("rel1Name"), rel1Phone = o.optString("rel1Phone"), rel1Address = o.optString("rel1Address"),
                    rel2Name = o.optString("rel2Name"), rel2Phone = o.optString("rel2Phone"), rel2Address = o.optString("rel2Address"),
                    bankHolder = o.optString("bankHolder"), bankAccount = o.optString("bankAccount"),
                    bankIfsc = o.optString("bankIfsc"), bankName = o.optString("bankName"),
                    aadhaarPhotoPath = o.optString("aadhaarPhotoPath"), panPhotoPath = o.optString("panPhotoPath"),
                    educationPhotoPath = o.optString("educationPhotoPath"), policePhotoPath = o.optString("policePhotoPath"),
                    bankPhotoPath = o.optString("bankPhotoPath"), profilePhotoPath = o.optString("profilePhotoPath"),
                    empSigPath = o.optString("empSigPath"), officerSigPath = o.optString("officerSigPath"),
                    status = o.optString("status"), approvedBy = o.optString("approvedBy"), remarks = o.optString("remarks")
                )
            }
            panicAlertsFlow.value = root.optJSONArray("panicAlerts").mapObjects { o ->
                PanicAlert(o.optString("id"), o.optString("triggeredBy"), o.optString("roleLabel"), o.optString("branchName"), o.optString("emergencyPhone"), o.optString("alertNote"), o.optLong("triggeredAtMs"))
            }
            feedbackFlow.value = root.optJSONArray("clientFeedback").mapObjects { o ->
                ClientFeedback(
                    o.optString("id"), o.optString("branchId"), o.optString("branchName"),
                    o.optString("clientName"), o.optString("clientRole"), o.optString("category"),
                    o.optLong("rating", 5L), o.optString("message"), o.optLong("createdAtMs")
                )
            }
            chatFlow.value = root.optJSONArray("chatMessages").mapObjects { o ->
                ChatMessage(
                    o.optString("id"), o.optString("branchId"), o.optString("branchName"),
                    o.optString("senderName"), o.optString("senderRole"),
                    o.optString("text"), o.optLong("sentAtMs")
                )
            }
            ticketsFlow.value = root.optJSONArray("complaintTickets").mapObjects { o ->
                val stArr = o.optJSONArray("steps")
                val steps = if (stArr != null) (0 until stArr.length()).map { stArr.optString(it) } else emptyList()
                ComplaintTicket(
                    id = o.optString("id"), ticketCode = o.optString("ticketCode"),
                    branchId = o.optString("branchId"), branchName = o.optString("branchName"),
                    category = o.optString("category"), priority = o.optString("priority"),
                    subject = o.optString("subject"), description = o.optString("description"),
                    raisedBy = o.optString("raisedBy"), raisedByRole = o.optString("raisedByRole"),
                    assignedTo = o.optString("assignedTo"), status = o.optString("status"),
                    photoPath = o.optString("photoPath"), steps = steps, createdAtMs = o.optLong("createdAtMs")
                )
            }
            payslipsFlow.value = root.optJSONArray("payslips").mapObjects { o ->
                PayslipRecord(
                    id = o.optString("id"), slipNumber = o.optString("slipNumber"), monthKey = o.optString("monthKey"),
                    employeeId = o.optString("employeeId"), employeeCode = o.optString("employeeCode"),
                    employeeName = o.optString("employeeName"), departmentName = o.optString("departmentName"),
                    designation = o.optString("designation"), branchId = o.optString("branchId"), branchName = o.optString("branchName"),
                    bankName = o.optString("bankName"), bankAccount = o.optString("bankAccount"), bankIfsc = o.optString("bankIfsc"),
                    panNo = o.optString("panNo"), uanNo = o.optString("uanNo"), esicNo = o.optString("esicNo"),
                    totalMonthDays = o.optLong("totalMonthDays", 30L), payableDays = o.optDouble("payableDays", 30.0),
                    workedHours = o.optDouble("workedHours", 0.0), overtimeHours = o.optDouble("overtimeHours", 0.0),
                    basicPay = o.optDouble("basicPay", 0.0), hra = o.optDouble("hra", 0.0),
                    conveyance = o.optDouble("conveyance", 0.0), specialAllowance = o.optDouble("specialAllowance", 0.0),
                    overtimePay = o.optDouble("overtimePay", 0.0), grossEarnings = o.optDouble("grossEarnings", 0.0),
                    pfEnabled = o.optBoolean("pfEnabled", true), pfEmployee = o.optDouble("pfEmployee", 0.0), pfEmployer = o.optDouble("pfEmployer", 0.0),
                    esicEnabled = o.optBoolean("esicEnabled", true), esicEmployee = o.optDouble("esicEmployee", 0.0), esicEmployer = o.optDouble("esicEmployer", 0.0),
                    professionalTax = o.optDouble("professionalTax", 0.0), tds = o.optDouble("tds", 0.0),
                    advanceDeduction = o.optDouble("advanceDeduction", 0.0), totalDeductions = o.optDouble("totalDeductions", 0.0),
                    netPay = o.optDouble("netPay", 0.0), generatedBy = o.optString("generatedBy"), generatedAtMs = o.optLong("generatedAtMs")
                )
            }
            regularizationsFlow.value = root.optJSONArray("regularizations").mapObjects { o ->
                AttendanceRegularization(
                    id = o.optString("id"), employeeId = o.optString("employeeId"), employeeName = o.optString("employeeName"),
                    departmentName = o.optString("departmentName"), designation = o.optString("designation"),
                    branchId = o.optString("branchId"), branchName = o.optString("branchName"),
                    shiftId = o.optString("shiftId"), shiftName = o.optString("shiftName", "General Shift"),
                    dateKey = o.optString("dateKey"), requestedInTime = o.optString("requestedInTime", "09:00"),
                    requestedOutTime = o.optString("requestedOutTime", "18:00"), reason = o.optString("reason"),
                    reportingManagerName = o.optString("reportingManagerName"),
                    status = o.optString("status", ApprovalStatus.PENDING.name),
                    approvedBy = o.optString("approvedBy"), approverNote = o.optString("approverNote"),
                    createdAtMs = o.optLong("createdAtMs")
                )
            }
            leaveRequestsFlow.value = root.optJSONArray("leaveRequests").mapObjects { o ->
                LeaveRequest(
                    id = o.optString("id"), employeeId = o.optString("employeeId"), employeeName = o.optString("employeeName"),
                    departmentName = o.optString("departmentName"), designation = o.optString("designation"),
                    branchId = o.optString("branchId"), branchName = o.optString("branchName"),
                    leaveType = o.optString("leaveType", "Casual Leave"), fromDate = o.optString("fromDate"),
                    toDate = o.optString("toDate"), totalDays = o.optLong("totalDays", 1L),
                    reason = o.optString("reason"), reportingManagerName = o.optString("reportingManagerName"),
                    status = o.optString("status", ApprovalStatus.PENDING.name),
                    approvedBy = o.optString("approvedBy"), approverNote = o.optString("approverNote"),
                    createdAtMs = o.optLong("createdAtMs")
                )
            }
        }
    }

    private inline fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optJSONObject(it)?.let(transform) }
    }
}
