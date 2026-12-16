@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.p2pmsg.traduccion.IndiceTraduccion
import es.secureaudit.p2pmsg.traduccion.ModelosConocidos
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.habla_escuchar
import es.secureaudit.privchat.escritorio.app.recursos.habla_etiqueta
import es.secureaudit.privchat.escritorio.app.recursos.habla_parar
import es.secureaudit.privchat.escritorio.app.recursos.trad_chip
import es.secureaudit.privchat.escritorio.app.recursos.trad_de_ru
import es.secureaudit.privchat.escritorio.app.recursos.trad_descargar
import es.secureaudit.privchat.escritorio.app.recursos.voz_sin_voz
import es.secureaudit.privchat.escritorio.app.recursos.voz_transcribir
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
 * Las notas de voz **en la pantalla de verdad y por Tor de verdad**
 * (docs/diseno-traduccion-chats.md §14, F2, «hecho cuando» 1 a 3): dos
 * [ServiciosEscritorio] enteros, cada uno con su arti y su onion. Boris manda
 * a Ana cuatro notas Ogg Opus (voz humana en ruso, una larga, una con la voz
 * distorsionada y una de silencio). En la `Conversacion` real de Ana se pulsa
 * «Transcribir», se acepta la descarga del paquete de voz **por Tor desde
 * privchat.wiki**, y luego «Traducir del ruso» (que baja el ruso y el
 * español), y por último «Escuchar la traducción» (F3), que la dice con una
 * voz sintética del aparato. Las capturas quedan en build/capturas-voz.
 *
 * No corre sola (sale a la red, baja 288 MiB y tarda un cuarto de hora):
 *
 * ```
 * PRIVCHAT_VOZ_TOR=1 PRIVCHAT_VOZ_NOTAS=<carpeta con los .ogg> gradlew :escritorio-app:jvmTest --tests "*VozTorRealCapturaTest*"
 * ```
 */
class VozTorRealCapturaTest {

    private val salida = File("build/capturas-voz").apply { mkdirs() }
    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000

    private fun servicios(raiz: File, nombre: String): ServiciosEscritorio {
        val dir = File(raiz, nombre).apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para la traduccion".toCharArray())
        val sv = ServiciosEscritorio(almacen, displayName = nombre)
        sv.preferencias.condicionesAceptadas = true
        sv.idiomaDeLaApp = { "es" }
        return sv
    }

    private fun espera(que: String, minutos: Long, paso: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimoPaso = 0L
        while (System.currentTimeMillis() - inicio < minutos * 60_000) {
            if (runCatching(condicion).getOrDefault(false)) { println(">>> OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que   [t=${s()} s]"); return true }
            if (System.currentTimeMillis() - ultimoPaso > 10_000) { runCatching(paso); ultimoPaso = System.currentTimeMillis() }
            Thread.sleep(500)
        }
        println(">>> TIEMPO AGOTADO ($minutos min): $que   [t=${s()} s]")
        return false
    }

    private fun DesktopComposeUiTest.capturar(nombre: String) {
        waitForIdle()
        val raices = onAllNodes(isRoot())
        val n = raices.fetchSemanticsNodes().size
        ImageIO.write(raices[n - 1].captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))
        println(">>> captura ${File(salida, "$nombre.png").absolutePath}")
    }

    private fun DesktopComposeUiTest.cuantos(texto: String) = onAllNodesWithText(texto, substring = true).fetchSemanticsNodes().size

    /** Espera en tiempo real (la pantalla sigue pintándose) a que [condicion] se cumpla. */
    private fun DesktopComposeUiTest.hasta(que: String, minutos: Long, condicion: () -> Boolean) {
        val inicio = System.currentTimeMillis()
        try {
            waitUntil(timeoutMillis = minutos * 60_000) { condicion() }
        } catch (e: Throwable) {
            // Lo que había en pantalla cuando no llegó: sin esto, un tiempo agotado no dice nada.
            runCatching { capturar("fallo") }
            println(">>> NO LLEGÓ: $que   [t=${s()} s]")
            throw e
        }
        println(">>> OK en ${(System.currentTimeMillis() - inicio) / 100 / 10.0} s: $que   [t=${s()} s]")
    }

    @Test
    fun notasEnRusoTranscritasYTraducidasEnLaConversacionReal() = runDesktopComposeUiTest(width = 900, height = 1300, testTimeout = 90.minutes) {
        assumeTrue("solo con PRIVCHAT_VOZ_TOR=1", System.getenv("PRIVCHAT_VOZ_TOR") == "1")
        val notas = File(System.getenv("PRIVCHAT_VOZ_NOTAS") ?: "").listFiles { f -> f.name.endsWith(".ogg") }?.sortedBy { it.name }.orEmpty()
        assertEquals("hacen falta las cuatro notas en PRIVCHAT_VOZ_NOTAS", 4, notas.size)
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val transcribir = runBlocking { getString(Res.string.voz_transcribir) }
        val descargar = runBlocking { getString(Res.string.trad_descargar) }
        val sinVoz = runBlocking { getString(Res.string.voz_sin_voz) }
        val traducirDelRuso = runBlocking { getString(Res.string.trad_chip, getString(Res.string.trad_de_ru)) }
        val etiqueta = "Transcripción automática"
        val raiz = Files.createTempDirectory("privchat-voz-tor").toFile()
        val ana = servicios(raiz, "Ana")
        val boris = servicios(raiz, "Boris")
        try {
            ana.arrancar(); boris.arrancar()
            assertTrue(espera("Tor en los dos", 15) { ana.tor.status.value is TorStatus.Online && boris.tor.status.value is TorStatus.Online })
            assertTrue("sin motor de voz en esta plataforma", ana.traduccion.vozDisponible)

            // 1. Emparejados, y Boris manda las cuatro notas.
            boris.engine.addContactFromInvitation(ana.engine.createInvitation("Boris"), "Ana")
            val a = ana.engine.peerId; val b = boris.engine.peerId
            notas.forEachIndexed { n, f -> boris.engine.sendAttachment(a, "nota-voz-20261206-0000%02d.opus".format(n + 1), f.readBytes()) }
            fun deBoris() = ana.engine.state.value.messages(b).filter { !it.outgoing }
            assertTrue(espera("Ana recibe las cuatro notas por Tor", 15, paso = { boris.engine.retryNow(a) }) { deBoris().size >= 4 })
            assertTrue("nada se ha bajado solo", ana.indiceTraduccion.paquetes().isEmpty())
            val contacto = ana.engine.state.value.contacts.first { it.peerId == b }

            setContent {
                TemaPrivChat {
                    Surface {
                        Box(Modifier.fillMaxSize()) {
                            val estado by ana.engine.state.collectAsState()
                            Conversacion(ana, b, esGrupo = false, soloLectura = false, mensajes = estado.messages(b), contacto = contacto)
                        }
                    }
                }
            }
            hasta("las cuatro notas con su «Transcribir»", 1) { cuantos(transcribir) == 4 }
            capturar("1-notas")

            // 2. «Transcribir» → el diálogo del paquete de voz → descarga por Tor → transcripción.
            onAllNodesWithText(transcribir)[0].performClick()
            hasta("el diálogo de la descarga", 1) { cuantos(descargar) >= 1 }
            capturar("2-dialogo-paquete")
            val d0 = System.currentTimeMillis()
            onAllNodesWithText(descargar)[0].performClick()
            hasta("paquete de voz (64 MiB) por Tor", 25) { ana.traduccion.modelos.listo(ModelosConocidos.ID_VOZ) }
            println(">>> voz: 64 MiB en ${(System.currentTimeMillis() - d0) / 1000} s")
            hasta("primera nota transcrita (con la carga del modelo)", 5) { cuantos(etiqueta) == 1 }
            capturar("3-transcrita")

            // 3. Las otras tres, de una en una: la larga, la distorsionada y el silencio.
            for (n in 2..3) {
                onAllNodesWithText(transcribir)[0].performClick()
                hasta("nota $n transcrita", 5) { cuantos(etiqueta) == n }
            }
            onAllNodesWithText(transcribir)[0].performClick()
            hasta("el silencio no da texto", 5) { cuantos(sinVoz) == 1 }
            assertEquals("el silencio no se transcribe", 3, cuantos(etiqueta))
            capturar("4-las-cuatro")
            val hechas = ana.traduccion.transcritas(b)
            for ((m, t) in hechas) println(">>> ${m.take(8)} [${t.origen}] ${t.texto}")
            assertEquals(3, hechas.size)
            assertTrue("idioma oído", hechas.values.all { it.origen == "ru" })
            assertTrue("la primera, tal cual: ${hechas.values.map { it.texto }}", hechas.values.any { it.texto.contains("дверной звонок") })

            // 4. «Traducir del ruso»: baja el ruso y el español, y traduce la transcripción.
            assertEquals(3, cuantos(traducirDelRuso))
            onAllNodesWithText(traducirDelRuso)[0].performClick()
            hasta("el diálogo de los idiomas", 1) { cuantos(descargar) >= 1 }
            onAllNodesWithText(descargar)[0].performClick()
            hasta("ruso y español por Tor, y la primera traducida", 40) { cuantos("Traducción automática") >= 1 }
            // Bajo cada traducción aparece, un instante después, la fila de «Escuchar la traducción» (F3), que
            // empuja lo de abajo: se espera a que esté antes de pulsar el siguiente chip, o el clic cae donde
            // el chip ya no está.
            val escucharF3 = runBlocking { getString(Res.string.habla_escuchar) }
            hasta("la fila de escuchar de la primera", 1) { cuantos(escucharF3) == 1 }
            for (n in 2..3) {
                onAllNodesWithText(traducirDelRuso)[0].performClick()
                hasta("traducción $n", 3) { cuantos("Traducción automática") >= n && cuantos(escucharF3) == n }
            }
            capturar("5-traducidas")
            val traducidas = ana.indiceTraduccion.deConversacion(b, "es").filter { it.tipo == IndiceTraduccion.TIPO_VOZ }
            for (t in traducidas) println(">>> ${t.origen}→${t.idioma}: ${t.texto}")
            assertEquals(3, traducidas.size)

            // 5. F3, «Escuchar la traducción»: la traducción, dicha por una voz sintética del
            //    aparato. La etiqueta «Voz sintética» está siempre a la vista.
            val escuchar = runBlocking { getString(Res.string.habla_escuchar) }
            val parar = runBlocking { getString(Res.string.habla_parar) }
            val sintetica = runBlocking { getString(Res.string.habla_etiqueta) }
            assertTrue("sin motor de habla en esta plataforma", ana.traduccion.hablaDisponible)
            hasta("tres «Escuchar la traducción», cada uno con su «Voz sintética»", 1) { cuantos(escuchar) == 3 && cuantos(sintetica) == 3 }
            capturar("6-escuchar")
            val perfil = File(raiz, "Ana")
            fun ficheros() = perfil.walkTopDown().filter { it.isFile }.map { it.relativeTo(perfil).path }.toSortedSet()
            val antes = ficheros()
            onAllNodesWithText(escuchar)[0].performClick()
            if (ana.traduccion.hablaConPaquete && !ana.traduccion.modelos.listo(ModelosConocidos.ID_HABLA)) {
                hasta("el diálogo del paquete de voz sintética", 1) { cuantos(descargar) >= 1 }
                capturar("6b-dialogo-habla")
                onAllNodesWithText(descargar)[0].performClick()
                hasta("paquete de voz sintética por Tor", 40) { ana.traduccion.modelos.listo(ModelosConocidos.ID_HABLA) }
            }
            val s0 = System.currentTimeMillis()
            hasta("suena la traducción", 3) { Reproduccion.sonando && Reproduccion.actual?.startsWith("habla:") == true }
            assertEquals("mientras suena, el botón es «Parar»", 1, cuantos(parar))
            assertTrue("la etiqueta sigue a la vista mientras suena", cuantos(sintetica) == 3)
            capturar("7-sonando")
            hasta("acaba sola", 3) { !Reproduccion.sonando && cuantos(parar) == 0 }
            println(">>> habla: sonó ${(System.currentTimeMillis() - s0) / 100 / 10.0} s")
            assertTrue("sonó un rato de verdad", System.currentTimeMillis() - s0 > 1_500)
            // Otra, y se para a mitad.
            onAllNodesWithText(escuchar)[1].performClick()
            hasta("suena la segunda", 3) { Reproduccion.sonando && cuantos(parar) == 1 }
            onAllNodesWithText(parar)[0].performClick()
            hasta("se para al pulsar", 1) { !Reproduccion.sonando && cuantos(parar) == 0 && cuantos(escuchar) == 3 }
            assertEquals("escuchar no deja ficheros nuevos en el perfil", antes, ficheros())
            capturar("8-parada")
        } finally {
            runCatching { boris.close() }
            runCatching { ana.close() }
            raiz.deleteRecursively()
        }
    }
}
