package com.suboff.android.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.snackbar.Snackbar
import com.suboff.android.R
import com.suboff.android.data.local.BillingCycle
import com.suboff.android.data.local.Subscription
import com.suboff.android.data.local.SubscriptionCategory
import com.suboff.android.data.local.SubscriptionStatus
import com.suboff.android.data.local.UsageFrequency
import com.suboff.android.databinding.ItemSummaryBinding
import com.suboff.android.databinding.ViewEmptyStateBinding
import com.suboff.android.domain.BillingDateCalculator
import com.suboff.android.domain.ExpenseCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormat = DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.KOREA)

internal fun LocalDate.displayDate(): String = format(dateFormat)
internal fun String.displayStoredDate(): String = BillingDateCalculator.parseDate(this)?.displayDate() ?: "—"
internal val Subscription.active: Boolean get() = status == SubscriptionStatus.ACTIVE.name

@StringRes
internal fun SubscriptionCategory.label(): Int = when (this) {
    SubscriptionCategory.VIDEO -> R.string.video
    SubscriptionCategory.MUSIC -> R.string.music
    SubscriptionCategory.PRODUCTIVITY -> R.string.productivity
    SubscriptionCategory.CLOUD -> R.string.cloud
}

private fun SubscriptionCategory.icon(): Int = when (this) {
    SubscriptionCategory.VIDEO -> R.drawable.ic_video
    SubscriptionCategory.MUSIC -> R.drawable.ic_music
    SubscriptionCategory.PRODUCTIVITY -> R.drawable.ic_productivity
    SubscriptionCategory.CLOUD -> R.drawable.ic_cloud
}

internal fun Subscription.categoryLabel(): Int =
    SubscriptionCategory.entries.firstOrNull { it.name == category }?.label() ?: R.string.other_category
internal fun Subscription.categoryIcon(): Int =
    SubscriptionCategory.entries.firstOrNull { it.name == category }?.icon() ?: R.drawable.ic_list

@StringRes
internal fun UsageFrequency.label(): Int = when (this) {
    UsageFrequency.OFTEN -> R.string.often
    UsageFrequency.SOMETIMES -> R.string.sometimes
    UsageFrequency.RARELY -> R.string.rarely
    UsageFrequency.NEVER -> R.string.never
}

internal fun Context.won(amount: Int): String = won(amount.toLong())

internal fun Context.won(amount: Long): String =
    getString(R.string.won, NumberFormat.getIntegerInstance(Locale.KOREA).format(amount))

internal fun Context.monthlyWon(annual: Long): String = won(ExpenseCalculator.monthlyDisplay(annual))

internal fun Context.priceCycle(subscription: Subscription): String {
    val cycle = when (subscription.billingCycle) {
        BillingCycle.YEARLY.name -> R.string.yearly_cycle
        BillingCycle.MONTHLY.name -> R.string.monthly_cycle
        else -> R.string.unknown_billing_cycle
    }
    return getString(R.string.amount_cycle, won(subscription.price), getString(cycle))
}

internal fun TextView.bindStatus(subscription: Subscription) {
    setText(if (subscription.active) R.string.active else R.string.cancelled)
    setBackgroundResource(if (subscription.active) R.drawable.bg_active else R.drawable.bg_cancelled)
    setTextColor(context.getColor(if (subscription.active) R.color.success_ink else R.color.text_secondary))
}

internal fun Fragment.addSummaryRow(
    parent: ViewGroup,
    subscription: Subscription,
    subtitle: String,
    icon: Int = subscription.categoryIcon(),
    label: ScheduleLabel? = null,
    onClick: () -> Unit
) {
    val item = ItemSummaryBinding.inflate(LayoutInflater.from(requireContext()), parent, false)
    item.summaryTitle.text = subscription.name
    item.summarySubtitle.text = subtitle
    item.summaryIcon.setImageResource(icon)
    item.summaryBadge.bindScheduleLabel(label)
    item.root.setOnClickListener { onClick() }
    parent.addView(item.root)
}

internal fun ViewEmptyStateBinding.setCopy(@StringRes title: Int, @StringRes body: Int) {
    emptyTitle.setText(title)
    emptyBody.setText(body)
}

internal fun <T> Fragment.observeWithView(flow: Flow<T>, render: suspend (T) -> Unit) {
    val owner = viewLifecycleOwner
    owner.lifecycleScope.launch {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            flow.catch { error ->
                if (error !is Exception) throw error
                Snackbar.make(requireView(), R.string.database_read_error, Snackbar.LENGTH_LONG).show()
            }.collect { render(it) }
        }
    }
}
