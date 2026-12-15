package com.suboff.android.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.suboff.android.data.local.Subscription
import com.suboff.android.data.local.SubscriptionDetails
import com.suboff.android.data.local.SubscriptionStatus
import com.suboff.android.data.local.UsageFrequency
import com.suboff.android.data.local.UsageReview
import com.suboff.android.data.repository.Repositories
import com.suboff.android.domain.BillingDateCalculator
import com.suboff.android.domain.ExpenseCalculator
import com.suboff.android.domain.SubscriptionSchedule
import com.suboff.android.domain.ReviewAssessment
import com.suboff.android.domain.UsageReviewEvaluator
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SubscriptionsViewModel(application: Application) : AndroidViewModel(application) {
    private val repositories = Repositories(application)
    private val subscriptions = repositories.subscriptions
    private val reviews = repositories.reviews
    private val dates = deviceDates(application)
    private val writeState = MutableStateFlow(WriteState.IDLE)
    val write = writeState.asStateFlow()
    private val reviewWriteState = MutableStateFlow(WriteState.IDLE)
    val reviewWrite = reviewWriteState.asStateFlow()

    fun save(details: SubscriptionDetails) = performWrite {
        if (details.id == 0L) {
            subscriptions.register(
                Subscription(
                    name = details.name,
                    category = details.category,
                    price = details.price,
                    billingCycle = details.billingCycle,
                    billingDate = details.billingDate,
                    isFreeTrial = details.isFreeTrial,
                    trialEndDate = details.trialEndDate
                )
            ) > 0L
        } else {
            subscriptions.updateDetails(details) == 1
        }
    }

    fun cancel(id: Long) = performWrite { subscriptions.cancel(id, LocalDate.now()) == 1 }

    fun recordReview(id: Long, frequency: UsageFrequency) = performWrite(reviewWriteState) {
        reviews.record(id, frequency, LocalDate.now()) > 0L
    }

    fun acknowledgeWrite() {
        if (writeState.value != WriteState.WRITING) writeState.value = WriteState.IDLE
    }

    fun acknowledgeReviewWrite() {
        if (reviewWriteState.value != WriteState.WRITING) reviewWriteState.value = WriteState.IDLE
    }

    private fun performWrite(state: MutableStateFlow<WriteState> = writeState, operation: suspend () -> Boolean) {
        if (!state.compareAndSet(WriteState.IDLE, WriteState.WRITING)) return
        viewModelScope.launch {
            state.value = try {
                if (operation()) WriteState.SUCCEEDED else WriteState.NO_CHANGE
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("SubscriptionsViewModel", "Subscription write failed", error)
                WriteState.FAILED
            }
        }
    }

    fun byStatus(status: SubscriptionStatus?) =
        if (status == null) subscriptions.observeAll() else subscriptions.observeByStatus(status)

    fun subscription(id: Long) = subscriptions.observeById(id)

    internal fun scheduledByStatus(status: SubscriptionStatus?) =
        combine(byStatus(status), reviews.observeLatestPerSubscription(), dates) { rows, latest, today ->
            val byId = latest.associateBy(UsageReview::subscriptionId)
            rows.map { it.scheduled(today, byId[it.id]) }
        }

    internal fun scheduledDetail(id: Long) = combine(subscription(id), reviews.observeLatest(id), dates) { subscription, latest, today ->
        subscription?.scheduled(today, latest)
    }

    internal val overview = scheduledByStatus(null).map(::Overview)

    private fun Subscription.scheduled(today: LocalDate, latest: UsageReview?) = ScheduledSubscription(
        this,
        BillingDateCalculator.schedule(billingDate, billingCycle, active, isFreeTrial, trialEndDate, today),
        latest,
        UsageReviewEvaluator.evaluate(active, latest, today)
    )

    internal data class ScheduledSubscription(
        val subscription: Subscription,
        val schedule: SubscriptionSchedule,
        val latestReview: UsageReview?,
        val assessment: ReviewAssessment
    )
    internal class Overview(rows: List<ScheduledSubscription>) {
        val active = rows.filter { it.subscription.active }
        val expenses = ExpenseCalculator.analyze(rows.map {
            ExpenseCalculator.Entry(it.subscription, it.latestReview, it.assessment, it.schedule.trial)
        })
        val lowUsage = active.filter { it.assessment == ReviewAssessment.LOW }
        val recheck = active.filter { it.assessment == ReviewAssessment.RECHECK }
        val reviewTargets = lowUsage + recheck + active.filter { it.assessment == ReviewAssessment.FIRST }
    }
    enum class WriteState { IDLE, WRITING, SUCCEEDED, NO_CHANGE, FAILED }
}
