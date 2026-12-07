// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.setup

import android.content.Intent
import android.os.Bundle
import android.text.Spanned
import android.text.method.LinkMovementMethod

import androidx.activity.OnBackPressedCallback
import androidx.core.text.HtmlCompat
import androidx.core.graphics.Insets
import android.view.View
import androidx.core.view.WindowInsetsCompat

import com.anshlabs.clock.BuildConfig
import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.base.BaseActivity
import com.anshlabs.clock.databinding.FirstLaunchActivityBinding
import com.anshlabs.clock.settings.PermissionsManagementActivity
import com.anshlabs.clock.settings.PreferencesKeys.KEY_IS_FIRST_LAUNCH
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class FirstLaunch : BaseActivity() {

    private var mBinding: FirstLaunchActivityBinding? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mBinding = FirstLaunchActivityBinding.inflate(layoutInflater)

        setContentView(mBinding!!.getRoot())

        setupTitle()

        setupVersion()

        setupMainFeaturesText()

        setupImportantInfoMessage()

        mBinding!!.nowButton.setOnClickListener { v ->
            getPrefs().edit().putBoolean(KEY_IS_FIRST_LAUNCH, false).apply()
            finish()
            startActivity(Intent(this, DeskClock::class.java))
            startActivity(Intent(this, PermissionsManagementActivity::class.java))
        }

        mBinding!!.laterButton.setOnClickListener { v ->
            getPrefs().edit().putBoolean(KEY_IS_FIRST_LAUNCH, false).apply()
            finish()
            startActivity(Intent(this, DeskClock::class.java))
        }

        applyWindowInsets()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                showDialogToQuit()
            }
        })
    }

    override fun onDestroy() {
        mBinding = null

        super.onDestroy()
    }

    /**
     * This method adjusts the space occupied by system elements (such as the status bar,
     * navigation bar or screen notch) and adjust the display of the application interface
     * accordingly.
     */
    private fun applyWindowInsets() {
        InsetsUtils.doOnApplyWindowInsets(mBinding!!.firstLaunchRootView, object : InsetsUtils.OnApplyWindowInsetsListener {
            override fun onApply(v: View, insets: WindowInsetsCompat) {
                // Get the system bar and notch insets
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())

                v.setPadding(bars.left, bars.top, bars.right, 0)

                // Keep the pinned button bar above the navigation bar
                mBinding!!.buttonsBar.setPadding(0, 0, 0, bars.bottom)
            }
        })
    }

    /**
     * Automatically sets the application title according to whether it's the debug version or not.
     */
    private fun setupTitle() {
        mBinding!!.firstLaunchAppTitle.setText(Utils.getStringResByBuildType(
            R.string.app_label, R.string.app_label_debug, R.string.app_label_nightly))
    }

    /**
     * Automatically sets the application version according to whether it's the debug version or not.
     */
    private fun setupVersion() {
        val versionNumber = BuildConfig.VERSION_NAME
        mBinding!!.firstLaunchAppVersion.text = getString(R.string.first_launch_version, versionNumber)
    }

    /**
     * Shows a dialog asking the user whether to quit the application.
     */
    private fun showDialogToQuit() {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.first_launch_dialog_title))
            .setIcon(R.drawable.ic_logout)
            .setMessage(getString(R.string.first_launch_dialog_message))
            .setPositiveButton(android.R.string.ok) { dialog, which -> finishAffinity() }
            .setNegativeButton(android.R.string.cancel, null)
            .setCancelable(false)
            .show()
    }

    /**
     * Points to the GitHub page where you can view all the application's features.
     */
    private fun setupMainFeaturesText() {
        val link = ("<a href=\"https://github.com/anshlabs716/Clock#features-\">"
            + getString(R.string.first_launch_main_feature_link) + "</a>")

        val mainFeaturesMessage: Spanned = HtmlCompat.fromHtml(getString(R.string.first_launch_main_feature_message, link),
            HtmlCompat.FROM_HTML_MODE_LEGACY)

        mBinding!!.firstLaunchMainFeaturesText.text = mainFeaturesMessage
        mBinding!!.firstLaunchMainFeaturesText.movementMethod = LinkMovementMethod.getInstance()
    }

    /**
     * Define an important message for the first launch.
     */
    private fun setupImportantInfoMessage() {
        val android14message: String
        if (SdkUtils.isAtLeastAndroid14()) {
            android14message = getString(R.string.first_launch_important_info_message_for_SDK34)
        } else {
            android14message = ""
        }

        val importantInfoMessage: Spanned = HtmlCompat.fromHtml(getString(R.string.first_launch_important_info_message, android14message),
            HtmlCompat.FROM_HTML_MODE_LEGACY)

        mBinding!!.firstLaunchImportantInfoText.text = importantInfoMessage
    }
}
