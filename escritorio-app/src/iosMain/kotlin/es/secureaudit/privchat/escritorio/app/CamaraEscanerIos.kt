@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.escaner.Cuadrilatero
import es.secureaudit.p2pmsg.escaner.Punto
import es.secureaudit.privchat.escritorio.aByteArray
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.useContents
import platform.AVFoundation.*
import platform.CoreGraphics.CGRectMake
import platform.CoreImage.CIImage
import platform.CoreImage.kCIImageApplyOrientationProperty
import platform.CoreMedia.CMSampleBufferGetImageBuffer
import platform.CoreMedia.CMSampleBufferRef
import platform.CoreVideo.CVPixelBufferGetHeight
import platform.CoreVideo.CVPixelBufferGetWidth
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.NSNumber
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.Vision.VNDetectRectanglesRequest
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNRectangleObservation
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create
import kotlin.concurrent.Volatile
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/*
 * La cámara del escáner de documentos en el iPhone, como la de Android
 * (`EscanerScreen.kt`, decisión del usuario del 13-11, O65); la pantalla con
 * sus controles es la común (`Escaner.kt`), esto es solo la cámara de verdad:
 *
 *  - AVFoundation: la cámara trasera con la vista previa encajada sin
 *    recortar (el `FIT_CENTER` de Android), una salida de foto a la máxima
 *    calidad del preset «foto» y una salida de vídeo para analizar.
 *  - Vision (`VNDetectRectanglesRequest`): la hoja en la vista previa unas
 *    cinco veces por segundo (lo que en Android hace `Bordes` sobre la luma)
 *    y otra vez sobre la foto entera al disparar. Trabaja en el teléfono; no
 *    sale nada a la red.
 *  - La linterna, con `torchMode`.
 *
 * El enderezado no es `CIPerspectiveCorrection`: es el `Perspectiva` común,
 * el mismo que Android y el PC, para que una página salga igual en las tres.
 *
 * Es otra sesión de captura que la de `CamaraIos.kt` (el QR y la foto), a
 * propósito: aquella no tiene salida de vídeo y no se toca. Las reglas son
 * las mismas: se abre al aparecer y se para al irse, sin excepción.
 */

private const val TAG = "CamaraEscanerIos"

/** Cada cuánto se analiza un fotograma de la vista previa (unos 5 por segundo, como Android). */
private const val ANALISIS_CADA_S = 0.2

/** La hoja tiene que ocupar al menos esto de la imagen (lo mismo que `Bordes`). */
private const val AREA_MINIMA = 0.20

private fun alPrincipal(bloque: () -> Unit) = dispatch_async(dispatch_get_main_queue()) { bloque() }

private fun alFondo(bloque: () -> Unit) =
    dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) { bloque() }

/** La cámara trasera (la gran angular de siempre), o la que haya. */
internal fun camaraTraseraEscaner(): AVCaptureDevice? =
    AVCaptureDevice.defaultDeviceWithDeviceType(AVCaptureDeviceTypeBuiltInWideAngleCamera, AVMediaTypeVideo, AVCaptureDevicePositionBack)
        ?: AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)

/** true con permiso; false si el usuario lo negó o el sistema lo restringe. Pide el permiso la primera vez. */
private suspend fun permisoCamaraEscaner(): Boolean =
    when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
        AVAuthorizationStatusAuthorized -> true
        AVAuthorizationStatusNotDetermined -> suspendCoroutine { c ->
            AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { concedido -> c.resume(concedido) }
        }
        else -> false
    }

// ---------------------------------------------------------------- Vision

/** La petición de rectángulos: una sola hoja, de proporciones de papel y no muy torcida. */
private fun peticionHoja(): VNDetectRectanglesRequest = VNDetectRectanglesRequest().apply {
    minimumAspectRatio = 0.3f
    maximumAspectRatio = 1.0f
    minimumSize = 0.3f
    quadratureTolerance = 25f
    minimumConfidence = 0.6f
    maximumObservations = 1uL
}

/**
 * La hoja que Vision ve en la imagen del [manejador], en coordenadas
 * normalizadas con el origen arriba a la izquierda (Vision lo pone abajo) y
 * ordenada como pide `Cuadrilatero`; null si no hay una que valga.
 */
private fun hojaCon(manejador: VNImageRequestHandler): Cuadrilatero? {
    val peticion = peticionHoja()
    if (!manejador.performRequests(listOf(peticion), null)) return null
    val o = peticion.results
        ?.filterIsInstance<VNRectangleObservation>()
        ?.maxByOrNull { it.confidence }
        ?: return null
    val puntos = listOf(o.topLeft, o.topRight, o.bottomRight, o.bottomLeft).map { p ->
        p.useContents { Punto(x.coerceIn(0.0, 1.0), (1.0 - y).coerceIn(0.0, 1.0)) }
    }
    val q = Cuadrilatero.ordenar(puntos)
    return if (q.convexo() && q.area() >= AREA_MINIMA) q else null
}

/**
 * La hoja en la foto entera. La foto lleva su orientación en los metadatos;
 * con `kCIImageApplyOrientationProperty` Vision la ve derecha, igual que la
 * descodifica `CodecEscaner` (UIImage), así que las coordenadas casan.
 */
private fun hojaEnFoto(datos: NSData): Cuadrilatero? {
    val imagen = CIImage.imageWithData(datos, mapOf<Any?, Any?>(kCIImageApplyOrientationProperty to NSNumber(bool = true)))
        ?: return null
    // Vision declara CIImage por adelantado (objcnames): es el mismo objeto de CoreImage.
    @Suppress("CAST_NEVER_SUCCEEDS")
    val paraVision = imagen as objcnames.classes.CIImage
    return hojaCon(VNImageRequestHandler(cIImage = paraVision, options = mapOf<Any?, Any?>()))
}

// ------------------------------------------------------------- delegados

/** Analiza la vista previa: un fotograma cada [ANALISIS_CADA_S], en la cola de análisis. */
private class DelegadoVideoEscaner(private val alHoja: (Cuadrilatero?, Float) -> Unit) :
    NSObject(), AVCaptureVideoDataOutputSampleBufferDelegateProtocol {
    private var ultimo = 0.0

    @ObjCSignatureOverride
    override fun captureOutput(output: AVCaptureOutput, didOutputSampleBuffer: CMSampleBufferRef?, fromConnection: AVCaptureConnection) {
        val ahora = NSDate().timeIntervalSince1970
        if (ahora - ultimo < ANALISIS_CADA_S) return
        ultimo = ahora
        val img = CMSampleBufferGetImageBuffer(didOutputSampleBuffer) ?: return
        val w = CVPixelBufferGetWidth(img).toDouble()
        val h = CVPixelBufferGetHeight(img).toDouble()
        if (w <= 0.0 || h <= 0.0) return
        val hoja = runCatching { autoreleasepool { hojaCon(VNImageRequestHandler(img, mapOf<Any?, Any?>())) } }
            .onFailure { Registro.w(TAG, "Análisis de la vista previa", it) }
            .getOrNull()
        // El sensor da la imagen tumbada; con el teléfono en vertical (la app
        // solo va en vertical) se ve con un cuarto de vuelta a la derecha,
        // como el `rotationDegrees` 90 de la trasera en Android.
        alHoja(hoja?.giradoUnCuarto(), (h / w).toFloat())
    }
}

/** Recibe la foto ya procesada por el sistema (JPEG con sus metadatos; el PDF se codifica desde los píxeles). */
private class DelegadoFotoEscaner(private val alTener: (NSData?) -> Unit) : NSObject(), AVCapturePhotoCaptureDelegateProtocol {
    override fun captureOutput(output: AVCapturePhotoOutput, didFinishProcessingPhoto: AVCapturePhoto, error: NSError?) {
        if (error != null) Registro.w(TAG, "La foto no salió: ${error.localizedDescription}")
        alTener(didFinishProcessingPhoto.fileDataRepresentation())
    }
}

/** La vista previa: encajada sin recortar y con fondo negro mientras la cámara arranca, como Android. */
private class VistaPreviaEscaner(sesion: AVCaptureSession) : UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) {
    private val capa = AVCaptureVideoPreviewLayer(session = sesion).also {
        it.videoGravity = AVLayerVideoGravityResizeAspect
        layer.addSublayer(it)
    }

    init {
        backgroundColor = UIColor.blackColor
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        capa.frame = bounds
    }
}

// ------------------------------------------------------------- la sesión

/**
 * La sesión de captura del escáner: cámara trasera, foto y vídeo para
 * analizar. `startRunning` bloquea, así que arranca y para en una cola
 * propia; lo que llega a la pantalla, siempre por la principal.
 */
private class SesionEscaner(private val alFotograma: (Cuadrilatero?, Float) -> Unit) : MandoCamaraEscaner {
    private val sesion = AVCaptureSession()
    private val salidaFoto = AVCapturePhotoOutput()
    private val salidaVideo = AVCaptureVideoDataOutput()
    private val cola = dispatch_queue_create("es.secureaudit.privchat.escaner", null)
    private val colaAnalisis = dispatch_queue_create("es.secureaudit.privchat.escaner.analisis", null)
    private var dispositivo: AVCaptureDevice? = null

    // Los delegados se guardan débiles en AVFoundation: se sostienen aquí.
    private var delegadoVideo: DelegadoVideoEscaner? = null
    private var delegadoFoto: DelegadoFotoEscaner? = null

    /** Falso al irse la pantalla: lo que llegue después ya no se entrega. */
    @Volatile private var activa = true

    /** false si no hay cámara o no se puede usar. */
    fun preparar(): Boolean {
        val d = camaraTraseraEscaner() ?: return false
        val entrada = AVCaptureDeviceInput.deviceInputWithDevice(d, error = null) ?: return false
        dispositivo = d
        enfocarDeContinuo(d)
        sesion.beginConfiguration()
        try {
            if (sesion.canSetSessionPreset(AVCaptureSessionPresetPhoto)) sesion.sessionPreset = AVCaptureSessionPresetPhoto
            if (!sesion.canAddInput(entrada)) return false
            sesion.addInput(entrada)
            if (!sesion.canAddOutput(salidaFoto)) return false
            sesion.addOutput(salidaFoto)
            // La foto, en vertical (la app solo va así): la orientación viaja
            // en los metadatos y la aplican el códec y Vision.
            salidaFoto.connectionWithMediaType(AVMediaTypeVideo)?.videoOrientation = AVCaptureVideoOrientationPortrait
            // Sin análisis todavía se puede disparar a mano: no es motivo para fallar.
            if (sesion.canAddOutput(salidaVideo)) {
                salidaVideo.alwaysDiscardsLateVideoFrames = true
                val dv = DelegadoVideoEscaner { q, a -> alPrincipal { if (activa) alFotograma(q, a) } }
                delegadoVideo = dv
                salidaVideo.setSampleBufferDelegate(dv, queue = colaAnalisis)
                sesion.addOutput(salidaVideo)
            } else {
                Registro.w(TAG, "Sin salida de vídeo: no habrá detección en vivo")
            }
            return true
        } finally {
            sesion.commitConfiguration()
        }
    }

    /** Enfoque continuo si la cámara lo tiene: el papel se acerca y se aleja. */
    private fun enfocarDeContinuo(d: AVCaptureDevice) {
        if (!d.isFocusModeSupported(AVCaptureFocusModeContinuousAutoFocus)) return
        if (d.lockForConfiguration(null)) {
            d.focusMode = AVCaptureFocusModeContinuousAutoFocus
            d.unlockForConfiguration()
        }
    }

    fun arrancar() {
        dispatch_async(cola) { if (!sesion.running) sesion.startRunning() }
    }

    fun parar() {
        activa = false
        // Parar la sesión apaga también la linterna.
        dispatch_async(cola) { if (sesion.running) sesion.stopRunning() }
    }

    fun vista(): UIView = VistaPreviaEscaner(sesion)

    override val hayLinterna: Boolean
        get() = dispositivo?.let { it.hasTorch && it.isTorchModeSupported(AVCaptureTorchModeOn) } == true

    override fun linterna(encendida: Boolean) {
        val d = dispositivo ?: return
        if (!d.hasTorch) return
        if (d.lockForConfiguration(null)) {
            d.torchMode = if (encendida) AVCaptureTorchModeOn else AVCaptureTorchModeOff
            d.unlockForConfiguration()
        }
    }

    override fun disparar(alTener: (jpeg: ByteArray?, hoja: Cuadrilatero?) -> Unit) {
        // Sin sesión en marcha AVFoundation lanza una excepción de Objective-C
        // (que no se puede atrapar desde Kotlin): mejor no pedirlo.
        if (!sesion.running || salidaFoto.connectionWithMediaType(AVMediaTypeVideo) == null) return alTener(null, null)
        val ajustes = AVCapturePhotoSettings.photoSettingsWithFormat(mapOf<Any?, Any?>(AVVideoCodecKey to AVVideoCodecTypeJPEG))
        val d = DelegadoFotoEscaner { datos ->
            // Los bytes y la hoja, fuera del hilo que pinta: Vision sobre 12 Mpx lleva su rato.
            alFondo {
                val bytes = datos?.aByteArray()
                val hoja = if (datos == null) null else runCatching { autoreleasepool { hojaEnFoto(datos) } }.getOrNull()
                alPrincipal {
                    delegadoFoto = null
                    // Si se salió de la cámara mientras tanto, la foto ya no se quiere.
                    if (activa) alTener(bytes, hoja)
                }
            }
        }
        delegadoFoto = d
        salidaFoto.capturePhotoWithSettings(ajustes, delegate = d)
    }
}

// ------------------------------------------------------------- en Compose

@Composable
internal actual fun VistaCamaraEscaner(
    modifier: Modifier,
    alEstado: (EstadoCamaraEscaner, MandoCamaraEscaner?) -> Unit,
    alFotograma: (hoja: Cuadrilatero?, aspecto: Float) -> Unit,
) {
    val estado by rememberUpdatedState(alEstado)
    val fotograma by rememberUpdatedState(alFotograma)
    var permiso by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        val si = permisoCamaraEscaner()
        if (!si) estado(EstadoCamaraEscaner.SIN_PERMISO, null)
        permiso = si
    }
    if (permiso == true) {
        val camara = remember { SesionEscaner { q, a -> fotograma(q, a) } }
        DisposableEffect(camara) {
            if (camara.preparar()) {
                camara.arrancar()
                estado(EstadoCamaraEscaner.LISTA, camara)
            } else {
                estado(EstadoCamaraEscaner.FALLO, null)
            }
            onDispose { camara.parar() }
        }
        UIKitView(factory = { camara.vista() }, modifier = modifier)
    }
}
