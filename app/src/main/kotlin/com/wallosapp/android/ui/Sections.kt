@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.wallosapp.android.ui


import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wallosapp.android.R

@Composable
fun TabBar(scroll: TopAppBarScrollBehavior, title: Int = R.string.tab_subscriptions, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        colors = barColors(if (title == R.string.tab_subscriptions) MaterialTheme.colorScheme.surface else pageBase), expandedHeight = 56.dp,
        title = { Text(stringResource(title), style = MaterialTheme.typography.titleLarge, maxLines = 1) },
        actions = actions, scrollBehavior = scroll,
    )
}

/** A tab: one scrolling column. */
@Composable
fun TabPage(
    bottomBar: @Composable () -> Unit,
    title: Int,
    actions: @Composable RowScope.() -> Unit = {},
    centered: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        containerColor = pageBase, contentColor = pageInk,
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { TabBar(scroll, title, actions) },
        bottomBar = bottomBar,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            BoxWithConstraints {
                // Scrolling gives the column unlimited height, so the page's own height is the floor for centring.
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = pageInset, vertical = 8.dp),
                    verticalArrangement = if (centered) Arrangement.spacedBy(12.dp, Alignment.CenterVertically) else Arrangement.spacedBy(12.dp),
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
fun SectionTitle(title: Int) {
    Text(stringResource(title), Modifier.padding(top = 6.dp, start = 2.dp), style = MaterialTheme.typography.titleMedium)
}

/** One surface for things that belong together. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(content = content)
    }
}

/** A number and what it is, to go in [Figures]. */
@Composable
fun Figure(label: Int, value: String, modifier: Modifier = Modifier, detail: String? = null) {
    Column(modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(
            stringResource(label), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        detail?.let {
            Text(
                it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Figures on one panel, two to a row. With an odd number the first has a row to itself, so none is left half empty. */
@Composable
fun Figures(vararg figures: @Composable (Modifier) -> Unit) {
    val all = figures.toList()
    val lead = all.size % 2
    val rows = all.take(lead).map { listOf(it) } + all.drop(lead).chunked(2)
    Panel {
        rows.forEachIndexed { index, row ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row { row.forEach { it(Modifier.weight(1f)) } }
        }
    }
}

/** A group of segmented rows. */
@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(CARD_GAP), content = content)
}
