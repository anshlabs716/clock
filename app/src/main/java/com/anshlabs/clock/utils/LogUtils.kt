/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.utils

import android.content.Context
import android.os.Build
import android.util.Log

import com.anshlabs.clock.BuildConfig
import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.SettingsDAO

import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.io.FileWriter
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Objects

class LogUtils {

    companion object {

        /**
         * Default logger used for generic logging, i.eTAG. when a specific log tag isn't specified.
         */
        private val DEFAULT_LOGGER = Logger("Clock")

        @JvmStatic
        fun v(message: String, vararg args: Any?) {
            DEFAULT_LOGGER.v(message, *args)
        }

        @JvmStatic
        fun d(message: String, vararg args: Any?) {
            DEFAULT_LOGGER.d(message, *args)
        }

        @JvmStatic
        fun i(message: String, vararg args: Any?) {
            DEFAULT_LOGGER.i(message, *args)
        }

        @JvmStatic
        fun w(message: String, vararg args: Any?) {
            DEFAULT_LOGGER.w(message, *args)
        }

        @JvmStatic
        fun e(message: String, vararg args: Any?) {
            DEFAULT_LOGGER.e(message, *args)
        }

        @JvmStatic
        fun e(message: String, e: Throwable) {
            DEFAULT_LOGGER.e(message, e)
        }

        @JvmStatic
        fun wtf(message: String, vararg args: Any?) {
            DEFAULT_LOGGER.wtf(message, *args)
        }

        @JvmStatic
        fun wtf(e: Throwable) {
            DEFAULT_LOGGER.wtf(e)
        }

        /**
         * Retrieve locally saved custom logs via LogUtils.
         * These logs are usually stored in an internal file of the application.
         */
        @JvmStatic
        fun getSavedLocalLogs(context: Context): String {
            val localLogFile = getLocalLogFile(context)
            if (!localLogFile.exists()) {
                return ""
            }

            val builder = StringBuilder()

            try {
                BufferedReader(FileReader(localLogFile)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        builder.append(line).append("\n")
                    }
                }
            } catch (e: IOException) {
                Log.e("LogUtils", "Error reading local log file", e)
            }

            return builder.toString()
        }

        /**
         * Delete the local file where custom logs are saved.
         */
        @JvmStatic
        fun clearSavedLocalLogs(context: Context) {
            val localLogFile = getLocalLogFile(context)
            if (localLogFile.exists()) {
                val deleted = localLogFile.delete()
                if (!deleted) {
                    Log.e("LogUtils", "Failed to delete local log file")
                }
            }
        }

        /**
         * Return the local file where custom logs are saved.
         * The file is located in the application's private directory (accessible via getFilesDir()).
         */
        private fun getLocalLogFile(context: Context): File {
            val storageContext = Utils.getSafeStorageContext(context)
            return File(storageContext.filesDir, "log_utils_logs.txt")
        }

        /**
         * Add a line of text to the end of the custom log file.
         */
        private fun appendToFile(context: Context, logLine: String) {
            try {
                FileWriter(getLocalLogFile(context), true).use { writer ->
                    writer.write(logLine + "\n")
                }
            } catch (e: IOException) {
                Log.e("LogUtils", "Error writing to local log file", e)
            }
        }

        /**
         * Generates a header containing basic device and application information.
         * <p>
         * The header includes:
         * <ul>
         *   <li>Device manufacturer</li>
         *   <li>Device model</li>
         *   <li>Device code name</li>
         *   <li>Android version and SDK level</li>
         *   <li>Application version name and code</li>
         * </ul>
         * An empty line is added at the end to visually separate the header from the logs.
         *
         * @return A formatted string containing the log file header.
         */
        @JvmStatic
        fun generateLocalLogFileHeader(): String {
            return "Device Manufacturer: " + Build.MANUFACTURER + "\n" +
                "Device Model: " + Build.MODEL + "\n" +
                "Device Code Name: " + Build.DEVICE + "\n" +
                "Android Version: " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")" + "\n" +
                "App Version: " + BuildConfig.VERSION_NAME + " (Code " + BuildConfig.VERSION_CODE + ")" + "\n" +
                // Empty line to separate header and logs
                "\n"
        }
    }

    data class Logger(val logTag: String) {

        private fun isLoggingEnabled(): Boolean {
            val context = DeskClockApplication.getAppContext()
            if (context == null) return false

            val prefs = DeskClockApplication.getDefaultSharedPreferences(context)
            return BuildConfig.DEBUG || SettingsDAO.isDebugSettingsDisplayed(prefs)
        }

        private fun format(level: String, message: String, vararg args: Any?): String {
            val formatted = if (args == null || args.isEmpty()) message else String.format(message, *args)
            val timestamp = Objects.requireNonNull(DATE_FORMAT.get())!!.format(Date())
            return timestamp + " [" + level + "] " + logTag + ": " + formatted
        }

        fun v(message: String, vararg args: Any?) {
            if (isVerboseLoggable()) {
                val log = format("VERBOSE", message, *args)
                Log.v(logTag, log)
                appendToFileCompat(log)
            }
        }

        fun d(message: String, vararg args: Any?) {
            if (isDebugLoggable()) {
                val log = format("DEBUG", message, *args)
                Log.d(logTag, log)
                appendToFileCompat(log)
            }
        }

        fun i(message: String, vararg args: Any?) {
            if (isInfoLoggable()) {
                val log = format("INFO", message, *args)
                Log.i(logTag, log)
                appendToFileCompat(log)
            }
        }

        fun w(message: String, vararg args: Any?) {
            if (isWarnLoggable()) {
                val log = format("WARN", message, *args)
                Log.w(logTag, log)
                appendToFileCompat(log)
            }
        }

        fun e(message: String, vararg args: Any?) {
            if (isErrorLoggable()) {
                val log = format("ERROR", message, *args)
                Log.e(logTag, log)
                appendToFileCompat(log)
            }
        }

        fun e(message: String, e: Throwable) {
            if (isErrorLoggable()) {
                val log = format("ERROR", message) + " — " + Log.getStackTraceString(e)
                Log.e(logTag, log)
                appendToFileCompat(log)
            }
        }

        fun wtf(message: String, vararg args: Any?) {
            if (isWtfLoggable()) {
                val log = format("WTF", message, *args)
                Log.wtf(logTag, log)
                appendToFileCompat(log)
            }
        }

        fun wtf(e: Throwable) {
            if (isWtfLoggable()) {
                val log = format("WTF", "Exception") + " — " + Log.getStackTraceString(e)
                Log.wtf(logTag, log)
                appendToFileCompat(log)
            }
        }

        private fun appendToFileCompat(log: String) {
            val appContext = DeskClockApplication.getAppContext()

            if (appContext == null) {
                return
            }

            AppExecutors.getBackgroundPool().execute { appendToFile(appContext, log) }
        }

        fun isVerboseLoggable(): Boolean {
            return isLoggingEnabled() || Log.isLoggable(logTag, Log.VERBOSE)
        }

        fun isDebugLoggable(): Boolean {
            return isLoggingEnabled() || Log.isLoggable(logTag, Log.DEBUG)
        }

        fun isInfoLoggable(): Boolean {
            return isLoggingEnabled() || Log.isLoggable(logTag, Log.INFO)
        }

        fun isWarnLoggable(): Boolean {
            return isLoggingEnabled() || Log.isLoggable(logTag, Log.WARN)
        }

        fun isErrorLoggable(): Boolean {
            return isLoggingEnabled() || Log.isLoggable(logTag, Log.ERROR)
        }

        fun isWtfLoggable(): Boolean {
            return isLoggingEnabled() || Log.isLoggable(logTag, Log.ASSERT)
        }

        companion object {
            private val DATE_FORMAT: ThreadLocal<SimpleDateFormat> = object : ThreadLocal<SimpleDateFormat>() {
                override fun initialValue(): SimpleDateFormat {
                    return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                }
            }
        }
    }
}
