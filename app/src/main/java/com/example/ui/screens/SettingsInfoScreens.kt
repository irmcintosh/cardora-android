package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig

enum class LegalDocumentType(val title: String) {
    PRIVACY("Privacy Policy"),
    TERMS("Terms of Use"),
    LICENSES("Open-Source Licenses")
}

private data class FaqQuestion(
    val question: String,
    val answer: String
)

private data class FaqCategory(
    val id: String,
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val items: List<FaqQuestion>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpFaqScreen(
    onNavigateBack: () -> Unit
) {
    val categories = remember {
        listOf(
            FaqCategory(
                id = "getting_started",
                icon = Icons.Outlined.AutoAwesome,
                title = "Getting started",
                subtitle = "Create and manage your business cards",
                items = listOf(
                    FaqQuestion(
                        question = "Creating your first business card",
                        answer = "When you open Cardora for the first time, tap Create Your First Card (or use the optional demo card) to enter your name, professional role, phone numbers, email addresses, websites, and links. You can also add a profile photo or cover image using Android's system photo picker."
                    ),
                    FaqQuestion(
                        question = "Editing profile information",
                        answer = "On My Card, tap the top-right menu (⋮) and choose Edit Profile, or open the Profiles tab, tap the card's menu icon (⋯), and select Edit Profile. Empty optional fields are hidden automatically on your rendered card."
                    )
                )
            ),
            FaqCategory(
                id = "profiles",
                icon = Icons.Outlined.Groups,
                title = "Profiles",
                subtitle = "Multiple cards and profile behavior",
                items = listOf(
                    FaqQuestion(
                        question = "Creating multiple business cards",
                        answer = "Open the Profiles tab and tap + New Card to maintain separate identities—such as corporate, consulting, or event cards—each with its own contact details, style, and accent color."
                    ),
                    FaqQuestion(
                        question = "Understanding Primary and Featured cards",
                        answer = "Your Primary card is saved across app restarts and serves as the default card when you open the Share tab. Your Featured card is also saved across app restarts and determines which card appears in the foreground when My Cards opens."
                    ),
                    FaqQuestion(
                        question = "Switching and browsing cards",
                        answer = "Swipe horizontally or expand your wallet stack in My Cards to browse cards temporarily. To change defaults, open a card's menu (⋯) and choose Set as Featured or Set as Primary. Browsing, expanding the stack, or temporarily sharing another card never alters your Primary or Featured designation."
                    ),
                    FaqQuestion(
                        question = "Using the wallet-style profile stack",
                        answer = "Swipe down on the collapsed card stack (or tap the card stack) in the Profiles tab to fan open all saved cards. Tap any card to bring it into the foreground, or swipe up to collapse the stack."
                    )
                )
            ),
            FaqCategory(
                id = "sharing",
                icon = Icons.Outlined.Share,
                title = "Sharing",
                subtitle = "QR codes, VCF files and Custom Share",
                items = listOf(
                    FaqQuestion(
                        question = "Full-contact QR codes",
                        answer = "Open the Share tab to display your scannable contact QR code immediately. Tap the QR code to enlarge it into a high-contrast full-screen view, or use Share QR and Save QR right underneath."
                    ),
                    FaqQuestion(
                        question = "Custom Share",
                        answer = "Choose Custom Share on the Share tab when you want to share only selected phone numbers, emails, websites, or organization details—for instance, sharing a personal phone or single email at an event."
                    ),
                    FaqQuestion(
                        question = "VCF files",
                        answer = "Use Share VCF or Save VCF to export a standard .vcf (vCard 3.0) contact file compatible with Android, iOS, macOS, and desktop address books."
                    ),
                    FaqQuestion(
                        question = "Sharing without an internet connection",
                        answer = "Full-contact QR codes, Custom Share QR codes, and .vcf exports are generated 100% locally on your device. Recipients can scan your QR code with any modern smartphone camera with zero app install or internet required."
                    )
                )
            ),
            FaqCategory(
                id = "google_wallet",
                icon = Icons.Outlined.Wallet,
                title = "Google Wallet",
                subtitle = "Adding and managing digital passes",
                items = listOf(
                    FaqQuestion(
                        question = "Adding business cards to Google Wallet",
                        answer = "Open Add to Google Wallet from My Card, Share, Profiles, or Settings -> Integrations -> Google Wallet. When live pass issuance is configured and supported on your device, tapping Add to Google Wallet saves your pass directly to Google Wallet."
                    ),
                    FaqQuestion(
                        question = "Understanding Wallet previews",
                        answer = "The pass card shown inside Cardora is an in-app visual preview of your identity and QR code. It is clearly labeled Preview until a pass is actually issued and saved to Google Wallet."
                    ),
                    FaqQuestion(
                        question = "Managing and updating passes",
                        answer = "Each profile uses a consistent pass identifier so updating an already-issued pass refreshes it in place instead of creating duplicates. To remove a pass, open the Google Wallet app directly and remove it from there."
                    ),
                    FaqQuestion(
                        question = "Wallet availability and limitations",
                        answer = "Live Google Wallet pass issuance requires both Google Wallet API availability on your Android device and a configured Cardora signing backend with an approved Google Wallet Issuer ID. If unavailable, Cardora clearly informs you rather than creating placeholder passes."
                    )
                )
            ),
            FaqCategory(
                id = "hosted_cards",
                icon = Icons.Outlined.CloudUpload,
                title = "Hosted business cards",
                subtitle = "Publishing and sharing online cards",
                items = listOf(
                    FaqQuestion(
                        question = "Publishing a business card",
                        answer = "From the Share tab under Online sharing, open Hosted Business Card to choose which fields to publish and generate a public HTTPS profile link when a hosting backend is configured."
                    ),
                    FaqQuestion(
                        question = "Sharing a public link",
                        answer = "Once a card is published, you can copy its HTTPS URL or open a dedicated scannable link QR code for resumes, slides, or email signatures."
                    ),
                    FaqQuestion(
                        question = "Updating and unpublishing a card",
                        answer = "You can republish updated profile details or unpublish a hosted card at any time from the Hosted Business Card screen. Deleting local app data does not automatically unpublish cards already hosted externally."
                    )
                )
            ),
            FaqCategory(
                id = "backup_restore",
                icon = Icons.Outlined.Backup,
                title = "Backup & restore",
                subtitle = "Creating and restoring backups",
                items = listOf(
                    FaqQuestion(
                        question = "Creating backups",
                        answer = "In Settings -> Data & storage -> Create Backup, Cardora exports a portable .json backup file containing your profiles, styles, primary card preference, and embedded profile/cover photos along with a SHA-256 integrity checksum."
                    ),
                    FaqQuestion(
                        question = "Restoring saved profiles",
                        answer = "Choose Restore Backup in Settings and pick a saved Cardora backup file. Cardora validates the schema and checksum first and presents a preview before atomically restoring your profiles."
                    ),
                    FaqQuestion(
                        question = "Protecting personal information",
                        answer = "Backup files contain your contact information and embedded photos in plain structured form so they remain portable—store exported backup files in a trusted location you control."
                    )
                )
            ),
            FaqCategory(
                id = "privacy_security",
                icon = Icons.Outlined.Shield,
                title = "Privacy & security",
                subtitle = "Local storage and integrations",
                items = listOf(
                    FaqQuestion(
                        question = "Local data storage",
                        answer = "All profiles, cropped images, styles, and app preferences are stored locally on your device using Android's private app storage. Cardora requires no account and includes no ad SDKs or analytics trackers."
                    ),
                    FaqQuestion(
                        question = "Publicly published information",
                        answer = "Nothing leaves your device unless you intentionally share a QR code or contact file, publish an optional Hosted Business Card, or save a pass to Google Wallet."
                    ),
                    FaqQuestion(
                        question = "External integrations",
                        answer = "Hosted Business Cards and Google Wallet pass signing use explicit user-initiated HTTPS requests when configured. Service account keys or signing secrets are never shipped inside the Android app."
                    )
                )
            )
        )
    }

    var expandedCategoryId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Help & FAQ") },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("help_back_button")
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
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.widthIn(max = 600.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    categories.forEachIndexed { index, category ->
                        val isExpanded = expandedCategoryId == category.id
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        expandedCategoryId = if (isExpanded) null else category.id
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp)
                                    .testTag("help_category_${category.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(
                                    imageVector = category.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = category.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = category.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (isExpanded) "Collapse ${category.title}" else "Expand ${category.title}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            AnimatedVisibility(
                                visible = isExpanded,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    category.items.forEach { faq ->
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = faq.question,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = faq.answer,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (index < categories.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private const val DEVELOPER_MODE_REQUIRED_TAPS = 7

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutCardoraScreen(
    onNavigateBack: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenTermsOfUse: () -> Unit,
    onOpenLicenses: () -> Unit,
    isDeveloperModeEnabled: Boolean = false,
    onEnableDeveloperMode: () -> Unit = {},
    onFeedback: (String, Boolean) -> Unit = { _, _ -> }
) {
    var versionTapCount by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About Cardora") },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("about_back_button")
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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Brand Hero Block
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Wallet,
                            contentDescription = "Cardora logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = "Cardora",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Your identity. Wherever you go.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (isDeveloperModeEnabled) {
                                    onFeedback("Developer mode is already enabled.", false)
                                } else {
                                    versionTapCount += 1
                                    val remaining = DEVELOPER_MODE_REQUIRED_TAPS - versionTapCount
                                    when {
                                        remaining <= 0 -> {
                                            versionTapCount = 0
                                            onEnableDeveloperMode()
                                            onFeedback("Developer mode enabled", false)
                                        }
                                        remaining <= 3 -> {
                                            onFeedback(
                                                "You are $remaining step${if (remaining == 1) "" else "s"} away from enabling developer mode.",
                                                false
                                            )
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("about_version_text"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = "A modern digital business card wallet for professionals. Create, organize, and share multiple professional identities using offline QR codes, contact files, optional hosted web cards, and Google Wallet passes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                // Links Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AboutLinkRow(
                            icon = Icons.Outlined.Lock,
                            title = "Privacy Policy",
                            onClick = onOpenPrivacyPolicy,
                            testTag = "about_privacy_row"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AboutLinkRow(
                            icon = Icons.Outlined.Description,
                            title = "Terms of Use",
                            onClick = onOpenTermsOfUse,
                            testTag = "about_terms_row"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AboutLinkRow(
                            icon = Icons.Outlined.Shield,
                            title = "Open-Source Licenses",
                            onClick = onOpenLicenses,
                            testTag = "about_licenses_row"
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalDocumentScreen(
    type: LegalDocumentType,
    onNavigateBack: () -> Unit
) {
    val sections: List<Pair<String, String>> = remember(type) {
        when (type) {
            LegalDocumentType.PRIVACY -> listOf(
                "Local-first storage" to "Cardora stores all business card profiles, contact details, styles, preferences, cropped profile photographs, and cover images locally on your device using Android's private storage.",
                "No tracking or accounts" to "Cardora does not require an account and contains no third-party advertising SDKs, analytics trackers, or background data harvesting.",
                "User-initiated sharing" to "QR codes and .vcf contact files are generated locally on your device. Information is shared only when you show a QR code, export a file, or invoke Android's system share sheet.",
                "Optional online features" to "If you explicitly choose to publish a Hosted Business Card or issue a Google Wallet pass (when configured), only the profile data required for that card or pass is transmitted over HTTPS to your configured endpoint.",
                "Deleting your data" to "You can delete individual profiles or use Settings -> Advanced -> Delete Local Data to remove all local records and cached images from this device. Removing local data does not automatically unpublish hosted web cards or delete passes already saved inside Google Wallet."
            )
            LegalDocumentType.TERMS -> listOf(
                "Ownership of your content" to "You retain full ownership and responsibility for all personal, company, and contact details, photographs, logos, and links you create or share with Cardora.",
                "Acceptable use" to "Ensure you have permission to include any third-party trademarks, company names, logos, or URLs on your digital cards and any publicly hosted profile links.",
                "External integrations" to "Optional Hosted Business Cards and Google Wallet passes depend on external service availability and are subject to the terms of your hosting service and Google Wallet.",
                "Local backups" to "Exported backup files preserve your cards and photos locally. Because backups are unencrypted portable archives, store and share them carefully."
            )
            LegalDocumentType.LICENSES -> listOf(
                "Jetpack Compose, Material 3 & AndroidX" to "UI toolkit, Room persistence, Navigation Compose, and DataStore Preferences — Licensed under the Apache License, Version 2.0.",
                "ZXing Core" to "On-device QR code matrix encoding — Licensed under the Apache License, Version 2.0.",
                "Coil" to "Local image loading and display — Licensed under the Apache License, Version 2.0.",
                "OkHttp, Retrofit & Moshi" to "Optional HTTPS client and structured serialization — Licensed under the Apache License, Version 2.0.",
                "Google Play Services Wallet (Pay SDK)" to "Optional Google Wallet pass availability & save flow — Subject to Google APIs Terms of Service.",
                "Bundled Fonts" to "Plus Jakarta Sans, Cormorant Garamond, and JetBrains Mono — Licensed under the SIL Open Font License (OFL)."
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(type.title) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("legal_back_button")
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                sections.forEach { (heading, body) ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = heading,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
