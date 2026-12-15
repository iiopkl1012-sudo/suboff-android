package com.suboff.android.domain

import com.suboff.android.data.local.BillingCycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class BillingDateCalculatorTest {
    @Test fun monthlyUsesCurrentOccurrenceOrNextOccurrence() {
        monthly("2026-01-15", "2026-02-14", "2026-02-15")
        monthly("2026-01-15", "2026-02-15", "2026-02-15")
        monthly("2026-01-15", "2026-02-16", "2026-03-15")
    }

    @Test fun yearlyUsesCurrentOccurrenceOrNextOccurrence() {
        yearly("2023-04-12", "2026-04-11", "2026-04-12")
        yearly("2023-04-12", "2026-04-12", "2026-04-12")
        yearly("2023-04-12", "2026-04-13", "2027-04-12")
    }

    @Test fun futureInitialDateIsNeverBackdated() {
        monthly("2028-03-31", "2026-01-01", "2028-03-31")
        yearly("2028-02-29", "2026-01-01", "2028-02-29")
    }

    @Test fun monthlyClampsToLastDaySeparatelyForEachMonth() {
        monthly("2025-01-31", "2025-02-01", "2025-02-28")
        monthly("2024-01-31", "2024-02-01", "2024-02-29")
        monthly("2025-01-31", "2025-03-01", "2025-03-31")
        monthly("2024-01-31", "2024-02-29", "2024-02-29")
        monthly("2026-01-31", "2026-04-30", "2026-04-30")
        monthly("2026-01-31", "2026-06-01", "2026-06-30")
        monthly("2026-01-30", "2026-03-01", "2026-03-30")
    }

    @Test fun yearlyLeapDateReturnsInTheNextLeapYear() {
        yearly("2024-02-29", "2025-02-01", "2025-02-28")
        yearly("2024-02-29", "2025-02-28", "2025-02-28")
        yearly("2024-02-29", "2027-03-01", "2028-02-29")
    }

    @Test fun decemberRollsOverToJanuary() {
        monthly("2026-12-25", "2026-12-26", "2027-01-25")
        yearly("2025-12-25", "2026-12-26", "2027-12-25")
    }

    @Test fun skipsManyOldCyclesWithoutChangingTheAnchor() {
        monthly("1999-01-31", "2026-12-14", "2026-12-31")
        yearly("1999-01-31", "2026-12-14", "2027-01-31")
    }

    @Test fun paymentDaysAndUrgencyBoundaries() {
        val boundaries = mapOf(
            0L to PaymentStatus.TODAY, 1L to PaymentStatus.SOON, 3L to PaymentStatus.SOON,
            4L to PaymentStatus.UPCOMING, 7L to PaymentStatus.UPCOMING, 8L to PaymentStatus.LATER
        )
        boundaries.forEach { (days, expected) ->
            val payment = checkNotNull(scheduling(bill = today.plusDays(days).toString()).payment)
            assertEquals(days, payment.days)
            assertEquals(expected, payment.status)
        }
    }

    @Test fun trialDaysAndUrgencyBoundaries() {
        val boundaries = mapOf(
            8L to TrialStatus.ONGOING, 7L to TrialStatus.UPCOMING, 4L to TrialStatus.UPCOMING,
            3L to TrialStatus.SOON, 1L to TrialStatus.SOON, 0L to TrialStatus.TODAY, -1L to TrialStatus.EXPIRED
        )
        boundaries.forEach { (days, expected) ->
            val trial = checkNotNull(scheduling(isTrial = true, trialEnd = today.plusDays(days).toString()).trial)
            assertEquals(days, trial.days)
            assertEquals(expected, trial.status)
        }
    }

    @Test fun canceledSubscriptionsDoNotHaveScheduleWarnings() {
        val result = scheduling(active = false, isTrial = true, trialEnd = today.toString())
        assertNull(result.payment)
        assertNull(result.trial)
    }

    @Test fun invalidDatesCycleAndMissingTrialAreHandledIndependently() {
        assertNull(scheduling(bill = "2026-02-29").payment)
        assertNull(scheduling(bill = "").payment)
        assertNull(scheduling(bill = "2026.12.14").payment)
        assertNull(scheduling(cycle = "UNKNOWN").payment)
        assertNull(scheduling(trialEnd = today.toString()).trial)
        assertEquals(TrialStatus.UNKNOWN, scheduling(isTrial = true, trialEnd = null).trial?.status)
        assertEquals(TrialStatus.UNKNOWN, scheduling(isTrial = true, trialEnd = "2026-02-30").trial?.status)
        assertNotNull(scheduling(isTrial = true, trialEnd = "invalid").payment)
    }

    @Test fun trialEndDoesNotRewriteTheBillingAnchor() {
        val result = scheduling(bill = "2026-12-19", isTrial = true, trialEnd = "2026-12-16")
        assertEquals(date("2026-12-19"), result.payment?.date)
        assertEquals(date("2026-12-16"), result.trial?.date)
    }

    @Test fun nextPaymentOutsideStorageYearRangeIsUnavailable() {
        assertNull(BillingDateCalculator.nextPayment(date("9999-12-01"), BillingCycle.MONTHLY, date("9999-12-02")))
        assertNull(BillingDateCalculator.nextPayment(date("9999-12-01"), BillingCycle.YEARLY, date("9999-12-02")))
    }

    private fun monthly(anchor: String, on: String, expected: String) = checkDate(anchor, BillingCycle.MONTHLY, on, expected)
    private fun yearly(anchor: String, on: String, expected: String) = checkDate(anchor, BillingCycle.YEARLY, on, expected)
    private fun checkDate(anchor: String, cycle: BillingCycle, on: String, expected: String) {
        assertEquals(date(expected), BillingDateCalculator.nextPayment(date(anchor), cycle, date(on)))
    }

    private val today = date("2026-12-14")
    private fun date(value: String) = LocalDate.parse(value)

    private fun scheduling(
        bill: String = "2026-12-14",
        cycle: String = BillingCycle.MONTHLY.name,
        active: Boolean = true,
        isTrial: Boolean = false,
        trialEnd: String? = null
    ) = BillingDateCalculator.schedule(bill, cycle, active, isTrial, trialEnd, today)
}
