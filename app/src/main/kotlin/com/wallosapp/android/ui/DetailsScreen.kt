@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.wallosapp.android.ui
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import com.wallosapp.core.BillingSchedule
import com.wallosapp.core.Cycle

import androidx.compose.runtime.remember

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import com.wallosapp.android.R

@Composable
fun DetailsScreen(viewModel: AppViewModel, id: Long, onBack: () -> Unit, onEdit: () -> Unit, showBack: Boolean = true) {
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    var confirmPlan by rememberSaveable(id) { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val item = subscriptions?.firstOrNull { it.subscription.id == id }

    val colors = MaterialTheme.colorScheme
    val name = item?.subscription?.name.orEmpty()
    val service = remember(name) { Service.match(name) }
    val tint = Color(service.tint)
    val sky = remember(service, colors.surface) {
        // Deepen the brand colour at the toolbar, then fade into a lightly tinted surface.
        val vivid = when (service) {
            Service.GPT -> Color(0xFF009B7D)
            Service.GEMINI -> Color(0xFF305EED)
            Service.CLAUDE -> Color(0xFFE75D34)
            Service.PROXY -> Color(0xFF246AC9)
            else -> {
                val low = minOf(tint.red, tint.green, tint.blue)
                fun channel(value: Float) = (value + (value - low) * .22f - low * .36f).coerceIn(0f, 1f)
                Color(channel(tint.red), channel(tint.green), channel(tint.blue))
            }
        }
        val base = if (colors.surface.luminance() > .5f) colors.surface else lerp(colors.surface, Color.White, .18f)
        Brush.verticalGradient(
            0f to lerp(vivid, Color.Black, .25f),
            .36f to vivid,
            1f to lerp(base, vivid, .09f),
        )
    }
    Scaffold(
        modifier = Modifier.background(sky),
        containerColor = Color.Transparent,
        contentColor = colors.onSurface,
        topBar = {
            androidx.compose.material3.TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent, scrolledContainerColor = Color.Transparent,
                    titleContentColor = Color.White, navigationIconContentColor = Color.White,
                ),
                expandedHeight = 56.dp,
                title = { Text(stringResource(R.string.detail_title)) },
                navigationIcon = { if (showBack) BackButton(onBack) },
            )
        },
    ) { padding ->
        if (item == null) return@Scaffold
        val subscription = item.subscription
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = pageInset).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val current = subscription.cycle.recurring && !subscription.inactive
            val price = remember(subscription.price, item.currency) { formatMoney(subscription.price, item.currency) }
            Surface(shape = RoundedCornerShape(24.dp), modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(.68f)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 17.dp)) {
                    SubscriptionIcon(subscription, size = 32.dp)
                    Text(subscription.name, Modifier.padding(horizontal = 14.dp).padding(top = 8.dp),
                        style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    if (!subscription.inactive) Text(formatDate(subscription.nextPayment), Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    Canvas(Modifier.fillMaxWidth().height(30.dp)) {
                        val radius = 9.dp.toPx()
                        drawCircle(Color.Transparent, radius, Offset(0f, center.y), blendMode = BlendMode.Clear)
                        drawCircle(Color.Transparent, radius, Offset(size.width, center.y), blendMode = BlendMode.Clear)
                        drawLine(colors.outlineVariant, Offset(radius * 2, center.y), Offset(size.width - radius * 2, center.y),
                            1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
                    }
                    Text(price, Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp, lineHeight = 28.sp, fontFeatureSettings = "tnum"))
                }
            }
            Surface(shape = CircleShape, color = colors.surface) {
                Text(if (current) dueText(subscription.nextPayment, today)
                    else stringResource(if (subscription.inactive) R.string.inactive else R.string.renewal_one_time),
                    Modifier.padding(horizontal = 18.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium,
                    color = if (current && subscription.nextPayment < today) colors.error else colors.onSurface)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TicketAction(R.string.edit, R.drawable.ic_edit, Modifier.weight(1f), onEdit)
                TicketAction(R.string.clone, R.drawable.ic_copy, Modifier.weight(1f), dropUnlessResumed {
                    viewModel.clone(id)
                    onBack()
                })
                TicketAction(R.string.delete, R.drawable.ic_delete, Modifier.weight(1f)) { confirmDelete = true }
            }
            if (subscription.cycle.recurring) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = lerp(tint, Color.Black, .28f), contentColor = Color.White),
                        onClick = { if (subscription.inactive) confirmPlan = true else viewModel.renew(id) },
                        modifier = Modifier.weight(1f).height(48.dp)) { Text(stringResource(R.string.renew)) }
                    if (current) {
                        Button(colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = colors.surface, contentColor = colors.error),
                            onClick = { confirmPlan = true }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Text("退订")
                        }
                    }
                }
            }
            if (confirmPlan) {
                val restart = subscription.inactive
                AlertDialog(onDismissRequest = { confirmPlan = false },
                    title = { Text(if (restart) "重新订阅" else "确认退订") },
                    text = { Text(if (restart) "从今天起续订一个月，至${formatDate(java.time.LocalDate.now().plusMonths(1))}。仅更新本机记录，不会扣款。"
                        else "保留这条记录，并从费用统计中移除。实际扣款需在服务商处取消。") },
                    confirmButton = {
                        ConfirmButton(if (restart) R.string.renew else R.string.unsubscribe, destructive = !restart) {
                            confirmPlan = false
                            if (restart) viewModel.restart(id) else viewModel.unsubscribe(id)
                        }
                    },
                    dismissButton = { CancelButton { confirmPlan = false } })
            }

            val rows = buildList {
                add(R.string.price to price)
                add(R.string.category to item.categories.joinToString { categoryLabel(it.name) }.ifBlank { stringResource(R.string.no_category) })
                subscription.startDate?.let { add(R.string.start_date to formatDate(it)) }
                if (!subscription.inactive) add((if (subscription.cycle.recurring) R.string.next_payment else R.string.payment_date) to formatDate(subscription.nextPayment))
                folders.firstOrNull { it.id == subscription.folderId }?.let { add(R.string.folder to it.name) }
            }
            if (rows.isNotEmpty()) {
                Panel {
                    rows.forEachIndexed { index, (label, value) ->
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(label), Modifier.weight(0.4f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.weight(0.6f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                                Text(value, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.End)
                            }
                        }
                    }
                }
            }
            if (subscription.notes.isNotBlank()) {
                Panel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.notes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SelectionContainer { Text(subscription.notes, style = MaterialTheme.typography.bodyLarge) }
                    }
                }
            }
        }

        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text(stringResource(R.string.delete_confirm, subscription.name)) },
                text = { Text(stringResource(R.string.delete_confirm_body)) },
                confirmButton = {
                    ConfirmButton(R.string.delete, destructive = true) {
                        confirmDelete = false
                        viewModel.delete(id)
                        onBack()
                    }
                },
                dismissButton = { CancelButton { confirmDelete = false } },
            )
        }
    }
}

@Composable
private fun TicketAction(label: Int, icon: Int, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(21.dp),
        contentColor = if (label == R.string.delete) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(painterResource(icon), null, Modifier.size(19.dp))
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        }
    }
}
