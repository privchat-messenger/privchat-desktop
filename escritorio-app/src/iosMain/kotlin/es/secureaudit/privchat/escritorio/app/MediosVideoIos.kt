@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.privchat.escritorio.H264Ios
import es.secureaudit.privchat.llamada.EncuadreVideo
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.get
import kotlinx.cinterop.reinterpret
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureDevicePositionBack
import platform.AVFoundation.AVCaptureDevicePositionFront
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInWideAngleCamera
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPreset640x480
import platform.AVFoundation.AVCaptureVideoDataOutput
import platform.AVFoundation.AVCaptureVideoDataOutputSampleBufferDelegateProtocol
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.defaultDeviceWithDeviceType
import platform.AVFoundation.requestAccessForMediaType
import platform.AVFoundation.position
import platform.CoreMedia.CMSampleBufferGetImageBuffer
import platform.CoreMedia.CMSampleBufferRef
import platform.CoreVideo.CVPixelBufferGetBaseAddressOfPlane
import platform.CoreVideo.CVPixelBufferGetBytesPerRowOfPlane
import platform.CoreVideo.CVPixelBufferGetHeight
import platform.CoreVideo.CVPixelBufferGetWidth
import platform.CoreVideo.CVPixelBufferLockBaseAddress
import platform.CoreVideo.CVPixelBufferUnlockBaseAddress
import platform.CoreVideo.kCVPixelBufferLock_ReadOnly
import platform.CoreVideo.kCVPixelBufferPixelFormatTypeKey
import platform.CoreVideo.kCVPixelFormatType_420YpCbCr8BiPlanarVideoRange
import platform.Foundation.NSDate
import platform.Foundation.NSNumber
import platform.Foundation.timeIntervalSince1970
import platform.darwin.NSObject
import platform.darwin.dispatch_queue_create
import kotlin.concurrent.Volatile

/**
 * Cámara y pantalla de una videollamada en el iPhone (docs/diseno-videollamadas.md §15.7).
 *
 * - **Cámara**: la frontal, `AVCaptureVideoDataOutput` en NV12 a 640×480, a
 *   15 fps (se descartan los de sobra), recortada a 4:3 y reducida a 320×240;
 *   la codifica **VideoToolbox** ([H264Ios]), el mismo código que el
 *   escritorio de macOS. El sensor da la imagen apaisada: el giro (90° con
 *   las dos cámaras y el teléfono de pie: [OrientacionCamaraIos]; antes de
 *   O314 se mandaba 270° con la delantera y llegaba cabeza abajo) viaja con
 *   cada fotograma y el otro la endereza.
 * - **Pantalla**: VideoToolbox → RGBA → enderezada con el giro del otro → imagen de Compose.
 *
 * Sin cámara (el simulador) `empezarCamara` falla y el gestor deja la propia
 * apagada y se lo dice al otro: se ve sin ser visto.
 *
 * **Girar cámara** (08-11-2026, como en Android): delantera ↔ trasera sin
 * cortar la llamada; se rehace la captura con el mismo destino, el codificador
 * nuevo empieza por un clave, y el giro y el espejo siguen a la cámara (la
 * propia en espejo solo con la delantera, como el visor de Android).
 */
class MediosVideoIos : VideoPc {
    private companion object {
        const val TAG = "MediosVideoIos"
        const val ANCHO = 320
        const val ALTO = 240
        const val FPS = 15
    }

    private val _remota = MutableStateFlow<ImageBitmap?>(null)
    private val _propia = MutableStateFlow<ImageBitmap?>(null)
    override val remota: StateFlow<ImageBitmap?> = _remota
    override val propia: StateFlow<ImageBitmap?> = _propia

    private var sesion: AVCaptureSession? = null
    private var delegado: Delegado? = null
    private val colaCamara = dispatch_queue_create("es.secureaudit.privchat.video", null)
    @Volatile private var forzarClave = false
    @Volatile private var vivo = true
    /** Delantera (por defecto) o trasera. */
    @Volatile private var frontal = true
    /** El destino de los fotogramas, para rehacer la captura al girar la cámara. */
    private var destino: ((ByteArray, Boolean, Int) -> Unit)? = null

    override val puedeCambiarCamara: Boolean get() = true
    private var dec = 0L

    private inner class Delegado(
        private val cod: Long,
        private val giro: Int,
        private val espejo: Boolean,
        private val alFotograma: (ByteArray, Boolean, Int) -> Unit,
    ) : NSObject(), AVCaptureVideoDataOutputSampleBufferDelegateProtocol {
        private var ultimo = 0.0
        private var n = 0
        private val nv12 = ByteArray(ANCHO * ALTO * 3 / 2)

        @ObjCSignatureOverride
        override fun captureOutput(output: AVCaptureOutput, didOutputSampleBuffer: CMSampleBufferRef?, fromConnection: AVCaptureConnection) {
            val ahora = NSDate().timeIntervalSince1970
            if (ahora - ultimo < 1.0 / FPS - 0.004) return
            ultimo = ahora
            val img = CMSampleBufferGetImageBuffer(didOutputSampleBuffer) ?: return
            runCatching {
                CVPixelBufferLockBaseAddress(img, kCVPixelBufferLock_ReadOnly)
                try {
                    aNv12(
                        CVPixelBufferGetWidth(img).toInt(), CVPixelBufferGetHeight(img).toInt(),
                        CVPixelBufferGetBaseAddressOfPlane(img, 0u)?.reinterpret<ByteVar>() ?: return,
                        CVPixelBufferGetBytesPerRowOfPlane(img, 0u).toInt(),
                        CVPixelBufferGetBaseAddressOfPlane(img, 1u)?.reinterpret<ByteVar>() ?: return,
                        CVPixelBufferGetBytesPerRowOfPlane(img, 1u).toInt(),
                    )
                } finally {
                    CVPixelBufferUnlockBaseAddress(img, kCVPixelBufferLock_ReadOnly)
                }
                val clave = forzarClave
                forzarClave = false
                H264Ios.codificar(cod, nv12, clave)?.let { r ->
                    if (r.size > 1) alFotograma(r.copyOfRange(1, r.size), r[0].toInt() != 0, giro)
                }
                // La imagen propia, a la mitad de ritmo: lo mismo que verá el otro y, con la delantera, en espejo, como un
                // espejo de verdad (y como Android). La misma cuenta que lo que se manda (O314).
                if (n++ % 2 == 0) _propia.value = imagen(OrientacionCamaraIos.propia(rgbaDeNv12(nv12), ANCHO, ALTO, delantera = espejo))
            }.onFailure { Registro.w(TAG, "Fotograma de la cámara", it) }
        }

        /** NV12 de la cámara (cualquier tamaño) → NV12 de 320×240: recorte central a 4:3 y muestreo. */
        private fun aNv12(w: Int, h: Int, y0: kotlinx.cinterop.CPointer<ByteVar>, pasoY: Int, uv0: kotlinx.cinterop.CPointer<ByteVar>, pasoUv: Int) {
            val (cw, ch) = if (w * 3 > h * 4) Pair(h * 4 / 3, h) else Pair(w, w * 3 / 4)
            val ox = (w - cw) / 2
            val oy = (h - ch) / 2
            for (y in 0 until ALTO) {
                val sy = oy + y * ch / ALTO
                for (x in 0 until ANCHO) nv12[y * ANCHO + x] = y0[sy * pasoY + ox + x * cw / ANCHO]
            }
            val base = ANCHO * ALTO
            for (y in 0 until ALTO / 2) {
                val sy = (oy / 2) + y * ch / ALTO
                for (x in 0 until ANCHO / 2) {
                    val sx = (ox / 2) + x * cw / ANCHO
                    nv12[base + y * ANCHO + 2 * x] = uv0[sy * pasoUv + 2 * sx]
                    nv12[base + y * ANCHO + 2 * x + 1] = uv0[sy * pasoUv + 2 * sx + 1]
                }
            }
        }
    }

    override fun empezarCamara(alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
        if (sesion != null) return
        check(AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo) == AVAuthorizationStatusAuthorized || pedirPermisoCamara()) { "sin permiso de cámara" }
        val posicion = if (frontal) AVCaptureDevicePositionFront else AVCaptureDevicePositionBack
        val dispositivo = AVCaptureDevice.defaultDeviceWithDeviceType(AVCaptureDeviceTypeBuiltInWideAngleCamera, AVMediaTypeVideo, posicion)
            ?: AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
            ?: error("sin cámara")
        val entrada = AVCaptureDeviceInput.deviceInputWithDevice(dispositivo, error = null) ?: error("la cámara no se abre")
        val cod = H264Ios.codificadorCrear(ANCHO, ALTO, FPS, 140_000)
        check(cod != 0L) { "sin codificador H.264" }
        val s = AVCaptureSession()
        val salida = AVCaptureVideoDataOutput()
        salida.videoSettings = mapOf<Any?, Any?>(kCVPixelBufferPixelFormatTypeKey to NSNumber(unsignedInt = kCVPixelFormatType_420YpCbCr8BiPlanarVideoRange))
        salida.alwaysDiscardsLateVideoFrames = true
        val delantera = dispositivo.position == AVCaptureDevicePositionFront
        val giro = OrientacionCamaraIos.giro(delantera)
        val d = Delegado(cod, giro, delantera, alFotograma)
        destino = alFotograma
        salida.setSampleBufferDelegate(d, queue = colaCamara)
        s.beginConfiguration()
        if (s.canSetSessionPreset(AVCaptureSessionPreset640x480)) s.sessionPreset = AVCaptureSessionPreset640x480
        if (s.canAddInput(entrada)) s.addInput(entrada)
        if (s.canAddOutput(salida)) s.addOutput(salida)
        s.commitConfiguration()
        delegado = d
        sesion = s
        forzarClave = true
        s.startRunning()
        codificador = cod
    }

    private var codificador = 0L

    /** El permiso, pedido y esperado (el gestor llama desde un hilo de fondo). */
    private fun pedirPermisoCamara(): Boolean {
        val semaforo = platform.darwin.dispatch_semaphore_create(0)
        var concedido = false
        AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { si: Boolean ->
            concedido = si
            platform.darwin.dispatch_semaphore_signal(semaforo)
        }
        platform.darwin.dispatch_semaphore_wait(semaforo, platform.darwin.dispatch_time(platform.darwin.DISPATCH_TIME_NOW, 60_000_000_000L))
        return concedido
    }

    override fun pedirClave() {
        forzarClave = true
    }

    override fun cambiarCamara() {
        val f = destino ?: return
        if (sesion == null) return
        frontal = !frontal
        pararCamara()
        // Si no hay la otra (o no se abre), se vuelve a la de antes.
        runCatching { empezarCamara(f) }.onFailure {
            Registro.w(TAG, "No hay otra cámara", it)
            frontal = !frontal
            runCatching { empezarCamara(f) }
        }
    }

    override fun pararCamara() {
        sesion?.stopRunning()
        sesion = null
        delegado = null
        if (codificador != 0L) H264Ios.cerrar(codificador)
        codificador = 0L
        _propia.value = null
    }

    override fun pintar(f: EncuadreVideo.Fotograma) {
        if (!vivo) return
        if (dec == 0L) {
            if (!f.clave) return
            dec = H264Ios.decodificadorCrear()
            if (dec == 0L) return
        }
        val r = H264Ios.decodificar(dec, f.datos) ?: return
        val w = ((r[0].toInt() and 0xff) shl 24) or ((r[1].toInt() and 0xff) shl 16) or ((r[2].toInt() and 0xff) shl 8) or (r[3].toInt() and 0xff)
        val h = ((r[4].toInt() and 0xff) shl 24) or ((r[5].toInt() and 0xff) shl 16) or ((r[6].toInt() and 0xff) shl 8) or (r[7].toInt() and 0xff)
        if (w <= 0 || h <= 0 || r.size < 8 + w * h * 4) return
        _remota.value = imagen(argbEnderezado(r, 8, w, h, f.giro))
    }

    override fun parar() {
        vivo = false
        pararCamara()
        if (dec != 0L) H264Ios.cerrar(dec)
        dec = 0L
        _remota.value = null
    }

    /** ARGB enderezado → imagen de Compose (Skia BGRA en memoria: el ARGB de un Int en little-endian). */
    private fun imagen(e: ImagenArgb): ImageBitmap {
        val bytes = ByteArray(e.ancho * e.alto * 4)
        for (i in e.argb.indices) {
            val c = e.argb[i]
            bytes[4 * i] = c.toByte()
            bytes[4 * i + 1] = (c shr 8).toByte()
            bytes[4 * i + 2] = (c shr 16).toByte()
            bytes[4 * i + 3] = (c ushr 24).toByte()
        }
        return Image.makeRaster(ImageInfo(e.ancho, e.alto, ColorType.BGRA_8888, ColorAlphaType.OPAQUE), bytes, e.ancho * 4).toComposeImageBitmap()
    }

    /** NV12 320×240 → RGBA, tal como lo da la cámara (para la imagen propia; el espejo lo pone [OrientacionCamaraIos]). */
    private fun rgbaDeNv12(nv12: ByteArray): ByteArray {
        val out = ByteArray(ANCHO * ALTO * 4)
        val base = ANCHO * ALTO
        for (y in 0 until ALTO) for (x in 0 until ANCHO) {
            val sx = x
            val yy = (nv12[y * ANCHO + sx].toInt() and 0xff) - 16
            val uv = base + (y / 2) * ANCHO + (sx and 1.inv())
            val u = (nv12[uv].toInt() and 0xff) - 128
            val v = (nv12[uv + 1].toInt() and 0xff) - 128
            val c = 1.164f * yy
            val o = (y * ANCHO + x) * 4
            out[o] = (c + 1.596f * v).toInt().coerceIn(0, 255).toByte()
            out[o + 1] = (c - 0.392f * u - 0.813f * v).toInt().coerceIn(0, 255).toByte()
            out[o + 2] = (c + 2.017f * u).toInt().coerceIn(0, 255).toByte()
            out[o + 3] = 255.toByte()
        }
        return out
    }
}
