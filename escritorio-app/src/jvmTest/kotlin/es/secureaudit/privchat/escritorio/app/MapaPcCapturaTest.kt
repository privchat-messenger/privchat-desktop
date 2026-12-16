package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.mapa.GestorMapas
import es.secureaudit.p2pmsg.mapa.ImportarMapa
import es.secureaudit.p2pmsg.mapa.Lugares
import es.secureaudit.p2pmsg.mapa.Proyeccion
import es.secureaudit.p2pmsg.mapa.Tesela
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import java.awt.Color
import java.awt.Font
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.sql.DriverManager
import javax.imageio.ImageIO
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El visor del PC con **los servicios de verdad** (`ServiciosEscritorio.mapas`,
 * almacén cifrado de verdad) y **el Composable de verdad** (`VisorMapa`,
 * `TarjetaLugar`), sin ventana (docs/diseno-lugar-en-mapa.md §12, fase 2): se
 * importa un MBTiles sintético de teselas de colores con su `z/x/y` pintado y
 * se mira a píxel que la tesela del centro es la que tiene que ser, que la
 * rueda del ratón cambia de nivel y que arrastrar no deja huecos. Las
 * capturas quedan en build/capturas-mapa para mirarlas a ojo.
 */
@OptIn(ExperimentalComposeUiApi::class)
class MapaPcCapturaTest {

    private val salida = File("build/capturas-mapa").apply { mkdirs() }

    private fun color(t: Tesela): Color {
        val h = (t.z * 7919 + t.x * 104729 + t.y * 1299709) and 0xffffff
        return Color(0x80 or (h and 0x7f), 0x80 or ((h shr 8) and 0x7f), 0x80 or ((h shr 16) and 0x7f))
    }

    private fun tesela(t: Tesela): ByteArray {
        val img = BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = color(t); g.fillRect(0, 0, 256, 256)
        g.color = Color.DARK_GRAY; g.drawRect(0, 0, 255, 255)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 26); g.drawString("${t.z}/${t.x}/${t.y}", 10, 40)
        g.dispose()
        return ByteArrayOutputStream().also { ImageIO.write(img, "png", it) }.toByteArray()
    }

    private fun mbtiles(f: File) {
        DriverManager.getConnection("jdbc:sqlite:${f.path}").use { c ->
            c.createStatement().use { it.execute("CREATE TABLE metadata (name TEXT, value TEXT)"); it.execute("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)") }
            c.prepareStatement("INSERT INTO metadata VALUES (?, ?)").use { ps -> for ((k, v) in mapOf("name" to "Sintético", "format" to "png", "attribution" to "Teselas sintéticas")) { ps.setString(1, k); ps.setString(2, v); ps.executeUpdate() } }
            c.autoCommit = false
            c.prepareStatement("INSERT INTO tiles VALUES (?, ?, ?, ?)").use { ps ->
                for (z in 14..16) {
                    val ct = Proyeccion.teselaDe(40.4168, -3.7038, z)
                    for (dx in -3..3) for (dy in -3..3) {
                        val t = Tesela(z, ct.x + dx, ct.y + dy)
                        ps.setInt(1, z); ps.setInt(2, t.x); ps.setInt(3, (1 shl z) - 1 - t.y); ps.setBytes(4, tesela(t)); ps.executeUpdate()
                    }
                }
            }
            c.commit()
        }
    }

    @Test
    fun elVisorPintaLaTeselaQueTocaYLaRuedaCambiaDeNivel() {
        val dir = Files.createTempDirectory("privchat-mapa-pc").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para el mapa".toCharArray())
        val s = ServiciosEscritorio(almacen)
        try {
            val mb = File(dir, "sintetico.mbtiles").also { mbtiles(it) }
            val db = s.abrirMbtilesParaImportar(mb.path)
            val r = s.mapas.importar(ImportarMapa.mbtiles(db, mb.name))
            db.cerrar()
            assertTrue("importado: $r", r is GestorMapas.ResultadoImportacion.Hecha && r.teselas == 147L)
            assertTrue(s.mapas.hayMapas())

            val estado = EstadoVisor(40.4168, -3.7038, 15)
            val lugar = Lugares.soloLugar("Quedamos aquí\ngeo:40.41680,-3.70380?z=15")!!
            var fondoVisor = 0
            val escena = ImageComposeScene(width = 600, height = 760, density = Density(1f)) {
                TemaPrivChat {
                    fondoVisor = MaterialTheme.colorScheme.surfaceVariant.toArgb()
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                        Column {
                            VisorMapa(estado, s.mapas, punto = lugar.lat to lugar.lon, descripcion = "mapa", modifier = Modifier.fillMaxWidth().height(600.dp))
                            TarjetaLugar(s, lugar)
                        }
                    }
                }
            }
            var reloj = 0L
            fun pintar(nombre: String, vueltas: Int = 40): BufferedImage {
                var png = ByteArray(0)
                repeat(vueltas) {
                    reloj += 50_000_000L
                    png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                    Thread.sleep(40)
                }
                File(salida, "$nombre.png").writeBytes(png)
                return ImageIO.read(ByteArrayInputStream(png))
            }
            // El visor ocupa de y=0 a y=600: su centro está en (300, 300).
            fun teselaEn(z: Int, dx: Int, dy: Int): Tesela {
                val (cx, cy) = Proyeccion.aPixel(40.4168, -3.7038, z)
                return Tesela(z, ((cx + dx) / 256).toInt(), ((cy + dy) / 256).toInt())
            }
            val img = pintar("1-sol-z15")
            val esperado = color(teselaEn(15, 60, 60))
            // Un píxel junto al centro (no encima del marcador) tiene el color de la tesela que toca a z15.
            val visto = Color(img.getRGB(300 + 60, 300 + 60))
            assertTrue("la tesela del centro es la del Sol a z15: esperado $esperado, visto $visto",
                kotlin.math.abs(visto.red - esperado.red) < 6 && kotlin.math.abs(visto.green - esperado.green) < 6 && kotlin.math.abs(visto.blue - esperado.blue) < 6)

            // La rueda del ratón: un golpe hacia arriba sube un nivel.
            escena.sendPointerEvent(PointerEventType.Scroll, Offset(300f, 300f), scrollDelta = Offset(0f, -1f))
            pintar("2-rueda-z16")
            assertEquals(16, estado.z)
            val img16 = pintar("2-rueda-z16")
            val visto16 = Color(img16.getRGB(360, 360))
            val t16 = teselaEn(16, 60, 60)
            val e16 = color(t16)
            assertTrue("a z16 se ve la tesela $t16: esperado $e16, visto $visto16",
                kotlin.math.abs(visto16.red - e16.red) < 6 && kotlin.math.abs(visto16.green - e16.green) < 6)

            // Arrastrar 200 px: ningún hueco gris en el visor (todo cubierto por el paquete a ±3 teselas).
            escena.sendPointerEvent(PointerEventType.Press, Offset(300f, 300f))
            for (i in 1..10) {
                reloj += 16_000_000L
                escena.sendPointerEvent(PointerEventType.Move, Offset(300f + i * 20f, 300f + i * 10f))
                escena.render(reloj)
            }
            escena.sendPointerEvent(PointerEventType.Release, Offset(500f, 400f))
            val arrastre = pintar("3-arrastre")
            // El fondo del visor (surfaceVariant) solo se vería en un hueco.
            val fondo = Color(fondoVisor)
            var huecos = 0
            for (y in 10 until 580 step 10) for (x in 0 until 600 step 10) if (Color(arrastre.getRGB(x, y)) == fondo) huecos++
            assertTrue("sin huecos tras arrastrar ($huecos puntos del color de fondo)", huecos < 5)
        } finally {
            s.close()
            dir.deleteRecursively()
        }
    }
}
