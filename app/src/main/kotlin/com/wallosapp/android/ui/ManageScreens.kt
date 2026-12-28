@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.wallosapp.android.ui

import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wallosapp.android.R
import java.time.LocalDate
import com.wallosapp.android.data.AppSettings
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import com.wallosapp.android.data.Category
import com.wallosapp.android.data.Currency
import com.wallosapp.android.data.Folder

private const val CLOSED = -1L
private const val NEW = 0L

fun parseAmount(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }

fun plainNumber(value: Double): String = value.toBigDecimal().stripTrailingZeros().toPlainString()

/** One text value, with an optional delete. */
@Composable
fun InputDialog(
    title: String,
    label: Int,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    help: Int? = null,
    number: Boolean = false,
    valid: (String) -> Boolean = { it.isNotBlank() },
    onDelete: (() -> Unit)? = null,
    /** More controls, given what is typed so far. */
    extra: @Composable (String) -> Unit = {},
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(
                    text, { text = it }, label, Modifier.fillMaxWidth(),
                    container = MaterialTheme.colorScheme.surfaceContainerHighest,
                    keyboardOptions = if (number) {
                        KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    } else {
                        KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                    },
                )
                extra(text)
                help?.let { Text(stringResource(it)) }
            }
        },
        // One row, as on the web: delete at the start, away from cancel and save.
        confirmButton = {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                onDelete?.let {
                    TextButton(onClick = it, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        Text(stringResource(R.string.delete))
                    }
                }
                Spacer(Modifier.weight(1f))
                CancelButton(onDismiss)
                Spacer(Modifier.width(8.dp))
                ConfirmButton(R.string.save, enabled = valid(text)) { onSave(text.trim()) }
            }
        },
    )
}

/** A settings list with a title, a hint and an optional add button. */
@Composable
private fun <T> ManagePage(
    title: Int,
    hint: Int?,
    items: List<T>,
    key: (T) -> Long,
    onBack: () -> Unit,
    onAdd: (() -> Unit)?,
    header: (@Composable () -> Unit)? = null,
    /** Set where rows can be dragged into another order; each then gets its grip. */
    onReorder: (suspend (List<T>) -> Boolean)? = null,
    row: @Composable (T, Int, (@Composable () -> Unit)?) -> Unit,
) {
    val list = rememberLazyListState()
    val reorder = rememberReorder(items, key, list, listOfNotNull(hint, header).size) { onReorder?.invoke(it) ?: true }
    Scaffold(
        topBar = { TopAppBar(colors = barColors(), title = { Text(stringResource(title)) }, navigationIcon = { BackButton(onBack) }) },
        floatingActionButton = {
            onAdd?.let {
                AddButton(onClick = it) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.add))
                }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            state = list,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(CARD_GAP),
        ) {
            hint?.let { item { Text(stringResource(it), Modifier.padding(bottom = 12.dp)) } }
            header?.let { item { it() } }
            itemsIndexed(reorder.items, key = { _, it -> key(it) }) { index, item ->
                val id = key(item)
                val lifted = reorder.dragged == id
                // The dragged row follows the finger; the others slide out of its way.
                Box(
                    if (lifted) Modifier.zIndex(1f).graphicsLayer { translationY = reorder.offset } else Modifier.animateItem(),
                ) {
                    row(item, index, onReorder?.let { { DragHandle(reorder, id) } })
                }
            }
        }
    }
}

@Composable
fun CategoriesScreen(viewModel: AppViewModel, onBack: () -> Unit) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val used by viewModel.usedCategoryIds.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableLongStateOf(CLOSED) }
    // The first one is "No category".
    val shown = categories.drop(1)

    ManagePage(
        R.string.categories, R.string.categories_hint, shown, { it.id }, onBack, { editing = NEW },
        onReorder = viewModel::orderCategories,
    ) { category, index, handle ->
        SegmentedListItem(onClick = { editing = category.id }, shapes = segment(index, shown.size), colors = segmentColors(), leadingContent = handle) {
            Text(category.name)
        }
    }

    val category = shown.firstOrNull { it.id == editing }
    if (editing == NEW || category != null) {
        InputDialog(
            title = category?.name ?: stringResource(R.string.new_category),
            label = R.string.name,
            initial = category?.name.orEmpty(),
            onDismiss = { editing = CLOSED },
            onSave = {
                viewModel.saveCategory(category?.copy(name = it) ?: Category(name = it, sortOrder = 0))
                editing = CLOSED
            },
            onDelete = category?.takeIf { it.id !in used }?.let {
                {
                    viewModel.deleteCategory(it)
                    editing = CLOSED
                }
            },
        )
    }
}

/** The web app's default folder colour first. */
private val FOLDER_COLORS = listOf("#657ff1", "#e0574f", "#f29b38", "#f2c94c", "#4caf7d", "#3bb3c3", "#9b6dd6", "#8a8f98")

fun folderColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)

@Composable
fun FoldersScreen(viewModel: AppViewModel, onBack: () -> Unit) {
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableLongStateOf(CLOSED) }

    ManagePage(
        R.string.folders, R.string.folders_hint, folders, { it.id }, onBack, { editing = NEW },
        onReorder = viewModel::orderFolders,
    ) { folder, index, handle ->
        SegmentedListItem(
            onClick = { editing = folder.id },
            shapes = segment(index, folders.size),
            colors = segmentColors(),
            leadingContent = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    handle?.invoke()
                    Box(Modifier.size(20.dp).background(folderColor(folder.color), CircleShape))
                }
            },
        ) { Text(folder.name) }
    }

    val folder = folders.firstOrNull { it.id == editing }
    if (editing == NEW || folder != null) {
        var color by rememberSaveable(editing) { mutableStateOf(folder?.color ?: FOLDER_COLORS.first()) }
        InputDialog(
            title = folder?.name ?: stringResource(R.string.new_folder),
            label = R.string.name,
            initial = folder?.name.orEmpty(),
            onDismiss = { editing = CLOSED },
            onSave = {
                viewModel.saveFolder(folder?.copy(name = it, color = color) ?: Folder(name = it, color = color, sortOrder = 0))
                editing = CLOSED
            },
            onDelete = folder?.let {
                {
                    viewModel.deleteFolder(it)
                    editing = CLOSED
                }
            },
            extra = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FOLDER_COLORS.forEach { option ->
                        RadioButton(
                            selected = option.equals(color, ignoreCase = true),
                            onClick = { color = option },
                            colors = RadioButtonDefaults.colors(selectedColor = folderColor(option), unselectedColor = folderColor(option)),
                        )
                    }
                }
            },
        )
    }
}

