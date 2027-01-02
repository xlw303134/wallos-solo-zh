package com.wallosapp.android

import android.os.Looper
import android.graphics.Bitmap
import android.graphics.Canvas
import java.io.File
import com.wallosapp.android.data.Subscription
import com.wallosapp.core.Cycle
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import androidx.lifecycle.ViewModelProvider
import androidx.work.WorkManager
import org.junit.Assert.assertNotNull
import com.wallosapp.android.ui.AppViewModel
import java.time.Duration
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = WallosApplication::class, qualifiers = "zh-rCN-w393dp-h851dp-xxhdpi")
class LaunchTest : LaunchScenario() {
    @Test fun categoryUpgrade() {
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            org.robolectric.RuntimeEnvironment.getApplication(),
            com.wallosapp.android.data.WallosDatabase::class.java,
        ).build()
        try {
            runBlocking {
                val dao = db.dao()
                val legacy = com.wallosapp.android.data.Defaults.legacyCategories
                dao.insertCategories((legacy + "自建分类").mapIndexed { index, label ->
                    com.wallosapp.android.data.Category(name = label, sortOrder = index + 1)
                })
                val currency = dao.insert(com.wallosapp.android.data.Currency(code = "CNY", name = "人民币", symbol = "¥", rate = 1.0))
                val local = com.wallosapp.android.data.LocalSubscriptionStore(db)
                val sub = local.save(Subscription(name = "示例", currencyId = currency, price = 5.0, cycle = Cycle.MONTHS,
                    frequency = 1, nextPayment = LocalDate.now()), setOf(2L))
                repeat(2) { local.simplifySeededCategories() }
                assertTrue(dao.categories().first().map { it.name } == listOf("No category", "Entertainment", "自建分类", "AI", "代理"))
                assertTrue(dao.categoryIds(sub) == listOf(2L))
            }
        } finally { db.close() }
    }
}

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = WallosApplication::class, qualifiers = "zh-rCN-w1024dp-h640dp-land-hdpi")
class TabletLaunchTest : LaunchScenario()

abstract class LaunchScenario {
    @Test
    fun coldLaunchThenSetupAndReopen() {
        // Construction runs before Android attaches a base context.
        assertNull(WallosApplication().baseContext)
        val main = shadowOf(Looper.getMainLooper())
        fun awaitFrame(condition: () -> Boolean) {
            repeat(300) {
                main.idleFor(Duration.ofMillis(32))
                if (condition()) {
                    main.idleFor(Duration.ofMillis(250))
                    return
                }
                Thread.sleep(10)
            }
            error("Startup did not reach the expected state")
        }
        val first = Robolectric.buildActivity(MainActivity::class.java).setup()
        assertNotNull(WorkManager.getInstance(first.get()))
        val model = ViewModelProvider(first.get())[AppViewModel::class.java]
        awaitFrame { model.settings.value != null }
        awaitFrame { model.settings.value?.isSetUp == true && model.subscriptions.value != null }
        assertTrue(model.subscriptions.value!!.isEmpty())
        val store = (first.get().application as WallosApplication).localStore
        assertTrue(runBlocking { store.categories.first().map { it.name } } == listOf("No category", "AI", "代理"))
        val id = runBlocking {
            store.save(Subscription(
                name = "ChatGPT Plus", price = 145.0, currencyId = store.currencies.first().first().id,
                cycle = Cycle.MONTHS, frequency = 1, nextPayment = LocalDate.now().plusDays(3),
                startDate = LocalDate.now(), autoRenew = true, notes = "测试备注",
            ), setOf(store.categories.first().first { it.name == "AI" }.id))
        }
        awaitFrame { model.subscriptions.value?.size == 1 }
        assertFalse(model.subscriptions.value!!.first().subscription.autoRenew)
        fun capture(name: String, view: android.view.View = first.get().window.decorView) {
            val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(image))
            val file = File("build/reports/screens/$name-${view.width}.png")
            file.parentFile.mkdirs()
            file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        if (first.get().window.decorView.width == 1179) {
            runBlocking {
                listOf("Gemini Pro" to 12, "代理会员" to 18).forEach { (name, days) ->
                    store.save(Subscription(
                        name = name, price = if (days == 12) 138.0 else 20.0, currencyId = store.currencies.first().first().id,
                        cycle = Cycle.MONTHS, frequency = 1, nextPayment = LocalDate.now().plusDays(days.toLong()),
                        startDate = if (days == 12) LocalDate.now().minusMonths(1) else LocalDate.now(), autoRenew = false,
                    ), setOf(store.categories.first().first { it.name == if (days == 12) "AI" else "代理" }.id))
                }
            }
            awaitFrame { model.subscriptions.value?.size == 3 }
            main.idleFor(Duration.ofMillis(500))
        }
        capture("home")
        model.requestOpen(id)
        awaitFrame { model.subscriptionToOpen.value == null }
        main.idleFor(Duration.ofMillis(500))
        capture("details")
        first.get().onBackPressedDispatcher.onBackPressed()
        main.idleFor(Duration.ofMillis(500))
        assertFalse(first.get().isFinishing)
        val view = first.get().window.decorView
        fun tap(x: Float, y: Float, target: android.view.View = view) {
            val time = android.os.SystemClock.uptimeMillis()
            for (action in 0..1) {
                val event = android.view.MotionEvent.obtain(time, time + 30L * action, action, x, y, 0)
                target.dispatchTouchEvent(event)
                event.recycle()
            }
            main.idleFor(Duration.ofMillis(700))
            main.idleFor(Duration.ofMillis(300))
        }
        if (view.width == 1536) {
            tap(view.width / 2f + 195f, view.height - 63f)
            tap(215f, 407f)
            capture("about")
        }
        if (view.width == 1179) {
            model.requestOpen(model.subscriptions.value!!.first { it.subscription.name == "Gemini Pro" }.subscription.id)
            awaitFrame { model.subscriptionToOpen.value == null }
            main.idleFor(Duration.ofMillis(500))
            capture("gemini")
            first.get().onBackPressedDispatcher.onBackPressed()
            main.idleFor(Duration.ofMillis(500))
            // Exercise the vector paths as Android drawables, including overflow and swipe actions.
            val glyphs = intArrayOf(
                R.drawable.ic_add, R.drawable.ic_arrow_back, R.drawable.ic_calendar,
                R.drawable.ic_check, R.drawable.ic_chevron_down, R.drawable.ic_chevron_right,
                R.drawable.ic_close, R.drawable.ic_copy, R.drawable.ic_delete,
                R.drawable.ic_display, R.drawable.ic_done, R.drawable.ic_download,
                R.drawable.ic_drag, R.drawable.ic_edit, R.drawable.ic_filter,
                R.drawable.ic_grid, R.drawable.ic_image, R.drawable.ic_info,
                R.drawable.ic_list, R.drawable.ic_manual, R.drawable.ic_more,
                R.drawable.ic_open, R.drawable.ic_renew, R.drawable.ic_search,
                R.drawable.ic_settings, R.drawable.ic_sort, R.drawable.ic_stats,
                R.drawable.ic_theme, R.drawable.ic_upload, R.drawable.ic_view_list,
            )
            glyphs.forEach { res ->
                val icon = requireNotNull(first.get().getDrawable(res))
                val bitmap = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
                icon.setBounds(0, 0, 72, 72)
                icon.draw(Canvas(bitmap))
                val pixels = IntArray(72 * 72)
                bitmap.getPixels(pixels, 0, 72, 0, 0, 72, 72)
                assertTrue(first.get().resources.getResourceEntryName(res), pixels.any { it ushr 24 != 0 })
            }
            model.unsubscribe(id)
            awaitFrame { model.subscriptions.value!!.first { it.subscription.id == id }.subscription.inactive }
            capture("unsubscribed")
            assertTrue(model.subscriptions.value!!.size == 3)
            fun sheet(x: Float, name: String) {
                tap(x, 84f)
                val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()
                if (dialog != null && dialog.isShowing) {
                    val root = dialog.window!!.decorView
                    capture(name, root)
                    tap(40f, 160f, root)
                } else {
                    capture(name)
                    first.get().onBackPressedDispatcher.onBackPressed()
                    main.idleFor(Duration.ofMillis(500))
                }
            }
            sheet(705f, "filters")
            sheet(962f, "sorting")
            model.saveCategory(com.wallosapp.android.data.Category(name = "测试分类", sortOrder = 0))
            awaitFrame { model.categories.value.any { it.name == "测试分类" } }
            model.restart(id)
            awaitFrame { !model.subscriptions.value!!.first { it.subscription.id == id }.subscription.inactive }
            val renewed = model.subscriptions.value!!.first { it.subscription.id == id }.subscription
            assertTrue(renewed.startDate == LocalDate.now() && renewed.nextPayment == LocalDate.now().plusMonths(1))
            assertTrue(renewed.anchorDate == renewed.startDate && !renewed.autoRenew)
            val time = android.os.SystemClock.uptimeMillis()
            for (step in 0..10) {
                val event = android.view.MotionEvent.obtain(time, time + 20L * step,
                    when (step) { 0 -> 0; 10 -> 1; else -> 2 },
                    370f + 45f * step, view.height - 120f, 0)
                view.dispatchTouchEvent(event)
                event.recycle()
                main.idleFor(Duration.ofMillis(20))
            }
            main.idleFor(Duration.ofMillis(700))
            capture("dragged")
            assertFalse(File("build/reports/screens/home-1179.png").readBytes().contentEquals(File("build/reports/screens/dragged-1179.png").readBytes()))
            capture("settings")
            tap(view.width / 3f, view.height - 120f)
            tap(view.width / 2f, view.height - 120f)
            capture("edit")
            tap(360f, 390f)
            capture("focus")
            tap(264f, 1290f)
            val picker = requireNotNull(org.robolectric.shadows.ShadowDialog.getLatestDialog())
            assertTrue(picker.isShowing)
            capture("startDate", picker.window!!.decorView)
            picker.dismiss()
            // Keep old monthly anchors intact when importing a backup or saving metadata.
            val sub = model.subscriptions.value!!.first { it.subscription.id == id }.subscription
            val feb = LocalDate.of(2027, 2, 28)
            for (day in listOf(31, 30)) {
                val anchor = com.wallosapp.core.BillingSchedule.monthlyAnchor(feb, day)
                runBlocking { store.save(sub.copy(nextPayment = feb, anchorDate = anchor), emptySet()) }
                awaitFrame { model.subscriptions.value?.first { it.subscription.id == id }?.subscription?.anchorDate == anchor }
            }
        }
        first.pause().stop().destroy()

        val second = Robolectric.buildActivity(MainActivity::class.java).setup()
        val restored = ViewModelProvider(second.get())[AppViewModel::class.java]
        awaitFrame { restored.settings.value?.isSetUp == true && restored.subscriptions.value != null }
        assertFalse(second.get().isFinishing)
        second.pause().stop().destroy()
    }
}
