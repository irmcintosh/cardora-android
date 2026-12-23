package com.example.data.local

import android.content.Context
import com.example.domain.WalletStackOrdering
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CustomShareSelection
import com.example.model.HostedProfileConfig
import com.example.model.WalletPassConfig
import com.example.widget.CardoraWidgetProvider
import com.example.widget.WidgetSnapshotStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.UUID

class ProfileRepository(
    private val context: Context,
    private val dao: CardProfileDao,
    private val preferencesStore: PreferencesStore,
    val imageStorage: ImageStorageManager
) {
    val profilesFlow: Flow<List<BusinessCardProfile>> = combine(
        dao.observeAll(),
        preferencesStore.preferencesFlow.map { it.stackOrderIds }.distinctUntilChanged()
    ) { entities, stackOrderIds ->
        WalletStackOrdering.resolveBaseStackOrder(
            profiles = entities.mapNotNull { it.toDomain() },
            persistedStackOrderIds = stackOrderIds
        )
    }

    val preferencesFlow: Flow<AppPreferences> = preferencesStore.preferencesFlow

    suspend fun getAllProfilesOnce(): List<BusinessCardProfile> {
        val domainProfiles = dao.getAllOnce().mapNotNull { it.toDomain() }
        val stackOrderIds = preferencesStore.getPreferencesOnce().stackOrderIds
        return WalletStackOrdering.resolveBaseStackOrder(domainProfiles, stackOrderIds)
    }

    suspend fun getPreferencesOnce(): AppPreferences = preferencesStore.getPreferencesOnce()

    suspend fun saveProfile(profile: BusinessCardProfile, makePrimaryIfFirst: Boolean = true): BusinessCardProfile {
        val existingOrdered = getAllProfilesOnce()
        val previous = existingOrdered.firstOrNull { it.id == profile.id }
        val existingCount = existingOrdered.size
        val now = System.currentTimeMillis()
        val withWalletId = profile.copy(
            walletConfig = profile.walletConfig.copy(
                passObjectId = profile.stableWalletPassId
            ),
            createdAt = previous?.createdAt ?: profile.createdAt,
            updatedAt = now
        )
        dao.upsert(CardProfileEntity.fromDomain(withWalletId))
        if (previous == null) {
            val updatedOrder = WalletStackOrdering.insertAtBack(
                existingBaseIds = existingOrdered.map { it.id },
                newProfileId = withWalletId.id
            )
            preferencesStore.setStackOrderIds(updatedOrder)
        }

        // Clean up replaced local photo/cover files only if no remaining profile still references them
        val remainingProfiles = dao.getAllOnce().mapNotNull { it.toDomain() }
        val referencedPaths = remainingProfiles.flatMap { listOfNotNull(it.photoPath, it.coverPath) }.toSet()
        previous?.photoPath?.takeIf { it != withWalletId.photoPath && it !in referencedPaths }?.let {
            imageStorage.deleteImageFile(it)
        }
        previous?.coverPath?.takeIf { it != withWalletId.coverPath && it !in referencedPaths }?.let {
            imageStorage.deleteImageFile(it)
        }

        val prefs = preferencesStore.getPreferencesOnce()
        val assignedNewPrimary = makePrimaryIfFirst && (existingCount == 0 || prefs.primaryProfileId.isNullOrBlank())
        if (assignedNewPrimary) {
            preferencesStore.setPrimaryProfileId(withWalletId.id)
        }
        val assignedNewFeatured = makePrimaryIfFirst && (existingCount == 0 || prefs.featuredProfileId.isNullOrBlank())
        if (assignedNewFeatured) {
            preferencesStore.setFeaturedProfileId(withWalletId.id)
        }
        preferencesStore.setOnboardingCompleted(true)

        val effectivePrimaryId = if (assignedNewPrimary) withWalletId.id else prefs.primaryProfileId
        val existingSnapshot = WidgetSnapshotStore.loadSnapshot(context)
        if (withWalletId.id == effectivePrimaryId || existingSnapshot == null) {
            val primaryProfile = if (withWalletId.id == effectivePrimaryId) {
                withWalletId
            } else {
                remainingProfiles.firstOrNull { it.id == effectivePrimaryId } ?: remainingProfiles.firstOrNull()
            }
            WidgetSnapshotStore.syncFromAuthoritative(context, primaryProfile, prefs.themeMode)
            CardoraWidgetProvider.refreshWidgets(context)
        }
        return withWalletId
    }

    suspend fun duplicateProfile(source: BusinessCardProfile): BusinessCardProfile {
        val existingOrdered = getAllProfilesOnce()
        val newId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val duplicatedPhoto = imageStorage.duplicateImage(source.photoPath, "photo")
        val duplicatedCover = imageStorage.duplicateImage(source.coverPath, "cover")
        val copy = source.copy(
            id = newId,
            profileLabel = "${source.effectiveLabel} (Copy)",
            isDemoData = false,
            photoPath = duplicatedPhoto,
            coverPath = duplicatedCover,
            hostedConfig = HostedProfileConfig(), // Independent hosted state
            walletConfig = WalletPassConfig(
                passObjectId = "cardora_pass_${newId.replace("-", "")}",
                logoUrl = source.walletConfig.logoUrl
            ),
            createdAt = now,
            updatedAt = now
        )
        dao.upsert(CardProfileEntity.fromDomain(copy))
        preferencesStore.setStackOrderIds(
            WalletStackOrdering.insertAtBack(
                existingBaseIds = existingOrdered.map { it.id },
                newProfileId = copy.id
            )
        )
        // Duplication creates a new card at the back; primary widget snapshot is unchanged.
        return copy
    }

    suspend fun deleteProfile(profileId: String) {
        val existingOrdered = getAllProfilesOnce()
        val existing = existingOrdered.firstOrNull { it.id == profileId }
        dao.deleteById(profileId)
        val remaining = existingOrdered.filter { it.id != profileId }
        val prefs = preferencesStore.getPreferencesOnce()
        if (prefs.stackOrderIds.isNotEmpty() || remaining.isEmpty()) {
            preferencesStore.setStackOrderIds(remaining.map { it.id })
        }
        if (existing != null) {
            val referenced = remaining.flatMap { listOfNotNull(it.photoPath, it.coverPath) }.toSet()
            if (existing.photoPath !in referenced) imageStorage.deleteImageFile(existing.photoPath)
            if (existing.coverPath !in referenced) imageStorage.deleteImageFile(existing.coverPath)
        }
        val deletedWasPrimary = prefs.primaryProfileId == profileId
        val newPrimaryId = if (deletedWasPrimary) remaining.lastOrNull()?.id else prefs.primaryProfileId
        if (deletedWasPrimary) {
            preferencesStore.setPrimaryProfileId(newPrimaryId)
        }
        val deletedWasFeatured = prefs.featuredProfileId == profileId
        if (deletedWasFeatured) {
            val fallbackFeatured = newPrimaryId?.takeIf { id -> remaining.any { it.id == id } }
                ?: remaining.lastOrNull()?.id
            preferencesStore.setFeaturedProfileId(fallbackFeatured)
        }
        val snapshot = WidgetSnapshotStore.loadSnapshot(context)
        if (deletedWasPrimary || remaining.isEmpty() || snapshot == null || snapshot.profileId == profileId) {
            val newPrimary = remaining.firstOrNull { it.id == newPrimaryId } ?: remaining.lastOrNull()
            if (newPrimary == null) {
                WidgetSnapshotStore.clearToEmptyState(context)
            } else {
                WidgetSnapshotStore.syncFromAuthoritative(context, newPrimary, prefs.themeMode)
            }
            CardoraWidgetProvider.refreshWidgets(context)
        }
    }

    suspend fun setPrimaryProfile(profileId: String) {
        preferencesStore.setPrimaryProfileId(profileId)
        val prefs = preferencesStore.getPreferencesOnce()
        val primary = dao.getById(profileId)?.toDomain()
            ?: dao.getAllOnce().firstOrNull()?.toDomain()
        WidgetSnapshotStore.syncFromAuthoritative(context, primary, prefs.themeMode)
        CardoraWidgetProvider.refreshWidgets(context)
    }

    suspend fun setFeaturedProfile(profileId: String) {
        preferencesStore.setFeaturedProfileId(profileId)
    }

    suspend fun setDeveloperModeEnabled(enabled: Boolean) {
        preferencesStore.setDeveloperModeEnabled(enabled)
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        preferencesStore.setThemeMode(mode)
        if (WidgetSnapshotStore.updateThemeIfSnapshotValid(context, mode) == null) {
            val prefs = preferencesStore.getPreferencesOnce()
            val primary = prefs.primaryProfileId
                ?.takeIf { it.isNotBlank() }
                ?.let { dao.getById(it)?.toDomain() }
                ?: dao.getAllOnce().firstOrNull()?.toDomain()
            WidgetSnapshotStore.syncFromAuthoritative(context, primary, mode)
        }
        CardoraWidgetProvider.refreshWidgets(context)
    }

    suspend fun updateProfileAppearance(profileId: String, appearance: CardAppearance) {
        val existing = dao.getById(profileId)?.toDomain() ?: return
        val updated = existing.copy(appearance = appearance, updatedAt = System.currentTimeMillis())
        dao.upsert(CardProfileEntity.fromDomain(updated))

        val prefs = preferencesStore.getPreferencesOnce()
        val effectivePrimaryId = prefs.primaryProfileId
            ?.takeIf { it.isNotBlank() }
            ?: dao.getAllOnce().firstOrNull()?.id
        if (profileId == effectivePrimaryId || WidgetSnapshotStore.loadSnapshot(context) == null) {
            val primary = if (profileId == effectivePrimaryId) updated else dao.getById(effectivePrimaryId ?: "")?.toDomain()
            WidgetSnapshotStore.syncFromAuthoritative(context, primary, prefs.themeMode)
            CardoraWidgetProvider.refreshWidgets(context)
        }
    }

    suspend fun updateCustomShareSelection(profileId: String, selection: CustomShareSelection) {
        val existing = dao.getById(profileId)?.toDomain() ?: return
        val updated = existing.copy(
            customShareSelection = selection.copy(hasSavedPreference = true),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsert(CardProfileEntity.fromDomain(updated))
    }

    suspend fun updateWalletConfig(profileId: String, config: WalletPassConfig) {
        val existing = dao.getById(profileId)?.toDomain() ?: return
        val updated = existing.copy(walletConfig = config, updatedAt = System.currentTimeMillis())
        dao.upsert(CardProfileEntity.fromDomain(updated))
    }

    suspend fun replaceAllProfilesAtomic(
        profiles: List<BusinessCardProfile>,
        primaryProfileId: String?,
        themeMode: AppThemeMode?,
        featuredProfileId: String? = null
    ) {
        val entities = profiles.map { CardProfileEntity.fromDomain(it) }
        dao.replaceAllAtomic(entities)
        preferencesStore.setStackOrderIds(profiles.map { it.id })
        val validPrimary = primaryProfileId?.takeIf { id -> profiles.any { it.id == id } }
            ?: profiles.lastOrNull()?.id
        val validFeatured = featuredProfileId?.takeIf { id -> profiles.any { it.id == id } }
            ?: validPrimary
        preferencesStore.setPrimaryProfileId(validPrimary)
        preferencesStore.setFeaturedProfileId(validFeatured)
        if (themeMode != null) {
            preferencesStore.setThemeMode(themeMode)
        }
        preferencesStore.setOnboardingCompleted(profiles.isNotEmpty())

        val prefsAfter = preferencesStore.getPreferencesOnce()
        val resolvedPrimary = profiles.firstOrNull { it.id == validPrimary } ?: profiles.firstOrNull()
        if (resolvedPrimary == null) {
            WidgetSnapshotStore.clearToEmptyState(context)
        } else {
            WidgetSnapshotStore.syncFromAuthoritative(context, resolvedPrimary, prefsAfter.themeMode)
        }
        CardoraWidgetProvider.refreshWidgets(context)
    }

    suspend fun ensureWidgetSnapshotInitialized() {
        if (WidgetSnapshotStore.loadSnapshot(context) != null) return
        val prefs = preferencesStore.getPreferencesOnce()
        val all = dao.getAllOnce().mapNotNull { it.toDomain() }
        val primary = all.firstOrNull { it.id == prefs.primaryProfileId } ?: all.firstOrNull()
        if (primary == null) {
            WidgetSnapshotStore.clearToEmptyState(context)
        } else {
            WidgetSnapshotStore.syncFromAuthoritative(context, primary, prefs.themeMode)
        }
    }

    suspend fun deleteAllLocalData() {
        dao.deleteAll()
        imageStorage.clearAllImages()
        preferencesStore.clearAll()
        WidgetSnapshotStore.clearToEmptyState(context)
        CardoraWidgetProvider.refreshWidgets(context)
    }
}
