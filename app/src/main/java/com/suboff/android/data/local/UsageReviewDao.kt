package com.suboff.android.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UsageReviewDao {
    // The status check and insert share a single SQLite statement.
    @Query("""
        INSERT INTO UsageReview (subscriptionId, usageFrequency, reviewDate)
        SELECT id, :frequency, :date FROM Subscription
        WHERE id = :id AND status = :activeStatus
    """)
    suspend fun insertForActive(id: Long, frequency: String, date: String, activeStatus: String): Long

    @Query("SELECT * FROM UsageReview ORDER BY reviewDate DESC, id DESC")
    fun observeAll(): Flow<List<UsageReview>>

    @Query("SELECT * FROM UsageReview WHERE subscriptionId = :id ORDER BY reviewDate DESC, id DESC")
    fun observeForSubscription(id: Long): Flow<List<UsageReview>>

    @Query("SELECT * FROM UsageReview WHERE subscriptionId = :id ORDER BY reviewDate DESC, id DESC LIMIT 1")
    fun observeLatest(id: Long): Flow<UsageReview?>

    @Query("""
        SELECT review.* FROM Subscription AS subscription
        JOIN UsageReview AS review ON review.id = (
            SELECT candidate.id FROM UsageReview AS candidate
            WHERE candidate.subscriptionId = subscription.id
            ORDER BY candidate.reviewDate DESC, candidate.id DESC LIMIT 1
        )
        ORDER BY subscription.id
    """)
    fun observeLatestPerSubscription(): Flow<List<UsageReview>>

    @Update
    suspend fun update(review: UsageReview): Int

    @Delete
    suspend fun delete(review: UsageReview): Int
}
