// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.utils

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.UserManager
import android.os.Vibrator

import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.Arrays
import java.util.HashSet
import java.util.Locale

class DeviceUtils {

    companion object {

        /**
         * Checks whether the current user is unlocked on the device.
         *
         * <p>This method returns {@code true} if the device is running Android 7.0 (API level 24)
         * or higher and the user has completed the unlock process (e.g., after device boot).</p>
         *
         * <p>Accessing certain data or services before the user is unlocked may cause
         * security exceptions or return null results, so this check is useful when working with
         * file-based encryption or user-specific resources.</p>
         *
         * @param context The context used to retrieve the {@link UserManager} system service.
         * @return {@code true} if the user is unlocked and the SDK version is at least Android 7.0;
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isUserUnlocked(context: Context): Boolean {
            // Direct Boot doesn't exist before Android 7
            if (!SdkUtils.isAtLeastAndroid7()) {
                return true
            }

            val userManager = context.applicationContext.getSystemService(UserManager::class.java)
            // Can't determine, assume unlocked
            if (userManager == null) {
                return true
            }

            return userManager.isUserUnlocked
        }

        /**
         * Check if the device is running MIUI.
         * <p>
         * By default, HyperOS is excluded from verification.
         * If you want to include HyperOS in the verification, pass excludeHyperOS as false.
         *
         * @param excludeHyperOS Indicate whether to exclude HyperOS.
         * @return {@code true} if the device is running MIUI ; {@code false} otherwise.
         */
        @JvmStatic
        fun isMiui(excludeHyperOS: Boolean): Boolean {
            // Check if the device is from Xiaomi, Redmi or POCO.
            val brand = Build.BRAND.lowercase(Locale.getDefault())
            val xiaomiBrands: Set<String> = HashSet(Arrays.asList("xiaomi", "redmi", "poco"))
            if (!xiaomiBrands.contains(brand)) {
                return false
            }

            // This feature is present in both MIUI and HyperOS.
            val miuiVersion = getProperty("ro.miui.ui.version.name")
            val isMiui = miuiVersion != null && miuiVersion.trim { it <= ' ' }.isNotEmpty()
            // This feature is exclusive to HyperOS and is not present in MIUI.
            val hyperOSVersion = getProperty("ro.mi.os.version.name")
            val isHyperOS = hyperOSVersion != null && hyperOSVersion.trim { it <= ' ' }.isNotEmpty()

            return isMiui && (!excludeHyperOS || !isHyperOS)
        }

        /**
         * Private method to get the value of a system property.
         */
        private fun getProperty(property: String): String? {
            var reader: BufferedReader? = null
            try {
                val process = Runtime.getRuntime().exec("getprop " + property)
                reader = BufferedReader(InputStreamReader(process.inputStream), 1024)
                return reader.readLine()
            } catch (ignored: IOException) {
                return null
            } finally {
                if (reader != null) {
                    try {
                        reader.close()
                    } catch (ignored: IOException) {
                    }
                }
            }
        }

        /**
         * Overload of isMiui method with excludeHyperOS set to true by default.
         */
        @JvmStatic
        fun isMiui(): Boolean {
            return isMiui(true)
        }

        /**
         * @return {@code true} if a vibrator is available on the device. {@code false} otherwise.
         */
        @JvmStatic
        fun hasVibrator(context: Context): Boolean {
            val vibrator = context.applicationContext.getSystemService(Vibrator::class.java)
            return vibrator != null && vibrator.hasVibrator()
        }

        /**
         * @return {@code true} if the device has a back flash. {@code false} otherwise.
         */
        @JvmStatic
        fun hasBackFlash(context: Context): Boolean {
            val cameraManager = context.applicationContext.getSystemService(CameraManager::class.java)
            try {
                for (cameraId in cameraManager.getCameraIdList()) {
                    val characteristics = cameraManager.getCameraCharacteristics(cameraId)
                    val lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING)
                    val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE)

                    if (lensFacing != null && lensFacing == CameraCharacteristics.LENS_FACING_BACK && hasFlash != null && hasFlash) {
                        return true
                    }
                }
            } catch (e: CameraAccessException) {
                LogUtils.e("AlarmUtils - Failed to access the flash unit", e)
            }
            return false
        }

        /**
         * Returns the ID of the first rear-facing camera equipped with a flash unit, or {@code null} if unavailable.
         */
        @JvmStatic
        fun getBackCameraId(cameraManager: CameraManager?): String? {
            if (cameraManager == null) {
                return null
            }

            try {
                for (id in cameraManager.getCameraIdList()) {
                    val characteristics = cameraManager.getCameraCharacteristics(id)
                    val lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING)
                    val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE)
                    if (lensFacing != null && lensFacing == CameraCharacteristics.LENS_FACING_BACK && java.lang.Boolean.TRUE == hasFlash) {
                        return id
                    }
                }
            } catch (e: CameraAccessException) {
                LogUtils.e("Failed to access the flash unit", e)
            }

            return null
        }

        /**
         * Turns the camera flash torch mode on or off for the specified camera ID.
         */
        @JvmStatic
        fun toggleFlash(cameraManager: CameraManager?, cameraId: String?, state: Boolean) {
            if (cameraManager == null || cameraId == null) {
                return
            }

            try {
                cameraManager.setTorchMode(cameraId, state)
            } catch (e: CameraAccessException) {
                LogUtils.e("Failed to toggle the flash unit", e)
            }
        }
    }
}
