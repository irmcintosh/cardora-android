package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CardProfileEntity
import com.example.data.local.CardoraDatabase
import com.example.data.local.CardoraJson
import com.example.data.local.ImageStorageManager
import com.example.data.local.PreferencesStore
import com.example.data.local.ProfileRepository
import com.example.domain.BackupManager
import com.example.domain.BackupValidationResult
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CardStyle
import com.example.model.EmailEntry
import com.example.model.PhoneEntry
import com.example.ui.components.BusinessCardRenderer
import com.example.ui.components.CardInteractions
import com.example.ui.screens.AppearanceEditorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CardoraTheme
import com.example.ui.theme.accentColor
import com.example.ui.theme.cardBorderColor
import com.example.ui.theme.cardGradientColors
import com.example.ui.theme.hexString
import com.example.ui.theme.onAccentColor
import com.example.ui.theme.swatchColor
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class AppearanceRedesignVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: CardoraDatabase
    private lateinit var prefs: PreferencesStore
    private lateinit var imageStorage: ImageStorageManager
    private lateinit var repository: ProfileRepository
    private lateinit var backupManager: BackupManager

    private val sampleProfile = BusinessCardProfile(
        id = "prof-elena",
        profileLabel = "Corporate",
        firstName = "Elena",
        lastName = "Vance",
        title = "Principal Product Architect",
        organization = "Meridian Systems",
        phones = listOf(PhoneEntry(countryCode = "+1", number = "555-310-7428")),
        emails = listOf(EmailEntry(address = "elena.vance@meridian.com")),
        appearance = CardAppearance(style = CardStyle.CLASSIC, accent = AccentPreset.SAPPHIRE)
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CardoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesStore(context)
        imageStorage = ImageStorageManager(context)
        repository = ProfileRepository(context, db.cardProfileDao(), prefs, imageStorage)
        backupManager = BackupManager(imageStorage)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `appearance screen selects all 7 designs via swipe and dots and removes card style gallery and app theme`() {
        var savedAppearance: CardAppearance? = null

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                AppearanceEditorScreen(
                    profile = sampleProfile,
                    currentThemeMode = AppThemeMode.DARK,
                    onSave = { savedAppearance = it },
                    onCancel = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Initial state
        composeRule.onNodeWithTag("appearance_design_name").assertIsDisplayed()
        composeRule.onNodeWithText("Classic").assertIsDisplayed()
        composeRule.onNodeWithText("Design 1 of 7").assertIsDisplayed()

        // Application Theme and separate Card Style gallery are completely absent
        composeRule.onNodeWithText("Application Theme").assertDoesNotExist()
        composeRule.onNodeWithText("Card Style (7 Designs)").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_option_system").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_option_dark").assertDoesNotExist()
        composeRule.onNodeWithTag("theme_option_light").assertDoesNotExist()
        composeRule.onNodeWithTag("style_option_classic").assertDoesNotExist()

        // Swipe left across card body advances to Design 2 (Minimal), swipe right returns to Design 1 (Classic)
        composeRule.onNodeWithTag("appearance_design_pager").performTouchInput {
            swipeLeft(startX = width * 0.78f, endX = width * 0.15f, durationMillis = 250)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Design 2 of 7").assertIsDisplayed()
        composeRule.onNodeWithText("Minimal").assertIsDisplayed()

        composeRule.onNodeWithTag("appearance_design_pager").performTouchInput {
            swipeRight(startX = width * 0.22f, endX = width * 0.85f, durationMillis = 250)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Design 1 of 7").assertIsDisplayed()
        composeRule.onNodeWithText("Classic").assertIsDisplayed()

        // Tapping pagination dots selects each of the 7 designs directly while keeping Sapphire accent
        CardStyle.entries.forEachIndexed { index, style ->
            composeRule.onNodeWithTag("appearance_dot_${style.name.lowercase()}").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("appearance_design_name").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText(style.displayName).assertIsDisplayed()
            composeRule.onNodeWithText("Design ${index + 1} of 7").assertIsDisplayed()
            composeRule.onNodeWithTag("appearance_selected_accent_name").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Sapphire").assertIsDisplayed()
        }

        // Save applies the 7th design (Horizon) with Sapphire preserved
        composeRule.onNodeWithTag("appearance_save_button").performClick()
        assertEquals(CardStyle.HORIZON, savedAppearance?.style)
        assertEquals(AccentPreset.SAPPHIRE, savedAppearance?.accent)
    }

    @Test
    fun `all 12 accent colors are selectable in horizontal row without altering selected design`() {
        val startingProfile = sampleProfile.copy(
            appearance = CardAppearance(style = CardStyle.EXECUTIVE, accent = AccentPreset.SAPPHIRE)
        )
        var savedAppearance: CardAppearance? = null

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                AppearanceEditorScreen(
                    profile = startingProfile,
                    currentThemeMode = AppThemeMode.DARK,
                    onSave = { savedAppearance = it },
                    onCancel = {}
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals(12, AccentPreset.entries.size)
        AccentPreset.entries.forEachIndexed { index, preset ->
            composeRule.onNodeWithTag("appearance_accent_row").performScrollTo().performScrollToIndex(index)
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("accent_option_${preset.name.lowercase()}").performClick()
            composeRule.waitForIdle()

            // Selected color name updates and design stays Executive
            composeRule.onNodeWithTag("appearance_selected_accent_name").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText(preset.displayName).assertIsDisplayed()
            composeRule.onNodeWithTag("appearance_design_name").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Executive").assertIsDisplayed()
            composeRule.onNodeWithText("Design 5 of 7").assertIsDisplayed()
        }

        composeRule.onNodeWithTag("appearance_save_button").performClick()
        assertEquals(CardStyle.EXECUTIVE, savedAppearance?.style)
        assertEquals(AccentPreset.INDIGO, savedAppearance?.accent)
    }

    @Test
    fun `defaults resets only profile appearance and cancel discards unsaved changes`() {
        val customProfile = sampleProfile.copy(
            appearance = CardAppearance(style = CardStyle.EDITORIAL, accent = AccentPreset.RUBY)
        )
        var savedAppearance: CardAppearance? = null
        var cancelCount = 0

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.LIGHT) {
                AppearanceEditorScreen(
                    profile = customProfile,
                    currentThemeMode = AppThemeMode.LIGHT,
                    onSave = { savedAppearance = it },
                    onCancel = { cancelCount++ }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Editorial").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_selected_accent_name").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Ruby").assertIsDisplayed()

        // Tap Defaults -> resets to Classic + Sapphire temporarily
        composeRule.onNodeWithTag("appearance_restore_defaults").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("appearance_design_name").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Classic").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_selected_accent_name").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Sapphire").assertIsDisplayed()

        // Cancel discards unsaved changes and does NOT call onSave
        composeRule.onNodeWithTag("appearance_cancel_button").performClick()
        assertEquals(1, cancelCount)
        assertEquals(null, savedAppearance)
    }

    @Test
    fun `all 84 design-color combinations render cleanly in light and dark modes`() {
        val allCombos = CardStyle.entries.flatMap { style ->
            AccentPreset.entries.map { accent -> style to accent }
        }
        assertEquals(84, allCombos.size)

        var currentMode by mutableStateOf(AppThemeMode.DARK)
        var currentCombo by mutableStateOf(allCombos.first())

        composeRule.setContent {
            val isDark = currentMode == AppThemeMode.DARK
            CardoraTheme(themeMode = currentMode, accentPreset = currentCombo.second) {
                BusinessCardRenderer(
                    profile = sampleProfile.copy(
                        appearance = CardAppearance(
                            style = currentCombo.first,
                            accent = currentCombo.second
                        )
                    ),
                    isDarkSurface = isDark,
                    interactions = CardInteractions(interactive = false)
                )
            }
        }

        listOf(AppThemeMode.DARK, AppThemeMode.LIGHT).forEach { mode ->
            val isDark = mode == AppThemeMode.DARK
            currentMode = mode
            allCombos.forEach { combo ->
                val accent = combo.second
                assertTrue(accent.hexString().startsWith("#"))
                assertTrue(accent.cardGradientColors(isDark).size == 2)
                accent.swatchColor()
                accent.cardBorderColor(isDark)
                accent.onAccentColor(isDark)
                accent.accentColor(isDark)

                currentCombo = combo
                composeRule.waitForIdle()
                composeRule.onNodeWithText("Elena Vance").assertIsDisplayed()
            }
        }
    }

    @Test
    fun `settings application theme remains functional and global theme change does not overwrite profile appearance`() = runTest {
        val p1 = repository.saveProfile(
            sampleProfile.copy(
                id = "p1",
                appearance = CardAppearance(style = CardStyle.MODERN, accent = AccentPreset.CHAMPAGNE)
            )
        )
        val p2 = repository.saveProfile(
            sampleProfile.copy(
                id = "p2",
                profileLabel = "Personal",
                appearance = CardAppearance(style = CardStyle.EXECUTIVE, accent = AccentPreset.ROSE)
            ),
            makePrimaryIfFirst = false
        )

        // Change global theme mode via repository (as Settings does)
        repository.setThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, repository.getPreferencesOnce().themeMode)

        // Profile-specific designs & accents remain completely untouched
        val reloaded = repository.getAllProfilesOnce()
        assertEquals(CardStyle.MODERN, reloaded.first { it.id == p1.id }.appearance.style)
        assertEquals(AccentPreset.CHAMPAGNE, reloaded.first { it.id == p1.id }.appearance.accent)
        assertEquals(CardStyle.EXECUTIVE, reloaded.first { it.id == p2.id }.appearance.style)
        assertEquals(AccentPreset.ROSE, reloaded.first { it.id == p2.id }.appearance.accent)

        // Verify Settings UI still controls Application Theme
        var selectedTheme = AppThemeMode.LIGHT
        composeRule.setContent {
            CardoraTheme(themeMode = selectedTheme) {
                SettingsScreen(
                    themeMode = selectedTheme,
                    profiles = reloaded,
                    restorePreview = null,
                    onSelectTheme = { selectedTheme = it },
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
                    onFeedback = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_theme_system").performClick()
        assertEquals(AppThemeMode.SYSTEM, selectedTheme)
    }

    @Test
    fun `backup restore and json deserialization preserve all 12 presets and fall back safely on unknown identifiers`() = runTest {
        // Preserved legacy identifiers & hexes
        assertEquals("#60A5FA", AccentPreset.SAPPHIRE.hexString())
        assertEquals("#34D399", AccentPreset.JADE.hexString())
        assertEquals("#A78BFA", AccentPreset.AMETHYST.hexString())
        assertEquals(AccentPreset.SAPPHIRE, AccentPreset.fromIdentifier("UNKNOWN_COLOR"))

        val oceanCard = repository.saveProfile(
            sampleProfile.copy(
                id = "p-ocean",
                appearance = CardAppearance(style = CardStyle.HORIZON, accent = AccentPreset.OCEAN)
            )
        )
        val copperCard = repository.saveProfile(
            sampleProfile.copy(
                id = "p-copper",
                profileLabel = "Studio",
                appearance = CardAppearance(style = CardStyle.EDITORIAL, accent = AccentPreset.COPPER)
            ),
            makePrimaryIfFirst = false
        )

        val backupJson = backupManager.createBackupJson(
            profiles = listOf(oceanCard, copperCard),
            primaryProfileId = oceanCard.id,
            themeMode = AppThemeMode.DARK
        ).getOrThrow()

        val valid = backupManager.validateBackupJson(backupJson)
        assertTrue(valid is BackupValidationResult.Valid)
        val preview = (valid as BackupValidationResult.Valid).preview
        val restored = backupManager.materializeRestoredProfiles(preview.document).getOrThrow()
        assertEquals(AccentPreset.OCEAN, restored.first { it.id == "p-ocean" }.appearance.accent)
        assertEquals(AccentPreset.COPPER, restored.first { it.id == "p-copper" }.appearance.accent)

        // Unknown future accent & style identifiers fall back safely without dropping the profile
        val rawEntityJson = CardoraJson.toJson(oceanCard)
            .replace("\"OCEAN\"", "\"UNKNOWN_FUTURE_ACCENT\"")
            .replace("\"HORIZON\"", "\"UNKNOWN_FUTURE_STYLE\"")
        val parsed = CardProfileEntity(
            id = oceanCard.id,
            profileLabel = oceanCard.effectiveLabel,
            payloadJson = rawEntityJson,
            createdAt = oceanCard.createdAt,
            updatedAt = oceanCard.updatedAt
        ).toDomain()

        assertNotNull(parsed)
        assertEquals(AccentPreset.SAPPHIRE, parsed!!.appearance.accent)
        assertEquals(CardStyle.CLASSIC, parsed.appearance.style)
    }
}
