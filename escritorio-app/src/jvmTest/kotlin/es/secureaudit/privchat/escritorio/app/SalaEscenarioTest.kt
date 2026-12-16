package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.EstadoEnlace
import es.secureaudit.privchat.llamada.EstadoSala
import es.secureaudit.privchat.llamada.ParticipanteSala
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * F-B de docs/diseno-vista-llamada.md (§3.2), quien mira lo compartido: el escenario se queda con el área y las cámaras
 * de la tira son de al menos 200×150; la tira se esconde y vuelve; pantalla completa con su botón o con doble clic, y
 * Esc o doble clic vuelven; la lupa amplía con la rueda y «1:1» vuelve; con un fotograma grande llegando, «Actualizando…»
 * encima del último bueno. Sala de verdad (la demostración); capturas en build/capturas-sala/escenario-*.png.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SalaEscenarioTest {

    private val salida = File("build/capturas-sala").apply { mkdirs() }

    private fun hoja(): ImageBitmap = BufferedImage(1280, 720, BufferedImage.TYPE_INT_RGB).apply {
        val g = createGraphics()
        g.color = java.awt.Color.WHITE; g.fillRect(0, 0, 1280, 720)
        g.color = java.awt.Color(40, 40, 40); g.font = java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 14)
        for (f in 0 until 30) for (c in 0 until 10) g.drawString("%,.2f".format((f * 37 + c * 11) * 13.7), 10 + c * 125, 22 + f * 23)
        g.dispose()
    }.toComposeImageBitmap()

    private fun ComposeUiTest.limites(tag: String): Rect = onNode(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun ComposeUiTest.hay(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.guardar(nombre: String) = ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))

    private val medidas = ArrayList<String>()

    private fun escenario(ancho: Int, alto: Int) {
        val dir = Files.createTempDirectory("privchat-sala-escenario").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para el escenario".toCharArray()))
        try {
            sembrarDemo(s, "es")
            val otro = s.engine.state.value.contacts.first { !it.esPropio }.peerId
            val gid = s.engine.createGroup("Pruebas Videollamadas", listOf(otro))
            val e = EstadoSala.Activa(
                gid, "0123456789abcdef0123456789abcdef", es.secureaudit.p2pmsg.comun.ahoraMs() - 200_000, esperando = false,
                participantes = listOf(
                    ParticipanteSala(otro, EstadoEnlace.EN_CURSO, hablando = true, silenciadoParaMi = false, bufferMs = 360, ocultadasPorMil = 12, caminos = 2, camara = true, pantalla = true),
                ),
                silenciado = true, distorsion = false, altavoz = false, hablo = true, puedoPasarAEscuchar = true,
                conVideo = true, videoDisponible = true, camara = true, pantalla = false, camaras = 3, puedoEncenderCamara = true,
            )
            val imagenes: Map<String, StateFlow<ImageBitmap?>> = mapOf(
                ID_PANTALLA + otro to MutableStateFlow(hoja()), otro to imagenDeDemoVideo(2), s.engine.peerId to imagenDeDemoVideo(0),
            )
            val cargando = MutableStateFlow(0)
            val pantalla = "tesela:" + ID_PANTALLA + otro
            runDesktopComposeUiTest(width = ancho, height = alto) {
                setContent { TemaPrivChat { PantallaSalaPc(s, e, imagenes, alChat = {}, cargandoDePrueba = mapOf(otro to cargando)) } }
                waitForIdle()
                val n = "escenario-${ancho}x$alto"
                guardar(n)
                val zona = limites("zona-video")
                val esc = limites(pantalla)
                val camaras = listOf(limites("tesela:$otro"), limites("tesela:" + s.engine.peerId))
                medidas += "$n: zona ${zona.width.toInt()}x${zona.height.toInt()} · lo compartido ${esc.width.toInt()}x${esc.height.toInt()} · cámaras ${camaras.joinToString { "${it.width.toInt()}x${it.height.toInt()}" }}"
                for (c in camaras) assertTrue("cámaras de la tira de al menos 200×150 ($n): $c", c.width >= 199.5f && c.height >= 149.5f)
                // La tira se esconde: lo compartido se queda con todo; y vuelve.
                onNode(hasTestTag("ocultar-tira"), useUnmergedTree = true).performClick()
                waitForIdle()
                assertFalse("sin tira, no hay cámaras ($n)", hay("tesela:$otro"))
                val sinTira = limites(pantalla)
                assertTrue("y lo compartido crece ($n): $sinTira frente a $esc", sinTira.width > esc.width + 100)
                guardar("$n-tira-oculta")
                onNode(hasTestTag("ocultar-tira"), useUnmergedTree = true).performClick()
                waitForIdle()
                assertTrue("la tira vuelve ($n)", hay("tesela:$otro"))
                // Pantalla completa con el botón; Esc vuelve.
                onNode(hasTestTag("pulsa-para-ampliar"), useUnmergedTree = true).performClick()
                waitForIdle()
                assertTrue("el botón la pone a pantalla completa ($n)", hay("pantalla-ampliada"))
                guardar("$n-completa")
                onRoot().performKeyInput { pressKey(Key.Escape) }
                waitForIdle()
                assertFalse("Esc vuelve ($n)", hay("pantalla-ampliada"))
                // Y con doble clic, ida y vuelta.
                onNode(hasTestTag(pantalla), useUnmergedTree = true).performMouseInput { doubleClick() }
                waitForIdle()
                assertTrue("doble clic, a pantalla completa ($n)", hay("pantalla-ampliada"))
                onNode(hasTestTag("pantalla-ampliada"), useUnmergedTree = true).performMouseInput { doubleClick() }
                waitForIdle()
                assertFalse("doble clic otra vez, vuelve ($n)", hay("pantalla-ampliada"))
                // La lupa: la rueda amplía (sale «1:1»), y «1:1» vuelve.
                val lupa = "lupa:" + ID_PANTALLA + otro
                onNode(hasTestTag(lupa), useUnmergedTree = true).performMouseInput { moveTo(center); scroll(-3f) }
                waitForIdle()
                assertTrue("la rueda amplía ($n)", hay("$lupa:1a1"))
                guardar("$n-lupa")
                onNode(hasTestTag("$lupa:1a1"), useUnmergedTree = true).performClick()
                waitForIdle()
                assertFalse("«1:1» vuelve ($n)", hay("$lupa:1a1"))
                // Llega un fotograma grande: «Actualizando…» encima del último bueno, y se va al acabar.
                cargando.value = 90_000
                waitForIdle()
                assertTrue("«Actualizando…» ($n)", hay("actualizando:" + ID_PANTALLA + otro))
                guardar("$n-actualizando")
                cargando.value = 0
                waitForIdle()
                assertFalse("y se va ($n)", hay("actualizando:" + ID_PANTALLA + otro))
            }
        } finally {
            s.close()
        }
        println("ESCENARIO " + medidas.last())
        System.getenv("PRIVCHAT_ESCENARIO_SALIDA")?.let { File(it).appendText(medidas.last() + "\n") }
    }

    @Test fun en1450x630() = escenario(1450, 630)
    @Test fun en1280x720() = escenario(1280, 720)
    @Test fun en1920x1080() = escenario(1920, 1080)
}
