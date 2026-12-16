package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.crypto.MlDsa
import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.p2pmsg.protocol.DirectoCanal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * El vídeo de un directo de canal **en el iPhone** (docs/diseno-llamadas-grupo-y-directos.md
 * §9.9; fase 7), en el simulador, que no tiene cámara ni pantalla que conducir:
 * una imagen que se mueve se codifica con el H.264 de VideoToolbox (el de las
 * videollamadas), se corta en **segmentos de directo de verdad** —diez segundos,
 * su voz, firmados con las dos claves de un canal y cifrados—, y cada segmento
 * se abre, se verifica y **se descodifica él solo**, con un descodificador
 * nuevo, como le llega a quien entra a mitad. Lo que no se prueba aquí: la
 * cámara, la pantalla, y el paso de la imagen con la voz (ese reloj es código
 * común y está probado en la JVM).
 */
class DirectoVideoIosTest {

    private fun entero(b: ByteArray, o: Int) =
        ((b[o].toInt() and 0xff) shl 24) or ((b[o + 1].toInt() and 0xff) shl 16) or ((b[o + 2].toInt() and 0xff) shl 8) or (b[o + 3].toInt() and 0xff)

    /** Barras en diagonal que avanzan y un cuadrado claro que cruza. */
    private fun dibujar(nv12: ByteArray, n: Int) {
        val paso = n * 4
        val cx = (n * 6) % (320 - 60)
        for (y in 0 until 240) for (x in 0 until 320) {
            val enCuadrado = x in cx until cx + 60 && y in 90 until 150
            nv12[y * 320 + x] = (if (enCuadrado) 235 else if ((x + y + paso) % 64 < 32) 170 else 70).toByte()
        }
        for (i in 320 * 240 until nv12.size) nv12[i] = 128.toByte()
    }

    @Test
    fun losSegmentosDeVideoDeUnDirectoSeDescodificanSolosConVideoToolbox() {
        val ed = CryptoPrimitives.generateEd25519()
        val pq = MlDsa.generar()
        val identidad = Canal.IdentidadCanal(ed.publicKeyRaw, pq.publica)
        val clave = CryptoPrimitives.randomBytes(32)
        val id = CryptoPrimitives.randomBytes(16)
        val marcas = DirectoCanal.MARCA_VOZ or DirectoCanal.MARCA_VIDEO
        val tramas = List(DirectoCanal.tramasDe(DirectoCanal.SEGUNDOS_VIDEO)) { ByteArray(30) { 3 } }
        val cabe = DirectoCanal.cabeDeVideo(tramas.size)

        // Quien emite: tres segmentos de diez segundos a 15 por segundo, pidiendo un clave al empezar cada uno.
        val cod = H264Ios.codificadorCrear(320, 240, 15, 140_000)
        assertTrue(cod != 0L, "codificador")
        val nv12 = ByteArray(320 * 240 * 3 / 2)
        val servidos = ArrayList<ByteArray>()
        val bytesDeVideo = ArrayList<Int>()
        try {
            var n = 0
            for (seg in 0 until 3) {
                val fotogramas = ArrayList<DirectoCanal.FotogramaVideo>()
                var bytes = 0
                var k = 0
                while (k < 150) {
                    dibujar(nv12, n++)
                    val r = H264Ios.codificar(cod, nv12, k == 0)
                    k++
                    if (r == null || r.size <= 1) continue
                    val esClave = r[0].toInt() != 0
                    // Hasta el clave no se guarda nada: cada segmento empieza por el suyo.
                    if (fotogramas.isEmpty() && !esClave) continue
                    val datos = r.copyOfRange(1, r.size)
                    if (bytes + DirectoCanal.CABECERA_FOTOGRAMA + datos.size > cabe) break
                    fotogramas.add(DirectoCanal.FotogramaVideo((k - 1) * 1000 / 15, esClave, 90, datos))
                    bytes += DirectoCanal.CABECERA_FOTOGRAMA + datos.size
                }
                assertTrue(fotogramas.size >= 140, "el segmento $seg lleva casi todos sus fotogramas: ${fotogramas.size}")
                assertTrue(fotogramas.first().clave, "y empieza por un clave")
                bytesDeVideo.add(bytes)
                val servible = DirectoCanal.sellar(ed.jcaPrivate, pq.semilla, identidad.canalHash, clave, DirectoCanal.Segmento(id, seg, marcas, tramas, fotogramas))
                servidos.add(DirectoCanal.encodeRespuesta(DirectoCanal.ESTADO_SEGMENTO, seg, seg, 0, servible, DirectoCanal.CUANTO_VIDEO))
            }
        } finally {
            H264Ios.cerrar(cod)
        }
        println("[directo-video-ios] bytes de vídeo por segmento (caben $cabe): $bytesDeVideo")
        assertTrue(servidos.all { it.size == 262_144 }, "cada respuesta mide 262 144 B")

        // Quien mira: abre y verifica cada respuesta, y descodifica cada segmento con un descodificador NUEVO
        // (como quien entra a mitad, o tras saltarse uno): tiene que bastarse solo.
        val pintadosPorSegmento = ArrayList<Int>()
        var distintas = 0
        var total = 0
        for ((seg, bytes) in servidos.withIndex()) {
            val resp = DirectoCanal.decodeRespuesta(bytes)!!
            val abierto = DirectoCanal.abrir(identidad, clave, resp.servible!!, id, seg)
            assertTrue(abierto.conVideo && abierto.fotogramas.first().clave)
            assertEquals(tramas.size, abierto.tramas.size)
            val dec = H264Ios.decodificadorCrear()
            assertTrue(dec != 0L, "decodificador")
            try {
                var pintados = 0
                var anterior = 0L
                for (f in abierto.fotogramas) {
                    assertEquals(90, f.giro)
                    val img = H264Ios.decodificar(dec, f.datos) ?: continue
                    assertEquals(320, entero(img, 0))
                    assertEquals(240, entero(img, 4))
                    assertEquals(8 + 320 * 240 * 4, img.size)
                    // Una suma de una fila de la imagen: si se mueve, cambia de un fotograma a otro.
                    var suma = 0L
                    for (x in 0 until 320) suma += (img[8 + (120 * 320 + x) * 4].toLong() and 0xff) * (x + 1)
                    if (pintados > 0 && suma != anterior) distintas++
                    anterior = suma
                    pintados++
                    total++
                }
                pintadosPorSegmento.add(pintados)
                assertTrue(pintados >= abierto.fotogramas.size - 3, "el segmento $seg se descodifica solo: $pintados de ${abierto.fotogramas.size}")
            } finally {
                H264Ios.cerrar(dec)
            }
        }
        println("[directo-video-ios] imágenes por segmento=$pintadosPorSegmento; cambian de una a la siguiente $distintas de $total")
        assertTrue(distintas >= total * 8 / 10, "la imagen se mueve: $distintas de $total")

        // Y uno manipulado no llega al descodificador: no abre.
        val malo = servidos[1].copyOf().also { it[100_000] = (it[100_000].toInt() xor 1).toByte() }
        val r = runCatching { DirectoCanal.abrir(identidad, clave, DirectoCanal.decodeRespuesta(malo)!!.servible!!, id, 1) }
        assertTrue(r.exceptionOrNull() is DirectoCanal.SegmentoInvalido, "el segmento manipulado se rechaza")
    }
}
