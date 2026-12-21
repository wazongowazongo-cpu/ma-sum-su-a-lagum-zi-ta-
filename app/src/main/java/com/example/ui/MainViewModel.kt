package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Announcement
import com.example.data.AnnouncementCategory
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.CurrencyAndDateUtils
import com.example.data.DueStatus
import com.example.data.GroupSettings
import com.example.data.MeetingStatus
import com.example.data.Member
import com.example.data.MemberRole
import com.example.data.MemberStatus
import com.example.data.MonthlySupportCycle
import com.example.data.PaymentMethod
import com.example.data.PayoutMethod
import com.example.data.SundayMeeting
import com.example.data.SupportContribution
import com.example.data.SupportPayout
import com.example.data.UiState
import com.example.data.UnityDuesRepository
import com.example.data.WeeklyDueRecord
import com.example.data.extractFirestoreErrorMessage
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: UnityDuesRepository,
    val currentUserId: String,
    val adminDisplayName: String
) : ViewModel() {

    private val _selectedSunday = MutableStateFlow(CurrencyAndDateUtils.nearestSundayIso())
    val selectedSunday: StateFlow<String> = _selectedSunday.asStateFlow()

    private val _selectedMonthKey = MutableStateFlow(CurrencyAndDateUtils.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private fun <T> Flow<T>.toUiStateFlow(errorFallback: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(extractFirestoreErrorMessage(error, errorFallback)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val settingsState: StateFlow<UiState<GroupSettings>> =
        repository.observeGroupSettings(currentUserId)
            .toUiStateFlow("Failed to load group settings.")

    val membersState: StateFlow<UiState<List<Member>>> =
        repository.observeMembers(currentUserId)
            .map { list -> list.sortedBy { it.fullName.lowercase() } }
            .toUiStateFlow("Failed to load members.")

    val weeklyDuesState: StateFlow<UiState<List<WeeklyDueRecord>>> =
        repository.observeWeeklyDues(currentUserId)
            .map { list -> list.sortedByDescending { it.sundayDate } }
            .toUiStateFlow("Failed to load weekly dues.")

    val supportCyclesState: StateFlow<UiState<List<MonthlySupportCycle>>> =
        repository.observeSupportCycles(currentUserId)
            .map { list -> list.sortedByDescending { it.monthKey } }
            .toUiStateFlow("Failed to load monthly support cycles.")

    val supportContributionsState: StateFlow<UiState<List<SupportContribution>>> =
        repository.observeSupportContributions(currentUserId)
            .map { list -> list.sortedBy { it.memberName.lowercase() } }
            .toUiStateFlow("Failed to load support contributions.")

    val supportPayoutsState: StateFlow<UiState<List<SupportPayout>>> =
        repository.observeSupportPayouts(currentUserId)
            .map { list -> list.sortedByDescending { it.payoutDate } }
            .toUiStateFlow("Failed to load support payouts.")

    val meetingsState: StateFlow<UiState<List<SundayMeeting>>> =
        repository.observeMeetings(currentUserId)
            .map { list -> list.sortedByDescending { it.meetingDate } }
            .toUiStateFlow("Failed to load meetings.")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAttendance(currentUserId)
            .toUiStateFlow("Failed to load attendance.")

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        repository.observeAnnouncements(currentUserId)
            .map { list ->
                list.sortedWith(
                    compareByDescending<Announcement> { it.pinned }
                        .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                )
            }
            .toUiStateFlow("Failed to load announcements.")

    fun shiftSunday(weeksDelta: Int) {
        _selectedSunday.value = CurrencyAndDateUtils.shiftSundayIso(_selectedSunday.value, weeksDelta)
    }

    fun selectSunday(dateIso: String) {
        _selectedSunday.value = dateIso
    }

    fun shiftMonth(monthsDelta: Int) {
        _selectedMonthKey.value = CurrencyAndDateUtils.shiftMonthKey(_selectedMonthKey.value, monthsDelta)
    }

    private fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    private inline fun runMutation(
        successMessage: String,
        crossinline block: suspend () -> Result<Unit>,
        crossinline onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            result.onSuccess {
                emitMessage(successMessage)
                onDone()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Action failed. Please try again.")
            }
        }
    }

    fun saveSettings(groupName: String, defaultWeeklyDuePesewas: Long, onDone: () -> Unit = {}) {
        runMutation(
            successMessage = "Group settings saved",
            block = { repository.saveGroupSettings(groupName, defaultWeeklyDuePesewas) },
            onDone = onDone
        )
    }

    fun addMember(
        fullName: String,
        phone: String,
        memberCode: String,
        role: MemberRole,
        status: MemberStatus,
        openingSavingsPesewas: Long,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addMember(
                fullName, phone, memberCode, role, status, openingSavingsPesewas, notes
            )
            _isBusy.value = false
            result.onSuccess {
                emitMessage("$fullName registered")
                onDone()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not register member.")
            }
        }
    }

    fun updateMember(
        memberId: String,
        fullName: String,
        phone: String,
        memberCode: String,
        role: MemberRole,
        status: MemberStatus,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        runMutation(
            successMessage = "$fullName updated",
            block = { repository.updateMember(memberId, fullName, phone, memberCode, role, status, notes) },
            onDone = onDone
        )
    }

    fun deleteMember(member: Member, onDone: () -> Unit = {}) {
        runMutation(
            successMessage = "${member.fullName} removed",
            block = { repository.deleteMember(member.id) },
            onDone = onDone
        )
    }

    fun recordWeeklyDue(
        member: Member,
        sundayDate: String,
        amountPesewas: Long,
        status: DueStatus,
        paymentMethod: PaymentMethod,
        notes: String,
        existingRecord: WeeklyDueRecord?,
        onDone: () -> Unit = {}
    ) {
        runMutation(
            successMessage = "Saved ${member.fullName} — ${status.label}",
            block = {
                repository.recordWeeklyDue(
                    member, sundayDate, amountPesewas, status, paymentMethod, notes, existingRecord
                )
            },
            onDone = onDone
        )
    }

    fun markAllActiveWeeklyDuesPaid(
        members: List<Member>,
        existingForSunday: Map<String, WeeklyDueRecord>,
        sundayDate: String,
        amountPesewas: Long,
        paymentMethod: PaymentMethod
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.recordAllPendingWeeklyDues(
                members, existingForSunday, sundayDate, amountPesewas, paymentMethod
            )
            _isBusy.value = false
            result.onSuccess { count ->
                emitMessage(
                    if (count == 0) "All active members are already recorded."
                    else "Marked $count members as Paid for ${CurrencyAndDateUtils.formatShortDate(sundayDate)}"
                )
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Bulk dues collection failed.")
            }
        }
    }

    fun recordSupportContribution(
        member: Member,
        monthKey: String,
        absent: Boolean,
        notes: String,
        existingContribution: SupportContribution?,
        existingCycle: MonthlySupportCycle?,
        onDone: () -> Unit = {}
    ) {
        val statusMsg = if (absent) "Absent (GH₵150 from savings)" else "Present (GH₵100 savings + GH₵50 pocket)"
        runMutation(
            successMessage = "${member.fullName}: $statusMsg",
            block = {
                repository.recordSupportContribution(
                    member = member,
                    monthKey = monthKey,
                    absent = absent,
                    notes = notes,
                    existingContribution = existingContribution,
                    existingCycle = existingCycle
                )
            },
            onDone = onDone
        )
    }

    fun runMonthlySupportBatch(
        members: List<Member>,
        existingContributions: Map<String, SupportContribution>,
        absentMemberIds: Set<String>,
        monthKey: String,
        existingCycle: MonthlySupportCycle?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.runMonthlySupportBatch(
                members = members,
                existingContributions = existingContributions,
                absentMemberIds = absentMemberIds,
                monthKey = monthKey,
                existingCycle = existingCycle
            )
            _isBusy.value = false
            result.onSuccess { (processed, skipped) ->
                val msg = buildString {
                    append("Processed $processed member(s) for ${CurrencyAndDateUtils.formatDisplayMonth(monthKey)}.")
                    if (skipped.isNotEmpty()) {
                        append(" Low savings skipped: ${skipped.take(3).joinToString()}${if (skipped.size > 3) " +${skipped.size - 3}" else ""}.")
                    }
                }
                emitMessage(msg)
                onDone()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not process monthly support batch.")
            }
        }
    }

    fun recordSupportPayout(
        member: Member,
        monthKey: String,
        amountPesewas: Long,
        payoutDate: String,
        reason: String,
        paymentMethod: PayoutMethod,
        notes: String,
        existingCycle: MonthlySupportCycle?,
        onDone: () -> Unit = {}
    ) {
        runMutation(
            successMessage = "Recorded ${CurrencyAndDateUtils.formatGhs(amountPesewas)} support for ${member.fullName}",
            block = {
                repository.recordSupportPayout(
                    member, monthKey, amountPesewas, payoutDate, reason, paymentMethod, notes, existingCycle
                )
            },
            onDone = onDone
        )
    }

    fun deleteSupportPayout(
        payout: SupportPayout,
        member: Member?,
        existingCycle: MonthlySupportCycle?
    ) {
        runMutation(
            successMessage = "Removed payout for ${payout.memberName}",
            block = { repository.deleteSupportPayout(payout, member, existingCycle) }
        )
    }

    fun saveMeeting(
        meetingId: String?,
        meetingDate: String,
        title: String,
        location: String,
        agenda: String,
        minutesSummary: String,
        status: MeetingStatus,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveMeeting(
                meetingId, meetingDate, title, location, agenda, minutesSummary, status
            )
            _isBusy.value = false
            result.onSuccess {
                emitMessage(if (meetingId == null) "Sunday meeting scheduled" else "Meeting updated")
                onDone()
            }.onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not save meeting.")
            }
        }
    }

    fun deleteMeeting(meeting: SundayMeeting) {
        runMutation(
            successMessage = "Meeting deleted",
            block = { repository.deleteMeeting(meeting.id) }
        )
    }

    fun saveAttendance(
        meeting: SundayMeeting,
        members: List<Member>,
        statusesByMemberId: Map<String, AttendanceStatus>,
        existingByMemberId: Map<String, AttendanceRecord>,
        onDone: () -> Unit = {}
    ) {
        runMutation(
            successMessage = "Attendance saved for ${CurrencyAndDateUtils.formatShortDate(meeting.meetingDate)}",
            block = {
                repository.saveAttendanceBatch(meeting, members, statusesByMemberId, existingByMemberId)
            },
            onDone = onDone
        )
    }

    fun saveAnnouncement(
        announcementId: String?,
        title: String,
        body: String,
        category: AnnouncementCategory,
        pinned: Boolean,
        onDone: () -> Unit = {}
    ) {
        runMutation(
            successMessage = if (announcementId == null) "Announcement posted" else "Announcement updated",
            block = {
                repository.saveAnnouncement(
                    announcementId, title, body, category, pinned, adminDisplayName
                )
            },
            onDone = onDone
        )
    }

    fun toggleAnnouncementPinned(announcement: Announcement) {
        runMutation(
            successMessage = if (announcement.pinned) "Unpinned announcement" else "Pinned to top",
            block = { repository.toggleAnnouncementPinned(announcement) }
        )
    }

    fun deleteAnnouncement(announcement: Announcement) {
        runMutation(
            successMessage = "Announcement deleted",
            block = { repository.deleteAnnouncement(announcement.id) }
        )
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}
