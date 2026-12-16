@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Preferencias
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_aceptar
import es.secureaudit.privchat.escritorio.app.recursos.entrada_abrir_titulo
import es.secureaudit.privchat.escritorio.app.recursos.entrada_demo
import es.secureaudit.privchat.escritorio.app.recursos.entrada_empezar_cero
import es.secureaudit.privchat.escritorio.app.recursos.entrada_empezar_cero_confirmar
import es.secureaudit.privchat.escritorio.app.recursos.entrada_estrenar_titulo
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/**
 * El rechazo de Apple de macOS 1.6.1 (08-10-2026, `implementacion.md`
 * §4.104): el revisor se quedó en «Type your passphrase» con un perfil de
 * una revisión anterior cuya frase no tenía, y la pantalla no ofrecía salida.
 * Ahora la ofrece («empezar de cero»), y la entrada tiene además «Ver una
 * demostración» donde la plataforma lo enseña (solo macOS e iPhone).
 */
class EmpezarDeCeroTest {

    private fun t(r: StringResource) = runBlocking { getString(r) }
    private fun carpeta() = Fichero(Files.createTempDirectory("privchat-cero").toFile().absolutePath)

    @Test
    fun sinLaFraseSePuedeEmpezarDeCeroYVolverACrear() = runDesktopComposeUiTest(width = 900, height = 700) {
        val dir = carpeta()
        AlmacenEscritorio.estrenar(dir, "abeja rio nube ancla musgo".toCharArray()).close()
        assertTrue(AlmacenEscritorio.existe(dir))
        setContent { TemaPrivChat { PantallaEntrada(dir) {} } }
        onNodeWithText(t(Res.string.entrada_abrir_titulo)).assertIsDisplayed()
        onNodeWithText(t(Res.string.entrada_empezar_cero)).performClick()
        onNodeWithText(t(Res.string.entrada_empezar_cero_confirmar)).performClick()
        waitUntil(timeoutMillis = 20_000) { !AlmacenEscritorio.existe(dir) }
        waitUntil(timeoutMillis = 20_000) { onAllNodesWithText(t(Res.string.entrada_estrenar_titulo)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText(t(Res.string.entrada_estrenar_titulo)).assertIsDisplayed()
    }

    @Test
    fun laDemostracionSoloSaleDondeLaPlataformaLaEnsena() = runDesktopComposeUiTest(width = 900, height = 700) {
        // En Windows y Linux no se enseña (09-10-2026); en macOS e iPhone sí.
        val esMac = System.getProperty("os.name").lowercase().contains("mac")
        assertTrue(demoDisponible == esMac)
        val dir = carpeta()
        var pulsado = false
        setContent { TemaPrivChat { PantallaEntrada(dir, alDemo = { pulsado = true }) {} } }
        onNodeWithText(t(Res.string.entrada_demo)).performClick()
        assertTrue(pulsado)
    }

    @Test
    fun sinDemoNoHayBoton() = runDesktopComposeUiTest(width = 900, height = 700) {
        val dir = carpeta()
        setContent { TemaPrivChat { PantallaEntrada(dir) {} } }
        onNodeWithText(t(Res.string.entrada_estrenar_titulo)).assertIsDisplayed()
        onAllNodesWithText(t(Res.string.entrada_demo)).assertCountEquals(0)
    }

    @Test
    fun laDemostracionAbreUnPerfilApartConContactosDeEjemplo() = runDesktopComposeUiTest(width = 1100, height = 760) {
        val dir = carpeta()
        setContent {
            TemaPrivChat { Aplicacion(dirReal = dir, hayNativa = false, tema = Preferencias.Tema.SISTEMA, demoInicial = true) {} }
        }
        // Primero las condiciones de uso, como a cualquiera (en la demostración no se saltan).
        waitUntil(timeoutMillis = 90_000) { onAllNodesWithText(t(Res.string.condiciones_aceptar)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText(t(Res.string.condiciones_aceptar)).performClick()
        // Y el contacto principal de la demostración, en el idioma del sistema.
        val contacto = contactoPrincipalDemo(idiomaDemo())
        waitUntil(timeoutMillis = 60_000) { onAllNodesWithText(contacto).fetchSemanticsNodes().isNotEmpty() }
        // El perfil de la demostración vive aparte; el real no se ha creado.
        assertTrue(AlmacenEscritorio.existe(Fichero(dir, "demostracion")))
        assertFalse(AlmacenEscritorio.existe(dir))
    }
}
