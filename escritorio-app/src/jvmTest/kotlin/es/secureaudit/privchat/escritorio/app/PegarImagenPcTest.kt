@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.p2pmsg.comun.ImagenAnimada
import es.secureaudit.p2pmsg.comun.SumideroEnMemoria
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.campo_mensaje
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test
import java.awt.Color
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageTypeSpecifier
import javax.imageio.metadata.IIOMetadataNode

/**
 * O99 en el PC con el PORTAPAPELES DE VERDAD del sistema (14-11, tras el fallo
 * 126 de Android): un GIF copiado como fichero (Explorador, Finder…) y una
 * imagen con transparencia copiada como imagen (navegador, panel Win+.) se
 * leen con `imagenPegable()` y, pulsando Ctrl+V en el campo de la
 * `Conversacion` de verdad, se mandan: el GIF animado y sin su comentario, la
 * imagen con transparencia como pegatina.
 */
class PegarImagenPcTest {

    private fun servicios(): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-pegar").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para pegar imagenes".toCharArray()))
        s.preferencias.condicionesAceptadas = true
        return s
    }

    private fun gifAnimado(): ByteArray {
        val escritor = ImageIO.getImageWritersByFormatName("gif").next()
        val salida = ByteArrayOutputStream()
        ImageIO.createImageOutputStream(salida).use { flujo ->
            escritor.output = flujo
            escritor.prepareWriteSequence(null)
            for (i in 0 until 6) {
                val img = BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB)
                img.createGraphics().apply { color = Color(30, 40, 60); fillRect(0, 0, 120, 120); color = Color.GREEN; fillOval(i * 15, 40, 30, 30); dispose() }
                val meta = escritor.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(img), null)
                val formato = meta.nativeMetadataFormatName
                val raiz = meta.getAsTree(formato) as IIOMetadataNode
                if (i == 0) raiz.appendChild(IIOMetadataNode("CommentExtensions").apply {
                    appendChild(IIOMetadataNode("CommentExtension").apply { setAttribute("value", "GPS 40.4,-3.7") })
                })
                meta.setFromTree(formato, raiz)
                escritor.writeToSequence(IIOImage(img, null, meta), null)
            }
            escritor.endWriteSequence()
        }
        return salida.toByteArray()
    }

    private fun conTransparencia(): BufferedImage = BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB).apply {
        createGraphics().apply { color = Color(255, 200, 0); fillOval(20, 20, 160, 160); dispose() }
    }

    private fun poner(t: Transferable) {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(t, null)
        Thread.sleep(300)
    }

    private class Ficheros(val f: List<File>) : Transferable {
        override fun getTransferDataFlavors() = arrayOf(DataFlavor.javaFileListFlavor)
        override fun isDataFlavorSupported(x: DataFlavor) = x == DataFlavor.javaFileListFlavor
        override fun getTransferData(x: DataFlavor): Any = f
    }

    private class Imagen(val i: java.awt.Image) : Transferable {
        override fun getTransferDataFlavors() = arrayOf(DataFlavor.imageFlavor)
        override fun isDataFlavorSupported(x: DataFlavor) = x == DataFlavor.imageFlavor
        override fun getTransferData(x: DataFlavor): Any = i
    }

    @Test
    fun elPortapapelesDelSistemaSeLee() {
        assumeFalse("sin escritorio no hay portapapeles", GraphicsEnvironment.isHeadless())
        val gif = gifAnimado()
        val f = File.createTempFile("pegar", ".gif").apply { writeBytes(gif); deleteOnExit() }
        poner(Ficheros(listOf(f)))
        val leido = imagenPegable()
        assertArrayEquals("el GIF copiado como fichero se lee tal cual", gif, leido)
        val (nombre, limpio) = prepararImagenEspecial(leido!!, delTeclado = true)!!
        assertTrue(nombre, nombre.startsWith(ImagenAnimada.PREFIJO_GIF))
        assertTrue(ImagenAnimada.esAnimada(limpio))
        assertFalse(String(limpio, Charsets.ISO_8859_1).contains("GPS"))

        poner(Imagen(conTransparencia()))
        val png = imagenPegable()
        assertNotNull("la imagen copiada se lee", png)
        val pegatina = prepararImagenEspecial(png!!, delTeclado = true)
        assertNotNull("con transparencia es una pegatina", pegatina)
        assertTrue(ImagenAnimada.esPegatina(pegatina!!.first))
    }

    @Test
    fun ctrlVEnElCampoLaManda() = runDesktopComposeUiTest(width = 520, height = 800) {
        assumeFalse("sin escritorio no hay portapapeles", GraphicsEnvironment.isHeadless())
        val s = servicios()
        try {
            s.engine.refresh()
            val notas = s.engine.state.value.notas!!
            val gif = gifAnimado()
            val f = File.createTempFile("pegar", ".gif").apply { writeBytes(gif); deleteOnExit() }
            poner(Ficheros(listOf(f)))
            setContent {
                TemaPrivChat { Surface { Box(Modifier.fillMaxSize()) {
                    Conversacion(s, notas.peerId, esGrupo = false, soloLectura = false, mensajes = s.engine.state.value.messages(notas.peerId), contacto = notas)
                } } }
            }
            waitForIdle()
            val campo = onNodeWithText(runBlocking { getString(Res.string.campo_mensaje) })
            campo.performClick()
            campo.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.V) } }
            waitUntil(timeoutMillis = 20_000) {
                s.engine.refresh()
                s.engine.state.value.messages(notas.peerId).any { it.attachment?.name?.startsWith(ImagenAnimada.PREFIJO_GIF) == true }
            }
            val a = s.engine.state.value.messages(notas.peerId).mapNotNull { it.attachment }.first { it.name.startsWith(ImagenAnimada.PREFIJO_GIF) }
            val guardado = SumideroEnMemoria().also { s.engine.copiarAdjuntoA(a.id, it) }.toByteArray()
            assertTrue("sale animado", ImagenAnimada.esAnimada(guardado))
            assertFalse("sin el comentario", String(guardado, Charsets.ISO_8859_1).contains("GPS"))
        } finally {
            s.close()
        }
    }
}
