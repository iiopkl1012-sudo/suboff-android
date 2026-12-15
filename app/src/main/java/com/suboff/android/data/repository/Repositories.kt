package com.suboff.android.data.repository

import android.content.Context
import com.suboff.android.data.local.AppDatabase

class Repositories(context: Context) {
    private val database = AppDatabase.getInstance(context)
    val subscriptions = SubscriptionRepository(database.subscriptionDao())
    val reviews = UsageReviewRepository(database.usageReviewDao())
}
