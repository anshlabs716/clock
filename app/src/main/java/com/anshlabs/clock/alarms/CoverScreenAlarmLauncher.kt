// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.alarms

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DeviceProductInfo
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Display

import androidx.annotation.RequiresApi

import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.SdkUtils

/**
 * Experimental. On some flip phones (e.g. Motorola Razr) SystemUI does not launch the full-screen intent
 * when the phone is folded, it only shows a heads-up on the cover screen.
 * <p>
 * If the user allowed "Display over other apps" and the phone looks folded, we start AlarmActivity
 * ourselves on the cover display.
 * <p>
 * The cover display is the only non-default display that looks like a built-in panel: not private,
 * secure, supports protected buffers and reports a built-in connection (API 31+). The built-in
 * connection check is what rules out HDMI and USB-C screens, their public flags look the same as the
 * cover screen. The flag checks rule out virtual displays (cast, screen recording, Android Auto).
 * <p>
 * Folded is decided like this, always with the default display OFF:
 * <ul>
 *     <li>the hinge angle sensor says closed: launch, whatever the cover display state is
 *     (AlarmActivity turns the screen on);</li>
 *     <li>no hinge sensor or no answer in time: wait up to [POLL_TIMEOUT_MS] for the cover
 *     display to be ON or dozing, since the system turns it on for the alarm notification.</li>
 * </ul>
 */
class CoverScreenAlarmLauncher private constructor() {

    /**
     * A launch still waiting for the hinge angle or the display state. Main thread only.
     */
    class PendingLaunch internal constructor(instanceId: Long) {
        internal val mInstanceId: Long = instanceId
        // Token for all posted callbacks, so cancel() removes only ours.
        internal val mToken: Any = Any()
        internal val mHandler = Handler(Looper.getMainLooper())
        internal var mSensorManager: SensorManager? = null
        internal var mListener: SensorEventListener? = null
        // Set once launched, skipped or canceled.
        internal var mDone = false

        /**
         * Stops waiting: unregisters the hinge listener and removes posted callbacks. Safe to call
         * more than once, and after the launch already happened.
         */
        fun cancel() {
            mHandler.removeCallbacksAndMessages(mToken)
            if (mSensorManager != null && mListener != null) {
                mSensorManager!!.unregisterListener(mListener)
                mSensorManager = null
                mListener = null
            }

            if (!mDone) {
                mDone = true
                LogUtils.i("CoverScreen: cancelled pending launch for instance %d", mInstanceId)
            }
        }

        fun postDelayed(runnable: Runnable, delayMs: Long) {
            mHandler.postAtTime(runnable, mToken, SystemClock.uptimeMillis() + delayMs)
        }
    }

    companion object {

        private const val HINGE_CLOSED_MAX_DEGREES = 30f
        private const val HINGE_TIMEOUT_MS: Long = 500
        private const val POLL_INTERVAL_MS: Long = 100
        private const val POLL_TIMEOUT_MS: Long = 1500

        /**
         * Starts AlarmActivity on the cover display if the phone looks folded and the user allowed it.
         * Works asynchronously on the main thread, never blocks the caller.
         *
         * @return the pending launch, so the caller can cancel it when the alarm stops; `null` if
         * nothing was started.
         */
        @JvmStatic
        internal fun launchIfFolded(service: AlarmService, instance: AlarmInstance): PendingLaunch? {
            return try {
                if (!SdkUtils.isAtLeastAndroid12()) {
                    LogUtils.i("CoverScreen: skip, needs Android 12 to check for a built-in display")
                    return null
                }

                if (!Settings.canDrawOverlays(service)) {
                    LogUtils.i("CoverScreen: skip, 'Display over other apps' is not allowed")
                    return null
                }

                if (!hasBuiltInSecondDisplay(service)) {
                    LogUtils.i("CoverScreen: skip, no built-in second display found")
                    return null
                }

                val pending = PendingLaunch(instance.mId)
                val sensorManager = service.getSystemService(SensorManager::class.java)
                var hinge: Sensor? = if (sensorManager != null) sensorManager.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE) else null
                if (hinge == null && sensorManager != null) {
                    hinge = sensorManager.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE, true)
                }

                if (hinge == null) {
                    LogUtils.i("CoverScreen: no hinge angle sensor, checking display states")
                    pollDisplayStates(service, instance, pending, SystemClock.elapsedRealtime())
                } else {
                    readHingeAngle(service, instance, pending, sensorManager, hinge)
                }
                pending
            } catch (e: Exception) {
                LogUtils.e("CoverScreen: direct launch failed", e)
                null
            }
        }

        /**
         * Reads the first hinge angle event (on-change sensors report their current value when
         * registered), then decides. Falls back to the display states on timeout.
         */
        @RequiresApi(31)
        @JvmStatic
        private fun readHingeAngle(service: AlarmService, instance: AlarmInstance,
                                   pending: PendingLaunch, sensorManager: SensorManager,
                                   hinge: Sensor) {

            // Set by the first event or the timeout, so only one of them decides.
            val done = booleanArrayOf(false)

            val listener: SensorEventListener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (done[0] || pending.mDone) {
                        return
                    }

                    done[0] = true
                    sensorManager.unregisterListener(this)
                    pending.mHandler.removeCallbacksAndMessages(pending.mToken)

                    val angle = event.values[0]
                    if (angle > HINGE_CLOSED_MAX_DEGREES) {
                        pending.mDone = true
                        LogUtils.i("CoverScreen: skip, hinge angle %.1f means open", angle)
                        return
                    }

                    LogUtils.i("CoverScreen: hinge angle %.1f means closed", angle)
                    runSafely {
                        val cover = findCoverDisplay(service)
                        if (cover != null) {
                            launch(service, instance, pending, cover)
                        } else {
                            pending.mDone = true
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                }
            }

            pending.postDelayed({
                if (done[0] || pending.mDone) {
                    return@postDelayed
                }

                done[0] = true
                sensorManager.unregisterListener(listener)
                LogUtils.i("CoverScreen: no hinge angle after %d ms, checking display states", HINGE_TIMEOUT_MS)
                runSafely { pollDisplayStates(service, instance, pending, SystemClock.elapsedRealtime()) }
            }, HINGE_TIMEOUT_MS)

            pending.mSensorManager = sensorManager
            pending.mListener = listener
            if (!sensorManager.registerListener(listener, hinge, SensorManager.SENSOR_DELAY_NORMAL, pending.mHandler)) {
                pending.mHandler.removeCallbacksAndMessages(pending.mToken)
                LogUtils.i("CoverScreen: hinge angle sensor registration failed, checking display states")
                pollDisplayStates(service, instance, pending, SystemClock.elapsedRealtime())
            }
        }

        /**
         * Fallback without hinge angle: launches once the cover display is ON or dozing,
         * checking again every [POLL_INTERVAL_MS] while it is OFF.
         */
        @RequiresApi(31)
        @JvmStatic
        private fun pollDisplayStates(service: AlarmService, instance: AlarmInstance,
                                      pending: PendingLaunch, startTime: Long) {

            if (pending.mDone) {
                return
            }

            val cover = findCoverDisplay(service)
            if (cover == null) {
                pending.mDone = true
                return
            }

            val state = cover.state
            if (state == Display.STATE_ON || state == Display.STATE_DOZE || state == Display.STATE_DOZE_SUSPEND) {
                launch(service, instance, pending, cover)
                return
            }

            val elapsed = SystemClock.elapsedRealtime() - startTime
            if (elapsed >= POLL_TIMEOUT_MS) {
                pending.mDone = true
                LogUtils.i("CoverScreen: skip, cover displayId=%d still %s after %d ms",
                    cover.displayId, stateToString(state), elapsed)
                return
            }

            if (service.isNotFiring(instance.mId)) {
                pending.mDone = true
                LogUtils.i("CoverScreen: skip, instance %d is no longer firing", instance.mId)
                return
            }

            pending.postDelayed({ runSafely { pollDisplayStates(service, instance, pending, startTime) } },
                POLL_INTERVAL_MS)
        }

        @RequiresApi(31)
        @JvmStatic
        private fun launch(service: AlarmService, instance: AlarmInstance,
                           pending: PendingLaunch, cover: Display) {

            if (pending.mDone) {
                return
            }

            pending.mDone = true

            if (service.isNotFiring(instance.mId)) {
                LogUtils.i("CoverScreen: skip, instance %d is no longer firing", instance.mId)
                return
            }

            val intent = AlarmNotifications.createFullScreenIntent(service, instance)
            val options = ActivityOptions.makeBasic()
            // Without a display id the system uses the default display, which is off when folded.
            options.launchDisplayId = cover.displayId
            LogUtils.i("CoverScreen: starting AlarmActivity for instance %d on displayId=%d (%s)",
                instance.mId, cover.displayId, stateToString(cover.state))
            service.startActivity(intent, options.toBundle())
        }

        @JvmStatic
        private fun runSafely(runnable: Runnable) {
            try {
                runnable.run()
            } catch (e: Exception) {
                LogUtils.e("CoverScreen: direct launch failed", e)
            }
        }

        /**
         * Used by the settings screen to decide whether to show the cover screen permission.
         *
         * @return `true` if a non-default display looks like a built-in panel, whatever its state.
         */
        @JvmStatic
        fun hasBuiltInSecondDisplay(context: Context): Boolean {
            if (!SdkUtils.isAtLeastAndroid12()) {
                return false
            }

            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager?
            if (dm == null) {
                return false
            }

            for (display in dm.displays) {
                if (display.displayId != Display.DEFAULT_DISPLAY && getBuiltInRejectReason(display) == null) {
                    return true
                }
            }

            return false
        }

        /**
         * @return the only non-default built-in display, whatever its state, if the default display is OFF.
         * Otherwise `null`. Logs why it skips.
         */
        @RequiresApi(31)
        @JvmStatic
        private fun findCoverDisplay(context: Context): Display? {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager?
            if (dm == null) {
                LogUtils.i("CoverScreen: skip, no DisplayManager")
                return null
            }

            var defaultDisplay: Display? = null
            var coverDisplay: Display? = null
            var candidates = 0

            for (display in dm.displays) {
                val isDefault = display.displayId == Display.DEFAULT_DISPLAY
                val rejectReason = if (isDefault) null else getBuiltInRejectReason(display)

                if (isDefault) {
                    defaultDisplay = display
                } else if (rejectReason == null) {
                    candidates++
                    coverDisplay = display
                }
            }

            if (defaultDisplay == null) {
                LogUtils.i("CoverScreen: skip, default display not found")
                return null
            }

            if (defaultDisplay.state != Display.STATE_OFF) {
                LogUtils.i("CoverScreen: skip, default display is %s, not OFF", stateToString(defaultDisplay.state))
                return null
            }

            if (candidates != 1) {
                LogUtils.i("CoverScreen: skip, found %d cover display candidates, need exactly 1", candidates)
                return null
            }

            return coverDisplay
        }

        /**
         * @return why the given display doesn't look like a built-in panel, or `null` if it does.
         */
        @RequiresApi(31)
        @JvmStatic
        private fun getBuiltInRejectReason(display: Display): String? {
            val flags = display.flags
            if (flags and Display.FLAG_PRIVATE != 0) {
                return "private"
            }

            if (flags and Display.FLAG_SECURE == 0) {
                return "not secure"
            }

            if (flags and Display.FLAG_SUPPORTS_PROTECTED_BUFFERS == 0) {
                return "no protected buffers"
            }

            val productInfo = display.deviceProductInfo
            if (productInfo == null) {
                return "no product info"
            }

            if (productInfo.connectionToSinkType != DeviceProductInfo.CONNECTION_TO_SINK_BUILT_IN) {
                return "not built-in"
            }

            return null
        }

        private fun stateToString(state: Int): String {
            return when (state) {
                Display.STATE_OFF -> "OFF"
                Display.STATE_ON -> "ON"
                Display.STATE_DOZE -> "DOZE"
                Display.STATE_DOZE_SUSPEND -> "DOZE_SUSPEND"
                Display.STATE_VR -> "VR"
                Display.STATE_ON_SUSPEND -> "ON_SUSPEND"
                else -> "UNKNOWN(" + state + ")"
            }
        }
    }
}
