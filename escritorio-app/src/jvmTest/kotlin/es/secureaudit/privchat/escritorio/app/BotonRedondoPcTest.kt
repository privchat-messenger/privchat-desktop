package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ic_enviar
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * O105 (docs/diseno-apariencia.md §18, 15-11): en los grupos el botón de
 * enviar salía casi invisible con texto escrito. Causa, reproducida aquí: el
 * botón nace apagado (campo vacío) y, con `Modifier.alpha` de 0,5 a 1, al
 * pasar a activo dejaba de pintarse entero (píxel 0,0,0,0). Ahora tiene que
 * verse del color de la app en los tres momentos.
 */
class BotonRedondoPcTest {
    @Test
    fun deApagadoAActivoSigueViendose() {
        var habilitado by mutableStateOf(false)
        val escena = ImageComposeScene(width = 100, height = 100, density = Density(1f)) {
            TemaPrivChat { Box(Modifier.fillMaxSize().padding(10.dp)) { BotonRedondoPc(Res.drawable.ic_enviar, "a", habilitado = habilitado) {} } }
        }
        try {
            var t = 0L
            fun fondo(): java.awt.Color {
                var png = ByteArray(0)
                repeat(5) { t += 50_000_000; png = escena.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes; Thread.sleep(20) }
                return java.awt.Color(javax.imageio.ImageIO.read(png.inputStream()).getRGB(22, 36), true)
            }
            for (momento in listOf("apagado", "activo", "apagado otra vez", "activo otra vez")) {
                val c = fondo()
                assertTrue("$momento: el botón no se pinta (${c.red},${c.green},${c.blue},${c.alpha})", c.alpha == 255 && c.green > 150)
                habilitado = !habilitado
            }
        } finally {
            escena.close()
        }
    }
}
