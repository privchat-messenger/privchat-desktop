@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.convert
import kotlinx.cinterop.free
import kotlinx.cinterop.get
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.AudioToolbox.AudioConverterDispose
import platform.AudioToolbox.AudioConverterFillComplexBuffer
import platform.AudioToolbox.AudioConverterNew
import platform.AudioToolbox.AudioConverterRef
import platform.AudioToolbox.AudioConverterRefVar
import platform.AudioToolbox.AudioConverterSetProperty
import platform.AudioToolbox.kAudioCodecBitRateControlMode_Constant
import platform.AudioToolbox.kAudioCodecPropertyBitRateControlMode
import platform.AudioToolbox.kAudioConverterEncodeBitRate
import platform.CoreAudioTypes.AudioBufferList
import platform.CoreAudioTypes.AudioStreamBasicDescription
import platform.CoreAudioTypes.AudioStreamPacketDescription
import platform.CoreAudioTypes.kAudioFormatFlagIsPacked
import platform.CoreAudioTypes.kAudioFormatFlagIsSignedInteger
import platform.CoreAudioTypes.kAudioFormatLinearPCM
import platform.CoreAudioTypes.kAudioFormatOpus
import platform.posix.memcpy

/**
 * Los códecs de una llamada en el iPhone (docs/diseno-videollamadas.md §15.4 y
 * §15.7), los del sistema, sin micro ni cámara (eso va en la app): así se
 * prueban en el simulador.
 *
 * - **Voz**: el Opus de Apple (`AudioConverter`) a 16 kHz, tramas de 20 ms y
 *   **12 kbit/s de tasa constante**: 30 B por trama, como Concentus en Android
 *   y en el PC. Comprobado el 08-11 en el Mac: con la tasa constante, 30 B
 *   siempre; sin ella, de 7 a 42 B (pasaría del tope de 32 de la llamada, y la
 *   tasa seguiría al habla). Concentus descodifica lo de Apple y al revés.
 * - **Vídeo**: VideoToolbox por la biblioteca de Rust (`pa_h264_*`), el mismo
 *   código que el escritorio de macOS, cruzado con Windows y Linux.
 */
object CodecsLlamadaIos {
    const val MUESTRAS = 320
}

private const val ESTADO_SIN_DATOS = 0x6E6F6474 // 'nodt': «no hay más por ahora»

/** Lo que el conversor pide: una trama de PCM o un paquete Opus, una sola vez. */
private class Entrada {
    var datos: ByteArray? = null
    var memoria: CPointer<ByteVar>? = null
    val descripcion = nativeHeap.alloc<AudioStreamPacketDescription>()
    var esPaquete = false

    fun liberar() {
        memoria?.let { nativeHeap.free(it) }
        memoria = null
        nativeHeap.free(descripcion)
    }
}

private val proveedor = staticCFunction {
        _: AudioConverterRef?,
        ioPaquetes: CPointer<UIntVar>?,
        ioDatos: CPointer<AudioBufferList>?,
        ioDescripciones: CPointer<CPointerVar<AudioStreamPacketDescription>>?,
        usuario: COpaquePointer?,
    ->
    val e = usuario!!.asStableRef<Entrada>().get()
    val d = e.datos
    if (d == null) {
        ioPaquetes!!.pointed.value = 0u
        return@staticCFunction ESTADO_SIN_DATOS
    }
    e.datos = null
    e.memoria?.let { nativeHeap.free(it) }
    val mem = nativeHeap.allocArray<ByteVar>(d.size.coerceAtLeast(1))
    if (d.isNotEmpty()) d.usePinned { memcpy(mem, it.addressOf(0), d.size.convert()) }
    e.memoria = mem
    val lista = ioDatos!!.pointed
    lista.mNumberBuffers = 1u
    lista.mBuffers[0].mData = mem
    lista.mBuffers[0].mDataByteSize = d.size.convert()
    lista.mBuffers[0].mNumberChannels = 1u
    if (e.esPaquete) {
        ioPaquetes!!.pointed.value = 1u
        e.descripcion.mStartOffset = 0
        e.descripcion.mVariableFramesInPacket = 0u
        e.descripcion.mDataByteSize = d.size.convert()
        ioDescripciones?.pointed?.value = e.descripcion.ptr
    } else {
        ioPaquetes!!.pointed.value = (d.size / 2).convert()
    }
    0
}

private fun formatoPcm(f: AudioStreamBasicDescription) {
    f.mSampleRate = 16_000.0
    f.mFormatID = kAudioFormatLinearPCM
    f.mFormatFlags = kAudioFormatFlagIsSignedInteger or kAudioFormatFlagIsPacked
    f.mBytesPerPacket = 2u
    f.mFramesPerPacket = 1u
    f.mBytesPerFrame = 2u
    f.mChannelsPerFrame = 1u
    f.mBitsPerChannel = 16u
}

private fun formatoOpus(f: AudioStreamBasicDescription) {
    f.mSampleRate = 16_000.0
    f.mFormatID = kAudioFormatOpus
    f.mFormatFlags = 0u
    f.mBytesPerPacket = 0u
    f.mFramesPerPacket = CodecsLlamadaIos.MUESTRAS.convert()
    f.mBytesPerFrame = 0u
    f.mChannelsPerFrame = 1u
    f.mBitsPerChannel = 0u
}

/** PCM de 16 kHz mono (640 B = 20 ms) → un paquete Opus de 30 B. */
class CodificadorOpusLlamada {
    private val entrada = Entrada()
    private val ref = StableRef.create(entrada)
    private val conv: AudioConverterRef
    private val salida = nativeHeap.allocArray<ByteVar>(1500)
    private val lista = nativeHeap.alloc<AudioBufferList>()
    private val paquetes = nativeHeap.alloc<UIntVar>()
    private val descripcion = nativeHeap.alloc<AudioStreamPacketDescription>()

    init {
        val fe = nativeHeap.alloc<AudioStreamBasicDescription>().also { formatoPcm(it) }
        val fs = nativeHeap.alloc<AudioStreamBasicDescription>().also { formatoOpus(it) }
        val c = nativeHeap.alloc<AudioConverterRefVar>()
        val r = AudioConverterNew(fe.ptr, fs.ptr, c.ptr)
        val creado = c.value
        nativeHeap.free(fe); nativeHeap.free(fs); nativeHeap.free(c)
        check(r == 0 && creado != null) { "el sistema no crea el codificador Opus ($r)" }
        conv = creado
        val v = nativeHeap.alloc<UIntVar>()
        v.value = 12_000u
        AudioConverterSetProperty(conv, kAudioConverterEncodeBitRate, 4u, v.ptr)
        v.value = kAudioCodecBitRateControlMode_Constant
        val rc = AudioConverterSetProperty(conv, kAudioCodecPropertyBitRateControlMode, 4u, v.ptr)
        nativeHeap.free(v)
        check(rc == 0) { "el Opus del sistema no admite tasa constante ($rc)" }
    }

    /** Null si el codificador aún no ha sacado el paquete (arranque). */
    fun codificar(pcm: ByteArray): ByteArray? {
        require(pcm.size == CodecsLlamadaIos.MUESTRAS * 2)
        entrada.datos = pcm
        entrada.esPaquete = false
        lista.mNumberBuffers = 1u
        lista.mBuffers[0].mNumberChannels = 1u
        lista.mBuffers[0].mDataByteSize = 1500u
        lista.mBuffers[0].mData = salida
        paquetes.value = 1u
        AudioConverterFillComplexBuffer(conv, proveedor, ref.asCPointer(), paquetes.ptr, lista.ptr, descripcion.ptr)
        if (paquetes.value == 0u) return null
        val n = descripcion.mDataByteSize.toInt()
        val o = descripcion.mStartOffset.toInt()
        if (n <= 0) return null
        return salida.readBytes(o + n).copyOfRange(o, o + n)
    }

    fun cerrar() {
        AudioConverterDispose(conv)
        ref.dispose()
        entrada.liberar()
        nativeHeap.free(salida); nativeHeap.free(lista); nativeHeap.free(paquetes); nativeHeap.free(descripcion)
    }
}

/** Un paquete Opus → 640 B de PCM de 16 kHz mono; sin paquete (perdido), silencio. */
class DecodificadorOpusLlamada {
    private val entrada = Entrada()
    private val ref = StableRef.create(entrada)
    private val conv: AudioConverterRef
    private val salida = nativeHeap.allocArray<ByteVar>(CodecsLlamadaIos.MUESTRAS * 2 * 4)
    private val lista = nativeHeap.alloc<AudioBufferList>()
    private val tramas = nativeHeap.alloc<UIntVar>()

    init {
        val fe = nativeHeap.alloc<AudioStreamBasicDescription>().also { formatoOpus(it) }
        val fs = nativeHeap.alloc<AudioStreamBasicDescription>().also { formatoPcm(it) }
        val c = nativeHeap.alloc<AudioConverterRefVar>()
        val r = AudioConverterNew(fe.ptr, fs.ptr, c.ptr)
        val creado = c.value
        nativeHeap.free(fe); nativeHeap.free(fs); nativeHeap.free(c)
        check(r == 0 && creado != null) { "el sistema no crea el decodificador Opus ($r)" }
        conv = creado
    }

    fun descodificar(paquete: ByteArray?): ByteArray {
        val vacio = ByteArray(CodecsLlamadaIos.MUESTRAS * 2)
        if (paquete == null || paquete.isEmpty()) return vacio
        entrada.datos = paquete
        entrada.esPaquete = true
        lista.mNumberBuffers = 1u
        lista.mBuffers[0].mNumberChannels = 1u
        lista.mBuffers[0].mDataByteSize = (CodecsLlamadaIos.MUESTRAS * 2 * 4).convert()
        lista.mBuffers[0].mData = salida
        tramas.value = CodecsLlamadaIos.MUESTRAS.convert()
        AudioConverterFillComplexBuffer(conv, proveedor, ref.asCPointer(), tramas.ptr, lista.ptr, null)
        val n = tramas.value.toInt().coerceAtMost(CodecsLlamadaIos.MUESTRAS)
        if (n <= 0) return vacio
        val pcm = salida.readBytes(n * 2)
        return if (n == CodecsLlamadaIos.MUESTRAS) pcm else pcm.copyInto(vacio)
    }

    fun cerrar() {
        AudioConverterDispose(conv)
        ref.dispose()
        entrada.liberar()
        nativeHeap.free(salida); nativeHeap.free(lista); nativeHeap.free(tramas)
    }
}

/**
 * VideoToolbox por la frontera C de Rust. Las mismas salidas que `H264Nativo`
 * del escritorio: `clave(1) | Annex-B` y `ancho(4) | alto(4) | RGBA`.
 */
object H264Ios {
    fun codificadorCrear(ancho: Int, alto: Int, fps: Int, tasa: Int): Long =
        es.secureaudit.arti.pa_h264_codificador(ancho, alto, fps, tasa)

    fun codificar(h: Long, nv12: ByteArray, clave: Boolean): ByteArray? = nv12.usePinned { p ->
        recoger(es.secureaudit.arti.pa_h264_codificar(h, p.addressOf(0).reinterpret(), nv12.size.convert(), if (clave) 1 else 0))
    }

    fun decodificadorCrear(): Long = es.secureaudit.arti.pa_h264_decodificador()

    fun decodificar(h: Long, datos: ByteArray): ByteArray? {
        if (datos.isEmpty()) return null
        return datos.usePinned { p ->
            recoger(es.secureaudit.arti.pa_h264_decodificar(h, p.addressOf(0).reinterpret(), datos.size.convert()))
        }
    }

    fun cerrar(h: Long) = es.secureaudit.arti.pa_h264_cerrar(h)

    private fun recoger(id: Long): ByteArray? {
        if (id <= 0) return null
        val n = es.secureaudit.arti.pa_resultado_tamano(id.toULong())
        if (n <= 0) return null
        val b = ByteArray(n)
        val r = b.usePinned { es.secureaudit.arti.pa_resultado(id.toULong(), it.addressOf(0).reinterpret(), n.convert()) }
        return if (r == n) b else null
    }
}
