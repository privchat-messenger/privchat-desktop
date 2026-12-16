package es.secureaudit.privchat.escritorio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.metadata.IIOMetadata
import javax.imageio.metadata.IIOMetadataNode
import javax.imageio.stream.MemoryCacheImageOutputStream

/**
 * Que una foto que sale de aqui **no lleve metadatos** no es un detalle de
 * tamano: una foto de movil trae dentro el modelo del aparato y, muchas veces,
 * las coordenadas. Mandarla tal cual seria mandar eso por un canal que existe
 * para lo contrario.
 *
 * Por eso la prueba **fabrica un JPEG con EXIF de verdad** y comprueba que al
 * otro lado no queda.
 */
class ImagenesTest {

    /** Un JPEG con una etiqueta EXIF metida a mano, para tener algo que quitar. */
    private fun jpegConExif(ancho: Int, alto: Int): ByteArray {
        val imagen = BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB)
        val g = imagen.createGraphics()
        g.color = Color(20, 140, 90)
        g.fillRect(0, 0, ancho, alto)
        g.dispose()

        val salida = ByteArrayOutputStream()
        val escritor = ImageIO.getImageWritersByFormatName("jpeg").next()
        MemoryCacheImageOutputStream(salida).use { flujo ->
            escritor.output = flujo
            val parametros = escritor.defaultWriteParam.apply {
                compressionMode = ImageWriteParam.MODE_EXPLICIT
                compressionQuality = 0.9f
            }
            val tipo = javax.imageio.ImageTypeSpecifier.createFromRenderedImage(imagen)
            val metadatos: IIOMetadata = escritor.getDefaultImageMetadata(tipo, parametros)
            // Un comentario en el JPEG: es metadato, viaja, y tiene que
            // desaparecer. Sirve igual que una etiqueta EXIF para lo que se
            // quiere demostrar, y se escribe con la API estandar.
            val formato = metadatos.nativeMetadataFormatName
            val arbol = metadatos.getAsTree(formato) as IIOMetadataNode
            // Los nodos de `IIOMetadata` NO pertenecen a ningun documento
            // --`ownerDocument` es nulo--, asi que se construyen a mano.
            val com = IIOMetadataNode("com").apply {
                setAttribute("comment", "PrivChat EXIF de prueba: Camara X, 41.3874 N 2.1686 E")
            }
            val secuencia = (0 until arbol.length).asSequence()
                .map { arbol.item(it) }
                .filterIsInstance<IIOMetadataNode>()
                .firstOrNull { it.nodeName == "markerSequence" }
                ?: IIOMetadataNode("markerSequence").also { arbol.appendChild(it) }
            secuencia.appendChild(com)
            metadatos.setFromTree(formato, arbol)
            escritor.write(null, IIOImage(imagen, null, metadatos), parametros)
            flujo.flush()
        }
        escritor.dispose()
        return salida.toByteArray()
    }

    /** El texto del comentario no puede sobrevivir al procesado. */
    @Test
    fun losMetadatosNoSobreviven() {
        val original = jpegConExif(600, 400)
        assertTrue(
            "la prueba no sirve si el original no lleva el comentario",
            String(original, Charsets.ISO_8859_1).contains("41.3874"),
        )
        val foto = Imagenes.procesarParaEnvio(original)
        assertTrue(
            "las coordenadas siguen dentro de la foto que se iba a enviar",
            !String(foto.jpeg, Charsets.ISO_8859_1).contains("41.3874"),
        )
        assertTrue(
            "ni el modelo de camara",
            !String(foto.jpeg, Charsets.ISO_8859_1).contains("Camara X"),
        )
    }

    /** El nombre original es metadato: se tira y se pone uno generado. */
    @Test
    fun elNombreSeGenera() {
        val foto = Imagenes.procesarParaEnvio(jpegConExif(100, 100))
        assertTrue("tiene que empezar por foto-: ${foto.nombre}", foto.nombre.startsWith("foto-"))
        assertTrue("y acabar en .jpg", foto.nombre.endsWith(".jpg"))
    }

    /** Una foto enorme se acota, y una pequena se deja como esta. */
    @Test
    fun seAcotaAlLadoMaximo() {
        val grande = Imagenes.procesarParaEnvio(jpegConExif(4000, 3000))
        val leida = ImageIO.read(ByteArrayInputStream(grande.jpeg))
        assertNotNull(leida)
        assertEquals("el lado largo tiene que quedar en 2048", 2048, leida.width)
        assertEquals("y la proporcion, conservada", 1536, leida.height)

        val pequena = Imagenes.procesarParaEnvio(jpegConExif(640, 480))
        val leida2 = ImageIO.read(ByteArrayInputStream(pequena.jpeg))
        assertEquals(640, leida2.width)
        assertEquals(480, leida2.height)
    }

    /** Y que lo que sale sigue siendo una imagen que se puede abrir. */
    @Test
    fun loQueSaleSeAbre() {
        val foto = Imagenes.procesarParaEnvio(jpegConExif(300, 200))
        val leida = ImageIO.read(ByteArrayInputStream(foto.jpeg))
        assertNotNull("el JPEG de salida no se puede abrir", leida)
        assertTrue("y no puede venir vacio", foto.jpeg.size > 500)
    }

    /** Un PNG con transparencia no puede salir con los colores invertidos. */
    @Test
    fun unPngConAlfaNoSaleInvertido() {
        val imagen = BufferedImage(50, 50, BufferedImage.TYPE_INT_ARGB)
        val g = imagen.createGraphics()
        g.color = Color(200, 30, 30, 255)
        g.fillRect(0, 0, 50, 50)
        g.dispose()
        val png = ByteArrayOutputStream().also { ImageIO.write(imagen, "png", it) }.toByteArray()

        val foto = Imagenes.procesarParaEnvio(png)
        val leida = ImageIO.read(ByteArrayInputStream(foto.jpeg))
        val color = Color(leida.getRGB(25, 25))
        assertTrue("el rojo tiene que seguir siendo rojo: $color", color.red > 150 && color.green < 90)
    }

    /** Lo que no es una imagen se dice, no se manda a medias. */
    @Test
    fun loQueNoEsImagenSeDice() {
        val basura = ByteArray(200) { 0x7F }
        val fallo = runCatching { Imagenes.procesarParaEnvio(basura) }.exceptionOrNull()
        assertTrue("tenia que ser NoDecodificable, fue $fallo", fallo is Imagenes.NoDecodificable)
    }

    /** El camino de la camara: de un cuadro RGB a una foto lista. */
    @Test
    fun desdeUnCuadroDeLaCamara() {
        val cuadro = Cuadro(ByteArray(8 * 4 * 3) { 0x60 }, 8, 4)
        val foto = Imagenes.deImagen(cuadro.aImagen())
        val leida = ImageIO.read(ByteArrayInputStream(foto.jpeg))
        assertEquals(8, leida.width)
        assertEquals(4, leida.height)
        assertTrue(foto.nombre.startsWith("foto-"))
    }
}
