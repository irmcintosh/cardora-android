package com.example

import com.example.domain.ProfileValidator
import com.example.domain.VCardGenerator
import com.example.model.AddressInfo
import com.example.model.BusinessCardProfile
import com.example.model.ContactLabel
import com.example.model.CustomFieldEntry
import com.example.model.CustomShareSelection
import com.example.model.EmailEntry
import com.example.model.PhoneEntry
import com.example.model.SocialLinkEntry
import com.example.model.SocialPlatform
import com.example.model.WebsiteEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardoraCoreUnitTest {

    @Test
    fun `full name supports prefixes suffixes and international unicode characters`() {
        val profile = BusinessCardProfile(
            namePrefix = "Dr.",
            firstName = "José",
            middleName = "María",
            lastName = "Núñez-田中",
            nameSuffix = "PhD"
        )
        assertEquals("Dr. José María Núñez-田中 PhD", profile.fullName)
        assertEquals("JN", profile.initials)
    }

    @Test
    fun `validator accepts valid international phones emails and urls and rejects invalid ones`() {
        assertTrue(ProfileValidator.isValidEmail("ana.silva@empresa.co.jp"))
        assertFalse(ProfileValidator.isValidEmail("not-an-email"))
        assertTrue(ProfileValidator.isValidPhone("+44 20 7946 0958"))
        assertFalse(ProfileValidator.isValidPhone("12"))
        assertTrue(ProfileValidator.isValidUrl("cardora.example/profile"))
        assertFalse(ProfileValidator.isValidUrl("not a url"))
    }

    @Test
    fun `full vCard contains structured fields and custom share excludes unselected data`() {
        val workPhone = PhoneEntry(id = "p1", label = ContactLabel.WORK, countryCode = "+1", number = "415-555-0101")
        val mobilePhone = PhoneEntry(id = "p2", label = ContactLabel.MOBILE, countryCode = "+1", number = "415-555-0199")
        val workEmail = EmailEntry(id = "e1", label = ContactLabel.WORK, address = "alex@company.example")
        val personalEmail = EmailEntry(id = "e2", label = ContactLabel.PERSONAL, address = "alex@home.example")

        val profile = BusinessCardProfile(
            firstName = "Alex",
            lastName = "Rivera",
            title = "Principal Engineer",
            organization = "Northstar Labs",
            phones = listOf(workPhone, mobilePhone),
            emails = listOf(workEmail, personalEmail),
            address = AddressInfo(street = "100 Market St", city = "San Francisco", country = "USA"),
            websites = listOf(WebsiteEntry(label = "Portfolio", url = "https://alex.example")),
            socialLinks = listOf(SocialLinkEntry(platform = SocialPlatform.GITHUB, handleOrUrl = "alexrivera")),
            customFields = listOf(CustomFieldEntry(label = "Certification", value = "CISSP"))
        )

        val fullVcf = VCardGenerator.generateFullVCard(profile)
        assertTrue(fullVcf.contains("BEGIN:VCARD"))
        assertTrue(fullVcf.contains("FN;CHARSET=UTF-8:Alex Rivera"))
        assertTrue(fullVcf.contains("415-555-0101"))
        assertTrue(fullVcf.contains("415-555-0199"))
        assertTrue(fullVcf.contains("100 Market St"))
        assertTrue(fullVcf.contains("CISSP"))
        assertTrue(fullVcf.contains("END:VCARD"))

        val customSelection = CustomShareSelection(
            includeTitle = true,
            includeOrganization = false,
            selectedPhoneIds = listOf("p1"),
            selectedEmailIds = listOf("e1")
        )
        val customVcf = VCardGenerator.generateCustomShareVCard(profile, customSelection)
        assertTrue(customVcf.contains("FN;CHARSET=UTF-8:Alex Rivera"))
        assertTrue(customVcf.contains("TITLE;CHARSET=UTF-8:Principal Engineer"))
        assertFalse(customVcf.contains("Northstar Labs"))
        assertTrue(customVcf.contains("415-555-0101"))
        assertFalse(customVcf.contains("415-555-0199"))
        assertTrue(customVcf.contains("alex@company.example"))
        assertFalse(customVcf.contains("alex@home.example"))
        assertFalse(customVcf.contains("100 Market St"))
        assertFalse(customVcf.contains("CISSP"))
        assertFalse(customVcf.contains("github.com"))

        val fileName = VCardGenerator.buildSuggestedFileName(profile, isCustomShare = true)
        assertEquals("Alex_Rivera_Selected.vcf", fileName)
    }
}
