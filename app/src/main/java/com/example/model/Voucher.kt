package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Voucher codes (Firestore collection `vouchers`, document ID = the code
 * itself, UPPERCASE, e.g. `WELCOME10`). Admin creates/manages them from the
 * Seller / Admin panel; customers apply one code per order at checkout.
 *
 * Discount applies ONLY to the product subtotal — delivery is already free,
 * so there is nothing else to discount. The discount never exceeds the
 * subtotal and the payable total never goes below Rs 1 (the Firestore guest
 * order rule requires totalPkr int >= 1).
 */
enum class VoucherDiscountType(val wireValue: String, val label: String) {
  PERCENT("percent", "Percent %"),
  FIXED("fixed", "Fixed Rs");

  companion object {
    fun fromWireValue(value: String?): VoucherDiscountType {
      return entries.firstOrNull {
        it.wireValue.equals(value?.trim(), ignoreCase = true)
      } ?: PERCENT
    }
  }
}

data class Voucher(
  val code: String,
  val discountType: VoucherDiscountType = VoucherDiscountType.PERCENT,
  /** Percent (1–100) when type is PERCENT, flat Rs when FIXED. */
  val discountValue: Int = 0,
  /** Minimum order subtotal (Rs) for the code to apply. 0 = no minimum. */
  val minOrderRs: Int = 0,
  /** Epoch millis after which the code stops working. Null = never expires. */
  val expiresAtMillis: Long? = null,
  /** Max total redemptions. Null = unlimited. */
  val maxUses: Int? = null,
  /** Redemptions so far. Starts at 0, +1 per placed order (transaction). */
  val usedCount: Int = 0,
  val active: Boolean = true,
  val createdAtMillis: Long = 0L,
) {
  val discountLabel: String
    get() =
      when (discountType) {
        VoucherDiscountType.PERCENT -> "$discountValue% OFF"
        VoucherDiscountType.FIXED -> "${formatPkr(discountValue)} OFF"
      }

  val usesLabel: String
    get() = if (maxUses == null) "$usedCount / unlimited" else "$usedCount / $maxUses"

  val expiryLabel: String
    get() = formatVoucherExpiry(expiresAtMillis)
}

/** Codes are stored and looked up UPPERCASE with no whitespace. */
fun normalizeVoucherCode(raw: String?): String {
  return raw
    ?.trim()
    ?.uppercase(Locale.ROOT)
    ?.filter { !it.isWhitespace() }
    .orEmpty()
}

/**
 * Discount for a subtotal: percent -> round(subtotal * pct / 100),
 * fixed -> min(value, subtotal). Never more than the subtotal, never below 0.
 */
fun calculateVoucherDiscount(subtotalPkr: Int, voucher: Voucher): Int {
  if (subtotalPkr <= 0) return 0
  val raw =
    when (voucher.discountType) {
      VoucherDiscountType.PERCENT ->
        Math.round(subtotalPkr * voucher.discountValue.coerceIn(0, 100) / 100.0).toInt()
      VoucherDiscountType.FIXED -> voucher.discountValue.coerceAtLeast(0)
    }
  return raw.coerceIn(0, subtotalPkr)
}

sealed interface VoucherCheckResult {
  data class Valid(val discountRs: Int) : VoucherCheckResult

  data class Invalid(val message: String) : VoucherCheckResult
}

/**
 * Checkout validation, in the order a customer should hear about problems:
 * inactive, expired, below minimum order, usage limit reached, no discount.
 * A bad code never blocks the order — the caller shows [Invalid.message]
 * and lets the customer order at full price or try another code.
 */
fun validateVoucher(
  voucher: Voucher,
  subtotalPkr: Int,
  nowMillis: Long = System.currentTimeMillis(),
): VoucherCheckResult {
  if (!voucher.active) {
    return VoucherCheckResult.Invalid("This voucher is not active.")
  }
  val expiresAt = voucher.expiresAtMillis
  if (expiresAt != null && nowMillis > expiresAt) {
    return VoucherCheckResult.Invalid("This voucher has expired.")
  }
  if (subtotalPkr < voucher.minOrderRs) {
    return VoucherCheckResult.Invalid(
      "Minimum order for this voucher is ${formatPkr(voucher.minOrderRs)}."
    )
  }
  val maxUses = voucher.maxUses
  if (maxUses != null && voucher.usedCount >= maxUses) {
    return VoucherCheckResult.Invalid("This voucher has reached its usage limit.")
  }
  val discount = calculateVoucherDiscount(subtotalPkr, voucher)
  if (discount <= 0) {
    return VoucherCheckResult.Invalid("This voucher gives no discount on this order.")
  }
  return VoucherCheckResult.Valid(discount)
}

fun formatVoucherExpiry(expiresAtMillis: Long?): String {
  if (expiresAtMillis == null) return "No expiry"
  return runCatching {
    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(java.util.Date(expiresAtMillis))
  }.getOrElse { "No expiry" }
}

/**
 * Parses the admin form's optional expiry date ("YYYY-MM-DD") to end-of-day
 * epoch millis, so the code stays usable through that whole date. Returns
 * null for a blank field (no expiry) or an unparseable date.
 */
fun parseVoucherExpiryDate(text: String): Long? {
  val trimmed = text.trim()
  if (trimmed.isEmpty()) return null
  val parsed =
    runCatching {
      val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
      sdf.isLenient = false
      sdf.parse(trimmed)
    }.getOrNull() ?: return null
  val calendar = Calendar.getInstance()
  calendar.time = parsed
  calendar.set(Calendar.HOUR_OF_DAY, 23)
  calendar.set(Calendar.MINUTE, 59)
  calendar.set(Calendar.SECOND, 59)
  calendar.set(Calendar.MILLISECOND, 999)
  return calendar.timeInMillis
}
