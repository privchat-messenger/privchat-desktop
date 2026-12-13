package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.privchat.escritorio.Camara
import es.secureaudit.privchat.escritorio.H264Nativo
import es.secureaudit.privchat.llamada.EncuadreVideo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.awt.image.BufferedImage
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Cámara y pantalla de una videollamada en el PC (docs/diseno-videollamadas.md §15.7).
 *
 * - **Cámara**: la webcam de siempre (`Camara`, la nativa de nokhwa), 15 fps,
 *   reducida a 320×240 y pasada a NV12 aquí; la codifica el H.264 del sistema
 *   ([H264Nativo]: Media Foundation en Windows, GStreamer en Linux), el mismo códec que los
 *   videomensajes del teléfono. La imagen propia se enseña en la esquina.
 * - **Pantalla**: el decodificador H.264 del sistema; cada fotograma sale en
 *   RGBA y se publica como imagen para Compose.
 */
class MediosVideoJvm : VideoPc {
    private companion object {
        const val TAG = "MediosVideoJvm"
        const val ANCHO = 320
        const val ALTO = 240
        const val FPS = 15
    }

    private val _remota = MutableStateFlow<ImageBitmap?>(null)
    private val _propia = MutableStateFlow<ImageBitmap?>(null)
    override val remota: StateFlow<ImageBitmap?> = _remota
    override val propia: StateFlow<ImageBitmap?> = _propia

    @Volatile private var camaraViva = false
    @Volatile private var forzarClave = false
    @Volatile private var vivo = true
    private val entrantes = LinkedBlockingQueue<EncuadreVideo.Fotograma>(60)
    private var hiloDecodificador: Thread? = null

    override fun empezarCamara(alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
        if (camaraViva) return
        // Sin webcam se dice ya, y el gestor deja la cámara propia apagada (y
        // se lo cuenta al otro): se puede ver sin ser visto.
        check(runCatching { Camara.disponibles().isNotEmpty() }.getOrDefault(false)) { "sin webcam" }
        // Lo mismo si el sistema solo sabe descodificar (un Linux con libav y
        // sin x264, por ejemplo).
        check(H264Nativo.puedeCodificar) { "sin codificador H.264" }
        camaraViva = true
        thread(name = "privchat-video-camara", isDaemon = true) {
            // La webcam elegida en Ajustes, por su nombre; si no está, la primera.
            val todas = Camara.disponibles()
            val elegida = todas.firstOrNull { it.nombre == DispositivosLlamada.camara } ?: todas.firstOrNull()
            val cam = elegida?.let { Camara.abrir(it.indice).getOrNull() }
            val cod = H264Nativo.codificadorCrear(ANCHO, ALTO, FPS, 140_000)
            if (cam == null || cod == 0L) {
                Registro.w(TAG, "Sin cámara o sin codificador H.264")
                cam?.close()
                if (cod != 0L) H264Nativo.cerrar(cod)
                camaraViva = false
                return@thread
            }
            val nv12 = ByteArray(ANCHO * ALTO * 3 / 2)
            var proximo = System.currentTimeMillis()
            var n = 0
            try {
                while (camaraViva && vivo) {
                    val c = cam.siguiente()
                    if (c != null) {
                        aNv12(c.rgb, c.ancho, c.alto, nv12)
                        val clave = forzarClave
                        forzarClave = false
                        H264Nativo.codificar(cod, nv12, clave)?.let { r ->
                            if (r.size > 1) alFotograma(r.copyOfRange(1, r.size), r[0].toInt() != 0, 0)
                        }
                        // La imagen propia, a la mitad de ritmo: basta para verse.
                        if (n++ % 2 == 0) _propia.value = imagenDeRgb(c.rgb, c.ancho, c.alto)
                    }
                    proximo += 1000L / FPS
                    val espera = proximo - System.currentTimeMillis()
                    if (espera > 0) Thread.sleep(espera) else proximo = System.currentTimeMillis()
                }
            } catch (e: Exception) {
                Registro.w(TAG, "Cámara de la llamada caída", e)
            } finally {
                cam.close()
                H264Nativo.cerrar(cod)
                _propia.value = null
            }
        }
    }

    override fun pedirClave() {
        forzarClave = true
    }

    override fun pararCamara() {
        camaraViva = false
    }

    override fun pintar(f: EncuadreVideo.Fotograma) {
        if (!entrantes.offer(f)) {
            entrantes.clear()
            entrantes.offer(f)
        }
        if (hiloDecodificador == null) {
            hiloDecodificador = thread(name = "privchat-video-entrada", isDaemon = true) {
                var dec = 0L
                try {
                    while (vivo) {
                        val fot = entrantes.poll(200, TimeUnit.MILLISECONDS) ?: continue
                        if (dec == 0L) {
                            if (!fot.clave) continue
                            dec = H264Nativo.decodificadorCrear()
                            if (dec == 0L) continue
                        }
                        val r = H264Nativo.decodificar(dec, fot.datos) ?: continue
                        val w = ((r[0].toInt() and 0xff) shl 24) or ((r[1].toInt() and 0xff) shl 16) or ((r[2].toInt() and 0xff) shl 8) or (r[3].toInt() and 0xff)
                        val h = ((r[4].toInt() and 0xff) shl 24) or ((r[5].toInt() and 0xff) shl 16) or ((r[6].toInt() and 0xff) shl 8) or (r[7].toInt() and 0xff)
                        if (w <= 0 || h <= 0 || r.size < 8 + w * h * 4) continue
                        // Enderezada con el giro que manda el otro (un teléfono en vertical).
                        val e = argbEnderezado(r, 8, w, h, fot.giro)
                        val img = BufferedImage(e.ancho, e.alto, BufferedImage.TYPE_INT_ARGB)
                        img.setRGB(0, 0, e.ancho, e.alto, e.argb, 0, e.ancho)
                        _remota.value = img.toComposeImageBitmap()
                    }
                } finally {
                    if (dec != 0L) H264Nativo.cerrar(dec)
                }
            }
        }
    }

    override fun parar() {
        vivo = false
        camaraViva = false
        entrantes.clear()
        _remota.value = null
    }

    /** RGB24 de cualquier tamaño → NV12 de 320×240 (recorte central a 4:3 y muestreo). */
    private fun aNv12(rgb: ByteArray, w: Int, h: Int, nv12: ByteArray) {
        // Recorte a 4:3 para no deformar.
        val (cw, ch) = if (w * 3 > h * 4) Pair(h * 4 / 3, h) else Pair(w, w * 3 / 4)
        val x0 = (w - cw) / 2
        val y0 = (h - ch) / 2
        val uv0 = ANCHO * ALTO
        for (y in 0 until ALTO) {
            val sy = y0 + y * ch / ALTO
            for (x in 0 until ANCHO) {
                val sx = x0 + x * cw / ANCHO
                val i = (sy * w + sx) * 3
                val r = rgb[i].toInt() and 0xff
                val g = rgb[i + 1].toInt() and 0xff
                val b = rgb[i + 2].toInt() and 0xff
                nv12[y * ANCHO + x] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255).toByte()
                if (y % 2 == 0 && x % 2 == 0) {
                    val o = uv0 + (y / 2) * ANCHO + x
                    nv12[o] = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
                    nv12[o + 1] = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
                }
            }
        }
    }

    private fun imagenDeRgb(rgb: ByteArray, w: Int, h: Int): ImageBitmap {
        // Reducida, pero no a un tamaño fijo de esquina: quien emite un directo se ve en grande (29-11-2026), así que se
        // queda con unos 480 puntos de ancho como poco (640×480 entera; 1280×720 a la mitad; 1920×1080 a un cuarto).
        // Es solo lo que ve uno de sí mismo: lo que se manda no pasa por aquí.
        val paso = (w / 480).coerceIn(1, 8)
        val ow = (w / paso).coerceAtLeast(1)
        val oh = (h / paso).coerceAtLeast(1)
        val img = BufferedImage(ow, oh, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until oh) for (x in 0 until ow) {
            val i = ((y * paso) * w + x * paso) * 3
            img.setRGB(x, y, ((rgb[i].toInt() and 0xff) shl 16) or ((rgb[i + 1].toInt() and 0xff) shl 8) or (rgb[i + 2].toInt() and 0xff))
        }
        return img.toComposeImageBitmap()
    }
}
