package com.example.model

import java.time.LocalDate
import java.time.ZoneOffset

/** How many products the home hero banner shows each day. */
const val DAILY_HERO_COUNT = 5

/**
 * How many top-ranked products form the daily rotation pool. The banner shows
 * a [DAILY_HERO_COUNT]-product window sliding through this pool, so the set
 * changes every day while always coming from the newest / highest-discount
 * products.
 */
const val DAILY_HERO_POOL_SIZE = 10

/** Current day as days-since-epoch in UTC — the deterministic daily seed. */
fun todayEpochDayUtc(): Long = LocalDate.now(ZoneOffset.UTC).toEpochDay()

/**
 * Picks the day's hero-banner products from the live catalogue.
 *
 * Deterministic and server-free: every user sees the same set on the same
 * calendar day (UTC), and a different set the next day — no manual work and
 * no Worker changes.
 *
 * Ranking prefers the highest discount first, then the newest product
 * (`updatedAtMillis` desc). The top [DAILY_HERO_POOL_SIZE] products form the
 * pool; the day's window starts at `epochDay % poolSize` and wraps around,
 * so the set rotates daily instead of repeating.
 *
 * Out-of-stock products are skipped when any in-stock product exists.
 */
fun selectDailyHeroProducts(
  products: List<Product>,
  epochDay: Long = todayEpochDayUtc(),
  count: Int = DAILY_HERO_COUNT,
): List<Product> {
  if (products.isEmpty() || count <= 0) return emptyList()
  val inStock = products.filter { it.isAvailable }
  val candidates = if (inStock.isNotEmpty()) inStock else products
  val ranked =
    candidates.sortedWith(
      compareByDescending<Product> { it.effectiveDiscountPct }
        .thenByDescending { it.updatedAtMillis }
        .thenBy { it.id },
    )
  val pool = ranked.take(DAILY_HERO_POOL_SIZE)
  if (pool.size <= count) return pool
  val start = ((epochDay % pool.size) + pool.size).toInt() % pool.size
  return (0 until count).map { pool[(start + it) % pool.size] }
}
