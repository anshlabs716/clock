/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.content.res.Resources
import android.content.res.TypedArray
import android.text.TextUtils
import android.util.ArrayMap

import androidx.annotation.VisibleForTesting

import com.anshlabs.clock.R
import com.anshlabs.clock.utils.Utils

import java.util.ArrayList
import java.util.Collections
import java.util.Locale
import java.util.regex.Pattern

/**
 * This class encapsulates the transfer of data between {@link City} domain objects and their
 * permanent storage in {@link Resources} and {@link SharedPreferences}.
 */
internal class CityDAO private constructor() {

    companion object {

        /**
         * Regex to match numeric index values when parsing city names.
         */
        private val NUMERIC_INDEX_REGEX: Pattern = Pattern.compile("\\d+")

        /**
         * Key to a preference that stores the number of selected cities.
         */
        private const val NUMBER_OF_CITIES = "number_of_cities"

        /**
         * Prefix for a key to a preference that stores the id of a selected city.
         */
        private const val CITY_ID = "city_id_"

        /**
         * @param cityMap maps city ids to city instances
         * @return the list of city ids selected for display by the user
         */
        @JvmStatic
        internal fun getSelectedCities(prefs: SharedPreferences, cityMap: Map<String, City>): MutableList<City> {
            val size = prefs.getInt(NUMBER_OF_CITIES, 0)
            val selectedCities: MutableList<City> = ArrayList(size)

            for (i in 0 until size) {
                val id: String? = prefs.getString(CITY_ID + i, null)
                val city = if (id != null) cityMap[id] else null
                if (city != null) {
                    selectedCities.add(city)
                }
            }
            return selectedCities
        }

        /**
         * Saves the selected cities in the given order into {@link SharedPreferences}.
         * <p>
         * If the new list is shorter than the previously saved one, any excess
         * keys are removed to avoid leftover data.
         * <p>
         *
         * @param prefs  the {@link SharedPreferences} instance where cities are saved
         * @param cities the list of selected cities, in the desired order
         */
        @JvmStatic
        internal fun saveSelectedCitiesOrder(prefs: SharedPreferences, cities: List<City>) {
            val editor = prefs.edit()

            val oldSize = prefs.getInt(NUMBER_OF_CITIES, 0)
            val newSize = cities.size

            // Update the size
            editor.putInt(NUMBER_OF_CITIES, newSize)

            // Save cities
            for (i in 0 until newSize) {
                editor.putString(CITY_ID + i, cities[i].getId())
            }

            // Delete only old excess keys (if newSize < oldSize)
            for (i in newSize until oldSize) {
                editor.remove(CITY_ID + i)
            }

            editor.apply()
        }

        /**
         * @param cities the collection of cities selected for display by the user
         */
        @JvmStatic
        internal fun setSelectedCities(prefs: SharedPreferences, cities: Collection<City>) {
            val editor = prefs.edit()
            editor.putInt(NUMBER_OF_CITIES, cities.size)

            var count = 0
            for (city in cities) {
                editor.putString(CITY_ID + count, city.getId())
                count++
            }

            editor.apply()
        }

        /**
         * @return the domain of cities from which the user may choose a world clock
         * @noinspection resource
         */
        @SuppressLint("AppBundleLocaleChanges")
        @JvmStatic
        internal fun getCities(context: Context, prefs: SharedPreferences): Map<String, City> {
            val resources: Resources = Utils.getLocalizedContext(context, SettingsDAO.getLanguageCode(prefs)).getResources()
            val cityStrings: TypedArray = resources.obtainTypedArray(R.array.city_ids)

            // Create a forced context in English.
            val englishConfig = Configuration(context.getResources().getConfiguration())
            englishConfig.setLocale(Locale.ENGLISH)
            val englishContext = context.createConfigurationContext(englishConfig)
            val englishCityStrings: TypedArray = englishContext.getResources().obtainTypedArray(R.array.city_ids)

            val citiesCount = cityStrings.length()

            val cities: MutableMap<String, City> = ArrayMap(citiesCount)
            try {
                for (i in 0 until citiesCount) {
                    // Attempt to locate the resource id defining the city as a string.
                    val cityResourceId = cityStrings.getResourceId(i, 0)
                    if (cityResourceId == 0) {
                        val message = String.format(Locale.ENGLISH, "Unable to locate city resource id for index %d", i)
                        throw IllegalStateException(message)
                    }

                    val id = resources.getResourceEntryName(cityResourceId)
                    val cityString = cityStrings.getString(i)
                    val englishCityString = englishCityStrings.getString(i)

                    if (cityString == null || englishCityString == null) {
                        val message = String.format("Unable to locate city with id %s", id)
                        throw IllegalStateException(message)
                    }

                    // Attempt to parse the time zone from the city entry.
                    val cityParts = cityString.split("[|]".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
                    val englishCityParts = englishCityString.split("[|]".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()

                    if (cityParts.size != 2 || englishCityParts.size != 2) {
                        val message = String.format("Error parsing malformed city %s", cityString)
                        throw IllegalStateException(message)
                    }

                    val city = createCity(id, cityParts[0], englishCityParts[0], cityParts[1])
                    // Skip cities whose timezone cannot be resolved.
                    if (city != null) {
                        cities[id] = city
                    }
                }
            } finally {
                cityStrings.recycle()
                englishCityStrings.recycle()
            }

            return Collections.unmodifiableMap(cities)
        }

        /**
         * @param id                   unique identifier for city
         * @param formattedName        "[index string]=[name]" or "[index string]=[name]:[phonetic name]",
         *                             If [index string] is empty, use the first character of name as index,
         *                             If phonetic name is empty, use the name itself as phonetic name.
         * @param englishFormattedName Same as formattedName, but strictly in English for search matching.
         * @param tzId                 the string id of the timezone a given city is located in
         */
        @VisibleForTesting
        @JvmStatic
        internal fun createCity(id: String, formattedName: String, englishFormattedName: String, tzId: String): City? {
            val tz = java.util.TimeZone.getTimeZone(tzId)
            // If the time zone lookup fails, GMT is returned. No cities actually map to GMT.
            if ("GMT" == tz.getID()) {
                return null
            }

            val parts = formattedName.split("[=:]".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
            val name = parts[1]

            // Extract the English name.
            val englishParts = englishFormattedName.split("[=:]".toRegex()).dropLastWhile { it.isEmpty() }.toTypedArray()
            val englishName = englishParts[1]

            // Extract index string from input, use the first character of city name as the index string
            // if one is not explicitly provided.
            val indexString = if (TextUtils.isEmpty(parts[0]))
                name.substring(0, 1)
            else
                parts[0]
            val phoneticName = if (parts.size == 3) parts[2] else name

            val matcher = NUMERIC_INDEX_REGEX.matcher(indexString)
            val index = if (matcher.find()) matcher.group()!!.toInt() else -1

            return City(id, index, indexString, name, englishName, phoneticName, tz)
        }
    }
}
