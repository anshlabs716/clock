/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.ringtone

import android.content.Context
import android.media.AudioManager.STREAM_ALARM
import android.media.RingtoneManager
import android.net.Uri
import androidx.loader.content.AsyncTaskLoader
import com.anshlabs.clock.R
import com.anshlabs.clock.data.CustomRingtone
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.RingtoneUtils.Companion.RANDOM_CUSTOM_RINGTONE
import com.anshlabs.clock.utils.RingtoneUtils.Companion.RANDOM_RINGTONE
import com.anshlabs.clock.utils.RingtoneUtils.Companion.RINGTONE_SILENT
import java.util.ArrayList

/**
 * Assembles the list of ItemHolders that back the RecyclerView used to choose a ringtone.
 */
class RingtoneLoader(context: Context, dataModel: DataModel, defaultRingtoneUri: Uri,
                     defaultRingtoneTitle: String, isAutoPlayEnabled: Boolean) :
    AsyncTaskLoader<List<RingtoneAdapter.RingtoneItem>>(context) {

    private val mDataModel: DataModel
    private val mDefaultRingtoneUri: Uri
    private val mDefaultRingtoneTitle: String
    private var mCustomRingtones: List<CustomRingtone>? = null

    @JvmField
    val mIsAutoPlayEnabled: Boolean = isAutoPlayEnabled

    init {
        mDataModel = dataModel
        mDefaultRingtoneUri = defaultRingtoneUri
        mDefaultRingtoneTitle = defaultRingtoneTitle
    }

    override fun onStartLoading() {
        super.onStartLoading()

        mCustomRingtones = mDataModel.getCustomRingtones()
        forceLoad()
    }

    override fun loadInBackground(): List<RingtoneAdapter.RingtoneItem> {
        // Prime the ringtone title cache for later access.
        mDataModel.loadRingtoneTitles()

        // Fetch the standard system ringtones.
        val ringtoneManager = RingtoneManager(getContext())
        ringtoneManager.setType(STREAM_ALARM)

        try {
            ringtoneManager.cursor.use { systemRingtoneCursor ->
                val systemRingtoneCount = systemRingtoneCursor.count
                // item count = # system ringtones + # custom ringtones + 2 headers + button tip
                val itemCount = systemRingtoneCount + mCustomRingtones!!.size + 3

                val itemHolders: MutableList<RingtoneAdapter.RingtoneItem> = ArrayList(itemCount)

                // Add an item holder to enable/disable autoplay when a ringtone is selected.
                itemHolders.add(AutoplaySwitchHolder(mIsAutoPlayEnabled))

                // Add the item holder for the Music heading.
                itemHolders.add(HeaderHolder(R.string.your_sounds))

                // Add an item holder for the "+" button tip.
                itemHolders.add(AddButtonTipHolder())

                // Add the item holder for the random custom ringtones only if at least 2 files can be read.
                var readableCount = 0
                val tempCustomRingtoneHolders: MutableList<CustomRingtoneHolder> = ArrayList(mCustomRingtones!!.size)

                for (ringtone in mCustomRingtones!!) {
                    val isReadable = RingtoneUtils.isRingtoneUriReadable(getContext(), ringtone.getUri())
                    if (isReadable) {
                        readableCount++
                    }

                    tempCustomRingtoneHolders.add(CustomRingtoneHolder(ringtone, isReadable))
                }

                if (readableCount >= 2) {
                    itemHolders.add(SystemRingtoneHolder(RANDOM_CUSTOM_RINGTONE, null))
                }

                // Add an item holder for the custom ringtones.
                itemHolders.addAll(tempCustomRingtoneHolders)

                // Add an item holder for the Ringtones heading.
                itemHolders.add(HeaderHolder(R.string.device_sounds))

                // Add the item holder for the random ringtones.
                itemHolders.add(SystemRingtoneHolder(RANDOM_RINGTONE, null))

                // Add an item holder for the silent ringtone.
                itemHolders.add(SystemRingtoneHolder(RINGTONE_SILENT, null))

                // Add an item holder for the system default alarm sound.
                itemHolders.add(SystemRingtoneHolder(mDefaultRingtoneUri, mDefaultRingtoneTitle))

                // Add an item holder for each system ringtone.
                for (i in 0 until systemRingtoneCount) {
                    val ringtoneUri = ringtoneManager.getRingtoneUri(i)
                    itemHolders.add(SystemRingtoneHolder(ringtoneUri, null))
                }

                return itemHolders
            }
        } catch (e: Exception) {
            LogUtils.e("Could not get system ringtone cursor")
            return ArrayList()
        }
    }

    override fun onReset() {
        super.onReset()
        mCustomRingtones = null
    }
}
