package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BusinessCardProfile
import com.example.model.HostedPublishOptions
import com.example.ui.theme.JetBrainsMono
import com.example.util.ShareHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostedCardScreen(
    profile: BusinessCardProfile,
    isBackendConfigured: Boolean,
    isBusy: Boolean,
    onPublishOrUpdate: (HostedPublishOptions) -> Unit,
    onUnpublish: () -> Unit,
    onShowHostedQr: () -> Unit,
    onNavigateBack: () -> Unit,
    onFeedback: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    var options by remember(profile.id, profile.hostedConfig.publishOptions) {
        mutableStateOf(profile.hostedConfig.publishOptions)
    }
    var consentChecked by remember(profile.id) { mutableStateOf(profile.hostedConfig.isPublished) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hosted Business Card") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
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
                // Local vs Public Status Banner
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (profile.hostedConfig.isPublished) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        1.dp,
                        if (profile.hostedConfig.isPublished) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (profile.hostedConfig.isPublished) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = when {
                                    profile.hostedConfig.isPublished -> "Published Public Web Card"
                                    isBackendConfigured -> "Local Only (Not Published)"
                                    else -> "Local Only · Hosting Backend Not Configured"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        Text(
                            text = if (profile.hostedConfig.isPublished) {
                                "Your local profile remains stored on your device. Only the fields you explicitly approved are published at the HTTPS URL below."
                            } else if (isBackendConfigured) {
                                "Nothing is published automatically. Select the fields you want to make public, confirm consent, and publish when ready."
                            } else {
                                "Live HTTPS hosted card publishing requires deploying the optional Cardora backend service and setting CARDORA_API_BASE_URL. All offline cards, QR codes, and .vcf exports work completely without it."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (profile.hostedConfig.isPublished && profile.hostedConfig.publicUrl.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Text(
                                    text = profile.hostedConfig.publicUrl,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        ShareHelper.copyToClipboard(context, "Public Card Link", profile.hostedConfig.publicUrl)
                                        onFeedback("Copied public link.", false)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy Link")
                                }
                                OutlinedButton(
                                    onClick = {
                                        ShareHelper.sharePlainText(
                                            context,
                                            "${profile.fullName} — Digital Business Card",
                                            profile.hostedConfig.publicUrl
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share Link")
                                }
                            }

                            Button(
                                onClick = onShowHostedQr,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Show Hosted Profile QR")
                            }
                        }
                    }
                }

                // Selective Information To Publish
                EditorSectionCard(
                    title = "Choose Information to Publish",
                    subtitle = "Full name is included on public cards. Toggle each optional section explicitly."
                ) {
                    PublishToggleRow("Title, Organization & Department", options.includeTitleAndOrg) {
                        options = options.copy(includeTitleAndOrg = it)
                    }
                    PublishToggleRow("Biography", options.includeBio) {
                        options = options.copy(includeBio = it)
                    }
                    PublishToggleRow("Phone Numbers", options.includePhones) {
                        options = options.copy(includePhones = it)
                    }
                    PublishToggleRow("Email Addresses", options.includeEmails) {
                        options = options.copy(includeEmails = it)
                    }
                    PublishToggleRow("Location / Address", options.includeLocation) {
                        options = options.copy(includeLocation = it)
                    }
                    PublishToggleRow("Websites", options.includeWebsites) {
                        options = options.copy(includeWebsites = it)
                    }
                    PublishToggleRow("Professional & Social Links", options.includeSocials) {
                        options = options.copy(includeSocials = it)
                    }
                    PublishToggleRow("Custom Fields", options.includeCustomFields) {
                        options = options.copy(includeCustomFields = it)
                    }
                    PublishToggleRow("Profile Photograph", options.includePhoto) {
                        options = options.copy(includePhoto = it)
                    }
                    PublishToggleRow("Cover Image", options.includeCover) {
                        options = options.copy(includeCover = it)
                    }
                }

                // Explicit Consent Checkbox
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = consentChecked,
                            onCheckedChange = { consentChecked = it },
                            modifier = Modifier.testTag("hosted_consent_checkbox")
                        )
                        Text(
                            text = "I explicitly consent to transmit and display the selected information above on a public HTTPS webpage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Button(
                    onClick = { onPublishOrUpdate(options) },
                    enabled = consentChecked && !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("hosted_publish_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            if (profile.hostedConfig.isPublished) "Update Published Profile" else "Publish Profile"
                        )
                    }
                }

                if (profile.hostedConfig.isPublished) {
                    OutlinedButton(
                        onClick = onUnpublish,
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hosted_unpublish_button")
                    ) {
                        Text("Unpublish Profile")
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PublishToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
