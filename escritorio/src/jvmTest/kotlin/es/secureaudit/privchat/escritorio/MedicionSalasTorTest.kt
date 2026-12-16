package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.llamada.CifradoLlamada
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.p2pmsg.transport.TorTransport
import es.secureaudit.p2pmsg.transport.TransporteLlamadas
import es.secureaudit.privchat.llamada.BuferVoz
import es.secureaudit.privchat.llamada.EncuadreVideo
import es.secureaudit.privchat.llamada.GestorLlamadas
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.LockSupport
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/**
 * **Fase 0 de docs/diseno-llamadas-grupo-y-directos.md** (§17, pendiente O143):
 * repetir las medidas del §3 —hechas con el prototipo en Rust de
 * `pruebas/grupo-tor`— **con el transporte de producción**: [TorTransport], su
 * [TransporteLlamadas] y, debajo, `arti-jni/src/llamada.rs`, más el cifrado de
 * las llamadas ([CifradoLlamada]) y el búfer de la app ([BuferVoz]). Es una
 * prueba de diagnóstico: no entra en ninguna versión y no toca producción.
 *
 * Un proceso por papel, como en el prototipo, para que **el aparato que se
 * mide vaya solo en su proceso** con su arti, su estado y sus guardias:
 *
 *  - `anfitrion`: el aparato que se mide. Un solo [TorTransport] y un enlace
 *    con cada par.
 *  - `pares`: los otros K, repartidos entre G [TorTransport] dentro de otro
 *    proceso (cada uno con sus guardias).
 *
 * La llamada 1:1 de control son otros dos procesos con el mismo programa
 * (`pares=1`). Los lanza `pruebas/salas-jvm/pasada.sh`, que explica las claves.
 *
 * **Lo que el transporte de hoy permite, y lo que no.** `llamada.rs` admite
 * `MAX_CAMINOS` = 4 caminos por llamada y difunde a todos los confirmados: un
 * onion de llamada vale para **un** par. Así que aquí cada par lleva **su
 * propio onion de llamada** (lo publica el anfitrión, o el par con
 * `--publica pares`). El onion de sala único por persona del §5.4 del diseño
 * exige cambiar producción y **no se ha hecho**: es la diferencia principal
 * con las pasadas del prototipo, que usaban un solo onion para todos.
 *
 * Por cada enlace se hace lo mismo que `GestorLlamadas`: quien publica espera;
 * quien conecta abre dos caminos aislados, saluda por cada uno con un `HOLA`
 * cifrado y lo confirma; quien publica confirma un camino cuando por él llega
 * algo que autentica. La clave sale de `CifradoLlamada.derivar` con un secreto
 * y dos X25519 efímeros; lo único que no es de producción es **por dónde viaja
 * esa materia**: aquí por un fichero de la carpeta de coordinación, en la app
 * por el ratchet (la señalización no es lo que se mide).
 *
 * La voz es la de la app: un mensaje de [GestorLlamadas.TAM_AUDIO] bytes cada
 * 240 ms, cifrado por enlace (426 B, 430 con el prefijo de longitud), por
 * todos los caminos confirmados. Dentro, en lugar de Opus, van la hora de
 * envío, el origen y el número de mensaje. El vídeo, si se pide, un mensaje de
 * [EncuadreVideo.TAM] bytes cada 100 ms por un solo camino.
 *
 * Escribe `eventos.csv` con el mismo formato que el prototipo, para que sus
 * analizadores valgan tal cual: `t_local_us,evento,par,camino,tipo,origen,seq,
 * t_remoto_us,bytes`. Diferencias que hay que saber al leerlo:
 *
 *  - `DESCARTE`: `llamadaEnviar` devolvió falso con algún camino confirmado,
 *    es decir, **ninguno** aceptó el mensaje. El prototipo contaba cada cola
 *    llena; producción no dice cuál de los dos caminos tiró.
 *  - `CAIDO_camino`: producción avisa de que un camino murió, no de por qué.
 *  - `CONECTADO`: `seq` son los ms desde que se pidió conectar; `bytes`, los
 *    ms desde la última caída de un camino de ese enlace (o desde conectar).
 *    Los intentos fallidos solo salen en el registro de arti (stderr).
 *  - `camino` es un hueco lógico (0, 1…): el menor libre cuando el camino
 *    nace, para que un camino rehecho ocupe el sitio del que murió.
 *  - `BUFER` (al acabar): lo que el [BuferVoz] de la app habría hecho con esa
 *    voz. `origen` = objetivo en ms, `seq` = tramas reproducidas,
 *    `t_remoto_us` = ocultadas, `bytes` = tardías. `OBJETIVO`, lo mismo cada
 *    5 s, acumulado (para separar el arranque del régimen).
 *
 * No corre sola. Con `java` a pelo (así la lanza el guion, porque Gradle no
 * deja dos veces la misma tarea a la vez):
 *
 * ```
 * gradlew :escritorio:jvmTestClasses :escritorio:imprimirClasspathPruebas
 * java -cp "$(cat escritorio/build/classpath-pruebas.txt)" -Djava.library.path=nativo/linux-x86_64 \
 *   es.secureaudit.privchat.escritorio.MedicionSalasTor --rol anfitrion --pares 7 …
 * ```
 */
class MedicionSalasTorTest {
    @Test
    fun unPapelDeUnaPasada() {
        val args = System.getenv("PRIVCHAT_SALAS_ARGS")
        assumeTrue("solo con PRIVCHAT_SALAS_ARGS (ver pruebas/salas-jvm/pasada.sh)", !args.isNullOrBlank())
        check(MedicionSalasTor.correr(args!!.trim().split(Regex("\\s+"))) == 0) { "la pasada no terminó bien" }
    }
}

object MedicionSalasTor {

    private const val VOZ = 1
    private const val VIDEO = 2
    private const val TODOS = 65535
    private const val PERIODO_VOZ_US = GestorLlamadas.TRAMAS_POR_MENSAJE * BuferVoz.TRAMA_MS * 1000L
    private const val PERIODO_VIDEO_US = EncuadreVideo.PERIODO_MS * 1000L

    @JvmStatic
    fun main(args: Array<String>) {
        exitProcess(correr(args.toList()))
    }

    private fun micros(): Long {
        val i = Instant.now()
        return i.epochSecond * 1_000_000 + i.nano / 1000
    }

    private fun dormirHasta(us: Long) {
        while (true) {
            val falta = us - micros()
            if (falta <= 0) return
            LockSupport.parkNanos(minOf(falta, 200_000L) * 1000)
        }
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun deHex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    private class Opciones(args: List<String>) {
        private val m = HashMap<String, String>().also { m ->
            var i = 0
            while (i < args.size) {
                m[args[i].removePrefix("--")] = args.getOrElse(i + 1) { "" }
                i += 2
            }
        }
        private fun n(k: String, d: Long) = m[k]?.toLongOrNull() ?: d
        val rol = m["rol"] ?: error("--rol anfitrion|pares")
        val estado = File(m["estado"] ?: error("--estado DIR"))
        val salida = File(m["salida"] ?: error("--salida DIR"))
        val coord = File(m["coord"] ?: error("--coord DIR"))
        val inicioUs = n("inicio", 0) * 1_000_000
        val duracionS = n("duracion", 180)
        val pares = n("pares", 1).toInt().coerceAtLeast(1)
        val instancias = n("instancias", 1).toInt().coerceAtLeast(1)
        val caminos = n("caminos", 2).toInt().coerceIn(1, 2)
        val vozBaja = n("voz-baja", 1) == 1L
        val videoBaja = n("video-baja", 0) == 1L
        val vozSube = n("voz-sube", 1) == 1L
        val videoSube = n("video-sube", 0) == 1L
        /** Quién publica el onion de cada enlace: el anfitrión (por defecto) o el par. */
        val publicaAnfitrion = (m["publica"] ?: "anfitrion") != "pares"
        val filtro = m["log"] ?: ""
        val esAnfitrion = rol == "anfitrion"
    }

    /** `eventos.csv`, con el formato del prototipo. */
    private class Apuntes(dir: File) {
        private val w: BufferedWriter
        init {
            dir.mkdirs()
            w = BufferedWriter(FileWriter(File(dir, "eventos.csv")), 1 shl 16)
            w.write("t_local_us,evento,par,camino,tipo,origen,seq,t_remoto_us,bytes\n")
        }
        @Synchronized
        fun anota(evento: String, par: Int, camino: Int, tipo: Int, origen: Int, seq: Long, tRemoto: Long, bytes: Long) {
            w.write("${micros()},$evento,$par,$camino,$tipo,$origen,$seq,$tRemoto,$bytes\n")
        }
        fun suceso(evento: String, par: Int, camino: Int, valor: Long) {
            anota(evento, par, camino, 0, 0, 0, 0, valor)
            volcar()
        }
        @Synchronized
        fun volcar() = w.flush()
    }

    /** Un enlace: este extremo de la «llamada» con un par. */
    private class Enlace(val par: Int, val tor: TorTransport, val publica: Boolean) {
        @Volatile var llamada = 0L
        @Volatile var canal: CifradoLlamada.Canal? = null
        @Volatile var autenticado = false
        @Volatile var conectarUs = 0L
        @Volatile var ultimaCaidaUs = 0L
        @Volatile var intentos = 0
        val abiertos: MutableSet<Int> = ConcurrentHashMap.newKeySet()
        val confirmados: MutableSet<Int> = ConcurrentHashMap.newKeySet()
        /** Número de camino de `llamada.rs` → hueco lógico (0, 1…). Solo lo toca el lector. */
        val huecos = HashMap<Int, Int>()
        /** Contador del cifrado → lo que llevaba, para apuntar la copia que llega por el otro camino. */
        val vistos = object : LinkedHashMap<Long, LongArray>() {
            override fun removeEldestEntry(e: MutableMap.MutableEntry<Long, LongArray>) = size > 4096
        }
        val bufer = BuferVoz(GestorLlamadas.TRAMAS_POR_MENSAJE * BuferVoz.TRAMA_MS)
        // Lo que quien publica guarda hasta que llega la respuesta.
        var secreto: ByteArray? = null
        var efimera: CryptoPrimitives.X25519KeyPair? = null
        var id: ByteArray? = null
        var onion: String? = null
    }

    private fun escribirAtomico(f: File, texto: String) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(texto)
        Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    /** El mensaje de voz de la app (`GestorLlamadas.codificarAudio`), con la hora dentro de la primera trama. */
    private fun audio(k: Long, origen: Int, tUs: Long): ByteArray {
        val b = ByteBuffer.allocate(GestorLlamadas.TAM_AUDIO)
        b.putInt((k * GestorLlamadas.TRAMAS_POR_MENSAJE).toInt())
        b.put(GestorLlamadas.TRAMAS_POR_MENSAJE.toByte())
        // Doce tramas de 30 B: lo que ocupa Opus a 12 kbit/s CBR en 20 ms.
        for (i in 0 until GestorLlamadas.TRAMAS_POR_MENSAJE) {
            b.put(30)
            val p = b.position()
            if (i == 0) {
                b.putLong(tUs)
                b.putShort(origen.toShort())
                b.putInt(k.toInt())
            }
            b.position(p + 30)
        }
        return b.array()
    }

    private fun video(k: Long, origen: Int, tUs: Long): ByteArray {
        val b = ByteBuffer.allocate(EncuadreVideo.TAM)
        b.putLong(tUs)
        b.putShort(origen.toShort())
        b.putInt(k.toInt())
        return b.array()
    }

    private fun arrancarTor(estado: File, filtro: String): TorTransport {
        val tor = TorTransport(
            stateDir = File(estado, "state"),
            cacheDir = File(estado, "cache"),
            onionKeyVault = File(estado, "hsid.bin"),
            contentKey = ByteArray(32) { 3 },
            logFilter = filtro,
        )
        estado.mkdirs()
        val t0 = System.currentTimeMillis()
        val e = tor.start()
        check(e is TorStatus.Online) { "Tor no arrancó en $estado: $e" }
        System.err.println("[salas] Tor listo en ${(System.currentTimeMillis() - t0) / 1000.0} s ($estado)")
        return tor
    }

    fun correr(args: List<String>): Int {
        val op = Opciones(args)
        es.secureaudit.p2pmsg.Registro.sumidero = es.secureaudit.p2pmsg.SumideroConsola(es.secureaudit.p2pmsg.Registro.Nivel.AVISO)
        val reg = Apuntes(op.salida)
        reg.suceso("ARRANQUE", 0, 0, 0)
        op.coord.mkdirs()
        val volcador = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "salas-volcar").apply { isDaemon = true } }
        volcador.scheduleAtFixedRate({ reg.volcar() }, 1, 1, TimeUnit.SECONDS)

        // 1. Tor: uno si soy el aparato que se mide; G, en paralelo, si soy los pares.
        val nTor = if (op.esAnfitrion) 1 else op.instancias
        val tores = arrayOfNulls<TorTransport>(nTor)
        val hilos = (0 until nTor).map { i ->
            thread(name = "salas-tor-$i") {
                tores[i] = runCatching { arrancarTor(if (op.esAnfitrion) op.estado else File(op.estado, "i$i"), op.filtro) }
                    .onFailure { System.err.println("[salas] $it") }.getOrNull()
            }
        }
        hilos.forEach { it.join() }
        val vivos = tores.filterNotNull()
        if (vivos.isEmpty()) {
            reg.suceso("SIN_TOR", 0, 0, 0)
            return 2
        }
        reg.suceso("TOR_LISTO", 0, 0, vivos.size.toLong())

        // 2. Los enlaces. El lado que publica deja la oferta; el que conecta, la respuesta.
        val yoPublico = op.esAnfitrion == op.publicaAnfitrion
        val enlaces = (0 until op.pares).map { p -> Enlace(p, vivos[p % vivos.size], yoPublico) }
        val finUs = op.inicioUs + op.duracionS * 1_000_000
        val cerrando = java.util.concurrent.atomic.AtomicBoolean(false)

        fun hueco(e: Enlace, camino: Int): Int = e.huecos.getOrPut(camino) {
            val usados = e.huecos.values.toSet()
            (0..255).first { it !in usados }
        }

        fun saludar(e: Enlace, camino: Int) {
            val canal = e.canal ?: return
            e.tor.llamadaEnviar(e.llamada, camino, canal.cifrar(GestorLlamadas.HOLA, ByteArray(0)))
            e.tor.llamadaConfirmar(e.llamada, camino)
            e.confirmados.add(camino)
        }

        fun derivarSiHayRespuesta(e: Enlace) {
            val f = File(op.coord, "respuesta-${e.par}.txt")
            if (!f.isFile) return
            val eb = deHex(f.readText().trim())
            val ef = e.efimera ?: return
            val claves = CifradoLlamada.derivar(
                e.secreto!!, CryptoPrimitives.x25519Agree(ef.jcaPrivate, eb), e.id!!, e.onion!!,
                ef.publicKey, eb, soyQuienLlama = true,
            )
            e.canal = CifradoLlamada.Canal(claves)
            e.secreto?.fill(0)
            e.secreto = null
            e.efimera = null
        }

        fun atender(e: Enlace, camino: Int, mensaje: ByteArray) {
            val canal = e.canal ?: return
            var contador = 0L
            for (i in 1..8) contador = (contador shl 8) or (mensaje[i].toLong() and 0xff)
            val trama = canal.descifrar(mensaje)
            if (trama == null) {
                // La misma voz por el otro camino (o basura): si ya se descifró
                // su contador, se apunta cuándo llegó por este.
                val v = e.vistos[contador] ?: return
                if (camino in e.confirmados) reg.anota("RX", e.par, hueco(e, camino), v[0].toInt(), v[1].toInt(), v[2], v[3], mensaje.size + 4L)
                return
            }
            e.autenticado = true
            if (e.confirmados.add(camino) && e.publica) {
                // Quien publica da por bueno un camino cuando algo autentica por él, y contesta.
                e.tor.llamadaConfirmar(e.llamada, camino)
                e.tor.llamadaEnviar(e.llamada, camino, canal.cifrar(GestorLlamadas.HOLA, ByteArray(0)))
                reg.suceso("ENLACE", e.par, hueco(e, camino), 0)
            }
            when (trama.tipo) {
                GestorLlamadas.AUDIO -> {
                    val c = trama.claro
                    if (c.size != GestorLlamadas.TAM_AUDIO) return
                    val b = ByteBuffer.wrap(c)
                    val seq0 = b.int.toLong() and 0xffffffffL
                    b.position(6)
                    val t = b.long
                    val origen = b.short.toInt() and 0xffff
                    val k = b.int.toLong() and 0xffffffffL
                    reg.anota("RX", e.par, hueco(e, camino), VOZ, origen, k, t, mensaje.size + 4L)
                    e.vistos[contador] = longArrayOf(VOZ.toLong(), origen.toLong(), k, t)
                    val lote = List(GestorLlamadas.TRAMAS_POR_MENSAJE) { i -> c.copyOfRange(6 + i * 31, 6 + i * 31 + 30) }
                    e.bufer.meter(seq0, lote)
                }
                GestorLlamadas.VIDEO -> {
                    val b = ByteBuffer.wrap(trama.claro)
                    val t = b.long
                    val origen = b.short.toInt() and 0xffff
                    val k = b.int.toLong() and 0xffffffffL
                    reg.anota("RX", e.par, hueco(e, camino), VIDEO, origen, k, t, mensaje.size + 4L)
                }
                else -> {}
            }
        }

        fun lector(e: Enlace) {
            while (!cerrando.get()) {
                if (e.publica && e.canal == null) runCatching { derivarSiHayRespuesta(e) }
                val ev = e.tor.llamadaRecibir(e.llamada, 1000) ?: continue
                if (ev.size < 2) continue
                val camino = ev[1].toInt() and 0xff
                when (ev[0]) {
                    TransporteLlamadas.EVENTO_CAMINO_NUEVO -> {
                        e.abiertos.add(camino)
                        if (e.publica) {
                            reg.suceso("FLUJO_ENTRANTE", e.par, hueco(e, camino), 0)
                        } else {
                            val ahora = micros()
                            val desde = maxOf(e.conectarUs, e.ultimaCaidaUs)
                            reg.anota("CONECTADO", e.par, hueco(e, camino), 0, e.intentos++, (ahora - e.conectarUs) / 1000, 0, (ahora - desde) / 1000)
                            saludar(e, camino)
                            reg.suceso("ENLACE", e.par, hueco(e, camino), 0)
                        }
                    }
                    TransporteLlamadas.EVENTO_CAMINO_CAIDO -> {
                        e.abiertos.remove(camino)
                        e.confirmados.remove(camino)
                        e.ultimaCaidaUs = micros()
                        reg.suceso("CAIDO_camino", e.par, e.huecos.remove(camino) ?: 255, 0)
                    }
                    TransporteLlamadas.EVENTO_MENSAJE -> if (ev.size > 2 + CifradoLlamada.CABECERA) atender(e, camino, ev.copyOfRange(2, ev.size))
                }
            }
        }

        fun publicar(e: Enlace): Boolean {
            val semilla = CryptoPrimitives.randomBytes(32)
            val pub = e.tor.llamadaPublicar(semilla)
            semilla.fill(0)
            if (pub == null) {
                reg.suceso("PUBLICAR_FALLIDO", e.par, 0, 0)
                return false
            }
            val ef = CryptoPrimitives.generateX25519()
            e.llamada = pub.first
            e.onion = pub.second
            e.efimera = ef
            e.secreto = CryptoPrimitives.randomBytes(32)
            e.id = CryptoPrimitives.randomBytes(16)
            reg.suceso("ONION_LANZADO", e.par, 0, 0)
            escribirAtomico(File(op.coord, "oferta-${e.par}.txt"), "${pub.second} ${hex(e.id!!)} ${hex(e.secreto!!)} ${hex(ef.publicKey)}\n")
            return true
        }

        fun conectar(e: Enlace): Boolean {
            val f = File(op.coord, "oferta-${e.par}.txt")
            while (!f.isFile) {
                if (cerrando.get() || micros() > finUs) return false
                Thread.sleep(200)
            }
            val (onion, id, secreto, ea) = f.readText().trim().split(" ")
            val ef = CryptoPrimitives.generateX25519()
            val claves = CifradoLlamada.derivar(
                deHex(secreto), CryptoPrimitives.x25519Agree(ef.jcaPrivate, deHex(ea)), deHex(id), onion,
                deHex(ea), ef.publicKey, soyQuienLlama = false,
            )
            e.canal = CifradoLlamada.Canal(claves)
            e.conectarUs = micros()
            val t = e.tor.llamadaConectar(onion, op.caminos)
            if (t == null) {
                reg.suceso("CONECTAR_FALLIDO", e.par, 0, 0)
                return false
            }
            e.llamada = t
            escribirAtomico(File(op.coord, "respuesta-${e.par}.txt"), hex(ef.publicKey) + "\n")
            return true
        }

        val lectores = ArrayList<Thread>()
        // Publicar K onions va en serie dentro de cada Tor (cada `llamadaPublicar`
        // bloquea poco: lanza el servicio y vuelve); conectar, cada enlace en su hilo.
        for (e in enlaces) {
            lectores += thread(name = "salas-enlace-${e.par}", isDaemon = true) {
                val ok = runCatching { if (yoPublico) publicar(e) else conectar(e) }
                    .onFailure { System.err.println("[salas] enlace ${e.par}: $it") }.getOrDefault(false)
                if (ok) lector(e)
            }
            if (yoPublico) Thread.sleep(50)
        }

        // El saludo de quien conecta se repite cada segundo hasta que algo del
        // otro autentica, como `GestorLlamadas.bucleCadencia` (el primero puede
        // llegar antes de que el otro tenga la clave).
        val saludos = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "salas-saludos").apply { isDaemon = true } }
        if (!yoPublico) {
            saludos.scheduleAtFixedRate({
                for (e in enlaces) if (!e.autenticado && e.llamada != 0L) for (c in e.abiertos.toList()) runCatching { saludar(e, c) }
            }, 1, 1, TimeUnit.SECONDS)
        }

        // 3. Los flujos, de `inicio` a `inicio + duracion`.
        fun vivosAhora() = enlaces.count { it.confirmados.isNotEmpty() }

        fun productor(destinos: List<Enlace>, quien: Int, origen: Int, desfaseUs: Long, tipo: Int) {
            val periodo = if (tipo == VOZ) PERIODO_VOZ_US else PERIODO_VIDEO_US
            val camino = if (tipo == VOZ) TransporteLlamadas.TODOS else TransporteLlamadas.UNO_VIDEO
            val bytes = (if (tipo == VOZ) GestorLlamadas.TAM_AUDIO else EncuadreVideo.TAM) + CifradoLlamada.CABECERA + CifradoLlamada.TAG + 4L
            var k = 0L
            while (!cerrando.get()) {
                val cuando = op.inicioUs + desfaseUs + k * periodo
                if (cuando > finUs) break
                dormirHasta(cuando)
                val t = micros()
                val claro = if (tipo == VOZ) audio(k, origen, t) else video(k, origen, t)
                reg.anota("TX", quien, 0, tipo, origen, k, t, bytes)
                for (e in destinos) {
                    val canal = e.canal
                    if (canal == null || e.llamada == 0L || e.confirmados.isEmpty()) continue
                    // Cada enlace, su clave: una cifra por par y por mensaje, como haría la sala.
                    val tipoApp = if (tipo == VOZ) GestorLlamadas.AUDIO else GestorLlamadas.VIDEO
                    if (!e.tor.llamadaEnviar(e.llamada, camino, canal.cifrar(tipoApp, claro))) {
                        reg.anota("DESCARTE", e.par, 0, tipo, origen, k, t, 0)
                    }
                }
                k++
            }
        }

        val productores = ArrayList<Thread>()
        if (op.esAnfitrion) {
            if (op.vozBaja) productores += thread(name = "salas-voz") { productor(enlaces, TODOS, 0, 0, VOZ) }
            if (op.videoBaja) productores += thread(name = "salas-video") { productor(enlaces, TODOS, 0, 0, VIDEO) }
        } else {
            val azar = java.util.Random()
            for (e in enlaces) {
                // Cada par produce con su desfase: no todos en el mismo instante.
                if (op.vozSube) productores += thread(name = "salas-voz-${e.par}") { productor(listOf(e), e.par, e.par, azar.nextInt(240_000).toLong(), VOZ) }
                if (op.videoSube) productores += thread(name = "salas-video-${e.par}") { productor(listOf(e), e.par, e.par, azar.nextInt(100_000).toLong(), VIDEO) }
            }
        }

        // El altavoz de la app: una trama cada 20 ms de cada búfer, hasta el final del flujo.
        val altavoz = thread(name = "salas-altavoz", isDaemon = true) {
            var proximo = op.inicioUs
            var ultimoObjetivo = 0L
            while (!cerrando.get() && proximo < finUs) {
                dormirHasta(proximo)
                for (e in enlaces) e.bufer.sacar()
                if (proximo - ultimoObjetivo >= 5_000_000) {
                    ultimoObjetivo = proximo
                    // Con los contadores acumulados: así se puede separar el arranque del régimen.
                    for (e in enlaces) {
                        val b = e.bufer
                        if (b.reproducidas + b.ocultadas > 0) reg.anota("OBJETIVO", e.par, 0, VOZ, b.objetivoMs, b.reproducidas, b.ocultadas, b.tardias)
                    }
                }
                proximo += BuferVoz.TRAMA_MS * 1000L
            }
            for (e in enlaces) {
                val b = e.bufer
                if (b.reproducidas + b.ocultadas > 0) reg.anota("BUFER", e.par, 0, VOZ, b.objetivoMs, b.reproducidas, b.ocultadas, b.tardias)
            }
            reg.volcar()
        }

        dormirHasta(op.inicioUs)
        reg.suceso("INICIO", 0, 0, vivosAhora().toLong())
        dormirHasta(finUs)
        productores.forEach { it.join(5_000) }
        altavoz.join(2_000)
        reg.suceso("FIN", 0, 0, vivosAhora().toLong())
        // Que llegue lo que esté en vuelo. Los pares aguantan un poco más que el
        // anfitrión, como en el prototipo.
        Thread.sleep(if (op.esAnfitrion) 6_000 else 9_000)
        cerrando.set(true)
        for (e in enlaces) if (e.llamada != 0L) runCatching { e.tor.llamadaCerrar(e.llamada) }
        reg.suceso("SALIDA", 0, 0, 0)
        saludos.shutdownNow()
        volcador.shutdownNow()
        // Parar arti puede tardar; el guion mata lo que quede. Con plazo.
        val parada = thread(isDaemon = true) { for (t in vivos) runCatching { t.stop() } }
        parada.join(8_000)
        System.err.println("[salas] fin")
        return 0
    }
}
