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
 * This file is created by fankes on 2026/12/31.
 */
package com.highcapable.pangutext.android

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.text.Layout
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.RelativeSizeSpan
import android.text.style.ReplacementSpan
import android.text.style.StrikethroughSpan
import android.text.style.SuperscriptSpan
import android.text.style.UnderlineSpan
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.highcapable.pangutext.android.extension.PanguTextConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.ceil

/**
 * Verify span-based and string-based formatting behavior of [PanguText].
 */
@RunWith(AndroidJUnit4::class)
class PanguTextTest {

    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources

    @Test
    fun formatSpansAppliesSpacingAtCjkAndHalfWidthBoundaries() {
        val config = newConfig()
        val source = "Xiaoming今年16岁"

        val formatted = PanguText.format(resources, 48f, source, config) as Spanned
        val ranges = formatted.replacementSpanRanges()

        assertEquals(source, formatted.toString())
        assertEquals(listOf(7 to 8, 9 to 10, 11 to 12), ranges)
    }

    @Test
    fun formatSpansSkipsWhenDisabledOrSpannedProcessingDisabled() {
        val disabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = false }
        val skipSpannedConfig = PanguTextConfig(copyFromGlobal = false) { isProcessedSpanned = false }
        val styled = SpannableString("Xiaoming今年16岁").apply {
            setSpan(ForegroundColorSpan(Color.BLUE), 0, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        val disabledResult = PanguText.format(resources, 48f, "Xiaoming今年16岁", disabledConfig)
        val skippedSpannedResult = PanguText.format(resources, 48f, styled, skipSpannedConfig) as Spanned

        assertEquals("Xiaoming今年16岁", disabledResult)
        assertTrue(skippedSpannedResult.replacementSpanRanges().isEmpty())
    }

    @Test
    fun formatSpansScalesWidthWithCjkSpacingRatio() {
        val defaultConfig = newConfig()
        val wideConfig = PanguTextConfig(copyFromGlobal = false) { cjkSpacingRatio = 3.5f }
        val paint = createTextPaint(48f)

        val defaultWidth = buildStaticLayout(PanguText.format(resources, 48f, "Xiaoming今年16岁", defaultConfig), paint).getLineWidth(0)
        val wideWidth = buildStaticLayout(PanguText.format(resources, 48f, "Xiaoming今年16岁", wideConfig), paint).getLineWidth(0)

        assertTrue("Expected smaller cjkSpacingRatio to yield wider text ($wideWidth > $defaultWidth)", wideWidth > defaultWidth)
    }

    @Test
    fun formatSpansPreservesRelativeSizeSpanWidth() {
        val config = newConfig()
        val textSize = 48f
        val paint = createTextPaint(textSize)
        val expectedMargin = measureSingleBoundaryMargin(paint, config)
        val plain = SpannableString("中a").apply {
            setSpan(RelativeSizeSpan(2f), 0, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val formatted = PanguText.format(
            resources,
            textSize,
            SpannableString("中a").apply {
                setSpan(RelativeSizeSpan(2f), 0, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            },
            config
        )

        val expectedWidth = buildStaticLayout(plain, paint).getLineWidth(0) + expectedMargin
        val actualWidth = buildStaticLayout(formatted, paint).getLineWidth(0)

        assertTrue("Expected measured width near $expectedWidth but was $actualWidth", abs(actualWidth - expectedWidth) <= 2f)
    }

    @Test
    fun formatSpansPreservesRelativeSizeSpanLineHeight() {
        val config = newConfig()
        val textSize = 40f
        val paint = createTextPaint(textSize)
        val plain = SpannableString("中a").apply {
            setSpan(RelativeSizeSpan(3f), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val formatted = PanguText.format(
            resources,
            textSize,
            SpannableString("中a").apply {
                setSpan(RelativeSizeSpan(3f), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            },
            config
        )

        val expectedHeight = buildStaticLayout(plain, paint, includePad = false).height
        val actualHeight = buildStaticLayout(formatted, paint, includePad = false).height

        assertTrue("Expected line height near $expectedHeight but was $actualHeight", abs(actualHeight - expectedHeight) <= 2)
    }

    @Test
    fun formatSpansPreservesLineHeightWhenLineHasOnlySpannedCharacters() {
        val config = newConfig()
        val textSize = 48f
        val paint = createTextPaint(textSize)
        val expectedMargin = measureSingleBoundaryMargin(paint, config)
        val formatted = PanguText.format(resources, textSize, "1中2中", config)
        val singleLineHeight = buildStaticLayout("1", paint, includePad = false).height
        val narrowWidth = ceil(paint.measureText("1") + expectedMargin + 2f).toInt()

        val layout = buildStaticLayout(formatted, paint, width = narrowWidth, includePad = false)
        val firstLineHeight = layout.getLineBottom(0) - layout.getLineTop(0)

        assertTrue("Expected multi-line layout but lineCount=${layout.lineCount}", layout.lineCount >= 2)
        assertTrue(
            "Expected first line height >= ${singleLineHeight - 1} but was $firstLineHeight",
            firstLineHeight >= singleLineHeight - 1
        )
    }

    @Test
    fun formatSpansPreservesSuperscriptSpanBaseline() {
        val config = newConfig()
        val textSize = 48f
        val paint = createTextPaint(textSize)
        val plainNormal = SpannableString("中a")
        val plainSuperscript = SpannableString("中a").apply {
            setSpan(SuperscriptSpan(), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val formattedSuperscript = PanguText.format(
            resources,
            textSize,
            SpannableString("中a").apply {
                setSpan(SuperscriptSpan(), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            },
            config
        )

        val margin = measureSingleBoundaryMargin(paint, config)
        val cjkWidth = ceil(paint.measureText("中")).toInt()
        val normalOffset = measureRelativeVerticalOffset(plainNormal, paint, cjkWidth, cjkWidth)
        val expectedOffset = measureRelativeVerticalOffset(plainSuperscript, paint, cjkWidth, cjkWidth)
        val actualOffset = measureRelativeVerticalOffset(formattedSuperscript, paint, cjkWidth, ceil(cjkWidth + margin).toInt())

        assertTrue("Expected superscript offset above normal ($expectedOffset > $normalOffset)", expectedOffset > normalOffset + 5)
        assertTrue(
            "Expected superscript offset near $expectedOffset (normal=$normalOffset) but was $actualOffset",
            abs(actualOffset - expectedOffset) <= 3
        )
    }

    @Test
    fun formatSpansHandlesNullTextInReplacementSpanSize() {
        val config = newConfig()
        val paint = createTextPaint(48f)
        val formatted = PanguText.format(resources, 48f, "中a", config) as Spanned
        val span = formatted.getSpans(0, formatted.length, ReplacementSpan::class.java).single()

        val size = span.getSize(paint, null, 0, 1, null)

        assertTrue("Expected non-negative span size but was $size", size >= 0)
    }

    @Test
    fun formatSpansPreservesExistingImageSpan() {
        val config = newConfig()
        val drawable = ColorDrawable(Color.RED).apply { setBounds(0, 0, 20, 20) }
        val imageSpan = ImageSpan(drawable)
        val text = SpannableString("中文[doge]English").apply {
            setSpan(imageSpan, 2, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        val formatted = PanguText.format(resources, 48f, text, config) as Spanned
        val spansInImageRange = formatted.getSpans(2, 8, ReplacementSpan::class.java).toList()

        assertEquals(listOf<ReplacementSpan>(imageSpan), spansInImageRange)
    }

    @Test
    fun formatSpansRemovesStaleSpansAfterEditableDeletion() {
        val config = newConfig()
        val editable = SpannableStringBuilder("a中b")

        PanguText.format(resources, 48f, editable, config)
        editable.delete(0, 1)
        PanguText.format(resources, 48f, editable, config)

        assertEquals(listOf(0 to 1), editable.replacementSpanRanges())
    }

    @Test
    fun formatSpansClearsSpansWhenEditableBecomesBlank() {
        val config = newConfig()
        val editable = SpannableStringBuilder("中a")

        PanguText.format(resources, 48f, editable, config)
        editable.replace(0, editable.length, " ")
        PanguText.format(resources, 48f, editable, config)

        assertTrue(editable.replacementSpanRanges().isEmpty())
    }

    @Test
    fun formatSpansDoesNotExpandSpanOnLeadingInsert() {
        val config = newConfig()
        val editable = SpannableStringBuilder("中a")

        PanguText.format(resources, 48f, editable, config)
        editable.insert(0, " ")

        assertEquals(listOf(1 to 2), editable.replacementSpanRanges())
    }

    @Test
    fun formatSpansExcludesMatchedRangesAndAdjacentOperators() {
        val urlConfig = PanguTextConfig(copyFromGlobal = false) {
            excludePatterns.add("https?://\\S+".toRegex())
        }
        val cjkConfig = PanguTextConfig(copyFromGlobal = false) {
            excludePatterns.add("中文".toRegex())
        }

        val urlResult = PanguText.format(resources, 48f, "访问https://example.com查看", urlConfig) as Spanned
        val operatorResult = PanguText.format(resources, 48f, "a+中文", cjkConfig) as Spanned

        assertTrue(urlResult.replacementSpanRanges().isEmpty())
        assertTrue(operatorResult.replacementSpanRanges().isEmpty())
    }

    @Test
    fun formatTextInsertsSpacingWithDefaultAndCustomWhiteSpace() {
        val config = newConfig()
        val disabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = false }

        val defaultResult = PanguText.format("Xiaoming今年16岁", config = config).toString()
        val spaceResult = PanguText.format("Xiaoming今年16岁", whiteSpace = ' ', config = config).toString()
        val disabledResult = PanguText.format("Xiaoming今年16岁", config = disabledConfig).toString()

        assertEquals("Xiaoming 今年 16 岁", defaultResult)
        assertEquals("Xiaoming 今年 16 岁", spaceResult)
        assertEquals("Xiaoming今年16岁", disabledResult)
    }

    @Test
    fun formatTextKeepsPairedQuotesCleanWithDefaultWhiteSpace() {
        val config = newConfig()

        val result = PanguText.format("你好\"世界\"你好", config = config).toString()

        assertEquals("你好 \"世界\" 你好", result)
    }

    @Test
    fun formatTextKeepsUnixPathsIntactWithDefaultWhiteSpace() {
        val config = newConfig()

        val result = PanguText.format("打开/usr/bin目录", config = config).toString()

        assertEquals("打开 /usr/bin 目录", result)
    }

    @Test
    fun formatTextKeepsWrappedCjkHashIntactWithDefaultWhiteSpace() {
        val config = newConfig()

        val result = PanguText.format("你好#测试#世界", config = config).toString()

        assertEquals("你好 #测试# 世界", result)
    }

    @Test
    fun formatTextPreservesDollarBracePlaceholders() {
        val config = newConfig()

        val result = PanguText.format("模板(\${name})测试", config = config).toString()

        assertEquals("模板 (\${name}) 测试", result)
    }

    @Test
    fun formatTextDoesNotSplitChineseEmDash() {
        val config = newConfig()

        val result = PanguText.format("你好——世界", config = config).toString()

        assertEquals("你好——世界", result)
    }

    @Test
    fun formatTextInsertsSpacingAroundDingbatSymbols() {
        val config = newConfig()

        val result = PanguText.format("中文✂中文", config = config).toString()

        assertEquals("中文 ✂ 中文", result)
    }

    @Test
    fun formatTextInsertsSpacingAfterStandaloneEllipsis() {
        val config = newConfig()

        val result = PanguText.format("你好…世界", config = config).toString()

        assertEquals("你好… 世界", result)
    }

    @Test
    fun formatTextPreservesExcludedRangesInsideBrackets() {
        val config = PanguTextConfig(copyFromGlobal = false) {
            excludePatterns.add("a中".toRegex())
        }

        val result = PanguText.format("测试(  a中  )结束", config = config).toString()

        assertEquals("测试 (a中) 结束", result)
    }

    @Test
    fun formatSpansIsIdempotentAndClampsMinimumSpacingRatio() {
        val config = newConfig()
        val first = PanguText.format(resources, 48f, "Xiaoming今年16岁", config) as Spanned
        val second = PanguText.format(resources, 48f, first, config) as Spanned
        val paint = createTextPaint(48f)
        val minRatioConfig = PanguTextConfig(copyFromGlobal = false) { cjkSpacingRatio = 0.1f }
        val zeroRatioConfig = PanguTextConfig(copyFromGlobal = false) { cjkSpacingRatio = 0f }
        val negativeRatioConfig = PanguTextConfig(copyFromGlobal = false) { cjkSpacingRatio = -2f }

        val minMargin = measureSingleBoundaryMargin(paint, minRatioConfig)
        val zeroMargin = measureSingleBoundaryMargin(paint, zeroRatioConfig)
        val negativeMargin = measureSingleBoundaryMargin(paint, negativeRatioConfig)

        assertEquals(first.replacementSpanRanges(), second.replacementSpanRanges())
        assertEquals(minMargin, zeroMargin, 0.01f)
        assertEquals(minMargin, negativeMargin, 0.01f)
    }

    @Test
    fun formatSpansSkipsEmptySingleCharAndSingleScriptTexts() {
        val config = newConfig()
        val inputs = listOf("", "   ", "中", "a", "纯中文测试文本", "Pure ASCII 123")

        inputs.forEach { input ->
            val result = PanguText.format(resources, 48f, input, config)
            val spanCount = (result as? Spanned)?.replacementSpanRanges()?.size ?: 0

            assertEquals(input, result.toString())
            assertEquals("Unexpected spans for \"$input\"", 0, spanCount)
        }
    }

    @Test
    fun formatSpansHandlesHashTagsQuotesBracketsAndOperators() {
        val config = newConfig()

        val hashTag = PanguText.format(resources, 48f, "这是#话题#标签", config) as Spanned
        val possessive = PanguText.format(resources, 48f, "中文's测试", config) as Spanned
        val singleQuote = PanguText.format(resources, 48f, "中文'a'测试", config) as Spanned
        val brackets = PanguText.format(resources, 48f, "中文(abc)测试", config) as Spanned
        val percent = PanguText.format(resources, 48f, "中文100%abc", config) as Spanned
        val ellipsis = PanguText.format(resources, 48f, "你好…世界", config) as Spanned
        val cjkOperator = PanguText.format(resources, 48f, "中文+1", config) as Spanned
        val ansOperator = PanguText.format(resources, 48f, "1+中文", config) as Spanned

        assertEquals(listOf(1 to 2, 5 to 6), hashTag.replacementSpanRanges())
        assertEquals(listOf(3 to 4), possessive.replacementSpanRanges())
        assertEquals(listOf(1 to 2, 4 to 5), singleQuote.replacementSpanRanges())
        assertEquals(listOf(1 to 2, 6 to 7), brackets.replacementSpanRanges())
        assertEquals(listOf(1 to 2, 5 to 6), percent.replacementSpanRanges())
        assertEquals(listOf(2 to 3), ellipsis.replacementSpanRanges())
        assertEquals(listOf(1 to 2, 2 to 3), cjkOperator.replacementSpanRanges())
        assertEquals(listOf(0 to 1, 1 to 2), ansOperator.replacementSpanRanges())
    }

    @Test
    fun formatSpansRendersForegroundBackgroundAndDecorationsSafely() {
        val config = newConfig()
        val styled = SpannableString("中文ABC").apply {
            setSpan(ForegroundColorSpan(Color.RED), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(BackgroundColorSpan(Color.YELLOW), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(UnderlineSpan(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(StrikethroughSpan(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val formatted = PanguText.format(resources, 48f, styled, config) as Spanned
        val span = formatted.getSpans(0, formatted.length, ReplacementSpan::class.java).single()
        val paint = createTextPaint(48f)
        val layout = buildStaticLayout(formatted, paint, width = 600, includePad = true)
        val bitmap = Bitmap.createBitmap(600, layout.height + 40, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        layout.draw(canvas)
        span.draw(canvas, null, 0, 0, 0f, 0, 40, 60, paint)
        span.draw(canvas, formatted, 2, 2, 0f, 0, 40, 60, paint)

        var hasRedPixel = false
        var hasYellowPixel = false
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                when (bitmap.getPixel(x, y)) {
                    Color.RED -> hasRedPixel = true
                    Color.YELLOW -> hasYellowPixel = true
                }
            }
        }
        bitmap.recycle()

        assertTrue("Expected foreground red pixels", hasRedPixel)
        assertTrue("Expected background yellow pixels", hasYellowPixel)
    }

    @Test
    fun formatTextSkipsWhenDisabledOrSpannedProcessingDisabledAndClearsMarginSpans() {
        val disabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = false }
        val skipSpannedConfig = PanguTextConfig(copyFromGlobal = false) { isProcessedSpanned = false }
        val enabledConfig = newConfig()
        val styled = SpannableString("Xiaoming今年16岁").apply {
            setSpan(ForegroundColorSpan(Color.BLUE), 0, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val spanFormatted = PanguText.format(resources, 48f, "Xiaoming今年16岁", enabledConfig) as Spanned

        val disabledResult = PanguText.format("Xiaoming今年16岁", config = disabledConfig)
        val skippedSpannedResult = PanguText.format(styled, config = skipSpannedConfig)
        val stringFormatted = PanguText.format(spanFormatted, config = enabledConfig) as Spanned

        assertEquals("Xiaoming今年16岁", disabledResult.toString())
        assertEquals("Xiaoming今年16岁", skippedSpannedResult.toString())
        assertEquals("Xiaoming 今年 16 岁", stringFormatted.toString())
        assertTrue(stringFormatted.replacementSpanRanges().isEmpty())
    }

    @Test
    fun formatTextPreservesSpansAcrossBracketTrimmingAndReplacements() {
        val config = newConfig()
        val bracketed = SpannableString("测试( 内部 )结束").apply {
            setSpan(ForegroundColorSpan(Color.GREEN), 4, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val wrapped = SpannableString("你好Android世界").apply {
            setSpan(ForegroundColorSpan(Color.BLUE), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        val formattedBracketed = PanguText.format(bracketed, config = config) as Spanned
        val greenSpan = formattedBracketed.getSpans(0, formattedBracketed.length, ForegroundColorSpan::class.java).single()
        val greenRange = formattedBracketed.getSpanStart(greenSpan) until formattedBracketed.getSpanEnd(greenSpan)

        val formattedWrapped = PanguText.format(wrapped, config = config) as Spanned
        val blueSpan = formattedWrapped.getSpans(0, formattedWrapped.length, ForegroundColorSpan::class.java).single()

        assertEquals("测试 (内部) 结束", formattedBracketed.toString())
        assertEquals("内部", formattedBracketed.substring(greenRange))
        assertEquals("你好 Android 世界", formattedWrapped.toString())
        assertEquals(0, formattedWrapped.getSpanStart(blueSpan))
        assertEquals(formattedWrapped.length, formattedWrapped.getSpanEnd(blueSpan))
    }

    @Test
    fun formatTextHandlesCustomAndRegexSpecialWhiteSpaceCharacters() {
        val config = newConfig()

        val nbspFormatted = PanguText.format("中文\"测试\"与/usr/bin路径", whiteSpace = '\u00a0', config = config).toString()
        val dashFormatted = PanguText.format("中文/usr/bin路径", whiteSpace = '-', config = config).toString()
        val bracketFormatted = PanguText.format("中文/usr/bin路径", whiteSpace = '[', config = config).toString()

        assertEquals("中文\u00a0\"测试\"\u00a0与\u00a0/usr/bin\u00a0路径", nbspFormatted)
        assertTrue(dashFormatted.contains("/usr/bin"))
        assertTrue(bracketFormatted.contains("/usr/bin"))
    }

    @Test
    fun formatTextExcludesMultiplePatternsInSameInput() {
        val config = PanguTextConfig(copyFromGlobal = false) {
            excludePatterns.add("https?://\\S+".toRegex())
            excludePatterns.add("\\[.*?]".toRegex())
        }

        val result = PanguText.format("访问https://example.com 和[doge]查看ABC", config = config).toString()

        assertEquals("访问https://example.com 和[doge]查看 ABC", result)
    }

    @Test
    fun formatSpansPreservesGlyphAndSizeWhenEllipsizedWithPreserveLength() {
        val config = newConfig()
        val textSize = 48f
        val paint = createTextPaint(textSize)
        val styled = SpannableString("i中i很长很长很长很长很长很长很长").apply {
            setSpan(ForegroundColorSpan(Color.BLUE), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(UnderlineSpan(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val formatted = PanguText.format(resources, textSize, styled, config) as Spanned
        val avail = paint.measureText("i中i很长很长")
        val ellipsized = TextUtils.ellipsize(formatted, paint, avail, TextUtils.TruncateAt.END, true, null) as Spanned

        assertEquals('\uFFFC', ellipsized[0])
        assertEquals('\uFFFC', ellipsized[1])

        listOf(0 to 1, 1 to 2).forEach { [start, end] ->
            val span = ellipsized.getSpans(start, end, ReplacementSpan::class.java).single()
            val expectedSize = span.getSize(paint, formatted, start, end, null)
            val actualSize = span.getSize(paint, ellipsized, start, end, null)
            val expectedBitmap = renderSpanBitmap(span, formatted, start, end, paint)
            val actualBitmap = renderSpanBitmap(span, ellipsized, start, end, paint)
            val samePixels = expectedBitmap.sameAs(actualBitmap)
            expectedBitmap.recycle()
            actualBitmap.recycle()

            assertEquals("Expected span size at $start..$end to match original char", expectedSize, actualSize)
            assertTrue("Expected rendered glyph at $start..$end to match original char", samePixels)
        }
    }

    @Test
    fun formatSpansSkipsSizeAndDrawForEllipsisFillerChar() {
        val config = newConfig()
        val textSize = 48f
        val paint = createTextPaint(textSize)
        val formatted = PanguText.format(resources, textSize, "中a", config) as Spanned
        val span = formatted.getSpans(0, formatted.length, ReplacementSpan::class.java).single()
        val filler = SpannableString("\uFEFF").apply {
            setSpan(BackgroundColorSpan(Color.YELLOW), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(UnderlineSpan(), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        val size = span.getSize(paint, filler, 0, 1, null)
        val bitmap = renderSpanBitmap(span, filler, 0, 1, paint)
        val hasInk = findTopInkY(bitmap, 0, bitmap.width) != -1
        bitmap.recycle()

        assertEquals(0, size)
        assertTrue("Expected no pixels drawn for ellipsis filler char", !hasInk)
    }

    private fun newConfig() = PanguTextConfig(copyFromGlobal = false) {}

    private fun renderSpanBitmap(span: ReplacementSpan, text: CharSequence, start: Int, end: Int, paint: TextPaint): Bitmap {
        val bitmap = Bitmap.createBitmap(160, 120, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        span.draw(canvas, text, start, end, 0f, 0, 72, 100, paint)
        return bitmap
    }

    private fun createTextPaint(textSize: Float) = TextPaint().apply {
        this.textSize = textSize
        color = Color.BLACK
        isAntiAlias = false
    }

    private fun Spanned.replacementSpanRanges() = getSpans(0, length, ReplacementSpan::class.java)
        .map { getSpanStart(it) to getSpanEnd(it) }
        .sortedBy { it.first }

    private fun measureSingleBoundaryMargin(paint: TextPaint, config: PanguTextConfig): Float {
        val plain = buildStaticLayout("中a", paint).getLineWidth(0)
        val formatted = buildStaticLayout(PanguText.format(resources, paint.textSize, "中a", config), paint).getLineWidth(0)

        return formatted - plain
    }

    private fun measureRelativeVerticalOffset(text: CharSequence, paint: TextPaint, firstMaxX: Int, secondStartX: Int): Int {
        val layout = buildStaticLayout(text, paint, width = 600, includePad = true)
        val bitmap = Bitmap.createBitmap(600, layout.height + 160, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.translate(0f, 80f)
        layout.draw(canvas)

        val firstTop = findTopInkY(bitmap, 0, firstMaxX.coerceAtMost(bitmap.width))
        val secondTop = findTopInkY(bitmap, secondStartX.coerceAtLeast(0), bitmap.width)
        bitmap.recycle()

        return secondTop - firstTop
    }

    private fun findTopInkY(bitmap: Bitmap, startX: Int, endX: Int): Int {
        for (y in 0 until bitmap.height) {
            for (x in startX until endX) {
                if (Color.alpha(bitmap.getPixel(x, y)) != 0) return y
            }
        }

        return -1
    }

    private fun buildStaticLayout(
        text: CharSequence,
        paint: TextPaint,
        width: Int = 10_000,
        includePad: Boolean = true
    ): StaticLayout {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(includePad)
                .build()
        }

        @Suppress("DEPRECATION")
        return StaticLayout(text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1f, 0f, includePad)
    }
}