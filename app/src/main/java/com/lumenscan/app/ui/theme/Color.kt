package com.lumenscan.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Lumen Glass palette (UI-001 … UI-021).
 *
 * Two tuned surfaces only: a soft ambient wash behind the content and a translucent glass layer
 * above it. Depth comes from the layered translucency plus a 1 dp top-lit hairline border, never
 * from heavy drop shadows.
 */
@Immutable
data class LumenPalette(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val glass: Color,
    val glassStrong: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentSecondary: Color,
    val accentSoft: Color,
    val success: Color,
    val danger: Color,
    val scrim: Color
)

val LightPalette = LumenPalette(
    isDark = false,
    backgroundTop = Color(0xFFF7F8FC),
    backgroundBottom = Color(0xFFE8EBF4),
    glass = Color(0xCCFFFFFF),
    glassStrong = Color(0xF2FFFFFF),
    glassBorder = Color(0x66FFFFFF),
    glassHighlight = Color(0x33FFFFFF),
    textPrimary = Color(0xFF0E1320),
    textSecondary = Color(0xFF5A6273),
    textTertiary = Color(0xFF8A92A6),
    accent = Color(0xFF2F6BFF),
    accentSecondary = Color(0xFF7A5CFF),
    accentSoft = Color(0x1F2F6BFF),
    success = Color(0xFF1FA463),
    danger = Color(0xFFE0453B),
    scrim = Color(0x66000000)
)

val DarkPalette = LumenPalette(
    isDark = true,
    backgroundTop = Color(0xFF12141C),
    backgroundBottom = Color(0xFF06070B),
    glass = Color(0xB3141720),
    glassStrong = Color(0xE61A1E29),
    glassBorder = Color(0x24FFFFFF),
    glassHighlight = Color(0x14FFFFFF),
    textPrimary = Color(0xFFF4F6FB),
    textSecondary = Color(0xFFA8B0C2),
    textTertiary = Color(0xFF6F788C),
    accent = Color(0xFF6E9BFF),
    accentSecondary = Color(0xFF9E86FF),
    accentSoft = Color(0x2E6E9BFF),
    success = Color(0xFF4BD08B),
    danger = Color(0xFFFF6B60),
    scrim = Color(0x99000000)
)
