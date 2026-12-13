package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.escritorio.app.recursos.*
import org.jetbrains.compose.resources.stringResource

/*
 * §19.9 de docs/diseno-apariencia.md (O115-O117, 16-11): la búsqueda de la
 * lista de chats y de las listas de elegir, con la misma píldora y el mismo
 * filtro sin mayúsculas ni tildes que la del chat (§18.5, BusquedaTexto.kt).
 * Todo local: recorre lo ya descifrado, nada sale del equipo.
 */

/**
 * Con qué se abre un chat o un canal desde un resultado de «Mensajes»: la
 * búsqueda ya puesta y la coincidencia elegida como actual. [vez] cambia en
 * cada toque, para que tocar otro resultado del mismo chat vuelva a saltar.
 */
data class BusquedaInicial(val consulta: String, val msgId: String? = null, val seq: Int? = null, val vez: Int = 0)

/** Si [nombre] casa con lo escrito en una píldora (sin mayúsculas ni tildes); vacío casa siempre. */
internal fun coincideNombre(nombre: String, filtro: String): Boolean {
    val q = normalizarBusqueda(filtro.trim())
    return q.isEmpty() || normalizarBusqueda(nombre).contains(q)
}

/** El texto de un mensaje en el que está la palabra: el cuerpo, el pie de su foto o el nombre del archivo. */
internal fun textoDelAcierto(m: MessageUi, consultaNormalizada: String): String {
    if (normalizarBusqueda(m.body).contains(consultaNormalizada)) return m.body
    val a = m.attachment ?: return m.body
    return if (normalizarBusqueda(a.pie).contains(consultaNormalizada)) a.pie else a.name
}

/**
 * El trozo de [texto] con la primera coincidencia, en una línea: unos
 * caracteres de antes (con «…» si se corta) y lo que quepa detrás, con la
 * palabra resaltada.
 */
internal fun trozoConCoincidencia(texto: String, consultaNormalizada: String, antes: Int = 30, largo: Int = 160): AnnotatedString {
    val linea = texto.replace('\n', ' ')
    val primera = rangosCoincidencia(linea, consultaNormalizada).firstOrNull()
    // Si la palabra cabe sin cortar el principio, desde el principio.
    var ini = if (primera == null || primera.last < largo - 10) 0 else (primera.first - antes).coerceAtLeast(0)
    if (ini > 0 && linea[ini].isLowSurrogate()) ini--
    var fin = (ini + largo).coerceAtMost(linea.length)
    if (fin < linea.length && fin > 0 && linea[fin - 1].isHighSurrogate()) fin--
    val trozo = (if (ini > 0) "…" else "") + linea.substring(ini, fin)
    return resaltarCoincidencias(AnnotatedString(trozo), consultaNormalizada, fuerte = false)
}

/**
 * La píldora de buscar (§18.5): la misma forma que la del chat. Con
 * [alCerrar], «←» delante (la lista de chats); sin él, la lupa (las listas de
 * elegir, dentro de un diálogo). Con texto, «×» lo borra. Esc cierra.
 */
@Composable
internal fun PildoraBuscar(
    consulta: String,
    alCambiar: (String) -> Unit,
    alCerrar: (() -> Unit)?,
    modifier: Modifier = Modifier,
    sombra: Boolean = true,
    autoFoco: Boolean = true,
) {
    val foco = remember { FocusRequester() }
    if (autoFoco) LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = if (sombra) 3.dp else 0.dp,
        modifier = modifier,
    ) {
        Row(Modifier.heightIn(min = if (sombra) 52.dp else 48.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (alCerrar != null) {
                IconButton(onClick = alCerrar) {
                    IconoPc(Res.drawable.ic_atras, stringResource(Res.string.buscar_cerrar), tamano = 22.dp, color = MaterialTheme.colorScheme.onSurface)
                }
            } else {
                Spacer(Modifier.width(8.dp))
                IconoPc(Res.drawable.ic_buscar, "", tamano = 20.dp)
            }
            val sinBorde = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
            )
            OutlinedTextField(
                value = consulta,
                onValueChange = alCambiar,
                placeholder = { Text(stringResource(Res.string.buscar_placeholder), maxLines = 1) },
                singleLine = true,
                colors = sinBorde,
                modifier = Modifier.weight(1f).focusRequester(foco).onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.Escape && alCerrar != null) { alCerrar(); true } else false
                },
            )
            if (consulta.isNotEmpty()) {
                IconButton(onClick = { alCambiar("") }) {
                    IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.quitar), tamano = 20.dp)
                }
            }
        }
    }
}

/** El rótulo de una sección de resultados («CHATS», «MENSAJES»). */
@Composable
internal fun RotuloResultados(texto: String, tarjeta: Boolean) {
    Text(
        texto.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().padding(start = if (tarjeta) 4.dp else 16.dp, top = 12.dp, bottom = 4.dp),
    )
}

/**
 * Un mensaje encontrado (O115): quién y en qué chat, cuándo, y el trozo con la
 * palabra resaltada. Tocarlo abre el chat en ese mensaje.
 */
@Composable
internal fun FilaAciertoMensaje(
    remitente: String,
    chat: String,
    fecha: Double,
    trozo: AnnotatedString,
    tarjeta: Boolean,
    alPulsar: () -> Unit,
) {
    val forma = RoundedCornerShape(if (tarjeta) 16.dp else 0.dp)
    Surface(
        color = if (tarjeta) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent,
        shape = forma,
        modifier = Modifier.fillMaxWidth().padding(vertical = if (tarjeta) 3.dp else 0.dp).clip(forma).clickable(onClick = alPulsar),
    ) {
        Column(Modifier.padding(horizontal = if (tarjeta) 14.dp else 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (remitente == chat) chat else "$remitente · $chat",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(etiquetaDeDia(fecha), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                trozo,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Cuántos mensajes encontrados se enseñan como mucho (los más recientes). */
internal const val TOPE_ACIERTOS = 100
