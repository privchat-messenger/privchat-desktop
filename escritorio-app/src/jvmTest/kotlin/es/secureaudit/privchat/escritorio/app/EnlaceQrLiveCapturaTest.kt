package es.secureaudit.privchat.escritorio.app

import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * El cuadro de un enlace en PrivChat Live (diseño del live, L51): sin
 * navegador, la dirección sale como código QR para abrirla con el teléfono.
 * Deja las imágenes en build/capturas-enlace-qr; el QR de cada una se lee
 * después con un lector de verdad (docs/mediciones/live-2026-12-22).
 */
class EnlaceQrLiveCapturaTest {

    private fun dibujar(nombre: String, contenido: @androidx.compose.runtime.Composable () -> Unit): Int {
        val salida = File("build/capturas-enlace-qr").apply { mkdirs() }
        // La pantalla más pequeña en la que arranca el Live.
        val escena = ImageComposeScene(width = 1024, height = 768, density = Density(1f)) {
            TemaPrivChat { Surface { contenido() } }
        }
        var reloj = 0L
        // El QR se pinta fuera del hilo de la interfaz: se le da tiempo de verdad.
        repeat(20) { reloj += 100_000_000L; escena.render(reloj); Thread.sleep(50) }
        val png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
        File(salida, "$nombre.png").writeBytes(png)
        escena.close()
        return png.size
    }

    @Test
    fun elCuadroDelLiveSeDibujaEnLosCuatroIdiomas() {
        val antes = Locale.getDefault()
        try {
            for (idioma in listOf("es", "en", "ru", "zh")) {
                Locale.setDefault(if (idioma == "zh") Locale.SIMPLIFIED_CHINESE else Locale(idioma))
                assertTrue(dibujar("live-$idioma") { AvisoEnlacePc(URL, enLive = true) {} } > 8_000)
            }
            Locale.setDefault(Locale("es"))
            assertTrue(dibujar("live-unicode") { AvisoEnlacePc(URL_UNICODE, enLive = true) {} } > 8_000)
            assertTrue(dibujar("live-tope") { AvisoEnlacePc(URL_TOPE, enLive = true) {} } > 8_000)
            for (n in listOf(100, 200, 250)) {
                dibujar("live-n$n") { AvisoEnlacePc(URL_TOPE.take(n), enLive = true) {} }
            }
            assertTrue(dibujar("live-largo") { AvisoEnlacePc(URL_TOPE + "x", enLive = true) {} } > 8_000)
            // Control: fuera del Live el cuadro es el de siempre, sin QR.
            assertTrue(dibujar("fuera-del-live") { AvisoEnlacePc(URL, enLive = false) {} } > 8_000)
        } finally {
            Locale.setDefault(antes)
        }
    }

    @Test
    fun elTextoDelQrVaEnUtf8YTieneTope() {
        assertEquals(URL, enlaceParaQr(URL))
        // Lo que no es ASCII, en su forma %XX (UTF-8); un espacio, también.
        assertEquals("https://a.test/%C3%B1%20%E4%B8%AD", enlaceParaQr("https://a.test/ñ 中"))
        assertEquals(QR_ENLACE_TOPE, URL_TOPE.length)
        assertEquals(URL_TOPE, enlaceParaQr(URL_TOPE))
        assertNull(enlaceParaQr(URL_TOPE + "x"))
        assertNull(enlaceParaQr(""))
    }

    companion object {
        const val URL = "https://privchat.wiki/es/descargas?ref=prueba#live"
        const val URL_UNICODE = "https://es.wikipedia.org/wiki/Año_bisiesto#Отсчёт_中文"
        val URL_TOPE = "https://privchat.wiki/largo/" + "abcdefghij".repeat(30).take(QR_ENLACE_TOPE - 28)
    }
}
