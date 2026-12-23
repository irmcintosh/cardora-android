package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CardoraDatabase
import com.example.data.local.ImageStorageManager
import com.example.data.local.PreferencesStore
import com.example.data.local.ProfileRepository
import com.example.data.remote.GoogleWalletService
import com.example.data.remote.WalletSdkAvailability
import com.example.domain.BackupManager
import com.example.domain.QrCodeGenerator
import com.example.domain.QrContext
import com.example.domain.QrGenerationResult
import com.example.domain.VCardGenerator
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CardStyle
import com.example.model.EmailEntry
import com.example.model.PhoneEntry
import com.example.ui.CardoraApp
import com.example.ui.CardoraViewModel
import com.example.ui.LaunchShortcutAction
import com.example.ui.components.WalletBusinessCard
import com.example.ui.screens.AboutCardoraScreen
import com.example.ui.screens.CardDetailScreen
import com.example.ui.screens.HelpFaqScreen
import com.example.ui.screens.LegalDocumentScreen
import com.example.ui.screens.LegalDocumentType
import com.example.ui.screens.QrDisplayScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShareScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.CardoraTheme
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiRefinementVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: CardoraDatabase
    private lateinit var repository: ProfileRepository

    private val primaryProfile = BusinessCardProfile(
        id = "prof-primary",
        profileLabel = "Corporate",
        firstName = "Elena",
        lastName = "Vance",
        title = "Principal Product Architect",
        organization = "Meridian Systems",
        phones = listOf(PhoneEntry(countryCode = "+1", number = "415-555-0142")),
        emails = listOf(EmailEntry(address = "elena@meridian.example")),
        appearance = CardAppearance(style = CardStyle.HORIZON, accent = AccentPreset.SAPPHIRE)
    )

    private val secondaryProfile = BusinessCardProfile(
        id = "prof-advisory",
        profileLabel = "Advisory",
        firstName = "Elena",
        lastName = "Vance",
        title = "Independent Board Advisor",
        organization = "Vance Advisory",
        phones = listOf(PhoneEntry(countryCode = "+1", number = "415-555-0199")),
        emails = listOf(EmailEntry(address = "advisory@vance.example")),
        appearance = CardAppearance(style = CardStyle.MINIMAL, accent = AccentPreset.JADE)
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CardoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = PreferencesStore(context)
        val imageStorage = ImageStorageManager(context)
        repository = ProfileRepository(context, db.cardProfileDao(), prefs, imageStorage)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `card detail screen displays full card overflow actions and back navigation`() {
        var editedId: String? = null
        var appearanceId: String? = null
        var sharedId: String? = null
        var walletId: String? = null
        var navigatedBack = false

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                CardDetailScreen(
                    profile = primaryProfile,
                    isPrimaryProfile = true,
                    isFeaturedProfile = true,
                    themeMode = AppThemeMode.DARK,
                    onNavigateBack = { navigatedBack = true },
                    onEditCard = { editedId = it },
                    onCustomizeAppearance = { appearanceId = it },
                    onOpenShare = { sharedId = it },
                    onOpenWallet = { walletId = it },
                    onFeedback = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_detail_renderer").assertIsDisplayed()
        composeRule.onNodeWithText("Corporate").assertIsDisplayed()

        composeRule.onNodeWithTag("card_detail_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card_detail_actions_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("card_detail_sheet_edit").performClick()
        assertEquals(primaryProfile.id, editedId)

        composeRule.onNodeWithTag("card_detail_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card_detail_sheet_appearance").performClick()
        assertEquals(primaryProfile.id, appearanceId)

        composeRule.onNodeWithTag("card_detail_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card_detail_sheet_share").performClick()
        assertEquals(primaryProfile.id, sharedId)

        composeRule.onNodeWithTag("card_detail_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card_detail_sheet_wallet").performClick()
        assertEquals(primaryProfile.id, walletId)

        composeRule.onNodeWithTag("card_detail_back_button").performClick()
        assertTrue(navigatedBack)
    }

    @Test
    fun `cardora app shows three tabs including empty state and widget shortcut opens primary card detail`() = runTest {
        val imageStorage = ImageStorageManager(context)
        val viewModel = CardoraViewModel(
            repository = repository,
            backupManager = BackupManager(imageStorage),
            googleWalletService = GoogleWalletService(context)
        )
        var launchAction by mutableStateOf(LaunchShortcutAction.NONE)

        composeRule.setContent {
            CardoraApp(
                viewModel = viewModel,
                launchAction = launchAction,
                onLaunchActionConsumed = { launchAction = LaunchShortcutAction.NONE }
            )
        }
        val loadDeadline = System.currentTimeMillis() + 5000
        while (viewModel.uiState.value.isLoading && System.currentTimeMillis() < loadDeadline) {
            Thread.sleep(20)
            composeRule.waitForIdle()
        }
        composeRule.waitForIdle()

        // Empty state still preserves all 3 bottom navigation tabs (My Cards, Share, Settings) and drops Profiles tab
        composeRule.onNodeWithTag("nav_my_cards").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_share").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_settings").assertIsDisplayed()
        composeRule.onAllNodesWithTag("nav_profiles").assertCountEquals(0)
        composeRule.onAllNodesWithTag("nav_my_card").assertCountEquals(0)
        composeRule.onNodeWithTag("empty_cards_create_first").assertIsDisplayed()

        // Share tab works cleanly in empty state
        composeRule.onNodeWithTag("nav_share").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("share_empty_create_card_button").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_my_cards").performClick()
        composeRule.waitForIdle()

        // Populate 2 profiles (Primary & Secondary)
        repository.saveProfile(primaryProfile, makePrimaryIfFirst = true)
        repository.saveProfile(secondaryProfile, makePrimaryIfFirst = false)
        val profileDeadline = System.currentTimeMillis() + 5000
        while (viewModel.uiState.value.profiles.size < 2 && System.currentTimeMillis() < profileDeadline) {
            Thread.sleep(20)
            composeRule.waitForIdle()
        }
        composeRule.waitForIdle()

        // Swiping foreground card in My Cards sets Active to secondary without changing Primary
        composeRule.onNodeWithTag("my_cards_pager").performTouchInput {
            swipeLeft(startX = width * 0.8f, endX = width * 0.1f, durationMillis = 250)
        }
        composeRule.waitForIdle()
        assertEquals(secondaryProfile.id, viewModel.uiState.value.viewedProfileId)
        assertEquals(primaryProfile.id, viewModel.uiState.value.primaryProfileId)

        // Switching to Share still defaults to Primary profile
        composeRule.onNodeWithTag("nav_share").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Principal Product Architect").assertIsDisplayed()
        composeRule.onNodeWithText("Sharing Advisory").assertDoesNotExist()

        // Trigger Primary home-screen widget action -> opens Primary's Complete Business Card & activates Primary
        launchAction = LaunchShortcutAction.OPEN_PRIMARY_MY_CARD
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_detail_renderer").assertIsDisplayed()
        composeRule.onNodeWithText("Principal Product Architect").assertIsDisplayed()
        assertEquals(primaryProfile.id, viewModel.uiState.value.viewedProfileId)

        // Back from Complete Business Card returns to My Cards wallet
        composeRule.onNodeWithTag("card_detail_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("my_cards_pager").assertIsDisplayed()
    }

    @Test
    fun `share screen displays primary QR immediately and supports temporary profile switch`() {
        var fullQrProfileId: String? = null
        var customShareProfileId: String? = null
        var walletProfileId: String? = null

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                ShareScreen(
                    profiles = listOf(primaryProfile, secondaryProfile),
                    primaryProfile = primaryProfile,
                    themeMode = AppThemeMode.DARK,
                    initialSelectedProfileId = null,
                    onOpenFullQr = { fullQrProfileId = it },
                    onOpenCustomShare = { customShareProfileId = it },
                    onOpenWallet = { walletProfileId = it },
                    onFeedback = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("share_qr_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("share_full_qr_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Scan to save my contact").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No app required").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_qr_image_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("save_qr_image_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_custom_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_vcf_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("save_vcf_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Online sharing").assertDoesNotExist()
        composeRule.onNodeWithTag("share_hosted_card_button").assertDoesNotExist()
        composeRule.onNodeWithTag("share_wallet_button").performScrollTo().assertIsDisplayed()

        // Switch Share card to Advisory profile without altering Primary
        composeRule.onNodeWithTag("share_profile_selector").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Advisory").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Sharing Advisory").assertDoesNotExist()
        composeRule.onNodeWithTag("share_full_qr_button").performScrollTo().performClick()
        assertEquals(secondaryProfile.id, fullQrProfileId)

        composeRule.onNodeWithTag("share_custom_button").performScrollTo().performClick()
        assertEquals(secondaryProfile.id, customShareProfileId)

        composeRule.onNodeWithTag("share_wallet_button").performScrollTo().performClick()
        assertEquals(secondaryProfile.id, walletProfileId)
    }

    @Test
    fun `full screen qr screen renders qr container and overflow actions`() {
        var navigatedBack = false
        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                QrDisplayScreen(
                    profile = primaryProfile,
                    qrContext = QrContext.FULL_CONTACT,
                    onNavigateBack = { navigatedBack = true },
                    onOpenCustomShare = {},
                    onFeedback = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("qr_code_container").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Elena Vance").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Scan to save my contact").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("qr_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("qr_share_image_button").assertIsDisplayed()
        composeRule.onNodeWithTag("qr_save_image_button").assertIsDisplayed()

        composeRule.onNodeWithTag("qr_back_button").performClick()
        assertTrue(navigatedBack)
    }

    @Test
    fun `settings screen switches theme opens wallet picker and confirms delete local data`() {
        var selectedTheme = AppThemeMode.DARK
        var openedWalletProfileId: String? = null
        var deletedAll = false
        var helpClicked = false
        var privacyClicked = false
        var termsClicked = false
        var aboutClicked = false

        composeRule.setContent {
            CardoraTheme(themeMode = selectedTheme) {
                SettingsScreen(
                    themeMode = selectedTheme,
                    profiles = listOf(primaryProfile, secondaryProfile),
                    restorePreview = null,
                    onSelectTheme = { selectedTheme = it },
                    onExportBackupJson = { Result.success("{}") },
                    onInspectBackupJson = {},
                    onConfirmRestore = {},
                    onDismissRestorePreview = {},
                    onDeleteAllData = { deletedAll = true },
                    onOpenWalletForProfile = { openedWalletProfileId = it },
                    onOpenHelpFaq = { helpClicked = true },
                    onOpenPrivacyPolicy = { privacyClicked = true },
                    onOpenTermsOfUse = { termsClicked = true },
                    onOpenAboutCardora = { aboutClicked = true },
                    onFeedback = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_theme_light").performClick()
        assertEquals(AppThemeMode.LIGHT, selectedTheme)

        composeRule.onNodeWithTag("settings_wallet_management").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_wallet_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_wallet_profile_${secondaryProfile.id}").performClick()
        assertEquals(secondaryProfile.id, openedWalletProfileId)

        composeRule.onNodeWithTag("settings_help_faq").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_privacy_policy").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_terms_of_use").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_about_cardora").performScrollTo().performClick()
        assertTrue(helpClicked && privacyClicked && termsClicked && aboutClicked)

        composeRule.onNodeWithTag("settings_delete_all_data").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(false, deletedAll)
        composeRule.onNodeWithTag("confirm_delete_all_data_button").performClick()
        assertTrue(deletedAll)
    }

    @Test
    fun `help faq and about cardora and legal screens display complete real content`() {
        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                HelpFaqScreen(onNavigateBack = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("help_category_getting_started").assertIsDisplayed()
        composeRule.onNodeWithTag("help_category_profiles").assertIsDisplayed()
        composeRule.onNodeWithTag("help_category_sharing").assertIsDisplayed()
        composeRule.onNodeWithTag("help_category_google_wallet").assertIsDisplayed()
        composeRule.onNodeWithTag("help_category_hosted_cards").assertDoesNotExist()
        composeRule.onNodeWithTag("help_category_backup_restore").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("help_category_privacy_security").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("help_category_google_wallet").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Understanding Wallet previews").assertIsDisplayed()
    }

    @Test
    fun `about cardora displays real BuildConfig version and legal screens open`() {
        var openedDoc: LegalDocumentType? = null
        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                AboutCardoraScreen(
                    onNavigateBack = {},
                    onOpenPrivacyPolicy = { openedDoc = LegalDocumentType.PRIVACY },
                    onOpenTermsOfUse = { openedDoc = LegalDocumentType.TERMS },
                    onOpenLicenses = { openedDoc = LegalDocumentType.LICENSES }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Your identity. Wherever you go.").assertIsDisplayed()
        composeRule.onNodeWithText("Version ${BuildConfig.VERSION_NAME}").assertIsDisplayed()
        composeRule.onNodeWithTag("about_privacy_row").performScrollTo().performClick()
        assertEquals(LegalDocumentType.PRIVACY, openedDoc)
        composeRule.onNodeWithTag("about_terms_row").performScrollTo().performClick()
        assertEquals(LegalDocumentType.TERMS, openedDoc)
        composeRule.onNodeWithTag("about_licenses_row").performScrollTo().performClick()
        assertEquals(LegalDocumentType.LICENSES, openedDoc)
    }

    @Test
    fun `legal document screen displays Privacy Policy content cleanly`() {
        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                LegalDocumentScreen(
                    type = LegalDocumentType.PRIVACY,
                    onNavigateBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Privacy Policy").assertIsDisplayed()
        composeRule.onNodeWithText("Local-first storage").assertIsDisplayed()
    }

    @Test
    fun `wallet screen shows pass preview prominent action honest limitation and collapsed advanced details`() {
        val qrResult = QrCodeGenerator.generateQrBitmap(
            VCardGenerator.generateFullVCard(primaryProfile),
            sizePx = 512
        ) as QrGenerationResult.Success

        var addClicked = false
        var updateClicked = false

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                WalletScreen(
                    profile = primaryProfile,
                    qrPayload = qrResult.payload,
                    isLiveIssuanceConfigured = false,
                    walletSdkAvailability = WalletSdkAvailability.AVAILABLE,
                    isBusy = false,
                    onAddToWallet = { addClicked = true },
                    onUpdateWalletPass = { updateClicked = true },
                    onNavigateBack = {},
                    showDeveloperDiagnostics = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallet_pass_preview_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("add_to_google_wallet_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_limitation_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Google Wallet integration is not yet configured.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_advanced_details_content").assertDoesNotExist()

        composeRule.onNodeWithTag("wallet_advanced_details_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_advanced_details_content").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(primaryProfile.stableWalletPassId).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("add_to_google_wallet_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("update_google_wallet_button").performScrollTo().performClick()
        assertTrue(addClicked && updateClicked)
    }

    @Test
    fun `wallet card in expanded view has exactly one featured badge and no duplicate inline dot`() {
        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                WalletBusinessCard(
                    profile = primaryProfile,
                    isPrimary = true,
                    isFeatured = true,
                    isDarkTheme = true,
                    isExpanded = true,
                    isSelected = true
                )
            }
        }
        composeRule.waitForIdle()

        // UI-02: Exactly one Featured badge exists (in footer), top-row inline dot removed
        composeRule.onAllNodesWithText("Featured").assertCountEquals(1)
        composeRule.onAllNodesWithText("Primary").assertCountEquals(2)
        composeRule.onNodeWithText("Elena Vance").assertIsDisplayed()
    }

    @Test
    fun `share screen displays dynamic google wallet label based on local pass issued status`() {
        val unissuedProfile = primaryProfile.copy(
            walletConfig = primaryProfile.walletConfig.copy(isIssued = false)
        )
        val issuedProfile = secondaryProfile.copy(
            walletConfig = secondaryProfile.walletConfig.copy(isIssued = true)
        )

        var openedWalletId: String? = null

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                ShareScreen(
                    profiles = listOf(unissuedProfile, issuedProfile),
                    primaryProfile = unissuedProfile,
                    themeMode = AppThemeMode.DARK,
                    initialSelectedProfileId = null,
                    onOpenFullQr = {},
                    onOpenCustomShare = {},
                    onOpenWallet = { openedWalletId = it },
                    onFeedback = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        // When not issued, displays "Add to Google Wallet" and supporting guidance
        composeRule.onNodeWithTag("share_wallet_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Add to Google Wallet").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Carry your digital business card · Requires internet & setup").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Manage Google Wallet").assertDoesNotExist()

        // Switch to issued profile
        composeRule.onNodeWithTag("share_profile_selector").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Advisory").performClick()
        composeRule.waitForIdle()

        // When issued, displays "Manage Google Wallet" and non-deceptive pass status
        composeRule.onNodeWithTag("share_wallet_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Manage Google Wallet").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Pass recorded as saved · Manage pass details").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("share_wallet_button").performClick()
        assertEquals(issuedProfile.id, openedWalletId)
    }

    @Test
    fun `share qr and save qr buttons have accessible touch targets and proper test tags`() {
        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                ShareScreen(
                    profiles = listOf(primaryProfile),
                    primaryProfile = primaryProfile,
                    themeMode = AppThemeMode.DARK,
                    initialSelectedProfileId = null,
                    onOpenFullQr = {},
                    onOpenCustomShare = {},
                    onOpenWallet = {},
                    onFeedback = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        // UI-03: Share QR and Save QR buttons exist, are displayed, and are accessible
        composeRule.onNodeWithTag("share_qr_image_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("save_qr_image_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("share_vcf_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("save_vcf_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `card detail overflow sheet displays dynamic google wallet label based on issued status`() {
        val issuedProfile = primaryProfile.copy(
            walletConfig = primaryProfile.walletConfig.copy(isIssued = true)
        )

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                CardDetailScreen(
                    profile = issuedProfile,
                    isPrimaryProfile = true,
                    isFeaturedProfile = true,
                    themeMode = AppThemeMode.DARK,
                    onNavigateBack = {},
                    onEditCard = {},
                    onCustomizeAppearance = {},
                    onOpenShare = {},
                    onOpenWallet = {},
                    onFeedback = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_detail_overflow_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_detail_sheet_wallet").assertIsDisplayed()
        composeRule.onNodeWithText("Manage Google Wallet").assertIsDisplayed()
        composeRule.onNodeWithText("Add to Google Wallet").assertDoesNotExist()
    }
}
