// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.timer

/**
 * A container class that holds all user preferences and UI configurations specific to the Timer feature.
 */
class TimerSettings {

    /** The format pattern used to display the timer's expected end time. */
    @JvmField
    var timerEndTimeFormatPattern: CharSequence? = null

    // --- Booleans ---

    /** True if the app is restricted to displaying/running only one timer at a time. */
    @JvmField
    var isSingleTimerMode: Boolean = false

    /** True if timers are displayed in compact mode. */
    @JvmField
    var isCompactTimersDisplayed: Boolean = false

    /** True if the "Delete" button is displayed on the timer card. */
    @JvmField
    var isDeleteButtonDisplayed: Boolean = false

    /** True if the expected end time of the timer (e.g., "Ends at 14:30") should be displayed. */
    @JvmField
    var isTimerEndTimeDisplayed: Boolean = false

    /** True if the end time should be formatted in 24-hour format, false for AM/PM. */
    @JvmField
    var is24HourFormat: Boolean = false

    /** True if the start/stop/reset button positions should be inverted (e.g., for left-handed use). */
    @JvmField
    var areTimerButtonPositionsInverted: Boolean = false

    /** True if the visual state indicator (showing whether the timer is running/paused) is visible. */
    @JvmField
    var isIndicatorStateDisplay: Boolean = false

    // --- Indicator colors ---

    /** The color representing a paused timer. */
    @JvmField
    var colorPaused: Int = 0

    /** The color representing a currently running timer. */
    @JvmField
    var colorRunning: Int = 0

    /** The color representing a timer that has reached zero and is actively expiring. */
    @JvmField
    var colorExpired: Int = 0

    /** The color representing a timer that has expired and was missed/ignored by the user. */
    @JvmField
    var colorMissed: Int = 0

    // --- Sorting ---

    /** The sorting criteria used to order the list of active/saved timers. */
    @JvmField
    var timerSorting: String? = null

    /**
     * The custom manual order of timers, represented as a comma-separated string of timer IDs.
     * This is used exclusively when {@code timerSorting} is set to manual sorting.
     */
    @JvmField
    var savedTimerOrder: String? = null
}
