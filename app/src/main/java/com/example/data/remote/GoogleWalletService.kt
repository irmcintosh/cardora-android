package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.CardoraJson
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
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

enum class WalletIssuanceMode {
    UNCONFIGURED,
    NATIVE_ANDROID_SDK,
    BACKEND_SIGNED_JWT
}

enum class WalletLaunchMethod {
    NATIVE_UNSIGNED_JSON,
    SIGNED_JWT
}

enum class WalletSdkAvailability {
    CHECKING,
    AVAILABLE,
    PLAY_SERVICES_UPDATE_REQUIRED,
    UNAVAILABLE_ON_DEVICE
}

data class WalletServiceConfig(
    val apiBaseUrl: String = BuildConfig.CARDORA_API_BASE_URL,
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

    data class PassUpdated(
        val passObjectId: String,
        val updatedAt: Long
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
 * Primary issuance flow:
 * - Native Android SDK (`PayClient.savePasses`): creates an unsigned Generic Pass JSON payload
 *   for the configured numeric Issuer ID and Generic Class ID, authenticated by Google Play
 *   services using the installed Android package name and its actual APK signing SHA-1
 *   authorized in the Google Pay & Wallet Console (App Permissions).
 *
 * Optional companion backend flow:
 * - When `CARDORA_API_BASE_URL` is configured with an HTTPS backend, requests a server-signed
 *   RS256 JWT (`PayClient.savePassesJwt`) and supports remote in-place pass updates.
 *
 * Security: Private signing keys and service account credentials are never embedded in the APK.
 */
class GoogleWalletService(
    private val context: Context,
    private val config: WalletServiceConfig = WalletServiceConfig(),
    private val networkAvailabilityProvider: (() -> Boolean)? = null
) {

    val apiBaseUrl: String
        get() = config.apiBaseUrl.trim()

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
        get() = when {
            apiBaseUrl.startsWith("https://", ignoreCase = true) -> WalletIssuanceMode.BACKEND_SIGNED_JWT
            isValidIssuerId(issuerId) -> WalletIssuanceMode.NATIVE_ANDROID_SDK
            else -> WalletIssuanceMode.UNCONFIGURED
        }

    val isLiveIssuanceConfigured: Boolean
        get() = issuanceMode != WalletIssuanceMode.UNCONFIGURED

    val supportsInPlaceRemoteUpdate: Boolean
        get() = issuanceMode == WalletIssuanceMode.BACKEND_SIGNED_JWT

    val installedSigningInfo: AppSigningCertificateInspector.SigningCertificateInfo by lazy {
        AppSigningCertificateInspector.inspectInstalledApp(context)
    }

    private val api: CardoraBackendApi? by lazy {
        if (issuanceMode != WalletIssuanceMode.BACKEND_SIGNED_JWT) return@lazy null
        val normalized = if (apiBaseUrl.endsWith("/")) apiBaseUrl else "$apiBaseUrl/"
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl(normalized)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(CardoraJson.moshi))
            .build()
            .create(CardoraBackendApi::class.java)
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
            val requestType = if (issuanceMode == WalletIssuanceMode.BACKEND_SIGNED_JWT) {
                PayClient.RequestType.SAVE_PASSES_JWT
            } else {
                PayClient.RequestType.SAVE_PASSES
            }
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

    fun resolveWalletQrPayload(profile: BusinessCardProfile): Pair<String, Boolean> =
        WalletPassPayloadBuilder.resolveQrPayload(profile)

    fun resolveWalletLogoUrl(profile: BusinessCardProfile): String? =
        WalletPassPayloadBuilder.resolveLogoUrl(profile, logoUrl)

    fun resolveObjectSuffix(profile: BusinessCardProfile): String =
        WalletPassPayloadBuilder.resolveObjectSuffix(profile)

    fun buildUnsignedSavePassesJson(
        profile: BusinessCardProfile,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L
    ): Result<Pair<String, String>> =
        WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = profile,
            issuerId = issuerId,
            classSuffix = classSuffix,
            issuerEmail = config.issuerEmail,
            logoUrl = logoUrl,
            nowEpochSeconds = nowEpochSeconds
        ).map { built -> built.unsignedJson to built.objectSuffix }

    suspend fun requestWalletPass(
        profile: BusinessCardProfile,
        isUpdate: Boolean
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

        return when (issuanceMode) {
            WalletIssuanceMode.NATIVE_ANDROID_SDK -> prepareNativeSdkSave(profile, isUpdate)
            WalletIssuanceMode.BACKEND_SIGNED_JWT -> prepareBackendSignedSave(profile, isUpdate)
            WalletIssuanceMode.UNCONFIGURED -> WalletOperationResult.NotConfigured(
                "Google Wallet integration is not yet configured."
            )
        }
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
        when (request.launchMethod) {
            WalletLaunchMethod.NATIVE_UNSIGNED_JSON ->
                payClient.savePasses(request.payload, activity, requestCode)
            WalletLaunchMethod.SIGNED_JWT ->
                payClient.savePassesJwt(request.payload, activity, requestCode)
        }
    }

    private fun prepareNativeSdkSave(
        profile: BusinessCardProfile,
        isUpdate: Boolean
    ): WalletOperationResult {
        return WalletPassPayloadBuilder.buildUnsignedSavePassesPayload(
            profile = profile,
            issuerId = issuerId,
            classSuffix = classSuffix,
            issuerEmail = config.issuerEmail,
            logoUrl = logoUrl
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

    private suspend fun prepareBackendSignedSave(
        profile: BusinessCardProfile,
        isUpdate: Boolean
    ): WalletOperationResult {
        val backend = api ?: return WalletOperationResult.NotConfigured(
            "Google Wallet integration is not yet configured."
        )
        val (qrPayload, isHostedQr) = resolveWalletQrPayload(profile)
        if (qrPayload.isBlank()) {
            return WalletOperationResult.Error(
                "This business card does not have enough details to generate a scannable pass QR code."
            )
        }
        val passId = resolveObjectSuffix(profile)
        val req = WalletPassRequest(
            passObjectId = passId,
            displayName = profile.fullName.trim().ifEmpty { profile.effectiveLabel },
            title = profile.title.trim().takeIf { it.isNotEmpty() },
            organization = profile.organization.trim().takeIf { it.isNotEmpty() },
            department = profile.department.trim().takeIf { it.isNotEmpty() },
            profileLabel = profile.profileLabel.trim().takeIf { it.isNotEmpty() },
            email = profile.validEmails.firstOrNull()?.address?.trim(),
            phone = profile.validPhones.firstOrNull()?.formattedNumber?.trim(),
            website = profile.validWebsites.firstOrNull()?.normalizedUrl,
            accentHex = walletBackgroundHexForAccent(profile.appearance.accent),
            qrPayload = qrPayload,
            hostedCardUrl = if (isHostedQr) qrPayload else null,
            heroImageUrl = resolveWalletLogoUrl(profile)
        )

        val ownershipProof = deriveOwnershipProof(profile.id)

        return try {
            if (isUpdate && profile.walletConfig.isIssued) {
                val updateResp = backend.updateWalletPass(ownershipProof, passId, req)
                if (updateResp.isSuccessful && updateResp.body() != null) {
                    val body = updateResp.body()!!
                    return WalletOperationResult.PassUpdated(body.passObjectId, body.updatedAt)
                }
                if (updateResp.code() != 404) {
                    return WalletOperationResult.Error(mapBackendErrorCode(updateResp.code(), isUpdate = true))
                }
            }

            val createResp = backend.createOrSignWalletPass(ownershipProof, req)
            if (createResp.isSuccessful && createResp.body() != null) {
                val body = createResp.body()!!
                if (body.saveJwt.isBlank()) {
                    return WalletOperationResult.Error(
                        "Unable to prepare your Google Wallet pass right now. Please try again."
                    )
                }
                WalletOperationResult.LaunchSaveFlow(
                    profileId = profile.id,
                    payload = body.saveJwt,
                    launchMethod = WalletLaunchMethod.SIGNED_JWT,
                    passObjectId = body.passObjectId.ifBlank { passId },
                    updatedAt = body.updatedAt,
                    isUpdate = isUpdate
                )
            } else {
                WalletOperationResult.Error(mapBackendErrorCode(createResp.code(), isUpdate = isUpdate))
            }
        } catch (_: Exception) {
            WalletOperationResult.Error(
                "Unable to connect to Google Wallet services. Check your internet connection and try again."
            )
        }
    }

    private fun isNetworkAvailable(): Boolean {
        networkAvailabilityProvider?.let { return it() }
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun deriveOwnershipProof(profileId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("cardora-wallet:$profileId".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun mapBackendErrorCode(httpCode: Int, isUpdate: Boolean): String = when (httpCode) {
        400 -> "This business card contains details that could not be formatted for Google Wallet."
        401, 403 -> "Google Wallet pass authorization failed. Please check your configuration."
        503 -> "Google Wallet pass issuance service is not yet configured on the server."
        else -> if (isUpdate) {
            "Could not update your Google Wallet pass right now. Please try again."
        } else {
            "Unable to prepare your Google Wallet pass right now. Please try again."
        }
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
