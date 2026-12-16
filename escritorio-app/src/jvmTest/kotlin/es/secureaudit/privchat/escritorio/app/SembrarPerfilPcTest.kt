package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO

/**
 * Deja en `build/perfil-pc` un perfil **para abrir con la aplicacion
 * empaquetada de verdad** (`PrivChat.exe --datos build/perfil-pc --demo es
 * --pantalla chat`): la demostracion de siempre, el chat principal con el
 * fondo «oceano» ya elegido y un canal propio con una foto de 1080x2400
 * publicada. Es lo que no se veia el 03-10-2026 en un PC (fallos 94
 * y 95); con esto se mira en la ventana real, no solo en una prueba.
 *
 * La frase es la misma que usa `--demo` (FRASE_DE_PRUEBA de Raiz.kt) para que
 * la ventana lo abra sola. Idempotente: si el perfil ya existe, no hace nada.
 */
class SembrarPerfilPcTest {

    @Test
    fun dejaUnPerfilSembradoParaLaVentanaReal() {
        val dir = File("build/perfil-pc").absoluteFile
        if (AlmacenEscritorio.existe(dir)) {
            println("perfil ya sembrado en $dir")
            return
        }
        dir.mkdirs()
        val almacen = AlmacenEscritorio.estrenar(dir, "abeja rio nube ancla musgo".toCharArray())
        ServiciosEscritorio(almacen).use { s ->
            s.preferencias.condicionesAceptadas = true
            s.preferencias.presentacionVista = true
            sembrarDemo(s, "es")
            val principal = s.engine.state.value.contacts.first { it.name == contactoPrincipalDemo("es") }
            s.ajustes.setSetting(FondosChat.clave(principal.peerId), "oceano")
            val canalId = s.canales.crearCanal("Canal de fotos", "para mirar la foto en la ventana")
            val captura = BufferedImage(1080, 2400, BufferedImage.TYPE_INT_ARGB)
            captura.createGraphics().apply {
                color = Color(255, 120, 0); fillRect(0, 0, 1080, 2400)
                color = Color.WHITE; fillRect(140, 300, 800, 1800)
                dispose()
            }
            val png = ByteArrayOutputStream().also { ImageIO.write(captura, "png", it) }.toByteArray()
            val limpia = Imagenes.paraTope(png, 900 * 1024)!!
            s.canales.publicar(canalId, "Primera publicacion, de texto")
            s.canales.publicarFoto(canalId, limpia.jpeg, "una captura de 1080x2400")
            assertTrue(s.canales.state.value.propios.first { it.canalId == canalId }.publicaciones.any { it.media != null })
        }
        println("perfil sembrado en $dir")
    }
}
