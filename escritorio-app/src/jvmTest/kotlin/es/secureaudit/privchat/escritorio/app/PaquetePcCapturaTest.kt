package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * La pantalla de «Transportar mensajes» del PC se compone y se dibuja en sus
 * tres fases sin romperse (27-09-2026). Deja las imágenes en
 * build/capturas-paquete para mirarlas a ojo.
 */
class PaquetePcCapturaTest {

    @Test
    fun laPantallaDelPaqueteSeDibujaEnSusTresFases() {
        val salida = File("build/capturas-paquete").apply { mkdirs() }
        for (fase in FasePaquetePc.entries) {
            val escena = ImageComposeScene(width = 1280, height = 900, density = Density(1f)) {
                TemaPrivChat {
                    DialogoPaquetePc(
                        nombre = "Testigo",
                        resumen = 2 to 2_048L,
                        fase = fase,
                        ocupado = false,
                        alGuardar = {},
                        alCompartir = {},
                        alNoLlego = {},
                        alCerrar = {},
                    )
                }
            }
            var reloj = 0L
            repeat(10) { reloj += 100_000_000L; escena.render(reloj) }
            val png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
            File(salida, "paquete-${fase.name.lowercase()}.png").writeBytes(png)
            escena.close()
            assertTrue(png.size > 10_000)
        }
    }
}
