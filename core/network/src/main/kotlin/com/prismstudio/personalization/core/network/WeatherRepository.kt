package com.prismstudio.personalization.core.network

import com.prismstudio.personalization.core.database.WeatherCacheDao
import com.prismstudio.personalization.core.database.WeatherCacheEntity
import com.prismstudio.personalization.core.model.GeocodingLocation
import com.prismstudio.personalization.core.model.WeatherSnapshot
import java.util.Locale

class WeatherRepository(
    private val remote: WeatherRemoteClient,
    private val cacheDao: WeatherCacheDao,
    private val nowMs: () -> Long = System::currentTimeMillis,
) {
    suspend fun searchCity(query: String): Result<List<GeocodingLocation>> = runCatching {
        remote.searchCity(query)
    }

    suspend fun getWeather(
        latitude: Double,
        longitude: Double,
        cityName: String,
        country: String = "",
        forceRefresh: Boolean = false,
    ): WeatherSnapshot {
        val key = locationKey(latitude, longitude)
        val cached = cacheDao.getByLocationKey(key)
        val currentMs = nowMs()

        if (!forceRefresh && cached != null && (currentMs - cached.fetchedAtEpochMs) < CACHE_TTL_MS) {
            return cached.toSnapshot(isStale = false, errorMessage = null)
        }

        return runCatching {
            val fresh = remote.fetchForecast(latitude, longitude, cityName, country)
            cacheDao.upsert(fresh.toEntity(key))
            fresh
        }.getOrElse { err ->
            if (cached != null) {
                cached.toSnapshot(isStale = true, errorMessage = "Cached (offline: ${err.message})")
            } else {
                WeatherSnapshot(
                    latitude = latitude,
                    longitude = longitude,
                    cityName = cityName,
                    country = country,
                    temperatureC = 0.0,
                    fetchedAtEpochMs = currentMs,
                    isStale = true,
                    errorMessage = err.message ?: "Weather unavailable",
                    attribution = OpenMeteoClient.OPEN_METEO_ATTRIBUTION,
                )
            }
        }
    }

    companion object {
        const val CACHE_TTL_MS = 30L * 60L * 1000L

        fun locationKey(lat: Double, lon: Double): String =
            String.format(Locale.US, "%.3f,%.3f", lat, lon)
    }
}

private fun WeatherCacheEntity.toSnapshot(isStale: Boolean, errorMessage: String?) = WeatherSnapshot(
    latitude = latitude,
    longitude = longitude,
    cityName = cityName,
    country = country,
    temperatureC = temperatureC,
    apparentTempC = apparentTempC,
    humidityPct = humidityPct,
    windSpeedKmh = windSpeedKmh,
    weatherCode = weatherCode,
    isDay = isDay,
    dailyMinC = dailyMinC,
    dailyMaxC = dailyMaxC,
    fetchedAtEpochMs = fetchedAtEpochMs,
    isStale = isStale,
    errorMessage = errorMessage,
    attribution = attribution,
)

private fun WeatherSnapshot.toEntity(key: String) = WeatherCacheEntity(
    locationKey = key,
    latitude = latitude,
    longitude = longitude,
    cityName = cityName,
    country = country,
    temperatureC = temperatureC,
    apparentTempC = apparentTempC,
    humidityPct = humidityPct,
    windSpeedKmh = windSpeedKmh,
    weatherCode = weatherCode,
    isDay = isDay,
    dailyMinC = dailyMinC,
    dailyMaxC = dailyMaxC,
    fetchedAtEpochMs = fetchedAtEpochMs,
    attribution = attribution,
)
