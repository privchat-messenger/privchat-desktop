package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.LoopbackNetwork
import es.secureaudit.privchat.chat.MessageState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * «En persona» y el paquete con los servicios **reales** del escritorio
 * (docs/diseno-sin-internet.md §9): el almacén cifrado con frase, el
 * `RoutingTransport` que monta `ServiciosEscritorio`, los medios de
 * `mediosCercanos()` —la red local de verdad, por las interfaces de esta
 * máquina— y los mismos métodos que llama la ventana. Tor no se arranca: los
 * dos se emparejan por el bus en memoria, que hace de «internet», y luego se
 * corta.
 */
class EnPersonaEscritorioTest {

    private val servicios = mutableListOf<ServiciosEscritorio>()
    private val dirs = mutableListOf<File>()

    private fun montar(nombre: String): ServiciosEscritorio {
        val dir = directorioTemporalDePrueba("privchat-en-persona-$nombre")
        dirs.add(dir)
        val almacen = AlmacenEscritorio.estrenar(dir, "frase de prueba larga para el escritorio $nombre".toCharArray())
        val s = ServiciosEscritorio(almacen, displayName = nombre, relleno = false)
        s.engine.direccionesLocalesPermitidas = true
        // Solo el motor: arrancar() levantaría Tor, y esto va de no tener internet.
        s.engine.start()
        servicios.add(s)
        return s
    }

    @After
    fun limpiar() {
        servicios.forEach { runCatching { it.cerca.parar() }; runCatching { it.engine.close() } }
        LoopbackNetwork.unregisterAll()
        dirs.forEach { it.deleteRecursively() }
    }

    private fun espera(descripcion: String, ms: Long = 30_000, condicion: () -> Boolean) {
        val limite = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < limite) {
            if (condicion()) return
            Thread.sleep(150)
        }
        assertTrue("tiempo agotado esperando: $descripcion", condicion())
    }

    private fun mensajes(s: ServiciosEscritorio, peer: String) = s.engine.state.value.messages(peer)

    private fun direccion(s: ServiciosEscritorio) = s.engine.address

    @Test
    fun dosEscritoriosSeHablanPorLaRedLocalYSeLlevanUnPaquete() {
        val ana = montar("ana")
        val bruno = montar("bruno")
        assertTrue("en un PC hay red local", ana.cerca.tieneMedios)

        // Emparejados por el «internet» (el bus).
        bruno.engine.addContactFromInvitation(ana.engine.createInvitation("ana"), "Ana")
        bruno.engine.sendText(ana.engine.peerId, "hola")
        espera("el saludo") { mensajes(ana, bruno.engine.peerId).any { it.body == "hola" } }
        ana.engine.sendText(bruno.engine.peerId, "hola a ti")
        espera("la respuesta") { mensajes(bruno, ana.engine.peerId).any { it.body == "hola a ti" } }
        val dirAna = direccion(ana)
        val dirBruno = direccion(bruno)

        // Se va el internet.
        LoopbackNetwork.unregister(dirAna)
        LoopbackNetwork.unregister(dirBruno)

        // «Hablar en persona» con la duración de Ajustes, como hace la ventana.
        ana.preferencias.enPersonaMinutos = 15
        assertEquals(15, ana.preferencias.enPersonaMinutos)
        assertTrue(ana.encenderEnPersona(bruno.engine.peerId, dirBruno, ana.preferencias.enPersonaMinutos))
        assertTrue(bruno.encenderEnPersona(ana.engine.peerId, dirAna, 60))
        espera("el enlace por la red local de esta máquina", ms = 30_000) {
            ana.cerca.enlaceVivo(dirBruno) && bruno.cerca.enlaceVivo(dirAna)
        }
        assertFalse(ana.cerca.estado.value.sinMedio)

        ana.engine.sendText(bruno.engine.peerId, "en persona desde el escritorio")
        espera("llega por la red local") { mensajes(bruno, ana.engine.peerId).any { it.body == "en persona desde el escritorio" } }
        espera("y vuelve el ACK") {
            mensajes(ana, bruno.engine.peerId).first { it.body == "en persona desde el escritorio" }.state == MessageState.ACKED
        }

        // Se apaga el modo: sin enlace y sin internet, lo siguiente espera...
        ana.apagarEnPersona(dirBruno)
        bruno.apagarEnPersona(dirAna)
        espera("enlaces cerrados") { !ana.cerca.enlaceVivo(dirBruno) }
        ana.engine.sendText(bruno.engine.peerId, "en un paquete")
        Thread.sleep(800)
        assertFalse(mensajes(bruno, ana.engine.peerId).any { it.body == "en un paquete" })

        // ...y se lleva a mano.
        val creado = ana.engine.crearPaquete(bruno.engine.peerId)
        assertNotNull(creado)
        val importado = bruno.engine.importarPaquete(creado!!.fichero)
        assertNotNull(importado)
        assertEquals(ana.engine.peerId, importado!!.peerId)
        espera("el texto del paquete") { mensajes(bruno, ana.engine.peerId).any { it.body == "en un paquete" } }
    }
}
