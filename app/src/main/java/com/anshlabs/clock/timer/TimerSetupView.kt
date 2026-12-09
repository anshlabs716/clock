/*
 * Copyright (C) 2008 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.timer

import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.text.BidiFormatter
import android.text.SpannableString
import android.text.TextUtils
import android.text.format.DateUtils
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.util.AttributeSet
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout

import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.HapticFeedbackConstantsCompat

import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.TimerSetupViewBinding
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.uicomponents.FabContainer
import com.anshlabs.clock.uicomponents.FabContainer.Companion.FAB_REQUEST_FOCUS
import com.anshlabs.clock.uicomponents.FabContainer.Companion.FAB_SHRINK_AND_EXPAND
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.utils.AnimatorUtils
import com.anshlabs.clock.utils.FormattedTextUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors

import java.io.Serializable
import java.util.Arrays
import java.util.Locale

class TimerSetupView(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs), View.OnClickListener,
    View.OnLongClickListener {

    private val mBinding: TimerSetupViewBinding

    private val mDisplayMetrics: DisplayMetrics
    private val mGeneralTypeface: Typeface
    private val mIsCardBackgroundDisplayed: Boolean
    private val mIsCardBorderDisplayed: Boolean
    private val mIsVibrationsEnabled: Boolean
    private val mDarkMode: String
    private val mIsNight: Boolean

    private val mInput = intArrayOf(0, 0, 0, 0, 0, 0)
    private val mTimeTemplate: CharSequence
    private var mInputPointer = -1
    private lateinit var mDigitButton: Array<MaterialButton>
    private val mUiDataModel: UiDataModel

    /**
     * Updates to the fab are requested via this container.
     */
    private var mFabContainer: FabContainer? = null

    private val mUpdateFabRunnable: Runnable = object : Runnable {
        override fun run() {
            if (mFabContainer != null) {
                mFabContainer!!.updateFab(FAB_SHRINK_AND_EXPAND)
            }
        }
    }

    init {
        val prefs: SharedPreferences = getDefaultSharedPreferences(getContext())
        mDisplayMetrics = resources.displayMetrics
        mGeneralTypeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs)) ?: Typeface.DEFAULT
        mIsCardBackgroundDisplayed = SettingsDAO.isCardBackgroundDisplayed(prefs)
        mIsCardBorderDisplayed = SettingsDAO.isCardBorderDisplayed(prefs)
        mIsVibrationsEnabled = SettingsDAO.isVibrationsEnabled(prefs)
        mDarkMode = SettingsDAO.getDarkMode(prefs)
        mIsNight = ThemeUtils.isNight(resources)
        mUiDataModel = UiDataModel.getUiDataModel()

        val bf = BidiFormatter.getInstance(false)
        val hoursLabel = bf.unicodeWrap(context.getString(R.string.hours_label))
        val minutesLabel = bf.unicodeWrap(context.getString(R.string.minutes_label))
        val secondsLabel = bf.unicodeWrap(context.getString(R.string.seconds_label))

        // Create a formatted template for "00h 00m 00s".
        mTimeTemplate = TextUtils.expandTemplate("^1^4 ^2^5 ^3^6",
            bf.unicodeWrap("^1"),
            bf.unicodeWrap("^2"),
            bf.unicodeWrap("^3"),
            FormattedTextUtils.formatText(hoursLabel, RelativeSizeSpan(0.5f)),
            FormattedTextUtils.formatText(minutesLabel, RelativeSizeSpan(0.5f)),
            FormattedTextUtils.formatText(secondsLabel, RelativeSizeSpan(0.5f)))

        mBinding = TimerSetupViewBinding.inflate(LayoutInflater.from(context), this, true)
    }

    constructor(context: Context) : this(context, null)

    override fun onFinishInflate() {
        super.onFinishInflate()

        val locale = Utils.getLocaleFromContext(getContext())

        mDigitButton = arrayOf(
            mBinding.timerSetupDigitsLayout.timerSetupDigit0,
            mBinding.timerSetupDigitsLayout.timerSetupDigit1,
            mBinding.timerSetupDigitsLayout.timerSetupDigit2,
            mBinding.timerSetupDigitsLayout.timerSetupDigit3,
            mBinding.timerSetupDigitsLayout.timerSetupDigit4,
            mBinding.timerSetupDigitsLayout.timerSetupDigit5,
            mBinding.timerSetupDigitsLayout.timerSetupDigit6,
            mBinding.timerSetupDigitsLayout.timerSetupDigit7,
            mBinding.timerSetupDigitsLayout.timerSetupDigit8,
            mBinding.timerSetupDigitsLayout.timerSetupDigit9
        )

        for (i in mDigitButton.indices) {
            val digitButton = mDigitButton[i]

            digitButton.text = String.format(locale, "%d", i)

            digitButton.setTypeface(mGeneralTypeface)

            if (mIsCardBackgroundDisplayed) {
                digitButton.backgroundTintList = ColorStateList.valueOf(MaterialColors.getColor(
                    getContext(), com.google.android.material.R.attr.colorSurface, Color.BLACK))
            } else if (mIsNight && mDarkMode.equals(AMOLED_DARK_MODE)) {
                digitButton.backgroundTintList = ColorStateList.valueOf(Color.BLACK)
            } else {
                digitButton.backgroundTintList = ColorStateList.valueOf(MaterialColors.getColor(
                    getContext(), android.R.attr.colorBackground, Color.BLACK))
                digitButton.setStateListAnimator(null)
            }

            if (mIsCardBorderDisplayed) {
                digitButton.strokeWidth = dpToPx(2f, mDisplayMetrics).toInt()
                digitButton.setStrokeColor(ColorStateList.valueOf(MaterialColors.getColor(
                    getContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK)))
            }

            digitButton.setOnClickListener(this)
        }

        val doubleZeroButton = mBinding.timerSetupDigitsLayout.timerSetupDigit00
        doubleZeroButton.text = String.format(locale, "%02d", 0)
        doubleZeroButton.setTypeface(mGeneralTypeface)
        doubleZeroButton.setOnClickListener(this)

        if (mIsCardBackgroundDisplayed) {
            doubleZeroButton.backgroundTintList = ColorStateList.valueOf(MaterialColors.getColor(
                getContext(), com.google.android.material.R.attr.colorPrimaryContainer, Color.BLACK))
            mBinding.timerSetupDigitsLayout.timerSetupDelete.backgroundTintList = ColorStateList.valueOf(
                MaterialColors.getColor(getContext(), com.google.android.material.R.attr.colorPrimaryContainer, Color.BLACK))
        } else if (mIsNight && mDarkMode.equals(AMOLED_DARK_MODE)) {
            doubleZeroButton.backgroundTintList = ColorStateList.valueOf(Color.BLACK)
            mBinding.timerSetupDigitsLayout.timerSetupDelete.backgroundTintList = ColorStateList.valueOf(Color.BLACK)
        } else {
            doubleZeroButton.backgroundTintList = ColorStateList.valueOf(MaterialColors.getColor(
                getContext(), android.R.attr.colorBackground, Color.BLACK))
            doubleZeroButton.setStateListAnimator(null)
            mBinding.timerSetupDigitsLayout.timerSetupDelete.backgroundTintList = ColorStateList.valueOf(
                MaterialColors.getColor(getContext(), android.R.attr.colorBackground, Color.BLACK))
            mBinding.timerSetupDigitsLayout.timerSetupDelete.setStateListAnimator(null)
        }

        if (mIsCardBorderDisplayed) {
            doubleZeroButton.strokeWidth = dpToPx(2f, mDisplayMetrics).toInt()
            doubleZeroButton.setStrokeColor(ColorStateList.valueOf(MaterialColors.getColor(
                getContext(), com.google.android.material.R.attr.colorPrimaryInverse, Color.BLACK)))
            mBinding.timerSetupDigitsLayout.timerSetupDelete.strokeWidth = dpToPx(2f, mDisplayMetrics).toInt()
            mBinding.timerSetupDigitsLayout.timerSetupDelete.setStrokeColor(ColorStateList.valueOf(MaterialColors.getColor(
                getContext(), com.google.android.material.R.attr.colorPrimaryInverse, Color.BLACK)))
        }

        mBinding.timerSetupDigitsLayout.timerSetupDelete.setOnClickListener(this)
        mBinding.timerSetupDigitsLayout.timerSetupDelete.setOnLongClickListener(this)

        updateTime()
        updateDeleteAndDivider()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()

        removeCallbacks(mUpdateFabRunnable)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        var view: View? = null
        if (keyCode == KeyEvent.KEYCODE_DEL) {
            view = mBinding.timerSetupDigitsLayout.timerSetupDelete
        } else if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            view = mDigitButton[keyCode - KeyEvent.KEYCODE_0]
        }

        if (view != null) {
            val result = view.performClick()
            if (result && hasValidInput()) {
                mFabContainer!!.updateFab(FAB_REQUEST_FOCUS)
            }
            return result
        }

        return false
    }

    override fun onClick(view: View) {
        Utils.performHapticFeedback(view, mIsVibrationsEnabled, HapticFeedbackConstantsCompat.CLOCK_TICK)

        if (view == mBinding.timerSetupDigitsLayout.timerSetupDelete) {
            delete()
        } else if (view.getId() == R.id.timer_setup_digit_00) {
            append(0)
            append(0)
        } else {
            append(getDigitForId(view.getId()))
        }
    }

    override fun onLongClick(view: View): Boolean {
        if (view == mBinding.timerSetupDigitsLayout.timerSetupDelete) {
            Utils.performHapticFeedback(view, mIsVibrationsEnabled, HapticFeedbackConstantsCompat.CLOCK_TICK)

            view.isPressed = false
            view.jumpDrawablesToCurrentState()
            reset()
            updateFab()
            return true
        }
        return false
    }

    fun setFabContainer(fabContainer: FabContainer) {
        mFabContainer = fabContainer
    }

    private fun getDigitForId(id: Int): Int {
        if (id == R.id.timer_setup_digit_0) {
            return 0
        } else if (id == R.id.timer_setup_digit_1) {
            return 1
        } else if (id == R.id.timer_setup_digit_2) {
            return 2
        } else if (id == R.id.timer_setup_digit_3) {
            return 3
        } else if (id == R.id.timer_setup_digit_4) {
            return 4
        } else if (id == R.id.timer_setup_digit_5) {
            return 5
        } else if (id == R.id.timer_setup_digit_6) {
            return 6
        } else if (id == R.id.timer_setup_digit_7) {
            return 7
        } else if (id == R.id.timer_setup_digit_8) {
            return 8
        } else if (id == R.id.timer_setup_digit_9) {
            return 9
        }
        throw IllegalArgumentException("Invalid id: " + id)
    }

    private fun updateTime() {
        val seconds = mInput[1] * 10 + mInput[0]
        val minutes = mInput[3] * 10 + mInput[2]
        val hours = mInput[5] * 10 + mInput[4]

        val text = SpannableString(TextUtils.expandTemplate(mTimeTemplate,
            mUiDataModel.getFormattedNumber(hours, 2),
            mUiDataModel.getFormattedNumber(minutes, 2),
            mUiDataModel.getFormattedNumber(seconds, 2)))

        val endIdx = text.length
        var startIdx = if (seconds > 0) 8 else endIdx
        startIdx = if (minutes > 0) 4 else startIdx
        startIdx = if (hours > 0) 0 else startIdx
        if (startIdx != endIdx) {
            val highlightColor = MaterialColors.getColor(getContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK)
            text.setSpan(ForegroundColorSpan(highlightColor), startIdx, endIdx, 0)
        }
        mBinding.timerSetupTimeLayout.timerSetupTime.text = text
        mBinding.timerSetupTimeLayout.timerSetupTime.contentDescription = resources.getString(
            R.string.timer_setup_description,
            resources.getQuantityString(R.plurals.hours, hours, hours),
            resources.getQuantityString(R.plurals.minutes, minutes, minutes),
            resources.getQuantityString(R.plurals.seconds, seconds, seconds))
    }

    private fun updateDeleteAndDivider() {
        mBinding.timerSetupDigitsLayout.timerSetupDelete.isEnabled = hasValidInput()
    }

    private fun updateFab() {
        removeCallbacks(mUpdateFabRunnable)

        postDelayed(mUpdateFabRunnable, AnimatorUtils.SHORT_ANIMATION_DURATION)
    }

    private fun append(digit: Int) {
        if (digit < 0 || digit > 9) {
            throw IllegalArgumentException("Invalid digit: " + digit)
        }

        // Pressing "0" as the first digit does nothing.
        if (mInputPointer == -1 && digit == 0) {
            return
        }

        // No space for more digits, so ignore input.
        if (mInputPointer == mInput.size - 1) {
            return
        }

        // Append the new digit.
        System.arraycopy(mInput, 0, mInput, 1, mInputPointer + 1)
        mInput[0] = digit
        mInputPointer++
        updateTime()

        // Update TalkBack to read the number being deleted.
        mBinding.timerSetupDigitsLayout.timerSetupDelete.contentDescription = getContext().getString(
            R.string.timer_descriptive_delete,
            mUiDataModel.getFormattedNumber(digit))

        // Update the fab, delete, and divider when we have valid input.
        if (mInputPointer == 0) {
            updateFab()
            updateDeleteAndDivider()
        }
    }

    private fun delete() {
        // Nothing exists to delete so return.
        if (mInputPointer < 0) {
            return
        }

        System.arraycopy(mInput, 1, mInput, 0, mInputPointer)
        mInput[mInputPointer] = 0
        mInputPointer--
        updateTime()

        // Update TalkBack to read the number being deleted or its original description.
        if (mInputPointer >= 0) {
            mBinding.timerSetupDigitsLayout.timerSetupDelete.contentDescription = getContext().getString(
                R.string.timer_descriptive_delete,
                mUiDataModel.getFormattedNumber(mInput[0]))
        } else {
            mBinding.timerSetupDigitsLayout.timerSetupDelete.contentDescription = getContext().getString(R.string.delete)
        }

        // Update the fab, delete, and divider when we no longer have valid input.
        if (mInputPointer == -1) {
            updateFab()
            updateDeleteAndDivider()
        }
    }

    fun reset() {
        if (mInputPointer != -1) {
            Arrays.fill(mInput, 0)
            mInputPointer = -1
            updateTime()
            updateDeleteAndDivider()
        }
    }

    fun hasValidInput(): Boolean {
        return mInputPointer != -1
    }

    fun getTimeInMillis(): Long {
        val seconds = mInput[1] * 10 + mInput[0]
        val minutes = mInput[3] * 10 + mInput[2]
        val hours = mInput[5] * 10 + mInput[4]
        return seconds * DateUtils.SECOND_IN_MILLIS + minutes * DateUtils.MINUTE_IN_MILLIS + hours * DateUtils.HOUR_IN_MILLIS
    }

    /**
     * @return an opaque representation of the state of timer setup
     */
    fun getState(): Serializable {
        return Arrays.copyOf(mInput, mInput.size)
    }

    /**
     * @param state an opaque state of this view previously produced by [getState]
     */
    fun setState(state: Serializable?) {
        val input = state as IntArray?
        if (input != null && mInput.size == input.size) {
            for (i in mInput.indices) {
                mInput[i] = input[i]
                if (mInput[i] != 0) {
                    mInputPointer = i
                }
            }
            updateTime()
            updateDeleteAndDivider()
        }
    }

    fun updateTimerSetupTimeFont(timerTimeFont: Typeface) {
        if (mBinding != null) {
            mBinding.timerSetupTimeLayout.timerSetupTime.setTypeface(timerTimeFont)
        }
    }
}
