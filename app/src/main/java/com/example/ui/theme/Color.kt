package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

// TOTTI Black & Red Modern Minimalist Palette
val SaribDarkBackground = Color(0xFF0A0A0D)       // Deep matte black background
val SaribDarkSurface = Color(0xFF14141B)          // Dark obsidian surface
val SaribDarkSurfaceVariant = Color(0xFF1C1C26)   // Subtle elevated surface
val SaribDarkCard = Color(0xFF14141B)             // Clean dark card background
val SaribCardBg = Color(0xFF14141B)
val SaribCardBgSecondary = Color(0xFF1E1E28)
val SaribCardBorder = Color(0xFF262633)           // Subtle dark border
val SaribCardBorderSubtle = Color(0xFF1F1F2B)     // Whisper-quiet divider/border

// AMOLED Theme Palette (Pure Black & Red)
val SaribAmoledBackground = Color(0xFF000000)
val SaribAmoledSurface = Color(0xFF0B0B0F)
val SaribAmoledCard = Color(0xFF121218)
val SaribAmoledBorder = Color(0xFF24161A)

// Light Theme Palette
val SaribLightBackground = Color(0xFFF8FAFC)
val SaribLightSurface = Color(0xFFFFFFFF)
val SaribLightSurfaceVariant = Color(0xFFFEE2E2)
val SaribLightCard = Color(0xFFFFFFFF)
val SaribLightCardBorder = Color(0xFFE5E7EB)
val SaribLightCardBorderSubtle = Color(0xFFF3F4F6)
val SaribLightTextPrimary = Color(0xFF0F0F14)
val SaribLightTextSecondary = Color(0xFF4B5563)
val SaribLightTextMuted = Color(0xFF6B7280)

// Red Accents (Replacing Blue/Cyan across the entire app)
val SaribElectricBlue = Color(0xFFE50914)         // Primary Netflix/TOTTI Red
val SaribCyanAccent = Color(0xFFFF3B30)           // Bright Red accent
val SaribBlueGlow = Color(0x26E50914)             // Soft red glow tint
val SaribBlueGlowSubtle = Color(0x14E50914)
val SaribGoldRating = Color(0xFFFBBF24)
val SaribAmberGold = Color(0xFFFBBF24)

// Functional Typography Colors
val SaribTextPrimary = Color(0xFFF8FAFC)          // Crisp off-white
val SaribTextSecondary = Color(0xFF9CA3AF)        // Calm muted gray
val SaribTextMuted = Color(0xFF6B7280)            // Soft muted label gray

// Badges
val SaribTop01 = Color(0xFFE50914)
val SaribTop02 = Color(0xFFF59E0B)
val SaribTop03 = Color(0xFFEAB308)
val SaribLiveRed = Color(0xFFEF4444)
val SaribSuccessGreen = Color(0xFF10B981)

// Header & Pill Gradients (Black & Red)
val SaribHeaderGradientStart = Color(0xFF1A0B0E)
val SaribHeaderGradientEnd = Color(0xFF0A0A0D)
val SaribPillGradientStart = Color(0xFF991B1B)
val SaribPillGradientEnd = Color(0xFFE50914)

// Reactive Theme Color Accessors
object AppThemeColors {
    val background: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.background

    val surface: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.surface

    val cardBg: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.surfaceVariant

    val cardBorder: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.outline

    val textPrimary: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.onBackground

    val textSecondary: Color
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.onSurfaceVariant
}
