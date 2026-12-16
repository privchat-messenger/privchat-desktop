package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.TorStatus
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * **El escritorio hablando con un telefono de verdad, por Tor de verdad.**
 *
 * Es la prueba que pide el criterio 2 de la fase 1
 * (docs/diseno-multiplataforma.md): que un escritorio y una app de Android
 * **sin actualizar** se hablen. No corre sola --sale a la red, tarda minutos y
 * necesita a alguien al otro lado--, se pide a mano:
 *
 * ```
 * gradlew :escritorio:test --tests "*InteropRealTest*" -Dprivchat.interop=1 \
 *     -Dprivchat.interop.minutos=15
 * ```
 *
 * Lo que hace, y por que en este orden:
 *
 * 1. Abre --o estrena-- un almacen **que se queda en disco**, no un temporal:
 *    el telefono guarda el contacto, y si la identidad cambiara en cada vuelta
 *    habria que volver a anadirlo cada vez.
 * 2. Levanta Tor y espera a que el servicio onion este publicado. Antes de eso
 *    no hay a donde escribir.
 * 3. Crea una invitacion y la deja en un fichero, que es de donde la recoge
 *    quien conduce el telefono.
 * 4. Espera un mensaje entrante, **contesta**, y espera a que su contestacion
 *    conste como entregada. Recibir no demuestra el camino de vuelta; el ACK
 *    del otro extremo, si.
 */
class InteropRealTest {

    /** Donde se guardan la invitacion y el onion para quien conduce el movil. */
    private val carpetaAvisos = File(System.getProperty("java.io.tmpdir"))

    @Test
    fun elEscritorioYUnTelefonoSeHablan() {
        if (System.getProperty("privchat.interop") != "1") {
            println("InteropRealTest: saltada (se pide con -Dprivchat.interop=1)")
            return
        }
        val minutos = System.getProperty("privchat.interop.minutos")?.toLongOrNull() ?: 15L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())

        // Por defecto, un almacen propio de la prueba. Con
        // `-Dprivchat.interop.dir` se puede apuntar **al perfil de la propia
        // aplicacion**, y entonces el contacto y la conversacion quedan dentro
        // de la ventana: es la unica forma de ensenar que el programa habla
        // con un telefono, y no solo su motor. La aplicacion tiene que estar
        // cerrada (hay un cerrojo de instancia, y con razon).
        val dir = System.getProperty("privchat.interop.dir")?.takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?: File(System.getProperty("user.home"), "privchat-interop")
        val frase = (System.getProperty("privchat.interop.frase")
            ?: "una frase larga de prueba para el escritorio").toCharArray()
        println("PERFIL: ${dir.absolutePath}")
        val almacen = if (AlmacenEscritorio.existe(dir)) {
            AlmacenEscritorio.abrir(dir, frase)
        } else {
            dir.mkdirs()
            AlmacenEscritorio.estrenar(dir, frase)
        }
        val servicios = ServiciosEscritorio(
            almacen,
            displayName = "Escritorio",
            logArti = System.getProperty("privchat.tor.log").orEmpty(),
        )
        try {
            servicios.arrancar()
            val limite = System.currentTimeMillis() + minutos * 60_000
            var estado: TorStatus = servicios.tor.status.value
            while (System.currentTimeMillis() < limite && estado !is TorStatus.Online) {
                Thread.sleep(5_000)
                estado = servicios.tor.status.value
            }
            assertTrue("Tor no publico el onion en $minutos min", estado is TorStatus.Online)
            val onion = (estado as TorStatus.Online).onionAddress
            println("ONION: $onion")

            // La invitacion, a un fichero: es lo que hay que teclear en el
            // telefono, y copiarla de la salida de Gradle seria pedir un error
            // de transcripcion en 8 000 caracteres.
            val invitacion = servicios.engine.createInvitation("Telefono de pruebas")
            val fichero = File(carpetaAvisos, "privchat-invitacion.txt")
            fichero.writeText(invitacion)
            println("INVITACION (${invitacion.length} caracteres) en ${fichero.absolutePath}")

            // 1) Que llegue algo.
            var entrante: String? = null
            var dequien: String? = null
            while (System.currentTimeMillis() < limite && entrante == null) {
                val estadoChat = servicios.engine.state.value
                for (c in estadoChat.contacts) {
                    val suyo = estadoChat.messages(c.peerId).lastOrNull { !it.outgoing }
                    if (suyo != null) {
                        entrante = suyo.body
                        dequien = c.peerId
                        break
                    }
                }
                if (entrante == null) Thread.sleep(5_000)
            }
            println("ENTRANTE: ${entrante ?: "(nada)"}")
            assertTrue("no llego ningun mensaje del telefono en $minutos min", entrante != null)

            // 2) Y que lo que se conteste llegue: el ACK es lo unico que
            //    demuestra el camino de vuelta.
            val respuesta = "pong desde el escritorio"
            servicios.engine.sendText(dequien!!, respuesta)
            var entregado = false
            while (System.currentTimeMillis() < limite && !entregado) {
                Thread.sleep(5_000)
                servicios.engine.processRetryTick(dequien)
                entregado = servicios.engine.state.value.messages(dequien)
                    .any { it.outgoing && it.body == respuesta && it.state.name in ENTREGADO }
            }
            println("RESPUESTA ENTREGADA: $entregado")
            assertTrue("la respuesta del escritorio no llego al telefono", entregado)
        } finally {
            servicios.close()
        }
    }

    private companion object {
        /**
         * El unico estado que significa «el otro extremo lo tiene».
         * `SENT_UNCONFIRMED` no vale: eso solo dice que salio de aqui, y es
         * justo lo que pasa cuando el camino de vuelta esta roto.
         */
        val ENTREGADO = setOf("ACKED")
    }
}
