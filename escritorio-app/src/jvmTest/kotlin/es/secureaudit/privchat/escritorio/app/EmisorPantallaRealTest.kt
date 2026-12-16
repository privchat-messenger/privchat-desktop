package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.CamaraNativa
import es.secureaudit.privchat.escritorio.H264Nativo
import es.secureaudit.privchat.llamada.EncuadreVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.Graphics
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.JComponent
import javax.swing.JWindow
import javax.swing.SwingUtilities

/**
 * Bloque 6: el emisor de pantalla de verdad, de punta a punta — `Robot`, el tapado, la reducción, el H.264 del sistema,
 * el cable ([EncuadreVideo]) y el descodificador —, sobre **ventanas propias siempre encima** que cubren entera la zona
 * capturada (una hoja de cálculo dibujada y una ventana magenta que hace de PrivChat). Solo a petición
 * (`PRIVCHAT_PANTALLA_REAL=1`); nada al disco salvo los números; unos diez segundos.
 */
class EmisorPantallaRealTest {

    private class Hoja : JComponent() {
        override fun paintComponent(g0: Graphics) {
            val g = g0 as java.awt.Graphics2D
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.color = Color.WHITE
            g.fillRect(0, 0, width, height)
            g.font = Font(Font.SANS_SERIF, Font.PLAIN, 13)
            val r = java.util.Random(7)
            for (fila in 0 until height / 22) for (col in 0 until width / 120) {
                g.color = Color(210, 214, 220)
                g.drawRect(col * 120, fila * 22, 120, 22)
                g.color = Color(30, 30, 30)
                g.drawString("%,.2f".format(r.nextInt(900_000) / 100.0), col * 120 + 6, fila * 22 + 16)
            }
        }
    }

    @Test
    fun laPantallaSaleLlegaSeVeYLaVentanaDePrivChatNoSale() {
        assumeTrue("solo a petición: PRIVCHAT_PANTALLA_REAL=1", System.getenv("PRIVCHAT_PANTALLA_REAL") == "1")
        assumeTrue("sin pantalla", !GraphicsEnvironment.isHeadless())
        assumeTrue("sin H.264", CamaraNativa.cargar() && H264Nativo.puedeCodificar && H264Nativo.puedeVer)
        val inicio = java.time.LocalTime.now().withNano(0)
        val b = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds
        val compartida = Rectangle(b.x + (b.width - 1040) / 2, b.y + (b.height - 640) / 2, 1040, 640)
        val zona = Rectangle(compartida.x + 20, compartida.y + 20, 1000, 600)
        val dePrivChat = Rectangle(zona.x + 300, zona.y + 200, 260, 160)
        lateinit var hoja: JWindow
        lateinit var magenta: JWindow
        SwingUtilities.invokeAndWait {
            hoja = JWindow().apply { bounds = compartida; isAlwaysOnTop = true; contentPane = Hoja(); isVisible = true }
            magenta = JWindow().apply { bounds = dePrivChat; isAlwaysOnTop = true; contentPane.background = Color(255, 0, 255); isVisible = true; toFront() }
        }
        val emisor = EncuadreVideo.Emisor()
        val receptor = EncuadreVideo.Receptor()
        val tamanos = ArrayList<Int>()
        val claves = AtomicInteger(0)
        val desbordes = AtomicInteger(0)
        var dec = 0L
        var ultima: BufferedImage? = null
        var primeraImagenMs = -1L
        // En la prueba, «de PrivChat» es solo la magenta (la hoja hace de otra app).
        val pantalla = EmisorPantallaJvm(ventanas = { listOf(Rectangle(magenta.bounds)) })
        val t0 = System.currentTimeMillis()
        try {
            Thread.sleep(500)
            pantalla.empezar(ZonaPantallaJvm(zona, false), { emisor.pendiente == 0 }, {}) { datos, clave, _ ->
                synchronized(tamanos) { tamanos += datos.size }
                if (clave) claves.incrementAndGet()
                emisor.meter(datos, clave, 0)
                if (emisor.pidaClaveLeida()) desbordes.incrementAndGet()
            }
            var proximo = System.currentTimeMillis()
            while (System.currentTimeMillis() - t0 < 10_000) {
                proximo += EncuadreVideo.PERIODO_MS
                val espera = proximo - System.currentTimeMillis()
                if (espera > 0) Thread.sleep(espera)
                for (f in receptor.meter(emisor.siguiente())) {
                    if (dec == 0L) {
                        if (!f.clave) continue
                        dec = H264Nativo.decodificadorCrear()
                    }
                    val r = H264Nativo.decodificar(dec, f.datos) ?: continue
                    val w = ((r[0].toInt() and 0xff) shl 24) or ((r[1].toInt() and 0xff) shl 16) or ((r[2].toInt() and 0xff) shl 8) or (r[3].toInt() and 0xff)
                    val h = ((r[4].toInt() and 0xff) shl 24) or ((r[5].toInt() and 0xff) shl 16) or ((r[6].toInt() and 0xff) shl 8) or (r[7].toInt() and 0xff)
                    if (w <= 0 || h <= 0 || r.size < 8 + w * h * 4) continue
                    val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
                    var o = 8
                    for (y in 0 until h) for (x in 0 until w) {
                        img.setRGB(x, y, ((r[o].toInt() and 0xff) shl 16) or ((r[o + 1].toInt() and 0xff) shl 8) or (r[o + 2].toInt() and 0xff)); o += 4
                    }
                    ultima = img
                    if (primeraImagenMs < 0) primeraImagenMs = System.currentTimeMillis() - t0
                }
            }
        } finally {
            pantalla.parar()
            if (dec != 0L) H264Nativo.cerrar(dec)
            SwingUtilities.invokeAndWait { magenta.dispose(); hoja.dispose() }
        }
        val img = ultima
        assertTrue("no se ha visto ninguna imagen", img != null)
        img!!
        // Lo que se ve: en la zona de la ventana «de PrivChat», negro; fuera, la hoja (blanca con cifras).
        val ex = img.width.toDouble() / zona.width
        val ey = img.height.toDouble() / zona.height
        val t = Rectangle(((dePrivChat.x - zona.x) * ex).toInt() + 4, ((dePrivChat.y - zona.y) * ey).toInt() + 4, (dePrivChat.width * ex).toInt() - 8, (dePrivChat.height * ey).toInt() - 8)
        var rojos = 0; var magentas = 0; var sumaT = 0.0; var nT = 0; var sumaF = 0.0; var nF = 0; var oscuros = 0
        for (y in 0 until img.height) for (x in 0 until img.width) {
            val c = img.getRGB(x, y)
            val r = c shr 16 and 0xff; val g = c shr 8 and 0xff; val bl = c and 0xff
            if (r > 170 && bl > 170 && g < 100) magentas++
            // El borde rojo de la zona (opción A) va por fuera: en lo que se ve no puede salir.
            if (r > 180 && g < 90 && bl < 90) rojos++
            val gris = 0.299 * r + 0.587 * g + 0.114 * bl
            if (t.contains(x, y)) { sumaT += gris; nT++ } else if (x < t.x - 20 || x > t.x + t.width + 20 || y < t.y - 20 || y > t.y + t.height + 20) {
                sumaF += gris; nF++; if (gris < 100) oscuros++
            }
        }
        val lineas = listOf(
            "hora de inicio: $inicio · escala ${"%.2f".format(java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.defaultTransform.scaleX)}",
            "fotogramas: ${tamanos.size} · claves: ${claves.get()} · el mayor: ${tamanos.maxOrNull()} B · desbordes de la cola: ${desbordes.get()}",
            "primera imagen en quien mira: a los ${primeraImagenMs} ms · tamaño ${img.width}x${img.height}",
            "en la zona de la ventana «de PrivChat»: gris medio %.1f · fuera: gris medio %.1f, puntos oscuros (letras y rejilla) %.1f %% · puntos magenta %d · puntos rojos del borde %d".format(sumaT / nT, sumaF / nF, oscuros * 100.0 / nF, magentas, rojos),
            "hora de fin: ${java.time.LocalTime.now().withNano(0)}",
        )
        println(lineas.joinToString("\n"))
        System.getenv("PRIVCHAT_PANTALLA_REAL_SALIDA")?.let { java.io.File(it).appendText(lineas.joinToString("\n") + "\n") }
        assertEquals("ni un punto magenta en lo que se ve", 0, magentas)
        assertEquals("ni un punto del borde rojo en lo que se ve", 0, rojos)
        assertTrue("la zona de PrivChat, negra: ${sumaT / nT}", sumaT / nT < 12)
        assertTrue("fuera, la hoja (clara con letras): ${sumaF / nF}", sumaF / nF > 180)
        assertTrue("se ven letras y rejilla: ${oscuros * 100.0 / nF} %", oscuros * 100.0 / nF > 1.0)
        assertEquals("con la pantalla esperando al cable, la cola nunca se desborda", 0, desbordes.get())
        assertTrue("ningún fotograma por encima del tope del cable", (tamanos.maxOrNull() ?: 0) <= EncuadreVideo.MAX_FOTOGRAMA)
        assertTrue("la primera imagen llega en menos de 8 s: $primeraImagenMs", primeraImagenMs in 0..8_000)
    }
}
