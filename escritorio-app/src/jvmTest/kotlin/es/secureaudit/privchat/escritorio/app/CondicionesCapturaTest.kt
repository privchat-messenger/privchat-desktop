package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Lo de la pauta 1.2 (condiciones de uso, «Denunciar» y «Soporte y
 * denuncias») se compone y se dibuja sin romperse en los cuatro idiomas, a
 * tamano de ventana y a tamano de telefono. Deja las imagenes en
 * build/capturas-condiciones para mirarlas a ojo.
 */
class CondicionesCapturaTest {

    // El rotulo de la accion que corta lo pone cada pantalla con su cadena de
    // siempre; aqui se le pasa a mano, en el idioma de la captura.
    private val BLOQUEAR = mapOf("es" to "Bloquear", "en" to "Block", "ru" to "Заблокировать", "zh" to "屏蔽")
    private val DEJAR_CANAL = mapOf("es" to "Dejar el canal", "en" to "Leave channel", "ru" to "Покинуть канал", "zh" to "退订频道")

    private fun dibujar(nombre: String, ancho: Int, alto: Int, contenido: @androidx.compose.runtime.Composable () -> Unit) {
        val salida = File("build/capturas-condiciones").apply { mkdirs() }
        val escena = ImageComposeScene(width = ancho, height = alto, density = Density(1f)) {
            TemaPrivChat { Surface { contenido() } }
        }
        var reloj = 0L
        repeat(10) { reloj += 100_000_000L; escena.render(reloj) }
        val png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
        File(salida, "$nombre.png").writeBytes(png)
        escena.close()
        // Vacía, una escena así pesa menos de 2 KB. 8 KB y no 10: Soporte sin su
        // rótulo repetido (fase 1 de docs/diseno-apariencia.md) se queda en 9,5.
        assertTrue("$nombre sale casi vacia", png.size > 8_000)
    }

    @Test
    fun lasPantallasSeDibujanEnLosCuatroIdiomas() {
        val antes = Locale.getDefault()
        try {
            for (idioma in listOf("es", "en", "ru", "zh")) {
                Locale.setDefault(if (idioma == "zh") Locale.SIMPLIFIED_CHINESE else Locale(idioma))
                dibujar("condiciones-pc-$idioma", 1100, 800) { PantallaCondiciones(soloLectura = false) {} }
                // El ancho de un iPhone pequeno: el boton tiene que seguir a la vista.
                dibujar("condiciones-telefono-$idioma", 375, 667) { PantallaCondiciones(soloLectura = false) {} }
                dibujar("condiciones-lectura-$idioma", 375, 667) { PantallaCondiciones(soloLectura = true) {} }
                dibujar("denunciar-$idioma", 700, 600) {
                    DialogoDenunciar(QueSeDenuncia.CONTACTO, alCerrar = {}, cortar = BLOQUEAR.getValue(idioma), alCortar = {})
                }
                dibujar("denunciar-telefono-$idioma", 375, 667) {
                    DialogoDenunciar(QueSeDenuncia.CANAL, alCerrar = {}, cortar = DEJAR_CANAL.getValue(idioma), alCortar = {})
                }
                dibujar("soporte-$idioma", 560, 236) { Column(Modifier.padding(16.dp)) { Tarjeta { SeccionSoporte() } } }  // como en Ajustes desde la fase 1
            }
        } finally {
            Locale.setDefault(antes)
        }
    }

    /** El borrador que se le pasa al programa de correo: sin `+`, con saltos CRLF y UTF-8. */
    @Test
    fun elEnlaceDeCorreoSeCodificaBien() {
        assertEquals("a%20b", porCiento("a b"))
        assertEquals("%C3%B1", porCiento("ñ"))
        assertEquals("%E4%B8%BE", porCiento("举"))
        assertEquals("x-._~", porCiento("x-._~"))
        assertEquals(
            "mailto:privchat.wiki@proton.me?subject=Denuncia%20de%20abuso&body=uno%0D%0Ados%20%26%20tres%3F",
            enlaceDeCorreo(CORREO_SOPORTE, "Denuncia de abuso", "uno\ndos & tres?"),
        )
    }
}
