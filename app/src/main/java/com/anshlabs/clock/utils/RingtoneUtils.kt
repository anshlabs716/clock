// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.utils

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Looper
import android.view.KeyEvent

import androidx.annotation.AnyRes
import androidx.core.content.IntentCompat

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.CustomRingtone
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.RingtoneModel
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.settings.PreferencesKeys.FILE_SYSTEM_RINGTONE

import java.io.File
import java.io.FileOutputStream
import java.util.ArrayList
import java.util.HashSet
import java.util.Locale
import java.util.Objects
import java.util.Random

class RingtoneUtils {

    companion object {

        /**
         * The ringtone preview duration in ms.
         */
        const val ALARM_PREVIEW_DURATION_MS = 5000L

        /**
         * Broadcast intent action when the volume for a particular stream type changes.
         *
         * <p>Note: We define this constant manually because {@code AudioManager.VOLUME_CHANGED_ACTION}
         * is marked as {@code @hide} and {@code @UnsupportedAppUsage} in the Android SDK,
         * preventing direct access.</p>
         */
        const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"

        /**
         * The volume applied to the player during a call.
         */
        const val IN_CALL_VOLUME = 0.14f

        /**
         * {@link Uri} signifying the "silent" ringtone.
         */
        @JvmField
        val RINGTONE_SILENT: Uri = Uri.EMPTY

        /**
         * {@link Uri} signifying the "random" ringtone.
         */
        @JvmField
        val RANDOM_RINGTONE: Uri = Uri.parse("random")

        /**
         * {@link Uri} signifying the "random custom" ringtone.
         */
        @JvmField
        val RANDOM_CUSTOM_RINGTONE: Uri = Uri.parse("random_custom")

        /**
         * @return {@code true} if the URI starts with one of the possible system directories for ringtones.
         * {@code false} otherwise.
         * <p>This excludes custom ringtones that cause problems during restoration.</p>
         */
        @JvmStatic
        fun isSystemRingtone(uri: Uri): Boolean {
            val uriString = uri.toString().lowercase(Locale.getDefault())
            return uriString.startsWith("content://media/external/audio/") ||
                uriString.startsWith("content://media/internal/audio/") ||
                uriString.startsWith("content://media/") ||
                uriString.startsWith("content://settings/") ||
                uriString.startsWith("file:///system/media/audio/") ||
                uriString.startsWith("file:///system/media/")
        }

        /**
         * @return {@code true} if the URI represents a random ringtone; {@code false} otherwise.
         */
        @JvmStatic
        fun isRandomRingtone(uri: Uri): Boolean {
            return RANDOM_RINGTONE == uri
        }

        /**
         * @return {@code true} if the URI represents a random custom ringtone; {@code false} otherwise.
         */
        @JvmStatic
        fun isRandomCustomRingtone(uri: Uri): Boolean {
            return RANDOM_CUSTOM_RINGTONE == uri
        }

        /**
         * @param resourceId identifies an application resource
         * @return the Uri by which the application resource is accessed
         */
        @JvmStatic
        fun getResourceUri(context: Context, @AnyRes resourceId: Int): Uri {
            return Uri.Builder()
                .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
                .authority(context.packageName)
                .path(resourceId.toString())
                .build()
        }

        /**
         * @return {@code true} if the given URI of a ringtone is readable by the application.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isRingtoneUriReadable(context: Context, uri: Uri): Boolean {
            var uri = uri
            if (RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) == uri) {
                uri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
            }

            return try {
                context.contentResolver.openInputStream(uri)?.use { true } ?: false
            } catch (e: Exception) {
                LogUtils.e("Ringtone URI is not readable: " + uri, e)
                false
            }
        }

        /**
         * Creates and activates a MediaSession to intercept headphones buttons.
         *
         * @param context    The context for obtaining the MediaSession
         * @param sessionTag The session name
         * @param onAction   Callback executed when a Play/Pause/Stop button is pressed
         * @return the active MediaSession
         */
        @JvmStatic
        fun createMediaSession(context: Context, sessionTag: String, onAction: Runnable): MediaSession {
            val mediaSession = MediaSession(context, sessionTag)

            val state = PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP or PlaybackState.ACTION_PAUSE)
                .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1.0f)
                .build()

            mediaSession.setPlaybackState(state)

            mediaSession.setCallback(object : MediaSession.Callback() {
                override fun onMediaButtonEvent(mediaButtonEvent: Intent): Boolean {
                    val keyEvent = IntentCompat.getParcelableExtra(mediaButtonEvent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)

                    if (keyEvent != null && keyEvent.getAction() == KeyEvent.ACTION_DOWN) {
                        val keyCode = keyEvent.getKeyCode()

                        if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                            keyCode == KeyEvent.KEYCODE_MEDIA_STOP ||
                            keyCode == KeyEvent.KEYCODE_MEDIA_PLAY ||
                            keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE) {

                            onAction.run()

                            return true
                        }
                    }

                    return super.onMediaButtonEvent(mediaButtonEvent)
                }
            })

            mediaSession.setActive(true)

            return mediaSession
        }

        /**
         * Creates and prepares a {@link MediaPlayer} instance to play a ringtone.
         *
         * @return A prepared {@link MediaPlayer} instance if successful,
         * or {@code null} if preparation fails.
         */
        @JvmStatic
        fun createPreparedMediaPlayer(context: Context, vararg ringtoneUris: Uri?): MediaPlayer? {
            // Use a DirectBoot aware context if supported
            val storageContext = Utils.getSafeStorageContext(context.applicationContext)

            val player = MediaPlayer()

            player.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build())

            for (element in ringtoneUris) {
                if (element == null) {
                    continue
                }

                var uri = element

                try {
                    LogUtils.d("Trying to prepare MediaPlayer for URI: " + uri)
                    player.reset()

                    // If it is the default URI, resolve its real URI
                    if (Objects.equals(uri, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))) {
                        val actualUri = RingtoneManager.getActualDefaultRingtoneUri(storageContext, RingtoneManager.TYPE_ALARM)
                        if (actualUri != null) {
                            uri = actualUri
                        }
                    }

                    val stableUri = uri.buildUpon().clearQuery().build()
                    val safeUriId = stableUri.toString().replace("[^a-zA-Z0-9.\\-]".toRegex(), "_")
                    val expectedLocalCopy = File(storageContext.filesDir, FILE_SYSTEM_RINGTONE + safeUriId)

                    if (expectedLocalCopy.exists() && expectedLocalCopy.length() > 0) {
                        LogUtils.d("Direct Boot: Using local copied ringtone: " + expectedLocalCopy.getName())
                        player.setDataSource(storageContext, Uri.fromFile(expectedLocalCopy))
                    } else {
                        player.setDataSource(storageContext, uri)
                    }

                    player.prepare()
                    return player
                } catch (e: Exception) {
                    if (!DeviceUtils.isUserUnlocked(storageContext) && uri.toString().startsWith("content://media")) {
                        LogUtils.w("MediaStore URI not accessible before unlock: " + uri)
                    } else {
                        LogUtils.e("Failed to prepare MediaPlayer for URI: " + uri, e)
                    }
                }
            }

            player.release()
            return null
        }

        /**
         * @return the duration of the ringtone.
         */
        @JvmStatic
        fun getRingtoneDuration(context: Context, ringtoneUri: Uri): Int {
            val player = createPreparedMediaPlayer(context, ringtoneUri, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))

            if (player == null) {
                return 0
            }

            val duration = player.getDuration()
            LogUtils.d("Ringtone duration for URI " + ringtoneUri + " = " + duration + " ms")
            player.release()
            return duration
        }

        /**
         * Returns a randomly selected system alarm ringtone URI.
         *
         * <p>If no valid ringtones are found, the system's default alarm ringtone is returned.</p>
         */
        @JvmStatic
        fun getRandomRingtoneUri(): Uri {
            val context = DeskClockApplication.getAppContext()!!
            val safeContext = Utils.getSafeStorageContext(context)

            val filesDir = safeContext.filesDir
            if (filesDir != null) {
                val copiedFiles = filesDir.listFiles { _, name -> name.startsWith(FILE_SYSTEM_RINGTONE) }
                if (copiedFiles != null && copiedFiles.size > 0) {
                    val randomFile = copiedFiles[Random().nextInt(copiedFiles.size)]

                    LogUtils.d("Random: Prioritizing local copy:" + randomFile.getName())
                    return Uri.fromFile(randomFile)
                }
            }

            LogUtils.w("Random: No local copies found, querying MediaStore directly.")

            val uris = getSystemRingtoneUris(safeContext)
            if (!uris.isEmpty()) {
                return uris[Random().nextInt(uris.size)]
            }

            LogUtils.w("Random: No system ringtones and no local copies found. Falling back to default URI")
            return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        }

        private fun getSystemRingtoneUris(context: Context): List<Uri> {
            val manager = RingtoneManager(context.applicationContext)
            manager.setType(RingtoneManager.TYPE_ALARM)

            val uris = ArrayList<Uri>()

            try {
                manager.cursor?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        do {
                            val uri = manager.getRingtoneUri(cursor.position)
                            if (uri != null) {
                                uris.add(uri)
                            }
                        } while (cursor.moveToNext())
                    }
                }
            } catch (e: Exception) {
                LogUtils.e("Failed to retrieve system ringtone URIs", e)
            }

            return uris
        }

        /**
         * Returns a randomly selected custom ringtone URI.
         * <p>
         * If no valid ringtones are found, the system's default alarm ringtone is returned.
         */
        @JvmStatic
        fun getRandomCustomRingtoneUri(): Uri {
            val context = DeskClockApplication.getAppContext()!!
            val safeContext = Utils.getSafeStorageContext(context)

            val uris = ArrayList<Uri>()

            if (Looper.myLooper() == Looper.getMainLooper()) {
                for (custom in DataModel.getDataModel().getCustomRingtones()) {
                    if (isRingtoneUriReadable(safeContext, custom.getUri())) {
                        uris.add(custom.getUri())
                    }
                }
            } else {
                val prefs = getDefaultSharedPreferences(safeContext)
                val ringtoneModel = RingtoneModel(safeContext, prefs)

                for (custom in ringtoneModel.getCustomRingtones()) {
                    if (isRingtoneUriReadable(safeContext, custom.getUri())) {
                        uris.add(custom.getUri())
                    }
                }

                ringtoneModel.releaseResources()
            }

            if (uris.isEmpty()) {
                return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            }

            return uris[Random().nextInt(uris.size)]
        }

        /**
         * Checks if the URI is already pointing to a protected local copy of the ringtone.
         */
        @JvmStatic
        fun isCopiedSystemRingtone(context: Context, uri: Uri): Boolean {
            val safeContext = Utils.getSafeStorageContext(context)
            val filesDir = safeContext.filesDir
            return uri.toString().startsWith(Uri.fromFile(filesDir).toString())
        }

        /**
         * Physically copies the ringtone to the Device Protected Storage.
         */
        @JvmStatic
        fun copySystemRingtoneToSafeStorage(context: Context, uri: Uri) {
            val safeContext = Utils.getSafeStorageContext(context)

            var uri = uri

            // If it is the default URI, resolve its real URI before copying
            if (Objects.equals(uri, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))) {
                val actualUri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
                if (actualUri != null) {
                    uri = actualUri
                }
            }

            // File name
            val stableUri = uri.buildUpon().clearQuery().build()
            val safeTitle = stableUri.toString().replace("[^a-zA-Z0-9.\\-]".toRegex(), "_")
            val filename = FILE_SYSTEM_RINGTONE + safeTitle
            val destFile = File(safeContext.filesDir, filename)

            // Stop if the copy already exists
            if (destFile.exists() && destFile.length() > 0) {
                LogUtils.d("System ringtone already copied: " + destFile.getAbsolutePath())
                return
            }

            try {
                context.contentResolver.openInputStream(uri).use { inputStream ->
                    FileOutputStream(destFile).use { outputStream ->
                        if (inputStream != null) {
                            val buffer = ByteArray(4096)
                            var bytesRead: Int
                            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                                outputStream.write(buffer, 0, bytesRead)
                            }
                            LogUtils.i("Successfully copied system ringtone to: " + destFile.getAbsolutePath())
                        } else {
                            LogUtils.e("Failed to open input stream for system URI: " + uri)
                        }
                    }
                }
            } catch (e: Exception) {
                LogUtils.e("Failed to copy system ringtone to device protected storage", e)
            }

            // If the copy failed and left a 0-byte shell, check if the file is deleted.
            if (destFile.exists() && destFile.length() == 0L) {
                val deleted = destFile.delete()
                if (deleted) {
                    LogUtils.w("WARNING: Copied file is 0 bytes! Successfully deleted corrupted file: " + destFile.getName())
                } else {
                    LogUtils.e("WARNING: Copied file is 0 bytes, but failed to delete corrupted file: " + destFile.getName())
                }
            }
        }

        /**
         * Copies all system alarm ringtones to Device Protected Storage.
         * Used for random system ringtone during Direct Boot.
         */
        @JvmStatic
        fun copyAllSystemRingtonesToSafeStorage(context: Context) {
            val manager = RingtoneManager(context)
            manager.setType(RingtoneManager.TYPE_ALARM)

            try {
                manager.cursor?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        do {
                            val uri = manager.getRingtoneUri(cursor.position)
                            if (uri != null) {
                                copySystemRingtoneToSafeStorage(context, uri)
                            }
                        } while (cursor.moveToNext())
                    }
                }
            } catch (e: Exception) {
                LogUtils.e("Failed to copy all system ringtones", e)
            }
        }

        /**
         * Migrates all system ringtones currently used by alarms to the device's protected storage.
         *
         * <p>This ensures that system ringtones remain accessible and can be played during Direct Boot
         * (before the user unlocks the device). It processes the default alarm ringtone as well as
         * any specific ringtones assigned to existing alarms, skipping those that are silent,
         * random, or already copied.</p>
         *
         * @param context The context used to access the application's alarms and storage directories.
         */
        @JvmStatic
        fun migrateSystemRingtonesToLocal(context: Context) {
            val urisToProcess: MutableSet<Uri> = HashSet()
            var needsAllSystemRingtones = false

            urisToProcess.add(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))

            val alarms = Alarm.getAlarms(context.contentResolver, null)
            for (alarm in alarms) {
                val alert = alarm.alert
                if (alert != null) {
                    if (isRandomRingtone(alert)) {
                        needsAllSystemRingtones = true
                    } else {
                        urisToProcess.add(alert)
                    }
                }
            }

            if (needsAllSystemRingtones) {
                copyAllSystemRingtonesToSafeStorage(context)
            }

            for (uri in urisToProcess) {
                if (RINGTONE_SILENT != uri
                    && !isRandomRingtone(uri)
                    && !isRandomCustomRingtone(uri)
                    && !isCopiedSystemRingtone(context, uri)) {

                    copySystemRingtoneToSafeStorage(context, uri)
                }
            }
        }

        /**
         * @return {@code true} if an external audio device is connected. {@code false} otherwise.
         */
        @JvmStatic
        fun hasExternalAudioDeviceConnected(context: Context, isAutoRoutingToExternalAudioDevice: Boolean): Boolean {
            if (!isAutoRoutingToExternalAudioDevice) {
                return false
            }

            val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)

            val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            for (device in devices) {
                if (isExternalAudioDevice(device)) {
                    return true
                }
            }

            return false
        }

        /**
         * @return {@code true} if the device is an external audio output device
         * (Bluetooth A2DP/SCO or wired headphones/headset). {@code false} otherwise.
         */
        @JvmStatic
        fun isExternalAudioDevice(device: AudioDeviceInfo): Boolean {
            val type = device.getType()

            if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                || type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                || type == AudioDeviceInfo.TYPE_WIRED_HEADSET
                || type == AudioDeviceInfo.TYPE_USB_DEVICE) {
                return true
            }

            if (SdkUtils.isAtLeastAndroid8()) {
                return type == AudioDeviceInfo.TYPE_USB_HEADSET
            }

            return false
        }

        /**
         * @return {@code true} if the device is currently in a telephone call. {@code false} otherwise.
         */
        @JvmStatic
        fun isInTelephoneCall(audioManager: AudioManager): Boolean {
            val audioMode = audioManager.getMode()
            return if (SdkUtils.isAtLeastAndroid13()) {
                audioMode == AudioManager.MODE_IN_COMMUNICATION
                    || audioMode == AudioManager.MODE_COMMUNICATION_REDIRECT
                    || audioMode == AudioManager.MODE_CALL_REDIRECT
                    || audioMode == AudioManager.MODE_CALL_SCREENING
                    || audioMode == AudioManager.MODE_IN_CALL
            } else {
                audioMode == AudioManager.MODE_IN_COMMUNICATION || audioMode == AudioManager.MODE_IN_CALL
            }
        }

        /**
         * @return Uri of the ringtone to play when the user is in a telephone call
         */
        @JvmStatic
        fun getInCallRingtoneUri(context: Context): Uri {
            return getResourceUri(context, R.raw.alarm_expire)
        }

        /**
         * @return Uri of the ringtone to play when the chosen ringtone fails to play
         */
        @JvmStatic
        fun getFallbackRingtoneUri(context: Context): Uri {
            return getResourceUri(context, R.raw.alarm_expire)
        }

        /**
         * @param currentTime current time of the device
         * @param stopTime    time at which the crescendo finishes
         * @param duration    length of time over which the crescendo occurs
         * @return the scalar volume value that produces a linear increase in volume (in decibels)
         */
        @JvmStatic
        fun computeVolume(currentTime: Long, stopTime: Long, duration: Long): Float {
            // Compute the percentage of the crescendo that has completed.
            val fractionComplete = 1 - Math.max(0f, Math.min(1f, (stopTime - currentTime) / duration.toFloat()))

            // Use the fraction to compute a target decibel between -40dB (near silent) and 0dB (max).
            val gain = fractionComplete * 40 - 40

            // Convert the target gain (in decibels) into the corresponding volume scalar.
            return Math.pow(10.0, (gain / 20f).toDouble()).toFloat()
        }

        /**
         * Returns the minimum allowed volume level for the alarm stream.
         * <p>
         * On Android 9 (API 28) and above, this uses {@link AudioManager#getStreamMinVolume(int)}
         * to retrieve the actual minimum volume for {@link AudioManager#STREAM_ALARM}.
         * On earlier versions, where this API is not available, it defaults to {@code 0}.
         */
        @JvmStatic
        fun getAlarmMinVolume(audioManager: AudioManager): Int {
            return if (SdkUtils.isAtLeastAndroid9()) audioManager.getStreamMinVolume(AudioManager.STREAM_ALARM) else 0
        }

        /**
         * Checks if the alarm stream volume is currently set to its minimum level or lower.
         *
         * @return {@code true} if the alarm volume is too low, {@code false} otherwise or if an error occurs.
         */
        @JvmStatic
        fun isAlarmStreamLow(context: Context): Boolean {
            val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)

            return try {
                val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
                val minVolume = getAlarmMinVolume(audioManager)

                currentVolume <= minVolume
            } catch (e: Exception) {
                // Since this is purely informational, avoid crashing the app.
                false
            }
        }

        /**
         * Increases the alarm stream volume to a safe and audible level (two-thirds of the usable range).
         * It also triggers the system volume UI to provide immediate visual feedback to the user.
         *
         * @param context The context used to retrieve the audio service.
         */
        @JvmStatic
        fun fixAlarmStreamLow(context: Context) {
            val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)

            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val minVolume = getAlarmMinVolume(audioManager)
            val usableRange = maxVolume - minVolume
            val index = minVolume + 2 * usableRange / 3

            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, index, AudioManager.FLAG_SHOW_UI)
        }
    }
}
