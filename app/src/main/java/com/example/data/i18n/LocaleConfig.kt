package com.example.data.i18n

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.os.ConfigurationCompat
import com.example.data.model.AppLanguage
import java.util.Locale

class LocalizedContextWrapper(
    base: Context,
    private val localizedResources: Resources
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
    override fun getAssets(): AssetManager = localizedResources.assets
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun Context.withLocale(language: AppLanguage): Context {
    val rawContext = (this as? LocalizedContextWrapper)?.baseContext ?: this
    val locale = Locale.forLanguageTag(language.code)
    val config = Configuration(rawContext.resources.configuration).apply {
        setLocale(locale)
        setLayoutDirection(locale)
    }
    val configContext = rawContext.createConfigurationContext(config)
    return LocalizedContextWrapper(rawContext, configContext.resources)
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.EN }

@Composable
fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val currentContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val activeLocaleLang = ConfigurationCompat.getLocales(baseConfig)[0]?.language
    val alreadyConfigured = currentContext is LocalizedContextWrapper && activeLocaleLang == language.code
    if (alreadyConfigured) {
        content()
        return
    }

    val rawContext = (currentContext as? LocalizedContextWrapper)?.baseContext ?: currentContext
    val locale = remember(language) { Locale.forLanguageTag(language.code) }
    val localizedConfig = remember(baseConfig, locale) {
        Configuration(baseConfig).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }
    val localizedContext = remember(rawContext, localizedConfig) {
        val configContext = rawContext.createConfigurationContext(localizedConfig)
        LocalizedContextWrapper(rawContext, configContext.resources)
    }
    val layoutDirection = if (language == AppLanguage.UR) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppLanguage provides language,
        LocalConfiguration provides localizedConfig,
        LocalContext provides localizedContext,
        LocalLayoutDirection provides layoutDirection,
        content = content
    )
}
