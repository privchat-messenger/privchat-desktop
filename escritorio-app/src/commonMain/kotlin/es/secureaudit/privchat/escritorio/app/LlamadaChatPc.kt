package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono_tachado
import es.secureaudit.privchat.escritorio.app.recursos.ic_telefono
import es.secureaudit.privchat.escritorio.app.recursos.llamada_colgar
import es.secureaudit.privchat.escritorio.app.recursos.llamada_microfono
import es.secureaudit.privchat.escritorio.app.recursos.sala_volver
import es.secureaudit.privchat.llamada.EstadoLlamada
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * El chat durante una llamada 1:1, de voz o de vídeo (01-12-2026; el usuario: «en las llamadas y videollamadas 1:1 no
 * tengo chat y es necesario por si acaso»). Como la sala (SalasPc.kt), sin mensajes ni cable nuevos: el botón «Chat»
 * abre la conversación de siempre con ese contacto **sin colgar**. En el PC con sitio, a su lado; en el teléfono (o en
 * una ventana estrecha) la llamada se recoge en una barra arriba y debajo queda el chat; al volver, la llamada está como
 * estaba (vídeo, mi recuadro y altavoz no se tocan: la pantalla de la llamada no sale de la composición).
 */
internal object LlamadaChatPc {
    /** Hay una llamada 1:1 en curso (lo pone [CapaLlamada]). */
    var activa by mutableStateOf(false)

    /** El chat abierto al lado de la llamada (PC con sitio). */
    var conChat by mutableStateOf(false)

    /** La llamada recogida en su barra, con la app (el chat) debajo. */
    var minimizada by mutableStateOf(false)

    /** Hasta dónde se han visto los mensajes del otro (su `createdAt`): los que llegan después, en el globo. */
    var vistoHasta by mutableStateOf(Double.NaN)

    fun reiniciar() {
        activa = false
        conChat = false
        minimizada = false
        vistoHasta = Double.NaN
    }
}

/** Cuántos mensajes del otro han llegado sin verse durante la llamada. */
internal fun sinLeerEnLlamada(mensajes: List<es.secureaudit.privchat.chat.MessageUi>, vistoHasta: Double): Int =
    if (vistoHasta.isNaN()) 0 else mensajes.count { !it.outgoing && it.createdAt > vistoHasta }

/** La llamada 1:1 en curso con su chat: al lado, o recogida en la barra con el chat debajo. */
@Composable
internal fun LlamadaConSuChatPc(servicios: ServiciosEscritorio, e: EstadoLlamada.EnCurso, bloqueada: Boolean) {
    val estadoMotor by servicios.engine.state.collectAsState()
    val mensajes = estadoMotor.messages(e.peerId)
    val minimizada = LlamadaChatPc.minimizada
    // Al empezar, lo que ya había está visto; con el chat delante (al lado o debajo), todo lo que llega también.
    val ultimo = mensajes.maxOfOrNull { it.createdAt } ?: 0.0
    LaunchedEffect(e.peerId, e.desdeMs) {
        LlamadaChatPc.activa = true
        if (LlamadaChatPc.vistoHasta.isNaN()) LlamadaChatPc.vistoHasta = ultimo
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cabeAlLado = !enTelefono && maxWidth >= ANCHO_MINIMO_SALA_CON_CHAT
        val conChat = LlamadaChatPc.conChat && cabeAlLado && !minimizada && !bloqueada
        val chatDelante = conChat || (minimizada && !bloqueada)
        LaunchedEffect(chatDelante, ultimo) { if (chatDelante) LlamadaChatPc.vistoHasta = maxOf(ultimo, LlamadaChatPc.vistoHasta.takeIf { !it.isNaN() } ?: 0.0) }
        // La ventana se estrecha con el chat al lado: pasa a la barra, con ese chat debajo.
        LaunchedEffect(cabeAlLado) {
            if (!cabeAlLado && LlamadaChatPc.conChat) {
                LlamadaChatPc.conChat = false
                ChatPedido.id = e.peerId
                LlamadaChatPc.minimizada = true
            }
        }
        if (!minimizada) CerrarTecladoAlAparecer(e.peerId)
        val alChat: (() -> Unit)? = if (bloqueada) {
            null
        } else {
            {
                if (cabeAlLado) {
                    LlamadaChatPc.conChat = !LlamadaChatPc.conChat
                } else {
                    ChatPedido.id = e.peerId
                    LlamadaChatPc.conChat = false
                    LlamadaChatPc.minimizada = true
                }
            }
        }
        Row(if (minimizada) Modifier.requiredSize(0.dp).clipToBounds() else Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                PantallaLlamadaPc(servicios, e, alChat = alChat, sinLeer = if (chatDelante) 0 else sinLeerEnLlamada(mensajes, LlamadaChatPc.vistoHasta))
            }
            if (conChat) {
                Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                Box(Modifier.width(ANCHO_CHAT_EN_SALA).fillMaxHeight().testTag("chat-de-la-llamada")) { ChatDeLaLlamadaPc(servicios, e.peerId) }
            }
        }
        if (minimizada) BarraLlamadaPc(servicios, e)
    }
}

/** El chat del otro, al lado de la llamada: la conversación de siempre. */
@Composable
private fun ChatDeLaLlamadaPc(servicios: ServiciosEscritorio, peerId: String) {
    val estado by servicios.engine.state.collectAsState()
    val contacto = estado.contact(peerId) ?: return
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Conversacion(
            servicios = servicios, chatId = peerId, esGrupo = false,
            soloLectura = contacto.caducado || contacto.bloqueado || !contacto.tieneSesion || contacto.pendienteClaves || contacto.sesionRota,
            mensajes = estado.messages(peerId), contacto = contacto, contactos = estado.contacts,
            // Ir a otro chat: la llamada se recoge y se abre debajo.
            alAbrirChat = { id -> ChatPedido.id = id; LlamadaChatPc.conChat = false; LlamadaChatPc.minimizada = true },
        )
    }
}

/**
 * La llamada recogida: una barra fija arriba con la app debajo (como la de la sala). Con quién, el tiempo, el micrófono,
 * colgar y «Volver» (también se vuelve tocando la barra).
 */
@Composable
private fun BarraLlamadaPc(servicios: ServiciosEscritorio, e: EstadoLlamada.EnCurso) {
    val estadoMotor by servicios.engine.state.collectAsState()
    val nombre = estadoMotor.contact(e.peerId)?.name ?: e.peerId.take(8)
    val g = servicios.llamadas
    val ambito = rememberCoroutineScope()
    val volver = { LlamadaChatPc.minimizada = false }
    Row(
        Modifier.fillMaxWidth()
            .background(FondoLlamadaPc)
            .clickable(onClick = volver)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .height(ALTO_BARRA_SALA)
            .padding(start = 14.dp, end = 4.dp)
            .testTag("barra-de-llamada"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(VerdeHablaPc))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(nombre, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(cronometro(e.desdeMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1)
        }
        IconButton(onClick = { ambito.launch(Dispatchers.IO) { runCatching { g.silenciar(!e.silenciado) } } }) {
            IconoPc(
                if (e.silenciado) Res.drawable.ic_microfono_tachado else Res.drawable.ic_microfono,
                stringResource(Res.string.llamada_microfono), tamano = 20.dp, color = Color.White,
            )
        }
        IconButton(onClick = { ambito.launch(Dispatchers.IO) { runCatching { g.colgar() } } }) {
            Box(Modifier.size(30.dp).clip(CircleShape).background(RojoColgarPc), contentAlignment = Alignment.Center) {
                IconoPc(Res.drawable.ic_telefono, stringResource(Res.string.llamada_colgar), modifier = Modifier.rotate(135f), tamano = 18.dp, color = Color.White)
            }
        }
        TextButton(onClick = volver, modifier = Modifier.testTag("volver-a-la-llamada")) {
            Text(stringResource(Res.string.sala_volver), color = Color.White, maxLines = 1)
        }
    }
}

/** Solo pruebas (02-12): forzar que este aparato tenga micrófono o no. Null, lo que diga el sistema (siempre, en la app). */
internal object MicroDePrueba {
    var hay: Boolean? = null
}
