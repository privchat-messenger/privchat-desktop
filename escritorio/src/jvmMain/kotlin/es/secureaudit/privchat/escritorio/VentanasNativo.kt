package es.secureaudit.privchat.escritorio

import java.awt.image.BufferedImage

/**
 * Las ventanas del sistema para «Compartir pantalla → Ventanas» (docs/diseno-vista-llamada.md §3.4, F-D), en la misma
 * biblioteca nativa que la cámara (`privchat_camara`). Windows: `EnumWindows` y `PrintWindow`, declaradas a mano en la
 * nativa (sin crates nuevos). Linux con X11: `libX11` y `libXcomposite` cargadas al vuelo. macOS (y Wayland): nada (la
 * lista sale vacía y «Ventanas» dice «No disponible»). Solo se leen títulos, tamaños y la imagen de la ventana elegida.
 */
object VentanasNativo {

    /** Una ventana que se puede compartir (sin las de PrivChat). */
    class Ventana(val id: Long, val titulo: String, val ancho: Int, val alto: Int, val minimizada: Boolean)

    /** Una línea por ventana: `id \t ancho \t alto \t minimizada \t título`. Vacío donde no se puede. */
    external fun listar(): String?

    /** `ancho(4) | alto(4) | BGRA` de arriba abajo, o null (ya no existe, minimizada, o aquí no se puede). */
    external fun capturar(id: Long): ByteArray?

    /** Las ventanas que se pueden compartir; vacía si la nativa no está o no lo sabe hacer. */
    fun ventanas(): List<Ventana> {
        if (!CamaraNativa.cargar()) return emptyList()
        val texto = try {
            listar()
        } catch (_: UnsatisfiedLinkError) {
            null
        } ?: return emptyList()
        return texto.lineSequence().mapNotNull { l ->
            val p = l.split('\t', limit = 5)
            if (p.size < 5) return@mapNotNull null
            val id = p[0].toLongOrNull() ?: return@mapNotNull null
            Ventana(id, p[4], p[1].toIntOrNull() ?: 0, p[2].toIntOrNull() ?: 0, p[3] == "1")
        }.toList()
    }

    /** La imagen de la ventana [id], o null. */
    fun imagen(id: Long): BufferedImage? {
        if (!CamaraNativa.cargar()) return null
        val r = try {
            capturar(id)
        } catch (_: UnsatisfiedLinkError) {
            null
        } ?: return null
        if (r.size < 8) return null
        val w = ((r[0].toInt() and 0xff) shl 24) or ((r[1].toInt() and 0xff) shl 16) or ((r[2].toInt() and 0xff) shl 8) or (r[3].toInt() and 0xff)
        val h = ((r[4].toInt() and 0xff) shl 24) or ((r[5].toInt() and 0xff) shl 16) or ((r[6].toInt() and 0xff) shl 8) or (r[7].toInt() and 0xff)
        if (w <= 0 || h <= 0 || r.size < 8 + w * h * 4) return null
        val px = IntArray(w * h)
        var o = 8
        for (i in px.indices) {
            px[i] = ((r[o + 2].toInt() and 0xff) shl 16) or ((r[o + 1].toInt() and 0xff) shl 8) or (r[o].toInt() and 0xff)
            o += 4
        }
        return BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).also { it.setRGB(0, 0, w, h, px, 0, w) }
    }
}
