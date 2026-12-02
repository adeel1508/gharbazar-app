package com.example.data

/**
 * A customer review for one product, from the Firestore `reviews` collection.
 *
 * Only approved reviews (`approved == true`) are ever shown to customers.
 * Reviews are seeded/admin-added — customers never write them from the app.
 */
data class Review(
  val id: String,
  val productId: String,
  val author: String,
  val rating: Int,
  val text: String,
  val createdAtMillis: Long,
  val approved: Boolean,
)

/** Average rating + count for one product, computed from its approved reviews. */
data class ReviewSummary(
  val averageRating: Float,
  val reviewCount: Int,
)
