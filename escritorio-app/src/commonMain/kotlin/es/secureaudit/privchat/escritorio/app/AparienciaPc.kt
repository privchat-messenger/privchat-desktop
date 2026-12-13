package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.apariencia.Animaciones
import es.secureaudit.privchat.apariencia.ColorBurbuja

/*
 * Lo que las pantallas de la común leen de Ajustes → Apariencia (fase 3 de
 * docs/diseno-apariencia.md, §5): la copia de `ui/AparienciaUi.kt` de Android.
 * Con los valores por defecto todo sale como en la fase 2: forma 18/4, relleno
 * 14/10, separación 6, el verde de siempre, sin fondo y con animaciones.
 */

/** La forma de una burbuja: el radio elegido y la esquina de la cola abajo, del lado de quien habla. */
@Composable
internal fun formaBurbuja(saliente: Boolean): RoundedCornerShape {
    val f = LocalApariencia.current.burbuja
    return RoundedCornerShape(
        topStart = f.radio.dp,
        topEnd = f.radio.dp,
        bottomStart = if (saliente) f.radio.dp else f.cola.dp,
        bottomEnd = if (saliente) f.cola.dp else f.radio.dp,
    )
}

/**
 * Pinta [contenido] con el color elegido para **mis** burbujas: cambia
 * `primaryContainer` y `onPrimaryContainer` solo ahí dentro. Con el verde, o
 * en las ajenas, no envuelve nada.
 */
@Composable
internal fun ConColorPropio(saliente: Boolean, contenido: @Composable () -> Unit) {
    val color = LocalApariencia.current.colorPropio
    // Con el color de la app cambiado (O4), `primaryContainer` ya no es el
    // verde de siempre: la burbuja verde también se pone a mano.
    if (!saliente || (color == ColorBurbuja.VERDE && LocalApariencia.current.acento == es.secureaudit.privchat.apariencia.Acento.VERDE)) {
        contenido()
        return
    }
    val esquema = MaterialTheme.colorScheme
    val oscuro = esquema.background.esOscuro()
    MaterialTheme(
        colorScheme = esquema.copy(
            primaryContainer = Color(color.colorFondo(oscuro)),
            onPrimaryContainer = Color(color.colorTexto(oscuro)),
        ),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = contenido,
    )
}

internal fun Color.esOscuro(): Boolean = (red * 0.2126f + green * 0.7152f + blue * 0.0722f) < 0.5f

/** true si hay que ahorrar movimiento: lo eligió la persona o lo pide el sistema (iPhone). */
@Composable
internal fun animacionesReducidas(): Boolean {
    val elegidas = LocalApariencia.current.animaciones == Animaciones.REDUCIDAS
    val delSistema = remember { runCatching { sistemaPideMenosMovimiento() }.getOrDefault(false) }
    return elegidas || delSistema
}

/** Ir a un elemento de la lista: con animación, o de golpe si se han reducido. */
internal suspend fun LazyListState.irA(indice: Int, reducidas: Boolean) {
    if (reducidas) scrollToItem(indice) else animateScrollToItem(indice)
}

/** El fondo de un chat: el suyo si lo tiene; si no, el de por defecto de Ajustes → Apariencia. */
@Composable
internal fun Modifier.fondoDeChatConDefecto(propio: String?): Modifier =
    fondoDeChat(propio ?: LocalApariencia.current.fondo)
