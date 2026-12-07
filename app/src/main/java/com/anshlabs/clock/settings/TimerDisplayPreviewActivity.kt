/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.settings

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
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView

import androidx.activity.OnBackPressedCallback
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.Insets
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.WindowInsetsCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseActivity
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.databinding.ExpiredTimersActivityBinding
import com.anshlabs.clock.databinding.TimerItemBinding
import com.anshlabs.clock.databinding.TimerItemCompactBinding
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_VIBRATION_PATTERN
import com.anshlabs.clock.timer.BaseTimerItem
import com.anshlabs.clock.timer.TimerItem
import com.anshlabs.clock.timer.TimerItemCompact
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils

import android.view.View.INVISIBLE
import android.view.View.VISIBLE

import java.io.File

class TimerDisplayPreviewActivity : BaseActivity() {

    private var mBinding: ExpiredTimersActivityBinding? = null

    private lateinit var mCardStyleConfig: UiConfig.CardStyle
    private var mIsFadeTransition = false
    private var mTimerFontPath: String? = null
    private var mTimerTimeTypeface: Typeface? = null
    private var mAreTimerButtonPositionsInverted = false
    private var mIsIndicatorStateDisplayed = false
    private var mColorPaused = 0
    private var mColorRunning = 0
    private var mColorExpired = 0
    private var mColorMissed = 0
    private var mMargin10 = 0

    /**
     * The scene root for transitions when expired timers are added/removed from this container.
     */
    private var mExpiredTimersScrollView: ViewGroup? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mBinding = ExpiredTimersActivityBinding.inflate(layoutInflater)
        val mBinding = mBinding!!

        mCardStyleConfig = getCardStyleConfig()

        mTimerFontPath = SettingsDAO.getTimerDurationFont(getPrefs())
        mIsFadeTransition = SettingsDAO.isFadeTransitionsEnabled(getPrefs())
        mAreTimerButtonPositionsInverted = SettingsDAO.areTimerButtonPositionsInverted(getPrefs())
        mIsIndicatorStateDisplayed = SettingsDAO.isTimerStateIndicatorDisplayed(getPrefs())
        mColorPaused = SettingsDAO.getPausedTimerIndicatorColor(getPrefs())
        mColorRunning = SettingsDAO.getRunningTimerIndicatorColor(getPrefs())
        mColorExpired = SettingsDAO.getExpiredTimerIndicatorColor(getPrefs())
        mColorMissed = SettingsDAO.getMissedTimerIndicatorColor(getPrefs())
        mMargin10 = dpToPx(10f, getDisplayMetrics()).toInt()

        // Honor rotation on tablets; fix the orientation on phones.
        if (isPortrait()) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_NOSENSOR)
        }

        setContentView(mBinding.root)

        window.setBackgroundDrawable(ColorDrawable(ThemeUtils.getNightBackgroundColor(this, getActiveAccentColor())))

        if (mBinding.expiredTimersScrollVertical != null) {
            mExpiredTimersScrollView = mBinding.expiredTimersScrollVertical
        } else {
            mExpiredTimersScrollView = mBinding.expiredTimersScrollHorizontal
        }

        if (SettingsDAO.isTimerRingtoneTitleDisplayed(getPrefs())) {
            displayRingtoneTitle()
            mBinding.ringtoneLayout.visibility = VISIBLE
        }

        initTimerBackground()

        // Creating a dummy timer
        val fakeTimer = Timer(
            -1,
            Timer.State.EXPIRED,
            60_000L,
            60_000L,
            System.currentTimeMillis(),
            System.currentTimeMillis(),
            0L,
            "Timer preview",
            "60",
            "60",
            null,
            1,
            0,
            false,
            DEFAULT_VIBRATION_PATTERN,
            false,
            false,
            false
        )

        // Add dummy timer to view
        addTimer(fakeTimer)

        ThemeUtils.hideSystemBars(window, window.decorView)

        applyWindowInsets()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finishActivity()
            }
        })
    }

    override fun onDestroy() {
        mTimerTimeTypeface = null

        mBinding = null

        super.onDestroy()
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
                bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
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
        mBinding!!.ringtoneTitle.typeface = getGeneralBoldTypeface()
        mBinding!!.ringtoneTitle.setTextColor(ringtoneTitleColor)
        // Allow text scrolling (all other attributes are indicated in the "expired_timers_activity.xml" file)
        mBinding!!.ringtoneTitle.isSelected = true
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
     * Create and add a new view that corresponds with the given {@code timer}.
     */
    private fun addTimer(timer: Timer) {
        val timerId = timer.getId()
        val isCompact = SettingsDAO.isCompactTimersDisplayed(getPrefs()) && !SettingsDAO.isSingleTimerModeEnabled(getPrefs())
        val useCompactLayout = isPortrait() && isCompact
        val fonts = getFontsConfig()
        val timerFont: Typeface = if (fonts.timerFont != null) fonts.timerFont else fonts.bold

        val timerView: BaseTimerItem
        val labelView: TextView
        val resetButton: View
        val stopButton: View

        if (useCompactLayout) {
            val compactBinding = TimerItemCompactBinding.inflate(
                layoutInflater, mBinding!!.expiredTimersList, false)

            val compactView = compactBinding.root
            compactView.setButtonPosition(mAreTimerButtonPositionsInverted, isRtl())

            timerView = compactView
            labelView = compactBinding.timerLabel
            resetButton = compactBinding.resetButton
            stopButton = compactBinding.stopButton
        } else {
            val normalBinding = TimerItemBinding.inflate(
                layoutInflater, mBinding!!.expiredTimersList, false)

            val normalView = normalBinding.root
            normalView.setButtonPosition(mAreTimerButtonPositionsInverted, isTablet(), !isPortrait(), false, isRtl())

            timerView = normalView
            labelView = normalBinding.timerLabel
            resetButton = normalBinding.resetButton
            stopButton = normalBinding.playPauseButton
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
        timerView.id = timerId

        mBinding!!.expiredTimersList.addView(timerView)

        // Hide the label hint for expired timers.
        labelView.visibility = VISIBLE

        // Add logic to hide the "Reset" buttons
        resetButton.visibility = INVISIBLE

        // Add logic to the "Stop" button
        stopButton.setOnClickListener { v -> finishActivity() }

        // If the first timer was just added, center it.
        centerFirstTimer()

        setTimerBackground()
    }

    private fun centerFirstTimer() {
        val lp = mBinding!!.expiredTimersList.layoutParams as FrameLayout.LayoutParams
        lp.gravity = Gravity.CENTER
        mBinding!!.expiredTimersList.requestLayout()
    }

    private fun setTimerBackground() {
        val child = mBinding!!.expiredTimersList.getChildAt(0)

        child.background = ThemeUtils.cardBackground(this, getDisplayMetrics(), mCardStyleConfig.isBackgroundDisplayed,
            mCardStyleConfig.isBorderDisplayed, mCardStyleConfig.isAmoledDarkMode)

        val isTabletOrPortrait = isTablet() || isPortrait()

        if (isTabletOrPortrait && child.layoutParams is ViewGroup.MarginLayoutParams) {
            val layoutParams = child.layoutParams as ViewGroup.MarginLayoutParams
            layoutParams.leftMargin = mMargin10
            layoutParams.rightMargin = mMargin10

            child.layoutParams = layoutParams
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

    private fun finishActivity() {
        ThemeUtils.finishActivityWithTransition(this, mIsFadeTransition)
    }
}
