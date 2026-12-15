package com.suboff.android.domain

import com.suboff.android.data.local.Subscription
import com.suboff.android.data.local.UsageReview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExpenseCalculatorTest {
    private val today = LocalDate.of(2026, 12, 14)

    @Test fun convertsMonthlyAndAnnualPrices() {
        for ((row, expected) in listOf(
            entry(1, 15_000) to (15_000L to 180_000L),
            entry(2, 120_000, "YEARLY") to (10_000L to 120_000L),
            entry(3, 100_000, "YEARLY") to (8_333L to 100_000L)
        )) {
            val annual = ExpenseCalculator.annualCost(row.subscription)!!
            assertEquals(expected.first, ExpenseCalculator.monthlyDisplay(annual))
            assertEquals(expected.second, annual)
        }
    }

    @Test fun roundsOnlyAfterAggregationAndAcceptsLargeIntPrices() {
        val fractional = analyze(entry(1, 6, "YEARLY"), entry(2, 6, "YEARLY"))
        assertEquals(1L, ExpenseCalculator.monthlyDisplay(fractional.paidAnnual))
        assertEquals(1L, ExpenseCalculator.monthlyDisplay(6))
        assertEquals(0L, ExpenseCalculator.monthlyDisplay(5))
        val large = analyze(entry(1, Int.MAX_VALUE), entry(2, Int.MAX_VALUE))
        assertEquals(51_539_607_528L, large.paidAnnual)
        assertEquals(4_294_967_294L, ExpenseCalculator.monthlyDisplay(large.paidAnnual))
    }

    @Test fun matchesRequestedSampleAndCategoryShares() {
        val result = analyze(
            entry(1, 17_000, frequency = "OFTEN"), entry(2, 14_900, frequency = "SOMETIMES"),
            entry(3, 10_900, category = "MUSIC", frequency = "RARELY"),
            entry(4, 120_000, "YEARLY", "PRODUCTIVITY", "NEVER")
        )
        assertEquals(52_800L, ExpenseCalculator.monthlyDisplay(result.paidAnnual))
        assertEquals(633_600L, result.paidAnnual)
        assertEquals(2, result.lowPaid.size)
        assertEquals(listOf(130_800L, 120_000L), result.lowPaid.map { it.annual })
        assertEquals(20_900L, ExpenseCalculator.monthlyDisplay(result.savingsAnnual))
        assertEquals(250_800L, result.savingsAnnual)
        assertEquals(31_900L, ExpenseCalculator.monthlyDisplay(result.remainingAnnual))
        assertEquals(382_800L, result.remainingAnnual)
        assertEquals("39.6", ExpenseCalculator.percent(result.savingsAnnual, result.paidAnnual).toPlainString())
        assertEquals(listOf(382_800L, 130_800L, 120_000L), result.categories.map { it.annual })
        assertEquals(listOf(2, 1, 1), result.categories.map { it.count })
        assertEquals("60.4", ExpenseCalculator.percent(result.categories.first().annual, result.paidAnnual).toPlainString())
    }

    @Test fun separatesOngoingExpiredAndUnverifiableTrials() {
        val result = analyze(
            entry(1, 1_000, frequency = "NEVER", free = true, end = today.toString()),
            entry(2, 2_000, frequency = "NEVER", free = true, end = today.minusDays(1).toString()),
            entry(3, 3_000, free = true, end = null),
            entry(4, 4_000, free = true, end = "yesterday"),
            entry(5, 5_000, free = true, end = today.plusDays(1).toString(), status = "CANCELED")
        )
        assertEquals(4, result.activeCount)
        assertEquals(1, result.canceledCount)
        assertEquals(0, result.paidCount)
        assertEquals(0L, result.paidAnnual)
        assertEquals(0L, result.savingsAnnual)
        assertEquals(1, result.ongoingTrials.size)
        assertEquals(3, result.unconfirmedTrials.size)
        assertEquals(12_000L, result.trialAnnual)
        assertEquals(108_000L, result.unconfirmedAnnual)
        assertEquals(12_000L, result.avoidableTrialAnnual)
    }

    @Test fun onlyFreshValidLowUseCanReducePaidCosts() {
        val result = analyze(
            entry(1, 1_000, frequency = "RARELY", reviewDate = today.minusDays(29).toString()),
            entry(2, 2_000, frequency = "NEVER", reviewDate = today.minusDays(30).toString()),
            entry(3, 3_000),
            entry(4, 4_000, frequency = "NEVER", status = "CANCELED"),
            entry(5, 5_000, frequency = "NEVER", reviewDate = "invalid"),
            entry(6, 6_000, frequency = "NEVER", reviewDate = today.plusDays(1).toString()),
            entry(7, 7_000, frequency = "UNKNOWN")
        )
        assertEquals(listOf(1L), result.lowPaid.map { it.entry.subscription.id })
        assertEquals(12_000L, result.savingsAnnual)
        assertEquals(288_000L, result.paidAnnual)
    }

    @Test fun replacingLatestRecordUpdatesSavingsWithoutCountingHistory() {
        val prior = entry(1, 5_000, frequency = "NEVER")
        val current = entry(1, 5_000, frequency = "OFTEN")
        assertEquals(60_000L, analyze(prior).savingsAnnual)
        assertEquals(0L, analyze(current).savingsAnnual)
        assertEquals(60_000L, analyze(current).paidAnnual)
    }

    @Test fun handlesEmptyCanceledZeroAndAllLow() {
        assertEquals(0, analyze().registeredCount)
        assertEquals(0L, analyze(entry(1, 5_000, status = "CANCELED")).paidAnnual)
        val zero = analyze(entry(1, 0, frequency = "NEVER"))
        assertEquals(1, zero.categories.size)
        assertEquals("0", ExpenseCalculator.percent(0, zero.paidAnnual).toPlainString())
        val allLow = analyze(entry(1, 5_000, frequency = "NEVER"))
        assertEquals(0L, allLow.remainingAnnual)
        assertEquals("100.0", ExpenseCalculator.percent(allLow.savingsAnnual, allLow.paidAnnual).toPlainString())
    }

    @Test fun excludesInvalidCostsAndGroupsUnknownCategories() {
        val invalidCycle = entry(1, 100, "WEEKLY")
        val negative = entry(2, -100)
        assertNull(ExpenseCalculator.annualCost(invalidCycle.subscription))
        assertNull(ExpenseCalculator.annualCost(negative.subscription))
        val result = analyze(invalidCycle, negative, entry(3, 1_000, category = "OTHER"), entry(4, 2_000, category = "UNKNOWN"))
        assertEquals(2, result.excludedPriceCount)
        assertEquals(4, result.paidCount)
        assertEquals(36_000L, result.paidAnnual)
        assertNull(result.categories.single().category)
        assertTrue(result.lowPaid.isEmpty())
    }

    private fun analyze(vararg entries: ExpenseCalculator.Entry) = ExpenseCalculator.analyze(entries.toList())

    private fun entry(
        id: Long,
        price: Int,
        cycle: String = "MONTHLY",
        category: String = "VIDEO",
        frequency: String? = null,
        reviewDate: String = today.toString(),
        status: String = "ACTIVE",
        free: Boolean = false,
        end: String? = null
    ): ExpenseCalculator.Entry {
        val subscription = Subscription(id, "Subscription $id", category, price, cycle, today.toString(), free, end, status)
        val latest = frequency?.let { UsageReview(subscriptionId = id, usageFrequency = it, reviewDate = reviewDate) }
        val active = status == "ACTIVE"
        val trial = BillingDateCalculator.schedule(subscription.billingDate, cycle, active, free, end, today).trial
        return ExpenseCalculator.Entry(subscription, latest, UsageReviewEvaluator.evaluate(active, latest, today), trial)
    }
}
