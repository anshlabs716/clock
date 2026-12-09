/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.settings

import android.annotation.SuppressLint
import android.app.Activity.RESULT_OK
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.service.quicksettings.TileService
import android.text.Spannable
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan

import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.preference.Preference

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.base.KeepAliveService
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_SETTINGS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_BACKUP_RESTORE_PREFERENCES
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CLOCK_SETTINGS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_GENERAL_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_INTERFACE_CUSTOMIZATION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_PERMISSION_MESSAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_PERMISSIONS_MANAGEMENT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_SETTINGS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_STOPWATCH_SETTINGS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_DURATION_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_SETTINGS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_WIDGETS_SETTINGS
import com.anshlabs.clock.tiles.AlarmTileService
import com.anshlabs.clock.tiles.StopwatchTileService
import com.anshlabs.clock.tiles.TimerTileService
import com.anshlabs.clock.uicomponents.CollapsingToolbarBaseActivity
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.NotificationUtils.Companion.EXTRA_UPDATE_ALARM_NOTIFICATIONS
import com.anshlabs.clock.utils.PermissionUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils.Companion.EXTRA_UPDATE_WIDGETS

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Application settings
 */
class SettingsActivity : CollapsingToolbarBaseActivity() {

    override fun getActivityTitle(): String {
        // Already defined in the fragment.
        return ""
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.content_frame, SettingsFragment())
                .disallowAddToBackStack()
                .commit()
        }
    }

    class SettingsFragment : BaseSettingsScreenFragment(), Preference.OnPreferenceClickListener {

        private var mShowBackupRestoreDialog = false

        @JvmField
        var mInterfaceCustomizationPref: Preference? = null

        @JvmField
        var mClockSettingsPref: Preference? = null

        @JvmField
        var mAlarmSettingsPref: Preference? = null

        @JvmField
        var mTimerSettingsPref: Preference? = null

        @JvmField
        var mStopwatchSettingsPref: Preference? = null

        @JvmField
        var mScreensaverSettings: Preference? = null

        @JvmField
        var mWidgetsSettings: Preference? = null

        @JvmField
        var mPermissionsManagement: Preference? = null

        @JvmField
        var mPermissionMessage: Preference? = null

        @JvmField
        var mBackupRestorePref: Preference? = null

        private var mRestartDialog: AlertDialog? = null

        /**
         * Callback for getting the backup result.
         */
        private val backupToFile: ActivityResultLauncher<Intent> = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != RESULT_OK) {
                return@registerForActivityResult
            }

            val intent = result.data
            val uri: Uri? = if (intent == null) null else intent.data
            if (uri == null) {
                return@registerForActivityResult
            }

            val appContext: Context = requireContext().applicationContext
            val style = getAccentStyle()
            val font = getGeneralTypeface()

            AppExecutors.getBackgroundPool().execute {
                try {
                    backupPreferences(appContext, uri)

                    AppExecutors.getMainThread().post {
                        CustomToast.show(appContext, style, font, R.string.toast_message_for_backup)
                    }
                } catch (e: Exception) {
                    LogUtils.e("Error during backup", e)

                    AppExecutors.getMainThread().post {
                        CustomToast.show(appContext, style, font, R.string.toast_message_backup_error)
                    }
                }
            }
        }

        /**
         * Callback for getting the restoration result.
         */
        private val restoreFromFile: ActivityResultLauncher<Intent> = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != RESULT_OK) {
                return@registerForActivityResult
            }

            val intent = result.data
            val uri: Uri? = if (intent == null) null else intent.data
            if (uri == null) {
                return@registerForActivityResult
            }

            val appContext: Context = requireContext().applicationContext
            val style = getAccentStyle()
            val font = getGeneralTypeface()
            val prefs: SharedPreferences = getPrefs()

            BackupAndRestoreManager.isRestoringBackupOrIsResettingApp = true

            AppExecutors.getDiskIO().execute {
                try {
                    wipeCustomMediaBeforeRestore(appContext)

                    restorePreferences(appContext, uri)

                    AppExecutors.getMainThread().post {
                        applySettingsAfterRestore(appContext)

                        BackupAndRestoreManager.appNeedsRestart = true

                        if (isAdded && getActivity() != null && getActivity()!!.isFinishing == false) {
                            mRestartDialog = restartAppDialog(appContext, false)
                            mRestartDialog!!.show()
                        } else {
                            // If the user has left the screen, clear the notifications and force a restart without the dialog.
                            NotificationUtils.clearAllNotifications(appContext)

                            Utils.applyAppLanguage(SettingsDAO.getLanguageCode(prefs), false)

                            val restartIntent = Intent(appContext, DeskClock::class.java)
                            restartIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            restartIntent.putExtra(EXTRA_UPDATE_WIDGETS, true)
                            restartIntent.putExtra(EXTRA_UPDATE_ALARM_NOTIFICATIONS, true)

                            appContext.startActivity(restartIntent)
                            Runtime.getRuntime().exit(0)
                        }
                    }
                } catch (e: Exception) {
                    LogUtils.e("Error reading the restore file", e)

                    AppExecutors.getMainThread().post {
                        BackupAndRestoreManager.isRestoringBackupOrIsResettingApp = false

                        CustomToast.show(appContext, style, font, R.string.toast_message_restore_error)
                    }
                }
            }
        }

        override fun getFragmentTitle(): String {
            return getString(Utils.getStringResByBuildType(
                R.string.settings, R.string.setting_debug_title, R.string.setting_nightly_title))
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)

            addPreferencesFromResource(R.xml.settings)

            mInterfaceCustomizationPref = findPreference(KEY_INTERFACE_CUSTOMIZATION)
            mClockSettingsPref = findPreference(KEY_CLOCK_SETTINGS)
            mAlarmSettingsPref = findPreference(KEY_ALARM_SETTINGS)
            mTimerSettingsPref = findPreference(KEY_TIMER_SETTINGS)
            mStopwatchSettingsPref = findPreference(KEY_STOPWATCH_SETTINGS)
            mScreensaverSettings = findPreference(KEY_SCREENSAVER_SETTINGS)
            mWidgetsSettings = findPreference(KEY_WIDGETS_SETTINGS)
            mPermissionsManagement = findPreference(KEY_PERMISSIONS_MANAGEMENT)
            mPermissionMessage = findPreference(KEY_PERMISSION_MESSAGE)
            mBackupRestorePref = findPreference(KEY_BACKUP_RESTORE_PREFERENCES)

            if (savedInstanceState != null) {
                mShowBackupRestoreDialog = savedInstanceState.getBoolean(KEY_SHOW_BACKUP_RESTORE_DIALOG, false)
            }

            setupPreferences()

            onRefreshPreferencesState()

            requireActivity().onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    ThemeUtils.finishActivityWithTransition(requireActivity(), SettingsDAO.isFadeTransitionsEnabled(getPrefs()))
                }
            })
        }

        override fun onSaveInstanceState(outState: Bundle) {
            super.onSaveInstanceState(outState)

            outState.putBoolean(KEY_SHOW_BACKUP_RESTORE_DIALOG, mShowBackupRestoreDialog)
        }

        override fun onResume() {
            super.onResume()

            if (BackupAndRestoreManager.appNeedsRestart && (mRestartDialog == null || !mRestartDialog!!.isShowing)) {
                mRestartDialog = restartAppDialog(requireContext().applicationContext, false)
                mRestartDialog!!.show()
            } else if (mShowBackupRestoreDialog && (mActiveDialog == null || !mActiveDialog!!.isShowing())) {
                showBackupRestoreDialog()
            }
        }

        override fun onDestroyView() {
            if (mRestartDialog != null && mRestartDialog!!.isShowing) {
                mRestartDialog!!.dismiss()
                mRestartDialog = null
            }

            super.onDestroyView()
        }

        override fun onPreferenceClick(pref: Preference): Boolean {
            when (pref.key) {
                KEY_INTERFACE_CUSTOMIZATION -> animateAndShowFragment(InterfaceCustomizationFragment())
                KEY_CLOCK_SETTINGS -> animateAndShowFragment(ClockSettingsFragment())
                KEY_ALARM_SETTINGS -> animateAndShowFragment(AlarmSettingsFragment())
                KEY_TIMER_SETTINGS -> animateAndShowFragment(TimerSettingsFragment())
                KEY_STOPWATCH_SETTINGS -> animateAndShowFragment(StopwatchSettingsFragment())
                KEY_SCREENSAVER_SETTINGS -> animateAndShowFragment(ScreensaverSettingsActivity.ScreensaverSettingsFragment())
                KEY_WIDGETS_SETTINGS -> animateAndShowFragment(WidgetSettingsFragment())
                KEY_PERMISSION_MESSAGE, KEY_PERMISSIONS_MANAGEMENT -> animateAndShowFragment(
                    PermissionsManagementActivity.PermissionsManagementFragment()
                )
                KEY_BACKUP_RESTORE_PREFERENCES -> showBackupRestoreDialog()
            }

            return true
        }

        override fun isPreferenceVisible(pref: Preference, key: String): Boolean {
            return when (key) {
                KEY_CLOCK_SETTINGS -> SettingsDAO.isClockTabVisible(getPrefs())
                KEY_ALARM_SETTINGS -> SettingsDAO.isAlarmTabVisible(getPrefs())
                KEY_TIMER_SETTINGS -> SettingsDAO.isTimerTabVisible(getPrefs())
                KEY_STOPWATCH_SETTINGS -> SettingsDAO.isStopwatchTabVisible(getPrefs())
                KEY_PERMISSION_MESSAGE -> PermissionUtils.areEssentialPermissionsNotGranted(requireContext())
                else -> super.isPreferenceVisible(pref, key)
            }
        }

        override fun onRefreshPreferencesState() {
            invalidatePreferencesVisibility()
        }

        private fun setupPreferences() {
            mInterfaceCustomizationPref!!.setOnPreferenceClickListener(this)

            mClockSettingsPref!!.setOnPreferenceClickListener(this)

            mAlarmSettingsPref!!.setOnPreferenceClickListener(this)

            mTimerSettingsPref!!.setOnPreferenceClickListener(this)

            mStopwatchSettingsPref!!.setOnPreferenceClickListener(this)

            mScreensaverSettings!!.setOnPreferenceClickListener(this)

            mWidgetsSettings!!.setOnPreferenceClickListener(this)

            mPermissionsManagement!!.setOnPreferenceClickListener(this)

            mBackupRestorePref!!.setOnPreferenceClickListener(this)

            val builderPermissionMessage = SpannableStringBuilder()
            val messagePermission = requireContext().getString(R.string.settings_permission_message)
            val spannableMessagePermission: Spannable = SpannableString(messagePermission)
            spannableMessagePermission.setSpan(
                ForegroundColorSpan(ContextCompat.getColor(requireContext(), R.color.colorAlert)),
                0, messagePermission.length, 0)
            spannableMessagePermission.setSpan(StyleSpan(Typeface.BOLD), 0, messagePermission.length, 0)
            builderPermissionMessage.append(spannableMessagePermission)
            mPermissionMessage!!.setTitle(builderPermissionMessage)
            mPermissionMessage!!.setOnPreferenceClickListener(this)
        }

        private fun showBackupRestoreDialog() {
            mShowBackupRestoreDialog = true

            mActiveDialog = CustomDialog.create(
                requireContext(),
                null,
                AppCompatResources.getDrawable(requireContext(), R.drawable.ic_backup_restore),
                getString(R.string.backup_restore_title),
                getString(R.string.backup_restore_dialog_message),
                null,
                getString(android.R.string.cancel),
                null,
                getString(R.string.backup_button_title),
                { d, w ->
                    val fileFormat = SimpleDateFormat("yyyy_MM_dd_HH-mm-ss", Locale.US)
                    val currentDateAndTime = fileFormat.format(Date())
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .putExtra(Intent.EXTRA_TITLE, requireContext().getString(R.string.app_label)
                            + "_backup_" + currentDateAndTime + ".zip")
                        .setType("application/zip")

                    backupToFile.launch(intent)
                },
                getString(R.string.restore_button_title),
                { d, w ->
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/zip")

                    restoreFromFile.launch(intent)
                },
                { alertDialog -> alertDialog.setOnDismissListener { d -> mShowBackupRestoreDialog = false } },
                CustomDialog.SoftInputMode.NONE
            )

            mActiveDialog!!.show()
        }

        private fun backupPreferences(context: Context, uri: Uri) {
            context.contentResolver.openOutputStream(uri)!!.use { outputStream ->
                ZipOutputStream(outputStream).use { zipOutputStream ->
                    // The JSON file that contains all the settings
                    val jsonEntry = ZipEntry(BACKUP_JSON_FILE_NAME)
                    zipOutputStream.putNextEntry(jsonEntry)

                    BackupAndRestoreManager.settingsToJsonStream(context, getPrefs(), getPrefs().getAll(), zipOutputStream)

                    zipOutputStream.closeEntry()

                    // Other files for the general font, alarm font, alarm background image, etc
                    appendFileToZip(zipOutputStream, getPrefs().getString(KEY_GENERAL_FONT, null))
                    appendFileToZip(zipOutputStream, getPrefs().getString(KEY_ALARM_FONT, null))
                    appendFileToZip(zipOutputStream, getPrefs().getString(KEY_ALARM_BACKGROUND_IMAGE, null))
                    appendFileToZip(zipOutputStream, getPrefs().getString(KEY_TIMER_DURATION_FONT, null))
                    appendFileToZip(zipOutputStream, getPrefs().getString(KEY_TIMER_BACKGROUND_IMAGE, null))
                    appendFileToZip(zipOutputStream, getPrefs().getString(KEY_SW_FONT, null))
                    appendFileToZip(zipOutputStream, getPrefs().getString(KEY_DIGITAL_CLOCK_FONT, null))
                    appendFileToZip(zipOutputStream, getPrefs().getString(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT, null))
                    appendFileToZip(zipOutputStream, getPrefs().getString(KEY_SCREENSAVER_BACKGROUND_IMAGE, null))

                    val alarms: List<Alarm> = Alarm.getAlarms(context.contentResolver, null)
                    for (alarm in alarms) {
                        if (!TextUtils.isEmpty(alarm.backgroundImage)) {
                            appendFileToZip(zipOutputStream, alarm.backgroundImage)
                        }
                    }
                }
            }
        }

        private fun appendFileToZip(zipOutputStream: ZipOutputStream, filePath: String?) {
            if (filePath == null) {
                return
            }

            val file = File(filePath)
            if (!file.exists()) {
                return
            }

            val zipEntry = ZipEntry(file.name)
            zipOutputStream.putNextEntry(zipEntry)

            FileInputStream(file).use { fileInputStream ->
                val buffer = ByteArray(4096)
                var length: Int
                while (fileInputStream.read(buffer).also { length = it } > 0) {
                    zipOutputStream.write(buffer, 0, length)
                }
            }

            zipOutputStream.closeEntry()
        }

        @SuppressLint("ApplySharedPref")
        private fun wipeCustomMediaBeforeRestore(context: Context) {
            val editor = getPrefs().edit()
            editor.remove(KEY_GENERAL_FONT)
            editor.remove(KEY_ALARM_FONT)
            editor.remove(KEY_ALARM_BACKGROUND_IMAGE)
            editor.remove(KEY_TIMER_DURATION_FONT)
            editor.remove(KEY_TIMER_BACKGROUND_IMAGE)
            editor.remove(KEY_SW_FONT)
            editor.remove(KEY_DIGITAL_CLOCK_FONT)
            editor.remove(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT)
            editor.remove(KEY_SCREENSAVER_BACKGROUND_IMAGE)
            editor.commit()

            FileUtils.wipeAllCustomFiles(context)
        }

        private fun restorePreferences(context: Context, uri: Uri) {
            context.contentResolver.openInputStream(uri)!!.use { inputStream ->
                ZipInputStream(inputStream).use { zipInputStream ->
                    var zipEntry: ZipEntry? = zipInputStream.nextEntry

                    while (zipEntry != null) {
                        if (zipEntry.name == BACKUP_JSON_FILE_NAME) {
                            BackupAndRestoreManager.readJson(context, getPrefs(), zipInputStream)
                        } else {
                            restoreFileFromZip(context, zipInputStream, zipEntry.name)
                        }

                        zipInputStream.closeEntry()

                        zipEntry = zipInputStream.nextEntry
                    }
                }
            }
        }

        private fun restoreFileFromZip(context: Context, zipInputStream: ZipInputStream, fileName: String) {
            val safeContext: Context = Utils.getSafeStorageContext(context)
            val outputFile = File(safeContext.filesDir, fileName)

            FileOutputStream(outputFile).use { fos ->
                val buffer = ByteArray(4096)
                var length: Int
                while (zipInputStream.read(buffer).also { length = it } > 0) {
                    fos.write(buffer, 0, length)
                }
            }

            val prefKey = FileUtils.getCustomFilePrefKey(fileName)

            if (prefKey != null) {
                val oldFilePath = getPrefs().getString(prefKey, null)

                if (oldFilePath != null && oldFilePath != outputFile.absolutePath) {
                    FileUtils.clearFile(oldFilePath)
                }

                getPrefs().edit().putString(prefKey, outputFile.absolutePath).apply()
            }
        }

        private fun applySettingsAfterRestore(context: Context) {
            // Required to update the timer list.
            getDataModel().loadTimers()

            // Required to update the tab to display.
            getUiDataModel().updateActiveTabs()
            getUiDataModel().applyDefaultTabPreference()

            // Required to start/stop the foreground notification
            if (SettingsDAO.isForegroundServiceEnabled(getPrefs())) {
                try {
                    ContextCompat.startForegroundService(context, Intent(context, KeepAliveService::class.java))
                } catch (_: RuntimeException) {
                }
            } else {
                Utils.stopService(context, KeepAliveService::class.java)
            }

            // Required to update the tiles
            if (SdkUtils.isAtLeastAndroid7()) {
                TileService.requestListeningState(context, ComponentName(context, AlarmTileService::class.java))
                TileService.requestListeningState(context, ComponentName(context, TimerTileService::class.java))
                TileService.requestListeningState(context, ComponentName(context, StopwatchTileService::class.java))
            }
        }

        companion object {
            private const val BACKUP_JSON_FILE_NAME = "settings.json"

            private const val KEY_SHOW_BACKUP_RESTORE_DIALOG = "show_backup_restore_dialog"
        }
    }
}
