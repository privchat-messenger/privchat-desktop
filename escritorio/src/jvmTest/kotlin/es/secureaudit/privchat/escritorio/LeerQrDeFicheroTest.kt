package es.secureaudit.privchat.escritorio

import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

/**
 * **Leer un QR de un fichero con nuestro propio lector.**
 *
 * Existe para emparejar el escritorio con un teléfono **sin teclear ocho mil
 * caracteres**: el móvil enseña su invitación como QR, se captura la pantalla y
 * esto la descodifica con el mismo [Qr.leer] que usa la cámara. Así la
 * invitación llega entera o no llega —un QR trae su propia corrección de
 * errores—, en vez de perder caracteres por el camino como hace teclear.
 *
 * No corre sola; se pide a mano:
 *
 * ```
 * gradlew :escritorio:test --tests "*LeerQrDeFicheroTest*" \
 *     -Dprivchat.qr.png=C:\ruta\captura.png -Dprivchat.qr.salida=C:\ruta\texto.txt
 * ```
 */
class LeerQrDeFicheroTest {

    @Test
    fun leeElQrDeUnaCaptura() {
        val png = System.getProperty("privchat.qr.png")
        if (png.isNullOrBlank()) {
            println("LeerQrDeFicheroTest: saltada (se pide con -Dprivchat.qr.png=...)")
            return
        }
        val imagen = ImageIO.read(File(png))
        assertNotNull("no se pudo leer la imagen $png", imagen)
        println("imagen: ${imagen.width}x${imagen.height}")

        // Un recorte explícito, si se da: `x,y,ancho,alto`. Es lo que hace
        // falta cuando el código va dentro de una captura de pantalla entera y
        // el detector se pierde entre lo demás.
        System.getProperty("privchat.qr.recorte")?.takeIf { it.isNotBlank() }?.let { r ->
            val c = r.split(",").map { it.trim().toInt() }
            val recorte = imagen.getSubimage(c[0], c[1], c[2], c[3])
            val t = Qr.leer(recorte)
            assertNotNull("no se encontró ningún QR en el recorte $r", t)
            println("QR leído del recorte: ${t!!.length} caracteres")
            println("empieza por: ${t.take(60)}")
            System.getProperty("privchat.qr.salida")?.takeIf { it.isNotBlank() }?.let {
                File(it).writeText(t); println("escrito en $it")
            }
            return
        }

        // Primero la imagen entera. Si el detector no encuentra el código entre
        // el resto de la pantalla, se prueban recortes centrados cada vez más
        // ajustados: es lo mismo que hace una persona acercando la cámara.
        var texto = Qr.leer(imagen)
        if (texto == null) {
            for (margen in listOf(0.05, 0.10, 0.15, 0.20)) {
                val x = (imagen.width * margen).toInt()
                val ancho = imagen.width - 2 * x
                // La franja vertical donde suele caer el código, con holgura.
                for (arriba in listOf(0.15, 0.20, 0.25)) {
                    val y = (imagen.height * arriba).toInt()
                    val alto = minOf(ancho, imagen.height - y)
                    if (alto <= 0) continue
                    texto = Qr.leer(imagen.getSubimage(x, y, ancho, alto))
                    if (texto != null) {
                        println("leído con recorte margen=$margen arriba=$arriba")
                        break
                    }
                }
                if (texto != null) break
            }
        }
        assertNotNull("no se encontró ningún QR en la imagen", texto)
        println("QR leído: ${texto!!.length} caracteres")
        println("empieza por: ${texto.take(60)}")

        System.getProperty("privchat.qr.salida")?.takeIf { it.isNotBlank() }?.let {
            File(it).writeText(texto)
            println("escrito en $it")
        }
    }
}
