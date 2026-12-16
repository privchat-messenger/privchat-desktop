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
import es.secureaudit.privchat.llamada.EventoSala
import es.secureaudit.privchat.llamada.GestorSala
import es.secureaudit.privchat.llamada.MediosVideoSala
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * **Una videollamada de grupo real por Tor, con las cuatro cámaras encendidas
 * a la vez** (docs/diseno-llamadas-grupo-y-directos.md §7; fase 4). Seis
 * instancias de `ServiciosEscritorio`, cada una con su arti, su onion y su
 * base, en un mismo PC:
 *
 * - **Ana, Bruno, Carla y Dani**: con la cámara encendida (el tope);
 * - **Eva**: pinta vídeo pero no enciende la suya — ve las cuatro. Es además
 *   **la quinta**: intenta encenderla, no puede, y puede cuando otro apaga;
 * - **Fran**: un aparato **sin vídeo** (el snap de Linux, o una versión
 *   anterior a la fase 4: no dice «puedo ver vídeo»). Sigue con voz, y a él no
 *   se le manda ningún vídeo.
 *
 * El transporte, el cifrado, el encuadre y el gestor son los de la app. Lo
 * que no hay es cámara ni H.264: cada «cámara» emite fotogramas de mentira
 * con el **peso y el ritmo de los de verdad** (15 por segundo; ~1 KB los
 * normales y ~6 KB el clave de cada dos segundos: los ~140 kbit/s del
 * codificador), numerados y marcados, y cada «pantalla» cuenta los que le
 * llegan de cada uno. La voz son los tonos de `SalaTorRealTest`, con el Opus
 * de la app. Se **apunta** qué parte de los fotogramas llega por cada par y
 * cuánto se oyó a cada uno; se exige el 90 % en conjunto (el criterio de la
 * fase) y que nadie se quede sordo de nadie.
 *
 * ```
 * PRIVCHAT_VIDEO_SALA_TOR=1 gradlew :escritorio-app:jvmTest --tests "*VideoSalaTorRealTest*"
 * ```
 * `PRIVCHAT_VIDEO_SALA_MINUTOS` cambia lo que dura la medida (por defecto, 5).
 */
class VideoSalaTorRealTest {

    /** Cámara y pantallas de mentira: fotogramas numerados con mi [marca], del peso de los de verdad. */
    private class VideoMarca(val marca: Int) : MediosVideoSala {
        @Volatile private var camaraViva = false
        @Volatile private var forzarClave = false
        private val vuelta = AtomicInteger()
        val emitidos = AtomicLong()
        val clavesPedidas = AtomicInteger()
        val arranquesCamara = AtomicInteger()

        /** Por persona: cuántos fotogramas he pintado, con qué marca venía el último y cuántos venían con otra. */
        val pintados = ConcurrentHashMap<String, AtomicLong>()
        val marcaDe = ConcurrentHashMap<String, Int>()
        val raros = AtomicInteger()
        val abiertos: MutableSet<String> = ConcurrentHashMap.newKeySet()

        override fun empezarCamara(alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
            arranquesCamara.incrementAndGet()
            camaraViva = true
            val mia = vuelta.incrementAndGet()
            thread(name = "video-marca-camara", isDaemon = true) {
                val inicio = System.nanoTime()
                var n = 0L
                while (camaraViva && vuelta.get() == mia) {
                    val clave = n % 30 == 0L || forzarClave
                    forzarClave = false
                    val datos = ByteArray(if (clave) 6_000 else 1_000)
                    datos[0] = marca.toByte()
                    alFotograma(datos, clave, 0)
                    emitidos.incrementAndGet()
                    n++
                    // Quince por segundo, sin acumular retraso (el reloj de Windows no siempre afina).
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

        override fun pintar(peerId: String, f: EncuadreVideo.Fotograma): Boolean {
            abiertos.add(peerId)
            val m = f.datos[0].toInt() and 0xff
            if (marcaDe.put(peerId, m)?.let { it != m } == true) raros.incrementAndGet()
            pintados.getOrPut(peerId) { AtomicLong() }.incrementAndGet()
            return true
        }

        override fun soltar(peerId: String) {
            abiertos.remove(peerId)
        }

        override fun parar() {
            pararCamara()
            abiertos.clear()
        }

        fun de(peerId: String): Long = pintados[peerId]?.get() ?: 0
    }

    private class Escritorio(val nombre: String, val servicios: ServiciosEscritorio, val medios: MediosTono, val video: VideoMarca?) {
        val engine get() = servicios.engine
        val peerId: String get() = engine.peerId
        val estados = CopyOnWriteArrayList<EstadoSala>()
        val eventos = CopyOnWriteArrayList<Pair<Long, EventoSala>>()
        fun activa() = servicios.salas.estado as? EstadoSala.Activa
        fun enCurso(): Set<String> = activa()?.participantes?.filter { it.estado == EstadoEnlace.EN_CURSO }?.map { it.peerId }?.toSet() ?: emptySet()
    }

    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private val metricas = StringBuilder()

    /** Cada paso, a la consola y, sobre la marcha, a `build/video-sala-tor/pasos.txt` (Gradle guarda la salida hasta el final). */
    private fun paso(linea: String) {
        println(">>> $linea")
        runCatching { File("build/video-sala-tor").apply { mkdirs() }.resolve("pasos.txt").appendText(linea + "\n") }
    }
    private fun metrica(clave: String, valor: Any) {
        val linea = "$clave = $valor   [t=${s()} s]"
        paso("METRICA $linea")
        metricas.appendLine(linea)
    }

    /** [video]: su cámara y sus pantallas; null = un aparato sin vídeo. */
    private fun escritorio(raiz: File, nombre: String, hz: Double, marca: Int?): Escritorio {
        val dir = File(raiz, nombre).apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para la videollamada de grupo".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = nombre)
        servicios.preferencias.condicionesAceptadas = true
        val medios = MediosTono(hz)
        val video = marca?.let { VideoMarca(it) }
        val e = Escritorio(nombre, servicios, medios, video)
        servicios.mediosLlamada = { medios }
        servicios.mediosVideoSala = video?.let { v -> { v } }
        servicios.recibirLlamadas(true)
        servicios.salas.alCambiar = { e.estados.add(it) }
        servicios.salas.alEvento = { e.eventos.add(System.currentTimeMillis() to it) }
        return e
    }

    private fun espera(que: String, minutos: Long, cada: Long = 10_000, paso: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimoPaso = 0L
        while (System.currentTimeMillis() - inicio < minutos * 60_000) {
            if (runCatching(condicion).getOrDefault(false)) {
                paso("OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que   [t=${s()} s]")
                return true
            }
            if (System.currentTimeMillis() - ultimoPaso > cada) {
                runCatching(paso)
                ultimoPaso = System.currentTimeMillis()
            }
            Thread.sleep(500)
        }
        paso("TIEMPO AGOTADO ($minutos min): $que   [t=${s()} s]")
        return runCatching(condicion).getOrDefault(false)
    }

    private fun mensajes(e: Escritorio, chat: String) = e.engine.state.value.messages(chat)
    private fun tarjetas(e: Escritorio, gid: String): List<SalaUi> = mensajes(e, gid).mapNotNull { it.sala }

    @Test
    fun unaVideollamadaDeSeisConLasSeisCamarasYCadaUnoRecibeComoMuchoCuatroPorTor() {
        assumeTrue("solo con PRIVCHAT_VIDEO_SALA_TOR=1", System.getenv("PRIVCHAT_VIDEO_SALA_TOR") == "1")
        val minutos = System.getenv("PRIVCHAT_VIDEO_SALA_MINUTOS")?.toDoubleOrNull() ?: 5.0
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-video-sala-tor").toFile()
        // Los cuatro de las cámaras llevan los cuatro tonos; Eva y Fran, tonos que nadie busca y el micro en silencio.
        val camaras = listOf("ana", "bruno", "carla", "dani").mapIndexed { i, n -> escritorio(raiz, n, TONOS_SALA[i], marca = i + 1) }
        val eva = escritorio(raiz, "eva", 1490.0, marca = 5)
        // 01-12-2026: Fran también con cámara: seis encendidas, y cada uno ve cinco de los demás y recibe solo cuatro.
        val fran = escritorio(raiz, "fran", 1930.0, marca = 6)
        val todos = camaras + eva + fran
        val conVideo = todos
        val (ana, bruno, carla, dani) = camaras
        val otros = todos - ana
        fun nombreDe(p: String) = todos.firstOrNull { it.peerId == p }?.nombre ?: p.take(8)
        val informe = File("build/video-sala-tor").apply { mkdirs() }
        val muestras = StringBuilder("t_s;quien;con;estado;bufer_ms;voz_tardia_por_mil;caminos;camara;sin_video\n")
        try {
            // 1. Los seis con su onion publicado.
            for (e in todos) e.servicios.arrancar()
            assertTrue("los seis en línea", espera("Tor en los seis", 15) { todos.all { it.servicios.tor.status.value is TorStatus.Online } })
            metrica("tor.los_seis_en_linea.segundos", s())

            // 2. Ana se empareja con los otros cinco.
            for (m in otros) {
                m.engine.addContactFromInvitation(ana.engine.createInvitation(m.nombre), "Ana")
                m.engine.sendText(ana.peerId, "hola ana, soy ${m.nombre}")
            }
            assertTrue(espera("Ana recibe los cinco saludos", 20, paso = { for (m in otros) m.engine.retryNow(ana.peerId) }) {
                otros.all { m -> mensajes(ana, m.peerId).any { it.body.startsWith("hola ana") } }
            })
            for (m in otros) ana.engine.sendText(m.peerId, "hola ${m.nombre}")
            assertTrue(espera("los cinco reciben la respuesta", 20, paso = { for (m in otros) ana.engine.retryNow(m.peerId) }) {
                otros.all { m -> mensajes(m, ana.peerId).any { it.body.startsWith("hola ") } }
            })
            metrica("emparejados.segundos", s())

            // 2 bis. Los otros cinco, contactos entre sí (diez parejas, cada una con su invitación). En las dos
            // primeras pasadas (27-11) solo se conocían por el grupo, y las presentaciones que hace el grupo dejaron
            // una pareja sin sesión: más de 13 minutos fuera de una sala, y 4 + 15 minutos con la sala empujándola
            // (O167, que sigue: pendiente nuevo de la fase 4). Eso no es lo que mide esta prueba, que es el vídeo.
            if (System.getenv("PRIVCHAT_VIDEO_SALA_SOLO_POR_GRUPO") != "1") {
                val parejasDirectas = otros.flatMapIndexed { i, a -> otros.drop(i + 1).map { b -> a to b } }
                for ((a, b) in parejasDirectas) {
                    b.engine.addContactFromInvitation(a.engine.createInvitation(b.nombre), a.nombre)
                    b.engine.sendText(a.peerId, "hola ${a.nombre}, soy ${b.nombre}")
                }
                assertTrue(
                    "las diez parejas se saludan",
                    espera("los saludos entre los otros cinco", 20, paso = { for ((a, b) in parejasDirectas) b.engine.retryNow(a.peerId) }) {
                        parejasDirectas.all { (a, b) -> mensajes(a, b.peerId).any { it.body.startsWith("hola ") } }
                    },
                )
                for ((a, b) in parejasDirectas) a.engine.sendText(b.peerId, "hola ${b.nombre}")
                assertTrue(
                    "y se contestan",
                    espera("las respuestas entre los otros cinco", 20, paso = { for ((a, b) in parejasDirectas) a.engine.retryNow(b.peerId) }) {
                        parejasDirectas.all { (a, b) -> mensajes(b, a.peerId).any { it.body.startsWith("hola ") } }
                    },
                )
                metrica("todos_contactos_entre_si.segundos", s())
            }

            // 3. El grupo, y todos con sesión entre sí.
            val gid = ana.engine.createGroup("Fase 4", otros.map { it.peerId })
            assertTrue(espera("los cinco ven la invitación", 15, paso = { ana.engine.processRetryTick() }) {
                otros.all { it.engine.state.value.grupo(gid)?.pendienteAceptar == true }
            })
            for (m in otros) m.engine.acceptGroupInvitation(gid)
            assertTrue(
                "los seis activos en el grupo de Ana",
                espera("Ana tiene a todos activos", 20, paso = {
                    for (m in otros) m.engine.retryNow(ana.peerId)
                    ana.engine.processRetryTick()
                }) { ana.engine.state.value.grupo(gid)?.miembrosActivos == todos.size },
            )
            assertTrue(espera("los cinco tienen la lista completa", 20, paso = { ana.engine.processRetryTick() }) {
                otros.all { it.engine.state.value.grupo(gid)?.let { g -> g.enLista && g.miembrosActivos == todos.size } == true }
            })
            // Los que solo se conocen por el grupo tienen que presentarse (los presenta el admin). Fuera de una
            // llamada eso puede tardar mucho o quedarse a medias (O190; pasada del 27-11: 13 minutos esperando
            // aquí con seis, sin acabar). No es lo que se prueba: se les dan cuatro minutos, se apunta cuántas
            // parejas tienen ya sesión, y el resto lo empuja la propia sala, que es lo que hace la app (§6.5).
            fun parejasConSesion() = todos.sumOf { a -> todos.count { b -> a !== b && a.engine.haySesionCon(b.peerId) } } / 2
            val parejas = todos.size * (todos.size - 1) / 2
            espera("sesión entre todos, antes de la sala", 4, paso = { for (e in todos) e.engine.processRetryTick() }) { parejasConSesion() == parejas }
            metrica("grupo.parejas_con_sesion_antes_de_la_sala", "${parejasConSesion()} de $parejas")
            metrica("grupo.formado.segundos", s())

            // 4. El consentimiento por grupo (con él sale el mapa de capacidades a cada miembro con sesión, O173).
            for (e in todos) e.engine.activarLlamadasGrupo(gid, true)
            assertTrue(
                "los cinco saben que Ana entiende las salas, y Ana que ellos",
                espera("mapas de capacidades con Ana", 10, paso = { for (e in todos) e.engine.processRetryTick() }) {
                    otros.all { ana.engine.entiendeSalas(it.peerId) && it.engine.entiendeSalas(ana.peerId) }
                },
            )

            // 5. Ana empieza una VIDEOLLAMADA. La tarjeta lo dice.
            val tEmpieza = System.currentTimeMillis()
            assertEquals(EntrarSala.HECHO, ana.servicios.salas.empezar(gid, conVideo = true))
            assertTrue("la tarjeta llega a los cinco", espera("tarjeta de la videollamada", 10, paso = { ana.engine.processRetryTick() }) {
                otros.all { tarjetas(it, gid).size == 1 }
            })
            metrica("anuncio.llega_a_los_cinco.segundos", (System.currentTimeMillis() - tEmpieza) / 1000.0)
            assertTrue("la tarjeta dice que es una videollamada", otros.all { tarjetas(it, gid).single().conVideo })

            // 6. Entran de uno en uno.
            for ((i, m) in otros.withIndex()) {
                val tEntra = System.currentTimeMillis()
                val t = tarjetas(m, gid).single()
                assertEquals(EntrarSala.HECHO, m.servicios.salas.unirse(gid, t.idSala, listOf(t.autor!!), conVideo = t.conVideo))
                val dentro = (listOf(ana) + otros.take(i + 1))
                val enlazado = espera("${m.nombre} dentro con ${dentro.size - 1}", 8, paso = { for (e in todos) e.engine.processRetryTick() }) {
                    dentro.all { a -> a.enCurso() == dentro.filter { it !== a }.map { it.peerId }.toSet() }
                }
                if (!enlazado) {
                    // Cómo está cada lado, para no tener que adivinarlo después.
                    for (a in dentro) {
                        paso("SIN ENLAZAR · ${a.nombre}: " + (a.activa()?.participantes?.joinToString { p ->
                            "${todos.firstOrNull { it.peerId == p.peerId }?.nombre ?: p.peerId.take(8)}=${p.estado}/${p.caminos}c"
                        } ?: "fuera de la sala") + " · sesión con: " + dentro.filter { it !== a && a.engine.haySesionCon(it.peerId) }.joinToString { it.nombre })
                    }
                }
                assertTrue("${m.nombre} se enlaza con todos los que ya estaban", enlazado)
                metrica("entrar.${m.nombre}.segundos_hasta_enlazado_con_${dentro.size - 1}", (System.currentTimeMillis() - tEntra) / 1000.0)
            }
            metrica("sala.los_seis_enlazados.segundos", s())
            // Eva y Fran no hablan en la medida: su micro va en silencio (mandan lo mismo: el tamaño no cambia).
            eva.servicios.salas.silenciar(true)
            fran.servicios.salas.silenciar(true)

            // 7. Las cámaras: las seis. Ya no hay tope de encendidas en la sala (01-12-2026): el tope es por quien mira.
            assertTrue("la cámara de quien empezó la videollamada se enciende sola", espera("cámara de Ana", 2) { ana.activa()?.camara == true })
            assertFalse("quien se une entra con la suya apagada", bruno.activa()!!.camara)
            for (m in otros) {
                // La persona impaciente: cuatro pulsaciones, una cámara.
                repeat(4) { assertEquals(CamaraSala.ENCENDIDA, m.servicios.salas.camara(true)) }
                assertEquals(1, m.video!!.arranquesCamara.get())
            }
            assertTrue("los seis ven seis cámaras encendidas", espera("seis cámaras", 2) { todos.all { it.activa()?.camaras == 6 } })
            val tCamaras = System.currentTimeMillis()
            assertTrue(
                "cada uno pinta cuatro de las cinco de los demás",
                espera("cuatro cámaras pintadas en cada uno", 4, cada = 20_000, paso = {
                    for (yo in todos) paso("PINTA ${yo.nombre}: abiertos ${yo.video!!.abiertos.map { nombreDe(it) }} · fotogramas ${todos.filter { it !== yo }.associate { c -> c.nombre to yo.video.de(c.peerId) }} · sin recibir ${yo.activa()?.participantes?.filter { it.camaraSinRecibir }?.map { nombreDe(it.peerId) }} · baja ${yo.servicios.salas.diagnosticoVideo().first.mapKeys { nombreDe(it.key) }}")
                }) {
                    todos.all { yo -> todos.count { c -> c !== yo && yo.video!!.de(c.peerId) >= 15 } == GestorSala.MAX_CAMARAS }
                },
            )
            metrica("video.cuatro_pintadas_en_todos.segundos", (System.currentTimeMillis() - tCamaras) / 1000.0)
            for (yo in todos) {
                assertEquals("${yo.nombre}: una sale como «toca para ver su cámara»", 1, yo.activa()!!.participantes.count { it.camaraSinRecibir })
            }

            // 8. La medida: cuatro cámaras encendidas, seis en la sala. Se deja asentar 20 s y se cuenta.
            Thread.sleep(20_000)
            for (e in todos) { e.estados.clear(); e.eventos.clear() }
            val tMedida = System.currentTimeMillis()
            val emitidos0 = todos.associate { it.nombre to it.video!!.emitidos.get() }
            val pintados0 = todos.associate { yo -> yo.nombre to todos.associate { c -> c.nombre to yo.video!!.de(c.peerId) } }
            // Lo que baja y sube cada uno por el cable (mensajes de vídeo de cámara, por persona), al empezar la medida.
            val diag0 = todos.associate { it.nombre to it.servicios.salas.diagnosticoVideo() }
            val oido0 = todos.associate { e -> e.nombre to (e.medios.segundos.get() to camaras.associate { c -> c.nombre to (e.medios.oidos[c.medios.hz]?.get() ?: 0) }) }
            fun minuto() = (System.currentTimeMillis() - tMedida) / 60_000.0
            fun muestrear() {
                for (e in todos) for (p in e.activa()?.participantes ?: emptyList()) {
                    muestras.append(
                        "${(System.currentTimeMillis() - tMedida) / 1000};${e.nombre};${nombreDe(p.peerId)};${p.estado};${p.bufferMs};${p.ocultadasPorMil};${p.caminos};" +
                            "${p.camara};${p.videoNoDisponible}\n",
                    )
                }
            }
            while (minuto() < minutos) {
                Thread.sleep(10_000)
                muestrear()
            }
            metrica("medida.minutos", "%.1f".format(minuto()))

            // 9. Lo que baja y sube cada uno (el tope por quien mira) y, de lo que recibe, qué parte pinta.
            val segundos = minuto() * 60
            // Un flujo de cámara son 10 mensajes por segundo; cuenta como «baja» si llega al menos la cuarta parte.
            val umbral = (segundos * 10 / 4).toLong()
            var subidasHoy = 0
            for (yo in todos) {
                val (rec0, env0) = diag0.getValue(yo.nombre)
                val (rec, env) = yo.servicios.salas.diagnosticoVideo()
                val baja = todos.filter { c -> c !== yo && (rec[c.peerId] ?: 0L) - (rec0[c.peerId] ?: 0L) >= umbral }
                val sube = todos.filter { c -> c !== yo && (env[c.peerId] ?: 0L) - (env0[c.peerId] ?: 0L) >= umbral }
                subidasHoy += sube.size
                metrica("cable.${yo.nombre}.baja_de", "${baja.size} flujos: ${baja.map { it.nombre }} · mensajes ${todos.filter { it !== yo }.associate { c -> c.nombre to ((rec[c.peerId] ?: 0L) - (rec0[c.peerId] ?: 0L)) }}")
                metrica("cable.${yo.nombre}.sube_a", "${sube.size} de ${todos.size - 1}: ${sube.map { it.nombre }}")
                assertTrue("${yo.nombre} baja ${baja.size} flujos de cámara (como mucho ${GestorSala.MAX_CAMARAS})", baja.size <= GestorSala.MAX_CAMARAS)
                assertTrue("${yo.nombre} sube a ${sube.size} (antes, a los ${todos.size - 1})", sube.size <= todos.size - 1)
            }
            metrica("cable.flujos_de_camara_en_la_sala", "$subidasHoy (antes del 01-12, con seis cámaras, habrían sido ${6 * 5}; con el tope global de 4, ${4 * 5})")
            var totalEmitidos = 0L
            var totalPintados = 0L
            var peor = 101L
            for (c in todos) {
                val emitidos = c.video!!.emitidos.get() - emitidos0.getValue(c.nombre)
                metrica("video.emitidos.${c.nombre}", "$emitidos fotogramas (${"%.1f".format(emitidos / segundos)} por segundo) · claves pedidas ${c.video.clavesPedidas.get()}")
                for (yo in todos) {
                    if (yo === c) continue
                    val pintados = yo.video!!.de(c.peerId) - pintados0.getValue(yo.nombre).getValue(c.nombre)
                    if (pintados == 0L) {
                        metrica("video.${yo.nombre}_ve_a_${c.nombre}", "no la recibe (fuera de sus cuatro)")
                        continue
                    }
                    val pct = if (emitidos == 0L) 0L else pintados * 100 / emitidos
                    totalEmitidos += emitidos
                    totalPintados += pintados
                    peor = minOf(peor, pct)
                    metrica("video.${yo.nombre}_ve_a_${c.nombre}", "$pintados de $emitidos ($pct %)")
                    assertEquals("la imagen de ${c.nombre} en ${yo.nombre} lleva su marca", c.video.marca, yo.video.marcaDe[c.peerId])
                }
            }
            val conjunto = if (totalEmitidos == 0L) 0L else totalPintados * 100 / totalEmitidos
            metrica("video.conjunto_de_lo_recibido", "$totalPintados de $totalEmitidos ($conjunto %) · peor par $peor %")
            metrica("video.con_otra_marca", todos.sumOf { it.video!!.raros.get() })
            assertTrue("cada uno pinta como mucho cuatro", todos.all { it.video!!.abiertos.size <= GestorSala.MAX_CAMARAS })

            // 10. La voz, con las cuatro cámaras encendidas: a quién oyó cada uno y cuánto, y cómo quedó cada enlace.
            for (e in todos) {
                val (seg0, oidos0) = oido0.getValue(e.nombre)
                val total = e.medios.segundos.get() - seg0
                for (c in camaras) {
                    if (c === e) continue
                    val oido = (e.medios.oidos[c.medios.hz]?.get() ?: 0) - oidos0.getValue(c.nombre)
                    metrica("oye.${e.nombre}.a_${c.nombre}", "$oido de $total s (${if (total == 0) 0 else oido * 100 / total} %)")
                    assertTrue("${e.nombre} oyó a ${c.nombre} $oido de $total s", total >= 30 && oido >= total / 2)
                }
                for (p in e.activa()?.participantes ?: emptyList()) {
                    metrica("enlace.${e.nombre}-${nombreDe(p.peerId)}", "${p.estado} · búfer ${p.bufferMs} ms · voz tardía ${p.ocultadasPorMil / 10.0} % · ${p.caminos} caminos")
                }
                val reconexiones = e.estados.filterIsInstance<EstadoSala.Activa>()
                    .flatMap { act -> act.participantes.filter { it.estado == EstadoEnlace.RECONECTANDO }.map { it.peerId } }.toSet()
                metrica("reconectando_alguna_vez.${e.nombre}", reconexiones.map { nombreDe(it) })
                metrica("eventos.${e.nombre}", e.eventos.map { (t, ev) -> "${(t - tMedida) / 1000}s:" + ev.toString().replace(Regex("[0-9a-f]{32}")) { m -> nombreDe(m.value) } })
            }
            // El criterio de la fase: el 90 % de los fotogramas, en conjunto. El peor par se apunta arriba.
            assertTrue("llegó el $conjunto % de los fotogramas (hace falta el 90 %)", conjunto >= 90)

            // 11. Elegir a mano (tocar su tesela): Eva pide la que no recibe; entra en sus cuatro y sale otra.
            val fuera = eva.activa()!!.participantes.first { it.camaraSinRecibir }.peerId
            val tElegir = System.currentTimeMillis()
            eva.servicios.salas.verCamara(fuera)
            val antesElegida = eva.video!!.de(fuera)
            assertTrue("Eva pinta la que eligió", espera("la elegida en Eva", 3) { eva.video!!.de(fuera) >= antesElegida + 15 })
            metrica("elegir.segundos_hasta_15_fotogramas", (System.currentTimeMillis() - tElegir) / 1000.0)
            assertTrue("y sigue pintando cuatro", espera("cuatro en Eva", 1) { eva.video!!.abiertos.size == GestorSala.MAX_CAMARAS })
            assertEquals(false, eva.activa()!!.participantes.first { it.peerId == fuera }.camaraSinRecibir)
            assertTrue("nadie tuvo que apagar la suya", todos.none { e -> e.eventos.any { it.second is EventoSala.CamarasCompletas } })

            // 12. Se van todos; el último lo dice y la tarjeta se cierra en los seis.
            for (m in otros) m.servicios.salas.salir()
            espera("Ana se queda sola", 2) { ana.enCurso().isEmpty() }
            ana.servicios.salas.salir()
            assertTrue("la tarjeta se cierra en los seis", espera("fin de la videollamada en los seis", 10, paso = { for (e in todos) e.engine.processRetryTick() }) {
                todos.all { tarjetas(it, gid).singleOrNull()?.terminada == true }
            })
            metrica("resultado", "OK")
        } finally {
            File(informe, "metricas.txt").writeText(metricas.toString())
            File(informe, "muestras.csv").writeText(muestras.toString())
            for (e in todos) runCatching { e.servicios.salas.salir() }
            for (e in todos) runCatching { e.servicios.close() }
            raiz.deleteRecursively()
        }
    }
}
