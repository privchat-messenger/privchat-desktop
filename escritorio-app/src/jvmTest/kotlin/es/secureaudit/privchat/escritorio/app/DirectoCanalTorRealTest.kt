package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.p2pmsg.protocol.DirectoCanal
import es.secureaudit.p2pmsg.storage.AlmacenJdbc
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.p2pmsg.transport.TorTransport
import es.secureaudit.p2pmsg.transport.TransporteCanales
import es.secureaudit.privchat.chat.Canales
import es.secureaudit.privchat.chat.DirectosCanal
import es.secureaudit.privchat.chat.EmpezarDirectoCanal
import es.secureaudit.privchat.chat.EstadoDirectoCanal
import es.secureaudit.privchat.chat.FaseVerDirecto
import es.secureaudit.privchat.chat.FinDirectoCanal
import es.secureaudit.privchat.chat.VerDirectoCanal
import es.secureaudit.privchat.escritorio.H264Nativo
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.llamada.DescodificadorVoz
import es.secureaudit.privchat.llamada.EncuadreVideo
import es.secureaudit.privchat.llamada.MediosLlamada
import es.secureaudit.privchat.llamada.MediosVideoSala
import es.secureaudit.privchat.llamada.MezclaSala
import es.secureaudit.privchat.llamada.TurnoDeVoz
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
 * **Un directo de canal real por Tor: un emisor y dieciséis lectores**
 * (docs/diseno-llamadas-grupo-y-directos.md §9 y §17, fila F5). Diecisiete
 * instancias en un PC, cada una con su arti: el emisor con su canal y el motor
 * de directos de la app; cada lector con su suscripción y el suyo. El
 * transporte, el servicio onion del canal, el del directo, las firmas, el
 * cifrado y `PCDV`/`PCDS` son los de producción.
 *
 * Lo que no hay es micrófono ni altavoz: el «micro» da tramas del tamaño de
 * las de Opus (30 B, una cada 20 ms) con su número de serie, y el «altavoz» de
 * cada lector apunta qué trama suena cada 20 ms. Así se sabe, trama a trama,
 * qué oyó cada uno. Se apunta además lo que tarda en llegar cada segmento.
 *
 * Durante el directo: el canal sigue sirviendo sondeos por su onion (se
 * publica un texto y los lectores lo recogen), y a un lector alguien le
 * cambia un byte de un segmento en el camino: lo rechaza y sigue.
 *
 * ```
 * PRIVCHAT_DIRECTO_CANAL_TOR=1 gradlew :escritorio-app:jvmTest --tests "*DirectoCanalTorRealTest*"
 * ```
 * `PRIVCHAT_DIRECTO_CANAL_LECTORES` (16) y `PRIVCHAT_DIRECTO_CANAL_MINUTOS` (3).
 *
 * **Con vídeo** (fase 7, §9.9): `PRIVCHAT_DIRECTO_CANAL_VIDEO=1`. El emisor
 * lleva una «cámara» que dibuja barras que avanzan y, **cada dos segundos, un
 * destello** (un fotograma entero en blanco), codificada con el H.264 de la
 * app; cada lector descodifica con el de la app.
 * De cada fotograma se sabe cuál es (por la huella de sus bytes), con qué
 * trama de voz salió del codificador y con cuál se pinta: eso da el **paso**
 * de la imagen con la voz. Y de cada destello, además, cuándo se dibujó y
 * cuándo aparece ya descodificado frente a cuándo suena la voz de ese
 * instante: eso es el **desfase de verdad**, con el codificador y el
 * descodificador dentro.
 */
class DirectoCanalTorRealTest {

    private class Medios : MediosLlamada {
        @Volatile var vivo = false
        val emitidas = AtomicLong()
        val oidas = CopyOnWriteArrayList<Int>()

        /** A qué hora sonó cada trama (para medir el desfase de la imagen), y la última que ha sonado. */
        val horas = java.util.concurrent.ConcurrentHashMap<Int, Long>()

        /** En quien emite: a qué hora salió del micro cada trama (para medir el retraso de punta a punta). */
        val salioA = java.util.concurrent.ConcurrentHashMap<Int, Long>()
        @Volatile var ultimaOida = -1

        /** Cuándo sonó la primera trama, y cuántos periodos de 20 ms hubo silencio después. */
        @Volatile var primeraMs = 0L
        val silenciosTrasEmpezar = AtomicInteger()
        private val vuelta = AtomicInteger()

        override fun empezar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarTrama: () -> ByteArray?) = error("el directo de canal usa empezarMezcla")

        override fun empezarMezcla(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarPcm: () -> ShortArray): Boolean {
            val mia = vuelta.incrementAndGet()
            vivo = true
            thread(name = "directo-micro", isDaemon = true) {
                val inicio = System.nanoTime()
                var n = 0L
                while (vivo && vuelta.get() == mia) {
                    val serie = emitidas.getAndIncrement().toInt()
                    salioA[serie] = System.currentTimeMillis()
                    alTrama(ByteArray(30).also { it[0] = (serie shr 24).toByte(); it[1] = (serie shr 16).toByte(); it[2] = (serie shr 8).toByte(); it[3] = serie.toByte() })
                    n++
                    // Cincuenta por segundo, sin acumular retraso.
                    val espera = (inicio + n * 20_000_000L - System.nanoTime()) / 1_000_000L
                    if (espera > 0) Thread.sleep(espera)
                }
            }
            return true
        }

        override fun empezarEscucha(sacarPcm: () -> ShortArray): Boolean {
            val mia = vuelta.incrementAndGet()
            vivo = true
            thread(name = "directo-altavoz", isDaemon = true) {
                val inicio = System.nanoTime()
                var n = 0L
                while (vivo && vuelta.get() == mia) {
                    val pcm = sacarPcm()
                    if (pcm[2].toInt() == 7) {
                        if (primeraMs == 0L) primeraMs = System.currentTimeMillis()
                        val serie = (pcm[0].toInt() and 0xffff shl 16) or (pcm[1].toInt() and 0xffff)
                        oidas.add(serie)
                        horas[serie] = System.currentTimeMillis()
                        ultimaOida = serie
                    } else if (primeraMs != 0L) {
                        silenciosTrasEmpezar.incrementAndGet()
                    }
                    n++
                    val espera = (inicio + n * 20_000_000L - System.nanoTime()) / 1_000_000L
                    if (espera > 0) Thread.sleep(espera)
                }
            }
            return true
        }

        override fun descodificador() = object : DescodificadorVoz {
            override fun descodificar(trama: ByteArray?): ShortArray {
                val pcm = ShortArray(MezclaSala.MUESTRAS)
                if (trama != null) {
                    pcm[0] = (((trama[0].toInt() and 0xff) shl 8) or (trama[1].toInt() and 0xff)).toShort()
                    pcm[1] = (((trama[2].toInt() and 0xff) shl 8) or (trama[3].toInt() and 0xff)).toShort()
                    pcm[2] = 7
                }
                return pcm
            }
        }

        override fun silenciar(si: Boolean) {}
        override fun distorsion(si: Boolean) {}
        override fun parar() {
            vivo = false
            vuelta.incrementAndGet()
        }
    }

    /** Lo que el emisor sabe de cada fotograma que saca: se comparte con los lectores (misma máquina) para saber cuál pinta cada uno. */
    private class Emitidos {
        /** [salida]: su número; [entrada]: el fotograma dibujado del que sale; [tramaAlSalir]: la voz que iba cuando salió del codificador. */
        class Info(val salida: Int, val entrada: Int, val clave: Boolean, val tramaAlSalir: Int, val bytes: Int)

        val porHuella = java.util.concurrent.ConcurrentHashMap<Long, Info>()

        /** Fotogramas distintos que salieron con la misma huella que otro anterior: tiene que ser cero para fiarse de la cuenta. */
        val huellasRepetidas = AtomicInteger()

        /** De cada fotograma dibujado: la trama de voz que iba en ese instante. */
        val tramaAlDibujar = java.util.concurrent.ConcurrentHashMap<Int, Int>()
        val salidas = AtomicInteger()
        val clavesPedidas = AtomicInteger()
        val bytes = AtomicLong()

        fun huella(datos: ByteArray): Long = java.util.zip.CRC32().also { it.update(datos) }.value xor (datos.size.toLong() shl 32)
    }

    /**
     * Cámara (en el emisor) y pantalla (en cada lector) con el H.264 de la app y sin webcam. La cámara: barras que
     * avanzan y, cada [CADA] fotogramas, un **destello**. La pantalla descodifica de verdad y apunta: qué fotograma
     * es, con qué trama de voz se pinta, y si es un destello, cuánto se adelanta o se atrasa respecto a la voz.
     */
    private class VideoMedido(private val medios: Medios, private val emitidos: Emitidos) : MediosVideoSala {
        companion object {
            const val ANCHO = 320
            const val ALTO = 240
            const val CADA = 30
            const val DESTELLO_EN = 15
        }

        class Pintado(val salida: Int, val tramaAlSalir: Int, val tramaAlPintar: Int)

        @Volatile private var camaraViva = false
        @Volatile private var forzarClave = false
        private val vuelta = AtomicInteger()
        val pintados = CopyOnWriteArrayList<Pintado>()
        val imagenes = AtomicInteger()

        /** ms de la imagen respecto a la voz, por destello visto: positivo = la imagen llega tarde. */
        val desfases = CopyOnWriteArrayList<Long>()
        @Volatile var primeraImagenMs = 0L
        val sinHuella = AtomicInteger()
        private var dec = 0L
        private var ultimoDestello = -1

        fun reiniciar() {
            pintados.clear()
            imagenes.set(0)
            desfases.clear()
            primeraImagenMs = 0L
        }

        override fun empezarCamara(alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
            check(H264Nativo.puedeCodificar) { "sin codificador H.264" }
            camaraViva = true
            val mia = vuelta.incrementAndGet()
            thread(name = "directo-camara", isDaemon = true) {
                val cod = H264Nativo.codificadorCrear(ANCHO, ALTO, 15, 140_000)
                if (cod == 0L) {
                    camaraViva = false
                    return@thread
                }
                val nv12 = ByteArray(ANCHO * ALTO * 3 / 2)
                val inicio = System.nanoTime()
                var n = 0
                try {
                    while (camaraViva && vuelta.get() == mia) {
                        dibujar(nv12, n)
                        emitidos.tramaAlDibujar[n] = medios.emitidas.get().toInt()
                        val clave = forzarClave
                        forzarClave = false
                        H264Nativo.codificar(cod, nv12, clave)?.let { r ->
                            if (r.size > 1) {
                                val datos = r.copyOfRange(1, r.size)
                                val esClave = r[0].toInt() != 0
                                if (emitidos.porHuella.put(emitidos.huella(datos), Emitidos.Info(emitidos.salidas.getAndIncrement(), n, esClave, medios.emitidas.get().toInt(), datos.size)) != null) {
                                    emitidos.huellasRepetidas.incrementAndGet()
                                }
                                emitidos.bytes.addAndGet(datos.size.toLong())
                                alFotograma(datos, esClave, 0)
                            }
                        }
                        n++
                        val espera = (inicio + n * 66_666_667L - System.nanoTime()) / 1_000_000L
                        if (espera > 0) Thread.sleep(espera)
                    }
                } finally {
                    H264Nativo.cerrar(cod)
                }
            }
        }

        private fun dibujar(nv12: ByteArray, n: Int) {
            val destello = n % CADA == DESTELLO_EN
            val paso = n * 4
            val cx = (n * 6) % (ANCHO - 60)
            for (y in 0 until ALTO) for (x in 0 until ANCHO) {
                val enCuadrado = x in cx until cx + 60 && y in 90 until 150
                nv12[y * ANCHO + x] = (if (destello) 235 else if (enCuadrado) 200 else if ((x + y + paso) % 64 < 32) 110 else 50).toByte()
            }
            // Su número, dibujado en 24 cuadros abajo: sin él dos destellos (todo blanco) salen del codificador con los
            // mismos bytes, y a un fotograma se le conoce aquí por la huella de sus bytes.
            for (b in 0 until 24) {
                val v = (if ((n shr b) and 1 == 1) 235 else 16).toByte()
                for (y in ALTO - 12 until ALTO - 4) for (x in 8 + b * 12 until 8 + b * 12 + 10) nv12[y * ANCHO + x] = v
            }
            for (i in ANCHO * ALTO until nv12.size) nv12[i] = 128.toByte()
        }

        override fun pedirClave() {
            emitidos.clavesPedidas.incrementAndGet()
            forzarClave = true
        }

        override fun pararCamara() {
            camaraViva = false
            vuelta.incrementAndGet()
        }

        @Synchronized
        override fun pintar(peerId: String, f: EncuadreVideo.Fotograma): Boolean {
            val tramaAlPintar = medios.ultimaOida
            val info = emitidos.porHuella[emitidos.huella(f.datos)]
            if (info == null) sinHuella.incrementAndGet() else pintados.add(Pintado(info.salida, info.tramaAlSalir, tramaAlPintar))
            if (dec == 0L) {
                if (!f.clave) return true
                dec = H264Nativo.decodificadorCrear()
                if (dec == 0L) return false
            }
            val r = H264Nativo.decodificar(dec, f.datos) ?: return true
            if (r.size < 8 + ANCHO * ALTO * 4) return true
            val ahora = System.currentTimeMillis()
            imagenes.incrementAndGet()
            if (primeraImagenMs == 0L) primeraImagenMs = ahora
            // ¿Es un destello? El brillo medio de una rejilla de puntos.
            var suma = 0L
            var puntos = 0
            var y = 8
            while (y < ALTO) {
                var x = 8
                while (x < ANCHO) {
                    val i = 8 + (y * ANCHO + x) * 4
                    suma += ((r[i].toInt() and 0xff) + (r[i + 1].toInt() and 0xff) + (r[i + 2].toInt() and 0xff)) / 3
                    puntos++
                    x += 16
                }
                y += 16
            }
            if (info != null && suma / puntos > 190) {
                // El destello dibujado del que sale esta imagen: el último que no pasa de su fotograma de entrada.
                val destello = info.entrada - ((info.entrada - DESTELLO_EN) % CADA + CADA) % CADA
                if (destello != ultimoDestello) {
                    ultimoDestello = destello
                    val suVoz = emitidos.tramaAlDibujar[destello]
                    val sonoA = suVoz?.let { medios.horas[it] }
                    // Si esa trama aún no ha sonado, la imagen va adelantada: lo que falta, a 20 ms por trama.
                    if (sonoA != null) desfases.add(ahora - sonoA)
                    else if (suVoz != null && tramaAlPintar >= 0) desfases.add(-(suVoz - tramaAlPintar) * 20L)
                }
            }
            return true
        }

        @Synchronized
        override fun soltar(peerId: String) {
            if (dec != 0L) H264Nativo.cerrar(dec)
            dec = 0L
        }

        override fun parar() {
            pararCamara()
            soltar("")
        }
    }

    /** El transporte de canales de producción, apuntando lo que tarda cada petición de directo y, si se le pide, manipulando una respuesta. */
    private class Cronometrado(private val tor: TorTransport) : TransporteCanales {
        /** (estado de la respuesta o -1 si no llegó, ms). */
        val peticiones = CopyOnWriteArrayList<Pair<Int, Long>>()

        /** Cada petición de directo, cruda: `pase;n;t0;t3;estado;bytes;n_recibido` (estado -1 = sin respuesta). */
        val crudas = CopyOnWriteArrayList<String>()

        /** (cuándo llegó, qué segmento): cada respuesta con segmento, en el orden en que llegan. */
        val llegadas = CopyOnWriteArrayList<Pair<Long, Int>>()
        val sondeos = CopyOnWriteArrayList<Long>()

        /** El segmento al que hay que cambiarle un byte (cada vez que pase), o -1. */
        @Volatile var manipular = -1
        val manipuladas = AtomicInteger()

        override fun addChannelService(seed: ByteArray): String? = tor.addChannelService(seed)
        override fun removeChannelService(onion: String): Boolean = tor.removeChannelService(onion)

        /** Otro circuito (O286), a la nativa como lo hace la app: (ms, si entró) de cada uno. */
        val circuitos = CopyOnWriteArrayList<Pair<Long, Boolean>>()

        override fun otroCircuito(onion: String): Boolean {
            val t = System.currentTimeMillis()
            return tor.otroCircuito(onion).also { circuitos.add((System.currentTimeMillis() - t) to it) }
        }

        override fun channelFetch(onion: String, request: ByteArray): ByteArray? {
            val t = System.currentTimeMillis()
            val r = tor.channelFetch(onion, request)
            val ms = System.currentTimeMillis() - t
            if (DirectoCanal.decodePeticion(request) == null) {
                sondeos.add(if (r == null) -1 else ms)
                return r
            }
            val resp = r?.let { DirectoCanal.decodeRespuesta(it) }
            peticiones.add((resp?.estado?.toInt() ?: -1) to ms)
            DirectoCanal.decodePeticion(request)?.let { p ->
                crudas.add("${p.pase.joinToString("") { "%02x".format(it) }};${p.n};$t;${t + ms};${resp?.estado?.toInt() ?: -1};${r?.size ?: 0};${resp?.n ?: -9}")
            }
            if (resp != null && resp.estado == DirectoCanal.ESTADO_SEGMENTO) llegadas.add(System.currentTimeMillis() to resp.n)
            if (r != null && resp != null && resp.estado == DirectoCanal.ESTADO_SEGMENTO && resp.n == manipular) {
                manipuladas.incrementAndGet()
                return r.copyOf().also { it[300] = (it[300].toInt() xor 0x01).toByte() }
            }
            return r
        }
    }

    private class Nodo(val nombre: String, raiz: File, raizTor: File, emitidos: Emitidos? = null) {
        val dir = File(raiz, nombre).apply { mkdirs() }

        /** El estado y la caché de Tor: con `PRIVCHAT_DIRECTO_CANAL_RAIZ`, los de la ronda anterior (plazos de arti ya aprendidos). */
        private val dirTor = File(raizTor, nombre).apply { mkdirs() }
        val tor = TorTransport(
            stateDir = File(dirTor, "tor_state"), cacheDir = File(dirTor, "tor_cache"),
            onionKeyVault = File(dir, "tor_hsid.bin"), contentKey = ByteArray(32) { 3 },
            // El registro interno de arti (apagado en la app): para ver qué hace su cliente de servicios onion si a alguien se le corta.
            logFilter = System.getenv("PRIVCHAT_DIRECTO_CANAL_LOG_ARTI").orEmpty(),
        )
        val transporte = Cronometrado(tor)
        val storage = SecureStorage(AlmacenJdbc.abrir(File(dir, "privchat.db").absolutePath, "clave-de-prueba".toCharArray()))
        val medios = Medios()
        val canales = Canales(File(dir, "canales"), storage, transporte, ByteArray(32) { 1 }).also { tor.manejadorCanales = it::servir }
        /** Con vídeo: la cámara (en el emisor) y la pantalla (en cada lector), medidas. */
        val video: VideoMedido? = emitidos?.let { VideoMedido(medios, it) }
        // El margen con que empieza a sonar un directo con vídeo (O284): el de producción, o el que diga
        // `PRIVCHAT_DIRECTO_CANAL_MARGEN_MILESIMAS` (1000 = un segmento; 1500 = segmento y medio), para medir los dos seguidos.
        val plazos = System.getenv("PRIVCHAT_DIRECTO_CANAL_MARGEN_MILESIMAS")?.toIntOrNull()?.let { DirectosCanal.Plazos(margenVideoMilesimas = it) } ?: DirectosCanal.Plazos()
        val directos = DirectosCanal(canales, File(dir, "directos"), transporte, { medios }, TurnoDeVoz(), plazos = plazos, mediosVideo = { video }).also { canales.directos = it }

        /** Cada cambio de estado, con su hora: para contar las veces que el búfer se quedó vacío. */
        val fases = CopyOnWriteArrayList<Pair<Long, FaseVerDirecto>>()

        fun viendo() = directos.estado.value as? EstadoDirectoCanal.Viendo
        fun fin() = (directos.estado.value as? EstadoDirectoCanal.Libre)?.fin
        fun registros(canalId: String) = canales.state.value.suscrito(canalId)?.posts?.mapNotNull { DirectosCanal.registroDe(it) } ?: emptyList()

        fun cerrar() {
            runCatching { directos.cerrar() }
            runCatching { tor.stop() }
            runCatching { storage.close() }
        }
    }

    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private val metricas = StringBuilder()
    private lateinit var informe: File

    private fun paso(linea: String) {
        println(">>> $linea")
        runCatching { File(informe, "pasos.txt").appendText("[t=${s()} s] $linea\n") }
    }

    private fun metrica(clave: String, valor: Any) {
        paso("METRICA $clave = $valor")
        metricas.appendLine("$clave = $valor")
    }

    private fun espera(que: String, segundos: Long, cada: Long = 5_000, empujar: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimo = 0L
        while (System.currentTimeMillis() - inicio < segundos * 1000) {
            if (runCatching(condicion).getOrDefault(false)) {
                paso("OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que")
                return true
            }
            if (System.currentTimeMillis() - ultimo > cada) {
                runCatching(empujar)
                ultimo = System.currentTimeMillis()
            }
            Thread.sleep(250)
        }
        paso("TIEMPO AGOTADO ($segundos s): $que")
        return runCatching(condicion).getOrDefault(false)
    }

    private fun pct(l: List<Long>, p: Double) = if (l.isEmpty()) -1 else l.sorted()[minOf(l.size - 1, (p * l.size).toInt())]

    @Test
    fun unDirectoDeVozADieciseisLectoresPorTor() {
        assumeTrue("solo con PRIVCHAT_DIRECTO_CANAL_TOR=1", System.getenv("PRIVCHAT_DIRECTO_CANAL_TOR") == "1")
        // (Los dos cambian si algún lector no llega a leer el canal: la medida sigue con los que sí.)
        var cuantos = System.getenv("PRIVCHAT_DIRECTO_CANAL_LECTORES")?.toIntOrNull() ?: 16
        val minutos = System.getenv("PRIVCHAT_DIRECTO_CANAL_MINUTOS")?.toDoubleOrNull() ?: 3.0
        val conVideo = System.getenv("PRIVCHAT_DIRECTO_CANAL_VIDEO") == "1"
        val emitidos = if (conVideo) Emitidos() else null
        val segundosSeg = if (conVideo) DirectoCanal.SEGUNDOS_VIDEO else DirectoCanal.SEGUNDOS_VOZ
        val tramasSeg = DirectoCanal.tramasDe(segundosSeg)
        if (conVideo) assertTrue("hace falta el H.264 del sistema", H264Nativo.puedeCodificar && H264Nativo.puedeVer)
        informe = File("build/directo-canal-tor").apply { deleteRecursively(); mkdirs() }
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val registro = File(informe, "registro-nucleo.txt")
        val anterior = Registro.sumidero
        Registro.sumidero = object : Registro.Sumidero {
            override fun escribir(nivel: Registro.Nivel, tag: String, mensaje: String, error: Throwable?) {
                if (nivel.ordinal < Registro.Nivel.AVISO.ordinal && tag != "DirectosCanal") return
                val l = "[t=${s()} s] ${nivel.name.first()} $tag: $mensaje" + (error?.let { " (${it::class.simpleName}: ${it.message})" } ?: "")
                synchronized(registro) { runCatching { registro.appendText(l + "\n") } }
            }
        }
        val raiz = Files.createTempDirectory("privchat-directo-canal-tor").toFile()
        // Un cliente de Tor recién creado es el peor caso de arti (plazos sin aprender: O224). Con esta carpeta el estado
        // y la caché de Tor de cada nodo se guardan de una ronda a la siguiente, como en un aparato que lleva días instalado.
        val raizTor = System.getenv("PRIVCHAT_DIRECTO_CANAL_RAIZ")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } } ?: raiz
        val estadoPrevio = raizTor != raiz && File(raizTor, "emisor/tor_state").exists()
        val faltas = ArrayList<String>()
        val emisor = Nodo("emisor", raiz, raizTor, emitidos)
        // En la frontera de quien emite: cuántas peticiones de directo le llegan, y a cuántas no contesta.
        val llegaronAlEmisor = AtomicInteger()
        val sinContestarPorElEmisor = AtomicInteger()
        // Y de cada una: `pase;n;t1;t2;estado;bytes;n_respondido;en_curso_al_llegar` (cuándo le llega y cuándo la devuelve).
        val enElEmisor = CopyOnWriteArrayList<String>()
        val enCurso = AtomicInteger()
        emisor.tor.manejadorCanales = { onion, peticion ->
            val p = DirectoCanal.decodePeticion(peticion)
            val t1 = System.currentTimeMillis()
            val habia = if (p != null) enCurso.getAndIncrement() else 0
            val r = emisor.canales.servir(onion, peticion)
            if (p != null) {
                val t2 = System.currentTimeMillis()
                enCurso.decrementAndGet()
                llegaronAlEmisor.incrementAndGet()
                if (r == null) sinContestarPorElEmisor.incrementAndGet()
                val resp = r?.let { DirectoCanal.decodeRespuesta(it) }
                enElEmisor.add("${p.pase.joinToString("") { "%02x".format(it) }};${p.n};$t1;$t2;${resp?.estado?.toInt() ?: -1};${r?.size ?: 0};${resp?.n ?: -9};$habia")
            }
            r
        }
        var lectores = (1..cuantos).map { Nodo("lector%02d".format(it), raiz, raizTor, emitidos) }
        val todos = listOf(emisor) + lectores
        val muestras = StringBuilder("t_s;lector;fase;segmento;tramas_oidas;rechazados\n")
        try {
            // 1. Tor en los diecisiete.
            val arranques = todos.map { n -> thread { runCatching { n.tor.start() } } }
            arranques.forEach { it.join() }
            assertTrue("Tor en línea en todos", espera("Tor en los ${todos.size}", 900) { todos.all { it.tor.status.value is TorStatus.Online } })
            metrica("tor.todos_en_linea.segundos", s())
            metrica("tor.estado_de_una_ronda_anterior", estadoPrevio)
            metrica("directo.con_video", conVideo)

            // 2. El canal, y los lectores suscritos y al día.
            val canalId = emisor.canales.crearCanal("Directo de prueba", "Fase 5")
            emisor.canales.publicar(canalId, "bienvenidos")
            val invitacion = Canal.encodeInvitacion(emisor.canales.invitacionDe(canalId)!!)
            // Lectores en otra máquina ([lectoresAparteDeUnDirectoPorTor]): se les deja la invitación en la carpeta común.
            val aparte = System.getenv("PRIVCHAT_DIRECTO_CANAL_APARTE")?.takeIf { it.isNotBlank() && System.getenv("PRIVCHAT_DIRECTO_CANAL_APARTE_LECTOR") != "1" }
                ?.let { File(it).apply { mkdirs() } }
            var deFuera = 0
            if (aparte != null) File(aparte, "invitacion.txt").writeText(invitacion)
            val onionCanal = emisor.canales.state.value.propio(canalId)!!.onion!!
            val tSuscribir = System.currentTimeMillis()
            for (l in lectores) l.canales.suscribirse(invitacion)
            val alDia = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
            val hilosSondeo = lectores.map { l ->
                thread {
                    val fin = System.currentTimeMillis() + 6 * 60_000
                    while (System.currentTimeMillis() < fin && l.nombre !in alDia) {
                        if (runCatching { l.canales.sondear(canalId) }.getOrDefault(-1) >= 0 && l.canales.state.value.suscrito(canalId)?.posts?.isNotEmpty() == true) alDia.add(l.nombre)
                        else Thread.sleep(3_000)
                    }
                }
            }
            hilosSondeo.forEach { it.join() }
            // Leer el canal es el camino publicado, no el del directo. A quien en seis minutos no lo ha leído (su encuentro
            // con el onion del canal no se completa: O224) se le apunta y se le deja fuera; el directo se mide con los demás.
            if (alDia.size != cuantos) {
                val fuera = lectores.filter { it.nombre !in alDia }
                faltas.add("${fuera.size} de $cuantos lectores no llegan a leer el canal en 6 min: ${fuera.joinToString { it.nombre }}")
                metrica("canal.lectores_que_no_llegan_a_leerlo", "${fuera.size} de $cuantos")
                assertTrue("casi todos leen el canal (${alDia.size} de $cuantos)", alDia.size >= cuantos * 3 / 4)
                lectores = lectores.filter { it.nombre in alDia }
                cuantos = lectores.size
                metrica("directo.lectores_con_los_que_se_mide", cuantos)
            }
            metrica("canal.los_lectores_al_dia.segundos", (System.currentTimeMillis() - tSuscribir) / 1000.0)

            if (aparte != null) {
                // Los de la otra máquina, suscritos y al día antes de empezar: así entran a la vez que los de aquí.
                espera("los lectores de la otra máquina están suscritos", 1200) { File(aparte, "listos.txt").length() > 0 }
                deFuera = runCatching { File(aparte, "listos.txt").readText().trim().substringBefore(' ').toInt() }.getOrDefault(0)
                metrica("aparte.lectores_suscritos_en_la_otra_maquina", deFuera)
            }

            // 3. Empieza el directo (se guarda).
            val tEmpieza = System.currentTimeMillis()
            assertEquals(EmpezarDirectoCanal.HECHO, emisor.directos.empezar(canalId, true, "🔴 Directo. Hace falta una versión más nueva de PrivChat para verlo.", conVideo))
            assertTrue("el directo arranca", espera("el emisor emite", 300) { (emisor.directos.estado.value as? EstadoDirectoCanal.Emitiendo)?.preparando == false })
            metrica("directo.onion_publicado_y_registro.segundos", (System.currentTimeMillis() - tEmpieza) / 1000.0)

            // 4. Los lectores lo ven en su sondeo de siempre y entran, todos a la vez.
            val vistos = java.util.concurrent.ConcurrentHashMap<String, DirectoCanal.Registro>()
            lectores.map { l ->
                thread {
                    // No todos en el mismo instante: 50 sondeos a la vez topan con las 32 peticiones en curso del onion del canal.
                    Thread.sleep((Math.random() * 6_000).toLong())
                    val fin = System.currentTimeMillis() + 5 * 60_000
                    while (System.currentTimeMillis() < fin && !vistos.containsKey(l.nombre)) {
                        runCatching { l.canales.sondear(canalId) }
                        l.registros(canalId).lastOrNull()?.let { vistos[l.nombre] = it } ?: Thread.sleep(2_000)
                    }
                }
            }.forEach { it.join() }
            if (vistos.size != cuantos) {
                val fuera = lectores.filter { !vistos.containsKey(it.nombre) }
                faltas.add("${fuera.size} de $cuantos lectores no ven el registro del directo en 5 min: ${fuera.joinToString { it.nombre }}")
                metrica("canal.lectores_que_no_ven_el_registro", "${fuera.size} de $cuantos")
                assertTrue("casi todos ven el registro del directo (${vistos.size} de $cuantos)", vistos.size >= cuantos * 3 / 4)
                lectores = lectores.filter { vistos.containsKey(it.nombre) }
                cuantos = lectores.size
                metrica("directo.lectores_con_los_que_se_mide", cuantos)
            }
            val r = vistos.values.first()
            assertTrue("el directo va por otro onion", r.onion != onionCanal)
            assertEquals("el registro dice si lleva vídeo", conVideo, r.conVideo)
            assertEquals(segundosSeg, r.segundosPorSegmento)
            val tEntran = System.currentTimeMillis()
            for (l in lectores) {
                l.directos.estado.let { flujo ->
                    thread(isDaemon = true) {
                        var ultima: FaseVerDirecto? = null
                        while (true) {
                            val f = (flujo.value as? EstadoDirectoCanal.Viendo)?.fase
                            if (f != null && f != ultima) {
                                l.fases.add(System.currentTimeMillis() to f)
                                ultima = f
                            }
                            Thread.sleep(50)
                        }
                    }
                }
                assertEquals(VerDirectoCanal.HECHO, l.directos.entrar(canalId, vistos.getValue(l.nombre)))
            }
            // A quien no le suena en dos minutos y medio se le apunta aparte y la medida sigue con los demás: en un
            // cliente recién creado, un encuentro de arti que no se completa espera 490 s (O224), y no es de este código.
            val sonando = espera("los $cuantos suenan", 150) { lectores.all { it.medios.primeraMs != 0L } }
            val colgados = lectores.filter { it.medios.primeraMs == 0L }
            for (l in colgados) paso("SIN SONAR a los 150 s · ${l.nombre}: ${l.directos.estado.value} · peticiones ${l.transporte.peticiones.groupingBy { it.first }.eachCount()}")
            if (!sonando) faltas.add("a los 150 s de entrar no les suena a ${colgados.size} de $cuantos: ${colgados.joinToString { it.nombre }}")
            assertTrue("a casi todos les suena", colgados.size <= cuantos / 4)
            val hastaSonar = lectores.filter { it.medios.primeraMs != 0L }.map { (it.medios.primeraMs - tEntran) / 1000.0 }.sorted()
            metrica("entrar.les_suena_en_150_s", "${hastaSonar.size} de $cuantos")
            metrica("entrar.segundos_hasta_sonar.mediana", hastaSonar[hastaSonar.size / 2])
            metrica("entrar.segundos_hasta_sonar.peor", hastaSonar.last())

            // 5. A un lector le manipulan un segmento en el camino (dos más allá del que tenga ahora).
            val tocado = lectores.first { it.medios.primeraMs != 0L }
            val malo = (tocado.viendo()?.segmento ?: 0) + 3
            tocado.transporte.manipular = malo

            // 6. El directo, `minutos`. Cada 5 s una muestra; a mitad, el canal publica un texto y los lectores lo recogen por su onion de siempre.
            val tMedida = System.currentTimeMillis()
            val finMedida = tMedida + (minutos * 60_000).toLong()
            var publicado = false
            var sondeosOk = 0
            // A quien se le corta a mitad: cuándo, y si al volver a pulsar «Entrar» (una vez) le vuelve a sonar.
            val cortes = java.util.concurrent.ConcurrentHashMap<String, Long>()
            val vueltas = java.util.concurrent.ConcurrentHashMap<String, String>()
            // Fase 6, las reacciones: dos tandas. Lo que se manda de cada una de las cuatro, para compararlo con lo que suma quien emite.
            val mandadas = IntArray(4)
            var tanda = 0
            val segundosHastaSumarse = java.util.concurrent.ConcurrentHashMap<Int, Double>()
            fun cuentasDelEmisor() = (emisor.directos.estado.value as? EstadoDirectoCanal.Emitiendo)?.reacciones
            fun vigilar(n: Int) {
                val total = mandadas.sum()
                val desde = System.currentTimeMillis()
                thread(isDaemon = true) {
                    while (System.currentTimeMillis() < desde + 120_000 && (cuentasDelEmisor()?.sum() ?: 0) < total) Thread.sleep(200)
                    if ((cuentasDelEmisor()?.sum() ?: 0) >= total) segundosHastaSumarse[n] = (System.currentTimeMillis() - desde) / 1000.0
                }
            }
            while (System.currentTimeMillis() < finMedida) {
                Thread.sleep(5_000)
                val t = (System.currentTimeMillis() - tMedida) / 1000
                if (tanda == 0 && t >= 20) {
                    // Tanda 1: la mitad de los lectores, una cada uno, repartidas entre las cuatro.
                    tanda = 1
                    for ((i, l) in lectores.withIndex()) if (i % 2 == 0) {
                        val cual = (i / 2) % 4 + 1
                        if (l.directos.reaccionar(cual)) mandadas[cual - 1]++
                    }
                    paso("REACCIONES tanda 1: mandadas ${mandadas.toList()}")
                    vigilar(1)
                } else if (tanda == 1 && t >= 75) {
                    // Tanda 2: otros cuatro mandan la primera; uno de la tanda 1 repite; y la persona impaciente pulsa cuatro veces (cuenta una).
                    tanda = 2
                    for ((i, l) in lectores.withIndex()) if (i % 4 == 1 && l.directos.reaccionar(1)) mandadas[0]++
                    if (lectores[0].directos.reaccionar(3)) mandadas[2]++
                    val impaciente = lectores[lectores.size - 1]
                    var alguna = false
                    repeat(4) { if (impaciente.directos.reaccionar(2)) alguna = true }
                    if (alguna) mandadas[1]++
                    paso("REACCIONES tanda 2: mandadas ${mandadas.toList()} (la persona impaciente pulsó cuatro veces: cuenta una)")
                    vigilar(2)
                }
                for (l in lectores) {
                    // (Quien no llegó a recibir nada de su onion sale con SIN_RESPUESTA desde el 28-11: para el banco es lo mismo, vuelve a entrar.)
                    if ((l.fin() == FinDirectoCanal.CORTADO || l.fin() == FinDirectoCanal.SIN_RESPUESTA) && !cortes.containsKey(l.nombre)) {
                        cortes[l.nombre] = System.currentTimeMillis()
                        val oidasAntes = l.medios.oidas.size
                        paso("CORTADO · ${l.nombre} a los ${(System.currentTimeMillis() - tEntran) / 1000} s de entrar, con $oidasAntes tramas oídas; vuelve a pulsar «Entrar»")
                        l.directos.olvidarFin()
                        val otra = l.directos.entrar(canalId, vistos.getValue(l.nombre))
                        thread(isDaemon = true) {
                            val desde = System.currentTimeMillis()
                            while (System.currentTimeMillis() < finMedida + 170_000 && l.medios.oidas.size == oidasAntes && l.viendo() != null) Thread.sleep(500)
                            val como = if (l.medios.oidas.size > oidasAntes) "le vuelve a sonar a los ${(System.currentTimeMillis() - desde) / 1000} s" else "no le vuelve a sonar (${l.directos.estado.value})"
                            vueltas[l.nombre] = "entrar otra vez = $otra; $como"
                            paso("VUELTA · ${l.nombre}: ${vueltas[l.nombre]}")
                        }
                    }
                }
                for (l in lectores) {
                    val v = l.viendo()
                    muestras.append("$t;${l.nombre};${v?.fase ?: l.directos.estado.value::class.simpleName};${v?.segmento ?: -1};${l.medios.oidas.size};${v?.rechazados ?: 0}\n")
                }
                if (!publicado && System.currentTimeMillis() - tMedida > minutos * 30_000) {
                    publicado = true
                    emisor.canales.publicar(canalId, "sigo publicando mientras emito")
                    val hilos = lectores.map { l -> thread { if (runCatching { l.canales.sondear(canalId) }.getOrDefault(-1) >= 1) synchronized(this) { sondeosOk++ } } }
                    hilos.forEach { it.join() }
                    paso("SONDEO durante el directo: $sondeosOk de $cuantos recogen la publicación nueva por el onion del canal")
                }
            }
            // 6 bis. Las reacciones: quien emite ha sumado justo lo que se mandó, y cada lector que sigue mirando ve esas mismas cuentas.
            val cuadran = espera("las cuentas de reacciones son las mismas en quien emite y en quien mira", 90) {
                val e = cuentasDelEmisor()
                e == mandadas.toList() && lectores.filter { it.viendo() != null }.all { it.viendo()?.reacciones == e && it.viendo()?.pendiente == 0 }
            }
            val cuentasEmisor = cuentasDelEmisor()
            val mirandoAun = lectores.filter { it.viendo() != null }
            val iguales = mirandoAun.count { it.viendo()?.reacciones == cuentasEmisor }
            metrica("reacciones.mandadas", mandadas.toList())
            metrica("reacciones.sumadas_por_quien_emite", cuentasEmisor ?: "?")
            metrica("reacciones.lectores_que_ven_las_mismas_cuentas", "$iguales de ${mirandoAun.size}")
            metrica("reacciones.pendientes_sin_salir", mirandoAun.count { (it.viendo()?.pendiente ?: 0) != 0 })
            metrica("reacciones.tanda1.segundos_hasta_sumarse_todas", segundosHastaSumarse[1] ?: "no en 120 s")
            metrica("reacciones.tanda2.segundos_hasta_sumarse_todas", segundosHastaSumarse[2] ?: "no en 120 s")
            if (mandadas.sum() == 0) faltas.add("no se pudo mandar ninguna reacción")
            if (!cuadran) {
                for (l in mirandoAun) if (l.viendo()?.reacciones != cuentasEmisor || l.viendo()?.pendiente != 0) paso("REACCIONES · ${l.nombre}: ve ${l.viendo()?.reacciones}, pendiente ${l.viendo()?.pendiente}")
                faltas.add("las reacciones no cuadran: mandadas ${mandadas.toList()}, quien emite suma $cuentasEmisor, y las ven igual $iguales de ${mirandoAun.size}")
            }

            val emitiendo = emisor.directos.estado.value as EstadoDirectoCanal.Emitiendo
            metrica("emisor.mirando_al_final", emitiendo.mirando)
            metrica("emisor.max_mirando", emitiendo.maxMirando)
            metrica("emisor.segmentos", emitiendo.segmentos)
            metrica("canal.sondeo_durante_el_directo", "$sondeosOk de $cuantos")

            // 7. Termina. A todos se les dice, tras oír lo que tenían en el búfer.
            val emitidasAlTerminar = emisor.medios.emitidas.get().toInt()
            val fotogramasAlTerminar = emitidos?.salidas?.get() ?: 0
            val tTermina = System.currentTimeMillis()
            emisor.directos.terminar()
            val terminados = espera("a los $cuantos se les dice que ha terminado", 180) { lectores.all { it.fin() == FinDirectoCanal.TERMINADO } }
            for (l in lectores) if (l.fin() != FinDirectoCanal.TERMINADO) paso("SIN TERMINAR · ${l.nombre}: ${l.directos.estado.value}")
            // Los que se quedaron colgados al entrar: si llegaron a sonar, y cuándo.
            for (l in colgados) {
                val cuando = if (l.medios.primeraMs == 0L) "no llegó a sonar" else "le sonó a los ${(l.medios.primeraMs - tEntran) / 1000} s de entrar"
                metricas.appendLine("colgado.${l.nombre} = $cuando; fin=${l.fin()}; peticiones (estado:ms; -1 = sin respuesta) = " + l.transporte.peticiones.joinToString(" ") { "${it.first}:${it.second}" })
            }
            metrica("entrar.colgados_que_acabaron_sonando", "${colgados.count { it.medios.primeraMs != 0L }} de ${colgados.size}")
            metrica("cortados_a_mitad", "${cortes.size} de $cuantos")
            for ((nombre, cuando) in cortes) metricas.appendLine("cortado.$nombre = a los ${(cuando - tEntran) / 1000} s de entrar; ${vueltas[nombre] ?: "sin resultado de la vuelta"}")
            if (cortes.isNotEmpty()) faltas.add("a ${cortes.size} de $cuantos se les cortó a mitad: ${cortes.keys.sorted().joinToString()}")

            // Lo que oyó cada uno: de la primera trama que le sonó a la última emitida.
            var peor = 100.0
            var totalOidas = 0L
            var totalEsperadas = 0L
            var conHuecos = 0
            for (l in lectores) {
                val oidas = l.medios.oidas.toList()
                if (oidas.isEmpty()) {
                    metricas.appendLine("lector.${l.nombre} = no llegó a sonar, fin=${l.fin()}")
                    continue
                }
                val primera = oidas.first()
                val esperadas = (emitidasAlTerminar - primera).coerceAtLeast(1)
                val distintas = oidas.toSet().size
                val enOrden = oidas.zipWithNext().all { (a, b) -> b > a }
                val pc = 100.0 * distintas / esperadas
                peor = minOf(peor, pc)
                totalOidas += distintas
                totalEsperadas += esperadas
                val recargas = l.fases.count { it.second == FaseVerDirecto.CARGANDO } - 1
                if (recargas > 0 || l.medios.silenciosTrasEmpezar.get() > 50) conHuecos++
                metricas.appendLine("lector.${l.nombre} = oyó $distintas de $esperadas tramas (${"%.1f".format(pc)} %), en orden=$enOrden, " +
                    "veces que se le vació el búfer=${recargas.coerceAtLeast(0)}, silencio tras empezar=${l.medios.silenciosTrasEmpezar.get() * 20} ms, " +
                    "rechazados=${l.viendo()?.rechazados ?: l.transporte.manipuladas.get()}, fin=${l.fin()}")
                metricas.appendLine("llegadas.${l.nombre} (ms desde que entró: cuándo sonó; después segmento:cuándo llegó) = ${l.medios.primeraMs - tEntran} " +
                    l.transporte.llegadas.joinToString(" ") { "${it.second}:${it.first - tEntran}" })
                if (!enOrden) faltas.add("${l.nombre} no oye las tramas en orden y sin repetir")
                if (l.fin() != FinDirectoCanal.TERMINADO || recargas > 0) {
                    metricas.appendLine("peticiones.${l.nombre} (estado:ms; -1 = sin respuesta) = " + l.transporte.peticiones.joinToString(" ") { "${it.first}:${it.second}" })
                }
            }
            metrica("oido.total_por_ciento", "%.2f".format(100.0 * totalOidas / totalEsperadas))
            // El retraso de punta a punta: de que una trama sale del micro de quien emite a que le suena a cada lector.
            val retrasos = ArrayList<Long>()
            val alEmpezar = ArrayList<Long>()
            for (l in lectores) {
                val suyos = l.medios.horas.entries.filter { it.key % 250 == 0 }.mapNotNull { (serie, hora) -> emisor.medios.salioA[serie]?.let { hora - it } }
                retrasos += suyos
                l.medios.oidas.firstOrNull()?.let { s -> emisor.medios.salioA[s]?.let { sale -> l.medios.horas[s]?.let { alEmpezar += it - sale } } }
            }
            metrica("retraso.punta_a_punta.muestras", retrasos.size)
            metrica("retraso.punta_a_punta.ms.mediana", pct(retrasos, 0.5))
            metrica("retraso.punta_a_punta.ms.p10", pct(retrasos, 0.1))
            metrica("retraso.punta_a_punta.ms.p90", pct(retrasos, 0.9))
            metrica("retraso.punta_a_punta.ms.max", retrasos.maxOrNull() ?: -1)
            metrica("retraso.al_empezar_a_sonar.ms.mediana", pct(alEmpezar, 0.5))
            metrica("retraso.al_empezar_a_sonar.ms.min", alEmpezar.minOrNull() ?: -1)
            metrica("retraso.al_empezar_a_sonar.ms.max", alEmpezar.maxOrNull() ?: -1)
            metrica("oido.peor_lector_por_ciento", "%.1f".format(peor))
            metrica("oido.lectores_con_algun_hueco", "$conHuecos de $cuantos")

            // Lo que tardó en llegar cada segmento, y lo que no llegó.
            val segs = lectores.flatMap { l -> l.transporte.peticiones.filter { it.first == DirectoCanal.ESTADO_SEGMENTO.toInt() }.map { it.second } }
            val fallidas = lectores.sumOf { l -> l.transporte.peticiones.count { it.first == -1 } }
            val aunNo = lectores.sumOf { l -> l.transporte.peticiones.count { it.first == DirectoCanal.ESTADO_AUN_NO.toInt() } }
            val llenos = lectores.sumOf { l -> l.transporte.peticiones.count { it.first == DirectoCanal.ESTADO_LLENO.toInt() } }
            metrica("segmentos.recibidos", segs.size)
            metrica("segmentos.ms.mediana", pct(segs, 0.5))
            metrica("segmentos.ms.p90", pct(segs, 0.9))
            metrica("segmentos.ms.p99", pct(segs, 0.99))
            metrica("segmentos.ms.max", segs.maxOrNull() ?: -1)
            metrica("segmentos.antes_de_1_s.por_ciento", "%.1f".format(100.0 * segs.count { it < 1000 } / segs.size.coerceAtLeast(1)))
            metrica("segmentos.antes_de_un_segmento.por_ciento", "%.1f".format(100.0 * segs.count { it < segundosSeg * 1000 } / segs.size.coerceAtLeast(1)))
            metrica("peticiones.sin_respuesta", fallidas)
            metrica("peticiones.aun_no", aunNo)
            metrica("peticiones.lleno", llenos)
            // El tope de lo servido (O273): a quien mira con normalidad no se le tiene que mandar volver nunca.
            metrica("peticiones.mas_despacio", lectores.sumOf { l -> l.transporte.peticiones.count { it.first == DirectoCanal.ESTADO_DESPACIO.toInt() } })
            // Y lo que dice quien emite: cada vez que su tope manda volver o deja sin contestar, lo apunta en su registro.
            val delTope = runCatching { registro.readLines().filter { it.contains("Tope de lo servido") } }.getOrDefault(emptyList())
            metrica("emisor.tope.lineas_en_su_registro", delTope.size)
            metrica("emisor.peticiones_de_directo_que_le_llegaron", llegaronAlEmisor.get())
            metrica("emisor.de_ellas_sin_contestar", sinContestarPorElEmisor.get())
            metrica("lectores.peticiones_de_directo_que_hicieron", lectores.sumOf { it.transporte.peticiones.size })
            delTope.lastOrNull()?.let { metrica("emisor.tope.ultima_linea", it) }
            val propio = emisor.canales.also { it.refresh() }.state.value.propio(canalId)!!
            metrica("emisor.peticiones_servidas_en_total", propio.sondeos)
            metrica("emisor.bytes_servidos_en_total", propio.bytesServidos)
            val segundosEmitiendo = (tTermina - tEmpieza) / 1000.0
            metrica("emisor.segundos_emitiendo", "%.0f".format(segundosEmitiendo))
            metrica("emisor.subida_media_kB_por_s", "%.1f".format(propio.bytesServidos / 1000.0 / segundosEmitiendo))
            metrica("emisor.subida_por_lector_kB_por_s", "%.2f".format(propio.bytesServidos / 1000.0 / segundosEmitiendo / cuantos))

            // El vídeo (fase 7): lo que pinta cada lector, cuándo, y a qué paso de la voz.
            if (emitidos != null) {
                metrica("video.fotogramas_emitidos", fotogramasAlTerminar)
                metrica("video.claves_pedidas", emitidos.clavesPedidas.get())
                metrica("video.huellas_repetidas_en_lo_emitido", emitidos.huellasRepetidas.get())
                if (emitidos.huellasRepetidas.get() != 0) faltas.add("${emitidos.huellasRepetidas.get()} fotogramas salieron con la huella de otro: la cuenta por lector no es de fiar")
                metrica("video.kbit_por_s_del_codificador", "%.1f".format(emitidos.bytes.get() * 8 / 1000.0 / segundosEmitiendo))
                var vistosTotal = 0L
                var esperadosTotal = 0L
                var aSuHoraTotal = 0L
                var peorVideo = 100.0
                val primeras = ArrayList<Double>()
                val todosLosDesfases = ArrayList<Long>()
                val todosLosPasos = ArrayList<Long>()
                for (l in lectores) {
                    val v = l.video!!
                    val pintados = v.pintados.toList()
                    if (pintados.isEmpty()) {
                        metricas.appendLine("video.${l.nombre} = no pintó nada (imágenes ${v.imagenes.get()}), fin=${l.fin()}")
                        continue
                    }
                    val distintos = pintados.map { it.salida }.toSet().size
                    val esperados = (fotogramasAlTerminar - pintados.first().salida).coerceAtLeast(1)
                    val pasos = pintados.filter { it.tramaAlPintar >= 0 }.map { (it.tramaAlPintar - it.tramaAlSalir) * 20L }
                    val aSuHora = pasos.count { kotlin.math.abs(it) <= 100 }
                    val enOrden = pintados.zipWithNext().all { (a, b) -> b.salida > a.salida }
                    val pc = 100.0 * distintos / esperados
                    peorVideo = minOf(peorVideo, pc)
                    vistosTotal += distintos
                    esperadosTotal += esperados
                    aSuHoraTotal += aSuHora
                    todosLosPasos += pasos
                    val d = v.desfases.toList()
                    todosLosDesfases += d
                    if (v.primeraImagenMs != 0L) primeras.add((v.primeraImagenMs - tEntran) / 1000.0)
                    metricas.appendLine("video.${l.nombre} = pintó $distintos de $esperados fotogramas (${"%.1f".format(pc)} %), en orden=$enOrden, " +
                        "imágenes descodificadas=${v.imagenes.get()}, a su hora (±100 ms de la voz)=${"%.1f".format(100.0 * aSuHora / pasos.size.coerceAtLeast(1))} %, " +
                        "primera imagen a los ${if (v.primeraImagenMs == 0L) "?" else "%.1f".format((v.primeraImagenMs - tEntran) / 1000.0)} s de entrar, " +
                        "destellos=${d.size}, desfase ms mediana=${pct(d, 0.5)} min=${d.minOrNull()} max=${d.maxOrNull()}, sin huella=${v.sinHuella.get()}")
                    if (!enOrden) faltas.add("${l.nombre} no pinta los fotogramas en orden")
                }
                primeras.sort()
                metrica("video.lectores_que_ven", "${primeras.size} de $cuantos")
                metrica("video.fotogramas.total_por_ciento", "%.2f".format(100.0 * vistosTotal / esperadosTotal.coerceAtLeast(1)))
                metrica("video.fotogramas.peor_lector_por_ciento", "%.1f".format(peorVideo))
                metrica("video.fotogramas.a_su_hora_por_ciento_de_los_pintados", "%.2f".format(100.0 * aSuHoraTotal / todosLosPasos.size.coerceAtLeast(1)))
                metrica("video.primera_imagen.segundos.mediana", if (primeras.isEmpty()) -1 else primeras[primeras.size / 2])
                metrica("video.primera_imagen.segundos.peor", primeras.lastOrNull() ?: -1)
                metrica("video.paso_con_la_voz.ms.mediana", pct(todosLosPasos, 0.5))
                metrica("video.paso_con_la_voz.ms.p01", pct(todosLosPasos, 0.01))
                metrica("video.paso_con_la_voz.ms.p99", pct(todosLosPasos, 0.99))
                metrica("video.desfase_imagen_voz.destellos_medidos", todosLosDesfases.size)
                metrica("video.desfase_imagen_voz.ms.mediana", pct(todosLosDesfases, 0.5))
                metrica("video.desfase_imagen_voz.ms.p10", pct(todosLosDesfases, 0.1))
                metrica("video.desfase_imagen_voz.ms.p90", pct(todosLosDesfases, 0.9))
                metrica("video.desfase_imagen_voz.ms.min", todosLosDesfases.minOrNull() ?: -1)
                metrica("video.desfase_imagen_voz.ms.max", todosLosDesfases.maxOrNull() ?: -1)
                if (primeras.size != cuantos) faltas.add("solo ${primeras.size} de $cuantos llegan a ver imagen")
                if (vistosTotal < esperadosTotal * 0.90) faltas.add("en conjunto se pinta el ${"%.2f".format(100.0 * vistosTotal / esperadosTotal.coerceAtLeast(1))} % de los fotogramas, menos del 90 %")
                if (todosLosDesfases.isEmpty()) faltas.add("no se midió ningún destello")
                else if (kotlin.math.abs(pct(todosLosDesfases, 0.5)) > 200) faltas.add("el desfase entre imagen y voz, de mediana, pasa de 200 ms: ${pct(todosLosDesfases, 0.5)}")
            }

            // El segmento manipulado: pedido dos veces, rechazado las dos, y de él no sonó nada.
            metrica("manipulado.segmento", malo)
            metrica("manipulado.veces_que_paso", tocado.transporte.manipuladas.get())
            val delMalo = malo * tramasSeg until (malo + 1) * tramasSeg
            val sonaronDelMalo = tocado.medios.oidas.count { it in delMalo }
            metrica("manipulado.tramas_que_sonaron_de_el", sonaronDelMalo)
            tocado.video?.let { v ->
                // Sus fotogramas: los que salieron de la cámara durante sus tramas (con un margen por la cola que espera al clave siguiente).
                val pintadosDelMalo = v.pintados.count { it.tramaAlSalir in (delMalo.first + 5)..(delMalo.last - 5) }
                metrica("manipulado.fotogramas_que_se_pintaron_de_el", pintadosDelMalo)
                assertEquals("del segmento manipulado no se pinta nada", 0, pintadosDelMalo)
            }
            if (tocado.transporte.manipuladas.get() != 2) faltas.add("el segmento manipulado se pidió ${tocado.transporte.manipuladas.get()} veces, no dos")
            assertEquals("del segmento manipulado no suena nada", 0, sonaronDelMalo)

            if (!terminados) faltas.add("no a todos se les dice que ha terminado: " + lectores.filter { it.fin() != FinDirectoCanal.TERMINADO }.joinToString { "${it.nombre}=${it.fin()}" })
            if (sondeosOk != cuantos) faltas.add("solo $sondeosOk de $cuantos recogen la publicación nueva del canal durante el directo")
            if (aparte == null && emitiendo.maxMirando != cuantos) faltas.add("el emisor llegó a ver a ${emitiendo.maxMirando} mirando, no a $cuantos")
            if (aparte != null) {
                // Lo que midió la otra máquina de sus lectores, tal cual, detrás de lo de aquí.
                espera("llegan las medidas de la otra máquina", 600) { File(aparte, "metricas-aparte.txt").length() > 0 }
                Thread.sleep(3_000)
                runCatching { File(aparte, "metricas-aparte.txt").readLines().forEach { metricas.appendLine("aparte.$it") } }
                // Sus horas (con el reloj de la otra máquina) menos las de aquí: el retraso con el que oyen allí.
                runCatching {
                    val allí = ArrayList<Long>()
                    val alEmpezarAlli = ArrayList<Long>()
                    for (linea in File(aparte, "metricas-aparte.txt").readLines().filter { it.startsWith("sonaron.") }) {
                        val pares = linea.substringAfter(" = ").trim().split(" ").filter { it.contains(":") }.map { it.substringBefore(":").toInt() to it.substringAfter(":").toLong() }
                        pares.firstOrNull()?.let { (s, h) -> emisor.medios.salioA[s]?.let { alEmpezarAlli += h - it } }
                        for ((s, h) in pares.drop(1)) emisor.medios.salioA[s]?.let { allí += h - it }
                    }
                    metrica("aparte.retraso.punta_a_punta.muestras", allí.size)
                    metrica("aparte.retraso.punta_a_punta.ms.mediana_sin_corregir_relojes", pct(allí, 0.5))
                    metrica("aparte.retraso.punta_a_punta.ms.p10_sin_corregir_relojes", pct(allí, 0.1))
                    metrica("aparte.retraso.punta_a_punta.ms.p90_sin_corregir_relojes", pct(allí, 0.9))
                    metrica("aparte.retraso.al_empezar_a_sonar.ms.mediana_sin_corregir_relojes", pct(alEmpezarAlli, 0.5))
                }
                metrica("aparte.mirando_entre_las_dos_maquinas.max", emitiendo.maxMirando)
                if (emitiendo.maxMirando < cuantos + deFuera * 3 / 4) faltas.add("el emisor llegó a ver a ${emitiendo.maxMirando} mirando, con $cuantos aquí y $deFuera en la otra máquina")
            }
            if (totalOidas < totalEsperadas * 0.95) faltas.add("en conjunto se oye el ${"%.2f".format(100.0 * totalOidas / totalEsperadas)} %, menos del 95 %")

            // 8. Lo guardado: dos lectores lo ven después, desde el principio.
            val fin = lectores.first().let { l ->
                espera("el registro de fin llega", 120, empujar = { runCatching { l.canales.sondear(canalId) } }) { l.registros(canalId).lastOrNull()?.terminado == true }
                l.registros(canalId).last()
            }
            assertTrue("se guarda", fin.seGuarda && fin.nSegmentos > 0)
            metrica("guardado.segmentos", fin.nSegmentos)
            // (Ya nadie manipula nada: lo guardado tiene que oírse entero.)
            tocado.transporte.manipular = -1
            val despues = lectores.filter { it.fin() == FinDirectoCanal.TERMINADO }.take(2)
            assertEquals("hay dos lectores para ver lo guardado", 2, despues.size)
            for (l in despues) {
                l.medios.oidas.clear()
                l.video?.reiniciar()
                l.directos.olvidarFin()
                assertEquals(VerDirectoCanal.HECHO, l.directos.verGuardado(canalId, fin))
            }
            val tGuardado = System.currentTimeMillis()
            val vistoEntero = espera("lo guardado se oye entero", (fin.nSegmentos * segundosSeg + 180).toLong()) { despues.all { it.fin() == FinDirectoCanal.TERMINADO } }
            for (l in despues) {
                val oidas = l.medios.oidas.toList()
                metricas.appendLine("guardado.${l.nombre} = oyó ${oidas.size} tramas de ${emitidasAlTerminar}, desde la ${oidas.firstOrNull()}, en orden=${oidas.zipWithNext().all { (a, b) -> b == a + 1 }}, fin=${l.fin()}")
                assertEquals("lo guardado empieza por la primera trama", 0, oidas.firstOrNull())
                assertTrue("lo guardado, seguido y sin huecos", oidas.zipWithNext().all { (a, b) -> b == a + 1 })
                assertTrue("lo guardado, hasta el final", oidas.size >= emitidasAlTerminar - 50)
                l.video?.let { v ->
                    val distintos = v.pintados.map { it.salida }.toSet().size
                    metricas.appendLine("guardado.video.${l.nombre} = pintó $distintos de $fotogramasAlTerminar fotogramas, imágenes=${v.imagenes.get()}, desde el ${v.pintados.firstOrNull()?.salida}, " +
                        "desfase de los destellos ms mediana=${pct(v.desfases.toList(), 0.5)}")
                    assertTrue("lo guardado, con su imagen ($distintos de $fotogramasAlTerminar)", distintos >= fotogramasAlTerminar * 0.9)
                }
            }
            metrica("guardado.segundos_en_verlo", (System.currentTimeMillis() - tGuardado) / 1000.0)
            assertTrue("lo guardado se oye entero", vistoEntero)
            // Lo que no ha salido como debía, todo junto y al final: la medida y lo guardado se hacen igual.
            metrica("resultado", if (faltas.isEmpty()) "OK" else "CON FALTAS: " + faltas.joinToString(" | "))
            assertTrue(faltas.joinToString(" | "), faltas.isEmpty())
        } finally {
            File(informe, "metricas.txt").writeText(metricas.toString())
            File(informe, "muestras.csv").writeText(muestras.toString())
            runCatching {
                File(informe, "peticiones-emisor.csv").writeText("pase;n;t1_ms;t2_ms;estado;bytes;n_respondido;en_curso_al_llegar\n" + enElEmisor.joinToString("\n") + "\n")
                File(informe, "peticiones-lectores.csv").writeText(
                    "lector;pase;n;t0_ms;t3_ms;estado;bytes;n_recibido\n" +
                        todos.drop(1).flatMap { nodo -> nodo.transporte.crudas.map { "${nodo.nombre};$it" } }.joinToString("\n") + "\n",
                )
            }
            for (n in todos) runCatching { n.cerrar() }
            Registro.sumidero = anterior
            raiz.deleteRecursively()
        }
    }

    /**
     * Los lectores **de otra máquina** de un directo que emite [unDirectoDeVozADieciseisLectoresPorTor] en la suya (con
     * `PRIVCHAT_DIRECTO_CANAL_APARTE=<carpeta>` allí): para medir con más lectores de los que caben en un solo PC, que
     * con 65 clientes de Tor lo primero que falla es Tor en ese PC (§9.7 del diseño). Aquí:
     *
     *   PRIVCHAT_DIRECTO_CANAL_APARTE=<carpeta> PRIVCHAT_DIRECTO_CANAL_APARTE_LECTOR=1
     *   PRIVCHAT_DIRECTO_CANAL_LECTORES=16 PRIVCHAT_DIRECTO_CANAL_VIDEO=1
     *
     * Quien lanza las dos pruebas mantiene la carpeta igual en las dos máquinas (`invitacion.txt` de allí aquí;
     * `tor-listo.txt`, `listos.txt` y `metricas-aparte.txt` de aquí allí). De lo que emite la otra máquina aquí no se
     * sabe nada: de cada lector se mide lo que oye (de la primera trama a la última, seguidas), las veces que se le
     * vacía el búfer, y con vídeo las imágenes que su descodificador saca frente a las que tocan (15 por segundo oído).
     */
    @Test
    fun lectoresAparteDeUnDirectoPorTor() {
        val carpeta = System.getenv("PRIVCHAT_DIRECTO_CANAL_APARTE")?.takeIf { it.isNotBlank() }?.let { File(it) }
        assumeTrue("solo con PRIVCHAT_DIRECTO_CANAL_APARTE_LECTOR=1 y la carpeta", System.getenv("PRIVCHAT_DIRECTO_CANAL_APARTE_LECTOR") == "1" && carpeta != null)
        carpeta!!.mkdirs()
        val cuantosPedidos = System.getenv("PRIVCHAT_DIRECTO_CANAL_LECTORES")?.toIntOrNull() ?: 16
        val conVideo = System.getenv("PRIVCHAT_DIRECTO_CANAL_VIDEO") == "1"
        if (conVideo) assertTrue("hace falta el descodificador H.264 del sistema", H264Nativo.puedeVer)
        informe = File("build/directo-canal-aparte").apply { deleteRecursively(); mkdirs() }
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-directo-canal-aparte").toFile()
        val raizTor = System.getenv("PRIVCHAT_DIRECTO_CANAL_RAIZ")?.takeIf { it.isNotBlank() }?.let { File(it).apply { mkdirs() } } ?: raiz
        // Vacío: lo que emite la otra máquina no se conoce aquí. La pantalla descodifica igual y cuenta las imágenes.
        val emitidos = if (conVideo) Emitidos() else null
        var lectores = (1..cuantosPedidos).map { Nodo("aparte%02d".format(it), raiz, raizTor, emitidos) }
        val todos = lectores
        try {
            todos.map { n -> thread { runCatching { n.tor.start() } } }.forEach { it.join() }
            assertTrue("Tor en línea en todos", espera("Tor en los ${todos.size}", 900) { todos.all { it.tor.status.value is TorStatus.Online } })
            File(carpeta, "tor-listo.txt").writeText("${todos.size}\n")
            assertTrue("llega la invitación de la otra máquina", espera("la invitación", 2400) { File(carpeta, "invitacion.txt").length() > 0 })
            Thread.sleep(2_000)
            val invitacion = File(carpeta, "invitacion.txt").readText().trim()
            val canalId = lectores.map { it.canales.suscribirse(invitacion) }.first()
            val alDia = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
            lectores.map { l ->
                thread {
                    Thread.sleep((Math.random() * 6_000).toLong())
                    val fin = System.currentTimeMillis() + 6 * 60_000
                    while (System.currentTimeMillis() < fin && l.nombre !in alDia) {
                        if (runCatching { l.canales.sondear(canalId) }.getOrDefault(-1) >= 0 && l.canales.state.value.suscrito(canalId)?.posts?.isNotEmpty() == true) alDia.add(l.nombre)
                        else Thread.sleep(3_000)
                    }
                }
            }.forEach { it.join() }
            lectores = lectores.filter { it.nombre in alDia }
            metrica("canal.lectores_al_dia", "${lectores.size} de $cuantosPedidos")
            File(carpeta, "listos.txt").writeText("${lectores.size} de $cuantosPedidos\n")
            assertTrue("alguno lee el canal", lectores.isNotEmpty())

            // El registro del directo, en su sondeo de siempre (la otra máquina empieza cuando ve `listos.txt`).
            val vistos = java.util.concurrent.ConcurrentHashMap<String, DirectoCanal.Registro>()
            lectores.map { l ->
                thread {
                    Thread.sleep((Math.random() * 6_000).toLong())
                    val fin = System.currentTimeMillis() + 15 * 60_000
                    while (System.currentTimeMillis() < fin && !vistos.containsKey(l.nombre)) {
                        runCatching { l.canales.sondear(canalId) }
                        l.registros(canalId).lastOrNull()?.takeIf { !it.terminado }?.let { vistos[l.nombre] = it } ?: Thread.sleep(2_000)
                    }
                }
            }.forEach { it.join() }
            lectores = lectores.filter { vistos.containsKey(it.nombre) }
            val cuantos = lectores.size
            metrica("canal.lectores_que_ven_el_registro", "$cuantos de $cuantosPedidos")
            assertTrue("alguno ve el registro del directo", cuantos > 0)
            val tEntran = System.currentTimeMillis()
            for (l in lectores) {
                l.directos.estado.let { flujo ->
                    thread(isDaemon = true) {
                        var ultima: FaseVerDirecto? = null
                        while (true) {
                            val f = (flujo.value as? EstadoDirectoCanal.Viendo)?.fase
                            if (f != null && f != ultima) {
                                l.fases.add(System.currentTimeMillis() to f)
                                ultima = f
                            }
                            Thread.sleep(50)
                        }
                    }
                }
                assertEquals(VerDirectoCanal.HECHO, l.directos.entrar(canalId, vistos.getValue(l.nombre)))
            }
            espera("los $cuantos suenan", 150) { lectores.all { it.medios.primeraMs != 0L } }
            val hastaSonar = lectores.filter { it.medios.primeraMs != 0L }.map { (it.medios.primeraMs - tEntran) / 1000.0 }.sorted()
            metrica("entrar.les_suena_en_150_s", "${hastaSonar.size} de $cuantos")
            if (hastaSonar.isNotEmpty()) {
                metrica("entrar.segundos_hasta_sonar.mediana", hastaSonar[hastaSonar.size / 2])
                metrica("entrar.segundos_hasta_sonar.peor", hastaSonar.last())
            }
            // Hasta que la otra máquina termina el directo y a cada uno se le dice (o se le corta).
            espera("a los $cuantos se les acaba el directo", 1500, cada = 60_000) { lectores.all { it.directos.estado.value is EstadoDirectoCanal.Libre } }

            var peor = 100.0
            var totalOidas = 0L
            var totalEsperadas = 0L
            var conHuecos = 0
            var imagenes = 0L
            var imagenesEsperadas = 0L
            var conImagen = 0
            for (l in lectores) {
                val oidas = l.medios.oidas.toList()
                if (oidas.isEmpty()) {
                    metricas.appendLine("lector.${l.nombre} = no llegó a sonar, fin=${l.fin()}, estado=${l.directos.estado.value}")
                    continue
                }
                val esperadas = (oidas.last() - oidas.first() + 1).coerceAtLeast(1)
                val distintas = oidas.toSet().size
                val enOrden = oidas.zipWithNext().all { (a, b) -> b > a }
                val pc = 100.0 * distintas / esperadas
                peor = minOf(peor, pc)
                totalOidas += distintas
                totalEsperadas += esperadas
                val recargas = l.fases.count { it.second == FaseVerDirecto.CARGANDO } - 1
                if (recargas > 0 || l.medios.silenciosTrasEmpezar.get() > 50) conHuecos++
                var linea = "lector.${l.nombre} = oyó $distintas de $esperadas tramas (${"%.1f".format(pc)} %), en orden=$enOrden, " +
                    "veces que se le vació el búfer=${recargas.coerceAtLeast(0)}, silencio tras empezar=${l.medios.silenciosTrasEmpezar.get() * 20} ms, fin=${l.fin()}"
                l.video?.let { v ->
                    // Quince imágenes por segundo de directo oído (una cada 10/3 tramas de voz).
                    val tocan = distintas * 3L / 10
                    imagenes += v.imagenes.get()
                    imagenesEsperadas += tocan
                    if (v.imagenes.get() > 0) conImagen++
                    linea += ", imágenes descodificadas=${v.imagenes.get()} de unas $tocan, primera a los ${"%.1f".format((v.primeraImagenMs - tEntran) / 1000.0)} s de entrar"
                }
                metricas.appendLine(linea)
                // Cuándo le sonó (con el reloj de esta máquina) la primera trama y después una de cada 250: para el retraso.
                metricas.appendLine("sonaron.${l.nombre} = " + (listOfNotNull(oidas.firstOrNull()) + oidas.filter { it % 250 == 0 }).mapNotNull { s -> l.medios.horas[s]?.let { "$s:$it" } }.joinToString(" "))
                metricas.appendLine("llegadas.${l.nombre} (ms desde que entró: cuándo sonó; después segmento:cuándo llegó) = ${l.medios.primeraMs - tEntran} " +
                    l.transporte.llegadas.joinToString(" ") { "${it.second}:${it.first - tEntran}" })
                if (l.fin() != FinDirectoCanal.TERMINADO || recargas > 0) {
                    metricas.appendLine("peticiones.${l.nombre} (estado:ms; -1 = sin respuesta) = " + l.transporte.peticiones.joinToString(" ") { "${it.first}:${it.second}" })
                }
            }
            metrica("lectores", cuantos)
            metrica("terminados", "${lectores.count { it.fin() == FinDirectoCanal.TERMINADO }} de $cuantos")
            metrica("cortados", "${lectores.count { it.fin() == FinDirectoCanal.CORTADO || it.fin() == FinDirectoCanal.SIN_RESPUESTA }} de $cuantos")
            metrica("oido.total_por_ciento", "%.2f".format(100.0 * totalOidas / totalEsperadas.coerceAtLeast(1)))
            metrica("oido.peor_lector_por_ciento", "%.1f".format(peor))
            metrica("oido.lectores_con_algun_hueco", "$conHuecos de $cuantos")
            if (conVideo) {
                metrica("video.lectores_que_ven", "$conImagen de $cuantos")
                metrica("video.imagenes.por_ciento_de_las_que_tocan", "%.1f".format(100.0 * imagenes / imagenesEsperadas.coerceAtLeast(1)))
            }
            val segs = lectores.flatMap { l -> l.transporte.peticiones.filter { it.first == DirectoCanal.ESTADO_SEGMENTO.toInt() }.map { it.second } }
            metrica("segmentos.recibidos", segs.size)
            metrica("segmentos.ms.mediana", pct(segs, 0.5))
            metrica("segmentos.ms.p90", pct(segs, 0.9))
            metrica("segmentos.ms.p99", pct(segs, 0.99))
            metrica("segmentos.antes_de_un_segmento.por_ciento", "%.1f".format(100.0 * segs.count { it < (if (conVideo) DirectoCanal.SEGUNDOS_VIDEO else DirectoCanal.SEGUNDOS_VOZ) * 1000 } / segs.size.coerceAtLeast(1)))
            metrica("peticiones.sin_respuesta", lectores.sumOf { l -> l.transporte.peticiones.count { it.first == -1 } })
            metrica("peticiones.mas_despacio", lectores.sumOf { l -> l.transporte.peticiones.count { it.first == DirectoCanal.ESTADO_DESPACIO.toInt() } })
            metrica("peticiones.lleno", lectores.sumOf { l -> l.transporte.peticiones.count { it.first == DirectoCanal.ESTADO_LLENO.toInt() } })
        } finally {
            File(informe, "metricas.txt").writeText(metricas.toString())
            runCatching { File(carpeta, "metricas-aparte.txt").writeText(metricas.toString().ifBlank { "sin medidas\n" }) }
            runCatching {
                File(carpeta, "peticiones-lectores-aparte.csv").writeText(
                    "lector;pase;n;t0_ms;t3_ms;estado;bytes;n_recibido\n" +
                        todos.flatMap { nodo -> nodo.transporte.crudas.map { "${nodo.nombre};$it" } }.joinToString("\n") + "\n",
                )
            }
            for (n in todos) runCatching { n.cerrar() }
            raiz.deleteRecursively()
        }
    }
}
