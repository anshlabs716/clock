// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.alarms

import com.anshlabs.clock.settings.PreferencesDefaultValues

import java.util.Random

data class AlarmMathChallenge(val left: Int, val right: Int) {

    // Preserve the record component accessors for Java callers.
    fun left(): Int {
        return left
    }

    fun right(): Int {
        return right
    }

    fun expected(): Int {
        return left + right
    }

    fun matches(answer: String?): Boolean {
        val normalizedAnswer = if (answer == null) "" else answer.trim()

        try {
            return Integer.parseInt(normalizedAnswer) == expected()
        } catch (ignored: NumberFormatException) {
            return false
        }
    }

    companion object {
        @JvmStatic
        fun create(hardness: String, random: Random): AlarmMathChallenge {
            val min: Int
            val range: Int

            when (hardness) {
                PreferencesDefaultValues.MATH_HARDNESS_LEVEL_EASY -> {
                    min = 1
                    range = 20
                }

                PreferencesDefaultValues.MATH_HARDNESS_LEVEL_NORMAL -> {
                    min = 10
                    range = 80
                }

                PreferencesDefaultValues.MATH_HARDNESS_LEVEL_HARD -> {
                    min = 50
                    range = 450
                }

                else -> {
                    min = 0
                    range = 0
                }
            }

            val left = min + random.nextInt(range)
            val right = min + random.nextInt(range)
            return AlarmMathChallenge(left, right)
        }
    }
}
