/*
 * Copyright (C) 2012 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.base

import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.widget.ImageView

import androidx.fragment.app.Fragment

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.uicomponents.FabContainer
import com.anshlabs.clock.uicomponents.FabController
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.uidata.UiDataModel.Tab
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

import java.util.Locale

abstract class DeskClockFragment(tab: Tab) : Fragment(), FabContainer, FabController {

    /**
     * The tab associated with this fragment.
     */
    private val mTab: Tab

    /**
     * The container that houses the fab and its left and right buttons.
     */
    private var mFabContainer: FabContainer? = null

    private val mDataModel: DataModel
    private val mUiDataModel: UiDataModel

    private lateinit var mPrefs: SharedPreferences
    private lateinit var mDisplayMetrics: DisplayMetrics
    private var mGeneralTypeface: Typeface? = null
    private var mGeneralBoldTypeface: Typeface? = null
    private lateinit var mLocale: Locale

    private var mIsTablet = false
    private var mIsPortrait = false
    private var mIsLandscape = false
    private var mIsRtl = false
    private var mIsCardBackgroundDisplayed = false
    private var mIsCardBorderDisplayed = false
    private var mIsAmoled = false
    private var mIsVibrationEnabled = false
    private var mFabClearancePx = 0

    init {
        mTab = tab
        mDataModel = DataModel.getDataModel()
        mUiDataModel = UiDataModel.getUiDataModel()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mPrefs = DeskClockApplication.getDefaultSharedPreferences(requireContext())
        mDisplayMetrics = resources.displayMetrics
        val generalFontPath = SettingsDAO.getGeneralFont(mPrefs)
        mGeneralTypeface = ThemeUtils.loadFont(generalFontPath)
        mGeneralBoldTypeface = ThemeUtils.boldTypeface(generalFontPath)
        mLocale = Utils.getLocaleFromContext(requireContext())
        mIsTablet = ThemeUtils.isTablet()
        mIsPortrait = ThemeUtils.isPortrait(requireContext())
        mIsLandscape = ThemeUtils.isLandscape(requireContext())
        mIsRtl = ThemeUtils.isRTL(requireContext())
        mIsCardBackgroundDisplayed = SettingsDAO.isCardBackgroundDisplayed(mPrefs)
        mIsCardBorderDisplayed = SettingsDAO.isCardBorderDisplayed(mPrefs)
        mIsAmoled = SettingsDAO.getDarkMode(mPrefs) == AMOLED_DARK_MODE
        mIsVibrationEnabled = SettingsDAO.isVibrationsEnabled(mPrefs)
        mFabClearancePx = ThemeUtils.getFabClearanceMarginPx(mPrefs, mDisplayMetrics)
    }

    override fun onResume() {
        super.onResume()

        // Update the fab and buttons in case their state changed while the fragment was paused.
        updateFab(FabContainer.FAB_AND_BUTTONS_IMMEDIATE)
    }

    override fun onDestroy() {
        mFabContainer = null

        super.onDestroy()
    }

    open fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // By default, return false so event continues to propagate
        return false
    }

    open fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        // By default, return false so event continues to propagate
        return false
    }

    /**
     * Called before onUpdateFab when the fab should be animated.
     *
     * @param fab the fab component to be configured based on current state
     */
    open fun onMorphFab(fab: ImageView) {
    }

    /**
     * @param fabContainer the container that houses the fab and its left and right buttons
     */
    fun setFabContainer(fabContainer: FabContainer?) {
        mFabContainer = fabContainer
    }

    /**
     * Requests that the parent activity update the fab and buttons.
     *
     * @param updateTypes the manner in which the fab container should be updated
     */
    final override fun updateFab(@FabContainer.UpdateFabFlag updateTypes: Int) {
        val isHidingButtons = updateTypes == FabContainer.BUTTONS_SHRINK_AND_EXPAND || updateTypes == FabContainer.BUTTONS_IMMEDIATE

        if (mFabContainer != null && (isTabSelected() || isHidingButtons)) {
            mFabContainer!!.updateFab(updateTypes)
        }
    }

    /**
     * @return {@code true} if the currently selected tab displays this fragment
     */
    fun isTabSelected(): Boolean {
        return mUiDataModel.getSelectedTab() === mTab
    }

    /**
     * Select the tab that displays this fragment.
     */
    fun selectTab() {
        mUiDataModel.setSelectedTab(mTab)
    }

    protected fun getDataModel(): DataModel {
        return mDataModel
    }

    protected fun getUiDataModel(): UiDataModel {
        return mUiDataModel
    }

    protected fun getPrefs(): SharedPreferences {
        return mPrefs
    }

    protected fun getDisplayMetrics(): DisplayMetrics {
        return mDisplayMetrics
    }

    protected fun getLocale(): Locale {
        return mLocale
    }

    protected fun getGeneralTypeface(): Typeface {
        return mGeneralTypeface ?: Typeface.DEFAULT
    }

    protected fun getGeneralBoldTypeface(): Typeface {
        return mGeneralBoldTypeface ?: ThemeUtils.boldTypeface(null)
    }

    protected fun isTablet(): Boolean {
        return mIsTablet
    }

    protected fun isPortrait(): Boolean {
        return mIsPortrait
    }

    protected fun isLandscape(): Boolean {
        return mIsLandscape
    }

    protected fun isRtl(): Boolean {
        return mIsRtl
    }

    protected fun isVibrationsEnabled(): Boolean {
        return mIsVibrationEnabled
    }

    protected fun getFabClearancePx(): Int {
        return mFabClearancePx
    }

    protected open fun getFontsConfig(): UiConfig.Fonts {
        return UiConfig.Fonts(
            getGeneralTypeface(),
            getGeneralBoldTypeface(),
            null,
            null,
            null,
            null
        )
    }

    protected fun getScreenConfig(): UiConfig.Screen {
        return UiConfig.Screen(
            mDisplayMetrics,
            mIsTablet,
            mIsPortrait,
            mIsLandscape,
            mIsRtl
        )
    }

    protected fun getCardStyleConfig(): UiConfig.CardStyle {
        return UiConfig.CardStyle(
            mIsCardBackgroundDisplayed,
            mIsCardBorderDisplayed,
            mIsAmoled
        )
    }

    protected fun getHapticsConfig(): UiConfig.Haptics {
        return UiConfig.Haptics(mIsVibrationEnabled)
    }
}
