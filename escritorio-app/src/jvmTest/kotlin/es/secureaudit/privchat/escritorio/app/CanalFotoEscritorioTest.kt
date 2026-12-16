package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.privchat.escritorio.Imagenes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/**
 * El camino entero de una foto de canal en el PC, sin ventana: lo que elige
 * el autor pasa por `Imagenes.paraTope` (limpia y acotada al tope del
 * protocolo), se envuelve como cuerpo v2 con su pie, y lo que sale de ahi
 * **tiene que poder dibujarse** con `decodificarImagen`, que es lo que hace
 * `FotoDePublicacion` tanto en el canal propio como en uno suscrito.
 *
 * Se prueba con un PNG con transparencia (lo que mas se pega en un PC: una
 * captura o un logotipo) y con un JPEG grande, los dos lados del tope.
 */
class CanalFotoEscritorioTest {

    private fun png(ancho: Int, alto: Int): ByteArray {
        val imagen = BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB)
        val g = imagen.createGraphics()
        g.color = Color(30, 160, 100, 200)
        g.fillOval(0, 0, ancho, alto)
        g.dispose()
        return ByteArrayOutputStream().also { ImageIO.write(imagen, "png", it) }.toByteArray()
    }

    private fun jpeg(ancho: Int, alto: Int): ByteArray {
        val imagen = BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB)
        val g = imagen.createGraphics()
        // Ruido para que no comprima casi a nada y el tope se note.
        val azar = java.util.Random(7)
        for (y in 0 until alto step 4) for (x in 0 until ancho step 4) {
            g.color = Color(azar.nextInt(256), azar.nextInt(256), azar.nextInt(256))
            g.fillRect(x, y, 4, 4)
        }
        g.dispose()
        return ByteArrayOutputStream().also { ImageIO.write(imagen, "jpeg", it) }.toByteArray()
    }

    private fun idaYVuelta(original: ByteArray, pie: String) {
        val tope = Canal.MAX_MEDIA_BYTES
        val limpia = Imagenes.paraTope(original, tope)
        assertNotNull("cabe en el tope del canal", limpia)
        assertTrue("no se pasa del tope", limpia!!.jpeg.size <= tope)
        val cuerpo = Canal.encodeCuerpoMedia(Canal.CUERPO_FOTO, pie, limpia.jpeg)
        val leido = Canal.decodeCuerpoMedia(cuerpo)
        assertNotNull(leido)
        assertEquals(Canal.CUERPO_FOTO, leido!!.tipo)
        assertEquals(pie, leido.pie)
        val bitmap = decodificarImagen(leido.media)
        assertNotNull("la foto publicada se puede dibujar en el PC", bitmap)
        assertTrue(bitmap!!.width > 0 && bitmap.height > 0)
    }

    @Test
    fun unPngConTransparenciaSePublicaYSeDibuja() = idaYVuelta(png(900, 600), "con pie")

    @Test
    fun unJpegGrandeSeAcotaAlTopeYSeDibuja() = idaYVuelta(jpeg(4000, 3000), "")
}
