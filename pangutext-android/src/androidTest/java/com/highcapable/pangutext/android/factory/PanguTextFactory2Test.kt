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
package com.highcapable.pangutext.android.factory

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.ReplacementSpan
import android.util.AttributeSet
import android.view.InflateException
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.textfield.TextInputLayout
import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.pangutext.android.PanguText
import com.highcapable.pangutext.android.PanguTextConfig
import com.highcapable.pangutext.android.fixture.FixtureActivity
import com.highcapable.pangutext.android.test.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verify layout inflation injection and XML attribute resolution of [PanguTextFactory2].
 */
@RunWith(AndroidJUnit4::class)
class PanguTextFactory2Test {

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    private lateinit var activity: FixtureActivity
    private lateinit var savedGlobalConfig: PanguTextConfig

    @Before
    fun setUp() {
        savedGlobalConfig = PanguText.globalConfig.copy()
        val intent = Intent(instrumentation.targetContext, FixtureActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as FixtureActivity
        instrumentation.waitForIdleSync()
    }

    @After
    fun tearDown() {
        if (::savedGlobalConfig.isInitialized) {
            PanguText.globalConfig.isEnabled = savedGlobalConfig.isEnabled
            PanguText.globalConfig.isProcessedSpanned = savedGlobalConfig.isProcessedSpanned
            PanguText.globalConfig.isAutoRemeasureText = savedGlobalConfig.isAutoRemeasureText
            PanguText.globalConfig.injectHint = savedGlobalConfig.injectHint
            PanguText.globalConfig.cjkSpacingRatio = savedGlobalConfig.cjkSpacingRatio
            PanguText.globalConfig.excludePatterns.clear()
            PanguText.globalConfig.excludePatterns.addAll(savedGlobalConfig.excludePatterns)
        }
        if (::activity.isInitialized) {
            activity.finish()
            instrumentation.waitForIdleSync()
        }
    }

    @Test
    fun injectWrapsInflaterWithExistingLegacyFactory() {
        PanguText.globalConfig.isEnabled = true
        var injected = false
        var legacyInvoked = false
        lateinit var defaultView: TextView

        instrumentation.runOnMainSync {
            val inflater = LayoutInflater.from(instrumentation.targetContext).cloneInContext(activity)
            inflater.factory = LayoutInflater.Factory { name, context, attrs ->
                legacyInvoked = true
                if (name == "TextView") TextView(context, attrs) else null
            }
            PanguTextFactory2.inject(inflater)
            injected = inflater.factory2 is PanguTextFactory2
            val root = inflater.inflate(R.layout.fixture_pangu_layout, activity.container, true)
            defaultView = root.findViewById(R.id.text_default)
        }
        instrumentation.waitForIdleSync()

        var formatted = false
        instrumentation.runOnMainSync {
            formatted = defaultView.text.hasReplacementSpan()
        }

        assertTrue(injected)
        assertTrue(legacyInvoked)
        assertTrue(formatted)
    }

    @Test
    fun injectWrapsInflaterWithExistingFactory2WithoutDoubleInvocation() {
        PanguText.globalConfig.isEnabled = true
        var factory2Calls = 0
        var legacyCalls = 0
        lateinit var defaultView: TextView

        instrumentation.runOnMainSync {
            val inflater = LayoutInflater.from(activity).cloneInContext(activity)
            inflater.factory2 = object : LayoutInflater.Factory2 {
                override fun onCreateView(parent: View?, name: String, context: Context, attrs: AttributeSet): View? {
                    factory2Calls++
                    return null
                }

                override fun onCreateView(name: String, context: Context, attrs: AttributeSet): View? {
                    legacyCalls++
                    return null
                }
            }
            PanguTextFactory2.inject(inflater)
            val root = inflater.inflate(R.layout.fixture_pangu_layout, activity.container, true)
            defaultView = root.findViewById(R.id.text_default)
        }
        instrumentation.waitForIdleSync()

        var formatted = false
        instrumentation.runOnMainSync {
            formatted = defaultView.text.hasReplacementSpan()
        }

        assertTrue(factory2Calls > 0)
        assertEquals(0, legacyCalls)
        assertTrue(formatted)
    }

    @Test
    fun injectIsIdempotentAndSupportsContextOverload() {
        var firstInflaterFactory: LayoutInflater.Factory2? = null
        var secondInflaterFactory: LayoutInflater.Factory2? = null
        var firstActivityFactory: LayoutInflater.Factory2? = null
        var secondActivityFactory: LayoutInflater.Factory2? = null

        instrumentation.runOnMainSync {
            val inflater = LayoutInflater.from(activity).cloneInContext(activity)
            PanguTextFactory2.inject(inflater)
            firstInflaterFactory = inflater.factory2
            PanguTextFactory2.inject(inflater)
            secondInflaterFactory = inflater.factory2

            PanguTextFactory2.inject(activity)
            firstActivityFactory = activity.layoutInflater.factory2
            PanguTextFactory2.inject(activity)
            secondActivityFactory = activity.layoutInflater.factory2
        }

        assertTrue(firstInflaterFactory is PanguTextFactory2)
        assertSame(firstInflaterFactory, secondInflaterFactory)
        assertTrue(firstActivityFactory is PanguTextFactory2)
        assertSame(firstActivityFactory, secondActivityFactory)
    }

    @Test
    fun inflateAppliesDefaultAndXmlConfiguredAttributes() {
        PanguText.globalConfig.isEnabled = true
        lateinit var defaultView: TextView
        lateinit var disabledView: TextView
        lateinit var customRatioView: TextView
        lateinit var excludedView: TextView
        lateinit var configuredView: TextView

        instrumentation.runOnMainSync {
            val inflater = LayoutInflater.from(activity).cloneInContext(activity)
            PanguTextFactory2.inject(inflater)
            val root = inflater.inflate(R.layout.fixture_pangu_layout, activity.container, true)
            defaultView = root.findViewById(R.id.text_default)
            disabledView = root.findViewById(R.id.text_enabled_false)
            customRatioView = root.findViewById(R.id.text_custom_ratio)
            excludedView = root.findViewById(R.id.text_exclude_pattern)
            configuredView = root.findViewById(R.id.text_configured_view)
        }
        instrumentation.waitForIdleSync()

        var defaultFormatted = false
        var disabledFormatted = true
        var excludedFormatted = true
        var configuredFormatted = true
        var customRatioWider = false

        instrumentation.runOnMainSync {
            defaultFormatted = defaultView.text.hasReplacementSpan()
            disabledFormatted = disabledView.text.hasReplacementSpan()
            excludedFormatted = excludedView.text.hasReplacementSpan()
            configuredFormatted = configuredView.text.hasReplacementSpan()
            customRatioWider = customRatioView.measuredSpanSize() > defaultView.measuredSpanSize()
        }

        assertTrue(defaultFormatted)
        assertFalse(disabledFormatted)
        assertFalse(excludedFormatted)
        assertFalse(configuredFormatted)
        assertTrue(customRatioWider)
    }

    @Test
    fun inflateHandlesMultipleAndInvalidXmlExcludePatternsAndSpannedFlags() {
        PanguText.globalConfig.isEnabled = true
        lateinit var multiExcludeView: TextView
        lateinit var invalidExcludeView: TextView
        lateinit var skipSpannedView: TextView

        instrumentation.runOnMainSync {
            val inflater = LayoutInflater.from(activity).cloneInContext(activity)
            PanguTextFactory2.inject(inflater)
            val root = inflater.inflate(R.layout.fixture_pangu_layout, activity.container, true)
            multiExcludeView = root.findViewById(R.id.text_multi_exclude_pattern)
            invalidExcludeView = root.findViewById(R.id.text_invalid_exclude_pattern)
            skipSpannedView = root.findViewById(R.id.text_skip_spanned)
        }
        instrumentation.waitForIdleSync()

        var multiRanges = emptyList<Pair<Int, Int>>()
        var invalidFormatted = false
        var styledFormatted = true

        instrumentation.runOnMainSync {
            multiRanges = (multiExcludeView.text as Spanned).replacementSpanRanges()
            invalidFormatted = invalidExcludeView.text.hasReplacementSpan()

            val styled = SpannableString("中文ABC").apply {
                setSpan(ForegroundColorSpan(Color.BLUE), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            skipSpannedView.text = styled
            styledFormatted = skipSpannedView.text.hasReplacementSpan()
        }

        assertEquals(listOf(30 to 31), multiRanges)
        assertTrue(invalidFormatted)
        assertFalse(styledFormatted)
    }

    @Test
    fun inflateXmlEnabledTrueOverridesGlobalDisabled() {
        PanguText.globalConfig.isEnabled = false
        lateinit var enabledOverrideView: TextView

        instrumentation.runOnMainSync {
            val inflater = LayoutInflater.from(activity).cloneInContext(activity)
            PanguTextFactory2.inject(inflater)
            val root = inflater.inflate(R.layout.fixture_pangu_layout, activity.container, true)
            enabledOverrideView = root.findViewById(R.id.text_enabled_true)
        }
        instrumentation.waitForIdleSync()

        var hasSpacingSpan = false
        instrumentation.runOnMainSync {
            hasSpacingSpan = enabledOverrideView.text.hasReplacementSpan()
        }

        assertTrue(hasSpacingSpan)
    }

    @Test
    fun inflatePropagatesConstructorFailureInsteadOfDroppingAttributes() {
        var threwInflateException = false

        instrumentation.runOnMainSync {
            val inflater = LayoutInflater.from(activity).cloneInContext(activity)
            PanguTextFactory2.inject(inflater)
            try {
                inflater.inflate(R.layout.fixture_failing_attrs_layout, activity.container, false)
            } catch (_: InflateException) {
                threwInflateException = true
            }
        }

        if (!threwInflateException) fail("Expected InflateException")
    }

    @Test
    fun inflateRespectsXmlInjectHintMode() {
        PanguText.globalConfig.isEnabled = true
        lateinit var skipHintView: TextView
        lateinit var alwaysHintView: TextView

        instrumentation.runOnMainSync {
            val inflater = LayoutInflater.from(activity).cloneInContext(activity)
            PanguTextFactory2.inject(inflater)
            val root = inflater.inflate(R.layout.fixture_pangu_layout, activity.container, true)
            skipHintView = root.findViewById(R.id.text_skip_hint)
            alwaysHintView = root.findViewById(R.id.text_always_hint)
        }
        instrumentation.waitForIdleSync()

        var skipTextFormatted = false
        var skipHintFormatted = true
        var alwaysTextFormatted = false
        var alwaysHintFormatted = false
        instrumentation.runOnMainSync {
            skipTextFormatted = skipHintView.text.hasReplacementSpan()
            skipHintFormatted = skipHintView.hint.hasReplacementSpan()
            alwaysTextFormatted = alwaysHintView.text.hasReplacementSpan()
            alwaysHintFormatted = alwaysHintView.hint.hasReplacementSpan()
        }

        assertTrue(skipTextFormatted)
        assertFalse(skipHintFormatted)
        assertTrue(alwaysTextFormatted)
        assertTrue(alwaysHintFormatted)
    }

    @Test
    fun inflateSkipsHintInjectionForContainerManagedHintViews() {
        PanguText.globalConfig.isEnabled = true
        lateinit var childHintContainer: TextInputLayout
        lateinit var parentHintContainer: TextInputLayout
        lateinit var dropdownContainer: TextInputLayout

        instrumentation.runOnMainSync {
            val inflater = LayoutInflater.from(activity).cloneInContext(activity)
            PanguTextFactory2.inject(inflater)
            val root = inflater.inflate(R.layout.fixture_container_hint_layout, activity.container, true)
            childHintContainer = root.findViewById(R.id.container_hint_input_child)
            parentHintContainer = root.findViewById(R.id.container_hint_input_parent)
            dropdownContainer = root.findViewById(R.id.container_hint_dropdown)
        }
        instrumentation.waitForIdleSync()

        var childRawHint: CharSequence? = "non-null"
        var parentRawHint: CharSequence? = "non-null"
        var dropdownRawHint: CharSequence? = "non-null"
        var childContainerHintHasSpan = true
        var parentContainerHintHasSpan = true
        var dropdownContainerHintHasSpan = true
        var childTextHasSpan = false
        var parentTextHasSpan = false
        var dropdownTextHasSpan = false

        instrumentation.runOnMainSync {
            childRawHint = childHintContainer.rawEditTextHint()
            parentRawHint = parentHintContainer.rawEditTextHint()
            dropdownRawHint = dropdownContainer.rawEditTextHint()
            childContainerHintHasSpan = childHintContainer.hint.hasReplacementSpan()
            parentContainerHintHasSpan = parentHintContainer.hint.hasReplacementSpan()
            dropdownContainerHintHasSpan = dropdownContainer.hint.hasReplacementSpan()

            childHintContainer.editText?.setText("中文123内容")
            parentHintContainer.editText?.setText("中文123内容")
            dropdownContainer.editText?.setText("中文123内容")
            childTextHasSpan = childHintContainer.editText?.text.hasReplacementSpan()
            parentTextHasSpan = parentHintContainer.editText?.text.hasReplacementSpan()
            dropdownTextHasSpan = dropdownContainer.editText?.text.hasReplacementSpan()
        }

        assertNull(childRawHint)
        assertNull(parentRawHint)
        assertNull(dropdownRawHint)
        assertFalse(childContainerHintHasSpan)
        assertFalse(parentContainerHintHasSpan)
        assertFalse(dropdownContainerHintHasSpan)
        assertTrue(childTextHasSpan)
        assertTrue(parentTextHasSpan)
        assertTrue(dropdownTextHasSpan)
    }

    private fun TextInputLayout.rawEditTextHint(): CharSequence? {
        val target = editText ?: return null
        val field = asResolver().optional(silent = true).firstFieldOrNull { name = "isProvidingHint" } ?: return null
        val saved = field.getQuietly<Boolean>() ?: false

        return try {
            field.setQuietly(false)
            target.hint
        } finally {
            field.setQuietly(saved)
        }
    }

    private fun Spanned.replacementSpanRanges() = getSpans(0, length, ReplacementSpan::class.java)
        .map { getSpanStart(it) to getSpanEnd(it) }
        .sortedBy { it.first }

    private fun TextView.measuredSpanSize(): Int {
        val spanned = text as? Spanned ?: return 0
        val span = spanned.getSpans(0, spanned.length, ReplacementSpan::class.java).firstOrNull() ?: return 0

        return span.getSize(paint, spanned, spanned.getSpanStart(span), spanned.getSpanEnd(span), null)
    }

    private fun CharSequence?.hasReplacementSpan(): Boolean {
        val spanned = this as? Spanned ?: return false
        return spanned.getSpans(0, spanned.length, ReplacementSpan::class.java).isNotEmpty()
    }
}