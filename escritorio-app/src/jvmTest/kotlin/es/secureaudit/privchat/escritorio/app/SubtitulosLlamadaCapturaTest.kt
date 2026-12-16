package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.chat.SubtitulosVer
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.EstadoLlamada
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * La pantalla de llamada con subtítulos (F5 de la traducción), pintada de
 * verdad en los cuatro estados y en una ventana baja: que la línea no pise ni
 * la calidad ni los consejos del pie. Capturas en `build/capturas/`.
 */
@OptIn(ExperimentalTestApi::class)
class SubtitulosLlamadaCapturaTest {
    private fun pintar(s: ServiciosEscritorio, e: EstadoLlamada, ancho: Int, alto: Int, nombre: String): java.awt.image.BufferedImage {
        val escena = ImageComposeScene(width = ancho, height = alto, density = Density(1f)) {
            TemaPrivChat { Box(Modifier.fillMaxSize()) { PantallaLlamadaPc(s, e) } }
        }
        try {
            var png = ByteArray(0)
            var reloj = 0L
            repeat(10) { reloj += 50_000_000L; png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes; Thread.sleep(30) }
            File("build/capturas").mkdirs()
            File("build/capturas/llamada-subtitulos-$nombre.png").writeBytes(png)
            return ImageIO.read(png.inputStream())
        } finally {
            escena.close()
        }
    }

    /** Filas (de arriba abajo) con algún píxel claro, entre x1 y x2: dónde hay texto. */
    private fun filasConTexto(img: java.awt.image.BufferedImage, x1: Int, x2: Int): List<Int> =
        (0 until img.height).filter { y -> (x1 until x2).any { x -> java.awt.Color(img.getRGB(x, y)).let { it.red > 150 && it.green > 150 && it.blue > 150 } } }

    @Test
    fun laLineaCabeSinPisarNada() {
        val dir = Files.createTempDirectory("privchat-subs-llamada").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la llamada".toCharArray()))
        val antes = MicroDePrueba.hay
        MicroDePrueba.hay = true
        try {
            sembrarDemo(s, "es")
            s.subtitulosEnLlamadas = true
            val c = s.engine.state.value.contacts.first { !it.esPropio }
            fun e(v: SubtitulosVer, texto: String = "") =
                EstadoLlamada.EnCurso(c.peerId, es.secureaudit.p2pmsg.comun.ahoraMs() - 83_000, false, false, false, 420, 20, 2, subtitulos = v, subtitulo = texto)
            val larga = "En las inmediaciones de la planta piden alojarse en el interior, apagar los acondicionadores de aire y no beber agua del grifo hasta nuevo aviso."
            for ((ancho, alto) in listOf(1000 to 720, 900 to 640, 800 to 520)) {
                pintar(s, e(SubtitulosVer.APAGADOS), ancho, alto, "apagados-$alto")
                pintar(s, e(SubtitulosVer.FALTA_PAQUETE), ancho, alto, "falta-$alto")
                pintar(s, e(SubtitulosVer.ATRASADO), ancho, alto, "atrasado-$alto")
                val img = pintar(s, e(SubtitulosVer.ACTIVOS, larga), ancho, alto, "activos-$alto")
                // Entre bloques de texto tiene que haber aire: ninguna racha de filas con texto de más de 90 px
                // (tres líneas de subtítulo son unas 75) en la columna central, por encima de los botones redondos.
                val filas = filasConTexto(img, ancho / 2 - 240, ancho / 2 + 240).filter { it < alto - 150 }
                var racha = 0; var peor = 0; var previa = -2
                for (y in filas) { racha = if (y == previa + 1) racha + 1 else 1; previa = y; if (racha > peor) peor = racha }
                assertTrue("textos pegados o pisados en ${ancho}x$alto: racha de $peor filas", peor <= 90)
            }
            s.subtitulosEnLlamadas = false
            pintar(s, e(SubtitulosVer.APAGADOS), 1000, 720, "sin-funcion")
        } finally {
            MicroDePrueba.hay = antes
            runCatching { s.close() }
            dir.deleteRecursively()
        }
    }
}
