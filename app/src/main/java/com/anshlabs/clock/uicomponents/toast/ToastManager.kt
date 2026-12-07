/*
 * Copyright (C) 2008 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents.toast

import android.widget.Toast

class ToastManager private constructor() {

    companion object {
        private var sToast: Toast? = null

        @JvmStatic
        fun setToast(toast: Toast) {
            if (sToast != null) sToast!!.cancel()
            sToast = toast
        }

        @JvmStatic
        fun cancelToast() {
            if (sToast != null) sToast!!.cancel()
            sToast = null
        }
    }
}
