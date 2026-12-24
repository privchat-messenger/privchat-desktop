package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.diario.AjustesDiario
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * La pagina del dia del diario con **los servicios de verdad** (almacen
 * cifrado estrenado y motor) y **la pantalla de verdad** (`Conversacion`),
 * sin ventana (docs/diseno-diario-notas.md §3.2): las notas de hoy salen con
 * las burbujas del chat y la caja de escribir de siempre, y una pagina pasada
 * no lleva caja. Sin Tor. Deja las capturas en build/capturas-diario-real.
 */
class DiarioRealCapturaTest {

    private val salida = File("build/capturas-diario-real").apply { mkdirs() }

    private fun pintar(nombre: String, contenido: @androidx.compose.runtime.Composable () -> Unit): java.awt.image.BufferedImage {
        val escena = ImageComposeScene(width = 1000, height = 760, density = Density(1f)) {
            TemaPrivChat { Box(Modifier.fillMaxSize()) { contenido() } }
        }
        try {
            var reloj = 0L
            var png = ByteArray(0)
            repeat(30) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(50)
            }
            File(salida, "$nombre.png").writeBytes(png)
            return javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(png))
        } finally {
            escena.close()
        }
    }

    @Test
    fun laPaginaDelDiaSonLasBurbujasDelChat() {
        val dir = Files.createTempDirectory("privchat-diario").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para el diario".toCharArray()))
        s.preferencias.condicionesAceptadas = true
        val antes = Triple(UltimaPestana.agenda, UltimaPestana.diario, UltimaPestana.dia)
        try {
            val yo = s.engine.peerId
            s.engine.sendText(yo, "Comprar el regalo de Berta")
            s.engine.sendText(yo, "- [ ] pan\n- [x] leche")
            s.engine.setAjustesDiario(AjustesDiario(animo = true, pregunta = true))
            val hoy = FormatoAgenda.hoy()
            s.engine.setAnimo(hoy, 4)
            s.engine.responderPregunta(hoy, "Llamar al dentista")
            val contacto = s.engine.state.value.contact(yo)!!
            val notas = s.engine.state.value.messages(yo)
            assertEquals("las dos notas y la respuesta", 3, notas.size)

            UltimaPestana.agenda = false
            UltimaPestana.diario = true
            UltimaPestana.dia = hoy
            val deHoy = pintar("dia-de-hoy") {
                Conversacion(s, yo, esGrupo = false, soloLectura = false, mensajes = notas, contacto = contacto)
            }
            UltimaPestana.dia = hoy.masDias(-1L)
            val deAyer = pintar("dia-de-ayer") {
                Conversacion(s, yo, esGrupo = false, soloLectura = false, mensajes = notas, contacto = contacto)
            }
            // La franja de abajo, donde va la caja de escribir: hoy la hay, ayer no.
            var distintos = 0
            for (y in 700 until 755 step 2) for (x in 20 until 980 step 2) {
                if (deHoy.getRGB(x, y) != deAyer.getRGB(x, y)) distintos++
            }
            assertTrue("la pagina de ayer no lleva caja de escribir ($distintos pixeles distintos)", distintos > 500)
        } finally {
            UltimaPestana.agenda = antes.first
            UltimaPestana.diario = antes.second
            UltimaPestana.dia = antes.third
            s.close()
        }
    }
}
