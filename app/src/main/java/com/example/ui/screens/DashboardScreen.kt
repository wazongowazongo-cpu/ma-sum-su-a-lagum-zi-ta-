package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Announcement
import com.example.data.AnnouncementCategory
import com.example.data.CurrencyAndDateUtils
import com.example.data.DueStatus
import com.example.data.GroupSettings
import com.example.data.MeetingStatus
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.MonthlySupportCycle
import com.example.data.SundayMeeting
import com.example.data.SupportContribution
import com.example.data.SupportPayout
import com.example.data.WeeklyDueRecord
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionEmptyState
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Emerald900
import com.example.ui.theme.Emerald950
import com.example.ui.theme.Gold300
import com.example.ui.theme.Gold700
import com.example.ui.theme.SemanticDanger
import com.example.ui.theme.SemanticDangerBg
import com.example.ui.theme.SemanticInfo
import com.example.ui.theme.SemanticInfoBg
import com.example.ui.theme.SemanticSuccess
import com.example.ui.theme.SemanticSuccessBg
import com.example.ui.theme.SemanticWarning
import com.example.ui.theme.SemanticWarningBg

@Composable
fun DashboardScreen(
    settings: GroupSettings,
    members: List<Member>,
    weeklyDues: List<WeeklyDueRecord>,
    selectedSunday: String,
    selectedMonthKey: String,
    supportCycles: List<MonthlySupportCycle>,
    supportContributions: List<SupportContribution>,
    supportPayouts: List<SupportPayout>,
    meetings: List<SundayMeeting>,
    announcements: List<Announcement>,
    onNavigateToMembers: () -> Unit,
    onNavigateToDues: (openSupportTab: Boolean) -> Unit,
    onNavigateToMeetings: () -> Unit,
    onNavigateToAnnouncements: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeMembers = members.filter { it.status == MemberStatus.ACTIVE.name }
    val totalSavings = members.sumOf { it.savingsBalancePesewas }
    val totalLifetimeDeposited = members.sumOf { it.totalDepositedPesewas }

    val sundayDues = weeklyDues.filter { it.sundayDate == selectedSunday }
    val sundayPaidCount = sundayDues.count { it.status == DueStatus.PAID.name }
    val sundayCollected = sundayDues
        .filter { it.status == DueStatus.PAID.name }
        .sumOf { it.amountPesewas }
    val sundayPendingCount = (activeMembers.size - sundayPaidCount -
        sundayDues.count { it.status == DueStatus.EXEMPT.name }).coerceAtLeast(0)

    val monthContributions = supportContributions.filter { it.monthKey == selectedMonthKey }
    val monthCollected = monthContributions.sumOf { it.totalContributionPesewas }
        .coerceAtLeast(supportCycles.firstOrNull { it.monthKey == selectedMonthKey }?.totalCollectedPesewas ?: 0L)
    val monthPayouts = supportPayouts.filter { it.monthKey == selectedMonthKey }
    val monthDisbursed = monthPayouts.sumOf { it.amountPesewas }
    val monthRemaining = (monthCollected - monthDisbursed).coerceAtLeast(0L)

    val latestMeeting = meetings.firstOrNull { it.status == MeetingStatus.SCHEDULED.name } ?: meetings.firstOrNull()
    val recentAnnouncements = announcements.take(3)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = settings.groupName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Admin Dashboard · ${CurrencyAndDateUtils.formatDisplayMonth(selectedMonthKey)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("open_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Group settings",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Executive Hero Balance Card with custom generated woven emerald/gold banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_unity_banner),
                    contentDescription = "Group savings banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Emerald950.copy(alpha = 0.90f),
                                    Emerald900.copy(alpha = 0.78f),
                                    Emerald950.copy(alpha = 0.45f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp)
                ) {
                    Text(
                        text = "TOTAL GROUP SAVINGS",
                        style = MaterialTheme.typography.labelMedium,
                        color = Gold300
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = CurrencyAndDateUtils.formatGhs(totalSavings),
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Lifetime deposits: ${CurrencyAndDateUtils.formatGhs(totalLifetimeDeposited)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.80f)
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HeroMiniPill(
                            label = "Members",
                            value = "${activeMembers.size} active",
                            modifier = Modifier.weight(1f)
                        )
                        HeroMiniPill(
                            label = "Monthly Support",
                            value = CurrencyAndDateUtils.formatGhsCompact(monthCollected),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick Actions Strip
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.PersonAdd,
                        label = "Add Member",
                        testTag = "quick_add_member",
                        onClick = onNavigateToMembers
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        label = "Sunday Dues",
                        testTag = "quick_record_dues",
                        onClick = { onNavigateToDues(false) }
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.VolunteerActivism,
                        label = "Monthly Support",
                        testTag = "quick_monthly_support",
                        onClick = { onNavigateToDues(true) }
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.CalendarMonth,
                        label = "Meetings",
                        testTag = "quick_meetings",
                        onClick = onNavigateToMeetings
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.Campaign,
                        label = "Announce",
                        testTag = "quick_announcements",
                        onClick = onNavigateToAnnouncements
                    )
                }
            }
        }

        // 2x2 KPI Summary Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(
                        title = "Members",
                        value = members.size.toString(),
                        subtitle = "${activeMembers.size} active registered",
                        icon = Icons.Rounded.Groups,
                        onClick = onNavigateToMembers,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = "This Sunday",
                        value = CurrencyAndDateUtils.formatGhsCompact(sundayCollected),
                        subtitle = "$sundayPaidCount of ${activeMembers.size} paid",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        iconBg = SemanticSuccessBg,
                        iconTint = SemanticSuccess,
                        onClick = { onNavigateToDues(false) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(
                        title = "Support Pool",
                        value = CurrencyAndDateUtils.formatGhsCompact(monthRemaining),
                        subtitle = "${monthPayouts.size} / 2 supported",
                        icon = Icons.Rounded.VolunteerActivism,
                        iconBg = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = Gold700,
                        onClick = { onNavigateToDues(true) },
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = "Pending Dues",
                        value = sundayPendingCount.toString(),
                        subtitle = CurrencyAndDateUtils.formatShortDate(selectedSunday),
                        icon = Icons.Rounded.PendingActions,
                        iconBg = if (sundayPendingCount > 0) SemanticWarningBg else SemanticSuccessBg,
                        iconTint = if (sundayPendingCount > 0) SemanticWarning else SemanticSuccess,
                        onClick = { onNavigateToDues(false) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Weekly Dues Progress Ring Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onNavigateToDues(false) }
            ) {
                val ratio = if (activeMembers.isEmpty()) 0f else (sundayPaidCount.toFloat() / activeMembers.size).coerceIn(0f, 1f)
                val primaryColor = MaterialTheme.colorScheme.primary
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier.size(74.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                            val inset = 4.dp.toPx()
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - inset * 2, size.height - inset * 2),
                                style = stroke
                            )
                            if (ratio > 0f) {
                                drawArc(
                                    color = primaryColor,
                                    startAngle = -90f,
                                    sweepAngle = ratio * 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = Size(size.width - inset * 2, size.height - inset * 2),
                                    style = stroke
                                )
                            }
                        }
                        Text(
                            text = "${(ratio * 100).toInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Weekly Sunday Dues Progress",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = CurrencyAndDateUtils.formatDisplayDate(selectedSunday),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$sundayPaidCount paid · $sundayPendingCount pending · ${CurrencyAndDateUtils.formatGhs(sundayCollected)} collected",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Monthly Support Snapshot (clearly linking into Weekly Dues -> Monthly Support)
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onNavigateToDues(true) }
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Monthly Member Support",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusBadge(
                            label = CurrencyAndDateUtils.formatDisplayMonth(selectedMonthKey),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "GH₵100 deducted from savings + GH₵50 personal pocket (or from savings if absent).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Collected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                CurrencyAndDateUtils.formatGhs(monthCollected),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SemanticSuccess
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Disbursed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                CurrencyAndDateUtils.formatGhs(monthDisbursed),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Recipients", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${monthPayouts.size} of 1–2",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Latest / Upcoming Sunday Meeting
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Sunday Meetings",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(onClick = onNavigateToMeetings) {
                    Text("View all")
                }
            }
        }

        item {
            if (latestMeeting == null) {
                SectionEmptyState(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "No Sunday meetings scheduled",
                    subtitle = "Schedule your next Sunday meeting to track member attendance and minutes.",
                    actionLabel = "Go to Meetings",
                    onAction = onNavigateToMeetings
                )
            } else {
                val statusColors = when (MeetingStatus.fromRaw(latestMeeting.status)) {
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
                        .clickable { onNavigateToMeetings() }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = CurrencyAndDateUtils.formatDisplayDate(latestMeeting.meetingDate),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            StatusBadge(
                                label = MeetingStatus.fromRaw(latestMeeting.status).label,
                                containerColor = statusColors.first,
                                contentColor = statusColors.second
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = latestMeeting.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (latestMeeting.location.isNotBlank()) {
                            Text(
                                text = latestMeeting.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Present: ${latestMeeting.presentCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SemanticSuccess
                            )
                            Text(
                                text = "Absent: ${latestMeeting.absentCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SemanticDanger
                            )
                            Text(
                                text = "Excused: ${latestMeeting.excusedCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SemanticWarning
                            )
                        }
                    }
                }
            }
        }

        // Important Updates / Announcements
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Important Updates",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(onClick = onNavigateToAnnouncements) {
                    Text("View all")
                }
            }
        }

        if (recentAnnouncements.isEmpty()) {
            item {
                SectionEmptyState(
                    icon = Icons.Rounded.Campaign,
                    title = "No announcements yet",
                    subtitle = "Post important news about dues, Sunday meetings, or monthly support.",
                    actionLabel = "Post Announcement",
                    onAction = onNavigateToAnnouncements
                )
            }
        } else {
            items(recentAnnouncements.size) { idx ->
                val item = recentAnnouncements[idx]
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (item.pinned) 1.5.dp else 1.dp,
                        color = if (item.pinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigateToAnnouncements() }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusBadge(
                                label = AnnouncementCategory.fromRaw(item.category).label,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (item.pinned) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = "Pinned",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = CurrencyAndDateUtils.formatRelativeTime(item.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMiniPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
