package com.example.domain

import com.example.data.local.CardoraJson
import com.example.data.local.ImageStorageManager
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import java.security.MessageDigest

data class CardoraBackupProfileItem(
    val profile: BusinessCardProfile,
    val photoBase64: String? = null,
    val coverBase64: String? = null
)

data class CardoraBackupDocument(
    val format: String = FORMAT_IDENTIFIER,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val appVersion: String = "1.0.0",
    val primaryProfileId: String? = null,
    val featuredProfileId: String? = null,
    val themeMode: String = AppThemeMode.DARK.name,
    val profiles: List<CardoraBackupProfileItem> = emptyList(),
    val integritySha256: String = ""
) {
    companion object {
        const val FORMAT_IDENTIFIER = "CARDORA_BACKUP"
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

data class BackupRestorePreview(
    val document: CardoraBackupDocument,
    val profileCount: Int,
    val profileSummaries: List<String>,
    val primaryProfileName: String?,
    val photoCount: Int,
    val coverCount: Int,
    val exportedAt: Long,
    val schemaVersion: Int
)

sealed class BackupValidationResult {
    data class Valid(val preview: BackupRestorePreview) : BackupValidationResult()
    data class Invalid(val reason: String) : BackupValidationResult()
}

class BackupManager(private val imageStorage: ImageStorageManager) {

    suspend fun createBackupJson(
        profiles: List<BusinessCardProfile>,
        primaryProfileId: String?,
        themeMode: AppThemeMode,
        featuredProfileId: String? = null
    ): Result<String> = runCatching {
        val items = profiles.map { profile ->
            // Strip local filesystem paths; embed actual image bytes as Base64.
            // Never include credentials, auth tokens, or signing keys.
            val sanitizedProfile = profile.copy(
                photoPath = null,
                coverPath = null
            )
            CardoraBackupProfileItem(
                profile = sanitizedProfile,
                photoBase64 = imageStorage.encodeImageToBase64(profile.photoPath),
                coverBase64 = imageStorage.encodeImageToBase64(profile.coverPath)
            )
        }

        val normalizedPrimaryId = primaryProfileId?.takeIf { id ->
            id.isNotBlank() && profiles.any { it.id == id }
        }
        val normalizedFeaturedId = featuredProfileId?.takeIf { id ->
            id.isNotBlank() && profiles.any { it.id == id }
        }

        val unsigned = CardoraBackupDocument(
            format = CardoraBackupDocument.FORMAT_IDENTIFIER,
            schemaVersion = CardoraBackupDocument.CURRENT_SCHEMA_VERSION,
            exportedAt = System.currentTimeMillis(),
            appVersion = "1.0.0",
            primaryProfileId = normalizedPrimaryId,
            featuredProfileId = normalizedFeaturedId,
            themeMode = themeMode.name,
            profiles = items,
            integritySha256 = ""
        )
        val digest = computeChecksum(unsigned)
        val signed = unsigned.copy(integritySha256 = digest)
        CardoraJson.toJson(signed)
    }

    fun validateBackupJson(rawJson: String): BackupValidationResult {
        if (rawJson.isBlank()) {
            return BackupValidationResult.Invalid("The selected backup file is empty.")
        }

        val document = runCatching {
            CardoraJson.fromJson<CardoraBackupDocument>(rawJson)
        }.getOrNull()
            ?: return BackupValidationResult.Invalid("This file is not a valid Cardora backup JSON file.")

        if (document.format != CardoraBackupDocument.FORMAT_IDENTIFIER) {
            return BackupValidationResult.Invalid("Unrecognized backup format. Expected a Cardora backup file.")
        }

        if (document.schemaVersion < 1 || document.schemaVersion > CardoraBackupDocument.CURRENT_SCHEMA_VERSION) {
            return BackupValidationResult.Invalid("Unsupported backup schema version (${document.schemaVersion}).")
        }

        if (document.profiles.isEmpty()) {
            return BackupValidationResult.Invalid("This backup contains no business card profiles.")
        }

        // Verify duplicate IDs or malformed profiles
        val seenIds = mutableSetOf<String>()
        for (item in document.profiles) {
            if (item.profile.id.isBlank()) {
                return BackupValidationResult.Invalid("Backup contains a profile with a missing identifier.")
            }
            if (!seenIds.add(item.profile.id)) {
                return BackupValidationResult.Invalid("Backup contains duplicate profile identifiers.")
            }
        }

        // Verify SHA-256 checksum if present
        if (document.integritySha256.isNotBlank()) {
            val expected = computeChecksum(document.copy(integritySha256 = ""))
            if (!expected.equals(document.integritySha256, ignoreCase = true)) {
                return BackupValidationResult.Invalid("Backup integrity check failed. The file may be corrupted or modified.")
            }
        }

        val primaryName = document.profiles
            .firstOrNull { it.profile.id == document.primaryProfileId }
            ?.profile?.effectiveLabel
            ?: document.profiles.firstOrNull()?.profile?.effectiveLabel

        val preview = BackupRestorePreview(
            document = document,
            profileCount = document.profiles.size,
            profileSummaries = document.profiles.map {
                val p = it.profile
                val role = listOf(p.title, p.organization).filter { s -> s.isNotBlank() }.joinToString(" · ")
                if (role.isNotBlank()) "${p.effectiveLabel} — $role" else p.effectiveLabel
            },
            primaryProfileName = primaryName,
            photoCount = document.profiles.count { !it.photoBase64.isNullOrBlank() },
            coverCount = document.profiles.count { !it.coverBase64.isNullOrBlank() },
            exportedAt = document.exportedAt,
            schemaVersion = document.schemaVersion
        )

        return BackupValidationResult.Valid(preview)
    }

    suspend fun materializeRestoredProfiles(
        document: CardoraBackupDocument
    ): Result<List<BusinessCardProfile>> = runCatching {
        val restored = mutableListOf<BusinessCardProfile>()
        val createdImagePaths = mutableListOf<String>()
        try {
            for (item in document.profiles) {
                val restoredPhoto = imageStorage.restoreImageFromBase64(item.photoBase64, "photo")
                if (restoredPhoto != null) createdImagePaths += restoredPhoto
                val restoredCover = imageStorage.restoreImageFromBase64(item.coverBase64, "cover")
                if (restoredCover != null) createdImagePaths += restoredCover

                restored += item.profile.copy(
                    photoPath = restoredPhoto,
                    coverPath = restoredCover
                )
            }
            restored
        } catch (e: Exception) {
            // Roll back any newly extracted image files on failure
            createdImagePaths.forEach { imageStorage.deleteImageFile(it) }
            throw e
        }
    }

    private fun computeChecksum(unsignedDoc: CardoraBackupDocument): String {
        val canonical = CardoraJson.toJson(unsignedDoc)
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
