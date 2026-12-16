package es.secureaudit.privchat.escritorio.app

import javafx.application.Platform
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.GraphicsEnvironment
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * El video dentro de la app en el PC: el servidor local responde por rangos
 * (como lee JavaFX un MP4), solo en 127.0.0.1, olvida lo retirado, y JavaFX
 * Media abre de verdad un MP4 H.264 servido desde memoria.
 */
class VideoJvmTest {
    private val mp4 = javaClass.getResourceAsStream("/prueba-video.mp4")!!.readBytes()

    @Test
    fun el_servidor_sirve_por_rangos_solo_en_local_y_olvida() {
        val (clave, url) = ServidorLocal.publicar(mp4, "video-prueba.mp4")
        assertTrue(url, url.startsWith("http://127.0.0.1:"))
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("Range", "bytes=100-199")
        assertEquals(206, c.responseCode)
        assertEquals("bytes 100-199/${mp4.size}", c.getHeaderField("Content-Range"))
        assertArrayEquals(mp4.copyOfRange(100, 200), c.inputStream.readBytes())
        val entero = URL(url).openConnection() as HttpURLConnection
        assertEquals(200, entero.responseCode)
        assertArrayEquals(mp4, entero.inputStream.readBytes())
        ServidorLocal.retirar(clave)
        assertEquals(404, (URL(url).openConnection() as HttpURLConnection).responseCode)
    }

    @Test
    fun javafx_abre_el_mp4_desde_memoria() {
        assumeTrue("hace falta escritorio para JavaFX", !GraphicsEnvironment.isHeadless())
        assertTrue("JavaFX tiene que arrancar", javaFxListo)
        val (clave, url) = ServidorLocal.publicar(mp4, "video-prueba.mp4")
        val listo = CountDownLatch(1)
        var duracionMs = -1.0
        var error: String? = null
        Platform.runLater {
            val j = MediaPlayer(Media(url))
            j.setOnReady { duracionMs = j.media.duration.toMillis(); j.dispose(); listo.countDown() }
            j.setOnError { error = j.error?.message; listo.countDown() }
        }
        assertTrue("JavaFX no respondio", listo.await(20, TimeUnit.SECONDS))
        ServidorLocal.retirar(clave)
        assertEquals("sin error de JavaFX", null, error)
        assertTrue("dura unos 2 s y salio $duracionMs ms", duracionMs in 1_800.0..2_200.0)
    }
}
