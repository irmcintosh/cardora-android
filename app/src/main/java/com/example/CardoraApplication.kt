package com.example

import android.app.Application
import com.example.data.local.CardoraDatabase
import com.example.data.local.ImageStorageManager
import com.example.data.local.PreferencesStore
import com.example.data.local.ProfileRepository
import com.example.data.remote.GoogleWalletService
import com.example.data.remote.HostedProfileService
import com.example.domain.BackupManager

class CardoraApplication : Application() {
    lateinit var database: CardoraDatabase
        private set
    lateinit var preferencesStore: PreferencesStore
        private set
    lateinit var imageStorageManager: ImageStorageManager
        private set
    lateinit var profileRepository: ProfileRepository
        private set
    lateinit var backupManager: BackupManager
        private set
    lateinit var hostedProfileService: HostedProfileService
        private set
    lateinit var googleWalletService: GoogleWalletService
        private set

    override fun onCreate() {
        super.onCreate()
        database = CardoraDatabase.getInstance(this)
        preferencesStore = PreferencesStore(this)
        imageStorageManager = ImageStorageManager(this)
        profileRepository = ProfileRepository(
            context = this,
            dao = database.cardProfileDao(),
            preferencesStore = preferencesStore,
            imageStorage = imageStorageManager
        )
        backupManager = BackupManager(imageStorageManager)
        hostedProfileService = HostedProfileService(this, imageStorageManager)
        googleWalletService = GoogleWalletService(this)
    }
}
