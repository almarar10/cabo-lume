package com.pixelweather.app.data

import kotlinx.serialization.Serializable

/** A place with a forecast, as returned by the city search. */
@Serializable
data class City(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    /** Time zone database name, such as `Europe/Madrid`. Null lets the server resolve it. */
    val timezone: String? = null,
    val country: String? = null,
    /** First-level administrative area, to tell apart cities with the same name. */
    val region: String? = null,
) {
    companion object {
        /** Shown until the user chooses a city. */
        val DEFAULT = City(
            id = 3117735,
            name = "Madrid",
            latitude = 40.4165,
            longitude = -3.70256,
            timezone = "Europe/Madrid",
            country = "España",
            region = "Comunidad de Madrid",
        )
    }
}
