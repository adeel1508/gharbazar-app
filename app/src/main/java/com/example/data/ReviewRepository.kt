package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.parseIsoOrEpochMillis
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.tasks.await

/**
 * Reads approved customer reviews from the Firestore `reviews` collection.
 *
 * Reviews are optional content: any error returns an empty list so product
 * loading can never break because of reviews. Follows the same defensive
 * parsing style as [FirestoreProductDataSource] and the shared
 * [FirebaseClient] instance.
 *
 * Note: the query uses a single-field equality filter only (`approved == true`)
 * and sorts in memory, so no composite Firestore index is needed.
 */
class ReviewRepository(
  context: Context,
) {
  private val appContext = context.applicationContext

  private val firestore
    get() = FirebaseClient.getFirestore(appContext)

  /** All approved reviews, newest first. Returns an empty list on any error. */
  suspend fun fetchApprovedReviews(): List<Review> {
    val db = firestore ?: return emptyList()
    return runCatching {
      val snapshot =
        db.collection(REVIEWS_COLLECTION)
          .whereEqualTo("approved", true)
          .get()
          .await()
      snapshot.documents
        .mapNotNull { it.toReviewSafely() }
        .sortedByDescending { it.createdAtMillis }
    }.onFailure { err ->
      Log.w(TAG, "fetchApprovedReviews failed: ${err.message}")
    }.getOrElse { emptyList() }
  }

  private fun DocumentSnapshot.toReviewSafely(): Review? {
    return runCatching {
      val productId = safeString("productId")?.takeIf { it.isNotBlank() } ?: return null
      val rating =
        when (val raw = get("rating")) {
          is Number -> raw.toInt()
          is String -> raw.trim().toIntOrNull()
          else -> null
        } ?: return null
      val author = safeString("author")?.takeIf { it.isNotBlank() } ?: "Anonymous"
      val text = safeString("text").orEmpty()
      val approved = (get("approved") as? Boolean) ?: false
      if (!approved) return null
      Review(
        id = id,
        productId = productId,
        author = author,
        rating = rating.coerceIn(1, 5),
        text = text,
        createdAtMillis = resolveCreatedAtMillis(get("createdAt")),
        approved = true,
      )
    }.onFailure { err ->
      Log.w(TAG, "Skipping malformed review document $id: ${err.message}")
    }.getOrNull()
  }

  private fun DocumentSnapshot.safeString(field: String): String? {
    val raw = get(field) ?: return null
    return (raw as? String)?.trim()
  }

  private fun resolveCreatedAtMillis(rawCreatedAt: Any?): Long {
    return when (rawCreatedAt) {
      is Timestamp -> rawCreatedAt.toDate().time
      is Number -> {
        val v = rawCreatedAt.toLong()
        if (v in 1..9_999_999_999L) v * 1000L else v
      }
      is String -> parseIsoOrEpochMillis(rawCreatedAt)
      else -> 0L
    }
  }

  companion object {
    const val REVIEWS_COLLECTION = "reviews"
    private const val TAG = "ReviewRepository"
  }
}
