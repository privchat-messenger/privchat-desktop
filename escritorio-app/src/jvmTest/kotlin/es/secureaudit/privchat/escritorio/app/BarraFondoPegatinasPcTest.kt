@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.p2pmsg.comun.ImagenAnimada
import es.secureaudit.p2pmsg.comun.SumideroEnMemoria
import es.secureaudit.privchat.apariencia.Apariencia
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageTypeSpecifier
import javax.imageio.metadata.IIOMetadataNode

/**
 * §17 de docs/diseno-apariencia.md (14-11), con los servicios de verdad y la
 * `Conversacion` de verdad, en «Mis notas»:
 *
 * - O98: el fondo de serie («privchat») se pinta sin elegir nada.
 * - O97: la barra flota: el botón redondo del color de la app, fuera de la píldora.
 * - O99: un GIF animado sale ANIMADO pero sin su comentario (se recorre el
 *   adjunto guardado: no queda «GPS»), y se pinta moviéndose (dos capturas
 *   distintas); una imagen con transparencia del portapapeles sale como
 *   pegatina PNG, sin burbuja.
 *
 * Deja capturas en build/capturas-barra-fondo.
 */
class BarraFondoPegatinasPcTest {

    private fun servicios(nombre: String): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-$nombre").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para la barra flotante".toCharArray())
        val s = ServiciosEscritorio(almacen)
        s.preferencias.condicionesAceptadas = true
        return s
    }

    private fun DesktopComposeUiTest.capturar(nombre: String): BufferedImage {
        val salida = File("build/capturas-barra-fondo").apply { mkdirs() }
        val raices = onAllNodes(isRoot())
        val img = raices[raices.fetchSemanticsNodes().size - 1].captureToImage().toAwtImage()
        ImageIO.write(img, "png", File(salida, "$nombre.png"))
        return img
    }

    /** Un GIF de 12 fotogramas con una bola que se mueve y un comentario con «coordenadas». */
    private fun gifAnimado(): ByteArray {
        val escritor = ImageIO.getImageWritersByFormatName("gif").next()
        val salida = ByteArrayOutputStream()
        ImageIO.createImageOutputStream(salida).use { flujo ->
            escritor.output = flujo
            escritor.prepareWriteSequence(null)
            for (i in 0 until 12) {
                val img = BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB)
                img.createGraphics().apply {
                    color = Color(30, 40, 60); fillRect(0, 0, 200, 200)
                    color = Color(90, 220, 160); fillOval(10 + i * 14, 70, 50, 50)
                    dispose()
                }
                val tipo = ImageTypeSpecifier.createFromRenderedImage(img)
                val meta = escritor.getDefaultImageMetadata(tipo, null)
                val formato = meta.nativeMetadataFormatName
                val raiz = meta.getAsTree(formato) as IIOMetadataNode
                val control = IIOMetadataNode("GraphicControlExtension").apply {
                    setAttribute("disposalMethod", "none"); setAttribute("userInputFlag", "FALSE")
                    setAttribute("transparentColorFlag", "FALSE"); setAttribute("delayTime", "8"); setAttribute("transparentColorIndex", "0")
                }
                raiz.appendChild(control)
                if (i == 0) {
                    val comentarios = IIOMetadataNode("CommentExtensions")
                    comentarios.appendChild(IIOMetadataNode("CommentExtension").apply { setAttribute("value", "GPS 40.4168,-3.7038 secreto") })
                    raiz.appendChild(comentarios)
                    val apps = IIOMetadataNode("ApplicationExtensions")
                    apps.appendChild(IIOMetadataNode("ApplicationExtension").apply {
                        setAttribute("applicationID", "NETSCAPE"); setAttribute("authenticationCode", "2.0")
                        userObject = byteArrayOf(1, 0, 0)
                    })
                    raiz.appendChild(apps)
                }
                meta.setFromTree(formato, raiz)
                escritor.writeToSequence(IIOImage(img, null, meta), null)
            }
            escritor.endWriteSequence()
        }
        return salida.toByteArray()
    }

    /** Una «pegatina»: un círculo amarillo con la cara, sobre fondo transparente. */
    private fun pegatina(): ByteArray {
        val img = BufferedImage(300, 300, BufferedImage.TYPE_INT_ARGB)
        img.createGraphics().apply {
            color = Color(255, 200, 0); fillOval(30, 30, 240, 240)
            color = Color.BLACK; fillOval(90, 100, 30, 30); fillOval(180, 100, 30, 30); fillArc(80, 120, 140, 100, 200, 140)
            dispose()
        }
        return ByteArrayOutputStream().also { ImageIO.write(img, "png", it) }.toByteArray()
    }

    @Test
    fun fondoDeSerieBarraFlotanteGifYPegatina() = runDesktopComposeUiTest(width = 520, height = 900) {
        val s = servicios("barra-fondo")
        try {
            s.engine.refresh()
            val notas = s.engine.state.value.notas ?: error("no hay «Mis notas» en una identidad recién estrenada")
            // O98: sin tocar nada, la apariencia trae el fondo de serie.
            assertEquals(Apariencia.FONDO_DE_SERIE, Apariencia().fondo)

            val gif = gifAnimado()
            assertTrue("el GIF de prueba lleva su comentario", String(gif, Charsets.ISO_8859_1).contains("GPS"))
            val (nombreGif, limpioGif) = prepararImagenEspecial(gif, delTeclado = false) ?: error("el GIF animado no salió como animado")
            assertTrue(nombreGif, nombreGif.startsWith(ImagenAnimada.PREFIJO_GIF) && nombreGif.endsWith(".gif"))
            val (nombrePeg, limpioPeg) = prepararImagenEspecial(pegatina(), delTeclado = true) ?: error("la imagen con transparencia no salió como pegatina")
            assertTrue(nombrePeg, ImagenAnimada.esPegatina(nombrePeg) && nombrePeg.endsWith(".png"))
            // Una foto normal (sin transparencia ni animación) no es especial: va a JPEG.
            val foto = ByteArrayOutputStream().also { ImageIO.write(BufferedImage(50, 50, BufferedImage.TYPE_INT_RGB), "png", it) }.toByteArray()
            assertEquals(null, prepararImagenEspecial(foto, delTeclado = true))

            s.engine.sendAttachment(notas.peerId, nombreGif, limpioGif)
            s.engine.sendAttachment(notas.peerId, nombrePeg, limpioPeg)
            s.engine.refresh()
            val mensajes = s.engine.state.value.messages(notas.peerId)
            val adjuntoGif = mensajes.mapNotNull { it.attachment }.first { it.name == nombreGif }
            // Lo guardado (lo que viajaría) sigue animado y ya sin el comentario.
            val guardado = SumideroEnMemoria().also { s.engine.copiarAdjuntoA(adjuntoGif.id, it) }.toByteArray()
            assertTrue("sigue animado", ImagenAnimada.esAnimada(guardado))
            assertFalse("el comentario no viaja", String(guardado, Charsets.ISO_8859_1).contains("GPS"))
            assertNotNull(fotogramasAnimados(guardado))

            setContent {
                TemaPrivChat {
                    Surface {
                        Box(Modifier.fillMaxSize()) {
                            Conversacion(s, notas.peerId, esGrupo = false, soloLectura = false, mensajes = mensajes, contacto = notas)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 20_000) { onAllNodesWithContentDescription(nombreGif).fetchSemanticsNodes().isNotEmpty() }
            waitUntil(timeoutMillis = 20_000) { onAllNodesWithContentDescription(nombrePeg).fetchSemanticsNodes().isNotEmpty() }
            mainClock.autoAdvance = false
            val a = capturar("1-notas-gif-pegatina")
            mainClock.advanceTimeBy(400)
            val b = capturar("2-otro-fotograma")
            mainClock.autoAdvance = true
            // El GIF se mueve: entre las dos capturas cambian píxeles.
            var distintos = 0
            for (y in 0 until minOf(a.height, b.height)) for (x in 0 until minOf(a.width, b.width)) if (a.getRGB(x, y) != b.getRGB(x, y)) distintos++
            assertTrue("el GIF no se mueve ($distintos píxeles distintos)", distintos > 200)
        } finally {
            s.close()
        }
    }
}
