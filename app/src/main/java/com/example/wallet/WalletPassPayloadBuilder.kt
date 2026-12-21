package com.example.wallet

import com.example.domain.VCardGenerator
import com.example.model.AccentPreset
import com.example.model.BusinessCardProfile
import com.example.model.CustomShareSelection
import com.example.ui.theme.hexString
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

/**
 * Pure payload builder for Google Wallet Generic Passes (GenericClass + GenericObject)
 * following the official Google Wallet Android SDK specification:
 * https://developers.google.com/wallet/generic/android
 */
object WalletPassPayloadBuilder {

    const val DEFAULT_CLASS_SUFFIX = "cardora_business_card"
    private const val DEFAULT_ISSUER_EMAIL = "wallet@cardora.app"
    private const val MAX_WALLET_QR_BYTES = 1024
    private const val MAX_WALLET_ID_SUFFIX_LENGTH = 64

    private const val MAX_WALLET_LOGO_URL_LENGTH = 2048

    private val ISSUER_ID_REGEX = Regex("^\\d{5,30}$")
    private val SAFE_IDENTIFIER_REGEX = Regex("[^A-Za-z0-9._-]")

    data class BuiltPassPayload(
        val unsignedJson: String,
        val fullClassId: String,
        val fullObjectId: String,
        val objectSuffix: String,
        val qrPayload: String,
        val isHostedQr: Boolean,
        val logoUrl: String? = null
    )

    fun isValidIssuerId(raw: String): Boolean = ISSUER_ID_REGEX.matches(raw.trim())

    fun sanitizeIdentifier(raw: String): String =
        raw.trim().replace(SAFE_IDENTIFIER_REGEX, "_")

    fun resolveClassSuffix(configuredSuffix: String): String =
        sanitizeIdentifier(configuredSuffix).ifEmpty { DEFAULT_CLASS_SUFFIX }

    fun resolveObjectSuffix(profile: BusinessCardProfile): String {
        val raw = profile.stableWalletPassId
        return sanitizeIdentifier(raw)
            .ifEmpty { "cardora_pass_${sanitizeIdentifier(profile.id)}" }
            .take(MAX_WALLET_ID_SUFFIX_LENGTH)
    }

    /**
     * Validates and normalizes an optional Google Wallet pass logo URL.
     * Google Wallet GenericObject.logo.sourceUri.uri requires a publicly accessible HTTPS URL.
     * Returns null if blank or invalid.
     */
    fun normalizeWalletLogoUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.length > MAX_WALLET_LOGO_URL_LENGTH) return null
        if (trimmed.any { it.isWhitespace() || it.isISOControl() }) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (!uri.userInfo.isNullOrBlank()) return null
        val host = uri.host?.trim().orEmpty()
        if (host.isEmpty() || !host.contains('.') || host.startsWith('.') || host.endsWith('.')) return null
        if (host.equals("localhost", ignoreCase = true)) return null
        return trimmed
    }

    fun isValidWalletLogoUrl(raw: String?): Boolean = normalizeWalletLogoUrl(raw) != null

    /**
     * Resolves the effective GenericObject logo URL for a profile.
     * Prefers the profile's own configured logo URL, falling back to an optional build-level default.
     * Returns null when no valid HTTPS logo URL is configured so Google Wallet keeps its default letter icon.
     */
    fun resolveLogoUrl(
        profile: BusinessCardProfile,
        fallbackLogoUrl: String = ""
    ): String? = normalizeWalletLogoUrl(profile.walletConfig.logoUrl)
        ?: normalizeWalletLogoUrl(fallbackLogoUrl)

    /**
     * Resolves the QR payload embedded inside the Google Wallet Generic Pass.
     * Uses an explicitly approved or published HTTPS hosted card URL when enabled,
     * falling back to a standards-compliant compact vCard 3.0 payload (<= 1024 bytes).
     */
    fun resolveQrPayload(profile: BusinessCardProfile): Pair<String, Boolean> {
        val approvedHostedUrl = profile.walletConfig.approvedHostedUrl.trim()
        val liveHostedUrl = profile.hostedConfig.publicUrl
            .takeIf { profile.hostedConfig.isPublished }
            ?.trim()

        val chosenUrl = when {
            profile.walletConfig.useHostedUrlForQr &&
                approvedHostedUrl.startsWith("https://", ignoreCase = true) -> approvedHostedUrl
            profile.walletConfig.useHostedUrlForQr &&
                !liveHostedUrl.isNullOrBlank() &&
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
     * Builds the unsigned Generic Pass JSON envelope consumed by `PayClient.savePasses(...)`.
     */
    fun buildUnsignedSavePassesPayload(
        profile: BusinessCardProfile,
        issuerId: String,
        classSuffix: String,
        issuerEmail: String = "",
        logoUrl: String = "",
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L
    ): Result<BuiltPassPayload> = runCatching {
        val trimmedIssuerId = issuerId.trim()
        require(isValidIssuerId(trimmedIssuerId)) {
            "Google Wallet issuer configuration is invalid."
        }

        val displayName = profile.fullName.trim().ifEmpty { profile.profileLabel.trim() }
        require(displayName.isNotEmpty()) {
            "Add a name to this business card before saving it to Google Wallet."
        }

        val (qrPayload, isHostedQr) = resolveQrPayload(profile)
        require(qrPayload.isNotBlank()) {
            "This business card does not have enough details to generate a scannable pass QR code."
        }

        val normalizedClassSuffix = resolveClassSuffix(classSuffix)
        val objectSuffix = resolveObjectSuffix(profile)
        val fullClassId = "$trimmedIssuerId.$normalizedClassSuffix"
        val fullObjectId = "$trimmedIssuerId.$objectSuffix"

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
        val effectiveLogoUrl = resolveLogoUrl(profile, logoUrl)

        val genericObject = JSONObject().apply {
            put("id", fullObjectId)
            put("classId", fullClassId)
            put("state", "ACTIVE")
            put("genericType", "GENERIC_TYPE_UNSPECIFIED")
            put("hexBackgroundColor", backgroundHexForAccent(profile.appearance.accent))
            put("cardTitle", localizedString(cardTitleText))
            put("header", localizedString(displayName))
            if (subheaderText.isNotEmpty()) {
                put("subheader", localizedString(subheaderText))
            }
            if (effectiveLogoUrl != null) {
                put(
                    "logo",
                    JSONObject()
                        .put("sourceUri", JSONObject().put("uri", effectiveLogoUrl))
                        .put("contentDescription", localizedString("$cardTitleText logo"))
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

        val resolvedIssuerEmail = issuerEmail.trim().ifEmpty { DEFAULT_ISSUER_EMAIL }
        val unsignedEnvelope = JSONObject().apply {
            put("iss", resolvedIssuerEmail)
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

        BuiltPassPayload(
            unsignedJson = unsignedEnvelope.toString(),
            fullClassId = fullClassId,
            fullObjectId = fullObjectId,
            objectSuffix = objectSuffix,
            qrPayload = qrPayload,
            isHostedQr = isHostedQr,
            logoUrl = effectiveLogoUrl
        )
    }

    fun backgroundHexForAccent(accent: AccentPreset): String = when (accent) {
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
}
