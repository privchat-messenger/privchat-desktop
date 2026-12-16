package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.llamada.FuentePantalla
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import javax.imageio.ImageIO
import javax.swing.SwingUtilities

/**
 * F-D de docs/diseno-vista-llamada.md (§3.4): el selector de «Compartir pantalla» con pestañas «Pantallas» y
 * «Ventanas», cada una con su miniatura, y «Una zona de la pantalla» aparte, con PrivChat minimizado mientras se
 * arrastra. Con fuentes de mentira: ninguna pantalla de nadie se captura. Capturas en build/capturas-sala/selector-*.png.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SelectorCompartirTest {

    private class Fuente(val que: String) : FuentePantalla

    private fun imagen(color: Int, w: Int, h: Int): ImageBitmap =
        BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).apply { for (y in 0 until h) for (x in 0 until w) setRGB(x, y, if ((x / 20 + y / 20) % 2 == 0) color else 0xffffff) }.toComposeImageBitmap()

    private class Falsas(override val ventanasDisponibles: Boolean) : FuentesCompartirPc {
        val zonas = CopyOnWriteArrayList<String>()
        override fun pantallas() = listOf(OpcionPantallaPc(1, 1920, 1080), OpcionPantallaPc(2, 2560, 1440))
        override fun ventanas() = listOf(
            VentanaSistemaPc(101, "Presupuesto 2027.ods — Hoja de cálculo", 1600, 900, false),
            VentanaSistemaPc(102, "Acta 30-11.odt — Editor", 1200, 900, false),
            VentanaSistemaPc(103, "Previsión del tiempo — Navegador", 1400, 900, true),
        )
        override fun miniaturaPantalla(p: OpcionPantallaPc, ancho: Int, alto: Int): ImageBitmap? = null
        override fun miniaturaVentana(v: VentanaSistemaPc, ancho: Int, alto: Int): ImageBitmap? = null
        override fun fuenteDePantalla(p: OpcionPantallaPc): FuentePantalla = Fuente("pantalla ${p.indice}")
        override fun fuenteDeVentana(v: VentanaSistemaPc): FuentePantalla = Fuente("ventana ${v.id}")
        override fun elegirZona(texto: String, alElegir: (FuentePantalla?) -> Unit) {
            zonas += texto
            alElegir(Fuente("zona"))
        }
    }

    private fun conMiniaturas(f: Falsas, prueba: SelectorCompartirTest.(FuentesCompartirPc) -> Unit) {
        val m1 = imagen(0x2b4c7e, 320, 180)
        val m2 = imagen(0x7a4b2a, 320, 180)
        val conImagenes = object : FuentesCompartirPc by f {
            override fun miniaturaPantalla(p: OpcionPantallaPc, ancho: Int, alto: Int) = if (p.indice == 1) m1 else m2
            override fun miniaturaVentana(v: VentanaSistemaPc, ancho: Int, alto: Int) = if (v.minimizada) null else imagen(0x2f6b52 + v.id.toInt(), 320, 200)
        }
        prueba(conImagenes)
    }

    private fun elegir(f: FuentesCompartirPc, pasos: androidx.compose.ui.test.ComposeUiTest.() -> Unit): List<String> {
        val compartidas = ArrayList<String>()
        runDesktopComposeUiTest(width = 900, height = 760) {
            setContent { TemaPrivChat { DialogoCompartirPantallaPc(alCerrar = {}, alCompartir = { compartidas += (it as Fuente).que }, fuentes = f) } }
            waitForIdle()
            pasos()
        }
        return compartidas
    }

    private fun androidx.compose.ui.test.ComposeUiTest.guardar(n: String) {
        File("build/capturas-sala").mkdirs()
        // El diálogo es su propia raíz: se captura la última.
        ImageIO.write(onAllNodes(androidx.compose.ui.test.isRoot()).onLast().captureToImage().toAwtImage(), "png", File("build/capturas-sala/$n.png"))
    }

    private fun androidx.compose.ui.test.ComposeUiTest.hay(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun pantallasYVentanasConMiniaturaYSeEligeUnaVentana() = conMiniaturas(Falsas(true)) { f ->
        val compartidas = elegir(f) {
            assertTrue("las dos pantallas", hay("opcion-compartir:p:1") && hay("opcion-compartir:p:2"))
            guardar("selector-pantallas")
            onNode(hasTestTag("pestana-compartir:1"), useUnmergedTree = true).performClick()
            waitForIdle()
            assertTrue("las tres ventanas", listOf(101, 102, 103).all { hay("opcion-compartir:v:$it") })
            onNode(hasTestTag("opcion-compartir:v:102"), useUnmergedTree = true).performClick()
            waitForIdle()
            guardar("selector-ventanas")
            onNode(hasTestTag("compartir-empezar"), useUnmergedTree = true).performClick()
            // La persona impaciente: «Empezar» otra vez no comparte otra vez.
            onNode(hasTestTag("compartir-empezar"), useUnmergedTree = true).performClick()
            waitForIdle()
        }
        assertEquals(listOf("ventana 102"), compartidas)
    }

    @Test
    fun laPantallaElegidaPorDefectoYLaZonaAparte() = conMiniaturas(Falsas(true)) { f ->
        assertEquals(listOf("pantalla 1"), elegir(f) { onNode(hasTestTag("compartir-empezar"), useUnmergedTree = true).performClick(); waitForIdle() })
        assertEquals(listOf("zona"), elegir(f) { onNode(hasTestTag("compartir-zona"), useUnmergedTree = true).performClick(); waitForIdle() })
    }

    @Test
    fun dondeNoSePuedenListarVentanasDiceNoDisponible() = conMiniaturas(Falsas(false)) { f ->
        elegir(f) {
            onNode(hasTestTag("pestana-compartir:1"), useUnmergedTree = true).performClick()
            waitForIdle()
            assertTrue("«No disponible»", hay("ventanas-no-disponible"))
            assertTrue("y ninguna ventana", !hay("opcion-compartir:v:101"))
            guardar("selector-ventanas-no-disponible")
        }
    }

    /** La zona se elige con PrivChat minimizado, y vuelve al acabar (también si se cancela). */
    @Test
    fun alElegirUnaZonaPrivChatSeMinimizaYVuelve() {
        val antesCapa = PantallaCompartidaPc.abrirCapa
        val antesMin = PantallaCompartidaPc.minimizarPrivChat
        val capas = CopyOnWriteArrayList<CapaElegirZona>()
        val hechos = CopyOnWriteArrayList<String>()
        PantallaCompartidaPc.abrirCapa = { capas += it; hechos += "capa" }
        PantallaCompartidaPc.minimizarPrivChat = { hechos += "minimiza"; { hechos += "vuelve" } }
        try {
            val elegidas = CopyOnWriteArrayList<FuentePantalla?>()
            PantallaCompartidaPc.elegirZona("arrastra") { elegidas += it; hechos += "elegida" }
            SwingUtilities.invokeAndWait { }
            assertEquals(listOf("minimiza", "capa"), hechos.toList())
            SwingUtilities.invokeAndWait { capas[0].soltarParaPrueba(Rectangle(10, 20, 800, 600)) }
            assertEquals(listOf("minimiza", "capa", "vuelve", "elegida"), hechos.toList())
            // Cancelar también la devuelve.
            hechos.clear()
            PantallaCompartidaPc.elegirZona("arrastra") { elegidas += it; hechos += "elegida" }
            SwingUtilities.invokeAndWait { }
            SwingUtilities.invokeAndWait { capas[1].soltarParaPrueba(null) }
            assertEquals(listOf("minimiza", "capa", "vuelve", "elegida"), hechos.toList())
            assertEquals(null, elegidas.last())
        } finally {
            PantallaCompartidaPc.abrirCapa = antesCapa
            PantallaCompartidaPc.minimizarPrivChat = antesMin
        }
    }
}
