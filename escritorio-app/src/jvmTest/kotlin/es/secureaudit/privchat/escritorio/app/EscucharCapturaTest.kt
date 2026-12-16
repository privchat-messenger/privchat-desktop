@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.habla_escuchar
import es.secureaudit.privchat.escritorio.app.recursos.habla_etiqueta
import es.secureaudit.privchat.escritorio.app.recursos.habla_parar
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible
import kotlinx.coroutines.runBlocking
import kotlin.time.Duration.Companion.minutes
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * «Escuchar la traducción» (F3) en la pantalla de verdad y **sin red**
 * (docs/diseno-traduccion-chats.md §14.4): los servicios enteros pero sin
 * arrancar (ni Tor ni nada que hable), el botón de verdad, la voz de verdad
 * de esta plataforma y el altavoz de verdad. Se pulsa, suena, acaba sola; se
 * vuelve a pulsar y se para; un idioma sin voz sale apagado con «No
 * disponible». Sonar no deja ni un fichero nuevo en el perfil.
 *
 * Solo donde la voz es la del sistema (Windows, macOS): donde es un paquete
 * hay que bajarlo, y eso lo prueba `HablaPaqueteTorRealTest`. Suena de verdad
 * por el altavoz, así que se pide: `PRIVCHAT_ESCUCHAR=1`.
 */
class EscucharCapturaTest {

    private val salida = File("build/capturas-escuchar").apply { mkdirs() }

    private fun DesktopComposeUiTest.capturar(nombre: String) {
        val raices = onAllNodes(isRoot())
        val n = raices.fetchSemanticsNodes().size
        ImageIO.write(raices[n - 1].captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))
        println(">>> captura ${File(salida, "$nombre.png").absolutePath}")
    }

    private fun DesktopComposeUiTest.cuantos(texto: String) = onAllNodesWithText(texto, substring = true).fetchSemanticsNodes().size

    private fun DesktopComposeUiTest.hasta(que: String, segundos: Long, condicion: () -> Boolean) {
        val inicio = System.currentTimeMillis()
        waitUntil(timeoutMillis = segundos * 1000) { condicion() }
        println(">>> OK en ${(System.currentTimeMillis() - inicio) / 100 / 10.0} s: $que")
    }

    @Test
    fun seEscuchaSeParaYSinVozSaleApagado() = runDesktopComposeUiTest(width = 700, height = 320, testTimeout = 5.minutes) {
        assumeTrue("solo con PRIVCHAT_ESCUCHAR=1 (suena por el altavoz)", System.getenv("PRIVCHAT_ESCUCHAR") == "1")
        val escuchar = runBlocking { getString(Res.string.habla_escuchar) }
        val parar = runBlocking { getString(Res.string.habla_parar) }
        val sintetica = runBlocking { getString(Res.string.habla_etiqueta) }
        val noDisponible = runBlocking { getString(Res.string.no_disponible) }
        val raiz = Files.createTempDirectory("privchat-escuchar").toFile()
        val almacen = AlmacenEscritorio.estrenar(raiz, "una frase larga de prueba para escuchar".toCharArray())
        val sv = ServiciosEscritorio(almacen, displayName = "Ana")
        try {
            sv.idiomaDeLaApp = { "es" }
            val t = sv.traduccion
            assumeTrue("sin motor de habla en esta plataforma", t.hablaDisponible)
            assumeTrue("aquí la voz es un paquete: lo prueba HablaPaqueteTorRealTest", !t.hablaConPaquete)
            assumeTrue("sin voz en español en este aparato", t.hablaAdmite("es"))
            // Un idioma de la app para el que este aparato no tenga voz, si lo hay.
            val sinVoz = listOf("fa", "uk", "tr", "ar", "zh", "ru", "it", "pt", "de", "fr").firstOrNull { !t.hablaAdmite(it) }
            println(">>> idioma sin voz en este aparato: $sinVoz")
            setContent {
                TemaPrivChat {
                    Surface {
                        Box(Modifier.fillMaxSize().padding(16.dp)) {
                            val trad = rememberTraduccionDeChat(sv, "chat", emptyList()) { emptyMap() }
                            CompositionLocalProvider(LocalTraduccionChat provides trad) {
                                androidx.compose.foundation.layout.Column {
                                    val c = MaterialTheme.colorScheme
                                    EscucharTraduccion("m1", "Dijo que había creado un timbre que funciona con la wifi de casa y que lo tiene puesto en la puerta.", "es", c.onSurfaceVariant, c.primary, c.surfaceContainerHigh)
                                    EscucharTraduccion("m2", "Buenos días. El tren sale a las ocho de la mañana, no llegues tarde, que luego no hay otro hasta las doce.", "es", c.onSurfaceVariant, c.primary, c.surfaceContainerHigh)
                                    if (sinVoz != null) EscucharTraduccion("m3", "…", sinVoz, c.onSurfaceVariant, c.primary, c.surfaceContainerHigh)
                                }
                            }
                        }
                    }
                }
            }
            val botones = if (sinVoz != null) 3 else 2
            hasta("los botones «Escuchar la traducción», cada uno con «Voz sintética»", 30) { cuantos(escuchar) == botones && cuantos(sintetica) == 2 }
            if (sinVoz != null) assertEquals("sin voz: apagado y «No disponible», sin motivos", 1, cuantos(noDisponible))
            capturar("1-botones")
            fun ficheros() = raiz.walkTopDown().filter { it.isFile }.map { it.relativeTo(raiz).path }.toSortedSet()
            val antes = ficheros()

            onAllNodesWithText(escuchar)[0].performClick()
            val s0 = System.currentTimeMillis()
            hasta("suena la primera", 60) { Reproduccion.sonando && Reproduccion.actual == idHabla("m1") }
            assertEquals("mientras suena, el botón es «Parar»", 1, cuantos(parar))
            assertEquals("la etiqueta sigue a la vista mientras suena", 2, cuantos(sintetica))
            assertTrue("el altavoz de verdad está sonando", Altavoz.sonando())
            capturar("2-sonando")
            hasta("acaba sola", 60) { !Reproduccion.sonando && cuantos(parar) == 0 }
            val sono = System.currentTimeMillis() - s0
            println(">>> sonó $sono ms")
            assertTrue("sonó un rato de verdad ($sono ms)", sono > 2_000)

            onAllNodesWithText(escuchar)[1].performClick()
            hasta("suena la segunda", 60) { Reproduccion.sonando && Reproduccion.actual == idHabla("m2") && cuantos(parar) == 1 }
            val p0 = System.currentTimeMillis()
            onAllNodesWithText(parar)[0].performClick()
            hasta("se para al pulsar", 10) { !Reproduccion.sonando && cuantos(parar) == 0 && cuantos(escuchar) == botones }
            assertTrue("se paró en seguida", System.currentTimeMillis() - p0 < 3_000)
            assertEquals("escuchar no deja ficheros nuevos en el perfil", antes, ficheros())
            capturar("3-parada")
        } finally {
            runCatching { sv.close() }
            raiz.deleteRecursively()
        }
    }
}
