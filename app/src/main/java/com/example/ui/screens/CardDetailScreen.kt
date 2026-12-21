package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.ui.components.BusinessCardRenderer
import com.example.ui.components.CardAvatar
import com.example.ui.components.CardInteractions
import com.example.ui.theme.accentColor
import com.example.ui.theme.accentContainer
import com.example.util.ShareHelper

/**
 * Dedicated Complete Business Card viewing destination opened by tapping a wallet card
 * in My Cards or tapping the Primary home-screen widget shortcut.
 *
 * Displays all supported profile information, saved appearance, visibility preferences,
 * and interactive contact actions with natural vertical scrolling.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardDetailScreen(
    profile: BusinessCardProfile,
    isPrimaryProfile: Boolean,
    isFeaturedProfile: Boolean,
    themeMode: AppThemeMode,
    onNavigateBack: () -> Unit,
    onEditCard: (String) -> Unit,
    onCustomizeAppearance: (String) -> Unit,
    onOpenShare: (String) -> Unit,
    onOpenWallet: (String) -> Unit,
    onFeedback: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    var showCardActionsSheet by rememberSaveable { mutableStateOf(false) }

    BackHandler {
        onNavigateBack()
    }

    val interactions = CardInteractions(
        interactive = true,
        onCall = { dialable ->
            ShareHelper.dialPhone(context, dialable).onFailure {
                onFeedback("No phone dialer app available.", true)
            }
        },
        onEmail = { email ->
            ShareHelper.sendEmail(context, email).onFailure {
                onFeedback("No email app available.", true)
            }
        },
        onOpenUrl = { url ->
            ShareHelper.openUrl(context, url).onFailure {
                onFeedback("Unable to open link: $url", true)
            }
        },
        onOpenLocation = { loc ->
            ShareHelper.openLocationInMaps(context, loc).onFailure {
                onFeedback("No maps application available.", true)
            }
        },
        onCopy = { label, value ->
            if (ShareHelper.copyToClipboard(context, label, value)) {
                onFeedback("Copied $label to clipboard.", false)
            } else {
                onFeedback("Could not copy to clipboard.", true)
            }
        }
    )

    if (showCardActionsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCardActionsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            CardDetailActionsSheetContent(
                profile = profile,
                isDark = isDark,
                onClose = { showCardActionsSheet = false },
                onEditProfile = {
                    showCardActionsSheet = false
                    onEditCard(profile.id)
                },
                onCustomizeAppearance = {
                    showCardActionsSheet = false
                    onCustomizeAppearance(profile.id)
                },
                onShareThisCard = {
                    showCardActionsSheet = false
                    onOpenShare(profile.id)
                },
                onAddToGoogleWallet = {
                    showCardActionsSheet = false
                    onOpenWallet(profile.id)
                }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = profile.effectiveLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .testTag("card_detail_title")
                        )
                        if (isPrimaryProfile || isFeaturedProfile) {
                            CardDetailStatusBadge(
                                text = if (isPrimaryProfile) "Primary" else "Featured",
                                isPrimary = isPrimaryProfile
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("card_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to My Cards"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showCardActionsSheet = true },
                        modifier = Modifier.testTag("card_detail_overflow_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Card actions"
                        )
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
                BusinessCardRenderer(
                    profile = profile,
                    isDarkSurface = isDark,
                    interactions = interactions,
                    modifier = Modifier.testTag("card_detail_renderer")
                )

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun CardDetailStatusBadge(
    text: String,
    isPrimary: Boolean
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isPrimary) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        modifier = Modifier.testTag("card_detail_status_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isPrimary) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isPrimary) {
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

@Composable
private fun CardDetailActionsSheetContent(
    profile: BusinessCardProfile,
    isDark: Boolean,
    onClose: () -> Unit,
    onEditProfile: () -> Unit,
    onCustomizeAppearance: () -> Unit,
    onShareThisCard: () -> Unit,
    onAddToGoogleWallet: () -> Unit
) {
    val accent = profile.appearance.accent.accentColor(isDark = isDark)
    val accentBg = profile.appearance.accent.accentContainer(isDark = isDark)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
            .testTag("card_detail_actions_sheet")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CardAvatar(
                profile = profile,
                accent = accent,
                accentContainer = accentBg,
                size = 44.dp,
                borderWidth = 1.5.dp,
                borderColor = accent.copy(alpha = 0.7f)
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = profile.fullName.ifBlank { profile.effectiveLabel },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = profile.effectiveLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("card_detail_sheet_close")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close card actions",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(4.dp))

        CardDetailSheetRow(
            icon = Icons.Outlined.Edit,
            label = "Edit Profile",
            onClick = onEditProfile,
            testTag = "card_detail_sheet_edit"
        )
        CardDetailSheetRow(
            icon = Icons.Outlined.Palette,
            label = "Customize Appearance",
            onClick = onCustomizeAppearance,
            testTag = "card_detail_sheet_appearance"
        )
        CardDetailSheetRow(
            icon = Icons.Outlined.Share,
            label = "Share Card",
            onClick = onShareThisCard,
            testTag = "card_detail_sheet_share"
        )
        CardDetailSheetRow(
            icon = Icons.Outlined.Wallet,
            label = if (profile.walletConfig.isIssued) "Manage Google Wallet" else "Add to Google Wallet",
            onClick = onAddToGoogleWallet,
            testTag = "card_detail_sheet_wallet"
        )
    }
}

@Composable
private fun CardDetailSheetRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            modifier = Modifier.size(18.dp)
        )
    }
}
