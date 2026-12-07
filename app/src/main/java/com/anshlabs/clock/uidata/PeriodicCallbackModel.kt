/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uidata

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.text.format.DateUtils

import androidx.annotation.VisibleForTesting

import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils.enforceMainLooper

import java.util.Calendar
import java.util.concurrent.CopyOnWriteArrayList

/**
 * All callbacks to be delivered at requested times on the main thread if the application is in the
 * foreground when the callback time passes.
 */
class PeriodicCallbackModel(context: Context) {

    private val mPeriodicRunnable: MutableList<PeriodicRunnable> = CopyOnWriteArrayList()

    init {
        // Reschedules callbacks when the device time changes.
        val timeChangedBroadcastFilter = IntentFilter()
        timeChangedBroadcastFilter.addAction(Intent.ACTION_TIME_CHANGED)
        timeChangedBroadcastFilter.addAction(Intent.ACTION_DATE_CHANGED)
        timeChangedBroadcastFilter.addAction(Intent.ACTION_TIMEZONE_CHANGED)

        // Reschedules callbacks when the device time changes.
        val mTimeChangedReceiver: BroadcastReceiver = TimeChangedReceiver()
        if (SdkUtils.isAtLeastAndroid13()) {
            context.registerReceiver(mTimeChangedReceiver, timeChangedBroadcastFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(mTimeChangedReceiver, timeChangedBroadcastFilter)
        }
    }

    /**
     * @param runnable to be called every 30 seconds
     * @param offset   an offset applied to the minute to control when the callback occurs
     */
    fun addHalfMinuteCallback(runnable: Runnable, offset: Long) {
        addPeriodicCallback(runnable, Period.HALF_MINUTE, offset)
    }

    /**
     * @param runnable to be called every quarter-hour
     * @param offset   an offset applied to the quarter-hour to control when the callback occurs
     */
    fun addQuarterHourCallback(runnable: Runnable, offset: Long) {
        addPeriodicCallback(runnable, Period.QUARTER_HOUR, offset)
    }

    /**
     * @param runnable to be called every midnight
     * @param offset   an offset applied to the midnight to control when the callback occurs
     */
    fun addMidnightCallback(runnable: Runnable, offset: Long) {
        addPeriodicCallback(runnable, Period.MIDNIGHT, offset)
    }

    /**
     * @param runnable to be called periodically
     */
    private fun addPeriodicCallback(runnable: Runnable, period: Period, offset: Long) {
        val periodicRunnable = PeriodicRunnable(runnable, period, offset)
        mPeriodicRunnable.add(periodicRunnable)
        periodicRunnable.schedule()
    }

    /**
     * @param runnable to no longer be called periodically
     */
    fun removePeriodicCallback(runnable: Runnable) {
        for (periodicRunnable in mPeriodicRunnable) {
            if (periodicRunnable.mDelegate === runnable) {
                periodicRunnable.unSchedule()
                mPeriodicRunnable.remove(periodicRunnable)
                return
            }
        }
    }

    @VisibleForTesting
    enum class Period { HALF_MINUTE, QUARTER_HOUR, HOUR, MIDNIGHT }

    /**
     * Schedules the execution of the given delegate Runnable at the next callback time.
     */
    private data class PeriodicRunnable(val mDelegate: Runnable, val mPeriod: Period, val mOffset: Long) : Runnable {

        override fun run() {
            LOGGER.i("Executing periodic callback for %s because the period ended", mPeriod)
            mDelegate.run()
            schedule()
        }

        internal fun runAndReschedule() {
            LOGGER.i("Executing periodic callback for %s because the time changed", mPeriod)
            unSchedule()
            mDelegate.run()
            schedule()
        }

        internal fun schedule() {
            val delay = getDelay(System.currentTimeMillis(), mPeriod, mOffset)
            getHandler().postDelayed(this, delay)
        }

        internal fun unSchedule() {
            getHandler().removeCallbacks(this)
        }
    }

    /**
     * Reschedules callbacks when the device time changes.
     */
    private inner class TimeChangedReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            for (periodicRunnable in mPeriodicRunnable) {
                periodicRunnable.runAndReschedule()
            }
        }
    }

    companion object {

        private val LOGGER = LogUtils.Logger("Periodic")
        private val QUARTER_HOUR_IN_MILLIS = (15 * DateUtils.MINUTE_IN_MILLIS)

        private var sHandler: Handler? = null

        /**
         * Return the delay until the given {@code period} elapses adjusted by the given {@code offset}.
         *
         * @param now    the current time
         * @param period the frequency with which callbacks should be given
         * @param offset an offset to add to the normal period; allows the callback to be made relative
         *               to the normally scheduled period end
         * @return the time delay from {@code now} to schedule the callback
         */
        @VisibleForTesting
        @JvmStatic
        fun getDelay(now: Long, period: Period, offset: Long): Long {
            val periodStart = now - offset

            return when (period) {
                Period.HALF_MINUTE -> {
                    val lastHalfMinute = periodStart - (periodStart % 30000L)
                    val nextHalfMinute = lastHalfMinute + 30000L
                    nextHalfMinute - now + offset
                }
                Period.QUARTER_HOUR -> {
                    val lastQuarterHour = periodStart - (periodStart % QUARTER_HOUR_IN_MILLIS)
                    val nextQuarterHour = lastQuarterHour + QUARTER_HOUR_IN_MILLIS
                    nextQuarterHour - now + offset
                }
                Period.HOUR -> {
                    val lastHour = periodStart - (periodStart % DateUtils.HOUR_IN_MILLIS)
                    val nextHour = lastHour + DateUtils.HOUR_IN_MILLIS
                    nextHour - now + offset
                }
                Period.MIDNIGHT -> {
                    val nextMidnight = Calendar.getInstance()
                    nextMidnight.timeInMillis = periodStart
                    nextMidnight.add(Calendar.DATE, 1)
                    nextMidnight.set(Calendar.HOUR_OF_DAY, 0)
                    nextMidnight.set(Calendar.MINUTE, 0)
                    nextMidnight.set(Calendar.SECOND, 0)
                    nextMidnight.set(Calendar.MILLISECOND, 0)
                    nextMidnight.timeInMillis - now + offset
                }
                else -> throw IllegalArgumentException("unexpected period: " + period)
            }
        }

        private fun getHandler(): Handler {
            enforceMainLooper()
            if (sHandler == null) {
                sHandler = Handler(Looper.getMainLooper())
            }
            return sHandler!!
        }
    }
}
