// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.ringtone

import android.view.View
import androidx.recyclerview.widget.RecyclerView
import com.anshlabs.clock.databinding.RingtoneItemAutoplayBinding
import com.anshlabs.clock.uidata.UiConfig

class AutoplaySwitchViewHolder(itemView: View, adapter: RingtoneAdapter, fonts: UiConfig.Fonts) :
    RecyclerView.ViewHolder(itemView) {

    private val mBinding: RingtoneItemAutoplayBinding

    init {
        mBinding = RingtoneItemAutoplayBinding.bind(itemView)

        itemView.background = adapter.getBgSelectedState()!!.newDrawable()

        mBinding.autoplayTitle.typeface = fonts.general
    }

    fun bind(isAutoPlayEnabled: Boolean, listener: RingtoneAdapter.OnRingtoneClickListener) {
        mBinding.autoplaySwitch.setOnCheckedChangeListener(null)
        mBinding.autoplaySwitch.isChecked = isAutoPlayEnabled

        mBinding.autoplaySwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            listener.onAutoPlayToggled(isChecked)
        }

        itemView.setOnClickListener { v -> mBinding.autoplaySwitch.toggle() }
    }
}
