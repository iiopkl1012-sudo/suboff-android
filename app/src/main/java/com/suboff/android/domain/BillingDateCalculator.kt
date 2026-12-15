package com.suboff.android.domain

import com.suboff.android.data.local.BillingCycle
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

object BillingDateCalculator {
    const val UPCOMING_DAYS = 7L
    private const val URGENT_DAYS = 3L

    fun parseDate(value: String?): LocalDate? {
        if (value?.length != 10) return null
        return try {
            LocalDate.parse(value).takeIf { it.year in 1..9999 }
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun nextPayment(anchor: LocalDate, cycle: BillingCycle, today: LocalDate): LocalDate? {
        if (anchor.year !in 1..9999 || today.year !in 1..9999) return null
        if (today <= anchor) return anchor
        return when (cycle) {
            BillingCycle.MONTHLY -> {
                val month = YearMonth.from(today)
                val candidate = month.atDay(minOf(anchor.dayOfMonth, month.lengthOfMonth()))
                if (candidate >= today) candidate
                else month.plusMonths(1).let { it.atDay(minOf(anchor.dayOfMonth, it.lengthOfMonth())) }
            }
            BillingCycle.YEARLY -> {
                val candidate = anchor.withYear(today.year)
                if (candidate >= today) candidate else anchor.withYear(today.year + 1)
            }
        }.takeIf { it.year <= 9999 }
    }

    fun schedule(
        billingDate: String,
        billingCycle: String,
        active: Boolean,
        isFreeTrial: Boolean,
        trialEndDate: String?,
        today: LocalDate
    ): SubscriptionSchedule {
        if (!active) return SubscriptionSchedule(null, null)
        val anchor = parseDate(billingDate)
        val cycle = BillingCycle.entries.firstOrNull { it.name == billingCycle }
        val payment = if (anchor == null || cycle == null) null else nextPayment(anchor, cycle, today)
        return SubscriptionSchedule(
            payment?.let {
                val days = ChronoUnit.DAYS.between(today, it)
                PaymentDate(it, days, when (days) {
                    0L -> PaymentStatus.TODAY
                    in 1L..URGENT_DAYS -> PaymentStatus.SOON
                    in (URGENT_DAYS + 1)..UPCOMING_DAYS -> PaymentStatus.UPCOMING
                    else -> PaymentStatus.LATER
                })
            },
            if (isFreeTrial) trial(trialEndDate, today) else null
        )
    }

    private fun trial(value: String?, today: LocalDate): TrialDate {
        val end = parseDate(value) ?: return TrialDate(null, null, TrialStatus.UNKNOWN)
        val days = ChronoUnit.DAYS.between(today, end)
        val state = when {
            days < 0 -> TrialStatus.EXPIRED
            days == 0L -> TrialStatus.TODAY
            days <= URGENT_DAYS -> TrialStatus.SOON
            days <= UPCOMING_DAYS -> TrialStatus.UPCOMING
            else -> TrialStatus.ONGOING
        }
        return TrialDate(end, days, state)
    }
}

data class SubscriptionSchedule(val payment: PaymentDate?, val trial: TrialDate?)
data class PaymentDate(val date: LocalDate, val days: Long, val status: PaymentStatus)
data class TrialDate(val date: LocalDate?, val days: Long?, val status: TrialStatus)
enum class PaymentStatus { TODAY, SOON, UPCOMING, LATER }
enum class TrialStatus { ONGOING, UPCOMING, SOON, TODAY, EXPIRED, UNKNOWN }
