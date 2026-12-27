package com.znk.offvocal.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import com.znk.offvocal.domain.model.AppLanguage
import java.util.Locale

object LocaleHelper {
    /**
     * Resolves the effective BCP-47 language tag ("en" or "es").
     * When set to SYSTEM, uses Spanish only if the system language is Spanish;
     * defaults to English for English and all other languages.
     */
    fun resolveEffectiveLanguageTag(language: AppLanguage, systemLanguageTag: String?): String {
        return when (language) {
            AppLanguage.ENGLISH -> "en"
            AppLanguage.SPANISH -> "es"
            AppLanguage.SYSTEM -> {
                val normalized = systemLanguageTag?.trim()?.lowercase(Locale.ROOT).orEmpty()
                if (normalized == "es" || normalized.startsWith("es-") || normalized.startsWith("es_")) {
                    "es"
                } else {
                    "en"
                }
            }
        }
    }

    fun getSystemLocale(): Locale {
        return Resources.getSystem().configuration.locales.get(0) ?: Locale.getDefault()
    }

    fun resolveLocale(language: AppLanguage, systemLocale: Locale = getSystemLocale()): Locale {
        val tag = resolveEffectiveLanguageTag(language, systemLocale.toLanguageTag())
        return Locale.forLanguageTag(tag)
    }

    fun applyLanguage(context: Context, language: AppLanguage): Context {
        val targetLocale = resolveLocale(language)
        val config = Configuration(context.resources.configuration)
        config.setLocale(targetLocale)
        return context.createConfigurationContext(config)
    }
}
