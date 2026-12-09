/*
 * Copyright (C) 2009 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.SystemClock
import android.text.format.DateUtils.SECOND_IN_MILLIS
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.graphics.Insets
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.viewpager.widget.ViewPager
import androidx.viewpager.widget.ViewPager.OnPageChangeListener
import androidx.viewpager.widget.ViewPager.SCROLL_STATE_DRAGGING
import androidx.viewpager.widget.ViewPager.SCROLL_STATE_IDLE
import androidx.viewpager.widget.ViewPager.SCROLL_STATE_SETTLING

import com.anshlabs.clock.alarms.AlarmFragment
import com.anshlabs.clock.alarms.AlarmStateManager
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseActivity
import com.anshlabs.clock.base.DeskClockFragment
import com.anshlabs.clock.base.KeepAliveService
import com.anshlabs.clock.base.RunnableFragment
import com.anshlabs.clock.data.DataModel.SilentSetting
import com.anshlabs.clock.data.OnSilentSettingsListener
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.DeskClockBinding
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.settings.PermissionsManagementActivity
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TAB_TITLE_VISIBILITY
import com.anshlabs.clock.settings.PreferencesDefaultValues.TAB_ANIMATION_CUBE
import com.anshlabs.clock.settings.PreferencesDefaultValues.TAB_ANIMATION_DEPTH
import com.anshlabs.clock.settings.PreferencesDefaultValues.TAB_ANIMATION_FLIP
import com.anshlabs.clock.settings.PreferencesDefaultValues.TAB_ANIMATION_GATE
import com.anshlabs.clock.settings.PreferencesDefaultValues.TAB_ANIMATION_ZOOM_OUT
import com.anshlabs.clock.settings.PreferencesDefaultValues.TAB_TITLE_VISIBILITY_NEVER
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TAB_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CENTRAL_FAB_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ESSENTIAL_PERMISSIONS_GRANTED
import com.anshlabs.clock.settings.PreferencesKeys.KEY_IS_FIRST_LAUNCH
import com.anshlabs.clock.settings.PreferencesKeys.KEY_KEEP_SCREEN_ON
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SIDE_FAB_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TAB_ANIMATION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TAB_INDICATOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TAB_TITLE_VISIBILITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TOOLBAR_TITLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VISIBLE_TABS
import com.anshlabs.clock.settings.SettingsActivity
import com.anshlabs.clock.setup.FirstLaunch
import com.anshlabs.clock.stopwatch.StopwatchFragment
import com.anshlabs.clock.stopwatch.StopwatchReceiver
import com.anshlabs.clock.timer.TimerService
import com.anshlabs.clock.uicomponents.CustomTooltip
import com.anshlabs.clock.uicomponents.FabContainer
import com.anshlabs.clock.uicomponents.FragmentTabPagerAdapter
import com.anshlabs.clock.uicomponents.pagetransformers.CubePageTransformer
import com.anshlabs.clock.uicomponents.pagetransformers.DepthPageTransformer
import com.anshlabs.clock.uicomponents.pagetransformers.FlipPageTransformer
import com.anshlabs.clock.uicomponents.pagetransformers.GatePageTransformer
import com.anshlabs.clock.uicomponents.pagetransformers.ZoomOutPageTransformer
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.uicomponents.toast.SnackbarManager
import com.anshlabs.clock.uidata.TabListener
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.uidata.UiDataModel.Tab.ALARMS
import com.anshlabs.clock.uidata.UiDataModel.Tab.CLOCKS
import com.anshlabs.clock.uidata.UiDataModel.Tab.STOPWATCH
import com.anshlabs.clock.uidata.UiDataModel.Tab.TIMERS
import com.anshlabs.clock.utils.AnimatorUtils
import com.anshlabs.clock.utils.AnimatorUtils.Companion.getScaleAnimator
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.NotificationUtils.Companion.EXTRA_UPDATE_ALARM_NOTIFICATIONS
import com.anshlabs.clock.utils.PermissionUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.utils.WidgetUtils.Companion.EXTRA_UPDATE_WIDGETS
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationItemView
import com.google.android.material.bottomnavigation.BottomNavigationMenuView
import com.google.android.material.color.MaterialColors
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.snackbar.Snackbar

import java.util.HashSet

/**
 * The main activity of the application which displays 4 different tabs contains alarms, world
 * clocks, timers and stopwatch.
 */
open class DeskClock : BaseActivity(), FabContainer {

    private lateinit var mBinding: DeskClockBinding

    private var mGeneralTypeface: Typeface? = null
    private var mFontPath: String? = null
    private var mIsToolBarDisplayed = false
    private var mLastFabClickTime = 0L

    private var mKeepAndroidOpenDialog: AlertDialog? = null

    /**
     * Shrinks the FAB, left FAB and right FAB to nothing.
     */
    private val mHideAnimation = AnimatorSet()

    /**
     * Grows the FAB, left FAB and right FAB to natural sizes.
     */
    private val mShowAnimation = AnimatorSet()

    /**
     * Hides, updates, and shows only the FAB; the buttons are untouched.
     */
    private val mUpdateFabOnlyAnimation = AnimatorSet()

    /**
     * Hides, updates, and shows only the left FAB and right FAB.
     */
    private val mUpdateButtonsOnlyAnimation = AnimatorSet()

    /**
     * Automatically starts the {@link #mShowAnimation} after {@link #mHideAnimation} ends.
     */
    private val mAutoStartShowListener: AnimatorListenerAdapter = AutoStartShowListener()

    /**
     * Updates the user interface to reflect the selected tab from the backing model.
     */
    private val mTabChangeWatcher: TabListener = TabChangeWatcher()

    /**
     * Shows/hides a snackbar explaining which setting is suppressing alarms from firing.
     */
    private val mSilentSettingChangeWatcher: OnSilentSettingsListener = SilentSettingChangeWatcher()

    /**
     * Displays a snackbar explaining why alarms may not fire or may fire silently.
     */
    private var mShowSilentSettingSnackbarRunnable: Runnable? = null

    /**
     * The current display state of the FAB.
     */
    private var mFabState = FabState.SHOWING

    /**
     * Generates the fragments that are displayed by the FragmentTabPager.
     */
    private var mFragmentTabPagerAdapter: FragmentTabPagerAdapter? = null

    /**
     * {@code true} when a settings change necessitates recreating this activity.
     */
    private var mShouldRecreate = false

    /**
     * {@code true} to ignore the next menu invalidation.
     *
     * <p>This acts as a workaround for an Android framework bug where dismissing a
     * DialogFragment (or BottomSheetDialogFragment) incorrectly triggers a menu
     * invalidation on the host Activity, causing expanded action views (like a
     * SearchView) to unexpectedly collapse.</p>
     *
     * @see <a href="https://issuetracker.google.com/issues/244854449#comment3">Google Issue Tracker #244854449</a>
     */
    private var mIgnoreNextMenuInvalidation = false

    /**
     * {@code true} when the user is actively scrolling between tabs.
     */
    private var mIsScrollingTabs = false

    /**
     * Listener registered to observe changes in relevant app settings.
     * Used to trigger activity recreation only when relevant values actually change.
     */
    private var mPrefListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)

        val `override` = getConfigurationForAreaAboveCutout(newBase)
        if (`override` != null) {
            try {
                applyOverrideConfiguration(`override`)
            } catch (e: IllegalStateException) {
                // The resources are already in use, keep the default layouts
                LogUtils.e("Unable to use the area above the display cutout", e)
            }
        }
    }

    override fun onNewIntent(newIntent: Intent) {
        super.onNewIntent(newIntent)

        // Fragments may query the latest intent for information, so update the intent.
        setIntent(newIntent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        restoreStateAfterDebugDeployment()

        val intent = this.intent
        if (intent != null) {
            if (intent.getBooleanExtra(EXTRA_UPDATE_WIDGETS, false)) {
                WidgetUtils.updateAllWidgets(this)
                intent.removeExtra(EXTRA_UPDATE_WIDGETS)
            }

            if (intent.getBooleanExtra(EXTRA_UPDATE_ALARM_NOTIFICATIONS, false)) {
                NotificationUtils.updateAlarmNotifications(
                    this, SettingsDAO.getLanguageCode(getPrefs()), SettingsDAO.getGlobalIntentId(getPrefs()))
                intent.removeExtra(EXTRA_UPDATE_ALARM_NOTIFICATIONS)
            }
        }

        mBinding = DeskClockBinding.inflate(layoutInflater)

        if (isFirstLaunch()) {
            return
        }

        mFontPath = SettingsDAO.getGeneralFont(getPrefs())
        val digitalClockFont = SettingsDAO.getDigitalClockFont(getPrefs())
        val timerDurationFont = SettingsDAO.getTimerDurationFont(getPrefs())
        val alarmFont = SettingsDAO.getAlarmFont(getPrefs())
        val stopwatchFont = SettingsDAO.getStopwatchFont(getPrefs())

        mIsToolBarDisplayed = SettingsDAO.isToolbarTitleDisplayed(getPrefs())

        setContentView(mBinding.root)

        mBinding.deskClockBottomMenu.menu.findItem(R.id.page_clock)?.icon =
            com.anshlabs.clock.uicomponents.LiveTabClockDrawable.forDensity(resources.displayMetrics.density)

        applyWindowInsets()

        if (savedInstanceState == null && intent != null && Intent.ACTION_MAIN == intent.action) {
            getUiDataModel().applyDefaultTabPreference()
        }

        configureViewPager()

        configureFabAndButtons()

        displayKeepAndroidOpenDialogIfUnread()

        registerPrefListener()

        // Asynchronously preload all fonts into ThemeUtils's memory cache.
        // This prevents UI freezing (jank) on the main thread at startup, and allows BaseActivity
        // and Fragments to instantly retrieve these fonts later without heavy disk I/O.
        AppExecutors.getBackgroundPool().execute {
            mGeneralTypeface = ThemeUtils.loadFont(mFontPath)
            ThemeUtils.boldTypeface(mFontPath)
            ThemeUtils.loadFont(digitalClockFont)
            ThemeUtils.loadFont(timerDurationFont)
            ThemeUtils.boldTypeface(alarmFont)
            ThemeUtils.loadFont(stopwatchFont)

            AppExecutors.getMainThread().post {
                if (isFinishing || isDestroyed) {
                    return@post
                }

                configureToolbar()

                configureBottomNavigationView()

                applyBottomNavTooltips()
            }
        }
    }

    override fun onStart() {
        super.onStart()

        getDataModel().addSilentSettingsListener(mSilentSettingChangeWatcher)
    }

    override fun onResume() {
        super.onResume()

        // Remember the current tab
        val oldTab = getUiDataModel().getSelectedTab()

        // Remove the listener to prevent the ViewPager from crashing when the tabs visibility has been changed
        getUiDataModel().removeTabListener(mTabChangeWatcher)

        val tabsChanged = getUiDataModel().updateActiveTabs()

        // Clear the fragment cache and notify the ViewPager if the tabs visibility has been changed
        if (tabsChanged) {
            mFragmentTabPagerAdapter!!.clearCache()
            mFragmentTabPagerAdapter!!.notifyDataSetChanged()

            mBinding.deskClockPager.setPageTransformer(false, null)
            updatePageTransformer()
        }

        if (mShouldRecreate) {
            mShouldRecreate = false
            recreate()
            return
        }

        refreshTabsVisibility(oldTab, tabsChanged)

        showTabFromIntent()

        updateKeepScreenOn()

        if (SettingsDAO.isForegroundServiceEnabled(getPrefs())) {
            try {
                ContextCompat.startForegroundService(this, Intent(this, KeepAliveService::class.java))
            } catch (e: RuntimeException) {
                LogUtils.e("Failed to start KeepAliveService", e)
            }
        }
    }

    override fun onPause() {
        super.onPause()

        getUiDataModel().removeTabListener(mTabChangeWatcher)
    }

    override fun onStop() {
        getDataModel().removeSilentSettingsListener(mSilentSettingChangeWatcher)

        super.onStop()
    }

    override fun onDestroy() {
        unregisterPrefListener()

        if (mKeepAndroidOpenDialog != null && mKeepAndroidOpenDialog!!.isShowing) {
            mKeepAndroidOpenDialog!!.dismiss()
            mKeepAndroidOpenDialog = null
        }

        super.onDestroy()
    }

    @SuppressLint("AlwaysShowAction")
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, R.id.menu_settings, 2, R.string.settings)
            .setIcon(R.drawable.ic_settings)
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)

        if (PermissionUtils.areEssentialPermissionsNotGranted(this)) {
            val warningIcon = AppCompatResources.getDrawable(this, R.drawable.ic_error)
            if (warningIcon != null) {
                DrawableCompat.setTint(warningIcon, ContextCompat.getColor(this, R.color.colorAlert))
            }

            menu.add(0, R.id.menu_permission, 1, R.string.denied_permission_label)
                .setIcon(warningIcon)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }

        mBinding.toolbar.post {
            if (!isFinishing && !isDestroyed) {
                ThemeUtils.applyToolbarTooltips(mBinding.toolbar, mGeneralTypeface ?: Typeface.DEFAULT, getDisplayMetrics())
            }
        }

        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.menu_settings) {
            val settingIntent = Intent(this, SettingsActivity::class.java)
            startActivity(settingIntent)
            return true
        } else if (item.itemId == R.id.menu_permission) {
            val permissionManagementIntent = Intent(this, PermissionsManagementActivity::class.java)
            startActivity(permissionManagementIntent)
            return true
        }

        return super.onOptionsItemSelected(item)
    }

    override fun invalidateOptionsMenu() {
        if (mIgnoreNextMenuInvalidation) {
            mIgnoreNextMenuInvalidation = false
            return
        }
        super.invalidateOptionsMenu()
    }

    override fun invalidateMenu() {
        if (mIgnoreNextMenuInvalidation) {
            mIgnoreNextMenuInvalidation = false
            return
        }
        super.invalidateMenu()
    }

    /**
     * Listens for keyboard activity for the tab fragments to handle if necessary. A tab may want to
     * respond to key presses even if they are not currently focused.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return getSelectedDeskClockFragment().onKeyDown(keyCode, event) || super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        return getSelectedDeskClockFragment().onKeyUp(keyCode, event) || super.onKeyUp(keyCode, event)
    }

    override fun updateFab(@FabContainer.UpdateFabFlag updateType: Int) {
        val f = getSelectedDeskClockFragment()

        if (!f.isAdded || f.context == null) {
            return
        }

        when (updateType and FabContainer.FAB_ANIMATION_MASK) {
            FabContainer.FAB_SHRINK_AND_EXPAND -> mUpdateFabOnlyAnimation.start()
            FabContainer.FAB_IMMEDIATE -> f.onUpdateFab(mBinding.fab)
            FabContainer.FAB_MORPH -> f.onMorphFab(mBinding.fab)
        }
        if (updateType and FabContainer.FAB_REQUEST_FOCUS_MASK == FabContainer.FAB_REQUEST_FOCUS) {
            mBinding.fab.requestFocus()
        }
        when (updateType and FabContainer.BUTTONS_ANIMATION_MASK) {
            FabContainer.BUTTONS_IMMEDIATE -> f.onUpdateFabButtons(mBinding.leftButton, mBinding.rightButton)
            FabContainer.BUTTONS_SHRINK_AND_EXPAND -> mUpdateButtonsOnlyAnimation.start()
        }
        if (updateType and FabContainer.BUTTONS_DISABLE_MASK == FabContainer.BUTTONS_DISABLE) {
            mBinding.leftButton.isClickable = false
            mBinding.rightButton.isClickable = false
        }
        when (updateType and FabContainer.FAB_AND_BUTTONS_SHRINK_EXPAND_MASK) {
            FabContainer.FAB_AND_BUTTONS_SHRINK -> mHideAnimation.start()
            FabContainer.FAB_AND_BUTTONS_EXPAND -> mShowAnimation.start()
        }
    }

    private fun restoreStateAfterDebugDeployment() {
        if (!BuildConfig.IS_DEBUG_BUILD) {
            return
        }

        val appContext = applicationContext

        AppExecutors.getDiskIO().execute {
            LogUtils.i("Debug deployment: fixAlarmInstances called.")
            AlarmStateManager.fixAlarmInstances(appContext, getPrefs())
        }

        AppExecutors.getMainThread().post {
            if (getDataModel().hasActiveTimer() || getDataModel().getStopwatch().isRunning()) {
                LogUtils.i("Debug deployment: Restoring timers and stopwatch.")
                getDataModel().updateAfterReboot()
            }
        }
    }

    /**
     * Check if this is the first time the application has been launched.
     */
    private fun isFirstLaunch(): Boolean {
        val isFirstRun = getPrefs().getBoolean(KEY_IS_FIRST_LAUNCH, true)
        if (isFirstRun) {
            startActivity(Intent(this, FirstLaunch::class.java))
            finish()
            return true
        }
        return false
    }

    /**
     * Display dialog related to Google's announcement about app development if unread.
     *
     * <p>Note: Clicking the "OK" button will no longer display this dialog box.</p>
     */
    private fun displayKeepAndroidOpenDialogIfUnread() {
        if (!SettingsDAO.isKeepAndroidOpenDialogDisplayed(getPrefs())) {
            return
        }

        mKeepAndroidOpenDialog = Utils.displayKeepAndroidOpenDialog(this, false) {
            SettingsDAO.setKeepAndroidOpenDialogDisplayed(getPrefs())
        }

        mKeepAndroidOpenDialog!!.show()
    }

    /**
     * Registers a SharedPreferences listener to monitor relevant app settings.
     *
     * <p>When a supported preference changes and its value is different from the cached one,
     * the activity is recreated to reflect the updated setting.</p>
     */
    private fun registerPrefListener() {
        // Important: we use a cached map of preference values to avoid unnecessary activity recreation
        // when initializing the preference screen.
        // Without this check, any preference change (even with the same value) triggers recreate(),
        // which causes significant slowdown when opening the settings screen,
        // especially on low-end devices due to how Preferences are initialized.
        val cachedValues: MutableMap<String, Any?> =
            Utils.initCachedValues(SUPPORTED_PREF_KEYS) { key -> getPreferenceValue(key) } as MutableMap<String, Any?>

        mPrefListener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
            if (key == null || !cachedValues.containsKey(key)) {
                return@OnSharedPreferenceChangeListener
            }

            val oldValue = cachedValues[key]
            val newValue = getPreferenceValue(key)

            val changed = (newValue == null && oldValue != null) || (newValue != null && newValue != oldValue)

            if (!changed) {
                return@OnSharedPreferenceChangeListener
            }

            cachedValues[key] = newValue

            when (key) {
                KEY_TOOLBAR_TITLE, KEY_CENTRAL_FAB_SIZE, KEY_SIDE_FAB_SIZE, KEY_TAB_TITLE_VISIBILITY, KEY_TAB_INDICATOR,
                KEY_TAB_ANIMATION, KEY_KEEP_SCREEN_ON, KEY_ESSENTIAL_PERMISSIONS_GRANTED -> mShouldRecreate = true

            }
        }

        getPrefs().registerOnSharedPreferenceChangeListener(mPrefListener)
    }

    /**
     * Unregisters the internal listener to avoid memory leaks.
     */
    private fun unregisterPrefListener() {
        if (mPrefListener != null) {
            getPrefs().unregisterOnSharedPreferenceChangeListener(mPrefListener)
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
            // Interface
            KEY_TOOLBAR_TITLE -> SettingsDAO.isToolbarTitleDisplayed(getPrefs())
            KEY_CENTRAL_FAB_SIZE -> SettingsDAO.getCentralFabSize(getPrefs())
            KEY_SIDE_FAB_SIZE -> SettingsDAO.getSideFabSize(getPrefs())
            KEY_TAB_TITLE_VISIBILITY -> SettingsDAO.getTabTitleVisibility(getPrefs())
            KEY_TAB_INDICATOR -> SettingsDAO.isTabIndicatorDisplayed(getPrefs())
            KEY_TAB_ANIMATION -> SettingsDAO.getTabAnimation(getPrefs())
            KEY_KEEP_SCREEN_ON -> SettingsDAO.shouldScreenRemainOn(getPrefs())
            // Permission
            KEY_ESSENTIAL_PERMISSIONS_GRANTED -> getPrefs().getBoolean(key, false)

            else -> null
        }
    }

    private val mNavigationListener = NavigationBarView.OnItemSelectedListener { item ->
        var tab: UiDataModel.Tab? = null
        val itemId = item.itemId
        if (itemId == R.id.page_alarm) {
            tab = ALARMS
        } else if (itemId == R.id.page_clock) {
            tab = CLOCKS
        } else if (itemId == R.id.page_timer) {
            tab = TIMERS
        } else if (itemId == R.id.page_stopwatch) {
            tab = STOPWATCH
        }

        if (tab != null) {
            getUiDataModel().setSelectedTab(tab)
            return@OnItemSelectedListener true
        }

        false
    }

    /**
     * This method adjusts the space occupied by system elements (such as the status bar,
     * navigation bar or screen notch) and adjust the display of the application interface
     * accordingly.
     */
    private fun applyWindowInsets() {
        InsetsUtils.doOnApplyWindowInsets(mBinding.deskClockRootView, object : InsetsUtils.OnApplyWindowInsetsListener {
            override fun onApply(v: View, insets: WindowInsetsCompat) {
                // Get the system bar and notch insets
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())

                v.setPadding(bars.left, bars.top, bars.right, 0)

                val cutoutHeight = InsetsUtils.getBottomCutoutHeight(this@DeskClock)
                val bottomInset = Math.max(bars.bottom, cutoutHeight)
                mBinding.deskClockBottomMenu.setPadding(0, 0, 0, bottomInset)

            }
        })
    }

    fun getDeskClockBinding(): DeskClockBinding {
        return mBinding
    }

    /**
     * Configures the Toolbar.
     */
    private fun configureToolbar() {
        setSupportActionBar(mBinding.toolbar)

        if (mIsToolBarDisplayed) {
            ThemeUtils.applyTypeface(mBinding.toolbar, mGeneralTypeface)
        }
    }

    /**
     * Configures the buttons shared by the tabs.
     */
    private fun configureFabAndButtons() {
        // Configure the button sizes
        mBinding.fab.setCustomSize(dpToPx(SettingsDAO.getCentralFabSize(getPrefs()).toFloat(), getDisplayMetrics()).toInt())
        mBinding.leftButton.setCustomSize(dpToPx(SettingsDAO.getSideFabSize(getPrefs()).toFloat(), getDisplayMetrics()).toInt())
        mBinding.rightButton.setCustomSize(dpToPx(SettingsDAO.getSideFabSize(getPrefs()).toFloat(), getDisplayMetrics()).toInt())

        // Configure the buttons shared by the tabs.
        mBinding.fab.setOnClickListener { view ->
            val currentFragment = getSelectedDeskClockFragment()
            val currentTime = SystemClock.elapsedRealtime()
            val isStopwatch = currentFragment is StopwatchFragment

            if (isStopwatch || currentTime - mLastFabClickTime >= Utils.MIN_CLICK_INTERVAL) {
                mLastFabClickTime = currentTime
                currentFragment.onFabClick()
            } else {
                LogUtils.v("Rapid FAB click ignored for Alarm/Timer to prevent double actions.")
            }
        }

        mBinding.leftButton.setOnLongClickListener { v ->
            CustomTooltip.showAbove(
                v, mGeneralTypeface, getDisplayMetrics(), mBinding.leftButton.contentDescription.toString(), true)
            true
        }

        mBinding.rightButton.setOnLongClickListener { v ->
            CustomTooltip.showAbove(
                v, mGeneralTypeface, getDisplayMetrics(), mBinding.rightButton.contentDescription.toString(), true)
            true
        }

        val duration = AnimatorUtils.SHORT_ANIMATION_DURATION

        val hideFabAnimation = getScaleAnimator(mBinding.fab, 1f, 0f)
        val showFabAnimation = getScaleAnimator(mBinding.fab, 0f, 1f)

        val leftHideAnimation = getScaleAnimator(mBinding.leftButton, 1f, 0f)
        val rightHideAnimation = getScaleAnimator(mBinding.rightButton, 1f, 0f)
        val leftShowAnimation = getScaleAnimator(mBinding.leftButton, 0f, 1f)
        val rightShowAnimation = getScaleAnimator(mBinding.rightButton, 0f, 1f)

        hideFabAnimation.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationStart(animation: Animator) {
                mBinding.fab.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            }

            override fun onAnimationEnd(animation: Animator) {
                mBinding.fab.setLayerType(View.LAYER_TYPE_NONE, null)

                val fragment = getSelectedDeskClockFragment()
                if (fragment.isAdded && fragment.context != null) {
                    fragment.onUpdateFab(mBinding.fab)
                }
            }
        })

        showFabAnimation.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationStart(animation: Animator) {
                mBinding.fab.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            }

            override fun onAnimationEnd(animation: Animator) {
                mBinding.fab.setLayerType(View.LAYER_TYPE_NONE, null)
            }
        })


        leftHideAnimation.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationStart(animation: Animator) {
                mBinding.leftButton.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                mBinding.rightButton.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            }

            override fun onAnimationEnd(animation: Animator) {
                mBinding.leftButton.setLayerType(View.LAYER_TYPE_NONE, null)
                mBinding.rightButton.setLayerType(View.LAYER_TYPE_NONE, null)

                val fragment = getSelectedDeskClockFragment()
                if (fragment.isAdded && fragment.context != null) {
                    fragment.onUpdateFabButtons(mBinding.leftButton, mBinding.rightButton)
                }
            }
        })

        leftShowAnimation.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationStart(animation: Animator) {
                mBinding.leftButton.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                mBinding.rightButton.setLayerType(View.LAYER_TYPE_HARDWARE, null)
            }

            override fun onAnimationEnd(animation: Animator) {
                mBinding.leftButton.setLayerType(View.LAYER_TYPE_NONE, null)
                mBinding.rightButton.setLayerType(View.LAYER_TYPE_NONE, null)
            }
        })

        // Build the reusable animations that hide and show the fab and left/right buttons.
        // These may be used independently or be chained together.
        mHideAnimation
            .setDuration(duration)
            .play(hideFabAnimation)
            .with(leftHideAnimation)
            .with(rightHideAnimation)

        mShowAnimation
            .setDuration(duration)
            .play(showFabAnimation)
            .with(leftShowAnimation)
            .with(rightShowAnimation)

        // Build the reusable animation that hides and shows only the fab.
        mUpdateFabOnlyAnimation
            .setDuration(duration)
            .play(showFabAnimation)
            .after(hideFabAnimation)

        // Build the reusable animation that hides and shows only the buttons.
        mUpdateButtonsOnlyAnimation
            .setDuration(duration)
            .play(leftShowAnimation)
            .with(rightShowAnimation)
            .after(leftHideAnimation)
            .after(rightHideAnimation)
    }

    /**
     * Configures the ViewPager.
     */
    private fun configureViewPager() {
        // Customize the view pager.
        mFragmentTabPagerAdapter = FragmentTabPagerAdapter(this, getUiDataModel())
        mBinding.deskClockPager.adapter = mFragmentTabPagerAdapter

        // Set the number of pages to keep in the ViewPager base on the number of tabs displayed.
        val visibleTabsCount = getUiDataModel().getTabCount()
        val offscreenLimit = Math.max(1, visibleTabsCount - 1)
        if (mBinding.deskClockPager.offscreenPageLimit != offscreenLimit) {
            mBinding.deskClockPager.offscreenPageLimit = offscreenLimit
        }

        // Set Accessibility Delegate to null so view pager doesn't intercept movements and
        // prevent the fab from being selected.
        mBinding.deskClockPager.accessibilityDelegate = null

        // Mirror changes made to the selected page of the view pager into UiDataModel.
        mBinding.deskClockPager.addOnPageChangeListener(PageChangeWatcher())

        // Set the animation when switching tabs.
        updatePageTransformer()
    }

    /**
     * Update the animation when switching tabs.
     */
    private fun updatePageTransformer() {
        mBinding.deskClockPager.post {
            if (isFinishing || isDestroyed) {
                return@post
            }

            val tabAnimation = SettingsDAO.getTabAnimation(getPrefs())
            val transformer: ViewPager.PageTransformer? = when (tabAnimation) {
                TAB_ANIMATION_CUBE -> CubePageTransformer()
                TAB_ANIMATION_DEPTH -> DepthPageTransformer()
                TAB_ANIMATION_FLIP -> FlipPageTransformer()
                TAB_ANIMATION_GATE -> GatePageTransformer()
                TAB_ANIMATION_ZOOM_OUT -> ZoomOutPageTransformer()
                else -> null
            }

            mBinding.deskClockPager.setPageTransformer(true, transformer)
        }
    }

    /**
     * Configures the {@link BottomNavigationView}, such as the icon color, text color,
     * text visibility, font update, etc.
     */
    private fun configureBottomNavigationView() {
        updateBottomNavigationVisibility()

        if (mBinding.deskClockBottomMenu.visibility == View.GONE) {
            return
        }

        val primaryColor = MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary, Color.BLACK)
        val surfaceColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface, Color.BLACK)
        val onBackgroundColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnBackground, Color.BLACK)
        val isIndicatorDisplayed = SettingsDAO.isTabIndicatorDisplayed(getPrefs())

        val tabTitleVisibility = SettingsDAO.getTabTitleVisibility(getPrefs())
        val shouldUpdateTypeface = tabTitleVisibility != TAB_TITLE_VISIBILITY_NEVER && mFontPath != null

        if (shouldUpdateTypeface) {
            updateBottomNavTypeface()
        }

        mBinding.deskClockBottomMenu.setOnItemSelectedListener { item ->
            if (shouldUpdateTypeface) {
                mBinding.deskClockBottomMenu.post(this::updateBottomNavTypeface)
            }

            mNavigationListener.onNavigationItemSelected(item)
        }

        mBinding.deskClockBottomMenu.isItemActiveIndicatorEnabled = isIndicatorDisplayed

        if (isIndicatorDisplayed) {
            mBinding.deskClockBottomMenu.itemRippleColor =
                AppCompatResources.getColorStateList(this, R.color.ripple_color_primary)
        } else {
            mBinding.deskClockBottomMenu.itemRippleColor = ColorStateList.valueOf(Color.TRANSPARENT)
        }

        if (tabTitleVisibility == DEFAULT_TAB_TITLE_VISIBILITY) {
            mBinding.deskClockBottomMenu.labelVisibilityMode = NavigationBarView.LABEL_VISIBILITY_LABELED
        } else if (tabTitleVisibility == TAB_TITLE_VISIBILITY_NEVER) {
            mBinding.deskClockBottomMenu.labelVisibilityMode = NavigationBarView.LABEL_VISIBILITY_UNLABELED
        } else {
            mBinding.deskClockBottomMenu.labelVisibilityMode = NavigationBarView.LABEL_VISIBILITY_SELECTED
        }

        mBinding.deskClockBottomMenu.itemIconTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
            intArrayOf(primaryColor, onBackgroundColor))

        if (isNight() && SettingsDAO.getDarkMode(getPrefs()) == AMOLED_DARK_MODE) {
            mBinding.deskClockBottomMenu.setBackgroundColor(Color.BLACK)
            mBinding.deskClockBottomMenu.setItemTextColor(ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
                intArrayOf(primaryColor, Color.WHITE)))
        } else {
            val isCardBackgroundDisplayed = SettingsDAO.isCardBackgroundDisplayed(getPrefs())

            if (isCardBackgroundDisplayed) {
                mBinding.deskClockBottomMenu.setBackgroundColor(surfaceColor)
            } else {
                mBinding.deskClockBottomMenu.setBackgroundColor(Color.TRANSPARENT)
            }

            mBinding.deskClockBottomMenu.setItemTextColor(ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
                intArrayOf(primaryColor, onBackgroundColor)))
        }
    }

    /**
     * Displays the bottom navigation bar only if there is strictly more than one tab.
     */
    private fun updateBottomNavigationVisibility() {
        val isBottomNavDisplayed = getUiDataModel().getTabCount() > 1

        mBinding.deskClockBottomMenu.visibility = if (isBottomNavDisplayed) View.VISIBLE else View.GONE
    }

    /**
     * Updates the typeface of each item in the {@link BottomNavigationView}.
     *
     * <p>The selected item receives the bold typeface, while all other items
     * receive the regular typeface. TextView lookup is cached for performance.</p>
     */
    @SuppressLint("RestrictedApi")
    private fun updateBottomNavTypeface() {
        if (mGeneralTypeface == null) {
            return
        }

        val menuView = mBinding.deskClockBottomMenu.getChildAt(0) as BottomNavigationMenuView

        for (i in 0 until menuView.childCount) {
            val itemView = menuView.getChildAt(i)

            ThemeUtils.applyTypeface(itemView, mGeneralTypeface)
        }
    }

    /**
     * Installs custom tooltips on all items of the {@link BottomNavigationView}.
     *
     * <p>The system tooltips are disabled and replaced with custom tooltips
     * displayed above each navigation icon when long‑pressed.</p>
     */
    @SuppressLint("RestrictedApi")
    private fun applyBottomNavTooltips() {
        for (i in 0 until mBinding.deskClockBottomMenu.childCount) {
            val child = mBinding.deskClockBottomMenu.getChildAt(i)

            if (child is BottomNavigationMenuView) {
                for (j in 0 until child.childCount) {
                    val itemView = child.getChildAt(j)

                    // Disable the system tooltip
                    ViewCompat.setTooltipText(itemView, null)

                    // Install the custom tooltip
                    itemView.setOnLongClickListener { v ->
                        if (v is BottomNavigationItemView) {
                            val item = v.itemData

                            if (item != null) {
                                val title = item.title
                                if (title != null) {
                                    CustomTooltip.showAbove(v, mGeneralTypeface, getDisplayMetrics(), title.toString(), false)
                                }
                            }
                        }

                        true
                    }
                }
            }
        }
    }

    /**
     * Displays the right tab if the application has been closed and then reopened from the notification.
     */
    private fun showTabFromIntent() {
        val intent = this.intent
        if (intent != null) {
            val action = intent.action
            if (action != null) {
                val label = intent.getIntExtra(Events.EXTRA_EVENT_LABEL, R.string.label_intent)
                when (action) {
                    ACTION_SHOW_ALARMS_FROM_NEXT_ALARM_WIDGET -> {
                        // If the Alarm tab is hidden in the settings, re-enable it.
                        if (!getUiDataModel().isTabVisible(ALARMS)) {
                            val visibleTabs = SettingsDAO.getVisibleTabs(getPrefs())
                            val newTabs = HashSet(visibleTabs)

                            newTabs.add(VISIBLE_TAB_ALARM)

                            getPrefs().edit().putStringSet(KEY_VISIBLE_TABS, newTabs).apply()

                            if (getUiDataModel().updateActiveTabs()) {
                                mFragmentTabPagerAdapter!!.clearCache()
                                mFragmentTabPagerAdapter!!.notifyDataSetChanged()
                                mBinding.deskClockPager.setPageTransformer(false, null)
                                updatePageTransformer()
                                refreshTabsVisibility(getUiDataModel().getSelectedTab(), true)
                            }
                        }

                        // Open the app to the Alarm tab.
                        getUiDataModel().setSelectedTab(ALARMS)

                        intent.action = null
                    }

                    TimerService.ACTION_SHOW_TIMER -> {
                        Events.sendTimerEvent(R.string.action_show, label)
                        if (getUiDataModel().isTabVisible(TIMERS)) {
                            getUiDataModel().setSelectedTab(TIMERS)
                        }
                        // Consume the action to prevent it from being reused
                        intent.action = null
                    }

                    StopwatchReceiver.ACTION_SHOW_STOPWATCH -> {
                        Events.sendStopwatchEvent(R.string.action_show, label)
                        if (getUiDataModel().isTabVisible(STOPWATCH)) {
                            getUiDataModel().setSelectedTab(STOPWATCH)
                        }
                        // Consume the action to prevent it from being reused
                        intent.action = null
                    }
                }
            }
        }
    }

    /**
     * Refreshes the visibility of the tabs in the user interface based on current user preferences.
     *
     * <p>This method synchronizes the BottomNavigationView items and the ViewPager. If the currently active tab is hidden by the new
     * preferences, it automatically falls back to the first available tab.</p>
     */
    private fun refreshTabsVisibility(oldTab: UiDataModel.Tab, tabsChanged: Boolean) {
        // Update the menu icons
        val menu = mBinding.deskClockBottomMenu.menu
        var menuChanged = false

        val showAlarm = getUiDataModel().isTabVisible(ALARMS)
        val showClock = getUiDataModel().isTabVisible(CLOCKS)
        val showTimer = getUiDataModel().isTabVisible(TIMERS)
        val showStopwatch = getUiDataModel().isTabVisible(STOPWATCH)

        if (menu.findItem(R.id.page_alarm).isVisible != showAlarm) {
            menu.findItem(R.id.page_alarm).isVisible = showAlarm
            menuChanged = true
        }

        if (menu.findItem(R.id.page_clock).isVisible != showClock) {
            menu.findItem(R.id.page_clock).isVisible = showClock
            menuChanged = true
        }

        if (menu.findItem(R.id.page_timer).isVisible != showTimer) {
            menu.findItem(R.id.page_timer).isVisible = showTimer
            menuChanged = true
        }

        if (menu.findItem(R.id.page_stopwatch).isVisible != showStopwatch) {
            menu.findItem(R.id.page_stopwatch).isVisible = showStopwatch
            menuChanged = true
        }

        val finalMenuChanged = menuChanged

        if (tabsChanged) {
            updateBottomNavigationVisibility()
        }

        // Indicate in the menu which tab is currently active to force the Material indicator to redraw
        // when the tabs visibility has been changed
        mBinding.deskClockBottomMenu.post {
            if (isFinishing || isDestroyed || mBinding.deskClockBottomMenu.visibility == View.GONE) {
                return@post
            }

            val currentTab = getUiDataModel().getSelectedTab()
            var currentItemId = 0
            when (currentTab) {
                ALARMS -> currentItemId = R.id.page_alarm
                CLOCKS -> currentItemId = R.id.page_clock
                TIMERS -> currentItemId = R.id.page_timer
                STOPWATCH -> currentItemId = R.id.page_stopwatch
            }

            val activeItem = mBinding.deskClockBottomMenu.menu.findItem(currentItemId)
            if (activeItem != null) {
                if (finalMenuChanged) {
                    // Workaround to redraw the pill display on the current tab
                    activeItem.isChecked = false
                    activeItem.isChecked = true
                } else if (!activeItem.isChecked) {
                    activeItem.isChecked = true
                }
            }

            if (SettingsDAO.getTabTitleVisibility(getPrefs()) != TAB_TITLE_VISIBILITY_NEVER && mFontPath != null) {
                updateBottomNavTypeface()
            }

            applyBottomNavTooltips()
        }

        // Re-enable the listener
        getUiDataModel().addTabListener(mTabChangeWatcher)

        // Check to see if the tab has been modified after being hidden
        val newTab = getUiDataModel().getSelectedTab()

        if (oldTab !== newTab) {
            // The active tab has been hidden: select the first visible tab
            mTabChangeWatcher.selectedTabChanged(newTab)
        } else {
            // The active tab has not been hidden: update only the interface
            updateCurrentTab()

            if (!tabsChanged) {
                // If the ViewPager has not been destroyed, the fragment is properly attached. So, force the FAB to appear immediately,
                // for example, when the screen rotates.
                updateFab(FabContainer.FAB_AND_BUTTONS_IMMEDIATE)
            }
        }
    }

    /**
     * Configure the Bottom Navigation Menu to display UiDataModel's selected tab.
     */
    @SuppressLint("ResourceType")
    private fun updateCurrentTab() {
        // Fetch the selected tab from the source of truth: UiDataModel.
        val selectedTab = getUiDataModel().getSelectedTab()
        // Update the selected tab in the mBottomNavigation if it does not agree with UiDataModel.
        if (mBinding.deskClockBottomMenu.selectedItemId != selectedTab.getPageResId()) {
            mBinding.deskClockBottomMenu.selectedItemId = selectedTab.getPageResId()
        }

        // Update the selected fragment in the viewpager if it does not agree with UiDataModel.
        var targetIndex = -1
        for (i in 0 until getUiDataModel().getTabCount()) {
            if (getUiDataModel().getTabAt(i) === selectedTab) {
                targetIndex = i
                break
            }
        }

        if (targetIndex != -1 && mBinding.deskClockPager.currentItem != targetIndex) {
            // 'false' disables the scroll animation during recreation
            mBinding.deskClockPager.setCurrentItem(targetIndex, false)
        }

        if (mIsToolBarDisplayed) {
            mBinding.toolbar.setTitle(selectedTab.getLabelResId())
        } else {
            mBinding.toolbar.title = ""
        }
    }

    /**
     * Update screen state based on selected tab and user preferences.
     * <p>
     * If the active tab requires the screen to remain on (e.g. timer in progress, stopwatch active,
     * or user preference enabled), apply the {@code FLAG_KEEP_SCREEN_ON} flag.
     */
    fun updateKeepScreenOn() {
        var screenShouldStayOn = SettingsDAO.shouldScreenRemainOn(getPrefs())

        if (!screenShouldStayOn) {
            val selectedTab = getUiDataModel().getSelectedTab()

            when (selectedTab) {
                TIMERS -> screenShouldStayOn = getDataModel().hasActiveTimer()
                STOPWATCH -> screenShouldStayOn = getDataModel().getStopwatch().isRunning()
                else -> {}
            }
        }

        if (screenShouldStayOn) {
            window.addFlags(FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(FLAG_KEEP_SCREEN_ON)
        }
    }

    /**
     * Updates the runnable state when switching between tabs.
     * <p>
     * This method stops the runnable associated with the previously selected tab
     * and starts the runnable for the newly selected tab, if applicable.
     * It ensures that only the active tab's fragment continues its periodic updates.
     *
     * @param oldTab the previously selected tab
     * @param newTab the newly selected tab
     */
    private fun updateTabRunnable(oldTab: UiDataModel.Tab?, newTab: UiDataModel.Tab?) {
        // Stop the runnable from the previous tab (if it exists and is still visible)
        if (oldTab != null) {
            val oldIndex = getUiDataModel().getTabIndex(oldTab)
            if (oldIndex != -1 && oldIndex < mFragmentTabPagerAdapter!!.count) {
                val oldFragment = mFragmentTabPagerAdapter!!.getDeskClockFragment(oldIndex)
                if (oldFragment is RunnableFragment) {
                    oldFragment.stopRunnable()
                }
            }
        }

        // Launch the new tab runnable
        if (newTab != null) {
            val newIndex = getUiDataModel().getTabIndex(newTab)
            if (newIndex != -1 && newIndex < mFragmentTabPagerAdapter!!.count) {
                val newFragment = mFragmentTabPagerAdapter!!.getDeskClockFragment(newIndex)
                if (newFragment is RunnableFragment) {
                    newFragment.startRunnable()
                }
            }
        }
    }

    /**
     * @return the DeskClockFragment that is currently selected according to UiDataModel
     */
    private fun getSelectedDeskClockFragment(): DeskClockFragment {
        for (i in 0 until mFragmentTabPagerAdapter!!.count) {
            val fragment = mFragmentTabPagerAdapter!!.getDeskClockFragment(i)
            if (fragment.isTabSelected()) {
                return fragment
            }
        }
        val selectedTab = getUiDataModel().getSelectedTab()
        throw IllegalStateException("Unable to locate selected fragment (" + selectedTab + ")")
    }

    /**
     * Sets whether the activity should ignore the next menu invalidation.
     *
     * @param ignore {@code true} to ignore the next menu invalidation.
     */
    fun setIgnoreNextMenuInvalidation(ignore: Boolean) {
        mIgnoreNextMenuInvalidation = ignore
    }

    /**
     * Returns whether the tabs are currently being scrolled.
     *
     * @return {@code true} if the user is actively scrolling between tabs.
     */
    fun isScrollingTabs(): Boolean {
        return mIsScrollingTabs
    }

    fun getToolBar(): MaterialToolbar {
        return mBinding.toolbar
    }

    /**
     * @return a Snackbar that displays the message with the given id for 5 seconds
     */
    private fun createSnackbar(messageId: Int): Snackbar {
        return Snackbar.make(mBinding.contentView, messageId, 5000)
    }

    /**
     * Models the interesting state of display the FAB button may inhabit.
     */
    private enum class FabState {
        SHOWING, HIDE_ARMED, HIDING
    }

    /**
     * As the view pager changes the selected page, update the model to record the new selected tab.
     */
    private inner class PageChangeWatcher : OnPageChangeListener {

        /**
         * The last reported page scroll state; used to detect exotic state changes.
         */
        private var mPriorState = SCROLL_STATE_IDLE

        override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
            // Only hide the fab when a non-zero drag distance is detected. This prevents
            // over-scrolling from needlessly hiding the fab.
            if (mFabState == FabState.HIDE_ARMED && positionOffsetPixels > 5) {
                mFabState = FabState.HIDING
                mHideAnimation.start()
            }
        }

        override fun onPageScrollStateChanged(state: Int) {
            // Instantly hide the Search button when scrolling tabs
            val isScrolling = state != SCROLL_STATE_IDLE

            if (mIsScrollingTabs != isScrolling) {
                mIsScrollingTabs = isScrolling
                invalidateOptionsMenu()
            }

            if (mPriorState == SCROLL_STATE_IDLE && state == SCROLL_STATE_SETTLING) {
                // The user has tapped a tab button; play the hide and show animations linearly.
                mHideAnimation.removeListener(mAutoStartShowListener)
                mHideAnimation.addListener(mAutoStartShowListener)
                mHideAnimation.start()
                mFabState = FabState.HIDING
            } else if (mPriorState == SCROLL_STATE_SETTLING && state == SCROLL_STATE_DRAGGING) {
                // The user has interrupted settling on a tab and the fab button must be re-hidden.
                if (mShowAnimation.isStarted) {
                    mShowAnimation.cancel()
                }
                if (mHideAnimation.isStarted) {
                    // Let the hide animation finish naturally; don't auto show when it ends.
                    mHideAnimation.removeListener(mAutoStartShowListener)
                } else {
                    // Start and immediately end the hide animation to jump to the hidden state.
                    mHideAnimation.start()
                    mHideAnimation.end()
                }
                mFabState = FabState.HIDING

            } else if (state != SCROLL_STATE_DRAGGING && mFabState == FabState.HIDING) {
                // The user has lifted their finger; show the buttons now or after hide ends.
                if (mHideAnimation.isStarted) {
                    // Finish the hide animation and then start the show animation.
                    mHideAnimation.removeListener(mAutoStartShowListener)
                    mHideAnimation.addListener(mAutoStartShowListener)
                } else {
                    updateFab(FabContainer.FAB_AND_BUTTONS_IMMEDIATE)
                    mShowAnimation.start()

                    // The animation to show the fab has begun; update the state to showing.
                    mFabState = FabState.SHOWING
                }
            } else if (state == SCROLL_STATE_DRAGGING) {
                // The user has started a drag so arm the hide animation.
                mFabState = FabState.HIDE_ARMED
            }

            // Update the last known state.
            mPriorState = state
        }

        override fun onPageSelected(position: Int) {
            val fragment = mFragmentTabPagerAdapter!!.getDeskClockFragment(position)
            fragment.selectTab()

            if (fragment is AlarmFragment) {
                fragment.hideSideButtonsOnlyAnimated()
            }
        }
    }

    /**
     * If this listener is attached to {@link #mHideAnimation} when it ends, the corresponding
     * {@link #mShowAnimation} is automatically started.
     */
    private inner class AutoStartShowListener : AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: Animator) {
            // Prepare the hide animation for its next use; by default do not auto-show after hide.
            mHideAnimation.removeListener(mAutoStartShowListener)

            // Update the buttons now that they are no longer visible.
            updateFab(FabContainer.FAB_AND_BUTTONS_IMMEDIATE)

            // Automatically start the growth animation now that shrinking is complete.
            mShowAnimation.start()

            // The animation to show the fab has begun; update the state to showing.
            mFabState = FabState.SHOWING
        }
    }

    /**
     * Shows/hides a snackbar as silencing settings are enabled/disabled.
     */
    private inner class SilentSettingChangeWatcher : OnSilentSettingsListener {
        override fun onSilentSettingsChange(after: SilentSetting?) {
            if (mShowSilentSettingSnackbarRunnable != null) {
                mBinding.contentView.removeCallbacks(mShowSilentSettingSnackbarRunnable)
                mShowSilentSettingSnackbarRunnable = null
            }

            if (after == null) {
                SnackbarManager.dismiss()
            } else {
                mShowSilentSettingSnackbarRunnable = ShowSilentSettingSnackbarRunnable(after)
                mBinding.contentView.postDelayed(mShowSilentSettingSnackbarRunnable, SECOND_IN_MILLIS)
            }
        }
    }

    /**
     * Displays a snackbar that indicates a system setting is currently silencing alarms.
     */
    private inner class ShowSilentSettingSnackbarRunnable(private val mSilentSetting: SilentSetting) : Runnable {

        override fun run() {
            // Create a snackbar with a message explaining the setting that is silencing alarms.
            val snackbar = createSnackbar(mSilentSetting.getLabelResId())

            // Set the associated corrective action if one exists.
            if (mSilentSetting.isActionEnabled()) {
                val actionResId = mSilentSetting.getActionResId()

                snackbar.setAction(actionResId) { v ->
                    val success = mSilentSetting.executeAction(v.context)

                    if (!success) {
                        val prefs = getPrefs()
                        val style = ThemeUtils.getAccentStyle(this@DeskClock,
                            SettingsDAO.isAutoNightAccentColorEnabled(prefs),
                            SettingsDAO.getAccentColor(prefs),
                            SettingsDAO.getNightAccentColor(prefs))

                        CustomToast.show(this@DeskClock, style, mGeneralTypeface, R.string.app_message_error)
                    }
                }
            }

            SnackbarManager.show(snackbar, mGeneralTypeface)
        }
    }

    /**
     * As the model reports changes to the selected tab, update the user interface.
     */
    private inner class TabChangeWatcher : TabListener {

        private var mPreviousTab: UiDataModel.Tab? = null

        override fun selectedTabChanged(newSelectedTab: UiDataModel.Tab) {
            if (mPreviousTab == null) {
                mPreviousTab = getUiDataModel().getSelectedTab()
            }

            // Update the view pager and tab layout to agree with the model.
            updateCurrentTab()

            updateKeepScreenOn()

            updateTabRunnable(mPreviousTab, newSelectedTab)
            mPreviousTab = newSelectedTab

            // Avoid sending events for the initial tab selection on launch and re-selecting a tab
            // after a configuration change.
            if (getDataModel().isApplicationInForeground()) {
                when (newSelectedTab) {
                    ALARMS -> Events.sendAlarmEvent(R.string.action_show, R.string.label_deskclock)
                    CLOCKS -> Events.sendClockEvent(R.string.action_show, R.string.label_deskclock)
                    TIMERS -> Events.sendTimerEvent(R.string.action_show, R.string.label_deskclock)
                    STOPWATCH -> Events.sendStopwatchEvent(R.string.action_show, R.string.label_deskclock)
                }
            }

            // If the hide animation has already completed, the buttons must be updated now when the
            // new tab is known; otherwise they are updated at the end of the hide animation.
            if (!mHideAnimation.isStarted) {
                updateFab(FabContainer.FAB_AND_BUTTONS_IMMEDIATE)
            }
        }
    }

    companion object {
        const val ACTION_SHOW_ALARMS_FROM_NEXT_ALARM_WIDGET = "com.anshlabs.clock.action.SHOW_ALARMS_FROM_NEXT_ALARM_WIDGET"

        /**
         * List of supported preference keys used to monitor UI and behavior changes within
         * {@link #registerPrefListener()}.
         *
         * <p>This ensures that only relevant keys are tracked to optimize performance and avoid
         * unnecessary activity recreation.</p>
         */
        private val SUPPORTED_PREF_KEYS = listOf(
            // Interface
            KEY_TOOLBAR_TITLE, KEY_CENTRAL_FAB_SIZE, KEY_SIDE_FAB_SIZE, KEY_TAB_TITLE_VISIBILITY, KEY_TAB_INDICATOR, KEY_TAB_ANIMATION,
            KEY_KEEP_SCREEN_ON,
            // Permission
            KEY_ESSENTIAL_PERMISSIONS_GRANTED
        )

        /**
         * On the cover screen of some flip phones, the window covers the cameras at the bottom.
         * The part above the cameras is then wider than tall, but the window is portrait,
         * so the portrait layouts get squashed. In that case, choose the layouts like for a
         * landscape window that ends above the cameras.
         *
         * @return the configuration to apply, or {@code null} if the window does not need it.
         */
        private fun getConfigurationForAreaAboveCutout(context: Context): Configuration? {
            if (!SdkUtils.isAtLeastAndroid11()) {
                return null
            }

            val windowManager = context.getSystemService(WindowManager::class.java)
            if (windowManager == null) {
                return null
            }

            val windowMetrics = windowManager.currentWindowMetrics
            val bounds: Rect = windowMetrics.bounds
            val usableHeight = bounds.height() - InsetsUtils.getBottomCutoutHeight(windowMetrics)

            val isPortraitWindow = bounds.height() > bounds.width()
            if (!isPortraitWindow || usableHeight <= 0 || usableHeight >= bounds.width()) {
                return null
            }

            val densityDpi = context.resources.configuration.densityDpi
            if (densityDpi <= 0) {
                return null
            }

            val widthDp = bounds.width() * DisplayMetrics.DENSITY_DEFAULT / densityDpi
            val usableHeightDp = usableHeight * DisplayMetrics.DENSITY_DEFAULT / densityDpi

            val `override` = Configuration()
            `override`.orientation = Configuration.ORIENTATION_LANDSCAPE
            `override`.screenHeightDp = usableHeightDp
            `override`.smallestScreenWidthDp = Math.min(widthDp, usableHeightDp)
            return `override`
        }
    }
}
