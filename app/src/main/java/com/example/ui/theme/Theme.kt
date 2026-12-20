package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AccentPreset
import com.example.model.AppThemeMode

val CardoraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun AccentPreset.tokens(): AccentColorTokens = when (this) {
    AccentPreset.SAPPHIRE -> AccentColorTokens(
        swatch = Color(0xFF79ADFF),
        accentDark = SapphireDark,
        containerDark = SapphireDarkContainer,
        onAccentDark = OnSapphireDark,
        accentLight = SapphireLight,
        containerLight = SapphireLightContainer,
        onAccentLight = OnSapphireLight,
        gradientStartDark = Color(0xFF152540),
        gradientEndDark = Color(0xFF0C1526),
        gradientStartLight = Color(0xFFDBEAFE),
        gradientEndLight = Color(0xFFEFF6FF),
        borderDark = SapphireDark.copy(alpha = 0.42f),
        borderLight = SapphireLight.copy(alpha = 0.30f),
        hex = "#60A5FA"
    )
    AccentPreset.JADE -> AccentColorTokens(
        swatch = Color(0xFF62D5A4),
        accentDark = JadeDark,
        containerDark = JadeDarkContainer,
        onAccentDark = OnJadeDark,
        accentLight = JadeLight,
        containerLight = JadeLightContainer,
        onAccentLight = OnJadeLight,
        gradientStartDark = Color(0xFF112D27),
        gradientEndDark = Color(0xFF0A1916),
        gradientStartLight = Color(0xFFD1FAE5),
        gradientEndLight = Color(0xFFECFDF5),
        borderDark = JadeDark.copy(alpha = 0.42f),
        borderLight = JadeLight.copy(alpha = 0.30f),
        hex = "#34D399"
    )
    AccentPreset.AMETHYST -> AccentColorTokens(
        swatch = Color(0xFFB69AF9),
        accentDark = AmethystDark,
        containerDark = AmethystDarkContainer,
        onAccentDark = OnAmethystDark,
        accentLight = AmethystLight,
        containerLight = AmethystLightContainer,
        onAccentLight = OnAmethystLight,
        gradientStartDark = Color(0xFF231B3E),
        gradientEndDark = Color(0xFF120F24),
        gradientStartLight = Color(0xFFEDE9FE),
        gradientEndLight = Color(0xFFF5F3FF),
        borderDark = AmethystDark.copy(alpha = 0.42f),
        borderLight = AmethystLight.copy(alpha = 0.30f),
        hex = "#A78BFA"
    )
    AccentPreset.CHAMPAGNE -> AccentColorTokens(
        swatch = Color(0xFFD6B879),
        accentDark = ChampagneDark,
        containerDark = ChampagneDarkContainer,
        onAccentDark = OnChampagneDark,
        accentLight = ChampagneLight,
        containerLight = ChampagneLightContainer,
        onAccentLight = OnChampagneLight,
        gradientStartDark = Color(0xFF2D2514),
        gradientEndDark = Color(0xFF16130C),
        gradientStartLight = Color(0xFFF6ECCE),
        gradientEndLight = Color(0xFFFCF8EC),
        borderDark = ChampagneDark.copy(alpha = 0.42f),
        borderLight = ChampagneLight.copy(alpha = 0.30f),
        hex = "#D6B879"
    )
    AccentPreset.TITANIUM -> AccentColorTokens(
        swatch = Color(0xFFA5B1C2),
        accentDark = TitaniumDark,
        containerDark = TitaniumDarkContainer,
        onAccentDark = OnTitaniumDark,
        accentLight = TitaniumLight,
        containerLight = TitaniumLightContainer,
        onAccentLight = OnTitaniumLight,
        gradientStartDark = Color(0xFF1E2633),
        gradientEndDark = Color(0xFF10151E),
        gradientStartLight = Color(0xFFE5EAF0),
        gradientEndLight = Color(0xFFF4F7FA),
        borderDark = TitaniumDark.copy(alpha = 0.42f),
        borderLight = TitaniumLight.copy(alpha = 0.30f),
        hex = "#A5B1C2"
    )
    AccentPreset.GRAPHITE -> AccentColorTokens(
        swatch = Color(0xFF64748B),
        accentDark = GraphiteDark,
        containerDark = GraphiteDarkContainer,
        onAccentDark = OnGraphiteDark,
        accentLight = GraphiteLight,
        containerLight = GraphiteLightContainer,
        onAccentLight = OnGraphiteLight,
        gradientStartDark = Color(0xFF1B2432),
        gradientEndDark = Color(0xFF0E141D),
        gradientStartLight = Color(0xFFE2E8F0),
        gradientEndLight = Color(0xFFF1F5F9),
        borderDark = GraphiteDark.copy(alpha = 0.42f),
        borderLight = GraphiteLight.copy(alpha = 0.30f),
        hex = "#64748B"
    )
    AccentPreset.RUBY -> AccentColorTokens(
        swatch = Color(0xFFE46B78),
        accentDark = RubyDark,
        containerDark = RubyDarkContainer,
        onAccentDark = OnRubyDark,
        accentLight = RubyLight,
        containerLight = RubyLightContainer,
        onAccentLight = OnRubyLight,
        gradientStartDark = Color(0xFF371720),
        gradientEndDark = Color(0xFF1B0D12),
        gradientStartLight = Color(0xFFFDE4E8),
        gradientEndLight = Color(0xFFFFF3F5),
        borderDark = RubyDark.copy(alpha = 0.42f),
        borderLight = RubyLight.copy(alpha = 0.30f),
        hex = "#E46B78"
    )
    AccentPreset.COPPER -> AccentColorTokens(
        swatch = Color(0xFFCE9067),
        accentDark = CopperDark,
        containerDark = CopperDarkContainer,
        onAccentDark = OnCopperDark,
        accentLight = CopperLight,
        containerLight = CopperLightContainer,
        onAccentLight = OnCopperLight,
        gradientStartDark = Color(0xFF311E14),
        gradientEndDark = Color(0xFF18100B),
        gradientStartLight = Color(0xFFF7E5D9),
        gradientEndLight = Color(0xFFFDF5F0),
        borderDark = CopperDark.copy(alpha = 0.42f),
        borderLight = CopperLight.copy(alpha = 0.30f),
        hex = "#CE9067"
    )
    AccentPreset.ROSE -> AccentColorTokens(
        swatch = Color(0xFFE9A0BD),
        accentDark = RoseDark,
        containerDark = RoseDarkContainer,
        onAccentDark = OnRoseDark,
        accentLight = RoseLight,
        containerLight = RoseLightContainer,
        onAccentLight = OnRoseLight,
        gradientStartDark = Color(0xFF331828),
        gradientEndDark = Color(0xFF1A0D15),
        gradientStartLight = Color(0xFFFCE5EF),
        gradientEndLight = Color(0xFFFFF3F8),
        borderDark = RoseDark.copy(alpha = 0.42f),
        borderLight = RoseLight.copy(alpha = 0.30f),
        hex = "#E9A0BD"
    )
    AccentPreset.OCEAN -> AccentColorTokens(
        swatch = Color(0xFF42C5DC),
        accentDark = OceanDark,
        containerDark = OceanDarkContainer,
        onAccentDark = OnOceanDark,
        accentLight = OceanLight,
        containerLight = OceanLightContainer,
        onAccentLight = OnOceanLight,
        gradientStartDark = Color(0xFF102A36),
        gradientEndDark = Color(0xFF0A161E),
        gradientStartLight = Color(0xFFD7F3F8),
        gradientEndLight = Color(0xFFEEFAFC),
        borderDark = OceanDark.copy(alpha = 0.42f),
        borderLight = OceanLight.copy(alpha = 0.30f),
        hex = "#42C5DC"
    )
    AccentPreset.EMERALD -> AccentColorTokens(
        swatch = Color(0xFF299E70),
        accentDark = EmeraldDark,
        containerDark = EmeraldDarkContainer,
        onAccentDark = OnEmeraldDark,
        accentLight = EmeraldLight,
        containerLight = EmeraldLightContainer,
        onAccentLight = OnEmeraldLight,
        gradientStartDark = Color(0xFF102B21),
        gradientEndDark = Color(0xFF0A1813),
        gradientStartLight = Color(0xFFD3F4E4),
        gradientEndLight = Color(0xFFEDFBF4),
        borderDark = EmeraldDark.copy(alpha = 0.42f),
        borderLight = EmeraldLight.copy(alpha = 0.30f),
        hex = "#299E70"
    )
    AccentPreset.INDIGO -> AccentColorTokens(
        swatch = Color(0xFF747CE8),
        accentDark = IndigoDark,
        containerDark = IndigoDarkContainer,
        onAccentDark = OnIndigoDark,
        accentLight = IndigoLight,
        containerLight = IndigoLightContainer,
        onAccentLight = OnIndigoLight,
        gradientStartDark = Color(0xFF191D42),
        gradientEndDark = Color(0xFF0E1024),
        gradientStartLight = Color(0xFFE3E5FC),
        gradientEndLight = Color(0xFFF3F4FE),
        borderDark = IndigoDark.copy(alpha = 0.42f),
        borderLight = IndigoLight.copy(alpha = 0.30f),
        hex = "#747CE8"
    )
}

fun AccentPreset.swatchColor(): Color = tokens().swatch

fun AccentPreset.accentColor(isDark: Boolean): Color {
    val t = tokens()
    return if (isDark) t.accentDark else t.accentLight
}

fun AccentPreset.accentContainer(isDark: Boolean): Color {
    val t = tokens()
    return if (isDark) t.containerDark else t.containerLight
}

fun AccentPreset.onAccentColor(isDark: Boolean): Color {
    val t = tokens()
    return if (isDark) t.onAccentDark else t.onAccentLight
}

fun AccentPreset.cardGradientColors(isDark: Boolean): List<Color> {
    val t = tokens()
    return if (isDark) {
        listOf(t.gradientStartDark, t.gradientEndDark)
    } else {
        listOf(t.gradientStartLight, t.gradientEndLight)
    }
}

fun AccentPreset.cardBorderColor(isDark: Boolean): Color {
    val t = tokens()
    return if (isDark) t.borderDark else t.borderLight
}

fun AccentPreset.hexString(): String = tokens().hex

fun buildCardoraColorScheme(isDark: Boolean, accent: AccentPreset): ColorScheme {
    val primary = accent.accentColor(isDark)
    val onPrimary = accent.onAccentColor(isDark)
    val primaryContainer = accent.accentContainer(isDark)
    val onPrimaryContainer = if (isDark) DarkTextPrimary else LightTextPrimary

    return if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = primary,
            onSecondary = onPrimary,
            secondaryContainer = primaryContainer,
            onSecondaryContainer = onPrimaryContainer,
            tertiary = AmethystDark,
            onTertiary = OnAmethystDark,
            tertiaryContainer = AmethystDarkContainer,
            onTertiaryContainer = DarkTextPrimary,
            background = DarkBackground,
            onBackground = DarkTextPrimary,
            surface = DarkSurface,
            onSurface = DarkTextPrimary,
            surfaceVariant = DarkSurfaceElevated,
            onSurfaceVariant = DarkTextSecondary,
            surfaceContainerLowest = DarkBackground,
            surfaceContainerLow = DarkSurface,
            surfaceContainer = DarkSurface,
            surfaceContainerHigh = DarkSurfaceElevated,
            surfaceContainerHighest = DarkSurfaceHighest,
            outline = DarkOutline,
            outlineVariant = DarkOutlineVariant,
            error = ErrorDark,
            onError = Color(0xFF2B0707),
            errorContainer = ErrorDarkContainer,
            onErrorContainer = Color(0xFFFECACA)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = primary,
            onSecondary = onPrimary,
            secondaryContainer = primaryContainer,
            onSecondaryContainer = onPrimaryContainer,
            tertiary = AmethystLight,
            onTertiary = OnAmethystLight,
            tertiaryContainer = AmethystLightContainer,
            onTertiaryContainer = LightTextPrimary,
            background = LightBackground,
            onBackground = LightTextPrimary,
            surface = LightSurface,
            onSurface = LightTextPrimary,
            surfaceVariant = LightSurfaceElevated,
            onSurfaceVariant = LightTextSecondary,
            surfaceContainerLowest = LightSurface,
            surfaceContainerLow = LightBackground,
            surfaceContainer = LightSurface,
            surfaceContainerHigh = LightSurfaceElevated,
            surfaceContainerHighest = LightSurfaceHighest,
            outline = LightOutline,
            outlineVariant = LightOutlineVariant,
            error = ErrorLight,
            onError = Color.White,
            errorContainer = ErrorLightContainer,
            onErrorContainer = Color(0xFF7F1D1D)
        )
    }
}

@Composable
fun CardoraTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    accentPreset: AccentPreset = AccentPreset.SAPPHIRE,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    MaterialTheme(
        colorScheme = buildCardoraColorScheme(isDark = isDark, accent = accentPreset),
        typography = CardoraTypography,
        shapes = CardoraShapes,
        content = content
    )
}
