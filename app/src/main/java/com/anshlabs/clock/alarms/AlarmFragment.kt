/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.database.Cursor
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.text.TextUtils
import android.text.format.DateFormat
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toolbar

import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.TooltipCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.os.BundleCompat
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.MenuProvider
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import androidx.transition.ChangeBounds
import androidx.transition.Fade
import androidx.transition.Transition
import androidx.transition.TransitionManager
import androidx.transition.TransitionSet

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.DeskClockFragment
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Weekdays
import com.anshlabs.clock.databinding.AlarmFragmentBinding
import com.anshlabs.clock.dialogfragment.AlarmDelayPickerDialogFragment
import com.anshlabs.clock.dialogfragment.AlarmVolumeDialogFragment
import com.anshlabs.clock.dialogfragment.CategoryDialogFragment
import com.anshlabs.clock.dialogfragment.MaterialTimePickerDialogFragment
import com.anshlabs.clock.dialogfragment.SpinnerTimePickerDialogFragment
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.provider.ClockContract
import com.anshlabs.clock.uicomponents.CustomTooltip
import com.anshlabs.clock.uicomponents.EmptyViewController
import com.anshlabs.clock.uicomponents.FabContainer
import com.anshlabs.clock.uicomponents.toast.SnackbarManager
import com.anshlabs.clock.uicomponents.toast.ToastManager
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.uidata.UiDataModel.Tab.ALARMS
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.badge.BadgeDrawable
import com.google.android.material.color.MaterialColors
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import com.google.android.material.timepicker.MaterialTimePicker

import java.text.Collator
import java.util.ArrayList
import java.util.Calendar
import java.util.Collections
import java.util.HashMap
import java.util.LinkedHashMap
import java.util.Objects

import android.media.AudioManager.STREAM_ALARM
import android.view.View.GONE
import android.view.View.INVISIBLE
import android.view.View.VISIBLE
import androidx.core.util.TypedValueCompat.dpToPx
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ALARM_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesDefaultValues.SORT_ALARM_BY_NAME
import com.anshlabs.clock.settings.PreferencesDefaultValues.SORT_ALARM_BY_NEXT_ALARM_TIME
import com.anshlabs.clock.settings.PreferencesDefaultValues.SORT_ALARM_MANUALLY
import com.anshlabs.clock.settings.PreferencesDefaultValues.SPINNER_TIME_PICKER_STYLE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VOLUME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DEFAULT_ALARM_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DELETE_ALARMS_WITH_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_CATEGORY_NAVIGATION_BUTTONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_ENABLED_ALARM_BADGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_ENABLED_ALARMS_FIRST
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_LOCKED_ALARMS_FIRST
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_TIME_REMAINING_UNTIL_NEXT_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_ALARM_FAB_LONG_PRESS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_ALARM_SORTING_BY_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SORT_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SWITCH_TO_NEW_CATEGORY

/**
 * A fragment that displays a list of alarm time and allows interaction with them.
 */
class AlarmFragment : DeskClockFragment(ALARMS), LoaderManager.LoaderCallbacks<Cursor>, ScrollHandler, AlarmTouchContract {

    private var mBinding: AlarmFragmentBinding? = null

    private lateinit var mCardStyle: UiConfig.CardStyle
    private var mAlarmFontPath: String? = null
    private var mAlarmTypeface: Typeface? = null
    private var mToolbarSearchIcon: Drawable? = null

    // Updates "Today/Tomorrow" in the UI when midnight passes.
    private val mMidnightUpdater: Runnable = MidnightRunnable()

    private var mWeekdayOrder: Weekdays.Order? = null
    private var mSortingPref: String? = null
    private var mAreEnabledAlarmsFirst = false
    private var mAreLockedAlarmsFirst = false
    private var mAreSortedByCategory = false
    private var mShouldAnimateCategoryChange = false
    private var mShouldSwitchToNewCategory = false
    private var mDefaultTabIndicator: Drawable? = null
    private var mIsEnabledAlarmBadgeDisplayed = false
    private var mDeleteAlarmsWithCategory = false
    private var mAreCategoryNavigationButtonsDisplayed = false
    private var mIs24HourFormat = false
    private var mIsFabLongPressEnabled = false
    private var mIsLowAlarmVolumeWarningEnabled = false
    private var mIsSearchMode = false
    private var mIsSearchFocused = false
    private var mCurrentSearchQuery = ""
    private var mSideButtonsVisible = false
    private var mIsUiTransitioning = false
    private var mGlobalHasActiveAlarms = false
    private var mIsReordering = false
    private var mAreSettingsChanged = false
    private val mPrefListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key != null) {
            when (key) {
                KEY_ALARM_FONT, KEY_SORT_ALARM, KEY_DISPLAY_ENABLED_ALARMS_FIRST, KEY_DISPLAY_LOCKED_ALARMS_FIRST,
                KEY_ENABLE_ALARM_SORTING_BY_CATEGORY, KEY_DISPLAY_ENABLED_ALARM_BADGE, KEY_DELETE_ALARMS_WITH_CATEGORY,
                KEY_SWITCH_TO_NEW_CATEGORY, KEY_DISPLAY_CATEGORY_NAVIGATION_BUTTONS, KEY_ENABLE_ALARM_FAB_LONG_PRESS,
                KEY_DISPLAY_TIME_REMAINING_UNTIL_NEXT_ALARM, KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING -> {

                    mAreSettingsChanged = true

                    if (isResumed) {
                        applySettingsChanges()
                    }
                }
            }
        }
    }

    private var mIsTimeRemainingUntilNextAlarmDisplayed = false
    private var mNextAlarmTimeInMillis: Long = -1
    private val mNextAlarmUpdater: Runnable = object : Runnable {
        override fun run() {
            if (mBinding == null || !isAdded) {
                return
            }

            if (mNextAlarmTimeInMillis > 0) {
                val currentTime = System.currentTimeMillis()
                val delta = mNextAlarmTimeInMillis - currentTime

                if (delta > 0) {
                    val remainingTime = AlarmUtils.formatTimeRemainingUntilNextAlarm(requireContext(), delta)

                    mBinding!!.timeRemainingUntilNextAlarmText.text = remainingTime

                    val delay = 60000L - currentTime % 60000
                    mBinding!!.timeRemainingUntilNextAlarmText.postDelayed(this, delay)
                } else {
                    mBinding!!.timeRemainingUntilNextAlarmText.removeCallbacks(this)
                }
            }
        }
    }

    // Data
    private var mCursorLoader: Loader<*>? = null
    private var mPendingAlarmToEdit: Alarm? = null
    private var mScrollToAlarmId: Long = Alarm.INVALID_ID
    private var mCurrentUpdateToken: Long = 0
    private var mLastSortOrder: String? = null
    private var mCurrentCategoryId: Long = 0

    // Controllers
    private var mItemAdapter: AlarmAdapter? = null
    private var mAlarmUpdateHandler: AlarmUpdateHandler? = null
    private var mEmptyViewController: EmptyViewController? = null
    private var mAlarmTimeClickHandler: AlarmTimeClickHandler? = null

    private val mVolumeHandler = Handler(Looper.getMainLooper())
    private val mVolumeRunnable = Runnable { refreshUIState() }
    private val mVolumeReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (RingtoneUtils.VOLUME_CHANGED_ACTION == intent.action) {
                mVolumeHandler.removeCallbacks(mVolumeRunnable)
                mVolumeHandler.postDelayed(mVolumeRunnable, 200)
            }
        }
    }

    private val mAlarmTabListener: TabLayout.OnTabSelectedListener = object : TabLayout.OnTabSelectedListener {
        override fun onTabSelected(tab: TabLayout.Tab) {
            updateTabTypeface(tab, true)

            val tag = tab.tag
            if (tag is Long) {
                val newCategoryId = tag

                if (mCurrentCategoryId != newCategoryId) {
                    mCurrentCategoryId = newCategoryId
                    mShouldAnimateCategoryChange = true

                    if (!ThemeUtils.areSystemAnimationsDisabled(requireContext()) && !mEmptyViewController!!.isEmpty()) {
                        mBinding!!.alarmRecyclerView.animate().cancel()
                        mBinding!!.alarmRecyclerView.animate()
                            .alpha(0f)
                            .setDuration(300)
                            .withEndAction {
                                if (isAdded) {
                                    mCursorLoader = LoaderManager.getInstance(this@AlarmFragment).restartLoader(0, null, this@AlarmFragment)
                                }
                            }
                            .start()
                    } else {
                        mCursorLoader = LoaderManager.getInstance(this@AlarmFragment).restartLoader(0, null, this@AlarmFragment)
                    }
                }
            }
        }

        override fun onTabUnselected(tab: TabLayout.Tab) {
            updateTabTypeface(tab, false)
        }

        override fun onTabReselected(tab: TabLayout.Tab) {
            val tag = tab.tag
            if (tag is Long) {
                val categoryId = tag

                if (categoryId != Alarm.DEFAULT_CATEGORY_ID) {
                    val categoryName = if (tab.text != null) tab.text.toString() else ""
                    val dialog = CategoryDialogFragment.newInstance(categoryId, categoryName)
                    CategoryDialogFragment.show(parentFragmentManager, dialog)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mToolbarSearchIcon = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_search)
        if (mToolbarSearchIcon != null) {
            DrawableCompat.setTint(
                mToolbarSearchIcon!!,
                MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorOnSurface, Color.BLACK)
            )
        }

        if (savedInstanceState != null) {
            mSideButtonsVisible = savedInstanceState.getBoolean(KEY_SIDE_BUTTONS_VISIBLE, false)
            mCurrentCategoryId = savedInstanceState.getLong(SAVE_STATE_CATEGORY_ID, Alarm.DEFAULT_CATEGORY_ID)
        } else {
            mCurrentCategoryId = SettingsDAO.getDefaultAlarmCategory(getPrefs())
        }

        refreshSettings()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        super.onCreateView(inflater, container, savedInstanceState)

        mBinding = AlarmFragmentBinding.inflate(inflater, container, false)

        mBinding!!.alarmVolumeWarningBanner.volumeWarningButton.setOnClickListener { v ->
            Utils.performHapticFeedback(v, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            RingtoneUtils.fixAlarmStreamLow(requireContext())
        }

        mEmptyViewController = EmptyViewController(mBinding!!.alarmRecyclerView, mBinding!!.alarmEmptyView)

        mAlarmUpdateHandler = AlarmUpdateHandler(
            requireContext(), getPrefs(), getGeneralTypeface(), this, mBinding!!.alarmRootView, isVibrationsEnabled())

        val uiConfig = AlarmTimeClickHandler.Config(
            SettingsDAO.getMaterialTimePickerStyle(getPrefs()),
            getFontsConfig(),
            SettingsDAO.getGlobalIntentId(getPrefs())
        )

        mAlarmTimeClickHandler = AlarmTimeClickHandler(this, mAlarmUpdateHandler!!, uiConfig, object : AlarmTimeClickHandler.AlarmFactory {
            override fun createDefaultAlarm(hour: Int, minute: Int): Alarm {
                return buildNewAlarm(hour, minute)
            }
        })

        val gestureDetector = GestureDetector(requireContext(), object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: MotionEvent): Boolean {
                hideSideButtonsWithFabAnimation()
                return true
            }
        })

        mBinding!!.alarmRootView.setOnClickListener { hideSideButtonsWithFabAnimation() }

        mBinding!!.alarmRecyclerView.setOnTouchListener { v, event ->
            gestureDetector.onTouchEvent(event)
            false
        }

        mBinding!!.alarmRecyclerView.layoutManager = layoutManager

        mBinding!!.alarmRecyclerView.addItemDecoration(GridSpacingItemDecoration(getDisplayMetrics(), isRtl()))

        ThemeUtils.applyFabPaddingToRecyclerView(requireContext(), mBinding!!.alarmRecyclerView, getFabClearancePx())

        val animator = mBinding!!.alarmRecyclerView.itemAnimator
        if (animator is SimpleItemAnimator) {
            // Disable flash/blinking during updates (notifyItemChanged)
            animator.supportsChangeAnimations = false
        }

        // Schedule a runnable to update the "Today/Tomorrow" values displayed for non-repeating
        // alarms when midnight passes.
        getUiDataModel().addMidnightCallback(mMidnightUpdater, 100)

        return mBinding!!.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (savedInstanceState != null) {
            mIsSearchMode = savedInstanceState.getBoolean(KEY_IS_SEARCH_MODE, false)
            mIsSearchFocused = savedInstanceState.getBoolean(KEY_IS_SEARCH_FOCUSED, false)
            mCurrentSearchQuery = savedInstanceState.getString(KEY_SEARCH_QUERY, "")
            val restoredAlarm = BundleCompat.getParcelable(savedInstanceState, KEY_SELECTED_ALARM, Alarm::class.java)

            if (restoredAlarm != null && mAlarmTimeClickHandler != null) {
                mAlarmTimeClickHandler!!.setSelectedAlarm(restoredAlarm)
            }
        }

        val datePattern = DateFormat.getBestDateTimePattern(getLocale(), getString(R.string.abbrev_wday_month_day_no_year))
        val datePatternWithYear = DateFormat.getBestDateTimePattern(getLocale(), getString(R.string.abbrev_wday_month_day_with_year))

        val dateConfig = UiConfig.DateFormat(getLocale(), datePattern, datePatternWithYear)

        mBinding!!.alarmVolumeWarningBanner.volumeWarningText.setTypeface(getGeneralBoldTypeface())
        mBinding!!.alarmVolumeWarningBanner.volumeWarningButton.setTypeface(getGeneralBoldTypeface())

        mBinding!!.nextAlarmTimeText.setTypeface(getGeneralBoldTypeface())
        mBinding!!.timeRemainingUntilNextAlarmText.setTypeface(getGeneralBoldTypeface())

        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
            mBinding!!.nextAlarmTimeText,
            12,
            20,
            1,
            TypedValue.COMPLEX_UNIT_SP
        )

        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
            mBinding!!.timeRemainingUntilNextAlarmText,
            12,
            16,
            1,
            TypedValue.COMPLEX_UNIT_SP
        )

        mItemAdapter = AlarmAdapter(requireContext(), getFontsConfig(), dateConfig, getScreenConfig(), getCardStyleConfig(),
            getHapticsConfig(), mWeekdayOrder!!, mIs24HourFormat, object : AlarmAdapter.AlarmStateProvider {
                override fun isRepeatDayStyleEnabled(alarmId: Long): Boolean {
                    return SettingsDAO.isRepeatDayStyleEnabled(getPrefs(), alarmId)
                }

                override fun canPreemptivelyDismiss(alarm: Alarm): Boolean {
                    return alarm.canPreemptivelyDismiss(SettingsDAO.isDismissButtonDisplayedWhenAlarmEnabled(getPrefs()))
                }

                override fun isDismissButtonDisplayed(): Boolean {
                    return SettingsDAO.isDismissButtonDisplayedWhenAlarmEnabled(getPrefs())
                }
            }
        )

        mBinding!!.alarmRecyclerView.adapter = mItemAdapter

        mItemAdapter!!.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {
            override fun onChanged() {
                super.onChanged()

                refreshUIState()
            }
        })

        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                // Do not populate the menu while scrolling between tabs.
                // This ensures the search icon disappears instantly instead of lingering during the swipe.
                val activity = activity
                if (activity is DeskClock && activity.isScrollingTabs()) {
                    return
                }

                val searchItem = menu.add(0, R.id.menu_alarm_search, 0, R.string.search_alarm_title)

                configureSearchBar(searchItem)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                return false
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)

        val callback = AlarmItemTouchHelper(
            requireContext(), this, mBinding!!.alarmRecyclerView, getFontsConfig(), getScreenConfig(), getHapticsConfig())

        val itemTouchHelper = ItemTouchHelper(callback)

        if (ThemeUtils.areSystemAnimationsDisabled(requireContext())) {
            itemTouchHelper.attachToRecyclerView(null)
        } else {
            itemTouchHelper.attachToRecyclerView(mBinding!!.alarmRecyclerView)
        }

        mLastSortOrder = mSortingPref + "_enabledFirst=" + mAreEnabledAlarmsFirst + "_lockedFirst=" + mAreLockedAlarmsFirst

        mCursorLoader = LoaderManager.getInstance(this).initLoader(0, null, this)

        setupAlarmCategoryTabs()

        setupFragmentResultListeners()

        getPrefs().registerOnSharedPreferenceChangeListener(mPrefListener)
    }

    override fun onStart() {
        super.onStart()

        val filter = IntentFilter(RingtoneUtils.VOLUME_CHANGED_ACTION)
        if (SdkUtils.isAtLeastAndroid13()) {
            requireContext().registerReceiver(mVolumeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            requireContext().registerReceiver(mVolumeReceiver, filter)
        }
    }

    override fun onResume() {
        super.onResume()

        val isSystem24Hour = getDataModel().is24HourFormat()

        if (mAreSettingsChanged || mIs24HourFormat != isSystem24Hour) {
            applySettingsChanges()
        }

        // Check if another app asked us to create a blank new alarm.
        val intent = requireActivity().intent

        if (intent != null) {
            if (intent.hasExtra(ALARM_CREATE_NEW_INTENT_EXTRA)) {
                getUiDataModel().setSelectedTab(ALARMS)
                if (intent.getBooleanExtra(ALARM_CREATE_NEW_INTENT_EXTRA, false)) {
                    // An external app asked us to create a blank alarm.
                    startCreatingAlarm()
                }

                // Remove the CREATE_NEW extra now that we've processed it.
                intent.removeExtra(ALARM_CREATE_NEW_INTENT_EXTRA)
            } else if (intent.hasExtra(SCROLL_TO_ALARM_INTENT_EXTRA)) {
                getUiDataModel().setSelectedTab(ALARMS)

                val alarmId = intent.getLongExtra(SCROLL_TO_ALARM_INTENT_EXTRA, Alarm.INVALID_ID)
                if (alarmId != Alarm.INVALID_ID) {
                    val appContext = requireContext().applicationContext
                    val cr = appContext.contentResolver

                    AppExecutors.getDiskIO().execute {
                        val targetAlarm = Alarm.getAlarm(cr, alarmId)

                        AppExecutors.getMainThread().post {
                            if (mBinding != null && targetAlarm != null && isAdded) {

                                setSmoothScrollStableId(alarmId)

                                if (mAreSortedByCategory && isCategoryMissing(mCurrentCategoryId, targetAlarm.categoryIds)) {
                                    selectAlarmTab(targetAlarm.categoryIds!![0], false)
                                } else if (mCursorLoader != null && mCursorLoader!!.isStarted) {
                                    // We need to force a reload here to make sure we have the latest view
                                    // of the data to scroll to.
                                    mCursorLoader!!.forceLoad()
                                }
                            }
                        }
                    }
                }

                if (intent.hasExtra(AlarmNotifications.EXTRA_MISSED_ALARM_NOTIFICATION)) {
                    if (intent.getBooleanExtra(AlarmNotifications.EXTRA_MISSED_ALARM_NOTIFICATION, false)) {
                        val notificationId = intent.getIntExtra(AlarmNotifications.EXTRA_NOTIFICATION_ID, -1)
                        val instanceId = intent.getLongExtra(AlarmNotifications.EXTRA_MISSED_ALARM_INSTANCE_ID, -1)

                        // Cancel the missed alarm notification
                        if (notificationId != -1) {
                            NotificationManagerCompat.from(requireContext()).cancel(notificationId)
                        }

                        // Update the missed alarm notifications group
                        AlarmNotifications.updateMissedAlarmGroupNotification(requireContext(), notificationId, null)

                        // Clean instance
                        if (instanceId != -1L) {
                            val appContext = requireContext().applicationContext
                            val cr = appContext.contentResolver

                            AppExecutors.getDiskIO().execute {
                                val instance = AlarmInstance.getInstance(cr, instanceId)
                                if (instance != null) {
                                    AlarmStateManager.deleteInstanceAndUpdateParent(appContext, getPrefs(), instance, false)
                                }
                            }
                        }

                        // Remove Extras related to missed alarms
                        intent.removeExtra(AlarmNotifications.EXTRA_MISSED_ALARM_NOTIFICATION)
                        intent.removeExtra(AlarmNotifications.EXTRA_NOTIFICATION_ID)
                        intent.removeExtra(AlarmNotifications.EXTRA_MISSED_ALARM_INSTANCE_ID)
                    }
                }

                // Remove the SCROLL_TO_ALARM extra now that we've processed it.
                intent.removeExtra(SCROLL_TO_ALARM_INTENT_EXTRA)
            }
        }

        if (view != null) {
            view!!.post {
                if (!isAdded || mBinding == null) {
                    return@post
                }

                // If the sort order has changed since last time, reload the alarms
                val currentSortOrder = mSortingPref + "_enabledFirst=" + mAreEnabledAlarmsFirst + "_lockedFirst=" + mAreLockedAlarmsFirst

                if (currentSortOrder != mLastSortOrder) {
                    mLastSortOrder = currentSortOrder
                    mCursorLoader = LoaderManager.getInstance(this@AlarmFragment).restartLoader(0, null, this@AlarmFragment)
                }
            }
        }

        restoreMaterialTimePickerListener()
    }

    override fun onPause() {
        super.onPause()

        // When the user places the app in the background by pressing "home", dismiss the toast bar.
        // However, since there is no way to determine if home was pressed, just dismiss any existing toast bar
        // when restarting the app.
        mAlarmUpdateHandler!!.hideUndoBar()

        // Hide side buttons and reset the search bar only if we're leaving the activity (not rotating the screen)
        if (!requireActivity().isChangingConfigurations) {
            resetFabAndButtonsState()

            if (mIsSearchMode) {
                mIsSearchMode = false
                mIsSearchFocused = false
                mCurrentSearchQuery = ""

                if (mAreSortedByCategory) {
                    mBinding!!.alarmCategoryTabsContainer.visibility = VISIBLE
                }

                if (mItemAdapter != null) {
                    mItemAdapter!!.filter("")
                }

                requireActivity().invalidateOptionsMenu()
            }
        }
    }

    override fun onStop() {
        super.onStop()

        requireContext().unregisterReceiver(mVolumeReceiver)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putBoolean(KEY_IS_SEARCH_MODE, mIsSearchMode)
        outState.putBoolean(KEY_IS_SEARCH_FOCUSED, mIsSearchFocused)
        outState.putString(KEY_SEARCH_QUERY, mCurrentSearchQuery)

        if (mAlarmTimeClickHandler != null && mAlarmTimeClickHandler!!.getSelectedAlarm() != null) {
            outState.putParcelable(KEY_SELECTED_ALARM, mAlarmTimeClickHandler!!.getSelectedAlarm())
        }

        outState.putBoolean(KEY_SIDE_BUTTONS_VISIBLE, mSideButtonsVisible)
        outState.putLong(SAVE_STATE_CATEGORY_ID, mCurrentCategoryId)
    }

    override fun onDestroyView() {
        getUiDataModel().removePeriodicCallback(mMidnightUpdater)

        getPrefs().unregisterOnSharedPreferenceChangeListener(mPrefListener)

        mAreSettingsChanged = false
        mIsSearchMode = false
        mIsSearchFocused = false

        mVolumeHandler.removeCallbacks(mVolumeRunnable)

        mBinding!!.timeRemainingUntilNextAlarmText.removeCallbacks(mNextAlarmUpdater)

        mBinding!!.alarmRecyclerView.adapter = null
        mBinding!!.alarmCategoryTabs.clearOnTabSelectedListeners()

        mBinding = null
        mEmptyViewController = null
        mAlarmUpdateHandler = null
        mAlarmTimeClickHandler = null

        super.onDestroyView()
    }

    override fun onDestroy() {
        ToastManager.cancelToast()

        super.onDestroy()
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val sortByCategory = !mIsSearchMode && mAreSortedByCategory

        return Alarm.getAlarmsCursorLoader(
            requireContext(), mSortingPref!!, mAreEnabledAlarmsFirst, mAreLockedAlarmsFirst, sortByCategory, mCurrentCategoryId)
    }

    override fun onLoadFinished(cursorLoader: Loader<Cursor>, data: Cursor) {
        val itemHolders = ArrayList<AlarmItemHolder>(data.count)

        // Convert each row in the cursor into an AlarmItemHolder.
        // Note: If the user selected Manual Sort or Creation Date, the cursor is ALREADY correctly sorted by the SQL query
        // in getAlarmsCursorLoader().
        data.moveToFirst()
        while (!data.isAfterLast) {
            val alarm = Alarm(data)
            val alarmInstance = AlarmInstance(data, true)
            val itemHolder = AlarmItemHolder(alarm, alarmInstance, getLocale(), mAlarmTimeClickHandler!!)

            itemHolders.add(itemHolder)
            data.moveToNext()
        }

        val wantsSortByNextAlarmTime = mSortingPref == SORT_ALARM_BY_NEXT_ALARM_TIME
        val wantsSortByName = mSortingPref == SORT_ALARM_BY_NAME

        // We only need to manually sort in memory for complex calculations that SQL cannot handle natively
        // (like Collator accents or Calendar next alarm times).

        // Sort by name if requested
        if (wantsSortByName) {
            val collator = Collator.getInstance()
            // Ignore case and respect accents
            collator.strength = Collator.SECONDARY

            Collections.sort(itemHolders) { h1, h2 ->
                if (mAreLockedAlarmsFirst && h1.item.lock != h2.item.lock) {
                    return@sort if (h1.item.lock) -1 else 1
                }

                if (mAreEnabledAlarmsFirst && h1.item.enabled != h2.item.enabled) {
                    return@sort if (h1.item.enabled) -1 else 1
                }

                val l1 = if (h1.item.label != null) h1.item.label else ""
                val l2 = if (h2.item.label != null) h2.item.label else ""
                collator.compare(l1, l2)
            }
        } else if (wantsSortByNextAlarmTime) {
            // Sort by next alarm time if requested
            val now = Calendar.getInstance()
            Collections.sort(itemHolders) { h1, h2 ->
                if (mAreLockedAlarmsFirst && h1.item.lock != h2.item.lock) {
                    return@sort if (h1.item.lock) -1 else 1
                }

                if (mAreEnabledAlarmsFirst && h1.item.enabled != h2.item.enabled) {
                    // Sort enabled alarms before disabled ones: true comes before false
                    return@sort if (h1.item.enabled) -1 else 1
                }

                // Get the next scheduled alarm time for each item
                val t1 = h1.item.getSortableNextAlarmTime(requireContext(), h1.getAlarmInstance(), now)
                val t2 = h2.item.getSortableNextAlarmTime(requireContext(), h2.getAlarmInstance(), now)

                // Both alarms have valid upcoming times: compare them chronologically
                java.lang.Long.compare(t1.timeInMillis, t2.timeInMillis)
            }
        }

        // Apply the final list to the adapter
        setAdapterItems(itemHolders, SystemClock.elapsedRealtime())
    }

    override fun onLoaderReset(cursorLoader: Loader<Cursor>) {
    }

    override fun setSmoothScrollStableId(stableId: Long) {
        mScrollToAlarmId = stableId
    }

    override fun onFabClick() {
        mAlarmUpdateHandler!!.hideUndoBar()

        if (mIsFabLongPressEnabled) {
            startCreatingAlarm()
        } else {
            mSideButtonsVisible = true
            updateFab(FabContainer.FAB_AND_BUTTONS_SHRINK_AND_EXPAND)
        }
    }

    override fun onUpdateFab(fab: ImageView) {
        if (mIsSearchMode) {
            fab.visibility = INVISIBLE
            return
        }

        fab.setImageResource(R.drawable.ic_add)
        fab.contentDescription = getString(R.string.button_alarms)

        if (mIsFabLongPressEnabled) {
            fab.visibility = VISIBLE

            fab.setOnLongClickListener {
                mAlarmUpdateHandler!!.hideUndoBar()
                startCreatingAlarmWithDelay()
                true
            }
        } else {
            if (mSideButtonsVisible) {
                fab.visibility = INVISIBLE
            } else {
                fab.visibility = VISIBLE
                fab.setOnLongClickListener { v ->
                    CustomTooltip.showAbove(v, getGeneralTypeface(), getDisplayMetrics(), fab.contentDescription.toString(), true)
                    true
                }
            }
        }
    }

    override fun onUpdateFabButtons(left: ImageView, right: ImageView) {
        if (mIsSearchMode) {
            left.visibility = INVISIBLE
            right.visibility = INVISIBLE
            return
        }

        if (!mIsFabLongPressEnabled && mSideButtonsVisible) {
            left.visibility = VISIBLE
            right.visibility = VISIBLE

            left.isClickable = true
            left.setImageDrawable(AppCompatResources.getDrawable(requireContext(), R.drawable.ic_av_timer))
            left.contentDescription = getString(R.string.button_alarms_with_delay)
            left.setOnClickListener {
                startCreatingAlarmWithDelay()
                hideSideButtonsWithFabAnimation()
            }
            left.setOnLongClickListener { v ->
                CustomTooltip.showAbove(v, getGeneralTypeface(), getDisplayMetrics(), left.contentDescription.toString(), true)
                true
            }

            right.isClickable = true
            right.setImageDrawable(AppCompatResources.getDrawable(requireContext(), R.drawable.ic_alarm_add))
            right.contentDescription = getString(R.string.button_alarms)
            right.setOnClickListener {
                startCreatingAlarm()
                hideSideButtonsWithFabAnimation()
            }
            right.setOnLongClickListener { v ->
                CustomTooltip.showAbove(v, getGeneralTypeface(), getDisplayMetrics(), right.contentDescription.toString(), true)
                true
            }

            return
        }

        if (mAreSortedByCategory && mAreCategoryNavigationButtonsDisplayed) {
            left.visibility = VISIBLE
            right.visibility = VISIBLE

            left.isClickable = true
            left.setImageDrawable(AppCompatResources.getDrawable(requireContext(), R.drawable.ic_arrow_left))
            left.contentDescription = getString(R.string.previous_category_description)
            left.setOnClickListener { navigateCategory(false) }
            left.setOnLongClickListener { v ->
                CustomTooltip.showAbove(v, getGeneralTypeface(), getDisplayMetrics(), left.contentDescription.toString(), true)
                true
            }

            right.isClickable = true
            right.setImageDrawable(AppCompatResources.getDrawable(requireContext(), R.drawable.ic_arrow_right))
            right.contentDescription = getString(R.string.next_category_description)
            right.setOnClickListener { navigateCategory(true) }
            right.setOnLongClickListener { v ->
                CustomTooltip.showAbove(v, getGeneralTypeface(), getDisplayMetrics(), right.contentDescription.toString(), true)
                true
            }

            return
        }

        left.visibility = INVISIBLE
        right.visibility = INVISIBLE
    }

    override fun canDrag(): Boolean {
        if (mIsSearchMode) {
            return false
        }

        return SORT_ALARM_MANUALLY == mSortingPref
    }

    override fun canSwipe(viewHolder: RecyclerView.ViewHolder): Boolean {
        if (viewHolder !is AlarmItemViewHolder) {
            return false
        }

        val itemHolder = viewHolder.getItemHolder()!!

        val bottomSheet: Fragment? = parentFragmentManager.findFragmentByTag(AlarmEditBottomSheetFragment.TAG)
        val delayDialog: Fragment? = parentFragmentManager.findFragmentByTag(AlarmDelayPickerDialogFragment.TAG)

        return !(bottomSheet != null && bottomSheet.isAdded) &&
            !(delayDialog != null && delayDialog.isAdded) &&
            !itemHolder.item.lock
    }

    override fun onRowMoved(fromPosition: Int, toPosition: Int) {
        mItemAdapter!!.swapItems(fromPosition, toPosition)
    }

    override fun onRowSelected(viewHolder: RecyclerView.ViewHolder) {
        // Draw a shadow under the alarm card when it's dragging
        viewHolder.itemView.translationZ = dpToPx(6f, getDisplayMetrics())
    }

    override fun onRowClear(viewHolder: RecyclerView.ViewHolder) {
        // Remove the shadow under the alarm card when the drag is complete.
        viewHolder.itemView.translationZ = 0f
    }

    override fun onRowSaved() {
        mIsReordering = true
        saveManualSortOrder()
    }

    override fun onRowSwiped(viewHolder: RecyclerView.ViewHolder) {
        val alarmHolder = viewHolder as AlarmItemViewHolder
        val itemHolder = alarmHolder.getItemHolder()!!

        mItemAdapter!!.removeItem(itemHolder)
        val alarm = itemHolder.item
        Events.sendAlarmEvent(R.string.action_delete, R.string.label_deskclock)
        mAlarmUpdateHandler!!.asyncDeleteAlarm(alarm)
    }

    override fun onSwipeStarted() {
        hideSideButtonsWithFabAnimation()
    }

    override fun getFontsConfig(): UiConfig.Fonts {
        return UiConfig.Fonts(getGeneralTypeface(), getGeneralBoldTypeface(), getAlarmBoldTypeface(), null, null, null)
    }

    private val layoutManager: LinearLayoutManager
        get() {
            if (isTablet() && isLandscape()) {
                return GridLayoutManager(requireContext(), 3)
            }

            // Small landscape windows (like the cover screen of a flip phone) are too narrow for two columns
            val isWideEnoughForTwoColumns = resources.configuration.screenWidthDp >= 560

            if (isTablet() || (isLandscape() && isWideEnoughForTwoColumns)) {
                return GridLayoutManager(requireContext(), 2)
            }

            return LinearLayoutManager(requireContext())
        }

    /**
     * Checks if the alarm list is empty and triggers the UI update using the globally cached state.
     */
    private fun refreshUIState() {
        if (mBinding == null || mItemAdapter == null || !isAdded) {
            return
        }

        val noAlarms = mItemAdapter!!.itemCount == 0

        updateUIStatesAndAnimate(noAlarms, mGlobalHasActiveAlarms)
    }

    /**
     * Orchestrates the visibility and smooth transition animations (Fade and ChangeBounds) for the
     * volume warning banner, the next alarm time text, the category tabs, and the empty view.
     * Ensures all state changes are animated cleanly without visual conflicts.
     *
     * @param noAlarms        True if the current category (or search result) has no alarms to display.
     * @param hasActiveAlarms True if there is at least one globally active alarm across all categories.
     */
    private fun updateUIStatesAndAnimate(noAlarms: Boolean, hasActiveAlarms: Boolean) {
        // Determine the target visibility for the volume banner
        val isStreamLow = mIsLowAlarmVolumeWarningEnabled && RingtoneUtils.isAlarmStreamLow(requireContext())
        val shouldShowBanner = hasActiveAlarms && isStreamLow && !mIsSearchMode
        val targetBannerVisibility = if (shouldShowBanner) VISIBLE else GONE
        val bannerWillChange = !isCustomAlarmVolumePlaying() &&
            mBinding!!.alarmVolumeWarningBanner.volumeWarningBanner.visibility != targetBannerVisibility

        // Determine the target visibility for the next alarm time text
        val shouldShowNextAlarm = mIsTimeRemainingUntilNextAlarmDisplayed && hasActiveAlarms && !mIsSearchMode
        val targetNextAlarmVisibility = if (shouldShowNextAlarm) VISIBLE else GONE
        val nextAlarmWillChange = mBinding!!.nextAlarmTimeLayout.visibility != targetNextAlarmVisibility

        // Determine the target visibility for the tabs
        val shouldShowTabs = !mIsSearchMode && mAreSortedByCategory
        val targetTabsVisibility = if (shouldShowTabs) VISIBLE else GONE
        val tabsWillChange = mBinding!!.alarmCategoryTabsContainer.visibility != targetTabsVisibility ||
            mBinding!!.addCategoryButton.visibility != targetTabsVisibility

        // Determine if the empty view needs to be toggled
        val emptyStateWillChange = mEmptyViewController!!.isEmpty() != noAlarms

        // Only animate if the view has finished drawing (isLaidOut) and the window is stable (hasWindowFocus).
        // This bypasses the TransitionManager during device rotations and prevents the empty state image
        // from getting stuck in an invisible state.
        val canAnimate = mBinding!!.alarmRootView.isLaidOut && mBinding!!.alarmRootView.hasWindowFocus()

        var transitionToTrack: Transition? = null

        if (bannerWillChange || nextAlarmWillChange || tabsWillChange || emptyStateWillChange) {
            if (canAnimate) {
                // Exclude children to prevent TransitionManager from interfering with
                // internal updates like RecyclerView item resizing (Switch toggles)
                // or TabLayout badge updates. It treats them as solid blocks instead.
                val combinedTransition = (TransitionSet()
                    .setOrdering(TransitionSet.ORDERING_TOGETHER)
                    .excludeChildren(mBinding!!.alarmCategoryTabsContainer, true)
                    .excludeChildren(mBinding!!.alarmRecyclerView, true)) as TransitionSet

                if (emptyStateWillChange) {
                    if (noAlarms && mBinding!!.alarmRecyclerView.alpha == 0f) {
                        val emptyFadeIn = Fade(Fade.IN)
                        emptyFadeIn.addTarget(mBinding!!.alarmEmptyView)
                        emptyFadeIn.duration = 200
                        combinedTransition.addTransition(emptyFadeIn)
                    } else {
                        combinedTransition.addTransition(mEmptyViewController!!.getTransition())
                    }
                }

                val fade = Fade()
                if (bannerWillChange) {
                    fade.addTarget(mBinding!!.alarmVolumeWarningBanner.volumeWarningBanner)
                }
                if (nextAlarmWillChange) {
                    fade.addTarget(mBinding!!.nextAlarmTimeLayout)
                }
                if (tabsWillChange) {
                    fade.addTarget(mBinding!!.alarmCategoryTabsContainer)
                    fade.addTarget(mBinding!!.addCategoryButton)
                }

                if (bannerWillChange || nextAlarmWillChange || tabsWillChange) {
                    combinedTransition.addTransition(fade)
                    combinedTransition.addTransition(ChangeBounds())
                }

                TransitionManager.beginDelayedTransition(mBinding!!.alarmRootView, combinedTransition)
                transitionToTrack = combinedTransition
            }

            // Apply visibility changes immediately (TransitionManager will animate them)
            if (bannerWillChange) {
                mBinding!!.alarmVolumeWarningBanner.volumeWarningBanner.visibility = targetBannerVisibility
            }
            if (nextAlarmWillChange) {
                mBinding!!.nextAlarmTimeLayout.visibility = targetNextAlarmVisibility
            }
            if (tabsWillChange) {
                mBinding!!.alarmCategoryTabsContainer.visibility = targetTabsVisibility
                mBinding!!.addCategoryButton.visibility = targetTabsVisibility
            }

            // Apply the empty state visibility. The combined transition triggered above will automatically
            // intercept and animate these changes.
            mEmptyViewController!!.setEmpty(noAlarms)
        } else {
            // No animation needed, just apply the state directly.
            mEmptyViewController!!.setEmpty(noAlarms)
        }

        // If a transition was triggered, attach a listener to block the BottomSheet until it finishes.
        if (transitionToTrack != null) {
            mIsUiTransitioning = true
            transitionToTrack.addListener(object : Transition.TransitionListener {
                override fun onTransitionStart(transition: Transition) {}
                override fun onTransitionCancel(transition: Transition) {}
                override fun onTransitionPause(transition: Transition) {}
                override fun onTransitionResume(transition: Transition) {}

                override fun onTransitionEnd(transition: Transition) {
                    transition.removeListener(this)
                    mIsUiTransitioning = false
                }
            })
        }
    }

    /**
     * Checks if the custom alarm volume dialog is currently open inside the bottom sheet.
     *
     * @return True if the volume dialog is visible, false otherwise.
     */
    private fun isCustomAlarmVolumePlaying(): Boolean {
        val bottomSheet: Fragment? = parentFragmentManager.findFragmentByTag(AlarmEditBottomSheetFragment.TAG)
        if (SettingsDAO.getAlarmFeaturesToDisplay(getPrefs()).contains(VISIBLE_VOLUME) && bottomSheet != null && bottomSheet.isAdded) {
            val volumeDialog: Fragment? = bottomSheet.childFragmentManager.findFragmentByTag(AlarmVolumeDialogFragment.TAG)
            return volumeDialog != null && volumeDialog.isAdded
        }

        return false
    }

    @SuppressLint("AlwaysShowAction")
    private fun configureSearchBar(searchItem: MenuItem) {
        searchItem.icon = mToolbarSearchIcon
        searchItem.setShowAsAction(MenuItem.SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW or MenuItem.SHOW_AS_ACTION_ALWAYS)

        val searchView = SearchView(requireContext())
        searchView.layoutParams = Toolbar.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        searchView.setQueryHint(getString(R.string.search_alarm_title))
        searchView.setIconifiedByDefault(false)
        searchView.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI)
        searchView.setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        searchView.background = ThemeUtils.pillBackgroundFromAttr(
            requireContext(), resources.displayMetrics, com.google.android.material.R.attr.colorSecondaryContainer
        )

        // Apply custom font to the search text and remove the "Autofill" menu
        val searchText = searchView.findViewById<TextView>(androidx.appcompat.R.id.search_src_text)
        if (searchText != null) {
            searchText.typeface = getGeneralTypeface()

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

                updateFab(FabContainer.FAB_AND_BUTTONS_SHRINK_AND_EXPAND)

                LoaderManager.getInstance(this@AlarmFragment).restartLoader(0, null, this@AlarmFragment)

                val activity = activity
                if (activity is DeskClock) {
                    activity.getToolBar().post {
                        ThemeUtils.applyToolbarTooltips(activity.getToolBar(), getGeneralTypeface(), getDisplayMetrics())
                    }
                }

                return true
            }

            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                mIsSearchMode = false
                mCurrentSearchQuery = ""

                updateFab(FabContainer.FAB_AND_BUTTONS_SHRINK_AND_EXPAND)

                if (mItemAdapter != null) {
                    mItemAdapter!!.filter("")
                }

                LoaderManager.getInstance(this@AlarmFragment).restartLoader(0, null, this@AlarmFragment)

                return true
            }
        }

        val textListener: SearchView.OnQueryTextListener = object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                searchView.clearFocus()
                return true
            }

            override fun onQueryTextChange(newText: String): Boolean {
                mCurrentSearchQuery = newText
                if (mItemAdapter != null) {
                    mItemAdapter!!.filter(newText)
                }

                return true
            }
        }

        val focusListener = View.OnFocusChangeListener { _, hasFocus -> mIsSearchFocused = hasFocus }

        // Restoring state after a device rotation
        if (mIsSearchMode) {
            if (mBinding != null) {
                mBinding!!.root.post {
                    if (!isAdded || mBinding == null) {
                        return@post
                    }

                    searchItem.expandActionView()
                    searchView.setQuery(mCurrentSearchQuery, false)

                    if (mIsSearchFocused) {
                        searchView.requestFocus()
                        searchView.postDelayed({
                            if (isAdded && activity != null) {
                                Utils.showKeyboard(activity!!.window, searchView)
                            }
                        }, Utils.UI_SETTLE_SHORT_DELAY_MS)
                    } else {
                        searchView.clearFocus()
                    }

                    searchItem.setOnActionExpandListener(expandListener)
                    searchView.setOnQueryTextListener(textListener)
                    searchView.setOnQueryTextFocusChangeListener(focusListener)
                }
            }
        } else {
            searchItem.setOnActionExpandListener(expandListener)
            searchView.setOnQueryTextListener(textListener)
            searchView.setOnQueryTextFocusChangeListener(focusListener)
        }
    }

    private fun setupFragmentResultListeners() {
        // We use Fragment Result API instead of a direct listener to safely pass data back from
        // DialogFragment. This approach allows the result to survive configuration changes and
        // fragment recreation.
        // Direct interface callbacks would be lost after a configuration change because
        // the original Fragment instance (and its listener) would be destroyed.

        val parentFM: FragmentManager = parentFragmentManager
        val viewLifecycleOwner: LifecycleOwner = viewLifecycleOwner

        parentFM.setFragmentResultListener(AlarmEditBottomSheetFragment.REQUEST_KEY, viewLifecycleOwner
        ) { requestKey, bundle ->
            val alarmId = bundle.getLong(AlarmEditBottomSheetFragment.SCROLL_TO_ALARM_ID, Alarm.INVALID_ID)
            if (alarmId != Alarm.INVALID_ID) {
                setSmoothScrollStableId(alarmId)
            }
        }

        parentFM.setFragmentResultListener(MaterialTimePickerDialogFragment.REQUEST_KEY, viewLifecycleOwner
        ) { requestKey, result ->
            val hours = result.getInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_HOURS)
            val minutes = result.getInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_MINUTES)

            val selected = mAlarmTimeClickHandler!!.getSelectedAlarm()
            if (selected != null) {
                setSmoothScrollStableId(selected.id)
            }

            mAlarmTimeClickHandler!!.setAlarm(hours, minutes)
        }

        parentFM.setFragmentResultListener(SpinnerTimePickerDialogFragment.REQUEST_KEY, viewLifecycleOwner
        ) { requestKey, result ->
            val hours = result.getInt(SpinnerTimePickerDialogFragment.BUNDLE_KEY_HOURS)
            val minutes = result.getInt(SpinnerTimePickerDialogFragment.BUNDLE_KEY_MINUTES)

            val selectedAlarm = mAlarmTimeClickHandler!!.getSelectedAlarm()
            if (selectedAlarm != null) {
                setSmoothScrollStableId(selectedAlarm.id)
            }

            mAlarmTimeClickHandler!!.setAlarm(hours, minutes)
        }

        parentFM.setFragmentResultListener(AlarmDelayPickerDialogFragment.REQUEST_KEY, viewLifecycleOwner
        ) { requestKey, result ->
            val hours = result.getInt(AlarmDelayPickerDialogFragment.BUNDLE_KEY_HOURS)
            val minutes = result.getInt(AlarmDelayPickerDialogFragment.BUNDLE_KEY_MINUTES)

            val selectedAlarm = mAlarmTimeClickHandler!!.getSelectedAlarm()
            if (selectedAlarm != null) {
                setSmoothScrollStableId(selectedAlarm.id)
            }

            mAlarmTimeClickHandler!!.setAlarmWithDelay(hours, minutes)
        }

        parentFM.setFragmentResultListener(CategoryDialogFragment.REQUEST_KEY, viewLifecycleOwner
        ) { requestKey, result ->
            val categoryId = result.getLong(CategoryDialogFragment.RESULT_CATEGORY_ID)
            val action = result.getInt(CategoryDialogFragment.RESULT_ACTION)
            val categoryName = result.getString(CategoryDialogFragment.RESULT_CATEGORY_NAME)

            val appContext = requireContext().applicationContext

            AppExecutors.getDiskIO().execute {
                if (action == CategoryDialogFragment.ACTION_SAVE) {
                    val values = ContentValues()
                    values.put(ClockContract.CategoryColumns.NAME, categoryName)

                    if (categoryId == -1L) {
                        // New category
                        val newUri = appContext.contentResolver.insert(ClockContract.CategoryColumns.CONTENT_URI, values)

                        if (newUri != null && mShouldSwitchToNewCategory) {
                            mCurrentCategoryId = ContentUris.parseId(newUri)
                        }
                    } else {
                        // Renaming
                        val updateUri = ContentUris.withAppendedId(ClockContract.CategoryColumns.CONTENT_URI, categoryId)
                        appContext.contentResolver.update(updateUri, values, null, null)
                    }
                } else if (action == CategoryDialogFragment.ACTION_DELETE) {
                    // Delete the category from the database
                    Alarm.deleteCategory(appContext.contentResolver, categoryId)

                    // If the deleted category was the default one, reset to "Default".
                    val defaultStartupCategoryId = SettingsDAO.getDefaultAlarmCategory(getPrefs())
                    if (defaultStartupCategoryId == categoryId) {
                        getPrefs().edit().putString(KEY_DEFAULT_ALARM_CATEGORY, Alarm.DEFAULT_CATEGORY_ID.toString()).apply()
                    }

                    val alarmsToUpdate = Alarm.getAlarmsByCategory(appContext.contentResolver, categoryId)

                    for (alarm in alarmsToUpdate) {
                        if (mDeleteAlarmsWithCategory) {
                            // Delete alarms with the category
                            AlarmStateManager.deleteAllInstances(appContext, getPrefs(), alarm.id)
                            Alarm.deleteAlarm(appContext.contentResolver, alarm.id)
                        } else {
                            // Filter to remove the deleted ID
                            val newIdsList = ArrayList<Long>()
                            for (id in alarm.categoryIds!!) {
                                if (id != categoryId) {
                                    newIdsList.add(id)
                                }
                            }

                            val newIds = LongArray(newIdsList.size)
                            for (i in newIdsList.indices) newIds[i] = newIdsList[i]

                            // Move all alarms from this category to the "Default" category
                            Alarm.updateCategoryIds(appContext.contentResolver, alarm.id, newIds)
                        }
                    }

                    // Return to the "Default" category
                    mCurrentCategoryId = Alarm.DEFAULT_CATEGORY_ID
                }

                // Refresh the interface
                AppExecutors.getMainThread().post {
                    if (isAdded) {
                        reloadAlarmCategoryTabs()

                        LoaderManager.getInstance(this@AlarmFragment).restartLoader(0, null, this@AlarmFragment)
                    }
                }
            }
        }
    }

    private fun setupAlarmCategoryTabs() {
        reloadAlarmCategoryTabs()
    }

    private fun reloadAlarmCategoryTabs() {
        if (!mAreSortedByCategory) {
            mBinding!!.addCategoryButton.visibility = GONE
            mBinding!!.alarmCategoryTabsContainer.visibility = GONE
            mBinding!!.alarmCategoryTabs.clearOnTabSelectedListeners()

            mBinding!!.alarmRecyclerView.setPadding(
                mBinding!!.alarmRecyclerView.paddingLeft,
                0,
                mBinding!!.alarmRecyclerView.paddingRight,
                mBinding!!.alarmRecyclerView.paddingBottom
            )

            mBinding!!.alarmRecyclerView.scrollToPosition(0)

            return
        }

        mBinding!!.alarmCategoryTabsContainer.visibility = VISIBLE

        mBinding!!.addCategoryButton.visibility = VISIBLE
        mBinding!!.addCategoryButton.setOnClickListener { showCreateAlarmCategoryDialog() }
        mBinding!!.addCategoryButton.setOnLongClickListener { v ->
            CustomTooltip.showAbove(
                v, getGeneralTypeface(), getDisplayMetrics(), getString(R.string.add_category_description), false)
            true
        }

        mBinding!!.alarmRecyclerView.setPadding(
            mBinding!!.alarmRecyclerView.paddingLeft,
            dpToPx(10f, getDisplayMetrics()).toInt(),
            mBinding!!.alarmRecyclerView.paddingRight,
            mBinding!!.alarmRecyclerView.paddingBottom
        )

        mBinding!!.alarmRecyclerView.scrollToPosition(0)

        val appContext = requireContext().applicationContext
        val cr = appContext.contentResolver

        AppExecutors.getDiskIO().execute {
            val categories = Alarm.getCategories(cr)

            AppExecutors.getMainThread().post {
                if (mBinding == null || !isAdded) {
                    return@post
                }

                // Set margin for the "Add category" button
                val isLandscapePhone = isLandscape() && !isTablet()
                val margin = dpToPx(10f, getDisplayMetrics()).toInt()
                val endMargin = if (isLandscapePhone) getFabClearancePx() + margin else margin

                val params = mBinding!!.addCategoryButton.layoutParams as ViewGroup.MarginLayoutParams
                params.marginEnd = endMargin
                mBinding!!.addCategoryButton.layoutParams = params

                configureTabContainer()

                mBinding!!.alarmCategoryTabs.clearOnTabSelectedListeners()
                mBinding!!.alarmCategoryTabs.removeAllTabs()

                // Add "Default" tab
                val defaultTab = mBinding!!.alarmCategoryTabs.newTab()
                    .setText(getString(R.string.label_default))
                    .setTag(Alarm.DEFAULT_CATEGORY_ID)

                configureTabBackground(defaultTab)

                val isDefaultSelected = mCurrentCategoryId == Alarm.DEFAULT_CATEGORY_ID

                mBinding!!.alarmCategoryTabs.addTab(defaultTab, isDefaultSelected)

                updateTabTypeface(defaultTab, isDefaultSelected)

                setCustomTabTooltip(defaultTab)

                // Add tabs created by the user
                for (entry in categories.entries) {
                    val id = entry.key
                    val name = entry.value

                    val tab = mBinding!!.alarmCategoryTabs.newTab().setText(name).setTag(id)
                    val isSelected = mCurrentCategoryId == id

                    configureTabBackground(tab)
                    mBinding!!.alarmCategoryTabs.addTab(tab, isSelected)
                    updateTabTypeface(tab, isSelected)
                    setCustomTabTooltip(tab)
                }

                mBinding!!.alarmCategoryTabs.addOnTabSelectedListener(mAlarmTabListener)

                mBinding!!.alarmCategoryTabs.post {
                    if (!isAdded || mBinding == null) {
                        return@post
                    }

                    val selectedPos = mBinding!!.alarmCategoryTabs.selectedTabPosition

                    if (selectedPos > 0) {
                        mBinding!!.alarmCategoryTabs.setScrollPosition(selectedPos, 0f, true)
                    }
                }
            }
        }
    }

    private fun configureTabContainer() {
        if (mDefaultTabIndicator == null) {
            mDefaultTabIndicator = mBinding!!.alarmCategoryTabs.tabSelectedIndicator
        }

        if (!mCardStyle.isBackgroundDisplayed && !mCardStyle.isBorderDisplayed) {
            mBinding!!.alarmCategoryTabsContainer.strokeWidth = 0
            mBinding!!.alarmCategoryTabsContainer.radius = 0f
            mBinding!!.alarmCategoryTabs.setSelectedTabIndicator(mDefaultTabIndicator)
        } else {
            mBinding!!.alarmCategoryTabsContainer.strokeWidth = dpToPx(1f, getDisplayMetrics()).toInt()
            mBinding!!.alarmCategoryTabsContainer.radius = dpToPx(200f, getDisplayMetrics())
            mBinding!!.alarmCategoryTabs.setSelectedTabIndicator(null)
        }
    }

    private fun configureTabBackground(tab: TabLayout.Tab) {
        if (mCardStyle.isBackgroundDisplayed) {
            if (mCardStyle.isBorderDisplayed) {
                tab.view.setBackgroundResource(R.drawable.bg_tab_fill_outline)
            } else {
                tab.view.setBackgroundResource(R.drawable.bg_tab_fill)
            }
        } else {
            if (mCardStyle.isBorderDisplayed) {
                tab.view.setBackgroundResource(R.drawable.bg_tab_outline)
            } else {
                tab.view.setBackgroundResource(R.drawable.bg_tab_transparent)
            }
        }
    }

    private fun updateTabTypeface(tab: TabLayout.Tab?, isSelected: Boolean) {
        if (tab == null) {
            return
        }

        val typeface = if (isSelected) getGeneralBoldTypeface() else getGeneralTypeface()

        for (i in 0 until tab.view.childCount) {
            val child = tab.view.getChildAt(i)
            if (child is TextView) {
                child.setTypeface(typeface)
                break
            }
        }
    }

    private fun setCustomTabTooltip(tab: TabLayout.Tab?) {
        if (tab == null) {
            return
        }

        var nativeText = tab.contentDescription
        if (TextUtils.isEmpty(nativeText)) {
            nativeText = tab.text
        }

        val tooltipText = if (nativeText != null) nativeText.toString() else ""

        TooltipCompat.setTooltipText(tab.view, null)

        tab.view.setOnLongClickListener { v ->
            if (tooltipText.isNotEmpty()) {
                CustomTooltip.showAbove(v, getGeneralTypeface(), getDisplayMetrics(), tooltipText, false)
            }

            true
        }
    }

    private fun showCreateAlarmCategoryDialog() {
        val dialog = CategoryDialogFragment.newInstance()
        CategoryDialogFragment.show(parentFragmentManager, dialog)
    }

    private fun navigateCategory(forward: Boolean) {
        if (mBinding == null) {
            return
        }

        val tabCount = mBinding!!.alarmCategoryTabs.tabCount
        if (tabCount <= 1) {
            return
        }

        val currentPos = mBinding!!.alarmCategoryTabs.selectedTabPosition
        var targetPos = if (forward) currentPos + 1 else currentPos - 1

        // Infinite loop
        if (targetPos >= tabCount) {
            targetPos = 0
        } else if (targetPos < 0) {
            targetPos = tabCount - 1
        }

        val targetTab = mBinding!!.alarmCategoryTabs.getTabAt(targetPos)
        if (targetTab != null) {
            targetTab.select()
        }
    }

    private fun selectAlarmTab(targetCategoryId: Long) {
        selectAlarmTab(targetCategoryId, true)
    }

    /**
     * Visually forces the selection of a specific tab (useful when cancelling the click on the "+" icon)
     */
    private fun selectAlarmTab(targetCategoryId: Long, animate: Boolean) {
        if (!animate) {
            mCurrentCategoryId = targetCategoryId
            mShouldAnimateCategoryChange = false
            mBinding!!.alarmRecyclerView.animate().cancel()
            mBinding!!.alarmRecyclerView.alpha = 1f
        }

        for (i in 0 until mBinding!!.alarmCategoryTabs.tabCount) {
            val tab = mBinding!!.alarmCategoryTabs.getTabAt(i)

            if (tab != null) {
                val tag = tab.tag
                if (tag is Long && tag == targetCategoryId) {
                    if (!tab.isSelected) {
                        tab.select()
                    } else {
                        updateTabTypeface(tab, true)
                    }

                    if (!animate) {
                        val selectedPos = i
                        mBinding!!.alarmCategoryTabs.post {
                            if (mBinding != null && isAdded) {
                                mBinding!!.alarmCategoryTabs.setScrollPosition(selectedPos, 0f, true)
                            }
                        }
                    }
                    break
                }
            }
        }

        if (!animate) {
            mCursorLoader = LoaderManager.getInstance(this).restartLoader(0, null, this)
        }
    }

    private fun isCategoryMissing(categoryId: Long, alarmCategoryIds: LongArray?): Boolean {
        if (alarmCategoryIds == null) {
            return true
        }

        for (id in alarmCategoryIds) {
            if (id == categoryId) return false
        }

        return true
    }

    /**
     * Restores the positive button click listener for the Material time picker.
     *
     * <p>This ensures that the time selection callback is not lost and remains
     * functional after a configuration change, such as a screen rotation.</p>
     */
    private fun restoreMaterialTimePickerListener() {
        val fragmentManager = parentFragmentManager

        val fragment = fragmentManager.findFragmentByTag(AlarmTimeClickHandler.TAG)

        if (fragment is MaterialTimePicker) {
            fragment.clearOnPositiveButtonClickListeners()

            fragment.addOnPositiveButtonClickListener {
                val result = Bundle()
                result.putInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_HOURS, fragment.hour)
                result.putInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_MINUTES, fragment.minute)

                fragmentManager.setFragmentResult(MaterialTimePickerDialogFragment.REQUEST_KEY, result)
            }
        }
    }

    /**
     * Updates the adapters items, deferring the update until the current animation is finished or
     * if no animation is running then the listener will be automatically be invoked immediately.
     *
     * @param items       the new list of [AlarmItemHolder] to use
     * @param updateToken a monotonically increasing value used to preserve ordering of deferred
     *                    updates
     */
    private fun setAdapterItems(items: List<AlarmItemHolder>, updateToken: Long) {
        if (mBinding == null || !isAdded || mIsReordering) {
            return
        }

        if (updateToken < mCurrentUpdateToken) {
            LogUtils.v("Ignoring adapter update: %d < %d", updateToken, mCurrentUpdateToken)
            return
        }

        val animator = mBinding!!.alarmRecyclerView.itemAnimator
        if (animator != null && animator.isRunning) {
            // RecyclerView is currently animating -> defer update.
            animator.isRunning { setAdapterItems(items, updateToken) }
        } else if (mBinding!!.alarmRecyclerView.isComputingLayout) {
            // RecyclerView is currently computing a layout -> defer update.
            mBinding!!.alarmRecyclerView.post {
                if (mBinding != null && isAdded) {
                    setAdapterItems(items, updateToken)
                }
            }
        } else {
            mCurrentUpdateToken = updateToken

            fetchGlobalStateAndUpdateUI(items, updateToken)
        }
    }

    /**
     * The central synchronization hub for the Alarm UI.
     * Asynchronously fetches the global state from the database (active alarms, category badge counts,
     * and the next firing time) with built-in protections against database race conditions.
     * It then strictly sequences the updates on the main thread: refreshing the adapter, updating
     * the remaining time text, applying badges, and finally triggering global UI animations.
     *
     * @param items The completely loaded and sorted list of alarms provided by the CursorLoader.
     */
    private fun fetchGlobalStateAndUpdateUI(items: List<AlarmItemHolder>, updateToken: Long) {
        val wasSortedByCategory = !mIsSearchMode && mAreSortedByCategory
        val expectedCategoryId = mCurrentCategoryId

        val appContext = requireContext().applicationContext
        val localizedContext = Utils.getLocalizedContext(appContext, SettingsDAO.getLanguageCode(getPrefs()))

        AppExecutors.getDiskIO().execute {
            val enabledAlarms = Alarm.getEnabledAlarms(appContext)
            val hasActive = enabledAlarms.isNotEmpty()
            val activeAlarmsCount = getActiveAlarmsCount(enabledAlarms)

            val nextInstance = AlarmInstance.getNextFiringAlarm(appContext)
            var nextTimeInMillis: Long = -1
            var nextAlarmFormattedTime: String? = null

            if (nextInstance != null) {
                // Normal behavior: the instance exists
                nextTimeInMillis = nextInstance.getAlarmTime().timeInMillis
                val alarmCalendar = Calendar.getInstance(nextInstance.getTimeZone())
                alarmCalendar.timeInMillis = nextTimeInMillis
                nextAlarmFormattedTime = AlarmUtils.getFormattedTime(localizedContext, alarmCalendar)
            } else if (hasActive) {
                // Case where the instance is null, for example, after closing the BottomSheet because this recreates the instance
                // and consequently updates the database: we calculate the time of the next alarm on the fly from our list in memory.
                val now = Calendar.getInstance()
                for (holder in items) {
                    if (holder.item.enabled) {
                        val calendar = holder.item.getSortableNextAlarmTime(appContext, holder.getAlarmInstance(), now)

                        if (calendar != null) {
                            if (nextTimeInMillis == -1L || calendar.timeInMillis < nextTimeInMillis) {
                                nextTimeInMillis = calendar.timeInMillis
                                val alarmCalendar = Calendar.getInstance(holder.item.getTimeZone())

                                alarmCalendar.timeInMillis = nextTimeInMillis

                                nextAlarmFormattedTime = AlarmUtils.getFormattedTime(localizedContext, alarmCalendar)
                            }
                        }
                    }
                }
            }

            val finalNextTime = nextTimeInMillis
            val finalNextAlarmFormattedTime = nextAlarmFormattedTime

            AppExecutors.getMainThread().post {
                if (mBinding == null || !isAdded || updateToken != mCurrentUpdateToken) {
                    return@post
                }

                if (wasSortedByCategory && expectedCategoryId != mCurrentCategoryId) {
                    return@post
                }

                mGlobalHasActiveAlarms = hasActive
                mNextAlarmTimeInMillis = finalNextTime

                val shouldAnimate = mShouldAnimateCategoryChange
                val animationsEnabled = !ThemeUtils.areSystemAnimationsDisabled(requireContext())
                val wasEmpty = mEmptyViewController!!.isEmpty()

                if (wasEmpty) {
                    mBinding!!.alarmRecyclerView.animate().cancel()
                    mBinding!!.alarmRecyclerView.alpha = 1f
                }

                val savedAnimator = if (shouldAnimate && animationsEnabled)
                    mBinding!!.alarmRecyclerView.itemAnimator
                else
                    null

                if (savedAnimator != null) {
                    mBinding!!.alarmRecyclerView.itemAnimator = null
                }

                mItemAdapter!!.setItems(items)

                if (mIsSearchMode && !TextUtils.isEmpty(mCurrentSearchQuery)) {
                    mItemAdapter!!.filter(mCurrentSearchQuery)
                }

                if (shouldAnimate) {
                    mShouldAnimateCategoryChange = false

                    if (mScrollToAlarmId == Alarm.INVALID_ID) {
                        mBinding!!.alarmRecyclerView.scrollToPosition(0)
                    }

                    val isNowEmpty = mItemAdapter!!.itemCount == 0

                    if (animationsEnabled && !wasEmpty && !isNowEmpty) {
                        mBinding!!.alarmRecyclerView.post {
                            if (mBinding == null || !isAdded) {
                                return@post
                            }

                            if (savedAnimator != null) {
                                mBinding!!.alarmRecyclerView.itemAnimator = savedAnimator
                            }
                            mBinding!!.alarmRecyclerView.animate().cancel()
                            mBinding!!.alarmRecyclerView.animate()
                                .alpha(1f)
                                .setDuration(300)
                                .setInterpolator(FastOutSlowInInterpolator())
                                .start()
                        }
                    } else {
                        if (savedAnimator != null) {
                            mBinding!!.alarmRecyclerView.itemAnimator = savedAnimator
                        }

                        if (!isNowEmpty) {
                            mBinding!!.alarmRecyclerView.alpha = 1f
                        }
                    }
                }

                mBinding!!.timeRemainingUntilNextAlarmText.removeCallbacks(mNextAlarmUpdater)

                if (mNextAlarmTimeInMillis > 0 && mIsTimeRemainingUntilNextAlarmDisplayed) {
                    mBinding!!.nextAlarmTimeText.text = finalNextAlarmFormattedTime
                    mNextAlarmUpdater.run()
                }

                updateCategoryBadges(activeAlarmsCount)

                // Scroll to the selected alarm.
                if (mScrollToAlarmId != Alarm.INVALID_ID) {
                    scrollToAlarm(mScrollToAlarmId)
                    setSmoothScrollStableId(Alarm.INVALID_ID)
                }

                // Check if a newly created alarm is waiting to be edited.
                if (mPendingAlarmToEdit != null) {
                    val alarmToOpen = mPendingAlarmToEdit
                    mPendingAlarmToEdit = null
                    openBottomSheetWhenIdle(alarmToOpen!!)
                }
            }
        }
    }

    private fun updateCategoryBadges(activeAlarmsCount: Map<Long, Int>?) {
        val tabPadding = dpToPx(16f, getDisplayMetrics()).toInt()

        if (!mIsEnabledAlarmBadgeDisplayed) {
            if (mBinding != null) {
                for (i in 0 until mBinding!!.alarmCategoryTabs.tabCount) {
                    val tab = mBinding!!.alarmCategoryTabs.getTabAt(i)
                    if (tab != null) {
                        tab.removeBadge()
                        tab.view.setPaddingRelative(tabPadding, 0, tabPadding, 0)
                    }
                }
            }

            return
        }

        for (i in 0 until mBinding!!.alarmCategoryTabs.tabCount) {
            val tab = mBinding!!.alarmCategoryTabs.getTabAt(i)
            val paddingEnd = dpToPx(30f, getDisplayMetrics()).toInt()

            if (tab != null && tab.tag is Long) {
                val categoryId = tab.tag as Long

                if (activeAlarmsCount != null) {
                    val count = activeAlarmsCount[categoryId]

                    if (count != null && count > 0) {
                        tab.view.setPaddingRelative(tabPadding, 0, paddingEnd, 0)

                        val badge = tab.orCreateBadge
                        badge.number = count

                        val horizontalOffset = dpToPx(4f, getDisplayMetrics()).toInt()
                        badge.horizontalOffset = -horizontalOffset
                    } else {
                        tab.removeBadge()
                        tab.view.setPaddingRelative(tabPadding, 0, tabPadding, 0)
                    }
                }
            }
        }
    }

    /**
     * @param alarmId identifies the alarm to be displayed
     */
    private fun scrollToAlarm(alarmId: Long) {
        val alarmCount = mItemAdapter!!.itemCount
        var alarmPosition = RecyclerView.NO_POSITION
        for (i in 0 until alarmCount) {
            val id = mItemAdapter!!.getItemId(i)
            if (id == alarmId) {
                alarmPosition = i
                break
            }
        }

        if (alarmPosition != RecyclerView.NO_POSITION) {
            val finalPosition = alarmPosition
            mBinding!!.alarmRecyclerView.post {
                if (mBinding != null && isAdded) {
                    mBinding!!.alarmRecyclerView.smoothScrollToPosition(finalPosition)
                }
            }
        } else {
            // Trying to display a deleted alarm should only happen from a missed notification for
            // an alarm that has been marked deleted after use.
            val appContext = requireContext().applicationContext
            val cr = appContext.contentResolver

            AppExecutors.getDiskIO().execute {
                val alarm = Alarm.getAlarm(cr, alarmId)

                if (alarm == null) {
                    AppExecutors.getMainThread().post {
                        if (mBinding != null && isAdded) {
                            SnackbarManager.show(Snackbar.make(
                                mBinding!!.alarmRootView, R.string.missed_alarm_has_been_deleted, Snackbar.LENGTH_LONG), getGeneralTypeface()
                            )
                        }
                    }
                }
            }
        }
    }

    private fun hideSideButtonsWithFabAnimation() {
        if (mSideButtonsVisible) {
            mSideButtonsVisible = false
            updateFab(FabContainer.FAB_AND_BUTTONS_SHRINK_AND_EXPAND)
        }
    }

    fun hideSideButtonsOnlyAnimated() {
        if (mSideButtonsVisible) {
            mSideButtonsVisible = false
            updateFab(FabContainer.BUTTONS_SHRINK_AND_EXPAND)
        }
    }

    fun resetFabAndButtonsState() {
        if (mSideButtonsVisible) {
            mSideButtonsVisible = false
            updateFab(FabContainer.FAB_AND_BUTTONS_IMMEDIATE)
        }
    }

    private fun startCreatingAlarm() {
        // Clear the currently selected alarm.
        mAlarmTimeClickHandler!!.setSelectedAlarm(null)

        val calendar = Calendar.getInstance()
        val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
        val currentMinute = calendar.get(Calendar.MINUTE)

        if (SettingsDAO.getMaterialTimePickerStyle(getPrefs()) == SPINNER_TIME_PICKER_STYLE) {
            mAlarmTimeClickHandler!!.showSpinnerTimePickerDialog(currentHour, currentMinute)
        } else {
            mAlarmTimeClickHandler!!.showMaterialTimePicker(currentHour, currentMinute)
        }
    }

    private fun startCreatingAlarmWithDelay() {
        // Clear the currently selected alarm.
        mAlarmTimeClickHandler!!.setSelectedAlarm(null)
        mAlarmTimeClickHandler!!.showAlarmDelayPickerDialog()
    }

    private fun buildNewAlarm(hour: Int, minute: Int): Alarm {
        val alarm = Alarm()
        val audioManager = requireContext().applicationContext.getSystemService(AudioManager::class.java)

        alarm.hour = hour
        alarm.minutes = minute
        alarm.syncByLabel = false
        alarm.enabled = true
        alarm.vibrate = SettingsDAO.areAlarmVibrationsEnabledByDefault(getPrefs())
        alarm.vibrationPattern = SettingsDAO.getVibrationPattern(getPrefs())
        alarm.flash = SettingsDAO.shouldTurnOnBackFlashForTriggeredAlarm(getPrefs())
        alarm.deleteAfterUse = SettingsDAO.isOccasionalAlarmDeletedByDefault(getPrefs())
        alarm.autoSilenceDuration = SettingsDAO.getAlarmTimeout(getPrefs())
        alarm.snoozeDuration = SettingsDAO.getSnoozeLength(getPrefs())
        alarm.missedAlarmRepeatLimit = SettingsDAO.getMissedAlarmRepeatLimit(getPrefs())
        alarm.crescendoDuration = SettingsDAO.getAlarmVolumeCrescendoDuration(getPrefs())
        alarm.alarmVolume = audioManager?.getStreamVolume(STREAM_ALARM) ?: alarm.alarmVolume
        alarm.backgroundImage = DEFAULT_ALARM_BACKGROUND_IMAGE
        alarm.blurIntensity = SettingsDAO.getAlarmBlurIntensity(getPrefs())
        alarm.mathHardnessLevel = SettingsDAO.getAlarmMathHardnessLevel(getPrefs())
        alarm.lock = false
        alarm.timeZone = ""
        alarm.categoryIds = longArrayOf(mCurrentCategoryId)
        alarm.taskName = ""
        alarm.taskUrl = ""
        alarm.disableDND = SettingsDAO.shouldDisableDNDForTriggeredAlarm(getPrefs())

        return alarm
    }

    /**
     * Safely initiates the process to open the BottomSheet for a newly created alarm.
     *
     * <p>It handles potential race conditions between the database Loader and the async callback.</p>
     */
    fun setPendingAlarmToEdit(newAlarm: Alarm) {
        if (isCategoryMissing(mCurrentCategoryId, newAlarm.categoryIds)) {
            selectAlarmTab(newAlarm.categoryIds!![0])
        }

        // Check if the database Loader has already updated the adapter before this callback.
        var alreadyInList = false
        for (i in 0 until mItemAdapter!!.itemCount) {
            if (mItemAdapter!!.getItemId(i) == newAlarm.id) {
                alreadyInList = true
                break
            }
        }

        if (alreadyInList) {
            // The Loader was faster than the callback; the list is already up-to-date.
            // We can trigger the scroll and wait for the animation to open the BottomSheet.
            scrollToAlarm(newAlarm.id)
            setSmoothScrollStableId(Alarm.INVALID_ID)

            mBinding!!.alarmRecyclerView.post {
                if (mBinding != null && isAdded) {
                    openBottomSheetWhenIdle(newAlarm)
                }
            }
        } else {
            // The callback was faster than the Loader; 'setAdapterItems' will handle it once the Loader finishes.
            mPendingAlarmToEdit = newAlarm
            setSmoothScrollStableId(newAlarm.id)
        }
    }

    /**
     * Waits for the RecyclerView's smooth scrolling to finish before proceeding.
     */
    private fun openBottomSheetWhenIdle(alarm: Alarm) {
        // Check if the list scrolls to the new alarm.
        if (mBinding!!.alarmRecyclerView.scrollState != RecyclerView.SCROLL_STATE_IDLE) {
            mBinding!!.alarmRecyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                        recyclerView.removeOnScrollListener(this)
                        checkAnimatorAndOpen(alarm)
                    }
                }
            })
        } else {
            // No scrolling in progress, proceed directly.
            checkAnimatorAndOpen(alarm)
        }
    }

    /**
     * Waits for both global UI transitions (EmptyView) and RecyclerView item animations to finish.
     */
    private fun checkAnimatorAndOpen(alarm: Alarm) {
        // Check if a global layout transition (like Fade IN/OUT of the empty view) is running.
        if (mIsUiTransitioning) {
            // Check again on the next rendering frame.
            mBinding!!.alarmRecyclerView.postOnAnimation { checkAnimatorAndOpen(alarm) }
            return
        }

        // Check if a RecyclerView-specific item animation (insertion/expansion) is running.
        val animator = mBinding!!.alarmRecyclerView.itemAnimator
        if (animator != null && animator.isRunning) {
            animator.isRunning { displayBottomSheet(alarm) }
        } else {
            // The list is perfectly static and fully rendered.
            displayBottomSheet(alarm)
        }
    }

    /**
     * Final trigger to safely display the BottomSheet.
     */
    private fun displayBottomSheet(alarm: Alarm) {
        if (isAdded) {
            mAlarmTimeClickHandler!!.displayBottomSheetDialog(alarm, true)
        }
    }

    fun removeItem(itemHolder: AlarmItemHolder) {
        mItemAdapter!!.removeItem(itemHolder)
    }

    private fun saveManualSortOrder() {
        val currentItems = mItemAdapter!!.getItems()

        val context = context ?: return

        val appContext = context.applicationContext
        val cr = appContext.contentResolver

        AppExecutors.getDiskIO().execute {
            for (i in currentItems.indices) {
                val alarm = currentItems[i].item

                if (alarm.manualSortOrder != i) {
                    alarm.manualSortOrder = i

                    alarm.updateAlarm(cr)
                }
            }

            AppExecutors.getMainThread().post {
                mIsReordering = false

                if (mCursorLoader != null) {
                    mCursorLoader!!.forceLoad()
                }
            }
        }
    }

    private fun refreshSettings() {
        mCardStyle = UiConfig.CardStyle(
            SettingsDAO.isCardBackgroundDisplayed(getPrefs()),
            SettingsDAO.isCardBorderDisplayed(getPrefs()),
            SettingsDAO.getDarkMode(getPrefs()) == AMOLED_DARK_MODE
        )

        val newFontPath = SettingsDAO.getAlarmFont(getPrefs())

        if (!Objects.equals(mAlarmFontPath, newFontPath)) {
            mAlarmFontPath = newFontPath
            mAlarmTypeface = null
        }

        mWeekdayOrder = SettingsDAO.getWeekdayOrder(getPrefs())
        mSortingPref = SettingsDAO.getAlarmSorting(getPrefs())
        mAreEnabledAlarmsFirst = SettingsDAO.areEnabledAlarmsDisplayedFirst(getPrefs())
        mAreLockedAlarmsFirst = SettingsDAO.areLockedAlarmsDisplayedFirst(getPrefs())
        mAreSortedByCategory = SettingsDAO.areAlarmsSortedByCategory(getPrefs())
        mShouldSwitchToNewCategory = SettingsDAO.shouldSwitchToNewCategory(getPrefs())
        mIsEnabledAlarmBadgeDisplayed = SettingsDAO.isEnabledAlarmBadgeDisplayed(getPrefs())
        mDeleteAlarmsWithCategory = SettingsDAO.areAlarmsDeletedWithCategory(getPrefs())
        mAreCategoryNavigationButtonsDisplayed = SettingsDAO.areCategoryNavigationButtonsDisplayed(getPrefs())
        mIsTimeRemainingUntilNextAlarmDisplayed = SettingsDAO.isTimeRemainingUntilNextAlarmDisplayed(getPrefs())
        mIs24HourFormat = getDataModel().is24HourFormat()
        mIsFabLongPressEnabled = SettingsDAO.isAlarmFabLongPressEnabled(getPrefs())
        mIsLowAlarmVolumeWarningEnabled = SettingsDAO.isLowAlarmVolumeWarningDisplayed(getPrefs())
    }

    private fun applySettingsChanges() {
        val wasSortedByCategory = mAreSortedByCategory
        val wasFabLongPressEnabled = mIsFabLongPressEnabled
        val wereCategoryNavigationButtonsDisplayed = mAreCategoryNavigationButtonsDisplayed

        refreshSettings()

        if (mItemAdapter != null) {
            mItemAdapter!!.updateConfiguration(getFontsConfig(), mIs24HourFormat, mWeekdayOrder!!)
        }

        if (wasSortedByCategory != mAreSortedByCategory) {
            setupAlarmCategoryTabs()

            mCursorLoader = LoaderManager.getInstance(this).restartLoader(0, null, this)
        } else {
            if (mItemAdapter != null) {
                fetchGlobalStateAndUpdateUI(ArrayList(mItemAdapter!!.getAllItems()), mCurrentUpdateToken)
            }
        }

        if (wasFabLongPressEnabled != mIsFabLongPressEnabled ||
            wasSortedByCategory != mAreSortedByCategory ||
            wereCategoryNavigationButtonsDisplayed != mAreCategoryNavigationButtonsDisplayed
        ) {
            updateFab(FabContainer.FAB_AND_BUTTONS_IMMEDIATE)
        }

        mAreSettingsChanged = false
    }

    private fun getActiveAlarmsCount(enabledAlarms: List<Alarm>): Map<Long, Int>? {
        val activeAlarmsCount: MutableMap<Long, Int>?
        if (mIsEnabledAlarmBadgeDisplayed) {
            activeAlarmsCount = HashMap()

            for (alarm in enabledAlarms) {
                if (alarm.categoryIds != null) {
                    for (categoryId in alarm.categoryIds!!) {
                        val count = activeAlarmsCount[categoryId]
                        activeAlarmsCount[categoryId] = if (count == null) 1 else count + 1
                    }
                }
            }
        } else {
            activeAlarmsCount = null
        }

        return activeAlarmsCount
    }

    /**
     * Lazy loading for the alarm font.
     *
     * @return the bold alarm font.
     */
    private fun getAlarmBoldTypeface(): Typeface {
        if (mAlarmTypeface == null) {
            mAlarmTypeface = ThemeUtils.boldTypeface(mAlarmFontPath)
        }

        return mAlarmTypeface!!
    }

    /**
     * A custom [RecyclerView.ItemDecoration] that applies consistent and even spacing
     * between items in a grid layout for tablets.
     *
     * <p>It dynamically calculates the item offsets to ensure that both the internal
     * spacing between columns/rows and the outer edges of the grid are perfectly aligned.
     * This decoration only affects the layout if the [RecyclerView] uses a
     * [GridLayoutManager].</p>
     */
    private class GridSpacingItemDecoration(displayMetrics: DisplayMetrics, isRtl: Boolean) :
        RecyclerView.ItemDecoration() {

        private val margin: Int = dpToPx(10f, displayMetrics).toInt()
        private val bottomMargin: Int = dpToPx(2f, displayMetrics).toInt()
        private val mIsRTL: Boolean = isRtl

        override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView,
                                    state: RecyclerView.State) {

            var position = parent.getChildAdapterPosition(view)

            if (position == RecyclerView.NO_POSITION) {
                position = parent.getChildLayoutPosition(view)
            }

            if (position < 0) {
                return
            }

            val layoutManager: RecyclerView.LayoutManager? = parent.layoutManager
            if (layoutManager is GridLayoutManager) {
                val spanCount = layoutManager.spanCount
                val column = position % spanCount

                // Formula for having, for example, 10dp on the outside and 5dp on the inside
                val standardLeft = margin - column * margin / spanCount
                val standardRight = (column + 1) * margin / spanCount

                outRect.left = if (mIsRTL) standardRight else standardLeft
                outRect.right = if (mIsRTL) standardLeft else standardRight
                outRect.bottom = margin
            } else {
                outRect.left = margin
                outRect.right = margin
                outRect.bottom = bottomMargin
            }
        }
    }

    /**
     * This runnable executes at midnight and refreshes the display of all alarms. Collapsed alarms
     * that do no repeat will have their "Tomorrow" strings updated to say "Today".
     */
    private inner class MidnightRunnable : Runnable {
        override fun run() {
            val itemCount = mItemAdapter!!.itemCount
            if (itemCount > 0) {
                mItemAdapter!!.notifyItemRangeChanged(0, itemCount)
            }
        }
    }

    companion object {
        // This extra is used when receiving an intent to create an alarm, but no alarm details
        // have been passed in, so the alarm page should start the process of creating a new alarm.
        const val ALARM_CREATE_NEW_INTENT_EXTRA = "deskclock.create.new"

        // This extra is used when receiving an intent to scroll to specific alarm. If alarm
        // can not be found, and toast message will pop up that the alarm has be deleted.
        const val SCROLL_TO_ALARM_INTENT_EXTRA = "deskclock.scroll.to.alarm"

        private const val KEY_SELECTED_ALARM = "key_selected_alarm"
        private const val KEY_SIDE_BUTTONS_VISIBLE = "side_buttons_visible"
        private const val SAVE_STATE_CATEGORY_ID = "save_state_category_id"
        private const val KEY_IS_SEARCH_MODE = "is_search_mode"
        private const val KEY_IS_SEARCH_FOCUSED = "is_search_focused"
        private const val KEY_SEARCH_QUERY = "search_query"
    }
}
