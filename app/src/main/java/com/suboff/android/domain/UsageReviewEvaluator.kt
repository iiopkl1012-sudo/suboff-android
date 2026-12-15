package com.suboff.android.domain

import com.suboff.android.data.local.UsageFrequency
import com.suboff.android.data.local.UsageReview
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object UsageReviewEvaluator {
    const val RECHECK_DAYS = 30L

    fun evaluate(active: Boolean, latest: UsageReview?, today: LocalDate): ReviewAssessment {
        if (!active) return ReviewAssessment.INACTIVE
        if (latest == null) return ReviewAssessment.FIRST

        val reviewedOn = BillingDateCalculator.parseDate(latest.reviewDate)
        val frequency = UsageFrequency.entries.firstOrNull { it.name == latest.usageFrequency }
        if (reviewedOn == null || reviewedOn > today || frequency == null) return ReviewAssessment.RECHECK
        if (ChronoUnit.DAYS.between(reviewedOn, today) >= RECHECK_DAYS) return ReviewAssessment.RECHECK
        return when (frequency) {
            UsageFrequency.OFTEN, UsageFrequency.SOMETIMES -> ReviewAssessment.REGULAR
            UsageFrequency.RARELY, UsageFrequency.NEVER -> ReviewAssessment.LOW
        }
    }
}

enum class ReviewAssessment { INACTIVE, FIRST, REGULAR, LOW, RECHECK }
