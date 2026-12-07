// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.KeyEvent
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
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.AlarmTaskDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

/**
 * DialogFragment to set the task to perform after dismissing/snoozing the alarm.
 */
class AlarmTaskDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [AlarmTaskDialogFragment] in the fragment manager.
         */
        private const val TAG = "alarm_task_dialog"


        const val REQUEST_KEY = "task_request_key"
        const val RESULT_NAME = "result_name"
        const val RESULT_URL = "result_url"

        private const val ARG_TASK_NAME = "arg_name"
        private const val ARG_TASK_URL = "arg_url"

        /**
         * Creates a new instance of [AlarmTaskDialogFragment] to edit the task of the given alarm.
         *
         * @param alarmTaskName the task name
         * @param alarmTaskUrl the task URL
         */
        @JvmStatic
        fun newInstance(alarmTaskName: String, alarmTaskUrl: String): AlarmTaskDialogFragment {
            val args = Bundle()
            args.putString(ARG_TASK_NAME, alarmTaskName)
            args.putString(ARG_TASK_URL, alarmTaskUrl)

            val frag = AlarmTaskDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Displays [AlarmTaskDialogFragment] with the given `fragment`.
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: AlarmTaskDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    @JvmField
    var mBinding: AlarmTaskDialogBinding? = null

    private var mOkButton: Button? = null

    private val mTextWatcher: TextWatcher = TextChangeListener()

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as the dialog exists, save its state.
        outState.putString(ARG_TASK_NAME, mBinding!!.editName.text!!.toString())
        outState.putString(ARG_TASK_URL, mBinding!!.editUrl.text!!.toString())
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val generalTypeface = ThemeUtils.loadFont(
            SettingsDAO.getGeneralFont(getDefaultSharedPreferences(requireContext()))
        )
        val args = requireArguments()
        var taskName: String? = args.getString(ARG_TASK_NAME)
        var taskUrl: String? = args.getString(ARG_TASK_URL)

        if (savedInstanceState != null) {
            taskName = savedInstanceState.getString(ARG_TASK_NAME, taskName)
            taskUrl = savedInstanceState.getString(ARG_TASK_URL, taskUrl)
        }

        mBinding = AlarmTaskDialogBinding.inflate(layoutInflater)

        mBinding!!.textInputLayoutName.typeface = generalTypeface
        mBinding!!.editName.typeface = generalTypeface
        mBinding!!.textInputLayoutUrl.typeface = generalTypeface
        mBinding!!.editUrl.typeface = generalTypeface

        val urlHelper = mBinding!!.textInputLayoutUrl
            .findViewById<TextView>(com.google.android.material.R.id.textinput_helper_text)
        urlHelper.typeface = generalTypeface

        mBinding!!.selectApp.typeface = generalTypeface

        mBinding!!.editName.setText(taskName)
        mBinding!!.editName.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        mBinding!!.editName.selectAll()
        mBinding!!.editName.requestFocus()
        mBinding!!.editName.maxLines = 2
        mBinding!!.editName.setHorizontallyScrolling(false)
        mBinding!!.editName.imeOptions = EditorInfo.IME_ACTION_NEXT

        mBinding!!.editUrl.setText(taskUrl)
        mBinding!!.editUrl.inputType = InputType.TYPE_CLASS_TEXT
        mBinding!!.editUrl.addTextChangedListener(mTextWatcher)
        mBinding!!.editUrl.maxLines = 10
        mBinding!!.editUrl.setHorizontallyScrolling(false)
        mBinding!!.editUrl.imeOptions = EditorInfo.IME_ACTION_DONE
        mBinding!!.editUrl.setOnEditorActionListener(ImeDoneListener())
        mBinding!!.editUrl.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                mBinding!!.editUrl.selectAll()
            }
        }

        childFragmentManager.setFragmentResultListener(AlarmAppPickerDialogFragment.REQUEST_KEY, this,
            { requestKey, bundle ->
                val appName = bundle.getString(AlarmAppPickerDialogFragment.RESULT_APP_NAME)
                val packageName = bundle.getString(AlarmAppPickerDialogFragment.RESULT_PACKAGE_NAME)

                mBinding!!.editName.setText(appName)

                val url = "app://" + packageName
                mBinding!!.editUrl.setText(url)

                if (mOkButton != null) {
                    mOkButton!!.isEnabled = true
                }
            })

        ThemeUtils.disableAutofill(mBinding!!.editName, mBinding!!.editUrl)

        mBinding!!.selectApp.setOnClickListener { v ->
            AlarmAppPickerDialogFragment.show(childFragmentManager, AlarmAppPickerDialogFragment.newInstance())
        }

        return CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_task),
            getString(R.string.task_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w -> setTask() },
            getString(android.R.string.cancel),
            null,
            getString(R.string.delete),
            { d, w -> applyTask("", "") },
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mOkButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)

                    val url = mBinding!!.editUrl.text?.toString() ?: ""

                    mOkButton!!.isEnabled = !isInvalidInput(url)
                }
            },
            CustomDialog.SoftInputMode.SHOW_KEYBOARD
        )
    }

    override fun onResume() {
        super.onResume()

        mBinding!!.editName.requestFocus()
        mBinding!!.editName.postDelayed({
            if (dialog != null) {
                Utils.showKeyboard(dialog!!.window, mBinding!!.editName)
            }
        }, Utils.UI_SETTLE_SHORT_DELAY_MS)
    }

    override fun onDestroyView() {
        mBinding!!.editUrl.setOnEditorActionListener(null)
        mBinding!!.editUrl.removeTextChangedListener(mTextWatcher)

        mOkButton = null
        mBinding = null

        super.onDestroyView()
    }

    /**
     * Set the task name and the task URL entered by the user.
     */
    private fun setTask() {
        val taskName = mBinding!!.editName.text!!.toString()
        val taskUrl = mBinding!!.editUrl.text!!.toString()

        applyTask(taskName, taskUrl)
    }

    private fun applyTask(name: String, url: String) {
        var trimmedName = name.trim()
        val trimmedUrl = url.trim()

        if (trimmedUrl.isEmpty()) {
            trimmedName = ""
        }

        val result = Bundle()
        result.putString(RESULT_NAME, trimmedName)
        result.putString(RESULT_URL, trimmedUrl)
        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    private fun isInvalidInput(taskUrl: String): Boolean {
        val url = taskUrl.trim()

        if (url.isEmpty()) {
            return false
        }

        return !taskUrl.trim().startsWith("http://")
            && !taskUrl.trim().startsWith("https://")
            && !taskUrl.trim().startsWith("app://")
    }

    /**
     * Update the dialog icon, title, and OK button for invalid entries.
     * The outline color of the edit box and the hint color are also changed.
     */
    private fun updateDialogForInvalidInput() {
        val alertDialog = requireDialog() as AlertDialog

        val titleText = alertDialog.findViewById<TextView>(R.id.dialog_title)
        if (titleText != null) {
            titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(AppCompatResources.getDrawable(
                requireContext(), R.drawable.ic_error), null, null, null)

            titleText.text = getString(R.string.warning)
        }

        val invalidColor = ContextCompat.getColor(requireContext(), R.color.md_theme_error)

        mBinding!!.textInputLayoutUrl.setBoxStrokeColor(invalidColor)
        mBinding!!.textInputLayoutUrl.setHintTextColor(ColorStateList.valueOf(invalidColor))

        if (mOkButton != null) {
            mOkButton!!.isEnabled = false
        }
    }

    /**
     * Update the dialog icon, title, and OK button for valid entries.
     * The outline color of the edit box and the hint color are also changed.
     */
    private fun updateDialogForValidInput() {
        val alertDialog = requireDialog() as AlertDialog

        val titleText = alertDialog.findViewById<TextView>(R.id.dialog_title)
        if (titleText != null) {
            titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(AppCompatResources.getDrawable(
                requireContext(), R.drawable.ic_task), null, null, null)

            titleText.text = getString(R.string.task_title)
        }

        val validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK)

        mBinding!!.textInputLayoutUrl.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayoutUrl.setHintTextColor(ColorStateList.valueOf(validColor))

        if (mOkButton != null) {
            mOkButton!!.isEnabled = true
        }
    }

    /**
     * A listener that reacts to text changes in the url field.
     *
     *
     * Enables or disables the default button depending on whether the typed URL is valid.
     */
    private inner class TextChangeListener : TextWatcher {

        override fun onTextChanged(charSequence: CharSequence?, start: Int, before: Int, count: Int) {
            val taskUrl = mBinding!!.editUrl.text?.toString() ?: ""

            if (isInvalidInput(taskUrl)) {
                updateDialogForInvalidInput()
                return
            }

            updateDialogForValidInput()
        }

        override fun beforeTextChanged(charSequence: CharSequence?, start: Int, count: Int, after: Int) {
        }

        override fun afterTextChanged(editable: Editable?) {
        }
    }

    /**
     * Handles completing the new alarm task from the IME keyboard.
     */
    private inner class ImeDoneListener : TextView.OnEditorActionListener {

        override fun onEditorAction(v: TextView, actionId: Int, event: KeyEvent?): Boolean {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val taskUrl = mBinding!!.editUrl.text!!.toString()

                if (isInvalidInput(taskUrl)) {
                    updateDialogForInvalidInput()
                } else {
                    setTask()
                    dismiss()
                }

                return true
            }

            return false
        }
    }
}
