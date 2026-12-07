// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.ContentResolver
import android.content.res.ColorStateList
import android.database.Cursor
import android.graphics.Color
import android.os.Bundle
import android.provider.BaseColumns
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.DialogEditTextBinding
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.ClockContract
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

/**
 * DialogFragment to edit, rename or delete the category where the alarm is stored.
 */
class CategoryDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [CategoryDialogFragment] in the fragment manager.
         */
        const val TAG = "category_dialog"

        const val REQUEST_KEY = "category_request_key"
        const val RESULT_CATEGORY_ID = "result_category_id"
        const val RESULT_CATEGORY_NAME = "result_category_name"
        const val RESULT_ACTION = "result_action"

        const val ACTION_SAVE = 1
        const val ACTION_DELETE = 2

        private const val ARG_CATEGORY_ID = "arg_category_id"
        private const val ARG_CATEGORY_NAME = "arg_category_name"

        /**
         * Creates a new instance to create a new category.
         */
        @JvmStatic
        fun newInstance(): CategoryDialogFragment {
            return newInstance(-1, "")
        }

        /**
         * Creates a new instance to rename or delete an existing category.
         */
        @JvmStatic
        fun newInstance(categoryId: Long, categoryName: String): CategoryDialogFragment {
            val args = Bundle()
            args.putLong(ARG_CATEGORY_ID, categoryId)
            args.putString(ARG_CATEGORY_NAME, categoryName)

            val frag = CategoryDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Displays [CategoryDialogFragment] with the given `fragment`.
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: CategoryDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: DialogEditTextBinding? = null

    private var mCategoryId: Long = 0
    private var mOriginalCategoryName = ""
    private var mPositiveButton: Button? = null

    private val mTextWatcher: TextWatcher = TextChangeListener()

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        if (mBinding != null && mBinding!!.edit.text != null) {
            outState.putString(ARG_CATEGORY_NAME, mBinding!!.edit.text.toString())
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val args = requireArguments()
        mCategoryId = args.getLong(ARG_CATEGORY_ID, -1)
        mOriginalCategoryName = args.getString(ARG_CATEGORY_NAME, "")!!

        var currentName = mOriginalCategoryName
        if (savedInstanceState != null) {
            currentName = savedInstanceState.getString(ARG_CATEGORY_NAME, currentName)
        }

        val isEditing = mCategoryId > Alarm.DEFAULT_CATEGORY_ID
        val title: CharSequence = getString(if (isEditing) R.string.rename_category else R.string.create_category)

        mBinding = DialogEditTextBinding.inflate(layoutInflater)

        mBinding!!.edit.setText(currentName)
        mBinding!!.edit.typeface = ThemeUtils.loadFont(
            SettingsDAO.getGeneralFont(getDefaultSharedPreferences(requireContext()))
        )
        mBinding!!.edit.addTextChangedListener(mTextWatcher)
        mBinding!!.edit.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        mBinding!!.edit.selectAll()
        mBinding!!.edit.requestFocus()
        mBinding!!.edit.maxLines = 1
        mBinding!!.edit.setHorizontallyScrolling(true)
        mBinding!!.edit.imeOptions = EditorInfo.IME_ACTION_DONE
        mBinding!!.edit.setOnEditorActionListener { v, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                if (mPositiveButton != null && mPositiveButton!!.isEnabled) {
                    saveCategory()
                    dismiss()
                }

                return@setOnEditorActionListener true
            }

            return@setOnEditorActionListener false
        }

        ThemeUtils.disableAutofill(mBinding!!.edit)

        return CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(
                requireContext(),
                if (isEditing) R.drawable.ic_bookmark_manager else R.drawable.ic_create_new_folder
            ),
            title,
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w -> saveCategory() },
            getString(android.R.string.cancel),
            null,
            if (isEditing) getString(R.string.delete) else null,
            { d, w -> deleteCategory() },
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mPositiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)

                    checkInputState(mBinding!!.edit.text?.toString() ?: "")
                }
            },
            CustomDialog.SoftInputMode.SHOW_KEYBOARD
        )
    }

    override fun onResume() {
        super.onResume()

        mBinding!!.edit.requestFocus()
        mBinding!!.edit.postDelayed({
            if (dialog != null) {
                Utils.showKeyboard(dialog!!.window, mBinding!!.edit)
            }
        }, Utils.UI_SETTLE_SHORT_DELAY_MS)
    }

    override fun onDestroyView() {
        mBinding!!.edit.setOnEditorActionListener(null)
        mBinding!!.edit.removeTextChangedListener(mTextWatcher)

        mBinding = null

        mPositiveButton = null

        super.onDestroyView()
    }

    private fun saveCategory() {
        val name = mBinding!!.edit.text!!.toString().trim()

        if (TextUtils.isEmpty(name) || isNameDuplicateSync(name)) {
            return
        }

        val result = Bundle()
        result.putLong(RESULT_CATEGORY_ID, mCategoryId)
        result.putString(RESULT_CATEGORY_NAME, name)
        result.putInt(RESULT_ACTION, ACTION_SAVE)
        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    private fun deleteCategory() {
        val result = Bundle()
        result.putLong(RESULT_CATEGORY_ID, mCategoryId)
        result.putInt(RESULT_ACTION, ACTION_DELETE)
        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    private fun checkInputState(name: String) {
        val trimmedName = name.trim()

        if (trimmedName.isEmpty()) {
            updateDialogForValidInput()
            if (mPositiveButton != null) {
                mPositiveButton!!.isEnabled = false
            }
            return
        }

        if (trimmedName.equals(mOriginalCategoryName.trim(), ignoreCase = true)) {
            updateDialogForValidInput()
            return
        }

        if (trimmedName.equals(getString(R.string.label_default), ignoreCase = true)) {
            updateDialogForInvalidInput()
            return
        }

        val cr: ContentResolver = requireContext().applicationContext.contentResolver

        AppExecutors.getDiskIO().execute {
            val isDuplicate = doesCategoryExistInDb(cr, trimmedName)

            AppExecutors.getMainThread().post {
                if (mBinding == null || !isAdded) {
                    return@post
                }

                val currentText = mBinding!!.edit.text?.toString()?.trim() ?: ""
                if (!currentText.equals(trimmedName, ignoreCase = true)) {
                    return@post
                }

                if (isDuplicate) {
                    updateDialogForInvalidInput()
                } else {
                    updateDialogForValidInput()
                }
            }
        }
    }

    private fun isNameDuplicateSync(name: String): Boolean {
        if (name.equals(mOriginalCategoryName.trim(), ignoreCase = true)) {
            return false
        }

        if (name.equals(getString(R.string.label_default), ignoreCase = true)) {
            return true
        }

        return doesCategoryExistInDb(requireContext().contentResolver, name)
    }

    private fun doesCategoryExistInDb(cr: ContentResolver, name: String): Boolean {
        try {
            cr.query(
                ClockContract.CategoryColumns.CONTENT_URI,
                arrayOf(BaseColumns._ID),
                ClockContract.CategoryColumns.NAME + " = ? COLLATE NOCASE",
                arrayOf(name),
                null
            ).use { cursor ->
                return cursor != null && cursor.count > 0
            }
        } catch (e: Exception) {
            LogUtils.e(TAG, "Error checking for duplicate category name", e)
            return false
        }
    }

    private fun updateDialogForInvalidInput() {
        if (dialog == null) {
            return
        }

        val alertDialog = dialog as AlertDialog

        val titleText = alertDialog.findViewById<TextView>(R.id.dialog_title)
        if (titleText != null) {
            titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(
                AppCompatResources.getDrawable(requireContext(), R.drawable.ic_error), null, null, null)
            titleText.compoundDrawablePadding = (18 * resources.displayMetrics.density).toInt()

            titleText.text = getString(R.string.category_error)
        }

        val invalidColor = ContextCompat.getColor(requireContext(), R.color.md_theme_error)
        mBinding!!.textInputLayout.setBoxStrokeColor(invalidColor)
        mBinding!!.textInputLayout.setHintTextColor(ColorStateList.valueOf(invalidColor))

        if (mPositiveButton != null) {
            mPositiveButton!!.isEnabled = false
        }
    }

    private fun updateDialogForValidInput() {
        if (dialog == null) {
            return
        }

        val alertDialog = dialog as AlertDialog

        val titleText = alertDialog.findViewById<TextView>(R.id.dialog_title)
        if (titleText != null) {
            val isEditing = mCategoryId > Alarm.DEFAULT_CATEGORY_ID

            titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(
                AppCompatResources.getDrawable(
                    requireContext(),
                    if (isEditing) R.drawable.ic_bookmark_manager else R.drawable.ic_create_new_folder
                ),
                null, null, null)
            titleText.compoundDrawablePadding = (18 * resources.displayMetrics.density).toInt()

            titleText.text = getString(if (isEditing) R.string.rename_category else R.string.create_category)
        }

        val validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK)
        mBinding!!.textInputLayout.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayout.setHintTextColor(ColorStateList.valueOf(validColor))

        if (mPositiveButton != null) {
            mPositiveButton!!.isEnabled = true
        }
    }

    /**
     * A listener that reacts to text changes in the edit field.
     *
     * Enables or disables the default button depending on whether the edit text is empty.
     */
    private inner class TextChangeListener : TextWatcher {
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            val name = s?.toString() ?: ""

            checkInputState(name)
        }

        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

        override fun afterTextChanged(s: Editable?) {
        }
    }
}
