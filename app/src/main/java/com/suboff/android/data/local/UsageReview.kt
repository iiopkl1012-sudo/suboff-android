package com.suboff.android.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    foreignKeys = [ForeignKey(
        entity = Subscription::class,
        parentColumns = ["id"],
        childColumns = ["subscriptionId"],
        onDelete = ForeignKey.RESTRICT
    )],
    indices = [Index(value = ["subscriptionId"])]
)
data class UsageReview(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subscriptionId: Long,
    val usageFrequency: String,
    val reviewDate: String
)

enum class UsageFrequency { OFTEN, SOMETIMES, RARELY, NEVER }
