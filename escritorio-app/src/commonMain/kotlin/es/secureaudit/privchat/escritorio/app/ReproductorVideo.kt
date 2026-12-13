package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/*
 * El reproductor de video que vive DENTRO de una pantalla (O71 de
 * docs/diseno-apariencia.md), como el `MediaPlayer` sobre una `TextureView`
 * de Android: el visor de videos en paginador (O55) y las historias (O54).
 *
 * Los bytes van descifrados en memoria y no pisan el disco: en el iPhone los
 * sirve el `CargadorMemoria` de VideoIos.kt a un `AVPlayerLayer`; en el PC,
 * el `ServidorLocal` de VideoJvm.kt (127.0.0.1, ruta aleatoria) a un
 * `MediaView` de JavaFX dentro de un `JFXPanel`.
 *
 * Donde no hay reproductor integrable ([reproductorIntegradoDisponible]
 * false: un PC sin JavaFX, p. ej. el snap sin video) quien lo usa cae al
 * reproductor del sistema (`reproducirVideo`), como antes.
 */

/** Si [ReproductorVideo] puede pintar aqui (iPhone siempre; PC solo con JavaFX). */
internal expect val reproductorIntegradoDisponible: Boolean

/**
 * Si lo que pinta Compose se ve y se toca ENCIMA del video. En el iPhone si
 * (la vista nativa va por debajo del lienzo); en el PC no: el `SwingPanel`
 * tapa lo que caiga en su rectangulo, menus y dialogos incluidos, y se queda
 * los clics. Con false, quien lo usa pone cabecera y botones fuera del video
 * y le pasa los toques por [ReproductorVideo] (`alTocar`, `alMantener`).
 */
internal expect val reproductorDejaVerEncima: Boolean

/**
 * Un video reproduciendose dentro de la pantalla, ajustado sin recortar
 * sobre negro.
 *
 * - [activa]: si suena. false lo pausa donde esta; al volver a true sigue, y
 *   si habia acabado empieza de cero. Para «mantener para pausar», pasar
 *   `activa && !mantenido`.
 * - [alAcabar]: al llegar al final (una vez por vuelta); se queda en el
 *   ultimo fotograma.
 * - [alProgreso]: unas diez veces por segundo mientras existe, con la
 *   posicion y la duracion en ms (duracion 0 mientras no se sabe). Para la
 *   barra de segmentos de las historias: `pos / dur`.
 * - [alFallar]: si no se puede reproducir (formato, sin JavaFX...). Una vez.
 * - [alTocar]: un toque o clic, con la x relativa al ancho (0..1).
 * - [alMantener]: true al pulsar, false al soltar (tambien antes de un toque,
 *   como `onPress` de Android).
 *
 * Los toques llegan por aqui porque en el PC Compose no los ve encima del
 * video; en el iPhone se recogen con un `pointerInput` sobre la vista.
 * Un reproductor por video: para otro video, otro `key`.
 */
@Composable
internal expect fun ReproductorVideo(
    bytes: ByteArray,
    nombre: String,
    activa: Boolean,
    modifier: Modifier = Modifier,
    alAcabar: () -> Unit = {},
    alProgreso: (posicionMs: Long, duracionMs: Long) -> Unit = { _, _ -> },
    alFallar: () -> Unit = {},
    alTocar: ((fraccionX: Float) -> Unit)? = null,
    alMantener: ((pulsado: Boolean) -> Unit)? = null,
)

/**
 * Los toques de [ReproductorVideo] cuando los recoge Compose (iPhone): como
 * las zonas de las historias de Android. Las funciones se leen al tocar
 * (`rememberUpdatedState`): con ellas de clave, cada recomposicion
 * reiniciaria el detector a mitad de una pulsacion y el «soltar» no llegaria.
 */
@Composable
internal fun Modifier.gestosReproductor(
    alTocar: ((Float) -> Unit)?,
    alMantener: ((Boolean) -> Unit)?,
): Modifier {
    val tocar by rememberUpdatedState(alTocar)
    val mantener by rememberUpdatedState(alMantener)
    if (alTocar == null && alMantener == null) return this
    return pointerInput(Unit) {
        detectTapGestures(
            onTap = { pos -> tocar?.invoke(if (size.width > 0) (pos.x / size.width).coerceIn(0f, 1f) else 0.5f) },
            onPress = {
                mantener?.invoke(true)
                try {
                    tryAwaitRelease()
                } finally {
                    mantener?.invoke(false)
                }
            },
        )
    }
}
