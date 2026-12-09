/*
 * Copyright (C) 2012 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.clock

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.LayoutInflater
import android.view.View
import android.view.View.GONE
import android.view.View.INVISIBLE
import android.view.View.VISIBLE
import android.view.ViewGroup
import android.widget.ImageView

import androidx.core.util.TypedValueCompat.dpToPx
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.R
import com.anshlabs.clock.base.DeskClockFragment
import com.anshlabs.clock.data.City
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.ClockFragmentBinding
import com.anshlabs.clock.dialogfragment.LabelDialogFragment
import com.anshlabs.clock.settings.PreferencesDefaultValues.BLACK_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.SORT_CITIES_MANUALLY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_AUTO_HOME_CLOCK
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_DIGITAL_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_NAME_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_NOTE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_NOTE_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_TIME_DIFFERENCE_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CLOCK_DIAL
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CLOCK_DIAL_MATERIAL
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CLOCK_SECOND_HAND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CLOCK_STYLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DATE_AND_NEXT_ALARM_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_CLOCK_FONT_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_CLOCK_SECONDS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_NEXT_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_TEXT_UPPERCASE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_CITY_FLAG
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_CITY_NOTE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_HOME_TIME_ZONE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SORT_CITIES
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.uidata.UiDataModel.Tab.CLOCKS
import com.anshlabs.clock.uicomponents.AnalogClock
import com.anshlabs.clock.uicomponents.AutoSizingTextClock
import com.anshlabs.clock.uicomponents.CustomTooltip
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.AlarmUtils.Companion.ACTION_NEXT_ALARM_CHANGED_BY_CLOCK
import com.anshlabs.clock.utils.ClockUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.widgets.DigitalAppWidgetProvider
import com.anshlabs.clock.worldclock.CitySelectionActivity
import com.google.android.material.appbar.AppBarLayout

import java.util.Objects

/**
 * Fragment that shows the clock (analog or digital), the next alarm info and the world clock.
 */
class ClockFragment : DeskClockFragment(CLOCKS) {

    private var mBinding: ClockFragmentBinding? = null

    private var mDigitalClockFontPath: String? = null
    private var mDigitalClockTypeface: Typeface? = null
    private var mDigitalClockBoldTypeface: Typeface? = null

    // Updates dates in the UI on every quarter-hour.
    private val mQuarterHourUpdater: Runnable = QuarterHourRunnable()

    // Updates the UI in response to changes to the scheduled alarm.
    private var mAlarmChangeReceiver: BroadcastReceiver? = null
    private val mSettings = ClockSettings()
    private var mSelectedCities: List<City>? = null
    private var mIsDigitalClock = false
    private var mAreSettingsChanged = false
    private val mPrefListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key != null) {
            when (key) {
                KEY_CLOCK_STYLE, KEY_CLOCK_DIAL, KEY_CLOCK_DIAL_MATERIAL, KEY_ANALOG_CLOCK_SIZE, KEY_DISPLAY_CLOCK_SECONDS,
                KEY_CLOCK_SECOND_HAND, KEY_DISPLAY_NEXT_ALARM, KEY_DIGITAL_CLOCK_FONT, KEY_DIGITAL_CLOCK_FONT_SIZE,
                KEY_DISPLAY_TEXT_UPPERCASE, KEY_DATE_AND_NEXT_ALARM_SIZE, KEY_CITY_NAME_SIZE, KEY_CITY_TIME_DIFFERENCE_SIZE,
                KEY_CITY_NOTE_SIZE, KEY_CITY_DIGITAL_CLOCK_SIZE, KEY_CITY_ANALOG_CLOCK_SIZE, KEY_SORT_CITIES, KEY_ENABLE_CITY_FLAG,
                KEY_ENABLE_CITY_NOTE, KEY_AUTO_HOME_CLOCK, KEY_HOME_TIME_ZONE -> {

                    mAreSettingsChanged = true

                    if (isResumed) {
                        applySettingsChanges()
                    }
                }
            }
        }
    }

    private var mCityAdapter: SelectedCitiesAdapter? = null
    private var mItemTouchHelper: ItemTouchHelper? = null
    private var mTouchHelperCallback: CityItemTouchHelper? = null
    private var mDateFormat: String? = null
    private var mDateFormatForAccessibility: String? = null
    private var mIsFadeTransition = false
    private var mHasBlackAccentColor = false

    /**
     * The public no-arg constructor required by all fragments.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mDateFormat = getString(R.string.abbrev_wday_month_day_no_year)
        mDateFormatForAccessibility = getString(R.string.full_wday_month_day_no_year)
        mSelectedCities = getDataModel().getSelectedCities()
        mAlarmChangeReceiver = AlarmChangedBroadcastReceiver()

        refreshSettings()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        super.onCreateView(inflater, container, savedInstanceState)

        mBinding = ClockFragmentBinding.inflate(inflater, container, false)

        ClockUtils.applyBoldDateTypeface(mBinding!!.mainClockFrame.mainClockContainer, getGeneralBoldTypeface())
        ClockUtils.setClockIconTypeface(mBinding!!.mainClockFrame.mainClockContainer)
        AlarmUtils.applyBoldNextAlarmTypeface(mBinding!!.mainClockFrame.mainClockContainer, getGeneralBoldTypeface())

        mBinding!!.cityRecyclerView.setLayoutManager(LinearLayoutManager(requireContext()))

        mBinding!!.cityRecyclerView.addItemDecoration(CitySpacingItemDecoration(getDisplayMetrics(), isLandscape(), isTablet()))

        val isLandscapeTablet = isTablet() && isLandscape()
        val paddingPx = if (isLandscapeTablet) 0 else getFabClearancePx()

        ThemeUtils.applyFabPaddingToRecyclerView(requireContext(), mBinding!!.cityRecyclerView, paddingPx)

        setupAppBarScrollBehavior()

        // Schedule a runnable to update the date every quarter-hour.
        getUiDataModel().addQuarterHourCallback(mQuarterHourUpdater, 100L)

        return mBinding!!.getRoot()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        updateMainClock()

        mCityAdapter = SelectedCitiesAdapter(requireContext(), getDataModel(), mSelectedCities!!, getFontsConfig(), getScreenConfig(),
            getCardStyleConfig(), mSettings, mHasBlackAccentColor, SelectedCitiesAdapter.CityNoteProvider { cityId ->
                getPrefs().getString(KEY_CITY_NOTE + cityId, null)
            })

        mBinding!!.cityRecyclerView.setAdapter(mCityAdapter)

        getDataModel().addCityListener(mCityAdapter!!)

        mTouchHelperCallback = CityItemTouchHelper(mCityAdapter!!, mSettings.showHomeClock)
        mItemTouchHelper = ItemTouchHelper(mTouchHelperCallback!!)
        updateDragAndDrop()

        updateEmptyStateVisibility()

        getParentFragmentManager().setFragmentResultListener(LabelDialogFragment.REQUEST_CITY_NOTE, getViewLifecycleOwner(),
            { requestKey, bundle ->
                val cityId = bundle.getString(LabelDialogFragment.RESULT_CITY_ID)
                val note = bundle.getString(LabelDialogFragment.RESULT_CITY_NOTE)

                if (cityId != null && note != null) {
                    val editor = getPrefs().edit()
                    val key = KEY_CITY_NOTE + cityId

                    if (note.trim().isEmpty()) {
                        editor.remove(key)
                    } else {
                        editor.putString(key, note)
                    }
                    editor.apply()

                    WidgetUtils.updateWidget(requireContext(), DigitalAppWidgetProvider::class.java)
                    mCityAdapter!!.notifyCityNoteChanged(cityId)
                }
            })

        getPrefs().registerOnSharedPreferenceChangeListener(mPrefListener)
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onStart() {
        super.onStart()

        // Watch for system events that effect clock time or format.
        if (mAlarmChangeReceiver != null) {
            val filter = IntentFilter(ACTION_NEXT_ALARM_CHANGED_BY_CLOCK)
            if (SdkUtils.isAtLeastAndroid13()) {
                requireContext().registerReceiver(mAlarmChangeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                requireContext().registerReceiver(mAlarmChangeReceiver, filter)
            }
        }
    }

    override fun onResume() {
        super.onResume()

        val isSystem24Hour = getDataModel().is24HourFormat()

        if (mAreSettingsChanged || mSettings.is24HourFormat != isSystem24Hour) {
            applySettingsChanges()
        }

        updateEmptyStateVisibility()

        if (getView() != null) {
            getView()!!.post {
                if (!isAdded || mBinding == null) {
                    return@post
                }

                refreshAlarmAndDate()
            }
        }
    }

    override fun onStop() {
        super.onStop()

        if (mAlarmChangeReceiver != null) {
            requireContext().unregisterReceiver(mAlarmChangeReceiver)
        }
    }

    override fun onDestroyView() {
        getUiDataModel().removePeriodicCallback(mQuarterHourUpdater)
        getDataModel().removeCityListener(mCityAdapter!!)

        getPrefs().unregisterOnSharedPreferenceChangeListener(mPrefListener)

        mBinding!!.cityRecyclerView.setAdapter(null)

        mAreSettingsChanged = false

        mBinding = null

        super.onDestroyView()
    }

    override fun onFabClick() {
        val intent = Intent(requireContext(), CitySelectionActivity::class.java)

        ThemeUtils.startActivityWithTransition(requireContext(), intent, mIsFadeTransition)
    }

    override fun onUpdateFab(fab: ImageView) {
        fab.visibility = VISIBLE
        fab.setImageResource(R.drawable.ic_fab_public)
        fab.contentDescription = getString(R.string.label_cities)
        fab.setOnLongClickListener { v ->
            CustomTooltip.showAbove(v, getGeneralTypeface(), getDisplayMetrics(), fab.contentDescription.toString(), true)
            true
        }
    }

    override fun onUpdateFabButtons(left: ImageView, right: ImageView) {
        left.visibility = INVISIBLE
        right.visibility = INVISIBLE
    }

    override fun getFontsConfig(): UiConfig.Fonts {
        return UiConfig.Fonts(
            getGeneralTypeface(),
            getGeneralBoldTypeface(),
            null,
            null,
            getDigitalClockTypeface(),
            getDigitalClockBoldTypeface()
        )
    }

    private fun setupAppBarScrollBehavior() {
        if (!isPortrait()) {
            return
        }

        mBinding!!.cityRecyclerView.addOnLayoutChangeListener { v, left, top, right, bottom,
                                                               oldLeft, oldTop, oldRight, oldBottom ->
            v.post {
                if (mBinding == null || mBinding!!.clockAppBarLayout == null) {
                    return@post
                }

                val rawParams = mBinding!!.mainClockFrame.getRoot().getLayoutParams()

                if (rawParams is AppBarLayout.LayoutParams) {
                    val coordinatorHeight = mBinding!!.getRoot().getHeight()
                    val appBarHeight = mBinding!!.clockAppBarLayout!!.getHeight()
                    val stableAvailableHeight = coordinatorHeight - appBarHeight

                    val totalContentHeight = mBinding!!.cityRecyclerView.computeVerticalScrollRange()

                    val canScroll = totalContentHeight > stableAvailableHeight

                    val currentFlags = rawParams.getScrollFlags()
                    val targetFlags = if (canScroll)
                        (AppBarLayout.LayoutParams.SCROLL_FLAG_SCROLL or AppBarLayout.LayoutParams.SCROLL_FLAG_ENTER_ALWAYS)
                    else 0

                    if (currentFlags != targetFlags) {
                        rawParams.setScrollFlags(targetFlags)
                        mBinding!!.mainClockFrame.getRoot().setLayoutParams(rawParams)

                        if (!canScroll && mBinding!!.clockAppBarLayout != null) {
                            mBinding!!.clockAppBarLayout!!.setExpanded(true, true)
                        }
                    }
                }
            }
        }
    }

    private fun applySettingsChanges() {
        refreshSettings()

        updateMainClock()

        if (mCityAdapter != null) {
            mCityAdapter!!.updateConfiguration(requireContext(), mSettings, getFontsConfig(), getScreenConfig(), getCardStyleConfig())
        }

        if (mTouchHelperCallback != null) {
            mTouchHelperCallback!!.setShowHomeClock(mSettings.showHomeClock)
            updateDragAndDrop()
        }

        mAreSettingsChanged = false
    }

    private fun refreshSettings() {
        val newFontPath = SettingsDAO.getDigitalClockFont(getPrefs())

        if (!Objects.equals(mDigitalClockFontPath, newFontPath)) {
            mDigitalClockFontPath = newFontPath
            mDigitalClockTypeface = null
            mDigitalClockBoldTypeface = null
        }

        mIsFadeTransition = SettingsDAO.isFadeTransitionsEnabled(getPrefs())
        mHasBlackAccentColor = SettingsDAO.getAccentColor(getPrefs()).equals(BLACK_ACCENT_COLOR)

        mSettings.clockStyle = SettingsDAO.getClockStyle(getPrefs())
        mSettings.is24HourFormat = getDataModel().is24HourFormat()
        mSettings.showSeconds = SettingsDAO.areClockSecondsDisplayed(getPrefs())
        mSettings.isNextAlarmDisplayed = SettingsDAO.isNextAlarmDisplayed(getPrefs())
        mSettings.isTextUppercase = SettingsDAO.isTextUppercaseDisplayed(getPrefs())
        mSettings.digitalClockFontSize = SettingsDAO.getDigitalClockFontSize(getPrefs())
        mSettings.clockDial = SettingsDAO.getClockDial(getPrefs())
        mSettings.clockDialMaterial = SettingsDAO.getClockDialMaterial(getPrefs())
        mSettings.clockSecondHand = SettingsDAO.getClockSecondHand(getPrefs())

        mSettings.activeAccentColor = ThemeUtils.getActiveAccentColor(
            requireContext(),
            SettingsDAO.isAutoNightAccentColorEnabled(getPrefs()),
            SettingsDAO.getNightAccentColor(getPrefs()),
            SettingsDAO.getAccentColor(getPrefs())
        )

        mSettings.analogClockSizePercent = SettingsDAO.getAnalogClockSize(getPrefs())
        mSettings.dateSize = SettingsDAO.getDateSize(getPrefs())
        mSettings.cityNameSize = SettingsDAO.getCityNameSize(getPrefs())
        mSettings.cityTimeDifferenceSize = SettingsDAO.getCityTimeDifferenceSize(getPrefs())
        mSettings.cityNoteSize = SettingsDAO.getCityNoteSize(getPrefs())
        mSettings.cityDigitalClockSize = SettingsDAO.getCityDigitalClockSize(getPrefs())
        mSettings.cityAnalogClockSize = SettingsDAO.getCityAnalogClockSize(getPrefs())
        mSettings.showHomeClock = SettingsDAO.getShowHomeClock(requireContext(), getPrefs())
        mSettings.isCityFlagEnabled = SettingsDAO.isCityFlagEnabled(getPrefs())
        mSettings.isCityNoteEnabled = SettingsDAO.isCityNoteEnabled(getPrefs())
        mSettings.citySorting = SettingsDAO.getCitySorting(getPrefs())

        mIsDigitalClock = mSettings.clockStyle == DataModel.ClockStyle.DIGITAL
    }

    /**
     * Lazy loading for the digital clock font.
     *
     * @return the digital clock font.
     */
    private fun getDigitalClockTypeface(): Typeface {
        if (mDigitalClockTypeface == null) {
            mDigitalClockTypeface = ThemeUtils.loadFont(mDigitalClockFontPath) ?: Typeface.DEFAULT
        }
        return mDigitalClockTypeface!!
    }

    /**
     * Lazy loading for the bold digital clock font.
     *
     * @return the bold digital clock font.
     */
    private fun getDigitalClockBoldTypeface(): Typeface {
        if (mDigitalClockBoldTypeface == null) {
            mDigitalClockBoldTypeface = ThemeUtils.boldTypeface(mDigitalClockFontPath)
        }
        return mDigitalClockBoldTypeface!!
    }

    private fun updateMainClock() {
        if (mBinding == null) {
            return
        }

        val analogClock: AnalogClock = mBinding!!.mainClockFrame.analogClock

        analogClock.configure(
            mSettings.clockStyle!!,
            mSettings.clockDial!!,
            mSettings.clockDialMaterial!!,
            mSettings.clockSecondHand!!,
            mSettings.activeAccentColor!!,
            0,
            0,
            false
        )

        val digitalClock: AutoSizingTextClock = mBinding!!.mainClockFrame.digitalClock

        ClockUtils.setClockStyle(mSettings.clockStyle!!, digitalClock, analogClock)

        if (mIsDigitalClock) {
            digitalClock.setTypeface(getDigitalClockTypeface())
            ClockUtils.setDigitalClockTimeFormat(
                digitalClock, mSettings.showSeconds, 0.4f, getDigitalClockBoldTypeface(), "sans-serif", Typeface.BOLD, false)
            digitalClock.applyUserPreferredTextSizeSp(mSettings.digitalClockFontSize.toFloat())
        } else {
            ClockUtils.adjustAnalogClockSize(
                analogClock,
                getDisplayMetrics(),
                mSettings.analogClockSizePercent.toFloat(),
                false,
                isTablet(),
                isLandscape()
            )

            ClockUtils.setAnalogClockSecondsEnabled(mSettings.clockStyle!!, analogClock, mSettings.showSeconds)
        }

        refreshAlarmAndDate()
    }

    /**
     * Refresh the next alarm and date.
     * The date format automatically expands when the next alarm is hidden or unavailable.
     */
    private fun refreshAlarmAndDate() {
        if (mBinding == null) {
            return
        }

        var isAlarmVisible = false

        if (mSettings.isNextAlarmDisplayed) {
            isAlarmVisible = AlarmUtils.refreshAlarm(
                mBinding!!.mainClockFrame.mainClockContainer, mSettings.dateSize, mSettings.isTextUppercase, false, false, false)
        } else {
            mBinding!!.mainClockFrame.dateAndNextAlarmTime.alarmInfoGroup.setVisibility(GONE)
        }

        val datePattern = if (isAlarmVisible) mDateFormat else mDateFormatForAccessibility

        ClockUtils.updateDate(
            datePattern!!,
            mDateFormatForAccessibility!!,
            mBinding!!.mainClockFrame.mainClockContainer,
            mSettings.dateSize,
            mSettings.isTextUppercase
        )
    }

    private fun updateEmptyStateVisibility() {
        if (mBinding == null || mCityAdapter == null) {
            return
        }

        val isEmpty = !mSettings.showHomeClock && mCityAdapter!!.getCities().isEmpty()

        if (mBinding!!.citiesEmptyView != null) {
            mBinding!!.citiesEmptyView!!.setVisibility(if (isEmpty) VISIBLE else GONE)
        } else if (mBinding!!.emptyCityViewRightPanel != null) {
            mBinding!!.emptyCityViewRightPanel!!.setVisibility(if (isEmpty) VISIBLE else GONE)
        }
    }

    private fun updateDragAndDrop() {
        if (mSettings.citySorting.equals(SORT_CITIES_MANUALLY)) {
            mItemTouchHelper!!.attachToRecyclerView(mBinding!!.cityRecyclerView)
        } else {
            mItemTouchHelper!!.attachToRecyclerView(null)
        }
    }

    /**
     * A custom [RecyclerView.ItemDecoration] that applies dynamic spacing
     * to the list of world cities.
     *
     *
     * It calculates and sets specific margins based on the device's orientation
     * (portrait/landscape) and screen type (phone/tablet). It also ensures proper
     * bottom spacing for the last item in the list, while intentionally ignoring
     * the main home clock at the top.
     */
    private class CitySpacingItemDecoration(displayMetrics: DisplayMetrics, isLandscape: Boolean, isTablet: Boolean) :
        RecyclerView.ItemDecoration() {

        private val sideMargin: Int = dpToPx(10f, displayMetrics).toInt()
        private val bottomMargin: Int = dpToPx(10f, displayMetrics).toInt()
        private val spacing: Int = dpToPx(2f, displayMetrics).toInt()
        private val isLandscape: Boolean = isLandscape
        private val isTablet: Boolean = isTablet

        override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView,
                                    state: RecyclerView.State) {

            val position = parent.getChildAdapterPosition(view)
            val adapter = parent.getAdapter()

            if (position == RecyclerView.NO_POSITION || adapter == null) {
                return
            }

            // Side margins
            outRect.left = sideMargin
            outRect.right = sideMargin

            val itemCount = adapter.getItemCount()

            if (position == itemCount - 1) {
                // Bottom margin for the very last city
                outRect.bottom = if (isLandscape || isTablet) bottomMargin else 0
            } else {
                // Bottom margin if it is a city in the middle of the list
                outRect.bottom = if (itemCount > 1) spacing else 0
            }
        }
    }

    /**
     * This runnable executes at every quarter-hour (e.g. 1:00, 1:15, 1:30, 1:45, etc...) and
     * updates the dates displayed within the UI. Quarter-hour increments were chosen to accommodate
     * the "weirdest" timezones (e.g. Nepal is UTC/GMT +05:45).
     */
    private inner class QuarterHourRunnable : Runnable {
        override fun run() {
            val itemCount = mCityAdapter!!.getItemCount()
            if (itemCount > 0) {
                mCityAdapter!!.notifyItemRangeChanged(0, itemCount)
            }
        }
    }

    /**
     * Update the display of the scheduled alarm as it changes.
     */
    private inner class AlarmChangedBroadcastReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshAlarmAndDate()
        }
    }
}
