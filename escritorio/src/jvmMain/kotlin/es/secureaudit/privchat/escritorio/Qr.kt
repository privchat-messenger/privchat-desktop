package es.secureaudit.privchat.escritorio

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import es.secureaudit.p2pmsg.Registro
import java.awt.image.BufferedImage

private const val TAG = "Qr"

/**
 * Pintar el propio codigo QR y leer el ajeno, con ZXing --Java puro, sin
 * ninguna nativa--. Lo que pone los cuadros delante es [Camara]; esto solo
 * sabe de imagenes, y por eso tambien funciona con un fichero o con lo que
 * haya en el portapapeles, que son las dos salidas para quien no tiene webcam.
 *
 * **Hace exactamente lo mismo que `QrCode.kt` y `QrDecoding.kt` de la app**, y
 * eso no es copiar por copiar: un QR que el escritorio pinte distinto de como
 * el telefono lee no sirve para nada, y aqui los dos extremos son nuestros.
 * Los dos detalles que parecen menores y no lo son:
 *
 * 1. **ISO-8859-1 siempre**, al pintar y al leer. La invitacion compacta viaja
 *    en modo binario ([es.secureaudit.privchat.chat.ChatEngine.invitationQrPayload]);
 *    sin fijar el juego de caracteres, ZXing puede decidir que aquello era
 *    UTF-8 y devolver **bytes distintos de los que se codificaron**.
 * 2. **Dos intentos al leer**, el segundo con `PURE_BARCODE`. No es un «por si
 *    acaso»: en la app se midio sobre 400 invitaciones que el detector normal
 *    no encuentra ~3 % de los codigos, y lo hace de forma **determinista**,
 *    por el patron de bits concreto. Sin el segundo intento, a esa fraccion de
 *    gente su QR no le funcionaria jamas, por mucho que insistiera.
 */
object Qr {

    /**
     * El QR de [texto], escalado a unos [lado] pixeles.
     *
     * Se codifica al tamano natural (un pixel por modulo) y se amplia por un
     * entero: asi los modulos salen nitidos, sin el emborronado de un
     * reescalado. Correccion **L**, que es la que mas texto admite: el codigo
     * se lee de la pantalla de al lado, no de un papel arrugado.
     *
     * @return `null` si el texto **no cabe** en un QR. No es un fallo del
     *   programa: lo dice la pantalla y se ofrece copiar el texto.
     */
    fun pintar(texto: String, lado: Int): BufferedImage? {
        if (texto.isEmpty() || lado <= 0) return null
        val pistas = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
            // 1 modulo de margen en vez de los 4 del estandar: el marco blanco
            // lo pone la ventana, y 4 modulos de un QR grande son un dedo.
            EncodeHintType.MARGIN to 1,
            EncodeHintType.CHARACTER_SET to "ISO-8859-1",
        )
        val matriz = runCatching { QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, 0, 0, pistas) }
            .getOrElse {
                Registro.i(TAG, "El texto no cabe en un QR (${texto.length} caracteres)")
                return null
            }
        val modulos = matriz.width
        val escala = (lado / modulos).coerceAtLeast(1)
        val img = BufferedImage(modulos * escala, modulos * escala, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        try {
            g.color = java.awt.Color.WHITE
            g.fillRect(0, 0, img.width, img.height)
            g.color = java.awt.Color.BLACK
            for (y in 0 until modulos) {
                for (x in 0 until modulos) {
                    if (matriz.get(x, y)) g.fillRect(x * escala, y * escala, escala, escala)
                }
            }
        } finally {
            g.dispose()
        }
        return img
    }

    /**
     * Lee un QR de una luminancia ya calculada: el camino de la webcam, un
     * cuadro por vuelta y sin copiar a `BufferedImage`.
     *
     * @return el texto, o `null` si en ese cuadro no hay ningun QR, que es lo
     *   que pasa la inmensa mayoria de las veces mientras se apunta.
     */
    fun leer(luma: ByteArray, ancho: Int, alto: Int): String? =
        leerDe(FuenteLuminancia(luma, ancho, alto))

    /** Lo mismo desde una imagen: un fichero, o lo que haya en el portapapeles. */
    fun leer(imagen: BufferedImage): String? {
        val ancho = imagen.width
        val alto = imagen.height
        val luma = ByteArray(ancho * alto)
        var i = 0
        for (y in 0 until alto) {
            for (x in 0 until ancho) {
                val p = imagen.getRGB(x, y)
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                luma[i++] = ((r * 77 + g * 150 + b * 29) shr 8).toByte()
            }
        }
        return leerDe(FuenteLuminancia(luma, ancho, alto))
    }

    /** El lector se reutiliza, y se **reinicia** siempre: guarda estado dentro. */
    private val lector = QRCodeReader()

    @Synchronized
    private fun leerDe(fuente: LuminanceSource): String? =
        intentar(fuente, puro = false) ?: intentar(fuente, puro = true)

    private fun intentar(fuente: LuminanceSource, puro: Boolean): String? {
        return try {
            val pistas = buildMap<DecodeHintType, Any> {
                put(DecodeHintType.CHARACTER_SET, "ISO-8859-1")
                if (puro) put(DecodeHintType.PURE_BARCODE, true)
            }
            lector.decode(BinaryBitmap(HybridBinarizer(fuente)), pistas).text
        } catch (e: Exception) {
            // Un cuadro sin QR --o ilegible-- es el caso normal, no un error.
            null
        } finally {
            lector.reset()
        }
    }
}

/**
 * La luminancia tal cual, sin copiarla. ZXing trae `RGBLuminanceSource`, pero
 * pide un `IntArray` de pixeles: en 1280x720 eso son 3,7 MB por cuadro que
 * aqui no hacen falta, porque la camara ya entrega los bytes.
 */
private class FuenteLuminancia(
    private val luma: ByteArray,
    ancho: Int,
    alto: Int,
) : LuminanceSource(ancho, alto) {

    override fun getRow(y: Int, fila: ByteArray?): ByteArray {
        val destino = if (fila != null && fila.size >= width) fila else ByteArray(width)
        System.arraycopy(luma, y * width, destino, 0, width)
        return destino
    }

    override fun getMatrix(): ByteArray = luma
}
