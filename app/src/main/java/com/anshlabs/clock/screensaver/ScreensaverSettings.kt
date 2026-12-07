// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.screensaver

import android.graphics.Typeface

import com.anshlabs.clock.data.DataModel

/**
 * A container class that holds all user preferences and UI configurations specific to the screensaver.
 */
class ScreensaverSettings {

    // --- Miscellaneous ---

    /** The absolute file path to the custom background image, or null if none is set. */
    @JvmField
    var backgroundImagePath: String? = null

    /** The resolved custom typeface to be applied to the screensaver text elements. */
    @JvmField
    var screensaverTypeface: Typeface? = null

    /** The blur intensity/radius applied to the screensaver background image. */
    @JvmField
    var blurIntensity: Float = 0f

    /** The selected style for the screensaver clock (e.g., Digital, Analog, Material). */
    @JvmField
    var clockStyle: DataModel.ClockStyle? = null

    /** Whether the clock should display seconds (second hand for analog, digits for digital). */
    @JvmField
    var areClockSecondsEnabled: Boolean = false

    /** The brightness level percentage (0-100) used to dim the screensaver elements. */
    @JvmField
    var brightnessPercentage: Int = 0

    /** Whether the text elements (such as date and next alarm) should be displayed in uppercase. */
    @JvmField
    var isUppercase: Boolean = false

    // --- Colors ---

    /** The resolved color applied to the clock elements. */
    @JvmField
    var clockColor: Int = 0

    /** The resolved color applied to the date text. */
    @JvmField
    var dateColor: Int = 0

    /** The resolved color applied to the next alarm text and icon. */
    @JvmField
    var nextAlarmColor: Int = 0

    /** The resolved color applied to the battery text and icon. */
    @JvmField
    var batteryColor: Int = 0

    /** The resolved accent color key used to tint specific analog clock components. */
    @JvmField
    var activeAccentColor: String? = null

    // --- Analog Clock ---

    /** The preference string representing the standard analog clock dial style. */
    @JvmField
    var clockDial: String? = null

    /** The preference string representing the Material analog clock dial style. */
    @JvmField
    var clockDialMaterial: String? = null

    /** The preference string representing the analog clock second hand style. */
    @JvmField
    var clockSecondHand: String? = null

    /** The size ratio/percentage of the analog clock relative to the screen size. */
    @JvmField
    var analogClockSize: Float = 0f

    // --- Digital Clock ---

    /** Whether the digital clock text should be rendered in bold. */
    @JvmField
    var isDigitalBold: Boolean = false

    /** Whether the digital clock text should be rendered in italic. */
    @JvmField
    var isDigitalItalic: Boolean = false

    /** The user-preferred font size for the digital clock. */
    @JvmField
    var digitalFontSize: Float = 0f

    // --- Other UI Elements ---

    /** Whether the date text should be rendered in bold. */
    @JvmField
    var isDateBold: Boolean = false

    /** Whether the date text should be rendered in italic. */
    @JvmField
    var isDateItalic: Boolean = false

    /** Whether the next upcoming alarm should be displayed on the screensaver. */
    @JvmField
    var isNextAlarmDisplayed: Boolean = false

    /** Whether the next alarm text should be rendered in bold. */
    @JvmField
    var isNextAlarmBold: Boolean = false

    /** Whether the next alarm text should be rendered in italic. */
    @JvmField
    var isNextAlarmItalic: Boolean = false

    /** Whether the current device battery level should be displayed on the screensaver. */
    @JvmField
    var isBatteryDisplayed: Boolean = false

    /** Whether the battery text should be rendered in bold. */
    @JvmField
    var isBatteryBold: Boolean = false

    /** Whether the battery text should be rendered in italic. */
    @JvmField
    var isBatteryItalic: Boolean = false
}
