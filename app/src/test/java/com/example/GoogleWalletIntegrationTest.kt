package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CardoraDatabase
import com.example.data.local.ImageStorageManager
import com.example.data.local.PreferencesStore
import com.example.data.local.ProfileRepository
import com.example.data.remote.GoogleWalletService
import com.example.data.remote.WalletActivityResult
import com.example.data.remote.WalletIssuanceMode
import com.example.data.remote.WalletLaunchMethod
import com.example.data.remote.WalletOperationResult
import com.example.data.remote.WalletSdkAvailability
import com.example.data.remote.WalletServiceConfig
import com.example.domain.BackupManager
import com.example.domain.BackupValidationResult
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.EmailEntry
import com.example.model.HostedProfileConfig
import com.example.model.PhoneEntry
import com.example.model.WalletPassConfig
import com.example.model.WebsiteEntry
import com.example.ui.CardoraViewModel
import com.example.ui.screens.AboutCardoraScreen
import com.example.ui.screens.HelpFaqScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShareScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.CardoraTheme
import com.example.wallet.AppSigningCertificateInspector
import com.example.wallet.WalletPassPayloadBuilder
import com.google.android.gms.pay.PayClient
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GoogleWalletIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun sampleProfile(
        id: String = "profile-1",
        firstName: String = "Elena",
        lastName: String = "Vance",
        title: String = "Principal Architect",
        organization: String = "Meridian Systems",
        email: String = "elena@meridian.example",
        phone: String = "+1 555-010-2000",
        website: String = "https://meridian.example",
        accent: AccentPreset = AccentPreset.SAPPHIRE,
        useHostedUrlForQr: Boolean = false,
        approvedHostedUrl: String = "",
        logoUrl: String? = null
    ) = BusinessCardProfile(
        id = id,
        profileLabel = "Work",
        firstName = firstName,
        lastName = lastName,
        title = title,
        organization = organization,
        department = "Platform",
        emails = listOf(EmailEntry(address = email)),
        phones = listOf(PhoneEntry(number = phone)),
        websites = listOf(WebsiteEntry(url = website)),
        appearance = CardAppearance(accent = accent),
        walletConfig = WalletPassConfig(
            useHostedUrlForQr = useHostedUrlForQr,
            approvedHostedUrl = approvedHostedUrl,
            logoUrl = logoUrl
        )
    )

    @Test
    fun buildConfig_preservesConfiguredIssuerClassAndPackage() {
        assertEquals("com.aistudio.cardora.vqzjmk", BuildConfig.APPLICATION_ID)
        assertEquals("3388000000023275160", BuildConfig.GOOGLE_WALLET_ISSUER_ID)
        assertEquals("cardora_business_card", BuildConfig.GOOGLE_WALLET_CLASS_SUFFIX)

        val service = GoogleWalletService(context)
        assertEquals(WalletIssuanceMode.NATIVE_ANDROID_SDK, service.issuanceMode)
        assertTrue(service.isLiveIssuanceConfigured)
        assertFalse(service.isInvalidIssuerIdConfigured)
        assertEquals("3388000000023275160.cardora_business_card", service.fullClassId)
    }

    @Test
    fun payloadBuilder_generatesValidOfficialGenericPassWithVCardQr() {
        val profile = sampleProfile()
        val built = WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = profile,
            issuerId = "3388000000023275160",
            classSuffix = "cardora_business_card",
            nowEpochSeconds = 1_766_260_000L
        ).getOrThrow()

        assertEquals("3388000000023275160.cardora_business_card", built.fullClassId)
        assertTrue(built.fullObjectId.startsWith("3388000000023275160."))
        assertTrue(built.qrPayload.contains("BEGIN:VCARD"))
        assertTrue(built.qrPayload.contains("Elena Vance"))
        assertTrue(built.qrPayload.toByteArray(Charsets.UTF_8).size <= 1024)

        val root = JSONObject(built.unsignedJson)
        assertEquals("google", root.getString("aud"))
        assertEquals("savetowallet", root.getString("typ"))
        assertEquals(1_766_260_000L, root.getLong("iat"))

        val payload = root.getJSONObject("payload")
        val genericClass = payload.getJSONArray("genericClasses").getJSONObject(0)
        assertEquals("3388000000023275160.cardora_business_card", genericClass.getString("id"))

        val genericObject = payload.getJSONArray("genericObjects").getJSONObject(0)
        assertEquals(built.fullObjectId, genericObject.getString("id"))
        assertEquals(built.fullClassId, genericObject.getString("classId"))
        assertEquals("ACTIVE", genericObject.getString("state"))
        assertEquals(
            "Meridian Systems",
            genericObject.getJSONObject("cardTitle").getJSONObject("defaultValue").getString("value")
        )
        assertEquals(
            "Elena Vance",
            genericObject.getJSONObject("header").getJSONObject("defaultValue").getString("value")
        )
        assertEquals(
            "Principal Architect",
            genericObject.getJSONObject("subheader").getJSONObject("defaultValue").getString("value")
        )
        val barcode = genericObject.getJSONObject("barcode")
        assertEquals("QR_CODE", barcode.getString("type"))
        assertEquals(built.qrPayload, barcode.getString("value"))
    }

    @Test
    fun payloadBuilder_generatesDistinctPassesAndUsesDirectVCardQrEvenWithLegacyHostedData() {
        val cardA = sampleProfile(
            id = "card-alpha",
            firstName = "Elena",
            lastName = "Vance",
            organization = "Meridian Systems"
        )
        val cardB = sampleProfile(
            id = "card-beta",
            firstName = "Marcus",
            lastName = "Chen",
            organization = "Vertex Labs",
            email = "marcus@vertex.example",
            website = "https://vertex.example",
            useHostedUrlForQr = true,
            approvedHostedUrl = "https://legacy-hosted.example/card/marcus"
        ).copy(
            hostedConfig = HostedProfileConfig(
                isPublished = true,
                publicUrl = "https://legacy-hosted.example/card/marcus"
            )
        )

        val builtA = WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = cardA,
            issuerId = "3388000000023275160",
            classSuffix = "cardora_business_card"
        ).getOrThrow()
        val builtB = WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = cardB,
            issuerId = "3388000000023275160",
            classSuffix = "cardora_business_card"
        ).getOrThrow()

        assertEquals(builtA.fullClassId, builtB.fullClassId)
        assertNotEquals(builtA.fullObjectId, builtB.fullObjectId)
        assertTrue(builtB.qrPayload.contains("BEGIN:VCARD"))
        assertTrue(builtB.qrPayload.contains("Marcus Chen"))
        assertFalse(builtB.qrPayload.contains("legacy-hosted.example"))

        val genericObjB = JSONObject(builtB.unsignedJson)
            .getJSONObject("payload")
            .getJSONArray("genericObjects")
            .getJSONObject(0)
        assertEquals("Scan to save contact", genericObjB.getJSONObject("barcode").getString("alternateText"))

        // Ordinary profile website is preserved in linksModuleData without any hosted_card link
        val uris = genericObjB.getJSONObject("linksModuleData").getJSONArray("uris")
        assertEquals(1, uris.length())
        assertEquals("website_link", uris.getJSONObject(0).getString("id"))
        assertEquals("https://vertex.example", uris.getJSONObject(0).getString("uri"))
    }

    @Test
    fun service_requestWalletPass_launchesNativeSdkFlowWhenOnlineAndBlocksOffline() = runTest {
        val onlineService = GoogleWalletService(
            context = context,
            config = WalletServiceConfig(
                issuerId = "3388000000023275160",
                classSuffix = "cardora_business_card"
            ),
            networkAvailabilityProvider = { true }
        )

        val result = onlineService.requestWalletPass(sampleProfile(), isUpdate = false)
        assertTrue(result is WalletOperationResult.LaunchSaveFlow)
        val launch = result as WalletOperationResult.LaunchSaveFlow
        assertEquals(WalletLaunchMethod.NATIVE_UNSIGNED_JSON, launch.launchMethod)
        assertTrue(launch.payload.contains("3388000000023275160.cardora_business_card"))

        val offlineService = GoogleWalletService(
            context = context,
            config = WalletServiceConfig(
                issuerId = "3388000000023275160",
                classSuffix = "cardora_business_card"
            ),
            networkAvailabilityProvider = { false }
        )
        val offlineResult = offlineService.requestWalletPass(sampleProfile(), isUpdate = false)
        assertTrue(offlineResult is WalletOperationResult.Error)
    }

    @Test
    fun parseSavePassesActivityResult_mapsOfficialPayClientCodes() {
        assertEquals(
            WalletActivityResult.Saved,
            GoogleWalletService.parseSavePassesActivityResult(Activity.RESULT_OK, null)
        )
        assertEquals(
            WalletActivityResult.Canceled,
            GoogleWalletService.parseSavePassesActivityResult(Activity.RESULT_CANCELED, null)
        )
        assertEquals(
            WalletActivityResult.ApiUnavailable,
            GoogleWalletService.parseSavePassesActivityResult(PayClient.SavePassesResult.API_UNAVAILABLE, null)
        )

        val saveErrorIntent = Intent().putExtra(
            PayClient.EXTRA_API_ERROR_MESSAGE,
            "App signing certificate SHA-1 is not authorized"
        )
        val saveError = GoogleWalletService.parseSavePassesActivityResult(
            PayClient.SavePassesResult.SAVE_ERROR,
            saveErrorIntent
        )
        assertEquals(
            WalletActivityResult.SaveError("App signing certificate SHA-1 is not authorized"),
            saveError
        )
    }

    @Test
    fun signingCertificateInspector_formatsUppercaseColonSeparatedSha1() {
        val formatted = AppSigningCertificateInspector.formatSha1Digest("cardora-cert".toByteArray())
        val sha1Pattern = Regex("^([0-9A-F]{2}:){19}[0-9A-F]{2}$")
        assertTrue("Expected colon-separated SHA-1 but got $formatted", sha1Pattern.matches(formatted))
    }

    @Test
    fun walletScreen_displaysAddButtonAndAdvancedSigningDiagnostics() {
        val profile = sampleProfile()
        val qrPayload = WalletPassPayloadBuilder.resolveQrPayload(profile)
        var addClicked = false

        composeRule.setContent {
            CardoraTheme {
                WalletScreen(
                    profile = profile,
                    qrPayload = qrPayload,
                    isLiveIssuanceConfigured = true,
                    walletSdkAvailability = WalletSdkAvailability.AVAILABLE,
                    isBusy = false,
                    onAddToWallet = { addClicked = true },
                    onUpdateWalletPass = {},
                    onNavigateBack = {},
                    issuanceMode = WalletIssuanceMode.NATIVE_ANDROID_SDK,
                    walletClassId = "3388000000023275160.cardora_business_card",
                    installedPackageName = "com.aistudio.cardora.vqzjmk",
                    installedSigningSha1 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD",
                    showDeveloperDiagnostics = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("add_to_google_wallet_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(addClicked)

        composeRule.onNodeWithTag("wallet_advanced_details_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("3388000000023275160.cardora_business_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_installed_sha1_value").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_copy_sha1_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Compact vCard 3.0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Use Hosted Card URL for pass QR").assertDoesNotExist()
    }

    @Test
    fun walletScreen_hidesAdvancedDetailsByDefaultWhenDeveloperModeDisabled() {
        val profile = sampleProfile()
        val qrPayload = WalletPassPayloadBuilder.resolveQrPayload(profile)
        var addClicked = false

        composeRule.setContent {
            CardoraTheme {
                WalletScreen(
                    profile = profile,
                    qrPayload = qrPayload,
                    isLiveIssuanceConfigured = true,
                    walletSdkAvailability = WalletSdkAvailability.AVAILABLE,
                    isBusy = false,
                    onAddToWallet = { addClicked = true },
                    onUpdateWalletPass = {},
                    onNavigateBack = {},
                    issuanceMode = WalletIssuanceMode.NATIVE_ANDROID_SDK,
                    walletClassId = "3388000000023275160.cardora_business_card",
                    installedPackageName = "com.aistudio.cardora.vqzjmk",
                    installedSigningSha1 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallet_advanced_details_toggle").assertDoesNotExist()
        composeRule.onNodeWithTag("wallet_advanced_details_content").assertDoesNotExist()
        composeRule.onNodeWithTag("wallet_installed_sha1_value").assertDoesNotExist()
        composeRule.onNodeWithTag("wallet_copy_sha1_button").assertDoesNotExist()

        composeRule.onNodeWithTag("add_to_google_wallet_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(addClicked)
    }

    @Test
    fun aboutCardoraScreen_sevenTapsShowCountdownAndEnableDeveloperMode() {
        var enabled = false
        val feedbackMessages = mutableListOf<String>()

        composeRule.setContent {
            CardoraTheme {
                AboutCardoraScreen(
                    onNavigateBack = {},
                    onOpenPrivacyPolicy = {},
                    onOpenTermsOfUse = {},
                    onOpenLicenses = {},
                    isDeveloperModeEnabled = enabled,
                    onEnableDeveloperMode = { enabled = true },
                    onFeedback = { msg, _ -> feedbackMessages.add(msg) }
                )
            }
        }
        composeRule.waitForIdle()

        // First 3 taps are silent and do not enable developer mode
        repeat(3) {
            composeRule.onNodeWithTag("about_version_text").performScrollTo().performClick()
        }
        assertFalse(enabled)
        assertTrue(feedbackMessages.isEmpty())

        // Final 3 taps before activation display countdown notifications
        composeRule.onNodeWithTag("about_version_text").performClick()
        composeRule.onNodeWithTag("about_version_text").performClick()
        composeRule.onNodeWithTag("about_version_text").performClick()
        assertFalse(enabled)
        assertEquals(
            listOf(
                "You are 3 steps away from enabling developer mode.",
                "You are 2 steps away from enabling developer mode.",
                "You are 1 step away from enabling developer mode."
            ),
            feedbackMessages
        )

        // 7th tap enables developer mode
        composeRule.onNodeWithTag("about_version_text").performClick()
        assertTrue(enabled)
        assertEquals("Developer mode enabled", feedbackMessages.last())
    }

    @Test
    fun settingsScreen_developerOptionsShownOnlyWhenEnabledAndCanDisable() {
        var developerMode = false
        var feedback = ""

        composeRule.setContent {
            CardoraTheme {
                SettingsScreen(
                    themeMode = AppThemeMode.DARK,
                    profiles = listOf(sampleProfile()),
                    restorePreview = null,
                    onSelectTheme = {},
                    onExportBackupJson = { Result.success("{}") },
                    onInspectBackupJson = {},
                    onConfirmRestore = {},
                    onDismissRestorePreview = {},
                    onDeleteAllData = {},
                    onOpenWalletForProfile = {},
                    onOpenHelpFaq = {},
                    onOpenPrivacyPolicy = {},
                    onOpenTermsOfUse = {},
                    onOpenAboutCardora = {},
                    onFeedback = { msg, _ -> feedback = msg },
                    isDeveloperModeEnabled = developerMode,
                    onDisableDeveloperMode = { developerMode = false }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_disable_developer_mode").assertDoesNotExist()
    }

    @Test
    fun settingsScreen_disableDeveloperModeActionTriggersCallback() {
        var disabledCalled = false
        var feedback = ""

        composeRule.setContent {
            CardoraTheme {
                SettingsScreen(
                    themeMode = AppThemeMode.DARK,
                    profiles = listOf(sampleProfile()),
                    restorePreview = null,
                    onSelectTheme = {},
                    onExportBackupJson = { Result.success("{}") },
                    onInspectBackupJson = {},
                    onConfirmRestore = {},
                    onDismissRestorePreview = {},
                    onDeleteAllData = {},
                    onOpenWalletForProfile = {},
                    onOpenHelpFaq = {},
                    onOpenPrivacyPolicy = {},
                    onOpenTermsOfUse = {},
                    onOpenAboutCardora = {},
                    onFeedback = { msg, _ -> feedback = msg },
                    isDeveloperModeEnabled = true,
                    onDisableDeveloperMode = { disabledCalled = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Developer options").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_disable_developer_mode").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(disabledCalled)
        assertEquals("Developer mode disabled.", feedback)
    }

    @Test
    fun developerMode_persistsAndDoesNotAffectWalletPassIssuance() = runTest {
        val store = PreferencesStore(context)
        store.clearAll()
        assertFalse(store.getPreferencesOnce().developerModeEnabled)

        val profile = sampleProfile()
        val service = GoogleWalletService(
            context = context,
            config = WalletServiceConfig(
                issuerId = "3388000000023275160",
                classSuffix = "cardora_business_card"
            ),
            networkAvailabilityProvider = { true }
        )

        val disabledResult = service.requestWalletPass(profile, isUpdate = false) as WalletOperationResult.LaunchSaveFlow
        assertEquals(WalletLaunchMethod.NATIVE_UNSIGNED_JSON, disabledResult.launchMethod)

        store.setDeveloperModeEnabled(true)
        assertTrue(PreferencesStore(context).getPreferencesOnce().developerModeEnabled)

        val enabledResult = service.requestWalletPass(profile, isUpdate = false) as WalletOperationResult.LaunchSaveFlow
        assertEquals(disabledResult.launchMethod, enabledResult.launchMethod)
        assertEquals(disabledResult.passObjectId, enabledResult.passObjectId)
        assertEquals(
            JSONObject(disabledResult.payload).getJSONObject("payload").toString(),
            JSONObject(enabledResult.payload).getJSONObject("payload").toString()
        )

        store.setDeveloperModeEnabled(false)
        assertFalse(PreferencesStore(context).getPreferencesOnce().developerModeEnabled)
    }

    @Test
    fun payloadBuilder_supportsPerProfileHttpsLogoFallbackAndStablePassId() {
        val logoUrl = "https://cdn.meridian.example/assets/brand-logo.png"
        val profileWithLogo = sampleProfile(id = "card-logo", logoUrl = logoUrl)
        val profileWithoutLogo = sampleProfile(id = "card-default", logoUrl = null)
        val profileWithInvalidLogo = sampleProfile(id = "card-invalid", logoUrl = "http://insecure.example/logo.png")

        val builtWithLogo = WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = profileWithLogo,
            issuerId = "3388000000023275160",
            classSuffix = "cardora_business_card"
        ).getOrThrow()
        val objWithLogo = JSONObject(builtWithLogo.unsignedJson)
            .getJSONObject("payload")
            .getJSONArray("genericObjects")
            .getJSONObject(0)

        assertEquals(logoUrl, builtWithLogo.logoUrl)
        assertTrue(objWithLogo.has("logo"))
        assertEquals(
            logoUrl,
            objWithLogo.getJSONObject("logo").getJSONObject("sourceUri").getString("uri")
        )
        assertEquals(
            "Meridian Systems logo",
            objWithLogo.getJSONObject("logo").getJSONObject("contentDescription")
                .getJSONObject("defaultValue").getString("value")
        )

        // Updating logo preserves the exact same stable pass object ID and class ID (no duplicate IDs)
        val updatedLogoUrl = "https://cdn.meridian.example/assets/brand-logo-v2.png"
        val builtUpdated = WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = profileWithLogo.copy(walletConfig = profileWithLogo.walletConfig.copy(logoUrl = updatedLogoUrl)),
            issuerId = "3388000000023275160",
            classSuffix = "cardora_business_card"
        ).getOrThrow()
        assertEquals(builtWithLogo.fullObjectId, builtUpdated.fullObjectId)
        assertEquals(builtWithLogo.fullClassId, builtUpdated.fullClassId)
        assertEquals(updatedLogoUrl, builtUpdated.logoUrl)

        // Profile without logo omits GenericObject.logo so Google Wallet preserves default letter icon
        val builtDefault = WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = profileWithoutLogo,
            issuerId = "3388000000023275160",
            classSuffix = "cardora_business_card"
        ).getOrThrow()
        val objDefault = JSONObject(builtDefault.unsignedJson)
            .getJSONObject("payload")
            .getJSONArray("genericObjects")
            .getJSONObject(0)
        assertNull(builtDefault.logoUrl)
        assertFalse(objDefault.has("logo"))

        // Invalid/non-HTTPS URLs are rejected and omitted safely
        val builtInvalid = WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = profileWithInvalidLogo,
            issuerId = "3388000000023275160",
            classSuffix = "cardora_business_card"
        ).getOrThrow()
        val objInvalid = JSONObject(builtInvalid.unsignedJson)
            .getJSONObject("payload")
            .getJSONArray("genericObjects")
            .getJSONObject(0)
        assertNull(builtInvalid.logoUrl)
        assertFalse(objInvalid.has("logo"))

        assertNull(WalletPassPayloadBuilder.normalizeWalletLogoUrl("http://example.com/logo.png"))
        assertNull(WalletPassPayloadBuilder.normalizeWalletLogoUrl("file:///storage/emulated/0/logo.png"))
        assertNull(WalletPassPayloadBuilder.normalizeWalletLogoUrl("content://media/external/images/1"))
        assertNull(WalletPassPayloadBuilder.normalizeWalletLogoUrl("data:image/png;base64,AAAA"))
        assertNull(WalletPassPayloadBuilder.normalizeWalletLogoUrl("https://localhost/logo.png"))
        assertNull(WalletPassPayloadBuilder.normalizeWalletLogoUrl("https://example.com/my logo.png"))
        assertEquals(
            "https://example.com/logo.png",
            WalletPassPayloadBuilder.normalizeWalletLogoUrl("  https://example.com/logo.png  ")
        )
    }

    @Test
    fun walletScreen_passIconEditorValidatesHttpsUrlAndSaves() {
        val profile = sampleProfile(logoUrl = null)
        val qrPayload = WalletPassPayloadBuilder.resolveQrPayload(profile)
        var savedLogoUrl: String? = "UNSET"

        composeRule.setContent {
            CardoraTheme {
                WalletScreen(
                    profile = profile,
                    qrPayload = qrPayload,
                    isLiveIssuanceConfigured = true,
                    walletSdkAvailability = WalletSdkAvailability.AVAILABLE,
                    isBusy = false,
                    onAddToWallet = {},
                    onUpdateWalletPass = {},
                    onNavigateBack = {},
                    onSaveWalletLogoUrl = { savedLogoUrl = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallet_pass_icon_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Default letter icon").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_logo_remove_button").assertDoesNotExist()

        composeRule.onNodeWithTag("wallet_logo_change_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_logo_editor_dialog").assertIsDisplayed()

        // Invalid HTTP URL shows inline error and disables Save
        composeRule.onNodeWithTag("wallet_logo_url_input").performTextInput("http://insecure.example/logo.png")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_logo_url_error").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_logo_save_button").assertIsNotEnabled()

        // Valid HTTPS URL enables Save and invokes callback
        composeRule.onNodeWithTag("wallet_logo_url_input").performTextClearance()
        composeRule.onNodeWithTag("wallet_logo_url_input").performTextInput("https://cdn.meridian.example/icon.png")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_logo_url_error").assertDoesNotExist()
        composeRule.onNodeWithTag("wallet_logo_save_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals("https://cdn.meridian.example/icon.png", savedLogoUrl)
    }

    @Test
    fun walletScreen_configuredPassIconShowsHostAndRemoveAction() {
        val profile = sampleProfile(logoUrl = "https://cdn.meridian.example/icon.png")
        val qrPayload = WalletPassPayloadBuilder.resolveQrPayload(profile)
        var removedCallbackValue: String? = "UNSET"

        composeRule.setContent {
            CardoraTheme {
                WalletScreen(
                    profile = profile,
                    qrPayload = qrPayload,
                    isLiveIssuanceConfigured = true,
                    walletSdkAvailability = WalletSdkAvailability.AVAILABLE,
                    isBusy = false,
                    onAddToWallet = {},
                    onUpdateWalletPass = {},
                    onNavigateBack = {},
                    onSaveWalletLogoUrl = { removedCallbackValue = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Custom HTTPS logo · cdn.meridian.example").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_logo_remove_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertNull(removedCallbackValue)
    }

    @Test
    fun backupManager_roundTripsPerProfileWalletLogosAndAcceptsLegacyBackupWithoutLogoField() = runTest {
        val backupManager = BackupManager(ImageStorageManager(context))
        val cardWithLogo = sampleProfile(
            id = "backup-logo-1",
            firstName = "Elena",
            lastName = "Vance",
            logoUrl = "https://cdn.meridian.example/elena-logo.png"
        )
        val cardWithoutLogo = sampleProfile(
            id = "backup-logo-2",
            firstName = "Marcus",
            lastName = "Chen",
            logoUrl = null
        )

        val exportedJson = backupManager.createBackupJson(
            profiles = listOf(cardWithLogo, cardWithoutLogo),
            primaryProfileId = cardWithLogo.id,
            themeMode = AppThemeMode.DARK,
            featuredProfileId = cardWithoutLogo.id
        ).getOrThrow()

        val validation = backupManager.validateBackupJson(exportedJson)
        assertTrue("Expected valid backup, got $validation", validation is BackupValidationResult.Valid)
        val restored = backupManager.materializeRestoredProfiles(
            (validation as BackupValidationResult.Valid).preview.document
        ).getOrThrow()

        assertEquals(2, restored.size)
        assertEquals(
            "https://cdn.meridian.example/elena-logo.png",
            restored.first { it.id == cardWithLogo.id }.walletConfig.logoUrl
        )
        assertNull(restored.first { it.id == cardWithoutLogo.id }.walletConfig.logoUrl)

        // Legacy backup without walletConfig.logoUrl and without featuredProfileId still validates and restores cleanly
        val legacyBaseJson = backupManager.createBackupJson(
            profiles = listOf(cardWithoutLogo),
            primaryProfileId = cardWithoutLogo.id,
            themeMode = AppThemeMode.DARK,
            featuredProfileId = null
        ).getOrThrow()
        assertFalse("Null logoUrl should be omitted for backward compatibility", legacyBaseJson.contains("\"logoUrl\""))
        assertFalse("Null featuredProfileId should be omitted for backward compatibility", legacyBaseJson.contains("\"featuredProfileId\""))

        val legacyValidation = backupManager.validateBackupJson(legacyBaseJson)
        assertTrue("Legacy backup without logoUrl must remain valid", legacyValidation is BackupValidationResult.Valid)
        val legacyRestored = backupManager.materializeRestoredProfiles(
            (legacyValidation as BackupValidationResult.Valid).preview.document
        ).getOrThrow()
        assertNull(legacyRestored.first().walletConfig.logoUrl)
    }

    @Test
    fun backupManager_restoresLegacyBackupWithHostedCardDataAndPreservesWebsitesAndDirectVCardQr() = runTest {
        val backupManager = BackupManager(ImageStorageManager(context))
        val legacyProfile = sampleProfile(
            id = "legacy-hosted-1",
            firstName = "Elena",
            lastName = "Vance",
            website = "https://meridian.example",
            useHostedUrlForQr = true,
            approvedHostedUrl = "https://old-hosted.example/card/elena",
            logoUrl = "https://cdn.meridian.example/elena-logo.png"
        ).copy(
            hostedConfig = HostedProfileConfig(
                isPublished = true,
                publicSlug = "elena-vance",
                publicUrl = "https://old-hosted.example/card/elena"
            )
        )

        val legacyJson = backupManager.createBackupJson(
            profiles = listOf(legacyProfile),
            primaryProfileId = legacyProfile.id,
            themeMode = AppThemeMode.DARK,
            featuredProfileId = legacyProfile.id
        ).getOrThrow()

        val validation = backupManager.validateBackupJson(legacyJson)
        assertTrue("Legacy backup containing hostedConfig must validate cleanly", validation is BackupValidationResult.Valid)

        val restored = backupManager.materializeRestoredProfiles(
            (validation as BackupValidationResult.Valid).preview.document
        ).getOrThrow()
        assertEquals(1, restored.size)
        val restoredProfile = restored.first()
        assertEquals("https://meridian.example", restoredProfile.validWebsites.first().normalizedUrl)
        assertEquals("https://cdn.meridian.example/elena-logo.png", restoredProfile.walletConfig.logoUrl)

        val qrPayload = WalletPassPayloadBuilder.resolveQrPayload(restoredProfile)
        assertTrue(qrPayload.contains("BEGIN:VCARD"))
        assertFalse(qrPayload.contains("old-hosted.example"))
    }

    @Test
    fun shareScreen_omitsHostedBusinessCardAndOnlineSharingHeadingWhileRetainingStandaloneWallet() {
        val profile = sampleProfile()
        var walletOpenedFor: String? = null

        composeRule.setContent {
            CardoraTheme {
                ShareScreen(
                    profiles = listOf(profile),
                    primaryProfile = profile,
                    onOpenFullQr = {},
                    onOpenCustomShare = {},
                    onOpenWallet = { walletOpenedFor = it },
                    onFeedback = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Online sharing").assertDoesNotExist()
        composeRule.onNodeWithText("Hosted Business Card").assertDoesNotExist()
        composeRule.onNodeWithTag("share_hosted_card_button").assertDoesNotExist()

        composeRule.onNodeWithTag("share_wallet_button").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(profile.id, walletOpenedFor)
    }

    @Test
    fun helpFaqScreen_omitsHostedBusinessCardsCategory() {
        composeRule.setContent {
            CardoraTheme {
                HelpFaqScreen(onNavigateBack = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("help_category_hosted_cards").assertDoesNotExist()
        composeRule.onNodeWithText("Hosted business cards").assertDoesNotExist()
        composeRule.onNodeWithTag("help_category_google_wallet").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun generateReissuedPassObjectId_producesUniqueValidSuffixWithoutChangingProfileId() {
        val profileId = "prof-esri"
        val id1 = WalletPassPayloadBuilder.generateReissuedPassObjectId(profileId, timestampMs = 1771560000000L)
        val id2 = WalletPassPayloadBuilder.generateReissuedPassObjectId(profileId, timestampMs = 1771560001000L)

        assertNotEquals(id1, id2)
        assertTrue("Expected to start with cardora_pass_profesri, got: $id1", id1.startsWith("cardora_pass_profesri"))
        assertTrue("Expected length <= 64, was: ${id1.length}", id1.length <= 64)
        assertTrue("Expected length <= 64, was: ${id2.length}", id2.length <= 64)
        assertTrue("Expected safe chars, was: $id1", id1.matches(Regex("^[A-Za-z0-9._-]+$")))
    }

    @Test
    fun buildUnsignedSavePassesPayload_withObjectSuffixOverride_usesProvidedSuffix() {
        val profile = sampleProfile(id = "esri-card", logoUrl = "https://example.com/logo.png")
        val customSuffix = "cardora_pass_esri_reissued_99999"

        val built = WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = profile,
            issuerId = "3388000000023275160",
            classSuffix = "cardora_business_card",
            objectSuffixOverride = customSuffix
        ).getOrThrow()

        assertEquals(customSuffix, built.objectSuffix)
        assertEquals("3388000000023275160.$customSuffix", built.fullObjectId)
        assertTrue(built.unsignedJson.contains("3388000000023275160.$customSuffix"))
        assertEquals("https://example.com/logo.png", built.logoUrl)
        assertTrue(built.unsignedJson.contains("example.com"))
    }

    @Test
    fun reissuePass_uiRowVisibleOnlyForIssuedProfilesAndTriggersConfirmationDialog() {
        val unissuedProfile = sampleProfile(id = "p-unissued")
        val issuedProfile = sampleProfile(id = "p-issued").copy(
            walletConfig = WalletPassConfig(isIssued = true, passObjectId = "cardora_pass_initial")
        )

        var currentProfile by mutableStateOf(unissuedProfile)
        var reissueInvoked = false

        composeRule.setContent {
            CardoraTheme {
                WalletScreen(
                    profile = currentProfile,
                    qrPayload = "BEGIN:VCARD\nVERSION:3.0\nFN:Elena Vance\nEND:VCARD",
                    isLiveIssuanceConfigured = true,
                    walletSdkAvailability = WalletSdkAvailability.AVAILABLE,
                    isBusy = false,
                    onAddToWallet = {},
                    onUpdateWalletPass = {},
                    onReissueWalletPass = { reissueInvoked = true },
                    onNavigateBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Unissued profile: Reissue Pass row does NOT appear
        composeRule.onNodeWithTag("wallet_reissue_pass_action").assertDoesNotExist()

        // Issued profile: Reissue Pass row appears
        currentProfile = issuedProfile
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallet_reissue_pass_action").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Reissue Pass").performScrollTo().assertIsDisplayed()

        // Clicking Reissue Pass opens the confirmation dialog explaining the requirement to delete the old pass
        composeRule.onNodeWithTag("wallet_reissue_pass_action").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallet_reissue_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Reissue Google Wallet Pass").assertIsDisplayed()
        composeRule.onNodeWithText("Important: Before saving the new pass, please open Google Wallet and delete the existing pass for this card to avoid duplicates on your device.").assertIsDisplayed()

        // Canceling dismisses dialog without invoking reissue
        composeRule.onNodeWithTag("wallet_cancel_reissue_button").performClick()
        composeRule.waitForIdle()
        assertFalse(reissueInvoked)
        composeRule.onNodeWithTag("wallet_reissue_dialog").assertDoesNotExist()

        // Reopen dialog and confirm
        composeRule.onNodeWithTag("wallet_reissue_pass_action").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_confirm_reissue_button").performClick()
        composeRule.waitForIdle()
        assertTrue(reissueInvoked)
    }

    @Test
    fun viewModel_reissueFlowPersistsNewObjectIdOnlyUponSuccessfulSave() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, CardoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = PreferencesStore(context)
            val imageStorage = ImageStorageManager(context)
            val repository = ProfileRepository(context, db.cardProfileDao(), prefs, imageStorage)

            val serviceConfig = WalletServiceConfig(
                issuerId = "3388000000023275160",
                classSuffix = "cardora_business_card"
            )
            val service = GoogleWalletService(
                context = context,
                config = serviceConfig,
                networkAvailabilityProvider = { true }
            )
            val viewModel = CardoraViewModel(
                repository = repository,
                backupManager = BackupManager(imageStorage),
                googleWalletService = service
            )

            val initialProfile = sampleProfile(id = "esri-card").copy(
                walletConfig = WalletPassConfig(
                    isIssued = true,
                    passObjectId = "cardora_pass_initial_id",
                    logoUrl = "https://example.com/logo.png"
                )
            )
            repository.saveProfile(initialProfile, makePrimaryIfFirst = true)

            val collectJob = backgroundScope.launch(kotlinx.coroutines.Dispatchers.Unconfined) {
                viewModel.uiState.collect()
            }

            // Wait for profile to load into ViewModel state
            val deadline = System.currentTimeMillis() + 5000
            while (viewModel.getProfileById(initialProfile.id) == null && System.currentTimeMillis() < deadline) {
                composeRule.waitForIdle()
                Thread.sleep(50)
            }
            val loadedProfile = viewModel.getProfileById(initialProfile.id)
            assertTrue("Expected profile loaded in viewModel, but got null. uiState.profiles=${viewModel.uiState.value.profiles.map { it.id }}", loadedProfile != null)

            // Trigger Reissue Pass
            viewModel.requestReissueWalletPass(initialProfile.id)
            val saveDeadline = System.currentTimeMillis() + 5000
            while (viewModel.pendingWalletSave.value == null && System.currentTimeMillis() < saveDeadline) {
                composeRule.waitForIdle()
                Thread.sleep(50)
            }

            // Verify a pending save was prepared with a new unique object ID
            val pendingSave = viewModel.pendingWalletSave.value
            assertTrue("Expected pending save, status=${viewModel.uiState.value.statusBanner?.text}", pendingSave != null)
            val newPassObjectId = pendingSave!!.passObjectId
            assertNotEquals("cardora_pass_initial_id", newPassObjectId)
            assertTrue(newPassObjectId.startsWith("cardora_pass_esricard"))

            // Verify that the repository has NOT changed the object ID yet (preserved on failure/cancel)
            val currentBeforeSuccess = db.cardProfileDao().getById(initialProfile.id)!!.toDomain()!!
            assertEquals("cardora_pass_initial_id", currentBeforeSuccess.walletConfig.passObjectId)

            // Simulate user cancellation: state is cleared, previous object ID retained
            viewModel.onWalletSaveFlowCompleted()
            assertNull(viewModel.pendingWalletSave.value)
            val currentAfterCancel = db.cardProfileDao().getById(initialProfile.id)!!.toDomain()!!
            assertEquals("cardora_pass_initial_id", currentAfterCancel.walletConfig.passObjectId)

            // Now simulate successful save: markWalletPassSaved is called with the new object ID
            viewModel.markWalletPassSaved(
                profileId = initialProfile.id,
                passObjectId = newPassObjectId,
                isUpdate = false
            )
            val updateDeadline = System.currentTimeMillis() + 5000
            while (db.cardProfileDao().getById(initialProfile.id)!!.toDomain()!!.walletConfig.passObjectId != newPassObjectId
                && System.currentTimeMillis() < updateDeadline
            ) {
                composeRule.waitForIdle()
                Thread.sleep(50)
            }

            val currentAfterSuccess = db.cardProfileDao().getById(initialProfile.id)!!.toDomain()!!
            assertEquals(newPassObjectId, currentAfterSuccess.walletConfig.passObjectId)
            assertTrue(currentAfterSuccess.walletConfig.isIssued)

            // Wait for ViewModel uiState to reflect the persisted updated passObjectId
            val vmSyncDeadline = System.currentTimeMillis() + 5000
            while (viewModel.getProfileById(initialProfile.id)?.walletConfig?.passObjectId != newPassObjectId
                && System.currentTimeMillis() < vmSyncDeadline
            ) {
                composeRule.waitForIdle()
                Thread.sleep(50)
            }
            assertEquals(newPassObjectId, viewModel.getProfileById(initialProfile.id)?.walletConfig?.passObjectId)

            // Subsequent ordinary updates keep this new object ID without reissuing
            viewModel.requestAddOrUpdateWalletPass(initialProfile.id, isUpdate = true)
            val subDeadline = System.currentTimeMillis() + 5000
            while (viewModel.pendingWalletSave.value == null && System.currentTimeMillis() < subDeadline) {
                composeRule.waitForIdle()
                Thread.sleep(50)
            }
            val subsequentSave = viewModel.pendingWalletSave.value
            assertEquals(newPassObjectId, subsequentSave!!.passObjectId)

            collectJob.cancel()
        } finally {
            db.close()
        }
    }
}
