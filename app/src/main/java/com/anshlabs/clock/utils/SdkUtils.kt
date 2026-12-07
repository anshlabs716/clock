// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.utils

import android.os.Build

/**
 * Utility class centralizing Android SDK version checks.
 */
class SdkUtils {

    companion object {

        /**
         * Generic method.
         *
         * @return {@code true} if the current version is at least equal to {@code versionCode}.
         * {@code false}otherwise.
         */
        @JvmStatic
        fun isAtLeastVersion(versionCode: Int): Boolean {
            return Build.VERSION.SDK_INT >= versionCode
        }

        /**
         * @return {@code true} if the API version is greater than or equal to 24 (Nougat).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAtLeastAndroid7(): Boolean {
            return isAtLeastVersion(Build.VERSION_CODES.N)
        }

        /**
         * @return {@code true} if the API version is greater than or equal to 25 (Nougat - Android 7.1).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAtLeastAndroid71(): Boolean {
            return isAtLeastVersion(Build.VERSION_CODES.N_MR1)
        }

        /**
         * @return {@code true} if the API version is greater than or equal to 26 (Oreo).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAtLeastAndroid8(): Boolean {
            return isAtLeastVersion(Build.VERSION_CODES.O)
        }

        /**
         * @return {@code true} if the API version is greater than or equal to 27 (Oreo - Android 8.1).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAtLeastAndroid81(): Boolean {
            return isAtLeastVersion(Build.VERSION_CODES.O_MR1)
        }

        /**
         * @return {@code true} if the API version is greater than or equal to 28 (Pie).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAtLeastAndroid9(): Boolean {
            return isAtLeastVersion(Build.VERSION_CODES.P)
        }

        /**
         * @return {@code true} if the API version is greater than or equal to 29 (Quince Tart).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAtLeastAndroid10(): Boolean {
            return isAtLeastVersion(Build.VERSION_CODES.Q)
        }

        /**
         * @return {@code true} if the API version is greater than or equal to 30 (Red Velvet Cake).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAtLeastAndroid11(): Boolean {
            return isAtLeastVersion(Build.VERSION_CODES.R)
        }

        /**
         * @return {@code true} if the API version is before 30 (Red Velvet Cake).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isBeforeAndroid11(): Boolean {
            return !isAtLeastAndroid11()
        }

        /**
         * @return {@code true} if the API version is greater than or equal to 31 (Snow Cone).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAtLeastAndroid12(): Boolean {
            return isAtLeastVersion(Build.VERSION_CODES.S)
        }

        /**
         * @return {@code true} if the API version is before 31 (Snow Cone).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isBeforeAndroid12(): Boolean {
            return !isAtLeastAndroid12()
        }

        /**
         * @return {@code true} if the API version is greater than or equal to 33 (Tiramisu).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAtLeastAndroid13(): Boolean {
            return isAtLeastVersion(Build.VERSION_CODES.TIRAMISU)
        }

        /**
         * @return {@code true} if the API version is greater than or equal to 34 (Upside Down Cake).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAtLeastAndroid14(): Boolean {
            return isAtLeastVersion(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
        }

        /**
         * @return {@code true} if the API version is greater than or equal to 36 (Baklava).
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAtLeastAndroid16(): Boolean {
            return isAtLeastVersion(Build.VERSION_CODES.BAKLAVA)
        }
    }
}
