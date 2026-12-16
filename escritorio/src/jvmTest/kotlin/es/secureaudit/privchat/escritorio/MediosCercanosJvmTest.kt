package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.MedioRedLocal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Windows, Linux y macOS: «En persona» por la red local (docs/diseno-sin-internet.md §9). */
class MediosCercanosJvmTest {
    @Test
    fun enUnPcHayRedLocal() {
        val medios = mediosCercanos()
        // La red local siempre, y la primera; en un Linux con Bluetooth, además
        // el Bluetooth (opción A de docs/diseno-bluetooth-pc.md).
        assertTrue(medios.first() is MedioRedLocal)
        assertTrue(medios.size in 1..2)
        if (medios.size == 2) assertTrue(medios[1].nombre == "bluetooth-le")
    }
}
