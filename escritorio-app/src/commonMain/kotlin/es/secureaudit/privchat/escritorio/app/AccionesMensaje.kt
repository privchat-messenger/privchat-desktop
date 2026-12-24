package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import es.secureaudit.privchat.escritorio.app.recursos.cuaderno_poner
import es.secureaudit.privchat.escritorio.app.recursos.cuaderno_cambiar
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.sp
import es.secureaudit.privchat.escritorio.app.recursos.ic_seleccion
import es.secureaudit.privchat.escritorio.app.recursos.msg_select_messages
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import es.secureaudit.privchat.escritorio.app.recursos.canal_unirse_desde_mensaje
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_usar_desde_mensaje
import es.secureaudit.privchat.escritorio.app.recursos.msg_select_text
import es.secureaudit.privchat.escritorio.app.recursos.ic_unirse
import es.secureaudit.privchat.escritorio.app.recursos.ic_texto
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.GrupoUi
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.*
import es.secureaudit.privchat.escritorio.app.recursos.adjunto_guardar
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.delete_msg_text
import es.secureaudit.privchat.escritorio.app.recursos.eliminar_todos_texto
import es.secureaudit.privchat.escritorio.app.recursos.eliminar_todos_titulo
import es.secureaudit.privchat.escritorio.app.recursos.delete_msg_title
import es.secureaudit.privchat.escritorio.app.recursos.delete_note_text
import es.secureaudit.privchat.escritorio.app.recursos.delete_note_title
import es.secureaudit.privchat.escritorio.app.recursos.forward_none
import es.secureaudit.privchat.escritorio.app.recursos.forward_title
import es.secureaudit.privchat.escritorio.app.recursos.group_reply_private
import es.secureaudit.privchat.escritorio.app.recursos.msg_cancelar_envio
import es.secureaudit.privchat.escritorio.app.recursos.msg_copy
import es.secureaudit.privchat.escritorio.app.recursos.msg_delete
import es.secureaudit.privchat.escritorio.app.recursos.msg_desfijar
import es.secureaudit.privchat.escritorio.app.recursos.msg_editar
import es.secureaudit.privchat.escritorio.app.recursos.msg_eliminar_todos
import es.secureaudit.privchat.escritorio.app.recursos.msg_enviar_ahora
import es.secureaudit.privchat.escritorio.app.recursos.msg_fijar
import es.secureaudit.privchat.escritorio.app.recursos.msg_forward
import es.secureaudit.privchat.escritorio.app.recursos.msg_pendiente
import es.secureaudit.privchat.escritorio.app.recursos.msg_quitar_pendiente
import es.secureaudit.privchat.escritorio.app.recursos.msg_recordar
import es.secureaudit.privchat.escritorio.app.recursos.msg_reply
import es.secureaudit.privchat.escritorio.app.recursos.recordatorio_titulo
import es.secureaudit.privchat.escritorio.app.recursos.recordatorio_en_1h
import es.secureaudit.privchat.escritorio.app.recursos.recordatorio_en_3h
import es.secureaudit.privchat.escritorio.app.recursos.recordatorio_manana
import es.secureaudit.privchat.escritorio.app.recursos.recordatorio_quitar
import es.secureaudit.privchat.escritorio.app.recursos.ic_borrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_copiar
import es.secureaudit.privchat.escritorio.app.recursos.ic_fijado
import es.secureaudit.privchat.escritorio.app.recursos.ic_guardar
import es.secureaudit.privchat.escritorio.app.recursos.ic_identidad
import es.secureaudit.privchat.escritorio.app.recursos.ic_marca
import es.secureaudit.privchat.escritorio.app.recursos.ic_reenviar
import es.secureaudit.privchat.escritorio.app.recursos.group_resend_to
import es.secureaudit.privchat.escritorio.app.recursos.ic_renombrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_responder
import es.secureaudit.privchat.escritorio.app.recursos.ic_temporizador
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** Los mismos seis de la app, en el mismo orden. */
private val EMOJIS = listOf("👍", "❤️", "😂", "😮", "😢", "🙏")

/**
 * Lo que se puede hacer con **un** mensaje. Es la misma lista que en el
 * telefono, y cada opcion aparece solo cuando tiene sentido: editar y
 * «eliminar para todos» solo en lo propio; «enviar ahora» solo en lo
 * programado; guardar solo si hay adjunto.
 *
 * Las dos irreversibles --eliminar para todos, y eliminar aqui-- pasan por una
 * confirmacion que dice **que** pasa, no «¿seguro?».
 */
@Composable
fun MenuMensaje(
    servicios: ServiciosEscritorio,
    m: MessageUi,
    chatId: String,
    esGrupo: Boolean,
    grupo: GrupoUi?,
    expandido: Boolean,
    alCerrar: () -> Unit,
    onResponder: (MessageUi) -> Unit,
    onEditar: (MessageUi) -> Unit,
    onReenviar: (MessageUi) -> Unit,
    onEliminar: (MessageUi, Boolean) -> Unit,
    onRecordatorio: (MessageUi) -> Unit,
    onGuardarAdjunto: (MessageUi) -> Unit,
    onPrivado: (MessageUi) -> Unit = {},
    /** «Seleccionar mensajes» (Android): entra en el modo de seleccion con este marcado. */
    onSeleccionar: (MessageUi) -> Unit = {},
    /** Mis notas: no hay otro extremo al que pedirle nada, y una nota puede tener fecha. */
    esNotas: Boolean = false,
    onFecha: (MessageUi) -> Unit = {},
    /** Grupo: mandar otra vez mi mensaje a quien no lo recibió (`group_resend_to`, como Android). */
    onReenviarCopia: ((MessageUi) -> Unit)? = null,
) {
    val portapapeles = LocalClipboardManager.current
    val ambito = rememberCoroutineScope()
    /** El enlace de malla propia que se va a usar desde este mensaje (O57). */
    var usandoMalla by remember(m.id) { mutableStateOf<String?>(null) }
    usandoMalla?.let { enlace ->
        val contacto = servicios.engine.state.value.contacts.firstOrNull { it.peerId == chatId }
        if (contacto == null) usandoMalla = null
        else UsarMallaDesdeMensajePc(servicios, contacto, enlace) { usandoMalla = null }
    }
    fun enFondo(bloque: () -> Unit) {
        alCerrar()
        ambito.launch { withContext(Dispatchers.IO) { runCatching(bloque) } }
    }
    // «Seleccionar texto» (Android): el texto solo, en un dialogo donde se puede marcar un trozo.
    var seleccionando by remember { mutableStateOf(false) }
    if (seleccionando) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { seleccionando = false },
            text = { SelectionContainer { Text(m.body) } },
            confirmButton = { TextButton(onClick = { seleccionando = false }) { Text(stringResource(Res.string.cerrar)) } },
        )
    }

    // Una lapida no se reacciona, ni se edita, ni se reenvia: ya no hay
    // mensaje, solo su hueco.
    val esLapida = m.borradoRemoto || m.borradoPorOtro
    val puedoReaccionar = !esLapida && (!esGrupo || Permisos.puedeReaccionar(grupo))
    // Android no ofrece editar ni «eliminar para todos» en un texto programado:
    // aún no ha salido, y lo que hay que hacer con él es enviarlo o cancelarlo.
    val programado = m.state == MessageState.PROGRAMADO
    val puedoEditar = m.outgoing && !esLapida && !programado && m.encuesta == null &&
        m.body.isNotBlank() && m.attachment == null && (!esGrupo || Permisos.puedeEditar(grupo))

    // El orden es EL DE ANDROID (ChatScreen, menú del mensaje), que es la
    // referencia de todo (O51): responder, [en privado], seleccionar, [enviar
    // ahora, cancelar envío], fijar, pendiente, recordar, [fecha], [editar,
    // eliminar para todos], reacciones, copiar, seleccionar texto, guardar,
    // unirse al canal, malla propia, reenviar, borrar.
    DropdownMenu(expanded = expandido, onDismissRequest = alCerrar) {
        DropdownMenuItem(
            leadingIcon = { IconoPc(Res.drawable.ic_responder, stringResource(Res.string.msg_reply)) },
            text = { Text(stringResource(Res.string.msg_reply)) },
            onClick = { alCerrar(); onResponder(m) },
        )
        // En un grupo, contestarle a UNA persona sin que lo vean los demas
        // (en Android, justo debajo de «Responder» en el menú del grupo).
        if (esGrupo && !m.outgoing && m.remitente != null) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_identidad, stringResource(Res.string.group_reply_private)) },
                text = { Text(stringResource(Res.string.group_reply_private)) },
                onClick = { alCerrar(); onPrivado(m) },
            )
        }
        DropdownMenuItem(
            leadingIcon = { IconoPc(Res.drawable.ic_seleccion, stringResource(Res.string.msg_select_messages)) },
            text = { Text(stringResource(Res.string.msg_select_messages)) },
            onClick = { alCerrar(); onSeleccionar(m) },
        )
        // Un texto programado: enviarlo ya o cancelarlo, arriba como en Android.
        if (programado) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_reenviar, stringResource(Res.string.msg_enviar_ahora)) },
                text = { Text(stringResource(Res.string.msg_enviar_ahora)) },
                onClick = { enFondo { servicios.engine.enviarProgramadoAhora(m.id) } },
            )
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_borrar, stringResource(Res.string.msg_cancelar_envio)) },
                text = { Text(stringResource(Res.string.msg_cancelar_envio), color = MaterialTheme.colorScheme.error) },
                onClick = { enFondo { servicios.engine.cancelarProgramado(m.id) } },
            )
        }
        DropdownMenuItem(
            leadingIcon = { IconoPc(Res.drawable.ic_fijado, stringResource(Res.string.msg_desfijar)) },
            text = { Text(stringResource(if (m.fijado) Res.string.msg_desfijar else Res.string.msg_fijar)) },
            onClick = { enFondo { servicios.engine.setMensajeFijado(m.id, !m.fijado) } },
        )
        DropdownMenuItem(
            leadingIcon = { IconoPc(Res.drawable.ic_marca, stringResource(Res.string.msg_quitar_pendiente)) },
            text = { Text(stringResource(if (m.pendiente) Res.string.msg_quitar_pendiente else Res.string.msg_pendiente)) },
            onClick = { enFondo { servicios.engine.setMensajePendiente(m.id, !m.pendiente) } },
        )
        DropdownMenuItem(
            leadingIcon = { IconoPc(Res.drawable.ic_temporizador, stringResource(Res.string.msg_recordar)) },
            text = { Text(stringResource(Res.string.msg_recordar)) },
            onClick = { alCerrar(); onRecordatorio(m) },
        )
        if (esGrupo && m.outgoing && onReenviarCopia != null) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_reenviar, stringResource(Res.string.group_resend_to)) },
                text = { Text(stringResource(Res.string.group_resend_to)) },
                onClick = { alCerrar(); onReenviarCopia(m) },
            )
        }
        if (esNotas && !esLapida) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_calendario, stringResource(Res.string.agenda_poner_fecha)) },
                text = { Text(stringResource(if (m.agenda == null) Res.string.agenda_poner_fecha else Res.string.agenda_cambiar_fecha)) },
                onClick = { alCerrar(); onFecha(m) },
            )
            // El cuaderno de la nota (docs/diseno-diario-notas.md §8.2).
            LocalCuadernos.current?.let { cuadernos ->
                DropdownMenuItem(
                    leadingIcon = {
                        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier.size(12.dp).clip(CircleShape)
                                    .background(COLORES_ETIQUETA.getOrNull(m.etiqueta - 1) ?: MaterialTheme.colorScheme.onSurfaceVariant),
                            )
                        }
                    },
                    text = { Text(stringResource(if (m.etiqueta == 0) Res.string.cuaderno_poner else Res.string.cuaderno_cambiar)) },
                    onClick = { alCerrar(); cuadernos.alElegir(m) },
                )
            }
        }
        // Editar: solo lo propio, solo texto, nunca una lapida ni una
        // encuesta, y solo si el permiso de edicion del grupo esta abierto.
        if (puedoEditar) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_renombrar, stringResource(Res.string.msg_editar)) },
                text = { Text(stringResource(Res.string.msg_editar)) },
                onClick = { alCerrar(); onEditar(m) },
            )
        }
        // «Eliminar para todos» tambien lo puede pedir un admin o un moderador
        // sobre el mensaje de otro: es lo que hace que moderar sirva de algo.
        if (!esNotas && !esLapida && !programado && Permisos.puedeEliminarParaTodos(if (esGrupo) grupo else null, m.outgoing)) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_borrar, stringResource(Res.string.msg_eliminar_todos)) },
                text = { Text(stringResource(Res.string.msg_eliminar_todos), color = MaterialTheme.colorScheme.error) },
                onClick = { alCerrar(); onEliminar(m, true) },
            )
        }
        if (puedoReaccionar) {
            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                EMOJIS.forEach { emoji ->
                    TextoEmoji(
                        emoji,
                        22.sp,
                        Modifier
                            .clickable {
                                enFondo {
                                    if (esGrupo) servicios.engine.reaccionarEnGrupo(chatId, m.id, emoji)
                                    else servicios.engine.reaccionar(chatId, m.id, emoji)
                                }
                            }
                            .padding(horizontal = 4.dp),
                    )
                }
            }
        }
        // Copiar y seleccionar solo con texto: en un adjunto el cuerpo es el
        // nombre del fichero (Android, igual).
        // Con traducción (docs/diseno-traduccion-chats.md §7.2 y §8.1): «Copiar
        // original» y «Copiar traducción». Todo lo demás de este menú —responder,
        // reenviar, seleccionar texto, unirse, la malla— usa siempre `m`, el original.
        val aTraducir = queTraducirDe(m)
        val traducida = aTraducir?.let { LocalTraduccionChat.current?.hechas?.get(m.id to it.first) }
        if (m.attachment == null && m.body.isNotBlank()) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_copiar, stringResource(Res.string.msg_copy)) },
                text = { Text(stringResource(if (traducida != null) Res.string.trad_copiar_original else Res.string.msg_copy)) },
                onClick = { portapapeles.setText(AnnotatedString(m.body)); alCerrar() },
            )
        } else if (traducida != null && aTraducir != null) {
            // El pie de una foto o el texto de un adjunto, que sin traducción no se copia desde aquí.
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_copiar, stringResource(Res.string.trad_copiar_original)) },
                text = { Text(stringResource(Res.string.trad_copiar_original)) },
                onClick = { portapapeles.setText(AnnotatedString(aTraducir.second)); alCerrar() },
            )
        }
        if (traducida != null) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_copiar, stringResource(Res.string.trad_copiar_traduccion)) },
                text = { Text(stringResource(Res.string.trad_copiar_traduccion)) },
                onClick = { portapapeles.setText(AnnotatedString(traducida.texto)); alCerrar() },
            )
        }
        if (m.attachment == null && m.body.isNotBlank()) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_texto, stringResource(Res.string.msg_select_text)) },
                text = { Text(stringResource(Res.string.msg_select_text)) },
                onClick = { alCerrar(); seleccionando = true },
            )
        }
        // Guardar el adjunto: tras copiar y antes de reenviar, como en Android.
        m.attachment?.takeIf { !it.unaVez && !it.enCurso }?.let {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_guardar, stringResource(Res.string.msg_save)) },
                text = { Text(stringResource(Res.string.msg_save)) },
                onClick = { alCerrar(); onGuardarAdjunto(m) },
            )
        }
        if (m.attachment == null && es.secureaudit.p2pmsg.protocol.Canal.pareceInvitacion(m.body)) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_unirse, stringResource(Res.string.canal_unirse_desde_mensaje)) },
                text = { Text(stringResource(Res.string.canal_unirse_desde_mensaje)) },
                onClick = { enFondo { servicios.canales.suscribirse(m.body.trim()) } },
            )
        }
        // Un mensaje del contacto con el enlace de una malla propia (docs/diseno-meshtastic.md §21).
        if (m.attachment == null && !m.outgoing && !esGrupo && m.body.contains(es.secureaudit.privchat.malla.MallaPropia.PREFIJO)) {
            val nombre = servicios.engine.state.value.contacts.firstOrNull { it.peerId == chatId }?.name ?: ""
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_red, stringResource(Res.string.malla_propia_usar_desde_mensaje, nombre)) },
                text = { Text(stringResource(Res.string.malla_propia_usar_desde_mensaje, nombre)) },
                // O57: se pregunta y se dice el resultado (UsarMallaDesdeMensajePc), como Android.
                onClick = { alCerrar(); usandoMalla = m.body },
            )
        }
        // Reenviar, **solo si se puede**: el motor se niega a reenviar una foto
        // de un solo uso o una que aun esta llegando.
        val adjunto = m.attachment
        if (adjunto == null || (!adjunto.unaVez && !adjunto.enCurso)) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(Res.drawable.ic_reenviar, stringResource(Res.string.msg_forward)) },
                text = { Text(stringResource(Res.string.msg_forward)) },
                onClick = { alCerrar(); onReenviar(m) },
            )
        }
        DropdownMenuItem(
            leadingIcon = { IconoPc(Res.drawable.ic_borrar, stringResource(Res.string.msg_delete)) },
            text = { Text(stringResource(Res.string.msg_delete), color = MaterialTheme.colorScheme.error) },
            onClick = { alCerrar(); onEliminar(m, false) },
        )
    }
}

/**
 * La confirmacion de borrar. Dice **que** desaparece y **donde**: no es lo
 * mismo quitarlo de aqui que pedirle al otro extremo que lo quite del suyo.
 */
@Composable
fun DialogoEliminar(
    servicios: ServiciosEscritorio,
    m: MessageUi,
    chatId: String,
    paraTodos: Boolean,
    // En Mis notas no hay «otro extremo»: la nota se borra y ya.
    esNotas: Boolean = false,
    alCerrar: () -> Unit,
) {
    val ambito = rememberCoroutineScope()
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        // **Cada rama con su texto.** No son lo mismo, y confirmarlas con la
        // misma frase hacia que «eliminar para todos» se pulsara leyendo «se
        // borra solo en este dispositivo»: exactamente lo contrario de lo que
        // hace. Una accion irreversible y de cable no se confirma con una
        // frase que no es verdad.
        title = {
            Text(
                stringResource(
                    when {
                        paraTodos -> Res.string.eliminar_todos_titulo
                        esNotas -> Res.string.delete_note_title
                        else -> Res.string.delete_msg_title
                    },
                ),
            )
        },
        text = {
            Text(
                stringResource(
                    when {
                        paraTodos -> Res.string.eliminar_todos_texto
                        esNotas -> Res.string.delete_note_text
                        else -> Res.string.delete_msg_text
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
            )
        },
        confirmButton = {
            TextButton(onClick = {
                ambito.launch {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            if (paraTodos) servicios.engine.eliminarParaTodos(chatId, m.id)
                            else servicios.engine.deleteMessage(m.id)
                        }
                    }
                    alCerrar()
                }
            }) {
                Text(
                    stringResource(if (paraTodos) Res.string.msg_eliminar_todos else Res.string.msg_delete),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * El recordatorio: cuatro plazos y quitarlo. Sin selector de fecha a proposito
 * --lo que se usa de verdad son «dentro de un rato» y «manana»--, y el que
 * quiera una hora exacta tiene «programar» para lo que va a escribir.
 */
@Composable
fun DialogoRecordatorio(servicios: ServiciosEscritorio, m: MessageUi, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope()
    fun poner(cuando: Double?) {
        ambito.launch {
            withContext(Dispatchers.IO) { runCatching { servicios.engine.setRecordatorio(m.id, cuando) } }
            alCerrar()
        }
    }
    val ahora = ahoraMs() / 1000.0
    // Con fecha libre (docs/diseno-calendario-notas.md §8.1): los plazos fijos
    // siguen, y debajo el selector para quien quiere un dia y una hora.
    var conFecha by remember { mutableStateOf(false) }
    if (conFecha) {
        MomentoDialog(
            titulo = stringResource(Res.string.recordatorio_titulo),
            onElegir = { poner(it.toDouble()) },
            onDismiss = alCerrar,
        )
        return
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.recordatorio_titulo)) },
        text = {
            Column {
                TextButton(onClick = { poner(ahora + 3600) }) {
                    Text(stringResource(Res.string.recordatorio_en_1h))
                }
                TextButton(onClick = { poner(ahora + 3 * 3600) }) {
                    Text(stringResource(Res.string.recordatorio_en_3h))
                }
                TextButton(onClick = { poner(manana9()) }) {
                    Text(stringResource(Res.string.recordatorio_manana))
                }
                TextButton(onClick = { conFecha = true }) {
                    Text(stringResource(Res.string.agenda_elegir_fecha))
                }
                if (m.recordatorio != null) {
                    TextButton(onClick = { poner(null) }) {
                        Text(stringResource(Res.string.recordatorio_quitar), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** Manana a las nueve, en la zona horaria de este ordenador. */

/** A quien se reenvia: la lista de contactos, sin el propio chat. */
@Composable
fun DialogoReenviar(
    servicios: ServiciosEscritorio,
    /** Uno o varios (modo seleccion), en orden de conversacion: es como el otro lo va a leer. */
    mensajes: List<MessageUi>,
    contactos: List<ContactUi>,
    alCerrar: () -> Unit,
) {
    val ambito = rememberCoroutineScope()
    // Sin sesion el reenvio **lanza**, y el dialogo se cerraria dejando la
    // sensacion de que se ha enviado. Quien no puede recibir no sale en la
    // lista, que es mas honrado que dejarlo salir y fallar en silencio.
    val candidatos = contactos.filter {
        !it.caducado && !it.bloqueado && it.tieneSesion && !it.pendienteClaves && !it.sesionRota
    }
    // §19.9 (O117): la píldora de buscar, con el filtro sin tildes del chat.
    var filtro by remember { mutableStateOf("") }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.forward_title)) },
        text = {
            if (candidatos.isEmpty()) {
                Text(stringResource(Res.string.forward_none), style = MaterialTheme.typography.bodySmall)
            } else {
                Column {
                PildoraBuscar(filtro, { filtro = it }, alCerrar = null, sombra = false, autoFoco = false, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Column(modifier = Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    candidatos.filter { coincideNombre(it.name, filtro) }.forEach { c ->
                        TextButton(onClick = {
                            ambito.launch {
                                withContext(Dispatchers.IO) {
                                    for (m in mensajes) {
                                        runCatching {
                                            val adjunto = m.attachment
                                            if (adjunto != null) servicios.engine.reenviarAdjunto(adjunto.id, c.peerId)
                                            else servicios.engine.sendText(c.peerId, m.body)
                                        }
                                    }
                                }
                                alCerrar()
                            }
                        }) { Text(c.name) }
                    }
                }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } },
    )
    Spacer(Modifier.height(0.dp))
}
