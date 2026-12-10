package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CatalogSyncStatus
import com.example.model.Product
import com.example.model.ProductCategories
import com.example.model.SortOption
import com.example.model.formatPkr
import com.example.model.selectDailyHeroProducts
import com.example.ui.components.CachedProductImage
import com.example.ui.components.DiscountPriceRow
import com.example.ui.components.RatingSummaryRow
import com.example.ui.components.StoreTrustStrip
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.OffWhiteBackground
import com.example.ui.theme.OnBrandBlue
import com.example.viewmodel.StoreUiState
import kotlinx.coroutines.delay

/** Local-only price filter — applied on top of `uiState.filteredProducts`. */
private enum class PriceFilter {
  ALL,
  UNDER_2000,
  RANGE_2000_3000,
  ABOVE_3000,
}

@Composable
fun HomeScreen(
  uiState: StoreUiState,
  onSearchQueryChange: (String) -> Unit,
  onSelectCategory: (String) -> Unit,
  onSelectSortOption: (SortOption) -> Unit,
  onResetFilters: () -> Unit,
  onRetryProducts: () -> Unit,
  onProductClick: (Product) -> Unit,
  onQuickAddToCart: (Product) -> Unit,
  onOpenCart: () -> Unit,
  onOpenSellerAdmin: () -> Unit,
  onOpenAccount: () -> Unit,
  modifier: Modifier = Modifier,
  onOpenReturns: () -> Unit = {},
  onOpenContact: () -> Unit = {},
) {
  val focusManager = LocalFocusManager.current
  val cartQuantities = remember(uiState.cartItems) { uiState.cartQuantityByProductId }
  var priceFilter by remember { mutableStateOf(PriceFilter.ALL) }

  // Price chips filter the already searched / sorted / categorised list.
  // Sorting stays exactly as the ViewModel applied it (sale pricePkr).
  val displayedProducts =
    remember(uiState.filteredProducts, priceFilter) {
      when (priceFilter) {
        PriceFilter.ALL -> uiState.filteredProducts
        PriceFilter.UNDER_2000 -> uiState.filteredProducts.filter { it.pricePkr < 2000 }
        PriceFilter.RANGE_2000_3000 ->
          uiState.filteredProducts.filter { it.pricePkr in 2000..3000 }
        PriceFilter.ABOVE_3000 -> uiState.filteredProducts.filter { it.pricePkr > 3000 }
      }
    }
  // Daily hero: same 5 products for every user on the same calendar day,
  // rotating automatically — newest + highest-discount first. See DailyHero.
  val heroProducts =
    remember(uiState.allProducts) { selectDailyHeroProducts(uiState.allProducts) }

  LazyVerticalGrid(
    columns = GridCells.Adaptive(minSize = 160.dp),
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(span = { GridItemSpan(maxLineSpan) }, key = "home_header") {
      HomeHeader(
        searchQuery = uiState.searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        cartCount = uiState.cartItemCount,
        onOpenCart = onOpenCart,
        onOpenSellerAdmin = onOpenSellerAdmin,
        onOpenAccount = onOpenAccount,
        onSearchSubmit = { focusManager.clearFocus() },
      )
    }

    if (heroProducts.isNotEmpty()) {
      item(span = { GridItemSpan(maxLineSpan) }, key = "hero_slider") {
        HeroSlider(
          products = heroProducts,
          onProductClick = onProductClick,
        )
      }
    }

    item(span = { GridItemSpan(maxLineSpan) }, key = "category_icons") {
      CategoryIconStrip(
        categories = uiState.availableCategories,
        selectedCategory = uiState.selectedCategory,
        onSelectCategory = onSelectCategory,
      )
    }

    item(span = { GridItemSpan(maxLineSpan) }, key = "trust_strip") {
      StoreTrustStrip()
    }

    item(span = { GridItemSpan(maxLineSpan) }, key = "category_row") {
      CategoryFilterRow(
        categories = uiState.availableCategories,
        allProducts = uiState.allProducts,
        selectedCategory = uiState.selectedCategory,
        onSelectCategory = onSelectCategory,
      )
    }

    item(span = { GridItemSpan(maxLineSpan) }, key = "price_filter_row") {
      ShopByPriceChips(
        selected = priceFilter,
        onSelect = { priceFilter = it },
      )
    }

    item(span = { GridItemSpan(maxLineSpan) }, key = "results_sort_row") {
      ResultsAndSortRow(
        count = displayedProducts.size,
        sortOption = uiState.sortOption,
        onSelectSortOption = onSelectSortOption,
      )
    }

    item(span = { GridItemSpan(maxLineSpan) }, key = "latest_heading") {
      Text(
        text = stringResource(R.string.home_latest_products),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    when {
      uiState.syncStatus is CatalogSyncStatus.Loading && uiState.allProducts.isEmpty() -> {
        item(span = { GridItemSpan(maxLineSpan) }, key = "loading_products") {
          LoadingProductsState()
        }
      }
      uiState.syncStatus is CatalogSyncStatus.Error && uiState.allProducts.isEmpty() -> {
        item(span = { GridItemSpan(maxLineSpan) }, key = "error_products") {
          ErrorProductsState(
            message = uiState.syncStatus.message,
            onRetry = onRetryProducts,
          )
        }
      }
      displayedProducts.isEmpty() -> {
        item(span = { GridItemSpan(maxLineSpan) }, key = "empty_search") {
          EmptySearchState(
            hasCatalogProducts = uiState.allProducts.isNotEmpty(),
            onResetFilters = onResetFilters,
            onRetryProducts = onRetryProducts,
          )
        }
      }
      else -> {
        items(
          items = displayedProducts,
          key = { it.id },
          contentType = { "product_card" },
        ) { product ->
          // Contract: review summaries come from StoreUiState.reviewSummaries
          // (added by the reviews agent). No summary / 0 reviews -> no stars.
          val summary = uiState.reviewSummaries[product.id]
          ProductGridCard(
            product = product,
            inCartQuantity = cartQuantities[product.id] ?: 0,
            averageRating = summary?.averageRating,
            reviewCount = summary?.reviewCount ?: 0,
            onClick = { onProductClick(product) },
            onQuickAdd = { onQuickAddToCart(product) },
          )
        }
      }
    }

    item(span = { GridItemSpan(maxLineSpan) }, key = "home_footer") {
      HomeFooter(
        onOpenReturns = onOpenReturns,
        onOpenContact = onOpenContact,
      )
    }
  }
}

@Composable
private fun HomeHeader(
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  cartCount: Int,
  onOpenCart: () -> Unit,
  onOpenSellerAdmin: () -> Unit,
  onOpenAccount: () -> Unit,
  onSearchSubmit: () -> Unit,
) {
  // Fresh light header (Dec 9 light theme): white surface, navy brand
  // title, blue subtitle/icons — no more navy gradient.
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    shadowElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Storefront,
            contentDescription = null,
            tint = BrandBlue,
            modifier = Modifier.size(28.dp),
          )
          Column {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = BrandNavy,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = stringResource(R.string.tagline_pakistan_cod),
              style = MaterialTheme.typography.labelSmall,
              color = BrandBlue,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          IconButton(
            onClick = onOpenAccount,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("account_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Person,
              contentDescription = "My Account",
              tint = BrandBlue,
              modifier = Modifier.size(24.dp),
            )
          }
          IconButton(
            onClick = onOpenSellerAdmin,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("seller_admin_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.AdminPanelSettings,
              contentDescription = "Seller / Admin",
              tint = BrandBlue,
              modifier = Modifier.size(24.dp),
            )
          }
          IconButton(
            onClick = onOpenCart,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("home_cart_button"),
          ) {
            BadgedBox(
              badge = {
                if (cartCount > 0) {
                  Badge(
                    containerColor = BrandBlue,
                    contentColor = OnBrandBlue,
                  ) { Text(text = cartCount.toString()) }
                }
              }
            ) {
              Icon(
                imageVector = Icons.Filled.ShoppingCart,
                contentDescription = stringResource(R.string.nav_cart),
                tint = BrandBlue,
                modifier = Modifier.size(24.dp),
              )
            }
          }
        }
      }

      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        modifier = Modifier.fillMaxWidth().testTag("search_input"),
        placeholder = {
          Text(
            text = stringResource(R.string.search_placeholder),
            style = MaterialTheme.typography.bodyLarge,
          )
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
        },
        trailingIcon = {
          AnimatedVisibility(
            visible = searchQuery.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            IconButton(
              onClick = { onSearchQueryChange("") },
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("clear_search_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.clear_search),
              )
            }
          }
        },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
        colors =
          OutlinedTextFieldDefaults.colors(
            // Off-white field + visible border so it reads on the white header.
            focusedContainerColor = OffWhiteBackground,
            unfocusedContainerColor = OffWhiteBackground,
            disabledContainerColor = OffWhiteBackground,
            focusedBorderColor = MaterialTheme.colorScheme.outline,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            cursorColor = MaterialTheme.colorScheme.primary,
          ),
      )
    }
  }
}

private fun categoryIcon(category: String): ImageVector {
  val lower = category.lowercase()
  return when {
    lower == ProductCategories.ALL.lowercase() -> Icons.Filled.GridView
    lower.contains("hoodie") -> Icons.Filled.Checkroom
    lower.contains("suit") -> Icons.Filled.Checkroom
    lower.contains("blanket") -> Icons.Filled.Bed
    lower.contains("electronic") -> Icons.Filled.Headphones
    lower.contains("hair") -> Icons.Filled.Spa
    lower.contains("skin") -> Icons.Filled.Face
    else -> Icons.Filled.Category
  }
}

@Composable
private fun CategoryIconStrip(
  categories: List<String>,
  selectedCategory: String,
  onSelectCategory: (String) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    categories.forEach { category ->
      val isSelected = selectedCategory.equals(category, ignoreCase = true)
      Column(
        modifier =
          Modifier.clickable { onSelectCategory(category) }
            .testTag(
              "category_icon_${category.lowercase().replace(" ", "_").replace("'", "")}"
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          shape = CircleShape,
          color =
            if (isSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceContainerLowest,
          border =
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.size(56.dp),
        ) {
          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = categoryIcon(category),
              contentDescription = null,
              tint =
                if (isSelected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(26.dp),
            )
          }
        }
        Text(
          text = category,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
          color =
            if (isSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun HeroSlider(
  products: List<Product>,
  onProductClick: (Product) -> Unit,
) {
  val pagerState = rememberPagerState(pageCount = { products.size })

  // Auto-advance every 4 seconds; wraps back to the first slide.
  LaunchedEffect(products.size) {
    if (products.size > 1) {
      while (true) {
        delay(4000)
        runCatching {
          val next = (pagerState.currentPage + 1) % products.size
          pagerState.animateScrollToPage(next)
        }
      }
    }
  }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    HorizontalPager(
      state = pagerState,
      modifier = Modifier.fillMaxWidth().testTag("hero_slider"),
    ) { page ->
      val product = products[page]
      Card(
        modifier =
          Modifier.fillMaxWidth().clickable { onProductClick(product) },
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
      ) {
        Box(modifier = Modifier.fillMaxWidth().height(190.dp)) {
          CachedProductImage(
            imageRes = product.imageRes,
            imageUri = product.coverImageUrl,
            contentDescription = product.name,
            cacheKey = "hero_${product.id}",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors =
                      listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.15f),
                        Color.Black.copy(alpha = 0.72f),
                      )
                  )
                )
          )
          if (product.effectiveDiscountPct > 0) {
            Surface(
              modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
              shape = CircleShape,
            ) {
              Text(
                text = product.discountLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = AccentOrange,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
          Column(
            modifier =
              Modifier.align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = product.name,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = formatPkr(product.pricePkr),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
              )
              if (product.displayOriginalPricePkr > product.pricePkr) {
                Text(
                  text = formatPkr(product.displayOriginalPricePkr),
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.75f),
                  textDecoration = TextDecoration.LineThrough,
                )
              }
            }
          }
        }
      }
    }

    if (products.size > 1) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        products.forEachIndexed { index, _ ->
          val selected = index == pagerState.currentPage
          Box(
            modifier =
              Modifier.padding(horizontal = 3.dp)
                .size(
                  width = if (selected) 18.dp else 8.dp,
                  height = 8.dp,
                )
                .clip(CircleShape)
                .background(
                  if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant
                )
          )
        }
      }
    }
  }
}

@Composable
private fun ShopByPriceChips(
  selected: PriceFilter,
  onSelect: (PriceFilter) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = stringResource(R.string.home_shop_by_price),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onBackground,
    )
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PriceFilter.entries.forEach { filter ->
        val labelRes =
          when (filter) {
            PriceFilter.ALL -> R.string.price_filter_all
            PriceFilter.UNDER_2000 -> R.string.price_filter_under_2000
            PriceFilter.RANGE_2000_3000 -> R.string.price_filter_2000_3000
            PriceFilter.ABOVE_3000 -> R.string.price_filter_above_3000
          }
        val isSelected = filter == selected
        FilterChip(
          selected = isSelected,
          onClick = { onSelect(filter) },
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .testTag("price_filter_${filter.name.lowercase()}"),
          label = {
            Text(
              text = stringResource(labelRes),
              style = MaterialTheme.typography.labelLarge,
            )
          },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primary,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
              labelColor = MaterialTheme.colorScheme.onSurface,
            ),
          border =
            FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = isSelected,
              borderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
        )
      }
    }
  }
}

@Composable
private fun CategoryFilterRow(
  categories: List<String>,
  allProducts: List<Product>,
  selectedCategory: String,
  onSelectCategory: (String) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    categories.forEach { category ->
      val count =
        if (category.equals(ProductCategories.ALL, ignoreCase = true)) {
          allProducts.size
        } else {
          allProducts.count { it.category.equals(category, ignoreCase = true) }
        }
      val tag =
        when (category) {
          ProductCategories.ALL -> "filter_all"
          ProductCategories.BLANKETS -> "filter_blankets"
          ProductCategories.MENS_SUITS -> "filter_mens_suits"
          else -> "filter_custom_${category.lowercase().replace(" ", "_")}"
        }
      val isSelected = selectedCategory.equals(category, ignoreCase = true)
      FilterChip(
        selected = isSelected,
        onClick = { onSelectCategory(category) },
        modifier = Modifier.minimumInteractiveComponentSize().testTag(tag),
        label = {
          Text(
            text = "$category ($count)",
            style = MaterialTheme.typography.labelLarge,
          )
        },
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            labelColor = MaterialTheme.colorScheme.onSurface,
          ),
        border =
          FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = isSelected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
          ),
      )
    }
  }
}

@Composable
private fun ResultsAndSortRow(
  count: Int,
  sortOption: SortOption,
  onSelectSortOption: (SortOption) -> Unit,
) {
  var sortExpanded by remember { mutableStateOf(false) }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = "Showing $count ${if (count == 1) "product" else "products"}",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Box {
      Surface(
        onClick = { sortExpanded = true },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag("sort_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Sort,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = sortOption.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      DropdownMenu(
        expanded = sortExpanded,
        onDismissRequest = { sortExpanded = false },
      ) {
        SortOption.entries.forEach { option ->
          DropdownMenuItem(
            text = { Text(option.label) },
            leadingIcon = {
              if (option == sortOption) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            },
            onClick = {
              onSelectSortOption(option)
              sortExpanded = false
            },
          )
        }
      }
    }
  }
}

@Composable
private fun ProductGridCard(
  product: Product,
  inCartQuantity: Int,
  averageRating: Float?,
  reviewCount: Int,
  onClick: () -> Unit,
  onQuickAdd: () -> Unit,
) {
  Card(
    modifier =
      Modifier.fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onClick)
        .testTag("product_card_${product.id}"),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
      ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column {
      Box(modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
        CachedProductImage(
          imageRes = product.imageRes,
          imageUri = product.coverImageUrl,
          contentDescription = product.name,
          cacheKey = product.id,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
        Surface(
          modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
          shape = CircleShape,
        ) {
          Text(
            text = product.category,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
        if (!product.isAvailable) {
          Surface(
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.95f),
            shape = CircleShape,
          ) {
            Text(
              text = "Out of Stock",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }
        }
        if (inCartQuantity > 0 && product.isAvailable) {
          Surface(
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = CircleShape,
          ) {
            Text(
              text = "In Cart ($inCartQuantity)",
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
      }

      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text(
          text = product.name,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          minLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        // Stars only when there is a real summary with at least one review.
        if (averageRating != null && reviewCount > 0) {
          RatingSummaryRow(
            averageRating = averageRating,
            reviewCount = reviewCount,
          )
        }
        DiscountPriceRow(
          salePricePkr = product.pricePkr,
          originalPricePkr = product.displayOriginalPricePkr,
          saleStyle = MaterialTheme.typography.titleMedium,
          discountPct = product.effectiveDiscountPct,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text =
              if (product.isAvailable) stringResource(R.string.home_free_delivery)
              else "Out of Stock",
            style = MaterialTheme.typography.labelSmall,
            color =
              if (product.isAvailable) com.example.ui.theme.DiscountGreen
              else MaterialTheme.colorScheme.error,
          )
          Surface(
            onClick = { if (product.isAvailable) onQuickAdd() },
            enabled = product.isAvailable,
            shape = CircleShape,
            color =
              if (product.isAvailable) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceVariant,
            contentColor =
              if (product.isAvailable) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("quick_add_${product.id}"),
          ) {
            Box(
              modifier = Modifier.size(40.dp),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.AddShoppingCart,
                contentDescription = "Add ${product.name} to cart",
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HomeFooter(
  onOpenReturns: () -> Unit,
  onOpenContact: () -> Unit,
) {
  // Fresh light footer (Dec 9 light theme): light surface, charcoal text,
  // blue buttons — no more navy gradient.
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    shadowElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = BrandNavy,
      )
      Text(
        text = stringResource(R.string.footer_tagline),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = stringResource(R.string.footer_trust_line),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onOpenReturns,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = BrandBlue,
              contentColor = OnBrandBlue,
            ),
          modifier = Modifier.testTag("footer_returns_button"),
        ) {
          Text(text = stringResource(R.string.home_returns_delivery))
        }
        OutlinedButton(
          onClick = onOpenContact,
          colors =
            ButtonDefaults.outlinedButtonColors(contentColor = BrandBlue),
          border = BorderStroke(1.dp, BrandBlue),
          modifier = Modifier.testTag("footer_contact_button"),
        ) {
          Text(text = stringResource(R.string.home_contact_us))
        }
      }
    }
  }
}

@Composable
private fun LoadingProductsState() {
  Card(
    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
      ),
    shape = MaterialTheme.shapes.large,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      CircularProgressIndicator(modifier = Modifier.size(36.dp))
      Text(
        text = "Loading Zango store…",
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun ErrorProductsState(
  message: String,
  onRetry: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
      ),
    shape = MaterialTheme.shapes.large,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.CloudOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.size(44.dp),
      )
      Text(
        text = "Could not load products",
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Button(
        onClick = onRetry,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("retry_products_button"),
      ) {
        Icon(imageVector = Icons.Filled.Refresh, contentDescription = null)
        Spacer(modifier = Modifier.width(6.dp))
        Text("Retry")
      }
    }
  }
}

@Composable
private fun EmptySearchState(
  hasCatalogProducts: Boolean,
  onResetFilters: () -> Unit,
  onRetryProducts: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
      ),
    shape = MaterialTheme.shapes.large,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.SearchOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(48.dp),
      )
      Text(
        text =
          if (hasCatalogProducts) stringResource(R.string.empty_search_title)
          else "No products available yet",
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
      )
      Text(
        text =
          if (hasCatalogProducts) stringResource(R.string.empty_search_subtitle)
          else "Please check back soon or tap Refresh to reload the catalogue.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Button(
        onClick = if (hasCatalogProducts) onResetFilters else onRetryProducts,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("reset_filters_button"),
      ) {
        Text(
          text =
            if (hasCatalogProducts) stringResource(R.string.reset_filters)
            else "Refresh",
        )
      }
    }
  }
}
