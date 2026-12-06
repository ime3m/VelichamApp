package com.example.localization

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import com.example.domain.model.AppLanguage
import com.example.domain.model.TranslationLanguage
import com.example.domain.model.TranslationLanguageCatalog
import java.util.Locale

/**
 * Persists a lightweight synchronous mirror of the selected [AppLanguage], [TranslationLanguage],
 * and [showMeanings] so BroadcastReceivers, notification builders, and Activity context wrappers
 * can localize UI labels and religious meanings immediately without blocking on DataStore.
 */
object AppLocaleManager {

    private const val PREFS_NAME = "velicham_locale_sync"
    private const val KEY_APP_LANGUAGE = "app_language_code"
    private const val KEY_TRANSLATION_LANGUAGE = "translation_language_code"
    private const val KEY_SHOW_MEANINGS = "show_meanings"

    fun saveLanguageSync(context: Context, language: AppLanguage) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_LANGUAGE, language.code)
            .apply()
    }

    fun getSavedLanguageSync(context: Context): AppLanguage {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_APP_LANGUAGE, null)
        return AppLanguage.fromCode(raw) ?: AppLanguage.ENGLISH
    }

    fun saveTranslationLanguageSync(context: Context, language: TranslationLanguage) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TRANSLATION_LANGUAGE, language.code)
            .apply()
    }

    fun getSavedTranslationLanguageSync(context: Context): TranslationLanguage {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TRANSLATION_LANGUAGE, null)
        return TranslationLanguageCatalog.fromCode(raw) ?: TranslationLanguageCatalog.ENGLISH
    }

    fun saveShowMeaningsSync(context: Context, showMeanings: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOW_MEANINGS, showMeanings)
            .apply()
    }

    fun getSavedShowMeaningsSync(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_MEANINGS, true)
    }

    fun clearForTesting(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    fun buildLocalizedConfiguration(baseConfig: Configuration, language: AppLanguage): Configuration {
        val locale = language.toLocale()
        return Configuration(baseConfig).apply {
            setLocale(locale)
            setLocales(LocaleList(locale))
            setLayoutDirection(locale)
        }
    }

    /**
     * Wraps [base] with a configuration-localized Context whose Resources resolve `res/values-<lang>/`
     * while preserving Activity delegation for `startActivity` and `findActivity()`.
     */
    fun createLocalizedContext(base: Context, language: AppLanguage): Context {
        val localizedConfig = buildLocalizedConfiguration(base.resources.configuration, language)
        val configContext = base.createConfigurationContext(localizedConfig)
        return LocalizedActivityAwareContextWrapper(base = base, localizedConfigContext = configContext)
    }

    fun localizedContextFromSaved(context: Context): Context {
        val saved = getSavedLanguageSync(context)
        return createLocalizedContext(context, saved)
    }
}

/**
 * Keeps Activity context semantics (e.g. startActivity without forcing NEW_TASK, window lookup)
 * while delegating `getResources()` and `getAssets()` to the locale-configured context.
 */
private class LocalizedActivityAwareContextWrapper(
    private val base: Context,
    private val localizedConfigContext: Context
) : ContextWrapper(base) {

    override fun getResources(): Resources = localizedConfigContext.resources

    override fun startActivity(intent: Intent?) {
        base.startActivity(intent)
    }
}

tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}
