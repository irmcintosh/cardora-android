package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.ui.components.BusinessCardRenderer
import com.example.ui.components.CardInteractions
import com.example.ui.components.CardRenderMode
import com.example.ui.theme.CardoraTheme

/**
 * Full-card preview destination opened from "View full card" inside Appearance.
 *
 * Displays the complete card layout (all populated profile fields, visibility rules,
 * saved photos/cover image) using the current unsaved draft appearance without saving
 * or modifying Primary, Active, Share, or Wallet state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceFullPreviewScreen(
    profile: BusinessCardProfile,
    draftAppearance: CardAppearance,
    currentThemeMode: AppThemeMode,
    onNavigateBack: () -> Unit
) {
    val previewIsDark = when (currentThemeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Full Card Preview",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${draftAppearance.style.displayName} · ${draftAppearance.accent.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("appearance_full_preview_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Appearance"
                        )
                    }
                },
                modifier = Modifier.testTag("appearance_full_preview_top_bar")
            )
        }
    ) { innerPadding ->
        CardoraTheme(
            themeMode = currentThemeMode,
            accentPreset = draftAppearance.accent
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BusinessCardRenderer(
                        profile = profile.copy(appearance = draftAppearance),
                        appearanceOverride = draftAppearance,
                        renderMode = CardRenderMode.FULL,
                        isDarkSurface = previewIsDark,
                        interactions = CardInteractions(interactive = false),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .testTag("appearance_full_preview_card")
                    )

                    Text(
                        text = "Unsaved preview · Return to Appearance to edit or save",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("appearance_full_preview_hint")
                    )
                }
            }
        }
    }
}
