package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.Rutas
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * «Donar» se esconde SOLO en la copia de la Mac App Store (19-10-2026, pauta
 * 3.1.1 de Apple): el zip de la web, Windows y Linux lo siguen enseñando.
 */
class DonarAppleTest {

    private fun paqueteFalso(conRecibo: Boolean): String {
        val app = Files.createTempDirectory("privchat-app").toFile()
        val macos = File(app, "PrivChat.app/Contents/MacOS").apply { mkdirs() }
        if (conRecibo) File(app, "PrivChat.app/Contents/_MASReceipt").apply { mkdirs() }.let { File(it, "receipt").writeBytes(byteArrayOf(1)) }
        return File(macos, "PrivChat").absolutePath
    }

    @Test
    fun enEstePcSeEnsenaSalvoEnLaMacAppStore() {
        // En Windows y Linux siempre; en el Mac de desarrollo (sin recibo ni sandbox) también.
        assertTrue(donarDisponible)
    }

    @Test
    fun soloElReciboOElSandboxDeLaTiendaLoEsconden() {
        val sinRecibo = paqueteFalso(conRecibo = false)
        val conRecibo = paqueteFalso(conRecibo = true)
        assertFalse(enLaMacAppStore(sinRecibo, emptyMap(), Rutas.Sistema.MAC))
        assertTrue(enLaMacAppStore(conRecibo, emptyMap(), Rutas.Sistema.MAC))
        assertTrue(enLaMacAppStore(sinRecibo, mapOf("APP_SANDBOX_CONTAINER_ID" to "es.secureaudit.privchat"), Rutas.Sistema.MAC))
        assertFalse(enLaMacAppStore(null, emptyMap(), Rutas.Sistema.MAC))
        // El mismo recibo en otro sistema no significa nada.
        assertFalse(enLaMacAppStore(conRecibo, mapOf("APP_SANDBOX_CONTAINER_ID" to "x"), Rutas.Sistema.WINDOWS))
        assertFalse(enLaMacAppStore(conRecibo, emptyMap(), Rutas.Sistema.LINUX))
    }
}
