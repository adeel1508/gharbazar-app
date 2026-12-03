package com.example

import com.example.model.DEFAULT_DISCOUNT_PCT
import com.example.model.Product
import com.example.model.selectDailyHeroProducts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the per-product discount (display-only) and the
 * daily auto-rotating hero banner. No Android framework needed.
 */
class ProductDiscountAndHeroTest {

  private fun testProduct(
    id: String,
    pricePkr: Int = 2000,
    discountPct: Int? = null,
    updatedAtMillis: Long = 0L,
    inStock: Boolean = true,
  ): Product =
    Product(
      id = id,
      name = "Test $id",
      pricePkr = pricePkr,
      category = "Blankets",
      fabric = "Fleece",
      size = "Double Bed",
      shortSpec = "Double Bed",
      specs = emptyList(),
      description = "Test product",
      imageKey = "",
      imageRes = 0,
      inStock = inStock,
      discountPct = discountPct,
      updatedAtMillis = updatedAtMillis,
    )

  // --- Discount math: sale price never changes, original is derived ---

  @Test
  fun defaultDiscount_is25Percent() {
    assertEquals(25, DEFAULT_DISCOUNT_PCT)
    val p = testProduct("a", pricePkr = 1949, discountPct = null)
    assertEquals(25, p.effectiveDiscountPct)
    // 1949 / 0.75 = 2598.67 -> 2599, exactly as the website shows today.
    assertEquals(2599, p.originalPricePkr)
    assertEquals("25% OFF", p.discountLabel)
    assertEquals(1949, p.pricePkr)
  }

  @Test
  fun discount50_doublesOriginalPrice() {
    val p = testProduct("a", pricePkr = 2000, discountPct = 50)
    assertEquals(4000, p.originalPricePkr)
    assertEquals("50% OFF", p.discountLabel)
    assertEquals(2000, p.pricePkr)
  }

  @Test
  fun discount0_showsNoOriginalAndNoBadge() {
    val p = testProduct("a", pricePkr = 2000, discountPct = 0)
    assertEquals(0, p.effectiveDiscountPct)
    assertEquals(2000, p.originalPricePkr)
    assertEquals("0% OFF", p.discountLabel)
  }

  @Test
  fun discount10_roundsOriginalCorrectly() {
    // 1000 / 0.9 = 1111.11 -> 1111
    val p = testProduct("a", pricePkr = 1000, discountPct = 10)
    assertEquals(1111, p.originalPricePkr)
  }

  @Test
  fun discountAbove90_isClampedTo90() {
    val p = testProduct("a", pricePkr = 1000, discountPct = 100)
    assertEquals(90, p.effectiveDiscountPct)
    assertEquals(10000, p.originalPricePkr)
  }

  @Test
  fun discountBelow0_isClampedTo0() {
    val p = testProduct("a", pricePkr = 1000, discountPct = -5)
    assertEquals(0, p.effectiveDiscountPct)
    assertEquals(1000, p.originalPricePkr)
  }

  // --- Daily hero rotation ---

  @Test
  fun heroSelection_isDeterministicForSameDay() {
    val products = (1..12).map { testProduct("p$it", discountPct = 25, updatedAtMillis = it * 1000L) }
    val dayA = selectDailyHeroProducts(products, epochDay = 20400L)
    val dayB = selectDailyHeroProducts(products, epochDay = 20400L)
    assertEquals(dayA.map { it.id }, dayB.map { it.id })
    assertEquals(5, dayA.size)
  }

  @Test
  fun heroSelection_changesNextDay() {
    val products = (1..12).map { testProduct("p$it", discountPct = 25, updatedAtMillis = it * 1000L) }
    val today = selectDailyHeroProducts(products, epochDay = 20400L).map { it.id }
    val tomorrow = selectDailyHeroProducts(products, epochDay = 20401L).map { it.id }
    assertTrue(today != tomorrow)
  }

  @Test
  fun heroSelection_prefersNewestOnDayZero() {
    // 12 products, all 25% off, distinct update times; epochDay 0 starts
    // the window at the top of the ranking, so the 5 newest must be picked.
    val products = (1..12).map { testProduct("p$it", discountPct = 25, updatedAtMillis = it * 1000L) }
    val picked = selectDailyHeroProducts(products, epochDay = 0L).map { it.id }
    assertEquals(listOf("p12", "p11", "p10", "p9", "p8"), picked)
  }

  @Test
  fun heroSelection_prefersHighestDiscount() {
    // One 50% product among 25% ones: it must be ranked first, so it is
    // picked on day 0 and appears in the rotation across 10 days.
    val products =
      listOf(testProduct("best", discountPct = 50, updatedAtMillis = 100L)) +
        (1..11).map { testProduct("p$it", discountPct = 25, updatedAtMillis = it * 1000L) }
    val dayZero = selectDailyHeroProducts(products, epochDay = 0L).map { it.id }
    assertTrue(dayZero.contains("best"))
    val seenAcrossTenDays =
      (0L until 10L).flatMap { day ->
        selectDailyHeroProducts(products, epochDay = day).map { it.id }
      }
    assertTrue(seenAcrossTenDays.contains("best"))
    // A 0% product ranks last and never enters the top-10 pool's first
    // window on day 0.
    val withZero =
      products + testProduct("zero", discountPct = 0, updatedAtMillis = 999_999L)
    val dayZeroWithZero = selectDailyHeroProducts(withZero, epochDay = 0L).map { it.id }
    assertTrue(!dayZeroWithZero.contains("zero"))
  }

  @Test
  fun heroSelection_skipsOutOfStockWhenInStockExists() {
    val products =
      listOf(testProduct("oos", discountPct = 90, updatedAtMillis = 999_999L, inStock = false)) +
        (1..6).map { testProduct("p$it", discountPct = 25, updatedAtMillis = it * 1000L) }
    val picked = selectDailyHeroProducts(products, epochDay = 0L).map { it.id }
    assertTrue(!picked.contains("oos"))
    assertEquals(5, picked.size)
  }

  @Test
  fun heroSelection_returnsAllWhenFewerThanFive() {
    val products = (1..3).map { testProduct("p$it") }
    assertEquals(3, selectDailyHeroProducts(products, epochDay = 0L).size)
    assertTrue(selectDailyHeroProducts(emptyList(), epochDay = 0L).isEmpty())
  }
}
