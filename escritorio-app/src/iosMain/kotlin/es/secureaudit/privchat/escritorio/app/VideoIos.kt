@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.leerBytes
import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.privchat.escritorio.aByteArray
import es.secureaudit.privchat.escritorio.aNSData
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_cambiar_camara
import es.secureaudit.privchat.escritorio.app.recursos.ic_cerrar
import es.secureaudit.privchat.escritorio.app.recursos.video_failed
import es.secureaudit.privchat.escritorio.app.recursos.video_hint
import es.secureaudit.privchat.escritorio.app.recursos.historias_grabar_pista
import es.secureaudit.privchat.escritorio.app.recursos.video_no_permission
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.skia.Image
import platform.AVFoundation.defaultDeviceWithDeviceType
import platform.AVFoundation.play
import platform.AVFoundation.resourceLoader
import platform.AVFoundation.AVAssetExportPresetPassthrough
import platform.AVFoundation.AVAssetExportSession
import platform.AVFoundation.AVAssetExportSessionStatusCompleted
import platform.AVFoundation.AVAssetImageGenerator
import platform.AVFoundation.AVAssetResourceLoader
import platform.AVFoundation.AVAssetResourceLoaderDelegateProtocol
import platform.AVFoundation.AVAssetResourceLoadingRequest
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureDevicePositionBack
import platform.AVFoundation.AVCaptureDevicePositionFront
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInWideAngleCamera
import platform.AVFoundation.AVCaptureFileOutput
import platform.AVFoundation.AVCaptureFileOutputRecordingDelegateProtocol
import platform.AVFoundation.AVCaptureInput
import platform.AVFoundation.AVCaptureMovieFileOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPreset640x480
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVFileTypeMPEG4
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeAudio
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.AVKit.AVPlayerViewController
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

private const val TAG = "VideoIos"

private fun enPrincipal(bloque: () -> Unit) = dispatch_async(dispatch_get_main_queue()) { bloque() }

private fun azar(): String = CryptoPrimitives.randomBytes(6).joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

// ---------------- «Foto de la galeria»: el selector del sistema ----------------

/** El delegado del selector; UIKit lo guarda debil, asi que se sostiene desde [SelectorFotos]. */
private class DelegadoFotos(private val fin: (ByteArray?) -> Unit) : NSObject(), PHPickerViewControllerDelegateProtocol {
    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val resultado = didFinishPicking.firstOrNull() as? PHPickerResult ?: return fin(null)
        resultado.itemProvider.loadDataRepresentationForTypeIdentifier("public.image") { datos, _ ->
            fin(datos?.aByteArray())
        }
    }
}

/**
 * El selector de fotos de iOS (`PHPickerViewController`): corre fuera de la
 * app y no pide permiso a la fototeca; la app solo recibe la foto elegida.
 * Los bytes van a `Imagenes`, que los limpia de metadatos antes de enviar.
 */
/**
 * Varias fotos de una vez (§18.3, O103): carga cada resultado del selector y,
 * cuando han vuelto todos, entrega los que se pudieron leer en su orden.
 */
private class DelegadoVariasFotos(private val fin: (List<ByteArray>) -> Unit) : NSObject(), PHPickerViewControllerDelegateProtocol {
    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val resultados = didFinishPicking.mapNotNull { it as? PHPickerResult }
        if (resultados.isEmpty()) return fin(emptyList())
        val datos = arrayOfNulls<ByteArray>(resultados.size)
        val quedan = kotlin.concurrent.AtomicInt(resultados.size)
        resultados.forEachIndexed { i, resultado ->
            resultado.itemProvider.loadDataRepresentationForTypeIdentifier("public.image") { d, _ ->
                datos[i] = d?.aByteArray()
                if (quedan.decrementAndGet() == 0) fin(datos.filterNotNull())
            }
        }
    }
}

actual object SelectorFotos {
    private var delegado: DelegadoFotos? = null
    private var delegadoVarias: DelegadoVariasFotos? = null

    actual fun elegirVarias(titulo: String, tope: Int, alElegir: (List<ByteArray>) -> Unit) {
        val delante = controladorDelante() ?: return alElegir(emptyList())
        val configuracion = PHPickerConfiguration()
        configuracion.filter = PHPickerFilter.imagesFilter
        configuracion.selectionLimit = tope.toLong()
        val selector = PHPickerViewController(configuration = configuracion)
        val d = DelegadoVariasFotos { lista ->
            enPrincipal {
                delegadoVarias = null
                alElegir(lista)
            }
        }
        delegadoVarias = d
        selector.delegate = d
        delante.presentViewController(selector, animated = true, completion = null)
    }

    actual fun elegir(titulo: String, alElegir: (ByteArray?) -> Unit) {
        val delante = controladorDelante() ?: return alElegir(null)
        val configuracion = PHPickerConfiguration()
        configuracion.filter = PHPickerFilter.imagesFilter
        configuracion.selectionLimit = 1
        val selector = PHPickerViewController(configuration = configuracion)
        val d = DelegadoFotos { bytes ->
            enPrincipal {
                delegado = null
                alElegir(bytes)
            }
        }
        delegado = d
        selector.delegate = d
        delante.presentViewController(selector, animated = true, completion = null)
    }
}

// ---------------- Reproducir desde memoria ----------------

private fun tipoDeVideo(nombre: String): String = when (nombre.substringAfterLast('.', "").lowercase()) {
    "mov" -> "com.apple.quicktime-movie"
    "3gp" -> "public.3gpp"
    else -> "public.mpeg-4"
}

/**
 * Sirve el video a AVFoundation desde un ByteArray, trozo a trozo, con un
 * esquema de URL propio: el video descifrado nunca pisa el disco (lo mismo que
 * `MediaDataSource` en Android).
 */
internal class CargadorMemoria(private val datos: ByteArray, private val tipo: String) : NSObject(), AVAssetResourceLoaderDelegateProtocol {
    override fun resourceLoader(
        resourceLoader: AVAssetResourceLoader,
        shouldWaitForLoadingOfRequestedResource: AVAssetResourceLoadingRequest,
    ): Boolean {
        val peticion = shouldWaitForLoadingOfRequestedResource
        peticion.contentInformationRequest?.let {
            it.contentType = tipo
            it.contentLength = datos.size.toLong()
            it.byteRangeAccessSupported = true
        }
        peticion.dataRequest?.let { d ->
            val desde = d.currentOffset.coerceIn(0L, datos.size.toLong()).toInt()
            val hasta = if (d.requestsAllDataToEndOfResource) {
                datos.size
            } else {
                (d.requestedOffset + d.requestedLength).coerceAtMost(datos.size.toLong()).toInt()
            }
            if (desde < hasta) d.respondWithData(datos.copyOfRange(desde, hasta).aNSData())
        }
        peticion.finishLoading()
        return true
    }
}

private val colaCargador = dispatch_queue_create("es.secureaudit.privchat.video", null)

internal fun activoEnMemoria(bytes: ByteArray, nombre: String): Pair<AVURLAsset, CargadorMemoria>? {
    val url = NSURL.URLWithString("privchat-memoria://video/${azar()}.${nombre.substringAfterLast('.', "mp4")}") ?: return null
    val cargador = CargadorMemoria(bytes, tipoDeVideo(nombre))
    val activo = AVURLAsset(uRL = url, options = null)
    activo.resourceLoader.setDelegate(cargador, queue = colaCargador)
    return activo to cargador
}

actual val reproducirVideoDisponible: Boolean = true

/** El que suena ahora: el cargador tiene que vivir mientras el reproductor pide datos. */
private var cargadorVivo: CargadorMemoria? = null

actual fun reproducirVideo(bytes: ByteArray, nombre: String): Boolean {
    val delante = controladorDelante() ?: return false
    val (activo, cargador) = activoEnMemoria(bytes, nombre) ?: return false
    cargadorVivo = cargador
    val jugador = AVPlayer(playerItem = AVPlayerItem(asset = activo))
    val pantalla = AVPlayerViewController()
    pantalla.player = jugador
    sesionParaReproducir()
    delante.presentViewController(pantalla, animated = true) { jugador.play() }
    return true
}

/** Los cargadores de una secuencia: viven mientras el reproductor pide datos. */
private var cargadoresVivos: List<CargadorMemoria> = emptyList()

/** Historias (2.9.0): los clips seguidos con un AVQueuePlayer, en el mismo controlador que un video. */
actual fun reproducirSecuencia(clips: List<Pair<ByteArray, String>>): Boolean {
    if (clips.isEmpty()) return false
    val delante = controladorDelante() ?: return false
    val activos = clips.mapNotNull { (bytes, nombre) -> activoEnMemoria(bytes, nombre) }
    if (activos.isEmpty()) return false
    cargadoresVivos = activos.map { it.second }
    val jugador = platform.AVFoundation.AVQueuePlayer(items = activos.map { AVPlayerItem(asset = it.first) })
    val pantalla = AVPlayerViewController()
    pantalla.player = jugador
    sesionParaReproducir()
    delante.presentViewController(pantalla, animated = true) { jugador.play() }
    return true
}

actual fun fotogramaDeVideo(bytes: ByteArray, nombre: String): ImageBitmap? = runCatching {
    val (activo, cargador) = activoEnMemoria(bytes, nombre) ?: return@runCatching null
    val generador = AVAssetImageGenerator(asset = activo)
    generador.appliesPreferredTrackTransform = true
    generador.maximumSize = CGSizeMake(480.0, 480.0)
    val cg = generador.copyCGImageAtTime(CMTimeMake(0, 1), actualTime = null, error = null) ?: return@runCatching null
    val jpeg = try {
        UIImageJPEGRepresentation(UIImage.imageWithCGImage(cg), 0.85)
    } finally {
        CGImageRelease(cg)
    }
    // El cargador tiene que seguir vivo hasta aqui: es quien sirve los bytes.
    cargador.hash
    jpeg?.let { Image.makeFromEncoded(it.aByteArray()).toComposeImageBitmap() }
}.getOrNull()

// ---------------- Grabar un videomensaje ----------------

actual val grabarVideoDisponible: Boolean = true

private suspend fun permisoDe(tipo: String?): Boolean =
    when (AVCaptureDevice.authorizationStatusForMediaType(tipo)) {
        AVAuthorizationStatusAuthorized -> true
        AVAuthorizationStatusNotDetermined -> suspendCoroutine { c -> AVCaptureDevice.requestAccessForMediaType(tipo) { c.resume(it) } }
        else -> false
    }

/** Recibe el fin de la grabacion; AVFoundation lo guarda debil. */
private class DelegadoGrabacion(private val fin: (NSURL?) -> Unit) : NSObject(), AVCaptureFileOutputRecordingDelegateProtocol {
    override fun captureOutput(
        output: AVCaptureFileOutput,
        didFinishRecordingToOutputFileAtURL: NSURL,
        fromConnections: List<*>,
        error: NSError?,
    ) {
        // Al llegar al tope de duracion o de tamano, AVFoundation avisa con un
        // «error» pero el fichero es valido: se mira que exista y no este vacio.
        if (error != null) Registro.i(TAG, "Grabacion terminada con aviso: ${error.localizedDescription}")
        fin(didFinishRecordingToOutputFileAtURL)
    }
}

/** La vista del visor: la capa de previsualizacion sigue el tamano de la vista. */
private class VistaVideo(sesion: AVCaptureSession) : UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) {
    private val capa = AVCaptureVideoPreviewLayer(session = sesion).also {
        it.videoGravity = AVLayerVideoGravityResizeAspectFill
        layer.addSublayer(it)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        capa.frame = bounds
    }
}

/**
 * La camara grabando: entrada de video (trasera o frontal) y de audio,
 * `AVCaptureMovieFileOutput` con los topes de Android (un minuto, 7,5 MB).
 * iOS no tiene el `memfd` de Android: el clip va a un temporal protegido
 * (`NSFileProtectionComplete`), se pasa a MP4 sin recodificar y se borra en
 * cuanto se han leido los bytes. Vive segundos.
 */
private class GrabadorVideo {
    /** El tope de bytes vigente: el del videomensaje o el de una historia. */
    var limiteBytes: Long = VIDEO_LIMITE_BYTES
    val sesion = AVCaptureSession()
    private val salida = AVCaptureMovieFileOutput()
    private val cola = dispatch_queue_create("es.secureaudit.privchat.grabar", null)
    private var delegado: DelegadoGrabacion? = null
    private val carpeta: String = run {
        val dir = NSTemporaryDirectory().trimEnd('/') + "/privchat-video"
        val f = Fichero(dir)
        if (!f.exists()) {
            f.mkdirs()
            NSFileManager.defaultManager.setAttributes(mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionComplete), ofItemAtPath = dir, error = null)
        }
        dir
    }

    fun preparar(frontal: Boolean, limiteMs: Long = VIDEO_LIMITE_MS, limiteBytes: Long = VIDEO_LIMITE_BYTES): Boolean = runCatching {
        this.limiteBytes = limiteBytes
        sesion.beginConfiguration()
        try {
            sesion.inputs.filterIsInstance<AVCaptureInput>().forEach { sesion.removeInput(it) }
            if (sesion.canSetSessionPreset(AVCaptureSessionPreset640x480)) sesion.sessionPreset = AVCaptureSessionPreset640x480
            val camara = AVCaptureDevice.defaultDeviceWithDeviceType(
                AVCaptureDeviceTypeBuiltInWideAngleCamera,
                mediaType = AVMediaTypeVideo,
                position = if (frontal) AVCaptureDevicePositionFront else AVCaptureDevicePositionBack,
            ) ?: return@runCatching false
            val entradaVideo = AVCaptureDeviceInput.deviceInputWithDevice(camara, error = null) ?: return@runCatching false
            if (!sesion.canAddInput(entradaVideo)) return@runCatching false
            sesion.addInput(entradaVideo)
            AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeAudio)?.let { micro ->
                AVCaptureDeviceInput.deviceInputWithDevice(micro, error = null)?.let { if (sesion.canAddInput(it)) sesion.addInput(it) }
            }
            if (sesion.outputs.isEmpty()) {
                if (!sesion.canAddOutput(salida)) return@runCatching false
                sesion.addOutput(salida)
            }
            salida.maxRecordedDuration = CMTimeMake(limiteMs / 1000, 1)
            // Algo de margen: pasar a MP4 anade unos pocos KB de cabeceras. Con
            // los topes de una historia (1 MB) el margen es proporcional.
            salida.maxRecordedFileSize = limiteBytes - minOf(200_000L, limiteBytes / 5)
            true
        } finally {
            sesion.commitConfiguration()
        }
    }.onFailure { Registro.w(TAG, "No se pudo preparar la camara", it) }.getOrDefault(false)

    fun arrancar() = dispatch_async(cola) { if (!sesion.running) sesion.startRunning() }

    fun parar() = dispatch_async(cola) { if (sesion.running) sesion.stopRunning() }

    fun grabando(): Boolean = salida.recording

    fun segundos(): Int = salida.recordedDuration.useContentsSegundos()

    fun vista(): UIView = VistaVideo(sesion)

    /** Empieza; al terminar (por [detener] o por un tope) [fin] recibe el MP4, o null. */
    fun empezar(fin: (ByteArray?) -> Unit) {
        val mov = "$carpeta/${azar()}.mov"
        val d = DelegadoGrabacion { url ->
            delegado = null
            aMp4(url?.path ?: mov, fin)
        }
        delegado = d
        salida.startRecordingToOutputFileURL(NSURL.fileURLWithPath(mov), recordingDelegate = d)
    }

    fun detener() {
        if (salida.recording) salida.stopRecording()
    }

    /** El .mov de la camara a .mp4 sin recodificar (el contenedor que reproduce Android); los dos ficheros se borran. */
    private fun aMp4(mov: String, fin: (ByteArray?) -> Unit) {
        val origen = Fichero(mov)
        if (!origen.exists() || origen.length() == 0L) {
            origen.delete()
            return fin(null)
        }
        val mp4 = "$carpeta/${azar()}.mp4"
        val sesionExport = AVAssetExportSession(asset = AVURLAsset(uRL = NSURL.fileURLWithPath(mov), options = null), presetName = AVAssetExportPresetPassthrough)
        if (sesionExport == null) {
            origen.delete()
            return fin(null)
        }
        sesionExport.outputURL = NSURL.fileURLWithPath(mp4)
        sesionExport.outputFileType = AVFileTypeMPEG4
        sesionExport.shouldOptimizeForNetworkUse = true
        sesionExport.exportAsynchronouslyWithCompletionHandler {
            val bytes = runCatching {
                if (sesionExport.status == AVAssetExportSessionStatusCompleted) Fichero(mp4).leerBytes() else null
            }.getOrNull()
            origen.delete()
            Fichero(mp4).delete()
            // Con el tope de una historia no hay holgura: el clip tiene que caber en un fragmento.
            val holgura = if (limiteBytes < VIDEO_LIMITE_BYTES) 0L else 400_000L
            fin(bytes?.takeIf { it.isNotEmpty() && it.size <= limiteBytes + holgura })
        }
    }
}

private fun kotlinx.cinterop.CValue<platform.CoreMedia.CMTime>.useContentsSegundos(): Int =
    platform.CoreMedia.CMTimeGetSeconds(this).takeIf { !it.isNaN() }?.toInt() ?: 0

/** Grabar un videomensaje a pantalla completa, como `GrabarVideoScreen` de Android. */
@Composable
actual fun PantallaGrabarVideo(
    alVideo: (ByteArray) -> Unit,
    alCancelar: () -> Unit,
    limiteMs: Long,
    limiteBytes: Long,
    frontalInicial: Boolean,
) {
    var permiso by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) { permiso = permisoDe(AVMediaTypeVideo) && permisoDe(AVMediaTypeAudio) }
    val grabador = remember { GrabadorVideo() }
    var frontal by remember { mutableStateOf(frontalInicial) }
    var grabando by remember { mutableStateOf(false) }
    var procesando by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf(false) }
    var segundos by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose {
            grabador.detener()
            grabador.parar()
        }
    }
    LaunchedEffect(permiso, frontal) {
        if (permiso != true) return@LaunchedEffect
        if (grabador.preparar(frontal, limiteMs, limiteBytes)) grabador.arrancar() else fallo = true
    }
    LaunchedEffect(grabando) {
        while (grabando) {
            segundos = grabador.segundos()
            delay(200)
        }
    }

    Dialog(onDismissRequest = { if (!grabando && !procesando) alCancelar() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (permiso == true && !fallo) {
                UIKitView(factory = { grabador.vista() }, modifier = Modifier.fillMaxSize())
            }
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = !procesando, onClick = {
                    grabador.detener()
                    alCancelar()
                }) { IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.cerrar), color = Color.White) }
                Spacer(Modifier.weight(1f))
                if (grabando) Text(tiempo(segundos * 1000), color = Color.White, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                IconButton(enabled = !grabando && !procesando, onClick = { frontal = !frontal }) {
                    IconoPc(Res.drawable.ic_cambiar_camara, stringResource(Res.string.cerrar), color = Color.White)
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val aviso = when {
                    permiso == false -> stringResource(Res.string.video_no_permission)
                    fallo -> stringResource(Res.string.video_failed)
                    !grabando && !procesando -> stringResource(if (limiteMs < VIDEO_LIMITE_MS) Res.string.historias_grabar_pista else Res.string.video_hint)
                    else -> null
                }
                if (aviso != null) {
                    Text(
                        aviso,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                    )
                }
                if (procesando) {
                    CircularProgressIndicator(color = Color.White)
                } else if (permiso == true && !fallo) {
                    // El boton de grabar: circulo rojo; mientras graba, un cuadrado de parar.
                    Box(
                        Modifier.size(76.dp).clip(CircleShape).border(4.dp, Color.White, CircleShape)
                            .clickable {
                                if (grabando) {
                                    grabando = false
                                    procesando = true
                                    grabador.detener()
                                } else {
                                    grabando = true
                                    segundos = 0
                                    grabador.empezar { bytes ->
                                        enPrincipal {
                                            grabando = false
                                            procesando = false
                                            if (bytes != null) alVideo(bytes) else fallo = true
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(if (grabando) 28.dp else 58.dp)
                                .clip(if (grabando) RoundedCornerShape(6.dp) else CircleShape)
                                .background(Color(0xFFE53935)),
                        )
                    }
                }
            }
        }
    }
}
