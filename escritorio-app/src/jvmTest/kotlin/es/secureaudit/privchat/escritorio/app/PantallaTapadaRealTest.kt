package es.secureaudit.privchat.escritorio.app

import org.junit.Assume.assumeTrue
import java.awt.Color
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Robot
import java.awt.image.BufferedImage
import javax.swing.JWindow
import javax.swing.SwingUtilities
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * Bloque 6 (O325): el tapado de las ventanas de PrivChat **en una pantalla de verdad**, con `Robot`. Solo a petición
 * (`PRIVCHAT_PANTALLA_REAL=1`), y con las condiciones que puso la sesión que coordina el 30-11:
 *
 * - la prueba abre **sus propias ventanas, siempre encima, que cubren entero el rectángulo que se captura**: una verde
 *   que hace de ventana compartida y una magenta que hace de ventana de PrivChat, dentro; así en la captura no puede
 *   salir nada de quien usa el PC;
 * - **la captura vive solo en memoria**: ninguna imagen al disco; solo números (la media del gris en la zona tapada y
 *   fuera de ella, y cuántos puntos magenta quedan);
 * - corta (unos segundos); no abre la webcam ni toca ninguna otra app.
 *
 * Se capturan varias veces: quieta, y con la ventana «de PrivChat» moviéndose entre capturas (se tapan la posición de
 * antes y la de después).
 */
class PantallaTapadaRealTest {

    private class Medida(val grisTapada: Double, val grisFuera: Double, val magenta: Int, val puntos: Int)

    private fun medir(img: BufferedImage, zona: Rectangle, ventana: Rectangle): Medida {
        val ex = img.width.toDouble() / zona.width
        val ey = img.height.toDouble() / zona.height
        // La zona tapada, en puntos de la captura, sin el margen; «fuera», a 12 puntos de ella como poco.
        val t = Rectangle(
            ((ventana.x - zona.x) * ex).toInt(), ((ventana.y - zona.y) * ey).toInt(),
            (ventana.width * ex).toInt(), (ventana.height * ey).toInt(),
        )
        val lejos = Rectangle(t.x - 12, t.y - 12, t.width + 24, t.height + 24)
        var sumaT = 0.0; var nT = 0; var sumaF = 0.0; var nF = 0; var magenta = 0
        for (y in 0 until img.height) for (x in 0 until img.width) {
            val c = img.getRGB(x, y)
            val r = c shr 16 and 0xff; val g = c shr 8 and 0xff; val b = c and 0xff
            val gris = 0.299 * r + 0.587 * g + 0.114 * b
            if (r > 180 && b > 180 && g < 90) magenta++
            if (t.contains(x, y)) { sumaT += gris; nT++ } else if (!lejos.contains(x, y)) { sumaF += gris; nF++ }
        }
        return Medida(sumaT / maxOf(1, nT), sumaF / maxOf(1, nF), magenta, img.width * img.height)
    }

    private fun ventana(color: Color, r: Rectangle): JWindow {
        var w: JWindow? = null
        SwingUtilities.invokeAndWait {
            w = JWindow().apply {
                bounds = r
                isAlwaysOnTop = true
                contentPane.background = color
                isVisible = true
                toFront()
            }
        }
        return w!!
    }

    @Test
    fun lasVentanasDePrivChatSalenTapadasEnNegroEnLaCapturaDeVerdad() {
        assumeTrue("solo a petición: PRIVCHAT_PANTALLA_REAL=1", System.getenv("PRIVCHAT_PANTALLA_REAL") == "1")
        assumeTrue("sin pantalla", !GraphicsEnvironment.isHeadless())
        val inicio = java.time.LocalTime.now().withNano(0)
        val b = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds
        // La ventana «compartida» en medio de la pantalla principal; la zona capturada, dentro de ella con 20 de margen.
        val compartida = Rectangle(b.x + b.width / 2 - 320, b.y + b.height / 2 - 220, 640, 440)
        val zona = Rectangle(compartida.x + 20, compartida.y + 20, compartida.width - 40, compartida.height - 40)
        val dePrivChat = Rectangle(zona.x + 150, zona.y + 100, 220, 140)
        val verde = ventana(Color(0, 200, 0), compartida)
        val magenta = ventana(Color(255, 0, 255), dePrivChat)
        val lineas = ArrayList<String>()
        try {
            Thread.sleep(600)
            val robot = Robot()
            // Lo que tapa producción, con la ventana «de PrivChat» como única ventana de la app (la verde hace de otra app).
            val propias = { listOf(Rectangle(magenta.bounds)) }
            // 1) Quieta, cinco capturas.
            val quietas = (1..5).map { capturarTapada(robot, zona, propias) }
            // 2) Moviéndose entre capturas y durante ellas: se tapan la posición de antes y la de después.
            val movidas = ArrayList<Pair<BufferedImage, Rectangle>>()
            for (i in 1..8) {
                val nueva = Rectangle(dePrivChat.x + i * 9, dePrivChat.y + i * 5, dePrivChat.width, dePrivChat.height)
                val mueve = Thread { SwingUtilities.invokeAndWait { magenta.bounds = nueva } }
                mueve.start()
                val img = capturarTapada(robot, zona, propias)
                mueve.join()
                movidas += img to Rectangle(magenta.bounds)
                Thread.sleep(60)
            }
            // 3) Sin tapar, para saber que la captura ve de verdad las dos ventanas (el control).
            val sinTapar = capturarTapada(robot, zona, ventanas = { emptyList() })
            val escala = quietas[0].width.toDouble() / zona.width
            lineas += "hora de inicio: $inicio · pantalla ${b.width}x${b.height} · escala ${"%.2f".format(escala)} · zona ${zona.width}x${zona.height} (captura ${quietas[0].width}x${quietas[0].height})"
            val control = medir(sinTapar, zona, dePrivChat)
            lineas += "control sin tapar: gris en la ventana «de PrivChat» %.1f · fuera %.1f · puntos magenta %d de %d".format(control.grisTapada, control.grisFuera, control.magenta, control.puntos)
            for ((i, img) in quietas.withIndex()) {
                val m = medir(img, zona, dePrivChat)
                lineas += "quieta $i: gris en la zona tapada %.2f · fuera %.1f · puntos magenta %d".format(m.grisTapada, m.grisFuera, m.magenta)
            }
            for ((i, par) in movidas.withIndex()) {
                val m = medir(par.first, zona, par.second)
                lineas += "moviéndose $i: gris en la zona tapada (posición final) %.2f · fuera %.1f · puntos magenta %d".format(m.grisTapada, m.grisFuera, m.magenta)
            }
            val fin = java.time.LocalTime.now().withNano(0)
            lineas += "hora de fin: $fin"
            println(lineas.joinToString("\n"))
            System.getenv("PRIVCHAT_PANTALLA_REAL_SALIDA")?.let { java.io.File(it).writeText(lineas.joinToString("\n") + "\n") }
            // El control tiene que ver la ventana magenta (si no, la captura no ve nada y lo demás no prueba nada).
            assertTrue("el control no ve la ventana magenta: ${control.magenta}", control.magenta > 10_000)
            assertTrue("el control no ve la verde: ${control.grisFuera}", control.grisFuera > 60)
            for (img in quietas) {
                val m = medir(img, zona, dePrivChat)
                assertEquals("quieta: ni un punto magenta", 0, m.magenta)
                assertTrue("quieta: la zona tapada, negra: ${m.grisTapada}", m.grisTapada < 1.0)
                assertTrue("quieta: fuera se ve la verde: ${m.grisFuera}", m.grisFuera > 60)
            }
            for ((img, r) in movidas) {
                val m = medir(img, zona, r)
                assertEquals("moviéndose: ni un punto magenta", 0, m.magenta)
            }
        } finally {
            SwingUtilities.invokeAndWait {
                magenta.dispose()
                verde.dispose()
            }
        }
    }

    /** Lo que de verdad se tapa en producción: las ventanas que se ven, sin las minimizadas. */
    @Test
    fun lasVentanasPropiasSonLasQueSeVenYNoLasMinimizadas() {
        assumeTrue("solo a petición: PRIVCHAT_PANTALLA_REAL=1", System.getenv("PRIVCHAT_PANTALLA_REAL") == "1")
        assumeTrue("sin pantalla", !GraphicsEnvironment.isHeadless())
        val b = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds
        val r1 = Rectangle(b.x + 40, b.y + 40, 120, 80)
        var marco: Frame? = null
        val w = ventana(Color(255, 0, 255), r1)
        try {
            SwingUtilities.invokeAndWait {
                marco = Frame().apply { setBounds(b.x + 300, b.y + 40, 120, 80); isAlwaysOnTop = true; isVisible = true; extendedState = Frame.ICONIFIED }
            }
            Thread.sleep(400)
            val v = ventanasPropias()
            assertTrue("la que se ve está: $v", v.any { it == Rectangle(w.bounds) })
            assertTrue("la minimizada no: $v", v.none { it == Rectangle(marco!!.bounds) && marco!!.extendedState and Frame.ICONIFIED != 0 })
        } finally {
            SwingUtilities.invokeAndWait {
                w.dispose()
                marco?.dispose()
            }
        }
    }
}
