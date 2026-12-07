/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.ringtone

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
import android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
import android.database.Cursor
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.RingtoneManager.TYPE_ALARM
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.provider.OpenableColumns.DISPLAY_NAME
import android.view.Menu
import android.view.View
import android.view.MenuItem
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.IntentCompat
import androidx.core.graphics.Insets
import androidx.core.os.BundleCompat
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.WindowInsetsCompat
import androidx.documentfile.provider.DocumentFile
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.loader.app.LoaderManager
import androidx.loader.content.Loader
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.AlarmUpdateHandler
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.CustomRingtone
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.DialogProgressBinding
import com.anshlabs.clock.databinding.RingtoneAddButtonBinding
import com.anshlabs.clock.databinding.RingtonePickerBinding
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.uicomponents.CollapsingToolbarBaseActivity
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.ArrayList
import java.util.HashSet

/**
 * This activity presents a set of ringtones from which the user may select one. The set includes:
 *
 *  * system ringtones from the Android framework
 *  * a ringtone representing pure silence
 *  * a ringtone representing a default ringtone
 *  * user-selected audio files available as ringtones
 *
 */
class RingtonePickerActivity : CollapsingToolbarBaseActivity(),
    LoaderManager.LoaderCallbacks<List<RingtoneAdapter.RingtoneItem>> {

    /**
     * Stores the set of ItemHolders that wrap the selectable ringtones.
     */
    private var mRingtoneAdapter: RingtoneAdapter? = null

    /**
     * The title of the default ringtone.
     */
    private var mDefaultRingtoneTitle: String? = null

    /**
     * The uri of the default ringtone.
     */
    private var mDefaultRingtoneUri: Uri? = null

    /**
     * The uri of the ringtone to select after data is loaded.
     */
    private var mSelectedRingtoneUri: Uri? = null

    /**
     * `true` indicates the [mSelectedRingtoneUri] must be played after data load.
     */
    private var mIsPlaying = false

    /**
     * Identifies the title of the ringtone picker activity that appears in the action bar.
     */
    private var mTitleResourceId = 0

    private var mIsAutoPlayEnabled = false
    private var mIsVibrationsEnabled = false
    private var mIsAdvancedAudioPlaybackEnabled = false
    private var mReturnResultOnly = false

    private var mRingtonePickerBinding: RingtonePickerBinding? = null
    private var mAddButtonBinding: RingtoneAddButtonBinding? = null
    private var mDialogProgressBinding: DialogProgressBinding? = null

    private var mDataModel: DataModel? = null
    private var mFragmentManager: FragmentManager? = null
    private var mProgressDialog: AlertDialog? = null

    /**
     * Callback for getting the result from Activity
     */
    private val getActivityOnClick: ActivityResultLauncher<Intent> = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != RESULT_OK) {
            return@registerForActivityResult
        }

        val intent = result.data
        val uri = if (intent == null) null else intent.data
        if (uri == null) {
            return@registerForActivityResult
        }

        // Bail if the permission to read (playback) the audio at the uri was not granted.
        val flags = intent!!.flags and FLAG_GRANT_READ_URI_PERMISSION
        if (flags != FLAG_GRANT_READ_URI_PERMISSION) {
            return@registerForActivityResult
        }

        // Start a task to fetch the display name of the audio content and add the custom ringtone.
        addCustomRingtoneAsync(uri)
    }

    /**
     * Callback for getting the result from Activity
     */
    private val getActivityOnLongClick: ActivityResultLauncher<Intent> = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != RESULT_OK) {
            return@registerForActivityResult
        }

        val intent = result.data
        val treeUri = if (intent == null) null else intent.data
        if (treeUri == null) {
            return@registerForActivityResult
        }

        // Take persistent permission
        contentResolver.takePersistableUriPermission(
            treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
        )

        // Start a task to fetch the display name of the audio content and add the custom ringtone.
        addCustomRingtonesFromFolderAsync(treeUri)
    }

    override fun getActivityTitle(): String {
        return getString(R.string.alarm_sound)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mDataModel = DataModel.getDataModel()
        mRingtonePickerBinding = RingtonePickerBinding.inflate(layoutInflater, mBaseBinding!!.contentFrame)
        mIsVibrationsEnabled = SettingsDAO.isVibrationsEnabled(getPrefs())
        mIsAdvancedAudioPlaybackEnabled = SettingsDAO.isAdvancedAudioPlaybackEnabled(getPrefs())
        mIsAutoPlayEnabled = SettingsDAO.isAutoPlayEnabled(getPrefs())
        mFragmentManager = supportFragmentManager

        volumeControlStream = AudioManager.STREAM_ALARM

        val context: Context = applicationContext
        val intent = getIntent()

        if (savedInstanceState != null) {
            mIsPlaying = savedInstanceState.getBoolean(STATE_KEY_PLAYING)
            mSelectedRingtoneUri = BundleCompat.getParcelable(savedInstanceState, EXTRA_RINGTONE_URI, Uri::class.java)
        }

        if (mSelectedRingtoneUri == null) {
            mSelectedRingtoneUri = IntentCompat.getParcelableExtra(intent, EXTRA_RINGTONE_URI, Uri::class.java)
        }

        mReturnResultOnly = intent.getBooleanExtra(EXTRA_RETURN_RESULT_ONLY, false)

        mDefaultRingtoneUri = IntentCompat.getParcelableExtra(intent, EXTRA_DEFAULT_RINGTONE_URI, Uri::class.java)
        val defaultRingtoneTitleId = intent.getIntExtra(EXTRA_DEFAULT_RINGTONE_NAME, 0)
        mDefaultRingtoneTitle = getString(defaultRingtoneTitleId)

        mTitleResourceId = intent.getIntExtra(EXTRA_TITLE, 0)
        setTitle(getString(mTitleResourceId))

        mRingtonePickerBinding!!.ringtoneContent.layoutManager = LinearLayoutManager(context)

        mAddButtonBinding = RingtoneAddButtonBinding.inflate(layoutInflater, mBaseBinding!!.coordinatorLayout, true)

        mAddButtonBinding!!.addRingtoneButton.setOnClickListener { v ->
            stopPlayingRingtone(getSelectedRingtoneHolder(), false)
            getActivityOnClick.launch(Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addFlags(FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("audio/*"))
        }

        mAddButtonBinding!!.addRingtoneButton.setOnLongClickListener { v ->
            stopPlayingRingtone(getSelectedRingtoneHolder(), false)
            getActivityOnLongClick.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                .addFlags(FLAG_GRANT_READ_URI_PERMISSION or FLAG_GRANT_PERSISTABLE_URI_PERMISSION))

            true
        }

        mDialogProgressBinding = DialogProgressBinding.inflate(layoutInflater)
        mDialogProgressBinding!!.dialogProgressText.typeface = getGeneralTypeface()

        val builder = MaterialAlertDialogBuilder(this)
            .setView(mDialogProgressBinding!!.root)
            .setCancelable(false)

        mProgressDialog = builder.create()

        applyWindowInsets()

        val isAmoledDarkMode = AMOLED_DARK_MODE == SettingsDAO.getDarkMode(getPrefs())

        mDialogProgressBinding!!.dialogProgressText.typeface = getGeneralTypeface()

        mRingtoneAdapter = RingtoneAdapter(this, getFontsConfig(), getScreenConfig(), isAmoledDarkMode, mIsAutoPlayEnabled,
            object : RingtoneAdapter.OnRingtoneClickListener {

                @SuppressLint("NotifyDataSetChanged")
                override fun onRingtoneClick(newSelection: RingtoneHolder) {
                    val oldSelection = getSelectedRingtoneHolder()

                    if (oldSelection === newSelection) {
                        if (newSelection.isPlaying()) {
                            stopPlayingRingtone(newSelection, false)
                        } else {
                            startPlayingRingtone(newSelection)
                        }
                    } else {
                        stopPlayingRingtone(oldSelection, true)

                        if (mIsAutoPlayEnabled) {
                            startPlayingRingtone(newSelection)
                        } else {
                            newSelection.setSelected(true)
                            mSelectedRingtoneUri = newSelection.getUri()

                            val position = findPositionByHolder(newSelection)
                            if (position != -1) {
                                mRingtoneAdapter!!.notifyItemChanged(position)
                            }
                        }
                    }
                }

                override fun onPlayRingtoneClick(newSelection: RingtoneHolder) {
                    if (newSelection.isPlaying()) {
                        stopPlayingRingtone(newSelection, false)
                    } else {
                        val oldSelection = getSelectedRingtoneHolder()

                        if (oldSelection !== newSelection) {
                            stopPlayingRingtone(oldSelection, true)
                        }

                        startPlayingRingtone(newSelection)
                    }
                }

                override fun onRemoveRingtoneClick(toRemove: RingtoneHolder) {
                    ConfirmRemoveCustomRingtoneDialogFragment.show(mFragmentManager!!, toRemove.getUri())
                }

                override fun onAutoPlayToggled(isEnabled: Boolean) {
                    mIsAutoPlayEnabled = isEnabled

                    SettingsDAO.setAutoPlayEnabled(getPrefs(), isEnabled)

                    mRingtoneAdapter!!.setAutoPlayEnabled(isEnabled)

                    if (!isEnabled && mIsPlaying) {
                        stopPlayingRingtone(getSelectedRingtoneHolder(), false)
                    }
                }
            })

        mRingtonePickerBinding!!.ringtoneContent.adapter = mRingtoneAdapter

        val animator = mRingtonePickerBinding!!.ringtoneContent.itemAnimator
        if (animator is SimpleItemAnimator) {
            // Disable flash/blinking during updates (notifyItemChanged)
            animator.supportsChangeAnimations = false
        }

        LoaderManager.getInstance(this).initLoader(0, null, this)
    }

    override fun onPause() {
        val selectedRingtoneUri = mSelectedRingtoneUri
        if (selectedRingtoneUri != null) {
            if (RingtoneUtils.isRandomRingtone(selectedRingtoneUri)) {
                RingtoneUtils.copyAllSystemRingtonesToSafeStorage(applicationContext)
            } else if (RingtoneUtils.RINGTONE_SILENT != selectedRingtoneUri &&
                !RingtoneUtils.isRandomCustomRingtone(selectedRingtoneUri) &&
                !RingtoneUtils.isCopiedSystemRingtone(applicationContext, selectedRingtoneUri)
            ) {

                RingtoneUtils.copySystemRingtoneToSafeStorage(applicationContext, selectedRingtoneUri)
            }

            if (!mReturnResultOnly) {
                if (mTitleResourceId == R.string.default_alarm_ringtone_title) {
                    mDataModel!!.setAlarmRingtoneUriFromSettings(selectedRingtoneUri)
                } else {
                    mDataModel!!.setTimerRingtoneUri(selectedRingtoneUri)
                }
            }
        }

        super.onPause()
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            stopPlayingRingtone(getSelectedRingtoneHolder(), false)
        }

        super.onStop()
    }

    override fun finish() {
        if (mReturnResultOnly && mSelectedRingtoneUri != null) {
            val resultIntent = Intent()
            resultIntent.putExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, mSelectedRingtoneUri)
            setResult(RESULT_OK, resultIntent)
        }
        super.finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putBoolean(STATE_KEY_PLAYING, mIsPlaying)
        outState.putParcelable(EXTRA_RINGTONE_URI, mSelectedRingtoneUri)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<List<RingtoneAdapter.RingtoneItem>> {
        return RingtoneLoader(applicationContext, mDataModel!!, mDefaultRingtoneUri!!, mDefaultRingtoneTitle!!, mIsAutoPlayEnabled)
    }

    override fun onLoadFinished(loader: Loader<List<RingtoneAdapter.RingtoneItem>>,
                                itemHolders: List<RingtoneAdapter.RingtoneItem>) {

        // Update the adapter with fresh data.
        mRingtoneAdapter!!.setItems(itemHolders as MutableList<RingtoneAdapter.RingtoneItem>)

        // Attempt to select the requested ringtone.
        val toSelect = getRingtoneHolder(mSelectedRingtoneUri)
        if (toSelect != null) {
            toSelect.setSelected(true)
            mSelectedRingtoneUri = toSelect.getUri()
            mRingtoneAdapter!!.notifyItemChanged(findPositionByHolder(toSelect))

            // Start playing the ringtone if indicated.
            if (mIsPlaying) {
                startPlayingRingtone(toSelect)
            }
        } else {
            // Clear the selection since it does not exist in the data.
            RingtonePreviewKlaxon.stop(mIsAdvancedAudioPlaybackEnabled)
            mSelectedRingtoneUri = null
            mIsPlaying = false
        }
    }

    override fun onLoaderReset(loader: Loader<List<RingtoneAdapter.RingtoneItem>>) {
    }

    @SuppressLint("AlwaysShowAction")
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (!mDataModel!!.getCustomRingtones().isEmpty()) {
            menu.add(0, Menu.NONE, 0, R.string.remove_sound)
                .setIcon(AppCompatResources.getDrawable(this, R.drawable.ic_playlist_remove))
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)

            mBaseBinding!!.actionBar.post {
                ThemeUtils.applyToolbarTooltips(mBaseBinding!!.actionBar, getGeneralTypeface(), getDisplayMetrics())
            }

            return true
        }

        return false
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == 0) {
            RemoveAllCustomRingtonesDialogFragment.show(mFragmentManager!!)
            return true
        }

        return super.onOptionsItemSelected(item)
    }

    /**
     * This method adjusts the space occupied by system elements (such as the status bar,
     * navigation bar or screen notch) and adjust the display of the application interface
     * accordingly.
     */
    private fun applyWindowInsets() {
        InsetsUtils.doOnApplyWindowInsets(mBaseBinding!!.coordinatorLayout, object : InsetsUtils.OnApplyWindowInsetsListener {
            override fun onApply(v: View, insets: WindowInsetsCompat) {
                // Get the system bar and notch insets
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())

                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)

                mAddButtonBinding!!.addRingtoneButton.post {
                    val buttonHeight = mAddButtonBinding!!.addRingtoneButton.height
                    val bottomButtonMargin =
                        (mAddButtonBinding!!.addRingtoneButton.layoutParams as CoordinatorLayout.LayoutParams).bottomMargin
                    val safetyPadding = dpToPx(10f, getDisplayMetrics()).toInt()

                    mRingtonePickerBinding!!.ringtoneContent.setPadding(0, 0, 0, buttonHeight + bottomButtonMargin + safetyPadding)
                }
            }
        })
    }

    private fun findPositionByHolder(holder: RingtoneAdapter.RingtoneItem): Int {
        return mRingtoneAdapter!!.getItems().indexOf(holder)
    }

    private fun getRingtoneHolder(uri: Uri?): RingtoneHolder? {
        if (uri == null) {
            return null
        }

        for (item in mRingtoneAdapter!!.getItems()) {
            if (item is RingtoneHolder) {
                val ringtoneHolder = item
                if (uri == ringtoneHolder.getUri()) {
                    return ringtoneHolder
                }
            }
        }
        return null
    }

    @VisibleForTesting()
    fun getSelectedRingtoneHolder(): RingtoneHolder? {
        return getRingtoneHolder(mSelectedRingtoneUri)
    }

    /**
     * The given `ringtone` will be selected as a side effect of playing the ringtone.
     *
     * @param ringtone the ringtone to be played
     */
    private fun startPlayingRingtone(ringtone: RingtoneHolder) {
        var ringtoneUri = ringtone.getUri()
        if (RingtoneUtils.isRandomRingtone(ringtoneUri)) {
            ringtoneUri = RingtoneUtils.getRandomRingtoneUri()
        } else if (RingtoneUtils.isRandomCustomRingtone(ringtoneUri)) {
            ringtoneUri = RingtoneUtils.getRandomCustomRingtoneUri()
        }

        if (!ringtone.isPlaying() && !ringtone.isSilent()) {
            if (RingtoneUtils.isRingtoneUriReadable(this, ringtoneUri)) {
                val playerConfig = RingtonePlayer.Config(
                    SettingsDAO.isAutoRoutingToExternalAudioDevice(getPrefs()),
                    SettingsDAO.shouldUseCustomMediaVolume(getPrefs()),
                    SettingsDAO.getExternalAudioDeviceVolumeValue(getPrefs())
                )

                val klaxonConfig = RingtonePreviewKlaxon.Config(
                    mIsAdvancedAudioPlaybackEnabled,
                    playerConfig
                )

                RingtonePreviewKlaxon.start(ringtoneUri, klaxonConfig)
                ringtone.setPlaying(true)
                mIsPlaying = true
            } else {
                ConfirmRemoveCustomRingtoneDialogFragment.show(mFragmentManager!!, ringtoneUri)
            }
        }

        if (!ringtone.isSelected()) {
            ringtone.setSelected(true)
            mSelectedRingtoneUri = ringtone.getUri()
        }

        val position = findPositionByHolder(ringtone)
        if (position != -1) {
            mRingtoneAdapter!!.notifyItemChanged(position)
        }
    }

    /**
     * @param ringtone the ringtone to stop playing
     * @param deselect `true` indicates the ringtone should also be deselected;
     * `false` indicates its selection state should remain unchanged
     */
    private fun stopPlayingRingtone(ringtone: RingtoneHolder?, deselect: Boolean) {
        if (ringtone == null) {
            return
        }

        if (ringtone.isPlaying()) {
            RingtonePreviewKlaxon.stop(mIsAdvancedAudioPlaybackEnabled)
            RingtonePreviewKlaxon.releaseResources()
            ringtone.setPlaying(false)
            mIsPlaying = false
        }

        if (deselect && ringtone.isSelected()) {
            ringtone.setSelected(false)
            mSelectedRingtoneUri = null
        }

        val position = findPositionByHolder(ringtone)
        if (position != -1) {
            mRingtoneAdapter!!.notifyItemChanged(position)
        }
    }

    /**
     * This task locates a displayable string in the background that is fit for use as the title of
     * the audio content. It adds a custom ringtone using the uri and title on the main thread.
     */
    private fun addCustomRingtoneAsync(uri: Uri) {
        val appContext: Context = applicationContext
        val contentResolver: ContentResolver = appContext.contentResolver

        AppExecutors.getBackgroundPool().execute {
            var name: String? = null

            // Take the long-term permission to read (playback) the audio at the uri.
            contentResolver.takePersistableUriPermission(uri, FLAG_GRANT_READ_URI_PERMISSION)

            try {
                contentResolver.query(uri, null, null, null, null).use { cursor ->
                    if (cursor != null && cursor.moveToFirst()) {
                        // If the file was a media file, return its title.
                        val titleIndex = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                        if (titleIndex != -1) {
                            name = cursor.getString(titleIndex)
                        } else {
                            // If the file was a simple openable, return its display name.
                            val displayNameIndex = cursor.getColumnIndex(DISPLAY_NAME)
                            if (displayNameIndex != -1) {
                                var displayName = cursor.getString(displayNameIndex)
                                val dotIndex = displayName.lastIndexOf(".")
                                if (dotIndex > 0) {
                                    displayName = displayName.substring(0, dotIndex)
                                }
                                name = displayName
                            }
                        }
                    } else {
                        LogUtils.e("No ringtone for uri: %s", uri)
                    }
                }
            } catch (e: Exception) {
                LogUtils.e("Unable to locate title for custom ringtone: " + uri, e)
            }

            if (name == null) {
                name = appContext.getString(R.string.unknown_ringtone_title)
            }

            val title = name
            AppExecutors.getMainThread().post {
                if (isFinishing || isDestroyed) {
                    return@post
                }

                // When the loader completes, it must play the new ringtone.
                mSelectedRingtoneUri = mDataModel!!.customRingtoneToAdd(uri, title!!)

                mIsPlaying = mIsAutoPlayEnabled

                // Reload the data to reflect the change in the UI.
                LoaderManager.getInstance(this@RingtonePickerActivity).restartLoader(0, null, this@RingtonePickerActivity)

                // Force a menu refresh to display the "Reset" icon
                invalidateOptionsMenu()
            }
        }
    }

    /**
     * This task locates a displayable string in the background that is fit for use as the title of
     * the audio content. It adds a custom ringtone using the uri and title on the main thread.
     */
    private fun addCustomRingtonesFromFolderAsync(treeUri: Uri) {
        val appContext: Context = applicationContext

        AppExecutors.getBackgroundPool().execute {
            // Convert the treeUri to a DocumentFile to browse the folder
            val directory = DocumentFile.fromTreeUri(appContext, treeUri)
            if (directory == null || !directory.isDirectory) {
                LogUtils.e("Invalid directory selected: %s", treeUri)
                AppExecutors.getMainThread().post {
                    if (!isFinishing && !isDestroyed) {
                        mProgressDialog!!.dismiss()
                    }
                }
                return@execute
            }

            // Recover all audio files
            val audioFiles: MutableList<DocumentFile> = ArrayList()
            for (file in directory.listFiles()) {
                val type = file.type
                if (file.isFile && type != null && type.startsWith("audio/")) {
                    audioFiles.add(file)
                }
            }

            val totalFiles = audioFiles.size

            // Case where no file is found
            if (totalFiles == 0) {
                AppExecutors.getMainThread().post {
                    if (!isFinishing && !isDestroyed) {
                        mProgressDialog!!.dismiss()
                    }
                }

                return@execute
            }

            AppExecutors.getMainThread().post {
                if (isFinishing || isDestroyed) {
                    return@post
                }

                mProgressDialog!!.show()
                mDialogProgressBinding!!.dialogProgressIndicator.max = totalFiles
                mDialogProgressBinding!!.dialogProgressIndicator.progress = 0
                mDialogProgressBinding!!.dialogProgressText.text = getString(R.string.progress_ringtones, 0, totalFiles)
            }

            var processed = 0

            for (file in audioFiles) {
                val fileUri = file.uri

                var name = file.name
                if (name == null || name.trim().isEmpty()) {
                    name = appContext.getString(R.string.unknown_ringtone_title) + "_" + System.currentTimeMillis()
                } else if (name.contains(".")) {
                    name = name.substring(0, name.lastIndexOf("."))
                }

                val size = file.length()

                if (mDataModel!!.isCustomRingtoneAlreadyAdded(name!!, size)) {
                    continue
                }

                val finalName = name

                AppExecutors.getMainThread().post {
                    if (isFinishing || isDestroyed) {
                        return@post
                    }

                    // Add the new custom ringtone to the data model.
                    mDataModel!!.customRingtoneToAdd(fileUri, finalName)

                    // Reload the data to reflect the change in the UI.
                    LoaderManager.getInstance(this@RingtonePickerActivity).restartLoader(0, null, this@RingtonePickerActivity)
                }

                processed++
                val finalProcessed = processed
                AppExecutors.getMainThread().post {
                    if (isFinishing || isDestroyed) {
                        return@post
                    }

                    mDialogProgressBinding!!.dialogProgressIndicator.progress = finalProcessed
                    mDialogProgressBinding!!.dialogProgressText.text = getString(R.string.progress_ringtones, finalProcessed, totalFiles)
                }
            }

            AppExecutors.getMainThread().post {
                if (isFinishing || isDestroyed) {
                    return@post
                }

                mProgressDialog!!.dismiss()

                // Force a menu refresh to display the "Reset" icon
                invalidateOptionsMenu()
            }
        }
    }

    /**
     * Removes a custom ringtone with the given uri. Taking this action has side effects because
     * all alarms that use the custom ringtone are reassigned to the Android system default alarm
     * ringtone. If the application's default alarm ringtone is being removed, it is reset to the
     * Android system default alarm ringtone. If the application's timer ringtone is being removed,
     * it is reset to the application's default timer ringtone.
     */
    private fun removeCustomRingtoneAsync(removeUri: Uri) {
        val appContext: Context = applicationContext
        val cr: ContentResolver = appContext.contentResolver

        AppExecutors.getDiskIO().execute {
            val systemDefaultRingtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            var alarmUpdateHandler: AlarmUpdateHandler? = null

            // Update all alarms that use the custom ringtone to use the system default.
            val alarms = Alarm.getAlarms(cr, null)

            for (alarm in alarms) {
                if (removeUri == alarm.alert) {
                    alarm.alert = systemDefaultRingtoneUri
                    // Start a second background task to persist the updated alarm.
                    if (alarmUpdateHandler == null) {
                        alarmUpdateHandler = AlarmUpdateHandler(
                            appContext, getPrefs(), getGeneralTypeface(), null, null, mIsVibrationsEnabled)
                    }

                    alarmUpdateHandler.asyncUpdateAlarm(alarm, false, true)
                }
            }

            try {
                // Release the permission to read (playback) the audio at the uri.
                cr.releasePersistableUriPermission(removeUri, FLAG_GRANT_READ_URI_PERMISSION)
            } catch (ignore: SecurityException) {
                // If the file was already deleted from the file system, a SecurityException is
                // thrown indicating this app did not hold the read permission being released.
                LogUtils.w("SecurityException while releasing read permission for " + removeUri)
            }

            AppExecutors.getMainThread().post {
                if (isFinishing || isDestroyed) {
                    return@post
                }

                // Reset the default alarm ringtone if it was just removed.
                if (removeUri == mDataModel!!.getAlarmRingtoneUriFromSettings()) {
                    mDataModel!!.setAlarmRingtoneUriFromSettings(systemDefaultRingtoneUri)
                }

                // Reset the timer ringtone if it was just removed.
                if (removeUri == mDataModel!!.getTimerRingtoneUri()) {
                    val timerRingtoneUri = mDataModel!!.getDefaultTimerRingtoneUri()
                    mDataModel!!.setTimerRingtoneUri(timerRingtoneUri)
                }

                // Remove the corresponding custom ringtone.
                mDataModel!!.removeCustomRingtone(removeUri)

                // Find the ringtone to be removed from the adapter.
                val toRemove = getRingtoneHolder(removeUri)
                if (toRemove == null) {
                    return@post
                }

                val customRingtones = mDataModel!!.getCustomRingtones()
                val remainingCount = customRingtones.size

                // If "Random Ringtone" is selected and there is only one ringtone left,
                // select that ringtone.
                // Otherwise, if the ringtone to remove is also the selected ringtone,
                // select the default system ringtone.
                if (RingtoneUtils.isRandomCustomRingtone(mSelectedRingtoneUri!!) && remainingCount == 1) {
                    var remainingUri: Uri? = null

                    for (ringtone in customRingtones) {
                        if (ringtone.getUri() != removeUri) {
                            remainingUri = ringtone.getUri()
                            break
                        }
                    }

                    if (remainingUri != null) {
                        mSelectedRingtoneUri = remainingUri

                        val remainingHolder = getRingtoneHolder(remainingUri)
                        if (remainingHolder != null) {
                            stopPlayingRingtone(toRemove, false)
                            remainingHolder.setSelected(true)
                            val position = findPositionByHolder(remainingHolder)
                            if (position != -1) {
                                mRingtoneAdapter!!.notifyItemChanged(position)
                            }
                        }
                    }
                } else if (toRemove.isSelected()) {
                    stopPlayingRingtone(toRemove, false)
                    val defaultRingtone = getRingtoneHolder(mDefaultRingtoneUri)
                    if (defaultRingtone != null) {
                        defaultRingtone.setSelected(true)
                        mSelectedRingtoneUri = defaultRingtone.getUri()
                        val position = findPositionByHolder(defaultRingtone)
                        if (position != -1) {
                            mRingtoneAdapter!!.notifyItemChanged(position)
                        }
                    }
                }

                // Remove the ringtone from the adapter.
                val positionToRemove = findPositionByHolder(toRemove)
                if (positionToRemove != -1) {
                    mRingtoneAdapter!!.getItems().removeAt(positionToRemove)
                    mRingtoneAdapter!!.notifyItemRemoved(positionToRemove)
                }

                // Reload the data to reflect the change in the UI.
                LoaderManager.getInstance(this@RingtonePickerActivity).restartLoader(0, null, this@RingtonePickerActivity)
            }
        }
    }

    /**
     * Removes all custom ringtones.
     *
     *
     * Taking this action has side effects because all alarms that use any custom ringtone are reassigned
     * to the Android system default alarm ringtone. Defaults for alarms and timers are also reset
     * if they relied on custom ringtones.
     */
    private fun removeAllCustomRingtonesAsync() {
        val customRingtones = mDataModel!!.getCustomRingtones()

        if (customRingtones.isEmpty()) {
            return
        }

        val appContext: Context = applicationContext
        val cr: ContentResolver = appContext.contentResolver

        AppExecutors.getDiskIO().execute {
            val customUris: MutableSet<Uri> = HashSet()

            for (ringtone in customRingtones) {
                customUris.add(ringtone.getUri())
            }

            val systemDefaultRingtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            var alarmUpdateHandler: AlarmUpdateHandler? = null

            // Update all alarms that use one of these ringtones
            val alarms = Alarm.getAlarms(cr, null)

            for (alarm in alarms) {
                if (customUris.contains(alarm.alert)) {
                    alarm.alert = systemDefaultRingtoneUri

                    if (alarmUpdateHandler == null) {
                        alarmUpdateHandler = AlarmUpdateHandler(
                            appContext, getPrefs(), getGeneralTypeface(), null, null, mIsVibrationsEnabled)
                    }

                    alarmUpdateHandler.asyncUpdateAlarm(alarm, false, true)
                }
            }

            // Revoke permissions
            for (uri in customUris) {
                try {
                    cr.releasePersistableUriPermission(uri, FLAG_GRANT_READ_URI_PERMISSION)
                } catch (ignore: SecurityException) {
                    LogUtils.w("SecurityException while releasing read permission for " + uri)
                }
            }

            AppExecutors.getMainThread().post {
                if (isFinishing || isDestroyed) {
                    return@post
                }

                // Delete all custom ringtones
                for (uri in customUris) {
                    mDataModel!!.removeCustomRingtone(uri)
                }

                // Reset the default alarm ringtone if necessary
                if (customUris.contains(mDataModel!!.getAlarmRingtoneUriFromSettings())) {
                    mDataModel!!.setAlarmRingtoneUriFromSettings(systemDefaultRingtoneUri)
                }

                // Reset the default timer ringtone if necessary
                if (customUris.contains(mDataModel!!.getTimerRingtoneUri())) {
                    val timerRingtoneUri = mDataModel!!.getDefaultTimerRingtoneUri()
                    mDataModel!!.setTimerRingtoneUri(timerRingtoneUri)
                }

                // Update the interface selection
                if (customUris.contains(mSelectedRingtoneUri) || RingtoneUtils.isRandomCustomRingtone(mSelectedRingtoneUri!!)) {
                    val currentlyPlaying = getRingtoneHolder(mSelectedRingtoneUri)
                    if (currentlyPlaying != null) {
                        stopPlayingRingtone(currentlyPlaying, false)
                    }

                    val defaultRingtone = getRingtoneHolder(mDefaultRingtoneUri)
                    if (defaultRingtone != null) {
                        defaultRingtone.setSelected(true)
                        mSelectedRingtoneUri = defaultRingtone.getUri()
                    } else {
                        mSelectedRingtoneUri = mDefaultRingtoneUri
                    }
                }

                // Reload the list and force a menu update
                LoaderManager.getInstance(this@RingtonePickerActivity).restartLoader(0, null, this@RingtonePickerActivity)
                invalidateOptionsMenu()
            }
        }
    }

    /**
     * This DialogFragment informs the user of the side effects of removing a custom ringtone while
     * it is in use by alarms and/or timers and prompts them to confirm the removal.
     */
    class ConfirmRemoveCustomRingtoneDialogFragment : DialogFragment() {

        override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
            val arguments = requireArguments()
            val toRemove = BundleCompat.getParcelable(arguments, ARG_RINGTONE_URI_TO_REMOVE, Uri::class.java)

            if (toRemove == null) {
                dismiss()
                return super.onCreateDialog(savedInstanceState)
            }

            val message = if (RingtoneUtils.isRingtoneUriReadable(requireContext(), toRemove))
                R.string.confirm_remove_custom_ringtone
            else
                R.string.custom_ringtone_lost_permissions

            return CustomDialog.create(
                requireContext(),
                null,
                AppCompatResources.getDrawable(requireContext(), R.drawable.ic_error),
                getString(R.string.warning),
                getString(message),
                null,
                getString(R.string.remove_sound),
                { d, w -> (requireActivity() as RingtonePickerActivity).removeCustomRingtoneAsync(toRemove) },
                getString(android.R.string.cancel),
                null,
                null,
                null,
                null,
                CustomDialog.SoftInputMode.NONE
            )
        }

        companion object {
            private const val ARG_RINGTONE_URI_TO_REMOVE = "arg_ringtone_uri_to_remove"

            @JvmStatic
            fun show(manager: FragmentManager, toRemove: Uri) {
                if (manager.isDestroyed) {
                    return
                }

                val args = Bundle()
                args.putParcelable(ARG_RINGTONE_URI_TO_REMOVE, toRemove)

                val fragment: DialogFragment = ConfirmRemoveCustomRingtoneDialogFragment()
                fragment.arguments = args
                fragment.show(manager, "confirm_ringtone_remove")
            }
        }
    }

    /**
     * This DialogFragment informs the user of the side effects of removing all custom ringtones while
     * it is in use by alarms and/or timers and prompts them to confirm the removal.
     */
    class RemoveAllCustomRingtonesDialogFragment : DialogFragment() {

        override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
            return CustomDialog.create(
                requireContext(),
                null,
                AppCompatResources.getDrawable(requireContext(), R.drawable.ic_error),
                getString(R.string.warning),
                getString(R.string.confirm_remove_all_custom_ringtones),
                null,
                getString(android.R.string.ok),
                { d, w -> (requireActivity() as RingtonePickerActivity).removeAllCustomRingtonesAsync() },
                getString(android.R.string.cancel),
                null,
                null,
                null,
                null,
                CustomDialog.SoftInputMode.NONE
            )
        }

        companion object {
            @JvmStatic
            fun show(manager: FragmentManager) {
                if (manager.isDestroyed) {
                    return
                }

                val fragment: DialogFragment = RemoveAllCustomRingtonesDialogFragment()
                fragment.show(manager, "remove_all_custom_ringtones")
            }
        }
    }

    companion object {
        /**
         * Key to an extra that defines resource id to the title of this activity.
         */
        private const val EXTRA_TITLE = "extra_title"

        /**
         * Key to an extra that identifies the selected ringtone.
         */
        private const val EXTRA_RINGTONE_URI = "extra_ringtone_uri"

        /**
         * Key to an extra that defines the uri representing the default ringtone.
         */
        private const val EXTRA_DEFAULT_RINGTONE_URI = "extra_default_ringtone_uri"

        /**
         * Key to an extra that defines the name of the default ringtone.
         */
        private const val EXTRA_DEFAULT_RINGTONE_NAME = "extra_default_ringtone_name"

        /**
         * Extra key used to indicate that the ringtone picker should only return the selected URI
         * as an activity result, rather than automatically saving it to the data model.
         */
        const val EXTRA_RETURN_RESULT_ONLY = "extra_return_result_only"

        /**
         * Key to an instance state value indicating if the selected ringtone is currently playing.
         */
        private const val STATE_KEY_PLAYING = "extra_is_playing"

        /**
         * @return an intent that launches the ringtone picker to edit the ringtone of the given
         * `alarm`
         */
        @JvmStatic
        fun createAlarmRingtonePickerIntent(context: Context, alarm: Alarm): Intent {
            return Intent(context, RingtonePickerActivity::class.java)
                .putExtra(EXTRA_TITLE, R.string.alarm_sound)
                .putExtra(EXTRA_RINGTONE_URI, alarm.alert)
                .putExtra(EXTRA_DEFAULT_RINGTONE_URI, RingtoneManager.getDefaultUri(TYPE_ALARM))
                .putExtra(EXTRA_DEFAULT_RINGTONE_NAME, R.string.default_alarm_ringtone_title)
                .putExtra(EXTRA_RETURN_RESULT_ONLY, true)
        }

        /**
         * @return an intent that launches the ringtone picker to edit the ringtone of a specific timer
         */
        @JvmStatic
        fun createPerTimerRingtonePickerIntent(context: Context, currentTimerUri: Uri): Intent {
            return Intent(context, RingtonePickerActivity::class.java)
                .putExtra(EXTRA_TITLE, R.string.timer_sound)
                .putExtra(EXTRA_RINGTONE_URI, currentTimerUri)
                .putExtra(EXTRA_DEFAULT_RINGTONE_URI, DataModel.getDataModel().getDefaultTimerRingtoneUri())
                .putExtra(EXTRA_DEFAULT_RINGTONE_NAME, R.string.default_timer_ringtone_title)
                .putExtra(EXTRA_RETURN_RESULT_ONLY, true)
        }

        /**
         * @return an intent that launches the ringtone picker to edit the ringtone of all timers in the settings
         */
        @JvmStatic
        fun createTimerRingtonePickerIntentForSettings(context: Context): Intent {
            val dataModel = DataModel.getDataModel()
            return Intent(context, RingtonePickerActivity::class.java)
                .putExtra(EXTRA_TITLE, R.string.timer_sound)
                .putExtra(EXTRA_RINGTONE_URI, dataModel.getTimerRingtoneUri())
                .putExtra(EXTRA_DEFAULT_RINGTONE_URI, dataModel.getDefaultTimerRingtoneUri())
                .putExtra(EXTRA_DEFAULT_RINGTONE_NAME, R.string.default_timer_ringtone_title)
        }

        /**
         * @return an intent that launches the ringtone picker to edit the ringtone of all alarms in the settings
         */
        @JvmStatic
        fun createAlarmRingtonePickerIntentForSettings(context: Context): Intent {
            val dataModel = DataModel.getDataModel()
            return Intent(context, RingtonePickerActivity::class.java)
                .putExtra(EXTRA_TITLE, R.string.default_alarm_ringtone_title)
                .putExtra(EXTRA_RINGTONE_URI, dataModel.getAlarmRingtoneUriFromSettings())
                .putExtra(EXTRA_DEFAULT_RINGTONE_URI, dataModel.getDefaultAlarmRingtoneUriFromSettings())
                .putExtra(EXTRA_DEFAULT_RINGTONE_NAME, R.string.default_alarm_ringtone_title)
        }
    }
}
