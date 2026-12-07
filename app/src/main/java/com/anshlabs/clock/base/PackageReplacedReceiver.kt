// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.base

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.os.PowerManager

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.alarms.AlarmStateManager
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.TimerDAO
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ALARM_FEATURES_TO_DISPLAY
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TIMER_FEATURES_TO_DISPLAY
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_AUTO_SILENCE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_CRESCENDO_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MISSED_ALARM_REPEAT_LIMIT
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_SNOOZE_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_AUTO_SILENCE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_CRESCENDO_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VOLUME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_BACKGROUND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_FEATURES_TO_DISPLAY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_FEATURES_TO_DISPLAY
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils

import java.util.HashSet

/**
 * BroadcastReceiver triggered when the application package is replaced
 * (typically after an update). This receiver is responsible for restoring
 * all scheduled alarms by re-registering every existing AlarmInstance.
 * <p>
 * Since updating the app invalidates existing PendingIntents, this ensures
 * that all alarms continue to function normally after the update.
 * <p>
 * Note: This receiver must not be directBootAware, as
 * ACTION_MY_PACKAGE_REPLACED is only delivered to receivers running in
 * credential-protected storage.
 */
class PackageReplacedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (Intent.ACTION_MY_PACKAGE_REPLACED != intent.action) {
            return
        }

        LogUtils.i("MY_PACKAGE_REPLACED received")

        val appContext = context.applicationContext
        val prefs = DeskClockApplication.getDefaultSharedPreferences(appContext)
        val result = goAsync()
        val wl = AlarmAlertWakeLock.createPartialWakeLock(appContext)
        wl.acquire(60_000L)

        AppExecutors.getDiskIO().execute {
            try {
                // Update all the alarm instances
                AlarmStateManager.fixAlarmInstances(appContext, prefs)

                // Update all the timer keys stored in SharedPreferences
                updateTimerKeys(prefs)

                // Update the blur setting keys stored in SharedPreferences
                migrateBlurSettings(prefs)

                // Update the default alarm background color stored in SharedPreferences
                migrateAlarmBackgroundColor(prefs)

                // Migrate all system ringtones currently used by alarms to the device's protected storage
                RingtoneUtils.migrateSystemRingtonesToLocal(appContext)

                // Update all the "per alarm" keys stored in SharedPreferences
                updatePerAlarmKeys(prefs)

                // Update all the "per timer" keys stored in SharedPreferences
                updatePerTimerKeys(prefs)
            } finally {
                result.finish()

                if (wl.isHeld) {
                    wl.release()
                }

                LogUtils.v("PackageReplacedReceiver finished")
            }
        }
    }

    @SuppressLint("ApplySharedPref")
    private fun updateTimerKeys(prefs: SharedPreferences) {
        val editor = prefs.edit()
        val allEntries = prefs.all
        var hasChanges = false

        for (entry in allEntries.entries) {
            val oldKey = entry.key

            if (oldKey.startsWith("delete_after_use_") && !oldKey.startsWith(TimerDAO.DELETE_AFTER_USE)) {
                val timerId = oldKey.replace("delete_after_use_", "")
                val newKey = TimerDAO.DELETE_AFTER_USE + timerId
                val oldValue = prefs.getBoolean(oldKey, false)

                // Migrate values
                editor.putBoolean(newKey, oldValue)

                // Delete the old keys
                editor.remove(oldKey)
                hasChanges = true
            } else if (oldKey.startsWith("timer_button_time") && !oldKey.startsWith(TimerDAO.BUTTON_TIME)) {
                val timerId = oldKey.replace("timer_button_time", "")
                val newKey = TimerDAO.BUTTON_TIME + timerId
                val oldTime = prefs.getString(oldKey, SettingsDAO.getDefaultTimeToAddToTimer(prefs).toString())

                // Migrate values
                editor.putString(newKey, oldTime)

                // Delete the old keys
                editor.remove(oldKey)
                hasChanges = true
            }
        }

        if (hasChanges) {
            editor.commit()
            LogUtils.i("PackageReplacedReceiver - Timer keys cleaned up successfully")
        }
    }

    @SuppressLint("ApplySharedPref")
    private fun migrateBlurSettings(prefs: SharedPreferences) {
        val editor = prefs.edit()
        var hasChanges = false

        if (prefs.contains("key_enable_alarm_blur_effect")) {
            val wasEnabled = prefs.getBoolean("key_enable_alarm_blur_effect", false)
            if (!wasEnabled) {
                editor.putInt(KEY_ALARM_BLUR_INTENSITY, 0)
            }

            editor.remove("key_enable_alarm_blur_effect")
            hasChanges = true
        }

        if (prefs.contains("key_enable_timer_blur_effect")) {
            val wasEnabled = prefs.getBoolean("key_enable_timer_blur_effect", false)
            if (!wasEnabled) {
                editor.putInt(KEY_TIMER_BLUR_INTENSITY, 0)
            }

            editor.remove("key_enable_timer_blur_effect")
            hasChanges = true
        }

        if (prefs.contains("key_enable_screensaver_blur_effect")) {
            val wasEnabled = prefs.getBoolean("key_enable_screensaver_blur_effect", false)
            if (!wasEnabled) {
                editor.putInt(KEY_SCREENSAVER_BLUR_INTENSITY, 0)
            }

            editor.remove("key_enable_screensaver_blur_effect")
            hasChanges = true
        }

        if (hasChanges) {
            editor.commit()
            LogUtils.i("PackageReplacedReceiver - Blur settings migrated successfully")
        }
    }

    @SuppressLint("ApplySharedPref")
    private fun migrateAlarmBackgroundColor(prefs: SharedPreferences) {
        val key = KEY_ALARM_BACKGROUND_COLOR

        if (prefs.contains(key)) {
            val savedColor = prefs.getInt(key, 0)
            val oldDefaultColor = Color.parseColor("#FF191C1E")

            if (savedColor == oldDefaultColor) {
                val editor = prefs.edit()
                editor.remove(key)
                editor.commit()

                LogUtils.i("PackageReplacedReceiver - Alarm background color setting migrated successfully")
            }
        }
    }

    @SuppressLint("ApplySharedPref")
    private fun updatePerAlarmKeys(prefs: SharedPreferences) {
        val editor = prefs.edit()
        var hasChanges = false

        val currentFeatures: MutableSet<String> = HashSet(
            prefs.getStringSet(KEY_ALARM_FEATURES_TO_DISPLAY, HashSet(DEFAULT_ALARM_FEATURES_TO_DISPLAY))
        )

        hasChanges = hasChanges or migrateAndRemoveOldKey(prefs, editor, currentFeatures, "key_enable_per_alarm_auto_silence", VISIBLE_AUTO_SILENCE)
        hasChanges = hasChanges or migrateAndRemoveOldKey(prefs, editor, currentFeatures, "key_enable_per_alarm_snooze_duration", VISIBLE_SNOOZE_DURATION)
        hasChanges = hasChanges or migrateAndRemoveOldKey(prefs, editor, currentFeatures, "key_enable_per_alarm_missed_repeat_limit", VISIBLE_MISSED_ALARM_REPEAT_LIMIT)
        hasChanges = hasChanges or migrateAndRemoveOldKey(prefs, editor, currentFeatures, "key_enable_per_alarm_volume_crescendo_duration", VISIBLE_CRESCENDO_DURATION)
        hasChanges = hasChanges or migrateAndRemoveOldKey(prefs, editor, currentFeatures, "key_enable_per_alarm_volume", VISIBLE_VOLUME)
        hasChanges = hasChanges or migrateAndRemoveOldKey(prefs, editor, currentFeatures, "key_enable_per_alarm_math_hardness_level", VISIBLE_MATH_HARDNESS_LEVEL)
        hasChanges = hasChanges or migrateAndRemoveOldKey(prefs, editor, currentFeatures, "key_enable_per_alarm_vibration_pattern", VISIBLE_VIBRATION_PATTERN)
        hasChanges = hasChanges or migrateAndRemoveOldKey(prefs, editor, currentFeatures, "key_enable_per_alarm_background_image", VISIBLE_BACKGROUND_IMAGE)

        if (hasChanges) {
            editor.putStringSet(KEY_ALARM_FEATURES_TO_DISPLAY, currentFeatures)
            editor.commit()
            LogUtils.i("PackageReplacedReceiver - Per alarm keys migrated and cleaned up successfully")
        }
    }

    @SuppressLint("ApplySharedPref")
    private fun updatePerTimerKeys(prefs: SharedPreferences) {
        val editor = prefs.edit()
        var hasChanges = false

        val currentFeatures: MutableSet<String> = HashSet(
            prefs.getStringSet(KEY_TIMER_FEATURES_TO_DISPLAY, HashSet(DEFAULT_TIMER_FEATURES_TO_DISPLAY))
        )

        hasChanges = hasChanges or migrateAndRemoveOldKey(prefs, editor, currentFeatures, "key_enable_per_timer_auto_silence", VISIBLE_TIMER_AUTO_SILENCE)
        hasChanges = hasChanges or migrateAndRemoveOldKey(prefs, editor, currentFeatures, "key_enable_per_timer_volume_crescendo_duration", VISIBLE_TIMER_CRESCENDO_DURATION)
        hasChanges = hasChanges or migrateAndRemoveOldKey(prefs, editor, currentFeatures, "key_enable_per_timer_vibration_pattern", VISIBLE_TIMER_VIBRATION_PATTERN)

        if (hasChanges) {
            editor.putStringSet(KEY_TIMER_FEATURES_TO_DISPLAY, currentFeatures)
            editor.commit()
            LogUtils.i("PackageReplacedReceiver - Per timer keys migrated and cleaned up successfully")
        }
    }

    private fun migrateAndRemoveOldKey(
        prefs: SharedPreferences, editor: SharedPreferences.Editor,
        newFeaturesSet: MutableSet<String>, oldKey: String, newValueConstant: String
    ): Boolean {
        if (prefs.contains(oldKey)) {
            val wasEnabled = prefs.getBoolean(oldKey, true)
            if (!wasEnabled) {
                newFeaturesSet.remove(newValueConstant)
            }

            editor.remove(oldKey)
            return true
        }

        return false
    }
}
