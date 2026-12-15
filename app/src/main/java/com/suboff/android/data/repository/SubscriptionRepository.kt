package com.suboff.android.data.repository

import com.suboff.android.data.local.BillingCycle
import com.suboff.android.data.local.Subscription
import com.suboff.android.data.local.SubscriptionCategory
import com.suboff.android.data.local.SubscriptionDao
import com.suboff.android.data.local.SubscriptionDetails
import com.suboff.android.data.local.SubscriptionStatus
import java.time.LocalDate

class SubscriptionRepository(private val dao: SubscriptionDao) {
    fun observeAll() = dao.observeAll()
    fun observeByStatus(status: SubscriptionStatus) = dao.observeByStatus(status.name)
    fun observeById(id: Long) = dao.observeById(id)

    suspend fun register(subscription: Subscription): Long {
        require(subscription.id == 0L && subscription.status == SubscriptionStatus.ACTIVE.name)
        require(subscription.canceledAt == null)
        subscription.details().validate()
        return dao.insert(subscription)
    }

    suspend fun updateDetails(details: SubscriptionDetails): Int {
        require(details.id > 0L)
        details.validate()
        return dao.updateDetails(details)
    }

    suspend fun cancel(id: Long, canceledOn: LocalDate): Int {
        require(id > 0L)
        val date = canceledOn.toString()
        requireIsoDate(date)
        return dao.updateStatus(id, SubscriptionStatus.ACTIVE.name, SubscriptionStatus.CANCELED.name, date)
    }

    private fun Subscription.details() =
        SubscriptionDetails(id, name, category, price, billingCycle, billingDate, isFreeTrial, trialEndDate)

    private fun SubscriptionDetails.validate() {
        require(name.isNotBlank() && price >= 0)
        SubscriptionCategory.valueOf(category)
        BillingCycle.valueOf(billingCycle)
        requireIsoDate(billingDate)
        require(isFreeTrial == (trialEndDate != null))
        trialEndDate?.let(::requireIsoDate)
    }
}

internal fun requireIsoDate(value: String): LocalDate {
    require(value.length == 10) { "Expected an ISO date in yyyy-MM-dd format" }
    return LocalDate.parse(value)
}
