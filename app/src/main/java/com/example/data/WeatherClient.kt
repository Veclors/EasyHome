package com.example.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Zero-dependency Open-Meteo weather & city search client.
 * - Free, no API key required, no GPS permission required.
 * - Responses are tiny (~150 bytes for current weather) for low data/battery usage.
 */
class WeatherClient {

    data class CurrentWeather(
        val temperatureCelsius: Double,
        val weatherCode: Int,
        val isDay: Boolean,
    )

    fun fetchCurrentWeather(latitude: Double, longitude: Double): CurrentWeather? = runCatching {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$latitude&longitude=$longitude" +
            "&current=temperature_2m,weather_code,is_day&timezone=auto"
        val body = getJson(url) ?: return null
        val current = JSONObject(body).optJSONObject("current") ?: return null
        if (!current.has("temperature_2m")) return null
        CurrentWeather(
            temperatureCelsius = current.getDouble("temperature_2m"),
            weatherCode = current.optInt("weather_code", 0),
            isDay = current.optInt("is_day", 1) == 1,
        )
    }.getOrNull()

    fun searchCities(query: String): List<WeatherCityResult> = runCatching {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search" +
            "?name=$encoded&count=6&language=en&format=json"
        val body = getJson(url) ?: return emptyList()
        val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
        buildList(results.length()) {
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                if (name.isEmpty()) continue
                add(
                    WeatherCityResult(
                        name = name,
                        region = item.optString("admin1").trim(),
                        country = item.optString("country").trim(),
                        latitude = item.getDouble("latitude"),
                        longitude = item.getDouble("longitude"),
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun getJson(urlString: String): String? {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            useCaches = false
        }
        return try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val TIMEOUT_MS = 4500
        const val REFRESH_INTERVAL_MS = 45L * 60L * 1000L // 45 minutes
    }
}
