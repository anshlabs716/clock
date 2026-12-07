// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout

import androidx.core.content.ContextCompat
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.preference.PreferenceViewHolder

import com.anshlabs.clock.R
import com.anshlabs.clock.databinding.SettingsPreferenceColorThumbnailBinding
import com.anshlabs.clock.utils.ThemeUtils
import com.rarepebble.colorpicker.ColorPreference

/**
 * This class extends {@link ColorPreference} and overrides the view binding to show a circular thumbnail
 * with the currently selected color.
 */
class ColorPickerPreference(context: Context, attrs: AttributeSet?) : ColorPreference(context, attrs) {

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        if (holder.itemView.isInEditMode) {
            // Skip logic during Android Studio preview
            return
        }

        super.onBindViewHolder(holder)

        val widgetFrameView = holder.findViewById(android.R.id.widget_frame) as LinearLayout?

        if (widgetFrameView != null) {
            widgetFrameView.visibility = View.VISIBLE
            widgetFrameView.removeAllViews()

            val binding = SettingsPreferenceColorThumbnailBinding.inflate(
                LayoutInflater.from(context), widgetFrameView, true)

            val color = getColor()
            val circle = ThemeUtils.circleDrawable() as GradientDrawable
            circle.setColor(color)
            binding.colorPreview.background = circle

            val borderCircle = GradientDrawable()
            borderCircle.shape = GradientDrawable.OVAL
            borderCircle.setColor(Color.TRANSPARENT)
            borderCircle.setStroke(
                dpToPx(2f, context.resources.displayMetrics).toInt(),
                ContextCompat.getColor(context, R.color.md_theme_outline)
            )
            binding.border.background = borderCircle
        }
    }
}
