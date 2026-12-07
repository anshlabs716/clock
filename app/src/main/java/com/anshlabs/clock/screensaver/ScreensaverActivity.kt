/*
 * Copyright (C) 2012 The Android Open Source Project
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
import android.os.BatteryManager.EXTRA_PLUGGED
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver.OnPreDrawListener
import android.view.Window
import android.view.WindowManager

import androidx.core.content.ContextCompat
import androidx.core.graphics.Insets
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.BaseActivity
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.DeskClockSaverBinding
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.utils.AlarmUtils.Companion.ACTION_NEXT_ALARM_CHANGED_BY_CLOCK
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.ScreensaverUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils

import java.util.Objects

class ScreensaverActivity : BaseActivity() {

    private var mBinding: DeskClockSaverBinding? = null

    private val mSettings = ScreensaverSettings()

    private val mStartPositionUpdater: OnPreDrawListener = StartPositionUpdater()

    private val mIntentReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            LOGGER.v("ScreensaverActivity onReceive, action: " + intent.action)

            when (Objects.requireNonNull(intent.action)) {
                Intent.ACTION_POWER_CONNECTED -> updateWakeLock(true)
                Intent.ACTION_POWER_DISCONNECTED -> updateWakeLock(false)
                Intent.ACTION_USER_PRESENT -> finish()
                ACTION_NEXT_ALARM_CHANGED_BY_CLOCK -> {
                    if (mBinding != null) {
                        ScreensaverUtils.refreshAlarmAndDate(mBinding!!, mSettings.isUppercase, mSettings.isNextAlarmDisplayed,
                            mSettings.isDateItalic, mSettings.isNextAlarmItalic)
                    }
                }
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

    /**
     * Runs every midnight or when the time changes and refreshes the date.
     */
    private val mMidnightUpdater = Runnable {
        if (mBinding != null) {
            ScreensaverUtils.refreshAlarmAndDate(
                mBinding!!, mSettings.isUppercase, mSettings.isNextAlarmDisplayed, mSettings.isDateItalic, mSettings.isNextAlarmItalic)
        }
    }

    private var mPositionUpdater: MoveScreensaverRunnable? = null
    private var mBackgroundAnimator: PulseScreensaverBackgroundRunnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        refreshSettings()

        mBinding = DeskClockSaverBinding.inflate(layoutInflater)

        setContentView(mBinding!!.getRoot())

        ThemeUtils.hideSystemBars(window, window.getDecorView())

        ScreensaverUtils.setupScreensaverView(
            mBinding!!.saverContainer,
            mSettings,
            resources.displayMetrics,
            ThemeUtils.isTablet(),
            ThemeUtils.isLandscape()
        ) {
            mBackgroundAnimator = PulseScreensaverBackgroundRunnable(mBinding!!.screensaverBackgroundImage, getUiDataModel())
            mBackgroundAnimator!!.start()
        }

        mPositionUpdater = MoveScreensaverRunnable(mBinding!!.saverContainer, mBinding!!.mainClock, getUiDataModel())

        applyWindowInsets()

        val intent = getIntent()
        if (intent != null) {
            val eventLabel = intent.getIntExtra(Events.EXTRA_EVENT_LABEL, 0)
            Events.sendScreensaverEvent(R.string.action_show, eventLabel)
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onStart() {
        super.onStart()

        val filter = IntentFilter()
        filter.addAction(Intent.ACTION_POWER_CONNECTED)
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED)
        filter.addAction(Intent.ACTION_USER_PRESENT)
        filter.addAction(ACTION_NEXT_ALARM_CHANGED_BY_CLOCK)

        if (SdkUtils.isAtLeastAndroid13()) {
            registerReceiver(mIntentReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(mBatteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(mIntentReceiver, filter)
            registerReceiver(mBatteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }
    }

    override fun onResume() {
        super.onResume()

        ScreensaverUtils.refreshAlarmAndDate(
            mBinding!!, mSettings.isUppercase, mSettings.isNextAlarmDisplayed, mSettings.isDateItalic, mSettings.isNextAlarmItalic)

        startPositionUpdater()

        if (mBackgroundAnimator != null) {
            mBackgroundAnimator!!.start()
        }

        getUiDataModel().addMidnightCallback(mMidnightUpdater, 100L)

        val intent = if (SdkUtils.isAtLeastAndroid13())
            registerReceiver(null, IntentFilter(ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED)
        else
            registerReceiver(null, IntentFilter(ACTION_BATTERY_CHANGED))
        val pluggedIn = intent != null && intent.getIntExtra(EXTRA_PLUGGED, 0) != 0
        updateWakeLock(pluggedIn)

        if (intent != null) {
            ScreensaverUtils.updateBatteryText(
                mBinding!!.saverContainer, intent, mSettings.brightnessPercentage, mSettings.batteryColor, mSettings.isBatteryItalic)
        }
    }

    override fun onPause() {
        super.onPause()

        getUiDataModel().removePeriodicCallback(mMidnightUpdater)

        stopPositionUpdater()

        if (mBackgroundAnimator != null) {
            mBackgroundAnimator!!.stop()
        }
    }

    override fun onStop() {
        unregisterReceiver(mIntentReceiver)
        unregisterReceiver(mBatteryReceiver)
        super.onStop()
    }

    override fun onDestroy() {
        mBinding = null

        super.onDestroy()
    }

    override fun onUserInteraction() {
        // We want the screen saver to exit upon user interaction.
        finish()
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
     * @param pluggedIn `true` if the device is currently plugged in to a charger
     */
    private fun updateWakeLock(pluggedIn: Boolean) {
        val win: Window = window
        val winParams = win.getAttributes()

        val insetsController = WindowCompat.getInsetsController(win, win.getDecorView())
        insetsController.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE)
        insetsController.hide(WindowInsetsCompat.Type.systemBars())

        if (SdkUtils.isBeforeAndroid11()) {
            //noinspection deprecation
            @Suppress("DEPRECATION")
            winParams.flags = winParams.flags or WindowManager.LayoutParams.FLAG_FULLSCREEN
        }

        val flags = getWindowFlags()
        val shouldScreenRemainOn = pluggedIn || SettingsDAO.shouldScreensaverScreenRemainOn(getPrefs())

        if (SdkUtils.isAtLeastAndroid81()) {
            setShowWhenLocked(shouldScreenRemainOn)
            setTurnScreenOn(shouldScreenRemainOn)
        }

        if (shouldScreenRemainOn) {
            winParams.flags = winParams.flags or flags
        } else {
            winParams.flags = winParams.flags and flags.inv()
        }

        win.setAttributes(winParams)
    }

    /**
     * Returns the flags to apply for modern versions of Android (API 27 and above).
     *
     *
     * Use official methods like [setShowWhenLocked] and [setTurnScreenOn]
     * to manage lock screen display and screen wake-up.
     *
     * @return the flags to apply to the window to keep the screen active.
     */
    private fun getWindowFlags(): Int {
        if (SdkUtils.isAtLeastAndroid81()) {
            return WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
        } else {
            return getLegacyWindowFlags()
        }
    }

    /**
     * @return the flags to apply to the window to keep the screen active (before API 27).
     */
    @Suppress("DEPRECATION")
    private fun getLegacyWindowFlags(): Int {
        return (WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
            or WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
            or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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
        mSettings.backgroundImagePath = SettingsDAO.getScreensaverBackgroundImage(getPrefs())
        mSettings.blurIntensity = SettingsDAO.getScreensaverBlurIntensity(getPrefs()).toFloat()
        mSettings.clockStyle = SettingsDAO.getScreensaverClockStyle(getPrefs())
        mSettings.areClockSecondsEnabled = SettingsDAO.areScreensaverClockSecondsDisplayed(getPrefs())
        mSettings.brightnessPercentage = SettingsDAO.getScreensaverBrightness(getPrefs())
        mSettings.isUppercase = SettingsDAO.isScreensaverTextUppercaseDisplayed(getPrefs())
        mSettings.activeAccentColor = getActiveAccentColor()

        mSettings.clockDial = SettingsDAO.getScreensaverClockDial(getPrefs())
        mSettings.clockDialMaterial = SettingsDAO.getScreensaverClockDialMaterial(getPrefs())
        mSettings.clockSecondHand = SettingsDAO.getScreensaverClockSecondHand(getPrefs())
        mSettings.analogClockSize = SettingsDAO.getScreensaverAnalogClockSize(getPrefs()).toFloat()

        mSettings.isDigitalBold = SettingsDAO.isScreensaverDigitalClockInBold(getPrefs())
        mSettings.isDigitalItalic = SettingsDAO.isScreensaverDigitalClockInItalic(getPrefs())
        mSettings.screensaverTypeface = ScreensaverUtils.getScreensaverClockTypeface(ThemeUtils.loadFont(
            SettingsDAO.getScreensaverDigitalClockFont(getPrefs())), mSettings.isDigitalBold, mSettings.isDigitalItalic)
        mSettings.digitalFontSize = SettingsDAO.getScreensaverDigitalClockFontSize(getPrefs()).toFloat()

        mSettings.isDateBold = SettingsDAO.isScreensaverDateInBold(getPrefs())
        mSettings.isDateItalic = SettingsDAO.isScreensaverDateInItalic(getPrefs())

        mSettings.isNextAlarmDisplayed = SettingsDAO.isScreensaverNextAlarmDisplayed(getPrefs())
        mSettings.isNextAlarmBold = SettingsDAO.isScreensaverNextAlarmInBold(getPrefs())
        mSettings.isNextAlarmItalic = SettingsDAO.isScreensaverNextAlarmInItalic(getPrefs())

        mSettings.isBatteryDisplayed = SettingsDAO.isScreensaverBatteryDisplayed(getPrefs())
        mSettings.isBatteryBold = SettingsDAO.isScreensaverBatteryInBold(getPrefs())
        mSettings.isBatteryItalic = SettingsDAO.isScreensaverBatteryInItalic(getPrefs())

        val isDynamicColors = SettingsDAO.areScreensaverClockDynamicColors(getPrefs())
        val isMaterialAnalogClock = mSettings.clockStyle == DataModel.ClockStyle.ANALOG_MATERIAL
        val inversePrimaryColor = ContextCompat.getColor(this, R.color.md_theme_inversePrimary)

        mSettings.clockColor = if (isDynamicColors)
            inversePrimaryColor
        else
            SettingsDAO.getScreensaverClockColorPicker(getPrefs())

        mSettings.dateColor = if (isDynamicColors && !isMaterialAnalogClock)
            inversePrimaryColor
        else
            SettingsDAO.getScreensaverDateColorPicker(getPrefs())

        mSettings.nextAlarmColor = if (isDynamicColors && !isMaterialAnalogClock)
            inversePrimaryColor
        else
            SettingsDAO.getScreensaverNextAlarmColorPicker(getPrefs())

        mSettings.batteryColor = if (isDynamicColors && !isMaterialAnalogClock)
            inversePrimaryColor
        else
            SettingsDAO.getScreensaverBatteryColorPicker(getPrefs())
    }

    private inner class StartPositionUpdater : OnPreDrawListener {
        /**
         * This callback occurs after initial layout has completed. It is an appropriate place to
         * select a random position for the main clock view and schedule future callbacks to update
         * its position.
         *
         * @return `true` to continue with the drawing pass
         */
        override fun onPreDraw(): Boolean {
            if (mBinding!!.saverContainer.getViewTreeObserver().isAlive()) {
                // Start the periodic position updater.
                mPositionUpdater!!.start()

                // This listener must now be removed to avoid starting the position updater again.
                mBinding!!.saverContainer.getViewTreeObserver().removeOnPreDrawListener(mStartPositionUpdater)
            }
            return true
        }
    }

    companion object {
        private val LOGGER = LogUtils.Logger("ScreensaverActivity")
    }
}
