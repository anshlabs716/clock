// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.ContentResolver
import android.content.Context
import android.content.SharedPreferences
import android.database.Cursor
import android.graphics.Typeface
import android.os.Bundle
import android.provider.BaseColumns
import android.util.TypedValue
import android.view.View
import android.widget.Button
import android.widget.CompoundButton
import android.widget.LinearLayout
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import androidx.core.util.TypedValueCompat.dpToPx
import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.DialogMultiListPreferenceCustomBinding
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.ClockContract
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.checkbox.MaterialCheckBox
import java.util.ArrayList
import java.util.HashSet

/**
 * DialogFragment to choose an alarm category.
 */
class AlarmCategoryDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [AlarmCategoryDialogFragment] in the fragment manager.
         */
        const val TAG = "alarm_category_dialog"

        const val REQUEST_KEY = "request_alarm_category"
        const val RESULT_CATEGORY_IDS = "result_category_ids"

        private const val ARG_SELECTED_CATEGORIES = "arg_selected_categories"

        /**
         * @param categoryIds Array of current alarm category IDs.
         */
        @JvmStatic
        fun newInstance(categoryIds: LongArray): AlarmCategoryDialogFragment {
            val args = Bundle()
            args.putLongArray(ARG_SELECTED_CATEGORIES, categoryIds)

            val fragment = AlarmCategoryDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [AlarmCategoryDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: AlarmCategoryDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: DialogMultiListPreferenceCustomBinding? = null

    private var mSelectedCategoryIds: LongArray? = null
    private var mNeutralButton: Button? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putLongArray(ARG_SELECTED_CATEGORIES, getSelectedCategoryIds())
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        mSelectedCategoryIds = requireArguments().getLongArray(ARG_SELECTED_CATEGORIES)
        if (mSelectedCategoryIds == null) {
            mSelectedCategoryIds = longArrayOf(Alarm.DEFAULT_CATEGORY_ID)
        }

        if (savedInstanceState != null) {
            val savedIds = savedInstanceState.getLongArray(ARG_SELECTED_CATEGORIES)

            if (savedIds != null) {
                mSelectedCategoryIds = savedIds
            }
        }

        mBinding = DialogMultiListPreferenceCustomBinding.inflate(layoutInflater)

        loadCategoriesAndPopulate(typeface!!)

        return CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_folder),
            getString(R.string.label_category),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w -> saveAndDismiss(getSelectedCategoryIds()) },
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_all_categories),
            null,
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mNeutralButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)

                    updateNeutralButtonState()

                    mNeutralButton!!.setOnClickListener { toggleAllCategories() }
                }
            },
            CustomDialog.SoftInputMode.NONE
        )
    }

    override fun onDestroyView() {
        mNeutralButton = null

        mBinding = null

        super.onDestroyView()
    }

    private fun loadCategoriesAndPopulate(typeface: Typeface) {
        val appContext: Context = requireContext().applicationContext
        val cr: ContentResolver = appContext.contentResolver

        AppExecutors.getDiskIO().execute {
            val ids: MutableList<Long> = ArrayList()
            val names: MutableList<String> = ArrayList()

            ids.add(Alarm.DEFAULT_CATEGORY_ID)
            names.add(appContext.getString(R.string.label_default))

            cr.query(
                ClockContract.CategoryColumns.CONTENT_URI,
                arrayOf(BaseColumns._ID, ClockContract.CategoryColumns.NAME),
                null,
                null,
                ClockContract.CategoryColumns.SORT_ORDER + " ASC"
            ).use { cursor ->
                if (cursor != null && cursor.moveToFirst()) {
                    val idIndex = cursor.getColumnIndexOrThrow(BaseColumns._ID)
                    val nameIndex = cursor.getColumnIndexOrThrow(ClockContract.CategoryColumns.NAME)
                    do {
                        ids.add(cursor.getLong(idIndex))
                        names.add(cursor.getString(nameIndex))
                    } while (cursor.moveToNext())
                }
            }

            AppExecutors.getMainThread().post {
                if (mBinding != null && isAdded) {
                    populateCheckBoxes(ids, names, typeface)
                }
            }
        }
    }

    private fun populateCheckBoxes(ids: List<Long>, names: List<String>, typeface: Typeface) {
        val paddingStart = dpToPx(20f, resources.displayMetrics).toInt()
        val minHeight = dpToPx(48f, resources.displayMetrics).toInt()

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)

        var firstCheckedBox: MaterialCheckBox? = null

        val selectedIdsSet: MutableSet<Long> = HashSet()
        for (id in mSelectedCategoryIds!!) {
            selectedIdsSet.add(id)
        }

        val checkListener = CompoundButton.OnCheckedChangeListener { buttonView, isChecked ->
            updateCheckBoxesState()
            updateNeutralButtonState()
        }

        for (i in ids.indices) {
            val categoryId = ids[i]
            val categoryName = names[i]

            val checkBox = MaterialCheckBox(requireContext())
            checkBox.id = View.generateViewId()
            checkBox.layoutParams = params
            checkBox.text = categoryName
            checkBox.tag = categoryId
            checkBox.typeface = typeface
            checkBox.setPadding(paddingStart, 0, 0, 0)
            checkBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            checkBox.minHeight = minHeight

            mBinding!!.multiSelectionListOptions.addView(checkBox)

            if (selectedIdsSet.contains(categoryId)) {
                checkBox.isChecked = true
                // Prevent the CheckBox animation on the currently selected item when the Dialog opens.
                checkBox.jumpDrawablesToCurrentState()

                if (firstCheckedBox == null) {
                    firstCheckedBox = checkBox
                }
            }

            checkBox.setOnCheckedChangeListener(checkListener)
        }

        if (firstCheckedBox != null && mBinding!!.multiSelectionListOptions.parent is NestedScrollView) {
            val scrollView = mBinding!!.multiSelectionListOptions.parent as NestedScrollView
            val finalCheckedBox: View = firstCheckedBox

            scrollView.post {
                val scrollToY = finalCheckedBox.top - (scrollView.height / 3)
                scrollView.scrollTo(0, Math.max(0, scrollToY))
            }
        }

        updateCheckBoxesState()
        updateNeutralButtonState()
    }

    private fun getSelectedCategoryIds(): LongArray {
        if (mBinding == null) {
            return longArrayOf(Alarm.DEFAULT_CATEGORY_ID)
        }

        val checkedIds: MutableList<Long> = ArrayList()

        for (i in 0 until mBinding!!.multiSelectionListOptions.childCount) {
            val child = mBinding!!.multiSelectionListOptions.getChildAt(i)

            if (child is MaterialCheckBox && child.isChecked) {
                val tag = child.tag
                if (tag is Long) {
                    checkedIds.add(tag)
                }
            }
        }

        if (checkedIds.isEmpty()) {
            return longArrayOf(Alarm.DEFAULT_CATEGORY_ID)
        }

        val result = LongArray(checkedIds.size)
        for (i in checkedIds.indices) {
            result[i] = checkedIds[i]
        }

        return result
    }

    private fun toggleAllCategories() {
        if (mBinding == null) {
            return
        }

        var allChecked = true
        for (i in 0 until mBinding!!.multiSelectionListOptions.childCount) {
            val child = mBinding!!.multiSelectionListOptions.getChildAt(i)
            if (child is MaterialCheckBox && !child.isChecked) {
                allChecked = false
                break
            }
        }

        for (i in 0 until mBinding!!.multiSelectionListOptions.childCount) {
            val child = mBinding!!.multiSelectionListOptions.getChildAt(i)
            if (child is MaterialCheckBox) {
                if (allChecked) {
                    val tag = child.tag
                    val isDefault = tag is Long && tag == Alarm.DEFAULT_CATEGORY_ID
                    child.isChecked = isDefault
                } else {
                    child.isChecked = true
                }

                child.jumpDrawablesToCurrentState()
            }
        }
    }

    private fun updateCheckBoxesState() {
        if (mBinding == null) {
            return
        }

        var checkedCount = 0
        val childCount = mBinding!!.multiSelectionListOptions.childCount

        for (i in 0 until childCount) {
            val child = mBinding!!.multiSelectionListOptions.getChildAt(i)
            if (child is MaterialCheckBox && child.isChecked) {
                checkedCount++
            }
        }

        val isOnlyOneChecked = (checkedCount == 1)

        for (i in 0 until childCount) {
            val child = mBinding!!.multiSelectionListOptions.getChildAt(i)
            if (child is MaterialCheckBox) {
                child.isEnabled = !isOnlyOneChecked || !child.isChecked
            }
        }
    }

    private fun updateNeutralButtonState() {
        if (mBinding == null || mNeutralButton == null) {
            return
        }


        var allChecked = true
        for (i in 0 until mBinding!!.multiSelectionListOptions.childCount) {
            val child = mBinding!!.multiSelectionListOptions.getChildAt(i)
            if (child is MaterialCheckBox && !child.isChecked) {
                allChecked = false
                break
            }
        }

        if (allChecked) {
            mNeutralButton!!.setText(R.string.label_default)
        } else {
            mNeutralButton!!.setText(R.string.label_all_categories)
        }
    }

    private fun saveAndDismiss(categoryIds: LongArray) {
        val result = Bundle()
        result.putLongArray(RESULT_CATEGORY_IDS, categoryIds)

        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
        dismiss()
    }
}
