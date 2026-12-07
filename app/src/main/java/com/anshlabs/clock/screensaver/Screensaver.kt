/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.screensaver

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.Intent.ACTION_BATTERY_CHANGED
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.service.dreams.DreamService
import android.view.LayoutInflater
import android.view.View
import android.view.ViewTreeObserver.OnPreDrawListener

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.graphics.Insets
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.DeskClockSaverBinding
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.utils.AlarmUtils.Companion.ACTION_NEXT_ALARM_CHANGED_BY_CLOCK
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.ScreensaverUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

class Screensaver : DreamService() {

    private var mBinding: DeskClockSaverBinding? = null

    private lateinit var mPrefs: SharedPreferences
    private val mSettings = ScreensaverSettings()
    private lateinit var mUiDataModel: UiDataModel
    private val mStartPositionUpdater: OnPreDrawListener = StartPositionUpdater()
    private var mPositionUpdater: MoveScreensaverRunnable? = null
    private var mBackgroundAnimator: PulseScreensaverBackgroundRunnable? = null

    /**
     * Runs every midnight or when the time changes and refreshes the date.
     */
    private val mMidnightUpdater = Runnable {
        if (mBinding != null) {
            ScreensaverUtils.refreshAlarmAndDate(
                mBinding!!, mSettings.isUppercase, mSettings.isNextAlarmDisplayed, mSettings.isDateItalic, mSettings.isNextAlarmItalic)
        }
    }

    /**
     * Receiver to alarm clock changes.
     */
    private val mAlarmChangedReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (mBinding != null) {
                ScreensaverUtils.refreshAlarmAndDate(
                    mBinding!!, mSettings.isUppercase, mSettings.isNextAlarmDisplayed, mSettings.isDateItalic, mSettings.isNextAlarmItalic)
            }
        }
    }

    /**
     * Receiver for battery level changes.
     */
    private val mBatteryReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (ACTION_BATTERY_CHANGED == intent.action && mBinding != null) {
                ScreensaverUtils.updateBatteryText(
                    mBinding!!.saverContainer, intent, mSettings.brightnessPercentage, mSettings.batteryColor, mSettings.isBatteryItalic)
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        var customLang: String? = null

        if (AppCompatDelegate.getApplicationLocales().isEmpty()) {
            val prefs = getDefaultSharedPreferences(newBase)
            customLang = SettingsDAO.getLanguageCode(prefs)
        }

        super.attachBaseContext(Utils.getLocalizedContext(newBase, customLang))
    }

    override fun onCreate() {
        super.onCreate()

        LOGGER.v("Screensaver created")

        mPrefs = getDefaultSharedPreferences(this)
        mUiDataModel = UiDataModel.getUiDataModel()
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()

        LOGGER.v("Screensaver attached to window")

        refreshSettings()

        mBinding = DeskClockSaverBinding.inflate(LayoutInflater.from(this))

        // To manually manage insets
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Display within the cutout area
        ThemeUtils.allowDisplayCutout(window)

        setContentView(mBinding!!.getRoot())

        ThemeUtils.hideSystemBars(window, mBinding!!.saverContainer)

        ScreensaverUtils.setupScreensaverView(
            mBinding!!.saverContainer,
            mSettings,
            resources.displayMetrics,
            ThemeUtils.isTablet(),
            ThemeUtils.isLandscape()
        ) {
            mBackgroundAnimator = PulseScreensaverBackgroundRunnable(mBinding!!.screensaverBackgroundImage, mUiDataModel)
            mBackgroundAnimator!!.start()
        }

        mPositionUpdater = MoveScreensaverRunnable(mBinding!!.saverContainer, mBinding!!.mainClock, mUiDataModel)

        applyWindowInsets()

        // We want the screen saver to exit upon user interaction.
        setInteractive(false)
        setFullscreen(true)

        // Setup handlers for time reference changes and date updates.
        val filter = IntentFilter(ACTION_NEXT_ALARM_CHANGED_BY_CLOCK)
        if (SdkUtils.isAtLeastAndroid13()) {
            registerReceiver(mAlarmChangedReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(mAlarmChangedReceiver, filter)
        }

        ScreensaverUtils.refreshAlarmAndDate(
            mBinding!!, mSettings.isUppercase, mSettings.isNextAlarmDisplayed, mSettings.isDateItalic, mSettings.isNextAlarmItalic)

        startPositionUpdater()
        mUiDataModel.addMidnightCallback(mMidnightUpdater, 100L)
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onDreamingStarted() {
        super.onDreamingStarted()

        val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

        if (SdkUtils.isAtLeastAndroid13()) {
            registerReceiver(mBatteryReceiver, batteryFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(mBatteryReceiver, batteryFilter)
        }

        val intent = if (SdkUtils.isAtLeastAndroid13())
            registerReceiver(null, IntentFilter(ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED)
        else
            registerReceiver(null, IntentFilter(ACTION_BATTERY_CHANGED))

        if (intent != null) {
            ScreensaverUtils.updateBatteryText(
                mBinding!!.saverContainer, intent, mSettings.brightnessPercentage, mSettings.batteryColor, mSettings.isBatteryItalic)
        }
    }

    override fun onDreamingStopped() {
        super.onDreamingStopped()
        unregisterReceiver(mBatteryReceiver)
    }

    override fun onDetachedFromWindow() {
        LOGGER.v("Screensaver detached from window")

        mUiDataModel.removePeriodicCallback(mMidnightUpdater)

        stopPositionUpdater()

        if (mBackgroundAnimator != null) {
            mBackgroundAnimator!!.stop()
        }

        // Tear down handlers for time reference changes and date updates.
        unregisterReceiver(mAlarmChangedReceiver)

        mBinding = null

        super.onDetachedFromWindow()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)

        LOGGER.v("Screensaver configuration changed")

        startPositionUpdater()

        if (mBackgroundAnimator != null) {
            mBackgroundAnimator!!.start()
        }
    }

    /**
     * This method adjusts the space occupied by system elements (such as the status bar,
     * navigation bar or screen notch) and adjust the display of the application interface
     * accordingly.
     */
    private fun applyWindowInsets() {
        InsetsUtils.doOnApplyWindowInsets(mBinding!!.mainClock, object : InsetsUtils.OnApplyWindowInsetsListener {
            override fun onApply(v: View, insets: WindowInsetsCompat) {
                // Get the notch insets
                val bars = insets.getInsets(WindowInsetsCompat.Type.displayCutout())

                v.setPadding(bars.left, bars.top, bars.right, 0)
            }
        })
    }

    /**
     * The screensaver container will be drawn shortly. When that draw occurs, the position updater
     * callback will also be executed to choose a random position for the time display as well as
     * schedule future callbacks to move the time display each minute.
     */
    private fun startPositionUpdater() {
        if (mBinding == null) {
            return
        }

        mBinding!!.saverContainer.getViewTreeObserver().addOnPreDrawListener(mStartPositionUpdater)
    }

    /**
     * This activity is no longer in the foreground; position callbacks should be removed.
     */
    private fun stopPositionUpdater() {
        mBinding!!.saverContainer.getViewTreeObserver().removeOnPreDrawListener(mStartPositionUpdater)
        mPositionUpdater!!.stop()
    }

    private fun refreshSettings() {
        mSettings.backgroundImagePath = SettingsDAO.getScreensaverBackgroundImage(mPrefs)
        mSettings.blurIntensity = SettingsDAO.getScreensaverBlurIntensity(mPrefs).toFloat()
        mSettings.clockStyle = SettingsDAO.getScreensaverClockStyle(mPrefs)
        mSettings.areClockSecondsEnabled = SettingsDAO.areScreensaverClockSecondsDisplayed(mPrefs)
        mSettings.brightnessPercentage = SettingsDAO.getScreensaverBrightness(mPrefs)
        mSettings.isUppercase = SettingsDAO.isScreensaverTextUppercaseDisplayed(mPrefs)
        mSettings.activeAccentColor = ThemeUtils.getActiveAccentColor(this,
            SettingsDAO.isAutoNightAccentColorEnabled(mPrefs),
            SettingsDAO.getNightAccentColor(mPrefs),
            SettingsDAO.getAccentColor(mPrefs)
        )

        mSettings.clockDial = SettingsDAO.getScreensaverClockDial(mPrefs)
        mSettings.clockDialMaterial = SettingsDAO.getScreensaverClockDialMaterial(mPrefs)
        mSettings.clockSecondHand = SettingsDAO.getScreensaverClockSecondHand(mPrefs)
        mSettings.analogClockSize = SettingsDAO.getScreensaverAnalogClockSize(mPrefs).toFloat()

        mSettings.isDigitalBold = SettingsDAO.isScreensaverDigitalClockInBold(mPrefs)
        mSettings.isDigitalItalic = SettingsDAO.isScreensaverDigitalClockInItalic(mPrefs)
        mSettings.screensaverTypeface = ScreensaverUtils.getScreensaverClockTypeface(ThemeUtils.loadFont(
            SettingsDAO.getScreensaverDigitalClockFont(mPrefs)), mSettings.isDigitalBold, mSettings.isDigitalItalic)
        mSettings.digitalFontSize = SettingsDAO.getScreensaverDigitalClockFontSize(mPrefs).toFloat()

        mSettings.isDateBold = SettingsDAO.isScreensaverDateInBold(mPrefs)
        mSettings.isDateItalic = SettingsDAO.isScreensaverDateInItalic(mPrefs)

        mSettings.isNextAlarmDisplayed = SettingsDAO.isScreensaverNextAlarmDisplayed(mPrefs)
        mSettings.isNextAlarmBold = SettingsDAO.isScreensaverNextAlarmInBold(mPrefs)
        mSettings.isNextAlarmItalic = SettingsDAO.isScreensaverNextAlarmInItalic(mPrefs)

        mSettings.isBatteryDisplayed = SettingsDAO.isScreensaverBatteryDisplayed(mPrefs)
        mSettings.isBatteryBold = SettingsDAO.isScreensaverBatteryInBold(mPrefs)
        mSettings.isBatteryItalic = SettingsDAO.isScreensaverBatteryInItalic(mPrefs)

        val isDynamicColors = SettingsDAO.areScreensaverClockDynamicColors(mPrefs)
        val isMaterialAnalogClock = mSettings.clockStyle == DataModel.ClockStyle.ANALOG_MATERIAL
        val inversePrimaryColor = ContextCompat.getColor(this, R.color.md_theme_inversePrimary)

        mSettings.clockColor = if (isDynamicColors)
            inversePrimaryColor
        else
            SettingsDAO.getScreensaverClockColorPicker(mPrefs)

        mSettings.dateColor = if (isDynamicColors && !isMaterialAnalogClock)
            inversePrimaryColor
        else
            SettingsDAO.getScreensaverDateColorPicker(mPrefs)

        mSettings.nextAlarmColor = if (isDynamicColors && !isMaterialAnalogClock)
            inversePrimaryColor
        else
            SettingsDAO.getScreensaverNextAlarmColorPicker(mPrefs)

        mSettings.batteryColor = if (isDynamicColors && !isMaterialAnalogClock)
            inversePrimaryColor
        else
            SettingsDAO.getScreensaverBatteryColorPicker(mPrefs)
    }

    private inner class StartPositionUpdater : OnPreDrawListener {
        /**
         * This callback occurs after initial layout has completed. It is an appropriate place to
         * select a random position for the main clock and schedule future callbacks to update
         * its position.
         *
         * @return `true` to continue with the drawing pass
         */
        override fun onPreDraw(): Boolean {
            if (mBinding!!.saverContainer.getViewTreeObserver().isAlive()) {
                // (Re)start the periodic position updater.
                mPositionUpdater!!.start()

                // This listener must now be removed to avoid starting the position updater again.
                mBinding!!.saverContainer.getViewTreeObserver().removeOnPreDrawListener(mStartPositionUpdater)
            }
            return true
        }
    }

    companion object {
        private val LOGGER = LogUtils.Logger("Screensaver")
    }
}
