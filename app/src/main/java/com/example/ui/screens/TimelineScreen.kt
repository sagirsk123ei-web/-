package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SessionWithApp
import com.example.data.model.TimelineUiState
import com.example.ui.components.AppIconView
import com.example.ui.components.CyberCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HourlyActivityStrip
import com.example.ui.components.MetricMiniTile
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    state: TimelineUiState,
    onShiftDate: (Int) -> Unit,
    onSelectDate: (String) -> Unit,
    onJumpToday: () -> Unit,
    onToggleHourFilter: (Int) -> Unit,
    onGrantPermission: () -> Unit,
    onAppClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDatePicker by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.timeline_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!state.isToday) {
                        StatusPill(
                            text = stringResource(R.string.action_today).uppercase(),
                            containerColor = CyanContainer,
                            contentColor = HyperCyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onJumpToday)
                                .testTag("timeline_today_button")
                        )
                    }
                }
            }

            item(key = "date_stepper") {
                CyberCard(contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { onShiftDate(-1) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("timeline_prev_day_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.action_previous_day),
                                tint = HyperCyan
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showDatePicker = true }
                                .testTag("timeline_pick_date_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = NeonViolet,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = TimeFormatters.formatFullDate(state.selectedDateKey),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { onShiftDate(1) },
                            enabled = !state.isToday,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("timeline_next_day_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.action_next_day),
                                tint = if (state.isToday) TextMuted.copy(alpha = 0.4f) else HyperCyan
                            )
                        }
                    }
                }
            }

            item(key = "day_metrics") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricMiniTile(
                            label = "Screen Time",
                            value = TimeFormatters.formatDurationHoursMinutes(state.totalDayTimeMs),
                            accentColor = HyperCyan,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniTile(
                            label = stringResource(R.string.timeline_sessions),
                            value = state.totalSessions.toString(),
                            accentColor = NeonViolet,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricMiniTile(
                            label = stringResource(R.string.timeline_first_activity),
                            value = TimeFormatters.formatClockTime(state.firstActiveAtMs),
                            accentColor = EmeraldPulse,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniTile(
                            label = stringResource(R.string.timeline_last_activity),
                            value = TimeFormatters.formatClockTime(state.lastActiveAtMs),
                            accentColor = SignalAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item(key = "heat_strip") {
                CyberCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.selectedHourFilter?.let {
                                "Filter: ${TimeFormatters.formatHourBand(it)}"
                            } ?: "24-Hour Pulse (tap hour to filter)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.selectedHourFilter != null) HyperCyan else TextSecondary
                        )
                        if (state.selectedHourFilter != null) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = NeonViolet,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onToggleHourFilter(state.selectedHourFilter) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HourlyActivityStrip(
                        points = state.hourlyPoints,
                        selectedHour = state.selectedHourFilter,
                        onHourTap = onToggleHourFilter
                    )
                }
            }

            if (state.hasBucketFallbackOnly) {
                item(key = "bucket_notice") {
                    CyberCard(
                        borderColor = HyperCyan.copy(alpha = 0.45f),
                        containerColor = CyanContainer.copy(alpha = 0.4f),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = HyperCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.timeline_bucket_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (state.groupedSessions.isEmpty()) {
                item(key = "empty") {
                    CyberCard {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Timeline,
                            title = stringResource(R.string.timeline_empty_title),
                            body = when {
                                !state.hasUsagePermission -> stringResource(R.string.timeline_empty_no_perm)
                                state.selectedHourFilter != null -> "No foreground sessions recorded during ${TimeFormatters.formatHourBand(state.selectedHourFilter)}."
                                else -> stringResource(R.string.timeline_empty_with_perm)
                            },
                            actionLabel = when {
                                !state.hasUsagePermission -> stringResource(R.string.action_grant_usage_access)
                                state.selectedHourFilter != null -> "Show Full Day"
                                else -> null
                            },
                            onActionClick = when {
                                !state.hasUsagePermission -> onGrantPermission
                                state.selectedHourFilter != null -> {
                                    { onToggleHourFilter(state.selectedHourFilter) }
                                }
                                else -> null
                            }
                        )
                    }
                }
            } else {
                state.groupedSessions.forEach { (hour, sessions) ->
                    item(key = "hour_header_$hour") {
                        val hourTotalMs = sessions.sumOf { it.session.durationMs }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp, start = 2.dp, end = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = TimeFormatters.formatHourBand(hour),
                                style = MaterialTheme.typography.labelLarge,
                                color = HyperCyan
                            )
                            Text(
                                text = "${sessions.size} ${if (sessions.size == 1) "entry" else "entries"} · ${TimeFormatters.formatDurationDetailed(hourTotalMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }

                    itemsIndexed(
                        items = sessions,
                        key = { _, item -> item.session.sessionKey }
                    ) { index, item ->
                        TimelineSessionNodeRow(
                            item = item,
                            isLastInGroup = index == sessions.lastIndex,
                            onClick = { onAppClick(item.session.packageName) }
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = TimeFormatters.localDateKeyToUtcPickerMillis(state.selectedDateKey)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onSelectDate(TimeFormatters.utcPickerMillisToLocalDateKey(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_confirm), color = HyperCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel), color = TextSecondary)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun TimelineSessionNodeRow(
    item: SessionWithApp,
    isLastInGroup: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Neon vertical rail column
        Column(
            modifier = Modifier
                .width(18.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (item.isUninstalled) SignalAmber else HyperCyan)
                    .border(2.dp, VoidBlack, CircleShape)
            )
            if (!isLastInGroup) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ElectricPurple.copy(alpha = 0.7f),
                                    CardBorder.copy(alpha = 0.35f)
                                )
                            )
                        )
                )
            }
        }

        CyberCard(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 2.dp),
            containerColor = CardSurface,
            borderColor = if (item.isUninstalled) SignalAmber.copy(alpha = 0.38f) else CardBorder,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            onClick = onClick
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppIconView(
                    packageName = item.session.packageName,
                    appName = item.displayName,
                    cachedIconPath = item.app?.iconPath,
                    isInstalled = !item.isUninstalled,
                    isVisibilityRestricted = item.app?.isVisibilityRestricted == true,
                    size = 38.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.isUninstalled) {
                            StatusPill(
                                text = "UNINSTALLED",
                                containerColor = AmberContainer,
                                contentColor = SignalAmber
                            )
                        } else if (item.session.isOngoing) {
                            StatusPill(
                                text = "ACTIVE",
                                containerColor = EmeraldContainer,
                                contentColor = EmeraldPulse
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append(TimeFormatters.formatClockTimePrecise(item.session.startTimeMs))
                            append(" – ")
                            append(TimeFormatters.formatClockTimePrecise(item.session.endTimeMs))
                            if (!item.session.countsAsLaunch) {
                                append(" · cont.")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusPill(
                    text = TimeFormatters.formatDurationDetailed(item.session.durationMs),
                    containerColor = PurpleContainer,
                    contentColor = NeonViolet
                )
            }
        }
    }
}
