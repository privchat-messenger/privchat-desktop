package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.canal_actualizar
import es.secureaudit.privchat.escritorio.app.recursos.canal_sondeo_fondo
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Prueba final del 30-11: en la captura de `CanalBarraCapturaTest` el nombre del canal y «Actualizar en segundo
 * plano» salían casi negros sobre la cabecera oscura. Aquí se pinta **la app de verdad** (`Raiz`, la misma raíz que
 * la ventana de `Principal.kt`, con la demostración y el tema oscuro, abierta en el canal que se sigue) y se mide con
 * los puntos de la imagen el contraste de cada texto de la cabecera: tiene que llegar a 4,5:1 (WCAG AA).
 * Deja la captura en build/capturas-canal.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class CanalContrasteAppRealTest {

    @Test
    fun enLaAppRealConTemaOscuroLosTextosDeLaCabeceraDelCanalSeLeen() {
        val dir = Files.createTempDirectory("privchat-canal-contraste").toFile()
        val actualizar = runBlocking { getString(Res.string.canal_actualizar) }
        val fondo = runBlocking { getString(Res.string.canal_sondeo_fondo) }
        runDesktopComposeUiTest(width = 1180, height = 700) {
            setContent {
                Raiz(
                    Fichero(dir.absolutePath), hayNativa = false, estrenarDePrueba = true, demoDePrueba = "es",
                    pantallaDePrueba = "canal-seguido", aparienciaDePrueba = "v1;tema=oscuro",
                )
            }
            waitUntil(timeoutMillis = 90_000) { hayTexto(fondo) && hayTexto(actualizar) }
            waitForIdle()
            val img = onRoot().captureToImage().toAwtImage()
            val salida = File("build/capturas-canal").apply { mkdirs() }
            ImageIO.write(img, "png", File(salida, "barra-canal-seguido-app-real-oscuro.png"))
            val medidas = contrasteDeLaCabecera(this, img, fondo)
            println("CONTRASTE app real, tema oscuro: " + medidas.joinToString(" · ") { "«${it.first}» ${"%.1f".format(it.second)}:1" })
            assertTrue("hay textos en la cabecera: $medidas", medidas.size >= 3)
            for ((texto, c) in medidas) assertTrue("«$texto» con contraste ${"%.2f".format(c)}:1, menos de 4,5:1", c >= 4.5)
        }
    }

    private fun SemanticsNodeInteractionsProvider.hayTexto(t: String) =
        onAllNodes(SemanticsMatcher("texto $t") { n -> n.config.getOrElseNullable(SemanticsProperties.Text) { null }?.any { it.text == t } == true }, useUnmergedTree = true)
            .fetchSemanticsNodes().isNotEmpty()

    companion object {
        /**
         * El contraste de cada texto de la cabecera del canal (lo que queda por encima del final de la fila de
         * [fondoTexto] más un margen): el color más repetido en su rectángulo es el fondo, y el punto más lejano a él,
         * la letra.
         */
        fun contrasteDeLaCabecera(p: SemanticsNodeInteractionsProvider, img: BufferedImage, fondoTexto: String): List<Pair<String, Double>> {
            val textos = p.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
            val fila = textos.first { n -> n.config[SemanticsProperties.Text].any { it.text == fondoTexto } }.boundsInRoot
            return textos.filter { it.boundsInRoot.bottom <= fila.bottom + 30f && it.boundsInRoot.width > 4f }
                .map { n -> n.config[SemanticsProperties.Text].joinToString { it.text } to contraste(img, n.boundsInRoot) }
        }

        fun contraste(img: BufferedImage, r: Rect): Double {
            val x0 = max(0, r.left.toInt()); val y0 = max(0, r.top.toInt())
            val x1 = min(img.width, r.right.toInt()); val y1 = min(img.height, r.bottom.toInt())
            val cuenta = HashMap<Int, Int>()
            for (y in y0 until y1) for (x in x0 until x1) { val c = img.getRGB(x, y) and 0xFFFFFF; cuenta[c] = (cuenta[c] ?: 0) + 1 }
            val fondo = cuenta.maxBy { it.value }.key
            val letra = cuenta.keys.maxBy { distancia(it, fondo) }
            val (a, b) = luminancia(fondo) to luminancia(letra)
            return (max(a, b) + 0.05) / (min(a, b) + 0.05)
        }

        private fun distancia(a: Int, b: Int): Int {
            val dr = (a shr 16 and 255) - (b shr 16 and 255); val dg = (a shr 8 and 255) - (b shr 8 and 255); val db = (a and 255) - (b and 255)
            return dr * dr + dg * dg + db * db
        }

        private fun luminancia(c: Int): Double {
            fun canal(v: Int): Double { val s = v / 255.0; return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4) }
            return 0.2126 * canal(c shr 16 and 255) + 0.7152 * canal(c shr 8 and 255) + 0.0722 * canal(c and 255)
        }
    }
}
