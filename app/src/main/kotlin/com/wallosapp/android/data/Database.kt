package com.wallosapp.android.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WallosDao {
    @Transaction
    @Query("SELECT * FROM subscriptions ORDER BY inactive, nextPayment, name COLLATE NOCASE")
    fun subscriptions(): Flow<List<SubscriptionDetails>>

    @Query("UPDATE subscriptions SET autoRenew = 0 WHERE autoRenew = 1")
    suspend fun disableAutomaticRenewals()

    @Query("SELECT * FROM subscriptions")
    suspend fun allSubscriptions(): List<Subscription>

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    suspend fun subscription(id: Long): Subscription?

    @Insert suspend fun insert(subscription: Subscription): Long
    @Update suspend fun update(subscription: Subscription)
    @Delete suspend fun delete(subscription: Subscription)

    @Query("DELETE FROM subscription_categories WHERE subscriptionId = :subscriptionId")
    suspend fun clearCategories(subscriptionId: Long)

    @Insert suspend fun link(links: List<SubscriptionCategory>)

    @Query("SELECT * FROM currencies ORDER BY name")
    fun currencies(): Flow<List<Currency>>

    @Query("SELECT COUNT(*) FROM currencies")
    suspend fun currencyCount(): Int

    @Query("SELECT * FROM categories ORDER BY sortOrder, id")
    fun categories(): Flow<List<Category>>

    @Insert suspend fun insert(category: Category): Long
    @Update suspend fun update(category: Category)
    @Delete suspend fun delete(category: Category)
    @Update suspend fun update(currency: Currency)
    @Delete suspend fun delete(currency: Currency)

    @Query("SELECT COUNT(*) FROM subscriptions WHERE currencyId = :id")
    suspend fun currencyUses(id: Long): Int

    @Query("SELECT categoryId FROM subscription_categories")
    fun usedCategoryIds(): Flow<List<Long>>

    @Query("SELECT categoryId FROM subscription_categories WHERE subscriptionId = :subscriptionId")
    suspend fun categoryIds(subscriptionId: Long): List<Long>

    @Query("SELECT COUNT(*) FROM subscription_categories WHERE categoryId = :id")
    suspend fun categoryUses(id: Long): Int

    @Query("SELECT * FROM folders ORDER BY sortOrder, id")
    fun folders(): Flow<List<Folder>>

    @Transaction
    @Query("SELECT * FROM subscriptions ORDER BY id")
    suspend fun allDetails(): List<SubscriptionDetails>

    @Query("UPDATE subscriptions SET folderId = NULL WHERE folderId = :id")
    suspend fun emptyFolder(id: Long)

    @Insert suspend fun insert(folder: Folder): Long
    @Update suspend fun update(folder: Folder)
    @Delete suspend fun delete(folder: Folder)
    @Insert suspend fun insert(currency: Currency): Long

    /* 导入前清空数据，先清子表。 */
    @Query("DELETE FROM subscription_categories") suspend fun clearAllCategoryLinks()
    @Query("DELETE FROM subscriptions") suspend fun clearSubscriptions()
    @Query("DELETE FROM currencies") suspend fun clearCurrencies()
    @Query("DELETE FROM categories") suspend fun clearCategoryList()
    @Query("DELETE FROM folders") suspend fun clearFolders()

    @Query("SELECT * FROM cost_history ORDER BY date")
    fun costHistory(): Flow<List<CostRecord>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun offer(record: CostRecord)

    @Query("DELETE FROM cost_history") suspend fun clearCostHistory()

    @Insert suspend fun insertCurrencies(currencies: List<Currency>)
    @Insert suspend fun insertCategories(categories: List<Category>)
}

@Database(
    entities = [
        Currency::class, Category::class, Subscription::class, SubscriptionCategory::class,
        Folder::class, CostRecord::class,
    ],
    version = 1,
)
@TypeConverters(Converters::class)
abstract class WallosDatabase : RoomDatabase() {
    abstract fun dao(): WallosDao
}
