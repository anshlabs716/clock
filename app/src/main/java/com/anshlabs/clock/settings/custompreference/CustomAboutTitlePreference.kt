// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet

import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.SettingsAboutTitleBinding
import com.anshlabs.clock.utils.ThemeUtils

/**
 * A {@link Preference} with a custom layout applied to the title in About.
 */
class CustomAboutTitlePreference(context: Context, attrs: AttributeSet?) :
    Preference(context, attrs) {

    private val mRegularTypeface: Typeface?

    init {
        mRegularTypeface =
            ThemeUtils.loadFont(SettingsDAO.getGeneralFont(DeskClockApplication.getDefaultSharedPreferences(context)))
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        if (holder.itemView.isInEditMode) {
            return
        }

        super.onBindViewHolder(holder)

        val binding = SettingsAboutTitleBinding.bind(holder.itemView)

        binding.title.typeface = mRegularTypeface
    }
}
