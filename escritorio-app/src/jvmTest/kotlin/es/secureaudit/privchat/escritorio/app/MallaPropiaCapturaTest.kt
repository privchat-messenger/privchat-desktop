package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.p2pmsg.crypto.IdentityKeyPair
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.malla.MallasPropias
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Las mallas propias con **los servicios de verdad** (almacén cifrado, motor,
 * gestor de la malla sin nodo) y **las pantallas de verdad** (`SeccionMalla`,
 * `DialogoMallaPropia`), implementacion.md §4.108: un contacto con una malla
 * propia que aún no se le ha oído usar, y después ya usándola. Deja las
 * capturas en build/capturas-real para mirarlas a ojo.
 */
class MallaPropiaCapturaTest {

    private val salida = File("build/capturas-real").apply { mkdirs() }

    private fun pintar(ancho: Int, alto: Int, nombre: String, contenido: @androidx.compose.runtime.Composable () -> Unit) {
        val escena = ImageComposeScene(width = ancho, height = alto, density = Density(1f)) {
            TemaPrivChat { Box(Modifier.fillMaxSize()) { contenido() } }
        }
        try {
            var reloj = 0L
            var png = ByteArray(0)
            repeat(20) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(30)
            }
            File(salida, "$nombre.png").writeBytes(png)
        } finally {
            escena.close()
        }
    }

    @Test
    fun laMallaPropiaSeVeEnAjustesYEnElDialogoDelChat() {
        val dir = Files.createTempDirectory("privchat-malla-propia").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la malla propia".toCharArray()))
        try {
            s.preferencias.condicionesAceptadas = true
            val otro = IdentityKeyPair.generate()
            s.ajustes.upsertContact(otro.peerId, "Marta", "martamartamartamartamartamartamartamartamartamartamart.onion", otro.publicBundle(), true)
            s.engine.refresh()
            val (indice, _) = s.malla.propias.crear("Los dos", aparte = false)!!
            s.malla.propias.asignar(otro.peerId, indice)
            val contacto = s.engine.state.value.contacts.first { it.peerId == otro.peerId }

            val par = s.malla.mallaPropiaCon(otro.peerId)
            assertNotNull("con malla asignada el diálogo la enseña", par)
            val (propia, c) = par!!
            assertEquals("Los dos", propia.malla.nombre)
            assertEquals(MallasPropias.Uso.SIN_NOTICIAS, c.uso)
            pintar(760, 1500, "malla-ajustes-sin-noticias") { Column(Modifier.verticalScroll(rememberScrollState())) { ContenidoMalla(s) } }
            pintar(760, 700, "malla-dialogo-chat-sin-noticias") { DialogoMallaPropia(s, contacto, {}, {}) }

            // Se le oye por el canal de la malla: ya la usa.
            s.malla.propias.anotarOido(otro.peerId, indice)
            assertEquals(MallasPropias.Uso.LA_USA, s.malla.mallaPropiaCon(otro.peerId)!!.second.uso)
            pintar(760, 700, "malla-dialogo-chat-la-usa") { DialogoMallaPropia(s, contacto, {}, {}) }

            // Dejar de usarla: era el único contacto, así que la malla se quita entera.
            s.malla.dejarMallaPropia(otro.peerId) {}
            assertEquals(null, s.malla.mallaPropiaCon(otro.peerId))
            assertEquals(0, s.malla.propias.listar().size)
            pintar(760, 700, "malla-dialogo-chat-sin-malla") { DialogoMallaPropia(s, contacto, {}, {}) }
        } finally {
            s.close()
            dir.deleteRecursively()
        }
    }
}
