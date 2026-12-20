package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CardoraDatabase
import com.example.data.local.ImageCropSpec
import com.example.data.local.ImageStorageManager
import com.example.data.local.PreferencesStore
import com.example.data.local.ProfileRepository
import com.example.domain.BackupManager
import com.example.domain.BackupValidationResult
import com.example.domain.QrCodeGenerator
import com.example.domain.QrGenerationResult
import com.example.domain.VCardGenerator
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CardStyle
import com.example.model.CustomFieldEntry
import com.example.model.EmailEntry
import com.example.model.PhoneEntry
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CardoraRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: CardoraDatabase
    private lateinit var prefs: PreferencesStore
    private lateinit var imageStorage: ImageStorageManager
    private lateinit var repository: ProfileRepository
    private lateinit var backupManager: BackupManager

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
    fun `app name string resource is Cardora`() {
        assertEquals("Cardora", context.getString(R.string.app_name))
    }

    @Test
    fun `qr code generation succeeds for valid vCard and flags oversized payload without truncation`() {
        val profile = BusinessCardProfile(
            firstName = "Maya",
            lastName = "Lin",
            title = "Director",
            organization = "Studio Forma",
            phones = listOf(PhoneEntry(countryCode = "+1", number = "212-555-0110")),
            emails = listOf(EmailEntry(address = "maya@studioforma.example"))
        )
        val vcf = VCardGenerator.generateFullVCard(profile)
        val result = QrCodeGenerator.generateQrBitmap(vcf, sizePx = 512)
        assertTrue(result is QrGenerationResult.Success)
        val success = result as QrGenerationResult.Success
        assertEquals(512, success.bitmap.width)
        assertEquals(512, success.bitmap.height)
        // Quiet zone corner pixel must be pure white for high-contrast scanning
        assertEquals(Color.WHITE, success.bitmap.getPixel(0, 0))

        // Oversized payload triggers PayloadTooLarge rather than silently truncating
        val hugePayload = "BEGIN:VCARD\r\nFN:Test\r\nNOTE:" + "A".repeat(2000) + "\r\nEND:VCARD"
        val oversized = QrCodeGenerator.generateQrBitmap(hugePayload, sizePx = 512)
        assertTrue(oversized is QrGenerationResult.PayloadTooLarge)
    }

    @Test
    fun `backup and restore round trip preserves multiple profiles images styles custom fields and rejects invalid backup`() = runTest {
        // Create sample cropped photo & cover
        val sampleBmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(96, 165, 250))
        }
        val photoPath = imageStorage.saveCroppedBitmap(
            sampleBmp,
            ImageCropSpec(targetAspectRatio = 1f),
            200,
            "photo"
        ).getOrThrow()
        val coverPath = imageStorage.saveCroppedBitmap(
            sampleBmp,
            ImageCropSpec(targetAspectRatio = 16f / 9f),
            320,
            "cover"
        ).getOrThrow()

        val card1 = repository.saveProfile(
            BusinessCardProfile(
                profileLabel = "Executive",
                firstName = "Claire",
                lastName = "Moreau",
                title = "VP Engineering",
                organization = "Solstice",
                photoPath = photoPath,
                coverPath = coverPath,
                customFields = listOf(CustomFieldEntry(label = "Board", value = "Advisor")),
                appearance = CardAppearance(style = CardStyle.EXECUTIVE, accent = AccentPreset.JADE)
            )
        )
        val card2 = repository.saveProfile(
            BusinessCardProfile(
                profileLabel = "Consulting",
                firstName = "Claire",
                lastName = "Moreau",
                title = "Independent Consultant",
                appearance = CardAppearance(style = CardStyle.EDITORIAL, accent = AccentPreset.AMETHYST)
            ),
            makePrimaryIfFirst = false
        )
        repository.setPrimaryProfile(card2.id)

        // Export backup
        val json = backupManager.createBackupJson(
            profiles = listOf(card1, card2),
            primaryProfileId = card2.id,
            themeMode = AppThemeMode.LIGHT
        ).getOrThrow()

        // Validate good backup
        val valid = backupManager.validateBackupJson(json)
        assertTrue(valid is BackupValidationResult.Valid)
        val preview = (valid as BackupValidationResult.Valid).preview
        assertEquals(2, preview.profileCount)
        assertEquals(1, preview.photoCount)
        assertEquals(1, preview.coverCount)
        assertEquals("Consulting", preview.primaryProfileName)

        // Reject corrupted/tampered backup without touching existing data
        val tampered = json.replace("VP Engineering", "Tampered Role")
        val invalidChecksum = backupManager.validateBackupJson(tampered)
        assertTrue(invalidChecksum is BackupValidationResult.Invalid)
        assertEquals(2, repository.getAllProfilesOnce().size)

        val garbage = backupManager.validateBackupJson("{not valid json")
        assertTrue(garbage is BackupValidationResult.Invalid)
        assertEquals(2, repository.getAllProfilesOnce().size)

        // Materialize and restore cleanly
        repository.deleteAllLocalData()
        assertEquals(0, repository.getAllProfilesOnce().size)

        val restoredProfiles = backupManager.materializeRestoredProfiles(preview.document).getOrThrow()
        repository.replaceAllProfilesAtomic(
            profiles = restoredProfiles,
            primaryProfileId = preview.document.primaryProfileId,
            themeMode = AppThemeMode.valueOf(preview.document.themeMode)
        )

        val afterRestore = repository.getAllProfilesOnce()
        val prefsAfter = repository.getPreferencesOnce()
        assertEquals(2, afterRestore.size)
        assertEquals(card2.id, prefsAfter.primaryProfileId)
        assertEquals(AppThemeMode.LIGHT, prefsAfter.themeMode)

        val restoredExec = afterRestore.first { it.id == card1.id }
        assertEquals(CardStyle.EXECUTIVE, restoredExec.appearance.style)
        assertEquals(AccentPreset.JADE, restoredExec.appearance.accent)
        assertEquals("Advisor", restoredExec.customFields.first().value)
        assertNotNull(restoredExec.photoPath)
        assertTrue(File(restoredExec.photoPath!!).exists())
        assertNotNull(restoredExec.coverPath)
        assertTrue(File(restoredExec.coverPath!!).exists())
    }

    @Test
    fun `active and primary profile designations remain independent and all seven styles preserve data`() = runTest {
        val card1 = repository.saveProfile(
            BusinessCardProfile(
                profileLabel = "Corporate",
                firstName = "Jordan",
                lastName = "Chen",
                title = "Director"
            )
        )
        val card2 = repository.saveProfile(
            BusinessCardProfile(
                profileLabel = "Freelance",
                firstName = "Jordan",
                lastName = "Chen",
                title = "Advisor"
            ),
            makePrimaryIfFirst = false
        )

        // First created profile is automatically primary
        assertEquals(card1.id, repository.getPreferencesOnce().primaryProfileId)

        // Switching through all 7 styles preserves profile fields
        for (style in CardStyle.entries) {
            repository.updateProfileAppearance(
                card1.id,
                CardAppearance(style = style, accent = AccentPreset.AMETHYST)
            )
            val reloaded = repository.getAllProfilesOnce().first { it.id == card1.id }
            assertEquals(style, reloaded.appearance.style)
            assertEquals("Jordan Chen", reloaded.fullName)
            assertEquals("Director", reloaded.title)
        }

        // Changing primary persists independently
        repository.setPrimaryProfile(card2.id)
        assertEquals(card2.id, repository.getPreferencesOnce().primaryProfileId)
    }
}

