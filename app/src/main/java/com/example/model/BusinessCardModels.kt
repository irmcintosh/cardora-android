package com.example.model

import java.util.UUID

enum class AppThemeMode(val displayName: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

enum class AccentPreset(val displayName: String) {
    SAPPHIRE("Sapphire"),
    JADE("Jade"),
    AMETHYST("Amethyst"),
    CHAMPAGNE("Champagne"),
    TITANIUM("Titanium"),
    GRAPHITE("Graphite"),
    RUBY("Ruby"),
    COPPER("Copper"),
    ROSE("Rose"),
    OCEAN("Ocean"),
    EMERALD("Emerald"),
    INDIGO("Indigo");

    companion object {
        fun fromIdentifier(raw: String?): AccentPreset {
            if (raw.isNullOrBlank()) return SAPPHIRE
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: SAPPHIRE
        }
    }
}

enum class CardStyle(
    val displayName: String,
    val subtitle: String
) {
    CLASSIC("Classic", "Balanced cover, avatar & organized contact sections"),
    MINIMAL("Minimal", "Focused identity with up to 4 selected sections"),
    PROFESSIONAL("Professional", "Structured corporate panels with crisp hierarchy"),
    MODERN("Modern", "Expressive hierarchy with interactive action tiles"),
    EXECUTIVE("Executive", "Refined serif typography & understated luxury"),
    EDITORIAL("Editorial", "Magazine composition with asymmetric balance"),
    HORIZON("Horizon", "Immersive full-bleed cover with layered identity")
}

enum class MinimalSection(val displayName: String) {
    TITLE_ORG("Title & Organization"),
    BIO("Biography"),
    PHONES("Phone Numbers"),
    EMAILS("Email Addresses"),
    LOCATION("Location & Address"),
    WEBSITES("Websites"),
    SOCIALS("Social Profiles"),
    CUSTOM_FIELDS("Custom Fields")
}

enum class ContactLabel(val displayName: String) {
    MOBILE("Mobile"),
    WORK("Work"),
    HOME("Home"),
    PERSONAL("Personal"),
    OTHER("Other"),
    CUSTOM("Custom")
}

enum class SocialPlatform(
    val displayName: String,
    val baseUrlHint: String
) {
    LINKEDIN("LinkedIn", "https://linkedin.com/in/"),
    GITHUB("GitHub", "https://github.com/"),
    FACEBOOK("Facebook", "https://facebook.com/"),
    INSTAGRAM("Instagram", "https://instagram.com/"),
    X("X", "https://x.com/"),
    YOUTUBE("YouTube", "https://youtube.com/@"),
    TIKTOK("TikTok", "https://tiktok.com/@"),
    THREADS("Threads", "https://threads.net/@"),
    BLUESKY("Bluesky", "https://bsky.app/profile/"),
    MASTODON("Mastodon", "https://mastodon.social/@"),
    OTHER("Custom Platform", "https://")
}

data class CountryCallingCode(
    val iso: String,
    val countryName: String,
    val dialCode: String
)

object CountryCallingCodes {
    val all: List<CountryCallingCode> = listOf(
        CountryCallingCode("US", "United States", "+1"),
        CountryCallingCode("CA", "Canada", "+1"),
        CountryCallingCode("GB", "United Kingdom", "+44"),
        CountryCallingCode("AU", "Australia", "+61"),
        CountryCallingCode("DE", "Germany", "+49"),
        CountryCallingCode("FR", "France", "+33"),
        CountryCallingCode("JP", "Japan", "+81"),
        CountryCallingCode("IN", "India", "+91"),
        CountryCallingCode("SG", "Singapore", "+65"),
        CountryCallingCode("NL", "Netherlands", "+31"),
        CountryCallingCode("CH", "Switzerland", "+41"),
        CountryCallingCode("SE", "Sweden", "+46"),
        CountryCallingCode("ES", "Spain", "+34"),
        CountryCallingCode("IT", "Italy", "+39"),
        CountryCallingCode("BR", "Brazil", "+55"),
        CountryCallingCode("MX", "Mexico", "+52"),
        CountryCallingCode("KR", "South Korea", "+82"),
        CountryCallingCode("CN", "China", "+86"),
        CountryCallingCode("AE", "United Arab Emirates", "+971"),
        CountryCallingCode("IE", "Ireland", "+353"),
        CountryCallingCode("NZ", "New Zealand", "+64"),
        CountryCallingCode("ZA", "South Africa", "+27"),
        CountryCallingCode("IL", "Israel", "+972"),
        CountryCallingCode("PL", "Poland", "+48"),
        CountryCallingCode("PT", "Portugal", "+351"),
        CountryCallingCode("BE", "Belgium", "+32"),
        CountryCallingCode("AT", "Austria", "+43"),
        CountryCallingCode("NO", "Norway", "+47"),
        CountryCallingCode("DK", "Denmark", "+45"),
        CountryCallingCode("FI", "Finland", "+358"),
        CountryCallingCode("HK", "Hong Kong", "+852"),
        CountryCallingCode("TW", "Taiwan", "+886"),
        CountryCallingCode("PH", "Philippines", "+63"),
        CountryCallingCode("ID", "Indonesia", "+62"),
        CountryCallingCode("MY", "Malaysia", "+60"),
        CountryCallingCode("AR", "Argentina", "+54"),
        CountryCallingCode("CL", "Chile", "+56"),
        CountryCallingCode("CO", "Colombia", "+57"),
        CountryCallingCode("NG", "Nigeria", "+234"),
        CountryCallingCode("KE", "Kenya", "+254"),
        CountryCallingCode("SA", "Saudi Arabia", "+966"),
        CountryCallingCode("TR", "Turkey", "+90"),
        CountryCallingCode("UA", "Ukraine", "+380"),
        CountryCallingCode("CZ", "Czechia", "+420")
    )
}

data class PhoneEntry(
    val id: String = UUID.randomUUID().toString(),
    val label: ContactLabel = ContactLabel.WORK,
    val customLabel: String = "",
    val countryCode: String = "+1",
    val number: String = ""
) {
    val displayLabel: String
        get() = if (label == ContactLabel.CUSTOM && customLabel.isNotBlank()) customLabel.trim() else label.displayName

    val formattedNumber: String
        get() {
            val cleaned = number.trim()
            if (cleaned.isEmpty()) return ""
            return if (cleaned.startsWith("+")) cleaned else "${countryCode.trim()} $cleaned".trim()
        }

    val dialableNumber: String
        get() {
            val raw = formattedNumber
            val hasPlus = raw.startsWith("+")
            val digits = raw.filter { it.isDigit() }
            return if (hasPlus) "+$digits" else digits
        }
}

data class EmailEntry(
    val id: String = UUID.randomUUID().toString(),
    val label: ContactLabel = ContactLabel.WORK,
    val customLabel: String = "",
    val address: String = ""
) {
    val displayLabel: String
        get() = if (label == ContactLabel.CUSTOM && customLabel.isNotBlank()) customLabel.trim() else label.displayName
}

data class AddressInfo(
    val street: String = "",
    val city: String = "",
    val stateProvince: String = "",
    val postalCode: String = "",
    val country: String = "",
    val generalLocation: String = ""
) {
    val hasAnyValue: Boolean
        get() = listOf(street, city, stateProvince, postalCode, country, generalLocation).any { it.isNotBlank() }

    val formattedAddress: String
        get() {
            val parts = mutableListOf<String>()
            if (street.isNotBlank()) parts += street.trim()
            val cityStateZip = listOf(
                city.trim(),
                listOf(stateProvince.trim(), postalCode.trim()).filter { it.isNotEmpty() }.joinToString(" ")
            ).filter { it.isNotEmpty() }.joinToString(", ")
            if (cityStateZip.isNotEmpty()) parts += cityStateZip
            if (country.isNotBlank()) parts += country.trim()
            return if (parts.isNotEmpty()) parts.joinToString("\n") else generalLocation.trim()
        }

    val singleLineLocation: String
        get() {
            if (generalLocation.isNotBlank() && street.isBlank() && city.isBlank()) {
                return generalLocation.trim()
            }
            val compact = listOf(city.trim(), stateProvince.trim(), country.trim()).filter { it.isNotEmpty() }
            return when {
                compact.isNotEmpty() -> compact.joinToString(", ")
                generalLocation.isNotBlank() -> generalLocation.trim()
                else -> formattedAddress.replace("\n", ", ")
            }
        }
}

data class WebsiteEntry(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Website",
    val url: String = ""
) {
    val displayLabel: String
        get() = label.trim().ifEmpty { "Website" }

    val normalizedUrl: String
        get() {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return ""
            return if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) trimmed else "https://$trimmed"
        }
}

data class SocialLinkEntry(
    val id: String = UUID.randomUUID().toString(),
    val platform: SocialPlatform = SocialPlatform.LINKEDIN,
    val customPlatformName: String = "",
    val handleOrUrl: String = ""
) {
    val displayPlatform: String
        get() = if (platform == SocialPlatform.OTHER && customPlatformName.isNotBlank()) {
            customPlatformName.trim()
        } else {
            platform.displayName
        }

    val resolvedUrl: String
        get() {
            val trimmed = handleOrUrl.trim()
            if (trimmed.isEmpty()) return ""
            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                return trimmed
            }
            val cleanedHandle = trimmed.removePrefix("@")
            return when (platform) {
                SocialPlatform.OTHER -> "https://$trimmed"
                else -> "${platform.baseUrlHint}$cleanedHandle"
            }
        }
}

data class CustomFieldEntry(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "",
    val value: String = ""
)

data class CardAppearance(
    val style: CardStyle = CardStyle.CLASSIC,
    val accent: AccentPreset = AccentPreset.SAPPHIRE,
    val minimalSections: List<MinimalSection> = listOf(
        MinimalSection.TITLE_ORG,
        MinimalSection.PHONES,
        MinimalSection.EMAILS,
        MinimalSection.WEBSITES
    )
) {
    companion object {
        const val MAX_MINIMAL_SECTIONS = 4
    }
}

data class CustomShareSelection(
    val includeTitle: Boolean = true,
    val includeOrganization: Boolean = true,
    val selectedPhoneIds: List<String> = emptyList(),
    val selectedEmailIds: List<String> = emptyList(),
    val hasSavedPreference: Boolean = false
)

/**
 * Legacy hosted-card model fields retained solely so existing Room profiles
 * and older Cardora backups (including SHA-256 checksums) deserialize cleanly.
 * Hosted Business Card functionality has been removed (HOST-01).
 */
data class HostedPublishOptions(
    val includeTitleAndOrg: Boolean = true,
    val includeBio: Boolean = true,
    val includePhones: Boolean = true,
    val includeEmails: Boolean = true,
    val includeLocation: Boolean = false,
    val includeWebsites: Boolean = true,
    val includeSocials: Boolean = true,
    val includeCustomFields: Boolean = false,
    val includePhoto: Boolean = true,
    val includeCover: Boolean = true
)

/**
 * Legacy hosted-card metadata retained solely for stored-profile and backup compatibility.
 */
data class HostedProfileConfig(
    val isPublished: Boolean = false,
    val publicSlug: String = "",
    val publicUrl: String = "",
    val publishedAt: Long? = null,
    val publishOptions: HostedPublishOptions = HostedPublishOptions()
)

data class WalletPassConfig(
    val passObjectId: String = "",
    val isIssued: Boolean = false,
    // Legacy fields retained solely for stored-profile and backup checksum compatibility (unused for QR generation)
    val approvedHostedUrl: String = "",
    val useHostedUrlForQr: Boolean = true,
    val lastUpdatedAt: Long? = null,
    val logoUrl: String? = null
)

data class BusinessCardProfile(
    val id: String = UUID.randomUUID().toString(),
    val profileLabel: String = "",
    val isDemoData: Boolean = false,
    val namePrefix: String = "",
    val firstName: String = "",
    val middleName: String = "",
    val lastName: String = "",
    val nameSuffix: String = "",
    val title: String = "",
    val organization: String = "",
    val department: String = "",
    val bio: String = "",
    val photoPath: String? = null,
    val coverPath: String? = null,
    val phones: List<PhoneEntry> = emptyList(),
    val emails: List<EmailEntry> = emptyList(),
    val address: AddressInfo = AddressInfo(),
    val websites: List<WebsiteEntry> = emptyList(),
    val socialLinks: List<SocialLinkEntry> = emptyList(),
    val customFields: List<CustomFieldEntry> = emptyList(),
    val appearance: CardAppearance = CardAppearance(),
    val customShareSelection: CustomShareSelection = CustomShareSelection(),
    val hostedConfig: HostedProfileConfig = HostedProfileConfig(),
    val walletConfig: WalletPassConfig = WalletPassConfig(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val fullName: String
        get() = listOf(namePrefix, firstName, middleName, lastName, nameSuffix)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")

    val effectiveLabel: String
        get() = profileLabel.trim().ifEmpty { fullName.ifEmpty { "Untitled Card" } }

    val initials: String
        get() {
            val first = firstName.trim().firstOrNull()
            val last = lastName.trim().firstOrNull()
            return when {
                first != null && last != null -> "${first.uppercaseChar()}${last.uppercaseChar()}"
                first != null -> first.uppercaseChar().toString()
                fullName.isNotBlank() -> fullName.take(2).uppercase()
                else -> "C"
            }
        }

    val titleInitials: String
        get() {
            val words = title.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            return when {
                words.size >= 2 -> words.take(3).map { it.first().uppercaseChar() }.joinToString("")
                words.size == 1 -> words.first().take(3).uppercase()
                else -> ""
            }
        }

    val organizationLine: String
        get() = listOf(department.trim(), organization.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" · ")

    val stableWalletPassId: String
        get() = walletConfig.passObjectId.ifBlank { "cardora_pass_${id.replace("-", "")}" }

    val validPhones: List<PhoneEntry>
        get() = phones.filter { it.number.isNotBlank() }

    val validEmails: List<EmailEntry>
        get() = emails.filter { it.address.isNotBlank() }

    val validWebsites: List<WebsiteEntry>
        get() = websites.filter { it.url.isNotBlank() }

    val validSocials: List<SocialLinkEntry>
        get() = socialLinks.filter { it.handleOrUrl.isNotBlank() }

    val validCustomFields: List<CustomFieldEntry>
        get() = customFields.filter { it.label.isNotBlank() && it.value.isNotBlank() }
}
