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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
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

private val EmeraldLightColorScheme = lightColorScheme(
    primary = Color(0xFF047857),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF022C22),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    background = Color(0xFFF6FAF8),
    onBackground = InkDark,
    surface = Color(0xFFF6FAF8),
    onSurface = InkDark,
    surfaceVariant = Color(0xFFE8F1ED),
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F7F4),
    surfaceContainer = Color(0xFFE8F1ED),
    surfaceContainerHigh = Color(0xFFDEECE6),
    surfaceContainerHighest = Color(0xFFD4E5DE),
    outline = Color(0xFF8AA49A),
    outlineVariant = Color(0xFFC9DDD5)
)

private val EmeraldDarkColorScheme = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF022C22),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF062538),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFFA78BFA),
    onTertiary = Color(0xFF1E1B4B),
    background = Color(0xFF090E0C),
    onBackground = Color(0xFFE6F4EE),
    surface = Color(0xFF090E0C),
    onSurface = Color(0xFFE6F4EE),
    surfaceVariant = Color(0xFF111A16),
    onSurfaceVariant = Color(0xFF94ABA1),
    surfaceContainerLowest = Color(0xFF060A08),
    surfaceContainerLow = Color(0xFF0D1411),
    surfaceContainer = Color(0xFF111A16),
    surfaceContainerHigh = Color(0xFF18241F),
    surfaceContainerHighest = Color(0xFF1F2F29),
    outline = Color(0xFF334A41),
    outlineVariant = Color(0xFF21312B)
)

private val VioletLightColorScheme = lightColorScheme(
    primary = Color(0xFF6D28D9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF172554),
    background = Color(0xFFF8F7FC),
    onBackground = InkDark,
    surface = Color(0xFFF8F7FC),
    onSurface = InkDark,
    surfaceVariant = Color(0xFFEEEBF7),
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF4F2FA),
    surfaceContainer = Color(0xFFEEEBF7),
    surfaceContainerHigh = Color(0xFFE5E0F3),
    surfaceContainerHighest = Color(0xFFDBD4EE),
    outline = Color(0xFF978EAF),
    outlineVariant = Color(0xFFD2CCE1)
)

private val VioletDarkColorScheme = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF1E1042),
    primaryContainer = Color(0xFF3B1E78),
    onPrimaryContainer = Color(0xFFDDD6FE),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF0B2545),
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Color(0xFFBFDBFE),
    background = Color(0xFF0B0A12),
    onBackground = Color(0xFFEDE9FE),
    surface = Color(0xFF0B0A12),
    onSurface = Color(0xFFEDE9FE),
    surfaceVariant = Color(0xFF151324),
    onSurfaceVariant = Color(0xFFA5A0BD),
    surfaceContainerLowest = Color(0xFF07060C),
    surfaceContainerLow = Color(0xFF100E1B),
    surfaceContainer = Color(0xFF151324),
    surfaceContainerHigh = Color(0xFF1E1B31),
    surfaceContainerHighest = Color(0xFF28243F),
    outline = Color(0xFF3B355B),
    outlineVariant = Color(0xFF26223B)
)

private val AmberLightColorScheme = lightColorScheme(
    primary = Color(0xFFB45309),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF451A03),
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    background = Color(0xFFFAF8F5),
    onBackground = InkDark,
    surface = Color(0xFFFAF8F5),
    onSurface = InkDark,
    surfaceVariant = Color(0xFFF1ECE4),
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F2EC),
    surfaceContainer = Color(0xFFF1ECE4),
    surfaceContainerHigh = Color(0xFFE9E2D8),
    surfaceContainerHighest = Color(0xFFE0D7CA),
    outline = Color(0xFFA89C8A),
    outlineVariant = Color(0xFFDCD3C5)
)

private val AmberDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFBBF24),
    onPrimary = Color(0xFF3B2200),
    primaryContainer = Color(0xFF78350F),
    onPrimaryContainer = Color(0xFFFDE68A),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFF99F6E4),
    background = Color(0xFF0E0C09),
    onBackground = Color(0xFFFBF3E4),
    surface = Color(0xFF0E0C09),
    onSurface = Color(0xFFFBF3E4),
    surfaceVariant = Color(0xFF191510),
    onSurfaceVariant = Color(0xFFB3A694),
    surfaceContainerLowest = Color(0xFF090806),
    surfaceContainerLow = Color(0xFF14110C),
    surfaceContainer = Color(0xFF191510),
    surfaceContainerHigh = Color(0xFF231D16),
    surfaceContainerHighest = Color(0xFF2E271E),
    outline = Color(0xFF473C2D),
    outlineVariant = Color(0xFF2E271E)
)

private val TideLightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF164E63),
    background = Color(0xFFF4F9FC),
    onBackground = InkDark,
    surface = Color(0xFFF4F9FC),
    onSurface = InkDark,
    surfaceVariant = Color(0xFFE6F1F7),
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFEDF5FA),
    surfaceContainer = Color(0xFFE6F1F7),
    surfaceContainerHigh = Color(0xFFDAECF5),
    surfaceContainerHighest = Color(0xFFCEE5F0),
    outline = Color(0xFF8AA8BA),
    outlineVariant = Color(0xFFC8DCE8)
)

private val TideDarkColorScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF082F49),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = Color(0xFF22D3EE),
    onSecondary = Color(0xFF083344),
    secondaryContainer = Color(0xFF155E75),
    onSecondaryContainer = Color(0xFFA5F3FC),
    background = Color(0xFF06131C),
    onBackground = Color(0xFFE0F2FE),
    surface = Color(0xFF06131C),
    onSurface = Color(0xFFE0F2FE),
    surfaceVariant = Color(0xFF0B1F2D),
    onSurfaceVariant = Color(0xFF8DB4C9),
    surfaceContainerLowest = Color(0xFF040D14),
    surfaceContainerLow = Color(0xFF081925),
    surfaceContainer = Color(0xFF0B1F2D),
    surfaceContainerHigh = Color(0xFF102A3C),
    surfaceContainerHighest = Color(0xFF17364B),
    outline = Color(0xFF27506B),
    outlineVariant = Color(0xFF153447)
)

private val ForestLightColorScheme = lightColorScheme(
    primary = Color(0xFF166534),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCFCE7),
    onPrimaryContainer = Color(0xFF14532D),
    secondary = Color(0xFF4D7C0F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECFCCB),
    onSecondaryContainer = Color(0xFF365314),
    background = Color(0xFFF6F9F6),
    onBackground = InkDark,
    surface = Color(0xFFF6F9F6),
    onSurface = InkDark,
    surfaceVariant = Color(0xFFE9F0E9),
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFEEF4EE),
    surfaceContainer = Color(0xFFE9F0E9),
    surfaceContainerHigh = Color(0xFFDFE9DF),
    surfaceContainerHighest = Color(0xFFD4E2D5),
    outline = Color(0xFF8FA691),
    outlineVariant = Color(0xFFCAD8CB)
)

private val ForestDarkColorScheme = darkColorScheme(
    primary = Color(0xFF4ADE80),
    onPrimary = Color(0xFF052E16),
    primaryContainer = Color(0xFF14532D),
    onPrimaryContainer = Color(0xFFBBF7D0),
    secondary = Color(0xFFA3E635),
    onSecondary = Color(0xFF1A2E05),
    secondaryContainer = Color(0xFF365314),
    onSecondaryContainer = Color(0xFFD9F99D),
    background = Color(0xFF08110B),
    onBackground = Color(0xFFE4F5E8),
    surface = Color(0xFF08110B),
    onSurface = Color(0xFFE4F5E8),
    surfaceVariant = Color(0xFF101F15),
    onSurfaceVariant = Color(0xFF93B39B),
    surfaceContainerLowest = Color(0xFF050B07),
    surfaceContainerLow = Color(0xFF0C1810),
    surfaceContainer = Color(0xFF101F15),
    surfaceContainerHigh = Color(0xFF172B1E),
    surfaceContainerHighest = Color(0xFF1F3827),
    outline = Color(0xFF2D543A),
    outlineVariant = Color(0xFF1C3524)
)

private val SunsetLightColorScheme = lightColorScheme(
    primary = Color(0xFFE11D48),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4E6),
    onPrimaryContainer = Color(0xFF881337),
    secondary = Color(0xFFEA580C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEDD5),
    onSecondaryContainer = Color(0xFF7C2D12),
    background = Color(0xFFFFF8F6),
    onBackground = InkDark,
    surface = Color(0xFFFFF8F6),
    onSurface = InkDark,
    surfaceVariant = Color(0xFFFBECE8),
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFCF2EF),
    surfaceContainer = Color(0xFFFBECE8),
    surfaceContainerHigh = Color(0xFFF5E1DC),
    surfaceContainerHighest = Color(0xFFEDD4CE),
    outline = Color(0xFFB8958E),
    outlineVariant = Color(0xFFE5CCC6)
)

private val SunsetDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFB7185),
    onPrimary = Color(0xFF4C0519),
    primaryContainer = Color(0xFF881337),
    onPrimaryContainer = Color(0xFFFECDD3),
    secondary = Color(0xFFFB923C),
    onSecondary = Color(0xFF431407),
    secondaryContainer = Color(0xFF7C2D12),
    onSecondaryContainer = Color(0xFFFED7AA),
    background = Color(0xFF14090B),
    onBackground = Color(0xFFFCE9EC),
    surface = Color(0xFF14090B),
    onSurface = Color(0xFFFCE9EC),
    surfaceVariant = Color(0xFF221014),
    onSurfaceVariant = Color(0xFFBE9AA2),
    surfaceContainerLowest = Color(0xFF0D0507),
    surfaceContainerLow = Color(0xFF1B0D10),
    surfaceContainer = Color(0xFF221014),
    surfaceContainerHigh = Color(0xFF2E161C),
    surfaceContainerHighest = Color(0xFF3A1D24),
    outline = Color(0xFF5A2E38),
    outlineVariant = Color(0xFF3B1D24)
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
    uiScale: Float = 1.0f,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        accentStyle == AccentStyle.TEAL -> if (darkTheme) TealDarkColorScheme else TealLightColorScheme
        accentStyle == AccentStyle.EMERALD -> if (darkTheme) EmeraldDarkColorScheme else EmeraldLightColorScheme
        accentStyle == AccentStyle.VIOLET -> if (darkTheme) VioletDarkColorScheme else VioletLightColorScheme
        accentStyle == AccentStyle.AMBER -> if (darkTheme) AmberDarkColorScheme else AmberLightColorScheme
        accentStyle == AccentStyle.TIDE -> if (darkTheme) TideDarkColorScheme else TideLightColorScheme
        accentStyle == AccentStyle.FOREST -> if (darkTheme) ForestDarkColorScheme else ForestLightColorScheme
        accentStyle == AccentStyle.SUNSET -> if (darkTheme) SunsetDarkColorScheme else SunsetLightColorScheme
        else -> if (darkTheme) ObsidianDarkColorScheme else ObsidianLightColorScheme
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * uiScale.coerceIn(0.85f, 1.25f))
    )

    CompositionLocalProvider(
        LocalAccentStyle provides accentStyle,
        LocalDensity provides scaledDensity
    ) {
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

    val emeraldCtaColors = listOf(Color(0xFF059669), Color(0xFF0EA5E9))
    val violetCtaColors = listOf(Color(0xFF7C3AED), Color(0xFF2563EB))
    val amberCtaColors = listOf(Color(0xFFD97706), Color(0xFFEA580C))
    val tideCtaColors = listOf(Color(0xFF0284C7), Color(0xFF06B6D4))
    val forestCtaColors = listOf(Color(0xFF15803D), Color(0xFF65A30D))
    val sunsetCtaColors = listOf(Color(0xFFE11D48), Color(0xFFEA580C))

    @Composable
    fun ctaBrush(): Brush {
        val style = LocalAccentStyle.current
        val colors = when (style) {
            AccentStyle.TEAL -> tealCtaColors
            AccentStyle.EMERALD -> emeraldCtaColors
            AccentStyle.VIOLET -> violetCtaColors
            AccentStyle.AMBER -> amberCtaColors
            AccentStyle.TIDE -> tideCtaColors
            AccentStyle.FOREST -> forestCtaColors
            AccentStyle.SUNSET -> sunsetCtaColors
            AccentStyle.OBSIDIAN -> obsidianCtaColors
        }
        return Brush.horizontalGradient(colors)
    }
}
