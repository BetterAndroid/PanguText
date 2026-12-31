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
@file:Suppress("VariableInitializerIsRedundant")

package com.highcapable.pangutext.android.extension

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.BoringLayout
import android.text.Editable
import android.text.Spanned
import android.text.TextPaint
import android.text.TextUtils
import android.text.TextWatcher
import android.text.method.LinkMovementMethod
import android.text.style.ReplacementSpan
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.highcapable.pangutext.android.PanguText
import com.highcapable.pangutext.android.PanguTextConfig
import com.highcapable.pangutext.android.fixture.FixtureActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verify TextView PanguText extensions and real-time formatting lifecycle behavior.
 */
@RunWith(AndroidJUnit4::class)
class PanguTextTest {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private lateinit var activity: FixtureActivity

    @Before
    fun setUp() {
        val intent = Intent(instrumentation.targetContext, FixtureActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as FixtureActivity
        instrumentation.waitForIdleSync()
    }

    @After
    fun tearDown() {
        if (::activity.isInitialized) {
            activity.finish()
            instrumentation.waitForIdleSync()
        }
    }

    @Test
    fun setTextWithPanguFormatsWhenEnabledAndPreservesTextWhenDisabled() {
        val enabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = true }
        val disabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = false }
        var enabledHasSpan = false
        var disabledText = ""
        var disabledHasSpan = true

        instrumentation.runOnMainSync {
            val enabledView = TextView(activity)
            enabledView.setTextWithPangu("Xiaoming今年16岁", enabledConfig)
            enabledHasSpan = enabledView.text.hasReplacementSpan()

            val disabledView = TextView(activity)
            disabledView.setTextWithPangu("Xiaoming今年16岁", disabledConfig)
            disabledText = disabledView.text.toString()
            disabledHasSpan = disabledView.text.hasReplacementSpan()
        }

        assertTrue(enabledHasSpan)
        assertEquals("Xiaoming今年16岁", disabledText)
        assertFalse(disabledHasSpan)
    }

    @Test
    fun setHintWithPanguFormatsWhenEnabledAndPreservesHintWhenDisabled() {
        val enabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = true }
        val disabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = false }
        var enabledHasSpan = false
        var disabledHint = ""
        var disabledHasSpan = true

        instrumentation.runOnMainSync {
            val enabledView = TextView(activity)
            enabledView.setHintWithPangu("输入Xiaoming年龄", enabledConfig)
            enabledHasSpan = enabledView.hint.hasReplacementSpan()

            val disabledView = TextView(activity)
            disabledView.setHintWithPangu("输入Xiaoming年龄", disabledConfig)
            disabledHint = disabledView.hint?.toString().orEmpty()
            disabledHasSpan = disabledView.hint.hasReplacementSpan()
        }

        assertTrue(enabledHasSpan)
        assertEquals("输入Xiaoming年龄", disabledHint)
        assertFalse(disabledHasSpan)
    }

    @Test
    fun injectPanguTextFormatsExistingTextAndOptionalHint() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        var withHintTextSpanned = false
        var withHintHintSpanned = false
        var withoutHintTextSpanned = false
        var withoutHintHintSpanned = true

        instrumentation.runOnMainSync {
            val withHint = TextView(activity).apply {
                text = "Xiaoming今年16岁"
                hint = "输入Xiaoming年龄"
            }
            withHint.injectPanguText(injectHint = true, config = config)
            withHintTextSpanned = withHint.text.hasReplacementSpan()
            withHintHintSpanned = withHint.hint.hasReplacementSpan()

            val withoutHint = TextView(activity).apply {
                text = "Xiaoming今年16岁"
                hint = "输入Xiaoming年龄"
            }
            withoutHint.injectPanguText(injectHint = false, config = config)
            withoutHintTextSpanned = withoutHint.text.hasReplacementSpan()
            withoutHintHintSpanned = withoutHint.hint.hasReplacementSpan()
        }

        assertTrue(withHintTextSpanned)
        assertTrue(withHintHintSpanned)
        assertTrue(withoutHintTextSpanned)
        assertFalse(withoutHintHintSpanned)
    }

    @Test
    fun injectPanguTextRestoresWatchersWhenSetTextThrows() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        var watcherCalls = 0

        instrumentation.runOnMainSync {
            var shouldThrow = false
            val textView = object : TextView(activity) {
                override fun setText(text: CharSequence?, type: BufferType?) {
                    if (shouldThrow) throw IllegalStateException("Simulated setText failure.")
                    super.setText(text, type)
                }
            }
            textView.text = "初始Text"
            textView.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    watcherCalls++
                }
            })

            shouldThrow = true
            runCatching { textView.injectPanguText(config = config) }
            shouldThrow = false

            textView.text = "恢复Text"
        }

        assertEquals(1, watcherCalls)
    }

    @Test
    fun injectRealTimePanguTextFormatsDynamicTextUpdates() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        var textViewFormatted = false
        var editTextFormatted = false

        instrumentation.runOnMainSync {
            val textView = TextView(activity)
            val editText = EditText(activity)
            activity.container.addView(textView)
            activity.container.addView(editText)

            textView.injectRealTimePanguText(config = config)
            editText.injectRealTimePanguText(config = config)

            textView.text = "第1条Data"
            editText.setText("输入Android文本")

            textViewFormatted = textView.text.hasReplacementSpan()
            editTextFormatted = editText.text.hasReplacementSpan()
        }

        assertTrue(textViewFormatted)
        assertTrue(editTextFormatted)
    }

    @Test
    fun injectRealTimePanguTextPreservesSubsequentWatcherEditsOnSingleLine() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        var finalText = ""

        instrumentation.runOnMainSync {
            val textView = TextView(activity).apply {
                maxLines = 1
                movementMethod = LinkMovementMethod.getInstance()
            }
            activity.container.addView(textView)
            textView.injectRealTimePanguText(config = config)
            textView.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    if (s != null && !s.endsWith("!")) s.append("!")
                }
            })
            textView.text = "第1条Data"
            finalText = textView.text.toString()
        }

        assertEquals("第1条Data!", finalText)
    }

    @Test
    fun injectRealTimePanguTextSkipsRemeasureWhenDisabledOnSingleLine() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        var setTextCalls = 0

        instrumentation.runOnMainSync {
            val textView = object : TextView(activity) {
                override fun setText(text: CharSequence?, type: BufferType?) {
                    setTextCalls++
                    super.setText(text, type)
                }
            }.apply { maxLines = 1 }
            activity.container.addView(textView)
            textView.injectRealTimePanguText(config = config)

            config.isEnabled = false
            setTextCalls = 0
            textView.text = "纯中文内容"
        }

        assertEquals(1, setTextCalls)
    }

    @Test
    fun injectRealTimePanguTextFormatsDynamicHintOnFixedSizeEditText() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        lateinit var editText: EditText

        instrumentation.runOnMainSync {
            editText = EditText(activity).apply {
                maxLines = 1
                hint = "初始Hint"
                layoutParams = ViewGroup.LayoutParams(400, 120)
            }
            activity.container.addView(editText)
        }
        instrumentation.waitForIdleSync()

        instrumentation.runOnMainSync {
            editText.injectRealTimePanguText(config = config)
        }
        instrumentation.waitForIdleSync()

        instrumentation.runOnMainSync {
            editText.hint = "请输入Phone号码"
        }
        instrumentation.waitForIdleSync()

        var hasSpacingSpan = false
        instrumentation.runOnMainSync {
            hasSpacingSpan = editText.hint.hasReplacementSpan()
        }

        assertTrue(hasSpacingSpan)
    }

    @Test
    fun injectRealTimePanguTextFormatsTextChangedBeforeAttach() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        lateinit var textView: TextView

        instrumentation.runOnMainSync {
            textView = TextView(activity)
            textView.injectRealTimePanguText(config = config)
            textView.text = "新的Text内容"
            activity.container.addView(textView)
        }
        instrumentation.waitForIdleSync()

        var hasSpacingSpan = false
        instrumentation.runOnMainSync {
            hasSpacingSpan = textView.text.hasReplacementSpan()
        }

        assertTrue(hasSpacingSpan)
    }

    @Test
    fun injectRealTimePanguTextContinuesFormattingAfterDetachAndReattach() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        lateinit var textView: TextView

        instrumentation.runOnMainSync {
            textView = TextView(activity)
            activity.container.addView(textView)
            textView.injectRealTimePanguText(config = config)
        }
        instrumentation.waitForIdleSync()

        instrumentation.runOnMainSync {
            activity.container.removeView(textView)
        }
        instrumentation.waitForIdleSync()

        instrumentation.runOnMainSync {
            activity.container.addView(textView)
        }
        instrumentation.waitForIdleSync()

        var hasSpacingSpan = false
        instrumentation.runOnMainSync {
            textView.text = "重连Text内容"
            hasSpacingSpan = textView.text.hasReplacementSpan()
        }

        assertTrue(hasSpacingSpan)
    }

    @Test
    fun panguTextConfigFactoryCopiesOrIsolatesGlobalConfig() {
        val saved = PanguText.globalConfig.copy()
        try {
            PanguText.globalConfig.injectHint = PanguTextConfig.InjectHintMode.NEVER
            PanguText.globalConfig.cjkSpacingRatio = 4.5f
            PanguText.globalConfig.excludePatterns.clear()
            PanguText.globalConfig.excludePatterns.add("SDK".toRegex())

            val copied = PanguTextConfig(copyFromGlobal = true) {
                excludePatterns.add("API".toRegex())
            }
            val isolated = PanguTextConfig(copyFromGlobal = false) {}

            assertEquals(PanguTextConfig.InjectHintMode.NEVER, copied.injectHint)
            assertEquals(4.5f, copied.cjkSpacingRatio, 0.001f)
            assertEquals(2, copied.excludePatterns.size)
            assertEquals(1, PanguText.globalConfig.excludePatterns.size)
            assertTrue(isolated.isEnabled)
            assertEquals(PanguTextConfig.InjectHintMode.AUTO, isolated.injectHint)
            assertEquals(7f, isolated.cjkSpacingRatio, 0.001f)
            assertTrue(isolated.excludePatterns.isEmpty())
        } finally {
            PanguText.globalConfig.isEnabled = saved.isEnabled
            PanguText.globalConfig.isProcessedSpanned = saved.isProcessedSpanned
            PanguText.globalConfig.isAutoRemeasureText = saved.isAutoRemeasureText
            PanguText.globalConfig.injectHint = saved.injectHint
            PanguText.globalConfig.cjkSpacingRatio = saved.cjkSpacingRatio
            PanguText.globalConfig.excludePatterns.clear()
            PanguText.globalConfig.excludePatterns.addAll(saved.excludePatterns)
        }
    }

    @Test
    fun setTextAndHintWithPanguHandleNullInput() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        var resultText = "non-empty"
        var resultHint: CharSequence? = "non-null"

        instrumentation.runOnMainSync {
            val textView = TextView(activity)
            textView.setTextWithPangu(null, config)
            textView.setHintWithPangu(null, config)
            resultText = textView.text.toString()
            resultHint = textView.hint
        }

        assertEquals("", resultText)
        assertNull(resultHint)
    }

    @Test
    fun injectPanguTextSkipsWhenDisabled() {
        val disabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = false }
        var textHasSpan = true
        var hintHasSpan = true

        instrumentation.runOnMainSync {
            val textView = TextView(activity).apply {
                text = "Xiaoming今年16岁"
                hint = "请输入Phone号码"
            }
            textView.injectPanguText(injectHint = true, config = disabledConfig)
            textHasSpan = textView.text.hasReplacementSpan()
            hintHasSpan = textView.hint.hasReplacementSpan()
        }

        assertFalse(textHasSpan)
        assertFalse(hintHasSpan)
    }

    @Test
    fun injectRealTimePanguTextRespectsDisabledInjectHintFalseAndIdempotency() {
        val disabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = false }
        val enabledConfig = PanguTextConfig(copyFromGlobal = false) {}
        lateinit var editText: EditText
        var disabledHasSpan = true
        var setTextCalls = 0
        var idempotentFormatted = false

        instrumentation.runOnMainSync {
            val disabledView = TextView(activity).apply { text = "Xiaoming今年16岁" }
            activity.container.addView(disabledView)
            disabledView.injectRealTimePanguText(config = disabledConfig)
            disabledView.text = "更新Text内容"
            disabledHasSpan = disabledView.text.hasReplacementSpan()

            editText = EditText(activity).apply {
                maxLines = 1
                hint = "初始Hint"
                layoutParams = ViewGroup.LayoutParams(400, 120)
            }
            activity.container.addView(editText)

            val singleLineView = object : TextView(activity) {
                override fun setText(text: CharSequence?, type: BufferType?) {
                    setTextCalls++
                    super.setText(text, type)
                }
            }.apply { maxLines = 1 }
            activity.container.addView(singleLineView)
            singleLineView.injectRealTimePanguText(config = enabledConfig)
            singleLineView.injectRealTimePanguText(config = enabledConfig)

            setTextCalls = 0
            singleLineView.text = "单行Text重测"
            idempotentFormatted = singleLineView.text.hasReplacementSpan()
        }
        instrumentation.waitForIdleSync()

        instrumentation.runOnMainSync {
            editText.injectRealTimePanguText(injectHint = false, config = enabledConfig)
        }
        instrumentation.waitForIdleSync()

        instrumentation.runOnMainSync {
            editText.hint = "请输入Phone号码"
            editText.setText("中文Test")
        }
        instrumentation.waitForIdleSync()

        var hintHasSpan = true
        var editTextHasSpan = false
        instrumentation.runOnMainSync {
            hintHasSpan = editText.hint.hasReplacementSpan()
            editTextHasSpan = editText.text.hasReplacementSpan()
        }

        assertFalse(disabledHasSpan)
        assertFalse(hintHasSpan)
        assertTrue(editTextHasSpan)
        assertTrue(idempotentFormatted)
        assertEquals(2, setTextCalls)
    }

    @Test
    fun injectSkipsHintWhenConfigInjectHintIsNever() {
        val config = PanguTextConfig(copyFromGlobal = false) { injectHint = PanguTextConfig.InjectHintMode.NEVER }
        lateinit var editText: EditText
        var onceTextHasSpan = false
        var onceHintHasSpan = true

        instrumentation.runOnMainSync {
            val textView = TextView(activity).apply {
                text = "Xiaoming今年16岁"
                hint = "请输入Phone号码"
            }
            textView.injectPanguText(injectHint = true, config = config)
            onceTextHasSpan = textView.text.hasReplacementSpan()
            onceHintHasSpan = textView.hint.hasReplacementSpan()

            editText = EditText(activity).apply {
                maxLines = 1
                hint = "初始Hint"
                layoutParams = ViewGroup.LayoutParams(400, 120)
            }
            activity.container.addView(editText)
        }
        instrumentation.waitForIdleSync()

        instrumentation.runOnMainSync {
            editText.injectRealTimePanguText(injectHint = true, config = config)
        }
        instrumentation.waitForIdleSync()

        instrumentation.runOnMainSync {
            editText.hint = "请输入Phone号码"
            editText.setText("中文Test")
        }
        instrumentation.waitForIdleSync()

        var realTimeTextHasSpan = false
        var realTimeHintHasSpan = true
        instrumentation.runOnMainSync {
            realTimeTextHasSpan = editText.text.hasReplacementSpan()
            realTimeHintHasSpan = editText.hint.hasReplacementSpan()
        }

        assertTrue(onceTextHasSpan)
        assertFalse(onceHintHasSpan)
        assertTrue(realTimeTextHasSpan)
        assertFalse(realTimeHintHasSpan)
    }

    @Test
    fun injectHonorsExplicitInjectHintWhenViewOverridesGetHint() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        var explicitEnabledHintHasSpan = false
        var explicitDisabledRawHint: CharSequence? = "non-null"

        instrumentation.runOnMainSync {
            val enabledView = object : EditText(activity) {
                fun rawHint(): CharSequence? = super.getHint()
                override fun getHint(): CharSequence = super.getHint() ?: "外部ABC提示"
            }
            enabledView.injectPanguText(injectHint = true, config = config)
            explicitEnabledHintHasSpan = enabledView.rawHint().hasReplacementSpan()

            val disabledView = object : EditText(activity) {
                fun rawHint(): CharSequence? = super.getHint()
                override fun getHint(): CharSequence = "外部ABC提示"
            }
            activity.container.addView(disabledView)
            disabledView.injectRealTimePanguText(injectHint = false, config = config)
            disabledView.setText("实时ABC内容")
            explicitDisabledRawHint = disabledView.rawHint()
        }

        assertTrue(explicitEnabledHintHasSpan)
        assertNull(explicitDisabledRawHint)
    }

    @Test
    fun injectPanguTextSingleLineEllipsizeDoesNotRenderObjectReplacementChar() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        val modes = listOf(TextUtils.TruncateAt.END, TextUtils.TruncateAt.START, TextUtils.TruncateAt.MIDDLE)

        modes.forEach { truncateAt ->
            var isBoringLayout = false
            var ellipsisCount = 0
            var hasObjectReplacementInLayoutText = false
            var expectedSize = -1
            var actualSize = -2
            var samePixels = false

            instrumentation.runOnMainSync {
                val textView = TextView(activity).apply {
                    textSize = 18f
                    includeFontPadding = false
                    isSingleLine = true
                    ellipsize = truncateAt
                    text = "i中a很长很长很长很长很长很长很长很长i中a"
                }
                textView.injectPanguText(config = config)
                measureAndLayout(textView)

                val layout = textView.layout
                isBoringLayout = layout is BoringLayout
                ellipsisCount = layout.getEllipsisCount(0)
                val ellipsisStart = layout.getEllipsisStart(0)
                val ellipsisEnd = ellipsisStart + ellipsisCount
                val layoutText = layout.text as Spanned
                val formattedText = textView.text as Spanned

                val visibleSpan = layoutText.getSpans(0, layoutText.length, ReplacementSpan::class.java).first { span ->
                    val start = layoutText.getSpanStart(span)
                    val end = layoutText.getSpanEnd(span)
                    end <= ellipsisStart || start >= ellipsisEnd
                }
                val start = layoutText.getSpanStart(visibleSpan)
                val end = layoutText.getSpanEnd(visibleSpan)
                hasObjectReplacementInLayoutText = layoutText[start] == '\uFFFC'

                val actualBitmap = renderSpanBitmap(visibleSpan, layoutText, start, end, textView.paint)
                actualSize = visibleSpan.getSize(textView.paint, layoutText, start, end, null)
                val expectedBitmap = renderSpanBitmap(visibleSpan, formattedText, start, end, textView.paint)
                expectedSize = visibleSpan.getSize(textView.paint, formattedText, start, end, null)
                samePixels = expectedBitmap.sameAs(actualBitmap)
                actualBitmap.recycle()
                expectedBitmap.recycle()
            }

            assertTrue("Expected BoringLayout for singleLine with $truncateAt", isBoringLayout)
            assertTrue("Expected ellipsized text for $truncateAt", ellipsisCount > 0)
            assertTrue("Expected AOSP U+FFFC buffer in BoringLayout for $truncateAt", hasObjectReplacementInLayoutText)
            assertEquals("Expected span size to match original char for $truncateAt", expectedSize, actualSize)
            assertTrue("Expected rendered glyph to match original char for $truncateAt", samePixels)
        }
    }

    @Test
    fun injectPanguTextSingleLineAllCapsEllipsizeRendersTransformedChar() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        var isBoringLayout = false
        var hasObjectReplacement = false
        var matchesUpper = false
        var matchesLower = true

        instrumentation.runOnMainSync {
            val textView = TextView(activity).apply {
                textSize = 18f
                includeFontPadding = false
                isSingleLine = true
                isAllCaps = true
                ellipsize = TextUtils.TruncateAt.END
                text = "a中b很长很长很长很长很长很长很长很长"
            }
            textView.injectPanguText(config = config)
            measureAndLayout(textView)

            val layout = textView.layout
            isBoringLayout = layout is BoringLayout
            val layoutText = layout.text as Spanned
            hasObjectReplacement = layoutText[0] == '\uFFFC'

            val span = layoutText.getSpans(0, 1, ReplacementSpan::class.java).single()
            val actualBitmap = renderSpanBitmap(span, layoutText, 0, 1, textView.paint)

            val upperRef = PanguText.format(activity.resources, textView.textSize, "A中", config) as Spanned
            val upperSpan = upperRef.getSpans(0, 1, ReplacementSpan::class.java).single()
            val upperBitmap = renderSpanBitmap(upperSpan, upperRef, 0, 1, textView.paint)

            val lowerRef = PanguText.format(activity.resources, textView.textSize, "a中", config) as Spanned
            val lowerSpan = lowerRef.getSpans(0, 1, ReplacementSpan::class.java).single()
            val lowerBitmap = renderSpanBitmap(lowerSpan, lowerRef, 0, 1, textView.paint)

            matchesUpper = upperBitmap.sameAs(actualBitmap)
            matchesLower = lowerBitmap.sameAs(actualBitmap)
            actualBitmap.recycle()
            upperBitmap.recycle()
            lowerBitmap.recycle()
        }

        assertTrue(isBoringLayout)
        assertTrue(hasObjectReplacement)
        assertTrue("Expected transformed uppercase glyph to be rendered", matchesUpper)
        assertFalse("Expected lowercase glyph not to be rendered under textAllCaps", matchesLower)
    }

    @Test
    fun injectRealTimePanguTextSingleLineHintEllipsizeDoesNotRenderObjectReplacementChar() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        var singleLineHintMatchesMaxLinesHint = false

        instrumentation.runOnMainSync {
            val singleLineView = TextView(activity).apply {
                textSize = 18f
                includeFontPadding = false
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
                hint = "i中a很长很长很长很长很长很长很长很长"
            }
            val maxLinesView = TextView(activity).apply {
                textSize = 18f
                includeFontPadding = false
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                hint = "i中a很长很长很长很长很长很长很长很长"
            }
            singleLineView.injectRealTimePanguText(config = config)
            maxLinesView.injectRealTimePanguText(config = config)
            measureAndLayout(singleLineView)
            measureAndLayout(maxLinesView)

            val singleLineBitmap = renderViewBitmap(singleLineView)
            val maxLinesBitmap = renderViewBitmap(maxLinesView)
            singleLineHintMatchesMaxLinesHint = singleLineBitmap.sameAs(maxLinesBitmap)
            singleLineBitmap.recycle()
            maxLinesBitmap.recycle()
        }

        assertTrue("Expected singleLine hint rendering to match maxLines=1 hint without [OBJ]", singleLineHintMatchesMaxLinesHint)
    }

    private fun measureAndLayout(view: View) {
        val widthSpec = View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        view.measure(widthSpec, heightSpec)
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
    }

    private fun renderSpanBitmap(span: ReplacementSpan, text: CharSequence, start: Int, end: Int, paint: TextPaint): Bitmap {
        val bitmap = Bitmap.createBitmap(160, 120, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        span.draw(canvas, text, start, end, 0f, 0, 72, 100, paint)
        return bitmap
    }

    private fun renderViewBitmap(view: View): Bitmap {
        val bitmap = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        return bitmap
    }

    private fun CharSequence?.hasReplacementSpan(): Boolean {
        val spanned = this as? Spanned ?: return false
        return spanned.getSpans(0, spanned.length, ReplacementSpan::class.java).isNotEmpty()
    }
}