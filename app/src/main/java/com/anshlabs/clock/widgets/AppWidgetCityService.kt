// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.widgets

import android.content.Intent
import android.widget.RemoteViewsService

class AppWidgetCityService {

    class DigitalAppWidgetCityService : RemoteViewsService() {

        override fun onGetViewFactory(i: Intent): RemoteViewsFactory {
            return DigitalAppWidgetCityViewsFactory(applicationContext, i)
        }
    }
}
