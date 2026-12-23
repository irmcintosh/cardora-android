package com.example.domain

import com.example.model.BusinessCardProfile

/**
 * Shared, deterministic back-to-front stack ordering for My Cards.
 *
 * Index 0 is always the furthest-back (topmost) card in the stack;
 * [orderedBackToFront].last() is always the frontmost (foreground / bottommost) currently viewed card.
 */
data class WalletStackOrder(
    val orderedBackToFront: List<BusinessCardProfile>,
    val backgroundBackToFront: List<BusinessCardProfile>,
    val collapsedPeeksBackToFront: List<BusinessCardProfile>,
    val foreground: BusinessCardProfile?
)

object WalletStackOrdering {
    const val MAX_COLLAPSED_PEEKS = 2

    /**
     * Resolves the canonical back-to-front base stack order from stored profiles and persisted
     * stack-order metadata (index 0 = furthest back, lastIndex = frontmost).
     *
     * - Profiles listed in [persistedStackOrderIds] preserve their exact persisted relative order.
     * - Any profile absent from [persistedStackOrderIds] (such as an existing installation upgrading
     *   before any stack order has been saved) preserves its database order (`createdAt ASC`) so
     *   existing cards are never unexpectedly reordered.
     */
    fun resolveBaseStackOrder(
        profiles: List<BusinessCardProfile>,
        persistedStackOrderIds: List<String>
    ): List<BusinessCardProfile> {
        if (profiles.size <= 1 || persistedStackOrderIds.isEmpty()) return profiles
        val byId = profiles.associateBy { it.id }
        val ordered = ArrayList<BusinessCardProfile>(profiles.size)
        val seen = HashSet<String>(profiles.size)
        for (id in persistedStackOrderIds) {
            val match = byId[id]
            if (match != null && seen.add(id)) {
                ordered += match
            }
        }
        for (profile in profiles) {
            if (seen.add(profile.id)) {
                ordered += profile
            }
        }
        return ordered
    }

    /**
     * Inserts a newly created (or duplicated) profile at the back (index 0) of the base stack
     * while preserving the exact relative order of all existing profiles.
     */
    fun insertAtBack(
        existingBaseIds: List<String>,
        newProfileId: String
    ): List<String> {
        return listOf(newProfileId) + existingBaseIds.filter { it != newProfileId }
    }

    /**
     * Computes the deterministic stack order shared by both collapsed peeks and the expanded stack:
     * - Moves only the currently viewed card to the foreground (last element).
     * - Preserves the exact relative back-to-front base order of all other cards.
     * - Selects at most [maxCollapsedPeeks] nearest background cards (tail of [backgroundBackToFront])
     *   in the exact same back-to-front order as the expanded stack.
     */
    fun computeStackOrder(
        baseProfilesBackToFront: List<BusinessCardProfile>,
        viewedProfileId: String?,
        maxCollapsedPeeks: Int = MAX_COLLAPSED_PEEKS
    ): WalletStackOrder {
        if (baseProfilesBackToFront.isEmpty()) {
            return WalletStackOrder(
                orderedBackToFront = emptyList(),
                backgroundBackToFront = emptyList(),
                collapsedPeeksBackToFront = emptyList(),
                foreground = null
            )
        }
        val foreground = baseProfilesBackToFront.firstOrNull { it.id == viewedProfileId }
            ?: baseProfilesBackToFront.last()
        val background = baseProfilesBackToFront.filter { it.id != foreground.id }
        val ordered = background + foreground
        val peeks = if (maxCollapsedPeeks <= 0) {
            emptyList()
        } else {
            background.takeLast(maxCollapsedPeeks)
        }
        return WalletStackOrder(
            orderedBackToFront = ordered,
            backgroundBackToFront = background,
            collapsedPeeksBackToFront = peeks,
            foreground = foreground
        )
    }

    /**
     * Orders profiles front-to-back for horizontal pager browsing so the frontmost base card is
     * page 0 and swiping left steps progressively deeper through the stack in consistent order.
     */
    fun pagerOrderFrontToBack(
        baseProfilesBackToFront: List<BusinessCardProfile>
    ): List<BusinessCardProfile> = baseProfilesBackToFront.asReversed()
}
