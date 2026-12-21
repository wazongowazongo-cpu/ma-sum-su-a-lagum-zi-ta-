package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Announcement
import com.example.data.AnnouncementCategory
import com.example.data.CurrencyAndDateUtils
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
fun AnnouncementsScreen(
    announcements: List<Announcement>,
    groupName: String,
    isBusy: Boolean,
    onSaveAnnouncement: (String?, String, String, AnnouncementCategory, Boolean, () -> Unit) -> Unit,
    onTogglePin: (Announcement) -> Unit,
    onDeleteAnnouncement: (Announcement) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf<AnnouncementCategory?>(null) }
    var showComposer by remember { mutableStateOf(false) }
    var editingAnnouncement by remember { mutableStateOf<Announcement?>(null) }
    var deletingAnnouncement by remember { mutableStateOf<Announcement?>(null) }

    val filtered = remember(announcements, selectedCategory) {
        if (selectedCategory == null) announcements
        else announcements.filter { it.category == selectedCategory!!.name }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showComposer = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("add_announcement_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create announcement")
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
                        text = "Announcements",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Create and share updates with all group members",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All (${announcements.size})") }
                        )
                    }
                    items(AnnouncementCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    SectionEmptyState(
                        icon = Icons.Rounded.Campaign,
                        title = if (announcements.isEmpty()) "No announcements posted" else "No updates in this category",
                        subtitle = "Share important notices about Sunday meetings, dues reminders, or monthly member support.",
                        actionLabel = if (announcements.isEmpty()) "Create Announcement" else null,
                        actionTestTag = "empty_create_announcement_button",
                        onAction = if (announcements.isEmpty()) ({ showComposer = true }) else null
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val cat = AnnouncementCategory.fromRaw(item.category)
                    val badgeColors = when (cat) {
                        AnnouncementCategory.GENERAL -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                        AnnouncementCategory.DUES -> SemanticSuccessBg to SemanticSuccess
                        AnnouncementCategory.SUPPORT -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                        AnnouncementCategory.MEETING -> SemanticInfoBg to SemanticInfo
                        AnnouncementCategory.URGENT -> SemanticDangerBg to SemanticDanger
                    }
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = if (item.pinned) 1.5.dp else 1.dp,
                            color = if (item.pinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatusBadge(
                                    label = cat.label,
                                    containerColor = badgeColors.first,
                                    contentColor = badgeColors.second
                                )
                                if (item.pinned) {
                                    StatusBadge(
                                        label = "Pinned",
                                        containerColor = SemanticWarningBg,
                                        contentColor = SemanticWarning
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = CurrencyAndDateUtils.formatRelativeTime(item.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "By ${item.authorName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onTogglePin(item) },
                                    modifier = Modifier.testTag("announcement_pin_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = if (item.pinned) "Unpin announcement" else "Pin announcement",
                                        tint = if (item.pinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val shareText = buildString {
                                            appendLine("[$groupName] ${item.title}")
                                            appendLine()
                                            appendLine(item.body)
                                            appendLine()
                                            append("— ${item.authorName}")
                                        }
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, item.title)
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Share announcement"))
                                    },
                                    modifier = Modifier.testTag("announcement_share_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share announcement",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(onClick = { editingAnnouncement = item }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit announcement",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(onClick = { deletingAnnouncement = item }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete announcement",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showComposer || editingAnnouncement != null) {
        AnnouncementComposerSheet(
            existing = editingAnnouncement,
            isBusy = isBusy,
            onDismiss = {
                showComposer = false
                editingAnnouncement = null
            },
            onSave = { title, body, category, pinned ->
                onSaveAnnouncement(editingAnnouncement?.id, title, body, category, pinned) {
                    showComposer = false
                    editingAnnouncement = null
                }
            }
        )
    }

    deletingAnnouncement?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingAnnouncement = null },
            title = { Text("Delete Announcement?") },
            text = { Text("Remove \"${item.title}\" permanently?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAnnouncement(item)
                        deletingAnnouncement = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingAnnouncement = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnnouncementComposerSheet(
    existing: Announcement?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, AnnouncementCategory, Boolean) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var body by remember(existing) { mutableStateOf(existing?.body ?: "") }
    var category by remember(existing) {
        mutableStateOf(existing?.let { AnnouncementCategory.fromRaw(it.category) } ?: AnnouncementCategory.GENERAL)
    }
    var pinned by remember(existing) { mutableStateOf(existing?.pinned ?: false) }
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
                text = if (existing == null) "New Announcement" else "Edit Announcement",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorMsg = null },
                label = { Text("Headline *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("announcement_title_input")
            )
            Text("Category", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AnnouncementCategory.entries) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
            OutlinedTextField(
                value = body,
                onValueChange = { body = it; errorMsg = null },
                label = { Text("Message *") },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("announcement_body_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Pin to top", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Highlight on Dashboard and Announcements feed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = pinned, onCheckedChange = { pinned = it })
            }
            if (errorMsg != null) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = {
                    when {
                        title.trim().length < 2 -> errorMsg = "Enter a headline of at least 2 characters."
                        body.trim().length < 2 -> errorMsg = "Enter a message of at least 2 characters."
                        else -> onSave(title.trim(), body.trim(), category, pinned)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("announcement_save_button")
            ) {
                Text(if (existing == null) "Post Announcement" else "Save Changes")
            }
        }
    }
}
