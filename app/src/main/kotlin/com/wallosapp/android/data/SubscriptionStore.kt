package com.wallosapp.android.data

import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import androidx.room.withTransaction
import com.wallosapp.core.BillingSchedule
import com.wallosapp.core.BulkAction
import com.wallosapp.core.Cycle
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** 界面所需的数据读写接口。 */
interface SubscriptionStore {
    val subscriptions: Flow<List<SubscriptionDetails>>
    val costHistory: Flow<List<CostRecord>>
    val currencies: Flow<List<Currency>>
    val categories: Flow<List<Category>>
    val usedCategoryIds: Flow<List<Long>>
    val folders: Flow<List<Folder>>

    suspend fun save(subscription: Subscription, categoryIds: Set<Long>): Long
    suspend fun saveFolder(folder: Folder)
    suspend fun deleteFolder(folder: Folder)
    suspend fun delete(id: Long)
    suspend fun clone(id: Long)
    suspend fun setPaid(id: Long, paid: Boolean)
    suspend fun renew(id: Long)
    suspend fun bulk(ids: Set<Long>, action: BulkAction)

    /** A new one when its id is 0. Order is kept for existing ones. */
    suspend fun saveCategory(category: Category)
    suspend fun deleteCategory(category: Category)
    /** Each takes the whole list in its new order; categories without "No category". */
    suspend fun orderCategories(categories: List<Category>)
    suspend fun orderFolders(folders: List<Folder>)

    /** Moves overdue automatic renewals to their next date. */
    suspend fun rollForward()
}

class LocalSubscriptionStore(
    private val database: WallosDatabase,
    private val today: () -> LocalDate = LocalDate::now,
) : SubscriptionStore {
    private val dao = database.dao()

    override val subscriptions = dao.subscriptions()
    override val costHistory = dao.costHistory()
    override val currencies = dao.currencies()
    override val categories = dao.categories()
    override val usedCategoryIds = dao.usedCategoryIds()
    override val folders = dao.folders()

    override suspend fun saveFolder(folder: Folder) = database.withTransaction {
        if (folder.id == 0L) {
            val last = dao.folders().first().maxOfOrNull { it.sortOrder } ?: 0
            dao.insert(folder.copy(sortOrder = last + 1))
            Unit
        } else {
            dao.update(folder)
        }
    }

    // Its subscriptions stay, outside any folder.
    override suspend fun deleteFolder(folder: Folder) = database.withTransaction {
        dao.emptyFolder(folder.id)
        dao.delete(folder)
    }

    /** 初始化本机数据：固定人民币。 */
    suspend fun seed(mainCurrencyCode: String) = database.withTransaction {
        if (dao.currencyCount() > 0) return@withTransaction
        dao.insert(Currency(code = mainCurrencyCode, name = "人民币", symbol = "¥", rate = 1.0))
        dao.insertCategories(Defaults.categories.mapIndexed { index, name -> Category(name = name, sortOrder = index + 1) })
    }

    /** Notes what everything costs a year, once a week as the server does. */
    suspend fun recordCost(mainCurrencyCode: String, today: LocalDate) = database.withTransaction {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        if (dao.costHistory().first().any { !it.date.isBefore(monday) }) return@withTransaction
        val subscriptions = dao.allDetails()
        if (subscriptions.isEmpty()) return@withTransaction
        val yearly = subscriptions.filterNot { it.subscription.inactive }.sumOf { (it.monthlyInMainCurrency ?: 0.0) * 12 }
        dao.offer(CostRecord(today, yearly, mainCurrencyCode))
    }

    override suspend fun save(subscription: Subscription, categoryIds: Set<Long>): Long = database.withTransaction {
        val previous = if (subscription.id == 0L) null else dao.subscription(subscription.id)
        // The anchor is only recalculated when the next payment date was changed.
        val anchor = if (previous?.nextPayment == subscription.nextPayment) {
            previous.anchorDate
        } else {
            BillingSchedule.anchorDate(subscription.startDate, subscription.nextPayment, subscription.cycle, subscription.frequency)
        }
        val row = subscription.copy(
            anchorDate = anchor,
            frequency = if (subscription.cycle == Cycle.ONE_TIME) 1 else subscription.frequency,
            autoRenew = subscription.autoRenew && subscription.cycle.recurring,
        )
        val id = if (previous == null) dao.insert(row.copy(id = 0)) else row.id.also { dao.update(row) }
        dao.clearCategories(id)
        dao.link(categoryIds.map { SubscriptionCategory(id, it) })
        id
    }

    override suspend fun delete(id: Long) = database.withTransaction {
        val subscription = dao.subscription(id) ?: return@withTransaction
        dao.delete(subscription)
    }

    override suspend fun bulk(ids: Set<Long>, action: BulkAction) = database.withTransaction {
        // "No category" is having none.
        val noCategory = dao.categories().first().firstOrNull()?.id
        for (id in ids) {
            if (action == BulkAction.Delete) {
                delete(id)
                continue
            }
            val subscription = dao.subscription(id) ?: continue
            when (action) {
                BulkAction.EnableNotifications -> dao.update(subscription.copy(notify = true))
                BulkAction.DisableNotifications -> dao.update(subscription.copy(notify = false))
                is BulkAction.NotifyDays -> dao.update(subscription.copy(notify = true, notifyDaysBefore = action.days))
                is BulkAction.SetCategory -> {
                    dao.clearCategories(id)
                    if (action.categoryId != noCategory) dao.link(listOf(SubscriptionCategory(id, action.categoryId)))
                }
                BulkAction.Delete -> Unit
            }
        }
    }

    override suspend fun clone(id: Long) = database.withTransaction {
        val original = dao.subscription(id) ?: return@withTransaction
        val copy = dao.insert(original.copy(id = 0, paidAt = null))
        dao.link(dao.categoryIds(id).map { SubscriptionCategory(copy, it) })
    }

    override suspend fun saveCategory(category: Category) = database.withTransaction {
        if (category.id == 0L) {
            val last = dao.categories().first().maxOfOrNull { it.sortOrder } ?: 0
            dao.insert(category.copy(sortOrder = last + 1))
            Unit
        } else {
            dao.update(category)
        }
    }

    // As on the server, whatever is in use stays.
    override suspend fun deleteCategory(category: Category) = database.withTransaction {
        if (dao.categoryUses(category.id) == 0) dao.delete(category)
    }

    override suspend fun orderCategories(categories: List<Category>) = database.withTransaction {
        categories.forEachIndexed { index, category -> dao.update(category.copy(sortOrder = index + 2)) }
    }

    override suspend fun orderFolders(folders: List<Folder>) = database.withTransaction {
        folders.forEachIndexed { index, folder -> dao.update(folder.copy(sortOrder = index + 1)) }
    }

    override suspend fun setPaid(id: Long, paid: Boolean) {
        val subscription = dao.subscription(id)?.takeIf { it.cycle.recurring } ?: return
        dao.update(subscription.copy(paidAt = if (paid) today() else null))
    }

    override suspend fun renew(id: Long) {
        val subscription = dao.subscription(id)?.takeIf { !it.autoRenew } ?: return
        advance(subscription, renew = true)
    }

    override suspend fun rollForward() = database.withTransaction {
        val now = today()
        dao.allSubscriptions()
            .filter { it.autoRenew && !it.inactive && it.nextPayment.isBefore(now) }
            .forEach { advance(it, renew = false) }
    }

    private suspend fun advance(subscription: Subscription, renew: Boolean) = with(subscription) {
        val next = BillingSchedule.advance(nextPayment, frequency, cycle, today(), renew, anchorDate) ?: return@with
        dao.update(copy(nextPayment = next, anchorDate = BillingSchedule.currentAnchor(anchorDate, nextPayment)))
    }
}
