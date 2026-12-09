// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.timer

import android.app.Activity.RESULT_OK
import android.app.Dialog
import android.content.DialogInterface
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.text.format.DateUtils
import android.util.DisplayMetrics
import android.view.View
import android.view.View.GONE
import android.view.View.INVISIBLE
import android.view.View.VISIBLE
import android.view.WindowManager

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.IntentCompat
import androidx.core.os.BundleCompat
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentManager

import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.databinding.TimerEditBottomSheetBinding
import com.anshlabs.clock.dialogfragment.AutoSilenceDurationDialogFragment
import com.anshlabs.clock.dialogfragment.LabelDialogFragment
import com.anshlabs.clock.dialogfragment.TimerButtonDialogFragment
import com.anshlabs.clock.dialogfragment.TimerSetNewDurationDialogFragment
import com.anshlabs.clock.dialogfragment.VibrationPatternDialogFragment
import com.anshlabs.clock.dialogfragment.VolumeCrescendoDurationDialogFragment
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.ringtone.RingtonePickerActivity
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_ADD_TIME
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_DELETE_TIMER_AFTER_USE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_REMOVE_TIME
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_AUTO_SILENCE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_CRESCENDO_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_FLASH
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_VIBRATE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TURN_OFF_MEDIA
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_ESCALATING
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_HEARTBEAT
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_SOFT
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_STRONG
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_TICK_TOCK
import com.anshlabs.clock.uicomponents.CustomTooltip
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class TimerEditBottomSheetFragment : BottomSheetDialogFragment() {

    private var mBinding: TimerEditBottomSheetBinding? = null

    private lateinit var mDataModel: DataModel
    private lateinit var mPrefs: SharedPreferences
    private lateinit var mCardStyleConfig: UiConfig.CardStyle
    private lateinit var mGeneralTypeface: Typeface
    private lateinit var mTimerBoldTypeface: Typeface
    private lateinit var mDisplayMetrics: DisplayMetrics
    private var mIsVibrationEnabled = false

    private var mTimerId = 0
    private var mTimerTimeText: Long = 0
    private var mTimerLabel: String? = null
    private var mAddTimeButtonValue = 0
    private var mRemoveTimeButtonValue = 0
    private var mTimerRingtoneUri: Uri? = null
    private var mVibrate = false
    private var mVibrationPattern: String? = null
    private var mFlashOn = false
    private var mTurnOffMedia = false
    private var mDeleteAfterUse = false
    private var mTimerAutoSilence = 0
    private var mVolumeCrescendoDuration = 0

    private var mIsDeleted = false

    private val mRingtonePickerLauncher: ActivityResultLauncher<Intent> = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(), { result ->
            if (result.resultCode == RESULT_OK && result.data != null) {
                val uri = IntentCompat.getParcelableExtra(result.data!!, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)

                mTimerRingtoneUri = if (uri != null) uri else RingtoneUtils.RINGTONE_SILENT

                bindRingtone()
            }
        }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mDataModel = DataModel.getDataModel()
        mPrefs = getDefaultSharedPreferences(requireContext())
        mGeneralTypeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(mPrefs)) ?: Typeface.DEFAULT
        mTimerBoldTypeface = ThemeUtils.boldTypeface(SettingsDAO.getTimerDurationFont(mPrefs))
        mDisplayMetrics = resources.displayMetrics
        mIsVibrationEnabled = SettingsDAO.isVibrationsEnabled(mPrefs)

        mCardStyleConfig = UiConfig.CardStyle(
            SettingsDAO.isCardBackgroundDisplayed(mPrefs),
            SettingsDAO.isCardBorderDisplayed(mPrefs),
            SettingsDAO.getDarkMode(mPrefs).equals(AMOLED_DARK_MODE)
        )

        setupFragmentResultListeners()
    }

    override fun onDestroyView() {
        mBinding = null

        super.onDestroyView()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as this dialog exists, save its state.
        if (mTimerId != -1) {
            outState.putInt(ARG_TIMER_ID, mTimerId)
            outState.putLong(STATE_TIMER_TIME_TEXT, mTimerTimeText)
            outState.putString(STATE_TIMER_LABEL, mTimerLabel)
            outState.putInt(STATE_ADD_TIME_BUTTON_VALUE, mAddTimeButtonValue)
            outState.putInt(STATE_REMOVE_TIME_BUTTON_VALUE, mRemoveTimeButtonValue)
            outState.putParcelable(STATE_TIMER_RINGTONE_URI, mTimerRingtoneUri)
            outState.putBoolean(STATE_VIBRATE, mVibrate)
            outState.putString(STATE_VIBRATION_PATTERN, mVibrationPattern)
            outState.putBoolean(STATE_FLASH_ON, mFlashOn)
            outState.putBoolean(STATE_DELETE_AFTER_USE, mDeleteAfterUse)
            outState.putBoolean(STATE_TURN_OFF_MEDIA, mTurnOffMedia)
            outState.putInt(STATE_TIMER_AUTO_SILENCE, mTimerAutoSilence)
            outState.putInt(STATE_VOLUME_CRESCENDO_DURATION, mVolumeCrescendoDuration)
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState) as BottomSheetDialog

        val window = dialog.window
        if (window != null) {
            // Display within the cutout area
            ThemeUtils.allowDisplayCutout(window)

            // To prevent flickering when a 'MaterialAlertDialog' opens on top of this BottomSheet, remove the background dimming
            // caused by the BottomSheet. The 'MaterialAlertDialog' will handle this dimming.
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)

            // Prevent the BottomSheet from moving when the keyboard opens (for example, when editing the timer label).
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        }

        val bundleToUse = if (savedInstanceState != null) savedInstanceState else requireArguments()
        mTimerId = bundleToUse.getInt(ARG_TIMER_ID, -1)
        val timer = getTimer()

        if (mTimerId == -1 || timer == null) {
            dismiss()
            return super.onCreateDialog(savedInstanceState)
        }

        if (savedInstanceState != null) {
            mTimerTimeText = savedInstanceState.getLong(STATE_TIMER_TIME_TEXT)
            mTimerLabel = savedInstanceState.getString(STATE_TIMER_LABEL)
            mAddTimeButtonValue = savedInstanceState.getInt(STATE_ADD_TIME_BUTTON_VALUE)
            mRemoveTimeButtonValue = savedInstanceState.getInt(STATE_REMOVE_TIME_BUTTON_VALUE)
            mTimerRingtoneUri = BundleCompat.getParcelable(savedInstanceState, STATE_TIMER_RINGTONE_URI, Uri::class.java)
            mVibrate = savedInstanceState.getBoolean(STATE_VIBRATE)
            mVibrationPattern = savedInstanceState.getString(STATE_VIBRATION_PATTERN)
            mFlashOn = savedInstanceState.getBoolean(STATE_FLASH_ON)
            mTurnOffMedia = savedInstanceState.getBoolean(STATE_TURN_OFF_MEDIA)
            mDeleteAfterUse = savedInstanceState.getBoolean(STATE_DELETE_AFTER_USE)
            mTimerAutoSilence = savedInstanceState.getInt(STATE_TIMER_AUTO_SILENCE)
            mVolumeCrescendoDuration = savedInstanceState.getInt(STATE_VOLUME_CRESCENDO_DURATION)
        } else {
            mTimerTimeText = timer.getLength()
            mTimerLabel = timer.getLabel()
            mAddTimeButtonValue = timer.getButtonAddTime().toInt()
            mRemoveTimeButtonValue = timer.getButtonRemoveTime().toInt()
            mTimerRingtoneUri = timer.getRingtoneUri()
            mVibrate = timer.isVibrate()
            mVibrationPattern = timer.getVibrationPattern()
            mFlashOn = timer.isFlashOn()
            mTurnOffMedia = timer.getTurnOffMedia()
            mDeleteAfterUse = timer.getDeleteAfterUse()
            mTimerAutoSilence = timer.getAutoSilence()
            mVolumeCrescendoDuration = timer.getVolumeCrescendoDuration()
        }

        mBinding = TimerEditBottomSheetBinding.inflate(layoutInflater)

        dialog.setContentView(mBinding!!.root)

        val behavior: BottomSheetBehavior<*> = dialog.behavior
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        behavior.skipCollapsed = true

        ThemeUtils.applyFontToTextViews(mBinding!!.root, mGeneralTypeface)

        bindTimerTimeText()
        bindLabel()
        bindAddTimeButtonValue()
        bindRemoveTimeButtonValue()
        bindRingtone()
        bindVibrator()
        bindVibrationPattern()
        bindFlash()
        bindTurnOffMedia()
        bindDeleteTimerAfterUse()
        bindSecondGroupSpace()
        bindAutoSilenceValue()
        bindCrescendoDuration()
        bindThirdGroupSpace()
        bindDeleteButton()
        bindDuplicateButton()
        bindSaveButton()

        updateAllGroupBackgrounds()

        dialog.setOnShowListener { dialogInterface ->
            val d = dialogInterface as BottomSheetDialog
            val bottomSheetInternal = d.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)

            if (bottomSheetInternal != null) {
                bottomSheetInternal.elevation = dpToPx(12f, mDisplayMetrics)

                val parent = bottomSheetInternal.parent as View?

                if (parent != null) {
                    val insets = ViewCompat.getRootWindowInsets(parent)
                    val topInset = if (insets != null)
                        insets.getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()).top
                    else 0
                    val availableHeight = parent.height - topInset
                    BottomSheetBehavior.from(bottomSheetInternal).maxHeight = availableHeight
                }
            }
        }

        return dialog
    }

    override fun onDismiss(dialog: DialogInterface) {
        if (activity != null && !activity!!.isChangingConfigurations) {
            saveTimerSettings()
        }

        super.onDismiss(dialog)
    }

    private fun bindTimerTimeText() {
        if (getTimer() == null) {
            return
        }

        mBinding!!.timerTimeText.background = ThemeUtils.pillRippleDrawable(requireContext(), mDisplayMetrics, Color.TRANSPARENT)

        val formattedTime = DateUtils.formatElapsedTime(mTimerTimeText / 1000)
        mBinding!!.timerTimeText.text = formattedTime
        mBinding!!.timerTimeText.setTypeface(mTimerBoldTypeface)

        mBinding!!.timerTimeText.setOnClickListener { v ->
            Events.sendTimerEvent(R.string.action_set_new_timer_duration, R.string.label_deskclock)

            val fragment = TimerSetNewDurationDialogFragment.newInstance(mTimerId, mTimerTimeText)
            TimerSetNewDurationDialogFragment.show(getChildFragmentManager(), fragment)
        }
    }

    private fun bindLabel() {
        if (getTimer() == null) {
            return
        }

        val timerLabelIsEmpty = TextUtils.isEmpty(mTimerLabel)

        mBinding!!.timerLabel.text = if (timerLabelIsEmpty) getString(R.string.add_label) else mTimerLabel

        mBinding!!.timerLabel.contentDescription = if (timerLabelIsEmpty)
            getString(R.string.no_label_specified)
        else
            getString(R.string.label_description) + " " + mTimerLabel

        mBinding!!.timerLabel.setOnClickListener { v ->
            Events.sendTimerEvent(R.string.action_set_label, R.string.label_deskclock)

            val fragment = LabelDialogFragment.newInstance(mTimerId, mTimerLabel ?: "")
            LabelDialogFragment.show(getChildFragmentManager(), fragment)
        }
    }

    private fun bindAddTimeButtonValue() {
        if (getTimer() == null) {
            return
        }

        if (!SettingsDAO.getTimerFeaturesToDisplay(mPrefs).contains(VISIBLE_ADD_TIME)) {
            mBinding!!.addTimeButtonLayout.visibility = GONE
            mBinding!!.addTimeButtonLayout.setOnClickListener(null)
            mBinding!!.addTimeButton.setOnClickListener(null)
            return
        }

        val config = UiConfig.formatButtonTime(
            requireContext(),
            Utils.getLocaleFromContext(requireContext()),
            mAddTimeButtonValue.toLong(),
            false,
            0,
            0
        )

        mBinding!!.addTimeButton.text = config.text

        val addTimeButtonListener = View.OnClickListener { v ->
            Events.sendTimerEvent(R.string.action_set_add_time_button_value, R.string.label_deskclock)

            val fragment = TimerButtonDialogFragment.newInstance(mTimerId, mAddTimeButtonValue, false)
            TimerButtonDialogFragment.show(getChildFragmentManager(), fragment)
        }

        mBinding!!.addTimeButtonLayout.visibility = VISIBLE
        mBinding!!.addTimeButtonLayout.setOnClickListener(addTimeButtonListener)
        mBinding!!.addTimeButton.setOnClickListener(addTimeButtonListener)
    }

    private fun bindRemoveTimeButtonValue() {
        if (getTimer() == null) {
            return
        }

        if (!SettingsDAO.getTimerFeaturesToDisplay(mPrefs).contains(VISIBLE_REMOVE_TIME)) {
            mBinding!!.removeTimeButtonLayout.visibility = GONE
            mBinding!!.removeTimeButtonLayout.setOnClickListener(null)
            mBinding!!.removeTimeButton.setOnClickListener(null)
            return
        }

        val config = UiConfig.formatButtonTime(
            requireContext(),
            Utils.getLocaleFromContext(requireContext()),
            mRemoveTimeButtonValue.toLong(),
            true,
            0,
            0
        )

        mBinding!!.removeTimeButton.text = config.text

        val removeTimeButtonListener = View.OnClickListener { v ->
            Events.sendTimerEvent(R.string.action_set_remove_time_button_value, R.string.label_deskclock)

            val fragment = TimerButtonDialogFragment.newInstance(mTimerId, mRemoveTimeButtonValue, true)
            TimerButtonDialogFragment.show(getChildFragmentManager(), fragment)
        }

        mBinding!!.removeTimeButtonLayout.visibility = VISIBLE
        mBinding!!.removeTimeButtonLayout.setOnClickListener(removeTimeButtonListener)
        mBinding!!.removeTimeButton.setOnClickListener(removeTimeButtonListener)
    }

    private fun bindRingtone() {
        if (getTimer() == null) {
            return
        }

        val defaultUri = mDataModel.getDefaultTimerRingtoneUri()
        val title: String

        if (defaultUri == mTimerRingtoneUri) {
            title = getString(R.string.default_timer_ringtone_title)
        } else {
            title = mDataModel.getRingtoneTitle(mTimerRingtoneUri!!)
        }

        mBinding!!.chooseRingtone.text = title

        val description = getString(R.string.ringtone_description)
        mBinding!!.chooseRingtone.contentDescription = description + " " + title

        val iconRingtone: Drawable?
        val uri = mTimerRingtoneUri

        if (RingtoneUtils.RINGTONE_SILENT == uri) {
            iconRingtone = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_ringtone_silent)
        } else if (uri != null && (RingtoneUtils.isRandomRingtone(uri) || RingtoneUtils.isRandomCustomRingtone(uri))) {
            iconRingtone = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_random)
        } else {
            iconRingtone = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_ringtone)
        }

        mBinding!!.chooseRingtone.setCompoundDrawablesRelativeWithIntrinsicBounds(iconRingtone, null, null, null)

        mBinding!!.chooseRingtone.setOnClickListener { v ->
            Events.sendTimerEvent(R.string.action_set_ringtone, R.string.label_deskclock)
            val intent = RingtonePickerActivity.createPerTimerRingtonePickerIntent(requireContext(), mTimerRingtoneUri!!)
            mRingtonePickerLauncher.launch(intent)
        }
    }

    private fun bindVibrator() {
        if (getTimer() == null) {
            return
        }

        if (!DeviceUtils.hasVibrator(requireContext()) || !SettingsDAO.getTimerFeaturesToDisplay(mPrefs).contains(VISIBLE_TIMER_VIBRATE)) {
            mBinding!!.vibrateOnOff.visibility = GONE
            mBinding!!.vibrateOnOff.setOnCheckedChangeListener(null)
            return
        }

        mBinding!!.vibrateOnOff.visibility = VISIBLE
        mBinding!!.vibrateOnOff.setOnCheckedChangeListener(null)
        mBinding!!.vibrateOnOff.isChecked = mVibrate

        mBinding!!.vibrateOnOff.setOnCheckedChangeListener { buttonView, isChecked ->
            Events.sendTimerEvent(R.string.action_toggle_vibrate, R.string.label_deskclock)
            mVibrate = isChecked
            bindVibrationPattern()
            updateSecondGroup()
            if (isChecked) {
                Utils.setVibrationTime(requireContext(), mIsVibrationEnabled, 300L)
            }
        }
    }

    private fun bindVibrationPattern() {
        if (getTimer() == null) {
            return
        }

        if (!mVibrate || !SettingsDAO.getTimerFeaturesToDisplay(mPrefs).contains(VISIBLE_TIMER_VIBRATION_PATTERN)) {
            mBinding!!.vibrationPatternLayout.visibility = GONE
            mBinding!!.vibrationPatternLayout.setOnClickListener(null)
            return
        }

        when (mVibrationPattern) {
            VIBRATION_PATTERN_SOFT -> mBinding!!.vibrationPatternValue.text = getString(R.string.vibration_pattern_soft)
            VIBRATION_PATTERN_STRONG -> mBinding!!.vibrationPatternValue.text = getString(R.string.vibration_pattern_strong)
            VIBRATION_PATTERN_HEARTBEAT -> mBinding!!.vibrationPatternValue.text = getString(R.string.vibration_pattern_heartbeat)
            VIBRATION_PATTERN_ESCALATING -> mBinding!!.vibrationPatternValue.text = getString(R.string.vibration_pattern_escalating)
            VIBRATION_PATTERN_TICK_TOCK -> mBinding!!.vibrationPatternValue.text = getString(R.string.vibration_pattern_tick_tock)
            else -> mBinding!!.vibrationPatternValue.text = getString(R.string.label_default)
        }

        mBinding!!.vibrationPatternLayout.visibility = VISIBLE

        val openVibrationPatternFragment = View.OnClickListener { v ->
            Events.sendTimerEvent(R.string.action_set_vibration_pattern, R.string.label_deskclock)

            val fragment = VibrationPatternDialogFragment.newInstance(mTimerId, mVibrationPattern!!)
            VibrationPatternDialogFragment.show(getChildFragmentManager(), fragment)
        }

        mBinding!!.vibrationPatternLayout.setOnClickListener(openVibrationPatternFragment)
    }

    private fun bindFlash() {
        if (getTimer() == null) {
            return
        }

        if (!DeviceUtils.hasBackFlash(requireContext()) || !SettingsDAO.getTimerFeaturesToDisplay(mPrefs).contains(VISIBLE_TIMER_FLASH)) {
            mBinding!!.flashOnOff.visibility = GONE
            mBinding!!.flashOnOff.setOnCheckedChangeListener(null)
            return
        }

        mBinding!!.flashOnOff.setOnCheckedChangeListener(null)
        mBinding!!.flashOnOff.isChecked = mFlashOn
        mBinding!!.flashOnOff.visibility = VISIBLE
        mBinding!!.flashOnOff.setOnCheckedChangeListener { buttonView, isChecked ->
            Utils.performHapticFeedback(buttonView, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            Events.sendTimerEvent(R.string.action_toggle_flash, R.string.label_deskclock)
            mFlashOn = isChecked
        }
    }

    private fun bindTurnOffMedia() {
        if (getTimer() == null) {
            return
        }

        if (!SettingsDAO.getTimerFeaturesToDisplay(mPrefs).contains(VISIBLE_TURN_OFF_MEDIA)) {
            mBinding!!.turnOffMedia.visibility = GONE
            mBinding!!.turnOffMedia.setOnCheckedChangeListener(null)
            return
        }

        mBinding!!.turnOffMedia.setOnCheckedChangeListener(null)
        mBinding!!.turnOffMedia.isChecked = mTurnOffMedia
        mBinding!!.turnOffMedia.visibility = VISIBLE

        mBinding!!.turnOffMedia.setOnCheckedChangeListener { buttonView, isChecked ->
            Utils.performHapticFeedback(buttonView, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            mTurnOffMedia = isChecked
        }
    }

    private fun bindDeleteTimerAfterUse() {
        if (getTimer() == null) {
            return
        }

        if (SettingsDAO.isSingleTimerModeEnabled(mPrefs)
            || !SettingsDAO.getTimerFeaturesToDisplay(mPrefs).contains(VISIBLE_DELETE_TIMER_AFTER_USE)) {
            mBinding!!.deleteTimerAfterUse.visibility = GONE
            mBinding!!.deleteTimerAfterUse.setOnCheckedChangeListener(null)
            return
        }

        mBinding!!.deleteTimerAfterUse.setOnCheckedChangeListener(null)
        mBinding!!.deleteTimerAfterUse.isChecked = mDeleteAfterUse
        mBinding!!.deleteTimerAfterUse.visibility = VISIBLE

        mBinding!!.deleteTimerAfterUse.setOnCheckedChangeListener { buttonView, isChecked ->
            Utils.performHapticFeedback(buttonView, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            mDeleteAfterUse = isChecked
        }
    }

    private fun bindSecondGroupSpace() {
        if (mBinding!!.vibrateOnOff.visibility == VISIBLE
            || mBinding!!.vibrationPatternLayout.visibility == VISIBLE
            || mBinding!!.flashOnOff.visibility == VISIBLE
            || mBinding!!.turnOffMedia.visibility == VISIBLE
            || mBinding!!.deleteTimerAfterUse.visibility == VISIBLE) {
            mBinding!!.secondGroupSpace.visibility = VISIBLE
            return
        }

        mBinding!!.secondGroupSpace.visibility = GONE
    }

    private fun bindAutoSilenceValue() {
        if (getTimer() == null) {
            return
        }

        if (!SettingsDAO.getTimerFeaturesToDisplay(mPrefs).contains(VISIBLE_TIMER_AUTO_SILENCE)) {
            mBinding!!.autoSilenceDurationLayout.visibility = GONE
            mBinding!!.autoSilenceDurationLayout.setOnClickListener(null)
            return
        }

        mBinding!!.autoSilenceDurationValue.text = Utils.formatAutoSilenceDurationText(requireContext(), mTimerAutoSilence)

        mBinding!!.autoSilenceDurationLayout.visibility = VISIBLE
        mBinding!!.autoSilenceDurationLayout.setOnClickListener { v ->
            Events.sendTimerEvent(R.string.action_set_auto_silence_duration, R.string.label_deskclock)

            val fragment = AutoSilenceDurationDialogFragment.newInstance(mTimerId, mTimerAutoSilence)
            AutoSilenceDurationDialogFragment.show(getChildFragmentManager(), fragment)
        }
    }

    private fun bindCrescendoDuration() {
        if (getTimer() == null) {
            return
        }

        if (!SettingsDAO.getTimerFeaturesToDisplay(mPrefs).contains(VISIBLE_TIMER_CRESCENDO_DURATION)) {
            mBinding!!.crescendoDurationLayout.visibility = GONE
            mBinding!!.crescendoDurationLayout.setOnClickListener(null)
            return
        }

        mBinding!!.crescendoDurationValue.text = Utils.formatCrescendoDurationText(requireContext(), mVolumeCrescendoDuration)

        mBinding!!.crescendoDurationLayout.visibility = VISIBLE
        mBinding!!.crescendoDurationLayout.setOnClickListener { v ->
            Events.sendTimerEvent(R.string.action_set_crescendo_duration, R.string.label_deskclock)

            val fragment = VolumeCrescendoDurationDialogFragment.newInstance(mTimerId, mVolumeCrescendoDuration)

            VolumeCrescendoDurationDialogFragment.show(getChildFragmentManager(), fragment)
        }
    }

    private fun bindThirdGroupSpace() {
        if (mBinding!!.autoSilenceDurationLayout.visibility == VISIBLE || mBinding!!.crescendoDurationLayout.visibility == VISIBLE) {
            mBinding!!.thirdGroupSpace.visibility = VISIBLE
            return
        }

        mBinding!!.thirdGroupSpace.visibility = GONE
    }

    private fun bindDeleteButton() {
        val timer = getTimer()

        if (timer == null) {
            return
        }

        mBinding!!.deleteButton.setOnClickListener { v ->
            Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            mIsDeleted = true
            Events.sendTimerEvent(R.string.action_delete, R.string.label_deskclock)
            mDataModel.removeTimer(timer, R.string.label_deskclock)
            dismiss()
        }

        mBinding!!.deleteButton.setOnLongClickListener { v ->
            CustomTooltip.showAbove(v, mGeneralTypeface, mDisplayMetrics, getString(R.string.delete), false)
            true
        }
    }

    private fun bindDuplicateButton() {
        if (getTimer() == null) {
            return
        }

        if (SettingsDAO.isSingleTimerModeEnabled(mPrefs)) {
            mBinding!!.duplicateButton.visibility = INVISIBLE
            return
        }

        mBinding!!.duplicateButton.visibility = VISIBLE

        mBinding!!.duplicateButton.setOnClickListener { v ->
            val originalTimer = getTimer()

            if (originalTimer == null) {
                return@setOnClickListener
            }

            Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            mDataModel.addTimer(
                mTimerTimeText,
                mTimerLabel,
                mAddTimeButtonValue.toString(),
                mRemoveTimeButtonValue.toString(),
                mTimerRingtoneUri,
                mTimerAutoSilence,
                mVolumeCrescendoDuration,
                mVibrate,
                mVibrationPattern ?: SettingsDAO.getTimerVibrationPattern(mPrefs),
                mFlashOn,
                mTurnOffMedia,
                mDeleteAfterUse
            )

            dismiss()
        }

        mBinding!!.duplicateButton.setOnLongClickListener { v ->
            CustomTooltip.showAbove(v, mGeneralTypeface, mDisplayMetrics, getString(android.R.string.copy), false)
            true
        }
    }

    private fun bindSaveButton() {
        mBinding!!.saveButton.setOnClickListener { v ->
            Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            Events.sendTimerEvent(R.string.action_save, R.string.label_deskclock)

            dismiss()
        }

        mBinding!!.saveButton.setOnLongClickListener { v ->
            CustomTooltip.showAbove(v, mGeneralTypeface, mDisplayMetrics, getString(R.string.save), false)
            true
        }
    }

    // ********************
    // ** HELPER METHODS **
    // ********************

    /**
     * @return the timer currently being edited.
     */
    private fun getTimer(): Timer? {
        if (mTimerId < 0) {
            return null
        }

        return mDataModel.getTimer(mTimerId)
    }

    private fun setupFragmentResultListeners() {
        val childFragmentManager = getChildFragmentManager()

        childFragmentManager.setFragmentResultListener(TimerSetNewDurationDialogFragment.REQUEST_TIMER_DURATION, this,
            { requestKey, bundle ->
                val newDurationMillis = bundle.getLong(TimerSetNewDurationDialogFragment.RESULT_TIMER_DURATION)
                val oldDefaultLabel = Utils.buildDefaultTimerLabel(requireContext(), mTimerTimeText)

                if (mTimerLabel != null && mTimerLabel == oldDefaultLabel) {
                    mTimerLabel = Utils.buildDefaultTimerLabel(requireContext(), newDurationMillis)
                    bindLabel()
                }

                mTimerTimeText = newDurationMillis
                bindTimerTimeText()
            })

        childFragmentManager.setFragmentResultListener(LabelDialogFragment.REQUEST_TIMER_LABEL, this,
            { requestKey, bundle ->
                mTimerLabel = bundle.getString(LabelDialogFragment.RESULT_TIMER_LABEL)
                bindLabel()
            })

        childFragmentManager.setFragmentResultListener(TimerButtonDialogFragment.REQUEST_ADD_TIME_DURATION, this,
            { requestKey, bundle ->
                mAddTimeButtonValue = bundle.getInt(TimerButtonDialogFragment.TIME_BUTTON_VALUE)
                bindAddTimeButtonValue()
            })

        childFragmentManager.setFragmentResultListener(TimerButtonDialogFragment.REQUEST_REMOVE_TIME_DURATION, this,
            { requestKey, bundle ->
                mRemoveTimeButtonValue = bundle.getInt(TimerButtonDialogFragment.TIME_BUTTON_VALUE)
                bindRemoveTimeButtonValue()
            })

        childFragmentManager.setFragmentResultListener(VibrationPatternDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mVibrationPattern = bundle.getString(VibrationPatternDialogFragment.RESULT_PATTERN_KEY)
                bindVibrationPattern()
            })

        childFragmentManager.setFragmentResultListener(AutoSilenceDurationDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mTimerAutoSilence = bundle.getInt(AutoSilenceDurationDialogFragment.AUTO_SILENCE_DURATION_VALUE)
                bindAutoSilenceValue()
            })

        childFragmentManager.setFragmentResultListener(VolumeCrescendoDurationDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mVolumeCrescendoDuration = bundle.getInt(VolumeCrescendoDurationDialogFragment.VOLUME_CRESCENDO_DURATION_VALUE)
                bindCrescendoDuration()
            })
    }

    private fun saveTimerSettings() {
        var timer = getTimer()

        if (mIsDeleted || timer == null) {
            return
        }

        val durationChanged = timer.getLength() != mTimerTimeText

        if (durationChanged) {
            mDataModel.setNewTimerDuration(timer, mTimerTimeText)

            timer = getTimer()
        }

        if (timer != null) {
            mDataModel.updateAllTimerSettings(
                timer,
                mTimerLabel,
                mAddTimeButtonValue.toString(),
                mRemoveTimeButtonValue.toString(),
                mTimerRingtoneUri,
                mTimerAutoSilence,
                mVolumeCrescendoDuration,
                mVibrate,
                mVibrationPattern ?: SettingsDAO.getTimerVibrationPattern(mPrefs),
                mFlashOn,
                mTurnOffMedia,
                mDeleteAfterUse
            )
        }
    }

    private fun updateAllGroupBackgrounds() {
        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mDisplayMetrics,
            mCardStyleConfig.isBackgroundDisplayed,
            mCardStyleConfig.isBorderDisplayed,
            mCardStyleConfig.isAmoledDarkMode,
            mBinding!!.timerLabel,
            mBinding!!.addTimeButtonLayout,
            mBinding!!.removeTimeButtonLayout,
            mBinding!!.chooseRingtone
        )

        updateSecondGroup()

        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mDisplayMetrics,
            mCardStyleConfig.isBackgroundDisplayed,
            mCardStyleConfig.isBorderDisplayed,
            mCardStyleConfig.isAmoledDarkMode,
            mBinding!!.autoSilenceDurationLayout,
            mBinding!!.crescendoDurationLayout
        )
    }

    private fun updateSecondGroup() {
        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mDisplayMetrics,
            mCardStyleConfig.isBackgroundDisplayed,
            mCardStyleConfig.isBorderDisplayed,
            mCardStyleConfig.isAmoledDarkMode,
            mBinding!!.vibrateOnOff,
            mBinding!!.vibrationPatternLayout,
            mBinding!!.flashOnOff,
            mBinding!!.turnOffMedia,
            mBinding!!.deleteTimerAfterUse
        )
    }

    companion object {
        const val TAG = "timer_edit_bottom_sheet"
        private const val ARG_TIMER_TAG = "arg_timer_tag"
        private const val ARG_TIMER_ID = "arg_timer_id"
        private const val STATE_TIMER_TIME_TEXT = "state_timer_time_text"
        private const val STATE_TIMER_LABEL = "state_timer_label"
        private const val STATE_ADD_TIME_BUTTON_VALUE = "state_add_time_button_value"
        private const val STATE_REMOVE_TIME_BUTTON_VALUE = "state_remove_time_button_value"
        private const val STATE_TIMER_RINGTONE_URI = "state_timer_ringtone_uri"
        private const val STATE_VIBRATE = "state_vibrate"
        private const val STATE_VIBRATION_PATTERN = "state_vibration_pattern"
        private const val STATE_FLASH_ON = "state_flash_on"
        private const val STATE_TURN_OFF_MEDIA = "state_turn_off_media"
        private const val STATE_DELETE_AFTER_USE = "state_delete_after_use"
        private const val STATE_TIMER_AUTO_SILENCE = "state_timer_auto_silence"
        private const val STATE_VOLUME_CRESCENDO_DURATION = "state_volume_crescendo_duration"

        @JvmStatic
        fun newInstance(timerId: Int, tag: String?): TimerEditBottomSheetFragment {

            val args = Bundle()

            args.putInt(ARG_TIMER_ID, timerId)
            args.putString(ARG_TIMER_TAG, tag)

            val fragment = TimerEditBottomSheetFragment()
            fragment.setArguments(args)
            return fragment
        }

        @JvmStatic
        fun show(manager: FragmentManager, fragment: TimerEditBottomSheetFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }
}
