@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Preferencias
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.campo_mensaje
import es.secureaudit.privchat.escritorio.app.recursos.enviar
import es.secureaudit.privchat.escritorio.app.recursos.llamada_cifrada
import es.secureaudit.privchat.escritorio.app.recursos.sala_barra_en_curso
import es.secureaudit.privchat.escritorio.app.recursos.sala_barra_llamada
import es.secureaudit.privchat.escritorio.app.recursos.sala_chat
import es.secureaudit.privchat.escritorio.app.recursos.sala_minimizar
import es.secureaudit.privchat.escritorio.app.recursos.sala_salir
import es.secureaudit.privchat.escritorio.app.recursos.sala_volver
import es.secureaudit.privchat.llamada.EstadoSala
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * Desde el 29-11-2026. Con los servicios de verdad (almacén estrenado, motor), la pantalla principal de verdad y la capa de
 * la sala de verdad, pulsando como una persona. La sala es la de la demostración (el estado que publicaría el gestor,
 * con el grupo «Excursión»): aquí no hay Tor ni audio, se mira la pantalla.
 *
 * - En una ventana ancha, «Chat» abre el chat del grupo **al lado** de la llamada, que sigue a la vista; se escribe y
 *   el mensaje sale por el motor. El mismo botón lo cierra.
 * - «Minimizar» (y «Chat» en una ventana estrecha, que es lo del teléfono) recoge la sala en **una barra** arriba; la
 *   app queda debajo, con el chat del grupo abierto, y se escribe.
 * - La persona impaciente: recoger y volver cuatro veces, y colgar cuatro veces desde la barra.
 * - Con la app bloqueada la barra no lleva nombres.
 *
 * Control: con `estropea.py chatsala poner` (la sala sin su barra ni su chat) sale roja. Capturas en build/capturas-real.
 */
class ChatEnLaSalaPcTest {

    private fun t(r: StringResource, vararg a: Any) = runBlocking { getString(r, *a) }

    private fun servicios(nombre: String): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-$nombre").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para la captura real".toCharArray())
        val s = ServiciosEscritorio(almacen)
        s.preferencias.condicionesAceptadas = true
        return s
    }

    private fun DesktopComposeUiTest.capturar(nombre: String) {
        val salida = File("build/capturas-real").apply { mkdirs() }
        val raices = onAllNodes(isRoot())
        val n = raices.fetchSemanticsNodes().size
        ImageIO.write(raices[n - 1].captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))
    }

    private var bloqueada by mutableStateOf(false)

    /** La burbuja con ese texto en la conversación (y no la fila de la lista de chats, que lo lleva de vista previa). */
    private fun burbuja(texto: String) = hasText(texto, substring = true) and !hasText("Excursión", substring = true)

    /** La app entera como la monta la raíz: la pantalla principal con el sitio de la barra, y la capa de la sala encima. */
    private fun DesktopComposeUiTest.montar(s: ServiciosEscritorio): String {
        sembrarDemo(s, "es")
        s.engine.seedDemoGrupo("Excursión", "Clara", "¿a qué hora salimos?", "A las nueve en la plaza", "allí estaré")
        s.engine.refresh()
        val gid = s.engine.state.value.grupos.first { it.nombre == "Excursión" }.groupId
        bloqueada = false
        setContent {
            TemaPrivChat {
                Surface {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().padding(top = altoDeLaBarraDeSala())) {
                            PantallaPrincipal(s, hayNativa = true, tema = Preferencias.Tema.OSCURO, alCambiarTema = {}, alBorrarTodo = {})
                        }
                        CapaSala(s, bloqueada = bloqueada)
                    }
                }
            }
        }
        waitForIdle()
        // Entro en una llamada del grupo: lo que publicaría el gestor.
        val contactos = s.engine.state.value.contacts.filter { !it.esPropio }.map { it.peerId }
        SalasPc.estado = salaDeDemo("llamada", s.engine.peerId, gid, contactos, System.currentTimeMillis() - 754_000)!!
        waitForIdle()
        return gid
    }

    private fun soltar(s: ServiciosEscritorio) {
        SalasPc.reiniciar(EstadoSala.Libre)
        ChatPedido.id = null
        s.close()
    }

    private fun DesktopComposeUiTest.escribir(s: ServiciosEscritorio, gid: String, texto: String) {
        onNodeWithText(t(Res.string.campo_mensaje)).performTextInput(texto)
        waitForIdle()
        onNodeWithContentDescription(t(Res.string.enviar)).performClick()
        waitUntil(timeoutMillis = 10_000) { s.engine.state.value.messages(gid).any { it.body == texto && it.outgoing } }
    }

    @Test
    fun enUnaVentanaAnchaElChatSeAbreAlLadoDeLaLlamadaYSeEscribe() = runDesktopComposeUiTest(width = 1300, height = 800) {
        val s = servicios("chat-en-sala-ancha")
        try {
            val gid = montar(s)
            onNodeWithText(t(Res.string.llamada_cifrada)).assertIsDisplayed()
            capturar("sala-entera-con-chat-y-minimizar")
            // «Chat»: al lado, y la llamada sigue a la vista.
            onNodeWithText(t(Res.string.sala_chat)).performClick()
            waitForIdle()
            assertTrue(SalasPc.conChat)
            assertFalse(SalasPc.minimizada)
            onNodeWithText(t(Res.string.llamada_cifrada)).assertIsDisplayed()
            onNode(burbuja("allí estaré")).assertIsDisplayed()
            escribir(s, gid, "os escribo sin colgar")
            waitForIdle()
            onNode(burbuja("os escribo sin colgar")).assertIsDisplayed()
            capturar("sala-con-el-chat-al-lado")
            // El mismo botón lo cierra.
            onNodeWithText(t(Res.string.sala_chat)).performClick()
            waitForIdle()
            assertFalse(SalasPc.conChat)
            assertEquals("cerrado el chat, su compositor no está", 0, onAllNodesWithText(t(Res.string.campo_mensaje)).fetchSemanticsNodes().size)
        } finally {
            soltar(s)
        }
    }

    @Test
    fun recogidaEnLaBarraLaAppQuedaDebajoSeEscribeYSeVuelve() = runDesktopComposeUiTest(width = 1300, height = 800) {
        val s = servicios("chat-en-sala-barra")
        try {
            val gid = montar(s)
            // «Minimizar»: la sala, a la barra; debajo, la app.
            onNodeWithContentDescription(t(Res.string.sala_minimizar)).performClick()
            waitForIdle()
            assertTrue(SalasPc.minimizada)
            onNodeWithTag("barra-de-sala").assertIsDisplayed()
            onNode(hasTestTag("barra-de-sala") and hasText(t(Res.string.sala_barra_llamada, "Excursión"), substring = true)).assertIsDisplayed()
            onNodeWithText(t(Res.string.llamada_cifrada)).assertIsNotDisplayed()
            // Debajo se usa la app: se abre el grupo en la lista y se escribe.
            onAllNodes(hasText("Excursión") and hasClickAction() and !hasAnyAncestor(hasTestTag("barra-de-sala")))[0].performClick()
            waitForIdle()
            escribir(s, gid, "desde la barra")
            waitForIdle()
            onNode(burbuja("desde la barra")).assertIsDisplayed()
            capturar("sala-recogida-en-la-barra")

            // La persona impaciente: volver y recoger cuatro veces. Siempre una barra o la pantalla, nunca las dos ni ninguna.
            repeat(4) {
                onNodeWithText(t(Res.string.sala_volver)).performClick()
                waitForIdle()
                assertFalse(SalasPc.minimizada)
                assertEquals(0, onAllNodesWithTag("barra-de-sala").fetchSemanticsNodes().size)
                onNodeWithText(t(Res.string.llamada_cifrada)).assertIsDisplayed()
                onNodeWithContentDescription(t(Res.string.sala_minimizar)).performClick()
                waitForIdle()
                assertEquals(1, onAllNodesWithTag("barra-de-sala").fetchSemanticsNodes().size)
            }

            // Con la app bloqueada, la barra no lleva nombres.
            bloqueada = true
            waitForIdle()
            onNode(hasTestTag("barra-de-sala") and hasText(t(Res.string.sala_barra_en_curso), substring = true)).assertIsDisplayed()
            assertEquals(
                "el nombre del grupo no sale en la barra con la app bloqueada", 0,
                onAllNodes(hasTestTag("barra-de-sala") and hasText("Excursión", substring = true)).fetchSemanticsNodes().size,
            )
            capturar("sala-barra-con-la-app-bloqueada")
            bloqueada = false
            waitForIdle()

            // Colgar desde la barra, cuatro veces: la primera lo pide; el botón se apaga y las demás no caen en ningún sitio.
            val colgar = hasContentDescription(t(Res.string.sala_salir)) and hasAnyAncestor(hasTestTag("barra-de-sala"))
            onNode(colgar).performClick()
            waitForIdle()
            repeat(3) { runCatching { onNode(colgar).performClick() } }
            waitForIdle()
            onNode(colgar).assertIsNotEnabled()
        } finally {
            soltar(s)
        }
    }

    @Test
    fun enUnaVentanaEstrechaChatRecogeLaSalaYAbreElChatDelGrupoDebajo() = runDesktopComposeUiTest(width = 760, height = 800) {
        // Lo que pasa en el teléfono: no hay sitio para los dos.
        val s = servicios("chat-en-sala-estrecha")
        try {
            val gid = montar(s)
            onNodeWithText(t(Res.string.sala_chat)).performClick()
            waitForIdle()
            assertTrue("la sala se recoge", SalasPc.minimizada)
            assertFalse(SalasPc.conChat)
            onNodeWithTag("barra-de-sala").assertIsDisplayed()
            // Y debajo está ya abierto el chat del grupo, sin tocar nada más.
            waitUntil(timeoutMillis = 5_000) { onAllNodes(burbuja("allí estaré")).fetchSemanticsNodes().isNotEmpty() }
            onNode(burbuja("allí estaré")).assertIsDisplayed()
            escribir(s, gid, "no tengo micro, lo escribo")
            waitForIdle()
            onNode(burbuja("no tengo micro, lo escribo")).assertIsDisplayed()
            capturar("sala-estrecha-chat-debajo-de-la-barra")
            // Tocar la barra vuelve a la llamada.
            onNodeWithTag("barra-de-sala").performClick()
            waitForIdle()
            assertFalse(SalasPc.minimizada)
            onNodeWithText(t(Res.string.llamada_cifrada)).assertIsDisplayed()
        } finally {
            soltar(s)
        }
    }
}
