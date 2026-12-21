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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.data.CurrencyAndDateUtils
import com.example.data.DueStatus
import com.example.data.Member
import com.example.data.MemberRole
import com.example.data.MemberStatus
import com.example.data.WeeklyDueRecord
import com.example.ui.components.MemberAvatar
import com.example.ui.components.SearchBarField
import com.example.ui.components.SectionEmptyState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.SemanticDanger
import com.example.ui.theme.SemanticDangerBg
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticSuccessBg
import com.example.ui.theme.SemanticWarning
import com.example.ui.theme.SemanticWarningBg

private enum class MemberFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    INACTIVE("Inactive")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MembersScreen(
    members: List<Member>,
    weeklyDues: List<WeeklyDueRecord>,
    isBusy: Boolean,
    onAddMember: (String, String, String, MemberRole, MemberStatus, Long, String, () -> Unit) -> Unit,
    onUpdateMember: (String, String, String, String, MemberRole, MemberStatus, String, () -> Unit) -> Unit,
    onDeleteMember: (Member, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(MemberFilter.ALL) }
    var showAddSheet by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<Member?>(null) }
    var viewingMember by remember { mutableStateOf<Member?>(null) }
    var deletingMember by remember { mutableStateOf<Member?>(null) }

    val filteredMembers = remember(members, searchQuery, filter) {
        members.filter { member ->
            val matchesFilter = when (filter) {
                MemberFilter.ALL -> true
                MemberFilter.ACTIVE -> member.status == MemberStatus.ACTIVE.name
                MemberFilter.INACTIVE -> member.status == MemberStatus.INACTIVE.name
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                member.fullName.lowercase().contains(q) ||
                member.memberCode.lowercase().contains(q) ||
                member.phone.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val activeCount = members.count { it.status == MemberStatus.ACTIVE.name }
    val totalSavings = members.sumOf { it.savingsBalancePesewas }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("add_member_fab")
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = "Register member")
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
                        text = "Members",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${members.size} registered · $activeCount active · ${CurrencyAndDateUtils.formatGhs(totalSavings)} total savings",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search by name, code, or phone",
                    testTag = "members_search_input"
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MemberFilter.entries.forEach { option ->
                        val count = when (option) {
                            MemberFilter.ALL -> members.size
                            MemberFilter.ACTIVE -> activeCount
                            MemberFilter.INACTIVE -> members.size - activeCount
                        }
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text("${option.label} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("member_filter_${option.name.lowercase()}")
                        )
                    }
                }
            }

            if (filteredMembers.isEmpty()) {
                item {
                    SectionEmptyState(
                        icon = Icons.Rounded.Groups,
                        title = if (members.isEmpty()) "No members registered yet" else "No matching members",
                        subtitle = if (members.isEmpty()) {
                            "Register your group members to begin tracking weekly Sunday dues, savings, and monthly support."
                        } else {
                            "Try adjusting your search text or status filter."
                        },
                        actionLabel = if (members.isEmpty()) "Register First Member" else null,
                        actionTestTag = "empty_register_member_button",
                        onAction = if (members.isEmpty()) ({ showAddSheet = true }) else null
                    )
                }
            } else {
                items(filteredMembers, key = { it.id }) { member ->
                    MemberCard(
                        member = member,
                        onClick = { viewingMember = member }
                    )
                }
            }
        }
    }

    if (showAddSheet || editingMember != null) {
        val suggestedCode = remember(members.size) {
            "MEM-${(members.size + 1).toString().padStart(3, '0')}"
        }
        MemberFormSheet(
            existing = editingMember,
            suggestedCode = suggestedCode,
            isBusy = isBusy,
            onDismiss = {
                showAddSheet = false
                editingMember = null
            },
            onSubmit = { name, phone, code, role, status, openingSavings, notes ->
                val target = editingMember
                if (target == null) {
                    onAddMember(name, phone, code, role, status, openingSavings, notes) {
                        showAddSheet = false
                    }
                } else {
                    onUpdateMember(target.id, name, phone, code, role, status, notes) {
                        editingMember = null
                        viewingMember = null
                    }
                }
            }
        )
    }

    viewingMember?.let { member ->
        val memberDues = remember(weeklyDues, member.id) {
            weeklyDues.filter { it.memberId == member.id }.take(5)
        }
        MemberDetailSheet(
            member = member,
            recentDues = memberDues,
            onDismiss = { viewingMember = null },
            onEdit = {
                editingMember = member
                viewingMember = null
            },
            onDelete = {
                deletingMember = member
                viewingMember = null
            }
        )
    }

    deletingMember?.let { member ->
        AlertDialog(
            onDismissRequest = { deletingMember = null },
            title = { Text("Remove Member?") },
            text = {
                Text(
                    "Are you sure you want to remove ${member.fullName} (${member.memberCode})? " +
                        "Their current savings balance of ${CurrencyAndDateUtils.formatGhs(member.savingsBalancePesewas)} will no longer appear in the member directory."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMember(member) { deletingMember = null }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingMember = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MemberCard(
    member: Member,
    onClick: () -> Unit
) {
    val active = member.status == MemberStatus.ACTIVE.name
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("member_card_${member.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MemberAvatar(
                name = member.fullName,
                containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = member.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = member.memberCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = MemberRole.fromRaw(member.roleTitle).label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (member.phone.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = member.phone,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = CurrencyAndDateUtils.formatGhs(member.savingsBalancePesewas),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                StatusBadge(
                    label = if (active) "Active" else "Inactive",
                    containerColor = if (active) SemanticSuccessBg else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (active) SemanticSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberDetailSheet(
    member: Member,
    recentDues: List<WeeklyDueRecord>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val active = member.status == MemberStatus.ACTIVE.name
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MemberAvatar(name = member.fullName, size = 54.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(member.fullName, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${member.memberCode} · ${MemberRole.fromRaw(member.roleTitle).label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(
                    label = if (active) "Active" else "Inactive",
                    containerColor = if (active) SemanticSuccessBg else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (active) SemanticSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (member.phone.isNotBlank()) {
                Text(
                    text = "Phone: ${member.phone}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FinancialRow("Net Savings Balance", CurrencyAndDateUtils.formatGhs(member.savingsBalancePesewas), highlight = true)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    FinancialRow("Total Dues Deposited", CurrencyAndDateUtils.formatGhs(member.totalDepositedPesewas))
                    FinancialRow("Monthly Support Contributed", CurrencyAndDateUtils.formatGhs(member.totalSupportContributedPesewas))
                    FinancialRow("Support Received", CurrencyAndDateUtils.formatGhs(member.totalSupportReceivedPesewas))
                }
            }

            if (member.notes.isNotBlank()) {
                Text(
                    text = "Notes: ${member.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (recentDues.isNotEmpty()) {
                Text("Recent Weekly Dues", style = MaterialTheme.typography.titleMedium)
                recentDues.forEach { due ->
                    val statusColors = when (DueStatus.fromRaw(due.status)) {
                        DueStatus.PAID -> SemanticSuccessBg to SemanticSuccess
                        DueStatus.PENDING -> SemanticWarningBg to SemanticWarning
                        DueStatus.EXEMPT -> SemanticDangerBg to SemanticDanger
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            CurrencyAndDateUtils.formatShortDate(due.sundayDate),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                CurrencyAndDateUtils.formatGhs(due.amountPesewas),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            StatusBadge(
                                label = DueStatus.fromRaw(due.status).label,
                                containerColor = statusColors.first,
                                contentColor = statusColors.second
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("member_delete_button")
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.size(6.dp))
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
                Button(
                    onClick = onEdit,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("member_edit_button")
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Edit")
                }
            }
        }
    }
}

@Composable
private fun FinancialRow(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (highlight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (highlight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberFormSheet(
    existing: Member?,
    suggestedCode: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, MemberRole, MemberStatus, Long, String) -> Unit
) {
    var fullName by remember(existing) { mutableStateOf(existing?.fullName ?: "") }
    var phone by remember(existing) { mutableStateOf(existing?.phone ?: "") }
    var memberCode by remember(existing) { mutableStateOf(existing?.memberCode ?: suggestedCode) }
    var role by remember(existing) { mutableStateOf(existing?.let { MemberRole.fromRaw(it.roleTitle) } ?: MemberRole.MEMBER) }
    var status by remember(existing) { mutableStateOf(existing?.let { MemberStatus.fromRaw(it.status) } ?: MemberStatus.ACTIVE) }
    var openingSavingsText by remember(existing) { mutableStateOf("0") }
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
            Text(
                text = if (existing == null) "Register New Member" else "Edit Member",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; errorMsg = null },
                label = { Text("Full Name *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("member_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = memberCode,
                    onValueChange = { memberCode = it; errorMsg = null },
                    label = { Text("Code *") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.9f).testTag("member_code_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.3f).testTag("member_phone_input")
                )
            }
            Text("Role", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MemberRole.entries) { item ->
                    FilterChip(
                        selected = role == item,
                        onClick = { role = item },
                        label = { Text(item.label) }
                    )
                }
            }
            Text("Status", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MemberStatus.entries.forEach { item ->
                    FilterChip(
                        selected = status == item,
                        onClick = { status = item },
                        label = { Text(item.label) }
                    )
                }
            }
            if (existing == null) {
                OutlinedTextField(
                    value = openingSavingsText,
                    onValueChange = { openingSavingsText = it; errorMsg = null },
                    label = { Text("Opening Savings Balance (GH₵)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("member_opening_savings_input")
                )
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Admin Notes") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (errorMsg != null) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val cleanName = fullName.trim()
                    val cleanCode = memberCode.trim()
                    val parsedOpening = if (existing == null) {
                        CurrencyAndDateUtils.parseGhsToPesewas(openingSavingsText.ifBlank { "0" })
                    } else 0L

                    when {
                        cleanName.length < 2 -> errorMsg = "Enter a valid full name (at least 2 characters)."
                        cleanCode.isEmpty() -> errorMsg = "Enter a member code."
                        parsedOpening == null -> errorMsg = "Enter a valid opening savings balance."
                        else -> onSubmit(cleanName, phone, cleanCode, role, status, parsedOpening, notes)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("member_save_button")
            ) {
                Text(if (existing == null) "Register Member" else "Save Changes")
            }
        }
    }
}
