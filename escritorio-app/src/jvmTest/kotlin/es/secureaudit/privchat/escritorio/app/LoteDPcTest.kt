@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_mala
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_usar_desde_mensaje
import es.secureaudit.privchat.escritorio.app.recursos.qr_desde_fichero
import es.secureaudit.privchat.malla.MallaPropia
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * Lote D de docs/diseno-apariencia.md (14-11), en la pantalla de verdad:
 *
 * - O57: «Usar la malla de X» desde un mensaje pregunta antes de tocar el
 *   nodo (con el nombre de la malla y lo que hace su tipo), y cancelar no
 *   cambia nada; un enlace roto lo dice.
 * - O80: la pista del escáner va entre el visor y los botones de fichero y
 *   portapapeles.
 *
 * Capturas en build/capturas-lote-d.
 */
class LoteDPcTest {

    private fun t(r: StringResource, vararg a: Any) = runBlocking { getString(r, *a) }

    private fun servicios(): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-lote-d").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para el lote d".toCharArray()))
        s.preferencias.condicionesAceptadas = true
        return s
    }

    private fun DesktopComposeUiTest.capturar(nombre: String) {
        val salida = File("build/capturas-lote-d").apply { mkdirs() }
        val raices = onAllNodes(isRoot())
        val n = raices.fetchSemanticsNodes().size
        ImageIO.write(raices[n - 1].captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))
    }

    @Test
    fun usarUnaMallaDesdeUnMensajePreguntaAntes() = runDesktopComposeUiTest(width = 700, height = 600) {
        val s = servicios()
        try {
            sembrarDemo(s, "es")
            val contacto = s.engine.state.value.contacts.first { !it.esPropio }
            val malla = MallaPropia.nueva("Casa", aparte = true)
            var cerrado = false
            setContent { TemaPrivChat { Surface { UsarMallaDesdeMensajePc(s, contacto, malla.enlace()) { cerrado = true } } } }
            waitForIdle()
            capturar("1-usar-malla-pregunta")
            // El título y el botón dicen lo mismo; el texto, el nombre de la malla.
            assertTrue(onAllNodesWithText(t(Res.string.malla_propia_usar_desde_mensaje, contacto.name)).fetchSemanticsNodes().size == 2)
            assertTrue(onAllNodesWithText("«Casa»", substring = true).fetchSemanticsNodes().isNotEmpty())
            onNodeWithText(t(Res.string.cancel)).performClick()
            waitForIdle()
            assertTrue("cancelar cierra", cerrado)
            assertTrue("cancelar no la pone en uso", s.malla.propias.canalAsignado(contacto.peerId) == 0)
        } finally {
            s.close()
        }
    }

    @Test
    fun unEnlaceDeMallaRotoLoDice() = runDesktopComposeUiTest(width = 700, height = 400) {
        val s = servicios()
        try {
            sembrarDemo(s, "es")
            val contacto = s.engine.state.value.contacts.first { !it.esPropio }
            setContent { TemaPrivChat { Surface { UsarMallaDesdeMensajePc(s, contacto, MallaPropia.PREFIJO + "basura") {} } } }
            waitForIdle()
            onNodeWithText(t(Res.string.malla_propia_mala)).assertExists()
        } finally {
            s.close()
        }
    }

    @Test
    fun laPistaDelEscanerVaEntreElVisorYLosBotones() = runDesktopComposeUiTest(width = 600, height = 700) {
        setContent { TemaPrivChat { Surface { Column { VisorQr(alLeer = {}) { Text("PISTA DE PRUEBA") } } } } }
        waitForIdle()
        capturar("2-visor-con-pista")
        val pista = onNodeWithText("PISTA DE PRUEBA").fetchSemanticsNode().boundsInRoot
        val boton = onNodeWithText(t(Res.string.qr_desde_fichero)).fetchSemanticsNode().boundsInRoot
        assertTrue("la pista va encima de los botones ($pista / $boton)", pista.bottom <= boton.top)
    }
}
