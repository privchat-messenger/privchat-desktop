package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.privchat.escritorio.CamaraNativa
import es.secureaudit.privchat.escritorio.H264Nativo
import es.secureaudit.privchat.llamada.EncuadreVideo
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Bloque 6: la escalera de tasas del emisor de pantalla. Una pantalla muy cargada (cuadritos de 2×2 de grises al azar)
 * da a 450 kbit/s un clave mayor que el límite: el emisor tiene que bajar la tasa y volver a codificarlo, y **nada de lo
 * que sale pasa del tope del cable** (120 000 B). Pantalla dibujada (sin `Robot`), con el H.264 del sistema.
 */
class EmisorPantallaEscaleraTest {

    @Test
    fun unClaveDemasiadoGrandeSeVuelveACodificarMasBajoYNadaPasaDelTope() {
        assumeTrue("sin H.264", CamaraNativa.cargar() && H264Nativo.puedeCodificar)
        val r = java.util.Random(6)
        val cargada = BufferedImage(1280, 720, BufferedImage.TYPE_INT_RGB).apply {
            for (by in 0 until 720 / 2) for (bx in 0 until 1280 / 2) {
                val g = r.nextInt(256)
                val c = (g shl 16) or (g shl 8) or g
                for (y in 0 until 2) for (x in 0 until 2) setRGB(bx * 2 + x, by * 2 + y, c)
            }
        }
        val avisos = CopyOnWriteArrayList<String>()
        val antes = Registro.sumidero
        Registro.sumidero = object : Registro.Sumidero {
            override fun escribir(nivel: Registro.Nivel, tag: String, mensaje: String, error: Throwable?) {
                if (tag == "PantallaCompartida") avisos += mensaje
            }
        }
        val tamanos = CopyOnWriteArrayList<Int>()
        val e = EmisorPantallaJvm(ventanas = { emptyList() }, dibujada = { cargada })
        try {
            e.empezar(ZonaPantallaJvm(Rectangle(0, 0, 1280, 720), false), { true }, {}) { datos, _, _ -> tamanos += datos.size }
            val t0 = System.currentTimeMillis()
            while (tamanos.size < 4 && System.currentTimeMillis() - t0 < 15_000) Thread.sleep(100)
        } finally {
            e.parar()
            Registro.sumidero = antes
        }
        println("tamaños: $tamanos · avisos: $avisos")
        assertTrue("sale algo: $tamanos · $avisos", tamanos.isNotEmpty())
        assertTrue("nada por encima del tope del cable: $tamanos", tamanos.all { it <= EncuadreVideo.MAX_FOTOGRAMA })
        assertTrue("subió de peldaño (QP o tasa): $avisos", avisos.any { it.contains("peldaño") })
    }
}
