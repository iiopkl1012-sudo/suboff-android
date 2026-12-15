package com.suboff.android.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class Subscription(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String,
    val price: Int,
    val billingCycle: String,
    val billingDate: String,
    val isFreeTrial: Boolean = false,
    val trialEndDate: String? = null,
    val status: String = SubscriptionStatus.ACTIVE.name,
    val canceledAt: String? = null
)

enum class BillingCycle { MONTHLY, YEARLY }
enum class SubscriptionStatus { ACTIVE, CANCELED }
enum class SubscriptionCategory { VIDEO, MUSIC, PRODUCTIVITY, CLOUD }
