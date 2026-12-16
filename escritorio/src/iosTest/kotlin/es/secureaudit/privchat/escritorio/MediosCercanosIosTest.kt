package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.MedioBleIos
import es.secureaudit.p2pmsg.transport.MedioRedLocalIos
import es.secureaudit.p2pmsg.transport.TransporteCerca
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Desde la fase 2 de docs/diseno-sin-internet.md el iPhone tiene la red
 * local y Bluetooth: `mediosCercanos()` los da, y con ellos la cabecera y
 * Ajustes ofrecen «Hablar en persona». En el simulador Bluetooth no arranca
 * (no hay radio) y el transporte sigue con la red local.
 */
class MediosCercanosIosTest {
    @Test
    fun elIphoneTieneLaRedLocalYOfreceElModo() {
        val medios = mediosCercanos()
        assertEquals(2, medios.size)
        assertTrue(medios[0] is MedioRedLocalIos)
        assertTrue(medios[1] is MedioBleIos)
        val t = TransporteCerca("aaaa")
        medios.forEach(t::anadirMedio)
        assertTrue(t.tieneMedios)
    }
}
