/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.utils

import android.content.Context
import android.text.Spannable
import android.text.SpannableString

import com.anshlabs.clock.R

import java.text.NumberFormat
import java.util.Locale

/**
 * Utilities for formatting strings.
 */
class FormattedTextUtils {

    companion object {

        /**
         * Applies a span over the length of the given text.
         *
         * @param text the {@link CharSequence} to be formatted
         * @param span the span to apply
         * @return the text with the span applied
         */
        @JvmStatic
        fun formatText(text: CharSequence?, span: Any): CharSequence? {
            if (text == null) {
                return null
            }

            val formattedText = SpannableString.valueOf(text)
            formattedText.setSpan(span, 0, formattedText.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            return formattedText
        }

        /**
         * Capitalizes the first letter of a string of characters according to the locale.
         */
        @JvmStatic
        fun capitalizeFirstLetter(text: String?, locale: Locale): String {
            if (text == null || text.isEmpty()) {
                return text ?: ""
            }

            for (i in text.indices) {
                if (Character.isLetter(text[i])) {
                    return (text.substring(0, i)
                        + text.substring(i, i + 1).uppercase(locale)
                        + text.substring(i + 1))
                }
            }

            return text
        }

        /**
         * Retrieves a localized plural string resource and formats the injected quantity
         * according to the user's current locale.
         *
         * @param context  the context used to access the resources
         * @param id       the resource ID of the plural string (e.g., R.plurals.alarm_alert)
         * @param quantity the number used to evaluate the plural rule and to format into the string
         * @return the fully resolved and formatted plural string
         */
        @JvmStatic
        fun getNumberFormattedQuantityString(context: Context, id: Int, quantity: Int): String {
            val localizedQuantity = NumberFormat.getInstance().format(quantity.toLong())
            return context.resources.getQuantityString(id, quantity, localizedQuantity)
        }

        /**
         * @param context The context from which to obtain strings
         * @param hours   Hours to display (if any)
         * @param minutes Minutes to display (if any)
         * @param seconds Seconds to display
         * @return Provided time formatted as a String
         */
        @JvmStatic
        fun getTimeString(context: Context, hours: Int, minutes: Int, seconds: Int): String {
            if (hours != 0) {
                return context.getString(R.string.hours_minutes_seconds, hours, minutes, seconds)
            }
            if (minutes != 0) {
                return context.getString(R.string.minutes_seconds, minutes, seconds)
            }
            return context.getString(R.string.seconds_only, seconds)
        }
    }
}
