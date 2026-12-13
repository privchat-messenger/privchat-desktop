@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.SumideroEnMemoria
import es.secureaudit.p2pmsg.comun.borrarRecursivo
import es.secureaudit.p2pmsg.comun.leerBytes
import es.secureaudit.p2pmsg.comun.hijos
import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.privchat.escritorio.RutasIos
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.aNSData
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.convert
import kotlinx.cinterop.free
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import platform.posix.size_tVar
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.AudioToolbox.kAudioConverterEncodeBitRate
import platform.AudioToolbox.AudioConverterSetProperty
import platform.AVFAudio.AVLinearPCMIsBigEndianKey
import platform.AVFAudio.AVLinearPCMIsFloatKey
import platform.AVFAudio.AVLinearPCMBitDepthKey
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioRecorder
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVFormatIDKey
import platform.AVFAudio.AVNumberOfChannelsKey
import platform.AVFAudio.AVSampleRateKey
import platform.AVFAudio.setActive
import platform.AudioToolbox.AudioConverterDispose
import platform.AudioToolbox.AudioConverterFillComplexBuffer
import platform.AudioToolbox.AudioConverterNew
import platform.AudioToolbox.AudioConverterRef
import platform.AudioToolbox.AudioConverterRefVar
import platform.CoreAudioTypes.AudioBufferList
import platform.CoreAudioTypes.AudioStreamBasicDescription
import platform.CoreAudioTypes.AudioStreamPacketDescription
import platform.CoreAudioTypes.kAudioFormatFlagIsPacked
import platform.CoreAudioTypes.kAudioFormatFlagIsSignedInteger
import platform.CoreAudioTypes.kAudioFormatLinearPCM
import platform.CoreAudioTypes.kAudioFormatOpus
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSLocale
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.timeIntervalSince1970
import platform.posix.memcpy

private const val TAG = "AudioIos"

actual fun marcaDeTiempoLocal(): String {
    val f = NSDateFormatter()
    f.locale = NSLocale("en_US_POSIX")
    f.dateFormat = "yyyyMMdd-HHmmss"
    return f.stringFromDate(NSDate())
}

private fun protegerRuta(ruta: String) {
    val atributos = mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionComplete)
    NSFileManager.defaultManager.setAttributes(atributos, ofItemAtPath = ruta, error = null)
}

/**
 * El micro del iPhone, como el de Android: la nota sale en Ogg Opus
 * (`nota-voz-*.opus`). `AVAudioRecorder` graba PCM de 16 kHz mono a un temporal
 * protegido; al parar se codifica a Opus con el codificador del sistema
 * (`AudioConverter`) y se mete en Ogg en memoria. El temporal se borra en el acto.
 */
actual object Microfono {
    private var grabadora: AVAudioRecorder? = null
    private var ruta: String? = null

    /**
     * Voz distorsionada (docs/diseno-panico-y-voz.md §4.1): en el iPhone la
     * grabacion va a un WAV temporal protegido y se codifica al parar, asi
     * que el filtro se aplica sobre el PCM entero al parar (10 min son ~3 s
     * en un PC; un iPhone va igual o mejor). Pasarlo a flujo con
     * AVAudioEngine queda para despues (B6).
     */
    private var distorsionActual = false

    actual val disponible: Boolean = true

    actual suspend fun permiso(): Boolean = suspendCoroutine { c ->
        AVAudioSession.sharedInstance().requestRecordPermission { concedido -> c.resume(concedido) }
    }

    actual fun empezar(distorsion: Boolean): Boolean {
        cancelar()
        distorsionActual = distorsion
        return runCatching {
            val sesion = AVAudioSession.sharedInstance()
            sesion.setCategory(AVAudioSessionCategoryPlayAndRecord, withOptions = AVAudioSessionCategoryOptionDefaultToSpeaker, error = null)
            sesion.setActive(true, error = null)
            val dir = NSTemporaryDirectory().trimEnd('/') + "/privchat-voz"
            val carpeta = Fichero(dir)
            if (!carpeta.exists()) {
                carpeta.mkdirs()
                protegerRuta(dir)
            }
            val destino = "$dir/grabando-${CryptoPrimitives.randomBytes(6).joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }}.wav"
            val ajustes = mapOf<Any?, Any?>(
                AVFormatIDKey to NSNumber(unsignedInt = kAudioFormatLinearPCM),
                AVSampleRateKey to NSNumber(double = 16_000.0),
                AVNumberOfChannelsKey to NSNumber(int = 1),
                AVLinearPCMBitDepthKey to NSNumber(int = 16),
                AVLinearPCMIsFloatKey to NSNumber(bool = false),
                AVLinearPCMIsBigEndianKey to NSNumber(bool = false),
            )
            val g = AVAudioRecorder(uRL = NSURL.fileURLWithPath(destino), settings = ajustes, error = null)
            if (!g.record()) return false
            grabadora = g
            ruta = destino
            true
        }.onFailure { Registro.w(TAG, "No se pudo empezar a grabar", it) }.getOrDefault(false)
    }

    actual fun milisegundos(): Int = ((grabadora?.currentTime ?: 0.0) * 1000).toInt()

    actual fun parar(): ByteArray? {
        val g = grabadora ?: return null
        val r = ruta
        g.stop()
        grabadora = null
        ruta = null
        AVAudioSession.sharedInstance().setActive(false, error = null)
        if (r == null) return null
        val f = Fichero(r)
        val wav = try {
            if (f.exists()) f.leerBytes() else null
        } finally {
            f.delete()
        }
        val pcm = wav?.let { pcmDeWav(it) } ?: return null
        return pcmAOggOpus(distorsionar(pcm))
    }

    /** El filtro de voz distorsionada sobre el PCM entero, si esta nota lo pedia; en memoria. */
    private fun distorsionar(pcm: ByteArray): ByteArray =
        if (distorsionActual) es.secureaudit.p2pmsg.audio.DistorsionVoz.alAzar().procesar(pcm) else pcm

    actual fun cancelar() {
        val g = grabadora ?: return
        g.stop()
        g.deleteRecording()
        grabadora = null
        ruta?.let { Fichero(it).delete() }
        ruta = null
        AVAudioSession.sharedInstance().setActive(false, error = null)
    }

    // Nota de voz Codec2 por la malla (docs/diseno-codec2-voip.md §2): el códec
    // va en libprivchat_arti.a (arti-jni lo reexporta) y se llama por cinterop.
    // La grabación es la MISMA que la de Opus (PCM lineal a WAV); solo cambia
    // qué se hace con el PCM al parar.
    actual val codec2Disponible: Boolean = true

    actual fun empezarCodec2(distorsion: Boolean): Boolean = empezar(distorsion)

    actual fun pararCodec2(): ByteArray? {
        val g = grabadora ?: return null
        val r = ruta
        g.stop()
        grabadora = null
        ruta = null
        AVAudioSession.sharedInstance().setActive(false, error = null)
        if (r == null) return null
        val f = Fichero(r)
        val wav = try {
            if (f.exists()) f.leerBytes() else null
        } finally {
            f.delete()
        }
        val pcm = wav?.let { pcmDeWav(it) } ?: return null
        return codec2Codificar(distorsionar(pcm), es.secureaudit.p2pmsg.protocol.VozMalla.MODO_1300)
    }
}

/** Las muestras del trozo `data` de un WAV; null si no es un WAV. */
private fun pcmDeWav(wav: ByteArray): ByteArray? {
    if (wav.size < 12) return null
    fun le32(pos: Int) = (wav[pos].toInt() and 0xFF) or ((wav[pos + 1].toInt() and 0xFF) shl 8) or
        ((wav[pos + 2].toInt() and 0xFF) shl 16) or ((wav[pos + 3].toInt() and 0xFF) shl 24)
    var pos = 12
    while (pos + 8 <= wav.size) {
        val id = CharArray(4) { (wav[pos + it].toInt() and 0xFF).toChar() }.concatToString()
        val largo = le32(pos + 4)
        if (largo < 0) return null
        if (id == "data") return wav.copyOfRange(pos + 8, minOf(wav.size, pos + 8 + largo))
        pos += 8 + largo + (largo and 1)
    }
    return null
}

/** Lo que el proveedor de PCM del codificador necesita entre llamadas. */
private class EntradaPcm(val pcm: ByteArray) {
    var desde = 0
    var memoria: CPointer<ByteVar>? = null

    fun liberar() {
        memoria?.let { nativeHeap.free(it) }
        memoria = null
    }
}

/** Da PCM al codificador por trozos; cero tramas es el final. */
private val proveedorPcm = staticCFunction {
        _: AudioConverterRef?,
        ioPaquetes: CPointer<UIntVar>?,
        ioDatos: CPointer<AudioBufferList>?,
        _: CPointer<CPointerVar<AudioStreamPacketDescription>>?,
        usuario: COpaquePointer?,
    ->
    val e = usuario!!.asStableRef<EntradaPcm>().get()
    val quedan = (e.pcm.size - e.desde) / 2
    if (quedan <= 0) {
        ioPaquetes!!.pointed.value = 0u
        return@staticCFunction 0
    }
    val tramas = minOf(quedan, ioPaquetes!!.pointed.value.toInt().coerceAtLeast(1), 4096)
    val bytes = tramas * 2
    e.memoria?.let { nativeHeap.free(it) }
    val mem = nativeHeap.allocArray<ByteVar>(bytes)
    e.pcm.usePinned { memcpy(mem, it.addressOf(e.desde), bytes.convert()) }
    e.memoria = mem
    e.desde += bytes
    ioPaquetes.pointed.value = tramas.convert()
    val lista = ioDatos!!.pointed
    lista.mNumberBuffers = 1u
    lista.mBuffers[0].mData = mem
    lista.mBuffers[0].mDataByteSize = bytes.convert()
    lista.mBuffers[0].mNumberChannels = 1u
    0
}

/** PCM de 16 kHz mono (16 bits) a Ogg Opus con el codificador del sistema, como las notas de Android. */
private fun pcmAOggOpus(pcm: ByteArray): ByteArray? {
    if (pcm.size < 2) return null
    val muxer = MuxerOgg(canales = 1, tasaEntrada = 16_000)
    val entrada = EntradaPcm(pcm)
    val referencia = StableRef.create(entrada)
    try {
        memScoped {
            val formatoEntrada = alloc<AudioStreamBasicDescription>().apply {
                mSampleRate = 16_000.0
                mFormatID = kAudioFormatLinearPCM
                mFormatFlags = kAudioFormatFlagIsSignedInteger or kAudioFormatFlagIsPacked
                mBytesPerPacket = 2u
                mFramesPerPacket = 1u
                mBytesPerFrame = 2u
                mChannelsPerFrame = 1u
                mBitsPerChannel = 16u
            }
            val conversor = alloc<AudioConverterRefVar>()
            // Opus a 16 kHz y tramas de 20 ms, como Android; si el sistema no
            // lo admite, a 48 kHz (el conversor remuestrea por su cuenta).
            var tramasPorPaquete = 320
            val formatoSalida = alloc<AudioStreamBasicDescription>()
            for ((tasa, tramas) in listOf(16_000.0 to 320, 48_000.0 to 960)) {
                formatoSalida.mSampleRate = tasa
                formatoSalida.mFormatID = kAudioFormatOpus
                formatoSalida.mFormatFlags = 0u
                formatoSalida.mBytesPerPacket = 0u
                formatoSalida.mFramesPerPacket = tramas.convert()
                formatoSalida.mBytesPerFrame = 0u
                formatoSalida.mChannelsPerFrame = 1u
                formatoSalida.mBitsPerChannel = 0u
                if (AudioConverterNew(formatoEntrada.ptr, formatoSalida.ptr, conversor.ptr) == 0) {
                    tramasPorPaquete = tramas
                    break
                }
                conversor.value = null
            }
            val conv = conversor.value ?: run {
                Registro.w(TAG, "El sistema no crea el codificador Opus")
                return null
            }
            try {
                val tasaBits = alloc<UIntVar>()
                tasaBits.value = 12_000u
                AudioConverterSetProperty(conv, kAudioConverterEncodeBitRate, 4u, tasaBits.ptr)
                val maximo = 1500
                val porLlamada = 16
                val buffer = allocArray<ByteVar>(maximo * porLlamada)
                val descripciones = allocArray<AudioStreamPacketDescription>(porLlamada)
                val lista = alloc<AudioBufferList>()
                val paquetes = alloc<UIntVar>()
                while (true) {
                    lista.mNumberBuffers = 1u
                    lista.mBuffers[0].mNumberChannels = 1u
                    lista.mBuffers[0].mDataByteSize = (maximo * porLlamada).convert()
                    lista.mBuffers[0].mData = buffer
                    paquetes.value = porLlamada.convert()
                    val r = AudioConverterFillComplexBuffer(conv, proveedorPcm, referencia.asCPointer(), paquetes.ptr, lista.ptr, descripciones)
                    val n = paquetes.value.toInt()
                    for (k in 0 until n) {
                        val d = descripciones[k]
                        val tam = d.mDataByteSize.toInt()
                        if (tam <= 0) continue
                        val datos = buffer.readBytes((d.mStartOffset + tam).toInt()).copyOfRange(d.mStartOffset.toInt(), (d.mStartOffset + tam).toInt())
                        muxer.paquete(datos)
                    }
                    if (n == 0 || r != 0) break
                }
            } finally {
                AudioConverterDispose(conv)
            }
            if (tramasPorPaquete == 0) return null
        }
    } finally {
        referencia.dispose()
        entrada.liberar()
    }
    return if (muxer.paquetes == 0) null else muxer.cerrar()
}

/**
 * El altavoz con `AVAudioPlayer`. Una nota AAC (ADTS) suena tal cual; una Ogg
 * Opus de Android se decodifica a PCM con el decodificador Opus del sistema
 * (`AudioConverter`) y se envuelve en un WAV en memoria. Nada en disco. Los
 * audios con nombre (m4a, mp3, wav, flac) los abre el propio `AVAudioPlayer`.
 *
 * Velocidad (O72): `enableRate` antes de `prepareToPlay` y `rate`; el
 * reproductor del sistema conserva el tono. La elegida se hereda en la
 * siguiente nota, como en Android.
 */
actual object Altavoz {
    private var jugador: AVAudioPlayer? = null

    /** La velocidad elegida (1x, 1,5x o 2x). */
    private var velocidad = 1f

    actual val disponible: Boolean = true

    /** Lo que abre `AVAudioPlayer` (mas Ogg Opus por `AudioConverter` y Codec2 de la malla). */
    actual val extensiones: Set<String> = setOf("aac", "m4a", "mp3", "wav", "flac", "opus", "ogg", "c2")

    actual val velocidadDisponible: Boolean = true

    /** Prepara [p] con la velocidad elegida y lo deja como el reproductor actual. */
    private fun preparar(p: AVAudioPlayer) {
        p.enableRate = true
        p.prepareToPlay()
        p.rate = velocidad
        jugador = p
    }

    actual fun cargar(bytes: ByteArray): Boolean {
        jugador?.stop()
        jugador = null
        val datos = if (LectorOgg.esOggOpus(bytes)) (opusAWav(bytes) ?: return false) else bytes
        return runCatching {
            val sesion = AVAudioSession.sharedInstance()
            sesion.setCategory(AVAudioSessionCategoryPlayback, error = null)
            sesion.setActive(true, error = null)
            val p = AVAudioPlayer(data = datos.aNSData(), error = null)
                ?: AVAudioPlayer(data = datos.aNSData(), fileTypeHint = "public.aac-audio", error = null)
                ?: return false
            preparar(p)
            true
        }.onFailure { Registro.w(TAG, "No se pudo preparar la nota", it) }.getOrDefault(false)
    }

    /** PCM en memoria → WAV en memoria → `AVAudioPlayer`, como las notas Codec2. */
    actual fun cargarPcm(pcm: FloatArray, frecuencia: Int): Boolean {
        if (pcm.isEmpty() || frecuencia !in 8_000..48_000) return false
        val bytes = ByteArray(pcm.size * 2)
        for (i in pcm.indices) {
            val x = (pcm[i].coerceIn(-1f, 1f) * 32767f).toInt()
            bytes[2 * i] = (x and 0xFF).toByte()
            bytes[2 * i + 1] = ((x shr 8) and 0xFF).toByte()
        }
        return runCatching {
            jugador?.stop()
            jugador = null
            val sesion = AVAudioSession.sharedInstance()
            sesion.setCategory(AVAudioSessionCategoryPlayback, error = null)
            sesion.setActive(true, error = null)
            val p = AVAudioPlayer(data = wavDePcm16Ios(bytes, frecuencia).aNSData(), error = null) ?: return false
            preparar(p)
            true
        }.onFailure { Registro.w(TAG, "No se pudo preparar la voz sintética", it) }.getOrDefault(false)
    }

    actual fun aPcm16k(bytes: ByteArray): FloatArray? {
        if (!LectorOgg.esOggOpus(bytes)) return null
        val (pcm, canales) = opusAPcm48(bytes) ?: return null
        return es.secureaudit.p2pmsg.traduccion.AudioVoz.de48kLe(pcm, canales)
    }

    actual fun reanudar() {
        jugador?.play()
    }

    actual fun pausar() {
        jugador?.pause()
    }

    actual fun sonando(): Boolean = jugador?.playing == true

    actual fun posicionMs(): Int = ((jugador?.currentTime ?: 0.0) * 1000).toInt()

    actual fun duracionMs(): Int = ((jugador?.duration ?: 0.0) * 1000).toInt()

    actual fun ponerVelocidad(v: Float): Boolean {
        velocidad = v.coerceIn(0.5f, 2f)
        // `rate` no arranca ni para: si estaba en pausa, sigue en pausa.
        jugador?.rate = velocidad
        return true
    }

    /** Una nota Codec2 recibida por la malla: PCV2 → PCM 16 kHz → WAV → AVAudioPlayer. */
    actual fun cargarCodec2(cuerpoPcv2: ByteArray): Boolean {
        val nota = es.secureaudit.p2pmsg.protocol.VozMalla.decode(cuerpoPcv2) ?: return false
        val pcm = codec2Descodificar(nota.tramas, nota.modo) ?: return false
        if (pcm.isEmpty()) return false
        val wav = wavDePcm16Ios(pcm, 16_000)
        return runCatching {
            jugador?.stop()
            val p = AVAudioPlayer(data = wav.aNSData(), error = null)
            preparar(p)
            true
        }.onFailure { Registro.w(TAG, "No se pudo preparar la nota Codec2", it) }.getOrDefault(false)
    }
}

// ---------------- Codec2 por cinterop (libprivchat_arti.a) ----------------

/** Codifica PCM 16 kHz mono LE a tramas Codec2 por la frontera C. Null si falla. */
private fun codec2Codificar(pcm: ByteArray, modo: Int): ByteArray? {
    if (pcm.isEmpty()) return null
    return kotlinx.cinterop.memScoped {
        val outLen = alloc<platform.posix.size_tVar>()
        pcm.usePinned { pin ->
            val ptr = es.secureaudit.codec2.privchat_codec2_codificar(
                pin.addressOf(0).reinterpret(), pcm.size.convert(), modo, outLen.ptr,
            ) ?: return@memScoped null
            val n = outLen.value.toInt()
            val out = ByteArray(n) { ptr[it].toByte() }
            es.secureaudit.codec2.privchat_codec2_free(ptr, n.convert())
            out
        }
    }
}

/** Descodifica tramas Codec2 a PCM 16 kHz mono LE. Null si falla. */
private fun codec2Descodificar(frames: ByteArray, modo: Int): ByteArray? {
    if (frames.isEmpty()) return null
    return kotlinx.cinterop.memScoped {
        val outLen = alloc<platform.posix.size_tVar>()
        frames.usePinned { pin ->
            val ptr = es.secureaudit.codec2.privchat_codec2_descodificar(
                pin.addressOf(0).reinterpret(), frames.size.convert(), modo, outLen.ptr,
            ) ?: return@memScoped null
            val n = outLen.value.toInt()
            val out = ByteArray(n) { ptr[it].toByte() }
            es.secureaudit.codec2.privchat_codec2_free(ptr, n.convert())
            out
        }
    }
}

/** Envuelve PCM de 16 bits mono LE en una cabecera WAV mínima. */
private fun wavDePcm16Ios(pcm: ByteArray, tasa: Int): ByteArray {
    fun i32(v: Int) = byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte(), ((v shr 16) and 0xFF).toByte(), ((v shr 24) and 0xFF).toByte())
    fun i16(v: Int) = byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte())
    val cab = "RIFF".encodeToByteArray() + i32(36 + pcm.size) + "WAVE".encodeToByteArray() +
        "fmt ".encodeToByteArray() + i32(16) + i16(1) + i16(1) + i32(tasa) + i32(tasa * 2) + i16(2) + i16(16) +
        "data".encodeToByteArray() + i32(pcm.size)
    return cab + pcm
}

// ---------------- Ogg Opus -> PCM -> WAV, con el decodificador del sistema ----------------

/** Lo que el proveedor de entrada del conversor necesita entre llamadas. */
private class EntradaOpus(val paquetes: List<ByteArray>, val canales: Int) {
    var indice = 0
    var memoria: CPointer<ByteVar>? = null
    val descripcion = nativeHeap.alloc<AudioStreamPacketDescription>()

    fun liberar() {
        memoria?.let { nativeHeap.free(it) }
        memoria = null
        nativeHeap.free(descripcion)
    }
}

/** El proveedor de paquetes de `AudioConverterFillComplexBuffer`: uno por llamada; cero paquetes es el final. */
private val proveedorOpus = staticCFunction {
        _: AudioConverterRef?,
        ioPaquetes: CPointer<UIntVar>?,
        ioDatos: CPointer<AudioBufferList>?,
        ioDescripciones: CPointer<CPointerVar<AudioStreamPacketDescription>>?,
        usuario: COpaquePointer?,
    ->
    val entrada = usuario!!.asStableRef<EntradaOpus>().get()
    if (entrada.indice >= entrada.paquetes.size) {
        ioPaquetes!!.pointed.value = 0u
        return@staticCFunction 0
    }
    val paquete = entrada.paquetes[entrada.indice++]
    entrada.memoria?.let { nativeHeap.free(it) }
    val mem = nativeHeap.allocArray<ByteVar>(paquete.size.coerceAtLeast(1))
    if (paquete.isNotEmpty()) paquete.usePinned { memcpy(mem, it.addressOf(0), paquete.size.convert()) }
    entrada.memoria = mem
    ioPaquetes!!.pointed.value = 1u
    val lista = ioDatos!!.pointed
    lista.mNumberBuffers = 1u
    lista.mBuffers[0].mData = mem
    lista.mBuffers[0].mDataByteSize = paquete.size.convert()
    lista.mBuffers[0].mNumberChannels = entrada.canales.convert()
    entrada.descripcion.mStartOffset = 0
    entrada.descripcion.mVariableFramesInPacket = 0u
    entrada.descripcion.mDataByteSize = paquete.size.convert()
    ioDescripciones?.pointed?.value = entrada.descripcion.ptr
    0
}

/** Una nota Ogg Opus decodificada a un WAV (PCM 16 bits, 48 kHz) en memoria; null si no se puede. */
private fun opusAWav(ogg: ByteArray): ByteArray? = opusAPcm48(ogg)?.let { (pcm, canales) -> wavDePcm(pcm, canales, 48_000) }

/** Una nota Ogg Opus decodificada a PCM de 16 bits LE a 48 kHz, con sus canales; null si no se puede. */
private fun opusAPcm48(ogg: ByteArray): Pair<ByteArray, Int>? {
    val paquetes = LectorOgg.paquetes(ogg) ?: return null
    val (canales, preSkip) = LectorOgg.cabecera(paquetes[0]) ?: return null
    if (canales !in 1..2) return null
    val audio = paquetes.drop(2).filter { it.isNotEmpty() }
    if (audio.isEmpty()) return null
    val muestrasPorPaquete = LectorOgg.muestrasDePaquete(audio[0]).takeIf { it > 0 } ?: 960
    val pcm = SumideroEnMemoria(audio.size * muestrasPorPaquete * canales * 2)
    val entrada = EntradaOpus(audio, canales)
    val referencia = StableRef.create(entrada)
    try {
        memScoped {
            val formatoEntrada = alloc<AudioStreamBasicDescription>().apply {
                mSampleRate = 48_000.0
                mFormatID = kAudioFormatOpus
                mFormatFlags = 0u
                mBytesPerPacket = 0u
                mFramesPerPacket = muestrasPorPaquete.convert()
                mBytesPerFrame = 0u
                mChannelsPerFrame = canales.convert()
                mBitsPerChannel = 0u
            }
            val formatoSalida = alloc<AudioStreamBasicDescription>().apply {
                mSampleRate = 48_000.0
                mFormatID = kAudioFormatLinearPCM
                mFormatFlags = kAudioFormatFlagIsSignedInteger or kAudioFormatFlagIsPacked
                mBytesPerPacket = (2 * canales).convert()
                mFramesPerPacket = 1u
                mBytesPerFrame = (2 * canales).convert()
                mChannelsPerFrame = canales.convert()
                mBitsPerChannel = 16u
            }
            val conversor = alloc<AudioConverterRefVar>()
            val estado = AudioConverterNew(formatoEntrada.ptr, formatoSalida.ptr, conversor.ptr)
            if (estado != 0) {
                Registro.w(TAG, "El sistema no crea el decodificador Opus (estado $estado)")
                return null
            }
            try {
                val capacidad = 4096
                val bytesPorTrama = 2 * canales
                val buffer = allocArray<ByteVar>(capacidad * bytesPorTrama)
                val lista = alloc<AudioBufferList>()
                val tramas = alloc<UIntVar>()
                while (true) {
                    lista.mNumberBuffers = 1u
                    lista.mBuffers[0].mNumberChannels = canales.convert()
                    lista.mBuffers[0].mDataByteSize = (capacidad * bytesPorTrama).convert()
                    lista.mBuffers[0].mData = buffer
                    tramas.value = capacidad.convert()
                    val r = AudioConverterFillComplexBuffer(conversor.value, proveedorOpus, referencia.asCPointer(), tramas.ptr, lista.ptr, null)
                    val obtenidas = tramas.value.toInt()
                    if (obtenidas > 0) {
                        val bytes = buffer.readBytes(obtenidas * bytesPorTrama)
                        pcm.write(bytes, 0, bytes.size)
                    }
                    if (obtenidas == 0 || r != 0) break
                }
            } finally {
                AudioConverterDispose(conversor.value)
            }
        }
    } finally {
        referencia.dispose()
        entrada.liberar()
    }
    val todo = pcm.toByteArray()
    // El pre-skip del OpusHead son muestras de relleno del codificador (RFC 7845 §4.2).
    val saltar = (preSkip * canales * 2).coerceAtMost(todo.size)
    if (todo.size - saltar <= 0) return null
    return todo.copyOfRange(saltar, todo.size) to canales
}


// ---------------- Archivos grandes: la copia del selector, conservada ----------------

private fun carpetaSalientes(): Fichero = Fichero(RutasIos.porDefecto().getPath() + "/salientes")

/**
 * Muda la copia del selector a `<perfil>/salientes/<epoch>-<azar>/<nombre>`:
 * dentro del perfil, que esta protegido con `NSFileProtectionComplete` y
 * fuera de la copia de iCloud. El nombre original se conserva porque es el
 * que ve el otro. La marca de tiempo del nombre de la carpeta sirve para
 * limpiar las que ya nadie usa.
 */
actual fun conservarParaEnvio(f: Fichero): Fichero {
    val azar = CryptoPrimitives.randomBytes(6).joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
    val dir = Fichero(carpetaSalientes().getPath() + "/" + NSDate().timeIntervalSince1970.toLong() + "-" + azar)
    dir.mkdirs()
    protegerRuta(dir.getPath())
    val destino = Fichero(dir.getPath() + "/" + f.getName())
    if (f.renameTo(destino)) return destino
    // Otro volumen (no deberia en iOS): se copia.
    return if (NSFileManager.defaultManager.copyItemAtPath(f.getPath(), toPath = destino.getPath(), error = null)) destino else f
}

/**
 * Borra las carpetas de salientes que no usa ninguna transferencia activa y
 * tienen mas de siete dias. Una transferencia rendida puede reanudarse, asi
 * que se deja una semana de margen antes de borrar su origen.
 */
actual fun limpiarSalientes(servicios: ServiciosEscritorio) {
    val raiz = carpetaSalientes()
    val carpetas = raiz.hijos() ?: return
    val enUso = runCatching { servicios.ajustes.transferenciasActivas("outgoing").mapNotNull { it.origen } }.getOrDefault(emptyList())
    val ahora = NSDate().timeIntervalSince1970.toLong()
    for (c in carpetas) {
        if (enUso.any { it.startsWith(c.getPath() + "/") }) continue
        val creada = c.getName().substringBefore('-').toLongOrNull() ?: continue
        if (ahora - creada > 7 * 24 * 3600) c.borrarRecursivo()
    }
}
