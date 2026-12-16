@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.chat.AttachmentUi
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * §18.6 de docs/diseno-apariencia.md (O107, 15-11): el álbum de fotos. La
 * agrupación (quién va con quién) y el pintado de álbumes de 2, 3, 4 y 6
 * fotos en la `Conversacion` de verdad. Capturas en build/capturas-album.
 */
class AlbumFotosPcTest {

    private fun foto(id: String, segundos: Double, mio: Boolean = true, nombre: String = "foto-$id.jpg", pie: String = "", estado: MessageState = MessageState.ACKED) = MessageUi(
        id = id, outgoing = mio, body = "", attachment = AttachmentUi(id = "a$id", name = nombre, sizeBytes = 1000, pie = pie),
        replyTo = null, state = estado, attemptCount = 0, createdAt = 1_794_700_000.0 + segundos, time = "12:00",
    )

    private fun texto(id: String, segundos: Double) = MessageUi(
        id = id, outgoing = true, body = "texto", attachment = null, replyTo = null,
        state = MessageState.ACKED, attemptCount = 0, createdAt = 1_794_700_000.0 + segundos, time = "12:00",
    )

    @Test
    fun quienVaConQuien() {
        // Tres seguidas del mismo, en menos de 60 s: un álbum.
        assertEquals(listOf(0, 0, 0), agruparAlbumes(listOf(foto("1", 0.0), foto("2", 20.0), foto("3", 70.0))).toList())
        // 60 s o más entre una y la siguiente: corta.
        assertEquals(listOf(0, 0, 2), agruparAlbumes(listOf(foto("1", 0.0), foto("2", 10.0), foto("3", 70.0))).toList())
        // Otro remitente, un texto en medio, una pegatina o un GIF: corta.
        assertEquals(listOf(0, 1), agruparAlbumes(listOf(foto("1", 0.0), foto("2", 1.0, mio = false))).toList())
        assertEquals(listOf(0, 1, 2), agruparAlbumes(listOf(foto("1", 0.0), texto("t", 1.0), foto("2", 2.0))).toList())
        assertEquals(listOf(0, 1), agruparAlbumes(listOf(foto("1", 0.0), foto("2", 1.0, nombre = "pegatina-1.png"))).toList())
        assertEquals(listOf(0, 1), agruparAlbumes(listOf(foto("1", 0.0), foto("2", 1.0, nombre = "gif-1.gif"))).toList())
        // El pie va en la primera; una que no es la primera con pie empieza otro.
        assertEquals(listOf(0, 0, 2), agruparAlbumes(listOf(foto("1", 0.0, pie = "hola"), foto("2", 1.0), foto("3", 2.0, pie = "otro"))).toList())
        // El corte de «mensajes nuevos» también.
        assertEquals(listOf(0, 1), agruparAlbumes(listOf(foto("1", 0.0), foto("2", 1.0)), cortes = setOf("2")).toList())
        // El estado: si una falló o está en cola, eso; si no, el de la última.
        assertEquals(MessageState.FAILED, estadoDeAlbum(listOf(foto("1", 0.0), foto("2", 1.0, estado = MessageState.FAILED), foto("3", 2.0))))
        assertEquals(MessageState.PENDING, estadoDeAlbum(listOf(foto("1", 0.0, estado = MessageState.PENDING), foto("2", 1.0))))
        assertEquals(MessageState.ACKED, estadoDeAlbum(listOf(foto("1", 0.0), foto("2", 1.0))))
    }

    private fun jpg(color: Color, ancho: Int = 600, alto: Int = 800): ByteArray {
        val img = BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB)
        img.createGraphics().apply { this.color = color; fillRect(0, 0, ancho, alto); this.color = Color.WHITE; fillOval(ancho / 4, alto / 4, ancho / 2, alto / 2); dispose() }
        return ByteArrayOutputStream().also { ImageIO.write(img, "jpg", it) }.toByteArray()
    }

    @Test
    fun albumesDe2_3_4y6() = runDesktopComposeUiTest(width = 760, height = 2700) {
        val dir = Files.createTempDirectory("privchat-album").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para los álbumes".toCharArray()))
        s.preferencias.condicionesAceptadas = true
        try {
            s.engine.refresh()
            val notas = s.engine.state.value.notas ?: error("no hay «Mis notas»")
            val colores = listOf(Color(200, 90, 60), Color(60, 120, 200), Color(70, 160, 90), Color(180, 150, 40), Color(140, 70, 170), Color(40, 160, 160))
            fun album(n: Int, pie: String) {
                for (k in 0 until n) {
                    val limpia = Imagenes.procesarParaEnvio(jpg(colores[k % colores.size], if (k % 2 == 0) 600 else 900, if (k % 2 == 0) 800 else 600))
                    s.engine.sendAttachment(notas.peerId, limpia.nombre, limpia.jpeg, pie = if (k == 0) pie else "")
                }
            }
            album(2, "Dos fotos")
            s.engine.sendText(notas.peerId, "—")
            album(3, "Tres fotos")
            s.engine.sendText(notas.peerId, "—")
            album(4, "Cuatro fotos")
            s.engine.sendText(notas.peerId, "—")
            album(6, "Seis fotos: se ven cuatro y «+3»")
            s.engine.refresh()
            val mensajes = s.engine.state.value.messages(notas.peerId)
            val cabezas = agruparAlbumes(mensajes).toList()
            assertEquals("cuatro álbumes", 4, mensajes.indices.count { cabezas[it] == it && esFotoDeAlbum(mensajes[it]) })
            setContent {
                TemaPrivChat { Surface { Box(Modifier.fillMaxSize()) {
                    val estado by s.engine.state.collectAsState()
                    Conversacion(s, notas.peerId, esGrupo = false, soloLectura = false, mensajes = estado.messages(notas.peerId), contacto = notas)
                } } }
            }
            waitForIdle()
            Thread.sleep(2500)
            waitForIdle()
            assertTrue("falta el «+3» del álbum de seis", onAllNodesWithText("+3").fetchSemanticsNodes().isNotEmpty())
            for (pie in listOf("Dos fotos", "Tres fotos", "Cuatro fotos")) {
                assertEquals("el pie «$pie» va una vez, debajo del álbum", 1, onAllNodesWithText(pie).fetchSemanticsNodes().size)
            }
            val salida = File("build/capturas-album").apply { mkdirs() }
            val raices = onAllNodes(isRoot())
            ImageIO.write(raices[raices.fetchSemanticsNodes().size - 1].captureToImage().toAwtImage(), "png", File(salida, "albumes-2-3-4-6.png"))
        } finally {
            s.close()
        }
    }
}
