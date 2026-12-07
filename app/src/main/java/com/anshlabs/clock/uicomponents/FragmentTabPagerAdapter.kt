/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents

import android.util.ArrayMap
import android.view.View
import android.view.ViewGroup

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentFactory
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.FragmentTransaction
import androidx.lifecycle.Lifecycle
import androidx.viewpager.widget.PagerAdapter

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.base.DeskClockFragment
import com.anshlabs.clock.uidata.UiDataModel

/**
 * This adapter produces the DeskClockFragments that are the content of the DeskClock tabs. The
 * adapter presents the tabs in LTR and RTL order depending on the text layout direction for the
 * current locale. To prevent issues when switching between LTR and RTL, fragments are registered
 * with the manager using position-independent tags, which is an important departure from
 * FragmentPagerAdapter.
 */
class FragmentTabPagerAdapter(deskClock: DeskClock, uiDataModel: UiDataModel) : PagerAdapter() {

    private val mDeskClock: DeskClock = deskClock
    private val mUiDataModel: UiDataModel

    /**
     * The manager into which fragments are added.
     */
    private val mFragmentManager: FragmentManager

    /**
     * A fragment cache that can be accessed before {@link #instantiateItem} is called.
     */
    private val mFragmentCache: MutableMap<UiDataModel.Tab, DeskClockFragment>

    /**
     * The active fragment transaction if one exists.
     */
    private var mCurrentTransaction: FragmentTransaction? = null

    /**
     * The current fragment displayed to the user.
     */
    private var mCurrentPrimaryItem: Fragment? = null

    init {
        mUiDataModel = uiDataModel
        mFragmentCache = ArrayMap(getCount())
        mFragmentManager = deskClock.supportFragmentManager
    }

    override fun getCount(): Int {
        return mUiDataModel.getTabCount()
    }

    /**
     * @param position the left-to-right index of the fragment to be returned
     * @return the fragment displayed at the given {@code position}
     */
    fun getDeskClockFragment(position: Int): DeskClockFragment {
        // Fetch the tab the UiDataModel reports for the position.
        val tab = mUiDataModel.getTabAt(position)

        // First check the local cache for the fragment.
        val cachedFragment = mFragmentCache[tab]
        if (cachedFragment != null) {
            return cachedFragment
        }

        // Next check the fragment manager; relevant when app is rebuilt after locale changes
        // because this adapter will be new and mFragmentCache will be empty, but the fragment
        // manager will retain the Fragments built on original application launch.
        val managedFragment = mFragmentManager.findFragmentByTag(tab.name) as DeskClockFragment?
        if (managedFragment != null) {
            managedFragment.setFabContainer(mDeskClock)
            mFragmentCache[tab] = managedFragment
            return managedFragment
        }

        // Otherwise, build the fragment from scratch.
        val fragmentClassName = tab.getFragmentClassName()
        val fragmentFactory = mFragmentManager.fragmentFactory
        val fragment = fragmentFactory.instantiate(mDeskClock.classLoader, fragmentClassName) as DeskClockFragment
        fragment.setFabContainer(mDeskClock)
        mFragmentCache[tab] = fragment
        return fragment
    }

    override fun startUpdate(container: ViewGroup) {
        if (container.id == View.NO_ID) {
            throw IllegalStateException("ViewPager with adapter " + this + " has no id")
        }
    }

    override fun instantiateItem(container: ViewGroup, position: Int): Any {
        if (mCurrentTransaction == null) {
            mCurrentTransaction = mFragmentManager.beginTransaction()
        }

        // Use the fragment located in the fragment manager if one exists.
        val tab = mUiDataModel.getTabAt(position)
        var fragment = mFragmentManager.findFragmentByTag(tab.name)
        if (fragment != null) {
            mCurrentTransaction!!.attach(fragment)
        } else {
            fragment = getDeskClockFragment(position)
            mCurrentTransaction!!.add(container.id, fragment, tab.name)
        }

        if (fragment !== mCurrentPrimaryItem) {
            fragment.setMenuVisibility(false)
            mCurrentTransaction!!.setMaxLifecycle(fragment, Lifecycle.State.STARTED)
        }

        return fragment
    }

    override fun destroyItem(container: ViewGroup, position: Int, `object`: Any) {
        if (mCurrentTransaction == null) {
            mCurrentTransaction = mFragmentManager.beginTransaction()
        }
        val fragment = `object` as DeskClockFragment
        fragment.setFabContainer(null)
        mCurrentTransaction!!.detach(fragment)
    }

    override fun setPrimaryItem(container: ViewGroup, position: Int, `object`: Any) {
        val fragment = `object` as Fragment
        if (fragment !== mCurrentPrimaryItem) {
            if (mCurrentPrimaryItem != null) {
                mCurrentPrimaryItem!!.setMenuVisibility(false)

                if (mCurrentTransaction == null) {
                    mCurrentTransaction = mFragmentManager.beginTransaction()
                }

                mCurrentTransaction!!.setMaxLifecycle(mCurrentPrimaryItem!!, Lifecycle.State.STARTED)
            }

            fragment.setMenuVisibility(true)

            if (mCurrentTransaction == null) {
                mCurrentTransaction = mFragmentManager.beginTransaction()
            }

            mCurrentTransaction!!.setMaxLifecycle(fragment, Lifecycle.State.RESUMED)

            mCurrentPrimaryItem = fragment
        }
    }

    override fun finishUpdate(container: ViewGroup) {
        if (mCurrentTransaction != null) {
            mCurrentTransaction!!.commitAllowingStateLoss()
            mCurrentTransaction = null
            mFragmentManager.executePendingTransactions()
        }
    }

    override fun isViewFromObject(view: View, `object`: Any): Boolean {
        return (`object` as Fragment).view === view
    }

    override fun getItemPosition(`object`: Any): Int {
        // Since we only call `notifyDataSetChanged()` when a major change occurs (such as adding or removing tabs),
        // we instruct the ViewPager to detach and re-evaluate all its active fragments.
        return POSITION_NONE
    }

    fun clearCache() {
        mFragmentCache.clear()
    }
}
