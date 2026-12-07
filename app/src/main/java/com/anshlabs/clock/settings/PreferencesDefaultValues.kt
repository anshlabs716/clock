// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.content.Context
import android.graphics.Color

import com.google.android.material.color.MaterialColors

import java.util.Calendar

object PreferencesDefaultValues {

    // **************
    // ** SETTINGS **
    // **************

    // About
    const val DEFAULT_DISPLAY_DEBUG_SETTINGS = false

    // Interface
    const val SYSTEM_THEME = "0"
    const val LIGHT_THEME = "1"
    const val DARK_THEME = "2"
    const val DEFAULT_DARK_MODE = "0"
    const val AMOLED_DARK_MODE = "1"
    const val DEFAULT_ACCENT_COLOR = "0"
    const val BLUE_GRAY_ACCENT_COLOR = "1"
    const val BROWN_ACCENT_COLOR = "2"
    const val GREEN_ACCENT_COLOR = "3"
    const val INDIGO_ACCENT_COLOR = "4"
    const val ORANGE_ACCENT_COLOR = "5"
    const val PINK_ACCENT_COLOR = "6"
    const val RED_ACCENT_COLOR = "7"
    const val BLACK_ACCENT_COLOR = "8"
    const val PURPLE_ACCENT_COLOR = "9"
    const val YELLOW_ACCENT_COLOR = "10"
    const val BLUE_ACCENT_COLOR = "11"
    const val DEFAULT_AUTO_NIGHT_ACCENT_COLOR = true
    const val DEFAULT_NIGHT_ACCENT_COLOR = "0"
    const val DEFAULT_CARD_BACKGROUND = true
    const val DEFAULT_CARD_BORDER = false
    const val DEFAULT_SYSTEM_LANGUAGE_CODE = "system_language_code"
    const val DEBUG_LANGUAGE_CODE = "en-US"
    const val DEFAULT_TAB_TO_DISPLAY = "-1"
    const val DEFAULT_TAB_TO_DISPLAY_INTEGER = -1
    const val TAB_TO_DISPLAY_ALARM = "0"
    const val TAB_TO_DISPLAY_CLOCK = "1"
    const val TAB_TO_DISPLAY_TIMER = "2"
    const val TAB_TO_DISPLAY_STOPWATCH = "3"
    const val DEFAULT_VIBRATIONS = false
    const val DEFAULT_TOOLBAR_TITLE = true
    const val DEFAULT_CENTRAL_FAB_SIZE = 70
    const val DEFAULT_SIDE_FAB_SIZE = 50
    const val VISIBLE_TAB_ALARM = "alarm"
    const val VISIBLE_TAB_CLOCK = "clock"
    const val VISIBLE_TAB_TIMER = "timer"
    const val VISIBLE_TAB_STOPWATCH = "stopwatch"
    @JvmField
    val DEFAULT_VISIBLE_TABS: Set<String> = setOf(
        VISIBLE_TAB_ALARM,
        VISIBLE_TAB_CLOCK,
        VISIBLE_TAB_TIMER,
        VISIBLE_TAB_STOPWATCH
    )
    const val DEFAULT_TAB_TITLE_VISIBILITY = "0"
    const val TAB_TITLE_VISIBILITY_NEVER = "1"
    const val DEFAULT_TAB_INDICATOR = true
    const val DEFAULT_TAB_ANIMATION = "tab_animation_default"
    const val TAB_ANIMATION_CUBE = "tab_animation_cube"
    const val TAB_ANIMATION_DEPTH = "tab_animation_depth"
    const val TAB_ANIMATION_FLIP = "tab_animation_flip"
    const val TAB_ANIMATION_GATE = "tab_animation_gate"
    const val TAB_ANIMATION_ZOOM_OUT = "tab_animation_zoom_out"
    const val DEFAULT_FADE_TRANSITIONS = false
    const val DEFAULT_KEEP_SCREEN_ON = false

    // Clock
    const val DEFAULT_CLOCK_STYLE = "digital"
    const val DEFAULT_DISPLAY_CLOCK_SECONDS = false
    const val DEFAULT_TEXT_UPPERCASE_DISPLAYED = false
    const val DEFAULT_CLOCK_TAB_TEXT_SIZE = 16
    const val DEFAULT_CITY_NAME_SIZE = 18
    const val DEFAULT_CITY_DIGITAL_CLOCK_SIZE = 24
    const val DEFAULT_SORT_CITIES_BY_ASCENDING_TIME_ZONE = "0"
    const val SORT_CITIES_BY_DESCENDING_TIME_ZONE = "1"
    const val SORT_CITIES_BY_NAME = "2"
    const val SORT_CITIES_MANUALLY = "3"
    const val DEFAULT_ENABLE_CITY_NOTE = false
    const val DEFAULT_AUTO_HOME_CLOCK = true
    @JvmField
    val DEFAULT_HOME_TIME_ZONE: String? = null

    // Alarm
    const val DEFAULT_TIME_PICKER_STYLE = "analog"
    const val SPINNER_TIME_PICKER_STYLE = "spinner"
    const val DEFAULT_DATE_PICKER_STYLE = "calendar"
    const val SPINNER_DATE_PICKER_STYLE = "spinner"
    const val DEFAULT_AUTO_SILENCE_DURATION = 600
    const val DEFAULT_ALARM_SNOOZE_DURATION = 10
    const val ALARM_SNOOZE_DURATION_DISABLED = -1
    const val DEFAULT_MISSED_ALARM_REPEAT_LIMIT = "-1"
    const val DEFAULT_ALARM_VOLUME = 5
    const val DEFAULT_ADVANCED_AUDIO_PLAYBACK = false
    const val DEFAULT_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE = false
    const val DEFAULT_SYSTEM_MEDIA_VOLUME = true
    const val DEFAULT_EXTERNAL_AUDIO_DEVICE_VOLUME = 70
    const val DEFAULT_VOLUME_BEHAVIOR = "-1"
    const val VOLUME_BEHAVIOR_CHANGE_VOLUME = "0"
    const val VOLUME_BEHAVIOR_SNOOZE = "1"
    const val VOLUME_BEHAVIOR_DISMISS = "2"
    const val VOLUME_BEHAVIOR_MUTE = "3"
    const val DEFAULT_POWER_BEHAVIOR = "0"
    const val POWER_BEHAVIOR_SNOOZE = "1"
    const val POWER_BEHAVIOR_DISMISS = "2"
    const val POWER_BEHAVIOR_MUTE = "3"
    const val DEFAULT_HEADPHONES_BUTTON_BEHAVIOR = "0"
    const val HEADPHONES_BUTTON_BEHAVIOR_SNOOZE = "1"
    const val HEADPHONES_BUTTON_BEHAVIOR_DISMISS = "2"
    const val HEADPHONES_BUTTON_BEHAVIOR_MUTE = "3"
    const val DEFAULT_FLIP_ACTION = "0"
    const val DEFAULT_SHAKE_ACTION = "0"
    const val DEFAULT_SHAKE_INTENSITY = 16
    const val DEFAULT_MATH_HARDNESS_LEVEL = "off"
    const val MATH_HARDNESS_LEVEL_EASY = "easy"
    const val MATH_HARDNESS_LEVEL_NORMAL = "normal"
    const val MATH_HARDNESS_LEVEL_HARD = "hard"
    const val DEFAULT_SORT_BY_ALARM_TIME = "0"
    const val SORT_ALARM_BY_NEXT_ALARM_TIME = "1"
    const val SORT_ALARM_BY_NAME = "2"
    const val SORT_ALARM_BY_DESCENDING_CREATION_ORDER = "3"
    const val SORT_ALARM_BY_ASCENDING_CREATION_ORDER = "4"
    const val SORT_ALARM_MANUALLY = "5"
    const val DEFAULT_DISPLAY_ENABLED_ALARMS_FIRST = false
    const val DEFAULT_DISPLAY_LOCKED_ALARMS_FIRST = false
    const val DEFAULT_ENABLE_ALARM_SORTING_BY_CATEGORY = false
    const val DEFAULT_SWITCH_TO_NEW_CATEGORY = true
    const val DEFAULT_DISPLAY_ENABLED_ALARM_BADGE = false
    const val DEFAULT_DELETE_ALARMS_WITH_CATEGORY = false
    const val DEFAULT_DISPLAY_CATEGORY_NAVIGATION_BUTTONS = true
    const val VISIBLE_SCHEDULE_ALARM = "schedule_alarm"
    const val VISIBLE_PAUSE_ALARM = "pause_alarm"
    const val VISIBLE_TIME_ZONE = "time_zone"
    const val VISIBLE_ALARM_VIBRATE = "alarm_vibrate"
    const val VISIBLE_VIBRATION_PATTERN = "vibration_pattern"
    const val VISIBLE_ALARM_FLASH = "alarm_flash"
    const val VISIBLE_DELETE_OCCASIONAL_ALARM = "delete_occasional_alarm"
    const val VISIBLE_DISABLE_DND = "disable_dnd"
    const val VISIBLE_AUTO_SILENCE = "auto_silence"
    const val VISIBLE_SNOOZE_DURATION = "snooze_duration"
    const val VISIBLE_MISSED_ALARM_REPEAT_LIMIT = "missed_alarm_repeat_limit"
    const val VISIBLE_MATH_HARDNESS_LEVEL = "math_hardness_level"
    const val VISIBLE_CRESCENDO_DURATION = "crescendo_duration"
    const val VISIBLE_VOLUME = "volume"
    const val VISIBLE_TASK = "task"
    const val VISIBLE_BACKGROUND_IMAGE = "background_image"
    const val VISIBLE_LOCK = "lock"
    @JvmField
    val DEFAULT_ALARM_FEATURES_TO_DISPLAY: Set<String> = setOf(
        VISIBLE_SCHEDULE_ALARM,
        VISIBLE_PAUSE_ALARM,
        VISIBLE_TIME_ZONE,
        VISIBLE_ALARM_VIBRATE,
        VISIBLE_VIBRATION_PATTERN,
        VISIBLE_ALARM_FLASH,
        VISIBLE_DELETE_OCCASIONAL_ALARM,
        VISIBLE_DISABLE_DND,
        VISIBLE_AUTO_SILENCE,
        VISIBLE_SNOOZE_DURATION,
        VISIBLE_MISSED_ALARM_REPEAT_LIMIT,
        VISIBLE_MATH_HARDNESS_LEVEL,
        VISIBLE_CRESCENDO_DURATION,
        VISIBLE_VOLUME,
        VISIBLE_TASK,
        VISIBLE_BACKGROUND_IMAGE,
        VISIBLE_LOCK
    )
    const val DEFAULT_ENABLE_ALARM_FAB_LONG_PRESS = false
    @JvmField
    val DEFAULT_WEEK_START: String = Calendar.getInstance().getFirstDayOfWeek().toString()
    const val DEFAULT_DISPLAY_DISMISS_BUTTON = false
    const val DEFAULT_ALARM_NOTIFICATION_REMINDER = 30
    const val DEFAULT_DISPLAY_TIME_REMAINING_UNTIL_NEXT_ALARM = false
    const val DEFAULT_VIBRATION_START_DELAY = 0
    const val DEFAULT_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT = false
    const val DEFAULT_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS = false
    const val DEFAULT_DISABLE_DND_FOR_TRIGGERED_ALARM = false
    const val DEFAULT_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM = false
    const val DEFAULT_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT = false
    const val DEFAULT_DISPLAY_LOW_ALARM_VOLUME_WARNING = true

    // Alarm Display Customization
    const val DEFAULT_DISPLAY_ALARM_SECOND_HAND = true
    const val DEFAULT_SWIPE_ACTION = true
    const val DEFAULT_SLIDE_ZONE_HEIGHT = 80
    const val DEFAULT_DISPLAY_SNOOZE_SELECTOR = false
    @JvmField
    val DEFAULT_ALARM_BACKGROUND_AMOLED_COLOR: Int = Color.BLACK
    @JvmField
    val DEFAULT_SLIDE_ZONE_COLOR: Int = Color.parseColor("#FF2E3337")
    @JvmField
    val DEFAULT_ALARM_CLOCK_COLOR: Int = Color.WHITE
    @JvmField
    val DEFAULT_ALARM_TITLE_COLOR: Int = Color.WHITE
    @JvmField
    val DEFAULT_SNOOZE_TITLE_COLOR: Int = Color.WHITE
    @JvmField
    val DEFAULT_DISMISS_TITLE_COLOR: Int = Color.WHITE
    @JvmField
    val DEFAULT_SNOOZE_ZONE_COLOR: Int = Color.parseColor("#80FFFFFF")
    @JvmField
    val DEFAULT_SNOOZE_BUTTON_COLOR: Int = Color.parseColor("#80FFFFFF")
    @JvmField
    val DEFAULT_SNOOZE_TEXT_COLOR: Int = Color.parseColor("#FFFFFFFF")
    const val DEFAULT_ALARM_TITLE_FONT_SIZE_PREF = 30
    @JvmField
    val DEFAULT_ALARM_SHADOW_COLOR: Int = Color.parseColor("#80FFFFFF")
    @JvmField
    val DEFAULT_RINGTONE_TITLE_COLOR: Int = Color.WHITE
    const val DEFAULT_ALARM_BACKGROUND_IMAGE = ""
    const val DEFAULT_BLUR_INTENSITY = 0

    @JvmStatic
    fun getDefaultAlarmInversePrimaryColor(context: Context): Int {
        return MaterialColors.getColor(context, com.google.android.material.R.attr.colorPrimaryInverse, Color.BLACK)
    }

    // Timer
    const val DEFAULT_TIMER_CREATION_VIEW_STYLE = "keypad"
    const val TIMER_CREATION_VIEW_SPINNER_STYLE = "spinner"
    const val DEFAULT_DISPLAY_COMPACT_TIMERS = false
    const val DEFAULT_DISPLAY_TIMER_DELETE_BUTTON = false
    const val DEFAULT_DISPLAY_TIMER_END_TIME = false
    const val DEFAULT_INVERT_TIMER_BUTTON_POSITIONS = false
    const val DEFAULT_TRANSPARENT_BACKGROUND_FOR_EXPIRED_TIMER = false
    const val DEFAULT_DISPLAY_TIMER_STATE_INDICATOR = false
    @JvmField
    val DEFAULT_RUNNING_TIMER_INDICATOR_COLOR: Int = Color.parseColor("#FF99CC00")
    @JvmField
    val DEFAULT_PAUSED_TIMER_INDICATOR_COLOR: Int = Color.parseColor("#FFFFBB33")
    @JvmField
    val DEFAULT_EXPIRED_TIMER_INDICATOR_COLOR: Int = Color.parseColor("#FFFF4444")
    @JvmField
    val DEFAULT_MISSED_TIMER_INDICATOR_COLOR: Int = Color.parseColor("#FFAA66CC")
    const val DEFAULT_TIMER_AUTO_SILENCE_DURATION = 30 // 30 seconds
    const val DEFAULT_TIMER_VIBRATE = false
    @JvmField
    val DEFAULT_TIMER_RINGTONE_TITLE_COLOR: Int = Color.GRAY
    @JvmField
    val DEFAULT_TIMER_SHADOW_COLOR: Int = Color.parseColor("#BF888888")
    const val DEFAULT_TIMER_VOLUME_BUTTONS_ACTION = false
    const val DEFAULT_TIMER_POWER_BUTTON_ACTION = false
    const val DEFAULT_TIMER_HEADPHONES_BUTTON_ACTION = false
    const val DEFAULT_TIMER_FLIP_ACTION = false
    const val DEFAULT_TIMER_SHAKE_ACTION = false
    const val DEFAULT_TIMER_SHAKE_INTENSITY = 16
    const val VISIBLE_ADD_TIME = "add_time"
    const val VISIBLE_REMOVE_TIME = "remove_time"
    const val VISIBLE_TIMER_VIBRATE = "timer_vibrate"
    const val VISIBLE_TIMER_VIBRATION_PATTERN = "timer_vibration_pattern"
    const val VISIBLE_TIMER_FLASH = "timer_flash"
    const val VISIBLE_TURN_OFF_MEDIA = "turn_off_media"
    const val VISIBLE_DELETE_TIMER_AFTER_USE = "delete_timer_after_use"
    const val VISIBLE_TIMER_AUTO_SILENCE = "timer_auto_silence"
    const val VISIBLE_TIMER_CRESCENDO_DURATION = "timer_crescendo_duration"
    @JvmField
    val DEFAULT_TIMER_FEATURES_TO_DISPLAY: Set<String> = setOf(
        VISIBLE_ADD_TIME,
        VISIBLE_REMOVE_TIME,
        VISIBLE_TIMER_VIBRATE,
        VISIBLE_TIMER_VIBRATION_PATTERN,
        VISIBLE_TIMER_FLASH,
        VISIBLE_TURN_OFF_MEDIA,
        VISIBLE_DELETE_TIMER_AFTER_USE,
        VISIBLE_TIMER_AUTO_SILENCE,
        VISIBLE_TIMER_CRESCENDO_DURATION
    )
    const val DEFAULT_SINGLE_TIMER_MODE = false
    const val DEFAULT_SORT_TIMER_MANUALLY = "0"
    const val SORT_TIMER_BY_ASCENDING_DURATION = "1"
    const val SORT_TIMER_BY_DESCENDING_DURATION = "2"
    const val SORT_TIMER_BY_NAME = "3"
    const val DEFAULT_TIMER_TIME_BUTTON_VALUE = 60
    const val TIMER_TIME_BUTTON_VALUE_ZERO = "0"
    const val DEFAULT_TURN_ON_BACK_FLASH_FOR_EXPIRED_TIMER = false

    // Stopwatch
    const val DEFAULT_SW_DISPLAY_MILLISECONDS = true
    const val DEFAULT_SW_ACTION = "0"
    const val SW_ACTION_START_PAUSE = "1"
    const val SW_ACTION_RESET = "2"
    const val SW_ACTION_LAP = "3"
    const val SW_ACTION_SHARE = "4"

    // Screensaver
    const val DEFAULT_DISPLAY_SCREENSAVER_CLOCK_SECONDS = false
    const val DEFAULT_DISPLAY_SCREENSAVER_BATTERY = false
    const val DEFAULT_SCREENSAVER_CLOCK_DYNAMIC_COLORS = false
    @JvmField
    val DEFAULT_SCREENSAVER_CUSTOM_COLOR: Int = Color.WHITE
    const val DEFAULT_SCREENSAVER_BRIGHTNESS = 40
    const val DEFAULT_SCREENSAVER_TEXT_UPPERCASE_DISPLAYED = false
    const val DEFAULT_SCREENSAVER_FORMATTING = false
    const val DEFAULT_SCREENSAVER_KEEP_SCREEN_ON = false

    // Common settings values
    const val DEFAULT_CLOCK_DIAL = "dial_with_numbers"
    const val CLOCK_DIAL_WITH_ROMAN_NUMBERS = "dial_with_roman_numbers"
    const val DEFAULT_CLOCK_DIAL_MATERIAL = "dial_sun"
    const val DEFAULT_CLOCK_SECOND_HAND = "default"
    const val CLOCK_SECOND_HAND_VINTAGE = "second_hand_vintage"
    const val CLOCK_SECOND_HAND_LOLLIPOP = "second_hand_lollipop"
    const val DEFAULT_DISPLAY_NEXT_ALARM = true
    const val DEFAULT_ENABLE_CITY_FLAG = false
    const val TIMEOUT_NEVER = -1
    const val TIMEOUT_END_OF_RINGTONE = -2
    const val DEFAULT_VOLUME_CRESCENDO_DURATION = 0
    const val DEFAULT_DISPLAY_ALARM_ACTION_MESSAGE = true
    const val DEFAULT_DISPLAY_ALARM_TITLE_ON_SINGLE_LINE = true
    const val DEFAULT_DISPLAY_RINGTONE_TITLE = false
    const val DEFAULT_DISPLAY_TEXT_SHADOW = false
    const val DEFAULT_SHADOW_OFFSET = 10
    const val DEFAULT_DIGITAL_CLOCK_FONT_SIZE = 70
    const val DEFAULT_ANALOG_CLOCK_SIZE = 70
    const val DEFAULT_VIBRATION_PATTERN = "default"
    const val VIBRATION_PATTERN_SOFT = "soft"
    const val VIBRATION_PATTERN_STRONG = "strong"
    const val VIBRATION_PATTERN_HEARTBEAT = "heartbeat"
    const val VIBRATION_PATTERN_ESCALATING = "escalating"
    const val VIBRATION_PATTERN_TICK_TOCK = "tick_tock"
    const val DEFAULT_PROXIMITY_SENSOR = false
    const val DEFAULT_LIVE_UPDATE_NOTIFICATIONS = false

    // Permission management
    const val DEFAULT_ENABLE_FOREGROUND_SERVICE = false

    // **************
    // ** WIDGETS **
    // **************

    // Analog Widget
    const val DEFAULT_ANALOG_WIDGET_CLOCK_DIAL = "default"
    const val ANALOG_WIDGET_CLOCK_DIAL_WITH_NUMBERS = "dial_with_numbers"
    const val ANALOG_WIDGET_CLOCK_DIAL_WITHOUT_NUMBERS = "dial_without_numbers"
    const val ANALOG_WIDGET_CLOCK_DIAL_WITH_ROMAN_NUMBERS = "dial_with_roman_numbers"
    const val ANALOG_WIDGET_CLOCK_DIAL_SUN = "dial_sun"
    const val ANALOG_WIDGET_CLOCK_DIAL_FLOWER = "dial_flower"

    // Digital Widget
    const val DEFAULT_DIGITAL_WIDGET_DISPLAY_SECONDS = false
    const val DEFAULT_DIGITAL_WIDGET_HIDE_AM_PM = false
    const val DEFAULT_DIGITAL_WIDGET_DISPLAY_BACKGROUND = true
    const val DEFAULT_DIGITAL_WIDGET_DISPLAY_DATE = true
    const val DEFAULT_DIGITAL_WIDGET_DISPLAY_TOP_DATE = false
    const val DEFAULT_DIGITAL_WIDGET_DISPLAY_NEXT_ALARM_TITLE = true
    const val DEFAULT_DIGITAL_WIDGET_WORLD_CITIES_DISPLAYED = true

    // Vertical Widget
    const val DEFAULT_VERTICAL_WIDGET_DISPLAY_DATE = true

    // Common widget values
    const val DEFAULT_WIDGET_TEXT_UPPERCASE_DISPLAYED = false
    const val DEFAULT_WIDGET_TEXT_SHADOW_DISPLAYED = false
    const val DEFAULT_ANALOG_WIDGET_WITH_SECOND_HAND = false
    const val DEFAULT_WIDGETS_DEFAULT_COLOR = true
    @JvmField
    val DEFAULT_WIDGETS_BACKGROUND_COLOR: Int = Color.parseColor("#70000000")
    const val DEFAULT_WIDGETS_CUSTOMIZE_BACKGROUND_CORNER_RADIUS = false
    const val DEFAULT_WIDGET_BACKGROUND_CORNER_RADIUS = 24
    @JvmField
    val DEFAULT_WIDGETS_CUSTOM_COLOR: Int = Color.WHITE
    const val DEFAULT_WIDGETS_FONT_SIZE = 70
    const val DEFAULT_WIDGETS_APPLY_HORIZONTAL_PADDING = true
}
