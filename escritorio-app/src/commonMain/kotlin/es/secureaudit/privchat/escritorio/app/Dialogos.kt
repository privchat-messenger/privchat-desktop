package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.padding
import es.secureaudit.privchat.chat.ChatEngine
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.escritorio.Puentes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.miperfil_enlace_copiado
import es.secureaudit.privchat.escritorio.app.recursos.scan_title
import es.secureaudit.privchat.escritorio.app.recursos.scan_hint
import es.secureaudit.privchat.escritorio.app.recursos.group_grande_nota
import es.secureaudit.privchat.escritorio.app.recursos.group_sin_capacidad
import es.secureaudit.privchat.escritorio.app.recursos.anadir_boton
import es.secureaudit.privchat.escritorio.app.recursos.anadir_campo
import es.secureaudit.privchat.escritorio.app.recursos.anadir_error
import es.secureaudit.privchat.escritorio.app.recursos.anadir_quien
import es.secureaudit.privchat.escritorio.app.recursos.anadir_titulo
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.sesion_rehaciendo_invitacion
import es.secureaudit.privchat.escritorio.app.recursos.sesion_rehecha_invitacion
import es.secureaudit.privchat.escritorio.app.recursos.entrada_copiar
import es.secureaudit.privchat.escritorio.app.recursos.grupo_crear
import es.secureaudit.privchat.escritorio.app.recursos.grupo_miembros
import es.secureaudit.privchat.escritorio.app.recursos.grupo_nombre
import es.secureaudit.privchat.escritorio.app.recursos.grupo_nuevo
import es.secureaudit.privchat.escritorio.app.recursos.grupo_tope
import es.secureaudit.privchat.escritorio.app.recursos.invitacion_crear
import es.secureaudit.privchat.escritorio.app.recursos.anadir_huella_comparar
import es.secureaudit.privchat.escritorio.app.recursos.anadir_huella
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.invitations_link_share_text
import es.secureaudit.privchat.escritorio.app.recursos.invitations_qr_warning
import es.secureaudit.privchat.escritorio.app.recursos.invitations_share_link
import es.secureaudit.privchat.escritorio.app.recursos.invitacion_copiar_enlace
import es.secureaudit.privchat.escritorio.app.recursos.invitacion_nombre
import es.secureaudit.privchat.escritorio.app.recursos.invitacion_texto
import es.secureaudit.privchat.escritorio.app.recursos.invitacion_titulo
import es.secureaudit.privchat.escritorio.app.recursos.puentes_aplicar
import es.secureaudit.privchat.escritorio.app.recursos.puentes_campo
import es.secureaudit.privchat.escritorio.app.recursos.puentes_reiniciando
import es.secureaudit.privchat.escritorio.app.recursos.puentes_sin_lyrebird
import es.secureaudit.privchat.escritorio.app.recursos.puentes_texto
import es.secureaudit.privchat.escritorio.app.recursos.puentes_titulo
import es.secureaudit.privchat.escritorio.app.recursos.qr_escanear
import es.secureaudit.privchat.escritorio.app.recursos.qr_mi_codigo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** El tope de un grupo en PrivChat, que es del protocolo y no de la ventana. */
/** 2.15 (docs/diseno-grupos-200.md §2): el limite de producto vive en el protocolo, no aqui. */
private val TOPE_GRUPO = es.secureaudit.p2pmsg.protocol.Grupo.MAX_MIEMBROS_PRODUCTO

/**
 * Tu invitacion: el QR primero y el texto largo despues.
 *
 * El QR va delante porque es la forma comoda --se apunta con el movil-- y la
 * unica que **no pasa por el portapapeles**, donde cualquier programa del
 * equipo puede mirar.
 */
@Composable
fun DialogoInvitacion(
    servicios: ServiciosEscritorio,
    /**
     * «Compartir enlace» de Mi perfil (§19.1): en cuanto se crea, el enlace
     * sale por la hoja de compartir (iPhone) o se copia (PC), sin otro toque.
     */
    enlaceDirecto: Boolean = false,
    /**
     * Desde Mi perfil (§19.1, el usuario el 17-11): sin el paso de «¿a quién
     * invitas?». Se crea al abrir con [ChatEngine.invitacionDePerfil] y quien
     * la use entra con nombre automático (se le ve el suyo con «~»).
     */
    dePerfil: Boolean = false,
    alCerrar: () -> Unit,
) {
    var nombre by remember { mutableStateOf("") }
    var invitacion by remember { mutableStateOf<String?>(null) }
    /** La forma **compacta**, que es la unica que cabe en un QR. */
    var qr by remember { mutableStateOf<String?>(null) }
    /** El enlace (docs/diseno-enlace-invitacion.md): la misma compacta con la dirección delante. */
    var enlace by remember { mutableStateOf<String?>(null) }
    val portapapeles = LocalClipboardManager.current
    val ambito = rememberCoroutineScope()
    /** Hasta qué día sirve lo que se crea ahora (Android `caducidadDia`); 0 si no se sabe. */
    val caducidad = remember { runCatching { servicios.engine.caducidadInvitacion() }.getOrDefault(0) }
    var enlaceCopiado by remember { mutableStateOf(false) }
    /** Rellena el QR y el enlace de la invitación [id], recién creada o reaprovechada. Desde IO. */
    fun rellenar(id: String) {
        // Como Android (O83): mientras se enseña el QR, quien lo
        // escanee a tiro pide el resto por el enlace cercano.
        runCatching { servicios.mostrandoInvitacion(id) }
        qr = runCatching { servicios.engine.invitationQrPayload(id) }.getOrNull()
        // El enlace lleva el idioma de la app en este momento (el del
        // sistema, o el elegido por app en el iPhone): la página /i
        // de la web en el idioma de quien invita.
        enlace = runCatching { servicios.engine.invitationLink(id, idiomaDelSistema()) }.getOrNull()
    }
    if (dePerfil) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val id = servicios.engine.invitacionDePerfil(enlace = enlaceDirecto)
                    rellenar(id)
                    invitacion = servicios.engine.invitationText(id)
                }
            }
        }
    }
    val enlaceHecho = enlace
    if (enlaceDirecto && enlaceHecho != null) {
        val frase = stringResource(Res.string.invitations_link_share_text, enlaceHecho)
        androidx.compose.runtime.LaunchedEffect(enlaceHecho) {
            if (enTelefono) compartirTexto(frase)
            else {
                portapapeles.setText(AnnotatedString(enlaceHecho))
                enlaceCopiado = true
            }
        }
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.invitacion_titulo)) },
        text = {
            Column {
                Text(stringResource(Res.string.invitacion_texto), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                val hecha = invitacion
                if (hecha == null && dePerfil) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { androidx.compose.material3.CircularProgressIndicator() }
                } else if (hecha == null) {
                    OutlinedTextField(
                        value = nombre,
                        onValueChange = { nombre = it },
                        label = { Text(stringResource(Res.string.invitacion_nombre)) },
                        singleLine = true,
                    )
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        val payload = qr
                        if (payload != null) {
                            Text(stringResource(Res.string.qr_mi_codigo), style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(6.dp))
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CodigoQr(payload) }
                            Spacer(Modifier.height(8.dp))
                        }
                        // El texto en mono, pequeño y en dos líneas, como debajo del QR en Android.
                        SelectionContainer {
                            Text(
                                hecha,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val hechoEnlace = enlace
                        if (hechoEnlace != null) {
                            Spacer(Modifier.height(8.dp))
                            if (enlaceCopiado) {
                                Text(
                                    stringResource(Res.string.miperfil_enlace_copiado),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            // En el iPhone, la hoja de compartir con la frase de
                            // Android («Únete a mí en PrivChat: …»), además de
                            // copiar; en el PC no hay hoja y se copia.
                            val frase = stringResource(Res.string.invitations_link_share_text, hechoEnlace)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (enTelefono) {
                                    TextButton(onClick = { compartirTexto(frase) }) {
                                        Text(stringResource(Res.string.invitations_share_link))
                                    }
                                }
                                TextButton(onClick = { portapapeles.setText(AnnotatedString(hechoEnlace)) }) {
                                    Text(stringResource(Res.string.invitacion_copiar_enlace))
                                }
                            }
                            Text(
                                textoDelEnlace(caducidad),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        // La dirección .onion va dentro y no se puede evitar; se
                        // dice, debajo y en gris, como en Android.
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(Res.string.invitations_qr_warning),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            val hecha = invitacion
            if (hecha == null && dePerfil) {
                // Creándose: sin botón hasta que esté.
            } else if (hecha == null) {
                TextButton(
                    enabled = nombre.isNotBlank(),
                    onClick = {
                        ambito.launch {
                            withContext(Dispatchers.IO) {
                                val previas = servicios.engine.state.value.invitations.map { it.inviteId }.toSet()
                                invitacion = runCatching { servicios.engine.createInvitation(nombre) }.getOrNull()
                                // El identificador no lo devuelve `createInvitation`:
                                // se saca comparando con las de antes, que es lo unico
                                // que no depende de un orden que nadie promete.
                                val nueva = servicios.engine.state.value.invitations
                                    .firstOrNull { it.inviteId !in previas }
                                nueva?.let { rellenar(it.inviteId) }
                            }
                        }
                    },
                ) { Text(stringResource(Res.string.invitacion_crear)) }
            } else {
                TextButton(onClick = { portapapeles.setText(AnnotatedString(hecha)) }) {
                    Text(stringResource(Res.string.entrada_copiar))
                }
            }
        },
        // Antes de crearla, «Cancelar» (el `NewInvitationDialog` de Android); después, «Cerrar».
        dismissButton = {
            TextButton(onClick = alCerrar) {
                Text(stringResource(if (invitacion == null) Res.string.cancel else Res.string.cerrar))
            }
        },
    )
}

/**
 * Anadir a alguien: pegando su invitacion, o escaneando su QR con la webcam.
 * [escanearAlAbrir] abre ya la camara (el «Escanear su código QR» de la lista
 * vacia); el resto es igual que abrirlo y pulsar «Escanear».
 */
@Composable
fun DialogoAnadir(servicios: ServiciosEscritorio, inicial: String = "", escanearAlAbrir: Boolean = false, alCerrar: () -> Unit) {
    var texto by remember { mutableStateOf(inicial) }
    // La huella del invitador, si lo que hay en el campo se puede leer (un
    // enlace, un QR): solo dice quien es por su huella, y aqui se mira antes
    // de anadir (docs/diseno-enlace-invitacion.md §5.2).
    val huella = remember(texto) { es.secureaudit.p2pmsg.protocol.Invitation.huellaDe(texto) }
    var nombre by remember { mutableStateOf("") }
    // El fallo de anadir, para decir **por que** (una invitacion caducada, la
    // tuya propia…) por su tipo y no por su mensaje en español (§4.125).
    var error by remember { mutableStateOf<Throwable?>(null) }
    var escaneando by remember { mutableStateOf(escanearAlAbrir) }
    // 2.23.1 (A): ya era contacto y su invitacion nueva rehizo la sesion (o la
    // esta rehaciendo). Se dice aqui y el dialogo solo se cierra.
    var rehecha by remember { mutableStateOf<ChatEngine.ResultadoAnadir?>(null) }
    val ambito = rememberCoroutineScope()
    val traducirError = traductorDeErrores()
    // Escanear es su propia pantalla, como en Android (O44). Lo leido cae en el
    // campo y **no se anade solo**: falta decir de quien es.
    if (escaneando) {
        PantallaEscanearQr(
            titulo = stringResource(Res.string.scan_title),
            pista = stringResource(Res.string.scan_hint),
            alCancelar = { escaneando = false },
        ) { leido ->
            // Los bytes crudos del QR pasan a base64 («UENL…») ANTES de caer
            // en el campo, como en Android (MainActivity) y en Mi identidad.
            // Crudos se veian como caracteres raros y, en el iPhone, el QR de
            // un Android no emparejaba (15-11-2026).
            texto = es.secureaudit.p2pmsg.protocol.Invitation.asPastableText(leido)
            error = null
            escaneando = false
        }
        return
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.anadir_titulo)) },
        text = {
            Column {
                rehecha?.let { r ->
                    val quien = servicios.engine.state.value.contact(r.peerId)?.name ?: r.peerId.take(8)
                    val clave = if (r is ChatEngine.ResultadoAnadir.Rehecha) Res.string.sesion_rehecha_invitacion else Res.string.sesion_rehaciendo_invitacion
                    Text(stringResource(clave, quien), style = MaterialTheme.typography.bodyMedium)
                    return@Column
                }
                if (escaneando) {
                    // Lo leido cae en el mismo campo de texto y **no se anade
                    // solo**: falta decir de quien es, y esa es la unica
                    // ocasion de mirar el codigo antes de darlo por bueno.
                    VisorQr(alLeer = { leido ->
                        texto = es.secureaudit.p2pmsg.protocol.Invitation.asPastableText(leido)
                        error = null
                        escaneando = false
                    })
                    return@Column
                }
                if (huella != null) {
                    Text(stringResource(Res.string.anadir_huella), style = MaterialTheme.typography.bodySmall)
                    SelectionContainer { Text(huella, style = MaterialTheme.typography.bodyMedium) }
                    Text(stringResource(Res.string.anadir_huella_comparar), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it; error = null },
                    label = { Text(stringResource(Res.string.anadir_campo)) },
                    modifier = Modifier.height(140.dp),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text(stringResource(Res.string.anadir_quien)) },
                    singleLine = true,
                )
                error?.let { e ->
                    Spacer(Modifier.height(8.dp))
                    Text(traducirError(e) ?: stringResource(Res.string.anadir_error), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (rehecha != null) TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } else TextButton(
                enabled = !escaneando && texto.isNotBlank() && nombre.isNotBlank(),
                onClick = {
                    ambito.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching { servicios.engine.anadirOReemparejar(texto.trim(), nombre.trim()) }
                        }
                        val r = ok.getOrNull()
                        when {
                            r == null -> error = ok.exceptionOrNull()
                            r is ChatEngine.ResultadoAnadir.Nuevo -> alCerrar()
                            else -> rehecha = r
                        }
                    }
                },
            ) { Text(stringResource(Res.string.anadir_boton)) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!escaneando) {
                    TextButton(onClick = { escaneando = true }) {
                        Text(stringResource(Res.string.qr_escanear))
                    }
                }
                TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) }
            }
        },
    )
}

/**
 * Un grupo nuevo. El tope de doce no es de la ventana: un grupo va en abanico
 * --una copia cifrada por miembro-- y ese numero es el que el protocolo
 * sostiene (docs/diseno-grupos.md).
 */
@Composable
fun DialogoGrupo(servicios: ServiciosEscritorio, contactos: List<ContactUi>, alCerrar: () -> Unit) {
    var nombre by remember { mutableStateOf("") }
    val elegidos = remember { mutableStateListOf<String>() }
    // 2.15 (§3.1): el aviso de quien tiene que actualizar, si el motor lo rechaza.
    var aviso by remember { mutableStateOf<String?>(null) }
    val plantillaSinCapacidad = stringResource(Res.string.group_sin_capacidad)
    val ambito = rememberCoroutineScope()
    // Ni uno mismo ni los caducados: a un contacto de la 1.x no se le puede
    // meter en un grupo de la 2.x, y ensenarlo seria prometer lo que no hay.
    val candidatos = contactos.filter { !it.esPropio && !it.caducado }
    // §19.9 (O117): la píldora de buscar, con el filtro sin tildes del chat.
    var filtro by remember { mutableStateOf("") }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.grupo_nuevo)) },
        text = {
            Column {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text(stringResource(Res.string.grupo_nombre)) },
                    singleLine = true,
                )
                Spacer(Modifier.height(10.dp))
                Text(stringResource(Res.string.grupo_miembros), style = MaterialTheme.typography.bodySmall)
                if (candidatos.isNotEmpty()) {
                    PildoraBuscar(filtro, { filtro = it }, alCerrar = null, sombra = false, autoFoco = false, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                }
                Column(modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                    candidatos.filter { coincideNombre(it.name, filtro) }.forEach { c ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = c.peerId in elegidos,
                                // Marcar el treceavo no se ignora en silencio:
                                // la casilla no deja, y el texto de abajo dice
                                // por que.
                                enabled = c.peerId in elegidos || elegidos.size < TOPE_GRUPO - 1,
                                onCheckedChange = {
                                    if (c.peerId in elegidos) elegidos.remove(c.peerId)
                                    else elegidos.add(c.peerId)
                                },
                            )
                            Text(c.name, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Text(
                    stringResource(Res.string.grupo_tope, elegidos.size + 1, TOPE_GRUPO),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
                // 2.15 (§3.1): pasar de 16 exige que todos lean el regimen grande.
                if (elegidos.size + 1 > es.secureaudit.p2pmsg.protocol.Grupo.UMBRAL_GRANDE) {
                    Text(stringResource(Res.string.group_grande_nota), style = MaterialTheme.typography.labelSmall)
                }
                aviso?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = nombre.isNotBlank() && elegidos.isNotEmpty(),
                onClick = {
                    val miembros = elegidos.toList()
                    val comoSeLlama = nombre.trim()
                    ambito.launch {
                        val fallo = withContext(Dispatchers.IO) {
                            runCatching { servicios.engine.createGroup(comoSeLlama, miembros) }.exceptionOrNull()
                        }
                        // 2.15 (§3.1): quienes tienen que actualizar, por su nombre; lo demas, como antes.
                        if (fallo is es.secureaudit.privchat.chat.SinCapacidadGrande) {
                            aviso = textoSinCapacidad(fallo, contactos, plantillaSinCapacidad)
                        } else {
                            alCerrar()
                        }
                    }
                },
            ) { Text(stringResource(Res.string.grupo_crear)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } },
    )
}

