@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.storage.DatabaseKey
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.p2pmsg.storage.SelladoPassphrase
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.abrirAlmacenCifrado
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.entrada_abrir
import es.secureaudit.privchat.escritorio.app.recursos.entrada_error_incorrecta
import es.secureaudit.privchat.escritorio.app.recursos.pin_understood
import es.secureaudit.privchat.escritorio.app.recursos.roto_conservar
import es.secureaudit.privchat.escritorio.app.recursos.roto_texto_pc
import es.secureaudit.privchat.escritorio.app.recursos.roto_titulo
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * El estado roto en la pantalla de entrada del PC (fallo 124, 2.24.1): la
 * frase buena con la base ilegible enseña «PrivChat no puede abrir tus
 * conversaciones» y sus salidas, nunca «esa frase no abre este almacén»; y
 * «Conservar mi identidad» aparta la base y entra con una vacía.
 */
class EstadoRotoPcTest {

    private fun t(r: StringResource) = runBlocking { getString(r) }

    @Test
    fun laFraseBuenaConLaBaseIlegibleEnsenaElEstadoRotoYConservarEntra() = runDesktopComposeUiTest(width = 900, height = 1000) {
        val raiz = Files.createTempDirectory("privchat-roto").toFile()
        val dir = Fichero(raiz.absolutePath)
        val frase = "abeja rio nube ancla musgo"
        val peer = AlmacenEscritorio.estrenar(dir, frase.toCharArray()).use { a ->
            a.storage.setSetting("antes", "de romperse")
            a.identity.peerId
        }
        // La base pasa a una clave que nadie sabe derivar: lo que dejaba el fallo 124.
        val ruta = File(raiz, AlmacenEscritorio.BASE)
        val pass = DatabaseKey(dir, SelladoPassphrase.abrir(dir, frase.toCharArray())).derive(null).databasePassphrase
        SecureStorage.borrarAuxiliares(ruta)
        abrirAlmacenCifrado(ruta.absolutePath, pass).let { al -> al.cambiarPassphrase("una clave que nadie sabe".toCharArray()); al.cerrar() }

        var abierto: AlmacenEscritorio? = null
        setContent { TemaPrivChat { PantallaEntrada(dir) { abierto = it } } }
        onNode(hasSetTextAction()).performTextInput(frase)
        onNodeWithText(t(Res.string.entrada_abrir)).performClick()
        waitUntil(timeoutMillis = 60_000) { onAllNodesWithText(t(Res.string.roto_titulo)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText(t(Res.string.roto_texto_pc)).assertIsDisplayed()
        assertTrue("nunca «frase incorrecta»", onAllNodesWithText(t(Res.string.entrada_error_incorrecta)).fetchSemanticsNodes().isEmpty())

        onNodeWithText(t(Res.string.roto_conservar)).performClick()
        onNodeWithText(t(Res.string.pin_understood)).performClick()
        waitUntil(timeoutMillis = 60_000) { abierto != null }
        abierto!!.use { a ->
            assertEquals("la misma identidad", peer, a.identity.peerId)
            assertEquals("la base es nueva", null, a.storage.getSetting("antes"))
        }
        assertTrue("la base ilegible se apartó, no se borró", raiz.list()!!.any { it.startsWith(AlmacenEscritorio.BASE + ".ilegible-") })
        raiz.deleteRecursively()
    }
}
