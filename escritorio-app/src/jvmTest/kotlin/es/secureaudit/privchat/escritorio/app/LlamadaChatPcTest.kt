package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.toAwtImage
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
import es.secureaudit.privchat.escritorio.app.recursos.llamada_distorsion
import es.secureaudit.privchat.llamada.EstadoLlamada
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * El chat y la voz distorsionada en la llamada 1:1 (01-12-2026). En la de voz y en la de vídeo: «Chat»
 * abre la conversación con el otro sin colgar (al lado con sitio; si no, la llamada se recoge en su barra y «Volver» la
 * deja como estaba), con un globo de los mensajes que llegan sin verse; y «Voz distorsionada» está también en la de
 * vídeo. Capturas en build/capturas-llamada/chat/.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class LlamadaChatPcTest {

    private val salida = File("build/capturas-llamada/chat").apply { mkdirs() }

    private fun conContacto(prueba: (ServiciosEscritorio, String) -> Unit) {
        val dir = Files.createTempDirectory("privchat-llamada-chat").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para el chat de la llamada".toCharArray()))
        try {
            sembrarDemo(s, "es")
            // El contacto de la demostración con más mensajes suyos.
            val c = s.engine.state.value.contacts.filter { !it.esPropio }.maxBy { k -> s.engine.state.value.messages(k.peerId).count { !it.outgoing } }
            LlamadaChatPc.reiniciar()
            ChatPedido.id = null
            prueba(s, c.peerId)
        } finally {
            LlamadaChatPc.reiniciar()
            s.close()
        }
    }

    private fun enCurso(peer: String, video: Boolean) = EstadoLlamada.EnCurso(
        peer, es.secureaudit.p2pmsg.comun.ahoraMs() - 83_000, conVideo = video, silenciado = false, distorsion = false,
        bufferMs = 420, ocultadasPorMil = 20, caminos = 2, camara = false, camaraRemota = false,
    )

    private fun ComposeUiTest.hay(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.guardar(nombre: String) = ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))

    private fun distorsion() = runBlocking { getString(Res.string.llamada_distorsion) }

    @Test
    fun conSitioElChatSeAbreAlLadoSinColgarEnLaDeVozYEnLaDeVideo() = conContacto { s, peer ->
        for (video in listOf(false, true)) {
            LlamadaChatPc.reiniciar()
            val n = if (video) "video" else "voz"
            runDesktopComposeUiTest(width = 1400, height = 820) {
                setContent { TemaPrivChat { LlamadaConSuChatPc(s, enCurso(peer, video), bloqueada = false) } }
                waitForIdle()
                assertTrue("«Chat» en la de $n", hay("llamada-chat"))
                assertTrue(
                    "«Voz distorsionada» en la de $n",
                    onAllNodes(hasText(distorsion()), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(),
                )
                assertFalse(hay("chat-de-la-llamada"))
                guardar("$n-1400x820")
                onNode(hasTestTag("llamada-chat"), useUnmergedTree = true).performClick()
                waitForIdle()
                assertTrue("el chat, al lado ($n)", hay("chat-de-la-llamada"))
                assertTrue("la llamada sigue ($n)", hay("llamada-chat"))
                guardar("$n-con-chat-1400x820")
                onNode(hasTestTag("llamada-chat"), useUnmergedTree = true).performClick()
                waitForIdle()
                assertFalse("el mismo botón lo cierra ($n)", hay("chat-de-la-llamada"))
            }
        }
    }

    @Test
    fun sinSitioLaLlamadaSeRecogeEnSuBarraConElChatDebajoYVuelveComoEstaba() = conContacto { s, peer ->
        runDesktopComposeUiTest(width = 820, height = 820) {
            setContent { TemaPrivChat { LlamadaConSuChatPc(s, enCurso(peer, true), bloqueada = false) } }
            waitForIdle()
            onNode(hasTestTag("llamada-chat"), useUnmergedTree = true).performClick()
            waitForIdle()
            assertTrue("recogida", LlamadaChatPc.minimizada)
            assertEquals("debajo, el chat de ese contacto", peer, ChatPedido.id)
            assertTrue("con su barra", hay("barra-de-llamada"))
            guardar("barra-820x820")
            onNode(hasTestTag("volver-a-la-llamada"), useUnmergedTree = true).performClick()
            waitForIdle()
            assertFalse("vuelta a la llamada", LlamadaChatPc.minimizada)
            assertTrue(hay("llamada-chat"))
        }
    }

    @Test
    fun losMensajesQueLleganSinVerseSalenEnElGloboYSeBorranAlAbrir() = conContacto { s, peer ->
        val suyos = s.engine.state.value.messages(peer).filter { !it.outgoing }
        assertTrue("la demostración trae mensajes suyos", suyos.size >= 2)
        // Como si los dos últimos hubieran llegado durante la llamada.
        LlamadaChatPc.vistoHasta = suyos.map { it.createdAt }.sorted().let { it[it.size - 2] } - 0.001
        runDesktopComposeUiTest(width = 1400, height = 820) {
            setContent { TemaPrivChat { LlamadaConSuChatPc(s, enCurso(peer, false), bloqueada = false) } }
            waitForIdle()
            assertTrue("el globo", hay("insignia-chat"))
            assertTrue("con un 2", onAllNodes(hasText("2"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
            guardar("globo-1400x820")
            onNode(hasTestTag("llamada-chat"), useUnmergedTree = true).performClick()
            waitForIdle()
            onNode(hasTestTag("llamada-chat"), useUnmergedTree = true).performClick()
            waitForIdle()
            assertFalse("visto al abrir el chat", hay("insignia-chat"))
        }
    }

    @Test
    fun conLaAppBloqueadaNoHayChat() = conContacto { s, peer ->
        runDesktopComposeUiTest(width = 1400, height = 820) {
            setContent { TemaPrivChat { LlamadaConSuChatPc(s, enCurso(peer, true), bloqueada = true) } }
            waitForIdle()
            assertFalse(hay("llamada-chat"))
        }
    }
}
