package com.wallosapp.android.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wallosapp.android.R
import com.wallosapp.android.data.AppSettings
import com.wallosapp.core.statistics

@Composable
fun DashboardScreen(viewModel: AppViewModel, settings: AppSettings, bottomBar: @Composable () -> Unit, onOpen: (Long) -> Unit, onAdd: () -> Unit) {
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val main = currencies.firstOrNull { it.code == settings.mainCurrencyCode }

    val all = subscriptions.orEmpty()
    val stats = statistics(all.map { it.statItem() }, today)
    val due = all.filter { !it.subscription.inactive && it.subscription.cycle.recurring && !it.isPaid(today) }
        .sortedBy { it.subscription.nextPayment }
    val overdue = due.filter { !it.subscription.autoRenew && it.subscription.nextPayment.isBefore(today) }
    val upcoming = due.filter { !it.subscription.nextPayment.isBefore(today) }.take(settings.display.upcoming)

    TabPage(bottomBar, centered = subscriptions?.isEmpty() == true) {
        // Nothing to show yet but the way to start; null means still loading.
        if (subscriptions?.isEmpty() == true) {
            FirstSubscription(onAdd)
            return@TabPage
        }
        if (overdue.isNotEmpty()) {
            SectionTitle(R.string.overdue_renewals)
            Payments(overdue, today, onOpen, overdue = true)
        }

        SectionTitle(R.string.upcoming_payments)
        if (upcoming.isEmpty()) Text(stringResource(R.string.no_upcoming_payments)) else Payments(upcoming, today, onOpen)

        settings.monthlyBudget?.let { budget ->
            SectionTitle(R.string.monthly_budget)
            TileRow { BudgetTiles(R.string.monthly_cost, stats.monthly, budget, main) }
        }
        PeriodTiles(settings.budget, all, today, main)

        // Lists from here, to break up the rows of tiles.
        SectionTitle(R.string.your_subscriptions)
        Panel {
            FigureLine(R.string.active_subscriptions, stats.activeCount.toString())
            FigureLine(R.string.monthly_cost, formatMoney(stats.monthly, main))
            FigureLine(R.string.yearly_cost, formatMoney(stats.yearly, main))
        }
    }
}
