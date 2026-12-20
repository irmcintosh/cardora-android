package com.example.domain

import com.example.model.AccentPreset
import com.example.model.AddressInfo
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CardStyle
import com.example.model.ContactLabel
import com.example.model.CustomFieldEntry
import com.example.model.EmailEntry
import com.example.model.PhoneEntry
import com.example.model.SocialLinkEntry
import com.example.model.SocialPlatform
import com.example.model.WebsiteEntry

object DemoProfileFactory {
    /**
     * Optional demonstration profile ONLY created if the user explicitly opts in.
     * Clearly marked as sample data (`isDemoData = true`).
     */
    fun createSampleProfile(): BusinessCardProfile {
        return BusinessCardProfile(
            profileLabel = "Sample Executive Card (Demo)",
            isDemoData = true,
            firstName = "Elena",
            lastName = "Vance",
            title = "Principal Product Architect",
            organization = "Meridian Systems",
            department = "Digital Identity",
            bio = "Sample demonstration profile. Replace or delete anytime—designed to showcase Cardora's layouts, QR sharing, vCard export, and Google Wallet preview.",
            phones = listOf(
                PhoneEntry(
                    label = ContactLabel.WORK,
                    countryCode = "+1",
                    number = "(415) 555-0194"
                ),
                PhoneEntry(
                    label = ContactLabel.MOBILE,
                    countryCode = "+1",
                    number = "(415) 555-0148"
                )
            ),
            emails = listOf(
                EmailEntry(
                    label = ContactLabel.WORK,
                    address = "elena.vance@example.com"
                )
            ),
            address = AddressInfo(
                city = "San Francisco",
                stateProvince = "CA",
                country = "United States",
                generalLocation = "San Francisco Bay Area"
            ),
            websites = listOf(
                WebsiteEntry(label = "Company Website", url = "https://meridian.example"),
                WebsiteEntry(label = "Portfolio", url = "https://elenavance.example")
            ),
            socialLinks = listOf(
                SocialLinkEntry(platform = SocialPlatform.LINKEDIN, handleOrUrl = "elena-vance-demo"),
                SocialLinkEntry(platform = SocialPlatform.GITHUB, handleOrUrl = "elenavance-demo")
            ),
            customFields = listOf(
                CustomFieldEntry(label = "Office Hours", value = "Tue & Thu · 10:00–12:00 PT"),
                CustomFieldEntry(label = "Pronouns", value = "She / Her")
            ),
            appearance = CardAppearance(
                style = CardStyle.HORIZON,
                accent = AccentPreset.SAPPHIRE
            )
        )
    }
}
