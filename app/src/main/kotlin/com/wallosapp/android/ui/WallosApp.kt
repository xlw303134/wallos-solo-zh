@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.wallosapp.android.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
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
    SUBSCRIPTIONS(R.string.tab_subscriptions, R.drawable.ic_list),
    SETTINGS(R.string.tab_settings, R.drawable.ic_settings),
}

private fun <T> motion() = tween<T>(durationMillis = 215, easing = androidx.compose.animation.core.FastOutSlowInEasing)

@Composable
fun WallosApp(viewModel: AppViewModel) {
    Box {
        AppContent(viewModel)
        RenewalHost(viewModel)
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

    Surface(color = pageBase, contentColor = pageInk) {
        val current = settings ?: return@Surface
        if (!current.isSetUp) {
            LaunchedEffect(Unit) { viewModel.setUp("CNY") }
            return@Surface
        }
        DataNoticeDialog(viewModel)

        val navigation = rememberNavController()
        var tab by rememberSaveable { mutableStateOf(Tab.SUBSCRIPTIONS) }
        val bottomTabs: @Composable () -> Unit = {
            Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center) {
                val palette = MaterialTheme.colorScheme
                Surface(Modifier.widthIn(max = 296.dp).fillMaxWidth(), shape = RoundedCornerShape(32.dp),
                    shadowElevation = 7.dp, border = BorderStroke(1.dp, palette.outlineVariant),
                    color = palette.surface) {
                    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
                    val position = animateFloatAsState(tab.ordinal.toFloat(), tween(175), label = "tab")
                    // Draw one moving indicator. Reading its position here only invalidates drawing.
                    Row(Modifier.fillMaxWidth().selectableGroup().padding(5.dp).pointerInput(rtl) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, _ ->
                                val index = (change.position.x * Tab.entries.size / size.width).toInt().coerceIn(0, Tab.entries.lastIndex)
                                val target = Tab.entries[if (rtl) Tab.entries.lastIndex - index else index]
                                if (target != tab) tab = target
                                change.consume()
                            },
                        )
                    }.drawBehind {
                        val gap = 64.dp.toPx()
                        val w = (size.width - gap) / 2
                        val index = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl)
                            Tab.entries.lastIndex - position.value else position.value
                        drawRoundRect(palette.surfaceContainerHighest, Offset(index * (w + gap), 0f),
                            Size(w, size.height), CornerRadius(size.height / 2))
                    }) {
                        Tab.entries.forEach { destination ->
                            if (destination == Tab.SETTINGS) {
                                Box(Modifier.width(64.dp).heightIn(min = 54.dp), contentAlignment = Alignment.Center) {
                                    Surface(
                                        onClick = { navigation.navigate("edit") { launchSingleTop = true } },
                                        shape = CircleShape, color = formBlue,
                                        contentColor = androidx.compose.ui.graphics.Color.White,
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_subscription), Modifier.size(24.dp))
                                        }
                                    }
                                }
                            }
                            val active = tab == destination
                            val ink = if (active) palette.onSurface else palette.onSurfaceVariant
                            Column(
                                Modifier.weight(1f).heightIn(min = 54.dp).selectable(
                                    selected = active, role = Role.Tab,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null, onClick = { if (!active) tab = destination },
                                ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(painterResource(destination.icon), null, Modifier.size(20.dp), tint = ink)
                                Text(stringResource(destination.label), maxLines = 1, softWrap = false,
                                    color = ink, style = MaterialTheme.typography.labelMedium)
                            }
                        }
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
        val idArgument = listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })

        val route = navigation.currentBackStackEntryAsState().value?.destination?.route
        val view = androidx.compose.ui.platform.LocalView.current
        val darkStatusIcons = route != "details?id={id}" && pageBase.luminance() > .5f
        androidx.compose.runtime.SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            androidx.core.view.WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = darkStatusIcons
        }
        val twoPane =
            with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= 840.dp
        var paneId by rememberSaveable { mutableStateOf<Long?>(null) }
        val settingsPane = rememberNavController()
        val settingsRoute = settingsPane.currentBackStackEntryAsState().value?.destination?.route
        CompositionLocalProvider(LocalLogoFile provides viewModel::logoFile) {
            NavHost(
                navigation, startDestination = "home",
                enterTransition = { slideInHorizontally(motion()) { it } },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { slideOutHorizontally(motion()) { it } },
                predictivePopEnterTransition = { EnterTransition.None },
                predictivePopExitTransition = { ExitTransition.None },
            ) {
                composable("home") {
                    val open: (Long) -> Unit = { navigation.navigate("details?id=$it") { launchSingleTop = true } }
                    BackHandler(enabled = tab != Tab.SUBSCRIPTIONS) { tab = Tab.SUBSCRIPTIONS }
                    val tabState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                    // The bar and the split layout stay with the home entry throughout transitions.
                    Column(Modifier.fillMaxSize().background(if (tab == Tab.SUBSCRIPTIONS) MaterialTheme.colorScheme.surface else pageBase)) {
                        ReadableWidth(Modifier.weight(1f), max = if (twoPane) Dp.Infinity else 840.dp) {
                            tabState.SaveableStateProvider(tab.name) {
                                when (tab) {
                                    Tab.SUBSCRIPTIONS -> if (twoPane) {
                                        Row(Modifier.fillMaxSize()) {
                                            CompositionLocalProvider(LocalCurrentSubscription provides paneId) {
                                                Box(Modifier.weight(0.42f).fillMaxHeight()) {
                                                    SubscriptionsScreen(
                                                        viewModel, current, {},
                                                        onOpen = { paneId = it },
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
                                                    Text("选择订阅查看详情", style = MaterialTheme.typography.bodyMedium)
                                                }
                                            }
                                        }
                                    } else {
                                        SubscriptionsScreen(
                                            viewModel, current, {},
                                            onOpen = open,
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
                                                    SettingsScreen(current, {}) { show(it.route) }
                                                }
                                            }
                                            Box(Modifier.weight(0.64f).fillMaxHeight()) {
                                                NavHost(
                                                    settingsPane, startDestination = "pane-empty",
                                                    enterTransition = { slideInHorizontally(motion()) { it } },
                                                    exitTransition = { ExitTransition.None },
                                                    popEnterTransition = { EnterTransition.None },
                                                    popExitTransition = { slideOutHorizontally(motion()) { it } },
                                                    predictivePopEnterTransition = { EnterTransition.None },
                                                    predictivePopExitTransition = { ExitTransition.None },
                                                ) {
                                                    composable("pane-empty") {
                                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                            Text("选择一项设置", style = MaterialTheme.typography.bodyMedium)
                                                        }
                                                    }
                                                    settingsPages(viewModel, current, settingsPane)
                                                }
                                            }
                                        }
                                    } else {
                                        SettingsScreen(current, {}) { page ->
                                            navigation.navigate(page.route) { launchSingleTop = true }
                                        }
                                    }
                                }
                            }
                        }
                        bottomTabs()
                    }
                }
                settingsPages(viewModel, current, navigation)
                composable("details?id={id}", idArgument) { entry ->
                    val id = entry.arguments!!.getLong("id")
                    ReadableWidth(Modifier.background(pageBase)) {
                        DetailsScreen(
                            viewModel, id,
                            onBack = dropUnlessResumed { navigation.popBackStack() },
                            onEdit = { navigation.navigate("edit?id=$id") { launchSingleTop = true } },
                        )
                    }
                }
                composable("edit?id={id}", idArgument) { entry ->
                    ReadableWidth(Modifier.background(pageBase)) {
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

/** 仅保留本机可用的设置页面。 */
private fun NavGraphBuilder.settingsPages(viewModel: AppViewModel, current: AppSettings, navigation: NavHostController) {
    val back: () -> Unit = { navigation.popBackStack() }
    composable(SettingsPage.THEME.route) { ThemeScreen(viewModel, current, dropUnlessResumed { back() }) }
    composable(SettingsPage.DISPLAY.route) { DisplayScreen(viewModel, current.display, dropUnlessResumed { back() }) }
    composable(SettingsPage.DATA.route) { DataScreen(viewModel, dropUnlessResumed { back() }) }
    composable(SettingsPage.ABOUT.route) { AboutScreen(dropUnlessResumed { back() }) }
}

private fun listedRoute(route: String): String? = when (route) {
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
