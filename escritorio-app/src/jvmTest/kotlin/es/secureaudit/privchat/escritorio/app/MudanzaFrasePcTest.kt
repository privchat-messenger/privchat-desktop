@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.p2pmsg.storage.Frase
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_desbloqueo_label
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_exportar
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_frase_apuntada
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_frase_otra
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * O89 de docs/diseno-apariencia.md (14-11): en el PC, la frase de paso de la
 * mudanza la elige la app (13 palabras de `Frase`, ~91 bits) porque sin PIN
 * es lo único que abre el fichero. Con la tarjeta de mudanza de verdad: la
 * frase sale a la vista y es de la lista; «Otra frase» la cambia; exportar no
 * se habilita hasta marcar «La he apuntado» (y poner la frase de desbloqueo).
 */
class MudanzaFrasePcTest {

    private fun t(r: StringResource) = runBlocking { getString(r) }

    @Test
    fun laFraseLaEligeLaAppYHayQueApuntarla() = runDesktopComposeUiTest(width = 700, height = 1100) {
        val dir = Files.createTempDirectory("privchat-mudanza-frase").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la mudanza".toCharArray()))
        try {
            setContent { TemaPrivChat { Surface { TarjetaMudanzaPc(s, 3, alMensaje = {}, alCambio = {}) } } }
            waitForIdle()
            onAllNodesWithText(t(Res.string.mudanza_exportar))[0].performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.mudanza_frase_otra)).fetchSemanticsNodes().isNotEmpty() }
            // La frase a la vista: un texto de 13 palabras de la lista.
            fun fraseVisible(): String = onAllNodes(androidx.compose.ui.test.hasText(" ", substring = true))
                .fetchSemanticsNodes()
                .flatMap { n -> n.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }.map { it.text } }
                .first { Frase.esDeLaLista(it) }
            val primera = fraseVisible()
            val salida = File("build/capturas-decisiones").apply { mkdirs() }
            ImageIO.write(onAllNodes(isRoot()).let { r -> r[r.fetchSemanticsNodes().size - 1] }.captureToImage().toAwtImage(), "png", File(salida, "2-mudanza-pc-frase.png"))
            onNodeWithText(t(Res.string.mudanza_frase_otra)).performClick()
            waitForIdle()
            assertNotEquals("«Otra frase» la cambia", primera, fraseVisible())
            // Sin «La he apuntado», exportar no se puede aunque la frase de desbloqueo esté.
            onNodeWithText(t(Res.string.mudanza_desbloqueo_label)).performTextInput("una frase de prueba para la mudanza")
            val botones = onAllNodesWithText(t(Res.string.mudanza_exportar))
            val exportar = botones[botones.fetchSemanticsNodes().size - 1]
            exportar.assertIsNotEnabled()
            onNodeWithText(t(Res.string.mudanza_frase_apuntada)).performClick()
            waitForIdle()
            exportar.assertIsEnabled()
        } finally {
            s.close()
            dir.deleteRecursively()
        }
    }
}
