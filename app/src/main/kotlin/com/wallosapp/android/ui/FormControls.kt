@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.wallosapp.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.wallosapp.android.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/*
 * Stock Material components with one shared look: filled, large rounded corners.
 */

@Composable
private fun fieldColors(container: Color) = TextFieldDefaults.colors(
    focusedContainerColor = androidx.compose.ui.graphics.lerp(container, Color.Black, .075f),
    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
    cursorColor = MaterialTheme.colorScheme.onSurface,
    selectionColors = androidx.compose.foundation.text.selection.TextSelectionColors(
        handleColor = MaterialTheme.colorScheme.onSurfaceVariant,
        backgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = .14f),
    ),
    unfocusedContainerColor = container,
    errorContainerColor = MaterialTheme.colorScheme.errorContainer,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
)

@Composable
fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: Int,
    modifier: Modifier = Modifier,
    error: Int? = null,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    // Dialogs are already this colour and need the next one up.
    container: Color = MaterialTheme.colorScheme.surface,
) {
    TextField(
        value, onValueChange, modifier.inputOutline(),
        label = { Text(stringResource(label)) },
        readOnly = readOnly,
        singleLine = singleLine,
        minLines = minLines,
        isError = error != null,
        supportingText = error?.let { { Text(stringResource(it)) } },
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        shape = MaterialTheme.shapes.medium,
        colors = fieldColors(container),
    )
}

private val mistOutline = Color(0xFF94AACA)
internal val formBlue = Color(0xFF2866DB)

@Composable
internal fun SubscriptionField(
    value: String, onValueChange: (String) -> Unit, label: Int, modifier: Modifier,
    error: Int? = null, singleLine: Boolean = true, minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    readOnly: Boolean = false, trailingIcon: (@Composable () -> Unit)? = null,
) {
    val title = stringResource(label)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = pageInk)
        OutlinedTextField(
            value, onValueChange, Modifier.fillMaxWidth().semantics { contentDescription = title },
            readOnly = readOnly, singleLine = singleLine, minLines = minLines,
            keyboardOptions = keyboardOptions, trailingIcon = trailingIcon,
            placeholder = if (!singleLine) { { Text("选填") } } else null,
            isError = error != null,
            supportingText = error?.let { { Text(stringResource(it)) } },
            shape = RoundedCornerShape(11.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = formBlue, unfocusedBorderColor = mistOutline,
                cursorColor = formBlue, focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
        )
    }
}

/** A short list of choices, in a menu. */
@Composable
fun <T> MenuField(
    label: Int,
    selected: T,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    ExposedDropdownMenuBox(
        expanded,
        {
            focus.clearFocus()
            expanded = it
        },
        modifier,
    ) {
        SubscriptionField(
            options.firstOrNull { it.first == selected }?.second.orEmpty(), {}, label,
            Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            trailingIcon = { Icon(painterResource(R.drawable.ic_chevron_down), null, Modifier.rotate(if (expanded) 180f else 0f)) },
        )
        ExposedDropdownMenu(
            expanded, { expanded = false },
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            options.forEachIndexed { index, (key, text) ->
                SelectableDropdownMenuItem(
                    selected = key == selected,
                    onClick = {
                        onSelect(key)
                        expanded = false
                    },
                    text = { Text(text) },
                    shapes = MenuDefaults.itemShape(index, options.size),
                    modifier = Modifier.padding(horizontal = 4.dp),
                    selectedLeadingIcon = { Icon(painterResource(R.drawable.ic_done), contentDescription = null) },
                )
            }
        }
    }
}

/** A read-only field that opens something else when tapped. */
@Composable
internal fun TapField(
    value: String,
    label: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: @Composable () -> Unit = { Icon(painterResource(R.drawable.ic_chevron_down), null) },
    // Left uncovered, so a button at the end of the field keeps its own tap.
    buttonWidth: Int = 0,
    container: Color = MaterialTheme.colorScheme.surface,
) {
    val description = "${stringResource(label)}: $value"
    val focus = LocalFocusManager.current
    Box(modifier) {
        Field(value, {}, label, Modifier.fillMaxWidth(), readOnly = true, trailingIcon = trailingIcon, container = container)
        Box(
            Modifier
                .matchParentSize()
                .padding(end = buttonWidth.dp)
                .clip(MaterialTheme.shapes.large)
                // Otherwise closing what opens gives the last field its focus and keyboard back.
                .clickable(role = Role.Button) {
                    focus.clearFocus()
                    onClick()
                }
                .semantics { contentDescription = description },
        )
    }
}

/** [image] is a logo or payment icon to show beside the title. */
class Choice<T>(val key: T, val title: String, val detail: String? = null, val image: String? = null)

/** A long list of choices, in a searchable bottom sheet. */
@Composable
fun <T> SheetField(
    label: Int,
    value: String,
    choices: List<Choice<T>>,
    selected: Set<T>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    multiple: Boolean = false,
    container: Color = MaterialTheme.colorScheme.surface,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    TapField(value, label, { open = true }, modifier, container = container)
    if (!open) return

    var query by rememberSaveable { mutableStateOf("") }
    val shown = choices.filter {
        query.isBlank() || it.title.contains(query.trim(), ignoreCase = true) || it.detail?.contains(query.trim(), ignoreCase = true) == true
    }
    ModalBottomSheet(
        onDismissRequest = { open = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.titleLargeEmphasized)
            Field(
                query, { query = it }, R.string.search, Modifier.fillMaxWidth(),
                trailingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            )
            LazyColumn(
                Modifier.weight(1f, fill = false).heightIn(max = 480.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(CARD_GAP),
            ) {
                itemsIndexed(shown) { index, choice ->
                    val checked = choice.key in selected
                    SegmentedListItem(
                        onClick = {
                            onSelect(choice.key)
                            if (!multiple) open = false
                        },
                        shapes = segment(index, shown.size),
                        colors = segmentColors(),
                        leadingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (multiple) Checkbox(checked, onCheckedChange = null) else RadioButton(checked, onClick = null)
                                choice.image?.let { SubscriptionIcon(choice.title, it, size = 32.dp) }
                            }
                        },
                        trailingContent = choice.detail?.let { { Text(it) } },
                    ) { Text(choice.title) }
                }
            }
            if (multiple) {
                Button(onClick = { open = false }, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.ok))
                }
            }
        }
    }
}

/** [value] is an ISO date. */
@Composable
fun DateField(
    label: Int,
    value: String?,
    onChange: (String?) -> Unit,
    clearable: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val shape = RoundedCornerShape(11.dp)
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall, color = pageInk)
        Box(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape)
                .border(if (open) 2.dp else 1.dp, if (open) formBlue else mistOutline, shape)
                .clickable { focus.clearFocus(); open = true }.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = androidx.compose.ui.Alignment.CenterStart,
        ) {
            Text(value ?: stringResource(R.string.not_set), style = MaterialTheme.typography.bodyLarge)
        }
    }
    if (open) {
        // The picker counts in UTC.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (value?.let(LocalDate::parse) ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                ConfirmButton(R.string.ok, enabled = state.selectedDateMillis != null) {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                    open = false
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (clearable && value != null) {
                        TextButton(onClick = { onChange(null); open = false }) {
                            Text(stringResource(R.string.clear))
                        }
                    }
                    CancelButton { open = false }
                }
            },
        ) {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    val calendar = state.displayMode == androidx.compose.material3.DisplayMode.Picker
                    TextButton(onClick = {
                        state.displayMode = if (calendar) androidx.compose.material3.DisplayMode.Input
                            else androidx.compose.material3.DisplayMode.Picker
                    }) { Text(if (calendar) "手动输入" else "日历") }
                }
                DatePicker(state, title = null, headline = null, showModeToggle = false)
            }
        }
    }
}

/** The whole row toggles, not only the switch. Filled like a field, unless it sits on a [Panel]. */
@Composable
fun SwitchRow(label: Int, checked: Boolean, onPanel: Boolean = false, onChange: (Boolean) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (onPanel) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(checked, role = Role.Switch, onValueChange = onChange)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(label), Modifier.weight(1f))
            Switch(checked, onCheckedChange = null)
        }
    }
}

/** 密码或 API 密钥：隐藏输入，不随界面状态写入磁盘。 */
@Composable
fun SecretField(
    value: String,
    onChange: (String) -> Unit,
    label: Int,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    Field(
        value, onChange, label, modifier, container = container,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        visualTransformation = PasswordVisualTransformation(),
    )
}

@Composable
private fun Modifier.inputOutline() = border(
    1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .48f), MaterialTheme.shapes.medium,
)
