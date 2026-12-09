/*
 * Copyright (C) 2014 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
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
import android.media.AudioManager
import android.media.session.MediaSession
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.util.TypedValue
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator

import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.TextViewCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseActivity
import com.anshlabs.clock.controller.AlarmMathMissionController
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.DataModel.HeadphonesButtonBehavior
import com.anshlabs.clock.data.DataModel.PowerButtonBehavior
import com.anshlabs.clock.data.DataModel.VolumeButtonBehavior
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.AlarmActivityBinding
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.settings.PreferencesDefaultValues.ALARM_SNOOZE_DURATION_DISABLED
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.uicomponents.AnalogClock
import com.anshlabs.clock.uicomponents.PillView
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.AnimatorUtils
import com.anshlabs.clock.utils.ClockUtils
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.google.android.material.button.MaterialButton

import java.io.File
import java.util.HashSet
import java.util.Random

import android.view.View.GONE
import android.view.View.INVISIBLE
import android.view.View.VISIBLE

class AlarmActivity : BaseActivity(), View.OnClickListener, View.OnTouchListener, SensorEventListener {

    private val mConnection: ServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            LOGGER.i("Finished binding to AlarmService")
        }

        override fun onServiceDisconnected(name: ComponentName) {
            LOGGER.i("Disconnected from AlarmService")
        }
    }

    private lateinit var mBinding: AlarmActivityBinding

    // Nullable: SettingsDAO.getAlarmFont() mirrors the Java @Nullable String (font not yet chosen).
    private var mAlarmFontPath: String? = null
    private var mAlarmTypeface: Typeface? = null
    private var mAlarmBoldTypeface: Typeface? = null
    private val mHandler = Handler(Looper.getMainLooper())
    private var mAlarm: Alarm? = null
    private var mAlarmInstance: AlarmInstance? = null
    private var mAlarmHandled = false
    // Key this activity added to sShownKeys, null if none.
    private var mShownKey: String? = null
    private lateinit var mVolumeBehavior: VolumeButtonBehavior
    private lateinit var mPowerBehavior: PowerButtonBehavior
    private lateinit var mHeadphonesButtonBehavior: HeadphonesButtonBehavior
    private var mMediaSession: MediaSession? = null
    private var mSensorManager: SensorManager? = null
    private var mProximitySensor: Sensor? = null
    private var mActivityStartTime: Long = 0
    private var mAlarmTitleFontSize = 0f
    private var mAlarmTitleColor = 0
    private var mAlarmButtonColor = 0
    private var mDismissTitleColor = 0
    private var mSnoozeTitleColor = 0
    private var mIsTextShadowDisplayed = false
    private var mShadowColor = 0
    private var mShadowOffset = 0
    private var mShadowRadius = 0f
    private var mIsSwipeActionEnabled = false
    private var mReceiverRegistered = false
    private var mPowerBtnReceiverRegistered = false
    private var mServiceBound = false
    private var mShouldLockAlarmButtons = false
    private var mIsSnoozeSelectorDisplayed = false
    private lateinit var mSnoozeSelectorEntries: Array<String>
    private lateinit var mSnoozeSelectorValues: IntArray
    private var mSnoozeSelectorIndex = 0
    private var mSnoozeMinusButtonColor = 0
    private var mSnoozePlusButtonColor = 0
    private var mSnoozeMinusSymbolColor = 0
    private var mSnoozePlusSymbolColor = 0
    private var mDefaultSnoozeMinutes = 0

    private var mTranslationAnimator: Animator? = null
    private var mInitialPointerIndex = MotionEvent.INVALID_POINTER_ID
    private var mInitialTouchX = 0f

    private val mMissionRandom = Random()
    private var mMathMissionController: AlarmMathMissionController? = null
    private var mMathHardnessLevel: String? = null
    private var mIsPerAlarmMathHardnessLevelDisabled = false

    private val mReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action
            LOGGER.v("Received broadcast: %s", action)

            if (!mAlarmHandled) {
                if (action != null) {
                    when (action) {
                        AlarmService.ALARM_SNOOZE_ACTION -> requestAlarmAction(MISSION_ACTION_SNOOZE)
                        AlarmService.ALARM_DISMISS_ACTION -> requestAlarmAction(MISSION_ACTION_DISMISS)
                        AlarmService.ALARM_MUTE_ACTION -> mute()
                        AlarmService.ALARM_DONE_INTERNAL_ACTION -> finish()
                        else -> LOGGER.i("Unknown broadcast: %s", action)
                    }
                }
            } else {
                LOGGER.v("Ignored broadcast: %s", action)
            }
        }
    }

    private val mPowerBtnReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action
            LOGGER.v("Received broadcast: %s", action)

            if (Intent.ACTION_SCREEN_OFF == action) {
                // Ignore immediate screen-off events to prevent the proximity sensor from instantly dismissing
                // the alarm if the device wakes up in a pocket or face down.
                if (SystemClock.elapsedRealtime() - mActivityStartTime < POWER_BUTTON_ACTIVATION_DELAY) {
                    LOGGER.v("Ignored ACTION_SCREEN_OFF due to grace period.")
                    return
                }

                // Power keys dismiss the alarm.
                if (!mAlarmHandled && !isFinishing()) {
                    if (mPowerBehavior == PowerButtonBehavior.SNOOZE) {
                        requestAlarmAction(MISSION_ACTION_SNOOZE)
                    } else if (mPowerBehavior == PowerButtonBehavior.DISMISS) {
                        requestAlarmAction(MISSION_ACTION_DISMISS)
                    } else if (mPowerBehavior == PowerButtonBehavior.MUTE) {
                        mute()
                    }
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sLiveActivityCount++

        val instanceId = getIntentInstanceId()
        val displayId = getCurrentDisplayId()
        if (instanceId != -1L && isAlreadyClaimedByAnotherCopy(instanceId, displayId) &&
            AlarmNotifications.ACTION_FULLSCREEN_ACTIVITY == getIntent().action
        ) {
            LOGGER.i("Instance %d is already shown on displayId=%d, closing duplicate on displayId=%d",
                instanceId, displayId, displayId)
            finish()
            return
        }

        LOGGER.i("Showing instance %d on displayId=%d", instanceId, displayId)

        mActivityStartTime = SystemClock.elapsedRealtime()

        mBinding = AlarmActivityBinding.inflate(layoutInflater)

        val darkMode = SettingsDAO.getDarkMode(prefs)
        val isAmoledMode = isNight() && darkMode == AMOLED_DARK_MODE
        val alarmBackgroundColor = if (isAmoledMode)
            SettingsDAO.getAlarmBackgroundAmoledColor(prefs)
        else
            SettingsDAO.getAlarmBackgroundColor(prefs, this)
        mAlarmFontPath = SettingsDAO.getAlarmFont(prefs)
        mIsSwipeActionEnabled = SettingsDAO.isSwipeActionEnabled(prefs)
        mIsSnoozeSelectorDisplayed = SettingsDAO.isSnoozeSelectorDisplayed(prefs)
        mAlarmTitleFontSize = SettingsDAO.getAlarmTitleFontSize(prefs).toFloat()
        mAlarmTitleColor = SettingsDAO.getAlarmTitleColor(prefs)
        mAlarmButtonColor = SettingsDAO.getAlarmButtonColor(prefs, this)
        mDismissTitleColor = SettingsDAO.getDismissTitleColor(prefs)
        mSnoozeTitleColor = SettingsDAO.getSnoozeTitleColor(prefs)
        mSnoozeMinusButtonColor = SettingsDAO.getSnoozeMinusButtonColor(prefs)
        mSnoozePlusButtonColor = SettingsDAO.getSnoozePlusButtonColor(prefs)
        mSnoozeMinusSymbolColor = SettingsDAO.getSnoozeMinusSymbolColor(prefs)
        mSnoozePlusSymbolColor = SettingsDAO.getSnoozePlusSymbolColor(prefs)
        mIsTextShadowDisplayed = SettingsDAO.isAlarmTextShadowDisplayed(prefs)
        mShadowColor = SettingsDAO.getAlarmShadowColor(prefs)
        mShadowOffset = SettingsDAO.getAlarmShadowOffset(prefs)
        mShadowRadius = mShadowOffset * 0.5f
        mVolumeBehavior = SettingsDAO.getAlarmVolumeButtonBehavior(prefs)
        mPowerBehavior = SettingsDAO.getAlarmPowerButtonBehavior(prefs)
        mHeadphonesButtonBehavior = SettingsDAO.getHeadphonesButtonBehavior(prefs)
        mMathHardnessLevel = SettingsDAO.getAlarmMathHardnessLevel(prefs)
        mIsPerAlarmMathHardnessLevelDisabled = !SettingsDAO.getAlarmFeaturesToDisplay(prefs).contains(VISIBLE_MATH_HARDNESS_LEVEL)
        mShouldLockAlarmButtons = SettingsDAO.shouldLockAlarmButtonsWithProximitySensor(prefs)

        window.setBackgroundDrawable(ColorDrawable(alarmBackgroundColor))

        mMathMissionController = AlarmMathMissionController(this, generalBoldTypeface, displayMetrics,
            SettingsDAO.isVibrationsEnabled(prefs), object : AlarmMathMissionController.Callback {
                override fun onMissionResolved(action: Int) {
                    if (action == MISSION_ACTION_SNOOZE) {
                        snooze()
                    } else {
                        dismiss()
                    }
                }

                override fun onMissionCancelled() {
                    LOGGER.v("Math challenge cancelled, resetting sensors.")

                    val resetIntent = Intent(AlarmService.ALARM_RESET_SENSORS_ACTION)
                    resetIntent.setPackage(packageName)
                    resetIntent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)

                    sendBroadcast(resetIntent)
                }
            })

        // Register Power button (screen off) intent receiver
        if (mPowerBehavior != PowerButtonBehavior.NOTHING) {
            val powerFilter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            if (SdkUtils.isAtLeastAndroid13()) {
                registerReceiver(mPowerBtnReceiver, powerFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(mPowerBtnReceiver, powerFilter)
            }

            mPowerBtnReceiverRegistered = true
        }

        initHeadphonesButton()

        mSensorManager = applicationContext.getSystemService(SensorManager::class.java)

        if (mSensorManager != null) {
            mProximitySensor = mSensorManager!!.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        }

        volumeControlStream = AudioManager.STREAM_ALARM

        if (SdkUtils.isAtLeastAndroid81()) {
            setTurnScreenOn(true)
            setShowWhenLocked(true)
        } else {
            //noinspection deprecation
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Honor rotation on tablets; fix the orientation on phones.
        if (isPortrait()) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_NOSENSOR
        }

        setContentView(mBinding.root)

        applyWindowInsets()

        ThemeUtils.hideSystemBars(window, window.decorView)

        initAlarmAndInstance()

        if (isFinishing()) {
            return
        }

        bindAlarmService()
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onResume() {
        super.onResume()

        val dataUri = getIntent().data

        if (dataUri == null) {
            LOGGER.e("No data URI provided in intent")
            finish()
            return
        }

        // Re-query for AlarmInstance in case the state has changed externally
        val instanceId = AlarmInstance.getId(dataUri)
        val cr: ContentResolver = applicationContext.contentResolver

        mAlarmInstance = AlarmInstance.getInstance(cr, instanceId)

        if (mAlarmInstance == null) {
            LOGGER.i("No alarm instance for instanceId: %d", instanceId)
            finish()
            return
        }

        // Verify that the alarm is still firing before showing the activity
        if (mAlarmInstance!!.mAlarmState != AlarmInstance.FIRED_STATE) {
            LOGGER.i("Skip displaying alarm for instance: %s", mAlarmInstance)
            finish()
            return
        }

        if (mShouldLockAlarmButtons) {
            if (mSensorManager != null && mProximitySensor != null) {
                mSensorManager!!.registerListener(this, mProximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }

        if (!mReceiverRegistered) {
            // Register to get the alarm done/snooze/dismiss intent.
            val filter = IntentFilter(AlarmService.ALARM_DONE_INTERNAL_ACTION)
            filter.addAction(AlarmService.ALARM_SNOOZE_ACTION)
            filter.addAction(AlarmService.ALARM_DISMISS_ACTION)
            filter.addAction(AlarmService.ALARM_MUTE_ACTION)

            if (SdkUtils.isAtLeastAndroid13()) {
                registerReceiver(mReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(mReceiver, filter)
            }

            mReceiverRegistered = true
        }

        resetAnimations()
    }

    override fun onPause() {
        super.onPause()

        if (mSensorManager != null && mProximitySensor != null) {
            mSensorManager!!.unregisterListener(this, mProximitySensor)
        }

        // Skip if register didn't happen to avoid IllegalArgumentException
        if (mReceiverRegistered) {
            unregisterReceiver(mReceiver)
            mReceiverRegistered = false
        }
    }

    override fun onStart() {
        super.onStart()

        // Claim again after onStop() released it. If another copy took it meanwhile, keep running:
        // this activity may already be visible, so we never close it here.
        val instanceId = getIntentInstanceId()
        if (instanceId != -1L && !isFinishing() && !mAlarmHandled) {
            val displayId = getCurrentDisplayId()
            if (isAlreadyClaimedByAnotherCopy(instanceId, displayId)) {
                LOGGER.i("Instance %d is already claimed on displayId=%d, keeping this copy anyway", instanceId, displayId)
            }
        }
    }

    override fun onStop() {
        // A stopped activity may never get finished (e.g. alarm snoozed from the notification),
        // so it must not block a later full-screen launch of the same instance.
        releaseShownInstance()

        super.onStop()
    }

    override fun finish() {
        releaseShownInstance()
        super.finish()
    }

    override fun onDestroy() {
        releaseShownInstance()

        sLiveActivityCount--
        if (sLiveActivityCount <= 0) {
            sLiveActivityCount = 0
            sHandledInstanceIds.clear()
        }

        unbindAlarmService()

        if (mPowerBtnReceiverRegistered) {
            unregisterReceiver(mPowerBtnReceiver)
            mPowerBtnReceiverRegistered = false
        }

        mHandler.removeCallbacksAndMessages(null)

        if (mMediaSession != null) {
            mMediaSession!!.isActive = false
            mMediaSession!!.release()
            mMediaSession = null
        }

        super.onDestroy()
    }

    override fun dispatchKeyEvent(keyEvent: KeyEvent): Boolean {
        // Do this in dispatch to intercept a few of the system keys.
        LOGGER.v("dispatchKeyEvent: %s", keyEvent)

        val keyCode = keyEvent.keyCode
        when (keyCode) {
            // Volume keys and camera keys dismiss the alarm.
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
            KeyEvent.KEYCODE_CAMERA,
            KeyEvent.KEYCODE_FOCUS -> {
                if (!mAlarmHandled) {
                    when (mVolumeBehavior) {
                        VolumeButtonBehavior.NOTHING -> {
                            return keyEvent.action != KeyEvent.ACTION_UP
                        }

                        VolumeButtonBehavior.SNOOZE -> {
                            if (keyEvent.action == KeyEvent.ACTION_UP) {
                                requestAlarmAction(MISSION_ACTION_SNOOZE)
                            }
                            return true
                        }

                        VolumeButtonBehavior.DISMISS -> {
                            if (keyEvent.action == KeyEvent.ACTION_UP) {
                                requestAlarmAction(MISSION_ACTION_DISMISS)
                            }
                            return true
                        }

                        VolumeButtonBehavior.MUTE -> {
                            if (keyEvent.action == KeyEvent.ACTION_UP) {
                                mute()
                            }
                            return true
                        }

                        VolumeButtonBehavior.CHANGE_VOLUME -> { /* Do nothing */ }
                    }
                }
            }

            KeyEvent.KEYCODE_HEADSETHOOK -> {
                if (!mAlarmHandled) {
                    when (mHeadphonesButtonBehavior) {
                        HeadphonesButtonBehavior.NOTHING -> {
                            return keyEvent.action != KeyEvent.ACTION_UP
                        }

                        HeadphonesButtonBehavior.SNOOZE -> {
                            if (keyEvent.action == KeyEvent.ACTION_UP) {
                                requestAlarmAction(MISSION_ACTION_SNOOZE)
                            }
                            return true
                        }

                        HeadphonesButtonBehavior.DISMISS -> {
                            if (keyEvent.action == KeyEvent.ACTION_UP) {
                                requestAlarmAction(MISSION_ACTION_DISMISS)
                            }
                            return true
                        }

                        HeadphonesButtonBehavior.MUTE -> {
                            if (keyEvent.action == KeyEvent.ACTION_UP) {
                                mute()
                            }
                            return true
                        }
                    }
                }
            }
        }

        return super.dispatchKeyEvent(keyEvent)
    }

    override fun onClick(view: View) {
        if (mAlarmHandled) {
            LOGGER.v("onClick ignored: %s", view)
            return
        }
        LOGGER.v("onClick: %s", view)

        // If alarm swiping is disabled in settings, allow snooze/dismiss by tapping on respective text.
        if (!mIsSwipeActionEnabled) {
            if (view === mBinding.snoozeButton) {
                requestAlarmAction(MISSION_ACTION_SNOOZE)
                return
            } else if (view === mBinding.dismissButton) {
                requestAlarmAction(MISSION_ACTION_DISMISS)
                return
            } else if (view === mBinding.dismissOnlyButton) {
                if (isSnoozeDisabledForAlarmInstance()) {
                    requestAlarmAction(MISSION_ACTION_DISMISS)
                } else {
                    requestAlarmAction(MISSION_ACTION_SNOOZE)
                }
                return
            }
        }

        if (mIsSnoozeSelectorDisplayed) {
            var indexChanged = false

            if (view === mBinding.snoozeSelectorPlus && mSnoozeSelectorIndex < mSnoozeSelectorEntries.size - 1) {
                mSnoozeSelectorIndex++
                indexChanged = true
            } else if (view === mBinding.snoozeSelectorMinus && mSnoozeSelectorIndex > 0) {
                mSnoozeSelectorIndex--
                indexChanged = true
            }

            if (indexChanged) {
                val selectedValue = mSnoozeSelectorValues[mSnoozeSelectorIndex]
                mAlarmInstance!!.mSnoozeDuration = if (selectedValue == -1) mDefaultSnoozeMinutes else selectedValue

                updateSnoozeTexts()
                updateSnoozeButtonsState()

                val cr: ContentResolver = applicationContext.contentResolver
                AppExecutors.getDiskIO().execute { mAlarmInstance!!.updateInstance(cr) }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(view: View, event: MotionEvent): Boolean {
        if (mAlarmHandled) {
            LOGGER.v("onTouch ignored: %s", event)
            return false
        }

        val action = event.actionMasked

        if (action == MotionEvent.ACTION_DOWN) {
            LOGGER.v("onTouch started: %s", event)

            // Track the pointer that initiated the touch sequence.
            mInitialPointerIndex = event.getPointerId(event.actionIndex)

            // Stop the translation
            if (mTranslationAnimator != null && (mTranslationAnimator!!.isRunning || mTranslationAnimator!!.isStarted)) {
                mTranslationAnimator!!.cancel()
            }

            val contentLocation = intArrayOf(0, 0)
            mBinding.contentView.getLocationOnScreen(contentLocation)

            mInitialTouchX = event.rawX - contentLocation[0]
        } else if (action == MotionEvent.ACTION_CANCEL) {
            LOGGER.v("onTouch canceled: %s", event)

            // Clear the pointer index.
            mInitialPointerIndex = MotionEvent.INVALID_POINTER_ID

            // Reset everything.
            resetAnimations()
            return true
        }

        val actionIndex = event.actionIndex
        if (mInitialPointerIndex == MotionEvent.INVALID_POINTER_ID || mInitialPointerIndex != event.getPointerId(actionIndex)) {
            // Ignore any pointers other than the initial one, bail early.
            return true
        }

        val contentLocation = intArrayOf(0, 0)
        mBinding.contentView.getLocationOnScreen(contentLocation)

        val x = event.rawX - contentLocation[0]

        var deltaX = x - mInitialTouchX

        // Limit movement within the parent
        val maxDeltaX = (availableSlideZoneWidth - mBinding.alarmButton.width) / 2f
        deltaX = Math.max(-maxDeltaX, Math.min(deltaX, maxDeltaX))
        mBinding.alarmButton.translationX = deltaX

        if (Math.abs(deltaX) >= maxDeltaX) {
            if (mTranslationAnimator != null && (mTranslationAnimator!!.isRunning || mTranslationAnimator!!.isStarted)) {
                mTranslationAnimator!!.cancel()
            }
        }

        updateTextAlpha(deltaX)

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            LOGGER.v("onTouch ended: %s", event)

            mInitialPointerIndex = MotionEvent.INVALID_POINTER_ID

            if (mBinding.contentView.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
                if (deltaX <= -maxDeltaX) {
                    requestAlarmAction(MISSION_ACTION_DISMISS) // Left = Dismiss in RTL
                } else if (deltaX >= maxDeltaX) {
                    requestAlarmAction(MISSION_ACTION_SNOOZE) // Right = Snooze en RTL
                } else {
                    resetAnimations()
                }
            } else {
                if (deltaX >= maxDeltaX) {
                    requestAlarmAction(MISSION_ACTION_DISMISS) // Right = Dismiss in RTL
                } else if (deltaX <= -maxDeltaX) {
                    requestAlarmAction(MISSION_ACTION_SNOOZE) // Left = Snooze in LTR
                } else {
                    resetAnimations()
                }
            }
        }

        return true
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!mShouldLockAlarmButtons) {
            return
        }

        if (event.sensor.type == Sensor.TYPE_PROXIMITY) {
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
            generalTypeface,
            generalBoldTypeface,
            getAlarmTypeface(),
            null,
            null,
            null
        )
    }

    /**
     * This method adjusts the space occupied by the status bar, and adjust the display of the clock layout accordingly.
     */
    private fun applyWindowInsets() {
        InsetsUtils.doOnApplyWindowInsets(mBinding.clockLayout, object : InsetsUtils.OnApplyWindowInsetsListener {
            override fun onApply(v: View, insets: WindowInsetsCompat) {
                // Get the system bar and notch insets
                val bars = insets.getInsets(WindowInsetsCompat.Type.displayCutout())

                v.setPadding(0, bars.top, 0, 0)
            }
        })
    }

    /**
     * @return the alarm instance id from the intent data, or -1 if there is none.
     */
    private fun getIntentInstanceId(): Long {
        val intent = getIntent()
        val dataUri = if (intent != null) intent.data else null
        return if (dataUri != null) AlarmInstance.getId(dataUri) else -1
    }

    /**
     * @return the id of the display this activity is on.
     */
    @Suppress("DEPRECATION")
    private fun getCurrentDisplayId(): Int {
        if (SdkUtils.isAtLeastAndroid11()) {
            val display = getDisplay()
            if (display != null) {
                return display.displayId
            }
        }

        return windowManager.defaultDisplay.displayId
    }

    /**
     * Marks this activity as the one showing the given alarm instance on the given display,
     * unless another copy on the same display already holds the key.
     *
     * @return `true` if another copy on the same display already holds the key;
     * `false` if this activity holds it.
     */
    private fun isAlreadyClaimedByAnotherCopy(instanceId: Long, displayId: Int): Boolean {
        val key = instanceId.toString() + "@" + displayId
        if (key == mShownKey) {
            return false
        }

        if (!sShownKeys.add(key)) {
            return true
        }

        // The activity may have moved to another display since its last claim.
        releaseShownInstance()
        mShownKey = key
        return false
    }

    /**
     * Removes the key registered by this activity, if any.
     */
    private fun releaseShownInstance() {
        if (mShownKey != null) {
            sShownKeys.remove(mShownKey)
            mShownKey = null
        }
    }

    /**
     * Closes this copy if another copy already snoozed or dismissed the alarm.
     *
     * @return `true` if it was already handled.
     */
    private fun closeIfHandledElsewhere(): Boolean {
        if (mAlarmInstance == null || !sHandledInstanceIds.contains(mAlarmInstance!!.mId)) {
            return false
        }

        LOGGER.i("Instance %d was already snoozed or dismissed by another copy, closing this one",
            mAlarmInstance!!.mId)
        mAlarmHandled = true
        unbindAlarmService()
        finish()
        return true
    }

    private fun initAlarmAndInstance() {
        val intent = getIntent()
        val dataUri = if (intent != null) intent.data else null

        if (dataUri == null) {
            LOGGER.e("No data URI provided in intent: %s", intent)
            finish()
            return
        }

        val instanceId = AlarmInstance.getId(dataUri)

        val instance = AlarmInstance.getInstance(contentResolver, instanceId)
        val alarm = if (instance != null) Alarm.getAlarm(contentResolver, instance.mAlarmId!!) else null

        mAlarmInstance = instance
        mAlarm = alarm

        if (mAlarmInstance == null || mAlarmInstance!!.mAlarmState != AlarmInstance.FIRED_STATE) {
            LogUtils.i("AlarmActivity aborted: instance is null or no longer in FIRED_STATE.")
            finish()
            return
        }

        if (mAlarm == null) {
            LogUtils.wtf("Failed to retrieve alarm for instance: " + mAlarmInstance!!.mId)

            val appContext = applicationContext
            val instanceToDelete = mAlarmInstance

            AppExecutors.getDiskIO().execute {
                AlarmStateManager.deleteInstanceAndUpdateParent(appContext, prefs, instanceToDelete!!, false)
            }

            finish()
            return
        }

        initDefaultSnoozeValue()

        finishUiInitialization()
    }

    private fun finishUiInitialization() {
        LOGGER.i("Displaying alarm for instance: %s", mAlarmInstance)

        initAlarmBackground()
        initAlarmClock()
        initAlarmTitle()

        if (mIsSwipeActionEnabled) {
            initSlideModeUI()
        } else {
            initButtonModeUI()
        }

        if (mIsSnoozeSelectorDisplayed) {
            initSnoozeSelector()
        } else {
            mBinding.snoozeSelectorLayout.visibility = GONE
            mAlarmInstance!!.mSnoozeDuration = mDefaultSnoozeMinutes

            val cr: ContentResolver = applicationContext.contentResolver
            AppExecutors.getDiskIO().execute { mAlarmInstance!!.updateInstance(cr) }
        }

        updateSnoozeTexts()
        initRingtoneTitle()
    }

    private fun initDefaultSnoozeValue() {
        mDefaultSnoozeMinutes = mAlarm!!.snoozeDuration
    }

    private fun initHeadphonesButton() {
        val isAutoRouting = SettingsDAO.isAutoRoutingToExternalAudioDevice(prefs)

        if (isAutoRouting) {
            mMediaSession = RingtoneUtils.createMediaSession(this, "AlarmMediaSession") {
                if (!mAlarmHandled) {
                    when (mHeadphonesButtonBehavior) {
                        HeadphonesButtonBehavior.SNOOZE -> requestAlarmAction(MISSION_ACTION_SNOOZE)
                        HeadphonesButtonBehavior.DISMISS -> requestAlarmAction(MISSION_ACTION_DISMISS)
                        HeadphonesButtonBehavior.NOTHING -> { /* Do nothing */ }
                        HeadphonesButtonBehavior.MUTE -> { /* Do nothing */ }
                    }
                }
            }
        }
    }

    /**
     * Initializes the background.
     */
    private fun initAlarmBackground() {
        val isPerAlarmBackgroundImageEnable =
            SettingsDAO.getAlarmFeaturesToDisplay(prefs).contains(VISIBLE_BACKGROUND_IMAGE)
        var imagePath = SettingsDAO.getAlarmBackgroundImage(prefs)

        if (isPerAlarmBackgroundImageEnable && !TextUtils.isEmpty(mAlarm!!.backgroundImage)) {
            imagePath = mAlarm!!.backgroundImage!!
        }

        // Apply a background image and a blur effect.
        if (TextUtils.isEmpty(imagePath)) {
            mBinding.alarmBackgroundImage.visibility = GONE
            return
        }

        val finalImagePath = imagePath
        val blurIntensity = if (isPerAlarmBackgroundImageEnable)
            mAlarm!!.blurIntensity
        else
            SettingsDAO.getAlarmBlurIntensity(prefs)

        AppExecutors.getBackgroundPool().execute {
            val imageFile = File(finalImagePath)
            var bitmap: Bitmap? = null

            if (imageFile.exists()) {
                bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
            }

            val finalBitmap = bitmap

            AppExecutors.getMainThread().post {
                if (isFinishing() || isDestroyed()) {
                    return@post
                }

                if (finalBitmap != null) {
                    mBinding.alarmBackgroundImage.visibility = VISIBLE
                    mBinding.alarmBackgroundImage.setImageBitmap(finalBitmap)

                    if (SdkUtils.isAtLeastAndroid12() && blurIntensity != DEFAULT_BLUR_INTENSITY) {
                        val blur = RenderEffect.createBlurEffect(blurIntensity.toFloat(), blurIntensity.toFloat(), Shader.TileMode.CLAMP)
                        mBinding.alarmBackgroundImage.setRenderEffect(blur)
                    }
                } else {
                    LogUtils.e("Image file not found or Bitmap null for path: " + finalImagePath)
                }
            }
        }
    }

    /**
     * Initializes the digital or analog clock.
     */
    private fun initAlarmClock() {
        val alarmClockStyle = SettingsDAO.getAlarmClockStyle(prefs)
        val isAlarmSecondHandDisplayed = SettingsDAO.isAlarmSecondHandDisplayed(prefs)
        val alarmClockColor = SettingsDAO.getAlarmClockColor(prefs)
        val alarmDigitalClockFontSize = SettingsDAO.getAlarmDigitalClockFontSize(prefs)

        val analogClock: AnalogClock = mBinding.analogClock

        analogClock.configure(
            alarmClockStyle,
            SettingsDAO.getAlarmClockDial(prefs),
            SettingsDAO.getAlarmClockDialMaterial(prefs),
            SettingsDAO.getAlarmClockSecondHand(prefs),
            getActiveAccentColor(),
            alarmClockColor,
            SettingsDAO.getAlarmSecondHandColor(prefs, this),
            true
        )

        ClockUtils.setClockStyle(alarmClockStyle, mBinding.digitalClock, analogClock)

        if (alarmClockStyle == DataModel.ClockStyle.DIGITAL) {
            val fonts = getFontsConfig()
            val alarmFont = if (fonts.alarmClockFont != null) fonts.alarmClockFont else fonts.general
            val amPmTypeface = getAlarmBoldTypeface()
            mBinding.digitalClock.setTypeface(alarmFont)
            ClockUtils.setDigitalClockTimeFormat(mBinding.digitalClock, false, 0.4f, amPmTypeface, "sans-serif", Typeface.BOLD, false)
            mBinding.digitalClock.applyUserPreferredTextSizeSp(alarmDigitalClockFontSize.toFloat())
            mBinding.digitalClock.setTextColor(alarmClockColor)

            // Display a shadow if enabled in the settings
            if (mIsTextShadowDisplayed) {
                mBinding.digitalClock.setShadowLayer(mShadowRadius, mShadowOffset.toFloat(), mShadowOffset.toFloat(), mShadowColor)
            }
        } else {
            ClockUtils.adjustAnalogClockSize(mBinding.analogClock,
                displayMetrics,
                SettingsDAO.getAlarmAnalogClockSize(prefs).toFloat(),
                false,
                isTablet(),
                isLandscape()
            )

            ClockUtils.setAnalogClockSecondsEnabled(alarmClockStyle, mBinding.analogClock, isAlarmSecondHandDisplayed)
        }
    }

    /**
     * Initializes the alarm title.
     */
    private fun initAlarmTitle() {
        mBinding.alarmTitle.text = mAlarmInstance!!.getLabelOrDefault(this)
        mBinding.alarmTitle.setTypeface(generalBoldTypeface)
        mBinding.alarmTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, mAlarmTitleFontSize)
        mBinding.alarmTitle.setTextColor(mAlarmTitleColor)

        if (SettingsDAO.isAlarmTitleDisplayedOnSingleLine(prefs)) {
            TextViewCompat.setAutoSizeTextTypeWithDefaults(mBinding.alarmTitle, TextViewCompat.AUTO_SIZE_TEXT_TYPE_NONE)
            mBinding.alarmTitle.setSingleLine(true)
            mBinding.alarmTitle.isSelected = true // Allow text scrolling
            mBinding.alarmTitle.ellipsize = TextUtils.TruncateAt.MARQUEE
            mBinding.alarmTitle.setMarqueeRepeatLimit(-1)
            mBinding.alarmTitle.setHorizontallyScrolling(true)
        } else {
            mBinding.alarmTitle.setSingleLine(false)
            mBinding.alarmTitle.isSelected = false
            mBinding.alarmTitle.ellipsize = null
            mBinding.alarmTitle.setHorizontallyScrolling(false)

            TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                mBinding.alarmTitle,
                12,
                mAlarmTitleFontSize.toInt(),
                2,
                TypedValue.COMPLEX_UNIT_SP
            )
        }

        // Display a shadow if enabled in the settings
        if (mIsTextShadowDisplayed) {
            mBinding.alarmTitle.setShadowLayer(mShadowRadius, mShadowOffset.toFloat(), mShadowOffset.toFloat(), mShadowColor)
        }
    }

    /**
     * Initializes the slide mode.
     */
    private fun initSlideModeUI() {
        val slideZoneHeightPx = Math.round(dpToPx(SettingsDAO.getSlideZoneHeight(prefs).toFloat(), displayMetrics))

        val zoneParams = mBinding.slideZoneLayout.layoutParams
        if (zoneParams != null) {
            zoneParams.height = slideZoneHeightPx
            mBinding.slideZoneLayout.layoutParams = zoneParams
        }

        val visualButtonHeightPx = slideZoneHeightPx -
            mBinding.slideZoneLayout.paddingTop -
            mBinding.slideZoneLayout.paddingBottom -
            mBinding.alarmButton.insetTop -
            mBinding.alarmButton.insetBottom

        mBinding.alarmButton.minWidth = Math.round(visualButtonHeightPx * 1.25f)

        mBinding.slideZoneLayout.visibility = VISIBLE
        mBinding.snoozeButton.visibility = GONE
        mBinding.dismissButton.visibility = GONE
        mBinding.dismissOnlyButton.visibility = GONE

        initSlideColors()
        initSlideTexts()
        initSlideAnimations()
    }

    /**
     * Initializes the slide mode colors.
     */
    private fun initSlideColors() {
        val slideZoneColor = SettingsDAO.getSlideZoneColor(prefs)

        val background = AppCompatResources.getDrawable(this, R.drawable.bg_alarm_slide_zone)
        if (background != null) {
            DrawableCompat.setTint(background, slideZoneColor)
        }

        mBinding.slideZoneLayout.background = background
        mBinding.alarmButton.setBackgroundColor(mAlarmButtonColor)
    }

    /**
     * Initializes the slide mode texts.
     */
    private fun initSlideTexts() {
        mBinding.alarmButton.contentDescription = getString(if (isSnoozeDisabledForAlarmInstance())
            (if (isOccasionalAlarmDeletedAfterUse())
                R.string.description_direction_both_for_occasional_non_repeatable_alarm
            else
                R.string.description_direction_both_for_non_repeatable_alarm)
        else
            (if (isOccasionalAlarmDeletedAfterUse())
                R.string.description_direction_both_for_occasional_alarm
            else
                R.string.description_direction_both)
        )

        mBinding.snoozeText.setTypeface(generalBoldTypeface)
        mBinding.snoozeText.setTextColor(mSnoozeTitleColor)
        val snoozeTextRes = if (isSnoozeDisabledForAlarmInstance())
            (if (isOccasionalAlarmDeletedAfterUse())
                R.string.delete
            else
                R.string.button_action_dismiss)
        else
            R.string.button_action_snooze

        mBinding.snoozeText.text = getString(snoozeTextRes)

        mBinding.dismissText.text = getString(if (isOccasionalAlarmDeletedAfterUse())
            R.string.delete
        else
            R.string.button_action_dismiss
        )
        mBinding.dismissText.setTypeface(generalBoldTypeface)
        mBinding.dismissText.setTextColor(mDismissTitleColor)
    }

    /**
     * Initializes the slide mode animations.
     */
    private fun initSlideAnimations() {
        mBinding.alarmButton.setOnTouchListener(this)

        mBinding.pill.setFillColor(ColorUtils.setAlphaComponent(mAlarmButtonColor, 128))

        mBinding.pill.post {
            mBinding.pill.setPillHeight(mBinding.alarmButton.height.toFloat() -
                mBinding.alarmButton.insetTop -
                mBinding.alarmButton.insetBottom
            )
            val pillStretchWidth = availableSlideZoneWidth / 2f
            val originalFillColor = mBinding.pill.getFillColor()

            // Move to left
            val toLeftAnimator = AnimatorSet()
            toLeftAnimator.playTogether(translationAnimator(mBinding.pill, pillStretchWidth,
                mBinding.pill.getPillCenterX() - pillStretchWidth / 2), alphaAnimator(mBinding.pill, originalFillColor)
            )
            toLeftAnimator.startDelay = TRANSLATION_DURATION_START_DELAY.toLong()
            toLeftAnimator.duration = TRANSLATION_DURATION_MILLIS.toLong()

            // Apply alpha
            val alphaLeft = alphaAnimator(mBinding.pill, ColorUtils.setAlphaComponent(originalFillColor, 0))
            alphaLeft.duration = ALPHA_DURATION_MILLIS.toLong()

            // Reset position and alpha
            val resetAndRestoreLeft = AnimatorSet()
            resetAndRestoreLeft.playTogether(translationAnimator(mBinding.pill, 0f, mBinding.pill.getPillCenterX()),
                alphaAnimator(mBinding.pill, originalFillColor)
            )
            resetAndRestoreLeft.duration = 0

            // Move to right
            val toRightAnimator = translationAnimator(
                mBinding.pill, pillStretchWidth, mBinding.pill.getPillCenterX() + pillStretchWidth / 2)
            toRightAnimator.startDelay = TRANSLATION_DURATION_DELAY.toLong()
            toRightAnimator.duration = TRANSLATION_DURATION_MILLIS.toLong()

            // Apply alpha
            val alphaRight = alphaAnimator(mBinding.pill, ColorUtils.setAlphaComponent(originalFillColor, 0))
            alphaRight.duration = ALPHA_DURATION_MILLIS.toLong()

            // Reset position and alpha
            val resetAndRestoreRight = AnimatorSet()
            resetAndRestoreRight.playTogether(translationAnimator(mBinding.pill, 0f, mBinding.pill.getPillCenterX()),
                alphaAnimator(mBinding.pill, originalFillColor)
            )
            resetAndRestoreRight.duration = 0

            // Sequence
            val translationSequence = AnimatorSet()
            translationSequence.playSequentially(toLeftAnimator, alphaLeft, resetAndRestoreLeft, toRightAnimator,
                alphaRight, resetAndRestoreRight)
            translationSequence.interpolator = AccelerateDecelerateInterpolator()

            // Listener to repeat animation if needed
            translationSequence.addListener(object : AnimatorListenerAdapter() {
                var wasCancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    mBinding.pill.setFillColor(Color.TRANSPARENT)

                    wasCancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!wasCancelled && mTranslationAnimator === animation) {
                        mTranslationAnimator!!.start()
                    }

                    wasCancelled = false
                }
            })

            mTranslationAnimator = translationSequence
            mTranslationAnimator!!.start()
        }
    }

    /**
     * Initializes the button mode.
     */
    private fun initButtonModeUI() {
        mBinding.slideZoneLayout.visibility = INVISIBLE

        if (isSnoozeDisabledForAlarm()) {
            initDismissOnlyButton()
        } else {
            initSnoozeAndDismissButtons()
        }
    }

    /**
     * Initializes the "Dismiss only" button.
     */
    private fun initDismissOnlyButton() {
        mBinding.snoozeButton.visibility = GONE
        mBinding.dismissButton.visibility = GONE

        mBinding.dismissOnlyButton.setBackgroundColor(SettingsDAO.getDismissButtonColor(prefs, this))
        mBinding.dismissOnlyButton.setTextColor(mDismissTitleColor)
        mBinding.dismissOnlyButton.setTypeface(generalBoldTypeface)
        mBinding.dismissOnlyButton.text = getString(if (isOccasionalAlarmDeletedAfterUse()) R.string.delete else R.string.button_action_dismiss)
        mBinding.dismissOnlyButton.contentDescription = getString(if (isOccasionalAlarmDeletedAfterUse())
            R.string.description_dismiss_button_for_occasional_alarm
        else
            R.string.description_dismiss_button
        )

        mBinding.dismissOnlyButton.visibility = VISIBLE
        mBinding.dismissOnlyButton.setOnClickListener(this)
        // Allow text scrolling (all other attributes are indicated in the "alarm_activity.xml" file)
        mBinding.dismissOnlyButton.isSelected = true
    }

    /**
     * Initializes the "Snooze" and "Dismiss" buttons.
     */
    private fun initSnoozeAndDismissButtons() {
        mBinding.dismissOnlyButton.visibility = GONE

        mBinding.snoozeButton.setBackgroundColor(SettingsDAO.getSnoozeButtonColor(prefs, this))
        mBinding.snoozeButton.setTextColor(mSnoozeTitleColor)
        mBinding.snoozeButton.text = getString(R.string.button_action_snooze)
        mBinding.snoozeButton.setTypeface(generalBoldTypeface)
        mBinding.snoozeButton.contentDescription = getString(R.string.description_snooze_button)
        mBinding.snoozeButton.visibility = VISIBLE
        mBinding.snoozeButton.setOnClickListener(this)

        mBinding.dismissButton.setBackgroundColor(SettingsDAO.getDismissButtonColor(prefs, this))
        mBinding.dismissButton.setTextColor(mDismissTitleColor)
        mBinding.dismissButton.text = getString(if (isOccasionalAlarmDeletedAfterUse()) R.string.delete else R.string.button_action_dismiss)
        mBinding.dismissButton.setTypeface(generalBoldTypeface)
        mBinding.dismissButton.contentDescription = getString(if (isOccasionalAlarmDeletedAfterUse())
            R.string.description_dismiss_button_for_occasional_alarm
        else
            R.string.description_dismiss_button
        )
        mBinding.dismissButton.visibility = VISIBLE
        mBinding.dismissButton.setOnClickListener(this)

        // Allow text scrolling (all other attributes are indicated in the "alarm_activity.xml" file)
        mBinding.snoozeButton.isSelected = true
        mBinding.dismissButton.isSelected = true
    }

    /**
     * Initializes the snooze selector.
     */
    private fun initSnoozeSelector() {
        mSnoozeSelectorValues = resources.getIntArray(R.array.alarm_snooze_selector_values)
        mSnoozeSelectorEntries = arrayOfNulls<String>(mSnoozeSelectorValues.size) as Array<String>

        for (i in mSnoozeSelectorValues.indices) {
            val snoozeValue = mSnoozeSelectorValues[i]

            if (snoozeValue == -1) {
                if (mDefaultSnoozeMinutes == ALARM_SNOOZE_DURATION_DISABLED) {
                    // "Default (None)"
                    mSnoozeSelectorEntries[i] =
                        String.format("%s (%s)", getString(R.string.label_default), getString(R.string.snooze_duration_none))
                } else {
                    // "Default (X min)"
                    val defaultTimeStr = AlarmUtils.getSnoozeText(this, mDefaultSnoozeMinutes, true)
                    mSnoozeSelectorEntries[i] = String.format("%s (%s)", getString(R.string.label_default), defaultTimeStr)
                }
            } else {
                // "Snooze X min"
                val timeStr = AlarmUtils.getSnoozeText(this, snoozeValue, true)
                mSnoozeSelectorEntries[i] = getString(R.string.alarm_alert_snooze_text) + " " + timeStr
            }
        }

        initSnoozeSelectorStyle()
        initSnoozeSelectorListeners()

        mSnoozeSelectorIndex = findIndexForInstanceSnooze(mAlarmInstance!!.mSnoozeDuration, mDefaultSnoozeMinutes)

        updateSnoozeButtonsState()

        mBinding.snoozeSelectorLayout.visibility = VISIBLE
    }

    /**
     * Initializes the snooze selector style.
     */
    private fun initSnoozeSelectorStyle() {
        val snoozeZoneColor = SettingsDAO.getSnoozeZoneColor(prefs)
        val snoozeTextColor = SettingsDAO.getSnoozeSelectorTextColor(prefs)

        mBinding.snoozeSelectorText.backgroundTintList = ColorStateList.valueOf(snoozeZoneColor)
        mBinding.snoozeSelectorText.setTypeface(generalBoldTypeface)
        mBinding.snoozeSelectorText.setTextColor(snoozeTextColor)

        styleSnoozeButton(mBinding.snoozeSelectorMinus, mSnoozeMinusButtonColor, mSnoozeMinusSymbolColor, true)

        styleSnoozeButton(mBinding.snoozeSelectorPlus, mSnoozePlusButtonColor, mSnoozePlusSymbolColor, true)
    }

    /**
     * Initializes the snooze selector listeners when the buttons are pressed and the selector area
     * is long-pressed.
     */
    private fun initSnoozeSelectorListeners() {
        mBinding.snoozeSelectorText.setOnLongClickListener {
            requestAlarmAction(MISSION_ACTION_SNOOZE)
            true
        }

        mBinding.snoozeSelectorMinus.setOnClickListener(this)
        mBinding.snoozeSelectorPlus.setOnClickListener(this)
    }

    /**
     * Initializes the ringtone title.
     */
    private fun initRingtoneTitle() {
        if (SettingsDAO.isRingtoneTitleDisplayed(prefs)) {
            mBinding.ringtoneLayout.visibility = VISIBLE

            displayRingtoneTitle()
        } else {
            mBinding.ringtoneLayout.visibility = GONE
        }
    }

    /**
     * Lazy loading for the standard alarm font.
     *
     * @return the alarm font.
     */
    protected fun getAlarmTypeface(): Typeface {
        if (mAlarmTypeface == null) {
            mAlarmTypeface = ThemeUtils.loadFont(mAlarmFontPath) ?: Typeface.DEFAULT
        }
        return mAlarmTypeface!!
    }

    /**
     * Lazy loading for the bold alarm font (used for AM/PM).
     *
     * @return the bold alarm font.
     */
    protected fun getAlarmBoldTypeface(): Typeface {
        if (mAlarmBoldTypeface == null) {
            mAlarmBoldTypeface = ThemeUtils.boldTypeface(mAlarmFontPath)
        }
        return mAlarmBoldTypeface!!
    }

    /**
     * Returns the selector index that matches the given snooze value.
     *
     * <p>Index 0 represents the "Default" option.</p>
     *
     * @param instanceValue the snooze value of the alarm instance
     * @param defaultValue  the default snooze value of the alarm
     * @return the matching index, or 0 if no match is found
     */
    private fun findIndexForInstanceSnooze(instanceValue: Int, defaultValue: Int): Int {
        // If the instance value == the alarm's default value : "Default"
        if (instanceValue == defaultValue) {
            return 0
        }

        // Otherwise, we look for an explicit match (ignoring the entry -1)
        for (i in 1 until mSnoozeSelectorValues.size) {
            if (mSnoozeSelectorValues[i] == instanceValue) {
                return i
            }
        }

        // If nothing is found, it falls back to the default
        return 0
    }

    /**
     * Enables or disables the plus and minus buttons based on the current snooze selector index.
     */
    private fun updateSnoozeButtonsState() {
        val minusEnabled = mSnoozeSelectorIndex > 0
        val plusEnabled = mSnoozeSelectorIndex < mSnoozeSelectorEntries.size - 1

        styleSnoozeButton(mBinding.snoozeSelectorMinus, mSnoozeMinusButtonColor, mSnoozeMinusSymbolColor, minusEnabled)

        styleSnoozeButton(mBinding.snoozeSelectorPlus, mSnoozePlusButtonColor, mSnoozePlusSymbolColor, plusEnabled)
    }

    /**
     * Applies visual styling to a snooze button, including background, symbol color, and
     * enabled/disabled state.
     *
     * @param button          the button to style
     * @param backgroundColor the background color when enabled
     * @param symbolColor     the symbol color when enabled
     * @param enabled         true to enable the button, false to disable it
     */
    private fun styleSnoozeButton(button: MaterialButton, backgroundColor: Int, symbolColor: Int, enabled: Boolean) {
        button.isEnabled = enabled
        button.backgroundTintList = ColorStateList.valueOf(if (enabled) backgroundColor else Color.parseColor("#80808080"))
        button.iconTint = ColorStateList.valueOf(if (enabled) symbolColor else Color.parseColor("#60E6E0E9"))
    }

    /**
     * Updates the displayed snooze text and the action button text according to the current
     * selector index and alarm settings.
     */
    private fun updateSnoozeTexts() {
        if (!mIsSnoozeSelectorDisplayed) {
            return
        }

        mBinding.snoozeSelectorText.text = mSnoozeSelectorEntries[mSnoozeSelectorIndex]

        if (isSnoozeDisabledForAlarm()) {
            // Nothing to change if snooze is enabled
            return
        }

        val isDefault = mSnoozeSelectorIndex == 0
        val textRes = if (isDefault)
            (if (isOccasionalAlarmDeletedAfterUse())
                R.string.delete
            else
                R.string.button_action_dismiss)
        else
            R.string.button_action_snooze

        if (mIsSwipeActionEnabled) {
            mBinding.snoozeText.text = getString(textRes)
        } else {
            mBinding.dismissOnlyButton.text = getString(textRes)
        }
    }

    /**
     * Returns the width available for animations or interactions in the slide area,
     * excluding the left and right paddings of the layout.
     */
    private val availableSlideZoneWidth: Float
        get() = (mBinding.slideZoneLayout.width - mBinding.slideZoneLayout.paddingStart - mBinding.slideZoneLayout.paddingEnd).toFloat()

    /**
     * Helper method to create a translation animation.
     */
    private fun translationAnimator(view: View, targetWidth: Float, targetCenterX: Float): Animator {
        return ObjectAnimator.ofPropertyValuesHolder(view,
            PropertyValuesHolder.ofFloat(PillView.PILL_WIDTH, targetWidth),
            PropertyValuesHolder.ofFloat(PillView.PILL_CENTER_X, targetCenterX))
    }

    /**
     * Helper method to create an alpha color change animation.
     */
    private fun alphaAnimator(view: View, alphaColor: Int): Animator {
        return ObjectAnimator.ofPropertyValuesHolder(view,
            PropertyValuesHolder.ofObject(PillView.FILL_COLOR, AnimatorUtils.ARGB_EVALUATOR, alphaColor))
    }

    /**
     * Apply transparency to "Snooze" and "Dismiss" texts based on movement direction.
     */
    private fun updateTextAlpha(deltaX: Float) {
        val parentView = mBinding.alarmButton.parent as View
        val parentPaddingHorizontal = parentView.paddingStart + parentView.paddingLeft
        val parentWidth = parentView.width - parentPaddingHorizontal
        var maxDeltaX = (parentWidth - mBinding.alarmButton.width).toFloat()
        maxDeltaX /= 2f // since the displacement is centered

        val threshold = TEXT_FADE_START_THRESHOLD * maxDeltaX
        val absDeltaX = Math.abs(deltaX)

        if (absDeltaX <= threshold) {
            mBinding.snoozeText.alpha = 1.0f
            mBinding.dismissText.alpha = 1.0f
            return
        }

        var fadeFraction = (absDeltaX - threshold) / (maxDeltaX - threshold)
        fadeFraction = Math.min(fadeFraction, 1.0f)
        val alpha = 1.0f - fadeFraction

        val isRTL = mBinding.contentView.layoutDirection == View.LAYOUT_DIRECTION_RTL

        if (deltaX > 0 && !isRTL || deltaX < 0 && isRTL) {
            // Swipe right (Dismiss right side in LTR, left in RTL)
            mBinding.dismissText.alpha = alpha
            mBinding.snoozeText.alpha = 1.0f
        } else {
            // Swipe left (Snooze left in LTR, right in RTL)
            mBinding.snoozeText.alpha = alpha
            mBinding.dismissText.alpha = 1.0f
        }
    }

    private fun requestAlarmAction(action: Int) {
        if (mAlarmHandled || closeIfHandledElsewhere()) {
            return
        }

        val mathHardnessLevel =
            AlarmUtils.getEffectiveMathHardnessLevel(mAlarm, mMathHardnessLevel!!, mIsPerAlarmMathHardnessLevelDisabled)

        if (mathHardnessLevel == DEFAULT_MATH_HARDNESS_LEVEL) {
            if (action == MISSION_ACTION_SNOOZE) {
                snooze()
            } else {
                dismiss()
            }

            return
        }

        resetAnimations()

        mMathMissionController!!.requestMissionAction(action, mathHardnessLevel, mMissionRandom)
    }

    /**
     * Set animators to initial values, reset text transparency and restart translation on pill view.
     */
    private fun resetAnimations() {
        mBinding.snoozeText.alpha = 1.0f
        mBinding.dismissText.alpha = 1.0f

        mBinding.alarmButton.animate()
            .translationX(0f)
            .setDuration(AnimatorUtils.SHORT_ANIMATION_DURATION.toLong())
            .start()

        if (mTranslationAnimator != null && !mTranslationAnimator!!.isRunning) {
            mTranslationAnimator!!.start()
        }
    }

    /**
     * Perform snooze animation and send dismiss intent if snooze duration has been set to "None";
     * otherwise, send snooze intent.
     */
    private fun snooze() {
        if (closeIfHandledElsewhere()) {
            return
        }

        sHandledInstanceIds.add(mAlarmInstance!!.mId)

        mAlarmHandled = true

        // A copy showing the confirmation must not block the next firing of this instance.
        releaseShownInstance()

        LOGGER.v("Snoozed: %s", mAlarmInstance)

        val appContext = applicationContext
        val currentInstance = mAlarmInstance

        // If snooze duration has been set to "None", simply dismiss the alarm.
        if (isSnoozeDisabledForAlarmInstance()) {
            val titleResId: Int
            val action: Int

            if (isOccasionalAlarmDeletedAfterUse()) {
                titleResId = R.string.alarm_alert_off_and_deleted_text
                action = R.string.action_delete_alarm_after_use
            } else {
                titleResId = R.string.alarm_alert_off_text
                action = R.string.action_dismiss
            }

            finishWithActionMessage(titleResId, null, getString(titleResId), true)

            AppExecutors.getDiskIO().execute {
                AlarmStateManager.deleteInstanceAndUpdateParent(appContext, prefs, currentInstance!!, false)
            }

            Events.sendAlarmEvent(action, R.string.label_deskclock)
        } else {
            val snoozeDuration = mAlarmInstance!!.mSnoozeDuration
            val snoozeText = AlarmUtils.getSnoozeText(this, snoozeDuration, false)
            val accessibilityText = getString(R.string.alarm_alert_snooze_duration_message, snoozeText)

            finishWithActionMessage(R.string.alarm_alert_snoozed_text, snoozeText, accessibilityText, false)

            AppExecutors.getDiskIO().execute {
                AlarmStateManager.setSnoozeState(appContext, prefs, currentInstance!!, false)
            }

            Events.sendAlarmEvent(R.string.action_snooze, R.string.label_deskclock)
        }

        // Unbind here, otherwise alarm will keep ringing until activity finishes.
        unbindAlarmService()
    }

    /**
     * Perform dismiss animation and send dismiss intent.
     */
    private fun dismiss() {
        if (closeIfHandledElsewhere()) {
            return
        }

        sHandledInstanceIds.add(mAlarmInstance!!.mId)

        mAlarmHandled = true

        // A copy showing the confirmation must not block the next firing of this instance.
        releaseShownInstance()

        LOGGER.v("Dismissed: %s", mAlarmInstance)

        val appContext = applicationContext
        val currentInstance = mAlarmInstance

        val titleResId: Int
        val action: Int

        if (isOccasionalAlarmDeletedAfterUse()) {
            titleResId = R.string.alarm_alert_off_and_deleted_text
            action = R.string.action_delete_alarm_after_use
        } else {
            titleResId = R.string.alarm_alert_off_text
            action = R.string.action_dismiss
        }

        finishWithActionMessage(titleResId, null, getString(titleResId), true)

        AppExecutors.getDiskIO().execute {
            AlarmStateManager.deleteInstanceAndUpdateParent(appContext, prefs, currentInstance!!, false)
        }

        Events.sendAlarmEvent(action, R.string.label_deskclock)

        // Unbind here, otherwise alarm will keep ringing until activity finishes.
        unbindAlarmService()
    }

    private fun mute() {
        mAlarmHandled = false
        LOGGER.v("Muted: %s", mAlarmInstance)

        // Instruct the service to stop hardware directly to avoid broadcast loops.
        val muteIntent = Intent(this, AlarmService::class.java)
        muteIntent.action = AlarmService.ALARM_MUTE_ACTION
        // Reuse the exact same URI that launched the activity to satisfy onStartCommand checks.
        muteIntent.data = getIntent().data
        startService(muteIntent)

        Events.sendAlarmEvent(R.string.action_mute, R.string.label_deskclock)
    }

    /**
     * @return `true` if snooze is disabled for the alarm. `false` otherwise.
     *
     * <p>Useful to know the default behavior of the alarm.</p>
     */
    private fun isSnoozeDisabledForAlarm(): Boolean {
        return mAlarm!!.snoozeDuration == ALARM_SNOOZE_DURATION_DISABLED
    }

    /**
     * @return `true` if snooze is disabled for this alarm instance. `false` otherwise.
     *
     * <p>Useful to know what the alarm should do when it sounds.</p>
     */
    private fun isSnoozeDisabledForAlarmInstance(): Boolean {
        return mAlarmInstance!!.mSnoozeDuration == ALARM_SNOOZE_DURATION_DISABLED
    }

    /**
     * @return `true` if the "Delete alarm once dismissed" button is ticked;
     * `false` otherwise.
     */
    private fun isOccasionalAlarmDeletedAfterUse(): Boolean {
        if (mAlarm!!.daysOfWeek!!.isRepeating()) {
            return false
        }

        return mAlarm!!.deleteAfterUse
    }

    /**
     * Bind AlarmService if not yet bound.
     */
    private fun bindAlarmService() {
        if (!mServiceBound) {
            val intent = Intent(this, AlarmService::class.java)
            bindService(intent, mConnection, Context.BIND_AUTO_CREATE)
            mServiceBound = true
        }
    }

    /**
     * Unbind AlarmService if bound.
     */
    private fun unbindAlarmService() {
        if (mServiceBound) {
            unbindService(mConnection)
            mServiceBound = false
        }
    }

    /**
     * Display ringtone title if enabled in <i>"Customize alarm display"</i> settings.
     */
    private fun displayRingtoneTitle() {
        val silent = RingtoneUtils.RINGTONE_SILENT == mAlarm!!.alert
        val title = getDataModel().getRingtoneTitle(mAlarm!!.alert!!)
        val musicIcon = if (silent)
            AppCompatResources.getDrawable(this, R.drawable.ic_ringtone_silent)
        else
            AppCompatResources.getDrawable(this, R.drawable.ic_music_note)
        val ringtoneIconSize = dpToPx(24f, displayMetrics).toInt()
        val ringtoneTitleColor = SettingsDAO.getRingtoneTitleColor(prefs)

        if (musicIcon != null) {
            musicIcon.setTint(ringtoneTitleColor)

            if (mIsTextShadowDisplayed) {
                // Convert the drawable to a bitmap
                val iconBitmap = Bitmap.createBitmap(ringtoneIconSize, ringtoneIconSize, Bitmap.Config.ARGB_8888)
                val iconCanvas = Canvas(iconBitmap)
                musicIcon.setBounds(0, 0, ringtoneIconSize, ringtoneIconSize)
                musicIcon.draw(iconCanvas)

                // Create the alpha mask for the shadow
                val shadowBitmap = iconBitmap.extractAlpha()
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                shadowPaint.color = mShadowColor
                shadowPaint.maskFilter = BlurMaskFilter(mShadowRadius * 1.5f, BlurMaskFilter.Blur.NORMAL)

                // Create the final bitmap with space for the shadow
                val finalWidth = ringtoneIconSize + mShadowOffset
                val finalHeight = ringtoneIconSize + mShadowOffset
                val finalBitmap = Bitmap.createBitmap(finalWidth, finalHeight, Bitmap.Config.ARGB_8888)
                val finalCanvas = Canvas(finalBitmap)

                // Draw the blurred shadow with an offset
                finalCanvas.drawBitmap(shadowBitmap, mShadowOffset.toFloat(), mShadowOffset.toFloat(), shadowPaint)

                // Draw the normal icon on top
                finalCanvas.drawBitmap(iconBitmap, 0f, 0f, null)

                // Apply the result to the ImageView
                mBinding.ringtoneIcon.setImageBitmap(finalBitmap)

                mBinding.ringtoneTitle.setShadowLayer(mShadowRadius, mShadowOffset.toFloat(), mShadowOffset.toFloat(), mShadowColor)
            } else {
                mBinding.ringtoneIcon.setImageDrawable(musicIcon)
            }
        }

        mBinding.ringtoneTitle.text = title
        mBinding.ringtoneTitle.setTypeface(generalBoldTypeface)
        mBinding.ringtoneTitle.setTextColor(ringtoneTitleColor)
        // Allow text scrolling (all other attributes are indicated in the "alarm_activity.xml" file)
        mBinding.ringtoneTitle.isSelected = true
    }

    /**
     * Displays a confirmation message after snoozing or dismissing the alarm.
     * Optionally launches the post-alarm task (e.g., opening a website or an app)
     * just before finishing the activity.
     *
     * @param titleResId        the resource ID of the title text to display
     * @param descriptionText   the description text to display, or null if none
     * @param accessibilityText the text to be spoken by accessibility services
     * @param shouldLaunchTask  `true` to launch the associated task before closing, `false` otherwise
     */
    private fun finishWithActionMessage(titleResId: Int, descriptionText: String?, accessibilityText: String,
                                        shouldLaunchTask: Boolean) {

        if (SettingsDAO.isAlarmActionMessageHidden(prefs)) {
            if (shouldLaunchTask) {
                AlarmUtils.launchTask(this, mAlarm)
            }

            finish()
            return
        }

        mBinding.contentView.visibility = GONE

        mBinding.actionMessageView.visibility = VISIBLE

        mBinding.actionTitle.setText(titleResId)
        mBinding.actionTitle.setTypeface(generalBoldTypeface)
        mBinding.actionTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, mAlarmTitleFontSize)
        mBinding.actionTitle.setTextColor(mAlarmTitleColor)

        if (descriptionText != null) {
            mBinding.actionDescription.visibility = VISIBLE
            mBinding.actionDescription.setTypeface(generalBoldTypeface)
            mBinding.actionDescription.text = descriptionText
            mBinding.actionDescription.setTextSize(TypedValue.COMPLEX_UNIT_SP, mAlarmTitleFontSize)
            mBinding.actionDescription.setTextColor(mAlarmTitleColor)
        }

        mBinding.actionMessageView.alpha = 0f
        mBinding.actionMessageView.animate()
            .alpha(1f)
            .setDuration(ALERT_REVEAL_DURATION_MILLIS.toLong())
            .withEndAction {
                ViewCompat.setStateDescription(mBinding.actionMessageView, accessibilityText)
                mHandler.postDelayed({
                    if (shouldLaunchTask) {
                        AlarmUtils.launchTask(this@AlarmActivity, mAlarm)
                    }

                    finish()
                }, ALERT_DISMISS_DELAY_MILLIS.toLong())
            }
            .start()
    }

    companion object {
        private val LOGGER = LogUtils.Logger("AlarmActivity")

        private const val POWER_BUTTON_ACTIVATION_DELAY: Long = 1500
        private const val TEXT_FADE_START_THRESHOLD = 0.5f
        private const val TRANSLATION_DURATION_START_DELAY = 1000
        private const val TRANSLATION_DURATION_DELAY = 1000
        private const val TRANSLATION_DURATION_MILLIS = 1000
        private const val ALPHA_DURATION_MILLIS = 400
        private const val ALERT_REVEAL_DURATION_MILLIS = 500
        private const val ALERT_DISMISS_DELAY_MILLIS = 2500

        const val MISSION_ACTION_SNOOZE = 1
        const val MISSION_ACTION_DISMISS = 2

        /**
         * Keys ("instanceId@displayId") of alarm instances that have a started AlarmActivity on a display.
         * Only used on the main thread. The full-screen notification and the cover screen launch can both
         * start this activity for the same alarm. We only drop a copy when the same display already shows
         * one, so the guard never hides an alarm screen the user might be looking at.
         */
        private val sShownKeys = HashSet<String>()

        /**
         * Ids of alarm instances already snoozed or dismissed by a copy of this activity, so another copy
         * doesn't do it again. Main thread only. AlarmService removes the id when the instance rings again.
         */
        private val sHandledInstanceIds = HashSet<Long>()

        private var sLiveActivityCount = 0

        /**
         * Called by AlarmService when an instance starts ringing. A snoozed alarm rings again with the
         * same id, so its alarm screens must be able to handle it again.
         */
        @JvmStatic
        fun onInstanceFired(instanceId: Long) {
            sHandledInstanceIds.remove(instanceId)
        }
    }
}
