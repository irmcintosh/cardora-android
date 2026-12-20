package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AccentPreset
import com.example.model.AddressInfo
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CardStyle
import com.example.model.MinimalSection
import com.example.ui.theme.accentColor
import com.example.ui.theme.accentContainer
import com.example.ui.theme.cardGradientColors
import java.io.File

enum class CardRenderMode {
    FULL,
    PREVIEW
}

/**
 * Presentation-only projection for the compact Appearance representative preview.
 * Keeps cover, photo, name, title, organization, department, bio (clipped to 2 lines at render time),
 * and at most the first phone, email, and website, omitting repetitive contacts, full postal addresses,
 * social links, and custom fields without modifying or persisting over the authoritative profile.
 */
fun BusinessCardProfile.toRepresentativePreviewProfile(): BusinessCardProfile = copy(
    phones = validPhones.take(1),
    emails = validEmails.take(1),
    websites = validWebsites.take(1),
    address = AddressInfo(),
    socialLinks = emptyList(),
    customFields = emptyList()
)

internal fun hasValidLocalImage(path: String?): Boolean {
    if (path.isNullOrBlank()) return false
    val file = File(path)
    return file.exists() && file.isFile && file.length() > 0L
}

data class CardInteractions(
    val interactive: Boolean = true,
    val onCall: (String) -> Unit = {},
    val onEmail: (String) -> Unit = {},
    val onOpenUrl: (String) -> Unit = {},
    val onOpenLocation: (String) -> Unit = {},
    val onCopy: (label: String, value: String) -> Unit = { _, _ -> }
)

@Composable
fun BusinessCardRenderer(
    profile: BusinessCardProfile,
    modifier: Modifier = Modifier,
    appearanceOverride: CardAppearance? = null,
    renderMode: CardRenderMode = CardRenderMode.FULL,
    isDarkSurface: Boolean = true,
    interactions: CardInteractions = CardInteractions()
) {
    val appearance = appearanceOverride ?: profile.appearance
    val effectiveProfile = remember(profile, appearance, renderMode) {
        val styled = if (profile.appearance == appearance) profile else profile.copy(appearance = appearance)
        if (renderMode == CardRenderMode.PREVIEW) styled.toRepresentativePreviewProfile() else styled
    }
    val accent = appearance.accent.accentColor(isDarkSurface)
    val accentBg = appearance.accent.accentContainer(isDarkSurface)

    when (appearance.style) {
        CardStyle.CLASSIC -> ClassicCardLayout(effectiveProfile, accent, accentBg, isDarkSurface, renderMode, interactions, modifier)
        CardStyle.MINIMAL -> MinimalCardLayout(effectiveProfile, appearance.minimalSections, accent, accentBg, renderMode, interactions, modifier)
        CardStyle.PROFESSIONAL -> ProfessionalCardLayout(effectiveProfile, accent, accentBg, renderMode, interactions, modifier)
        CardStyle.MODERN -> ModernCardLayout(effectiveProfile, accent, accentBg, isDarkSurface, renderMode, interactions, modifier)
        CardStyle.EXECUTIVE -> ExecutiveCardLayout(effectiveProfile, accent, accentBg, renderMode, interactions, modifier)
        CardStyle.EDITORIAL -> EditorialCardLayout(effectiveProfile, accent, accentBg, renderMode, interactions, modifier)
        CardStyle.HORIZON -> HorizonCardLayout(effectiveProfile, accent, accentBg, renderMode, interactions, modifier)
    }
}

@Composable
internal fun CardAvatar(
    profile: BusinessCardProfile,
    accent: Color,
    accentContainer: Color,
    size: Dp = 84.dp,
    shape: Shape = CircleShape,
    borderWidth: Dp = 3.dp,
    borderColor: Color = MaterialTheme.colorScheme.surface
) {
    var loadFailed by remember(profile.photoPath) { mutableStateOf(false) }
    val hasPhoto = !loadFailed && hasValidLocalImage(profile.photoPath)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(accentContainer)
            .border(borderWidth, borderColor, shape),
        contentAlignment = Alignment.Center
    ) {
        if (hasPhoto) {
            AsyncImage(
                model = File(profile.photoPath!!),
                contentDescription = "${profile.fullName} profile photograph",
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                onError = { loadFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = profile.initials,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            )
        }
    }
}

@Composable
internal fun CardCoverBanner(
    coverPath: String?,
    accentPreset: AccentPreset,
    isDark: Boolean,
    height: Dp,
    modifier: Modifier = Modifier
) {
    var loadFailed by remember(coverPath) { mutableStateOf(false) }
    val hasCover = !loadFailed && hasValidLocalImage(coverPath)
    val accent = accentPreset.accentColor(isDark)
    val (gradStart, gradEnd) = accentPreset.cardGradientColors(isDark)
    val mid = accent.copy(alpha = if (isDark) 0.28f else 0.24f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.linearGradient(
                    colors = listOf(gradStart, mid, gradEnd)
                )
            )
    ) {
        if (hasCover) {
            AsyncImage(
                model = File(coverPath!!),
                contentDescription = "Card cover image",
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                onError = { loadFailed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("card_cover_image")
            )
        }
    }
}

@Composable
internal fun OptionalCardCoverBanner(
    coverPath: String?,
    accent: Color,
    height: Dp,
    modifier: Modifier = Modifier,
    contentOverlay: @Composable () -> Unit = {}
) {
    var loadFailed by remember(coverPath) { mutableStateOf(false) }
    if (loadFailed || !hasValidLocalImage(coverPath)) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(accent.copy(alpha = 0.08f))
    ) {
        AsyncImage(
            model = File(coverPath!!),
            contentDescription = "Card cover image",
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
            onError = { loadFailed = true },
            modifier = Modifier
                .fillMaxSize()
                .testTag("card_cover_image")
        )
        contentOverlay()
    }
}

@Composable
internal fun InteractiveContactRow(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    interactions: CardInteractions,
    onPrimaryClick: () -> Unit,
    isPreview: Boolean = false,
    modifier: Modifier = Modifier
) {
    val verticalPad = if (isPreview) 5.dp else 8.dp
    val iconContainerSize = if (isPreview) 30.dp else 36.dp
    val iconSize = if (isPreview) 16.dp else 18.dp
    val rowModifier = if (interactions.interactive) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onPrimaryClick)
            .padding(horizontal = 10.dp, vertical = verticalPad)
    } else {
        modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = verticalPad)
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(iconContainerSize)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(iconSize)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (!isPreview) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (isPreview) 1 else 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (interactions.interactive) {
            IconButton(
                onClick = { interactions.onCopy(label, value) }
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

internal fun hasVisibleDetailSections(
    profile: BusinessCardProfile,
    allowedSections: Set<MinimalSection>? = null
): Boolean {
    fun isAllowed(section: MinimalSection): Boolean =
        allowedSections == null || section in allowedSections
    return (isAllowed(MinimalSection.BIO) && profile.bio.isNotBlank()) ||
        (isAllowed(MinimalSection.PHONES) && profile.validPhones.isNotEmpty()) ||
        (isAllowed(MinimalSection.EMAILS) && profile.validEmails.isNotEmpty()) ||
        (isAllowed(MinimalSection.LOCATION) && profile.address.hasAnyValue) ||
        (isAllowed(MinimalSection.WEBSITES) && profile.validWebsites.isNotEmpty()) ||
        (isAllowed(MinimalSection.SOCIALS) && profile.validSocials.isNotEmpty()) ||
        (isAllowed(MinimalSection.CUSTOM_FIELDS) && profile.validCustomFields.isNotEmpty())
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StandardProfileSections(
    profile: BusinessCardProfile,
    accent: Color,
    interactions: CardInteractions,
    allowedSections: Set<MinimalSection>? = null,
    showDividers: Boolean = true,
    renderMode: CardRenderMode = CardRenderMode.FULL
) {
    val isPreview = renderMode == CardRenderMode.PREVIEW
    fun isAllowed(section: MinimalSection): Boolean =
        allowedSections == null || section in allowedSections

    val showBio = isAllowed(MinimalSection.BIO) && profile.bio.isNotBlank()
    val showPhones = isAllowed(MinimalSection.PHONES) && profile.validPhones.isNotEmpty()
    val showEmails = isAllowed(MinimalSection.EMAILS) && profile.validEmails.isNotEmpty()
    val showLocation = !isPreview && isAllowed(MinimalSection.LOCATION) && profile.address.hasAnyValue
    val showWebsites = isAllowed(MinimalSection.WEBSITES) && profile.validWebsites.isNotEmpty()
    val showSocials = !isPreview && isAllowed(MinimalSection.SOCIALS) && profile.validSocials.isNotEmpty()
    val showCustom = !isPreview && isAllowed(MinimalSection.CUSTOM_FIELDS) && profile.validCustomFields.isNotEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(if (isPreview) 6.dp else 10.dp)) {
        if (showBio) {
            Text(
                text = profile.bio.trim(),
                style = if (isPreview) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (isPreview) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis
            )
            if (!isPreview && showDividers && (showPhones || showEmails || showLocation || showWebsites || showSocials || showCustom)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        if (showPhones || showEmails || showLocation) {
            Column(verticalArrangement = Arrangement.spacedBy(if (isPreview) 1.dp else 2.dp)) {
                if (showPhones) {
                    val phonesToShow = if (isPreview) profile.validPhones.take(1) else profile.validPhones
                    phonesToShow.forEach { phone ->
                        InteractiveContactRow(
                            icon = Icons.Outlined.Phone,
                            label = phone.displayLabel,
                            value = phone.formattedNumber,
                            accent = accent,
                            interactions = interactions,
                            onPrimaryClick = { interactions.onCall(phone.dialableNumber) },
                            isPreview = isPreview
                        )
                    }
                }
                if (showEmails) {
                    val emailsToShow = if (isPreview) profile.validEmails.take(1) else profile.validEmails
                    emailsToShow.forEach { email ->
                        InteractiveContactRow(
                            icon = Icons.Outlined.Email,
                            label = email.displayLabel,
                            value = email.address.trim(),
                            accent = accent,
                            interactions = interactions,
                            onPrimaryClick = { interactions.onEmail(email.address.trim()) },
                            isPreview = isPreview
                        )
                    }
                }
                if (showLocation) {
                    val locText = profile.address.formattedAddress
                    InteractiveContactRow(
                        icon = Icons.Outlined.LocationOn,
                        label = "Location",
                        value = locText,
                        accent = accent,
                        interactions = interactions,
                        onPrimaryClick = { interactions.onOpenLocation(locText.replace("\n", ", ")) },
                        isPreview = false
                    )
                }
            }
        }

        if (showWebsites) {
            if (!isPreview && showDividers && (showPhones || showEmails || showLocation)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Column(verticalArrangement = Arrangement.spacedBy(if (isPreview) 1.dp else 2.dp)) {
                val sitesToShow = if (isPreview) profile.validWebsites.take(1) else profile.validWebsites
                sitesToShow.forEach { site ->
                    InteractiveContactRow(
                        icon = Icons.Outlined.Language,
                        label = site.displayLabel,
                        value = site.normalizedUrl.removePrefix("https://").removePrefix("http://"),
                        accent = accent,
                        interactions = interactions,
                        onPrimaryClick = { interactions.onOpenUrl(site.normalizedUrl) },
                        isPreview = isPreview
                    )
                }
            }
        }

        if (showSocials) {
            if (showDividers && (showPhones || showEmails || showLocation || showWebsites)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Text(
                text = "Profiles & links",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                profile.validSocials.forEach { social ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
                        onClick = {
                            if (interactions.interactive) {
                                interactions.onOpenUrl(social.resolvedUrl)
                            }
                        },
                        enabled = interactions.interactive
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AlternateEmail,
                                contentDescription = social.displayPlatform,
                                tint = accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = social.displayPlatform,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showCustom) {
            if (showDividers && (showPhones || showEmails || showLocation || showWebsites || showSocials)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                profile.validCustomFields.forEach { field ->
                    InteractiveContactRow(
                        icon = Icons.Outlined.Info,
                        label = field.label.trim(),
                        value = field.value.trim(),
                        accent = accent,
                        interactions = interactions,
                        onPrimaryClick = { interactions.onCopy(field.label.trim(), field.value.trim()) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun DemoBadgeIfApplicable(profile: BusinessCardProfile) {
    if (!profile.isDemoData) return
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f))
    ) {
        Text(
            text = "SAMPLE DEMO DATA",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
