package com.example.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

data class HostedPublishRequest(
    val profileId: String,
    val fullName: String,
    val title: String?,
    val organization: String?,
    val department: String?,
    val bio: String?,
    val phones: List<Map<String, String>>,
    val emails: List<Map<String, String>>,
    val location: String?,
    val websites: List<Map<String, String>>,
    val socialLinks: List<Map<String, String>>,
    val customFields: List<Map<String, String>>,
    val cardStyle: String,
    val accentColorHex: String,
    val photoBase64: String?,
    val coverBase64: String?
)

data class HostedPublishResponse(
    val publicSlug: String,
    val publicUrl: String,
    val publishedAt: Long
)

data class WalletPassRequest(
    val passObjectId: String,
    val displayName: String,
    val title: String?,
    val organization: String?,
    val department: String? = null,
    val profileLabel: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val website: String? = null,
    val accentHex: String,
    val qrPayload: String,
    val hostedCardUrl: String?,
    val heroImageUrl: String?
)

data class WalletPassResponse(
    val passObjectId: String,
    val saveJwt: String,
    val saveUrl: String?,
    val updatedAt: Long
)

interface CardoraBackendApi {
    @POST("api/v1/hosted-cards")
    suspend fun publishHostedCard(
        @Header("X-Cardora-Ownership-Proof") ownershipProof: String,
        @Body request: HostedPublishRequest
    ): Response<HostedPublishResponse>

    @PUT("api/v1/hosted-cards/{slug}")
    suspend fun updateHostedCard(
        @Header("X-Cardora-Ownership-Proof") ownershipProof: String,
        @Path("slug") slug: String,
        @Body request: HostedPublishRequest
    ): Response<HostedPublishResponse>

    @DELETE("api/v1/hosted-cards/{slug}")
    suspend fun unpublishHostedCard(
        @Header("X-Cardora-Ownership-Proof") ownershipProof: String,
        @Path("slug") slug: String
    ): Response<Unit>

    @POST("api/v1/wallet/passes")
    suspend fun createOrSignWalletPass(
        @Header("X-Cardora-Ownership-Proof") ownershipProof: String,
        @Body request: WalletPassRequest
    ): Response<WalletPassResponse>

    @PUT("api/v1/wallet/passes/{objectId}")
    suspend fun updateWalletPass(
        @Header("X-Cardora-Ownership-Proof") ownershipProof: String,
        @Path("objectId") objectId: String,
        @Body request: WalletPassRequest
    ): Response<WalletPassResponse>
}
