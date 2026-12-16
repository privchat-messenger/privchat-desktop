@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.apariencia.Acento
import es.secureaudit.privchat.apariencia.Apariencia
import es.secureaudit.privchat.apariencia.PaletaApariencia
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Preferencias
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * O4 de docs/diseno-apariencia.md (14-11): el color de la app elegible. Con el
 * chat de verdad (contacto verificado de la demostración) y el acento azul:
 * lo de acento (el «Buscar» de la cabecera) pasa a azul, y desde el 14-11
 * también «Verificado en persona» y «entregado»: no
 * queda verde. Se mira en los píxeles. Deja capturas
 * en build/capturas-lote-e.
 */
class AcentoPcTest {

    private fun servicios(): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-acento").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para el acento".toCharArray()))
        s.preferencias.condicionesAceptadas = true
        return s
    }

    private fun cuenta(img: BufferedImage, argb: Long, tol: Int = 24): Int {
        val r0 = ((argb shr 16) and 0xFF).toInt(); val g0 = ((argb shr 8) and 0xFF).toInt(); val b0 = (argb and 0xFF).toInt()
        var n = 0
        for (y in 0 until img.height) for (x in 0 until img.width) {
            val c = img.getRGB(x, y)
            val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
            if (kotlin.math.abs(r - r0) <= tol && kotlin.math.abs(g - g0) <= tol && kotlin.math.abs(b - b0) <= tol) n++
        }
        return n
    }

    @Test
    fun conElAcentoAzulTambienLoVerificadoEsAzul() {
        val salida = File("build/capturas-lote-e").apply { mkdirs() }
        val s = servicios()
        try {
            sembrarDemo(s, "es")
            val contacto = s.engine.state.value.contacts.first { it.verified && !it.esPropio }
            val mensajes = s.engine.state.value.messages(contacto.peerId)
            val capturas = mutableMapOf<Acento, BufferedImage>()
            for (acento in listOf(Acento.VERDE, Acento.AZUL)) {
                runDesktopComposeUiTest(width = 900, height = 300) {
                    setContent {
                        TemaPrivChat(oscuro = true, apariencia = Apariencia(acento = acento)) {
                            Surface { Box(Modifier.fillMaxSize()) { Conversacion(s, contacto.peerId, esGrupo = false, soloLectura = false, mensajes = mensajes, contacto = contacto) } }
                        }
                    }
                    waitForIdle()
                    val img = onAllNodes(isRoot())[0].captureToImage().toAwtImage()
                    ImageIO.write(img, "png", File(salida, "chat-${acento.texto}.png"))
                    capturas[acento] = img
                }
            }
            val verde = PaletaApariencia.VERIFICADO_OSCURO
            val azul = Acento.AZUL.oscuro
            // Con el azul: hay azul (el acento) y sigue habiendo verde (verificado).
            val azulEnAzul = cuenta(capturas.getValue(Acento.AZUL), azul)
            val verdeEnAzul = cuenta(capturas.getValue(Acento.AZUL), verde)
            val azulEnVerde = cuenta(capturas.getValue(Acento.VERDE), azul)
            assertTrue("con el acento azul tiene que haber azul ($azulEnAzul px)", azulEnAzul > 150)
            assertTrue("con el verde no hay azul ($azulEnVerde px)", azulEnVerde < 20)
            assertTrue("con el acento azul no queda verde: verificado y entregado también son azules ($verdeEnAzul px)", verdeEnAzul < 20)
        } finally {
            s.close()
        }
    }

    @Test
    fun laTarjetaDelColorDeLaApp() = runDesktopComposeUiTest(width = 700, height = 1600) {
        val s = servicios()
        try {
            setContent {
                TemaPrivChat(oscuro = true, apariencia = Apariencia(acento = Acento.VIOLETA)) {
                    Surface {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            CompositionLocalProvider(LocalApariencia provides Apariencia(acento = Acento.VIOLETA)) {
                                AjustesAparienciaPc(Preferencias.Tema.OSCURO) {}
                            }
                        }
                    }
                }
            }
            waitForIdle()
            val salida = File("build/capturas-lote-e").apply { mkdirs() }
            ImageIO.write(onAllNodes(isRoot())[0].captureToImage().toAwtImage(), "png", File(salida, "apariencia-violeta.png"))
        } finally {
            s.close()
        }
    }
}
