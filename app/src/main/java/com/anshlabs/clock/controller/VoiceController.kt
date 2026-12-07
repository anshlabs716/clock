/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.controller

import android.app.Activity
import android.app.VoiceInteractor
import android.app.VoiceInteractor.AbortVoiceRequest
import android.app.VoiceInteractor.CompleteVoiceRequest
import android.app.VoiceInteractor.Prompt

internal class VoiceController {
    /**
     * If the {@code activity} is currently hosting a voice interaction session, indicate the voice
     * command was processed successfully.
     *
     * @param activity an Activity that may be hosting a voice interaction session
     * @param message  to be spoken to the user to indicate success
     */
    fun notifyVoiceSuccess(activity: Activity, message: String) {
        val voiceInteractor = activity.voiceInteractor
        if (voiceInteractor != null) {
            val prompt = Prompt(message)
            voiceInteractor.submitRequest(CompleteVoiceRequest(prompt, null))
        }
    }

    /**
     * If the {@code activity} is currently hosting a voice interaction session, indicate the voice
     * command failed and must be aborted.
     *
     * @param activity an Activity that may be hosting a voice interaction session
     * @param message  to be spoken to the user to indicate failure
     */
    fun notifyVoiceFailure(activity: Activity, message: String) {
        val voiceInteractor = activity.voiceInteractor
        if (voiceInteractor != null) {
            val prompt = Prompt(message)
            voiceInteractor.submitRequest(AbortVoiceRequest(prompt, null))
        }
    }
}
