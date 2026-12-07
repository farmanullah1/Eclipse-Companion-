package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.core.view.WindowCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.NavigationDeepLinkContract
import com.example.ui.screens.CallVoiceStudioScreen
import com.example.ui.screens.ChannelLatencyScreen
import com.example.ui.screens.DevicesScanScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.EarTipFitTestScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.ErrorLogScreen
import com.example.ui.screens.FindMyEarbudsScreen
import com.example.ui.screens.HearingAssistScreen
import com.example.ui.screens.HearingHealthScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.RelaxationScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SoundSettingsScreen
import com.example.ui.screens.SoundToolsScreen
import com.example.ui.screens.SpatialAudioScreen
import com.example.ui.screens.TipsScreen
import com.example.ui.screens.TouchSettingsScreen
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.LocalEclipseColors
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.isWithinDarkSchedule
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.NavCommand
import kotlinx.coroutines.delay
import java.util.Calendar

private data class TopLevelNavItem(
    val screen: AppScreen,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_LEVEL_NAV_ITEMS = listOf(
    TopLevelNavItem(
        screen = AppScreen.HOME,
        label = "Home",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_home"
    ),
    TopLevelNavItem(
        screen = AppScreen.TIPS,
        label = "Tips",
        selectedIcon = Icons.Filled.Lightbulb,
        unselectedIcon = Icons.Outlined.Lightbulb,
        testTag = "nav_tab_tips"
    ),
    TopLevelNavItem(
        screen = AppScreen.PRODUCTS,
        label = "Specs",
        selectedIcon = Icons.Filled.Info,
        unselectedIcon = Icons.Outlined.Info,
        testTag = "nav_tab_specs"
    ),
    TopLevelNavItem(
        screen = AppScreen.SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val pendingDeepLinkDestination = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureDeepLinkIntent(intent)

        setContent {
            val activeTheme by viewModel.activeTheme.collectAsState()
            val appearanceMode by viewModel.appearanceMode.collectAsState()
            val amoledDark by viewModel.amoledDarkEnabled.collectAsState()
            val dynamicColor by viewModel.dynamicColorEnabled.collectAsState()
            val highContrast by viewModel.highContrastEnabled.collectAsState()
            val fontScale by viewModel.fontScalePreference.collectAsState()
            val darkScheduleEnabled by viewModel.darkScheduleEnabled.collectAsState()
            val scheduleStartHour by viewModel.darkScheduleStartHour.collectAsState()
            val scheduleEndHour by viewModel.darkScheduleEndHour.collectAsState()

            var currentHour by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
            LaunchedEffect(darkScheduleEnabled) {
                while (darkScheduleEnabled) {
                    currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                    delay(60_000L)
                }
            }

            val systemDark = isSystemInDarkTheme()
            val isDark = if (darkScheduleEnabled) {
                isWithinDarkSchedule(currentHour, scheduleStartHour, scheduleEndHour)
            } else {
                when (appearanceMode) {
                    AppearanceMode.SYSTEM -> systemDark
                    AppearanceMode.LIGHT -> false
                    AppearanceMode.DARK -> true
                }
            }

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !isDark
                    controller.isAppearanceLightNavigationBars = !isDark
                }
            }

            MyApplicationTheme(
                appTheme = activeTheme,
                darkTheme = isDark,
                amoledDark = amoledDark,
                dynamicColor = dynamicColor,
                highContrast = highContrast,
                fontScale = fontScale
            ) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentScreen = remember(backStackEntry) {
                    val route = backStackEntry?.destination?.route
                    AppScreen.entries.firstOrNull { it.name == route } ?: AppScreen.HOME
                }

                LaunchedEffect(currentScreen) {
                    viewModel.onScreenEntered(currentScreen)
                }

                LaunchedEffect(navController) {
                    viewModel.navCommands.collect { cmd ->
                        runCatching {
                            when (cmd) {
                                is NavCommand.Navigate -> {
                                    val currentRoute = navController.currentBackStackEntry?.destination?.route
                                    if (currentRoute != cmd.screen.name) {
                                        navController.navigate(cmd.screen.name) {
                                            launchSingleTop = true
                                        }
                                    }
                                }
                                is NavCommand.SwitchTopLevelTab -> {
                                    val startId = navController.graph.findStartDestination().id
                                    val currentRoute = navController.currentBackStackEntry?.destination?.route
                                    if (cmd.screen == AppScreen.HOME) {
                                        if (currentRoute != AppScreen.HOME.name) {
                                            if (!navController.popBackStack(AppScreen.HOME.name, inclusive = false)) {
                                                navController.navigate(AppScreen.HOME.name) {
                                                    popUpTo(startId) { inclusive = true }
                                                    launchSingleTop = true
                                                }
                                            }
                                        }
                                    } else if (currentRoute != cmd.screen.name) {
                                        navController.navigate(cmd.screen.name) {
                                            popUpTo(startId) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                }
                                is NavCommand.SwitchStudioTab -> {
                                    val currentRoute = navController.currentBackStackEntry?.destination?.route
                                    if (currentRoute != cmd.screen.name) {
                                        navController.navigate(cmd.screen.name) {
                                            popUpTo(AppScreen.HOME.name) {
                                                inclusive = false
                                            }
                                            launchSingleTop = true
                                        }
                                    }
                                }
                                NavCommand.PopBack -> {
                                    if (!navController.popBackStack()) {
                                        if (navController.currentBackStackEntry?.destination?.route != AppScreen.HOME.name) {
                                            navController.navigate(AppScreen.HOME.name) {
                                                popUpTo(AppScreen.HOME.name) { inclusive = true }
                                                launchSingleTop = true
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val deepLinkDest = pendingDeepLinkDestination.value
                LaunchedEffect(deepLinkDest, navController) {
                    if (deepLinkDest != null) {
                        runCatching {
                            val validRoute = AppScreen.entries.firstOrNull { it.name == deepLinkDest }?.name
                            if (validRoute != null) {
                                val startId = navController.graph.findStartDestination().id
                                navController.navigate(validRoute) {
                                    popUpTo(startId) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        }
                        pendingDeepLinkDestination.value = null
                    }
                }

                val notification by viewModel.notification.collectAsState()
                val unacknowledgedCrashes by viewModel.unacknowledgedCrashCount.collectAsState()
                var crashToastShownThisSession by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(unacknowledgedCrashes) {
                    if (unacknowledgedCrashes > 0 && !crashToastShownThisSession) {
                        crashToastShownThisSession = true
                        viewModel.showNotification(
                            message = "Saved $unacknowledgedCrashes crash report(s) offline",
                            isError = true,
                            recordErrorLog = false,
                            actionLabel = "View Logs",
                            actionScreen = AppScreen.ERROR_LOG
                        )
                    }
                }
                LaunchedEffect(notification) {
                    if (notification != null) {
                        delay(3200)
                        viewModel.dismissNotification()
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    val isWideScreen = maxWidth >= 600.dp

                    Box(modifier = Modifier.fillMaxSize()) {
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            containerColor = MaterialTheme.colorScheme.background,
                            contentWindowInsets = WindowInsets(0),
                            bottomBar = {
                                if (!isWideScreen) {
                                    AppBottomNavigationBar(
                                        currentScreen = currentScreen,
                                        onSelectScreen = { viewModel.navigateTopLevelTab(it) }
                                    )
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = innerPadding.calculateBottomPadding())
                                    .statusBarsPadding()
                                    .displayCutoutPadding()
                            ) {
                                if (isWideScreen) {
                                    AppNavigationRail(
                                        currentScreen = currentScreen,
                                        onSelectScreen = { viewModel.navigateTopLevelTab(it) }
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .widthIn(max = 960.dp)
                                    ) {
                                        NavHost(
                                            navController = navController,
                                            startDestination = AppScreen.HOME.name,
                                            enterTransition = {
                                                fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 12 }
                                            },
                                            exitTransition = {
                                                fadeOut(tween(150)) + slideOutHorizontally(tween(200)) { -it / 16 }
                                            },
                                            popEnterTransition = {
                                                fadeIn(tween(200)) + slideInHorizontally(tween(220)) { -it / 12 }
                                            },
                                            popExitTransition = {
                                                fadeOut(tween(150)) + slideOutHorizontally(tween(200)) { it / 10 }
                                            }
                                        ) {
                                            composable(AppScreen.HOME.name) { HomeScreen(viewModel = viewModel) }
                                            composable(AppScreen.SCAN.name) { DevicesScanScreen(viewModel = viewModel) }
                                            composable(AppScreen.SOUND_SETTINGS.name) { SoundSettingsScreen(viewModel = viewModel) }
                                            composable(AppScreen.TOUCH_SETTINGS.name) { TouchSettingsScreen(viewModel = viewModel) }
                                            composable(AppScreen.HEARING_ASSIST.name) { HearingAssistScreen(viewModel = viewModel) }
                                            composable(AppScreen.RELAXATION.name) { RelaxationScreen(viewModel = viewModel) }
                                            composable(AppScreen.SOUND_TOOLS.name) { SoundToolsScreen(viewModel = viewModel) }
                                            composable(AppScreen.DIAGNOSTICS.name) { DiagnosticsScreen(viewModel = viewModel) }
                                            composable(AppScreen.ERROR_LOG.name) { ErrorLogScreen(viewModel = viewModel) }
                                            composable(AppScreen.HELP.name) { HelpScreen(viewModel = viewModel) }
                                            composable(AppScreen.SETTINGS.name) { SettingsScreen(viewModel = viewModel) }
                                            composable(AppScreen.PRODUCTS.name) { ProductsScreen(viewModel = viewModel) }
                                            composable(AppScreen.TIPS.name) { TipsScreen(viewModel = viewModel) }
                                            composable(AppScreen.EQUALIZER.name) { EqualizerScreen(viewModel = viewModel) }
                                            composable(AppScreen.FIND_MY_EARBUDS.name) { FindMyEarbudsScreen(viewModel = viewModel) }
                                            composable(AppScreen.FIT_TEST.name) { EarTipFitTestScreen(viewModel = viewModel) }
                                            composable(AppScreen.HEARING_HEALTH.name) { HearingHealthScreen(viewModel = viewModel) }
                                            composable(AppScreen.SPATIAL_AUDIO.name) { SpatialAudioScreen(viewModel = viewModel) }
                                            composable(AppScreen.CHANNEL_LATENCY.name) { ChannelLatencyScreen(viewModel = viewModel) }
                                            composable(AppScreen.CALL_VOICE_STUDIO.name) { CallVoiceStudioScreen(viewModel = viewModel) }
                                        }
                                    }
                                }
                            }
                        }

                        // Top-aligned floating toast notification below top bar so header controls stay clickable
                        AnimatedVisibility(
                            visible = notification != null,
                            enter = slideInVertically { -it } + fadeIn(tween(180)),
                            exit = slideOutVertically { -it } + fadeOut(tween(150)),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 68.dp, start = 16.dp, end = 16.dp)
                                .widthIn(max = 560.dp)
                                .testTag("top_notification_banner")
                        ) {
                            val notif = notification
                            if (notif != null) {
                                var dragOffsetX by remember(notif.id) { mutableFloatStateOf(0f) }
                                var dragOffsetY by remember(notif.id) { mutableFloatStateOf(0f) }

                                val containerBg = if (notif.isError) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                                val contentFg = if (notif.isError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                                val borderCol = if (notif.isError) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                                val iconTint = if (notif.isError) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset { IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt()) }
                                        .pointerInput(notif.id) {
                                            detectDragGestures(
                                                onDragEnd = {
                                                    if (abs(dragOffsetX) > 90f || dragOffsetY < -45f) {
                                                        viewModel.dismissNotification()
                                                    } else {
                                                        dragOffsetX = 0f
                                                        dragOffsetY = 0f
                                                    }
                                                },
                                                onDragCancel = {
                                                    dragOffsetX = 0f
                                                    dragOffsetY = 0f
                                                }
                                            ) { change, dragAmount ->
                                                change.consume()
                                                dragOffsetX += dragAmount.x
                                                dragOffsetY = (dragOffsetY + dragAmount.y).coerceAtMost(12f)
                                                if (abs(dragOffsetX) > 130f || dragOffsetY < -65f) {
                                                    viewModel.dismissNotification()
                                                }
                                            }
                                        }
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(
                                            LocalEclipseColors.current.cardBorderWidth,
                                            borderCol,
                                            RoundedCornerShape(14.dp)
                                        ),
                                    color = containerBg,
                                    tonalElevation = 4.dp,
                                    shadowElevation = 6.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (notif.isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = iconTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = notif.message,
                                            color = contentFg,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (notif.actionLabel != null && notif.actionScreen != null) {
                                            TextButton(
                                                onClick = {
                                                    viewModel.dismissNotification()
                                                    viewModel.navigateTo(notif.actionScreen)
                                                },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("top_notification_action")
                                            ) {
                                                Text(
                                                    text = notif.actionLabel,
                                                    color = if (notif.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        TextButton(
                                            onClick = { viewModel.dismissNotification() },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("top_notification_dismiss")
                                        ) {
                                            Text(
                                                text = "Dismiss",
                                                color = if (notif.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLinkIntent(intent)
    }

    private fun captureDeepLinkIntent(intent: Intent?) {
        if (intent == null) return
        val dest = NavigationDeepLinkContract.resolveDestinationName(
            destinationExtra = intent.getStringExtra(NavigationDeepLinkContract.EXTRA_LAUNCH_DESTINATION),
            action = intent.action
        )
        if (dest != null) {
            pendingDeepLinkDestination.value = dest
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncListeningModeFromSystem()
    }

    override fun onStop() {
        super.onStop()
        viewModel.stopForegroundAudioMonitors()
    }
}

@Composable
private fun AppNavigationRail(
    currentScreen: AppScreen,
    onSelectScreen: (AppScreen) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .navigationBarsPadding()
            .testTag("app_navigation_rail")
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        TOP_LEVEL_NAV_ITEMS.forEach { item ->
            val selected = isTopLevelSelected(item.screen, currentScreen)
            NavigationRailItem(
                selected = selected,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectScreen(item.screen)
                },
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label
                    )
                },
                label = {
                    Text(
                        text = item.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag(item.testTag)
            )
        }
    }
}

@Composable
fun AppBottomNavigationBar(
    currentScreen: AppScreen,
    onSelectScreen: (AppScreen) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .testTag("app_bottom_nav_bar")
    ) {
        HorizontalDivider(
            thickness = LocalEclipseColors.current.cardBorderWidth,
            color = MaterialTheme.colorScheme.outlineVariant
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp
        ) {
            TOP_LEVEL_NAV_ITEMS.forEach { item ->
                val selected = isTopLevelSelected(item.screen, currentScreen)
                NavigationBarItem(
                    selected = selected,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectScreen(item.screen)
                    },
                    icon = {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label
                        )
                    },
                    label = {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.testTag(item.testTag)
                )
            }
        }
    }
}

private fun isTopLevelSelected(tab: AppScreen, currentScreen: AppScreen): Boolean {
    return when (tab) {
        AppScreen.HOME -> currentScreen == AppScreen.HOME || currentScreen == AppScreen.SCAN
        AppScreen.TIPS -> currentScreen == AppScreen.TIPS
        AppScreen.PRODUCTS -> currentScreen == AppScreen.PRODUCTS
        AppScreen.SETTINGS -> currentScreen == AppScreen.SETTINGS
        else -> currentScreen == tab
    }
}
