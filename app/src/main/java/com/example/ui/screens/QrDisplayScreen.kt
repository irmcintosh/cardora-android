package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.QrCodeGenerator
import com.example.domain.QrContext
import com.example.domain.QrGenerationResult
import com.example.domain.VCardGenerator
import com.example.model.BusinessCardProfile
import com.example.model.CustomShareSelection
import com.example.util.ShareHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrDisplayScreen(
    profile: BusinessCardProfile,
    qrContext: QrContext,
    customSelectionOverride: CustomShareSelection? = null,
    onNavigateBack: () -> Unit,
    onOpenCustomShare: () -> Unit,
    onOpenHostedCard: () -> Unit,
    onFeedback: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    var showOverflowMenu by remember { mutableStateOf(false) }

    val payload = remember(profile, qrContext, customSelectionOverride) {
        when (qrContext) {
            QrContext.FULL_CONTACT -> VCardGenerator.generateFullVCard(profile)
            QrContext.CUSTOM_SHARE -> VCardGenerator.generateCustomShareVCard(
                profile,
                customSelectionOverride ?: profile.customShareSelection
            )
            QrContext.HOSTED_URL -> profile.hostedConfig.publicUrl.trim()
        }
    }

    val qrResult = remember(payload) {
        QrCodeGenerator.generateQrBitmap(payload, sizePx = 1024)
    }

    // Temporarily boost window brightness while presenting a scannable full-screen QR code,
    // and restore the previous brightness level on exit. Silently skips if unsupported.
    val activity = context as? Activity
    DisposableEffect(activity, qrResult) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness
        if (window != null && qrResult is QrGenerationResult.Success) {
            runCatching {
                val params = window.attributes
                params.screenBrightness = 1.0f
                window.attributes = params
            }
        }
        onDispose {
            if (window != null && originalBrightness != null) {
                runCatching {
                    val params = window.attributes
                    params.screenBrightness = originalBrightness
                    window.attributes = params
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("qr_back_button")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close full-screen QR")
                    }
                },
                actions = {
                    if (qrResult is QrGenerationResult.Success) {
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("qr_overflow_button")
                            ) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "QR options")
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                    text = { Text("Share QR") },
                                    onClick = {
                                        showOverflowMenu = false
                                        val name = "${profile.effectiveLabel}_${qrContext.name}.png"
                                            .replace(Regex("[^A-Za-z0-9_.-]"), "_")
                                        ShareHelper.shareQrPng(context, name, qrResult.bitmap)
                                            .onFailure { err -> onFeedback("Share failed: ${err.localizedMessage}", true) }
                                    },
                                    modifier = Modifier.testTag("qr_share_image_button")
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                                    text = { Text("Save QR") },
                                    onClick = {
                                        showOverflowMenu = false
                                        val name = "${profile.effectiveLabel}_${qrContext.name}"
                                        ShareHelper.saveQrPngToGallery(context, name, qrResult.bitmap)
                                            .onSuccess { msg -> onFeedback(msg, false) }
                                            .onFailure { err -> onFeedback("Save failed: ${err.localizedMessage}", true) }
                                    },
                                    modifier = Modifier.testTag("qr_save_image_button")
                                )
                                if (qrContext == QrContext.HOSTED_URL && payload.isNotBlank()) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                        text = { Text("Copy Public URL") },
                                        onClick = {
                                            showOverflowMenu = false
                                            ShareHelper.copyToClipboard(context, "Hosted Card URL", payload)
                                            onFeedback("Copied public URL to clipboard.", false)
                                        },
                                        modifier = Modifier.testTag("qr_copy_url_button")
                                    )
                                }
                            }
                        }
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
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Selected profile identification
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = profile.fullName.ifBlank { profile.effectiveLabel },
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    if (profile.title.isNotBlank()) {
                        Text(
                            text = profile.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (profile.organization.isNotBlank()) {
                        Text(
                            text = profile.organization,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                when (qrResult) {
                    is QrGenerationResult.Success -> {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.White,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .testTag("qr_code_container")
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = qrResult.bitmap.asImageBitmap(),
                                    contentDescription = "${qrContext.displayTitle} for ${profile.fullName}",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White)
                                )
                            }
                        }

                        Text(
                            text = when (qrContext) {
                                QrContext.FULL_CONTACT -> "Scan to save my contact"
                                QrContext.CUSTOM_SHARE -> "Scan to save selected contact information"
                                QrContext.HOSTED_URL -> payload
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    is QrGenerationResult.PayloadTooLarge -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qr_payload_too_large_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = "Contact Data Too Large for Reliable QR",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Text(
                                    text = qrResult.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = onOpenCustomShare,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Custom Share")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val vcf = VCardGenerator.generateFullVCard(profile)
                                            val file = VCardGenerator.buildSuggestedFileName(profile)
                                            ShareHelper.shareVCardFile(context, file, vcf)
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Share VCF")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onOpenHostedCard,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Use Hosted Business Card")
                                }
                            }
                        }
                    }

                    is QrGenerationResult.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = qrResult.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
