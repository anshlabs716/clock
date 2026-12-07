// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Parcel
import android.os.Parcelable
import android.util.AttributeSet
import android.view.View.GONE
import android.view.View.VISIBLE

import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.SettingsPreferencePermissionBinding
import com.anshlabs.clock.settings.PreferencesKeys.KEY_COVER_SCREEN_PERMISSION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DND_PERMISSION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_FULL_SCREEN_NOTIFICATION_PERMISSION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_IGNORE_BATTERY_OPTIMIZATIONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NOTIFICATION_PERMISSION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SHOW_LOCKSCREEN_PERMISSION
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.PermissionUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.google.android.material.color.MaterialColors

class PermissionsManagementPreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    private var mBinding: SettingsPreferencePermissionBinding? = null

    private val mRegularTypeface: Typeface?

    private var mActiveDialog: AlertDialog? = null

    init {
        mRegularTypeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(DeskClockApplication.getDefaultSharedPreferences(context)))
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        if (holder.itemView.isInEditMode) {
            // Skip logic during Android Studio preview
            return
        }

        super.onBindViewHolder(holder)

        mBinding = SettingsPreferencePermissionBinding.bind(holder.itemView)
        val mBinding = mBinding!!

        mBinding.requirementTitle.typeface = mRegularTypeface
        mBinding.requirementAdvice.typeface = mRegularTypeface
        mBinding.statusTitle.typeface = mRegularTypeface
        mBinding.statusState.typeface = mRegularTypeface

        setAdviceText()

        if (isShowLockScreenPermissionPreference()) {
            mBinding.statusTitle.text = context.getString(R.string.permission_info_title)
            mBinding.statusState.visibility = GONE
        } else {
            mBinding.statusTitle.text = context.getString(R.string.permission_status_title)

            if (isIgnoreBatteryOptimizationsPreference()) {
                setStatusText(PermissionUtils.isIgnoringBatteryOptimizations(context))
            } else if (isDNDPermissionPreference()) {
                setStatusText(PermissionUtils.isDNDPermissionEnabled(context))
            } else if (isNotificationPermissionPreference()) {
                setStatusText(PermissionUtils.areNotificationsEnabled(context))
            } else if (isFullScreenNotificationPermissionPreference()) {
                setStatusText(PermissionUtils.areFullScreenNotificationsEnabled(context))
            } else if (isCoverScreenPermissionPreference()) {
                setStatusText(PermissionUtils.canDrawOverlays(context))
            }

            mBinding.statusState.visibility = VISIBLE
        }

        mBinding.detailsButton.setOnClickListener { displayPermissionDetailsDialog() }
    }

    override fun onSaveInstanceState(): Parcelable? {
        val superState = super.onSaveInstanceState()

        if (mActiveDialog == null || !mActiveDialog!!.isShowing) {
            return superState
        }

        val myState = SavedState(superState)
        myState.isDialogShowing = true
        return myState
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state == null || state.javaClass != SavedState::class.java) {
            super.onRestoreInstanceState(state)
            return
        }

        val myState = state as SavedState
        super.onRestoreInstanceState(myState.superState)

        if (myState.isDialogShowing) {
            displayPermissionDetailsDialog()
        }
    }

    override fun onDetached() {
        if (mActiveDialog != null && mActiveDialog!!.isShowing) {
            mActiveDialog!!.dismiss()
            mActiveDialog = null
        }
        super.onDetached()
    }

    /**
     * Sets the permission status text.
     */
    private fun setStatusText(isGranted: Boolean) {
        if (isGranted) {
            mBinding!!.statusState.text = context.getString(R.string.permission_granted)
            mBinding!!.statusState.setTextColor(ContextCompat.getColor(context, R.color.colorGranted))
        } else {
            mBinding!!.statusState.text = context.getString(R.string.permission_denied)
            mBinding!!.statusState.setTextColor(ContextCompat.getColor(context, R.color.colorAlert))
        }
    }

    private fun setAdviceText() {
        if (isDNDPermissionPreference() || isCoverScreenPermissionPreference()) {
            mBinding!!.requirementAdvice.text = context.getString(R.string.permission_optional)
            mBinding!!.requirementAdvice.setTextColor(MaterialColors.getColor(context, android.R.attr.textColorPrimary, Color.BLACK))
        } else {
            mBinding!!.requirementAdvice.text = context.getString(R.string.permission_highly_recommended)
            mBinding!!.requirementAdvice.setTextColor(ContextCompat.getColor(context, R.color.colorAlert))
        }
    }

    /**
     * @return {@code true} if the current preference is related to the battery optimizations;
     * {@code false} otherwise.
     */
    private fun isIgnoreBatteryOptimizationsPreference(): Boolean {
        return key == KEY_IGNORE_BATTERY_OPTIMIZATIONS
    }

    /**
     * @return {@code true} if the current preference is related to the notification permission;
     * {@code false} otherwise.
     */
    private fun isNotificationPermissionPreference(): Boolean {
        return key == KEY_NOTIFICATION_PERMISSION
    }

    /**
     * @return {@code true} if the current preference is related to the "Do Not Disturb" permission;
     * {@code false} otherwise.
     */
    private fun isDNDPermissionPreference(): Boolean {
        return key == KEY_DND_PERMISSION
    }

    /**
     * @return {@code true} if the current preference is related to the full screen notification
     * permission; {@code false} otherwise.
     */
    private fun isFullScreenNotificationPermissionPreference(): Boolean {
        return key == KEY_FULL_SCREEN_NOTIFICATION_PERMISSION
    }

    /**
     * @return {@code true} if the current preference is related to the "Display over other apps"
     * permission used for the cover screen; {@code false} otherwise.
     */
    private fun isCoverScreenPermissionPreference(): Boolean {
        return key == KEY_COVER_SCREEN_PERMISSION
    }

    /**
     * @return {@code true} if the current preference is related to the "Show lockscreen" permission
     * for MIUI devices; {@code false} otherwise.
     */
    private fun isShowLockScreenPermissionPreference(): Boolean {
        return key == KEY_SHOW_LOCKSCREEN_PERMISSION
    }

    /**
     * Display dialog when user wants to read the permission details.
     */
    private fun displayPermissionDetailsDialog() {
        val iconId: Int
        val titleId: Int
        val messageId: Int

        if (isIgnoreBatteryOptimizationsPreference()) {
            iconId = R.drawable.ic_battery_settings
            titleId = R.string.ignore_battery_optimizations_dialog_title
            messageId = R.string.ignore_battery_optimizations_dialog_text
        } else if (isNotificationPermissionPreference()) {
            iconId = R.drawable.ic_notifications
            titleId = R.string.notifications_dialog_title
            messageId = R.string.notifications_dialog_text
        } else if (isDNDPermissionPreference()) {
            iconId = R.drawable.ic_bedtime
            titleId = R.string.dnd_dialog_title
            messageId = R.string.dnd_dialog_text
        } else if (isFullScreenNotificationPermissionPreference()) {
            iconId = R.drawable.ic_fullscreen
            titleId = R.string.FSN_dialog_title
            messageId = R.string.FSN_dialog_text
        } else if (isCoverScreenPermissionPreference()) {
            iconId = R.drawable.ic_devices_fold
            titleId = R.string.cover_screen_dialog_title
            messageId = R.string.cover_screen_dialog_text
        } else {
            iconId = R.drawable.ic_screen_lock
            titleId = R.string.show_lockscreen_dialog_title
            messageId = R.string.show_lockscreen_dialog_text
        }

        mActiveDialog = CustomDialog.create(
            context,
            null,
            AppCompatResources.getDrawable(context, iconId),
            context.getString(titleId),
            context.getString(messageId),
            null,
            context.getString(R.string.dialog_close),
            null,
            null,
            null,
            null,
            null,
            null,
            CustomDialog.SoftInputMode.NONE
        )

        mActiveDialog!!.show()
    }

    fun refreshState() {
        notifyChanged()
    }

    private class SavedState : BaseSavedState {
        @JvmField
        var isDialogShowing: Boolean = false

        constructor(superState: Parcelable?) : super(superState)

        constructor(source: Parcel) : super(source) {
            isDialogShowing = source.readInt() == 1
        }

        override fun writeToParcel(dest: Parcel, flags: Int) {
            super.writeToParcel(dest, flags)

            dest.writeInt(if (isDialogShowing) 1 else 0)
        }

        companion object {
            @JvmField
            val CREATOR: Parcelable.Creator<SavedState> = object : Parcelable.Creator<SavedState> {
                override fun newArray(size: Int): Array<SavedState?> {
                    return arrayOfNulls(size)
                }

                override fun createFromParcel(source: Parcel): SavedState {
                    return SavedState(source)
                }
            }
        }
    }
}
