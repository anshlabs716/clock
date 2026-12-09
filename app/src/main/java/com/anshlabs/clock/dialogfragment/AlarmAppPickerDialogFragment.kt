// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.View.GONE
import android.view.View.VISIBLE
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EdgeEffect
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.AlarmAppPickerDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import java.text.Collator
import java.util.ArrayList
import java.util.Collections
import java.util.Locale

/**
 * DialogFragment to select an app that will launch after dismissing/snoozing the alarm.
 */
class AlarmAppPickerDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [AlarmAppPickerDialogFragment] in the fragment manager.
         */
        const val TAG = "alarm_app_picker_dialog"

        const val REQUEST_KEY = "alarm_app_picker_request_key"
        const val RESULT_APP_NAME = "result_app_name"
        const val RESULT_PACKAGE_NAME = "result_package_name"
        private const val KEY_SEARCH_QUERY = "search_query"
        private const val KEY_IS_SEARCH_FOCUSED = "is_search_focused"

        /**
         * Creates a new instance of [AlarmAppPickerDialogFragment] to select an app.
         */
        @JvmStatic
        fun newInstance(): AlarmAppPickerDialogFragment {
            return AlarmAppPickerDialogFragment()
        }

        /**
         * Displays [AlarmAppPickerDialogFragment] with the given `fragment`.
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: AlarmAppPickerDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: AlarmAppPickerDialogBinding? = null

    private var mAdapter: AppListAdapter? = null
    private var mIsSearchFocused = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        if (mBinding != null) {
            outState.putString(KEY_SEARCH_QUERY, mBinding!!.searchView.query.toString())
        }

        outState.putBoolean(KEY_IS_SEARCH_FOCUSED, mIsSearchFocused)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val generalTypeface = ThemeUtils.loadFont(
            SettingsDAO.getGeneralFont(getDefaultSharedPreferences(requireContext()))
        ) ?: Typeface.DEFAULT
        val locale = Utils.getLocaleFromContext(requireContext())

        mBinding = AlarmAppPickerDialogBinding.inflate(layoutInflater)

        mBinding!!.appPickerRecyclerView.layoutManager = LinearLayoutManager(requireContext())

        mAdapter = AppListAdapter(generalTypeface, locale) { appItem: AppItem ->
            val result = Bundle()
            result.putString(RESULT_APP_NAME, appItem.appName)
            result.putString(RESULT_PACKAGE_NAME, appItem.packageName)
            parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
            dismiss()
        }

        mBinding!!.appPickerRecyclerView.adapter = mAdapter

        // Disable the glow effect when scrolling through the app's lists
        mBinding!!.appPickerRecyclerView.setEdgeEffectFactory(object : RecyclerView.EdgeEffectFactory() {
            override fun createEdgeEffect(view: RecyclerView, direction: Int): EdgeEffect {
                return object : EdgeEffect(view.context) {
                    override fun draw(canvas: Canvas): Boolean {
                        return false
                    }
                }
            }
        })

        loadInstalledApps(generalTypeface, savedInstanceState, locale)

        return CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_apps),
            getString(R.string.select_app_title),
            null,
            mBinding!!.root,
            null, null,
            getString(android.R.string.cancel), null,
            null,
            null,
            null,
            CustomDialog.SoftInputMode.NONE
        )
    }

    override fun onDestroyView() {
        mIsSearchFocused = false
        mBinding = null

        super.onDestroyView()
    }

    private fun loadInstalledApps(typeface: Typeface, savedInstanceState: Bundle?, locale: Locale) {
        val viewModel = ViewModelProvider(this).get(AppPickerViewModel::class.java)

        if (viewModel.getCachedAppList() != null) {
            mBinding!!.root.post {
                if (mBinding != null) {
                    mBinding!!.loadingContainer.visibility = GONE
                    mBinding!!.searchView.visibility = VISIBLE
                    mBinding!!.appPickerRecyclerView.visibility = VISIBLE

                    mAdapter!!.setApps(viewModel.getCachedAppList()!!)
                    bindSearchBar(typeface, savedInstanceState)
                }
            }

            return
        }

        mBinding!!.searchView.visibility = GONE
        mBinding!!.appPickerRecyclerView.visibility = GONE

        mBinding!!.loadingAppsText.typeface = typeface

        mBinding!!.loadingContainer.visibility = VISIBLE

        val packageManager = requireContext().packageManager
        val currentPackageName = requireContext().packageName

        AppExecutors.getBackgroundPool().execute {
            // Search only for applications that can be launched by the user
            val intent = Intent(Intent.ACTION_MAIN, null)
            intent.addCategory(Intent.CATEGORY_LAUNCHER)

            val resolveInfos: List<ResolveInfo> = packageManager.queryIntentActivities(intent, 0)
            val appList: MutableList<AppItem> = ArrayList()

            for (info in resolveInfos) {
                // Exclude Clock from the list
                if (info.activityInfo.packageName != currentPackageName) {
                    val appName = info.loadLabel(packageManager).toString()
                    val packageName = info.activityInfo.packageName
                    val icon = info.loadIcon(packageManager)
                    val searchName = Utils.removeSpecialCharacters(appName).lowercase(locale)

                    appList.add(AppItem(appName, packageName, icon, searchName))
                }
            }

            val collator = Collator.getInstance()
            collator.strength = Collator.PRIMARY

            Collections.sort(appList) { a, b -> collator.compare(a.appName, b.appName) }

            AppExecutors.getMainThread().post {
                if (mBinding != null) {
                    viewModel.setCachedAppList(appList)

                    mBinding!!.loadingContainer.visibility = GONE
                    mBinding!!.searchView.visibility = VISIBLE
                    mBinding!!.appPickerRecyclerView.visibility = VISIBLE

                    mAdapter!!.setApps(appList)

                    bindSearchBar(typeface, savedInstanceState)
                }
            }
        }
    }

    private fun bindSearchBar(generalTypeface: Typeface, savedInstanceState: Bundle?) {
        mBinding!!.searchView.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
        mBinding!!.searchView.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        mBinding!!.searchView.background = ThemeUtils.pillBackgroundFromAttr(
            requireContext(), resources.displayMetrics,
            com.google.android.material.R.attr.colorSecondaryContainer
        )

        // Apply custom font to the search text
        val searchText = mBinding!!.searchView.findViewById<TextView>(androidx.appcompat.R.id.search_src_text)
        if (searchText != null) {
            searchText.typeface = generalTypeface

            ThemeUtils.disableAutofill(searchText)
        }

        // Hide the bottom bar of the search field
        val searchPlate = mBinding!!.searchView.findViewById<View>(androidx.appcompat.R.id.search_plate)
        if (searchPlate != null) {
            searchPlate.background = null
        }

        mBinding!!.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                mBinding!!.searchView.clearFocus()
                return true
            }

            override fun onQueryTextChange(query: String): Boolean {
                if (mAdapter != null) {
                    mAdapter!!.filter(query)
                }

                return true
            }
        })

        mBinding!!.searchView.setOnQueryTextFocusChangeListener { view, hasFocus ->
            if (isResumed) {
                mIsSearchFocused = hasFocus
            }

            if (dialog != null) {
                val window = dialog!!.window
                if (window == null) {
                    return@setOnQueryTextFocusChangeListener
                }

                if (hasFocus) {
                    //noinspection deprecation
                    val mode = if (!ThemeUtils.isTablet() && ThemeUtils.isPortrait()) {
                        // For phones in portrait mode, resize the window to keep the dialog buttons visible.
                        WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                    } else {
                        WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN or WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                    }

                    window.setSoftInputMode(mode)
                } else {
                    window.setSoftInputMode(
                        WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN or WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
                }
            }
        }

        if (savedInstanceState != null) {
            val query = savedInstanceState.getString(KEY_SEARCH_QUERY, "")
            mIsSearchFocused = savedInstanceState.getBoolean(KEY_IS_SEARCH_FOCUSED, false)

            mBinding!!.searchView.setQuery(query, false)

            if (mAdapter != null) {
                mAdapter!!.filter(query)
            }

            if (mIsSearchFocused) {
                mBinding!!.searchView.requestFocus()

                mBinding!!.searchView.postDelayed({
                    if (dialog != null) {
                        Utils.showKeyboard(dialog!!.window, mBinding!!.searchView)
                    }
                }, Utils.UI_SETTLE_SHORT_DELAY_MS)
            } else {
                mBinding!!.searchView.clearFocus()
            }
        } else {
            mBinding!!.searchView.post {
                if (mBinding != null && isAdded) {
                    mBinding!!.searchView.clearFocus()
                }
            }
        }
    }

    // ***************************************
    // ** INTERNAL CLASSES FOR THE APP LIST **
    // ***************************************

    class AppPickerViewModel : ViewModel() {
        private var mCachedAppList: List<AppItem>? = null

        fun getCachedAppList(): List<AppItem>? {
            return mCachedAppList
        }

        fun setCachedAppList(cachedAppList: List<AppItem>) {
            mCachedAppList = cachedAppList
        }
    }

    data class AppItem(val appName: String, val packageName: String, val icon: Drawable, val searchName: String)

    private class AppListAdapter(
        generalTypeFace: Typeface,
        locale: Locale,
        listener: OnAppClickListener
    ) : RecyclerView.Adapter<AppListAdapter.AppViewHolder>() {
        private var mAllApps: MutableList<AppItem> = ArrayList()
        private var mFilteredApps: MutableList<AppItem> = ArrayList()
        private val mGeneralTypeface: Typeface = generalTypeFace
        private val mLocale: Locale = locale
        private val mListener: OnAppClickListener = listener

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.alarm_app_list_item, parent, false)
            return AppViewHolder(view, mGeneralTypeface)
        }

        override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
            val app = mFilteredApps[position]

            holder.appNameView.text = app.appName
            holder.appIconView.setImageDrawable(app.icon)
            holder.itemView.setOnClickListener { v -> mListener.onAppClick(app) }
        }

        override fun getItemCount(): Int {
            return mFilteredApps.size
        }

        @SuppressLint("NotifyDataSetChanged")
        fun setApps(apps: List<AppItem>) {
            mAllApps = ArrayList(apps)
            mFilteredApps = ArrayList(apps)

            notifyDataSetChanged()
        }

        @SuppressLint("NotifyDataSetChanged")
        fun filter(query: String) {
            mFilteredApps.clear()

            if (query.trim().isEmpty()) {
                mFilteredApps.addAll(mAllApps)
            } else {
                val cleanedQuery = Utils.removeSpecialCharacters(query).lowercase(mLocale)

                for (app in mAllApps) {
                    if (app.searchName.contains(cleanedQuery)) {
                        mFilteredApps.add(app)
                    }
                }
            }

            notifyDataSetChanged()
        }

        private class AppViewHolder(itemView: View, typeface: Typeface) : RecyclerView.ViewHolder(itemView) {
            val appIconView: ImageView = itemView.findViewById(R.id.app_icon)
            val appNameView: TextView = itemView.findViewById(R.id.app_name)

            init {
                appNameView.typeface = typeface
            }
        }

        fun interface OnAppClickListener {
            fun onAppClick(app: AppItem)
        }
    }
}
