package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.model.AccentPreset
import com.example.model.AppThemeMode
import com.example.model.BusinessCardProfile
import com.example.model.CardAppearance
import com.example.model.CardStyle
import com.example.ui.screens.CardDetailScreen
import com.example.ui.screens.MyCardsScreen
import com.example.ui.theme.CardoraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProfilesWalletUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val primaryCard = BusinessCardProfile(
        id = "p-primary",
        profileLabel = "Corporate",
        firstName = "Elena",
        lastName = "Vance",
        title = "Principal Architect",
        organization = "Meridian",
        department = "Platform",
        appearance = CardAppearance(style = CardStyle.HORIZON, accent = AccentPreset.SAPPHIRE)
    )

    private val secondaryCard = BusinessCardProfile(
        id = "p-consulting",
        profileLabel = "Consulting",
        firstName = "Elena",
        lastName = "Vance",
        title = "Independent Advisor",
        organization = "Vance Advisory",
        department = "Advisory",
        appearance = CardAppearance(style = CardStyle.EXECUTIVE, accent = AccentPreset.JADE)
    )

    @Test
    fun `consolidated my cards wallet opens detail on tap manages overflow sheet and activates via expanded stack`() {
        var openedCompleteCardId: String? = null
        var activeChangedTo: String? = null
        var primaryChangedTo: String? = null
        var editedId: String? = null
        var appearanceId: String? = null
        var sharedId: String? = null
        var duplicatedId: String? = null
        var walletOpenedFor: String? = null
        var deletedId: String? = null

        var activeIdState by mutableStateOf(primaryCard.id)

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                MyCardsScreen(
                    profiles = listOf(primaryCard, secondaryCard),
                    featuredProfileId = primaryCard.id,
                    viewedProfileId = activeIdState,
                    primaryProfileId = primaryCard.id,
                    themeMode = AppThemeMode.DARK,
                    onCreateNewProfile = {},
                    onLoadSampleDemo = {},
                    onOpenCompleteCard = { openedCompleteCardId = it },
                    onSetViewedProfile = {
                        activeChangedTo = it
                        activeIdState = it
                    },
                    onSetFeaturedProfile = {},
                    onSetPrimaryProfile = { primaryChangedTo = it },
                    onEditProfile = { editedId = it },
                    onCustomizeAppearance = { appearanceId = it },
                    onShareProfile = { sharedId = it },
                    onDuplicateProfile = { duplicatedId = it.id },
                    onOpenWallet = { walletOpenedFor = it },
                    onDeleteProfile = { deletedId = it }
                )
            }
        }
        composeRule.waitForIdle()

        // Consolidated My Cards header, New Card CTA, pager, dots, and expand indicator
        composeRule.onNodeWithTag("my_cards_heading").assertIsDisplayed()
        composeRule.onNodeWithTag("my_cards_new_button").assertIsDisplayed()
        composeRule.onNodeWithTag("my_cards_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("my_cards_pagination").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_expand_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("Swipe down to view all cards").assertIsDisplayed()

        // Tapping foreground wallet card opens Complete Business Card view
        composeRule.onNodeWithTag("wallet_card_${primaryCard.id}").performClick()
        assertEquals(primaryCard.id, openedCompleteCardId)

        // Tapping overflow icon opens bottom sheet WITHOUT expanding wallet stack
        composeRule.onNodeWithTag("wallet_card_overflow_${primaryCard.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_collapse_handle").assertDoesNotExist()
        composeRule.onNodeWithTag("wallet_actions_sheet").assertIsDisplayed()

        // Redundant actions removed from overflow sheet
        composeRule.onAllNodesWithTag("wallet_sheet_view_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_sheet_set_active").assertCountEquals(0)
        // Primary card cannot be redundantly set as Primary again
        composeRule.onNodeWithTag("wallet_sheet_set_primary").assertIsNotEnabled()

        composeRule.onNodeWithTag("wallet_sheet_close").performClick()
        composeRule.waitForIdle()

        // Tap expand indicator to fan open the stack
        composeRule.onNodeWithTag("wallet_expand_indicator").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_collapse_handle").assertIsDisplayed()

        // Selecting secondary card in expanded view updates Active AND collapses stack without changing Primary
        composeRule.onNodeWithTag("wallet_card_${secondaryCard.id}").performClick()
        composeRule.waitForIdle()
        assertEquals(secondaryCard.id, activeChangedTo)
        assertNull(primaryChangedTo)
        composeRule.onNodeWithTag("wallet_collapse_handle").assertDoesNotExist()

        // Open overflow sheet for active secondaryCard and verify every streamlined action targets secondaryCard
        composeRule.onNodeWithTag("wallet_card_overflow_${secondaryCard.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_sheet_set_primary").assertIsEnabled()

        composeRule.onNodeWithTag("wallet_sheet_edit_profile").performScrollTo().performClick()
        assertEquals(secondaryCard.id, editedId)

        composeRule.onNodeWithTag("wallet_card_overflow_${secondaryCard.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_sheet_appearance").performScrollTo().performClick()
        assertEquals(secondaryCard.id, appearanceId)

        composeRule.onNodeWithTag("wallet_card_overflow_${secondaryCard.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_sheet_share").performScrollTo().performClick()
        assertEquals(secondaryCard.id, sharedId)

        composeRule.onNodeWithTag("wallet_card_overflow_${secondaryCard.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_sheet_duplicate").performScrollTo().performClick()
        assertEquals(secondaryCard.id, duplicatedId)

        composeRule.onNodeWithTag("wallet_card_overflow_${secondaryCard.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_sheet_google_wallet").performScrollTo().performClick()
        assertEquals(secondaryCard.id, walletOpenedFor)

        composeRule.onNodeWithTag("wallet_card_overflow_${secondaryCard.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_sheet_set_primary").performScrollTo().performClick()
        assertEquals(secondaryCard.id, primaryChangedTo)

        // Delete Card triggers confirmation dialog before deleting
        composeRule.onNodeWithTag("wallet_card_overflow_${secondaryCard.id}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_sheet_delete").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNull(deletedId)
        composeRule.onNodeWithTag("confirm_delete_profile_button").performClick()
        assertEquals(secondaryCard.id, deletedId)
    }

    @Test
    fun `horizontal swipe in my cards updates active profile without altering primary`() {
        var activeIdState by mutableStateOf(primaryCard.id)
        var primaryChangeCount = 0

        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.DARK) {
                MyCardsScreen(
                    profiles = listOf(primaryCard, secondaryCard),
                    featuredProfileId = primaryCard.id,
                    viewedProfileId = activeIdState,
                    primaryProfileId = primaryCard.id,
                    themeMode = AppThemeMode.DARK,
                    onCreateNewProfile = {},
                    onLoadSampleDemo = {},
                    onOpenCompleteCard = {},
                    onSetViewedProfile = { activeIdState = it },
                    onSetFeaturedProfile = {},
                    onSetPrimaryProfile = { primaryChangeCount++ },
                    onEditProfile = {},
                    onCustomizeAppearance = {},
                    onShareProfile = {},
                    onDuplicateProfile = {},
                    onOpenWallet = {},
                    onDeleteProfile = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("my_cards_pager").performTouchInput {
            swipeLeft(startX = width * 0.8f, endX = width * 0.1f, durationMillis = 250)
        }
        composeRule.waitForIdle()

        assertEquals(secondaryCard.id, activeIdState)
        assertEquals(0, primaryChangeCount)
        composeRule.onNodeWithTag("wallet_card_${secondaryCard.id}").assertIsDisplayed()
    }

    @Test
    fun `single profile hides pagination dots and expand instruction while keeping overflow menu available`() {
        composeRule.setContent {
            CardoraTheme(themeMode = AppThemeMode.LIGHT) {
                MyCardsScreen(
                    profiles = listOf(primaryCard),
                    featuredProfileId = primaryCard.id,
                    viewedProfileId = primaryCard.id,
                    primaryProfileId = primaryCard.id,
                    themeMode = AppThemeMode.LIGHT,
                    onCreateNewProfile = {},
                    onLoadSampleDemo = {},
                    onOpenCompleteCard = {},
                    onSetViewedProfile = {},
                    onSetFeaturedProfile = {},
                    onSetPrimaryProfile = {},
                    onEditProfile = {},
                    onCustomizeAppearance = {},
                    onShareProfile = {},
                    onDuplicateProfile = {},
                    onOpenWallet = {},
                    onDeleteProfile = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallet_card_${primaryCard.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_overflow_${primaryCard.id}").assertIsDisplayed()
        composeRule.onNodeWithTag("my_cards_pagination").assertDoesNotExist()
        composeRule.onNodeWithTag("wallet_expand_indicator").assertDoesNotExist()
        composeRule.onNodeWithText("Swipe down to view all cards").assertDoesNotExist()
    }

    @Test
    fun `card detail header badge never wraps vertically on narrow screen and large font scale`() {
        val longLabelCard = primaryCard.copy(
            profileLabel = "Sample Executive Card (Demo)"
        )
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                CardoraTheme(themeMode = AppThemeMode.DARK) {
                    Box(modifier = Modifier.width(320.dp)) {
                        CardDetailScreen(
                            profile = longLabelCard,
                            isPrimaryProfile = true,
                            isFeaturedProfile = true,
                            themeMode = AppThemeMode.DARK,
                            onNavigateBack = {},
                            onEditCard = {},
                            onCustomizeAppearance = {},
                            onOpenShare = {},
                            onOpenWallet = {},
                            onFeedback = { _, _ -> }
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val badgeBounds = composeRule.onNodeWithTag("card_detail_status_badge").getUnclippedBoundsInRoot()
        val badgeHeightDp = (badgeBounds.bottom - badgeBounds.top).value

        assertTrue(
            "Expected single-line status badge height < 60dp, got ${badgeHeightDp}dp",
            badgeHeightDp < 60f
        )
        composeRule.onNodeWithTag("card_detail_title").assertIsDisplayed()
        composeRule.onNodeWithTag("card_detail_back_button").assertIsDisplayed()
        composeRule.onNodeWithText("Primary").assertIsDisplayed()
    }
}
