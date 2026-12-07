// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.base

/**
 * Interface for fragments that manage periodic background tasks via Runnable.
 * It allows starting and stopping updates related to the user interface or recurring tasks.
 */
interface RunnableFragment {

    /**
     * Starts the Runnable associated with the fragment.
     * This method is called when the fragment becomes active or visible.
     */
    fun startRunnable()

    /**
     * Stops the Runnable associated with the fragment.
     * This method is called when the fragment becomes inactive or invisible.
     */
    fun stopRunnable()
}
