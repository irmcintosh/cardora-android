package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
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
import com.example.domain.BackupManager
import com.example.domain.BackupValidationResult
import com.example.domain.WalletStackOrdering
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CardStyle
import com.example.ui.components.CoverContrastAnalyzer
import com.example.ui.components.CoverContrastProfile
import com.example.ui.components.WalletBusinessCard
import com.example.ui.screens.MyCardsScreen
import com.example.data.local.CardProfileEntity
import com.example.ui.theme.CardoraTheme
import com.example.ui.theme.accentColor
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Ui05AndUi01VerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: CardoraDatabase
    private lateinit var prefs: PreferencesStore
    private lateinit var imageStorage: ImageStorageManager
    private lateinit var repository: ProfileRepository
    private val tempFiles = mutableListOf<File>()

    private fun makeCard(
        id: String,
        label: String,
        title: String = "Director",
        org: String = label,
        createdAt: Long = 1000L,
        accent: AccentPreset = AccentPreset.SAPPHIRE,
        coverPath: String? = null
    ) = BusinessCardProfile(
        id = id,
        profileLabel = label,
        firstName = "Alex",
        lastName = "Morgan",
        title = title,
        organization = org,
        department = "Operations",
        coverPath = coverPath,
        appearance = CardAppearance(style = CardStyle.HORIZON, accent = accent),
        createdAt = createdAt,
        updatedAt = createdAt
    )

    private fun writeTempSolidPng(name: String, argb: Int): File {
        val file = File(context.cacheDir, "${name}_${System.nanoTime()}.png")
        val bmp = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(argb)
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
        tempFiles += file
        return file
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CardoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesStore(context)
        imageStorage = ImageStorageManager(context)
        repository = ProfileRepository(context, db.cardProfileDao(), prefs, imageStorage)
    }

    @After
    fun tearDown() {
        db.close()
        tempFiles.forEach { it.delete() }
        tempFiles.clear()
    }

    // -------------------------------------------------------------------------
    // UI-05: Shared deterministic back-to-front stack ordering
    // -------------------------------------------------------------------------

    @Test
    fun `ui05 acceptance example places new card at back and keeps collapsed peeks aligned with expanded order`() {
        val ncng = makeCard("ncng", "NCNG", createdAt = 100L)
        val esri = makeCard("esri", "Esri", createdAt = 200L)
        val personal = makeCard("personal", "Personal", createdAt = 300L)
        val consulting = makeCard("consulting", "Consulting", createdAt = 400L)

        // Existing base stack order (back to front): NCNG, Esri, Personal
        val existingIds = listOf(ncng.id, esri.id, personal.id)
        val afterAddIds = WalletStackOrdering.insertAtBack(existingIds, consulting.id)
        val base = WalletStackOrdering.resolveBaseStackOrder(
            profiles = listOf(ncng, esri, personal, consulting),
            persistedStackOrderIds = afterAddIds
        )

        assertEquals(
            listOf("consulting", "ncng", "esri", "personal"),
            base.map { it.id }
        )

        // Personal (Featured) viewed -> foreground Personal, peeks NCNG then Esri
        val viewingPersonal = WalletStackOrdering.computeStackOrder(base, viewedProfileId = personal.id)
        assertEquals(
            listOf("consulting", "ncng", "esri", "personal"),
            viewingPersonal.orderedBackToFront.map { it.id }
        )
        assertEquals(
            listOf("ncng", "esri"),
            viewingPersonal.collapsedPeeksBackToFront.map { it.id }
        )
        assertEquals("personal", viewingPersonal.foreground?.id)

        // Selecting Esri temporarily moves ONLY Esri to foreground; others keep relative base order
        val viewingEsri = WalletStackOrdering.computeStackOrder(base, viewedProfileId = esri.id)
        assertEquals(
            listOf("consulting", "ncng", "personal", "esri"),
            viewingEsri.orderedBackToFront.map { it.id }
        )
        assertEquals(
            listOf("ncng", "personal"),
            viewingEsri.collapsedPeeksBackToFront.map { it.id }
        )

        // Selecting Consulting temporarily moves ONLY Consulting to foreground
        val viewingConsulting = WalletStackOrdering.computeStackOrder(base, viewedProfileId = consulting.id)
        assertEquals(
            listOf("ncng", "esri", "personal", "consulting"),
            viewingConsulting.orderedBackToFront.map { it.id }
        )
        assertEquals(
            listOf("esri", "personal"),
            viewingConsulting.collapsedPeeksBackToFront.map { it.id }
        )
    }

    @Test
    fun `ui05 ordering handles 1 2 3 4 and 6 cards with no duplicates or missing cards`() {
        val counts = listOf(1, 2, 3, 4, 6)
        for (count in counts) {
            val cards = (1..count).map { idx ->
                makeCard(id = "c$idx", label = "Card $idx", createdAt = idx * 100L)
            }
            for (viewed in cards) {
                val order = WalletStackOrdering.computeStackOrder(cards, viewedProfileId = viewed.id)
                assertEquals("Count mismatch for $count cards", count, order.orderedBackToFront.size)
                assertEquals(
                    "Duplicate IDs for $count cards",
                    count,
                    order.orderedBackToFront.map { it.id }.toSet().size
                )
                assertEquals(
                    "Missing IDs for $count cards",
                    cards.map { it.id }.toSet(),
                    order.orderedBackToFront.map { it.id }.toSet()
                )
                assertEquals(viewed.id, order.foreground?.id)
                assertEquals(viewed.id, order.orderedBackToFront.last().id)

                val expectedBg = cards.filter { it.id != viewed.id }
                assertEquals(expectedBg.map { it.id }, order.backgroundBackToFront.map { it.id })

                val expectedPeekCount = minOf(2, count - 1)
                assertEquals(expectedPeekCount, order.collapsedPeeksBackToFront.size)
                assertEquals(
                    expectedBg.takeLast(expectedPeekCount).map { it.id },
                    order.collapsedPeeksBackToFront.map { it.id }
                )
            }
        }
    }

    @Test
    fun `ui05 repository preserves legacy order inserts new and duplicate at back and survives edit restart delete and restore`() = runTest {
        val ncng = makeCard("ncng", "NCNG", createdAt = 100L)
        val esri = makeCard("esri", "Esri", createdAt = 200L)
        val personal = makeCard("personal", "Personal", createdAt = 300L)

        // Simulate existing v6.0 database rows with NO persisted stackOrderIds yet
        db.cardProfileDao().upsert(CardProfileEntity.fromDomain(ncng))
        db.cardProfileDao().upsert(CardProfileEntity.fromDomain(esri))
        db.cardProfileDao().upsert(CardProfileEntity.fromDomain(personal))
        prefs.setPrimaryProfileId(esri.id)
        prefs.setFeaturedProfileId(personal.id)
        prefs.setStackOrderIds(emptyList())

        // Legacy upgrade retains existing back-to-front order (createdAt ASC)
        assertEquals(
            listOf("ncng", "esri", "personal"),
            repository.getAllProfilesOnce().map { it.id }
        )

        // Adding a new card ("Consulting") places it at the back (index 0)
        val consulting = makeCard("consulting", "Consulting", createdAt = 400L)
        repository.saveProfile(consulting, makePrimaryIfFirst = false)
        assertEquals(
            listOf("consulting", "ncng", "esri", "personal"),
            repository.getAllProfilesOnce().map { it.id }
        )

        // Editing an existing card ("Esri") does NOT reorder remaining cards or change createdAt
        val editedEsri = esri.copy(title = "Senior GIS Engineer", updatedAt = 999L)
        repository.saveProfile(editedEsri, makePrimaryIfFirst = false)
        val afterEdit = repository.getAllProfilesOnce()
        assertEquals(
            listOf("consulting", "ncng", "esri", "personal"),
            afterEdit.map { it.id }
        )
        assertEquals(200L, afterEdit.first { it.id == "esri" }.createdAt)

        // Duplicating a card places duplicate at the back while keeping existing relative order
        val duplicated = repository.duplicateProfile(ncng)
        assertEquals(
            listOf(duplicated.id, "consulting", "ncng", "esri", "personal"),
            repository.getAllProfilesOnce().map { it.id }
        )

        // Restart: fresh repository reading same DB & prefs preserves exact order, Featured, and Primary
        val restartedRepo = ProfileRepository(context, db.cardProfileDao(), prefs, imageStorage)
        assertEquals(
            listOf(duplicated.id, "consulting", "ncng", "esri", "personal"),
            restartedRepo.profilesFlow.first().map { it.id }
        )
        assertEquals("personal", prefs.preferencesFlow.first().featuredProfileId)
        assertEquals("esri", prefs.preferencesFlow.first().primaryProfileId)

        // Deleting a middle card ("ncng") keeps remaining cards in exact relative order
        restartedRepo.deleteProfile("ncng")
        val afterDelete = restartedRepo.getAllProfilesOnce()
        assertEquals(
            listOf(duplicated.id, "consulting", "esri", "personal"),
            afterDelete.map { it.id }
        )

        // Backup & Restore preserves exact stack order, Featured, and Primary with SHA-256 verification
        val backupManager = BackupManager(imageStorage)
        val backupJson = backupManager.createBackupJson(
            profiles = afterDelete,
            primaryProfileId = "esri",
            themeMode = AppThemeMode.DARK,
            featuredProfileId = "personal"
        ).getOrThrow()

        val validation = backupManager.validateBackupJson(backupJson)
        assertTrue("Expected valid backup", validation is BackupValidationResult.Valid)
        val doc = (validation as BackupValidationResult.Valid).preview.document

        restartedRepo.deleteAllLocalData()
        assertTrue(restartedRepo.getAllProfilesOnce().isEmpty())

        val materialized = backupManager.materializeRestoredProfiles(doc).getOrThrow()
        restartedRepo.replaceAllProfilesAtomic(
            profiles = materialized,
            primaryProfileId = doc.primaryProfileId,
            themeMode = AppThemeMode.DARK,
            featuredProfileId = doc.featuredProfileId
        )

        assertEquals(
            listOf(duplicated.id, "consulting", "esri", "personal"),
            restartedRepo.getAllProfilesOnce().map { it.id }
        )
        assertEquals("personal", prefs.preferencesFlow.first().featuredProfileId)
        assertEquals("esri", prefs.preferencesFlow.first().primaryProfileId)
    }

    @Test
    fun `ui05 my cards screen renders identical back to front visual order in collapsed peeks and expanded stack`() {
        val consulting = makeCard("consulting", "Consulting", createdAt = 400L)
        val ncng = makeCard("ncng", "NCNG", createdAt = 100L)
        val esri = makeCard("esri", "Esri", createdAt = 200L)
        val personal = makeCard("personal", "Personal", createdAt = 300L)
        val baseBackToFront = listOf(consulting, ncng, esri, personal)

        var viewedId by mutableStateOf(personal.id)
        var primaryChangeCount = 0
        var featuredChangeCount = 0

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                MyCardsScreen(
                    profiles = baseBackToFront,
                    featuredProfileId = personal.id,
                    viewedProfileId = viewedId,
                    primaryProfileId = esri.id,
                    themeMode = AppThemeMode.DARK,
                    onCreateNewProfile = {},
                    onLoadSampleDemo = {},
                    onOpenCompleteCard = {},
                    onSetViewedProfile = { viewedId = it },
                    onSetFeaturedProfile = { featuredChangeCount++ },
                    onSetPrimaryProfile = { primaryChangeCount++ },
                    onEditProfile = {},
                    onCustomizeAppearance = {},
                    onShareProfile = {},
                    onDuplicateProfile = {},
                    onOpenWallet = {},
                    onDeleteProfile = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Collapsed state: nearest 2 background cards are NCNG (top) then Esri (closer to Personal)
        composeRule.onNodeWithTag("wallet_peek_consulting").assertDoesNotExist()
        composeRule.onNodeWithTag("wallet_peek_ncng").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_peek_esri").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_personal").assertIsDisplayed()

        val ncngPeekTop = composeRule.onNodeWithTag("wallet_peek_ncng").getUnclippedBoundsInRoot().top
        val esriPeekTop = composeRule.onNodeWithTag("wallet_peek_esri").getUnclippedBoundsInRoot().top
        val personalFrontTop = composeRule.onNodeWithTag("wallet_card_personal").getUnclippedBoundsInRoot().top
        assertTrue(
            "Expected NCNG peek ($ncngPeekTop) above Esri peek ($esriPeekTop)",
            ncngPeekTop < esriPeekTop
        )
        assertTrue(
            "Expected Esri peek ($esriPeekTop) above Personal foreground ($personalFrontTop)",
            esriPeekTop < personalFrontTop
        )

        // Expand stack: top-to-bottom order must be Consulting -> NCNG -> Esri -> Personal
        composeRule.onNodeWithTag("wallet_expand_indicator").performClick()
        composeRule.waitForIdle()

        val consultingTop = composeRule.onNodeWithTag("wallet_card_consulting").getUnclippedBoundsInRoot().top
        val ncngTop = composeRule.onNodeWithTag("wallet_card_ncng").getUnclippedBoundsInRoot().top
        val esriTop = composeRule.onNodeWithTag("wallet_card_esri").getUnclippedBoundsInRoot().top
        val personalTop = composeRule.onNodeWithTag("wallet_card_personal").getUnclippedBoundsInRoot().top
        assertTrue(consultingTop < ncngTop)
        assertTrue(ncngTop < esriTop)
        assertTrue(esriTop < personalTop)

        // Tap Esri in expanded stack -> collapses with Esri foreground and peeks NCNG above Personal
        composeRule.onNodeWithTag("wallet_card_esri").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("esri", viewedId)
        assertEquals(0, primaryChangeCount)
        assertEquals(0, featuredChangeCount)

        composeRule.onNodeWithTag("wallet_peek_consulting").assertDoesNotExist()
        composeRule.onNodeWithTag("wallet_peek_ncng").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_peek_personal").assertIsDisplayed()
        val ncngPeekAfterSelect = composeRule.onNodeWithTag("wallet_peek_ncng").getUnclippedBoundsInRoot().top
        val personalPeekAfterSelect = composeRule.onNodeWithTag("wallet_peek_personal").getUnclippedBoundsInRoot().top
        assertTrue(ncngPeekAfterSelect < personalPeekAfterSelect)

        // Swipe left on pager from Esri steps deeper to NCNG without changing Primary or Featured
        composeRule.onNodeWithTag("my_cards_pager").performTouchInput {
            swipeLeft(startX = width * 0.8f, endX = width * 0.1f, durationMillis = 250)
        }
        composeRule.waitForIdle()
        assertEquals("ncng", viewedId)
        assertEquals(0, primaryChangeCount)
        assertEquals(0, featuredChangeCount)
    }

    // -------------------------------------------------------------------------
    // UI-01: Bright-cover contrast detection, WCAG compliance, & adaptive scrim
    // -------------------------------------------------------------------------

    @Test
    fun `ui01 cover analyzer accurately distinguishes bright dark and bright-top covers`() {
        val whitePixels = IntArray(20 * 20) { AndroidColor.WHITE }
        val brightProfile = CoverContrastAnalyzer.computeLuminanceFromArgbPixels(whitePixels, 20, 20)
        assertTrue(brightProfile.isBrightCover)
        assertTrue(brightProfile.topRegionLuminance > 0.9f)

        val darkNavyPixels = IntArray(20 * 20) { AndroidColor.rgb(12, 20, 36) }
        val darkProfile = CoverContrastAnalyzer.computeLuminanceFromArgbPixels(darkNavyPixels, 20, 20)
        assertFalse(darkProfile.isBrightCover)
        assertTrue(darkProfile.topRegionLuminance < 0.05f)

        // Bright top half (like Esri light map header) + dark bottom half must classify as bright
        val splitPixels = IntArray(20 * 20) { idx ->
            val y = idx / 20
            if (y < 10) AndroidColor.rgb(245, 248, 250) else AndroidColor.rgb(10, 15, 25)
        }
        val splitProfile = CoverContrastAnalyzer.computeLuminanceFromArgbPixels(splitPixels, 20, 20)
        assertTrue(splitProfile.isBrightCover)

        // File decoding check with real temporary PNGs
        val brightFile = writeTempSolidPng("bright_cover", AndroidColor.WHITE)
        val darkFile = writeTempSolidPng("dark_cover", AndroidColor.rgb(15, 23, 42))
        val analyzedBright = CoverContrastAnalyzer.analyzeCoverFile(brightFile.absolutePath)
        val analyzedDark = CoverContrastAnalyzer.analyzeCoverFile(darkFile.absolutePath)
        assertNotNull(analyzedBright)
        assertNotNull(analyzedDark)
        assertTrue(analyzedBright!!.isBrightCover)
        assertFalse(analyzedDark!!.isBrightCover)
    }

    @Test
    fun `ui01 all accent presets meet WCAG AA contrast on pure white covers without over-darkening dark covers`() {
        val brightProfile = CoverContrastProfile(
            topRegionLuminance = 0.98f,
            overallLuminance = 0.95f,
            isBrightCover = true
        )
        val darkProfile = CoverContrastProfile(
            topRegionLuminance = 0.05f,
            overallLuminance = 0.06f,
            isBrightCover = false
        )

        val featuredColor = Color(0xFFFBBF24)
        for (preset in AccentPreset.entries) {
            val accent = preset.accentColor(isDark = true)
            for (isExpanded in listOf(true, false)) {
                val brightStyle = CoverContrastAnalyzer.resolveWalletCoverStyle(
                    accent = accent,
                    featuredColor = featuredColor,
                    isExpanded = isExpanded,
                    contrastProfile = brightProfile
                )
                val darkStyle = CoverContrastAnalyzer.resolveWalletCoverStyle(
                    accent = accent,
                    featuredColor = featuredColor,
                    isExpanded = isExpanded,
                    contrastProfile = darkProfile
                )

                // Bright cover activates localized text backdrop; dark cover does NOT
                assertTrue(brightStyle.useLocalizedTextBackdrop)
                assertFalse(darkStyle.useLocalizedTextBackdrop)

                // Dark cover scrim stays strictly lighter than bright cover scrim
                assertTrue(
                    "Dark cover top scrim should be lighter than bright cover scrim for $preset",
                    darkStyle.scrimStops[1].second.alpha < brightStyle.scrimStops[1].second.alpha
                )

                // Verify WCAG AA (>= 4.5:1) for job title over pure white cover + scrim + localized backdrop
                val titleZoneScrim = if (isExpanded) brightStyle.scrimStops[1].second else brightStyle.scrimStops[2].second
                val afterScrim = CoverContrastAnalyzer.compositeOver(titleZoneScrim, Color.White)
                val effectiveTitleBg = CoverContrastAnalyzer.compositeOver(brightStyle.localizedTextBackdropColor, afterScrim)
                val titleContrast = CoverContrastAnalyzer.contrastRatio(brightStyle.titleColor, effectiveTitleBg)
                assertTrue(
                    "Job title contrast ($titleContrast) < 4.5 for $preset (expanded=$isExpanded)",
                    titleContrast >= 4.5
                )

                // Verify WCAG AA (>= 4.5:1) for expanded Primary inline badge over pure white cover
                val effectiveInlineBg = CoverContrastAnalyzer.compositeOver(brightStyle.inlineBadgeBackground, Color.White)
                val inlineContrast = CoverContrastAnalyzer.contrastRatio(brightStyle.inlineBadgeTextColor, effectiveInlineBg)
                assertTrue(
                    "Inline Primary badge contrast ($inlineContrast) < 4.5 for $preset (expanded=$isExpanded)",
                    inlineContrast >= 4.5
                )

                // Verify WCAG AA (>= 4.5:1) for footer Primary and Featured badges over pure white cover
                val effectiveFooterBg = CoverContrastAnalyzer.compositeOver(brightStyle.footerBadgeBackground, Color.White)
                val footerPrimaryContrast = CoverContrastAnalyzer.contrastRatio(brightStyle.footerPrimaryTextColor, effectiveFooterBg)
                val footerFeaturedContrast = CoverContrastAnalyzer.contrastRatio(brightStyle.footerFeaturedTextColor, effectiveFooterBg)
                assertTrue(
                    "Footer Primary badge contrast ($footerPrimaryContrast) < 4.5 for $preset",
                    footerPrimaryContrast >= 4.5
                )
                assertTrue(
                    "Footer Featured badge contrast ($footerFeaturedContrast) < 4.5 for $preset",
                    footerFeaturedContrast >= 4.5
                )
            }
        }
    }

    @Test
    fun `ui01 expanded wallet card applies localized text scrim on bright cover only and preserves single featured badge`() {
        val brightCoverFile = writeTempSolidPng("esri_bright", AndroidColor.rgb(248, 250, 252))
        val darkCoverFile = writeTempSolidPng("night_dark", AndroidColor.rgb(12, 18, 30))

        // Pre-warm cache synchronously so compose initial composition has deterministic luminance
        assertTrue(CoverContrastAnalyzer.analyzeCoverFile(brightCoverFile.absolutePath)!!.isBrightCover)
        assertFalse(CoverContrastAnalyzer.analyzeCoverFile(darkCoverFile.absolutePath)!!.isBrightCover)

        val esriBrightCard = makeCard(
            id = "esri-bright",
            label = "Esri",
            title = "Principal Solutions Engineer",
            org = "Esri",
            accent = AccentPreset.SAPPHIRE,
            coverPath = brightCoverFile.absolutePath
        )
        val darkCoverCard = makeCard(
            id = "dark-cover",
            label = "Studio",
            title = "Creative Director",
            org = "Studio",
            accent = AccentPreset.SAPPHIRE,
            coverPath = darkCoverFile.absolutePath
        )

        var activeCard by mutableStateOf(esriBrightCard)

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                WalletBusinessCard(
                    profile = activeCard,
                    isPrimary = true,
                    isFeatured = true,
                    isDarkTheme = true,
                    isExpanded = true,
                    isSelected = true
                )
            }
        }
        composeRule.waitForIdle()

        // Bright cover: localized text scrim + frosted inline Primary badge + single Featured badge (UI-02)
        composeRule.onNodeWithTag("wallet_localized_text_scrim_${esriBrightCard.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_inline_primary_badge_${esriBrightCard.id}").assertIsDisplayed()
        composeRule.onAllNodesWithText("Featured").assertCountEquals(1)
        composeRule.onAllNodesWithText("Primary").assertCountEquals(2)

        // Switch to dark cover: localized text scrim must NOT appear (avoids over-darkening)
        activeCard = darkCoverCard
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_localized_text_scrim_${darkCoverCard.id}").assertDoesNotExist()
        composeRule.onNodeWithTag("wallet_inline_primary_badge_${darkCoverCard.id}").assertIsDisplayed()
        composeRule.onAllNodesWithText("Featured").assertCountEquals(1)
    }
}
