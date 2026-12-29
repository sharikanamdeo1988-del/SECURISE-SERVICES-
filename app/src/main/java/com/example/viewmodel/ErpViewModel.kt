package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessPermission
import com.example.data.AccessRole
import com.example.data.ActiveSessionRole
import com.example.data.AppMode
import com.example.data.AttendanceLog
import com.example.data.AttendanceRegularization
import com.example.data.AttendanceStatus
import com.example.data.Branch
import com.example.data.ChatMessage
import com.example.data.ClientFeedback
import com.example.data.ComplaintTicket
import com.example.data.Department
import com.example.data.Designation
import com.example.data.Employee
import com.example.data.EmployeeDeviceSession
import com.example.data.ErpDataSource
import com.example.data.GatePass
import com.example.data.LeaveRequest
import com.example.data.OnboardingRecord
import com.example.data.OnboardingStatus
import com.example.data.OrgSettings
import com.example.data.PanicAlert
import com.example.data.PatrolArea
import com.example.data.PatrolLog
import com.example.data.PayslipRecord
import com.example.data.RegisteredVehicle
import com.example.data.SiteVisit
import com.example.data.TankerLog
import com.example.data.TicketStatus
import com.example.data.UserRole
import com.example.data.VisitChecklistItem
import com.example.data.WaterMotorLog
import com.example.data.WaterSchedule
import com.example.data.WorkShift
import com.example.data.ApprovalStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ErpViewModel(private val repo: ErpDataSource) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _appMode = MutableStateFlow(AppMode.ADMIN)
    val appMode: StateFlow<AppMode> = _appMode.asStateFlow()

    private val _activeRole = MutableStateFlow(ActiveSessionRole())
    val activeRole: StateFlow<ActiveSessionRole> = _activeRole.asStateFlow()

    private val _selectedBranchId = MutableStateFlow("")
    val selectedBranchId: StateFlow<String> = _selectedBranchId.asStateFlow()

    private val _isSeeding = MutableStateFlow(false)
    val isSeeding: StateFlow<Boolean> = _isSeeding.asStateFlow()

    private fun <T> Flow<T>.safeState(initial: T): StateFlow<T> = this
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            _message.value = fsError?.message ?: error.message ?: "Sync error occurred"
            emit(initial)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    val orgSettings: StateFlow<OrgSettings?> = repo.observeOrgSettings().safeState(null)
    val departments: StateFlow<List<Department>> = repo.observeDepartments().safeState(emptyList())
    val designations: StateFlow<List<Designation>> = repo.observeDesignations().safeState(emptyList())
    val branches: StateFlow<List<Branch>> = repo.observeBranches().safeState(emptyList())
    val accessRoles: StateFlow<List<AccessRole>> = repo.observeAccessRoles().safeState(emptyList())
    val employees: StateFlow<List<Employee>> = repo.observeEmployees().safeState(emptyList())
    val shifts: StateFlow<List<WorkShift>> = repo.observeShifts().safeState(emptyList())
    val attendance: StateFlow<List<AttendanceLog>> = repo.observeAttendance().safeState(emptyList())
    val patrolAreas: StateFlow<List<PatrolArea>> = repo.observePatrolAreas().safeState(emptyList())
    val patrolLogs: StateFlow<List<PatrolLog>> = repo.observePatrolLogs().safeState(emptyList())
    val visitChecklists: StateFlow<List<VisitChecklistItem>> = repo.observeVisitChecklists().safeState(emptyList())
    val siteVisits: StateFlow<List<SiteVisit>> = repo.observeSiteVisits().safeState(emptyList())
    val tankers: StateFlow<List<TankerLog>> = repo.observeTankers().safeState(emptyList())
    val waterLogs: StateFlow<List<WaterMotorLog>> = repo.observeWaterLogs().safeState(emptyList())
    val waterSchedules: StateFlow<List<WaterSchedule>> = repo.observeWaterSchedules().safeState(emptyList())
    val gatePasses: StateFlow<List<GatePass>> = repo.observeGatePasses().safeState(emptyList())
    val vehicles: StateFlow<List<RegisteredVehicle>> = repo.observeVehicles().safeState(emptyList())
    val onboardingRecords: StateFlow<List<OnboardingRecord>> = repo.observeOnboarding().safeState(emptyList())
    val panicAlerts: StateFlow<List<PanicAlert>> = repo.observePanicAlerts().safeState(emptyList())
    val clientFeedback: StateFlow<List<ClientFeedback>> = repo.observeClientFeedback().safeState(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = repo.observeChatMessages().safeState(emptyList())
    val complaintTickets: StateFlow<List<ComplaintTicket>> = repo.observeComplaintTickets().safeState(emptyList())
    val payslips: StateFlow<List<PayslipRecord>> = repo.observePayslips().safeState(emptyList())
    val regularizations: StateFlow<List<AttendanceRegularization>> = repo.observeRegularizations().safeState(emptyList())
    val leaveRequests: StateFlow<List<LeaveRequest>> = repo.observeLeaveRequests().safeState(emptyList())
    val deviceSessions: StateFlow<List<EmployeeDeviceSession>> = repo.observeDeviceSessions().safeState(emptyList())

    fun clearMessage() { _message.value = null }
    fun showMessage(text: String) { _message.value = text }

    fun setAppMode(mode: AppMode) { _appMode.value = mode }

    fun setActiveRole(role: ActiveSessionRole) {
        _activeRole.value = role
        if (role.isBranchRestricted) {
            _selectedBranchId.value = role.assignedBranchId
        }
        _message.value = "Switched to ${role.label} (${role.permission.label})"
    }

    fun selectBranchFilter(branchId: String) {
        if (_activeRole.value.isBranchRestricted) return
        _selectedBranchId.value = branchId
    }

    fun effectiveBranchId(): String =
        if (_activeRole.value.isBranchRestricted) _activeRole.value.assignedBranchId else _selectedBranchId.value

    fun effectiveBranchName(): String {
        val bid = effectiveBranchId()
        if (bid.isBlank()) return "All Branches"
        return branches.value.firstOrNull { it.id == bid }?.name ?: _activeRole.value.assignedBranchName.ifBlank { "Selected Branch" }
    }

    private fun runMutation(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            val res = block()
            res.onSuccess { _message.value = successMsg }
                .onFailure { _message.value = it.message ?: "Operation failed" }
        }
    }

    fun seedStarterSetup() {
        if (_isSeeding.value) return
        viewModelScope.launch {
            _isSeeding.value = true
            val res = repo.seedStarterSetup()
            _isSeeding.value = false
            res.onSuccess { _message.value = "Starter branches, shifts, checkpoints & schedules created." }
                .onFailure { _message.value = it.message ?: "Unable to load starter setup." }
        }
    }

    fun saveOrgSettings(orgName: String, emergencyPhone: String, emergencyLabel: String, apkDownloadUrl: String = orgSettings.value?.apkDownloadUrl.orEmpty()) =
        runMutation("Organization, SOS & APK link updated.") {
            repo.saveOrgSettings(orgName, emergencyPhone, emergencyLabel, apkDownloadUrl)
        }

    fun saveApkDownloadUrl(apkDownloadUrl: String) {
        val current = orgSettings.value
        val orgName = current?.orgName?.ifBlank { "ShiftGuard ERP" } ?: "ShiftGuard ERP"
        val phone = current?.emergencyPhone?.ifBlank { "112" } ?: "112"
        val label = current?.emergencyLabel?.ifBlank { "Control Room Helpline" } ?: "Control Room Helpline"
        runMutation("APK download link saved.") {
            repo.saveOrgSettings(orgName, phone, label, apkDownloadUrl)
        }
    }

    fun syncLoginDirectoryToCloud(manual: Boolean = false) {
        val current = orgSettings.value
        val orgName = current?.orgName?.ifBlank { "ShiftGuard ERP" } ?: "ShiftGuard ERP"
        val apkUrl = current?.apkDownloadUrl.orEmpty()
        val empCount = employees.value.count { it.employeeCode.isNotBlank() && it.loginPasswordHash.startsWith("pbkdf2$") }
        val roleCount = accessRoles.value.count { it.loginId.isNotBlank() && it.loginPasswordHash.startsWith("pbkdf2$") }
        viewModelScope.launch {
            repo.syncLoginDirectory(orgName, apkUrl, employees.value, accessRoles.value)
                .onSuccess {
                    if (manual) {
                        _message.value = "Synced ${empCount + roleCount} login(s) to Cloud for employee phones."
                    }
                }
                .onFailure { err ->
                    _message.value = err.message ?: "Cloud login sync failed. Check internet and try again."
                }
        }
    }

    fun addDepartment(d: Department) = runMutation("Department added.") { repo.addDepartment(d) }
    fun deleteDepartment(id: String) = runMutation("Department removed.") { repo.deleteDepartment(id) }

    fun addDesignation(d: Designation) = runMutation("Designation added.") { repo.addDesignation(d) }
    fun deleteDesignation(id: String) = runMutation("Designation removed.") { repo.deleteDesignation(id) }

    fun addBranch(b: Branch) = runMutation("Branch added.") { repo.addBranch(b) }
    fun deleteBranch(id: String) = runMutation("Branch removed.") { repo.deleteBranch(id) }

    fun addAccessRole(r: AccessRole, rawPassword: String? = null) =
        runMutation("Access role & login credentials saved.") { repo.addAccessRole(r, rawPassword) }
    fun updateAccessRolePermission(id: String, perm: AccessPermission) =
        runMutation("Permission updated to ${perm.label}.") { repo.updateAccessRolePermission(id, perm) }
    fun updateAccessRoleCredentials(
        id: String,
        loginId: String,
        phone: String,
        passwordHash: String?,
        loginEnabled: Boolean,
        rawPassword: String? = null
    ) = runMutation("Admin login credentials updated.") {
        repo.updateAccessRoleCredentials(id, loginId, phone, passwordHash, loginEnabled, rawPassword)
    }
    fun deleteAccessRole(id: String) = runMutation("Access role removed.") { repo.deleteAccessRole(id) }

    fun addEmployee(e: Employee, rawPassword: String? = null) =
        runMutation("Employee & login credentials saved.") { repo.addEmployee(e, rawPassword) }
    fun updateEmployeeCredentials(
        id: String,
        employeeCode: String,
        phone: String,
        passwordHash: String?,
        loginEnabled: Boolean,
        rawPassword: String? = null
    ) = runMutation("Employee login credentials updated.") {
        repo.updateEmployeeCredentials(id, employeeCode, phone, passwordHash, loginEnabled, rawPassword)
    }
    fun deleteEmployee(id: String) = runMutation("Employee removed.") { repo.deleteEmployee(id) }

    fun reportDevicePresence(session: EmployeeDeviceSession) {
        viewModelScope.launch {
            repo.reportDevicePresence(
                entityId = session.entityId.ifBlank { session.id },
                loginId = session.loginId,
                displayName = session.displayName,
                role = session.role,
                branchId = session.branchId,
                branchName = session.branchName,
                deviceModel = session.deviceModel,
                onDuty = session.onDuty,
                lastAction = session.lastAction,
                sessionActive = session.sessionActive
            )
        }
    }

    fun deleteDeviceSession(id: String) =
        runMutation("Device session removed.") { repo.deleteDeviceSession(id) }

    fun addShift(s: WorkShift) = runMutation("Shift saved.") { repo.addShift(s) }
    fun deleteShift(id: String) = runMutation("Shift removed.") { repo.deleteShift(id) }

    fun punchIn(
        employeeId: String,
        employeeName: String,
        departmentName: String = "",
        designation: String = "",
        branchId: String,
        branchName: String,
        shiftId: String,
        shiftName: String,
        notes: String,
        status: AttendanceStatus = AttendanceStatus.ON_DUTY,
        lat: Double = 0.0,
        lng: Double = 0.0,
        distanceMeters: Long = -1L,
        geofenceOk: Boolean = true,
        selfiePath: String = ""
    ) = runMutation(
        if (geofenceOk) "Punched in: $employeeName" else "Punched in (outside radius): $employeeName"
    ) {
        repo.punchIn(
            employeeId, employeeName, departmentName, designation,
            branchId, branchName, shiftId, shiftName, notes, status,
            lat, lng, distanceMeters, geofenceOk, selfiePath
        )
    }

    fun punchOut(
        log: AttendanceLog,
        notes: String = log.notes,
        lat: Double = 0.0,
        lng: Double = 0.0,
        distanceMeters: Long = -1L,
        geofenceOk: Boolean = true,
        selfiePath: String = ""
    ) = runMutation("Punched out & duty evaluated: ${log.employeeName}") {
        val dutyHrs = shifts.value.firstOrNull {
            (log.shiftId.isNotBlank() && it.id == log.shiftId) ||
                it.name.equals(log.shiftName, ignoreCase = true)
        }?.dutyHours ?: 8.0
        repo.punchOut(log, notes, lat, lng, distanceMeters, geofenceOk, selfiePath, dutyHrs)
    }

    fun deleteAttendance(id: String) = runMutation("Attendance record deleted.") { repo.deleteAttendance(id) }

    fun addPatrolArea(a: PatrolArea) = runMutation("Patrol area added.") { repo.addPatrolArea(a) }
    fun deletePatrolArea(id: String) = runMutation("Patrol area removed.") { repo.deletePatrolArea(id) }

    fun logPatrolCheckIn(p: PatrolLog) = runMutation("Patrol check-in logged for ${p.areaName}.") { repo.logPatrolCheckIn(p) }
    fun deletePatrolLog(id: String) = runMutation("Patrol log deleted.") { repo.deletePatrolLog(id) }

    fun addVisitChecklistItem(item: VisitChecklistItem) =
        runMutation("Checklist item added.") { repo.addVisitChecklistItem(item) }
    fun deleteVisitChecklistItem(id: String) =
        runMutation("Checklist item removed.") { repo.deleteVisitChecklistItem(id) }

    fun startSiteVisit(v: SiteVisit) =
        runMutation("Site visit started at ${v.branchName}.") { repo.startSiteVisit(v) }
    fun completeSiteVisit(
        visit: SiteVisit,
        endOdometerKm: Double,
        endPhotoPath: String,
        endLat: Double,
        endLng: Double,
        checklistResults: List<String>,
        remarks: String
    ) = runMutation("Site visit completed & sent for approval.") {
        repo.completeSiteVisit(visit, endOdometerKm, endPhotoPath, endLat, endLng, checklistResults, remarks)
    }
    fun updateSiteVisitApproval(id: String, status: ApprovalStatus, approvedBy: String, note: String = "") =
        runMutation("Site visit marked ${status.label}.") { repo.updateSiteVisitApproval(id, status, approvedBy, note) }
    fun deleteSiteVisit(id: String) = runMutation("Site visit deleted.") { repo.deleteSiteVisit(id) }

    fun addTankerLog(t: TankerLog) = runMutation("Water tanker Trip #${t.tripNumber} logged.") { repo.addTankerLog(t) }
    fun markTankerTimeOut(id: String) = runMutation("Tanker Time-Out recorded.") { repo.markTankerTimeOut(id) }
    fun deleteTanker(id: String) = runMutation("Tanker log deleted.") { repo.deleteTanker(id) }

    fun addWaterMotorLog(w: WaterMotorLog) = runMutation("Water & motor log saved.") { repo.addWaterMotorLog(w) }
    fun stopMotor(w: WaterMotorLog) = runMutation("Motor stopped & runtime calculated.") { repo.stopMotor(w) }
    fun deleteWaterLog(id: String) = runMutation("Water log deleted.") { repo.deleteWaterLog(id) }

    fun addWaterSchedule(s: WaterSchedule) = runMutation("Motor schedule saved.") { repo.addWaterSchedule(s) }
    fun toggleWaterSchedule(id: String, enabled: Boolean) =
        runMutation(if (enabled) "Schedule enabled." else "Schedule paused.") { repo.toggleWaterSchedule(id, enabled) }
    fun deleteWaterSchedule(id: String) = runMutation("Schedule deleted.") { repo.deleteWaterSchedule(id) }

    fun createGatePass(g: GatePass, onCreated: ((GatePass) -> Unit)? = null) {
        viewModelScope.launch {
            val res = repo.createGatePass(g)
            res.onSuccess {
                _message.value = "Gate Pass ${g.passCode} created."
                onCreated?.invoke(g)
            }.onFailure {
                _message.value = it.message ?: "Failed to create gate pass"
            }
        }
    }

    fun updateGatePassStatus(id: String, status: ApprovalStatus, note: String = "") =
        runMutation("Gate pass marked ${status.label}.") { repo.updateGatePassStatus(id, status, note) }

    fun checkOutGatePass(id: String) = runMutation("Visitor checked out.") { repo.checkOutGatePass(id) }
    fun deleteGatePass(id: String) = runMutation("Gate pass removed.") { repo.deleteGatePass(id) }

    fun addVehicle(v: RegisteredVehicle) = runMutation("Vehicle ${v.plateNumber.uppercase()} registered.") { repo.addVehicle(v) }
    fun deleteVehicle(id: String) = runMutation("Vehicle removed from registry.") { repo.deleteVehicle(id) }

    fun saveOnboarding(r: OnboardingRecord) = runMutation("Pre-onboarding submitted for approval.") { repo.saveOnboarding(r) }
    fun updateOnboardingStatus(record: OnboardingRecord, status: OnboardingStatus, approvedBy: String, remarks: String) =
        runMutation(
            if (status == OnboardingStatus.APPROVED) "Approved! Employee ID card & directory entry ready."
            else "Onboarding status updated to ${status.label}."
        ) { repo.updateOnboardingStatus(record, status, approvedBy, remarks) }
    fun deleteOnboarding(id: String) = runMutation("Onboarding record removed.") { repo.deleteOnboarding(id) }

    fun triggerPanicAlert(triggeredBy: String, note: String) {
        val phone = orgSettings.value?.emergencyPhone.orEmpty().ifBlank { "112" }
        val role = _activeRole.value.role.label
        val branch = effectiveBranchName()
        runMutation("SOS Panic Alert logged for $phone.") {
            repo.logPanicAlert(triggeredBy, role, branch, phone, note)
        }
    }

    fun addClientFeedback(f: ClientFeedback) =
        runMutation("Feedback submitted. Thank you!") { repo.addClientFeedback(f) }
    fun deleteClientFeedback(id: String) =
        runMutation("Feedback removed.") { repo.deleteClientFeedback(id) }

    fun sendChatMessage(m: ChatMessage) =
        viewModelScope.launch {
            repo.sendChatMessage(m).onFailure { _message.value = it.message ?: "Unable to send message." }
        }
    fun deleteChatMessage(id: String) =
        runMutation("Message deleted.") { repo.deleteChatMessage(id) }

    fun createComplaintTicket(t: ComplaintTicket) =
        runMutation("Complaint ticket ${t.ticketCode} raised.") { repo.createComplaintTicket(t) }
    fun addTicketReply(
        ticket: ComplaintTicket,
        newStatus: TicketStatus,
        authorName: String,
        authorRole: String,
        replyText: String,
        assignedTo: String = ticket.assignedTo
    ) = runMutation("Ticket updated to ${newStatus.label}.") {
        repo.addTicketReply(ticket, newStatus, authorName, authorRole, replyText, assignedTo)
    }
    fun deleteComplaintTicket(id: String) =
        runMutation("Ticket deleted.") { repo.deleteComplaintTicket(id) }

    fun savePayslip(p: PayslipRecord) =
        runMutation("Payslip generated for ${p.employeeName} (${p.monthKey}).") { repo.savePayslip(p) }
    fun savePayslipsBatch(list: List<PayslipRecord>) =
        runMutation("${list.size} payslip(s) auto-generated.") { repo.savePayslipsBatch(list) }
    fun deletePayslip(id: String) =
        runMutation("Payslip deleted.") { repo.deletePayslip(id) }

    fun submitRegularization(r: AttendanceRegularization) =
        runMutation("Regularization request sent to ${r.reportingManagerName.ifBlank { "Manager" }}.") {
            repo.submitRegularization(r)
        }
    fun updateRegularizationStatus(reg: AttendanceRegularization, status: ApprovalStatus, approvedBy: String, note: String = "") =
        runMutation(
            if (status == ApprovalStatus.APPROVED) "Regularization approved & attendance marked Present!"
            else "Regularization declined."
        ) { repo.updateRegularizationStatus(reg, status, approvedBy, note) }
    fun deleteRegularization(id: String) =
        runMutation("Regularization deleted.") { repo.deleteRegularization(id) }

    fun submitLeaveRequest(l: LeaveRequest) =
        runMutation("Leave request sent to ${l.reportingManagerName.ifBlank { "Manager" }}.") {
            repo.submitLeaveRequest(l)
        }
    fun updateLeaveStatus(id: String, status: ApprovalStatus, approvedBy: String, note: String = "") =
        runMutation("Leave request marked ${status.label}.") { repo.updateLeaveStatus(id, status, approvedBy, note) }
    fun deleteLeaveRequest(id: String) =
        runMutation("Leave request deleted.") { repo.deleteLeaveRequest(id) }
}
