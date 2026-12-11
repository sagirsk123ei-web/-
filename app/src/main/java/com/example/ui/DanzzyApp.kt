package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.repository.UsageTrackerRepository
import com.example.tracking.UsagePermissionHelper
import com.example.ui.components.LocalAppIconCache
import com.example.ui.screens.AppDetailScreen
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurfaceElevated
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PurpleContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidBlack
import com.example.ui.viewmodel.AppDetailViewModel
import com.example.ui.viewmodel.MainTrackerViewModel
import com.example.util.TimeFormatters
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_APPS = "apps"
const val ROUTE_TIMELINE = "timeline"
const val ROUTE_SYSTEM = "system"
private const val ARG_PACKAGE = "packageName"
const val ROUTE_APP_DETAIL = "app_detail/{$ARG_PACKAGE}"

private fun appDetailRoute(packageName: String): String =
    "app_detail/${Uri.encode(packageName)}"

private enum class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD(ROUTE_DASHBOARD, R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
    APPS(ROUTE_APPS, R.string.nav_apps, Icons.Filled.Apps, Icons.Outlined.Apps, "nav_apps"),
    TIMELINE(ROUTE_TIMELINE, R.string.nav_timeline, Icons.Filled.Timeline, Icons.Outlined.Timeline, "nav_timeline"),
    SYSTEM(ROUTE_SYSTEM, R.string.nav_system, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_system")
}

@Composable
fun DanzzyApp(
    repository: UsageTrackerRepository,
    mainViewModel: MainTrackerViewModel
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isTopLevel = TopDestination.entries.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            mainViewModel.exportCsv(uri)
        }
    }

    LaunchedEffect(mainViewModel) {
        mainViewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openUsageAccess: () -> Unit = {
        val opened = UsagePermissionHelper.openUsageAccessSettings(context)
        if (!opened) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Open Android Settings → Apps → Special app access → Usage access.")
            }
        }
    }

    val openAppInfo: (String) -> Unit = { pkg ->
        val opened = UsagePermissionHelper.openAppDetailsSettings(context, pkg)
        if (!opened) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Unable to open system app settings on this device.")
            }
        }
    }

    CompositionLocalProvider(LocalAppIconCache provides repository.iconCache) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(VoidBlack)
        ) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = VoidBlack,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = CardSurfaceElevated,
                            contentColor = TextPrimary,
                            actionColor = HyperCyan,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                },
                bottomBar = {
                    if (isTopLevel && !useNavigationRail) {
                        DanzzyBottomBar(
                            currentDestinationRoute = currentDestination?.route,
                            onNavigate = navigateToTab
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isTopLevel && useNavigationRail) {
                        DanzzyNavRail(
                            currentDestinationRoute = currentDestination?.route,
                            onNavigate = navigateToTab
                        )
                    }
                    DanzzyNavHost(
                        navController = navController,
                        repository = repository,
                        mainViewModel = mainViewModel,
                        onNavigateTab = navigateToTab,
                        onOpenUsageAccess = openUsageAccess,
                        onOpenAppInfo = openAppInfo,
                        onExportCsv = { exportCsvLauncher.launch(TimeFormatters.exportFileName()) },
                        onNotify = { msg ->
                            coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DanzzyBottomBar(
    currentDestinationRoute: String?,
    onNavigate: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = CardBorder, thickness = 0.85.dp)
        NavigationBar(
            containerColor = ObsidianSurface,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars
        ) {
            TopDestination.entries.forEach { dest ->
                val selected = currentDestinationRoute == dest.route
                val label = stringResource(dest.labelRes)
                NavigationBarItem(
                    selected = selected,
                    onClick = { onNavigate(dest.route) },
                    icon = {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = label
                        )
                    },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = HyperCyan,
                        selectedTextColor = HyperCyan,
                        indicatorColor = PurpleContainer,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted
                    ),
                    modifier = Modifier.testTag(dest.testTag)
                )
            }
        }
    }
}

@Composable
private fun DanzzyNavRail(
    currentDestinationRoute: String?,
    onNavigate: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = ObsidianSurface,
            windowInsets = WindowInsets.navigationBars,
            modifier = Modifier
                .width(80.dp)
                .statusBarsPadding()
        ) {
            Spacer(modifier = Modifier.height(12.dp))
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
            Spacer(modifier = Modifier.height(20.dp))
            TopDestination.entries.forEach { dest ->
                val selected = currentDestinationRoute == dest.route
                val label = stringResource(dest.labelRes)
                NavigationRailItem(
                    selected = selected,
                    onClick = { onNavigate(dest.route) },
                    icon = {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = label
                        )
                    },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = HyperCyan,
                        selectedTextColor = HyperCyan,
                        indicatorColor = PurpleContainer,
                        unselectedIconColor = TextMuted,
                        unselectedTextColor = TextMuted
                    ),
                    modifier = Modifier.testTag(dest.testTag)
                )
            }
        }
        VerticalDivider(color = CardBorder, thickness = 0.85.dp)
    }
}

@Composable
private fun DanzzyNavHost(
    navController: NavHostController,
    repository: UsageTrackerRepository,
    mainViewModel: MainTrackerViewModel,
    onNavigateTab: (String) -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onExportCsv: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = ROUTE_DASHBOARD
        ) {
            composable(ROUTE_DASHBOARD) {
                val state by mainViewModel.dashboardState.collectAsStateWithLifecycle()
                DashboardScreen(
                    state = state,
                    onSelectPeriod = mainViewModel::selectDashboardPeriod,
                    onGrantPermission = onOpenUsageAccess,
                    onSyncNow = { mainViewModel.refreshPermissionAndSync(showFeedback = true) },
                    onAppClick = { pkg -> navController.navigate(appDetailRoute(pkg)) },
                    onViewAllApps = { onNavigateTab(ROUTE_APPS) },
                    onOpenTimeline = { onNavigateTab(ROUTE_TIMELINE) }
                )
            }

            composable(ROUTE_APPS) {
                val state by mainViewModel.appsState.collectAsStateWithLifecycle()
                AppsScreen(
                    state = state,
                    onSearchChange = mainViewModel::updateSearchQuery,
                    onSelectFilter = mainViewModel::selectAppFilter,
                    onToggleUsedOnly = mainViewModel::toggleUsedOnly,
                    onSelectDateScope = mainViewModel::selectAppsDateScope,
                    onSelectCustomDate = mainViewModel::selectAppsCustomDate,
                    onSelectSort = mainViewModel::selectAppSort,
                    onResetFilters = mainViewModel::resetAppFilters,
                    onAppClick = { pkg -> navController.navigate(appDetailRoute(pkg)) }
                )
            }

            composable(ROUTE_TIMELINE) {
                val state by mainViewModel.timelineState.collectAsStateWithLifecycle()
                TimelineScreen(
                    state = state,
                    onShiftDate = mainViewModel::shiftTimelineDate,
                    onSelectDate = mainViewModel::selectTimelineDate,
                    onJumpToday = mainViewModel::jumpTimelineToToday,
                    onToggleHourFilter = mainViewModel::toggleTimelineHourFilter,
                    onGrantPermission = onOpenUsageAccess,
                    onAppClick = { pkg -> navController.navigate(appDetailRoute(pkg)) }
                )
            }

            composable(ROUTE_SYSTEM) {
                val state by mainViewModel.systemState.collectAsStateWithLifecycle()
                val context = LocalContext.current
                SettingsScreen(
                    state = state,
                    onOpenUsageAccess = onOpenUsageAccess,
                    onOpenBatterySettings = { onOpenAppInfo(context.packageName) },
                    onSyncNow = { mainViewModel.refreshPermissionAndSync(showFeedback = true, runDailyBackfill = true) },
                    onUpdateGoalMinutes = mainViewModel::updateDailyGoalMinutes,
                    onToggleAutoSync = mainViewModel::updateAutoSync,
                    onSelectSyncInterval = mainViewModel::updateSyncInterval,
                    onToggleIncludeSystem = mainViewModel::updateIncludeSystemApps,
                    onExportCsvClick = onExportCsv,
                    onAppClick = { pkg -> navController.navigate(appDetailRoute(pkg)) }
                )
            }

            composable(
                route = ROUTE_APP_DETAIL,
                arguments = listOf(navArgument(ARG_PACKAGE) { type = NavType.StringType })
            ) { entry ->
                val rawPkg = entry.arguments?.getString(ARG_PACKAGE).orEmpty()
                val decodedPkg = remember(rawPkg) { Uri.decode(rawPkg) }
                val detailViewModel: AppDetailViewModel = viewModel(
                    key = "detail_$decodedPkg",
                    factory = AppDetailViewModel.factory(decodedPkg, repository)
                )
                val state by detailViewModel.uiState.collectAsStateWithLifecycle()
                val copiedMsg = stringResource(R.string.package_copied_toast)
                AppDetailScreen(
                    state = state,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenSystemAppInfo = onOpenAppInfo,
                    onPackageCopied = { onNotify(copiedMsg) }
                )
            }
        }
    }
}
