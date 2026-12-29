package com.example.data

import kotlinx.coroutines.flow.Flow

interface ErpDataSource {
    fun observeOrgSettings(): Flow<OrgSettings?>
    fun observeDepartments(): Flow<List<Department>>
    fun observeDesignations(): Flow<List<Designation>>
    fun observeBranches(): Flow<List<Branch>>
    fun observeAccessRoles(): Flow<List<AccessRole>>
    fun observeEmployees(): Flow<List<Employee>>
    fun observeShifts(): Flow<List<WorkShift>>
    fun observeAttendance(): Flow<List<AttendanceLog>>
    fun observePatrolAreas(): Flow<List<PatrolArea>>
    fun observePatrolLogs(): Flow<List<PatrolLog>>
    fun observeVisitChecklists(): Flow<List<VisitChecklistItem>>
    fun observeSiteVisits(): Flow<List<SiteVisit>>
    fun observeTankers(): Flow<List<TankerLog>>
    fun observeWaterLogs(): Flow<List<WaterMotorLog>>
    fun observeWaterSchedules(): Flow<List<WaterSchedule>>
    fun observeGatePasses(): Flow<List<GatePass>>
    fun observeVehicles(): Flow<List<RegisteredVehicle>>
    fun observeOnboarding(): Flow<List<OnboardingRecord>>
    fun observePanicAlerts(): Flow<List<PanicAlert>>
    fun observeClientFeedback(): Flow<List<ClientFeedback>>
    fun observeChatMessages(): Flow<List<ChatMessage>>
    fun observeComplaintTickets(): Flow<List<ComplaintTicket>>
    fun observePayslips(): Flow<List<PayslipRecord>>
    fun observeRegularizations(): Flow<List<AttendanceRegularization>>
    fun observeLeaveRequests(): Flow<List<LeaveRequest>>
    fun observeDeviceSessions(): Flow<List<EmployeeDeviceSession>>

    suspend fun saveOrgSettings(orgName: String, emergencyPhone: String, emergencyLabel: String, apkDownloadUrl: String = ""): Result<Unit>
    suspend fun addDepartment(d: Department): Result<Unit>
    suspend fun deleteDepartment(id: String): Result<Unit>
    suspend fun addDesignation(d: Designation): Result<Unit>
    suspend fun deleteDesignation(id: String): Result<Unit>
    suspend fun addBranch(b: Branch): Result<Unit>
    suspend fun deleteBranch(id: String): Result<Unit>
    suspend fun addAccessRole(r: AccessRole, rawPassword: String? = null): Result<Unit>
    suspend fun updateAccessRolePermission(id: String, permission: AccessPermission): Result<Unit>
    suspend fun updateAccessRoleCredentials(
        id: String,
        loginId: String,
        phone: String,
        passwordHash: String?,
        loginEnabled: Boolean,
        rawPassword: String? = null
    ): Result<Unit>
    suspend fun deleteAccessRole(id: String): Result<Unit>
    suspend fun addEmployee(e: Employee, rawPassword: String? = null): Result<Unit>
    suspend fun updateEmployeeCredentials(
        id: String,
        employeeCode: String,
        phone: String,
        passwordHash: String?,
        loginEnabled: Boolean,
        rawPassword: String? = null
    ): Result<Unit>
    suspend fun deleteEmployee(id: String): Result<Unit>
    suspend fun addShift(s: WorkShift): Result<Unit>
    suspend fun deleteShift(id: String): Result<Unit>
    suspend fun punchIn(
        employeeId: String,
        employeeName: String,
        departmentName: String = "",
        designation: String = "",
        branchId: String,
        branchName: String,
        shiftId: String,
        shiftName: String,
        notes: String = "",
        status: AttendanceStatus = AttendanceStatus.ON_DUTY,
        lat: Double = 0.0,
        lng: Double = 0.0,
        distanceMeters: Long = -1L,
        geofenceOk: Boolean = true,
        selfiePath: String = ""
    ): Result<Unit>
    suspend fun punchOut(
        log: AttendanceLog,
        notes: String = log.notes,
        lat: Double = 0.0,
        lng: Double = 0.0,
        distanceMeters: Long = -1L,
        geofenceOk: Boolean = true,
        selfiePath: String = "",
        shiftDutyHours: Double = 8.0
    ): Result<Unit>
    suspend fun deleteAttendance(id: String): Result<Unit>
    suspend fun addPatrolArea(a: PatrolArea): Result<Unit>
    suspend fun deletePatrolArea(id: String): Result<Unit>
    suspend fun logPatrolCheckIn(p: PatrolLog): Result<Unit>
    suspend fun deletePatrolLog(id: String): Result<Unit>
    suspend fun addVisitChecklistItem(item: VisitChecklistItem): Result<Unit>
    suspend fun deleteVisitChecklistItem(id: String): Result<Unit>
    suspend fun startSiteVisit(v: SiteVisit): Result<Unit>
    suspend fun completeSiteVisit(
        visit: SiteVisit,
        endOdometerKm: Double,
        endPhotoPath: String,
        endLat: Double,
        endLng: Double,
        checklistResults: List<String>,
        remarks: String
    ): Result<Unit>
    suspend fun updateSiteVisitApproval(
        id: String,
        status: ApprovalStatus,
        approvedBy: String,
        note: String = ""
    ): Result<Unit>
    suspend fun deleteSiteVisit(id: String): Result<Unit>
    suspend fun addTankerLog(t: TankerLog): Result<Unit>
    suspend fun markTankerTimeOut(id: String): Result<Unit>
    suspend fun deleteTanker(id: String): Result<Unit>
    suspend fun addWaterMotorLog(w: WaterMotorLog): Result<Unit>
    suspend fun stopMotor(log: WaterMotorLog): Result<Unit>
    suspend fun deleteWaterLog(id: String): Result<Unit>
    suspend fun addWaterSchedule(s: WaterSchedule): Result<Unit>
    suspend fun toggleWaterSchedule(id: String, enabled: Boolean): Result<Unit>
    suspend fun deleteWaterSchedule(id: String): Result<Unit>
    suspend fun createGatePass(g: GatePass): Result<Unit>
    suspend fun updateGatePassStatus(id: String, status: ApprovalStatus, note: String = ""): Result<Unit>
    suspend fun checkOutGatePass(id: String): Result<Unit>
    suspend fun deleteGatePass(id: String): Result<Unit>
    suspend fun addVehicle(v: RegisteredVehicle): Result<Unit>
    suspend fun deleteVehicle(id: String): Result<Unit>
    suspend fun saveOnboarding(r: OnboardingRecord): Result<Unit>
    suspend fun updateOnboardingStatus(
        record: OnboardingRecord,
        newStatus: OnboardingStatus,
        approvedBy: String,
        remarks: String
    ): Result<Unit>
    suspend fun deleteOnboarding(id: String): Result<Unit>
    suspend fun logPanicAlert(
        triggeredBy: String,
        roleLabel: String,
        branchName: String,
        emergencyPhone: String,
        note: String = ""
    ): Result<Unit>
    suspend fun addClientFeedback(f: ClientFeedback): Result<Unit>
    suspend fun deleteClientFeedback(id: String): Result<Unit>
    suspend fun sendChatMessage(m: ChatMessage): Result<Unit>
    suspend fun deleteChatMessage(id: String): Result<Unit>
    suspend fun createComplaintTicket(t: ComplaintTicket): Result<Unit>
    suspend fun addTicketReply(
        ticket: ComplaintTicket,
        newStatus: TicketStatus,
        authorName: String,
        authorRole: String,
        replyText: String,
        assignedTo: String = ticket.assignedTo
    ): Result<Unit>
    suspend fun deleteComplaintTicket(id: String): Result<Unit>
    suspend fun savePayslip(p: PayslipRecord): Result<Unit>
    suspend fun savePayslipsBatch(list: List<PayslipRecord>): Result<Unit>
    suspend fun deletePayslip(id: String): Result<Unit>
    suspend fun submitRegularization(r: AttendanceRegularization): Result<Unit>
    suspend fun updateRegularizationStatus(
        reg: AttendanceRegularization,
        status: ApprovalStatus,
        approvedBy: String,
        note: String = ""
    ): Result<Unit>
    suspend fun deleteRegularization(id: String): Result<Unit>
    suspend fun submitLeaveRequest(l: LeaveRequest): Result<Unit>
    suspend fun updateLeaveStatus(
        id: String,
        status: ApprovalStatus,
        approvedBy: String,
        note: String = ""
    ): Result<Unit>
    suspend fun deleteLeaveRequest(id: String): Result<Unit>
    suspend fun reportDevicePresence(
        entityId: String,
        loginId: String,
        displayName: String,
        role: String,
        branchId: String,
        branchName: String,
        deviceModel: String,
        onDuty: Boolean,
        lastAction: String,
        sessionActive: Boolean = true
    ): Result<Unit>
    suspend fun deleteDeviceSession(id: String): Result<Unit>
    suspend fun syncLoginDirectory(
        orgName: String,
        apkDownloadUrl: String,
        employees: List<Employee>,
        roles: List<AccessRole>
    ): Result<Unit>
    suspend fun seedStarterSetup(): Result<Unit>
}
