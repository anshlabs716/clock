// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.uicomponents

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView
import com.anshlabs.clock.utils.SdkUtils

/**
 * ImageView that displays [LiveClockIconDrawable] and keeps it synchronized with system time changes.
 */
class LiveClockIconView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    private val mLiveDrawable = LiveClockIconDrawable()
    private var mReceiverRegistered = false

    private val mTimeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            mLiveDrawable.refreshTimeZone()
        }
    }

    init {
        setImageDrawable(mLiveDrawable)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!mReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            if (SdkUtils.isAtLeastAndroid13()) {
                context.registerReceiver(mTimeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(mTimeReceiver, filter)
            }
            mReceiverRegistered = true
        }
        mLiveDrawable.setVisible(visibility == VISIBLE && windowVisibility == VISIBLE, true)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        mLiveDrawable.setVisible(visibility == VISIBLE && getVisibility() == VISIBLE && isAttachedToWindow, true)
    }

    override fun onDetachedFromWindow() {
        mLiveDrawable.setVisible(false, false)
        if (mReceiverRegistered) {
            try {
                context.unregisterReceiver(mTimeReceiver)
            } catch (_: IllegalArgumentException) {
            }
            mReceiverRegistered = false
        }
        super.onDetachedFromWindow()
    }
}
