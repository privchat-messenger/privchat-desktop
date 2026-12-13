@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.create
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.posix.memcpy

/** Un ByteArray a NSData (copia). */
fun ByteArray.aNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { p -> NSData.create(bytes = p.addressOf(0), length = size.toULong()) }

/** Un NSData a ByteArray (copia). */
fun NSData.aByteArray(): ByteArray {
    val n = length.toInt()
    if (n == 0) return ByteArray(0)
    return ByteArray(n).also { out -> out.usePinned { p -> memcpy(p.addressOf(0), bytes, length) } }
}

/**
 * La misma limpieza que en la JVM, con UIKit: `UIImage(data:)` descodifica
 * (y con ello se pierde todo lo que no sean pixeles), se acota a 2048 de
 * lado dibujando en un contexto nuevo y `UIImageJPEGRepresentation` codifica
 * sin metadatos.
 */
actual object Imagenes {
    private const val LADO_MAX_ENVIO = 2048.0
    private const val CALIDAD_JPEG = 0.85

    actual val EXTENSIONES: Set<String> = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")

    actual class Foto actual constructor(actual val nombre: String, actual val jpeg: ByteArray)

    actual class NoDecodificable actual constructor() : Exception("el fichero tiene extension de imagen pero no se puede descodificar")

    actual fun desactivarFicherosTemporales() {}

    actual fun procesarParaEnvio(original: ByteArray): Foto {
        val imagen = UIImage.imageWithData(original.aNSData()) ?: throw NoDecodificable()
        return Foto(nombreNuevo(), aJpeg(acotar(imagen), CALIDAD_JPEG))
    }

    actual fun paraTope(original: ByteArray, topeBytes: Int): Foto? {
        val imagen = UIImage.imageWithData(original.aNSData()) ?: throw NoDecodificable()
        var actual = acotar(imagen)
        for (calidad in listOf(0.85, 0.7, 0.55)) {
            val jpeg = aJpeg(actual, calidad)
            if (jpeg.size <= topeBytes) return Foto(nombreNuevo(), jpeg)
        }
        repeat(2) {
            val lado = ladoDe(actual) / 2
            if (lado < 64) return null
            actual = aLado(actual, lado)
            for (calidad in listOf(0.75, 0.6)) {
                val jpeg = aJpeg(actual, calidad)
                if (jpeg.size <= topeBytes) return Foto(nombreNuevo(), jpeg)
            }
        }
        return null
    }

    private fun nombreNuevo(): String {
        val f = NSDateFormatter()
        f.locale = NSLocale("en_US_POSIX")
        f.dateFormat = "yyyyMMdd-HHmmss"
        return "foto-" + f.stringFromDate(NSDate()) + ".jpg"
    }

    /** El lado mayor en pixeles (UIImage cuenta en puntos por su escala). */
    private fun ladoDe(imagen: UIImage): Double {
        val escala = imagen.scale
        return imagen.size.useContents { maxOf(width, height) } * escala
    }

    private fun acotar(imagen: UIImage): UIImage =
        if (ladoDe(imagen) <= LADO_MAX_ENVIO) imagen else aLado(imagen, LADO_MAX_ENVIO)

    private fun aLado(imagen: UIImage, ladoMax: Double): UIImage {
        val escala = imagen.scale
        val (anchoPx, altoPx) = imagen.size.useContents { width * escala to height * escala }
        val factor = ladoMax / maxOf(anchoPx, altoPx)
        val ancho = (anchoPx * factor).coerceAtLeast(1.0)
        val alto = (altoPx * factor).coerceAtLeast(1.0)
        UIGraphicsBeginImageContextWithOptions(CGSizeMake(ancho, alto), false, 1.0)
        try {
            imagen.drawInRect(CGRectMake(0.0, 0.0, ancho, alto))
            return UIGraphicsGetImageFromCurrentImageContext() ?: imagen
        } finally {
            UIGraphicsEndImageContext()
        }
    }

    private fun aJpeg(imagen: UIImage, calidad: Double): ByteArray =
        UIImageJPEGRepresentation(imagen, calidad)?.aByteArray() ?: throw NoDecodificable()

    actual fun paraPerfil(original: ByteArray, lado: Int, topeBytes: Int): Foto? {
        val imagen = UIImage.imageWithData(original.aNSData()) ?: return null
        val escala = imagen.scale
        val (anchoPx, altoPx) = imagen.size.useContents { width * escala to height * escala }
        val menor = minOf(anchoPx, altoPx)
        if (menor <= 0.0) return null
        // Recorte cuadrado al centro: se dibuja la imagen escalada de modo que
        // el lado menor mida `lado`, desplazada para que el centro quede dentro.
        val factor = lado / menor
        val ancho = anchoPx * factor
        val alto = altoPx * factor
        UIGraphicsBeginImageContextWithOptions(CGSizeMake(lado.toDouble(), lado.toDouble()), true, 1.0)
        val cuadrada = try {
            imagen.drawInRect(CGRectMake((lado - ancho) / 2, (lado - alto) / 2, ancho, alto))
            UIGraphicsGetImageFromCurrentImageContext() ?: return null
        } finally {
            UIGraphicsEndImageContext()
        }
        for (calidad in listOf(0.85, 0.7, 0.55, 0.4, 0.3)) {
            val jpeg = UIImageJPEGRepresentation(cuadrada, calidad)?.aByteArray() ?: return null
            if (jpeg.size <= topeBytes) return Foto("perfil.jpg", jpeg)
        }
        return null
    }

}
