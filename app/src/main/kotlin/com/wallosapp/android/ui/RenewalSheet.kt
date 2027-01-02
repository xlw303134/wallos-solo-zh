@file:OptIn(ExperimentalMaterial3Api::class)

package com.wallosapp.android.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wallosapp.android.R
import com.wallosapp.core.BillingSchedule
import com.wallosapp.core.Cycle

/** All entry points, including swipe actions, ask before recording a renewal. */
@Composable
fun RenewalHost(viewModel: AppViewModel) {
    val id = viewModel.renewal.collectAsStateWithLifecycle().value ?: return
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val item = subscriptions?.firstOrNull { it.subscription.id == id } ?: return
    val sub = item.subscription
    var periods by rememberSaveable(id) { mutableIntStateOf(1) }
    val next = remember(sub, today, periods) {
        BillingSchedule.manualRenewal(sub.nextPayment, sub.frequency, sub.cycle, today, periods, sub.anchorDate)
    }
    ModalBottomSheet(onDismissRequest = viewModel::dismissRenewal, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(sub.name, style = MaterialTheme.typography.titleMedium)
                    Text(formatMoney(sub.price, item.currency),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(1, 3, 12).forEachIndexed { index, count ->
                    SegmentedButton(
                        selected = periods == count, onClick = { periods = count },
                        shape = SegmentedButtonDefaults.itemShape(index, 3), icon = {},
                    ) {
                        Text(stringResource(if (sub.cycle == Cycle.MONTHS && sub.frequency == 1)
                            R.string.renew_months else R.string.renew_periods, count))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.price))
                Text(formatMoney(sub.price * periods, item.currency))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.renew_date))
                Text(next?.let(::formatDate) ?: "—")
            }
            Text(stringResource(R.string.renew_hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = viewModel::dismissRenewal, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.cancel))
                }
                Button(onClick = { next?.let { viewModel.confirmRenewal(sub, periods, it) } },
                    enabled = next != null, modifier = Modifier.weight(2f)) {
                    Text(stringResource(R.string.renew_confirm))
                }
            }
        }
    }
}
