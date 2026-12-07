/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms

import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.utils.Utils

import java.util.Locale

class AlarmItemHolder(alarm: Alarm, alarmInstance: AlarmInstance, locale: Locale,
                      alarmTimeClickHandler: AlarmTimeClickHandler) {

    @JvmField
    val item: Alarm = alarm
    @JvmField
    val itemId: Long = alarm.id
    @JvmField
    val cleanedLabel: String
    private val mAlarmTimeClickHandler: AlarmTimeClickHandler = alarmTimeClickHandler
    private val mAlarmInstance: AlarmInstance = alarmInstance

    init {
        val label = alarm.label
        cleanedLabel = if (label != null) {
            Utils.removeSpecialCharacters(label).lowercase(locale)
        } else {
            ""
        }
    }

    fun getAlarmTimeClickHandler(): AlarmTimeClickHandler {
        return mAlarmTimeClickHandler
    }

    fun getAlarmInstance(): AlarmInstance {
        return mAlarmInstance
    }

}
