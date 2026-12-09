package com.carcoststats.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VehicleBrandTest {
    @Test fun matchesMakeInName() {
        assertEquals("hyundai", VehicleBrands.fromName("Hyundai Creta")?.key)
        assertEquals("maruti", VehicleBrands.fromName("Maruti Suzuki Swift")?.key)
        assertEquals("suzuki", VehicleBrands.fromName("My Suzuki")?.key)
        assertEquals("mercedes", VehicleBrands.fromName("Mercedes-Benz C-Class")?.key)
    }
    @Test fun matchesModelWhenMakeMissing() {
        assertEquals("maruti", VehicleBrands.fromName("Swift")?.key)
        assertEquals("tata", VehicleBrands.fromName("my nexon")?.key)
        assertEquals("land_rover", VehicleBrands.fromName("Range Rover Sport")?.key)
        assertEquals("toyota", VehicleBrands.fromName("Innova Crysta")?.key)
    }
    @Test fun noFalsePositives() {
        assertNull(VehicleBrands.fromName("My Car"))
        assertNull(VehicleBrands.fromName(""))
        assertNull(VehicleBrands.fromName("Family wagon"))
    }
}
