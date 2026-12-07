/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms.alarmselection

import android.content.Context
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.ViewGroup

import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.R
import com.anshlabs.clock.data.Weekdays
import com.anshlabs.clock.databinding.AlarmRowBinding
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.ClockUtils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.TimeZone

class AlarmSelectionAdapter(alarms: List<AlarmSelection>, fonts: UiConfig.Fonts,
                            dateFormatConfig: UiConfig.DateFormat, weekdayOrder: Weekdays.Order,
                            is24HourMode: Boolean, listener: OnAlarmClickListener) :
    RecyclerView.Adapter<AlarmSelectionAdapter.ViewHolder>() {

    private val mAlarms: List<AlarmSelection> = alarms
    private val mListener: OnAlarmClickListener = listener
    private val mFonts: UiConfig.Fonts = fonts
    private val mWeekdayOrder: Weekdays.Order = weekdayOrder
    private val mDateFormat: SimpleDateFormat =
        SimpleDateFormat(dateFormatConfig.patternWithYear, dateFormatConfig.locale)
    private val mIs24HourMode: Boolean = is24HourMode
    private val mFormat12: CharSequence
    private val mFormat24: CharSequence

    init {
        val alarmFont = if (fonts.alarmClockFont != null) fonts.alarmClockFont else fonts.bold
        mFormat12 = ClockUtils.get12ModeFormat(false, 0.5f, alarmFont, "sans-serif", Typeface.BOLD, false)
        mFormat24 = ClockUtils.get24ModeFormat(false, false)
    }

    fun getFonts(): UiConfig.Fonts {
        return mFonts
    }

    fun getWeekdayOrder(): Weekdays.Order {
        return mWeekdayOrder
    }

    fun getDateFormat(timeZone: TimeZone): SimpleDateFormat {
        mDateFormat.timeZone = timeZone
        return mDateFormat
    }

    fun is24HourFormat(): Boolean {
        return mIs24HourMode
    }

    fun getFormat12(): CharSequence {
        return mFormat12
    }

    fun getFormat24(): CharSequence {
        return mFormat24
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = AlarmRowBinding.inflate(LayoutInflater.from(parent.context), parent, false)

        return ViewHolder(binding, this)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val selection = mAlarms[position]
        val alarm = selection.getAlarm()

        holder.bind(alarm)
    }

    override fun getItemCount(): Int {
        return mAlarms.size
    }

    class ViewHolder(binding: AlarmRowBinding, adapter: AlarmSelectionAdapter) :
        RecyclerView.ViewHolder(binding.root) {

        val mBinding: AlarmRowBinding = binding
        val mAdapter: AlarmSelectionAdapter = adapter

        init {
            val fonts = mAdapter.getFonts()
            mBinding.alarmLabel.setTypeface(fonts.general)
            mBinding.daysOfWeek.setTypeface(fonts.general)

            itemView.setOnClickListener {
                val position = bindingAdapterPosition

                if (position != RecyclerView.NO_POSITION) {
                    val alarm = mAdapter.mAlarms[position].getAlarm()
                    mAdapter.mListener.onAlarmClick(alarm)
                }
            }
        }

        fun bind(alarm: Alarm) {
            val context: Context = itemView.context
            val is24HourMode = mAdapter.is24HourFormat()
            val format12 = mAdapter.getFormat12()
            val format24 = mAdapter.getFormat24()
            val fonts = mAdapter.getFonts()
            val alarmFont = if (fonts.alarmClockFont != null) fonts.alarmClockFont else fonts.bold

            mBinding.digitalClock.configure(is24HourMode, format12, format24)
            mBinding.digitalClock.setTypeface(alarmFont)
            mBinding.digitalClock.setTime(alarm.hour, alarm.minutes)

            mBinding.alarmLabel.text = alarm.label

            // Find days when alarm is firing
            if (alarm.daysOfWeek!!.isRepeating()) {
                val daysOfWeekText = alarm.daysOfWeek!!.toString(context, mAdapter.getWeekdayOrder())
                mBinding.daysOfWeek.text = daysOfWeekText

                val string = alarm.daysOfWeek!!.toAccessibilityString(context, mAdapter.getWeekdayOrder())
                mBinding.daysOfWeek.contentDescription = string
            } else {
                val calendar = Calendar.getInstance(alarm.getTimeZone())

                if (alarm.isTomorrow(calendar) && !alarm.isSpecifiedDate()) {
                    mBinding.daysOfWeek.text = context.resources.getString(R.string.alarm_tomorrow)
                } else if (alarm.isSpecifiedDate()) {
                    if (alarm.isSpecifiedDateTomorrow()) {
                        mBinding.daysOfWeek.text = context.resources.getString(R.string.alarm_tomorrow)
                    } else if (alarm.isDateInThePast()) {
                        // If the date has passed, the new alarm will be scheduled either the same day
                        // or the next day depending on the time; the text is therefore updated accordingly.
                        if (alarm.hour < calendar.get(Calendar.HOUR_OF_DAY) ||
                            (alarm.hour == calendar.get(Calendar.HOUR_OF_DAY) && alarm.minutes < calendar.get(Calendar.MINUTE)) ||
                            (alarm.hour == calendar.get(Calendar.HOUR_OF_DAY) && alarm.minutes == calendar.get(Calendar.MINUTE))
                        ) {
                            mBinding.daysOfWeek.text = context.getString(R.string.alarm_tomorrow)
                        } else {
                            mBinding.daysOfWeek.text = context.getString(R.string.alarm_today)
                        }
                    } else {
                        val year = alarm.year
                        val month = alarm.month
                        val dayOfMonth = alarm.day

                        calendar.set(year, month, dayOfMonth)

                        val formattedDate = mAdapter.getDateFormat(alarm.getTimeZone()).format(calendar.time)

                        mBinding.daysOfWeek.text = context.resources.getString(R.string.alarm_scheduled_for, formattedDate)
                    }
                } else {
                    mBinding.daysOfWeek.text = context.resources.getString(R.string.alarm_today)
                }
            }
        }
    }

    interface OnAlarmClickListener {
        fun onAlarmClick(alarm: Alarm)
    }

}
