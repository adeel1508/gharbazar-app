package com.example.model

import androidx.annotation.DrawableRes
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

object ProductCategories {
  const val ALL = "All"
  const val BLANKETS = "Blankets"
  const val MENS_SUITS = "Men's Suits"

  fun normalize(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return BLANKETS
    return when (trimmed.uppercase(Locale.ROOT)) {
      "ALL" -> ALL
      "BLANKETS", "BLANKET" -> BLANKETS
      "MENS_SUITS", "MEN'S SUITS", "MENS SUITS", "MEN SUITS" -> MENS_SUITS
      else -> trimmed
    }
  }
}

enum class SortOption(val label: String) {
  FEATURED("Featured"),
  PRICE_LOW_HIGH("Price: Low to High"),
  PRICE_HIGH_LOW("Price: High to Low"),
}

data class ProductSpec(
  val label: String,
  val value: String,
)

data class ProductPhotoOption(
  val key: String,
  val label: String,
  @DrawableRes val imageRes: Int,
)

fun isValidRemoteImageUrl(url: String?): Boolean {
  val trimmed = url?.trim().orEmpty()
  return trimmed.startsWith("https://", ignoreCase = true) ||
    trimmed.startsWith("http://", ignoreCase = true)
}

/**
 * Gallery parsing priority:
 * 1. Valid remote URLs in `imageUris` (first entry is cover photo)
 * 2. Fallback to single remote `imageUri`
 * 3. Empty list -> UI displays local placeholder drawable
 *
 * Phone-local `content://` or `file://` URIs are strictly excluded.
 */
fun resolveGalleryImageUrls(
  imageUris: List<String>?,
  imageUri: String?,
): List<String> {
  val fromList =
    imageUris
      .orEmpty()
      .map { it.trim() }
      .filter { isValidRemoteImageUrl(it) }
      .distinct()
  if (fromList.isNotEmpty()) {
    return fromList
  }
  val single = imageUri?.trim().orEmpty()
  if (isValidRemoteImageUrl(single)) {
    return listOf(single)
  }
  return emptyList()
}

/**
 * Strips any phone-local URI (`content://`, `file://`, etc.) so only valid http/https URLs
 * can ever be persisted to Firestore.
 */
fun sanitizeProductForCloudSave(product: Product): Product {
  val cleanUris = resolveGalleryImageUrls(product.imageUris, product.imageUri)
  return product.copy(
    category = ProductCategories.normalize(product.category),
    imageUris = cleanUris,
    imageUri = cleanUris.firstOrNull(),
  )
}

/** Store-wide default discount shown when a product has no own `discountPct`. */
const val DEFAULT_DISCOUNT_PCT = 25

/**
 * Discount % computed from a sale price and a real original price, e.g.
 * sale 2000 / original 4000 -> 50. Returns 0 when there is no real
 * discount (sale <= 0 or original <= sale). Clamped to 0–90, like the
 * legacy `discountPct` range.
 */
fun discountPctFromPrices(salePkr: Int, originalPkr: Int): Int {
  if (salePkr <= 0 || originalPkr <= salePkr) return 0
  return Math.round((1.0 - salePkr.toDouble() / originalPkr.toDouble()) * 100.0)
    .toInt()
    .coerceIn(0, 90)
}

data class Product(
  val id: String,
  val name: String,
  val pricePkr: Int,
  val category: String,
  val fabric: String,
  val size: String,
  val shortSpec: String,
  val specs: List<ProductSpec>,
  val description: String,
  val imageKey: String,
  @DrawableRes val imageRes: Int,
  val imageUri: String? = null,
  val imageUris: List<String> = emptyList(),
  val inStock: Boolean = true,
  val stockQuantity: Int = 20,
  /**
   * Display-only discount percentage (Firestore `discountPct`, 0–90).
   * Null means "no per-product discount set" — the store-wide default of 25%
   * applies. The sale price (`pricePkr`) never changes; only the
   * struck-through original price and the "% OFF" badge are derived from it.
   */
  val discountPct: Int? = null,
  /**
   * The real original price (Firestore `originalPricePkr`), entered by the
   * admin next to the discounted sale price. Null means "no original price
   * set" — the display then falls back to `discountPct` (or the 25% store
   * default) and derives the struck-through price from it. The sale price
   * (`pricePkr`) never changes.
   */
  val originalPricePkr: Int? = null,
  /**
   * Last-update time in epoch millis (Firestore `updatedAt`, or the
   * `prod_<millis>` document id when `updatedAt` is absent). 0 when unknown.
   * Used to rank the daily hero banner's newest products.
   */
  val updatedAtMillis: Long = 0L,
) {
  val isAvailable: Boolean
    get() = inStock && stockQuantity > 0

  /**
   * Effective discount: when a real original price is stored and it is
   * higher than the sale price, the % is computed from the two prices;
   * otherwise the product's own `discountPct`, or the 25% default.
   */
  val effectiveDiscountPct: Int
    get() =
      if (originalPricePkr != null && originalPricePkr > pricePkr) {
        discountPctFromPrices(pricePkr, originalPricePkr)
      } else {
        discountPct?.coerceIn(0, 90) ?: DEFAULT_DISCOUNT_PCT
      }

  /** Badge text, e.g. "25% OFF" / "50% OFF". Hidden by callers when 0%. */
  val discountLabel: String
    get() = "$effectiveDiscountPct% OFF"

  /**
   * Display-only original price: the stored original when present and
   * higher than the sale price, otherwise the sale price shown as
   * [effectiveDiscountPct]% OFF, i.e. price / (1 - pct/100). Firestore
   * `pricePkr` is never changed — cart and checkout totals still use it.
   * With the default 25% this is price / 0.75, exactly as before.
   */
  val displayOriginalPricePkr: Int
    get() =
      if (effectiveDiscountPct <= 0) {
        pricePkr
      } else if (originalPricePkr != null && originalPricePkr > pricePkr) {
        originalPricePkr
      } else {
        Math.round(pricePkr / (1.0 - effectiveDiscountPct / 100.0)).toInt()
      }

  val galleryImageUrls: List<String>
    get() = resolveGalleryImageUrls(imageUris, imageUri)

  val coverImageUrl: String?
    get() = galleryImageUrls.firstOrNull()
}

data class CartItem(
  val product: Product,
  val quantity: Int,
) {
  val lineTotalPkr: Int
    get() = product.pricePkr * quantity
}

data class CheckoutFormState(
  val customerName: String = "",
  val phoneNumber: String = "",
  val deliveryAddress: String = "",
  val city: String = "",
  val nameError: String? = null,
  val phoneError: String? = null,
  val addressError: String? = null,
  val cityError: String? = null,
)

enum class OrderStatus(val wireValue: String, val label: String) {
  PLACED("placed", "Placed"),
  CONFIRMED("confirmed", "Confirmed"),
  SHIPPED("shipped", "Shipped"),
  DELIVERED("delivered", "Delivered");

  companion object {
    fun fromWireValue(value: String?): OrderStatus {
      return entries.firstOrNull {
        it.wireValue.equals(value?.trim(), ignoreCase = true) ||
          it.name.equals(value?.trim(), ignoreCase = true)
      } ?: PLACED
    }
  }
}

data class ConfirmedOrder(
  val orderNumber: String,
  val customerName: String,
  val phoneNumber: String,
  val deliveryAddress: String,
  val city: String,
  val items: List<CartItem>,
  val totalPkr: Int,
  val timestampIso: String = currentIsoTimestamp(),
  val timestampMillis: Long = System.currentTimeMillis(),
  val status: OrderStatus = OrderStatus.PLACED,
  val documentId: String = orderNumber,
  /**
   * Firebase uid of the signed-in customer who placed the order.
   * Null for guest orders — guest orders are never linked to an account.
   */
  val userId: String? = null,
  /**
   * Voucher code applied at checkout (UPPERCASE, e.g. `WELCOME10`).
   * Null when no voucher was used.
   */
  val voucherCode: String? = null,
  /** Rupees saved by the voucher (0 when none was used). */
  val discountRs: Int = 0,
  /**
   * Product subtotal BEFORE the voucher discount. Written to Firestore
   * only when a voucher was used (discountRs > 0); 0 means "not recorded"
   * (orders placed before this field existed, or voucher-less orders).
   */
  val subtotalPkr: Int = 0,
) {
  /**
   * Subtotal to display: the recorded one when present, otherwise derived
   * (total + discount) so older voucher orders still show the breakdown.
   */
  val effectiveSubtotalPkr: Int
    get() = if (subtotalPkr > 0) subtotalPkr else totalPkr + discountRs
}

fun currentIsoTimestamp(): String = Instant.now().toString()

fun parseIsoOrEpochMillis(rawString: String?): Long {
  val trimmed = rawString?.trim().orEmpty()
  if (trimmed.isEmpty()) return 0L

  trimmed.toLongOrNull()?.let { numeric ->
    return if (numeric in 1..9_999_999_999L) numeric * 1000L else numeric
  }

  runCatching { return Instant.parse(trimmed).toEpochMilli() }
  runCatching { return OffsetDateTime.parse(trimmed).toInstant().toEpochMilli() }

  val fallbackPatterns =
    listOf(
      "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
      "yyyy-MM-dd'T'HH:mm:ss'Z'",
      "yyyy-MM-dd HH:mm:ss",
      "yyyy-MM-dd",
    )
  for (pattern in fallbackPatterns) {
    runCatching {
      val sdf = SimpleDateFormat(pattern, Locale.US)
      val date = sdf.parse(trimmed)
      if (date != null) return date.time
    }
  }
  return 0L
}

fun formatOrderTimeForDisplay(timestampIso: String?, timestampMillis: Long): String {
  if (timestampMillis > 0L) {
    return runCatching {
      val formatter =
        DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.getDefault())
          .withZone(ZoneId.systemDefault())
      formatter.format(Instant.ofEpochMilli(timestampMillis))
    }.getOrElse {
      SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(timestampMillis))
    }
  }
  val cleaned = timestampIso?.trim().orEmpty()
  return cleaned.ifEmpty { "Time unavailable" }
}

fun formatPkr(amount: Int): String {
  val formatter = NumberFormat.getIntegerInstance(Locale.US)
  return "Rs ${formatter.format(amount)}"
}

/**
 * Picks up to [count] recommended products for a product-detail screen:
 * same-category products first (categories compared normalized), then other
 * categories to fill up. The current product is never included. Only
 * products from the live list passed in are ever returned — no fallback
 * catalogue, so deleted products never appear.
 */
fun selectRecommendedProducts(
  products: List<Product>,
  current: Product,
  count: Int = 8,
): List<Product> {
  if (count <= 0) return emptyList()
  val others = products.filter { it.id != current.id }
  val currentCategory = ProductCategories.normalize(current.category)
  val sameCategory =
    others.filter { ProductCategories.normalize(it.category) == currentCategory }
  val otherCategory =
    others.filter { ProductCategories.normalize(it.category) != currentCategory }
  return (sameCategory + otherCategory).take(count)
}
