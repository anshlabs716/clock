/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.session.MediaSession
import android.os.Bundle
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.View.GONE
import android.view.View.INVISIBLE
import android.view.View.VISIBLE
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView

import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.Insets
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.WindowInsetsCompat
import androidx.transition.TransitionManager

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseActivity
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.data.TimerListener
import com.anshlabs.clock.databinding.ExpiredTimersActivityBinding
import com.anshlabs.clock.databinding.TimerItemBinding
import com.anshlabs.clock.databinding.TimerItemCompactBinding
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils

import java.io.File

/**
 * This activity is designed to be shown over the lock screen. As such, it displays the expired
 * timers and a single button to reset them all. Each expired timer can also be reset to one minute
 * with a button in the user interface. All other timer operations are disabled in this activity.
 */
class ExpiredTimersActivity : BaseActivity(), SensorEventListener {

    private var mBinding: ExpiredTimersActivityBinding? = null

    private var mCardStyleConfig: UiConfig.CardStyle? = null
    private var mTimerFontPath: String? = null
    private var mTimerTimeTypeface: Typeface? = null
    private var mAreTimerButtonPositionsInverted = false
    private var mIsIndicatorStateDisplayed = false
    private var mColorPaused = 0
    private var mColorRunning = 0
    private var mColorExpired = 0
    private var mColorMissed = 0
    private var mMargin10 = 0
    private var mMargin2 = 0
    private var mActivityStartTime: Long = 0
    private var mMediaSession: MediaSession? = null
    private var mSensorManager: SensorManager? = null
    private var mProximitySensor: Sensor? = null
    private var mShouldLockTimerButtons = false
    private var mPowerBtnReceiverRegistered = false

    /**
     * Scheduled to update the timers while at least one is expired.
     */
    private val mTimeUpdateRunnable: Runnable = TimeUpdateRunnable()

    /**
     * Updates the timers displayed in this activity as the backing data changes.
     */
    private val mTimerChangeWatcher: TimerListener = TimerChangeWatcher()

    /**
     * The scene root for transitions when expired timers are added/removed from this container.
     */
    private var mExpiredTimersScrollView: ViewGroup? = null

    private val mPowerBtnReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != null) {
                if (intent.action.equals(Intent.ACTION_SCREEN_OFF)) {
                    // Ignore immediate screen-off events to prevent the proximity sensor from instantly dismissing
                    // the timer if the device wakes up in a pocket or face down.
                    if (SystemClock.elapsedRealtime() - mActivityStartTime < POWER_BUTTON_ACTIVATION_DELAY) {
                        LogUtils.v("Ignored ACTION_SCREEN_OFF due to grace period.")
                        return
                    }

                    getDataModel().resetOrDeleteExpiredTimers(R.string.label_hardware_button)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mActivityStartTime = SystemClock.elapsedRealtime()

        mBinding = ExpiredTimersActivityBinding.inflate(layoutInflater)

        mCardStyleConfig = getCardStyleConfig()

        mShouldLockTimerButtons = SettingsDAO.shouldLockTimerButtonsWithProximitySensor(getPrefs())
        mTimerFontPath = SettingsDAO.getTimerDurationFont(getPrefs())
        mAreTimerButtonPositionsInverted = SettingsDAO.areTimerButtonPositionsInverted(getPrefs())
        mIsIndicatorStateDisplayed = SettingsDAO.isTimerStateIndicatorDisplayed(getPrefs())
        mColorPaused = SettingsDAO.getPausedTimerIndicatorColor(getPrefs())
        mColorRunning = SettingsDAO.getRunningTimerIndicatorColor(getPrefs())
        mColorExpired = SettingsDAO.getExpiredTimerIndicatorColor(getPrefs())
        mColorMissed = SettingsDAO.getMissedTimerIndicatorColor(getPrefs())
        mMargin10 = dpToPx(10f, getDisplayMetrics()).toInt()
        mMargin2 = dpToPx(2f, getDisplayMetrics()).toInt()

        // Register Power button (screen off) intent receiver
        if (SettingsDAO.isExpiredTimerResetWithPowerButton(getPrefs())) {
            val powerFilter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            if (SdkUtils.isAtLeastAndroid13()) {
                registerReceiver(mPowerBtnReceiver, powerFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(mPowerBtnReceiver, powerFilter)
            }

            mPowerBtnReceiverRegistered = true
        }

        mSensorManager = applicationContext.getSystemService(SensorManager::class.java)

        if (mSensorManager != null) {
            mProximitySensor = mSensorManager!!.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        }

        initHeadphonesButton()

        val expiredTimers = getExpiredTimers()

        // If no expired timers, finish
        if (expiredTimers.isEmpty()) {
            LogUtils.i("No expired timers, skipping display.")
            finish()
            return
        }

        if (SdkUtils.isAtLeastAndroid81()) {
            setTurnScreenOn(true)
            setShowWhenLocked(true)
        } else {
            //noinspection deprecation
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Honor rotation on tablets; fix the orientation on phones.
        if (isPortrait()) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_NOSENSOR)
        }

        setContentView(mBinding!!.getRoot())

        window.setBackgroundDrawable(ColorDrawable(ThemeUtils.getNightBackgroundColor(this, getActiveAccentColor())))

        if (mBinding!!.expiredTimersScrollVertical != null) {
            mExpiredTimersScrollView = mBinding!!.expiredTimersScrollVertical
        } else {
            mExpiredTimersScrollView = mBinding!!.expiredTimersScrollHorizontal
        }

        if (SettingsDAO.isTimerRingtoneTitleDisplayed(getPrefs())) {
            displayRingtoneTitle()
            mBinding!!.ringtoneLayout.visibility = VISIBLE
        }

        initTimerBackground()

        // Create views for each of the expired timers.
        for (timer in expiredTimers) {
            addTimer(timer)
        }

        ThemeUtils.hideSystemBars(window, window.decorView)

        applyWindowInsets()

        // Update views in response to timer data changes.
        getDataModel().addTimerListener(mTimerChangeWatcher)
    }

    override fun onResume() {
        super.onResume()

        if (mShouldLockTimerButtons) {
            if (mSensorManager != null && mProximitySensor != null) {
                mSensorManager!!.registerListener(this, mProximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }

        startUpdatingTime()
    }

    override fun onPause() {
        super.onPause()

        if (mSensorManager != null && mProximitySensor != null) {
            mSensorManager!!.unregisterListener(this, mProximitySensor)
        }

        stopUpdatingTime()
    }

    override fun onDestroy() {
        if (mPowerBtnReceiverRegistered) {
            unregisterReceiver(mPowerBtnReceiver)
            mPowerBtnReceiverRegistered = false
        }

        getDataModel().removeTimerListener(mTimerChangeWatcher)

        mTimerTimeTypeface = null

        mExpiredTimersScrollView = null

        mBinding = null

        if (mMediaSession != null) {
            mMediaSession!!.setActive(false)
            mMediaSession!!.release()
            mMediaSession = null
        }

        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        when (event.getKeyCode()) {
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
            KeyEvent.KEYCODE_CAMERA,
            KeyEvent.KEYCODE_FOCUS
            -> {
                if (SettingsDAO.isExpiredTimerResetWithVolumeButtons(getPrefs())) {
                    if (event.action == KeyEvent.ACTION_UP) {
                        getDataModel().resetOrDeleteExpiredTimers(R.string.label_hardware_button)
                    }
                    return true
                }
            }

            KeyEvent.KEYCODE_HEADSETHOOK -> {
                if (SettingsDAO.isExpiredTimerResetWithHeadphonesButton(getPrefs())) {
                    if (event.action == KeyEvent.ACTION_UP) {
                        getDataModel().resetOrDeleteExpiredTimers(R.string.label_hardware_button)
                    }
                    return true
                }
            }
        }

        return super.dispatchKeyEvent(event)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!mShouldLockTimerButtons) {
            return
        }

        if (event.sensor.getType() == Sensor.TYPE_PROXIMITY) {
            val distance = event.values[0]
            val isCovered = distance < mProximitySensor!!.maximumRange

            if (isCovered) {
                window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                LogUtils.v("Proximity sensor covered: Touch DISABLED")
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                LogUtils.v("Proximity sensor cleared: Touch ENABLED")
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
    }

    override fun getFontsConfig(): UiConfig.Fonts {
        return UiConfig.Fonts(
            getGeneralTypeface(),
            getGeneralBoldTypeface(),
            null,
            getTimerTypeface(),
            null,
            null
        )
    }

    private fun initTimerBackground() {
        val isTransparent = SettingsDAO.isTimerBackgroundTransparent(getPrefs())
        val imagePath = SettingsDAO.getTimerBackgroundImage(getPrefs())

        if (isTransparent) {
            mBinding!!.timerBackgroundImage.visibility = View.GONE
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            return
        }

        if (TextUtils.isEmpty(imagePath)) {
            mBinding!!.timerBackgroundImage.visibility = View.GONE
            return
        }

        val blurIntensity = SettingsDAO.getTimerBlurIntensity(getPrefs())

        mBinding!!.timerBackgroundImage.visibility = View.GONE

        AppExecutors.getBackgroundPool().execute {
            val imageFile = File(imagePath!!) // unreachable when null: isEmpty(imagePath) returns early
            var bitmap: Bitmap? = null

            if (imageFile.exists()) {
                bitmap = BitmapFactory.decodeFile(imageFile.getAbsolutePath())
            }

            val finalBitmap = bitmap

            AppExecutors.getMainThread().post {
                if (isFinishing || isDestroyed) {
                    return@post
                }

                if (finalBitmap != null) {
                    mBinding!!.timerBackgroundImage.visibility = View.VISIBLE
                    mBinding!!.timerBackgroundImage.setImageBitmap(finalBitmap)

                    if (SdkUtils.isAtLeastAndroid12() && blurIntensity != DEFAULT_BLUR_INTENSITY) {
                        val blur = RenderEffect.createBlurEffect(blurIntensity.toFloat(), blurIntensity.toFloat(), Shader.TileMode.CLAMP)
                        mBinding!!.timerBackgroundImage.setRenderEffect(blur)
                    }
                } else {
                    LogUtils.e("Image file not found or Bitmap null for path: " + imagePath)
                }
            }
        }
    }

    private fun initHeadphonesButton() {
        val isAutoRouting = SettingsDAO.isAutoRoutingToExternalAudioDevice(getPrefs())
        val isExpiredTimerResetWithHeadphonesButton = SettingsDAO.isExpiredTimerResetWithHeadphonesButton(getPrefs())

        if (isAutoRouting && isExpiredTimerResetWithHeadphonesButton) {
            mMediaSession = RingtoneUtils.createMediaSession(this, "TimerMediaSession") {
                getDataModel().resetOrDeleteExpiredTimers(R.string.label_hardware_button)
            }
        }
    }

    /**
     * This method adjusts the space occupied by system elements (such as the status bar,
     * navigation bar or screen notch) and adjust the display of the application interface
     * accordingly.
     */
    private fun applyWindowInsets() {
        InsetsUtils.doOnApplyWindowInsets(mExpiredTimersScrollView!!, object : InsetsUtils.OnApplyWindowInsetsListener {
            override fun onApply(v: View, insets: WindowInsetsCompat) {
                // Get the system bar and notch insets
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())

                v.setPadding(bars.left, bars.top, bars.right, 0)
            }
        })
    }

    /**
     * Display ringtone title if enabled in Timer settings.
     */
    private fun displayRingtoneTitle() {
        val silent = RingtoneUtils.RINGTONE_SILENT == getDataModel().getTimerRingtoneUri()
        val iconRingtone: Drawable? = if (silent)
            AppCompatResources.getDrawable(this, R.drawable.ic_ringtone_silent)
        else
            AppCompatResources.getDrawable(this, R.drawable.ic_music_note)
        val iconRingtoneSize = dpToPx(24f, getDisplayMetrics()).toInt()
        val ringtoneTitleColor = SettingsDAO.getTimerRingtoneTitleColor(getPrefs())
        val shadowOffset = SettingsDAO.getTimerShadowOffset(getPrefs())
        val shadowRadius = shadowOffset * 0.5f
        val shadowColor = SettingsDAO.getTimerShadowColor(getPrefs())

        if (iconRingtone != null) {
            iconRingtone.setTint(ringtoneTitleColor)

            if (SettingsDAO.isTimerTextShadowDisplayed(getPrefs())) {
                // Convert the drawable to a bitmap
                val iconBitmap = Bitmap.createBitmap(iconRingtoneSize, iconRingtoneSize, Bitmap.Config.ARGB_8888)
                val iconCanvas = Canvas(iconBitmap)
                iconRingtone.setBounds(0, 0, iconRingtoneSize, iconRingtoneSize)
                iconRingtone.draw(iconCanvas)

                // Create the alpha mask for the shadow
                val shadowBitmap = iconBitmap.extractAlpha()
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                shadowPaint.color = shadowColor
                shadowPaint.maskFilter = BlurMaskFilter(shadowRadius * 1.5f, BlurMaskFilter.Blur.NORMAL)

                // Create the final bitmap with space for the shadow
                val finalWidth = iconRingtoneSize + shadowOffset
                val finalHeight = iconRingtoneSize + shadowOffset
                val finalBitmap = Bitmap.createBitmap(finalWidth, finalHeight, Bitmap.Config.ARGB_8888)
                val finalCanvas = Canvas(finalBitmap)

                // Draw the blurred shadow with an offset
                finalCanvas.drawBitmap(shadowBitmap, shadowOffset.toFloat(), shadowOffset.toFloat(), shadowPaint)

                // Draw the normal icon on top
                finalCanvas.drawBitmap(iconBitmap, 0f, 0f, null)

                // Apply the result to the ImageView
                mBinding!!.ringtoneIcon.setImageBitmap(finalBitmap)

                mBinding!!.ringtoneTitle.setShadowLayer(shadowRadius, shadowOffset.toFloat(), shadowOffset.toFloat(), shadowColor)
            } else {
                mBinding!!.ringtoneIcon.setImageDrawable(iconRingtone)
            }
        }

        mBinding!!.ringtoneTitle.text = getDataModel().getTimerRingtoneTitle()
        mBinding!!.ringtoneTitle.setTypeface(getGeneralBoldTypeface())
        mBinding!!.ringtoneTitle.setTextColor(ringtoneTitleColor)
        // Allow text scrolling (all other attributes are indicated in the "expired_timers_activity.xml" file)
        mBinding!!.ringtoneTitle.isSelected = true
    }

    /**
     * Post the first runnable to update times within the UI. It will reschedule itself as needed.
     */
    private fun startUpdatingTime() {
        // Ensure only one copy of the runnable is ever scheduled by first stopping updates.
        stopUpdatingTime()
        mBinding!!.expiredTimersList.post(mTimeUpdateRunnable)
    }

    /**
     * Remove the runnable that updates times within the UI.
     */
    private fun stopUpdatingTime() {
        mBinding!!.expiredTimersList.removeCallbacks(mTimeUpdateRunnable)
    }

    /**
     * Create and add a new view that corresponds with the given `timer`.
     */
    private fun addTimer(timer: Timer) {
        TransitionManager.beginDelayedTransition(mExpiredTimersScrollView!!)

        val timerId = timer.getId()
        val isCompact = SettingsDAO.isCompactTimersDisplayed(getPrefs()) && !SettingsDAO.isSingleTimerModeEnabled(getPrefs())
        val useCompactLayout = isPortrait() && isCompact
        val fonts = getFontsConfig()
        val timerFont = if (fonts.timerFont != null) fonts.timerFont else fonts.bold

        val timerView: BaseTimerItem
        val labelView: TextView
        val addTimeButton: View
        val resetButton: View
        val playPauseButton: View
        val stopButton: View?

        if (useCompactLayout) {
            val compactBinding = TimerItemCompactBinding.inflate(
                layoutInflater, mBinding!!.expiredTimersList, false)

            val compactView: TimerItemCompact = compactBinding.getRoot()
            compactView.setButtonPosition(mAreTimerButtonPositionsInverted, isRtl())

            timerView = compactView
            labelView = compactBinding.timerLabel
            addTimeButton = compactBinding.timerAddTimeButton
            resetButton = compactBinding.resetButton
            playPauseButton = compactBinding.playPauseButton
            stopButton = compactBinding.stopButton
        } else {
            val normalBinding = TimerItemBinding.inflate(
                layoutInflater, mBinding!!.expiredTimersList, false)

            val normalView: TimerItem = normalBinding.getRoot()
            normalView.setButtonPosition(mAreTimerButtonPositionsInverted, isTablet(), !isPortrait(), false, isRtl())

            timerView = normalView
            labelView = normalBinding.timerLabel
            addTimeButton = normalBinding.timerAddTimeButton
            resetButton = normalBinding.resetButton
            playPauseButton = normalBinding.playPauseButton
            stopButton = null
        }

        timerView.checkIsLandscapePhone(isLandscape() && !isTablet())
        timerView.checkIsSingleTimer(false)
        timerView.setGeneralFonts(getGeneralTypeface(), getGeneralBoldTypeface())
        timerView.setTimerTimeFont(timerFont)
        timerView.displayDeleteButton(false)
        timerView.setIndicatorStateDisplay(mIsIndicatorStateDisplayed)
        timerView.setIndicatorColors(mColorPaused, mColorRunning, mColorExpired, mColorMissed)
        timerView.bindTimer(timer, false)

        // Store the timer id as a tag on the view so it can be located on delete.
        timerView.setId(timerId)

        mBinding!!.expiredTimersList.addView(timerView)

        // Hide the label hint for expired timers.
        labelView.visibility = if (TextUtils.isEmpty(timer.getLabel())) GONE else VISIBLE

        // Add logic to the "Add Minute Or Hour" button.
        addTimeButton.setOnClickListener { v ->
            val timer1 = getDataModel().getTimer(timerId)
            getDataModel().addCustomTimeToTimer(timer1!!)
        }

        // Add logic to hide the "Reset" buttons
        resetButton.visibility = INVISIBLE

        // Add logic to the "Stop" button
        val resetOrDeleteExpiredTimersListener = View.OnClickListener { v ->
            val timer1 = getDataModel().getTimer(timerId)
            getDataModel().resetOrDeleteExpiredTimers(R.string.label_deskclock)
            removeTimer(timer1!!)
        }

        playPauseButton.setOnClickListener(resetOrDeleteExpiredTimersListener)

        if (stopButton != null) {
            stopButton.setOnClickListener(resetOrDeleteExpiredTimersListener)
        }

        // If the first timer was just added, center it.
        val expiredTimers = getExpiredTimers()
        if (expiredTimers.size == 1) {
            centerFirstTimer()
        } else if (expiredTimers.size == 2) {
            uncenterFirstTimer()
        }

        updateAllTimerBackgrounds()
    }

    /**
     * Remove an existing view that corresponds with the given `timer`.
     */
    private fun removeTimer(timer: Timer) {
        TransitionManager.beginDelayedTransition(mExpiredTimersScrollView!!)

        val timerId = timer.getId()
        val count = mBinding!!.expiredTimersList.getChildCount()
        for (i in 0 until count) {
            val timerView = mBinding!!.expiredTimersList.getChildAt(i)
            if (timerView.getId() == timerId) {
                mBinding!!.expiredTimersList.removeView(timerView)
                break
            }
        }

        // If the second last timer was just removed, center the last timer.
        val expiredTimers = getExpiredTimers()
        if (expiredTimers.isEmpty()) {
            finish()
        } else if (expiredTimers.size == 1) {
            centerFirstTimer()
        }

        updateAllTimerBackgrounds()
    }

    /**
     * Center the single timer.
     */
    private fun centerFirstTimer() {
        val lp = mBinding!!.expiredTimersList.layoutParams as FrameLayout.LayoutParams
        lp.gravity = Gravity.CENTER
        mBinding!!.expiredTimersList.requestLayout()
    }

    /**
     * Display the multiple timers as a scrollable list.
     */
    private fun uncenterFirstTimer() {
        val lp = mBinding!!.expiredTimersList.layoutParams as FrameLayout.LayoutParams
        lp.gravity = Gravity.NO_GRAVITY
        mBinding!!.expiredTimersList.requestLayout()
    }

    private fun updateAllTimerBackgrounds() {
        val totalCount = mBinding!!.expiredTimersList.getChildCount()

        if (totalCount == 0) {
            return
        }

        val isPhoneInLandscapeMode = !isTablet() && !isPortrait()
        val isTabletOrPortrait = isTablet() || isPortrait()

        for (i in 0 until totalCount) {
            val child = mBinding!!.expiredTimersList.getChildAt(i)
            child.setBackground(if (isPhoneInLandscapeMode)
                ThemeUtils.expressiveCardBackgroundForLandscape(
                    this,
                    getDisplayMetrics(),
                    mCardStyleConfig!!.isBackgroundDisplayed,
                    mCardStyleConfig!!.isBorderDisplayed,
                    mCardStyleConfig!!.isAmoledDarkMode,
                    i,
                    totalCount)
            else
                ThemeUtils.expressiveCardBackground(
                    this,
                    getDisplayMetrics(),
                    mCardStyleConfig!!.isBackgroundDisplayed,
                    mCardStyleConfig!!.isBorderDisplayed,
                    mCardStyleConfig!!.isAmoledDarkMode,
                    i,
                    totalCount)
            )

            val layoutParams = child.getLayoutParams()
            if (layoutParams is ViewGroup.MarginLayoutParams) {
                if (isTabletOrPortrait) {
                    layoutParams.leftMargin = mMargin10
                    layoutParams.rightMargin = mMargin10
                    layoutParams.topMargin = if (i > 0) mMargin2 else 0
                } else {
                    layoutParams.leftMargin = if (i > 0) mMargin2 else 0
                    layoutParams.rightMargin = 0
                    layoutParams.topMargin = 0
                }

                layoutParams.bottomMargin = 0

                child.setLayoutParams(layoutParams)
            }
        }
    }

    /**
     * Lazy loading for the bold timer font.
     *
     * @return the bold timer font.
     */
    protected fun getTimerTypeface(): Typeface {
        if (mTimerTimeTypeface == null) {
            mTimerTimeTypeface = ThemeUtils.boldTypeface(mTimerFontPath)
        }

        return mTimerTimeTypeface!!
    }

    private fun getExpiredTimers(): List<Timer> {
        return getDataModel().getExpiredTimers()
    }

    /**
     * Periodically refreshes the state of each timer.
     */
    private inner class TimeUpdateRunnable : Runnable {
        override fun run() {
            val count = mBinding!!.expiredTimersList.getChildCount()

            for (i in 0 until count) {
                val child = mBinding!!.expiredTimersList.getChildAt(i)

                val timerId = child.getId()
                val timer = getDataModel().getTimer(timerId)

                if (timer != null && child is BaseTimerItem) {
                    child.updateTimeDisplay(timer, false)
                }
            }

            // Try to maintain a consistent period of time between redraws.
            mBinding!!.expiredTimersList.postDelayed(this, 500L)
        }
    }

    /**
     * Adds and removes expired timers from this activity based on their state changes.
     */
    private inner class TimerChangeWatcher : TimerListener {
        override fun timerAdded(timer: Timer) {
            if (timer.isExpired()) {
                addTimer(timer)
            }
        }

        override fun timerUpdated(before: Timer, after: Timer) {
            if (!before.isExpired() && after.isExpired()) {
                addTimer(after)
            } else if (before.isExpired() && !after.isExpired()) {
                removeTimer(before)
            }
        }

        override fun timerRemoved(timer: Timer) {
            if (timer.isExpired()) {
                removeTimer(timer)
            }
        }
    }

    companion object {
        private const val POWER_BUTTON_ACTIVATION_DELAY = 1500L
    }
}
