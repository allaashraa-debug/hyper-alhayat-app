package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class OrderRating(
    val orderId: String = "",
    val stars: Int = 5,
    val comment: String = "",
    val customerName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class OrderRatingsSummary(
    val totalCount: Int = 0,
    val averageStars: Double = 0.0
) {
    companion object {
        fun fromRatings(ratings: Collection<OrderRating>): OrderRatingsSummary {
            if (ratings.isEmpty()) return OrderRatingsSummary()
            val valid = ratings.filter { it.stars in 1..5 }
            if (valid.isEmpty()) return OrderRatingsSummary()
            return OrderRatingsSummary(
                totalCount = valid.size,
                averageStars = valid.sumOf { it.stars }.toDouble() / valid.size
            )
        }
    }
}
