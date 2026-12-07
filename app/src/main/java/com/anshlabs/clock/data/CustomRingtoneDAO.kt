/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.content.SharedPreferences
import android.net.Uri
import android.text.TextUtils

import java.util.Collections
import java.util.HashSet

/**
 * This class encapsulates the transfer of data between [CustomRingtone] domain objects and
 * their permanent storage in [SharedPreferences].
 */
class CustomRingtoneDAO {

    companion object {

        /**
         * Key to a preference that stores the set of all custom ringtone ids.
         */
        const val RINGTONE_IDS: String = "ringtone_ids"

        /**
         * Key to a preference that stores the next unused ringtone id.
         */
        const val NEXT_RINGTONE_ID: String = "next_ringtone_id"

        /**
         * Prefix for a key to a preference that stores the URI associated with the ringtone id.
         */
        const val RINGTONE_URI: String = "ringtone_uri_"

        /**
         * Prefix for a key to a preference that stores the title associated with the ringtone id.
         */
        const val RINGTONE_TITLE: String = "ringtone_title_"

        /**
         * @param uri   points to an audio file located on the file system
         * @param title the title of the audio content at the given {@code uri}
         * @return the newly added custom ringtone
         */
        @JvmStatic
        internal fun addCustomRingtone(prefs: SharedPreferences, uri: Uri, title: String): CustomRingtone {
            val id = prefs.getLong(NEXT_RINGTONE_ID, 0)
            val ids = getRingtoneIds(prefs)
            ids.add(id.toString())

            prefs.edit()
                .putString(RINGTONE_URI + id, uri.toString())
                .putString(RINGTONE_TITLE + id, title)
                .putLong(NEXT_RINGTONE_ID, id + 1)
                .putStringSet(RINGTONE_IDS, ids)
                .apply()

            return CustomRingtone(id, uri, title)
        }

        /**
         * @param id identifies the ringtone to be removed
         */
        @JvmStatic
        internal fun removeCustomRingtone(prefs: SharedPreferences, id: Long) {
            val ids = getRingtoneIds(prefs)
            ids.remove(id.toString())

            val editor = prefs.edit()
            editor.remove(RINGTONE_URI + id)
            editor.remove(RINGTONE_TITLE + id)
            if (ids.isEmpty()) {
                editor.remove(RINGTONE_IDS)
                editor.remove(NEXT_RINGTONE_ID)
            } else {
                editor.putStringSet(RINGTONE_IDS, ids)
            }
            editor.apply()
        }

        /**
         * @return a list of all known custom ringtones
         */
        @JvmStatic
        internal fun getCustomRingtones(prefs: SharedPreferences): MutableList<CustomRingtone> {
            val ids = prefs.getStringSet(RINGTONE_IDS, Collections.emptySet())!!
            val ringtones: MutableList<CustomRingtone> = ArrayList(ids.size)

            for (id in ids) {
                val idLong = id.toLong()

                val uriString = prefs.getString(RINGTONE_URI + id, null)
                if (TextUtils.isEmpty(uriString)) {
                    continue
                }

                val uri = Uri.parse(uriString!!)

                var title = prefs.getString(RINGTONE_TITLE + id, null)
                if (TextUtils.isEmpty(title)) {
                    title = "Custom_Ringtone_$idLong"
                }

                ringtones.add(CustomRingtone(idLong, uri, title!!))
            }

            return ringtones
        }

        @JvmStatic
        private fun getRingtoneIds(prefs: SharedPreferences): MutableSet<String> {
            return HashSet(prefs.getStringSet(RINGTONE_IDS, Collections.emptySet()))
        }
    }
}
