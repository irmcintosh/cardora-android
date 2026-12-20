package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.BuildConfig
import com.example.data.local.CardoraJson
import com.example.data.local.ImageStorageManager
import com.example.model.BusinessCardProfile
import com.example.model.HostedPublishOptions
import com.example.ui.theme.hexString
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed class HostedOperationResult {
    data class Published(val slug: String, val url: String, val publishedAt: Long) : HostedOperationResult()
    data object Unpublished : HostedOperationResult()
    data class NotConfigured(val message: String) : HostedOperationResult()
    data class Error(val message: String) : HostedOperationResult()
}

class HostedProfileService(
    private val context: Context,
    private val imageStorage: ImageStorageManager
) {
    val apiBaseUrl: String
        get() = BuildConfig.CARDORA_API_BASE_URL.trim()

    val hostedDomain: String
        get() = BuildConfig.CARDORA_HOSTED_DOMAIN.trim()

    val isConfigured: Boolean
        get() = apiBaseUrl.startsWith("https://", ignoreCase = true)

    private val api: CardoraBackendApi? by lazy {
        if (!isConfigured) return@lazy null
        val normalizedBase = if (apiBaseUrl.endsWith("/")) apiBaseUrl else "$apiBaseUrl/"
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl(normalizedBase)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(CardoraJson.moshi))
            .build()
            .create(CardoraBackendApi::class.java)
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun publishOrUpdate(
        profile: BusinessCardProfile,
        options: HostedPublishOptions
    ): HostedOperationResult {
        if (!isConfigured) {
            return HostedOperationResult.NotConfigured(
                "Hosted business card publishing requires a configured HTTPS Cardora backend domain. Core local cards, QR codes, and VCF export work completely offline without a backend."
            )
        }
        if (!isNetworkAvailable()) {
            return HostedOperationResult.Error("No internet connection detected. Publishing requires network connectivity.")
        }

        val backend = api ?: return HostedOperationResult.NotConfigured("Hosted backend client is not configured.")
        val request = buildFilteredPayload(profile, options)
        val ownershipProof = deriveOwnershipProof(profile.id)

        return try {
            val response = if (profile.hostedConfig.isPublished && profile.hostedConfig.publicSlug.isNotBlank()) {
                backend.updateHostedCard(ownershipProof, profile.hostedConfig.publicSlug, request)
            } else {
                backend.publishHostedCard(ownershipProof, request)
            }

            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                HostedOperationResult.Published(
                    slug = body.publicSlug,
                    url = body.publicUrl,
                    publishedAt = body.publishedAt
                )
            } else {
                HostedOperationResult.Error("Publishing failed (HTTP ${response.code()}). Verify your backend endpoint and ownership configuration.")
            }
        } catch (e: Exception) {
            HostedOperationResult.Error("Unable to reach hosted card service: ${e.localizedMessage ?: "Network error"}")
        }
    }

    suspend fun unpublish(profile: BusinessCardProfile): HostedOperationResult {
        if (!isConfigured) {
            return HostedOperationResult.NotConfigured(
                "Hosted backend is not configured. No remote profile exists to unpublish."
            )
        }
        if (!isNetworkAvailable()) {
            return HostedOperationResult.Error("No internet connection detected. Unpublishing requires network connectivity.")
        }
        val slug = profile.hostedConfig.publicSlug
        if (slug.isBlank()) {
            return HostedOperationResult.Unpublished
        }
        val backend = api ?: return HostedOperationResult.NotConfigured("Hosted backend client is not configured.")
        return try {
            val response = backend.unpublishHostedCard(deriveOwnershipProof(profile.id), slug)
            if (response.isSuccessful) {
                HostedOperationResult.Unpublished
            } else {
                HostedOperationResult.Error("Could not unpublish profile (HTTP ${response.code()}).")
            }
        } catch (e: Exception) {
            HostedOperationResult.Error("Network error while unpublishing: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    private suspend fun buildFilteredPayload(
        profile: BusinessCardProfile,
        options: HostedPublishOptions
    ): HostedPublishRequest {
        return HostedPublishRequest(
            profileId = profile.id,
            fullName = profile.fullName.ifBlank { profile.effectiveLabel },
            title = if (options.includeTitleAndOrg) profile.title.takeIf { it.isNotBlank() } else null,
            organization = if (options.includeTitleAndOrg) profile.organization.takeIf { it.isNotBlank() } else null,
            department = if (options.includeTitleAndOrg) profile.department.takeIf { it.isNotBlank() } else null,
            bio = if (options.includeBio) profile.bio.takeIf { it.isNotBlank() } else null,
            phones = if (options.includePhones) {
                profile.validPhones.map { mapOf("label" to it.displayLabel, "number" to it.formattedNumber) }
            } else emptyList(),
            emails = if (options.includeEmails) {
                profile.validEmails.map { mapOf("label" to it.displayLabel, "address" to it.address.trim()) }
            } else emptyList(),
            location = if (options.includeLocation && profile.address.hasAnyValue) {
                profile.address.formattedAddress
            } else null,
            websites = if (options.includeWebsites) {
                profile.validWebsites.map { mapOf("label" to it.displayLabel, "url" to it.normalizedUrl) }
            } else emptyList(),
            socialLinks = if (options.includeSocials) {
                profile.validSocials.map { mapOf("platform" to it.displayPlatform, "url" to it.resolvedUrl) }
            } else emptyList(),
            customFields = if (options.includeCustomFields) {
                profile.validCustomFields.map { mapOf("label" to it.label, "value" to it.value) }
            } else emptyList(),
            cardStyle = profile.appearance.style.name,
            accentColorHex = profile.appearance.accent.hexString(),
            photoBase64 = if (options.includePhoto) imageStorage.encodeImageToBase64(profile.photoPath) else null,
            coverBase64 = if (options.includeCover) imageStorage.encodeImageToBase64(profile.coverPath) else null
        )
    }

    private fun deriveOwnershipProof(profileId: String): String {
        val raw = "cardora-owner:$profileId"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
