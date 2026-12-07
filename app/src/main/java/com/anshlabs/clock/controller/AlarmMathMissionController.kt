// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.controller

import android.annotation.SuppressLint
import android.content.Context
import android.content.DialogInterface
import android.graphics.Typeface
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.ActionMode
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.View.INVISIBLE
import android.view.View.VISIBLE
import android.view.WindowManager
import android.widget.EditText
import android.widget.GridLayout
import android.widget.TextView

import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.util.TypedValueCompat.dpToPx

import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.AlarmActivity
import com.anshlabs.clock.alarms.AlarmMathChallenge
import com.anshlabs.clock.databinding.AlarmMathChallengeDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.button.MaterialButton
import com.google.android.material.shape.ShapeAppearanceModel

import java.util.Random

class AlarmMathMissionController(
    context: Context,
    generalBoldTypeface: Typeface,
    displayMetrics: DisplayMetrics,
    isVibrationEnabled: Boolean,
    callback: Callback
) {
    private val mContext: Context = context
    private val mCallback: Callback = callback
    private val mGeneralBoldTypeface: Typeface = generalBoldTypeface
    private val mDisplayMetrics: DisplayMetrics = displayMetrics
    private val mIsVibrationEnabled: Boolean = isVibrationEnabled
    private var mCurrentDialog: AlertDialog? = null

    @SuppressLint("ClickableViewAccessibility")
    fun requestMissionAction(action: Int, mathHardnessLevel: String, random: Random) {
        if (mCurrentDialog != null && mCurrentDialog!!.isShowing) {
            return
        }

        val activeChallenge = arrayOf(AlarmMathChallenge.create(mathHardnessLevel, random))

        val binding = AlarmMathChallengeDialogBinding.inflate(LayoutInflater.from(mContext))

        binding.mathChallengeTitle.typeface = mGeneralBoldTypeface
        binding.mathChallengeTitle.text = mContext.getString(
            if (action == AlarmActivity.MISSION_ACTION_SNOOZE) R.string.math_challenge_title_snooze
            else R.string.math_challenge_title_dismiss)

        binding.mathChallengeText.typeface = mGeneralBoldTypeface
        binding.mathChallengeText.text = mContext.getString(
            R.string.math_challenge_prompt, activeChallenge[0].left, activeChallenge[0].right
        )

        binding.answerInputLayout.typeface = mGeneralBoldTypeface
        binding.answerInput.typeface = mGeneralBoldTypeface
        binding.answerInput.setShowSoftInputOnFocus(false)
        binding.answerInput.isLongClickable = false
        binding.answerInput.requestFocus()

        // Select all text when double-tapping
        val gestureDetector = GestureDetector(mContext, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTapEvent(e: MotionEvent): Boolean {
                if (e.action == MotionEvent.ACTION_UP) {
                    if (!TextUtils.isEmpty(binding.answerInput.text)) {
                        binding.answerInput.selectAll()
                    }
                }

                return true
            }
        })

        binding.answerInput.setOnTouchListener { v, event -> gestureDetector.onTouchEvent(event) }

        // Block the display of the system menu (Copy, Paste, Autofill)
        val noPopupCallback: ActionMode.Callback = object : ActionMode.Callback {
            override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
                menu.clear()
                return false
            }

            override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
                menu.clear()
                return false
            }

            override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
                return false
            }

            override fun onDestroyActionMode(mode: ActionMode) {}
        }

        binding.answerInput.customSelectionActionModeCallback = noPopupCallback
        binding.answerInput.customInsertionActionModeCallback = noPopupCallback

        if (SdkUtils.isAtLeastAndroid8()) {
            binding.answerInput.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }

        binding.mathChallengeError.visibility = INVISIBLE
        binding.mathChallengeError.setTypeface(mGeneralBoldTypeface, Typeface.BOLD)

        buildKeypad(binding)

        mCurrentDialog = CustomDialog.create(
            mContext,
            null,
            null,
            null,
            null,
            binding.root,
            mContext.getString(android.R.string.ok),
            null,
            mContext.getString(android.R.string.cancel),
            DialogInterface.OnClickListener { d, w ->
                mCurrentDialog = null
                mCallback.onMissionCancelled()
            },
            mContext.getString(R.string.math_challenge_new_problem),
            null,
            CustomDialog.OnDialogReady { alertDialog ->
                alertDialog.setCancelable(false)

                if (alertDialog.window != null) {
                    alertDialog.window!!.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
                }

                alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { v ->
                    validateAnswer(binding.answerInput, activeChallenge[0], binding.mathChallengeError, alertDialog, action)
                }

                alertDialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { v ->
                    activeChallenge[0] = AlarmMathChallenge.create(mathHardnessLevel, random)

                    binding.mathChallengeText.text = mContext.getString(
                        R.string.math_challenge_prompt,
                        activeChallenge[0].left, activeChallenge[0].right)

                    binding.answerInput.setText("")
                    binding.mathChallengeError.visibility = INVISIBLE

                    binding.answerInput.requestFocus()
                }
            },
            CustomDialog.SoftInputMode.NONE
        )

        mCurrentDialog!!.show()
    }

    private fun buildKeypad(binding: AlarmMathChallengeDialogBinding) {
        val keypad = binding.mathChallengeKeypad
        keypad.removeAllViews()

        // 1 2 3
        // 4 5 6
        // 7 8 9
        // C 0 ⌫
        val keys = arrayOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "CLEAR", "0", "DELETE")

        var clearButton: MaterialButton? = null
        var deleteButton: MaterialButton? = null

        for (key in keys) {
            val button = MaterialButton(mContext, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)

            button.setStrokeColorResource(R.color.icon_tint)
            button.setIconTintResource(R.color.icon_tint)
            button.setTextColor(ContextCompat.getColorStateList(mContext, R.color.icon_tint))
            button.typeface = mGeneralBoldTypeface
            button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            button.insetTop = 0
            button.insetBottom = 0
            button.shapeAppearanceModel = ROUND_KEY_SHAPE

            when (key) {
                "CLEAR" -> {
                    clearButton = button

                    button.icon = ContextCompat.getDrawable(mContext, R.drawable.ic_clear)
                    button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START)
                    button.iconPadding = 0
                    button.iconSize = dpToPx(32f, mDisplayMetrics).toInt()
                    button.contentDescription = mContext.getString(R.string.delete)
                    button.isEnabled = false
                    button.setOnClickListener { v ->
                        Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstants.CLOCK_TICK)
                        binding.answerInput.setText("")
                    }
                }

                "DELETE" -> {
                    deleteButton = button

                    button.icon = ContextCompat.getDrawable(mContext, R.drawable.ic_backspace)
                    button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START)
                    button.iconPadding = 0
                    button.iconSize = dpToPx(32f, mDisplayMetrics).toInt()
                    button.contentDescription = mContext.getString(R.string.delete)
                    button.isEnabled = false
                    button.setOnClickListener { v ->
                        Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstants.CLOCK_TICK)

                        val text = binding.answerInput.text
                        if (!TextUtils.isEmpty(text)) {
                            val start = binding.answerInput.selectionStart
                            val end = binding.answerInput.selectionEnd

                            if (start >= 0 && end >= 0) {
                                val realStart = Math.min(start, end)
                                val realEnd = Math.max(start, end)

                                if (realStart != realEnd) {
                                    text!!.delete(realStart, realEnd)
                                } else if (realStart > 0) {

                                    text!!.delete(realStart - 1, realStart)
                                }
                            } else {
                                text!!.delete(text.length - 1, text.length)
                            }
                        }
                    }
                }

                else -> {
                    button.text = key
                    button.setOnClickListener { v ->
                        Utils.performHapticFeedback(v, mIsVibrationEnabled, HapticFeedbackConstants.CLOCK_TICK)

                        val start = binding.answerInput.selectionStart
                        val end = binding.answerInput.selectionEnd
                        val text = binding.answerInput.text

                        if (text != null && start >= 0 && end >= 0) {
                            val realStart = Math.min(start, end)
                            val realEnd = Math.max(start, end)

                            text.replace(realStart, realEnd, key)
                            binding.answerInput.setSelection(realStart + key.length)
                        } else {
                            binding.answerInput.append(key)
                        }
                    }
                }
            }

            val margin = dpToPx(4f, mDisplayMetrics).toInt()
            val height = dpToPx(56f, mDisplayMetrics).toInt()

            val params = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED),
                GridLayout.spec(GridLayout.UNDEFINED, 1f))

            params.width = 0
            params.height = height
            params.setMargins(margin, margin, margin, margin)

            keypad.addView(button, params)
        }

        if (clearButton != null && deleteButton != null) {
            val finalClearBtn = clearButton!!
            val finalDeleteBtn = deleteButton!!

            binding.answerInput.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {}

                override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
                    if (binding.mathChallengeError.visibility != INVISIBLE) {
                        binding.mathChallengeError.visibility = INVISIBLE
                    }
                }

                override fun afterTextChanged(s: Editable) {
                    val hasText = !TextUtils.isEmpty(s)

                    finalClearBtn.isEnabled = hasText
                    finalDeleteBtn.isEnabled = hasText

                    if (hasText) {
                        val lastDigit = s[s.length - 1]
                        finalDeleteBtn.contentDescription =
                            mContext.getString(R.string.timer_descriptive_delete, lastDigit.toString())

                        finalClearBtn.contentDescription = mContext.getString(R.string.delete)
                    } else {
                        finalDeleteBtn.contentDescription = mContext.getString(R.string.delete)
                        finalClearBtn.contentDescription = mContext.getString(R.string.delete)
                    }
                }
            })
        }
    }

    private fun validateAnswer(
        answerInput: EditText, challenge: AlarmMathChallenge, mathChallengeError: TextView,
        dialog: AlertDialog, action: Int
    ) {

        val answerText = if (answerInput.text == null) "" else answerInput.text.toString().trim()

        if (!challenge.matches(answerText)) {
            mathChallengeError.visibility = VISIBLE
        } else {
            dialog.dismiss()
            mCurrentDialog = null
            mCallback.onMissionResolved(action)
        }
    }

    interface Callback {
        fun onMissionResolved(action: Int)
        fun onMissionCancelled()
    }

    companion object {
        /**
         * Fully round keypad keys, without a separate pressed shape.
         */
        private val ROUND_KEY_SHAPE = ShapeAppearanceModel.builder()
            .setAllCornerSizes(ShapeAppearanceModel.PILL).build()
    }
}
