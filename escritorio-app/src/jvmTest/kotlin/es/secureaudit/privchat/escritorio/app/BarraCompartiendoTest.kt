package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

/**
 * F-C de docs/diseno-vista-llamada.md (§3.3): la barra flotante de quien comparte. Cada botón hace lo suyo: dejar de
 * compartir, volver a la llamada, la cámara, y el micrófono (alterna; y donde se habla manteniendo, abierto solo
 * mientras se pulsa). Captura en build/capturas-sala/barra-compartiendo*.png.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class BarraCompartiendoTest {

    private fun barra(mantener: Boolean) {
        val hechos = ArrayList<String>()
        runDesktopComposeUiTest(width = 700, height = 70) {
            setContent {
                TemaPrivChat {
                    ContenidoBarraCompartiendoPc(
                        microAbierto = false, mantenerParaHablar = mantener, camara = true, puedeCamara = true,
                        alMicro = { hechos += "micro:$it" }, alCamara = { hechos += "camara" },
                        alDejar = { hechos += "dejar" }, alVolver = { hechos += "volver" },
                    )
                }
            }
            waitForIdle()
            File("build/capturas-sala").mkdirs()
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/capturas-sala/barra-compartiendo${if (mantener) "-mantener" else ""}.png"))
            if (mantener) {
                onNode(hasTestTag("barra-micro"), useUnmergedTree = true).performMouseInput { moveTo(center); press() }
                waitForIdle()
                onNode(hasTestTag("barra-micro"), useUnmergedTree = true).performMouseInput { release() }
            } else {
                onNode(hasTestTag("barra-micro"), useUnmergedTree = true).performClick()
            }
            waitForIdle()
            onNode(hasTestTag("barra-camara"), useUnmergedTree = true).performClick()
            onNode(hasTestTag("barra-dejar"), useUnmergedTree = true).performClick()
            onNode(hasTestTag("barra-volver"), useUnmergedTree = true).performClick()
            waitForIdle()
        }
        val micro = if (mantener) listOf("micro:true", "micro:false") else listOf("micro:true")
        assertEquals(micro + listOf("camara", "dejar", "volver"), hechos)
    }

    @Test fun cadaBotonHaceLoSuyo() = barra(mantener = false)

    @Test fun manteniendoElMicroSoloAbreMientrasSePulsa() = barra(mantener = true)
}
