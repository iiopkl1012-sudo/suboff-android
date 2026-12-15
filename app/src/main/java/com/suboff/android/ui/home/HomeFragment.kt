package com.suboff.android.ui.home

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.view.updateLayoutParams
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.suboff.android.R
import com.suboff.android.databinding.FragmentHomeBinding
import com.suboff.android.domain.BillingDateCalculator
import com.suboff.android.ui.SubscriptionsViewModel
import com.suboff.android.ui.addSummaryRow
import com.suboff.android.ui.categoryLabel
import com.suboff.android.ui.monthlyWon
import com.suboff.android.ui.needsRoomForText
import com.suboff.android.ui.navigateAction
import com.suboff.android.ui.observeWithView
import com.suboff.android.ui.paymentLabel
import com.suboff.android.ui.paymentLine
import com.suboff.android.ui.reviewLabel
import com.suboff.android.ui.reviewResult
import com.suboff.android.ui.setCopy
import com.suboff.android.ui.trialLabel
import com.suboff.android.ui.trialLine
import com.suboff.android.ui.won

class HomeFragment : Fragment(R.layout.fragment_home) {
    private val model: SubscriptionsViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentHomeBinding.bind(view)
        if (resources.configuration.needsRoomForText) {
            binding.monthlyTotal.setTextAppearance(R.style.Text_SubOff_Amount_Compact)
            binding.homeActions.orientation = LinearLayout.VERTICAL
            listOf(binding.addSubscription, binding.reviewSubscriptions).forEach { action ->
                action.updateLayoutParams<LinearLayout.LayoutParams> {
                    width = ViewGroup.LayoutParams.MATCH_PARENT
                    weight = 0f
                    marginStart = 0
                }
            }
        }
        binding.homeEmpty.setCopy(R.string.home_empty_title, R.string.home_empty_body)
        binding.addSubscription.setOnClickListener { navigateAction(R.id.homeToCreate) }
        binding.reviewSubscriptions.setOnClickListener { navigateAction(R.id.homeToList) }
        binding.reviewFromCard.setOnClickListener { navigateAction(R.id.homeToList) }

        observeWithView(model.overview) { overview ->
            val context = requireContext()
            val active = overview.active
            val expenses = overview.expenses
            binding.monthlyTotal.text = context.monthlyWon(expenses.paidAnnual)
            binding.expenseSummary.text = buildList {
                add(getString(R.string.expense_home_savings, expenses.lowPaid.size, context.monthlyWon(expenses.savingsAnnual)))
                if (expenses.ongoingTrials.isNotEmpty()) {
                    add(getString(R.string.expense_home_trial, context.monthlyWon(expenses.trialAnnual)))
                }
                if (expenses.unconfirmedTrials.isNotEmpty()) {
                    add(getString(R.string.expense_home_unconfirmed, expenses.unconfirmedTrials.size))
                }
            }.joinToString("\n")
            binding.activeCount.text = getString(R.string.active_count, active.size)
            binding.homeEmpty.root.isVisible = active.isEmpty()
            binding.billingHeading.isVisible = active.isNotEmpty()
            binding.upcomingList.isVisible = active.isNotEmpty()
            binding.reviewsHeading.isVisible = active.isNotEmpty()
            binding.reviewCard.isVisible = active.isNotEmpty()
            binding.reviewList.isVisible = overview.reviewTargets.isNotEmpty()
            binding.upcomingList.removeAllViews()
            binding.trialList.removeAllViews()
            binding.reviewList.removeAllViews()

            val upcoming = active.mapNotNull { entry ->
                entry.schedule.payment?.takeIf { it.days <= BillingDateCalculator.UPCOMING_DAYS }
                    ?.let { entry.subscription to it }
            }.sortedBy { it.second.date }
            binding.upcomingEmpty.isVisible = active.isNotEmpty() && upcoming.isEmpty()
            upcoming.forEach { (subscription, payment) ->
                val amount = getString(R.string.payment_estimated_amount, context.won(subscription.price))
                val summary = "${context.paymentLine(payment)}\n$amount"
                addSummaryRow(binding.upcomingList, subscription, summary, R.drawable.ic_calendar, context.paymentLabel(payment)) {
                    navigateAction(R.id.homeToDetail, subscription.id)
                }
            }

            val trials = active.mapNotNull { entry ->
                val trial = entry.schedule.trial ?: return@mapNotNull null
                val days = trial.days ?: return@mapNotNull null
                if (days <= BillingDateCalculator.UPCOMING_DAYS) Triple(entry.subscription, trial, days) else null
            }.sortedWith(compareBy({ it.third < 0 }, { kotlin.math.abs(it.third) }))
            binding.trialHeading.isVisible = active.isNotEmpty()
            binding.trialList.isVisible = trials.isNotEmpty()
            binding.trialEmpty.isVisible = active.isNotEmpty() && trials.isEmpty()
            trials.forEach { (subscription, trial) ->
                addSummaryRow(binding.trialList, subscription, context.trialLine(trial), R.drawable.ic_calendar, context.trialLabel(trial)) {
                    navigateAction(R.id.homeToDetail, subscription.id)
                }
            }

            binding.reviewSummary.text = if (overview.reviewTargets.isEmpty()) getString(R.string.no_review_targets)
                else getString(R.string.review_target_count, overview.reviewTargets.size)
            overview.reviewTargets.forEach { entry ->
                val row = entry.subscription
                val summary = "${getString(row.categoryLabel())}\n${context.reviewResult(entry.latestReview)}"
                addSummaryRow(binding.reviewList, row, summary, label = context.reviewLabel(entry.assessment)) {
                    navigateAction(R.id.homeToDetail, row.id)
                }
            }
        }
    }
}
