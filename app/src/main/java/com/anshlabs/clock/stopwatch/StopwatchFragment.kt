/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.stopwatch

import android.R.attr.state_activated
import android.R.attr.state_pressed
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.transition.TransitionManager
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.View.GONE
import android.view.View.INVISIBLE
import android.view.View.VISIBLE
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import androidx.appcompat.content.res.AppCompatResources
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.base.DeskClockFragment
import com.anshlabs.clock.base.RunnableFragment
import com.anshlabs.clock.data.Lap
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Stopwatch
import com.anshlabs.clock.data.StopwatchListener
import com.anshlabs.clock.databinding.StopwatchFragmentBinding
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_SW_ACTION
import com.anshlabs.clock.settings.PreferencesDefaultValues.SW_ACTION_LAP
import com.anshlabs.clock.settings.PreferencesDefaultValues.SW_ACTION_RESET
import com.anshlabs.clock.settings.PreferencesDefaultValues.SW_ACTION_SHARE
import com.anshlabs.clock.settings.PreferencesDefaultValues.SW_ACTION_START_PAUSE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_DISPLAY_MILLISECONDS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_VOLUME_DOWN_ACTION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_VOLUME_DOWN_ACTION_AFTER_LONG_PRESS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_VOLUME_UP_ACTION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_VOLUME_UP_ACTION_AFTER_LONG_PRESS
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.uidata.UiDataModel.Tab.STOPWATCH
import com.anshlabs.clock.uicomponents.CustomTooltip
import com.anshlabs.clock.uicomponents.FabContainer
import com.anshlabs.clock.uicomponents.FabContainer.Companion.BUTTONS_DISABLE
import com.anshlabs.clock.uicomponents.FabContainer.Companion.BUTTONS_IMMEDIATE
import com.anshlabs.clock.uicomponents.FabContainer.Companion.FAB_AND_BUTTONS_IMMEDIATE
import com.anshlabs.clock.uicomponents.FabContainer.Companion.FAB_MORPH
import com.anshlabs.clock.utils.AnimatorUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

import java.util.Objects

/**
 * Fragment that shows the stopwatch and recorded laps.
 */
class StopwatchFragment : DeskClockFragment(STOPWATCH), RunnableFragment {

    private var mBinding: StopwatchFragmentBinding? = null

    /**
     * Scheduled to update the stopwatch time and current lap time while stopwatch is running.
     */
    private val mTimeUpdateRunnable: Runnable = TimeUpdateRunnable()

    /**
     * Updates the user interface in response to stopwatch changes.
     */
    private val mStopwatchWatcher: StopwatchListener = StopwatchWatcher()

    /**
     * The data source for the lap list.
     */
    private var mLapsAdapter: LapsAdapter? = null

    /**
     * The layout manager for the [.mLapsAdapter].
     */
    private var mLapsLayoutManager: LinearLayoutManager? = null

    /**
     * Formats and displays the text in the stopwatch.
     */
    private var mStopwatchTextController: StopwatchTextController? = null

    private var mStopwatchFontPath: String? = null
    private var mStopwatchTypeface: Typeface? = null
    private var mAreMillisecondsDisplayed = false
    private var mVolumeUpAction: String? = null
    private var mVolumeUpActionAfterLongPress: String? = null
    private var mVolumeDownAction: String? = null
    private var mVolumeDownActionAfterLongPress: String? = null
    private var mIsVolumeUpLongPressed = false
    private var mIsVolumeDownLongPressed = false
    private var mAreSettingsChanged = false
    private val mPrefListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        if (key != null) {
            when (key) {
                KEY_SW_FONT, KEY_SW_DISPLAY_MILLISECONDS, KEY_SW_VOLUME_UP_ACTION, KEY_SW_VOLUME_UP_ACTION_AFTER_LONG_PRESS,
                KEY_SW_VOLUME_DOWN_ACTION, KEY_SW_VOLUME_DOWN_ACTION_AFTER_LONG_PRESS -> {

                    mAreSettingsChanged = true

                    if (isResumed) {
                        applySettingsChanges()
                    }
                }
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

        mBinding = StopwatchFragmentBinding.inflate(inflater, container, false)

        setupStopwatchText()

        applyDynamicLayoutMargins()

        val animator = mBinding!!.lapsList.getItemAnimator()
        if (animator is SimpleItemAnimator) {
            // Disable flash/blinking during updates (notifyItemChanged)
            animator.supportsChangeAnimations = false
        }

        mLapsLayoutManager = LinearLayoutManager(requireContext())
        mBinding!!.lapsList.setLayoutManager(mLapsLayoutManager)

        return mBinding!!.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        refreshSettings()

        applyStopwatchFont()

        applyMillisecondsVisibility()

        // Handle header text font
        val titles = arrayOf(
            mBinding!!.lapHeaderLayout.lapTitle,
            mBinding!!.lapHeaderLayout.splitTitle,
            mBinding!!.lapHeaderLayout.totalTitle
        )
        for (tv in titles) {
            tv.setTypeface(getGeneralBoldTypeface())
        }

        // Timer text serves as a virtual start/stop button.
        mStopwatchTextController = StopwatchTextController(
            mBinding!!.stopwatchTimeLayout.stopwatchTimeText, mBinding!!.stopwatchTimeLayout.stopwatchHundredthsText)

        mStopwatchTextController!!.setMillisecondsDisplayed(mAreMillisecondsDisplayed)

        mLapsAdapter = LapsAdapter(requireContext(), getDataModel(), getUiDataModel(), getFontsConfig())
        mBinding!!.lapsList.setAdapter(mLapsAdapter)

        getDataModel().addStopwatchListener(mStopwatchWatcher)

        updateTime()
        showOrHideLaps(getStopwatch().isReset())

        getPrefs().registerOnSharedPreferenceChangeListener(mPrefListener)
    }

    override fun onResume() {
        super.onResume()

        if (mAreSettingsChanged) {
            applySettingsChanges()
        }

        if (getView() != null) {
            getView()!!.post {
                if (!isAdded || mBinding == null) {
                    return@post
                }

                mLapsAdapter?.refreshLaps()

                // Synchronize the user interface with the data model.
                updateUI(FAB_AND_BUTTONS_IMMEDIATE)
            }
        }
    }

    override fun onPause() {
        super.onPause()

        // Stop all updates while the fragment is not visible.
        stopUpdatingTime()
    }

    override fun onDestroyView() {
        mBinding!!.stopwatchTimeWrapper.setOnClickListener(null)

        getDataModel().removeStopwatchListener(mStopwatchWatcher)

        getPrefs().unregisterOnSharedPreferenceChangeListener(mPrefListener)

        mBinding!!.lapsList.setAdapter(null)

        mStopwatchTextController = null

        mAreSettingsChanged = false

        mBinding = null
        mLapsLayoutManager = null

        super.onDestroyView()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (mVolumeUpAction.equals(DEFAULT_SW_ACTION) && mVolumeUpActionAfterLongPress.equals(DEFAULT_SW_ACTION)) {
                        return false
                    }
                    mIsVolumeUpLongPressed = event.getRepeatCount() >= 2
                    return true
                }

                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    if (mVolumeDownAction.equals(DEFAULT_SW_ACTION) && mVolumeDownActionAfterLongPress.equals(DEFAULT_SW_ACTION)) {
                        return false
                    }
                    mIsVolumeDownLongPressed = event.getRepeatCount() >= 2
                    return true
                }
            }
        }

        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                if (mIsVolumeUpLongPressed) {
                    getVolumeUpActionAfterLongPress()
                } else {
                    getVolumeUpAction()
                }
                return true
            } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                if (mIsVolumeDownLongPressed) {
                    getVolumeDownActionAfterLongPress()
                } else {
                    getVolumeDownAction()
                }
                return true
            }
        }

        return super.onKeyUp(keyCode, event)
    }

    override fun onFabClick() {
        toggleStopwatchState()
    }

    override fun onUpdateFab(fab: ImageView) {
        updateFab(fab)
    }

    override fun onMorphFab(fab: ImageView) {
        // Update the fab's drawable to match the current timer state.
        updateFab(fab)
    }

    override fun onUpdateFabButtons(left: ImageView, right: ImageView) {
        left.isClickable = true
        left.setImageDrawable(AppCompatResources.getDrawable(requireContext(), R.drawable.ic_reset))
        left.contentDescription = getString(R.string.reset)
        left.setOnClickListener { v -> doReset() }

        when (getStopwatch().getState()) {
            Stopwatch.State.RESET -> {
                left.visibility = INVISIBLE
                right.isClickable = true
                right.visibility = INVISIBLE
            }

            Stopwatch.State.RUNNING -> {
                left.visibility = VISIBLE
                val canRecordLaps = canRecordMoreLaps()
                right.setImageDrawable(AppCompatResources.getDrawable(requireContext(), R.drawable.ic_tab_stopwatch_static))
                right.contentDescription = getString(R.string.sw_lap_button)
                right.isClickable = canRecordLaps
                right.visibility = if (canRecordLaps) VISIBLE else INVISIBLE
                right.setOnClickListener { v -> doAddLap() }
            }

            Stopwatch.State.PAUSED -> {
                left.visibility = VISIBLE
                right.isClickable = true
                right.visibility = VISIBLE
                right.setImageDrawable(AppCompatResources.getDrawable(requireContext(), R.drawable.ic_share))
                right.contentDescription = getString(R.string.sw_share_button)
                right.setOnClickListener { v -> doShare() }
            }

            else -> {}
        }
    }

    override fun startRunnable() {
        startUpdatingTime()
    }

    override fun stopRunnable() {
        stopUpdatingTime()
    }

    private fun refreshSettings() {
        val newFontPath = SettingsDAO.getStopwatchFont(getPrefs())

        if (!Objects.equals(mStopwatchFontPath, newFontPath)) {
            mStopwatchFontPath = newFontPath
            mStopwatchTypeface = null
        }

        mAreMillisecondsDisplayed = SettingsDAO.areMillisecondsDisplayed(getPrefs())
        mVolumeUpAction = SettingsDAO.getVolumeUpActionForStopwatch(getPrefs())
        mVolumeUpActionAfterLongPress = SettingsDAO.getVolumeUpActionAfterLongPressForStopwatch(getPrefs())
        mVolumeDownAction = SettingsDAO.getVolumeDownActionForStopwatch(getPrefs())
        mVolumeDownActionAfterLongPress = SettingsDAO.getVolumeDownActionAfterLongPressForStopwatch(getPrefs())
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupStopwatchText() {
        mBinding!!.stopwatchTimeWrapper.setOnTouchListener(Utils.CircleTouchListener())
        mBinding!!.stopwatchTimeWrapper.setOnClickListener(TimeClickListener())

        val colorAccent = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK)
        val textColorPrimary = mBinding!!.stopwatchTimeLayout.stopwatchTimeText.getCurrentTextColor()
        val timeTextColor = ColorStateList(
            arrayOf(
                intArrayOf(-state_activated, -state_pressed),
                intArrayOf()
            ),
            intArrayOf(textColorPrimary, colorAccent)
        )
        mBinding!!.stopwatchTimeLayout.stopwatchTimeText.setTextColor(timeTextColor)
        mBinding!!.stopwatchTimeLayout.stopwatchHundredthsText.setTextColor(timeTextColor)
    }

    private fun applyDynamicLayoutMargins() {
        val cardStyle = getCardStyleConfig()
        val screen = getScreenConfig()

        // Laps background
        mBinding!!.lapsBackground.setBackground(
            ThemeUtils.cardBackground(requireContext(), screen.metrics,
                cardStyle.isBackgroundDisplayed, cardStyle.isBorderDisplayed, cardStyle.isAmoledDarkMode))

        val standardMarginPx = dpToPx(10f, screen.metrics).toInt()
        val totalClearancePx = getFabClearancePx() + standardMarginPx
        val isLandscapePhone = !screen.isPortrait && !screen.isTablet

        // Laps margins
        val lapsParams = mBinding!!.lapsBackground.getLayoutParams() as ViewGroup.MarginLayoutParams

        if (screen.isTablet) {
            lapsParams.setMarginEnd(standardMarginPx)
            lapsParams.bottomMargin = totalClearancePx
        } else if (isLandscapePhone) {
            lapsParams.setMarginEnd(totalClearancePx)
            lapsParams.bottomMargin = standardMarginPx
        } else {
            lapsParams.bottomMargin = getFabClearancePx()
        }

        mBinding!!.lapsBackground.setLayoutParams(lapsParams)

        // Stopwatch margins
        val stopwatchCircleLayout = mBinding!!.stopwatchCircleLayout
        if (stopwatchCircleLayout != null) {
            val circleParams = stopwatchCircleLayout.getLayoutParams() as ConstraintLayout.LayoutParams

            if (screen.isLandscape) {
                circleParams.goneEndMargin = 0
            }

            if (screen.isTablet) {
                circleParams.bottomMargin = totalClearancePx
            } else if (isLandscapePhone) {
                circleParams.bottomMargin = standardMarginPx
            }

            stopwatchCircleLayout.setLayoutParams(circleParams)
        } else {
            val timeParams = mBinding!!.stopwatchTimeWrapper.getLayoutParams() as ConstraintLayout.LayoutParams
            timeParams.goneBottomMargin = totalClearancePx
            mBinding!!.stopwatchTimeWrapper.setLayoutParams(timeParams)
        }
    }

    private fun applyStopwatchFont() {
        mBinding!!.stopwatchTimeLayout.stopwatchTimeText.setTypeface(getStopwatchTypeface())
        mBinding!!.stopwatchTimeLayout.stopwatchHundredthsText.setTypeface(getStopwatchTypeface())
    }

    /**
     * Lazy loading for the standard stopwatch font.
     *
     * @return the stopwatch font.
     */
    private fun getStopwatchTypeface(): Typeface {
        if (mStopwatchTypeface == null) {
            mStopwatchTypeface = ThemeUtils.loadFont(mStopwatchFontPath) ?: Typeface.DEFAULT
        }
        return mStopwatchTypeface!!
    }

    private fun applyMillisecondsVisibility() {
        mBinding!!.stopwatchTimeLayout.stopwatchHundredthsText.visibility = if (mAreMillisecondsDisplayed) VISIBLE else GONE

        if (mStopwatchTextController != null) {
            mStopwatchTextController!!.setMillisecondsDisplayed(mAreMillisecondsDisplayed)
        }
    }

    private fun applySettingsChanges() {
        refreshSettings()
        applyStopwatchFont()
        applyMillisecondsVisibility()
        updateTime()

        if (mLapsAdapter != null) {
            mLapsAdapter!!.updateConfiguration(getFontsConfig())
        }

        mAreSettingsChanged = false
    }

    /**
     * Updates the floating action button to reflect the current stopwatch state.
     * Sets the appropriate icon, content description, and ensures the button is visible.
     *
     * @param fab the ImageView used as the stopwatch action button
     */
    private fun updateFab(fab: ImageView) {
        if (getStopwatch().isRunning()) {
            fab.setImageResource(R.drawable.ic_fab_pause)
            fab.contentDescription = getString(R.string.sw_pause_button)
        } else {
            fab.setImageResource(R.drawable.ic_fab_play)
            fab.contentDescription = getString(if (getStopwatch().isPaused()) R.string.sw_resume_button else R.string.sw_start_button)
        }

        fab.setOnLongClickListener { v ->
            CustomTooltip.showAbove(v, getGeneralTypeface(), getDisplayMetrics(), fab.contentDescription.toString(), true)
            true
        }

        fab.visibility = VISIBLE
    }

    /**
     * Start the stopwatch.
     */
    private fun doStart() {
        Utils.performHapticFeedback(getView(), isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)
        Events.sendStopwatchEvent(R.string.action_start, R.string.label_deskclock)
        getDataModel().startStopwatch()
    }

    /**
     * Pause the stopwatch.
     */
    private fun doPause() {
        Utils.performHapticFeedback(getView(), isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)
        Events.sendStopwatchEvent(R.string.action_pause, R.string.label_deskclock)
        getDataModel().pauseStopwatch()
    }

    /**
     * Reset the stopwatch.
     */
    private fun doReset() {
        Utils.performHapticFeedback(getView(), isVibrationsEnabled(), HapticFeedbackConstantsCompat.CLOCK_TICK)

        val priorState = getStopwatch().getState()
        Events.sendStopwatchEvent(R.string.action_reset, R.string.label_deskclock)
        getDataModel().resetStopwatch()

        mBinding!!.stopwatchTimeLayout.stopwatchTimeText.alpha = 1f

        if (mAreMillisecondsDisplayed) {
            mBinding!!.stopwatchTimeLayout.stopwatchHundredthsText.alpha = 1f
        }

        if (priorState == Stopwatch.State.RUNNING || priorState == Stopwatch.State.PAUSED) {
            updateFab(FAB_MORPH)
        }
    }

    /**
     * Send stopwatch time and lap times to an external sharing application.
     */
    private fun doShare() {
        Utils.performHapticFeedback(getView(), isVibrationsEnabled(), HapticFeedbackConstantsCompat.CLOCK_TICK)

        // Disable the fab buttons to avoid double-taps on the share button.
        updateFab(BUTTONS_DISABLE)

        val subjects = requireContext().resources.getStringArray(R.array.sw_share_strings)
        val subject = subjects[(Math.random() * subjects.size).toInt()]
        val text = mLapsAdapter!!.getShareText()

        val shareIntent = Intent(Intent.ACTION_SEND)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, text)
            .setType("text/plain")

        val title = getString(R.string.sw_share_button)
        val shareChooserIntent = Intent.createChooser(shareIntent, title)
        try {
            requireContext().startActivity(shareChooserIntent)
        } catch (activityNotFoundException: ActivityNotFoundException) {
            LogUtils.e("Cannot share lap data because no suitable receiving Activity exists")
            updateFab(BUTTONS_IMMEDIATE)
        }
    }

    /**
     * Record and add a new lap ending now.
     */
    private fun doAddLap() {
        Events.sendStopwatchEvent(R.string.action_lap, R.string.label_deskclock)

        // Record a new lap.
        val lap = mLapsAdapter!!.addLap()
        if (lap == null) {
            return
        }

        Utils.performHapticFeedback(getView(), isVibrationsEnabled(), HapticFeedbackConstantsCompat.CLOCK_TICK)

        // Update button states.
        updateFab(BUTTONS_IMMEDIATE)

        if (lap.getLapNumber() == 1) {
            // Child views from prior lap sets hang around and blit to the screen when adding the
            // first lap of the subsequent lap set. Remove those superfluous children here manually
            // to ensure they aren't seen as the first lap is drawn.
            mBinding!!.lapsList.removeAllViewsInLayout()

            // Start animating the reference lap.
            mBinding!!.stopwatchCircle.update()

            // Recording the first lap transitions the UI to display the laps list.
            showOrHideLaps(false)
        }

        // Ensure the newly added lap is visible on screen.
        mBinding!!.lapsList.scrollToPosition(0)
    }

    /**
     * Show or hide the list of laps.
     */
    private fun showOrHideLaps(clearLaps: Boolean) {
        if (mBinding == null) {
            return
        }

        if (clearLaps) {
            mLapsAdapter!!.clearLaps()
        }

        val lapsVisible = mLapsAdapter!!.getItemCount() > 0
        val targetVisibility = if (lapsVisible) VISIBLE else GONE

        if (mBinding!!.lapsBackground.getVisibility() != targetVisibility) {
            TransitionManager.beginDelayedTransition(mBinding!!.getRoot())
            mBinding!!.lapsBackground.visibility = targetVisibility
        }
    }

    private fun adjustWakeLock() {
        val activity = getActivity()
        if (isAdded() && activity is DeskClock) {
            activity.updateKeepScreenOn()
        }
    }

    /**
     * Either pause or start the stopwatch based on its current state.
     */
    private fun toggleStopwatchState() {
        if (getStopwatch().isRunning()) {
            doPause()
        } else {
            doStart()
        }
    }

    private fun getStopwatch(): Stopwatch {
        return getDataModel().getStopwatch()
    }

    private fun canRecordMoreLaps(): Boolean {
        return getDataModel().canAddMoreLaps()
    }

    /**
     * Post the first runnable to update times within the UI. It will reschedule itself as needed.
     */
    fun startUpdatingTime() {
        if (mBinding == null || !isTabSelected() || getStopwatch().isReset()) {
            return
        }

        // Ensure only one copy of the runnable is ever scheduled by first stopping updates.
        stopUpdatingTime()
        mBinding!!.stopwatchTimeLayout.stopwatchTimeText.post(mTimeUpdateRunnable)
    }

    /**
     * Remove the runnable that updates times within the UI.
     */
    fun stopUpdatingTime() {
        if (mBinding != null) {
            mBinding!!.stopwatchTimeLayout.stopwatchTimeText.removeCallbacks(mTimeUpdateRunnable)
        }
    }

    /**
     * Update all time displays based on a single snapshot of the stopwatch progress. This includes
     * the stopwatch time drawn in the circle, the current lap time and the total elapsed time in
     * the list of laps.
     */
    private fun updateTime() {
        if (mBinding == null || mStopwatchTextController == null) {
            return
        }

        // Compute the total time of the stopwatch.
        val stopwatch = getStopwatch()
        val totalTime = stopwatch.getTotalTime()
        mStopwatchTextController!!.setTimeString(totalTime)

        // Explicitly reset alpha to 1f to ensure the text is visible when the stopwatch resumes.
        if (mBinding!!.stopwatchTimeLayout.stopwatchTimeText.getAlpha() != 1f) {
            mBinding!!.stopwatchTimeLayout.stopwatchTimeText.setAlpha(1f)
        }

        if (mAreMillisecondsDisplayed && mBinding!!.stopwatchTimeLayout.stopwatchHundredthsText.getAlpha() != 1f) {
            mBinding!!.stopwatchTimeLayout.stopwatchHundredthsText.setAlpha(1f)
        }

        // Update the current lap.
        val currentLapIsVisible = mLapsLayoutManager!!.findFirstVisibleItemPosition() == 0
        if (!stopwatch.isReset() && currentLapIsVisible) {
            mLapsAdapter!!.updateCurrentLap(mBinding!!.lapsList, totalTime)
        }
    }

    /**
     * Synchronize the UI state with the model data.
     */
    private fun updateUI(@FabContainer.UpdateFabFlag updateTypes: Int) {
        // Draw the latest stopwatch and current lap times.
        updateTime()

        mBinding!!.stopwatchCircle.update()

        startUpdatingTime()

        // Adjust the visibility of the list of laps.
        val stopwatch = getStopwatch()
        showOrHideLaps(stopwatch.isReset())

        // Update button states.
        updateFab(updateTypes)
    }

    /**
     * Return the action to execute to the volume up button
     */
    private fun getVolumeUpAction() {
        getVolumeButtonsActions(mVolumeUpAction!!)
    }

    /**
     * Return the action to execute to the volume up button after a long press
     */
    private fun getVolumeUpActionAfterLongPress() {
        getVolumeButtonsActions(mVolumeUpActionAfterLongPress!!)
    }

    /**
     * Return the action to execute to the volume down button
     */
    private fun getVolumeDownAction() {
        getVolumeButtonsActions(mVolumeDownAction!!)
    }

    /**
     * Return the action to execute to the volume down button after a long press
     */
    private fun getVolumeDownActionAfterLongPress() {
        getVolumeButtonsActions(mVolumeDownActionAfterLongPress!!)
    }

    /**
     * Set actions for volume buttons
     */
    private fun getVolumeButtonsActions(volumeAction: String) {
        when (volumeAction) {
            SW_ACTION_START_PAUSE -> {
                if (getStopwatch().isReset() || getStopwatch().isPaused()) {
                    doStart()
                } else {
                    doPause()
                }
            }
            SW_ACTION_RESET -> {
                if (getStopwatch().isRunning() || getStopwatch().isPaused()) {
                    doReset()
                }
            }
            SW_ACTION_LAP -> {
                if (getStopwatch().isRunning()) {
                    doAddLap()
                }
            }
            SW_ACTION_SHARE -> {
                if (getStopwatch().isRunning()) {
                    doPause()
                    doShare()
                } else if (getStopwatch().isPaused()) {
                    doShare()
                }
            }
        }
    }

    /**
     * This runnable periodically updates times throughout the UI. It stops these updates when the
     * stopwatch is no longer running.
     */
    private inner class TimeUpdateRunnable : Runnable {
        override fun run() {
            if (mBinding == null) {
                return
            }

            val startTime = Utils.now()

            updateTime()

            // Blink text iff the stopwatch is paused and not pressed.
            val touchTarget: View = mBinding!!.stopwatchCircle
            val stopwatch = getStopwatch()
            val blink = stopwatch.isPaused() && startTime % 1000 < 500 && !touchTarget.isPressed()
            val textTargetAlpha = if (blink) 0f else 1f

            if (mBinding!!.stopwatchTimeLayout.stopwatchTimeText.getAlpha() != textTargetAlpha) {
                mBinding!!.stopwatchTimeLayout.stopwatchTimeText.animate()
                    .alpha(textTargetAlpha)
                    .setDuration(AnimatorUtils.SHORT_ANIMATION_DURATION)
                    .start()

                if (mAreMillisecondsDisplayed) {
                    mBinding!!.stopwatchTimeLayout.stopwatchHundredthsText.animate()
                        .alpha(textTargetAlpha)
                        .setDuration(AnimatorUtils.SHORT_ANIMATION_DURATION)
                        .start()
                }
            }

            if (!stopwatch.isReset()) {
                val period: Long

                if (stopwatch.isPaused()) {
                    period = REDRAW_PERIOD_PAUSED.toLong()
                } else {
                    period = (if (mAreMillisecondsDisplayed) REDRAW_PERIOD_RUNNING else REDRAW_PERIOD_RUNNING_WITHOUT_MS).toLong()
                }

                val endTime = Utils.now()
                val delay = Math.max(0L, startTime + period - endTime)
                mBinding!!.stopwatchTimeLayout.stopwatchTimeText.postDelayed(this, delay)
            }
        }
    }

    /**
     * Update the user interface in response to a stopwatch change.
     */
    private inner class StopwatchWatcher : StopwatchListener {
        override fun stopwatchUpdated(after: Stopwatch) {
            adjustWakeLock()

            if (after.isReset()) {
                if (getDataModel().isApplicationInForeground()) {
                    updateUI(BUTTONS_IMMEDIATE)
                }
                return
            }
            if (getDataModel().isApplicationInForeground()) {
                updateUI(FAB_MORPH or BUTTONS_IMMEDIATE)
            }
        }
    }

    /**
     * Toggles stopwatch state when user taps stopwatch.
     */
    private inner class TimeClickListener : View.OnClickListener {
        override fun onClick(view: View) {
            Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            if (getStopwatch().isRunning()) {
                getDataModel().pauseStopwatch()
            } else {
                getDataModel().startStopwatch()
            }
        }
    }

    companion object {
        /**
         * Milliseconds between redraws while running.
         */
        private const val REDRAW_PERIOD_RUNNING = 25

        /**
         * Milliseconds between redraws while running (without milliseconds displayed).
         */
        private const val REDRAW_PERIOD_RUNNING_WITHOUT_MS = 100

        /**
         * Milliseconds between redraws while paused.
         */
        private const val REDRAW_PERIOD_PAUSED = 500
    }
}
