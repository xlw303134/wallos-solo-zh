package com.wallosapp.android.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import com.wallosapp.android.WallosApplication
import com.wallosapp.android.data.AppSettings
import com.wallosapp.android.data.Category
import com.wallosapp.android.data.Folder
import com.wallosapp.android.data.Subscription
import com.wallosapp.android.data.SubscriptionDetails
import com.wallosapp.android.scheduleReminders
import com.wallosapp.core.BACKUP_MAX_BYTES
import com.wallosapp.core.BackupException
import com.wallosapp.core.Budget
import com.wallosapp.core.BulkAction
import com.wallosapp.core.Display
import com.wallosapp.core.ImportResult
import com.wallosapp.core.LogoHit
import com.wallosapp.core.LogoSource
import com.wallosapp.core.subscriptionsCsv
import com.wallosapp.core.subscriptionsJson
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 订阅列表可导出的文件格式。 */
enum class ListFormat(val mime: String, val fileName: String) {
    JSON("application/json", "subscriptions.json"),
    CSV("text/csv", "subscriptions.csv"),
}

sealed interface DataNotice {
    data object Exported : DataNotice
    data class Imported(val result: ImportResult) : DataNotice
    data class Failed(val reason: String?) : DataNotice
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as WallosApplication
    private val store = app.localStore

    /** 设置加载中时为 null。 */
    val settings: StateFlow<AppSettings?> = app.settings.settings.state(null)
    val subscriptions: StateFlow<List<SubscriptionDetails>?> by lazy { store.subscriptions.state(null) }
    val currencies by lazy { store.currencies.state(emptyList()) }
    val categories by lazy { store.categories.state(emptyList()) }
    val usedCategoryIds by lazy { store.usedCategoryIds.state(emptyList()) }
    val folders by lazy { store.folders.state(emptyList()) }
    val costHistory by lazy { store.costHistory.state(emptyList()) }

    private val notice = MutableStateFlow<DataNotice?>(null)
    val dataNotice = notice.asStateFlow()

    private val currentDay = MutableStateFlow(LocalDate.now())
    val today = currentDay.asStateFlow()

    private fun <T> kotlinx.coroutines.flow.Flow<T>.state(initial: T): StateFlow<T> =
        stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), initial)

    /** 应用回到前台时刷新当天日期与费用记录。 */
    fun refresh() = launch {
        currentDay.value = LocalDate.now()
        store.rollForward()
        app.recordCost()
    }

    fun setUp(currencyCode: String) = launch {
        store.seed(currencyCode)
        app.settings.completeStandaloneSetup(currencyCode)
    }

    suspend fun save(subscription: Subscription, categoryIds: Set<Long>): Boolean =
        viewModelScope.async {
            attempt(shown = false) {
                store.save(themed(subscription), categoryIds)
                store.rollForward()
                pruneImages()
            }
        }.await()

    fun bulk(ids: Set<Long>, action: BulkAction) = change {
        store.bulk(ids, action)
        if (action == BulkAction.Delete) pruneImages()
    }

    fun delete(id: Long) = change {
        store.delete(id)
        pruneImages()
    }

    fun saveFolder(folder: Folder) = change { store.saveFolder(folder) }
    fun deleteFolder(folder: Folder) = change { store.deleteFolder(folder) }

    suspend fun orderCategories(categories: List<Category>) = kept { store.orderCategories(categories) }
    suspend fun orderFolders(folders: List<Folder>) = kept { store.orderFolders(folders) }

    private suspend fun kept(block: suspend () -> Unit): Boolean =
        viewModelScope.async { attempt { block() } }.await()

    private suspend fun pruneImages() = withContext(Dispatchers.IO) { app.pruneImages() }

    private val working = MutableStateFlow(0)
    val busy: StateFlow<Boolean> by lazy { working.map { it > 0 }.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, false) }

    private suspend fun attempt(shown: Boolean = true, block: suspend () -> Unit): Boolean {
        if (shown) working.update { it + 1 }
        return try {
            block()
            true
        } finally {
            if (shown) working.update { it - 1 }
        }
    }

    private fun change(block: suspend () -> Unit) = launch { attempt { block() } }

    fun logoFile(name: String) = app.logos.file(name)

    /** 保存来自设备的图片；无法使用时返回 null。 */
    suspend fun importLogo(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching { app.contentResolver.openInputStream(uri)?.use { app.logos.save(it.readBytes(), trim = true) } }.getOrNull()
    }

    suspend fun logoSources(): List<LogoSource> = LogoSource.entries

    suspend fun searchLogos(source: LogoSource, term: String): Result<List<LogoHit>> = resultOf {
        app.icons.search(source, term)
    }

    private suspend fun <T> resultOf(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }

    suspend fun downloadLogo(hit: LogoHit): String? {
        val remove = app.settings.settings.first().removeBackground
        return app.icons.download(hit.downloads) { app.logos.save(it, trim = true, removeBackground = remove) }
    }

    /** 为新建或刚换的 Logo 生成深浅色版本。 */
    private suspend fun themed(subscription: Subscription): Subscription {
        val logo = subscription.logo ?: return subscription
        val previous = subscriptions.value?.firstOrNull { it.subscription.id == subscription.id }?.subscription
        if (previous?.logo == logo || !app.settings.settings.first().removeBackground) return subscription
        val (color, variant) = withContext(Dispatchers.IO) { app.logos.themedVariant(logo) } ?: return subscription
        return subscription.copy(logoTextColor = color, logoVariant = variant)
    }

    fun export(uri: Uri) = launch {
        notice.value = try {
            val text = app.backup.export()
            withContext(Dispatchers.IO) {
                app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
            }
            DataNotice.Exported
        } catch (error: IOException) {
            DataNotice.Failed(null)
        }
    }

    fun exportList(uri: Uri, format: ListFormat) = launch {
        val items = store.subscriptions.first().map { it.exportItem() }
        val text = when (format) {
            ListFormat.JSON -> subscriptionsJson(items)
            ListFormat.CSV -> subscriptionsCsv(items)
        }
        notice.value = try {
            withContext(Dispatchers.IO) { app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }
            DataNotice.Exported
        } catch (error: IOException) {
            DataNotice.Failed(null)
        }
    }

    fun import(uri: Uri) = launch {
        notice.value = try {
            val text = withContext(Dispatchers.IO) {
                app.contentResolver.openInputStream(uri)!!.use { input ->
                    val bytes = ByteArrayOutputStream()
                    val buffer = ByteArray(64 * 1024)
                    while (bytes.size() <= BACKUP_MAX_BYTES) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        bytes.write(buffer, 0, read)
                    }
                    bytes.toString(Charsets.UTF_8.name())
                }
            }
            val result = app.backup.import(text).also { store.rollForward() }
            DataNotice.Imported(result)
        } catch (error: BackupException) {
            DataNotice.Failed(error.message)
        } catch (error: IOException) {
            DataNotice.Failed(null)
        }
    }

    fun reset() = launch { app.reset() }

    private val openRequest = MutableStateFlow<Long?>(null)
    val subscriptionToOpen = openRequest.asStateFlow()

    fun checkReminders() = launch {
        val current = app.settings.settings.first()
        if (current.isSetUp) scheduleReminders(app, current, ExistingWorkPolicy.REPLACE)
    }

    fun requestOpen(id: Long) { openRequest.value = id }
    fun openHandled() { openRequest.value = null }

    fun setTheme(mode: String, accent: String) = launch { app.settings.setTheme(mode, accent) }

    fun setReminders(days: Int, minute: Int) = launch {
        app.settings.setReminders(days, minute)
        scheduleReminders(app, app.settings.settings.first(), ExistingWorkPolicy.REPLACE)
    }

    fun dismissNotice() { notice.value = null }
    fun clone(id: Long) = change { store.clone(id) }
    fun saveCategory(category: Category) = change { store.saveCategory(category) }
    fun deleteCategory(category: Category) = change { store.deleteCategory(category) }
    fun setBudget(budget: Budget) = launch { app.settings.setBudget(budget) }
    fun setSort(order: String) = launch { app.settings.setSort(order) }
    fun setGridView(grid: Boolean) = launch { app.settings.setGridView(grid) }

    fun setDisplay(setting: Display, on: Boolean) = launch {
        app.settings.setDisplay(setting, on)
        if (setting == Display.REMOVE_BACKGROUND && on) app.themeStoredLogos()
    }

    fun setUpcoming(limit: Int) = launch { app.settings.setUpcoming(limit) }
    fun setPaid(id: Long, paid: Boolean) = change { store.setPaid(id, paid) }
    fun renew(id: Long) = change { store.renew(id) }

    init {
        launch { app.themeStoredLogos() }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
