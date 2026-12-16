package com.prismstudio.personalization

import android.content.Context
import com.prismstudio.personalization.core.common.DeviceCapabilities
import com.prismstudio.personalization.core.data.UserPreferencesRepository
import com.prismstudio.personalization.core.database.AppDatabase

class AppContainer(context: Context) {
    val database: AppDatabase by lazy { AppDatabase.create(context) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(context) }
    val deviceCapabilities: DeviceCapabilities by lazy { DeviceCapabilities.inspect(context) }
}
