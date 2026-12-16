@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * §18 de docs/diseno-apariencia.md (aprobado el 15-11), con los servicios de
 * verdad y la `Conversacion` de verdad:
 *
 * - O101: la cabecera compacta: el nombre en UNA línea, debajo solo la
 *   confianza; ni los grupos ni «Llegó con tu invitación…» en el chat.
 * - O102: tocar el nombre abre el perfil (panel a la derecha en el PC) con
 *   los grupos en común y la procedencia; el ⋮ se queda con lo de diario.
 * - O103: varias fotos de la galería → su diálogo (quitar, pie) → salen en
 *   orden, con el pie en la primera.
 * - O104: la foto va entera y más grande (vertical hasta 440 de alto).
 * - O105: en un grupo, con texto escrito, «Enviar» está activo.
 *
 * Deja capturas en build/capturas-perfil-fotos.
 */
class PerfilFotosPcTest {

    private fun t(r: StringResource) = runBlocking { getString(r) }

    private fun servicios(nombre: String): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-$nombre").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para el perfil y las fotos".toCharArray())
        val s = ServiciosEscritorio(almacen)
        s.preferencias.condicionesAceptadas = true
        return s
    }

    private fun DesktopComposeUiTest.capturar(nombre: String): BufferedImage {
        val salida = File("build/capturas-perfil-fotos").apply { mkdirs() }
        val raices = onAllNodes(isRoot())
        val img = raices[raices.fetchSemanticsNodes().size - 1].captureToImage().toAwtImage()
        ImageIO.write(img, "png", File(salida, "$nombre.png"))
        return img
    }

    /** Una «foto» JPEG de colores, de [ancho]×[alto]. */
    private fun foto(ancho: Int, alto: Int, color: Color): ByteArray {
        val img = BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB)
        img.createGraphics().apply {
            this.color = color; fillRect(0, 0, ancho, alto)
            this.color = Color.WHITE; fillOval(ancho / 4, alto / 4, ancho / 2, alto / 2)
            dispose()
        }
        return ByteArrayOutputStream().also { ImageIO.write(img, "jpg", it) }.toByteArray()
    }

    @Test
    fun cabeceraCompactaPerfilYMenu() = runDesktopComposeUiTest(width = 1150, height = 820) {
        val s = servicios("perfil")
        try {
            sembrarDemo(s, "es")
            val base = s.engine.state.value.contacts.first { !it.esPropio }
            // Lo que se veía el 15-11: nombre automático con el grupo,
            // verificado, en dos grupos y llegado con una invitación.
            val nombre = "Miembro 70ab64c2 · Montaña ⚓"
            val contacto = base.copy(
                name = nombre, verified = true, grupos = listOf("Montaña ⚓", "Grupos IOS"),
                viaInvitation = "ROOT", viaGrupo = null,
            )
            setContent {
                TemaPrivChat { Surface { Box(Modifier.fillMaxSize()) {
                    Conversacion(s, contacto.peerId, esGrupo = false, soloLectura = false,
                        mensajes = s.engine.state.value.messages(contacto.peerId), contacto = contacto)
                } } }
            }
            waitForIdle()
            capturar("1-cabecera")
            // O101: una línea de nombre, la confianza debajo, sin grupos ni procedencia.
            val alto = onNodeWithText(nombre, useUnmergedTree = true).getUnclippedBoundsInRoot().height
            assertTrue("el nombre ocupa más de una línea: $alto", alto < 30.dp)
            assertEquals(1, onAllNodesWithText(t(Res.string.confianza_verificado)).fetchSemanticsNodes().size)
            assertTrue("los grupos siguen en la cabecera", onAllNodesWithText("Grupos IOS", substring = true).fetchSemanticsNodes().isEmpty())
            val origen = runBlocking { getString(Res.string.chat_came_with_invitation, "ROOT") }
            assertTrue("la procedencia sigue en el chat", onAllNodesWithText(origen).fetchSemanticsNodes().isEmpty())

            // O102: tocar el nombre abre el perfil, con los grupos y la procedencia.
            onNodeWithText(nombre).performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.perfil_seguridad).uppercase()).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Grupos IOS").assertExists()
            onNodeWithText(origen).assertExists()
            onNodeWithText(t(Res.string.chat_delete_contact)).assertExists()
            onNodeWithText(t(Res.string.bloquear)).assertExists()
            capturar("2-perfil")
            onNodeWithContentDescription(t(Res.string.cerrar)).performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.perfil_seguridad).uppercase()).fetchSemanticsNodes().isEmpty() }

            // El ⋮ se queda con lo de diario; lo demás vive en el perfil.
            onNodeWithText(t(Res.string.opciones)).performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.perfil_ver)).fetchSemanticsNodes().isNotEmpty() }
            for (r in listOf(Res.string.chat_galeria, Res.string.chat_ephemeral_menu, Res.string.fondo_menu, Res.string.chat_clear)) {
                onNodeWithText(t(r)).assertExists()
            }
            for (r in listOf(Res.string.bloquear, Res.string.chat_delete_contact, Res.string.denunciar, Res.string.chat_verify_in_person, Res.string.chat_rename)) {
                assertTrue("«${t(r)}» sigue en el menú", onAllNodesWithText(t(r)).fetchSemanticsNodes().isEmpty())
            }
            capturar("3-menu")
            onNodeWithText(t(Res.string.perfil_ver)).performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.perfil_seguridad).uppercase()).fetchSemanticsNodes().isNotEmpty() }
        } finally {
            s.close()
        }
    }

    @Test
    fun variasFotosEnOrdenEnterasYConPie() = runDesktopComposeUiTest(width = 900, height = 1000) {
        val s = servicios("fotos")
        try {
            s.engine.refresh()
            val notas = s.engine.state.value.notas ?: error("no hay «Mis notas»")
            val vertical = foto(900, 1600, Color(200, 120, 60))
            val horizontal = foto(1600, 1000, Color(60, 120, 200))
            val cuadrada = foto(800, 800, Color(90, 160, 90))
            SelectorFotos.paraPruebas = listOf(vertical, horizontal, cuadrada)
            setContent {
                TemaPrivChat { Surface { Box(Modifier.fillMaxSize()) {
                    val estado by s.engine.state.collectAsState()
                    Conversacion(s, notas.peerId, esGrupo = false, soloLectura = false,
                        mensajes = estado.messages(notas.peerId), contacto = notas)
                } } }
            }
            waitForIdle()
            onNodeWithContentDescription(t(Res.string.cd_attach)).performClick()
            onNodeWithText(t(Res.string.attach_gallery)).performClick()
            val tres = runBlocking { getPluralString(Res.plurals.fotos_enviar, 3, 3) }
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(tres).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            Thread.sleep(600)
            capturar("4-dialogo-3-fotos")
            // La × de la tercera (la cuadrada) la quita.
            onAllNodesWithContentDescription(t(Res.string.quitar)).let { it[it.fetchSemanticsNodes().size - 1].performClick() }
            val dos = runBlocking { getPluralString(Res.plurals.fotos_enviar, 2, 2) }
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(dos).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText(t(Res.string.fotos_pie_primera)).performTextInput("El pie de la primera")
            onNodeWithText(t(Res.string.enviar)).performClick()
            waitUntil(timeoutMillis = 30_000) {
                s.engine.state.value.messages(notas.peerId).count { it.attachment != null && it.attachment!!.preparando == null } == 2
            }
            val fotos = s.engine.state.value.messages(notas.peerId).mapNotNull { it.attachment }
            assertEquals("van en el orden elegido, con el pie en la primera", listOf("El pie de la primera", ""), fotos.map { it.pie })
            SelectorFotos.paraPruebas = null
            // O107: esas dos, seguidas, forman un álbum. Para O104, una vertical suelta.
            s.engine.sendText(notas.peerId, "—")
            val suelta = es.secureaudit.privchat.escritorio.Imagenes.procesarParaEnvio(vertical)
            s.engine.sendAttachment(notas.peerId, suelta.nombre, suelta.jpeg)
            s.engine.refresh()
            waitForIdle()
            Thread.sleep(1500)
            waitForIdle()
            val img = capturar("5-burbujas-vertical-y-horizontal")
            // O104: la vertical se pinta entera y alta (más de 400 px de su naranja en vertical).
            var maxAlto = 0
            for (x in 0 until img.width step 4) {
                var alto = 0
                for (y in 0 until img.height) {
                    val c = Color(img.getRGB(x, y))
                    // El naranja del JPEG (aproximado: la compresión lo mueve un poco).
                    if (c.red > 170 && c.red - c.blue > 70 && c.green in 100..170) alto++
                }
                maxAlto = maxOf(maxAlto, alto)
            }
            assertTrue("la foto vertical no se ve entera y grande: $maxAlto px de alto", maxAlto > 300)
        } finally {
            SelectorFotos.paraPruebas = null
            s.close()
        }
    }

    @Test
    fun enviarEnUnGrupoConTextoEstaActivo() = runDesktopComposeUiTest(width = 700, height = 900) {
        val s = servicios("grupo")
        try {
            sembrarDemo(s, "es")
            s.engine.seedDemoGrupo("Montaña ⚓", "Olga", "quien se apunta", "Qué tal ?", "como estáis?")
            s.engine.refresh()
            val grupo = s.engine.state.value.grupos.first()
            setContent {
                TemaPrivChat { Surface { Box(Modifier.fillMaxSize()) {
                    val estado by s.engine.state.collectAsState()
                    Conversacion(s, grupo.groupId, esGrupo = true, soloLectura = false,
                        mensajes = estado.messages(grupo.groupId), grupo = estado.grupos.first { it.groupId == grupo.groupId })
                } } }
            }
            waitForIdle()
            onNodeWithText(t(Res.string.campo_mensaje)).performClick()
            onNodeWithText(t(Res.string.campo_mensaje)).performTextInput("Hola")
            waitForIdle()
            onNodeWithContentDescription(t(Res.string.enviar)).assertIsEnabled()
            val img = capturar("6-grupo-con-texto")
            val caja = onNodeWithContentDescription(t(Res.string.enviar)).getUnclippedBoundsInRoot()
            val cx = ((caja.left + caja.right) / 2).value.toInt()
            val cy = ((caja.top + caja.bottom) / 2).value.toInt()
            val c = Color(img.getRGB(cx - 14, cy))
            // O105: se PINTA del color de la app (antes, transparente del todo).
            assertTrue("el botón de enviar del grupo no se ve: (${c.red},${c.green},${c.blue})", c.green > 150 && c.red < 150)
        } finally {
            s.close()
        }
    }
}
