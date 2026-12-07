package com.anshlabs.clock.uicomponents

import android.content.Context
import android.graphics.Typeface
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow

import com.anshlabs.clock.databinding.CustomTooltipBinding
import com.anshlabs.clock.utils.ThemeUtils

/**
 * Utility class for displaying custom tooltips anchored to views.
 *
 * <p>This class replaces the default system tooltips with fully customizable
 * popup tooltips that can appear above or below a target view. The tooltip
 * layout, colors, and typeface can be styled freely, allowing consistent
 * visual integration with the application's theme.</p>
 *
 * <p>Tooltips are shown for a short duration and automatically dismissed.</p>
 */
class CustomTooltip {

    companion object {
        private const val TOOLTIP_DURATION = 2000

        /**
         * Displays a custom tooltip above the given anchor view.
         *
         * <p>This is a convenience method that delegates to the internal
         * {@link #show(View, Typeface, DisplayMetrics, String, Position, boolean)} method using the ABOVE position.</p>
         *
         * @param anchor         the view above which the tooltip should appear
         * @param typeface       the {@link Typeface} applied to the text
         * @param displayMetrics the display metrics containing screen size and density
         * @param text           the text to display inside the tooltip
         */
        @JvmStatic
        fun showAbove(
            anchor: View, typeface: Typeface?, displayMetrics: DisplayMetrics,
            text: String, isFab: Boolean
        ) {

            show(anchor, typeface, displayMetrics, text, Position.ABOVE, isFab)
        }

        /**
         * Displays a custom tooltip below the given anchor view.
         *
         * <p>This is a convenience method that delegates to the internal
         * {@link #show(View, Typeface, DisplayMetrics, String, Position, boolean)} method using the BELOW position.</p>
         *
         * @param anchor         the view under which the tooltip should appear
         * @param typeface       the {@link Typeface} applied to the text
         * @param displayMetrics the display metrics containing screen size and density
         * @param text           the text to display inside the tooltip
         */
        @JvmStatic
        fun showBelow(
            anchor: View, typeface: Typeface?, displayMetrics: DisplayMetrics,
            text: String
        ) {

            show(anchor, typeface, displayMetrics, text, Position.BELOW, false)
        }

        /**
         * Internal method that creates and displays a custom tooltip anchored to a view.
         *
         * <p>The tooltip is horizontally centered relative to the anchor and positioned
         * either above or below it depending on the specified {@link Position}.</p>
         *
         * @param anchor         the view used as the reference point for positioning
         * @param typeface       the {@link Typeface} applied to the text
         * @param displayMetrics the display metrics containing screen size and density
         * @param text           the text to display inside the tooltip
         * @param position       whether the tooltip should appear above or below the anchor
         */
        private fun show(
            anchor: View, typeface: Typeface?, displayMetrics: DisplayMetrics,
            text: String, position: Position, isFab: Boolean
        ) {

            val context: Context = anchor.context

            val binding = CustomTooltipBinding.inflate(LayoutInflater.from(context))

            binding.tooltipText.text = text
            binding.tooltipText.typeface = typeface

            // Create a popup window
            val popup = PopupWindow(
                binding.root,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                false
            )

            popup.setBackgroundDrawable(
                ThemeUtils.pillBackgroundFromAttr(context, displayMetrics, com.google.android.material.R.attr.colorSecondary)
            )
            popup.isOutsideTouchable = true

            // Position
            val location = IntArray(2)
            anchor.getLocationOnScreen(location)

            binding.root.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
            val tooltipWidth = binding.root.measuredWidth
            val measuredHeight = binding.root.measuredHeight
            val tooltipHeight = if (isFab) (1.4 * measuredHeight).toInt() else measuredHeight
            val anchorWidth = anchor.width
            val anchorHeight = anchor.height

            // Horizontal centering
            val x = location[0] + (anchorWidth / 2) - (tooltipWidth / 2)

            // Vertical position
            val y = if (position == Position.BELOW)
                location[1] + anchorHeight
            else
                location[1] - tooltipHeight

            popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)

            binding.root.postDelayed({ popup.dismiss() }, TOOLTIP_DURATION.toLong())
        }

        private enum class Position {
            ABOVE, BELOW
        }
    }
}
