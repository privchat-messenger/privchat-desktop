@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.CanalDeLaApp
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.VersionNuevaPc
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * O2 de docs/diseno-apariencia.md: el aviso de versión nueva de las descargas
 * directas del PC, con el `version.json` **de verdad** de la web
 * (web/descargas/version.json, el que lee también Android) y un almacén de
 * verdad. Sin red: la parte de Tor es `torHttpGet`, la de siempre.
 */
class VersionNuevaPcTest {

    private lateinit var dir: File
    private lateinit var almacen: AlmacenEscritorio
    private val json = File("../web/descargas/version.json").readText()

    @Before
    fun preparar() {
        dir = Files.createTempDirectory("privchat-version").toFile()
        almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para la version".toCharArray())
    }

    @After
    fun limpiar() {
        runCatching { almacen.close() }
        dir.deleteRecursively()
    }

    @Test
    fun leeLaVersionDeCadaPaqueteDelEscritorio() {
        for (p in listOf("msi", "deb", "appimage", "mac")) {
            val v = VersionNuevaPc.versionDelPaquete(json, p)
            assertTrue("$p: $v", v != null && v.matches(Regex("""\d+\.\d+\.\d+""")))
        }
        // La de Android no es del escritorio.
        assertNull(VersionNuevaPc.versionDelPaquete("{\"android\":{\"version\":\"9.9.9\"}}", "msi"))
        assertNull(VersionNuevaPc.versionDelPaquete("<html>404</html>", "msi"))
    }

    @Test
    fun comparaNumeroANumero() {
        assertTrue(VersionNuevaPc.esMasNueva("1.10.0", "1.9.3"))
        assertTrue(VersionNuevaPc.esMasNueva("1.18.2", "1.18.1"))
        assertFalse(VersionNuevaPc.esMasNueva("1.18.1", "1.18.1"))
        assertFalse(VersionNuevaPc.esMasNueva("1.17.9", "1.18.0"))
        // Sin empaquetar («escritorio») nunca avisa.
        assertFalse(VersionNuevaPc.esMasNueva("9.9.9", "escritorio"))
    }

    @Test
    fun avisaSoloEnUnaDescargaDirectaYSeOculta() {
        val s = almacen.storage
        val publicada = VersionNuevaPc.versionDelPaquete(json, "msi")!!
        // Una copia del .msi más vieja que la publicada: aviso.
        assertTrue(VersionNuevaPc.procesarRespuesta(s, json, "msi", CanalDeLaApp.MSI, actual = "1.0.0"))
        assertEquals(publicada, VersionNuevaPc.aviso.value)
        // Ocultarla la quita y no vuelve con la misma versión.
        VersionNuevaPc.ocultar(s)
        VersionNuevaPc.refrescar(s, CanalDeLaApp.MSI, actual = "1.0.0")
        assertNull(VersionNuevaPc.aviso.value)
        // La misma versión que la publicada: nada.
        assertTrue(VersionNuevaPc.procesarRespuesta(s, json, "msi", CanalDeLaApp.MSI, actual = publicada))
        assertNull(VersionNuevaPc.aviso.value)
        // En una tienda ni se avisa.
        VersionNuevaPc.procesarRespuesta(s, json, "msi", CanalDeLaApp.MSI, actual = "0.1.0")
        VersionNuevaPc.refrescar(s, CanalDeLaApp.MICROSOFT_STORE, actual = "0.1.0")
        assertNull(VersionNuevaPc.aviso.value)
        assertFalse(VersionNuevaPc.disponible(CanalDeLaApp.SNAP))
        assertFalse(VersionNuevaPc.disponible(CanalDeLaApp.MAC_APP_STORE))
        assertTrue(VersionNuevaPc.disponible(CanalDeLaApp.APPIMAGE))
        // Apagado el ajuste, tampoco.
        VersionNuevaPc.setAvisar(s, false, actual = "0.1.0")
        assertNull(VersionNuevaPc.aviso.value)
        assertFalse(VersionNuevaPc.avisar(s))
    }

    @Test
    fun laTarjetaDeLaLista() = runDesktopComposeUiTest(width = 420, height = 200) {
        val s = ServiciosEscritorio(almacen)
        setContent { TemaPrivChat { Surface { TarjetaVersionNuevaPc(s, "1.19.0") } } }
        waitForIdle()
        onNodeWithText("1.19.0", substring = true).assertExists()
        val salida = File("build/capturas-lote-d").apply { mkdirs() }
        ImageIO.write(onAllNodes(isRoot())[0].captureToImage().toAwtImage(), "png", File(salida, "3-tarjeta-version-nueva.png"))
    }
}
