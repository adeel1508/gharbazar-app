package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Zango palette (Dec 9, 2026 — fresh light theme): teal primary, orange
// small accents only, emerald trust green, white / off-white backgrounds,
// charcoal text. The navy tile logo (Logo 2, cart-Z) stays as the launcher
// icon; navy survives only as the brand-title text color on white.
// Replaces the Dec 9 navy theme (header/footer navy, orange CTAs) — Adeel
// said the navy was "too dark" and wants fresh light colors, same as the
// website light theme live since 23:15 PKT. The old blue logo is kept as
// logo-zango-old-blue.svg in the goal's hidden_files/zango-logo/ folder.

// Primary — fresh teal (light theme): CTAs, links, active states.
val BrandTeal = Color(0xFF0F766E)
val BrandTealDark = Color(0xFF0B5E57)
val OnBrandTeal = Color(0xFFFFFFFF)
val BrandTealContainer = Color(0xFFD7F0EC)
val OnBrandTealContainer = Color(0xFF0B5E57)

// Brand navy — only the brand-title text color on white surfaces now
// (matches the website light header: navy title, teal subtitle).
val BrandNavy = Color(0xFF0F1D38)

// Accent — orange, used ONLY for small accents now (discount labels,
// chat button). The three money CTAs are teal since the Dec 9 light theme
// (they were solid orange in v1.0.42).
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

// Dark Theme Tokens — teal tints on neutral dark surfaces (no navy).
val BrandTealPrimaryDark = Color(0xFF5EEAD4)
val OnBrandTealDark = Color(0xFF042F2E)
val BrandTealContainerDark = Color(0xFF134E4A)
val OnBrandTealContainerDark = Color(0xFFCCFBF1)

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
