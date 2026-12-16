@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.chat.CitaUi
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.cd_bajar_al_final
import es.secureaudit.privchat.escritorio.app.recursos.chat_reply_gone
import es.secureaudit.privchat.escritorio.app.recursos.estado_enviando
import es.secureaudit.privchat.escritorio.app.recursos.fondo_none
import es.secureaudit.privchat.escritorio.app.recursos.fondo_por_defecto
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import es.secureaudit.privchat.escritorio.app.recursos.estado_sin_confirmar
import es.secureaudit.privchat.escritorio.app.recursos.lapida_ajena
import es.secureaudit.privchat.escritorio.app.recursos.lapida_moderador
import es.secureaudit.privchat.escritorio.app.recursos.link_dialog_title
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * Lote A de la revisión de docs/diseno-apariencia.md (O14-O19), con los
 * servicios de verdad (almacén estrenado, motor) y la `Conversacion` de
 * verdad, pulsando como una persona:
 *
 * - O14: tocar un enlace del texto abre el aviso de enlace, no el navegador.
 * - O15: tocar mi reacción la quita (en el motor, no solo en pantalla).
 * - O16: tocar la cita lleva al mensaje citado, aunque esté muy arriba; y si
 *   el original ya no está, se dice.
 * - O18: lo borrado por el otro sale como «Mensaje eliminado», no vacío; y lo
 *   mío quitado por un moderador, con su texto.
 * - O19: lo recién enviado dice «enviando…»; pasada la ventana, «sin confirmar».
 *
 * Lo del teléfono (deslizar para responder, sin «⋯», sin selección: O16-O17)
 * no se puede ver en la JVM, donde `enTelefono` es falso: se mira en el
 * simulador del iPhone. Deja capturas en build/capturas-lote-a.
 */
class ChatGestosPcTest {

    private fun t(r: StringResource) = runBlocking { getString(r) }

    private fun servicios(nombre: String): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-$nombre").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para el lote a".toCharArray())
        val s = ServiciosEscritorio(almacen)
        s.preferencias.condicionesAceptadas = true
        return s
    }

    private fun DesktopComposeUiTest.capturar(nombre: String) {
        val salida = File("build/capturas-lote-a").apply { mkdirs() }
        val raices = onAllNodes(isRoot())
        val n = raices.fetchSemanticsNodes().size
        ImageIO.write(raices[n - 1].captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))
    }

    private fun msg(
        id: String,
        mio: Boolean,
        cuerpo: String,
        creado: Double,
        estado: MessageState = MessageState.ACKED,
        replyTo: String? = null,
        cita: CitaUi? = null,
        borrado: Boolean = false,
        porOtro: Boolean = false,
    ) = MessageUi(
        id = id, outgoing = mio, body = cuerpo, attachment = null, replyTo = replyTo, cita = cita,
        state = estado, attemptCount = 0, createdAt = creado, time = "12:00",
        borradoRemoto = borrado, borradoPorOtro = porOtro,
    )

    @Test
    fun enlacesCitasLapidasYEstado() = runDesktopComposeUiTest(width = 900, height = 700) {
        val s = servicios("lote-a")
        try {
            sembrarDemo(s, "es")
            val contacto = s.engine.state.value.contacts.first { !it.esPropio }
            val ahora = System.currentTimeMillis() / 1000.0
            val relleno = (1..40).map { msg("r$it", it % 2 == 0, "Mensaje de relleno número $it", ahora - 7200 + it) }
            val mensajes = listOf(msg("original", false, "El mensaje citado, muy arriba", ahora - 8000)) +
                relleno +
                listOf(
                    msg("enlace", false, "Mira https://privchat.wiki/es/ y dime", ahora - 600),
                    msg("respuesta", true, "Esta responde al de arriba", ahora - 500, replyTo = "original", cita = CitaUi("original", "El mensaje citado, muy arriba", mia = false)),
                    msg("huerfana", false, "Y esta cita algo que ya no está", ahora - 400, replyTo = "perdido"),
                    msg("lapida", false, "", ahora - 300, borrado = true),
                    msg("moderado", true, "", ahora - 250, borrado = true, porOtro = true),
                    msg("viejo", true, "Esto salió hace una hora", ahora - 3600, estado = MessageState.SENT_UNCONFIRMED),
                    msg("nuevo", true, "Esto acaba de salir", ahora - 5, estado = MessageState.PENDING),
                )
            setContent {
                TemaPrivChat {
                    Surface {
                        Box(Modifier.fillMaxSize()) {
                            Conversacion(s, contacto.peerId, esGrupo = false, soloLectura = false, mensajes = mensajes, contacto = contacto)
                        }
                    }
                }
            }
            waitForIdle()
            capturar("1-chat")
            // Al abrir, abajo del todo: sin el «bajar al final» tapando el último mensaje.
            assertEquals("el botón de bajar no debe salir al abrir", 0, onAllNodesWithContentDescription(t(Res.string.cd_bajar_al_final)).fetchSemanticsNodes().size)
            // O18: el texto de la lapida, ajena y del moderador.
            onNodeWithText(t(Res.string.lapida_ajena)).assertIsDisplayed()
            onNodeWithText(t(Res.string.lapida_moderador)).assertIsDisplayed()
            // O16: la cita sin original lo dice.
            onNodeWithText(t(Res.string.chat_reply_gone)).assertIsDisplayed()
            // O19: lo nuevo «enviando…»; lo de hace una hora, «sin confirmar».
            assertTrue("«enviando…» en lo recién salido", onAllNodesWithText(t(Res.string.estado_enviando), substring = true).fetchSemanticsNodes().size == 1)
            assertTrue("«sin confirmar» en lo de hace una hora", onAllNodesWithText(t(Res.string.estado_sin_confirmar), substring = true).fetchSemanticsNodes().size == 1)

            // O14: tocar el enlace abre el aviso, con la URL.
            onNodeWithText("Mira https://privchat.wiki/es/ y dime").performFirstLinkClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.link_dialog_title)).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("https://privchat.wiki/es/").assertExists()
            capturar("2-aviso-enlace")
            onNodeWithText(t(Res.string.link_dialog_title)).assertExists()
            // Se cierra con «Cancelar» (el último botón del diálogo).
            onAllNodesWithText(t(Res.string.cancel)).let { it[it.fetchSemanticsNodes().size - 1].performClick() }
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.link_dialog_title)).fetchSemanticsNodes().isEmpty() }

            // O16: el original está 40 mensajes más arriba: la lista perezosa ni
            // lo ha compuesto, así que el único nodo con ese texto es la cita.
            assertEquals("antes de tocar, solo la cita", 1, onAllNodesWithText("El mensaje citado, muy arriba").fetchSemanticsNodes().size)
            onNodeWithText("El mensaje citado, muy arriba").performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("El mensaje citado, muy arriba").fetchSemanticsNodes().size == 2 }
            capturar("3-tras-tocar-cita")
            // El original (el primero en la lista) se ve.
            onAllNodesWithText("El mensaje citado, muy arriba")[0].assertIsDisplayed()
        } finally {
            s.close()
        }
    }

    @Test
    fun tocarMiReaccionLaQuita() = runDesktopComposeUiTest(width = 900, height = 600) {
        val s = servicios("lote-a-reaccion")
        try {
            // Mis notas: la reacción es local (sin sesión ni red), el mismo `reaccionar`.
            s.engine.refresh()
            val notas = s.engine.state.value.notas
                ?: error("no hay «Mis notas» en una identidad recién estrenada")
            s.ajustes.enqueueMessage(
                msgId = "nota-1", peerId = notas.peerId, direction = "outgoing",
                ciphertextBlob = ByteArray(0), bucketSize = "TEXT", body = "Una nota con reacción", initialState = "acked",
            )
            s.engine.refresh()
            s.engine.reaccionar(notas.peerId, "nota-1", "👍")
            fun mia() = s.engine.state.value.messages(notas.peerId).first { it.id == "nota-1" }.reacciones.firstOrNull { it.mia }
            assertEquals("👍", mia()?.emoji)
            val mensajes = s.engine.state.value.messages(notas.peerId)
            setContent {
                TemaPrivChat {
                    Surface {
                        Box(Modifier.fillMaxSize()) {
                            Conversacion(s, notas.peerId, esGrupo = false, soloLectura = false, mensajes = mensajes, contacto = notas)
                        }
                    }
                }
            }
            waitForIdle()
            capturar("4-con-reaccion")
            onNodeWithText("👍").performClick()
            waitUntil(timeoutMillis = 10_000) { mia() == null }
        } finally {
            s.close()
        }
    }


    /** O24: el selector de fondo de un chat con sus tres estados, pulsando. */
    @Test
    fun selectorDeFondoConSinFondoYElDeApariencia() = runDesktopComposeUiTest(width = 600, height = 700) {
        val elegidos = mutableListOf<String?>()
        var actual by androidx.compose.runtime.mutableStateOf<String?>(FondosChat.NINGUNO)
        setContent {
            TemaPrivChat {
                Surface {
                    DialogoFondo(actual = actual, alCerrar = {}) { elegido -> elegidos += elegido; actual = elegido }
                }
            }
        }
        waitForIdle()
        capturar("6-fondo-sin-fondo-marcado")
        onNodeWithText(t(Res.string.fondo_por_defecto)).performClick()
        waitForIdle()
        capturar("7-fondo-el-de-apariencia-marcado")
        onNodeWithText(t(Res.string.fondo_none)).performClick()
        waitForIdle()
        assertEquals(listOf(null, FondosChat.NINGUNO), elegidos)
    }
}
