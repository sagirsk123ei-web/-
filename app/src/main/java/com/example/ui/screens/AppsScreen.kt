package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppFilterType
import com.example.data.model.AppSortType
import com.example.data.model.AppsDateScope
import com.example.data.model.AppsUiState
import com.example.ui.components.AppUsageRowItem
import com.example.ui.components.CyberCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CardSurfaceElevated
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricPurple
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(
    state: AppsUiState,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (AppFilterType) -> Unit,
    onToggleUsedOnly: () -> Unit,
    onSelectDateScope: (AppsDateScope) -> Unit,
    onSelectCustomDate: (String) -> Unit,
    onSelectSort: (AppSortType) -> Unit,
    onResetFilters: () -> Unit,
    onAppClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDateMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val maxMs = remember(state.apps) { state.apps.maxOfOrNull { it.periodTimeMs } ?: 0L }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .statusBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.apps_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${state.apps.size} of ${state.counts.total} apps · ${TimeFormatters.formatDurationHoursMinutes(state.totalFilteredTimeMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                if (state.counts.uninstalled > 0) {
                    StatusPill(
                        text = "${state.counts.uninstalled} ARCHIVED",
                        containerColor = SignalAmber.copy(alpha = 0.15f),
                        contentColor = SignalAmber,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectFilter(AppFilterType.UNINSTALLED) }
                    )
                }
            }

            // Quick interactive inventory counter strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InventoryCounterChip(
                    label = "Installed",
                    count = state.counts.installed,
                    accent = EmeraldPulse,
                    selected = state.selectedFilter == AppFilterType.INSTALLED,
                    onClick = {
                        onSelectFilter(
                            if (state.selectedFilter == AppFilterType.INSTALLED) AppFilterType.ALL
                            else AppFilterType.INSTALLED
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                InventoryCounterChip(
                    label = "Removed",
                    count = state.counts.uninstalled,
                    accent = SignalAmber,
                    selected = state.selectedFilter == AppFilterType.UNINSTALLED,
                    onClick = {
                        onSelectFilter(
                            if (state.selectedFilter == AppFilterType.UNINSTALLED) AppFilterType.ALL
                            else AppFilterType.UNINSTALLED
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                InventoryCounterChip(
                    label = "System",
                    count = state.counts.system,
                    accent = NeonViolet,
                    selected = state.selectedFilter == AppFilterType.SYSTEM,
                    onClick = {
                        onSelectFilter(
                            if (state.selectedFilter == AppFilterType.SYSTEM) AppFilterType.ALL
                            else AppFilterType.SYSTEM
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                InventoryCounterChip(
                    label = "Hidden",
                    count = state.counts.hidden,
                    accent = HyperCyan,
                    selected = state.selectedFilter == AppFilterType.HIDDEN,
                    onClick = {
                        onSelectFilter(
                            if (state.selectedFilter == AppFilterType.HIDDEN) AppFilterType.ALL
                            else AppFilterType.HIDDEN
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.apps_search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = HyperCyan
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.testTag("apps_clear_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear_search),
                                tint = TextSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardSurface,
                    unfocusedContainerColor = CardSurface,
                    focusedBorderColor = HyperCyan,
                    unfocusedBorderColor = CardBorder,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    cursorColor = HyperCyan
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("apps_search_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Filter chip rail
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AppFilterType.entries, key = { it.name }) { filter ->
                    val selected = filter == state.selectedFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFilter(filter) },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CardSurface,
                            labelColor = TextSecondary,
                            selectedContainerColor = PurpleContainer,
                            selectedLabelColor = NeonViolet
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = CardBorder,
                            selectedBorderColor = ElectricPurple
                        ),
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase(Locale.US)}")
                    )
                }

                item(key = "used_only") {
                    FilterChip(
                        selected = state.usedOnly,
                        onClick = onToggleUsedOnly,
                        leadingIcon = if (state.usedOnly) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = HyperCyan
                                )
                            }
                        } else {
                            null
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.filter_used_only),
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CardSurface,
                            labelColor = TextSecondary,
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = HyperCyan
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = state.usedOnly,
                            borderColor = CardBorder,
                            selectedBorderColor = HyperCyan
                        ),
                        modifier = Modifier.testTag("filter_chip_used_only")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Date & Sort action controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    val dateLabel = if (state.dateScope == AppsDateScope.CUSTOM_DATE) {
                        TimeFormatters.formatMonthDay(state.customDateKey)
                    } else {
                        state.dateScope.label
                    }
                    SelectorPillButton(
                        icon = Icons.Rounded.CalendarMonth,
                        text = dateLabel,
                        accent = HyperCyan,
                        onClick = { showDateMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apps_date_scope_button")
                    )
                    DropdownMenu(
                        expanded = showDateMenu,
                        onDismissRequest = { showDateMenu = false },
                        containerColor = CardSurfaceElevated
                    ) {
                        AppsDateScope.entries.forEach { scope ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (scope == AppsDateScope.CUSTOM_DATE) "Pick Specific Date…" else scope.label,
                                        color = if (scope == state.dateScope) HyperCyan else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    showDateMenu = false
                                    if (scope == AppsDateScope.CUSTOM_DATE) {
                                        showDatePicker = true
                                    } else {
                                        onSelectDateScope(scope)
                                    }
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    SelectorPillButton(
                        icon = Icons.Rounded.SwapVert,
                        text = state.sortType.label,
                        accent = NeonViolet,
                        onClick = { showSortMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("apps_sort_button")
                    )
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        containerColor = CardSurfaceElevated
                    ) {
                        AppSortType.entries.forEach { sort ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = sort.label,
                                        color = if (sort == state.sortType) NeonViolet else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    showSortMenu = false
                                    onSelectSort(sort)
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // App catalog list
            if (state.apps.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.SearchOff,
                        title = stringResource(R.string.apps_empty_title),
                        body = stringResource(R.string.apps_empty_body),
                        actionLabel = stringResource(R.string.action_reset_filters),
                        onActionClick = onResetFilters
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.apps, key = { it.app.packageName }) { summary ->
                        CyberCard(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            borderColor = if (summary.app.isInstalled) CardBorder else SignalAmber.copy(alpha = 0.4f)
                        ) {
                            AppUsageRowItem(
                                summary = summary,
                                maxReferenceMs = maxMs,
                                showPackageName = true,
                                onClick = { onAppClick(summary.app.packageName) },
                                modifier = Modifier.testTag("app_catalog_row_${summary.app.packageName}")
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = TimeFormatters.localDateKeyToUtcPickerMillis(state.customDateKey)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onSelectCustomDate(TimeFormatters.utcPickerMillisToLocalDateKey(millis))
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
private fun InventoryCounterChip(
    label: String,
    count: Int,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else CardSurface)
            .border(
                width = 1.dp,
                color = if (selected) accent else CardBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = accent,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onSurface else TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SelectorPillButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
