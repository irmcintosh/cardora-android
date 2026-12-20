package com.example.domain

import com.example.model.BusinessCardProfile
import com.example.model.ContactLabel
import com.example.model.CustomShareSelection
import java.nio.charset.StandardCharsets

object VCardGenerator {

    /**
     * Generates a standards-compatible vCard 3.0 payload (widely supported across
     * Android Contacts, iOS Contacts, Outlook, and Apple/Google camera QR scanners)
     * with UTF-8 charset support, proper escaping, and CRLF line endings.
     */
    fun generateFullVCard(profile: BusinessCardProfile): String {
        val lines = mutableListOf<String>()
        lines += "BEGIN:VCARD"
        lines += "VERSION:3.0"

        // Structured Name: Family;Given;Additional;Prefix;Suffix
        val structuredN = listOf(
            escapeValue(profile.lastName.trim()),
            escapeValue(profile.firstName.trim()),
            escapeValue(profile.middleName.trim()),
            escapeValue(profile.namePrefix.trim()),
            escapeValue(profile.nameSuffix.trim())
        ).joinToString(";")
        lines += foldLine("N;CHARSET=UTF-8:$structuredN")
        lines += foldLine("FN;CHARSET=UTF-8:${escapeValue(profile.fullName.ifBlank { profile.effectiveLabel })}")

        if (profile.organization.isNotBlank() || profile.department.isNotBlank()) {
            val orgValue = if (profile.department.isNotBlank()) {
                "${escapeValue(profile.organization.trim())};${escapeValue(profile.department.trim())}"
            } else {
                escapeValue(profile.organization.trim())
            }
            lines += foldLine("ORG;CHARSET=UTF-8:$orgValue")
        }

        if (profile.title.isNotBlank()) {
            lines += foldLine("TITLE;CHARSET=UTF-8:${escapeValue(profile.title.trim())}")
        }

        profile.validPhones.forEach { phone ->
            val typeParam = when (phone.label) {
                ContactLabel.MOBILE -> "CELL,VOICE"
                ContactLabel.WORK -> "WORK,VOICE"
                ContactLabel.HOME -> "HOME,VOICE"
                ContactLabel.PERSONAL -> "HOME,VOICE"
                ContactLabel.OTHER, ContactLabel.CUSTOM -> "VOICE"
            }
            lines += foldLine("TEL;TYPE=$typeParam:${phone.formattedNumber}")
        }

        profile.validEmails.forEach { email ->
            val typeParam = when (email.label) {
                ContactLabel.WORK -> "WORK,INTERNET"
                ContactLabel.HOME, ContactLabel.PERSONAL -> "HOME,INTERNET"
                else -> "INTERNET"
            }
            lines += foldLine("EMAIL;TYPE=$typeParam:${escapeValue(email.address.trim())}")
        }

        if (profile.address.hasAnyValue) {
            val adr = profile.address
            val streetVal = adr.street.trim()
            val cityVal = adr.city.trim().ifEmpty {
                if (streetVal.isEmpty() && adr.stateProvince.isBlank() && adr.country.isBlank()) {
                    adr.generalLocation.trim()
                } else ""
            }
            val structuredAdr = listOf(
                "",
                "",
                escapeValue(streetVal),
                escapeValue(cityVal),
                escapeValue(adr.stateProvince.trim()),
                escapeValue(adr.postalCode.trim()),
                escapeValue(adr.country.trim())
            ).joinToString(";")
            lines += foldLine("ADR;TYPE=WORK;CHARSET=UTF-8:$structuredAdr")
        }

        profile.validWebsites.forEach { site ->
            lines += foldLine("URL:${escapeValue(site.normalizedUrl)}")
        }

        profile.validSocials.forEach { social ->
            val platformKey = social.displayPlatform.uppercase().replace(Regex("[^A-Z0-9]"), "")
            lines += foldLine("X-SOCIALPROFILE;TYPE=$platformKey:${escapeValue(social.resolvedUrl)}")
        }

        val noteParts = mutableListOf<String>()
        if (profile.bio.isNotBlank()) {
            noteParts += profile.bio.trim()
        }
        profile.validCustomFields.forEach { field ->
            noteParts += "${field.label.trim()}: ${field.value.trim()}"
        }
        if (noteParts.isNotEmpty()) {
            lines += foldLine("NOTE;CHARSET=UTF-8:${escapeValue(noteParts.joinToString("\n"))}")
        }

        lines += "END:VCARD"
        return lines.joinToString("\r\n") + "\r\n"
    }

    /**
     * Generates a selective vCard containing ONLY the full name (mandatory)
     * plus explicitly selected optional title, organization, phones, and emails.
     * Never includes unselected fields, addresses, social profiles, or custom fields.
     */
    fun generateCustomShareVCard(
        profile: BusinessCardProfile,
        selection: CustomShareSelection
    ): String {
        val lines = mutableListOf<String>()
        lines += "BEGIN:VCARD"
        lines += "VERSION:3.0"

        val structuredN = listOf(
            escapeValue(profile.lastName.trim()),
            escapeValue(profile.firstName.trim()),
            escapeValue(profile.middleName.trim()),
            escapeValue(profile.namePrefix.trim()),
            escapeValue(profile.nameSuffix.trim())
        ).joinToString(";")
        lines += foldLine("N;CHARSET=UTF-8:$structuredN")
        lines += foldLine("FN;CHARSET=UTF-8:${escapeValue(profile.fullName.ifBlank { profile.effectiveLabel })}")

        if (selection.includeOrganization && profile.organization.isNotBlank()) {
            lines += foldLine("ORG;CHARSET=UTF-8:${escapeValue(profile.organization.trim())}")
        }

        if (selection.includeTitle && profile.title.isNotBlank()) {
            lines += foldLine("TITLE;CHARSET=UTF-8:${escapeValue(profile.title.trim())}")
        }

        val selectedPhoneSet = selection.selectedPhoneIds.toSet()
        profile.validPhones.filter { it.id in selectedPhoneSet }.forEach { phone ->
            val typeParam = when (phone.label) {
                ContactLabel.MOBILE -> "CELL,VOICE"
                ContactLabel.WORK -> "WORK,VOICE"
                ContactLabel.HOME, ContactLabel.PERSONAL -> "HOME,VOICE"
                else -> "VOICE"
            }
            lines += foldLine("TEL;TYPE=$typeParam:${phone.formattedNumber}")
        }

        val selectedEmailSet = selection.selectedEmailIds.toSet()
        profile.validEmails.filter { it.id in selectedEmailSet }.forEach { email ->
            val typeParam = when (email.label) {
                ContactLabel.WORK -> "WORK,INTERNET"
                ContactLabel.HOME, ContactLabel.PERSONAL -> "HOME,INTERNET"
                else -> "INTERNET"
            }
            lines += foldLine("EMAIL;TYPE=$typeParam:${escapeValue(email.address.trim())}")
        }

        lines += "END:VCARD"
        return lines.joinToString("\r\n") + "\r\n"
    }

    fun buildSuggestedFileName(profile: BusinessCardProfile, isCustomShare: Boolean = false): String {
        val baseName = profile.fullName.ifBlank { profile.effectiveLabel }
            .replace(Regex("[^\\p{L}\\p{N}\\s_-]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .ifEmpty { "Cardora_Contact" }
            .take(48)
        val suffix = if (isCustomShare) "_Selected" else ""
        return "$baseName$suffix.vcf"
    }

    fun escapeValue(input: String): String {
        return input
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
            .replace("\r", "\\n")
    }

    /**
     * Folds lines exceeding 75 octets per RFC 2425 / RFC 6350 while never splitting UTF-8 code points.
     */
    private fun foldLine(line: String): String {
        val maxOctets = 75
        if (line.toByteArray(StandardCharsets.UTF_8).size <= maxOctets) return line

        val result = StringBuilder()
        var currentLineBytes = 0
        var isFirstLine = true

        for (ch in line) {
            val charBytes = ch.toString().toByteArray(StandardCharsets.UTF_8).size
            val limit = if (isFirstLine) maxOctets else maxOctets - 1
            if (currentLineBytes + charBytes > limit && currentLineBytes > 0) {
                result.append("\r\n ")
                currentLineBytes = 0
                isFirstLine = false
            }
            result.append(ch)
            currentLineBytes += charBytes
        }
        return result.toString()
    }
}
