@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.wallosapp.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wallosapp.android.R
import com.wallosapp.android.data.AppSettings
import kotlinx.coroutines.delay

enum class Tab(val label: Int, val icon: Int) {
    DASHBOARD(R.string.tab_dashboard, R.drawable.ic_dashboard),
    SUBSCRIPTIONS(R.string.tab_subscriptions, R.drawable.ic_list),
    STATISTICS(R.string.tab_statistics, R.drawable.ic_stats),
    SETTINGS(R.string.tab_settings, R.drawable.ic_settings),
}

private fun <T> motion() = tween<T>(durationMillis = 150)

@Composable
fun WallosApp(viewModel: AppViewModel) {
    Box {
        AppContent(viewModel)
        BusyOverlay(viewModel)
    }
}

/** 耗时操作时遮住界面，避免重复点击。 */
@Composable
private fun BusyOverlay(viewModel: AppViewModel) {
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(busy) {
        if (busy) {
            delay(300)
            shown = true
        } else {
            shown = false
        }
    }
    if (!shown) return
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            LoadingIndicator(Modifier.padding(12.dp))
        }
    }
}

@Composable
private fun AppContent(viewModel: AppViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Surface {
        val current = settings ?: return@Surface
        if (!current.isSetUp) {
            ReadableWidth { SetupScreen(onDone = { code -> viewModel.setUp(code) }) }
            return@Surface
        }
        DataNoticeDialog(viewModel)

        val navigation = rememberNavController()
        var tab by rememberSaveable { mutableStateOf(Tab.DASHBOARD) }
        val wide = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= 600.dp
        val bottomBar: @Composable () -> Unit = if (wide) {
            {}
        } else {
            {
                ShortNavigationBar(containerColor = MaterialTheme.colorScheme.background) {
                    Tab.entries.forEach {
                        ShortNavigationBarItem(
                            selected = tab == it,
                            onClick = { tab = it },
                            icon = { Icon(painterResource(it.icon), contentDescription = null) },
                            label = { Text(stringResource(it.label), maxLines = 1, softWrap = false) },
                        )
                    }
                }
            }
        }
        val toOpen by viewModel.subscriptionToOpen.collectAsStateWithLifecycle()
        LaunchedEffect(toOpen) {
            toOpen?.let {
                navigation.navigate("details?id=$it") { launchSingleTop = true }
                viewModel.openHandled()
            }
        }
        val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
        val wantsReminders = subscriptions.orEmpty().any {
            !it.subscription.inactive && (it.subscription.notify || it.subscription.cancellationDate != null)
        }
        val permission = rememberNotificationPermission()
        var asked by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(wantsReminders) {
            if (wantsReminders && !permission.granted && !asked) {
                asked = true
                permission.request()
            }
        }
        val idArgument = listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })

        val onHome = navigation.currentBackStackEntryAsState().value?.destination?.route == "home"
        val twoPane = onHome && (tab == Tab.SUBSCRIPTIONS || tab == Tab.SETTINGS) &&
            with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= 840.dp
        var paneId by rememberSaveable { mutableStateOf<Long?>(null) }
        val settingsPane = rememberNavController()
        val settingsRoute = settingsPane.currentBackStackEntryAsState().value?.destination?.route
        CompositionLocalProvider(LocalLogoFile provides viewModel::logoFile) {
            Row(Modifier.fillMaxSize()) {
                if (wide && onHome) {
                    NavigationRail(Modifier.width(96.dp), containerColor = MaterialTheme.colorScheme.background) {
                        Tab.entries.forEach {
                            NavigationRailItem(
                                selected = tab == it,
                                onClick = { tab = it },
                                icon = { Icon(painterResource(it.icon), contentDescription = null) },
                                label = { Text(stringResource(it.label), maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
                ReadableWidth(Modifier.weight(1f), max = if (twoPane) Dp.Infinity else 840.dp) {
                    NavHost(
                        navigation, startDestination = "home",
                        enterTransition = { slideInHorizontally(motion()) { it / 8 } + fadeIn(motion()) },
                        exitTransition = { fadeOut(motion()) },
                        popEnterTransition = { fadeIn(motion()) },
                        popExitTransition = { slideOutHorizontally(motion()) { it / 8 } + fadeOut(motion()) },
                        predictivePopEnterTransition = { fadeIn(motion()) },
                        predictivePopExitTransition = { slideOutHorizontally(motion()) { it / 8 } + fadeOut(motion()) },
                    ) {
                        composable("home") {
                            val open: (Long) -> Unit = { navigation.navigate("details?id=$it") { launchSingleTop = true } }
                            BackHandler(enabled = tab != Tab.DASHBOARD) { tab = Tab.DASHBOARD }
                            when (tab) {
                                Tab.DASHBOARD -> DashboardScreen(
                                    viewModel, current, bottomBar,
                                    onOpen = open,
                                    onAdd = { navigation.navigate("edit") { launchSingleTop = true } },
                                )
                                Tab.STATISTICS -> StatisticsScreen(viewModel, current, bottomBar)
                                Tab.SUBSCRIPTIONS -> if (twoPane) {
                                    Row(Modifier.fillMaxSize()) {
                                        CompositionLocalProvider(LocalCurrentSubscription provides paneId) {
                                            Box(Modifier.weight(0.42f).fillMaxHeight()) {
                                                SubscriptionsScreen(
                                                    viewModel, current, bottomBar,
                                                    onOpen = { paneId = it },
                                                    onAdd = { navigation.navigate("edit") { launchSingleTop = true } },
                                                    onEdit = { navigation.navigate("edit?id=$it") { launchSingleTop = true } },
                                                )
                                            }
                                        }
                                        Box(Modifier.weight(0.58f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                            val shown = paneId?.takeIf { id -> subscriptions.orEmpty().any { it.subscription.id == id } }
                                            if (shown != null) {
                                                key(shown) {
                                                    DetailsScreen(
                                                        viewModel, shown,
                                                        onBack = { paneId = null },
                                                        onEdit = { navigation.navigate("edit?id=$shown") { launchSingleTop = true } },
                                                        showBack = false,
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    painterResource(R.drawable.ic_list), contentDescription = null,
                                                    modifier = Modifier.size(72.dp).alpha(0.2f),
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    SubscriptionsScreen(
                                        viewModel, current, bottomBar,
                                        onOpen = open,
                                        onAdd = { navigation.navigate("edit") { launchSingleTop = true } },
                                        onEdit = { navigation.navigate("edit?id=$it") { launchSingleTop = true } },
                                    )
                                }
                                Tab.SETTINGS -> if (twoPane) {
                                    val show: (String) -> Unit = { route ->
                                        settingsPane.navigate(route) {
                                            popUpTo("pane-empty")
                                            launchSingleTop = true
                                        }
                                    }
                                    Row(Modifier.fillMaxSize()) {
                                        CompositionLocalProvider(LocalCurrentSettingsPage provides settingsRoute?.let(::listedRoute)) {
                                            Box(Modifier.weight(0.36f).fillMaxHeight()) {
                                                SettingsScreen(current, bottomBar) { show(it.route) }
                                            }
                                        }
                                        Box(Modifier.weight(0.64f).fillMaxHeight()) {
                                            NavHost(
                                                settingsPane, startDestination = "pane-empty",
                                                enterTransition = { fadeIn(motion()) },
                                                exitTransition = { fadeOut(motion()) },
                                                popEnterTransition = { fadeIn(motion()) },
                                                popExitTransition = { fadeOut(motion()) },
                                            ) {
                                                composable("pane-empty") {
                                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            painterResource(R.drawable.ic_settings), contentDescription = null,
                                                            modifier = Modifier.size(72.dp).alpha(0.2f),
                                                        )
                                                    }
                                                }
                                                settingsPages(viewModel, current, settingsPane)
                                            }
                                        }
                                    }
                                } else {
                                    SettingsScreen(current, bottomBar) { page ->
                                        navigation.navigate(page.route) { launchSingleTop = true }
                                    }
                                }
                            }
                        }
                        settingsPages(viewModel, current, navigation)
                        composable("details?id={id}", idArgument) { entry ->
                            val id = entry.arguments!!.getLong("id")
                            DetailsScreen(
                                viewModel, id,
                                onBack = dropUnlessResumed { navigation.popBackStack() },
                                onEdit = { navigation.navigate("edit?id=$id") { launchSingleTop = true } },
                            )
                        }
                        composable("edit?id={id}", idArgument) { entry ->
                            EditScreen(
                                viewModel, entry.arguments!!.getLong("id"), current.mainCurrencyCode!!,
                                onDone = dropUnlessResumed { navigation.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 仅保留本机可用的设置页面。 */
private fun NavGraphBuilder.settingsPages(viewModel: AppViewModel, current: AppSettings, navigation: NavHostController) {
    val back: () -> Unit = { navigation.popBackStack() }
    composable(SettingsPage.FOLDERS.route) { FoldersScreen(viewModel, dropUnlessResumed { back() }) }
    composable(SettingsPage.CATEGORIES.route) { CategoriesScreen(viewModel, dropUnlessResumed { back() }) }
    composable(SettingsPage.NOTIFICATIONS.route) { NotificationsScreen(viewModel, current, dropUnlessResumed { back() }) }
    composable(SettingsPage.THEME.route) { ThemeScreen(viewModel, current, dropUnlessResumed { back() }) }
    composable(SettingsPage.DISPLAY.route) { DisplayScreen(viewModel, current.display, dropUnlessResumed { back() }) }
    composable(SettingsPage.DATA.route) { DataScreen(viewModel, dropUnlessResumed { back() }) }
    composable("brick_breaker") { BrickBreakerScreen(dropUnlessResumed { back() }) }
    composable(SettingsPage.ABOUT.route) {
        AboutScreen(
            dropUnlessResumed { back() },
            onGame = { navigation.navigate("brick_breaker") { launchSingleTop = true } },
        )
    }
    composable(SettingsPage.BUDGET.route) { BudgetScreen(viewModel, current, dropUnlessResumed { back() }) }
}

private fun listedRoute(route: String): String? = when (route) {
    "brick_breaker" -> SettingsPage.ABOUT.route
    "pane-empty" -> null
    else -> route
}

/** 保持平板上的内容宽度。 */
@Composable
private fun ReadableWidth(modifier: Modifier = Modifier, max: Dp = 840.dp, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = max).fillMaxSize()) { content() }
    }
}
