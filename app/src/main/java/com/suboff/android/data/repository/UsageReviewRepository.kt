package com.suboff.android.data.repository

import com.suboff.android.data.local.UsageFrequency
import com.suboff.android.data.local.SubscriptionStatus
import com.suboff.android.data.local.UsageReviewDao
import java.time.LocalDate

class UsageReviewRepository(private val dao: UsageReviewDao) {
    fun observeAll() = dao.observeAll()
    fun observeForSubscription(id: Long) = dao.observeForSubscription(id)
    fun observeLatest(id: Long) = dao.observeLatest(id)
    fun observeLatestPerSubscription() = dao.observeLatestPerSubscription()

    suspend fun record(subscriptionId: Long, frequency: UsageFrequency, reviewedOn: LocalDate): Long {
        require(subscriptionId > 0L)
        val date = reviewedOn.toString()
        requireIsoDate(date)
        return dao.insertForActive(subscriptionId, frequency.name, date, SubscriptionStatus.ACTIVE.name)
    }
}
