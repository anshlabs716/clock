/*
 * Copyright (C) 2023 The LineageOS Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.timer

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.util.SparseBooleanArray
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

import androidx.core.util.Consumer
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.data.TimerListener
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_SORT_TIMER_MANUALLY
import com.anshlabs.clock.uicomponents.ItemTouchHelperContract
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.ThemeUtils

import java.util.ArrayList
import java.util.Collections
import java.util.Locale

/**
 * This adapter produces a [TimerViewHolder] for each timer.
 */
class TimerAdapter(
    context: Context,
    dataModel: DataModel,
    timerClickHandler: TimerClickHandler,
    fonts: UiConfig.Fonts,
    screen: UiConfig.Screen,
    cardStyle: UiConfig.CardStyle,
    haptics: UiConfig.Haptics?,
    locale: Locale,
    settings: TimerSettings,
    timerOrderSaver: Consumer<String?>
) : RecyclerView.Adapter<RecyclerView.ViewHolder>(), TimerListener, ItemTouchHelperContract {

    private var mFonts: UiConfig.Fonts = fonts
    private val mScreen: UiConfig.Screen = screen
    private val mHaptics: UiConfig.Haptics? = haptics
    private val mDataModel: DataModel = dataModel
    private val mLocale: Locale = locale
    private var mSettings: TimerSettings = settings
    private val mAnimatedTimerIds = SparseBooleanArray()
    private var mCachedTimers: List<Timer> = ArrayList()
    private val mTimerOrderSaver: Consumer<String?> = timerOrderSaver
    private val mTimerClickHandler: TimerClickHandler = timerClickHandler
    private var mRecyclerView: RecyclerView? = null
    private var mWasCompactMode: Boolean = settings.isCompactTimersDisplayed
    private var mWasSingleMode: Boolean = settings.isSingleTimerMode

    private val mBgStandard: Drawable.ConstantState?
    private val mBgStart: Drawable.ConstantState? // Top (Portrait) or Left (Landscape)
    private val mBgMiddle: Drawable.ConstantState? // Middle
    private val mBgEnd: Drawable.ConstantState? // Bottom (Portrait) or Right (Landscape)

    init {
        mBgStandard = ThemeUtils.rippleDrawable(context, ThemeUtils.cardBackground(context, screen.metrics,
            cardStyle.isBackgroundDisplayed, cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode)).constantState

        if (!screen.isTablet) {
            if (screen.isLandscape) {
                mBgStart = ThemeUtils.rippleDrawable(context,
                    ThemeUtils.expressiveCardBackgroundForLandscape(context, screen.metrics, cardStyle.isBackgroundDisplayed,
                        cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode, 0, 3)).constantState
                mBgMiddle = ThemeUtils.rippleDrawable(context,
                    ThemeUtils.expressiveCardBackgroundForLandscape(context, screen.metrics, cardStyle.isBackgroundDisplayed,
                        cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode, 1, 3)).constantState
                mBgEnd = ThemeUtils.rippleDrawable(context,
                    ThemeUtils.expressiveCardBackgroundForLandscape(context, screen.metrics, cardStyle.isBackgroundDisplayed,
                        cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode, 2, 3)).constantState
            } else {
                mBgStart = ThemeUtils.rippleDrawable(context,
                    ThemeUtils.expressiveCardBackground(context, screen.metrics, cardStyle.isBackgroundDisplayed,
                        cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode, 0, 3)).constantState
                mBgMiddle = ThemeUtils.rippleDrawable(context,
                    ThemeUtils.expressiveCardBackground(context, screen.metrics, cardStyle.isBackgroundDisplayed,
                        cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode, 1, 3)).constantState
                mBgEnd = ThemeUtils.rippleDrawable(context,
                    ThemeUtils.expressiveCardBackground(context, screen.metrics, cardStyle.isBackgroundDisplayed,
                        cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode, 2, 3)).constantState
            }
        } else {
            mBgStart = null
            mBgMiddle = null
            mBgEnd = null
        }
    }

    fun getTimerClickHandler(): TimerClickHandler = mTimerClickHandler
    fun getSettings(): TimerSettings = mSettings
    fun getFonts(): UiConfig.Fonts = mFonts
    fun getScreen(): UiConfig.Screen = mScreen
    fun getLocale(): Locale = mLocale
    fun getHaptics(): UiConfig.Haptics? = mHaptics
    fun getBgStandard(): Drawable.ConstantState? = mBgStandard
    fun getBgStart(): Drawable.ConstantState? = mBgStart
    fun getBgMiddle(): Drawable.ConstantState? = mBgMiddle
    fun getBgEnd(): Drawable.ConstantState? = mBgEnd

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        mRecyclerView = recyclerView
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        super.onDetachedFromRecyclerView(recyclerView)
        mRecyclerView = null
    }

    override fun onViewAttachedToWindow(itemViewHolder: RecyclerView.ViewHolder) {
        super.onViewAttachedToWindow(itemViewHolder)
        val holder = itemViewHolder as TimerViewHolder
        val timer = holder.getTimer()

        if (timer != null) {
            holder.mTimerView.updateTimeDisplay(timer, false)

            if (!timer.isReset()) {
                holder.startUpdating()
            }
        }
    }

    override fun onViewDetachedFromWindow(itemViewHolder: RecyclerView.ViewHolder) {
        super.onViewDetachedFromWindow(itemViewHolder)
        val holder = itemViewHolder as TimerViewHolder

        holder.stopUpdating()
    }

    override fun getItemCount(): Int {
        return getTimers().size
    }

    override fun getItemViewType(position: Int): Int {
        if (getTimers().size == 1) {
            return if (mScreen.isTablet || mScreen.isPortrait) SINGLE_TIMER else MULTIPLE_TIMERS
        } else {
            if (mScreen.isPortrait && mSettings.isCompactTimersDisplayed) {
                return MULTIPLE_TIMERS_COMPACT
            } else {
                return MULTIPLE_TIMERS
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val context: Context = parent.context
        val inflater = LayoutInflater.from(context)
        val view: View = if (viewType == SINGLE_TIMER) {
            inflater.inflate(R.layout.timer_single_item, parent, false)
        } else if (viewType == MULTIPLE_TIMERS) {
            inflater.inflate(R.layout.timer_item, parent, false)
        } else {
            inflater.inflate(R.layout.timer_item_compact, parent, false)
        }

        return TimerViewHolder(view, this, viewType)
    }

    override fun onBindViewHolder(itemViewHolder: RecyclerView.ViewHolder, position: Int) {
        val holder = itemViewHolder as TimerViewHolder
        val timer = getTimer(position)

        holder.applySettings()

        val hasBeenAnimated = mAnimatedTimerIds[timer.getId(), false]
        val isFirstAppearance = !hasBeenAnimated

        if (isFirstAppearance) {
            mAnimatedTimerIds.put(timer.getId(), true)
        }

        holder.onBind(timer.getId(), isFirstAppearance)
    }

    override fun onBindViewHolder(itemViewHolder: RecyclerView.ViewHolder, position: Int, payloads: List<Any>) {
        if (!payloads.isEmpty()) {
            val holder = itemViewHolder as TimerViewHolder

            if (payloads.contains(PAYLOAD_UPDATE_SETTINGS)) {
                holder.applySettings()
                val timer = getTimer(position)
                holder.onBind(timer.getId(), false)
            } else {
                if (payloads.contains(PAYLOAD_UPDATE_BACKGROUND)) {
                    holder.updateBackground()
                }

                if (payloads.contains(PAYLOAD_UPDATE_STATE)) {
                    val timer = getTimer(position)
                    holder.onBind(timer.getId(), true)
                }
            }
        } else {
            super.onBindViewHolder(itemViewHolder, position, payloads)
        }
    }

    override fun timerAdded(timer: Timer) {
        refreshTimersCache()
        saveTimerList()

        val position = getTimers().indexOf(timer)

        notifyItemInserted(position)

        // Update the items before the new timer (if there is one)
        if (position > 0) {
            notifyItemRangeChanged(0, position, PAYLOAD_UPDATE_BACKGROUND)
        }

        // Update the items after the new timer (if there is one)
        if (position < getItemCount() - 1) {
            val itemsAfterCount = getItemCount() - position - 1
            notifyItemRangeChanged(position + 1, itemsAfterCount, PAYLOAD_UPDATE_BACKGROUND)
        }

        updateTime()
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun timerRemoved(timer: Timer) {
        mAnimatedTimerIds.delete(timer.getId())

        val positionToRemove = getTimerPosition(timer.getId())

        refreshTimersCache()
        saveTimerList()

        if (positionToRemove != RecyclerView.NO_POSITION) {
            notifyItemRemoved(positionToRemove)

            if (getItemCount() == 1) {
                // Use notifyDataSetChanged() to avoid flickering when switching
                // from two timers to a single timer.
                notifyDataSetChanged()
            } else {
                notifyItemRangeChanged(0, getItemCount(), PAYLOAD_UPDATE_BACKGROUND)
            }
        } else {
            // Fallback
            notifyDataSetChanged()
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun timerUpdated(before: Timer, after: Timer) {
        val oldPosition = getTimerPosition(before.getId())

        refreshTimersCache()

        val newPosition = getTimerPosition(after.getId())

        if (oldPosition != RecyclerView.NO_POSITION && newPosition != RecyclerView.NO_POSITION) {
            if (oldPosition != newPosition) {
                // Dynamic sorting: Use notifyItemMoved() to automatically animate the timer to its
                // new position when its state changes (unlike swapTimers which handles manual drag-and-drop).
                notifyItemMoved(oldPosition, newPosition)

                val startPosition = Math.min(oldPosition, newPosition)
                val itemCount = Math.abs(oldPosition - newPosition) + 1

                // Update timer backgrounds.
                notifyItemRangeChanged(startPosition, itemCount, PAYLOAD_UPDATE_BACKGROUND)

                // Update the Play/Pause button icon.
                notifyItemChanged(newPosition, PAYLOAD_UPDATE_STATE)
            } else {
                notifyItemChanged(newPosition, null)
            }
        } else {
            // Fallback
            notifyDataSetChanged()
        }

        updateTime()
    }

    override fun onRowMoved(fromPosition: Int, toPosition: Int) {
        swapTimers(fromPosition, toPosition)
    }

    override fun onRowSelected(viewHolder: RecyclerView.ViewHolder) {
        // Draw a shadow under the timer card when it's dragging.
        viewHolder.itemView.translationZ = dpToPx(6f, mScreen.metrics)
    }

    override fun onRowClear(viewHolder: RecyclerView.ViewHolder) {
        // Remove the shadow under the city card when the drag is complete.
        viewHolder.itemView.translationZ = 0f
    }

    override fun onRowSaved() {
        // Save the timer list once the user interaction is complete.
        saveTimerList()
    }

    fun getTimerPosition(timerId: Int): Int {
        for (i in mCachedTimers.indices) {
            if (mCachedTimers[i].getId() == timerId) {
                return i
            }
        }

        return RecyclerView.NO_POSITION
    }

    @SuppressLint("NotifyDataSetChanged")
    fun updateConfiguration(settings: TimerSettings, fonts: UiConfig.Fonts) {
        val viewTypeChanged = (mWasCompactMode != settings.isCompactTimersDisplayed) ||
            (mWasSingleMode != settings.isSingleTimerMode)

        mWasCompactMode = settings.isCompactTimersDisplayed
        mWasSingleMode = settings.isSingleTimerMode

        mSettings = settings
        mFonts = fonts
        refreshTimersCache()

        if (getItemCount() == 0) {
            return
        }

        if (viewTypeChanged) {
            notifyDataSetChanged()
        } else {
            notifyItemRangeChanged(0, getItemCount(), PAYLOAD_UPDATE_SETTINGS)
        }
    }

    /**
     * Iterates through all active [TimerViewHolder] instances and updates their state.
     *
     *
     * This method ensures that each timer view updates at the appropriate interval
     * based on its current state (e.g., paused or running).
     */
    fun updateTime() {
        val recyclerView = mRecyclerView ?: return

        for (i in 0 until recyclerView.childCount) {
            val child = recyclerView.getChildAt(i)
            val holder = recyclerView.getChildViewHolder(child) as TimerViewHolder

            val timer = holder.getTimer()
            if (timer != null && !timer.isReset()) {
                holder.startUpdating()
            } else {
                holder.stopUpdating()
            }
        }
    }

    /**
     * Stops the update cycle for all active [TimerViewHolder] instances.
     *
     *
     * It should be called when the timer list is no longer visible or when the fragment
     * is paused to prevent unnecessary background updates and potential memory leaks.
     */
    fun stopAllUpdating() {
        val recyclerView = mRecyclerView ?: return

        for (i in 0 until recyclerView.childCount) {
            val child = recyclerView.getChildAt(i)
            val holder = recyclerView.getChildViewHolder(child) as TimerViewHolder
            holder.stopUpdating()
        }
    }

    fun getTimer(index: Int): Timer {
        return getTimers()[index]
    }

    fun getTimers(): List<Timer> {
        return mCachedTimers
    }

    private fun buildSortedTimerList(sourceTimers: List<Timer>): List<Timer> {
        if (!mSettings.timerSorting.equals(DEFAULT_SORT_TIMER_MANUALLY)) {
            Collections.sort(sourceTimers, Timer.createTimerStateComparator(mSettings.timerSorting!!))
            return sourceTimers
        } else {
            val savedOrder = mSettings.savedTimerOrder
            if (savedOrder != null) {
                val timerIds = savedOrder.split(",".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
                val orderedList = ArrayList<Timer>()

                for (id in timerIds) {
                    val timerId = id.toInt()
                    for (timer in sourceTimers) {
                        if (timer.getId() == timerId) {
                            orderedList.add(timer)
                            break
                        }
                    }
                }

                for (timer in sourceTimers) {
                    if (!orderedList.contains(timer)) {
                        orderedList.add(0, timer)
                    }
                }
                return orderedList
            } else {
                return sourceTimers
            }
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    fun loadTimersAsync() {
        val sourceTimers = ArrayList(mDataModel.getTimers())

        AppExecutors.getBackgroundPool().execute {
            val sortedTimers = buildSortedTimerList(sourceTimers)

            AppExecutors.getMainThread().post {
                mCachedTimers = sortedTimers
                notifyDataSetChanged()
            }
        }
    }

    fun refreshTimersCache() {
        val sourceTimers = ArrayList(mDataModel.getTimers())
        mCachedTimers = buildSortedTimerList(sourceTimers)
    }

    fun saveTimerList() {
        if (getTimers().isEmpty()) {
            mTimerOrderSaver.accept(null)
        } else {
            // Convert list of IDs to string
            val sb = StringBuilder()
            for (timer in getTimers()) {
                sb.append(timer.getId()).append(",")
            }

            // Delete the last comma
            if (!TextUtils.isEmpty(sb)) {
                sb.setLength(sb.length - 1)
            }

            mTimerOrderSaver.accept(sb.toString())
        }
    }

    fun swapTimers(fromPosition: Int, toPosition: Int) {
        val dataModelTimers = mDataModel.getTimers()

        if (fromPosition < toPosition) {
            for (i in fromPosition until toPosition) {
                Collections.swap(mCachedTimers, i, i + 1)
                Collections.swap(dataModelTimers, i, i + 1)
            }
        } else {
            for (i in fromPosition downTo toPosition + 1) {
                Collections.swap(mCachedTimers, i, i - 1)
                Collections.swap(dataModelTimers, i, i - 1)
            }
        }

        notifyItemMoved(fromPosition, toPosition)
        notifyItemRangeChanged(0, mCachedTimers.size, PAYLOAD_UPDATE_BACKGROUND)
    }

    companion object {
        const val SINGLE_TIMER = 0
        const val MULTIPLE_TIMERS = 1
        const val MULTIPLE_TIMERS_COMPACT = 2

        private const val PAYLOAD_UPDATE_BACKGROUND = "PAYLOAD_UPDATE_BACKGROUND"
        private const val PAYLOAD_UPDATE_STATE = "PAYLOAD_UPDATE_STATE"
        private const val PAYLOAD_UPDATE_SETTINGS = "PAYLOAD_UPDATE_SETTINGS"
    }
}
