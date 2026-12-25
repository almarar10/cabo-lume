package com.pixelweather.app.data

import com.pixelweather.app.model.CurrentWeather
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.decodeFromJsonElement

/** The two Open-Meteo endpoints: https://open-meteo.com/en/docs and /en/docs/geocoding-api. */
internal class OpenMeteoApi(
    private val client: HttpClient,
    /** For the names of the places. It can change while the app is open. */
    private val language: () -> String = { "en" },
) {

    /** Raw body, so that it can be saved as received. Read it with [parseForecast]. */
    suspend fun forecast(city: City): String = client.get(FORECAST_URL) {
        parameter("latitude", city.latitude)
        parameter("longitude", city.longitude)
        parameter("hourly", HOURLY)
        parameter("daily", "sunrise,sunset,daylight_duration")
        parameter("timezone", city.timezone ?: "auto")
        // ISO times keep one UTC offset for the whole response, which breaks the days the clock changes.
        parameter("timeformat", "unixtime")
        // A day of margin before: the server cuts days with that same fixed offset. After, all it gives.
        parameter("past_days", 1)
        parameter("forecast_days", 16)
    }.bodyAsText()

    fun parseForecast(body: String): ForecastResponse = json.decodeFromString(body)

    /** One request for all the [cities]. */
    suspend fun currentWeather(cities: List<City>): Map<Long, CurrentWeather> {
        val body = client.get(FORECAST_URL) {
            parameter("latitude", cities.joinToString(",") { it.latitude.toString() })
            parameter("longitude", cities.joinToString(",") { it.longitude.toString() })
            parameter("current", "temperature_2m,weather_code,is_day")
        }.bodyAsText()
        // A list, unless there is only one place.
        val element = json.parseToJsonElement(body)
        val places = (element as? JsonArray ?: listOf(element)).map { json.decodeFromJsonElement<CurrentResponse>(it) }
        require(places.size == cities.size) { "Asked for ${cities.size} places and got ${places.size}" }
        return cities.zip(places).mapNotNull { (city, place) ->
            val current = place.current
            val temperature = current.temperature ?: return@mapNotNull null
            city.id to CurrentWeather(temperature, weatherConditionOf(current.weatherCode), current.isDay != 0)
        }.toMap()
    }

    suspend fun searchCities(name: String): List<City> {
        val body = client.get(GEOCODING_URL) {
            parameter("name", name)
            parameter("count", SEARCH_RESULTS)
            parameter("language", language())
            parameter("format", "json")
        }.bodyAsText()
        return json.decodeFromString<GeocodingResponse>(body).results.map {
            City(it.id, it.name, it.latitude, it.longitude, it.timezone, it.country, it.admin1)
        }
    }

    companion object {
        private const val FORECAST_URL = "https://api.open-meteo.com/v1/forecast"
        private const val HOURLY = "temperature_2m,weather_code,apparent_temperature,dew_point_2m," +
            "relative_humidity_2m,precipitation_probability,precipitation,pressure_msl,visibility," +
            "uv_index,cloud_cover,wind_speed_10m,wind_gusts_10m,wind_direction_10m"
        private const val GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search"
        private const val SEARCH_RESULTS = 10
        private const val TIMEOUT_MILLIS = 10_000L

        private val json = Json { ignoreUnknownKeys = true }

        /** Settings every client needs, whatever its engine. */
        fun HttpClientConfig<*>.configure() {
            // An HTTP error is a failure, not a body to parse.
            expectSuccess = true
            install(HttpTimeout) { requestTimeoutMillis = TIMEOUT_MILLIS }
        }
    }
}

@Serializable
internal data class ForecastResponse(
    @SerialName("utc_offset_seconds") val utcOffsetSeconds: Int,
    val timezone: String,
    val hourly: Hourly,
    val daily: Daily,
    val elevation: Double? = null,
) {
    /** Parallel lists. Times are seconds since 1970 and values can be missing. */
    @Serializable
    data class Hourly(
        val time: List<Long>,
        @SerialName("temperature_2m") val temperature: List<Double?>,
        @SerialName("weather_code") val weatherCode: List<Int?>,
        @SerialName("apparent_temperature") val feelsLike: List<Double?> = emptyList(),
        @SerialName("dew_point_2m") val dewPoint: List<Double?> = emptyList(),
        @SerialName("relative_humidity_2m") val humidity: List<Double?> = emptyList(),
        @SerialName("precipitation_probability") val precipitationProbability: List<Double?> = emptyList(),
        val precipitation: List<Double?> = emptyList(),
        @SerialName("pressure_msl") val pressure: List<Double?> = emptyList(),
        val visibility: List<Double?> = emptyList(),
        @SerialName("uv_index") val uvIndex: List<Double?> = emptyList(),
        @SerialName("cloud_cover") val cloudCover: List<Double?> = emptyList(),
        @SerialName("wind_speed_10m") val windSpeed: List<Double?> = emptyList(),
        @SerialName("wind_gusts_10m") val windGusts: List<Double?> = emptyList(),
        @SerialName("wind_direction_10m") val windDirection: List<Double?> = emptyList(),
    )

    @Serializable
    data class Daily(
        val time: List<Long>,
        val sunrise: List<Long?>,
        val sunset: List<Long?>,
        @SerialName("daylight_duration") val daylightSeconds: List<Double?>,
    )
}

@Serializable
private data class CurrentResponse(val current: Current) {
    @Serializable
    data class Current(
        @SerialName("temperature_2m") val temperature: Double?,
        @SerialName("weather_code") val weatherCode: Int?,
        @SerialName("is_day") val isDay: Int?,
    )
}

/** Empty fields are not sent, not even `results` when nothing matches. */
@Serializable
private data class GeocodingResponse(val results: List<Result> = emptyList()) {
    @Serializable
    data class Result(
        val id: Long,
        val name: String,
        val latitude: Double,
        val longitude: Double,
        val timezone: String? = null,
        val country: String? = null,
        val admin1: String? = null,
    )
}
