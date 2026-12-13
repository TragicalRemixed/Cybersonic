// CyberFonts.kt — v0.1.0
// Share Tech Mono — the single app-wide typeface (cyberpunk terminal dialect).
package com.flames.flamecast.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.flames.flamecast.R

/** The app's one typeface. Replace FontFamily.Monospace references with this. */
val CyberMono: FontFamily = FontFamily(Font(R.font.share_tech_mono))

/**
 * Full Material3 typography with every style forced to Share Tech Mono.
 * Font sizes kept at Material3 defaults (+0sp) — Share Tech Mono runs slightly
 * small but reads fine; we can bump sizes in a revision pass if needed.
 */
private val base = Typography()

val CyberTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = CyberMono),
    displayMedium = base.displayMedium.copy(fontFamily = CyberMono),
    displaySmall = base.displaySmall.copy(fontFamily = CyberMono),
    headlineLarge = base.headlineLarge.copy(fontFamily = CyberMono),
    headlineMedium = base.headlineMedium.copy(fontFamily = CyberMono),
    headlineSmall = base.headlineSmall.copy(fontFamily = CyberMono),
    titleLarge = base.titleLarge.copy(fontFamily = CyberMono),
    titleMedium = base.titleMedium.copy(fontFamily = CyberMono),
    titleSmall = base.titleSmall.copy(fontFamily = CyberMono),
    bodyLarge = base.bodyLarge.copy(fontFamily = CyberMono),
    bodyMedium = base.bodyMedium.copy(fontFamily = CyberMono),
    bodySmall = base.bodySmall.copy(fontFamily = CyberMono),
    labelLarge = base.labelLarge.copy(fontFamily = CyberMono),
    labelMedium = base.labelMedium.copy(fontFamily = CyberMono),
    labelSmall = base.labelSmall.copy(fontFamily = CyberMono),
)
