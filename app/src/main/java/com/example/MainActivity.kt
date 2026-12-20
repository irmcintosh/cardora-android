package com.example

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.remote.GoogleWalletService
import com.example.data.remote.WalletActivityResult
import com.example.ui.CardoraApp
import com.example.ui.CardoraViewModel
import com.example.ui.LaunchShortcutAction
import com.google.android.gms.pay.Pay
import com.google.android.gms.pay.PayClient

class MainActivity : ComponentActivity() {

    private val viewModel: CardoraViewModel by viewModels {
        CardoraViewModel.Factory(application as CardoraApplication)
    }

    private lateinit var walletClient: PayClient

    private var launchAction by mutableStateOf(LaunchShortcutAction.NONE)
    private var pendingWalletProfileId: String? = null
    private var pendingWalletPassObjectId: String? = null
    private var pendingWalletIsUpdate: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize Activity-scoped Google Wallet PayClient per official Android SDK guide
        walletClient = Pay.getClient(this)
        viewModel.refreshWalletAvailability(checkContext = this, payClientOverride = walletClient)

        if (savedInstanceState != null) {
            pendingWalletProfileId = savedInstanceState.getString(KEY_PENDING_WALLET_PROFILE_ID)
            pendingWalletPassObjectId = savedInstanceState.getString(KEY_PENDING_WALLET_PASS_OBJECT_ID)
            pendingWalletIsUpdate = savedInstanceState.getBoolean(KEY_PENDING_WALLET_IS_UPDATE, false)
        } else {
            parseIntentAction(intent)
        }

        setContent {
            CardoraApp(
                viewModel = viewModel,
                launchAction = launchAction,
                onLaunchActionConsumed = { launchAction = LaunchShortcutAction.NONE },
                onRefreshWalletAvailability = {
                    viewModel.refreshWalletAvailability(
                        checkContext = this,
                        payClientOverride = walletClient
                    )
                },
                onWalletSaveRequested = { request ->
                    pendingWalletProfileId = request.profileId
                    pendingWalletPassObjectId = request.passObjectId
                    pendingWalletIsUpdate = request.isUpdate
                    (application as CardoraApplication).googleWalletService
                        .launchSaveFlow(
                            activity = this,
                            request = request,
                            payClient = walletClient,
                            requestCode = GoogleWalletService.WALLET_SAVE_REQUEST_CODE
                        )
                        .onFailure { err ->
                            Log.w(TAG, "Failed to launch Google Wallet save flow", err)
                            clearPendingWalletState()
                            viewModel.onWalletSaveFlowCompleted()
                            viewModel.showMessage(
                                "Google Wallet could not be opened on this device.",
                                isError = true
                            )
                        }
                }
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PENDING_WALLET_PROFILE_ID, pendingWalletProfileId)
        outState.putString(KEY_PENDING_WALLET_PASS_OBJECT_ID, pendingWalletPassObjectId)
        outState.putBoolean(KEY_PENDING_WALLET_IS_UPDATE, pendingWalletIsUpdate)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIntentAction(intent)
    }

    @Deprecated("Required for PayClient.savePasses / savePassesJwt result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == GoogleWalletService.WALLET_SAVE_REQUEST_CODE) {
            val profileId = pendingWalletProfileId
            val passObjectId = pendingWalletPassObjectId
            val isUpdate = pendingWalletIsUpdate
            clearPendingWalletState()

            when (val result = GoogleWalletService.parseSavePassesActivityResult(resultCode, data)) {
                WalletActivityResult.Saved -> {
                    if (profileId != null && passObjectId != null) {
                        viewModel.markWalletPassSaved(profileId, passObjectId, isUpdate)
                    } else {
                        viewModel.onWalletSaveFlowCompleted()
                    }
                }
                WalletActivityResult.Canceled -> {
                    viewModel.onWalletSaveFlowCompleted()
                    viewModel.showMessage("Google Wallet pass save was canceled.")
                }
                WalletActivityResult.ApiUnavailable -> {
                    viewModel.onWalletSaveFlowCompleted()
                    viewModel.markWalletUnavailableOnDevice()
                    viewModel.showMessage(
                        "Google Wallet is unavailable on this device.",
                        isError = true
                    )
                }
                is WalletActivityResult.SaveError -> {
                    Log.w(TAG, "Google Wallet SAVE_ERROR: ${result.apiErrorMessage ?: "no details"}")
                    viewModel.onWalletSaveFlowCompleted()
                    val msg = if (!result.apiErrorMessage.isNullOrBlank()) {
                        "Google Wallet couldn't save this pass: ${result.apiErrorMessage.take(140)}"
                    } else {
                        "Google Wallet couldn't save this pass. Verify your app signing SHA-1 is authorized in Google Pay & Wallet Console."
                    }
                    viewModel.showMessage(msg, isError = true)
                }
                is WalletActivityResult.InternalError -> {
                    Log.w(TAG, "Google Wallet INTERNAL_ERROR: ${result.apiErrorMessage ?: "no details"}")
                    viewModel.onWalletSaveFlowCompleted()
                    val msg = if (!result.apiErrorMessage.isNullOrBlank()) {
                        "Google Wallet error: ${result.apiErrorMessage.take(140)}"
                    } else {
                        "Google Wallet encountered a temporary error. Please try again."
                    }
                    viewModel.showMessage(msg, isError = true)
                }
                is WalletActivityResult.Unexpected -> {
                    Log.w(TAG, "Unexpected Google Wallet resultCode=${result.resultCode}")
                    viewModel.onWalletSaveFlowCompleted()
                    viewModel.showMessage(
                        "Could not add this pass to Google Wallet right now.",
                        isError = true
                    )
                }
            }
        }
    }

    private fun clearPendingWalletState() {
        pendingWalletProfileId = null
        pendingWalletPassObjectId = null
        pendingWalletIsUpdate = false
    }

    private fun parseIntentAction(intent: Intent?) {
        when (intent?.action) {
            ACTION_OPEN_PRIMARY_MY_CARD -> launchAction = LaunchShortcutAction.OPEN_PRIMARY_MY_CARD
            ACTION_SHOW_PRIMARY_QR -> launchAction = LaunchShortcutAction.SHOW_PRIMARY_QR
            ACTION_OPEN_SHARE -> launchAction = LaunchShortcutAction.OPEN_SHARE
        }
    }

    companion object {
        private const val TAG = "CardoraWallet"
        const val ACTION_OPEN_PRIMARY_MY_CARD = "com.aistudio.cardora.ACTION_OPEN_PRIMARY_MY_CARD"
        const val ACTION_SHOW_PRIMARY_QR = "com.aistudio.cardora.ACTION_SHOW_PRIMARY_QR"
        const val ACTION_OPEN_SHARE = "com.aistudio.cardora.ACTION_OPEN_SHARE"

        private const val KEY_PENDING_WALLET_PROFILE_ID = "pending_wallet_profile_id"
        private const val KEY_PENDING_WALLET_PASS_OBJECT_ID = "pending_wallet_pass_object_id"
        private const val KEY_PENDING_WALLET_IS_UPDATE = "pending_wallet_is_update"
    }
}
