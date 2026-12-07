// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.alarms

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.ViewGroup

import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.data.Weekdays
import com.anshlabs.clock.databinding.AlarmItemBinding
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.ClockUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Collections
import java.util.Objects
import java.util.TimeZone

class AlarmAdapter(context: Context, fonts: UiConfig.Fonts, dateConfig: UiConfig.DateFormat,
                   screen: UiConfig.Screen, cardStyle: UiConfig.CardStyle, haptics: UiConfig.Haptics,
                   weekdayOrder: Weekdays.Order, is24HourMode: Boolean, stateProvider: AlarmStateProvider) :
    RecyclerView.Adapter<AlarmItemViewHolder>() {

    private var mFonts: UiConfig.Fonts
    private val mDateFormat: UiConfig.DateFormat = dateConfig
    private val mScreen: UiConfig.Screen = screen
    private val mHaptics: UiConfig.Haptics = haptics
    private var mItems: MutableList<AlarmItemHolder> = ArrayList()
    private var mAllItems: MutableList<AlarmItemHolder> = ArrayList()
    private var mCurrentQuery = ""
    private val mStateProvider: AlarmStateProvider = stateProvider
    private var mWeekdayOrder: Weekdays.Order
    private var mIs24HourMode: Boolean
    private var mFormat12: CharSequence? = null
    private var mFormat24: CharSequence? = null
    private val mDateFormatNoYear: SimpleDateFormat
    private val mDateFormatWithYear: SimpleDateFormat
    private val mUseExpressiveBackground: Boolean

    private val mBgSingle: Drawable.ConstantState?
    private val mBgTop: Drawable.ConstantState?
    private val mBgMiddle: Drawable.ConstantState?
    private val mBgBottom: Drawable.ConstantState?
    private val mBgStandard: Drawable.ConstantState?

    init {
        setHasStableIds(true)

        mFonts = fonts
        mWeekdayOrder = weekdayOrder
        mIs24HourMode = is24HourMode
        mDateFormatNoYear = SimpleDateFormat(dateConfig.pattern, dateConfig.locale)
        mDateFormatWithYear = SimpleDateFormat(dateConfig.patternWithYear, dateConfig.locale)
        mUseExpressiveBackground = !screen.isTablet && !screen.isLandscape

        if (mUseExpressiveBackground) {
            // Phone in portrait mode: generate the 4 expressive shapes with their ripple effect
            mBgSingle = ThemeUtils.rippleDrawable(context,
                ThemeUtils.expressiveCardBackground(context, screen.metrics, cardStyle.isBackgroundDisplayed,
                    cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode, 0, 1)).constantState
            mBgTop = ThemeUtils.rippleDrawable(context,
                ThemeUtils.expressiveCardBackground(context, screen.metrics, cardStyle.isBackgroundDisplayed,
                    cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode, 0, 3)).constantState
            mBgMiddle = ThemeUtils.rippleDrawable(context,
                ThemeUtils.expressiveCardBackground(context, screen.metrics, cardStyle.isBackgroundDisplayed,
                    cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode, 1, 3)).constantState
            mBgBottom = ThemeUtils.rippleDrawable(context,
                ThemeUtils.expressiveCardBackground(context, screen.metrics, cardStyle.isBackgroundDisplayed,
                    cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode, 2, 3)).constantState
            mBgStandard = null
        } else {
            // Tablet / Landscape: all cards are standard
            mBgStandard = ThemeUtils.rippleDrawable(
                context, ThemeUtils.cardBackground(context, screen.metrics, cardStyle.isBackgroundDisplayed,
                    cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode)).constantState
            mBgSingle = null
            mBgTop = null
            mBgMiddle = null
            mBgBottom = null
        }

        generateTimeFormats()
    }

    fun is24HourFormat(): Boolean {
        return mIs24HourMode
    }

    fun getFonts(): UiConfig.Fonts {
        return mFonts
    }

    fun getDateFormat(): UiConfig.DateFormat {
        return mDateFormat
    }

    fun getScreen(): UiConfig.Screen {
        return mScreen
    }

    fun getHaptics(): UiConfig.Haptics {
        return mHaptics
    }

    fun getWeekdayOrder(): Weekdays.Order {
        return mWeekdayOrder
    }

    fun getStateProvider(): AlarmStateProvider {
        return mStateProvider
    }

    fun isUseExpressiveBackground(): Boolean {
        return mUseExpressiveBackground
    }

    fun getBgSingle(): Drawable.ConstantState? {
        return mBgSingle
    }

    fun getBgTop(): Drawable.ConstantState? {
        return mBgTop
    }

    fun getBgMiddle(): Drawable.ConstantState? {
        return mBgMiddle
    }

    fun getBgBottom(): Drawable.ConstantState? {
        return mBgBottom
    }

    fun getBgStandard(): Drawable.ConstantState? {
        return mBgStandard
    }

    fun getFormat12(): CharSequence? {
        return mFormat12
    }

    fun getFormat24(): CharSequence? {
        return mFormat24
    }

    fun getDateFormat(timeZone: TimeZone, withYear: Boolean): SimpleDateFormat {
        val sdf = if (withYear) mDateFormatWithYear else mDateFormatNoYear
        sdf.timeZone = timeZone
        return sdf
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlarmItemViewHolder {
        val binding = AlarmItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)

        return AlarmItemViewHolder(binding, this)
    }

    override fun onBindViewHolder(holder: AlarmItemViewHolder, position: Int, payloads: MutableList<Any>) {
        if (!payloads.isEmpty()) {
            if (payloads.contains(PAYLOAD_UPDATE_SETTINGS)) {
                holder.applySettings()

                val itemHolder = mItems[position]
                holder.bind(itemHolder)
            } else if (payloads.contains(PAYLOAD_UPDATE_BACKGROUND)) {
                holder.updateBackground()
            }
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    override fun onBindViewHolder(holder: AlarmItemViewHolder, position: Int) {
        holder.applySettings()

        val itemHolder = mItems[position]
        holder.bind(itemHolder)
    }

    override fun getItemCount(): Int {
        return mItems.size
    }

    override fun getItemId(position: Int): Long {
        return mItems[position].itemId
    }

    fun updateConfiguration(fonts: UiConfig.Fonts, is24HourMode: Boolean, weekdayOrder: Weekdays.Order) {
        val hasChanged = mIs24HourMode != is24HourMode ||
            mWeekdayOrder != weekdayOrder ||
            !Objects.equals(mFonts, fonts)

        mFonts = fonts
        mIs24HourMode = is24HourMode
        mWeekdayOrder = weekdayOrder

        if (hasChanged) {
            generateTimeFormats()

            if (itemCount > 0) {
                notifyItemRangeChanged(0, itemCount, PAYLOAD_UPDATE_SETTINGS)
            }
        }
    }

    private fun generateTimeFormats() {
        val alarmFont = if (mFonts.alarmClockFont != null) mFonts.alarmClockFont else mFonts.bold
        mFormat12 = ClockUtils.get12ModeFormat(false, 0.5f, alarmFont, "sans-serif", Typeface.BOLD, false)
        mFormat24 = ClockUtils.get24ModeFormat(false, false)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun setItems(items: List<AlarmItemHolder>) {
        // The Java original mutated the caller's list in place via the iterator; callers always pass a mutable list.
        val iterator = (items as MutableList<AlarmItemHolder>).iterator()

        while (iterator.hasNext()) {
            val holder = iterator.next()

            if (holder.item != null && AlarmVisualCache.isDismissed(holder.item.id)) {
                if (holder.item.isDeleteAfterUse()) {
                    // Remove the alarm from the list immediately!
                    iterator.remove()
                } else if (!holder.item.daysOfWeek!!.isRepeating()) {
                    // Standard one-time alarm. Just force the switch to OFF visually.
                    holder.item.enabled = false
                }
            }
        }

        mAllItems = ArrayList(items)

        applyFilter(mCurrentQuery)
    }

    fun filter(query: String?) {
        mCurrentQuery = if (query == null) "" else query

        applyFilter(mCurrentQuery)
    }

    @SuppressLint("NotifyDataSetChanged")
    private fun applyFilter(query: String) {
        if (query.trim { it <= ' ' }.isEmpty()) {
            mItems = ArrayList(mAllItems)
        } else {
            mItems = ArrayList()

            val cleanedQuery = Utils.removeSpecialCharacters(query).lowercase(mDateFormat.locale)

            for (holder in mAllItems) {
                if (holder.cleanedLabel.contains(cleanedQuery)) {
                    mItems.add(holder)
                }
            }
        }

        notifyDataSetChanged()
    }

    fun removeItem(itemHolder: AlarmItemHolder) {
        mAllItems.remove(itemHolder)

        val position = mItems.indexOf(itemHolder)

        if (position != -1) {
            mItems.removeAt(position)
            notifyItemRemoved(position)
        }
    }

    fun swapItems(fromPosition: Int, toPosition: Int) {
        if (fromPosition < toPosition) {
            for (i in fromPosition until toPosition) {
                Collections.swap(mItems, i, i + 1)
            }
        } else {
            var i = fromPosition
            while (i > toPosition) {
                Collections.swap(mItems, i, i - 1)
                i--
            }
        }

        if (mCurrentQuery.trim { it <= ' ' }.isEmpty()) {
            mAllItems = ArrayList(mItems)
        }

        notifyItemMoved(fromPosition, toPosition)
        notifyItemRangeChanged(0, mItems.size, PAYLOAD_UPDATE_BACKGROUND)
    }

    fun getItems(): List<AlarmItemHolder> {
        return mItems
    }

    fun getAllItems(): List<AlarmItemHolder> {
        return mAllItems
    }

    interface AlarmStateProvider {
        fun isRepeatDayStyleEnabled(alarmId: Long): Boolean

        fun canPreemptivelyDismiss(alarm: Alarm): Boolean

        fun isDismissButtonDisplayed(): Boolean
    }

    companion object {
        private const val PAYLOAD_UPDATE_BACKGROUND = "PAYLOAD_UPDATE_BACKGROUND"
        private const val PAYLOAD_UPDATE_SETTINGS = "PAYLOAD_UPDATE_SETTINGS"
    }
}
