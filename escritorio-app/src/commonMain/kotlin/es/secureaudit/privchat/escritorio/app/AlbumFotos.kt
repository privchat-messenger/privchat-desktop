package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.PointerMatcher
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.onClick
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.ImagenAnimada
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.escritorio.ServiciosEscritorio

/**
 * El álbum de fotos (§18.6 de docs/diseno-apariencia.md, O107, 15-11): fotos
 * seguidas del mismo remitente, con menos de 60 s entre una y la siguiente y
 * sin otro mensaje en medio, en UNA burbuja. Solo pintado: cada foto sigue
 * siendo su mensaje (su menú, su respuesta, su borrado); ni el núcleo ni el
 * cable cambian. Con una sola foto, la burbuja de §18.4.
 */

/** Lo más que puede haber entre una foto y la siguiente del mismo álbum. */
internal const val SEGUNDOS_ALBUM = 60.0

/** Si este mensaje puede ir en un álbum: una foto de verdad (ni pegatina, ni GIF, ni de un solo uso), ya guardada. */
internal fun esFotoDeAlbum(m: MessageUi): Boolean {
    val a = m.attachment ?: return false
    if (m.borradoRemoto || a.unaVez || a.preparando != null || a.enCurso) return false
    if (!esFotoEnApp(a)) return false
    val n = a.name.substringAfterLast('/').lowercase()
    if (ImagenAnimada.esPegatina(n) || n.startsWith(ImagenAnimada.PREFIJO_GIF) || n.endsWith(".gif") || n.endsWith(".webp")) return false
    return true
}

/**
 * Para cada mensaje, el índice del primero de su álbum (él mismo si va
 * solo). Un álbum se corta si cambia el remitente o el día, si pasan 60 s o
 * más, si una foto que no es la primera lleva pie o cita, o en [cortes] (el
 * separador de «mensajes nuevos», por ejemplo).
 */
internal fun agruparAlbumes(mensajes: List<MessageUi>, cortes: Set<String> = emptySet()): IntArray {
    val cabeza = IntArray(mensajes.size) { it }
    var i = 0
    while (i < mensajes.size) {
        if (!esFotoDeAlbum(mensajes[i])) { i++; continue }
        var j = i
        while (j + 1 < mensajes.size) {
            val a = mensajes[j]
            val b = mensajes[j + 1]
            val sigue = esFotoDeAlbum(b) &&
                b.outgoing == a.outgoing && b.remitente == a.remitente &&
                b.createdAt >= a.createdAt && b.createdAt - a.createdAt < SEGUNDOS_ALBUM &&
                b.attachment!!.pie.isBlank() && b.replyTo == null && b.id !in cortes &&
                diaDe(b.createdAt) == diaDe(a.createdAt)
            if (!sigue) break
            j++
        }
        for (k in i..j) cabeza[k] = i
        i = j + 1
    }
    return cabeza
}

/** El estado que enseña el álbum: si alguna falló o sigue en cola, eso; si no, el de la última. */
internal fun estadoDeAlbum(album: List<MessageUi>): MessageState {
    val estados = album.map { it.state }
    return when {
        MessageState.FAILED in estados -> MessageState.FAILED
        MessageState.PERDIDO in estados -> MessageState.PERDIDO
        MessageState.PENDING in estados -> MessageState.PENDING
        MessageState.SENT_UNCONFIRMED in estados -> MessageState.SENT_UNCONFIRMED
        else -> album.last().state
    }
}

/** El hueco entre fotos del álbum. */
private val HUECO = 2.dp

/**
 * La cuadrícula del álbum, de [ancho]: 2 = lado a lado; 3 = una grande a la
 * izquierda y dos apiladas; 4 = 2×2; más de 4 = 2×2 con «+N» sobre la cuarta
 * (N = las que no se ven más esa). Tocar una abre el visor en ella; clic
 * derecho o pulsación larga, el menú de ESA foto.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CuadriculaAlbum(
    servicios: ServiciosEscritorio,
    album: List<MessageUi>,
    ancho: Dp,
    seleccionActiva: Boolean,
    alVer: (MessageUi) -> Unit,
    alMenu: (MessageUi) -> Unit,
    alAlternarSeleccion: (MessageUi) -> Unit,
    /** El menú de cada foto, anclado a su celda. */
    menuDe: @Composable (MessageUi) -> Unit,
) {
    val mitad = (ancho - HUECO) / 2
    @Composable
    fun Celda(m: MessageUi, w: Dp, h: Dp, mas: Int = 0) {
        val a = m.attachment ?: return
        Box(
            Modifier.size(w, h).clip(RoundedCornerShape(10.dp))
                .onClick(matcher = PointerMatcher.mouse(PointerButton.Secondary)) { alMenu(m) }
                .combinedClickable(
                    onClick = { if (seleccionActiva) alAlternarSeleccion(m) else alVer(m) },
                    onLongClick = { if (seleccionActiva) alAlternarSeleccion(m) else alMenu(m) },
                ),
        ) {
            MiniaturaFoto(servicios, a, alVer = {}, generico = {}, compacta = true, conClic = false)
            if (mas > 0) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                    Text("+$mas", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
            menuDe(m)
        }
    }
    when (album.size) {
        2 -> Row(horizontalArrangement = Arrangement.spacedBy(HUECO)) {
            Celda(album[0], mitad, mitad); Celda(album[1], mitad, mitad)
        }
        3 -> Row(horizontalArrangement = Arrangement.spacedBy(HUECO)) {
            Celda(album[0], mitad, ancho - HUECO)
            Column(verticalArrangement = Arrangement.spacedBy(HUECO)) {
                Celda(album[1], mitad, mitad); Celda(album[2], mitad, mitad)
            }
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(HUECO)) {
            Row(horizontalArrangement = Arrangement.spacedBy(HUECO)) {
                Celda(album[0], mitad, mitad); Celda(album[1], mitad, mitad)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(HUECO)) {
                Celda(album[2], mitad, mitad)
                Celda(album[3], mitad, mitad, mas = if (album.size > 4) album.size - 3 else 0)
            }
        }
    }
}
