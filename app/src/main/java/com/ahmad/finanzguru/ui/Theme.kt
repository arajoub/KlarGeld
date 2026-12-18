package com.ahmad.finanzguru.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

enum class AppTheme(
    val labelAr: String,
    val dark: Boolean,
    val primary: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val gradient: List<Color>,
) {
    EMERALD_GLASS(
        "زمردي زجاجي", false,
        Color(0xFF0E9F6E), Color(0xFF0EA5A4),
        Color(0xFFF2FAF6), Color(0xFFFFFFFF),
        listOf(Color(0xFF0E9F6E), Color(0xFF14B8A6)),
    ),
    NAVY_NIGHT(
        "ليلي كحلي", true,
        Color(0xFF38BDF8), Color(0xFF818CF8),
        Color(0xFF0B1220), Color(0xFF131E33),
        listOf(Color(0xFF1D4ED8), Color(0xFF38BDF8)),
    ),
    AURORA_VIOLET(
        "بنفسجي أورورا", true,
        Color(0xFFA78BFA), Color(0xFFF472B6),
        Color(0xFF160F2E), Color(0xFF221847),
        listOf(Color(0xFF7C3AED), Color(0xFFEC4899)),
    ),
    PEACH_ROSE(
        "وردي خوخي", false,
        Color(0xFFF43F5E), Color(0xFFFB923C),
        Color(0xFFFFF6F2), Color(0xFFFFFFFF),
        listOf(Color(0xFFF43F5E), Color(0xFFFB923C)),
    ),
    OCEAN(
        "محيطي", false,
        Color(0xFF0284C7), Color(0xFF06B6D4),
        Color(0xFFF0F9FF), Color(0xFFFFFFFF),
        listOf(Color(0xFF0369A1), Color(0xFF22D3EE)),
    ),
    BLACK_GOLD(
        "أسود ذهبي", true,
        Color(0xFFF5C451), Color(0xFFD97706),
        Color(0xFF0A0A0A), Color(0xFF1A1A1A),
        listOf(Color(0xFFB45309), Color(0xFFF5C451)),
    );

    fun colorScheme(): ColorScheme {
        val onBg = if (dark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
        val onSurface = onBg
        val outline = if (dark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.10f)
        return if (dark) {
            darkColorScheme(
                primary = primary,
                onPrimary = Color.Black,
                secondary = secondary,
                background = background,
                onBackground = onBg,
                surface = surface,
                onSurface = onSurface,
                surfaceVariant = surface.copy(alpha = 0.85f),
                onSurfaceVariant = onBg.copy(alpha = 0.75f),
                outline = outline,
                outlineVariant = outline,
                error = Color(0xFFF87171),
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = Color.White,
                secondary = secondary,
                background = background,
                onBackground = onBg,
                surface = surface,
                onSurface = onSurface,
                surfaceVariant = primary.copy(alpha = 0.08f),
                onSurfaceVariant = onBg.copy(alpha = 0.70f),
                outline = outline,
                outlineVariant = outline,
                error = Color(0xFFDC2626),
            )
        }
    }

    fun gradientBrush(): Brush = Brush.linearGradient(gradient)
}

@Composable
fun FinanzguruTheme(theme: AppTheme, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = theme.colorScheme(), content = content)
}
