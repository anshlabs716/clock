// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.alarms

import android.app.Activity
import android.content.Intent
import android.os.Bundle

import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.utils.AlarmUtils

/**
 * Transparent activity that allows a web task to be launched from the notification before dismissing/snoozing the alarm.
 */
class AlarmActionRoutingActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val intent = getIntent()

        val broadcastIntent = Intent(intent)
        broadcastIntent.setClass(this, AlarmStateManager::class.java)
        broadcastIntent.setFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        sendBroadcast(broadcastIntent)

        val data = intent.data
        if (data != null) {
            val instanceId = AlarmInstance.getId(data)
            val instance = AlarmInstance.getInstance(contentResolver, instanceId)

            if (instance != null) {
                val alarm = Alarm.getAlarm(contentResolver, instance.mAlarmId!!)
                if (alarm != null) {
                    AlarmUtils.launchTask(this, alarm)
                }
            }
        }

        finish()
    }
}
