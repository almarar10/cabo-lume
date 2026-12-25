package com.pixelweather.app.data

import com.pixelweather.app.model.DayForecast

interface WeatherRepository {
    suspend fun getTodayForecast(): DayForecast
}
