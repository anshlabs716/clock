// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.utils

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns

import androidx.activity.result.ActivityResultLauncher

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.settings.PreferencesKeys.FILE_ALARM_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.FILE_ALARM_FONT
import com.anshlabs.clock.settings.PreferencesKeys.FILE_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.FILE_GENERAL_FONT
import com.anshlabs.clock.settings.PreferencesKeys.FILE_SCREENSAVER_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.FILE_SCREENSAVER_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.FILE_SPECIFIC_ALARM_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.FILE_STOPWATCH_FONT
import com.anshlabs.clock.settings.PreferencesKeys.FILE_SYSTEM_RINGTONE
import com.anshlabs.clock.settings.PreferencesKeys.FILE_TIMER_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.FILE_TIMER_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_GENERAL_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_DURATION_FONT
import com.anshlabs.clock.uicomponents.toast.CustomToast

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.Normalizer
import java.util.Objects
import java.util.UUID

class FileUtils {

    companion object {

        /**
         * Copies the given file to device-protected storage for Direct Boot compatibility.
         *
         * @param context   a context used to resolve storage location
         * @param sourceUri the URI of the source file to copy
         * @param title     a title used to generate a safe filename
         * @return a URI pointing to the copied file in device-protected storage, or null if the copy failed
         */
        @JvmStatic
        fun copyFileToDeviceProtectedStorage(context: Context, sourceUri: Uri, title: String): Uri? {
            val storageContext = Utils.getSafeStorageContext(context)

            val sourceSize = getFileSize(storageContext, sourceUri)

            val existingFiles = storageContext.filesDir.listFiles()
            val safeTitle = toSafeFileName(title)

            if (existingFiles != null) {
                for (file in existingFiles) {
                    if (file.getName().startsWith(safeTitle)) {
                        if (file.length() == sourceSize) {
                            // Already copied
                            return Uri.fromFile(file)
                        }
                    }
                }
            }

            // Copy if not found
            val filename = safeTitle + "_" + UUID.randomUUID().toString()
            val destFile = File(storageContext.filesDir, filename)
            try {
                storageContext.contentResolver.openInputStream(sourceUri).use { inputStream ->
                    FileOutputStream(destFile).use { outputStream ->
                        if (inputStream != null) {
                            val buffer = ByteArray(4096)
                            var bytesRead: Int
                            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                                outputStream.write(buffer, 0, bytesRead)
                            }
                            return Uri.fromFile(destFile)
                        } else {
                            LogUtils.e("InputStream null for URI: " + sourceUri)
                        }
                    }
                }
            } catch (e: IOException) {
                LogUtils.e("Failed to copy ringtone", e)
            }

            return null
        }

        /**
         * Gets the size of a file for mixed uri formats.
         *
         * <p>File pickers usually use {@code content://} but files stored in DeviceProtected storage
         * use {@code file://}.</p>
         */
        @JvmStatic
        fun getFileSize(context: Context, uri: Uri): Long {
            var size: Long = -1

            val scheme = uri.getScheme()
            if ("file".equals(scheme, ignoreCase = true)) {
                val file = File(Objects.requireNonNull(uri.getPath())!!)
                if (file.exists()) {
                    size = file.length()
                }
            } else if ("content".equals(scheme, ignoreCase = true)) {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null).use { cursor ->
                    if (cursor != null && cursor.moveToFirst()) {
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (!cursor.isNull(sizeIndex)) {
                            size = cursor.getLong(sizeIndex)
                        }
                    }
                }
            }

            // As a fallback: read the whole stream
            if (size < 0) {
                try {
                    context.contentResolver.openInputStream(uri).use { inputStream ->
                        if (inputStream != null) {
                            val buffer = ByteArray(8192)
                            var read: Int
                            size = 0
                            while (inputStream.read(buffer).also { read = it } != -1) {
                                size += read
                            }
                        }
                    }
                } catch (e: IOException) {
                    LogUtils.e("Failed to determine file size of ringtone", e)
                }
            }

            return size
        }

        /**
         * Converts a given file title into a "safe" filename that can be stored
         * in the app's private storage without issues.
         *
         * <p>This method performs two main steps:
         * <ol>
         *   <li>Normalization of accented characters (e.g., é → e, à → a) to ensure ASCII compatibility.</li>
         *   <li>Replacement of any character not allowed in filenames (anything other than
         *       letters, digits, dot, or hyphen) with an underscore '_'.</li>
         * </ol>
         *
         * @param title The file title, possibly containing accents or special characters.
         * @return A sanitized string that can be safely used as a filename in app storage.
         */
        @JvmStatic
        fun toSafeFileName(title: String): String {
            // Normalize accented characters to their base form (é → e, ü → u, etc.) and remove diacritical marks
            val normalized = Normalizer.normalize(title, Normalizer.Form.NFD).replace("\\p{M}".toRegex(), "")

            // Replace any remaining non-alphanumeric character (except dot or hyphen) with an underscore
            return normalized.replace("[^a-zA-Z0-9.\\-]".toRegex(), "_")
        }

        /**
         * Opens a file picker allowing the user to select either a font file or an image file.
         *
         * @param launcher   The ActivityResultLauncher used to start the document picker.
         * @param isFontFile True to filter for font files, false to filter for image files.
         */
        @JvmStatic
        fun selectFile(launcher: ActivityResultLauncher<Intent>, isFontFile: Boolean) {
            val type = if (isFontFile) "*/*" else "image/*"
            val mimeTypes = if (isFontFile)
                arrayOf("application/x-font-ttf", "application/x-font-otf", "font/ttf", "font/otf")
            else
                arrayOf("image/jpeg", "image/png")

            launcher.launch(
                Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(type)
                    .putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes)
            )
        }

        /**
         * Deletes a file from storage and removes its associated preference entry.
         *
         * @param context     Application context.
         * @param accentStyle The resolved accent color (taking auto night mode into account).
         * @param font        The font used for the Toast message.
         * @param path        The absolute path of the file to delete.
         * @param isFontFile  True if the deleted file is a font, false if it is an image.
         */
        @JvmStatic
        fun deleteCustomFile(context: Context, accentStyle: Int, font: Typeface?, path: String,
                             isFontFile: Boolean) {

            AppExecutors.getBackgroundPool().execute {
                clearFile(path)

                AppExecutors.getMainThread().post {
                    CustomToast.show(context.applicationContext, accentStyle, font, if (isFontFile)
                        R.string.custom_font_toast_message_deleted
                    else
                        R.string.background_image_toast_message_deleted
                    )
                }
            }
        }

        /**
         * Deletes the file at the given path if it exists and is a regular file.
         *
         * @param path The absolute path of the file to delete.
         */
        @JvmStatic
        fun clearFile(path: String?) {
            if (path != null) {
                val file = File(path)
                if (file.exists() && file.isFile) {
                    val deleted = file.delete()
                    if (!deleted) {
                        LogUtils.w("Unable to delete file: " + path)
                    }
                }
            }
        }

        /**
         * Scans both standard and device-protected storage to physically delete all custom media files (fonts and background images)
         * used by the application.
         *
         * <p>This prevents file leaks and ensures a completely clean state during a reset or a restore.</p>
         *
         * @param context The context used to access the application's storage directories.
         */
        @JvmStatic
        fun wipeAllCustomFiles(context: Context) {
            val directoriesToScan = arrayOf(context.filesDir, Utils.getSafeStorageContext(context).filesDir)

            for (dir in directoriesToScan) {
                if (dir != null) {
                    val files = dir.listFiles()
                    if (files != null) {
                        for (file in files) {
                            val fileName = file.getName()
                            if (getCustomFilePrefKey(fileName) != null
                                || fileName.startsWith(FILE_SPECIFIC_ALARM_BACKGROUND)
                                || fileName.startsWith(FILE_SYSTEM_RINGTONE)) {
                                clearFile(file.getAbsolutePath())
                            }
                        }
                    }
                }
            }
        }

        /**
         * Returns the corresponding preference key for a given custom file (font or background image).
         *
         * @param fileName The name of the file to check.
         * @return The associated preference key, or null if the file is not a recognized custom media file.
         */
        @JvmStatic
        fun getCustomFilePrefKey(fileName: String): String? {
            if (fileName.startsWith(FILE_GENERAL_FONT)) {
                return KEY_GENERAL_FONT
            } else if (fileName.startsWith(FILE_ALARM_FONT)) {
                return KEY_ALARM_FONT
            } else if (fileName.startsWith(FILE_ALARM_BACKGROUND)) {
                return KEY_ALARM_BACKGROUND_IMAGE
            } else if (fileName.startsWith(FILE_TIMER_FONT)) {
                return KEY_TIMER_DURATION_FONT
            } else if (fileName.startsWith(FILE_TIMER_BACKGROUND)) {
                return KEY_TIMER_BACKGROUND_IMAGE
            } else if (fileName.startsWith(FILE_STOPWATCH_FONT)) {
                return KEY_SW_FONT
            } else if (fileName.startsWith(FILE_SCREENSAVER_DIGITAL_CLOCK_FONT)) {
                return KEY_SCREENSAVER_DIGITAL_CLOCK_FONT
            } else if (fileName.startsWith(FILE_SCREENSAVER_BACKGROUND)) {
                return KEY_SCREENSAVER_BACKGROUND_IMAGE
            } else if (fileName.startsWith(FILE_DIGITAL_CLOCK_FONT)) {
                return KEY_DIGITAL_CLOCK_FONT
            }

            return null
        }
    }
}
