/*
 * Copyright (C) 2008 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.base

import android.annotation.SuppressLint
import android.content.Context
import android.os.PowerManager

/**
 * Utility class to hold wake lock in app.
 */
class AlarmAlertWakeLock {

    companion object {
        private const val TAG = "com.anshlabs.clock:AlarmAlertWakeLock"

        private var sCpuWakeLock: PowerManager.WakeLock? = null

        @JvmStatic
        fun createPartialWakeLock(context: Context): PowerManager.WakeLock {
            val pm = context.applicationContext.getSystemService(PowerManager::class.java)
            return pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG)
        }

        @SuppressLint("WakelockTimeout")
        @JvmStatic
        @Synchronized
        fun acquireCpuWakeLock(context: Context) {
            if (sCpuWakeLock != null && sCpuWakeLock!!.isHeld) {
                return
            }

            if (sCpuWakeLock == null) {
                sCpuWakeLock = createPartialWakeLock(context)
                sCpuWakeLock!!.setReferenceCounted(false)
            }

            sCpuWakeLock!!.acquire()
        }

        @JvmStatic
        fun releaseCpuLock() {
            if (sCpuWakeLock != null) {
                if (sCpuWakeLock!!.isHeld) {
                    sCpuWakeLock!!.release()
                }
                sCpuWakeLock = null
            }
        }
    }
}
