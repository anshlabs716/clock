// SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only

package com.anshlabs.clock.worldclock

import android.content.Context
import android.text.TextUtils
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CompoundButton
import android.widget.SectionIndexer
import android.widget.TextView

import androidx.core.view.ViewCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.data.City
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.databinding.CityListHeaderBinding
import com.anshlabs.clock.databinding.CityListItemBinding
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.Utils

import java.util.ArrayList
import java.util.Calendar
import java.util.Collections
import java.util.Comparator
import java.util.LinkedHashSet
import java.util.Locale
import java.util.TimeZone

/**
 * This adapter presents data in 2 possible modes. If selected cities exist the format is:
 *
 *
 * <pre>
 * Selected Cities
 *   City 1 (alphabetically first)
 *   City 2 (alphabetically second)
 *   ...
 * A City A1 (alphabetically first starting with A)
 *   City A2 (alphabetically second starting with A)
 *   ...
 * B City B1 (alphabetically first starting with B)
 *   City B2 (alphabetically second starting with B)
 *   ...
</pre> *
 *
 *
 * If selected cities do not exist, that section is removed and all that remains is:
 *
 *
 * <pre>
 * A City A1 (alphabetically first starting with A)
 *   City A2 (alphabetically second starting with A)
 *   ...
 * B City B1 (alphabetically first starting with B)
 *   City B2 (alphabetically second starting with B)
 *   ...
</pre> *
 */
class CityAdapter(context: Context, dataModel: DataModel, fonts: UiConfig.Fonts,
                  timeFormat: UiConfig.TimeFormat, showFlags: Boolean, isRtl: Boolean, provider: CityAdapterProvider) :
    BaseAdapter(), View.OnClickListener, CompoundButton.OnCheckedChangeListener, SectionIndexer {

    private val mContext: Context = context
    private val mDataModel: DataModel = dataModel
    private val mProvider: CityAdapterProvider = provider
    private val mFonts: UiConfig.Fonts = fonts
    private val mTimeFormat: UiConfig.TimeFormat = timeFormat
    private val mShowFlags: Boolean = showFlags
    private val mIsRtl: Boolean = isRtl

    private val mInflater: LayoutInflater = LayoutInflater.from(context)

    /**
     * A calendar used to format time in a particular timezone.
     */
    private val mCalendar: Calendar

    /**
     * A mutable set of cities currently selected by the user.
     */
    private val mUserSelectedCities: MutableSet<City> = LinkedHashSet()

    /**
     * `true` if the time is in 24-hour format; 12-hour mode otherwise.
     */
    private var mIs24HoursMode: Boolean = timeFormat.is24HoursMode

    /**
     * The list of cities which may be filtered by a search term.
     */
    private var mFilteredCities: List<City> = Collections.emptyList()

    /**
     * The number of user selections at the top of the adapter to avoid indexing.
     */
    private var mOriginalUserSelectionCount = 0

    /**
     * The precomputed section headers.
     */
    private var mSectionHeaders: Array<String?>? = null

    /**
     * The corresponding location of each precomputed section header.
     */
    private var mSectionHeaderPositions: Array<Int>? = null

    private var mCurrentQueryText = ""

    private var mCachedComparator: Comparator<City>? = null
    private var mCachedCitySort: DataModel.CitySort? = null

    init {
        mCalendar = Calendar.getInstance()
        mCalendar.setTimeInMillis(System.currentTimeMillis())
    }

    override fun getCount(): Int {
        val headerCount = if (hasHeader()) 1 else 0
        return headerCount + mFilteredCities.size
    }

    override fun getItem(position: Int): City? {
        if (hasHeader()) {
            val itemViewType = getItemViewType(position)

            return when (itemViewType) {
                VIEW_TYPE_SELECTED_CITIES_HEADER -> null
                VIEW_TYPE_CITY -> mFilteredCities[position - 1]
                else -> throw IllegalStateException("unexpected item view type: " + itemViewType)
            }
        }

        return mFilteredCities[position]
    }

    override fun getItemId(position: Int): Long {
        return position.toLong()
    }

    override fun getView(position: Int, view: View?, parent: ViewGroup): View {
        val itemViewType = getItemViewType(position)
        var view = view

        when (itemViewType) {
            VIEW_TYPE_SELECTED_CITIES_HEADER -> {
                val headerBinding: CityListHeaderBinding

                if (view == null) {
                    headerBinding = CityListHeaderBinding.inflate(mInflater, parent, false)
                    view = headerBinding.getRoot()
                    view.setOnClickListener(null)

                    headerBinding.cityListHeader.setTypeface(mFonts.general)
                    view.setTag(headerBinding)
                }

                return view!!
            }

            VIEW_TYPE_CITY -> {
                val city = getItem(position)
                    ?: throw IllegalStateException("The desired city does not exist")

                val timeZone = city.getTimeZone()
                val holder: CityItemHolder

                // Inflate a new view if necessary.
                if (view == null) {
                    val itemBinding = CityListItemBinding.inflate(mInflater, parent, false)

                    view = itemBinding.getRoot()

                    itemBinding.cityIndex.setTypeface(mFonts.bold)
                    itemBinding.cityName.setTypeface(mFonts.general)
                    itemBinding.cityTime.setTypeface(mFonts.general)

                    holder = CityItemHolder(itemBinding)
                    view.setTag(holder)
                } else {
                    holder = view.getTag() as CityItemHolder
                }

                // Bind data into the child views.
                holder.binding.cityOnOffCheckbox.setOnCheckedChangeListener(null)
                holder.binding.cityOnOffCheckbox.setTag(city)
                holder.binding.cityOnOffCheckbox.isChecked = mUserSelectedCities.contains(city)
                holder.binding.cityOnOffCheckbox.setContentDescription(city.getName())
                holder.binding.cityOnOffCheckbox.setOnCheckedChangeListener(this)

                var cityName = city.getName()

                if (mShowFlags) {
                    val bidiMarker = if (mIsRtl) "‏" else "‎"
                    cityName = bidiMarker + city.getCountryFlag() + "  " + cityName
                }

                holder.binding.cityName.setText(cityName, TextView.BufferType.SPANNABLE)
                holder.binding.cityTime.text = getTimeCharSequence(timeZone)

                val showIndex = getShowIndex(position)
                holder.binding.cityIndex.visibility = if (showIndex) View.VISIBLE else View.INVISIBLE

                if (showIndex) {
                    when (getCitySort()) {
                        DataModel.CitySort.NAME -> {
                            holder.binding.cityIndex.text = city.getIndexString()
                            holder.binding.cityIndex.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
                        }
                        DataModel.CitySort.UTC_OFFSET -> {
                            val now = System.currentTimeMillis()
                            holder.binding.cityIndex.text = getGMTHourOffset(timeZone, false, now)
                            holder.binding.cityIndex.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        }
                    }
                }

                // Skip checkbox and other animations
                view.jumpDrawablesToCurrentState()
                view.setOnClickListener(this)
                return view!!
            }
        }

        throw IllegalStateException("unexpected item view type: " + itemViewType)
    }

    override fun getViewTypeCount(): Int {
        return 2
    }

    override fun getItemViewType(position: Int): Int {
        return if (hasHeader() && position == 0) VIEW_TYPE_SELECTED_CITIES_HEADER else VIEW_TYPE_CITY
    }

    override fun onCheckedChanged(b: CompoundButton, checked: Boolean) {
        val city = b.getTag() as City

        if (checked) {
            mUserSelectedCities.add(city)
            ViewCompat.setStateDescription(b, mContext.getString(R.string.city_checked, city.getName()))
        } else {
            mUserSelectedCities.remove(city)
            ViewCompat.setStateDescription(b, mContext.getString(R.string.city_unchecked, city.getName()))

            mProvider.onCityDeselected(city)
        }
    }

    override fun onClick(v: View) {
        val holder = v.tag
        if (holder is CityItemHolder) {
            holder.binding.cityOnOffCheckbox.toggle()
        }
    }

    override fun getSections(): Array<out Any> {
        if (mSectionHeaders == null) {
            // Make an educated guess at the expected number of sections.
            val approximateSectionCount = getCount() / 5
            val sections = ArrayList<String?>(approximateSectionCount)
            val positions = ArrayList<Int>(approximateSectionCount)

            // Add a section for the "Selected Cities" header if it exists.
            if (hasHeader()) {
                sections.add("+")
                positions.add(0)
            }

            val now = System.currentTimeMillis()

            for (position in 0 until getCount()) {
                // Add a section if this position should show the section index.
                if (getShowIndex(position)) {
                    val city = getItem(position)
                        ?: throw IllegalStateException("The desired city does not exist")

                    when (getCitySort()) {
                        DataModel.CitySort.NAME -> sections.add(city.getIndexString())
                        DataModel.CitySort.UTC_OFFSET -> {
                            val timezone = city.getTimeZone()
                            sections.add(getGMTHourOffset(timezone, false, now))
                        }
                    }

                    positions.add(position)
                }
            }

            mSectionHeaders = sections.toTypedArray()

            mSectionHeaderPositions = positions.toTypedArray()
        }

        @Suppress("UNCHECKED_CAST")
        return mSectionHeaders as Array<out Any>
    }

    override fun getPositionForSection(sectionIndex: Int): Int {
        return if (getSections().size == 0) 0 else mSectionHeaderPositions!![sectionIndex]
    }

    override fun getSectionForPosition(position: Int): Int {
        if (getSections().size == 0) {
            return 0
        }

        for (i in 0 until mSectionHeaderPositions!!.size - 2) {
            if (position < mSectionHeaderPositions!![i]) continue
            if (position >= mSectionHeaderPositions!![i + 1]) continue

            return i
        }

        return mSectionHeaderPositions!!.size - 1
    }

    /**
     * Clear the section headers to force them to be recomputed if they are now stale.
     */
    fun clearSectionHeaders() {
        mSectionHeaders = null
        mSectionHeaderPositions = null
    }

    /**
     * Rebuilds all internal data structures from scratch.
     */
    fun refresh(is24HoursMode: Boolean) {
        // Update the 12/24 hour mode.
        mIs24HoursMode = is24HoursMode

        // Refresh the user selections.
        val selected = mDataModel.getSelectedCities()

        mUserSelectedCities.clear()
        mUserSelectedCities.addAll(selected)

        mOriginalUserSelectionCount = selected.size

        // Recompute section headers.
        clearSectionHeaders()

        // Recompute filtered cities.
        filter(mCurrentQueryText)
    }

    /**
     * Filter the cities using the given `queryText`.
     */
    fun filter(queryText: String) {
        mCurrentQueryText = queryText

        val query = Utils.removeSpecialCharacters(queryText.uppercase(mTimeFormat.locale))

        // Compute the filtered list of cities.
        val filteredCities: List<City>

        if (TextUtils.isEmpty(query)) {
            filteredCities = mDataModel.getAllCities()
        } else {
            val unselected = mDataModel.getUnselectedCities()
            val list = ArrayList<City>(unselected.size)

            for (city in unselected) {
                if (city.matches(query, mTimeFormat.locale)) {
                    list.add(city)
                }
            }
            filteredCities = list
        }

        // Swap in the filtered list of cities and notify of the data change.
        mFilteredCities = filteredCities

        notifyDataSetChanged()
    }

    fun isFiltering(): Boolean {
        return !TextUtils.isEmpty(mCurrentQueryText.trim())
    }

    fun getSelectedCities(): Collection<City> {
        return mUserSelectedCities
    }

    private fun hasHeader(): Boolean {
        return !isFiltering() && mOriginalUserSelectionCount > 0
    }

    private fun getCitySort(): DataModel.CitySort {
        return mProvider.getCitySort()
    }

    private fun getCitySortComparator(): Comparator<City> {
        val currentSort = getCitySort()

        if (mCachedComparator == null || mCachedCitySort !== currentSort) {
            mCachedComparator = mDataModel.getCityIndexComparator()
            mCachedCitySort = currentSort
        }

        return mCachedComparator!!
    }

    private fun getTimeCharSequence(timeZone: TimeZone): CharSequence {
        mCalendar.setTimeZone(timeZone)
        return DateFormat.format(if (mIs24HoursMode) mTimeFormat.pattern24 else mTimeFormat.pattern12, mCalendar)
    }

    private fun getShowIndex(position: Int): Boolean {
        // Indexes are never displayed on filtered cities.
        if (isFiltering()) {
            return false
        }

        if (hasHeader()) {
            // None of the original user selections should show their index.
            if (position <= mOriginalUserSelectionCount) {
                return false
            }

            // The first item after the original user selections must always show its index.
            if (position == mOriginalUserSelectionCount + 1) {
                return true
            }
        } else {
            // None of the original user selections should show their index.
            if (position < mOriginalUserSelectionCount) {
                return false
            }

            // The first item after the original user selections must always show its index.
            if (position == mOriginalUserSelectionCount) {
                return true
            }
        }

        // Otherwise compare the city with its predecessor to test if it is a header.
        val priorCity = getItem(position - 1)
        val city = getItem(position)

        return getCitySortComparator().compare(priorCity, city) != 0
    }

    interface CityAdapterProvider {
        fun getCitySort(): DataModel.CitySort
        fun onCityDeselected(city: City)
    }

    /**
     * Cache the child views of each city item view.
     */
    private data class CityItemHolder(val binding: CityListItemBinding)

    companion object {
        /**
         * The type of the single optional "Selected Cities" header entry.
         */
        private const val VIEW_TYPE_SELECTED_CITIES_HEADER = 0

        /**
         * The type of each city entry.
         */
        private const val VIEW_TYPE_CITY = 1

        /**
         * Returns string denoting the timezone hour offset (e.g. GMT -8:00)
         *
         * @param useShortForm Whether to return a short form of the header that rounds to the
         * nearest hour and excludes the "GMT" prefix
         */
        @JvmStatic
        fun getGMTHourOffset(timezone: TimeZone, useShortForm: Boolean, now: Long): String {
            val gmtOffset = timezone.getOffset(now)

            val absGmtOffset = Math.abs(gmtOffset)
            val hour = absGmtOffset / DateUtils.HOUR_IN_MILLIS
            val min = (absGmtOffset % DateUtils.HOUR_IN_MILLIS) / DateUtils.MINUTE_IN_MILLIS

            val sign = if (gmtOffset >= 0) "+" else "-"

            if (useShortForm) {
                return String.format(Locale.ENGLISH, "%s%d", sign, hour)
            } else {
                return String.format(Locale.ENGLISH, "UTC %s%d:%02d", sign, hour, min)
            }
        }
    }
}
