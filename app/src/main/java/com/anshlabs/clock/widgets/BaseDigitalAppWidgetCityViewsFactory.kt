// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.widgets

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Resources
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService.RemoteViewsFactory
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID
import android.view.View.GONE
import android.view.View.VISIBLE
import androidx.core.util.TypedValueCompat.dpToPx
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_NOTE
import com.anshlabs.clock.utils.WidgetUtils.Companion.METHOD_SET_TIME_ZONE
import java.util.Calendar.DAY_OF_WEEK
import com.anshlabs.clock.R
import com.anshlabs.clock.data.City
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import java.util.ArrayList
import java.util.Calendar
import java.util.Collections
import java.util.Locale
import java.util.TimeZone

/**
 * Abstract base class for RemoteViewsFactory implementations used in digital clock widgets
 * to render a list of world cities with their respective local times and day indicators.
 *
 *
 * This class provides a reusable framework for generating RemoteViews for each item in the
 * widget's city list. It encapsulates common logic for layout inflation, view binding,
 * and color configuration, while allowing subclasses to define style-specific resources
 * and behaviors.
 *
 */
abstract class BaseDigitalAppWidgetCityViewsFactory(context: Context, intent: Intent) : RemoteViewsFactory {

    companion object {
        private val LOGGER = LogUtils.Logger("DgtlWdgtViewsFact")
    }

    protected abstract fun getLayoutId(): Int

    protected abstract fun getCityViewId(): Int

    protected abstract fun getLeftClockWithShadowId(): Int
    protected abstract fun getLeftClockForCustomColorId(): Int
    protected abstract fun getLeftClockNoShadowId(): Int
    protected abstract fun getLeftClockNoShadowForCustomColorId(): Int

    protected abstract fun getLeftCityNameWithShadowId(): Int
    protected abstract fun getLeftCityNameForCustomColorId(): Int
    protected abstract fun getLeftCityNameNoShadowId(): Int
    protected abstract fun getLeftCityNameNoShadowForCustomColorId(): Int

    protected abstract fun getLeftCityDayWithShadowId(): Int
    protected abstract fun getLeftCityDayForCustomColorId(): Int
    protected abstract fun getLeftCityDayNoShadowId(): Int
    protected abstract fun getLeftCityDayNoShadowForCustomColorId(): Int

    protected abstract fun getLeftCityNoteWithShadowId(): Int
    protected abstract fun getLeftCityNoteForCustomColorId(): Int
    protected abstract fun getLeftCityNoteNoShadowId(): Int
    protected abstract fun getLeftCityNoteNoShadowForCustomColorId(): Int

    protected abstract fun getRightClockWithShadowId(): Int
    protected abstract fun getRightClockForCustomColorId(): Int
    protected abstract fun getRightClockNoShadowId(): Int
    protected abstract fun getRightClockNoShadowForCustomColorId(): Int

    protected abstract fun getRightCityNameWithShadowId(): Int
    protected abstract fun getRightCityNameForCustomColorId(): Int
    protected abstract fun getRightCityNameNoShadowId(): Int
    protected abstract fun getRightCityNameNoShadowForCustomColorId(): Int

    protected abstract fun getRightCityDayWithShadowId(): Int
    protected abstract fun getRightCityDayForCustomColorId(): Int
    protected abstract fun getRightCityDayNoShadowId(): Int
    protected abstract fun getRightCityDayNoShadowForCustomColorId(): Int

    protected abstract fun getRightCityNoteWithShadowId(): Int
    protected abstract fun getRightCityNoteForCustomColorId(): Int
    protected abstract fun getRightCityNoteNoShadowId(): Int
    protected abstract fun getRightCityNoteNoShadowForCustomColorId(): Int

    protected abstract fun getCitySpacerId(): Int

    protected abstract fun isTextUppercaseDisplayed(prefs: SharedPreferences): Boolean
    protected abstract fun isTextShadowDisplayed(prefs: SharedPreferences): Boolean

    protected abstract fun isDefaultCityClockColor(prefs: SharedPreferences): Boolean
    protected abstract fun getCityClockColor(prefs: SharedPreferences): Int

    protected abstract fun isCityFlagEnabled(prefs: SharedPreferences): Boolean

    protected abstract fun isDefaultCityNameColor(prefs: SharedPreferences): Boolean
    protected abstract fun getCityNameColor(prefs: SharedPreferences): Int

    protected abstract fun isDefaultCityNoteColor(prefs: SharedPreferences): Boolean
    protected abstract fun getCityNoteColor(prefs: SharedPreferences): Int

    private val mFillInIntent = Intent()

    private val mContext: Context
    private val mLocalizedContext: Context
    private val mDataModel: DataModel
    private val mPrefs: SharedPreferences
    private val mDisplayMetrics: DisplayMetrics
    private val mLocale: Locale
    private val m12HourFontSize: Float
    private val m24HourFontSize: Float
    private val mCityAndDayFontSize: Float
    private val mWidgetId: Int
    private var mFontScale = 1f

    private var mHomeCity: City? = null
    private var mShowHomeClock = false
    private var mCities: List<City> = Collections.emptyList()

    init {
        mContext = context
        mDataModel = DataModel.getDataModel()
        mPrefs = getDefaultSharedPreferences(mContext)
        mLocalizedContext = Utils.getLocalizedContext(context, SettingsDAO.getLanguageCode(mPrefs))
        mLocale = Utils.getLocaleFromContext(mLocalizedContext)
        mDisplayMetrics = context.resources.displayMetrics
        mWidgetId = intent.getIntExtra(EXTRA_APPWIDGET_ID, INVALID_APPWIDGET_ID)
        val isTablet = ThemeUtils.isTablet()

        m12HourFontSize = dpToPx((if (isTablet) 52 else 32).toFloat(), mDisplayMetrics)
        m24HourFontSize = dpToPx((if (isTablet) 65 else 40).toFloat(), mDisplayMetrics)
        mCityAndDayFontSize = dpToPx((if (isTablet) 20 else 14).toFloat(), mDisplayMetrics)
    }

    override fun onCreate() {
        LOGGER.i("DigitalAppWidgetCityViewsFactory onCreate " + mWidgetId)
    }

    override fun onDestroy() {
        LOGGER.i("DigitalAppWidgetCityViewsFactory onDestroy " + mWidgetId)
    }

    /**
     *
     * Synchronized to ensure single-threaded reading/writing of mCities, mHomeCity and
     * mShowHomeClock.
     *
     *
     * {@inheritDoc}
     */
    @Synchronized
    override fun getCount(): Int {
        val homeClockCount = if (mShowHomeClock) 1 else 0
        val worldClockCount = mCities.size
        val totalClockCount = (homeClockCount + worldClockCount).toDouble()

        // number of clocks / 2 clocks per row
        return Math.ceil(totalClockCount / 2).toInt()
    }

    /**
     *
     * Synchronized to ensure single-threaded reading/writing of mCities, mHomeCity and
     * mShowHomeClock.
     *
     *
     * {@inheritDoc}
     */
    @Synchronized
    override fun getViewAt(position: Int): RemoteViews {
        val homeClockOffset = if (mShowHomeClock) -1 else 0
        val leftIndex = position * 2 + homeClockOffset
        val rightIndex = leftIndex + 1

        val left = if (leftIndex == -1) mHomeCity else
            (if (leftIndex < mCities.size) mCities[leftIndex] else null)
        val right = if (rightIndex < mCities.size) mCities[rightIndex] else null

        val rv = RemoteViews(mContext.packageName, getLayoutId())

        // Show the left clock if one exists.
        if (left != null) {
            update(rv, left, getLeftClockWithShadowId(), getLeftClockNoShadowId(),
                getLeftClockForCustomColorId(), getLeftClockNoShadowForCustomColorId(),
                getLeftCityNameWithShadowId(), getLeftCityNameNoShadowId(),
                getLeftCityNameForCustomColorId(), getLeftCityNameNoShadowForCustomColorId(),
                getLeftCityDayWithShadowId(), getLeftCityDayNoShadowId(),
                getLeftCityDayForCustomColorId(), getLeftCityDayNoShadowForCustomColorId(),
                getLeftCityNoteWithShadowId(), getLeftCityNoteNoShadowId(),
                getLeftCityNoteForCustomColorId(), getLeftCityNoteNoShadowForCustomColorId(),
                isDefaultCityClockColor(mPrefs), getCityClockColor(mPrefs),
                isDefaultCityNameColor(mPrefs), getCityNameColor(mPrefs),
                isDefaultCityNoteColor(mPrefs), getCityNoteColor(mPrefs), isCityFlagEnabled(mPrefs))
        } else {
            hide(rv, getLeftClockWithShadowId(), getLeftClockNoShadowId(),
                getLeftClockForCustomColorId(), getLeftClockNoShadowForCustomColorId(),
                getLeftCityNameWithShadowId(), getLeftCityNameNoShadowId(),
                getLeftCityNameForCustomColorId(), getLeftCityNameNoShadowForCustomColorId(),
                getLeftCityDayWithShadowId(), getLeftCityDayNoShadowId(),
                getLeftCityDayForCustomColorId(), getLeftCityDayNoShadowForCustomColorId(),
                getLeftCityNoteWithShadowId(), getLeftCityNoteNoShadowId(),
                getLeftCityNoteForCustomColorId(), getLeftCityNoteNoShadowForCustomColorId())
        }

        // Show the right clock if one exists.
        if (right != null) {
            update(rv, right, getRightClockWithShadowId(), getRightClockNoShadowId(),
                getRightClockForCustomColorId(), getRightClockNoShadowForCustomColorId(),
                getRightCityNameWithShadowId(), getRightCityNameNoShadowId(),
                getRightCityNameForCustomColorId(), getRightCityNameNoShadowForCustomColorId(),
                getRightCityDayWithShadowId(), getRightCityDayNoShadowId(),
                getRightCityDayForCustomColorId(), getRightCityDayNoShadowForCustomColorId(),
                getRightCityNoteWithShadowId(), getRightCityNoteNoShadowId(),
                getRightCityNoteForCustomColorId(), getRightCityNoteNoShadowForCustomColorId(),
                isDefaultCityClockColor(mPrefs), getCityClockColor(mPrefs),
                isDefaultCityNameColor(mPrefs), getCityNameColor(mPrefs),
                isDefaultCityNoteColor(mPrefs), getCityNoteColor(mPrefs), isCityFlagEnabled(mPrefs))
        } else {
            hide(rv, getRightClockWithShadowId(), getRightClockNoShadowId(),
                getRightClockForCustomColorId(), getRightClockNoShadowForCustomColorId(),
                getRightCityNameWithShadowId(), getRightCityNameNoShadowId(),
                getRightCityNameForCustomColorId(), getRightCityNameNoShadowForCustomColorId(),
                getRightCityDayWithShadowId(), getRightCityDayNoShadowId(),
                getRightCityDayForCustomColorId(), getRightCityDayNoShadowForCustomColorId(),
                getRightCityNoteWithShadowId(), getRightCityNoteNoShadowId(),
                getRightCityNoteForCustomColorId(), getRightCityNoteNoShadowForCustomColorId())
        }

        // Hide last spacer in last row; show for all others.
        val lastRow = position == count - 1
        rv.setViewVisibility(getCitySpacerId(), if (lastRow) GONE else VISIBLE)

        rv.setOnClickFillInIntent(getCityViewId(), mFillInIntent)
        return rv
    }

    override fun getItemId(position: Int): Long {
        return position.toLong()
    }

    override fun getLoadingView(): RemoteViews? {
        return null
    }

    override fun getViewTypeCount(): Int {
        return 1
    }

    override fun hasStableIds(): Boolean {
        return false
    }

    /**
     *
     * Synchronized to ensure single-threaded reading/writing of mCities, mHomeCity and
     * mShowHomeClock.
     *
     *
     * {@inheritDoc}
     */
    @Synchronized
    override fun onDataSetChanged() {
        // Fetch the data on the main Looper.
        val refreshRunnable = RefreshRunnable(mContext, mPrefs)
        mDataModel.run(refreshRunnable)

        // Store the data in local variables.
        mHomeCity = refreshRunnable.mHomeCity
        mCities = refreshRunnable.mCities!!
        mShowHomeClock = refreshRunnable.mShowHomeClock
        mFontScale = WidgetUtils.getScaleRatio(mContext, mDisplayMetrics, null, mWidgetId, mCities.size)
    }

    private fun update(rv: RemoteViews, city: City, clockWithShadowId: Int, clockNoShadowId: Int,
                       clockForCustomColorId: Int, clockNoShadowForCustomColorId: Int,
                       nameWithShadowId: Int, nameNoShadowId: Int,
                       nameForCustomColorId: Int, nameNoShadowForCustomColorId: Int,
                       dayWithShadowId: Int, dayNoShadowId: Int,
                       dayForCustomColorId: Int, dayNoShadowForCustomColorId: Int,
                       noteWithShadowId: Int, noteNoShadowId: Int,
                       noteForCustomColorId: Int, noteNoShadowForCustomColorId: Int,
                       useDefaultClockColor: Boolean, customClockColor: Int,
                       useDefaultCityNameColor: Boolean, customCityNameColor: Int,
                       useDefaultCityNoteColor: Boolean, customCityNoteColor: Int,
                       isCityFlagEnabled: Boolean) {

        val shadowEnabled = isTextShadowDisplayed(mPrefs)
        val isTextUppercase = isTextUppercaseDisplayed(mPrefs)
        val is24HourFormat = mDataModel.is24HourFormat()
        val fontSize = if (is24HourFormat) m24HourFontSize else m12HourFontSize

        // Selection of active and inactive IDs
        val clockId = if (useDefaultClockColor)
            (if (shadowEnabled) clockWithShadowId else clockNoShadowId)
        else
            (if (shadowEnabled) clockForCustomColorId else clockNoShadowForCustomColorId)
        val allClockIds = intArrayOf(clockWithShadowId, clockNoShadowId, clockForCustomColorId, clockNoShadowForCustomColorId)
        for (id in allClockIds) {
            rv.setViewVisibility(id, if (id == clockId) VISIBLE else GONE)
        }

        val labelId = if (useDefaultCityNameColor)
            (if (shadowEnabled) nameWithShadowId else nameNoShadowId)
        else
            (if (shadowEnabled) nameForCustomColorId else nameNoShadowForCustomColorId)
        val allLabelIds = intArrayOf(nameWithShadowId, nameNoShadowId, nameForCustomColorId, nameNoShadowForCustomColorId)
        for (id in allLabelIds) {
            rv.setViewVisibility(id, if (id == labelId) VISIBLE else GONE)
        }

        val dayId = if (useDefaultCityNameColor)
            (if (shadowEnabled) dayWithShadowId else dayNoShadowId)
        else
            (if (shadowEnabled) dayForCustomColorId else dayNoShadowForCustomColorId)
        val allDayIds = intArrayOf(dayWithShadowId, dayNoShadowId, dayForCustomColorId, dayNoShadowForCustomColorId)
        for (id in allDayIds) {
            rv.setViewVisibility(id, if (id == dayId) VISIBLE else GONE)
        }

        val noteId = if (useDefaultCityNoteColor)
            (if (shadowEnabled) noteWithShadowId else noteNoShadowId)
        else
            (if (shadowEnabled) noteForCustomColorId else noteNoShadowForCustomColorId)
        val allNoteIds = intArrayOf(noteWithShadowId, noteNoShadowId, noteForCustomColorId, noteNoShadowForCustomColorId)
        for (id in allNoteIds) {
            rv.setViewVisibility(id, if (id == noteId) VISIBLE else GONE)
        }

        // Time format
        WidgetUtils.applyClockFormat(rv, clockId, 0.4f, false)

        rv.setTextViewTextSize(clockId, TypedValue.COMPLEX_UNIT_PX, fontSize * mFontScale)
        rv.setString(clockId, METHOD_SET_TIME_ZONE, city.getTimeZone().id)
        if (!useDefaultClockColor) {
            rv.setTextColor(clockId, customClockColor)
        }

        val isRtl = Resources.getSystem().configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val bidiMarker = if (isRtl) "\u200F" else "\u200E"

        // City name
        var cityName = city.getName()
        if (isCityFlagEnabled) {
            cityName = bidiMarker + city.getCountryFlag() + " " + cityName
        }
        rv.setTextViewTextSize(labelId, TypedValue.COMPLEX_UNIT_PX, mCityAndDayFontSize * mFontScale)
        rv.setTextViewText(labelId, if (isTextUppercase) cityName.uppercase(mLocale) else cityName)
        if (!useDefaultCityNameColor) {
            rv.setTextColor(labelId, customCityNameColor)
        }

        // Compute if the city week day matches the weekday of the current timezone.
        val localCal = Calendar.getInstance(TimeZone.getDefault())
        val cityCal = Calendar.getInstance(city.getTimeZone())
        val displayDayOfWeek = localCal.get(DAY_OF_WEEK) != cityCal.get(DAY_OF_WEEK)

        // Bind the week day display.
        if (displayDayOfWeek) {
            val weekday = cityCal.getDisplayName(DAY_OF_WEEK, Calendar.SHORT, mLocale)
            val slashDay = bidiMarker + mLocalizedContext.getString(R.string.world_day_of_week_label, weekday)

            rv.setTextViewTextSize(dayId, TypedValue.COMPLEX_UNIT_PX, mCityAndDayFontSize * mFontScale)
            rv.setTextViewText(dayId, if (isTextUppercase) slashDay.uppercase(mLocale) else slashDay)
            if (!useDefaultCityNameColor) {
                rv.setTextColor(dayId, customCityNameColor)
            }
        }

        rv.setViewVisibility(dayId, if (displayDayOfWeek) VISIBLE else GONE)

        // Bind the city note
        val cityNote = mPrefs.getString(KEY_CITY_NOTE + city.getId(), null)
        val displayCityNote = cityNote != null && SettingsDAO.isCityNoteEnabled(mPrefs)

        if (displayCityNote) {
            rv.setTextViewTextSize(noteId, TypedValue.COMPLEX_UNIT_PX, mCityAndDayFontSize * mFontScale)
            rv.setTextViewText(noteId, if (isTextUppercase) cityNote!!.uppercase(mLocale) else cityNote)
            if (!useDefaultCityNoteColor) {
                rv.setTextColor(noteId, customCityNoteColor)
            }
        }

        rv.setViewVisibility(noteId, if (displayCityNote) VISIBLE else GONE)
    }

    private fun hide(clock: RemoteViews,
                     clockWithShadowId: Int, clockNoShadowId: Int,
                     clockForCustomColorId: Int, clockNoShadowForCustomColorId: Int,
                     nameWithShadowId: Int, nameNoShadowId: Int,
                     nameForCustomColorId: Int, nameNoShadowForCustomColorId: Int,
                     dayWithShadowId: Int, dayNoShadowId: Int,
                     dayForCustomColorId: Int, dayNoShadowForCustomColorId: Int,
                     noteWithShadowId: Int, noteNoShadowId: Int,
                     noteForCustomColorId: Int, noteNoShadowForCustomColorId: Int) {

        // Group all the IDs into an array to hide them all at once.
        val allIdsToHide = intArrayOf(
            clockWithShadowId, clockNoShadowId, clockForCustomColorId, clockNoShadowForCustomColorId,
            nameWithShadowId, nameNoShadowId, nameForCustomColorId, nameNoShadowForCustomColorId,
            dayWithShadowId, dayNoShadowId, dayForCustomColorId, dayNoShadowForCustomColorId,
            noteWithShadowId, noteNoShadowId, noteForCustomColorId, noteNoShadowForCustomColorId
        )

        for (id in allIdsToHide) {
            clock.setViewVisibility(id, GONE)
        }
    }

    /**
     * This Runnable fetches data for this factory on the main thread to ensure all DataModel reads
     * occur on the main thread.
     */
    private class RefreshRunnable(context: Context, prefs: SharedPreferences) : Runnable {

        private val mContext: Context
        private val mPrefs: SharedPreferences
        var mHomeCity: City? = null
        var mCities: List<City>? = null
        var mShowHomeClock = false

        init {
            this.mContext = context
            this.mPrefs = prefs
        }

        override fun run() {
            val dataModel = DataModel.getDataModel()
            mHomeCity = dataModel.getHomeCity()
            mCities = ArrayList(dataModel.getSelectedCities())
            mShowHomeClock = SettingsDAO.getShowHomeClock(mContext, mPrefs)
        }
    }
}
