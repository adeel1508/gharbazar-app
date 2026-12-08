package com.example

import com.example.data.FirestoreOrderDataSource.Companion.toFirestoreOrderMap
import com.example.data.OrderRepository
import com.example.data.ProductCatalog
import com.example.data.ProductRepository
import com.example.data.VoucherDataSource
import com.example.model.CartItem
import com.example.model.ConfirmedOrder
import com.example.model.OrderStatus
import com.example.model.Voucher
import com.example.model.VoucherCheckResult
import com.example.model.VoucherDiscountType
import com.example.model.calculateVoucherDiscount
import com.example.model.formatVoucherExpiry
import com.example.model.normalizeVoucherCode
import com.example.model.parseVoucherExpiryDate
import com.example.model.validateVoucher
import com.example.viewmodel.OrderSyncState
import com.example.viewmodel.StoreViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VoucherTest {

  private val testDispatcher = UnconfinedTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  // --- Pure discount math ---

  @Test
  fun percentDiscount_roundsToNearestRupee() {
    val voucher = Voucher(code = "WELCOME10", discountType = VoucherDiscountType.PERCENT, discountValue = 10)
    // 10% of 1999 = 199.9 -> 200
    assertEquals(200, calculateVoucherDiscount(1999, voucher))
    assertEquals(195, calculateVoucherDiscount(1949, voucher))
  }

  @Test
  fun percentDiscount_cappedAtSubtotal() {
    val voucher = Voucher(code = "ALL100", discountType = VoucherDiscountType.PERCENT, discountValue = 100)
    assertEquals(1500, calculateVoucherDiscount(1500, voucher))
    // Over-100% values are clamped, never more than the subtotal.
    val over = voucher.copy(discountValue = 250)
    assertEquals(1500, calculateVoucherDiscount(1500, over))
  }

  @Test
  fun fixedDiscount_cappedAtSubtotal() {
    val voucher = Voucher(code = "FLAT500", discountType = VoucherDiscountType.FIXED, discountValue = 500)
    assertEquals(500, calculateVoucherDiscount(3000, voucher))
    // Fixed value bigger than the order: discount is the whole subtotal.
    assertEquals(300, calculateVoucherDiscount(300, voucher))
  }

  @Test
  fun discount_zeroOnEmptySubtotal() {
    val voucher = Voucher(code = "WELCOME10", discountType = VoucherDiscountType.PERCENT, discountValue = 10)
    assertEquals(0, calculateVoucherDiscount(0, voucher))
  }

  // --- Validation ---

  @Test
  fun validation_rejectsInactiveExpiredMinOrderAndMaxedOut() {
    val now = 1_800_000_000_000L
    val base = Voucher(code = "DEAL20", discountType = VoucherDiscountType.PERCENT, discountValue = 20)

    val inactive = validateVoucher(base.copy(active = false), 5000, now)
    assertTrue(inactive is VoucherCheckResult.Invalid)

    val expired = validateVoucher(base.copy(expiresAtMillis = now - 1), 5000, now)
    assertTrue(expired is VoucherCheckResult.Invalid)

    val belowMin = validateVoucher(base.copy(minOrderRs = 5000), 4999, now)
    assertTrue(belowMin is VoucherCheckResult.Invalid)
    val atMin = validateVoucher(base.copy(minOrderRs = 5000), 5000, now)
    assertTrue(atMin is VoucherCheckResult.Valid)
    assertEquals(1000, (atMin as VoucherCheckResult.Valid).discountRs)

    val maxed = validateVoucher(base.copy(maxUses = 2, usedCount = 2), 5000, now)
    assertTrue(maxed is VoucherCheckResult.Invalid)
    val oneLeft = validateVoucher(base.copy(maxUses = 2, usedCount = 1), 5000, now)
    assertTrue(oneLeft is VoucherCheckResult.Valid)
  }

  @Test
  fun validation_acceptsUnlimitedNoExpiryVoucher() {
    val voucher =
      Voucher(
        code = "WELCOME10",
        discountType = VoucherDiscountType.PERCENT,
        discountValue = 10,
        expiresAtMillis = null,
        maxUses = null,
      )
    val result = validateVoucher(voucher, 5947, 1_800_000_000_000L)
    assertTrue(result is VoucherCheckResult.Valid)
    assertEquals(595, (result as VoucherCheckResult.Valid).discountRs)
  }

  // --- Code + expiry helpers ---

  @Test
  fun codeNormalization_uppercasesAndStripsSpaces() {
    assertEquals("WELCOME10", normalizeVoucherCode("  welcome10 "))
    assertEquals("WELCOME10", normalizeVoucherCode("Welcome 10"))
    assertEquals("", normalizeVoucherCode(null))
  }

  @Test
  fun expiryParsing_endOfDayAndBlankMeansNoExpiry() {
    assertNull(parseVoucherExpiryDate(""))
    assertNull(parseVoucherExpiryDate("31-12-2026"))
    val millis = parseVoucherExpiryDate("2026-12-31")
    assertTrue(millis != null)
    assertEquals("31 Dec 2026", formatVoucherExpiry(millis))
    assertEquals("No expiry", formatVoucherExpiry(null))
  }

  // --- ViewModel: apply at checkout + order placement ---

  private class FakeVoucherDataSource(
    val vouchers: MutableMap<String, Voucher> = mutableMapOf(),
  ) : VoucherDataSource {
    override val isConfigured: Boolean = true
    val incrementCalls = mutableListOf<String>()
    /** When true, every increment fails (simulates a rules denial). */
    var failIncrement: Boolean = false

    override suspend fun fetchVoucher(code: String): Result<Voucher?> =
      Result.success(vouchers[normalizeVoucherCode(code)])

    override suspend fun fetchVouchers(): Result<List<Voucher>> =
      Result.success(vouchers.values.sortedBy { it.code })

    override suspend fun saveVoucher(voucher: Voucher): Result<Unit> {
      vouchers[normalizeVoucherCode(voucher.code)] = voucher
      return Result.success(Unit)
    }

    override suspend fun setVoucherActive(code: String, active: Boolean): Result<Unit> {
      val existing = vouchers[normalizeVoucherCode(code)] ?: return Result.failure(IllegalStateException("not found"))
      vouchers[normalizeVoucherCode(code)] = existing.copy(active = active)
      return Result.success(Unit)
    }

    override suspend fun deleteVoucher(code: String): Result<Unit> {
      vouchers.remove(normalizeVoucherCode(code))
      return Result.success(Unit)
    }

    override suspend fun incrementUsedCount(code: String, nowMillis: Long): Result<Unit> {
      if (failIncrement) {
        return Result.failure(IllegalStateException("PERMISSION_DENIED (simulated)"))
      }
      val key = normalizeVoucherCode(code)
      val existing = vouchers[key] ?: return Result.failure(IllegalStateException("not found"))
      // Mirrors FirestoreVoucherDataSource's transaction checks.
      if (!existing.active) {
        return Result.failure(IllegalStateException("Voucher $key is not active."))
      }
      val expiresAt = existing.expiresAtMillis
      if (expiresAt != null && nowMillis > expiresAt) {
        return Result.failure(IllegalStateException("Voucher $key has expired."))
      }
      val maxUses = existing.maxUses
      if (maxUses != null && existing.usedCount >= maxUses) {
        return Result.failure(IllegalStateException("Voucher $key reached its usage limit."))
      }
      vouchers[key] = existing.copy(usedCount = existing.usedCount + 1)
      incrementCalls.add(key)
      return Result.success(Unit)
    }
  }

  private class FakeCloudProducts(initial: List<com.example.model.Product>) :
    com.example.data.CloudProductDataSource {
    override val isConfigured: Boolean = true
    private val flow =
      kotlinx.coroutines.flow.MutableStateFlow<com.example.data.CloudProductsSnapshot>(
        com.example.data.CloudProductsSnapshot.Loaded(initial, isFromCache = false)
      )

    override fun observeProducts(): kotlinx.coroutines.flow.Flow<com.example.data.CloudProductsSnapshot> = flow
    override suspend fun fetchProductsOnce(): com.example.data.CloudProductsSnapshot = flow.value
    override suspend fun upsertProduct(product: com.example.model.Product): Result<Unit> =
      Result.success(Unit)
    override suspend fun deleteProduct(productId: String): Result<Unit> = Result.success(Unit)
  }

  private fun createViewModel(voucherSource: VoucherDataSource): StoreViewModel {
    val cloud = FakeCloudProducts(ProductCatalog.products)
    val repo =
      ProductRepository(
        cloudDataSource = cloud,
        scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher()),
      )
    return StoreViewModel(
      repository = repo,
      orderRepository = OrderRepository(cloudDataSource = FakeCloudOrders()),
      voucherDataSource = voucherSource,
      ioDispatcher = UnconfinedTestDispatcher(),
    )
  }

  /** Minimal in-memory order source: save always succeeds, nothing else needed. */
  private class FakeCloudOrders : com.example.data.CloudOrderDataSource {
    override val isConfigured: Boolean = true
    override suspend fun fetchOrders() = Result.success(emptyList<com.example.model.ConfirmedOrder>())
    override suspend fun fetchMyOrders(userId: String) = Result.success(emptyList<com.example.model.ConfirmedOrder>())
    override suspend fun saveOrder(order: com.example.model.ConfirmedOrder) = Result.success(Unit)
    override suspend fun updateOrderStatus(documentId: String, status: com.example.model.OrderStatus) =
      Result.success(Unit)
  }

  @Test
  fun checkout_applyVoucher_discountsTotalAndOrderSavesCodeAndDiscount() {
    val source =
      FakeVoucherDataSource(
        mutableMapOf(
          "WELCOME10" to
            Voucher(
              code = "WELCOME10",
              discountType = VoucherDiscountType.PERCENT,
              discountValue = 10,
            )
        )
      )
    val vm = createViewModel(source)
    val blanket = ProductCatalog.products[0] // Rs 1,949
    val suit = ProductCatalog.products[4] // Rs 1,999
    vm.addToCart(blanket)
    vm.addToCart(suit, quantity = 2)
    assertEquals(1949 + 1999 * 2, vm.uiState.value.cartTotalPkr)

    vm.updateVoucherCodeInput("welcome10")
    vm.applyVoucher()
    assertNull(vm.uiState.value.voucherError)
    assertEquals("WELCOME10", vm.uiState.value.appliedVoucher?.code)
    // 10% of 5947 = 594.7 -> 595
    assertEquals(595, vm.uiState.value.voucherDiscountRs)
    assertEquals(5947 - 595, vm.uiState.value.payableTotalPkr)

    vm.updateCustomerName("Test Customer")
    vm.updatePhoneNumber("03001234567")
    vm.updateDeliveryAddress("House 1, Street 2")
    vm.updateCity("Lahore")
    assertTrue(vm.placeOrder())

    val order = vm.uiState.value.lastConfirmedOrder
    assertEquals(5947 - 595, order?.totalPkr)
    assertEquals("WELCOME10", order?.voucherCode)
    assertEquals(595, order?.discountRs)
    assertEquals(5947, order?.subtotalPkr)
    // The Firestore payload carries the full voucher breakdown.
    val payload = order!!.toFirestoreOrderMap()
    assertEquals(5947, payload["subtotalPkr"])
    assertEquals("WELCOME10", payload["voucherCode"])
    assertEquals(595, payload["discountRs"])
    assertEquals(5947 - 595, payload["totalPkr"])
    // Order placement counts the voucher use exactly once.
    assertEquals(listOf("WELCOME10"), source.incrementCalls)
    assertEquals(1, source.vouchers["WELCOME10"]?.usedCount)
  }

  @Test
  fun checkout_badVoucher_showsErrorAndOrderStillGoesAtFullPrice() {
    val source = FakeVoucherDataSource(mutableMapOf())
    val vm = createViewModel(source)
    vm.addToCart(ProductCatalog.products[0])
    vm.updateVoucherCodeInput("NOPE99")
    vm.applyVoucher()
    assertTrue(vm.uiState.value.voucherError?.isNotBlank() == true)
    assertNull(vm.uiState.value.appliedVoucher)
    assertEquals(0, vm.uiState.value.voucherDiscountRs)
    assertEquals(vm.uiState.value.cartTotalPkr, vm.uiState.value.payableTotalPkr)

    vm.updateCustomerName("Test Customer")
    vm.updatePhoneNumber("03001234567")
    vm.updateDeliveryAddress("House 1, Street 2")
    vm.updateCity("Lahore")
    assertTrue(vm.placeOrder())
    val order = vm.uiState.value.lastConfirmedOrder
    assertTrue(vm.uiState.value.cartItems.isEmpty())
    assertEquals(1949, order?.totalPkr)
    assertNull(order?.voucherCode)
    assertEquals(0, order?.discountRs)
    assertTrue(source.incrementCalls.isEmpty())
  }

  @Test
  fun checkout_hundredPercentVoucher_totalNeverBelowOneRupee() {
    val source =
      FakeVoucherDataSource(
        mutableMapOf(
          "FREE100" to
            Voucher(
              code = "FREE100",
              discountType = VoucherDiscountType.PERCENT,
              discountValue = 100,
            )
        )
      )
    val vm = createViewModel(source)
    vm.addToCart(ProductCatalog.products[0]) // Rs 1,949
    vm.updateVoucherCodeInput("FREE100")
    vm.applyVoucher()
    // Guest-order rule needs totalPkr >= 1, so Rs 1 stays payable.
    assertEquals(1, vm.uiState.value.payableTotalPkr)
    vm.updateCustomerName("Test Customer")
    vm.updatePhoneNumber("03001234567")
    vm.updateDeliveryAddress("House 1, Street 2")
    vm.updateCity("Lahore")
    assertTrue(vm.placeOrder())
    assertEquals(1, vm.uiState.value.lastConfirmedOrder?.totalPkr)
    assertEquals(1948, vm.uiState.value.lastConfirmedOrder?.discountRs)
  }

  // --- Order payload: subtotalPkr (voucher bug, Dec 2026) ---

  private fun voucherOrder(
    discountRs: Int = 595,
    subtotalPkr: Int = 5947,
    totalPkr: Int = 5947 - 595,
  ): ConfirmedOrder {
    val product = ProductCatalog.products[0]
    return ConfirmedOrder(
      orderNumber = "GB-670216",
      customerName = "Test Customer",
      phoneNumber = "03001234567",
      deliveryAddress = "House 1, Street 2",
      city = "Lahore",
      items = listOf(CartItem(product = product, quantity = 1)),
      totalPkr = totalPkr,
      timestampIso = "2026-12-08T12:00:00Z",
      timestampMillis = 1775044800000L,
      status = OrderStatus.PLACED,
      voucherCode = "WELCOME10",
      discountRs = discountRs,
      subtotalPkr = subtotalPkr,
    )
  }

  @Test
  fun orderPayload_withVoucher_carriesSubtotalDiscountAndCode() {
    val payload = voucherOrder().toFirestoreOrderMap()
    assertEquals("WELCOME10", payload["voucherCode"])
    assertEquals(595, payload["discountRs"])
    assertEquals(5947, payload["subtotalPkr"])
    assertEquals(5947 - 595, payload["totalPkr"])
  }

  @Test
  fun orderPayload_withVoucher_derivesSubtotalWhenNotRecorded() {
    // Orders built without subtotalPkr (older call sites) still write a
    // correct subtotal: total + discount.
    val payload = voucherOrder(subtotalPkr = 0).toFirestoreOrderMap()
    assertEquals(5947, payload["subtotalPkr"])
  }

  @Test
  fun orderPayload_withoutVoucher_hasNoVoucherFields() {
    val order = voucherOrder().copy(voucherCode = null, discountRs = 0, subtotalPkr = 0)
    val payload = order.toFirestoreOrderMap()
    assertFalse(payload.containsKey("voucherCode"))
    assertFalse(payload.containsKey("discountRs"))
    assertFalse(payload.containsKey("subtotalPkr"))
    assertEquals(5947 - 595, payload["totalPkr"])
  }

  // --- Increment transaction validation (mirrors the real transaction) ---

  @Test
  fun increment_validation_inactiveExpiredMaxedFailValidIncrements() =
    kotlinx.coroutines.test.runTest {
      val now = 1_800_000_000_000L
      val base =
        Voucher(code = "DEAL20", discountType = VoucherDiscountType.PERCENT, discountValue = 20)
      val source =
        FakeVoucherDataSource(
          mutableMapOf(
            "DEAL20" to base,
            "OFF20" to base.copy(code = "OFF20", active = false),
            "OLD20" to base.copy(code = "OLD20", expiresAtMillis = now - 1),
            "MAX20" to base.copy(code = "MAX20", maxUses = 2, usedCount = 2),
          )
        )
      assertTrue(source.incrementUsedCount("OFF20", now).isFailure)
      assertTrue(source.incrementUsedCount("OLD20", now).isFailure)
      assertTrue(source.incrementUsedCount("MAX20", now).isFailure)
      assertEquals(0, source.vouchers["OFF20"]?.usedCount)
      assertEquals(2, source.vouchers["MAX20"]?.usedCount)
      assertTrue(source.incrementUsedCount("DEAL20", now).isSuccess)
      assertEquals(1, source.vouchers["DEAL20"]?.usedCount)
      assertEquals(listOf("DEAL20"), source.incrementCalls)
    }

  // --- Increment failure is surfaced, never silent; order still saves ---

  private fun voucherViewModel(failIncrement: Boolean): Pair<StoreViewModel, FakeVoucherDataSource> {
    val source =
      FakeVoucherDataSource(
        mutableMapOf(
          "WELCOME10" to
            Voucher(
              code = "WELCOME10",
              discountType = VoucherDiscountType.PERCENT,
              discountValue = 10,
            )
        )
      )
    source.failIncrement = failIncrement
    val vm = createViewModel(source)
    vm.addToCart(ProductCatalog.products[0]) // Rs 1,949
    vm.updateVoucherCodeInput("WELCOME10")
    vm.applyVoucher()
    assertNull(vm.uiState.value.voucherError)
    vm.updateCustomerName("Test Customer")
    vm.updatePhoneNumber("03001234567")
    vm.updateDeliveryAddress("House 1, Street 2")
    vm.updateCity("Lahore")
    return vm to source
  }

  @Test
  fun checkout_incrementFailure_surfacesWarningAndOrderStillSaves() {
    val (vm, source) = voucherViewModel(failIncrement = true)
    assertTrue(vm.placeOrder())
    // The order itself is placed and synced — only the count failed.
    assertEquals(OrderSyncState.Saved, vm.uiState.value.orderSyncState)
    assertEquals(1949 - 195, vm.uiState.value.lastConfirmedOrder?.totalPkr)
    val warning = vm.uiState.value.voucherCountWarning
    assertNotNull(warning)
    assertTrue(warning!!.contains("WELCOME10"))
    assertEquals(0, source.vouchers["WELCOME10"]?.usedCount)
    assertTrue(source.incrementCalls.isEmpty())
  }

  @Test
  fun checkout_incrementFailure_retryAfterFixCountsOnce() {
    val (vm, source) = voucherViewModel(failIncrement = true)
    assertTrue(vm.placeOrder())
    assertNotNull(vm.uiState.value.voucherCountWarning)

    // Rules fixed (or network back): Retry re-attempts the increment.
    source.failIncrement = false
    vm.retryOrderSync()
    assertNull(vm.uiState.value.voucherCountWarning)
    assertEquals(OrderSyncState.Saved, vm.uiState.value.orderSyncState)
    assertEquals(listOf("WELCOME10"), source.incrementCalls)
    assertEquals(1, source.vouchers["WELCOME10"]?.usedCount)
  }

  @Test
  fun admin_saveToggleDeleteVoucher_roundTrip() {
    val source = FakeVoucherDataSource(mutableMapOf())
    val vm = createViewModel(source)
    // The admin screen itself is only reachable after cloud sign-in; the
    // save/toggle/delete calls below go through the data source (Firestore
    // rules enforce admin-only writes server-side).

    var saved: Result<Unit>? = null
    vm.saveAdminVoucher(
      code = "eid20",
      discountType = VoucherDiscountType.PERCENT,
      discountValue = 20,
      minOrderRs = 1000,
      expiresAtMillis = null,
      maxUses = 5,
      active = true,
    ) { saved = it }
    assertTrue(saved?.isSuccess == true)
    assertEquals(20, source.vouchers["EID20"]?.discountValue)
    assertEquals(0, source.vouchers["EID20"]?.usedCount)
    assertEquals(5, source.vouchers["EID20"]?.maxUses)

    vm.setVoucherActive("EID20", false)
    assertEquals(false, source.vouchers["EID20"]?.active)
    vm.setVoucherActive("EID20", true)
    assertEquals(true, source.vouchers["EID20"]?.active)

    vm.deleteAdminVoucher("EID20")
    assertNull(source.vouchers["EID20"])

    // Invalid percent is rejected locally, before any write.
    var bad: Result<Unit>? = null
    vm.saveAdminVoucher(
      code = "BAD",
      discountType = VoucherDiscountType.PERCENT,
      discountValue = 150,
      minOrderRs = 0,
      expiresAtMillis = null,
      maxUses = null,
      active = true,
    ) { bad = it }
    assertTrue(bad?.isFailure == true)
    assertNull(source.vouchers["BAD"])
  }
}
