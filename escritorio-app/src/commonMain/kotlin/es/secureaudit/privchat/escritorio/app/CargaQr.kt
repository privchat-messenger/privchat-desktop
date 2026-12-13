package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.comun.deLatin1

/**
 * Lo que lleva un QR leído por el lector de Apple, sacado de los **bytes
 * crudos** del código (`CIQRCodeDescriptor.errorCorrectedPayload`) y no del
 * texto que da Apple (`stringValue`, `messageString`).
 *
 * Por qué (15-11-2026): el texto de Apple **se corta en el primer byte 00**.
 * Una invitación compacta (`PCK`) lleva 48 bytes al azar (el id y el hash de
 * la identidad), y uno de ellos es 00 en una de cada seis, más o menos: el
 * iPhone leía 27 caracteres de 115 y no emparejaba. Medido en el Mac con
 * CoreImage sobre el QR real de un Android; el descriptor sí trae los 115.
 *
 * La regla de salida es la de Android y el PC (ZXing con ISO-8859-1): si lo
 * que trae es binario, un carácter por byte ([deLatin1]), que es lo que
 * esperan `Invitation.leer` y compañía. Si es texto UTF-8 limpio (un enlace,
 * una dirección de Monero), el texto tal cual.
 */
internal object CargaQr {

    /**
     * El texto del QR a partir de su carga corregida ([carga], sin la
     * corrección de errores) y de su versión (1-40). [deApple] es el texto
     * de Apple, que se devuelve si la carga no se entiende (un modo raro,
     * kanji, una carga incompleta): peor eso que nada.
     */
    fun texto(carga: ByteArray?, version: Int, deApple: String?): String? {
        val bytes = carga?.let { bytes(it, version) } ?: return deApple
        if (bytes.isEmpty()) return deApple
        return utf8Limpio(bytes) ?: deLatin1(bytes)
    }

    /**
     * Los datos de los segmentos del QR, uno detrás de otro: los de bytes tal
     * cual, los numéricos y alfanuméricos en ASCII. Null si hay un modo que
     * no se sabe leer o la carga acaba a mitad de un segmento.
     */
    fun bytes(carga: ByteArray, version: Int): ByteArray? {
        if (version !in 1..40) return null
        val bits = Bits(carga)
        val salida = ArrayList<Byte>(carga.size)
        while (bits.quedan() >= 4) {
            when (bits.leer(4)) {
                0b0000 -> break // terminador
                0b0111 -> { // ECI: solo cambia el juego de caracteres; los bytes no
                    val primero = bits.leer(8) ?: return null
                    when {
                        primero and 0x80 == 0 -> Unit
                        primero and 0xC0 == 0x80 -> bits.leer(8) ?: return null
                        primero and 0xE0 == 0xC0 -> bits.leer(16) ?: return null
                        else -> return null
                    }
                }
                0b0100 -> { // bytes
                    val n = bits.leer(if (version <= 9) 8 else 16) ?: return null
                    repeat(n) { salida.add((bits.leer(8) ?: return null).toByte()) }
                }
                0b0001 -> { // numérico: tres cifras en 10 bits, dos en 7, una en 4
                    var n = bits.leer(if (version <= 9) 10 else if (version <= 26) 12 else 14) ?: return null
                    while (n > 0) {
                        val cifras = minOf(n, 3)
                        val v = bits.leer(when (cifras) { 3 -> 10; 2 -> 7; else -> 4 }) ?: return null
                        v.toString().padStart(cifras, '0').forEach { salida.add(it.code.toByte()) }
                        n -= cifras
                    }
                }
                0b0010 -> { // alfanumérico: dos caracteres en 11 bits, uno en 6
                    var n = bits.leer(if (version <= 9) 9 else if (version <= 26) 11 else 13) ?: return null
                    while (n > 0) {
                        if (n >= 2) {
                            val v = bits.leer(11) ?: return null
                            if (v / 45 >= 45) return null
                            salida.add(ALFANUMERICO[v / 45].code.toByte())
                            salida.add(ALFANUMERICO[v % 45].code.toByte())
                            n -= 2
                        } else {
                            val v = bits.leer(6) ?: return null
                            if (v >= 45) return null
                            salida.add(ALFANUMERICO[v].code.toByte())
                            n -= 1
                        }
                    }
                }
                else -> return null // kanji, estructurado, FNC1: no los pintamos nosotros
            }
        }
        return salida.toByteArray()
    }

    private const val ALFANUMERICO = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ $%*+-./:"

    /** El texto si [bytes] es UTF-8 válido sin caracteres de control (salvo tab y saltos); si no, null. */
    private fun utf8Limpio(bytes: ByteArray): String? {
        if (bytes.any { val v = it.toInt() and 0xff; (v < 0x20 && v != 0x09 && v != 0x0A && v != 0x0D) || v == 0x7F }) return null
        val texto = runCatching { bytes.decodeToString(throwOnInvalidSequence = true) }.getOrNull() ?: return null
        return texto.takeIf { t -> t.none { it.code in 0x80..0x9F } }
    }

    /** Lector de bits de mayor a menor, como van en el QR. */
    private class Bits(private val datos: ByteArray) {
        private var pos = 0
        fun quedan(): Int = datos.size * 8 - pos
        fun leer(n: Int): Int? {
            if (n > quedan()) return null
            var v = 0
            repeat(n) {
                val b = (datos[pos ushr 3].toInt() ushr (7 - (pos and 7))) and 1
                v = (v shl 1) or b
                pos++
            }
            return v
        }
    }
}
