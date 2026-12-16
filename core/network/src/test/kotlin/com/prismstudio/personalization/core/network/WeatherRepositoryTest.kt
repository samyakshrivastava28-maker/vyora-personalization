package com.prismstudio.personalization.core.network

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.prismstudio.personalization.core.database.AppDatabase
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var db: AppDatabase
    private var fakeNowMs = 1_000_000L

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
        server.shutdown()
    }

    @Test
    fun `fetches Open-Meteo with attribution and serves 30-min cache without second network call`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "current": {
                    "temperature_2m": 31.5,
                    "apparent_temperature": 33.2,
                    "relative_humidity_2m": 48,
                    "is_day": 1,
                    "weather_code": 2,
                    "wind_speed_10m": 12.4
                  },
                  "daily": {
                    "temperature_2m_max": [34.0],
                    "temperature_2m_min": [22.0]
                  }
                }
                """.trimIndent(),
            ),
        )

        val client = OpenMeteoClient(
            forecastBaseUrl = server.url("/v1/forecast").toString(),
            geocodingBaseUrl = server.url("/v1/search").toString(),
            nowMs = { fakeNowMs },
        )
        val repo = WeatherRepository(client, db.weatherCacheDao(), nowMs = { fakeNowMs })

        val first = repo.getWeather(28.6139, 77.2090, "New Delhi", "India")
        assertEquals(31.5, first.temperatureC, 0.01)
        assertEquals("Weather data by Open-Meteo.com", first.attribution)
        assertFalse(first.isStale)
        assertEquals(1, server.requestCount)

        // Within 30 min TTL -> served from Room cache
        fakeNowMs += 10L * 60L * 1000L
        val cached = repo.getWeather(28.6139, 77.2090, "New Delhi", "India")
        assertEquals(31.5, cached.temperatureC, 0.01)
        assertEquals(1, server.requestCount)

        // Past 30 min TTL + server returns 500 -> graceful stale fallback
        fakeNowMs += 25L * 60L * 1000L
        server.enqueue(MockResponse().setResponseCode(500))
        val stale = repo.getWeather(28.6139, 77.2090, "New Delhi", "India")
        assertTrue(stale.isStale)
        assertEquals(31.5, stale.temperatureC, 0.01)
    }
}
