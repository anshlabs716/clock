/*
 * Copyright (C) 2012 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.clock

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.ViewGroup

import androidx.core.util.TypedValueCompat.dpToPx
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.data.City
import com.anshlabs.clock.data.CityListener
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.databinding.WorldClockItemBinding
import com.anshlabs.clock.settings.PreferencesDefaultValues.SORT_CITIES_MANUALLY
import com.anshlabs.clock.uicomponents.ItemTouchHelperContract
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.ThemeUtils

import java.util.ArrayList
import java.util.Collections

/**
 * This adapter lists all the selected world clocks. Optionally, it also includes a clock at
 * the top for the home timezone if:
 *
 *  * "Automatic home clock" is turned on in settings;
 *  * The current time at home does not match the current time in the timezone of the current location.
 *
 * If the phone is in portrait mode it will also include the main clock at the top.
 */
class SelectedCitiesAdapter(context: Context, dataModel: DataModel, cities: List<City>,
                            fonts: UiConfig.Fonts, screen: UiConfig.Screen, cardStyle: UiConfig.CardStyle,
                            clockSettings: ClockSettings, hasBlackAccentColor: Boolean,
                            noteProvider: CityNoteProvider) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>(), CityListener, ItemTouchHelperContract {

    private val mDataModel: DataModel = dataModel
    private val mNoteProvider: CityNoteProvider = noteProvider
    private var mFonts: UiConfig.Fonts = fonts
    private val mScreen: UiConfig.Screen = screen
    private var mSettings: ClockSettings = clockSettings
    private val mCities: MutableList<City> = ArrayList(cities)
    private val mHasBlackAccentColor: Boolean = hasBlackAccentColor
    private var mWasShowingHomeClock: Boolean = clockSettings.showHomeClock

    private var mBgSingle: Drawable.ConstantState? = null
    private var mBgTop: Drawable.ConstantState? = null
    private var mBgMiddle: Drawable.ConstantState? = null
    private var mBgBottom: Drawable.ConstantState? = null

    init {
        calculateBackgrounds(context, screen, cardStyle)
    }

    fun getFonts(): UiConfig.Fonts {
        return mFonts
    }

    fun getScreen(): UiConfig.Screen {
        return mScreen
    }

    fun getSettings(): ClockSettings {
        return mSettings
    }

    fun getNoteProvider(): CityNoteProvider {
        return mNoteProvider
    }

    fun hasBlackAccentColor(): Boolean {
        return mHasBlackAccentColor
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

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val binding = WorldClockItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false)

        return CityViewHolder(binding, this)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: List<Any>) {
        if (!payloads.isEmpty() && holder is CityViewHolder) {

            if (payloads.contains(PAYLOAD_UPDATE_SETTINGS)) {
                holder.applySettings()

                holder.bind(getCity(position))
            } else if (payloads.contains(PAYLOAD_UPDATE_BACKGROUND)) {
                holder.updateBackground()
            }
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val cityHolder = holder as CityViewHolder

        cityHolder.applySettings()

        cityHolder.bind(getCity(position))
    }

    override fun getItemCount(): Int {
        val homeClockCount = if (mSettings.showHomeClock) 1 else 0
        val worldClockCount = getCities().size
        return homeClockCount + worldClockCount
    }

    override fun onRowMoved(fromPosition: Int, toPosition: Int) {
        val offset = if (mSettings.showHomeClock) 1 else 0

        if (fromPosition < toPosition) {
            for (i in fromPosition until toPosition) {
                Collections.swap(mCities, i - offset, (i + 1) - offset)
            }
        } else {
            for (i in fromPosition downTo toPosition + 1) {
                Collections.swap(mCities, i - offset, (i - 1) - offset)
            }
        }

        notifyItemMoved(fromPosition, toPosition)

        val worldClockCount = getItemCount() - offset
        notifyItemRangeChanged(offset, worldClockCount, PAYLOAD_UPDATE_BACKGROUND)
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun citiesChanged() {
        val newCities = mDataModel.getSelectedCities()

        if (mCities != newCities) {
            mCities.clear()
            mCities.addAll(newCities)
        }

        notifyDataSetChanged()
    }

    override fun onRowSelected(viewHolder: RecyclerView.ViewHolder) {
        // Draw a shadow under the city card when it's dragging
        viewHolder.itemView.translationZ = dpToPx(6f, mScreen.metrics)
    }

    override fun onRowClear(viewHolder: RecyclerView.ViewHolder) {
        // Remove the shadow under the city card when the drag is complete.
        viewHolder.itemView.translationZ = 0f
    }

    override fun onRowSaved() {
        mDataModel.updateSelectedCitiesOrder(mCities)
    }

    fun getCity(position: Int): City {
        if (mSettings.showHomeClock && position == 0) {
            return getHomeCity()
        } else {
            val positionAdjuster = if (mSettings.showHomeClock) 1 else 0
            return getCities()[position - positionAdjuster]
        }
    }

    private fun getHomeCity(): City {
        return mDataModel.getHomeCity()
    }

    fun getCities(): List<City> {
        return mCities
    }

    private fun getCityPositionById(cityId: String): Int {
        if (mSettings.showHomeClock) {
            val homeCity = getHomeCity()
            if (homeCity.getId().equals(cityId)) {
                return 0
            }
        }

        val positionAdjuster = if (mSettings.showHomeClock) 1 else 0

        for (i in mCities.indices) {
            if (mCities[i].getId().equals(cityId)) {
                return i + positionAdjuster
            }
        }

        return RecyclerView.NO_POSITION
    }

    @SuppressLint("NotifyDataSetChanged")
    fun updateConfiguration(context: Context, settings: ClockSettings, fonts: UiConfig.Fonts,
                            screen: UiConfig.Screen, cardStyle: UiConfig.CardStyle) {

        val layoutChanged = mWasShowingHomeClock != settings.showHomeClock

        mWasShowingHomeClock = settings.showHomeClock

        mSettings = settings
        mFonts = fonts
        calculateBackgrounds(context, screen, cardStyle)

        if (getItemCount() == 0) {
            return
        }

        if (layoutChanged) {
            notifyDataSetChanged()
        } else {
            notifyItemRangeChanged(0, getItemCount(), PAYLOAD_UPDATE_SETTINGS)
        }
    }

    private fun calculateBackgrounds(context: Context, screen: UiConfig.Screen, cardStyle: UiConfig.CardStyle) {
        val enableRipple = mSettings.isCityNoteEnabled || SORT_CITIES_MANUALLY.equals(mSettings.citySorting)

        mBgSingle = createCardState(context, screen, cardStyle, 0, 1, enableRipple)
        // position=0, totalCount=3 -> Top
        mBgTop = createCardState(context, screen, cardStyle, 0, 3, enableRipple)
        // position=1, totalCount=3 -> Middle
        mBgMiddle = createCardState(context, screen, cardStyle, 1, 3, enableRipple)
        // position=2, totalCount=3 -> Bottom
        mBgBottom = createCardState(context, screen, cardStyle, 2, 3, enableRipple)
    }

    private fun createCardState(context: Context, screen: UiConfig.Screen,
                                cardStyle: UiConfig.CardStyle, position: Int, totalCount: Int,
                                enableRipple: Boolean): Drawable.ConstantState? {

        var background: Drawable = ThemeUtils.expressiveCardBackground(
            context, screen.metrics, cardStyle.isBackgroundDisplayed,
            cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode, position, totalCount
        )

        if (enableRipple) {
            background = ThemeUtils.rippleDrawable(context, background)
        }

        return background.constantState
    }

    fun notifyCityNoteChanged(cityId: String) {
        val position = getCityPositionById(cityId)
        if (position != RecyclerView.NO_POSITION) {
            notifyItemChanged(position)
        }
    }

    fun interface CityNoteProvider {
        fun getNote(cityId: String): String?
    }

    companion object {
        private const val PAYLOAD_UPDATE_BACKGROUND = "PAYLOAD_UPDATE_BACKGROUND"
        private const val PAYLOAD_UPDATE_SETTINGS = "PAYLOAD_UPDATE_SETTINGS"
    }
}
