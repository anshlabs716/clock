/*
 * Copyright (C) 2021 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents

import android.os.Bundle
import android.view.View
import android.view.ViewGroup

import androidx.activity.OnBackPressedCallback
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat

import com.anshlabs.clock.base.BaseActivity
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.CollapsingToolbarBaseLayoutBinding
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.settings.SettingsActivity
import com.anshlabs.clock.utils.InsetsUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.google.android.material.appbar.AppBarLayout

/**
 * A base Activity that has a collapsing toolbar layout is used for the activities intending to
 * enable the collapsing toolbar function.
 */
abstract class CollapsingToolbarBaseActivity : BaseActivity() {

    protected var mBaseBinding: CollapsingToolbarBaseLayoutBinding? = null

    /**
     * This method should be implemented by subclasses of CollapsingToolbarBaseActivity
     * to provide the title for the activity's collapsing toolbar.
     * <p>
     * The title returned by this method will be displayed in the collapsing toolbar layout
     * and will be correctly translated when changing the language in settings.
     *
     * @return The title of the activity to be displayed in the collapsing toolbar.
     */
    protected abstract fun getActivityTitle(): String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mBaseBinding = CollapsingToolbarBaseLayoutBinding.inflate(layoutInflater)

        super.setContentView(mBaseBinding!!.root)

        val getDarkMode = SettingsDAO.getDarkMode(getPrefs())

        mBaseBinding!!.collapsingToolbar.setExpandedTitleTypeface(getGeneralTypeface())
        mBaseBinding!!.collapsingToolbar.setCollapsedTitleTypeface(getGeneralTypeface())

        if (isNight() && getDarkMode == AMOLED_DARK_MODE) {
            mBaseBinding!!.collapsingToolbar.setBackgroundColor(getColor(android.R.color.black))
            mBaseBinding!!.collapsingToolbar.setContentScrimColor(getColor(android.R.color.black))
        }

        disableCollapsingToolbarLayoutScrollingBehavior()

        setSupportActionBar(mBaseBinding!!.actionBar)

        applyWindowInsets()

        // Exclude SettingsActivity as this is handled in SettingsFragment.
        if (this !is SettingsActivity) {
            onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    ThemeUtils.finishActivityWithTransition(
                        this@CollapsingToolbarBaseActivity, SettingsDAO.isFadeTransitionsEnabled(getPrefs()))
                }
            })
        }
    }

    override fun onResume() {
        super.onResume()

        mBaseBinding!!.collapsingToolbar.title = getActivityTitle()
    }

    override fun onDestroy() {
        mBaseBinding = null

        super.onDestroy()
    }

    override fun setContentView(layoutResID: Int) {
        mBaseBinding!!.contentFrame.removeAllViews()
        layoutInflater.inflate(layoutResID, mBaseBinding!!.contentFrame)
    }

    override fun setContentView(view: View?) {
        mBaseBinding!!.contentFrame.addView(view)
    }

    override fun setContentView(view: View?, params: ViewGroup.LayoutParams?) {
        mBaseBinding!!.contentFrame.addView(view, params)
    }

    override fun setTitle(title: CharSequence) {
        mBaseBinding!!.collapsingToolbar.title = title
    }

    override fun setTitle(titleId: Int) {
        mBaseBinding!!.collapsingToolbar.title = getText(titleId)
    }

    override fun onNavigateUp(): Boolean {
        if (!super.onNavigateUp()) {
            finishAfterTransition()
        }
        return true
    }

    fun getBaseBinding(): CollapsingToolbarBaseLayoutBinding {
        return mBaseBinding!!
    }

    private fun disableCollapsingToolbarLayoutScrollingBehavior() {
        val params = mBaseBinding!!.appBar.layoutParams as CoordinatorLayout.LayoutParams
        val behavior = AppBarLayout.Behavior()
        behavior.setDragCallback(object : AppBarLayout.Behavior.DragCallback() {
            override fun canDrag(appBarLayout: AppBarLayout): Boolean {
                return false
            }
        })

        params.behavior = behavior
    }


    /**
     * This method adjusts the spacing of the Toolbar and content to take into account system insets,
     * so that they are not obscured by system elements (status bar, navigation bar or cutout).
     */
    private fun applyWindowInsets() {
        InsetsUtils.doOnApplyWindowInsets(mBaseBinding!!.appBar, object : InsetsUtils.OnApplyWindowInsetsListener {
            override fun onApply(v: View, insets: WindowInsetsCompat) {
                // Get the system bar and notch insets
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())

                v.setPadding(bars.left, bars.top, bars.right, 0)
            }
        })
    }
}
