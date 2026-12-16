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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.miembro_sin_perfil
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * Desde el 29-11-2026. Con los servicios de verdad (almacén estrenado, motor), la `Conversacion` de verdad de un
 * grupo y pulsando como una persona:
 *
 * - el nombre y la cara de un miembro que es contacto abren su chat con su perfil abierto (lo mismo que tocarlo en la
 *   lista de miembros del perfil del grupo, §19.7);
 * - el nombre de quien NO es contacto («Miembro xxxxxxxx») no abre nada: se dice que no está entre los contactos. De
 *   él no hay nada guardado y no se pide nada por la red.
 *
 * Control: con `estropea.py miembro poner` (la burbuja sin avisar a nadie de la pulsación) sale roja.
 * Deja capturas en build/capturas-real.
 */
class PerfilMiembroDesdeGrupoPcTest {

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

    @Test
    fun elNombreYLaCaraDeUnContactoAbrenSuPerfilYElDeQuienNoLoEsLoDice() = runDesktopComposeUiTest(width = 900, height = 700) {
        val s = servicios("perfil-miembro")
        try {
            sembrarDemo(s, "es")
            s.engine.seedDemoGrupo("Excursión", "Clara", "¿a qué hora salimos?", "A las nueve en la plaza", "allí estaré")
            s.engine.refresh()
            val gid = s.engine.state.value.grupos.first().groupId
            val mensajes = s.engine.state.value.messages(gid)
            val contactos = s.engine.state.value.contacts
            val deClara = mensajes.first { it.body == "allí estaré" }
            val deOtro = mensajes.first { it.body == "¿a qué hora salimos?" }
            val clara = deClara.remitente!!
            assertEquals("Clara", deClara.remitenteNombre)
            assertTrue("Clara es contacto", miembroConPerfil(contactos, clara))
            assertFalse("quien escribió lo primero no es contacto: sale como «${deOtro.remitenteNombre}»", miembroConPerfil(contactos, deOtro.remitente!!))

            val abiertos = ArrayList<String>()
            setContent {
                TemaPrivChat {
                    Surface {
                        Box(Modifier.fillMaxSize()) {
                            Conversacion(
                                s, gid, esGrupo = true, soloLectura = false, mensajes = mensajes,
                                grupo = s.engine.state.value.grupo(gid)!!, contactos = contactos, alAbrirChat = { abiertos.add(it) },
                            )
                        }
                    }
                }
            }
            waitForIdle()
            capturar("grupo-antes-de-pulsar-a-nadie")

            // 1. El nombre de Clara, encima de su burbuja.
            PerfilAlAbrir.chatId = null
            onAllNodes(hasText("Clara") and hasClickAction()).fetchSemanticsNodes().also { assertTrue("el nombre de Clara se puede pulsar", it.isNotEmpty()) }
            onAllNodes(hasText("Clara") and hasClickAction())[0].performClick()
            waitForIdle()
            assertEquals("se abre el chat de Clara", listOf(clara), abiertos)
            assertTrue("y con su perfil abierto", PerfilAlAbrir.tomar(clara))

            // 2. Su cara, al lado de la burbuja (en el PC).
            abiertos.clear()
            onNodeWithTag("cara-de-$clara").performClick()
            waitForIdle()
            assertEquals("la cara hace lo mismo", listOf(clara), abiertos)
            assertTrue(PerfilAlAbrir.tomar(clara))

            // 3. Quien no es contacto: no se abre nada, y se dice.
            abiertos.clear()
            val nombre = deOtro.remitenteNombre!!
            onAllNodes(hasText(nombre) and hasClickAction())[0].performClick()
            waitForIdle()
            assertTrue("no se abre ningún chat: $abiertos", abiertos.isEmpty())
            assertNull(PerfilAlAbrir.chatId)
            val aviso = runBlocking { getString(Res.string.miembro_sin_perfil, nombre) }
            onNodeWithText(aviso).assertIsDisplayed()
            capturar("grupo-miembro-que-no-es-contacto")
            onNodeWithText(runBlocking { getString(Res.string.cerrar) }).performClick()
            waitForIdle()
            assertEquals(0, onAllNodesWithText(aviso).fetchSemanticsNodes().size)

            // 4. La persona impaciente: cuatro pulsaciones seguidas en el nombre de quien no es contacto, un solo aviso.
            repeat(4) { runCatching { onAllNodes(hasText(nombre) and hasClickAction())[0].performClick() } }
            waitForIdle()
            assertEquals("un aviso, no cuatro", 1, onAllNodesWithText(aviso).fetchSemanticsNodes().size)
            assertTrue(abiertos.isEmpty())
        } finally {
            PerfilAlAbrir.chatId = null
            s.close()
        }
    }
}
