package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.BusinessCardProfile

@Entity(tableName = "business_card_profiles")
data class CardProfileEntity(
    @PrimaryKey val id: String,
    val profileLabel: String,
    val payloadJson: String,
    val createdAt: Long,
    val updatedAt: Long
) {
    fun toDomain(): BusinessCardProfile? =
        runCatching { CardoraJson.fromJson<BusinessCardProfile>(payloadJson) }.getOrNull()

    companion object {
        fun fromDomain(profile: BusinessCardProfile): CardProfileEntity =
            CardProfileEntity(
                id = profile.id,
                profileLabel = profile.effectiveLabel,
                payloadJson = CardoraJson.toJson(profile),
                createdAt = profile.createdAt,
                updatedAt = profile.updatedAt
            )
    }
}
