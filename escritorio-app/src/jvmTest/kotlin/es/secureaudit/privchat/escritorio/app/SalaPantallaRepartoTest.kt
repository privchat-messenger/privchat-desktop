package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.llamada_camara
import es.secureaudit.privchat.escritorio.app.recursos.sala_auriculares
import es.secureaudit.privchat.escritorio.app.recursos.sala_mantener
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_boton
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_tapada
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_lo_que_ven
import es.secureaudit.privchat.escritorio.app.recursos.sala_salir
import es.secureaudit.privchat.escritorio.app.recursos.sala_se_ve
import es.secureaudit.privchat.llamada.EstadoEnlace
import es.secureaudit.privchat.llamada.EstadoSala
import es.secureaudit.privchat.llamada.ParticipanteSala
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * Prueba final del 30-11, segunda ronda (visto en una videollamada con la pantalla compartida):
 *
 * 1. **Quien mira**: la pantalla de otro salía de 315×175 en una ventana de 1450×630, con su webcam de 60×45 y mucho
 *    sitio para los textos de ayuda. Ahora la pantalla se queda con el alto, las cámaras van al lado (o debajo) y son
 *    grandes, la ayuda se pliega sin quitarse, los botones se ven enteros y se ve que se puede ampliar. A 1450×630,
 *    1280×720 y 1920×1080, con capturas en build/capturas-sala.
 * 2. **Quien comparte**: ve lo que ven los demás en su tesela y, si PrivChat tapa la mayor parte, se le dice.
 *
 * Con los servicios y un grupo de verdad en la base (la demostración), como `SalaPcCapturaTest`.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SalaPantallaRepartoTest {

    private val salida = File("build/capturas-sala").apply { mkdirs() }

    private fun t(r: org.jetbrains.compose.resources.StringResource) = runBlocking { getString(r) }

    /** Una hoja de 1280×720 con cifras: lo que comparte el otro. */
    private fun hoja(): ImageBitmap = BufferedImage(1280, 720, BufferedImage.TYPE_INT_RGB).apply {
        val g = createGraphics()
        g.color = java.awt.Color.WHITE; g.fillRect(0, 0, 1280, 720)
        g.color = java.awt.Color(40, 40, 40); g.font = java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 14)
        for (f in 0 until 30) for (c in 0 until 10) g.drawString("%,.2f".format((f * 37 + c * 11) * 13.7), 10 + c * 125, 22 + f * 23)
        g.dispose()
    }.toComposeImageBitmap()

    private class Sala(val s: ServiciosEscritorio, val otro: String, val gid: String)

    private fun conSala(prueba: (Sala) -> Unit) {
        val dir = Files.createTempDirectory("privchat-sala-reparto").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para el reparto".toCharArray()))
        try {
            sembrarDemo(s, "es")
            val otro = s.engine.state.value.contacts.first { !it.esPropio }.peerId
            val gid = s.engine.createGroup("Pruebas Videollamadas", listOf(otro))
            prueba(Sala(s, otro, gid))
        } finally {
            s.close()
        }
    }

    private fun activa(sala: Sala, otroCamara: Boolean, otroPantalla: Boolean, miCamara: Boolean, miPantalla: Boolean) = EstadoSala.Activa(
        sala.gid, "0123456789abcdef0123456789abcdef", es.secureaudit.p2pmsg.comun.ahoraMs() - 321_000, esperando = false,
        participantes = listOf(
            ParticipanteSala(
                sala.otro, EstadoEnlace.EN_CURSO, hablando = true, silenciadoParaMi = false,
                bufferMs = 360, ocultadasPorMil = 12, caminos = 2, camara = otroCamara, pantalla = otroPantalla,
            ),
        ),
        silenciado = true, distorsion = false, altavoz = false, hablo = true, puedoPasarAEscuchar = true,
        conVideo = true, videoDisponible = true, camara = miCamara, pantalla = miPantalla,
        camaras = listOf(otroCamara, otroPantalla, miCamara, miPantalla).count { it },
        puedoEncenderCamara = true,
    )

    private fun ComposeUiTest.limites(tag: String): Rect = onNode(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun ComposeUiTest.limitesDeTexto(texto: String): List<Rect> =
        onAllNodes(hasText(texto), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }

    private fun ComposeUiTest.guardar(nombre: String) {
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))
    }

    /** Lo que se mide de un reparto, en una línea para los papeles. */
    private val medidas = ArrayList<String>()

    private fun reparto(ancho: Int, alto: Int) = conSala { sala ->
        val imagenes: Map<String, StateFlow<ImageBitmap?>> = mapOf(
            ID_PANTALLA + sala.otro to MutableStateFlow(hoja()),
            sala.otro to imagenDeDemoVideo(2),
            sala.s.engine.peerId to imagenDeDemoVideo(0),
        )
        runDesktopComposeUiTest(width = ancho, height = alto) {
            setContent {
                TemaPrivChat {
                    PantallaSalaPc(sala.s, activa(sala, otroCamara = true, otroPantalla = true, miCamara = true, miPantalla = false), imagenes, alChat = {})
                }
            }
            waitForIdle()
            guardar("reparto-${ancho}x$alto")
            val pantalla = limites("tesela:" + ID_PANTALLA + sala.otro)
            // La imagen (16:9) dentro de su tesela, entera: su alto es el menor de los dos.
            val altoImagen = minOf(pantalla.height, pantalla.width * 9f / 16f)
            val camaraOtro = limites("tesela:" + sala.otro)
            val camaraMia = limites("tesela:" + sala.s.engine.peerId)
            val compacta = onAllNodes(hasTestTag("sala-ayuda"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            medidas += "${ancho}x$alto: imagen de la pantalla ${pantalla.width.toInt()}x${altoImagen.toInt()} (${(altoImagen * 100 / alto).toInt()} % del alto) · " +
                "cámara del otro ${camaraOtro.width.toInt()}x${camaraOtro.height.toInt()} · la mía ${camaraMia.width.toInt()}x${camaraMia.height.toInt()} · " +
                (if (compacta) "ayuda plegada" else "ayuda a la vista")
            assertTrue("la pantalla se queda con el alto: ${medidas.last()}", altoImagen >= alto * 0.5f)
            for (c in listOf(camaraOtro, camaraMia)) {
                assertTrue("cámaras de al menos 120×90 (antes 60×45): ${medidas.last()}", c.width >= 120f && c.height >= 90f)
            }
            // Los botones, enteros dentro de la ventana.
            fun botonesEnteros(cuando: String) {
                for (b in listOf(t(Res.string.sala_salir), t(Res.string.llamada_camara), t(Res.string.sala_pantalla_boton))) {
                    val r = limitesDeTexto(b)
                    assertTrue("$cuando: el botón «$b» está", r.isNotEmpty())
                    assertTrue("$cuando: el botón «$b» se ve entero: $r", r.all { it.top >= 0f && it.bottom <= alto && it.left >= 0f && it.right <= ancho })
                }
            }
            botonesEnteros("plegada o no")
            // Se ve que la pantalla se amplía; y se amplía.
            assertTrue("dice «Pulsa para ampliar»", onAllNodes(hasTestTag("pulsa-para-ampliar"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
            // La ayuda: ningún texto se quita. Plegada, se despliega y están los tres; con ellos, los botones siguen enteros.
            if (compacta) {
                assertTrue("plegada, no está la de la barra espaciadora", limitesDeTexto(t(Res.string.sala_mantener)).isEmpty())
                onNode(hasTestTag("sala-ayuda"), useUnmergedTree = true).performClick()
                waitForIdle()
                guardar("reparto-${ancho}x$alto-ayuda-abierta")
            }
            for (texto in listOf(t(Res.string.sala_mantener), t(Res.string.sala_auriculares), t(Res.string.sala_se_ve))) {
                val r = limitesDeTexto(texto)
                assertTrue("el texto de ayuda «${texto.take(30)}…» está: $r", r.isNotEmpty())
                assertTrue("y se ve: $r", r.all { it.bottom <= alto + 0.5f })
            }
            botonesEnteros("con la ayuda abierta")
            if (compacta) {
                onNode(hasTestTag("sala-ayuda"), useUnmergedTree = true).performClick()
                waitForIdle()
            }
            // F-B: pantalla completa con su botón (un clic en la imagen es de la lupa; el doble clic, también vale).
            onNode(hasTestTag("pulsa-para-ampliar"), useUnmergedTree = true).performClick()
            waitForIdle()
            assertTrue("pulsar la amplía", onAllNodes(hasTestTag("pantalla-ampliada"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
            guardar("reparto-${ancho}x$alto-ampliada")
        }
        println("REPARTO " + medidas.last())
        System.getenv("PRIVCHAT_REPARTO_SALIDA")?.let { File(it).appendText(medidas.last() + "\n") }
    }

    @Test
    fun enLaVentanaDeLaKaliDe1450x630LaPantallaSeQuedaConElAlto() = reparto(1450, 630)

    @Test
    fun en1280x720LaPantallaSeQuedaConElAlto() = reparto(1280, 720)

    @Test
    fun maximizadaEn1920x1080LaPantallaSeQuedaConElAlto() = reparto(1920, 1080)

    /** Quien comparte ve lo que se manda y, si PrivChat tapa la mayor parte (llega en negro), se le dice debajo. */
    @Test
    fun quienComparteVeLoQueSeMandaYSiPrivChatLoTapaSeLeDice() = conSala { sala ->
        // Lo que se manda: casi todo negro (la ventana de PrivChat tapada) con una franja de escritorio.
        val vista = BufferedImage(480, 270, BufferedImage.TYPE_INT_RGB).apply {
            val g = createGraphics(); g.color = java.awt.Color(30, 90, 160); g.fillRect(0, 0, 480, 270)
            g.color = java.awt.Color.BLACK; g.fillRect(0, 0, 480, 240); g.dispose()
        }.toComposeImageBitmap()
        val imagenes: Map<String, StateFlow<ImageBitmap?>> = mapOf(
            ID_PANTALLA + sala.s.engine.peerId to MutableStateFlow(vista),
            sala.s.engine.peerId to imagenDeDemoVideo(0),
            sala.otro to imagenDeDemoVideo(2),
        )
        val tapado = MutableStateFlow(900)
        val aviso = t(Res.string.sala_pantalla_tapada)
        runDesktopComposeUiTest(width = 1280, height = 720) {
            setContent {
                TemaPrivChat {
                    PantallaSalaPc(
                        sala.s, activa(sala, otroCamara = true, otroPantalla = false, miCamara = true, miPantalla = true), imagenes,
                        tapadoDePrueba = tapado,
                    )
                }
            }
            waitForIdle()
            guardar("vista-previa-tapada")
            val mia = limites("tesela:" + ID_PANTALLA + sala.s.engine.peerId)
            assertTrue("mi pantalla tiene su tesela con lo que se manda: $mia", mia.width > 100f && mia.height > 60f)
            assertTrue("tapada al 90 %: se dice", limitesDeTexto(aviso).isNotEmpty())
            // F-C: su rótulo dice lo que es.
            assertTrue("rótulo «Lo que ven los demás»", limitesDeTexto(t(Res.string.sala_pantalla_lo_que_ven)).isNotEmpty())
            tapado.value = 300
            waitForIdle()
            guardar("vista-previa-sin-tapar")
            assertTrue("tapada al 30 %: no se dice", limitesDeTexto(aviso).isEmpty())
        }
    }
}
