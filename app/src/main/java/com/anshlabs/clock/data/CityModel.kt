/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.util.ArraySet

import androidx.appcompat.app.AppCompatDelegate

import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel.CitySort
import com.anshlabs.clock.settings.PreferencesDefaultValues
import com.anshlabs.clock.settings.PreferencesKeys
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.widgets.DigitalAppWidgetProvider

import java.util.ArrayList
import java.util.Collections
import java.util.Comparator
import java.util.Locale
import java.util.TimeZone

/**
 * All {@link City} data is accessed via this model.
 */
internal class CityModel @SuppressLint("UnspecifiedRegisterReceiverFlag") internal constructor(context: Context, prefs: SharedPreferences) {

    private val mContext: Context = context.applicationContext

    private val mPrefs: SharedPreferences = prefs

    /**
     * Retain a hard reference to the shared preference observer to prevent it from being garbage
     * collected. See {@link SharedPreferences#registerOnSharedPreferenceChangeListener} for detail.
     */
    @SuppressWarnings("FieldCanBeLocal")
    private val mPreferenceListener: OnSharedPreferenceChangeListener = PreferenceListener()

    /**
     * Clears data structures containing data that is locale-sensitive.
     */
    @SuppressWarnings("FieldCanBeLocal")
    private val mLocaleChangedReceiver: BroadcastReceiver = LocaleChangedReceiver()

    /**
     * List of listeners to invoke upon world city list change
     */
    private val mCityListeners: MutableList<CityListener> = ArrayList()

    /**
     * Maps city ID to city instance.
     */
    private var mCityMap: Map<String, City>? = null

    /**
     * List of city instances in display order.
     */
    private var mAllCities: List<City>? = null

    /**
     * List of selected city instances in display order.
     */
    private var mSelectedCities: List<City>? = null

    /**
     * List of unselected city instances in display order.
     */
    private var mUnselectedCities: List<City>? = null

    /**
     * A city instance representing the home timezone of the user.
     */
    private var mHomeCity: City? = null

    /**
     * The last known language tag.
     * Used to detect locale changes and invalidate the cached city data.
     */
    private var mCachedLocaleTag: String? = null

    init {
        // Clear caches affected by locale when locale changes.
        val localeBroadcastFilter = IntentFilter()
        localeBroadcastFilter.addAction(Intent.ACTION_LOCALE_CHANGED)

        if (SdkUtils.isAtLeastAndroid13()) {
            localeBroadcastFilter.addAction(Intent.ACTION_APPLICATION_LOCALE_CHANGED)
        }

        if (SdkUtils.isAtLeastAndroid13()) {
            mContext.registerReceiver(mLocaleChangedReceiver, localeBroadcastFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            mContext.registerReceiver(mLocaleChangedReceiver, localeBroadcastFilter)
        }

        // Clear caches affected by preferences when preferences change.
        prefs.registerOnSharedPreferenceChangeListener(mPreferenceListener)
    }

    internal fun addCityListener(cityListener: CityListener) {
        mCityListeners.add(cityListener)
    }

    internal fun removeCityListener(cityListener: CityListener) {
        mCityListeners.remove(cityListener)
    }

    /**
     * @return a list of all cities in their display order
     */
    internal fun getAllCities(): List<City> {
        checkLocaleCache()

        if (mAllCities == null) {
            // Create a set of selections to identify the unselected cities.
            val selected: MutableList<City> = ArrayList(getSelectedCities())

            // Sort the selected cities alphabetically by name.
            Collections.sort(selected, City.NameComparator())

            // Combine selected and unselected cities into a single list.
            val allCities: MutableList<City> = ArrayList(getCityMap().size)
            allCities.addAll(selected)
            allCities.addAll(getUnselectedCities())
            mAllCities = Collections.unmodifiableList(allCities)
        }

        return mAllCities!!
    }

    /**
     * @return a city representing the user's home timezone
     */
    internal fun getHomeCity(): City {
        if (mHomeCity == null) {
            val name = Utils.getLocalizedContext(mContext, SettingsDAO.getLanguageCode(mPrefs)).getString(R.string.home_label)
            val timeZone = SettingsDAO.getHomeTimeZone(mContext, mPrefs, TimeZone.getDefault())
            mHomeCity = City(City.HOME_CITY_ID, -1, null, name, name, name, timeZone)
        }

        return mHomeCity!!
    }

    /**
     * @return a list of cities not selected for display
     */
    internal fun getUnselectedCities(): List<City> {
        checkLocaleCache()

        if (mUnselectedCities == null) {
            // Create a set of selections to identify the unselected cities.
            val selected: MutableList<City> = ArrayList(getSelectedCities())
            val selectedSet: Set<City> = newArraySet(selected)

            val all: Collection<City> = getCityMap().values
            val unselected: MutableList<City> = ArrayList(all.size - selectedSet.size)
            for (city in all) {
                if (!selectedSet.contains(city)) {
                    unselected.add(city)
                }
            }

            // Sort the unselected cities according to the user's preferred sort.
            Collections.sort(unselected, getCitySortComparator())
            mUnselectedCities = Collections.unmodifiableList(unselected)
        }

        return mUnselectedCities!!
    }

    /**
     * @return a list of cities selected for display
     */
    internal fun getSelectedCities(): List<City> {
        checkLocaleCache()

        if (mSelectedCities == null) {
            val selectedCities: MutableList<City> = CityDAO.getSelectedCities(mPrefs, getCityMap())

            val citySorting = SettingsDAO.getCitySorting(mPrefs)

            val comparator: Comparator<City>? = when (citySorting) {
                PreferencesDefaultValues.SORT_CITIES_BY_DESCENDING_TIME_ZONE -> Collections.reverseOrder(City.UtcOffsetComparator())
                PreferencesDefaultValues.SORT_CITIES_BY_NAME -> City.NameComparator()
                PreferencesDefaultValues.SORT_CITIES_MANUALLY -> null // Don't sort
                else -> City.UtcOffsetComparator()
            }

            if (comparator != null) {
                Collections.sort(selectedCities, comparator)
            }

            mSelectedCities = Collections.unmodifiableList(selectedCities)
        }

        return mSelectedCities!!
    }

    /**
     * @param cities the new collection of cities selected for display by the user
     */
    internal fun setSelectedCities(cities: Collection<City>) {
        CityDAO.setSelectedCities(mPrefs, cities)

        // Clear caches affected by this update.
        mAllCities = null
        mSelectedCities = null
        mUnselectedCities = null

        // Broadcast the change to the selected cities for the benefit of widgets.
        fireCitiesChanged()
    }

    /**
     * Updates the order of selected cities and persists it to SharedPreferences.
     *
     * @param newOrder the new list of selected cities, in the desired order
     */
    internal fun updateSelectedCitiesOrder(newOrder: List<City>) {
        CityDAO.saveSelectedCitiesOrder(mPrefs, newOrder)

        // Clean cache to force a clean reload
        mSelectedCities = null

        fireCitiesChanged()
    }

    /**
     * @return a comparator used to locate index positions
     */
    internal fun getCityIndexComparator(): Comparator<City> {
        val citySort = SettingsDAO.getCitySort(mPrefs)
        if (citySort == CitySort.NAME) {
            return City.NameIndexComparator()
        } else if (citySort == CitySort.UTC_OFFSET) {
            return City.UtcOffsetIndexComparator()
        }
        throw IllegalStateException("unexpected city sort: $citySort")
    }

    /**
     * Adjust the order in which cities are sorted.
     */
    internal fun toggleCitySort() {
        SettingsDAO.toggleCitySort(mPrefs)

        // Clear caches affected by this update.
        mAllCities = null
        mUnselectedCities = null
    }

    private fun getCityMap(): Map<String, City> {
        checkLocaleCache()

        if (mCityMap == null) {
            mCityMap = CityDAO.getCities(mContext, mPrefs)
        }

        return mCityMap!!
    }

    private fun getCitySortComparator(): Comparator<City> {
        val citySort = SettingsDAO.getCitySort(mPrefs)
        if (citySort == CitySort.NAME) {
            return City.NameComparator()
        } else if (citySort == CitySort.UTC_OFFSET) {
            return City.UtcOffsetComparator()
        }
        throw IllegalStateException("unexpected city sort: $citySort")
    }

    /**
     * Checks if the application locale has changed before returning cached data.
     *
     * <p>While Android 13+ handles locale changes via {@code ACTION_APPLICATION_LOCALE_CHANGED} in a BroadcastReceiver,
     * that broadcast is asynchronous. This method provides a synchronous fallback to prevent race conditions during
     * Activity recreation, and serves as the primary cache invalidation mechanism for Android 12 and below.</p>
     */
    private fun checkLocaleCache() {
        var currentTag = AppCompatDelegate.getApplicationLocales().toLanguageTags()

        if (currentTag.isEmpty()) {
            currentTag = Locale.getDefault().toLanguageTag()
        }

        if (mCachedLocaleTag == null) {
            mCachedLocaleTag = currentTag
        } else if (mCachedLocaleTag != currentTag) {
            mCachedLocaleTag = currentTag
            mCityMap = null
            mHomeCity = null
            mAllCities = null
            mSelectedCities = null
            mUnselectedCities = null
        }
    }

    /**
     * Notifies all registered {@link CityListener} instances that the list of
     * selected cities has changed.
     *
     * <p>Also updates the list of cities in digital widgets.</p>
     */
    private fun fireCitiesChanged() {
        WidgetUtils.updateWidget(mContext, DigitalAppWidgetProvider::class.java)

        for (listener in mCityListeners) {
            listener.citiesChanged()
        }
    }

    /**
     * Cached information that is locale-sensitive must be cleared in response to locale changes.
     */
    private inner class LocaleChangedReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            mCityMap = null
            mHomeCity = null
            mAllCities = null
            mSelectedCities = null
            mUnselectedCities = null

            fireCitiesChanged()
        }
    }

    /**
     * This receiver is notified when shared preferences change. Cached information built on
     * preferences must be cleared.
     */
    private inner class PreferenceListener : OnSharedPreferenceChangeListener {
        override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) {
            if (key != null) {
                when (key) {
                    PreferencesKeys.KEY_LANGUAGE_CODE -> {
                        mCityMap = null
                        mHomeCity = null
                        mAllCities = null
                        mSelectedCities = null
                        mUnselectedCities = null
                        fireCitiesChanged()
                    }
                    PreferencesKeys.KEY_HOME_TIME_ZONE, PreferencesKeys.KEY_AUTO_HOME_CLOCK -> {
                        if (key == PreferencesKeys.KEY_HOME_TIME_ZONE) {
                            mHomeCity = null
                        }
                        fireCitiesChanged()
                    }
                    PreferencesKeys.KEY_SORT_CITIES -> {
                        mSelectedCities = null
                        fireCitiesChanged()
                    }
                }
            }
        }
    }

    companion object {

        /**
         * Creates a new instance of {@link ArraySet} containing all the elements of the provided collection.
         */
        @JvmStatic
        fun <E> newArraySet(collection: Collection<E>): ArraySet<E> {
            val arraySet = ArraySet<E>(collection.size)
            arraySet.addAll(collection)
            return arraySet
        }
    }
}
