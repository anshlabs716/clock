/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import com.anshlabs.clock.utils.Utils

import java.text.Collator
import java.util.Comparator
import java.util.Locale
import java.util.Objects
import java.util.TimeZone

/**
 * A read-only domain object representing a city of the world and associated time information. It
 * also contains static comparators that can be instantiated to order cities in common sort orders.
 */
class City internal constructor(id: String, index: Int, indexString: String?, name: String, englishName: String,
                                phoneticName: String, tz: TimeZone) {

    /**
     * A unique identifier for the city.
     */
    private val mId: String = id

    /**
     * An optional numeric index used to order cities for display; -1 if no such index exists.
     */
    private val mIndex: Int = index

    /**
     * An index string used to order cities for display.
     */
    private val mIndexString: String? = indexString

    /**
     * The display name of the city.
     */
    private val mName: String = name

    /**
     * The English city name.
     */
    private val mEnglishName: String = englishName

    /**
     * The phonetic name of the city used to order cities for display.
     */
    private val mPhoneticName: String = phoneticName

    /**
     * The TimeZone corresponding to the city.
     */
    private val mTimeZone: TimeZone = tz

    /**
     * A cached upper case form of the {@link #mName} used in case-insensitive name comparisons.
     */
    private var mNameUpperCase: String? = null

    /**
     * A cached upper case form of the {@link #mName} used in case-insensitive name comparisons
     * which ignore {@code Utils.removeSpecialCharacters(String)} special characters.
     */
    private var mNameUpperCaseNoSpecialCharacters: String? = null

    /**
     * A cached upper case form of the {@link #mEnglishName} used in case-insensitive name comparisons.
     */
    private var mEnglishNameUpperCase: String? = null

    /**
     * A cached upper case form of the {@link #mEnglishName} used in case-insensitive name comparisons
     * which ignore {@code Utils.removeSpecialCharacters(String)} special characters.
     */
    private var mEnglishNameUpperCaseNoSpecialCharacters: String? = null

    /**
     * A cached country flag emoji.
     */
    private var mCountryFlag: String? = null

    fun getId(): String {
        return mId
    }

    fun getIndex(): Int {
        return mIndex
    }

    fun getName(): String {
        return mName
    }

    fun getTimeZone(): TimeZone {
        return mTimeZone
    }

    fun getIndexString(): String? {
        return mIndexString
    }

    fun getPhoneticName(): String {
        return mPhoneticName
    }

    /**
     * @return the city name converted to upper case
     */
    fun getNameUpperCase(locale: Locale): String {
        if (mNameUpperCase == null) {
            mNameUpperCase = mName.uppercase(locale)
        }
        return mNameUpperCase!!
    }

    /**
     * @return the city name converted to upper case with all special characters removed
     */
    private fun getNameUpperCaseNoSpecialCharacters(locale: Locale): String {
        if (mNameUpperCaseNoSpecialCharacters == null) {
            mNameUpperCaseNoSpecialCharacters = Utils.removeSpecialCharacters(getNameUpperCase(locale))
        }
        return mNameUpperCaseNoSpecialCharacters!!
    }

    /**
     * @return the English city name converted to upper case
     */
    fun getEnglishNameUpperCase(): String {
        if (mEnglishNameUpperCase == null) {
            mEnglishNameUpperCase = mEnglishName.uppercase(Locale.ENGLISH)
        }
        return mEnglishNameUpperCase!!
    }

    /**
     * @return the English city name converted to upper case with all special characters removed
     */
    private fun getEnglishNameUpperCaseNoSpecialCharacters(): String {
        if (mEnglishNameUpperCaseNoSpecialCharacters == null) {
            mEnglishNameUpperCaseNoSpecialCharacters = Utils.removeSpecialCharacters(getEnglishNameUpperCase())
        }
        return mEnglishNameUpperCaseNoSpecialCharacters!!
    }

    /**
     * @return The country flag emoji or a globe emoji for non-country zones.
     */
    fun getCountryFlag(): String {
        if (mCountryFlag == null) {
            if (HOME_CITY_ID == mId) {
                mCountryFlag = "🏠"
            } else {
                mCountryFlag = Utils.getCountryFlag(mTimeZone.getID())
            }
        }

        return mCountryFlag!!
    }

    /**
     * @param upperCaseQueryNoSpecialCharacters search term with all special characters removed
     *                                          to match against the upper case city name
     * @return {@code true} if the city name contains the given query
     */
    fun matches(upperCaseQueryNoSpecialCharacters: String, locale: Locale): Boolean {
        // By removing all special characters, prefix matching becomes more liberal, and it is easier
        // to locate the desired city. e.g. "St. Lucia" is matched by "StL", "St.L", "St L", "St. L"
        return (getNameUpperCaseNoSpecialCharacters(locale).contains(upperCaseQueryNoSpecialCharacters)
            || getEnglishNameUpperCaseNoSpecialCharacters().contains(upperCaseQueryNoSpecialCharacters))
    }

    override fun toString(): String {
        return String.format(Locale.US,
            "City {id=%s, index=%d, indexString=%s, name=%s, englishName=%s, phonetic=%s, tz=%s}",
            mId, mIndex, mIndexString, mName, mEnglishName, mPhoneticName, mTimeZone.getID())
    }

    override fun equals(o: Any?): Boolean {
        if (this === o) {
            return true
        }

        if (o !is City) {
            return false
        }

        val city = o

        return mIndex == city.mIndex
            && Objects.equals(mId, city.mId)
            && Objects.equals(mIndexString, city.mIndexString)
            && Objects.equals(mName, city.mName)
            && Objects.equals(mEnglishName, city.mEnglishName)
            && Objects.equals(mPhoneticName, city.mPhoneticName)
            && Objects.equals(mTimeZone, city.mTimeZone)
    }

    override fun hashCode(): Int {
        return Objects.hash(mId, mIndex, mIndexString, mName, mEnglishName, mPhoneticName, mTimeZone)
    }

    /**
     * Orders by:
     *
     * <ol>
     *     <li>UTC offset of {@link #getTimeZone() timezone}</li>
     *     <li>{@link #getIndex() numeric index}</li>
     *     <li>{@link #getIndexString()} alphabetic index}</li>
     *     <li>{@link #getPhoneticName() phonetic name}</li>
     * </ol>
     */
    class UtcOffsetComparator : Comparator<City> {

        private val mDelegate1: Comparator<City> = UtcOffsetIndexComparator()

        private val mDelegate2: Comparator<City> = NameComparator()

        override fun compare(c1: City, c2: City): Int {
            var result = mDelegate1.compare(c1, c2)

            if (result == 0) {
                result = mDelegate2.compare(c1, c2)
            }

            return result
        }
    }

    /**
     * Orders by:
     *
     * <ol>
     *     <li>UTC offset of {@link #getTimeZone() timezone}</li>
     * </ol>
     */
    class UtcOffsetIndexComparator : Comparator<City> {

        override fun compare(c1: City, c2: City): Int {
            val now = System.currentTimeMillis()
            val utcOffset1 = c1.getTimeZone().getOffset(now)
            val utcOffset2 = c2.getTimeZone().getOffset(now)
            return Integer.compare(utcOffset1, utcOffset2)
        }
    }

    /**
     * This comparator sorts using the city fields that influence natural name sort order:
     *
     * <ol>
     *     <li>{@link #getIndex() numeric index}</li>
     *     <li>{@link #getIndexString()} alphabetic index}</li>
     *     <li>{@link #getPhoneticName() phonetic name}</li>
     * </ol>
     */
    class NameComparator : Comparator<City> {

        private val mDelegate: Comparator<City> = NameIndexComparator()

        // Locale-sensitive comparator for phonetic names.
        private val mNameCollator: Collator = Collator.getInstance()

        override fun compare(c1: City, c2: City): Int {
            var result = mDelegate.compare(c1, c2)

            if (result == 0) {
                result = mNameCollator.compare(c1.getPhoneticName(), c2.getPhoneticName())
            }

            return result
        }
    }

    /**
     * Orders by:
     *
     * <ol>
     *     <li>{@link #getIndex() numeric index}</li>
     *     <li>{@link #getIndexString()} alphabetic index}</li>
     * </ol>
     */
    class NameIndexComparator : Comparator<City> {

        // Locale-sensitive comparator for index strings.
        private val mNameCollator: Collator = Collator.getInstance()

        override fun compare(c1: City, c2: City): Int {
            var result = Integer.compare(c1.getIndex(), c2.getIndex())

            if (result == 0) {
                result = mNameCollator.compare(c1.getIndexString(), c2.getIndexString())
            }

            return result
        }
    }

    companion object {

        const val HOME_CITY_ID: String = "C0"
    }
}
