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
 * This file is created by fankes on 2025/1/19.
 */
package com.highcapable.pangutext.android.factory

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.core.content.withStyledAttributes
import androidx.core.view.doOnAttach
import com.highcapable.betterandroid.ui.extension.component.base.getBooleanOrNull
import com.highcapable.betterandroid.ui.extension.component.base.getFloatOrNull
import com.highcapable.betterandroid.ui.extension.component.base.getIntOrNull
import com.highcapable.betterandroid.ui.extension.component.base.getStringOrNull
import com.highcapable.betterandroid.ui.extension.view.getTag
import com.highcapable.kavaref.KavaRef.Companion.asResolver
import com.highcapable.kavaref.KavaRef.Companion.resolve
import com.highcapable.kavaref.extension.classOf
import com.highcapable.kavaref.extension.isNotSubclassOf
import com.highcapable.kavaref.extension.toClassOrNull
import com.highcapable.kavaref.resolver.ConstructorResolver
import com.highcapable.pangutext.android.PanguText
import com.highcapable.pangutext.android.PanguTextConfig
import com.highcapable.pangutext.android.R
import com.highcapable.pangutext.android.core.PanguTextView
import com.highcapable.pangutext.android.extension.clearRealTimePanguText
import com.highcapable.pangutext.android.extension.injectRealTimePanguText
import com.highcapable.pangutext.android.generated.PanguTextProperties
import java.util.concurrent.ConcurrentHashMap

/**
 * A widgets processor that automatically applies [PanguText] to the text content.
 */
internal object PanguWidget {

    /** The text regex split symbol. */
    private const val TEXT_REGEX_SPLIT_SYMBOL = "|@|"

    private val constructorCache = ConcurrentHashMap<Class<*>, Pair<ConstructorResolver<*>?, ConstructorResolver<*>?>>()
    private val overriddenGetHintCache = ConcurrentHashMap<Class<*>, Boolean>()

    /**
     * Process the widget by the given name.
     * @param name the widget name.
     * @param view the current view.
     * @param context the context.
     * @param attrs the attributes.
     * @return [View] or null.
     */
    fun process(name: String, view: View?, context: Context, attrs: AttributeSet): View? {
        val instance = view ?: name.let {
            // There will be commonly used view class names in the XML layout, which is converted here.
            if (!it.contains(".")) "android.widget.$it" else it
        }.toClassOrNull()?.let { viewClass ->
            // Avoid creating unnecessary components for waste.
            if (viewClass isNotSubclassOf classOf<TextView>()) return null

            val [twoParams, onceParam] = constructorCache.getOrPut(viewClass) {
                val twoParams = viewClass.resolve()
                    .optional(silent = true)
                    .firstConstructorOrNull { parameters(Context::class, AttributeSet::class) }
                val onceParam = if (twoParams == null)
                    viewClass.resolve()
                        .optional(silent = true)
                        .firstConstructorOrNull { parameters(Context::class) }
                else null

                twoParams to onceParam
            }

            // Catching when the attrs value initialization failed.
            if (twoParams != null)
                runCatching { twoParams.copy().create(context, attrs) }.onFailure {
                    Log.w(PanguTextProperties.PROJECT_NAME, "Failed to create instance of $viewClass using (Context, AttributeSet).", it)
                }.getOrNull()
            // Try to initialize with the default constructor again, otherwise return null.
            else runCatching { onceParam?.copy()?.create(context) }.onFailure {
                Log.w(PanguTextProperties.PROJECT_NAME, "Failed to create instance of $viewClass, this process will be ignored.", it)
            }.getOrNull()
        }

        // Ignore if the instance is not a [TextView].
        if (instance !is TextView) return null

        return startInjection(instance, attrs)
    }

    /**
     * Start the injection of [PanguText] to the given [TextView].
     * @param instance the instance of [TextView].
     * @param attrs the attributes.
     * @param config the configuration of [PanguText].
     * @return [TV]
     */
    inline fun <reified TV : TextView> startInjection(
        instance: TV,
        attrs: AttributeSet? = null,
        config: PanguTextConfig = PanguText.globalConfig
    ): TV {
        var sConfig = config

        if (instance is PanguTextView) {
            val configCopy = sConfig.copy()

            instance.configurePanguText(configCopy)
            sConfig = configCopy
        } else instance.context.withStyledAttributes(attrs, R.styleable.PanguTextHelper) {
            val isEnabled = getBooleanOrNull(R.styleable.PanguTextHelper_panguText_enabled)
            val isProcessedSpanned = getBooleanOrNull(R.styleable.PanguTextHelper_panguText_processedSpanned)
            val isAutoRemeasureText = getBooleanOrNull(R.styleable.PanguTextHelper_panguText_autoRemeasureText)
            val injectHint = getIntOrNull(R.styleable.PanguTextHelper_panguText_injectHint)?.let {
                PanguTextConfig.InjectHintMode.entries.getOrNull(it)
            }
            val cjkSpacingRatio = getFloatOrNull(R.styleable.PanguTextHelper_panguText_cjkSpacingRatio)

            val excludePatterns = getStringOrNull(R.styleable.PanguTextHelper_panguText_excludePatterns)
                ?.split(TEXT_REGEX_SPLIT_SYMBOL)?.mapNotNull { regex ->
                    runCatching { regex.toRegex() }.onFailure { th ->
                        Log.e(PanguTextProperties.PROJECT_NAME, "Invalid exclude pattern of $instance: $regex", th)
                    }.getOrNull()
                }?.toTypedArray() ?: emptyArray()

            if (isEnabled != null || isProcessedSpanned != null || isAutoRemeasureText != null ||
                injectHint != null || cjkSpacingRatio != null || excludePatterns.isNotEmpty()
            ) {
                val configCopy = sConfig.copy()

                configCopy.isEnabled = isEnabled ?: sConfig.isEnabled
                configCopy.isProcessedSpanned = isProcessedSpanned ?: sConfig.isProcessedSpanned
                configCopy.isAutoRemeasureText = isAutoRemeasureText ?: sConfig.isAutoRemeasureText
                configCopy.injectHint = injectHint ?: sConfig.injectHint
                configCopy.cjkSpacingRatio = cjkSpacingRatio ?: sConfig.cjkSpacingRatio

                if (excludePatterns.isNotEmpty()) {
                    configCopy.excludePatterns.clear()
                    configCopy.excludePatterns.addAll(excludePatterns)
                }

                sConfig = configCopy
            }
        }

        instance.clearRealTimePanguText()
        if (!sConfig.isEnabled) {
            val listenerKey = R.id.tag_pangu_text_attach_listener
            instance.getTag<View.OnAttachStateChangeListener>(listenerKey)?.also {
                instance.removeOnAttachStateChangeListener(it)
                instance.setTag(listenerKey, null)
            }
            return instance
        }

        instance.doOnAttachRepeatable(sConfig) {
            val shouldInjectHint = when (sConfig.injectHint) {
                PanguTextConfig.InjectHintMode.AUTO -> !it.hasOverriddenGetHint()
                PanguTextConfig.InjectHintMode.ALWAYS -> true
                PanguTextConfig.InjectHintMode.NEVER -> false
            }
            it.injectRealTimePanguText(injectHint = shouldInjectHint, config = sConfig)
        }

        return instance
    }

    /**
     * Check if the [TextView] has overridden [TextView.getHint].
     * @return [Boolean] `true` if overridden, otherwise `false`.
     */
    private fun TextView.hasOverriddenGetHint(): Boolean {
        if (javaClass == classOf<TextView>()) return false

        return overriddenGetHintCache.getOrPut(javaClass) {
            val declaringClass = asResolver()
                .optional(silent = true)
                .firstMethodOrNull {
                    name = "getHint"
                    emptyParameters()
                    superclass()
                }?.self?.declaringClass

            declaringClass != null && declaringClass != classOf<TextView>()
        }
    }

    /** Copied from [View.doOnAttach]. */
    private inline fun <reified V : View> V.doOnAttachRepeatable(config: PanguTextConfig, crossinline action: (view: V) -> Unit) {
        if (!config.isEnabled) return

        val listenerKey = R.id.tag_pangu_text_attach_listener
        getTag<View.OnAttachStateChangeListener>(listenerKey)?.also {
            removeOnAttachStateChangeListener(it)
        }

        if (isAttachedToWindow) action(this)
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) {
                // Re-execute it every time to prevent layout re-creation problems
                // similar to [RecyclerView.Adapter] or [BaseAdapter] after reuse.
                if (config.isEnabled) action(view as V)
            }
            override fun onViewDetachedFromWindow(view: View) {}
        }

        setTag(listenerKey, listener)
        addOnAttachStateChangeListener(listener)
    }
}