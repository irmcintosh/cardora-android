package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CardStyle
import com.example.model.MinimalSection
import com.example.ui.components.BusinessCardRenderer
import com.example.ui.components.CardInteractions
import com.example.ui.components.CardRenderMode
import com.example.ui.theme.CardoraTheme
import com.example.ui.theme.accentColor
import com.example.ui.theme.swatchColor
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceEditorScreen(
    profile: BusinessCardProfile,
    currentThemeMode: AppThemeMode,
    initialDraftOverride: CardAppearance? = null,
    onDraftChanged: (CardAppearance) -> Unit = {},
    onOpenFullPreview: (CardAppearance) -> Unit = {},
    onSave: (CardAppearance) -> Unit,
    onCancel: () -> Unit
) {
    val styles = CardStyle.entries
    val accents = AccentPreset.entries
    val scope = rememberCoroutineScope()

    val initialAppearance = remember(profile.id) {
        initialDraftOverride ?: profile.appearance
    }
    var draftAppearance by remember(profile.id) { mutableStateOf(initialAppearance) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showMinimalSectionsEditor by remember { mutableStateOf(false) }

    val initialStyleIndex = remember(profile.id) {
        styles.indexOf(initialAppearance.style).coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialStyleIndex,
        pageCount = { styles.size }
    )
    val swatchListState = rememberLazyListState()

    // Keep draftAppearance.style synchronized with horizontal swipes in the carousel
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                val swipedStyle = styles.getOrElse(page) { CardStyle.CLASSIC }
                if (draftAppearance.style != swipedStyle) {
                    draftAppearance = draftAppearance.copy(style = swipedStyle)
                }
            }
    }

    LaunchedEffect(draftAppearance) {
        onDraftChanged(draftAppearance)
    }

    // Scroll the currently active accent color swatch into view when opening Appearance
    LaunchedEffect(profile.id) {
        val savedAccentIdx = accents.indexOf(initialAppearance.accent).coerceAtLeast(0)
        if (savedAccentIdx > 2) {
            swatchListState.scrollToItem((savedAccentIdx - 2).coerceAtLeast(0))
        } else {
            swatchListState.scrollToItem(0)
        }
    }

    val hasUnsavedChanges = draftAppearance != profile.appearance

    fun requestBackWithPrompt() {
        if (hasUnsavedChanges) showDiscardDialog = true else onCancel()
    }

    BackHandler { requestBackWithPrompt() }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard appearance changes?") },
            text = { Text("Your unsaved card design or accent color adjustments will be lost.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onCancel()
                    },
                    modifier = Modifier.testTag("appearance_confirm_discard")
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing") }
            }
        )
    }

    val previewIsDark = when (currentThemeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val selectedAccentColor = draftAppearance.accent.accentColor(isDark = previewIsDark)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Appearance") },
                modifier = Modifier.testTag("appearance_top_bar"),
                navigationIcon = {
                    IconButton(
                        onClick = ::requestBackWithPrompt,
                        modifier = Modifier.testTag("appearance_cancel_nav")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            val defaults = CardAppearance()
                            draftAppearance = defaults
                            val defaultStyleIndex = styles.indexOf(defaults.style).coerceAtLeast(0)
                            val defaultAccentIndex = accents.indexOf(defaults.accent).coerceAtLeast(0)
                            scope.launch {
                                pagerState.animateScrollToPage(defaultStyleIndex)
                            }
                            scope.launch {
                                swatchListState.animateScrollToItem(defaultAccentIndex)
                            }
                        },
                        modifier = Modifier.testTag("appearance_restore_defaults")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Defaults")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 2.dp,
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("appearance_cancel_button")
                    ) {
                        Text("Cancel", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = { onSave(draftAppearance) },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1.35f)
                            .height(48.dp)
                            .testTag("appearance_save_button")
                    ) {
                        Text("Save Appearance", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    ) { innerPadding ->
        val density = LocalDensity.current
        val pageHeightsPx = remember(profile.id, draftAppearance.minimalSections) {
            mutableStateMapOf<Int, Int>()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val measuredCurrentDp = pageHeightsPx[pagerState.currentPage]?.let { px ->
                with(density) { px.toDp() }
            }
            val animatedPagerHeight by animateDpAsState(
                targetValue = measuredCurrentDp ?: 240.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "appearance_pager_height"
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 640.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1. Selected Card Design Name & Counter
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = draftAppearance.style.displayName,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("appearance_design_name")
                        )
                        Text(
                            text = "Design ${pagerState.currentPage + 1} of ${styles.size}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("appearance_design_counter")
                        )
                    }

                    // 2. Unclipped Representative Card Design Carousel
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (measuredCurrentDp != null) {
                                    Modifier.height(animatedPagerHeight)
                                } else {
                                    Modifier.wrapContentHeight()
                                }
                            ),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        CardoraTheme(
                            themeMode = currentThemeMode,
                            accentPreset = draftAppearance.accent
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                contentPadding = PaddingValues(horizontal = 24.dp),
                                pageSpacing = 14.dp,
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("appearance_design_pager")
                            ) { page ->
                                val pageStyle = styles[page]
                                val pageAppearance = draftAppearance.copy(style = pageStyle)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight(align = Alignment.Top, unbounded = true),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    BusinessCardRenderer(
                                        profile = profile.copy(appearance = pageAppearance),
                                        appearanceOverride = pageAppearance,
                                        renderMode = CardRenderMode.PREVIEW,
                                        isDarkSurface = previewIsDark,
                                        interactions = CardInteractions(interactive = false),
                                        modifier = Modifier
                                            .onSizeChanged { size ->
                                                if (size.height > 0 && pageHeightsPx[page] != size.height) {
                                                    pageHeightsPx[page] = size.height
                                                }
                                            }
                                            .testTag("appearance_preview_card_${pageStyle.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        if (pagerState.currentPage > 0) {
                            PagerArrowButton(
                                isNext = false,
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 2.dp)
                                    .testTag("appearance_prev_design")
                            )
                        }

                        if (pagerState.currentPage < styles.lastIndex) {
                            PagerArrowButton(
                                isNext = true,
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(styles.lastIndex))
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 2.dp)
                                    .testTag("appearance_next_design")
                            )
                        }
                    }

                // 3. Seven Small Pagination Dots (visually distinct from larger accent swatches)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val dotTouchWidth = (maxWidth / styles.size.toFloat()).coerceAtMost(48.dp)
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        styles.forEachIndexed { index, style ->
                            val isSelected = pagerState.currentPage == index
                            val dotWidth by animateDpAsState(
                                targetValue = if (isSelected) 16.dp else 7.dp,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "dot_width"
                            )
                            val dotColor by animateColorAsState(
                                targetValue = if (isSelected) {
                                    selectedAccentColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                },
                                label = "dot_color"
                            )

                            Box(
                                modifier = Modifier
                                    .width(dotTouchWidth)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(role = Role.Tab) {
                                        draftAppearance = draftAppearance.copy(style = style)
                                        scope.launch {
                                            pagerState.animateScrollToPage(index)
                                        }
                                    }
                                    .semantics {
                                        contentDescription = "${style.displayName} design, ${index + 1} of ${styles.size}"
                                        selected = isSelected
                                    }
                                    .testTag("appearance_dot_${style.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(dotWidth)
                                        .height(7.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                            }
                        }
                    }
                }

                    // 3b. Concise preview clarification + subtle full-card preview trigger
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Design preview · Selected profile information",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("appearance_preview_description")
                        )
                        TextButton(
                            onClick = { onOpenFullPreview(draftAppearance) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("appearance_view_full_card")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "View full card",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                // 4. Accent Color Selector (12 curated circular swatches)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Accent color",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = draftAppearance.accent.displayName,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = selectedAccentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("appearance_selected_accent_name")
                        )
                    }

                    LazyRow(
                        state = swatchListState,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("appearance_accent_row")
                    ) {
                        itemsIndexed(accents, key = { _, preset -> preset.name }) { index, preset ->
                            val isSelected = draftAppearance.accent == preset
                            val swatch = preset.swatchColor()
                            val checkTint = if (swatch.luminance() > 0.42f) {
                                Color(0xFF0B1220)
                            } else {
                                Color.White
                            }

                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.RadioButton) {
                                        draftAppearance = draftAppearance.copy(accent = preset)
                                        scope.launch {
                                            swatchListState.animateScrollToItem(index)
                                        }
                                    }
                                    .semantics {
                                        contentDescription = "${preset.displayName} accent color"
                                        selected = isSelected
                                    }
                                    .testTag("accent_option_${preset.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .border(
                                                width = 2.dp,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                shape = CircleShape
                                            )
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(if (isSelected) 40.dp else 42.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = checkTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "Swipe to explore all 12 colors",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    )
                }

                // Minimal-only optional section selector (collapsed by default to keep hierarchy uncluttered)
                if (draftAppearance.style == CardStyle.MINIMAL) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showMinimalSectionsEditor = !showMinimalSectionsEditor }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("minimal_sections_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Minimal visible fields (${draftAppearance.minimalSections.size}/${CardAppearance.MAX_MINIMAL_SECTIONS})",
                                style = MaterialTheme.typography.labelLarge,
                                color = selectedAccentColor
                            )
                            Icon(
                                imageVector = if (showMinimalSectionsEditor) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (showMinimalSectionsEditor) "Collapse fields" else "Customize fields",
                                tint = selectedAccentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        AnimatedVisibility(
                            visible = showMinimalSectionsEditor,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Select up to ${CardAppearance.MAX_MINIMAL_SECTIONS} sections to show in Minimal design.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                    MinimalSection.entries.forEach { section ->
                                        val isChecked = section in draftAppearance.minimalSections
                                        val canSelectMore = draftAppearance.minimalSections.size < CardAppearance.MAX_MINIMAL_SECTIONS
                                        val enabled = isChecked || canSelectMore

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .clickable(enabled = enabled) {
                                                    val updated = if (!isChecked) {
                                                        (draftAppearance.minimalSections + section)
                                                            .distinct()
                                                            .take(CardAppearance.MAX_MINIMAL_SECTIONS)
                                                    } else {
                                                        draftAppearance.minimalSections - section
                                                    }
                                                    draftAppearance = draftAppearance.copy(minimalSections = updated)
                                                },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                enabled = enabled,
                                                onCheckedChange = { checked ->
                                                    val updated = if (checked) {
                                                        (draftAppearance.minimalSections + section)
                                                            .distinct()
                                                            .take(CardAppearance.MAX_MINIMAL_SECTIONS)
                                                    } else {
                                                        draftAppearance.minimalSections - section
                                                    }
                                                    draftAppearance = draftAppearance.copy(minimalSections = updated)
                                                }
                                            )
                                            Text(
                                                text = section.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (enabled) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun PagerArrowButton(
    isNext: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 2.dp,
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isNext) {
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight
                    } else {
                        Icons.AutoMirrored.Outlined.KeyboardArrowLeft
                    },
                    contentDescription = if (isNext) "Next design" else "Previous design",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
