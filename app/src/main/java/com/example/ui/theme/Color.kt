package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Dark Palette (Cardora Navy & Charcoal Signature)
val DarkBackground = Color(0xFF0B1220)
val DarkSurface = Color(0xFF111C2E)
val DarkSurfaceElevated = Color(0xFF1B293D)
val DarkSurfaceHighest = Color(0xFF24354E)
val DarkTextPrimary = Color(0xFFF1F5F9)
val DarkTextSecondary = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF2B3D57)
val DarkOutlineVariant = Color(0xFF1F2E44)

// Light Palette (Refined Porcelain & Slate)
val LightBackground = Color(0xFFF6F8FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceElevated = Color(0xFFEEF3FA)
val LightSurfaceHighest = Color(0xFFE2EAF5)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF475569)
val LightOutline = Color(0xFFCBD5E1)
val LightOutlineVariant = Color(0xFFE2E8F0)

/**
 * Coordinated theme and card-surface color tokens for a curated AccentPreset.
 */
data class AccentColorTokens(
    val swatch: Color,
    val accentDark: Color,
    val containerDark: Color,
    val onAccentDark: Color,
    val accentLight: Color,
    val containerLight: Color,
    val onAccentLight: Color,
    val gradientStartDark: Color,
    val gradientEndDark: Color,
    val gradientStartLight: Color,
    val gradientEndLight: Color,
    val borderDark: Color,
    val borderLight: Color,
    val hex: String
)

// Existing Preserved Presets — Dark & Light Tokens
val SapphireDark = Color(0xFF60A5FA)
val SapphireDarkContainer = Color(0xFF172E4F)
val OnSapphireDark = Color(0xFF061A36)
val SapphireLight = Color(0xFF2563EB)
val SapphireLightContainer = Color(0xFFDBEAFE)
val OnSapphireLight = Color(0xFFFFFFFF)

val JadeDark = Color(0xFF34D399)
val JadeDarkContainer = Color(0xFF10382C)
val OnJadeDark = Color(0xFF042419)
val JadeLight = Color(0xFF059669)
val JadeLightContainer = Color(0xFFD1FAE5)
val OnJadeLight = Color(0xFFFFFFFF)

val AmethystDark = Color(0xFFA78BFA)
val AmethystDarkContainer = Color(0xFF2D2152)
val OnAmethystDark = Color(0xFF190B3D)
val AmethystLight = Color(0xFF7C3AED)
val AmethystLightContainer = Color(0xFFEDE9FE)
val OnAmethystLight = Color(0xFFFFFFFF)

// Expanded Curated Accent Presets — Dark & Light Tokens (WCAG AA contrast checked)
val ChampagneDark = Color(0xFFD6B879)
val ChampagneDarkContainer = Color(0xFF3A2F17)
val OnChampagneDark = Color(0xFF241B05)
val ChampagneLight = Color(0xFF805D12)
val ChampagneLightContainer = Color(0xFFF6ECCE)
val OnChampagneLight = Color(0xFFFFFFFF)

val TitaniumDark = Color(0xFFA5B1C2)
val TitaniumDarkContainer = Color(0xFF253040)
val OnTitaniumDark = Color(0xFF0F1724)
val TitaniumLight = Color(0xFF475569)
val TitaniumLightContainer = Color(0xFFE5EAF0)
val OnTitaniumLight = Color(0xFFFFFFFF)

val GraphiteDark = Color(0xFF8B9BB2)
val GraphiteDarkContainer = Color(0xFF1E293B)
val OnGraphiteDark = Color(0xFF0B1220)
val GraphiteLight = Color(0xFF4F5E73)
val GraphiteLightContainer = Color(0xFFE2E8F0)
val OnGraphiteLight = Color(0xFFFFFFFF)

val RubyDark = Color(0xFFE46B78)
val RubyDarkContainer = Color(0xFF4A1822)
val OnRubyDark = Color(0xFF2B080F)
val RubyLight = Color(0xFFBE1E3A)
val RubyLightContainer = Color(0xFFFDE4E8)
val OnRubyLight = Color(0xFFFFFFFF)

val CopperDark = Color(0xFFCE9067)
val CopperDarkContainer = Color(0xFF3E2416)
val OnCopperDark = Color(0xFF241108)
val CopperLight = Color(0xFF964B22)
val CopperLightContainer = Color(0xFFF7E5D9)
val OnCopperLight = Color(0xFFFFFFFF)

val RoseDark = Color(0xFFE9A0BD)
val RoseDarkContainer = Color(0xFF441C30)
val OnRoseDark = Color(0xFF290B1A)
val RoseLight = Color(0xFFB0306A)
val RoseLightContainer = Color(0xFFFCE5EF)
val OnRoseLight = Color(0xFFFFFFFF)

val OceanDark = Color(0xFF42C5DC)
val OceanDarkContainer = Color(0xFF0E3744)
val OnOceanDark = Color(0xFF041E26)
val OceanLight = Color(0xFF0E7490)
val OceanLightContainer = Color(0xFFD7F3F8)
val OnOceanLight = Color(0xFFFFFFFF)

val EmeraldDark = Color(0xFF34B582)
val EmeraldDarkContainer = Color(0xFF0E3626)
val OnEmeraldDark = Color(0xFF032115)
val EmeraldLight = Color(0xFF12714C)
val EmeraldLightContainer = Color(0xFFD3F4E4)
val OnEmeraldLight = Color(0xFFFFFFFF)

val IndigoDark = Color(0xFF838BF0)
val IndigoDarkContainer = Color(0xFF212456)
val OnIndigoDark = Color(0xFF0D0F38)
val IndigoLight = Color(0xFF4348C2)
val IndigoLightContainer = Color(0xFFE3E5FC)
val OnIndigoLight = Color(0xFFFFFFFF)

// Semantic Status Colors
val ErrorDark = Color(0xFFF87171)
val ErrorDarkContainer = Color(0xFF451A1A)
val ErrorLight = Color(0xFFDC2626)
val ErrorLightContainer = Color(0xFFFEE2E2)

val WarningDark = Color(0xFFFBBF24)
val WarningLight = Color(0xFFD97706)
