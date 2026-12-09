// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import androidx.core.util.TypedValueCompat.dpToPx
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.TimeZones
import com.anshlabs.clock.databinding.TimeZoneDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.radiobutton.MaterialRadioButton
import java.util.Locale

/**
 * DialogFragment to set the alarm time zone.
 */
class TimeZoneDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [TimeZoneDialogFragment] in the fragment manager.
         */
        const val TAG = "alarm_time_zone_dialog"

        const val REQUEST_KEY = "request_alarm_time_zone"
        const val RESULT_PREF_KEY = "result_pref_key"
        private const val ARG_PREF_KEY = "arg_pref_key"
        const val RESULT_TIMEZONE = "result_time_zone"
        private const val ARG_SELECTED_TIMEZONE = "arg_selected_timezone"

        private const val KEY_SEARCH_QUERY = "search_query"
        private const val KEY_IS_SEARCH_FOCUSED = "is_search_focused"

        /**
         * Creates a new instance of [TimeZoneDialogFragment] for use in the settings screen,
         * allowing the user to choose a time zone.
         *
         * @param key      The shared preference key used to identify the setting.
         * @param timeZone The currently time zone, which will be preselected in the dialog.
         * @return A configured instance of [TimeZoneDialogFragment].
         */
        @JvmStatic
        fun newInstance(key: String, timeZone: String?): TimeZoneDialogFragment {
            val args = Bundle()
            args.putString(ARG_PREF_KEY, key)
            args.putString(ARG_SELECTED_TIMEZONE, if (timeZone == null) "" else timeZone)

            val frag = TimeZoneDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Creates a new instance of [TimeZoneDialogFragment] for use in the alarm editing panel,
         * where the time zone is configured for a specific alarm.
         * @param timeZone The ID of the current time zone (e.g., "America/New_York"), or "" / null for local time.
         */
        @JvmStatic
        fun newInstance(timeZone: String?): TimeZoneDialogFragment {
            val args = Bundle()
            args.putString(ARG_SELECTED_TIMEZONE, if (timeZone == null) "" else timeZone)

            val fragment = TimeZoneDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [TimeZoneDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: TimeZoneDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: TimeZoneDialogBinding? = null

    private var mPrefKey: String? = null
    private var mIsSearchFocused = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putString(ARG_SELECTED_TIMEZONE, getSelectedTimeZone())

        if (mBinding != null) {
            outState.putString(KEY_SEARCH_QUERY, mBinding!!.searchView.query.toString())
        }

        outState.putBoolean(KEY_IS_SEARCH_FOCUSED, mIsSearchFocused)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))
        val isFlagEnabled = SettingsDAO.isCityFlagEnabled(prefs)

        mPrefKey = requireArguments().getString(ARG_PREF_KEY, null)

        var selectedTimeZone = requireArguments().getString(ARG_SELECTED_TIMEZONE, "")
        if (savedInstanceState != null) {
            selectedTimeZone = savedInstanceState.getString(ARG_SELECTED_TIMEZONE, selectedTimeZone)
        }

        mBinding = TimeZoneDialogBinding.inflate(layoutInflater)

        val currentTime = System.currentTimeMillis()
        val timeZones = SettingsDAO.getTimeZones(requireContext(), currentTime, isFlagEnabled)
        val paddingStart = dpToPx(20f, resources.displayMetrics).toInt()
        val minHeight = dpToPx(48f, resources.displayMetrics).toInt()

        populateRadioGroup(timeZones, selectedTimeZone!!, typeface!!, paddingStart, minHeight)

        bindSearchBar(typeface!!, savedInstanceState)

        mBinding!!.listOptions.setOnCheckedChangeListener { group, checkedId ->
            saveAndDismiss(getSelectedTimeZone())
        }

        val isPreference = (mPrefKey != null)

        return CustomDialog.create(
            requireContext(),
            null,
            if (isPreference) null else AppCompatResources.getDrawable(requireContext(), R.drawable.ic_globe_clock),
            getString(if (isPreference) R.string.home_time_zone else R.string.timezone_title),
            null,
            mBinding!!.root,
            null,
            null,
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_default),
            { d, w -> saveAndDismiss("") },
            null,
            CustomDialog.SoftInputMode.NONE
        )
    }

    override fun onDestroyView() {
        mIsSearchFocused = false
        mBinding = null

        super.onDestroyView()
    }

    private fun populateRadioGroup(timeZones: TimeZones, selectedTimeZone: String, typeface: Typeface,
                                   paddingStart: Int, minHeight: Int) {

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)

        var checkedButton: MaterialRadioButton? = null

        for (i in timeZones.timeZoneIds.indices) {
            val tag = timeZones.timeZoneIds[i].toString()
            val name = timeZones.timeZoneNames[i].toString()

            val radioButton = MaterialRadioButton(requireContext())
            radioButton.id = View.generateViewId()
            radioButton.layoutParams = params
            radioButton.text = name
            radioButton.tag = tag
            radioButton.typeface = typeface
            radioButton.setPadding(paddingStart, 0, 0, 0)
            radioButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            radioButton.minHeight = minHeight

            mBinding!!.listOptions.addView(radioButton)

            if (TextUtils.equals(selectedTimeZone, tag)) {
                radioButton.isChecked = true
                // Prevent the RadioButton animation on the currently selected item when the Dialog opens.
                radioButton.jumpDrawablesToCurrentState()
                checkedButton = radioButton
            }
        }

        if (checkedButton != null && mBinding!!.listOptions.parent is NestedScrollView) {
            val scrollView = mBinding!!.listOptions.parent as NestedScrollView
            val finalCheckedButton: View = checkedButton
            scrollView.post {
                val scrollToY = finalCheckedButton.top - (scrollView.height / 3)
                scrollView.scrollTo(0, Math.max(0, scrollToY))
            }
        }
    }

    private fun getSelectedTimeZone(): String {
        if (mBinding == null) {
            return ""
        }

        val checkedId = mBinding!!.listOptions.checkedRadioButtonId

        if (checkedId != -1) {
            val radioButton = mBinding!!.listOptions.findViewById<RadioButton>(checkedId)
            if (radioButton != null && radioButton.tag != null) {
                return radioButton.tag.toString()
            }
        }

        return ""
    }

    private fun bindSearchBar(typeface: Typeface, savedInstanceState: Bundle?) {
        mBinding!!.searchView.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
        mBinding!!.searchView.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        mBinding!!.searchView.background = ThemeUtils.pillBackgroundFromAttr(
            requireContext(), resources.displayMetrics,
            com.google.android.material.R.attr.colorSecondaryContainer
        )

        val searchText = mBinding!!.searchView.findViewById<TextView>(androidx.appcompat.R.id.search_src_text)
        if (searchText != null) {
            searchText.typeface = typeface

            ThemeUtils.disableAutofill(searchText)
        }

        // Hide the bottom bar of the search field
        val searchPlate = mBinding!!.searchView.findViewById<View>(androidx.appcompat.R.id.search_plate)
        if (searchPlate != null) {
            searchPlate.background = null
        }

        mBinding!!.searchView.setOnQueryTextListener(object : androidx.appcompat.widget.SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean {
                mBinding!!.searchView.clearFocus()
                return true
            }

            override fun onQueryTextChange(newText: String): Boolean {
                filterTimeZones(newText)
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

            filterTimeZones(query!!)

            if (mIsSearchFocused) {
                mBinding!!.searchView.requestFocus()

                mBinding!!.searchView.postDelayed({
                    if (dialog != null && mBinding != null && isAdded) {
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

    /**
     * Filters [MaterialRadioButton] by changing their visibility.
     */
    private fun filterTimeZones(query: String) {
        if (mBinding == null) {
            return
        }

        val locale = Utils.getLocaleFromContext(requireContext())
        val lowerCaseQuery = Utils.removeSpecialCharacters(query).lowercase(locale)
        val count = mBinding!!.listOptions.childCount

        for (i in 0 until count) {
            val child = mBinding!!.listOptions.getChildAt(i)

            if (child is MaterialRadioButton) {
                val rawName = child.text.toString()
                val name = Utils.removeSpecialCharacters(rawName).lowercase(locale)

                if (name.contains(lowerCaseQuery)) {
                    child.visibility = View.VISIBLE
                } else {
                    child.visibility = View.GONE
                }
            }
        }
    }

    private fun saveAndDismiss(timeZone: String) {
        val result = Bundle()
        result.putString(RESULT_TIMEZONE, timeZone)

        if (mPrefKey != null) {
            result.putString(RESULT_PREF_KEY, mPrefKey)
        }

        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
        dismiss()
    }
}
