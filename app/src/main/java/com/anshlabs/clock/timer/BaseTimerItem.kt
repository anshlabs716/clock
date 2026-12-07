// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.timer

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.text.TextUtils
import android.text.format.DateUtils
import android.util.AttributeSet
import android.view.View
import android.widget.TextView

import androidx.appcompat.content.res.AppCompatResources
import androidx.constraintlayout.widget.ConstraintLayout

import com.anshlabs.clock.R
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.AnimatorUtils
import com.anshlabs.clock.utils.FormattedTextUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.progressindicator.BaseProgressIndicator

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * This view is a visual representation of a [Timer].
 */
abstract class BaseTimerItem : ConstraintLayout {

    protected var mLocale: Locale = Locale.getDefault()

    /** Formats and displays the text in the timer. */
    protected lateinit var mTimerTextController: TimerTextController

    /** Drawable used to style the timer state indicator as a circle with dynamic fill. */
    protected lateinit var mGradientDrawable: GradientDrawable

    protected var mIconPlay: Drawable? = null
    protected var mIconPause: Drawable? = null
    protected var mIconStop: Drawable? = null
    protected var mIconDelete: Drawable? = null

    protected var mColorPaused: Int = 0
    protected var mColorRunning: Int = 0
    protected var mColorExpired: Int = 0
    protected var mColorMissed: Int = 0

    protected var mIsLandscapePhone: Boolean = false
    protected var mIsDeleteButtonDisplayed: Boolean = false
    protected var mIsTimerEndTimeDisplayed: Boolean = false
    protected var mIsIndicatorStateDisplayed: Boolean = false
    protected var mIsAddTimeZero: Boolean = false
    protected var mIsRemoveTimeZero: Boolean = false

    protected var mLastLabel: String? = ""
    protected var mLastButtonAddTimeRaw: String? = ""
    protected var mLastButtonRemoveTimeRaw: String? = ""

    protected var mCachedAddButtonText: String? = null
    protected var mCachedAddButtonContentDesc: String? = null
    protected var mCachedRemoveButtonText: String? = null
    protected var mCachedRemoveButtonContentDesc: String? = null

    /** The last state of the timer that was rendered; used to avoid expensive operations. */
    protected var mLastState: Timer.State? = null

    protected var mLastDeleteAfterUse: Boolean = false
    protected var mIsSingleTimer: Boolean = false

    protected var mTimerEndTimeFormatPattern: CharSequence? = null

    protected var mTimeFormat: SimpleDateFormat? = null
    protected var mDayFormat: SimpleDateFormat? = null

    constructor(context: Context) : super(context)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr)

    protected abstract fun getTimeText(): TextView
    protected abstract fun getLabelText(): TextView
    protected abstract fun getEndTimeText(): TextView
    protected abstract fun getAddTimeButton(): MaterialButton
    protected abstract fun getRemoveTimeButton(): MaterialButton
    protected abstract fun getIndicatorState(): View
    protected abstract fun getProgressIndicator(): BaseProgressIndicator<*>?
    protected abstract fun getResetButton(): View
    protected abstract fun getDeleteButton(): View
    protected abstract fun getPlayPauseButton(): MaterialButton

    protected abstract fun getRemoveTimeHiddenVisibility(): Int
    protected open fun onTimerButtonsUpdated(state: Timer.State) {}
    protected open fun onTimerTopUpdated() {}

    protected fun onFinishInflateShared() {
        mTimerTextController = TimerTextController(getTimeText())

        val drawable = ThemeUtils.circleDrawable()
        getIndicatorState().background = drawable
        mGradientDrawable = getIndicatorState().background as GradientDrawable

        mIconPlay = AppCompatResources.getDrawable(context, R.drawable.ic_fab_play)
        mIconPause = AppCompatResources.getDrawable(context, R.drawable.ic_fab_pause)
        mIconStop = AppCompatResources.getDrawable(context, R.drawable.ic_fab_stop)
        mIconDelete = AppCompatResources.getDrawable(context, R.drawable.ic_delete)

        val colorAccent = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.BLACK)
        val textColorPrimary = getTimeText().currentTextColor
        val timeTextColor = ColorStateList(
            arrayOf(
                intArrayOf(-android.R.attr.state_activated, -android.R.attr.state_pressed),
                intArrayOf()
            ),
            intArrayOf(textColorPrimary, colorAccent)
        )
        getTimeText().setTextColor(timeTextColor)
    }

    fun checkIsLandscapePhone(isLandscapePhone: Boolean) {
        mIsLandscapePhone = isLandscapePhone
    }

    fun checkIsSingleTimer(isSingleTimer: Boolean) {
        mIsSingleTimer = isSingleTimer
    }

    fun setGeneralFonts(regular: Typeface, bold: Typeface) {
        getLabelText().typeface = bold
        if (!mIsLandscapePhone) {
            getAddTimeButton().typeface = bold
            getRemoveTimeButton().typeface = bold
        }
        getEndTimeText().setTypeface(regular, Typeface.ITALIC)
    }

    fun setTimerTimeFont(timerTime: Typeface) {
        getTimeText().typeface = timerTime
    }

    fun setLocale(locale: Locale) {
        mLocale = locale
    }

    fun setTimerEndTimeFormatPattern(formatPattern: CharSequence?) {
        if (!TextUtils.equals(mTimerEndTimeFormatPattern, formatPattern)) {
            mTimerEndTimeFormatPattern = formatPattern
            refreshFormatters()
        }
    }

    fun displayDeleteButton(isDeleteButtonDisplayed: Boolean) {
        mIsDeleteButtonDisplayed = isDeleteButtonDisplayed
    }

    fun displayTimerEndTime(isTimerEndTimeDisplayed: Boolean) {
        mIsTimerEndTimeDisplayed = isTimerEndTimeDisplayed
    }

    fun setIndicatorStateDisplay(isIndicatorStateDisplayed: Boolean) {
        mIsIndicatorStateDisplayed = isIndicatorStateDisplayed
    }

    fun setIndicatorColors(colorPaused: Int, colorRunning: Int, colorExpired: Int, colorMissed: Int) {
        mColorPaused = colorPaused
        mColorRunning = colorRunning
        mColorExpired = colorExpired
        mColorMissed = colorMissed
    }

    /**
     * Dynamically updates the [Timer] display based on its current state.
     */
    fun updateTimeDisplay(timer: Timer, animateProgress: Boolean) {
        val blinkOff = SystemClock.elapsedRealtime() % 1000 < 500

        mTimerTextController.setTimeString(timer.getRemainingTime())

        val progressIndicator = getProgressIndicator()
        if (progressIndicator != null) {
            val isBlinking = timer.isExpired() || timer.isMissed()
            val targetAlpha = if (isBlinking) {
                if (blinkOff) 0f else 1f
            } else {
                1f
            }

            // Apply circle blinking
            if (progressIndicator.alpha != targetAlpha) {
                progressIndicator.animate()
                    .alpha(targetAlpha)
                    .setDuration(AnimatorUtils.MEDIUM_ANIMATION_DURATION)
                    .start()
            }

            // Update circle only if visible
            if (!isBlinking || !blinkOff) {
                val totalLength = timer.getTotalLength()

                if (totalLength > 0) {
                    var progress = ((timer.getRemainingTime() * 1000) / totalLength).toInt()

                    progress = Math.max(0, Math.min(1000, progress))

                    if (progressIndicator.progress != progress) {
                        if (SdkUtils.isAtLeastAndroid7()) {
                            progressIndicator.setProgress(progress, animateProgress)
                        } else {
                            progressIndicator.setProgressCompat(progress, animateProgress)
                        }
                    }
                } else {
                    if (progressIndicator.progress != 0) {
                        if (SdkUtils.isAtLeastAndroid7()) {
                            progressIndicator.setProgress(0, animateProgress)
                        } else {
                            progressIndicator.setProgressCompat(0, animateProgress)
                        }
                    }
                }
            }
        }

        val textTargetAlpha = if (!timer.isPaused() || !blinkOff || getTimeText().isPressed) 1f else 0f
        if (getTimeText().alpha != textTargetAlpha) {
            getTimeText().animate()
                .alpha(textTargetAlpha)
                .setDuration(AnimatorUtils.SHORT_ANIMATION_DURATION)
                .start()
        }
    }

    /**
     * Initializes the [Timer] static visual elements when binding to a ViewHolder.
     */
    fun bindTimer(timer: Timer, animate: Boolean) {
        // Initialize the label
        val label = timer.getLabel()

        if (!TextUtils.isEmpty(label)) {
            if (!TextUtils.equals(label, mLastLabel)) {
                getLabelText().text = label
            }
            getLabelText().alpha = 1f
            getLabelText().visibility = View.VISIBLE
        } else {
            getLabelText().visibility = View.GONE
        }

        mLastLabel = label

        updateDeleteButtonDisplay()

        // Initialize the circle
        val progressIndicator = getProgressIndicator()
        if (progressIndicator != null) {
            progressIndicator.animate().cancel()
            progressIndicator.alpha = 1f
        }

        // Initialize the alpha value of the time text color
        getTimeText().animate().cancel()
        getTimeText().alpha = 1f

        // Initialize "Add time" button configuration
        val buttonAddTime = timer.getButtonAddTime()
        if (!buttonAddTime.equals(mLastButtonAddTimeRaw)) {
            mLastButtonAddTimeRaw = buttonAddTime
            val config = UiConfig.formatButtonTime(
                context,
                mLocale,
                buttonAddTime.toLong(),
                false,
                R.string.timer_add_custom_time_description,
                R.string.timer_add_custom_time_with_seconds_description
            )

            mIsAddTimeZero = config.isZero
            mCachedAddButtonText = config.text
            mCachedAddButtonContentDesc = config.contentDescription
        }

        // Initialize "Remove time" button configuration
        val buttonRemoveTime = timer.getButtonRemoveTime()
        if (!buttonRemoveTime.equals(mLastButtonRemoveTimeRaw)) {
            mLastButtonRemoveTimeRaw = buttonRemoveTime
            val config = UiConfig.formatButtonTime(
                context,
                mLocale,
                buttonRemoveTime.toLong(),
                true,
                R.string.timer_remove_custom_time_description,
                R.string.timer_remove_custom_time_with_seconds_description
            )

            mIsRemoveTimeZero = config.isZero
            mCachedRemoveButtonText = config.text
            mCachedRemoveButtonContentDesc = config.contentDescription
        }

        val deleteAfterUse = timer.getDeleteAfterUse()

        // Initialize some potentially expensive areas of the user interface only on state changes.
        if (timer.getState() != mLastState || deleteAfterUse != mLastDeleteAfterUse) {
            getResetButton().visibility = View.VISIBLE

            mLastState = timer.getState()
            mLastDeleteAfterUse = deleteAfterUse

            when (mLastState) {
                Timer.State.RESET -> {
                    getResetButton().visibility = View.INVISIBLE
                    getPlayPauseButton().setIcon(mIconPlay)
                }

                Timer.State.PAUSED -> {
                    getResetButton().visibility = View.VISIBLE
                    getPlayPauseButton().setIcon(mIconPlay)
                }

                Timer.State.RUNNING -> {
                    getResetButton().visibility = View.VISIBLE
                    getPlayPauseButton().setIcon(mIconPause)
                }

                Timer.State.EXPIRED, Timer.State.MISSED -> {
                    getResetButton().visibility = View.INVISIBLE
                    getPlayPauseButton().setIcon(if (deleteAfterUse) mIconDelete else mIconStop)
                }

                else -> {}
            }
        }

        onTimerButtonsUpdated(timer.getState())

        updateAddTimeButtonDisplay(timer.getState())

        updateRemoveTimeButtonDisplay(timer.getState())

        updateIndicator(timer.getState(), label)

        updateEndTimeDisplay(timer)

        updateTimeDisplay(timer, animate)

        onTimerTopUpdated()
    }

    protected fun updateAddTimeButtonDisplay(state: Timer.State) {
        if (state == Timer.State.RESET || mIsAddTimeZero) {
            getAddTimeButton().visibility = View.GONE
            return
        }

        if (!mIsLandscapePhone) {
            getAddTimeButton().text = mCachedAddButtonText
        }

        getAddTimeButton().contentDescription = mCachedAddButtonContentDesc
        getAddTimeButton().visibility = View.VISIBLE
    }

    protected fun updateRemoveTimeButtonDisplay(state: Timer.State) {
        if (state == Timer.State.RESET || state == Timer.State.EXPIRED || state == Timer.State.MISSED || mIsRemoveTimeZero) {
            getRemoveTimeButton().visibility = if (mIsSingleTimer) View.GONE else getRemoveTimeHiddenVisibility()
            return
        }

        if (!mIsLandscapePhone) {
            getRemoveTimeButton().text = mCachedRemoveButtonText
        }

        getRemoveTimeButton().contentDescription = mCachedRemoveButtonContentDesc
        getRemoveTimeButton().visibility = View.VISIBLE
    }

    private fun updateIndicator(state: Timer.State, label: String?) {
        if (!mIsIndicatorStateDisplayed) {
            getIndicatorState().visibility = View.GONE
            return
        }

        if (state == Timer.State.RESET) {
            getIndicatorState().visibility = if (TextUtils.isEmpty(label)) View.INVISIBLE else View.GONE
            return
        }

        val color = when (state) {
            Timer.State.PAUSED -> mColorPaused
            Timer.State.RUNNING -> mColorRunning
            Timer.State.EXPIRED -> mColorExpired
            Timer.State.MISSED -> mColorMissed
            else -> Color.TRANSPARENT
        }

        mGradientDrawable.setColor(color)
        getIndicatorState().visibility = View.VISIBLE
    }

    private fun updateDeleteButtonDisplay() {
        if (!mIsDeleteButtonDisplayed) {
            getDeleteButton().visibility = View.GONE
            return
        }

        getDeleteButton().visibility = View.VISIBLE
    }

    private fun updateEndTimeDisplay(timer: Timer) {
        if (!mIsTimerEndTimeDisplayed) {
            getEndTimeText().visibility = View.GONE
            return
        }

        if (timer.getState() == Timer.State.RUNNING) {
            val endTimeMillis = timer.getWallClockExpirationTime()

            val formattedTime: CharSequence

            if (mTimeFormat == null || mDayFormat == null) {
                refreshFormatters()
            }

            val endDate = Date(endTimeMillis)
            val timeString = mTimeFormat!!.format(endDate)

            formattedTime = if (!DateUtils.isToday(endTimeMillis)) {
                val dayString = mDayFormat!!.format(endDate)
                val capitalizedDay = FormattedTextUtils.capitalizeFirstLetter(dayString, mLocale)

                TextUtils.concat(capitalizedDay, ", ", timeString)
            } else {
                timeString
            }

            val expandedText = TextUtils.expandTemplate(context.getText(R.string.timer_end_time_label), formattedTime)

            // Add a "No-Break Space" before and after the text to center it properly and prevent it
            // from being cut off at the end due to the italic formatting.
            val finalText = TextUtils.concat(" ", expandedText, " ")

            getEndTimeText().text = finalText
            getEndTimeText().visibility = View.VISIBLE
        } else {
            getEndTimeText().visibility = View.INVISIBLE
        }
    }

    private fun refreshFormatters() {
        if (mTimerEndTimeFormatPattern != null) {
            mTimeFormat = SimpleDateFormat(mTimerEndTimeFormatPattern!!.toString(), mLocale)
        }

        val dayPattern = context.getString(R.string.abbrev_wday_only)
        mDayFormat = SimpleDateFormat(dayPattern, mLocale)
    }
}
