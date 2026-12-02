package mx.tec.sonrisas.asistencia.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DaycareGeofenceTest {
    private val lat = 25.6866
    private val lon = -100.3161

    @Test
    fun samePointIsZeroDistance() {
        assertEquals(0.0, DaycareGeofence.distanceMeters(lat, lon, lat, lon), 0.5)
    }

    @Test
    fun pointWithinRadiusIsInside() {
        // ~0.0003 grados de latitud ≈ 33 m, dentro de un radio de 150 m
        assertTrue(DaycareGeofence.isWithinRange(lat + 0.0003, lon, lat, lon, 150) == true)
    }

    @Test
    fun farPointIsOutside() {
        // Otra ciudad (CDMX): claramente fuera del radio
        assertFalse(DaycareGeofence.isWithinRange(19.4326, -99.1332, lat, lon, 150) == true)
    }

    @Test
    fun missingCoordinatesReturnsNull() {
        assertNull(DaycareGeofence.isWithinRange(lat, lon, null, null, 150))
    }
}
