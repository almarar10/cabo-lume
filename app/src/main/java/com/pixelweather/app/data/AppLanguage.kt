package com.pixelweather.app.data

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build

/**
 * This context in the language chosen for the app in the settings of Android. Activities already have
 * it, but the context of the application, which the widget and the repositories use, may not.
 */
internal fun Context.inAppLanguage(): Context {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val chosen = getSystemService(LocaleManager::class.java).applicationLocales
    if (chosen.isEmpty) return this
    return createConfigurationContext(Configuration(resources.configuration).apply { setLocales(chosen) })
}

/** Country of the phone (ISO code), whatever the language chosen for the app. */
internal fun Context.phoneCountry(): String {
    val locales = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Resources.getSystem().configuration.locales
    } else {
        getSystemService(LocaleManager::class.java).systemLocales
    }
    return locales[0].country
}
