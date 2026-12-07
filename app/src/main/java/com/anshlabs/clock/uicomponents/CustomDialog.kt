// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.uicomponents

import android.content.Context
import android.content.DialogInterface
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.DisplayMetrics
import android.view.LayoutInflater
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.Button

import androidx.appcompat.app.AlertDialog
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.DialogMessageCustomBinding
import com.anshlabs.clock.databinding.DialogTitleCustomBinding
import com.anshlabs.clock.utils.ThemeUtils
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class CustomDialog {

    companion object {
        @JvmStatic
        fun create(
            context: Context,
            styleRes: Int?,
            icon: Drawable?,
            title: CharSequence?,
            message: CharSequence?,
            customView: View?,
            positiveText: CharSequence?,
            positiveListener: DialogInterface.OnClickListener?,
            negativeText: CharSequence?,
            negativeListener: DialogInterface.OnClickListener?,
            neutralText: CharSequence?,
            neutralListener: DialogInterface.OnClickListener?,
            onDialogReady: OnDialogReady?,
            softInputMode: SoftInputMode
        ): AlertDialog {

            val prefs = DeskClockApplication.getDefaultSharedPreferences(context)
            val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))
            val displayMetrics = context.resources.displayMetrics

            // Builder
            val builder = if (styleRes != null) MaterialAlertDialogBuilder(context, styleRes)
            else MaterialAlertDialogBuilder(context)

            // Custom insets
            val verticalInset = dpToPx(12f, displayMetrics).toInt()
            val horizontalInset = dpToPx(18f, displayMetrics).toInt()

            builder.setBackgroundInsetStart(horizontalInset)
            builder.setBackgroundInsetEnd(horizontalInset)
            builder.setBackgroundInsetTop(verticalInset)
            builder.setBackgroundInsetBottom(verticalInset)

            // Title and icon
            if (title != null || icon != null) {
                val titleBinding = DialogTitleCustomBinding.inflate(LayoutInflater.from(context))

                if (icon != null) {
                    titleBinding.dialogTitle.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null)
                    titleBinding.dialogTitle.setCompoundDrawablePadding(dpToPx(18f, displayMetrics).toInt())
                }

                if (title != null) {
                    titleBinding.dialogTitle.text = title
                    titleBinding.dialogTitle.typeface = typeface
                }

                builder.setCustomTitle(titleBinding.root)
            }

            // Dialog view
            var dialogContent: View? = null

            // Message
            if (message != null) {
                val messageBinding = DialogMessageCustomBinding.inflate(LayoutInflater.from(context))
                messageBinding.dialogMessage.text = message
                messageBinding.dialogMessage.typeface = typeface

                dialogContent = messageBinding.root

                builder.setView(dialogContent)
            } else if (customView != null) {
                dialogContent = customView

                builder.setView(dialogContent)
            }

            val finalDialogContent = dialogContent

            if (positiveText != null) {
                builder.setPositiveButton(positiveText, positiveListener)
            }
            if (negativeText != null) {
                builder.setNegativeButton(negativeText, negativeListener)
            }
            if (neutralText != null) {
                builder.setNeutralButton(neutralText, neutralListener)
            }

            val dialog = builder.create()

            // Configure the scroll indicators and apply the typeface to the buttons
            dialog.setOnShowListener { d ->
                if (finalDialogContent != null) {
                    var scrollableView = finalDialogContent.findViewById<View>(R.id.scroll_view)

                    if (scrollableView == null) {
                        scrollableView = finalDialogContent.findViewById(R.id.app_picker_recycler_view)
                    }

                    if (scrollableView != null) {
                        configureScrollIndicators(scrollableView)
                    }
                }

                val positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                val negative = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                val neutral = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)

                if (positive != null) {
                    positive.typeface = typeface
                }
                if (negative != null) {
                    negative.typeface = typeface
                }
                if (neutral != null) {
                    neutral.typeface = typeface
                }

                if (onDialogReady != null) {
                    onDialogReady.onReady(dialog)
                }
            }

            // Window configuration
            val window: Window? = dialog.window

            if (window != null) {
                // Display within the cutout area
                ThemeUtils.allowDisplayCutout(window)

                // Soft input mode
                if (softInputMode == SoftInputMode.SHOW_KEYBOARD) {
                    //noinspection deprecation
                    val mode = if (!ThemeUtils.isTablet() && ThemeUtils.isPortrait())
                    // For phones in portrait mode, resize the window to keep the dialog buttons visible.
                        WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                    else WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN or WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE

                    window.setSoftInputMode(mode)
                }
            }

            return dialog
        }

        private fun configureScrollIndicators(scrollableView: View) {
            val scrollable = scrollableView.canScrollVertically(1) || scrollableView.canScrollVertically(-1)

            if (scrollable) {
                scrollableView.setScrollIndicators(View.SCROLL_INDICATOR_BOTTOM)
            }

            if (scrollableView is NestedScrollView) {
                scrollableView.setOnScrollChangeListener(
                    NestedScrollView.OnScrollChangeListener { v, scrollX, scrollY, oldScrollX, oldScrollY ->
                        updateIndicators(scrollableView)
                    })
            } else if (scrollableView is RecyclerView) {
                scrollableView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                    override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                        updateIndicators(recyclerView)
                    }
                })
            }
        }

        private fun updateIndicators(view: View) {
            view.setScrollIndicators(View.SCROLL_INDICATOR_TOP or View.SCROLL_INDICATOR_BOTTOM)

            val atTop = !view.canScrollVertically(-1)
            val atBottom = !view.canScrollVertically(1)

            if (atTop) {
                view.setScrollIndicators(View.SCROLL_INDICATOR_BOTTOM)
            }
            if (atBottom) {
                view.setScrollIndicators(View.SCROLL_INDICATOR_TOP)
            }
        }
    }

    fun interface OnDialogReady {
        fun onReady(dialog: AlertDialog)
    }

    enum class SoftInputMode {
        NONE,
        SHOW_KEYBOARD
    }
}
