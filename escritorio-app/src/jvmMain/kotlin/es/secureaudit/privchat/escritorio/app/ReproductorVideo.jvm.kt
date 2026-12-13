package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import es.secureaudit.p2pmsg.Registro
import javafx.application.Platform
import javafx.embed.swing.JFXPanel
import javafx.scene.Scene
import javafx.scene.layout.StackPane
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.scene.media.MediaView
import javafx.util.Duration
import javax.swing.SwingUtilities
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import javafx.scene.paint.Color as ColorFx

/*
 * El reproductor integrado del PC (O71): un `MediaView` de JavaFX en un
 * `JFXPanel`, metido en la ventana con `SwingPanel`. Los bytes los sirve el
 * `ServidorLocal` de VideoJvm.kt (127.0.0.1, ruta de 32 bytes al azar) y se
 * retiran al salir de la pantalla: nada se escribe en disco.
 *
 * El `SwingPanel` va por ENCIMA de lo que pinta Compose y se queda los clics
 * de su rectangulo, asi que los toques se recogen en JavaFX y se pasan a
 * Compose (`alTocar`, `alMantener`) en el hilo de Swing, que es el de Compose.
 * Sin JavaFX (paquete sin sus nativas, el snap sin video) no hay reproductor
 * integrado: [reproductorIntegradoDisponible] es false y quien lo usa cae al
 * del sistema; si aun asi se llama, avisa de fallo y pinta negro.
 */

private const val TAG = "ReproductorJvm"

// En Linux con GStreamer del sistema, ReproductorGst.jvm.kt (L46 del Live); si no, JavaFX.
internal actual val reproductorIntegradoDisponible: Boolean get() = videoDelSistema || javaFxListo

/** En el PC el `SwingPanel` tapa lo que Compose pinte encima: cabecera y botones van fuera del video. */
internal actual val reproductorDejaVerEncima: Boolean = false

/**
 * Un video entre dos hilos: JavaFX lo reproduce y apunta posicion, duracion,
 * finales y fallo en campos volatiles; Compose los lee cada 100 ms. El
 * `MediaPlayer` solo se toca en el hilo de JavaFX.
 */
private class JugadorFx(bytes: ByteArray, nombre: String) {
    private val publicado = ServidorLocal.publicar(bytes, nombre)

    @Volatile var posicionMs = 0L
    @Volatile var duracionMs = 0L
    @Volatile var acabados = 0
    @Volatile var fallo = false
    @Volatile var alTocar: ((Float) -> Unit)? = null
    @Volatile var alMantener: ((Boolean) -> Unit)? = null
    @Volatile private var quiereSonar = false
    @Volatile private var liberado = false

    // Solo en el hilo de JavaFX.
    private var jugador: MediaPlayer? = null
    private var listo = false
    private var acabado = false

    /** El panel, en el hilo de Swing; la escena se monta despues en el de JavaFX. */
    fun panel(): JFXPanel {
        val panel = JFXPanel()
        Platform.runLater { montar(panel) }
        return panel
    }

    private fun montar(panel: JFXPanel) {
        if (liberado) return
        try {
            val raiz = StackPane().apply { style = "-fx-background-color: black;" }
            val j = MediaPlayer(Media(publicado.second))
            jugador = j
            val vista = MediaView(j).apply { isPreserveRatio = true }
            vista.fitWidthProperty().bind(raiz.widthProperty())
            vista.fitHeightProperty().bind(raiz.heightProperty())
            raiz.children.setAll(vista)
            j.setOnReady {
                val d = j.media.duration.toMillis()
                duracionMs = if (d.isFinite() && d > 0) d.toLong() else 0L
                listo = true
                aplicar()
            }
            j.setOnEndOfMedia {
                acabado = true
                j.pause()
                posicionMs = duracionMs
                acabados++
            }
            j.setOnError { fallar(j.error) }
            // Los toques: pulsar y soltar (mantener = pausa) y el clic con su x.
            raiz.setOnMousePressed { SwingUtilities.invokeLater { alMantener?.invoke(true) } }
            raiz.setOnMouseReleased { SwingUtilities.invokeLater { alMantener?.invoke(false) } }
            raiz.setOnMouseClicked { e ->
                if (e.isStillSincePress) {
                    val ancho = raiz.width
                    val fraccion = if (ancho > 0) (e.x / ancho).toFloat().coerceIn(0f, 1f) else 0.5f
                    SwingUtilities.invokeLater { alTocar?.invoke(fraccion) }
                }
            }
            panel.scene = Scene(raiz, ColorFx.BLACK)
        } catch (e: Throwable) {
            // Throwable: sin la nativa de JavaFX Media sale un UnsatisfiedLinkError.
            fallar(e)
        }
    }

    private fun fallar(e: Throwable?) {
        Registro.w(TAG, "El video no se puede reproducir", e)
        fallo = true
    }

    /** En el hilo de JavaFX: sonar o callar segun [quiereSonar]; si habia acabado, desde el principio. */
    private fun aplicar() {
        val j = jugador ?: return
        if (!listo || liberado) return
        runCatching {
            if (quiereSonar) {
                if (acabado) {
                    j.seek(Duration.ZERO)
                    acabado = false
                    posicionMs = 0L
                }
                j.play()
            } else {
                j.pause()
            }
        }.onFailure { fallar(it) }
    }

    fun sonar(si: Boolean) {
        quiereSonar = si
        Platform.runLater { aplicar() }
    }

    /** Pide la posicion al hilo de JavaFX; llega en [posicionMs] para la siguiente lectura. */
    fun medir() {
        Platform.runLater {
            val j = jugador ?: return@runLater
            if (!listo || acabado) return@runLater
            val t = runCatching { j.currentTime.toMillis() }.getOrDefault(Double.NaN)
            if (t.isFinite() && t >= 0) posicionMs = t.toLong()
        }
    }

    fun liberar() {
        liberado = true
        alTocar = null
        alMantener = null
        val clave = publicado.first
        try {
            Platform.runLater {
                runCatching {
                    jugador?.stop()
                    jugador?.dispose()
                }
                jugador = null
                ServidorLocal.retirar(clave)
            }
        } catch (e: Throwable) {
            ServidorLocal.retirar(clave)
        }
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
    if (videoDelSistema) {
        // Un solo GStreamer por proceso: el del sistema, sin JavaFX Media (L46).
        ReproductorVideoGst(bytes, activa, modifier, alAcabar, alProgreso, alFallar, alTocar, alMantener)
        return
    }
    val acabar by rememberUpdatedState(alAcabar)
    val progreso by rememberUpdatedState(alProgreso)
    val fallar by rememberUpdatedState(alFallar)
    if (!javaFxListo) {
        LaunchedEffect(Unit) { fallar() }
        Box(modifier.background(Color.Black))
        return
    }
    val jugador = remember(bytes, nombre) { JugadorFx(bytes, nombre) }
    SideEffect {
        jugador.alTocar = alTocar
        jugador.alMantener = alMantener
    }
    DisposableEffect(jugador) { onDispose { jugador.liberar() } }
    LaunchedEffect(jugador, activa) { jugador.sonar(activa) }
    LaunchedEffect(jugador) {
        var vistos = 0
        var avisado = false
        while (isActive) {
            jugador.medir()
            if (jugador.fallo && !avisado) {
                avisado = true
                fallar()
            }
            val dur = jugador.duracionMs
            val a = jugador.acabados
            if (a != vistos) {
                vistos = a
                progreso(dur, dur)
                acabar()
            } else {
                progreso(jugador.posicionMs.coerceAtMost(if (dur > 0) dur else Long.MAX_VALUE), dur)
            }
            delay(100)
        }
    }
    // Un panel por video: el `factory` de SwingPanel solo corre una vez.
    key(jugador) {
        SwingPanel(background = Color.Black, factory = { jugador.panel() }, modifier = modifier)
    }
}
