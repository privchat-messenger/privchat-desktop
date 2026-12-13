package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.escaner.CodecImagen
import es.secureaudit.p2pmsg.escaner.Raster
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.stream.MemoryCacheImageInputStream
import javax.imageio.stream.MemoryCacheImageOutputStream

actual object CodecEscaner : CodecImagen {
    init {
        // Lo mismo que Imagenes: ImageIO no puede dejar páginas en claro en el temporal.
        Imagenes.desactivarFicherosTemporales()
    }

    /**
     * Se lee con submuestreo cuando la imagen es más del doble de lo que se
     * pide (una foto de 48 Mpx no se expande entera para hacer una miniatura)
     * y después se termina de reducir por cajas. Por encima de 200 Mpx ni se
     * intenta: es una imagen que declara medidas absurdas.
     */
    override fun descodificar(bytes: ByteArray, ladoMax: Int): Raster? = runCatching {
        val flujo = MemoryCacheImageInputStream(ByteArrayInputStream(bytes))
        val lector = ImageIO.getImageReaders(flujo).asSequence().firstOrNull() ?: return@runCatching null
        try {
            lector.setInput(flujo, true, true)
            val ancho = lector.getWidth(0)
            val alto = lector.getHeight(0)
            if (ancho <= 0 || alto <= 0 || ancho.toLong() * alto > 200_000_000L) return@runCatching null
            val paso = maxOf(1, maxOf(ancho, alto) / (ladoMax * 2))
            val parametros = lector.defaultReadParam.apply { setSourceSubsampling(paso, paso, 0, 0) }
            val img = lector.read(0, parametros)
            val px = IntArray(img.width * img.height)
            img.getRGB(0, 0, img.width, img.height, px, 0, img.width)
            Raster(img.width, img.height, px).reducida(ladoMax)
        } finally {
            lector.dispose()
        }
    }.getOrNull()

    override fun codificar(r: Raster, calidad: Int): ByteArray {
        val img = BufferedImage(r.ancho, r.alto, BufferedImage.TYPE_INT_RGB)
        img.setRGB(0, 0, r.ancho, r.alto, r.pixeles, 0, r.ancho)
        val salida = ByteArrayOutputStream()
        val escritor = ImageIO.getImageWritersByFormatName("jpeg").next()
        try {
            MemoryCacheImageOutputStream(salida).use { flujo ->
                escritor.output = flujo
                val p = escritor.defaultWriteParam.apply {
                    compressionMode = ImageWriteParam.MODE_EXPLICIT
                    compressionQuality = calidad / 100f
                }
                // Sin metadatos: el null del medio.
                escritor.write(null, IIOImage(img, null, null), p)
            }
        } finally {
            escritor.dispose()
        }
        return salida.toByteArray()
    }
}
