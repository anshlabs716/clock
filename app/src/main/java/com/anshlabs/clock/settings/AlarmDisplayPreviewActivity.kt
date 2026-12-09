/*
 * Copyright (C) 2014 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.settings

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.annotation.SuppressLint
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
import android.hardware.camera2.CameraManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Vibrator
import android.text.TextUtils
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator

import androidx.activity.OnBackPressedCallback
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.Insets
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.TextViewCompat
import androidx.lifecycle.Lifecycle

import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.AlarmActivity
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseActivity
import com.anshlabs.clock.controller.AlarmMathMissionController
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.AlarmActivityBinding
import com.anshlabs.clock.settings.PreferencesDefaultValues.ALARM_SNOOZE_DURATION_DISABLED
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.uicomponents.AnalogClock
import com.anshlabs.clock.uicomponents.PillView
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.AnimatorUtils
import com.anshlabs.clock.utils.ClockUtils
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.button.MaterialButton

import android.view.View.GONE
import android.view.View.INVISIBLE
import android.view.View.VISIBLE

import java.io.File
import java.util.Random

class AlarmDisplayPreviewActivity : BaseActivity(), View.OnClickListener, View.OnTouchListener {

    private var mBinding: AlarmActivityBinding? = null

    private var mAlarmFontPath: String? = null
    private var mAlarmTypeface: Typeface? = null
    private var mAlarmBoldTypeface: Typeface? = null
    private val mHandler = Handler(Looper.getMainLooper())
    private var mIsFadeTransition = false
    private var mAlarmTitleFontSize = 0f
    private var mAlarmTitleColor = 0
    private var mAlarmButtonColor = 0
    private var mDismissTitleColor = 0
    private var mSnoozeTitleColor = 0
    private var mDefaultSnoozeMinutes = 0
    private var mCurrentSnoozeMinutes = 0
    private var mIsSwipeActionEnabled = false
    private var mIsSnoozeSelectorDisplayed = false
    private var mSnoozeSelectorEntries: Array<String?>? = null
    private var mSnoozeSelectorValues: IntArray? = null
    private var mSnoozeSelectorIndex = 0
    private var mSnoozeMinusButtonColor = 0
    private var mSnoozePlusButtonColor = 0
    private var mSnoozeMinusSymbolColor = 0
    private var mSnoozePlusSymbolColor = 0
    private var mTranslationAnimator: Animator? = null
    private var mInitialPointerIndex = MotionEvent.INVALID_POINTER_ID
    private var mInitialTouchX = 0f
    private var mIsActionPerformed = false
    private var mVibrator: Vibrator? = null
    private var mVibrationPattern: String? = null
    private var mAreVibrationsEnabled = false
    private var mAreSnoozedOrDismissedAlarmVibrationsEnabled = false
    private var mIsFlashEnabled = false
    private var mCameraManager: CameraManager? = null
    private var mCameraId: String? = null
    private var mFlashState = false
    private var mIsFlashActive = false
    private var mIsUserFlashlightOn = false
    private var mIsTorchStateKnown = false
    private var mTorchCallback: CameraManager.TorchCallback? = null
    private var mFlashRunnable: Runnable? = null
    private var mIsDeletedAfterUse = false
    private var mIsTextShadowDisplayed = false
    private var mShadowColor = 0
    private var mShadowOffset = 0
    private var mShadowRadius = 0f
    private val mMissionRandom = Random()
    private lateinit var mMathMissionController: AlarmMathMissionController

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mBinding = AlarmActivityBinding.inflate(layoutInflater)
        val mBinding = mBinding!!

        val getDarkMode = SettingsDAO.getDarkMode(getPrefs())
        val isAmoledMode = isNight() && getDarkMode == AMOLED_DARK_MODE
        val alarmBackgroundColor = if (isAmoledMode)
            SettingsDAO.getAlarmBackgroundAmoledColor(getPrefs())
        else
            SettingsDAO.getAlarmBackgroundColor(getPrefs(), this)

        mIsDeletedAfterUse = intent.getBooleanExtra(AlarmUtils.EXTRA_PREVIEW_DELETE_AFTER_USE, false)

        mVibrator = applicationContext.getSystemService(Vibrator::class.java)

        mAreVibrationsEnabled = intent.getBooleanExtra(
            AlarmUtils.EXTRA_PREVIEW_VIBRATE, SettingsDAO.areAlarmVibrationsEnabledByDefault(getPrefs())
        )

        mAreSnoozedOrDismissedAlarmVibrationsEnabled = SettingsDAO.areSnoozedOrDismissedAlarmVibrationsEnabled(getPrefs())
        mAlarmFontPath = SettingsDAO.getAlarmFont(getPrefs())
        mIsFadeTransition = SettingsDAO.isFadeTransitionsEnabled(getPrefs())
        mIsSwipeActionEnabled = SettingsDAO.isSwipeActionEnabled(getPrefs())
        mIsSnoozeSelectorDisplayed = SettingsDAO.isSnoozeSelectorDisplayed(getPrefs())
        mAlarmTitleFontSize = SettingsDAO.getAlarmTitleFontSize(getPrefs()).toFloat()
        mAlarmTitleColor = SettingsDAO.getAlarmTitleColor(getPrefs())
        mAlarmButtonColor = SettingsDAO.getAlarmButtonColor(getPrefs(), this)
        mDismissTitleColor = SettingsDAO.getDismissTitleColor(getPrefs())
        mSnoozeTitleColor = SettingsDAO.getSnoozeTitleColor(getPrefs())
        mSnoozeMinusButtonColor = SettingsDAO.getSnoozeMinusButtonColor(getPrefs())
        mSnoozePlusButtonColor = SettingsDAO.getSnoozePlusButtonColor(getPrefs())
        mSnoozeMinusSymbolColor = SettingsDAO.getSnoozeMinusSymbolColor(getPrefs())
        mSnoozePlusSymbolColor = SettingsDAO.getSnoozePlusSymbolColor(getPrefs())
        mIsTextShadowDisplayed = SettingsDAO.isAlarmTextShadowDisplayed(getPrefs())
        mShadowColor = SettingsDAO.getAlarmShadowColor(getPrefs())
        mShadowOffset = SettingsDAO.getAlarmShadowOffset(getPrefs())
        mShadowRadius = mShadowOffset * 0.5f

        window.setBackgroundDrawable(ColorDrawable(alarmBackgroundColor))

        mMathMissionController = AlarmMathMissionController(this, getGeneralBoldTypeface(), getDisplayMetrics(),
            SettingsDAO.isVibrationsEnabled(getPrefs()), object : AlarmMathMissionController.Callback {
                override fun onMissionResolved(action: Int) {
                    if (action == AlarmActivity.MISSION_ACTION_SNOOZE) {
                        performSnooze()
                    } else {
                        performDismiss()
                    }
                }

                override fun onMissionCancelled() {
                }
            })

        if (mAreVibrationsEnabled) {
            mVibrationPattern = intent.getStringExtra(AlarmUtils.EXTRA_PREVIEW_VIBRATION_PATTERN)

            if (TextUtils.isEmpty(mVibrationPattern)) {
                mVibrationPattern = SettingsDAO.getVibrationPattern(getPrefs())
            }
        }

        mIsFlashEnabled = intent.getBooleanExtra(
            AlarmUtils.EXTRA_PREVIEW_FLASH, SettingsDAO.shouldTurnOnBackFlashForTriggeredAlarm(getPrefs()))
            && DeviceUtils.hasBackFlash(this)

        if (mIsFlashEnabled) {
            mCameraManager = applicationContext.getSystemService(CameraManager::class.java)
            mCameraId = DeviceUtils.getBackCameraId(mCameraManager)

            mTorchCallback = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    super.onTorchModeChanged(cameraId, enabled)

                    if (mCameraId != null && mCameraId == cameraId) {
                        if (!mIsFlashActive) {
                            mIsUserFlashlightOn = enabled
                        }

                        if (!mIsTorchStateKnown) {
                            mIsTorchStateKnown = true
                            if (!mIsUserFlashlightOn
                                && !mIsActionPerformed
                                && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                startFlash()
                            }
                        }
                    }
                }
            }

            if (mCameraManager != null) {
                mCameraManager!!.registerTorchCallback(mTorchCallback!!, mHandler)
            }

            mFlashRunnable = object : Runnable {
                override fun run() {
                    mFlashState = !mFlashState
                    DeviceUtils.toggleFlash(mCameraManager, mCameraId, mFlashState)
                    mHandler.postDelayed(this, 500)
                }
            }
        }

        initDefaultSnoozeValue()

        // Honor rotation on tablets; fix the orientation on phones.
        if (isPortrait()) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_NOSENSOR)
        }

        setContentView(mBinding.root)

        applyWindowInsets()

        ThemeUtils.hideSystemBars(window, window.decorView)

        initAlarmBackground()
        initAlarmClock()
        initAlarmTitle()
        initDismissOnlyButton()

        if (mIsSwipeActionEnabled) {
            initSlideModeUI()
        } else {
            initButtonModeUI()
        }

        if (mIsSnoozeSelectorDisplayed) {
            initSnoozeSelector()
        } else {
            mBinding.snoozeSelectorLayout.visibility = GONE
        }

        updateSnoozeText()

        initRingtoneTitle()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finishActivity()
            }
        })
    }

    override fun onResume() {
        super.onResume()

        resetAnimations()

        if (mAreVibrationsEnabled && !mIsActionPerformed && mVibrator != null) {
            Utils.executeVibrations(mVibrator, Utils.getVibrationPatternForKey(mVibrationPattern!!), 0)
        }

        if (mIsFlashEnabled && mIsTorchStateKnown && !mIsActionPerformed) {
            startFlash()
        }
    }

    override fun onStop() {
        super.onStop()

        if (!mIsActionPerformed && mVibrator != null) {
            mVibrator!!.cancel()
        }

        stopFlash()
    }

    override fun onDestroy() {
        stopFlash()

        if (mCameraManager != null && mTorchCallback != null) {
            mCameraManager!!.unregisterTorchCallback(mTorchCallback!!)
        }

        mHandler.removeCallbacksAndMessages(null)

        if (!mIsActionPerformed && mVibrator != null) {
            mVibrator!!.cancel()
        }

        mTranslationAnimator = null
        mVibrator = null
        mCameraManager = null
        mTorchCallback = null
        mFlashRunnable = null
        mBinding = null

        super.onDestroy()
    }

    override fun onClick(view: View) {
        // If alarm swiping is disabled in settings, allow snooze/dismiss by tapping on respective buttons.
        if (!mIsSwipeActionEnabled) {
            if (view == mBinding!!.snoozeButton) {
                snooze()
                return
            } else if (view == mBinding!!.dismissButton) {
                dismiss()
                return
            } else if (view == mBinding!!.dismissOnlyButton) {
                if (isCurrentSnoozeDisabled()) {
                    dismiss()
                } else {
                    snooze()
                }
                return
            }
        }

        if (mIsSnoozeSelectorDisplayed) {
            var indexChanged = false

            if (view == mBinding!!.snoozeSelectorPlus && mSnoozeSelectorIndex < mSnoozeSelectorEntries!!.size - 1) {
                mSnoozeSelectorIndex++
                indexChanged = true
            } else if (view == mBinding!!.snoozeSelectorMinus && mSnoozeSelectorIndex > 0) {
                mSnoozeSelectorIndex--
                indexChanged = true
            }

            if (indexChanged) {
                val selectedValue = mSnoozeSelectorValues!![mSnoozeSelectorIndex]
                mCurrentSnoozeMinutes = if (selectedValue == -1) mDefaultSnoozeMinutes else selectedValue

                updateSnoozeText()
                updateSnoozeButtonsState()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(view: View, event: MotionEvent): Boolean {
        val action = event.actionMasked

        if (action == MotionEvent.ACTION_DOWN) {
            // Track the pointer that initiated the touch sequence.
            mInitialPointerIndex = event.getPointerId(event.actionIndex)

            // Stop the translation
            if (mTranslationAnimator != null && (mTranslationAnimator!!.isRunning || mTranslationAnimator!!.isStarted)) {
                mTranslationAnimator!!.cancel()
            }

            val contentLocation = intArrayOf(0, 0)
            mBinding!!.contentView.getLocationOnScreen(contentLocation)

            mInitialTouchX = event.rawX - contentLocation[0]
        } else if (action == MotionEvent.ACTION_CANCEL) {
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
        mBinding!!.contentView.getLocationOnScreen(contentLocation)

        val x = event.rawX - contentLocation[0]

        var deltaX = x - mInitialTouchX

        // Limit movement within the parent
        var maxDeltaX = (getAvailableSlideZoneWidth() - mBinding!!.alarmButton.width) / 2f
        deltaX = Math.max(-maxDeltaX, Math.min(deltaX, maxDeltaX))
        mBinding!!.alarmButton.translationX = deltaX

        if (Math.abs(deltaX) >= maxDeltaX) {
            if (mTranslationAnimator != null && (mTranslationAnimator!!.isRunning || mTranslationAnimator!!.isStarted)) {
                mTranslationAnimator!!.cancel()
            }
        }

        updateTextAlpha(deltaX)

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            mInitialPointerIndex = MotionEvent.INVALID_POINTER_ID

            if (mBinding!!.contentView.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
                if (deltaX <= -maxDeltaX) {
                    dismiss() // Left = Dismiss in RTL
                } else if (deltaX >= maxDeltaX) {
                    snooze() // Right = Snooze en RTL
                } else {
                    resetAnimations()
                }
            } else {
                if (deltaX >= maxDeltaX) {
                    dismiss() // Right = Dismiss in RTL
                } else if (deltaX <= -maxDeltaX) {
                    snooze() // Left = snooze in LTR
                } else {
                    resetAnimations()
                }
            }
        }

        return true
    }

    override fun getFontsConfig(): UiConfig.Fonts {
        return UiConfig.Fonts(
            getGeneralTypeface(),
            getGeneralBoldTypeface(),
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
        InsetsUtils.doOnApplyWindowInsets(mBinding!!.clockLayout, object : InsetsUtils.OnApplyWindowInsetsListener {
            override fun onApply(v: View, insets: WindowInsetsCompat) {
                // Get the system bar and notch insets
                val bars = insets.getInsets(WindowInsetsCompat.Type.displayCutout())

                v.setPadding(0, bars.top, 0, 0)
            }
        })
    }

    private fun initDefaultSnoozeValue() {
        mDefaultSnoozeMinutes = intent.getIntExtra(AlarmUtils.EXTRA_PREVIEW_SNOOZE_LENGTH, DEFAULT_SNOOZE_VALUE)
        mCurrentSnoozeMinutes = mDefaultSnoozeMinutes
    }

    /**
     * Initializes the background.
     */
    private fun initAlarmBackground() {
        val previewImage = intent.getStringExtra(AlarmUtils.EXTRA_PREVIEW_BACKGROUND_IMAGE)
        val imagePath = if (TextUtils.isEmpty(previewImage))
            SettingsDAO.getAlarmBackgroundImage(getPrefs())
        else
            previewImage

        // Apply a background image and a blur effect.
        if (TextUtils.isEmpty(imagePath)) {
            mBinding!!.alarmBackgroundImage.visibility = View.GONE
            return
        }

        val blurIntensity = intent.getIntExtra(
            AlarmUtils.EXTRA_PREVIEW_BLUR_INTENSITY, SettingsDAO.getAlarmBlurIntensity(getPrefs()))

        AppExecutors.getDiskIO().execute {
            val imageFile = File(imagePath)
            var bitmap: Bitmap? = null

            if (imageFile.exists()) {
                bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
            }

            val finalBitmap = bitmap

            AppExecutors.getMainThread().post {
                if (isFinishing || isDestroyed) {
                    return@post
                }

                if (finalBitmap != null) {
                    mBinding!!.alarmBackgroundImage.visibility = View.VISIBLE
                    mBinding!!.alarmBackgroundImage.setImageBitmap(finalBitmap)

                    if (SdkUtils.isAtLeastAndroid12() && blurIntensity != DEFAULT_BLUR_INTENSITY) {
                        val blur = RenderEffect.createBlurEffect(blurIntensity.toFloat(), blurIntensity.toFloat(), Shader.TileMode.CLAMP)
                        mBinding!!.alarmBackgroundImage.setRenderEffect(blur)
                    }
                } else {
                    LogUtils.e("Image file not found or Bitmap null for path: " + imagePath)
                }
            }
        }
    }

    /**
     * Initializes the digital or analog clock.
     */
    private fun initAlarmClock() {
        val alarmClockStyle: DataModel.ClockStyle = SettingsDAO.getAlarmClockStyle(getPrefs())
        val isAlarmSecondHandDisplayed = SettingsDAO.isAlarmSecondHandDisplayed(getPrefs())
        val alarmClockColor = SettingsDAO.getAlarmClockColor(getPrefs())
        val alarmDigitalClockFontSize = SettingsDAO.getAlarmDigitalClockFontSize(getPrefs())

        val analogClock: AnalogClock = mBinding!!.analogClock

        analogClock.configure(
            alarmClockStyle,
            SettingsDAO.getAlarmClockDial(getPrefs()),
            SettingsDAO.getAlarmClockDialMaterial(getPrefs()),
            SettingsDAO.getAlarmClockSecondHand(getPrefs()),
            getActiveAccentColor(),
            alarmClockColor,
            SettingsDAO.getAlarmSecondHandColor(getPrefs(), this),
            true
        )

        ClockUtils.setClockStyle(alarmClockStyle, mBinding!!.digitalClock, analogClock)

        val previewHour = intent.getIntExtra(AlarmUtils.EXTRA_PREVIEW_HOUR, -1)
        val previewMinute = intent.getIntExtra(AlarmUtils.EXTRA_PREVIEW_MINUTE, -1)

        if (alarmClockStyle == DataModel.ClockStyle.DIGITAL) {
            val fonts = getFontsConfig()
            val alarmFont: Typeface = if (fonts.alarmClockFont != null) fonts.alarmClockFont else fonts.general
            val amPmTypeface = getAlarmBoldTypeface()
            mBinding!!.digitalClock.typeface = alarmFont
            ClockUtils.setDigitalClockTimeFormat(mBinding!!.digitalClock, false, 0.4f, amPmTypeface, "sans-serif", Typeface.BOLD, false)
            mBinding!!.digitalClock.applyUserPreferredTextSizeSp(alarmDigitalClockFontSize.toFloat())
            mBinding!!.digitalClock.setTextColor(alarmClockColor)

            // Display a shadow if enabled in the settings
            if (mIsTextShadowDisplayed) {
                mBinding!!.digitalClock.setShadowLayer(mShadowRadius, mShadowOffset.toFloat(), mShadowOffset.toFloat(), mShadowColor)
            }

            if (previewHour != -1 && previewMinute != -1) {
                mBinding!!.digitalClock.setStaticTime(previewHour, previewMinute)
            }
        } else {
            ClockUtils.adjustAnalogClockSize(
                mBinding!!.analogClock,
                getDisplayMetrics(),
                SettingsDAO.getAlarmAnalogClockSize(getPrefs()).toFloat(),
                false,
                isTablet(),
                isLandscape()
            )

            ClockUtils.setAnalogClockSecondsEnabled(alarmClockStyle, mBinding!!.analogClock, isAlarmSecondHandDisplayed)

            if (previewHour != -1 && previewMinute != -1) {
                mBinding!!.analogClock.setStaticTime(previewHour, previewMinute)
            }
        }
    }

    /**
     * Initializes the alarm title.
     */
    private fun initAlarmTitle() {
        val previewLabel = intent.getStringExtra(AlarmUtils.EXTRA_PREVIEW_LABEL)

        mBinding!!.alarmTitle.text = if (TextUtils.isEmpty(previewLabel)) getString(R.string.app_label) else previewLabel
        mBinding!!.alarmTitle.typeface = getGeneralBoldTypeface()
        mBinding!!.alarmTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, mAlarmTitleFontSize)
        mBinding!!.alarmTitle.setTextColor(mAlarmTitleColor)

        if (SettingsDAO.isAlarmTitleDisplayedOnSingleLine(getPrefs())) {
            TextViewCompat.setAutoSizeTextTypeWithDefaults(mBinding!!.alarmTitle, TextViewCompat.AUTO_SIZE_TEXT_TYPE_NONE)
            mBinding!!.alarmTitle.setSingleLine(true)
            mBinding!!.alarmTitle.isSelected = true // Allow text scrolling
            mBinding!!.alarmTitle.ellipsize = TextUtils.TruncateAt.MARQUEE
            mBinding!!.alarmTitle.setMarqueeRepeatLimit(-1)
            mBinding!!.alarmTitle.setHorizontallyScrolling(true)
        } else {
            mBinding!!.alarmTitle.setSingleLine(false)
            mBinding!!.alarmTitle.isSelected = false
            mBinding!!.alarmTitle.ellipsize = null
            mBinding!!.alarmTitle.setHorizontallyScrolling(false)

            TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                mBinding!!.alarmTitle,
                12,
                mAlarmTitleFontSize.toInt(),
                2,
                TypedValue.COMPLEX_UNIT_SP
            )
        }

        // Display a shadow if enabled in the settings
        if (mIsTextShadowDisplayed) {
            mBinding!!.alarmTitle.setShadowLayer(mShadowRadius, mShadowOffset.toFloat(), mShadowOffset.toFloat(), mShadowColor)
        }
    }

    /**
     * Initializes the slide mode.
     */
    private fun initSlideModeUI() {
        val slideZoneHeightPx = dpToPx(SettingsDAO.getSlideZoneHeight(getPrefs()).toFloat(), getDisplayMetrics()).toInt()

        val zoneParams: ViewGroup.LayoutParams? = mBinding!!.slideZoneLayout.layoutParams
        if (zoneParams != null) {
            zoneParams.height = slideZoneHeightPx
            mBinding!!.slideZoneLayout.layoutParams = zoneParams
        }

        val visualButtonHeightPx = slideZoneHeightPx
            - mBinding!!.slideZoneLayout.paddingTop
            - mBinding!!.slideZoneLayout.paddingBottom
            - mBinding!!.alarmButton.getInsetTop()
            - mBinding!!.alarmButton.getInsetBottom()

        val factor = if (isTablet()) 1.5f else 1.25f
        mBinding!!.alarmButton.setMinWidth((visualButtonHeightPx * factor).toInt())

        mBinding!!.slideZoneLayout.visibility = VISIBLE
        mBinding!!.snoozeButton.visibility = GONE
        mBinding!!.dismissButton.visibility = GONE
        mBinding!!.dismissOnlyButton.visibility = GONE

        initSlideColors()
        initSlideTexts()
        initSlideAnimations()
    }

    /**
     * Initializes the slide mode colors.
     */
    private fun initSlideColors() {
        val slideZoneColor = SettingsDAO.getSlideZoneColor(getPrefs())

        val background: Drawable? = AppCompatResources.getDrawable(this, R.drawable.bg_alarm_slide_zone)
        if (background != null) {
            DrawableCompat.setTint(background, slideZoneColor)
        }

        mBinding!!.slideZoneLayout.background = background
        mBinding!!.alarmButton.setBackgroundColor(mAlarmButtonColor)
    }

    /**
     * Initializes the slide mode texts.
     */
    private fun initSlideTexts() {
        mBinding!!.alarmButton.contentDescription = getString(
            if (isCurrentSnoozeDisabled()) {
                if (mIsDeletedAfterUse)
                    R.string.description_direction_both_for_occasional_non_repeatable_alarm
                else
                    R.string.description_direction_both_for_non_repeatable_alarm
            } else {
                if (mIsDeletedAfterUse)
                    R.string.description_direction_both_for_occasional_alarm
                else
                    R.string.description_direction_both
            }
        )

        mBinding!!.snoozeText.typeface = getGeneralBoldTypeface()
        mBinding!!.snoozeText.setTextColor(mSnoozeTitleColor)
        val snoozeTextRes = if (isCurrentSnoozeDisabled())
            (if (mIsDeletedAfterUse) R.string.delete else R.string.button_action_dismiss)
        else
            R.string.button_action_snooze
        mBinding!!.snoozeText.text = getString(snoozeTextRes)

        mBinding!!.dismissText.typeface = getGeneralBoldTypeface()
        mBinding!!.dismissText.setTextColor(mDismissTitleColor)
        mBinding!!.dismissText.text = getString(
            if (mIsDeletedAfterUse)
                R.string.delete
            else
                R.string.button_action_dismiss
        )
    }

    /**
     * Initializes the slide mode animations.
     */
    private fun initSlideAnimations() {
        mBinding!!.alarmButton.setOnTouchListener(this)

        mBinding!!.pill.setFillColor(ColorUtils.setAlphaComponent(mAlarmButtonColor, 128))

        mBinding!!.pill.post {
            mBinding!!.pill.setPillHeight(
                (mBinding!!.alarmButton.height
                    - mBinding!!.alarmButton.getInsetTop()
                    - mBinding!!.alarmButton.getInsetBottom()).toFloat()
            )
            val pillStretchWidth = getAvailableSlideZoneWidth() / 2f
            val originalFillColor = mBinding!!.pill.getFillColor()

            // Move to left
            val toLeftAnimator = AnimatorSet()
            toLeftAnimator.playTogether(
                translationAnimator(mBinding!!.pill, pillStretchWidth,
                    mBinding!!.pill.getPillCenterX() - pillStretchWidth / 2),
                alphaAnimator(mBinding!!.pill, originalFillColor)
            )
            toLeftAnimator.startDelay = TRANSLATION_DURATION_START_DELAY.toLong()
            toLeftAnimator.duration = TRANSLATION_DURATION_MILLIS.toLong()

            // Apply alpha
            val alphaLeft = alphaAnimator(mBinding!!.pill, ColorUtils.setAlphaComponent(originalFillColor, 0))
            alphaLeft.duration = ALPHA_DURATION_MILLIS.toLong()

            // Reset position and alpha
            val resetAndRestoreLeft = AnimatorSet()
            resetAndRestoreLeft.playTogether(
                translationAnimator(mBinding!!.pill, 0f, mBinding!!.pill.getPillCenterX()),
                alphaAnimator(mBinding!!.pill, originalFillColor)
            )
            resetAndRestoreLeft.duration = 0

            // Move to right
            val toRightAnimator = translationAnimator(mBinding!!.pill, pillStretchWidth,
                mBinding!!.pill.getPillCenterX() + pillStretchWidth / 2)
            toRightAnimator.startDelay = TRANSLATION_DURATION_DELAY.toLong()
            toRightAnimator.duration = TRANSLATION_DURATION_MILLIS.toLong()

            // Apply alpha
            val alphaRight = alphaAnimator(mBinding!!.pill, ColorUtils.setAlphaComponent(originalFillColor, 0))
            alphaRight.duration = ALPHA_DURATION_MILLIS.toLong()

            // Reset position and alpha
            val resetAndRestoreRight = AnimatorSet()
            resetAndRestoreRight.playTogether(
                translationAnimator(mBinding!!.pill, 0f, mBinding!!.pill.getPillCenterX()),
                alphaAnimator(mBinding!!.pill, originalFillColor)
            )
            resetAndRestoreRight.duration = 0

            // Sequence
            val translationSequence = AnimatorSet()
            translationSequence.playSequentially(
                toLeftAnimator, alphaLeft, resetAndRestoreLeft, toRightAnimator, alphaRight, resetAndRestoreRight)
            translationSequence.interpolator = AccelerateDecelerateInterpolator()
            // Listener to repeat animation if needed
            translationSequence.addListener(object : AnimatorListenerAdapter() {

                private var wasCancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    mBinding!!.pill.setFillColor(Color.TRANSPARENT)

                    wasCancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!wasCancelled && mTranslationAnimator == animation) {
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
        mBinding!!.slideZoneLayout.visibility = INVISIBLE

        if (isDefaultSnoozeDisabled()) {
            initDismissOnlyButton()
        } else {
            initSnoozeAndDismissButtons()
        }
    }

    /**
     * Initializes the "Dismiss only" button.
     */
    private fun initDismissOnlyButton() {
        mBinding!!.snoozeButton.visibility = GONE
        mBinding!!.dismissButton.visibility = GONE

        val dismissTextRes = if (mIsDeletedAfterUse) R.string.delete else R.string.button_action_dismiss
        val dismissDescRes = if (mIsDeletedAfterUse)
            R.string.description_dismiss_button_for_occasional_alarm
        else
            R.string.description_dismiss_button

        mBinding!!.dismissOnlyButton.setBackgroundColor(SettingsDAO.getDismissButtonColor(getPrefs(), this))
        mBinding!!.dismissOnlyButton.setTextColor(mDismissTitleColor)
        mBinding!!.dismissOnlyButton.typeface = getGeneralBoldTypeface()
        mBinding!!.dismissOnlyButton.text = getString(dismissTextRes)
        mBinding!!.dismissOnlyButton.contentDescription = getString(dismissDescRes)

        mBinding!!.dismissOnlyButton.visibility = VISIBLE
        mBinding!!.dismissOnlyButton.setOnClickListener(this)
        // Allow text scrolling (all other attributes are indicated in the "alarm_activity.xml" file)
        mBinding!!.dismissOnlyButton.isSelected = true
    }

    /**
     * Initializes the "Snooze" and "Dismiss" buttons.
     */
    private fun initSnoozeAndDismissButtons() {
        mBinding!!.dismissOnlyButton.visibility = GONE

        mBinding!!.snoozeButton.setBackgroundColor(SettingsDAO.getSnoozeButtonColor(getPrefs(), this))
        mBinding!!.snoozeButton.setTextColor(mSnoozeTitleColor)
        mBinding!!.snoozeButton.text = getString(R.string.button_action_snooze)
        mBinding!!.snoozeButton.typeface = getGeneralBoldTypeface()
        mBinding!!.snoozeButton.contentDescription = getString(R.string.description_snooze_button)
        mBinding!!.snoozeButton.visibility = VISIBLE
        mBinding!!.snoozeButton.setOnClickListener(this)

        val dismissTextRes = if (mIsDeletedAfterUse) R.string.delete else R.string.button_action_dismiss
        val dismissDescRes = if (mIsDeletedAfterUse)
            R.string.description_dismiss_button_for_occasional_alarm
        else
            R.string.description_dismiss_button

        mBinding!!.dismissButton.setBackgroundColor(SettingsDAO.getDismissButtonColor(getPrefs(), this))
        mBinding!!.dismissButton.setTextColor(mDismissTitleColor)
        mBinding!!.dismissButton.text = getString(dismissTextRes)
        mBinding!!.dismissButton.typeface = getGeneralBoldTypeface()
        mBinding!!.dismissButton.contentDescription = getString(dismissDescRes)
        mBinding!!.dismissButton.visibility = VISIBLE
        mBinding!!.dismissButton.setOnClickListener(this)

        // Allow text scrolling (all other attributes are indicated in the "alarm_activity.xml" file)
        mBinding!!.snoozeButton.isSelected = true
        mBinding!!.dismissButton.isSelected = true
    }

    /**
     * Initializes the snooze selector.
     */
    private fun initSnoozeSelector() {
        mSnoozeSelectorValues = resources.getIntArray(R.array.alarm_snooze_selector_values)
        mSnoozeSelectorEntries = arrayOfNulls(mSnoozeSelectorValues!!.size)

        for (i in mSnoozeSelectorValues!!.indices) {
            val snoozeValue = mSnoozeSelectorValues!![i]

            if (snoozeValue == -1) {
                if (mDefaultSnoozeMinutes == ALARM_SNOOZE_DURATION_DISABLED) {
                    // "Default (None)"
                    mSnoozeSelectorEntries!![i] =
                        String.format("%s (%s)", getString(R.string.label_default), getString(R.string.snooze_duration_none))
                } else {
                    // "Default (X min)"
                    val defaultTimeStr = AlarmUtils.getSnoozeText(this, mDefaultSnoozeMinutes, true)
                    mSnoozeSelectorEntries!![i] = String.format("%s (%s)", getString(R.string.label_default), defaultTimeStr)
                }
            } else {
                // "Snooze X min"
                val timeStr = AlarmUtils.getSnoozeText(this, snoozeValue, true)
                mSnoozeSelectorEntries!![i] = getString(R.string.alarm_alert_snooze_text) + " " + timeStr
            }
        }

        initSnoozeSelectorStyle()
        initSnoozeSelectorListeners()

        mSnoozeSelectorIndex = findIndexForInstanceSnooze(mCurrentSnoozeMinutes, mDefaultSnoozeMinutes)

        updateSnoozeButtonsState()
        mBinding!!.snoozeSelectorLayout.visibility = VISIBLE
    }

    /**
     * Initializes the snooze selector style.
     */
    private fun initSnoozeSelectorStyle() {
        val snoozeZoneColor = SettingsDAO.getSnoozeZoneColor(getPrefs())
        val snoozeTextColor = SettingsDAO.getSnoozeSelectorTextColor(getPrefs())

        mBinding!!.snoozeSelectorText.backgroundTintList = ColorStateList.valueOf(snoozeZoneColor)
        mBinding!!.snoozeSelectorText.typeface = getGeneralBoldTypeface()
        mBinding!!.snoozeSelectorText.setTextColor(snoozeTextColor)

        styleSnoozeButton(mBinding!!.snoozeSelectorMinus, mSnoozeMinusButtonColor, mSnoozeMinusSymbolColor, true)

        styleSnoozeButton(mBinding!!.snoozeSelectorPlus, mSnoozePlusButtonColor, mSnoozePlusSymbolColor, true)
    }

    /**
     * Initializes the snooze selector listeners when the buttons are pressed and the selector area
     * is long-pressed.
     */
    private fun initSnoozeSelectorListeners() {
        mBinding!!.snoozeSelectorText.setOnLongClickListener { v ->
            snooze()
            true
        }

        mBinding!!.snoozeSelectorMinus.setOnClickListener(this)
        mBinding!!.snoozeSelectorPlus.setOnClickListener(this)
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
        for (i in 1 until mSnoozeSelectorValues!!.size) {
            if (mSnoozeSelectorValues!![i] == instanceValue) {
                return i
            }
        }

        // If nothing is found, it falls back to the default
        return 0
    }

    /**
     * Initializes the ringtone title.
     */
    private fun initRingtoneTitle() {
        if (SettingsDAO.isRingtoneTitleDisplayed(getPrefs())) {
            mBinding!!.ringtoneLayout.visibility = VISIBLE

            displayRingtoneTitle()
        } else {
            mBinding!!.ringtoneLayout.visibility = GONE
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
     * Enables or disables the plus and minus buttons based on the current snooze selector index.
     */
    private fun updateSnoozeButtonsState() {
        val minusEnabled = mSnoozeSelectorIndex > 0
        val plusEnabled = mSnoozeSelectorIndex < mSnoozeSelectorEntries!!.size - 1

        styleSnoozeButton(mBinding!!.snoozeSelectorMinus, mSnoozeMinusButtonColor, mSnoozeMinusSymbolColor, minusEnabled)

        styleSnoozeButton(mBinding!!.snoozeSelectorPlus, mSnoozePlusButtonColor, mSnoozePlusSymbolColor, plusEnabled)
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
     * Updates the displayed snooze text according to the current selector index.
     */
    private fun updateSnoozeText() {
        if (!mIsSnoozeSelectorDisplayed || mSnoozeSelectorEntries == null) {
            return
        }

        mBinding!!.snoozeSelectorText.text = mSnoozeSelectorEntries!![mSnoozeSelectorIndex]

        if (!isDefaultSnoozeDisabled()) {
            // Nothing to change if snooze is enabled
            return
        }

        val isDefault = mSnoozeSelectorIndex == 0
        val textRes = if (isDefault)
            (if (mIsDeletedAfterUse) R.string.delete else R.string.button_action_dismiss)
        else
            R.string.button_action_snooze

        if (mIsSwipeActionEnabled) {
            mBinding!!.snoozeText.text = getString(textRes)
        } else {
            mBinding!!.dismissOnlyButton.text = getString(textRes)
        }
    }

    /**
     * Returns the width available for animations or interactions in the slide area,
     * excluding the left and right paddings of the layout.
     */
    private fun getAvailableSlideZoneWidth(): Float {
        return (mBinding!!.slideZoneLayout.width - mBinding!!.slideZoneLayout.paddingStart - mBinding!!.slideZoneLayout.paddingEnd).toFloat()
    }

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
        return ObjectAnimator.ofPropertyValuesHolder(view, PropertyValuesHolder.ofObject(
            PillView.FILL_COLOR, AnimatorUtils.ARGB_EVALUATOR, alphaColor))
    }

    /**
     * Apply transparency to "Snooze" and "Dismiss" texts based on movement direction.
     */
    private fun updateTextAlpha(deltaX: Float) {
        val parentView = mBinding!!.alarmButton.parent as View
        val parentPaddingHorizontal = parentView.paddingStart + parentView.paddingLeft
        val parentWidth = parentView.width - (parentPaddingHorizontal)
        var maxDeltaX = (parentWidth - mBinding!!.alarmButton.width).toFloat()
        maxDeltaX /= 2f // since the displacement is centered

        val threshold = TEXT_FADE_START_THRESHOLD * maxDeltaX
        val absDeltaX = Math.abs(deltaX)

        if (absDeltaX <= threshold) {
            mBinding!!.snoozeText.alpha = 1.0f
            mBinding!!.dismissText.alpha = 1.0f
            return
        }

        var fadeFraction = (absDeltaX - threshold) / (maxDeltaX - threshold)
        fadeFraction = Math.min(fadeFraction, 1.0f)
        val alpha = 1.0f - fadeFraction

        val isRTL = mBinding!!.contentView.layoutDirection == View.LAYOUT_DIRECTION_RTL

        if (deltaX > 0 && !isRTL || deltaX < 0 && isRTL) {
            // Swipe right (Dismiss right side in LTR, left in RTL)
            mBinding!!.dismissText.alpha = alpha
            mBinding!!.snoozeText.alpha = 1.0f
        } else {
            // Swipe left (Snooze left in LTR, right in RTL)
            mBinding!!.snoozeText.alpha = alpha
            mBinding!!.dismissText.alpha = 1.0f
        }
    }

    /**
     * Set animators to initial values, reset text transparency and restart translation on pill view.
     */
    private fun resetAnimations() {
        mBinding!!.snoozeText.alpha = 1.0f
        mBinding!!.dismissText.alpha = 1.0f

        mBinding!!.alarmButton.animate()
            .translationX(0f)
            .setDuration(AnimatorUtils.SHORT_ANIMATION_DURATION)
            .start()

        if (mTranslationAnimator != null && !mTranslationAnimator!!.isRunning) {
            mTranslationAnimator!!.start()
        }
    }

    /**
     * Snooze as a real alarm starting with the math challenge, if applicable.
     */
    private fun snooze() {
        requestAlarmAction(AlarmActivity.MISSION_ACTION_SNOOZE)
    }

    /**
     * Dismiss as a real alarm starting with the math challenge, if applicable.
     */
    private fun dismiss() {
        requestAlarmAction(AlarmActivity.MISSION_ACTION_DISMISS)
    }

    private fun requestAlarmAction(action: Int) {
        var mathHardnessLevel = intent.getStringExtra(AlarmUtils.EXTRA_PREVIEW_MATH_HARDNESS_LEVEL)

        if (mathHardnessLevel == null || !SettingsDAO.getAlarmFeaturesToDisplay(getPrefs()).contains(VISIBLE_MATH_HARDNESS_LEVEL)) {
            mathHardnessLevel = SettingsDAO.getAlarmMathHardnessLevel(getPrefs())
        }

        if (mathHardnessLevel == DEFAULT_MATH_HARDNESS_LEVEL) {
            if (action == AlarmActivity.MISSION_ACTION_SNOOZE) {
                performSnooze()
            } else {
                performDismiss()
            }

            return
        }

        resetAnimations()

        mMathMissionController.requestMissionAction(action, mathHardnessLevel, mMissionRandom)
    }

    /**
     * Perform snooze animation.
     */
    private fun performSnooze() {
        mIsActionPerformed = true

        stopFlash()

        if (mAreVibrationsEnabled && mVibrator != null) {
            mVibrator!!.cancel()
        }

        if (isCurrentSnoozeDisabled()) {
            if (mAreSnoozedOrDismissedAlarmVibrationsEnabled) {
                // Single vibration
                Utils.executeVibrations(mVibrator, longArrayOf(700, 500), -1)
            }

            val dismissTitleResId = if (mIsDeletedAfterUse)
                R.string.alarm_alert_off_and_deleted_text
            else
                R.string.alarm_alert_off_text

            finishWithActionMessage(dismissTitleResId, null)
        } else {
            if (mAreSnoozedOrDismissedAlarmVibrationsEnabled) {
                // Double vibration
                Utils.executeVibrations(mVibrator, longArrayOf(700, 200, 100, 500), -1)
            }

            finishWithActionMessage(R.string.alarm_alert_snoozed_text,
                AlarmUtils.getSnoozeText(this, mCurrentSnoozeMinutes, false))
        }
    }

    /**
     * Perform dismiss animation.
     */
    private fun performDismiss() {
        mIsActionPerformed = true

        stopFlash()

        if (mAreVibrationsEnabled && mVibrator != null) {
            mVibrator!!.cancel()
        }

        if (mAreSnoozedOrDismissedAlarmVibrationsEnabled) {
            // Single vibration
            Utils.executeVibrations(mVibrator, longArrayOf(700, 500), -1)
        }

        val dismissTitleResId = if (mIsDeletedAfterUse)
            R.string.alarm_alert_off_and_deleted_text
        else
            R.string.alarm_alert_off_text

        finishWithActionMessage(dismissTitleResId, null)
    }

    private fun isDefaultSnoozeDisabled(): Boolean {
        return mDefaultSnoozeMinutes == ALARM_SNOOZE_DURATION_DISABLED
    }

    private fun isCurrentSnoozeDisabled(): Boolean {
        return mCurrentSnoozeMinutes == ALARM_SNOOZE_DURATION_DISABLED
    }

    private fun startFlash() {
        if (mIsUserFlashlightOn || mIsFlashActive || mCameraId == null) {
            return
        }

        mIsFlashActive = true
        mFlashState = false
        mHandler.post(mFlashRunnable!!)
    }

    private fun stopFlash() {
        val flashRunnable = mFlashRunnable
        if (flashRunnable != null) {
            mHandler.removeCallbacks(flashRunnable)
        }

        if (mIsFlashActive) {
            DeviceUtils.toggleFlash(mCameraManager, mCameraId, false)
        }

        mIsFlashActive = false
        mFlashState = false
    }

    /**
     * Display ringtone title if enabled in <i>"Customize alarm display"</i> settings.
     */
    private fun displayRingtoneTitle() {
        val previewRingtoneStr = intent.getStringExtra(AlarmUtils.EXTRA_PREVIEW_RINGTONE)
        val ringtoneUri: Uri?
        var ringtoneTitleText: String
        val musicIcon: Drawable?

        if (previewRingtoneStr == null) {
            ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        } else {
            ringtoneUri = if (previewRingtoneStr.isEmpty()) null else Uri.parse(previewRingtoneStr)
        }

        if (ringtoneUri == null) {
            ringtoneTitleText = getString(R.string.silent_ringtone_title)
            musicIcon = AppCompatResources.getDrawable(this, R.drawable.ic_ringtone_silent)
        } else {
            ringtoneTitleText = getDataModel().getRingtoneTitle(ringtoneUri)
            musicIcon = AppCompatResources.getDrawable(this, R.drawable.ic_music_note)
        }

        val iconSize = dpToPx(24f, getDisplayMetrics()).toInt()
        val ringtoneTitleColor = SettingsDAO.getRingtoneTitleColor(getPrefs())

        if (musicIcon != null) {
            musicIcon.setTint(ringtoneTitleColor)

            if (mIsTextShadowDisplayed) {
                // Convert the drawable to a bitmap
                val iconBitmap = Bitmap.createBitmap(iconSize, iconSize, Bitmap.Config.ARGB_8888)
                val iconCanvas = Canvas(iconBitmap)
                musicIcon.setBounds(0, 0, iconSize, iconSize)
                musicIcon.draw(iconCanvas)

                // Create the alpha mask for the shadow
                val shadowBitmap = iconBitmap.extractAlpha()
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                shadowPaint.color = mShadowColor
                shadowPaint.maskFilter = BlurMaskFilter(mShadowRadius * 1.5f, BlurMaskFilter.Blur.NORMAL)

                // Create the final bitmap with space for the shadow
                val finalWidth = iconSize + mShadowOffset
                val finalHeight = iconSize + mShadowOffset
                val finalBitmap = Bitmap.createBitmap(finalWidth, finalHeight, Bitmap.Config.ARGB_8888)
                val finalCanvas = Canvas(finalBitmap)

                // Draw the blurred shadow with an offset
                finalCanvas.drawBitmap(shadowBitmap, mShadowOffset.toFloat(), mShadowOffset.toFloat(), shadowPaint)

                // Draw the normal icon on top
                finalCanvas.drawBitmap(iconBitmap, 0f, 0f, null)

                // Apply the result to the ImageView
                mBinding!!.ringtoneIcon.setImageBitmap(finalBitmap)

                mBinding!!.ringtoneTitle.setShadowLayer(mShadowRadius, mShadowOffset.toFloat(), mShadowOffset.toFloat(), mShadowColor)
            } else {
                mBinding!!.ringtoneIcon.setImageDrawable(musicIcon)
            }
        }

        mBinding!!.ringtoneTitle.text = ringtoneTitleText
        mBinding!!.ringtoneTitle.typeface = getGeneralBoldTypeface()
        mBinding!!.ringtoneTitle.setTextColor(ringtoneTitleColor)
        // Allow text scrolling (all other attributes are indicated in the "alarm_activity.xml" file)
        mBinding!!.ringtoneTitle.isSelected = true
    }

    /**
     * Display a message after snoozing or dismissing the alarm.
     */
    private fun finishWithActionMessage(titleResId: Int, descriptionText: String?) {
        if (SettingsDAO.isAlarmActionMessageHidden(getPrefs())) {
            finishActivity()
            return
        }

        mBinding!!.contentView.visibility = GONE

        mBinding!!.actionMessageView.visibility = VISIBLE

        mBinding!!.actionTitle.setText(titleResId)
        mBinding!!.actionTitle.typeface = getGeneralBoldTypeface()
        mBinding!!.actionTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, mAlarmTitleFontSize)
        mBinding!!.actionTitle.setTextColor(mAlarmTitleColor)

        if (descriptionText != null) {
            mBinding!!.actionDescription.visibility = VISIBLE
            mBinding!!.actionDescription.text = descriptionText
            mBinding!!.actionDescription.typeface = getGeneralBoldTypeface()
            mBinding!!.actionDescription.setTextSize(TypedValue.COMPLEX_UNIT_SP, mAlarmTitleFontSize)
            mBinding!!.actionDescription.setTextColor(mAlarmTitleColor)
        }

        mBinding!!.actionMessageView.alpha = 0f
        mBinding!!.actionMessageView.animate()
            .alpha(1f)
            .setDuration(ALERT_REVEAL_DURATION_MILLIS.toLong())
            .withEndAction { mHandler.postDelayed(this::finishActivity, ALERT_DISMISS_DELAY_MILLIS.toLong()) }
            .start()
    }

    private fun finishActivity() {
        ThemeUtils.finishActivityWithTransition(this, mIsFadeTransition)
    }

    companion object {
        private const val DEFAULT_SNOOZE_VALUE = 10
        private const val TEXT_FADE_START_THRESHOLD = 0.5f
        private const val TRANSLATION_DURATION_START_DELAY = 1000
        private const val TRANSLATION_DURATION_DELAY = 400
        private const val TRANSLATION_DURATION_MILLIS = 1000
        private const val ALPHA_DURATION_MILLIS = 400
        private const val ALERT_REVEAL_DURATION_MILLIS = 500
        private const val ALERT_DISMISS_DELAY_MILLIS = 2500
    }
}
