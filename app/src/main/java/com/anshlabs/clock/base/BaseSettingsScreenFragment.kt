/*
 * Copyright (C) 2014 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.base

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.DialogInterface
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.InputType
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.TextView

import androidx.activity.result.ActivityResultLauncher
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.graphics.Insets
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.MenuProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentTransaction
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceGroupAdapter
import androidx.preference.PreferenceScreen
import androidx.preference.PreferenceViewHolder
import androidx.preference.SwitchPreferenceCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.CollapsingToolbarBaseLayoutBinding
import com.anshlabs.clock.settings.AboutFragment
import com.anshlabs.clock.settings.BackupAndRestoreManager
import com.anshlabs.clock.settings.PermissionsManagementActivity
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_ALARM_FLASH
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_ALARM_VIBRATE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_FLASH
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_VIBRATE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_FEATURES_TO_DISPLAY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_GENERAL_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_FEATURES_TO_DISPLAY
import com.anshlabs.clock.settings.custompreference.ColorPickerPreference
import com.anshlabs.clock.settings.custompreference.ColorPreferenceDialogFragment
import com.anshlabs.clock.settings.custompreference.CustomAboutTitlePreference
import com.anshlabs.clock.settings.custompreference.CustomListPreferenceDialogFragment
import com.anshlabs.clock.settings.custompreference.CustomMultiSelectListPreferenceDialogFragment
import com.anshlabs.clock.uicomponents.CollapsingToolbarBaseActivity
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.NotificationUtils.Companion.EXTRA_UPDATE_ALARM_NOTIFICATIONS
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils.Companion.EXTRA_UPDATE_WIDGETS
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.color.MaterialColors

import java.text.Collator
import java.util.ArrayList
import java.util.Collections
import java.util.Comparator
import java.util.Locale

abstract class BaseSettingsScreenFragment : PreferenceFragmentCompat() {

    companion object {
        private const val KEY_PENDING_FILE_PREF_KEY = "pending_file_pref_key"
        private const val KEY_PENDING_FILE_PATH = "pending_file_path"
        private const val KEY_PENDING_FILE_IS_FONT = "pending_file_is_font"

        private const val KEY_IS_SEARCH_MODE = "key_is_search_mode"
        private const val KEY_SEARCH_QUERY = "key_search_query"
        private const val KEY_IS_SEARCH_FOCUSED = "key_is_search_focused"
        private const val KEY_WAS_SEARCH_FOCUSED_BEFORE_CLICK = "was_search_focused_before_click"
        private const val KEY_WAS_APPBAR_EXPANDED = "key_was_appbar_expanded"
        private const val KEY_SCROLL_POSITION_BEFORE_SEARCH = "key_scroll_position_before_search"
        private const val KEY_APPBAR_EXPANDED_STATE = "key_appbar_expanded_state"
    }

    protected var mSearchView: SearchView? = null
    private var mSearchMenuItem: MenuItem? = null
    private var mAppBarOffsetListener: AppBarLayout.OnOffsetChangedListener? = null

    private var mToolbarPreviewIcon: Drawable? = null
    private var mToolbarSearchIcon: Drawable? = null
    protected var mIsSearchMode = false
    private var mIsSearchFocused = false
    private var mWasSearchFocusedBeforeClick = false
    protected var mKeepSearchOpenOnPause = false
    private var mSearchClosedOnPause = false
    private var mBlockSearchReset = false
    private var mIsAppBarExpanded = true
    private var mWasAppBarExpandedBeforeSearch = true
    private var mWasAppBarExpandedOnStop = true
    private var mCurrentSearchQuery = ""
    private var mScrollPositionBeforeSearch = RecyclerView.NO_POSITION

    private var mPendingFilePrefKey: String? = null
    private var mPendingFilePath: String? = null
    private var mPendingFileIsFont = false
    private var mNeedsRefreshOnResume = false

    private var mActivityBinding: CollapsingToolbarBaseLayoutBinding? = null

    private lateinit var mPrefs: SharedPreferences
    private lateinit var mDataModel: DataModel
    private lateinit var mUiDataModel: UiDataModel
    private lateinit var mLocale: Locale
    private lateinit var mCardStyleConfig: UiConfig.CardStyle
    private lateinit var mDisplayMetrics: DisplayMetrics
    private var mGeneralTypeface: Typeface? = null
    private var mGeneralBoldTypeface: Typeface? = null
    private var mIsVibrationEnabled = false
    private var mAccentStyle = 0

    private var mRecyclerView: RecyclerView? = null
    private var mLinearLayoutManager: LinearLayoutManager? = null
    protected var mActiveDialog: AlertDialog? = null

    private var mRecyclerViewPosition = RecyclerView.NO_POSITION

    private val mDialogLifecycleCallback: FragmentManager.FragmentLifecycleCallbacks =
        object : FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentViewDestroyed(fm: FragmentManager, f: Fragment) {
                super.onFragmentViewDestroyed(fm, f)

                if (f is DialogFragment) {
                    blockSearchResetForAWhile()
                }
            }
        }

    /**
     * This method should be implemented by subclasses of BaseSettingsScreenFragment to provide the title
     * for the fragment's collapsing toolbar.
     * <p>
     * The title returned by this method will be displayed in the collapsing toolbar layout
     * and will be correctly translated when changing the language in settings.
     *
     * @return The title of the fragment to be displayed in the collapsing toolbar.
     */
    protected abstract fun getFragmentTitle(): String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (SdkUtils.isAtLeastAndroid7()) {
            preferenceManager.setStorageDeviceProtected()
        }

        mDataModel = DataModel.getDataModel()
        mUiDataModel = UiDataModel.getUiDataModel()
        mLocale = Utils.getLocaleFromContext(requireContext())
        mPrefs = DeskClockApplication.getDefaultSharedPreferences(requireContext())
        mDisplayMetrics = resources.displayMetrics
        val fontPath = SettingsDAO.getGeneralFont(mPrefs)
        mGeneralTypeface = ThemeUtils.loadFont(fontPath)
        mGeneralBoldTypeface = ThemeUtils.boldTypeface(fontPath)
        mIsVibrationEnabled = SettingsDAO.isVibrationsEnabled(mPrefs)

        mAccentStyle = ThemeUtils.getAccentStyle(requireContext(),
            SettingsDAO.isAutoNightAccentColorEnabled(mPrefs),
            SettingsDAO.getAccentColor(mPrefs),
            SettingsDAO.getNightAccentColor(mPrefs))

        mCardStyleConfig = UiConfig.CardStyle(
            SettingsDAO.isCardBackgroundDisplayed(mPrefs),
            SettingsDAO.isCardBorderDisplayed(mPrefs),
            SettingsDAO.getDarkMode(mPrefs) == AMOLED_DARK_MODE
        )

        mToolbarPreviewIcon = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_preview)
        if (mToolbarPreviewIcon != null) {
            DrawableCompat.setTint(
                mToolbarPreviewIcon!!,
                MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorOnSurface, Color.BLACK)
            )
        }

        mToolbarSearchIcon = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_search)
        if (mToolbarSearchIcon != null) {
            DrawableCompat.setTint(
                mToolbarSearchIcon!!,
                MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorOnSurface, Color.BLACK)
            )
        }

        // To manually manage insets
        WindowCompat.setDecorFitsSystemWindows(requireActivity().window, false)

        if (savedInstanceState != null) {
            mPendingFilePrefKey = savedInstanceState.getString(KEY_PENDING_FILE_PREF_KEY)
            mPendingFilePath = savedInstanceState.getString(KEY_PENDING_FILE_PATH)
            mPendingFileIsFont = savedInstanceState.getBoolean(KEY_PENDING_FILE_IS_FONT)

            mIsSearchMode = savedInstanceState.getBoolean(KEY_IS_SEARCH_MODE, false)
            mCurrentSearchQuery = savedInstanceState.getString(KEY_SEARCH_QUERY, "")
            mIsSearchFocused = savedInstanceState.getBoolean(KEY_IS_SEARCH_FOCUSED, false)
            mWasSearchFocusedBeforeClick = savedInstanceState.getBoolean(KEY_WAS_SEARCH_FOCUSED_BEFORE_CLICK, false)
            mWasAppBarExpandedBeforeSearch = savedInstanceState.getBoolean(KEY_WAS_APPBAR_EXPANDED, true)
            mWasAppBarExpandedOnStop = savedInstanceState.getBoolean(KEY_APPBAR_EXPANDED_STATE, true)
            mScrollPositionBeforeSearch = savedInstanceState.getInt(KEY_SCROLL_POSITION_BEFORE_SEARCH, RecyclerView.NO_POSITION)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        if (mLinearLayoutManager != null) {
            mWasAppBarExpandedOnStop = mIsAppBarExpanded
        }

        outState.putString(KEY_PENDING_FILE_PREF_KEY, mPendingFilePrefKey)
        outState.putString(KEY_PENDING_FILE_PATH, mPendingFilePath)
        outState.putBoolean(KEY_PENDING_FILE_IS_FONT, mPendingFileIsFont)

        outState.putBoolean(KEY_IS_SEARCH_MODE, mIsSearchMode)
        outState.putString(KEY_SEARCH_QUERY, mCurrentSearchQuery)
        outState.putBoolean(KEY_IS_SEARCH_FOCUSED, mIsSearchFocused)
        outState.putBoolean(KEY_WAS_SEARCH_FOCUSED_BEFORE_CLICK, mWasSearchFocusedBeforeClick)
        outState.putBoolean(KEY_WAS_APPBAR_EXPANDED, mWasAppBarExpandedBeforeSearch)
        outState.putBoolean(KEY_APPBAR_EXPANDED_STATE, mWasAppBarExpandedOnStop)
        outState.putInt(KEY_SCROLL_POSITION_BEFORE_SEARCH, mScrollPositionBeforeSearch)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        parentFragmentManager.registerFragmentLifecycleCallbacks(mDialogLifecycleCallback, false)
        childFragmentManager.registerFragmentLifecycleCallbacks(mDialogLifecycleCallback, false)

        val activity = requireActivity() as CollapsingToolbarBaseActivity
        mActivityBinding = activity.getBaseBinding()

        val shouldAnimate = mActivityBinding!!.appBar.isLaidOut

        if (mIsSearchMode) {
            mActivityBinding!!.collapsingToolbar.title = " "
            mActivityBinding!!.appBar.setExpanded(false, shouldAnimate)
        } else {
            mActivityBinding!!.appBar.setExpanded(mWasAppBarExpandedOnStop, shouldAnimate)
        }

        // Keep track of the current expansion state of the AppBar
        mAppBarOffsetListener = AppBarLayout.OnOffsetChangedListener { appBarLayout, verticalOffset -> mIsAppBarExpanded = (verticalOffset == 0) }
        mActivityBinding!!.appBar.addOnOffsetChangedListener(mAppBarOffsetListener)

        mRecyclerView = listView
        if (mRecyclerView != null) {
            applyWindowInsets()
            mRecyclerView!!.clipToPadding = false
            mRecyclerView!!.isVerticalScrollBarEnabled = false
            mRecyclerView!!.overScrollMode = View.OVER_SCROLL_NEVER
            mLinearLayoutManager = mRecyclerView!!.layoutManager as LinearLayoutManager
        }

        requireActivity().addMenuProvider(object : MenuProvider {
            @SuppressLint("AlwaysShowAction")
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                // When the activity is recreated, the old menu is destroyed. If the SearchView was expanded,
                // its destruction triggers the collapse listener (onMenuItemActionCollapse) and text listeners.
                // Nullifying these listeners before clearing the menu prevents the old dying SearchView
                // from resetting the search state variables (mIsSearchMode, etc.) whereas they should instead be restored.
                val oldSearchItem = menu.findItem(R.id.menu_settings_search)
                if (oldSearchItem != null) {
                    oldSearchItem.setOnActionExpandListener(null)

                    val oldActionView = oldSearchItem.actionView
                    if (oldActionView is SearchView) {
                        oldActionView.setOnQueryTextListener(null)
                        oldActionView.setOnQueryTextFocusChangeListener(null)
                    }
                }

                menu.clear()

                if (shouldShowSearchMenu()) {
                    val searchItem = menu.add(0, R.id.menu_settings_search, 0, android.R.string.search_go)
                        .setIcon(mToolbarSearchIcon)
                        .setShowAsActionFlags(MenuItem.SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW or MenuItem.SHOW_AS_ACTION_ALWAYS)

                    configureSearchBar(searchItem)
                }

                if (shouldShowPreviewMenu()) {
                    menu.add(0, R.id.menu_settings_preview, 0, R.string.preview_title)
                        .setIcon(mToolbarPreviewIcon)
                        .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
                }

                menu.add(0, R.id.menu_about, 0, R.string.about_title)
                    .setIcon(R.drawable.ic_about)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)

                if (mActivityBinding != null) {
                    mActivityBinding!!.actionBar.post {
                        if (mActivityBinding != null && isAdded) {
                            ThemeUtils.applyToolbarTooltips(mActivityBinding!!.actionBar, getGeneralTypeface(), mDisplayMetrics)
                        }
                    }
                }
            }

            override fun onMenuItemSelected(item: MenuItem): Boolean {
                val itemId = item.itemId

                if (itemId == R.id.menu_settings_preview) {
                    onPreviewMenuClicked()
                    return true
                }

                if (itemId == R.id.menu_about) {
                    val existingFragment = requireActivity()
                        .supportFragmentManager.findFragmentByTag(AboutFragment::class.java.simpleName)

                    if (existingFragment == null) {
                        animateAndShowFragment(AboutFragment())
                    }
                    return true
                }

                return false
            }
        }, viewLifecycleOwner)
    }

    override fun onResume() {
        super.onResume()

        if (mNeedsRefreshOnResume) {
            mNeedsRefreshOnResume = false
            onRefreshPreferencesState()
        }

        mKeepSearchOpenOnPause = false

        if (mIsSearchMode) {
            // Use a space instead of an empty string to properly hide the Toolbar title.
            mActivityBinding!!.collapsingToolbar.title = " "
            mActivityBinding!!.appBar.setExpanded(false, false)
            lockAppBar(true)
        } else {
            lockAppBar(false)
            mActivityBinding!!.collapsingToolbar.title = getFragmentTitle()

            // This only executes during navigation, because when an activity is recreated,
            // mRecyclerViewPosition will be set to NO_POSITION.
            if (mRecyclerViewPosition != RecyclerView.NO_POSITION) {
                mLinearLayoutManager!!.scrollToPosition(mRecyclerViewPosition)
                mRecyclerViewPosition = RecyclerView.NO_POSITION

                if (mIsAppBarExpanded != mWasAppBarExpandedOnStop) {
                    mActivityBinding!!.appBar.setExpanded(mWasAppBarExpandedOnStop, true)
                }
            }
        }

    }

    override fun onPause() {
        super.onPause()

        if (mSearchMenuItem != null && mSearchMenuItem!!.isActionViewExpanded) {
            val currentActivity = activity
            if (currentActivity != null && !currentActivity.isChangingConfigurations) {
                if (!mKeepSearchOpenOnPause) {
                    mSearchClosedOnPause = true
                    mWasAppBarExpandedOnStop = mWasAppBarExpandedBeforeSearch
                    mSearchMenuItem!!.collapseActionView()
                }
            }
        }
    }

    override fun onStop() {
        mNeedsRefreshOnResume = true

        if (mLinearLayoutManager != null) {
            mRecyclerViewPosition = mLinearLayoutManager!!.findFirstCompletelyVisibleItemPosition()
        }

        if (mSearchClosedOnPause) {
            mSearchClosedOnPause = false
        } else {
            mWasAppBarExpandedOnStop = mIsAppBarExpanded
        }

        super.onStop()
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        // This must be overridden, but is useless, because it's called during onCreate
        // so there is no possibility of calling setStorageDeviceProtected before this is called...
    }

    /**
     * Overrides the default preference adapter to apply custom Material 3 Expressive styling.
     *
     * <p>This method intercepts the binding of each preference to its view (ViewHolder) to:
     * <ul>
     * <li>Apply custom fonts (regular/bold) and text sizes to titles and summaries.</li>
     * <li>Calculate the exact visual position of a preference within its contiguous block.</li>
     * <li>Apply dynamic rounded corners and a ripple effect based on that position.</li>
     * </ul>
     *
     * @param preferenceScreen The root preference screen containing the preferences.
     * @return A custom {@link PreferenceGroupAdapter} handling the UI updates.
     */
    @SuppressLint("RestrictedApi")
    override fun onCreateAdapter(preferenceScreen: PreferenceScreen): RecyclerView.Adapter<*> {
        val context = preferenceScreen.context

        val bgSingle = ThemeUtils.rippleDrawable(context,
            ThemeUtils.expressiveCardBackground(context, mDisplayMetrics, mCardStyleConfig.isBackgroundDisplayed,
                mCardStyleConfig.isBorderDisplayed, mCardStyleConfig.isAmoledDarkMode, 0, 1)).constantState
        val bgTop = ThemeUtils.rippleDrawable(context,
            ThemeUtils.expressiveCardBackground(context, mDisplayMetrics, mCardStyleConfig.isBackgroundDisplayed,
                mCardStyleConfig.isBorderDisplayed, mCardStyleConfig.isAmoledDarkMode, 0, 3)).constantState
        val bgMiddle = ThemeUtils.rippleDrawable(context,
            ThemeUtils.expressiveCardBackground(context, mDisplayMetrics, mCardStyleConfig.isBackgroundDisplayed,
                mCardStyleConfig.isBorderDisplayed, mCardStyleConfig.isAmoledDarkMode, 1, 3)).constantState
        val bgBottom = ThemeUtils.rippleDrawable(context,
            ThemeUtils.expressiveCardBackground(context, mDisplayMetrics, mCardStyleConfig.isBackgroundDisplayed,
                mCardStyleConfig.isBorderDisplayed, mCardStyleConfig.isAmoledDarkMode, 2, 3)).constantState

        return object : PreferenceGroupAdapter(preferenceScreen) {
            override fun onBindViewHolder(holder: PreferenceViewHolder, position: Int) {
                var adapterPosition = holder.bindingAdapterPosition
                if (adapterPosition == RecyclerView.NO_POSITION) {
                    adapterPosition = position
                }

                super.onBindViewHolder(holder, adapterPosition)

                val pref = getItem(adapterPosition) ?: return

                val title = holder.findViewById(android.R.id.title) as TextView?
                val summary = holder.findViewById(android.R.id.summary) as TextView?

                // Categories
                if (pref is PreferenceCategory) {
                    if (title != null) {
                        title.typeface = mGeneralBoldTypeface
                        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                    }
                    return
                }

                // Normal preferences
                if (title != null) {
                    title.typeface = mGeneralTypeface
                }
                if (summary != null) {
                    summary.typeface = mGeneralTypeface
                }

                val cardView = holder.itemView.findViewById<View>(R.id.pref_card_view)

                // Apply the Material Expressive background
                if (cardView != null) {
                    val bgState = getCardBackgroundState(pref)

                    if (bgState != null) {
                        cardView.background = bgState.newDrawable()
                    }
                }
            }

            /**
             * Calculates the preference's position within its group and returns the appropriate background.
             */
            private fun getCardBackgroundState(pref: Preference): Drawable.ConstantState? {
                var visibleCount = 1
                var visibleIndex = 0

                val parent = pref.parent
                if (parent != null) {
                    var tempCount = 0
                    var foundTarget = false

                    for (i in 0 until parent.preferenceCount) {
                        val child = parent.getPreference(i)

                        if (!child.isVisible) {
                            // Ignore hidden items
                            continue
                        }

                        if (isCardPreference(child)) {
                            if (child === pref) {
                                foundTarget = true
                                visibleIndex = tempCount
                            }
                            tempCount++
                        } else {
                            if (foundTarget) {
                                break
                            } else {
                                tempCount = 0
                            }
                        }
                    }

                    if (foundTarget) {
                        visibleCount = tempCount
                    }
                }

                if (visibleCount <= 1) {
                    return bgSingle
                } else if (visibleIndex == 0) {
                    return bgTop
                } else if (visibleIndex == visibleCount - 1) {
                    return bgBottom
                } else {
                    return bgMiddle
                }
            }

        }
    }

    override fun onPreferenceTreeClick(preference: Preference): Boolean {
        if (preference !is SwitchPreferenceCompat) {
            clearSearchFocus()
        }

        return super.onPreferenceTreeClick(preference)
    }

    override fun onDisplayPreferenceDialog(pref: Preference) {
        if (pref is ListPreference) {
            val dialog = CustomListPreferenceDialogFragment.newInstance(pref)
            CustomListPreferenceDialogFragment.show(childFragmentManager, dialog)
        } else if (pref is MultiSelectListPreference) {
            val dialog = CustomMultiSelectListPreferenceDialogFragment.newInstance(pref)
            CustomMultiSelectListPreferenceDialogFragment.show(childFragmentManager, dialog)
        } else if (pref is ColorPickerPreference) {
            val dialog = ColorPreferenceDialogFragment.newInstance(pref)
            ColorPreferenceDialogFragment.show(childFragmentManager, dialog)
        } else {
            super.onDisplayPreferenceDialog(pref)
        }
    }

    override fun onDestroyView() {
        parentFragmentManager.unregisterFragmentLifecycleCallbacks(mDialogLifecycleCallback)
        childFragmentManager.unregisterFragmentLifecycleCallbacks(mDialogLifecycleCallback)

        if (mActivityBinding != null && mAppBarOffsetListener != null) {
            mActivityBinding!!.appBar.removeOnOffsetChangedListener(mAppBarOffsetListener)
        }

        mAppBarOffsetListener = null

        if (mActiveDialog != null && mActiveDialog!!.isShowing) {
            mActiveDialog!!.dismiss()
            mActiveDialog = null
        }

        if (mRecyclerView != null) {
            mRecyclerView!!.adapter = null
        }

        mActivityBinding = null
        mRecyclerView = null
        mLinearLayoutManager = null

        super.onDestroyView()
    }

    override fun onDestroy() {
        val currentActivity = activity
        if (currentActivity == null || !currentActivity.isChangingConfigurations) {
            BackupAndRestoreManager.isRestoringBackupOrIsResettingApp = false
            BackupAndRestoreManager.appNeedsRestart = false
        }

        super.onDestroy()
    }

    private fun configureSearchBar(searchItem: MenuItem) {
        mSearchMenuItem = searchItem

        val searchView = SearchView(requireContext())
        searchView.id = R.id.menu_settings_search
        mSearchView = searchView

        searchView.layoutParams = Toolbar.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        searchView.queryHint = getString(android.R.string.search_go)
        searchView.setIconifiedByDefault(false)
        searchView.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
        searchView.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        searchView.background = ThemeUtils.pillBackgroundFromAttr(
            requireContext(), resources.displayMetrics, com.google.android.material.R.attr.colorSecondaryContainer
        )

        // Apply custom font to the search text and remove the "Autofill" menu
        val searchText = searchView.findViewById<TextView>(androidx.appcompat.R.id.search_src_text)
        if (searchText != null) {
            searchText.typeface = mGeneralTypeface

            ThemeUtils.disableAutofill(searchText)
        }

        // Use a rounded icon for the search icon
        val searchIcon = searchView.findViewById<ImageView>(androidx.appcompat.R.id.search_mag_icon)
        if (searchIcon != null) {
            searchIcon.setImageResource(R.drawable.ic_search)
        }

        // Hide the bottom bar of the search field
        val searchPlate = searchView.findViewById<View>(androidx.appcompat.R.id.search_plate)
        if (searchPlate != null) {
            searchPlate.background = null
        }

        searchItem.actionView = searchView

        val expandListener: MenuItem.OnActionExpandListener = object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem): Boolean {
                mIsSearchMode = true

                // Save the AppBar state
                mWasAppBarExpandedBeforeSearch = mIsAppBarExpanded

                if (mLinearLayoutManager != null) {
                    // Save the scroll position
                    mScrollPositionBeforeSearch = mLinearLayoutManager!!.findFirstVisibleItemPosition()
                }

                // Collapse the AppBar and lock it
                val binding = mActivityBinding
                if (binding != null) {
                    // Use a space instead of an empty string to properly hide the Toolbar title.
                    binding.collapsingToolbar.title = " "
                    binding.appBar.setExpanded(false, true)
                    lockAppBar(true)

                    binding.actionBar.post {
                        ThemeUtils.applyToolbarTooltips(mActivityBinding!!.actionBar, getGeneralTypeface(), mDisplayMetrics)
                    }
                }

                // Required if the search icon is quickly clicked after opening the child fragment.
                if (mSearchView != null) {
                    if (!mIsSearchFocused && searchText != null) {
                        searchText.isFocusable = false
                    }

                    mSearchView!!.clearFocus()

                    mSearchView!!.postDelayed({
                        val currentActivity = activity
                        if (isAdded() && mIsSearchMode && currentActivity != null && currentActivity.window != null) {
                            if (searchText != null) {
                                searchText.isFocusable = true
                                searchText.isFocusableInTouchMode = true
                            }

                            mSearchView!!.requestFocus()
                            Utils.showKeyboard(currentActivity.window, mSearchView!!)

                        }
                    }, Utils.UI_SETTLE_MEDIUM_DELAY_MS)
                }

                return true
            }

            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                mIsSearchMode = false
                mCurrentSearchQuery = ""
                filterPreferences("")

                // Unlock the AppBar and restore its previous state
                val binding = mActivityBinding
                if (binding != null) {
                    lockAppBar(false)
                    binding.collapsingToolbar.title = getFragmentTitle()
                    binding.appBar.setExpanded(mWasAppBarExpandedBeforeSearch, true)
                }

                // Restore the scroll position after the RecyclerView has laid out the newly visible items
                if (mRecyclerView != null && mScrollPositionBeforeSearch != RecyclerView.NO_POSITION) {
                    mRecyclerView!!.postDelayed({
                        if (mLinearLayoutManager != null) {
                            mLinearLayoutManager!!.scrollToPositionWithOffset(mScrollPositionBeforeSearch, 0)
                        }
                    }, Utils.UI_SETTLE_SHORT_DELAY_MS)
                }

                return true
            }
        }

        val textListener: SearchView.OnQueryTextListener = object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                mIsSearchFocused = false

                searchView.clearFocus()

                return true
            }

            override fun onQueryTextChange(newText: String): Boolean {
                if (mBlockSearchReset && TextUtils.isEmpty(newText)) {
                    return true
                }
                mCurrentSearchQuery = newText
                filterPreferences(newText)
                return true
            }
        }

        val focusListener = View.OnFocusChangeListener { view, hasFocus -> mIsSearchFocused = hasFocus }

        // Restoring state after a device rotation
        if (mIsSearchMode) {
            // Apply filter immediately to avoid UI flashes during rotation
            if (!TextUtils.isEmpty(mCurrentSearchQuery)) {
                filterPreferences(mCurrentSearchQuery)
            }

            // Prevents the keyboard from opening briefly
            if (!mIsSearchFocused && searchText != null) {
                searchText.isFocusable = false
            }

            searchItem.expandActionView()
            searchView.setQuery(mCurrentSearchQuery, false)

            val targetView: View = if (searchText != null) searchText else searchView
            targetView.clearFocus()

            searchItem.setOnActionExpandListener(expandListener)
            searchView.setOnQueryTextListener(textListener)
            searchView.setOnQueryTextFocusChangeListener(focusListener)

            mActivityBinding!!.appBar.setExpanded(false, false)

            lockAppBar(true)

            // Restoring focus
            if (mIsSearchFocused) {
                targetView.postDelayed({
                    val currentActivity = activity
                    if (isAdded() && currentActivity != null && currentActivity.window != null) {
                        targetView.requestFocus()
                        Utils.showKeyboard(currentActivity.window, targetView)
                    }
                }, Utils.UI_SETTLE_LONG_DELAY_MS)
            } else {
                searchView.clearFocus()

                // Prevents the keyboard from opening briefly
                if (searchText != null) {
                    searchText.isFocusable = true
                    searchText.isFocusableInTouchMode = true
                }
            }
        } else {
            searchItem.setOnActionExpandListener(expandListener)
            searchView.setOnQueryTextListener(textListener)
            searchView.setOnQueryTextFocusChangeListener(focusListener)
        }
    }

    /**
     * Refreshes the visibility of all preferences.
     * It automatically applies the search filter if a search is active, otherwise it applies the standard business rules.
     */
    protected fun invalidatePreferencesVisibility() {
        if (mIsSearchMode && !TextUtils.isEmpty(mCurrentSearchQuery)) {
            filterPreferences(mCurrentSearchQuery)
        } else {
            filterPreferences("")
        }
    }

    private fun filterPreferences(query: String) {
        val screen = preferenceScreen ?: return

        // Normalize the query once
        val normalizedQuery = Utils.removeSpecialCharacters(query).lowercase(mLocale)

        filterGroup(screen, normalizedQuery)
    }

    /**
     * Recursively filters preferences using normalized strings (ignoring accents and special chars).
     * @return true if at least one child preference in the group matches the query.
     */
    private fun filterGroup(group: PreferenceGroup, query: String): Boolean {
        var hasVisibleChild = false

        for (i in 0 until group.preferenceCount) {
            val pref = group.getPreference(i)

            if (!isPreferenceAllowedToBeVisible(pref)) {
                pref.isVisible = false
                continue
            }

            if (pref is PreferenceGroup) {
                // It's a category. Recursively filter its children.
                val childVisible = filterGroup(pref, query)
                pref.isVisible = childVisible

                if (childVisible) {
                    hasVisibleChild = true
                }
            } else {
                // It's a regular preference
                var matches = TextUtils.isEmpty(query)

                if (!matches) {
                    val title = if (pref.title != null)
                        Utils.removeSpecialCharacters(pref.title.toString()).lowercase(mLocale) else ""
                    val summary = if (pref.summary != null)
                        Utils.removeSpecialCharacters(pref.summary.toString()).lowercase(mLocale) else ""

                    matches = title.contains(query) || summary.contains(query)
                }

                pref.isVisible = matches

                if (matches) {
                    hasVisibleChild = true
                }
            }
        }

        return hasVisibleChild
    }

    /**
     * Clears the focus on the search bar when a preference is clicked, for example.
     */
    protected fun clearSearchFocus() {
        mWasSearchFocusedBeforeClick = mIsSearchFocused
        mIsSearchFocused = false

        if (mSearchView != null) {
            mSearchView!!.clearFocus()
        }
    }

    /**
     * Entry point for filtering. Handles null keys automatically.
     * (Do not override this in children anymore).
     */
    @Suppress("BooleanMethodIsAlwaysInverted")
    protected fun isPreferenceAllowedToBeVisible(pref: Preference): Boolean {
        val key = pref.key
        if (key == null) {
            return true
        }

        return isPreferenceVisible(pref, key)
    }

    /**
     * Subclasses should override this method to define business rules.
     * @param key The preference key.
     */
    protected open fun isPreferenceVisible(pref: Preference, key: String): Boolean {
        return true
    }

    /**
     * Locks or unlocks the AppBarLayout to prevent the user from expanding it manually
     * (either by dragging it directly or by scrolling the RecyclerView).
     */
    private fun lockAppBar(lock: Boolean) {
        if (mActivityBinding == null) {
            return
        }

        if (mRecyclerView != null && mRecyclerView!!.isNestedScrollingEnabled == !lock) {
            return
        }

        // Prevent the user from dragging the AppBar itself
        val layoutParams = mActivityBinding!!.appBar.layoutParams
        if (layoutParams is CoordinatorLayout.LayoutParams) {
            val coordinatorParams = layoutParams as CoordinatorLayout.LayoutParams
            var behavior: CoordinatorLayout.Behavior<*>? = coordinatorParams.behavior

            // If there's no behavior yet, attach the default one
            if (behavior == null) {
                behavior = AppBarLayout.Behavior()
                coordinatorParams.behavior = behavior
            }

            if (behavior is AppBarLayout.Behavior) {
                behavior.setDragCallback(object : AppBarLayout.Behavior.DragCallback() {
                    override fun canDrag(appBarLayout: AppBarLayout): Boolean {
                        // Block dragging if locked
                        return !lock
                    }
                })
            }
        }

        // Prevent the RecyclerView from pushing/pulling the AppBar when scrolling
        if (mRecyclerView != null) {
            mRecyclerView!!.isNestedScrollingEnabled = !lock
        }
    }

    /**
     * Protects the search against abusive deletion by the Android system during interface updates
     * (e.g., when closing a Dialog).
     */
    protected fun blockSearchResetForAWhile() {
        if (mBlockSearchReset) {
            return
        }

        mBlockSearchReset = true

        val shouldRestoreFocus = mWasSearchFocusedBeforeClick

        if (shouldRestoreFocus) {
            mIsSearchFocused = true

            val currentActivity = activity
            if (currentActivity != null && currentActivity.window != null) {
                mSearchView!!.postDelayed({
                    if (isAdded() && activity != null) {
                        mSearchView!!.requestFocus()
                        Utils.showKeyboard(requireActivity().window, mSearchView!!)
                    }
                }, Utils.UI_SETTLE_SHORT_DELAY_MS)
            }
        }

        mWasSearchFocusedBeforeClick = false

        val currentView = view
        if (currentView != null) {
            currentView.postDelayed({ mBlockSearchReset = false }, Utils.UI_SETTLE_MEDIUM_DELAY_MS)
        }
    }

    /**
     * {@code true} if the Search menu should be displayed. {@code false} otherwise.
     */
    protected open fun shouldShowSearchMenu(): Boolean {
        return true
    }

    /**
     * {@code true} if the Preview menu should be displayed. {@code false} otherwise.
     */
    protected open fun shouldShowPreviewMenu(): Boolean {
        return false
    }

    protected open fun onPreviewMenuClicked() {
        // Overridden by subclasses that display a preview action
    }

    /**
     * Called automatically in {@link #onResume()} when returning to this fragment after {@link #onStop()}.
     * Subclasses with dynamic preferences should override this method and also call it at the end of {@link #onCreate(Bundle)}.
     */
    protected open fun onRefreshPreferencesState() {
        // Overridden by subclasses
    }

    private fun isCardPreference(preference: Preference?): Boolean {
        return preference != null
            && preference !is PreferenceCategory
            && preference !is CustomAboutTitlePreference
    }

    /**
     * This method adjusts the space occupied by system elements (such as the status bar,
     * navigation bar or screen notch) and adjust the display of the application interface
     * accordingly.
     * <p>
     * Note: Not applicable for the {@link PermissionsManagementActivity.PermissionsManagementFragment}
     * fragment because it does not have a RecyclerView. Therefore, this fragment has its own method.
     */
    private fun applyWindowInsets() {
        InsetsUtils.doOnApplyWindowInsets(mActivityBinding!!.coordinatorLayout, object : InsetsUtils.OnApplyWindowInsetsListener {
            override fun onApply(v: View, insets: WindowInsetsCompat) {
                // Get the system bar and notch insets
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())

                v.setPadding(bars.left, bars.top, bars.right, 0)

                val padding = dpToPx(10f, mDisplayMetrics).toInt()
                mRecyclerView!!.setPadding(0, padding, 0, bars.bottom + padding)
            }
        })
    }

    /**
     * Initiates a fragment transaction with custom animations to replace the current fragment.
     * The new fragment is added to the back stack, allowing for back navigation, and custom
     * slide-in/slide-out or fade_in/fade-out animations are applied to transition between fragments.
     *
     * @param fragment The new fragment to be displayed.
     */
    protected fun animateAndShowFragment(fragment: Fragment) {
        val fragmentTransaction = requireActivity().supportFragmentManager.beginTransaction()

        if (ThemeUtils.areSystemAnimationsDisabled(requireContext())) {
            fragmentTransaction.setTransition(FragmentTransaction.TRANSIT_NONE)
        } else if (SettingsDAO.isFadeTransitionsEnabled(mPrefs)) {
            fragmentTransaction.setCustomAnimations(
                R.anim.fade_in, R.anim.fade_out,
                R.anim.fade_in, R.anim.fade_out)
        } else {
            fragmentTransaction.setCustomAnimations(
                R.anim.fragment_slide_from_right, R.anim.fragment_slide_to_left,
                R.anim.fragment_slide_from_left, R.anim.fragment_slide_to_right)
        }
        fragmentTransaction.replace(R.id.content_frame, fragment)
            .addToBackStack(null)
            .commit()
    }

    protected fun restoreCustomFileDialogIfNeeded(
        targetPrefKey: String, pref: Preference,
        launcher: ActivityResultLauncher<Intent>,
        onPreferenceDeleted: OnPreferenceDeleted?
    ) {

        if (mPendingFilePrefKey != null && mPendingFilePrefKey == targetPrefKey) {
            if (mActiveDialog == null || !mActiveDialog!!.isShowing) {
                selectCustomFile(pref, launcher, mPendingFilePath, mPendingFilePrefKey!!, mPendingFileIsFont, true, onPreferenceDeleted)
            }
        }
    }

    protected fun selectCustomFile(
        pref: Preference, launcher: ActivityResultLauncher<Intent>, fontPath: String?,
        prefKey: String, isFontFile: Boolean, isRestoring: Boolean,
        onPreferenceDeleted: OnPreferenceDeleted?
    ) {

        if (!isRestoring) {
            clearSearchFocus()
        }

        if (fontPath == null) {
            mKeepSearchOpenOnPause = true
            FileUtils.selectFile(launcher, isFontFile)
        } else {
            mPendingFilePrefKey = prefKey
            mPendingFilePath = fontPath
            mPendingFileIsFont = isFontFile

            mActiveDialog = CustomDialog.create(
                requireContext(),
                null,
                null,
                getString(if (isFontFile) R.string.custom_font_dialog_title else R.string.background_image_dialog_title),
                getString(if (isFontFile) R.string.custom_font_dialog_message else R.string.background_image_dialog_message),
                null,
                getString(if (isFontFile) R.string.label_new_font else R.string.label_new_image),
                DialogInterface.OnClickListener { d, w ->
                    mPendingFilePrefKey = null
                    mKeepSearchOpenOnPause = true
                    FileUtils.selectFile(launcher, isFontFile)
                },
                null,
                null,
                getString(R.string.delete),
                DialogInterface.OnClickListener { d, w ->
                    mPendingFilePrefKey = null

                    if (mIsSearchMode && isAdded()) {
                        blockSearchResetForAWhile()
                    }

                    mPrefs.edit().remove(prefKey).apply()
                    pref.setTitle(if (isFontFile) R.string.custom_font_title else R.string.background_image_title)
                    pref.setSummary(null as CharSequence?)

                    if (onPreferenceDeleted != null) {
                        onPreferenceDeleted.onDeleted()
                    }

                    val appContext = requireContext().applicationContext
                    val style = getAccentStyle()
                    val toastFont: Typeface?

                    if (KEY_GENERAL_FONT == prefKey) {
                        toastFont = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(mPrefs))
                    } else {
                        toastFont = getGeneralTypeface()
                    }

                    FileUtils.deleteCustomFile(appContext, style, toastFont, fontPath, isFontFile)
                },
                CustomDialog.OnDialogReady { alertDialog ->
                    alertDialog.setOnDismissListener {
                        mPendingFilePrefKey = null

                        if (mIsSearchMode && isAdded()) {
                            blockSearchResetForAWhile()
                        }
                    }
                },
                CustomDialog.SoftInputMode.NONE
            )

            mActiveDialog!!.show()
        }
    }

    /**
     * @return a dialog to be displayed after a restore or reset.
     */
    protected fun restartAppDialog(appContext: Context, isResettingApp: Boolean): AlertDialog {
        val dialog = CustomDialog.create(
            requireActivity(),
            null,
            AppCompatResources.getDrawable(requireContext(), if (isResettingApp) R.drawable.ic_reset_settings else R.drawable.ic_backup_restore),
            getString(if (isResettingApp) R.string.restart_app_dialog_title_for_reset else R.string.restart_app_dialog_title_for_restore),
            getString(R.string.restart_app_dialog_message),
            null,
            getString(android.R.string.ok),
            DialogInterface.OnClickListener { d, w ->
                NotificationUtils.clearAllNotifications(appContext)

                Utils.applyAppLanguage(SettingsDAO.getLanguageCode(mPrefs), isResettingApp)

                val restartIntent = Intent(appContext, DeskClock::class.java)
                restartIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                restartIntent.putExtra(EXTRA_UPDATE_WIDGETS, true)
                if (!isResettingApp) {
                    restartIntent.putExtra(EXTRA_UPDATE_ALARM_NOTIFICATIONS, true)
                }
                appContext.startActivity(restartIntent)
                Runtime.getRuntime().exit(0)
            },
            null,
            null,
            null,
            null,
            null,
            CustomDialog.SoftInputMode.NONE
        )

        dialog.setCancelable(false)

        return dialog
    }

    protected fun setupFeaturesPreference(multiSelectListPreference: MultiSelectListPreference?) {
        if (multiSelectListPreference == null) {
            return
        }

        val key = multiSelectListPreference.key
        val isAlarmOrTimerFeatures = KEY_ALARM_FEATURES_TO_DISPLAY == key || KEY_TIMER_FEATURES_TO_DISPLAY == key

        if (isAlarmOrTimerFeatures) {
            val hasFlash = DeviceUtils.hasBackFlash(requireContext())
            val hasVibrator = DeviceUtils.hasVibrator(requireContext())

            if (!hasFlash || !hasVibrator) {
                val currentEntries = multiSelectListPreference.entries
                val currentValues = multiSelectListPreference.entryValues

                if (currentEntries != null && currentValues != null) {
                    val newEntries = ArrayList<CharSequence>()
                    val newValues = ArrayList<CharSequence>()

                    for (i in currentValues.indices) {
                        val value = currentValues[i].toString()

                        val skipFlash = !hasFlash
                            && (VISIBLE_ALARM_FLASH == value
                            || VISIBLE_TIMER_FLASH == value
                            )

                        val skipVibrate = !hasVibrator
                            && (VISIBLE_ALARM_VIBRATE == value
                            || VISIBLE_VIBRATION_PATTERN == value
                            || VISIBLE_TIMER_VIBRATE == value
                            || VISIBLE_TIMER_VIBRATION_PATTERN == value
                            )

                        if (!skipFlash && !skipVibrate) {
                            newEntries.add(currentEntries[i])
                            newValues.add(currentValues[i])
                        }
                    }

                    multiSelectListPreference.entries = newEntries.toTypedArray()
                    multiSelectListPreference.entryValues = newValues.toTypedArray()
                }
            }

            sortMultiSelectListPreference(multiSelectListPreference)
        }
    }

    protected fun sortMultiSelectListPreference(multiSelectListPreference: MultiSelectListPreference?) {
        if (multiSelectListPreference == null) {
            return
        }

        val entries = multiSelectListPreference.entries
        val values = multiSelectListPreference.entryValues

        if (entries != null && values != null && entries.size > 1) {
            val entryValuePairs = ArrayList<Pair>()

            for (i in entries.indices) {
                entryValuePairs.add(Pair(entries[i], values[i]))
            }

            val collator = Collator.getInstance()
            collator.strength = Collator.PRIMARY

            Collections.sort(entryValuePairs, Comparator { pair1, pair2 ->
                collator.compare(pair1.entry.toString(), pair2.entry.toString())
            })

            val sortedEntries = arrayOfNulls<CharSequence>(entries.size)
            val sortedValues = arrayOfNulls<CharSequence>(values.size)

            for (i in entryValuePairs.indices) {
                sortedEntries[i] = entryValuePairs[i].entry
                sortedValues[i] = entryValuePairs[i].value
            }

            multiSelectListPreference.entries = sortedEntries
            multiSelectListPreference.entryValues = sortedValues
        }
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

    protected fun getGeneralTypeface(): Typeface {
        return mGeneralTypeface ?: Typeface.DEFAULT
    }

    protected fun isVibrationsEnabled(): Boolean {
        return mIsVibrationEnabled
    }

    protected fun getAccentStyle(): Int {
        return mAccentStyle
    }

    /**
     * Interface for updating preference when pressing the Delete button in the dialog box
     * that appears when a file is selected.
     */
    protected interface OnPreferenceDeleted {
        fun onDeleted()
    }

    /**
     * Internal class to store entry/value pairs
     */
    data class Pair(val entry: CharSequence, val value: CharSequence)
}
