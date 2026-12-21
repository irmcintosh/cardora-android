package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.domain.QrContext
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CustomShareSelection
import com.example.ui.screens.AboutCardoraScreen
import com.example.ui.screens.AppearanceEditorScreen
import com.example.ui.screens.AppearanceFullPreviewScreen
import com.example.ui.screens.CardDetailScreen
import com.example.ui.screens.CustomShareScreen
import com.example.ui.screens.HelpFaqScreen
import com.example.ui.screens.HostedCardScreen
import com.example.ui.screens.LegalDocumentScreen
import com.example.ui.screens.LegalDocumentType
import com.example.ui.screens.MyCardsScreen
import com.example.ui.screens.ProfileEditorScreen
import com.example.ui.screens.QrDisplayScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShareScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.CardoraTheme

object CardoraRoutes {
    const val ROUTE_MY_CARDS = "my_cards"
    const val ROUTE_SHARE = "share"
    const val ROUTE_SETTINGS = "settings"

    const val ROUTE_CARD_DETAIL = "card_detail/{profileId}"
    const val ROUTE_EDITOR = "editor/{profileId}"
    const val ROUTE_APPEARANCE = "appearance/{profileId}"
    const val ROUTE_APPEARANCE_FULL_PREVIEW = "appearance_full_preview/{profileId}"
    const val ROUTE_CUSTOM_SHARE = "custom_share/{profileId}"
    const val ROUTE_QR = "qr/{profileId}/{qrContext}"
    const val ROUTE_HOSTED = "hosted/{profileId}"
    const val ROUTE_WALLET = "wallet/{profileId}"
    const val ROUTE_HELP_FAQ = "help_faq"
    const val ROUTE_ABOUT = "about_cardora"
    const val ROUTE_LEGAL = "legal/{docType}"

    fun cardDetail(profileId: String) = "card_detail/$profileId"
    fun editor(profileId: String = "new") = "editor/$profileId"
    fun appearance(profileId: String) = "appearance/$profileId"
    fun appearanceFullPreview(profileId: String) = "appearance_full_preview/$profileId"
    fun customShare(profileId: String) = "custom_share/$profileId"
    fun qr(profileId: String, context: QrContext) = "qr/$profileId/${context.name}"
    fun hosted(profileId: String) = "hosted/$profileId"
    fun wallet(profileId: String) = "wallet/$profileId"
    fun legal(type: LegalDocumentType) = "legal/${type.name}"
}

enum class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    MY_CARDS(CardoraRoutes.ROUTE_MY_CARDS, "My Cards", Icons.Filled.Style, Icons.Outlined.Style, "nav_my_cards"),
    SHARE(CardoraRoutes.ROUTE_SHARE, "Share", Icons.Filled.QrCode2, Icons.Outlined.QrCode2, "nav_share"),
    SETTINGS(CardoraRoutes.ROUTE_SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

enum class LaunchShortcutAction {
    NONE,
    OPEN_PRIMARY_MY_CARD,
    SHOW_PRIMARY_QR,
    OPEN_SHARE
}

@Composable
fun CardoraApp(
    viewModel: CardoraViewModel,
    launchAction: LaunchShortcutAction = LaunchShortcutAction.NONE,
    onLaunchActionConsumed: () -> Unit = {},
    onRefreshWalletAvailability: (() -> Unit)? = null,
    onWalletSaveRequested: (com.example.data.remote.WalletOperationResult.LaunchSaveFlow) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingWalletSave by viewModel.pendingWalletSave.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Hold temporary share pre-selection when jumping from My Cards -> Share
    var shareTargetOverrideId by remember { mutableStateOf<String?>(null) }
    // Hold temporary custom share selection passed to QR display
    var activeCustomSelection by remember { mutableStateOf<CustomShareSelection?>(null) }
    // Hold temporary unsaved appearance drafts across Full-Card Preview navigation without mutating stored profiles
    var appearanceDrafts by remember { mutableStateOf<Map<String, CardAppearance>>(emptyMap()) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusBanner) {
        val banner = uiState.statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = banner.text,
            duration = SnackbarDuration.Short
        )
        viewModel.clearMessage()
    }

    CardoraTheme(
        themeMode = uiState.themeMode,
        accentPreset = uiState.activeAccent
    ) {
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@CardoraTheme
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route
        val isMainTabRoute = currentRoute in MainTab.entries.map { it.route }

        // Handle Google Wallet SDK save flow invocation (native savePasses or signed savePassesJwt)
        LaunchedEffect(pendingWalletSave) {
            val req = pendingWalletSave ?: return@LaunchedEffect
            val activity = context.findActivity()
            if (activity != null) {
                onWalletSaveRequested(req)
                viewModel.consumePendingWalletSave()
            } else {
                viewModel.onWalletSaveFlowCompleted()
                viewModel.showMessage(
                    "Google Wallet could not be opened from this screen.",
                    isError = true
                )
            }
        }

        // Handle Android Launcher Shortcut ("Show My QR Code") and Home Screen Widget intents
        LaunchedEffect(launchAction, uiState.primaryProfile?.id) {
            val primary = uiState.primaryProfile ?: return@LaunchedEffect
            when (launchAction) {
                LaunchShortcutAction.OPEN_PRIMARY_MY_CARD -> {
                    viewModel.setViewedProfile(primary.id)
                    navController.navigate(CardoraRoutes.cardDetail(primary.id)) {
                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                        launchSingleTop = true
                    }
                    onLaunchActionConsumed()
                }
                LaunchShortcutAction.SHOW_PRIMARY_QR -> {
                    navController.navigate(CardoraRoutes.qr(primary.id, QrContext.FULL_CONTACT)) {
                        launchSingleTop = true
                    }
                    onLaunchActionConsumed()
                }
                LaunchShortcutAction.OPEN_SHARE -> {
                    shareTargetOverrideId = primary.id
                    navController.navigate(CardoraRoutes.ROUTE_SHARE) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                    onLaunchActionConsumed()
                }
                LaunchShortcutAction.NONE -> Unit
            }
        }

        fun navigateToTab(tab: MainTab) {
            if (tab == MainTab.SHARE) {
                shareTargetOverrideId = null
            }
            navController.navigate(tab.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavigationRail && isMainTabRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        val railColors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        MainTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = railColors,
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Snackbar(
                                snackbarData = data,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    bottomBar = {
                        if (!useNavigationRail && isMainTabRoute) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                val navColors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                MainTab.entries.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = navColors,
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = CardoraRoutes.ROUTE_MY_CARDS,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        composable(CardoraRoutes.ROUTE_MY_CARDS) {
                            MyCardsScreen(
                                profiles = uiState.profiles,
                                featuredProfileId = uiState.featuredProfileId,
                                viewedProfileId = uiState.viewedProfileId,
                                primaryProfileId = uiState.primaryProfileId,
                                themeMode = uiState.themeMode,
                                onCreateNewProfile = { navController.navigate(CardoraRoutes.editor("new")) },
                                onLoadSampleDemo = { viewModel.loadOptionalDemoProfile() },
                                onOpenCompleteCard = { id ->
                                    viewModel.setViewedProfile(id)
                                    navController.navigate(CardoraRoutes.cardDetail(id))
                                },
                                onSetViewedProfile = { id ->
                                    viewModel.setViewedProfile(id)
                                },
                                onSetFeaturedProfile = { id ->
                                    viewModel.setFeaturedProfile(id)
                                },
                                onSetPrimaryProfile = { id ->
                                    viewModel.setPrimaryProfile(id)
                                },
                                onEditProfile = { id -> navController.navigate(CardoraRoutes.editor(id)) },
                                onCustomizeAppearance = { id -> navController.navigate(CardoraRoutes.appearance(id)) },
                                onShareProfile = { id ->
                                    shareTargetOverrideId = id
                                    navController.navigate(CardoraRoutes.ROUTE_SHARE) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                    }
                                },
                                onDuplicateProfile = { profile -> viewModel.duplicateProfile(profile) },
                                onOpenWallet = { id -> navController.navigate(CardoraRoutes.wallet(id)) },
                                onDeleteProfile = { id -> viewModel.deleteProfile(id) },
                                onOpenSettings = { navigateToTab(MainTab.SETTINGS) },
                                onOpenHelpFaq = { navController.navigate(CardoraRoutes.ROUTE_HELP_FAQ) },
                                onOpenAbout = { navController.navigate(CardoraRoutes.ROUTE_ABOUT) }
                            )
                        }

                        composable(CardoraRoutes.ROUTE_SHARE) {
                            ShareScreen(
                                profiles = uiState.profiles,
                                primaryProfile = uiState.primaryProfile,
                                themeMode = uiState.themeMode,
                                initialSelectedProfileId = shareTargetOverrideId,
                                onCreateFirstCard = { navController.navigate(CardoraRoutes.editor("new")) },
                                onOpenFullQr = { id ->
                                    navController.navigate(CardoraRoutes.qr(id, QrContext.FULL_CONTACT))
                                },
                                onOpenCustomShare = { id ->
                                    navController.navigate(CardoraRoutes.customShare(id))
                                },
                                onOpenHostedCard = { id ->
                                    navController.navigate(CardoraRoutes.hosted(id))
                                },
                                onOpenWallet = { id ->
                                    navController.navigate(CardoraRoutes.wallet(id))
                                },
                                onFeedback = viewModel::showMessage
                            )
                        }

                        composable(CardoraRoutes.ROUTE_SETTINGS) {
                            SettingsScreen(
                                themeMode = uiState.themeMode,
                                profiles = uiState.profiles,
                                restorePreview = uiState.restorePreview,
                                onSelectTheme = viewModel::setThemeMode,
                                onExportBackupJson = { viewModel.exportBackupJson() },
                                onInspectBackupJson = viewModel::inspectBackupFile,
                                onConfirmRestore = viewModel::confirmRestoreBackup,
                                onDismissRestorePreview = viewModel::dismissRestorePreview,
                                onDeleteAllData = viewModel::deleteAllLocalData,
                                onOpenWalletForProfile = { id ->
                                    navController.navigate(CardoraRoutes.wallet(id))
                                },
                                onOpenHelpFaq = { navController.navigate(CardoraRoutes.ROUTE_HELP_FAQ) },
                                onOpenPrivacyPolicy = {
                                    navController.navigate(CardoraRoutes.legal(LegalDocumentType.PRIVACY))
                                },
                                onOpenTermsOfUse = {
                                    navController.navigate(CardoraRoutes.legal(LegalDocumentType.TERMS))
                                },
                                onOpenAboutCardora = { navController.navigate(CardoraRoutes.ROUTE_ABOUT) },
                                onFeedback = viewModel::showMessage,
                                isDeveloperModeEnabled = uiState.developerModeEnabled,
                                onDisableDeveloperMode = { viewModel.setDeveloperModeEnabled(false) }
                            )
                        }

                        composable(
                            route = CardoraRoutes.ROUTE_CARD_DETAIL,
                            arguments = listOf(navArgument("profileId") { type = NavType.StringType })
                        ) { entry ->
                            val idArg = entry.arguments?.getString("profileId")
                            val target = viewModel.getProfileById(idArg)
                                ?: uiState.viewedProfile
                                ?: uiState.primaryProfile
                            if (target == null) {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                                return@composable
                            }
                            CardDetailScreen(
                                profile = target,
                                isPrimaryProfile = target.id == uiState.primaryProfileId,
                                isFeaturedProfile = target.id == uiState.featuredProfileId,
                                themeMode = uiState.themeMode,
                                onNavigateBack = { navController.popBackStack() },
                                onEditCard = { id -> navController.navigate(CardoraRoutes.editor(id)) },
                                onCustomizeAppearance = { id -> navController.navigate(CardoraRoutes.appearance(id)) },
                                onOpenShare = { id ->
                                    shareTargetOverrideId = id
                                    navController.navigate(CardoraRoutes.ROUTE_SHARE) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                    }
                                },
                                onOpenWallet = { id -> navController.navigate(CardoraRoutes.wallet(id)) },
                                onFeedback = viewModel::showMessage
                            )
                        }

                        composable(CardoraRoutes.ROUTE_HELP_FAQ) {
                            HelpFaqScreen(onNavigateBack = { navController.popBackStack() })
                        }

                        composable(CardoraRoutes.ROUTE_ABOUT) {
                            AboutCardoraScreen(
                                onNavigateBack = { navController.popBackStack() },
                                onOpenPrivacyPolicy = {
                                    navController.navigate(CardoraRoutes.legal(LegalDocumentType.PRIVACY))
                                },
                                onOpenTermsOfUse = {
                                    navController.navigate(CardoraRoutes.legal(LegalDocumentType.TERMS))
                                },
                                onOpenLicenses = {
                                    navController.navigate(CardoraRoutes.legal(LegalDocumentType.LICENSES))
                                },
                                isDeveloperModeEnabled = uiState.developerModeEnabled,
                                onEnableDeveloperMode = { viewModel.setDeveloperModeEnabled(true) },
                                onFeedback = viewModel::showMessage
                            )
                        }

                        composable(
                            route = CardoraRoutes.ROUTE_LEGAL,
                            arguments = listOf(navArgument("docType") { type = NavType.StringType })
                        ) { entry ->
                            val rawType = entry.arguments?.getString("docType") ?: LegalDocumentType.PRIVACY.name
                            val docType = runCatching { LegalDocumentType.valueOf(rawType) }
                                .getOrDefault(LegalDocumentType.PRIVACY)
                            LegalDocumentScreen(
                                type = docType,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = CardoraRoutes.ROUTE_EDITOR,
                            arguments = listOf(navArgument("profileId") { type = NavType.StringType })
                        ) { entry ->
                            val idArg = entry.arguments?.getString("profileId") ?: "new"
                            val isNew = idArg == "new"
                            val existing = if (isNew) {
                                BusinessCardProfile(
                                    profileLabel = if (uiState.profiles.isEmpty()) "Primary Card" else ""
                                )
                            } else {
                                viewModel.getProfileById(idArg) ?: BusinessCardProfile()
                            }
                            ProfileEditorScreen(
                                initialProfile = existing,
                                isNewProfile = isNew,
                                imageStorage = viewModel.repository.imageStorage,
                                onSave = { updated ->
                                    viewModel.saveProfile(updated, isNewCard = isNew) {
                                        navController.popBackStack()
                                    }
                                },
                                onCancel = { navController.popBackStack() },
                                onFeedback = viewModel::showMessage
                            )
                        }

                        composable(
                            route = CardoraRoutes.ROUTE_APPEARANCE,
                            arguments = listOf(navArgument("profileId") { type = NavType.StringType })
                        ) { entry ->
                            val idArg = entry.arguments?.getString("profileId")
                            val target = viewModel.getProfileById(idArg) ?: uiState.viewedProfile ?: return@composable
                            AppearanceEditorScreen(
                                profile = target,
                                currentThemeMode = uiState.themeMode,
                                initialDraftOverride = appearanceDrafts[target.id],
                                onDraftChanged = { draft ->
                                    appearanceDrafts = appearanceDrafts + (target.id to draft)
                                },
                                onOpenFullPreview = { draft ->
                                    appearanceDrafts = appearanceDrafts + (target.id to draft)
                                    navController.navigate(CardoraRoutes.appearanceFullPreview(target.id))
                                },
                                onSave = { appearance ->
                                    appearanceDrafts = appearanceDrafts - target.id
                                    viewModel.saveAppearanceChanges(target.id, appearance)
                                    navController.popBackStack()
                                },
                                onCancel = {
                                    appearanceDrafts = appearanceDrafts - target.id
                                    navController.popBackStack()
                                }
                            )
                        }

                        composable(
                            route = CardoraRoutes.ROUTE_APPEARANCE_FULL_PREVIEW,
                            arguments = listOf(navArgument("profileId") { type = NavType.StringType })
                        ) { entry ->
                            val idArg = entry.arguments?.getString("profileId")
                            val target = viewModel.getProfileById(idArg) ?: uiState.viewedProfile ?: return@composable
                            val draft = appearanceDrafts[target.id] ?: target.appearance
                            AppearanceFullPreviewScreen(
                                profile = target,
                                draftAppearance = draft,
                                currentThemeMode = uiState.themeMode,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(
                            route = CardoraRoutes.ROUTE_CUSTOM_SHARE,
                            arguments = listOf(navArgument("profileId") { type = NavType.StringType })
                        ) { entry ->
                            val idArg = entry.arguments?.getString("profileId")
                            val target = viewModel.getProfileById(idArg) ?: uiState.primaryProfile ?: return@composable
                            CustomShareScreen(
                                profile = target,
                                onRememberSelection = { sel ->
                                    viewModel.saveCustomSharePreference(target.id, sel)
                                },
                                onShowCustomQr = { sel ->
                                    activeCustomSelection = sel
                                    navController.navigate(CardoraRoutes.qr(target.id, QrContext.CUSTOM_SHARE))
                                },
                                onNavigateBack = { navController.popBackStack() },
                                onFeedback = viewModel::showMessage
                            )
                        }

                        composable(
                            route = CardoraRoutes.ROUTE_QR,
                            arguments = listOf(
                                navArgument("profileId") { type = NavType.StringType },
                                navArgument("qrContext") { type = NavType.StringType }
                            )
                        ) { entry ->
                            val idArg = entry.arguments?.getString("profileId")
                            val ctxArg = entry.arguments?.getString("qrContext") ?: QrContext.FULL_CONTACT.name
                            val qrCtx = runCatching { QrContext.valueOf(ctxArg) }.getOrDefault(QrContext.FULL_CONTACT)
                            val target = viewModel.getProfileById(idArg) ?: uiState.primaryProfile ?: return@composable
                            QrDisplayScreen(
                                profile = target,
                                qrContext = qrCtx,
                                customSelectionOverride = if (qrCtx == QrContext.CUSTOM_SHARE) activeCustomSelection else null,
                                onNavigateBack = { navController.popBackStack() },
                                onOpenCustomShare = { navController.navigate(CardoraRoutes.customShare(target.id)) },
                                onOpenHostedCard = { navController.navigate(CardoraRoutes.hosted(target.id)) },
                                onFeedback = viewModel::showMessage
                            )
                        }

                        composable(
                            route = CardoraRoutes.ROUTE_HOSTED,
                            arguments = listOf(navArgument("profileId") { type = NavType.StringType })
                        ) { entry ->
                            val idArg = entry.arguments?.getString("profileId")
                            val target = viewModel.getProfileById(idArg) ?: uiState.primaryProfile ?: return@composable
                            HostedCardScreen(
                                profile = target,
                                isBackendConfigured = viewModel.hostedProfileService.isConfigured,
                                isBusy = uiState.isBusy,
                                onPublishOrUpdate = { opts -> viewModel.publishOrUpdateHostedProfile(target.id, opts) },
                                onUnpublish = { viewModel.unpublishHostedProfile(target.id) },
                                onShowHostedQr = {
                                    navController.navigate(CardoraRoutes.qr(target.id, QrContext.HOSTED_URL))
                                },
                                onNavigateBack = { navController.popBackStack() },
                                onFeedback = viewModel::showMessage
                            )
                        }

                        composable(
                            route = CardoraRoutes.ROUTE_WALLET,
                            arguments = listOf(navArgument("profileId") { type = NavType.StringType })
                        ) { entry ->
                            val idArg = entry.arguments?.getString("profileId")
                            val target = viewModel.getProfileById(idArg) ?: uiState.primaryProfile ?: return@composable
                            val (qrPayload, isHostedQr) = remember(target) {
                                viewModel.googleWalletService.resolveWalletQrPayload(target)
                            }
                            LaunchedEffect(target.id) {
                                if (onRefreshWalletAvailability != null) {
                                    onRefreshWalletAvailability()
                                } else {
                                    viewModel.refreshWalletAvailability(context.findActivity() ?: context)
                                }
                            }
                            val signingInfo = remember(viewModel.googleWalletService) {
                                viewModel.googleWalletService.installedSigningInfo
                            }
                            WalletScreen(
                                profile = target,
                                qrPayload = qrPayload,
                                isHostedQr = isHostedQr,
                                isLiveIssuanceConfigured = viewModel.googleWalletService.isLiveIssuanceConfigured,
                                walletSdkAvailability = uiState.walletSdkAvailability,
                                isBusy = uiState.isBusy,
                                onSaveWalletPreferences = { useHosted, url ->
                                    viewModel.updateWalletPreferences(target.id, useHosted, url)
                                },
                                onAddToWallet = {
                                    viewModel.requestAddOrUpdateWalletPass(target.id, isUpdate = false)
                                },
                                onUpdateWalletPass = {
                                    viewModel.requestAddOrUpdateWalletPass(target.id, isUpdate = true)
                                },
                                onNavigateBack = { navController.popBackStack() },
                                issuanceMode = viewModel.googleWalletService.issuanceMode,
                                isInvalidIssuerIdConfigured = viewModel.googleWalletService.isInvalidIssuerIdConfigured,
                                walletClassId = viewModel.googleWalletService.fullClassId,
                                installedPackageName = signingInfo.packageName,
                                installedSigningSha1 = signingInfo.primarySha1,
                                showDeveloperDiagnostics = uiState.developerModeEnabled,
                                onSaveWalletLogoUrl = { url ->
                                    viewModel.updateWalletLogoUrl(target.id, url)
                                },
                                onFeedback = viewModel::showMessage
                            )
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
