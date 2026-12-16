package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.CamaraNativa
import es.secureaudit.privchat.escritorio.H264Nativo
import es.secureaudit.privchat.escritorio.VentanasNativo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.JFrame
import javax.swing.JWindow
import javax.swing.SwingUtilities

/**
 * F-D de docs/diseno-vista-llamada.md (§3.4), de verdad en Windows: la nativa lista las ventanas del sistema (y no las
 * de PrivChat), pinta una aunque otra la tape, y compartirla la sigue; al cerrarla, la emisión se pausa. La ventana que
 * se comparte la abre esta prueba **en otro proceso suyo** (un `java` con una ventana magenta); ninguna ventana de
 * nadie más se mira ni se toca. Solo a petición (`PRIVCHAT_PANTALLA_REAL=1`); unos quince segundos; números, nada al disco.
 */
class VentanasNativoRealTest {

    private val fuente = """
        import javax.swing.*; import java.awt.*;
        public class VentanaDePrueba {
            public static void main(String[] a) throws Exception {
                SwingUtilities.invokeAndWait(() -> {
                    JFrame f = new JFrame(a[0]);
                    JPanel p = new JPanel(); p.setBackground(new Color(255, 0, 255));
                    f.setContentPane(p); f.setBounds(Integer.parseInt(a[1]), Integer.parseInt(a[2]), 520, 320);
                    f.setVisible(true);
                });
                Thread.sleep(60_000);
                System.exit(0);
            }
        }
    """.trimIndent()

    private fun magentaPorCiento(img: java.awt.image.BufferedImage): Double {
        var n = 0
        for (y in 0 until img.height step 2) for (x in 0 until img.width step 2) {
            val c = img.getRGB(x, y)
            if ((c shr 16 and 255) > 200 && (c and 255) > 200 && (c shr 8 and 255) < 60) n++
        }
        return n * 400.0 / (img.width * img.height)
    }

    @Test
    fun listaLasVentanasDeOtrosLaPintaAunqueLaTapenYAlCerrarlaSePausa() {
        assumeTrue("solo a petición: PRIVCHAT_PANTALLA_REAL=1", System.getenv("PRIVCHAT_PANTALLA_REAL") == "1")
        assumeTrue("solo Windows", System.getProperty("os.name").lowercase().startsWith("windows"))
        assumeTrue("sin pantalla", !GraphicsEnvironment.isHeadless())
        assumeTrue("sin la nativa", CamaraNativa.cargar() && H264Nativo.puedeCodificar)
        val inicio = java.time.LocalTime.now().withNano(0)
        val n = System.nanoTime() % 100_000
        val titulo = "PrivChat prueba ventana $n"
        val b = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds
        val x = b.x + (b.width - 520) / 2
        val y = b.y + (b.height - 320) / 2
        val dir = Files.createTempDirectory("privchat-ventana-prueba").toFile()
        val javaBin = File(System.getProperty("java.home"), "bin/java").absolutePath
        File(dir, "VentanaDePrueba.java").writeText(fuente)
        val otro = ProcessBuilder(javaBin, File(dir, "VentanaDePrueba.java").absolutePath, titulo, x.toString(), y.toString()).redirectErrorStream(true).start()
        lateinit var propia: JFrame
        lateinit var tapa: JWindow
        SwingUtilities.invokeAndWait {
            propia = JFrame("Propia $n").apply { setBounds(b.x + 10, b.y + 10, 200, 120); isVisible = true }
        }
        val lineas = ArrayList<String>()
        val emisor = EmisorPantallaJvm()
        try {
            // 1. Se lista (y la propia, no).
            var v: VentanasNativo.Ventana? = null
            val t0 = System.currentTimeMillis()
            while (v == null && System.currentTimeMillis() - t0 < 20_000) {
                Thread.sleep(300)
                v = VentanasNativo.ventanas().firstOrNull { it.titulo == titulo }
            }
            val todas = VentanasNativo.ventanas()
            assertTrue("se lista la ventana del otro proceso", v != null)
            assertFalse("y no las de PrivChat (este proceso)", todas.any { it.titulo == "Propia $n" })
            v!!
            // 2. Se pinta; y aunque una ventana (de este proceso, siempre encima) la tape, se pinta igual.
            Thread.sleep(500)
            val sola = VentanasNativo.imagen(v.id)!!
            SwingUtilities.invokeAndWait {
                tapa = JWindow().apply { bounds = Rectangle(x - 10, y - 10, 540, 340); isAlwaysOnTop = true; contentPane.background = Color(0, 160, 0); isVisible = true; toFront() }
            }
            Thread.sleep(500)
            val tapada = VentanasNativo.imagen(v.id)!!
            lineas += "hora de inicio: $inicio · ventanas listadas: ${todas.size} · la de prueba ${v.ancho}x${v.alto}"
            lineas += "pintada sola: ${sola.width}x${sola.height}, %.0f %% magenta · tapada por otra: %.0f %% magenta".format(magentaPorCiento(sola), magentaPorCiento(tapada))
            assertTrue("sola, se ve su magenta", magentaPorCiento(sola) > 60)
            assertTrue("tapada, se ve igual (PrintWindow)", magentaPorCiento(tapada) > 60)
            // 3. Compartirla: salen fotogramas; al cerrarla, se pausa.
            val fotogramas = AtomicInteger()
            emisor.empezar(VentanaJvm(v.id, v.titulo), { true }, {}) { _, _, _ -> fotogramas.incrementAndGet() }
            Thread.sleep(2_500)
            val antes = fotogramas.get()
            assertTrue("compartiéndola salen fotogramas: $antes", antes > 0)
            assertFalse("y no está en pausa", emisor.pausada.value)
            otro.destroy()
            otro.waitFor()
            val t1 = System.currentTimeMillis()
            while (!emisor.pausada.value && System.currentTimeMillis() - t1 < 5_000) Thread.sleep(100)
            lineas += "compartida: $antes fotogramas en 2,5 s · cerrada: en pausa a los ${System.currentTimeMillis() - t1} ms"
            assertTrue("cerrada, en pausa", emisor.pausada.value)
            lineas += "hora de fin: ${java.time.LocalTime.now().withNano(0)}"
            println(lineas.joinToString("\n"))
            System.getenv("PRIVCHAT_PANTALLA_REAL_SALIDA")?.let { File(it).appendText(lineas.joinToString("\n") + "\n") }
        } finally {
            emisor.parar()
            if (otro.isAlive) otro.destroyForcibly()
            SwingUtilities.invokeAndWait {
                propia.dispose()
                runCatching { tapa.dispose() }
            }
            dir.deleteRecursively()
        }
    }
}
