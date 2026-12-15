package com.suboff.android.ui.subscription

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.core.view.children
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.suboff.android.R
import com.suboff.android.data.local.UsageFrequency
import com.suboff.android.databinding.FragmentSubscriptionDetailBinding
import com.suboff.android.domain.ReviewAssessment
import com.suboff.android.ui.SubscriptionsViewModel
import com.suboff.android.ui.SubscriptionsViewModel.WriteState
import com.suboff.android.ui.active
import com.suboff.android.ui.bindStatus
import com.suboff.android.ui.bindScheduleLabel
import com.suboff.android.ui.categoryIcon
import com.suboff.android.ui.categoryLabel
import com.suboff.android.ui.displayStoredDate
import com.suboff.android.ui.leaveDestination
import com.suboff.android.ui.leaveMissingSubscription
import com.suboff.android.ui.navigateAction
import com.suboff.android.ui.observeWithView
import com.suboff.android.ui.paymentLabel
import com.suboff.android.ui.paymentLine
import com.suboff.android.ui.priceCycle
import com.suboff.android.ui.reviewResult
import com.suboff.android.ui.subscriptionId
import com.suboff.android.ui.trialLabel
import com.suboff.android.ui.trialLine

class SubscriptionDetailFragment : Fragment(R.layout.fragment_subscription_detail) {
    private val model: SubscriptionsViewModel by viewModels()
    private var cancellationDialog: AlertDialog? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentSubscriptionDetailBinding.bind(view)
        val id = arguments.subscriptionId()
        val context = requireContext()
        var reviewAllowed = false
        view.visibility = View.INVISIBLE
        binding.reviewAdvice.isVisible = false
        fun renderReviewControls() {
            val locked = model.reviewWrite.value != WriteState.IDLE
            binding.usageFrequency.isVisible = reviewAllowed
            binding.reviewQuestion.isVisible = reviewAllowed
            binding.saveReview.isVisible = reviewAllowed
            binding.usageFrequency.children.forEach { it.isEnabled = !locked }
            binding.saveReview.isEnabled = reviewAllowed && !locked
            binding.saveReview.setText(if (locked) R.string.saving else R.string.save_review)
            if (!reviewAllowed) binding.reviewSelectionError.isVisible = false
        }
        binding.back.setOnClickListener { leaveDestination(R.id.subscriptionDetailFragment) }
        binding.editSubscription.setOnClickListener { navigateAction(R.id.detailToEdit, id) }
        binding.saveReview.setOnClickListener {
            if (!reviewAllowed || model.reviewWrite.value != WriteState.IDLE) return@setOnClickListener
            val frequency = when (binding.usageFrequency.checkedRadioButtonId) {
                R.id.often -> UsageFrequency.OFTEN
                R.id.sometimes -> UsageFrequency.SOMETIMES
                R.id.rarely -> UsageFrequency.RARELY
                R.id.never -> UsageFrequency.NEVER
                else -> null
            }
            binding.reviewSelectionError.isVisible = frequency == null
            if (frequency != null) {
                model.recordReview(id, frequency)
                renderReviewControls()
            }
        }
        binding.usageFrequency.setOnCheckedChangeListener { _, checked ->
            if (checked != View.NO_ID) binding.reviewSelectionError.isVisible = false
        }
        binding.cancelSubscription.setOnClickListener {
            if (cancellationDialog?.isShowing == true || model.write.value != WriteState.IDLE) return@setOnClickListener
            cancellationDialog = MaterialAlertDialogBuilder(context)
                .setTitle(R.string.confirm_cancel_title)
                .setMessage(R.string.confirm_cancel_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.confirm_cancel_action) { _, _ -> model.cancel(id) }
                .show()
        }

        observeWithView(model.scheduledDetail(id)) { entry ->
            if (entry == null) {
                leaveMissingSubscription(view, R.id.subscriptionDetailFragment)
                return@observeWithView
            }
            val subscription = entry.subscription
            val schedule = entry.schedule
            binding.serviceName.text = subscription.name
            binding.categoryName.setText(subscription.categoryLabel())
            binding.categoryIcon.setImageResource(subscription.categoryIcon())
            binding.statusBadge.bindStatus(subscription)
            binding.priceCycle.text = context.priceCycle(subscription)
            binding.billingBase.text = getString(R.string.field_date, getString(R.string.base_date), subscription.billingDate.displayStoredDate())
            binding.nextPayment.isVisible = subscription.active
            binding.nextPayment.text = schedule.payment?.let(context::paymentLine) ?: getString(R.string.payment_date_unknown)
            binding.paymentBadge.bindScheduleLabel(schedule.payment?.let(context::paymentLabel))
            val end = subscription.trialEndDate?.displayStoredDate() ?: getString(R.string.not_available)
            binding.trialInfo.text = when {
                schedule.trial?.date != null -> context.trialLine(schedule.trial)
                subscription.isFreeTrial -> getString(R.string.trial_info, end)
                else -> getString(R.string.no_trial)
            }
            binding.trialBadge.bindScheduleLabel(schedule.trial?.let(context::trialLabel))
            binding.canceledDate.isVisible = !subscription.active
            binding.canceledDate.text = getString(
                R.string.field_date,
                getString(R.string.canceled_date),
                subscription.canceledAt?.displayStoredDate() ?: getString(R.string.not_available)
            )
            binding.lastReview.text = context.reviewResult(entry.latestReview)
            val advice = when (entry.assessment) {
                ReviewAssessment.LOW -> R.string.review_advice
                ReviewAssessment.RECHECK -> R.string.review_recheck_advice
                else -> null
            }
            binding.reviewAdvice.isVisible = advice != null
            advice?.let(binding.reviewAdvice::setText)
            reviewAllowed = subscription.active
            renderReviewControls()
            binding.cancelSubscription.isVisible = subscription.active
            view.isVisible = true
        }
        observeWithView(model.reviewWrite) { state ->
            when (state) {
                WriteState.SUCCEEDED -> {
                    binding.usageFrequency.clearCheck()
                    Snackbar.make(binding.root, R.string.review_saved, Snackbar.LENGTH_LONG).show()
                    model.acknowledgeReviewWrite()
                }
                WriteState.NO_CHANGE, WriteState.FAILED -> {
                    val text = if (state == WriteState.NO_CHANGE) R.string.review_unavailable else R.string.review_write_error
                    Snackbar.make(binding.root, text, Snackbar.LENGTH_LONG).show()
                    model.acknowledgeReviewWrite()
                }
                else -> Unit
            }
            renderReviewControls()
        }
        observeWithView(model.write) { state ->
            binding.cancelSubscription.isEnabled = state == WriteState.IDLE
            binding.cancelSubscription.setText(if (state == WriteState.WRITING) R.string.saving else R.string.cancel_subscription)
            when (state) {
                WriteState.SUCCEEDED -> {
                    binding.cancelSubscription.isVisible = false
                    Toast.makeText(context.applicationContext, R.string.canceled_message, Toast.LENGTH_SHORT).show()
                    model.acknowledgeWrite()
                }
                WriteState.NO_CHANGE, WriteState.FAILED -> {
                    val text = if (state == WriteState.NO_CHANGE) R.string.cancel_no_change else R.string.cancel_error
                    Snackbar.make(binding.root, text, Snackbar.LENGTH_LONG).show()
                    model.acknowledgeWrite()
                }
                else -> Unit
            }
        }
    }

    override fun onDestroyView() {
        cancellationDialog?.dismiss()
        cancellationDialog = null
        super.onDestroyView()
    }
}
