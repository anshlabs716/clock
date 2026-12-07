// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.uicomponents

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue

/**
 * A {@link TextTime} that shrinks its text when it does not fit in the available width.
 */
class AutoSizingTextTime : TextTime {

    private val mTextSizeHelper: TextSizeHelper?

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    constructor(context: Context, attrs: AttributeSet?, defStyle: Int) : super(context, attrs, defStyle) {
        mTextSizeHelper = TextSizeHelper(this)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        mTextSizeHelper!!.onMeasure(widthMeasureSpec, heightMeasureSpec)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onTextChanged(text: CharSequence, start: Int, lengthBefore: Int, lengthAfter: Int) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)
        val textSizeHelper = mTextSizeHelper
        if (textSizeHelper != null) {
            textSizeHelper.onTextChanged(lengthBefore, lengthAfter)
        } else {
            requestLayout()
        }
    }

    override fun requestLayout() {
        if (mTextSizeHelper == null || mTextSizeHelper!!.shouldIgnoreRequestLayout()) {
            super.requestLayout()
        }
    }

    /**
     * Sets the preferred text size. The text is only made smaller than this when it does not fit.
     */
    fun applyUserPreferredTextSizeSp(sizeSp: Float) {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        mTextSizeHelper!!.setMaxTextSize(textSize)
    }
}
