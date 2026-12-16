package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.llamada_camara
import es.secureaudit.privchat.escritorio.app.recursos.sala_auriculares
import es.secureaudit.privchat.escritorio.app.recursos.sala_mantener
import es.secureaudit.privchat.escritorio.app.recursos.sala_salir
import es.secureaudit.privchat.escritorio.app.recursos.sala_se_ve
import es.secureaudit.privchat.llamada.EstadoEnlace
import es.secureaudit.privchat.llamada.EstadoSala
import es.secureaudit.privchat.llamada.ParticipanteSala
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.math.abs

/**
 * F-A de docs/diseno-vista-llamada.md (§3.1): teselas dinámicas. En una videollamada de grupo, todos los que hablan en un
 * mosaico cuyas teselas tienen la proporción de la imagen (4:3, sin franjas) y son lo más grandes que caben; en 1:1, el
 * otro grande y yo en un recuadro flotante que se arrastra a otra esquina; pulsar una tesela la fija. La lista de la
 * sala, en el panel «Personas». Sala de verdad (servicios y base, la demostración), a 1450×630, 1280×720 y 1920×1080,
 * con 1, 2, 4 y 9 personas; capturas en build/capturas-sala/galeria-*.png.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SalaGaleriaTest {

    private val salida = File("build/capturas-sala").apply { mkdirs() }
    private fun t(r: org.jetbrains.compose.resources.StringResource) = runBlocking { getString(r) }

    // ---------------- El cálculo, sin pantalla ----------------

    @Test
    fun elMosaicoEligeLasColumnasQueDanLaTeselaMasGrandeYSiempre4a3() {
        for ((w, h) in listOf(1400f to 400f, 1232f to 470f, 1872f to 800f, 380f to 600f)) {
            for (n in 1..12) {
                val m = mosaico(n, w, h)
                assertEquals("4:3 ($n en ${w}x$h)", 4f / 3f, m.ancho / m.alto, 0.001f)
                assertTrue("caben ($n en ${w}x$h): ${m.columnas}x${m.filas} de ${m.ancho}", m.columnas * m.ancho + 8 * (m.columnas - 1) <= w + 0.5f && m.filas * m.alto + 8 * (m.filas - 1) <= h + 0.5f)
                assertTrue("todas dentro", m.columnas * m.filas >= n)
                // Ninguna otra rejilla da teselas más grandes.
                for (c in 1..n) {
                    val f = (n + c - 1) / c
                    val otra = minOf((w - 8 * (c - 1)) / c, (h - 8 * (f - 1)) / f * 4f / 3f)
                    assertTrue("con $c columnas no sale más grande ($otra > ${m.ancho})", otra <= m.ancho + 0.01f)
                }
            }
        }
        // En una ventana ancha y baja, cuatro van en una fila; en una alta, en dos.
        assertEquals(4, mosaico(4, 1400f, 400f).columnas)
        assertEquals(2, mosaico(4, 600f, 600f).columnas)
        assertEquals("el recuadro del 1:1, un 20 % del ancho", 280f, anchoRecuadro(1400f), 0.01f)
    }

    // ---------------- La sala de verdad ----------------

    private class Sala(val s: ServiciosEscritorio, val gid: String, val otros: List<String>)

    private fun conSala(gente: Int, prueba: (Sala) -> Unit) {
        val dir = Files.createTempDirectory("privchat-sala-galeria").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la galeria".toCharArray()))
        try {
            sembrarDemo(s, "es")
            val contactos = s.engine.state.value.contacts.filter { !it.esPropio }.map { it.peerId }
            // Si la demostración no trae bastantes, los que faltan con un id inventado (salen con su id corto).
            val otros = (contactos + (1..12).map { "%032x".format(it.toLong() * 7919) }).take(gente - 1)
            val gid = s.engine.createGroup("Pruebas Videollamadas", contactos.take(maxOf(1, minOf(contactos.size, gente - 1))))
            prueba(Sala(s, gid, otros))
        } finally {
            s.close()
        }
    }

    private fun activa(sala: Sala, conCamara: (Int) -> Boolean, miCamara: Boolean = true) = EstadoSala.Activa(
        sala.gid, "0123456789abcdef0123456789abcdef", es.secureaudit.p2pmsg.comun.ahoraMs() - 95_000, esperando = sala.otros.isEmpty(),
        participantes = sala.otros.mapIndexed { i, id ->
            ParticipanteSala(
                id, EstadoEnlace.EN_CURSO, hablando = i == 0, silenciadoParaMi = false,
                bufferMs = 360, ocultadasPorMil = 12, caminos = 2, camara = conCamara(i),
            )
        },
        silenciado = true, distorsion = false, altavoz = false, hablo = true, puedoPasarAEscuchar = true,
        conVideo = true, videoDisponible = true, camara = miCamara, pantalla = false,
        camaras = sala.otros.indices.count(conCamara) + (if (miCamara) 1 else 0), puedoEncenderCamara = true,
    )

    private fun ComposeUiTest.limites(tag: String): Rect = onNode(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun ComposeUiTest.hay(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.guardar(nombre: String) = ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))
    private fun ComposeUiTest.textos(texto: String) = onAllNodes(hasText(texto), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }

    private val medidas = ArrayList<String>()

    private fun galeria(ancho: Int, alto: Int, gente: Int) = conSala(gente) { sala ->
        val imagenes = HashMap<String, StateFlow<ImageBitmap?>>()
        imagenes[sala.s.engine.peerId] = imagenDeDemoVideo(0)
        // Uno de cada tres sin cámara (sale su avatar).
        val conCamara: (Int) -> Boolean = { i -> i % 3 != 2 }
        sala.otros.forEachIndexed { i, id -> if (conCamara(i)) imagenes[id] = imagenDeDemoVideo(i + 1) }
        runDesktopComposeUiTest(width = ancho, height = alto) {
            setContent { TemaPrivChat { PantallaSalaPc(sala.s, activa(sala, conCamara), imagenes, alChat = {}) } }
            waitForIdle()
            val nombre = "galeria-${gente}p-${ancho}x$alto"
            guardar(nombre)
            val zona = limites("zona-video")
            val ids = listOf(sala.s.engine.peerId) + sala.otros
            if (gente == 2) {
                // 1:1: el otro, lo más grande que quepa en 4:3; yo, en el recuadro flotante abajo a la derecha.
                val otro = limites("tesela:" + sala.otros[0])
                val esperado = mosaico(1, zona.width, zona.height)
                assertEquals("el otro, 4:3 ($nombre)", 4f / 3f, otro.width / otro.height, 0.02f)
                assertEquals("el otro, lo más grande ($nombre)", esperado.ancho, otro.width, 1.5f)
                val recuadro = limites("recuadro-flotante")
                assertEquals("el recuadro, un 20 % ($nombre)", anchoRecuadro(zona.width), recuadro.width, 1.5f)
                assertTrue("abajo a la derecha ($nombre): $recuadro en $zona", recuadro.right > zona.right - 20 && recuadro.bottom > zona.bottom - 20)
                // Se arrastra arriba a la izquierda y se queda allí.
                onNode(hasTestTag("recuadro-flotante"), useUnmergedTree = true).performMouseInput {
                    moveTo(center)
                    press()
                    repeat(30) { moveBy(Offset(-zona.width * 0.7f / 30, -zona.height * 0.7f / 30)) }
                    release()
                }
                waitForIdle()
                val movido = limites("recuadro-flotante")
                assertTrue("arrastrado, arriba a la izquierda ($nombre): $movido", movido.left < zona.left + 20 && movido.top < zona.top + 20)
                guardar("$nombre-recuadro-movido")
                medidas += "$nombre: el otro ${otro.width.toInt()}x${otro.height.toInt()} en una zona de ${zona.width.toInt()}x${zona.height.toInt()} · recuadro ${recuadro.width.toInt()}x${recuadro.height.toInt()}"
            } else {
                val esperado = mosaico(gente, zona.width, zona.height)
                for (id in ids) {
                    val r = limites("tesela:$id")
                    assertEquals("4:3, sin franjas ($nombre, $id)", 4f / 3f, r.width / r.height, 0.02f)
                    assertEquals("lo más grande que cabe ($nombre)", esperado.ancho, r.width, 1.5f)
                    assertTrue("dentro de la zona ($nombre): $r en $zona", r.left >= zona.left - 0.5f && r.right <= zona.right + 0.5f && r.top >= zona.top - 0.5f && r.bottom <= zona.bottom + 0.5f)
                }
                medidas += "$nombre: ${esperado.columnas}x${esperado.filas} teselas de ${esperado.ancho.toInt()}x${esperado.alto.toInt()} en una zona de ${zona.width.toInt()}x${zona.height.toInt()}"
                if (gente == 4) {
                    // Pulsar una tesela la fija: grande, y las demás al lado o debajo.
                    onNode(hasTestTag("tesela:" + sala.otros[1]), useUnmergedTree = true).performClick()
                    waitForIdle()
                    val fija = limites("tesela:" + sala.otros[1])
                    val otra = limites("tesela:" + sala.otros[0])
                    assertTrue("la fijada, mucho más grande ($nombre): $fija frente a $otra", fija.width > otra.width * 2)
                    guardar("$nombre-fijada")
                    onNode(hasTestTag("tesela:" + sala.otros[1]), useUnmergedTree = true).performClick()
                    waitForIdle()
                    assertEquals("y se suelta", esperado.ancho, limites("tesela:" + sala.otros[1]).width, 1.5f)
                }
            }
            // Los botones, enteros; la ayuda, plegada o no, con sus tres textos; «Personas» abre la lista.
            for (b in listOf(t(Res.string.sala_salir), t(Res.string.llamada_camara))) {
                val r = textos(b)
                assertTrue("el botón «$b» se ve entero ($nombre): $r", r.isNotEmpty() && r.all { it.bottom <= alto && it.top >= 0 })
            }
            if (hay("sala-ayuda")) {
                onNode(hasTestTag("sala-ayuda"), useUnmergedTree = true).performClick()
                waitForIdle()
            }
            for (texto in listOf(t(Res.string.sala_mantener), t(Res.string.sala_auriculares), t(Res.string.sala_se_ve))) {
                assertTrue("el texto de ayuda «${texto.take(25)}…» está ($nombre)", textos(texto).isNotEmpty())
            }
            onNode(hasTestTag("sala-personas"), useUnmergedTree = true).performClick()
            waitForIdle()
            assertTrue("«Personas» abre la lista ($nombre)", hay("panel-personas"))
            if (gente == 4 && ancho == 1450) guardar("$nombre-personas")
        }
        println("GALERIA " + medidas.last())
        System.getenv("PRIVCHAT_GALERIA_SALIDA")?.let { File(it).appendText(medidas.last() + "\n") }
    }

    @Test fun unaPersona1450x630() = galeria(1450, 630, 1)
    @Test fun dosPersonas1450x630() = galeria(1450, 630, 2)
    @Test fun cuatroPersonas1450x630() = galeria(1450, 630, 4)
    @Test fun nuevePersonas1450x630() = galeria(1450, 630, 9)
    @Test fun dosPersonas1280x720() = galeria(1280, 720, 2)
    @Test fun cuatroPersonas1280x720() = galeria(1280, 720, 4)
    @Test fun nuevePersonas1280x720() = galeria(1280, 720, 9)
    @Test fun dosPersonas1920x1080() = galeria(1920, 1080, 2)
    @Test fun cuatroPersonas1920x1080() = galeria(1920, 1080, 4)
    @Test fun nuevePersonas1920x1080() = galeria(1920, 1080, 9)

    @Test
    fun sinOtrosNoHayAbsurdos() {
        // Una persona sola esperando: su tesela, 4:3 y lo más grande que cabe.
        assertTrue(abs(mosaico(1, 1400f, 400f).alto - 400f) < 0.01f)
    }
}
