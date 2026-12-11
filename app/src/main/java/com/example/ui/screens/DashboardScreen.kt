package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppUsageSummary
import com.example.data.model.DashboardPeriod
import com.example.data.model.DashboardUiState
import com.example.data.model.SessionWithApp
import com.example.ui.components.AppIconView
import com.example.ui.components.AppUsageRowItem
import com.example.ui.components.CyberCard
import com.example.ui.components.DailyBarChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HourlyActivityStrip
import com.example.ui.components.HourlyBarChart
import com.example.ui.components.MetricMiniTile
import com.example.ui.components.MonthlyAreaChart
import com.example.ui.components.PermissionGateCard
import com.example.ui.components.RadialScreenTimeGauge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CardSurfaceElevated
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.PurpleContainer
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.util.TimeFormatters
import java.util.Locale

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onSelectPeriod: (DashboardPeriod) -> Unit,
    onGrantPermission: () -> Unit,
    onSyncNow: () -> Unit,
    onAppClick: (String) -> Unit,
    onViewAllApps: () -> Unit,
    onOpenTimeline: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        val isWide = maxWidth >= 640.dp
        val contentPaddingH = if (isWide) 24.dp else 16.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = contentPaddingH,
                end = contentPaddingH,
                top = 8.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "header") {
                DashboardTopBar(
                    hasPermission = state.hasUsagePermission,
                    isSyncing = state.isSyncing,
                    onStatusClick = {
                        if (!state.hasUsagePermission) onGrantPermission() else onSyncNow()
                    },
                    onSyncClick = onSyncNow,
                    modifier = Modifier.statusBarsPadding()
                )
            }

            if (!state.hasUsagePermission) {
                item(key = "permission_gate") {
                    PermissionGateCard(
                        onGrantClick = onGrantPermission,
                        onRefreshClick = onSyncNow,
                        isSyncing = state.isSyncing
                    )
                }
            }

            item(key = "period_selector") {
                PeriodSegmentedBar(
                    selected = state.selectedPeriod,
                    onSelect = onSelectPeriod
                )
            }

            item(key = "hero_hud") {
                HeroScreenTimeCard(
                    state = state,
                    isWide = isWide
                )
            }

            item(key = "trend_chart") {
                UsageTrendChartCard(state = state)
            }

            if (state.mostUsedApps.isNotEmpty() || state.leastUsedApps.isNotEmpty()) {
                item(key = "most_least") {
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            HighlightAppsCard(
                                title = stringResource(R.string.section_most_used),
                                subtitle = "Top foreground time",
                                icon = Icons.Rounded.Bolt,
                                accentColor = HyperCyan,
                                apps = state.mostUsedApps,
                                onAppClick = onAppClick,
                                modifier = Modifier.weight(1f)
                            )
                            HighlightAppsCard(
                                title = stringResource(R.string.section_least_used),
                                subtitle = "Shortest active usage",
                                icon = Icons.Rounded.HourglassBottom,
                                accentColor = NeonViolet,
                                apps = state.leastUsedApps,
                                onAppClick = onAppClick,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            HighlightAppsCard(
                                title = stringResource(R.string.section_most_used),
                                subtitle = "Highest foreground screen time",
                                icon = Icons.Rounded.Bolt,
                                accentColor = HyperCyan,
                                apps = state.mostUsedApps,
                                onAppClick = onAppClick
                            )
                            HighlightAppsCard(
                                title = stringResource(R.string.section_least_used),
                                subtitle = "Lowest non-zero screen time",
                                icon = Icons.Rounded.HourglassBottom,
                                accentColor = NeonViolet,
                                apps = state.leastUsedApps,
                                onAppClick = onAppClick
                            )
                        }
                    }
                }
            }

            item(key = "timeline_preview") {
                TimelinePreviewCard(
                    state = state,
                    onOpenTimeline = onOpenTimeline,
                    onAppClick = onAppClick
                )
            }

            item(key = "usage_ranking") {
                UsageRankingCard(
                    state = state,
                    onAppClick = onAppClick,
                    onViewAllApps = onViewAllApps
                )
            }

            item(key = "sync_footer") {
                SyncStatusFooter(state = state)
            }
        }
    }
}

@Composable
private fun DashboardTopBar(
    hasPermission: Boolean,
    isSyncing: Boolean,
    onStatusClick: () -> Unit,
    onSyncClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spinTransition = rememberInfiniteTransition(label = "sync_spin")
    val rotation by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sync_icon_rotation"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_danzzy_emblem_1796975736492),
                contentDescription = stringResource(R.string.cd_brand_emblem),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(listOf(ElectricPurple, HyperCyan)),
                        shape = RoundedCornerShape(11.dp)
                    )
            )
            Column {
                Text(
                    text = stringResource(R.string.brand_wordmark),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        letterSpacing = 1.8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = stringResource(R.string.brand_subtitle),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                    color = HyperCyan,
                    maxLines = 1
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val (label, bg, fg) = when {
                isSyncing -> Triple(stringResource(R.string.status_syncing), CyanContainer, HyperCyan)
                hasPermission -> Triple(stringResource(R.string.status_live), EmeraldContainer, EmeraldPulse)
                else -> Triple(stringResource(R.string.status_locked), CrimsonContainer, CrimsonAlert)
            }
            StatusPill(
                text = label,
                containerColor = bg,
                contentColor = fg,
                leadingDotColor = fg,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onStatusClick)
                    .testTag("dashboard_status_pill")
            )

            IconButton(
                onClick = onSyncClick,
                enabled = !isSyncing,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("dashboard_sync_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_sync_now),
                    tint = if (isSyncing) HyperCyan else TextSecondary,
                    modifier = Modifier.rotate(if (isSyncing) rotation else 0f)
                )
            }
        }
    }
}

@Composable
private fun PeriodSegmentedBar(
    selected: DashboardPeriod,
    onSelect: (DashboardPeriod) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurface)
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DashboardPeriod.entries.forEach { period ->
            val isSelected = period == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (isSelected) {
                            Modifier
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            ElectricPurple.copy(alpha = 0.88f),
                                            DeepPurple.copy(alpha = 0.92f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    brush = Brush.horizontalGradient(listOf(NeonViolet, HyperCyan)),
                                    shape = RoundedCornerShape(10.dp)
                                )
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onSelect(period) }
                    .testTag("period_tab_${period.name.lowercase(Locale.US)}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = period.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) Color.White else TextSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun HeroScreenTimeCard(
    state: DashboardUiState,
    isWide: Boolean
) {
    val (caption, goalMinutesScaled, goalCaption) = when (state.selectedPeriod) {
        DashboardPeriod.TODAY -> Triple(
            stringResource(R.string.period_today),
            state.dailyGoalMinutes,
            "Goal ${TimeFormatters.formatGoalHours(state.dailyGoalMinutes)}"
        )
        DashboardPeriod.WEEKLY -> Triple(
            "7-Day Total",
            state.dailyGoalMinutes * 7,
            "7d Budget"
        )
        DashboardPeriod.MONTHLY -> Triple(
            "30-Day Total",
            state.dailyGoalMinutes * 30,
            "30d Budget"
        )
    }
    val goalMs = goalMinutesScaled.toLong() * 60_000L
    val archivedNote = if (state.catalogCounts.uninstalled > 0) {
        "${state.catalogCounts.uninstalled} archived"
    } else {
        "${state.catalogCounts.total} cataloged"
    }

    CyberCard(
        modifier = Modifier.fillMaxWidth(),
        accentBorder = true,
        containerColor = CardSurface,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_cyber_hero_bg_1796975736502),
                contentDescription = stringResource(R.string.cd_hero_backdrop),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.55f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                CardSurface.copy(alpha = 0.25f),
                                CardSurface.copy(alpha = 0.78f),
                                CardSurface.copy(alpha = 0.96f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (state.selectedPeriod) {
                            DashboardPeriod.TODAY -> stringResource(R.string.dashboard_screen_time_today)
                            DashboardPeriod.WEEKLY -> stringResource(R.string.dashboard_screen_time_weekly)
                            DashboardPeriod.MONTHLY -> stringResource(R.string.dashboard_screen_time_monthly)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = state.periodDateLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        RadialScreenTimeGauge(
                            durationMs = state.selectedPeriodTotalMs,
                            goalMs = goalMs,
                            caption = caption,
                            goalCaption = goalCaption,
                            diameter = 204.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MetricMiniTile(
                                    label = if (state.selectedPeriod == DashboardPeriod.WEEKLY) {
                                        stringResource(R.string.kpi_today_total)
                                    } else {
                                        stringResource(R.string.kpi_weekly_total)
                                    },
                                    value = TimeFormatters.formatDurationHoursMinutes(
                                        if (state.selectedPeriod == DashboardPeriod.WEEKLY) {
                                            state.todayTotalMs
                                        } else {
                                            state.weeklyTotalMs
                                        }
                                    ),
                                    accentColor = HyperCyan,
                                    sublabel = if (state.selectedPeriod == DashboardPeriod.WEEKLY) "Active today" else "Last 7 days",
                                    modifier = Modifier.weight(1f)
                                )
                                MetricMiniTile(
                                    label = stringResource(R.string.kpi_app_opens),
                                    value = state.selectedPeriodOpens.toString(),
                                    accentColor = NeonViolet,
                                    sublabel = "Launches",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            MetricMiniTile(
                                label = stringResource(R.string.kpi_tracked_apps),
                                value = "${state.activeAppsInPeriod} used",
                                accentColor = EmeraldPulse,
                                sublabel = "$archivedNote · ${state.catalogCounts.hidden} hidden",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    RadialScreenTimeGauge(
                        durationMs = state.selectedPeriodTotalMs,
                        goalMs = goalMs,
                        caption = caption,
                        goalCaption = goalCaption,
                        diameter = 204.dp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricMiniTile(
                            label = if (state.selectedPeriod == DashboardPeriod.WEEKLY) {
                                "Today"
                            } else {
                                "Weekly"
                            },
                            value = TimeFormatters.formatDurationHoursMinutes(
                                if (state.selectedPeriod == DashboardPeriod.WEEKLY) {
                                    state.todayTotalMs
                                } else {
                                    state.weeklyTotalMs
                                }
                            ),
                            accentColor = HyperCyan,
                            sublabel = if (state.selectedPeriod == DashboardPeriod.WEEKLY) "Today" else "7 days",
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniTile(
                            label = "Opens",
                            value = state.selectedPeriodOpens.toString(),
                            accentColor = NeonViolet,
                            sublabel = "Sessions",
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniTile(
                            label = "Active",
                            value = state.activeAppsInPeriod.toString(),
                            accentColor = EmeraldPulse,
                            sublabel = archivedNote,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageTrendChartCard(state: DashboardUiState) {
    val (title, subtitle, icon) = when (state.selectedPeriod) {
        DashboardPeriod.TODAY -> Triple(
            stringResource(R.string.section_hourly_activity),
            "Tap any hour slot to view peak app",
            Icons.Rounded.BarChart
        )
        DashboardPeriod.WEEKLY -> Triple(
            stringResource(R.string.section_daily_breakdown),
            "Rolling 7-day screen time & average",
            Icons.Rounded.BarChart
        )
        DashboardPeriod.MONTHLY -> Triple(
            stringResource(R.string.section_monthly_trend),
            "Rolling 30-day permanent Room log",
            Icons.Rounded.ShowChart
        )
    }

    CyberCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = title,
            subtitle = subtitle,
            icon = icon,
            iconTint = ElectricPurple
        )
        Spacer(modifier = Modifier.height(14.dp))
        AnimatedContent(
            targetState = state.selectedPeriod,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
            label = "chart_period_transition"
        ) { period ->
            when (period) {
                DashboardPeriod.TODAY -> HourlyBarChart(points = state.hourlyToday)
                DashboardPeriod.WEEKLY -> DailyBarChart(points = state.weeklyTrend)
                DashboardPeriod.MONTHLY -> MonthlyAreaChart(points = state.monthlyTrend)
            }
        }
    }
}

@Composable
private fun HighlightAppsCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    apps: List<AppUsageSummary>,
    onAppClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    CyberCard(modifier = modifier.fillMaxWidth()) {
        SectionHeader(
            title = title,
            subtitle = subtitle,
            icon = icon,
            iconTint = accentColor
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (apps.isEmpty()) {
            Text(
                text = "No usage recorded yet for this period.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            apps.forEachIndexed { idx, summary ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAppClick(summary.app.packageName) }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppIconView(
                        packageName = summary.app.packageName,
                        appName = summary.app.appName,
                        cachedIconPath = summary.app.iconPath,
                        isInstalled = summary.app.isInstalled,
                        isVisibilityRestricted = summary.app.isVisibilityRestricted,
                        size = 38.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = summary.app.appName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!summary.app.isInstalled) {
                                StatusPill(
                                    text = "UNINSTALLED",
                                    containerColor = AmberContainer,
                                    contentColor = SignalAmber
                                )
                            }
                        }
                        Text(
                            text = TimeFormatters.formatOpensLabel(
                                summary.periodLaunchCount,
                                summary.isEstimatedLaunches
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    Text(
                        text = TimeFormatters.formatDurationHoursMinutes(summary.periodTimeMs),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (summary.app.isInstalled) accentColor else SignalAmber,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                if (idx < apps.lastIndex) {
                    HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)
                }
            }
        }
    }
}

@Composable
private fun TimelinePreviewCard(
    state: DashboardUiState,
    onOpenTimeline: () -> Unit,
    onAppClick: (String) -> Unit
) {
    CyberCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = stringResource(R.string.section_today_timeline),
            subtitle = "24-hour distribution & latest sessions",
            icon = Icons.Rounded.Schedule,
            iconTint = HyperCyan,
            actionLabel = stringResource(R.string.action_full_timeline),
            actionTestTag = "dashboard_full_timeline_button",
            onActionClick = onOpenTimeline
        )
        Spacer(modifier = Modifier.height(12.dp))
        HourlyActivityStrip(
            points = state.hourlyToday,
            selectedHour = null,
            onHourTap = { onOpenTimeline() }
        )
        if (state.recentTodaySessions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            state.recentTodaySessions.forEachIndexed { idx, item ->
                CompactTimelineRow(
                    item = item,
                    onClick = { onAppClick(item.session.packageName) }
                )
                if (idx < state.recentTodaySessions.lastIndex) {
                    HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)
                }
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (state.hasUsagePermission) {
                    "Foreground app sessions captured today will appear here."
                } else {
                    "Grant Usage Access above to populate today's session timeline."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun CompactTimelineRow(
    item: SessionWithApp,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (item.isUninstalled) SignalAmber else HyperCyan)
        )
        AppIconView(
            packageName = item.session.packageName,
            appName = item.displayName,
            cachedIconPath = item.app?.iconPath,
            isInstalled = !item.isUninstalled,
            isVisibilityRestricted = item.app?.isVisibilityRestricted == true,
            size = 32.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${TimeFormatters.formatClockTime(item.session.startTimeMs)} – ${TimeFormatters.formatClockTime(item.session.endTimeMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
        StatusPill(
            text = TimeFormatters.formatDurationDetailed(item.session.durationMs),
            containerColor = PurpleContainer.copy(alpha = 0.85f),
            contentColor = NeonViolet
        )
    }
}

@Composable
private fun UsageRankingCard(
    state: DashboardUiState,
    onAppClick: (String) -> Unit,
    onViewAllApps: () -> Unit
) {
    val maxMs = state.rankedApps.firstOrNull()?.periodTimeMs ?: 0L
    CyberCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = stringResource(R.string.section_usage_ranking),
            subtitle = if (state.includeSystemApps) "User, system & archived apps" else "User & archived apps",
            icon = Icons.Rounded.Leaderboard,
            iconTint = ElectricPurple,
            actionLabel = stringResource(R.string.action_view_all_apps),
            actionTestTag = "dashboard_view_all_apps_button",
            onActionClick = onViewAllApps
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (state.rankedApps.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.Leaderboard,
                title = "No usage data yet",
                body = if (state.hasUsagePermission) {
                    "No recorded foreground app usage in this window yet. Open apps normally and pull/tap Sync, or browse all ${state.catalogCounts.total} detected apps."
                } else {
                    "${state.catalogCounts.total} visible packages are already cataloged locally. Grant Usage Access to rank apps by screen time."
                },
                actionLabel = stringResource(R.string.action_view_all_apps),
                onActionClick = onViewAllApps
            )
        } else {
            state.rankedApps.forEachIndexed { idx, summary ->
                AppUsageRowItem(
                    summary = summary,
                    maxReferenceMs = maxMs,
                    rankNumber = idx + 1,
                    onClick = { onAppClick(summary.app.packageName) },
                    modifier = Modifier.testTag("ranking_item_${idx + 1}")
                )
                if (idx < state.rankedApps.lastIndex) {
                    HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)
                }
            }
        }
    }
}

@Composable
private fun SyncStatusFooter(state: DashboardUiState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardSurfaceElevated.copy(alpha = 0.45f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${state.catalogCounts.installed} installed · ${state.catalogCounts.uninstalled} uninstalled · ${state.catalogCounts.hidden} hidden",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Sync ${TimeFormatters.formatClockTime(state.lastSyncAtMs)}",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}
