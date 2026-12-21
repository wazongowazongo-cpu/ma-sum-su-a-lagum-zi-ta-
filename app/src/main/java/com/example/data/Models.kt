package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MemberRole(val label: String) {
    MEMBER("Member"),
    CHAIRPERSON("Chairperson"),
    SECRETARY("Secretary"),
    TREASURER("Treasurer"),
    ORGANIZER("Organizer");

    companion object {
        fun fromRaw(raw: String): MemberRole =
            entries.firstOrNull { it.name == raw } ?: MEMBER
    }
}

enum class MemberStatus(val label: String) {
    ACTIVE("Active"),
    INACTIVE("Inactive");

    companion object {
        fun fromRaw(raw: String): MemberStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class DueStatus(val label: String) {
    PAID("Paid"),
    PENDING("Pending"),
    EXEMPT("Exempt");

    companion object {
        fun fromRaw(raw: String): DueStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    MOMO("Mobile Money"),
    BANK("Bank Transfer"),
    NONE("Not Paid");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class PayoutMethod(val label: String) {
    CASH("Cash"),
    MOMO("Mobile Money"),
    BANK("Bank Transfer");

    companion object {
        fun fromRaw(raw: String): PayoutMethod =
            entries.firstOrNull { it.name == raw } ?: MOMO
    }
}

enum class SupportCycleStatus(val label: String) {
    OPEN("Open"),
    CLOSED("Closed");

    companion object {
        fun fromRaw(raw: String): SupportCycleStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class MeetingStatus(val label: String) {
    SCHEDULED("Scheduled"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): MeetingStatus =
            entries.firstOrNull { it.name == raw } ?: SCHEDULED
    }
}

enum class AttendanceStatus(val label: String) {
    PRESENT("Present"),
    ABSENT("Absent"),
    EXCUSED("Excused");

    companion object {
        fun fromRaw(raw: String): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: PRESENT
    }
}

enum class AnnouncementCategory(val label: String) {
    GENERAL("General"),
    DUES("Weekly Dues"),
    SUPPORT("Member Support"),
    MEETING("Meeting"),
    URGENT("Urgent");

    companion object {
        fun fromRaw(raw: String): AnnouncementCategory =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

@Keep
@IgnoreExtraProperties
data class GroupSettings(
    @DocumentId val id: String = "",
    val groupName: String = "Unity Welfare Group",
    val defaultWeeklyDuePesewas: Long = 5000L,          // GH₵50.00 default editable by admin
    val monthlySavingsDeductionPesewas: Long = 10000L,  // GH₵100.00 fixed per spec
    val monthlyPocketContributionPesewas: Long = 5000L, // GH₵50.00 fixed per spec
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Member(
    @DocumentId val id: String = "",
    val fullName: String = "",
    val phone: String = "",
    val memberCode: String = "",
    val roleTitle: String = MemberRole.MEMBER.name,
    val status: String = MemberStatus.ACTIVE.name,
    val savingsBalancePesewas: Long = 0L,
    val totalDepositedPesewas: Long = 0L,
    val totalSupportContributedPesewas: Long = 0L,
    val totalSupportReceivedPesewas: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WeeklyDueRecord(
    @DocumentId val id: String = "",
    val sundayDate: String = "",
    val monthKey: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val amountPesewas: Long = 0L,
    val status: String = DueStatus.PENDING.name,
    val paymentMethod: String = PaymentMethod.NONE.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthlySupportCycle(
    @DocumentId val id: String = "",
    val monthKey: String = "",
    val savingsDeductionPesewas: Long = 10000L,
    val pocketContributionPesewas: Long = 5000L,
    val totalCollectedPesewas: Long = 0L,
    val totalDisbursedPesewas: Long = 0L,
    val participatingCount: Long = 0L,
    val status: String = SupportCycleStatus.OPEN.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportContribution(
    @DocumentId val id: String = "",
    val monthKey: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val savingsDeductionPesewas: Long = 10000L,
    val extraPocketPesewas: Long = 5000L,
    val absentSavingsDeductionPesewas: Long = 0L,
    val totalContributionPesewas: Long = 15000L,
    val absent: Boolean = false,
    val deductionApplied: Boolean = true,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportPayout(
    @DocumentId val id: String = "",
    val monthKey: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val amountPesewas: Long = 0L,
    val payoutDate: String = "",
    val reason: String = "",
    val paymentMethod: String = PayoutMethod.MOMO.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SundayMeeting(
    @DocumentId val id: String = "",
    val meetingDate: String = "",
    val title: String = "",
    val location: String = "",
    val agenda: String = "",
    val minutesSummary: String = "",
    val status: String = MeetingStatus.SCHEDULED.name,
    val presentCount: Long = 0L,
    val absentCount: Long = 0L,
    val excusedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val meetingId: String = "",
    val meetingDate: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = AnnouncementCategory.GENERAL.name,
    val pinned: Boolean = false,
    val authorName: String = "Administrator",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
