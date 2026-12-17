@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.storage.OperacionDeClaves
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Preferencias
import es.secureaudit.privchat.escritorio.app.recursos.*
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Container
import java.awt.Window
import java.io.File
import java.nio.file.Files
import javax.swing.JFileChooser
import javax.swing.SwingUtilities

/**
 * El fallo 128 de Android (`docs/implementacion.md` §4.191), buscado aquí: la
 * app se caía al borrar la identidad, al traer una mudanza y al restaurar una
 * copia porque la pantalla releía el PIN con el material a medio borrar.
 *
 * Es la ventana entera ([Aplicacion]) con sus servicios reales —Tor incluido
 * si hay nativa—, pulsando los botones. Una excepción en la composición hace
 * fallar la prueba, que es lo que en la app sería el cierre.
 *
 * `PRIVCHAT_F128=<veces>` la enciende; con `PRIVCHAT_F128_FICHEROS=<carpeta>`
 * la mudanza y la copia son las hechas en un Android (con otro sellado y PIN).
 */
class Fallo128EscritorioTest {
    /** Sin pantalla (el Mac por SSH) `getString` no va: los textos se leen dentro de la composición. */
    private val textos = mutableMapOf<StringResource, String>()
    private fun t(r: StringResource) = textos[r] ?: runBlocking { getString(r) }
    private val veces = System.getenv("PRIVCHAT_F128")?.toIntOrNull() ?: 0

    private fun DesktopComposeUiTest.esperar(r: StringResource, ms: Long = 90_000) =
        waitUntil(timeoutMillis = ms) { onAllNodesWithText(t(r)).fetchSemanticsNodes().isNotEmpty() }

    private fun DesktopComposeUiTest.pulsar(r: StringResource) {
        esperar(r)
        onAllNodes(hasText(t(r)) and hasClickAction()).onFirst().performClick()
    }

    /** Cuenta las excepciones que ningún hilo recoge: en la app empaquetada serían un cierre o un aviso. */
    private fun sinExcepciones(bloque: () -> Unit) {
        val sueltas = java.util.Collections.synchronizedList(mutableListOf<Throwable>())
        val antes = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> sueltas += e }
        try { bloque() } finally { Thread.setDefaultUncaughtExceptionHandler(antes) }
        assertTrue("excepciones sueltas: ${sueltas.joinToString { it.stackTraceToString() }}", sueltas.isEmpty())
    }

    /** El selector de ficheros de verdad (el de Swing, también en Windows), pulsado desde otro hilo. */
    private fun eligiendo(fichero: File, bloque: () -> Unit) {
        val so = System.getProperty("os.name")
        System.setProperty("os.name", "Linux")
        val hilo = Thread {
            fun buscar(c: Container): JFileChooser? = c.components.firstNotNullOfOrNull { (it as? JFileChooser) ?: (it as? Container)?.let(::buscar) }
            repeat(300) {
                Thread.sleep(100)
                val s = Window.getWindows().filter { it.isShowing }.firstNotNullOfOrNull { buscar(it) } ?: return@repeat
                SwingUtilities.invokeLater { s.selectedFile = fichero; println("F128 elegido ${s.selectedFile} existe=${fichero.isFile}"); s.approveSelection() }
                return@Thread
            }
        }.apply { isDaemon = true; start() }
        try { bloque(); hilo.join(35_000) } finally { System.setProperty("os.name", so) }
    }

    private fun DesktopComposeUiTest.crear() {
        pulsar(Res.string.entrada_crear)
        pulsar(Res.string.condiciones_aceptar)
        esperar(Res.string.lista_vacia_titulo)
    }

    private fun DesktopComposeUiTest.borrar() {
        pulsar(Res.string.contacts_my_identity)
        esperar(Res.string.identity_wipe)
        onAllNodes(hasText(t(Res.string.identity_wipe)) and hasClickAction()).onFirst().performScrollTo().performClick()
        pulsar(Res.string.identity_wipe_confirm)
        esperar(Res.string.entrada_estrenar_titulo)
    }

    private fun ventana(bloque: DesktopComposeUiTest.(dir: Fichero) -> Unit) = sinExcepciones {
        // Con la nativa del árbol, o la que diga quien lanza la prueba: Tor de verdad.
        System.getenv("PRIVCHAT_F128_NATIVO")?.let { System.setProperty("privchat.nativo", it) }
        runDesktopComposeUiTest(width = 1100, height = 900) {
            val dir = Fichero(Files.createTempDirectory("privchat-f128").toFile().absolutePath)
            setContent {
                for (r in listOf(Res.string.entrada_crear, Res.string.condiciones_aceptar, Res.string.lista_vacia_titulo, Res.string.contacts_my_identity,
                    Res.string.identity_wipe, Res.string.identity_wipe_confirm, Res.string.entrada_estrenar_titulo)) textos[r] = org.jetbrains.compose.resources.stringResource(r)
                TemaPrivChat { Aplicacion(dirReal = dir, hayNativa = true, tema = Preferencias.Tema.SISTEMA) {} }
                // El control: con el mismo defecto de Android puesto a propósito, la prueba tiene que fallar.
                if (System.getenv("PRIVCHAT_F128_CONTROL") == "1") {
                    val enCurso by OperacionDeClaves.estado.collectAsState()
                    remember(enCurso) { if (AlmacenEscritorio.existe(dir) || enCurso != null) File(dir.absolutePath, "identity.bin").readBytes().size else 0 }
                }
            }
            bloque(dir)
        }
    }

    @Test
    fun borrarLaIdentidadNoCierraLaApp() {
        assumeTrue(veces > 0)
        ventana { dir ->
            repeat(veces) { i ->
                crear()
                assertTrue(AlmacenEscritorio.existe(dir))
                Thread.sleep(if (i % 2 == 0) 300 else 6_000) // con Tor empezando y con Tor ya andando
                borrar()
                assertFalse(AlmacenEscritorio.existe(dir))
                println("F128 borrado ${i + 1} bien")
            }
        }
    }

    private fun traer(fichero: File, frase: String, mudanza: Boolean, pin: String?, peer: String) = ventana { dir ->
        repeat(veces) { i ->
            crear()
            Thread.sleep(if (i % 2 == 0) 300 else 6_000)
            onAllNodes(hasText(t(Res.string.copia_restaurar)) and hasClickAction()).onFirst().performScrollTo().performClick()
            esperar(Res.string.copia_elegir_fichero)
            eligiendo(fichero) { pulsar(Res.string.copia_elegir_fichero); waitForIdle() }
            waitUntil(timeoutMillis = 20_000) { onAllNodesWithText(fichero.name).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(hasSetTextAction()).onFirst().performTextInput(frase)
            pulsar(Res.string.copia_restaurar_abrir)
            val confirmar = if (mudanza) Res.string.mudanza_importar_confirmar else Res.string.copia_restaurar_boton
            esperar(confirmar)
            if (!mudanza) onAllNodes(isToggleable()).onFirst().performScrollTo().performClick()
            if (pin != null) onAllNodes(hasSetTextAction()).onFirst().performScrollTo().performTextInput(pin)
            pulsar(confirmar)
            // Vuelve a la ventana con la identidad traída: su canal está en la lista.
            waitUntil(timeoutMillis = 120_000) { onAllNodes(hasText("Canal-otra", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            // La marca de las condiciones no viene en lo hecho en Android: se aceptan en el PC, como cualquiera.
            waitForIdle()
            if (onAllNodesWithText(t(Res.string.condiciones_aceptar)).fetchSemanticsNodes().isNotEmpty()) pulsar(Res.string.condiciones_aceptar)
            pulsar(Res.string.contacts_my_identity)
            esperar(Res.string.identity_wipe)
            val textos = onAllNodes(androidx.compose.ui.test.SemanticsMatcher("todo") { true }, useUnmergedTree = true).fetchSemanticsNodes()
                .flatMap { n -> n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text).orEmpty().map { it.text } }
            assertTrue("la identidad es la traída: $textos", textos.any { it.startsWith(peer) })
            onAllNodes(hasText(t(Res.string.identity_wipe)) and hasClickAction()).onFirst().performScrollTo().performClick()
            pulsar(Res.string.identity_wipe_confirm)
            esperar(Res.string.entrada_estrenar_titulo)
            println("F128 ${if (mudanza) "mudanza" else "copia"} ${i + 1} bien")
        }
    }

    private fun carpeta(): File {
        val c = System.getenv("PRIVCHAT_F128_FICHEROS")
        assumeTrue("solo con PRIVCHAT_F128_FICHEROS", veces > 0 && c != null)
        return File(c!!)
    }

    @Test
    fun traerUnaMudanzaDeAndroidNoCierraLaApp() =
        traer(File(carpeta(), "privchat-ac45b364.privchat-mudanza"), "frase-de-prueba-mudanza-2026", true, "482615", "ac45b364")

    @Test
    fun restaurarUnaCopiaDeAndroidNoCierraLaApp() =
        carpeta().let { traer(File(it, "copia-android"), File(it, "frase-copia-de-prueba.txt").readLines().joinToString(" ").trim(), false, "482615", "ac45b364") }
}
