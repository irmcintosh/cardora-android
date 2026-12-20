package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.CardoraJson
import com.example.domain.VCardGenerator
import com.example.model.AccentPreset
import com.example.model.BusinessCardProfile
import com.example.model.CustomShareSelection
import com.example.ui.theme.hexString
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.pay.Pay
import com.google.android.gms.pay.PayApiAvailabilityStatus
import com.google.android.gms.pay.PayClient
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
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

/**
 * Integrates with the official Google Wallet Android SDK (`com.google.android.gms:play-services-pay`).
 *
 * Supports two official Google Wallet issuance paths:
 * 1. Native Android SDK (`PayClient.savePasses`): builds an unsigned Generic Pass JSON payload
 *    using the public numeric Issuer ID (`GOOGLE_WALLET_ISSUER_ID`) and authenticates via the
 *    registered Android package name and signing certificate SHA-1. Requires no backend or
 *    service account private key.
 * 2. Companion Backend (`PayClient.savePassesJwt` + REST `PATCH` updates): when `CARDORA_API_BASE_URL`
 *    is configured with an HTTPS backend, requests a server-signed RS256 JWT and supports in-place
 *    pass updates via the Google Wallet REST API.
 *
 * Security principle: Google Cloud service account keys and JWT signing secrets are NEVER stored
 * or accessed on the Android client.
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
        get() = sanitizeWalletIdentifier(config.classSuffix.trim()).ifEmpty { DEFAULT_CLASS_SUFFIX }

    val issuerEmail: String
        get() = config.issuerEmail.trim().ifEmpty { DEFAULT_ISSUER_EMAIL }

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

    fun checkWalletApiAvailability(
        checkContext: Context = context,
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

            val payClient = if (checkContext is Activity) {
                Pay.getClient(checkContext)
            } else {
                Pay.getClient(checkContext)
            }
            val requestType = if (issuanceMode == WalletIssuanceMode.BACKEND_SIGNED_JWT) {
                PayClient.RequestType.SAVE_PASSES_JWT
            } else {
                PayClient.RequestType.SAVE_PASSES
            }
            payClient.getPayApiAvailabilityStatus(requestType)
                .addOnSuccessListener { status ->
                    if (status == PayApiAvailabilityStatus.AVAILABLE) {
                        onResult(WalletSdkAvailability.AVAILABLE)
                    } else {
                        Log.w("CardoraWallet", "Google Wallet API availability returned status=$status")
                        onResult(WalletSdkAvailability.UNAVAILABLE_ON_DEVICE)
                    }
                }
                .addOnFailureListener { err ->
                    Log.w("CardoraWallet", "Google Wallet API availability check failed", err)
                    if (err is ApiException &&
                        err.statusCode == ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED
                    ) {
                        onResult(WalletSdkAvailability.PLAY_SERVICES_UPDATE_REQUIRED)
                    } else {
                        onResult(WalletSdkAvailability.UNAVAILABLE_ON_DEVICE)
                    }
                }
        } catch (err: Exception) {
            Log.w("CardoraWallet", "Unexpected error checking Google Wallet API availability", err)
            onResult(WalletSdkAvailability.UNAVAILABLE_ON_DEVICE)
        }
    }

    /**
     * Resolves the QR payload embedded in the Google Wallet Generic Pass.
     * Uses an explicitly approved or live HTTPS hosted card URL when enabled, and falls back
     * to a standards-compliant compact vCard 3.0 payload that scans offline without fictional URLs.
     */
    fun resolveWalletQrPayload(profile: BusinessCardProfile): Pair<String, Boolean> {
        val approvedHostedUrl = profile.walletConfig.approvedHostedUrl.trim()
        val liveHostedUrl = profile.hostedConfig.publicUrl.takeIf { profile.hostedConfig.isPublished }?.trim()
        val chosenUrl = when {
            profile.walletConfig.useHostedUrlForQr && approvedHostedUrl.startsWith("https://", ignoreCase = true) ->
                approvedHostedUrl
            profile.walletConfig.useHostedUrlForQr && !liveHostedUrl.isNullOrBlank() &&
                liveHostedUrl.startsWith("https://", ignoreCase = true) -> liveHostedUrl
            else -> null
        }
        if (chosenUrl != null) {
            return chosenUrl to true
        }

        val compactVCard = VCardGenerator.generateCustomShareVCard(
            profile = profile,
            selection = CustomShareSelection(
                includeTitle = profile.title.isNotBlank(),
                includeOrganization = profile.organization.isNotBlank(),
                selectedPhoneIds = profile.validPhones.take(1).map { it.id },
                selectedEmailIds = profile.validEmails.take(1).map { it.id }
            )
        )
        if (compactVCard.toByteArray(Charsets.UTF_8).size <= MAX_WALLET_QR_BYTES) {
            return compactVCard to false
        }

        // Ultra-compact vCard fallback to guarantee crisp QR scannability inside Google Wallet
        val minimalVCard = VCardGenerator.generateCustomShareVCard(
            profile = profile,
            selection = CustomShareSelection(
                includeTitle = false,
                includeOrganization = profile.organization.isNotBlank(),
                selectedPhoneIds = profile.validPhones.take(1).map { it.id },
                selectedEmailIds = profile.validEmails.take(1).map { it.id }
            )
        )
        return minimalVCard to false
    }

    /**
     * Builds the stable Google Wallet Generic Pass object suffix for a specific profile.
     * Reuses the same identifier across saves and updates so each profile maps to one pass
     * without overwriting other Cardora profiles or creating duplicate passes.
     */
    fun resolveObjectSuffix(profile: BusinessCardProfile): String {
        val raw = profile.stableWalletPassId
        return sanitizeWalletIdentifier(raw).ifEmpty {
            "cardora_pass_${sanitizeWalletIdentifier(profile.id)}"
        }.take(MAX_WALLET_ID_SUFFIX_LENGTH)
    }

    /**
     * Builds an official unsigned Google Wallet Generic Pass JSON payload for `PayClient.savePasses`.
     * Includes both the `GenericClass` layout blueprint and the profile-specific `GenericObject`.
     */
    fun buildUnsignedSavePassesJson(
        profile: BusinessCardProfile,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L
    ): Result<Pair<String, String>> = runCatching {
        require(isValidIssuerId(issuerId)) {
            "Google Wallet issuer configuration is invalid."
        }
        val displayName = profile.fullName.trim().ifEmpty { profile.profileLabel.trim() }
        require(displayName.isNotEmpty()) {
            "Add a name to this business card before saving it to Google Wallet."
        }

        val (qrPayload, isHostedQr) = resolveWalletQrPayload(profile)
        require(qrPayload.isNotBlank()) {
            "This business card does not have enough details to generate a scannable pass QR code."
        }

        val objectSuffix = resolveObjectSuffix(profile)
        val fullClassId = "$issuerId.$classSuffix"
        val fullObjectId = "$issuerId.$objectSuffix"

        val genericClass = JSONObject().apply {
            put("id", fullClassId)
            put(
                "classTemplateInfo",
                JSONObject().put(
                    "cardTemplateOverride",
                    JSONObject().put(
                        "cardRowTemplateInfos",
                        JSONArray()
                            .put(
                                twoItemRowTemplate(
                                    startFieldPath = "object.textModulesData['email']",
                                    endFieldPath = "object.textModulesData['phone']"
                                )
                            )
                            .put(
                                twoItemRowTemplate(
                                    startFieldPath = "object.textModulesData['department']",
                                    endFieldPath = "object.textModulesData['website']"
                                )
                            )
                    )
                )
            )
        }

        val textModules = JSONArray().apply {
            profile.validEmails.firstOrNull()?.address?.trim()?.takeIf { it.isNotEmpty() }?.let { email ->
                put(textModule("email", "Email", email))
            }
            profile.validPhones.firstOrNull()?.formattedNumber?.trim()?.takeIf { it.isNotEmpty() }?.let { phone ->
                put(textModule("phone", "Phone", phone))
            }
            profile.department.trim().takeIf { it.isNotEmpty() }?.let { department ->
                put(textModule("department", "Department", department))
            }
            profile.validWebsites.firstOrNull()?.normalizedUrl?.takeIf { it.isNotEmpty() }?.let { website ->
                put(textModule("website", "Website", website))
            }
            val label = profile.profileLabel.trim()
            if (label.isNotEmpty() &&
                !label.equals(displayName, ignoreCase = true) &&
                !label.equals(profile.organization.trim(), ignoreCase = true)
            ) {
                put(textModule("profile_label", "Card", label))
            }
        }

        val linksUris = JSONArray().apply {
            if (isHostedQr) {
                put(
                    JSONObject()
                        .put("uri", qrPayload)
                        .put("description", "View Digital Business Card")
                        .put("id", "hosted_card")
                )
            }
            profile.validWebsites.firstOrNull()?.normalizedUrl
                ?.takeIf { it.startsWith("https://", ignoreCase = true) && it != qrPayload }
                ?.let { website ->
                    put(
                        JSONObject()
                            .put("uri", website)
                            .put("description", "Website")
                            .put("id", "website_link")
                    )
                }
        }

        val cardTitleText = profile.organization.trim().ifEmpty { "Cardora" }
        val subheaderText = profile.title.trim().ifEmpty {
            profile.profileLabel.trim().takeIf {
                it.isNotEmpty() &&
                    !it.equals(displayName, ignoreCase = true) &&
                    !it.equals(cardTitleText, ignoreCase = true)
            }.orEmpty()
        }

        val genericObject = JSONObject().apply {
            put("id", fullObjectId)
            put("classId", fullClassId)
            put("state", "ACTIVE")
            put("genericType", "GENERIC_TYPE_UNSPECIFIED")
            put("hexBackgroundColor", walletBackgroundHexForAccent(profile.appearance.accent))
            put("cardTitle", localizedString(cardTitleText))
            put("header", localizedString(displayName))
            if (subheaderText.isNotEmpty()) {
                put("subheader", localizedString(subheaderText))
            }
            if (logoUrl.isNotEmpty()) {
                put(
                    "logo",
                    JSONObject()
                        .put("sourceUri", JSONObject().put("uri", logoUrl))
                        .put("contentDescription", localizedString("Cardora business card logo"))
                )
            }
            if (textModules.length() > 0) {
                put("textModulesData", textModules)
            }
            put(
                "barcode",
                JSONObject()
                    .put("type", "QR_CODE")
                    .put("value", qrPayload)
                    .put("alternateText", if (isHostedQr) "Scan to view card" else "Scan to save contact")
            )
            if (linksUris.length() > 0) {
                put("linksModuleData", JSONObject().put("uris", linksUris))
            }
        }

        val unsignedEnvelope = JSONObject().apply {
            put("iss", issuerEmail)
            put("aud", "google")
            put("typ", "savetowallet")
            put("iat", nowEpochSeconds)
            put("origins", JSONArray())
            put(
                "payload",
                JSONObject()
                    .put("genericClasses", JSONArray().put(genericClass))
                    .put("genericObjects", JSONArray().put(genericObject))
            )
        }

        unsignedEnvelope.toString() to objectSuffix
    }

    /**
     * Prepares a Google Wallet Generic Pass add or update operation using the active configured mode.
     */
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
     * Backward-compatible alias for callers expecting `requestWalletPassJwt`.
     */
    suspend fun requestWalletPassJwt(
        profile: BusinessCardProfile,
        isUpdate: Boolean
    ): WalletOperationResult = requestWalletPass(profile, isUpdate)

    private fun prepareNativeSdkSave(
        profile: BusinessCardProfile,
        isUpdate: Boolean
    ): WalletOperationResult {
        val built = buildUnsignedSavePassesJson(profile)
        return built.fold(
            onSuccess = { (unsignedJson, objectSuffix) ->
                WalletOperationResult.LaunchSaveFlow(
                    profileId = profile.id,
                    payload = unsignedJson,
                    launchMethod = WalletLaunchMethod.NATIVE_UNSIGNED_JSON,
                    passObjectId = objectSuffix,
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
            heroImageUrl = logoUrl.takeIf { it.isNotEmpty() }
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
                    return WalletOperationResult.Error(
                        mapBackendErrorCode(updateResp.code(), isUpdate = true)
                    )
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
                WalletOperationResult.Error(
                    mapBackendErrorCode(createResp.code(), isUpdate = isUpdate)
                )
            }
        } catch (_: Exception) {
            WalletOperationResult.Error(
                "Unable to connect to Google Wallet services. Check your internet connection and try again."
            )
        }
    }

    /**
     * Invokes the official Google Wallet Android SDK save flow with an unsigned Generic Pass JSON.
     */
    fun launchOfficialSavePasses(
        activity: Activity,
        unsignedPassJson: String,
        requestCode: Int = WALLET_SAVE_REQUEST_CODE
    ): Result<Unit> = runCatching {
        val payClient = Pay.getClient(activity)
        payClient.savePasses(unsignedPassJson, activity, requestCode)
    }

    /**
     * Invokes the official Google Wallet Android SDK save flow with a server-signed JWT.
     */
    fun launchOfficialSavePassesJwt(
        activity: Activity,
        signedJwt: String,
        requestCode: Int = WALLET_SAVE_REQUEST_CODE
    ): Result<Unit> = runCatching {
        val payClient = Pay.getClient(activity)
        payClient.savePassesJwt(signedJwt, activity, requestCode)
    }

    /**
     * Dispatches to the matching official PayClient save method for the prepared launch flow.
     */
    fun launchSaveFlow(
        activity: Activity,
        request: WalletOperationResult.LaunchSaveFlow,
        requestCode: Int = WALLET_SAVE_REQUEST_CODE
    ): Result<Unit> = when (request.launchMethod) {
        WalletLaunchMethod.NATIVE_UNSIGNED_JSON ->
            launchOfficialSavePasses(activity, request.payload, requestCode)
        WalletLaunchMethod.SIGNED_JWT ->
            launchOfficialSavePassesJwt(activity, request.payload, requestCode)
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

    private fun localizedString(value: String): JSONObject = JSONObject().put(
        "defaultValue",
        JSONObject()
            .put("language", "en-US")
            .put("value", value)
    )

    private fun textModule(id: String, header: String, body: String): JSONObject = JSONObject()
        .put("id", id)
        .put("header", header)
        .put("body", body)

    private fun twoItemRowTemplate(startFieldPath: String, endFieldPath: String): JSONObject = JSONObject().put(
        "twoItems",
        JSONObject()
            .put(
                "startItem",
                JSONObject().put(
                    "firstValue",
                    JSONObject().put(
                        "fields",
                        JSONArray().put(JSONObject().put("fieldPath", startFieldPath))
                    )
                )
            )
            .put(
                "endItem",
                JSONObject().put(
                    "firstValue",
                    JSONObject().put(
                        "fields",
                        JSONArray().put(JSONObject().put("fieldPath", endFieldPath))
                    )
                )
            )
    )

    companion object {
        const val WALLET_SAVE_REQUEST_CODE = 1042
        const val DEFAULT_CLASS_SUFFIX = "cardora_business_card_v1"
        private const val DEFAULT_ISSUER_EMAIL = "wallet@cardora.app"
        private const val MAX_WALLET_QR_BYTES = 1024
        private const val MAX_WALLET_ID_SUFFIX_LENGTH = 64

        private val ISSUER_ID_REGEX = Regex("^\\d{5,30}$")
        private val SAFE_IDENTIFIER_REGEX = Regex("[^A-Za-z0-9._-]")

        fun isValidIssuerId(raw: String): Boolean = ISSUER_ID_REGEX.matches(raw.trim())

        fun sanitizeWalletIdentifier(raw: String): String =
            raw.trim().replace(SAFE_IDENTIFIER_REGEX, "_")

        /**
         * Returns a deep, readable Google Wallet Generic Pass background hex harmonized
         * with the selected Cardora accent preset for high contrast with white pass typography.
         */
        fun walletBackgroundHexForAccent(accent: AccentPreset): String = when (accent) {
            AccentPreset.SAPPHIRE -> "#122342"
            AccentPreset.JADE -> "#0E2E28"
            AccentPreset.AMETHYST -> "#271A42"
            AccentPreset.CHAMPAGNE -> "#2E2616"
            AccentPreset.TITANIUM -> "#212832"
            AccentPreset.GRAPHITE -> "#1F242D"
            AccentPreset.RUBY -> "#3A1722"
            AccentPreset.COPPER -> "#362116"
            AccentPreset.ROSE -> "#381B2C"
            AccentPreset.OCEAN -> "#102B3D"
            AccentPreset.EMERALD -> "#0F2D21"
            AccentPreset.INDIGO -> "#1A1E45"
        }.takeIf { it.startsWith("#") && it.length == 7 } ?: accent.hexString()
    }
}
