package com.znk.offvocal.i18n

import com.znk.offvocal.domain.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class LocaleHelperTest {

    @Test
    fun systemSpanishVariantsResolveToSpanish() {
        assertEquals("es", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, "es"))
        assertEquals("es", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, "es-ES"))
        assertEquals("es", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, "es-MX"))
        assertEquals("es", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, "es-419"))
        assertEquals("es", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, "ES_AR"))
    }

    @Test
    fun systemEnglishAndUnsupportedLanguagesDefaultToEnglish() {
        assertEquals("en", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, "en"))
        assertEquals("en", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, "en-US"))
        assertEquals("en", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, "fr-FR"))
        assertEquals("en", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, "pt-BR"))
        assertEquals("en", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, "ja-JP"))
        assertEquals("en", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, "de"))
        assertEquals("en", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, ""))
        assertEquals("en", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, null))
    }

    @Test
    fun explicitSelectionOverridesSystemLanguage() {
        assertEquals("en", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.ENGLISH, "es-ES"))
        assertEquals("es", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SPANISH, "en-US"))
        assertEquals("es", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SPANISH, "fr-FR"))
    }
}
