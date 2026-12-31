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

import android.content.Intent
import android.text.Spanned
import android.text.style.ReplacementSpan
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.highcapable.pangutext.android.extension.PanguTextConfig
import com.highcapable.pangutext.android.fixture.ConfiguredPanguTextView
import com.highcapable.pangutext.android.fixture.FixtureActivity
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verify runtime view and view-group patching behavior of [PanguTextPatcher].
 */
@RunWith(AndroidJUnit4::class)
class PanguTextPatcherTest {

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
    fun patchFormatsSingleTextViewAndViewGroupHierarchy() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        var singleFormatted = false
        var childFormatted = false
        var configuredViewFormatted = true

        instrumentation.runOnMainSync {
            val singleView = TextView(activity).apply { text = "Xiaoming今年16岁" }
            activity.container.addView(singleView)
            PanguTextPatcher.patch(singleView, config)
            singleFormatted = singleView.text.hasReplacementSpan()

            val group = LinearLayout(activity)
            val childView = TextView(activity).apply { text = "第1条Data" }
            val configuredView = ConfiguredPanguTextView(activity).apply { text = "Xiaoming今年16岁" }
            group.addView(childView)
            group.addView(configuredView)
            activity.container.addView(group)
            PanguTextPatcher.patch(group, config)
            childFormatted = childView.text.hasReplacementSpan()
            configuredViewFormatted = configuredView.text.hasReplacementSpan()
        }

        assertTrue(singleFormatted)
        assertTrue(childFormatted)
        assertFalse(configuredViewFormatted)
    }

    @Test
    fun patchAppliesUpdatedConfigOnAttachedView() {
        val enabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = true }
        val disabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = false }
        var hasSpacingSpan = true

        instrumentation.runOnMainSync {
            val textView = TextView(activity)
            activity.container.addView(textView)
            PanguTextPatcher.patch(textView, enabledConfig)
            PanguTextPatcher.patch(textView, disabledConfig)
            textView.text = "重新Patch测试"
            hasSpacingSpan = textView.text.hasReplacementSpan()
        }

        assertFalse(hasSpacingSpan)
    }

    @Test
    fun patchRemovesPreviousAttachListenerWhenDisabled() {
        val enabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = true }
        val disabledConfig = PanguTextConfig(copyFromGlobal = false) { isEnabled = false }
        lateinit var textView: TextView

        instrumentation.runOnMainSync {
            textView = TextView(activity)
            activity.container.addView(textView)
            PanguTextPatcher.patch(textView, enabledConfig)
            PanguTextPatcher.patch(textView, disabledConfig)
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

        var hasSpacingSpan = true
        instrumentation.runOnMainSync {
            textView.text = "再次Attach测试"
            hasSpacingSpan = textView.text.hasReplacementSpan()
        }

        assertFalse(hasSpacingSpan)
    }

    @Test
    fun patchIgnoresNonTextViewAndWalksNestedViewGroups() {
        val config = PanguTextConfig(copyFromGlobal = false) {}
        var nestedFormatted = false

        instrumentation.runOnMainSync {
            val plainView = View(activity)
            PanguTextPatcher.patch(plainView, config)

            val root = LinearLayout(activity)
            val nested = FrameLayout(activity)
            val nestedText = TextView(activity).apply { text = "深层Nested文本" }
            nested.addView(View(activity))
            nested.addView(nestedText)
            root.addView(nested)
            activity.container.addView(root)

            PanguTextPatcher.patch(root, config)
            nestedFormatted = nestedText.text.hasReplacementSpan()
        }

        assertTrue(nestedFormatted)
    }

    @Test
    fun patchReplacesConfigAndContinuesRealTimeFormatting() {
        val excludedConfig = PanguTextConfig(copyFromGlobal = false) {
            excludePatterns.add("SDK".toRegex())
        }
        val cleanConfig = PanguTextConfig(copyFromGlobal = false) {}
        var excludedFormatted = true
        var rePatchedFormatted = false
        var subsequentFormatted = false

        instrumentation.runOnMainSync {
            val textView = TextView(activity).apply { text = "测试SDK内容" }
            activity.container.addView(textView)
            PanguTextPatcher.patch(textView, excludedConfig)
            excludedFormatted = textView.text.hasReplacementSpan()

            PanguTextPatcher.patch(textView, cleanConfig)
            rePatchedFormatted = textView.text.hasReplacementSpan()

            textView.text = "新增SDK测试"
            subsequentFormatted = textView.text.hasReplacementSpan()
        }

        assertFalse(excludedFormatted)
        assertTrue(rePatchedFormatted)
        assertTrue(subsequentFormatted)
    }

    private fun CharSequence?.hasReplacementSpan(): Boolean {
        val spanned = this as? Spanned ?: return false

        return spanned.getSpans(0, spanned.length, ReplacementSpan::class.java).isNotEmpty()
    }
}