package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ProfileRepository
import com.example.data.remote.GoogleWalletService
import com.example.data.remote.WalletOperationResult
import com.example.data.remote.WalletSdkAvailability
import com.example.domain.BackupManager
import com.example.domain.BackupRestorePreview
import com.example.domain.BackupValidationResult
import com.example.domain.DemoProfileFactory
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CustomShareSelection
import com.example.wallet.WalletPassPayloadBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CardoraUiState(
    val isLoading: Boolean = true,
    val profiles: List<BusinessCardProfile> = emptyList(),
    val primaryProfileId: String? = null,
    val featuredProfileId: String? = null,
    val viewedProfileId: String? = null,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val developerModeEnabled: Boolean = false,
    val walletSdkAvailability: WalletSdkAvailability = WalletSdkAvailability.CHECKING,
    val isBusy: Boolean = false,
    val statusBanner: StatusMessage? = null,
    val restorePreview: BackupRestorePreview? = null
) {
    val primaryProfile: BusinessCardProfile?
        get() = profiles.firstOrNull { it.id == primaryProfileId } ?: profiles.firstOrNull()

    val featuredProfile: BusinessCardProfile?
        get() = profiles.firstOrNull { it.id == featuredProfileId } ?: primaryProfile

    val viewedProfile: BusinessCardProfile?
        get() = profiles.firstOrNull { it.id == viewedProfileId } ?: featuredProfile

    val activeAccent: AccentPreset
        get() = viewedProfile?.appearance?.accent ?: AccentPreset.SAPPHIRE
}

data class StatusMessage(
    val text: String,
    val isError: Boolean = false
)

class CardoraViewModel(
    val repository: ProfileRepository,
    val backupManager: BackupManager,
    val googleWalletService: GoogleWalletService
) : ViewModel() {

    private val _viewedProfileId = MutableStateFlow<String?>(null)
    private var hasInitializedSessionViewed = false

    private val _walletAvailability = MutableStateFlow(WalletSdkAvailability.CHECKING)
    private val _isBusy = MutableStateFlow(false)
    private val _isWalletSaveInFlight = MutableStateFlow(false)
    private val _statusBanner = MutableStateFlow<StatusMessage?>(null)
    private val _restorePreview = MutableStateFlow<BackupRestorePreview?>(null)

    private val _pendingWalletSave = MutableStateFlow<WalletOperationResult.LaunchSaveFlow?>(null)
    val pendingWalletSave: StateFlow<WalletOperationResult.LaunchSaveFlow?> = _pendingWalletSave.asStateFlow()

    val uiState: StateFlow<CardoraUiState> = combine(
        repository.profilesFlow,
        repository.preferencesFlow,
        _viewedProfileId,
        _walletAvailability,
        combine(_isBusy, _statusBanner, _restorePreview) { busy, status, preview ->
            Triple(busy, status, preview)
        }
    ) { profiles, prefs, sessionViewedId, walletAvail, extra ->
        val validPrimary = prefs.primaryProfileId?.takeIf { id -> profiles.any { it.id == id } }
            ?: profiles.lastOrNull()?.id
        val validFeatured = prefs.featuredProfileId?.takeIf { id -> profiles.any { it.id == id } }
            ?: validPrimary

        // Initialize temporary browsing selection from the persisted Featured card on app open
        if (!hasInitializedSessionViewed && profiles.isNotEmpty()) {
            hasInitializedSessionViewed = true
            _viewedProfileId.value = validFeatured
        }

        val resolvedViewed = sessionViewedId?.takeIf { id -> profiles.any { it.id == id } }
            ?: validFeatured

        CardoraUiState(
            isLoading = false,
            profiles = profiles,
            primaryProfileId = validPrimary,
            featuredProfileId = validFeatured,
            viewedProfileId = resolvedViewed,
            themeMode = prefs.themeMode,
            developerModeEnabled = prefs.developerModeEnabled,
            walletSdkAvailability = walletAvail,
            isBusy = extra.first,
            statusBanner = extra.second,
            restorePreview = extra.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CardoraUiState(isLoading = true)
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.ensureWidgetSnapshotInitialized() }
        }
        refreshWalletAvailability()
    }

    fun refreshWalletAvailability(
        checkContext: android.content.Context? = null,
        payClientOverride: com.google.android.gms.pay.PayClient? = null
    ) {
        if (checkContext != null) {
            googleWalletService.checkWalletApiAvailability(
                checkContext = checkContext,
                payClientOverride = payClientOverride
            ) { availability ->
                _walletAvailability.value = availability
            }
        } else {
            googleWalletService.checkWalletApiAvailability(
                payClientOverride = payClientOverride
            ) { availability ->
                _walletAvailability.value = availability
            }
        }
    }

    fun markWalletUnavailableOnDevice() {
        _walletAvailability.value = WalletSdkAvailability.UNAVAILABLE_ON_DEVICE
    }

    fun getProfileById(id: String?): BusinessCardProfile? {
        if (id.isNullOrBlank()) return null
        return uiState.value.profiles.firstOrNull { it.id == id }
    }

    /**
     * Updates the temporary currently viewed card while browsing My Cards.
     * Does NOT modify persisted Featured Card or Primary Card preferences.
     */
    fun setViewedProfile(profileId: String) {
        if (uiState.value.profiles.any { it.id == profileId }) {
            hasInitializedSessionViewed = true
            _viewedProfileId.value = profileId
        }
    }

    /**
     * Designates the persistent Featured Card (foreground card when My Cards opens)
     * WITHOUT changing Primary Card. Also brings the newly featured card into view.
     */
    fun setFeaturedProfile(profileId: String) {
        if (uiState.value.profiles.none { it.id == profileId }) return
        hasInitializedSessionViewed = true
        _viewedProfileId.value = profileId
        viewModelScope.launch {
            repository.setFeaturedProfile(profileId)
            showMessage("Featured card updated.")
        }
    }

    /**
     * Designates the persistent Primary Card (default card for Share tab & widget)
     * WITHOUT replacing the Featured Card or current browsing selection.
     */
    fun setPrimaryProfile(profileId: String) {
        viewModelScope.launch {
            repository.setPrimaryProfile(profileId)
            showMessage("Primary card updated.")
        }
    }

    fun saveProfile(
        profile: BusinessCardProfile,
        isNewCard: Boolean,
        onSaved: (BusinessCardProfile) -> Unit = {}
    ) {
        viewModelScope.launch {
            val wasEmpty = uiState.value.profiles.isEmpty()
            val saved = repository.saveProfile(profile, makePrimaryIfFirst = true)
            if (wasEmpty) {
                hasInitializedSessionViewed = true
                _viewedProfileId.value = saved.id
            }
            showMessage(if (isNewCard) "Business card created." else "Changes saved.")
            onSaved(saved)
        }
    }

    fun loadOptionalDemoProfile(onLoaded: (BusinessCardProfile) -> Unit = {}) {
        viewModelScope.launch {
            val wasEmpty = uiState.value.profiles.isEmpty()
            val demo = DemoProfileFactory.createSampleProfile()
            val saved = repository.saveProfile(demo, makePrimaryIfFirst = true)
            if (wasEmpty) {
                hasInitializedSessionViewed = true
                _viewedProfileId.value = saved.id
            }
            showMessage("Optional sample demo card loaded.")
            onLoaded(saved)
        }
    }

    fun duplicateProfile(profile: BusinessCardProfile) {
        viewModelScope.launch {
            val copy = repository.duplicateProfile(profile)
            showMessage("Duplicated as \"${copy.effectiveLabel}\".")
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            val wasViewed = _viewedProfileId.value == profileId
            repository.deleteProfile(profileId)
            if (wasViewed) {
                val remaining = repository.getAllProfilesOnce()
                val prefs = repository.getPreferencesOnce()
                _viewedProfileId.value = prefs.featuredProfileId
                    ?.takeIf { id -> remaining.any { it.id == id } }
                    ?: prefs.primaryProfileId?.takeIf { id -> remaining.any { it.id == id } }
                    ?: remaining.lastOrNull()?.id
            }
            showMessage("Profile deleted.")
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setDeveloperModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDeveloperModeEnabled(enabled)
        }
    }

    fun saveAppearanceChanges(
        profileId: String,
        appearance: CardAppearance
    ) {
        viewModelScope.launch {
            repository.updateProfileAppearance(profileId, appearance)
            showMessage("Appearance saved.")
        }
    }

    fun saveCustomSharePreference(profileId: String, selection: CustomShareSelection) {
        viewModelScope.launch {
            repository.updateCustomShareSelection(profileId, selection)
        }
    }

    // --- Backup & Restore ---

    suspend fun exportBackupJson(): Result<String> {
        val state = uiState.value
        return backupManager.createBackupJson(
            profiles = state.profiles,
            primaryProfileId = state.primaryProfileId,
            themeMode = state.themeMode,
            featuredProfileId = state.featuredProfileId
        )
    }

    fun inspectBackupFile(rawJson: String) {
        when (val result = backupManager.validateBackupJson(rawJson)) {
            is BackupValidationResult.Valid -> {
                _restorePreview.value = result.preview
            }
            is BackupValidationResult.Invalid -> {
                _restorePreview.value = null
                showMessage(result.reason, isError = true)
            }
        }
    }

    fun dismissRestorePreview() {
        _restorePreview.value = null
    }

    fun confirmRestoreBackup() {
        val preview = _restorePreview.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val materialized = backupManager.materializeRestoredProfiles(preview.document)
                materialized.onSuccess { restoredProfiles ->
                    val theme = runCatching { AppThemeMode.valueOf(preview.document.themeMode) }.getOrNull()
                    repository.replaceAllProfilesAtomic(
                        profiles = restoredProfiles,
                        primaryProfileId = preview.document.primaryProfileId,
                        themeMode = theme,
                        featuredProfileId = preview.document.featuredProfileId
                    )
                    val newPrimary = preview.document.primaryProfileId
                        ?.takeIf { id -> restoredProfiles.any { it.id == id } }
                        ?: restoredProfiles.lastOrNull()?.id
                    val newFeatured = preview.document.featuredProfileId
                        ?.takeIf { id -> restoredProfiles.any { it.id == id } }
                        ?: newPrimary
                    hasInitializedSessionViewed = true
                    _viewedProfileId.value = newFeatured
                    _restorePreview.value = null
                    showMessage("Restored ${restoredProfiles.size} profile(s) from backup.")
                }.onFailure { err ->
                    showMessage(
                        "Restore failed; existing profiles were not modified. (${err.localizedMessage ?: "Error"})",
                        isError = true
                    )
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteAllLocalData() {
        viewModelScope.launch {
            repository.deleteAllLocalData()
            _viewedProfileId.value = null
            hasInitializedSessionViewed = false
            showMessage("All local Cardora data deleted.")
        }
    }

    // --- Google Wallet ---

    fun updateWalletLogoUrl(
        profileId: String,
        rawLogoUrl: String?
    ) {
        val profile = getProfileById(profileId) ?: return
        val trimmed = rawLogoUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            viewModelScope.launch {
                repository.updateWalletConfig(
                    profileId,
                    profile.walletConfig.copy(
                        passObjectId = profile.stableWalletPassId,
                        logoUrl = null
                    )
                )
                showMessage("Wallet pass icon reset to default.")
            }
            return
        }
        val normalized = WalletPassPayloadBuilder.normalizeWalletLogoUrl(trimmed)
        if (normalized == null) {
            showMessage("Enter a valid public HTTPS image URL (https://...).", isError = true)
            return
        }
        viewModelScope.launch {
            repository.updateWalletConfig(
                profileId,
                profile.walletConfig.copy(
                    passObjectId = profile.stableWalletPassId,
                    logoUrl = normalized
                )
            )
            showMessage("Wallet pass icon updated.")
        }
    }

    fun requestAddOrUpdateWalletPass(
        profileId: String,
        isUpdate: Boolean,
        passObjectIdOverride: String? = null
    ) {
        if (_isBusy.value || _isWalletSaveInFlight.value || _pendingWalletSave.value != null) {
            return
        }
        val profile = getProfileById(profileId) ?: return
        if (googleWalletService.isLiveIssuanceConfigured) {
            if (_walletAvailability.value == WalletSdkAvailability.PLAY_SERVICES_UPDATE_REQUIRED) {
                showMessage(
                    "Update Google Play services to add passes to Google Wallet.",
                    isError = true
                )
                return
            }
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                when (val result = googleWalletService.requestWalletPass(profile, isUpdate, passObjectIdOverride)) {
                    is WalletOperationResult.LaunchSaveFlow -> {
                        _isWalletSaveInFlight.value = true
                        _pendingWalletSave.value = result
                    }
                    is WalletOperationResult.NotConfigured -> {
                        showMessage(result.message, isError = true)
                    }
                    is WalletOperationResult.Error -> {
                        showMessage(result.message, isError = true)
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    /**
     * Reissues a Google Wallet pass by generating a brand new unique object ID for this profile.
     * Google Wallet will treat it as a fresh GenericObject and fetch new assets (such as logoUrl).
     * The new object ID is only persisted after the save flow successfully completes in markWalletPassSaved.
     */
    fun requestReissueWalletPass(profileId: String) {
        val profile = getProfileById(profileId) ?: return
        val newObjectId = WalletPassPayloadBuilder.generateReissuedPassObjectId(profile.id)
        requestAddOrUpdateWalletPass(
            profileId = profileId,
            isUpdate = false,
            passObjectIdOverride = newObjectId
        )
    }

    fun consumePendingWalletSave() {
        _pendingWalletSave.value = null
    }

    fun onWalletSaveFlowCompleted() {
        _isWalletSaveInFlight.value = false
        _pendingWalletSave.value = null
    }

    fun markWalletPassSaved(
        profileId: String,
        passObjectId: String,
        isUpdate: Boolean = false
    ) {
        onWalletSaveFlowCompleted()
        val profile = getProfileById(profileId) ?: return
        val wasIssued = profile.walletConfig.isIssued
        val isReissued = passObjectId != profile.walletConfig.passObjectId && profile.walletConfig.passObjectId.isNotBlank()
        viewModelScope.launch {
            repository.updateWalletConfig(
                profileId,
                profile.walletConfig.copy(
                    passObjectId = passObjectId,
                    isIssued = true,
                    lastUpdatedAt = System.currentTimeMillis()
                )
            )
            showMessage(
                when {
                    isReissued -> "Google Wallet pass reissued with new ID."
                    isUpdate || wasIssued -> "Google Wallet pass updated."
                    else -> "Business card added to Google Wallet."
                }
            )
        }
    }

    fun showMessage(text: String, isError: Boolean = false) {
        _statusBanner.value = StatusMessage(text = text, isError = isError)
    }

    fun clearMessage() {
        _statusBanner.value = null
    }

    class Factory(private val app: com.example.CardoraApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CardoraViewModel(
                repository = app.profileRepository,
                backupManager = app.backupManager,
                googleWalletService = app.googleWalletService
            ) as T
        }
    }
}
