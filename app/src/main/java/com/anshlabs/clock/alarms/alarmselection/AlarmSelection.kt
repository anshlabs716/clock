/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms.alarmselection

import com.anshlabs.clock.provider.Alarm

data class AlarmSelection(val mAlarm: Alarm) {

    /**
     * Created a new selectable item with a visual label and an id.
     * id corresponds to the Alarm id
     */
    fun getAlarm(): Alarm {
        return mAlarm
    }
}
