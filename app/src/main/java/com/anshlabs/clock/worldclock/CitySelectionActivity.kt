/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.worldclock

import android.annotation.SuppressLint
import android.os.Bundle
import android.text.InputType
import android.text.TextUtils
import android.text.format.DateFormat
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.TextView

import androidx.activity.OnBackPressedCallback
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.graphics.Insets
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.WindowInsetsCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.BaseActivity
import com.anshlabs.clock.data.City
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.CitiesActivityBinding
import com.anshlabs.clock.databinding.CityListHeaderMainTitleBinding
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_NOTE
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

import java.util.Locale

/**
 * This activity allows the user to alter the cities selected for display.
 *
 *
 * Note, it is possible for two instances of this Activity to exist simultaneously:
 *
 *
 *  * Clock Tab-> Tap Floating Action Button
 *  * Digital Widget -> Tap any city clock
 *
 *
 * As a result, [onResume] conservatively refreshes itself from the backing
 * [DataModel] which may have changed since this activity was last displayed.
 */
class CitySelectionActivity : BaseActivity() {

    private var mBinding: CitiesActivityBinding? = null

    /**
     * The adapter that presents all the selected and unselected cities.
     */
    private var mCitiesAdapter: CityAdapter? = null

    @JvmField
    var mSearchView: SearchView? = null
    private var mIsSearchFocused = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mBinding = CitiesActivityBinding.inflate(layoutInflater)

        setContentView(mBinding!!.getRoot())

        setSupportActionBar(mBinding!!.toolbar)
        if (supportActionBar != null) {
            supportActionBar!!.setDisplayShowTitleEnabled(false)
        }

        mSearchView = SearchView(this)
        mSearchView!!.setLayoutParams(Toolbar.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        mSearchView!!.setQueryHint(getString(R.string.city_search_hint))
        mSearchView!!.setIconifiedByDefault(false)
        mSearchView!!.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI)
        mSearchView!!.setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        mSearchView!!.setBackground(
            ThemeUtils.pillBackgroundFromAttr(this, getDisplayMetrics(), com.google.android.material.R.attr.colorSecondaryContainer))

        // Apply custom font to the search text and remove the "Autofill" menu
        val searchText = mSearchView!!.findViewById<TextView>(androidx.appcompat.R.id.search_src_text)
        if (searchText != null) {
            searchText.setTypeface(getGeneralTypeface())

            ThemeUtils.disableAutofill(searchText)
        }

        // Use a rounded icon for the search icon
        val searchIcon = mSearchView!!.findViewById<ImageView>(androidx.appcompat.R.id.search_mag_icon)
        if (searchIcon != null) {
            searchIcon.setImageResource(R.drawable.ic_search)
        }

        // Hide the bottom bar of the search field
        val searchPlate = mSearchView!!.findViewById<View>(androidx.appcompat.R.id.search_plate)
        if (searchPlate != null) {
            searchPlate.setBackground(null)
        }

        mBinding!!.toolbar.addView(mSearchView)

        val locale = getLocale()
        var pattern24 = DateFormat.getBestDateTimePattern(locale, getString(R.string.time_24_hour))
        var pattern12 = DateFormat.getBestDateTimePattern(locale, getString(R.string.time_12_hour))
        val is24HoursMode = DateFormat.is24HourFormat(this)

        if (TextUtils.getLayoutDirectionFromLocale(locale) == View.LAYOUT_DIRECTION_RTL) {
            // There's an RTL layout bug that causes jank when fast-scrolling through
            // the list in 12-hour mode in an RTL locale. We can work around this by
            // ensuring the strings are the same length by using "hh" instead of "h".
            pattern12 = pattern12.replace("h", "hh")
        }

        val timeFormat = UiConfig.TimeFormat(locale, pattern12, pattern24, is24HoursMode)

        mCitiesAdapter = CityAdapter(this, getDataModel(), getFontsConfig(), timeFormat,
            SettingsDAO.isCityFlagEnabled(getPrefs()), isRtl(), object : CityAdapter.CityAdapterProvider {
                override fun getCitySort(): DataModel.CitySort {
                    return SettingsDAO.getCitySort(getPrefs())
                }

                override fun onCityDeselected(city: City) {
                    // Delete the associated note
                    getPrefs().edit().remove(KEY_CITY_NOTE + city.getId()).apply()
                }
            })

        mSearchView!!.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                mSearchView!!.clearFocus()
                return true
            }

            override fun onQueryTextChange(query: String): Boolean {
                mCitiesAdapter!!.filter(query)
                updateFastScrolling()
                return true
            }
        })

        mSearchView!!.setOnQueryTextFocusChangeListener { view, hasFocus -> mIsSearchFocused = hasFocus }

        if (savedInstanceState != null) {
            val query = savedInstanceState.getString(KEY_SEARCH_QUERY, "")
            mIsSearchFocused = savedInstanceState.getBoolean(KEY_IS_SEARCH_FOCUSED, false)

            mSearchView!!.setQuery(query, false)

            mCitiesAdapter!!.filter(query)

            if (mIsSearchFocused) {
                mSearchView!!.requestFocus()

                mSearchView!!.postDelayed({ Utils.showKeyboard(window, mSearchView!!) }, Utils.UI_SETTLE_SHORT_DELAY_MS)
            } else {
                mSearchView!!.clearFocus()
            }
        } else {
            mSearchView!!.post { mSearchView!!.clearFocus() }
        }

        val headerBinding = CityListHeaderMainTitleBinding.inflate(layoutInflater, mBinding!!.citiesList, false)
        headerBinding.cityListHeaderMainTitle.setTypeface(getGeneralTypeface())
        headerBinding.cityListHeaderMainTitle.setOnClickListener(null)

        mBinding!!.citiesList.addHeaderView(headerBinding.getRoot())

        mBinding!!.citiesList.setAdapter(mCitiesAdapter)

        applyWindowInsets()

        updateFastScrolling()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                ThemeUtils.finishActivityWithTransition(this@CitySelectionActivity, SettingsDAO.isFadeTransitionsEnabled(getPrefs()))
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putString(KEY_SEARCH_QUERY, mSearchView!!.getQuery().toString())
        outState.putBoolean(KEY_IS_SEARCH_FOCUSED, mIsSearchFocused)
    }

    override fun onResume() {
        super.onResume()

        // Recompute the contents of the adapter before displaying on screen.
        val is24HoursMode = DateFormat.is24HourFormat(this)
        mCitiesAdapter!!.refresh(is24HoursMode)
    }

    override fun onPause() {
        super.onPause()

        // Save the selected cities.
        getDataModel().setSelectedCities(mCitiesAdapter!!.getSelectedCities())
    }

    override fun onDestroy() {
        mSearchView = null
        mIsSearchFocused = false

        mBinding = null

        super.onDestroy()
    }

    @SuppressLint("AlwaysShowAction")
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(Menu.NONE, 0, Menu.NONE, getMenuTitle()).setIcon(R.drawable.ic_sort).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)

        mBinding!!.toolbar.post { ThemeUtils.applyToolbarTooltips(mBinding!!.toolbar, getGeneralTypeface(), getDisplayMetrics()) }

        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        // Save the new sort order.
        getDataModel().toggleCitySort()

        item.setTitle(getMenuTitle())

        // Section headers are influenced by sort order and must be cleared.
        mCitiesAdapter!!.clearSectionHeaders()

        // Honor the new sort order in the adapter.
        mCitiesAdapter!!.filter(mSearchView!!.getQuery().toString())

        return super.onOptionsItemSelected(item)
    }

    /**
     * This method adjusts the space occupied by system elements (such as the status bar,
     * navigation bar or screen notch) and adjust the display of the application interface
     * accordingly.
     */
    private fun applyWindowInsets() {
        InsetsUtils.doOnApplyWindowInsets(mBinding!!.citySelectionRootView, object : InsetsUtils.OnApplyWindowInsetsListener {
            override fun onApply(v: View, insets: WindowInsetsCompat) {
                // Get the system bar and notch insets
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())

                v.setPadding(bars.left, bars.top, bars.right, 0)

                val bottomPadding = dpToPx(10f, getDisplayMetrics()).toInt()
                mBinding!!.citiesList.setPadding(0, 0, 0, bars.bottom + bottomPadding)
            }
        })
    }

    private fun getMenuTitle(): Int {
        if (SettingsDAO.getCitySort(getPrefs()) == DataModel.CitySort.NAME) {
            return R.string.menu_item_sort_by_gmt_offset
        } else {
            return R.string.menu_item_sort_by_name
        }
    }

    /**
     * Fast scrolling is only enabled while no filtering is happening.
     */
    private fun updateFastScrolling() {
        val enabled = !mCitiesAdapter!!.isFiltering()
        mBinding!!.citiesList.setFastScrollAlwaysVisible(enabled)
        mBinding!!.citiesList.setFastScrollEnabled(enabled)
    }

    companion object {
        private const val KEY_SEARCH_QUERY = "search_query"
        private const val KEY_IS_SEARCH_FOCUSED = "is_search_focused"
    }
}
