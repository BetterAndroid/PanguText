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
 * This file is created by fankes on 2025/1/14.
 */
package com.highcapable.pangutext.android.core

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.BoringLayout
import android.text.Spanned
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.text.style.MetricAffectingSpan
import android.text.style.ReplacementSpan
import androidx.annotation.Px
import androidx.core.graphics.withTranslation
import androidx.core.text.getSpans
import com.highcapable.betterandroid.ui.extension.component.base.toDp
import com.highcapable.betterandroid.ui.extension.component.base.toPx
import kotlin.math.ceil
import kotlin.math.round

/**
 * Pangu span with margin.
 * @param margin the margin size (px).
 */
internal class PanguMarginSpan(@field:Px val margin: Int) : ReplacementSpan() {

    companion object {

        private const val DECORATION_SPACER = " "
        private const val OBJECT_REPLACEMENT_CHAR = '\uFFFC'
        private const val ELLIPSIS_FILLER_CHAR = '\uFEFF'
        private const val UNSET_CHAR = '\u0000'

        /**
         * Create a new instance of [PanguMarginSpan].
         * @param resources the current resources.
         * @param textSize the text size (px).
         * @param ratio the CJK spacing ratio.
         * @return [PanguMarginSpan]
         */
        fun create(resources: Resources, @Px textSize: Float, ratio: Float) =
            PanguMarginSpan(getSpanMargin(resources, textSize, ratio))

        /**
         * Get the margin size (px).
         * @param resources the current resources.
         * @param textSize the text size (px).
         * @param ratio the CJK spacing ratio.
         * @return [Int]
         */
        private fun getSpanMargin(resources: Resources, @Px textSize: Float, ratio: Float) =
            round(textSize.toDp(resources) / ratio.coerceAtLeast(0.1f)).toInt().toPx(resources)
    }

    private val fallbackBuffer = charArrayOf(UNSET_CHAR)

    override fun getContentDescription() = "PanguMarginSpan"

    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
        if (text == null || start >= end || text.isEllipsisFiller(start, end)) return 0

        val workingPaint = paint.buildStyledPaint(text, start, end)
        val textWidth = if (text.useFallbackChar(start, end)) workingPaint.measureText(fallbackBuffer, 0, 1)
        else workingPaint.measureText(text, start, end)

        return ceil(textWidth + margin).toInt()
    }

    override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
        if (text == null || start >= end || text.isEllipsisFiller(start, end)) return

        val workingPaint = paint.buildStyledPaint(text, start, end)
        val useFallback = text.useFallbackChar(start, end)
        val textWidth = if (useFallback)
            workingPaint.measureText(fallbackBuffer, 0, 1)
        else workingPaint.measureText(text, start, end)
        val baselineY = (y + if (workingPaint is TextPaint) workingPaint.baselineShift else 0).toFloat()

        if (workingPaint is TextPaint && workingPaint.bgColor != Color.TRANSPARENT) {
            val originalColor = workingPaint.color
            workingPaint.color = workingPaint.bgColor
            canvas.drawRect(x, top.toFloat(), x + textWidth + margin, bottom.toFloat(), workingPaint)
            workingPaint.color = originalColor
        }

        if (useFallback)
            canvas.drawText(fallbackBuffer, 0, 1, x, baselineY, workingPaint)
        else canvas.drawText(text, start, end, x, baselineY, workingPaint)
        drawDecorationSpacer(canvas, x + textWidth, baselineY, workingPaint)
    }

    private fun CharSequence.isEllipsisFiller(start: Int, end: Int) = end - start == 1 && this[start] == ELLIPSIS_FILLER_CHAR

    /**
     * Determine whether to use [fallbackBuffer] for the current range and refresh it with the latest visible character.
     *
     * Truncation via [BoringLayout] overwrites [ReplacementSpan] ranges with `U+FFFC` in `MeasuredParagraph`'s buffer.
     * @receiver [CharSequence]
     * @param start the range start.
     * @param end the range end.
     * @return [Boolean]
     */
    private fun CharSequence.useFallbackChar(start: Int, end: Int): Boolean {
        if (end - start != 1) return false

        val current = this[start]
        if (current == OBJECT_REPLACEMENT_CHAR) return fallbackBuffer[0] != UNSET_CHAR

        if (fallbackBuffer[0] != current) fallbackBuffer[0] = current
        return false
    }

    /**
     * Build a styled paint for the current range.
     * @receiver [Paint]
     * @param text the current text.
     * @param start the range start.
     * @param end the range end.
     * @return [Paint]
     */
    private fun Paint.buildStyledPaint(text: CharSequence?, start: Int, end: Int): Paint {
        val workingPaint = if (this is TextPaint) TextPaint().apply { set(this@buildStyledPaint) } else Paint(this)
        if (text !is Spanned || workingPaint !is TextPaint) return workingPaint

        // [MetricAffectingSpan] subclasses are already applied to the paint by [TextLine] before [ReplacementSpan] runs.
        text.getSpans<CharacterStyle>(start, end).forEach { span ->
            if (span is MetricAffectingSpan) return@forEach
            span.updateDrawState(workingPaint)
        }

        return workingPaint
    }

    /**
     * Draw the decoration spacer in the reserved margin.
     *
     * The scaled space keeps underline and strikethrough continuous without changing text content.
     * @param canvas the current canvas.
     * @param x the drawing start x.
     * @param y the drawing baseline y.
     * @param paint the styled paint.
     */
    private fun drawDecorationSpacer(canvas: Canvas, x: Float, y: Float, paint: Paint) {
        if (margin <= 0 || paint !is TextPaint || (!paint.isUnderlineText && !paint.isStrikeThruText)) return

        val spaceWidth = paint.measureText(DECORATION_SPACER)
        if (spaceWidth <= 0f) return

        canvas.withTranslation(x, 0f) {
            scale(margin / spaceWidth, 1f)
            drawText(DECORATION_SPACER, 0f, y, paint)
        }
    }
}