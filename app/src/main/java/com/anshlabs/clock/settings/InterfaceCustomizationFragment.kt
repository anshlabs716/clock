// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.annotation.SuppressLint
import android.app.Activity.RESULT_OK
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.service.quicksettings.TileService

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.base.KeepAliveService
import com.anshlabs.clock.controller.Controller
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.WidgetDAO
import com.anshlabs.clock.settings.PreferencesDefaultValues
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_SYSTEM_LANGUAGE_CODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.TAB_TO_DISPLAY_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.TAB_TO_DISPLAY_CLOCK
import com.anshlabs.clock.settings.PreferencesDefaultValues.TAB_TO_DISPLAY_STOPWATCH
import com.anshlabs.clock.settings.PreferencesDefaultValues.TAB_TO_DISPLAY_TIMER
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TAB_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TAB_CLOCK
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TAB_STOPWATCH
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TAB_TIMER
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TAB_TO_DISPLAY
import com.anshlabs.clock.settings.PreferencesKeys.FILE_GENERAL_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_AUTO_NIGHT_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CARD_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CARD_BORDER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DARK_MODE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_FADE_TRANSITIONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_GENERAL_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_KEEP_SCREEN_ON
import com.anshlabs.clock.settings.PreferencesKeys.KEY_LANGUAGE_CODE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NIGHT_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TAB_ANIMATION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TAB_INDICATOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TAB_TITLE_VISIBILITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TAB_TO_DISPLAY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_THEME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TOOLBAR_TITLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VISIBLE_TABS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VIBRATIONS
import com.anshlabs.clock.tiles.AlarmTileService
import com.anshlabs.clock.tiles.StopwatchTileService
import com.anshlabs.clock.tiles.TimerTileService
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.widgets.DigitalAppWidgetProvider

import java.text.Collator
import java.util.ArrayList
import java.util.Collections
import java.util.Locale

class InterfaceCustomizationFragment : BaseSettingsScreenFragment(),
    Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener {

    private var mHasVibrator = false

    @JvmField
    var mThemePref: ListPreference? = null

    @JvmField
    var mDarkModePref: ListPreference? = null

    @JvmField
    var mGeneralFontPref: Preference? = null

    @JvmField
    var mCardBackgroundPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCardBorderPref: SwitchPreferenceCompat? = null

    @JvmField
    var mToolbarTitlePref: SwitchPreferenceCompat? = null

    @JvmField
    var mAccentColorPref: ListPreference? = null

    @JvmField
    var mAutoNightAccentColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mNightAccentColorPref: ListPreference? = null

    @JvmField
    var mVisibleTabsPref: MultiSelectListPreference? = null

    @JvmField
    var mTabToDisplayPref: ListPreference? = null

    @JvmField
    var mTabTitleVisibilityPref: ListPreference? = null

    @JvmField
    var mTabIndicatorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mTabAnimationPref: ListPreference? = null

    @JvmField
    var mLanguageCodePref: ListPreference? = null

    @JvmField
    var mVibrationPref: SwitchPreferenceCompat? = null

    @JvmField
    var mFadeTransitionsPref: SwitchPreferenceCompat? = null

    @JvmField
    var mKeepScreenOnPref: SwitchPreferenceCompat? = null

    private val fontPickerLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (isAdded && mIsSearchMode) {
                blockSearchResetForAWhile()
            }

            if (result.resultCode != RESULT_OK) {
                return@registerForActivityResult
            }

            val intent = result.data
            val sourceUri: Uri? = if (intent == null) null else intent.data
            if (sourceUri == null) {
                return@registerForActivityResult
            }

            val appContext: Context = requireContext().applicationContext
            val style = getAccentStyle()
            val font = getGeneralTypeface()
            val prefs: SharedPreferences = getPrefs()

            // Take persistent permission
            appContext.contentResolver.takePersistableUriPermission(sourceUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)

            val safeTitle = FileUtils.toSafeFileName(FILE_GENERAL_FONT)
            val oldFontPath = prefs.getString(KEY_GENERAL_FONT, null)

            AppExecutors.getBackgroundPool().execute {
                // Delete the old font if it exists
                FileUtils.clearFile(oldFontPath)

                // Clear the font cache
                ThemeUtils.removeFontFromCache(oldFontPath)

                // Copy the new font to the device's protected storage
                val copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle)

                // Save the new path
                if (copiedUri != null) {
                    prefs.edit().putString(KEY_GENERAL_FONT, copiedUri.path).apply()
                }

                AppExecutors.getMainThread().post {
                    if (copiedUri != null) {
                        val newFont = ThemeUtils.loadFont(copiedUri.path)
                        CustomToast.show(appContext, style, newFont, R.string.custom_font_toast_message_selected)
                    } else {
                        CustomToast.show(appContext, style, font, R.string.font_message_error)
                    }

                    if (!isAdded || mGeneralFontPref == null) {
                        return@post
                    }

                    if (copiedUri != null) {
                        mGeneralFontPref!!.setTitle(getString(R.string.custom_font_title_variant))
                    } else {
                        mGeneralFontPref!!.setTitle(getString(R.string.custom_font_title))
                    }
                }
            }
        }

    override fun getFragmentTitle(): String {
        return getString(R.string.interface_customization_settings)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appContext: Context = requireContext().applicationContext
        mHasVibrator = DeviceUtils.hasVibrator(appContext)

        addPreferencesFromResource(R.xml.settings_interface_customization)

        mThemePref = findPreference(KEY_THEME)
        mDarkModePref = findPreference(KEY_DARK_MODE)
        mGeneralFontPref = findPreference(KEY_GENERAL_FONT)
        mAccentColorPref = findPreference(KEY_ACCENT_COLOR)
        mCardBackgroundPref = findPreference(KEY_CARD_BACKGROUND)
        mCardBorderPref = findPreference(KEY_CARD_BORDER)
        mToolbarTitlePref = findPreference(KEY_TOOLBAR_TITLE)
        mAutoNightAccentColorPref = findPreference(KEY_AUTO_NIGHT_ACCENT_COLOR)
        mNightAccentColorPref = findPreference(KEY_NIGHT_ACCENT_COLOR)
        mVisibleTabsPref = findPreference(KEY_VISIBLE_TABS)
        mTabToDisplayPref = findPreference(KEY_TAB_TO_DISPLAY)
        mTabTitleVisibilityPref = findPreference(KEY_TAB_TITLE_VISIBILITY)
        mTabIndicatorPref = findPreference(KEY_TAB_INDICATOR)
        mTabAnimationPref = findPreference(KEY_TAB_ANIMATION)
        mLanguageCodePref = findPreference(KEY_LANGUAGE_CODE)
        mVibrationPref = findPreference(KEY_VIBRATIONS)
        mFadeTransitionsPref = findPreference(KEY_FADE_TRANSITIONS)
        mKeepScreenOnPref = findPreference(KEY_KEEP_SCREEN_ON)

        setupPreferences()

        sortListPreference(mAccentColorPref)
        sortListPreference(mNightAccentColorPref)
        sortListPreference(mTabAnimationPref)
        sortListPreference(mLanguageCodePref)

        onRefreshPreferencesState()
    }

    @SuppressLint("ThreadConstraint")
    override fun onResume() {
        super.onResume()

        restoreCustomFileDialogIfNeeded(KEY_GENERAL_FONT, mGeneralFontPref!!, fontPickerLauncher, null)

        if (isLanguageChanged) {
            WidgetUtils.updateAllDigitalWidgets(requireContext())
            Controller.getController().updateShortcuts()
            NotificationUtils.updateAlarmNotifications(
                requireContext().applicationContext,
                SettingsDAO.getLanguageCode(getPrefs()),
                SettingsDAO.getGlobalIntentId(getPrefs())
            )
            KeepAliveService.updateKeepAliveServiceNotification(
                requireContext().applicationContext, SettingsDAO.getLanguageCode(getPrefs()))
            isLanguageChanged = false
        }
    }

    @SuppressLint("ThreadConstraint")
    override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
        when (pref.key) {
            KEY_THEME, KEY_ACCENT_COLOR, KEY_DARK_MODE, KEY_NIGHT_ACCENT_COLOR, KEY_TAB_TITLE_VISIBILITY, KEY_TAB_TO_DISPLAY,
            KEY_TAB_ANIMATION -> {
                val listPreference = pref as ListPreference
                val index = listPreference.findIndexOfValue(newValue as String)
                listPreference.summary = listPreference.entries[index]
            }

            KEY_VIBRATIONS -> Utils.performHapticFeedback(view, true, HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            KEY_AUTO_NIGHT_ACCENT_COLOR, KEY_CARD_BACKGROUND, KEY_CARD_BORDER, KEY_FADE_TRANSITIONS, KEY_TOOLBAR_TITLE,
            KEY_TAB_INDICATOR, KEY_KEEP_SCREEN_ON ->
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            KEY_LANGUAGE_CODE -> {
                val index = mLanguageCodePref!!.findIndexOfValue(newValue as String)
                mLanguageCodePref!!.summary = mLanguageCodePref!!.entries[index]

                val languageCode = newValue as String

                if (languageCode == DEFAULT_SYSTEM_LANGUAGE_CODE) {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
                } else {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(languageCode))
                }

                isLanguageChanged = true
            }

            KEY_VISIBLE_TABS -> {
                @Suppress("UNCHECKED_CAST")
                val newSelectedTabs = newValue as Set<String>
                val oldSelectedTabs = SettingsDAO.getVisibleTabs(getPrefs())

                if (newSelectedTabs.isEmpty()) {
                    // This shouldn't happen because it's impossible to uncheck all the entries for this preference.
                    return false
                }

                updateVisibleTabsSummary(newSelectedTabs)

                updateTabToDisplayPreference(newSelectedTabs)

                val wasClockVisible = oldSelectedTabs.contains(PreferencesDefaultValues.VISIBLE_TAB_CLOCK)
                val isClockVisible = newSelectedTabs.contains(PreferencesDefaultValues.VISIBLE_TAB_CLOCK)

                // If the setting has changed (checked or unchecked) and the cities is displayed on the digital widget,
                // refresh it.
                if (wasClockVisible != isClockVisible && WidgetDAO.areWorldCitiesDisplayedOnDigitalWidget(getPrefs())) {
                    WidgetUtils.scheduleWidgetUpdate(requireContext(), DigitalAppWidgetProvider::class.java)
                }

                requireView().post {
                    // Update the shortcuts (the ones that appear when long-pressing the app icon)
                    Controller.getController().updateShortcuts()

                    // Update the tiles
                    if (SdkUtils.isAtLeastAndroid7()) {
                        TileService.requestListeningState(requireContext(), ComponentName(requireContext(), AlarmTileService::class.java))
                        TileService.requestListeningState(requireContext(), ComponentName(requireContext(), TimerTileService::class.java))
                        TileService.requestListeningState(requireContext(), ComponentName(requireContext(), StopwatchTileService::class.java))
                    }
                }
            }
        }

        val willTriggerActivityRecreation = when (pref.key) {
            KEY_THEME, KEY_DARK_MODE, KEY_GENERAL_FONT, KEY_ACCENT_COLOR, KEY_AUTO_NIGHT_ACCENT_COLOR, KEY_NIGHT_ACCENT_COLOR,
            KEY_CARD_BACKGROUND, KEY_CARD_BORDER, KEY_LANGUAGE_CODE, KEY_VIBRATIONS, KEY_FADE_TRANSITIONS -> true
            else -> false
        }

        if (willTriggerActivityRecreation) {
            mKeepSearchOpenOnPause = true

            if (mSearchView != null) {
                mSearchView!!.setOnQueryTextListener(null)
                mSearchView!!.setOnQueryTextFocusChangeListener(null)
            }
        } else {
            blockSearchResetForAWhile()

            if (view != null) {
                view!!.post {
                    if (isAdded) {
                        invalidatePreferencesVisibility()
                    }
                }
            }
        }

        return true
    }

    override fun onPreferenceClick(pref: Preference): Boolean {
        if (pref.key == KEY_GENERAL_FONT) {
            selectCustomFile(mGeneralFontPref!!, fontPickerLauncher,
                SettingsDAO.getGeneralFont(getPrefs()), KEY_GENERAL_FONT, true, false, null)
        }

        return true
    }

    override fun isPreferenceVisible(pref: Preference, key: String): Boolean {
        return when (key) {
            KEY_NIGHT_ACCENT_COLOR -> mAutoNightAccentColorPref!!.isChecked == false

            KEY_TAB_TO_DISPLAY, KEY_TAB_TITLE_VISIBILITY, KEY_TAB_INDICATOR, KEY_TAB_ANIMATION ->
                SettingsDAO.getVisibleTabs(getPrefs()).size > 1

            KEY_VIBRATIONS -> mHasVibrator

            else -> super.isPreferenceVisible(pref, key)
        }
    }

    override fun onRefreshPreferencesState() {
        updateVibrationState()
        invalidatePreferencesVisibility()
    }

    private fun updateVibrationState() {
        if (mVibrationPref != null && mHasVibrator) {
            //noinspection deprecation
            val isSystemHapticFeedbackEnabled = Settings.System.getInt(
                requireContext().contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 1

            if (isSystemHapticFeedbackEnabled) {
                mVibrationPref!!.isEnabled = true
                mVibrationPref!!.summary = getString(R.string.settings_vibration_summary)
            } else {
                mVibrationPref!!.isEnabled = false
                mVibrationPref!!.summary = getString(R.string.settings_vibration_disabled_summary)
            }
        }
    }

    private fun setupPreferences() {
        val visibleTabs = SettingsDAO.getVisibleTabs(getPrefs())

        mThemePref!!.summary = mThemePref!!.entry
        mThemePref!!.setOnPreferenceChangeListener(this)

        mDarkModePref!!.summary = mDarkModePref!!.entry
        mDarkModePref!!.setOnPreferenceChangeListener(this)

        mGeneralFontPref!!.setTitle(getString(
            if (SettingsDAO.getGeneralFont(getPrefs()) == null)
                R.string.custom_font_title
            else
                R.string.custom_font_title_variant))
        mGeneralFontPref!!.setOnPreferenceClickListener(this)

        mCardBackgroundPref!!.setOnPreferenceChangeListener(this)

        mCardBorderPref!!.setOnPreferenceChangeListener(this)

        mToolbarTitlePref!!.setOnPreferenceChangeListener(this)

        mAccentColorPref!!.summary = mAccentColorPref!!.entry
        mAccentColorPref!!.setOnPreferenceChangeListener(this)
        if (SettingsDAO.isAutoNightAccentColorEnabled(getPrefs())) {
            mAccentColorPref!!.setTitle(requireContext().getString(R.string.title_accent_color))
            mAccentColorPref!!.setDialogTitle(requireContext().getString(R.string.title_accent_color))
        } else {
            mAccentColorPref!!.setTitle(requireContext().getString(R.string.day_accent_color_title))
            mAccentColorPref!!.setDialogTitle(requireContext().getString(R.string.day_accent_color_title))
        }

        mAutoNightAccentColorPref!!.setOnPreferenceChangeListener(this)

        mNightAccentColorPref!!.summary = mNightAccentColorPref!!.entry
        mNightAccentColorPref!!.setOnPreferenceChangeListener(this)

        mTabTitleVisibilityPref!!.summary = mTabTitleVisibilityPref!!.entry
        mTabTitleVisibilityPref!!.setOnPreferenceChangeListener(this)

        mTabIndicatorPref!!.setOnPreferenceChangeListener(this)

        updateVisibleTabsSummary(visibleTabs)
        mVisibleTabsPref!!.setOnPreferenceChangeListener(this)

        updateTabToDisplayPreference(visibleTabs)
        mTabToDisplayPref!!.setOnPreferenceChangeListener(this)

        mTabAnimationPref!!.summary = mTabAnimationPref!!.entry
        mTabAnimationPref!!.setOnPreferenceChangeListener(this)


        setupLanguageCodePref()

        mVibrationPref!!.setOnPreferenceChangeListener(this)

        mFadeTransitionsPref!!.setOnPreferenceChangeListener(this)

        mKeepScreenOnPref!!.setOnPreferenceChangeListener(this)
    }

    private fun setupLanguageCodePref() {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        var currentLanguageCode = DEFAULT_SYSTEM_LANGUAGE_CODE

        if (appLocales.isEmpty() == false) {
            val currentLocale = appLocales.get(0)

            if (currentLocale != null) {
                val fullTag = currentLocale.toLanguageTag()
                var langOnly = currentLocale.language

                // Normalize legacy JVM language codes to modern ISO standards
                langOnly = when (langOnly) {
                    "iw" -> "he"
                    "in" -> "id"
                    "ji" -> "yi"
                    else -> langOnly
                }

                if (mLanguageCodePref!!.findIndexOfValue(fullTag) >= 0) {
                    currentLanguageCode = fullTag
                } else if (mLanguageCodePref!!.findIndexOfValue(langOnly) >= 0) {
                    currentLanguageCode = langOnly
                }
            }
        }

        mLanguageCodePref!!.value = currentLanguageCode

        val entry = mLanguageCodePref!!.entry
        if (entry != null) {
            mLanguageCodePref!!.summary = entry
        }

        mLanguageCodePref!!.setOnPreferenceChangeListener(this)
    }

    private fun sortListPreference(listPreference: ListPreference?) {
        if (listPreference != null) {

            val entries = listPreference.entries
            val values = listPreference.entryValues

            if (entries != null && values != null && entries.size > 1) {
                // Create a list of (entry, value) pairs to sort
                val entryValuePairs: MutableList<BaseSettingsScreenFragment.Pair> = ArrayList()

                // Add the first entry and value that should not be sorted
                entryValuePairs.add(BaseSettingsScreenFragment.Pair(entries[0], values[0]))

                // Add the rest of the entries and values to sort (starting from the second element)
                for (i in 1 until entries.size) {
                    entryValuePairs.add(BaseSettingsScreenFragment.Pair(entries[i], values[i]))
                }

                val collator = Collator.getInstance()
                collator.strength = Collator.PRIMARY

                // Sort elements starting from second (index 1)
                val remainingPairs = entryValuePairs.subList(1, entryValuePairs.size)
                Collections.sort(remainingPairs) { pair1, pair2 ->
                    collator.compare(pair1.entry.toString(), pair2.entry.toString())
                }

                val sortedEntries = arrayOfNulls<CharSequence>(entries.size)
                val sortedValues = arrayOfNulls<CharSequence>(values.size)

                // Place first entry and value (unsorted)
                sortedEntries[0] = entryValuePairs[0].entry
                sortedValues[0] = entryValuePairs[0].value

                // Copy sorted items
                for (i in 1 until entryValuePairs.size) {
                    sortedEntries[i] = entryValuePairs[i].entry
                    sortedValues[i] = entryValuePairs[i].value
                }

                // Update entries and sorted values in the ListPreference
                listPreference.entries = sortedEntries
                listPreference.entryValues = sortedValues
            }
        }
    }

    /**
     * Updates the summary of the "Visible tabs" preference to reflect the currently selected tabs.
     *
     * <p>The summary text is dynamically generated by concatenating the names of the visible tabs in their strict visual order
     * (e.g., "Alarm - Clock - Timer").</p>
     *
     * @param selectedTabs A set containing the string values of the currently visible tabs.
     */
    private fun updateVisibleTabsSummary(selectedTabs: Set<String>) {
        if (mVisibleTabsPref == null) return

        val labels: MutableList<String> = ArrayList()

        if (selectedTabs.contains(VISIBLE_TAB_ALARM)) {
            labels.add(getString(R.string.menu_alarm))
        }

        if (selectedTabs.contains(VISIBLE_TAB_CLOCK)) {
            labels.add(getString(R.string.menu_clock))
        }

        if (selectedTabs.contains(VISIBLE_TAB_TIMER)) {
            labels.add(getString(R.string.menu_timer))
        }

        if (selectedTabs.contains(VISIBLE_TAB_STOPWATCH)) {
            labels.add(getString(R.string.menu_stopwatch))
        }

        val summary = java.lang.String.join(" - ", labels)

        mVisibleTabsPref!!.summary = summary
    }

    /**
     * Updates the "Tab to display" preference based on the currently visible tabs.
     *
     * <p>If only one tab is visible, this preference is hidden as it becomes redundant.
     * Otherwise, it dynamically populates the available options (always including "Last tab used") and ensures they follow
     * the standard visual order.</p>
     *
     * <p>If the previously selected default tab is no longer visible, it automatically falls back to
     * the "Last tab used" option.</p>
     *
     * @param visibleTabs A set containing the string values of the currently visible tabs.
     */
    private fun updateTabToDisplayPreference(visibleTabs: Set<String>) {
        // Scenario where only one tab is visible.
        if (visibleTabs.size <= 1) {
            if (visibleTabs.isEmpty() == false) {
                val singleTab = visibleTabs.iterator().next()
                val value = when (singleTab) {
                    VISIBLE_TAB_ALARM -> TAB_TO_DISPLAY_ALARM
                    VISIBLE_TAB_CLOCK -> TAB_TO_DISPLAY_CLOCK
                    VISIBLE_TAB_TIMER -> TAB_TO_DISPLAY_TIMER
                    VISIBLE_TAB_STOPWATCH -> TAB_TO_DISPLAY_STOPWATCH
                    else -> DEFAULT_TAB_TO_DISPLAY
                }

                mTabToDisplayPref!!.value = value
            }

            return
        }

        val entries: MutableList<CharSequence> = ArrayList()
        val entryValues: MutableList<CharSequence> = ArrayList()

        // "Last tab used" is always available
        entries.add(getString(R.string.last_tab_used_title))
        entryValues.add(DEFAULT_TAB_TO_DISPLAY)

        // Follow the visual order (Alarm -> Clock -> Timer -> Stopwatch)
        if (visibleTabs.contains(VISIBLE_TAB_ALARM)) {
            entries.add(getString(R.string.menu_alarm))
            entryValues.add(TAB_TO_DISPLAY_ALARM)
        }

        if (visibleTabs.contains(VISIBLE_TAB_CLOCK)) {
            entries.add(getString(R.string.menu_clock))
            entryValues.add(TAB_TO_DISPLAY_CLOCK)
        }

        if (visibleTabs.contains(VISIBLE_TAB_TIMER)) {
            entries.add(getString(R.string.menu_timer))
            entryValues.add(TAB_TO_DISPLAY_TIMER)
        }

        if (visibleTabs.contains(VISIBLE_TAB_STOPWATCH)) {
            entries.add(getString(R.string.menu_stopwatch))
            entryValues.add(TAB_TO_DISPLAY_STOPWATCH)
        }

        // Apply the new lists to mTabToDisplayPref
        mTabToDisplayPref!!.setEntries(entries.toTypedArray())
        mTabToDisplayPref!!.setEntryValues(entryValues.toTypedArray())

        var currentValue = mTabToDisplayPref!!.value
        if (currentValue == null) {
            currentValue = DEFAULT_TAB_TO_DISPLAY
        }

        if (currentValue != DEFAULT_TAB_TO_DISPLAY && !entryValues.contains(currentValue)) {
            mTabToDisplayPref!!.value = DEFAULT_TAB_TO_DISPLAY
            currentValue = DEFAULT_TAB_TO_DISPLAY
        }

        val index = mTabToDisplayPref!!.findIndexOfValue(currentValue)
        if (index >= 0) {
            mTabToDisplayPref!!.summary = mTabToDisplayPref!!.entries[index]
        }
    }

    companion object {
        private var isLanguageChanged = false
    }
}
