package com.spark.habittracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.LayoutDirection
import com.spark.habittracker.UserSettingsEntity

data class SparkPalette(
    val background: Color, val surface: Color, val surfaceAlt: Color,
    val accent: Color, val accentLight: Color, val secondary: Color,
    val muted: Color, val foreground: Color
)

val LocalSparkPalette = compositionLocalOf {
    SparkPalette(Color(0xFF090716), Color(0xFF151127), Color(0xFF241A43), Color(0xFF8B45FF), Color(0xFFD6B8FF), Color(0xFF72DDE0), Color(0xFFA9A0C2), Color(0xFFF8F5FF))
}

@Composable
fun SparkTheme(settings: UserSettingsEntity, content: @Composable () -> Unit) {
    val accent = when (settings.accent) {
        "cyan" -> Color(0xFF42DCE8)
        "lime" -> Color(0xFFC5F36A)
        "pink" -> Color(0xFFFF75C8)
        else -> Color(0xFF9A63FF)
    }
    val background = when (settings.theme) {
        "dark" -> Color(0xFF020304)
        "midnight" -> Color(0xFF050A16)
        "neon-blue" -> Color(0xFF030B12)
        "neon-green" -> Color(0xFF050D07)
        "neon-pink" -> Color(0xFF10040C)
        "neon-red" -> Color(0xFF100305)
        "minimal" -> Color(0xFF101820)
        "light" -> Color(0xFFF3F4F8)
        else -> Color(0xFF090716)
    }
    val surface = when (settings.theme) {
        "dark" -> Color(0xFF0A0C0F)
        "midnight" -> Color(0xFF0D1425)
        "neon-blue" -> Color(0xFF071723)
        "neon-green" -> Color(0xFF0B170E)
        "neon-pink" -> Color(0xFF1C0A15)
        "neon-red" -> Color(0xFF1C080B)
        "minimal" -> Color(0xFF1B2731)
        "light" -> Color(0xFFFFFFFF)
        else -> Color(0xFF151127)
    }
    val light = settings.theme == "light"
    val secondary = when (settings.theme) {
        "neon-blue" -> Color(0xFF36CFFF)
        "neon-green" -> Color(0xFF9BFF55)
        "neon-pink" -> Color(0xFFFF63C7)
        "neon-red" -> Color(0xFFFF5268)
        else -> Color(0xFF168A95)
    }
    val palette = SparkPalette(
        background, surface, surface.copy(alpha = 0.92f), accent,
        accent.copy(alpha = 0.75f), secondary,
        if (light) Color(0xFF626575) else Color(0xFFA9A0C2),
        if (light) Color(0xFF171923) else Color(0xFFF8F5FF)
    )
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val layoutDirection = if (language in setOf("fa", "ar", "he", "ur")) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalSparkPalette provides palette, LocalLayoutDirection provides layoutDirection) {
        val colors = if (light) lightColorScheme(
            primary = accent, secondary = palette.secondary, background = background,
            surface = surface, onPrimary = Color.White, onBackground = palette.foreground, onSurface = palette.foreground
        ) else darkColorScheme(
            primary = accent, secondary = palette.secondary, background = background,
            surface = surface, onPrimary = Color.Black, onBackground = palette.foreground, onSurface = palette.foreground
        )
        MaterialTheme(colorScheme = colors, content = content)
    }
}
