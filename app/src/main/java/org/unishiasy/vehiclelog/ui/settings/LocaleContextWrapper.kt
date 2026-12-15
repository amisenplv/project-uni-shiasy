package org.unishiasy.vehiclelog.ui.settings

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

internal object LocaleContextWrapper {
    fun buildConfiguration(base: Context, language: AppLanguage): Configuration {
        val locale = Locale.forLanguageTag(language.tag)
        return Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLocales(LocaleList(locale))
            setLayoutDirection(locale)
        }
    }

    fun wrap(context: Context, language: AppLanguage = AppearancePreferences.readLanguage(context)): Context {
        return context.createConfigurationContext(buildConfiguration(context, language))
    }
}
