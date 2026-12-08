package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.Voucher
import com.example.model.VoucherDiscountType
import com.example.model.normalizeVoucherCode
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await

sealed interface AdminVouchersLoadState {
  data object Idle : AdminVouchersLoadState

  data object Loading : AdminVouchersLoadState

  data class Loaded(val vouchers: List<Voucher>) : AdminVouchersLoadState

  data class Error(val message: String) : AdminVouchersLoadState
}

interface VoucherDataSource {
  val isConfigured: Boolean

  /** Null when no voucher exists with this (normalized) code. */
  suspend fun fetchVoucher(code: String): Result<Voucher?>

  suspend fun fetchVouchers(): Result<List<Voucher>>

  /** Creates (or overwrites) the voucher document; doc ID = code. */
  suspend fun saveVoucher(voucher: Voucher): Result<Unit>

  suspend fun setVoucherActive(code: String, active: Boolean): Result<Unit>

  suspend fun deleteVoucher(code: String): Result<Unit>

  /**
   * Atomically +1 `usedCount`, re-checking inside the transaction that the
   * voucher is still active, unexpired and under its usage limit. Fails
   * (without changing anything) when any check fails. One bounded retry
   * runs on transient failures only; validation and permission failures
   * are not retried. The order itself is already placed, so callers must
   * SURFACE a persistent failure to the customer (not just log it).
   */
  suspend fun incrementUsedCount(code: String, nowMillis: Long): Result<Unit>
}

/**
 * Firebase Firestore data source for GharBazar's `vouchers` collection.
 * Document ID is the UPPERCASE code itself. Uses the single shared
 * [FirebaseClient] instance; never seeds, modifies or deletes documents
 * except through the explicit admin actions and the order-time increment.
 * Reads are public per the Firestore rules (parallel website rules change);
 * writes are admin-only, enforced server-side — except the order-time
 * `usedCount` +1, which the rules allow as an increment-only update from
 * any customer (exactly +1, nothing else changed, voucher still active,
 * unexpired and under its limit).
 */
class FirestoreVoucherDataSource(
  context: Context,
) : VoucherDataSource {

  private val appContext = context.applicationContext

  private val firestore
    get() = FirebaseClient.getFirestore(appContext)

  override val isConfigured: Boolean
    get() = firestore != null

  override suspend fun fetchVoucher(code: String): Result<Voucher?> {
    val db =
      firestore
        ?: return Result.failure(IllegalStateException("Firebase Firestore is not configured."))
    val cleanCode = normalizeVoucherCode(code)
    if (cleanCode.isEmpty()) {
      return Result.failure(IllegalArgumentException("Missing voucher code."))
    }
    return runCatching {
      val snapshot = db.collection(VOUCHERS_COLLECTION).document(cleanCode).get().await()
      if (!snapshot.exists()) null else snapshot.toVoucherSafely()
    }.onFailure { err ->
      Log.w(TAG, "fetchVoucher $cleanCode failed: ${err.message}")
    }
  }

  override suspend fun fetchVouchers(): Result<List<Voucher>> {
    val db =
      firestore
        ?: return Result.failure(IllegalStateException("Firebase Firestore is not configured."))
    return runCatching {
      val snapshot = db.collection(VOUCHERS_COLLECTION).get().await()
      snapshot.documents
        .mapNotNull { it.toVoucherSafely() }
        .sortedBy { it.code }
    }.onFailure { err ->
      Log.w(TAG, "fetchVouchers failed: ${err.message}")
    }
  }

  override suspend fun saveVoucher(voucher: Voucher): Result<Unit> {
    val db =
      firestore
        ?: return Result.failure(IllegalStateException("Firebase Firestore is not configured."))
    val cleanCode = normalizeVoucherCode(voucher.code)
    if (cleanCode.isEmpty()) {
      return Result.failure(IllegalArgumentException("Missing voucher code."))
    }
    return runCatching {
      db.collection(VOUCHERS_COLLECTION)
        .document(cleanCode)
        .set(voucher.copy(code = cleanCode).toFirestoreMap())
        .await()
    }.map { }
  }

  override suspend fun setVoucherActive(code: String, active: Boolean): Result<Unit> {
    val db =
      firestore
        ?: return Result.failure(IllegalStateException("Firebase Firestore is not configured."))
    val cleanCode = normalizeVoucherCode(code)
    if (cleanCode.isEmpty()) {
      return Result.failure(IllegalArgumentException("Missing voucher code."))
    }
    return runCatching {
      db.collection(VOUCHERS_COLLECTION)
        .document(cleanCode)
        .update("active", active)
        .await()
    }.map { }
  }

  override suspend fun deleteVoucher(code: String): Result<Unit> {
    val db =
      firestore
        ?: return Result.failure(IllegalStateException("Firebase Firestore is not configured."))
    val cleanCode = normalizeVoucherCode(code)
    if (cleanCode.isEmpty()) {
      return Result.failure(IllegalArgumentException("Missing voucher code."))
    }
    return runCatching {
      db.collection(VOUCHERS_COLLECTION).document(cleanCode).delete().await()
    }.map { }
  }

  override suspend fun incrementUsedCount(code: String, nowMillis: Long): Result<Unit> {
    val db =
      firestore
        ?: return Result.failure(IllegalStateException("Firebase Firestore is not configured."))
    val cleanCode = normalizeVoucherCode(code)
    if (cleanCode.isEmpty()) {
      return Result.failure(IllegalArgumentException("Missing voucher code."))
    }
    val firstAttempt = runCatching { runIncrementTransaction(db, cleanCode, nowMillis) }
    if (firstAttempt.isSuccess) return Result.success(Unit)
    val firstError = firstAttempt.exceptionOrNull()
    // Persistent failures are never retried: the transaction's own
    // validation (gone / inactive / expired / maxed out) and a rules
    // permission denial cannot be fixed by trying again.
    if (firstError is IllegalStateException || isPermissionDenied(firstError)) {
      Log.w(TAG, "incrementUsedCount $cleanCode failed: ${firstError?.message}")
      return Result.failure(
        firstError ?: IllegalStateException("Voucher $cleanCode increment failed.")
      )
    }
    // One bounded retry for transient failures (transaction contention,
    // flaky network). The transaction re-validates active/expiry/limit,
    // so a retry can never count the same order twice past the limit.
    delay(INCREMENT_RETRY_DELAY_MS)
    return runCatching { runIncrementTransaction(db, cleanCode, nowMillis) }
      .map { }
      .onFailure { err ->
        Log.w(TAG, "incrementUsedCount $cleanCode retry failed: ${err.message}")
      }
  }

  /**
   * The increment transaction itself: re-reads the voucher inside the
   * transaction and +1s `usedCount` only while it is still active,
   * unexpired and under its usage limit.
   */
  private suspend fun runIncrementTransaction(
    db: FirebaseFirestore,
    cleanCode: String,
    nowMillis: Long,
  ) {
    val ref = db.collection(VOUCHERS_COLLECTION).document(cleanCode)
    db.runTransaction { transaction ->
        val snapshot = transaction.get(ref)
        val voucher =
          snapshot.toVoucherSafely()
            ?: throw IllegalStateException("Voucher $cleanCode no longer exists.")
        if (!voucher.active) {
          throw IllegalStateException("Voucher $cleanCode is not active.")
        }
        val expiresAt = voucher.expiresAtMillis
        if (expiresAt != null && nowMillis > expiresAt) {
          throw IllegalStateException("Voucher $cleanCode has expired.")
        }
        val maxUses = voucher.maxUses
        if (maxUses != null && voucher.usedCount >= maxUses) {
          throw IllegalStateException("Voucher $cleanCode reached its usage limit.")
        }
        transaction.update(ref, "usedCount", voucher.usedCount + 1)
        null
      }
      .await()
  }

  private fun isPermissionDenied(error: Throwable?): Boolean {
    return error is FirebaseFirestoreException &&
      error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
  }

  private fun DocumentSnapshot.toVoucherSafely(): Voucher? {
    return runCatching {
      val code = normalizeVoucherCode(id).ifBlank { return null }
      val discountType = VoucherDiscountType.fromWireValue(safeString("discountType"))
      val discountValue = safeInt("discountValue") ?: 0
      val minOrderRs = safeInt("minOrderRs") ?: 0
      val expiresAtMillis =
        when (val raw = get("expiresAt")) {
          is Timestamp -> raw.toDate().time
          is Number -> raw.toLong()
          is String -> raw.trim().toLongOrNull()
          else -> null
        }
      val maxUses = safeInt("maxUses")
      val usedCount = safeInt("usedCount") ?: 0
      val active = (get("active") as? Boolean) ?: true
      val createdAtMillis =
        when (val raw = get("createdAt")) {
          is Timestamp -> raw.toDate().time
          is Number -> raw.toLong()
          is String -> raw.trim().toLongOrNull() ?: 0L
          else -> 0L
        }
      Voucher(
        code = code,
        discountType = discountType,
        discountValue = discountValue,
        minOrderRs = minOrderRs,
        expiresAtMillis = expiresAtMillis,
        maxUses = maxUses,
        usedCount = usedCount,
        active = active,
        createdAtMillis = createdAtMillis,
      )
    }.onFailure { err ->
      Log.w(TAG, "Skipping malformed voucher document $id: ${err.message}")
    }.getOrNull()
  }

  private fun DocumentSnapshot.safeString(field: String): String? {
    val raw = get(field) ?: return null
    return when (raw) {
      is String -> raw.trim()
      is Number -> raw.toString()
      else -> null
    }
  }

  private fun DocumentSnapshot.safeInt(field: String): Int? {
    return when (val raw = get(field)) {
      is Number -> raw.toInt()
      is String -> raw.trim().toIntOrNull()
      else -> null
    }
  }

  companion object {
    const val VOUCHERS_COLLECTION = "vouchers"
    private const val TAG = "FirestoreVoucherSource"
    /** Single bounded retry delay for a transient increment failure. */
    private const val INCREMENT_RETRY_DELAY_MS = 600L

    fun Voucher.toFirestoreMap(): Map<String, Any> {
      val map =
        mutableMapOf<String, Any>(
          "discountType" to discountType.wireValue,
          "discountValue" to discountValue,
          "minOrderRs" to minOrderRs,
          "usedCount" to usedCount,
          "active" to active,
          "createdAt" to Timestamp(java.util.Date(createdAtMillis)),
        )
      expiresAtMillis?.let { map["expiresAt"] = Timestamp(java.util.Date(it)) }
      maxUses?.let { map["maxUses"] = it }
      return map
    }
  }
}
