package com.pixelweather.app.data

import android.content.Context
import android.text.format.DateFormat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException

enum class TemperatureUnit { CELSIUS, FAHRENHEIT }

enum class WindUnit { KMH, MS, MPH, KNOTS }

@Serializable
data class Settings(
    val temperature: TemperatureUnit = TemperatureUnit.CELSIUS,
    val wind: WindUnit = WindUnit.KMH,
    val clock24h: Boolean = true,
    /** Moving scene. Without it the landscape is only drawn again when something changes. */
    val animations: Boolean = true,
    /** Short vibration when the hour changes. */
    val haptics: Boolean = true,
)

interface SettingsRepository {
    val settings: Flow<Settings>

    /** Throws [IOException] if they cannot be saved. */
    suspend fun save(settings: Settings)
}

/** Units of a [country] (ISO code), until the user chooses others. */
internal fun defaultSettings(country: String, clock24h: Boolean) = Settings(
    temperature = if (country in FAHRENHEIT_COUNTRIES) TemperatureUnit.FAHRENHEIT else TemperatureUnit.CELSIUS,
    wind = if (country in MPH_COUNTRIES) WindUnit.MPH else WindUnit.KMH,
    clock24h = clock24h,
)

private val FAHRENHEIT_COUNTRIES = setOf("US", "BS", "BZ", "FM", "KY", "LR", "MH", "PW")
private val MPH_COUNTRIES = FAHRENHEIT_COUNTRIES + "GB"

class StoredSettings internal constructor(
    private val store: DataStore<Preferences>,
    private val defaults: () -> Settings = { Settings() },
) : SettingsRepository {

    override val settings: Flow<Settings> = store.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it.settings() }
        .distinctUntilChanged()

    override suspend fun save(settings: Settings) {
        store.edit { it[SETTINGS] = json.encodeToString(settings) }
    }

    private fun Preferences.settings(): Settings {
        val saved = this[SETTINGS] ?: return defaults()
        return try {
            json.decodeFromString(saved)
        } catch (_: IllegalArgumentException) {
            defaults()
        }
    }

    companion object {
        private val SETTINGS = stringPreferencesKey("settings")

        /** An option of another version of the app falls back to its default. */
        private val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

        fun create(context: Context): StoredSettings {
            val app = context.applicationContext
            return StoredSettings(app.weatherDataStore) {
                defaultSettings(app.phoneCountry(), DateFormat.is24HourFormat(app))
            }
        }
    }
}
