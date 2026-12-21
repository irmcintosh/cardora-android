package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.QrCodeGenerator
import com.example.domain.QrGenerationResult
import com.example.model.BusinessCardProfile
import com.example.ui.theme.accentColor
import com.example.ui.theme.accentContainer
import com.example.ui.theme.cardBorderColor
import com.example.ui.theme.cardGradientColors
import com.example.ui.theme.onAccentColor
import com.example.wallet.WalletPassPayloadBuilder

@Composable
fun WalletPassLogoAvatar(
    cardTitle: String,
    logoUrl: String?,
    accent: Color,
    onAccent: Color,
    size: Dp = 32.dp,
    imageTestTag: String? = null,
    defaultTestTag: String? = null,
    onPreviewLoadErrorChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val normalizedUrl = remember(logoUrl) {
        WalletPassPayloadBuilder.normalizeWalletLogoUrl(logoUrl)
    }
    val fallbackLetter = remember(cardTitle) {
        cardTitle.trim().ifEmpty { "Cardora" }.first().uppercaseChar().toString()
    }
    var loadFailed by remember(normalizedUrl) { mutableStateOf(false) }

    LaunchedEffect(normalizedUrl, loadFailed) {
        onPreviewLoadErrorChanged(normalizedUrl != null && loadFailed)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(accent),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = fallbackLetter,
            style = if (size >= 48.dp) {
                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            },
            color = onAccent,
            modifier = if (defaultTestTag != null && (normalizedUrl == null || loadFailed)) {
                Modifier.testTag(defaultTestTag)
            } else {
                Modifier
            }
        )
        if (normalizedUrl != null && !loadFailed) {
            AsyncImage(
                model = normalizedUrl,
                contentDescription = "$cardTitle Google Wallet pass icon",
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true },
                onSuccess = { loadFailed = false },
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (imageTestTag != null) Modifier.testTag(imageTestTag) else Modifier)
            )
        }
    }
}

/**
 * Consumer-focused in-app preview of a Google Wallet business card pass.
 * Always distinguishes local previews from issued Google Wallet passes.
 */
@Composable
fun WalletPassPreviewCard(
    profile: BusinessCardProfile,
    qrPayload: String,
    isHostedQr: Boolean,
    modifier: Modifier = Modifier,
    logoUrl: String? = WalletPassPayloadBuilder.normalizeWalletLogoUrl(profile.walletConfig.logoUrl)
) {
    val accent = profile.appearance.accent.accentColor(isDark = true)
    val accentBg = profile.appearance.accent.accentContainer(isDark = true)
    val onAccent = profile.appearance.accent.onAccentColor(isDark = true)
    val (passTop, passBottom) = profile.appearance.accent.cardGradientColors(isDark = true)
    val passBorder = profile.appearance.accent.cardBorderColor(isDark = true)
    val headerTitle = profile.organization.trim().ifBlank { "Cardora" }

    val qrResult = remember(qrPayload) {
        QrCodeGenerator.generateQrBitmap(qrPayload, sizePx = 512)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = passBottom,
        border = BorderStroke(1.dp, passBorder),
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(passTop, passBottom)))
        ) {
            // Pass header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accent.copy(alpha = 0.14f))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WalletPassLogoAvatar(
                        cardTitle = headerTitle,
                        logoUrl = logoUrl,
                        accent = accent,
                        onAccent = onAccent,
                        size = 30.dp,
                        imageTestTag = "wallet_preview_custom_logo",
                        defaultTestTag = "wallet_preview_default_logo"
                    )
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFFF1F5F9),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF0B1220).copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = if (profile.walletConfig.isIssued) "Issued" else "Preview",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Identity Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CardAvatar(
                        profile = profile,
                        accent = accent,
                        accentContainer = accentBg,
                        size = 56.dp,
                        borderWidth = 2.dp,
                        borderColor = accent
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = profile.fullName.ifBlank { profile.effectiveLabel },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFF1F5F9),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (profile.title.isNotBlank()) {
                            Text(
                                text = profile.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (profile.organizationLine.isNotBlank()) {
                            Text(
                                text = profile.organizationLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF94A3B8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Centered Scannable QR Card with White Quiet Zone
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    modifier = Modifier.size(164.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when (qrResult) {
                            is QrGenerationResult.Success -> {
                                Image(
                                    bitmap = qrResult.bitmap.asImageBitmap(),
                                    contentDescription = "Google Wallet pass QR code for ${profile.fullName}",
                                    modifier = Modifier.size(140.dp)
                                )
                            }
                            else -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.QrCode2,
                                        contentDescription = null,
                                        tint = Color(0xFF0B1220),
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = if (isHostedQr) "Invalid URL" else "Add contact info",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF334155),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }

                if (!profile.walletConfig.isIssued) {
                    Text(
                        text = "In-app preview — not yet saved to Google Wallet",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
