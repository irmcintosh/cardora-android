package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.domain.BackupRestorePreview
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.ui.components.CardAvatar
import com.example.ui.theme.accentColor
import com.example.ui.theme.accentContainer
import com.example.util.ShareHelper
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: AppThemeMode,
    profiles: List<BusinessCardProfile>,
    restorePreview: BackupRestorePreview?,
    onSelectTheme: (AppThemeMode) -> Unit,
    onExportBackupJson: suspend () -> Result<String>,
    onInspectBackupJson: (String) -> Unit,
    onConfirmRestore: () -> Unit,
    onDismissRestorePreview: () -> Unit,
    onDeleteAllData: () -> Unit,
    onOpenWalletForProfile: (String) -> Unit,
    onOpenHelpFaq: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenTermsOfUse: () -> Unit,
    onOpenAboutCardora: () -> Unit,
    onFeedback: (String, Boolean) -> Unit,
    isDeveloperModeEnabled: Boolean = false,
    onDisableDeveloperMode: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var showWalletProfilePicker by remember { mutableStateOf(false) }

    val profileCount = profiles.size
    val issuedPassCount = remember(profiles) { profiles.count { it.walletConfig.isIssued } }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onExportBackupJson().onSuccess { json ->
                    ShareHelper.writeTextToUri(context, uri, json)
                        .onSuccess { onFeedback("Backup exported successfully.", false) }
                        .onFailure { err -> onFeedback("Backup write failed: ${err.localizedMessage}", true) }
                }.onFailure { err ->
                    onFeedback("Failed to create backup: ${err.localizedMessage}", true)
                }
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ShareHelper.readTextFromUri(context, uri)
                .onSuccess { json -> onInspectBackupJson(json) }
                .onFailure { err -> onFeedback("Could not read backup file: ${err.localizedMessage}", true) }
        }
    }

    // Restore Preview & Confirmation Dialog
    restorePreview?.let { preview ->
        val formattedDate = remember(preview.exportedAt) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(preview.exportedAt))
        }
        AlertDialog(
            onDismissRequest = onDismissRestorePreview,
            title = { Text("Restore Backup?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Backup validated (Schema v${preview.schemaVersion}, exported $formattedDate).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "• ${preview.profileCount} profile(s)\n" +
                            "• Primary card: ${preview.primaryProfileName ?: "First profile"}\n" +
                            "• ${preview.photoCount} profile photo(s), ${preview.coverCount} cover image(s)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    preview.profileSummaries.take(5).forEach { summary ->
                        Text("  – $summary", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = "Restoring will replace your current local profiles atomically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmRestore,
                    modifier = Modifier.testTag("confirm_restore_backup_button")
                ) {
                    Text("Restore Profiles")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRestorePreview) {
                    Text("Cancel")
                }
            }
        )
    }

    // Strengthened Delete Local Data Confirmation
    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text("Delete all local data?") },
            text = {
                Text(
                    "This permanently removes all $profileCount local business card profile(s), stored profile photographs, cover images, and preferences from this device. This action cannot be undone.\n\n" +
                        "Note: Previously published Hosted Business Cards or passes already added to Google Wallet are not automatically removed."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAllDialog = false
                        onDeleteAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_all_data_button")
                ) {
                    Text("Delete Everything", color = MaterialTheme.colorScheme.onError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Profile-based Google Wallet Hub Sheet when multiple profiles exist
    if (showWalletProfilePicker && profiles.isNotEmpty()) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showWalletProfilePicker = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
                    .testTag("settings_wallet_picker_sheet")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Google Wallet passes",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Select a card to preview or manage its pass",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showWalletProfilePicker = false }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(4.dp))

                profiles.forEach { profile ->
                    val accent = profile.appearance.accent.accentColor(isDark = isDark)
                    val accentBg = profile.appearance.accent.accentContainer(isDark = isDark)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable {
                                showWalletProfilePicker = false
                                onOpenWalletForProfile(profile.id)
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .testTag("settings_wallet_profile_${profile.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CardAvatar(
                            profile = profile,
                            accent = accent,
                            accentContainer = accentBg,
                            size = 42.dp,
                            borderWidth = 1.5.dp,
                            borderColor = accent.copy(alpha = 0.7f)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.effectiveLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = profile.fullName.ifBlank { profile.title },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (profile.walletConfig.isIssued) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = if (profile.walletConfig.isIssued) "Pass saved" else "Preview",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (profile.walletConfig.isIssued) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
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
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )

            // 1. APPEARANCE
            SettingsGroupSection(title = "Appearance") {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Contrast,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Application theme",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Consistent 3-option segmented selector (System / Dark / Light)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val orderedModes = listOf(AppThemeMode.SYSTEM, AppThemeMode.DARK, AppThemeMode.LIGHT)
                            orderedModes.forEach { mode ->
                                val selected = themeMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                        )
                                        .clickable { onSelectTheme(mode) }
                                        .padding(vertical = 10.dp, horizontal = 6.dp)
                                        .testTag("settings_theme_${mode.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.displayName,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. DATA & STORAGE
            SettingsGroupSection(title = "Data & storage") {
                SettingsActionRow(
                    icon = Icons.Outlined.Backup,
                    title = "Create Backup",
                    subtitle = "Export your cards and preferences",
                    onClick = {
                        if (profileCount == 0) {
                            onFeedback("Create at least one profile before exporting a backup.", true)
                        } else {
                            createBackupLauncher.launch("Cardora_Backup.json")
                        }
                    },
                    modifier = Modifier.testTag("settings_create_backup")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Outlined.Restore,
                    title = "Restore Backup",
                    subtitle = "Restore from a saved backup",
                    onClick = {
                        restoreBackupLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    modifier = Modifier.testTag("settings_restore_backup")
                )
            }

            // 3. INTEGRATIONS
            SettingsGroupSection(title = "Integrations") {
                val walletDescription = if (issuedPassCount > 0) {
                    "Manage your digital passes · $issuedPassCount pass${if (issuedPassCount == 1) "" else "es"} saved"
                } else {
                    "Manage your digital passes"
                }
                SettingsActionRow(
                    icon = Icons.Outlined.Wallet,
                    title = "Google Wallet",
                    subtitle = walletDescription,
                    onClick = {
                        when {
                            profiles.size == 1 -> onOpenWalletForProfile(profiles.first().id)
                            profiles.size > 1 -> showWalletProfilePicker = true
                            else -> onFeedback("Create a profile first to manage Google Wallet passes.", true)
                        }
                    },
                    modifier = Modifier.testTag("settings_wallet_management")
                )
            }

            // 4. SUPPORT & INFORMATION
            SettingsGroupSection(title = "Support & information") {
                SettingsActionRow(
                    icon = Icons.Outlined.HelpOutline,
                    title = "Help & FAQ",
                    subtitle = "Guides for profiles, QR sharing, backups, and Wallet",
                    onClick = onOpenHelpFaq,
                    modifier = Modifier.testTag("settings_help_faq")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Outlined.Lock,
                    title = "Privacy Policy",
                    subtitle = "Local storage and explicit sharing controls",
                    onClick = onOpenPrivacyPolicy,
                    modifier = Modifier.testTag("settings_privacy_policy")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Outlined.Description,
                    title = "Terms of Use",
                    subtitle = "Data ownership and acceptable use",
                    onClick = onOpenTermsOfUse,
                    modifier = Modifier.testTag("settings_terms_of_use")
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Outlined.Info,
                    title = "About Cardora",
                    subtitle = "Version details and open-source licenses",
                    onClick = onOpenAboutCardora,
                    modifier = Modifier.testTag("settings_about_cardora")
                )
            }

            // 5. DEVELOPER OPTIONS (shown only when developer mode is enabled)
            if (isDeveloperModeEnabled) {
                SettingsGroupSection(title = "Developer options") {
                    SettingsActionRow(
                        icon = Icons.Outlined.Code,
                        title = "Disable Developer Mode",
                        subtitle = "Hide Google Wallet technical diagnostics",
                        onClick = {
                            onDisableDeveloperMode()
                            onFeedback("Developer mode disabled.", false)
                        },
                        modifier = Modifier.testTag("settings_disable_developer_mode")
                    )
                }
            }

            // 6. ADVANCED
            SettingsGroupSection(title = "Advanced") {
                SettingsActionRow(
                    icon = Icons.Outlined.DeleteForever,
                    title = "Delete Local Data",
                    subtitle = "Remove all locally stored information",
                    isDestructive = true,
                    onClick = { showDeleteAllDialog = true },
                    modifier = Modifier.testTag("settings_delete_all_data")
                )
            }

            // 6. SUBTLE SETTINGS FOOTER
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Cardora",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Your identity. Wherever you go.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SettingsGroupSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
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
            tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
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
