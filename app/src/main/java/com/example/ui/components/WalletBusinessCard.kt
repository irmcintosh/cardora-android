package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.BusinessCardProfile
import com.example.model.CardStyle
import com.example.ui.theme.CormorantGaramond
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.accentColor
import com.example.ui.theme.accentContainer
import java.io.File

/**
 * Compact landscape-oriented digital business card (~1.586:1 wallet proportion) rendered inside
 * the consolidated My Cards wallet stack.
 *
 * Matches the approved My Cards visual design:
 * - Upper-left: organization / card label pill (+ inline Primary/Featured cues when expanded).
 * - Upper-right (collapsed foreground card): discreet translucent 3-dot overflow icon.
 * - Middle: rounded-square profile photograph / initials on left; full name, title & dept·org on right.
 * - Footer: Primary & Featured pill badges on left; Cardora geometric emblem & wordmark on right.
 */
@Composable
fun WalletBusinessCard(
    profile: BusinessCardProfile,
    isPrimary: Boolean,
    isFeatured: Boolean,
    isSelected: Boolean,
    isExpanded: Boolean,
    isDarkTheme: Boolean,
    shadowElevation: Dp = 8.dp,
    depthScrimAlpha: Float = 0f,
    onOverflowClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val style = profile.appearance.style
    val accentLight = profile.appearance.accent.accentColor(isDark = false)
    val accentDark = profile.appearance.accent.accentColor(isDark = true)
    val accentSwatch = profile.appearance.accent.accentColor(isDark = isDarkTheme)

    val hasCover = hasValidLocalImage(profile.coverPath)
    // Photographic/logo cover backgrounds and Horizon/Executive designs use high-contrast dark surfaces
    val usesDarkFace = hasCover || when (style) {
        CardStyle.HORIZON, CardStyle.EXECUTIVE -> true
        else -> isDarkTheme
    }

    val cardBaseColor = when {
        hasCover -> Color(0xFF0E1729)
        style == CardStyle.HORIZON -> Color(0xFF0E182A)
        style == CardStyle.EXECUTIVE -> Color(0xFF10192B)
        style == CardStyle.PROFESSIONAL && isDarkTheme -> Color(0xFF142136)
        style == CardStyle.PROFESSIONAL && !isDarkTheme -> Color(0xFFFDFEFF)
        style == CardStyle.EDITORIAL && isDarkTheme -> Color(0xFF131D30)
        style == CardStyle.EDITORIAL && !isDarkTheme -> Color(0xFFFAFBFD)
        style == CardStyle.MINIMAL && isDarkTheme -> Color(0xFF111B2D)
        style == CardStyle.MINIMAL && !isDarkTheme -> Color(0xFFFFFFFF)
        isDarkTheme -> Color(0xFF15233A)
        else -> Color(0xFFFFFFFF)
    }

    val primaryTextColor = if (usesDarkFace) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val secondaryTextColor = if (usesDarkFace) Color(0xFFE2E8F0) else Color(0xFF475569)
    val effectiveAccent = if (usesDarkFace) accentDark else accentLight
    val effectiveAccentBg = if (usesDarkFace) {
        profile.appearance.accent.accentContainer(isDark = true)
    } else {
        profile.appearance.accent.accentContainer(isDark = false)
    }
    val featuredBadgeColor = if (usesDarkFace) Color(0xFF4ADE80) else Color(0xFF059669)

    // Contrast shadow protecting text readability over light, dark, and complex cover images
    val textContrastShadow = if (hasCover) {
        Shadow(
            color = Color(0xCC000000),
            offset = Offset(0f, 1.2f),
            blurRadius = 3f
        )
    } else null

    val borderColor = when {
        isSelected -> effectiveAccent.copy(alpha = 0.78f)
        !isExpanded -> accentSwatch.copy(alpha = 0.80f)
        usesDarkFace -> effectiveAccent.copy(alpha = 0.45f)
        else -> effectiveAccent.copy(alpha = 0.45f)
    }

    val showOverflow = onOverflowClick != null && (isSelected || isExpanded)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f),
        shape = RoundedCornerShape(20.dp),
        color = cardBaseColor,
        shadowElevation = shadowElevation,
        border = BorderStroke(if (isSelected) 1.35.dp else 1.1.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 1. Background cover image or style-specific accent canvas
            WalletCardArtworkLayer(
                style = style,
                coverPath = profile.coverPath,
                hasCover = hasCover,
                accent = effectiveAccent,
                usesDarkFace = usesDarkFace,
                isBackCardInStack = !isSelected && !isExpanded
            )

            // 2. Style cues (editorial margin or subtle top accent band on stacked back cards)
            if (style == CardStyle.EDITORIAL) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(5.dp)
                        .fillMaxHeight()
                        .background(effectiveAccent)
                )
            } else if (style == CardStyle.PROFESSIONAL && !hasCover) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(effectiveAccent)
                )
            }

            if (style == CardStyle.EXECUTIVE && !hasCover) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(8.dp)
                        .border(
                            width = 0.75.dp,
                            color = effectiveAccent.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(14.dp)
                        )
                )
            }

            // 3. Foreground Identity & Footer Content
            val startPad = if (style == CardStyle.EDITORIAL) 20.dp else 16.dp
            val topPad = if (style == CardStyle.PROFESSIONAL && !hasCover) 14.dp else 12.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = startPad, end = 16.dp, top = topPad, bottom = 12.dp),
                verticalArrangement = if (isExpanded) Arrangement.Top else Arrangement.SpaceBetween
            ) {
                // TOP ROW: Upper-left Organization / Label Pill (+ expanded Primary/Featured indicators)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = if (showOverflow) 44.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val topPillLabel = profile.organization.ifBlank { profile.effectiveLabel }
                    val topPillBg = when {
                        hasCover -> Color(0xBF0A1220)
                        usesDarkFace -> Color(0x990A1220)
                        else -> Color(0xFFE2E8F0).copy(alpha = 0.90f)
                    }
                    val topPillBorder = if (hasCover) {
                        Color.White.copy(alpha = 0.25f)
                    } else if (usesDarkFace) {
                        Color.White.copy(alpha = 0.16f)
                    } else {
                        Color(0xFFCBD5E1)
                    }
                    Surface(
                        shape = CircleShape,
                        color = topPillBg,
                        border = BorderStroke(0.75.dp, topPillBorder),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text(
                            text = topPillLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                shadow = textContrastShadow
                            ),
                            color = primaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    if (isExpanded) {
                        if (isPrimary) {
                            WalletInlineStatusDot(
                                label = "Primary",
                                accent = effectiveAccent,
                                usesDarkFace = usesDarkFace
                            )
                        }
                    }
                }

                if (isExpanded) {
                    Spacer(Modifier.height(6.dp))
                }

                // MIDDLE IDENTITY ROW: Rounded-square photo/initials on left + Name/Title/Dept·Org on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val avatarShape: Shape = when (style) {
                        CardStyle.EXECUTIVE -> CircleShape
                        else -> RoundedCornerShape(16.dp)
                    }
                    WalletMiniAvatar(
                        profile = profile,
                        accent = effectiveAccent,
                        accentBg = effectiveAccentBg,
                        shape = avatarShape
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = profile.fullName.ifBlank { profile.effectiveLabel },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = if (style == CardStyle.EXECUTIVE || style == CardStyle.EDITORIAL) {
                                    CormorantGaramond
                                } else {
                                    PlusJakartaSans
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = if (style == CardStyle.EXECUTIVE || style == CardStyle.EDITORIAL) {
                                    24.sp
                                } else {
                                    21.sp
                                },
                                lineHeight = 25.sp,
                                shadow = textContrastShadow
                            ),
                            color = primaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (profile.title.isNotBlank()) {
                            Text(
                                text = profile.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = PlusJakartaSans,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    shadow = textContrastShadow
                                ),
                                color = effectiveAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val subOrg = profile.organizationLine.ifBlank {
                            if (profile.profileLabel.isNotBlank() && profile.profileLabel != profile.organization) {
                                profile.profileLabel
                            } else {
                                ""
                            }
                        }
                        if (subOrg.isNotBlank()) {
                            Text(
                                text = subOrg,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = PlusJakartaSans,
                                    fontSize = 13.sp,
                                    fontWeight = if (hasCover) FontWeight.Medium else FontWeight.Normal,
                                    shadow = textContrastShadow
                                ),
                                color = secondaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (isExpanded) {
                    Spacer(Modifier.weight(1f))
                }

                // FOOTER ROW: Primary & Featured badges on left + Cardora mark & wordmark on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isPrimary) {
                            WalletPrimaryBadge(
                                accent = effectiveAccent,
                                usesDarkFace = usesDarkFace
                            )
                        }
                        if (isFeatured) {
                            WalletFeaturedBadge(
                                featuredColor = featuredBadgeColor,
                                usesDarkFace = usesDarkFace
                            )
                        }
                        if (profile.isDemoData && !isPrimary && !isFeatured) {
                            WalletStatusPill(
                                text = "Sample",
                                bg = if (usesDarkFace) Color.White.copy(alpha = 0.08f) else Color(0xFFF1F5F9),
                                fg = secondaryTextColor
                            )
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        CardoraBrandMark(
                            size = 16.dp,
                            topColor = effectiveAccent,
                            bottomColor = accentLight
                        )
                        Text(
                            text = "Cardora",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            ),
                            color = primaryTextColor.copy(alpha = 0.92f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Depth scrim for cards stacked behind the foreground card
            if (depthScrimAlpha > 0.001f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = depthScrimAlpha.coerceIn(0f, 0.45f)))
                )
            }

            // Upper-right circular 3-dot overflow icon on collapsed foreground card
            if (showOverflow) {
                val pillBg = if (usesDarkFace) {
                    Color(0x990A1220)
                } else {
                    Color.Black.copy(alpha = 0.08f)
                }
                IconButton(
                    onClick = { onOverflowClick?.invoke() },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                        .testTag("wallet_card_overflow_${profile.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(pillBg)
                            .border(
                                0.75.dp,
                                if (usesDarkFace) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Manage ${profile.effectiveLabel}",
                            tint = primaryTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletCardArtworkLayer(
    style: CardStyle,
    coverPath: String?,
    hasCover: Boolean,
    accent: Color,
    usesDarkFace: Boolean,
    isBackCardInStack: Boolean
) {
    var coverLoadFailed by remember(coverPath) { mutableStateOf(false) }
    val showCover = hasCover && !coverLoadFailed

    if (showCover) {
        AsyncImage(
            model = File(coverPath!!),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
            onError = { coverLoadFailed = true },
            modifier = Modifier
                .fillMaxSize()
                .testTag("wallet_card_cover_image")
        )
        // Smooth readability gradient keeping the upper cover vibrant while ensuring readable identity text below
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x280B1324),
                        0.25f to Color(0x550B1324),
                        0.48f to Color(0xB80C1528),
                        0.72f to Color(0xEE0C1528),
                        1.0f to Color(0xFC0C1528)
                    )
                )
        )
        if (isBackCardInStack) {
            // Subtle accent top wash so stacked background cards remain color-distinct in the fan
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.55f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        return
    }

    // No cover image: clean accent-harmonized background matching card design
    when (style) {
        CardStyle.HORIZON -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF0E1A30),
                                accent.copy(alpha = if (isBackCardInStack) 0.52f else 0.30f),
                                Color(0xFF0A1220)
                            )
                        )
                    )
            )
        }

        CardStyle.CLASSIC -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accent.copy(alpha = if (isBackCardInStack) 0.42f else if (usesDarkFace) 0.22f else 0.14f),
                                Color.Transparent,
                                accent.copy(alpha = if (usesDarkFace) 0.08f else 0.05f)
                            )
                        )
                    )
            )
        }

        CardStyle.MODERN -> {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (usesDarkFace) 0.32f else 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.16f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.88f, size.height * 0.16f)
                )
            }
            if (isBackCardInStack) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(accent.copy(alpha = 0.42f))
                )
            }
        }

        CardStyle.EXECUTIVE -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                if (isBackCardInStack) accent.copy(alpha = 0.42f) else Color(0xCC142138),
                                Color(0xC20E1728),
                                accent.copy(alpha = 0.18f)
                            )
                        )
                    )
            )
        }

        CardStyle.PROFESSIONAL -> {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val lineColor = accent.copy(alpha = if (usesDarkFace) 0.16f else 0.12f)
                drawLine(
                    color = lineColor,
                    start = Offset(size.width * 0.68f, 0f),
                    end = Offset(size.width, size.height * 0.55f),
                    strokeWidth = 2f
                )
                drawLine(
                    color = lineColor,
                    start = Offset(size.width * 0.78f, 0f),
                    end = Offset(size.width, size.height * 0.38f),
                    strokeWidth = 1.5f
                )
            }
            if (isBackCardInStack) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(accent.copy(alpha = 0.42f))
                )
            }
        }

        CardStyle.EDITORIAL -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                accent.copy(alpha = if (usesDarkFace) 0.14f else 0.08f),
                                Color.Transparent
                            )
                        )
                    )
            )
            if (isBackCardInStack) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(accent.copy(alpha = 0.42f))
                )
            }
        }

        CardStyle.MINIMAL -> {
            if (isBackCardInStack) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(accent.copy(alpha = 0.42f))
                )
            }
        }
    }
}

@Composable
private fun WalletMiniAvatar(
    profile: BusinessCardProfile,
    accent: Color,
    accentBg: Color,
    shape: Shape
) {
    var loadFailed by remember(profile.photoPath) { mutableStateOf(false) }
    val hasPhoto = !loadFailed && hasValidLocalImage(profile.photoPath)
    Box(
        modifier = Modifier
            .size(70.dp)
            .clip(shape)
            .background(accentBg)
            .border(2.dp, accent.copy(alpha = 0.85f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (hasPhoto) {
            AsyncImage(
                model = File(profile.photoPath!!),
                contentDescription = "${profile.fullName} photograph",
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = profile.initials,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            )
        }
    }
}

@Composable
private fun WalletPrimaryBadge(accent: Color, usesDarkFace: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = if (usesDarkFace) 0.16f else 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.72f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = "Primary profile",
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "Primary",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                ),
                color = accent,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun WalletFeaturedBadge(featuredColor: Color, usesDarkFace: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = featuredColor.copy(alpha = if (usesDarkFace) 0.14f else 0.12f),
        border = BorderStroke(1.dp, featuredColor.copy(alpha = 0.72f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Featured card",
                tint = featuredColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "Featured",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                ),
                color = featuredColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun WalletStatusPill(
    text: String,
    bg: Color,
    fg: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp
            ),
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun WalletInlineStatusDot(
    label: String,
    accent: Color,
    usesDarkFace: Boolean
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = if (usesDarkFace) 0.18f else 0.14f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp
            ),
            color = accent,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
