package com.example.domain

import com.example.model.BusinessCardProfile
import com.example.model.EmailEntry
import com.example.model.PhoneEntry
import com.example.model.SocialLinkEntry
import com.example.model.WebsiteEntry

data class ValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList()
)

object ProfileValidator {
    // Supports Unicode local/domain names while catching obvious malformed addresses
    private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$")
    // Supports international formats: optional +, digits, spaces, hyphens, parentheses, dots, ext
    private val PHONE_ALLOWED_CHARS = Regex("^[+0-9()\\s.\\-xX#*]+$")

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.length > 254) return false
        return EMAIL_REGEX.matches(trimmed)
    }

    fun isValidPhone(phone: String): Boolean {
        val trimmed = phone.trim()
        if (trimmed.isEmpty()) return true
        val digits = trimmed.count { it.isDigit() }
        return digits in 4..20 && PHONE_ALLOWED_CHARS.matches(trimmed)
    }

    fun isValidUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return true
        val candidate = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) trimmed else "https://$trimmed"
        return runCatching {
            val uri = java.net.URI(candidate)
            val host = uri.host
            !host.isNullOrBlank() && host.contains('.') && !host.startsWith(".") && !host.endsWith(".")
        }.getOrDefault(false)
    }

    fun validateProfile(profile: BusinessCardProfile): ValidationResult {
        val errors = mutableListOf<String>()

        if (profile.firstName.isBlank() && profile.lastName.isBlank()) {
            errors += "Please enter at least a first name or last name."
        }

        profile.phones.forEachIndexed { idx, phone: PhoneEntry ->
            if (phone.number.isNotBlank() && !isValidPhone(phone.formattedNumber)) {
                errors += "Phone #${idx + 1} (${phone.number}) does not appear to be a valid telephone number."
            }
        }

        profile.emails.forEachIndexed { idx, email: EmailEntry ->
            if (email.address.isNotBlank() && !isValidEmail(email.address)) {
                errors += "Email #${idx + 1} (${email.address}) is not a valid email address."
            }
        }

        profile.websites.forEachIndexed { idx, site: WebsiteEntry ->
            if (site.url.isNotBlank() && !isValidUrl(site.url)) {
                errors += "Website #${idx + 1} (${site.url}) is not a valid URL."
            }
        }

        profile.socialLinks.forEachIndexed { idx, social: SocialLinkEntry ->
            if (social.handleOrUrl.isNotBlank() && !isValidUrl(social.resolvedUrl)) {
                errors += "Social link #${idx + 1} (${social.displayPlatform}) has an invalid handle or URL."
            }
        }

        return ValidationResult(isValid = errors.isEmpty(), errors = errors)
    }
}
