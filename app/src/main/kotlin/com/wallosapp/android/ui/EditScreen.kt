@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.wallosapp.android.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wallosapp.android.R
import com.wallosapp.android.data.Subscription
import com.wallosapp.android.data.SubscriptionDetails
import com.wallosapp.core.BillingSchedule
import com.wallosapp.core.Cycle
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Waits for the data the form starts from, so its saved state is only set once. */
@Composable
fun EditScreen(viewModel: AppViewModel, id: Long, mainCurrencyCode: String, onDone: () -> Unit) {
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val existing = subscriptions?.firstOrNull { it.subscription.id == id }
    val main = currencies.firstOrNull { it.code == mainCurrencyCode }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface, contentColor = pageInk,
        topBar = {
            TopAppBar(
                colors = barColors(MaterialTheme.colorScheme.surface),
                title = { Text(stringResource(if (id == 0L) R.string.add_subscription else R.string.edit_subscription)) },
                navigationIcon = { BackButton(onDone) },
            )
        },
    ) { padding ->
        val ready = main != null && (id == 0L || existing != null)
        if (!ready) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { LoadingIndicator() }
        } else {
            Form(viewModel, existing, main!!.id, Modifier.padding(padding), onDone)
        }
    }
}

private fun parsePrice(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

@Composable
private fun Form(
    viewModel: AppViewModel,
    existing: SubscriptionDetails?,
    mainCurrencyId: Long,
    modifier: Modifier,
    onDone: () -> Unit,
) {
    val old = existing?.subscription

    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var price by rememberSaveable { mutableStateOf(old?.price?.let { it.toBigDecimal().stripTrailingZeros().toPlainString() }.orEmpty()) }
    val currencyId = old?.currencyId ?: mainCurrencyId
    val cycle = old?.cycle ?: Cycle.MONTHS
    val frequency = old?.frequency ?: 1
    val today = LocalDate.now()
    var next by rememberSaveable { mutableStateOf((old?.nextPayment ?: today.plusMonths(1)).toString()) }
    var start by rememberSaveable { mutableStateOf(if (old == null) today.toString() else old.startDate?.toString()) }
    fun updateEnd() {
        val base = start?.let(LocalDate::parse) ?: today
        next = BillingSchedule.shift(base, 1, cycle, frequency, base).toString()
    }
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    var selectedCategory by rememberSaveable { mutableStateOf<Long?>(null) }
    var notes by rememberSaveable { mutableStateOf(old?.notes.orEmpty()) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = androidx.compose.ui.platform.LocalFocusManager.current

    val priceValue = parsePrice(price)
    val invalidDates = cycle.recurring && start?.let { LocalDate.parse(it) > LocalDate.parse(next) } == true
    val valid = !invalidDates && name.isNotBlank() && priceValue != null
    val field = Modifier.fillMaxWidth()

    // The save button stays put below the scrolling fields.
    Column(modifier.fillMaxSize().imePadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(17.dp),
        ) {
            SubscriptionField(
                name, { name = it }, R.string.name, field,
                error = R.string.required.takeIf { submitted && name.isBlank() },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            SubscriptionField(
                price, { price = it }, R.string.price, field,
                error = R.string.invalid_number.takeIf { submitted && priceValue == null },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            if (categories.isNotEmpty()) {
                val options = categories.map { it.id to categoryLabel(it.name) }
                val selected = selectedCategory ?: existing?.categories?.firstOrNull()?.id ?: categories.first().id
                MenuField(R.string.category, selected, options, { selectedCategory = it }, field)
            }
            if (cycle.recurring) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DateField(R.string.start_date, start, { start = it; updateEnd() }, clearable = true, modifier = Modifier.weight(1f))
                    DateField(R.string.next_payment, next, { next = requireNotNull(it) }, modifier = Modifier.weight(1f))
                }
                if (invalidDates) Text(stringResource(R.string.date_order), color = MaterialTheme.colorScheme.error)
            } else {
                DateField(R.string.payment_date, next, { next = it!! })
            }
            SubscriptionField(notes, { notes = it }, R.string.notes, field, singleLine = false, minLines = 3)
        }

        Button(
            onClick = {
                submitted = true
                if (!valid || saving) return@Button
                val row =
                    (old ?: Subscription(name = "", price = 0.0, currencyId = currencyId, cycle = cycle, frequency = 1, nextPayment = LocalDate.parse(next))).copy(
                        name = name.trim(),
                        price = priceValue!!,
                        currencyId = currencyId,
                        cycle = cycle,
                        frequency = frequency,
                        anchorDate = if (old != null && old.nextPayment.toString() == next && old.startDate?.toString() == start)
                            old.anchorDate else BillingSchedule.anchorDate(start?.let(LocalDate::parse), LocalDate.parse(next), cycle, frequency),
                        nextPayment = LocalDate.parse(next),
                        startDate = start?.let(LocalDate::parse),
                        autoRenew = false,
                        notes = notes.trim(),
                    )
                focus.clearFocus()
                saving = true
                val chosen = selectedCategory?.let { id ->
                    if (id == categories.firstOrNull()?.id) emptySet() else setOf(id)
                } ?: existing?.categories.orEmpty().map { it.id }.toSet()
                scope.launch {
                    if (viewModel.save(row, chosen)) onDone()
                    saving = false
                }
            },
            // Stays as it is while saving, with the progress in it: a greyed-out button looks like nothing is happening.
            colors = ButtonDefaults.buttonColors(containerColor = formBlue, contentColor = androidx.compose.ui.graphics.Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = field.padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 52.dp),
        ) {
            if (saving) {
                LoadingIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                Spacer(Modifier.width(12.dp))
            }
            Text(stringResource(R.string.save))
        }
    }
}
