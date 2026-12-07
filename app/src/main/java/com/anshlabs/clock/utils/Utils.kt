/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.utils

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.PendingIntent.FLAG_IMMUTABLE
import android.app.PendingIntent.FLAG_UPDATE_CURRENT
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioAttributes
import android.net.Uri
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.format.DateUtils
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.os.ConfigurationCompat
import androidx.core.os.LocaleListCompat
import androidx.core.text.HtmlCompat
import androidx.core.util.Function
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentTransaction
import com.anshlabs.clock.BuildConfig
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_SYSTEM_LANGUAGE_CODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_VOLUME_CRESCENDO_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEBUG_LANGUAGE_CODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.TIMEOUT_END_OF_RINGTONE
import com.anshlabs.clock.settings.PreferencesDefaultValues.TIMEOUT_NEVER
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_ESCALATING
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_HEARTBEAT
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_SOFT
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_STRONG
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_TICK_TOCK
import com.anshlabs.clock.uicomponents.CustomDialog
import java.text.Normalizer
import java.util.HashMap
import java.util.Locale

object Utils {

    /**
     * A short delay (in milliseconds) used to let the UI settle before executing certain actions,
     * such as showing the soft keyboard or requesting focus.
     */
    const val UI_SETTLE_SHORT_DELAY_MS = 200L

    /**
     * A medium delay (in milliseconds) used to let the UI settle before executing certain actions,
     * such as showing the soft keyboard or requesting focus.
     */
    const val UI_SETTLE_MEDIUM_DELAY_MS = 400L

    /**
     * A long delay (in milliseconds) used to let the UI settle before executing certain actions,
     * such as showing the soft keyboard or requesting focus.
     */
    const val UI_SETTLE_LONG_DELAY_MS = 600L

    /**
     * The minimum time interval in milliseconds required between consecutive clicks.
     * Prevents unintended double actions, such as opening multiple dialogs or triggering conflicting touch events.
     */
    const val MIN_CLICK_INTERVAL = 500L

    /**
     * Ensures that the current code is running on the main (UI) thread.
     *
     * @throws IllegalAccessError if called from a background thread.
     */
    @JvmStatic
    fun enforceMainLooper() {
        if (Looper.getMainLooper() != Looper.myLooper()) {
            throw IllegalAccessError("May only call from main thread.")
        }
    }

    /**
     * Ensures that the current code is running on a background thread.
     * This is useful to prevent blocking the UI thread during heavy operations.
     *
     * @throws IllegalAccessError if called from the main thread.
     */
    @JvmStatic
    fun enforceNotMainLooper() {
        if (Looper.getMainLooper() == Looper.myLooper()) {
            throw IllegalAccessError("May not call from main thread.")
        }
    }

    /**
     * Update and return the PendingIntent corresponding to the given `intent`.
     *
     * @param context the Context in which the PendingIntent should start the activity
     * @param intent  an Intent describing the activity to be started
     * @return a PendingIntent that will start an activity
     */
    @JvmStatic
    fun pendingActivityIntent(context: Context, intent: Intent): PendingIntent {
        // explicitly set the flag here, as getActivity() documentation states we must do so
        return PendingIntent.getActivity(
            context, 0, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE
        )
    }

    /**
     * Convenience method to stop a service.
     *
     * @param context The context required to stop the service.
     * @param cls     The class that handles the service shutdown.
     */
    @JvmStatic
    fun stopService(context: Context, cls: Class<*>) {
        val serviceIntent = Intent(context, cls)
        context.stopService(serviceIntent)
    }

    /**
     * Displays a [DialogFragment] only if it is not already shown.
     *
     * This method checks whether a fragment with the given tag is already
     * present in the [FragmentManager]. If so, the call is ignored to prevent
     * opening the same dialog multiple times (e.g., due to fast repeated clicks).
     *
     * @param manager  the FragmentManager used to display the dialog
     * @param fragment the DialogFragment instance to show
     * @param tag      the unique tag identifying this dialog in the FragmentManager
     */
    @JvmStatic
    fun showDialogFragment(manager: FragmentManager?, fragment: DialogFragment, tag: String) {
        if (manager == null || manager.isDestroyed) {
            return
        }

        // Finish any outstanding fragment work.
        manager.executePendingTransactions()

        val existing = manager.findFragmentByTag(tag)
        // Prevents the same dialog from being opened twice.
        if (existing != null) {
            return
        }

        val tx: FragmentTransaction = manager.beginTransaction()

        tx.addToBackStack(null)
        fragment.show(tx, tag)
    }

    /**
     * Displays the keyboard for a specific view.
     *
     * @param window The current window (can originate from an Activity or a Dialog).
     * @param view   The view intended to receive focus and text input.
     */
    @JvmStatic
    fun showKeyboard(window: Window?, view: View) {
        if (window == null) {
            return
        }

        val controller = WindowCompat.getInsetsController(window, view)
        controller.show(WindowInsetsCompat.Type.ime())
    }

    @JvmStatic
    fun now(): Long {
        return DataModel.getDataModel().elapsedRealtime()
    }

    @JvmStatic
    fun wallClock(): Long {
        return DataModel.getDataModel().currentTimeMillis()
    }

    /**
     * @return The specific string resource ID corresponding to the active build type.
     */
    @JvmStatic
    fun getStringResByBuildType(resId: Int, resDebugId: Int, resNightlyId: Int): Int {
        return if (BuildConfig.IS_DEBUG_BUILD) {
            resDebugId
        } else if (BuildConfig.IS_NIGHTLY_BUILD) {
            resNightlyId
        } else {
            resId
        }
    }

    /**
     * Creates and returns a [Context] configured with the user's preferred Locale.
     *
     * If the user selected the system default language, the system Locale is used.
     * Otherwise, a Locale is built from the stored custom language code.
     *
     * @param context       The base context used to read resources.
     * @param languageCode  The custom language code to set the [Locale].
     * @return A new Context whose configuration applies the selected Locale.
     */
    @SuppressLint("AppBundleLocaleChanges")
    @JvmStatic
    fun getLocalizedContext(context: Context, languageCode: String?): Context {
        var locale: Locale? = null

        val appLocales = AppCompatDelegate.getApplicationLocales()

        if (appLocales.isEmpty) {
            if (languageCode != null &&
                DEFAULT_SYSTEM_LANGUAGE_CODE != languageCode &&
                languageCode.isNotEmpty()
            ) {
                locale = Locale.forLanguageTag(languageCode)
            }
        } else {
            locale = appLocales[0]
        }

        if (locale == null) {
            return context
        }

        // Normalize legacy JVM language codes to modern ISO standards
        val langOnly = locale.language
        val normalizedLang = when (langOnly) {
            "iw" -> "he"
            "in" -> "id"
            "ji" -> "yi"
            else -> langOnly
        }

        // Rebuild the Locale object only if the language code was mutated by the JVM
        if (normalizedLang != langOnly) {
            locale = Locale.Builder()
                .setLocale(locale)
                .setLanguage(normalizedLang)
                .build()
        }

        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)

        return context.createConfigurationContext(config)
    }

    /**
     * Retrieves the primary locale from the given context.
     *
     * @param context the context to retrieve the locale from.
     * @return the primary locale of the context, or the system default as a fallback.
     */
    @JvmStatic
    fun getLocaleFromContext(context: Context): Locale {
        val config = context.resources.configuration
        val locale = ConfigurationCompat.getLocales(config)[0]

        return locale ?: Locale.getDefault()
    }

    /**
     * Applies the application's language settings during an app reset or backup restore.
     *
     * If the app is being reset, it applies the default language (or a specific language for debug/nightly builds).
     * If the app is being restored, it reads the saved language from shared preferences and applies it.
     *
     * @param languageCode   The custom language code to set the [Locale]
     * @param isResettingApp {code true} if the app is resetting to default settings, `false` if restoring from a backup
     */
    @JvmStatic
    fun applyAppLanguage(languageCode: String, isResettingApp: Boolean) {
        if (isResettingApp) {
            if (BuildConfig.IS_DEBUG_BUILD || BuildConfig.IS_NIGHTLY_BUILD) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(DEBUG_LANGUAGE_CODE))
            } else {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
            }
        } else {
            if (DEFAULT_SYSTEM_LANGUAGE_CODE == languageCode) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
            } else {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(languageCode))
            }
        }
    }

    /**
     * Strips out any characters considered optional for matching purposes. These include spaces,
     * dashes, periods, apostrophes and accents.
     *
     * @param token a search term
     * @return the given `token` without any characters considered optional when matching
     */
    @JvmStatic
    fun removeSpecialCharacters(token: String): String {
        val normalized = Normalizer.normalize(token, Normalizer.Form.NFD)
        val withoutAccents = normalized.replace("\\p{M}+".toRegex(), "")

        return withoutAccents.replace("[ -.']".toRegex(), "")
    }

    /**
     * Returns a context that points to device-protected storage on Android 7+,
     * or the regular context on older versions.
     *
     * @param context the base context
     * @return a context suitable for accessing device-protected storage
     */
    @JvmStatic
    fun getSafeStorageContext(context: Context): Context {
        return if (SdkUtils.isAtLeastAndroid7())
            context.createDeviceProtectedStorageContext()
        else
            context
    }

    /**
     * Set the vibration duration if the device is equipped with a vibrator and if vibration is enabled in the settings.
     *
     * @param context             to define whether the device is equipped with a vibrator.
     * @param isVibrationsEnabled `true` if vibrations are enabled; `false` otherwise.
     * @param milliseconds        Hours to display (if any)
     */
    @JvmStatic
    fun setVibrationTime(context: Context, isVibrationsEnabled: Boolean, milliseconds: Long) {
        if (!isVibrationsEnabled) {
            return
        }

        val vibrator = context.applicationContext.getSystemService(Vibrator::class.java) ?: return

        if (SdkUtils.isAtLeastAndroid8()) {
            val effect = VibrationEffect.createOneShot(milliseconds, VibrationEffect.DEFAULT_AMPLITUDE)

            if (SdkUtils.isAtLeastAndroid13()) {
                val attributes = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator.vibrate(effect, attributes)
            } else {
                val audioAttributes = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, audioAttributes)
            }
        } else {
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()
            @Suppress("DEPRECATION")
            vibrator.vibrate(milliseconds, audioAttributes)
        }
    }

    /**
     * Helper method to ensure vibrations bypass Do Not Disturb rules.
     * Uses USAGE_ALARM to guarantee the vibration is felt even in silent modes.
     */
    @JvmStatic
    fun executeVibrations(vibrator: Vibrator?, pattern: LongArray, repeatIndex: Int) {
        if (vibrator == null) {
            return
        }

        if (SdkUtils.isAtLeastAndroid8()) {
            val effect = VibrationEffect.createWaveform(pattern, repeatIndex)

            if (SdkUtils.isAtLeastAndroid13()) {
                val attributes = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vibrator.vibrate(effect, attributes)
            } else {
                val audioAttributes = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, audioAttributes)
            }
        } else {
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, repeatIndex, audioAttributes)
        }
    }

    /**
     * Returns the vibration pattern associated with the given pattern key.
     *
     * @param patternKey the key identifying the vibration pattern
     * @return a long array representing the vibration pattern durations in milliseconds;
     * if the pattern key is unknown, returns a default vibration pattern
     */
    @JvmStatic
    fun getVibrationPatternForKey(patternKey: String): LongArray {
        return when (patternKey) {
            VIBRATION_PATTERN_SOFT -> longArrayOf(500, 200, 500)
            VIBRATION_PATTERN_STRONG -> longArrayOf(500, 1000)
            VIBRATION_PATTERN_HEARTBEAT -> longArrayOf(100, 100, 300, 100, 600)
            VIBRATION_PATTERN_ESCALATING -> longArrayOf(500, 200, 300, 400, 500, 600, 700, 800, 900, 1000)
            VIBRATION_PATTERN_TICK_TOCK -> longArrayOf(300, 150, 300, 150)
            else -> longArrayOf(500, 500)
        }
    }

    /**
     * Triggers haptic feedback if system or app settings allow it.
     *
     * @param view                The view from which the action is triggered.
     * @param isVibrationsEnabled `true` if vibrations are enabled; `false` otherwise.
     * @param feedbackConstant    The constant of type [android.view.HapticFeedbackConstants].
     */
    @JvmStatic
    fun performHapticFeedback(view: View?, isVibrationsEnabled: Boolean, feedbackConstant: Int) {
        if (view != null && isVibrationsEnabled) {
            view.performHapticFeedback(feedbackConstant)
        }
    }

    /**
     * Retrieves the country flag emoji for a given time zone ID.
     *
     * @param timeZoneId The IANA time zone identifier (e.g., "Europe/Paris", "Etc/GMT+12").
     * @return A string containing the country flag emoji, or a globe emoji ("🌐") as a fallback
     * if the country cannot be determined.
     */
    @JvmStatic
    fun getCountryFlag(timeZoneId: String): String {
        var region: String? = null

        if ("Etc/GMT+12" == timeZoneId) {
            // For Baker & Howland Islands
            region = "UM"
        } else if (SdkUtils.isAtLeastAndroid7()) {
            // Use ICU to retrieve the country code for all other cases
            region = android.icu.util.TimeZone.getRegion(timeZoneId)
        }

        if (region != null && region.length == 2 && region != "ZZ" && region.matches("^[A-Z]{2}$".toRegex())) {
            val firstLetter = Character.codePointAt(region, 0) - 'A'.code + 0x1F1E6
            val secondLetter = Character.codePointAt(region, 1) - 'A'.code + 0x1F1E6
            return String(Character.toChars(firstLetter)) + String(Character.toChars(secondLetter))
        }

        // Fallback for generic time zones (UTC, GMT) or pre-Nougat
        return "🌐"
    }

    /**
     * Initializes a cache map holding the current values of the given preferences.
     *
     * This cache is used to compare old and new values during preference changes,
     * preventing unnecessary actions if the value has not actually changed.
     *
     * @param keys   List of preference keys to retrieve and cache.
     * @param getter Function that returns the value for a given key.
     * @return A map of preference keys to their current values.
     */
    @JvmStatic
    fun initCachedValues(keys: List<String>, getter: Function<String, Any?>): Map<String, Any?> {
        val cached: MutableMap<String, Any?> = HashMap()
        for (key in keys) {
            cached[key] = getter.apply(key)
        }
        return cached
    }

    /**
     * @return a dialog related to Google's announcement about app development.
     *
     * Note: Clicking the "OK" button will no longer display this dialog box.
     */
    @JvmStatic
    fun displayKeepAndroidOpenDialog(context: Context, isCancelable: Boolean, onOkClicked: Runnable?): AlertDialog {
        val message = HtmlCompat.fromHtml(
            context.getString(R.string.keep_android_open_message_italic) +
                context.getString(R.string.keep_android_open_message), HtmlCompat.FROM_HTML_MODE_LEGACY
        )

        val dialog = CustomDialog.create(
            context,
            null,
            AppCompatResources.getDrawable(context, R.drawable.ic_about_article),
            context.getString(R.string.keep_android_open_title),
            message,
            null,
            context.getString(android.R.string.ok),
            { d, _ ->
                if (onOkClicked != null) {
                    onOkClicked.run()
                }

                d.dismiss()
            },
            context.getString(R.string.keep_android_open_more_info_button),
            null,
            context.getString(R.string.keep_android_open_solution_button),
            null,
            { alertDialog ->
                val moreInfoButton = alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                if (moreInfoButton != null) {
                    moreInfoButton.setOnClickListener {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://keepandroidopen.org"))
                        )
                    }
                }

                val solutionButton = alertDialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                if (solutionButton != null) {
                    solutionButton.setOnClickListener {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/woheller69/FreeDroidWarn?tab=readme-ov-file#solutions"))
                        )
                    }
                }
            },
            CustomDialog.SoftInputMode.NONE
        )

        dialog.setCancelable(isCancelable)

        return dialog
    }

    /**
     * Builds the default label for a timer based on its duration.
     *
     * @param context the context to access resources.
     * @param millis  the timer duration in milliseconds.
     * @return the timer's default label.
     */
    @JvmStatic
    fun buildDefaultTimerLabel(context: Context, millis: Long): String {
        val seconds = millis / DateUtils.SECOND_IN_MILLIS % 60
        val minutes = millis / DateUtils.MINUTE_IN_MILLIS % 60
        val hours = millis / DateUtils.HOUR_IN_MILLIS

        val timeBuilder = StringBuilder()

        if (hours > 0) {
            timeBuilder.append(hours).append(context.getString(R.string.hours_label))
        }

        if (minutes > 0) {
            if (timeBuilder.isNotEmpty()) {
                timeBuilder.append(" ")
            }

            timeBuilder.append(minutes).append(context.getString(R.string.minutes_label))
        }

        if (seconds > 0) {
            if (timeBuilder.isNotEmpty()) {
                timeBuilder.append(" ")
            }

            timeBuilder.append(seconds).append(context.getString(R.string.seconds_label))
        }

        if (timeBuilder.isEmpty()) {
            timeBuilder.append("0").append(context.getString(R.string.seconds_label))
        }

        return context.getString(R.string.timer_label_default, timeBuilder.toString())
    }

    /**
     * Formats the auto-silence duration into a human-readable string.
     * Handles special cases like "Never" or "End of ringtone", and formats the rest into minutes and/or seconds.
     *
     * @param context  The context used to retrieve string resources.
     * @param duration The auto-silence duration in seconds, or a special constant (e.g., TIMEOUT_NEVER).
     * @return A formatted string representing the auto-silence duration.
     */
    @JvmStatic
    fun formatAutoSilenceDurationText(context: Context, duration: Int): String {
        if (duration == TIMEOUT_NEVER) {
            return context.getString(R.string.label_never)
        }
        if (duration == TIMEOUT_END_OF_RINGTONE) {
            return context.getString(R.string.auto_silence_end_of_ringtone)
        }

        val m = duration / 60
        val s = duration % 60
        val secondsString = "$s " + context.getString(R.string.seconds_label)

        return if (m > 0 && s > 0) {
            val minutesString = context.resources.getQuantityString(R.plurals.minutes_short, m, m)
            String.format("%s %s", minutesString, secondsString)
        } else if (m > 0) {
            context.resources.getQuantityString(R.plurals.minutes_short, m, m)
        } else {
            secondsString
        }
    }

    /**
     * Formats the crescendo duration into a human-readable string.
     * Handles the "Off" state, and formats the rest into minutes and/or seconds.
     *
     * @param context  The context used to retrieve string resources.
     * @param duration The crescendo duration in seconds, or DEFAULT_VOLUME_CRESCENDO_DURATION for "Off".
     * @return A formatted string representing the crescendo duration.
     */
    @JvmStatic
    fun formatCrescendoDurationText(context: Context, duration: Int): String {
        if (duration == DEFAULT_VOLUME_CRESCENDO_DURATION) {
            return context.getString(R.string.label_off)
        }

        val m = duration / 60
        val s = duration % 60
        val secondsString = "$s " + context.getString(R.string.seconds_label)

        return if (m > 0 && s > 0) {
            val minutesString = context.resources.getQuantityString(R.plurals.minutes_short, m, m)
            String.format("%s %s", minutesString, secondsString)
        } else if (m > 0) {
            context.resources.getQuantityString(R.plurals.minutes_short, m, m)
        } else {
            secondsString
        }
    }

    /**
     * Checks if the user is pressing inside the timer circle or the stopwatch circle.
     */
    class CircleTouchListener : View.OnTouchListener {
        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val actionMasked = event.actionMasked
            if (actionMasked != MotionEvent.ACTION_DOWN) {
                return false
            }
            val rX = view.width / 2f
            val rY = (view.height - view.paddingBottom) / 2f
            val r = minOf(rX, rY)

            val x = event.x - rX
            val y = event.y - rY

            val inCircle = Math.pow((x / r).toDouble(), 2.0) + Math.pow((y / r).toDouble(), 2.0) <= 1.0

            // Consume the event if it is outside the circle
            return !inCircle
        }
    }
}
