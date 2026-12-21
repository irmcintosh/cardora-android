package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.WalletIssuanceMode
import com.example.data.remote.WalletSdkAvailability
import com.example.model.BusinessCardProfile
import com.example.ui.components.WalletPassLogoAvatar
import com.example.ui.components.WalletPassPreviewCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.accentColor
import com.example.ui.theme.onAccentColor
import com.example.wallet.WalletPassPayloadBuilder
import java.net.URI
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    profile: BusinessCardProfile,
    qrPayload: String,
    isHostedQr: Boolean,
    isLiveIssuanceConfigured: Boolean,
    walletSdkAvailability: WalletSdkAvailability,
    isBusy: Boolean,
    onSaveWalletPreferences: (useHostedUrl: Boolean, approvedUrl: String) -> Unit,
    onAddToWallet: () -> Unit,
    onUpdateWalletPass: () -> Unit,
    onNavigateBack: () -> Unit,
    issuanceMode: WalletIssuanceMode = if (isLiveIssuanceConfigured) {
        WalletIssuanceMode.NATIVE_ANDROID_SDK
    } else {
        WalletIssuanceMode.UNCONFIGURED
    },
    isInvalidIssuerIdConfigured: Boolean = false,
    walletClassId: String = "",
    installedPackageName: String = "",
    installedSigningSha1: String? = null,
    showDeveloperDiagnostics: Boolean = false,
    onSaveWalletLogoUrl: (String?) -> Unit = {},
    onFeedback: (String, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current

    var useHostedUrl by remember(profile.id, profile.walletConfig.useHostedUrlForQr) {
        mutableStateOf(profile.walletConfig.useHostedUrlForQr)
    }
    var approvedUrl by remember(profile.id, profile.walletConfig.approvedHostedUrl, profile.hostedConfig.publicUrl) {
        mutableStateOf(
            profile.walletConfig.approvedHostedUrl.ifBlank {
                if (profile.hostedConfig.isPublished) profile.hostedConfig.publicUrl else ""
            }
        )
    }

    val effectiveLogoUrl = remember(profile.walletConfig.logoUrl) {
        WalletPassPayloadBuilder.normalizeWalletLogoUrl(profile.walletConfig.logoUrl)
    }
    val logoHost = remember(effectiveLogoUrl) {
        effectiveLogoUrl?.let { runCatching { URI(it).host }.getOrNull() }
    }
    val headerTitle = remember(profile.organization) {
        profile.organization.trim().ifBlank { "Cardora" }
    }
    val passAccent = profile.appearance.accent.accentColor(isDark = true)
    val passOnAccent = profile.appearance.accent.onAccentColor(isDark = true)

    var showAdvancedDetails by rememberSaveable(showDeveloperDiagnostics) { mutableStateOf(false) }
    var showFullPreviewDialog by remember { mutableStateOf(false) }
    var showPassStatusDialog by remember { mutableStateOf(false) }
    var showLogoEditorDialog by remember { mutableStateOf(false) }
    var logoUrlDraft by remember(profile.id, effectiveLogoUrl) {
        mutableStateOf(effectiveLogoUrl.orEmpty())
    }
    var previewLoadError by remember { mutableStateOf(false) }

    val openWalletIntent = remember(context) {
        context.packageManager.getLaunchIntentForPackage(GOOGLE_WALLET_PACKAGE)
    }

    val passStateLabel = when {
        profile.walletConfig.isIssued -> "Issued pass"
        isInvalidIssuerIdConfigured && !isLiveIssuanceConfigured -> "Configuration error"
        !isLiveIssuanceConfigured -> "Local preview"
        walletSdkAvailability == WalletSdkAvailability.PLAY_SERVICES_UPDATE_REQUIRED -> "Update Play services"
        walletSdkAvailability == WalletSdkAvailability.UNAVAILABLE_ON_DEVICE -> "Unavailable on device"
        else -> "Configured — ready to add"
    }

    val passStateDescription = when {
        profile.walletConfig.isIssued && profile.walletConfig.lastUpdatedAt != null -> {
            val formatted = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(profile.walletConfig.lastUpdatedAt))
            "Saved to Google Wallet · Last updated $formatted"
        }
        profile.walletConfig.isIssued -> "Saved to Google Wallet"
        isInvalidIssuerIdConfigured && !isLiveIssuanceConfigured -> "Google Wallet Issuer ID format is invalid"
        !isLiveIssuanceConfigured -> "Google Wallet integration is not yet configured"
        walletSdkAvailability == WalletSdkAvailability.PLAY_SERVICES_UPDATE_REQUIRED -> "Update Google Play services to add passes to Google Wallet"
        walletSdkAvailability == WalletSdkAvailability.UNAVAILABLE_ON_DEVICE -> "Google Wallet API is not available on this device"
        walletSdkAvailability == WalletSdkAvailability.CHECKING -> "Checking Google Wallet availability on this device"
        else -> "Ready to add to Google Wallet"
    }

    if (showFullPreviewDialog) {
        AlertDialog(
            onDismissRequest = { showFullPreviewDialog = false },
            title = { Text("Pass preview") },
            text = {
                WalletPassPreviewCard(
                    profile = profile,
                    qrPayload = qrPayload,
                    isHostedQr = isHostedQr,
                    logoUrl = effectiveLogoUrl
                )
            },
            confirmButton = {
                TextButton(onClick = { showFullPreviewDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showLogoEditorDialog) {
        val trimmedDraft = logoUrlDraft.trim()
        val normalizedDraft = WalletPassPayloadBuilder.normalizeWalletLogoUrl(trimmedDraft)
        val hasInvalidUrl = trimmedDraft.isNotEmpty() && normalizedDraft == null

        AlertDialog(
            onDismissRequest = { showLogoEditorDialog = false },
            title = { Text("Wallet pass icon") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_logo_editor_dialog"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WalletPassLogoAvatar(
                        cardTitle = headerTitle,
                        logoUrl = normalizedDraft,
                        accent = passAccent,
                        onAccent = passOnAccent,
                        size = 64.dp,
                        imageTestTag = "wallet_logo_dialog_preview_image",
                        defaultTestTag = "wallet_logo_dialog_preview_default",
                        onPreviewLoadErrorChanged = { previewLoadError = it }
                    )

                    Text(
                        text = if (normalizedDraft != null) "Custom logo preview" else "Default letter icon",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = logoUrlDraft,
                        onValueChange = {
                            logoUrlDraft = it
                            previewLoadError = false
                        },
                        label = { Text("Public HTTPS image URL") },
                        placeholder = { Text("https://example.com/logo.png") },
                        singleLine = true,
                        isError = hasInvalidUrl,
                        trailingIcon = {
                            if (logoUrlDraft.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        logoUrlDraft = ""
                                        previewLoadError = false
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Clear,
                                        contentDescription = "Clear logo URL"
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wallet_logo_url_input")
                    )

                    if (hasInvalidUrl) {
                        Text(
                            text = "Enter a valid public HTTPS image URL (e.g., https://example.com/logo.png).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("wallet_logo_url_error")
                        )
                    } else if (previewLoadError && normalizedDraft != null) {
                        Text(
                            text = "Preview could not be loaded. Make sure the URL points to a publicly accessible PNG or JPG image.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = "Google Wallet requires a publicly accessible HTTPS image URL (square PNG/JPG, 660×660 px recommended). Clear or remove to keep the default letter icon.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (profile.walletConfig.isIssued && issuanceMode == WalletIssuanceMode.NATIVE_ANDROID_SDK) {
                        Text(
                            text = "Note: Re-saving via the native Wallet flow may not replace an already-saved pass icon in place. If needed, remove the old pass in Google Wallet and add it again.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveWalletLogoUrl(normalizedDraft)
                        showLogoEditorDialog = false
                    },
                    enabled = !hasInvalidUrl,
                    modifier = Modifier.testTag("wallet_logo_save_button")
                ) {
                    Text(if (trimmedDraft.isEmpty()) "Use Default" else "Save")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (effectiveLogoUrl != null) {
                        TextButton(
                            onClick = {
                                logoUrlDraft = ""
                                onSaveWalletLogoUrl(null)
                                showLogoEditorDialog = false
                            },
                            modifier = Modifier.testTag("wallet_logo_dialog_remove_button")
                        ) {
                            Text("Remove")
                        }
                    }
                    TextButton(
                        onClick = { showLogoEditorDialog = false },
                        modifier = Modifier.testTag("wallet_logo_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    if (showPassStatusDialog) {
        AlertDialog(
            onDismissRequest = { showPassStatusDialog = false },
            title = { Text("Pass status") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = passStateLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = passStateDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            profile.walletConfig.isIssued && issuanceMode == WalletIssuanceMode.BACKEND_SIGNED_JWT ->
                                "Updating uses your profile's stable pass identifier to refresh your pass in place without creating duplicates. To remove a pass, open the Google Wallet app directly."
                            profile.walletConfig.isIssued ->
                                "Updating re-opens Google Wallet using this card's stable pass identifier so you can save updated details without creating a duplicate pass. To remove a pass, open the Google Wallet app directly."
                            else ->
                                "The card shown in Cardora is an in-app preview until a real pass has been issued and saved through Google Wallet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPassStatusDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Google Wallet") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("wallet_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Primary Element: Visual Pass Preview
                WalletPassPreviewCard(
                    profile = profile,
                    qrPayload = qrPayload,
                    isHostedQr = isHostedQr,
                    logoUrl = effectiveLogoUrl,
                    modifier = Modifier.testTag("wallet_pass_preview_card")
                )

                // 2. Prominent Official Add to Google Wallet Button
                Button(
                    onClick = onAddToWallet,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1F1F1F),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFF747775)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("add_to_google_wallet_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.ic_google_wallet_logo),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (profile.walletConfig.isIssued) {
                                "Save to Google Wallet"
                            } else {
                                "Add to Google Wallet"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                // Clear, honest user-friendly limitation notice when live issuance is unavailable
                val limitationText = when {
                    isInvalidIssuerIdConfigured && !isLiveIssuanceConfigured ->
                        "Google Wallet Issuer ID is invalid. Check your configuration."
                    !isLiveIssuanceConfigured ->
                        "Google Wallet integration is not yet configured."
                    walletSdkAvailability == WalletSdkAvailability.PLAY_SERVICES_UPDATE_REQUIRED ->
                        "Update Google Play services to add passes to Google Wallet."
                    walletSdkAvailability == WalletSdkAvailability.UNAVAILABLE_ON_DEVICE ->
                        "Google Wallet availability could not be confirmed. Tap above to try opening Google Wallet."
                    else -> null
                }
                if (limitationText != null) {
                    Text(
                        text = limitationText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wallet_limitation_notice")
                    )
                }

                // 3. Supported Wallet Management Rows
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        WalletActionRow(
                            icon = Icons.Outlined.Visibility,
                            title = "Preview Pass",
                            subtitle = "View pass artwork and scannable QR",
                            onClick = { showFullPreviewDialog = true },
                            modifier = Modifier.testTag("wallet_preview_pass_action")
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        WalletActionRow(
                            icon = Icons.Outlined.Sync,
                            title = "Update Pass",
                            subtitle = if (profile.walletConfig.isIssued) {
                                "Refresh your saved pass with the latest card details"
                            } else {
                                "Keep your wallet pass up to date"
                            },
                            enabled = !isBusy,
                            onClick = onUpdateWalletPass,
                            modifier = Modifier.testTag("update_google_wallet_button")
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        WalletActionRow(
                            icon = Icons.Outlined.Info,
                            title = "View Pass Status",
                            subtitle = passStateLabel,
                            onClick = { showPassStatusDialog = true },
                            modifier = Modifier.testTag("wallet_view_status_action")
                        )
                        if (openWalletIntent != null) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            WalletActionRow(
                                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                                title = "Open Google Wallet",
                                subtitle = "View saved passes in Google Wallet",
                                onClick = {
                                    runCatching {
                                        openWalletIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(openWalletIntent)
                                    }
                                },
                                modifier = Modifier.testTag("wallet_open_app_action")
                            )
                        }
                    }
                }

                // 3b. Per-Profile Pass Icon Customization
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_pass_icon_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            WalletPassLogoAvatar(
                                cardTitle = headerTitle,
                                logoUrl = effectiveLogoUrl,
                                accent = passAccent,
                                onAccent = passOnAccent,
                                size = 44.dp,
                                imageTestTag = "wallet_icon_card_custom_logo",
                                defaultTestTag = "wallet_icon_card_default_logo"
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Pass Icon",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (effectiveLogoUrl != null) {
                                        if (!logoHost.isNullOrBlank()) {
                                            "Custom HTTPS logo · $logoHost"
                                        } else {
                                            "Custom HTTPS logo configured"
                                        }
                                    } else {
                                        "Default letter icon"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            text = if (effectiveLogoUrl != null && profile.walletConfig.isIssued && issuanceMode == WalletIssuanceMode.NATIVE_ANDROID_SDK) {
                                "Applies to this card's Google Wallet pass. If an already-saved pass does not refresh its icon, remove it in Google Wallet and add it again."
                            } else {
                                "Optional public HTTPS image URL (square PNG/JPG) for this card's Google Wallet pass icon."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    logoUrlDraft = effectiveLogoUrl.orEmpty()
                                    previewLoadError = false
                                    showLogoEditorDialog = true
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wallet_logo_change_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (effectiveLogoUrl != null) "Change Icon" else "Add Icon")
                            }

                            if (effectiveLogoUrl != null) {
                                OutlinedButton(
                                    onClick = { onSaveWalletLogoUrl(null) },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("wallet_logo_remove_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }

                // 4. Collapsible Advanced Details Section (only visible when Developer mode is enabled)
                if (showDeveloperDiagnostics) Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { showAdvancedDetails = !showAdvancedDetails }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("wallet_advanced_details_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Advanced Details",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Icon(
                                imageVector = if (showAdvancedDetails) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (showAdvancedDetails) "Hide advanced details" else "Show advanced details",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(
                            visible = showAdvancedDetails,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                                    .testTag("wallet_advanced_details_content"),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                TechnicalDetailRow(
                                    label = "Google Wallet SDK",
                                    value = when (walletSdkAvailability) {
                                        WalletSdkAvailability.AVAILABLE -> "Available on this device"
                                        WalletSdkAvailability.PLAY_SERVICES_UPDATE_REQUIRED -> "Google Play services update required"
                                        WalletSdkAvailability.UNAVAILABLE_ON_DEVICE -> "Unavailable on this device"
                                        WalletSdkAvailability.CHECKING -> "Checking availability..."
                                    }
                                )
                                TechnicalDetailRow(
                                    label = "Issuance mode",
                                    value = when (issuanceMode) {
                                        WalletIssuanceMode.NATIVE_ANDROID_SDK ->
                                            "Native Android SDK (savePasses)"
                                        WalletIssuanceMode.BACKEND_SIGNED_JWT ->
                                            "Connected Backend (Server-signed JWT + REST updates)"
                                        WalletIssuanceMode.UNCONFIGURED ->
                                            if (isInvalidIssuerIdConfigured) {
                                                "Invalid Issuer ID configuration"
                                            } else {
                                                "Not configured (Local preview mode)"
                                            }
                                    }
                                )
                                TechnicalDetailRow(
                                    label = "Pass object identifier",
                                    value = profile.stableWalletPassId,
                                    monospaced = true
                                )
                                if (walletClassId.isNotBlank()) {
                                    TechnicalDetailRow(
                                        label = "Wallet class identifier",
                                        value = walletClassId,
                                        monospaced = true
                                    )
                                }
                                if (installedPackageName.isNotBlank()) {
                                    TechnicalDetailRow(
                                        label = "Android package",
                                        value = installedPackageName,
                                        monospaced = true
                                    )
                                }
                                if (!installedSigningSha1.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Installed app signing SHA-1",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = installedSigningSha1,
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.testTag("wallet_installed_sha1_value")
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                clipboard?.setPrimaryClip(
                                                    ClipData.newPlainText("Cardora Signing SHA-1", installedSigningSha1)
                                                )
                                                onFeedback("Installed signing SHA-1 copied.", false)
                                            },
                                            modifier = Modifier.testTag("wallet_copy_sha1_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ContentCopy,
                                                contentDescription = "Copy installed signing SHA-1",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                TechnicalDetailRow(
                                    label = "QR payload format",
                                    value = if (isHostedQr) "Approved HTTPS Hosted URL" else "Compact vCard 3.0"
                                )
                                TechnicalDetailRow(
                                    label = "Pass icon",
                                    value = effectiveLogoUrl ?: "Default letter icon",
                                    monospaced = effectiveLogoUrl != null
                                )
                                TechnicalDetailRow(
                                    label = "Issuance state",
                                    value = if (profile.walletConfig.isIssued) "Issued" else "Not issued"
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                // Hosted QR payload override preference
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Use Hosted Card URL for pass QR",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Optional HTTPS link encoded in Wallet pass QR",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = useHostedUrl,
                                            onCheckedChange = {
                                                useHostedUrl = it
                                                onSaveWalletPreferences(it, approvedUrl)
                                            }
                                        )
                                    }

                                    if (useHostedUrl) {
                                        OutlinedTextField(
                                            value = approvedUrl,
                                            onValueChange = { approvedUrl = it },
                                            label = { Text("Approved Public HTTPS URL") },
                                            placeholder = { Text("https://cardora.example/card/your-id") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedButton(
                                            onClick = { onSaveWalletPreferences(useHostedUrl, approvedUrl) },
                                            modifier = Modifier.align(Alignment.End)
                                        ) {
                                            Text("Save URL")
                                        }
                                    }
                                }

                                Text(
                                    text = when (issuanceMode) {
                                        WalletIssuanceMode.NATIVE_ANDROID_SDK ->
                                            "Passes use Google Wallet Generic Pass (GenericClass + GenericObject) via the native Google Wallet Android SDK. No issuer private keys or signing secrets are stored on this device. To apply profile edits to a saved pass, tap Update Pass to re-save using the same pass identifier. To remove a pass, remove it directly inside Google Wallet."
                                        WalletIssuanceMode.BACKEND_SIGNED_JWT ->
                                            "Passes use Google Wallet Generic Pass (GenericClass + GenericObject) with server-side RS256 signing and in-place REST updates. No issuer keys or signing credentials are stored on this device. To remove a saved pass, remove it directly inside Google Wallet."
                                        WalletIssuanceMode.UNCONFIGURED ->
                                            "Passes use Google Wallet Generic Pass (GenericClass + GenericObject). Configure your Google Pay & Wallet Console Issuer ID (native Android SDK mode) or optional companion backend URL before issuing live passes. No issuer private keys are stored on this device."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun WalletActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(enabled = enabled, onClick = onClick)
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
private fun TechnicalDetailRow(
    label: String,
    value: String,
    monospaced: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (monospaced) {
                MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private const val GOOGLE_WALLET_PACKAGE = "com.google.android.apps.walletnfcrel"
