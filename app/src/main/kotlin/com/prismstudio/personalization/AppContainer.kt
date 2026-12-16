package com.prismstudio.personalization

import android.content.Context
import com.prismstudio.personalization.core.common.DeviceCapabilities
import com.prismstudio.personalization.core.data.StudioProjectRepository
import com.prismstudio.personalization.core.data.UserPreferencesRepository
import com.prismstudio.personalization.core.data.WidgetInstanceRepository
import com.prismstudio.personalization.core.database.AppDatabase
import com.prismstudio.personalization.core.network.OpenMeteoClient
import com.prismstudio.personalization.core.network.PublicFeedClient
import com.prismstudio.personalization.core.network.WeatherRepository

class AppContainer(context: Context) {
    val database: AppDatabase by lazy { AppDatabase.create(context) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(context) }
    val deviceCapabilities: DeviceCapabilities by lazy { DeviceCapabilities.inspect(context) }
    val widgetInstanceRepository: WidgetInstanceRepository by lazy {
        WidgetInstanceRepository(database.widgetInstanceDao())
    }
    val studioProjectRepository: StudioProjectRepository by lazy {
        StudioProjectRepository(database.studioProjectDao())
    }
    val weatherRepository: WeatherRepository by lazy {
        WeatherRepository(OpenMeteoClient(), database.weatherCacheDao())
    }
    val publicFeedClient: PublicFeedClient by lazy { PublicFeedClient() }
}
