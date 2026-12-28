package com.wallosapp.android

import android.app.Application
import androidx.core.app.NotificationManagerCompat
import androidx.room.Room
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.wallosapp.android.data.BackupService
import com.wallosapp.android.data.IconSearch
import com.wallosapp.android.data.LocalSubscriptionStore
import com.wallosapp.android.data.LogoStore
import com.wallosapp.android.data.SettingsStore
import com.wallosapp.android.data.SubscriptionStore
import com.wallosapp.android.data.WallosDatabase
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 单人本地版：数据只保存在本机，不连接任何服务器或账号。 */
class WallosApplication : Application() {
    val settings by lazy { SettingsStore(this) }
    private val database by lazy { Room.databaseBuilder(this, WallosDatabase::class.java, "wallos-solo.db").build() }
    val localStore by lazy { LocalSubscriptionStore(database) }
    val logos by lazy { LogoStore(this) }
    val icons by lazy { IconSearch(this) }
    val backup by lazy { BackupService(database, logos, settings) }

    private suspend fun usedImages(): Set<String> = backup.usedImages()

    suspend fun pruneImages() = logos.prune(usedImages())

    val stores: Flow<SubscriptionStore> = flowOf(localStore)

    /** 清空本机数据，回到首次启动。 */
    suspend fun reset() = withContext(Dispatchers.IO) {
        WorkManager.getInstance(this@WallosApplication).cancelAllWork()
        NotificationManagerCompat.from(this@WallosApplication).cancelAll()
        settings.clear()
        database.clearAllTables()
        logos.clear()
    }

    /** 为已保存的 Logo 生成深浅色版本。 */
    suspend fun themeStoredLogos() = withContext(Dispatchers.IO) {
        val current = settings.settings.first()
        val dao = database.dao()
        dao.allSubscriptions().forEach { subscription ->
            val logo = subscription.logo ?: return@forEach
            if (subscription.logoVariant != null) {
                if (logos.file(logo).isFile && !logos.hasInk(logo)) {
                    dao.update(subscription.copy(logoTextColor = null, logoVariant = null))
                }
            } else if (current.removeBackground) {
                val (color, variant) = logos.themedVariant(logo, cutOutOnly = true) ?: return@forEach
                dao.update(subscription.copy(logoTextColor = color, logoVariant = variant))
            }
        }
    }

    /** 每周记录一次年度费用，供趋势图使用。 */
    suspend fun recordCost() = withContext(Dispatchers.IO) {
        val main = settings.settings.first().localCurrencyCode ?: return@withContext
        localStore.recordCost(main, LocalDate.now())
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            val current = settings.settings.first()
            if (current.localCurrencyCode != null) {
                recordCost()
            }
            scheduleReminders(this@WallosApplication, current, ExistingWorkPolicy.KEEP)
        }
    }
}
