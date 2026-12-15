package com.suboff.android.domain

import com.suboff.android.data.local.UsageFrequency
import com.suboff.android.data.local.UsageReview
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageReviewEvaluatorTest {
    private val today = LocalDate.parse("2026-12-14")

    @Test fun oftenAndSometimesAreRegular() {
        assertAssessment(ReviewAssessment.REGULAR, UsageFrequency.OFTEN)
        assertAssessment(ReviewAssessment.REGULAR, UsageFrequency.SOMETIMES)
    }

    @Test fun rarelyAndNeverAreLow() {
        assertAssessment(ReviewAssessment.LOW, UsageFrequency.RARELY)
        assertAssessment(ReviewAssessment.LOW, UsageFrequency.NEVER)
    }

    @Test fun noHistoryNeedsFirstReview() {
        assertEquals(ReviewAssessment.FIRST, UsageReviewEvaluator.evaluate(true, null, today))
    }

    @Test fun ageBoundaryKeepsTwentyNineDaysButRechecksThirtyAndOver() {
        assertAssessment(ReviewAssessment.LOW, UsageFrequency.RARELY, age = 29)
        assertAssessment(ReviewAssessment.REGULAR, UsageFrequency.OFTEN, age = 29)
        assertAssessment(ReviewAssessment.RECHECK, UsageFrequency.RARELY, age = 30)
        assertAssessment(ReviewAssessment.RECHECK, UsageFrequency.NEVER, age = 31)
        assertAssessment(ReviewAssessment.RECHECK, UsageFrequency.SOMETIMES, age = 90)
    }

    @Test fun replacingLatestCanClearOrRestoreRecommendation() {
        val states = listOf(UsageFrequency.RARELY, UsageFrequency.OFTEN, UsageFrequency.NEVER)
            .map { UsageReviewEvaluator.evaluate(true, review(it.name), today) }
        assertEquals(listOf(ReviewAssessment.LOW, ReviewAssessment.REGULAR, ReviewAssessment.LOW), states)
    }

    @Test fun inactiveIsExcludedEvenWithLowOrMissingHistory() {
        assertEquals(ReviewAssessment.INACTIVE, UsageReviewEvaluator.evaluate(false, review("NEVER"), today))
        assertEquals(ReviewAssessment.INACTIVE, UsageReviewEvaluator.evaluate(false, null, today))
    }

    @Test fun invalidFutureAndUnknownRecordsNeedRecheck() {
        listOf(
            review("RARELY", "2026-02-30"),
            review("RARELY", ""),
            review("RARELY", "2026-12-15"),
            review("UNKNOWN")
        ).forEach { latest ->
            assertEquals(ReviewAssessment.RECHECK, UsageReviewEvaluator.evaluate(true, latest, today))
        }
    }

    private fun assertAssessment(expected: ReviewAssessment, frequency: UsageFrequency, age: Long = 0) {
        assertEquals(expected, UsageReviewEvaluator.evaluate(true, review(frequency.name, today.minusDays(age).toString()), today))
    }

    private fun review(frequency: String, date: String = today.toString()) =
        UsageReview(subscriptionId = 1L, usageFrequency = frequency, reviewDate = date)
}
