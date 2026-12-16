@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_licencias
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

/**
 * O9 de docs/diseno-apariencia.md (14-11): «Licencias de terceros» en Ajustes →
 * PrivChat abre el fichero que compone herramientas/licencias/componer.py, el
 * de verdad (el de los recursos de la app), y se lee. Y el fichero lleva lo
 * que hay que llevar: arti, Codec2 con su LGPL, el monedero y la fuente.
 */
class LicenciasPcTest {

    @Test
    fun laPantallaAbreElFicheroDeVerdad() = runDesktopComposeUiTest(width = 700, height = 900) {
        setContent { TemaPrivChat { Surface { SeccionPrivChat(alDonar = {}, alVerPresentacion = {}) } } }
        waitForIdle()
        onNodeWithText(runBlocking { getString(Res.string.ajustes_licencias) }).performClick()
        waitUntil(timeoutMillis = 20_000) { onAllNodesWithText("Third-party licences", substring = true).fetchSemanticsNodes().isNotEmpty() }
        val salida = File("build/capturas-decisiones").apply { mkdirs() }
        val raices = onAllNodes(isRoot())
        ImageIO.write(raices[raices.fetchSemanticsNodes().size - 1].captureToImage().toAwtImage(), "png", File(salida, "3-licencias.png"))
    }

    @Test
    fun elFicheroLlevaLoQueTieneQueLlevar() {
        val t = File("src/commonMain/composeResources/files/licencias-de-terceros.txt").readText()
        for (imprescindible in listOf("arti-client", "codec2 0.3.1", "GNU LESSER GENERAL PUBLIC LICENSE", "Monero wallet2", "Roboto", "SIL OPEN FONT LICENSE", "org.bouncycastle:bcprov-jdk18on", "lyrebird")) {
            assertTrue("falta «$imprescindible»", t.contains(imprescindible))
        }
    }
}
