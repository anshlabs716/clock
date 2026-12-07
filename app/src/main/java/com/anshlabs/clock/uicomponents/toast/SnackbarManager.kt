/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents.toast

import android.graphics.Typeface

import com.anshlabs.clock.R
import com.anshlabs.clock.utils.ThemeUtils
import com.google.android.material.snackbar.Snackbar

import java.lang.ref.WeakReference

/**
 * Manages visibility of Snackbar and allow preemptive dismiss of current displayed Snackbar.
 */
class SnackbarManager private constructor() {

    companion object {
        private var sSnackbar: WeakReference<Snackbar?>? = null

        @JvmStatic
        fun show(snackbar: Snackbar, typeface: Typeface?) {
            sSnackbar = WeakReference(snackbar)

            if (ThemeUtils.isTablet() || ThemeUtils.isPortrait(snackbar.context)) {
                snackbar.setAnchorView(R.id.desk_clock_button_layout)
            }

            ThemeUtils.applyTypeface(snackbar.view, typeface)

            snackbar.show()
        }

        @JvmStatic
        fun dismiss() {
            val snackbar = if (sSnackbar == null) null else sSnackbar!!.get()
            if (snackbar != null) {
                snackbar.dismiss()
                sSnackbar = null
            }
        }
    }
}
