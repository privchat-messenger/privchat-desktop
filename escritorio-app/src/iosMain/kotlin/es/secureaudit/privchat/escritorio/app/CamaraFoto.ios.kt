@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.aByteArray
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.hacer_foto
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_permiso
import es.secureaudit.privchat.escritorio.app.recursos.qr_sin_camara_telefono
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCapturePhoto
import platform.AVFoundation.AVCapturePhotoCaptureDelegateProtocol
import platform.AVFoundation.AVCapturePhotoOutput
import platform.AVFoundation.AVCapturePhotoSettings
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPresetPhoto
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVVideoCodecKey
import platform.AVFoundation.AVVideoCodecTypeJPEG
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.fileDataRepresentation
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSError
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_queue_create

/*
 * La camara del iPhone para [DialogoCamaraFoto] (O74): hacer una foto y
 * **devolverla**, sin mandarla a ningun chat. Es la misma sesion de
 * AVFoundation que `DialogoCamara` (CamaraIos.kt), solo con salida de foto.
 *
 * Esta copiada y no reutilizada porque las piezas de CamaraIos.kt
 * (`CamaraIos`, `Visor`, `permisoDeCamara`) son `private` de aquel fichero y
 * el encargo era no tocarlo. Si se pasan a `internal`, esto se queda en el
 * composable de abajo.
 *
 * Las reglas de siempre: la camara se abre al entrar aqui y se para al
 * disparar o al salir, sin excepcion; y la foto pasa por [Imagenes]
 * (`procesarParaEnvio`), que la endereza y la vuelve a codificar sin ningun
 * metadato (aparato, fecha, coordenadas), antes de salir de aqui.
 */

private const val TAG_FOTO = "CamaraFotoIos"

/** true con permiso; false si se nego o el sistema lo restringe. Pide el permiso la primera vez. */
private suspend fun permisoCamaraFoto(): Boolean =
    when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
        AVAuthorizationStatusAuthorized -> true
        AVAuthorizationStatusNotDetermined -> suspendCoroutine { c ->
            AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { concedido -> c.resume(concedido) }
        }
        else -> false
    }

/** Recibe la foto ya procesada por el sistema (JPEG con sus metadatos, que [Imagenes] quitara). */
private class DelegadoFotoTomada(private val alTener: (ByteArray?) -> Unit) : NSObject(), AVCapturePhotoCaptureDelegateProtocol {
    override fun captureOutput(output: AVCapturePhotoOutput, didFinishProcessingPhoto: AVCapturePhoto, error: NSError?) {
        if (error != null) Registro.w(TAG_FOTO, "La foto no salio: ${error.localizedDescription}")
        alTener(didFinishProcessingPhoto.fileDataRepresentation()?.aByteArray())
    }
}

/** El visor nativo: la capa de previsualizacion llena la vista, recortada al centro (aspect fill). */
private class VistaCamaraFoto(sesion: AVCaptureSession) : UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) {
    private val capa = AVCaptureVideoPreviewLayer(session = sesion).also {
        it.videoGravity = AVLayerVideoGravityResizeAspectFill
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

/** Una sesion de captura de foto con la camara trasera. Arranca y para en su cola: `startRunning` bloquea. */
private class SesionCamaraFoto {
    private val sesion = AVCaptureSession()
    private val salidaFoto = AVCapturePhotoOutput()
    private val cola = dispatch_queue_create("es.secureaudit.privchat.camarafoto", null)

    // AVFoundation guarda el delegado debil: se sostiene aqui.
    private var delegado: DelegadoFotoTomada? = null

    /** false si no hay camara o no se puede usar. */
    fun preparar(): Boolean {
        val dispositivo = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return false
        val entrada = AVCaptureDeviceInput.deviceInputWithDevice(dispositivo, error = null) ?: return false
        sesion.beginConfiguration()
        try {
            if (sesion.canSetSessionPreset(AVCaptureSessionPresetPhoto)) sesion.sessionPreset = AVCaptureSessionPresetPhoto
            if (!sesion.canAddInput(entrada)) return false
            sesion.addInput(entrada)
            if (!sesion.canAddOutput(salidaFoto)) return false
            sesion.addOutput(salidaFoto)
            return true
        } finally {
            sesion.commitConfiguration()
        }
    }

    fun arrancar() {
        dispatch_async(cola) { if (!sesion.running) sesion.startRunning() }
    }

    fun parar() {
        dispatch_async(cola) { if (sesion.running) sesion.stopRunning() }
    }

    fun vista(): UIView = VistaCamaraFoto(sesion)

    /** Dispara; los bytes (o null si fallo) llegan por [alTener]. */
    fun disparar(alTener: (ByteArray?) -> Unit) {
        val ajustes = AVCapturePhotoSettings.photoSettingsWithFormat(mapOf<Any?, Any?>(AVVideoCodecKey to AVVideoCodecTypeJPEG))
        val d = DelegadoFotoTomada { bytes ->
            delegado = null
            alTener(bytes)
        }
        delegado = d
        salidaFoto.capturePhotoWithSettings(ajustes, delegate = d)
    }
}

@Composable
internal actual fun VisorCamaraFoto(modifier: Modifier, alFoto: (ByteArray) -> Unit) {
    var permiso by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) { permiso = permisoCamaraFoto() }
    var sinCamara by remember { mutableStateOf(false) }
    var disparando by remember { mutableStateOf(false) }
    /** Sube si la foto no salio o no se pudo limpiar: el visor se monta de nuevo. */
    var intento by remember { mutableStateOf(0) }
    val ambito = rememberCoroutineScope()
    val entregar by rememberUpdatedState(alFoto)

    Box(modifier, contentAlignment = Alignment.Center) {
        when {
            permiso == true && !sinCamara -> key(intento) {
                // Con la clave, al repetir se monta otra sesion **y otra vista
                // nativa**: la fabrica de UIKitView solo corre una vez.
                val sesion = remember { SesionCamaraFoto() }
                DisposableEffect(sesion) {
                    if (sesion.preparar()) sesion.arrancar() else sinCamara = true
                    onDispose { sesion.parar() }
                }
                UIKitView(factory = { sesion.vista() }, modifier = Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().padding(bottom = 14.dp), contentAlignment = Alignment.BottomCenter) {
                    Button(
                        enabled = !disparando,
                        onClick = {
                            disparando = true
                            sesion.disparar { bytes ->
                                // Al disparar, el visor se para: no tiene sentido seguir grabando.
                                sesion.parar()
                                ambito.launch {
                                    val limpia = withContext(Dispatchers.IO) {
                                        runCatching { bytes?.let { Imagenes.procesarParaEnvio(it).jpeg } }.getOrNull()
                                    }
                                    disparando = false
                                    if (limpia == null) intento++ else entregar(limpia)
                                }
                            }
                        },
                    ) { Text(stringResource(Res.string.hacer_foto)) }
                }
            }

            permiso == false || sinCamara -> Text(
                stringResource(if (sinCamara) Res.string.qr_error_permiso else Res.string.qr_sin_camara_telefono),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp),
            )

            else -> CircularProgressIndicator(color = Color.White)
        }
    }
}
