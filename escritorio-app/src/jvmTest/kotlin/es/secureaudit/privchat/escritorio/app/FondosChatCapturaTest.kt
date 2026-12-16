package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Fallo 92 (03-10-2026): elegir un dibujo de fondo en el PC abria «Invalid
 * color value @android:color/white». Las seis losetas se habian copiado tal
 * cual del `drawable` de Android, y el cargador de vectores de Compose
 * Multiplatform solo entiende colores literales, no referencias a recursos
 * del sistema. Un degradado no pasaba por ahi y por eso no fallaba.
 *
 * La prueba pinta **cada token** (los seis degradados y los seis dibujos)
 * con el mismo modificador que usa la conversacion, en los dos temas; si
 * una loseta no se puede cargar, `painterResource` lanza y la prueba cae.
 * Deja las imagenes en build/capturas-fondos para mirarlas a ojo.
 */
class FondosChatCapturaTest {

    @Test
    fun todosLosFondosSePintanEnLosDosTemas() {
        val salida = File("build/capturas-fondos").apply { mkdirs() }
        for (oscuro in listOf(true, false)) {
            for (token in FondosChat.TOKENS) {
                val escena = ImageComposeScene(width = 320, height = 240, density = Density(1f)) {
                    TemaPrivChat(oscuro = oscuro) {
                        Box(Modifier.fillMaxSize().fondoDeChat(token))
                    }
                }
                try {
                    var reloj = 0L
                    repeat(3) { reloj += 100_000_000L; escena.render(reloj) }
                    val png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                    File(salida, "fondo-$token-${if (oscuro) "oscuro" else "claro"}.png").writeBytes(png)
                    assertTrue("el fondo $token se dibuja", png.size > 500)
                } finally {
                    escena.close()
                }
            }
        }
    }
}
