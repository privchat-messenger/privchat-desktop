package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.protocol.SalaPayload
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.SalaUi
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.DescodificadorVoz
import es.secureaudit.privchat.llamada.EntrarSala
import es.secureaudit.privchat.llamada.EstadoEnlace
import es.secureaudit.privchat.llamada.EstadoLlamada
import es.secureaudit.privchat.llamada.EstadoSala
import es.secureaudit.privchat.llamada.EventoSala
import es.secureaudit.privchat.llamada.MediosLlamada
import io.github.jaredmdobson.concentus.OpusApplication
import io.github.jaredmdobson.concentus.OpusEncoder
import io.github.jaredmdobson.concentus.OpusSignal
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
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * **Una sala de voz de cuatro escritorios por Tor de verdad, diez minutos**, y
 * un miembro del grupo con la 2.31.0 publicada: los criterios de «hecho» de la
 * fase 2 de las llamadas en grupo que no se pueden dar por buenos con el bus
 * en memoria (docs/diseno-llamadas-grupo-y-directos.md §17, fila F2).
 *
 * Cada escritorio es un [ServiciosEscritorio] entero —almacén cifrado en
 * disco, su arti, su onion, su relleno y su tick—: lo que hay debajo de la
 * ventana, con el `GestorSala` y el `llamada.rs` de producción. Lo único de
 * mentira es el micro y el altavoz: cada uno «habla» un tono distinto,
 * codificado con el Opus de la aplicación a su tasa de siempre, y lo que le
 * llega al altavoz (la mezcla ya descodificada) se analiza para saber **a
 * quién oye** de verdad cada segundo.
 *
 * No corre sola: sale a la red y tarda más de veinte minutos.
 *
 * ```
 * PRIVCHAT_SALA_TOR=1 gradlew :escritorio-app:jvmTest --tests "*SalaTorRealTest*"
 * ```
 *
 * Con `PRIVCHAT_SALA_BUZON=<carpeta>` entra además en el grupo el miembro de
 * `pruebas/interop-231/` (arrancado antes, en su proceso, con los binarios
 * publicados de la 2.31.0): no le suena nada, no ve nada y no se rompe.
 * `PRIVCHAT_SALA_MINUTOS` cambia lo que dura (por defecto, 10).
 */
class SalaTorRealTest {

    private class Escritorio(val nombre: String, val servicios: ServiciosEscritorio, val medios: MediosTono, val almacen: AlmacenEscritorio) {
        val engine get() = servicios.engine
        val peerId: String get() = engine.peerId
        val estados = CopyOnWriteArrayList<EstadoSala>()
        val eventos = CopyOnWriteArrayList<Pair<Long, EventoSala>>()
        val timbres = CopyOnWriteArrayList<Triple<String, String, String>>()
        val llamadas = CopyOnWriteArrayList<EstadoLlamada>()
        fun activa() = servicios.salas.estado as? EstadoSala.Activa
        fun enCurso(): Set<String> = activa()?.participantes?.filter { it.estado == EstadoEnlace.EN_CURSO }?.map { it.peerId }?.toSet() ?: emptySet()
    }

    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private val metricas = StringBuilder()
    private fun metrica(clave: String, valor: Any) {
        val linea = "$clave = $valor   [t=${s()} s]"
        println(">>> METRICA $linea")
        metricas.appendLine(linea)
    }

    private fun escritorio(raiz: File, nombre: String, hz: Double): Escritorio {
        val dir = File(raiz, nombre).apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para la sala de voz".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = nombre)
        servicios.preferencias.condicionesAceptadas = true
        val medios = MediosTono(hz)
        val e = Escritorio(nombre, servicios, medios, almacen)
        servicios.mediosLlamada = { medios }
        servicios.recibirLlamadas(true)
        servicios.salas.alCambiar = { e.estados.add(it) }
        servicios.salas.alEvento = { e.eventos.add(System.currentTimeMillis() to it) }
        servicios.salas.alTimbre = { g, id, de, _ -> e.timbres.add(Triple(g, id, de)) }
        servicios.llamadas.alCambiar = { e.llamadas.add(it) }
        return e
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

    private fun mensajes(e: Escritorio, chat: String) = e.engine.state.value.messages(chat)
    private fun tarjetas(e: Escritorio, gid: String): List<SalaUi> = mensajes(e, gid).mapNotNull { it.sala }

    @Test
    fun unaSalaDeCuatroEscritoriosPorTorDiezMinutos() {
        assumeTrue("solo con PRIVCHAT_SALA_TOR=1", System.getenv("PRIVCHAT_SALA_TOR") == "1")
        val buzon = System.getenv("PRIVCHAT_SALA_BUZON")?.takeIf { it.isNotBlank() }?.let { File(it) }
        val minutos = System.getenv("PRIVCHAT_SALA_MINUTOS")?.toLongOrNull() ?: 10L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-sala-tor").toFile()
        val todos = listOf("ana", "bruno", "carla", "dani").mapIndexed { i, n -> escritorio(raiz, n, TONOS_SALA[i]) }
        val (ana, bruno, carla, dani) = todos
        val otros = listOf(bruno, carla, dani)
        val informe = File("build/sala-tor").apply { mkdirs() }
        val muestras = StringBuilder("t_s;quien;con;estado;bufer_ms;voz_tardia_por_mil;caminos\n")
        try {
            // 1. Los cuatro con su onion publicado.
            for (e in todos) e.servicios.arrancar()
            assertTrue("los cuatro en línea", espera("Tor en los cuatro", 15) { todos.all { it.servicios.tor.status.value is TorStatus.Online } })
            metrica("tor.los_cuatro_en_linea.segundos", s())

            // 2. Ana se empareja con los otros tres.
            for (m in otros) {
                m.engine.addContactFromInvitation(ana.engine.createInvitation(m.nombre), "Ana")
                m.engine.sendText(ana.peerId, "hola ana, soy ${m.nombre}")
            }
            assertTrue(espera("Ana recibe los tres saludos", 15, paso = { for (m in otros) m.engine.retryNow(ana.peerId) }) {
                otros.all { m -> mensajes(ana, m.peerId).any { it.body.startsWith("hola ana") } }
            })
            for (m in otros) ana.engine.sendText(m.peerId, "hola ${m.nombre}")
            assertTrue(espera("los tres reciben la respuesta", 15, paso = { for (m in otros) ana.engine.retryNow(m.peerId) }) {
                otros.all { m -> mensajes(m, ana.peerId).any { it.body.startsWith("hola ") } }
            })

            // 2 bis. El miembro con la 2.31.0, si está: su invitación llega por el buzón.
            var viejo: String? = null
            if (buzon != null) {
                val f = File(buzon, "invitacion-viejo.txt")
                assertTrue("la 2.31.0 deja su invitación en el buzón", espera("invitación de la 2.31.0", 15) { f.isFile && f.length() > 0 })
                // El onion de Ana acaba de nacer: si la 2.31.0 intenta confirmarle el saludo antes de que su
                // descriptor esté repartido, falla, y ni ella repite el ACK sola ni Ana reenvía un sobre que
                // ya entregó (pasada del 26-11: 15 min esperando). No es lo que se prueba aquí: se le dan
                // dos minutos al onion y Ana insiste con el sobre entero, que es lo que hace repetir el ACK.
                while (s() < 150) Thread.sleep(1000)
                viejo = ana.engine.addContactFromInvitation(f.readText().trim(), "Viejo 2.31.0")
                ana.engine.sendText(viejo, "hola, la del grupo soy yo")
                assertTrue(
                    "la 2.31.0 confirma el saludo de Ana",
                    espera("ACK de la 2.31.0", 15, cada = 30_000, paso = { ana.engine.retryNow(viejo, todo = true) }) {
                        mensajes(ana, viejo).any { it.outgoing && it.state == MessageState.ACKED }
                    },
                )
                metrica("viejo.emparejado", viejo.take(8))
            }

            // 3. El grupo, y todos con sesión entre sí (los otros solo se conocen por el grupo).
            val invitados = listOfNotNull(bruno.peerId, carla.peerId, dani.peerId, viejo)
            val gid = ana.engine.createGroup("Fase 2", invitados)
            assertTrue(espera("los tres ven la invitación", 15, paso = { ana.engine.processRetryTick() }) {
                otros.all { it.engine.state.value.grupo(gid)?.pendienteAceptar == true }
            })
            for (m in otros) m.engine.acceptGroupInvitation(gid)
            val miembros = invitados.size + 1
            assertTrue(
                "todos activos en el grupo de Ana ($miembros)",
                espera("Ana tiene a todos activos", 20, paso = {
                    for (m in otros) m.engine.retryNow(ana.peerId)
                    ana.engine.processRetryTick()
                }) { ana.engine.state.value.grupo(gid)?.miembrosActivos == miembros },
            )
            assertTrue(espera("los tres tienen la lista completa", 20, paso = { ana.engine.processRetryTick() }) {
                otros.all { it.engine.state.value.grupo(gid)?.let { g -> g.enLista && g.miembrosActivos == miembros } == true }
            })
            assertTrue(
                "los cuatro con sesión entre sí",
                espera("sesión entre todos", 30, paso = { for (e in todos) e.engine.processRetryTick() }) {
                    todos.all { a -> todos.all { b -> a === b || a.engine.haySesionCon(b.peerId) } }
                },
            )
            metrica("grupo.formado.segundos", s())

            // 4. Cada uno escribe: se cruzan los mapas de capacidades, y con ellos «entiende las salas».
            for (e in todos) e.engine.sendGroupText(gid, "hola, soy ${e.nombre}")
            assertTrue(
                "los cuatro saben que los otros tres entienden las salas",
                espera("mapas de capacidades cruzados", 20, paso = { for (e in todos) e.engine.processRetryTick() }) {
                    todos.all { a -> todos.filter { it !== a }.all { b -> a.engine.entiendeSalas(b.peerId) } }
                },
            )
            if (viejo != null) assertFalse("la 2.31.0 no ha anunciado nada", ana.engine.entiendeSalas(viejo))

            // 5. El consentimiento por grupo. Sin él, ni se empieza.
            assertEquals(EntrarSala.SIN_ACTIVAR, ana.servicios.salas.empezar(gid))
            for (e in todos) e.engine.activarLlamadasGrupo(gid, true)
            // Y para la prueba de OCUPADO, Ana y Bruno tienen activadas las llamadas entre ellos.
            ana.engine.activarLlamadas(bruno.peerId, true)
            bruno.engine.activarLlamadas(ana.peerId, true)
            assertTrue(espera("Bruno sabe que Ana acepta sus llamadas", 10, paso = { for (e in listOf(ana, bruno)) e.engine.processRetryTick() }) {
                bruno.engine.soportaLlamadas(ana.peerId) && ana.engine.soportaLlamadas(bruno.peerId)
            })

            // 6. Ana empieza y timbra a Bruno (y, a la fuerza, al de la 2.31.0).
            val tEmpieza = System.currentTimeMillis()
            assertEquals(EntrarSala.HECHO, ana.servicios.salas.empezar(gid, timbrar = listOfNotNull(bruno.peerId, viejo)))
            assertTrue("la tarjeta llega a los tres", espera("tarjeta de la llamada", 10, paso = { ana.engine.processRetryTick() }) {
                otros.all { tarjetas(it, gid).size == 1 }
            })
            metrica("anuncio.llega_a_los_tres.segundos", (System.currentTimeMillis() - tEmpieza) / 1000.0)
            assertTrue("a Bruno le suena", espera("timbre en Bruno", 5) { bruno.timbres.size == 1 })
            assertTrue("a Carla y a Dani no les suena", carla.timbres.isEmpty() && dani.timbres.isEmpty())
            val idSala = tarjetas(bruno, gid).single().idSala
            if (viejo != null) {
                // Un SALA_ENTRO a mano, además del timbre: lo peor que le puede llegar.
                assertTrue(ana.engine.enviarSala(viejo, SalaPayload.Entro(hex(idSala), SalaPayload.huellaGrupo(gid), 1, ByteArray(32) { 1 }, ByteArray(32) { 2 }, "a".repeat(56))))
            }

            // 7. Entran de uno en uno, y se apunta lo que tarda cada uno en oír a todos los que ya estaban.
            for ((i, m) in otros.withIndex()) {
                val tEntra = System.currentTimeMillis()
                val t = tarjetas(m, gid).single()
                assertEquals(EntrarSala.HECHO, m.servicios.salas.unirse(gid, t.idSala, listOf(t.autor!!)))
                val dentro = (listOf(ana) + otros.take(i + 1))
                assertTrue(
                    "${m.nombre} se enlaza con todos los que ya estaban",
                    espera("${m.nombre} dentro con ${dentro.size - 1}", 5) { dentro.all { a -> a.enCurso() == dentro.filter { it !== a }.map { it.peerId }.toSet() } },
                )
                metrica("entrar.${m.nombre}.segundos_hasta_enlazado_con_${dentro.size - 1}", (System.currentTimeMillis() - tEntra) / 1000.0)
            }
            metrica("sala.los_cuatro_enlazados.segundos", s())
            for (e in todos) { e.estados.clear(); e.eventos.clear() }
            val tSala = System.currentTimeMillis()
            fun minuto() = (System.currentTimeMillis() - tSala) / 60_000.0
            fun muestrear() {
                for (e in todos) for (p in e.activa()?.participantes ?: emptyList()) {
                    val con = todos.firstOrNull { it.peerId == p.peerId }?.nombre ?: p.peerId.take(8)
                    muestras.append("${(System.currentTimeMillis() - tSala) / 1000};${e.nombre};$con;${p.estado};${p.bufferMs};${p.ocultadasPorMil};${p.caminos}\n")
                }
            }

            // 8. Diez minutos de sala. A los dos tercios, Bruno sale, llama a Ana por privado (OCUPADO) y vuelve.
            var brunoHecho = false
            var ocupado = false
            while (minuto() < minutos) {
                Thread.sleep(10_000)
                muestrear()
                if (!brunoHecho && minuto() >= minutos * 0.66) {
                    brunoHecho = true
                    bruno.servicios.salas.salir()
                    assertTrue("los otros tres siguen sin Bruno", espera("sala de tres", 3) {
                        listOf(ana, carla, dani).all { a -> a.enCurso() == listOf(ana, carla, dani).filter { it !== a }.map { it.peerId }.toSet() }
                    })
                    val tLlama = System.currentTimeMillis()
                    assertTrue("Bruno marca", bruno.servicios.llamadas.llamar(ana.peerId))
                    ocupado = espera("Ana, en la sala, contesta OCUPADO", 4) {
                        bruno.llamadas.any { (it as? EstadoLlamada.Terminada)?.resultado == "ocupado" }
                    }
                    metrica("ocupado.segundos", (System.currentTimeMillis() - tLlama) / 1000.0)
                    metrica("ocupado.estados_de_bruno", bruno.llamadas.map { it::class.simpleName + ((it as? EstadoLlamada.Terminada)?.resultado?.let { r -> ":$r" } ?: "") })
                    assertTrue("a Ana no le ha sonado nada: sigue en la sala", ana.servicios.llamadas.estado == EstadoLlamada.Libre && ana.activa() != null)
                    val tVuelve = System.currentTimeMillis()
                    espera("Bruno libre", 2) { bruno.servicios.llamadas.estado == EstadoLlamada.Libre }
                    Thread.sleep(11_000)
                    assertEquals(EntrarSala.HECHO, bruno.servicios.salas.unirse(gid, idSala, listOf(ana.peerId)))
                    assertTrue("Bruno vuelve y los cuatro se enlazan", espera("los cuatro otra vez", 5) {
                        todos.all { a -> a.enCurso() == todos.filter { it !== a }.map { it.peerId }.toSet() }
                    })
                    metrica("volver.bruno.segundos", (System.currentTimeMillis() - tVuelve) / 1000.0)
                }
            }
            muestrear()
            metrica("sala.minutos", "%.1f".format(minuto()))
            assertTrue("la 1:1 entrante durante la sala dio OCUPADO", ocupado)

            // 9. La calidad, apuntada: por cada par, a quién oyó cada uno y cuánto.
            for (e in todos) {
                val total = e.medios.segundos.get()
                for (o in todos) {
                    if (o === e) continue
                    val oido = e.medios.oidos[o.medios.hz]?.get() ?: 0
                    metrica("oye.${e.nombre}.a_${o.nombre}", "$oido de $total s (${if (total == 0) 0 else oido * 100 / total} %)")
                }
                val a = e.activa()
                for (p in a?.participantes ?: emptyList()) {
                    val con = todos.first { it.peerId == p.peerId }.nombre
                    metrica("enlace.${e.nombre}-$con", "${p.estado} · búfer ${p.bufferMs} ms · voz tardía ${p.ocultadasPorMil / 10.0} % · ${p.caminos} caminos")
                }
                val reconexiones = e.estados.filterIsInstance<EstadoSala.Activa>()
                    .flatMap { act -> act.participantes.filter { it.estado == EstadoEnlace.RECONECTANDO }.map { it.peerId } }.toSet()
                metrica("reconectando_alguna_vez.${e.nombre}", reconexiones.map { p -> todos.firstOrNull { it.peerId == p }?.nombre ?: p.take(8) })
                metrica("eventos.${e.nombre}", e.eventos.map { (t, ev) -> "${(t - tSala) / 1000}s:" + ev.toString().replace(Regex("[0-9a-f]{32}")) { m -> todos.firstOrNull { it.peerId == m.value }?.nombre ?: m.value.take(8) } })
                metrica("medios.arranques.${e.nombre}", e.medios.arranques.get())
            }
            // La calidad se APUNTA (arriba), no se exige: por Tor, en una malla siempre hay un enlace peor
            // que los demás (fase 0, §3.3; en la pasada del 26-11, uno de los seis se quedó en el 77 %).
            // Lo que sí se exige es que nadie se quede sordo de nadie.
            for (e in todos) for (o in todos) {
                if (o === e) continue
                val total = e.medios.segundos.get()
                val oido = e.medios.oidos[o.medios.hz]?.get() ?: 0
                assertTrue("${e.nombre} oyó a ${o.nombre} $oido de $total s", total >= 30 && oido >= total / 2)
            }

            // 10. Se van todos; el último lo dice y la tarjeta se cierra en los cuatro.
            for (m in otros) m.servicios.salas.salir()
            espera("Ana se queda sola", 2) { ana.enCurso().isEmpty() }
            ana.servicios.salas.salir()
            assertTrue("la tarjeta se cierra en los cuatro", espera("fin de la llamada en los cuatro", 10, paso = { for (e in todos) e.engine.processRetryTick() }) {
                todos.all { tarjetas(it, gid).singleOrNull()?.terminada == true }
            })
            metrica("tarjeta.duracion_segundos", todos.map { "${it.nombre}:${tarjetas(it, gid).single().segundos}" })

            // 11. El de la 2.31.0: ni le sonó, ni vio nada, ni se rompió; y sigue recibiendo.
            if (viejo != null && buzon != null) {
                val eventos = File(buzon, "viejo-eventos.txt")
                ana.engine.sendGroupText(gid, "seguimos por texto")
                assertTrue(
                    "la 2.31.0 sigue recibiendo los mensajes del grupo",
                    espera("el texto siguiente en la 2.31.0", 15, paso = { ana.engine.retryNow(viejo) }) {
                        eventos.isFile && eventos.readLines().any { it.contains("texto=seguimos por texto") }
                    },
                )
                assertTrue(
                    "todo lo que se le mandó está confirmado: nada reintentando",
                    espera("la cola hacia la 2.31.0 se vacía", 10, paso = { ana.engine.retryNow(viejo) }) { ana.almacen.storage.salientesEnCola(viejo).isEmpty() },
                )
                val lineas = eventos.readLines()
                metrica("viejo.eventos", lineas.size)
                assertTrue("la 2.31.0 no ha dado ningún error", lineas.none { it.contains("ERROR") })
                val pintados = lineas.filter { it.startsWith("mensaje ") }
                // Lo que pinta son textos del grupo y nada de la llamada. Cuántos saludos le han llegado ya
                // depende de con cuántos miembros tiene sesión todavía (pasada corta del 26-11: le faltaba
                // el de Bruno; en la de diez minutos tenía los cuatro): no se exige el número.
                metrica("viejo.pintados", pintados.size)
                assertTrue("la 2.31.0 pinta algo que no es un texto del grupo: $pintados", pintados.all { it.contains("texto=hola, soy") || it.contains("texto=seguimos por texto") })
                assertTrue(pintados.size in 2..5)
                File(buzon, "viejo-eventos.txt").copyTo(File(informe, "miembro-2.31.0-eventos.txt"), overwrite = true)
            }
            metrica("resultado", "OK")
        } finally {
            File(informe, "metricas.txt").writeText(metricas.toString())
            File(informe, "muestras.csv").writeText(muestras.toString())
            if (buzon != null) runCatching { File(buzon, "fin").writeText("fin") }
            for (e in todos) runCatching { e.servicios.salas.salir() }
            for (e in todos) runCatching { e.servicios.close() }
            raiz.deleteRecursively()
        }
    }

    private fun hex(s: String): ByteArray = ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(16).toByte() }
}

internal val TONOS_SALA = listOf(310.0, 530.0, 790.0, 1130.0)

/** Amplitud de cada tono: tres a la vez no llegan al limitador de la mezcla. */
internal const val AMPLITUD_TONO = 7_000.0

/** A partir de aquí, en un segundo de mezcla, ese tono «se oye». */
internal const val UMBRAL_TONO = 1_200.0

/** Micro: un tono con el Opus de la app. Altavoz: la mezcla, analizada tono a tono. */
internal class MediosTono(val hz: Double) : MediosLlamada {
    @Volatile private var vivo = false
    @Volatile private var silenciado = false

    /** Por cada tono ajeno: segundos en los que se oyó, y segundos escuchados. */
    val oidos = ConcurrentHashMap<Double, AtomicInteger>()
    val segundos = AtomicInteger()
    val arranques = AtomicInteger()

    /** Las veces que se ha abierto el «micro»: quien solo escucha se queda en cero. */
    val arranquesConMicro = AtomicInteger()
    private val vuelta = AtomicInteger()

    override fun empezar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarTrama: () -> ByteArray?) = error("una sala no usa empezar()")

    override fun empezarMezcla(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarPcm: () -> ShortArray): Boolean {
        arranquesConMicro.incrementAndGet()
        arrancar(true, alTrama, sacarPcm)
        return true
    }

    /** Un oyente: el altavoz, igual; el micro no se abre y no sale ninguna trama. */
    override fun empezarEscucha(sacarPcm: () -> ShortArray): Boolean {
        arrancar(false, {}, sacarPcm)
        return true
    }

    private fun arrancar(conMicro: Boolean, alTrama: (ByteArray) -> Unit, sacarPcm: () -> ShortArray) {
        // Cada arranque, sus hilos: los de antes se acaban aunque este empiece antes de que se enteren.
        val mia = vuelta.incrementAndGet()
        vivo = true
        arranques.incrementAndGet()
        if (conMicro) thread(name = "sala-tono-micro", isDaemon = true) {
            val cod = OpusEncoder(16_000, 1, OpusApplication.OPUS_APPLICATION_VOIP).apply {
                setBitrate(12_000); setUseVBR(false); setUseDTX(false); setSignalType(OpusSignal.OPUS_SIGNAL_VOICE)
            }
            val trama = ShortArray(320)
            val salida = ByteArray(256)
            var t = 0L
            val inicio = System.nanoTime()
            var n = 0L
            while (vivo && vuelta.get() == mia) {
                for (i in trama.indices) {
                    trama[i] = if (silenciado) 0 else (sin(2 * PI * hz * t / 16_000.0) * AMPLITUD_TONO).toInt().toShort()
                    t++
                }
                val largo = cod.encode(trama, 0, trama.size, salida, 0, salida.size)
                if (largo > 0) alTrama(salida.copyOf(largo))
                n++
                val espera = (inicio + n * 20_000_000L - System.nanoTime()) / 1_000_000L
                if (espera > 0) Thread.sleep(espera)
            }
        }
        thread(name = "sala-tono-altavoz", isDaemon = true) {
            val ventana = ShortArray(16_000)
            var llenas = 0
            val inicio = System.nanoTime()
            var n = 0L
            while (vivo && vuelta.get() == mia) {
                val pcm = sacarPcm()
                System.arraycopy(pcm, 0, ventana, llenas, minOf(320, pcm.size))
                llenas += 320
                if (llenas >= ventana.size) {
                    llenas = 0
                    segundos.incrementAndGet()
                    for (f in TONOS_SALA) if (f != hz && amplitud(ventana, f) >= UMBRAL_TONO) oidos.getOrPut(f) { AtomicInteger() }.incrementAndGet()
                }
                n++
                val espera = (inicio + n * 20_000_000L - System.nanoTime()) / 1_000_000L
                if (espera > 0) Thread.sleep(espera)
            }
        }
    }

    /** Goertzel: la amplitud de [f] en una ventana de un segundo. */
    private fun amplitud(x: ShortArray, f: Double): Double {
        val w = 2 * PI * f / 16_000.0
        val c = 2 * cos(w)
        var s1 = 0.0
        var s2 = 0.0
        for (v in x) {
            val s0 = v + c * s1 - s2
            s2 = s1
            s1 = s0
        }
        return 2 * sqrt(s1 * s1 + s2 * s2 - c * s1 * s2) / x.size
    }

    override fun descodificador(): DescodificadorVoz = MediosLlamadaJvm().descodificador()
    override fun silenciar(si: Boolean) { silenciado = si }
    override fun distorsion(si: Boolean) {}
    override fun parar() {
        vivo = false
        vuelta.incrementAndGet()
    }
}
