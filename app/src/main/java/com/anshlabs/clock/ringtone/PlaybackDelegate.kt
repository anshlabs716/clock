// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.ringtone

import android.content.Context
import android.media.Ringtone
import android.media.MediaPlayer
import android.net.Uri

/**
 * This interface abstracts away the differences between playing ringtones via [Ringtone]
 * vs [MediaPlayer].
 */
interface PlaybackDelegate {

    /**
     * Start playing the ringtone.
     *
     * @return `true` if a [adjustVolume volume adjustment] should be scheduled.
     * `false` otherwise.
     */
    fun play(context: Context, ringtoneUri: Uri, crescendoDuration: Long): Boolean

    /**
     * Stop any ongoing ringtone playback.
     */
    fun stop()

    /**
     * Dynamically adjusts the volume (e.g. to create a crescendo effect).
     *
     * @return `true` if another volume adjustment should be scheduled.
     * `false` otherwise.
     */
    fun adjustVolume(): Boolean
}
