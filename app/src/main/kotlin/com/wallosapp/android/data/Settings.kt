package com.wallosapp.android.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wallosapp.core.Budget
import com.wallosapp.core.Display
import com.wallosapp.core.DisplaySettings
import com.wallosapp.core.UPCOMING_KEY
import com.wallosapp.core.UPCOMING_LIMITS
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

private val Context.dataStore by preferencesDataStore("settings")

/** 单人本地版的设置：固定人民币，不含货币、搜索、AI、服务器、账号或家庭配置。 */
data class AppSettings(
    val mainCurrencyCode: String?,
    val budget: Budget = Budget(),
    val sort: String? = null,
    val gridView: Boolean = false,
    val display: DisplaySettings = DisplaySettings(),
    val themeMode: String? = null,
    val accent: String? = null,
    val customColors: String? = null,
    val notifyDays: Int = 1,
    val notifyMinute: Int = 9 * 60,
    val lastReminded: String? = null,
) {
    val weekStartsSunday get() = Display.WEEK_STARTS_SUNDAY in display
    val removeBackground get() = Display.REMOVE_BACKGROUND in display
    val monthlyBudget get() = budget.monthly
    val isSetUp get() = mainCurrencyCode != null
    val localCurrencyCode get() = mainCurrencyCode
    val localBudget get() = budget
}

class SettingsStore(private val context: Context) {
    private val mainCurrency = stringPreferencesKey("main_currency")
    private val budget = doublePreferencesKey("monthly_budget")
    private val budgetDetails = stringPreferencesKey("imported_budget")
    private val sort = stringPreferencesKey("sort")
    private val gridView = booleanPreferencesKey("grid_view")
    private fun displayKey(setting: Display) = booleanPreferencesKey(setting.key)
    private val upcoming = intPreferencesKey(UPCOMING_KEY)
    private val themeMode = stringPreferencesKey("theme_mode")
    private val accent = stringPreferencesKey("accent")
    private val customColors = stringPreferencesKey("custom_colors")
    private val notifyDays = intPreferencesKey("notify_days")
    private val notifyMinute = intPreferencesKey("notify_minute")
    private val lastReminded = stringPreferencesKey("last_reminded")

    val settings: Flow<AppSettings> = context.dataStore.data.map {
        val own = parse(it[budgetDetails]).copy(monthly = it[budget])
        AppSettings(
            mainCurrencyCode = it[mainCurrency],
            budget = own,
            sort = it[sort],
            gridView = it[gridView] == true,
            display = DisplaySettings(
                on = Display.entries.filter { setting -> it[displayKey(setting)] ?: (setting == Display.REMOVE_BACKGROUND) }.toSet(),
                upcoming = it[upcoming] ?: UPCOMING_LIMITS.first(),
            ),
            themeMode = it[themeMode],
            accent = it[accent],
            customColors = it[customColors],
            notifyDays = it[notifyDays] ?: 1,
            notifyMinute = it[notifyMinute] ?: (9 * 60),
            lastReminded = it[lastReminded],
        )
    }

    private fun parse(json: String?) =
        Budget.fromJson(json?.let { runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() })

    suspend fun setBudget(value: Budget) {
        context.dataStore.edit {
            val monthly = value.monthly
            if (monthly == null || monthly <= 0) it.remove(budget) else it[budget] = monthly
            it[budgetDetails] = value.toJson().toString()
        }
    }

    suspend fun setMainCurrency(code: String) {
        context.dataStore.edit { it[mainCurrency] = code }
    }

    /** 清空设置，回到首次启动。 */
    suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }

    suspend fun setReminderTime(minute: Int) {
        context.dataStore.edit { it[notifyMinute] = minute }
    }

    suspend fun setTheme(mode: String, accentName: String) {
        context.dataStore.edit {
            it[themeMode] = mode
            it[accent] = accentName
            if (accentName.startsWith("CUSTOM ")) it[customColors] = accentName
        }
    }

    suspend fun setReminders(days: Int, minute: Int) {
        context.dataStore.edit {
            it[notifyDays] = days
            it[notifyMinute] = minute
        }
    }

    suspend fun setLastReminded(day: String) {
        context.dataStore.edit { it[lastReminded] = day }
    }

    suspend fun setDisplay(setting: Display, on: Boolean) {
        context.dataStore.edit { it[displayKey(setting)] = on }
    }

    suspend fun setUpcoming(limit: Int) {
        context.dataStore.edit { it[upcoming] = limit }
    }

    suspend fun setSort(order: String) {
        context.dataStore.edit { it[sort] = order }
    }

    suspend fun setGridView(grid: Boolean) {
        context.dataStore.edit { it[gridView] = grid }
    }

    suspend fun completeStandaloneSetup(currencyCode: String) {
        context.dataStore.edit { it[mainCurrency] = currencyCode }
    }
}
