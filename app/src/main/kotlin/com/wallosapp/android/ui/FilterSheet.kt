@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.wallosapp.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wallosapp.android.R
import com.wallosapp.android.data.SubscriptionDetails
import com.wallosapp.core.FilterItem
import com.wallosapp.core.Filters
import com.wallosapp.core.Notice
import com.wallosapp.core.Renewal
import java.time.LocalDate

fun SubscriptionDetails.filterItem(today: LocalDate, noCategory: Long) = with(subscription) {
    FilterItem(
        categoryIds = categories.map { it.id }.toSet().ifEmpty { setOf(noCategory) },
        folderId = folderId,
        inactive = inactive,
        cycle = cycle,
        autoRenew = false,
        notify = notify,
        hasCancellationDate = cancellationDate != null,
        paid = isPaid(today),
    )
}

/** Keeps the choices through rotation and a visit to another screen. */
val FiltersSaver = listSaver<Filters, String>(
    save = { filters ->
        with(filters) {
            listOf(
                categories.joinToString(","), folders.joinToString(","),
                inactive?.toString().orEmpty(), "",
                notices.joinToString(",") { it.name }, paid?.toString().orEmpty(),
            )
        }
    },
    restore = { saved ->
        fun ids(text: String) = text.split(",").mapNotNull { it.toLongOrNull() }.toSet()
        Filters(
            ids(saved[0]), ids(saved[1]), saved[2].toBooleanStrictOrNull(),
            null,
            Notice.entries.filter { it.name in saved[4].split(",") }.toSet(),
            saved[5].toBooleanStrictOrNull(),
        )
    },
)

private fun <T> Set<T>.toggle(value: T): Set<T> = if (value in this) this - value else this + value

private class Option(val title: String, val selected: Boolean, val toggled: Filters)

/** The web list's filter menu. Only choices that some subscription uses are offered. */
@Composable
fun FilterSheet(
    viewModel: AppViewModel,
    subscriptions: List<SubscriptionDetails>,
    today: LocalDate,
    filters: Filters,
    onChange: (Filters) -> Unit,
    onClose: () -> Unit,
    hideDisabled: Boolean = false,
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    var creating by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.filter), Modifier.weight(1f), style = MaterialTheme.typography.titleLargeEmphasized)
                TextButton(onClick = { onChange(Filters()) }, enabled = !filters.isEmpty) {
                    Text(stringResource(R.string.clear_filters))
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.category), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { name = ""; creating = true }) {
                    Icon(painterResource(R.drawable.ic_add), null, Modifier.size(18.dp))
                    Text("新建分类")
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    selectedLabelColor = MaterialTheme.colorScheme.onSurface)
                FilterChip(selected = filters.categories.isEmpty(), onClick = { onChange(filters.copy(categories = emptySet())) },
                    label = { Text("全部") }, colors = colors)
                categories.forEach { category ->
                    FilterChip(selected = category.id in filters.categories,
                        onClick = { onChange(filters.copy(categories = filters.categories.toggle(category.id))) },
                        label = { Text(categoryLabel(category.name)) }, colors = colors)
                }
            }
            Section(R.string.folder, folders.map {
                Option(it.name, it.id in filters.folders, filters.copy(folders = filters.folders.toggle(it.id)))
            }, onChange)
            if (!hideDisabled) {
                Section(R.string.state, listOf(false to R.string.enabled, true to R.string.disabled).map { (value, label) ->
                    Option(stringResource(label), filters.inactive == value, filters.copy(inactive = value.takeIf { filters.inactive != it }))
                }, onChange)
            }
        }
    }
    if (creating) {
        val duplicate = categories.any { categoryLabel(it.name).equals(name.trim(), ignoreCase = true) ||
            it.name.equals(name.trim(), ignoreCase = true) } || name.trim() == "全部"
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("新建分类") },
            text = {
                Column {
                    Field(name, { name = it.take(40) }, R.string.name, Modifier.fillMaxWidth())
                    if (duplicate) Text("分类已存在", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                ConfirmButton(R.string.ok, enabled = name.isNotBlank() && !duplicate) {
                    val chosen = name.trim()
                    creating = false
                    scope.launch { viewModel.createCategory(chosen) }
                }
            },
            dismissButton = { CancelButton { creating = false } }
        )
    }

}

@Composable
private fun Section(title: Int, options: List<Option>, onChange: (Filters) -> Unit) {
    if (options.isEmpty()) return
    SectionTitle(title)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach {
            FilterChip(selected = it.selected, onClick = { onChange(it.toggled) }, label = { Text(it.title) })
        }
    }
}
