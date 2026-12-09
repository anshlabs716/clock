// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.service.quicksettings.TileService
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.MenuProvider
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.BuildConfig
import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.AlarmStateManager
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.base.KeepAliveService
import com.anshlabs.clock.data.CustomRingtoneDAO
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.ClockContract
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEBUG_LANGUAGE_CODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.PURPLE_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.RED_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ABOUT_FEATURES
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ABOUT_KEEP_ANDROID_OPEN
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ABOUT_READ_LICENCE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ABOUT_TITLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ABOUT_TRANSLATE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ABOUT_VERSION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ABOUT_VIEW_ON_GITHUB
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ABOUT_WHATS_NEW
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DEBUG_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_DEBUG_SETTINGS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_KEEP_ANDROID_OPEN_DIALOG
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_LOCAL_LOGGING
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ESSENTIAL_PERMISSIONS_GRANTED
import com.anshlabs.clock.settings.PreferencesKeys.KEY_IS_FIRST_LAUNCH
import com.anshlabs.clock.settings.PreferencesKeys.KEY_LANGUAGE_CODE
import com.anshlabs.clock.settings.custompreference.CustomAboutTitlePreference
import com.anshlabs.clock.tiles.AlarmTileService
import com.anshlabs.clock.tiles.StopwatchTileService
import com.anshlabs.clock.tiles.TimerTileService
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils.Companion.EXTRA_UPDATE_WIDGETS

import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileWriter
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AboutFragment : BaseSettingsScreenFragment(),
    Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener {

    private var mShowResetSettingsDialog = false
    private var mPendingLinkDialogPrefKey: String? = null
    private var mShowKeepAndroidOpenDialog = false
    private var mShowExportCompleteDialog = false

    /**
     * Callback to get the log export result.
     */
    private val exportLogs: ActivityResultLauncher<Intent> = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            return@registerForActivityResult
        }

        val uri: Uri? = if (result.data != null) result.data!!.data else null
        if (uri == null) {
            return@registerForActivityResult
        }

        val appContext: Context = requireContext().applicationContext
        val style = getAccentStyle()
        val font = getGeneralTypeface()

        AppExecutors.getBackgroundPool().execute {
            exportLogsAsZip(appContext, uri)

            val hasLogs = !LogUtils.getSavedLocalLogs(appContext).isEmpty()

            AppExecutors.getMainThread().post {
                if (hasLogs) {
                    if (isAdded) {
                        showExportCompleteDialog()
                    }
                } else {
                    CustomToast.show(appContext, style, font, R.string.toast_message_for_backup)
                }
            }
        }
    }

    @JvmField
    var mTitlePref: CustomAboutTitlePreference? = null

    @JvmField
    var mVersionPref: Preference? = null

    @JvmField
    var mWhatsNewPref: Preference? = null

    @JvmField
    var mAboutFeaturesPref: Preference? = null

    @JvmField
    var mViewOnGitHubPref: Preference? = null

    @JvmField
    var mTranslatePref: Preference? = null

    @JvmField
    var mReadLicencePref: Preference? = null

    @JvmField
    var mKeepAndroidOpenPref: Preference? = null

    @JvmField
    var mDebugCategory: PreferenceCategory? = null

    @JvmField
    var mEnableLocalLoggingPref: SwitchPreferenceCompat? = null

    private var mRestartDialog: AlertDialog? = null

    /**
     * Used only for release versions.
     */
    @JvmField
    var tapCountOnVersion = 0

    override fun getFragmentTitle(): String {
        return getString(R.string.about_title)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addPreferencesFromResource(R.xml.settings_about)

        mTitlePref = findPreference(KEY_ABOUT_TITLE)
        mVersionPref = findPreference(KEY_ABOUT_VERSION)
        mWhatsNewPref = findPreference(KEY_ABOUT_WHATS_NEW)
        mAboutFeaturesPref = findPreference(KEY_ABOUT_FEATURES)
        mViewOnGitHubPref = findPreference(KEY_ABOUT_VIEW_ON_GITHUB)
        mTranslatePref = findPreference(KEY_ABOUT_TRANSLATE)
        mReadLicencePref = findPreference(KEY_ABOUT_READ_LICENCE)
        mKeepAndroidOpenPref = findPreference(KEY_ABOUT_KEEP_ANDROID_OPEN)
        mDebugCategory = findPreference(KEY_DEBUG_CATEGORY)
        mEnableLocalLoggingPref = findPreference(KEY_ENABLE_LOCAL_LOGGING)

        if (savedInstanceState != null) {
            mShowResetSettingsDialog = savedInstanceState.getBoolean(KEY_SHOW_RESET_SETTINGS_DIALOG, false)
            mPendingLinkDialogPrefKey = savedInstanceState.getString(KEY_PENDING_LINK_DIALOG)
            mShowKeepAndroidOpenDialog = savedInstanceState.getBoolean(KEY_SHOW_KEEP_ANDROID_OPEN_DIALOG, false)
            mShowExportCompleteDialog = savedInstanceState.getBoolean(KEY_SHOW_EXPORT_COMPLETE_DIALOG, false)
        }

        setupPreferences()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putBoolean(KEY_SHOW_RESET_SETTINGS_DIALOG, mShowResetSettingsDialog)
        outState.putString(KEY_PENDING_LINK_DIALOG, mPendingLinkDialogPrefKey)
        outState.putBoolean(KEY_SHOW_KEEP_ANDROID_OPEN_DIALOG, mShowKeepAndroidOpenDialog)
        outState.putBoolean(KEY_SHOW_EXPORT_COMPLETE_DIALOG, mShowExportCompleteDialog)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().addMenuProvider(object : MenuProvider {
            @SuppressLint("AlwaysShowAction")
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menu.clear()

                if (BuildConfig.DEBUG || SettingsDAO.isDebugSettingsDisplayed(getPrefs())) {
                    menu.add(0, R.id.menu_bug_report, 0, R.string.log_backup_icon_title)
                        .setIcon(R.drawable.ic_bug_report)
                        .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
                }

                menu.add(0, R.id.menu_reset_settings, 0, R.string.reset_settings_title)
                    .setIcon(R.drawable.ic_reset_settings)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
            }

            override fun onMenuItemSelected(item: MenuItem): Boolean {
                if (item.itemId == R.id.menu_bug_report) {
                    val fileFormat = SimpleDateFormat("yyyy_MM_dd_HH-mm-ss", Locale.US)
                    val currentDateAndTime = fileFormat.format(Date())

                    val appTitleRes = Utils.getStringResByBuildType(
                        R.string.app_label, R.string.app_label_debug, R.string.app_label_nightly)
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .putExtra(Intent.EXTRA_TITLE, getString(appTitleRes)
                            .replace(" ", "_") + "_log_" + currentDateAndTime)
                        .setType("application/zip")

                    exportLogs.launch(intent)
                    return true
                } else if (item.itemId == R.id.menu_reset_settings) {
                    showResetSettingsDialog()
                    return true
                }

                return false
            }
        }, getViewLifecycleOwner())
    }

    override fun onResume() {
        super.onResume()

        if (BackupAndRestoreManager.appNeedsRestart) {
            if (mRestartDialog == null || !mRestartDialog!!.isShowing) {
                mRestartDialog = restartAppDialog(requireContext().applicationContext, false)
                mRestartDialog!!.show()
            }
        } else if (mShowResetSettingsDialog && (mActiveDialog == null || !mActiveDialog!!.isShowing())) {
            showResetSettingsDialog()
        } else if (mPendingLinkDialogPrefKey != null && (mActiveDialog == null || !mActiveDialog!!.isShowing())) {
            triggerLinkDialog(mPendingLinkDialogPrefKey!!)
        } else if (mShowKeepAndroidOpenDialog && (mActiveDialog == null || !mActiveDialog!!.isShowing())) {
            showKeepAndroidOpenDialog()
        } else if (mShowExportCompleteDialog && (mActiveDialog == null || !mActiveDialog!!.isShowing())) {
            showExportCompleteDialog()
        }
    }

    override fun onDestroyView() {
        if (mRestartDialog != null && mRestartDialog!!.isShowing) {
            mRestartDialog!!.dismiss()
            mRestartDialog = null
        }

        super.onDestroyView()
    }

    override fun onPreferenceClick(preference: Preference): Boolean {
        when (preference.key) {
            // Used only for release versions.
            KEY_ABOUT_VERSION -> {
                tapCountOnVersion++

                if (tapCountOnVersion == 5) {
                    getPrefs().edit().putBoolean(KEY_DISPLAY_DEBUG_SETTINGS, true).apply()
                    getPrefs().edit().putBoolean(KEY_ENABLE_LOCAL_LOGGING, true).apply()

                    CustomToast.show(requireContext().applicationContext, getAccentStyle(), getGeneralTypeface(),
                        R.string.toast_message_debug_displayed)
                    requireActivity().recreate()
                }
            }

            KEY_ABOUT_WHATS_NEW, KEY_ABOUT_FEATURES, KEY_ABOUT_VIEW_ON_GITHUB, KEY_ABOUT_TRANSLATE, KEY_ABOUT_READ_LICENCE ->
                triggerLinkDialog(preference.key)

            KEY_ABOUT_KEEP_ANDROID_OPEN -> showKeepAndroidOpenDialog()
        }

        return true
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
        if (KEY_ENABLE_LOCAL_LOGGING == preference.key) {
            Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            if (newValue == false) {
                tapCountOnVersion = 0

                LogUtils.clearSavedLocalLogs(requireContext())

                getPrefs().edit().putBoolean(KEY_DISPLAY_DEBUG_SETTINGS, false).apply()

                CustomToast.show(requireContext().applicationContext, getAccentStyle(), getGeneralTypeface(),
                    R.string.toast_message_debug_hidden)
            }

            requireActivity().recreate()
        }

        return true
    }

    private fun showResetSettingsDialog() {
        mShowResetSettingsDialog = true

        mActiveDialog = CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_reset_settings),
            getString(R.string.reset_settings_title),
            getString(R.string.reset_settings_message),
            null,
            getString(android.R.string.ok),
            { d, w -> resetPreferences() },
            getString(android.R.string.cancel),
            null,
            null,
            null,
            { alertDialog -> alertDialog.setOnDismissListener { d -> mShowResetSettingsDialog = false } },
            CustomDialog.SoftInputMode.NONE
        )

        mActiveDialog!!.show()
    }

    private fun triggerLinkDialog(prefKey: String) {
        mPendingLinkDialogPrefKey = prefKey

        var iconId: Int
        var titleId: Int
        var messageId: Int
        var link: String

        when (prefKey) {
            KEY_ABOUT_WHATS_NEW -> {
                var version = BuildConfig.VERSION_NAME
                if (BuildConfig.IS_DEBUG_BUILD) {
                    version = version.replace("-debug", "")
                } else if (BuildConfig.IS_NIGHTLY_BUILD) {
                    version = version.replace(BuildConfig.VERSION_NAME, "nightly" + "-" + BuildConfig.COMMIT_NUMBER)
                }
                link = "https://github.com/BlackyHawky/Clock/releases/tag/" + version
                iconId = R.drawable.ic_about_update
                titleId = R.string.whats_new_title
                messageId = R.string.whats_new_dialog_message
            }
            KEY_ABOUT_FEATURES -> {
                link = "https://github.com/BlackyHawky/Clock?tab=readme-ov-file#-features"
                iconId = R.drawable.ic_about_features
                titleId = R.string.features_title
                messageId = R.string.features_dialog_message
            }
            KEY_ABOUT_VIEW_ON_GITHUB -> {
                link = "https://github.com/BlackyHawky/Clock"
                iconId = R.drawable.ic_about_github
                titleId = R.string.about_github_link
                messageId = R.string.github_dialog_message
            }
            KEY_ABOUT_TRANSLATE -> {
                link = "https://translate.codeberg.org/projects/clock"
                iconId = R.drawable.ic_about_translate
                titleId = R.string.about_translate_link
                messageId = R.string.translate_dialog_message
            }
            KEY_ABOUT_READ_LICENCE -> {
                link = "https://github.com/BlackyHawky/Clock/blob/main/LICENSE"
                iconId = R.drawable.ic_about_license
                titleId = R.string.license
                messageId = R.string.license_dialog_message
            }
            else -> {
                mPendingLinkDialogPrefKey = null
                return
            }
        }

        displayLinkDialog(iconId, titleId, messageId, link)
    }

    private fun displayLinkDialog(iconId: Int, titleId: Int, messageId: Int, link: String) {
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(link))

        mActiveDialog = CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), iconId),
            getString(titleId),
            getString(messageId, link),
            null,
            getString(android.R.string.ok),
            { d, w -> startActivity(browserIntent) },
            getString(android.R.string.cancel),
            null,
            null,
            null,
            { alertDialog -> alertDialog.setOnDismissListener { d -> mPendingLinkDialogPrefKey = null } },
            CustomDialog.SoftInputMode.NONE
        )

        mActiveDialog!!.show()
    }

    private fun showKeepAndroidOpenDialog() {
        mShowKeepAndroidOpenDialog = true

        mActiveDialog = Utils.displayKeepAndroidOpenDialog(requireContext(), true, null)

        mActiveDialog!!.setOnDismissListener { d -> mShowKeepAndroidOpenDialog = false }

        mActiveDialog!!.show()
    }

    private fun setupPreferences() {
        mTitlePref!!.setTitle(Utils.getStringResByBuildType(
            R.string.app_label, R.string.app_label_debug, R.string.app_label_nightly)
        )

        if (BuildConfig.IS_DEBUG_BUILD) {
            mVersionPref!!.isSelectable = false
            mVersionPref!!.setOnPreferenceClickListener(null)
        } else {
            mVersionPref!!.isSelectable = true
            mVersionPref!!.setOnPreferenceClickListener(this)
        }
        mVersionPref!!.summary = BuildConfig.VERSION_NAME
        mWhatsNewPref!!.setOnPreferenceClickListener(this)
        mAboutFeaturesPref!!.setOnPreferenceClickListener(this)
        mViewOnGitHubPref!!.setOnPreferenceClickListener(this)
        mTranslatePref!!.setOnPreferenceClickListener(this)
        mReadLicencePref!!.setOnPreferenceClickListener(this)
        mKeepAndroidOpenPref!!.setOnPreferenceClickListener(this)

        mDebugCategory!!.isVisible = SettingsDAO.isDebugSettingsDisplayed(getPrefs())
        mEnableLocalLoggingPref!!.isVisible = SettingsDAO.isDebugSettingsDisplayed(getPrefs())
        mEnableLocalLoggingPref!!.setOnPreferenceChangeListener(this)
    }

    /**
     * Resets the application to a clean state by removing user preferences,
     * deleting custom ringtone data, clearing cached files, and resetting
     * various runtime models.
     *
     * <p>This method performs the following steps:
     * <ul>
     *   <li>Removes all SharedPreferences except essential keys.</li>
     *   <li>Releases SAF persistable permissions for custom ringtones.</li>
     *   <li>Deletes all custom ringtone audio files stored internally.</li>
     *   <li>Removes all ringtone-related preference entries.</li>
     *   <li>Deletes imported fonts and background images.</li>
     *   <li>Clears the in-memory list of custom ringtones.</li>
     *   <li>Resets logs, widgets, timers, alarms, and UI state.</li>
     * </ul>
     * </p>
     */
    @SuppressLint("ApplySharedPref")
    private fun resetPreferences() {
        val appContext: Context = requireContext().applicationContext
        val cr: ContentResolver = appContext.contentResolver
        val prefs: SharedPreferences = getPrefs()

        BackupAndRestoreManager.isRestoringBackupOrIsResettingApp = true

        AppExecutors.getDiskIO().execute {
            val editor = prefs.edit()
            val settings = prefs.getAll()

            releaseAllCustomRingtonePermissions(cr)
            deleteAllCustomRingtoneFiles()

            FileUtils.wipeAllCustomFiles(appContext)

            LogUtils.clearSavedLocalLogs(appContext)

            val alarms: List<Alarm> = Alarm.getAlarms(cr, null)
            for (alarm in alarms) {
                AlarmStateManager.deleteAllInstances(appContext, prefs, alarm.id)
                Alarm.deleteAlarm(cr, alarm.id)
            }

            // Deletion of all custom alarm categories
            cr.delete(ClockContract.CategoryColumns.CONTENT_URI, null, null)

            for (entry in settings.entries) {
                val key = entry.key
                if (key != KEY_IS_FIRST_LAUNCH
                    && key != KEY_ESSENTIAL_PERMISSIONS_GRANTED
                    && key != KEY_DISPLAY_KEEP_ANDROID_OPEN_DIALOG) {
                    editor.remove(key)
                }
            }

            applyDebugAndNightlyDefaults(editor)

            editor.commit()

            AppExecutors.getMainThread().post {
                Utils.stopService(appContext, KeepAliveService::class.java)

                if (SdkUtils.isAtLeastAndroid7()) {
                    TileService.requestListeningState(appContext, ComponentName(appContext, AlarmTileService::class.java))
                    TileService.requestListeningState(appContext, ComponentName(appContext, TimerTileService::class.java))
                    TileService.requestListeningState(appContext, ComponentName(appContext, StopwatchTileService::class.java))
                }

                BackupAndRestoreManager.appNeedsRestart = true

                if (isAdded && getActivity() != null && getActivity()!!.isFinishing == false) {
                    mRestartDialog = restartAppDialog(appContext, true)
                    mRestartDialog!!.show()
                } else {
                    // If the user has left the screen, clear the notifications and force a restart without the dialog.
                    NotificationUtils.clearAllNotifications(appContext)

                    Utils.applyAppLanguage(SettingsDAO.getLanguageCode(prefs), true)

                    val restartIntent = Intent(appContext, DeskClock::class.java)
                    restartIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    restartIntent.putExtra(EXTRA_UPDATE_WIDGETS, true)
                    appContext.startActivity(restartIntent)
                    Runtime.getRuntime().exit(0)
                }
            }
        }
    }

    /**
     * Applies the default accent color and locale for debug and nightly builds.
     */
    private fun applyDebugAndNightlyDefaults(editor: SharedPreferences.Editor) {
        if (BuildConfig.IS_DEBUG_BUILD) {
            editor.putString(KEY_ACCENT_COLOR, RED_ACCENT_COLOR)
        } else if (BuildConfig.IS_NIGHTLY_BUILD) {
            editor.putString(KEY_ACCENT_COLOR, PURPLE_ACCENT_COLOR)
        }

        if (BuildConfig.IS_DEBUG_BUILD || BuildConfig.IS_NIGHTLY_BUILD) {
            editor.putString(KEY_LANGUAGE_CODE, DEBUG_LANGUAGE_CODE)
        }
    }

    /**
     * Deletes all custom ringtone audio files stored in the app's internal storage.
     *
     * <p>The method reads the list of ringtone IDs from SharedPreferences,
     * retrieves the associated file paths, and removes each file if present.</p>
     */
    private fun deleteAllCustomRingtoneFiles() {
        val ids = getPrefs().getStringSet(CustomRingtoneDAO.RINGTONE_IDS, Collections.emptySet())

        for (id in ids!!) {
            val uriString = getPrefs().getString(CustomRingtoneDAO.RINGTONE_URI + id, null)
            if (uriString != null) {
                val uri = Uri.parse(uriString)
                FileUtils.clearFile(uri.path)
            }
        }
    }

    /**
     * Releases all persistable SAF read permissions previously granted
     * for custom ringtone URIs.
     *
     * <p>This ensures that the app no longer holds long-term access to
     * external audio files selected through the Storage Access Framework.</p>
     */
    private fun releaseAllCustomRingtonePermissions(contentResolver: ContentResolver) {
        val ids = getPrefs().getStringSet(CustomRingtoneDAO.RINGTONE_IDS, Collections.emptySet())

        for (id in ids!!) {
            val uriString = getPrefs().getString(CustomRingtoneDAO.RINGTONE_URI + id, null)
            if (uriString != null) {
                try {
                    contentResolver.releasePersistableUriPermission(Uri.parse(uriString), Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (ignore: SecurityException) {
                    LogUtils.w("Unable to release permission for " + uriString)
                }
            }
        }
    }

    /**
     * Export the application logs to a ZIP archive containing two files:
     * - logcat_logs.txt: system logs retrieved via logcat
     * - local_logs.txt: custom logs saved via LogUtils
     */
    private fun exportLogsAsZip(context: Context, zipUri: Uri) {
        try {
            // Temp files
            val logcatFile = File(context.cacheDir, "logcat_logs.txt")
            val localLogFile = File(context.cacheDir, "local_logs.txt")

            // 1. Save Logcat logs
            val process = Runtime.getRuntime().exec("logcat -d -v threadtime")
            val reader = BufferedReader(InputStreamReader(process.getInputStream()))
            val logcatWriter = FileWriter(logcatFile)
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                logcatWriter.write(line + "\n")
            }
            reader.close()
            logcatWriter.close()

            // 2. Save LogUtils logs
            val logsWithHeader = LogUtils.generateLocalLogFileHeader() + LogUtils.getSavedLocalLogs(context)
            val localLogWriter = FileWriter(localLogFile)
            localLogWriter.write(logsWithHeader)
            localLogWriter.close()

            // 3. Write both files into the zip
            val outputStream: OutputStream? = context.contentResolver.openOutputStream(zipUri)
            if (outputStream == null) {
                return
            }

            val zipOut = ZipOutputStream(BufferedOutputStream(outputStream))

            addFileToZip(logcatFile, "logcat_logs.txt", zipOut)
            addFileToZip(localLogFile, "local_logs.txt", zipOut)

            zipOut.close()

            if (!logcatFile.delete()) {
                LogUtils.w("Failed to delete temporary logcat file: " + logcatFile.getAbsolutePath())
            }
            if (!localLogFile.delete()) {
                LogUtils.w("Failed to delete temporary local log file: " + localLogFile.getAbsolutePath())
            }
        } catch (e: IOException) {
            LogUtils.e("Error exporting logs", e)
        }
    }

    /**
     * Helper method to add a given file into a ZIP archive under a specific entry name.
     */
    private fun addFileToZip(file: File, entryName: String, zipOut: ZipOutputStream) {
        val buffer = ByteArray(1024)
        val fileInputStream = FileInputStream(file)
        val zipEntry = ZipEntry(entryName)
        zipOut.putNextEntry(zipEntry)
        var length: Int
        while (fileInputStream.read(buffer).also { length = it } > 0) {
            zipOut.write(buffer, 0, length)
        }
        zipOut.closeEntry()
        fileInputStream.close()
    }

    /**
     * Inform that the log export was successful and allow it to delete local log after export.
     */
    private fun showExportCompleteDialog() {
        mShowExportCompleteDialog = true

        val appContext: Context = requireContext().applicationContext

        mActiveDialog = CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_bug_report),
            getString(R.string.log_dialog_title),
            getString(R.string.log_dialog_message),
            null,
            getString(android.R.string.ok),
            { d, w ->
                val style = getAccentStyle()
                val font = getGeneralTypeface()

                AppExecutors.getBackgroundPool().execute {
                    LogUtils.clearSavedLocalLogs(appContext)

                    AppExecutors.getMainThread().post {
                        CustomToast.show(appContext, style, font, R.string.toast_message_log_deleted)
                    }
                }
            },
            getString(android.R.string.cancel),
            null,
            null,
            null,
            { alertDialog -> alertDialog.setOnDismissListener { d -> mShowExportCompleteDialog = false } },
            CustomDialog.SoftInputMode.NONE
        )

        mActiveDialog!!.show()
    }

    companion object {
        private const val KEY_SHOW_RESET_SETTINGS_DIALOG = "show_reset_settings_dialog"
        private const val KEY_PENDING_LINK_DIALOG = "pending_link_dialog"
        private const val KEY_SHOW_KEEP_ANDROID_OPEN_DIALOG = "show_keep_android_open_dialog"
        private const val KEY_SHOW_EXPORT_COMPLETE_DIALOG = "show_export_complete_dialog"
    }
}
