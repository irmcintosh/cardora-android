package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.BuildConfig
import com.example.model.AccentPreset
import com.example.model.BusinessCardProfile
import com.example.wallet.AppSigningCertificateInspector
import com.example.wallet.WalletPassPayloadBuilder
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.pay.Pay
import com.google.android.gms.pay.PayApiAvailabilityStatus
import com.google.android.gms.pay.PayClient

enum class WalletIssuanceMode {
    UNCONFIGURED,
    NATIVE_ANDROID_SDK
}

enum class WalletLaunchMethod {
    NATIVE_UNSIGNED_JSON
}

enum class WalletSdkAvailability {
    CHECKING,
    AVAILABLE,
    PLAY_SERVICES_UPDATE_REQUIRED,
    UNAVAILABLE_ON_DEVICE
}

data class WalletServiceConfig(
    val issuerId: String = BuildConfig.GOOGLE_WALLET_ISSUER_ID,
    val classSuffix: String = BuildConfig.GOOGLE_WALLET_CLASS_SUFFIX,
    val issuerEmail: String = BuildConfig.GOOGLE_WALLET_ISSUER_EMAIL,
    val logoUrl: String = BuildConfig.GOOGLE_WALLET_LOGO_URL
)

sealed class WalletOperationResult {
    data class LaunchSaveFlow(
        val profileId: String,
        val payload: String,
        val launchMethod: WalletLaunchMethod,
        val passObjectId: String,
        val updatedAt: Long,
        val isUpdate: Boolean = false
    ) : WalletOperationResult()

    data class NotConfigured(val message: String) : WalletOperationResult()
    data class Error(val message: String) : WalletOperationResult()
}

sealed class WalletActivityResult {
    data object Saved : WalletActivityResult()
    data object Canceled : WalletActivityResult()
    data object ApiUnavailable : WalletActivityResult()
    data class SaveError(val apiErrorMessage: String?) : WalletActivityResult()
    data class InternalError(val apiErrorMessage: String?) : WalletActivityResult()
    data class Unexpected(val resultCode: Int) : WalletActivityResult()
}

/**
 * Official Google Wallet Android SDK (`com.google.android.gms:play-services-pay`) integration.
 *
 * Uses the native Android SDK (`PayClient.savePasses`) with an unsigned Generic Pass JSON payload
 * for the configured numeric Issuer ID and Generic Class ID, authenticated by Google Play
 * services using the installed Android package name and its actual APK signing SHA-1
 * authorized in the Google Pay & Wallet Console (App Permissions).
 *
 * Security: Private signing keys and service account credentials are never embedded in the APK.
 */
class GoogleWalletService(
    private val context: Context,
    private val config: WalletServiceConfig = WalletServiceConfig(),
    private val networkAvailabilityProvider: (() -> Boolean)? = null
) {

    val issuerId: String
        get() = config.issuerId.trim()

    val classSuffix: String
        get() = WalletPassPayloadBuilder.resolveClassSuffix(config.classSuffix)

    val fullClassId: String
        get() = if (isValidIssuerId(issuerId)) "$issuerId.$classSuffix" else ""

    val logoUrl: String
        get() = config.logoUrl.trim().takeIf { it.startsWith("https://", ignoreCase = true) }.orEmpty()

    val isInvalidIssuerIdConfigured: Boolean
        get() = issuerId.isNotEmpty() && !isValidIssuerId(issuerId)

    val issuanceMode: WalletIssuanceMode
        get() = if (isValidIssuerId(issuerId)) {
            WalletIssuanceMode.NATIVE_ANDROID_SDK
        } else {
            WalletIssuanceMode.UNCONFIGURED
        }

    val isLiveIssuanceConfigured: Boolean
        get() = issuanceMode != WalletIssuanceMode.UNCONFIGURED

    val installedSigningInfo: AppSigningCertificateInspector.SigningCertificateInfo by lazy {
        AppSigningCertificateInspector.inspectInstalledApp(context)
    }

    /**
     * Checks Google Wallet API readiness using Google Play services and [PayClient.getPayApiAvailabilityStatus].
     */
    fun checkWalletApiAvailability(
        checkContext: Context = context,
        payClientOverride: PayClient? = null,
        onResult: (WalletSdkAvailability) -> Unit
    ) {
        try {
            val gmsStatus = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(checkContext)
            when (gmsStatus) {
                ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED -> {
                    onResult(WalletSdkAvailability.PLAY_SERVICES_UPDATE_REQUIRED)
                    return
                }
                ConnectionResult.SERVICE_MISSING,
                ConnectionResult.SERVICE_DISABLED,
                ConnectionResult.SERVICE_INVALID -> {
                    onResult(WalletSdkAvailability.UNAVAILABLE_ON_DEVICE)
                    return
                }
            }

            val client = payClientOverride ?: when (checkContext) {
                is Activity -> Pay.getClient(checkContext)
                else -> Pay.getClient(checkContext)
            }
            val requestType = PayClient.RequestType.SAVE_PASSES
            client.getPayApiAvailabilityStatus(requestType)
                .addOnSuccessListener { status ->
                    if (status == PayApiAvailabilityStatus.AVAILABLE) {
                        onResult(WalletSdkAvailability.AVAILABLE)
                    } else {
                        Log.w(TAG, "Pay API availability returned status=$status for requestType=$requestType")
                        onResult(WalletSdkAvailability.UNAVAILABLE_ON_DEVICE)
                    }
                }
                .addOnFailureListener { err ->
                    Log.w(TAG, "Pay API availability check failed", err)
                    if (err is ApiException &&
                        err.statusCode == ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED
                    ) {
                        onResult(WalletSdkAvailability.PLAY_SERVICES_UPDATE_REQUIRED)
                    } else {
                        onResult(WalletSdkAvailability.UNAVAILABLE_ON_DEVICE)
                    }
                }
        } catch (err: Exception) {
            Log.w(TAG, "Unexpected error checking Google Wallet API availability", err)
            onResult(WalletSdkAvailability.UNAVAILABLE_ON_DEVICE)
        }
    }

    fun resolveWalletQrPayload(profile: BusinessCardProfile): String =
        WalletPassPayloadBuilder.resolveQrPayload(profile)

    fun resolveWalletLogoUrl(profile: BusinessCardProfile): String? =
        WalletPassPayloadBuilder.resolveLogoUrl(profile, logoUrl)

    fun resolveObjectSuffix(profile: BusinessCardProfile): String =
        WalletPassPayloadBuilder.resolveObjectSuffix(profile)

    fun buildUnsignedSavePassesJson(
        profile: BusinessCardProfile,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
        passObjectIdOverride: String? = null
    ): Result<Pair<String, String>> =
        WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = profile,
            issuerId = issuerId,
            classSuffix = classSuffix,
            issuerEmail = config.issuerEmail,
            logoUrl = logoUrl,
            nowEpochSeconds = nowEpochSeconds,
            objectSuffixOverride = passObjectIdOverride
        ).map { built -> built.unsignedJson to built.objectSuffix }

    suspend fun requestWalletPass(
        profile: BusinessCardProfile,
        isUpdate: Boolean,
        passObjectIdOverride: String? = null
    ): WalletOperationResult {
        if (isInvalidIssuerIdConfigured && issuanceMode == WalletIssuanceMode.UNCONFIGURED) {
            return WalletOperationResult.Error(
                "Google Wallet configuration is invalid. Verify your Issuer ID and try again."
            )
        }
        if (!isLiveIssuanceConfigured) {
            return WalletOperationResult.NotConfigured(
                "Google Wallet integration is not yet configured."
            )
        }

        val displayName = profile.fullName.trim().ifEmpty { profile.profileLabel.trim() }
        if (displayName.isEmpty()) {
            return WalletOperationResult.Error(
                "Add a name to this business card before saving it to Google Wallet."
            )
        }

        if (!isNetworkAvailable()) {
            return WalletOperationResult.Error(
                "An internet connection is required to add or update a Google Wallet pass."
            )
        }

        return prepareNativeSdkSave(profile, isUpdate, passObjectIdOverride)
    }

    /**
     * Launches the official Google Wallet Android SDK save flow using an Activity-bound [PayClient].
     */
    fun launchSaveFlow(
        activity: Activity,
        request: WalletOperationResult.LaunchSaveFlow,
        payClient: PayClient = Pay.getClient(activity),
        requestCode: Int = WALLET_SAVE_REQUEST_CODE
    ): Result<Unit> = runCatching {
        payClient.savePasses(request.payload, activity, requestCode)
    }

    private fun prepareNativeSdkSave(
        profile: BusinessCardProfile,
        isUpdate: Boolean,
        passObjectIdOverride: String? = null
    ): WalletOperationResult {
        return WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = profile,
            issuerId = issuerId,
            classSuffix = classSuffix,
            issuerEmail = config.issuerEmail,
            logoUrl = logoUrl,
            objectSuffixOverride = passObjectIdOverride
        ).fold(
            onSuccess = { built ->
                WalletOperationResult.LaunchSaveFlow(
                    profileId = profile.id,
                    payload = built.unsignedJson,
                    launchMethod = WalletLaunchMethod.NATIVE_UNSIGNED_JSON,
                    passObjectId = built.objectSuffix,
                    updatedAt = System.currentTimeMillis(),
                    isUpdate = isUpdate
                )
            },
            onFailure = { err ->
                WalletOperationResult.Error(
                    err.message?.takeIf { it.isNotBlank() }
                        ?: "Could not prepare this Google Wallet pass. Check your card details and try again."
                )
            }
        )
    }

    private fun isNetworkAvailable(): Boolean {
        networkAvailabilityProvider?.let { return it() }
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        private const val TAG = "CardoraWallet"
        const val WALLET_SAVE_REQUEST_CODE = 1042
        const val DEFAULT_CLASS_SUFFIX = WalletPassPayloadBuilder.DEFAULT_CLASS_SUFFIX

        fun isValidIssuerId(raw: String): Boolean = WalletPassPayloadBuilder.isValidIssuerId(raw)

        fun sanitizeWalletIdentifier(raw: String): String = WalletPassPayloadBuilder.sanitizeIdentifier(raw)

        fun walletBackgroundHexForAccent(accent: AccentPreset): String =
            WalletPassPayloadBuilder.backgroundHexForAccent(accent)

        fun parseSavePassesActivityResult(resultCode: Int, data: Intent?): WalletActivityResult {
            val rawApiDetails = data?.getStringExtra(PayClient.EXTRA_API_ERROR_MESSAGE)
                ?.replace('\n', ' ')
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

            return when (resultCode) {
                Activity.RESULT_OK -> WalletActivityResult.Saved
                Activity.RESULT_CANCELED -> WalletActivityResult.Canceled
                PayClient.SavePassesResult.API_UNAVAILABLE -> WalletActivityResult.ApiUnavailable
                PayClient.SavePassesResult.SAVE_ERROR -> WalletActivityResult.SaveError(rawApiDetails)
                PayClient.SavePassesResult.INTERNAL_ERROR -> WalletActivityResult.InternalError(rawApiDetails)
                else -> WalletActivityResult.Unexpected(resultCode)
            }
        }
    }
}
