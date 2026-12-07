// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference;

import static com.anshlabs.clock.DeskClockApplication.getDefaultSharedPreferences;

import android.content.Context;
import android.graphics.Typeface;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.anshlabs.clock.data.SettingsDAO;
import com.anshlabs.clock.databinding.SettingsAboutTitleBinding;
import com.anshlabs.clock.utils.ThemeUtils;

/**
 * A {@link Preference} with a custom layout applied to the title in About.
 */
public class CustomAboutTitlePreference extends Preference {

    private final Typeface mRegularTypeface;

    public CustomAboutTitlePreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);

        mRegularTypeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(getDefaultSharedPreferences(context)));
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        if (holder.itemView.isInEditMode()) {
            return;
        }

        super.onBindViewHolder(holder);

        SettingsAboutTitleBinding binding = SettingsAboutTitleBinding.bind(holder.itemView);

        binding.title.setTypeface(mRegularTypeface);
    }

}
