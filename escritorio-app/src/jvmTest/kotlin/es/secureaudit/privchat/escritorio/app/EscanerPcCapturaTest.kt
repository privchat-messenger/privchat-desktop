package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Polygon
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * El escáner del escritorio con **los servicios de verdad** y **la pantalla
 * de verdad** (`ContenidoEscaner`, lo mismo que va dentro del diálogo), sin
 * ventana: dos fotos de folios torcidos, el recorte con la hoja ya
 * encontrada, «Usar» con clics, la tira de páginas y «Enviar PDF», que tiene
 * que dejar el PDF en Mis notas. Lo único que no pasa por aquí es el
 * selector nativo de ficheros (`inicial` da las fotos que daría).
 *
 * Deja las capturas en build/capturas-escaner para mirarlas a ojo.
 */
@OptIn(ExperimentalComposeUiApi::class)
class EscanerPcCapturaTest {

    private val salida = File("build/capturas-escaner").apply { mkdirs() }

    private fun foto(semilla: Int): ByteArray {
        val w = 1600; val h = 1200
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = if (semilla == 0) Color(110, 75, 50) else Color(60, 62, 70)
        g.fillRect(0, 0, w, h)
        g.stroke = BasicStroke(2f)
        g.color = Color(90, 60, 40)
        for (y in 0 until h step 37) g.drawLine(0, y, w, y + 15)
        val xs = if (semilla == 0) intArrayOf(520, 1130, 1210, 430) else intArrayOf(450, 1100, 1150, 380)
        val ys = if (semilla == 0) intArrayOf(140, 190, 1060, 1010) else intArrayOf(210, 120, 1030, 1090)
        g.color = Color(246, 245, 240)
        g.fillPolygon(Polygon(xs, ys, 4))
        g.color = Color(30, 30, 40)
        for (k in 0 until 18) {
            val t = 0.12 + k * 0.042
            val x0 = xs[0] + (xs[3] - xs[0]) * t + 60; val y0 = ys[0] + (ys[3] - ys[0]) * t
            val x1 = xs[1] + (xs[2] - xs[1]) * t - 120; val y1 = ys[1] + (ys[2] - ys[1]) * t
            g.stroke = BasicStroke(9f)
            g.drawLine(x0.toInt(), y0.toInt(), x1.toInt(), y1.toInt())
        }
        g.dispose()
        val out = ByteArrayOutputStream()
        ImageIO.write(img, "jpg", out)
        return out.toByteArray()
    }

    @Test
    fun dosFotosAcabanEnUnPdfEnMisNotas() {
        val dir = Files.createTempDirectory("privchat-escaner").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para el escaner".toCharArray())
        val s = ServiciosEscritorio(almacen)
        s.preferencias.condicionesAceptadas = true
        var cerrado = false
        val fotos = listOf(foto(0), foto(1))
        val escena = ImageComposeScene(width = 900, height = 760, density = Density(1f)) {
            TemaPrivChat {
                // Como dentro del diálogo: sobre una Surface.
                androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    ContenidoEscaner(s, s.engine.peerId, alCerrar = { cerrado = true }, inicial = fotos.map { f -> { f } })
                }
            }
        }
        var reloj = 0L
        fun pintar(nombre: String? = null, vueltas: Int = 30): BufferedImage {
            var png = ByteArray(0)
            repeat(vueltas) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(60)
            }
            if (nombre != null) File(salida, "$nombre.png").writeBytes(png)
            return ImageIO.read(ByteArrayInputStream(png))
        }
        fun clic(x: Float, y: Float) {
            escena.sendPointerEvent(PointerEventType.Move, Offset(x, y))
            escena.sendPointerEvent(PointerEventType.Press, Offset(x, y))
            reloj += 30_000_000L
            escena.render(reloj)
            escena.sendPointerEvent(PointerEventType.Release, Offset(x, y))
        }
        try {
            // 1) El recorte de la primera foto, con la hoja encontrada.
            val recorte = pintar("1-recorte")
            val acento = java.awt.Color(recorte.getRGB(0, 0)) // fondo, para comparar
            var trazo = 0
            for (y in 60 until 680 step 2) for (x in 0 until 900 step 2) {
                val c = Color(recorte.getRGB(x, y))
                // El blanco de las asas de las esquinas sobre la foto oscura.
                if (c.red > 250 && c.green > 250 && c.blue > 250) trazo++
            }
            assertTrue("se ven las asas y la hoja en el recorte ($trazo, fondo $acento)", trazo > 200)

            // 2) «Usar» (abajo a la derecha) dos veces: una por foto.
            clic(850f, 728f)
            pintar("2-recorte-segunda")
            clic(850f, 728f)
            val paginas = pintar("3-paginas", vueltas = 50)
            // Dos miniaturas: zonas claras (las hojas enderezadas) en la rejilla.
            var claros = 0
            for (y in 80 until 360 step 2) for (x in 16 until 500 step 2) {
                val c = Color(paginas.getRGB(x, y))
                if (c.red > 225 && c.green > 225 && c.blue > 215) claros++
            }
            assertTrue("se ven las páginas enderezadas en la rejilla ($claros)", claros > 3000)

            // 3) «Enviar PDF» (la última fila, a la derecha).
            clic(820f, 728f)
            pintar("4-enviando", vueltas = 40)
            val limite = System.currentTimeMillis() + 30_000
            while (!cerrado && System.currentTimeMillis() < limite) pintar(vueltas = 5)
            assertTrue("la pantalla se cierra tras enviar", cerrado)
            val nota = s.engine.state.value.messages(s.engine.peerId).firstOrNull { it.attachment?.name?.endsWith(".pdf") == true }
            assertTrue("el PDF está en Mis notas", nota != null)
            val pdf = ByteArrayOutputStream().also { s.engine.copiarAdjuntoA(nota!!.attachment!!.id, it) }.toByteArray()
            val texto = String(pdf, Charsets.ISO_8859_1)
            assertTrue(texto.startsWith("%PDF-1.4"))
            assertEquals(2, Regex("/Type /Page ").findAll(texto).count())
            File(salida, nota!!.attachment!!.name).writeBytes(pdf)
            println("PDF enviado: ${nota.attachment!!.name} (${pdf.size} bytes)")
            // Y las páginas intermedias ya no están.
            assertTrue("sin restos en disco", s.carpetaEscaner.listFiles().isNullOrEmpty())
        } finally {
            escena.close()
            s.close()
            dir.deleteRecursively()
        }
    }
}
