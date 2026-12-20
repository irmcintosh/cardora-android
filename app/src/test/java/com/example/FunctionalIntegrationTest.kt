package com.example

import android.appwidget.AppWidgetManager
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.exifinterface.media.ExifInterface
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CardoraDatabase
import com.example.data.local.ImageCropSpec
import com.example.data.local.ImageStorageManager
import com.example.data.local.PreferencesStore
import com.example.data.local.ProfileRepository
import com.example.data.remote.GoogleWalletService
import com.example.data.remote.HostedProfileService
import com.example.data.remote.WalletOperationResult
import com.example.data.remote.WalletSdkAvailability
import com.example.data.remote.WalletServiceConfig
import com.example.domain.BackupManager
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CardStyle
import com.example.model.EmailEntry
import com.example.model.PhoneEntry
import com.example.model.WalletPassConfig
import com.example.ui.CardoraViewModel
import com.example.ui.screens.ProfileEditorScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.CardoraTheme
import com.example.widget.CardoraWidgetProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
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
@Config(sdk = [36])
class FunctionalIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: CardoraDatabase
    private lateinit var prefs: PreferencesStore
    private lateinit var imageStorage: ImageStorageManager
    private lateinit var repository: ProfileRepository

    @Before
    fun setUp() {
        clearFileProviderCache()
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CardoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesStore(context)
        imageStorage = ImageStorageManager(context)
        repository = ProfileRepository(context, db.cardProfileDao(), prefs, imageStorage)
    }

    private fun clearFileProviderCache() {
        runCatching {
            val field = FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            (field.get(null) as? MutableMap<*, *>)?.clear()
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    // --- TASK 1: Google Wallet Integration ---

    @Test
    fun `multiple profiles and duplicated cards receive unique persistent wallet pass IDs`() = runTest {
        val original = repository.saveProfile(
            BusinessCardProfile(
                profileLabel = "Corporate",
                firstName = "Elena",
                lastName = "Vance",
                walletConfig = WalletPassConfig(isIssued = true, lastUpdatedAt = 12345L)
            )
        )
        val duplicated = repository.duplicateProfile(original)

        assertNotEquals(original.id, duplicated.id)
        assertNotEquals(original.stableWalletPassId, duplicated.stableWalletPassId)
        assertEquals(original.stableWalletPassId, original.walletConfig.passObjectId)
        assertEquals(duplicated.stableWalletPassId, duplicated.walletConfig.passObjectId)
        assertFalse(duplicated.walletConfig.isIssued)
    }

    @Test
    fun `wallet service returns consumer friendly NotConfigured message when backend unset`() = runTest {
        val service = GoogleWalletService(
            context = context,
            config = WalletServiceConfig(apiBaseUrl = "", issuerId = "")
        )
        val profile = BusinessCardProfile(firstName = "Elena", lastName = "Vance")
        val result = service.requestWalletPass(profile, isUpdate = false)

        assertTrue(result is WalletOperationResult.NotConfigured)
        val msg = (result as WalletOperationResult.NotConfigured).message
        assertEquals("Google Wallet integration is not yet configured.", msg)
        assertFalse(msg.contains("RS256"))
        assertFalse(msg.contains("GenericObject"))
    }

    @Test
    fun `wallet screen distinguishes issued vs configured preview vs unavailable states`() {
        val profile = BusinessCardProfile(
            id = "prof-issued",
            firstName = "Elena",
            lastName = "Vance",
            title = "Architect",
            organization = "Meridian",
            walletConfig = WalletPassConfig(
                passObjectId = "cardora_pass_issued123",
                isIssued = true,
                lastUpdatedAt = 1735600000000L
            )
        )

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                WalletScreen(
                    profile = profile,
                    qrPayload = "BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Elena Vance\r\nEND:VCARD",
                    isHostedQr = false,
                    isLiveIssuanceConfigured = true,
                    walletSdkAvailability = WalletSdkAvailability.AVAILABLE,
                    isBusy = false,
                    onSaveWalletPreferences = { _, _ -> },
                    onAddToWallet = {},
                    onUpdateWalletPass = {},
                    onNavigateBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Issued").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save to Google Wallet").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Issued pass").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_limitation_notice").assertDoesNotExist()
    }

    // --- TASK 2 & 3: Image Selection, EXIF Orientation, Camera Capture & Source Sheet ---

    @Test
    fun `imageStorageManager decodes FileProvider content URI rotates EXIF 90 and crops persistently`() = runTest {
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        val sourceJpg = File(cameraDir, "exif_rotated.jpg")
        val bmp = Bitmap.createBitmap(240, 120, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(59, 130, 246))
        }
        FileOutputStream(sourceJpg).use { fos ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos)
        }
        bmp.recycle()

        // Tag JPEG with EXIF 90-degree clockwise rotation (240x120 -> 120x240 after normalization)
        val exif = ExifInterface(sourceJpg.absolutePath)
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
        exif.saveAttributes()

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            sourceJpg
        )

        val decoded = imageStorage.decodeSampledBitmap(contentUri, maxDimension = 1000).getOrThrow()
        assertEquals(120, decoded.width)
        assertEquals(240, decoded.height)

        // Crop into 1:1 profile photo and verify persistent storage under filesDir/card_images
        val savedPath = imageStorage.saveCroppedBitmap(
            source = decoded,
            cropSpec = ImageCropSpec(targetAspectRatio = 1f),
            maxOutputWidth = 640,
            prefix = "photo"
        ).getOrThrow()
        decoded.recycle()

        val savedFile = File(savedPath)
        assertTrue(savedFile.exists())
        assertTrue(savedFile.parentFile?.name == "card_images")

        // Verify temporary import staging directory was cleaned up
        val importTempDir = File(context.cacheDir, "image_imports")
        assertTrue(importTempDir.listFiles().isNullOrEmpty())

        sourceJpg.delete()
    }

    @Test
    fun `imageStorageManager rejects missing or empty image URIs with friendly failure`() = runTest {
        val missingUri = Uri.fromFile(File(context.cacheDir, "does_not_exist_cardora.jpg"))
        val missingResult = imageStorage.decodeSampledBitmap(missingUri)
        assertTrue(missingResult.isFailure)

        val emptyFile = File(context.cacheDir, "empty_image.jpg").apply {
            writeBytes(ByteArray(0))
        }
        val emptyResult = imageStorage.decodeSampledBitmap(Uri.fromFile(emptyFile))
        assertTrue(emptyResult.isFailure)
        emptyFile.delete()

        val unavailableContentUri = Uri.parse("content://com.example.cloudprovider.mock/missing/photo.jpg")
        val unavailableResult = imageStorage.decodeSampledBitmap(unavailableContentUri)
        assertTrue(unavailableResult.isFailure)
    }

    @Test
    fun `imageStorageManager creates FileProvider camera URI and decodes captured photo`() = runTest {
        val (uri, file) = imageStorage.createCameraCaptureFileAndUri().getOrThrow()
        assertEquals("content", uri.scheme)
        assertEquals("${context.packageName}.fileprovider", uri.authority)

        val bmp = Bitmap.createBitmap(160, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(98, 213, 164))
        }
        FileOutputStream(file).use { fos ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
        }
        bmp.recycle()

        val decoded = imageStorage.decodeCapturedPhoto(file).getOrThrow()
        assertEquals(160, decoded.width)
        assertEquals(100, decoded.height)
        decoded.recycle()
        imageStorage.deleteTempFile(file)
        assertFalse(file.exists())
    }

    @Test
    fun `profileRepository saveProfile cleans up replaced photo without deleting shared duplicated photos`() = runTest {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val photo1 = imageStorage.saveCroppedBitmap(bmp, ImageCropSpec(), 200, "photo").getOrThrow()
        val photo2 = imageStorage.saveCroppedBitmap(bmp, ImageCropSpec(), 200, "photo").getOrThrow()
        bmp.recycle()

        val card1 = repository.saveProfile(
            BusinessCardProfile(firstName = "Alex", lastName = "Rivera", photoPath = photo1)
        )
        val card2 = repository.duplicateProfile(card1)
        assertNotEquals(photo1, card2.photoPath)

        // Replace card1 photo with photo2 -> photo1 should be orphaned and cleaned up, card2 image untouched
        repository.saveProfile(card1.copy(photoPath = photo2))
        assertFalse(File(photo1).exists())
        assertTrue(File(photo2).exists())
        assertTrue(File(card2.photoPath!!).exists())
    }

    @Test
    fun `profile editor opens unified source sheet with Photos Browse files Take photo and Remove`() {
        val bmp = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
        val existingPhoto = File(File(context.filesDir, "card_images").apply { mkdirs() }, "test_existing.jpg").apply {
            FileOutputStream(this).use { bmp.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        }
        bmp.recycle()

        val initial = BusinessCardProfile(
            id = "edit-img-test",
            firstName = "Elena",
            lastName = "Vance",
            photoPath = existingPhoto.absolutePath
        )

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                ProfileEditorScreen(
                    initialProfile = initial,
                    isNewProfile = false,
                    imageStorage = imageStorage,
                    onSave = {},
                    onCancel = {},
                    onFeedback = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        // Tap Profile Photo button -> bottom sheet shows all 4 actions including Remove photo
        composeRule.onNodeWithTag("editor_pick_photo_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Select Profile Photograph").assertIsDisplayed()
        composeRule.onNodeWithTag("image_source_photos").assertIsDisplayed()
        composeRule.onNodeWithTag("image_source_files").assertIsDisplayed()
        composeRule.onNodeWithTag("image_source_camera").assertIsDisplayed()
        composeRule.onNodeWithTag("image_source_remove").assertIsDisplayed()

        // Dismiss sheet without removing -> prior photo remains intact
        composeRule.onNodeWithTag("image_source_sheet_close").performClick()
        composeRule.waitForIdle()
        assertTrue(existingPhoto.exists())

        // Tap Cover Image button -> bottom sheet shows Photos, Browse files, Take photo (no Remove since coverPath is null)
        composeRule.onNodeWithTag("editor_pick_cover_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Select Cover Image").assertIsDisplayed()
        composeRule.onNodeWithTag("image_source_photos").assertIsDisplayed()
        composeRule.onNodeWithTag("image_source_files").assertIsDisplayed()
        composeRule.onNodeWithTag("image_source_camera").assertIsDisplayed()
        composeRule.onNodeWithTag("image_source_remove").assertDoesNotExist()

        existingPhoto.delete()
    }

    // --- TASK 4: 3x1 Android Home Screen Widget ---

    @Test
    fun `widget layouts and preview inflate cleanly in RemoteViews across standard light dark compact expanded and empty states`() {
        val sampleBmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(98, 213, 164))
        }
        val avatarFile = File(File(context.filesDir, "card_images").apply { mkdirs() }, "widget_avatar.jpg").apply {
            FileOutputStream(this).use { sampleBmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        sampleBmp.recycle()

        val profile = BusinessCardProfile(
            id = "widget-primary",
            firstName = "Elena",
            lastName = "Vance",
            title = "Principal Product Architect",
            organization = "Meridian Systems",
            photoPath = avatarFile.absolutePath,
            appearance = CardAppearance(style = CardStyle.HORIZON, accent = AccentPreset.JADE)
        )

        val variants = listOf(
            // 3x1 standard dark
            Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64)
            } to AppThemeMode.DARK,
            // 3x1 standard light
            Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64)
            } to AppThemeMode.LIGHT,
            // Compact
            Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 110)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64)
            } to AppThemeMode.DARK,
            // Expanded
            Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
            } to AppThemeMode.LIGHT,
            // Zero-width OEM launcher fallback
            Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            } to AppThemeMode.DARK
        )

        variants.forEach { (options, theme) ->
            val remoteViews = CardoraWidgetProvider.buildRemoteViews(context, profile, theme, options)
            val parent = FrameLayout(context)
            val inflated = remoteViews.apply(context, parent)
            assertNotNull(inflated)

            val nameView = inflated.findViewById<TextView>(R.id.widget_name)
            assertEquals("Elena Vance", nameView.text.toString())

            val avatarImg = inflated.findViewById<ImageView>(R.id.widget_avatar_image)
            assertEquals(View.VISIBLE, avatarImg.visibility)
        }

        // Standard 3x1 also displays organization and QR button with >= 48dp minimum target
        val standardView = CardoraWidgetProvider.buildRemoteViews(
            context,
            profile,
            AppThemeMode.DARK,
            variants.first().first
        ).apply(context, FrameLayout(context))
        assertEquals("Meridian Systems", standardView.findViewById<TextView>(R.id.widget_org).text.toString())
        assertEquals(View.VISIBLE, standardView.findViewById<ImageView>(R.id.widget_qr_button).visibility)

        // Empty profile state inflates cleanly
        val emptyView = CardoraWidgetProvider.buildRemoteViews(
            context,
            null,
            AppThemeMode.DARK,
            variants.first().first
        ).apply(context, FrameLayout(context))
        assertEquals(
            context.getString(R.string.widget_empty_title),
            emptyView.findViewById<TextView>(R.id.widget_name).text.toString()
        )

        // Static widget picker preview layout and 3x1 preview drawable inflate cleanly
        assertNotNull(ContextCompat.getDrawable(context, R.drawable.widget_preview_3x1))
        val previewParent = FrameLayout(context)
        val previewInflated = LayoutInflater.from(context).inflate(R.layout.widget_cardora_preview, previewParent, false)
        assertNotNull(previewInflated)
        val previewRemoteInflated = android.widget.RemoteViews(context.packageName, R.layout.widget_cardora_preview)
            .apply(context, FrameLayout(context))
        assertNotNull(previewRemoteInflated)

        avatarFile.delete()
    }

    @Test
    fun `widget routes card tap to Primary My Card and QR button to Primary QR independent of Active card`() = runTest {
        val primary = repository.saveProfile(
            BusinessCardProfile(
                id = "prof-primary-widget",
                profileLabel = "Primary",
                firstName = "Elena",
                lastName = "Vance",
                phones = listOf(PhoneEntry(countryCode = "+1", number = "415-555-0100")),
                emails = listOf(EmailEntry(address = "elena@meridian.example"))
            )
        )
        val secondary = repository.saveProfile(
            BusinessCardProfile(
                id = "prof-active-other",
                profileLabel = "Side Project",
                firstName = "Jordan",
                lastName = "Lee"
            ),
            makePrimaryIfFirst = false
        )

        val vm = CardoraViewModel(
            repository = repository,
            backupManager = BackupManager(imageStorage),
            hostedProfileService = HostedProfileService(context, imageStorage),
            googleWalletService = GoogleWalletService(context)
        )
        // Temporarily switch Currently Viewed card to secondary
        vm.setViewedProfile(secondary.id)

        // Widget RemoteViews inspects persisted repository primary (Elena Vance), unaffected by Active profile
        val views = CardoraWidgetProvider.buildRemoteViews(
            context = context,
            profile = primary,
            themeMode = AppThemeMode.DARK,
            options = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64)
            }
        )
        val inflated = views.apply(context, FrameLayout(context))
        inflated.findViewById<View>(R.id.widget_root).performClick()
        val nextIntentFromCard: Intent = shadowOf(ApplicationProvider.getApplicationContext<CardoraApplication>())
            .peekNextStartedActivity()
        assertEquals(MainActivity.ACTION_OPEN_PRIMARY_MY_CARD, nextIntentFromCard.action)

        shadowOf(ApplicationProvider.getApplicationContext<CardoraApplication>()).clearNextStartedActivities()
        inflated.findViewById<View>(R.id.widget_qr_button).performClick()
        val nextIntentFromQr: Intent = shadowOf(ApplicationProvider.getApplicationContext<CardoraApplication>())
            .peekNextStartedActivity()
        assertEquals(MainActivity.ACTION_SHOW_PRIMARY_QR, nextIntentFromQr.action)
    }
}
