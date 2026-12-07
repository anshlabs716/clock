/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.content.SharedPreferences
import android.net.Uri
import android.provider.Settings

/**
 * All alarm data will eventually be accessed via this model.
 */
internal class AlarmModel(prefs: SharedPreferences, ringtoneModel: RingtoneModel) {

    private val mPrefs: SharedPreferences = prefs

    /**
     * The model from which ringtone data are fetched.
     */
    private val mRingtoneModel: RingtoneModel = ringtoneModel

    /**
     * The uri of the default ringtone to use for alarms until the user explicitly chooses one.
     */
    private var mDefaultAlarmSettingsRingtoneUri: Uri? = null

    /**
     * The uri of the ringtone from settings to play for all alarms.
     */
    private var mAlarmRingtoneUriFromSettings: Uri? = null

    /**
     * The title of the ringtone to play for all alarms.
     */
    private var mAlarmRingtoneTitle: String? = null

    /**
     * @return the uri of the default ringtone to play for all alarms when no user selection exists
     */
    internal fun getDefaultAlarmRingtoneUriFromSettings(): Uri {
        if (mDefaultAlarmSettingsRingtoneUri == null) {
            mDefaultAlarmSettingsRingtoneUri = Settings.System.DEFAULT_ALARM_ALERT_URI
        }
        return mDefaultAlarmSettingsRingtoneUri!!
    }

    /**
     * @return the uri of the ringtone to play for all alarms
     */
    internal fun getAlarmRingtoneUriFromSettings(): Uri {
        if (mAlarmRingtoneUriFromSettings == null) {
            mAlarmRingtoneUriFromSettings = SettingsDAO.getAlarmRingtoneUriFromSettings(mPrefs, getDefaultAlarmRingtoneUriFromSettings())
        }

        return mAlarmRingtoneUriFromSettings!!
    }

    /**
     * @return the title of the ringtone that is played for all alarms
     */
    internal fun getAlarmRingtoneTitle(): String {
        val uri: Uri = getAlarmRingtoneUriFromSettings()
        mAlarmRingtoneTitle = mRingtoneModel.getRingtoneTitle(uri)

        return mAlarmRingtoneTitle!!
    }

    /**
     * @param uri the uri of the ringtone from the settings to play for all alarms
     */
    internal fun setAlarmRingtoneUriFromSettings(uri: Uri) {
        SettingsDAO.setAlarmRingtoneUriFromSettings(mPrefs, uri)

        mAlarmRingtoneUriFromSettings = null
        mAlarmRingtoneTitle = null
    }

}
