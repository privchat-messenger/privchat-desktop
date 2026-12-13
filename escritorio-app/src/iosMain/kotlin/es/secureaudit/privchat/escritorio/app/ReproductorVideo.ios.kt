@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlinx.cinterop.BetaInteropApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import es.secureaudit.p2pmsg.Registro
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import platform.AVFoundation.AVLayerVideoGravityResizeAspect
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.setActive
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerLayer
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.CoreGraphics.CGRectMake
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.darwin.NSObjectProtocol

/*
 * El reproductor integrado del iPhone (O71): un `AVPlayer` pintado en un
 * `AVPlayerLayer` dentro de una `UIKitView`. Los bytes los sirve el
 * `CargadorMemoria` de VideoIos.kt por su esquema propio: el video
 * descifrado no se escribe en disco. La vista nativa no recibe toques
 * (`interactionMode = null`): los recoge Compose, encima.
 */

private const val TAG = "ReproductorIos"

internal actual val reproductorIntegradoDisponible: Boolean = true

/** En el iPhone la vista nativa va por debajo del lienzo de Compose: lo de encima se ve y se toca. */
internal actual val reproductorDejaVerEncima: Boolean = true

/** La vista: la capa del reproductor sigue el tamano de la vista, ajustada sin recortar. */
private class VistaReproductor(jugador: AVPlayer) : UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) {
    private val capa = AVPlayerLayer().also {
        it.player = jugador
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

/**
 * Antes de que suene un vídeo (O87): la sesión de audio en «reproducción».
 * La de serie de iOS (`SoloAmbient`) obedece al interruptor de silencio y el
 * vídeo sonaría mudo con el iPhone en silencio, como no pasa en el reproductor
 * de Apple ni en Android; las notas de voz ya hacían esto (AudioIos.kt). En una
 * llamada (`PlayAndRecord`) no se toca: cambiarla cortaría la llamada.
 */
internal fun sesionParaReproducir() {
    runCatching {
        val sesion = AVAudioSession.sharedInstance()
        if (sesion.category == AVAudioSessionCategoryPlayAndRecord) return
        sesion.setCategory(AVAudioSessionCategoryPlayback, error = null)
        sesion.setActive(true, error = null)
    }.onFailure { Registro.w("Video", "No se pudo preparar el audio del vídeo", it) }
}

private fun segundosAMs(s: Double): Long = if (s.isNaN() || s.isInfinite() || s < 0.0) 0L else (s * 1000.0).toLong()

/** Un video: su `AVPlayer`, el cargador que le sirve los bytes y el aviso de final. Todo en el hilo principal. */
private class JugadorIos(bytes: ByteArray, nombre: String) {
    private val activo = activoEnMemoria(bytes, nombre)

    /** AVFoundation guarda el delegado debil: el cargador vive mientras viva el jugador. */
    private var cargador: CargadorMemoria? = activo?.second
    private val elemento: AVPlayerItem? = activo?.first?.let { AVPlayerItem(asset = it) }
    val jugador = AVPlayer(playerItem = elemento)
    var acabados = 0
        private set
    private var acabado = false
    private var observador: NSObjectProtocol? = elemento?.let { e ->
        NSNotificationCenter.defaultCenter.addObserverForName(
            AVPlayerItemDidPlayToEndTimeNotification,
            e,
            NSOperationQueue.mainQueue,
        ) { _ ->
            acabado = true
            acabados++
        }
    }

    val fallo: Boolean get() = elemento == null || elemento.status == AVPlayerItemStatusFailed

    fun sonar(si: Boolean) {
        if (si) {
            if (acabado) {
                jugador.seekToTime(CMTimeMake(0, 1))
                acabado = false
            }
            sesionParaReproducir()
            jugador.play()
        } else {
            jugador.pause()
        }
    }

    fun posicionMs(): Long = if (acabado) duracionMs() else segundosAMs(CMTimeGetSeconds(jugador.currentTime()))

    fun duracionMs(): Long = elemento?.let { segundosAMs(CMTimeGetSeconds(it.duration)) } ?: 0L

    fun liberar() {
        jugador.pause()
        observador?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        observador = null
        jugador.replaceCurrentItemWithPlayerItem(null)
        cargador = null
    }
}

@Composable
internal actual fun ReproductorVideo(
    bytes: ByteArray,
    nombre: String,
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
    val jugador = remember(bytes, nombre) { JugadorIos(bytes, nombre) }
    DisposableEffect(jugador) { onDispose { jugador.liberar() } }
    LaunchedEffect(jugador, activa) { jugador.sonar(activa) }
    LaunchedEffect(jugador) {
        var vistos = 0
        var avisado = false
        while (isActive) {
            if (jugador.fallo && !avisado) {
                avisado = true
                Registro.w(TAG, "El video no se puede reproducir")
                fallar()
            }
            val dur = jugador.duracionMs()
            if (jugador.acabados != vistos) {
                vistos = jugador.acabados
                progreso(dur, dur)
                acabar()
            } else {
                progreso(jugador.posicionMs().coerceAtMost(if (dur > 0) dur else Long.MAX_VALUE), dur)
            }
            delay(100)
        }
    }
    Box(modifier.background(Color.Black)) {
        key(jugador) {
            UIKitView(
                factory = { VistaReproductor(jugador.jugador) },
                modifier = Modifier.fillMaxSize(),
                properties = UIKitInteropProperties(interactionMode = null),
            )
        }
        Box(Modifier.matchParentSize().gestosReproductor(alTocar, alMantener))
    }
}
