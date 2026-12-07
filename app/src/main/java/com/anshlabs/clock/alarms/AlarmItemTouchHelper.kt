// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.alarms

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.text.TextPaint
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration

import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.R
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

/**
 * Custom {@link androidx.recyclerview.widget.ItemTouchHelper.Callback} for managing drag-and-drop and swipe-to-delete of alarm items
 * in a RecyclerView.
 *
 * <p>This implementation allows manual reordering of alarms via drag gestures,
 * but disables dragging when the user initiates a touch event on the digital clock view to prevent interaction conflicts.</p>
 *
 * <p>Drag and swipe directions are dynamically enabled or disabled based on user preferences,
 * device orientation (tablet/phone, portrait/landscape), and the current UI state (e.g., if a dialog is currently open).</p>
 */
class AlarmItemTouchHelper(context: Context, contract: AlarmTouchContract, recyclerView: RecyclerView,
                           fonts: UiConfig.Fonts, screen: UiConfig.Screen, haptics: UiConfig.Haptics) :
    ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, ItemTouchHelper.END) {

    private val mContract: AlarmTouchContract = contract
    private val mScreen: UiConfig.Screen = screen
    private val mHaptics: UiConfig.Haptics = haptics
    private val mTouchSlop: Int = ViewConfiguration.get(context).scaledTouchSlop
    internal var dragFrom = RecyclerView.NO_POSITION
    internal var dragTo = RecyclerView.NO_POSITION
    private val mClipBounds = Rect()
    private val mLargeRadius: Float = dpToPx(18f, screen.metrics)
    private val mSmallRadius: Float = dpToPx(4f, screen.metrics)
    private val mDeleteIconHorizontalMargin: Int = dpToPx(16f, screen.metrics).toInt()
    private val mDeleteText: String = context.getString(R.string.delete)

    private val mSwipeBackground: GradientDrawable
    private val mDeleteIcon: Drawable?
    internal var mDeleteIconSize = 0
    private val mDeleteTextPaint: TextPaint
    private val mTopRadii: FloatArray
    private val mBottomRadii: FloatArray
    private val mDeleteIconHalfSize: Int
    private val mTextHorizontalOffset: Int
    private val mTextVerticalOffset: Float
    private var mStartX = 0f
    private var mStartY = 0f
    private var mIsSwiping = false
    private var mIsAlarmDeleted = false
    private var mIsTouchingItem = false
    private var mIsTouchingClock = false

    init {
        mSwipeBackground = GradientDrawable()
        mSwipeBackground.setColor(ContextCompat.getColor(context, R.color.colorAlert))

        mDeleteIcon = AppCompatResources.getDrawable(context, R.drawable.ic_delete)
        if (mDeleteIcon != null) {
            DrawableCompat.setTint(mDeleteIcon, MaterialColors.getColor(
                context, com.google.android.material.R.attr.colorOnError, Color.BLACK))
            mDeleteIconSize = mDeleteIcon.intrinsicHeight
        }

        mDeleteTextPaint = TextPaint()
        mDeleteTextPaint.isAntiAlias = true
        mDeleteTextPaint.textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, screen.metrics)
        mDeleteTextPaint.color = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnError, Color.BLACK)
        mDeleteTextPaint.typeface = fonts.bold
        mDeleteTextPaint.textAlign = if (screen.isRtl) Paint.Align.RIGHT else Paint.Align.LEFT

        mTopRadii = floatArrayOf(
            mLargeRadius, mLargeRadius, mLargeRadius, mLargeRadius,
            mSmallRadius, mSmallRadius, mSmallRadius, mSmallRadius)

        mBottomRadii = floatArrayOf(
            mSmallRadius, mSmallRadius, mSmallRadius, mSmallRadius,
            mLargeRadius, mLargeRadius, mLargeRadius, mLargeRadius)

        mDeleteIconHalfSize = mDeleteIconSize / 2
        mTextHorizontalOffset = (1.5 * mDeleteIconHorizontalMargin + mDeleteIconSize).toInt()

        mTextVerticalOffset = (mDeleteTextPaint.textSize - mDeleteTextPaint.fontMetrics.descent) / 2

        recyclerView.addOnItemTouchListener(object : RecyclerView.OnItemTouchListener {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                // If the BottomSheet is opening, block the ViewPager from sliding.
                if (SystemClock.elapsedRealtime() - AlarmItemViewHolder.getLastClickTime() < Utils.MIN_CLICK_INTERVAL) {
                    if (rv.parent != null) {
                        rv.parent.requestDisallowInterceptTouchEvent(true)
                    }

                    return true
                }

                when (e.action) {
                    // Prevent the alarm from dragging if the alarm time is long-pressed.
                    MotionEvent.ACTION_DOWN -> {
                        val child = rv.findChildViewUnder(e.x, e.y)

                        mIsTouchingItem = child != null

                        if (child != null) {
                            if (rv.parent != null) {
                                rv.parent.requestDisallowInterceptTouchEvent(true)
                            }

                            val holder = rv.getChildViewHolder(child)

                            if (holder is AlarmItemViewHolder) {
                                val digitalClock: View = holder.mBinding.digitalClock

                                if (digitalClock.visibility == View.VISIBLE) {
                                    val loc = IntArray(2)
                                    digitalClock.getLocationOnScreen(loc)
                                    val x = e.rawX
                                    val y = e.rawY

                                    mIsTouchingClock = x >= loc[0] && x <= loc[0] + digitalClock.width &&
                                        y >= loc[1] && y <= loc[1] + digitalClock.height
                                } else {
                                    mIsTouchingClock = false
                                }
                            }
                        } else {
                            mIsTouchingClock = false
                        }

                        mStartX = e.x
                        mStartY = e.y
                    }

                    // Disable swiping right (or left in RTL view) on the ViewPager when touching an alarm item so that
                    // this gesture is used only to delete alarms.
                    MotionEvent.ACTION_MOVE -> {
                        if (!mIsTouchingItem) {
                            return false
                        }

                        val dx = e.x - mStartX
                        val dy = Math.abs(e.y - mStartY)
                        val isSwipeToDeleteDirection = if (screen.isRtl) dx < 0 else dx > 0

                        if (rv.parent != null) {
                            if (mIsTouchingClock) {
                                // Disable ViewPager swiping when long-pressing the alarm time.
                                rv.parent.requestDisallowInterceptTouchEvent(true)
                            } else if (isSwipeToDeleteDirection) {
                                // Confirm that the ViewPager is blocked if the user swipes in the correct direction to delete an alarm.
                                rv.parent.requestDisallowInterceptTouchEvent(true)
                            } else if (Math.abs(dx) > dy && Math.abs(dx) > mTouchSlop) {
                                // The user intentionally swiped in the opposite direction for a distance greater
                                // than the official Android TouchSlop.
                                rv.parent.requestDisallowInterceptTouchEvent(false)
                            }
                        }
                    }

                    // Let the ViewPager handle scrolling when the screen is released.
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (rv.parent != null) {
                            rv.parent.requestDisallowInterceptTouchEvent(false)
                        }

                        mIsTouchingItem = false
                    }
                }

                return false
            }

            override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) {
            }

            override fun onRequestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
            }
        })
    }

    override fun getSwipeThreshold(viewHolder: RecyclerView.ViewHolder): Float {
        val itemView = viewHolder.itemView

        val parent = itemView.parent
        if (parent is RecyclerView) {
            // The width ratio between the alarm card and the full grid.
            val widthRatio = itemView.width.toFloat() / parent.width

            // Returns 50% of the alarm card width.
            return 0.5f * widthRatio
        }

        // Fallback value
        return 0.5f
    }

    override fun getDragDirs(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder): Int {
        return if (!mContract.canDrag() || mIsTouchingClock) {
            0
        } else if (mScreen.isTablet || mScreen.isLandscape) {
            ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.START or ItemTouchHelper.END
        } else {
            super.getDragDirs(recyclerView, viewHolder)
        }
    }

    override fun getSwipeDirs(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder): Int {
        if (!mContract.canSwipe(viewHolder)) {
            return 0
        }
        return super.getSwipeDirs(recyclerView, viewHolder)
    }

    override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder,
                        target: RecyclerView.ViewHolder): Boolean {

        val fromPosition = viewHolder.bindingAdapterPosition
        val toPosition = target.bindingAdapterPosition

        if (dragFrom == RecyclerView.NO_POSITION) {
            dragFrom = fromPosition
        }

        dragTo = toPosition

        mContract.onRowMoved(fromPosition, toPosition)
        return true
    }

    override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
        mIsAlarmDeleted = true

        if (mHaptics.isVibrationsEnabled) {
            Utils.performHapticFeedback(viewHolder.itemView, true, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
        }

        mContract.onRowSwiped(viewHolder)
    }

    override fun onChildDraw(c: Canvas, recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder,
                             dX: Float, dY: Float, actionState: Int, isCurrentlyActive: Boolean) {

        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
            super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
            return
        }

        val itemView = viewHolder.itemView
        val width = itemView.width
        val height = itemView.height

        if (dX == 0f) {
            itemView.clipBounds = null
            return
        }

        // Notify the Fragment that a swipe is starting (to hide the FAB)
        if (!mIsSwiping) {
            mIsSwiping = true
            mContract.onSwipeStarted()
        }

        c.save()

        val itemTop = itemView.top
        val itemBottom = itemView.bottom
        val itemLeft = itemView.left
        val itemRight = itemView.right

        if (dX > 0) {
            mClipBounds.set(dX.toInt(), 0, width, height)
        } else {
            mClipBounds.set(0, 0, width + dX.toInt(), height)
        }
        itemView.clipBounds = mClipBounds

        val alarmHolder = viewHolder as AlarmItemViewHolder
        val position = alarmHolder.mItemPosition
        val totalCount = alarmHolder.mTotalCount

        // Radius setting
        if (totalCount <= 1) {
            mSwipeBackground.cornerRadius = mLargeRadius
        } else if (position == 0) {
            mSwipeBackground.cornerRadii = mTopRadii
        } else if (position == totalCount - 1) {
            mSwipeBackground.cornerRadii = mBottomRadii
        } else {
            mSwipeBackground.cornerRadius = mSmallRadius
        }

        mSwipeBackground.setBounds(itemLeft, itemTop, itemRight, itemBottom)

        val topIcon = itemTop + ((itemBottom - itemTop) / 2 - mDeleteIconHalfSize)
        val textMarginTop = (itemTop + ((itemBottom - itemTop) / 2.0) + mTextVerticalOffset).toInt()

        // Drawing according to the swipe direction
        if (dX > 0) {
            // Swipe right
            val rightEdge = Math.min(itemLeft + dX.toInt(), itemRight)
            c.clipRect(itemLeft, itemTop, rightEdge, itemBottom)
            mSwipeBackground.draw(c)

            // Icon
            if (dX > mDeleteIconHorizontalMargin && mDeleteIcon != null) {
                mDeleteIcon.setBounds(
                    itemLeft + mDeleteIconHorizontalMargin,
                    topIcon,
                    itemLeft + mDeleteIconHorizontalMargin + mDeleteIconSize,
                    topIcon + mDeleteIconSize
                )
                mDeleteIcon.draw(c)
            }

            // Text
            if (dX > mTextHorizontalOffset) {
                c.drawText(mDeleteText, (itemLeft + mTextHorizontalOffset).toFloat(), textMarginTop.toFloat(), mDeleteTextPaint)
            }
        } else {
            // Swipe left (for RTL)
            val leftEdge = Math.max(itemRight + dX.toInt(), itemLeft)
            c.clipRect(leftEdge, itemTop, itemRight, itemBottom)
            mSwipeBackground.draw(c)

            // Icon
            if (-dX > mDeleteIconHorizontalMargin && mDeleteIcon != null) {
                mDeleteIcon.setBounds(
                    itemRight - mDeleteIconHorizontalMargin - mDeleteIconSize,
                    topIcon,
                    itemRight - mDeleteIconHorizontalMargin,
                    topIcon + mDeleteIconSize
                )
                mDeleteIcon.draw(c)
            }

            // Text
            if (-dX > mTextHorizontalOffset) {
                c.drawText(mDeleteText, (itemRight - mTextHorizontalOffset).toFloat(), textMarginTop.toFloat(), mDeleteTextPaint)
            }
        }

        c.restore()
    }

    override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
        super.onSelectedChanged(viewHolder, actionState)

        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder != null) {
            mContract.onRowSelected(viewHolder)
        }
    }

    override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
        super.clearView(recyclerView, viewHolder)
        viewHolder.itemView.clipBounds = null

        if (mIsSwiping) {
            if (!mIsAlarmDeleted && mHaptics.isVibrationsEnabled) {
                Utils.performHapticFeedback(viewHolder.itemView, true, HapticFeedbackConstantsCompat.CLOCK_TICK)
            }

            mIsSwiping = false
            mIsAlarmDeleted = false
        }

        mContract.onRowClear(viewHolder)

        if (dragFrom != RecyclerView.NO_POSITION && dragTo != RecyclerView.NO_POSITION && dragFrom != dragTo) {
            mContract.onRowSaved()
        }

        dragFrom = RecyclerView.NO_POSITION
        dragTo = RecyclerView.NO_POSITION
    }
}
