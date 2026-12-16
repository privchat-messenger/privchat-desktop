package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * O199 (docs/diseno-llamadas-grupo-y-directos.md): en el iPhone la etiqueta «Voz distorsionada» del botón de la
 * llamada (72 dp de ancho) se partía a mitad de palabra: «Voz distorsi / onada». Aquí se mide la etiqueta en ese
 * ancho, con la letra de la app, y se mira dónde corta cada línea.
 *
 * Con `PRIVCHAT_O199_CONTROL=1` se mide el texto tal como estaba (la letra de siempre, sin achicar): tiene que partir
 * la palabra, y la prueba, salir roja. Con `PRIVCHAT_O199_CAPTURAS=<carpeta>` deja un PNG por etiqueta.
 */
class EtiquetaBotonLlamadaPcTest {
    private val control = System.getenv("PRIVCHAT_O199_CONTROL") == "1"

    /** Las líneas en que queda [etiqueta] a 72 dp, y el tamaño de letra con que se pintó. */
    private fun medir(etiqueta: String): Pair<List<String>, Float> {
        var medida: TextLayoutResult? = null
        val escena = ImageComposeScene(width = 72, height = 60, density = Density(1f)) {
            TemaPrivChat {
                Column(Modifier.fillMaxSize().background(Color(0xFF1B1F3B)), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (control) {
                        Text(
                            etiqueta, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.width(ANCHO_BOTON_LLAMADA_TELEFONO), onTextLayout = { medida = it },
                        )
                    } else {
                        EtiquetaBotonLlamadaPc(etiqueta, ANCHO_BOTON_LLAMADA_TELEFONO) { medida = it }
                    }
                }
            }
        }
        try {
            var png = ByteArray(0)
            var t = 0L
            repeat(4) { t += 50_000_000; png = escena.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes; Thread.sleep(20) }
            System.getenv("PRIVCHAT_O199_CAPTURAS")?.takeIf { it.isNotBlank() }?.let { carpeta ->
                File(carpeta).mkdirs()
                File(carpeta, (if (control) "antes-" else "ahora-") + etiqueta.replace(' ', '_') + ".png").writeBytes(png)
            }
        } finally {
            escena.close()
        }
        val m = medida!!
        val lineas = (0 until m.lineCount).map { etiqueta.substring(m.getLineStart(it), m.getLineEnd(it, visibleEnd = true)) }
        return lineas to m.layoutInput.style.fontSize.value
    }

    @Test
    fun ningunaEtiquetaPartePalabraEnElAnchoDelTelefono() {
        // Las que se partían (es, ru) y las de los demás botones de la llamada y de la sala.
        val etiquetas = listOf(
            "Voz distorsionada", "Искажённый голос", "Distorted voice", "变声",
            "Silenciar", "Altavoz", "Colgar", "Cámara", "Pedir la palabra", "Pasar a escuchar",
            "Громкая связь", "Попросить слово",
        )
        val partidas = ArrayList<String>()
        for (e in etiquetas) {
            val (lineas, letra) = medir(e)
            println("O199 ${if (control) "antes" else "ahora"}: «$e» -> $lineas a $letra sp")
            val palabras = e.split(' ').filter { it.isNotEmpty() }
            // Cada línea tiene que ser palabras enteras de la etiqueta.
            val enteras = lineas.all { l -> l.trim().split(' ').filter { it.isNotEmpty() }.all { it in palabras } }
            if (!enteras) partidas.add("«$e» -> $lineas")
        }
        assertTrue("etiquetas con una palabra partida: $partidas", partidas.isEmpty())
    }

    /**
     * O332: ninguna etiqueta de la llamada 1:1 ni de la sala pierde texto ni parte una palabra, en los cuatro
     * idiomas, en los 72 dp del teléfono (el iPhone; Android usa la misma regla en `LlamadaUi.kt`). Los textos se
     * leen de los `strings.xml` de verdad. Con `PRIVCHAT_O199_CONTROL=1` (la etiqueta de antes, dos líneas sin más)
     * «Выключить мой микрофон» pierde «микрофон» y la prueba sale roja.
     */
    @Test
    fun ningunaEtiquetaDeLaLlamadaPierdeTextoEnNingunIdioma() {
        val claves = listOf(
            "directo_canal_micro_silenciado", "llamada_microfono", "llamada_camara", "directo_canal_camara_apagada",
            "llamada_cambiar_camara", "directo_canal_terminar", "llamada_rechazar", "llamada_solo_voz", "llamada_contestar",
            "llamada_altavoz", "llamada_distorsion", "sala_chat", "llamada_colgar", "sala_hablar", "sala_retirar_peticion",
            "sala_pedir_palabra", "no_disponible", "sala_mantener_boton", "llamada_silenciar", "sala_pantalla_dejar",
            "sala_pantalla_boton", "directo_terminar", "sala_salir",
        )
        val mal = ArrayList<String>()
        for (idioma in listOf("", "-es", "-ru", "-zh")) {
            val xml = File("src/commonMain/composeResources/values$idioma/strings.xml").readText()
            for (clave in claves) {
                val texto = Regex("<string name=\"$clave\">([^<]*)</string>").find(xml)?.groupValues?.get(1)
                    ?.replace("\\'", "'")?.replace("&amp;", "&") ?: error("falta $clave en values$idioma")
                val (lineas, letra) = medir(texto)
                println("O332 ${if (control) "antes" else "ahora"} values$idioma $clave: «$texto» -> $lineas a $letra sp")
                // En chino se parte entre caracteres: basta con que se vea entero.
                val cjk = texto.any(::esCjk)
                val palabras = if (cjk) listOf(texto.replace(" ", "")) else texto.split(' ').filter { it.isNotEmpty() }
                val vistas = if (cjk) listOf(lineas.joinToString("").replace(" ", "")) else lineas.flatMap { l -> l.trim().split(' ').filter { it.isNotEmpty() } }
                if (vistas != palabras) mal.add("values$idioma $clave «$texto» -> $lineas")
            }
        }
        assertTrue("etiquetas que pierden texto o parten una palabra: $mal", mal.isEmpty())
    }

    @Test
    fun aLaQueCabeNoSeLeTocaLaLetra() {
        if (control) return
        assertEquals("«Colgar» cabe: su letra es la de siempre", 12f, medir("Colgar").second, 0.01f)
        assertEquals(listOf("Voz", "distorsionada"), medir("Voz distorsionada").first.map { it.trim() })
        val letra = medir("Voz distorsionada").second
        assertTrue("«distorsionada» se achica, pero no por debajo de 9: $letra", letra < 12f && letra >= 9f)
    }
}
