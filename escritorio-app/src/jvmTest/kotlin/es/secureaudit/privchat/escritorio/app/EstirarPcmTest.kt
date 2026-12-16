package es.secureaudit.privchat.escritorio.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * La velocidad 1,5x/2x de las notas de voz en el PC (O72): el PCM se estira
 * en el tiempo con WSOLA. Lo que se fija con un seno de 440 Hz de dos
 * segundos, a 16 kHz (Codec2) y a 48 kHz (Opus decodificado):
 * - que la salida dura `original / velocidad`;
 * - que el tono NO cambia: la frecuencia medida por cruces por cero sigue en
 *   440 Hz (subir la tasa de muestreo, que es lo que hace
 *   `FloatControl.SAMPLE_RATE`, daria 660 y 880);
 * - que la amplitud no se hunde en las juntas de las ventanas (sin «trémolo»).
 */
class EstirarPcmTest {

    private fun seno(tasa: Int, segundos: Int, hz: Double = 440.0, canales: Int = 1): ShortArray {
        val tramas = tasa * segundos
        return ShortArray(tramas * canales) { i ->
            val t = i / canales
            (12_000 * sin(2 * PI * hz * t / tasa)).roundToInt().toShort()
        }
    }

    /** Frecuencia por cruces por cero ascendentes, en el 80 % central (sin los bordes). */
    private fun frecuencia(x: ShortArray, tasa: Int): Double {
        val desde = x.size / 10
        val hasta = x.size - x.size / 10
        var primero = -1
        var ultimo = -1
        var cruces = 0
        for (i in desde until hasta) {
            if (x[i - 1] < 0 && x[i] >= 0) {
                if (primero < 0) primero = i
                ultimo = i
                cruces++
            }
        }
        assertTrue("sin cruces por cero", cruces > 10)
        return (cruces - 1).toDouble() * tasa / (ultimo - primero)
    }

    /** El pico mas bajo de cada tramo de 10 ms (en el 80 % central): si se hunde, las juntas no encajan. */
    private fun picoMinimo(x: ShortArray, tasa: Int): Int {
        val paso = tasa / 100
        var minimo = Int.MAX_VALUE
        var j = x.size / 10
        while (j + paso < x.size - x.size / 10) {
            var pico = 0
            for (i in j until j + paso) pico = maxOf(pico, abs(x[i].toInt()))
            minimo = minOf(minimo, pico)
            j += paso
        }
        return minimo
    }

    @Test
    fun aVelocidadMayorDuraMenosYConservaElTono() {
        for (tasa in intArrayOf(16_000, 48_000)) {
            val original = seno(tasa, 2)
            assertEquals(440.0, frecuencia(original, tasa), 2.0)
            for (v in floatArrayOf(1.5f, 2f)) {
                val estirado = EstirarPcm.estirar(original, canales = 1, tasa = tasa, velocidad = v)
                val esperado = original.size / v
                assertEquals("duracion a ${v}x y $tasa Hz", esperado, estirado.size.toFloat(), esperado * 0.01f)
                val f = frecuencia(estirado, tasa)
                assertEquals("tono a ${v}x y $tasa Hz (medido $f)", 440.0, f, 440.0 * 0.02)
                assertTrue("la amplitud se hunde a ${v}x y $tasa Hz", picoMinimo(estirado, tasa) > 12_000 * 0.8)
            }
        }
    }

    @Test
    fun estereoConservaCanalesDuracionYTono() {
        val tasa = 48_000
        val original = seno(tasa, 2, canales = 2)
        val estirado = EstirarPcm.estirar(original, canales = 2, tasa = tasa, velocidad = 1.5f)
        assertEquals(0, estirado.size % 2)
        assertEquals(original.size / 2 / 1.5f, estirado.size / 2f, original.size / 2 * 0.01f)
        val izquierdo = ShortArray(estirado.size / 2) { estirado[2 * it] }
        assertEquals(440.0, frecuencia(izquierdo, tasa), 440.0 * 0.02)
    }

    /** O72: en el PC solo van a la burbuja los audios que sabe sonar (Ogg Opus y Codec2); el resto, fichero. */
    @Test
    fun enElPcLaBurbujaEsParaOpusYCodec2() {
        assertTrue(sePuedeOirAqui("nota-voz-20261113-101010.opus"))
        assertTrue(sePuedeOirAqui("entrevista.OGG"))
        assertTrue(sePuedeOirAqui("nota-voz-20261113-101010.c2"))
        for (n in listOf("cancion.mp3", "grabacion.m4a", "tono.wav", "musica.flac", "nota-voz-1.aac", "informe.pdf", "sin-extension")) {
            assertEquals(n, false, sePuedeOirAqui(n))
        }
        assertTrue(esAudio("cancion.mp3") && esAudio("musica.flac") && !esAudio("video.mp4"))
    }

    @Test
    fun aUnaVezEsUnaCopiaYLoMuyCortoNoFalla() {
        val original = seno(16_000, 1)
        assertArrayEquals(original, EstirarPcm.estirar(original, 1, 16_000, 1f))
        val corto = ShortArray(100) { it.toShort() }
        assertEquals(50, EstirarPcm.estirar(corto, 1, 16_000, 2f).size)
        assertEquals(0, EstirarPcm.estirar(ShortArray(0), 1, 16_000, 2f).size)
    }
}
