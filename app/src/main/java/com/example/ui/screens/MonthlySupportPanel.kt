package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.CurrencyAndDateUtils
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.MonthlySupportCycle
import com.example.data.PayoutMethod
import com.example.data.SundayMeeting
import com.example.data.SupportContribution
import com.example.data.SupportPayout
import com.example.ui.components.DateStepperBar
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SectionEmptyState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Emerald800
import com.example.ui.theme.Emerald900
import com.example.ui.theme.Gold300
import com.example.ui.theme.SemanticDanger
import com.example.ui.theme.SemanticDangerBg
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticSuccessBg
import com.example.ui.theme.SemanticWarning
import com.example.ui.theme.SemanticWarningBg

@Composable
fun MonthlySupportPanel(
    members: List<Member>,
    selectedMonthKey: String,
    supportCycles: List<MonthlySupportCycle>,
    supportContributions: List<SupportContribution>,
    supportPayouts: List<SupportPayout>,
    meetings: List<SundayMeeting>,
    attendance: List<AttendanceRecord>,
    isBusy: Boolean,
    onShiftMonth: (Int) -> Unit,
    onRecordSupportContribution: (Member, String, Boolean, String, SupportContribution?, MonthlySupportCycle?, () -> Unit) -> Unit,
    onRunSupportBatch: (List<Member>, Map<String, SupportContribution>, Set<String>, String, MonthlySupportCycle?, () -> Unit) -> Unit,
    onRecordSupportPayout: (Member, String, Long, String, String, PayoutMethod, String, MonthlySupportCycle?, () -> Unit) -> Unit,
    onDeleteSupportPayout: (SupportPayout, Member?, MonthlySupportCycle?) -> Unit
) {
    val activeMembers = remember(members) { members.filter { it.status == MemberStatus.ACTIVE.name } }
    val membersById = remember(members) { members.associateBy { it.id } }
    val currentCycle = remember(supportCycles, selectedMonthKey) {
        supportCycles.firstOrNull { it.monthKey == selectedMonthKey }
    }
    val monthContribs = remember(supportContributions, selectedMonthKey) {
        supportContributions.filter { it.monthKey == selectedMonthKey }
    }
    val contribByMemberId = remember(monthContribs) { monthContribs.associateBy { it.memberId } }
    val monthPayouts = remember(supportPayouts, selectedMonthKey) {
        supportPayouts.filter { it.monthKey == selectedMonthKey }
    }
    val monthMeetings = remember(meetings, selectedMonthKey) {
        meetings.filter { it.meetingDate.startsWith(selectedMonthKey) }
    }

    val totalFromSavingsBase = monthContribs.sumOf { it.savingsDeductionPesewas }
    val totalFromPocket = monthContribs.sumOf { it.extraPocketPesewas }
    val totalFromAbsentSavings = monthContribs.sumOf { it.absentSavingsDeductionPesewas }
    val totalCollected = monthContribs.sumOf { it.totalContributionPesewas }
    val totalDisbursed = monthPayouts.sumOf { it.amountPesewas }
    val remainingPool = (totalCollected - totalDisbursed).coerceAtLeast(0L)
    val projectedPool = activeMembers.size * CurrencyAndDateUtils.MONTHLY_TOTAL_PER_MEMBER_PESEWAS

    var editingMember by remember { mutableStateOf<Member?>(null) }
    var showBatchSheet by remember { mutableStateOf(false) }
    var showPayoutSheet by remember { mutableStateOf(false) }
    var deletingPayout by remember { mutableStateOf<SupportPayout?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DateStepperBar(
                label = CurrencyAndDateUtils.formatDisplayMonth(selectedMonthKey),
                subtitle = "Monthly Member Support System",
                onPrev = { onShiftMonth(-1) },
                onNext = { onShiftMonth(1) },
                prevTag = "support_month_prev",
                nextTag = "support_month_next"
            )
        }

        // Signature Pool Summary Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(listOf(Emerald900, Emerald800))
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TOTAL COLLECTED FOR SUPPORT",
                            style = MaterialTheme.typography.labelMedium,
                            color = Gold300
                        )
                        StatusBadge(
                            label = "${monthContribs.size}/${activeMembers.size} processed",
                            containerColor = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White
                        )
                    }
                    Text(
                        text = CurrencyAndDateUtils.formatGhs(totalCollected),
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White
                    )
                    Text(
                        text = "Projected full pool: ${CurrencyAndDateUtils.formatGhs(projectedPool)} (${activeMembers.size} × GH₵150)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.80f)
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PoolBreakRow("Base savings deduction (GH₵100)", CurrencyAndDateUtils.formatGhs(totalFromSavingsBase))
                            PoolBreakRow("Personal pocket paid (GH₵50)", CurrencyAndDateUtils.formatGhs(totalFromPocket))
                            PoolBreakRow("Absent → savings deducted (GH₵50)", CurrencyAndDateUtils.formatGhs(totalFromAbsentSavings))
                            HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                            PoolBreakRow("Disbursed (${monthPayouts.size} recipient${if (monthPayouts.size == 1) "" else "s"})", CurrencyAndDateUtils.formatGhs(totalDisbursed))
                            PoolBreakRow("Remaining Pool Balance", CurrencyAndDateUtils.formatGhs(remainingPool), emphasize = true)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showBatchSheet = true },
                            enabled = activeMembers.isNotEmpty() && !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Emerald900
                            ),
                            modifier = Modifier.weight(1f).testTag("run_monthly_support_batch_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Process All", maxLines = 1)
                        }
                        Button(
                            onClick = { showPayoutSheet = true },
                            enabled = members.isNotEmpty() && !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Gold300,
                                contentColor = Color(0xFF2B1E00)
                            ),
                            modifier = Modifier.weight(1f).testTag("record_support_payout_button")
                        ) {
                            Icon(Icons.Rounded.VolunteerActivism, null, Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Add Recipient", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Rule Reminder Strip
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Rule: Every month GH₵100 is deducted from each member's savings + GH₵50 from their personal pocket. If absent, the GH₵50 is deducted from savings instead. One or two members are supported end of month.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Support Recipients / Payouts Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Support Recipients (${monthPayouts.size} / 1–2)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (monthPayouts.size >= 2) {
                    StatusBadge(
                        label = "2 recorded",
                        containerColor = SemanticSuccessBg,
                        contentColor = SemanticSuccess
                    )
                }
            }
        }

        if (monthPayouts.isEmpty()) {
            item {
                SectionEmptyState(
                    icon = Icons.Rounded.VolunteerActivism,
                    title = "No support recipients recorded",
                    subtitle = "Record the 1 or 2 members receiving end-of-month financial support for ${CurrencyAndDateUtils.formatDisplayMonth(selectedMonthKey)}.",
                    actionLabel = if (members.isNotEmpty()) "Record Recipient" else null,
                    actionTestTag = "empty_record_payout_button",
                    onAction = if (members.isNotEmpty()) ({ showPayoutSheet = true }) else null
                )
            }
        } else {
            items(monthPayouts, key = { it.id }) { payout ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MemberAvatar(
                            name = payout.memberName,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(payout.memberName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${payout.reason} · ${PayoutMethod.fromRaw(payout.paymentMethod).label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Paid ${CurrencyAndDateUtils.formatShortDate(payout.payoutDate)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = CurrencyAndDateUtils.formatGhs(payout.amountPesewas),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SemanticSuccess
                        )
                        IconButton(onClick = { deletingPayout = payout }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Delete payout",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Member Monthly Contributions Section
        item {
            Text(
                text = "Member Contributions (${monthContribs.size}/${activeMembers.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (activeMembers.isEmpty()) {
            item {
                SectionEmptyState(
                    icon = Icons.Rounded.CheckCircle,
                    title = "No active members",
                    subtitle = "Register members first to process monthly GH₵100 + GH₵50 support contributions."
                )
            }
        } else {
            items(activeMembers, key = { it.id }) { member ->
                val contrib = contribByMemberId[member.id]
                val statusColors = when {
                    contrib == null -> SemanticWarningBg to SemanticWarning
                    contrib.absent -> SemanticDangerBg to SemanticDanger
                    else -> SemanticSuccessBg to SemanticSuccess
                }
                val statusLabel = when {
                    contrib == null -> "Not Applied"
                    contrib.absent -> "Absent · GH₵150 Sav"
                    else -> "Present · GH₵50 Pocket"
                }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { editingMember = member }
                        .testTag("support_member_row_${member.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MemberAvatar(name = member.fullName)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = member.fullName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Savings bal: ${CurrencyAndDateUtils.formatGhs(member.savingsBalancePesewas)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (contrib != null) {
                                Text(
                                    text = if (contrib.absent) {
                                        "Sav -GH₵100 · Absent Sav -GH₵50"
                                    } else {
                                        "Sav -GH₵100 · Pocket GH₵50"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = CurrencyAndDateUtils.formatGhs(
                                    contrib?.totalContributionPesewas ?: CurrencyAndDateUtils.MONTHLY_TOTAL_PER_MEMBER_PESEWAS
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            StatusBadge(
                                label = statusLabel,
                                containerColor = statusColors.first,
                                contentColor = statusColors.second
                            )
                        }
                    }
                }
            }
        }
    }

    editingMember?.let { member ->
        val existing = contribByMemberId[member.id]
        SupportContributionSheet(
            member = member,
            monthKey = selectedMonthKey,
            existing = existing,
            isBusy = isBusy,
            onDismiss = { editingMember = null },
            onSave = { absent, notes ->
                onRecordSupportContribution(
                    member, selectedMonthKey, absent, notes, existing, currentCycle
                ) { editingMember = null }
            }
        )
    }

    if (showBatchSheet) {
        SupportBatchSheet(
            activeMembers = activeMembers,
            existingContributions = contribByMemberId,
            monthKey = selectedMonthKey,
            monthMeetings = monthMeetings,
            attendance = attendance,
            isBusy = isBusy,
            onDismiss = { showBatchSheet = false },
            onConfirm = { absentIds ->
                onRunSupportBatch(
                    activeMembers, contribByMemberId, absentIds, selectedMonthKey, currentCycle
                ) { showBatchSheet = false }
            }
        )
    }

    if (showPayoutSheet) {
        RecordPayoutSheet(
            members = members,
            monthKey = selectedMonthKey,
            remainingPoolPesewas = remainingPool,
            existingPayoutCount = monthPayouts.size,
            isBusy = isBusy,
            onDismiss = { showPayoutSheet = false },
            onSave = { member, amount, date, reason, method, notes ->
                onRecordSupportPayout(
                    member, selectedMonthKey, amount, date, reason, method, notes, currentCycle
                ) { showPayoutSheet = false }
            }
        )
    }

    deletingPayout?.let { payout ->
        AlertDialog(
            onDismissRequest = { deletingPayout = null },
            title = { Text("Remove Support Payout?") },
            text = {
                Text(
                    "Remove ${CurrencyAndDateUtils.formatGhs(payout.amountPesewas)} recorded for ${payout.memberName}? " +
                        "The monthly pool balance and member totals will be updated."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSupportPayout(payout, membersById[payout.memberId], currentCycle)
                        deletingPayout = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { deletingPayout = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PoolBreakRow(label: String, value: String, emphasize: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (emphasize) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = if (emphasize) 1f else 0.82f)
        )
        Text(
            text = value,
            style = if (emphasize) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = if (emphasize) Gold300 else Color.White
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SupportContributionSheet(
    member: Member,
    monthKey: String,
    existing: SupportContribution?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Boolean, String) -> Unit
) {
    var absent by remember(existing) { mutableStateOf(existing?.absent ?: false) }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }

    val totalSavingsNeeded = if (absent) 15000L else 10000L
    val prevDeducted = if (existing?.deductionApplied == true) {
        existing.savingsDeductionPesewas + existing.absentSavingsDeductionPesewas
    } else 0L
    val additionalDelta = totalSavingsNeeded - prevDeducted
    val hasEnough = additionalDelta <= member.savingsBalancePesewas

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
            Text(member.fullName, style = MaterialTheme.typography.headlineSmall)
            Text(
                "Monthly Support · ${CurrencyAndDateUtils.formatDisplayMonth(monthKey)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Rounded.PersonOff,
                            contentDescription = null,
                            tint = if (absent) SemanticDanger else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column {
                            Text("Member Absent?", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Deduct extra GH₵50 from savings instead of pocket",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = absent,
                        onCheckedChange = { absent = it },
                        modifier = Modifier.testTag("support_absent_switch")
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (hasEnough) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "• Base Savings Deduction: GH₵100.00",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        if (absent) "• Absent Extra Deduction (from savings): GH₵50.00"
                        else "• Personal Pocket Contribution: GH₵50.00",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "• Total Support Contribution: GH₵150.00",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Current savings: ${CurrencyAndDateUtils.formatGhs(member.savingsBalancePesewas)} → After: ${CurrencyAndDateUtils.formatGhs(member.savingsBalancePesewas - additionalDelta)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasEnough) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error
                    )
                    if (!hasEnough) {
                        Text(
                            "Insufficient savings balance. Record weekly dues first.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onSave(absent, notes) },
                enabled = hasEnough && !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("support_contribution_save_button")
            ) {
                Text(if (existing == null) "Apply Monthly Contribution" else "Update Contribution")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SupportBatchSheet(
    activeMembers: List<Member>,
    existingContributions: Map<String, SupportContribution>,
    monthKey: String,
    monthMeetings: List<SundayMeeting>,
    attendance: List<AttendanceRecord>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit
) {
    val unprocessed = remember(activeMembers, existingContributions) {
        activeMembers.filter { !existingContributions.containsKey(it.id) }
    }
    val absentIds = remember { mutableStateListOf<String>() }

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
            Text("Process Monthly Support", style = MaterialTheme.typography.headlineSmall)
            Text(
                "${unprocessed.size} active member(s) pending for ${CurrencyAndDateUtils.formatDisplayMonth(monthKey)}. " +
                    "Check any absent member so their extra GH₵50 comes from savings instead of pocket.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (monthMeetings.isNotEmpty()) {
                Text("Sync Absences from Meeting", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(monthMeetings) { mtg ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val meetingAbsents = attendance
                                    .filter { it.meetingId == mtg.id && it.status == AttendanceStatus.ABSENT.name }
                                    .map { it.memberId }
                                absentIds.clear()
                                absentIds.addAll(meetingAbsents)
                            },
                            label = { Text(CurrencyAndDateUtils.formatShortDate(mtg.meetingDate)) }
                        )
                    }
                }
            }

            if (unprocessed.isEmpty()) {
                Text(
                    "All active members have already been processed for this month.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SemanticSuccess
                )
            } else {
                unprocessed.forEach { member ->
                    val isAbsent = absentIds.contains(member.id)
                    val needed = if (isAbsent) 15000L else 10000L
                    val lowBalance = member.savingsBalancePesewas < needed
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (isAbsent) absentIds.remove(member.id) else absentIds.add(member.id)
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isAbsent,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    if (!absentIds.contains(member.id)) absentIds.add(member.id)
                                } else {
                                    absentIds.remove(member.id)
                                }
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.fullName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (lowBalance) {
                                    "Low savings (${CurrencyAndDateUtils.formatGhs(member.savingsBalancePesewas)}) — will skip"
                                } else if (isAbsent) {
                                    "Absent · -GH₵150 from savings"
                                } else {
                                    "Present · -GH₵100 savings + GH₵50 pocket"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (lowBalance) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onConfirm(absentIds.toSet()) },
                enabled = unprocessed.isNotEmpty() && !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("support_batch_confirm_button")
            ) {
                Text("Apply to Eligible Members")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordPayoutSheet(
    members: List<Member>,
    monthKey: String,
    remainingPoolPesewas: Long,
    existingPayoutCount: Int,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Member, Long, String, String, PayoutMethod, String) -> Unit
) {
    var selectedMember by remember(members) { mutableStateOf(members.firstOrNull()) }
    val suggested = if (remainingPoolPesewas > 0L) remainingPoolPesewas else 0L
    var amountText by remember(suggested) {
        mutableStateOf(
            if (suggested > 0L) (suggested / 100L).toString() else ""
        )
    }
    var payoutDate by remember { mutableStateOf(CurrencyAndDateUtils.todayIso()) }
    var reason by remember { mutableStateOf("End-of-month member support") }
    var method by remember { mutableStateOf(PayoutMethod.MOMO) }
    var notes by remember { mutableStateOf("") }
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
            Text("Record Support Recipient", style = MaterialTheme.typography.headlineSmall)
            if (existingPayoutCount >= 2) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SemanticWarningBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Note: $existingPayoutCount recipients are already recorded for ${CurrencyAndDateUtils.formatDisplayMonth(monthKey)}. The group typically supports 1–2 members per month.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SemanticWarning,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Text("Select Beneficiary Member", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(members) { m ->
                    FilterChip(
                        selected = selectedMember?.id == m.id,
                        onClick = { selectedMember = m },
                        label = { Text(m.fullName, maxLines = 1) }
                    )
                }
            }
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; errorMsg = null },
                label = { Text("Support Amount (GH₵) *") },
                supportingText = {
                    if (remainingPoolPesewas > 0L) {
                        Text("Remaining pool: ${CurrencyAndDateUtils.formatGhs(remainingPoolPesewas)}")
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("payout_amount_input")
            )
            if (remainingPoolPesewas > 0L) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = { amountText = (remainingPoolPesewas / 100L).toString() },
                        label = { Text("Full Pool (${CurrencyAndDateUtils.formatGhsCompact(remainingPoolPesewas)})") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { amountText = (remainingPoolPesewas / 200L).toString() },
                        label = { Text("Half (${CurrencyAndDateUtils.formatGhsCompact(remainingPoolPesewas / 2)})") }
                    )
                }
            }
            OutlinedTextField(
                value = payoutDate,
                onValueChange = { payoutDate = it; errorMsg = null },
                label = { Text("Payout Date (YYYY-MM-DD) *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it; errorMsg = null },
                label = { Text("Reason / Occasion *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Text("Payment Method", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PayoutMethod.entries.forEach { pm ->
                    FilterChip(
                        selected = method == pm,
                        onClick = { method = pm },
                        label = { Text(pm.label) }
                    )
                }
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (errorMsg != null) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    val target = selectedMember
                    val parsed = CurrencyAndDateUtils.parseGhsToPesewas(amountText)
                    when {
                        target == null -> errorMsg = "Select a recipient member."
                        parsed == null || parsed <= 0L -> errorMsg = "Enter a valid amount greater than GH₵0."
                        !Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(payoutDate.trim()) -> errorMsg = "Use YYYY-MM-DD date format."
                        reason.trim().isEmpty() -> errorMsg = "Enter a short reason for support."
                        else -> onSave(target, parsed, payoutDate.trim(), reason.trim(), method, notes)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("payout_save_button")
            ) {
                Text("Save Support Payout")
            }
        }
    }
}
