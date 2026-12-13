@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.escaner.CodecImagen
import es.secureaudit.p2pmsg.escaner.Raster
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGBitmapContextCreate
import platform.CoreGraphics.CGBitmapContextCreateImage
import platform.CoreGraphics.CGColorSpaceCreateDeviceRGB
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGContextDrawImage
import platform.CoreGraphics.CGContextRelease
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * El códec del escáner con UIKit y CoreGraphics. Los píxeles se leen
 * dibujando la imagen en un contexto de mapa de bits propio (RGBX, 8 bits),
 * que es la forma de sacar píxeles de una `UIImage` sin depender de cómo
 * esté guardada por dentro; antes se pasa por un contexto de UIKit para que
 * la orientación de la foto quede aplicada.
 */
actual object CodecEscaner : CodecImagen {
    override fun descodificar(bytes: ByteArray, ladoMax: Int): Raster? {
        val imagen = UIImage.imageWithData(bytes.aNSData()) ?: return null
        return deUIImage(imagen, ladoMax)
    }

    /** Una `UIImage` (la página que devuelve VisionKit) a píxeles, con el lado mayor acotado. */
    fun deUIImage(imagen: UIImage, ladoMax: Int): Raster? {
        val escala = imagen.scale
        val (anchoPx, altoPx) = imagen.size.useContents { width * escala to height * escala }
        if (anchoPx <= 0 || altoPx <= 0) return null
        val f = min(1.0, ladoMax / max(anchoPx, altoPx))
        val w = max(1, (anchoPx * f).roundToInt())
        val h = max(1, (altoPx * f).roundToInt())
        if (w.toLong() * h > 100_000_000L) return null
        // 1) Orientación aplicada y tamaño final, en un contexto de UIKit.
        UIGraphicsBeginImageContextWithOptions(CGSizeMake(w.toDouble(), h.toDouble()), true, 1.0)
        val derecha = try {
            imagen.drawInRect(CGRectMake(0.0, 0.0, w.toDouble(), h.toDouble()))
            UIGraphicsGetImageFromCurrentImageContext()
        } finally {
            UIGraphicsEndImageContext()
        } ?: return null
        val cg = derecha.CGImage ?: return null
        // 2) Sus píxeles, en un búfer nuestro: fila 0 arriba, R G B X.
        val buf = ByteArray(w * h * 4)
        val ok = buf.usePinned { p ->
            val espacio = CGColorSpaceCreateDeviceRGB()
            val ctx = CGBitmapContextCreate(
                p.addressOf(0), w.toULong(), h.toULong(), 8u, (w * 4).toULong(), espacio,
                CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value,
            )
            CGColorSpaceRelease(espacio)
            if (ctx == null) {
                false
            } else {
                CGContextDrawImage(ctx, CGRectMake(0.0, 0.0, w.toDouble(), h.toDouble()), cg)
                CGContextRelease(ctx)
                true
            }
        }
        if (!ok) return null
        val px = IntArray(w * h) { i ->
            val o = i * 4
            Raster.argb(buf[o].toInt() and 0xFF, buf[o + 1].toInt() and 0xFF, buf[o + 2].toInt() and 0xFF)
        }
        return Raster(w, h, px)
    }

    override fun codificar(r: Raster, calidad: Int): ByteArray {
        val buf = ByteArray(r.ancho * r.alto * 4)
        for (i in r.pixeles.indices) {
            val p = r.pixeles[i]
            val o = i * 4
            buf[o] = (p shr 16).toByte(); buf[o + 1] = (p shr 8).toByte(); buf[o + 2] = p.toByte(); buf[o + 3] = -1
        }
        val jpeg = buf.usePinned { p ->
            val espacio = CGColorSpaceCreateDeviceRGB()
            val ctx = CGBitmapContextCreate(
                p.addressOf(0), r.ancho.toULong(), r.alto.toULong(), 8u, (r.ancho * 4).toULong(), espacio,
                CGImageAlphaInfo.kCGImageAlphaNoneSkipLast.value,
            )
            CGColorSpaceRelease(espacio)
            val cg = ctx?.let { CGBitmapContextCreateImage(it) }
            if (ctx != null) CGContextRelease(ctx)
            if (cg == null) {
                null
            } else {
                // UIImageJPEGRepresentation codifica desde los píxeles: sin EXIF ni GPS.
                val datos = UIImageJPEGRepresentation(UIImage.imageWithCGImage(cg), calidad / 100.0)
                CGImageRelease(cg)
                datos?.aByteArray()
            }
        }
        return jpeg ?: throw IllegalStateException("no se pudo codificar la página")
    }
}
