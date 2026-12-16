package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * **La persona impaciente con el gesto de grabar** en el chat de un grupo
 * (criterio de «hecho» de la fase 1 de las llamadas en grupo,
 * docs/diseno-llamadas-grupo-y-directos.md §17): la pantalla de verdad del
 * escritorio y del iPhone (`Conversacion`), los servicios de verdad, **el
 * micrófono de verdad de esta máquina** y el ratón de la prueba haciendo lo
 * que hace alguien con prisa.
 *
 * 1. Mantener y soltar: una nota, una sola.
 * 2. Soltar justo al empezar, antes de que el micro haya abierto: no queda
 *    ninguna grabación en marcha sin dedo que la sujete, y el botón vuelve a
 *    servir.
 * 3. Tocar (manos libres) y pulsar «Enviar» dos y cuatro veces seguidas: una
 *    nota, una sola.
 * 4. Tocar el micro dos veces seguidas: una sola grabación; descartar dos
 *    veces: ninguna nota, y el botón vuelve a servir.
 *
 * Sin micrófono en el equipo no hay nada que probar y la prueba se salta: el
 * botón es entonces «enviar», apagado. Sin Tor: no se llama a `arrancar()`.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class NotaVozGrupoImpacienteTest {

    private val salida = File("build/capturas-real").apply { mkdirs() }

    private fun t(r: StringResource) = runBlocking { getString(r) }

    private fun servicios(): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-impaciente").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para la persona impaciente".toCharArray())
        val s = ServiciosEscritorio(almacen)
        s.preferencias.condicionesAceptadas = true
        return s
    }

    /** El reloj de la prueba y el de verdad, a la vez: el micro graba en tiempo real. */
    private fun DesktopComposeUiTest.pasar(ms: Long) {
        var queda = ms
        while (queda > 0) {
            val paso = minOf(50L, queda)
            Thread.sleep(paso)
            mainClock.advanceTimeBy(paso)
            queda -= paso
        }
    }

    private fun DesktopComposeUiTest.hasta(que: String, ms: Long = 15_000, condicion: () -> Boolean) {
        var queda = ms
        while (queda > 0) {
            if (condicion()) return
            pasar(100)
            queda -= 100
        }
        capturar("impaciente-fallo")
        assertTrue("tiempo agotado esperando: $que", condicion())
    }

    private fun DesktopComposeUiTest.capturar(nombre: String) {
        runCatching { ImageIO.write(onNode(isRoot()).captureToImage().toAwtImage(), "png", File(salida, "$nombre.png")) }
    }

    private fun DesktopComposeUiTest.hayTexto(texto: String) = onAllNodesWithText(texto).fetchSemanticsNodes().isNotEmpty()
    private fun DesktopComposeUiTest.hayDescripcion(texto: String) = onAllNodesWithContentDescription(texto).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun elGestoDeGrabarEnUnGrupoAguantaLaPrisa() {
        assumeTrue("sin micrófono en este equipo no hay gesto que probar", Microfono.disponible)
        val s = servicios()
        try {
            sembrarDemo(s, "es")
            s.engine.seedDemoGrupo("Excursión", "Clara", "¿a qué hora salimos?", "A las nueve en la plaza", "allí estaré")
            s.engine.refresh()
            val gid = s.engine.state.value.grupos.first().groupId
            fun notas() = s.engine.state.value.messages(gid).count { it.outgoing && it.attachment != null }
            val micro = t(Res.string.cd_hold_record)
            val grabando = t(Res.string.voice_recording)
            val enviar = t(Res.string.enviar)
            val cerrar = t(Res.string.cerrar)

            runDesktopComposeUiTest(width = 1000, height = 760) {
                mainClock.autoAdvance = false
                setContent {
                    TemaPrivChat(true) {
                        Surface {
                            Box(Modifier.fillMaxSize()) {
                                val estado by s.engine.state.collectAsState()
                                Conversacion(
                                    s, gid, esGrupo = true, soloLectura = false,
                                    mensajes = estado.messages(gid), grupo = estado.grupo(gid), contactos = estado.contacts,
                                )
                            }
                        }
                    }
                }
                pasar(600)
                hasta("el micrófono está en la barra del grupo") { hayDescripcion(micro) }
                assertEquals(0, notas())

                // --- 1. Mantener y soltar: una nota. ---
                onNodeWithContentDescription(micro).performMouseInput { moveTo(center); press() }
                pasar(400)
                hasta("empieza a grabar") { hayTexto(grabando) }
                capturar("impaciente-1-grabando")
                pasar(1_300)
                onNodeWithContentDescription(micro).performMouseInput { release() }
                hasta("la nota se envía") { notas() == 1 }
                pasar(1_000)
                assertEquals("una nota, una sola", 1, notas())
                assertFalse("y ya no se graba", hayTexto(grabando))

                // --- 2. Soltar justo al empezar, antes de que el micro haya abierto. ---
                onNodeWithContentDescription(micro).performMouseInput { moveTo(center); press() }
                // Pasa el umbral de pulsación sin dar tiempo real al micro: la
                // orden de soltar llega mientras la grabación arranca.
                mainClock.advanceTimeBy(260)
                onNodeWithContentDescription(micro).performMouseInput { release() }
                pasar(3_000)
                assertFalse("no queda ninguna grabación en marcha sin dedo", hayTexto(grabando))
                assertEquals("y no sale ninguna nota de un roce", 1, notas())
                hasta("el botón del micro vuelve a estar") { hayDescripcion(micro) }
                // El botón sigue sirviendo.
                onNodeWithContentDescription(micro).performMouseInput { moveTo(center); press() }
                pasar(400)
                hasta("vuelve a grabar después del roce") { hayTexto(grabando) }
                pasar(1_200)
                onNodeWithContentDescription(micro).performMouseInput { release() }
                hasta("la segunda nota se envía") { notas() == 2 }

                // --- 3. Manos libres, y «Enviar» cuatro veces seguidas. ---
                pasar(500)
                onNodeWithContentDescription(micro).performMouseInput { moveTo(center); press(); release() }
                hasta("sale la barra de manos libres") { hayTexto(grabando) && hayTexto(enviar) }
                capturar("impaciente-3-manos-libres")
                pasar(1_300)
                repeat(4) { runCatching { onNodeWithText(enviar).performMouseInput { moveTo(center); press(); release() } } }
                hasta("la tercera nota se envía") { notas() == 3 }
                pasar(1_500)
                assertEquals("cuatro pulsaciones, una nota", 3, notas())
                assertFalse(hayTexto(grabando))

                // --- 4. Dos toques seguidos al micro; descartar dos veces. ---
                hasta("el micro vuelve") { hayDescripcion(micro) }
                onNodeWithContentDescription(micro).performMouseInput { moveTo(center); press(); release() }
                runCatching { onNodeWithContentDescription(micro).performMouseInput { moveTo(center); press(); release() } }
                hasta("una barra de manos libres") { hayTexto(grabando) && hayDescripcion(cerrar) }
                pasar(800)
                repeat(2) { runCatching { onNodeWithContentDescription(cerrar).performMouseInput { moveTo(center); press(); release() } } }
                pasar(2_000)
                assertFalse("descartada: ya no se graba", hayTexto(grabando))
                assertEquals("y no se ha enviado nada más", 3, notas())
                hasta("el micro vuelve tras descartar") { hayDescripcion(micro) }
                // Y sigue sirviendo.
                onNodeWithContentDescription(micro).performMouseInput { moveTo(center); press() }
                pasar(400)
                hasta("graba después de descartar") { hayTexto(grabando) }
                pasar(1_200)
                onNodeWithContentDescription(micro).performMouseInput { release() }
                hasta("la cuarta nota se envía") { notas() == 4 }
                pasar(1_000)
                assertEquals(4, notas())
                capturar("impaciente-4-final")
            }
        } finally {
            s.close()
        }
    }
}
