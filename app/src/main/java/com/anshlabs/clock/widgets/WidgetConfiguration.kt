// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.widgets

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.anshlabs.clock.R
import com.anshlabs.clock.settings.AppWidgetAnalogSettingsFragment
import com.anshlabs.clock.settings.AppWidgetDigitalSettingsFragment
import com.anshlabs.clock.settings.AppWidgetNextAlarmSettingsFragment
import com.anshlabs.clock.settings.AppWidgetVerticalSettingsFragment
import com.anshlabs.clock.uicomponents.CollapsingToolbarBaseActivity
import com.anshlabs.clock.utils.WidgetUtils.Companion.KEY_LAUNCHED_FROM_WIDGET

/**
 * Class called when the user launches the widget configuration from the widget.
 */
class WidgetConfiguration {

    class AnalogWidgetConfiguration : CollapsingToolbarBaseActivity() {

        override fun getActivityTitle(): String {
            return getString(R.string.analog_widget)
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)

            showFragmentFromWidget(this, savedInstanceState, AppWidgetAnalogSettingsFragment())
        }
    }

    class DigitalWidgetConfiguration : CollapsingToolbarBaseActivity() {

        override fun getActivityTitle(): String {
            return getString(R.string.digital_widget)
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)

            showFragmentFromWidget(this, savedInstanceState, AppWidgetDigitalSettingsFragment())
        }
    }

    class VerticalWidgetConfiguration : CollapsingToolbarBaseActivity() {

        override fun getActivityTitle(): String {
            return getString(R.string.digital_widget)
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)

            showFragmentFromWidget(this, savedInstanceState, AppWidgetVerticalSettingsFragment())
        }
    }

    class NextAlarmWidgetConfiguration : CollapsingToolbarBaseActivity() {

        override fun getActivityTitle(): String {
            return getString(R.string.digital_widget)
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)

            showFragmentFromWidget(this, savedInstanceState, AppWidgetNextAlarmSettingsFragment())
        }
    }

    companion object {
        @JvmStatic
        fun showFragmentFromWidget(activity: AppCompatActivity, savedInstanceState: Bundle?,
                                   fragment: Fragment) {

            if (savedInstanceState == null) {
                var args = fragment.arguments
                if (args == null) {
                    args = Bundle()
                }
                args.putBoolean(KEY_LAUNCHED_FROM_WIDGET, true)
                fragment.arguments = args

                activity.supportFragmentManager.beginTransaction()
                    .replace(R.id.content_frame, fragment)
                    .disallowAddToBackStack()
                    .commit()
            }
        }
    }
}
