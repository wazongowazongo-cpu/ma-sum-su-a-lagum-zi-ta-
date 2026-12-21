package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.CurrencyAndDateUtils
import com.example.data.MeetingStatus
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.SundayMeeting
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SectionEmptyState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.SemanticDanger
import com.example.ui.theme.SemanticDangerBg
import com.example.ui.theme.SemanticInfo
import com.example.ui.theme.SemanticInfoBg
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticSuccessBg
import com.example.ui.theme.SemanticWarning
import com.example.ui.theme.SemanticWarningBg

@Composable
fun MeetingsScreen(
    meetings: List<SundayMeeting>,
    members: List<Member>,
    attendance: List<AttendanceRecord>,
    isBusy: Boolean,
    onSaveMeeting: (String?, String, String, String, String, String, MeetingStatus, () -> Unit) -> Unit,
    onDeleteMeeting: (SundayMeeting) -> Unit,
    onSaveAttendance: (SundayMeeting, List<Member>, Map<String, AttendanceStatus>, Map<String, AttendanceRecord>, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeMembers = remember(members) { members.filter { it.status == MemberStatus.ACTIVE.name } }
    var showCreateSheet by remember { mutableStateOf(false) }
    var selectedMeeting by remember { mutableStateOf<SundayMeeting?>(null) }
    var deletingMeeting by remember { mutableStateOf<SundayMeeting?>(null) }

    val completedCount = meetings.count { it.status == MeetingStatus.COMPLETED.name }
    val totalAttendanceMarked = meetings.sumOf { it.presentCount + it.absentCount + it.excusedCount }
    val totalPresent = meetings.sumOf { it.presentCount }
    val avgRate = if (totalAttendanceMarked > 0L) ((totalPresent * 100L) / totalAttendanceMarked) else 0L

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("add_meeting_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Schedule Sunday meeting")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Meetings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${meetings.size} Sunday meetings · $completedCount completed · $avgRate% attendance rate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (meetings.isEmpty()) {
                item {
                    SectionEmptyState(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "No Sunday meetings yet",
                        subtitle = "Schedule your weekly Sunday meeting to manage attendance and record meeting minutes.",
                        actionLabel = "Schedule Meeting",
                        actionTestTag = "empty_schedule_meeting_button",
                        onAction = { showCreateSheet = true }
                    )
                }
            } else {
                items(meetings, key = { it.id }) { meeting ->
                    val statusColors = when (MeetingStatus.fromRaw(meeting.status)) {
                        MeetingStatus.SCHEDULED -> SemanticInfoBg to SemanticInfo
                        MeetingStatus.COMPLETED -> SemanticSuccessBg to SemanticSuccess
                        MeetingStatus.CANCELLED -> SemanticDangerBg to SemanticDanger
                    }
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { selectedMeeting = meeting }
                            .testTag("meeting_card_${meeting.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = CurrencyAndDateUtils.formatDisplayDate(meeting.meetingDate),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                StatusBadge(
                                    label = MeetingStatus.fromRaw(meeting.status).label,
                                    containerColor = statusColors.first,
                                    contentColor = statusColors.second
                                )
                            }
                            Text(
                                text = meeting.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (meeting.location.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        meeting.location,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (meeting.agenda.isNotBlank()) {
                                Text(
                                    text = meeting.agenda,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Present: ${meeting.presentCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SemanticSuccess
                                )
                                Text(
                                    "Absent: ${meeting.absentCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SemanticDanger
                                )
                                Text(
                                    "Excused: ${meeting.excusedCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SemanticWarning
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        MeetingFormSheet(
            existing = null,
            isBusy = isBusy,
            onDismiss = { showCreateSheet = false },
            onSave = { date, title, location, agenda, minutes, status ->
                onSaveMeeting(null, date, title, location, agenda, minutes, status) {
                    showCreateSheet = false
                }
            }
        )
    }

    selectedMeeting?.let { meeting ->
        val existingByMemberId = remember(attendance, meeting.id) {
            attendance.filter { it.meetingId == meeting.id }.associateBy { it.memberId }
        }
        MeetingDetailAndAttendanceSheet(
            meeting = meeting,
            activeMembers = activeMembers,
            existingByMemberId = existingByMemberId,
            isBusy = isBusy,
            onDismiss = { selectedMeeting = null },
            onSaveDetails = { date, title, location, agenda, minutes, status ->
                onSaveMeeting(meeting.id, date, title, location, agenda, minutes, status) {
                    selectedMeeting = null
                }
            },
            onSaveAttendance = { statuses ->
                onSaveAttendance(meeting, activeMembers, statuses, existingByMemberId) {
                    selectedMeeting = null
                }
            },
            onDelete = {
                deletingMeeting = meeting
                selectedMeeting = null
            }
        )
    }

    deletingMeeting?.let { mtg ->
        AlertDialog(
            onDismissRequest = { deletingMeeting = null },
            title = { Text("Delete Meeting?") },
            text = { Text("Delete \"${mtg.title}\" scheduled for ${CurrencyAndDateUtils.formatShortDate(mtg.meetingDate)}?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMeeting(mtg)
                        deletingMeeting = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingMeeting = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MeetingFormSheet(
    existing: SundayMeeting?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, MeetingStatus) -> Unit
) {
    var meetingDate by remember(existing) {
        mutableStateOf(existing?.meetingDate ?: CurrencyAndDateUtils.nearestSundayIso())
    }
    var title by remember(existing) {
        mutableStateOf(existing?.title ?: "Weekly Sunday Meeting")
    }
    var location by remember(existing) { mutableStateOf(existing?.location ?: "") }
    var agenda by remember(existing) { mutableStateOf(existing?.agenda ?: "") }
    var minutes by remember(existing) { mutableStateOf(existing?.minutesSummary ?: "") }
    var status by remember(existing) {
        mutableStateOf(existing?.let { MeetingStatus.fromRaw(it.status) } ?: MeetingStatus.SCHEDULED)
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) "Schedule Sunday Meeting" else "Edit Meeting",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMsg = null },
                label = { Text("Meeting Title *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("meeting_title_input")
            )
            OutlinedTextField(
                value = meetingDate,
                onValueChange = { meetingDate = it; errorMsg = null },
                label = { Text("Sunday Date (YYYY-MM-DD) *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("meeting_date_input")
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Venue / Location") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = agenda,
                onValueChange = { agenda = it },
                label = { Text("Agenda") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = minutes,
                onValueChange = { minutes = it },
                label = { Text("Minutes / Key Decisions") },
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (errorMsg != null) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanDate = meetingDate.trim()
                    when {
                        cleanTitle.length < 2 -> errorMsg = "Enter a valid meeting title."
                        !Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate) -> errorMsg = "Use YYYY-MM-DD date format."
                        else -> onSave(cleanDate, cleanTitle, location, agenda, minutes, status)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("meeting_save_button")
            ) {
                Text("Save Meeting")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MeetingDetailAndAttendanceSheet(
    meeting: SundayMeeting,
    activeMembers: List<Member>,
    existingByMemberId: Map<String, AttendanceRecord>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSaveDetails: (String, String, String, String, String, MeetingStatus) -> Unit,
    onSaveAttendance: (Map<String, AttendanceStatus>) -> Unit,
    onDelete: () -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    val statusMap = remember(meeting.id, activeMembers, existingByMemberId) {
        mutableStateMapOf<String, AttendanceStatus>().apply {
            activeMembers.forEach { member ->
                val saved = existingByMemberId[member.id]?.status?.let { AttendanceStatus.fromRaw(it) }
                put(member.id, saved ?: AttendanceStatus.PRESENT)
            }
        }
    }

    var title by remember(meeting) { mutableStateOf(meeting.title) }
    var date by remember(meeting) { mutableStateOf(meeting.meetingDate) }
    var location by remember(meeting) { mutableStateOf(meeting.location) }
    var agenda by remember(meeting) { mutableStateOf(meeting.agenda) }
    var minutes by remember(meeting) { mutableStateOf(meeting.minutesSummary) }
    var meetingStatus by remember(meeting) { mutableStateOf(MeetingStatus.fromRaw(meeting.status)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(meeting.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                CurrencyAndDateUtils.formatDisplayDate(meeting.meetingDate),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("Attendance") }
                SegmentedButton(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("Minutes & Details") }
            }

            if (tabIndex == 0) {
                if (activeMembers.isEmpty()) {
                    Text(
                        "Register active members first to record meeting attendance.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    OutlinedButton(
                        onClick = { activeMembers.forEach { statusMap[it.id] = AttendanceStatus.PRESENT } },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DoneAll, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Mark All Present")
                    }
                    activeMembers.forEach { member ->
                        val current = statusMap[member.id] ?: AttendanceStatus.PRESENT
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MemberAvatar(name = member.fullName, size = 34.dp)
                                Text(
                                    member.fullName,
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AttendanceStatus.entries.forEach { option ->
                                    FilterChip(
                                        selected = current == option,
                                        onClick = { statusMap[member.id] = option },
                                        label = { Text(option.label) }
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                    Button(
                        onClick = { onSaveAttendance(statusMap.toMap()) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_attendance_button")
                    ) {
                        Text("Save Attendance")
                    }
                }
            } else {
                Text("Status", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MeetingStatus.entries.forEach { st ->
                        FilterChip(
                            selected = meetingStatus == st,
                            onClick = { meetingStatus = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("Meeting Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it; errorMsg = null },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = agenda,
                    onValueChange = { agenda = it },
                    label = { Text("Agenda") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it },
                    label = { Text("Meeting Minutes / Decisions") },
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("meeting_minutes_input")
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onDelete,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.size(6.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            when {
                                title.trim().length < 2 -> errorMsg = "Enter a valid meeting title."
                                !Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(date.trim()) -> errorMsg = "Use YYYY-MM-DD date format."
                                else -> onSaveDetails(date.trim(), title.trim(), location, agenda, minutes, meetingStatus)
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("meeting_update_details_button")
                    ) {
                        Text("Save Details")
                    }
                }
            }
        }
    }
}
