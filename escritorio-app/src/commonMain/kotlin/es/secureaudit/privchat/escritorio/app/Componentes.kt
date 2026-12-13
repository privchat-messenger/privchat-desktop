package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.escritorio.app.recursos.estado_en_paquete
import es.secureaudit.privchat.escritorio.app.recursos.estado_en_buzon
import es.secureaudit.privchat.escritorio.app.recursos.estado_por_radio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.estado_en_cola
import es.secureaudit.privchat.escritorio.app.recursos.estado_en_cola_intentos
import es.secureaudit.privchat.escritorio.app.recursos.estado_entregado
import es.secureaudit.privchat.escritorio.app.recursos.estado_fallido
import es.secureaudit.privchat.escritorio.app.recursos.estado_perdido
import es.secureaudit.privchat.escritorio.app.recursos.estado_programado
import es.secureaudit.privchat.escritorio.app.recursos.estado_sin_confirmar
import es.secureaudit.privchat.escritorio.app.recursos.estado_enviando
import es.secureaudit.privchat.escritorio.app.recursos.estado_enviado
import es.secureaudit.privchat.escritorio.app.recursos.fecha_ayer
import es.secureaudit.privchat.escritorio.app.recursos.fecha_hoy
import es.secureaudit.privchat.escritorio.app.recursos.mensajes_nuevos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.HorizontalDivider

/**
 * El avatar: la foto que mando el contacto, o su inicial sobre un color
 * **sacado del propio identificador**.
 *
 * Que el color sea determinista no es un adorno: hace que a la misma persona
 * le corresponda siempre el mismo, y una lista de doce se lee de un vistazo.
 * Y la inicial sale del nombre **local** --el que le pusiste tu--, no de uno
 * que viaje: un nombre que elige el otro es un nombre que puede mentir.
 */
@Composable
fun Avatar(nombre: String, id: String, foto: ByteArray? = null, tamano: Dp = 40.dp) {
    // **La foto la manda el contacto**, asi que descodificarla es procesar una
    // entrada ajena: ni en el hilo que pinta, ni sin tope. Se hace en un hilo
    // de trabajo y con un limite de pixeles, porque un JPEG de 200 KB puede
    // declarar 30 000 x 30 000 y reventar el heap al expandirse.
    //
    // La clave del efecto es el **contenido**, no el array: dos arrays con los
    // mismos bytes son distintos para `remember`, y con el array como clave se
    // volvia a descodificar en cada instantanea del motor.
    val huella = remember(foto) { foto?.let { it.size to it.contentHashCode() } }
    var imagen by remember(huella) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(huella) {
        imagen = if (foto == null) null else withContext(Dispatchers.Default) { aImagen(foto) }
    }
    // El de Android (`PeerAvatar` en ui/Components.kt, fase 2 de
    // docs/diseno-apariencia.md): un anillo del tono que sale del id, relleno
    // translúcido, y la foto DENTRO del mismo anillo. Antes era un círculo
    // macizo de una paleta de 6 y la misma persona salía de otro color en el
    // teléfono Android que en el PC o el iPhone.
    val tinte = tonoDeAvatar(id)
    val pintable = imagen
    Box(
        modifier = Modifier
            .size(tamano)
            .background(tinte.copy(alpha = 0.28f), CircleShape)
            .border(1.dp, tinte, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (pintable != null) {
            Image(
                bitmap = pintable,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(1.5.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
        } else {
            // Como Android: el texto con el estilo por defecto (16 sp) y seminegrita.
            Text(inicialDe(nombre), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * El tono del avatar, **la misma cuenta que Android** (`PeerAvatar`): los seis
 * primeros caracteres hexadecimales del id, módulo 360, con saturación 0,45 y
 * brillo 0,55. Así la misma persona tiene el mismo color en todos los aparatos.
 */
internal fun tonoDeAvatar(id: String): Color {
    val tono = (id.take(6).toIntOrNull(16) ?: 0) % 360
    return Color.hsv(tono.toFloat(), 0.45f, 0.55f)
}

/** La primera letra de verdad, no el primer byte: un nombre puede empezar por emoji. */
private fun inicialDe(nombre: String): String {
    // «~Nombre» (2.15, nombre visible sin verificar): la inicial es la del nombre, no la tilde.
    val limpio = nombre.trim().trimStart('~').trim()
    if (limpio.isEmpty()) return "?"
    // Un par sustituto (emoji) son dos chars: se cogen los dos.
    val largo = if (limpio[0].isHighSurrogate() && limpio.length > 1 && limpio[1].isLowSurrogate()) 2 else 1
    return limpio.substring(0, largo).uppercase()
}

private fun aImagen(bytes: ByteArray): ImageBitmap? = decodificarImagen(bytes)

/**
 * El separador de dia, centrado, como en el telefono: sin el, una conversacion
 * larga es una lista de horas sueltas que no dicen de que dia son.
 */
@Composable
fun SeparadorFecha(texto: String) {
    // Las medidas de `SeparadorDia` de Android (ChatScreen.kt; fase 2 de docs/diseno-apariencia.md).
    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Text(
            texto,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

/** La raya de «hasta aqui ya lo habias leido». */
@Composable
fun SeparadorNuevos() {
    // `SeparadorNuevos` de Android (ChatScreen.kt): rayas a los lados, en seminegrita.
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(Res.string.mensajes_nuevos),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * El texto del estado de un mensaje propio, **con las mismas palabras que la
 * app**. «Enviado» y «entregado» no son lo mismo y aqui tampoco se mezclan:
 * enviado dice que salio de este ordenador; entregado, que el otro extremo
 * contesto con su ACK cifrado.
 *
 * Dentro de la ventana previsible ([enCalma], `RetryPolicy.CALMA_SECONDS`)
 * un mensaje sin confirmar dice «enviando…» o «enviado», sin más, como
 * `MessageState.etiqueta` de ui/ChatScreen.kt (O19): está haciendo lo normal.
 */
@Composable
fun textoDeEstado(estado: MessageState, intentos: Int, cuando: String, enCalma: Boolean = false): String = when (estado) {
    MessageState.ACKED -> stringResource(Res.string.estado_entregado)
    MessageState.SENT_UNCONFIRMED -> stringResource(if (enCalma) Res.string.estado_enviado else Res.string.estado_sin_confirmar)
    MessageState.FAILED -> stringResource(Res.string.estado_fallido)
    MessageState.PERDIDO -> stringResource(Res.string.estado_perdido)
    MessageState.EN_PAQUETE -> stringResource(Res.string.estado_en_paquete)
    MessageState.EN_BUZON -> stringResource(Res.string.estado_en_buzon)
    MessageState.POR_RADIO -> stringResource(Res.string.estado_por_radio)
    MessageState.PROGRAMADO -> stringResource(Res.string.estado_programado, cuando)
    MessageState.PENDING ->
        if (enCalma) stringResource(Res.string.estado_enviando)
        else if (intentos > 0) stringResource(Res.string.estado_en_cola_intentos, intentos)
        else stringResource(Res.string.estado_en_cola)
}

/** El color del estado: solo lo que **no** llego pide atencion. */
@Composable
fun colorDeEstado(estado: MessageState): Color = when (estado) {
    MessageState.FAILED, MessageState.PERDIDO -> MaterialTheme.colorScheme.error
    MessageState.ACKED -> colorVerificado
    MessageState.EN_PAQUETE, MessageState.EN_BUZON, MessageState.POR_RADIO -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** El dia de un mensaje, en las palabras del idioma: «Hoy», «Ayer» o la fecha. */
@Composable
fun etiquetaDeDia(segundos: Double): String {
    val dia = diaDe(segundos)
    return when (dia) {
        diaDeHoy() -> stringResource(Res.string.fecha_hoy)
        diaDeAyer() -> stringResource(Res.string.fecha_ayer)
        else -> formatearDia(dia)
    }
}
