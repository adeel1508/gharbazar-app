package com.example.data

import android.content.Context
import android.util.Log
import com.example.model.Voucher
import com.example.model.VoucherDiscountType
import com.example.model.normalizeVoucherCode
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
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
   * (without changing anything) when any check fails — the order itself is
   * already placed, so callers log the failure and move on.
   */
  suspend fun incrementUsedCount(code: String, nowMillis: Long): Result<Unit>
}

/**
 * Firebase Firestore data source for GharBazar's `vouchers` collection.
 * Document ID is the UPPERCASE code itself. Uses the single shared
 * [FirebaseClient] instance; never seeds, modifies or deletes documents
 * except through the explicit admin actions and the order-time increment.
 * Reads are public per the Firestore rules (parallel website rules change);
 * writes are admin-only, enforced server-side.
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
    return runCatching {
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
    }.map { }.onFailure { err ->
      Log.w(TAG, "incrementUsedCount $cleanCode failed: ${err.message}")
    }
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
