// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.TextView

import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.SettingsPreferenceSliderLayoutBinding
import com.anshlabs.clock.ringtone.RingtonePlayer
import com.anshlabs.clock.ringtone.RingtonePreviewKlaxon
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ALARM_TITLE_FONT_SIZE_PREF
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_CENTRAL_FAB_SIZE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_CITY_DIGITAL_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_CITY_NAME_SIZE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_CLOCK_TAB_TEXT_SIZE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_DIGITAL_CLOCK_FONT_SIZE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_EXTERNAL_AUDIO_DEVICE_VOLUME
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_SCREENSAVER_BRIGHTNESS
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_SHAKE_INTENSITY
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_SIDE_FAB_SIZE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_SLIDE_ZONE_HEIGHT
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TIMER_SHAKE_INTENSITY
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_SHADOW_OFFSET
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_WIDGETS_FONT_SIZE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_WIDGET_BACKGROUND_CORNER_RADIUS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_DIGITAL_CLOCK_FONT_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_SHADOW_OFFSET
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_TITLE_FONT_SIZE_PREF
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CENTRAL_FAB_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_DIGITAL_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_NAME_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_NOTE_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_TIME_DIFFERENCE_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DATE_AND_NEXT_ALARM_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_CLOCK_FONT_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_BACKGROUND_CORNER_RADIUS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_EXTERNAL_AUDIO_DEVICE_VOLUME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_BACKGROUND_CORNER_RADIUS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BRIGHTNESS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_FONT_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SHAKE_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SIDE_FAB_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SLIDE_ZONE_HEIGHT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_SHADOW_OFFSET
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_SHAKE_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_BACKGROUND_CORNER_RADIUS
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import com.google.android.material.color.MaterialColors
import com.google.android.material.slider.Slider

class CustomSliderPreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    private var mBinding: SettingsPreferenceSliderLayoutBinding? = null
    private val mPrefs: SharedPreferences
    private val mBoldTypeface: Typeface
    private val mRingtoneHandler = Handler(Looper.getMainLooper())
    private var mRingtoneStopRunnable: Runnable? = null

    private var mIsPreviewPlaying = false

    init {
        mPrefs = DeskClockApplication.getDefaultSharedPreferences(context)
        mBoldTypeface = ThemeUtils.boldTypeface(SettingsDAO.getGeneralFont(mPrefs))
    }

    /**
     * Binds the preference view, initializes the slider and associated UI elements,
     * and sets up listeners for user interactions.
     */
    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        if (holder.itemView.isInEditMode) {
            // Skip logic during Android Studio preview
            return
        }

        super.onBindViewHolder(holder)

        mBinding = SettingsPreferenceSliderLayoutBinding.bind(holder.itemView)
        val mBinding = mBinding!!

        holder.itemView.isClickable = false

        mBinding.slider.clearOnChangeListeners()
        mBinding.slider.clearOnSliderTouchListeners()

        mBinding.slider.stepSize = 1f
        setSliderProgress(mBinding.summary)
        configureSliderButtonDrawables()
        setupSliderButton(mBinding.sliderMinusIcon, getDeltaValue(true), mBinding.summary)
        setupSliderButton(mBinding.sliderPlusIcon, getDeltaValue(false), mBinding.summary)
        updateSliderButtonStates()
        updateResetButtonStates()

        mBinding.resetSliderValue.typeface = mBoldTypeface
        mBinding.resetSliderValue.setOnClickListener { v ->
            resetPreference()
            setSliderProgress(mBinding.summary)
            startRingtonePreviewForExternalAudioDevices()
            updateDigitalWidgets()
            updateSliderButtonStates()
            updateResetButtonStates()
        }

        mBinding.slider.addOnChangeListener { slider, progress, fromUser ->
            if (fromUser) {
                updateSliderSummary(mBinding.summary, progress.toInt())
                updateSliderButtonStates()
                updateResetButtonStates()
            }
        }

        mBinding.slider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                startRingtonePreviewForExternalAudioDevices()
            }

            override fun onStopTrackingTouch(slider: Slider) {
                val finalProgress = slider.value.toInt()
                saveSliderValue(finalProgress)
                updateDigitalWidgets()
            }
        })
    }

    /**
     * Configures the bounds (min/max) of the {@link Slider} based on the preference type and applies a value to it.
     *
     * <p>This method includes a safety mechanism for RecyclerViews: it temporarily widens the bounds of the Slider before applying
     * the new value. This prevents an IllegalStateException in case the ghost value of a recycled Slider falls outside
     * the new strict boundaries.</p>
     *
     * @param newValue The desired value for this Slider.
     * @return The "safe" value. If "newValue" exceeds the allowed bounds for this preference, it will be clamped to the legal
     * minimum or maximum.
     */
    private fun getSafeSliderValue(newValue: Float): Int {
        var min: Float
        var max: Float

        if (isCentralFabSizePreference() || isSideFabSizePreference()) {
            min = MIN_FAB_SIZE_VALUE.toFloat()
            max = MAX_FAB_SIZE_VALUE.toFloat()
        } else if (isDateAndNextAlarmSizePreference()
            || isCityNameSizePreference()
            || isCityTimeDifferenceSizePreference()
            || isCityNoteSizePreference()
            || isCityDigitalClockSizePreference()) {
            min = MIN_CITY_TEXT_VALUE.toFloat()
            max = MAX_CITY_TEXT_VALUE.toFloat()
        } else if (isScreensaverBrightnessPreference()) {
            min = MIN_BRIGHTNESS_VALUE.toFloat()
            max = MAX_BRIGHTNESS_VALUE.toFloat()
        } else if (isDigitalWidgetBackgroundCornerRadius()
            || isNextAlarmWidgetBackgroundCornerRadius()
            || isVerticalWidgetBackgroundCornerRadius()) {
            min = MIN_CORNER_RADIUS_VALUE.toFloat()
            max = MAX_CORNER_RADIUS_VALUE.toFloat()
        } else if (isShakeIntensityPreference()) {
            min = MIN_SHAKE_INTENSITY_VALUE.toFloat()
            max = MAX_SHAKE_INTENSITY_VALUE.toFloat()
        } else if (isTimerShakeIntensityPreference()) {
            min = MIN_TIMER_SHAKE_INTENSITY_VALUE.toFloat()
            max = MAX_TIMER_SHAKE_INTENSITY_VALUE.toFloat()
        } else if (isTimerShadowOffsetPreference() || isAlarmShadowOffsetPreference()) {
            min = MIN_SHADOW_OFFSET_VALUE.toFloat()
            max = MAX_SHADOW_OFFSET_VALUE.toFloat()
        } else if (isScreensaverBlurIntensityPreference()
            || isTimerBlurIntensityPreference()
            || isAlarmBlurIntensityPreference()) {
            min = DEFAULT_BLUR_INTENSITY.toFloat()
            max = MAX_BLUR_INTENSITY_VALUE.toFloat()
        } else if (isSlideZoneHeightPreference()) {
            min = MIN_SLIDE_ZONE_HEIGHT.toFloat()
            max = MAX_SLIDE_ZONE_HEIGHT.toFloat()
        } else if (isExternalAudioDeviceVolumePreference()) {
            min = MIN_EXTERNAL_AUDIO_DEVICE_VOLUME.toFloat()
            max = MAX_EXTERNAL_AUDIO_DEVICE_VOLUME.toFloat()
        } else if (isAnalogClockSizePreference()
            || isCityAnalogClockSizePreference()
            || isScreensaverAnalogClockSizePreference()
            || isAlarmAnalogClockSizePreference()) {
            min = MIN_ANALOG_CLOCK_SIZE_VALUE.toFloat()
            max = MAX_ANALOG_CLOCK_SIZE_VALUE.toFloat()
        } else {
            min = MIN_FONT_SIZE_VALUE.toFloat()
            max = MAX_FONT_SIZE_VALUE.toFloat()
        }

        val safeValue = Math.max(min, Math.min(max, newValue)).toInt()

        mBinding!!.slider.valueFrom = Math.min(mBinding!!.slider.valueFrom, min)
        mBinding!!.slider.valueTo = Math.max(mBinding!!.slider.valueTo, max)

        mBinding!!.slider.value = safeValue.toFloat()

        mBinding!!.slider.valueFrom = min
        mBinding!!.slider.valueTo = max

        return safeValue
    }

    /**
     * Sets the slider value base on the current preference (screensaver brightness, widget font size, etc.)
     * and updates the slider summary to reflect this value.
     */
    private fun setSliderProgress(sliderSummary: TextView) {
        val currentProgress = mPrefs.getInt(key, getDefaultSliderValue())
        val safeProgress = getSafeSliderValue(currentProgress.toFloat())

        updateSliderSummary(sliderSummary, safeProgress)

        if (safeProgress != currentProgress) {
            saveSliderValue(safeProgress)
        }
    }

    /**
     * Updates the slider summary.
     */
    private fun updateSliderSummary(sliderSummary: TextView, progress: Int) {
        if ((isAlarmBlurIntensityPreference()
                || isTimerBlurIntensityPreference()
                || isScreensaverBlurIntensityPreference())
            && isSliderAtDefault(progress)
        ) {
            sliderSummary.setText(R.string.label_none)
        } else if (progress == getDefaultSliderValue()) {
            sliderSummary.setText(R.string.label_default)
        } else if (isScreensaverBrightnessPreference()
            || isScreensaverAnalogClockSizePreference()
            || isExternalAudioDeviceVolumePreference()
            || isAnalogClockSizePreference()
            || isCityAnalogClockSizePreference()
            || isAlarmAnalogClockSizePreference()) {
            val formattedText = String.format(Utils.getLocaleFromContext(context), "%d%%", progress)
            sliderSummary.text = formattedText
        } else {
            sliderSummary.text = progress.toString()
        }
    }

    /**
     * Sets the icons for the minus and plus buttons of the slider based on the current preference type.
     */
    private fun configureSliderButtonDrawables() {
        if (isCentralFabSizePreference() || isSideFabSizePreference()) {
            mBinding!!.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_minus_circle))
            mBinding!!.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_add_circle))
        } else if (isScreensaverBrightnessPreference()) {
            mBinding!!.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_brightness_decrease))
            mBinding!!.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_brightness_increase))
        } else if (isDigitalWidgetBackgroundCornerRadius()
            || isNextAlarmWidgetBackgroundCornerRadius()
            || isVerticalWidgetBackgroundCornerRadius()) {
            mBinding!!.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_rounded_corner_decrease))
            mBinding!!.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_rounded_corner_increase))
        } else if (isShakeIntensityPreference() || isTimerShakeIntensityPreference()) {
            mBinding!!.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_sensor_low))
            mBinding!!.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_sensor_high))
        } else if (isTimerShadowOffsetPreference() || isAlarmShadowOffsetPreference()) {
            mBinding!!.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_shadow_decrease))
            mBinding!!.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_shadow_increase))
        } else if (isScreensaverBlurIntensityPreference()
            || isTimerBlurIntensityPreference()
            || isAlarmBlurIntensityPreference()) {
            mBinding!!.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_blur_decrease))
            mBinding!!.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_blur_increase))
        } else if (isSlideZoneHeightPreference()) {
            mBinding!!.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_height_decrease))
            mBinding!!.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_height_increase))
        } else if (isExternalAudioDeviceVolumePreference()) {
            mBinding!!.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_volume_down))
            mBinding!!.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_volume_up))
        } else if (isAnalogClockSizePreference()
            || isCityAnalogClockSizePreference()
            || isScreensaverAnalogClockSizePreference()
            || isAlarmAnalogClockSizePreference()) {
            mBinding!!.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_zoom_in))
            mBinding!!.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_zoom_out))
        } else {
            mBinding!!.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_text_decrease))
            mBinding!!.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_text_increase))
        }
    }

    /**
     * Configures the buttons to increase or decrease the value of the slider.
     * The interface is updated with the new value and saved in the preferences.
     * Sends a broadcast if it concerns buttons related to widget settings (widget font size).
     */
    private fun setupSliderButton(button: ImageView, delta: Int, sliderSummary: TextView) {
        button.setOnClickListener { v ->
            val newSliderValue = getNewSliderValue(delta)
            mBinding!!.slider.value = newSliderValue.toFloat()
            updateSliderSummary(sliderSummary, newSliderValue)
            saveSliderValue(newSliderValue)
            startRingtonePreviewForExternalAudioDevices()
            updateDigitalWidgets()
            updateSliderButtonStates()
            updateResetButtonStates()
        }
    }

    private fun getDeltaValue(isMinusButton: Boolean): Int {
        if (isExternalAudioDeviceVolumePreference()) {
            return if (isMinusButton) -10 else 10
        }

        if (isDateAndNextAlarmSizePreference()
            || isCityNameSizePreference()
            || isCityTimeDifferenceSizePreference()
            || isCityNoteSizePreference()
            || isCityDigitalClockSizePreference()) {
            return if (isMinusButton) -2 else 2
        }

        return if (isMinusButton) -5 else 5
    }

    /**
     * Updates the enabled state of the minus and plus buttons based on the current slider value
     * and the enabled state of the preference.
     *
     * <p>Disables the minus button if the current value is at the minimum allowed,
     * and disables the plus button if the value is at the maximum allowed.</p>
     */
    private fun updateSliderButtonStates() {
        val isPrefEnabled = isEnabled
        val current = mBinding!!.slider.value.toInt()
        val min = mBinding!!.slider.valueFrom.toInt()
        val max = mBinding!!.slider.valueTo.toInt()

        ThemeUtils.updateSliderButtonEnabledState(context, mBinding!!.sliderMinusIcon, isPrefEnabled && current > min)
        ThemeUtils.updateSliderButtonEnabledState(context, mBinding!!.sliderPlusIcon, isPrefEnabled && current < max)
    }

    /**
     * Updates the enabled state of the reset button based on the current slider value
     * and the enabled state of the preference.
     *
     * <p>The reset button is enabled only when the slider value differs from the default
     * value for the current preference type.</p>
     */
    private fun updateResetButtonStates() {
        val isEnabled = isEnabled && !isSliderAtDefault(mBinding!!.slider.value.toInt())
        mBinding!!.resetSliderValue.isEnabled = isEnabled

        if (isEnabled) {
            val enabledColor = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.BLACK)

            mBinding!!.resetSliderValue.setTextColor(enabledColor)
            TextViewCompat.setCompoundDrawableTintList(mBinding!!.resetSliderValue, ColorStateList.valueOf(enabledColor))
        } else {
            val disabledColor = ContextCompat.getColor(context, R.color.colorDisabled)
            mBinding!!.resetSliderValue.setTextColor(disabledColor)
            TextViewCompat.setCompoundDrawableTintList(mBinding!!.resetSliderValue, ColorStateList.valueOf(disabledColor))
        }
    }

    /**
     * @return true if the slider is currently set to its default value, depending on the preference type.
     */
    private fun isSliderAtDefault(currentValue: Int): Boolean {
        return currentValue == getDefaultSliderValue()
    }

    /**
     * @return a new value for the slider by applying a delta to the current value while respecting
     * the minimum and maximum value of the slider.
     */
    private fun getNewSliderValue(delta: Int): Int {
        val currentSliderValue = mBinding!!.slider.value.toInt()

        return Math.min(
            Math.max((currentSliderValue + delta).toFloat(), mBinding!!.slider.valueFrom),
            mBinding!!.slider.valueTo
        ).toInt()
    }

    /**
     * @return the default value for the slider depending on the preference type.
     */
    private fun getDefaultSliderValue(): Int {
        if (isCentralFabSizePreference()) {
                return DEFAULT_CENTRAL_FAB_SIZE
            } else if (isSideFabSizePreference()) {
                return DEFAULT_SIDE_FAB_SIZE
            } else if (isCityNameSizePreference()) {
                return DEFAULT_CITY_NAME_SIZE
            } else if (isDateAndNextAlarmSizePreference()
                || isCityTimeDifferenceSizePreference()
                || isCityNoteSizePreference()) {
                return DEFAULT_CLOCK_TAB_TEXT_SIZE
            } else if (isCityDigitalClockSizePreference()) {
                return DEFAULT_CITY_DIGITAL_CLOCK_SIZE
            } else if (isScreensaverBrightnessPreference()) {
                return DEFAULT_SCREENSAVER_BRIGHTNESS
            } else if (isDigitalWidgetBackgroundCornerRadius()
                || isNextAlarmWidgetBackgroundCornerRadius()
                || isVerticalWidgetBackgroundCornerRadius()) {
                return DEFAULT_WIDGET_BACKGROUND_CORNER_RADIUS
            } else if (isShakeIntensityPreference()) {
                return DEFAULT_SHAKE_INTENSITY
            } else if (isTimerShakeIntensityPreference()) {
                return DEFAULT_TIMER_SHAKE_INTENSITY
            } else if (isScreensaverDigitalClockFontSizePreference()
                || isDigitalClockFontSizePreference()
                || isAlarmDigitalClockFontSizePreference()) {
                return DEFAULT_DIGITAL_CLOCK_FONT_SIZE
            } else if (isAlarmTitleFontSizePreference()) {
                return DEFAULT_ALARM_TITLE_FONT_SIZE_PREF
            } else if (isTimerShadowOffsetPreference() || isAlarmShadowOffsetPreference()) {
                return DEFAULT_SHADOW_OFFSET
            } else if (isScreensaverBlurIntensityPreference()
                || isTimerBlurIntensityPreference()
                || isAlarmBlurIntensityPreference()) {
                return DEFAULT_BLUR_INTENSITY
            } else if (isSlideZoneHeightPreference()) {
                return DEFAULT_SLIDE_ZONE_HEIGHT
            } else if (isExternalAudioDeviceVolumePreference()) {
                return DEFAULT_EXTERNAL_AUDIO_DEVICE_VOLUME
            } else if (isAnalogClockSizePreference()
                || isCityAnalogClockSizePreference()
                || isScreensaverAnalogClockSizePreference()
                || isAlarmAnalogClockSizePreference()) {
                return DEFAULT_ANALOG_CLOCK_SIZE
            } else {
                return DEFAULT_WIDGETS_FONT_SIZE
            }
        }

    /**
     * Saves the current value of the slider in SharedPreferences using the appropriate preference key.
     */
    private fun saveSliderValue(value: Int) {
        mPrefs.edit().putInt(key, value).apply()
    }

    /**
     * Resets the slider value.
     */
    private fun resetPreference() {
        mPrefs.edit().remove(key).apply()
    }

    /**
     * Update digital widgets if the Preference is linked to the widgets one.
     */
    private fun updateDigitalWidgets() {
        if (!isCentralFabSizePreference()
            && !isSideFabSizePreference()
            && !isDateAndNextAlarmSizePreference()
            && !isCityNameSizePreference()
            && !isCityTimeDifferenceSizePreference()
            && !isCityNoteSizePreference()
            && !isCityDigitalClockSizePreference()
            && !isScreensaverBrightnessPreference()
            && !isScreensaverDigitalClockFontSizePreference()
            && !isScreensaverAnalogClockSizePreference()
            && !isScreensaverBlurIntensityPreference()
            && !isShakeIntensityPreference()
            && !isTimerShakeIntensityPreference()
            && !isTimerShadowOffsetPreference()
            && !isTimerBlurIntensityPreference()
            && !isAlarmDigitalClockFontSizePreference()
            && !isAlarmTitleFontSizePreference()
            && !isAlarmShadowOffsetPreference()
            && !isAlarmBlurIntensityPreference()
            && !isSlideZoneHeightPreference()
            && !isExternalAudioDeviceVolumePreference()
            && !isAnalogClockSizePreference()
            && !isCityAnalogClockSizePreference()
            && !isAlarmAnalogClockSizePreference()
            && !isDigitalClockFontSizePreference()) {

            WidgetUtils.updateAllDigitalWidgets(context)
        }
    }

    /**
     * @return {@code true} if the current preference is related to the central FAB size. {@code false} otherwise.
     */
    private fun isCentralFabSizePreference(): Boolean {
        return key == KEY_CENTRAL_FAB_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the side FAB size. {@code false} otherwise.
     */
    private fun isSideFabSizePreference(): Boolean {
        return key == KEY_SIDE_FAB_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the date and next alarm size. {@code false} otherwise.
     */
    private fun isDateAndNextAlarmSizePreference(): Boolean {
        return key == KEY_DATE_AND_NEXT_ALARM_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the city name size. {@code false} otherwise.
     */
    private fun isCityNameSizePreference(): Boolean {
        return key == KEY_CITY_NAME_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the city time difference size. {@code false} otherwise.
     */
    private fun isCityTimeDifferenceSizePreference(): Boolean {
        return key == KEY_CITY_TIME_DIFFERENCE_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the city note size. {@code false} otherwise.
     */
    private fun isCityNoteSizePreference(): Boolean {
        return key == KEY_CITY_NOTE_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the city digital clock size. {@code false} otherwise.
     */
    private fun isCityDigitalClockSizePreference(): Boolean {
        return key == KEY_CITY_DIGITAL_CLOCK_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the city analog clock size. {@code false} otherwise.
     */
    private fun isCityAnalogClockSizePreference(): Boolean {
        return key == KEY_CITY_ANALOG_CLOCK_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to screensaver brightness. {@code false} otherwise.
     */
    private fun isScreensaverBrightnessPreference(): Boolean {
        return key == KEY_SCREENSAVER_BRIGHTNESS
    }

    /**
     * @return {@code true} if the current preference is related to the screensaver analog clock size. {@code false} otherwise.
     */
    private fun isScreensaverAnalogClockSizePreference(): Boolean {
        return key == KEY_SCREENSAVER_ANALOG_CLOCK_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the font size of the screensaver clock. {@code false} otherwise.
     */
    private fun isScreensaverDigitalClockFontSizePreference(): Boolean {
        return key == KEY_SCREENSAVER_DIGITAL_CLOCK_FONT_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to blur intensity for screensaver. {@code false} otherwise.
     */
    private fun isScreensaverBlurIntensityPreference(): Boolean {
        return key == KEY_SCREENSAVER_BLUR_INTENSITY
    }

    /**
     * @return {@code true} if the current preference is related to corner radius of the digital widget background. {@code false} otherwise.
     */
    private fun isDigitalWidgetBackgroundCornerRadius(): Boolean {
        return key == KEY_DIGITAL_WIDGET_BACKGROUND_CORNER_RADIUS
    }

    /**
     * @return {@code true} if the current preference is related to corner radius of the Next alarm widget background.
     * {@code false} otherwise.
     */
    private fun isNextAlarmWidgetBackgroundCornerRadius(): Boolean {
        return key == KEY_NEXT_ALARM_WIDGET_BACKGROUND_CORNER_RADIUS
    }

    /**
     * @return {@code true} if the current preference is related to corner radius of the vertical widget background.
     * {@code false} otherwise.
     */
    private fun isVerticalWidgetBackgroundCornerRadius(): Boolean {
        return key == KEY_VERTICAL_WIDGET_BACKGROUND_CORNER_RADIUS
    }

    /**
     * @return {@code true} if the current preference is related to shake intensity. {@code false} otherwise.
     */
    private fun isShakeIntensityPreference(): Boolean {
        return key == KEY_SHAKE_INTENSITY
    }

    /**
     * @return {@code true} if the current preference is related to timer shake intensity. {@code false} otherwise.
     */
    private fun isTimerShakeIntensityPreference(): Boolean {
        return key == KEY_TIMER_SHAKE_INTENSITY
    }

    /**
     * @return {@code true} if the current preference is related to shadow offset for timers. {@code false} otherwise.
     */
    private fun isTimerShadowOffsetPreference(): Boolean {
        return key == KEY_TIMER_SHADOW_OFFSET
    }

    /**
     * @return {@code true} if the current preference is related to blur intensity for timers. {@code false} otherwise.
     */
    private fun isTimerBlurIntensityPreference(): Boolean {
        return key == KEY_TIMER_BLUR_INTENSITY
    }

    /**
     * @return {@code true} if the current preference is related to the analog clock size. {@code false} otherwise.
     */
    private fun isAnalogClockSizePreference(): Boolean {
        return key == KEY_ANALOG_CLOCK_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the font size of the clock. {@code false} otherwise.
     */
    private fun isDigitalClockFontSizePreference(): Boolean {
        return key == KEY_DIGITAL_CLOCK_FONT_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the alarm analog clock size. {@code false} otherwise.
     */
    private fun isAlarmAnalogClockSizePreference(): Boolean {
        return key == KEY_ALARM_ANALOG_CLOCK_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the font size of the alarm clock. {@code false} otherwise.
     */
    private fun isAlarmDigitalClockFontSizePreference(): Boolean {
        return key == KEY_ALARM_DIGITAL_CLOCK_FONT_SIZE
    }

    /**
     * @return {@code true} if the current preference is related to the alarm title font size. {@code false} otherwise.
     */
    private fun isAlarmTitleFontSizePreference(): Boolean {
        return key == KEY_ALARM_TITLE_FONT_SIZE_PREF
    }

    /**
     * @return {@code true} if the current preference is related to shadow offset for alarms. {@code false} otherwise.
     */
    private fun isAlarmShadowOffsetPreference(): Boolean {
        return key == KEY_ALARM_SHADOW_OFFSET
    }

    /**
     * @return {@code true} if the current preference is related to blur intensity for alarms. {@code false} otherwise.
     */
    private fun isAlarmBlurIntensityPreference(): Boolean {
        return key == KEY_ALARM_BLUR_INTENSITY
    }

    /**
     * @return {@code true} if the current preference is related to the slide zone height on the triggered alarm view.
     * {@code false} otherwise.
     */
    private fun isSlideZoneHeightPreference(): Boolean {
        return key == KEY_SLIDE_ZONE_HEIGHT
    }

    /**
     * @return {@code true} if the current preference is related to volume when an external audio device is connected.
     * {@code false} otherwise.
     */
    private fun isExternalAudioDeviceVolumePreference(): Boolean {
        return key == KEY_EXTERNAL_AUDIO_DEVICE_VOLUME
    }

    /**
     * Plays ringtone preview if preference is "External audio device volume" or if there is an external audio device connected.
     */
    private fun startRingtonePreviewForExternalAudioDevices() {
        if (!isExternalAudioDeviceVolumePreference()
            || !RingtoneUtils.hasExternalAudioDeviceConnected(context, SettingsDAO.isAutoRoutingToExternalAudioDevice(mPrefs))) {
            return
        }

        if (mRingtoneStopRunnable != null) {
            mRingtoneHandler.removeCallbacks(mRingtoneStopRunnable!!)
        }

        // If we are not currently playing, start.
        var ringtoneUri: Uri = DataModel.getDataModel().getAlarmRingtoneUriFromSettings()
        if (RingtoneUtils.isRandomRingtone(ringtoneUri)) {
            ringtoneUri = RingtoneUtils.getRandomRingtoneUri()
        } else if (RingtoneUtils.isRandomCustomRingtone(ringtoneUri)) {
            ringtoneUri = RingtoneUtils.getRandomCustomRingtoneUri()
        }

        val playerConfig = RingtonePlayer.Config(
            SettingsDAO.isAutoRoutingToExternalAudioDevice(mPrefs),
            SettingsDAO.shouldUseCustomMediaVolume(mPrefs),
            SettingsDAO.getExternalAudioDeviceVolumeValue(mPrefs)
        )

        val klaxonConfig = RingtonePreviewKlaxon.Config(
            SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs),
            playerConfig
        )

        RingtonePreviewKlaxon.start(ringtoneUri, klaxonConfig)

        mIsPreviewPlaying = true

        mRingtoneStopRunnable = Runnable { stopRingtonePreviewForExternalAudioDevices() }

        // Stop the preview after 5 seconds
        mRingtoneHandler.postDelayed(mRingtoneStopRunnable!!, RingtoneUtils.ALARM_PREVIEW_DURATION_MS)
    }

    /**
     * Stops playing the ringtone preview if it is currently playing.
     */
    fun stopRingtonePreviewForExternalAudioDevices() {
        if (!mIsPreviewPlaying) {
            return
        }

        if (mRingtoneStopRunnable != null) {
            mRingtoneHandler.removeCallbacks(mRingtoneStopRunnable!!)
        }

        RingtonePreviewKlaxon.stop(SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs))

        mIsPreviewPlaying = false
    }

    companion object {
        private const val MIN_FONT_SIZE_VALUE = 20
        private const val MIN_CORNER_RADIUS_VALUE = 0
        private const val MIN_SHAKE_INTENSITY_VALUE = DEFAULT_SHAKE_INTENSITY
        private const val MIN_TIMER_SHAKE_INTENSITY_VALUE = DEFAULT_TIMER_SHAKE_INTENSITY
        private const val MIN_BRIGHTNESS_VALUE = 0
        private const val MIN_EXTERNAL_AUDIO_DEVICE_VOLUME = 10
        private const val MIN_SHADOW_OFFSET_VALUE = 1
        private const val MIN_ANALOG_CLOCK_SIZE_VALUE = 1
        private const val MIN_FAB_SIZE_VALUE = 40
        private const val MIN_CITY_TEXT_VALUE = 10
        private const val MIN_SLIDE_ZONE_HEIGHT = 60

        // The max values below correspond to the max values defined in the preferences XML files.
        private const val MAX_BRIGHTNESS_VALUE = 100
        private const val MAX_CORNER_RADIUS_VALUE = 100
        private const val MAX_SHAKE_INTENSITY_VALUE = 55
        private const val MAX_TIMER_SHAKE_INTENSITY_VALUE = 55
        private const val MAX_SHADOW_OFFSET_VALUE = 20
        private const val MAX_BLUR_INTENSITY_VALUE = 100
        private const val MAX_EXTERNAL_AUDIO_DEVICE_VOLUME = 100
        private const val MAX_ANALOG_CLOCK_SIZE_VALUE = 100
        private const val MAX_FONT_SIZE_VALUE = 200
        private const val MAX_FAB_SIZE_VALUE = 80
        private const val MAX_CITY_TEXT_VALUE = 30
        private const val MAX_SLIDE_ZONE_HEIGHT = 120
    }
}
