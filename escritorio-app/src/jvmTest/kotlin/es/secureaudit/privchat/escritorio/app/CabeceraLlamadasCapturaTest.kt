package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * La cabecera del chat con los botones de llamar, pintada con los servicios de
 * verdad a dos anchos: con sitio (icono y nombre, como Buscar y Opciones) y en
 * una ventana estrecha (solo iconos). Deja las capturas en build/capturas-llamada.
 */
class CabeceraLlamadasCapturaTest {

    @Test
    fun losBotonesDeLlamarLlevanNombreSiCaben() {
        val dir = Files.createTempDirectory("privchat-cabecera").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para la cabecera".toCharArray())
        val s = ServiciosEscritorio(almacen)
        try {
            sembrarDemo(s, "es")
            s.mediosLlamada = mediosDeLlamada() ?: { error("sin audio") }
            s.mediosVideo = { error("no se abre en esta prueba") }
            val c = s.engine.state.value.contacts.first { !it.esPropio }
            almacen.storage.setSoportaLlamadas(c.peerId, true)
            val salida = File("build/capturas-llamada").apply { mkdirs() }
            for ((nombre, ancho) in listOf("cabecera-ancha" to 900, "cabecera-estrecha" to 480)) {
                val escena = ImageComposeScene(width = ancho, height = 90, density = Density(1f)) {
                    TemaPrivChat {
                        Box(Modifier.fillMaxSize()) {
                            CabeceraChat(s, c.peerId, esGrupo = false, contacto = c, grupo = null, buscando = false, alBuscar = {})
                        }
                    }
                }
                try {
                    var reloj = 0L
                    var png = ByteArray(0)
                    repeat(20) {
                        reloj += 50_000_000L
                        png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                        Thread.sleep(60)
                    }
                    File(salida, "$nombre.png").writeBytes(png)
                } finally {
                    escena.close()
                }
            }
        } finally {
            s.close()
        }
    }
}
