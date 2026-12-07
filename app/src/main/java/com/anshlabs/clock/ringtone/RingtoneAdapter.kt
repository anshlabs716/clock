// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.ringtone

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.anshlabs.clock.R
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.ThemeUtils
import com.google.android.material.color.MaterialColors
import androidx.core.util.TypedValueCompat.dpToPx
import java.util.ArrayList

class RingtoneAdapter(context: Context, fonts: UiConfig.Fonts, screen: UiConfig.Screen,
                      isAmoledDarkMode: Boolean, isAutoPlayEnabled: Boolean, listener: OnRingtoneClickListener) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        @JvmField
        val VIEW_TYPE_AUTOPLAY_SWITCH: Int = R.layout.ringtone_item_autoplay

        @JvmField
        val VIEW_TYPE_SYSTEM_SOUND: Int = R.layout.ringtone_item_sound

        @JvmField
        val VIEW_TYPE_CUSTOM_SOUND: Int = -R.layout.ringtone_item_sound

        @JvmField
        val VIEW_TYPE_HEADER: Int = R.layout.ringtone_item_header

        const val VIEW_TYPE_BUTTON_TIP = Integer.MIN_VALUE
    }

    private var mItems: MutableList<RingtoneItem> = ArrayList()
    private val mFonts: UiConfig.Fonts
    private val mListener: OnRingtoneClickListener

    private val mTipPadding: Int

    private val mRandomIcon: Drawable?
    private val mErrorIcon: Drawable?
    private val mSilentIcon: Drawable?
    private val mAboutIcon: Drawable?
    private val mPlayIcon: Drawable?
    private val mStopIcon: Drawable?
    private val mTipTextColor: Int
    private val mTipText: String
    private var mIsAutoPlayEnabled: Boolean
    private val mBgSelectedState: Drawable.ConstantState?
    private val mBgUnselectedState: Drawable.ConstantState?

    init {
        mFonts = fonts
        mListener = listener
        mTipPadding = dpToPx(20f, screen.metrics).toInt()
        mIsAutoPlayEnabled = isAutoPlayEnabled

        val colorSelected = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurface, Color.BLACK)
        val colorUnselected: Int
        if (ThemeUtils.isNight(context.resources) && isAmoledDarkMode) {
            colorUnselected = Color.BLACK
        } else {
            colorUnselected = MaterialColors.getColor(context, android.R.attr.colorBackground, Color.BLACK)
        }

        // Loading for the RingtoneViewHolder
        mRandomIcon = AppCompatResources.getDrawable(context, R.drawable.ic_random)

        val error = AppCompatResources.getDrawable(context, R.drawable.ic_error)
        if (error != null) {
            mErrorIcon = error.mutate()
            mErrorIcon!!.setTint(ContextCompat.getColor(context, android.R.color.holo_red_light))
        } else {
            mErrorIcon = null
        }

        val silent = AppCompatResources.getDrawable(context, R.drawable.ic_ringtone_silent)
        if (silent != null) {
            mSilentIcon = silent.mutate()
            mSilentIcon!!.setTint(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.BLACK))
        } else {
            mSilentIcon = null
        }

        val playIcon = AppCompatResources.getDrawable(context, R.drawable.ic_play_circle)
        if (playIcon != null) {
            mPlayIcon = playIcon.mutate()
        } else {
            mPlayIcon = null
        }

        val stopIcon = AppCompatResources.getDrawable(context, R.drawable.ic_stop_circle)
        if (stopIcon != null) {
            mStopIcon = stopIcon.mutate()
        } else {
            mStopIcon = null
        }

        mBgSelectedState = ThemeUtils.rippleDrawable(context, screen.metrics, colorSelected).constantState
        mBgUnselectedState = ThemeUtils.rippleDrawable(context, screen.metrics, colorUnselected).constantState

        // Loading for the AddButtonTipViewHolder
        mAboutIcon = AppCompatResources.getDrawable(context, R.drawable.ic_about)
        mTipTextColor = MaterialColors.getColor(context, android.R.attr.textColorSecondary, Color.BLACK)
        mTipText = context.getString(R.string.button_tip_title)
    }

    fun getRandomIcon(): Drawable? {
        return mRandomIcon
    }

    fun getErrorIcon(): Drawable? {
        return mErrorIcon
    }

    fun getSilentIcon(): Drawable? {
        return mSilentIcon
    }

    fun getBgSelectedState(): Drawable.ConstantState? {
        return mBgSelectedState
    }

    fun getBgUnselectedState(): Drawable.ConstantState? {
        return mBgUnselectedState
    }

    fun getAboutIcon(): Drawable? {
        return mAboutIcon
    }

    fun getPlayIcon(): Drawable? {
        return mPlayIcon
    }

    fun getStopIcon(): Drawable? {
        return mStopIcon
    }

    fun getTipTextColor(): Int {
        return mTipTextColor
    }

    fun getTipText(): String {
        return mTipText
    }

    fun isAutoPlayEnabled(): Boolean {
        return mIsAutoPlayEnabled
    }

    fun getTipPadding(): Int {
        return mTipPadding
    }

    override fun getItemViewType(position: Int): Int {
        return mItems[position].getViewType()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)

        if (viewType == VIEW_TYPE_HEADER) {
            return HeaderViewHolder(inflater.inflate(viewType, parent, false), mFonts)
        } else if (viewType == VIEW_TYPE_BUTTON_TIP) {
            return AddButtonTipViewHolder(inflater.inflate(R.layout.ringtone_item_sound, parent, false), this, mFonts)
        } else if (viewType == VIEW_TYPE_AUTOPLAY_SWITCH) {
            return AutoplaySwitchViewHolder(inflater.inflate(viewType, parent, false), this, mFonts)
        } else {
            return RingtoneViewHolder(inflater.inflate(Math.abs(viewType), parent, false), this, mFonts)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = mItems[position]

        if (holder is RingtoneViewHolder) {
            holder.bind(item as RingtoneHolder, mListener)
        } else if (holder is HeaderViewHolder) {
            holder.bind(item as HeaderHolder)
        } else if (holder is AutoplaySwitchViewHolder) {
            holder.bind(mIsAutoPlayEnabled, mListener)
        }
    }

    override fun getItemCount(): Int {
        return mItems.size
    }

    @SuppressLint("NotifyDataSetChanged")
    fun setItems(items: MutableList<RingtoneItem>) {
        mItems = items
        notifyDataSetChanged()
    }

    fun setAutoPlayEnabled(enabled: Boolean) {
        mIsAutoPlayEnabled = enabled

        notifyItemRangeChanged(1, mItems.size - 1)
    }

    fun getItems(): MutableList<RingtoneItem> {
        return mItems
    }

    interface RingtoneItem {
        fun getViewType(): Int
    }

    interface OnRingtoneClickListener {
        fun onRingtoneClick(holder: RingtoneHolder)

        fun onPlayRingtoneClick(holder: RingtoneHolder)

        fun onRemoveRingtoneClick(holder: RingtoneHolder)

        fun onAutoPlayToggled(isEnabled: Boolean)
    }
}
