package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Zango palette (Dec 10, 2026 — SAFED BRIGHT theme): vivid bright blue
// primary, orange CTA accents, emerald trust green, white / off-white
// backgrounds, charcoal text. The navy tile logo (Logo 2, cart-Z) stays as
// the launcher icon; navy survives only as the brand-title text color on
// white. Replaces the Dec 9 teal light theme (#0F766E) — Adeel picked
// Safed Bright from a 3-option preview and called the teal "dull".
// The old blue logo is kept as logo-zango-old-blue.svg in the goal's
// hidden_files/zango-logo/ folder.

// Primary — vivid bright blue (light theme): buttons, links, active states.
val BrandBlue = Color(0xFF1B7FD4)
val BrandBlueDark = Color(0xFF1565A8)
val OnBrandBlue = Color(0xFFFFFFFF)
val BrandBlueContainer = Color(0xFFEAF6FF)
val OnBrandBlueContainer = Color(0xFF0B4F86)

// Brand navy — only the brand-title text color on white surfaces now
// (matches the website light header: navy title, blue subtitle).
val BrandNavy = Color(0xFF0F1D38)

// Accent — orange, the CTA accent now (Add to Cart, Proceed to Checkout,
// Place Order, discount % labels, chat send button). White text on it.
// (Was small-accents-only under the Dec 9 teal theme; the three money
// CTAs were solid teal then, solid orange now per the Safed Bright
// palette Adeel approved.)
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

// Dark Theme Tokens — bright-blue tints on neutral dark surfaces (no navy).
val BrandBluePrimaryDark = Color(0xFF7FBCEF)
val OnBrandBlueDark = Color(0xFF062A44)
val BrandBlueContainerDark = Color(0xFF0B3D66)
val OnBrandBlueContainerDark = Color(0xFFD6EBFF)

val AccentOrangeDarkTheme = Color(0xFFFF8A5C)
val OnAccentOrangeDark = Color(0xFF4A1E05)
val AccentOrangeContainerDark = Color(0xFF5C2A12)
val OnAccentOrangeContainerDark = Color(0xFFFFD9C4)

val TrustGreenDark = Color(0xFF34D399)
val OnTrustGreenDark = Color(0xFF053B24)
val TrustGreenContainerDark = Color(0xFF0B3D29)
val OnTrustGreenContainerDark = Color(0xFFD1F2E3)

val DarkBackground = Color(0xFF121417)
val LightOnBackgroundDark = Color(0xFFEDF0F4)
val DarkSurface = Color(0xFF1E2126)
val LightOnSurfaceDark = Color(0xFFF7F8FA)
val DarkSurfaceVariant = Color(0xFF26292F)
val OnDarkSurfaceVariant = Color(0xFFB9C4D6)
val DarkSurfaceContainerLow = Color(0xFF0D0F12)
val DarkSurfaceContainer = Color(0xFF17191D)
val DarkSurfaceContainerHigh = Color(0xFF26292F)
val DarkOutline = Color(0xFF3A4048)
val DarkOutlineVariant = Color(0xFF2A2E35)
