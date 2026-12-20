package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContactPage
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.VCardGenerator
import com.example.model.BusinessCardProfile
import com.example.model.CustomShareSelection
import com.example.util.ShareHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomShareScreen(
    profile: BusinessCardProfile,
    onRememberSelection: (CustomShareSelection) -> Unit,
    onShowCustomQr: (CustomShareSelection) -> Unit,
    onNavigateBack: () -> Unit,
    onFeedback: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val initialSelection = remember(profile.id, profile.customShareSelection) {
        if (profile.customShareSelection.hasSavedPreference) {
            val validPhoneIds = profile.validPhones.map { it.id }.toSet()
            val validEmailIds = profile.validEmails.map { it.id }.toSet()
            profile.customShareSelection.copy(
                selectedPhoneIds = profile.customShareSelection.selectedPhoneIds.filter { it in validPhoneIds },
                selectedEmailIds = profile.customShareSelection.selectedEmailIds.filter { it in validEmailIds }
            )
        } else {
            CustomShareSelection(
                includeTitle = profile.title.isNotBlank(),
                includeOrganization = profile.organization.isNotBlank(),
                selectedPhoneIds = profile.validPhones.map { it.id },
                selectedEmailIds = profile.validEmails.map { it.id }
            )
        }
    }

    var selection by remember(profile.id) { mutableStateOf(initialSelection) }
    var step by remember { mutableIntStateOf(1) }

    val saveVcfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/x-vcard")
    ) { uri ->
        if (uri != null) {
            onRememberSelection(selection)
            val vcf = VCardGenerator.generateCustomShareVCard(profile, selection)
            ShareHelper.writeTextToUri(context, uri, vcf)
                .onSuccess { onFeedback("Saved selected contact file (.vcf).", false) }
                .onFailure { onFeedback("Failed to save contact file: ${it.localizedMessage}", true) }
        }
    }

    BackHandler(enabled = step == 2) {
        step = 1
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (step == 1) "Custom Share · Step 1 of 2" else "Review & Share · Step 2 of 2")
                },
                navigationIcon = {
                    IconButton(
                        onClick = { if (step == 2) step = 1 else onNavigateBack() },
                        modifier = Modifier.testTag("custom_share_back_button")
                    ) {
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
                if (step == 1) {
                    // STEP 1 — SELECT INFORMATION
                    Text(
                        text = "Choose exactly what to share from \"${profile.effectiveLabel}\". Addresses, social profiles, and custom fields are excluded automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                selection = selection.copy(
                                    includeTitle = profile.title.isNotBlank(),
                                    includeOrganization = profile.organization.isNotBlank(),
                                    selectedPhoneIds = profile.validPhones.map { it.id },
                                    selectedEmailIds = profile.validEmails.map { it.id }
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_share_select_all")
                        ) {
                            Text("Select All")
                        }
                        OutlinedButton(
                            onClick = {
                                selection = selection.copy(
                                    includeTitle = false,
                                    includeOrganization = false,
                                    selectedPhoneIds = emptyList(),
                                    selectedEmailIds = emptyList()
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_share_clear_all")
                        ) {
                            Text("Clear All")
                        }
                    }

                    // Mandatory Full Name
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Always included",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Full Name (Required)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = profile.fullName.ifBlank { profile.effectiveLabel },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }

                    // Professional Role Fields
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "PROFESSIONAL IDENTITY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            SelectableItemRow(
                                label = "Professional Title",
                                value = profile.title.ifBlank { "Not added to this profile" },
                                available = profile.title.isNotBlank(),
                                checked = selection.includeTitle && profile.title.isNotBlank(),
                                onCheckedChange = { selection = selection.copy(includeTitle = it) }
                            )
                            SelectableItemRow(
                                label = "Organization",
                                value = profile.organization.ifBlank { "Not added to this profile" },
                                available = profile.organization.isNotBlank(),
                                checked = selection.includeOrganization && profile.organization.isNotBlank(),
                                onCheckedChange = { selection = selection.copy(includeOrganization = it) }
                            )
                        }
                    }

                    // Phone Numbers
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "PHONE NUMBERS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            if (profile.validPhones.isEmpty()) {
                                Text(
                                    text = "No phone numbers saved on this profile.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                profile.validPhones.forEach { phone ->
                                    val checked = phone.id in selection.selectedPhoneIds
                                    SelectableItemRow(
                                        label = phone.displayLabel,
                                        value = phone.formattedNumber,
                                        available = true,
                                        checked = checked,
                                        onCheckedChange = { isSelected ->
                                            val updated = if (isSelected) {
                                                (selection.selectedPhoneIds + phone.id).distinct()
                                            } else {
                                                selection.selectedPhoneIds - phone.id
                                            }
                                            selection = selection.copy(selectedPhoneIds = updated)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Email Addresses
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "EMAIL ADDRESSES",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            if (profile.validEmails.isEmpty()) {
                                Text(
                                    text = "No email addresses saved on this profile.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                profile.validEmails.forEach { email ->
                                    val checked = email.id in selection.selectedEmailIds
                                    SelectableItemRow(
                                        label = email.displayLabel,
                                        value = email.address.trim(),
                                        available = true,
                                        checked = checked,
                                        onCheckedChange = { isSelected ->
                                            val updated = if (isSelected) {
                                                (selection.selectedEmailIds + email.id).distinct()
                                            } else {
                                                selection.selectedEmailIds - email.id
                                            }
                                            selection = selection.copy(selectedEmailIds = updated)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { step = 2 },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("custom_share_continue_button")
                    ) {
                        Text("Review & Share")
                    }
                } else {
                    // STEP 2 — REVIEW AND SHARE
                    Text(
                        text = "Exact contact details that will be encoded in both the QR code and .vcf file:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ReviewRow("Full Name", profile.fullName.ifBlank { profile.effectiveLabel })
                            if (selection.includeTitle && profile.title.isNotBlank()) {
                                ReviewRow("Title", profile.title)
                            }
                            if (selection.includeOrganization && profile.organization.isNotBlank()) {
                                ReviewRow("Organization", profile.organization)
                            }
                            val selectedPhones = profile.validPhones.filter { it.id in selection.selectedPhoneIds }
                            selectedPhones.forEach { phone ->
                                ReviewRow("Phone (${phone.displayLabel})", phone.formattedNumber)
                            }
                            val selectedEmails = profile.validEmails.filter { it.id in selection.selectedEmailIds }
                            selectedEmails.forEach { email ->
                                ReviewRow("Email (${email.displayLabel})", email.address.trim())
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onRememberSelection(selection)
                            onShowCustomQr(selection)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("custom_share_show_qr_button")
                    ) {
                        Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Show QR Code")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onRememberSelection(selection)
                                val vcf = VCardGenerator.generateCustomShareVCard(profile, selection)
                                val file = VCardGenerator.buildSuggestedFileName(profile, isCustomShare = true)
                                ShareHelper.shareVCardFile(context, file, vcf).onFailure {
                                    onFeedback("Sharing unavailable; use Save VCF File instead.", true)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_share_vcf_button")
                        ) {
                            Icon(Icons.Outlined.ContactPage, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share VCF")
                        }

                        OutlinedButton(
                            onClick = {
                                val file = VCardGenerator.buildSuggestedFileName(profile, isCustomShare = true)
                                saveVcfLauncher.launch(file)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_save_vcf_button")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save VCF")
                        }
                    }

                    TextButton(
                        onClick = { step = 1 },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_share_return_selection")
                    ) {
                        Text("Return to Selection")
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SelectableItemRow(
    label: String,
    value: String,
    available: Boolean,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            enabled = available,
            onCheckedChange = onCheckedChange
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (available) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = if (available) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun ReviewRow(label: String, value: String) {
    Column {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
