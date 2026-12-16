package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

/**
 * Lo que se vio el 03-10-2026 en un PC con la 1.6.0, reproducido con
 * **los servicios de verdad** (almacén cifrado estrenado, motor, canales) y
 * **las pantallas de verdad** (`Conversacion`, `PanelCanalPropio`), sin
 * ventana, y mirando los píxeles:
 *
 * 1. Elegir un fondo de chat «no hacía nada»: el token se guardaba y la
 *    cabecera lo ofrecía, pero la lista de mensajes no lo pintaba (nadie
 *    llamaba a `Modifier.fondoDeChat`). Se dibuja el mismo chat sin fondo y
 *    con «oceano» y se exige que la zona de la lista cambie.
 * 2. Una foto publicada en un canal propio no se veía en el PC aunque los
 *    suscriptores del teléfono sí: `decodificarImagen` tiene un tope de 1
 *    megapíxel y una foto de canal sale de `paraTope` con hasta 2048 px de
 *    lado (una captura de teléfono, 1080×2400, queda en 921×2048 = 1,9 Mpx).
 *    Las pruebas anteriores usaban fotos pequeñas y por eso pasaban. Aquí la
 *    foto es una captura naranja de 1080×2400 y se busca el naranja.
 *
 * Sin Tor: no se llama a `arrancar()`. Deja las capturas en
 * build/capturas-real para mirarlas a ojo.
 */
class EscritorioRealCapturaTest {

    private val salida = File("build/capturas-real").apply { mkdirs() }

    private fun servicios(nombre: String): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-$nombre").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para la captura real".toCharArray())
        val s = ServiciosEscritorio(almacen)
        s.preferencias.condicionesAceptadas = true
        return s
    }

    private fun pintar(ancho: Int, alto: Int, nombre: String, contenido: @androidx.compose.runtime.Composable () -> Unit): BufferedImage {
        val escena = ImageComposeScene(width = ancho, height = alto, density = Density(1f)) {
            TemaPrivChat { Box(Modifier.fillMaxSize()) { contenido() } }
        }
        try {
            var reloj = 0L
            var png = ByteArray(0)
            // Lo que se descodifica fuera del hilo que pinta necesita tiempo real.
            repeat(30) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(50)
            }
            File(salida, "$nombre.png").writeBytes(png)
            return ImageIO(png)
        } finally {
            escena.close()
        }
    }

    private fun ImageIO(png: ByteArray): BufferedImage = javax.imageio.ImageIO.read(ByteArrayInputStream(png))

    @Test
    fun elFondoElegidoSePintaEnLaListaDeMensajes() {
        val s = servicios("fondo")
        try {
            sembrarDemo(s, "es")
            val contacto = s.engine.state.value.contacts.first()
            val mensajes = s.engine.state.value.messages(contacto.peerId)
            assertTrue("la demostracion siembra mensajes", mensajes.isNotEmpty())
            val sinFondo = pintar(900, 700, "chat-sin-fondo") {
                Conversacion(s, contacto.peerId, esGrupo = false, soloLectura = false, mensajes = mensajes, contacto = contacto)
            }
            // Lo que hace la cabecera al elegir: guardar el token en los ajustes.
            s.ajustes.setSetting(FondosChat.clave(contacto.peerId), "oceano")
            val conFondo = pintar(900, 700, "chat-fondo-oceano") {
                Conversacion(s, contacto.peerId, esGrupo = false, soloLectura = false, mensajes = mensajes, contacto = contacto)
            }
            // La zona de la lista, lejos de la cabecera y del compositor.
            var distintos = 0
            for (y in 200 until 500 step 2) for (x in 100 until 800 step 2) {
                if (sinFondo.getRGB(x, y) != conFondo.getRGB(x, y)) distintos++
            }
            assertTrue("con el fondo «oceano» la lista tiene que cambiar ($distintos pixeles distintos)", distintos > 5_000)
        } finally {
            s.close()
        }
    }

    @Test
    fun laFotoDeUnCanalPropioSeVeEnElPc() {
        val s = servicios("canal")
        try {
            val canalId = s.canales.crearCanal("Canal de prueba", "fotos")
            // Una captura de telefono: 1080x2400, naranja.
            val captura = BufferedImage(1080, 2400, BufferedImage.TYPE_INT_ARGB)
            captura.createGraphics().apply { color = Color(255, 120, 0); fillRect(0, 0, 1080, 2400); dispose() }
            val png = ByteArrayOutputStream().also { javax.imageio.ImageIO.write(captura, "png", it) }.toByteArray()
            // Exactamente lo que hace el boton «Adjuntar» del canal.
            val limpia = Imagenes.paraTope(png, 900 * 1024)!!
            s.canales.publicarFoto(canalId, limpia.jpeg, "")
            val canal = s.canales.state.value.propios.first { it.canalId == canalId }
            assertTrue("la publicacion lleva la foto", canal.publicaciones.any { it.media != null })
            val imagen = pintar(1000, 700, "canal-con-foto") { PanelCanalPropio(s, canal) }
            var naranjas = 0
            for (y in 0 until imagen.height step 2) for (x in 0 until imagen.width step 2) {
                val c = Color(imagen.getRGB(x, y))
                if (c.red > 200 && c.green in 80..160 && c.blue < 60) naranjas++
            }
            assertTrue("la foto publicada tiene que verse en el canal propio ($naranjas pixeles naranjas)", naranjas > 2_000)
        } finally {
            s.close()
        }
    }
}
