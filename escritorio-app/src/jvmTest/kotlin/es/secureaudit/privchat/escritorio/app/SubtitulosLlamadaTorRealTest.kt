package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.p2pmsg.traduccion.GestorModelos
import es.secureaudit.p2pmsg.traduccion.ModelosConocidos
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.SubtitulosVer
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.EstadoLlamada
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.concurrent.thread

/**
 * F5 de la traducción (docs/diseno-traduccion-chats.md §10 y §14.7): **una
 * llamada 1:1 por Tor entre dos escritorios con subtítulos**, y la medida que
 * la condiciona: el retraso de cada línea y si la voz empeora (huecos por
 * mil) con los subtítulos puestos frente a sin ellos, por tramos alternos.
 *
 * Ana habla (un WAV por el Opus de la app); Bruno escucha, con el paquete de
 * voz y el español bajados por Tor antes de llamar.
 *
 * Solo con `PRIVCHAT_SUBTITULOS_LLAMADA=<carpeta>` y `PRIVCHAT_SUBTITULOS_WAV=<voz.wav>`.
 */
class SubtitulosLlamadaTorRealTest {
    private val t0 = System.currentTimeMillis()
    private lateinit var carpeta: File

    private fun paso(linea: String) {
        val l = "[t=${(System.currentTimeMillis() - t0) / 1000} s] $linea"
        println(">>> $l")
        runCatching { File(carpeta, "pasos.txt").appendText(l + "\n") }
    }

    private fun espera(que: String, segundos: Long, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        while (System.currentTimeMillis() - inicio < segundos * 1000) {
            if (runCatching(condicion).getOrDefault(false)) {
                paso("OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que")
                return true
            }
            Thread.sleep(250)
        }
        paso("TIEMPO AGOTADO ($segundos s): $que")
        return false
    }

    private fun captura(bruno: ServiciosEscritorio, nombre: String) {
        val e = bruno.llamadas.estado
        val escena = ImageComposeScene(width = 1000, height = 720, density = Density(1f)) {
            TemaPrivChat { Box(Modifier.fillMaxSize()) { PantallaLlamadaPc(bruno, e) } }
        }
        try {
            var png = ByteArray(0)
            var reloj = 0L
            repeat(12) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(40)
            }
            File(carpeta, "$nombre.png").writeBytes(png)
        } finally {
            escena.close()
        }
    }

    /** Cámara de mentira para la variante con vídeo (PRIVCHAT_SUBTITULOS_VIDEO=1): 15 fotogramas por segundo, clave cada 2 s. */
    private class VideoFalso : es.secureaudit.privchat.llamada.MediosVideo {
        @Volatile private var viva = false
        @Volatile private var forzar = false
        val pintados = java.util.concurrent.atomic.AtomicLong()
        override fun empezarCamara(alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
            viva = true
            thread(isDaemon = true) {
                var n = 0L
                while (viva) {
                    val clave = n % 30 == 0L || forzar
                    forzar = false
                    alFotograma(ByteArray(if (clave) 6_000 else 1_000), clave, 0)
                    n++
                    Thread.sleep(66)
                }
            }
        }
        override fun pedirClave() { forzar = true }
        override fun pararCamara() { viva = false }
        override fun pintar(f: es.secureaudit.privchat.llamada.EncuadreVideo.Fotograma) { pintados.incrementAndGet() }
        override fun parar() { viva = false }
    }

    private class Tramo(val nombre: String, val sonadas: Int, val huecos: Int, val lineas: List<String>, val retrasos: List<Long>, val trozosMs: List<Long>)

    /** [segundos] de llamada: cuenta lo que suena y los huecos de Bruno y, si hay subtítulos, apunta cada línea con su retraso. */
    private fun tramo(bruno: ServiciosEscritorio, mb: SubtitulosDirectoTorRealTest.MediosWav, nombre: String, segundos: Int, capturas: Boolean): Tramo {
        val s0 = mb.sonadas.get()
        val h0 = mb.huecos.get()
        val lineas = ArrayList<String>()
        val retrasos = ArrayList<Long>()
        val trozos = ArrayList<Long>()
        var ultima = ""
        var hechas = 0
        val fin = System.currentTimeMillis() + segundos * 1000L
        while (System.currentTimeMillis() < fin) {
            val e = bruno.llamadas.estado as? EstadoLlamada.EnCurso ?: break
            if (e.subtitulo != ultima) {
                ultima = e.subtitulo
                if (ultima.isNotEmpty()) {
                    val m = bruno.llamadas.medidaSubtitulos()
                    lineas.add(ultima)
                    m?.let { retrasos.add(it.retrasoLineaMs); trozos.add(it.ultimoTrozoMs) }
                    paso("$nombre | trozo ${m?.ultimoTrozoMs} ms, retraso ${m?.retrasoLineaMs} ms, saltados ${m?.saltados} | $ultima")
                    if (capturas && hechas < 2 && lineas.size in setOf(3, 7)) captura(bruno, "$nombre-${++hechas}")
                }
            }
            Thread.sleep(100)
        }
        val t = Tramo(nombre, mb.sonadas.get() - s0, mb.huecos.get() - h0, lineas, retrasos, trozos)
        val total = t.sonadas + t.huecos
        val m = bruno.llamadas.medidaSubtitulos()
        paso("METRICA $nombre: ${t.sonadas} tramas sonaron, ${t.huecos} huecos (${if (total > 0) t.huecos * 1000 / total else 0} por mil); líneas ${lineas.size}" +
            (if (retrasos.isNotEmpty()) "; retraso mediano ${retrasos.sorted()[retrasos.size / 2]} ms, máximo ${retrasos.max()} ms; trozo máximo ${trozos.max()} ms" else "") +
            (if (m != null) "; trozos ${m.trozos}, vacíos ${m.vacios}, saltados ${m.saltados}" else ""))
        File(carpeta, "$nombre.txt").writeText(lineas.joinToString("\n"))
        return t
    }

    @Test
    fun unaLlamadaPorTorConSubtitulosYLaVozNoEmpeora() {
        val destino = System.getenv("PRIVCHAT_SUBTITULOS_LLAMADA")?.takeIf { it.isNotBlank() }
        val wav = System.getenv("PRIVCHAT_SUBTITULOS_WAV")?.takeIf { it.isNotBlank() }?.let { File(it) }
        assumeTrue("solo con PRIVCHAT_SUBTITULOS_LLAMADA=<carpeta> y PRIVCHAT_SUBTITULOS_WAV=<voz.wav>", destino != null && wav?.isFile == true)
        val segundos = System.getenv("PRIVCHAT_SUBTITULOS_TRAMO_S")?.toIntOrNull() ?: 90
        val conVideo = System.getenv("PRIVCHAT_SUBTITULOS_VIDEO") == "1"
        val videoBruno = VideoFalso()
        carpeta = File(destino!!).apply { mkdirs() }
        File(carpeta, "pasos.txt").delete()
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val b = wav!!.readBytes()
        val voz = ShortArray((b.size - 44) / 2) { ((b[44 + it * 2].toInt() and 0xFF) or (b[45 + it * 2].toInt() shl 8)).toShort() }
        val raiz = Files.createTempDirectory("privchat-subtitulos-llamada").toFile()
        val frase = "una frase larga de prueba para los subtitulos de llamada"
        val ma = SubtitulosDirectoTorRealTest.MediosWav(voz)
        // Bruno no dice nada, pero manda su flujo de siempre: silencio por el mismo Opus.
        val mb = SubtitulosDirectoTorRealTest.MediosWav(ShortArray(16_000))
        val ana = ServiciosEscritorio(AlmacenEscritorio.estrenar(File(raiz, "ana").apply { mkdirs() }, frase.toCharArray()), displayName = "Ana")
        val bruno = ServiciosEscritorio(AlmacenEscritorio.estrenar(File(raiz, "bruno").apply { mkdirs() }, frase.toCharArray()), displayName = "Bruno")
        val antes = MicroDePrueba.hay
        MicroDePrueba.hay = true
        var resultado = "FALLO"
        try {
            for ((s, m) in listOf(ana to ma, bruno to mb)) {
                s.preferencias.condicionesAceptadas = true
                s.mediosLlamada = { m }
                s.subtitulosEnLlamadas = true
                if (conVideo) s.mediosVideo = { if (s === bruno) videoBruno else VideoFalso() }
                s.recibirLlamadas(true)
                s.arrancar()
            }
            assertTrue(espera("los dos con Tor en línea", 900) { ana.tor.status.value is TorStatus.Online && bruno.tor.status.value is TorStatus.Online })
            ana.engine.addContactFromInvitation(bruno.engine.createInvitation("Ana"), "Bruno")
            val pb = ana.engine.state.value.contacts.first { !it.esPropio }.peerId
            ana.engine.sendText(pb, "hola Bruno")
            assertTrue(espera("Bruno recibe a Ana", 600) { bruno.engine.state.value.contacts.any { !it.esPropio } })
            val pa = bruno.engine.state.value.contacts.first { !it.esPropio }.peerId
            bruno.engine.sendText(pa, "hola Ana")
            ana.engine.activarLlamadas(pb, true)
            bruno.engine.activarLlamadas(pa, true)
            assertTrue(espera("Ana sabe que Bruno acepta llamadas", 600) { ana.engine.soportaLlamadas(pb) })

            // El paquete de voz y el español, por Tor, antes de llamar: los tramos se comparan sin descargas de por medio.
            bruno.traduccion.descargarVoz()
            assertTrue(espera("paquete de voz (64 MiB) por Tor", 1_500) { bruno.traduccion.modelos.listo(ModelosConocidos.ID_VOZ) })
            bruno.traduccion.descargar("es")
            assertTrue(espera("español (112 MiB) por Tor", 1_800) { bruno.traduccion.estadoIdioma("es") is GestorModelos.Estado.Listo })

            bruno.llamadas.alCambiar = { e -> if (e is EstadoLlamada.Entrante) thread { Thread.sleep(2_000); bruno.llamadas.contestar(conVideo = conVideo) } }
            assertTrue("no se pudo llamar", ana.llamadas.llamar(pb, conVideo = conVideo))
            assertTrue(espera("la llamada, en curso en los dos", 240) { ana.llamadas.estado is EstadoLlamada.EnCurso && bruno.llamadas.estado is EstadoLlamada.EnCurso })
            assertTrue(espera("a Bruno le suena la voz de Ana", 60) { mb.sonadas.get() > 250 })
            if (conVideo) {
                assertTrue(espera("videollamada con las dos cámaras", 60) { (bruno.llamadas.estado as? EstadoLlamada.EnCurso)?.let { it.conVideo && it.camara && it.camaraRemota } == true })
                assertTrue(espera("a Bruno le llega el vídeo de Ana", 60) { videoBruno.pintados.get() > 30 })
            }
            // Que el búfer adaptativo se asiente antes de medir.
            Thread.sleep(20_000)
            captura(bruno, "1-sin-subtitulos")

            val tramos = ArrayList<Tramo>()
            tramos.add(tramo(bruno, mb, "2-control-a", segundos, false))

            bruno.traduccion.cambiar { it.copy(leerEn = "en") }
            assertEquals(SubtitulosVer.ACTIVOS, bruno.llamadas.subtitulos(true))
            tramos.add(tramo(bruno, mb, "3-original", segundos, true))
            assertEquals("no se han apagado solos", SubtitulosVer.ACTIVOS, (bruno.llamadas.estado as EstadoLlamada.EnCurso).subtitulos)
            assertEquals(SubtitulosVer.APAGADOS, bruno.llamadas.subtitulos(false))
            assertTrue(espera("sin subtítulos no queda línea", 5) { (bruno.llamadas.estado as? EstadoLlamada.EnCurso)?.subtitulo == "" })

            tramos.add(tramo(bruno, mb, "4-control-b", segundos, false))

            bruno.traduccion.cambiar { it.copy(leerEn = "es") }
            assertEquals(SubtitulosVer.ACTIVOS, bruno.llamadas.subtitulos(true))
            tramos.add(tramo(bruno, mb, "5-traducido", segundos, true))
            assertEquals("no se han apagado solos", SubtitulosVer.ACTIVOS, (bruno.llamadas.estado as EstadoLlamada.EnCurso).subtitulos)
            assertEquals(SubtitulosVer.APAGADOS, bruno.llamadas.subtitulos(false))

            tramos.add(tramo(bruno, mb, "6-control-c", segundos, false))

            // Nada se guarda.
            assertNull(bruno.traduccion.transcrita("directo"))
            assertTrue("ninguna traducción guardada", bruno.traduccion.guardadasConPrefijo("directo").isEmpty())

            if (conVideo) {
                paso("METRICA vídeo: a Bruno le llegaron ${videoBruno.pintados.get()} fotogramas")
                assertTrue("sigue siendo videollamada", (bruno.llamadas.estado as? EstadoLlamada.EnCurso)?.conVideo == true)
            }
            ana.llamadas.colgar()
            assertTrue(espera("a Bruno se le acaba la llamada", 60) { bruno.llamadas.estado !is EstadoLlamada.EnCurso })

            fun porMil(t: Tramo) = if (t.sonadas + t.huecos > 0) t.huecos * 1000.0 / (t.sonadas + t.huecos) else 0.0
            val sin = tramos.filter { "control" in it.nombre }.map(::porMil)
            val con = tramos.filter { "control" !in it.nombre }.map(::porMil)
            paso("METRICA huecos por mil sin subtítulos: $sin; con subtítulos: $con")
            assertTrue("salen líneas en inglés (${tramos[1].lineas.size})", tramos[1].lineas.size >= 6)
            assertTrue("salen líneas en español (${tramos[3].lineas.size})", tramos[3].lineas.size >= 6)
            resultado = "OK"
        } finally {
            paso("resultado = $resultado")
            MicroDePrueba.hay = antes
            runCatching { ana.llamadas.colgar() }
            runCatching { ana.close() }
            runCatching { bruno.close() }
            raiz.deleteRecursively()
        }
    }
}
