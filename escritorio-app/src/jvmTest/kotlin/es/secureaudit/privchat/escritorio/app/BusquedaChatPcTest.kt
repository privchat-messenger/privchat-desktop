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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import es.secureaudit.privchat.chat.AttachmentUi
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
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
 * §18.5 de docs/diseno-apariencia.md (O106, 15-11): la búsqueda dentro del
 * chat como la de Android y WhatsApp. Sin mayúsculas ni tildes (con tabla
 * propia, que vale en el iPhone), en texto, pie y nombre de archivo; y la
 * conversación ya NO se filtra. Capturas en build/capturas-busqueda.
 */
class BusquedaChatPcTest {

    private fun t(r: StringResource) = runBlocking { getString(r) }

    @Test
    fun normalizaSinMayusculasNiTildes() {
        assertEquals("holi", normalizarBusqueda("Holí"))
        assertEquals("arbol nino canon", normalizarBusqueda("ÁRBOL NIÑO CAÑÓN"))
        assertEquals("ca", normalizarBusqueda("Ça"))
        // La tilde escrita aparte (e + U+0301) también se quita.
        assertEquals("cafe", normalizarBusqueda("café"))
        assertEquals("елка", normalizarBusqueda("Ёлка"))
        // Las posiciones vuelven al original: aquí «Holí» entero y, con la tilde suelta, también la marca.
        assertEquals(listOf(4..7), rangosCoincidencia("Di: Holí!", "holi"))
        assertEquals(listOf(0..4), rangosCoincidencia("café solo", "cafe"))
        assertEquals(listOf(0..3, 10..13), rangosCoincidencia("Aquí y no aqui", "aqui"))
        // El resaltado no pierde el texto.
        assertEquals("Hola Holí", resaltarCoincidencias(AnnotatedString("Hola Holí"), "holi", fuerte = true).text)
    }

    @Test
    fun coincideEnTextoPieYArchivo() {
        fun msg(cuerpo: String, adjunto: AttachmentUi? = null) = MessageUi(
            id = cuerpo, outgoing = false, body = cuerpo, attachment = adjunto, replyTo = null,
            state = MessageState.ACKED, attemptCount = 0, createdAt = 0.0, time = "12:00",
        )
        val foto = AttachmentUi(id = "a", name = "Factura_Enero.pdf", sizeBytes = 10, pie = "La cuenta del Café")
        assertTrue(coincideBusqueda(msg("Hola, ¿qué tal?"), normalizarBusqueda("QUE TAL")))
        assertTrue(coincideBusqueda(msg("", foto), normalizarBusqueda("cafe")))
        assertTrue(coincideBusqueda(msg("", foto), normalizarBusqueda("factura")))
        assertFalse(coincideBusqueda(msg("Nada que ver"), normalizarBusqueda("café")))
    }

    @Test
    fun fechasSinZonaNiJavaTime() {
        for (dias in listOf(0L, 365L, 19_000L, 20_407L, -1L)) {
            val f = fechaDeDias(dias)
            assertEquals(dias, diasDesdeEpoca(f.anio, f.mes, f.dia))
        }
        assertEquals(DiaLocal(2026, 11, 15), fechaDeDias(diasDesdeEpoca(2026, 11, 15)))
        assertEquals(DiaLocal(2024, 2, 29), fechaDeDias(diasDesdeEpoca(2024, 2, 29)))
    }

    private fun DesktopComposeUiTest.capturar(nombre: String) {
        val salida = File("build/capturas-busqueda").apply { mkdirs() }
        val raices = onAllNodes(isRoot())
        ImageIO.write(raices[raices.fetchSemanticsNodes().size - 1].captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))
    }

    @Test
    fun buscarYaNoFiltraYResalta() = runDesktopComposeUiTest(width = 900, height = 760) {
        val dir = Files.createTempDirectory("privchat-busqueda").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la búsqueda".toCharArray()))
        s.preferencias.condicionesAceptadas = true
        try {
            sembrarDemo(s, "es")
            val contacto = s.engine.state.value.contacts.first { !it.esPropio }
            setContent {
                TemaPrivChat { Surface { Box(Modifier.fillMaxSize()) {
                    Conversacion(s, contacto.peerId, esGrupo = false, soloLectura = false,
                        mensajes = s.engine.state.value.messages(contacto.peerId), contacto = contacto)
                } } }
            }
            waitForIdle()
            val primero = "¿Llegaste bien?"
            onNodeWithText(primero).assertIsDisplayed()
            onNodeWithText(t(Res.string.buscar)).performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.buscar_placeholder)).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithContentDescription(t(Res.string.buscar_fecha)).assertExists()
            capturar("1-pildora-vacia")

            // «aqui» sin tilde encuentra los dos «aquí»; la conversación sigue entera.
            onNodeWithText(t(Res.string.buscar_placeholder)).performTextInput("AQUI")
            val dosDeDos = runBlocking { getString(Res.string.buscar_n_de_m, 2, 2) }
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(dosDeDos).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            onNodeWithText(primero).assertExists()
            assertTrue("buscar ha filtrado la conversación", onAllNodesWithText(primero).fetchSemanticsNodes().isNotEmpty())
            Thread.sleep(400)
            capturar("2-resultados-resaltados")
            // ↑ va a la anterior (más antigua): «1 de 2».
            onNodeWithContentDescription(t(Res.string.buscar_anterior)).performClick()
            val unoDeDos = runBlocking { getString(Res.string.buscar_n_de_m, 1, 2) }
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(unoDeDos).fetchSemanticsNodes().isNotEmpty() }

            // Vacía otra vez: el calendario.
            onNodeWithContentDescription(t(Res.string.buscar_cerrar)).performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.buscar_placeholder)).fetchSemanticsNodes().isEmpty() }
            onNodeWithText(t(Res.string.buscar)).performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.buscar_placeholder)).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithContentDescription(t(Res.string.buscar_fecha)).performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.buscar_fecha_ir)).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            capturar("3-selector-de-fecha")
            onNodeWithText(t(Res.string.buscar_fecha_ir)).performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.buscar_fecha_ir)).fetchSemanticsNodes().isEmpty() }
        } finally {
            s.close()
        }
    }
}
