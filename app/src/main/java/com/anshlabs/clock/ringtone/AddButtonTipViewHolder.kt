// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.ringtone

import android.graphics.Typeface
import android.view.View
import android.view.View.GONE
import androidx.recyclerview.widget.RecyclerView
import com.anshlabs.clock.databinding.RingtoneItemSoundBinding
import com.anshlabs.clock.uidata.UiConfig

class AddButtonTipViewHolder(itemView: View, adapter: RingtoneAdapter, fonts: UiConfig.Fonts) :
    RecyclerView.ViewHolder(itemView) {

    init {
        val binding = RingtoneItemSoundBinding.bind(itemView)

        binding.root.setPadding(0, 0, 0, adapter.getTipPadding())

        binding.ringtoneImage.setImageDrawable(adapter.getAboutIcon())
        binding.ringtoneImage.setPadding(0, 0, 0, 0)

        binding.soundImageSelected.visibility = GONE

        binding.ringtoneName.setTypeface(fonts.general, Typeface.ITALIC)
        binding.ringtoneName.setTextColor(adapter.getTipTextColor())
        binding.ringtoneName.setSingleLine(false)
        binding.ringtoneName.text = adapter.getTipText()
    }
}
