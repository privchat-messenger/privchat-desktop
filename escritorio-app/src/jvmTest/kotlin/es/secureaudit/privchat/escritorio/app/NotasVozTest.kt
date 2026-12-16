package es.secureaudit.privchat.escritorio.app

import io.github.jaredmdobson.concentus.OpusApplication
import io.github.jaredmdobson.concentus.OpusDecoder
import io.github.jaredmdobson.concentus.OpusEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Las notas de voz del PC y del iPhone son Ogg Opus como las de Android: un
 * tono de dos segundos se codifica con Concentus, se mete en Ogg con el
 * escritor portado de Android, y se vuelve a leer y decodificar. Lo que se
 * fija: que el lector de la app lo reconoce como nota, que la duracion sale
 * de los granulos (dos segundos), que las paginas llevan su CRC y que la
 * decodificacion devuelve sonido, no silencio.
 */
class NotasVozTest {

    private fun notaDePrueba(segundos: Int): ByteArray {
        val codificador = OpusEncoder(16_000, 1, OpusApplication.OPUS_APPLICATION_VOIP).apply { setBitrate(12_000) }
        val muxer = MuxerOgg(canales = 1, tasaEntrada = 16_000)
        val trama = ShortArray(320)
        val salida = ByteArray(1500)
        var t = 0
        repeat(segundos * 50) {
            for (i in trama.indices) {
                trama[i] = (sin(2 * PI * 440.0 * t / 16_000.0) * 8_000).toInt().toShort()
                t++
            }
            val n = codificador.encode(trama, 0, trama.size, salida, 0, salida.size)
            muxer.paquete(salida.copyOf(n))
        }
        return muxer.cerrar()
    }

    @Test
    fun la_nota_es_ogg_opus_y_dura_lo_grabado() {
        val nota = notaDePrueba(2)
        assertTrue("el lector de la app tiene que reconocerla", LectorOgg.esOggOpus(nota))
        val ms = duracionNotaMs(nota)
        assertTrue("dura unos 2 s y salio $ms ms", abs(ms - 2_000) <= 60)
        val paquetes = LectorOgg.paquetes(nota)
        assertNotNull(paquetes)
        assertEquals("OpusHead + OpusTags + 100 paquetes de 20 ms", 102, paquetes!!.size)
        val (canales, preSkip) = LectorOgg.cabecera(paquetes[0])!!
        assertEquals(1, canales)
        assertEquals(Ogg.PRE_SKIP_POR_DEFECTO, preSkip)
    }

    @Test
    fun cada_pagina_lleva_su_crc() {
        val nota = notaDePrueba(1)
        var pos = 0
        var paginas = 0
        while (pos + 27 <= nota.size) {
            val segmentos = nota[pos + 26].toInt() and 0xFF
            var datos = 0
            for (i in 0 until segmentos) datos += nota[pos + 27 + i].toInt() and 0xFF
            val fin = pos + 27 + segmentos + datos
            val pagina = nota.copyOfRange(pos, fin)
            val guardado = (0 until 4).fold(0) { acc, i -> acc or ((pagina[22 + i].toInt() and 0xFF) shl (8 * i)) }
            for (i in 22 until 26) pagina[i] = 0
            assertEquals("CRC de la pagina $paginas", guardado, Ogg.crc(pagina))
            paginas++
            pos = fin
        }
        assertEquals(nota.size, pos)
        assertTrue(paginas >= 3)
    }

    @Test
    fun se_decodifica_a_sonido() {
        val paquetes = LectorOgg.paquetes(notaDePrueba(1))!!
        val decodificador = OpusDecoder(48_000, 1)
        val muestras = ShortArray(5760)
        var energia = 0L
        var total = 0
        for (p in paquetes.drop(2)) {
            val n = decodificador.decode(p, 0, p.size, muestras, 0, 5760, false)
            for (i in 0 until n) energia += abs(muestras[i].toInt())
            total += n
        }
        assertEquals("48 kHz durante un segundo", 48_000, total)
        assertTrue("tiene que sonar, no ser silencio", energia / total > 500)
    }

    @Test
    fun el_nombre_es_el_de_android() {
        val nombre = nombreNotaDeVoz()
        assertTrue(nombre, Regex("nota-voz-\\d{8}-\\d{6}\\.opus").matches(nombre))
        assertTrue(esNotaDeVoz(nombre))
    }
}
