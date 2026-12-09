package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Entity(tableName = "local_profiles")
data class LocalProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val baseCurrency: String = "KES",
    val displayCurrency: String = "KES",
    val hideBalances: Boolean = false,
    val graphStyle: String = "gradient_spline",
    val timeframe: String = "1M",
    val onboardingCompleted: Boolean = false
)

@Entity(tableName = "local_accounts")
data class LocalAccountEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val accountType: String,
    val balanceCents: Long
)

@Entity(tableName = "local_assets")
data class LocalAssetEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val category: String,
    val valueCents: Long
)

@Entity(tableName = "local_liabilities")
data class LocalLiabilityEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val category: String,
    val balanceCents: Long
)

@Entity(tableName = "local_budgets")
data class LocalBudgetEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val category: String,
    val limitCents: Long
)

@Entity(tableName = "local_transactions")
data class LocalTransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val amountCents: Long,
    val txType: String,
    val category: String,
    val accountId: String,
    val dateIso: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_goals")
data class LocalGoalEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val description: String,
    val category: String,
    val priority: String,
    val deadlineIso: String,
    val targetValue: Long,
    val currentValue: Long,
    val expectedValue: Long,
    val numericUnit: Boolean,
    val unitLabel: String,
    val status: String,
    val plansJson: String,
    val historyJson: String
)

@Entity(tableName = "local_habits")
data class LocalHabitEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val routine: String,
    val streak: Long,
    val completedDatesJson: String
)

@Entity(tableName = "local_nw_history")
data class LocalNetWorthPointEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val label: String,
    val assetsCents: Long,
    val liabilitiesCents: Long,
    val netWorthCents: Long,
    val orderIndex: Long
)

@Entity(tableName = "local_ai_messages")
data class LocalAiMessageEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val role: String,
    val text: String,
    val usedSearch: Boolean,
    val usedDeepThinking: Boolean,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Dao
interface StrideLocalDao {
    @Query("SELECT * FROM local_profiles WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<LocalProfileEntity?>

    @Query("SELECT * FROM local_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getProfileOnce(userId: String): LocalProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: LocalProfileEntity)

    @Query("SELECT * FROM local_accounts WHERE userId = :userId")
    fun observeAccounts(userId: String): Flow<List<LocalAccountEntity>>

    @Query("SELECT * FROM local_accounts WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getAccountById(id: String, userId: String): LocalAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: LocalAccountEntity)

    @Query("DELETE FROM local_accounts WHERE id = :id AND userId = :userId")
    suspend fun deleteAccount(id: String, userId: String)

    @Query("SELECT * FROM local_assets WHERE userId = :userId")
    fun observeAssets(userId: String): Flow<List<LocalAssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAsset(asset: LocalAssetEntity)

    @Query("DELETE FROM local_assets WHERE id = :id AND userId = :userId")
    suspend fun deleteAsset(id: String, userId: String)

    @Query("SELECT * FROM local_liabilities WHERE userId = :userId")
    fun observeLiabilities(userId: String): Flow<List<LocalLiabilityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLiability(item: LocalLiabilityEntity)

    @Query("DELETE FROM local_liabilities WHERE id = :id AND userId = :userId")
    suspend fun deleteLiability(id: String, userId: String)

    @Query("SELECT * FROM local_budgets WHERE userId = :userId")
    fun observeBudgets(userId: String): Flow<List<LocalBudgetEntity>>

    @Query("SELECT * FROM local_budgets WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getBudgetById(id: String, userId: String): LocalBudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(item: LocalBudgetEntity)

    @Query("SELECT * FROM local_transactions WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeTransactions(userId: String): Flow<List<LocalTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: LocalTransactionEntity)

    @Query("SELECT * FROM local_goals WHERE userId = :userId")
    fun observeGoals(userId: String): Flow<List<LocalGoalEntity>>

    @Query("SELECT * FROM local_goals WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getGoalById(id: String, userId: String): LocalGoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: LocalGoalEntity)

    @Query("DELETE FROM local_goals WHERE id = :id AND userId = :userId")
    suspend fun deleteGoal(id: String, userId: String)

    @Query("SELECT * FROM local_habits WHERE userId = :userId")
    fun observeHabits(userId: String): Flow<List<LocalHabitEntity>>

    @Query("SELECT * FROM local_habits WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getHabitById(id: String, userId: String): LocalHabitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabit(habit: LocalHabitEntity)

    @Query("DELETE FROM local_habits WHERE id = :id AND userId = :userId")
    suspend fun deleteHabit(id: String, userId: String)

    @Query("SELECT * FROM local_nw_history WHERE userId = :userId ORDER BY orderIndex ASC")
    fun observeNetWorthHistory(userId: String): Flow<List<LocalNetWorthPointEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNetWorthPoint(point: LocalNetWorthPointEntity)

    @Query("SELECT * FROM local_ai_messages WHERE userId = :userId ORDER BY createdAtMs ASC")
    fun observeAiMessages(userId: String): Flow<List<LocalAiMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiMessage(msg: LocalAiMessageEntity)

    @Query("DELETE FROM local_ai_messages WHERE id IN (:ids) AND userId = :userId")
    suspend fun deleteAiMessagesByIds(ids: List<String>, userId: String)

    @Query("DELETE FROM local_profiles WHERE userId = :userId")
    suspend fun clearProfilesForUser(userId: String)

    @Query("DELETE FROM local_accounts WHERE userId = :userId")
    suspend fun clearAccountsForUser(userId: String)

    @Query("DELETE FROM local_assets WHERE userId = :userId")
    suspend fun clearAssetsForUser(userId: String)

    @Query("DELETE FROM local_liabilities WHERE userId = :userId")
    suspend fun clearLiabilitiesForUser(userId: String)

    @Query("DELETE FROM local_budgets WHERE userId = :userId")
    suspend fun clearBudgetsForUser(userId: String)

    @Query("DELETE FROM local_transactions WHERE userId = :userId")
    suspend fun clearTransactionsForUser(userId: String)

    @Query("DELETE FROM local_goals WHERE userId = :userId")
    suspend fun clearGoalsForUser(userId: String)

    @Query("DELETE FROM local_habits WHERE userId = :userId")
    suspend fun clearHabitsForUser(userId: String)

    @Query("DELETE FROM local_nw_history WHERE userId = :userId")
    suspend fun clearNetWorthHistoryForUser(userId: String)

    @Query("DELETE FROM local_ai_messages WHERE userId = :userId")
    suspend fun clearAiMessagesForUser(userId: String)
}

@Database(
    entities = [
        LocalProfileEntity::class,
        LocalAccountEntity::class,
        LocalAssetEntity::class,
        LocalLiabilityEntity::class,
        LocalBudgetEntity::class,
        LocalTransactionEntity::class,
        LocalGoalEntity::class,
        LocalHabitEntity::class,
        LocalNetWorthPointEntity::class,
        LocalAiMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class StrideLocalDatabase : RoomDatabase() {
    abstract fun strideLocalDao(): StrideLocalDao

    companion object {
        @Volatile
        private var INSTANCE: StrideLocalDatabase? = null

        private const val DATABASE_NAME = "stride_local_vault.db"

        fun getInstance(context: Context): StrideLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    val appContext = context.applicationContext
                    val passphrase = LocalDatabaseKeyStore(appContext).getOrCreatePassphrase()
                    try {
                        LocalDatabaseEncryption.prepare(appContext, passphrase)
                        val factory = SupportOpenHelperFactory(passphrase.copyOf())
                        Room.databaseBuilder(
                            appContext,
                            StrideLocalDatabase::class.java,
                            DATABASE_NAME
                        )
                            .openHelperFactory(factory)
                            .build()
                            .also { INSTANCE = it }
                    } finally {
                        passphrase.fill(0)
                    }
                }
            }
        }
    }
}
