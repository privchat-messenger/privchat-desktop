package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import io.github.jaredmdobson.concentus.OpusApplication
import io.github.jaredmdobson.concentus.OpusEncoder
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.sin

/**
 * La nota de voz de grupo **en la pantalla de verdad** del escritorio (la que
 * comparte con el iPhone), con los servicios de verdad —almacén cifrado
 * estrenado, motor— y mirando los píxeles (fase 1 de las llamadas en grupo,
 * docs/diseno-llamadas-grupo-y-directos.md §8 y §14.9). Sin Tor: no se llama
 * a `arrancar()`; lo que viaja se prueba en `NotaVozGrupoTorRealTest`.
 *
 * 1. El chat de un grupo, antes: solo texto.
 * 2. Se manda una nota de voz por el motor, como hace el compositor al soltar
 *    el micrófono; el chat se vuelve a pintar y **la zona de la lista cambia**:
 *    hay una burbuja nueva, y es la de audio (con su fichero cifrado detrás).
 * 3. El interruptor «Voz distorsionada» del grupo cambia el botón del
 *    micrófono del compositor.
 *
 * Deja las capturas en build/capturas-real para mirarlas a ojo.
 */
class NotaVozGrupoCapturaTest {

    private val salida = File("build/capturas-real").apply { mkdirs() }

    private fun servicios(nombre: String): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-$nombre").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para la captura real".toCharArray())
        val s = ServiciosEscritorio(almacen)
        s.preferencias.condicionesAceptadas = true
        return s
    }

    private fun pintar(ancho: Int, alto: Int, nombre: String, contenido: @androidx.compose.runtime.Composable () -> Unit): BufferedImage {
        val escena = ImageComposeScene(width = ancho, height = alto, density = Density(1f)) {
            TemaPrivChat { Box(Modifier.fillMaxSize()) { contenido() } }
        }
        try {
            var reloj = 0L
            var png = ByteArray(0)
            // Lo que se descifra fuera del hilo que pinta (la duración de la nota) necesita tiempo real.
            repeat(30) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(50)
            }
            File(salida, "$nombre.png").writeBytes(png)
            return javax.imageio.ImageIO.read(ByteArrayInputStream(png))
        } finally {
            escena.close()
        }
    }

    private fun nota(segundos: Int): ByteArray {
        val codificador = OpusEncoder(16_000, 1, OpusApplication.OPUS_APPLICATION_VOIP).apply { setBitrate(12_000) }
        val muxer = MuxerOgg(canales = 1, tasaEntrada = 16_000)
        val trama = ShortArray(320)
        val bufer = ByteArray(1500)
        var t = 0
        repeat(segundos * 50) {
            for (i in trama.indices) {
                trama[i] = (sin(2 * PI * 440.0 * t / 16_000.0) * 8_000).toInt().toShort()
                t++
            }
            val n = codificador.encode(trama, 0, trama.size, bufer, 0, bufer.size)
            muxer.paquete(bufer.copyOf(n))
        }
        return muxer.cerrar()
    }

    private fun distintos(a: BufferedImage, b: BufferedImage, x0: Int, x1: Int, y0: Int, y1: Int): Int {
        var n = 0
        for (y in y0 until y1 step 2) for (x in x0 until x1 step 2) if (a.getRGB(x, y) != b.getRGB(x, y)) n++
        return n
    }

    @Test
    fun laNotaDeVozSePintaEnElChatDelGrupoYElInterruptorCambiaElMicro() {
        val s = servicios("nota-grupo")
        try {
            sembrarDemo(s, "es")
            s.engine.seedDemoGrupo("Excursión", "Clara", "¿a qué hora salimos?", "A las nueve en la plaza", "allí estaré")
            s.engine.refresh()
            val gid = s.engine.state.value.grupos.first().groupId
            fun grupo() = s.engine.state.value.grupo(gid)!!
            fun mensajes() = s.engine.state.value.messages(gid)
            val contactos = s.engine.state.value.contacts
            assertTrue("el grupo de la demostración está activo y se puede escribir", grupo().puedoEscribir)

            val antes = pintar(900, 700, "grupo-antes-de-la-nota") {
                Conversacion(s, gid, esGrupo = true, soloLectura = false, mensajes = mensajes(), grupo = grupo(), contactos = contactos)
            }

            // Lo que hace el compositor al soltar el micrófono en un grupo.
            val sonido = nota(5)
            val id = s.engine.enviarNotaVozGrupo(gid, nombreNotaDeVoz(), sonido, duracionNotaMs(sonido))
            val propia = mensajes().firstOrNull { it.id == id }
            assertNotNull("la nota está en la conversación del grupo", propia)
            assertTrue("como adjunto de audio que se puede oír aquí", sePuedeOirAqui(propia!!.attachment!!.name))
            assertEquals(sonido.size.toLong(), propia.attachment!!.sizeBytes)

            val despues = pintar(900, 700, "grupo-con-nota-de-voz") {
                Conversacion(s, gid, esGrupo = true, soloLectura = false, mensajes = mensajes(), grupo = grupo(), contactos = contactos)
            }
            val cambio = distintos(antes, despues, 100, 880, 120, 560)
            assertTrue("con la nota, la lista del chat tiene que cambiar ($cambio píxeles distintos)", cambio > 1_500)

            // El interruptor del grupo: local, y cambia el icono del micrófono del compositor.
            s.engine.setVozDistorsionada(gid, true)
            assertTrue(grupo().vozDistorsionada)
            val distorsionada = pintar(900, 700, "grupo-voz-distorsionada") {
                Conversacion(s, gid, esGrupo = true, soloLectura = false, mensajes = mensajes(), grupo = grupo(), contactos = contactos)
            }
            if (Microfono.disponible) {
                val boton = distintos(despues, distorsionada, 820, 900, 620, 700)
                assertTrue("con la voz distorsionada el botón del micro cambia ($boton píxeles)", boton > 20)
            } else {
                println("NotaVozGrupoCapturaTest: sin micrófono en este equipo; el botón es «enviar», apagado")
            }
        } finally {
            s.close()
        }
    }
}
