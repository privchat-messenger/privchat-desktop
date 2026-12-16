package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.EstadoLlamada
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

/**
 * La pantalla de llamada del escritorio (docs/diseno-videollamadas.md §15.5),
 * pintada con los servicios de verdad y mirando los píxeles: entrante y en
 * curso. Deja las capturas en build/capturas-llamada para mirarlas a ojo.
 */
class LlamadaPcCapturaTest {

    private val salida = File("build/capturas-llamada").apply { mkdirs() }

    private fun pintar(nombre: String, contenido: @androidx.compose.runtime.Composable () -> Unit): java.awt.image.BufferedImage {
        val escena = ImageComposeScene(width = 1000, height = 720, density = Density(1f)) {
            TemaPrivChat { Box(Modifier.fillMaxSize()) { contenido() } }
        }
        try {
            var reloj = 0L
            var png = ByteArray(0)
            repeat(10) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
            }
            File(salida, "$nombre.png").writeBytes(png)
            return javax.imageio.ImageIO.read(ByteArrayInputStream(png))
        } finally {
            escena.close()
        }
    }

    @Test
    fun laLlamadaSePintaAPantallaCompletaConSusBotones() {
        val dir = Files.createTempDirectory("privchat-llamada-captura").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la llamada".toCharArray()))
        try {
            sembrarDemo(s, "es")
            val c = s.engine.state.value.contacts.first { !it.esPropio }
            val entrante = pintar("entrante") { PantallaLlamadaPc(s, EstadoLlamada.Entrante(c.peerId, false)) }
            val enCurso = pintar("en-curso") {
                PantallaLlamadaPc(
                    s,
                    EstadoLlamada.EnCurso(c.peerId, es.secureaudit.p2pmsg.comun.ahoraMs() - 83_000, false, false, true, 420, 20, 2),
                )
            }
            // El fondo es el degradado oscuro (azul/morado), no el tema de la app.
            val arriba = java.awt.Color(enCurso.getRGB(500, 20))
            assertTrue("fondo de llamada: $arriba", arriba.blue > arriba.green && arriba.blue > 60)
            // Botón de colgar rojo abajo a la derecha y de contestar verde en la entrante.
            fun hay(img: java.awt.image.BufferedImage, cond: (java.awt.Color) -> Boolean): Boolean {
                for (y in 560 until 700 step 3) for (x in 0 until 1000 step 3) if (cond(java.awt.Color(img.getRGB(x, y)))) return true
                return false
            }
            assertTrue("botón rojo de colgar", hay(enCurso) { it.red > 200 && it.green < 80 && it.blue < 80 })
            assertTrue("botón verde de contestar", hay(entrante) { it.green > 130 && it.red < 80 && it.blue < 120 })
        } finally {
            s.close()
        }
    }
}
