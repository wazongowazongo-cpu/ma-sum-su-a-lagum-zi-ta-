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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.CurrencyAndDateUtils
import com.example.data.DueStatus
import com.example.data.GroupSettings
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.MonthlySupportCycle
import com.example.data.PaymentMethod
import com.example.data.PayoutMethod
import com.example.data.SundayMeeting
import com.example.data.SupportContribution
import com.example.data.SupportPayout
import com.example.data.WeeklyDueRecord
import com.example.ui.components.DateStepperBar
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SectionEmptyState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.SemanticDanger
import com.example.ui.theme.SemanticDangerBg
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticSuccessBg
import com.example.ui.theme.SemanticWarning
import com.example.ui.theme.SemanticWarningBg

@Composable
fun WeeklyDuesScreen(
    settings: GroupSettings,
    members: List<Member>,
    weeklyDues: List<WeeklyDueRecord>,
    selectedSunday: String,
    selectedMonthKey: String,
    supportCycles: List<MonthlySupportCycle>,
    supportContributions: List<SupportContribution>,
    supportPayouts: List<SupportPayout>,
    meetings: List<SundayMeeting>,
    attendance: List<AttendanceRecord>,
    activeSubTab: Int, // 0 = Weekly Savings, 1 = Monthly Support
    onSubTabChange: (Int) -> Unit,
    isBusy: Boolean,
    onShiftSunday: (Int) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onRecordWeeklyDue: (Member, String, Long, DueStatus, PaymentMethod, String, WeeklyDueRecord?, () -> Unit) -> Unit,
    onMarkAllPaid: (List<Member>, Map<String, WeeklyDueRecord>, String, Long, PaymentMethod) -> Unit,
    onRecordSupportContribution: (Member, String, Boolean, String, SupportContribution?, MonthlySupportCycle?, () -> Unit) -> Unit,
    onRunSupportBatch: (List<Member>, Map<String, SupportContribution>, Set<String>, String, MonthlySupportCycle?, () -> Unit) -> Unit,
    onRecordSupportPayout: (Member, String, Long, String, String, PayoutMethod, String, MonthlySupportCycle?, () -> Unit) -> Unit,
    onDeleteSupportPayout: (SupportPayout, Member?, MonthlySupportCycle?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(
                    text = "Weekly Dues",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Sunday savings & monthly member support system",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeSubTab == 0,
                    onClick = { onSubTabChange(0) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Rounded.AccountBalanceWallet, null, Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("dues_subtab_weekly")
                ) {
                    Text("Weekly Savings", maxLines = 1)
                }
                SegmentedButton(
                    selected = activeSubTab == 1,
                    onClick = { onSubTabChange(1) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Rounded.VolunteerActivism, null, Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("dues_subtab_support")
                ) {
                    Text("Monthly Support", maxLines = 1)
                }
            }
        }

        if (activeSubTab == 0) {
            WeeklySavingsTabContent(
                settings = settings,
                members = members,
                weeklyDues = weeklyDues,
                selectedSunday = selectedSunday,
                isBusy = isBusy,
                onShiftSunday = onShiftSunday,
                onRecordWeeklyDue = onRecordWeeklyDue,
                onMarkAllPaid = onMarkAllPaid
            )
        } else {
            MonthlySupportPanel(
                members = members,
                selectedMonthKey = selectedMonthKey,
                supportCycles = supportCycles,
                supportContributions = supportContributions,
                supportPayouts = supportPayouts,
                meetings = meetings,
                attendance = attendance,
                isBusy = isBusy,
                onShiftMonth = onShiftMonth,
                onRecordSupportContribution = onRecordSupportContribution,
                onRunSupportBatch = onRunSupportBatch,
                onRecordSupportPayout = onRecordSupportPayout,
                onDeleteSupportPayout = onDeleteSupportPayout
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeeklySavingsTabContent(
    settings: GroupSettings,
    members: List<Member>,
    weeklyDues: List<WeeklyDueRecord>,
    selectedSunday: String,
    isBusy: Boolean,
    onShiftSunday: (Int) -> Unit,
    onRecordWeeklyDue: (Member, String, Long, DueStatus, PaymentMethod, String, WeeklyDueRecord?, () -> Unit) -> Unit,
    onMarkAllPaid: (List<Member>, Map<String, WeeklyDueRecord>, String, Long, PaymentMethod) -> Unit
) {
    val activeMembers = remember(members) {
        members.filter { it.status == MemberStatus.ACTIVE.name }
    }
    val dueByMemberId = remember(weeklyDues, selectedSunday) {
        weeklyDues.filter { it.sundayDate == selectedSunday }.associateBy { it.memberId }
    }
    val paidCount = activeMembers.count { dueByMemberId[it.id]?.status == DueStatus.PAID.name }
    val exemptCount = activeMembers.count { dueByMemberId[it.id]?.status == DueStatus.EXEMPT.name }
    val pendingCount = (activeMembers.size - paidCount - exemptCount).coerceAtLeast(0)
    val collected = dueByMemberId.values
        .filter { it.status == DueStatus.PAID.name }
        .sumOf { it.amountPesewas }
    val progress = if (activeMembers.isEmpty()) 0f else (paidCount.toFloat() / activeMembers.size).coerceIn(0f, 1f)

    var selectedMember by remember { mutableStateOf<Member?>(null) }
    var showBulkDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DateStepperBar(
                label = CurrencyAndDateUtils.formatDisplayDate(selectedSunday),
                subtitle = "Sunday Collection Register",
                onPrev = { onShiftSunday(-1) },
                onNext = { onShiftSunday(1) },
                prevTag = "sunday_prev_button",
                nextTag = "sunday_next_button"
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                text = "Collected This Sunday",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyAndDateUtils.formatGhs(collected),
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Standard Rate",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StatusBadge(
                                label = CurrencyAndDateUtils.formatGhs(settings.defaultWeeklyDuePesewas),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("$paidCount Paid", style = MaterialTheme.typography.labelMedium, color = SemanticSuccess)
                        Text("$pendingCount Pending", style = MaterialTheme.typography.labelMedium, color = SemanticWarning)
                        Text("$exemptCount Exempt", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (pendingCount > 0) {
                        OutlinedButton(
                            onClick = { showBulkDialog = true },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("mark_all_dues_paid_button")
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Mark All Pending ($pendingCount) as Paid")
                        }
                    }
                }
            }
        }

        if (activeMembers.isEmpty()) {
            item {
                SectionEmptyState(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "No active members yet",
                    subtitle = "Register active members in the Members section to record weekly Sunday dues."
                )
            }
        } else {
            items(activeMembers, key = { it.id }) { member ->
                val record = dueByMemberId[member.id]
                val status = record?.let { DueStatus.fromRaw(it.status) } ?: DueStatus.PENDING
                val badgeColors = when (status) {
                    DueStatus.PAID -> SemanticSuccessBg to SemanticSuccess
                    DueStatus.PENDING -> SemanticWarningBg to SemanticWarning
                    DueStatus.EXEMPT -> SemanticDangerBg to SemanticDanger
                }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { selectedMember = member }
                        .testTag("weekly_due_row_${member.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MemberAvatar(name = member.fullName)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.fullName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Savings: ${CurrencyAndDateUtils.formatGhs(member.savingsBalancePesewas)}" +
                                    if (record != null && status == DueStatus.PAID) {
                                        " · ${PaymentMethod.fromRaw(record.paymentMethod).label}"
                                    } else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = CurrencyAndDateUtils.formatGhs(record?.amountPesewas ?: settings.defaultWeeklyDuePesewas),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StatusBadge(
                                label = status.label,
                                containerColor = badgeColors.first,
                                contentColor = badgeColors.second
                            )
                        }
                    }
                }
            }
        }
    }

    selectedMember?.let { member ->
        val existing = dueByMemberId[member.id]
        RecordDueSheet(
            member = member,
            sundayDate = selectedSunday,
            defaultAmountPesewas = settings.defaultWeeklyDuePesewas,
            existing = existing,
            isBusy = isBusy,
            onDismiss = { selectedMember = null },
            onSave = { amount, status, method, notes ->
                onRecordWeeklyDue(member, selectedSunday, amount, status, method, notes, existing) {
                    selectedMember = null
                }
            }
        )
    }

    if (showBulkDialog) {
        BulkDuesDialog(
            pendingCount = pendingCount,
            sundayDate = selectedSunday,
            defaultAmountPesewas = settings.defaultWeeklyDuePesewas,
            onDismiss = { showBulkDialog = false },
            onConfirm = { amount, method ->
                onMarkAllPaid(activeMembers, dueByMemberId, selectedSunday, amount, method)
                showBulkDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordDueSheet(
    member: Member,
    sundayDate: String,
    defaultAmountPesewas: Long,
    existing: WeeklyDueRecord?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long, DueStatus, PaymentMethod, String) -> Unit
) {
    val startPesewas = existing?.amountPesewas ?: defaultAmountPesewas
    var amountText by remember(existing, defaultAmountPesewas) {
        mutableStateOf(
            if (startPesewas % 100L == 0L) (startPesewas / 100L).toString()
            else String.format(java.util.Locale.US, "%.2f", startPesewas / 100.0)
        )
    }
    var status by remember(existing) {
        mutableStateOf(existing?.let { DueStatus.fromRaw(it.status) } ?: DueStatus.PAID)
    }
    var method by remember(existing) {
        mutableStateOf(
            existing?.let {
                val parsed = PaymentMethod.fromRaw(it.paymentMethod)
                if (parsed == PaymentMethod.NONE) PaymentMethod.CASH else parsed
            } ?: PaymentMethod.CASH
        )
    }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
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
            Text(member.fullName, style = MaterialTheme.typography.headlineSmall)
            Text(
                "Sunday Dues · ${CurrencyAndDateUtils.formatDisplayDate(sundayDate)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Current savings balance: ${CurrencyAndDateUtils.formatGhs(member.savingsBalancePesewas)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Text("Payment Status", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DueStatus.entries.forEach { option ->
                    FilterChip(
                        selected = status == option,
                        onClick = { status = option },
                        label = { Text(option.label) }
                    )
                }
            }
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; errorMsg = null },
                label = { Text("Amount (GH₵)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("due_amount_input")
            )
            if (status == DueStatus.PAID) {
                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(PaymentMethod.CASH, PaymentMethod.MOMO, PaymentMethod.BANK).forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(pm.label) }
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
            if (errorMsg != null) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    val parsed = CurrencyAndDateUtils.parseGhsToPesewas(amountText)
                    if (parsed == null) {
                        errorMsg = "Enter a valid GH₵ amount."
                    } else {
                        onSave(parsed, status, method, notes)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("due_save_button")
            ) {
                Text("Save Weekly Due")
            }
        }
    }
}

@Composable
private fun BulkDuesDialog(
    pendingCount: Int,
    sundayDate: String,
    defaultAmountPesewas: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long, PaymentMethod) -> Unit
) {
    var amountText by remember {
        mutableStateOf(
            if (defaultAmountPesewas % 100L == 0L) (defaultAmountPesewas / 100L).toString()
            else String.format(java.util.Locale.US, "%.2f", defaultAmountPesewas / 100.0)
        )
    }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mark $pendingCount Members Paid") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Record Sunday dues for ${CurrencyAndDateUtils.formatShortDate(sundayDate)} and add to each member's savings balance.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("Amount per member (GH₵)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PaymentMethod.CASH, PaymentMethod.MOMO, PaymentMethod.BANK).forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(pm.label, maxLines = 1) }
                        )
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = CurrencyAndDateUtils.parseGhsToPesewas(amountText)
                    if (parsed == null || parsed <= 0L) {
                        errorMsg = "Enter a valid amount greater than GH₵0."
                    } else {
                        onConfirm(parsed, method)
                    }
                }
            ) { Text("Confirm") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
