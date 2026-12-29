package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.R
import kotlin.math.roundToInt

@Immutable
data class WeatherCityResult(
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
) {
    val displaySubtitle: String
        get() = listOf(region, country).filter { it.isNotBlank() }.joinToString(", ")
}

@Immutable
data class WeatherState(
    val cityName: String = "",
    val latitude: Double = Double.NaN,
    val longitude: Double = Double.NaN,
    val useFahrenheit: Boolean = false,
    val hasData: Boolean = false,
    val temperatureCelsius: Double = 0.0,
    val weatherCode: Int = 0,
    val isDay: Boolean = true,
    val lastUpdatedMs: Long = 0L,
    val isLoading: Boolean = false,
    val errorText: String? = null,
) {
    val hasCity: Boolean
        get() = cityName.isNotBlank() && !latitude.isNaN() && !longitude.isNaN()

    fun formattedTemperature(includeUnit: Boolean = false): String {
        val value = if (useFahrenheit) (temperatureCelsius * 9.0 / 5.0) + 32.0 else temperatureCelsius
        val rounded = value.roundToInt()
        return if (includeUnit) "$rounded°${if (useFahrenheit) "F" else "C"}" else "$rounded°"
    }

    @DrawableRes
    fun iconRes(): Int = when (weatherCode) {
        0 -> if (isDay) R.drawable.ic_weather_sun else R.drawable.ic_weather_moon
        1, 2, 3 -> R.drawable.ic_weather_cloud
        45, 48 -> R.drawable.ic_weather_fog
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> R.drawable.ic_weather_rain
        71, 73, 75, 77, 85, 86 -> R.drawable.ic_weather_snow
        95, 96, 99 -> R.drawable.ic_weather_storm
        else -> if (isDay) R.drawable.ic_weather_sun else R.drawable.ic_weather_moon
    }

    @StringRes
    fun conditionLabelRes(): Int = when (weatherCode) {
        0 -> if (isDay) R.string.weather_cond_clear else R.string.weather_cond_clear_night
        1, 2 -> R.string.weather_cond_partly_cloudy
        3 -> R.string.weather_cond_cloudy
        45, 48 -> R.string.weather_cond_fog
        51, 53, 55, 56, 57 -> R.string.weather_cond_drizzle
        61, 63, 65, 66, 67, 80, 81, 82 -> R.string.weather_cond_rain
        71, 73, 75, 77, 85, 86 -> R.string.weather_cond_snow
        95, 96, 99 -> R.string.weather_cond_storm
        else -> R.string.weather_cond_clear
    }
}
