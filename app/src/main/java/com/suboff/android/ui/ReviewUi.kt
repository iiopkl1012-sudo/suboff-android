package com.suboff.android.ui

import android.content.Context
import com.suboff.android.R
import com.suboff.android.data.local.UsageFrequency
import com.suboff.android.data.local.UsageReview
import com.suboff.android.domain.ReviewAssessment

internal fun Context.reviewResult(review: UsageReview?): String {
    if (review == null) return getString(R.string.no_review)
    val frequency = UsageFrequency.entries.firstOrNull { it.name == review.usageFrequency }
    return getString(
        R.string.review_result_line,
        review.reviewDate.displayStoredDate(),
        getString(frequency?.label() ?: R.string.review_frequency_unknown)
    )
}

internal fun Context.reviewLabel(assessment: ReviewAssessment): ScheduleLabel? {
    val text = when (assessment) {
        ReviewAssessment.FIRST -> R.string.review_first
        ReviewAssessment.RECHECK -> R.string.review_recheck
        ReviewAssessment.LOW -> R.string.review_recommended
        else -> return null
    }
    return ScheduleLabel(getString(text), assessment == ReviewAssessment.LOW, R.drawable.ic_list)
}
