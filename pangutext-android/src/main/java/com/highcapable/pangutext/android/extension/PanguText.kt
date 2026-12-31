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
 * This file is created by fankes on 2025/1/12.
 */
@file:Suppress("unused")
@file:JvmName("PanguTextUtils")

package com.highcapable.pangutext.android.extension

import android.view.View
import android.view.ViewTreeObserver
import android.widget.TextView
import com.highcapable.betterandroid.ui.extension.view.getTag
import com.highcapable.pangutext.android.PanguText
import com.highcapable.pangutext.android.PanguTextConfig
import com.highcapable.pangutext.android.R
import com.highcapable.pangutext.android.core.PanguTextWatcher
import com.highcapable.pangutext.android.core.TextViewDelegate.Companion.delegate

/**
 * Create a new instance of [PanguTextConfig].
 * @see PanguTextConfig
 * @param copyFromGlobal whether to copy the [PanguText.globalConfig], default is true.
 * @param body the configuration body.
 * @return [PanguTextConfig]
 */
@JvmOverloads
fun PanguTextConfig(copyFromGlobal: Boolean = true, body: PanguTextConfig.() -> Unit) = 
    if (copyFromGlobal) PanguText.globalConfig.copy(body) else PanguTextConfig().apply(body)

/**
 * Inject [PanguText] to the current text content once.
 * @see TextView.setTextWithPangu
 * @see TextView.setHintWithPangu
 * @see PanguText.format
 * @receiver [TextView]
 * @param injectHint whether to apply [TextView.setHint], default is true.
 * @param config the configuration of [PanguText].
 */
@JvmOverloads
fun TextView.injectPanguText(injectHint: Boolean = true, config: PanguTextConfig = PanguText.globalConfig) {
    if (!config.isEnabled) return

    val shouldInjectHint = injectHint && config.injectHint != PanguTextConfig.InjectHintMode.NEVER
    this.delegate.withoutTextWatchers {
        setTextWithPangu(this.text, config)
        if (shouldInjectHint) setHintWithPangu(this.hint, config)
    }
}

/**
 * Inject [PanguText] to the current text content in real time.
 *
 * - Note: Repeated inject will be ignored unless the current [TextView] is detached.
 * @see TextView.setTextWithPangu
 * @see TextView.setHintWithPangu
 * @see PanguText.format
 * @receiver [TextView]
 * @param injectHint whether to apply [TextView.setHint], default is true.
 * @param config the configuration of [PanguText].
 */
@JvmOverloads
fun TextView.injectRealTimePanguText(injectHint: Boolean = true, config: PanguTextConfig = PanguText.globalConfig) {
    if (!config.isEnabled) return

    val observerKey = R.id.tag_inject_real_time_pangu_text

    // It will no longer be executed if it exceeds one time.
    if (getTag<Runnable>(observerKey) != null) return

    val textWatcher = PanguTextWatcher(base = this, config)
    var preDrawListener: ViewTreeObserver.OnPreDrawListener? = null
    var observedTreeObserver: ViewTreeObserver? = null
    var isObserving = false

    fun attachListeners() {
        if (isObserving || !config.isEnabled) return

        val shouldInjectHint = injectHint && config.injectHint != PanguTextConfig.InjectHintMode.NEVER

        isObserving = true
        injectPanguText(shouldInjectHint, config)
        addTextChangedListener(textWatcher)

        if (!shouldInjectHint) return

        var currentHint = hint
        val listener = ViewTreeObserver.OnPreDrawListener {
            if (hint !== currentHint) {
                if (config.isEnabled && config.injectHint != PanguTextConfig.InjectHintMode.NEVER) setHintWithPangu(hint, config)
                currentHint = hint
            }

            true
        }
        val observer = viewTreeObserver
        if (observer.isAlive) {
            observer.addOnPreDrawListener(listener)
            observedTreeObserver = observer
            preDrawListener = listener
        }
    }

    fun detachListeners() {
        if (!isObserving) return

        isObserving = false
        removeTextChangedListener(textWatcher)
        preDrawListener?.let { listener ->
            observedTreeObserver?.takeIf { it.isAlive }?.removeOnPreDrawListener(listener)
            viewTreeObserver.takeIf { it.isAlive }?.removeOnPreDrawListener(listener)
        }
        preDrawListener = null
        observedTreeObserver = null
    }

    val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) = attachListeners()
        override fun onViewDetachedFromWindow(view: View) = detachListeners()
    }

    setTag(observerKey, Runnable {
        detachListeners()
        removeOnAttachStateChangeListener(attachListener)
        setTag(observerKey, null)
    })
    addOnAttachStateChangeListener(attachListener)

    if (isAttachedToWindow) attachListeners() else injectPanguText(injectHint, config)
}

/**
 * Use [PanguText.format] to format the text content.
 * @see PanguText.format
 * @receiver [TextView]
 * @param text the text content.
 * @param config the configuration of [PanguText].
 */
@JvmOverloads
fun TextView.setTextWithPangu(text: CharSequence?, config: PanguTextConfig = PanguText.globalConfig) {
    this.text = text?.let {
        PanguText.format(resources, textSize, it, config)
    }
}

/**
 * Use [PanguText.format] to format the hint text content.
 * @see PanguText.format
 * @receiver [TextView]
 * @param text the text content.
 * @param config the configuration of [PanguText].
 */
@JvmOverloads
fun TextView.setHintWithPangu(text: CharSequence?, config: PanguTextConfig = PanguText.globalConfig) {
    this.hint = text?.let {
        PanguText.format(resources, textSize, it, config)
    }
}

/**
 * Clear the real-time [PanguText] injection.
 * @receiver [TextView]
 */
@JvmSynthetic
internal fun TextView.clearRealTimePanguText() {
    getTag<Runnable>(R.id.tag_inject_real_time_pangu_text)?.run()
}