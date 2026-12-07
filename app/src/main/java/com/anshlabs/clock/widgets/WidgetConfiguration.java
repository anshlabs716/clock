// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.widgets;

import static com.anshlabs.clock.utils.WidgetUtils.KEY_LAUNCHED_FROM_WIDGET;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.anshlabs.clock.R;
import com.anshlabs.clock.settings.AppWidgetAnalogSettingsFragment;
import com.anshlabs.clock.settings.AppWidgetDigitalSettingsFragment;
import com.anshlabs.clock.settings.AppWidgetNextAlarmSettingsFragment;
import com.anshlabs.clock.settings.AppWidgetVerticalSettingsFragment;
import com.anshlabs.clock.uicomponents.CollapsingToolbarBaseActivity;

/**
 * Class called when the user launches the widget configuration from the widget.
 */
public class WidgetConfiguration {

    public static class AnalogWidgetConfiguration extends CollapsingToolbarBaseActivity {

        @Override
        protected String getActivityTitle() {
            return getString(R.string.analog_widget);
        }

        @Override
        public void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);

            showFragmentFromWidget(this, savedInstanceState, new AppWidgetAnalogSettingsFragment());
        }
    }

    public static class DigitalWidgetConfiguration extends CollapsingToolbarBaseActivity {

        @Override
        protected String getActivityTitle() {
            return getString(R.string.digital_widget);
        }

        @Override
        public void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);

            showFragmentFromWidget(this, savedInstanceState, new AppWidgetDigitalSettingsFragment());
        }
    }

    public static class VerticalWidgetConfiguration extends CollapsingToolbarBaseActivity {

        @Override
        protected String getActivityTitle() {
            return getString(R.string.digital_widget);
        }

        @Override
        public void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);

            showFragmentFromWidget(this, savedInstanceState, new AppWidgetVerticalSettingsFragment());
        }
    }

    public static class NextAlarmWidgetConfiguration extends CollapsingToolbarBaseActivity {

        @Override
        protected String getActivityTitle() {
            return getString(R.string.digital_widget);
        }

        @Override
        public void onCreate(@Nullable Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);

            showFragmentFromWidget(this, savedInstanceState, new AppWidgetNextAlarmSettingsFragment());
        }
    }

    public static void showFragmentFromWidget(@NonNull AppCompatActivity activity, @Nullable Bundle savedInstanceState,
                                              @NonNull Fragment fragment) {

        if (savedInstanceState == null) {
            Bundle args = fragment.getArguments();
            if (args == null) {
                args = new Bundle();
            }
            args.putBoolean(KEY_LAUNCHED_FROM_WIDGET, true);
            fragment.setArguments(args);

            activity.getSupportFragmentManager().beginTransaction()
                .replace(R.id.content_frame, fragment)
                .disallowAddToBackStack()
                .commit();
        }
    }

}
