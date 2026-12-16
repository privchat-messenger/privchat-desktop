package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.Camara
import es.secureaudit.privchat.escritorio.H264Nativo
import es.secureaudit.privchat.llamada.EncuadreVideo
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * El vídeo del escritorio (docs/diseno-videollamadas.md §15.7) desde Kotlin:
 * el H.264 del sistema por la biblioteca nativa, el decodificador de
 * [MediosVideoJvm] y la imagen para Compose. Solo donde hay H.264 del sistema
 * (Windows, o Linux con GStreamer y H.264); en el resto se salta.
 */
class VideoPcJvmTest {

    /** El giro que viaja con el fotograma endereza la imagen en el sentido de las agujas del reloj. */
    @Test
    fun elGiroEnderezaLaImagen() {
        // 2×1: rojo a la izquierda, verde a la derecha.
        val rgba = byteArrayOf(-1, 0, 0, -1, 0, -1, 0, -1)
        val rojo = 0xFFFF0000.toInt()
        val verde = 0xFF00FF00.toInt()
        argbEnderezado(rgba, 0, 2, 1, 0).let { assertTrue(it.ancho == 2 && it.argb.contentEquals(intArrayOf(rojo, verde))) }
        // 90°: lo de la izquierda queda arriba.
        argbEnderezado(rgba, 0, 2, 1, 90).let { assertTrue(it.ancho == 1 && it.alto == 2 && it.argb.contentEquals(intArrayOf(rojo, verde))) }
        // 270°: lo de la izquierda queda abajo.
        argbEnderezado(rgba, 0, 2, 1, 270).let { assertTrue(it.ancho == 1 && it.alto == 2 && it.argb.contentEquals(intArrayOf(verde, rojo))) }
        argbEnderezado(rgba, 0, 2, 1, 180).let { assertTrue(it.argb.contentEquals(intArrayOf(verde, rojo))) }
    }

    @Test
    fun delH264DelSistemaALaImagenDeLaPantalla() {
        assumeTrue("sin H.264 del sistema en esta plataforma", H264Nativo.puedeCodificar && H264Nativo.puedeVer)
        println("[video-pc] webcams: ${runCatching { Camara.disponibles() }.getOrDefault(emptyList())}")
        val cod = H264Nativo.codificadorCrear(320, 240, 15, 140_000)
        assertTrue(cod != 0L)
        val m = MediosVideoJvm()
        try {
            var claves = 0
            for (k in 0 until 30) {
                val nv12 = ByteArray(320 * 240 * 3 / 2) { 128.toByte() }
                for (i in 0 until 320 * 240) nv12[i] = ((i % 320 + k * 5) % 256).toByte()
                val r = H264Nativo.codificar(cod, nv12, false) ?: continue
                val clave = r[0].toInt() != 0
                if (clave) claves++
                m.pintar(EncuadreVideo.Fotograma(k.toLong(), clave, 0, r.copyOfRange(1, r.size)))
            }
            assertTrue("al menos un clave", claves >= 1)
            val fin = System.currentTimeMillis() + 5000
            while (m.remota.value == null && System.currentTimeMillis() < fin) Thread.sleep(50)
            val img = m.remota.value
            assertTrue("sale una imagen para la pantalla", img != null && img.width == 320 && img.height == 240)
        } finally {
            m.parar()
            H264Nativo.cerrar(cod)
        }
    }
}
