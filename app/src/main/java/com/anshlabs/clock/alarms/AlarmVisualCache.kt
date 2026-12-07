package com.anshlabs.clock.alarms

import android.os.SystemClock

import com.anshlabs.clock.provider.AlarmInstance

import java.util.concurrent.ConcurrentHashMap

/**
 * A lightweight, thread-safe in-memory cache to temporarily store dismissed and snoozed alarm states.
 *
 * <p>This bridges the visual gap between a background action triggered from a notification
 * and the delayed database update via CursorLoader. It ensures the UI instantly reflects
 * the correct state when the app is reopened, rather than displaying an outdated status.</p>
 */
class AlarmVisualCache {

    companion object {

        /**
         * Thread-safe map to store the alarm ID and the exact time it was dismissed
         */
        private val sDismissedAlarms = ConcurrentHashMap<Long, Long>()

        /**
         * Thread-safe map to store the next upcoming [AlarmInstance] for a recently dismissed repeating alarm.
         */
        private val sNextDismissedInstances = ConcurrentHashMap<Long, AlarmInstance>()

        /**
         * Thread-safe maps for snoozed alarms to hold the instance.
         */
        private val sSnoozedAlarms = ConcurrentHashMap<Long, AlarmInstance>()

        /**
         * Thread-safe maps for snoozed alarms to hold the instance creation timestamp.
         */
        private val sSnoozedTimestamps = ConcurrentHashMap<Long, Long>()

        /**
         * The CursorLoader can take several seconds to sync when waking up from background restrictions.
         * 10 seconds provides a safe margin for the cache to live.
         */
        private const val CACHE_EXPIRATION_MS: Long = 10000

        /**
         * Caches an alarm as recently dismissed along with its newly scheduled next instance,
         * allowing repeating alarms to immediately reflect their next occurrence in the UI
         * before the CursorLoader finishes reloading.
         *
         * @param alarmId      The ID of the dismissed alarm.
         * @param nextInstance The next upcoming [AlarmInstance] scheduled for this alarm,
         *                     or `null` if none exists (e.g., one-time alarm).
         */
        @JvmStatic
        fun cacheDismissedAlarm(alarmId: Long?, nextInstance: AlarmInstance?) {
            if (alarmId == null) {
                return
            }

            sDismissedAlarms[alarmId] = SystemClock.elapsedRealtime()
            sSnoozedAlarms.remove(alarmId)
            sSnoozedTimestamps.remove(alarmId)

            if (nextInstance != null) {
                sNextDismissedInstances[alarmId] = nextInstance
            } else {
                sNextDismissedInstances.remove(alarmId)
            }
        }

        /**
         * Caches the updated instance of a recently snoozed alarm with the current timestamp.
         *
         * @param alarmId         the unique identifier of the snoozed alarm
         * @param snoozedInstance the alarm instance containing the newly calculated snooze time
         */
        @JvmStatic
        fun cacheSnoozedAlarm(alarmId: Long, snoozedInstance: AlarmInstance) {
            sSnoozedAlarms[alarmId] = snoozedInstance
            sSnoozedTimestamps[alarmId] = SystemClock.elapsedRealtime()
        }

        /**
         * Checks if the given alarm was recently dismissed and is still within the cache expiration time.
         * Automatically cleans up expired entries to prevent memory leaks.
         *
         * @param alarmId the unique identifier of the alarm to check
         * @return `true` if the alarm was dismissed recently, `false` otherwise
         */
        @JvmStatic
        fun isDismissed(alarmId: Long): Boolean {
            val timestamp = sDismissedAlarms[alarmId]

            if (timestamp != null) {
                if (SystemClock.elapsedRealtime() - timestamp < CACHE_EXPIRATION_MS) {
                    return true
                } else {
                    sDismissedAlarms.remove(alarmId)
                    sNextDismissedInstances.remove(alarmId)
                }
            }

            return false
        }

        /**
         * Returns the cached next [AlarmInstance] for a recently dismissed repeating alarm,
         * if the cache entry is still valid.
         *
         * @param alarmId The ID of the alarm.
         * @return The cached next [AlarmInstance], or `null` if not cached or expired.
         */
        @JvmStatic
        fun getNextDismissedInstance(alarmId: Long): AlarmInstance? {
            if (!isDismissed(alarmId)) {
                sNextDismissedInstances.remove(alarmId)
                return null
            }

            return sNextDismissedInstances[alarmId]
        }

        /**
         * Retrieves the recently snoozed alarm instance if it exists and hasn't expired.
         * Automatically cleans up expired entries to prevent memory leaks.
         *
         * @param alarmId the unique identifier of the alarm to check
         * @return the snoozed [AlarmInstance] if cached and valid, `null` otherwise
         */
        @JvmStatic
        fun getSnoozedAlarm(alarmId: Long): AlarmInstance? {
            val timestamp = sSnoozedTimestamps[alarmId]

            if (timestamp != null) {
                if (SystemClock.elapsedRealtime() - timestamp < CACHE_EXPIRATION_MS) {
                    return sSnoozedAlarms[alarmId]
                } else {
                    // Expired: Clean up both maps
                    sSnoozedAlarms.remove(alarmId)
                    sSnoozedTimestamps.remove(alarmId)
                }
            }
            return null
        }

        /**
         * Removes an alarm from the dismissal and snooze cache immediately.
         * Must be called whenever an alarm is toggled ON rescheduled or fired.
         *
         * @param alarmId the unique identifier of the alarm to invalidate
         */
        @JvmStatic
        fun invalidate(alarmId: Long) {
            sDismissedAlarms.remove(alarmId)
            sNextDismissedInstances.remove(alarmId)
            sSnoozedAlarms.remove(alarmId)
            sSnoozedTimestamps.remove(alarmId)
        }
    }
}
