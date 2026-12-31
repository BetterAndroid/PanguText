/*
 * PanguText - A typographic solution for the optimal alignment of CJK characters, English words, and half-width digits.
 * Copyright (C) 2019 HighCapable
 * https://github.com/BetterAndroid/PanguText
 *
 * Apache License Version 2.0
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * This file is created by fankes on 2025/1/16.
 */
@file:JvmName("ReplacementUtils")

package com.highcapable.pangutext.android.extension

import android.text.SpannableStringBuilder
import android.util.Log
import com.highcapable.pangutext.android.generated.PanguTextProperties
import java.util.regex.Matcher

/**
 * The shared exclusion state for regex replacement.
 * @param ranges the excluded ranges.
 */
internal class ExcludedRanges private constructor(private val ranges: MutableList<IntRange>) {

    companion object {

        /**
         * Build a new [ExcludedRanges] from the current text.
         * @param text the original text.
         * @param excludePatterns the regular expression to exclude from replacement.
         * @return [ExcludedRanges]
         */
        fun from(text: CharSequence, excludePatterns: Array<out Regex>): ExcludedRanges {
            if (excludePatterns.isEmpty()) return ExcludedRanges(mutableListOf())

            val ranges = mutableListOf<IntRange>()

            excludePatterns.forEach { pattern ->
                val matcher = pattern.toPattern().matcher(text)

                while (matcher.find())
                    if (matcher.start() < matcher.end()) ranges += matcher.start() until matcher.end()
            }

            ranges.sortBy { it.first }
            return ExcludedRanges(ranges)
        }
    }

    /**
     * Check whether the given range is excluded.
     * @param start the range start.
     * @param end the range end.
     * @return [Boolean]
     */
    fun contains(start: Int, end: Int) = ranges.any { start < it.last + 1 && end > it.first }

    /**
     * Shift all ranges after the current replacement.
     * @param position the replacement end position before shifting.
     * @param delta the changed length delta.
     */
    fun shiftAfter(position: Int, delta: Int) {
        if (delta == 0 || ranges.isEmpty()) return

        ranges.indices.forEach { index ->
            val range = ranges[index]
            if (range.first >= position) ranges[index] = (range.first + delta) until (range.last + 1 + delta)
        }
    }
}

/**
 * Replace the text content and preserve the original span style.
 * @see CharSequence.replace
 * @receiver [CharSequence]
 * @param regex the regular expression.
 * @param replacement the replacement text.
 * @param excludeState the shared exclusion state.
 * @return [CharSequence]
 */
internal fun CharSequence.replaceAndPreserveSpans(regex: Regex, replacement: String, excludeState: ExcludedRanges) = runCatching {
    val builder = SpannableStringBuilder(this)
    val matcher = regex.toPattern().matcher(this)
    var offset = 0

    // Offset adjustment to account for changes in the text length after replacements.
    while (matcher.find()) {
        if (replacement == "$1$2$3" && matcher.groupCount() == 3) {
            val leadingStart = matcher.end(1) + offset
            val leadingEnd = matcher.start(2) + offset
            if (leadingStart < leadingEnd && !excludeState.contains(leadingStart, leadingEnd)) {
                builder.delete(leadingStart, leadingEnd)
                val delta = -(leadingEnd - leadingStart)
                excludeState.shiftAfter(leadingEnd, delta)
                offset += delta
            }

            val trailingStart = matcher.end(2) + offset
            val trailingEnd = matcher.start(3) + offset
            if (trailingStart < trailingEnd && !excludeState.contains(trailingStart, trailingEnd)) {
                builder.delete(trailingStart, trailingEnd)
                val delta = -(trailingEnd - trailingStart)
                excludeState.shiftAfter(trailingEnd, delta)
                offset += delta
            }

            continue
        }

        val start = matcher.start() + offset
        val end = matcher.end() + offset

        // Skip the replacement if the matched range is excluded.
        if (excludeState.contains(start, end)) continue

        // Perform the replacement.
        val replacementText = matcher.buildReplacementText(replacement)

        builder.replace(start, end, replacementText)

        val delta = replacementText.length - (end - start)
        excludeState.shiftAfter(end, delta)

        // Adjust offset based on the length of the replacement.
        offset += delta
    }

    builder
}.onFailure {
    Log.w(PanguTextProperties.PROJECT_NAME, "Failed to replace span text content.", it)
}.getOrNull() ?: this

/**
 * Build the replacement text based on the matched groups.
 * @receiver [Matcher]
 * @param replacement the replacement text.
 * @return [String]
 */
private fun Matcher.buildReplacementText(replacement: String): String {
    if ('$' !in replacement) return replacement

    return numberGroupReferenceRegex.replace(replacement) { matchResult ->
        val groupIndex = matchResult.groupValues[1].toInt()
        if (groupIndex <= groupCount()) group(groupIndex).orEmpty() else ""
    }
}

private val numberGroupReferenceRegex = "\\$(\\d+)".toRegex()