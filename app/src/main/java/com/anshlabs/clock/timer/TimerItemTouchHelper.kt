// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.timer

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View

import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.uicomponents.ItemTouchHelperContract
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.Utils

/**
 * Custom [androidx.recyclerview.widget.ItemTouchHelper.Callback] for managing drag & drop of timer items in a RecyclerView.
 *
 *
 * This implementation allows manual reordering of timers via drag gestures,
 * but disables dragging when the user initiates a touch event on the `+ 1:00` button.
 *
 *
 * Drag directions are enabled or disabled based on user preferences and device orientation,
 * ensuring consistent UX whether on tablets, phones, portrait or landscape modes.
 */
class TimerItemTouchHelper(contract: ItemTouchHelperContract, recyclerView: RecyclerView,
                           screen: UiConfig.Screen, isManualSorting: Boolean) : ItemTouchHelper.Callback() {

    private val mContract: ItemTouchHelperContract = contract
    private val mScreen: UiConfig.Screen = screen
    private var mIsTimerTimeActivated = false
    private var dragFrom = RecyclerView.NO_POSITION
    private var dragTo = RecyclerView.NO_POSITION
    private var mIsManualSorting: Boolean = isManualSorting

    init {
        // Prevent the timer from dragging if the "Add minute" button is long-pressed
        recyclerView.addOnItemTouchListener(object : RecyclerView.OnItemTouchListener {
            override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                if (SystemClock.elapsedRealtime() - TimerViewHolder.getLastClickTime() < Utils.MIN_CLICK_INTERVAL) {
                    if (rv.parent != null) {
                        rv.parent.requestDisallowInterceptTouchEvent(true)
                    }

                    return true
                }

                if (e.action == MotionEvent.ACTION_DOWN) {
                    val child = rv.findChildViewUnder(e.x, e.y)
                    if (child != null) {
                        val holder = rv.getChildViewHolder(child)

                        if (holder is TimerViewHolder) {
                            val circle = holder.circleContainer
                            val timerTimeText = holder.timerTimeText

                            if (circle != null && circle.visibility == View.VISIBLE) {
                                val loc = IntArray(2)
                                circle.getLocationOnScreen(loc)
                                val x = e.rawX
                                val y = e.rawY

                                mIsTimerTimeActivated = x >= loc[0] && x <= loc[0] + circle.width &&
                                    y >= loc[1] && y <= loc[1] + circle.height
                            } else {
                                val loc = IntArray(2)
                                timerTimeText.getLocationOnScreen(loc)
                                val x = e.rawX
                                val y = e.rawY

                                mIsTimerTimeActivated = x >= loc[0] && x <= loc[0] + timerTimeText.width &&
                                    y >= loc[1] && y <= loc[1] + timerTimeText.height
                            }
                        }
                    } else {
                        mIsTimerTimeActivated = false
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

    override fun getMovementFlags(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder): Int {
        if (!mIsManualSorting) {
            return 0
        }

        val dragFlags: Int = if (mScreen.isTablet) {
            ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.START or ItemTouchHelper.END
        } else if (mScreen.isLandscape) {
            ItemTouchHelper.START or ItemTouchHelper.END
        } else {
            ItemTouchHelper.UP or ItemTouchHelper.DOWN
        }

        return makeMovementFlags(dragFlags, 0)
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
    }

    override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
        super.onSelectedChanged(viewHolder, actionState)

        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder != null) {
            mContract.onRowSelected(viewHolder)

            // Maintain timer text color when it's dragging.
            if (mIsTimerTimeActivated && viewHolder is TimerViewHolder) {
                if (viewHolder.timerTimeText != null) {
                    viewHolder.timerTimeText.isActivated = true
                }
            }
        }
    }

    override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
        super.clearView(recyclerView, viewHolder)

        mContract.onRowClear(viewHolder)

        // Clear timer text color when the drag is complete.
        if (viewHolder is TimerViewHolder) {
            if (viewHolder.timerTimeText != null) {
                viewHolder.timerTimeText.isActivated = false
            }
        }

        mIsTimerTimeActivated = false

        if (dragFrom != RecyclerView.NO_POSITION && dragTo != RecyclerView.NO_POSITION && dragFrom != dragTo) {
            mContract.onRowSaved()
        }

        dragFrom = RecyclerView.NO_POSITION
        dragTo = RecyclerView.NO_POSITION
    }

    fun setManualSorting(isManualSorting: Boolean) {
        mIsManualSorting = isManualSorting
    }
}
