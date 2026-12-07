// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.uicomponents

import androidx.recyclerview.widget.RecyclerView

/**
 * Interface to listen for move and state change events from an {@link androidx.recyclerview.widget.ItemTouchHelper.Callback}.
 *
 * <p>This contract allows the ItemTouchHelper to notify the adapter of drag-and-drop actions without being tightly coupled
 * to a specific adapter implementation.</p>
 */
interface ItemTouchHelperContract {

    /**
     * Called when an item is moved.
     */
    fun onRowMoved(fromPosition: Int, toPosition: Int)

    /**
     * Called when the item is released.
     */
    fun onRowSelected(myViewHolder: RecyclerView.ViewHolder)

    /**
     * Called to remove visual effects.
     */
    fun onRowClear(myViewHolder: RecyclerView.ViewHolder)

    /**
     * Called to save the list.
     */
    fun onRowSaved()
}
