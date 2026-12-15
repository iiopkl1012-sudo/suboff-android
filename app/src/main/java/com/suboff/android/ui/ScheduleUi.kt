package com.suboff.android.ui

import android.content.Context
import android.widget.TextView
import androidx.core.view.isVisible
import com.suboff.android.R
import com.suboff.android.domain.PaymentDate
import com.suboff.android.domain.PaymentStatus
import com.suboff.android.domain.TrialDate
import com.suboff.android.domain.TrialStatus

internal data class ScheduleLabel(val text: String, val warning: Boolean, val icon: Int = R.drawable.ic_calendar)

internal fun Context.daysLabel(days: Long): String = when {
    days == 0L -> getString(R.string.schedule_today_d_day)
    days < 0 -> getString(R.string.schedule_days_elapsed, -days)
    else -> getString(R.string.schedule_days_left, days)
}

internal fun Context.paymentLabel(payment: PaymentDate): ScheduleLabel? = when (payment.status) {
    PaymentStatus.TODAY -> ScheduleLabel(getString(R.string.payment_today), true)
    PaymentStatus.SOON -> ScheduleLabel(getString(R.string.payment_soon), true)
    PaymentStatus.UPCOMING -> ScheduleLabel(getString(R.string.payment_upcoming), false)
    PaymentStatus.LATER -> null
}

internal fun Context.trialLabel(trial: TrialDate): ScheduleLabel {
    val text = when (trial.status) {
        TrialStatus.ONGOING -> R.string.trial_ongoing
        TrialStatus.UPCOMING -> R.string.trial_upcoming
        TrialStatus.SOON -> R.string.trial_soon
        TrialStatus.TODAY -> R.string.trial_today
        TrialStatus.EXPIRED -> R.string.trial_expired
        TrialStatus.UNKNOWN -> R.string.trial_date_unknown
    }
    return ScheduleLabel(
        getString(text),
        trial.status == TrialStatus.SOON || trial.status == TrialStatus.TODAY ||
            trial.status == TrialStatus.EXPIRED || trial.status == TrialStatus.UNKNOWN
    )
}

internal fun Context.paymentLine(payment: PaymentDate): String = getString(
    R.string.schedule_date_line, getString(R.string.next_date), payment.date.displayDate(), daysLabel(payment.days)
)

internal fun Context.trialLine(trial: TrialDate): String {
    val date = trial.date ?: return getString(R.string.trial_date_unknown)
    return getString(R.string.schedule_date_line, getString(R.string.trial_end), date.displayDate(), daysLabel(requireNotNull(trial.days)))
}

internal fun TextView.bindScheduleLabel(label: ScheduleLabel?) {
    isVisible = label != null
    if (label == null) return
    text = label.text
    val ink = context.getColor(if (label.warning) R.color.warning_ink else R.color.primary_ink)
    val icon = context.getDrawable(label.icon)?.mutate()
    icon?.setTint(ink)
    setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null)
    compoundDrawablePadding = resources.getDimensionPixelSize(R.dimen.space_sm)
    setTextColor(ink)
    setBackgroundResource(if (label.warning) R.drawable.bg_trial else R.drawable.bg_review)
}
