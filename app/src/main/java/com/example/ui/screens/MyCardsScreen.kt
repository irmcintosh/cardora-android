package com.example.ui.screens

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.domain.WalletStackOrder
import com.example.domain.WalletStackOrdering
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.ui.components.CardoraBrandMark
import com.example.ui.components.WalletBusinessCard
import com.example.ui.theme.accentColor
import com.example.ui.theme.accentContainer
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyCardsScreen(
    profiles: List<BusinessCardProfile>,
    featuredProfileId: String?,
    viewedProfileId: String?,
    primaryProfileId: String?,
    themeMode: AppThemeMode = AppThemeMode.DARK,
    onCreateNewProfile: () -> Unit,
    onLoadSampleDemo: () -> Unit,
    onOpenCompleteCard: (String) -> Unit,
    onSetViewedProfile: (String) -> Unit,
    onSetFeaturedProfile: (String) -> Unit,
    onSetPrimaryProfile: (String) -> Unit,
    onEditProfile: (String) -> Unit,
    onCustomizeAppearance: (String) -> Unit,
    onShareProfile: (String) -> Unit,
    onDuplicateProfile: (BusinessCardProfile) -> Unit,
    onOpenWallet: (String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenHelpFaq: () -> Unit = {},
    onOpenAbout: () -> Unit = {}
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val isDarkTheme = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var showTopOverflowMenu by remember { mutableStateOf(false) }
    var menuProfileId by rememberSaveable { mutableStateOf<String?>(null) }
    var profilePendingDelete by remember { mutableStateOf<BusinessCardProfile?>(null) }
    var pendingViewedSyncId by remember { mutableStateOf<String?>(null) }

    // Persistent Featured card (default foreground card on app launch)
    val resolvedFeaturedId = remember(profiles, featuredProfileId, primaryProfileId) {
        featuredProfileId?.takeIf { id -> profiles.any { it.id == id } }
            ?: primaryProfileId?.takeIf { id -> profiles.any { it.id == id } }
            ?: profiles.lastOrNull()?.id
    }

    // Temporary Currently Viewed card while browsing (initialized from Featured on launch)
    val resolvedViewedId = remember(profiles, viewedProfileId, resolvedFeaturedId) {
        viewedProfileId?.takeIf { id -> profiles.any { it.id == id } }
            ?: resolvedFeaturedId
    }

    // Shared deterministic back-to-front stack order (used identically by collapsed peeks and expanded stack)
    val stackOrder = remember(profiles, resolvedViewedId) {
        WalletStackOrdering.computeStackOrder(
            baseProfilesBackToFront = profiles,
            viewedProfileId = resolvedViewedId
        )
    }
    val viewedProfile = stackOrder.foreground

    // Front-to-back horizontal pager order so frontmost base card is page 0 and swiping left steps deeper
    val pagerProfiles = remember(profiles) {
        WalletStackOrdering.pagerOrderFrontToBack(profiles)
    }
    val viewedPagerIndex = remember(pagerProfiles, resolvedViewedId) {
        pagerProfiles.indexOfFirst { it.id == resolvedViewedId }.coerceAtLeast(0)
    }

    LaunchedEffect(resolvedViewedId) {
        if (pendingViewedSyncId == resolvedViewedId) {
            pendingViewedSyncId = null
        }
    }

    LaunchedEffect(profiles.size) {
        if (profiles.isEmpty()) {
            isExpanded = false
            menuProfileId = null
            pendingViewedSyncId = null
        } else if (profiles.size < 2 && isExpanded) {
            isExpanded = false
        }
    }

    // Pressing system Back while wallet is expanded collapses it gracefully
    BackHandler(enabled = isExpanded) {
        isExpanded = false
    }

    val sheetTargetProfile = profiles.firstOrNull { it.id == menuProfileId }
    if (sheetTargetProfile != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { menuProfileId = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            MyCardsActionSheetContent(
                profile = sheetTargetProfile,
                isPrimary = sheetTargetProfile.id == primaryProfileId,
                isFeatured = sheetTargetProfile.id == resolvedFeaturedId,
                isDarkTheme = isDarkTheme,
                onClose = { menuProfileId = null },
                onEditProfile = {
                    menuProfileId = null
                    onEditProfile(sheetTargetProfile.id)
                },
                onCustomizeAppearance = {
                    menuProfileId = null
                    onCustomizeAppearance(sheetTargetProfile.id)
                },
                onShareCard = {
                    menuProfileId = null
                    onShareProfile(sheetTargetProfile.id)
                },
                onSetPrimary = {
                    menuProfileId = null
                    onSetPrimaryProfile(sheetTargetProfile.id)
                },
                onSetFeatured = {
                    menuProfileId = null
                    pendingViewedSyncId = sheetTargetProfile.id
                    onSetFeaturedProfile(sheetTargetProfile.id)
                    isExpanded = false
                },
                onDuplicateCard = {
                    menuProfileId = null
                    onDuplicateProfile(sheetTargetProfile)
                },
                onAddToGoogleWallet = {
                    menuProfileId = null
                    onOpenWallet(sheetTargetProfile.id)
                },
                onDeleteCard = {
                    menuProfileId = null
                    profilePendingDelete = sheetTargetProfile
                }
            )
        }
    }

    profilePendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { profilePendingDelete = null },
            title = { Text("Delete \"${target.effectiveLabel}\"?") },
            text = {
                Text("This permanently removes this local business card and its stored photos from your device. Consider creating a backup first.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProfile(target.id)
                        profilePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_profile_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.onError)
                }
            },
            dismissButton = {
                TextButton(onClick = { profilePendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    val expandedScrollState = rememberScrollState()
    val collapseThresholdPx = with(density) { 36.dp.toPx() }
    var unconsumedUpwardDragPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isExpanded) {
        unconsumedUpwardDragPx = 0f
        if (!isExpanded) {
            expandedScrollState.scrollTo(0)
        }
    }

    val expandedNestedScroll = remember(isExpanded, collapseThresholdPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (isExpanded && expandedScrollState.value >= expandedScrollState.maxValue && available.y < 0f) {
                    unconsumedUpwardDragPx += -available.y
                    if (unconsumedUpwardDragPx >= collapseThresholdPx) {
                        unconsumedUpwardDragPx = 0f
                        isExpanded = false
                    }
                } else if (available.y >= 0f) {
                    unconsumedUpwardDragPx = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                unconsumedUpwardDragPx = 0f
                return Velocity.Zero
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
        ) {
            // 1. Top Brand Bar matching approved mockup (Cardora logo + "Cardora" + overflow menu)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CardoraBrandMark(
                        size = 24.dp,
                        topColor = MaterialTheme.colorScheme.primary,
                        bottomColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                    )
                    Text(
                        text = "Cardora",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Box {
                    IconButton(
                        onClick = { showTopOverflowMenu = true },
                        modifier = Modifier.testTag("my_cards_top_overflow_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Cardora menu",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    DropdownMenu(
                        expanded = showTopOverflowMenu,
                        onDismissRequest = { showTopOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Help & FAQ") },
                            leadingIcon = { Icon(Icons.Outlined.HelpOutline, contentDescription = null) },
                            onClick = {
                                showTopOverflowMenu = false
                                onOpenHelpFaq()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("About Cardora") },
                            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                            onClick = {
                                showTopOverflowMenu = false
                                onOpenAbout()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Settings") },
                            leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                            onClick = {
                                showTopOverflowMenu = false
                                onOpenSettings()
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // 2. "My Cards" heading, card count, and outlined "+ New Card" pill button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "My Cards",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("my_cards_heading")
                    )
                    Text(
                        text = "${profiles.size} business card${if (profiles.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("my_cards_count")
                    )
                }

                Spacer(Modifier.width(12.dp))

                OutlinedButton(
                    onClick = onCreateNewProfile,
                    shape = CircleShape,
                    border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("my_cards_new_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "New Card",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // 3. Empty State (preserves the 3-tab bottom navigation shell)
            if (profiles.isEmpty() || viewedProfile == null) {
                EmptyMyCardsWalletState(
                    onCreateFirstCard = onCreateNewProfile,
                    onLoadSampleDemo = onLoadSampleDemo
                )
                return@Column
            }

            val hasMultiple = profiles.size >= 2

            // 4. Expanded Collapse Handle
            AnimatedVisibility(
                visible = isExpanded && hasMultiple,
                enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(200)) + expandVertically(tween(240)),
                exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(160)) + shrinkVertically(tween(200))
            ) {
                var handleDragY by remember { mutableFloatStateOf(0f) }
                Surface(
                    onClick = { isExpanded = false },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = { handleDragY = 0f },
                                onDragCancel = { handleDragY = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    handleDragY += dragAmount
                                    if (handleDragY < -36.dp.toPx()) {
                                        handleDragY = 0f
                                        isExpanded = false
                                    }
                                }
                            )
                        }
                        .testTag("wallet_collapse_handle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowUp,
                            contentDescription = "Collapse wallet",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Tap a card to view · Swipe up to collapse",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 5. Wallet Content Area (Expanded Overlapping List OR Collapsed Interactive Wallet)
            if (isExpanded && hasMultiple) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .nestedScroll(expandedNestedScroll)
                        .verticalScroll(expandedScrollState)
                        .testTag("my_cards_expanded_stack"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ExpandedWalletStack(
                        stackOrder = stackOrder,
                        featuredProfileId = resolvedFeaturedId,
                        primaryProfileId = primaryProfileId,
                        isDarkTheme = isDarkTheme,
                        reducedMotion = reducedMotion,
                        onOpenCardMenu = { id -> menuProfileId = id },
                        onViewAndCollapse = { chosenId ->
                            if (chosenId != viewedProfile.id) {
                                pendingViewedSyncId = chosenId
                                onSetViewedProfile(chosenId)
                            }
                            isExpanded = false
                        }
                    )
                    Spacer(Modifier.height(24.dp))
                }
            } else {
                val targetPage = remember(pagerProfiles, pendingViewedSyncId, viewedPagerIndex) {
                    val pendingIdx = pendingViewedSyncId?.let { id ->
                        pagerProfiles.indexOfFirst { it.id == id }
                    } ?: -1
                    if (pendingIdx in pagerProfiles.indices) pendingIdx else viewedPagerIndex
                }
                val pagerState = rememberPagerState(
                    initialPage = targetPage,
                    pageCount = { pagerProfiles.size }
                )

                val currentViewedIdState = rememberUpdatedState(viewedProfile.id)
                val currentPagerProfilesState = rememberUpdatedState(pagerProfiles)
                val pendingSyncState = rememberUpdatedState(pendingViewedSyncId)

                // Sync pager -> temporary Currently Viewed card when user swipes horizontally
                // Does NOT change persisted Featured or Primary card preferences
                LaunchedEffect(pagerState) {
                    snapshotFlow { pagerState.currentPage }
                        .distinctUntilChanged()
                        .drop(1)
                        .collect { page ->
                            val target = currentPagerProfilesState.value.getOrNull(page)
                            if (
                                target != null &&
                                pendingSyncState.value == null &&
                                target.id != currentViewedIdState.value
                            ) {
                                onSetViewedProfile(target.id)
                            }
                        }
                }

                // Sync Currently Viewed card -> pager when changed externally (expanded selection, Set as Featured, widget, etc.)
                LaunchedEffect(targetPage, pagerProfiles.size) {
                    if (pagerState.currentPage != targetPage && targetPage in pagerProfiles.indices) {
                        pagerState.scrollToPage(targetPage)
                    }
                }

                val paginationListState = rememberLazyListState()
                LaunchedEffect(targetPage, pagerProfiles.size) {
                    if (pagerProfiles.size > 6 && targetPage in pagerProfiles.indices) {
                        paginationListState.animateScrollToItem(targetPage)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Spacer(Modifier.height(10.dp))

                    CollapsedWalletStackWithPager(
                        stackOrder = stackOrder,
                        pagerProfiles = pagerProfiles,
                        viewedProfile = viewedProfile,
                        featuredProfileId = resolvedFeaturedId,
                        primaryProfileId = primaryProfileId,
                        pagerState = pagerState,
                        isDarkTheme = isDarkTheme,
                        reducedMotion = reducedMotion,
                        onExpand = { if (hasMultiple) isExpanded = true },
                        onOpenCompleteCard = onOpenCompleteCard,
                        onOpenCardMenu = { id -> menuProfileId = id }
                    )

                    if (hasMultiple) {
                        Spacer(Modifier.height(16.dp))

                        // Pagination dots synced with foreground Currently Viewed card (scrollable if > 6 profiles)
                        val dotAccent = viewedProfile.appearance.accent.accentColor(isDark = isDarkTheme)
                        LazyRow(
                            state = paginationListState,
                            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("my_cards_pagination")
                        ) {
                            itemsIndexed(pagerProfiles, key = { _, item -> item.id }) { index, item ->
                                val isSelected = pagerState.currentPage == index
                                val dotWidth by animateDpAsState(
                                    targetValue = if (isSelected) 16.dp else 8.dp,
                                    animationSpec = if (reducedMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "my_cards_dot_w"
                                )
                                val dotColor by animateColorAsState(
                                    targetValue = if (isSelected) {
                                        dotAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
                                    },
                                    label = "my_cards_dot_c"
                                )

                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(48.dp)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Tab) {
                                            onSetViewedProfile(item.id)
                                            scope.launch {
                                                pagerState.animateScrollToPage(index)
                                            }
                                        }
                                        .semantics {
                                            contentDescription = "Select ${item.effectiveLabel}, card ${index + 1} of ${pagerProfiles.size}"
                                            selected = isSelected
                                        }
                                        .testTag("my_cards_dot_${item.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(dotWidth)
                                            .height(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                }
                            }
                        }

                        // Downward chevron + caption (tap OR swipe down expands wallet)
                        Column(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { isExpanded = true }
                                .padding(horizontal = 20.dp, vertical = 6.dp)
                                .testTag("wallet_expand_indicator"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = "Expand card wallet",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Swipe down to view all cards",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun CollapsedWalletStackWithPager(
    stackOrder: WalletStackOrder,
    pagerProfiles: List<BusinessCardProfile>,
    viewedProfile: BusinessCardProfile,
    featuredProfileId: String?,
    primaryProfileId: String?,
    pagerState: androidx.compose.foundation.pager.PagerState,
    isDarkTheme: Boolean,
    reducedMotion: Boolean,
    onExpand: () -> Unit,
    onOpenCompleteCard: (String) -> Unit,
    onOpenCardMenu: (String) -> Unit
) {
    val hasMultiple = pagerProfiles.size >= 2
    // Nearest two background cards in the exact same back-to-front order as the expanded stack
    val collapsedPeeks = stackOrder.collapsedPeeksBackToFront
    val maxVisiblePeeks = collapsedPeeks.size
    val peekStep = 11.dp
    val topPeekTotal = peekStep * maxVisiblePeeks

    var verticalDragPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val expandThresholdPx = with(density) { 42.dp.toPx() }
    val dragOffsetDp = with(density) { (verticalDragPx.coerceIn(0f, 110f) * 0.25f).toDp() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profiles_wallet_stack")
    ) {
        val cardWidth = if (maxWidth > 440.dp) 440.dp else maxWidth
        val cardHeight = cardWidth / 1.586f

        val verticalGestureModifier = if (hasMultiple) {
            Modifier.pointerInput(pagerProfiles.size, viewedProfile.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var dragDelta = 0f
                    val dragChange = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                        if (abs(over) > 0f && over > 0f) {
                            change.consume()
                            dragDelta = over
                            verticalDragPx = dragDelta
                        }
                    }
                    if (dragChange != null) {
                        var expandedTriggered = false
                        verticalDrag(dragChange.id) { change ->
                            val dy = change.positionChange().y
                            dragDelta = (dragDelta + dy).coerceAtLeast(0f)
                            verticalDragPx = dragDelta
                            change.consume()
                            if (!expandedTriggered && dragDelta >= expandThresholdPx * 1.35f) {
                                expandedTriggered = true
                                verticalDragPx = 0f
                                onExpand()
                            }
                        }
                        if (!expandedTriggered && dragDelta >= expandThresholdPx) {
                            onExpand()
                        }
                        verticalDragPx = 0f
                    }
                }
            }
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .width(cardWidth)
                .height(topPeekTotal + cardHeight + 6.dp)
                .align(Alignment.TopCenter)
                .then(verticalGestureModifier)
        ) {
            // Nearest background cards peeking above the foreground in identical back-to-front order
            if (hasMultiple) {
                collapsedPeeks.forEachIndexed { peekIdx, backProfile ->
                    val depthFromFront = maxVisiblePeeks - peekIdx // 2 (furthest visible), 1 (nearest behind foreground)
                    val targetY = (topPeekTotal - (peekStep * depthFromFront)).coerceAtLeast(0.dp)
                    val scale = (1f - depthFromFront * 0.055f).coerceAtLeast(0.86f)
                    val scrim = (depthFromFront * 0.08f).coerceAtMost(0.24f)

                    key("peek_${backProfile.id}") {
                        WalletBusinessCard(
                            profile = backProfile,
                            isPrimary = backProfile.id == primaryProfileId,
                            isFeatured = false,
                            isSelected = false,
                            isExpanded = false,
                            isDarkTheme = isDarkTheme,
                            shadowElevation = (6 - depthFromFront * 2).coerceAtLeast(2).dp,
                            depthScrimAlpha = scrim,
                            onOverflowClick = null,
                            modifier = Modifier
                                .zIndex(peekIdx.toFloat())
                                .offset(y = targetY)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .testTag("wallet_peek_${backProfile.id}")
                        )
                    }
                }
            }

            // Foreground HorizontalPager (supports horizontal swipes + tapping foreground card)
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                userScrollEnabled = hasMultiple,
                pageSpacing = 12.dp,
                modifier = Modifier
                    .zIndex(10f)
                    .offset(y = topPeekTotal + dragOffsetDp)
                    .fillMaxWidth()
                    .height(cardHeight)
                    .testTag("my_cards_pager")
            ) { page ->
                val profile = pagerProfiles[page]
                val isForeground = pagerState.currentPage == page
                WalletBusinessCard(
                    profile = profile,
                    isPrimary = profile.id == primaryProfileId,
                    isFeatured = profile.id == featuredProfileId,
                    isSelected = isForeground,
                    isExpanded = false,
                    isDarkTheme = isDarkTheme,
                    shadowElevation = if (isForeground) 12.dp else 6.dp,
                    depthScrimAlpha = 0f,
                    onOverflowClick = if (isForeground) {
                        { onOpenCardMenu(profile.id) }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(enabled = isForeground) {
                            onOpenCompleteCard(profile.id)
                        }
                        .testTag("wallet_card_${profile.id}")
                )
            }
        }
    }
}

@Composable
private fun ExpandedWalletStack(
    stackOrder: WalletStackOrder,
    featuredProfileId: String?,
    primaryProfileId: String?,
    isDarkTheme: Boolean,
    reducedMotion: Boolean,
    onOpenCardMenu: (String) -> Unit,
    onViewAndCollapse: (String) -> Unit
) {
    val step = 144.dp
    val dpSpec = if (reducedMotion) snap<Dp>() else tween(260, easing = FastOutSlowInEasing)

    // Uses the exact same back-to-front stack order as collapsed peeks; expansion changes spacing only
    val orderedProfiles = stackOrder.orderedBackToFront
    val viewedProfileId = stackOrder.foreground?.id

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val cardWidth = if (maxWidth > 440.dp) 440.dp else maxWidth
        val cardHeight = cardWidth / 1.586f
        val totalHeight by animateDpAsState(
            targetValue = (step * (orderedProfiles.size - 1).coerceAtLeast(0)) + cardHeight + 12.dp,
            animationSpec = dpSpec,
            label = "expanded_stack_height"
        )

        Box(
            modifier = Modifier
                .width(cardWidth)
                .height(totalHeight)
                .align(Alignment.TopCenter)
        ) {
            orderedProfiles.forEachIndexed { index, profile ->
                val isCardViewed = profile.id == viewedProfileId
                val isCardFeatured = profile.id == featuredProfileId
                key(profile.id) {
                    val interactionSource = remember { MutableInteractionSource() }
                    WalletBusinessCard(
                        profile = profile,
                        isPrimary = profile.id == primaryProfileId,
                        isFeatured = isCardFeatured,
                        isSelected = isCardViewed,
                        isExpanded = true,
                        isDarkTheme = isDarkTheme,
                        shadowElevation = if (isCardViewed) 14.dp else 6.dp,
                        depthScrimAlpha = if (isCardViewed) 0f else 0.06f,
                        onOverflowClick = { onOpenCardMenu(profile.id) },
                        modifier = Modifier
                            .zIndex(index.toFloat())
                            .offset(y = step * index)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                onViewAndCollapse(profile.id)
                            }
                            .testTag("wallet_card_${profile.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun MyCardsActionSheetContent(
    profile: BusinessCardProfile,
    isPrimary: Boolean,
    isFeatured: Boolean,
    isDarkTheme: Boolean,
    onClose: () -> Unit,
    onEditProfile: () -> Unit,
    onCustomizeAppearance: () -> Unit,
    onShareCard: () -> Unit,
    onSetPrimary: () -> Unit,
    onSetFeatured: () -> Unit,
    onDuplicateCard: () -> Unit,
    onAddToGoogleWallet: () -> Unit,
    onDeleteCard: () -> Unit
) {
    val accent = profile.appearance.accent.accentColor(isDark = isDarkTheme)
    val accentBg = profile.appearance.accent.accentContainer(isDark = isDarkTheme)
    val hasPhoto = !profile.photoPath.isNullOrBlank() && File(profile.photoPath).exists()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
            .testTag("wallet_actions_sheet")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentBg)
                    .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (hasPhoto) {
                    AsyncImage(
                        model = File(profile.photoPath!!),
                        contentDescription = "${profile.fullName} photograph",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = profile.initials,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    )
                }
            }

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
                modifier = Modifier.testTag("wallet_sheet_close")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close actions menu",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(4.dp))

        WalletSheetActionRow(
            icon = Icons.Outlined.Edit,
            label = "Edit Profile",
            onClick = onEditProfile,
            testTag = "wallet_sheet_edit_profile"
        )
        WalletSheetActionRow(
            icon = Icons.Outlined.Palette,
            label = "Customize Appearance",
            onClick = onCustomizeAppearance,
            testTag = "wallet_sheet_appearance"
        )
        WalletSheetActionRow(
            icon = Icons.Outlined.Share,
            label = "Share Card",
            onClick = onShareCard,
            testTag = "wallet_sheet_share"
        )
        WalletSheetActionRow(
            icon = if (isPrimary) Icons.Filled.Star else Icons.Outlined.StarOutline,
            label = "Set as Primary",
            statusBadge = if (isPrimary) "Primary" else null,
            enabled = !isPrimary,
            iconTint = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onSetPrimary,
            testTag = "wallet_sheet_set_primary"
        )
        WalletSheetActionRow(
            icon = if (isFeatured) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
            label = "Set as Featured",
            statusBadge = if (isFeatured) "Featured" else null,
            enabled = !isFeatured,
            iconTint = if (isFeatured) {
                if (isDarkTheme) Color(0xFF4ADE80) else Color(0xFF059669)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            onClick = onSetFeatured,
            testTag = "wallet_sheet_set_featured"
        )
        WalletSheetActionRow(
            icon = Icons.Outlined.ContentCopy,
            label = "Duplicate Card",
            onClick = onDuplicateCard,
            testTag = "wallet_sheet_duplicate"
        )
        WalletSheetActionRow(
            icon = Icons.Outlined.Wallet,
            label = if (profile.walletConfig.isIssued) "Manage Google Wallet" else "Add to Google Wallet",
            onClick = onAddToGoogleWallet,
            testTag = "wallet_sheet_google_wallet"
        )

        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(vertical = 6.dp)
        )

        WalletSheetActionRow(
            icon = Icons.Outlined.Delete,
            label = "Delete Card",
            iconTint = MaterialTheme.colorScheme.error,
            textColor = MaterialTheme.colorScheme.error,
            showChevron = false,
            onClick = onDeleteCard,
            testTag = "wallet_sheet_delete"
        )
    }
}

@Composable
private fun WalletSheetActionRow(
    icon: ImageVector,
    label: String,
    statusBadge: String? = null,
    enabled: Boolean = true,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    showChevron: Boolean = true,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = if (enabled) textColor else textColor.copy(alpha = 0.72f),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (statusBadge != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = statusBadge,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        } else if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun EmptyMyCardsWalletState(
    onCreateFirstCard: () -> Unit,
    onLoadSampleDemo: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Icon(
                imageVector = Icons.Outlined.Badge,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(18.dp)
                    .size(36.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Your Business Card Wallet is Empty",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Create your first digital business card to manage, style, and share your professional identity.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onCreateFirstCard,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("empty_cards_create_first")
        ) {
            Text("Create Your First Card")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onLoadSampleDemo,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("empty_cards_load_demo")
        ) {
            Text("Load Optional Demo Card (Sample Data)")
        }
    }
}
