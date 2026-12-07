// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.clock

import android.graphics.Canvas
import android.view.View

import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.uicomponents.ItemTouchHelperContract

/**
 * Custom [androidx.recyclerview.widget.ItemTouchHelper.Callback] for managing drag & drop of city items in a RecyclerView.
 */
class CityItemTouchHelper(contract: ItemTouchHelperContract, showHomeClock: Boolean) : ItemTouchHelper.Callback() {

    private val mContract: ItemTouchHelperContract = contract

    private var mShowHomeClock: Boolean = showHomeClock

    private var dragFrom = RecyclerView.NO_POSITION
    private var dragTo = RecyclerView.NO_POSITION

    override fun getMovementFlags(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder): Int {
        val position = viewHolder.getBindingAdapterPosition()
        val offset = if (mShowHomeClock) 1 else 0

        if (position < offset) {
            return 0
        }

        return makeMovementFlags(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0)
    }

    override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder,
                        target: RecyclerView.ViewHolder): Boolean {

        val from = viewHolder.getBindingAdapterPosition()
        val to = target.getBindingAdapterPosition()
        val offset = if (mShowHomeClock) 1 else 0

        if (from < offset || to < offset) {
            return false
        }

        if (dragFrom == RecyclerView.NO_POSITION) {
            dragFrom = from
        }

        dragTo = to

        mContract.onRowMoved(from, to)

        return true
    }

    override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
    }

    override fun onChildDraw(c: Canvas, recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder,
                             dX: Float, dY: Float, actionState: Int, isCurrentlyActive: Boolean) {

        // Calculation of upper and lower limits for drag
        val position = viewHolder.getBindingAdapterPosition()
        val offset = if (mShowHomeClock) 1 else 0

        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && position >= offset) {
            // Upper limit
            val firstHolder = recyclerView.findViewHolderForAdapterPosition(offset)
            val minY = if (firstHolder != null)
                firstHolder.itemView.getTop().toFloat()
            else
                0f // Fallback

            // Bottom limit
            val lastIndex = if (recyclerView.getAdapter() != null) recyclerView.getAdapter()!!.getItemCount() - 1 else 0
            val lastHolder = recyclerView.findViewHolderForAdapterPosition(lastIndex)
            val maxY = if (lastHolder != null)
                lastHolder.itemView.getBottom().toFloat()
            else
                (recyclerView.getHeight() - recyclerView.getPaddingBottom()).toFloat()

            // Calculation of the projection
            val movingView: View = viewHolder.itemView
            val currentTop = movingView.getTop().toFloat()
            val currentBottom = movingView.getBottom().toFloat()

            val projectedTop = currentTop + dY
            val projectedBottom = currentBottom + dY

            // Adjustment
            var newDY = dY

            if (projectedTop < minY) {
                newDY = minY - currentTop
            } else if (projectedBottom > maxY) {
                newDY = maxY - currentBottom
            }

            super.onChildDraw(c, recyclerView, viewHolder, dX, newDY, actionState, isCurrentlyActive)
        } else {
            super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
        }
    }

    override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
        super.onSelectedChanged(viewHolder, actionState)
        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder != null) {
            mContract.onRowSelected(viewHolder)
        }
    }

    override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
        super.clearView(recyclerView, viewHolder)

        mContract.onRowClear(viewHolder)

        if (dragFrom != RecyclerView.NO_POSITION && dragTo != RecyclerView.NO_POSITION && dragFrom != dragTo) {
            mContract.onRowSaved()
        }

        dragFrom = RecyclerView.NO_POSITION
        dragTo = RecyclerView.NO_POSITION
    }

    fun setShowHomeClock(showHomeClock: Boolean) {
        mShowHomeClock = showHomeClock
    }
}
