/*
 * Copyright (C) 2014 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.timer

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.View.ALPHA
import android.view.View.GONE
import android.view.View.INVISIBLE
import android.view.View.TRANSLATION_Y
import android.view.View.VISIBLE
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ImageView

import androidx.activity.OnBackPressedCallback
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.os.BundleCompat
import androidx.core.util.Consumer
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import androidx.transition.TransitionManager

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.base.DeskClockFragment
import com.anshlabs.clock.base.RunnableFragment
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.data.TimerListener
import com.anshlabs.clock.databinding.TimerFragmentBinding
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.uicomponents.CustomTooltip
import com.anshlabs.clock.uicomponents.FabContainer
import com.anshlabs.clock.uicomponents.FabContainer.Companion.BUTTONS_DISABLE
import com.anshlabs.clock.uicomponents.FabContainer.Companion.FAB_AND_BUTTONS_EXPAND
import com.anshlabs.clock.uicomponents.FabContainer.Companion.FAB_AND_BUTTONS_IMMEDIATE
import com.anshlabs.clock.uicomponents.FabContainer.Companion.FAB_AND_BUTTONS_SHRINK
import com.anshlabs.clock.uicomponents.FabContainer.Companion.FAB_SHRINK_AND_EXPAND
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_SORT_TIMER_MANUALLY
import com.anshlabs.clock.settings.PreferencesDefaultValues.TIMER_CREATION_VIEW_SPINNER_STYLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_COMPACT_TIMERS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_TIMER_DELETE_BUTTON
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_TIMER_END_TIME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_TIMER_STATE_INDICATOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_EXPIRED_TIMER_INDICATOR_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_INVERT_TIMER_BUTTON_POSITIONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_MISSED_TIMER_INDICATOR_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_PAUSED_TIMER_INDICATOR_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_RUNNING_TIMER_INDICATOR_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SINGLE_TIMER_MODE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SORT_TIMER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_DURATION_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_ORDER
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.uidata.UiDataModel.Tab.TIMERS
import com.anshlabs.clock.utils.AnimatorUtils
import com.anshlabs.clock.utils.ClockUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

import java.io.Serializable
import java.util.Objects

/**
 * Displays a vertical list of timers in all states.
 */
class TimerFragment : DeskClockFragment(TIMERS), RunnableFragment {

    private var mAreSettingsChanged = false
    private val mPrefListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key != null) {
            when (key) {
                KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING, KEY_TIMER_DURATION_FONT, KEY_DISPLAY_COMPACT_TIMERS,
                KEY_DISPLAY_TIMER_DELETE_BUTTON, KEY_DISPLAY_TIMER_END_TIME, KEY_INVERT_TIMER_BUTTON_POSITIONS,
                KEY_SINGLE_TIMER_MODE, KEY_SORT_TIMER, KEY_DISPLAY_TIMER_STATE_INDICATOR,
                KEY_RUNNING_TIMER_INDICATOR_COLOR, KEY_PAUSED_TIMER_INDICATOR_COLOR,
                KEY_EXPIRED_TIMER_INDICATOR_COLOR, KEY_MISSED_TIMER_INDICATOR_COLOR -> {

                    mAreSettingsChanged = true

                    if (isResumed) {
                        applySettingsChanges()
                    }
                }
            }
        }
    }

    private var mBinding: TimerFragmentBinding? = null

    private val mSettings = TimerSettings()
    private var mTimerFontPath: String? = null
    private var mTimerTimeTypeface: Typeface? = null
    private var mIsManualSorting = false
    private var mTimerSetupState: Serializable? = null
    private var mAdapter: TimerAdapter? = null
    private var mCurrentView: ViewGroup? = null
    private var mTouchHelperCallback: TimerItemTouchHelper? = null
    private var mItemTouchHelper: ItemTouchHelper? = null

    /**
     * Updates the FABs in response to timers being added or removed.
     */
    private val mTimerWatcher: TimerListener = TimerWatcher()

    /**
     * `true` while this fragment is creating a new timer; `false` otherwise.
     */
    private var mCreatingTimer = false

    /**
     * `true` when the value is greater than zero; `false` otherwise.
     * Useful for updating the FAB only once, rather than every time the spinner value changes.
     */
    private var isTimerValueValid = false

    private val mVolumeHandler = Handler(Looper.getMainLooper())
    private val mVolumeRunnable = Runnable { updateWarningBannerVisibility() }
    private val mVolumeReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (RingtoneUtils.VOLUME_CHANGED_ACTION == intent.action) {
                mVolumeHandler.removeCallbacks(mVolumeRunnable)
                mVolumeHandler.postDelayed(mVolumeRunnable, 200L)
            }
        }
    }

    /**
     * The public no-arg constructor required by all fragments.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        refreshSettings()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        super.onCreateView(inflater, container, savedInstanceState)

        mBinding = TimerFragmentBinding.inflate(inflater, container, false)

        mBinding!!.timerVolumeBanner.volumeWarningButton.setOnClickListener { v ->
            Utils.performHapticFeedback(v, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            RingtoneUtils.fixAlarmStreamLow(requireContext())
        }

        mBinding!!.timerRecyclerView.layoutManager = getLayoutManager(requireContext())
        mBinding!!.timerRecyclerView.addItemDecoration(GridSpacingItemDecoration(getDisplayMetrics(), isRtl()))

        ThemeUtils.applyFabPaddingToRecyclerView(requireContext(), mBinding!!.timerRecyclerView, getFabClearancePx())

        val animator = mBinding!!.timerRecyclerView.itemAnimator
        if (animator is SimpleItemAnimator) {
            // Disable flash/blinking during updates (notifyItemChanged)
            animator.supportsChangeAnimations = false
        }

        mBinding!!.timerSetupView.setFabContainer(this)
        mBinding!!.timerSpinnerSetupView.setOnChangeListener {
            if (hasValidInput() != isTimerValueValid) {
                isTimerValueValid = hasValidInput()
                updateFab(FAB_SHRINK_AND_EXPAND)
            }
        }

        if (savedInstanceState != null) {
            // If timer setup state is present, retrieve it to be later honored.
            mTimerSetupState = BundleCompat.getSerializable(savedInstanceState, KEY_TIMER_SETUP_STATE, IntArray::class.java)
        }

        requireActivity().onBackPressedDispatcher.addCallback(
            getViewLifecycleOwner(), object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (isTabSelected() && mCurrentView != mBinding!!.timerContentView && hasTimers()) {
                        animateToView(mBinding!!.timerContentView, false)
                    } else {
                        isEnabled = false
                        requireActivity().onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            })

        var createTimer = false
        var showTimerId = -1
        val intent = requireActivity().getIntent()
        if (intent != null) {
            createTimer = intent.getBooleanExtra(EXTRA_TIMER_SETUP, false)
            showTimerId = intent.getIntExtra(TimerService.EXTRA_TIMER_ID, -1)
        }

        if (showTimerId != -1) {
            mCurrentView = mBinding!!.timerContentView
        } else if (!hasTimers() || createTimer || mTimerSetupState != null) {
            mCurrentView = getTimerCreationView()

            if (mTimerSetupState != null) {
                mBinding!!.timerSetupView.setState(mTimerSetupState)
            }
        } else {
            mCurrentView = mBinding!!.timerContentView
        }

        if (mCurrentView == mBinding!!.timerContentView) {
            mBinding!!.timerContentView.visibility = View.VISIBLE
            mBinding!!.timerSetupView.visibility = View.GONE
            mBinding!!.timerSpinnerSetupView.visibility = View.GONE
        } else {
            mBinding!!.timerContentView.visibility = View.GONE
            mCurrentView!!.visibility = View.VISIBLE
        }

        return mBinding!!.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        mBinding!!.timerSetupView.updateTimerSetupTimeFont(getTimerBoldTypeface())

        mBinding!!.timerVolumeBanner.volumeWarningText.setTypeface(getGeneralBoldTypeface())
        mBinding!!.timerVolumeBanner.volumeWarningButton.setTypeface(getGeneralBoldTypeface())

        mAdapter = TimerAdapter(requireContext(), getDataModel(), TimerClickHandler(this, getDataModel()),
            getFontsConfig(), getScreenConfig(), getCardStyleConfig(), getHapticsConfig(), getLocale(), mSettings,
            Consumer { newOrder ->

                val editor = getPrefs().edit()
                if (newOrder == null) {
                    editor.remove(KEY_TIMER_ORDER)
                } else {
                    editor.putString(KEY_TIMER_ORDER, newOrder)
                }
                editor.apply()

                mSettings.savedTimerOrder = newOrder
            })

        mBinding!!.timerRecyclerView.setAdapter(mAdapter)
        mAdapter!!.loadTimersAsync()
        getDataModel().addTimerListener(mAdapter!!)

        getDataModel().addTimerListener(mTimerWatcher)

        mTouchHelperCallback = TimerItemTouchHelper(mAdapter!!, mBinding!!.timerRecyclerView, getScreenConfig(), mIsManualSorting)
        mItemTouchHelper = ItemTouchHelper(mTouchHelperCallback!!)
        handleItemTouchHelper()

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

        if (mAreSettingsChanged || mSettings.is24HourFormat != isSystem24Hour) {
            applySettingsChanges()
        }

        // Examine the intent of the parent activity to determine which view to display.
        val intent = requireActivity().getIntent()
        if (intent != null) {
            // These extras are single-use; remove them after honoring them.
            val createTimer = intent.getBooleanExtra(EXTRA_TIMER_SETUP, false)
            val showTimerId = intent.getIntExtra(TimerService.EXTRA_TIMER_ID, -1)

            intent.removeExtra(EXTRA_TIMER_SETUP)
            intent.removeExtra(TimerService.EXTRA_TIMER_ID)

            if (showTimerId != -1) {
                mCurrentView = mBinding!!.timerContentView
            } else if (createTimer) {
                mCurrentView = getTimerCreationView()
            }
        }

        if (getView() != null) {
            getView()!!.post {
                if (!isAdded || mBinding == null) {
                    return@post
                }

                // Choose the view to display in this fragment.
                if (mCurrentView == mBinding!!.timerContentView) {
                    showTimersView(FAB_AND_BUTTONS_IMMEDIATE)
                } else {
                    showCreateTimerView(FAB_AND_BUTTONS_IMMEDIATE)

                    if (mTimerSetupState != null) {
                        mBinding!!.timerSetupView.setState(mTimerSetupState)
                        mTimerSetupState = null
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()

        stopUpdatingTime()
    }

    override fun onStop() {
        super.onStop()

        requireContext().unregisterReceiver(mVolumeReceiver)
    }

    override fun onDestroyView() {
        getDataModel().removeTimerListener(mAdapter!!)
        getDataModel().removeTimerListener(mTimerWatcher)

        getPrefs().unregisterOnSharedPreferenceChangeListener(mPrefListener)

        mVolumeHandler.removeCallbacks(mVolumeRunnable)

        mBinding!!.timerSpinnerSetupView.setOnChangeListener(null)

        mBinding!!.timerRecyclerView.setAdapter(null)

        mAreSettingsChanged = false

        mBinding = null

        super.onDestroyView()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        // If the timer creation view is visible, store the input for later restoration.
        if (mBinding != null && mCurrentView != mBinding!!.timerContentView) {
            mTimerSetupState = mBinding!!.timerSetupView.getState()
            outState.putSerializable(KEY_TIMER_SETUP_STATE, mTimerSetupState)
        }
    }

    override fun startRunnable() {
        startUpdatingTime()
    }

    override fun stopRunnable() {
        stopUpdatingTime()
    }

    override fun onUpdateFab(fab: ImageView) {
        updateFab(fab)

        fab.setOnLongClickListener { v ->
            CustomTooltip.showAbove(v, getGeneralTypeface(), getDisplayMetrics(), fab.contentDescription.toString(), true)
            true
        }
    }

    override fun onMorphFab(fab: ImageView) {
        // Update the fab's drawable to match the current timer state.
        updateFab(fab)
    }

    override fun onUpdateFabButtons(left: ImageView, right: ImageView) {
        if (mCurrentView == mBinding!!.timerContentView) {
            left.visibility = INVISIBLE
            right.visibility = INVISIBLE
        } else if (mCurrentView == getTimerCreationView()) {
            right.visibility = INVISIBLE

            left.isClickable = true
            left.setImageDrawable(AppCompatResources.getDrawable(requireContext(), R.drawable.ic_cancel))
            left.contentDescription = getString(android.R.string.cancel)
            // If no timers yet exist, the user is forced to create the first one.
            left.visibility = if (hasTimers()) VISIBLE else INVISIBLE
            left.setOnClickListener { v ->
                Utils.performHapticFeedback(v, isVibrationsEnabled(), HapticFeedbackConstantsCompat.CLOCK_TICK)
                resetTimerCreationViews()
                animateToView(mBinding!!.timerContentView, false)
                ViewCompat.setStateDescription(left, getString(R.string.timer_canceled))
            }
        }
    }

    override fun onFabClick() {
        if (mCurrentView == mBinding!!.timerContentView) {
            if (mSettings.isSingleTimerMode) {
                val timers = getDataModel().getTimers()

                if (!getDataModel().getTimers().isEmpty()) {
                    Utils.performHapticFeedback(getView(), isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                    getDataModel().removeTimer(timers[0], R.string.label_deskclock)
                }
            } else {
                animateToView(getTimerCreationView(), true)
            }
        } else if (mCurrentView == getTimerCreationView()) {
            mCreatingTimer = true

            try {
                Utils.performHapticFeedback(getView(), isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                // Create the new timer.
                val timerLength = getTimeInMillis()
                val defaultLabel = Utils.buildDefaultTimerLabel(requireContext(), timerLength)
                val defaultTimeToAddToTimer = SettingsDAO.getDefaultTimeToAddToTimer(getPrefs()).toString()
                val defaultTimeToRemoveToTimer = SettingsDAO.getDefaultTimeToRemoveToTimer(getPrefs()).toString()
                val vibrationPattern = SettingsDAO.getTimerVibrationPattern(getPrefs())
                val ringtoneUri = getDataModel().getTimerRingtoneUri()
                val autoSilenceDuration = SettingsDAO.getTimerAutoSilenceDuration(getPrefs())
                val volumeCrescendoDuration = SettingsDAO.getTimerVolumeCrescendoDuration(getPrefs())
                val isVibrate = SettingsDAO.isTimerVibrate(getPrefs())
                val isFlashOn = SettingsDAO.shouldTurnOnBackFlashForExpiredTimer(getPrefs())

                val timer = getDataModel().addTimer(
                    timerLength,
                    defaultLabel,
                    defaultTimeToAddToTimer,
                    defaultTimeToRemoveToTimer,
                    ringtoneUri,
                    autoSilenceDuration,
                    volumeCrescendoDuration,
                    isVibrate,
                    vibrationPattern,
                    isFlashOn,
                    false,
                    mSettings.isSingleTimerMode
                )

                Events.sendTimerEvent(R.string.action_create, R.string.label_deskclock)

                // Start the new timer.
                getDataModel().startTimer(timer)
                Events.sendTimerEvent(R.string.action_start, R.string.label_deskclock)
            } finally {
                mCreatingTimer = false
            }

            // Return to the list of timers.
            animateToView(mBinding!!.timerContentView, false)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (mCurrentView == mBinding!!.timerSetupView) {
            return mBinding!!.timerSetupView.onKeyDown(keyCode, event)
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun getFontsConfig(): UiConfig.Fonts {
        return UiConfig.Fonts(getGeneralTypeface(), getGeneralBoldTypeface(), null, getTimerBoldTypeface(), null, null)
    }

    /**
     * Display the view that creates a new timer.
     */
    private fun showCreateTimerView(updateTypes: Int) {
        // Stop periodic updates for active timers.
        stopUpdatingTime()

        // Show the creation view; hide the timer view.
        mBinding!!.timerContentView.visibility = GONE

        // Reset all possible time picker views to be hidden in order to only show one of them later
        mBinding!!.timerSetupView.visibility = GONE
        mBinding!!.timerSpinnerSetupView.visibility = GONE

        // Record the fact that the create view is visible.
        mCurrentView = getTimerCreationView()
        mCurrentView!!.visibility = VISIBLE

        // Update the fab and buttons.
        updateFab(updateTypes)
    }

    /**
     * Display the view that lists all existing timers.
     */
    private fun showTimersView(updateTypes: Int) {
        // Clear any defunct timer creation state; the next timer creation starts fresh.
        mTimerSetupState = null

        // Show the timer view; hide the creation view.
        mBinding!!.timerContentView.visibility = VISIBLE
        mBinding!!.timerSetupView.visibility = GONE
        mBinding!!.timerSpinnerSetupView.visibility = GONE

        // Record the fact that the create view is visible.
        mCurrentView = mBinding!!.timerContentView

        // Start periodic updates for active timers.
        startUpdatingTime()

        // Update the fab and buttons.
        updateFab(updateTypes)

        updateWarningBannerVisibility()
    }

    /**
     * @param toView      one of "timerView" or "timerSetup"
     * @param animateDown `true` if the views should animate upwards, otherwise downwards
     */
    private fun animateToView(toView: View, animateDown: Boolean) {
        if (mCurrentView == toView) {
            return
        }

        val toTimers = toView == mBinding!!.timerContentView
        if (toTimers) {
            mBinding!!.timerContentView.visibility = VISIBLE
        } else {
            getTimerCreationView().visibility = VISIBLE
        }
        // Avoid double-taps by enabling/disabling the set of buttons active on the new view.
        updateFab(BUTTONS_DISABLE)

        val animationDuration: Long = 600

        val viewTreeObserver = toView.getViewTreeObserver()
        viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (viewTreeObserver.isAlive) {
                    viewTreeObserver.removeOnPreDrawListener(this)
                }

                if (!isAdded || getView() == null || mBinding == null) {
                    return true
                }

                val distanceY = requireView().height + requireView().y
                val translationDistance = if (animateDown) -distanceY else distanceY

                toView.translationY = -translationDistance
                mCurrentView!!.translationY = 0f
                toView.alpha = 0f
                mCurrentView!!.alpha = 1f

                val translateCurrent: Animator = ObjectAnimator.ofFloat(mCurrentView, TRANSLATION_Y, translationDistance)
                val translateNew: Animator = ObjectAnimator.ofFloat(toView, TRANSLATION_Y, 0f)
                val translationAnimatorSet = AnimatorSet()
                translationAnimatorSet.playTogether(translateCurrent, translateNew)
                translationAnimatorSet.duration = animationDuration
                translationAnimatorSet.interpolator = AnimatorUtils.INTERPOLATOR_FAST_OUT_SLOW_IN

                val fadeOutAnimator: Animator = ObjectAnimator.ofFloat(mCurrentView, ALPHA, 0f)
                fadeOutAnimator.duration = animationDuration / 2
                fadeOutAnimator.addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationStart(animation: Animator) {
                        super.onAnimationStart(animation)

                        if (!isAdded || mBinding == null) {
                            return
                        }

                        // The fade-out animation and fab-shrinking animation should run together.
                        updateFab(FAB_AND_BUTTONS_SHRINK)
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        super.onAnimationEnd(animation)

                        if (!isAdded || mBinding == null) {
                            return
                        }

                        if (toTimers) {
                            showTimersView(FAB_AND_BUTTONS_EXPAND)

                            resetTimerCreationViews()
                        } else {
                            showCreateTimerView(FAB_AND_BUTTONS_EXPAND)
                        }

                        // Update the fab and button states now that the correct view is visible and
                        // before the animation to expand the fab and buttons starts.
                        updateFab(FAB_AND_BUTTONS_IMMEDIATE)
                    }
                })

                val fadeInAnimator: Animator = ObjectAnimator.ofFloat(toView, ALPHA, 1f)
                fadeInAnimator.duration = animationDuration / 2
                fadeInAnimator.startDelay = animationDuration / 2

                val animatorSet = AnimatorSet()
                animatorSet.playTogether(fadeOutAnimator, fadeInAnimator, translationAnimatorSet)
                animatorSet.addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        super.onAnimationEnd(animation)

                        if (!isAdded || mBinding == null) {
                            return
                        }

                        mBinding!!.timerContentView.translationY = 0f
                        mBinding!!.timerSetupView.translationY = 0f
                        mBinding!!.timerSpinnerSetupView.translationY = 0f
                        mBinding!!.timerContentView.alpha = 1f
                        mBinding!!.timerSetupView.alpha = 1f
                        mBinding!!.timerSpinnerSetupView.alpha = 1f
                    }
                })

                animatorSet.start()

                return true
            }
        })
    }

    private fun updateFab(fab: ImageView) {
        if (mCurrentView == mBinding!!.timerContentView) {
            if (mSettings.isSingleTimerMode) {
                fab.setImageResource(R.drawable.ic_delete)
                fab.contentDescription = getString(R.string.delete)
            } else {
                fab.setImageResource(R.drawable.ic_add)
                fab.contentDescription = getString(R.string.timer_add_timer)
            }

            fab.visibility = VISIBLE
        } else if (mCurrentView == getTimerCreationView()) {
            if (hasValidInput()) {
                fab.setImageResource(R.drawable.ic_fab_play)
                fab.contentDescription = getString(R.string.timer_start)
                fab.visibility = VISIBLE
            } else {
                fab.contentDescription = null
                fab.visibility = INVISIBLE
            }
        }
    }

    private fun hasValidInput(): Boolean {
        if (isSpinnerCreationView()) {
            return mBinding!!.timerSpinnerSetupView.getValue().toMillis() != 0L
        } else {
            return mBinding!!.timerSetupView.hasValidInput()
        }
    }

    private fun getTimeInMillis(): Long {
        if (isSpinnerCreationView()) {
            return mBinding!!.timerSpinnerSetupView.getValue().toMillis()
        } else {
            return mBinding!!.timerSetupView.getTimeInMillis()
        }
    }

    private fun getTimerCreationView(): ViewGroup {
        if (isSpinnerCreationView()) {
            return mBinding!!.timerSpinnerSetupView
        } else {
            return mBinding!!.timerSetupView
        }
    }

    /**
     * Reset the state of timer creation views.
     */
    private fun resetTimerCreationViews() {
        if (isSpinnerCreationView()) {
            mBinding!!.timerSpinnerSetupView.reset()
            isTimerValueValid = false
        } else {
            mBinding!!.timerSetupView.reset()
        }
    }

    private fun isSpinnerCreationView(): Boolean {
        return SettingsDAO.getTimerCreationViewStyle(getPrefs()).equals(TIMER_CREATION_VIEW_SPINNER_STYLE)
    }

    fun startUpdatingTime() {
        if (!isTabSelected() || !getDataModel().hasActiveTimer()) {
            return
        }

        mAdapter?.updateTime()
    }

    fun stopUpdatingTime() {
        mAdapter?.stopAllUpdating()
    }

    private fun refreshSettings() {
        val newFontPath = SettingsDAO.getTimerDurationFont(getPrefs())

        if (!Objects.equals(mTimerFontPath, newFontPath)) {
            mTimerFontPath = newFontPath
            mTimerTimeTypeface = null
        }

        mSettings.is24HourFormat = getDataModel().is24HourFormat()

        val amPmTypeface = Typeface.create(getGeneralTypeface(), Typeface.ITALIC)
        mSettings.timerEndTimeFormatPattern = if (mSettings.is24HourFormat)
            ClockUtils.get24ModeFormat(false, false)
        else
            ClockUtils.get12ModeFormat(false, 0.8f, amPmTypeface, "sans-serif", Typeface.ITALIC, false)

        mSettings.isSingleTimerMode = SettingsDAO.isSingleTimerModeEnabled(getPrefs())
        mSettings.isCompactTimersDisplayed = SettingsDAO.isCompactTimersDisplayed(getPrefs())
        mSettings.savedTimerOrder = getPrefs().getString(KEY_TIMER_ORDER, null)
        mSettings.isDeleteButtonDisplayed = SettingsDAO.isTimerDeleteButtonDisplayed(getPrefs())
        mSettings.isTimerEndTimeDisplayed = SettingsDAO.isTimerEndTimeDisplayed(getPrefs())
        mSettings.areTimerButtonPositionsInverted = SettingsDAO.areTimerButtonPositionsInverted(getPrefs())
        mSettings.isIndicatorStateDisplay = SettingsDAO.isTimerStateIndicatorDisplayed(getPrefs())

        mSettings.colorPaused = SettingsDAO.getPausedTimerIndicatorColor(getPrefs())
        mSettings.colorRunning = SettingsDAO.getRunningTimerIndicatorColor(getPrefs())
        mSettings.colorExpired = SettingsDAO.getExpiredTimerIndicatorColor(getPrefs())
        mSettings.colorMissed = SettingsDAO.getMissedTimerIndicatorColor(getPrefs())

        mSettings.timerSorting = SettingsDAO.getTimerSortingPreference(getPrefs())
        mIsManualSorting = mSettings.timerSorting.equals(DEFAULT_SORT_TIMER_MANUALLY)
    }

    private fun applySettingsChanges() {
        refreshSettings()

        if (mAdapter != null) {
            mAdapter!!.updateConfiguration(mSettings, getFontsConfig())
        }

        if (mBinding != null) {
            mBinding!!.timerSetupView.updateTimerSetupTimeFont(getTimerBoldTypeface())
        }

        if (mTouchHelperCallback != null) {
            mTouchHelperCallback!!.setManualSorting(mIsManualSorting)
        }

        mAreSettingsChanged = false
    }

    /**
     * Lazy loading for the timer font.
     *
     * @return the bold timer font.
     */
    private fun getTimerBoldTypeface(): Typeface {
        if (mTimerTimeTypeface == null) {
            mTimerTimeTypeface = ThemeUtils.boldTypeface(mTimerFontPath)
        }

        return mTimerTimeTypeface!!
    }

    private fun hasTimers(): Boolean {
        return !getDataModel().getTimers().isEmpty()
    }

    private fun hasMultipleTimers(): Boolean {
        return getDataModel().getTimers().size > 1
    }

    private fun getLayoutManager(context: Context): RecyclerView.LayoutManager {
        if (isTablet()) {
            val spanCount = if (hasMultipleTimers()) (if (isLandscape()) 3 else 2) else 1
            return GridLayoutManager(context, spanCount)
        }

        return LinearLayoutManager(context, if (isLandscape()) LinearLayoutManager.HORIZONTAL else LinearLayoutManager.VERTICAL,
            false)
    }

    private fun handleItemTouchHelper() {
        if (hasMultipleTimers()) {
            mItemTouchHelper!!.attachToRecyclerView(mBinding!!.timerRecyclerView)
        } else {
            mItemTouchHelper!!.attachToRecyclerView(null)
        }
    }

    private fun adjustWakeLock() {
        val activity = getActivity()
        if (isAdded() && activity is DeskClock) {
            activity.updateKeepScreenOn()
        }
    }

    /**
     * Updates the visibility of the volume warning banner.
     */
    fun updateWarningBannerVisibility() {
        val isStreamLow = RingtoneUtils.isAlarmStreamLow(requireContext())
        val shouldShow = SettingsDAO.isLowAlarmVolumeWarningDisplayed(getPrefs()) && isStreamLow && getDataModel().hasRunningTimer()

        val targetVisibility = if (shouldShow) VISIBLE else GONE

        if (mBinding!!.timerVolumeBanner.volumeWarningBanner.visibility != targetVisibility) {
            mBinding!!.timerRecyclerView.post {
                if (!isAdded || mBinding == null) {
                    return@post
                }
                TransitionManager.beginDelayedTransition(mBinding!!.timerContentView)
                mBinding!!.timerVolumeBanner.volumeWarningBanner.visibility = targetVisibility
            }
        }
    }

    /**
     * Update the fab in response to the visible timer changing.
     */
    private inner class TimerWatcher : TimerListener {
        override fun timerAdded(timer: Timer) {
            // Ensure the timer list is displayed if the UI loaded faster than the database during app launch,
            // or if a timer was added externally.
            if (mCurrentView != mBinding!!.timerContentView && !mCreatingTimer) {
                showTimersView(FAB_AND_BUTTONS_IMMEDIATE)
            }

            // If the timer is being created via this fragment avoid adjusting the fab.
            // Timer setup view is about to be animated away in response to this timer creation.
            // Changes to the fab immediately preceding that animation are jarring.
            if (!mCreatingTimer) {
                updateFab(FAB_AND_BUTTONS_IMMEDIATE)
            }

            // Required to adjust the layout for tablets that use either a GridLayoutManager or a LinearLayoutManager.
            val layoutManager = mBinding!!.timerRecyclerView.layoutManager
            if (isTablet() && layoutManager is GridLayoutManager) {
                val newSpanCount = if (hasMultipleTimers()) (if (isLandscape()) 3 else 2) else 1

                if (layoutManager.getSpanCount() != newSpanCount) {
                    layoutManager.setSpanCount(newSpanCount)
                }
            }

            // Scroll to the newly created or duplicated timer.
            mBinding!!.timerRecyclerView.smoothScrollToPosition(mAdapter!!.getTimerPosition(timer.getId()))

            // Required to attach the ItemTouchHelper when there is more than one timer.
            handleItemTouchHelper()
        }

        override fun timerUpdated(before: Timer, after: Timer) {
            val position = mAdapter!!.getTimers().indexOf(after)
            val justStarted = before.isReset() && !after.isReset()
            val justPaused = !before.isPaused() && after.isPaused()
            val justReset = !before.isReset() && after.isReset()
            val justResumed = before.isPaused() && !after.isPaused()
            val justExpired = !before.isExpired() && after.isExpired()
            val timeAdded = before.getTotalLength() != after.getTotalLength()
            val stoppedExpired = (before.isExpired() && !after.isExpired()) || (before.isMissed() && !after.isMissed())

            val layoutManager = mBinding!!.timerRecyclerView.layoutManager

            if (layoutManager != null && hasMultipleTimers() && position != RecyclerView.NO_POSITION) {
                if (justReset || stoppedExpired) {
                    if (isTablet() && layoutManager is LinearLayoutManager) {
                        val firstVisible = layoutManager.findFirstVisibleItemPosition()
                        val firstView = layoutManager.findViewByPosition(firstVisible)
                        val offset = if (firstView != null) firstView.getTop() else 0

                        layoutManager.scrollToPositionWithOffset(firstVisible, offset)
                    }
                } else if (justStarted || timeAdded || justResumed || justExpired) {
                    layoutManager.scrollToPosition(position)
                } else if (justPaused && layoutManager is LinearLayoutManager) {
                    val firstVisible = layoutManager.findFirstVisibleItemPosition()
                    val firstView = layoutManager.findViewByPosition(firstVisible)
                    val offset = if (firstView != null) firstView.getTop() else 0

                    layoutManager.scrollToPositionWithOffset(firstVisible, offset)
                }
            }

            updateWarningBannerVisibility()

            adjustWakeLock()
        }

        override fun timerRemoved(timer: Timer) {
            updateFab(FAB_AND_BUTTONS_IMMEDIATE)

            if (mCurrentView == mBinding!!.timerContentView && mAdapter!!.getItemCount() == 0) {
                animateToView(getTimerCreationView(), true)
            }

            // Required to adjust the layout for tablets that use either a GridLayoutManager or a LinearLayoutManager.
            val layoutManager = mBinding!!.timerRecyclerView.layoutManager
            if (isTablet() && layoutManager is GridLayoutManager) {
                val newSpanCount = if (hasMultipleTimers()) (if (isLandscape()) 3 else 2) else 1

                if (layoutManager.getSpanCount() != newSpanCount) {
                    layoutManager.setSpanCount(newSpanCount)
                }
            }

            // Required to detach the ItemTouchHelper when there is only one timer left.
            handleItemTouchHelper()

            updateWarningBannerVisibility()

            adjustWakeLock()
        }
    }

    /**
     * A custom [RecyclerView.ItemDecoration] that applies consistent and even spacing
     * between items in a grid layout for tablets.
     *
     *
     * It dynamically calculates the item offsets to ensure that both the internal
     * spacing between columns/rows and the outer edges of the grid are perfectly aligned.
     * This decoration only affects the layout if the [RecyclerView] uses a
     * [GridLayoutManager].
     */
    private class GridSpacingItemDecoration(displayMetrics: DisplayMetrics, isRtl: Boolean) : RecyclerView.ItemDecoration() {
        private val margin: Int = dpToPx(10f, displayMetrics).toInt()
        private val spacing: Int = dpToPx(2f, displayMetrics).toInt()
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

            val layoutManager = parent.getLayoutManager()

            if (layoutManager is GridLayoutManager) {
                val spanCount = layoutManager.getSpanCount()
                val column = position % spanCount

                // Formula for having, for example, 10dp on the outside and 5dp on the inside
                val standardLeft = margin - column * margin / spanCount
                val standardRight = (column + 1) * margin / spanCount

                outRect.left = if (mIsRTL) standardRight else standardLeft
                outRect.right = if (mIsRTL) standardLeft else standardRight
                outRect.bottom = margin
            } else if (layoutManager is LinearLayoutManager) {
                if (layoutManager.getOrientation() == RecyclerView.HORIZONTAL) {
                    val standardLeft = if (position == 0) margin else spacing
                    val itemCount = state.getItemCount()
                    val standardRight = if (position == itemCount - 1) margin else 0

                    outRect.left = if (mIsRTL) standardRight else standardLeft
                    outRect.right = if (mIsRTL) standardLeft else standardRight
                    outRect.bottom = margin
                } else {
                    outRect.left = margin
                    outRect.right = margin
                    outRect.bottom = spacing
                }
            }
        }
    }

    companion object {
        private const val EXTRA_TIMER_SETUP = "com.anshlabs.clock.action.TIMER_SETUP"

        private const val KEY_TIMER_SETUP_STATE = "timer_setup_input"

        /**
         * @return an Intent that selects the timers tab with the setup screen for a new timer in place.
         */
        @JvmStatic
        fun createTimerSetupIntent(context: Context): Intent {
            return Intent(context, DeskClock::class.java)
                .setAction(TimerService.ACTION_SHOW_TIMER)
                .putExtra(EXTRA_TIMER_SETUP, true)
        }
    }
}
