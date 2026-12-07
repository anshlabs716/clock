/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms.alarmselection

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.os.Parcelable
import android.text.format.DateFormat

import androidx.core.content.IntentCompat
import androidx.recyclerview.widget.LinearLayoutManager

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseActivity
import com.anshlabs.clock.controller.HandleApiCalls
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Weekdays
import com.anshlabs.clock.databinding.SelectionLayoutBinding
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.ThemeUtils

import java.util.ArrayList
import java.util.Locale

class AlarmSelectionActivity : BaseActivity(), AlarmSelectionAdapter.OnAlarmClickListener {

    private var mAlarmFontPath: String? = null
    private var mAlarmBoldTypeface: Typeface? = null
    private val mSelections: MutableList<AlarmSelection> = ArrayList()

    private var mAction = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        // This activity is shown if:
        // a) No search mode was specified in which case we show all enabled alarms.
        // b) If search mode was next and there was multiple alarms firing next
        // (at the same time) then we only show those alarms firing at the same time.
        // c) If search mode was time and there are multiple alarms with that time
        // then we only show those alarms with that time.

        super.onCreate(savedInstanceState)

        val binding = SelectionLayoutBinding.inflate(layoutInflater)

        mAlarmFontPath = SettingsDAO.getAlarmFont(prefs)

        setContentView(binding.root)

        binding.cancelButton.setOnClickListener { finish() }

        binding.alarmRecyclerView.layoutManager = LinearLayoutManager(this)

        val intent = getIntent()
        val alarmsFromIntent = IntentCompat.getParcelableArrayExtra(intent, EXTRA_ALARMS, Alarm::class.java)

        mAction = intent.getIntExtra(EXTRA_ACTION, ACTION_INVALID)

        // reading alarms from intent
        // PickSelection is started only if there are more than 1 relevant alarm
        // so no need to check if alarmsFromIntent is empty
        if (alarmsFromIntent != null) {
            for (parcelable in alarmsFromIntent) {
                val alarm = parcelable as Alarm

                // filling mSelections that go into the UI picker list
                mSelections.add(AlarmSelection(alarm))
            }
        }

        val locale: Locale = getLocale()
        val skeleton = getString(R.string.abbrev_month_day_no_year)
        val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)

        val skeletonWithYear = getString(R.string.full_month_day_with_year)
        val patternWithYear = DateFormat.getBestDateTimePattern(locale, skeletonWithYear)

        val dateFormat = UiConfig.DateFormat(locale, pattern, patternWithYear)

        val weekdayOrder: Weekdays.Order = SettingsDAO.getWeekdayOrder(prefs)

        val adapter = AlarmSelectionAdapter(
            mSelections, getFontsConfig(), dateFormat, weekdayOrder, getDataModel().is24HourFormat(), this)
        binding.alarmRecyclerView.adapter = adapter
    }

    override fun onAlarmClick(alarm: Alarm) {
        processAlarmActionAsync(alarm)
        finish()
    }

    override fun getFontsConfig(): UiConfig.Fonts {
        return UiConfig.Fonts(
            generalTypeface,
            generalBoldTypeface,
            getAlarmBoldTypeface(),
            null,
            null,
            null
        )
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

    fun processAlarmActionAsync(alarm: Alarm) {
        val appContext: Context = applicationContext
        val action = mAction

        AppExecutors.getDiskIO().execute {
            when (action) {
                ACTION_DISMISS -> HandleApiCalls.dismissAlarm(appContext, prefs, alarm)
                ACTION_INVALID -> LogUtils.i("Invalid action")
            }
        }
    }

    companion object {
        const val EXTRA_ACTION = "com.anshlabs.clock.EXTRA_ACTION"
        const val EXTRA_ALARMS = "com.anshlabs.clock.EXTRA_ALARMS"

        /**
         * Action used to signify alarm should be dismissed on selection.
         */
        const val ACTION_DISMISS = 0

        /**
         * Used by default when an invalid action provided.
         */
        private const val ACTION_INVALID = -1
    }

}
