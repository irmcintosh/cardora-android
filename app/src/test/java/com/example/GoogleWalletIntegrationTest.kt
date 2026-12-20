package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PreferencesStore
import com.example.data.remote.GoogleWalletService
import com.example.data.remote.WalletActivityResult
import com.example.data.remote.WalletIssuanceMode
import com.example.data.remote.WalletLaunchMethod
import com.example.data.remote.WalletOperationResult
import com.example.data.remote.WalletSdkAvailability
import com.example.data.remote.WalletServiceConfig
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.EmailEntry
import com.example.model.PhoneEntry
import com.example.model.WalletPassConfig
import com.example.model.WebsiteEntry
import com.example.ui.screens.AboutCardoraScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.CardoraTheme
import com.example.wallet.AppSigningCertificateInspector
import com.example.wallet.WalletPassPayloadBuilder
import com.google.android.gms.pay.PayClient
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
        approvedHostedUrl: String = ""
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
            approvedHostedUrl = approvedHostedUrl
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
        assertFalse(built.isHostedQr)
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
    fun payloadBuilder_generatesDistinctPassesForMultipleCardsAndSupportsHostedHttpsQr() {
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
            useHostedUrlForQr = true,
            approvedHostedUrl = "https://vertex.example/card/marcus"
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
        assertTrue(builtB.isHostedQr)
        assertEquals("https://vertex.example/card/marcus", builtB.qrPayload)
    }

    @Test
    fun service_requestWalletPass_launchesNativeSdkFlowWhenOnlineAndBlocksOffline() = runTest {
        val onlineService = GoogleWalletService(
            context = context,
            config = WalletServiceConfig(
                apiBaseUrl = "",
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
                apiBaseUrl = "",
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
        val (qrPayload, isHostedQr) = WalletPassPayloadBuilder.resolveQrPayload(profile)
        var addClicked = false

        composeRule.setContent {
            CardoraTheme {
                WalletScreen(
                    profile = profile,
                    qrPayload = qrPayload,
                    isHostedQr = isHostedQr,
                    isLiveIssuanceConfigured = true,
                    walletSdkAvailability = WalletSdkAvailability.AVAILABLE,
                    isBusy = false,
                    onSaveWalletPreferences = { _, _ -> },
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
    }

    @Test
    fun walletScreen_hidesAdvancedDetailsByDefaultWhenDeveloperModeDisabled() {
        val profile = sampleProfile()
        val (qrPayload, isHostedQr) = WalletPassPayloadBuilder.resolveQrPayload(profile)
        var addClicked = false

        composeRule.setContent {
            CardoraTheme {
                WalletScreen(
                    profile = profile,
                    qrPayload = qrPayload,
                    isHostedQr = isHostedQr,
                    isLiveIssuanceConfigured = true,
                    walletSdkAvailability = WalletSdkAvailability.AVAILABLE,
                    isBusy = false,
                    onSaveWalletPreferences = { _, _ -> },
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
                apiBaseUrl = "",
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
}
