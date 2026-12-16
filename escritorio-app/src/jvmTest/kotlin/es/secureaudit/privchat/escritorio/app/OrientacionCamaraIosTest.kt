package es.secureaudit.privchat.escritorio.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import kotlin.random.Random

/**
 * O314 (29-11-2026): la cámara delantera del iPhone llegaba al otro cabeza abajo, y quien la usaba se veía bien
 * («De pie, yo me veía bien»). Sin cámara: con una imagen cualquiera tal como la daría el sensor.
 *
 * Lo que se afirma no depende de cómo esté montado el sensor:
 * 1. **Lo que ve el otro es lo que uno se ve, sin espejo** (con la trasera, igual que se ve). Quien recibe endereza lo
 *    que llega con el giro que viaja con el fotograma ([argbEnderezado], lo mismo que hace Android con el suyo).
 * 2. **La vista propia de la delantera no cambia** respecto de la de antes, que se veía bien. Con 1 y 2, lo que
 *    llega al otro está derecho.
 */
class OrientacionCamaraIosTest {

    private val ancho = 32
    private val alto = 24

    /** Una imagen apaisada sin ninguna simetría (al azar, con semilla fija). */
    private val sensor = ByteArray(ancho * alto * 4).also { Random(314).nextBytes(it) }.also { b -> for (i in 3 until b.size step 4) b[i] = -1 }

    /** Lo que pinta quien recibe: lo que da la cámara, enderezado con el giro que se manda. */
    private fun loQueVeElOtro(giroMandado: Int) = argbEnderezado(sensor, 0, ancho, alto, giroMandado)

    /** El espejo de la vista propia de antes de O314: izquierda ↔ derecha sobre la imagen apaisada, antes de girar. */
    private fun espejoApaisado(rgba: ByteArray): ByteArray {
        val out = ByteArray(rgba.size)
        for (y in 0 until alto) for (x in 0 until ancho) for (c in 0 until 4) out[(y * ancho + x) * 4 + c] = rgba[(y * ancho + (ancho - 1 - x)) * 4 + c]
        return out
    }

    @Test
    fun conLaDelanteraLoQueVeElOtroEsLoQueUnoSeVeSinEspejo() {
        val propia = OrientacionCamaraIos.propia(sensor, ancho, alto, delantera = true)
        val otro = loQueVeElOtro(OrientacionCamaraIos.giro(delantera = true))
        assertEquals(alto, otro.ancho)
        assertArrayEquals("el otro ve lo que yo me veo, sin el espejo", espejoHorizontal(propia).argb, otro.argb)
    }

    @Test
    fun conLaTraseraLoQueVeElOtroEsLoQueUnoSeVe() {
        val propia = OrientacionCamaraIos.propia(sensor, ancho, alto, delantera = false)
        assertArrayEquals(propia.argb, loQueVeElOtro(OrientacionCamaraIos.giro(delantera = false)).argb)
        assertEquals("la trasera manda lo de siempre", 90, OrientacionCamaraIos.giro(delantera = false))
    }

    @Test
    fun laVistaPropiaDeLaDelanteraEsLaMismaQueAntesQueElUsuarioVioBien() {
        val antes = argbEnderezado(espejoApaisado(sensor), 0, ancho, alto, 270)
        assertArrayEquals(antes.argb, OrientacionCamaraIos.propia(sensor, ancho, alto, delantera = true).argb)
    }

    /** Lo que pasaba antes de O314, con su cuenta: el otro lo veía girado media vuelta respecto de lo que uno se veía. */
    @Test
    fun antesDeO314ElOtroLoVeiaCabezaAbajo() {
        val propiaDeAntes = argbEnderezado(espejoApaisado(sensor), 0, ancho, alto, 270)
        val otroDeAntes = loQueVeElOtro(270)
        assertFalse("con 270 no ve lo que uno se ve", espejoHorizontal(propiaDeAntes).argb.contentEquals(otroDeAntes.argb))
        assertArrayEquals("lo ve girado 180°", espejoHorizontal(propiaDeAntes).argb, girado180(otroDeAntes).argb)
    }

    private fun girado180(e: ImagenArgb): ImagenArgb {
        val px = IntArray(e.argb.size)
        for (i in e.argb.indices) px[e.argb.size - 1 - i] = e.argb[i]
        return ImagenArgb(e.ancho, e.alto, px)
    }
}
