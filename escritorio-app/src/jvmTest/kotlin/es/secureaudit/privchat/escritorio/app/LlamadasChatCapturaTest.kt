package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.DisponibilidadLlamada
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale

/**
 * Las llamadas activadas en cada chat, pintadas con los servicios de verdad en
 * los cuatro idiomas: la banda de invitación y los tres diálogos. Deja las
 * capturas en build/capturas-llamada; no comprueba nada más que que se pintan.
 */
class LlamadasChatCapturaTest {

    @Test
    fun laBandaYLosDialogos() {
        val dir = Files.createTempDirectory("privchat-llamadas-chat").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para las llamadas".toCharArray())
        val s = ServiciosEscritorio(almacen)
        val antes = Locale.getDefault()
        try {
            sembrarDemo(s, "es")
            s.mediosLlamada = mediosDeLlamada() ?: { error("sin audio") }
            s.mediosVideo = { error("no se abre en esta prueba") }
            // Los contactos de la demostración no tienen sesión, y sin sesión no se ofrece llamar.
            val c = s.engine.state.value.contacts.first { !it.esPropio }.copy(tieneSesion = true)
            almacen.storage.setLlamadasActivas(c.peerId, false)
            almacen.storage.aplicarAvisoLlamadas(c.peerId, true, 1L)
            val salida = File("build/capturas-llamada").apply { mkdirs() }
            val casos = listOf(
                "banda" to null,
                "activar" to DisponibilidadLlamada.SIN_ACTIVAR,
                "invita" to DisponibilidadLlamada.INVITA,
                "esperando" to DisponibilidadLlamada.ESPERANDO,
                "apagadas" to DisponibilidadLlamada.APAGADAS,
            )
            for (idioma in listOf("es", "en", "ru", "zh")) {
                Locale.setDefault(if (idioma == "zh") Locale.SIMPLIFIED_CHINESE else Locale(idioma))
                for ((nombre, estado) in casos) {
                    val escena = ImageComposeScene(width = 900, height = 520, density = Density(1f)) {
                        TemaPrivChat {
                            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                                Box(Modifier.fillMaxSize()) {
                                    Column {
                                        CabeceraChat(s, c.peerId, esGrupo = false, contacto = c, grupo = null, buscando = false, alBuscar = {})
                                        BandaInvitacionLlamadas(s, c.peerId, "Ana")
                                    }
                                    if (estado != null) {
                                        DialogoLlamadasChat("Ana", estado, alCerrar = {}, alActivar = {}, alEncender = {})
                                    }
                                }
                            }
                        }
                    }
                    try {
                        var reloj = 0L
                        var png = ByteArray(0)
                        repeat(30) {
                            reloj += 50_000_000L
                            png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                            Thread.sleep(60)
                        }
                        File(salida, "chat-$idioma-$nombre.png").writeBytes(png)
                    } finally {
                        escena.close()
                    }
                }
            }
        } finally {
            Locale.setDefault(antes)
            s.close()
        }
    }
}
