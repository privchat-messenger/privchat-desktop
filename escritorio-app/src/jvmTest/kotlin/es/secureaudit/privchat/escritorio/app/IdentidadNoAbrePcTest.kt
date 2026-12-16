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
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.p2pmsg.storage.VaultUnavailableException
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.entrada_empezar_cero_confirmar
import es.secureaudit.privchat.escritorio.app.recursos.load_retry
import es.secureaudit.privchat.escritorio.app.recursos.load_unavailable_title
import es.secureaudit.privchat.escritorio.app.recursos.load_wipe_and_start_over
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * O63 de docs/diseno-apariencia.md (14-11): en el iPhone, si el Llavero ya no
 * abre la identidad guardada, sale «No se pudo abrir tu identidad» con
 * «Reintentar» y «Borrar todo y empezar de cero», como `LoadScreens.kt` de
 * Android, y no un error suelto bajo el PIN. Se prueba con la entrada del
 * teléfono de verdad (`EntradaTelefono`) sobre un almacén estrenado con un
 * sellado y abierto con otro que ya no lo abre. Reintentar con el Llavero
 * igual de roto vuelve a la misma pantalla; borrar pide confirmación y, al
 * confirmar, tritura el almacén.
 */
class IdentidadNoAbrePcTest {

    private class SelladoEnMemoria : Sellado {
        private val claves = mutableMapOf<String, ByteArray>()
        override fun sellar(alias: String, claro: ByteArray): ByteArray =
            CryptoPrimitives.aeadEncrypt(claves.getOrPut(alias) { CryptoPrimitives.randomBytes(32) }, alias.encodeToByteArray(), claro)
        override fun abrir(alias: String, sellado: ByteArray): ByteArray {
            val clave = claves[alias] ?: throw VaultUnavailableException("sin clave para $alias")
            return CryptoPrimitives.aeadDecrypt(clave, alias.encodeToByteArray(), sellado)
        }
        override fun existe(alias: String): Boolean = alias in claves
        override fun destruir(alias: String) { claves.remove(alias) }
    }

    /** El Llavero tras restaurar el iPhone: las claves de antes ya no están. */
    private class LlaveroQueNoAbre : Sellado {
        override fun sellar(alias: String, claro: ByteArray): ByteArray = throw VaultUnavailableException("no sella")
        override fun abrir(alias: String, sellado: ByteArray): ByteArray = throw VaultUnavailableException("No existe la clave maestra '$alias' en el llavero")
        override fun existe(alias: String): Boolean = false
        override fun destruir(alias: String) {}
    }

    private fun t(r: StringResource) = runBlocking { getString(r) }

    @Test
    fun elLlaveroQueNoAbreEnsenaLaPantallaDeAndroid() = runDesktopComposeUiTest(width = 420, height = 800) {
        val raiz = Files.createTempDirectory("privchat-sin-llavero").toFile()
        val dir = Fichero(raiz.absolutePath)
        AlmacenEscritorio.estrenarConDispositivo(dir, SelladoEnMemoria()).close()
        assertTrue(AlmacenEscritorio.existe(dir))
        var borrado = false
        setContent {
            TemaPrivChat {
                Surface { EntradaTelefono(dir, LlaveroQueNoAbre(), alDemo = null, alAbrir = {}, alBorrado = { borrado = true }) }
            }
        }
        waitUntil(timeoutMillis = 20_000) { onAllNodesWithText(t(Res.string.load_unavailable_title)).fetchSemanticsNodes().isNotEmpty() }
        val salida = File("build/capturas-decisiones").apply { mkdirs() }
        ImageIO.write(onAllNodes(isRoot())[0].captureToImage().toAwtImage(), "png", File(salida, "1-identidad-no-abre.png"))
        // Reintentar con el Llavero igual de roto: la misma pantalla.
        onNodeWithText(t(Res.string.load_retry)).performClick()
        waitUntil(timeoutMillis = 20_000) { onAllNodesWithText(t(Res.string.load_unavailable_title)).fetchSemanticsNodes().isNotEmpty() }
        assertFalse("reintentar no borra nada", borrado)
        // Borrar pide confirmación; al confirmar, se tritura y se avisa.
        onNodeWithText(t(Res.string.load_wipe_and_start_over)).performClick()
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(t(Res.string.entrada_empezar_cero_confirmar)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText(t(Res.string.entrada_empezar_cero_confirmar)).performClick()
        waitUntil(timeoutMillis = 20_000) { borrado }
        assertFalse("el almacén ya no existe", AlmacenEscritorio.existe(dir))
        raiz.deleteRecursively()
    }

    /** El almacén envuelve el fallo del Llavero; la pantalla lo reconoce por la causa. */
    @Test
    fun elFalloDelLlaveroLlegaConSuCausa() {
        val raiz = Files.createTempDirectory("privchat-sin-llavero2").toFile()
        val dir = Fichero(raiz.absolutePath)
        AlmacenEscritorio.estrenarConDispositivo(dir, SelladoEnMemoria()).close()
        val e = runCatching { AlmacenEscritorio.abrirConDispositivo(dir, LlaveroQueNoAbre(), null) }.exceptionOrNull()
        assertTrue("$e", e is es.secureaudit.privchat.escritorio.ErrorDeAlmacen.AlmacenDanado && e.causa is VaultUnavailableException)
        raiz.deleteRecursively()
    }
}
