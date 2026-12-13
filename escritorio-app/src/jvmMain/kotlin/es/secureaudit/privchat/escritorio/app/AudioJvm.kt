package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.audio.Codec2Nativo
import es.secureaudit.p2pmsg.audio.DistorsionVoz
import es.secureaudit.p2pmsg.Registro
import io.github.jaredmdobson.concentus.OpusApplication
import io.github.jaredmdobson.concentus.OpusDecoder
import io.github.jaredmdobson.concentus.OpusEncoder
import io.github.jaredmdobson.concentus.OpusSignal
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine
import kotlin.concurrent.thread

private const val TAG = "AudioJvm"

/** 16 kHz mono de 16 bits: lo que graba Android (SILK de banda ancha). */
private val FORMATO_MICRO = AudioFormat(16_000f, 16, 1, true, false)

/** 20 ms a 16 kHz: la trama de Opus que usa el codificador de Android. */
private const val MUESTRAS_TRAMA = 320

/**
 * El micro del PC: `TargetDataLine` a 16 kHz mono, codificado en Opus (12 kbit/s,
 * voz) con Concentus —Opus en Java puro, sin nada nativo— y metido en Ogg en
 * memoria. El resultado es una nota `nota-voz-*.opus` como las de Android.
 */
actual object Microfono {
    private var linea: TargetDataLine? = null
    private var hilo: Thread? = null
    private var muxer: MuxerOgg? = null

    @Volatile
    private var ms = 0

    actual val disponible: Boolean by lazy {
        runCatching { AudioSystem.isLineSupported(DataLine.Info(TargetDataLine::class.java, FORMATO_MICRO)) }.getOrDefault(false)
    }

    /** En un PC no hay dialogo de permiso: si hay entrada de audio, se puede. */
    actual suspend fun permiso(): Boolean = disponible

    actual fun empezar(distorsion: Boolean): Boolean {
        cancelar()
        return runCatching {
            val l = AudioSystem.getTargetDataLine(FORMATO_MICRO)
            l.open(FORMATO_MICRO, MUESTRAS_TRAMA * 2 * 10)
            l.start()
            val codificador = OpusEncoder(16_000, 1, OpusApplication.OPUS_APPLICATION_VOIP).apply {
                setBitrate(12_000)
                setSignalType(OpusSignal.OPUS_SIGNAL_VOICE)
            }
            val m = MuxerOgg(canales = 1, tasaEntrada = 16_000)
            linea = l
            muxer = m
            ms = 0
            // Voz distorsionada (docs/diseno-panico-y-voz.md §4): el filtro va
            // entre la linea y el codificador, en flujo y en memoria. Lo que
            // devuelve por lectura no mide 320 muestras justas (lleva 48 ms de
            // retardo), asi que pasa por una cola de la que se codifican tramas
            // enteras; al cerrar la linea se vacia el filtro y se codifica el
            // resto (la ultima trama, rellena de silencio).
            val filtro = if (distorsion) DistorsionVoz.alAzar() else null
            hilo = thread(name = "privchat-micro", isDaemon = true) {
                val trama = ByteArray(MUESTRAS_TRAMA * 2)
                val muestras = ShortArray(MUESTRAS_TRAMA)
                val salida = ByteArray(1500)
                var cola = ByteArray(0)
                fun codificarCola(hastaElFinal: Boolean) {
                    var consumido = 0
                    while (cola.size - consumido >= trama.size || (hastaElFinal && cola.size - consumido >= 2)) {
                        val disponibles = minOf(trama.size, cola.size - consumido)
                        for (i in 0 until MUESTRAS_TRAMA) {
                            muestras[i] = if (2 * i + 1 < disponibles) {
                                ((cola[consumido + 2 * i].toInt() and 0xFF) or (cola[consumido + 2 * i + 1].toInt() shl 8)).toShort()
                            } else {
                                0
                            }
                        }
                        consumido += disponibles
                        val n = codificador.encode(muestras, 0, MUESTRAS_TRAMA, salida, 0, salida.size)
                        if (n > 0) synchronized(m) { m.paquete(salida.copyOf(n)) }
                    }
                    if (consumido > 0) cola = cola.copyOfRange(consumido, cola.size)
                }
                while (true) {
                    var leidos = 0
                    while (leidos < trama.size) {
                        val n = l.read(trama, leidos, trama.size - leidos)
                        if (n <= 0) break
                        leidos += n
                    }
                    if (leidos < trama.size) break
                    ms += 20
                    if (filtro == null) {
                        for (i in 0 until MUESTRAS_TRAMA) {
                            muestras[i] = ((trama[2 * i].toInt() and 0xFF) or (trama[2 * i + 1].toInt() shl 8)).toShort()
                        }
                        val n = codificador.encode(muestras, 0, MUESTRAS_TRAMA, salida, 0, salida.size)
                        if (n > 0) synchronized(m) { m.paquete(salida.copyOf(n)) }
                    } else {
                        cola += filtro.empujar(trama)
                        codificarCola(hastaElFinal = false)
                    }
                }
                if (filtro != null) {
                    runCatching { cola += filtro.terminar() }
                    codificarCola(hastaElFinal = true)
                }
            }
            true
        }.onFailure { Registro.w(TAG, "No se pudo abrir el micro", it) }.getOrDefault(false)
    }

    actual fun milisegundos(): Int = ms

    actual fun parar(): ByteArray? {
        val m = muxer ?: return null
        cerrarLinea()
        muxer = null
        return synchronized(m) { if (m.paquetes == 0) null else m.cerrar() }
    }

    actual fun cancelar() {
        cerrarLinea()
        muxer = null
    }

    private fun cerrarLinea() {
        linea?.let {
            runCatching { it.stop() }
            runCatching { it.close() }
        }
        linea = null
        hilo?.join(1_000)
        hilo = null
    }

    // ---------------- Nota de voz Codec2 para la malla (docs/diseno-codec2-voip.md §2) --------

    private var pcmC2: java.io.ByteArrayOutputStream? = null

    actual val codec2Disponible: Boolean by lazy { disponible && asegurarCodec2() }

    /** Graba PCM de 16 kHz en memoria; al parar se codifica con Codec2. Tope 30 s. */
    actual fun empezarCodec2(distorsion: Boolean): Boolean {
        cancelar()
        if (!asegurarCodec2()) return false
        return runCatching {
            val l = AudioSystem.getTargetDataLine(FORMATO_MICRO)
            l.open(FORMATO_MICRO, MUESTRAS_TRAMA * 2 * 10)
            l.start()
            val buf = java.io.ByteArrayOutputStream()
            linea = l
            pcmC2 = buf
            ms = 0
            // 30 s a 16 kHz mono = 30 * 16000 * 2 bytes.
            val tope = es.secureaudit.p2pmsg.protocol.VozMalla.MAX_MS / 1000 * 16_000 * 2
            // Voz distorsionada: el mismo filtro que en Opus, antes de Codec2.
            val filtro = if (distorsion) DistorsionVoz.alAzar() else null
            hilo = thread(name = "privchat-micro-c2", isDaemon = true) {
                val trama = ByteArray(MUESTRAS_TRAMA * 2)
                var leidosTotal = 0
                while (true) {
                    var leidos = 0
                    while (leidos < trama.size) {
                        val n = l.read(trama, leidos, trama.size - leidos)
                        if (n <= 0) break
                        leidos += n
                    }
                    if (leidos < trama.size) break
                    if (leidosTotal < tope) {
                        leidosTotal += leidos
                        if (filtro != null) {
                            val datos = filtro.empujar(trama, 0, leidos)
                            synchronized(buf) { buf.write(datos, 0, datos.size) }
                        } else {
                            synchronized(buf) { buf.write(trama, 0, leidos) }
                        }
                    }
                    ms += 20
                    if (ms >= es.secureaudit.p2pmsg.protocol.VozMalla.MAX_MS) break
                }
                // El filtro lleva 48 ms de retardo: lo que falta sale al terminar.
                if (filtro != null) {
                    val resto = runCatching { filtro.terminar() }.getOrDefault(ByteArray(0))
                    synchronized(buf) { buf.write(resto, 0, resto.size) }
                }
            }
            true
        }.onFailure { Registro.w(TAG, "No se pudo abrir el micro (Codec2)", it) }.getOrDefault(false)
    }

    /** Para y devuelve las **tramas** Codec2 (modo 1300); null si no hubo voz. */
    actual fun pararCodec2(): ByteArray? {
        val buf = pcmC2 ?: return null
        cerrarLinea()
        pcmC2 = null
        val pcm = synchronized(buf) { buf.toByteArray() }
        if (pcm.isEmpty()) return null
        return Codec2Nativo.codificar(pcm, es.secureaudit.p2pmsg.protocol.VozMalla.MODO_1300)?.takeIf { it.isNotEmpty() }
    }
}

/** Carga perezosa de la biblioteca Codec2 del escritorio, desde `nativo/`. */
private fun asegurarCodec2(): Boolean {
    if (Codec2Nativo.disponible) return true
    val nombre = when (es.secureaudit.privchat.escritorio.Rutas.Sistema.actual()) {
        es.secureaudit.privchat.escritorio.Rutas.Sistema.WINDOWS -> "privchat_codec2.dll"
        es.secureaudit.privchat.escritorio.Rutas.Sistema.MAC -> "libprivchat_codec2.dylib"
        es.secureaudit.privchat.escritorio.Rutas.Sistema.LINUX -> "libprivchat_codec2.so"
    }
    val f = es.secureaudit.privchat.escritorio.Nativo.candidatos(nombre).firstOrNull { it.isFile } ?: return false
    Codec2Nativo.ruta = f.canonicalFile.absolutePath
    return Codec2Nativo.cargar()
}

/**
 * El altavoz del PC: la nota Ogg Opus se decodifica con Concentus a PCM de
 * 48 kHz y suena con un `Clip` de `javax.sound`, todo en memoria. Las AAC
 * antiguas no: Java no trae decodificador de AAC, y esas se guardan.
 *
 * Velocidad (O72): el `Clip` no la tiene y subir su tasa de muestreo cambia el
 * tono, asi que se guarda el PCM original y, a 1,5x o 2x, se estira en el
 * tiempo con [EstirarPcm] (WSOLA) y se vuelve a abrir el `Clip` en la posicion
 * proporcional. Las posiciones que se devuelven son las de la nota original.
 */
actual object Altavoz {
    private val cerrojo = Any()
    private var clip: Clip? = null

    /** El PCM decodificado a 1x (16 bits entrelazados), su formato y la velocidad del clip abierto. */
    private var original: ShortArray? = null
    private var formato: AudioFormat? = null
    private var velocidadClip = 1f

    /** La velocidad elegida: se hereda en la nota siguiente, como en Android. */
    @Volatile
    private var velocidad = 1f

    actual val disponible: Boolean = true

    /** Lo que se sabe decodificar aqui: Ogg Opus (Concentus) y Codec2 de la malla. */
    actual val extensiones: Set<String> = setOf("opus", "ogg", "c2")

    actual val velocidadDisponible: Boolean = true

    private fun soltarClip() {
        clip?.close()
        clip = null
        original = null
        formato = null
        velocidadClip = 1f
    }

    /** El PCM a [v] en bytes LE, listo para el `Clip`. */
    private fun bytesA(pcm: ShortArray, f: AudioFormat, v: Float): ByteArray {
        val m = if (v == 1f) pcm else EstirarPcm.estirar(pcm, f.channels, f.sampleRate.toInt(), v)
        val b = ByteArray(m.size * 2)
        for (i in m.indices) {
            val x = m[i].toInt()
            b[2 * i] = (x and 0xFF).toByte()
            b[2 * i + 1] = ((x shr 8) and 0xFF).toByte()
        }
        return b
    }

    /** Deja preparado [pcm] a la velocidad elegida. */
    private fun abrir(pcm: ShortArray, f: AudioFormat): Boolean {
        val v = velocidad
        val datos = runCatching { bytesA(pcm, f, v) }
            .onFailure { Registro.w(TAG, "No se pudo cambiar la velocidad", it) }
            .getOrNull()
        val vReal = if (datos != null) v else 1f
        val bytes = datos ?: bytesA(pcm, f, 1f)
        val c = AudioSystem.getClip()
        c.open(f, bytes, 0, bytes.size)
        synchronized(cerrojo) {
            clip = c
            original = pcm
            formato = f
            velocidadClip = vReal
        }
        return true
    }

    actual fun cargar(bytes: ByteArray): Boolean {
        synchronized(cerrojo) { soltarClip() }
        if (!LectorOgg.esOggOpus(bytes)) return false
        return runCatching {
            val paquetes = LectorOgg.paquetes(bytes) ?: return false
            val (canales, preSkip) = LectorOgg.cabecera(paquetes[0]) ?: return false
            if (canales !in 1..2) return false
            val decodificador = OpusDecoder(48_000, canales)
            var pcm = ShortArray(48_000 * canales)
            var largo = 0
            val muestras = ShortArray(5760 * canales)
            for (p in paquetes.drop(2)) {
                if (p.isEmpty()) continue
                val n = decodificador.decode(p, 0, p.size, muestras, 0, 5760, false)
                val m = n * canales
                if (largo + m > pcm.size) pcm = pcm.copyOf(maxOf(pcm.size * 2, largo + m))
                System.arraycopy(muestras, 0, pcm, largo, m)
                largo += m
            }
            // El pre-skip del OpusHead son muestras de relleno del codificador (RFC 7845 §4.2).
            val saltar = (preSkip * canales).coerceAtMost(largo)
            if (largo - saltar <= 0) return false
            abrir(pcm.copyOfRange(saltar, largo), AudioFormat(48_000f, 16, canales, true, false))
        }.onFailure { Registro.w(TAG, "No se pudo preparar la nota", it) }.getOrDefault(false)
    }

    actual fun cargarPcm(pcm: FloatArray, frecuencia: Int): Boolean {
        synchronized(cerrojo) { soltarClip() }
        if (pcm.isEmpty() || frecuencia !in 8_000..48_000) return false
        return runCatching {
            val cortos = ShortArray(pcm.size) { (pcm[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
            abrir(cortos, AudioFormat(frecuencia.toFloat(), 16, 1, true, false))
        }.onFailure { Registro.w(TAG, "No se pudo preparar la voz sintética", it) }.getOrDefault(false)
    }

    /** Concentus descodifica directamente a 16 kHz mono, que es lo que pide Whisper. */
    actual fun aPcm16k(bytes: ByteArray): FloatArray? {
        if (!LectorOgg.esOggOpus(bytes)) return null
        return runCatching {
            val paquetes = LectorOgg.paquetes(bytes) ?: return null
            val (_, preSkip) = LectorOgg.cabecera(paquetes[0]) ?: return null
            val decodificador = OpusDecoder(16_000, 1)
            var pcm = ShortArray(16_000 * 10)
            var largo = 0
            val muestras = ShortArray(1920)   // 120 ms, el paquete más largo de Opus
            for (p in paquetes.drop(2)) {
                if (p.isEmpty()) continue
                val n = decodificador.decode(p, 0, p.size, muestras, 0, 1920, false)
                if (largo + n > pcm.size) pcm = pcm.copyOf(maxOf(pcm.size * 2, largo + n))
                System.arraycopy(muestras, 0, pcm, largo, n)
                largo += n
            }
            // El pre-skip va en muestras de 48 kHz.
            val saltar = (preSkip / 3).coerceAtMost(largo)
            if (largo - saltar <= 0) return null
            es.secureaudit.p2pmsg.traduccion.AudioVoz.deCortos(pcm, saltar, largo)
        }.onFailure { Registro.w(TAG, "No se pudo descodificar la nota para transcribirla", it) }.getOrNull()
    }

    /** Una nota Codec2 recibida por la malla: el cuerpo `PCV2` → PCM 16 kHz → Clip. */
    actual fun cargarCodec2(cuerpoPcv2: ByteArray): Boolean {
        synchronized(cerrojo) { soltarClip() }
        val nota = es.secureaudit.p2pmsg.protocol.VozMalla.decode(cuerpoPcv2) ?: return false
        val pcm = Codec2Nativo.descodificar(nota.tramas, nota.modo) ?: return false
        if (pcm.size < 2) return false
        return runCatching {
            val muestras = ShortArray(pcm.size / 2) { i ->
                ((pcm[2 * i].toInt() and 0xFF) or (pcm[2 * i + 1].toInt() shl 8)).toShort()
            }
            abrir(muestras, AudioFormat(16_000f, 16, 1, true, false))
        }.onFailure { Registro.w(TAG, "No se pudo preparar la nota Codec2", it) }.getOrDefault(false)
    }

    actual fun ponerVelocidad(v: Float): Boolean {
        val nueva = v.coerceIn(0.5f, 2f)
        velocidad = nueva
        val (pcm, f) = synchronized(cerrojo) {
            val p = original
            val fo = formato
            if (clip == null || p == null || fo == null || velocidadClip == nueva) return true
            p to fo
        }
        // Se estira mientras la nota sigue sonando a la velocidad anterior; el
        // cambio de Clip es lo unico que va bajo el cerrojo.
        val datos = runCatching { bytesA(pcm, f, nueva) }
            .onFailure { Registro.w(TAG, "No se pudo cambiar la velocidad", it) }
            .getOrNull() ?: return false
        return runCatching {
            // Se abre antes de tocar el viejo: si falla, la nota sigue como estaba.
            val nuevo = AudioSystem.getClip()
            nuevo.open(f, datos, 0, datos.size)
            synchronized(cerrojo) {
                val viejo = clip
                if (viejo == null || original !== pcm || velocidad != nueva) {
                    // Entretanto se cargo otra nota o se pidio otra velocidad: esta ya no sirve.
                    nuevo.close()
                    return@runCatching true
                }
                val sonaba = viejo.isRunning
                // Posicion en tramas de la nota original, llevada al clip nuevo.
                val enOriginal = viejo.longFramePosition * velocidadClip
                viejo.stop()
                viejo.close()
                nuevo.framePosition = (enOriginal / nueva).toLong().coerceIn(0L, nuevo.frameLength.toLong()).toInt()
                clip = nuevo
                velocidadClip = nueva
                if (sonaba) nuevo.start()
            }
            true
        }.onFailure { Registro.w(TAG, "No se pudo abrir el clip a otra velocidad", it) }.getOrDefault(false)
    }

    actual fun reanudar() {
        synchronized(cerrojo) {
            val c = clip ?: return
            if (c.framePosition >= c.frameLength) c.framePosition = 0
            c.start()
        }
    }

    actual fun pausar() {
        synchronized(cerrojo) { clip?.stop() }
    }

    actual fun sonando(): Boolean = synchronized(cerrojo) { clip?.isRunning == true }

    actual fun posicionMs(): Int = synchronized(cerrojo) {
        ((clip?.microsecondPosition ?: 0L) * velocidadClip / 1000).toInt()
    }

    actual fun duracionMs(): Int = synchronized(cerrojo) {
        val p = original
        val f = formato
        if (p == null || f == null) 0 else (p.size.toLong() / f.channels * 1000 / f.sampleRate.toLong()).toInt()
    }
}
