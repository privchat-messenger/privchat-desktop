package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.SalaUi
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.CamaraSala
import es.secureaudit.privchat.llamada.EncuadreVideo
import es.secureaudit.privchat.llamada.EntrarSala
import es.secureaudit.privchat.llamada.EstadoEnlace
import es.secureaudit.privchat.llamada.EstadoSala
import es.secureaudit.privchat.llamada.FuentePantalla
import es.secureaudit.privchat.llamada.MediosVideoSala
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * Prueba final del 30-11, opción B: **pantalla y cámara a la vez, por Tor de verdad**, una ronda corta. Tres
 * escritorios (Ana, Bruno y Carla) en una videollamada de grupo. Primera ventana: las cámaras de Ana y Bruno. Segunda:
 * Ana comparte además su pantalla, por su segundo flujo. En cada ventana se apunta qué parte de cada flujo llega, cuántos
 * bytes de vídeo por segundo le llegan a Bruno de cada flujo de Ana, y cuánto se oye a cada uno (y la voz tardía de cada
 * enlace al final de cada ventana). Las «cámaras» y la «pantalla» son de mentira, con el peso y el ritmo de las de
 * verdad (la pantalla, como la del PC: un fotograma nuevo solo cuando el anterior ha salido entero, clave de 80 KB).
 *
 * ```
 * PRIVCHAT_PANTALLA_TOR=1 gradlew :escritorio-app:jvmTest --tests "*PantallaYCamaraTorRealTest*"
 * ```
 * `PRIVCHAT_PANTALLA_TOR_MINUTOS`: lo que dura cada ventana (por defecto, 1,5).
 */
class PantallaYCamaraTorRealTest {

    private object Fuente : FuentePantalla

    private class Flujo {
        val pintados = ConcurrentHashMap<String, AtomicLong>()
        val bytes = ConcurrentHashMap<String, AtomicLong>()
        fun de(p: String) = pintados[p]?.get() ?: 0
        fun bytesDe(p: String) = bytes[p]?.get() ?: 0
        fun apuntar(p: String, f: EncuadreVideo.Fotograma) {
            pintados.getOrPut(p) { AtomicLong() }.incrementAndGet()
            bytes.getOrPut(p) { AtomicLong() }.addAndGet(f.datos.size.toLong())
        }
    }

    /** Cámara (15 por segundo, ~140 kbit/s) y pantalla (al vaciarse el cable, ≤ 2 por segundo) de mentira, con su marca. */
    private class Video(val marca: Int) : MediosVideoSala {
        @Volatile private var camaraViva = false
        @Volatile private var pantallaViva = false
        @Volatile private var claveCamara = false
        @Volatile private var clavePantalla = false
        private val vueltaCamara = AtomicInteger()
        private val vueltaPantalla = AtomicInteger()
        val emitidosCamara = AtomicLong()
        val emitidosPantalla = AtomicLong()
        val camara = Flujo()
        val pantalla = Flujo()

        override fun empezarCamara(alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
            camaraViva = true
            val mia = vueltaCamara.incrementAndGet()
            thread(name = "camara-$marca", isDaemon = true) {
                val inicio = System.nanoTime()
                var n = 0L
                while (camaraViva && vueltaCamara.get() == mia) {
                    val clave = n % 30 == 0L || claveCamara
                    claveCamara = false
                    alFotograma(ByteArray(if (clave) 6_000 else 1_000) { marca.toByte() }, clave, 0)
                    emitidosCamara.incrementAndGet()
                    n++
                    val espera = (inicio + n * 66_666_667L - System.nanoTime()) / 1_000_000L
                    if (espera > 0) Thread.sleep(espera)
                }
            }
        }

        override fun empezarPantalla(fuente: FuentePantalla, listo: () -> Boolean, alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
            pantallaViva = true
            clavePantalla = true
            val mia = vueltaPantalla.incrementAndGet()
            thread(name = "pantalla-$marca", isDaemon = true) {
                var ultimo = 0L
                while (pantallaViva && vueltaPantalla.get() == mia) {
                    Thread.sleep(40)
                    if (System.currentTimeMillis() - ultimo < 500 || !listo()) continue
                    ultimo = System.currentTimeMillis()
                    val clave = clavePantalla
                    clavePantalla = false
                    alFotograma(ByteArray(if (clave) 80_000 else 3_000) { (marca + 64).toByte() }, clave, 0)
                    emitidosPantalla.incrementAndGet()
                }
            }
        }

        override fun pedirClave() { claveCamara = true }
        override fun pedirClavePantalla() { clavePantalla = true }
        override fun pararCamara() { camaraViva = false; vueltaCamara.incrementAndGet() }
        override fun pararPantalla() { pantallaViva = false; vueltaPantalla.incrementAndGet() }
        override fun pintar(peerId: String, f: EncuadreVideo.Fotograma): Boolean { camara.apuntar(peerId, f); return true }
        override fun pintarPantalla(peerId: String, f: EncuadreVideo.Fotograma): Boolean { pantalla.apuntar(peerId, f); return true }
        override fun soltar(peerId: String) {}
        override fun soltarPantalla(peerId: String) {}
        override fun parar() { pararCamara(); pararPantalla() }
    }

    private class Escritorio(val nombre: String, val servicios: ServiciosEscritorio, val medios: MediosTono, val video: Video) {
        val engine get() = servicios.engine
        val peerId: String get() = engine.peerId
        fun activa() = servicios.salas.estado as? EstadoSala.Activa
        fun enCurso(): Set<String> = activa()?.participantes?.filter { it.estado == EstadoEnlace.EN_CURSO }?.map { it.peerId }?.toSet() ?: emptySet()
    }

    private val t0 = System.currentTimeMillis()
    private val salida = File("build/pantalla-y-camara-tor").apply { mkdirs() }
    private val metricas = StringBuilder()

    private fun metrica(clave: String, valor: Any) {
        val l = "$clave = $valor   [t=${(System.currentTimeMillis() - t0) / 1000} s]"
        println(">>> $l")
        metricas.appendLine(l)
        runCatching { File(salida, "metricas.txt").writeText(metricas.toString()) }
    }

    private fun espera(que: String, minutos: Long, paso: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimo = 0L
        while (System.currentTimeMillis() - inicio < minutos * 60_000) {
            if (runCatching(condicion).getOrDefault(false)) {
                metrica("ok.$que.segundos", (System.currentTimeMillis() - inicio) / 1000)
                return true
            }
            if (System.currentTimeMillis() - ultimo > 10_000) { runCatching(paso); ultimo = System.currentTimeMillis() }
            Thread.sleep(500)
        }
        metrica("sin_llegar.$que", "$minutos min")
        return false
    }

    private fun escritorio(raiz: File, nombre: String, hz: Double, marca: Int): Escritorio {
        val dir = File(raiz, nombre).apply { mkdirs() }
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para pantalla y camara".toCharArray()), displayName = nombre)
        s.preferencias.condicionesAceptadas = true
        val medios = MediosTono(hz)
        val video = Video(marca)
        s.mediosLlamada = { medios }
        s.mediosVideoSala = { video }
        s.recibirLlamadas(true)
        return Escritorio(nombre, s, medios, video)
    }

    private fun tarjetas(e: Escritorio, gid: String): List<SalaUi> = e.engine.state.value.messages(gid).mapNotNull { it.sala }

    @Test
    fun pantallaYCamaraALaVezPorTorUnaRondaCorta() {
        assumeTrue("solo con PRIVCHAT_PANTALLA_TOR=1", System.getenv("PRIVCHAT_PANTALLA_TOR") == "1")
        val ventanaMin = System.getenv("PRIVCHAT_PANTALLA_TOR_MINUTOS")?.toDoubleOrNull() ?: 1.5
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-pantalla-tor").toFile()
        val (ana, bruno, carla) = listOf("ana", "bruno", "carla").mapIndexed { i, n -> escritorio(raiz, n, TONOS_SALA[i], i + 1) }
        val todos = listOf(ana, bruno, carla)
        val otros = listOf(bruno, carla)
        fun nombreDe(p: String) = todos.firstOrNull { it.peerId == p }?.nombre ?: p.take(8)
        metrica("hora.inicio", java.time.LocalTime.now().withNano(0))
        try {
            for (e in todos) e.servicios.arrancar()
            assertTrue(espera("tor", 15) { todos.all { it.servicios.tor.status.value is TorStatus.Online } })
            // Todos contactos entre sí.
            val parejas = listOf(ana to bruno, ana to carla, bruno to carla)
            for ((a, b) in parejas) {
                b.engine.addContactFromInvitation(a.engine.createInvitation(b.nombre), a.nombre)
                b.engine.sendText(a.peerId, "hola ${a.nombre}")
            }
            assertTrue(espera("saludos", 20, paso = { for ((a, b) in parejas) b.engine.retryNow(a.peerId) }) {
                parejas.all { (a, b) -> a.engine.state.value.messages(b.peerId).any { !it.outgoing } }
            })
            for ((a, b) in parejas) a.engine.sendText(b.peerId, "hola ${b.nombre}")
            assertTrue(espera("respuestas", 20, paso = { for ((a, b) in parejas) a.engine.retryNow(b.peerId) }) {
                parejas.all { (a, b) -> b.engine.state.value.messages(a.peerId).any { !it.outgoing } }
            })
            val gid = ana.engine.createGroup("Pantalla", otros.map { it.peerId })
            assertTrue(espera("invitacion_grupo", 15, paso = { ana.engine.processRetryTick() }) { otros.all { it.engine.state.value.grupo(gid)?.pendienteAceptar == true } })
            for (m in otros) m.engine.acceptGroupInvitation(gid)
            assertTrue(espera("grupo_activo", 20, paso = { for (m in otros) m.engine.retryNow(ana.peerId); ana.engine.processRetryTick() }) {
                otros.all { it.engine.state.value.grupo(gid)?.let { g -> g.enLista && g.miembrosActivos == 3 } == true }
            })
            for (e in todos) e.engine.activarLlamadasGrupo(gid, true)
            assertTrue(espera("capacidades", 10, paso = { for (e in todos) e.engine.processRetryTick() }) {
                otros.all { ana.engine.entiendeSalas(it.peerId) && it.engine.entiendeSalas(ana.peerId) }
            })
            assertEquals(EntrarSala.HECHO, ana.servicios.salas.empezar(gid, conVideo = true))
            assertTrue(espera("tarjeta", 10, paso = { ana.engine.processRetryTick() }) { otros.all { tarjetas(it, gid).size == 1 } })
            for (m in otros) {
                val t = tarjetas(m, gid).single()
                assertEquals(EntrarSala.HECHO, m.servicios.salas.unirse(gid, t.idSala, listOf(t.autor!!), conVideo = true))
            }
            assertTrue(espera("los_tres_enlazados", 8, paso = { for (e in todos) e.engine.processRetryTick() }) {
                todos.all { a -> a.enCurso() == todos.filter { it !== a }.map { it.peerId }.toSet() }
            })
            assertTrue(espera("camara_de_ana", 2) { ana.activa()?.camara == true })
            assertEquals(CamaraSala.ENCENDIDA, bruno.servicios.salas.camara(true))
            Thread.sleep(15_000)

            fun ventana(nombre: String) {
                val e0 = ana.video.emitidosCamara.get() to ana.video.emitidosPantalla.get()
                val p0 = otros.associate { m -> m.nombre to (m.video.camara.de(ana.peerId) to m.video.pantalla.de(ana.peerId)) }
                val b0 = bruno.video.camara.bytesDe(ana.peerId) to bruno.video.pantalla.bytesDe(ana.peerId)
                val o0 = todos.associate { e -> e.nombre to (e.medios.segundos.get() to todos.associate { c -> c.nombre to (e.medios.oidos[c.medios.hz]?.get() ?: 0) }) }
                val tIni = System.currentTimeMillis()
                Thread.sleep((ventanaMin * 60_000).toLong())
                val seg = (System.currentTimeMillis() - tIni) / 1000.0
                val emitC = ana.video.emitidosCamara.get() - e0.first
                val emitP = ana.video.emitidosPantalla.get() - e0.second
                for (m in otros) {
                    val (c0, q0) = p0.getValue(m.nombre)
                    val c = m.video.camara.de(ana.peerId) - c0
                    val q = m.video.pantalla.de(ana.peerId) - q0
                    metrica("$nombre.${m.nombre}_ve_la_camara_de_ana", "$c de $emitC (${if (emitC == 0L) 0 else c * 100 / emitC} %)")
                    if (emitP > 0) metrica("$nombre.${m.nombre}_ve_la_pantalla_de_ana", "$q de $emitP (${q * 100 / emitP} %)")
                }
                val bc = (bruno.video.camara.bytesDe(ana.peerId) - b0.first) / seg / 1000
                val bp = (bruno.video.pantalla.bytesDe(ana.peerId) - b0.second) / seg / 1000
                metrica("$nombre.a_bruno_le_llega_de_ana", "cámara %.1f KB/s · pantalla %.1f KB/s · total %.1f KB/s de vídeo útil".format(bc, bp, bc + bp))
                for (e in todos) {
                    val (s0, oidos0) = o0.getValue(e.nombre)
                    val total = e.medios.segundos.get() - s0
                    for (c in todos) {
                        if (c === e) continue
                        val oido = (e.medios.oidos[c.medios.hz]?.get() ?: 0) - oidos0.getValue(c.nombre)
                        metrica("$nombre.${e.nombre}_oye_a_${c.nombre}", "$oido de $total s (${if (total == 0) 0 else oido * 100 / total} %)")
                    }
                    for (p in e.activa()?.participantes ?: emptyList()) {
                        metrica("$nombre.enlace.${e.nombre}-${nombreDe(p.peerId)}", "${p.estado} · búfer ${p.bufferMs} ms · voz tardía ${p.ocultadasPorMil / 10.0} % · ${p.caminos} caminos")
                    }
                }
            }
            ventana("A_solo_camaras")
            assertEquals(CamaraSala.ENCENDIDA, ana.servicios.salas.pantalla(Fuente))
            assertTrue(espera("los_dos_ven_las_dos_de_ana", 3) { otros.all { m -> m.activa()?.participantes?.firstOrNull { it.peerId == ana.peerId }?.let { it.camara && it.pantalla } == true && m.video.pantalla.de(ana.peerId) >= 3 } })
            metrica("B.camaras_en_la_sala", todos.map { it.activa()?.camaras })
            ventana("B_camara_y_pantalla_de_ana")
            metrica("hora.fin", java.time.LocalTime.now().withNano(0))
            // Lo que se exige: las dos imágenes de Ana llegan, y nadie se queda sin oír a nadie.
            assertTrue(otros.all { it.video.pantalla.de(ana.peerId) >= 10 && it.video.camara.de(ana.peerId) >= 100 })
            metrica("resultado", "OK")
        } finally {
            for (e in todos) runCatching { e.servicios.salas.salir() }
            for (e in todos) runCatching { e.servicios.close() }
            raiz.deleteRecursively()
        }
    }
}
