package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppMode(val label: String) {
    ADMIN("Admin Panel"),
    EMPLOYEE("Employee App")
}

enum class UserRole(val label: String) {
    SUPER_ADMIN("Super Admin"),
    MANAGER("Branch Manager"),
    CLIENT("Client"),
    EMPLOYEE("Employee / Guard");

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.name == raw } ?: EMPLOYEE
    }
}

enum class AccessPermission(val label: String, val canDownload: Boolean, val canEdit: Boolean) {
    VIEW_ONLY("View Only", canDownload = false, canEdit = false),
    VIEW_AND_DOWNLOAD("View & Reports", canDownload = true, canEdit = false),
    BRANCH_EDITOR("Branch Add/Edit & Reports", canDownload = true, canEdit = true),
    FULL_ACCESS("Super Admin (All Access)", canDownload = true, canEdit = true);

    companion object {
        fun fromRaw(raw: String): AccessPermission =
            entries.firstOrNull { it.name == raw } ?: VIEW_ONLY
    }
}

enum class AttendanceStatus(val label: String) {
    ON_DUTY("On Duty"),
    PRESENT("Present"),
    LATE("Late"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: PRESENT
    }
}

enum class PatrolStatus(val label: String) {
    VERIFIED("Verified"),
    ISSUE_REPORTED("Issue Reported");

    companion object {
        fun fromRaw(raw: String): PatrolStatus =
            entries.firstOrNull { it.name == raw } ?: VERIFIED
    }
}

enum class WaterLevelStatus(val label: String) {
    LOW("Low"),
    NORMAL("Normal"),
    FULL("Full"),
    OVERFLOW("Overflow");

    companion object {
        fun fromRaw(raw: String): WaterLevelStatus =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class GatePassType(val label: String) {
    VISITOR("Visitor"),
    VENDOR("Vendor"),
    WORKS("Works"),
    DELIVERY("Delivery");

    companion object {
        fun fromRaw(raw: String): GatePassType =
            entries.firstOrNull { it.name == raw } ?: VISITOR
    }
}

enum class ApprovalStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    DECLINED("Declined");

    companion object {
        fun fromRaw(raw: String): ApprovalStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class OnboardingStatus(val label: String) {
    DRAFT("Draft"),
    PENDING_APPROVAL("Pending Approval"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String): OnboardingStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_APPROVAL
    }
}

enum class VisitStatus(val label: String) {
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String): VisitStatus =
            entries.firstOrNull { it.name == raw } ?: IN_PROGRESS
    }
}

@Keep
@IgnoreExtraProperties
data class OrgSettings(
    @DocumentId val id: String = "",
    val orgName: String = "ShiftGuard ERP",
    val emergencyPhone: String = "",
    val emergencyLabel: String = "Control Room Helpline",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Department(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Designation(
    @DocumentId val id: String = "",
    val name: String = "",
    val departmentName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Branch(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val address: String = "",
    val city: String = "",
    val supervisorName: String = "",
    val supervisorPhone: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radiusMeters: Long = 100L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AccessRole(
    @DocumentId val id: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = UserRole.CLIENT.name,
    val permission: String = AccessPermission.VIEW_AND_DOWNLOAD.name,
    val assignedBranchId: String = "",
    val assignedBranchName: String = "All Branches",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val employeeCode: String = "",
    val fullName: String = "",
    val departmentName: String = "",
    val designation: String = "",
    val phone: String = "",
    val email: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val shiftId: String = "",
    val shiftName: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkShift(
    @DocumentId val id: String = "",
    val name: String = "",
    val startTime: String = "09:00",
    val endTime: String = "18:00",
    val dutyHours: Double = 8.0,
    val graceMinutes: Long = 15L,
    val nightShift: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceLog(
    @DocumentId val id: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val departmentName: String = "",
    val designation: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val shiftId: String = "",
    val shiftName: String = "",
    val dateKey: String = "",
    val punchInMs: Long = 0L,
    val punchOutMs: Long = 0L,
    val durationMinutes: Long = 0L,
    val status: String = AttendanceStatus.ON_DUTY.name,
    val notes: String = "",
    val punchInLat: Double = 0.0,
    val punchInLng: Double = 0.0,
    val punchInDistanceMeters: Long = -1L,
    val punchInGeofenceOk: Boolean = true,
    val punchInSelfiePath: String = "",
    val punchOutLat: Double = 0.0,
    val punchOutLng: Double = 0.0,
    val punchOutDistanceMeters: Long = -1L,
    val punchOutGeofenceOk: Boolean = true,
    val punchOutSelfiePath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PatrolArea(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val description: String = "",
    val expectedRounds: Long = 4L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PatrolLog(
    @DocumentId val id: String = "",
    val areaId: String = "",
    val areaName: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val guardName: String = "",
    val shiftName: String = "",
    val dateKey: String = "",
    val checkInMs: Long = 0L,
    val status: String = PatrolStatus.VERIFIED.name,
    val remarks: String = "",
    val photoPath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VisitChecklistItem(
    @DocumentId val id: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val title: String = "",
    val required: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SiteVisit(
    @DocumentId val id: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val visitorName: String = "",
    val purpose: String = "",
    val dateKey: String = "",
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val startOdometerKm: Double = 0.0,
    val endOdometerKm: Double = 0.0,
    val distanceKm: Double = 0.0,
    val startPhotoPath: String = "",
    val endPhotoPath: String = "",
    val startLat: Double = 0.0,
    val startLng: Double = 0.0,
    val endLat: Double = 0.0,
    val endLng: Double = 0.0,
    val checklistResults: List<String> = emptyList(),
    val remarks: String = "",
    val visitStatus: String = VisitStatus.IN_PROGRESS.name,
    val approvalStatus: String = ApprovalStatus.PENDING.name,
    val approvalNote: String = "",
    val approvedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TankerLog(
    @DocumentId val id: String = "",
    val vehicleNo: String = "",
    val vendorName: String = "",
    val capacityLiters: Long = 10000L,
    val branchId: String = "",
    val branchName: String = "",
    val dateKey: String = "",
    val timeInMs: Long = 0L,
    val timeOutMs: Long = 0L,
    val driverName: String = "",
    val tripNumber: Long = 1L,
    val remarks: String = "",
    val photoPath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WaterMotorLog(
    @DocumentId val id: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val dateKey: String = "",
    val checkTimeLabel: String = "",
    val levelPercent: Long = 50L,
    val levelStatus: String = WaterLevelStatus.NORMAL.name,
    val motorStartMs: Long = 0L,
    val motorEndMs: Long = 0L,
    val motorRuntimeMinutes: Long = 0L,
    val assistantName: String = "",
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WaterSchedule(
    @DocumentId val id: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val label: String = "",
    val startTime: String = "06:00",
    val endTime: String = "07:30",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GatePass(
    @DocumentId val id: String = "",
    val passCode: String = "",
    val passType: String = GatePassType.VISITOR.name,
    val visitorName: String = "",
    val visitorPhone: String = "",
    val company: String = "",
    val purpose: String = "",
    val vehicleNo: String = "",
    val hostName: String = "",
    val hostPhone: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val dateKey: String = "",
    val timeInMs: Long = 0L,
    val timeOutMs: Long = 0L,
    val approvalStatus: String = ApprovalStatus.PENDING.name,
    val approvalNote: String = "",
    val photoPath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RegisteredVehicle(
    @DocumentId val id: String = "",
    val plateNumber: String = "",
    val normalizedPlate: String = "",
    val ownerName: String = "",
    val vehicleType: String = "Car",
    val branchId: String = "",
    val branchName: String = "",
    val authorized: Boolean = true,
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnboardingRecord(
    @DocumentId val id: String = "",
    val employeeCode: String = "",
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val departmentName: String = "",
    val designation: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val bloodGroup: String = "",
    val dob: String = "",
    val prevCompany: String = "",
    val prevRole: String = "",
    val prevExperience: String = "",
    val leavingReason: String = "",
    val aadhaarNo: String = "",
    val panNo: String = "",
    val uanNo: String = "",
    val esicNo: String = "",
    val familyMembers: List<String> = emptyList(),
    val rel1Name: String = "",
    val rel1Phone: String = "",
    val rel1Address: String = "",
    val rel2Name: String = "",
    val rel2Phone: String = "",
    val rel2Address: String = "",
    val bankHolder: String = "",
    val bankAccount: String = "",
    val bankIfsc: String = "",
    val bankName: String = "",
    val aadhaarPhotoPath: String = "",
    val panPhotoPath: String = "",
    val educationPhotoPath: String = "",
    val policePhotoPath: String = "",
    val bankPhotoPath: String = "",
    val profilePhotoPath: String = "",
    val empSigPath: String = "",
    val officerSigPath: String = "",
    val status: String = OnboardingStatus.PENDING_APPROVAL.name,
    val approvedBy: String = "",
    val remarks: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PanicAlert(
    @DocumentId val id: String = "",
    val triggeredBy: String = "",
    val roleLabel: String = "",
    val branchName: String = "",
    val emergencyPhone: String = "",
    val alertNote: String = "",
    val triggeredAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ActiveSessionRole(
    val label: String = "Super Admin",
    val role: UserRole = UserRole.SUPER_ADMIN,
    val permission: AccessPermission = AccessPermission.FULL_ACCESS,
    val assignedBranchId: String = "",
    val assignedBranchName: String = "All Branches"
) {
    val canDownloadReports: Boolean get() = permission.canDownload || role == UserRole.SUPER_ADMIN
    val canAddOrEdit: Boolean get() = permission.canEdit || role == UserRole.SUPER_ADMIN
    val canApprove: Boolean get() = role == UserRole.SUPER_ADMIN || role == UserRole.MANAGER || permission == AccessPermission.FULL_ACCESS || permission == AccessPermission.BRANCH_EDITOR
    val isBranchRestricted: Boolean get() = (role == UserRole.CLIENT || role == UserRole.MANAGER) && assignedBranchId.isNotBlank()
}

fun calculateDutyHours(startTime: String, endTime: String): Double {
    val s = startTime.trim().split(":")
    val e = endTime.trim().split(":")
    if (s.size != 2 || e.size != 2) return 8.0
    val sh = s[0].toIntOrNull() ?: return 8.0
    val sm = s[1].toIntOrNull() ?: return 8.0
    val eh = e[0].toIntOrNull() ?: return 8.0
    val em = e[1].toIntOrNull() ?: return 8.0
    var diffMins = (eh * 60 + em) - (sh * 60 + sm)
    if (diffMins <= 0) diffMins += 24 * 60
    return kotlin.math.round((diffMins / 60.0) * 10.0) / 10.0
}

fun formatDurationHoursMins(totalMinutes: Long): String {
    val safe = totalMinutes.coerceAtLeast(0L)
    val h = safe / 60L
    val m = safe % 60L
    return "${h}h ${m}m"
}
