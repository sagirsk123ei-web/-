package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SystemUiState
import com.example.ui.components.CyberCard
import com.example.ui.components.MetricMiniTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CardBorder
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
import kotlin.math.roundToInt

private data class LimitationTopic(
    val title: String,
    val summary: String,
    val detail: String
)

private val androidLimitationTopics = listOf(
    LimitationTopic(
        title = "Android 11+ Package Visibility & Hidden Apps",
        summary = "Why some non-launcher packages appear without icons or stay hidden",
        detail = "Danzzy does not depend only on home-screen launcher lists. It combines declared <queries> intent filters (LAUNCHER, LEANBACK_LAUNCHER, INFO, DEFAULT, MAIN, VIEW, SEND, widgets), PackageManager.getInstalledPackages(MATCH_ALL), and cross-references every package identifier reported by UsageStatsManager. Because Android restricts full-device package enumeration on Android 11+ without the Play-restricted QUERY_ALL_PACKAGES permission, completely headless packages that publish no matching intent and have zero recorded usage cannot be enumerated. If a restricted package enters the foreground, Danzzy still records its telemetry under its package name tagged RESTRICTED."
    ),
    LimitationTopic(
        title = "Usage Access & Raw Event Buffer (~7–10 Days)",
        summary = "Why periodic archiving matters for long-term history",
        detail = "Android requires explicit user consent via Settings → Usage Access (PACKAGE_USAGE_STATS). Once granted, the OS UsageStatsService holds exact foreground/background event transitions (ACTIVITY_RESUMED, ACTIVITY_PAUSED, screen-off, shutdown) in a rolling buffer for roughly 7 to 10 days depending on device manufacturer, and daily summary buckets slightly longer. Danzzy snapshots these events permanently into its local Room SQLite database so older months and exact timelines stay preserved even after Android expires them."
    ),
    LimitationTopic(
        title = "Uninstalled Apps & Automatic Reconnection",
        summary = "Historical records are never deleted when you remove an app",
        detail = "As soon as an app is discovered, Danzzy saves its display label, version details, and a compact 96×96 PNG copy of its icon inside app-private storage. Uninstalling the app only flips its status flag to UNINSTALLED and logs a lifecycle timestamp — its sessions, daily rollups, and cached icon remain untouched. If you reinstall the same package name weeks or months later, Danzzy matches the primary package key and seamlessly reconnects new activity to the archived history."
    ),
    LimitationTopic(
        title = "Work Profiles, Private Space & Multi-User Isolation",
        summary = "Apps inside isolated Android profiles remain private",
        detail = "By Android security design, apps installed inside a separate Android Work Profile, Secondary User, Guest account, or Android 15+ Private Space run under an isolated user ID. Neither PackageManager nor UsageStatsManager exposes usage data across user boundaries."
    ),
    LimitationTopic(
        title = "Battery Efficiency & OEM Background Limits",
        summary = "Zero busy-wait polling loop; persisted JobScheduler snapshots",
        detail = "Instead of keeping your CPU awake with a high-drain polling loop or intrusive overlay, Danzzy reads Android's own kernel-maintained UsageStatsService log whenever you open the app plus on a persisted periodic JobScheduler interval (15, 30, or 60 minutes) automatically restored after device restarts via BOOT_COMPLETED. On devices with aggressive OEM battery managers, excluding Danzzy from strict background restriction ensures scheduled snapshots stay punctual."
    )
)

@Composable
fun SettingsScreen(
    state: SystemUiState,
    onOpenUsageAccess: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onSyncNow: () -> Unit,
    onUpdateGoalMinutes: (Int) -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onSelectSyncInterval: (Int) -> Unit,
    onToggleIncludeSystem: (Boolean) -> Unit,
    onExportCsvClick: () -> Unit,
    onAppClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedTopicIndex by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusPill(
                        text = state.androidVersionLabel,
                        containerColor = CardSurfaceElevated,
                        contentColor = TextSecondary
                    )
                }
            }

            // Tracking engine status
            item(key = "engine") {
                CyberCard(accentBorder = true) {
                    SectionHeader(
                        title = stringResource(R.string.settings_engine_section),
                        subtitle = "Official Android UsageStatsManager & Room archive",
                        icon = Icons.Rounded.Memory,
                        iconTint = HyperCyan
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    EngineStatusRow(
                        title = "Usage Access (PACKAGE_USAGE_STATS)",
                        subtitle = if (state.hasUsagePermission) "Official telemetry active" else "Tap to grant in Android Settings",
                        badgeText = if (state.hasUsagePermission) "GRANTED" else "REQUIRED",
                        badgeBg = if (state.hasUsagePermission) EmeraldContainer else CrimsonContainer,
                        badgeFg = if (state.hasUsagePermission) EmeraldPulse else CrimsonAlert,
                        onClick = onOpenUsageAccess
                    )
                    HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)

                    EngineStatusRow(
                        title = "Periodic Archive Job",
                        subtitle = if (state.isPeriodicJobScheduled) {
                            "Every ${state.settings.syncIntervalMinutes} min via persisted JobScheduler"
                        } else {
                            "Scheduled snapshots paused"
                        },
                        badgeText = if (state.isPeriodicJobScheduled) "ACTIVE" else "PAUSED",
                        badgeBg = if (state.isPeriodicJobScheduled) CyanContainer else CardSurfaceElevated,
                        badgeFg = if (state.isPeriodicJobScheduled) HyperCyan else TextMuted
                    )
                    HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)

                    EngineStatusRow(
                        title = "Boot Resume Receiver",
                        subtitle = state.settings.lastBootResumedAtMs?.let {
                            "Last resumed after restart: ${TimeFormatters.formatDateTimeShort(it)}"
                        } ?: "Ready to resume automatically on restart",
                        badgeText = "READY",
                        badgeBg = PurpleContainer,
                        badgeFg = NeonViolet
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricMiniTile(
                            label = "Apps",
                            value = state.counts.total.toString(),
                            sublabel = "${state.counts.uninstalled} removed",
                            accentColor = HyperCyan,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniTile(
                            label = "Daily Rows",
                            value = state.storedDailyRecordsCount.toString(),
                            sublabel = "Permanent",
                            accentColor = NeonViolet,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniTile(
                            label = "Sessions",
                            value = state.storedSessionsCount.toString(),
                            sublabel = "Logged",
                            accentColor = EmeraldPulse,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = onSyncNow,
                        enabled = !state.isSyncing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HyperCyan,
                            contentColor = VoidBlack
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_sync_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isSyncing) "Syncing Telemetry…" else "Sync & Reconcile Now",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    if (state.settings.lastSyncAtMs != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Last completed sync: ${TimeFormatters.formatDateTimeShort(state.settings.lastSyncAtMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }

            // Preferences
            item(key = "preferences") {
                CyberCard {
                    SectionHeader(
                        title = stringResource(R.string.settings_preferences_section),
                        icon = Icons.Rounded.Tune,
                        iconTint = ElectricPurple
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Daily Screen-Time Goal",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            text = TimeFormatters.formatGoalHours(state.settings.dailyGoalMinutes),
                            containerColor = CyanContainer,
                            contentColor = HyperCyan
                        )
                    }
                    Slider(
                        value = state.settings.dailyGoalMinutes.toFloat(),
                        onValueChange = { raw ->
                            val snapped = (raw / 30f).roundToInt() * 30
                            onUpdateGoalMinutes(snapped.coerceIn(30, 720))
                        },
                        valueRange = 30f..720f,
                        colors = SliderDefaults.colors(
                            thumbColor = HyperCyan,
                            activeTrackColor = ElectricPurple,
                            inactiveTrackColor = CardSurfaceElevated
                        ),
                        modifier = Modifier.testTag("settings_goal_slider")
                    )

                    HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)

                    TogglePreferenceRow(
                        title = "Background Periodic Sync",
                        subtitle = "Snapshot usage into Room before Android expires raw events",
                        checked = state.settings.autoSyncEnabled,
                        onCheckedChange = onToggleAutoSync,
                        testTag = "settings_auto_sync_switch"
                    )

                    AnimatedVisibility(visible = state.settings.autoSyncEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(15, 30, 60).forEach { mins ->
                                val selected = state.settings.syncIntervalMinutes == mins
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) PurpleContainer else CardSurfaceElevated)
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) ElectricPurple else CardBorder,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { onSelectSyncInterval(mins) }
                                        .testTag("sync_interval_${mins}m"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$mins min",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) NeonViolet else TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)

                    TogglePreferenceRow(
                        title = "Include System Apps on Dashboard",
                        subtitle = "Charts & rankings include system apps. The Apps tab always lists all apps.",
                        checked = state.settings.includeSystemAppsOnDashboard,
                        onCheckedChange = onToggleIncludeSystem,
                        testTag = "settings_include_system_switch"
                    )
                }
            }

            // Export & Battery
            item(key = "privacy_export") {
                CyberCard {
                    SectionHeader(
                        title = stringResource(R.string.settings_privacy_section),
                        icon = Icons.Rounded.Shield,
                        iconTint = EmeraldPulse
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_privacy_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onExportCsvClick,
                        border = BorderStroke(1.dp, HyperCyan.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_export_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = HyperCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_export_csv),
                            style = MaterialTheme.typography.labelLarge,
                            color = HyperCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenBatterySettings,
                        border = BorderStroke(1.dp, CardBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_battery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatterySaver,
                            contentDescription = null,
                            tint = NeonViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_battery_settings),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Recent package lifecycle events
            item(key = "lifecycle") {
                CyberCard {
                    SectionHeader(
                        title = stringResource(R.string.settings_lifecycle_section),
                        subtitle = "Installs, updates, removals & reconnections",
                        icon = Icons.Rounded.History,
                        iconTint = SignalAmber
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (state.recentLifecycleEvents.isEmpty()) {
                        Text(
                            text = "No package changes logged since your initial scan. Future installs, updates, uninstalls (with history preserved), and reinstalls will be recorded here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    } else {
                        state.recentLifecycleEvents.take(15).forEachIndexed { idx, event ->
                            LifecycleEventRow(
                                event = event,
                                showAppName = true,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onAppClick(event.packageName) }
                            )
                            if (idx < minOf(state.recentLifecycleEvents.size, 15) - 1) {
                                HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)
                            }
                        }
                    }
                }
            }

            // Android limitations accordion
            item(key = "limitations") {
                CyberCard {
                    SectionHeader(
                        title = stringResource(R.string.settings_limitations_section),
                        subtitle = "Transparent explanation of OS platform rules",
                        icon = Icons.Rounded.Policy,
                        iconTint = NeonViolet
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    androidLimitationTopics.forEachIndexed { idx, topic ->
                        val expanded = expandedTopicIndex == idx
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { expandedTopicIndex = if (expanded) -1 else idx }
                                .padding(vertical = 9.dp, horizontal = 2.dp)
                                .testTag("limitation_topic_$idx")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = topic.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (expanded) HyperCyan else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = topic.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                                Icon(
                                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (expanded) "Collapse section" else "Expand section",
                                    tint = if (expanded) HyperCyan else TextSecondary
                                )
                            }
                            AnimatedVisibility(visible = expanded) {
                                Text(
                                    text = topic.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                        if (idx < androidLimitationTopics.lastIndex) {
                            HorizontalDivider(color = CardBorderSubtle, thickness = 0.75.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineStatusRow(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeBg: Color,
    badgeFg: Color,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        StatusPill(text = badgeText, containerColor = badgeBg, contentColor = badgeFg)
    }
}

@Composable
private fun TogglePreferenceRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = HyperCyan,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = CardSurfaceElevated,
                uncheckedBorderColor = CardBorder
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
