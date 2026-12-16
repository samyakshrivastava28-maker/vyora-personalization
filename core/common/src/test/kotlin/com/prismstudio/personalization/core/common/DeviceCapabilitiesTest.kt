package com.prismstudio.personalization.core.common

import com.prismstudio.personalization.core.model.QualityProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceCapabilitiesTest {

    @Test
    fun `low ram or gles2 device recommends low quality profile`() {
        assertEquals(
            QualityProfile.LOW,
            DeviceCapabilities.recommendQualityProfile(sdkInt = 31, totalRamMb = 3072, glesVersionMajor = 3),
        )
        assertEquals(
            QualityProfile.LOW,
            DeviceCapabilities.recommendQualityProfile(sdkInt = 34, totalRamMb = 8192, glesVersionMajor = 2),
        )
    }

    @Test
    fun `modern high ram device recommends high quality profile`() {
        assertEquals(
            QualityProfile.HIGH,
            DeviceCapabilities.recommendQualityProfile(sdkInt = 34, totalRamMb = 8192, glesVersionMajor = 3),
        )
    }
}
