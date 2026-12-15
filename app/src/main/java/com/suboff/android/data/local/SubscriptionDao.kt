package com.suboff.android.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    @Insert
    suspend fun insert(subscription: Subscription): Long

    @Query("SELECT * FROM Subscription ORDER BY id")
    fun observeAll(): Flow<List<Subscription>>

    @Query("SELECT * FROM Subscription WHERE status = :status ORDER BY id")
    fun observeByStatus(status: String): Flow<List<Subscription>>

    @Query("SELECT * FROM Subscription WHERE id = :id")
    fun observeById(id: Long): Flow<Subscription?>

    @Update(entity = Subscription::class)
    suspend fun updateDetails(details: SubscriptionDetails): Int

    @Query("""
        UPDATE Subscription SET status = :status, canceledAt = :canceledAt
        WHERE id = :id AND status = :expectedStatus
    """)
    suspend fun updateStatus(id: Long, expectedStatus: String, status: String, canceledAt: String?): Int

    @Delete
    suspend fun delete(subscription: Subscription): Int
}

// Editing details cannot accidentally overwrite a concurrent status change.
data class SubscriptionDetails(
    val id: Long,
    val name: String,
    val category: String,
    val price: Int,
    val billingCycle: String,
    val billingDate: String,
    val isFreeTrial: Boolean,
    val trialEndDate: String?
)
