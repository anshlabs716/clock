// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.alarms

import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.uicomponents.ItemTouchHelperContract

/**
 * Extended contract for the Alarm ItemTouchHelper.
 *
 * <p>Inherits from {@link ItemTouchHelperContract} and adds specific callbacks
 * for swipe-to-delete actions and state validations tailored to the alarm list behavior.</p>
 */
interface AlarmTouchContract : ItemTouchHelperContract {

    /**
     * Checks whether the drag-and-drop operation is currently allowed.
     *
     * @return `true` if dragging is permitted (e.g., manual sorting is enabled and the clock view is not being touched),
     * `false` otherwise.
     */
    fun canDrag(): Boolean

    /**
     * Checks whether the swipe-to-delete operation is currently allowed.
     *
     * @return `true` if swiping is permitted (e.g., no edit bottom sheets or delay dialogs are currently open),
     * `false` otherwise.
     */
    fun canSwipe(viewHolder: RecyclerView.ViewHolder): Boolean

    /**
     * Called when a ViewHolder has been fully swiped off the screen.
     * This typically triggers the removal of the alarm from the database and the adapter.
     *
     * @param viewHolder The [androidx.recyclerview.widget.RecyclerView.ViewHolder] that was swiped.
     */
    fun onRowSwiped(viewHolder: RecyclerView.ViewHolder)

    /**
     * Called when the user initially moves the item horizontally, starting the swipe animation.
     * This is generally used to trigger UI adjustments, such as smoothly hiding the Floating Action Button (FAB).
     */
    fun onSwipeStarted()

}
