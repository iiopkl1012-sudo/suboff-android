package com.suboff.android.ui.subscription

import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.addCallback
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.withResumed
import androidx.navigation.fragment.findNavController
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.suboff.android.R
import com.suboff.android.data.local.BillingCycle
import com.suboff.android.data.local.Subscription
import com.suboff.android.data.local.SubscriptionCategory
import com.suboff.android.data.local.SubscriptionDetails
import com.suboff.android.databinding.FragmentSubscriptionFormBinding
import com.suboff.android.domain.BillingDateCalculator
import com.suboff.android.ui.SubscriptionsViewModel
import com.suboff.android.ui.SubscriptionsViewModel.WriteState
import com.suboff.android.ui.categoryLabel
import com.suboff.android.ui.displayDate
import com.suboff.android.ui.needsRoomForText
import com.suboff.android.ui.isCreateRequest
import com.suboff.android.ui.isEditRequest
import com.suboff.android.ui.leaveDestination
import com.suboff.android.ui.leaveMissingSubscription
import com.suboff.android.ui.label
import com.suboff.android.ui.observeWithView
import com.suboff.android.ui.subscriptionId
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.take

class SubscriptionFormFragment : Fragment(R.layout.fragment_subscription_form) {
    private val model: SubscriptionsViewModel by viewModels()
    private var baseDate: LocalDate? = null
    private var trialEnd: LocalDate? = null
    private var discardDialog: AlertDialog? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentSubscriptionFormBinding.bind(view)
        if (arguments.isCreateRequest()) {
            bindForm(binding, null, savedInstanceState)
            return
        }
        if (!arguments.isEditRequest()) {
            leaveMissingSubscription(view, R.id.subscriptionFormFragment)
            return
        }
        view.visibility = View.INVISIBLE
        var bound = false
        observeWithView(model.subscription(arguments.subscriptionId()).take(1)) { existing ->
            if (existing == null) {
                leaveMissingSubscription(view, R.id.subscriptionFormFragment)
            } else if (!bound) {
                bindForm(binding, existing, savedInstanceState)
                bound = true
                view.isVisible = true
            }
        }
    }

    private fun bindForm(
        binding: FragmentSubscriptionFormBinding,
        existing: Subscription?,
        savedInstanceState: Bundle?
    ) {
        val create = existing == null
        val categories = SubscriptionCategory.entries.map { getString(it.label()) }
        binding.category.setSimpleItems(categories.toTypedArray())
        binding.category.setOnItemClickListener { _, _, _, _ -> binding.categoryLayout.error = null }
        binding.formTitle.setText(if (create) R.string.add else R.string.edit)
        binding.save.setText(if (create) R.string.save else R.string.save_changes)
        if (savedInstanceState == null) {
            baseDate = BillingDateCalculator.parseDate(existing?.billingDate)
            trialEnd = BillingDateCalculator.parseDate(existing?.trialEndDate)
            binding.serviceName.setText(existing?.name.orEmpty())
            binding.category.setText(existing?.let { getString(it.categoryLabel()) }.orEmpty(), false)
            binding.paymentAmount.setText(existing?.price?.toString().orEmpty())
            existing?.let { subscription ->
                val selectedCycle = cycleButton(subscription)
                if (selectedCycle != View.NO_ID) binding.billingCycle.check(selectedCycle)
            }
            binding.freeTrial.isChecked = existing?.isFreeTrial == true
        } else {
            baseDate = BillingDateCalculator.parseDate(savedInstanceState.getString(BASE_DATE) ?: existing?.billingDate)
            trialEnd = BillingDateCalculator.parseDate(savedInstanceState.getString(TRIAL_END) ?: existing?.trialEndDate)
        }

        fun renderDates() {
            binding.baseDate.text = dateLabel(R.string.base_date, baseDate)
            binding.trialEnd.text = dateLabel(R.string.trial_end, trialEnd)
            binding.trialEnd.isVisible = binding.freeTrial.isChecked
            binding.paymentAmountLayout.helperText =
                if (binding.freeTrial.isChecked) getString(R.string.trial_amount_help) else null
            if (!binding.freeTrial.isChecked) binding.trialEndError.isVisible = false
            binding.pastTrialHint.isVisible =
                binding.freeTrial.isChecked && trialEnd?.isBefore(LocalDate.now()) == true
        }

        fun onBaseDate(date: LocalDate) {
            baseDate = date
            binding.baseDateError.isVisible = false
            renderDates()
        }

        fun onTrialEnd(date: LocalDate) {
            trialEnd = date
            binding.trialEndError.isVisible = false
            renderDates()
        }

        binding.freeTrial.setOnCheckedChangeListener { _, _ -> renderDates() }
        binding.billingCycle.addOnButtonCheckedListener { _, _, checked ->
            if (checked) binding.cycleError.isVisible = false
        }
        binding.baseDate.setOnClickListener { showDatePicker(BASE_DATE, R.string.base_date, baseDate, ::onBaseDate) }
        binding.trialEnd.setOnClickListener { showDatePicker(TRIAL_END, R.string.trial_end, trialEnd, ::onTrialEnd) }
        restoreDatePicker(BASE_DATE, ::onBaseDate)
        restoreDatePicker(TRIAL_END, ::onTrialEnd)
        binding.save.setOnClickListener {
            val details = validate(binding, existing?.id ?: 0L, categories) ?: return@setOnClickListener
            WindowCompat.getInsetsController(requireActivity().window, binding.root).hide(WindowInsetsCompat.Type.ime())
            model.save(details)
        }
        binding.back.setOnClickListener { requestExit(binding, existing) }
        binding.cancel.setOnClickListener { requestExit(binding, existing) }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            requestExit(binding, existing)
        }
        renderDates()
        observeWrites(binding, create)
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        val binding = FragmentSubscriptionFormBinding.bind(requireView())
        binding.trialEnd.isVisible = binding.freeTrial.isChecked
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(BASE_DATE, baseDate?.toString())
        outState.putString(TRIAL_END, trialEnd?.toString())
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        discardDialog?.dismiss()
        discardDialog = null
        super.onDestroyView()
    }

    private fun requestExit(binding: FragmentSubscriptionFormBinding, existing: Subscription?) {
        if (model.write.value in setOf(WriteState.WRITING, WriteState.SUCCEEDED)) return
        if (discardDialog?.isShowing == true) return
        if (!hasChanges(binding, existing)) {
            leaveDestination(R.id.subscriptionFormFragment)
            return
        }
        discardDialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.discard_changes_title)
            .setMessage(R.string.discard_changes_message)
            .setNegativeButton(R.string.keep_editing, null)
            .setPositiveButton(R.string.discard_changes) { _, _ ->
                leaveDestination(R.id.subscriptionFormFragment)
            }
            .show()
    }

    private fun hasChanges(binding: FragmentSubscriptionFormBinding, existing: Subscription?): Boolean {
        val originalCycle = existing?.let(::cycleButton) ?: View.NO_ID
        val originalCategory = existing?.let { getString(it.categoryLabel()) }.orEmpty()
        val originalTrialEnd = existing?.trialEndDate
        val freeTrial = binding.freeTrial.isChecked
        return binding.serviceName.text.toString() != existing?.name.orEmpty() ||
            binding.category.text.toString() != originalCategory ||
            binding.paymentAmount.text.toString() != existing?.price?.toString().orEmpty() ||
            binding.billingCycle.checkedButtonId != originalCycle ||
            baseDate?.toString() != existing?.billingDate ||
            freeTrial != (existing?.isFreeTrial == true) ||
            (freeTrial && trialEnd?.toString() != originalTrialEnd)
    }

    private fun cycleButton(subscription: Subscription): Int =
        when (subscription.billingCycle) {
            BillingCycle.YEARLY.name -> R.id.yearlyCycle
            BillingCycle.MONTHLY.name -> R.id.monthlyCycle
            else -> View.NO_ID
        }

    private fun validate(
        binding: FragmentSubscriptionFormBinding,
        id: Long,
        categories: List<String>
    ): SubscriptionDetails? {
        val name = binding.serviceName.text.toString().trim()
        val category = SubscriptionCategory.entries.getOrNull(categories.indexOf(binding.category.text.toString()))
        val amount = binding.paymentAmount.text.toString().trim()
        val price = amount.takeIf { digits -> digits.all { it in '0'..'9' } }?.toIntOrNull()
        val cycle = when (binding.billingCycle.checkedButtonId) {
            R.id.monthlyCycle -> BillingCycle.MONTHLY
            R.id.yearlyCycle -> BillingCycle.YEARLY
            else -> null
        }
        val date = baseDate
        val freeTrial = binding.freeTrial.isChecked
        val end = trialEnd.takeIf { freeTrial }
        binding.serviceNameLayout.error = getString(R.string.required).takeIf { name.isEmpty() }
        binding.categoryLayout.error = getString(R.string.required).takeIf { category == null }
        binding.paymentAmountLayout.error = when {
            amount.isEmpty() -> getString(R.string.required)
            price == null -> getString(R.string.invalid_price)
            else -> null
        }
        binding.cycleError.isVisible = cycle == null
        binding.baseDateError.isVisible = date == null || date.year !in 1..9999
        binding.trialEndError.isVisible = freeTrial && (end == null || end.year !in 1..9999)
        binding.baseDateError.setText(if (date == null) R.string.required else R.string.invalid_date_format)
        binding.trialEndError.setText(if (end == null) R.string.required else R.string.invalid_date_format)

        val invalid = when {
            name.isEmpty() -> binding.serviceName
            category == null -> binding.category
            price == null -> binding.paymentAmount
            cycle == null -> binding.cycleError
            binding.baseDateError.isVisible -> binding.baseDateError
            binding.trialEndError.isVisible -> binding.trialEndError
            else -> null
        }
        if (invalid != null) {
            invalid.requestFocus()
            invalid.post { invalid.requestRectangleOnScreen(Rect(0, 0, invalid.width, invalid.height), false) }
            return null
        }
        return SubscriptionDetails(
            id, name, requireNotNull(category).name, requireNotNull(price), requireNotNull(cycle).name,
            requireNotNull(date).toString(), freeTrial, end?.toString()
        )
    }

    private fun observeWrites(binding: FragmentSubscriptionFormBinding, create: Boolean) {
        observeWithView(model.write) { state ->
            val locked = state == WriteState.WRITING || state == WriteState.SUCCEEDED
            listOf(
                binding.save, binding.cancel, binding.back, binding.serviceName, binding.categoryLayout,
                binding.category, binding.paymentAmount, binding.monthlyCycle, binding.yearlyCycle,
                binding.baseDate, binding.freeTrial, binding.trialEnd
            ).forEach { it.isEnabled = !locked }
            binding.save.setText(
                if (locked) R.string.saving else if (create) R.string.save else R.string.save_changes
            )
            when (state) {
                WriteState.SUCCEEDED -> {
                    val nav = findNavController()
                    val entry = nav.currentBackStackEntry ?: return@observeWithView
                    entry.lifecycle.withResumed {
                        if (entry != nav.currentBackStackEntry || entry.destination.id != R.id.subscriptionFormFragment) return@withResumed
                        val context = requireContext().applicationContext
                        if (nav.popBackStack()) {
                            model.acknowledgeWrite()
                            Toast.makeText(context, if (create) R.string.created_message else R.string.updated_message, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                WriteState.NO_CHANGE, WriteState.FAILED -> {
                    val text = if (state == WriteState.NO_CHANGE) R.string.update_target_missing else R.string.save_error
                    Snackbar.make(binding.root, text, Snackbar.LENGTH_LONG).show()
                    model.acknowledgeWrite()
                }
                else -> Unit
            }
        }
    }

    private fun dateLabel(@StringRes field: Int, date: LocalDate?): String =
        getString(R.string.field_date, getString(field), date?.displayDate() ?: getString(R.string.date_choose))

    private fun showDatePicker(
        tag: String,
        @StringRes title: Int,
        selected: LocalDate?,
        onSelected: (LocalDate) -> Unit
    ) {
        if (childFragmentManager.isStateSaved || childFragmentManager.findFragmentByTag(tag) != null) return
        val dateInput = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(title)
            .setNegativeButtonText(R.string.cancel)
            .setPositiveButtonText(R.string.confirm)
            .setTextInputFormat(dateInput)
            .setInputMode(
                if (resources.configuration.needsRoomForText) MaterialDatePicker.INPUT_MODE_TEXT
                else MaterialDatePicker.INPUT_MODE_CALENDAR
            )
            .setSelection(selected?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli())
            .build()
        picker.forwardDate(onSelected)
        picker.showNow(childFragmentManager, tag)
    }

    @Suppress("UNCHECKED_CAST")
    private fun restoreDatePicker(tag: String, onSelected: (LocalDate) -> Unit) {
        val picker = childFragmentManager.findFragmentByTag(tag) as? MaterialDatePicker<Long> ?: return
        picker.clearOnPositiveButtonClickListeners()
        picker.forwardDate(onSelected)
    }

    private fun MaterialDatePicker<Long>.forwardDate(onSelected: (LocalDate) -> Unit) {
        addOnPositiveButtonClickListener { millis ->
            onSelected(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
        }
    }

    private companion object {
        const val BASE_DATE = "baseDate"
        const val TRIAL_END = "trialEnd"
    }
}
