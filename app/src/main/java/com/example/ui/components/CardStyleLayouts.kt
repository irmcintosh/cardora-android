package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.MinimalSection
import com.example.ui.theme.CormorantGaramond
import com.example.ui.theme.JetBrainsMono

// 1. CLASSIC — Balanced traditional professional card with cover, centered avatar, organized sections
@Composable
internal fun ClassicCardLayout(
    profile: BusinessCardProfile,
    accent: Color,
    accentBg: Color,
    isDark: Boolean,
    renderMode: CardRenderMode,
    interactions: CardInteractions,
    modifier: Modifier = Modifier
) {
    val isPreview = renderMode == CardRenderMode.PREVIEW
    val coverHeight = if (isPreview) 84.dp else 116.dp
    val avatarSize = if (isPreview) 72.dp else 86.dp
    val avatarOffset = if (isPreview) 34.dp else 42.dp

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth()) {
                CardCoverBanner(
                    coverPath = profile.coverPath,
                    accentPreset = profile.appearance.accent,
                    isDark = isDark,
                    height = coverHeight
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = avatarOffset)
                ) {
                    CardAvatar(
                        profile = profile,
                        accent = accent,
                        accentContainer = accentBg,
                        size = avatarSize,
                        borderWidth = if (isPreview) 3.dp else 4.dp,
                        borderColor = MaterialTheme.colorScheme.surface
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (isPreview) 40.dp else 50.dp,
                        start = if (isPreview) 16.dp else 20.dp,
                        end = if (isPreview) 16.dp else 20.dp,
                        bottom = if (isPreview) 14.dp else 20.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DemoBadgeIfApplicable(profile)
                if (profile.isDemoData) Spacer(Modifier.height(6.dp))

                Text(
                    text = profile.fullName.ifBlank { profile.effectiveLabel },
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = if (isPreview) 2 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis
                )
                if (profile.title.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = profile.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                        textAlign = TextAlign.Center,
                        maxLines = if (isPreview) 2 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (profile.organizationLine.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = profile.organizationLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = if (isPreview) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (hasVisibleDetailSections(profile)) {
                    Spacer(Modifier.height(if (isPreview) 10.dp else 18.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(if (isPreview) 8.dp else 14.dp))

                    StandardProfileSections(
                        profile = profile,
                        accent = accent,
                        interactions = interactions,
                        renderMode = renderMode
                    )
                }
            }
        }
    }
}

// 2. MINIMAL — Focused essential identity; mandatory Full Name + up to 4 user-selected sections
@Composable
internal fun MinimalCardLayout(
    profile: BusinessCardProfile,
    selectedSections: List<MinimalSection>,
    accent: Color,
    accentBg: Color,
    renderMode: CardRenderMode,
    interactions: CardInteractions,
    modifier: Modifier = Modifier
) {
    val isPreview = renderMode == CardRenderMode.PREVIEW
    val allowed = selectedSections.take(CardAppearance.MAX_MINIMAL_SECTIONS).toSet()
    val hasCover = hasValidLocalImage(profile.coverPath)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (hasCover) {
                OptionalCardCoverBanner(
                    coverPath = profile.coverPath,
                    accent = accent,
                    height = if (isPreview) 72.dp else 88.dp
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (isPreview) 18.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(if (isPreview) 10.dp else 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CardAvatar(
                        profile = profile,
                        accent = accent,
                        accentContainer = accentBg,
                        size = if (isPreview) 52.dp else 56.dp,
                        borderWidth = 2.dp,
                        borderColor = accent.copy(alpha = 0.5f)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        DemoBadgeIfApplicable(profile)
                        Text(
                            text = profile.fullName.ifBlank { profile.effectiveLabel },
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (isPreview) 2 else Int.MAX_VALUE,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (MinimalSection.TITLE_ORG in allowed) {
                            val subtitle = listOf(profile.title, profile.organization)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (subtitle.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = accent,
                                    maxLines = if (isPreview) 2 else Int.MAX_VALUE,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (hasVisibleDetailSections(profile, allowed)) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )

                    StandardProfileSections(
                        profile = profile,
                        accent = accent,
                        interactions = interactions,
                        allowedSections = allowed,
                        showDividers = false,
                        renderMode = renderMode
                    )
                }
            }
        }
    }
}

// 3. PROFESSIONAL — Structured corporate layout with crisp header band and organized contact panels
@Composable
internal fun ProfessionalCardLayout(
    profile: BusinessCardProfile,
    accent: Color,
    accentBg: Color,
    renderMode: CardRenderMode,
    interactions: CardInteractions,
    modifier: Modifier = Modifier
) {
    val isPreview = renderMode == CardRenderMode.PREVIEW
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(accent)
            )

            if (hasValidLocalImage(profile.coverPath)) {
                OptionalCardCoverBanner(
                    coverPath = profile.coverPath,
                    accent = accent,
                    height = if (isPreview) 84.dp else 110.dp
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(if (isPreview) 16.dp else 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CardAvatar(
                    profile = profile,
                    accent = accent,
                    accentContainer = accentBg,
                    size = if (isPreview) 60.dp else 72.dp,
                    shape = RoundedCornerShape(16.dp),
                    borderWidth = 2.dp,
                    borderColor = accent.copy(alpha = 0.45f)
                )
                Column(modifier = Modifier.weight(1f)) {
                    DemoBadgeIfApplicable(profile)
                    if (profile.organization.isNotBlank()) {
                        Text(
                            text = profile.organization.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(
                        text = profile.fullName.ifBlank { profile.effectiveLabel },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (isPreview) 2 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (profile.title.isNotBlank()) {
                        Text(
                            text = profile.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (isPreview) 1 else Int.MAX_VALUE,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (profile.department.isNotBlank()) {
                        Text(
                            text = profile.department,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (isPreview) 1 else Int.MAX_VALUE,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (hasVisibleDetailSections(profile)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Box(modifier = Modifier.padding(if (isPreview) 14.dp else 18.dp)) {
                    StandardProfileSections(
                        profile = profile,
                        accent = accent,
                        interactions = interactions,
                        renderMode = renderMode
                    )
                }
            }
        }
    }
}

// 4. MODERN — Expressive visual hierarchy + quick interactive contact-action tiles
@Composable
internal fun ModernCardLayout(
    profile: BusinessCardProfile,
    accent: Color,
    accentBg: Color,
    isDark: Boolean,
    renderMode: CardRenderMode,
    interactions: CardInteractions,
    modifier: Modifier = Modifier
) {
    val isPreview = renderMode == CardRenderMode.PREVIEW
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val headerTint = accent.copy(alpha = if (isDark) 0.22f else 0.14f)
            if (hasValidLocalImage(profile.coverPath)) {
                OptionalCardCoverBanner(
                    coverPath = profile.coverPath,
                    accent = accent,
                    height = if (isPreview) 88.dp else 120.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                    )
                                )
                            )
                    )
                }
                HorizontalDivider(color = accent.copy(alpha = 0.22f))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                headerTint,
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    )
                    .padding(if (isPreview) 16.dp else 22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(if (isPreview) 10.dp else 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        CardAvatar(
                            profile = profile,
                            accent = accent,
                            accentContainer = accentBg,
                            size = if (isPreview) 62.dp else 76.dp,
                            shape = RoundedCornerShape(20.dp),
                            borderWidth = 2.5.dp,
                            borderColor = accent
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            DemoBadgeIfApplicable(profile)
                            if (profile.organization.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = accent.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = profile.organization,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Column {
                        Text(
                            text = profile.fullName.ifBlank { profile.effectiveLabel },
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (isPreview) 2 else Int.MAX_VALUE,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (profile.title.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = profile.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (isPreview) 1 else Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val primaryPhone = profile.validPhones.firstOrNull()
                    val primaryEmail = profile.validEmails.firstOrNull()
                    val primaryWeb = profile.validWebsites.firstOrNull()
                    val hasLoc = !isPreview && profile.address.hasAnyValue

                    val tiles = buildList {
                        if (primaryPhone != null) {
                            add(Triple(Icons.Outlined.Phone, "Call") {
                                interactions.onCall(primaryPhone.dialableNumber)
                            })
                        }
                        if (primaryEmail != null) {
                            add(Triple(Icons.Outlined.Email, "Email") {
                                interactions.onEmail(primaryEmail.address.trim())
                            })
                        }
                        if (primaryWeb != null) {
                            add(Triple(Icons.Outlined.Language, "Website") {
                                interactions.onOpenUrl(primaryWeb.normalizedUrl)
                            })
                        }
                        if (hasLoc) {
                            add(Triple(Icons.Outlined.LocationOn, "Map") {
                                interactions.onOpenLocation(profile.address.formattedAddress.replace("\n", ", "))
                            })
                        }
                    }

                    if (tiles.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            tiles.forEach { (icon, label, action) ->
                                ModernActionTile(
                                    icon = icon,
                                    label = label,
                                    accent = accent,
                                    enabled = interactions.interactive,
                                    onClick = action,
                                    isCompact = isPreview,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (hasVisibleDetailSections(profile)) {
                Column(
                    modifier = Modifier.padding(
                        start = if (isPreview) 16.dp else 20.dp,
                        end = if (isPreview) 16.dp else 20.dp,
                        bottom = if (isPreview) 14.dp else 20.dp
                    )
                ) {
                    StandardProfileSections(
                        profile = profile,
                        accent = accent,
                        interactions = interactions,
                        renderMode = renderMode
                    )
                }
            }
        }
    }
}

@Composable
private fun ModernActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    isCompact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        onClick = onClick,
        enabled = enabled
    ) {
        Column(
            modifier = Modifier.padding(vertical = if (isCompact) 8.dp else 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(if (isCompact) 18.dp else 20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

// 5. EXECUTIVE — Refined Cormorant Garamond serif typography & understated luxury framing
@Composable
internal fun ExecutiveCardLayout(
    profile: BusinessCardProfile,
    accent: Color,
    accentBg: Color,
    renderMode: CardRenderMode,
    interactions: CardInteractions,
    modifier: Modifier = Modifier
) {
    val isPreview = renderMode == CardRenderMode.PREVIEW
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isPreview) 18.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (hasValidLocalImage(profile.coverPath)) {
                OptionalCardCoverBanner(
                    coverPath = profile.coverPath,
                    accent = accent,
                    height = if (isPreview) 76.dp else 104.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .border(0.75.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.height(if (isPreview) 10.dp else 16.dp))
            }

            if (profile.organization.isNotBlank()) {
                Text(
                    text = profile.organization.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMono,
                        letterSpacing = 2.4.sp
                    ),
                    color = accent,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(if (isPreview) 8.dp else 14.dp))
            }

            CardAvatar(
                profile = profile,
                accent = accent,
                accentContainer = accentBg,
                size = if (isPreview) 64.dp else 78.dp,
                borderWidth = 1.5.dp,
                borderColor = accent
            )

            Spacer(Modifier.height(if (isPreview) 10.dp else 14.dp))
            DemoBadgeIfApplicable(profile)
            if (profile.isDemoData) Spacer(Modifier.height(6.dp))

            Text(
                text = profile.fullName.ifBlank { profile.effectiveLabel },
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = CormorantGaramond,
                    fontSize = if (isPreview) 28.sp else 32.sp,
                    lineHeight = if (isPreview) 32.sp else 36.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = if (isPreview) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis
            )

            if (profile.title.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = profile.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CormorantGaramond,
                        fontSize = if (isPreview) 16.sp else 18.sp,
                        fontStyle = FontStyle.Italic
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = if (isPreview) 1 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hasVisibleDetailSections(profile)) {
                Spacer(Modifier.height(if (isPreview) 10.dp else 16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(0.6f)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = accent.copy(alpha = 0.4f))
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 10.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = accent.copy(alpha = 0.4f))
                }
                Spacer(Modifier.height(if (isPreview) 10.dp else 16.dp))

                StandardProfileSections(
                    profile = profile,
                    accent = accent,
                    interactions = interactions,
                    renderMode = renderMode
                )
            }
        }
    }
}

// 6. EDITORIAL — Magazine-inspired asymmetric composition with vertical accent margin rail
@Composable
internal fun EditorialCardLayout(
    profile: BusinessCardProfile,
    accent: Color,
    accentBg: Color,
    renderMode: CardRenderMode,
    interactions: CardInteractions,
    modifier: Modifier = Modifier
) {
    val isPreview = renderMode == CardRenderMode.PREVIEW
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(accent)
            )

            Column(modifier = Modifier.weight(1f)) {
                if (hasValidLocalImage(profile.coverPath)) {
                    OptionalCardCoverBanner(
                        coverPath = profile.coverPath,
                        accent = accent,
                        height = if (isPreview) 84.dp else 110.dp
                    )
                    HorizontalDivider(color = accent.copy(alpha = 0.28f))
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (isPreview) 16.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isPreview) 10.dp else 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = (profile.department.ifBlank { profile.organization }.ifBlank { "PROFILE" }).uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMono,
                                    letterSpacing = 1.6.sp
                                ),
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = profile.fullName.ifBlank { profile.effectiveLabel },
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = CormorantGaramond,
                                    fontSize = if (isPreview) 28.sp else 34.sp,
                                    lineHeight = if (isPreview) 30.sp else 36.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = if (isPreview) 2 else Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (profile.title.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = profile.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = if (isPreview) 1 else Int.MAX_VALUE,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (profile.isDemoData) {
                                Spacer(Modifier.height(6.dp))
                                DemoBadgeIfApplicable(profile)
                            }
                        }

                        Spacer(Modifier.width(12.dp))
                        CardAvatar(
                            profile = profile,
                            accent = accent,
                            accentContainer = accentBg,
                            size = if (isPreview) 58.dp else 70.dp,
                            shape = RoundedCornerShape(12.dp),
                            borderWidth = 1.5.dp,
                            borderColor = MaterialTheme.colorScheme.outline
                        )
                    }

                    if (hasVisibleDetailSections(profile)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        StandardProfileSections(
                            profile = profile,
                            accent = accent,
                            interactions = interactions,
                            renderMode = renderMode
                        )
                    }
                }
            }
        }
    }
}

// 7. HORIZON — Immersive cover-image-oriented layered hero identity presentation
@Composable
internal fun HorizonCardLayout(
    profile: BusinessCardProfile,
    accent: Color,
    accentBg: Color,
    renderMode: CardRenderMode,
    interactions: CardInteractions,
    modifier: Modifier = Modifier
) {
    val isPreview = renderMode == CardRenderMode.PREVIEW
    val heroHeight = if (isPreview) 154.dp else 206.dp
    val hasCover = hasValidLocalImage(profile.coverPath)
    val coverContrastProfile by produceState(
        initialValue = if (hasCover) CoverContrastAnalyzer.getCached(profile.coverPath) else null,
        key1 = profile.coverPath,
        key2 = hasCover
    ) {
        value = if (hasCover) {
            withContext(Dispatchers.IO) {
                CoverContrastAnalyzer.analyzeCoverFile(profile.coverPath)
            }
        } else {
            null
        }
    }
    val isBrightCover = hasCover && (coverContrastProfile?.isBrightCover ?: true)
    val horizonTitleColor = remember(accent, isBrightCover) {
        val worstCaseHeroBackdrop = if (isBrightCover) {
            CoverContrastAnalyzer.compositeOver(Color(0xD80B1220), Color.White)
        } else {
            Color(0xFF0B1220)
        }
        CoverContrastAnalyzer.ensureReadableOnDarkSurface(
            accent = accent,
            effectiveBackdrop = worstCaseHeroBackdrop,
            minRatio = 5.0
        )
    }
    val horizonTextShadow = Shadow(
        color = Color(0xCC000000),
        offset = Offset(0f, 1.2f),
        blurRadius = 3.5f
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
            ) {
                CardCoverBanner(
                    coverPath = profile.coverPath,
                    accentPreset = profile.appearance.accent,
                    isDark = true,
                    height = heroHeight
                )

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (isBrightCover) {
                                    listOf(
                                        Color(0x240B1220),
                                        Color(0xA60B1220),
                                        Color(0xF80B1220)
                                    )
                                } else {
                                    listOf(
                                        Color(0x140B1220),
                                        Color(0x700B1220),
                                        Color(0xEC0B1220)
                                    )
                                }
                            )
                        )
                )

                if (profile.isDemoData) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                    ) {
                        DemoBadgeIfApplicable(profile)
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(if (isPreview) 14.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CardAvatar(
                        profile = profile,
                        accent = accent,
                        accentContainer = accentBg,
                        size = if (isPreview) 58.dp else 68.dp,
                        borderWidth = 2.5.dp,
                        borderColor = accent
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.fullName.ifBlank { profile.effectiveLabel },
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                shadow = horizonTextShadow
                            ),
                            color = Color(0xFFF8FAFC),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (profile.title.isNotBlank()) {
                            Text(
                                text = profile.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    shadow = horizonTextShadow
                                ),
                                color = horizonTitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (profile.organizationLine.isNotBlank()) {
                            Text(
                                text = profile.organizationLine,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    shadow = horizonTextShadow
                                ),
                                color = Color(0xFFE2E8F0),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (hasVisibleDetailSections(profile)) {
                Column(modifier = Modifier.padding(if (isPreview) 14.dp else 20.dp)) {
                    StandardProfileSections(
                        profile = profile,
                        accent = accent,
                        interactions = interactions,
                        renderMode = renderMode
                    )
                }
            }
        }
    }
}
