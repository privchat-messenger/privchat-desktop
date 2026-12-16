package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Elegir micro, altavoz y cámara en el PC (Ajustes → Privacidad → Llamadas):
 * la sección pintada con los servicios de verdad y los aparatos de verdad de
 * esta máquina (deja la captura en build/capturas-llamada), y que lo elegido
 * se guarda por su nombre, y se olvida al volver a «El del sistema».
 */
class AparatosLlamadaPcTest {

    @Test
    fun laSeccionSePintaYLoElegidoSeGuarda() {
        val dir = Files.createTempDirectory("privchat-aparatos").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para los aparatos".toCharArray()))
        try {
            s.mediosLlamada = mediosDeLlamada()
            val salida = File("build/capturas-llamada").apply { mkdirs() }
            val escena = ImageComposeScene(width = 700, height = 420, density = Density(1f)) {
                TemaPrivChat { Column(Modifier.fillMaxSize().padding(16.dp)) { SeccionLlamadas(s) } }
            }
            try {
                // Las listas se leen en segundo plano: se deja tiempo y se repinta.
                var reloj = 0L
                var png = ByteArray(0)
                repeat(20) {
                    reloj += 50_000_000L
                    png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                    Thread.sleep(100)
                }
                File(salida, "aparatos.png").writeBytes(png)
            } finally {
                escena.close()
            }
            println("Microfonos: " + DispositivosLlamada.microfonos())
            println("Altavoces: " + DispositivosLlamada.altavoces())
            println("Camaras: " + DispositivosLlamada.camaras())

            assertNull(s.preferencias.microfonoLlamada)
            s.preferencias.microfonoLlamada = "Micro de prueba"
            s.preferencias.camaraLlamada = "Webcam de prueba"
            assertEquals("Micro de prueba", s.preferencias.microfonoLlamada)
            assertEquals("Webcam de prueba", s.preferencias.camaraLlamada)
            assertNull(s.preferencias.altavozLlamada)
            s.preferencias.microfonoLlamada = null
            assertNull(s.preferencias.microfonoLlamada)
        } finally {
            s.close()
        }
    }
}
