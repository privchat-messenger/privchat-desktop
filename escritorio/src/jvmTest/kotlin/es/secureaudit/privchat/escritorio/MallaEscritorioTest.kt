package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.LoopbackNetwork
import es.secureaudit.privchat.chat.MessageState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * La malla con los servicios **reales** del escritorio y los dos XIAO por
 * USB (docs/diseno-meshtastic.md §11, fase 3): `GestorMalla` → `abrirTuboMalla`
 * → `TuboSerie` → `TransporteMalla` dentro del `RoutingTransport` que monta
 * `ServiciosEscritorio`, y el motor marcando «por radio» y recibiendo el ACK.
 * Es la prueba de los dos teléfonos del 08-10, hecha entre dos escritorios.
 * Los dos se emparejan por el bus en memoria (el «internet»), que luego se
 * corta. No corre sola:
 *
 *     PRIVCHAT_MALLA_SERIE=COM4,COM5 gradlew :escritorio:jvmTest --tests '*MallaEscritorio*'
 */
class MallaEscritorioTest {

    private val servicios = mutableListOf<ServiciosEscritorio>()
    private val dirs = mutableListOf<File>()

    private fun montar(nombre: String): ServiciosEscritorio {
        val dir = directorioTemporalDePrueba("privchat-malla-$nombre")
        dirs.add(dir)
        val almacen = AlmacenEscritorio.estrenar(dir, "frase de prueba larga para el escritorio $nombre".toCharArray())
        val s = ServiciosEscritorio(almacen, displayName = nombre, relleno = false)
        s.engine.direccionesLocalesPermitidas = true
        s.engine.start()
        servicios.add(s)
        return s
    }

    @After
    fun limpiar() {
        servicios.forEach { runCatching { it.malla.parar() }; runCatching { it.cerca.parar() }; runCatching { it.engine.close() } }
        LoopbackNetwork.unregisterAll()
        dirs.forEach { it.deleteRecursively() }
    }

    private fun espera(descripcion: String, ms: Long, latido: () -> Unit = {}, condicion: () -> Boolean) {
        val limite = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < limite) {
            if (condicion()) return
            latido()
            Thread.sleep(500)
        }
        assertTrue("tiempo agotado esperando: $descripcion", condicion())
    }

    private fun mensajes(s: ServiciosEscritorio, peer: String) = s.engine.state.value.messages(peer)

    @Test
    fun dosEscritoriosSeHablanPorRadioConLosXiaoPorUsb() {
        val puertos = System.getenv("PRIVCHAT_MALLA_SERIE")
        assumeTrue("solo con PRIVCHAT_MALLA_SERIE", puertos != null)
        es.secureaudit.p2pmsg.Registro.sumidero = es.secureaudit.p2pmsg.SumideroConsola(es.secureaudit.p2pmsg.Registro.Nivel.INFO)
        val (puertoA, puertoB) = puertos!!.split(",").map { it.trim() }
        val ana = montar("ana")
        val bruno = montar("bruno")

        // Emparejados por el «internet» (el bus), con un cruce para que la
        // clave del par quede renovada (la malla exige la renovada, §5).
        bruno.engine.addContactFromInvitation(ana.engine.createInvitation("ana"), "Ana")
        bruno.engine.sendText(ana.engine.peerId, "hola")
        espera("el saludo", 30_000) { mensajes(ana, bruno.engine.peerId).any { it.body == "hola" } }
        ana.engine.sendText(bruno.engine.peerId, "hola a ti")
        espera("la respuesta", 30_000) { mensajes(bruno, ana.engine.peerId).any { it.body == "hola a ti" } }
        // La semilla del par viaja en la cola del relleno (§6.5 de «sin internet»): un relleno a mano por lado.
        espera("claves del par renovadas", 30_000, latido = { ana.engine.sendDummy(bruno.engine.peerId); bruno.engine.sendDummy(ana.engine.peerId) }) {
            ana.engine.clavesCercaRenovadasCon(bruno.engine.peerId) != null && bruno.engine.clavesCercaRenovadasCon(ana.engine.peerId) != null
        }

        // Cada escritorio con su nodo por USB, como desde Ajustes → Malla.
        ana.malla.emparejar(GestorMalla.NodoVisto(puertoA, "USB $puertoA"))
        bruno.malla.emparejar(GestorMalla.NodoVisto(puertoB, "USB $puertoB"))
        ana.malla.encender(true)
        bruno.malla.encender(true)
        espera("los dos nodos listos por el puente serie", 60_000, latido = { ana.malla.mantenimiento(); bruno.malla.mantenimiento() }) {
            ana.malla.estado.value.conexion == GestorMalla.Conexion.LISTO && bruno.malla.estado.value.conexion == GestorMalla.Conexion.LISTO
        }
        val nodo = ana.malla.cliente!!
        println(">>> nodo de Ana: región ${es.secureaudit.privchat.malla.Meshtastic.nombreDeRegion(nodo.lora?.region ?: 0)}, firmware ${nodo.firmware}, nombre ${nodo.nombreLargo}, batería ${nodo.bateria}, propuesta de región ${ana.malla.regionPropuesta()}")
        assertTrue(ana.malla.transporte.nodoPuedeEmitir)

        // Se corta el «internet»: lo que sigue solo puede ir por radio.
        LoopbackNetwork.unregister(ana.engine.address)
        LoopbackNetwork.unregister(bruno.engine.address)

        val t0 = System.currentTimeMillis()
        ana.engine.sendText(bruno.engine.peerId, "por radio desde el escritorio")
        val latido = {
            ana.engine.processRetryTick(); bruno.engine.processRetryTick()
            ana.malla.mantenimiento(); bruno.malla.mantenimiento()
        }
        espera("el texto se marca «por radio»", 60_000, latido) {
            mensajes(ana, bruno.engine.peerId).any { it.body == "por radio desde el escritorio" && it.state == MessageState.POR_RADIO }
        }
        espera("llega a Bruno por LoRa", 420_000, latido) { mensajes(bruno, ana.engine.peerId).any { it.body == "por radio desde el escritorio" } }
        println(">>> llegó a Bruno por radio en ${(System.currentTimeMillis() - t0) / 1000} s")
        espera("y vuelve el ACK por radio", 420_000, latido) {
            mensajes(ana, bruno.engine.peerId).first { it.body == "por radio desde el escritorio" }.state == MessageState.ACKED
        }
        println(">>> entregado (ACK por radio) en ${(System.currentTimeMillis() - t0) / 1000} s; aire de Ana ${ana.malla.transporte.aire()}")
        assertEquals(MessageState.ACKED, mensajes(ana, bruno.engine.peerId).first { it.body == "por radio desde el escritorio" }.state)
    }
}
