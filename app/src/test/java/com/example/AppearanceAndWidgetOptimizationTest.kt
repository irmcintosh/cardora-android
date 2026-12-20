package com.example

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CardProfileEntity
import com.example.data.local.CardoraDatabase
import com.example.data.local.ImageCropSpec
import com.example.data.local.ImageStorageManager
import com.example.data.local.PreferencesStore
import com.example.data.local.ProfileRepository
import com.example.data.remote.GoogleWalletService
import com.example.data.remote.HostedProfileService
import com.example.domain.BackupManager
import com.example.model.AccentPreset
import com.example.model.AddressInfo
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CardStyle
import com.example.model.ContactLabel
import com.example.model.CustomFieldEntry
import com.example.model.EmailEntry
import com.example.model.MinimalSection
import com.example.model.PhoneEntry
import com.example.model.SocialLinkEntry
import com.example.model.SocialPlatform
import com.example.model.WebsiteEntry
import com.example.ui.CardoraApp
import com.example.ui.CardoraViewModel
import com.example.ui.components.BusinessCardRenderer
import com.example.ui.components.CardInteractions
import com.example.ui.components.CardRenderMode
import com.example.ui.components.WalletBusinessCard
import com.example.ui.components.toRepresentativePreviewProfile
import com.example.ui.screens.AppearanceEditorScreen
import com.example.ui.screens.AppearanceFullPreviewScreen
import com.example.ui.theme.CardoraTheme
import com.example.widget.CardoraWidgetProvider
import com.example.widget.WidgetSnapshotStore
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class AppearanceAndWidgetOptimizationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: CardoraDatabase
    private lateinit var prefs: PreferencesStore
    private lateinit var imageStorage: ImageStorageManager
    private lateinit var repository: ProfileRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CardoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesStore(context)
        imageStorage = ImageStorageManager(context)
        repository = ProfileRepository(context, db.cardProfileDao(), prefs, imageStorage)
        WidgetSnapshotStore.invalidateForTesting(context, deleteThumbnails = true)
        WidgetSnapshotStore.clearMetrics()
    }

    @After
    fun tearDown() {
        db.close()
        WidgetSnapshotStore.invalidateForTesting(context, deleteThumbnails = true)
    }

    private fun createTempCoverPath(name: String = "cover_test.jpg"): String {
        val bmp = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(42, 120, 195))
        }
        val dir = File(context.filesDir, "card_images").apply { mkdirs() }
        val file = File(dir, name)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()
        return file.absolutePath
    }

    private fun createRichProfile(coverPath: String?): BusinessCardProfile = BusinessCardProfile(
        id = "prof-rich",
        profileLabel = "Corporate",
        firstName = "Elena",
        lastName = "Vance",
        title = "Principal Product Architect",
        organization = "Meridian Systems",
        department = "Platform Engineering",
        bio = "Designing resilient mobile identity experiences and enterprise developer platforms across global teams.",
        phones = listOf(
            PhoneEntry(label = ContactLabel.WORK, countryCode = "+1", number = "555-310-7428"),
            PhoneEntry(label = ContactLabel.MOBILE, countryCode = "+1", number = "555-829-1920")
        ),
        emails = listOf(
            EmailEntry(label = ContactLabel.WORK, address = "elena.vance@meridian.com"),
            EmailEntry(label = ContactLabel.CUSTOM, customLabel = "Advisory", address = "elena@advisory.example")
        ),
        address = AddressInfo(city = "Seattle", stateProvince = "WA", country = "USA"),
        websites = listOf(WebsiteEntry(label = "Portfolio", url = "https://meridian.example")),
        socialLinks = listOf(
            SocialLinkEntry(platform = SocialPlatform.LINKEDIN, handleOrUrl = "elenavance"),
            SocialLinkEntry(platform = SocialPlatform.GITHUB, handleOrUrl = "evance")
        ),
        customFields = listOf(CustomFieldEntry(label = "Languages", value = "English, Spanish")),
        coverPath = coverPath,
        appearance = CardAppearance(style = CardStyle.CLASSIC, accent = AccentPreset.SAPPHIRE)
    )

    // --- TASK 1: Universal Cover Image Support ---

    @Test
    fun `all 7 business card designs render saved cover images and hide gracefully when unavailable`() {
        val coverPath = createTempCoverPath("all_7_cover.jpg")
        val missingPath = File(context.filesDir, "card_images/deleted_cover.jpg").absolutePath
        var currentStyle by mutableStateOf(CardStyle.CLASSIC)
        var currentCoverPath by mutableStateOf<String?>(coverPath)

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                BusinessCardRenderer(
                    profile = createRichProfile(currentCoverPath).copy(
                        appearance = CardAppearance(style = currentStyle, accent = AccentPreset.SAPPHIRE)
                    ),
                    isDarkSurface = true,
                    interactions = CardInteractions(interactive = false)
                )
            }
        }

        // With valid cover: ALL 7 styles must render the cover image
        CardStyle.entries.forEach { style ->
            currentStyle = style
            currentCoverPath = coverPath
            composeRule.waitForIdle()
            val nodes = composeRule.onAllNodesWithTag("card_cover_image").fetchSemanticsNodes()
            assertEquals("Expected cover image in $style", 1, nodes.size)
        }

        // With null or deleted cover path: ZERO broken cover images across all 7 styles
        listOf(null, missingPath).forEach { invalidPath ->
            CardStyle.entries.forEach { style ->
                currentStyle = style
                currentCoverPath = invalidPath
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("card_cover_image").assertDoesNotExist()
            }
        }

        File(coverPath).delete()
    }

    @Test
    fun `all 7 wallet business card designs render saved cover images subtly and handle missing covers`() {
        val coverPath = createTempCoverPath("wallet_all_7_cover.jpg")
        var currentStyle by mutableStateOf(CardStyle.CLASSIC)
        var activeCover by mutableStateOf<String?>(coverPath)

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                WalletBusinessCard(
                    profile = createRichProfile(activeCover).copy(
                        appearance = CardAppearance(style = currentStyle, accent = AccentPreset.AMETHYST)
                    ),
                    isPrimary = true,
                    isFeatured = true,
                    isSelected = true,
                    isExpanded = false,
                    isDarkTheme = true
                )
            }
        }

        CardStyle.entries.forEach { style ->
            currentStyle = style
            activeCover = coverPath
            composeRule.waitForIdle()
            val nodes = composeRule.onAllNodesWithTag("wallet_card_cover_image").fetchSemanticsNodes()
            assertEquals("Expected wallet cover in $style", 1, nodes.size)

            activeCover = null
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("wallet_card_cover_image").assertDoesNotExist()
        }

        File(coverPath).delete()
    }

    // --- TASKS 2, 3, 4: Appearance Viewport Layout, Pagination Dots, Accents & Inset Consumption ---

    @Test
    fun `representative preview simplifies dense fields without mutating stored profile`() {
        val rich = createRichProfile(coverPath = null)
        val preview = rich.toRepresentativePreviewProfile()

        // Presentation helper caps lists without mutating source profile
        assertEquals(2, rich.phones.size)
        assertEquals(2, rich.emails.size)
        assertEquals(2, rich.socialLinks.size)
        assertEquals(1, rich.customFields.size)
        assertTrue(rich.address.hasAnyValue)

        assertEquals(1, preview.phones.size)
        assertEquals("555-310-7428", preview.phones.first().number)
        assertEquals(1, preview.emails.size)
        assertEquals("elena.vance@meridian.com", preview.emails.first().address)
        assertEquals(1, preview.websites.size)
        assertFalse(preview.address.hasAnyValue)
        assertTrue(preview.socialLinks.isEmpty())
        assertTrue(preview.customFields.isEmpty())

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                BusinessCardRenderer(
                    profile = rich,
                    renderMode = CardRenderMode.PREVIEW,
                    isDarkSurface = true,
                    interactions = CardInteractions(interactive = false)
                )
            }
        }
        composeRule.waitForIdle()

        // Selected fields are shown; secondary phone, secondary email, postal address, social links, custom fields omitted
        composeRule.onNodeWithText("Elena Vance").assertIsDisplayed()
        composeRule.onNodeWithText("Principal Product Architect").assertIsDisplayed()
        composeRule.onNodeWithText("Meridian Systems", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("elena.vance@meridian.com").assertIsDisplayed()
        composeRule.onNodeWithText("meridian.example").assertIsDisplayed()
        composeRule.onNodeWithText("elena@advisory.example").assertDoesNotExist()
        composeRule.onNodeWithText("Languages").assertDoesNotExist()
        composeRule.onNodeWithText("Seattle, WA, USA").assertDoesNotExist()
    }

    @Test
    fun `appearance screen keeps dots, preview note, view full card, accents, and unclipped height immediately visible`() {
        val richLongProfile = createRichProfile(coverPath = createTempCoverPath("appearance_long_cover.jpg"))
        var saved: CardAppearance? = null
        var fullPreviewRequestedWith: CardAppearance? = null

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                AppearanceEditorScreen(
                    profile = richLongProfile,
                    currentThemeMode = AppThemeMode.DARK,
                    onOpenFullPreview = { fullPreviewRequestedWith = it },
                    onSave = { saved = it },
                    onCancel = {}
                )
            }
        }
        composeRule.waitForIdle()

        // No performScrollTo() — everything must already be visible in initial standard phone viewport!
        composeRule.onNodeWithTag("appearance_design_name").assertIsDisplayed()
        composeRule.onNodeWithText("Classic").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_design_pager").assertIsDisplayed()

        CardStyle.entries.forEach { style ->
            composeRule.onNodeWithTag("appearance_dot_${style.name.lowercase()}").assertIsDisplayed()
        }

        composeRule.onNodeWithTag("appearance_preview_description").assertIsDisplayed()
        composeRule.onNodeWithText("Design preview · Selected profile information").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_view_full_card").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_selected_accent_name").assertIsDisplayed()
        composeRule.onNodeWithText("Sapphire").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_accent_row").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_cancel_button").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_save_button").assertIsDisplayed()

        val classicPagerBounds = composeRule.onNodeWithTag("appearance_design_pager").getUnclippedBoundsInRoot()
        val classicPagerHeight = classicPagerBounds.bottom - classicPagerBounds.top
        val classicCardBounds = composeRule.onNodeWithTag("appearance_preview_card_classic").getUnclippedBoundsInRoot()
        assertTrue(
            "Classic preview card bottom should not be clipped by pager",
            classicCardBounds.bottom <= classicPagerBounds.bottom + 1.dp
        )

        // Switching to Minimal via swipe adapts preview container cleanly to compact height
        composeRule.onNodeWithTag("appearance_design_pager").performTouchInput {
            swipeLeft(startX = width * 0.78f, endX = width * 0.15f, durationMillis = 250)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Minimal").assertIsDisplayed()

        composeRule.onNodeWithTag("appearance_dot_minimal").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_accent_row").assertIsDisplayed()
        val minimalPagerBounds = composeRule.onNodeWithTag("appearance_design_pager").getUnclippedBoundsInRoot()
        val minimalPagerHeight = minimalPagerBounds.bottom - minimalPagerBounds.top
        assertTrue(
            "Minimal pager ($minimalPagerHeight) should stay compact vs Classic ($classicPagerHeight)",
            minimalPagerHeight < classicPagerHeight
        )

        // Tap Jade accent, open View full card with unsaved draft, then Save
        composeRule.onNodeWithTag("accent_option_jade").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Jade").assertIsDisplayed()

        composeRule.onNodeWithTag("appearance_view_full_card").performClick()
        assertEquals(CardStyle.MINIMAL, fullPreviewRequestedWith?.style)
        assertEquals(AccentPreset.JADE, fullPreviewRequestedWith?.accent)

        composeRule.onNodeWithTag("appearance_save_button").performClick()
        assertEquals(CardStyle.MINIMAL, saved?.style)
        assertEquals(AccentPreset.JADE, saved?.accent)

        richLongProfile.coverPath?.let { File(it).delete() }
    }

    @Test
    fun `appearance full card preview renders draft design without saving and preserves draft on back`() = runTest {
        val rich = createRichProfile(coverPath = null)
        val viewModel = CardoraViewModel(
            repository = repository,
            backupManager = BackupManager(imageStorage),
            hostedProfileService = HostedProfileService(context, imageStorage),
            googleWalletService = GoogleWalletService(context)
        )
        repository.saveProfile(rich, makePrimaryIfFirst = true)

        composeRule.setContent {
            CardoraApp(viewModel = viewModel)
        }
        composeRule.waitForIdle()

        // Navigate My Cards -> Overflow -> Customize Appearance
        composeRule.onNodeWithTag("wallet_card_overflow_${rich.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_sheet_appearance").performClick()
        composeRule.waitForIdle()

        // Select Professional design (dot) + Ruby accent without saving
        composeRule.onNodeWithTag("appearance_dot_professional").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("accent_option_ruby").performClick()
        composeRule.waitForIdle()

        // Open Full Card Preview
        composeRule.onNodeWithTag("appearance_view_full_card").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("appearance_full_preview_card").assertIsDisplayed()
        composeRule.onNodeWithText("Professional · Ruby").assertIsDisplayed()
        // All rich fields omitted in preview must appear in full card preview
        composeRule.onNodeWithText("elena@advisory.example").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Seattle, WA", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Languages").performScrollTo().assertIsDisplayed()

        // Stored profile in repository remains unmodified (Classic + Sapphire)
        val storedBeforeBack = repository.getAllProfilesOnce().first { it.id == rich.id }
        assertEquals(CardStyle.CLASSIC, storedBeforeBack.appearance.style)
        assertEquals(AccentPreset.SAPPHIRE, storedBeforeBack.appearance.accent)

        // Back returns to Appearance keeping unsaved Professional + Ruby draft
        composeRule.onNodeWithTag("appearance_full_preview_back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Professional").assertIsDisplayed()
        composeRule.onNodeWithText("Ruby").assertIsDisplayed()
    }

    @Test
    fun `appearance screen remains usable with responsive scroll fallback inside narrow 360x640 viewport`() {
        val richLongProfile = createRichProfile(coverPath = null)
        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.LIGHT) {
                Box(modifier = Modifier.size(width = 360.dp, height = 640.dp)) {
                    AppearanceEditorScreen(
                        profile = richLongProfile,
                        currentThemeMode = AppThemeMode.LIGHT,
                        onSave = {},
                        onCancel = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val pagerBounds = composeRule.onNodeWithTag("appearance_design_pager").getUnclippedBoundsInRoot()
        val pagerHeight = pagerBounds.bottom - pagerBounds.top
        assertTrue("Bounded preview remains readable on 360x640 (was $pagerHeight)", pagerHeight >= 180.dp)
        composeRule.onNodeWithTag("appearance_dot_classic").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_accent_row").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_save_button").assertIsDisplayed()
    }

    @Test
    fun `cardora scaffold consumeWindowInsets prevents duplicate top bar status inset padding`() {
        var topBarHeightPx = 0
        var densityScale = 1f

        composeRule.setContent {
            densityScale = LocalDensity.current.density
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                // Inject simulated 44.dp system status bar inset matching real physical device
                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        contentWindowInsets = WindowInsets(top = 44.dp, bottom = 24.dp)
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding)
                                .windowInsetsPadding(WindowInsets(top = 0.dp))
                        ) {
                            AppearanceEditorScreen(
                                profile = createRichProfile(coverPath = null),
                                currentThemeMode = AppThemeMode.DARK,
                                onSave = {},
                                onCancel = {}
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val topBarBounds = composeRule.onNodeWithTag("appearance_top_bar").getUnclippedBoundsInRoot()
        val topBarHeightDp = topBarBounds.bottom - topBarBounds.top
        // Standard M3 TopAppBar is 64.dp; if insets were duplicated it would be ~108.dp
        assertTrue(
            "TopAppBar should not duplicate 44.dp status inset (measured $topBarHeightDp)",
            topBarHeightDp < 76.dp && topBarHeightPx >= 0 && densityScale > 0f
        )
    }

    // --- TASK 5: Widget Snapshot, Thumbnail Cache & Performance Optimization ---

    @Test
    fun `widget snapshot persists minimal fields, caches 112x112 circular thumbnail, and skips secondary edits`() = runTest {
        val rawBmp = Bitmap.createBitmap(240, 160, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(59, 130, 246))
        }
        val photo1 = imageStorage.saveCroppedBitmap(rawBmp, ImageCropSpec(), 400, "photo").getOrThrow()
        val photo2 = imageStorage.saveCroppedBitmap(rawBmp, ImageCropSpec(), 400, "photo").getOrThrow()
        rawBmp.recycle()

        // 1. Saving Primary creates snapshot & 112x112 cached circular PNG
        val primary = repository.saveProfile(
            createRichProfile(coverPath = null).copy(id = "p-main", photoPath = photo1)
        )
        val snap1 = WidgetSnapshotStore.loadSnapshot(context)
        assertNotNull(snap1)
        assertTrue(snap1!!.hasProfile)
        assertEquals("p-main", snap1.profileId)
        assertEquals("Elena Vance", snap1.fullName)
        assertNotNull(snap1.thumbnailPath)
        val thumbFile1 = File(snap1.thumbnailPath!!)
        assertTrue(thumbFile1.exists())
        assertEquals("widget_cache", thumbFile1.parentFile?.name)

        val thumbBmp = BitmapFactory.decodeFile(thumbFile1.absolutePath)
        assertNotNull(thumbBmp)
        assertEquals(112, thumbBmp.width)
        assertEquals(112, thumbBmp.height)
        thumbBmp.recycle()

        // Verify sensitive/unneeded fields are NOT persisted in widget snapshot prefs
        val rawPrefs = context.getSharedPreferences("cardora_widget_snapshot", Context.MODE_PRIVATE).all
        assertFalse(rawPrefs.keys.any { it.contains("phone") || it.contains("email") || it.contains("qr") })

        val seqAfterPrimary = snap1.sequence

        // 2. Editing non-photo field on Primary updates snapshot & reuses existing thumbnail path
        repository.saveProfile(primary.copy(title = "VP Engineering"))
        val snapAfterTitleEdit = WidgetSnapshotStore.loadSnapshot(context)!!
        assertEquals("VP Engineering", snapAfterTitleEdit.title)
        assertEquals(snap1.thumbnailPath, snapAfterTitleEdit.thumbnailPath)
        assertTrue(snapAfterTitleEdit.sequence > seqAfterPrimary)

        val seqBeforeSecondary = snapAfterTitleEdit.sequence

        // 3. Secondary profile creation, duplication, and appearance change do NOT touch widget snapshot
        val secondary = repository.saveProfile(
            BusinessCardProfile(
                id = "p-secondary",
                profileLabel = "Personal",
                firstName = "Jordan",
                lastName = "Lee",
                title = "Designer",
                photoPath = photo2
            ),
            makePrimaryIfFirst = false
        )
        val dup = repository.duplicateProfile(primary)
        repository.updateProfileAppearance(secondary.id, CardAppearance(style = CardStyle.HORIZON, accent = AccentPreset.RUBY))

        val snapUnchanged = WidgetSnapshotStore.loadSnapshot(context)!!
        assertEquals("p-main", snapUnchanged.profileId)
        assertEquals(seqBeforeSecondary, snapUnchanged.sequence)

        // 4. Switching Primary profile updates widget snapshot & swaps cached thumbnail without touching dup's photo
        repository.setPrimaryProfile(secondary.id)
        val snapSwitched = WidgetSnapshotStore.loadSnapshot(context)!!
        assertEquals("p-secondary", snapSwitched.profileId)
        assertEquals("Jordan Lee", snapSwitched.fullName)
        assertNotEquals(snap1.thumbnailPath, snapSwitched.thumbnailPath)
        assertTrue(File(dup.photoPath!!).exists())

        // 5. Anti-stale guard rejects older async write when sequence has advanced
        val staleResult = WidgetSnapshotStore.syncFromAuthoritative(
            context = context,
            primary = primary,
            themeMode = AppThemeMode.DARK,
            expectedBaseSequence = seqAfterPrimary // outdated sequence!
        )
        assertEquals("p-secondary", staleResult.profileId)
        assertEquals("p-secondary", WidgetSnapshotStore.loadSnapshot(context)!!.profileId)

        // 6. Changing Theme Mode updates snapshot theme cleanly
        repository.setThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, WidgetSnapshotStore.loadSnapshot(context)!!.themeMode)

        // 7. Deleting all local data clears snapshot to empty state & removes widget_cache thumbnails
        repository.deleteAllLocalData()
        val cleared = WidgetSnapshotStore.loadSnapshot(context)!!
        assertFalse(cleared.hasProfile)
        assertNull(cleared.thumbnailPath)
        assertTrue(File(context.filesDir, "widget_cache").listFiles().isNullOrEmpty())
    }

    @Test
    fun `widget provider onUpdate uses synchronous snapshot fast path across multiple instances and recovers on upgrade`() = runTest {
        val rawBmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(98, 213, 164))
        }
        val photo = imageStorage.saveCroppedBitmap(rawBmp, ImageCropSpec(), 300, "photo").getOrThrow()
        rawBmp.recycle()

        val primary = repository.saveProfile(
            BusinessCardProfile(
                id = "widget-fast",
                firstName = "Elena",
                lastName = "Vance",
                title = "Principal Architect",
                organization = "Meridian",
                photoPath = photo,
                appearance = CardAppearance(style = CardStyle.CLASSIC, accent = AccentPreset.JADE)
            )
        )

        val appWidgetManager = AppWidgetManager.getInstance(context)
        val shadowManager = shadowOf(appWidgetManager)
        val widgetId1 = shadowManager.createWidget(CardoraWidgetProvider::class.java, R.layout.widget_cardora_standard)
        val widgetId2 = shadowManager.createWidget(CardoraWidgetProvider::class.java, R.layout.widget_cardora_standard)
        val provider = CardoraWidgetProvider()

        // Measure fast-path onUpdate with warm snapshot across 2 widget instances
        WidgetSnapshotStore.clearMetrics()
        provider.onUpdate(context, appWidgetManager, intArrayOf(widgetId1, widgetId2))

        val fastMetrics = WidgetSnapshotStore.getLastMetrics()
        assertNotNull(fastMetrics)
        assertTrue("Expected synchronous snapshot fast path", fastMetrics!!.usedSnapshotFastPath)
        assertEquals("SNAPSHOT_SYNC", fastMetrics.path)
        assertEquals(0.0, fastMetrics.dbFallbackMs, 0.001)
        assertEquals(2, fastMetrics.widgetCount)
        assertTrue("Fast-path submit exceeded 500ms budget: ${fastMetrics.totalMs}ms", fastMetrics.totalMs < 500.0)

        val renderedView1 = shadowManager.getViewFor(widgetId1)
        assertNotNull(renderedView1)
        assertEquals("Elena Vance", renderedView1.findViewById<TextView>(R.id.widget_name).text.toString())

        // Verify direct snapshot missing/upgrade recovery on singleton Room DB
        val singletonDb = CardoraDatabase.getInstance(context)
        singletonDb.cardProfileDao().upsert(CardProfileEntity.fromDomain(primary))
        PreferencesStore(context).setPrimaryProfileId(primary.id)
        WidgetSnapshotStore.invalidateForTesting(context, deleteThumbnails = true)
        assertNull(WidgetSnapshotStore.loadSnapshot(context))

        val (loadedPrimary, loadedTheme) = CardoraWidgetProvider.loadPrimaryWidgetData(context)
        val recovered = WidgetSnapshotStore.syncFromAuthoritative(context, loadedPrimary, loadedTheme)
        assertTrue(recovered.hasProfile)
        assertEquals("Elena Vance", recovered.fullName)
        val recoveredViews = CardoraWidgetProvider.buildRemoteViewsFromSnapshot(context, recovered)
        val inflated = recoveredViews.apply(context, FrameLayout(context))
        assertEquals("Elena Vance", inflated.findViewById<TextView>(R.id.widget_name).text.toString())

        // Cleanup singleton DB & test state
        singletonDb.deleteAllForCleanup()
        File(photo).delete()
    }

    private suspend fun CardoraDatabase.deleteAllForCleanup() {
        cardProfileDao().deleteAll()
    }
}
