package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.TorStatus
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * **Historias por Tor de verdad, del telefono al escritorio** (fase 2 de
 * docs/diseno-reels.md). No corre sola: sale a la red, tarda minutos y
 * necesita un telefono con una historia viva al otro lado. Se pide a mano:
 *
 * ```
 * gradlew :escritorio:jvmTest --tests "*HistoriasRealTest*" -Dprivchat.historias=1 \
 *     -Dprivchat.historias.minutos=20
 * ```
 *
 * 1. Estrena (o abre) un almacen que se queda en disco, levanta Tor y deja la
 *    invitacion en un fichero para quien conduce el telefono.
 * 2. Espera un texto del telefono, y contesta: con ese texto el telefono
 *    aprende que este escritorio sabe recibir historias (FLAG_REELS) y le
 *    manda las que tenga vivas (regla de §5.1 del diseño).
 * 3. Espera a que llegue la historia, la marca como vista (local),
 *    reacciona y responde en privado citando el clip, y espera el ACK de la
 *    respuesta: el camino de vuelta con la cita, demostrado.
 */
class HistoriasRealTest {

    @Test
    fun unaHistoriaDelTelefonoLlegaAlEscritorioYSeContesta() {
        if (System.getProperty("privchat.historias") != "1") {
            println("HistoriasRealTest: saltada (se pide con -Dprivchat.historias=1)")
            return
        }
        val minutos = System.getProperty("privchat.historias.minutos")?.toLongOrNull() ?: 20L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val dir = System.getProperty("privchat.historias.dir")?.takeIf { it.isNotBlank() }
            ?.let { File(it) } ?: File(System.getProperty("user.home"), "privchat-historias")
        val frase = "una frase larga de prueba para el escritorio".toCharArray()
        println("PERFIL: ${dir.absolutePath}")
        val almacen = if (AlmacenEscritorio.existe(dir)) AlmacenEscritorio.abrir(dir, frase) else {
            dir.mkdirs()
            AlmacenEscritorio.estrenar(dir, frase)
        }
        val servicios = ServiciosEscritorio(almacen, displayName = "Escritorio", logArti = System.getProperty("privchat.tor.log").orEmpty())
        try {
            servicios.arrancar()
            val limite = System.currentTimeMillis() + minutos * 60_000
            var estado: TorStatus = servicios.tor.status.value
            while (System.currentTimeMillis() < limite && estado !is TorStatus.Online) {
                Thread.sleep(5_000)
                estado = servicios.tor.status.value
            }
            assertTrue("Tor no publico el onion en $minutos min", estado is TorStatus.Online)
            println("ONION: ${(estado as TorStatus.Online).onionAddress}")

            val fichero = File(System.getProperty("java.io.tmpdir"), "privchat-invitacion-historias.txt")
            fichero.writeText(servicios.engine.createInvitation("Telefono con historias"))
            println("INVITACION en ${fichero.absolutePath}")

            // 1) Un texto del telefono, y la contestacion que enseña el bit.
            var dequien: String? = null
            while (System.currentTimeMillis() < limite && dequien == null) {
                val e = servicios.engine.state.value
                dequien = e.contacts.firstOrNull { c -> e.messages(c.peerId).any { !it.outgoing } }?.peerId
                if (dequien == null) Thread.sleep(5_000)
            }
            assertTrue("no llego ningun texto del telefono", dequien != null)
            println("ENTRANTE de ${dequien!!.take(8)}")
            servicios.engine.sendText(dequien, "hola desde el escritorio 1.1.0")

            // 2) La historia.
            var autor = servicios.engine.state.value.historias.firstOrNull { it.peerId == dequien }
            while (System.currentTimeMillis() < limite && autor == null) {
                Thread.sleep(5_000)
                servicios.engine.processRetryTick(dequien)
                autor = servicios.engine.state.value.historias.firstOrNull { it.peerId == dequien }
            }
            assertTrue("la historia del telefono no llego en $minutos min", autor != null)
            val clip = autor!!.clips.first()
            println("HISTORIA: ${autor.clips.size} clip(s), pie «${clip.pie}», sin ver=${autor.sinVer}")
            val bytes = servicios.engine.readAttachment(clip.id)
            println("CLIP: ${bytes.size} bytes, ${String(bytes, 4, 4, Charsets.ISO_8859_1)}")
            assertTrue("el clip es un MP4", String(bytes, 4, 4, Charsets.ISO_8859_1) == "ftyp")
            assertTrue("no esta en la conversacion", servicios.engine.state.value.messages(dequien).none { it.attachment != null })

            // 3) Visto (local), reaccion y respuesta con cita; y el ACK de la respuesta.
            servicios.engine.marcarReelVisto(clip.id)
            assertTrue(servicios.engine.state.value.historias.first { it.peerId == dequien }.sinVer.not())
            servicios.engine.reaccionar(dequien, clip.id, "🔥")
            val respuesta = "vista desde el escritorio"
            servicios.engine.sendText(dequien, respuesta, replyTo = clip.id)
            val propia = servicios.engine.state.value.messages(dequien).first { it.body == respuesta }
            assertTrue("la cita apunta a la historia", propia.cita?.historia == true)
            var entregado = false
            while (System.currentTimeMillis() < limite && !entregado) {
                Thread.sleep(5_000)
                servicios.engine.processRetryTick(dequien)
                entregado = servicios.engine.state.value.messages(dequien).any { it.outgoing && it.body == respuesta && it.state.name == "ACKED" }
            }
            println("RESPUESTA ENTREGADA: $entregado")
            assertTrue("la respuesta con cita no llego al telefono", entregado)
        } finally {
            servicios.close()
        }
    }
}
