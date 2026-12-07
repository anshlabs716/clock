// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.ringtone

data class AutoplaySwitchHolder(val isEnabled: Boolean) : RingtoneAdapter.RingtoneItem {

    override fun getViewType(): Int {
        return RingtoneAdapter.VIEW_TYPE_AUTOPLAY_SWITCH
    }
}
