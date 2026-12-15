package com.suboff.android.domain

import com.suboff.android.data.local.BillingCycle
import com.suboff.android.data.local.Subscription
import com.suboff.android.data.local.SubscriptionCategory
import com.suboff.android.data.local.SubscriptionStatus
import com.suboff.android.data.local.UsageReview
import java.math.BigDecimal
import java.math.RoundingMode

internal object ExpenseCalculator {
    // An exact annual total also represents the numerator of the monthly average.
    fun annualCost(row: Subscription): Long? {
        if (row.price < 0) return null
        return when (row.billingCycle) {
            BillingCycle.MONTHLY.name -> row.price.toLong() * 12
            BillingCycle.YEARLY.name -> row.price.toLong()
            else -> null
        }
    }

    fun monthlyDisplay(annual: Long): Long =
        BigDecimal.valueOf(annual).divide(BigDecimal.valueOf(12), 0, RoundingMode.HALF_UP).longValueExact()

    fun percent(part: Long, total: Long): BigDecimal =
        if (total == 0L) BigDecimal.ZERO else BigDecimal.valueOf(part).movePointRight(2)
            .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP)

    fun analyze(entries: List<Entry>): Result {
        val active = entries.filter { it.subscription.status == SubscriptionStatus.ACTIVE.name }
        val trials = active.filter { it.subscription.isFreeTrial }
        val (ongoing, unconfirmed) = trials.partition {
            when (it.trial?.status) {
                TrialStatus.ONGOING, TrialStatus.UPCOMING, TrialStatus.SOON, TrialStatus.TODAY -> true
                else -> false
            }
        }
        val paid = active.filterNot { it.subscription.isFreeTrial }
        val priced = paid.mapNotNull { entry ->
            annualCost(entry.subscription)?.let { Cost(entry, it) }
        }
        val categories = priced.groupBy { cost ->
            SubscriptionCategory.entries.firstOrNull { it.name == cost.entry.subscription.category }
        }.map { (category, rows) -> CategoryCost(category, rows.size, rows.sumOf { it.annual }) }
            .sortedWith(compareByDescending<CategoryCost> { it.annual }.thenBy { it.category?.name.orEmpty() })

        return Result(
            registeredCount = entries.size,
            activeCount = active.size,
            paidCount = paid.size,
            canceledCount = entries.count { it.subscription.status == SubscriptionStatus.CANCELED.name },
            excludedPriceCount = active.count { annualCost(it.subscription) == null },
            categories = categories,
            paidAnnual = priced.sumOf { it.annual },
            lowPaid = priced.filter { it.entry.assessment == ReviewAssessment.LOW },
            ongoingTrials = ongoing,
            unconfirmedTrials = unconfirmed
        )
    }

    data class Entry(
        val subscription: Subscription,
        val latestReview: UsageReview?,
        val assessment: ReviewAssessment,
        val trial: TrialDate?
    )

    data class Cost(val entry: Entry, val annual: Long)
    data class CategoryCost(val category: SubscriptionCategory?, val count: Int, val annual: Long)

    data class Result(
        val registeredCount: Int,
        val activeCount: Int,
        val paidCount: Int,
        val canceledCount: Int,
        val excludedPriceCount: Int,
        val categories: List<CategoryCost>,
        val paidAnnual: Long,
        val lowPaid: List<Cost>,
        val ongoingTrials: List<Entry>,
        val unconfirmedTrials: List<Entry>
    ) {
        val savingsAnnual = lowPaid.sumOf { it.annual }
        val remainingAnnual = paidAnnual - savingsAnnual
        val lowTrials = ongoingTrials.filter { it.assessment == ReviewAssessment.LOW }
        val trialAnnual = projectedCost(ongoingTrials)
        val unconfirmedAnnual = projectedCost(unconfirmedTrials)
        val avoidableTrialAnnual = projectedCost(lowTrials)

        private fun projectedCost(entries: List<Entry>): Long =
            entries.sumOf { annualCost(it.subscription) ?: 0L }
    }
}
