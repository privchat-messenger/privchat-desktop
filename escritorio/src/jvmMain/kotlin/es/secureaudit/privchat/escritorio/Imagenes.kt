package es.secureaudit.privchat.escritorio

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.stream.MemoryCacheImageOutputStream

/**
 * Dejar una imagen lista para enviar, **igual que en el telefono**
 * (`Multimedia.procesarParaEnvio`): orientada al derecho, acotada, y **sin un
 * solo byte de metadatos**.
 *
 * Esto no es un retoque de tamano: es la premisa. Una foto hecha con un movil
 * lleva dentro el modelo del aparato, la fecha exacta y, muchas veces, **las
 * coordenadas**. Mandar el fichero tal cual seria mandar todo eso por un canal
 * que existe precisamente para que no se sepa quien eres ni donde estas.
 *
 * El nombre original tambien se tira, por lo mismo: «DSC_0042.JPG» dice que
 * camara es, y «captura de la reunion del martes.png» dice mas todavia.
 *
 * Como se quitan los metadatos: no se *borran*, se **descodifica la imagen a
 * pixeles y se vuelve a codificar**. Lo que no sean pixeles no sobrevive a ese
 * viaje, y asi no hay que ir sabiendo que etiquetas existen en cada formato.
 */
actual object Imagenes {

    init {
        desactivarFicherosTemporales()
    }

    /**
     * **ImageIO no puede escribir a disco.** Por defecto usa una cache en
     * fichero para los flujos de imagen: eso deja la foto **en claro** en el
     * directorio temporal del sistema, fuera de todo lo que esta aplicacion
     * cifra, y ahi se queda a merced de cualquiera que mire esa carpeta.
     *
     * Es global de la JVM, asi que se llama desde aqui y desde el arranque de
     * la ventana: la primera que toque una imagen ya lo deja puesto.
     */
    actual fun desactivarFicherosTemporales() {
        javax.imageio.ImageIO.setUseCache(false)
    }

    /** Los mismos numeros que la app, para que una foto pese lo mismo salga de donde salga. */
    private const val LADO_MAX_ENVIO = 2048
    private const val CALIDAD_JPEG = 0.85f

    /** Las extensiones que se tratan como imagen. */
    actual val EXTENSIONES: Set<String> = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

    /** Una imagen ya limpia y con su nombre nuevo. */
    actual data class Foto actual constructor(actual val nombre: String, actual val jpeg: ByteArray) {
        override fun equals(other: Any?): Boolean =
            other is Foto && nombre == other.nombre && jpeg.contentEquals(other.jpeg)

        override fun hashCode(): Int = 31 * nombre.hashCode() + jpeg.contentHashCode()
    }

    /** Lo que no se pudo abrir como imagen, aunque lo pareciera por el nombre. */
    actual class NoDecodificable actual constructor() : Exception("el fichero tiene extension de imagen pero no se puede descodificar")

    /**
     * De los bytes de un fichero cualquiera a una foto lista para enviar.
     *
     * @throws NoDecodificable si no hay descodificador que lo abra. Quien llama
     *   decide: mandarlo como documento, o decirlo.
     */
    actual fun procesarParaEnvio(original: ByteArray): Foto {
        val imagen = runCatching { ImageIO.read(ByteArrayInputStream(original)) }.getOrNull()
            ?: throw NoDecodificable()
        return deImagen(imagen)
    }

    /** Lo mismo desde una imagen ya en memoria: el camino de la camara. */
    fun deImagen(imagen: BufferedImage): Foto = Foto(nombreNuevo(), aJpeg(acotar(imagen)))

    /**
     * Una foto que **quepa** en [topeBytes], bajando primero calidad y luego
     * lado. Es lo que necesita un canal: su cuerpo tiene un tope duro de
     * protocolo (900 KiB), y pasarse no es «sale peor», es que no se publica.
     *
     * @return `null` si ni al minimo razonable cabe.
     */
    actual fun paraTope(original: ByteArray, topeBytes: Int): Foto? {
        val imagen = runCatching { ImageIO.read(ByteArrayInputStream(original)) }.getOrNull()
            ?: throw NoDecodificable()
        var actual = acotar(imagen)
        for (calidad in listOf(0.85f, 0.7f, 0.55f)) {
            val jpeg = aJpeg(actual, calidad)
            if (jpeg.size <= topeBytes) return Foto(nombreNuevo(), jpeg)
        }
        // Si con la calidad no basta, se baja el lado a la mitad, dos veces.
        repeat(2) {
            val lado = maxOf(actual.width, actual.height) / 2
            if (lado < 64) return null
            actual = aLado(actual, lado)
            for (calidad in listOf(0.75f, 0.6f)) {
                val jpeg = aJpeg(actual, calidad)
                if (jpeg.size <= topeBytes) return Foto(nombreNuevo(), jpeg)
            }
        }
        return null
    }

    /**
     * El nombre, **generado**: `foto-AAAAMMDD-HHMMSS.jpg`, exactamente como en
     * la app. Lleva la hora, que es un metadato menor y el mismo que ya iba en
     * el telefono; lo que no lleva es nada del fichero de origen.
     */
    private fun nombreNuevo(): String =
        "foto-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".jpg"

    /** Al lado maximo, conservando la proporcion. Si ya cabe, no se toca. */
    private fun acotar(imagen: BufferedImage): BufferedImage {
        val lado = maxOf(imagen.width, imagen.height)
        if (lado <= LADO_MAX_ENVIO) return imagen
        return aLado(imagen, LADO_MAX_ENVIO)
    }

    /** A un lado largo concreto, conservando la proporcion. */
    private fun aLado(imagen: BufferedImage, ladoMax: Int): BufferedImage {
        val lado = maxOf(imagen.width, imagen.height)
        val escala = ladoMax.toDouble() / lado
        val ancho = (imagen.width * escala).toInt().coerceAtLeast(1)
        val alto = (imagen.height * escala).toInt().coerceAtLeast(1)
        val destino = BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB)
        val g = destino.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.drawImage(imagen, 0, 0, ancho, alto, null)
        } finally {
            g.dispose()
        }
        return destino
    }

    /**
     * A JPEG, con la calidad de la casa.
     *
     * Se pasa antes a `TYPE_INT_RGB` porque un PNG con transparencia guardado
     * como JPEG sale con los colores invertidos si conserva el canal alfa: el
     * codificador JPEG de Java no sabe que hacer con cuatro canales.
     */
    private fun aJpeg(imagen: BufferedImage, calidad: Float = CALIDAD_JPEG): ByteArray {
        val plano = if (imagen.type == BufferedImage.TYPE_INT_RGB) {
            imagen
        } else {
            BufferedImage(imagen.width, imagen.height, BufferedImage.TYPE_INT_RGB).also { destino ->
                val g = destino.createGraphics()
                try {
                    g.color = java.awt.Color.WHITE
                    g.fillRect(0, 0, imagen.width, imagen.height)
                    g.drawImage(imagen, 0, 0, null)
                } finally {
                    g.dispose()
                }
            }
        }
        val salida = ByteArrayOutputStream()
        val escritor = ImageIO.getImageWritersByFormatName("jpeg").next()
        MemoryCacheImageOutputStream(salida).use { flujo ->
            escritor.output = flujo
            val parametros = escritor.defaultWriteParam.apply {
                compressionMode = ImageWriteParam.MODE_EXPLICIT
                compressionQuality = calidad
            }
            // El `null` del medio es el stream de metadatos: no se escribe
            // ninguno, que es justo el objetivo.
            escritor.write(null, IIOImage(plano, null, null), parametros)
            flujo.flush()
        }
        escritor.dispose()
        return salida.toByteArray()
    }

    actual fun paraPerfil(original: ByteArray, lado: Int, topeBytes: Int): Foto? {
        desactivarFicherosTemporales()
        val imagen = runCatching { javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(original)) }.getOrNull() ?: return null
        val menor = minOf(imagen.width, imagen.height)
        if (menor <= 0) return null
        // Recorte cuadrado al centro y escala al lado pedido.
        val recorte = imagen.getSubimage((imagen.width - menor) / 2, (imagen.height - menor) / 2, menor, menor)
        val cuadrada = java.awt.image.BufferedImage(lado, lado, java.awt.image.BufferedImage.TYPE_INT_RGB)
        val g = cuadrada.createGraphics()
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.drawImage(recorte, 0, 0, lado, lado, null)
        g.dispose()
        for (calidad in listOf(0.85f, 0.7f, 0.55f, 0.4f, 0.3f)) {
            val salida = java.io.ByteArrayOutputStream()
            val escritor = javax.imageio.ImageIO.getImageWritersByFormatName("jpeg").next()
            val parametros = escritor.defaultWriteParam.apply {
                compressionMode = javax.imageio.ImageWriteParam.MODE_EXPLICIT
                compressionQuality = calidad
            }
            javax.imageio.ImageIO.createImageOutputStream(salida).use { flujo ->
                escritor.output = flujo
                escritor.write(null, javax.imageio.IIOImage(cuadrada, null, null), parametros)
            }
            escritor.dispose()
            val jpeg = salida.toByteArray()
            if (jpeg.size <= topeBytes) return Foto("perfil.jpg", jpeg)
        }
        return null
    }

}
