/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.database.ContentObserver
import android.database.Cursor
import android.media.Ringtone
import android.media.AudioManager.STREAM_ALARM
import android.media.RingtoneManager
import android.media.RingtoneManager.TITLE_COLUMN_INDEX
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.ArrayMap

import com.anshlabs.clock.R
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Collections
import java.util.Objects
import java.util.UUID

/**
 * All ringtone data is accessed via this model.
 */
class RingtoneModel(context: Context, prefs: SharedPreferences) {

    private val mContext: Context = Utils.getSafeStorageContext(context.applicationContext)

    private val mPrefs: SharedPreferences = prefs

    /**
     * Maps ringtone uri to ringtone title; looking up a title from scratch is expensive.
     */
    private val mRingtoneTitles: MutableMap<Uri, String?> = ArrayMap(16)

    /**
     * Clears data structures containing data that is locale-sensitive.
     */
    private val mLocaleChangedReceiver: BroadcastReceiver = LocaleChangedReceiver()

    /**
     * Observer for changes to system settings affecting the default alarm ringtone.
     * <p>
     * This observer listens for modifications to system settings, such as changes to the default
     * alarm ringtone.
     * When a change is detected, it triggers the clearing of the ringtone title cache to ensure
     * that the displayed information remains up-to-date. This prevents outdated titles
     * (like those of default ringtones) from being used after a change in system settings.
     * <p>
     * The observer is registered to listen for changes to the URI
     * `Settings.System.DEFAULT_ALARM_ALERT_URI`, which corresponds to the default alarm ringtone
     * on the device.
     */
    private val mSystemObserver: ContentObserver = SystemAlarmAlertChangeObserver()

    /**
     * A mutable copy of the custom ringtones.
     */
    private var mCustomRingtones: MutableList<CustomRingtone>? = null

    private var mIsCachePrimed = false

    init {
        // Clear caches affected by system settings when system settings change.
        val cr: ContentResolver = mContext.contentResolver
        cr.registerContentObserver(Settings.System.DEFAULT_ALARM_ALERT_URI, false, mSystemObserver)

        // Clear caches affected by locale when locale changes.
        val localeBroadcastFilter = IntentFilter()
        localeBroadcastFilter.addAction(Intent.ACTION_LOCALE_CHANGED)

        if (SdkUtils.isAtLeastAndroid13()) {
            localeBroadcastFilter.addAction(Intent.ACTION_APPLICATION_LOCALE_CHANGED)
        }

        if (SdkUtils.isAtLeastAndroid13()) {
            mContext.registerReceiver(mLocaleChangedReceiver, localeBroadcastFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            mContext.registerReceiver(mLocaleChangedReceiver, localeBroadcastFilter)
        }
    }

    internal fun customRingtoneToAdd(uri: Uri, title: String): Uri {
        var uri = uri

        // If the new ringtone is already present in an existing ringtone, do nothing.
        val size = FileUtils.getFileSize(mContext, uri)

        val existingRingtone = customRingtoneAlreadyAdded(title, size)
        if (existingRingtone != null) {
            return existingRingtone
        }

        // Make ringtone available during DirectBoot
        val safeTitle = title.replace("[^a-zA-Z0-9.\\-]".toRegex(), "_")
        val uniqueSuffix = "_" + UUID.randomUUID().toString()
        val filename = safeTitle + uniqueSuffix

        val destFile = File(mContext.filesDir, filename)
        try {
            val inputStream: InputStream? = mContext.contentResolver.openInputStream(uri)
            if (inputStream != null) {
                inputStream.use { input: InputStream ->
                    val outputStream: OutputStream = FileOutputStream(destFile)
                    outputStream.use { output: OutputStream ->
                        val buffer = ByteArray(4096)
                        var bytesRead: Int
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                        }
                        uri = Uri.fromFile(destFile)
                    }
                }
            } else {
                LogUtils.e("Failed to open input stream for URI: $uri")
            }
        } catch (e: IOException) {
            LogUtils.e("Failed to copy ringtone to device protected storage, continue using user storage", e)
        }

        val ringtone = CustomRingtoneDAO.addCustomRingtone(mPrefs, uri, title)
        getMutableCustomRingtones().add(ringtone)
        Collections.sort(getMutableCustomRingtones())

        return uri
    }

    internal fun removeCustomRingtone(uri: Uri) {
        val ringtones = getMutableCustomRingtones()
        for (ringtone in ringtones) {
            if (ringtone.getUri() == uri) {
                // Remove the file from device protected storage
                val file = File(Objects.requireNonNull(uri.getPath()))
                if (file.exists()) {
                    val directBootDir = mContext.filesDir.parentFile

                    if (directBootDir != null && file.getAbsolutePath().startsWith(directBootDir.getAbsolutePath())) {
                        val deleted = file.delete()
                        if (!deleted) {
                            LogUtils.e("Failed to delete local log file")
                        }
                    }
                }

                CustomRingtoneDAO.removeCustomRingtone(mPrefs, ringtone.getId())
                ringtones.remove(ringtone)
                break
            }
        }
    }

    internal fun customRingtoneAlreadyAdded(name: String, size: Long): Uri? {
        for (ringtone in getMutableCustomRingtones()) {
            val ringtoneName = ringtone.getTitle()
            val ringtoneUri = ringtone.getUri()

            // Compare the name
            if (ringtoneName.equals(name, ignoreCase = true)) {
                // If the name is the same, try to compare the size
                if (FileUtils.getFileSize(mContext, ringtoneUri) == size) {
                    return ringtoneUri
                }
            }
        }

        return null
    }

    private fun getCustomRingtone(uri: Uri): CustomRingtone? {
        for (ringtone in getMutableCustomRingtones()) {
            if (ringtone.getUri() == uri) {
                return ringtone
            }
        }

        return null
    }

    fun getCustomRingtones(): List<CustomRingtone> {
        return Collections.unmodifiableList(getMutableCustomRingtones())
    }

    internal fun loadRingtoneTitles() {
        // Early return if the cache is already primed.
        if (mIsCachePrimed) {
            return
        }

        val ringtoneManager = RingtoneManager(mContext)
        ringtoneManager.setType(STREAM_ALARM)

        // Cache a title for each system ringtone.
        try {
            ringtoneManager.cursor.use { cursor: Cursor ->
                cursor.moveToFirst()
                while (!cursor.isAfterLast()) {
                    val ringtoneTitle = cursor.getString(TITLE_COLUMN_INDEX)
                    val ringtoneUri = ringtoneManager.getRingtoneUri(cursor.getPosition())
                    mRingtoneTitles[ringtoneUri] = ringtoneTitle
                    cursor.moveToNext()
                }

                mIsCachePrimed = true
            }
        } catch (throwable: Throwable) {
            // best attempt only
            LogUtils.e("Error loading ringtone title cache", throwable)
        }
    }

    internal fun getRingtoneTitle(uri: Uri): String {
        val localizedContext = Utils.getLocalizedContext(mContext, SettingsDAO.getLanguageCode(mPrefs))

        // Special case: no ringtone has a title of "random" or "random_custom.
        if (RingtoneUtils.RANDOM_RINGTONE == uri || RingtoneUtils.RANDOM_CUSTOM_RINGTONE == uri) {
            return localizedContext.getString(R.string.random_ringtone_title)
        }

        // Special case: no ringtone has a title of "Silent".
        if (RingtoneUtils.RINGTONE_SILENT == uri) {
            return localizedContext.getString(R.string.silent_ringtone_title)
        }

        // If the ringtone is custom, it has its own title.
        val customRingtone = getCustomRingtone(uri)
        if (customRingtone != null) {
            return customRingtone.getTitle()
        }

        // Check the cache.
        var title = mRingtoneTitles[uri]

        if (title == null) {
            title = uri.getQueryParameter("title")

            if (title == null || title.trim { it <= ' ' }.isEmpty()) {
                // This is slow because a media player is created during Ringtone object creation.
                val ringtone = RingtoneManager.getRingtone(mContext, uri)
                if (ringtone == null) {
                    LogUtils.e("No ringtone for uri: %s", uri)
                    return localizedContext.getString(R.string.unknown_ringtone_title)
                }

                // Cache the title for later use.
                title = ringtone.getTitle(mContext)
            }

            if (DeviceUtils.isUserUnlocked(mContext)) {
                mRingtoneTitles[uri] = title
            }
        }

        return title ?: localizedContext.getString(R.string.unknown_ringtone_title)
    }

    private fun getMutableCustomRingtones(): MutableList<CustomRingtone> {
        if (mCustomRingtones == null) {
            mCustomRingtones = CustomRingtoneDAO.getCustomRingtones(mPrefs)
            Collections.sort(mCustomRingtones!!)
        }

        return mCustomRingtones!!
    }

    /**
     * Releases the resources used by the ringtone model, including observers and receivers.
     * <p>
     * Calling this method is crucial to avoid memory leaks, especially when the `RingtoneModel`
     * instance is no longer in use, and to ensure that the application does not retain unnecessary
     * references to system resources.
     */
    fun releaseResources() {
        try {
            mContext.contentResolver.unregisterContentObserver(mSystemObserver)
        } catch (e: Exception) {
            LogUtils.e("Failed to unregister ContentObserver", e)
        }
        try {
            mContext.unregisterReceiver(mLocaleChangedReceiver)
        } catch (e: Exception) {
            LogUtils.e("Failed to unregister BroadcastReceiver", e)
        }
    }

    /**
     * This receiver is notified when system settings change. Cached information built on
     * those system settings must be cleared.
     */
    // Java allowed the enclosing class to call the private constructor of this nested class;
    // Kotlin does not, so the constructor uses default (class-private) access.
    private inner class SystemAlarmAlertChangeObserver() :
        ContentObserver(Handler(Looper.getMainLooper())) {

        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)

            // Titles such as "Default ringtone (Oxygen)" are wrong after default ringtone changes.
            mRingtoneTitles.clear()
        }
    }

    /**
     * Cached information that is locale-sensitive must be cleared in response to locale changes.
     */
    private inner class LocaleChangedReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Titles such as "Default ringtone (Oxygen)" are wrong after locale changes.
            mRingtoneTitles.clear()
        }
    }
}
