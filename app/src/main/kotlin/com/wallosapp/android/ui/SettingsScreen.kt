@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.wallosapp.android.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.res.stringResource
import com.wallosapp.android.R
import com.wallosapp.android.data.AppSettings

enum class SettingsPage(val route: String, val title: Int, val icon: Int) {
    BUDGET("budget", R.string.budget, R.drawable.ic_budget),
    CATEGORIES("categories", R.string.categories, R.drawable.ic_category),
    FOLDERS("folders", R.string.folders, R.drawable.ic_folder),
    NOTIFICATIONS("notifications", R.string.notifications, R.drawable.ic_notifications),
    THEME("theme", R.string.theme, R.drawable.ic_theme),
    DISPLAY("display", R.string.display, R.drawable.ic_display),
    DATA("data", R.string.your_data, R.drawable.ic_download),
    ABOUT("about", R.string.about, R.drawable.ic_info),
}

/** 宽屏分栏时，与设置列表并排打开的页面。 */
val LocalCurrentSettingsPage = compositionLocalOf<String?> { null }

@Composable
fun SettingsScreen(
    settings: AppSettings,
    bottomBar: @Composable () -> Unit,
    onOpen: (SettingsPage) -> Unit,
) {
    TabPage(bottomBar) {
        val open = LocalCurrentSettingsPage.current
        Panel {
            SettingsPage.entries.forEach { page ->
                PanelRow(stringResource(page.title), page.icon, selected = open == page.route) { onOpen(page) }
            }
        }
    }
}
