package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PackageLifecycleEventEntity
import com.example.data.model.AppDetailUiState
import com.example.ui.components.AppIconView
import com.example.ui.components.CyberCard
import com.example.ui.components.DailyBarChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricMiniTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceElevated
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CyanContainer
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(
    state: AppDetailUiState,
    onNavigateBack: () -> Unit,
    onOpenSystemAppInfo: (String) -> Unit,
    onPackageCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_navigate_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = stringResource(R.string.detail_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                val installedPkg = state.app?.takeIf { it.isInstalled && !it.isVisibilityRestricted }?.packageName
                if (installedPkg != null) {
                    IconButton(
                        onClick = { onOpenSystemAppInfo(installedPkg) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("detail_open_app_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.action_app_info),
                            tint = HyperCyan
                        )
                    }
                }
            }

            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = HyperCyan)
                }
            } else if (state.app == null) {
                EmptyStatePanel(
                    icon = Icons.Rounded.Info,
                    title = "App record not found",
                    body = "This package is not present in the local Room archive yet.",
                    actionLabel = "Go Back",
                    onActionClick = onNavigateBack
                )
            } else {
                val app = state.app
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "hero") {
                        CyberCard(
                            accentBorder = app.isInstalled,
                            borderColor = if (app.isInstalled) HyperCyan else SignalAmber.copy(alpha = 0.65f),
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                AppIconView(
                                    packageName = app.packageName,
                                    appName = app.appName,
                                    cachedIconPath = app.iconPath,
                                    isInstalled = app.isInstalled,
                                    isVisibilityRestricted = app.isVisibilityRestricted,
                                    size = 66.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(CardSurfaceElevated)
                                            .clickable {
                                                clipboard.setText(AnnotatedString(app.packageName))
                                                onPackageCopied(app.packageName)
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                            .testTag("detail_copy_package_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = stringResource(R.string.action_copy_package),
                                            tint = HyperCyan,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (app.isInstalled) {
                                    StatusPill(
                                        text = "INSTALLED",
                                        containerColor = EmeraldContainer,
                                        contentColor = EmeraldPulse,
                                        leadingDotColor = EmeraldPulse
                                    )
                                } else {
                                    StatusPill(
                                        text = "UNINSTALLED",
                                        containerColor = AmberContainer,
                                        contentColor = SignalAmber,
                                        leadingDotColor = SignalAmber
                                    )
                                }
                                StatusPill(
                                    text = if (app.isSystemApp) "SYSTEM APP" else "USER APP",
                                    containerColor = CardSurfaceElevated,
                                    contentColor = TextSecondary
                                )
                                if (app.isHiddenFromLauncher) {
                                    StatusPill(
                                        text = "HIDDEN FROM LAUNCHER",
                                        containerColor = PurpleContainer,
                                        contentColor = NeonViolet
                                    )
                                }
                                if (app.isVisibilityRestricted) {
                                    StatusPill(
                                        text = "VISIBILITY RESTRICTED",
                                        containerColor = CrimsonContainer,
                                        contentColor = CrimsonAlert
                                    )
                                }
                                if (app.reinstallCount > 0) {
                                    StatusPill(
                                        text = "RECONNECTED ×${app.reinstallCount}",
                                        containerColor = CyanContainer,
                                        contentColor = HyperCyan
                                    )
                                }
                            }
                        }
                    }

                    if (!app.isInstalled) {
                        item(key = "uninstalled_banner") {
                            val removedOn = app.uninstalledAt?.let {
                                "Uninstalled on ${TimeFormatters.formatDateTimeShort(it)}. "
                            }.orEmpty()
                            NoticeCalloutCard(
                                icon = Icons.Rounded.Archive,
                                accent = SignalAmber,
                                container = AmberContainer.copy(alpha = 0.55f),
                                message = "$removedOn${stringResource(R.string.detail_uninstalled_notice)}"
                            )
                        }
                    }

                    if (app.isVisibilityRestricted) {
                        item(key = "restricted_banner") {
                            NoticeCalloutCard(
                                icon = Icons.Rounded.Shield,
                                accent = CrimsonAlert,
                                container = CrimsonContainer.copy(alpha = 0.5f),
                                message = stringResource(R.string.detail_restricted_notice)
                            )
                        }
                    } else if (app.isHiddenFromLauncher) {
                        item(key = "hidden_banner") {
                            NoticeCalloutCard(
                                icon = Icons.Rounded.VisibilityOff,
                                accent = NeonViolet,
                                container = PurpleContainer.copy(alpha = 0.55f),
                                message = stringResource(R.string.detail_hidden_notice)
                            )
                        }
                    }

                    item(key = "period_kpis") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricMiniTile(
                                    label = "Today",
                                    value = TimeFormatters.formatDurationHoursMinutes(state.todayTimeMs),
                                    sublabel = TimeFormatters.formatOpensLabel(state.todayOpens),
                                    accentColor = HyperCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricMiniTile(
                                    label = "Last 7 Days",
                                    value = TimeFormatters.formatDurationHoursMinutes(state.weekTimeMs),
                                    sublabel = TimeFormatters.formatOpensLabel(state.weekOpens),
                                    accentColor = NeonViolet,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MetricMiniTile(
                                    label = "Last 30 Days",
                                    value = TimeFormatters.formatDurationHoursMinutes(state.monthTimeMs),
                                    sublabel = TimeFormatters.formatOpensLabel(state.monthOpens),
                                    accentColor = ElectricPurple,
                                    modifier = Modifier.weight(1f)
                                )
                                MetricMiniTile(
                                    label = "All-Time Saved",
                                    value = TimeFormatters.formatDurationHoursMinutes(state.allTimeMs),
                                    sublabel = TimeFormatters.formatOpensLabel(state.allTimeOpens),
                                    accentColor = EmeraldPulse,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item(key = "metadata_rows") {
                        CyberCard {
                            SectionHeader(
                                title = "Usage Milestones",
                                icon = Icons.Rounded.Info,
                                iconTint = HyperCyan
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            KeyValueRow(
                                label = stringResource(R.string.detail_first_used),
                                value = TimeFormatters.formatDateTimeShort(app.firstUsedAt)
                            )
                            KeyValueRow(
                                label = stringResource(R.string.detail_last_used),
                                value = TimeFormatters.formatDateTimeShort(app.lastUsedAt)
                            )
                            KeyValueRow(
                                label = stringResource(R.string.detail_first_seen),
                                value = TimeFormatters.formatMediumDate(app.firstSeenAt)
                            )
                            KeyValueRow(
                                label = stringResource(R.string.detail_longest_session),
                                value = TimeFormatters.formatDurationDetailed(state.longestSessionMs)
                            )
                            KeyValueRow(
                                label = stringResource(R.string.detail_daily_avg),
                                value = if (state.activeDaysCount > 0) {
                                    "${TimeFormatters.formatDurationHoursMinutes(state.activeDayAverageMs)} (${state.activeDaysCount}d)"
                                } else {
                                    "—"
                                }
                            )
                            KeyValueRow(
                                label = stringResource(R.string.detail_version),
                                value = when {
                                    !app.versionName.isNullOrBlank() -> "v${app.versionName} (${app.versionCode})"
                                    app.versionCode > 0L -> "Build ${app.versionCode}"
                                    else -> "Unavailable"
                                }
                            )
                            KeyValueRow(
                                label = "Uninstalls / Reinstalls",
                                value = "${app.uninstallCount} / ${app.reinstallCount}",
                                showDivider = false
                            )
                        }
                    }

                    item(key = "chart_14d") {
                        CyberCard {
                            SectionHeader(
                                title = stringResource(R.string.detail_14_day_chart),
                                subtitle = "Tap any day bar for details",
                                icon = Icons.Rounded.BarChart,
                                iconTint = ElectricPurple
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            DailyBarChart(points = state.dailyHistory14Days)
                        }
                    }

                    if (state.lifecycleEvents.isNotEmpty()) {
                        item(key = "lifecycle_log") {
                            CyberCard {
                                SectionHeader(
                                    title = stringResource(R.string.detail_lifecycle_log),
                                    subtitle = "Tracked across updates & reinstalls",
                                    icon = Icons.Rounded.History,
                                    iconTint = SignalAmber
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                state.lifecycleEvents.forEachIndexed { idx, event ->
                                    LifecycleEventRow(event = event)
                                    if (idx < state.lifecycleEvents.lastIndex) {
                                        HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)
                                    }
                                }
                            }
                        }
                    }

                    item(key = "recent_sessions") {
                        CyberCard {
                            SectionHeader(
                                title = stringResource(R.string.detail_recent_sessions),
                                subtitle = if (state.recentSessions.isEmpty()) null else "Latest ${state.recentSessions.size} segments",
                                icon = Icons.Rounded.Schedule,
                                iconTint = HyperCyan
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            if (state.recentSessions.isEmpty()) {
                                Text(
                                    text = "No individual foreground session intervals recorded for this package yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            } else {
                                state.recentSessions.take(30).forEachIndexed { idx, session ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = TimeFormatters.formatMonthDay(session.dateKey),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${TimeFormatters.formatClockTimePrecise(session.startTimeMs)} – ${TimeFormatters.formatClockTimePrecise(session.endTimeMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                        }
                                        StatusPill(
                                            text = TimeFormatters.formatDurationDetailed(session.durationMs),
                                            containerColor = PurpleContainer,
                                            contentColor = NeonViolet
                                        )
                                    }
                                    if (idx < minOf(state.recentSessions.size, 30) - 1) {
                                        HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeCalloutCard(
    icon: ImageVector,
    accent: Color,
    container: Color,
    message: String
) {
    CyberCard(
        borderColor = accent.copy(alpha = 0.45f),
        containerColor = container,
        contentPadding = PaddingValues(13.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun KeyValueRow(
    label: String,
    value: String,
    showDivider: Boolean = true
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showDivider) {
            HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)
        }
    }
}

@Composable
fun LifecycleEventRow(
    event: PackageLifecycleEventEntity,
    modifier: Modifier = Modifier,
    showAppName: Boolean = false
) {
    val accent = when (event.eventType) {
        PackageLifecycleEventEntity.TYPE_UNINSTALLED -> SignalAmber
        PackageLifecycleEventEntity.TYPE_REINSTALLED -> HyperCyan
        PackageLifecycleEventEntity.TYPE_INSTALLED -> EmeraldPulse
        PackageLifecycleEventEntity.TYPE_UPDATED -> NeonViolet
        else -> TextSecondary
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showAppName) event.appName else event.eventType.lowercase(Locale.US)
                        .replaceFirstChar { it.titlecase(Locale.getDefault()) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(
                    text = event.eventType,
                    containerColor = accent.copy(alpha = 0.16f),
                    contentColor = accent
                )
            }
            if (!event.details.isNullOrBlank()) {
                Text(
                    text = event.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Text(
                text = TimeFormatters.formatDateTimeShort(event.timestampMs),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}
