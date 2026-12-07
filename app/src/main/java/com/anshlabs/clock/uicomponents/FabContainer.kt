// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.uicomponents

import androidx.annotation.IntDef

/**
 * Implemented by containers that house the fab and its associated buttons. Also implemented by
 * containers that know how to contact the <strong>true</strong> fab container to ferry through
 * commands.
 */
interface FabContainer {

    /**
     * Requests that this container update the fab and/or its buttons because their state has
     * changed. The update may be immediate, or it may be animated depending on the choice of
     * {@code updateTypes}.
     *
     * @param updateTypes indicates the types of update to apply to the fab and its buttons
     */
    fun updateFab(updateTypes: Int)

    @IntDef(
        flag = true,
        value = [FAB_IMMEDIATE, FAB_SHRINK_AND_EXPAND, FAB_MORPH, FAB_REQUEST_FOCUS, BUTTONS_IMMEDIATE, BUTTONS_SHRINK_AND_EXPAND,
            BUTTONS_DISABLE, FAB_AND_BUTTONS_IMMEDIATE, FAB_AND_BUTTONS_SHRINK_AND_EXPAND, FAB_AND_BUTTONS_SHRINK, FAB_AND_BUTTONS_EXPAND]
    )
    annotation class UpdateFabFlag

    companion object {
        // Bit field for updates

        /**
         * Bit 0-1
         */
        const val FAB_ANIMATION_MASK = 0b11

        /**
         * Signals that the fab should be updated in place with no animation.
         */
        const val FAB_IMMEDIATE = 0b1

        /**
         * Signals the fab should be "animated away", updated, and "animated back".
         */
        const val FAB_SHRINK_AND_EXPAND = 0b10

        /**
         * Signals that the fab should morph into a new state in place.
         */
        const val FAB_MORPH = 0b11

        /**
         * Bit 2
         */
        const val FAB_REQUEST_FOCUS_MASK = 0b100

        /**
         * Signals that the fab should request focus.
         */
        const val FAB_REQUEST_FOCUS = 0b100

        /**
         * Bit 3-4
         */
        const val BUTTONS_ANIMATION_MASK = 0b11000

        /**
         * Signals that the buttons should be updated in place with no animation.
         */
        const val BUTTONS_IMMEDIATE = 0b1000

        /**
         * Signals that the buttons should be "animated away", updated, and "animated back".
         */
        const val BUTTONS_SHRINK_AND_EXPAND = 0b10000

        /**
         * Bit 5
         */
        const val BUTTONS_DISABLE_MASK = 0b100000

        /**
         * Disable the buttons of the fab so they do not respond to clicks.
         */
        const val BUTTONS_DISABLE = 0b100000

        /**
         * Bit 6-7
         */
        const val FAB_AND_BUTTONS_SHRINK_EXPAND_MASK = 0b11000000

        /**
         * Signals the fab and buttons should be "animated away".
         */
        const val FAB_AND_BUTTONS_SHRINK = 0b10000000

        /**
         * Signals the fab and buttons should be "animated back".
         */
        const val FAB_AND_BUTTONS_EXPAND = 0b01000000

        /**
         * Convenience flags
         */
        const val FAB_AND_BUTTONS_IMMEDIATE = FAB_IMMEDIATE or BUTTONS_IMMEDIATE
        const val FAB_AND_BUTTONS_SHRINK_AND_EXPAND = FAB_SHRINK_AND_EXPAND or BUTTONS_SHRINK_AND_EXPAND
    }
}
