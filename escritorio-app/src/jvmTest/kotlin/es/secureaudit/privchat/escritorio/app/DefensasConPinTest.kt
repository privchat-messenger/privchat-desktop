@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.p2pmsg.storage.VaultUnavailableException
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.confirm_change_panic
import es.secureaudit.privchat.escritorio.app.recursos.confirm_disable_app_lock
import es.secureaudit.privchat.escritorio.app.recursos.confirm_disable_wipe
import es.secureaudit.privchat.escritorio.app.recursos.confirm_pin_ok
import es.secureaudit.privchat.escritorio.app.recursos.confirm_remove_panic
import es.secureaudit.privchat.escritorio.app.recursos.identity_panic_pin_change
import es.secureaudit.privchat.escritorio.app.recursos.identity_panic_pin_remove
import es.secureaudit.privchat.escritorio.app.recursos.pin_repeat
import es.secureaudit.privchat.escritorio.app.recursos.pin_current
import es.secureaudit.privchat.escritorio.app.recursos.pin_wrong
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
 * O39 de docs/diseno-apariencia.md (revisión del 13-11): en el iPhone, apagar
 * el bloqueo de la app y el borrado por intentos, y cambiar o quitar el PIN de
 * pánico, se hacían sin el PIN. En Android «activar una defensa es libre;
 * apagarla exige el PIN». Aquí, sobre un almacén de verdad con aparato y PIN
 * (lo que usa el iPhone) y la sección de Seguridad de la común: cancelar o un
 * PIN equivocado dejan la defensa como estaba; el PIN bueno la apaga. Deja
 * capturas en build/capturas-defensas.
 */
class DefensasConPinTest {

    private class SelladoEnMemoria : Sellado {
        private val claves = mutableMapOf<String, ByteArray>()
        override fun sellar(alias: String, claro: ByteArray): ByteArray =
            CryptoPrimitives.aeadEncrypt(claves.getOrPut(alias) { CryptoPrimitives.randomBytes(32) }, alias.encodeToByteArray(), claro)
        override fun abrir(alias: String, sellado: ByteArray): ByteArray {
            val clave = claves[alias] ?: throw VaultUnavailableException("sin clave para $alias")
            return try {
                CryptoPrimitives.aeadDecrypt(clave, alias.encodeToByteArray(), sellado)
            } catch (e: Exception) {
                throw VaultUnavailableException("no abre $alias", e)
            }
        }
        override fun existe(alias: String): Boolean = alias in claves
        override fun destruir(alias: String) { claves.remove(alias) }
    }

    private fun t(r: StringResource) = runBlocking { getString(r) }
    private val PIN = "2468"
    private val PANICO = "1357"

    private fun servicios(): ServiciosEscritorio {
        val dir = Fichero(Files.createTempDirectory("privchat-defensas").toFile().absolutePath)
        val almacen = AlmacenEscritorio.estrenarConDispositivo(dir, SelladoEnMemoria())
        val s = ServiciosEscritorio(almacen)
        s.ponerPin(PIN)
        s.ponerPinDePanico(PANICO)
        s.preferencias.bloqueoApp = true
        Intentos.setBorrarPorIntentos(true)
        return s
    }

    private fun DesktopComposeUiTest.montar(s: ServiciosEscritorio) {
        setContent {
            TemaPrivChat {
                Surface {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                        SeccionSeguridad(s) {}
                    }
                }
            }
        }
    }

    private fun DesktopComposeUiTest.interruptor(i: Int): SemanticsNodeInteraction =
        onAllNodes(isToggleable())[i]

    private fun DesktopComposeUiTest.capturar(nombre: String) {
        val salida = File("build/capturas-defensas").apply { mkdirs() }
        // Con un diálogo abierto hay dos raíces: la última es el diálogo.
        val raices = onAllNodes(isRoot())
        val n = raices.fetchSemanticsNodes().size
        ImageIO.write(raices[n - 1].captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))
    }

    private fun DesktopComposeUiTest.teclearYConfirmar(pin: String) {
        onNodeWithText(t(Res.string.pin_current)).performTextInput(pin)
        onNodeWithText(t(Res.string.confirm_pin_ok)).performClick()
    }

    private fun DesktopComposeUiTest.esperarTexto(texto: String) =
        waitUntil(timeoutMillis = 20_000) { onAllNodesWithText(texto).fetchSemanticsNodes().isNotEmpty() }

    private fun DesktopComposeUiTest.esperarSinTexto(texto: String) =
        waitUntil(timeoutMillis = 20_000) { onAllNodesWithText(texto).fetchSemanticsNodes().isEmpty() }

    @Test
    fun apagarElBloqueoPideElPin() = runDesktopComposeUiTest(width = 420, height = 1400) {
        val s = servicios()
        montar(s)
        interruptor(0).assertIsOn().performClick()
        onNodeWithText(t(Res.string.confirm_disable_app_lock)).assertExists()
        capturar("1-apagar-bloqueo-pide-pin")
        // Cancelar: sigue encendido.
        onNodeWithText(t(Res.string.cancel)).performClick()
        interruptor(0).assertIsOn()
        assertTrue(s.preferencias.bloqueoApp)
        // PIN equivocado (y el de pánico tampoco vale): sigue encendido.
        interruptor(0).performClick()
        teclearYConfirmar(PANICO)
        esperarTexto(t(Res.string.pin_wrong))
        capturar("2-pin-equivocado")
        assertTrue(s.preferencias.bloqueoApp)
        // El bueno lo apaga.
        onNodeWithText(t(Res.string.cancel)).performClick()
        interruptor(0).performClick()
        teclearYConfirmar(PIN)
        esperarSinTexto(t(Res.string.confirm_disable_app_lock))
        interruptor(0).assertIsOff()
        assertFalse(s.preferencias.bloqueoApp)
        // Encenderlo otra vez es libre.
        interruptor(0).performClick()
        onAllNodesWithText(t(Res.string.confirm_disable_app_lock)).assertCountEquals0()
        assertTrue(s.preferencias.bloqueoApp)
    }

    @Test
    fun apagarElBorradoPorIntentosPideElPin() = runDesktopComposeUiTest(width = 420, height = 1400) {
        val s = servicios()
        montar(s)
        // El segundo interruptor es «Borrar tras intentos fallidos».
        interruptor(1).performScrollTo().assertIsOn().performClick()
        onNodeWithText(t(Res.string.confirm_disable_wipe)).assertExists()
        onNodeWithText(t(Res.string.cancel)).performClick()
        interruptor(1).assertIsOn()
        assertTrue(Intentos.borrarPorIntentos())
        interruptor(1).performClick()
        teclearYConfirmar(PIN)
        esperarSinTexto(t(Res.string.confirm_disable_wipe))
        interruptor(1).assertIsOff()
        assertFalse(Intentos.borrarPorIntentos())
        interruptor(1).performClick()
        onAllNodesWithText(t(Res.string.confirm_disable_wipe)).assertCountEquals0()
        assertTrue(Intentos.borrarPorIntentos())
    }

    @Test
    fun cambiarOQuitarElPinDePanicoPideElPin() = runDesktopComposeUiTest(width = 420, height = 1600) {
        val s = servicios()
        montar(s)
        // Cambiar: primero el PIN; con el bueno se abre el diálogo de pánico.
        onNodeWithText(t(Res.string.identity_panic_pin_change)).performScrollTo().performClick()
        onNodeWithText(t(Res.string.confirm_change_panic)).assertExists()
        onAllNodesWithText(t(Res.string.pin_repeat)).assertCountEquals0()
        teclearYConfirmar(PIN)
        esperarTexto(t(Res.string.pin_repeat))
        onNodeWithText(t(Res.string.cancel)).performClick()
        // Quitar: cancelar lo deja; un PIN equivocado lo deja; el bueno lo quita.
        onNodeWithText(t(Res.string.identity_panic_pin_remove)).performScrollTo().performClick()
        onNodeWithText(t(Res.string.confirm_remove_panic)).assertExists()
        capturar("3-quitar-panico-pide-pin")
        onNodeWithText(t(Res.string.cancel)).performClick()
        assertTrue(s.hayPinDePanico())
        onNodeWithText(t(Res.string.identity_panic_pin_remove)).performClick()
        teclearYConfirmar("0000")
        esperarTexto(t(Res.string.pin_wrong))
        assertTrue(s.hayPinDePanico())
        onNodeWithText(t(Res.string.cancel)).performClick()
        onNodeWithText(t(Res.string.identity_panic_pin_remove)).performClick()
        teclearYConfirmar(PIN)
        // Se espera a la pantalla (el botón «Quitar» desaparece al acabar) y no
        // al fichero: en Windows, leerlo mientras se reescribe da «en uso».
        esperarSinTexto(t(Res.string.identity_panic_pin_remove))
        assertEquals(false, s.hayPinDePanico())
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountEquals0() =
        assertEquals(0, fetchSemanticsNodes().size)
}
