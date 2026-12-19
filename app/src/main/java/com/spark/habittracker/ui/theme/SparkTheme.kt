package com.spark.habittracker.ui.theme

import android.animation.ValueAnimator

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spark.habittracker.UserSettingsEntity

/** Centralized exact-size tokens used by the Compose UI. */
object SparkDimensions {
    val dp0 = 0.dp
    val dp1 = 1.dp
    val dp1_5 = 1.5.dp
    val dp2 = 2.dp
    val dp3 = 3.dp
    val dp4 = 4.dp
    val dp5 = 5.dp
    val dp6 = 6.dp
    val dp7 = 7.dp
    val dp8 = 8.dp
    val dp9 = 9.dp
    val dp10 = 10.dp
    val dp11 = 11.dp
    val dp12 = 12.dp
    val dp13 = 13.dp
    val dp14 = 14.dp
    val dp15 = 15.dp
    val dp16 = 16.dp
    val dp17 = 17.dp
    val dp18 = 18.dp
    val dp20 = 20.dp
    val dp22 = 22.dp
    val dp24 = 24.dp
    val dp26 = 26.dp
    val dp27 = 27.dp
    val dp28 = 28.dp
    val dp34 = 34.dp
    val dp36 = 36.dp
    val dp38 = 38.dp
    val dp42 = 42.dp
    val dp116 = 116.dp
    val dp150 = 150.dp
    val dp220 = 220.dp
    val sp2 = 2.sp
    val sp10 = 10.sp
    val sp11 = 11.sp
    val sp12 = 12.sp
    val sp13 = 13.sp
    val sp16 = 16.sp
    val sp17 = 17.sp
    val sp18 = 18.sp
    val sp19 = 19.sp
    val sp20 = 20.sp
    val sp21 = 21.sp
    val sp22 = 22.sp
    val sp25 = 25.sp
    val sp27 = 27.sp
    val sp32 = 32.sp
    val sp52 = 52.sp
}

/** Shared visual tokens for consistent screens and themes. */
object SparkSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val page = 16.dp
    val cardGap = 14.dp
    val navBarHeight = 64.dp
    val iconSmall = 18.dp
    val iconMedium = 22.dp
    val iconLarge = 32.dp
}

object SparkCorners {
    val extraSmall = RoundedCornerShape(10.dp)
    val small = RoundedCornerShape(12.dp)
    val compact = RoundedCornerShape(14.dp)
    val smallCard = RoundedCornerShape(15.dp)
    val medium = RoundedCornerShape(16.dp)
    val card = RoundedCornerShape(18.dp)
    val large = RoundedCornerShape(20.dp)
    val hero = RoundedCornerShape(22.dp)
    val extraLarge = RoundedCornerShape(24.dp)
    val oversized = RoundedCornerShape(26.dp)
    val pill = RoundedCornerShape(50)
}

object SparkMotion {
    const val pressMillis = 160
    const val fastMillis = 180
    const val standardMillis = 240
    const val slowMillis = 320
    const val progressMillis = 360
    const val celebrationMillis = 360
}

object SparkElevation {
    val card = 2.dp
    val raised = 6.dp
    val overlay = 12.dp
}

data class SparkPalette(
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val accent: Color,
    val accentLight: Color,
    val secondary: Color,
    val muted: Color,
    val foreground: Color,
    val cardGradientStart: Color,
    val cardGradientEnd: Color,
    val border: Color,
    val success: Color,
    val progressTrack: Color
)

val LocalSparkMotionEnabled = compositionLocalOf { true }

val LocalSparkPalette = compositionLocalOf {
    SparkPalette(
        background = Color(0xFF090716),
        surface = Color(0xFF151127),
        surfaceAlt = Color(0xFF241A43),
        accent = Color(0xFF8B45FF),
        accentLight = Color(0xFFD6B8FF),
        secondary = Color(0xFF72DDE0),
        muted = Color(0xFFA9A0C2),
        foreground = Color(0xFFF8F5FF),
        cardGradientStart = Color(0xFF241644),
        cardGradientEnd = Color(0xFF17112D),
        border = Color(0x337F70A8),
        success = Color(0xFF62D6A5),
        progressTrack = Color(0xFF241A43)
    )
}

@Composable
fun SparkTheme(settings: UserSettingsEntity, content: @Composable () -> Unit) {
    val light = settings.theme == "light"
    val accent = when (settings.accent) {
        "cyan" -> Color(0xFF18A9B8)
        "lime" -> Color(0xFF78A92E)
        "pink" -> Color(0xFFC04491)
        else -> Color(0xFF8050D8)
    }
    val background = when (settings.theme) {
        "dark" -> Color(0xFF020304)
        "midnight" -> Color(0xFF050A16)
        "neon-blue" -> Color(0xFF030B12)
        "neon-green" -> Color(0xFF050D07)
        "neon-pink" -> Color(0xFF10040C)
        "neon-red" -> Color(0xFF100305)
        "minimal" -> Color(0xFF101820)
        "light" -> Color(0xFFF4F5FA)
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
    val secondary = when (settings.theme) {
        "neon-blue" -> Color(0xFF36CFFF)
        "neon-green" -> Color(0xFF9BFF55)
        "neon-pink" -> Color(0xFFFF63C7)
        "neon-red" -> Color(0xFFFF5268)
        else -> if (light) Color(0xFF147C85) else Color(0xFF168A95)
    }
    val foreground = if (light) Color(0xFF171923) else Color(0xFFF8F5FF)
    val muted = if (light) Color(0xFF626575) else Color(0xFFA9A0C2)
    val surfaceAlt = if (light) Color(0xFFE8EAF2) else surface.copy(alpha = 0.92f)
    val palette = SparkPalette(
        background = background,
        surface = surface,
        surfaceAlt = surfaceAlt,
        accent = accent,
        accentLight = if (light) accent.copy(alpha = 0.9f) else accent.copy(alpha = 0.75f),
        secondary = secondary,
        muted = muted,
        foreground = foreground,
        cardGradientStart = if (light) Color(0xFFECE7F8) else accent.copy(alpha = 0.20f),
        cardGradientEnd = if (light) Color(0xFFF9F8FC) else surface,
        border = if (light) Color(0xFFD8D9E2) else Color(0x337F70A8),
        success = if (light) Color(0xFF167A55) else Color(0xFF62D6A5),
        progressTrack = if (light) Color(0xFFE1E3EA) else surfaceAlt
    )
    val language = LocalConfiguration.current.locales[0]?.language.orEmpty()
    val layoutDirection = if (language in setOf("fa", "ar", "he", "ur")) LayoutDirection.Rtl else LayoutDirection.Ltr
    val typography = Typography().copy(
        headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp),
        headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 32.sp),
        titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
        titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
        bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp)
    )
    val shapes = Shapes(
        small = SparkCorners.small,
        medium = SparkCorners.medium,
        large = SparkCorners.large,
        extraLarge = SparkCorners.extraLarge
    )
    CompositionLocalProvider(
        LocalSparkPalette provides palette,
        LocalSparkMotionEnabled provides (!settings.reducedMotion && ValueAnimator.areAnimatorsEnabled()),
        LocalLayoutDirection provides layoutDirection
    ) {
        val colors = if (light) lightColorScheme(
            primary = accent, secondary = palette.secondary, background = background,
            surface = surface, onPrimary = Color.White, onBackground = palette.foreground,
            onSurface = palette.foreground, surfaceVariant = surfaceAlt, onSurfaceVariant = muted
        ) else darkColorScheme(
            primary = accent, secondary = palette.secondary, background = background,
            surface = surface, onPrimary = Color.White, onBackground = palette.foreground,
            onSurface = palette.foreground, surfaceVariant = surfaceAlt, onSurfaceVariant = muted
        )
        MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, content = content)
    }
}
