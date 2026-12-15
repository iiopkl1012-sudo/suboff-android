package com.suboff.android.ui.analysis

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.suboff.android.R
import com.suboff.android.data.local.SubscriptionCategory
import com.suboff.android.databinding.FragmentExpenseAnalysisBinding
import com.suboff.android.databinding.ItemExpenseCategoryBinding
import com.suboff.android.domain.ExpenseCalculator
import com.suboff.android.ui.SubscriptionsViewModel
import com.suboff.android.ui.addSummaryRow
import com.suboff.android.ui.categoryLabel
import com.suboff.android.ui.displayDate
import com.suboff.android.ui.label
import com.suboff.android.ui.monthlyWon
import com.suboff.android.ui.needsRoomForText
import com.suboff.android.ui.navigateAction
import com.suboff.android.ui.observeWithView
import com.suboff.android.ui.priceCycle
import com.suboff.android.ui.reviewLabel
import com.suboff.android.ui.reviewResult
import com.suboff.android.ui.setCopy
import com.suboff.android.ui.won

class ExpenseAnalysisFragment : Fragment(R.layout.fragment_expense_analysis) {
    private val model: SubscriptionsViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentExpenseAnalysisBinding.bind(view)
        if (resources.configuration.needsRoomForText) {
            binding.monthlyTotal.setTextAppearance(R.style.Text_SubOff_Amount_Compact)
        }
        binding.emptyState.setCopy(R.string.analysis_empty, R.string.analysis_empty_body)
        binding.reviewEmpty.setCopy(R.string.no_low_usage, R.string.low_usage_empty_body)
        observeWithView(model.overview) { render(binding, it.expenses) }
    }

    private fun render(binding: FragmentExpenseAnalysisBinding, result: ExpenseCalculator.Result) {
        val context = requireContext()
        binding.emptyState.root.isVisible = result.registeredCount == 0
        binding.analysisContent.isVisible = result.registeredCount > 0
        binding.monthlyTotal.text = context.monthlyWon(result.paidAnnual)
        binding.annualTotal.text = context.won(result.paidAnnual)
        binding.activeCount.text = buildString {
            append(getString(R.string.expense_counts, result.registeredCount, result.activeCount, result.paidCount, result.canceledCount))
            if (result.excludedPriceCount > 0) {
                appendLine()
                append(getString(R.string.expense_unknown_price, result.excludedPriceCount))
            }
        }
        renderCategories(binding, result)
        renderTrials(binding, result)
        binding.monthlySavings.text = context.monthlyWon(result.savingsAnnual)
        binding.annualSavings.text = context.won(result.savingsAnnual)
        binding.savingsDetails.text = getString(
            R.string.expense_savings_details, result.lowPaid.size, context.share(result.savingsAnnual, result.paidAnnual),
            context.monthlyWon(result.remainingAnnual), context.won(result.remainingAnnual)
        )
        binding.reviewEmpty.root.isVisible = result.lowPaid.isEmpty()
        binding.reviewList.removeAllViews()
        result.lowPaid.forEach { (entry, annual) ->
            val row = entry.subscription
            val summary = listOf(
                getString(row.categoryLabel()), context.priceCycle(row), context.reviewResult(entry.latestReview),
                getString(R.string.expense_savings_row, context.monthlyWon(annual), context.won(annual))
            ).joinToString("\n")
            addSummaryRow(binding.reviewList, row, summary, label = context.reviewLabel(entry.assessment)) {
                navigateAction(R.id.analysisToDetail, row.id)
            }
        }
    }

    private fun renderCategories(binding: FragmentExpenseAnalysisBinding, result: ExpenseCalculator.Result) {
        val context = requireContext()
        binding.categoryChart.removeAllViews()
        binding.categoryLegend.removeAllViews()
        binding.categoryChart.isVisible = result.categories.isNotEmpty()
        binding.categoryEmpty.isVisible = result.categories.isEmpty()
        result.categories.forEach { row ->
            val color = context.getColor(when (row.category) {
                SubscriptionCategory.VIDEO -> R.color.primary_ink
                SubscriptionCategory.MUSIC -> R.color.chart_music
                SubscriptionCategory.PRODUCTIVITY -> R.color.success_ink
                SubscriptionCategory.CLOUD -> R.color.chart_cloud
                null -> R.color.text_secondary
            })
            if (row.annual > 0) {
                binding.categoryChart.addView(View(context).apply { setBackgroundColor(color) },
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, row.annual.toFloat()))
            }
            val item = ItemExpenseCategoryBinding.inflate(layoutInflater, binding.categoryLegend, false)
            item.categorySwatch.setBackgroundColor(color)
            item.categoryText.text = getString(
                R.string.expense_category_line, getString(row.category?.label() ?: R.string.other_category), row.count,
                context.share(row.annual, result.paidAnnual), context.monthlyWon(row.annual), context.won(row.annual)
            )
            binding.categoryLegend.addView(item.root)
        }
    }

    private fun renderTrials(binding: FragmentExpenseAnalysisBinding, result: ExpenseCalculator.Result) {
        val context = requireContext()
        binding.trialCostsCard.isVisible = result.ongoingTrials.isNotEmpty() || result.unconfirmedTrials.isNotEmpty()
        binding.trialCosts.text = buildList {
            if (result.ongoingTrials.isNotEmpty()) add(getString(
                R.string.expense_trial_ongoing, result.ongoingTrials.size,
                context.monthlyWon(result.trialAnnual), context.won(result.trialAnnual)
            ))
            if (result.unconfirmedTrials.isNotEmpty()) add(getString(
                R.string.expense_trial_unconfirmed, result.unconfirmedTrials.size,
                context.monthlyWon(result.unconfirmedAnnual), context.won(result.unconfirmedAnnual)
            ))
            if (result.lowTrials.isNotEmpty()) add(getString(
                R.string.expense_trial_low, result.lowTrials.size,
                context.monthlyWon(result.avoidableTrialAnnual), context.won(result.avoidableTrialAnnual)
            ))
            add(getString(R.string.expense_trial_policy))
        }.joinToString("\n")
        binding.trialSavingsList.removeAllViews()
        (result.lowTrials + result.unconfirmedTrials).forEach { entry ->
            val row = entry.subscription
            val date = entry.trial?.date?.displayDate() ?: getString(R.string.not_available)
            val price = ExpenseCalculator.annualCost(row)?.let { context.priceCycle(row) } ?: getString(R.string.not_available)
            val summary = getString(R.string.expense_trial_row, date, price)
            addSummaryRow(binding.trialSavingsList, row, summary) {
                navigateAction(R.id.analysisToDetail, row.id)
            }
        }
    }

    private fun Context.share(part: Long, total: Long): String =
        getString(R.string.expense_percent, ExpenseCalculator.percent(part, total).stripTrailingZeros().toPlainString())
}

