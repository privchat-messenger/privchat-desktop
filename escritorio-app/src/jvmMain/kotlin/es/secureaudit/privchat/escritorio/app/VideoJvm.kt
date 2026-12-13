package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.graphics.ImageBitmap
import com.sun.net.httpserver.HttpServer
import es.secureaudit.p2pmsg.Registro
import javafx.application.Platform
import javafx.embed.swing.JFXPanel
import javafx.scene.Scene
import javafx.scene.layout.StackPane
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.scene.media.MediaView
import javafx.scene.paint.Color
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.net.InetAddress
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.swing.JFrame
import javax.swing.SwingUtilities

private const val TAG = "VideoJvm"

/**
 * Sirve un video descifrado a JavaFX sin escribirlo en disco. JavaFX Media
 * solo abre URL, asi que se levanta un servidor HTTP en 127.0.0.1 (nunca en
 * otra interfaz), en un puerto libre, y cada video vive bajo una ruta de 32
 * bytes aleatorios mientras su ventana esta abierta. Responde a peticiones
 * por rangos, que es como JavaFX lee un MP4. Al cerrar la ventana se retira.
 */
internal object ServidorLocal {
    private class Contenido(val bytes: ByteArray, val tipo: String)

    private val contenidos = ConcurrentHashMap<String, Contenido>()
    private val azar = SecureRandom()

    private val servidor: HttpServer by lazy {
        HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
            createContext("/") { ex ->
                try {
                    val clave = ex.requestURI.path.trim('/').substringBefore('.')
                    val c = contenidos[clave]
                    if (c == null) {
                        ex.sendResponseHeaders(404, -1)
                        return@createContext
                    }
                    val total = c.bytes.size
                    val rango = ex.requestHeaders.getFirst("Range")
                    var desde = 0
                    var hasta = total - 1
                    var parcial = false
                    if (rango != null && rango.startsWith("bytes=")) {
                        val partes = rango.removePrefix("bytes=").substringBefore(',').split('-')
                        desde = partes.getOrNull(0)?.toIntOrNull() ?: 0
                        hasta = partes.getOrNull(1)?.toIntOrNull()?.coerceAtMost(total - 1) ?: (total - 1)
                        parcial = true
                    }
                    if (desde > hasta || desde >= total) {
                        ex.responseHeaders.add("Content-Range", "bytes */$total")
                        ex.sendResponseHeaders(416, -1)
                        return@createContext
                    }
                    val largo = hasta - desde + 1
                    ex.responseHeaders.add("Content-Type", c.tipo)
                    ex.responseHeaders.add("Accept-Ranges", "bytes")
                    if (parcial) ex.responseHeaders.add("Content-Range", "bytes $desde-$hasta/$total")
                    // HEAD (JavaFX pregunta el tamano antes de leer): solo cabeceras.
                    if (ex.requestMethod.equals("HEAD", ignoreCase = true)) {
                        ex.responseHeaders.add("Content-Length", largo.toString())
                        ex.sendResponseHeaders(if (parcial) 206 else 200, -1)
                        return@createContext
                    }
                    ex.sendResponseHeaders(if (parcial) 206 else 200, largo.toLong())
                    ex.responseBody.use { it.write(c.bytes, desde, largo) }
                } catch (e: Exception) {
                    Registro.w(TAG, "Fallo sirviendo un video", e)
                } finally {
                    ex.close()
                }
            }
            executor = java.util.concurrent.Executors.newCachedThreadPool { r -> Thread(r, "privchat-video").apply { isDaemon = true } }
            start()
        }
    }

    fun publicar(bytes: ByteArray, nombre: String): Pair<String, String> {
        val clave = ByteArray(32).also { azar.nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val extension = nombre.substringAfterLast('.', "mp4").lowercase()
        val tipo = when (extension) {
            "mov" -> "video/quicktime"
            "m4v" -> "video/x-m4v"
            else -> "video/mp4"
        }
        contenidos[clave] = Contenido(bytes, tipo)
        return clave to "http://127.0.0.1:${servidor.address.port}/$clave.$extension"
    }

    fun retirar(clave: String) {
        contenidos.remove(clave)
    }
}

/** Arranca JavaFX una vez; false si no esta (paquete sin sus nativas, sistema sin soporte). */
internal val javaFxListo: Boolean by lazy {
    runCatching {
        try {
            Platform.startup {}
        } catch (e: IllegalStateException) {
            // Ya arrancado: vale.
        }
        Platform.setImplicitExit(false)
        true
    }.onFailure { Registro.w(TAG, "JavaFX no arranca: sin videos en la app", it) }.getOrDefault(false)
}

// En Linux con GStreamer del sistema, ReproductorGst.jvm.kt (L46 del Live); si no, JavaFX.
actual val reproducirVideoDisponible: Boolean get() = videoDelSistema || javaFxListo

/**
 * Una ventana con el video, como el visor de Android: se reproduce solo al
 * abrir y un clic pausa o reanuda. Al cerrarla se para y el servidor olvida
 * el video. Si el sistema no sabe descodificarlo (en Linux, H.264 necesita el
 * libavcodec del sistema), se cierra y la burbuja lo dice.
 */
actual fun reproducirVideo(bytes: ByteArray, nombre: String): Boolean = abrirReproductor(listOf(bytes to nombre))

/**
 * Historias (2.9.0): los clips de un autor seguidos en la misma ventana. Al
 * acabar uno empieza el siguiente; tras el ultimo la ventana se cierra sola,
 * como el visor de Android pasa al siguiente autor. Un clip que no se puede
 * reproducir no bloquea la cadena: se salta.
 */
actual fun reproducirSecuencia(clips: List<Pair<ByteArray, String>>): Boolean =
    clips.isNotEmpty() && abrirReproductor(clips)

/**
 * La ventana con uno o varios videos. Con uno solo se comporta como siempre
 * (se queda en el ultimo fotograma al acabar); con varios encadena y cierra.
 * Todos los clips se publican en el servidor local al abrir y se retiran al
 * cerrar la ventana, pase lo que pase.
 */
private fun abrirReproductor(clips: List<Pair<ByteArray, String>>): Boolean {
    if (videoDelSistema) return abrirReproductorGst(clips)
    if (!javaFxListo) return false
    val publicados = clips.map { (bytes, nombre) -> ServidorLocal.publicar(bytes, nombre) }
    val secuencia = publicados.size > 1
    SwingUtilities.invokeLater {
        val marco = JFrame("PrivChat")
        val panel = JFXPanel()
        marco.layout = BorderLayout()
        marco.add(panel, BorderLayout.CENTER)
        marco.size = Dimension(720, 540)
        marco.setLocationRelativeTo(null)
        marco.defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
        var jugador: MediaPlayer? = null
        marco.addWindowListener(object : WindowAdapter() {
            override fun windowClosed(e: WindowEvent) {
                Platform.runLater {
                    jugador?.stop()
                    jugador?.dispose()
                }
                for ((clave, _) in publicados) ServidorLocal.retirar(clave)
            }
        })
        Platform.runLater {
            try {
                val raiz = StackPane().apply { style = "-fx-background-color: black;" }
                fun reproducir(indice: Int) {
                    if (indice >= publicados.size) {
                        SwingUtilities.invokeLater { marco.dispose() }
                        return
                    }
                    jugador?.let { runCatching { it.stop(); it.dispose() } }
                    val j = MediaPlayer(Media(publicados[indice].second))
                    jugador = j
                    val vista = MediaView(j).apply { isPreserveRatio = true }
                    vista.fitWidthProperty().bind(raiz.widthProperty())
                    vista.fitHeightProperty().bind(raiz.heightProperty())
                    raiz.children.setAll(vista)
                    if (secuencia) j.setOnEndOfMedia { reproducir(indice + 1) }
                    j.setOnError {
                        Registro.w(TAG, "El video no se puede reproducir: ${j.error?.message}")
                        if (secuencia) reproducir(indice + 1) else SwingUtilities.invokeLater { marco.dispose() }
                    }
                    j.play()
                }
                raiz.setOnMouseClicked {
                    val j = jugador ?: return@setOnMouseClicked
                    if (j.status == MediaPlayer.Status.PLAYING) j.pause() else j.play()
                }
                panel.scene = Scene(raiz, Color.BLACK)
                reproducir(0)
            } catch (e: Throwable) {
                // Throwable: sin libasound o sin la nativa de JavaFX Media sale
                // un UnsatisfiedLinkError, que no es Exception, y la ventana
                // se quedaria negra y abierta.
                Registro.w(TAG, "El video no se puede reproducir", e)
                SwingUtilities.invokeLater { marco.dispose() }
            }
        }
        marco.isVisible = true
    }
    return true
}

/** En el PC la burbuja lleva el ▶ sobre fondo negro, sin fotograma (JavaFX no lo saca sin reproducir). */
actual fun fotogramaDeVideo(bytes: ByteArray, nombre: String): ImageBitmap? = null
