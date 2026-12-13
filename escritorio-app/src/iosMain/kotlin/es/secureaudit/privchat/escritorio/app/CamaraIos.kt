@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.leerBytes
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.aByteArray
import es.secureaudit.privchat.escritorio.aNSData
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.attach_camera
import es.secureaudit.privchat.escritorio.app.recursos.buscando_qr
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.enviar
import es.secureaudit.privchat.escritorio.app.recursos.hacer_foto
import es.secureaudit.privchat.escritorio.app.recursos.no_es_una_imagen
import es.secureaudit.privchat.escritorio.app.recursos.pie_de_foto
import es.secureaudit.privchat.escritorio.app.recursos.qr_apunta
import es.secureaudit.privchat.escritorio.app.recursos.qr_desde_fichero
import es.secureaudit.privchat.escritorio.app.recursos.qr_desde_portapapeles
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_permiso
import es.secureaudit.privchat.escritorio.app.recursos.qr_nada_en_la_imagen
import es.secureaudit.privchat.escritorio.app.recursos.qr_portapapeles_vacio
import es.secureaudit.privchat.escritorio.app.recursos.qr_sin_camara_telefono
import es.secureaudit.privchat.escritorio.app.recursos.repetir_foto
import es.secureaudit.privchat.escritorio.app.recursos.una_vez_explicacion
import es.secureaudit.privchat.escritorio.app.recursos.una_vez_interruptor
import es.secureaudit.privchat.escritorio.app.recursos.una_vez_no_soportado
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.skia.Image
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCapturePhoto
import platform.AVFoundation.AVCapturePhotoCaptureDelegateProtocol
import platform.AVFoundation.AVCapturePhotoOutput
import platform.AVFoundation.AVCapturePhotoSettings
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPresetPhoto
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.AVFoundation.descriptor
import platform.AVFoundation.AVVideoCodecKey
import platform.AVFoundation.AVVideoCodecTypeJPEG
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.fileDataRepresentation
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGRectMake
import platform.CoreImage.CIDetector
import platform.CoreImage.CIDetectorAccuracy
import platform.CoreImage.CIDetectorAccuracyHigh
import platform.CoreImage.CIDetectorTypeQRCode
import platform.CoreImage.CIImage
import platform.CoreImage.CIQRCodeDescriptor
import platform.CoreImage.CIQRCodeFeature
import platform.Foundation.NSError
import platform.UIKit.UIColor
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIPasteboard
import platform.UIKit.UIView
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

/*
 * La camara del iPhone con AVFoundation (docs/diseno-apple.md, B2): el visor
 * para leer un QR y el dialogo de hacer una foto. Las mismas reglas que en el
 * PC: la camara se abre al abrir esto y se para al salir, sin excepcion; al
 * disparar, el visor se congela; y la foto pasa por [Imagenes], que la vuelve
 * a codificar sin ningun metadato (aparato, fecha, coordenadas) y con un
 * nombre generado. El QR de una imagen o del portapapeles lo lee CoreImage.
 */

private const val TAG = "CamaraIos"

/** true con permiso; false si el usuario lo nego o el sistema lo restringe. Pide el permiso la primera vez. */
private suspend fun permisoDeCamara(): Boolean =
    when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
        AVAuthorizationStatusAuthorized -> true
        AVAuthorizationStatusNotDetermined -> suspendCoroutine { c ->
            AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { concedido -> c.resume(concedido) }
        }
        else -> false
    }

/**
 * El texto de un QR a partir de sus bytes crudos ([CargaQr]): el `stringValue`
 * y el `messageString` de Apple se cortan en el primer byte 00, y una
 * invitacion de Android lo lleva en una de cada seis (15-11-2026).
 */
private fun textoQr(descriptor: CIQRCodeDescriptor?, deApple: String?): String? =
    CargaQr.texto(descriptor?.errorCorrectedPayload?.aByteArray(), descriptor?.symbolVersion?.toInt() ?: 0, deApple)

/** Recibe los objetos de metadatos del flujo; se queda con el primer QR con texto. */
private class DelegadoQr(private val alLeer: (String) -> Unit) : NSObject(), AVCaptureMetadataOutputObjectsDelegateProtocol {
    override fun captureOutput(output: AVCaptureOutput, didOutputMetadataObjects: List<*>, fromConnection: AVCaptureConnection) {
        val texto = didOutputMetadataObjects
            .filterIsInstance<AVMetadataMachineReadableCodeObject>()
            .firstNotNullOfOrNull { textoQr(it.descriptor as? CIQRCodeDescriptor, it.stringValue) }
        if (texto != null) alLeer(texto)
    }
}

/** Recibe la foto ya procesada por el sistema (JPEG con sus metadatos, que [Imagenes] quitara). */
private class DelegadoFoto(private val alTener: (ByteArray?) -> Unit) : NSObject(), AVCapturePhotoCaptureDelegateProtocol {
    override fun captureOutput(output: AVCapturePhotoOutput, didFinishProcessingPhoto: AVCapturePhoto, error: NSError?) {
        if (error != null) Registro.w(TAG, "La foto no salio: ${error.localizedDescription}")
        alTener(didFinishProcessingPhoto.fileDataRepresentation()?.aByteArray())
    }
}

/**
 * La vista del visor: una capa de previsualizacion que sigue siempre el tamano
 * de la vista. Las esquinas se recortan aqui, en la capa nativa: el recorte de
 * Compose no alcanza a una vista de UIKit incrustada. Fondo negro mientras la
 * camara arranca, como el visor de Android.
 */
private class VistaPrevia(sesion: AVCaptureSession, esquinas: Double) : UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) {
    private val capa = AVCaptureVideoPreviewLayer(session = sesion).also {
        it.videoGravity = AVLayerVideoGravityResizeAspectFill
        layer.addSublayer(it)
    }

    init {
        backgroundColor = UIColor.blackColor
        if (esquinas > 0.0) {
            layer.cornerRadius = esquinas
            layer.masksToBounds = true
        }
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        capa.frame = bounds
    }
}

/**
 * Una sesion de captura: entrada de la camara trasera y, segun para que se
 * abra, salida de metadatos (QR) o de foto. `startRunning` bloquea, asi que
 * arranca y para en una cola propia; los delegados contestan en la principal.
 */
private class CamaraIos {
    private val sesion = AVCaptureSession()
    private val salidaFoto = AVCapturePhotoOutput()
    private val salidaMetadatos = AVCaptureMetadataOutput()
    private val cola = dispatch_queue_create("es.secureaudit.privchat.camara", null)

    // Los delegados se guardan debiles en AVFoundation: se sostienen aqui.
    private var delegadoQr: DelegadoQr? = null
    private var delegadoFoto: DelegadoFoto? = null

    /** Prepara la sesion. Con [alQr] lee codigos; sin el, hace fotos. false si no hay camara o no se puede usar. */
    fun preparar(alQr: ((String) -> Unit)?): Boolean {
        val dispositivo = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return false
        val entrada = AVCaptureDeviceInput.deviceInputWithDevice(dispositivo, error = null) ?: return false
        sesion.beginConfiguration()
        try {
            if (sesion.canSetSessionPreset(AVCaptureSessionPresetPhoto)) sesion.sessionPreset = AVCaptureSessionPresetPhoto
            if (!sesion.canAddInput(entrada)) return false
            sesion.addInput(entrada)
            if (alQr != null) {
                if (!sesion.canAddOutput(salidaMetadatos)) return false
                sesion.addOutput(salidaMetadatos)
                val delegado = DelegadoQr(alQr)
                delegadoQr = delegado
                salidaMetadatos.setMetadataObjectsDelegate(delegado, queue = dispatch_get_main_queue())
                salidaMetadatos.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
            } else {
                if (!sesion.canAddOutput(salidaFoto)) return false
                sesion.addOutput(salidaFoto)
            }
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

    fun vista(esquinas: Double = 0.0): UIView = VistaPrevia(sesion, esquinas)

    /** Dispara; los bytes (o null si fallo) llegan en la cola principal. */
    fun disparar(alTener: (ByteArray?) -> Unit) {
        val ajustes = AVCapturePhotoSettings.photoSettingsWithFormat(mapOf<Any?, Any?>(AVVideoCodecKey to AVVideoCodecTypeJPEG))
        val delegado = DelegadoFoto { bytes ->
            delegadoFoto = null
            alTener(bytes)
        }
        delegadoFoto = delegado
        salidaFoto.capturePhotoWithSettings(ajustes, delegate = delegado)
    }
}

/**
 * El visor dentro de Compose. Se prepara y arranca al aparecer, se para al irse.
 * [esquinas] en puntos (= dp en el iPhone): el radio de la vista nativa.
 */
@Composable
private fun Visor(
    camara: CamaraIos,
    alQr: ((String) -> Unit)?,
    modifier: Modifier,
    esquinas: Double = 0.0,
    alFallar: () -> Unit,
) {
    DisposableEffect(camara) {
        if (camara.preparar(alQr)) camara.arrancar() else alFallar()
        onDispose { camara.parar() }
    }
    UIKitView(factory = { camara.vista(esquinas) }, modifier = modifier)
}

/** Busca un QR en una imagen con CoreImage (la misma pieza que el sistema usa en Fotos). */
private fun leerQrDe(imagen: CIImage): String? {
    val detector = CIDetector.detectorOfType(
        CIDetectorTypeQRCode,
        context = null,
        options = mapOf<Any?, Any?>(CIDetectorAccuracy to CIDetectorAccuracyHigh),
    ) ?: return null
    return detector.featuresInImage(imagen)
        .filterIsInstance<CIQRCodeFeature>()
        .firstNotNullOfOrNull { textoQr(it.symbolDescriptor, it.messageString) }
}

private fun ciImageDe(bytes: ByteArray): CIImage? = CIImage.imageWithData(bytes.aNSData())

private fun ciImageDe(imagen: UIImage): CIImage? = UIImagePNGRepresentation(imagen)?.let { CIImage.imageWithData(it) }

/**
 * El lector de QR del iPhone: la camara si hay permiso, y en todo caso leer
 * desde una imagen (selector de documentos) o desde el portapapeles, que
 * puede traer una imagen del codigo o directamente el texto que contiene.
 */
@Composable
actual fun VisorQr(alLeer: (String) -> Unit, pista: (@Composable () -> Unit)?) {
    var permiso by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) { permiso = permisoDeCamara() }
    val camara = remember { CamaraIos() }
    var sinCamara by remember { mutableStateOf(false) }
    var leido by remember { mutableStateOf(false) }
    var nada by remember { mutableStateOf(false) }
    var noEsImagen by remember { mutableStateOf(false) }
    var portapapelesVacio by remember { mutableStateOf(false) }
    var buscando by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    val tituloDesdeFichero = stringResource(Res.string.qr_desde_fichero)

    fun entregar(texto: String) {
        if (leido) return
        leido = true
        alLeer(texto)
    }

    fun buscarEn(bytes: ByteArray?, imagen: UIImage?) {
        nada = false
        noEsImagen = false
        portapapelesVacio = false
        buscando = true
        ambito.launch {
            val texto = withContext(Dispatchers.IO) {
                runCatching {
                    val ci = when {
                        imagen != null -> ciImageDe(imagen)
                        bytes != null -> ciImageDe(bytes)
                        else -> null
                    }
                    if (ci == null) null else (leerQrDe(ci) ?: "")
                }.getOrNull()
            }
            buscando = false
            when {
                texto == null -> noEsImagen = true
                texto.isEmpty() -> nada = true
                else -> entregar(texto)
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        when {
            // El visor de `ScanQrScreen.kt` de Android (O44): cuadrado negro con
            // esquinas de 16 y borde `outline` de 1 dp. La vista nativa va 1 dp
            // por dentro (radio 15) para no tapar el borde, la pinte UIKit
            // encima o debajo de Compose.
            permiso == true && !sinCamara -> Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                    .background(Color.Black, RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            ) {
                Visor(
                    camara,
                    alQr = { entregar(it) },
                    modifier = Modifier.fillMaxSize().padding(1.dp),
                    esquinas = 15.0,
                ) { sinCamara = true }
            }

            permiso == false || sinCamara -> Text(
                stringResource(if (sinCamara) Res.string.qr_error_permiso else Res.string.qr_sin_camara_telefono),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 8.dp),
            )

            else -> Text(stringResource(Res.string.qr_apunta), style = MaterialTheme.typography.bodySmall)
        }
        // La pista entre el visor y los botones (O80), como `ScanQrScreen.kt` de Android.
        if (pista != null) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { pista() }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(enabled = !buscando, onClick = {
                Ficheros.abrir(tituloDesdeFichero) { fichero ->
                    if (fichero == null) return@abrir
                    val bytes = runCatching { fichero.leerBytes() }.getOrNull()
                    Ficheros.terminar(fichero)
                    buscarEn(bytes, null)
                }
            }) { Text(stringResource(Res.string.qr_desde_fichero)) }
            TextButton(enabled = !buscando, onClick = {
                val tablero = UIPasteboard.generalPasteboard
                val imagen = tablero.image
                val texto = tablero.string
                when {
                    imagen != null -> buscarEn(null, imagen)
                    !texto.isNullOrBlank() -> entregar(texto.trim())
                    else -> {
                        nada = false
                        noEsImagen = false
                        portapapelesVacio = true
                    }
                }
            }) { Text(stringResource(Res.string.qr_desde_portapapeles)) }
        }
        val aviso = when {
            buscando -> stringResource(Res.string.buscando_qr)
            nada -> stringResource(Res.string.qr_nada_en_la_imagen)
            noEsImagen -> stringResource(Res.string.no_es_una_imagen)
            portapapelesVacio -> stringResource(Res.string.qr_portapapeles_vacio)
            else -> null
        }
        if (aviso != null) {
            Text(
                aviso,
                style = MaterialTheme.typography.bodySmall,
                color = if (buscando) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** Una imagen ya acotada por [Imagenes] (2048 de lado como mucho) para ensenarla congelada. */
private fun previa(jpeg: ByteArray): ImageBitmap? =
    runCatching { Image.makeFromEncoded(jpeg).toComposeImageBitmap() }.getOrNull()

/**
 * Hacer una foto y mandarla, a pantalla completa como en el telefono. Al
 * disparar, la sesion se para y la foto pasa por [Imagenes] antes de verse
 * siquiera: lo que se ensena es ya lo que se va a enviar.
 */
@Composable
actual fun DialogoCamara(
    servicios: ServiciosEscritorio,
    chatId: String,
    esGrupo: Boolean,
    soportaUnaVez: Boolean,
    nombre: String,
    alCerrar: () -> Unit,
) {
    var permiso by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) { permiso = permisoDeCamara() }
    var sinCamara by remember { mutableStateOf(false) }
    /** La foto limpia. Mientras sea null, el visor sigue vivo. */
    var capturada by remember { mutableStateOf<Imagenes.Foto?>(null) }
    var congelada by remember { mutableStateOf<ImageBitmap?>(null) }
    var disparando by remember { mutableStateOf(false) }
    /** Sube al repetir: el visor vuelve a montarse y arrancar. */
    var intento by remember { mutableStateOf(0) }
    var pie by remember { mutableStateOf("") }
    var unaVez by remember { mutableStateOf(false) }
    var enviando by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()

    Dialog(onDismissRequest = { if (!enviando) alCerrar() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(Res.string.attach_camera),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 8.dp).weight(1f),
                    )
                    TextButton(enabled = !enviando, onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) }
                }
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    val foto = congelada
                    when {
                        foto != null -> Image(
                            bitmap = foto,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )

                        permiso == true && !sinCamara && capturada == null -> {
                            // La clave del visor es el intento: al repetir se
                            // monta uno nuevo; al disparar, el actual se para.
                            val camara = remember(intento) { CamaraIos() }
                            Visor(camara, alQr = null, modifier = Modifier.fillMaxSize()) { sinCamara = true }
                            // El boton de disparar vive aqui para tener la camara a mano.
                            Box(Modifier.fillMaxSize().padding(bottom = 16.dp), contentAlignment = Alignment.BottomCenter) {
                                TextButton(
                                    enabled = !disparando,
                                    onClick = {
                                        disparando = true
                                        camara.disparar { bytes ->
                                            camara.parar()
                                            ambito.launch {
                                                val limpia = withContext(Dispatchers.IO) {
                                                    runCatching { bytes?.let { Imagenes.procesarParaEnvio(it) } }.getOrNull()
                                                }
                                                disparando = false
                                                if (limpia == null) return@launch
                                                capturada = limpia
                                                congelada = previa(limpia.jpeg)
                                            }
                                        }
                                    },
                                ) { Text(stringResource(Res.string.hacer_foto)) }
                            }
                        }

                        permiso == false || sinCamara -> Text(
                            stringResource(if (sinCamara) Res.string.qr_error_permiso else Res.string.qr_sin_camara_telefono),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(12.dp),
                        )

                        else -> Text(stringResource(Res.string.qr_apunta), style = MaterialTheme.typography.bodySmall)
                    }
                }
                val lista = capturada
                if (lista != null) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        OutlinedTextField(
                            value = pie,
                            onValueChange = { pie = it },
                            label = { Text(stringResource(Res.string.pie_de_foto)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        // Un solo uso: no existe en grupos, y en 1:1 solo si el
                        // otro extremo ha ensenado que sabe recibirlo. Si no, se
                        // dice por que no esta, en vez de esconderlo.
                        if (!esGrupo) {
                            Spacer(Modifier.height(6.dp))
                            if (soportaUnaVez) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = unaVez, onCheckedChange = { unaVez = it })
                                    Column {
                                        Text(stringResource(Res.string.una_vez_interruptor), style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            stringResource(Res.string.una_vez_explicacion),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    stringResource(Res.string.una_vez_no_soportado, nombre),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                enabled = !enviando,
                                onClick = { capturada = null; congelada = null; intento++ },
                            ) { Text(stringResource(Res.string.repetir_foto)) }
                            TextButton(
                                enabled = !enviando,
                                onClick = {
                                    enviando = true
                                    val texto = pie
                                    val sola = unaVez
                                    ambito.launch {
                                        withContext(Dispatchers.IO) {
                                            runCatching { servicios.engine.sendAttachment(chatId, lista.nombre, lista.jpeg, texto, sola) }
                                        }
                                        alCerrar()
                                    }
                                },
                            ) { Text(stringResource(Res.string.enviar)) }
                        }
                    }
                }
            }
        }
    }
}
