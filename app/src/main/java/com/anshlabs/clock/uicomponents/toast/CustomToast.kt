// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.uicomponents.toast

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import android.widget.Toast

import com.anshlabs.clock.R
import com.anshlabs.clock.utils.ThemeUtils

/**
 * Utility class for displaying custom styled toasts using the application's
 * selected accent color and font preferences.
 *
 * <p>This class automatically applies the correct themed context so that the toast
 * respects the user's accent color, night mode settings, and custom font.</p>
 */
class CustomToast {

    companion object {
        /**
         * Inflates and configures the custom toast layout.
         *
         * <p>This method applies the themed context, sets the message text,
         * applies the appropriate background and font, and returns the fully
         * prepared view ready to be used inside a Toast.</p>
         *
         * @param context     the base context used to resolve theme and resources
         * @param accentStyle the resolved accent color (taking auto night mode into account).
         * @param typeface    the {@link Typeface} applied to the text
         * @param message     the text to display inside the toast
         * @return a fully configured toast layout view
         */
        @SuppressLint("InflateParams")
        private fun createLayout(context: Context, accentStyle: Int, typeface: Typeface?, message: String): View {

            val themedContext = ThemeUtils.getThemedContext(context, accentStyle)
            val displayMetrics = themedContext.resources.displayMetrics

            val layout = LayoutInflater.from(themedContext).inflate(R.layout.custom_toast, null)

            val text = layout.findViewById<TextView>(R.id.toast_text)
            text.background = ThemeUtils.pillBackgroundFromAttr(
                themedContext, displayMetrics, com.google.android.material.R.attr.colorSecondary
            )
            text.text = message

            if (typeface != null) {
                text.typeface = typeface
            }

            return layout
        }

        /**
         * Creates a Toast instance using the given layout and duration.
         *
         * <p>The toast is built using the themed context to ensure proper
         * styling across light and dark modes. The returned Toast is not
         * shown automatically and must be displayed by the caller.</p>
         *
         * <p>Note: even if {@code Toast.setView(View)} is obsolete, its use is not problematic;
         * indeed, apps targeting API level 30 or higher that are in the background will
         * not have custom toast views displayed.</p>
         *
         * @param layout   the custom layout to display inside the toast
         * @param duration the toast duration (e.g., Toast.LENGTH_SHORT or Toast.LENGTH_LONG)
         * @return a configured Toast instance ready to be shown
         */
        private fun buildToast(layout: View, duration: Int): Toast {
            val toast = Toast(layout.context)
            toast.duration = duration
            //noinspection deprecation
            toast.setView(layout)

            return toast
        }

        /**
         * Displays a short custom toast using a string resource.
         */
        @JvmStatic
        fun show(context: Context, accentStyle: Int, typeface: Typeface?, messageRes: Int) {
            val layout = createLayout(context, accentStyle, typeface, context.getString(messageRes))
            buildToast(layout, Toast.LENGTH_SHORT).show()
        }

        /**
         * Displays a long-duration custom toast with the given text.
         */
        @JvmStatic
        fun showLong(context: Context, accentStyle: Int, typeface: Typeface?, message: String) {
            val layout = createLayout(context, accentStyle, typeface, message)
            buildToast(layout, Toast.LENGTH_LONG).show()
        }

        /**
         * Displays a long-duration custom toast while ensuring that any previously
         * shown toast is canceled before displaying the new one.
         *
         * <p>This is useful in situations where multiple toasts may be triggered in
         * quick succession, such as alarm snooze actions.</p>
         */
        @JvmStatic
        fun showLongWithManager(context: Context, accentStyle: Int, typeface: Typeface?, message: String) {

            val layout = createLayout(context, accentStyle, typeface, message)
            val toast = buildToast(layout, Toast.LENGTH_LONG)

            ToastManager.setToast(toast)
            toast.show()
        }
    }
}
