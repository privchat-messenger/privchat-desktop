package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.privchat.escritorio.ReproductorNativo
import java.awt.Graphics
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.image.BufferedImage
import javax.swing.JFrame
import javax.swing.JPanel
import javax.swing.SwingUtilities
import javax.swing.Timer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

/*
 * Los vídeos en Linux con el GStreamer del sistema (L46 de
 * docs/diseno-privchat-live.md): el mismo [ReproductorVideo] y la misma
 * ventana de [reproducirVideo], pero sin JavaFX Media, que no puede convivir
 * con el GStreamer del sistema que ya usan la cámara y las llamadas. La
 * nativa (`ReproductorNativo`) reproduce, suena por el altavoz del sistema y
 * deja el último fotograma en RGBA; aquí se pinta con Compose (o en Swing, la
 * ventana). Lo elige [videoDelSistema]; si es false, JavaFX como siempre.
 */

private const val TAG = "ReproductorGst"

/** Si los vídeos van por el GStreamer del sistema (Linux con GStreamer); si no, por JavaFX. */
internal val videoDelSistema: Boolean
    get() = ReproductorNativo.disponible

/** `ancho(4) | alto(4) | RGBA` → (ancho, alto), o null si no cuadra. */
private fun medidas(r: ByteArray): Pair<Int, Int>? {
    if (r.size < 8) return null
    fun entero(i: Int) = ((r[i].toInt() and 0xff) shl 24) or ((r[i + 1].toInt() and 0xff) shl 16) or
        ((r[i + 2].toInt() and 0xff) shl 8) or (r[i + 3].toInt() and 0xff)
    val w = entero(0)
    val h = entero(4)
    if (w <= 0 || h <= 0 || r.size < 8 + w * h * 4) return null
    return w to h
}

/** Un fotograma de la nativa como imagen de Compose. */
private fun imagenCompose(r: ByteArray): ImageBitmap? {
    val (w, h) = medidas(r) ?: return null
    val bmp = Bitmap()
    if (!bmp.allocPixels(ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL))) return null
    if (!bmp.installPixels(r.copyOfRange(8, 8 + w * h * 4))) return null
    bmp.setImmutable()
    return bmp.asComposeImageBitmap()
}

/** Un fotograma de la nativa como imagen de Swing. */
private fun imagenAwt(r: ByteArray): BufferedImage? {
    val (w, h) = medidas(r) ?: return null
    val argb = IntArray(w * h)
    var o = 8
    for (i in argb.indices) {
        argb[i] = (0xff shl 24) or ((r[o].toInt() and 0xff) shl 16) or ((r[o + 1].toInt() and 0xff) shl 8) or (r[o + 2].toInt() and 0xff)
        o += 4
    }
    return BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).apply { setRGB(0, 0, w, h, argb, 0, w) }
}

/** Lo que dice la nativa de un vídeo: posición y duración en ms, si acabó y si falló. */
private class EstadoGst(val posicionMs: Long, val duracionMs: Long, val acabado: Boolean, val fallo: Boolean)

private fun estadoDe(handle: Long): EstadoGst? =
    ReproductorNativo.estado(handle)?.takeIf { it.size >= 4 }?.let { EstadoGst(it[0], it[1], it[2] != 0L, it[3] != 0L) }

/** [ReproductorVideo] con el GStreamer del sistema; mismo contrato que el de JavaFX. */
@Composable
internal fun ReproductorVideoGst(
    bytes: ByteArray,
    activa: Boolean,
    modifier: Modifier,
    alAcabar: () -> Unit,
    alProgreso: (posicionMs: Long, duracionMs: Long) -> Unit,
    alFallar: () -> Unit,
    alTocar: ((fraccionX: Float) -> Unit)?,
    alMantener: ((pulsado: Boolean) -> Unit)?,
) {
    val acabar by rememberUpdatedState(alAcabar)
    val progreso by rememberUpdatedState(alProgreso)
    val fallar by rememberUpdatedState(alFallar)
    val handle = remember(bytes) { ReproductorNativo.abrir(bytes) }
    var imagen by remember(handle) { mutableStateOf<ImageBitmap?>(null) }
    DisposableEffect(handle) { onDispose { if (handle != 0L) ReproductorNativo.cerrar(handle) } }
    LaunchedEffect(handle, activa) {
        if (handle != 0L) withContext(Dispatchers.IO) { ReproductorNativo.sonar(handle, activa) }
    }
    LaunchedEffect(handle) {
        if (handle == 0L) {
            Registro.w(TAG, "El video no se puede reproducir: el reproductor no abre")
            fallar()
            return@LaunchedEffect
        }
        var avisado = false
        var acababa = false
        var vuelta = 0
        while (isActive) {
            // Los fotogramas cada ~16 ms; el estado unas diez veces por segundo, como el de JavaFX.
            val medir = vuelta++ % 6 == 0
            val (foto, est) = withContext(Dispatchers.IO) {
                ReproductorNativo.fotograma(handle)?.let(::imagenCompose) to (if (medir) estadoDe(handle) else null)
            }
            if (foto != null) imagen = foto
            if (est != null) {
                if (est.fallo && !avisado) {
                    avisado = true
                    Registro.w(TAG, "El video no se puede reproducir (GStreamer)")
                    fallar()
                }
                val dur = est.duracionMs
                if (est.acabado && !acababa) {
                    progreso(dur, dur)
                    acabar()
                } else if (!est.acabado) {
                    progreso(est.posicionMs.coerceAtMost(if (dur > 0) dur else Long.MAX_VALUE), dur)
                }
                acababa = est.acabado
            }
            delay(16)
        }
    }
    Box(modifier.background(Color.Black).gestosReproductor(alTocar, alMantener)) {
        imagen?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
    }
}

/**
 * La ventana de [reproducirVideo] y [reproducirSecuencia] con el GStreamer del
 * sistema: como la de JavaFX, suena al abrir, un clic pausa o reanuda, con
 * varios clips encadena y cierra tras el último, y uno que falla se salta.
 */
internal fun abrirReproductorGst(clips: List<Pair<ByteArray, String>>): Boolean {
    val secuencia = clips.size > 1
    SwingUtilities.invokeLater {
        val marco = JFrame("PrivChat")
        var actual: BufferedImage? = null
        val lienzo = object : JPanel() {
            override fun paintComponent(g: Graphics) {
                g.color = java.awt.Color.BLACK
                g.fillRect(0, 0, width, height)
                val img = actual ?: return
                val escala = minOf(width.toDouble() / img.width, height.toDouble() / img.height)
                val w = (img.width * escala).toInt()
                val h = (img.height * escala).toInt()
                g.drawImage(img, (width - w) / 2, (height - h) / 2, w, h, null)
            }
        }
        marco.contentPane = lienzo
        marco.setSize(720, 540)
        marco.setLocationRelativeTo(null)
        marco.defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
        var indice = -1
        var handle = 0L
        var sonando = true
        fun soltar() {
            if (handle != 0L) ReproductorNativo.cerrar(handle)
            handle = 0L
        }
        fun siguiente() {
            soltar()
            indice++
            if (indice >= clips.size) {
                marco.dispose()
                return
            }
            handle = ReproductorNativo.abrir(clips[indice].first)
            if (handle == 0L) {
                Registro.w(TAG, "El video no se puede reproducir: el reproductor no abre")
                if (secuencia) siguiente() else marco.dispose()
                return
            }
            sonando = true
            ReproductorNativo.sonar(handle, true)
        }
        var vuelta = 0
        val reloj = Timer(16) {
            val h = handle
            if (h == 0L) return@Timer
            ReproductorNativo.fotograma(h)?.let(::imagenAwt)?.let {
                actual = it
                lienzo.repaint()
            }
            if (vuelta++ % 6 == 0) {
                val est = estadoDe(h) ?: return@Timer
                when {
                    est.fallo -> {
                        Registro.w(TAG, "El video no se puede reproducir (GStreamer)")
                        if (secuencia) siguiente() else marco.dispose()
                    }
                    // Con uno solo se queda en el último fotograma; con varios, al siguiente.
                    est.acabado && secuencia -> siguiente()
                    est.acabado -> sonando = false
                }
            }
        }
        lienzo.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (handle == 0L) return
                sonando = !sonando
                ReproductorNativo.sonar(handle, sonando)
            }
        })
        marco.addWindowListener(object : WindowAdapter() {
            override fun windowClosed(e: WindowEvent) {
                reloj.stop()
                soltar()
            }
        })
        siguiente()
        if (indice < clips.size) {
            reloj.start()
            marco.isVisible = true
        }
    }
    return true
}
