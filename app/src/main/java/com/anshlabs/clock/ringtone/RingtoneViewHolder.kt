/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.ringtone

import android.content.Context
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.view.View
import androidx.appcompat.content.res.AppCompatResources
import androidx.recyclerview.widget.RecyclerView
import com.anshlabs.clock.R
import com.anshlabs.clock.databinding.RingtoneItemSoundBinding
import com.anshlabs.clock.uidata.UiConfig

class RingtoneViewHolder(itemView: View, adapter: RingtoneAdapter, fonts: UiConfig.Fonts) :
    RecyclerView.ViewHolder(itemView) {

    private val mBinding: RingtoneItemSoundBinding

    private val mAdapter: RingtoneAdapter

    private val mRingtoneIcon: Drawable?
    private val mErrorIcon: Drawable?
    private val mSilentIcon: Drawable?
    private val mRandomIcon: Drawable?
    private val mPlayIcon: Drawable?
    private val mStopIcon: Drawable?

    init {
        mBinding = RingtoneItemSoundBinding.bind(itemView)
        val context: Context = mBinding.root.context
        mAdapter = adapter

        // Do not move the animated icon into the adapter, because each row needs its own instance to animate without affecting the others.
        mRingtoneIcon = AppCompatResources.getDrawable(context, R.drawable.ic_ringtone_active_animated)

        mRandomIcon = adapter.getRandomIcon()
        mErrorIcon = adapter.getErrorIcon()
        mSilentIcon = adapter.getSilentIcon()
        mPlayIcon = adapter.getPlayIcon()
        mStopIcon = adapter.getStopIcon()

        mBinding.ringtoneName.typeface = fonts.general
        // Allow text scrolling (all other attributes are indicated in the "ringtone_item_sound.xml" file)
        mBinding.ringtoneName.isSelected = true
    }

    fun bind(itemHolder: RingtoneHolder, listener: RingtoneAdapter.OnRingtoneClickListener) {
        mBinding.ringtoneName.text = itemHolder.getName()

        val isSelected = itemHolder.isSelected()
        val alpha = if (isSelected) 1f else 0.6f
        mBinding.ringtoneName.alpha = alpha
        mBinding.ringtoneImage.alpha = alpha
        mBinding.ringtoneImage.clearColorFilter()

        setupIcon(itemHolder)

        if (getItemViewType() == RingtoneAdapter.VIEW_TYPE_CUSTOM_SOUND) {
            mBinding.deleteRingtoneButton.visibility = View.VISIBLE
            mBinding.deleteRingtoneButton.setOnClickListener { v -> listener.onRemoveRingtoneClick(itemHolder) }
        } else {
            mBinding.deleteRingtoneButton.visibility = View.GONE
        }

        if (!itemHolder.isSilent() && isSelected && !mAdapter.isAutoPlayEnabled()) {
            mBinding.playRingtoneButton.setImageDrawable(if (itemHolder.isPlaying()) mStopIcon else mPlayIcon)
            mBinding.playRingtoneButton.alpha = alpha
            mBinding.playRingtoneButton.visibility = View.VISIBLE
            mBinding.playRingtoneButton.setOnClickListener { v -> listener.onPlayRingtoneClick(itemHolder) }
        } else {
            mBinding.playRingtoneButton.visibility = View.GONE
            mBinding.playRingtoneButton.setOnClickListener(null)
        }

        mBinding.soundImageSelected.visibility = if (isSelected) View.VISIBLE else View.GONE

        val bgState: Drawable.ConstantState? =
            if (isSelected) mAdapter.getBgSelectedState() else mAdapter.getBgUnselectedState()
        if (bgState != null) {
            itemView.background = bgState.newDrawable()
        }

        // Animate the icon if playing
        val ringtoneDrawable = mBinding.ringtoneImage.drawable
        if (ringtoneDrawable is Animatable) {
            val animatable: Animatable = ringtoneDrawable
            if (isSelected && itemHolder.isPlaying()) {
                animatable.start()
            } else {
                animatable.stop()
            }
        }

        itemView.setOnClickListener { v -> listener.onRingtoneClick(itemHolder) }
    }

    private fun setupIcon(itemHolder: RingtoneHolder) {
        if (getItemViewType() == RingtoneAdapter.VIEW_TYPE_CUSTOM_SOUND) {
            val customHolder = itemHolder as CustomRingtoneHolder
            if (customHolder.isReadable()) {
                mBinding.ringtoneImage.setImageDrawable(mRingtoneIcon)
            } else {
                mBinding.ringtoneImage.setImageDrawable(mErrorIcon)
            }
        } else if (itemHolder.isSilent()) {
            mBinding.ringtoneImage.setImageDrawable(mSilentIcon)
        } else if (itemHolder.isRandom()) {
            mBinding.ringtoneImage.setImageDrawable(mRandomIcon)
        } else {
            mBinding.ringtoneImage.setImageDrawable(mRingtoneIcon)
        }
    }
}
