package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.graphics.toAwtImage
import es.secureaudit.privchat.escritorio.CamaraNativa
import es.secureaudit.privchat.escritorio.H264Nativo
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.image.BufferedImage
import javax.swing.JComponent
import javax.swing.JWindow
import javax.swing.SwingUtilities

/**
 * Prueba final del 30-11, segunda ronda: quien comparte ve lo que se manda (la vista previa sale de los fotogramas ya
 * reducidos, con lo tapado en negro) y el emisor sabe cuánto tapa PrivChat. Con `Robot` de verdad sobre **ventanas
 * propias siempre encima** (una hoja clara que hace de otra app y una magenta que hace de PrivChat), nunca la pantalla
 * de quien usa el PC; nada al disco salvo los números. Solo a petición (`PRIVCHAT_PANTALLA_REAL=1`); unos diez segundos.
 */
class VistaPreviaRealTest {

    private class Clara : JComponent() {
        override fun paintComponent(g: java.awt.Graphics) {
            g.color = Color(235, 240, 245)
            g.fillRect(0, 0, width, height)
            g.color = Color(40, 40, 40)
            for (y in 10 until height step 22) g.drawString("1.234,56   7.890,12   3.456,78   9.012,34", 10, y)
        }
    }

    /** Por ciento de puntos casi negros y número de puntos magenta de la vista. */
    private fun medir(img: BufferedImage): Pair<Double, Int> {
        var negros = 0
        var magentas = 0
        for (y in 0 until img.height) for (x in 0 until img.width) {
            val c = img.getRGB(x, y)
            val r = c shr 16 and 0xff; val g = c shr 8 and 0xff; val b = c and 0xff
            if (r < 20 && g < 20 && b < 20) negros++
            if (r > 170 && b > 170 && g < 100) magentas++
        }
        return negros * 100.0 / (img.width * img.height) to magentas
    }

    @Test
    fun quienComparteVeLoQueSeMandaYElEmisorSabeCuantoTapaPrivChat() {
        assumeTrue("solo a petición: PRIVCHAT_PANTALLA_REAL=1", System.getenv("PRIVCHAT_PANTALLA_REAL") == "1")
        assumeTrue("sin pantalla", !GraphicsEnvironment.isHeadless())
        assumeTrue("sin H.264", CamaraNativa.cargar() && H264Nativo.puedeCodificar)
        val inicio = java.time.LocalTime.now().withNano(0)
        val b = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds
        val compartida = Rectangle(b.x + (b.width - 840) / 2, b.y + (b.height - 520) / 2, 840, 520)
        val zona = Rectangle(compartida.x + 20, compartida.y + 20, 800, 480)
        // «PrivChat» tapa primero el 80 % de la zona (una ventana grande delante) y luego un trocito.
        val grande = Rectangle(zona.x, zona.y, 800, 384)
        val pequena = Rectangle(zona.x + 600, zona.y + 360, 160, 96)
        lateinit var clara: JWindow
        lateinit var magenta: JWindow
        SwingUtilities.invokeAndWait {
            clara = JWindow().apply { bounds = compartida; isAlwaysOnTop = true; contentPane = Clara(); isVisible = true }
            magenta = JWindow().apply { bounds = grande; isAlwaysOnTop = true; contentPane.background = Color(255, 0, 255); isVisible = true; toFront() }
        }
        val emisor = EmisorPantallaJvm(ventanas = { listOf(Rectangle(magenta.bounds)) })
        val lineas = ArrayList<String>()
        try {
            Thread.sleep(500)
            emisor.empezar(ZonaPantallaJvm(zona, todaLaPantalla = false), { true }, {}) { _, _, _ -> }
            Thread.sleep(3_000)
            val vista1 = emisor.vista.value?.toAwtImage()
            val tapado1 = emisor.tapadoPorMil.value
            SwingUtilities.invokeAndWait { magenta.bounds = pequena }
            Thread.sleep(3_000)
            val vista2 = emisor.vista.value?.toAwtImage()
            val tapado2 = emisor.tapadoPorMil.value
            assertTrue("hay vista previa", vista1 != null && vista2 != null)
            val (negros1, magentas1) = medir(vista1!!)
            val (negros2, magentas2) = medir(vista2!!)
            lineas += "hora de inicio: $inicio · zona ${zona.width}x${zona.height} · vista ${vista1.width}x${vista1.height}"
            lineas += "PrivChat delante del 80 %%: tapado %d ‰ · la vista, %.1f %% negra · %d puntos magenta".format(tapado1, negros1, magentas1)
            lineas += "PrivChat en un rincón (4 %%): tapado %d ‰ · la vista, %.1f %% negra · %d puntos magenta".format(tapado2, negros2, magentas2)
            lineas += "hora de fin: ${java.time.LocalTime.now().withNano(0)}"
            println(lineas.joinToString("\n"))
            System.getenv("PRIVCHAT_PANTALLA_REAL_SALIDA")?.let { java.io.File(it).appendText(lineas.joinToString("\n") + "\n") }
            assertTrue("la vista cabe en 480×270: ${vista1.width}x${vista1.height}", vista1.width <= 480 && vista1.height <= 270)
            assertTrue("con PrivChat delante, se avisa: $tapado1", tapado1 > AVISO_TAPADO_POR_MIL)
            assertTrue("y la vista enseña el negro que ven los demás: $negros1 %", negros1 > 60.0)
            assertTrue("con PrivChat en un rincón, no se avisa: $tapado2", tapado2 < AVISO_TAPADO_POR_MIL)
            assertTrue("y la vista enseña lo de detrás: $negros2 %", negros2 < 15.0)
            assertTrue("nunca sale la ventana de PrivChat en la vista", magentas1 == 0 && magentas2 == 0)
        } finally {
            emisor.parar()
            SwingUtilities.invokeAndWait { magenta.dispose(); clara.dispose() }
        }
    }
}
