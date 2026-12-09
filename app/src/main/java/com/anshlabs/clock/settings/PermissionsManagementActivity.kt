// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.Manifest.permission.POST_NOTIFICATIONS
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_NEW_TASK
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT
import android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION
import android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
import android.provider.Settings.EXTRA_APP_PACKAGE

import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.CoverScreenAlarmLauncher
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.base.KeepAliveService
import com.anshlabs.clock.settings.PreferencesKeys.KEY_COVER_SCREEN_PERMISSION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DND_PERMISSION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_FOREGROUND_SERVICE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ESSENTIAL_PERMISSIONS_GRANTED
import com.anshlabs.clock.settings.PreferencesKeys.KEY_FULL_SCREEN_NOTIFICATION_PERMISSION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_IGNORE_BATTERY_OPTIMIZATIONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NOTIFICATION_PERMISSION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SHOW_LOCKSCREEN_PERMISSION
import com.anshlabs.clock.settings.custompreference.PermissionsManagementPreference
import com.anshlabs.clock.uicomponents.CollapsingToolbarBaseActivity
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.PermissionUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils

/**
 * Manage the permissions required to ensure the application runs properly.
 */
class PermissionsManagementActivity : CollapsingToolbarBaseActivity() {

    override fun getActivityTitle(): String {
        // Already defined in the fragment.
        return ""
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.content_frame, PermissionsManagementFragment())
                .disallowAddToBackStack()
                .commit()
        }
    }

    class PermissionsManagementFragment : BaseSettingsScreenFragment(),
        Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener {

        private var mIsFirstResume = true
        private var mShowForegroundServiceDialog = false
        private var mShowNotificationRationaleDialog = false
        private var mPendingRevocationPrefKey: String? = null

        @JvmField
        var mIgnoreBatteryOptimizationsPref: PermissionsManagementPreference? = null

        @JvmField
        var mNotificationPermissionPref: PermissionsManagementPreference? = null

        @JvmField
        var mFullScreenNotificationPref: PermissionsManagementPreference? = null

        @JvmField
        var mShowLockScreenPref: PermissionsManagementPreference? = null

        @JvmField
        var mDNDPermissionPref: PermissionsManagementPreference? = null

        @JvmField
        var mCoverScreenPermissionPref: PermissionsManagementPreference? = null

        @JvmField
        var mEnableForegroundServicePref: SwitchPreferenceCompat? = null

        override fun getFragmentTitle(): String {
            return getString(R.string.permission_management_settings)
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)

            addPreferencesFromResource(R.xml.settings_permissions_management)

            mIgnoreBatteryOptimizationsPref = findPreference(KEY_IGNORE_BATTERY_OPTIMIZATIONS)
            mNotificationPermissionPref = findPreference(KEY_NOTIFICATION_PERMISSION)
            mFullScreenNotificationPref = findPreference(KEY_FULL_SCREEN_NOTIFICATION_PERMISSION)
            mShowLockScreenPref = findPreference(KEY_SHOW_LOCKSCREEN_PERMISSION)
            mDNDPermissionPref = findPreference(KEY_DND_PERMISSION)
            mCoverScreenPermissionPref = findPreference(KEY_COVER_SCREEN_PERMISSION)
            mEnableForegroundServicePref = findPreference(KEY_ENABLE_FOREGROUND_SERVICE)

            if (savedInstanceState != null) {
                mShowForegroundServiceDialog = savedInstanceState.getBoolean(KEY_SHOW_FOREGROUND_SERVICE_DIALOG, false)
                mShowNotificationRationaleDialog = savedInstanceState.getBoolean(KEY_SHOW_NOTIF_RATIONALE, false)
                mPendingRevocationPrefKey = savedInstanceState.getString(KEY_PENDING_REVOCATION_PREF)
            }

            setupPreferences()
        }

        override fun onSaveInstanceState(outState: Bundle) {
            super.onSaveInstanceState(outState)

            outState.putBoolean(KEY_SHOW_FOREGROUND_SERVICE_DIALOG, mShowForegroundServiceDialog)
            outState.putBoolean(KEY_SHOW_NOTIF_RATIONALE, mShowNotificationRationaleDialog)
            outState.putString(KEY_PENDING_REVOCATION_PREF, mPendingRevocationPrefKey)
        }

        override fun onResume() {
            super.onResume()

            if (mShowForegroundServiceDialog && (mActiveDialog == null || !mActiveDialog!!.isShowing())) {
                showForegroundServiceDialog()
            } else if (mShowNotificationRationaleDialog && (mActiveDialog == null || !mActiveDialog!!.isShowing())) {
                showNotificationRationaleDialog()
            } else if (mPendingRevocationPrefKey != null && (mActiveDialog == null || !mActiveDialog!!.isShowing())) {

                when (mPendingRevocationPrefKey) {
                    KEY_NOTIFICATION_PERMISSION ->
                        displayRevocationDialog(KEY_NOTIFICATION_PERMISSION, getNotificationSettingsIntent())

                    KEY_DND_PERMISSION -> displayRevocationDialog(KEY_DND_PERMISSION, getDNDSettingsIntent())

                    KEY_IGNORE_BATTERY_OPTIMIZATIONS ->
                        displayRevocationDialog(KEY_IGNORE_BATTERY_OPTIMIZATIONS, getIgnoreBatteryOptimizationsIntentRevoke())

                    KEY_FULL_SCREEN_NOTIFICATION_PERMISSION ->
                        displayRevocationDialog(KEY_FULL_SCREEN_NOTIFICATION_PERMISSION, getFullScreenNotificationsIntent())

                    KEY_COVER_SCREEN_PERMISSION ->
                        displayRevocationDialog(KEY_COVER_SCREEN_PERMISSION, getOverlaySettingsIntent())
                }
            }

            if (!mIsFirstResume) {
                updateEssentialPermissionsPref()

                for (key in DYNAMIC_PERMISSION_KEYS) {
                    updateSinglePreference(key)
                }
            }

            mIsFirstResume = false
        }

        override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
            if (pref.key == KEY_ENABLE_FOREGROUND_SERVICE) {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                if (newValue as Boolean) {
                    showForegroundServiceDialog()
                    return false
                } else {
                    Utils.stopService(requireContext(), KeepAliveService::class.java)
                }
            }

            return true
        }

        override fun onPreferenceClick(pref: Preference): Boolean {
            val context: Context? = activity
            if (context == null) {
                return false
            }

            when (pref.key) {
                KEY_IGNORE_BATTERY_OPTIMIZATIONS -> launchIgnoreBatteryOptimizationsSettings()
                KEY_NOTIFICATION_PERMISSION -> grantOrRevokeNotificationsPermission()
                KEY_FULL_SCREEN_NOTIFICATION_PERMISSION -> grantOrRevokeFullScreenNotificationsPermission()
                KEY_SHOW_LOCKSCREEN_PERMISSION -> grantShowOnLockScreenPermissionXiaomi()
                KEY_DND_PERMISSION -> grantOrRevokeDNDPermission()
                KEY_COVER_SCREEN_PERMISSION -> grantOrRevokeCoverScreenPermission()
            }

            return true
        }

        override fun shouldShowSearchMenu(): Boolean {
            return false
        }

        private fun setupPreferences() {
            mIgnoreBatteryOptimizationsPref!!.setOnPreferenceClickListener(this)

            mNotificationPermissionPref!!.setOnPreferenceClickListener(this)

            mFullScreenNotificationPref!!.isVisible = SdkUtils.isAtLeastAndroid14()
            mFullScreenNotificationPref!!.setOnPreferenceClickListener(this)

            mShowLockScreenPref!!.isVisible = DeviceUtils.isMiui()
            mShowLockScreenPref!!.setOnPreferenceClickListener(this)

            mDNDPermissionPref!!.setOnPreferenceClickListener(this)

            mCoverScreenPermissionPref!!.isVisible = isCoverScreenPermissionRelevant()
            mCoverScreenPermissionPref!!.setOnPreferenceClickListener(this)

            mEnableForegroundServicePref!!.setOnPreferenceChangeListener(this)

            PermissionUtils.grantPowerOffAlarmPermission(requireActivity())
        }

        private fun showForegroundServiceDialog() {
            mShowForegroundServiceDialog = true

            mActiveDialog = CustomDialog.create(
                requireContext(),
                null,
                AppCompatResources.getDrawable(requireContext(), R.drawable.ic_notifications),
                getString(R.string.foreground_service_title),
                getString(R.string.foreground_service_dialog_message),
                null,
                getString(android.R.string.ok),
                { d, w ->
                    getPrefs().edit().putBoolean(KEY_ENABLE_FOREGROUND_SERVICE, true).apply()
                    mEnableForegroundServicePref!!.isChecked = true
                    try {
                        ContextCompat.startForegroundService(requireContext(), Intent(requireContext(), KeepAliveService::class.java))
                    } catch (_: RuntimeException) {
                    }
                },
                getString(android.R.string.cancel),
                null,
                null,
                null,
                { alertDialog -> alertDialog.setOnDismissListener { d -> mShowForegroundServiceDialog = false } },
                CustomDialog.SoftInputMode.NONE
            )

            mActiveDialog!!.show()
        }

        /**
         * Grant or revoke Ignore Battery Optimizations permission.
         */
        private fun launchIgnoreBatteryOptimizationsSettings() {
            @SuppressLint("BatteryLife")
            val intentGrant = Intent().setAction(ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(
                Uri.fromParts("package", requireContext().packageName, null))

            if (PermissionUtils.isIgnoringBatteryOptimizations(requireContext())) {
                displayRevocationDialog(KEY_IGNORE_BATTERY_OPTIMIZATIONS, getIgnoreBatteryOptimizationsIntentRevoke())
            } else {
                startActivity(intentGrant)
            }
        }

        private fun getIgnoreBatteryOptimizationsIntentRevoke(): Intent {
            return createHighlightedSettingsIntent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        }

        /**
         * Grant or revoke Notifications permission.
         */
        private fun grantOrRevokeNotificationsPermission() {
            if (PermissionUtils.areNotificationsEnabled(requireContext())) {
                displayRevocationDialog(KEY_NOTIFICATION_PERMISSION, getNotificationSettingsIntent())
            } else if (shouldShowRequestPermissionRationale(POST_NOTIFICATIONS)) {
                showNotificationRationaleDialog()
            } else {
                if (SdkUtils.isAtLeastAndroid13()) {
                    requireActivity().requestPermissions(arrayOf(POST_NOTIFICATIONS), 0)
                } else {
                    startActivity(getNotificationSettingsIntent())
                }
            }
        }

        private fun showNotificationRationaleDialog() {
            mShowNotificationRationaleDialog = true

            mActiveDialog = CustomDialog.create(
                requireContext(),
                null,
                AppCompatResources.getDrawable(requireContext(), R.drawable.ic_notifications),
                getString(R.string.notifications_dialog_title),
                getString(R.string.notifications_dialog_text),
                null,
                getString(android.R.string.ok),
                { d, w -> startActivity(getNotificationSettingsIntent()) },
                getString(android.R.string.cancel),
                null,
                null,
                null,
                { alertDialog -> alertDialog.setOnDismissListener { d -> mShowNotificationRationaleDialog = false } },
                CustomDialog.SoftInputMode.NONE
            )

            mActiveDialog!!.show()
        }

        private fun getNotificationSettingsIntent(): Intent {
            return if (SdkUtils.isAtLeastAndroid8())
                Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, requireContext().packageName)
                    .addFlags(FLAG_ACTIVITY_NEW_TASK)
            else
                Intent(ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", requireContext().packageName, null)).addFlags(FLAG_ACTIVITY_NEW_TASK)
        }

        /**
         * Grant or revoke Full Screen Notifications permission.
         */
        private fun grantOrRevokeFullScreenNotificationsPermission() {
            if (!PermissionUtils.areFullScreenNotificationsEnabled(requireContext())) {
                startActivity(getFullScreenNotificationsIntent())
            } else {
                displayRevocationDialog(KEY_FULL_SCREEN_NOTIFICATION_PERMISSION, getFullScreenNotificationsIntent())
            }
        }

        private fun getFullScreenNotificationsIntent(): Intent? {
            if (SdkUtils.isAtLeastAndroid14()) {
                return Intent(ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                    .setData(Uri.fromParts("package", requireContext().packageName, null))
                    .addFlags(FLAG_ACTIVITY_NEW_TASK)
            }

            return null
        }

        /**
         * Grant the "Show On Lock Screen" permission for Xiaomi devices.
         */
        private fun grantShowOnLockScreenPermissionXiaomi() {
            if (!DeviceUtils.isMiui()) {
                return
            }

            val intent = Intent("miui.intent.action.APP_PERM_EDITOR")
            intent.setClassName("com.miui.securitycenter",
                "com.miui.permcenter.permissions.PermissionsEditorActivity")
            intent.putExtra("extra_pkgname", requireContext().packageName)
            try {
                startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                val fallbackIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                fallbackIntent.data = Uri.parse("package:" + requireContext().packageName)
                startActivity(fallbackIntent)
            }
        }

        /**
         * Grant or revoke "Do Not Disturb" permission.
         */
        private fun grantOrRevokeDNDPermission() {
            if (PermissionUtils.isDNDPermissionEnabled(requireContext())) {
                displayRevocationDialog(KEY_DND_PERMISSION, getDNDSettingsIntent())
            } else {
                startActivity(getDNDSettingsIntent())
            }
        }

        private fun getDNDSettingsIntent(): Intent {
            return createHighlightedSettingsIntent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        }

        /**
         * Grant or revoke "Display over other apps" permission, used to show alarms on the cover screen.
         */
        private fun grantOrRevokeCoverScreenPermission() {
            if (PermissionUtils.canDrawOverlays(requireContext())) {
                displayRevocationDialog(KEY_COVER_SCREEN_PERMISSION, getOverlaySettingsIntent())
            } else {
                startActivity(getOverlaySettingsIntent())
            }
        }

        private fun getOverlaySettingsIntent(): Intent {
            return Intent(ACTION_MANAGE_OVERLAY_PERMISSION)
                .setData(Uri.fromParts("package", requireContext().packageName, null))
                .addFlags(FLAG_ACTIVITY_NEW_TASK)
        }

        /**
         * @return {@code true} on Android 12+ if the permission is already granted (so it can be revoked),
         * the device has a hinge sensor, or a second built-in display is listed.
         */
        private fun isCoverScreenPermissionRelevant(): Boolean {
            // The cover screen launch needs Android 12.
            if (!SdkUtils.isAtLeastAndroid12()) {
                return false
            }

            val context: Context = requireContext()
            return PermissionUtils.canDrawOverlays(context)
                || context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
                || CoverScreenAlarmLauncher.hasBuiltInSecondDisplay(context)
        }

        /**
         * Display dialog when user wants to revoke permission.
         */
        private fun displayRevocationDialog(prefKey: String, intent: Intent?) {
            mPendingRevocationPrefKey = prefKey

            mActiveDialog = CustomDialog.create(
                requireContext(),
                null,
                AppCompatResources.getDrawable(requireContext(), R.drawable.ic_key_off),
                getString(R.string.permission_dialog_revoke_title),
                getString(R.string.revoke_permission_dialog_message),
                null,
                getString(android.R.string.ok),
                { d, w ->
                    if (intent != null) {
                        try {
                            startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                        }
                    }
                },
                getString(android.R.string.cancel),
                null,
                null,
                null,
                { alertDialog -> alertDialog.setOnDismissListener { d -> mPendingRevocationPrefKey = null } },
                CustomDialog.SoftInputMode.NONE
            )

            mActiveDialog!!.show()
        }

        /**
         * Updates the shared preference indicating whether essential permissions are granted.
         * Checks the current permission status and saves the result to SharedPreferences.
         */
        private fun updateEssentialPermissionsPref() {
            val granted = !PermissionUtils.areEssentialPermissionsNotGranted(requireContext())
            getPrefs().edit().putBoolean(KEY_ESSENTIAL_PERMISSIONS_GRANTED, granted).apply()
        }

        private fun updateSinglePreference(key: String) {
            val preference = findPreference<Preference>(key)

            if (preference is PermissionsManagementPreference) {
                preference.refreshState()
            }
        }

        private fun createHighlightedSettingsIntent(action: String): Intent {
            val packageName = requireContext().packageName

            val intent = Intent(action).addFlags(FLAG_ACTIVITY_NEW_TASK)

            val args = Bundle()
            args.putString(":settings:fragment_args_key", packageName)
            intent.putExtra(":settings:fragment_args_key", packageName)
            intent.putExtra(":settings:show_fragment_args", args)

            return intent
        }

        companion object {
            private const val KEY_SHOW_FOREGROUND_SERVICE_DIALOG = "show_foreground_service_dialog"
            private const val KEY_SHOW_NOTIF_RATIONALE = "show_notif_rationale"
            private const val KEY_PENDING_REVOCATION_PREF = "pending_revocation_pref"

            private val DYNAMIC_PERMISSION_KEYS = arrayOf(
                KEY_IGNORE_BATTERY_OPTIMIZATIONS,
                KEY_NOTIFICATION_PERMISSION,
                KEY_FULL_SCREEN_NOTIFICATION_PERMISSION,
                KEY_DND_PERMISSION,
                KEY_COVER_SCREEN_PERMISSION
            )
        }
    }
}
