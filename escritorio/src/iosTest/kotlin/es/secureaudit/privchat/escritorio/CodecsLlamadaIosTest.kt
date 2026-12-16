package es.secureaudit.privchat.escritorio

import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Los códecs de las llamadas del iPhone en el simulador (docs/diseno-videollamadas.md
 * §15.4, §15.7): el Opus de Apple a tasa constante y el H.264 de VideoToolbox
 * por la frontera C. Micro y cámara no se pueden probar aquí.
 */
class CodecsLlamadaIosTest {

    @Test
    fun elOpusDelSistemaDaTramasDeTasaConstanteQueSeDescodifican() {
        val cod = CodificadorOpusLlamada()
        val dec = DecodificadorOpusLlamada()
        try {
            val tamanos = mutableListOf<Int>()
            var energia = 0.0
            for (t in 0 until 150) {
                val pcm = ByteArray(640)
                for (k in 0 until 320) {
                    val s = (t * 320 + k) / 16000.0
                    val v = (9000 * sin(2 * PI * (180 + 120 * sin(2 * PI * 3 * s)) * s)).toInt()
                    pcm[2 * k] = v.toByte()
                    pcm[2 * k + 1] = (v shr 8).toByte()
                }
                val p = cod.codificar(pcm) ?: continue
                tamanos += p.size
                val salida = dec.descodificar(p)
                assertEquals(640, salida.size)
                for (k in 0 until 320) {
                    val v = ((salida[2 * k].toInt() and 0xff) or (salida[2 * k + 1].toInt() shl 8)).toShort().toDouble()
                    energia += v * v
                }
            }
            println("[opus-ios] paquetes=${tamanos.size} min=${tamanos.minOrNull()} max=${tamanos.maxOrNull()} energia=${energia / (tamanos.size * 320)}")
            assertTrue(tamanos.size >= 145, "salen casi todas: ${tamanos.size}")
            assertTrue(tamanos.all { it in 1..32 }, "todas caben en la trama de la llamada: $tamanos")
            assertTrue(tamanos.toSet().size == 1, "tasa constante: $tamanos")
            assertTrue(energia > 0, "la voz vuelve")
            assertEquals(640, dec.descodificar(null).size, "una trama perdida es silencio")
        } finally {
            cod.cerrar()
            dec.cerrar()
        }
    }

    @Test
    fun elH264DeVideoToolboxVaYVuelve() {
        val cod = H264Ios.codificadorCrear(320, 240, 15, 140_000)
        assertTrue(cod != 0L, "codificador")
        val dec = H264Ios.decodificadorCrear()
        assertTrue(dec != 0L, "decodificador")
        try {
            var claves = 0
            var pintados = 0
            for (k in 0 until 45) {
                val nv12 = ByteArray(320 * 240 * 3 / 2) { 128.toByte() }
                for (i in 0 until 320 * 240) nv12[i] = ((i % 320 + k * 5) % 256).toByte()
                val r = H264Ios.codificar(cod, nv12, k == 20) ?: continue
                if (r[0].toInt() != 0) {
                    claves++
                    // 00 00 00 01 + NAL de tipo 7: el SPS delante del clave.
                    assertEquals(7, r[5].toInt() and 0x1f, "clave con SPS delante")
                }
                val img = H264Ios.decodificar(dec, r.copyOfRange(1, r.size)) ?: continue
                val w = ((img[0].toInt() and 0xff) shl 24) or ((img[1].toInt() and 0xff) shl 16) or ((img[2].toInt() and 0xff) shl 8) or (img[3].toInt() and 0xff)
                val h = ((img[4].toInt() and 0xff) shl 24) or ((img[5].toInt() and 0xff) shl 16) or ((img[6].toInt() and 0xff) shl 8) or (img[7].toInt() and 0xff)
                assertEquals(320, w)
                assertEquals(240, h)
                assertEquals(8 + 320 * 240 * 4, img.size)
                pintados++
            }
            println("[h264-ios] claves=$claves pintados=$pintados")
            assertTrue(claves >= 2, "el primero y el pedido salen clave")
            assertTrue(pintados >= 40, "pintados=$pintados")
        } finally {
            H264Ios.cerrar(cod)
            H264Ios.cerrar(dec)
        }
    }
}
