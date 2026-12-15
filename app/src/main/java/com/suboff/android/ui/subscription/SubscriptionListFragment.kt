package com.suboff.android.ui.subscription

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.suboff.android.R
import com.suboff.android.data.local.SubscriptionStatus
import com.suboff.android.databinding.FragmentSubscriptionListBinding
import com.suboff.android.ui.SubscriptionsViewModel
import com.suboff.android.ui.needsRoomForText
import com.suboff.android.ui.navigateAction
import com.suboff.android.ui.observeWithView
import com.suboff.android.ui.setCopy
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest

class SubscriptionListFragment : Fragment(R.layout.fragment_subscription_list) {
    private var sort = Sort.NEXT_PAYMENT
    private val model: SubscriptionsViewModel by activityViewModels()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentSubscriptionListBinding.bind(view)
        val compact = resources.configuration.needsRoomForText
        if (compact) {
            binding.filterGroup.isVisible = false
            binding.filterButton.isVisible = true
            binding.listControls.orientation = LinearLayout.VERTICAL
            binding.resultCount.updateLayoutParams<LinearLayout.LayoutParams> {
                width = ViewGroup.LayoutParams.MATCH_PARENT
                weight = 0f
            }
            binding.listActions.updateLayoutParams<LinearLayout.LayoutParams> {
                width = ViewGroup.LayoutParams.MATCH_PARENT
            }
            listOf(binding.filterButton, binding.sortButton).forEach { action ->
                action.updateLayoutParams<LinearLayout.LayoutParams> {
                    width = 0
                    weight = 1f
                }
            }
        }
        val adapter = SubscriptionAdapter { id -> navigateAction(R.id.listToDetail, id) }
        adapter.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        binding.subscriptionList.layoutManager = LinearLayoutManager(requireContext())
        binding.subscriptionList.adapter = adapter
        binding.emptyState.setCopy(R.string.list_empty, R.string.list_empty_body)
        sort = Sort.entries.firstOrNull { it.name == savedInstanceState?.getString(SORT_ORDER) } ?: sort
        if (binding.filterGroup.checkedChipId == View.NO_ID) binding.filterGroup.check(R.id.filterAll)
        val filters = listOf(binding.filterAll, binding.filterActive, binding.filterCancelled)
        binding.filterButton.setOnClickListener {
            val selectedIndex = filters.indexOfFirst { it.id == binding.filterGroup.checkedChipId }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.list_filter_title)
                .setSingleChoiceItems(filters.map { it.text }.toTypedArray(), selectedIndex) { dialog, index ->
                    binding.filterGroup.check(filters[index].id)
                    dialog.dismiss()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }

        fun selectedStatus() = when (binding.filterGroup.checkedChipId) {
            R.id.filterActive -> SubscriptionStatus.ACTIVE
            R.id.filterCancelled -> SubscriptionStatus.CANCELED
            else -> null
        }
        val status = MutableStateFlow(selectedStatus())
        var records: List<SubscriptionsViewModel.ScheduledSubscription>? = null
        var resetOnResult = false

        fun render(resetScroll: Boolean = false) {
            val selected = records ?: return
            val sorted = when (sort) {
                Sort.NEXT_PAYMENT -> selected.sortedWith(compareBy(
                    { it.schedule.payment == null },
                    { it.schedule.payment?.date },
                    { it.subscription.id }
                ))
                Sort.PRICE_HIGH -> selected.sortedByDescending { it.subscription.price }
                Sort.PRICE_LOW -> selected.sortedBy { it.subscription.price }
            }
            adapter.submitList(sorted) {
                if (resetScroll) binding.subscriptionList.scrollToPosition(0)
            }
            binding.emptyScroll.isVisible = sorted.isEmpty()
            binding.subscriptionList.isVisible = sorted.isNotEmpty()
            val count = getString(R.string.list_count, sorted.size)
            val filter = filters.firstOrNull { it.id == binding.filterGroup.checkedChipId }?.text ?: getString(R.string.all)
            binding.resultCount.text = if (compact) getString(R.string.list_compact_count, filter, count) else count
            binding.filterButton.contentDescription = getString(R.string.list_filter_accessibility, filter)
            binding.sortButton.setText(if (compact) R.string.list_sort_short else sort.label)
            binding.sortButton.contentDescription = getString(R.string.sort_accessibility, getString(sort.label))
        }

        binding.filterGroup.setOnCheckedStateChangeListener { _, _ ->
            resetOnResult = true
            status.value = selectedStatus()
        }
        binding.sortButton.setOnClickListener {
            val labels = Sort.entries.map { getString(it.label) }.toTypedArray()
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.sort_title)
                .setSingleChoiceItems(labels, sort.ordinal) { dialog, which ->
                    sort = Sort.entries[which]
                    render(resetScroll = true)
                    dialog.dismiss()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
        binding.addSubscription.setOnClickListener { navigateAction(R.id.listToCreate) }
        observeWithView(status.flatMapLatest(model::scheduledByStatus)) { subscriptions ->
            records = subscriptions
            render(resetScroll = resetOnResult)
            resetOnResult = false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(SORT_ORDER, sort.name)
        super.onSaveInstanceState(outState)
    }

    private companion object {
        const val SORT_ORDER = "sortOrder"
    }

    private enum class Sort(val label: Int) {
        NEXT_PAYMENT(R.string.sort_date),
        PRICE_HIGH(R.string.sort_amount),
        PRICE_LOW(R.string.sort_amount_low)
    }
}
