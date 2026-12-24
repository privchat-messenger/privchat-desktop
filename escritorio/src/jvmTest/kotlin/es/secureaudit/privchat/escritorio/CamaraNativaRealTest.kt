package es.secureaudit.privchat.escritorio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * La webcam **de verdad** a través de la biblioteca nativa (`privchat_camara`):
 * lista, abre la primera, lee cuadros y cierra. Solo a petición
 * (`PRIVCHAT_CAMARA_REAL=1`), porque enciende la cámara del equipo unos
 * segundos. Es la comprobación que toca cada vez que se recompila la
 * biblioteca por algo que no es la cámara (23-12-2026: se le añadió
 * «Compartir» de Windows, docs/diseno-diario-notas.md J33). No guarda ninguna
 * imagen: solo mira que no sea negra ni plana.
 */
class CamaraNativaRealTest {

    @Test
    fun laCamaraAbreYDaImagen() {
        assumeTrue("solo a petición: PRIVCHAT_CAMARA_REAL=1", System.getenv("PRIVCHAT_CAMARA_REAL") == "1")
        assertTrue("no carga la biblioteca nativa", CamaraNativa.cargar())
        val lista = CamaraNativa.listar()
        assertNotNull("listar devolvió null", lista)
        println("CAMARAS: ${lista!!.joinToString(" | ") { it.replace('\t', '=') }}")
        assumeTrue("este equipo no tiene cámara", lista.isNotEmpty())
        val indice = lista.first().substringBefore('\t').toInt()
        val h = CamaraNativa.abrir(indice)
        assertTrue("no abre la cámara $indice: código $h", h > 0)
        try {
            val ancho = CamaraNativa.ancho(h)
            val alto = CamaraNativa.alto(h)
            assertTrue("tamaño imposible: ${ancho}x$alto", ancho in 160..7680 && alto in 120..4320)
            val cuadro = ByteArray(ancho * alto * 3)
            var cuadros = 0
            var media = 0.0
            var desviacion = 0.0
            val limite = System.currentTimeMillis() + 15_000
            while (cuadros < 20 && System.currentTimeMillis() < limite) {
                val n = CamaraNativa.cuadro(h, cuadro)
                assertTrue("cuadro devolvió $n", n >= 0)
                if (n == 0) {
                    Thread.sleep(15)
                    continue
                }
                assertEquals("un cuadro RGB24 entero", cuadro.size, n)
                cuadros++
                var suma = 0L
                var cuadrados = 0L
                for (i in cuadro.indices step 97) {
                    val v = cuadro[i].toInt() and 0xff
                    suma += v
                    cuadrados += v.toLong() * v
                }
                val muestras = (cuadro.size + 96) / 97
                media = suma.toDouble() / muestras
                desviacion = Math.sqrt(cuadrados.toDouble() / muestras - media * media)
            }
            println("CAMARA: ${ancho}x$alto, $cuadros cuadros, media ${"%.1f".format(media)}, desviación ${"%.1f".format(desviacion)}")
            assertEquals("no llegaron 20 cuadros en 15 s", 20, cuadros)
            assertTrue("imagen plana (¿negra o tapada?): desviación $desviacion", desviacion > 2.0)
        } finally {
            CamaraNativa.cerrar(h)
        }
        // Un identificador cerrado ya no vale: no se cae, contesta que no.
        assertTrue(CamaraNativa.cuadro(h, ByteArray(16)) <= 0)
    }

    /** El reproductor es de Linux (GStreamer): en el resto, las entradas existen y contestan «no», sin caerse. */
    @Test
    fun elReproductorContestaTambienDondeNoLoHay() {
        assumeTrue("solo a petición: PRIVCHAT_CAMARA_REAL=1", System.getenv("PRIVCHAT_CAMARA_REAL") == "1")
        assumeTrue("en Linux lo prueba el propio reproductor", !System.getProperty("os.name").lowercase().contains("linux"))
        assertTrue(CamaraNativa.cargar())
        assertEquals(false, ReproductorNativo.disponible)
        assertEquals(0L, ReproductorNativo.abrir(ByteArray(64)))
        assertEquals(null, ReproductorNativo.estado(12345L))
        assertEquals(null, ReproductorNativo.fotograma(12345L))
        ReproductorNativo.sonar(12345L, true)
        ReproductorNativo.cerrar(12345L)
    }
}
