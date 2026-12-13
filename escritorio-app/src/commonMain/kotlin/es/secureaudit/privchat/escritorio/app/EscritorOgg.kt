package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.comun.SumideroEnMemoria
import kotlin.random.Random

/*
 * El Ogg de las notas de voz, portado de `Ogg.kt` de Android byte a byte: las
 * mismas cabeceras (`OpusHead`, `OpusTags` con «PrivChat»), el mismo CRC, el
 * mismo pre-skip y el mismo volcado de paginas (una cada 50 paquetes, o antes
 * si la tabla de segmentos se llena). Asi una nota grabada en el iPhone o en el
 * PC es indistinguible de una grabada en Android. En memoria: sin disco.
 */

internal object Ogg {
    /** Las posiciones de granulo de Opus van siempre a 48 kHz (RFC 7845 §4). */
    const val TASA_GRANULO = 48_000

    /** Pre-skip por defecto de libopus: 6,5 ms de lookahead a 48 kHz. */
    const val PRE_SKIP_POR_DEFECTO = 312

    private const val BOS = 0x02
    private const val EOS = 0x04

    /** CRC-32 de Ogg: polinomio 0x04C11DB7, sin reflexion, sin XOR final, inicio 0. */
    private val TABLA_CRC = IntArray(256).also { tabla ->
        for (i in 0 until 256) {
            var r = i shl 24
            for (j in 0 until 8) {
                r = if (r and 0x80000000.toInt() != 0) (r shl 1) xor 0x04C11DB7 else r shl 1
            }
            tabla[i] = r
        }
    }

    fun crc(datos: ByteArray): Int {
        var c = 0
        for (b in datos) c = (c shl 8) xor TABLA_CRC[((c ushr 24) xor (b.toInt() and 0xFF)) and 0xFF]
        return c
    }

    private fun SumideroEnMemoria.le16(v: Int) { write(v and 0xFF); write((v shr 8) and 0xFF) }
    private fun SumideroEnMemoria.le32(v: Int) { for (i in 0 until 4) write((v shr (8 * i)) and 0xFF) }
    private fun SumideroEnMemoria.le64(v: Long) { for (i in 0 until 8) write(((v shr (8 * i)) and 0xFF).toInt()) }
    private fun SumideroEnMemoria.ascii(t: String) = t.forEach { write(it.code) }

    /** Cabecera `OpusHead` (RFC 7845 §5.1): 19 bytes, familia de mapeo 0. */
    fun opusHead(canales: Int, preSkip: Int, tasaEntrada: Int): ByteArray = SumideroEnMemoria(19).apply {
        ascii("OpusHead"); write(1); write(canales); le16(preSkip); le32(tasaEntrada); le16(0); write(0)
    }.toByteArray()

    /** `OpusTags` sin comentarios; el vendor es obligatorio. */
    fun opusTags(): ByteArray = SumideroEnMemoria(28).apply {
        ascii("OpusTags"); le32(8); ascii("PrivChat"); le32(0)
    }.toByteArray()

    /** Una pagina: cabecera de 27 bytes, tabla de segmentos y datos; el CRC con su campo a cero y pegado despues. */
    fun pagina(paquetes: List<ByteArray>, granulo: Long, serie: Int, numero: Int, bos: Boolean, eos: Boolean): ByteArray {
        val lacing = ArrayList<Int>()
        for (p in paquetes) {
            var n = p.size
            while (n >= 255) { lacing.add(255); n -= 255 }
            lacing.add(n)
        }
        require(lacing.size <= 255) { "demasiados segmentos para una pagina Ogg" }
        val s = SumideroEnMemoria(27 + lacing.size + paquetes.sumOf { it.size })
        s.ascii("OggS"); s.write(0); s.write((if (bos) BOS else 0) or (if (eos) EOS else 0))
        s.le64(granulo); s.le32(serie); s.le32(numero); s.le32(0)
        s.write(lacing.size)
        for (l in lacing) s.write(l)
        for (p in paquetes) s.write(p, 0, p.size)
        val bytes = s.toByteArray()
        val c = crc(bytes)
        for (i in 0 until 4) bytes[22 + i] = ((c shr (8 * i)) and 0xFF).toByte()
        return bytes
    }
}

/** Acumula paquetes Opus en un flujo Ogg en memoria, como `MuxerOgg` de Android. */
internal class MuxerOgg(canales: Int = 1, tasaEntrada: Int = 16_000) {
    private val salida = SumideroEnMemoria(64 * 1024)
    private val serie = Random.nextInt()
    private var numeroPagina = 0
    private var granulo = 0L
    private val pendientes = ArrayList<ByteArray>()
    private var segmentosPendientes = 0
    var paquetes: Int = 0
        private set

    init {
        escribir(listOf(Ogg.opusHead(canales, Ogg.PRE_SKIP_POR_DEFECTO, tasaEntrada)), 0, bos = true, eos = false)
        escribir(listOf(Ogg.opusTags()), 0, bos = false, eos = false)
    }

    fun paquete(datos: ByteArray) {
        val segmentos = datos.size / 255 + 1
        if (segmentosPendientes + segmentos > 255) volcar(eos = false)
        pendientes.add(datos)
        segmentosPendientes += segmentos
        granulo += LectorOgg.muestrasDePaquete(datos)
        paquetes++
        if (pendientes.size >= 50) volcar(eos = false)
    }

    fun cerrar(): ByteArray {
        volcar(eos = true)
        return salida.toByteArray()
    }

    private fun volcar(eos: Boolean) {
        if (pendientes.isEmpty() && !eos) return
        escribir(pendientes.toList(), granulo, bos = false, eos = eos)
        pendientes.clear()
        segmentosPendientes = 0
    }

    private fun escribir(paquetes: List<ByteArray>, granulo: Long, bos: Boolean, eos: Boolean) {
        val p = Ogg.pagina(paquetes, granulo, serie, numeroPagina++, bos, eos)
        salida.write(p, 0, p.size)
    }
}

/** Un WAV (PCM 16 bits) alrededor de unas muestras: lo que reproducen los reproductores del sistema. */
internal fun wavDePcm(pcm: ByteArray, canales: Int, tasa: Int): ByteArray {
    val s = SumideroEnMemoria(44 + pcm.size)
    fun ascii(t: String) = t.forEach { s.write(it.code) }
    fun le32(v: Int) { for (i in 0 until 4) s.write((v shr (8 * i)) and 0xFF) }
    fun le16(v: Int) { s.write(v and 0xFF); s.write((v shr 8) and 0xFF) }
    ascii("RIFF"); le32(36 + pcm.size); ascii("WAVE")
    ascii("fmt "); le32(16); le16(1); le16(canales); le32(tasa); le32(tasa * canales * 2); le16(canales * 2); le16(16)
    ascii("data"); le32(pcm.size)
    s.write(pcm, 0, pcm.size)
    return s.toByteArray()
}
