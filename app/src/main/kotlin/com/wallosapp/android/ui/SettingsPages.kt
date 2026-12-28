@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.wallosapp.android.ui

import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wallosapp.android.R
import com.wallosapp.android.data.AppSettings

/** A page reached from the settings list: a title, a way back and one scrolling column. */
@Composable
fun SubPage(title: Int, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        topBar = { TopAppBar(colors = barColors(), title = { Text(stringResource(title)) }, navigationIcon = { BackButton(onBack) }) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun ThemeScreen(viewModel: AppViewModel, settings: AppSettings, onBack: () -> Unit) {
    SubPage(R.string.theme, onBack) { ThemeSection(viewModel, settings) }
}

@Composable
fun DisplayScreen(viewModel: AppViewModel, display: com.wallosapp.core.DisplaySettings, onBack: () -> Unit) {
    SubPage(R.string.display, onBack) { DisplaySection(viewModel, display) }
}

@Composable
fun DataScreen(viewModel: AppViewModel, onBack: () -> Unit) {
    SubPage(R.string.your_data, onBack) { DataSection(viewModel) }
}

/** The app itself: who made it, under which license, and where to report problems. */
@Composable
fun AboutScreen(onBack: () -> Unit, onGame: () -> Unit) {
    // Taps on the version in quick succession.
    var taps by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    SubPage(R.string.about, onBack) {
        WallosLogo(56.dp)
        Panel {
            // The version answers a tap like a button, but nothing hints at it beforehand.
            Box(
                Modifier.clickable {
                    val now = SystemClock.elapsedRealtime()
                    taps = if (now - lastTap < 1000) taps + 1 else 1
                    lastTap = now
                    if (taps == 5) {
                        taps = 0
                        onGame()
                    }
                },
            ) { PanelRow(version, overline = stringResource(R.string.version)) }
        }
        val web = LocalUriHandler.current
        Panel {
            listOf(
                R.string.project_page to "https://github.com/ellite/Wallos",
                R.string.license to "https://www.gnu.org/licenses/gpl-3.0.en.html",
                R.string.issues to "https://github.com/ellite/Wallos/issues",
                R.string.author to "https://henrique.pt/",
                R.string.credit_material to "https://fonts.google.com/icons",
                R.string.credit_barlow to "https://github.com/jpt-type/Barlow",
            ).forEach { (label, address) ->
                PanelRow(stringResource(label), R.drawable.ic_open) { runCatching { web.openUri(address) } }
            }
        }
        // Placeholder until the store page exists; the application ID is still undecided.
        Panel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.rate_prompt), style = MaterialTheme.typography.bodyLarge)
                ConfirmButton(R.string.rate_button) {
                    runCatching { web.openUri("https://play.google.com/store/apps/details?id=${context.packageName}") }
                }
            }
        }
        Text(
            stringResource(R.string.disclaimer),
            Modifier.padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
