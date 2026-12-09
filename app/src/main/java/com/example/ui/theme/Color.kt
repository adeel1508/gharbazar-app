package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Zango palette (Dec 9, 2026 — Logo 2, cart-Z): navy primary, orange accent
// CTAs, emerald trust green, white / off-white backgrounds, charcoal text.
// Replaces the old blue palette (#48AFFF -> #1B7FD4); the old logo is kept
// as logo-zango-old-blue.svg in the goal's hidden_files/zango-logo/ folder.

// Primary — navy.
val BrandNavy = Color(0xFF0F1D38)
val BrandNavyLight = Color(0xFF1B2F52)
val OnBrandNavy = Color(0xFFFFFFFF)
val BrandNavyContainer = Color(0xFFDCE3F0)
val OnBrandNavyContainer = Color(0xFF0F1D38)

// Accent — orange, used for the main shopping CTAs
// (Add to Cart, Proceed to Checkout, Place Order).
val AccentOrange = Color(0xFFFD6D38)
val AccentOrangeDark = Color(0xFFE85A24)
val OnAccentOrange = Color(0xFFFFFFFF)
val AccentOrangeContainer = Color(0xFFFFE4D6)
val OnAccentOrangeContainer = Color(0xFF7A2E0E)

// Trust — emerald green (discount badges, availability, COD trust).
val TrustGreen = Color(0xFF0F7A4D)
val OnTrustGreen = Color(0xFFFFFFFF)
val TrustGreenContainer = Color(0xFFD1F2E3)
val OnTrustGreenContainer = Color(0xFF053B24)

// Discount badge tokens — same emerald as TrustGreen (kept names so the
// product card / detail badge call sites do not change).
val DiscountGreen = TrustGreen
val OnDiscountGreen = OnTrustGreen
val DiscountGreenContainer = TrustGreenContainer
val OnDiscountGreenContainer = OnTrustGreenContainer

// Accent tokens shared by product cards and ratings.
val StarGold = Color(0xFFFFA41C)
val StarGrey = Color(0xFFD6D6D6)

// Light theme surfaces — white / soft off-white, charcoal text.
val OffWhiteBackground = Color(0xFFF7F8FA)
val CharcoalOnBackground = Color(0xFF1F2937)
val WhiteSurface = Color(0xFFFFFFFF)
val CharcoalOnSurface = Color(0xFF1F2937)
val LightSurfaceVariant = Color(0xFFEDF0F4)
val GreyOnSurfaceVariant = Color(0xFF4B5563)

val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFF7F8FA)
val SurfaceContainerLight = Color(0xFFEFF1F5)
val SurfaceContainerHighLight = Color(0xFFE6E9EF)

val NavyOutline = Color(0xFFCBD5E1)
val NavyOutlineVariant = Color(0xFFE2E8F0)

val ErrorRed = Color(0xFFBA1A1A)
val OnErrorRed = Color(0xFFFFFFFF)
val ErrorContainerRed = Color(0xFFFFDAD6)
val OnErrorContainerRed = Color(0xFF410002)

// Dark Theme Tokens — lighter tints so text stays readable on dark navy.
val BrandNavyPrimaryDark = Color(0xFF9DB1D6)
val OnBrandNavyDark = Color(0xFF0F1D38)
val BrandNavyContainerDark = Color(0xFF1B2F52)
val OnBrandNavyContainerDark = Color(0xFFDCE3F0)

val AccentOrangeDarkTheme = Color(0xFFFF8A5C)
val OnAccentOrangeDark = Color(0xFF4A1E05)
val AccentOrangeContainerDark = Color(0xFF5C2A12)
val OnAccentOrangeContainerDark = Color(0xFFFFD9C4)

val TrustGreenDark = Color(0xFF34D399)
val OnTrustGreenDark = Color(0xFF053B24)
val TrustGreenContainerDark = Color(0xFF0B3D29)
val OnTrustGreenContainerDark = Color(0xFFD1F2E3)

val NavyBackgroundDark = Color(0xFF0A1322)
val LightOnBackgroundDark = Color(0xFFEDF0F4)
val NavySurfaceDark = Color(0xFF0F1D38)
val LightOnSurfaceDark = Color(0xFFF7F8FA)
val SurfaceVariantDark = Color(0xFF1B2B47)
val OnSurfaceVariantDark = Color(0xFFB9C4D6)
val SurfaceContainerLowDark = Color(0xFF0D1828)
val SurfaceContainerDark = Color(0xFF131F33)
val SurfaceContainerHighDark = Color(0xFF1B2B47)
val NavyOutlineDark = Color(0xFF3D4E6B)
val NavyOutlineVariantDark = Color(0xFF24344F)
