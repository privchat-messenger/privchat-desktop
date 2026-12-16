package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.DisponibilidadLlamada
import es.secureaudit.privchat.llamada.EncuadreVideo
import es.secureaudit.privchat.llamada.EstadoLlamada
import es.secureaudit.privchat.llamada.MediosLlamada
import es.secureaudit.privchat.llamada.MediosVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * **Una VIDEOLLAMADA 1:1 por Tor de verdad entre este árbol y los binarios
 * publicados de la 2.31.0**, en los dos sentidos, mirando la voz y el vídeo:
 * lo que había que cuidar al hacer la fase 4 de las llamadas en grupo (el
 * vídeo de una sala usa el camino de vídeo de las 1:1, y `llamada.rs` ganó una
 * rama). Si el cable o el comportamiento de una videollamada 1:1 hubiera
 * cambiado, aquí no se verían.
 *
 * Este lado es un [ServiciosEscritorio] entero del árbol (su `GestorLlamadas`,
 * su `EncuadreVideo`, su `CifradoLlamada`, su `llamada.rs` recompilada). El
 * otro es `pruebas/interop-231/VideoLlamada231.kt`, en su proceso, con el
 * `nucleo-jvm.jar` y la nativa de arti del zip publicado del bot 2.31.0 —el
 * mismo módulo que llevan Android 2.31.0 y el escritorio 1.22.0—.
 *
 * La voz son tramas de 30 bytes con una marca; el vídeo, fotogramas de tamaño
 * realista (15 por segundo, uno clave de 6 000 bytes cada dos segundos y el
 * resto de 1 000) con la misma marca. No hay códec en ese zip, y al gestor le
 * da igual: lo que se mira es el encuadre, el cifrado, el transporte y el
 * reparto de la voz y el vídeo por las colas de cada camino.
 *
 * ```
 * pruebas/interop-231/compilar.sh <trabajo> VideoLlamada231.kt
 * pruebas/interop-231/correr.sh   <trabajo> <buzón> VideoLlamada231Kt        # en otra consola
 * PRIVCHAT_VIDEOLLAMADA_231_BUZON=<buzón> gradlew :escritorio-app:jvmTest --tests "*VideoLlamadaInterop231TorRealTest*"
 * ```
 */
class VideoLlamadaInterop231TorRealTest {

    private companion object {
        const val MARCA_VIEJO: Byte = 0x31
        const val MARCA_NUEVO: Byte = 0x4E
    }

    /** Micro: tramas con mi marca. Altavoz: cuenta las que llegan con la del otro. */
    private class MediosMarca : MediosLlamada {
        @Volatile private var vivo = false
        val buenas = AtomicInteger()
        val raras = AtomicInteger()
        override fun empezar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarTrama: () -> ByteArray?) {
            vivo = true
            thread(isDaemon = true) {
                var n = 0
                val inicio = System.nanoTime()
                var vueltas = 0L
                while (vivo) {
                    alTrama(ByteArray(30) { i -> if (i == 0) MARCA_NUEVO else (n + i).toByte() })
                    n++
                    val t = sacarTrama()
                    if (t != null) {
                        if (t.size == 30 && t[0] == MARCA_VIEJO) buenas.incrementAndGet() else raras.incrementAndGet()
                    }
                    vueltas++
                    val espera = (inicio + vueltas * 20_000_000L - System.nanoTime()) / 1_000_000L
                    if (espera > 0) Thread.sleep(espera)
                }
            }
        }

        override fun silenciar(si: Boolean) {}
        override fun distorsion(si: Boolean) {}
        override fun parar() { vivo = false }
    }

    /** Cámara: fotogramas con mi marca. Pantalla: cuenta los que llegan con la del otro. */
    private class VideoMarca : MediosVideo {
        @Volatile private var camaraViva = false
        @Volatile private var forzarClave = false
        private val vuelta = AtomicInteger()
        val emitidos = AtomicLong()
        val buenos = AtomicLong()
        val raros = AtomicLong()
        val clavesPedidas = AtomicInteger()
        override fun empezarCamara(alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
            camaraViva = true
            val mia = vuelta.incrementAndGet()
            thread(isDaemon = true) {
                val inicio = System.nanoTime()
                var n = 0L
                while (camaraViva && vuelta.get() == mia) {
                    val clave = n % 30 == 0L || forzarClave
                    forzarClave = false
                    val datos = ByteArray(if (clave) 6_000 else 1_000)
                    datos[0] = MARCA_NUEVO
                    alFotograma(datos, clave, 0)
                    emitidos.incrementAndGet()
                    n++
                    val espera = (inicio + n * 66_666_667L - System.nanoTime()) / 1_000_000L
                    if (espera > 0) Thread.sleep(espera)
                }
            }
        }

        override fun pedirClave() {
            clavesPedidas.incrementAndGet()
            forzarClave = true
        }

        override fun pararCamara() {
            camaraViva = false
            vuelta.incrementAndGet()
        }

        override fun pintar(f: EncuadreVideo.Fotograma) {
            if (f.datos.isNotEmpty() && f.datos[0] == MARCA_VIEJO && (f.datos.size == 6_000 || f.datos.size == 1_000)) buenos.incrementAndGet() else raros.incrementAndGet()
        }

        override fun parar() { pararCamara() }
    }

    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private val metricas = StringBuilder()
    private fun metrica(clave: String, valor: Any) {
        val linea = "$clave = $valor   [t=${s()} s]"
        println(">>> METRICA $linea")
        metricas.appendLine(linea)
    }

    private fun espera(que: String, minutos: Long, cada: Long = 10_000, paso: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimoPaso = 0L
        while (System.currentTimeMillis() - inicio < minutos * 60_000) {
            if (runCatching(condicion).getOrDefault(false)) {
                println(">>> OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que   [t=${s()} s]")
                return true
            }
            if (System.currentTimeMillis() - ultimoPaso > cada) {
                runCatching(paso)
                ultimoPaso = System.currentTimeMillis()
            }
            Thread.sleep(500)
        }
        println(">>> TIEMPO AGOTADO ($minutos min): $que   [t=${s()} s]")
        return runCatching(condicion).getOrDefault(false)
    }

    @Test
    fun unaVideollamadaConLa231PublicadaEnLosDosSentidos() {
        val buzon = System.getenv("PRIVCHAT_VIDEOLLAMADA_231_BUZON")?.takeIf { it.isNotBlank() }?.let { File(it) }
        assumeTrue("solo con PRIVCHAT_VIDEOLLAMADA_231_BUZON=<buzón>", buzon != null)
        buzon!!
        val segundos = System.getenv("PRIVCHAT_VIDEOLLAMADA_231_SEGUNDOS")?.toLongOrNull() ?: 60L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-videollamada-231").toFile()
        val informe = File("build/videollamada-231").apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(raiz, "una frase larga de prueba para la videollamada con la 2.31".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = "nuevo")
        servicios.preferencias.condicionesAceptadas = true
        val medios = MediosMarca()
        servicios.mediosLlamada = { medios }
        // Un VideoMarca por llamada (el gestor lo pide al empezar el vídeo); los contadores, del último.
        val videos = CopyOnWriteArrayList<VideoMarca>()
        servicios.mediosVideo = { VideoMarca().also { videos.add(it) } }
        servicios.recibirLlamadas(true)
        val estados = CopyOnWriteArrayList<EstadoLlamada>()
        servicios.llamadas.alCambiar = { estados.add(it) }
        val engine = servicios.engine
        val eventosViejo = File(buzon, "viejo-eventos.txt")
        fun lineasViejo() = if (eventosViejo.isFile) eventosViejo.readLines() else emptyList()
        fun resumenEstados() = estados.map {
            it::class.simpleName + ((it as? EstadoLlamada.Terminada)?.resultado?.let { r -> ":$r" } ?: "")
        }.distinct()
        try {
            servicios.arrancar()
            assertTrue("Tor en este lado", espera("Tor", 15) { servicios.tor.status.value is TorStatus.Online })
            val f = File(buzon, "invitacion-viejo.txt")
            assertTrue("la 2.31.0 deja su invitación en el buzón", espera("invitación de la 2.31.0", 15) { f.isFile && f.length() > 0 })
            // Un onion recién nacido tarda en ser alcanzable, y un ACK que falla a la primera no se repite solo
            // (O190): se le dan dos minutos y se insiste con el sobre entero.
            while (s() < 150) Thread.sleep(1000)
            val viejo = engine.addContactFromInvitation(f.readText().trim(), "Viejo 2.31.0")
            engine.sendText(viejo, "hola, soy el árbol nuevo")
            assertTrue(
                "la 2.31.0 confirma el saludo",
                espera("ACK de la 2.31.0", 15, cada = 30_000, paso = { engine.retryNow(viejo, todo = true) }) {
                    engine.state.value.messages(viejo).any { it.outgoing && it.state == MessageState.ACKED }
                },
            )
            metrica("emparejado.segundos", s())

            engine.activarLlamadas(viejo, true)
            assertTrue(
                "las llamadas quedan listas en los dos lados",
                espera("llamadas listas", 10, paso = { engine.retryNow(viejo) }) { engine.disponibilidadLlamada(viejo) == DisponibilidadLlamada.LISTA },
            )
            metrica("llamadas_listas.segundos", s())
            val esperados = segundos * 15

            // ---- 1. Este árbol hace la videollamada a la 2.31.0, que contesta con vídeo ----
            estados.clear()
            val tLlama = System.currentTimeMillis()
            assertTrue("marca", servicios.llamadas.llamar(viejo, conVideo = true))
            assertTrue("la 2.31.0 contesta y se oye", espera("en curso (yo llamo)", 4) { servicios.llamadas.estado is EstadoLlamada.EnCurso })
            metrica("llamo.segundos_hasta_en_curso", (System.currentTimeMillis() - tLlama) / 1000.0)
            assertTrue("mi cámara arranca", espera("cámara en marcha", 1) { videos.isNotEmpty() && videos.last().emitidos.get() > 0 })
            val v1 = videos.last()
            medios.buenas.set(0)
            medios.raras.set(0)
            v1.buenos.set(0)
            v1.emitidos.set(0)
            Thread.sleep(segundos * 1000)
            val e1 = servicios.llamadas.estado
            assertTrue("la videollamada sigue en curso a los $segundos s: $e1", e1 is EstadoLlamada.EnCurso)
            e1 as EstadoLlamada.EnCurso
            metrica("llamo.estado", "vídeo=${e1.conVideo} mi cámara=${e1.camara} la suya=${e1.camaraRemota}")
            metrica("llamo.oigo", "${medios.buenas.get()} tramas buenas, ${medios.raras.get()} raras, de unas ${segundos * 50}")
            metrica("llamo.veo", "${v1.buenos.get()} fotogramas buenos, ${v1.raros.get()} raros, de unos $esperados (emití ${v1.emitidos.get()}; claves que me pidió: ${v1.clavesPedidas.get()})")
            metrica("llamo.enlace", "búfer ${e1.bufferMs} ms · voz tardía ${e1.ocultadasPorMil / 10.0} % · ${e1.caminos} caminos")
            val oidas1 = medios.buenas.get()
            val vistos1 = v1.buenos.get()
            val raros1 = v1.raros.get()
            assertTrue("es una videollamada con las dos cámaras: $e1", e1.conVideo && e1.camara && e1.camaraRemota)
            servicios.llamadas.colgar()
            assertTrue("cuelgo y quedo libre", espera("libre tras colgar", 2) { servicios.llamadas.estado == EstadoLlamada.Libre })
            assertTrue("la 2.31.0 se entera de que he colgado", espera("fin en la 2.31.0", 3) { lineasViejo().count { it.contains("fin de la llamada") } == 1 })
            metrica("llamo.estados", resumenEstados())
            metrica("llamo.la_231", lineasViejo().last { it.contains("fin de la llamada") }.substringAfter("fin de la llamada: "))

            // ---- 2. La 2.31.0 hace la videollamada a este árbol, que contesta con vídeo ----
            estados.clear()
            Thread.sleep(5_000)
            File(buzon, "orden-llamar").writeText("ya")
            val tSuena = System.currentTimeMillis()
            assertTrue("me suena la videollamada de la 2.31.0", espera("entrante", 4) { servicios.llamadas.estado is EstadoLlamada.Entrante })
            metrica("me_llaman.segundos_hasta_sonar", (System.currentTimeMillis() - tSuena) / 1000.0)
            assertTrue("suena como videollamada", (servicios.llamadas.estado as? EstadoLlamada.Entrante)?.conVideo == true)
            val antes = videos.size
            servicios.llamadas.contestar(conVideo = true)
            assertTrue("contesto y se oye", espera("en curso (me llaman)", 4) { servicios.llamadas.estado is EstadoLlamada.EnCurso })
            assertTrue("mi cámara arranca", espera("cámara en marcha", 1) { videos.size > antes && videos.last().emitidos.get() > 0 })
            val v2 = videos.last()
            medios.buenas.set(0)
            medios.raras.set(0)
            v2.buenos.set(0)
            v2.emitidos.set(0)
            Thread.sleep(segundos * 1000)
            val e2 = servicios.llamadas.estado
            assertTrue("la videollamada sigue en curso a los $segundos s: $e2", e2 is EstadoLlamada.EnCurso)
            e2 as EstadoLlamada.EnCurso
            metrica("me_llaman.estado", "vídeo=${e2.conVideo} mi cámara=${e2.camara} la suya=${e2.camaraRemota}")
            metrica("me_llaman.oigo", "${medios.buenas.get()} tramas buenas, ${medios.raras.get()} raras, de unas ${segundos * 50}")
            metrica("me_llaman.veo", "${v2.buenos.get()} fotogramas buenos, ${v2.raros.get()} raros, de unos $esperados (emití ${v2.emitidos.get()}; claves que me pidió: ${v2.clavesPedidas.get()})")
            metrica("me_llaman.enlace", "búfer ${e2.bufferMs} ms · voz tardía ${e2.ocultadasPorMil / 10.0} % · ${e2.caminos} caminos")
            val oidas2 = medios.buenas.get()
            val vistos2 = v2.buenos.get()
            val raros2 = v2.raros.get()
            assertTrue("es una videollamada con las dos cámaras: $e2", e2.conVideo && e2.camara && e2.camaraRemota)
            // Esta vez cuelga la 2.31.0.
            File(buzon, "orden-colgar").writeText("ya")
            assertTrue("la 2.31.0 cuelga y quedo libre", espera("libre tras colgar la 2.31.0", 3) { servicios.llamadas.estado == EstadoLlamada.Libre })
            metrica("me_llaman.estados", resumenEstados())
            espera("fin en la 2.31.0", 2) { lineasViejo().count { it.contains("fin de la llamada") } == 2 }
            metrica("me_llaman.la_231", lineasViejo().last { it.contains("fin de la llamada") }.substringAfter("fin de la llamada: "))

            // ---- Lo que se exige ----
            // La calidad se apunta; lo que se exige es que la voz y el vídeo pasen en los dos sentidos de las dos
            // llamadas (más de la mitad de lo emitido), que no llegue nada que no sea del otro y que nadie dé un error.
            val minimoVoz = (segundos * 50 / 2).toInt()
            val minimoVideo = esperados / 2
            assertTrue("oí a la 2.31.0 en la llamada que hice yo: $oidas1 tramas", oidas1 >= minimoVoz)
            assertTrue("oí a la 2.31.0 en la llamada que hizo ella: $oidas2 tramas", oidas2 >= minimoVoz)
            assertTrue("vi a la 2.31.0 en la llamada que hice yo: $vistos1 fotogramas", vistos1 >= minimoVideo)
            assertTrue("vi a la 2.31.0 en la llamada que hizo ella: $vistos2 fotogramas", vistos2 >= minimoVideo)
            assertEquals("tramas que no son de la 2.31.0", 0, medios.raras.get())
            assertEquals("fotogramas que no son de la 2.31.0", 0L, raros1 + raros2)
            val finales = lineasViejo().filter { it.contains("fin de la llamada") }
            assertEquals(2, finales.size)
            for (l in finales) {
                fun n(clave: String) = Regex("$clave=(\\d+)").find(l)!!.groupValues[1].toLong()
                assertTrue("la 2.31.0 me oyó: $l", n("tramas_buenas") >= minimoVoz)
                assertEquals("la 2.31.0 recibió voz que no era mía: $l", 0L, n(" raras"))
                assertTrue("la 2.31.0 me vio: $l", n("fotogramas_buenos") >= minimoVideo)
                assertEquals("la 2.31.0 recibió vídeo que no era mío: $l", 0L, n("fotogramas_raros"))
            }
            assertTrue("la 2.31.0 no ha dado ningún error", lineasViejo().none { it.contains("ERROR") })
            val historial = engine.state.value.messages(viejo).mapNotNull { it.llamada }
            metrica("historial", historial.map { (if (it.saliente) "saliente" else "entrante") + ":" + it.resultado + ":" + it.segundos + "s" + if (it.conVideo) ":vídeo" else "" })
            assertEquals(listOf(true, false), historial.map { it.saliente })
            assertTrue(historial.all { it.resultado == "hecha" })
            metrica("resultado", "OK")
        } finally {
            File(informe, "metricas.txt").writeText(metricas.toString())
            runCatching { eventosViejo.copyTo(File(informe, "extremo-2.31.0-eventos.txt"), overwrite = true) }
            runCatching { File(buzon, "fin").writeText("fin") }
            runCatching { servicios.llamadas.colgar() }
            runCatching { servicios.close() }
            raiz.deleteRecursively()
        }
    }
}
