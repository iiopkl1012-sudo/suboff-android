package com.suboff.android.ui.subscription

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.suboff.android.R
import com.suboff.android.databinding.ItemSubscriptionBinding
import com.suboff.android.ui.bindStatus
import com.suboff.android.ui.bindScheduleLabel
import com.suboff.android.ui.active
import com.suboff.android.ui.categoryIcon
import com.suboff.android.ui.categoryLabel
import com.suboff.android.ui.paymentLabel
import com.suboff.android.ui.paymentLine
import com.suboff.android.ui.priceCycle
import com.suboff.android.ui.reviewLabel
import com.suboff.android.ui.trialLabel
import com.suboff.android.ui.SubscriptionsViewModel.ScheduledSubscription

internal class SubscriptionAdapter(private val onClick: (Long) -> Unit) :
    ListAdapter<ScheduledSubscription, SubscriptionAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ItemSubscriptionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class Holder(private val binding: ItemSubscriptionBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(entry: ScheduledSubscription) = with(binding) {
            val item = entry.subscription
            val context = root.context
            categoryIcon.setImageResource(item.categoryIcon())
            serviceName.text = item.name
            categoryName.setText(item.categoryLabel())
            priceCycle.text = context.priceCycle(item)
            val payment = entry.schedule.payment
            nextPayment.isVisible = item.active
            nextPayment.text = payment?.let(context::paymentLine) ?: context.getString(R.string.payment_date_unknown)
            statusBadge.bindStatus(item)
            trialBadge.bindScheduleLabel(entry.schedule.trial?.let(context::trialLabel))
            paymentBadge.bindScheduleLabel(payment?.let(context::paymentLabel))
            reviewBadge.bindScheduleLabel(context.reviewLabel(entry.assessment))
            root.setOnClickListener { onClick(item.id) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<ScheduledSubscription>() {
        override fun areItemsTheSame(oldItem: ScheduledSubscription, newItem: ScheduledSubscription): Boolean =
            oldItem.subscription.id == newItem.subscription.id

        override fun areContentsTheSame(oldItem: ScheduledSubscription, newItem: ScheduledSubscription): Boolean =
            oldItem == newItem
    }
}
