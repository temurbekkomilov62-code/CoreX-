package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.AccentStyle

private val ObsidianLightColorScheme = lightColorScheme(
    primary = ObsidianAccentPrimary,
    onPrimary = Color.White,
    primaryContainer = ObsidianAccentContainer,
    onPrimaryContainer = ObsidianAccentOnContainer,
    secondary = ObsidianCyan,
    onSecondary = Color.White,
    secondaryContainer = ObsidianCyanContainer,
    onSecondaryContainer = ObsidianCyanOnContainer,
    tertiary = ObsidianViolet,
    onTertiary = Color.White,
    tertiaryContainer = ObsidianVioletContainer,
    onTertiaryContainer = ObsidianVioletOnContainer,
    background = LightBg,
    onBackground = InkDark,
    surface = LightBg,
    onSurface = InkDark,
    surfaceVariant = LightSurfaceLow,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceLow,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineSubtle,
    error = ErrorLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val ObsidianDarkColorScheme = darkColorScheme(
    primary = ObsidianPrimaryDark,
    onPrimary = OnObsidianPrimaryDark,
    primaryContainer = ObsidianContainerDark,
    onPrimaryContainer = ObsidianOnContainerDark,
    secondary = TealPrimaryDark,
    onSecondary = OnTealPrimaryDark,
    secondaryContainer = TealContainerDark,
    onSecondaryContainer = TealOnContainerDark,
    tertiary = VioletDark,
    onTertiary = Color(0xFF190C3D),
    tertiaryContainer = VioletContainerDark,
    onTertiaryContainer = VioletOnContainerDark,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = ObsidianBg,
    onSurface = IvoryText,
    surfaceVariant = ObsidianSurface,
    onSurfaceVariant = IvoryMuted,
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val TealLightColorScheme = lightColorScheme(
    primary = TealAccentPrimary,
    onPrimary = Color.White,
    primaryContainer = TealAccentContainer,
    onPrimaryContainer = TealAccentOnContainer,
    secondary = TealSecondaryCyan,
    onSecondary = Color.White,
    secondaryContainer = TealSecondaryContainer,
    onSecondaryContainer = TealSecondaryOnContainer,
    tertiary = ObsidianViolet,
    onTertiary = Color.White,
    tertiaryContainer = ObsidianVioletContainer,
    onTertiaryContainer = ObsidianVioletOnContainer,
    background = LightBg,
    onBackground = InkDark,
    surface = LightBg,
    onSurface = InkDark,
    surfaceVariant = LightSurfaceLow,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceLow,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineSubtle,
    error = ErrorLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val TealDarkColorScheme = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = OnTealPrimaryDark,
    primaryContainer = TealContainerDark,
    onPrimaryContainer = TealOnContainerDark,
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF062538),
    secondaryContainer = Color(0xFF0D3D59),
    onSecondaryContainer = Color(0xFFC7EBFE),
    tertiary = VioletDark,
    onTertiary = Color(0xFF190C3D),
    tertiaryContainer = VioletContainerDark,
    onTertiaryContainer = VioletOnContainerDark,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = ObsidianBg,
    onSurface = IvoryText,
    surfaceVariant = ObsidianSurface,
    onSurfaceVariant = IvoryMuted,
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = ObsidianSurfaceLow,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

val ZiyoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalAccentStyle = staticCompositionLocalOf { AccentStyle.OBSIDIAN }

@Composable
fun ZiyoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentStyle: AccentStyle = AccentStyle.OBSIDIAN,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        accentStyle == AccentStyle.TEAL -> if (darkTheme) TealDarkColorScheme else TealLightColorScheme
        else -> if (darkTheme) ObsidianDarkColorScheme else ObsidianLightColorScheme
    }

    CompositionLocalProvider(LocalAccentStyle provides accentStyle) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZiyoTypography,
            shapes = ZiyoShapes,
            content = content
        )
    }
}

object CoreXBrandTokens {
    val sparkGradient = listOf(
        SparkTerracotta,
        SparkTeal,
        SparkViolet
    )

    val obsidianCtaColors = listOf(
        SparkTerracotta,
        SparkViolet
    )

    val tealCtaColors = listOf(
        TealAccentPrimary,
        SparkCyan
    )

    @Composable
    fun ctaBrush(): Brush {
        val style = LocalAccentStyle.current
        val colors = if (style == AccentStyle.TEAL) tealCtaColors else obsidianCtaColors
        return Brush.horizontalGradient(colors)
    }
}
