package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.EncuestaUi
import es.secureaudit.privchat.chat.GrupoUi
import es.secureaudit.privchat.chat.MiembroGrupoUi
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.chip_moderador
import es.secureaudit.privchat.escritorio.app.recursos.chip_pedido_admin
import es.secureaudit.privchat.escritorio.app.recursos.chip_propuesto
import es.secureaudit.privchat.escritorio.app.recursos.chip_solo_lectura
import es.secureaudit.privchat.escritorio.app.recursos.encuesta_cerrar
import es.secureaudit.privchat.escritorio.app.recursos.encuesta_cerrar_confirm
import es.secureaudit.privchat.escritorio.app.recursos.encuesta_nueva
import es.secureaudit.privchat.escritorio.app.recursos.encuesta_opcion
import es.secureaudit.privchat.escritorio.app.recursos.encuesta_pregunta
import es.secureaudit.privchat.escritorio.app.recursos.encuesta_varias
import es.secureaudit.privchat.escritorio.app.recursos.encuesta_votantes
import es.secureaudit.privchat.escritorio.app.recursos.group_admin_chip
import es.secureaudit.privchat.escritorio.app.recursos.group_delivered
import es.secureaudit.privchat.escritorio.app.recursos.group_expel
import es.secureaudit.privchat.escritorio.app.recursos.group_expel_confirm
import es.secureaudit.privchat.escritorio.app.recursos.group_member_nosession_chip
import es.secureaudit.privchat.escritorio.app.recursos.group_menu_add
import es.secureaudit.privchat.escritorio.app.recursos.group_menu_members
import es.secureaudit.privchat.escritorio.app.recursos.group_menu_propose
import es.secureaudit.privchat.escritorio.app.recursos.group_no_eligible
import es.secureaudit.privchat.escritorio.app.recursos.group_grande_nota
import es.secureaudit.privchat.escritorio.app.recursos.group_sin_capacidad
import androidx.compose.runtime.getValue
import es.secureaudit.privchat.escritorio.app.recursos.group_privacy_note
import es.secureaudit.privchat.escritorio.app.recursos.group_propose_note
import es.secureaudit.privchat.escritorio.app.recursos.group_you
import es.secureaudit.privchat.escritorio.app.recursos.grupo_crear
import es.secureaudit.privchat.escritorio.app.recursos.opciones
import es.secureaudit.privchat.escritorio.app.recursos.privado_sin_contacto
import es.secureaudit.privchat.escritorio.app.recursos.responder_en_privado
import es.secureaudit.privchat.escritorio.app.recursos.rol_hacer_moderador
import es.secureaudit.privchat.escritorio.app.recursos.rol_puede_escribir
import es.secureaudit.privchat.escritorio.app.recursos.rol_quitar_moderador
import es.secureaudit.privchat.escritorio.app.recursos.rol_solo_lectura
import es.secureaudit.privchat.escritorio.app.recursos.ic_escudo
import es.secureaudit.privchat.escritorio.app.recursos.ic_salir
import es.secureaudit.privchat.escritorio.app.recursos.ic_texto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.privchat.escritorio.app.recursos.ic_mas
import es.secureaudit.privchat.escritorio.app.recursos.group_resend_explain
import es.secureaudit.privchat.escritorio.app.recursos.group_resend_to
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import es.secureaudit.p2pmsg.protocol.Grupo
import es.secureaudit.p2pmsg.traduccion.IndiceTraduccion
import es.secureaudit.p2pmsg.protocol.TextPayload

/** El tope de un grupo en PrivChat: es del protocolo, no de la ventana. */
/** 2.15 (docs/diseno-grupos-200.md §2): el limite de producto vive en el protocolo, no aqui. */
private val TOPE_GRUPO = es.secureaudit.p2pmsg.protocol.Grupo.MAX_MIEMBROS_PRODUCTO

/**
 * 2.15 (§3.1): el aviso de SinCapacidadGrande con los nombres de quienes
 * tienen que actualizar. La plantilla viene ya resuelta de `stringResource`
 * (una corrutina no puede pedirla), y se rellena a mano.
 */
internal fun textoSinCapacidad(
    e: es.secureaudit.privchat.chat.SinCapacidadGrande,
    contactos: List<ContactUi>,
    plantilla: String,
): String {
    val nombres = e.peerIds.map { pid -> contactos.firstOrNull { it.peerId == pid }?.name ?: pid.take(8) }
    return plantilla.replace("%1${'$'}s", nombres.joinToString(", "))
}

/**
 * Quien esta en el grupo, con su papel, y lo que el admin --o un moderador--
 * puede hacer con cada uno.
 *
 * Las etiquetas dicen la verdad aunque sea incomoda: «sin sesion» significa que
 * a esa persona **todavia no le llega nada**, y callarlo haria creer que el
 * mensaje se entrego.
 */
@Composable
fun DialogoMiembros(servicios: ServiciosEscritorio, grupo: GrupoUi, alCerrar: () -> Unit) {
    var expulsando by remember { mutableStateOf<MiembroGrupoUi?>(null) }
    val ambito = rememberCoroutineScope()
    fun enFondo(bloque: () -> Unit) {
        ambito.launch { withContext(Dispatchers.IO) { runCatching(bloque) } }
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.group_menu_members)) },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(stringResource(Res.string.group_privacy_note), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                grupo.miembros.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Avatar(nombre = m.nombre ?: m.peerId, id = m.peerId, tamano = 30.dp)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.nombre ?: m.peerId.take(8), style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (m.esAdmin) Etiqueta(stringResource(Res.string.group_admin_chip))
                                if (m.moderador) Etiqueta(stringResource(Res.string.chip_moderador))
                                if (m.soloLectura) Etiqueta(stringResource(Res.string.chip_solo_lectura))
                                if (m.propuesto) Etiqueta(stringResource(Res.string.chip_propuesto))
                                if (m.peticionPendiente != null) Etiqueta(stringResource(Res.string.chip_pedido_admin))
                                if (!m.tieneSesion) {
                                    Etiqueta(
                                        stringResource(Res.string.group_member_nosession_chip),
                                        aviso = true,
                                    )
                                }
                            }
                        }
                        // Solo el admin reparte papeles: un moderador propone,
                        // no decide. Es lo que hace que la lista firmada siga
                        // teniendo un solo autor.
                        if (grupo.soyAdmin && !m.esAdmin) {
                            MenuMiembro(
                                m = m,
                                onModerador = { enFondo { servicios.engine.setModerador(grupo.groupId, m.peerId, it) } },
                                onSoloLectura = {
                                    enFondo { servicios.engine.setSoloLectura(grupo.groupId, m.peerId, it) }
                                },
                                onExpulsar = { expulsando = m },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } },
    )
    expulsando?.let { m ->
        DialogoConfirmar(
            titulo = stringResource(Res.string.group_expel),
            texto = stringResource(Res.string.group_expel_confirm, m.nombre ?: m.peerId.take(8)),
            confirmar = stringResource(Res.string.group_expel),
            alCerrar = { expulsando = null },
            alConfirmar = {
                enFondo { servicios.engine.expelMember(grupo.groupId, m.peerId) }
                expulsando = null
            },
        )
    }
}

@Composable
internal fun MenuMiembro(
    m: MiembroGrupoUi,
    onModerador: (Boolean) -> Unit,
    onSoloLectura: (Boolean) -> Unit,
    onExpulsar: () -> Unit,
) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { abierto = true }) {
            IconoYTexto(Res.drawable.ic_mas, stringResource(Res.string.opciones), estilo = MaterialTheme.typography.labelSmall)
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            DropdownMenuItem(
                                leadingIcon = { IconoPc(Res.drawable.ic_escudo, stringResource(Res.string.rol_quitar_moderador)) },
                text = {
                    Text(
                        stringResource(
                            if (m.moderador) Res.string.rol_quitar_moderador else Res.string.rol_hacer_moderador,
                        ),
                    )
                },
                onClick = { abierto = false; onModerador(!m.moderador) },
            )
            DropdownMenuItem(
                                leadingIcon = { IconoPc(Res.drawable.ic_texto, stringResource(Res.string.rol_puede_escribir)) },
                text = {
                    Text(
                        stringResource(
                            if (m.soloLectura) Res.string.rol_puede_escribir else Res.string.rol_solo_lectura,
                        ),
                    )
                },
                onClick = { abierto = false; onSoloLectura(!m.soloLectura) },
            )
            DropdownMenuItem(
                                leadingIcon = { IconoPc(Res.drawable.ic_salir, stringResource(Res.string.group_expel)) },
                text = { Text(stringResource(Res.string.group_expel), color = MaterialTheme.colorScheme.error) },
                onClick = { abierto = false; onExpulsar() },
            )
        }
    }
}

@Composable
internal fun Etiqueta(texto: String, aviso: Boolean = false) {
    Text(
        texto,
        style = MaterialTheme.typography.labelSmall,
        color = if (aviso) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .padding(horizontal = 4.dp),
    )
}

/**
 * Anadir gente. El admin **anade**; un moderador solo puede **proponer**, y el
 * texto lo dice para que nadie crea que ya esta dentro.
 */
@Composable
fun DialogoAnadirMiembros(
    servicios: ServiciosEscritorio,
    grupo: GrupoUi,
    contactos: List<ContactUi>,
    alCerrar: () -> Unit,
) {
    val elegidos = remember { mutableStateListOf<String>() }
    val ambito = rememberCoroutineScope()
    // 2.15 (§3.1): el aviso de quien tiene que actualizar, si el motor lo rechaza.
    var aviso by remember { mutableStateOf<String?>(null) }
    val plantillaSinCapacidad = stringResource(Res.string.group_sin_capacidad)
    // Los que **estan**: quien se fue ya no ocupa sitio, y contarlo decia que
    // el grupo estaba lleno cuando el motor habria aceptado a alguien mas.
    val activos = grupo.miembros.filter { it.estado == "activo" }
    val dentro = grupo.miembros.map { it.peerId }.toSet()
    val candidatos = contactos.filter { !it.esPropio && !it.caducado && it.peerId !in dentro }
    val hueco = TOPE_GRUPO - activos.size
    // §19.9 (O117): la píldora de buscar, con el filtro sin tildes del chat.
    var filtro by remember { mutableStateOf("") }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = {
            Text(stringResource(if (grupo.soyAdmin) Res.string.group_menu_add else Res.string.group_menu_propose))
        },
        text = {
            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (!grupo.soyAdmin) {
                    Text(stringResource(Res.string.group_propose_note), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                }
                if (candidatos.isEmpty()) {
                    Text(stringResource(Res.string.group_no_eligible), style = MaterialTheme.typography.bodySmall)
                }
                if (!grupo.grande) {
                    Text(stringResource(Res.string.group_grande_nota), style = MaterialTheme.typography.labelSmall)
                }
                aviso?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
                if (candidatos.isNotEmpty()) {
                    PildoraBuscar(filtro, { filtro = it }, alCerrar = null, sombra = false, autoFoco = false, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                }
                candidatos.filter { coincideNombre(it.name, filtro) }.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = c.peerId in elegidos,
                            enabled = c.peerId in elegidos || elegidos.size < hueco,
                            onCheckedChange = {
                                if (c.peerId in elegidos) elegidos.remove(c.peerId) else elegidos.add(c.peerId)
                            },
                        )
                        Text(c.name, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = elegidos.isNotEmpty(),
                onClick = {
                    val lista = elegidos.toList()
                    ambito.launch {
                        val fallo = withContext(Dispatchers.IO) {
                            runCatching {
                                if (grupo.soyAdmin) {
                                    servicios.engine.addMembersToGroup(grupo.groupId, lista)
                                } else {
                                    lista.forEach { servicios.engine.proponerMiembro(grupo.groupId, it) }
                                }
                            }.exceptionOrNull()
                        }
                        // 2.15 (§3.1): quienes tienen que actualizar, por su nombre.
                        if (fallo is es.secureaudit.privchat.chat.SinCapacidadGrande) {
                            aviso = textoSinCapacidad(fallo, contactos, plantillaSinCapacidad)
                        } else {
                            alCerrar()
                        }
                    }
                },
            ) { Text(stringResource(Res.string.grupo_crear)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** Una encuesta nueva: pregunta y hasta seis opciones, como en el telefono. */
@Composable
fun DialogoEncuesta(servicios: ServiciosEscritorio, groupId: String, alCerrar: () -> Unit) {
    var pregunta by remember { mutableStateOf("") }
    val opciones = remember { mutableStateListOf("", "") }
    var multiple by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.encuesta_nueva)) },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = pregunta,
                    onValueChange = { pregunta = it },
                    label = { Text(stringResource(Res.string.encuesta_pregunta)) },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                opciones.forEachIndexed { i, valor ->
                    OutlinedTextField(
                        value = valor,
                        onValueChange = { nuevo ->
                            opciones[i] = nuevo
                            // Una caja vacia de mas al final, hasta seis: asi
                            // no hay que pulsar «anadir opcion».
                            if (i == opciones.lastIndex && nuevo.isNotBlank() && opciones.size < 6) opciones.add("")
                        },
                        label = { Text(stringResource(Res.string.encuesta_opcion, i + 1)) },
                        singleLine = true,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = multiple, onCheckedChange = { multiple = it })
                    Text(stringResource(Res.string.encuesta_varias), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            val validas = opciones.map { it.trim() }.filter { it.isNotBlank() }
            TextButton(
                enabled = pregunta.isNotBlank() && validas.size >= 2,
                onClick = {
                    val p = pregunta.trim()
                    ambito.launch {
                        withContext(Dispatchers.IO) {
                            runCatching { servicios.engine.crearEncuesta(groupId, p, validas, multiple) }
                        }
                        alCerrar()
                    }
                },
            ) { Text(stringResource(Res.string.encuesta_nueva)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** Una encuesta dentro de su burbuja: votar, ver el recuento y cerrarla. */
@Composable
fun Encuesta(
    servicios: ServiciosEscritorio,
    groupId: String,
    e: EncuestaUi,
    puedoVotar: Boolean = true,
    /** La encuesta es de otro: se ofrece traducirla (docs/diseno-traduccion-chats.md §7), con [remitente] como autor. */
    traducible: Boolean = false,
    remitente: String? = null,
) {
    // La pregunta y las opciones se traducen juntas: una clave por encuesta
    // (`e:<id>`), tipo «texto» la pregunta y «o<n>» cada opción. Votar manda
    // siempre el índice: la traducción no viaja ni cambia nada.
    val traduccion = LocalTraduccionChat.current.takeIf { traducible }
    val claveTraduccion = IndiceTraduccion.claveEncuesta(e.id)
    val verTraducida = traduccion != null && traduccion.hechas[claveTraduccion to IndiceTraduccion.TIPO_TEXTO] != null &&
        traduccion.viendoOriginal[claveTraduccion to IndiceTraduccion.TIPO_TEXTO] != true
    var cerrando by remember(e.id) { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    // En una encuesta de varias opciones el voto es **el conjunto entero**:
    // `votar` sustituye lo que habia. Mandando siempre una sola opcion no se
    // podia elegir dos, ni quitar el voto.
    val marcadas = remember(e.id, e.opciones) {
        androidx.compose.runtime.mutableStateListOf<Int>().also { lista ->
            e.opciones.forEachIndexed { i, o -> if (o.mia) lista.add(i) }
        }
    }
    fun enviarVoto(indice: Int) {
        if (e.multiple) {
            if (indice in marcadas) marcadas.remove(indice) else marcadas.add(indice)
        } else {
            marcadas.clear()
            marcadas.add(indice)
        }
        val voto = marcadas.toList()
        ambito.launch {
            withContext(Dispatchers.IO) { runCatching { servicios.engine.votar(groupId, e.id, voto) } }
        }
    }
    Column(modifier = Modifier.padding(top = 4.dp).width(320.dp)) {
        // Sin traducción (o en la mía), la pregunta como siempre; con ella, el
        // original arriba y la etiqueta «Traducción automática · Ver original».
        ConTraduccion(claveTraduccion, if (traducible) IndiceTraduccion.TIPO_TEXTO else SIN_TRADUCCION) { apagado ->
            Text(
                e.pregunta,
                style = if (apagado) MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant) else MaterialTheme.typography.bodyMedium,
            )
        }
        if (traducible) {
            ChipTraducir(
                listOf(TraduccionDeChat.Parte(claveTraduccion, IndiceTraduccion.TIPO_TEXTO, e.pregunta)) +
                    e.opciones.mapIndexed { i, o -> TraduccionDeChat.Parte(claveTraduccion, "o$i", o.texto) },
                remitente = remitente ?: groupId,
            )
        }
        Spacer(Modifier.height(6.dp))
        e.opciones.forEachIndexed { i, o ->
            val fraccion = if (e.votantes > 0) o.votos.toFloat() / e.votantes else 0f
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).let {
                    if (e.cerrada) it else it.clip(RoundedCornerShape(6.dp))
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = !e.cerrada && puedoVotar, onClick = { enviarVoto(i) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = i in marcadas,
                                enabled = !e.cerrada && puedoVotar,
                                onCheckedChange = { enviarVoto(i) },
                            )
                            // La opción traducida solo mientras la pregunta enseña su etiqueta; «Ver original» las devuelve todas.
                            val opcionTraducida = if (verTraducida) traduccion?.hechas?.get(claveTraduccion to "o$i")?.texto else null
                            Text(opcionTraducida ?: o.texto, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text("${o.votos}", style = MaterialTheme.typography.labelSmall)
                }
                LinearProgressIndicator(progress = { fraccion }, modifier = Modifier.fillMaxWidth())
            }
        }
        Text(
            stringResource(Res.string.encuesta_votantes, e.votantes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (e.puedoCerrar && !e.cerrada) {
            TextButton(onClick = { cerrando = true }) {
                Text(stringResource(Res.string.encuesta_cerrar), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    if (cerrando) {
        DialogoConfirmar(
            titulo = stringResource(Res.string.encuesta_cerrar),
            texto = stringResource(Res.string.encuesta_cerrar_confirm, e.pregunta),
            confirmar = stringResource(Res.string.encuesta_cerrar),
            alCerrar = { cerrando = false },
            alConfirmar = {
                ambito.launch {
                    withContext(Dispatchers.IO) { runCatching { servicios.engine.cerrarEncuesta(groupId, e.id) } }
                    cerrando = false
                }
            },
        )
    }
}

/** «Entregado a 3 de 5»: el abanico de un grupo se ve, no se supone. */
@Composable
fun EntregaGrupo(entrega: Pair<Int, Int>) {
    Text(
        stringResource(Res.string.group_delivered, entrega.first, entrega.second),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Responder **en privado** a quien escribio en el grupo: el mensaje sale por
 * el 1:1, no por el abanico, y los demas no lo ven.
 *
 * Si esa persona no es contacto tuyo no hay 1:1 que usar, y se dice: en un
 * grupo puedes leer a alguien con quien no tienes sesion.
 */
@Composable
fun DialogoPrivado(
    servicios: ServiciosEscritorio,
    m: es.secureaudit.privchat.chat.MessageUi,
    destino: String?,
    contactos: List<ContactUi>,
    alCerrar: () -> Unit,
) {
    var texto by remember { mutableStateOf("") }
    val ambito = rememberCoroutineScope()
    val esContacto = destino != null && contactos.any { it.peerId == destino && !it.caducado && !it.bloqueado }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.responder_en_privado)) },
        text = {
            Column {
                Text(
                    m.body.take(120),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                if (!esContacto) {
                    Text(
                        stringResource(Res.string.privado_sin_contacto),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    OutlinedTextField(value = texto, onValueChange = { texto = it })
                }
            }
        },
        confirmButton = {
            if (esContacto) {
                TextButton(
                    enabled = texto.isNotBlank(),
                    onClick = {
                        val cuerpo = texto
                        ambito.launch {
                            withContext(Dispatchers.IO) {
                                runCatching { servicios.engine.sendText(destino!!, cuerpo) }
                            }
                            alCerrar()
                        }
                    },
                ) { Text(stringResource(Res.string.responder_en_privado)) }
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } },
    )
}

/** «Tú», para el propio nombre en una lista de miembros. */
@Composable
fun etiquetaYo(): String = stringResource(Res.string.group_you)

/*
 * Menciones (1.19.0, docs/diseno-grupos-moderacion.md), como ui/Menciones.kt
 * de Android: lo que viaja lo decide el motor; aquí solo se encuentran en el
 * texto y se ofrecen al escribir «@».
 */

/**
 * Las menciones que hay en un texto ya escrito: cada `@Nombre` de un miembro
 * activo, con los nombres más largos primero para que «@Ana María» no se
 * quede en «@Ana». Escribirlo a mano vale igual que elegirlo de la lista.
 * Los tramos son en unidades UTF-16, como pide [TextPayload.Mencion]. Es
 * `detectarMenciones` de ui/Menciones.kt, copiada tal cual.
 */
internal fun detectarMencionesPc(
    texto: String,
    miembros: List<MiembroGrupoUi>,
    /** La palabra de «@todos» en el idioma de quien escribe. */
    palabraTodos: String,
): List<TextPayload.Mencion> {
    // «@todos» (1.21.0) va delante de todo: viaja como el peer_id de ceros y
    // cada receptor lo pinta con SU palabra, igual que con los nombres.
    val candidatos = (
        listOf(MiembroGrupoUi(Grupo.MENCION_TODOS, palabraTodos, "activo", esAdmin = false, tieneSesion = true)) +
            miembros
        )
        .filter { it.estado == "activo" && !it.nombre.isNullOrBlank() }
        .sortedByDescending { it.nombre!!.length }
    val ocupados = mutableListOf<IntRange>()
    val out = mutableListOf<TextPayload.Mencion>()
    for (m in candidatos) {
        val aguja = "@" + m.nombre
        if (aguja.length > 255) continue
        var desde = 0
        while (true) {
            val i = texto.indexOf(aguja, desde)
            if (i < 0) break
            val fin = i + aguja.length
            val rango = i until fin
            // Palabra entera: lo que sigue no es letra ni número, y el tramo
            // no pisa una mención más larga ya contada.
            val entera = fin >= texto.length || !texto[fin].isLetterOrDigit()
            if (entera && ocupados.none { it.first <= rango.last && rango.first <= it.last }) {
                ocupados.add(rango)
                out.add(TextPayload.Mencion(m.peerId, i, aguja.length))
            }
            desde = i + 1
        }
    }
    return out.sortedBy { it.inicio }.take(TextPayload.MAX_MENCIONES)
}

/**
 * La lista de miembros al teclear «@» (al principio o tras un espacio),
 * filtrada por lo escrito detrás; tocar uno lo inserta con un espacio. Como
 * mucho cinco, y solo miembros activos con nombre (yo no me menciono). Es
 * `SugerenciasMencion` de ui/Menciones.kt: surfaceContainerHigh, la cara de
 * 28 dp y «@Nombre» en primary y seminegrita.
 */
@Composable
internal fun SugerenciasMencionPc(
    texto: String,
    miembros: List<MiembroGrupoUi>,
    palabraTodos: String,
    alElegir: (String) -> Unit,
) {
    val arroba = texto.lastIndexOf('@')
    if (arroba < 0) return
    if (arroba > 0 && !texto[arroba - 1].isWhitespace()) return
    val consulta = texto.substring(arroba + 1)
    if (consulta.length > 24 || consulta.contains('\n')) return
    // «@todos» el primero: es lo que más se usa y lo que menos se teclea.
    val candidatos = (
        listOf(MiembroGrupoUi(Grupo.MENCION_TODOS, palabraTodos, "activo", esAdmin = false, tieneSesion = true)) +
            miembros
        )
        .filter { it.estado == "activo" && !it.nombre.isNullOrBlank() && it.nombre!!.startsWith(consulta, ignoreCase = true) }
        .take(5)
    if (candidatos.isEmpty()) return
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        for (c in candidatos) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { alElegir(texto.substring(0, arroba) + "@" + c.nombre + " ") }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(nombre = c.nombre!!, id = c.peerId, tamano = 28.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    "@" + c.nombre,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/**
 * «Reenviar a…» (ui/GrupoChatScreen.kt): un mensaje mío del grupo, cifrado de
 * nuevo solo para UN miembro cuya sesión se rehízo (reinstaló) y que por eso
 * no podrá abrir la copia de antes. Es un gesto explícito, nunca automático
 * (`ChatEngine.resendGroupCopy`, diseño de grupos §6).
 */
@Composable
fun DialogoReenviarCopia(
    servicios: ServiciosEscritorio,
    grupo: GrupoUi,
    m: es.secureaudit.privchat.chat.MessageUi,
    alCerrar: () -> Unit,
) {
    val ambito = rememberCoroutineScope()
    var filtro by remember { mutableStateOf("") }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.group_resend_to)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(Res.string.group_resend_explain),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                // §19.9 (O117): la misma píldora, sin tildes.
                PildoraBuscar(filtro, { filtro = it }, alCerrar = null, sombra = false, autoFoco = false, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                grupo.miembros
                    .filter { it.estado == "activo" && it.nombre != null && coincideNombre(it.nombre.orEmpty(), filtro) }
                    .forEach { miembro ->
                        // Se cierra al terminar, como «Responder en privado»: el
                        // ámbito es del diálogo y cerrarlo antes lo cancelaría.
                        TextButton(onClick = {
                            ambito.launch {
                                withContext(Dispatchers.IO) {
                                    runCatching { servicios.engine.resendGroupCopy(m.id, miembro.peerId) }
                                }
                                alCerrar()
                            }
                        }) { Text(miembro.nombre ?: "?") }
                    }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}
