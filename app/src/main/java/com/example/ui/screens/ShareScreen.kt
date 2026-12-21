package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ContactPage
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.QrCodeGenerator
import com.example.domain.QrGenerationResult
import com.example.domain.VCardGenerator
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.ui.components.CardAvatar
import com.example.ui.theme.accentColor
import com.example.ui.theme.accentContainer
import com.example.util.ShareHelper

@Composable
fun ShareScreen(
    profiles: List<BusinessCardProfile>,
    primaryProfile: BusinessCardProfile?,
    themeMode: AppThemeMode = AppThemeMode.DARK,
    initialSelectedProfileId: String? = null,
    onCreateFirstCard: () -> Unit = {},
    onOpenFullQr: (String) -> Unit,
    onOpenCustomShare: (String) -> Unit,
    onOpenWallet: (String) -> Unit,
    onFeedback: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    if (profiles.isEmpty() || primaryProfile == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Share",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Create your first business card to generate a scannable QR code, export vCard files, or share your digital card.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onCreateFirstCard,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("share_empty_create_card_button")
            ) {
                Text("Create Your First Card")
            }
        }
        return
    }

    // Primary profile is the default; explicit Share Card overrides take effect once without clobbering manual Share selections on tab revisit
    var selectedProfileId by rememberSaveable {
        mutableStateOf(initialSelectedProfileId ?: primaryProfile.id)
    }
    var lastAppliedPrimaryId by rememberSaveable { mutableStateOf(primaryProfile.id) }

    LaunchedEffect(initialSelectedProfileId) {
        if (initialSelectedProfileId != null && profiles.any { it.id == initialSelectedProfileId }) {
            selectedProfileId = initialSelectedProfileId
        }
    }

    LaunchedEffect(primaryProfile.id) {
        if (lastAppliedPrimaryId != primaryProfile.id) {
            lastAppliedPrimaryId = primaryProfile.id
            if (initialSelectedProfileId == null) {
                selectedProfileId = primaryProfile.id
            }
        }
    }

    LaunchedEffect(profiles) {
        if (profiles.none { it.id == selectedProfileId }) {
            selectedProfileId = primaryProfile.id
        }
    }

    val selectedProfile = profiles.firstOrNull { it.id == selectedProfileId } ?: primaryProfile
    val isSelectedPrimary = selectedProfile.id == primaryProfile.id
    var showProfileMenu by remember { mutableStateOf(false) }

    val fullVCard = remember(selectedProfile) {
        VCardGenerator.generateFullVCard(selectedProfile)
    }
    val qrResult = remember(fullVCard) {
        QrCodeGenerator.generateQrBitmap(fullVCard, sizePx = 1024)
    }

    val saveVcfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/x-vcard")
    ) { uri ->
        if (uri != null) {
            ShareHelper.writeTextToUri(context, uri, fullVCard)
                .onSuccess { onFeedback("Saved contact file.", false) }
                .onFailure { onFeedback("Failed to save contact file: ${it.localizedMessage}", true) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: Share title + Switch Card dropdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Share",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Make your next connection",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (profiles.size > 1) {
                    Spacer(Modifier.width(8.dp))
                    Box {
                        Surface(
                            onClick = { showProfileMenu = true },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.testTag("share_profile_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Switch Card",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Choose card to share",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showProfileMenu,
                            onDismissRequest = { showProfileMenu = false }
                        ) {
                            profiles.forEach { profile ->
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = profile.effectiveLabel,
                                                fontWeight = if (profile.id == selectedProfile.id) FontWeight.Bold else FontWeight.Normal
                                            )
                                            if (profile.id == primaryProfile.id) {
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "Primary",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        selectedProfileId = profile.id
                                        showProfileMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Primary Integrated Identity + QR Panel
            val cardAccent = selectedProfile.appearance.accent.accentColor(isDark = isDark)
            val cardAccentBg = selectedProfile.appearance.accent.accentContainer(isDark = isDark)

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("share_qr_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Integrated Profile Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CardAvatar(
                            profile = selectedProfile,
                            accent = cardAccent,
                            accentContainer = cardAccentBg,
                            size = 52.dp,
                            borderWidth = 2.dp,
                            borderColor = cardAccent
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = selectedProfile.fullName.ifBlank { selectedProfile.effectiveLabel },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isSelectedPrimary) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = "Primary profile",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            if (selectedProfile.title.isNotBlank()) {
                                Text(
                                    text = selectedProfile.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (selectedProfile.organization.isNotBlank()) {
                                Text(
                                    text = selectedProfile.organization,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!isSelectedPrimary) {
                                Text(
                                    text = "Sharing ${selectedProfile.effectiveLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // QR Presentation & Direct Actions
                    when (qrResult) {
                        is QrGenerationResult.Success -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color.White,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .widthIn(max = 260.dp)
                                    .fillMaxWidth(0.82f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenFullQr(selectedProfile.id) }
                                    .testTag("share_full_qr_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = qrResult.bitmap.asImageBitmap(),
                                        contentDescription = "Contact QR code for ${selectedProfile.fullName}. Tap to enlarge",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Scan to save my contact",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "No app required",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                if (qrResult.isDenseWarning) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Tap QR to enlarge for easier scanning",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val safeName = "${selectedProfile.effectiveLabel}_QR.png"
                                            .replace(Regex("[^A-Za-z0-9_.-]"), "_")
                                        ShareHelper.shareQrPng(context, safeName, qrResult.bitmap)
                                            .onFailure { err -> onFeedback("Share failed: ${err.localizedMessage}", true) }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("share_qr_image_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.Share,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Share QR",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        val name = "${selectedProfile.effectiveLabel}_QR"
                                        ShareHelper.saveQrPngToGallery(context, name, qrResult.bitmap)
                                            .onSuccess { msg -> onFeedback(msg, false) }
                                            .onFailure { err -> onFeedback("Save failed: ${err.localizedMessage}", true) }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_qr_image_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.Download,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Save QR",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        is QrGenerationResult.PayloadTooLarge -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("share_qr_too_large_notice")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.WarningAmber,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        Text(
                                            text = "Contact details exceed reliable QR size",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Text(
                                        text = qrResult.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Button(
                                        onClick = { onOpenCustomShare(selectedProfile.id) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                    ) {
                                        Text("Use Custom Share")
                                    }
                                }
                            }
                        }

                        is QrGenerationResult.Error -> {
                            Text(
                                text = qrResult.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    }
                }
            }

            // Secondary Offline Sharing Options: Custom Share + Share/Save VCF
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                ShareCompactRow(
                    icon = Icons.Outlined.Tune,
                    title = "Custom Share",
                    subtitle = "Choose what information to share",
                    onClick = { onOpenCustomShare(selectedProfile.id) },
                    modifier = Modifier.testTag("share_custom_button")
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackButtons = maxWidth < 300.dp
                if (stackButtons) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        VcfQuickActionCard(
                            icon = Icons.Outlined.ContactPage,
                            label = "Share VCF",
                            onClick = {
                                val fileName = VCardGenerator.buildSuggestedFileName(selectedProfile)
                                ShareHelper.shareVCardFile(context, fileName, fullVCard).onFailure {
                                    onFeedback("Sharing unavailable; use Save VCF instead.", true)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("share_vcf_button")
                        )
                        VcfQuickActionCard(
                            icon = Icons.Outlined.Download,
                            label = "Save VCF",
                            onClick = {
                                val fileName = VCardGenerator.buildSuggestedFileName(selectedProfile)
                                saveVcfLauncher.launch(fileName)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_vcf_button")
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VcfQuickActionCard(
                            icon = Icons.Outlined.ContactPage,
                            label = "Share VCF",
                            onClick = {
                                val fileName = VCardGenerator.buildSuggestedFileName(selectedProfile)
                                ShareHelper.shareVCardFile(context, fileName, fullVCard).onFailure {
                                    onFeedback("Sharing unavailable; use Save VCF instead.", true)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_vcf_button")
                        )
                        VcfQuickActionCard(
                            icon = Icons.Outlined.Download,
                            label = "Save VCF",
                            onClick = {
                                val fileName = VCardGenerator.buildSuggestedFileName(selectedProfile)
                                saveVcfLauncher.launch(fileName)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_vcf_button")
                        )
                    }
                }
            }

            // Google Wallet Option
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                ShareCompactRow(
                    icon = Icons.Outlined.Wallet,
                    title = if (selectedProfile.walletConfig.isIssued) "Manage Google Wallet" else "Add to Google Wallet",
                    subtitle = if (selectedProfile.walletConfig.isIssued) {
                        "Pass recorded as saved · Manage pass details"
                    } else {
                        "Carry your digital business card · Requires internet & setup"
                    },
                    onClick = { onOpenWallet(selectedProfile.id) },
                    modifier = Modifier.testTag("share_wallet_button")
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ShareCompactRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun VcfQuickActionCard(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
