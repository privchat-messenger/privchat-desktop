package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.privchat.chat.PostUi
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.canal_vacio_propio
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO

/**
 * La lista de publicaciones del PC **pinta la foto** de una publicacion v2:
 * se dibuja `Publicaciones` con una foto naranja y se busca ese naranja en
 * la imagen resultante. Si la foto no se descodificara o no se midiera, la
 * zona quedaria del color del fondo y la prueba caeria. Deja la captura en
 * build/capturas-canal para mirarla a ojo.
 */
class CanalFotoCapturaTest {

    private fun jpegNaranja(ancho: Int, alto: Int): ByteArray {
        val imagen = BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB)
        val g = imagen.createGraphics()
        g.color = Color(255, 120, 0)
        g.fillRect(0, 0, ancho, alto)
        g.dispose()
        return ByteArrayOutputStream().also { ImageIO.write(imagen, "jpeg", it) }.toByteArray()
    }

    @Test
    fun laFotoDeUnaPublicacionSeVeEnLaLista() {
        val salida = File("build/capturas-canal").apply { mkdirs() }
        val posts = listOf(
            PostUi(1, "texto a secas", 1_700_000_000.0, null, null),
            PostUi(2, "pie de la foto", 1_700_000_100.0, Canal.CUERPO_FOTO, jpegNaranja(640, 360)),
        )
        val escena = ImageComposeScene(width = 600, height = 500, density = Density(1f)) {
            TemaPrivChat {
                Box(Modifier.fillMaxSize()) {
                    Publicaciones(posts, Res.string.canal_vacio_propio, Modifier.fillMaxSize())
                }
            }
        }
        try {
            // La foto se descodifica fuera del hilo que pinta: se dan unos
            // fotogramas con tiempo real de por medio para que llegue.
            var reloj = 0L
            var naranjas = 0
            var png = ByteArray(0)
            for (intento in 0 until 40) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                naranjas = cuentaNaranjas(png)
                if (naranjas > 2_000) break
                Thread.sleep(50)
            }
            File(salida, "publicacion-con-foto.png").writeBytes(png)
            assertTrue("la foto naranja tiene que verse ($naranjas pixeles)", naranjas > 2_000)
        } finally {
            escena.close()
        }
    }

    private fun cuentaNaranjas(png: ByteArray): Int {
        val img = ImageIO.read(ByteArrayInputStream(png))
        var n = 0
        for (y in 0 until img.height step 2) for (x in 0 until img.width step 2) {
            val c = Color(img.getRGB(x, y))
            if (c.red > 200 && c.green in 80..160 && c.blue < 60) n++
        }
        return n
    }
}
