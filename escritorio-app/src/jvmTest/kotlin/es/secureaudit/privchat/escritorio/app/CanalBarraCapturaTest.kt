package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.canal_actualizar
import es.secureaudit.privchat.escritorio.app.recursos.canal_sondeo_fondo
import es.secureaudit.privchat.escritorio.app.recursos.opciones
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * Prueba final del 30-11 (visto en las apps de prueba): en la pantalla de un canal seguido,
 * «Actualizar» salía **sin icono** y «Opciones» **sin texto**, cuando en la cabecera de un chat los dos llevan icono y
 * nombre. Se pinta el canal de verdad (servicios y base de verdad, la demostración, sin Tor) y se mira que cada uno es
 * un botón con su nombre **y** con su icono. Deja la captura en build/capturas-canal.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class CanalBarraCapturaTest {

    /** El botón lleva un icono dentro: el icono decorativo deja una descripción (vacía) en el botón. */
    private val conIcono = SemanticsMatcher("lleva icono") { it.config.getOrNull(SemanticsProperties.ContentDescription) != null }

    @Test
    fun enUnCanalSeguidoActualizarYOpcionesLlevanIconoYNombreComoEnLosChats() {
        val dir = Files.createTempDirectory("privchat-canal-barra").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la barra del canal".toCharArray()))
        s.preferencias.condicionesAceptadas = true
        try {
            sembrarDemo(s, "es")
            // Los canales de la demostración (uno mío y uno que sigo), como en las capturas de la guía.
            val (_, seguido) = canalesDeDemoParaElDirecto(s)
            val sus = seguido?.let { s.canales.state.value.suscrito(it) }
            assertTrue("la demostración trae un canal seguido", sus != null)
            val actualizar = runBlocking { getString(Res.string.canal_actualizar) }
            val opciones = runBlocking { getString(Res.string.opciones) }
            runDesktopComposeUiTest(width = 1000, height = 600) {
                // Como la ventana de verdad (`Raiz`): el tema y, debajo, una `Surface`, que es la que da el color claro a
                // los textos sin color propio. Sin ella, el nombre del canal salía casi negro (prueba final del 30-11).
                setContent { TemaPrivChat { Surface(Modifier.fillMaxSize()) { PanelCanalSuscrito(s, sus!!) } } }
                waitForIdle()
                val salida = File("build/capturas-canal").apply { mkdirs() }
                val img = onRoot().captureToImage().toAwtImage()
                ImageIO.write(img, "png", File(salida, "barra-canal-seguido-pc.png"))
                // Y se lee: cada texto de la cabecera, a 4,5:1 o más.
                val fondo = runBlocking { getString(Res.string.canal_sondeo_fondo) }
                val medidas = CanalContrasteAppRealTest.contrasteDeLaCabecera(this, img, fondo)
                println("CONTRASTE barra: " + medidas.joinToString(" · ") { "«${it.first}» ${"%.1f".format(it.second)}:1" })
                for ((texto, c) in medidas) assertTrue("«$texto» con contraste ${"%.2f".format(c)}:1, menos de 4,5:1", c >= 4.5)
                onAllNodes(hasText(actualizar) and hasClickAction() and conIcono).assertCountEquals(1)
                onAllNodes(hasText(opciones) and hasClickAction() and conIcono).assertCountEquals(1)
                // Y los dos con su nombre a la vista (no solo para el lector de pantalla).
                onAllNodesWithText(actualizar).assertCountEquals(1)
                onAllNodesWithText(opciones).assertCountEquals(1)
            }
        } finally {
            s.close()
        }
    }
}
