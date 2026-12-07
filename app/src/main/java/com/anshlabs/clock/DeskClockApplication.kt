/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.preference.PreferenceManager

import com.anshlabs.clock.controller.Controller
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.events.LogEventTracker
import com.anshlabs.clock.settings.PreferencesDefaultValues.DARK_THEME
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEBUG_LANGUAGE_CODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.LIGHT_THEME
import com.anshlabs.clock.settings.PreferencesDefaultValues.PURPLE_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.RED_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.SYSTEM_THEME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_LANGUAGE_CODE
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.SdkUtils

import java.io.File
import java.util.Objects

class DeskClockApplication : Application(), Application.ActivityLifecycleCallbacks {

    private lateinit var mDataModel: DataModel

    private var mStartedActivities = 0
    private var mIsChangingConfiguration = false

    override fun onCreate() {
        super.onCreate()

        sInstance = this
        mDataModel = DataModel.getDataModel()
        val controller = Controller.getController()
        val prefs = getDefaultSharedPreferences(this)

        initDebugAndNightlyDefaults(prefs)

        val theme = SettingsDAO.getTheme(prefs)
        applySystemNightMode(theme)

        mDataModel.init(prefs)
        UiDataModel.getUiDataModel().init(prefs)
        controller.init(this, prefs)
        controller.addEventTracker(LogEventTracker())
        controller.updateShortcuts()

        if (SdkUtils.isAtLeastAndroid8()) {
            NotificationUtils.updateNotificationChannels(this)
        }

        registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityStarted(activity: Activity) {
        if (mStartedActivities == 0 && !mIsChangingConfiguration) {
            mDataModel.setApplicationInForeground(true)
        }

        mIsChangingConfiguration = false
        mStartedActivities++
    }

    override fun onActivityStopped(activity: Activity) {
        mStartedActivities--

        if (mStartedActivities == 0) {
            if (!activity.isChangingConfigurations) {
                mDataModel.setApplicationInForeground(false)
            } else {
                mIsChangingConfiguration = true
            }
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityResumed(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}

    private fun initDebugAndNightlyDefaults(prefs: SharedPreferences) {
        if (!prefs.contains(KEY_ACCENT_COLOR)) {
            if (BuildConfig.IS_DEBUG_BUILD) {
                prefs.edit().putString(KEY_ACCENT_COLOR, RED_ACCENT_COLOR).apply()
            } else if (BuildConfig.IS_NIGHTLY_BUILD) {
                prefs.edit().putString(KEY_ACCENT_COLOR, PURPLE_ACCENT_COLOR).apply()
            }
        }

        if (!prefs.contains(KEY_LANGUAGE_CODE)) {
            if (BuildConfig.IS_DEBUG_BUILD || BuildConfig.IS_NIGHTLY_BUILD) {
                prefs.edit().putString(KEY_LANGUAGE_CODE, DEBUG_LANGUAGE_CODE).apply()
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(DEBUG_LANGUAGE_CODE))
            }
        }
    }

    private fun applySystemNightMode(theme: String) {
        when (theme) {
            SYSTEM_THEME -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            LIGHT_THEME -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            DARK_THEME -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        }
    }

    companion object {
        private var sInstance: DeskClockApplication? = null

        @JvmStatic
        fun getAppContext(): Context {
            return sInstance!!
        }

        /**
         * Returns the default {@link SharedPreferences} instance from the underlying storage context.
         */
        @JvmStatic
        fun getDefaultSharedPreferences(context: Context): SharedPreferences {
            val appContext = context.applicationContext
            val storageContext: Context

            if (SdkUtils.isAtLeastAndroid7()) {
                // All N devices have split storage areas. Migrate the existing preferences into the new
                // device encrypted storage area if that has not yet occurred.
                storageContext = appContext.createDeviceProtectedStorageContext()
                val name = appContext.packageName + "_preferences"
                val prefsFilename = storageContext.dataDir.toString() + "/shared_prefs/" + name + ".xml"
                val prefs = File(Objects.requireNonNull(Uri.parse(prefsFilename).path))

                if (!prefs.exists()) {
                    if (!storageContext.moveSharedPreferencesFrom(appContext, name)) {
                        LogUtils.wtf("Failed to migrate shared preferences")
                    }
                }
            } else {
                storageContext = appContext
            }

            return PreferenceManager.getDefaultSharedPreferences(storageContext)
        }
    }
}
