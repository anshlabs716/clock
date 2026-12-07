// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.base

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.DisplayMetrics

import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowCompat

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.settings.BackupAndRestoreManager
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.BLACK_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.BLUE_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.BLUE_GRAY_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.BROWN_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.DARK_THEME
import com.anshlabs.clock.settings.PreferencesDefaultValues.GREEN_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.INDIGO_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.LIGHT_THEME
import com.anshlabs.clock.settings.PreferencesDefaultValues.ORANGE_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.PINK_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.PURPLE_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.RED_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.SYSTEM_THEME
import com.anshlabs.clock.settings.PreferencesDefaultValues.YELLOW_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_AUTO_NIGHT_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CARD_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CARD_BORDER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DARK_MODE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_FADE_TRANSITIONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_GENERAL_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NIGHT_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_THEME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VIBRATIONS
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

import java.util.Locale
import java.util.WeakHashMap

/**
 * Base activity that ensures consistent theme, accent color, and locale settings
 * across all activities in the app.
 * <p>
 * This class handles:
 * <ul>
 *     <li>Applying the correct theme and accent color on creation</li>
 *     <li>Applying the selected locale/language</li>
 *     <li>Registering a shared preferences listener to dynamically recreate the activity
 *         when user settings change (e.g., dark mode, accent color, language, etc.)</li>
 *     <li>Unregistering the listener on destruction to prevent memory leaks</li>
 * </ul>
 * <p>
 */
open class BaseActivity : AppCompatActivity() {

    private lateinit var mDataModel: DataModel
    private lateinit var mUiDataModel: UiDataModel
    private lateinit var mPrefs: SharedPreferences
    private lateinit var mDisplayMetrics: DisplayMetrics
    private var mGeneralFontPath: String? = null
    private var mGeneralTypeface: Typeface? = null
    private var mGeneralBoldTypeface: Typeface? = null
    private lateinit var mLocale: Locale
    private var mIsTablet = false
    private var mIsPortrait = false
    private var mIsLandscape = false
    private var mIsRtl = false
    private var mIsNight = false
    private var mIsCardBackgroundDisplayed = false
    private var mIsCardBorderDisplayed = false
    private var mIsAmoled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        mDataModel = DataModel.getDataModel()
        mUiDataModel = UiDataModel.getUiDataModel()
        mPrefs = DeskClockApplication.getDefaultSharedPreferences(Utils.getSafeStorageContext(this))
        mDisplayMetrics = resources.displayMetrics
        mGeneralFontPath = SettingsDAO.getGeneralFont(mPrefs)
        mLocale = Utils.getLocaleFromContext(this)
        mIsTablet = ThemeUtils.isTablet()
        mIsPortrait = ThemeUtils.isPortrait()
        mIsLandscape = ThemeUtils.isLandscape()
        mIsRtl = ThemeUtils.isRTL(this)
        mIsNight = ThemeUtils.isNight(resources)
        mIsCardBackgroundDisplayed = SettingsDAO.isCardBackgroundDisplayed(mPrefs)
        mIsCardBorderDisplayed = SettingsDAO.isCardBorderDisplayed(mPrefs)
        mIsAmoled = SettingsDAO.getDarkMode(mPrefs) == AMOLED_DARK_MODE

        ThemeUtils.setActivityEnterTransition(this, SettingsDAO.isFadeTransitionsEnabled(mPrefs))

        applyThemeAndAccentColor()

        // To manually manage insets
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Display within the cutout area
        ThemeUtils.allowDisplayCutout(window)

        super.onCreate(savedInstanceState)

        registerThemeListener()
    }

    override fun onDestroy() {
        unregisterThemeListener()

        super.onDestroy()
    }

    /**
     * Apply the theme and the accent color to the activities.
     */
    private fun applyThemeAndAccentColor() {
        val theme = SettingsDAO.getTheme(mPrefs)
        val darkMode = SettingsDAO.getDarkMode(mPrefs)
        val accentColor = SettingsDAO.getAccentColor(mPrefs)
        val isAutoNightAccentColorEnabled = SettingsDAO.isAutoNightAccentColorEnabled(mPrefs)
        val nightAccentColor = SettingsDAO.getNightAccentColor(mPrefs)

        applyAmoledTheme(theme, darkMode)

        applyAccentColor(isAutoNightAccentColorEnabled, accentColor, nightAccentColor, darkMode)

        applyNavigationBarColor(darkMode)
    }

    /**
     * Apply the AMOLED theme to the activities if the device is set to night mode.
     */
    private fun applyAmoledTheme(theme: String, darkMode: String) {
        if (darkMode == AMOLED_DARK_MODE && theme != SYSTEM_THEME && theme != LIGHT_THEME) {
            setTheme(R.style.AmoledTheme)
        }
    }

    /**
     * Sets the accent color theme for the specified activity based on user preferences.
     * <p>
     * Chooses between the regular and night accent color depending on the current theme
     * and whether auto-night accent color is enabled.</p>
     *
     * @param isAutoNightAccentColorEnabled True if automatic night accent color is enabled.
     * @param accentColor                   The regular accent color value.
     * @param nightAccentColor              The night accent color value.
     */
    private fun applyAccentColor(
        isAutoNightAccentColorEnabled: Boolean, accentColor: String, nightAccentColor: String,
        darkMode: String
    ) {

        val color = if (isAutoNightAccentColorEnabled) accentColor
        else if (mIsNight) nightAccentColor else accentColor

        when (color) {
            BLACK_ACCENT_COLOR -> setTheme(R.style.BlackAccentColor)
            BLUE_ACCENT_COLOR -> setTheme(R.style.BlueAccentColor)
            BLUE_GRAY_ACCENT_COLOR -> setTheme(R.style.BlueGrayAccentColor)
            BROWN_ACCENT_COLOR -> setTheme(R.style.BrownAccentColor)
            GREEN_ACCENT_COLOR -> setTheme(R.style.GreenAccentColor)
            INDIGO_ACCENT_COLOR -> setTheme(R.style.IndigoAccentColor)
            ORANGE_ACCENT_COLOR -> setTheme(R.style.OrangeAccentColor)
            PINK_ACCENT_COLOR -> setTheme(R.style.PinkAccentColor)
            PURPLE_ACCENT_COLOR -> setTheme(R.style.PurpleAccentColor)
            RED_ACCENT_COLOR -> setTheme(R.style.RedAccentColor)
            YELLOW_ACCENT_COLOR -> setTheme(R.style.YellowAccentColor)
        }

        if (mIsNight && darkMode == AMOLED_DARK_MODE) {
            window.decorView.setBackgroundColor(Color.BLACK)
        }
    }

    /**
     * Applies a color to the navigation bar for activities.
     */
    @Suppress("deprecation")
    private fun applyNavigationBarColor(darkMode: String) {
        if (SdkUtils.isAtLeastAndroid10()) {
            if (this is DeskClock) {
                enableEdgeToEdge()
                window.setNavigationBarContrastEnforced(false)
            }
        } else {
            val isPhoneInLandscapeMode = !mIsTablet && mIsLandscape
            val isCardBackgroundDisplayed = SettingsDAO.isCardBackgroundDisplayed(mPrefs)

            if (mIsNight && darkMode == AMOLED_DARK_MODE) {
                window.navigationBarColor = Color.BLACK
            } else if (this is DeskClock) {
                window.navigationBarColor = MaterialColors.getColor(this, if (isPhoneInLandscapeMode || !isCardBackgroundDisplayed
                ) android.R.attr.colorBackground
                else com.google.android.material.R.attr.colorSurface, Color.BLACK)
            } else {
                window.navigationBarColor = MaterialColors.getColor(this, android.R.attr.colorBackground, Color.BLACK)
            }
        }
    }

    /**
     * Sets the night mode of AppCompatDelegate according to the selected theme.
     * <ul>
     *     <li>SYSTEM_THEME: follows the Android system setting.</li>
     *     <li>LIGHT_THEME: forces light mode.</li>
     *     <li>DARK_THEME: forces dark mode.</li>
     * </ul>
     *
     * @param theme The theme value (corresponding to {@code KEY_THEME}) to apply.
     */
    private fun applySystemNightMode(theme: String) {
        when (theme) {
            SYSTEM_THEME -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            LIGHT_THEME -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            DARK_THEME -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        }
    }

    /**
     * Registers a SharedPreferences listener on the given activity to monitor UI-related settings.
     * Triggers appropriate actions (theme update, locale change, etc.) when preferences change.
     * Automatically recreates the activity when needed (e.g., on accent color, language, or theme change).
     *
     */
    private fun registerThemeListener() {
        // Avoid registering the listener multiple times for the same prefs
        if (mListenerMap.containsKey(this)) {
            return
        }

        // Important: we use a cached map of preference values to avoid unnecessary activity recreation.
        // Without this check, any preference change (even with the same value) triggers recreate(),
        // which causes significant slowdown when opening the settings screen,
        // especially on low-end devices due to how Preferences are initialized.
        val cachedValues: MutableMap<String, Any?> = try {
            Utils.initCachedValues(SUPPORTED_PREF_KEYS) { key -> getPreferenceValue(key) } as MutableMap<String, Any?>
        } catch (t: Throwable) {
            LogUtils.e("BaseActivity: initCachedValues failed", t)
            mutableMapOf()
        }

        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
            if (BackupAndRestoreManager.isRestoringBackupOrIsResettingApp
                || key == null
                || !cachedValues.containsKey(key)
            ) {
                return@OnSharedPreferenceChangeListener
            }

            val oldValue = cachedValues[key]
            val newValue = getPreferenceValue(key)

            val changed = (newValue == null && oldValue != null) || (newValue != null && newValue != oldValue)

            // If the value has not changed, do nothing
            if (!changed) {
                return@OnSharedPreferenceChangeListener
            }

            cachedValues[key] = newValue

            when (key) {
                KEY_THEME -> {
                    val getTheme = SettingsDAO.getTheme(sharedPreferences)
                    applySystemNightMode(getTheme)
                }

                KEY_GENERAL_FONT, KEY_ACCENT_COLOR -> recreate()

                KEY_DARK_MODE, KEY_NIGHT_ACCENT_COLOR -> {
                    if (mIsNight) {
                        recreate()
                    }
                }

                // Add a short delay to have a smooth animation when the setting is a switch button
                else -> AppExecutors.getMainThread().postDelayed({
                    if (!isFinishing && !isDestroyed) {
                        recreate()
                    }
                }, 300)
            }
        }

        mPrefs.registerOnSharedPreferenceChangeListener(listener)
        mListenerMap[this] = listener
    }

    /**
     * Unregisters the internal listener to avoid memory leaks.
     */
    private fun unregisterThemeListener() {
        val registeredListener = mListenerMap.remove(this)
        if (registeredListener != null) {
            mPrefs.unregisterOnSharedPreferenceChangeListener(registeredListener)
        }
    }

    /**
     * Retrieves the value of the preference associated with the given key from SharedPreferences,
     * returning a suitable default value based on the key.
     *
     * @param key The preference key to retrieve.
     */
    private fun getPreferenceValue(key: String): Any? {
        return when (key) {
            KEY_THEME -> SettingsDAO.getTheme(mPrefs)
            KEY_DARK_MODE -> SettingsDAO.getDarkMode(mPrefs)
            KEY_GENERAL_FONT -> SettingsDAO.getGeneralFont(mPrefs)
            KEY_ACCENT_COLOR -> SettingsDAO.getAccentColor(mPrefs)
            KEY_AUTO_NIGHT_ACCENT_COLOR -> SettingsDAO.isAutoNightAccentColorEnabled(mPrefs)
            KEY_NIGHT_ACCENT_COLOR -> SettingsDAO.getNightAccentColor(mPrefs)
            KEY_CARD_BACKGROUND -> SettingsDAO.isCardBackgroundDisplayed(mPrefs)
            KEY_CARD_BORDER -> SettingsDAO.isCardBorderDisplayed(mPrefs)
            KEY_VIBRATIONS -> SettingsDAO.isVibrationsEnabled(mPrefs)
            KEY_FADE_TRANSITIONS -> SettingsDAO.isFadeTransitionsEnabled(mPrefs)
            else -> null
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

    // Property aliases so converted call sites can use either accessor style
    @get:JvmName("prefsValue")
    protected val prefs: SharedPreferences
        get() = mPrefs

    @get:JvmName("displayMetricsValue")
    protected val displayMetrics: DisplayMetrics
        get() = mDisplayMetrics

    @get:JvmName("generalTypefaceValue")
    protected val generalTypeface: Typeface
        get() = getGeneralTypeface()

    @get:JvmName("generalBoldTypefaceValue")
    protected val generalBoldTypeface: Typeface
        get() = getGeneralBoldTypeface()

    protected fun getDisplayMetrics(): DisplayMetrics {
        return mDisplayMetrics
    }

    protected fun getLocale(): Locale {
        return mLocale
    }

    /**
     * Gets the general typeface using lazy loading.
     * We load it only when requested to prevent blocking the main thread during app startup.
     * By the time this is called, DeskClock has usually already preloaded it asynchronously into the cache.
     *
     * @return The general Typeface.
     */
    protected fun getGeneralTypeface(): Typeface {
        if (mGeneralTypeface == null) {
            mGeneralTypeface = ThemeUtils.loadFont(mGeneralFontPath)
            if (mGeneralTypeface == null) {
                mGeneralTypeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
        }
        return mGeneralTypeface!!
    }

    /**
     * Gets the bold general typeface using lazy loading.
     * We load it only when requested to prevent blocking the main thread during app startup.
     * By the time this is called, DeskClock has usually already preloaded it asynchronously into the cache.
     *
     * @return The bold general Typeface.
     */
    protected fun getGeneralBoldTypeface(): Typeface {
        if (mGeneralBoldTypeface == null) {
            mGeneralBoldTypeface = ThemeUtils.boldTypeface(mGeneralFontPath)
        }

        return mGeneralBoldTypeface!!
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

    protected fun isNight(): Boolean {
        return mIsNight
    }

    protected open fun getActiveAccentColor(): String {
        return ThemeUtils.getActiveAccentColor(
            this,
            SettingsDAO.isAutoNightAccentColorEnabled(mPrefs),
            SettingsDAO.getNightAccentColor(mPrefs),
            SettingsDAO.getAccentColor(mPrefs)
        )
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

    companion object {
        /**
         * List of supported preference keys for theme and UI settings management.
         * <p>
         * This list is used to monitor only relevant keys within
         * {@link #registerThemeListener()} to optimize change handling.</p>
         */
        private val SUPPORTED_PREF_KEYS = listOf(
            KEY_THEME, KEY_DARK_MODE, KEY_GENERAL_FONT, KEY_ACCENT_COLOR, KEY_AUTO_NIGHT_ACCENT_COLOR, KEY_NIGHT_ACCENT_COLOR,
            KEY_CARD_BACKGROUND, KEY_CARD_BORDER, KEY_VIBRATIONS, KEY_FADE_TRANSITIONS
        )

        /**
         * Map to store listeners by SharedPreferences so they can be removed cleanly
         */
        private val mListenerMap =
            WeakHashMap<Activity, SharedPreferences.OnSharedPreferenceChangeListener>()
    }
}
