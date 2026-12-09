// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.alarms

import android.app.Dialog
import android.content.ContentResolver
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.util.DisplayMetrics
import android.view.LayoutInflater
import android.view.View
import android.view.Window
import android.view.WindowManager

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.TooltipCompat
import androidx.core.content.IntentCompat
import androidx.core.os.BundleCompat
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentManager

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.TimeZones
import com.anshlabs.clock.data.Weekdays
import com.anshlabs.clock.data.WidgetDAO
import com.anshlabs.clock.databinding.AlarmEditBottomSheetBinding
import com.anshlabs.clock.databinding.DeskClockBinding
import com.anshlabs.clock.dialogfragment.AlarmCategoryDialogFragment
import com.anshlabs.clock.dialogfragment.AlarmDelayPickerDialogFragment
import com.anshlabs.clock.dialogfragment.AlarmMathHardnessLevelDialogFragment
import com.anshlabs.clock.dialogfragment.AlarmMissedRepeatLimitDialogFragment
import com.anshlabs.clock.dialogfragment.AlarmSnoozeDurationDialogFragment
import com.anshlabs.clock.dialogfragment.AlarmTaskDialogFragment
import com.anshlabs.clock.dialogfragment.AlarmVolumeDialogFragment
import com.anshlabs.clock.dialogfragment.AutoSilenceDurationDialogFragment
import com.anshlabs.clock.dialogfragment.BlurIntensityDialogFragment
import com.anshlabs.clock.dialogfragment.DatePickerDialogFragment
import com.anshlabs.clock.dialogfragment.LabelDialogFragment
import com.anshlabs.clock.dialogfragment.MaterialTimePickerDialogFragment
import com.anshlabs.clock.dialogfragment.SpinnerDatePickerDialogFragment
import com.anshlabs.clock.dialogfragment.SpinnerTimePickerDialogFragment
import com.anshlabs.clock.dialogfragment.TimeZoneDialogFragment
import com.anshlabs.clock.dialogfragment.VibrationPatternDialogFragment
import com.anshlabs.clock.dialogfragment.VolumeCrescendoDurationDialogFragment
import com.anshlabs.clock.events.Events
import android.provider.BaseColumns
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.provider.ClockContract
import com.anshlabs.clock.ringtone.RingtonePickerActivity
import com.anshlabs.clock.settings.AlarmDisplayPreviewActivity
import com.anshlabs.clock.settings.PreferencesDefaultValues.ALARM_SNOOZE_DURATION_DISABLED
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ALARM_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_AUTO_SILENCE_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.settings.PreferencesDefaultValues.MATH_HARDNESS_LEVEL_EASY
import com.anshlabs.clock.settings.PreferencesDefaultValues.MATH_HARDNESS_LEVEL_HARD
import com.anshlabs.clock.settings.PreferencesDefaultValues.MATH_HARDNESS_LEVEL_NORMAL
import com.anshlabs.clock.settings.PreferencesDefaultValues.SPINNER_TIME_PICKER_STYLE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesDefaultValues.TIMEOUT_NEVER
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_ESCALATING
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_HEARTBEAT
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_SOFT
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_STRONG
import com.anshlabs.clock.settings.PreferencesDefaultValues.VIBRATION_PATTERN_TICK_TOCK
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_ALARM_FLASH
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_ALARM_VIBRATE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_AUTO_SILENCE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_CRESCENDO_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_DELETE_OCCASIONAL_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_DISABLE_DND
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_LOCK
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MISSED_ALARM_REPEAT_LIMIT
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_PAUSE_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_SCHEDULE_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_SNOOZE_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TASK
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIME_ZONE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VOLUME
import com.anshlabs.clock.settings.PreferencesKeys.FILE_SPECIFIC_ALARM_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_AUTO_SILENCE_NOTE_HIDDEN
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DELETE_ALARM_AFTER_USE_NOTE_HIDDEN
import com.anshlabs.clock.settings.PreferencesKeys.KEY_PAUSE_ALARM_NOTE_HIDDEN
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SNOOZE_WARNING_HIDDEN
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.uicomponents.CustomTooltip
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.ClockUtils
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.FormattedTextUtils
import com.anshlabs.clock.utils.PermissionUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.widgets.DigitalAppWidgetProvider
import com.anshlabs.clock.widgets.NextAlarmAppWidgetProvider
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker

import java.io.File
import java.util.ArrayList
import java.util.Calendar
import java.util.Locale
import java.util.Objects
import java.util.TimeZone

import android.view.View.GONE
import android.view.View.VISIBLE
import android.app.Activity.RESULT_OK
import androidx.core.util.TypedValueCompat.dpToPx
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences

class AlarmEditBottomSheetFragment : BottomSheetDialogFragment() {

    private var mBinding: AlarmEditBottomSheetBinding? = null
    private var mIsFadeTransition = false
    private lateinit var mPrefs: SharedPreferences
    private lateinit var mCardStyleConfig: UiConfig.CardStyle
    private lateinit var mLocale: Locale
    private lateinit var mGeneralTypeface: Typeface
    private lateinit var mAlarmFont: Typeface
    private lateinit var mAlarmBoldTypeface: Typeface
    private var mIsVibrationEnabled = false
    private var mAccentStyle = 0
    private lateinit var mDisplayMetrics: DisplayMetrics
    private lateinit var mDataModel: DataModel
    private lateinit var mUiDataModel: UiDataModel
    private var mAlarm: Alarm? = null
    private var mOriginalAlarm: Alarm? = null
    private var mAlarmUpdateHandler: AlarmUpdateHandler? = null

    private var mDeleteAlarmAfterUseDrawableStart: Drawable? = null
    private var mDeleteAlarmAfterUseDrawableEnd: Drawable? = null

    private lateinit var mFormat12: CharSequence
    private lateinit var mFormat24: CharSequence
    private var mIs24HourFormat = false
    private lateinit var mMaterialTimePickerStyle: String
    private lateinit var mMaterialDatePickerStyle: String
    private var mFirstDayOfWeek = 0
    private var mIsNewAlarm = false
    private var mIsDeleted = false

    private var mActiveDialog: AlertDialog? = null
    private var mShowPauseAlarmNoteDialog = false
    private var mShowDeleteAlarmAfterUseNoteDialog = false
    private var mShowAutoSilenceNoteDialog = false
    private var mShowSnoozeNoteDialog = false
    private var mAutoSilenceDuration: String? = null

    private val mRingtonePickerLauncher: ActivityResultLauncher<Intent> = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val uri = IntentCompat.getParcelableExtra(result.data!!, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)

            mAlarm!!.alert = if (uri != null) uri else RingtoneUtils.RINGTONE_SILENT

            bindRingtone()
        }
    }

    private val mImagePickerLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != RESULT_OK) {
                return@registerForActivityResult
            }

            val intent = result.data
            val sourceUri = if (intent == null) null else intent.data
            if (sourceUri == null) {
                return@registerForActivityResult
            }

            val appContext = requireContext().applicationContext

            // Take persistent permission
            appContext.contentResolver.takePersistableUriPermission(sourceUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)

            val safeTitle = FileUtils.toSafeFileName(
                FILE_SPECIFIC_ALARM_BACKGROUND + "_" + mAlarm!!.id + "_" + System.currentTimeMillis()
            )
            val oldImagePath = mAlarm!!.backgroundImage

            AppExecutors.getBackgroundPool().execute {
                // Delete the old image if it exists
                FileUtils.clearFile(oldImagePath)

                // Copy the new image to the device's protected storage
                val copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle)

                // Save the new path
                if (copiedUri != null) {
                    mAlarm!!.backgroundImage = copiedUri.path
                }

                AppExecutors.getMainThread().post {
                    if (copiedUri != null) {
                        CustomToast.show(appContext, mAccentStyle, mGeneralTypeface, R.string.background_image_toast_message_selected)
                    } else {
                        CustomToast.show(appContext, mAccentStyle, mGeneralTypeface, R.string.image_message_error)
                    }

                    if (!isAdded || mBinding == null) {
                        return@post
                    }

                    if (copiedUri != null) {
                        bindAlarmBackgroundImage()
                        bindBlurIntensity()
                        updateFourthGroup()
                    }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mIsNewAlarm = requireArguments().getBoolean(ARG_IS_NEW_ALARM, false)

        mPrefs = getDefaultSharedPreferences(requireContext())
        mIsVibrationEnabled = SettingsDAO.isVibrationsEnabled(mPrefs)
        mIsFadeTransition = SettingsDAO.isFadeTransitionsEnabled(mPrefs)
        mGeneralTypeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(mPrefs)) ?: Typeface.DEFAULT
        mAlarmFont = ThemeUtils.loadFont(SettingsDAO.getAlarmFont(mPrefs)) ?: Typeface.DEFAULT
        mAlarmBoldTypeface = ThemeUtils.boldTypeface(SettingsDAO.getAlarmFont(mPrefs))

        mAccentStyle = ThemeUtils.getAccentStyle(requireContext(),
            SettingsDAO.isAutoNightAccentColorEnabled(mPrefs),
            SettingsDAO.getAccentColor(mPrefs),
            SettingsDAO.getNightAccentColor(mPrefs))

        mCardStyleConfig = UiConfig.CardStyle(
            SettingsDAO.isCardBackgroundDisplayed(mPrefs),
            SettingsDAO.isCardBorderDisplayed(mPrefs),
            SettingsDAO.getDarkMode(mPrefs) == AMOLED_DARK_MODE
        )

        mLocale = Utils.getLocaleFromContext(requireContext())
        mDataModel = DataModel.getDataModel()
        mUiDataModel = UiDataModel.getUiDataModel()
        mDisplayMetrics = resources.displayMetrics

        mDeleteAlarmAfterUseDrawableStart = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_clear)
        mDeleteAlarmAfterUseDrawableEnd = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_selector_checkbox)

        mFormat12 = ClockUtils.get12ModeFormat(false, 0.5f, mAlarmBoldTypeface, "sans-serif", Typeface.BOLD, false)
        mFormat24 = ClockUtils.get24ModeFormat(false, false)

        mMaterialTimePickerStyle = SettingsDAO.getMaterialTimePickerStyle(mPrefs)
        mMaterialDatePickerStyle = SettingsDAO.getMaterialDatePickerStyle(mPrefs)
        mFirstDayOfWeek = SettingsDAO.getFirstDayOfWeek(mPrefs)

        setupFragmentResultListeners()
    }

    override fun onStart() {
        super.onStart()

        val activity = requireActivity() as DeskClock
        val activityBinding: DeskClockBinding = activity.getDeskClockBinding()

        mAlarmUpdateHandler = AlarmUpdateHandler(
            requireContext(), mPrefs, mGeneralTypeface, null, activityBinding.contentView, mIsVibrationEnabled)
    }

    override fun onDestroyView() {
        mAlarmUpdateHandler = null

        mBinding = null

        super.onDestroyView()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as this dialog exists, save its state.
        if (mAlarm != null) {
            outState.putParcelable(ARG_ALARM, mAlarm)
        }

        outState.putBoolean(KEY_SHOW_PAUSE_ALARM_NOTE_DIALOG, mShowPauseAlarmNoteDialog)
        outState.putBoolean(KEY_SHOW_DELETE_ALARM_AFTER_USE_NOTE_DIALOG, mShowDeleteAlarmAfterUseNoteDialog)
        outState.putBoolean(KEY_SHOW_AUTO_SILENCE_NOTE_DIALOG, mShowAutoSilenceNoteDialog)
        outState.putString(KEY_AUTO_SILENCE_DURATION, mAutoSilenceDuration)
        outState.putBoolean(KEY_SHOW_SNOOZE_NOTE_DIALOG, mShowSnoozeNoteDialog)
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

            // Prevent the BottomSheet from moving when the keyboard opens (for example, when editing the alarm label).
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        }

        val bundleToUse = if (savedInstanceState != null) savedInstanceState else requireArguments()
        val alarmFromArguments = BundleCompat.getParcelable(bundleToUse, ARG_ALARM, Alarm::class.java)

        if (alarmFromArguments == null) {
            dismiss()
            return dialog
        }

        mOriginalAlarm = Alarm(alarmFromArguments)
        mAlarm = Alarm(alarmFromArguments)

        mBinding = AlarmEditBottomSheetBinding.inflate(layoutInflater)

        dialog.setContentView(mBinding!!.root)

        val behavior = dialog.behavior
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED)
        behavior.setSkipCollapsed(true)

        bindCustomDragHandleTooltip()

        if (savedInstanceState != null) {
            mShowPauseAlarmNoteDialog = savedInstanceState.getBoolean(KEY_SHOW_PAUSE_ALARM_NOTE_DIALOG)
            mShowDeleteAlarmAfterUseNoteDialog = savedInstanceState.getBoolean(KEY_SHOW_DELETE_ALARM_AFTER_USE_NOTE_DIALOG)
            mShowAutoSilenceNoteDialog = savedInstanceState.getBoolean(KEY_SHOW_AUTO_SILENCE_NOTE_DIALOG)
            mAutoSilenceDuration = savedInstanceState.getString(KEY_AUTO_SILENCE_DURATION)
            mShowSnoozeNoteDialog = savedInstanceState.getBoolean(KEY_SHOW_SNOOZE_NOTE_DIALOG)
        }

        ThemeUtils.applyFontToTextViews(mBinding!!.root, mGeneralTypeface)

        if (mAlarm!!.lock) {
            mBinding!!.alarmEditContentView.visibility = View.GONE
            mBinding!!.alarmButtonGroup.visibility = View.GONE

            mBinding!!.alarmLockView.visibility = View.VISIBLE
            mBinding!!.alarmLockButtonGroup.visibility = View.VISIBLE

            bindUnlockAlarm()
            bindLockDuplicateButton()
            bindLockPreviewButton()
        } else {
            mBinding!!.alarmLockView.visibility = View.GONE
            mBinding!!.alarmLockButtonGroup.visibility = View.GONE

            mBinding!!.alarmEditContentView.visibility = View.VISIBLE
            mBinding!!.alarmButtonGroup.visibility = View.VISIBLE

            bindAllAlarmSettings()
        }

        dialog.setOnShowListener { dialogInterface ->
            val d = dialogInterface as BottomSheetDialog
            val bottomSheetInternal = d.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)

            if (bottomSheetInternal != null) {
                bottomSheetInternal.elevation = dpToPx(12f, mDisplayMetrics)

                val parent = bottomSheetInternal.parent as View

                if (parent != null) {
                    val insets = ViewCompat.getRootWindowInsets(parent)
                    val topInset = if (insets != null)
                        insets.getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()).top
                    else
                        0
                    val availableHeight = parent.height - topInset
                    BottomSheetBehavior.from(bottomSheetInternal).setMaxHeight(availableHeight)
                }
            }
        }

        return dialog
    }

    override fun onResume() {
        super.onResume()

        val isSystem24Hour = mDataModel.is24HourFormat()

        if (mIs24HourFormat != isSystem24Hour) {
            mIs24HourFormat = mDataModel.is24HourFormat()
            mBinding!!.digitalClock.configure(mIs24HourFormat, mFormat12, mFormat24)
        }

        restoreMaterialTimePickerListener()
        restoreMaterialDatePickerListener()
        restoreMaterialDateRangePickerListener()

        if (mShowPauseAlarmNoteDialog && (mActiveDialog == null || !mActiveDialog!!.isShowing)) {
            showPauseAlarmNoteDialog()
        } else if (mShowDeleteAlarmAfterUseNoteDialog && (mActiveDialog == null || !mActiveDialog!!.isShowing)) {
            showDeleteAlarmAfterUseNoteDialog()
        } else if (mShowAutoSilenceNoteDialog && mAutoSilenceDuration != null && (mActiveDialog == null || !mActiveDialog!!.isShowing)) {
            showAutoSilenceNoteDialog(mAutoSilenceDuration!!)
        } else if (mShowSnoozeNoteDialog && (mActiveDialog == null || !mActiveDialog!!.isShowing)) {
            showSnoozeNoteDialog()
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        val activity = activity
        if (activity != null && !activity.isChangingConfigurations) {
            saveAlarmSettings()
        }

        // Prevent the search bar from collapsing by ignoring the automatic menu invalidation
        // triggered when the bottom sheet is dismissed.
        if (activity is DeskClock) {
            activity.setIgnoreNextMenuInvalidation(true)
        }

        if (mActiveDialog != null && mActiveDialog!!.isShowing) {
            mActiveDialog!!.dismiss()
            mActiveDialog = null
        }

        super.onDismiss(dialog)
    }

    private fun bindUnlockAlarm() {
        mBinding!!.unlockAlarmOnOff.background = ThemeUtils.cardBackground(requireContext(), mDisplayMetrics,
            mCardStyleConfig.isBackgroundDisplayed, mCardStyleConfig.isBorderDisplayed, mCardStyleConfig.isAmoledDarkMode)

        mBinding!!.unlockAlarmOnOff.isChecked = mAlarm!!.lock
        mBinding!!.unlockAlarmOnOff.setOnCheckedChangeListener(null)

        mBinding!!.unlockAlarmOnOff.setOnCheckedChangeListener { buttonView, isChecked ->
            if (!isChecked) {
                Utils.performHapticFeedback(buttonView, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                mAlarm!!.lock = false

                mBinding!!.alarmLockView.visibility = View.GONE
                mBinding!!.alarmLockButtonGroup.visibility = View.GONE

                mBinding!!.alarmEditContentView.visibility = View.VISIBLE
                mBinding!!.alarmButtonGroup.visibility = View.VISIBLE

                bindAllAlarmSettings()
            }
        }
    }

    private fun bindAllAlarmSettings() {
        bindClock()
        bindDaysOfWeekButtons()
        bindSelectedDate()
        bindPauseAlarm()
        bindTimeZone()
        bindFirstGroupSpace()
        bindLabel()
        bindCategory()
        bindRingtone()
        bindVibrator()
        bindVibrationPattern()
        bindFlash()
        bindDisableDND()
        bindDeleteAlarmAfterUse()
        bindAutoSilenceValue()
        bindSnoozeDurationValue()
        bindSnoozeDurationNote()
        bindMissedAlarmRepeatLimit()
        bindAlarmHardnessLevel()
        bindCrescendoDuration()
        bindAlarmVolume()
        bindAlarmTask()
        bindThirdGroupSpace()
        bindAlarmBackgroundImage()
        bindBlurIntensity()
        bindLockAlarm()
        bindDeleteButton()
        bindDuplicateButton()
        bindPreviewButton()
        bindSaveButton()

        updateAllGroupBackgrounds()
    }

    private fun bindCustomDragHandleTooltip() {
        val nativeText = mBinding!!.dragHandle.contentDescription
        val tooltipText = if (nativeText != null) nativeText.toString() else ""

        TooltipCompat.setTooltipText(mBinding!!.dragHandle, null)

        mBinding!!.dragHandle.setOnLongClickListener { v ->
            if (tooltipText.isNotEmpty()) {
                CustomTooltip.showBelow(v, mGeneralTypeface, mDisplayMetrics, tooltipText)
            }

            true
        }
    }

    private fun bindClock() {
        mIs24HourFormat = mDataModel.is24HourFormat()

        mBinding!!.digitalClock.configure(mIs24HourFormat, mFormat12, mFormat24)
        mBinding!!.digitalClock.background = ThemeUtils.pillRippleDrawable(requireContext(), mDisplayMetrics, Color.TRANSPARENT)
        mBinding!!.digitalClock.setTime(mAlarm!!.hour, mAlarm!!.minutes)
        mBinding!!.digitalClock.setTypeface(mAlarmBoldTypeface)

        mBinding!!.digitalClock.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_time, R.string.label_deskclock)

            if (mMaterialTimePickerStyle == SPINNER_TIME_PICKER_STYLE) {
                val fragment = SpinnerTimePickerDialogFragment.newInstance(mAlarm!!.hour, mAlarm!!.minutes)
                SpinnerTimePickerDialogFragment.show(childFragmentManager, fragment)
            } else {
                MaterialTimePickerDialogFragment.show(
                    requireContext(),
                    childFragmentManager,
                    TAG,
                    mAlarm!!.hour,
                    mAlarm!!.minutes,
                    mMaterialTimePickerStyle,
                    mAlarmFont,
                    mGeneralTypeface
                )
            }
        }

        mBinding!!.digitalClock.setOnLongClickListener {
            Events.sendAlarmEvent(R.string.action_set_delay, R.string.label_deskclock)

            val fragment = AlarmDelayPickerDialogFragment.newInstance(0, 0)
            AlarmDelayPickerDialogFragment.show(childFragmentManager, fragment)

            true
        }
    }

    private fun bindDaysOfWeekButtons() {
        val inflater = LayoutInflater.from(requireContext())
        val weekdays = SettingsDAO.getWeekdayOrder(mPrefs).getCalendarDays()

        mBinding!!.repeatDaysGroup.removeAllViews()

        val dayButtons = arrayOfNulls<MaterialButton>(7)

        for (i in 0..6) {
            val dayButton = inflater.inflate(R.layout.day_button, mBinding!!.repeatDaysGroup, false) as MaterialButton
            val weekday = weekdays[i]
            val longWeekday = mUiDataModel.getLongWeekday(weekday)

            dayButton.id = View.generateViewId()
            dayButton.setTypeface(mGeneralTypeface)
            dayButton.text = mUiDataModel.getShortWeekday(weekday)
            dayButton.contentDescription = longWeekday
            dayButton.setOnLongClickListener { v ->
                Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
                CustomTooltip.showAbove(
                    v, mGeneralTypeface, mDisplayMetrics, FormattedTextUtils.capitalizeFirstLetter(longWeekday, mLocale), false)
                true
            }

            mBinding!!.repeatDaysGroup.addView(dayButton)
            dayButtons[i] = dayButton

            val isChecked = mAlarm!!.daysOfWeek!!.isBitOn(weekday)

            if (isChecked) {
                mBinding!!.repeatDaysGroup.check(dayButton.id)
            }

            updateDaysOfWeekButtonVisuals(dayButtons[i]!!, isChecked)
        }

        mBinding!!.repeatDaysGroup.addOnButtonCheckedListener { group, checkedId, isChecked ->
            for (i in dayButtons.indices) {
                if (dayButtons[i]!!.id == checkedId) {
                    Utils.performHapticFeedback(dayButtons[i], mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                    val weekday = weekdays[i]
                    mAlarm!!.daysOfWeek = mAlarm!!.daysOfWeek!!.setBit(weekday, isChecked)
                    updateDaysOfWeekButtonVisuals(dayButtons[i]!!, isChecked)

                    if (!mAlarm!!.daysOfWeek!!.isRepeating()) {
                        mAlarm!!.pauseStartDate = 0
                        mAlarm!!.pauseEndDate = 0
                    }

                    if (mAlarm!!.daysOfWeek!!.getBits() == mOriginalAlarm!!.daysOfWeek!!.getBits()) {
                        // If the user has set the days exactly as they were originally, restore the original date to undo the change
                        // when saving the alarm.
                        mAlarm!!.year = mOriginalAlarm!!.year
                        mAlarm!!.month = mOriginalAlarm!!.month
                        mAlarm!!.day = mOriginalAlarm!!.day
                    } else {
                        // Otherwise, set the date to today.
                        val now = Calendar.getInstance(mAlarm!!.getTimeZone())
                        mAlarm!!.year = now.get(Calendar.YEAR)
                        mAlarm!!.month = now.get(Calendar.MONTH)
                        mAlarm!!.day = now.get(Calendar.DAY_OF_MONTH)
                    }

                    bindSelectedDate()
                    bindPauseAlarm()
                    bindDeleteAlarmAfterUse()
                    bindSnoozeDurationNote()
                    break
                }
            }
        }
    }

    private fun bindSelectedDate() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_SCHEDULE_ALARM)) {
            mBinding!!.scheduleAlarmLayout.visibility = GONE
            mBinding!!.scheduleAlarmLayout.setOnClickListener(null)
            mBinding!!.cancelScheduledAlarm.setOnClickListener(null)
            return
        }

        val openCalendarText = R.string.schedule_alarm_title

        mBinding!!.scheduleAlarmLayout.setOnClickListener {
            DatePickerDialogFragment.show(
                childFragmentManager,
                mAlarm!!,
                mMaterialDatePickerStyle,
                mFirstDayOfWeek,
                mGeneralTypeface
            ) { year, month, day -> applyDate(year, month, day) }
        }

        if (mAlarm!!.daysOfWeek!!.isRepeating()) {
            clearSelectedDate(openCalendarText)
        } else if (mAlarm!!.isSpecifiedDate()) {
            if (mAlarm!!.isDateInThePast()) {
                clearSelectedDate(openCalendarText)
            } else {
                mBinding!!.scheduleAlarm.text = AlarmUtils.formatAlarmDate(requireContext(), mAlarm!!)

                mBinding!!.cancelScheduledAlarm.setOnClickListener {
                    val now = Calendar.getInstance(mAlarm!!.getTimeZone())
                    mAlarm!!.year = now.get(Calendar.YEAR)
                    mAlarm!!.month = now.get(Calendar.MONTH)
                    mAlarm!!.day = now.get(Calendar.DAY_OF_MONTH)

                    bindSelectedDate()
                }
                mBinding!!.cancelScheduledAlarm.visibility = VISIBLE
            }
        } else {
            clearSelectedDate(openCalendarText)
        }

        mBinding!!.scheduleAlarmLayout.visibility = VISIBLE
    }

    private fun bindPauseAlarm() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_PAUSE_ALARM)) {
            mBinding!!.pauseAlarmLayout.visibility = GONE
            mBinding!!.pauseAlarmLayout.setOnClickListener(null)
            mBinding!!.cancelPauseAlarm.setOnClickListener(null)
            mBinding!!.pauseAlarmNote.setOnClickListener(null)
            mBinding!!.pauseAlarmNote.setOnLongClickListener(null)
            return
        }

        val isRepeating = mAlarm!!.daysOfWeek!!.isRepeating()

        mBinding!!.pauseAlarmLayout.isEnabled = isRepeating
        mBinding!!.pauseAlarm.isEnabled = isRepeating

        mAlarm!!.clearPauseIfExpired()

        if (isRepeating && mAlarm!!.isPauseSet()) {
            val dateRangeStr = AlarmUtils.formatPauseDateRange(requireContext(), mAlarm!!.pauseStartDate, mAlarm!!.pauseEndDate)

            mBinding!!.pauseAlarm.text = getString(R.string.pause_alarm_range, dateRangeStr)

            mBinding!!.cancelPauseAlarm.visibility = View.VISIBLE
        } else {
            mBinding!!.pauseAlarm.setText(R.string.pause_alarm_title)

            mBinding!!.cancelPauseAlarm.visibility = View.GONE
        }

        val showMaterialDateRangePicker = View.OnClickListener {
            DatePickerDialogFragment.showMaterialDateRangePicker(
                childFragmentManager,
                mAlarm!!,
                mFirstDayOfWeek,
                mGeneralTypeface
            ) { start, end ->
                mAlarm!!.pauseStartDate = start
                mAlarm!!.pauseEndDate = end
                bindPauseAlarm()
            }
        }

        val resetPauseDate = View.OnClickListener {
            mAlarm!!.pauseStartDate = 0
            mAlarm!!.pauseEndDate = 0
            bindPauseAlarm()
        }

        mBinding!!.pauseAlarmLayout.setOnClickListener(if (isRepeating) showMaterialDateRangePicker else null)

        mBinding!!.cancelPauseAlarm.setOnClickListener(if (isRepeating) resetPauseDate else null)

        val isNoteHidden = mPrefs.getBoolean(KEY_PAUSE_ALARM_NOTE_HIDDEN, false)
        val showNoteIcon = !isRepeating && !isNoteHidden

        mBinding!!.pauseAlarmNote.visibility = if (showNoteIcon) VISIBLE else GONE
        mBinding!!.pauseAlarmNote.setOnClickListener(if (showNoteIcon) View.OnClickListener { showPauseAlarmNoteDialog() } else null)
        mBinding!!.pauseAlarmNote.setOnLongClickListener(if (showNoteIcon) View.OnLongClickListener { v -> showInfoTooltip(v) } else null)

        mBinding!!.pauseAlarmLayout.visibility = VISIBLE
    }

    private fun bindTimeZone() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_TIME_ZONE)) {
            mBinding!!.timezoneLayout.visibility = GONE
            mBinding!!.timezoneLayout.setOnClickListener(null)
            return
        }

        if (TextUtils.isEmpty(mAlarm!!.timeZone)) {
            mBinding!!.timezoneValue.setText(R.string.label_default)
        } else {
            val currentTime = System.currentTimeMillis()
            val isFlagEnabled = SettingsDAO.isCityFlagEnabled(mPrefs)

            val timeZones = SettingsDAO.getTimeZones(requireContext(), currentTime, isFlagEnabled)
            val displayName = timeZones.getTimeZoneName(mAlarm!!.timeZone)

            mBinding!!.timezoneValue.text = displayName ?: mAlarm!!.timeZone
        }

        mBinding!!.timezoneLayout.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_timezone, R.string.label_deskclock)

            val fragment = TimeZoneDialogFragment.newInstance(mAlarm!!.timeZone)
            TimeZoneDialogFragment.show(childFragmentManager, fragment)
        }

        mBinding!!.timezoneLayout.visibility = VISIBLE
    }

    private fun bindFirstGroupSpace() {
        if (mBinding!!.scheduleAlarmLayout.visibility == VISIBLE ||
            mBinding!!.pauseAlarmLayout.visibility == VISIBLE ||
            mBinding!!.timezoneLayout.visibility == VISIBLE
        ) {
            mBinding!!.firstGroupSpace.visibility = VISIBLE
        } else {
            mBinding!!.firstGroupSpace.visibility = GONE
        }
    }

    private fun bindLabel() {
        val alarmLabelIsEmpty = mAlarm!!.label == null || mAlarm!!.label!!.isEmpty()

        mBinding!!.editLabel.text = if (alarmLabelIsEmpty) getString(R.string.add_label) else mAlarm!!.label

        mBinding!!.editLabel.contentDescription = if (alarmLabelIsEmpty)
            getString(R.string.no_label_specified)
        else
            getString(R.string.label_description) + " " + mAlarm!!.label

        mBinding!!.editLabel.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_label, R.string.label_deskclock)

            val fragment = LabelDialogFragment.newInstance(mAlarm!!.label!!, mAlarm!!.syncByLabel)
            LabelDialogFragment.show(childFragmentManager, fragment)
        }
    }

    private fun bindCategory() {
        if (!SettingsDAO.areAlarmsSortedByCategory(mPrefs)) {
            mBinding!!.alarmCategoryLayout.visibility = GONE
            mBinding!!.alarmCategoryLayout.setOnClickListener(null)
            return
        }

        val appContext = requireContext().applicationContext
        val cr = appContext.contentResolver

        AppExecutors.getDiskIO().execute {
            var hasCustomCategories = false

            cr.query(
                ClockContract.CategoryColumns.CONTENT_URI,
                arrayOf(BaseColumns._ID),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.count > 0) {
                    hasCustomCategories = true
                }
            }

            val isCategorySelectable = hasCustomCategories

            AppExecutors.getMainThread().post {
                if (mBinding == null || !isAdded) {
                    return@post
                }

                if (isCategorySelectable) {
                    updateCategoryText(appContext, cr, mAlarm!!.categoryIds)

                    mBinding!!.alarmCategoryLayout.setOnClickListener {
                        Events.sendAlarmEvent(R.string.action_set_category, R.string.label_deskclock)

                        val fragment = AlarmCategoryDialogFragment.newInstance(mAlarm!!.categoryIds!!)
                        AlarmCategoryDialogFragment.show(childFragmentManager, fragment)
                    }

                    mBinding!!.alarmCategoryLayout.visibility = VISIBLE
                } else {
                    mBinding!!.alarmCategoryLayout.visibility = GONE
                    mBinding!!.alarmCategoryLayout.setOnClickListener(null)

                    mAlarm!!.categoryIds = longArrayOf(Alarm.DEFAULT_CATEGORY_ID)
                }
            }
        }
    }

    private fun bindRingtone() {
        val title = DataModel.getDataModel().getRingtoneTitle(mAlarm!!.alert!!)
        mBinding!!.chooseRingtone.text = title

        val description = getString(R.string.ringtone_description)
        mBinding!!.chooseRingtone.contentDescription = description + " " + title

        val iconRingtone: Drawable?
        if (RingtoneUtils.RINGTONE_SILENT == mAlarm!!.alert) {
            iconRingtone = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_ringtone_silent)
        } else if (RingtoneUtils.isRandomRingtone(mAlarm!!.alert!!) || RingtoneUtils.isRandomCustomRingtone(mAlarm!!.alert!!)) {
            iconRingtone = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_random)
        } else {
            iconRingtone = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_ringtone)
        }

        mBinding!!.chooseRingtone.setCompoundDrawablesRelativeWithIntrinsicBounds(iconRingtone, null, null, null)

        mBinding!!.chooseRingtone.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_ringtone, R.string.label_deskclock)
            val intent = RingtonePickerActivity.createAlarmRingtonePickerIntent(requireContext(), mAlarm!!)
            mRingtonePickerLauncher.launch(intent)
        }
    }

    private fun bindVibrator() {
        if (!DeviceUtils.hasVibrator(requireContext()) || !SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_ALARM_VIBRATE)) {
            mBinding!!.vibrateOnOff.visibility = GONE
            mBinding!!.vibrateOnOff.setOnCheckedChangeListener(null)
            mBinding!!.vibrationPatternLayout.visibility = GONE
            mBinding!!.vibrationPatternLayout.setOnClickListener(null)
            return
        }

        mBinding!!.vibrateOnOff.setOnCheckedChangeListener(null)
        mBinding!!.vibrateOnOff.isChecked = mAlarm!!.vibrate

        mBinding!!.vibrateOnOff.setOnCheckedChangeListener { buttonView, isChecked ->
            Events.sendAlarmEvent(R.string.action_toggle_vibrate, R.string.label_deskclock)
            mAlarm!!.vibrate = isChecked
            bindVibrationPattern()
            updateSecondGroup()
            if (isChecked) {
                Utils.setVibrationTime(requireContext(), mIsVibrationEnabled, 300)
            }
        }

        mBinding!!.vibrateOnOff.visibility = VISIBLE
    }

    private fun bindVibrationPattern() {
        if (!mAlarm!!.vibrate || !SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_VIBRATION_PATTERN)) {
            mBinding!!.vibrationPatternLayout.visibility = GONE
            mBinding!!.vibrationPatternLayout.setOnClickListener(null)
            return
        }

        val vibrationPatternText = mAlarm!!.vibrationPattern
        when (vibrationPatternText) {
            VIBRATION_PATTERN_SOFT -> mBinding!!.vibrationPatternValue.setText(R.string.vibration_pattern_soft)
            VIBRATION_PATTERN_STRONG -> mBinding!!.vibrationPatternValue.setText(R.string.vibration_pattern_strong)
            VIBRATION_PATTERN_HEARTBEAT -> mBinding!!.vibrationPatternValue.setText(R.string.vibration_pattern_heartbeat)
            VIBRATION_PATTERN_ESCALATING -> mBinding!!.vibrationPatternValue.setText(R.string.vibration_pattern_escalating)
            VIBRATION_PATTERN_TICK_TOCK -> mBinding!!.vibrationPatternValue.setText(R.string.vibration_pattern_tick_tock)
            else -> mBinding!!.vibrationPatternValue.setText(R.string.label_default)
        }

        mBinding!!.vibrationPatternLayout.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_vibration_pattern, R.string.label_deskclock)

            val fragment = VibrationPatternDialogFragment.newInstance(mAlarm!!.vibrationPattern!!)
            VibrationPatternDialogFragment.show(childFragmentManager, fragment)
        }

        mBinding!!.vibrationPatternLayout.visibility = VISIBLE
    }

    private fun bindFlash() {
        if (!DeviceUtils.hasBackFlash(requireContext()) || !SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_ALARM_FLASH)) {
            mBinding!!.flashOnOff.visibility = GONE
            mBinding!!.flashOnOff.setOnCheckedChangeListener(null)
            return
        }

        mBinding!!.flashOnOff.setOnCheckedChangeListener(null)
        mBinding!!.flashOnOff.isChecked = mAlarm!!.flash
        mBinding!!.flashOnOff.setOnCheckedChangeListener { buttonView, isChecked ->
            Utils.performHapticFeedback(buttonView, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            Events.sendAlarmEvent(R.string.action_toggle_flash, R.string.label_deskclock)
            mAlarm!!.flash = isChecked
        }

        mBinding!!.flashOnOff.visibility = VISIBLE
    }

    private fun bindDeleteAlarmAfterUse() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_DELETE_OCCASIONAL_ALARM)) {
            mBinding!!.deleteAlarmAfterUseLayout.visibility = GONE
            mBinding!!.deleteAlarmAfterUse.setOnCheckedChangeListener(null)
            mBinding!!.deleteAlarmAfterUseNote.setOnClickListener(null)
            mBinding!!.deleteAlarmAfterUseNote.setOnLongClickListener(null)
            return
        }

        val isRepeating = mAlarm!!.daysOfWeek!!.isRepeating()
        val isNoteHidden = mPrefs.getBoolean(KEY_DELETE_ALARM_AFTER_USE_NOTE_HIDDEN, false)
        val showNoteIcon = isRepeating && !isNoteHidden

        mBinding!!.deleteAlarmAfterUseNote.visibility = if (showNoteIcon) VISIBLE else GONE
        mBinding!!.deleteAlarmAfterUseNote.setOnClickListener(if (showNoteIcon) View.OnClickListener { showDeleteAlarmAfterUseNoteDialog() } else null)
        mBinding!!.deleteAlarmAfterUseNote.setOnLongClickListener(if (showNoteIcon) View.OnLongClickListener { v -> showInfoTooltip(v) } else null)

        mBinding!!.deleteAlarmAfterUse.setCompoundDrawablesRelativeWithIntrinsicBounds(
            mDeleteAlarmAfterUseDrawableStart,
            null,
            if (showNoteIcon) null else mDeleteAlarmAfterUseDrawableEnd,
            null
        )

        mBinding!!.deleteAlarmAfterUseLayout.isEnabled = !isRepeating
        mBinding!!.deleteAlarmAfterUse.isEnabled = !isRepeating

        mBinding!!.deleteAlarmAfterUseLayout.setOnClickListener { mBinding!!.deleteAlarmAfterUse.toggle() }

        mBinding!!.deleteAlarmAfterUse.setOnCheckedChangeListener(null)
        mBinding!!.deleteAlarmAfterUse.isChecked = !isRepeating && mAlarm!!.deleteAfterUse

        mBinding!!.deleteAlarmAfterUse.setOnCheckedChangeListener { buttonView, isChecked ->
            Utils.performHapticFeedback(buttonView, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            mAlarm!!.deleteAfterUse = isChecked
        }

        mBinding!!.deleteAlarmAfterUseLayout.visibility = VISIBLE
    }

    private fun bindDisableDND() {
        if (!PermissionUtils.isDNDPermissionEnabled(requireContext()) ||
            !SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_DISABLE_DND)
        ) {
            mBinding!!.dndOnOff.visibility = GONE
            mBinding!!.dndOnOff.setOnCheckedChangeListener(null)
            return
        }

        mBinding!!.dndOnOff.setOnCheckedChangeListener(null)
        mBinding!!.dndOnOff.isChecked = mAlarm!!.disableDND
        mBinding!!.dndOnOff.setOnCheckedChangeListener { buttonView, isChecked ->
            Utils.performHapticFeedback(buttonView, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            Events.sendAlarmEvent(R.string.action_toggle_dnd, R.string.label_deskclock)
            mAlarm!!.disableDND = isChecked
        }

        mBinding!!.dndOnOff.visibility = VISIBLE
    }

    private fun bindAutoSilenceValue() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_AUTO_SILENCE)) {
            mBinding!!.autoSilenceDurationLayout.visibility = GONE
            mBinding!!.autoSilenceDurationLayout.setOnClickListener(null)
            mBinding!!.autoSilenceNote.setOnClickListener(null)
            mBinding!!.autoSilenceNote.setOnLongClickListener(null)
            return
        }

        val autoSilenceDuration = mAlarm!!.autoSilenceDuration
        val hasMathMission = mAlarm!!.mathHardnessLevel != DEFAULT_MATH_HARDNESS_LEVEL

        mBinding!!.autoSilenceDurationLayout.isEnabled = !hasMathMission
        mBinding!!.autoSilenceDurationTitle.isEnabled = !hasMathMission
        mBinding!!.autoSilenceDurationValue.isEnabled = !hasMathMission

        val isNoteHidden = mPrefs.getBoolean(KEY_AUTO_SILENCE_NOTE_HIDDEN, false)
        val showNoteIcon = hasMathMission && !isNoteHidden

        mBinding!!.autoSilenceDurationValue.visibility = if (showNoteIcon) GONE else VISIBLE
        mBinding!!.autoSilenceNote.visibility = if (showNoteIcon) VISIBLE else GONE

        if (hasMathMission) {
            val noteText: String

            if (autoSilenceDuration == TIMEOUT_NEVER) {
                noteText = getString(R.string.label_never)
            } else {
                val m = Math.max(Math.max(autoSilenceDuration, 0), DEFAULT_AUTO_SILENCE_DURATION) / 60
                noteText = resources.getQuantityString(R.plurals.minutes_short, m, m)
            }

            mBinding!!.autoSilenceNote.setOnClickListener(if (showNoteIcon) View.OnClickListener { showAutoSilenceNoteDialog(noteText) } else null)
            mBinding!!.autoSilenceNote.setOnLongClickListener(if (showNoteIcon) View.OnLongClickListener { v -> showInfoTooltip(v) } else null)

            if (!showNoteIcon) {
                mBinding!!.autoSilenceDurationValue.text = noteText
            }

            mBinding!!.autoSilenceDurationLayout.setOnClickListener(null)
        } else {
            mBinding!!.autoSilenceDurationValue.text = Utils.formatAutoSilenceDurationText(requireContext(), autoSilenceDuration)
            mBinding!!.autoSilenceNote.setOnClickListener(null)
            mBinding!!.autoSilenceNote.setOnLongClickListener(null)

            mBinding!!.autoSilenceDurationLayout.setOnClickListener {
                Events.sendAlarmEvent(R.string.action_set_auto_silence_duration, R.string.label_deskclock)

                val fragment = AutoSilenceDurationDialogFragment.newInstance(mAlarm!!.autoSilenceDuration)

                AutoSilenceDurationDialogFragment.show(childFragmentManager, fragment)
            }
        }

        mBinding!!.autoSilenceDurationLayout.visibility = VISIBLE
    }

    private fun bindSnoozeDurationValue() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_SNOOZE_DURATION)) {
            mBinding!!.snoozeDurationLayout.visibility = GONE
            mBinding!!.snoozeDurationLayout.setOnClickListener(null)
            return
        }

        val snoozeDuration = mAlarm!!.snoozeDuration

        mBinding!!.snoozeDurationValue.text = if (snoozeDuration == ALARM_SNOOZE_DURATION_DISABLED)
            getString(R.string.snooze_duration_none)
        else
            AlarmUtils.getSnoozeText(requireContext(), snoozeDuration, true)

        mBinding!!.snoozeDurationLayout.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_snooze_duration, R.string.label_deskclock)

            val fragment = AlarmSnoozeDurationDialogFragment.newInstance(mAlarm!!.snoozeDuration)
            AlarmSnoozeDurationDialogFragment.show(childFragmentManager, fragment)
        }

        mBinding!!.snoozeDurationLayout.visibility = VISIBLE
    }

    private fun bindSnoozeDurationNote() {
        if (mPrefs.getBoolean(KEY_SNOOZE_WARNING_HIDDEN, false)) {
            mBinding!!.snoozeDurationNote.visibility = GONE
            mBinding!!.snoozeDurationNote.setOnClickListener(null)
            mBinding!!.snoozeDurationNote.setOnLongClickListener(null)
            return
        }

        if (!mAlarm!!.daysOfWeek!!.isRepeating() || mAlarm!!.snoozeDuration < 1440) {
            mBinding!!.snoozeDurationNote.visibility = GONE
            mBinding!!.snoozeDurationNote.setOnClickListener(null)
            mBinding!!.snoozeDurationNote.setOnLongClickListener(null)
            return
        }

        mBinding!!.snoozeDurationNote.setOnClickListener { showSnoozeNoteDialog() }
        mBinding!!.snoozeDurationNote.setOnLongClickListener { v -> showInfoTooltip(v) }
        mBinding!!.snoozeDurationNote.visibility = VISIBLE
    }

    private fun bindMissedAlarmRepeatLimit() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_MISSED_ALARM_REPEAT_LIMIT) ||
            mAlarm!!.autoSilenceDuration == TIMEOUT_NEVER ||
            mAlarm!!.snoozeDuration == ALARM_SNOOZE_DURATION_DISABLED
        ) {
            mBinding!!.missedAlarmRepeatLimitLayout.visibility = GONE
            mBinding!!.missedAlarmRepeatLimitLayout.setOnClickListener(null)
            return
        }

        val missedAlarmRepeatLimit = mAlarm!!.missedAlarmRepeatLimit

        when (missedAlarmRepeatLimit) {
            0 -> mBinding!!.missedAlarmRepeatLimitValue.setText(R.string.label_never)
            1 -> mBinding!!.missedAlarmRepeatLimitValue.setText(R.string.missed_alarm_repeat_limit_1_time)
            3 -> mBinding!!.missedAlarmRepeatLimitValue.setText(R.string.missed_alarm_repeat_limit_3_times)
            5 -> mBinding!!.missedAlarmRepeatLimitValue.setText(R.string.missed_alarm_repeat_limit_5_times)
            10 -> mBinding!!.missedAlarmRepeatLimitValue.setText(R.string.missed_alarm_repeat_limit_10_times)
            else -> mBinding!!.missedAlarmRepeatLimitValue.setText(R.string.label_indefinitely)
        }

        mBinding!!.missedAlarmRepeatLimitLayout.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_missed_alarm_repeat_limit, R.string.label_deskclock)

            val fragment = AlarmMissedRepeatLimitDialogFragment.newInstance(mAlarm!!.missedAlarmRepeatLimit)

            AlarmMissedRepeatLimitDialogFragment.show(childFragmentManager, fragment)
        }

        mBinding!!.missedAlarmRepeatLimitLayout.visibility = VISIBLE
    }

    private fun bindAlarmHardnessLevel() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_MATH_HARDNESS_LEVEL)) {
            mBinding!!.mathHardnessLevelLayout.visibility = GONE
            mBinding!!.mathHardnessLevelLayout.setOnClickListener(null)
            return
        }

        val mathHardnessLevelText = mAlarm!!.mathHardnessLevel
        when (mathHardnessLevelText) {
            MATH_HARDNESS_LEVEL_EASY -> mBinding!!.mathHardnessLevelValue.setText(R.string.math_hardness_level_easy)
            MATH_HARDNESS_LEVEL_NORMAL -> mBinding!!.mathHardnessLevelValue.setText(R.string.math_hardness_level_normal)
            MATH_HARDNESS_LEVEL_HARD -> mBinding!!.mathHardnessLevelValue.setText(R.string.math_hardness_level_hard)
            else -> mBinding!!.mathHardnessLevelValue.setText(R.string.label_off)
        }

        mBinding!!.mathHardnessLevelLayout.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_math_hardness_level, R.string.label_deskclock)

            val fragment = AlarmMathHardnessLevelDialogFragment.newInstance(mAlarm!!.mathHardnessLevel!!)
            AlarmMathHardnessLevelDialogFragment.show(childFragmentManager, fragment)
        }

        mBinding!!.mathHardnessLevelLayout.visibility = VISIBLE
    }

    private fun bindCrescendoDuration() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_CRESCENDO_DURATION)) {
            mBinding!!.crescendoDurationLayout.visibility = GONE
            mBinding!!.crescendoDurationLayout.setOnClickListener(null)
            return
        }

        val crescendoDuration = mAlarm!!.crescendoDuration

        mBinding!!.crescendoDurationValue.text = Utils.formatCrescendoDurationText(requireContext(), crescendoDuration)

        mBinding!!.crescendoDurationLayout.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_crescendo_duration, R.string.label_deskclock)

            val fragment = VolumeCrescendoDurationDialogFragment.newInstance(mAlarm!!.crescendoDuration)

            VolumeCrescendoDurationDialogFragment.show(childFragmentManager, fragment)
        }

        mBinding!!.crescendoDurationLayout.visibility = VISIBLE
    }

    private fun bindAlarmVolume() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_VOLUME)) {
            mBinding!!.alarmVolumeLayout.visibility = GONE
            mBinding!!.alarmVolumeLayout.setOnClickListener(null)
            return
        }

        val audioManager = requireContext().applicationContext.getSystemService(AudioManager::class.java)
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val currentVolume = Math.min(mAlarm!!.alarmVolume, maxVolume)

        val volumePercent = (currentVolume.toFloat() / maxVolume * 100).toInt()
        val formatted = String.format(mLocale, "%d%%", volumePercent)
        mBinding!!.alarmVolumeValue.text = formatted

        val icon = AppCompatResources.getDrawable(requireContext(), if (volumePercent < 50)
            R.drawable.ic_volume_down
        else
            R.drawable.ic_volume_up)

        if (icon != null) {
            mBinding!!.alarmVolumeTitle.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null)
        }

        mBinding!!.alarmVolumeLayout.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_alarm_volume, R.string.label_deskclock)

            val fragment = AlarmVolumeDialogFragment.newInstance(mAlarm!!.alarmVolume, mAlarm!!.alert)
            AlarmVolumeDialogFragment.show(childFragmentManager, fragment)
        }

        mBinding!!.alarmVolumeLayout.visibility = VISIBLE
    }

    private fun bindAlarmTask() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_TASK)) {
            mBinding!!.taskLayout.visibility = GONE
            mBinding!!.taskLayout.setOnClickListener(null)
            return
        }

        if (!TextUtils.isEmpty(mAlarm!!.taskName)) {
            mBinding!!.taskValue.text = mAlarm!!.taskName
        } else if (!TextUtils.isEmpty(mAlarm!!.taskUrl)) {
            mBinding!!.taskValue.text = mAlarm!!.taskUrl
        } else {
            mBinding!!.taskValue.setText(R.string.label_off)
        }

        mBinding!!.taskLayout.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_alarm_task, R.string.label_deskclock)

            val fragment = AlarmTaskDialogFragment.newInstance(mAlarm!!.taskName!!, mAlarm!!.taskUrl!!)
            AlarmTaskDialogFragment.show(childFragmentManager, fragment)
        }

        mBinding!!.taskLayout.visibility = VISIBLE
    }

    private fun bindThirdGroupSpace() {
        if (mBinding!!.autoSilenceDurationLayout.visibility == VISIBLE ||
            mBinding!!.snoozeDurationLayout.visibility == VISIBLE ||
            mBinding!!.missedAlarmRepeatLimitLayout.visibility == VISIBLE ||
            mBinding!!.mathHardnessLevelLayout.visibility == VISIBLE ||
            mBinding!!.crescendoDurationLayout.visibility == VISIBLE ||
            mBinding!!.alarmVolumeLayout.visibility == VISIBLE ||
            mBinding!!.taskLayout.visibility == VISIBLE
        ) {
            mBinding!!.thirdGroupSpace.visibility = VISIBLE
        } else {
            mBinding!!.thirdGroupSpace.visibility = GONE
        }
    }

    private fun bindAlarmBackgroundImage() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_BACKGROUND_IMAGE)) {
            mBinding!!.alarmBackgroundImageLayout.visibility = GONE
            mBinding!!.alarmBackgroundImageLayout.setOnClickListener(null)
            mBinding!!.alarmBackgroundImageButton.setOnClickListener(null)
            return
        }

        mBinding!!.alarmBackgroundImageLayout.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_background_image, R.string.label_deskclock)
            FileUtils.selectFile(mImagePickerLauncher, false)
        }

        mBinding!!.alarmBackgroundImageLayout.visibility = VISIBLE

        if (TextUtils.isEmpty(mAlarm!!.backgroundImage)) {
            mBinding!!.alarmBackgroundImageButton.visibility = GONE
            mBinding!!.alarmBackgroundImageButton.setOnClickListener(null)
        } else {
            mBinding!!.alarmBackgroundImageButton.setOnClickListener { v ->
                Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                val appContext = requireContext().applicationContext
                val style = mAccentStyle
                val font = mGeneralTypeface

                FileUtils.deleteCustomFile(appContext, style, font, mAlarm!!.backgroundImage!!, false)
                mAlarm!!.backgroundImage = DEFAULT_ALARM_BACKGROUND_IMAGE
                bindAlarmBackgroundImage()
                bindBlurIntensity()
                updateFourthGroup()
            }

            mBinding!!.alarmBackgroundImageButton.visibility = VISIBLE
        }
    }

    private fun bindBlurIntensity() {
        val hasGlobalImage = !TextUtils.isEmpty(SettingsDAO.getAlarmBackgroundImage(mPrefs))
        val hasSpecificImage = !TextUtils.isEmpty(mAlarm!!.backgroundImage)

        if (SdkUtils.isBeforeAndroid12() ||
            !SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_BACKGROUND_IMAGE) ||
            (!hasGlobalImage && !hasSpecificImage)
        ) {
            mBinding!!.alarmBlurIntensityLayout.visibility = GONE
            mBinding!!.alarmBlurIntensityLayout.setOnClickListener(null)
            return
        }

        val blurIntensity = mAlarm!!.blurIntensity

        if (blurIntensity == DEFAULT_BLUR_INTENSITY) {
            mBinding!!.alarmBlurIntensityValue.setText(R.string.label_none)
        } else {
            mBinding!!.alarmBlurIntensityValue.text = java.lang.String.valueOf(blurIntensity)
        }

        val icon = AppCompatResources.getDrawable(requireContext(), if (blurIntensity == DEFAULT_BLUR_INTENSITY)
            R.drawable.ic_blur_off
        else if (blurIntensity < 50)
            R.drawable.ic_blur_decrease
        else
            R.drawable.ic_blur_increase
        )

        if (icon != null) {
            mBinding!!.alarmBlurIntensityTitle.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null)
        }

        mBinding!!.alarmBlurIntensityLayout.setOnClickListener {
            Events.sendAlarmEvent(R.string.action_set_blur_intensity, R.string.label_deskclock)

            val fragment = BlurIntensityDialogFragment.newInstance(mAlarm!!.blurIntensity)
            BlurIntensityDialogFragment.show(childFragmentManager, fragment)
        }

        mBinding!!.alarmBlurIntensityLayout.visibility = VISIBLE
    }

    private fun bindLockAlarm() {
        if (!SettingsDAO.getAlarmFeaturesToDisplay(mPrefs).contains(VISIBLE_LOCK)) {
            mBinding!!.lockAlarmOnOff.visibility = GONE
            mBinding!!.lockAlarmOnOff.setOnCheckedChangeListener(null)
            return
        }

        mBinding!!.lockAlarmOnOff.isChecked = mAlarm!!.lock
        mBinding!!.lockAlarmOnOff.setOnCheckedChangeListener(null)

        mBinding!!.lockAlarmOnOff.setOnCheckedChangeListener { buttonView, isChecked ->
            Utils.performHapticFeedback(buttonView, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            mAlarm!!.lock = isChecked
        }

        mBinding!!.lockAlarmOnOff.visibility = VISIBLE
    }

    private fun bindDeleteButton() {
        mBinding!!.deleteButton.setOnClickListener { v ->
            Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            mIsDeleted = true
            Events.sendAlarmEvent(R.string.action_delete, R.string.label_deskclock)
            mAlarmUpdateHandler!!.asyncDeleteAlarm(mAlarm)
            dismiss()
        }

        mBinding!!.deleteButton.setOnLongClickListener { v ->
            CustomTooltip.showAbove(v, mGeneralTypeface, mDisplayMetrics, getString(R.string.delete), false)
            true
        }
    }

    private fun bindDuplicateButton() {
        duplicateAlarm(mBinding!!.duplicateButton)
    }

    private fun bindLockDuplicateButton() {
        duplicateAlarm(mBinding!!.lockDuplicateButton)
    }

    private fun bindPreviewButton() {
        previewAlarm(mBinding!!.previewButton)
    }

    private fun bindLockPreviewButton() {
        previewAlarm(mBinding!!.lockPreviewButton)
    }

    private fun bindSaveButton() {
        mBinding!!.saveButton.setOnClickListener { v ->
            Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            Events.sendAlarmEvent(R.string.action_save, R.string.label_deskclock)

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

    private fun setupFragmentResultListeners() {
        val childFragmentManager = childFragmentManager

        childFragmentManager.setFragmentResultListener(MaterialTimePickerDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                val h = bundle.getInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_HOURS)
                val m = bundle.getInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_MINUTES)
                applyTime(h, m, false)
            })

        childFragmentManager.setFragmentResultListener(SpinnerTimePickerDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                val h = bundle.getInt(SpinnerTimePickerDialogFragment.BUNDLE_KEY_HOURS)
                val m = bundle.getInt(SpinnerTimePickerDialogFragment.BUNDLE_KEY_MINUTES)
                applyTime(h, m, false)
            })

        childFragmentManager.setFragmentResultListener(AlarmDelayPickerDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                val h = bundle.getInt(AlarmDelayPickerDialogFragment.BUNDLE_KEY_HOURS)
                val m = bundle.getInt(AlarmDelayPickerDialogFragment.BUNDLE_KEY_MINUTES)
                applyDelay(h, m)
            })

        childFragmentManager.setFragmentResultListener(SpinnerDatePickerDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                val year = bundle.getInt(SpinnerDatePickerDialogFragment.BUNDLE_KEY_YEAR)
                val month = bundle.getInt(SpinnerDatePickerDialogFragment.BUNDLE_KEY_MONTH)
                val day = bundle.getInt(SpinnerDatePickerDialogFragment.BUNDLE_KEY_DAY)

                applyDate(year, month, day)
            })

        childFragmentManager.setFragmentResultListener(
            AlarmCategoryDialogFragment.REQUEST_KEY, this) { requestKey, result ->
            mAlarm!!.categoryIds = result.getLongArray(AlarmCategoryDialogFragment.RESULT_CATEGORY_IDS)

            bindCategory()
        }

        childFragmentManager.setFragmentResultListener(TimeZoneDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                val wasNotSpecified = !mAlarm!!.isSpecifiedDate()

                mAlarm!!.timeZone = bundle.getString(TimeZoneDialogFragment.RESULT_TIMEZONE, "")

                // If the alarm has no specified date or if the date is outdated,
                // its year, month, and day are updated to match "Today" in the new country.
                if (wasNotSpecified || mAlarm!!.isDateInThePast()) {
                    val now = Calendar.getInstance(mAlarm!!.getTimeZone())
                    mAlarm!!.year = now.get(Calendar.YEAR)
                    mAlarm!!.month = now.get(Calendar.MONTH)
                    mAlarm!!.day = now.get(Calendar.DAY_OF_MONTH)

                    bindSelectedDate()
                }

                bindTimeZone()
            })

        childFragmentManager.setFragmentResultListener(LabelDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mAlarm!!.label = bundle.getString(LabelDialogFragment.RESULT_LABEL)
                mAlarm!!.syncByLabel = bundle.getBoolean(LabelDialogFragment.RESULT_SYNC, false)
                bindLabel()
            })

        childFragmentManager.setFragmentResultListener(VibrationPatternDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                val selectedPattern = bundle.getString(VibrationPatternDialogFragment.RESULT_PATTERN_KEY)
                if (selectedPattern != null) {
                    mAlarm!!.vibrationPattern = selectedPattern
                    bindVibrationPattern()
                }
            })

        childFragmentManager.setFragmentResultListener(AutoSilenceDurationDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mAlarm!!.autoSilenceDuration = bundle.getInt(AutoSilenceDurationDialogFragment.AUTO_SILENCE_DURATION_VALUE)
                bindAutoSilenceValue()
                bindMissedAlarmRepeatLimit()
                updateThirdGroup()
            })

        childFragmentManager.setFragmentResultListener(AlarmSnoozeDurationDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mAlarm!!.snoozeDuration = bundle.getInt(AlarmSnoozeDurationDialogFragment.ALARM_SNOOZE_DURATION_VALUE)
                bindSnoozeDurationValue()
                bindSnoozeDurationNote()
                bindMissedAlarmRepeatLimit()
                updateThirdGroup()
            })

        childFragmentManager.setFragmentResultListener(AlarmMissedRepeatLimitDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mAlarm!!.missedAlarmRepeatLimit = bundle.getInt(AlarmMissedRepeatLimitDialogFragment.RESULT_MISSED_REPEAT_LIMIT)
                bindMissedAlarmRepeatLimit()
            })

        childFragmentManager.setFragmentResultListener(AlarmMathHardnessLevelDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mAlarm!!.mathHardnessLevel = bundle.getString(AlarmMathHardnessLevelDialogFragment.RESULT_MATH_HARDNESS_LEVEL)
                bindAlarmHardnessLevel()
                bindAutoSilenceValue()
            })

        childFragmentManager.setFragmentResultListener(VolumeCrescendoDurationDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mAlarm!!.crescendoDuration = bundle.getInt(VolumeCrescendoDurationDialogFragment.VOLUME_CRESCENDO_DURATION_VALUE)
                bindCrescendoDuration()
            })

        childFragmentManager.setFragmentResultListener(AlarmVolumeDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mAlarm!!.alarmVolume = bundle.getInt(AlarmVolumeDialogFragment.RESULT_VOLUME_VALUE)
                bindAlarmVolume()
            })

        childFragmentManager.setFragmentResultListener(AlarmTaskDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mAlarm!!.taskName = bundle.getString(AlarmTaskDialogFragment.RESULT_NAME)
                mAlarm!!.taskUrl = bundle.getString(AlarmTaskDialogFragment.RESULT_URL)
                bindAlarmTask()
            })

        childFragmentManager.setFragmentResultListener(BlurIntensityDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                mAlarm!!.blurIntensity = bundle.getInt(BlurIntensityDialogFragment.RESULT_BLUR_INTENSITY_VALUE)
                bindBlurIntensity()
            })
    }

    /**
     * Restores the positive button click listener for the Material time picker.
     *
     * <p>This ensures that the time selection callback is not lost and remains
     * functional after a configuration change, such as a screen rotation.</p>
     */
    private fun restoreMaterialTimePickerListener() {
        val fragment = childFragmentManager.findFragmentByTag(TAG)

        if (fragment is MaterialTimePicker) {
            fragment.clearOnPositiveButtonClickListeners()

            fragment.addOnPositiveButtonClickListener {
                val result = Bundle()
                result.putInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_HOURS, fragment.hour)
                result.putInt(MaterialTimePickerDialogFragment.BUNDLE_KEY_MINUTES, fragment.minute)

                childFragmentManager.setFragmentResult(MaterialTimePickerDialogFragment.REQUEST_KEY, result)
            }
        }
    }

    /**
     * Restores the positive button click listener for the single date Material picker.
     *
     * <p>This prevents the dialog's confirmation button from becoming unresponsive
     * if the device is rotated while the picker is open.</p>
     */
    private fun restoreMaterialDatePickerListener() {
        val fragment = childFragmentManager.findFragmentByTag(DatePickerDialogFragment.TAG_DATE_PICKER)

        if (fragment is MaterialDatePicker<*>) {
            @Suppress("UNCHECKED_CAST")
            val materialDatePicker = fragment as MaterialDatePicker<Long>

            materialDatePicker.clearOnPositiveButtonClickListeners()

            materialDatePicker.addOnPositiveButtonClickListener { selection ->
                val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                calendar.timeInMillis = selection!!

                applyDate(
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH)
                )
            }
        }
    }

    /**
     * Restores the positive button click listener for the Material date range picker.
     *
     * <p>This guarantees that the selected start and end dates are properly captured
     * and processed, even if a configuration change occurs while the dialog is visible.</p>
     */
    private fun restoreMaterialDateRangePickerListener() {
        val fragment = childFragmentManager.findFragmentByTag(DatePickerDialogFragment.TAG_DATE_RANGE_PICKER)

        if (fragment is MaterialDatePicker<*>) {
            @Suppress("UNCHECKED_CAST")
            val materialDatePicker = fragment as MaterialDatePicker<Pair<Long, Long>>

            materialDatePicker.clearOnPositiveButtonClickListeners()

            materialDatePicker.addOnPositiveButtonClickListener { selection ->
                if (selection.first != null && selection.second != null) {
                    mAlarm!!.pauseStartDate = selection.first!!
                    mAlarm!!.pauseEndDate = selection.second!!
                    bindPauseAlarm()
                }
            }
        }
    }

    private fun applyDelay(hoursToAdd: Int, minutesToAdd: Int) {
        val alarmTime = Calendar.getInstance(mAlarm!!.getTimeZone())
        alarmTime.add(Calendar.HOUR_OF_DAY, hoursToAdd)
        alarmTime.add(Calendar.MINUTE, minutesToAdd)

        applyTime(alarmTime.get(Calendar.HOUR_OF_DAY), alarmTime.get(Calendar.MINUTE), true)
    }

    private fun applyTime(hour: Int, minute: Int, isFromDelay: Boolean) {
        mAlarm!!.hour = hour
        mAlarm!!.minutes = minute

        if (isFromDelay) {
            mAlarm!!.daysOfWeek = Weekdays.fromBits(0)
        }

        val currentCalendar = Calendar.getInstance(mAlarm!!.getTimeZone())

        // Necessary when an existing alarm has been created in the past, and it is not enabled.
        // Even if the date is not specified, it is saved in AlarmInstance; we need to make
        // sure that the date is not in the past when changing time, in which case we reset
        // to the current date (an alarm cannot be scheduled in the past).
        // This is due to the change in the code made with commit : 6ac23cf.
        // Fix https://github.com/BlackyHawky/Clock/issues/299
        val mustResetDate = mAlarm!!.isDateInThePast() || (isFromDelay && mAlarm!!.isSpecifiedDate())

        if (mustResetDate) {
            mAlarm!!.year = currentCalendar.get(Calendar.YEAR)
            mAlarm!!.month = currentCalendar.get(Calendar.MONTH)
            mAlarm!!.day = currentCalendar.get(Calendar.DAY_OF_MONTH)

            bindSelectedDate()
        }

        if (isFromDelay) {
            bindDaysOfWeekButtons()
            bindDeleteAlarmAfterUse()
        }

        bindClock()
    }

    private fun applyDate(year: Int, month: Int, day: Int) {
        if (mAlarm!!.daysOfWeek!!.isRepeating()) {
            mAlarm!!.daysOfWeek = Weekdays.NONE
        }

        if (mAlarm!!.isPauseSet()) {
            mAlarm!!.pauseStartDate = 0
            mAlarm!!.pauseEndDate = 0
        }

        mAlarm!!.year = year
        mAlarm!!.month = month
        mAlarm!!.day = day

        bindSelectedDate()
        bindDaysOfWeekButtons()
        bindPauseAlarm()
        bindDeleteAlarmAfterUse()
    }

    private fun updateDaysOfWeekButtonVisuals(dayButton: MaterialButton, isSelected: Boolean) {
        val backgroundColor = if (isSelected)
            MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorTertiary, Color.BLACK)
        else
            Color.TRANSPARENT

        val strokeColor = ColorStateList.valueOf(MaterialColors.getColor(requireContext(), if (isSelected)
            com.google.android.material.R.attr.colorTertiary
        else
            com.google.android.material.R.attr.colorOnSurfaceVariant, Color.BLACK)
        )

        val textColor = MaterialColors.getColor(requireContext(), if (isSelected)
            com.google.android.material.R.attr.colorSurfaceContainerLowest
        else
            com.google.android.material.R.attr.colorOnSurfaceVariant, Color.BLACK)

        dayButton.backgroundTintList = ColorStateList.valueOf(backgroundColor)
        dayButton.strokeColor = strokeColor
        dayButton.setTextColor(textColor)
    }

    private fun clearSelectedDate(text: Int) {
        mBinding!!.cancelScheduledAlarm.visibility = GONE
        mBinding!!.scheduleAlarm.text = getString(text)
    }

    private fun updateCategoryText(appContext: Context, contentResolver: ContentResolver, categoryIds: LongArray?) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            mBinding!!.categoryValue.setText(R.string.label_default)
            mAlarm!!.categoryIds = longArrayOf(Alarm.DEFAULT_CATEGORY_ID)
            return
        }

        AppExecutors.getDiskIO().execute {
            val names = ArrayList<String>()
            val queryIds = ArrayList<String>()
            var hasDefault = false

            // Separate the "0" (Default) ID from the actual IDs stored in the database.
            for (id in categoryIds) {
                if (id == Alarm.DEFAULT_CATEGORY_ID) {
                    hasDefault = true
                } else {
                    queryIds.add(java.lang.String.valueOf(id))
                }
            }

            if (hasDefault) {
                names.add(appContext.getString(R.string.label_default))
            }

            // If there are custom categories, retrieve them all in a single query.
            if (queryIds.isNotEmpty()) {
                val placeholders = StringBuilder()
                for (i in queryIds.indices) {
                    placeholders.append("?")
                    if (i < queryIds.size - 1) {
                        placeholders.append(",")
                    }
                }

                contentResolver.query(
                    ClockContract.CategoryColumns.CONTENT_URI,
                    arrayOf(ClockContract.CategoryColumns.NAME),
                    BaseColumns._ID + " IN (" + placeholders + ")",
                    queryIds.toTypedArray(),
                    ClockContract.CategoryColumns.SORT_ORDER + " ASC" // Respect the sort order
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndexOrThrow(ClockContract.CategoryColumns.NAME)
                        do {
                            names.add(cursor.getString(nameIndex))
                        } while (cursor.moveToNext())
                    }
                }
            }

            // Assemble the final text (e.g., "Default, Work, Sport")
            val finalNames = TextUtils.join(", ", names)

            AppExecutors.getMainThread().post {
                if (mBinding != null && isAdded) {
                    if (names.isEmpty()) {
                        mBinding!!.categoryValue.setText(R.string.label_default)
                        mAlarm!!.categoryIds = longArrayOf(Alarm.DEFAULT_CATEGORY_ID)
                    } else {
                        mBinding!!.categoryValue.text = finalNames
                    }
                }
            }
        }
    }

    private fun duplicateAlarm(view: View) {
        view.setOnClickListener { v ->
            Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            Events.sendAlarmEvent(R.string.action_duplicate, R.string.label_deskclock)

            val duplicatedAlarm = Alarm(mAlarm!!)
            duplicatedAlarm.id = Alarm.INVALID_ID
            duplicatedAlarm.instanceState = AlarmInstance.SILENT_STATE
            val localUpdateHandler = mAlarmUpdateHandler

            if (!TextUtils.isEmpty(duplicatedAlarm.backgroundImage) &&
                duplicatedAlarm.backgroundImage!!.contains(FILE_SPECIFIC_ALARM_BACKGROUND)
            ) {

                val appContext = requireContext().applicationContext

                AppExecutors.getBackgroundPool().execute {
                    val sourceFile = File(duplicatedAlarm.backgroundImage!!)

                    if (sourceFile.exists()) {
                        val safeTitle = FileUtils.toSafeFileName(
                            FILE_SPECIFIC_ALARM_BACKGROUND + "_dup_" + System.currentTimeMillis()
                        )
                        val copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, Uri.fromFile(sourceFile), safeTitle)

                        if (copiedUri != null) {
                            duplicatedAlarm.backgroundImage = copiedUri.path
                        } else {
                            duplicatedAlarm.backgroundImage = DEFAULT_ALARM_BACKGROUND_IMAGE
                        }
                    } else {
                        duplicatedAlarm.backgroundImage = DEFAULT_ALARM_BACKGROUND_IMAGE
                    }

                    if (localUpdateHandler != null) {
                        localUpdateHandler.asyncAddAlarm(duplicatedAlarm)
                    }
                }
            } else {
                if (localUpdateHandler != null) {
                    localUpdateHandler.asyncAddAlarm(duplicatedAlarm)
                }
            }

            dismiss()
        }

        view.setOnLongClickListener { v ->
            CustomTooltip.showAbove(v, mGeneralTypeface, mDisplayMetrics, getString(android.R.string.copy), false)
            true
        }
    }

    private fun previewAlarm(view: View) {
        view.setOnClickListener { v ->
            Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            val previewIntent = Intent(requireContext(), AlarmDisplayPreviewActivity::class.java)
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_HOUR, mAlarm!!.hour)
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_MINUTE, mAlarm!!.minutes)
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_LABEL, mAlarm!!.label)
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_SNOOZE_LENGTH, mAlarm!!.snoozeDuration)
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_VIBRATE, mAlarm!!.vibrate)
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_VIBRATION_PATTERN, mAlarm!!.vibrationPattern)
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_FLASH, mAlarm!!.flash)
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_DELETE_AFTER_USE, !mAlarm!!.daysOfWeek!!.isRepeating() && mAlarm!!.deleteAfterUse)
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_BACKGROUND_IMAGE, mAlarm!!.backgroundImage)
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_BLUR_INTENSITY, mAlarm!!.blurIntensity)
            previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_MATH_HARDNESS_LEVEL, mAlarm!!.mathHardnessLevel)

            if (RingtoneUtils.RINGTONE_SILENT == mAlarm!!.alert) {
                previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_RINGTONE, "")
            } else {
                previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_RINGTONE, mAlarm!!.alert!!.toString())
            }

            ThemeUtils.startActivityWithTransition(requireContext(), previewIntent, mIsFadeTransition)
        }

        view.setOnLongClickListener { v ->
            CustomTooltip.showAbove(v, mGeneralTypeface, mDisplayMetrics, getString(R.string.preview_title), false)
            true
        }
    }

    private fun saveAlarmSettings() {
        if (mIsDeleted || mAlarm == null || mOriginalAlarm == null) {
            return
        }

        val timeChanged = mAlarm!!.hasTimeChanged(mOriginalAlarm)
        val minorFieldsChanged = mAlarm!!.hasMinorFieldsChanged(mOriginalAlarm)
        val isNewAlarmCreated = mIsNewAlarm && mAlarm!!.enabled

        if (!timeChanged && !minorFieldsChanged) {
            if (isNewAlarmCreated) {
                mAlarmUpdateHandler!!.asyncUpdateAlarm(mAlarm!!, true, false)
            }
            return
        }

        val updateWidgets = !Objects.equals(mAlarm!!.label, mOriginalAlarm!!.label)
        val minorUpdate = !timeChanged
        val popToast = timeChanged || isNewAlarmCreated

        if (timeChanged) {
            mAlarm!!.enabled = true
            mAlarm!!.fixDateIfPast()
        }

        AlarmVisualCache.invalidate(mAlarm!!.id)

        mAlarmUpdateHandler!!.asyncUpdateAlarm(mAlarm!!, popToast, minorUpdate)

        if (isAdded) {
            val result = Bundle()
            result.putLong(SCROLL_TO_ALARM_ID, mAlarm!!.id)
            parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
        }

        if (updateWidgets) {
            val appContext = requireContext().applicationContext

            if (WidgetDAO.isNextAlarmDisplayedOnDigitalWidget(mPrefs) && WidgetDAO.isNextAlarmTitleDisplayedOnDigitalWidget(mPrefs)) {
                WidgetUtils.updateWidget(appContext, DigitalAppWidgetProvider::class.java)
            }

            WidgetUtils.updateWidget(appContext, NextAlarmAppWidgetProvider::class.java)
        }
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
            mBinding!!.deleteAlarmAfterUseLayout,
            mBinding!!.dndOnOff
        )
    }

    private fun updateThirdGroup() {
        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mDisplayMetrics,
            mCardStyleConfig.isBackgroundDisplayed,
            mCardStyleConfig.isBorderDisplayed,
            mCardStyleConfig.isAmoledDarkMode,
            mBinding!!.autoSilenceDurationLayout,
            mBinding!!.snoozeDurationLayout,
            mBinding!!.missedAlarmRepeatLimitLayout,
            mBinding!!.mathHardnessLevelLayout,
            mBinding!!.crescendoDurationLayout,
            mBinding!!.alarmVolumeLayout,
            mBinding!!.taskLayout
        )
    }

    private fun updateFourthGroup() {
        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mDisplayMetrics,
            mCardStyleConfig.isBackgroundDisplayed,
            mCardStyleConfig.isBorderDisplayed,
            mCardStyleConfig.isAmoledDarkMode,
            mBinding!!.alarmBackgroundImageLayout,
            mBinding!!.alarmBlurIntensityLayout
        )
    }

    private fun updateFifthGroup() {
        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mDisplayMetrics,
            mCardStyleConfig.isBackgroundDisplayed,
            mCardStyleConfig.isBorderDisplayed,
            mCardStyleConfig.isAmoledDarkMode,
            mBinding!!.lockAlarmOnOff
        )
    }

    private fun updateAllGroupBackgrounds() {
        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mDisplayMetrics,
            mCardStyleConfig.isBackgroundDisplayed,
            mCardStyleConfig.isBorderDisplayed,
            mCardStyleConfig.isAmoledDarkMode,
            mBinding!!.scheduleAlarmLayout,
            mBinding!!.pauseAlarmLayout,
            mBinding!!.timezoneLayout
        )

        ThemeUtils.applyExpressiveBackgroundsToGroup(
            requireContext(),
            mDisplayMetrics,
            mCardStyleConfig.isBackgroundDisplayed,
            mCardStyleConfig.isBorderDisplayed,
            mCardStyleConfig.isAmoledDarkMode,
            mBinding!!.editLabel,
            mBinding!!.alarmCategoryLayout,
            mBinding!!.chooseRingtone
        )

        updateSecondGroup()

        updateThirdGroup()

        updateFourthGroup()

        updateFifthGroup()
    }

    private fun showPauseAlarmNoteDialog() {
        mShowPauseAlarmNoteDialog = true

        mActiveDialog = CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_help),
            getString(R.string.info),
            getString(R.string.pause_alarm_info_message),
            null,
            getString(android.R.string.ok),
            null,
            null,
            null,
            getString(R.string.do_not_show_again),
            DialogInterface.OnClickListener { _, _ ->
                mPrefs.edit().putBoolean(KEY_PAUSE_ALARM_NOTE_HIDDEN, true).apply()
                bindPauseAlarm()
            },
            object : CustomDialog.OnDialogReady {
                override fun onReady(alertDialog: AlertDialog) {
                    alertDialog.setOnDismissListener { mShowPauseAlarmNoteDialog = false }
                }
            },
            CustomDialog.SoftInputMode.NONE
        )

        mActiveDialog!!.show()
    }

    private fun showDeleteAlarmAfterUseNoteDialog() {
        mShowDeleteAlarmAfterUseNoteDialog = true

        mActiveDialog = CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_help),
            getString(R.string.info),
            getString(R.string.delete_occasional_alarm_after_use_info_message),
            null,
            getString(android.R.string.ok),
            null,
            null,
            null,
            getString(R.string.do_not_show_again),
            DialogInterface.OnClickListener { _, _ ->
                mPrefs.edit().putBoolean(KEY_DELETE_ALARM_AFTER_USE_NOTE_HIDDEN, true).apply()
                bindDeleteAlarmAfterUse()
            },
            object : CustomDialog.OnDialogReady {
                override fun onReady(alertDialog: AlertDialog) {
                    alertDialog.setOnDismissListener { mShowDeleteAlarmAfterUseNoteDialog = false }
                }
            },
            CustomDialog.SoftInputMode.NONE
        )

        mActiveDialog!!.show()
    }

    private fun showAutoSilenceNoteDialog(silenceAfterDuration: String) {
        mShowAutoSilenceNoteDialog = true
        mAutoSilenceDuration = silenceAfterDuration

        mActiveDialog = CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_help),
            getString(R.string.info),
            getString(R.string.auto_silence_info_message, silenceAfterDuration),
            null,
            getString(android.R.string.ok),
            null,
            null,
            null,
            getString(R.string.do_not_show_again),
            DialogInterface.OnClickListener { _, _ ->
                mPrefs.edit().putBoolean(KEY_AUTO_SILENCE_NOTE_HIDDEN, true).apply()
                bindAutoSilenceValue()
            },
            object : CustomDialog.OnDialogReady {
                override fun onReady(alertDialog: AlertDialog) {
                    alertDialog.setOnDismissListener {
                        mShowAutoSilenceNoteDialog = false
                        mAutoSilenceDuration = null
                    }
                }
            },
            CustomDialog.SoftInputMode.NONE
        )

        mActiveDialog!!.show()
    }

    private fun showSnoozeNoteDialog() {
        mShowSnoozeNoteDialog = true

        mActiveDialog = CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_error_outlined),
            getString(R.string.info),
            getString(R.string.snooze_warning_message),
            null,
            getString(android.R.string.ok),
            null,
            null,
            null,
            getString(R.string.do_not_show_again),
            DialogInterface.OnClickListener { _, _ ->
                mPrefs.edit().putBoolean(KEY_SNOOZE_WARNING_HIDDEN, true).apply()
                bindSnoozeDurationNote()
            },
            object : CustomDialog.OnDialogReady {
                override fun onReady(alertDialog: AlertDialog) {
                    alertDialog.setOnDismissListener { mShowSnoozeNoteDialog = false }
                }
            },
            CustomDialog.SoftInputMode.NONE
        )

        mActiveDialog!!.show()
    }

    @Suppress("SameReturnValue")
    private fun showInfoTooltip(view: View): Boolean {
        CustomTooltip.showAbove(view, mGeneralTypeface, mDisplayMetrics, getString(R.string.info), false)
        return true
    }

    companion object {
        const val TAG = "alarm_edit_bottom_sheet"
        private const val ARG_ALARM = "arg_alarm"
        private const val ARG_ALARM_ID = "arg_alarm_id"
        private const val ARG_IS_NEW_ALARM = "arg_is_new_alarm"
        const val SCROLL_TO_ALARM_ID = "scroll_to_alarm_id"
        const val REQUEST_KEY = "alarm_saved"

        private const val KEY_SHOW_PAUSE_ALARM_NOTE_DIALOG = "show_pause_alarm_note_dialog"
        private const val KEY_SHOW_DELETE_ALARM_AFTER_USE_NOTE_DIALOG = "show_delete_alarm_after_use_note_dialog"
        private const val KEY_SHOW_AUTO_SILENCE_NOTE_DIALOG = "show_auto_silence_note_dialog"
        private const val KEY_SHOW_SNOOZE_NOTE_DIALOG = "show_snooze_note_dialog"
        private const val KEY_AUTO_SILENCE_DURATION = "auto_silence_duration"

        @JvmStatic
        fun newInstance(alarm: Alarm, alarmId: Long, isNewAlarm: Boolean): AlarmEditBottomSheetFragment {

            val args = Bundle()

            args.putParcelable(ARG_ALARM, alarm)
            args.putLong(ARG_ALARM_ID, alarmId)
            args.putBoolean(ARG_IS_NEW_ALARM, isNewAlarm)

            val fragment = AlarmEditBottomSheetFragment()
            fragment.arguments = args
            return fragment
        }

        @JvmStatic
        fun show(manager: FragmentManager, fragment: AlarmEditBottomSheetFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }
}
