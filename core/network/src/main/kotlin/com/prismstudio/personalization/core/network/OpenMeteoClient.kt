package com.prismstudio.personalization.core.network

import com.prismstudio.personalization.core.model.GeocodingLocation
import com.prismstudio.personalization.core.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

interface WeatherRemoteClient {
    suspend fun searchCity(query: String): List<GeocodingLocation>
    suspend fun fetchForecast(latitude: Double, longitude: Double, cityName: String, country: String = ""): WeatherSnapshot
}

class OpenMeteoClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build(),
    private val forecastBaseUrl: String = "https://api.open-meteo.com/v1/forecast",
    private val geocodingBaseUrl: String = "https://geocoding-api.open-meteo.com/v1/search",
    private val nowMs: () -> Long = System::currentTimeMillis,
) : WeatherRemoteClient {

    constructor() : this(
        client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build(),
    )

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun searchCity(query: String): List<GeocodingLocation> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val url = geocodingBaseUrl.toHttpUrl().newBuilder()
            .addQueryParameter("name", query.trim())
            .addQueryParameter("count", "5")
            .addQueryParameter("language", "en")
            .addQueryParameter("format", "json")
            .build()

        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Geocoding HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            val parsed = json.decodeFromString<GeocodingResponseDto>(body)
            parsed.results.orEmpty().map {
                GeocodingLocation(
                    id = it.id,
                    name = it.name,
                    country = it.country.orEmpty(),
                    admin1 = it.admin1,
                    latitude = it.latitude,
                    longitude = it.longitude,
                    timezone = it.timezone,
                )
            }
        }
    }

    override suspend fun fetchForecast(
        latitude: Double,
        longitude: Double,
        cityName: String,
        country: String,
    ): WeatherSnapshot = withContext(Dispatchers.IO) {
        val url = forecastBaseUrl.toHttpUrl().newBuilder()
            .addQueryParameter("latitude", latitude.toString())
            .addQueryParameter("longitude", longitude.toString())
            .addQueryParameter("current", "temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,wind_speed_10m")
            .addQueryParameter("daily", "temperature_2m_max,temperature_2m_min")
            .addQueryParameter("timezone", "auto")
            .build()

        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Open-Meteo HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            val dto = json.decodeFromString<ForecastResponseDto>(body)
            val current = dto.current ?: error("Missing current weather payload")
            WeatherSnapshot(
                latitude = latitude,
                longitude = longitude,
                cityName = cityName,
                country = country,
                temperatureC = current.temperature2m,
                apparentTempC = current.apparentTemperature,
                humidityPct = current.relativeHumidity2m,
                windSpeedKmh = current.windSpeed10m,
                weatherCode = current.weatherCode,
                isDay = current.isDay == 1,
                dailyMinC = dto.daily?.temperature2mMin?.firstOrNull() ?: current.temperature2m,
                dailyMaxC = dto.daily?.temperature2mMax?.firstOrNull() ?: current.temperature2m,
                fetchedAtEpochMs = nowMs(),
                isStale = false,
                errorMessage = null,
                attribution = OPEN_METEO_ATTRIBUTION,
            )
        }
    }

    companion object {
        const val OPEN_METEO_ATTRIBUTION = "Weather data by Open-Meteo.com"
    }
}

@Serializable
private data class GeocodingResponseDto(
    val results: List<GeocodingItemDto>? = null,
)

@Serializable
private data class GeocodingItemDto(
    val id: Long = 0L,
    val name: String = "",
    val country: String? = null,
    val admin1: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timezone: String? = null,
)

@Serializable
private data class ForecastResponseDto(
    val current: CurrentWeatherDto? = null,
    val daily: DailyWeatherDto? = null,
)

@Serializable
private data class CurrentWeatherDto(
    @kotlinx.serialization.SerialName("temperature_2m") val temperature2m: Double = 0.0,
    @kotlinx.serialization.SerialName("apparent_temperature") val apparentTemperature: Double = 0.0,
    @kotlinx.serialization.SerialName("relative_humidity_2m") val relativeHumidity2m: Int = 0,
    @kotlinx.serialization.SerialName("is_day") val isDay: Int = 1,
    @kotlinx.serialization.SerialName("weather_code") val weatherCode: Int = 0,
    @kotlinx.serialization.SerialName("wind_speed_10m") val windSpeed10m: Double = 0.0,
)

@Serializable
private data class DailyWeatherDto(
    @kotlinx.serialization.SerialName("temperature_2m_max") val temperature2mMax: List<Double>? = null,
    @kotlinx.serialization.SerialName("temperature_2m_min") val temperature2mMin: List<Double>? = null,
)
