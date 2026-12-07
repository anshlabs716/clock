/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.SystemClock

import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.R
import com.anshlabs.clock.data.Weekdays
import com.anshlabs.clock.databinding.AlarmItemBinding
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.FormattedTextUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

import android.view.View.GONE
import android.view.View.VISIBLE

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.TimeZone

/**
 * ViewHolder for alarm items.
 */
class AlarmItemViewHolder(val mBinding: AlarmItemBinding, alarmAdapter: AlarmAdapter) :
    RecyclerView.ViewHolder(mBinding.root) {

    private val mLocalCalendar = Calendar.getInstance()
    private val mContext: Context = mBinding.root.context
    private val mAdapter: AlarmAdapter = alarmAdapter
    private var mItemHolder: AlarmItemHolder? = null

    @JvmField
    var mItemPosition = 0
    @JvmField
    var mTotalCount = 0

    init {
        val screen = mAdapter.getScreen()
        val haptics = mAdapter.getHaptics()

        itemView.setOnClickListener {
            val currentTime = SystemClock.elapsedRealtime()

            if (currentTime - mLastClickTime >= Utils.MIN_CLICK_INTERVAL) {
                mLastClickTime = currentTime
                mItemHolder!!.getAlarmTimeClickHandler().displayBottomSheetDialog(mItemHolder!!.item, false)
            }
        }

        // Clock handler
        mBinding.digitalClock.setOnClickListener {
            val currentTime = SystemClock.elapsedRealtime()

            if (currentTime - mLastClickTime >= Utils.MIN_CLICK_INTERVAL) {
                mLastClickTime = currentTime
                mItemHolder!!.getAlarmTimeClickHandler().onClockClicked(mItemHolder!!.item)
            }
        }
        mBinding.digitalClock.setOnLongClickListener { v ->
            v.parent.requestDisallowInterceptTouchEvent(true)
            mItemHolder!!.getAlarmTimeClickHandler().onClockLongClicked(mItemHolder!!.item)
            true
        }

        // Globe icon handler
        mBinding.globeIcon.setOnClickListener {
            mItemHolder!!.getAlarmTimeClickHandler()
                .onGlobeClicked(mItemHolder!!.item, mBinding.globeIcon, screen.metrics)
        }

        // Preemptive dismiss button handler
        mBinding.preemptiveDismissButton.background = ThemeUtils.pillRippleDrawable(mContext, screen.metrics, Color.TRANSPARENT)
        mBinding.preemptiveDismissButton.setOnClickListener { v ->
            val alarmInstance = mItemHolder!!.getAlarmInstance()
            if (alarmInstance != null) {
                Utils.performHapticFeedback(v, haptics.isVibrationsEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
                mItemHolder!!.getAlarmTimeClickHandler().dismissAlarmInstance(mItemHolder!!, alarmInstance)
            }
        }
    }

    fun applySettings() {
        val currentFonts = mAdapter.getFonts()

        mBinding.upcomingDate.setTypeface(currentFonts.general)
        mBinding.preemptiveDismissButton.setTypeface(currentFonts.bold)
    }

    fun getItemHolder(): AlarmItemHolder? {
        return mItemHolder
    }

    fun bind(itemHolder: AlarmItemHolder) {
        this.mItemHolder = itemHolder
        val alarm = itemHolder.item
        val cachedNextInstance = AlarmVisualCache.getNextDismissedInstance(alarm.id)
        val alarmInstance = if (cachedNextInstance != null)
            cachedNextInstance
        else
            itemHolder.getAlarmInstance()

        bindExpressiveCardBackground()
        bindAlarmLabel(mContext, alarm)
        bindClock(alarm)
        bindLockAlarm(alarm)
        bindGlobeIcon(alarm)
        bindOnOffSwitch(alarm)
        bindRepeatText(alarm, alarmInstance)
        bindUpcomingDate(alarm, alarmInstance)
        bindPreemptiveDismissButton(alarm, alarmInstance)
        bindAlphaAnimation(alarm)

        itemView.contentDescription = mBinding.digitalClock.getText().toString() + " " + alarm.getLabelOrDefault(mContext)
    }

    private fun bindExpressiveCardBackground() {
        if (mAdapter == null) {
            return
        }

        val position = bindingAdapterPosition
        if (position == RecyclerView.NO_POSITION) {
            return
        }

        var bgState: Drawable.ConstantState?

        if (mAdapter.isUseExpressiveBackground()) {
            // Phone in portrait mode
            val totalCount = mAdapter.getItemCount()
            this.mItemPosition = position
            this.mTotalCount = totalCount

            bgState = if (totalCount <= 1) {
                mAdapter.getBgSingle()
            } else if (position == 0) {
                mAdapter.getBgTop()
            } else if (position == totalCount - 1) {
                mAdapter.getBgBottom()
            } else {
                mAdapter.getBgMiddle()
            }
        } else {
            // Tablet / Landscape
            bgState = mAdapter.getBgStandard()
        }

        if (bgState != null) {
            itemView.background = bgState.newDrawable()
        }
    }

    private fun bindAlarmLabel(context: Context, alarm: Alarm) {
        if (alarm.label == null || alarm.label!!.isEmpty()) {
            mBinding.alarmLabel.visibility = GONE
            return
        }

        val typeface = if (alarm.enabled) mAdapter.getFonts().bold else mAdapter.getFonts().general

        mBinding.alarmLabel.setTypeface(typeface)
        mBinding.alarmLabel.text = alarm.label
        mBinding.alarmLabel.visibility = VISIBLE
        mBinding.alarmLabel.contentDescription = context.getString(R.string.label_description) + " " + alarm.label
    }

    private fun bindOnOffSwitch(alarm: Alarm) {
        if (RingtoneUtils.RINGTONE_SILENT == alarm.alert) {
            mBinding.onOffButton.setThumbIconResource(R.drawable.ic_ringtone_silent_filled)
        } else {
            mBinding.onOffButton.setThumbIconResource(R.drawable.alarm_switch_thumb_icon)
        }

        mBinding.onOffButton.setOnCheckedChangeListener(null)
        mBinding.onOffButton.isChecked = alarm.enabled
        mBinding.onOffButton.setOnCheckedChangeListener { compoundButton, checked ->
            mItemHolder!!.getAlarmTimeClickHandler().setAlarmEnabled(mItemHolder!!.item, checked)
            if (checked) {
                Utils.performHapticFeedback(
                    compoundButton, mAdapter.getHaptics().isVibrationsEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                compoundButton.postDelayed({
                    Utils.performHapticFeedback(
                        compoundButton, mAdapter.getHaptics().isVibrationsEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
                }, 50)
            } else {
                Utils.performHapticFeedback(
                    compoundButton, mAdapter.getHaptics().isVibrationsEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            }
        }
    }

    private fun bindClock(alarm: Alarm) {
        val is24HourMode = mAdapter.is24HourFormat()
        val format12 = mAdapter.getFormat12()
        val format24 = mAdapter.getFormat24()
        val fonts = mAdapter.getFonts()
        val alarmFont = if (fonts.alarmClockFont != null) fonts.alarmClockFont else fonts.bold

        mBinding.digitalClock.configure(is24HourMode, format12, format24)

        mBinding.digitalClock.setTypeface(alarmFont)

        mBinding.digitalClock.setTime(alarm.hour, alarm.minutes)
    }

    private fun bindLockAlarm(alarm: Alarm) {
        mBinding.lockIcon.visibility = if (alarm.lock) VISIBLE else GONE
    }

    private fun bindGlobeIcon(alarm: Alarm) {
        val alarmTimeZone = alarm.getTimeZone()
        val defaultTimeZone = TimeZone.getDefault()

        val now = System.currentTimeMillis()
        val alarmOffset = alarmTimeZone.getOffset(now)
        val defaultOffset = defaultTimeZone.getOffset(now)

        mBinding.globeIcon.visibility = if (alarmOffset != defaultOffset) VISIBLE else GONE
    }

    private fun bindRepeatText(alarm: Alarm, alarmInstance: AlarmInstance?) {
        // Check if the alarm was recently dismissed to bypass the database synchronization delay.
        val isRecentlyDismissed = AlarmVisualCache.isDismissed(alarm.id)
        val recentlySnoozedInstance = AlarmVisualCache.getSnoozedAlarm(alarm.id)

        // Optimistic Snooze (Bypass database delay)
        if (recentlySnoozedInstance != null && !isRecentlyDismissed) {
            mBinding.daysOfWeek.setTypeface(mAdapter.getFonts().bold)
            mBinding.daysOfWeek.text = mContext.getString(R.string.alarm_alert_snooze_until,
                AlarmUtils.getFormattedTime(mContext, recentlySnoozedInstance.getAlarmTime()))

            // Optimistic Dismiss
        } else if (isRecentlyDismissed) {
            if (alarmInstance != null && alarm.daysOfWeek!!.isRepeating()) {
                setRepeatingDaysDescription(alarm, alarmInstance)
            } else if (alarm.isSpecifiedDate()) {
                setSpecifiedDateDescription(alarm)
            } else {
                mLocalCalendar.timeZone = alarm.getTimeZone()
                mLocalCalendar.timeInMillis = System.currentTimeMillis()
                if (alarm.isTomorrow(mLocalCalendar)) {
                    setDaysOfWeekText(mContext.getString(R.string.alarm_tomorrow))
                } else {
                    setDaysOfWeekText(mContext.getString(R.string.alarm_today))
                }
            }

            // Standard fallbacks
        } else if (alarmInstance != null &&
            mAdapter.getStateProvider().canPreemptivelyDismiss(alarm) &&
            alarm.instanceState == AlarmInstance.SNOOZE_STATE
        ) {
            mBinding.daysOfWeek.setTypeface(mAdapter.getFonts().bold)
            mBinding.daysOfWeek.text = mContext.getString(R.string.alarm_alert_snooze_until,
                AlarmUtils.getFormattedTime(mContext, alarmInstance.getAlarmTime()))
        } else if (alarmInstance != null && alarm.daysOfWeek!!.isRepeating()) {
            setRepeatingDaysDescription(alarm, alarmInstance)
        } else if (alarm.isSpecifiedDate()) {
            setSpecifiedDateDescription(alarm)
        } else {
            setNonRepeatingDefaultDescription(alarm)
        }
    }

    private fun bindUpcomingDate(alarm: Alarm, alarmInstance: AlarmInstance?) {
        if (alarmInstance == null || !alarm.enabled || !alarm.daysOfWeek!!.isRepeating()) {
            mBinding.upcomingDate.visibility = GONE
            mBinding.digitalClock.applyUserPreferredTextSizeSp(48f)
            return
        }

        val nextAlarmTime = alarm.getNextAlarmTimeCalendar(alarmInstance)

        mLocalCalendar.timeZone = alarm.getTimeZone()
        mLocalCalendar.timeInMillis = System.currentTimeMillis()

        val today = mLocalCalendar.clone() as Calendar
        today.set(Calendar.HOUR_OF_DAY, 0)
        today.set(Calendar.MINUTE, 0)
        today.set(Calendar.SECOND, 0)
        today.set(Calendar.MILLISECOND, 0)

        val targetDay = nextAlarmTime.clone() as Calendar
        targetDay.set(Calendar.HOUR_OF_DAY, 0)
        targetDay.set(Calendar.MINUTE, 0)
        targetDay.set(Calendar.SECOND, 0)
        targetDay.set(Calendar.MILLISECOND, 0)

        val diffInMillis = targetDay.timeInMillis - today.timeInMillis
        val diffInDays = Math.round(diffInMillis.toDouble() / (24 * 60 * 60 * 1000))

        if (diffInDays < 6) {
            mBinding.upcomingDate.visibility = GONE
            mBinding.digitalClock.applyUserPreferredTextSizeSp(48f)
            return
        }

        val isDifferentYear = mLocalCalendar.get(Calendar.YEAR) != nextAlarmTime.get(Calendar.YEAR)
        val simpleDateFormat = mAdapter.getDateFormat(alarm.getTimeZone(), isDifferentYear)
        val formattedDate = simpleDateFormat.format(nextAlarmTime.time)

        mBinding.upcomingDate.text = FormattedTextUtils.capitalizeFirstLetter(formattedDate, mAdapter.getDateFormat().locale)
        mBinding.upcomingDate.visibility = VISIBLE

        val hasLabel = alarm.label != null && !alarm.label!!.isEmpty()
        mBinding.digitalClock.applyUserPreferredTextSizeSp(if (hasLabel) 32f else 48f)
    }

    private fun bindPreemptiveDismissButton(alarm: Alarm, alarmInstance: AlarmInstance?) {
        if (AlarmVisualCache.isDismissed(alarm.id) && !mAdapter.getStateProvider().isDismissButtonDisplayed()) {
            mBinding.preemptiveDismissButton.visibility = GONE
            return
        }

        val canBind = mAdapter.getStateProvider().canPreemptivelyDismiss(alarm) && alarmInstance != null

        if (!canBind) {
            mBinding.preemptiveDismissButton.visibility = GONE
            return
        }

        val dismissText = if (alarm.isDeleteAfterUse())
            mContext.getString(R.string.alarm_alert_dismiss_and_delete_text_button)
        else
            mContext.getString(R.string.alarm_alert_dismiss_text)

        mBinding.preemptiveDismissButton.text = dismissText
        mBinding.preemptiveDismissButton.visibility = VISIBLE
    }

    private fun bindAlphaAnimation(alarm: Alarm) {
        val targetAlpha = if (alarm.enabled) CLOCK_ENABLED_ALPHA else CLOCK_DISABLED_ALPHA

        mBinding.alarmLabel.animate().cancel()
        mBinding.digitalClock.animate().cancel()
        mBinding.daysOfWeek.animate().cancel()

        if (mBinding.digitalClock.alpha == targetAlpha) {
            return
        }

        if (!itemView.isAttachedToWindow) {
            mBinding.alarmLabel.alpha = targetAlpha
            mBinding.digitalClock.alpha = targetAlpha
            mBinding.daysOfWeek.alpha = targetAlpha
            return
        }

        mBinding.alarmLabel.animate().alpha(targetAlpha).setDuration(ALPHA_ANIMATION_DURATION.toLong()).start()
        mBinding.digitalClock.animate().alpha(targetAlpha).setDuration(ALPHA_ANIMATION_DURATION.toLong()).start()
        mBinding.daysOfWeek.animate().alpha(targetAlpha).setDuration(ALPHA_ANIMATION_DURATION.toLong()).start()
    }

    // ********************
    // ** HELPER METHODS **
    // ********************

    fun updateBackground() {
        bindExpressiveCardBackground()
    }

    private fun setRepeatingDaysDescription(alarm: Alarm, alarmInstance: AlarmInstance) {
        val weekdayOrder = mAdapter.getWeekdayOrder()
        var contentDesc = alarm.daysOfWeek!!.toAccessibilityString(mContext, weekdayOrder)
        var styledDaysText: CharSequence

        if (isPauseEffectivelyActive(alarm, alarmInstance)) {
            val dateRangeStr = AlarmUtils.formatPauseDateRange(mContext, alarm.pauseStartDate, alarm.pauseEndDate)
            val pauseText = mContext.getString(R.string.pause_alarm_range, dateRangeStr)

            styledDaysText = pauseText
            contentDesc = pauseText
        } else if (alarm.enabled) {
            val nextAlarmDay = alarm.getNextAlarmDayOfWeek(alarmInstance)

            if (alarm.daysOfWeek!!.isAllDaysSelected()) {
                styledDaysText = if (mAdapter.getStateProvider().isRepeatDayStyleEnabled(alarm.id)) {
                    alarm.daysOfWeek!!.toStyledString(mContext, weekdayOrder, false, nextAlarmDay)
                } else {
                    alarm.daysOfWeek!!.toString(mContext, weekdayOrder)
                }
            } else {
                styledDaysText = alarm.daysOfWeek!!.toStyledString(mContext, weekdayOrder, false, nextAlarmDay)
            }
        } else {
            styledDaysText = alarm.daysOfWeek!!.toString(mContext, weekdayOrder)
        }

        setDaysOfWeekText(styledDaysText)
        mBinding.daysOfWeek.contentDescription = contentDesc
    }

    private fun isPauseEffectivelyActive(alarm: Alarm, nextInstance: AlarmInstance?): Boolean {
        if (!alarm.enabled || !alarm.isPauseSet() || nextInstance == null) {
            return false
        }

        // Check if the pause is not already in the past
        if (AlarmUtils.isPauseExpired(alarm.pauseEndDate)) {
            return false
        }

        // Check if the instance date is scheduled after the end of the pause
        return nextInstance.getAlarmTime().timeInMillis > alarm.pauseEndDate
    }

    private fun setNonRepeatingDefaultDescription(alarm: Alarm) {
        mLocalCalendar.timeZone = alarm.getTimeZone()
        mLocalCalendar.timeInMillis = System.currentTimeMillis()

        if (alarm.isTomorrow(mLocalCalendar)) {
            setDaysOfWeekText(mContext.getString(R.string.alarm_tomorrow))
        } else {
            setDaysOfWeekText(mContext.getString(R.string.alarm_today))
        }
    }

    private fun setSpecifiedDateDescription(alarm: Alarm) {
        mLocalCalendar.timeZone = alarm.getTimeZone()
        mLocalCalendar.timeInMillis = System.currentTimeMillis()

        if (alarm.isSpecifiedDateTomorrow()) {
            setDaysOfWeekText(mContext.getString(R.string.alarm_tomorrow))
        } else if (alarm.isDateInThePast()) {
            setDaysOfWeekText(getTodayOrTomorrowBasedOnTime(alarm, mLocalCalendar))
        } else {
            setDaysOfWeekText(mContext.getString(R.string.alarm_scheduled_for, AlarmUtils.formatAlarmDate(mContext, alarm)))
        }
    }

    private fun setDaysOfWeekText(text: CharSequence) {
        mBinding.daysOfWeek.setTypeface(mAdapter.getFonts().general)
        mBinding.daysOfWeek.text = text
    }

    private fun getTodayOrTomorrowBasedOnTime(alarm: Alarm, now: Calendar): String {
        // Used when the date has passed, the new alarm will be scheduled either the same day
        // or the next day depending on the time.
        // The text is therefore updated accordingly.
        return mContext.getString(if (alarm.isTimeBeforeOrEqual(now)) R.string.alarm_tomorrow else R.string.alarm_today)
    }

    companion object {
        const val CLOCK_ENABLED_ALPHA = 1f
        const val CLOCK_DISABLED_ALPHA = 0.6f
        const val ALPHA_ANIMATION_DURATION = 300
        private var mLastClickTime: Long = 0

        @JvmStatic
        fun getLastClickTime(): Long {
            return mLastClickTime
        }
    }
}
