@file:OptIn(ExperimentalMaterial3Api::class)

package com.wallosapp.android.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.wallosapp.android.R
import com.wallosapp.core.Display
import com.wallosapp.core.DisplaySettings
import com.wallosapp.core.UPCOMING_LIMITS

/** The web app's display settings, in its order. */
@Composable
fun DisplaySection(viewModel: AppViewModel, display: DisplaySettings) {
    @Composable
    fun row(setting: Display, label: Int) = SwitchRow(label, setting in display, onPanel = true) { viewModel.setDisplay(setting, it) }

    Heading(R.string.price)
    Panel {
        row(Display.MONTHLY_PRICE, R.string.show_monthly_price)
    }

    Panel { row(Display.PROGRESS, R.string.show_progress) }

    Heading(R.string.disabled_subscriptions)
    Panel {
        row(Display.DISABLED_TO_BOTTOM, R.string.disabled_to_bottom)
    }

}

@Composable
private fun Heading(label: Int) {
    Text(stringResource(label), style = MaterialTheme.typography.titleSmallEmphasized)
}
