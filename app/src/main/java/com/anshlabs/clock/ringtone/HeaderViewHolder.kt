/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.ringtone

import android.view.View
import androidx.recyclerview.widget.RecyclerView
import com.anshlabs.clock.databinding.RingtoneItemHeaderBinding
import com.anshlabs.clock.uidata.UiConfig

class HeaderViewHolder(itemView: View, fonts: UiConfig.Fonts) : RecyclerView.ViewHolder(itemView) {

    private val mBinding: RingtoneItemHeaderBinding

    init {
        mBinding = RingtoneItemHeaderBinding.bind(itemView)

        mBinding.ringtoneItemHeader.typeface = fonts.general
    }

    fun bind(itemHolder: HeaderHolder) {
        mBinding.ringtoneItemHeader.setText(itemHolder.getTextResId())
    }
}
