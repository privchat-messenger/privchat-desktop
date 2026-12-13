package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import es.secureaudit.privchat.escritorio.app.recursos.ic_enviar
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.comun.deLatin1
import es.secureaudit.p2pmsg.comun.leerBytes
import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.p2pmsg.traduccion.IndiceTraduccion
import es.secureaudit.p2pmsg.protocol.PerfilPayload
import es.secureaudit.privchat.chat.CanalPropioUi
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.PostUi
import es.secureaudit.privchat.chat.SuscripcionUi
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.*
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import es.secureaudit.privchat.escritorio.app.recursos.scan_hint
import es.secureaudit.privchat.escritorio.app.recursos.adjuntar_archivo
import es.secureaudit.privchat.escritorio.app.recursos.attach_camera
import es.secureaudit.privchat.escritorio.app.recursos.attach_gallery
import es.secureaudit.privchat.escritorio.app.recursos.canal_actualizar
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_menu
import es.secureaudit.privchat.escritorio.app.recursos.canal_borrar
import es.secureaudit.privchat.escritorio.app.recursos.canal_borrar_suscripcion
import es.secureaudit.privchat.escritorio.app.recursos.canal_borrar_suscripcion_texto
import es.secureaudit.privchat.escritorio.app.recursos.canal_borrar_texto
import es.secureaudit.privchat.escritorio.app.recursos.canal_caducada_aviso
import es.secureaudit.privchat.escritorio.app.recursos.canal_corte
import es.secureaudit.privchat.escritorio.app.recursos.canal_corte_explicacion
import es.secureaudit.privchat.escritorio.app.recursos.canal_crear
import es.secureaudit.privchat.escritorio.app.recursos.canal_descripcion
import es.secureaudit.privchat.escritorio.app.recursos.canal_detalles
import es.secureaudit.privchat.escritorio.app.recursos.canal_detalles_etapa
import es.secureaudit.privchat.escritorio.app.recursos.canal_detalles_id
import es.secureaudit.privchat.escritorio.app.recursos.canal_detalles_publicaciones
import es.secureaudit.privchat.escritorio.app.recursos.canal_detalles_recibido
import es.secureaudit.privchat.escritorio.app.recursos.canal_detalles_servido
import es.secureaudit.privchat.escritorio.app.recursos.canal_detalles_sondeos
import es.secureaudit.privchat.escritorio.app.recursos.canal_enviar_contacto
import es.secureaudit.privchat.escritorio.app.recursos.canal_enviar_contacto_explicacion
import es.secureaudit.privchat.escritorio.app.recursos.canal_error_enlace
import es.secureaudit.privchat.escritorio.app.recursos.canal_etapa
import es.secureaudit.privchat.escritorio.app.recursos.canal_etapa_explicacion
import es.secureaudit.privchat.escritorio.app.recursos.canal_foto_menu
import es.secureaudit.privchat.escritorio.app.recursos.canal_invitacion
import es.secureaudit.privchat.escritorio.app.recursos.canal_invitacion_explicacion
import es.secureaudit.privchat.escritorio.app.recursos.canal_no_responde_desde
import es.secureaudit.privchat.escritorio.app.recursos.canal_no_responde_nunca
import es.secureaudit.privchat.escritorio.app.recursos.canal_nombre
import es.secureaudit.privchat.escritorio.app.recursos.canal_nuevo
import es.secureaudit.privchat.escritorio.app.recursos.canal_pegar
import es.secureaudit.privchat.escritorio.app.recursos.canal_pie_placeholder
import es.secureaudit.privchat.escritorio.app.recursos.canal_post_foto
import es.secureaudit.privchat.escritorio.app.recursos.canal_post_voz
import es.secureaudit.privchat.escritorio.app.recursos.canal_publicar
import es.secureaudit.privchat.escritorio.app.recursos.canal_publicar_foto
import es.secureaudit.privchat.escritorio.app.recursos.canal_publicar_placeholder
import es.secureaudit.privchat.escritorio.app.recursos.canal_publicar_voz
import es.secureaudit.privchat.escritorio.app.recursos.canal_voz_demasiado_larga
import es.secureaudit.privchat.escritorio.app.recursos.voice_failed
import es.secureaudit.privchat.escritorio.app.recursos.voice_needs_permission
import es.secureaudit.privchat.escritorio.app.recursos.voice_note
import es.secureaudit.privchat.escritorio.app.recursos.voice_too_short
import es.secureaudit.privchat.escritorio.app.recursos.canal_recortado_aceptar
import es.secureaudit.privchat.escritorio.app.recursos.canal_recortado_aviso
import es.secureaudit.privchat.escritorio.app.recursos.canal_recortar
import es.secureaudit.privchat.escritorio.app.recursos.canal_recortar_conservar
import es.secureaudit.privchat.escritorio.app.recursos.canal_recortar_explicacion
import es.secureaudit.privchat.escritorio.app.recursos.canal_renombrar
import es.secureaudit.privchat.escritorio.app.recursos.canal_renombrar_explicacion
import es.secureaudit.privchat.escritorio.app.recursos.canal_sin_onion
import es.secureaudit.privchat.escritorio.app.recursos.canal_sondeo_fondo
import es.secureaudit.privchat.escritorio.app.recursos.canal_sondeo_fondo_detalle
import es.secureaudit.privchat.escritorio.app.recursos.canal_subtitulo_propio
import es.secureaudit.privchat.escritorio.app.recursos.canal_subtitulo_suscrito
import es.secureaudit.privchat.escritorio.app.recursos.canal_suscribirse
import es.secureaudit.privchat.escritorio.app.recursos.canal_vacio_propio
import es.secureaudit.privchat.escritorio.app.recursos.canal_vacio_suscrito
import es.secureaudit.privchat.escritorio.app.recursos.canal_vaciar_texto
import es.secureaudit.privchat.escritorio.app.recursos.canal_version_anterior_aviso
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.chat_clear
import es.secureaudit.privchat.escritorio.app.recursos.chat_clear_confirm
import es.secureaudit.privchat.escritorio.app.recursos.chat_clear_title
import es.secureaudit.privchat.escritorio.app.recursos.chat_ephemeral_menu
import es.secureaudit.privchat.escritorio.app.recursos.chat_save
import es.secureaudit.privchat.escritorio.app.recursos.chat_search
import es.secureaudit.privchat.escritorio.app.recursos.chat_search_hits
import es.secureaudit.privchat.escritorio.app.recursos.chat_search_none
import es.secureaudit.privchat.escritorio.app.recursos.denunciar
import es.secureaudit.privchat.escritorio.app.recursos.ephemeral_1h
import es.secureaudit.privchat.escritorio.app.recursos.ephemeral_24h
import es.secureaudit.privchat.escritorio.app.recursos.ephemeral_7d
import es.secureaudit.privchat.escritorio.app.recursos.ephemeral_explanation
import es.secureaudit.privchat.escritorio.app.recursos.ephemeral_off
import es.secureaudit.privchat.escritorio.app.recursos.fondo_menu
import es.secureaudit.privchat.escritorio.app.recursos.group_menu_rename
import es.secureaudit.privchat.escritorio.app.recursos.ic_atras
import es.secureaudit.privchat.escritorio.app.recursos.ic_aviso
import es.secureaudit.privchat.escritorio.app.recursos.ic_borrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_buscar
import es.secureaudit.privchat.escritorio.app.recursos.ic_camara
import es.secureaudit.privchat.escritorio.app.recursos.ic_canal
import es.secureaudit.privchat.escritorio.app.recursos.ic_candado
import es.secureaudit.privchat.escritorio.app.recursos.ic_cerrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_escoba
import es.secureaudit.privchat.escritorio.app.recursos.ic_fondo
import es.secureaudit.privchat.escritorio.app.recursos.ic_galeria
import es.secureaudit.privchat.escritorio.app.recursos.ic_info
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono
import es.secureaudit.privchat.escritorio.app.recursos.ic_invitacion
import es.secureaudit.privchat.escritorio.app.recursos.ic_mas
import es.secureaudit.privchat.escritorio.app.recursos.ic_actualizar
import es.secureaudit.privchat.escritorio.app.recursos.ic_recortar
import es.secureaudit.privchat.escritorio.app.recursos.ic_renombrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_temporizador
import es.secureaudit.privchat.escritorio.app.recursos.ic_texto
import es.secureaudit.privchat.escritorio.app.recursos.invitations_copy_as_text
import es.secureaudit.privchat.escritorio.app.recursos.no_es_una_imagen
import es.secureaudit.privchat.escritorio.app.recursos.nota_menu
import es.secureaudit.privchat.escritorio.app.recursos.opciones
import es.secureaudit.privchat.escritorio.app.recursos.perfil_foto_no_vale
import es.secureaudit.privchat.escritorio.app.recursos.perfil_foto_quitar
import es.secureaudit.privchat.escritorio.app.recursos.qr_escanear
import es.secureaudit.privchat.escritorio.app.recursos.volver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Tope de lo que se puede publicar como foto en un canal: va entero a memoria. */
private const val TOPE_FOTO_CANAL = 16L * 1024 * 1024

/**
 * El tope **del protocolo** para el cuerpo de una publicacion
 * (`Canal.MAX_MEDIA_BYTES`). Pasarse no es «sale peor»: el motor se niega y no
 * se publica nada, asi que la foto se reduce hasta caber antes de intentarlo.
 */
private const val TOPE_CUERPO_CANAL = 900 * 1024

/** El lado de la foto del canal: el de la foto de perfil (docs/diseno-foto-perfil.md §11.2). */
private const val LADO_FOTO_DEL_CANAL = 256

/**
 * Un canal **propio**: lo que se publica y como se reparte la invitacion.
 *
 * Como `CanalScreen` de ui/CanalScreen.kt: la barra con avatar, nombre y
 * subtitulo y todo lo demas en «⋮» (O53 de docs/diseno-apariencia.md). Sin
 * onion todavia no hay invitacion que dar, y eso se dice en una banda en vez
 * de ensenar un enlace roto: la direccion del canal solo existe cuando Tor ha
 * estado en linea una vez desde que se creo.
 */
@Composable
fun PanelCanalPropio(
    servicios: ServiciosEscritorio,
    canal: CanalPropioUi,
    /** En el telefono: «Volver» delante, como la barra de Android. */
    alVolver: (() -> Unit)? = null,
    /** §19.9 (O115): abierto desde un resultado de la lista. */
    busquedaInicial: BusquedaInicial? = null,
) {
    val id = canal.canalId
    val est = remember(id) { EstadoCanalPc() }
    // «Publicar» del perfil (§19.8) lleva al campo de escribir.
    val focoPublicar = remember(id) { FocusRequester() }
    // El borrador de un canal propio (2.22.1, §4.125), como en un chat.
    var texto by remember(id) { mutableStateOf(runCatching { servicios.estadoChats.de(id).borrador }.getOrDefault("")) }
    GuardarBorradorPc(servicios, id, texto)
    val tituloAbrir = stringResource(Res.string.adjuntar_archivo)
    var noEsImagen by remember(id) { mutableStateOf(false) }
    // La foto elegida, ya limpia y acotada, esperando su pie (como Android).
    var fotoPendiente by remember(id) { mutableStateOf<ByteArray?>(null) }
    var viendoInvitacion by remember(id) { mutableStateOf(false) }
    var eligiendoContacto by remember(id) { mutableStateOf(false) }
    var eligiendoFotoCanal by remember(id) { mutableStateOf(false) }
    var fotoCanalNoVale by remember(id) { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    fun enFondo(bloque: () -> Unit) {
        ambito.launch { withContext(Dispatchers.IO) { runCatching(bloque) } }
    }
    // La nota de voz del canal, como `CanalScreen` de Android: la grabadora de
    // las notas del chat (Ogg Opus, lo mismo que publica Android desde la
    // 1.11.1) y, al acabar, el pie en un dialogo. Lo que pase de
    // `Canal.MAX_MEDIA_BYTES` no se publica (el motor se negaria): se avisa.
    var vozPendiente by remember(id) { mutableStateOf<ByteArray?>(null) }
    var avisoVoz by remember(id) { mutableStateOf<StringResource?>(null) }
    var manosLibres by remember(id) { mutableStateOf(false) }
    val control = remember(id) {
        ControlNotaVoz(
            ambito,
            alNota = { _, bytes ->
                manosLibres = false
                if (bytes.size > Canal.MAX_MEDIA_BYTES) avisoVoz = Res.string.canal_voz_demasiado_larga
                else vozPendiente = bytes
            },
            alAviso = { aviso ->
                manosLibres = false
                avisoVoz = when (aviso) {
                    AvisoNota.SIN_PERMISO -> Res.string.voice_needs_permission
                    AvisoNota.FALLO -> Res.string.voice_failed
                    AvisoNota.CORTA -> Res.string.voice_too_short
                }
            },
        )
    }
    LaunchedEffect(control.grabando) { if (!control.grabando) manosLibres = false }
    LaunchedEffect(avisoVoz) {
        if (avisoVoz != null) {
            delay(4000)
            avisoVoz = null
        }
    }
    // El microfono nunca queda abierto al salir del canal (Android hace lo
    // mismo). Con un ambito propio: el de la pantalla se cancela al irse.
    DisposableEffect(control) {
        onDispose {
            if (control.grabando) {
                control.cancelar()
                CoroutineScope(Dispatchers.IO).launch { runCatching { Microfono.cancelar() } }
            }
        }
    }
    PantallaCanal(
        servicios = servicios,
        canalId = id,
        nombre = canal.nombre,
        foto = canal.foto,
        esPropio = true,
        fondo = canal.fondo,
        posts = canal.publicaciones,
        vacio = Res.string.canal_vacio_propio,
        alVolver = alVolver,
        est = est,
        busquedaInicial = busquedaInicial,
        acciones = { comunes -> MenuCanalPropio(servicios, canal, comunes, est) },
        perfil = { comunes, modificador ->
            PerfilCanalPropio(
                canal, est, comunes, modificador,
                alInvitacion = { viendoInvitacion = true },
                alPublicar = { runCatching { focoPublicar.requestFocus() } },
                alFoto = { fotoCanalNoVale = false; eligiendoFotoCanal = true },
                alEnviarAContacto = { eligiendoContacto = true },
            )
        },
        avisos = {
            if (canal.onion == null) {
                BandaCanal(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f), vertical = 8) {
                    Text(
                        stringResource(Res.string.canal_sin_onion),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            if (fotoCanalNoVale) {
                BandaCanal(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)) {
                    Text(
                        stringResource(Res.string.perfil_foto_no_vale),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        },
        pie = {
            if (noEsImagen) {
                Text(
                    stringResource(Res.string.no_es_una_imagen),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            avisoVoz?.let { aviso ->
                Text(
                    stringResource(aviso),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (manosLibres && control.grabando) {
                // Tocar el micro: la barra de grabar de Android (`BarraGrabacion`),
                // con descartar y enviar; enviar lleva al pie.
                Box(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp)) {
                    Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp) {
                        Box(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) { BarraGrabacion(control) }
                    }
                }
            } else
            // La barra de publicar de ui/CanalScreen.kt: la foto como icono a
            // la izquierda, el campo con su texto de fondo (no una etiqueta
            // flotante) y, a la derecha, el micro con el campo vacio o
            // «Publicar» con algo escrito.
            // O97 (14-11): la barra flotante, como en el chat: píldora + botón redondo.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 3.dp,
                    modifier = Modifier.weight(1f),
                ) {
                Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val descFoto = stringResource(Res.string.canal_publicar_foto)
                IconButton(
                    onClick = {
                        noEsImagen = false
                        // Lo que se publica en un canal lo sirve el propio onion a
                        // cada lector que sondee, asi que no vale publicar cualquier
                        // cosa: se comprueba que sea una imagen, se limpian sus
                        // metadatos y se acota, igual que en un chat.
                        elegirFotoCanal(ambito, tituloAbrir) { bytes ->
                            val limpia = withContext(Dispatchers.IO) {
                                runCatching { bytes?.let { Imagenes.paraTope(it, TOPE_CUERPO_CANAL)?.jpeg } }.getOrNull()
                            }
                            if (limpia == null) noEsImagen = true else fotoPendiente = limpia
                        }
                    },
                    modifier = Modifier.size(40.dp),
                ) { IconoPc(Res.drawable.ic_camara, descFoto, tamano = 22.dp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (control.grabando) {
                    // Mantener el micro: punto, contador y «desliza para cancelar».
                    IndicadorGrabando(
                        control.milisegundos, control.cancelando,
                        Modifier.weight(1f).padding(horizontal = 8.dp),
                    )
                } else {
                    OutlinedTextField(
                        value = texto,
                        onValueChange = { texto = it },
                        placeholder = {
                            Text(
                                stringResource(Res.string.canal_publicar_placeholder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.weight(1f).focusRequester(focoPublicar),
                        maxLines = 6,
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                            unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                        ),
                    )
                }
                }
                }
                Spacer(Modifier.width(6.dp))
                // El sitio de la derecha lo comparten el micro y «Publicar», como
                // en Android: vacio se graba, con algo escrito se publica. Sin
                // micro en esta maquina, «Publicar» apagado mientras no haya texto.
                if ((texto.isBlank() || control.grabando) && Microfono.disponible) {
                    BotonMicrofono(control, alTocar = {
                        manosLibres = true
                        control.empezar()
                    })
                } else BotonRedondoPc(
                    Res.drawable.ic_enviar,
                    stringResource(Res.string.canal_publicar),
                    habilitado = texto.isNotBlank(),
                ) {
                    val cuerpo = texto.trim()
                    if (cuerpo.isNotEmpty()) {
                        texto = ""
                        enFondo { servicios.canales.publicar(id, cuerpo) }
                    }
                }
            }
        },
    )
    fotoPendiente?.let { jpeg ->
        DialogoPieDeFoto(
            jpeg = jpeg,
            alCerrar = { fotoPendiente = null },
            alPublicar = { pie ->
                fotoPendiente = null
                enFondo { servicios.canales.publicarFoto(id, jpeg, pie) }
            },
        )
    }
    vozPendiente?.let { opus ->
        DialogoPieDeVoz(
            nota = opus,
            alCerrar = { vozPendiente = null },
            alPublicar = { pie ->
                vozPendiente = null
                // Los bytes Ogg Opus tal cual bajo `CUERPO_VOZ`, como Android.
                enFondo { servicios.canales.publicarVoz(id, opus, pie) }
            },
        )
    }
    if (viendoInvitacion) {
        DialogoInvitacionCanal(
            servicios, id,
            alCerrar = { viendoInvitacion = false },
            alEnviarAContacto = { viendoInvitacion = false; eligiendoContacto = true },
        )
    }
    if (eligiendoContacto) {
        val estadoMotor by servicios.engine.state.collectAsState()
        DialogoEnviarInvitacion(
            contactos = estadoMotor.contacts.filterNot { it.esPropio },
            alCerrar = { eligiendoContacto = false },
            alElegir = { peerId ->
                eligiendoContacto = false
                // Por la sesion 1:1 que ya existe (bajo PQXDH), como Android.
                enFondo {
                    servicios.canales.invitacionDe(id)?.let { inv ->
                        servicios.engine.sendText(peerId, Canal.encodeInvitacion(inv))
                    }
                }
            },
        )
    }
    if (eligiendoFotoCanal) {
        // La de las fotos y la de la cámara (O74) llevan el mismo recorte cuadrado.
        suspend fun ponerFotoCanal(bytes: ByteArray?) {
            val limpia = withContext(Dispatchers.IO) {
                runCatching {
                    bytes?.let { Imagenes.paraPerfil(it, LADO_FOTO_DEL_CANAL, PerfilPayload.MAX_FOTO_BYTES)?.jpeg }
                }.getOrNull()
            }
            if (limpia == null) fotoCanalNoVale = true
            else enFondo { servicios.canales.setFotoCanal(id, limpia) }
        }
        DialogoFotoCanal(
            tieneFoto = canal.foto != null,
            alCerrar = { eligiendoFotoCanal = false },
            alGaleria = { elegirFotoCanal(ambito, tituloAbrir) { bytes -> ponerFotoCanal(bytes) } },
            alCamara = { jpeg -> ambito.launch { ponerFotoCanal(jpeg) } },
            alQuitar = { enFondo { servicios.canales.setFotoCanal(id, null) } },
        )
    }
}

/** Un canal **ajeno**: se lee y se sondea, y nada mas. */
@Composable
fun PanelCanalSuscrito(
    servicios: ServiciosEscritorio,
    sus: SuscripcionUi,
    /** En el telefono: «Volver» delante, como la barra de Android. */
    alVolver: (() -> Unit)? = null,
    /** §19.9 (O115): abierto desde un resultado de la lista. */
    busquedaInicial: BusquedaInicial? = null,
) {
    // La traducción del canal (docs/diseno-traduccion-chats.md §7.3): cada
    // publicación con la clave `c:<canal>:<seq>`; el nombre del canal no se traduce.
    val nombresPropios = remember(sus.nombre, sus.nombreOficial) { nombresProtegidos(sus.nombre, sus.nombreOficial) }
    val traduccion = rememberTraduccionDeChat(servicios, sus.canalId, nombresPropios) {
        it.guardadasConPrefijo(IndiceTraduccion.prefijoCanal(sus.canalId))
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalTraduccionChat provides traduccion) {
        DialogoDescargarIdioma(traduccion)
        PanelCanalSuscritoDentro(servicios, sus, alVolver, busquedaInicial)
    }
}

/** El canal suscrito en sí; [PanelCanalSuscrito] le pone alrededor su traducción. */
@Composable
private fun PanelCanalSuscritoDentro(
    servicios: ServiciosEscritorio,
    sus: SuscripcionUi,
    alVolver: (() -> Unit)?,
    busquedaInicial: BusquedaInicial?,
) {
    val id = sus.canalId
    val est = remember(id) { EstadoCanalPc() }
    val ambito = rememberCoroutineScope()
    fun enFondo(bloque: () -> Unit) {
        ambito.launch { withContext(Dispatchers.IO) { runCatching(bloque) } }
    }
    // Abrir el canal lo sondea (O301): quien tiene la app abierta ve lo último —un directo que acaba de empezar— sin
    // pulsar «Actualizar». No más de una vez por minuto y canal (`Canales.sondearAlAbrir`): entrar y salir no repite.
    // En la demostración no: su canal es de mentira y no hay a quién preguntar.
    LaunchedEffect(id) {
        if (!ModoCapturas.activo) withContext(Dispatchers.IO) { runCatching { servicios.canales.sondearAlAbrir(id) } }
    }
    PantallaCanal(
        servicios = servicios,
        canalId = id,
        nombre = sus.nombre,
        foto = sus.foto,
        esPropio = false,
        fondo = sus.fondo,
        posts = sus.posts,
        vacio = Res.string.canal_vacio_suscrito,
        alVolver = alVolver,
        est = est,
        busquedaInicial = busquedaInicial,
        acciones = { comunes ->
            // Apagado mientras hay un sondeo de este canal en marcha, sea de esta pulsación o el de segundo plano (O291).
            // Como los botones de la cabecera de un chat (prueba final del 30-11): en el PC, icono y texto; en el
            // teléfono, el icono (con su nombre para quien no ve), como el resto de su barra.
            val enMarcha = sondeoEnMarcha(servicios.canales, id)
            if (enTelefono) {
                IconButton(onClick = { enFondo { servicios.canales.sondear(id) } }, enabled = !enMarcha) {
                    IconoPc(Res.drawable.ic_actualizar, stringResource(Res.string.canal_actualizar), tamano = 24.dp, color = LocalContentColor.current)
                }
            } else {
                TextButton(onClick = { enFondo { servicios.canales.sondear(id) } }, enabled = !enMarcha) {
                    IconoYTexto(Res.drawable.ic_actualizar, stringResource(Res.string.canal_actualizar))
                }
            }
            MenuCanalSuscrito(servicios, sus, comunes, est)
        },
        perfil = { comunes, modificador -> PerfilCanalSuscrito(sus, est, comunes, modificador) },
        avisos = {
            // El interruptor del sondeo de fondo, a la vista y no enterrado en
            // el menu: es la decision de coste de quien lee (opt-in, §6 del
            // diseño de canales). Como la banda de ui/CanalScreen.kt.
            var sondeo by remember(id, sus.sondeoFondo) { mutableStateOf(sus.sondeoFondo) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.canal_sondeo_fondo), style = MaterialTheme.typography.bodySmall)
                    Text(
                        stringResource(Res.string.canal_sondeo_fondo_detalle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = sondeo, onCheckedChange = { activo ->
                    sondeo = activo
                    enFondo { servicios.canales.setSondeoFondo(id, activo) }
                })
            }
            // El «no responde desde…»: contabilidad local de sondeos. (En la demostración el canal es de mentira y
            // nunca contesta: ahí no se dice, que salía encima de sus publicaciones de ejemplo.)
            if (sus.inalcanzable && !ModoCapturas.activo) {
                val desde = horaDe(sus.ultimoOk)
                BandaCanal(MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Text(
                        if (desde != null) stringResource(Res.string.canal_no_responde_desde, desde)
                        else stringResource(Res.string.canal_no_responde_nunca),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            // Un hueco en la historia lo decide quien lee, no el programa:
            // aceptarlo es renunciar a lo que falta, y eso se pulsa.
            if (sus.historiaRecortada) {
                BandaCanal(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)) {
                    Text(
                        stringResource(Res.string.canal_recortado_aviso),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        enFondo {
                            servicios.canales.aceptarRecorte(id)
                            servicios.canales.sondear(id)
                        }
                    }) { Text(stringResource(Res.string.canal_recortado_aceptar)) }
                }
            }
            // El canal corto su clave (o es de la 1.x): con esta invitacion ya
            // no llega nada nuevo. Se dice, y se dice que lo leido no se pierde.
            if (sus.claveCaducada || sus.versionAnterior) {
                BandaCanal(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)) {
                    Text(
                        stringResource(
                            if (sus.versionAnterior) Res.string.canal_version_anterior_aviso else Res.string.canal_caducada_aviso,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        },
        pie = {},
    )
}

/** Lo que la barra ofrece igual a un canal propio y a uno ajeno (el principio del menu de Android). */
private class AccionesCanal(
    val buscar: () -> Unit,
    val fondo: () -> Unit,
    val nota: () -> Unit,
)

/**
 * §19.8 (O114, 16-11): las banderas de los diálogos de un canal, que encienden
 * igual el ⋮ y el perfil del canal. Los diálogos los pinta cada menú.
 */
private class EstadoCanalPc {
    var perfil by mutableStateOf(false)
    var viendoFoto by mutableStateOf(false)
    var renombrando by mutableStateOf(false)
    var etapa by mutableStateOf(false)
    var corte by mutableStateOf(false)
    var recorte by mutableStateOf(false)
    var borrando by mutableStateOf(false)
    var ttl by mutableStateOf(false)
    var vaciando by mutableStateOf(false)
    var denunciando by mutableStateOf(false)
}

/**
 * Lo comun a los dos paneles, como `CanalScreen` (ui/CanalScreen.kt): la barra
 * (o la de buscar), las bandas de aviso, las publicaciones sobre el fondo del
 * canal y, en uno propio, la barra de publicar. El fondo y la nota son locales
 * y se guardan aqui; lo demas lo pone cada panel. §19.8: tocar la barra abre el
 * perfil del canal ([perfil]), a la derecha en el PC y encima en el teléfono.
 */
@Composable
private fun PantallaCanal(
    servicios: ServiciosEscritorio,
    canalId: String,
    nombre: String,
    foto: ByteArray?,
    esPropio: Boolean,
    fondo: String?,
    posts: List<PostUi>,
    vacio: StringResource,
    alVolver: (() -> Unit)?,
    est: EstadoCanalPc,
    busquedaInicial: BusquedaInicial?,
    acciones: @Composable (AccionesCanal) -> Unit,
    avisos: @Composable () -> Unit,
    pie: @Composable () -> Unit,
    perfil: @Composable (AccionesCanal, Modifier) -> Unit,
) {
    val ambito = rememberCoroutineScope()
    fun enFondo(bloque: () -> Unit) {
        ambito.launch { withContext(Dispatchers.IO) { runCatching(bloque) } }
    }
    // El fondo propio del canal (O32): el token se guarda con
    // `Canales.setFondo` y se pinta en el acto; sin el suyo, el de Apariencia.
    var fondoActual by remember(canalId, fondo) { mutableStateOf(fondo) }
    var eligiendoFondo by remember(canalId) { mutableStateOf(false) }
    // La nota privada del canal (1.14.0): local, cifrada, nunca viaja. Se lee
    // de la base fuera del hilo de la interfaz, como la del chat.
    var nota by remember(canalId) { mutableStateOf("") }
    var editandoNota by remember(canalId) { mutableStateOf(false) }
    LaunchedEffect(canalId) {
        val leida = withContext(Dispatchers.IO) {
            runCatching { servicios.ajustes.estadoDeChats()[canalId]?.nota }.getOrNull().orEmpty()
        }
        if (nota.isEmpty()) nota = leida
    }

    // §19.9 (O116, 16-11): la búsqueda del chat (§18.5) sobre las
    // publicaciones: la píldora, sin mayúsculas ni tildes, «3 de 12» con ↑ ↓,
    // el calendario y la palabra resaltada. Local: recorre lo ya descifrado.
    val lista = remember(canalId) { LazyListState() }
    var buscando by remember(canalId) { mutableStateOf(busquedaInicial != null) }
    var consulta by remember(canalId) { mutableStateOf(busquedaInicial?.consulta.orEmpty()) }
    var matchActual by remember(canalId) { mutableIntStateOf(0) }
    var resaltadoSeq by remember(canalId) { mutableStateOf<Int?>(null) }
    var eligiendoFecha by remember(canalId) { mutableStateOf(false) }
    var avisoFecha by remember(canalId) { mutableStateOf(false) }
    val consultaNorm = remember(consulta) { normalizarBusqueda(consulta.trim()) }
    val coincidencias = remember(posts, consultaNorm) {
        if (consultaNorm.isEmpty()) emptyList()
        else posts.indices.filter { normalizarBusqueda(posts[it].texto).contains(consultaNorm) }
    }
    /** Ajustes → Apariencia: sin animaciones si se han reducido (o lo pide el sistema). */
    val reducidas = animacionesReducidas()
    val saltarA: (Int) -> Unit = { indice ->
        if (indice in posts.indices) {
            resaltadoSeq = posts[indice].seq
            ambito.launch { lista.irA(indice, reducidas) }
        }
    }
    LaunchedEffect(resaltadoSeq) {
        if (resaltadoSeq != null) {
            delay(1600)
            resaltadoSeq = null
        }
    }
    fun indiceInicial(b: BusquedaInicial?): Int? =
        b?.seq?.let { seq -> coincidencias.indexOfFirst { posts[it].seq == seq }.takeIf { it >= 0 } }
    LaunchedEffect(consultaNorm) {
        if (consultaNorm.isNotEmpty() && coincidencias.isNotEmpty()) {
            // Empieza por la más reciente o, desde la lista (O115), por la tocada.
            matchActual = indiceInicial(busquedaInicial?.takeIf { it.consulta == consulta }) ?: coincidencias.lastIndex
            saltarA(coincidencias[matchActual])
        }
    }
    LaunchedEffect(busquedaInicial) {
        val b = busquedaInicial ?: return@LaunchedEffect
        buscando = true
        if (consulta != b.consulta) consulta = b.consulta
        else indiceInicial(b)?.let { matchActual = it; saltarA(coincidencias[it]) }
    }
    // Lo ultimo publicado esta abajo, como en Android: al abrir y al llegar algo.
    LaunchedEffect(canalId, posts.size) {
        if (posts.isNotEmpty() && consulta.isBlank()) lista.scrollToItem(posts.size - 1)
    }
    val comunes = AccionesCanal(
        buscar = { buscando = true },
        fondo = { eligiendoFondo = true },
        nota = { editandoNota = true },
    )
    val actualVisible = if (coincidencias.isEmpty()) 0 else matchActual.coerceIn(0, coincidencias.lastIndex)

    Row(Modifier.fillMaxSize()) {
    Box(Modifier.weight(1f).fillMaxHeight()) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (buscando) {
            BarraBusquedaChat(
                consulta = consulta,
                alCambiar = { consulta = it },
                total = coincidencias.size,
                actual = actualVisible,
                alAnterior = {
                    if (coincidencias.isNotEmpty() && actualVisible > 0) {
                        matchActual = actualVisible - 1
                        saltarA(coincidencias[matchActual])
                    }
                },
                alSiguiente = {
                    if (coincidencias.isNotEmpty() && actualVisible < coincidencias.lastIndex) {
                        matchActual = actualVisible + 1
                        saltarA(coincidencias[matchActual])
                    }
                },
                alCerrar = { buscando = false; consulta = "" },
                alCalendario = { eligiendoFecha = true },
            )
        } else {
            BarraCanal(
                nombre = nombre,
                foto = foto,
                canalId = canalId,
                esPropio = esPropio,
                alVolver = alVolver,
                alPerfil = { est.perfil = !est.perfil },
            ) { acciones(comunes) }
        }
        avisos()
        // Un directo de este canal en marcha en este aparato (emitiendo o mirando), o cómo acabó el último.
        BandaDirectoCanalPc(servicios, canalId)
        // O97 (14-11): el fondo va bajo las publicaciones Y la barra de
        // publicar, que flota sobre él (dentro, «ninguno» para no pintarlo dos veces).
        Column(Modifier.weight(1f).fillMaxWidth().fondoDeChatConDefecto(fondoActual)) {
            Publicaciones(
                // (Capturas: el directo de mentira de `--pantalla=directo-…` pone su tarjeta al final.)
                posts + listOfNotNull(DirectoCanalDePrueba.post(posts)), vacio,
                modifier = Modifier.weight(1f),
                servicios = servicios,
                canalId = canalId,
                esPropio = esPropio,
                fondo = FondosChat.NINGUNO,
                lista = lista,
                resaltado = resaltadoSeq,
                resaltar = if (buscando) consultaNorm else "",
                seqActual = coincidencias.getOrNull(actualVisible)?.let { posts[it].seq },
            )
            pie()
        }
    }
    // En el teléfono, el perfil tapa el canal entero (como el del contacto).
    if (est.perfil && enTelefono) perfil(comunes, Modifier.fillMaxSize())
    }
    if (est.perfil && !enTelefono) {
        Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
        perfil(comunes, Modifier.width(ANCHO_PANEL_PERFIL).fillMaxHeight())
    }
    }
    if (eligiendoFondo) {
        DialogoFondo(actual = fondoActual, alCerrar = { eligiendoFondo = false }) { elegido ->
            eligiendoFondo = false
            fondoActual = elegido
            enFondo { servicios.canales.setFondo(canalId, elegido) }
        }
    }
    if (editandoNota) {
        DialogoNota(
            actual = nota,
            alGuardar = { escrita ->
                nota = escrita
                enFondo { servicios.estadoChats.nota(canalId, escrita) }
            },
        ) { editandoNota = false }
    }
    if (eligiendoFecha) {
        DialogoFechaBusqueda(
            alCerrar = { eligiendoFecha = false },
            alElegir = { dia ->
                eligiendoFecha = false
                val buscado = diasDesdeEpoca(dia.anio, dia.mes, dia.dia)
                val i = posts.indexOfFirst { val d = diaDe(it.fechaSegundos); diasDesdeEpoca(d.anio, d.mes, d.dia) >= buscado }
                if (i < 0) avisoFecha = true else saltarA(i)
            },
        )
    }
    if (avisoFecha) DialogoAvisoPc(stringResource(Res.string.buscar_fecha_nada)) { avisoFecha = false }
    if (est.viendoFoto && foto != null) VisorFotoCanal(foto, nombre) { est.viendoFoto = false }
}

/**
 * La barra del canal, como la `TopAppBar` de ui/CanalScreen.kt y la de
 * `CabeceraChat`: fondo surfaceContainer, «Volver» en el telefono, el avatar de
 * 34 dp, el nombre en seminegrita y debajo si es tuyo o solo de lectura. §19.8
 * (O114): foto y nombre abren el perfil del canal. Las acciones las pone cada panel.
 */
@Composable
private fun BarraCanal(
    nombre: String,
    foto: ByteArray?,
    canalId: String,
    esPropio: Boolean,
    alVolver: (() -> Unit)?,
    alPerfil: () -> Unit,
    acciones: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = if (alVolver != null) 4.dp else 16.dp, vertical = if (alVolver != null) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (alVolver != null) {
            // `BotonAtras` de ui/Components.kt: 24 dp, del color del texto de la barra.
            IconButton(onClick = alVolver) {
                IconoPc(Res.drawable.ic_atras, stringResource(Res.string.volver), tamano = 24.dp, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                .clickable(onClickLabel = stringResource(Res.string.perfil_cd, nombre), onClick = alPerfil),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(nombre = nombre, id = canalId, foto = foto, tamano = 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    nombre,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(if (esPropio) Res.string.canal_subtitulo_propio else Res.string.canal_subtitulo_suscrito),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        acciones()
    }
}

/** Una banda de aviso a todo el ancho bajo la barra, como las de ui/CanalScreen.kt. */
@Composable
private fun BandaCanal(
    fondo: Color,
    vertical: Int = 6,
    contenido: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(fondo)
            .padding(horizontal = 16.dp, vertical = vertical.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = contenido,
    )
}

/**
 * Una foto para el canal. En el telefono, el selector de fotos del sistema
 * (como el `PickVisualMedia` de Android); en el PC, el de ficheros, mirando el
 * tamano **antes** de leerla entera: no vale meter en memoria cualquier cosa.
 * [alTener] recibe null si no se pudo leer o es demasiado grande; al cancelar
 * no se le llama.
 */
private fun elegirFotoCanal(ambito: CoroutineScope, titulo: String, alTener: suspend (ByteArray?) -> Unit) {
    if (enTelefono) {
        SelectorFotos.elegir(titulo) { bytes ->
            if (bytes != null) ambito.launch { alTener(if (bytes.size.toLong() > TOPE_FOTO_CANAL) null else bytes) }
        }
        return
    }
    Ficheros.abrir(titulo) { f ->
        if (f == null) return@abrir
        ambito.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { if (f.length() > TOPE_FOTO_CANAL) null else f.leerBytes() }.getOrNull()
            }
            Ficheros.terminar(f)
            alTener(bytes)
        }
    }
}

@Composable
internal fun Publicaciones(
    posts: List<PostUi>,
    vacio: StringResource,
    modifier: Modifier = Modifier,
    /** Para la tarjeta de un post que es un lugar (docs/diseno-lugar-en-mapa.md §10). */
    servicios: ServiciosEscritorio? = null,
    /** De qué canal son y si es mío: para la tarjeta de un directo (fase 5). */
    canalId: String? = null,
    esPropio: Boolean = false,
    /** El fondo propio del canal (token de `FondosChat`); null = el de Apariencia. */
    fondo: String? = null,
    /** La lista, para que la busqueda pueda saltar a una publicacion. */
    lista: LazyListState? = null,
    /** El `seq` de la publicacion a la que acaba de saltar la busqueda. */
    resaltado: Int? = null,
    /** §19.9 (O116): la búsqueda normalizada a resaltar ("" = nada) y la publicación actual (fuerte). */
    resaltar: String = "",
    seqActual: Int? = null,
) {
    val listaPropia = remember { LazyListState() }
    // Lo mío no se traduce: solo las publicaciones de un canal al que estoy suscrito.
    val traducible = !esPropio && canalId != null && LocalTraduccionChat.current != null
    if (posts.isEmpty()) {
        // En tarjeta, como `TarjetaVacia` con `ic_canal` en ui/CanalScreen.kt,
        // y sobre el fondo del canal como alli.
        // Un canal tuyo vacio y uno ajeno vacio no dicen lo mismo: en el tuyo
        // falta que publiques; en el ajeno, que publiquen.
        Box(modifier = modifier.fillMaxWidth().fondoDeChatConDefecto(fondo), contentAlignment = Alignment.Center) {
            TarjetaVaciaChat(Res.drawable.ic_canal, stringResource(vacio))
        }
        return
    }
    // Las publicaciones en burbujas, como `BurbujaCanal` (ui/CanalScreen.kt):
    // todas del lado de quien publica, surfaceContainerHigh, radios de 18 con
    // la esquina de 4, margenes de 14/10 y 6 dp entre una y otra.
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    // 340 dp en el telefono, como Android; en el PC, la regla de las burbujas
    // del chat (70 % del panel con un tope de 480 dp).
    val anchoBurbuja = if (enTelefono) 340.dp else (maxWidth * 0.7f).coerceAtMost(480.dp)
    // Desde la fase 3: el fondo de chat (el del canal o, sin el, el de por
    // defecto), la separación, la forma y el relleno de Ajustes → Apariencia
    // (por defecto, lo de arriba).
    val densidad = LocalApariencia.current.densidad
    val forma = formaBurbuja(saliente = false)
    LazyColumn(
        state = lista ?: listaPropia,
        modifier = Modifier.fillMaxSize().fondoDeChatConDefecto(fondo),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(densidad.separacion.dp),
    ) {
        items(posts, key = { it.seq }) { p ->
            Column(
                modifier = Modifier
                    .widthIn(max = anchoBurbuja)
                    .clip(forma)
                    // El destello del salto de la busqueda, como en Android.
                    .background(
                        if (p.seq == resaltado) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                    )
                    .padding(horizontal = densidad.burbujaH.dp, vertical = densidad.burbujaV.dp),
            ) {
                // Una publicacion puede ser una foto o una nota de voz, y el
                // texto es su pie: pintar solo el texto dejaba una linea vacia
                // donde hay algo.
                when (p.tipoMedia) {
                    Canal.CUERPO_DIRECTO -> TarjetaDirectoCanalPc(servicios, canalId, esPropio, p)
                    Canal.CUERPO_FOTO -> FotoDePublicacion(p.media)
                    Canal.CUERPO_VOZ -> {
                        val nota = p.media
                        if (nota != null && nota.isNotEmpty()) {
                            // Se oye como una nota del chat, con su velocidad (O75).
                            // El id lleva el contenido: dos canales tienen el mismo seq.
                            val idVoz = remember(p.seq, nota) { "canal-voz-${p.seq}-${nota.contentHashCode()}" }
                            // La misma pieza que la nota del chat (O90), con los bytes de la publicacion.
                            BurbujaVoz(
                                id = idVoz,
                                etiqueta = stringResource(Res.string.voice_note),
                                tamanoBytes = nota.size.toLong(),
                                duracion = ::duracionNotaMs,
                                cargar = { nota },
                            )
                            // «Transcribir» (§9): la nota de un canal ajeno; ya está en memoria.
                            if (!esPropio && canalId != null) {
                                TranscripcionNota(
                                    IndiceTraduccion.claveCanal(canalId, p.seq.toLong()), remitente = canalId,
                                    colorFondo = MaterialTheme.colorScheme.surfaceContainerHighest,
                                ) { nota }
                            }
                        } else {
                            Text(
                                stringResource(Res.string.canal_post_voz),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    else -> Unit
                }
                if (p.texto.isNotBlank()) {
                    // Un post que es solo un lugar, como tarjeta (docs/diseno-lugar-en-mapa.md §10).
                    val lugar = lugarDe(p.texto)
                    if (lugar != null && servicios != null) TarjetaLugar(servicios, lugar)
                    else {
                        // Traducción (docs/diseno-traduccion-chats.md §7): solo en un canal ajeno. Con ella, el
                        // original arriba, pequeño y gris, y la etiqueta; el chip va debajo, dentro de la burbuja
                        // (una publicación no tiene nada fuera de ella).
                        val claveTraduccion = if (traducible) IndiceTraduccion.claveCanal(canalId.orEmpty(), p.seq.toLong()) else ""
                        ConTraduccion(claveTraduccion, if (traducible) IndiceTraduccion.TIPO_TEXTO else SIN_TRADUCCION) { apagado ->
                            SelectionContainer {
                                val cuerpo = remember(p.texto, resaltar, p.seq == seqActual) {
                                    resaltarCoincidencias(AnnotatedString(p.texto), resaltar, fuerte = p.seq == seqActual)
                                }
                                if (apagado) Text(cuerpo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else Text(cuerpo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        if (traducible) {
                            ChipTraducir(
                                listOf(TraduccionDeChat.Parte(claveTraduccion, IndiceTraduccion.TIPO_TEXTO, p.texto)),
                                remitente = canalId,
                                colorFondo = MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                // El pie de Android es la fecha del publicador, no el numero, y
                // siempre «d MMM HH:mm», tambien en las de hoy (O19).
                Text(
                    horaDe(p.fechaSegundos).orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    }
}

/**
 * Lado largo al que se descodifica la foto de una publicacion. Se pinta a 320
 * dp de alto como mucho, asi que no hace falta mas; y **no** vale
 * `decodificarImagen`, que tiene un tope de un megapixel: una foto de canal
 * sale de `Imagenes.paraTope` con hasta 2048 px de lado (una captura de
 * telefono queda en 921x2048, casi dos megapixeles) y se quedaba sin dibujar
 * mientras los suscriptores del telefono si la veian (fallo 95, 03-10-2026).
 * El visor de fotos del chat ya descodificaba acotando; aqui faltaba.
 */
private const val LADO_FOTO_CANAL = 1024

/** La foto de una publicacion, descodificada fuera del hilo que pinta. */
@Composable
private fun FotoDePublicacion(media: ByteArray?) {
    if (media == null || media.isEmpty()) return
    var imagen by remember(media.size, media.contentHashCode()) {
        mutableStateOf<ImageBitmap?>(null)
    }
    LaunchedEffect(media.size, media.contentHashCode()) {
        imagen = withContext(Dispatchers.Default) { decodificarImagenAcotada(media, LADO_FOTO_CANAL) }
    }
    imagen?.let {
        Image(
            bitmap = it,
            contentDescription = stringResource(Res.string.canal_post_foto),
            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).padding(bottom = 4.dp),
            contentScale = ContentScale.Fit,
        )
    }
}

/** La foto del canal a pantalla completa, como `VisorFotoPerfil` de ui/Components.kt. */
@Composable
private fun VisorFotoCanal(foto: ByteArray, nombre: String, alCerrar: () -> Unit) {
    var imagen by remember(foto.size, foto.contentHashCode()) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(foto.size, foto.contentHashCode()) {
        imagen = withContext(Dispatchers.Default) { decodificarImagenAcotada(foto, LADO_FOTO_DEL_CANAL * 2) }
    }
    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).clickable(onClick = alCerrar), contentAlignment = Alignment.Center) {
            imagen?.let {
                Image(
                    bitmap = it,
                    contentDescription = nombre,
                    contentScale = ContentScale.Fit,
                    // Cuadrada y a todo el ancho (con tope en el PC): son 256 px estirados, y se asume.
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp).aspectRatio(1f),
                )
            }
            Text(
                nombre,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp),
            )
            IconButton(onClick = alCerrar, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.cerrar), tamano = 22.dp, color = Color.White)
            }
        }
    }
}

/** El pie de la foto elegida: miniatura y campo, y de ahi a publicar (como Android). */
@Composable
private fun DialogoPieDeFoto(jpeg: ByteArray, alCerrar: () -> Unit, alPublicar: (String) -> Unit) {
    var pie by remember(jpeg) { mutableStateOf("") }
    var miniatura by remember(jpeg) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(jpeg) {
        miniatura = withContext(Dispatchers.Default) { decodificarImagenAcotada(jpeg, LADO_FOTO_CANAL) }
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.canal_publicar_foto)) },
        text = {
            Column {
                miniatura?.let {
                    Image(
                        bitmap = it,
                        contentDescription = stringResource(Res.string.canal_post_foto),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pie,
                    onValueChange = { pie = it },
                    placeholder = { Text(stringResource(Res.string.canal_pie_placeholder)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { alPublicar(pie) }) { Text(stringResource(Res.string.canal_publicar)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** El pie de la nota de voz recien grabada, como el dialogo de ui/CanalScreen.kt: su duracion y el pie. */
@Composable
private fun DialogoPieDeVoz(nota: ByteArray, alCerrar: () -> Unit, alPublicar: (String) -> Unit) {
    var pie by remember(nota) { mutableStateOf("") }
    val duracion = remember(nota) { duracionNotaMs(nota) }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.canal_publicar_voz)) },
        text = {
            Column {
                Text(tiempo(duracion), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pie,
                    onValueChange = { pie = it },
                    placeholder = { Text(stringResource(Res.string.canal_pie_placeholder)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { alPublicar(pie) }) { Text(stringResource(Res.string.canal_publicar)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * «Foto del canal»: de la galeria, con la camara o quitar la que hay
 * (`FotoOrigenDialog` de ui/Components.kt). La de la camara vuelve por
 * [alCamara] sin pasar por ningun chat ([DialogoCamaraFoto], O74).
 */
@Composable
private fun DialogoFotoCanal(
    tieneFoto: Boolean,
    alCerrar: () -> Unit,
    alGaleria: () -> Unit,
    alCamara: (ByteArray) -> Unit,
    alQuitar: () -> Unit,
) {
    // Con la camara abierta, este dialogo le deja su sitio pero sigue
    // compuesto: si se cerrara, la camara se iria con el.
    var conCamara by remember { mutableStateOf(false) }
    if (conCamara) {
        DialogoCamaraFoto(
            alFoto = { jpeg ->
                alCerrar()
                alCamara(jpeg)
            },
            alCerrar = alCerrar,
        )
        return
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.canal_foto_menu)) },
        text = {
            Column {
                TextButton(onClick = { alCerrar(); alGaleria() }) {
                    IconoPc(Res.drawable.ic_galeria, "", color = LocalContentColor.current)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(Res.string.attach_gallery))
                }
                TextButton(onClick = { conCamara = true }) {
                    IconoPc(Res.drawable.ic_camara, "", color = LocalContentColor.current)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(Res.string.attach_camera))
                }
                if (tieneFoto) {
                    TextButton(onClick = { alCerrar(); alQuitar() }) {
                        IconoPc(Res.drawable.ic_borrar, "", color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(Res.string.perfil_foto_quitar), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * La invitacion del canal, como la de ui/CanalScreen.kt: que da, el QR para
 * apuntar con el movil, copiarla como texto y mandarla por un chat.
 */
@Composable
private fun DialogoInvitacionCanal(
    servicios: ServiciosEscritorio,
    canalId: String,
    alCerrar: () -> Unit,
    alEnviarAContacto: () -> Unit,
) {
    val portapapeles = LocalClipboardManager.current
    // La invitacion sale de la base y **descifra el material sellado del
    // canal**: eso no puede correr en el hilo que pinta. Mientras no este, el
    // dialogo no dice nada; si no la hay, que todavia no hay direccion.
    var cargada by remember(canalId) { mutableStateOf(false) }
    var texto by remember(canalId) { mutableStateOf<String?>(null) }
    var payload by remember(canalId) { mutableStateOf<String?>(null) }
    LaunchedEffect(canalId) {
        withContext(Dispatchers.IO) {
            val inv = runCatching { servicios.canales.invitacionDe(canalId) }.getOrNull()
            texto = inv?.let { Canal.encodeInvitacion(it) }
            payload = inv?.let { deLatin1(Canal.encodeInvitacionBytes(it)) }
        }
        cargada = true
    }
    val estadoMotor by servicios.engine.state.collectAsState()
    val hayContactos = estadoMotor.contacts.any { !it.esPropio }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.canal_invitacion)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                val codigo = payload
                val enlace = texto
                if (!cargada) return@Column
                if (codigo == null || enlace == null) {
                    Text(
                        stringResource(Res.string.canal_sin_onion),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        stringResource(Res.string.canal_invitacion_explicacion),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    CodigoQr(codigo)
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { portapapeles.setText(AnnotatedString(enlace)) }) {
                        Text(stringResource(Res.string.invitations_copy_as_text))
                    }
                    // La forma mas privada de repartirla: por una sesion 1:1 ya
                    // existente (bajo PQXDH), sin pasar por nada.
                    if (hayContactos) {
                        TextButton(onClick = alEnviarAContacto) {
                            Text(stringResource(Res.string.canal_enviar_contacto))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } },
    )
}

/** A quien mandar la invitacion del canal, por su chat cifrado (como Android). */
@Composable
private fun DialogoEnviarInvitacion(contactos: List<ContactUi>, alCerrar: () -> Unit, alElegir: (String) -> Unit) {
    // §19.9 (O117): la píldora de buscar, con el filtro sin tildes del chat.
    var filtro by remember { mutableStateOf("") }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.canal_enviar_contacto)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(Res.string.canal_enviar_contacto_explicacion),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                PildoraBuscar(filtro, { filtro = it }, alCerrar = null, sombra = false, autoFoco = false, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                for (c in contactos.filter { coincideNombre(it.name, filtro) }) {
                    TextButton(onClick = { alElegir(c.peerId) }) { Text(c.name) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
fun DialogoCanalNuevo(servicios: ServiciosEscritorio, alCerrar: () -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    val ambito = rememberCoroutineScope()
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.canal_nuevo)) },
        text = {
            Column {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text(stringResource(Res.string.canal_nombre)) },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text(stringResource(Res.string.canal_descripcion)) },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = nombre.isNotBlank(),
                onClick = {
                    val n = nombre.trim()
                    val d = descripcion.trim()
                    ambito.launch {
                        withContext(Dispatchers.IO) { runCatching { servicios.canales.crearCanal(n, d) } }
                        alCerrar()
                    }
                },
            ) { Text(stringResource(Res.string.canal_crear)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } },
    )
}

/** Suscribirse: pegando la invitacion del canal, o escaneando su QR. */
@Composable
fun DialogoSuscribirse(servicios: ServiciosEscritorio, alCerrar: () -> Unit) {
    var texto by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var escaneando by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    // Escanear en su propia pantalla, como en Android (O44).
    if (escaneando) {
        PantallaEscanearQr(
            titulo = stringResource(Res.string.canal_suscribirse),
            pista = stringResource(Res.string.scan_hint),
            alCancelar = { escaneando = false },
        ) { leido ->
            // Como en el de añadir contacto: base64 antes del campo (15-11-2026).
            texto = Canal.asPastableText(leido)
            error = false
            escaneando = false
        }
        return
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.canal_suscribirse)) },
        text = {
            Column {
                if (escaneando) {
                    VisorQr(alLeer = { leido ->
                        texto = Canal.asPastableText(leido)
                        error = false
                        escaneando = false
                    })
                    return@Column
                }
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it; error = false },
                    label = { Text(stringResource(Res.string.canal_pegar)) },
                    modifier = Modifier.height(140.dp),
                )
                if (error) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(Res.string.canal_error_enlace), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !escaneando && texto.isNotBlank(),
                onClick = {
                    val enlace = texto.trim()
                    ambito.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching {
                                val id = servicios.canales.suscribirse(enlace)
                                // Un sondeo en el momento: si no, el canal
                                // aparece vacio y parece que no funciona.
                                runCatching { servicios.canales.sondear(id) }
                                id
                            }
                        }
                        if (ok.isSuccess) alCerrar() else error = true
                    }
                },
            ) { Text(stringResource(Res.string.canal_suscribirse)) }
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

/** Una entrada del menu «⋮», con su icono delante; en rojo lo que no se deshace. */
@Composable
private fun EntradaMenuCanal(icono: DrawableResource, texto: String, rojo: Boolean = false, alPulsar: () -> Unit) {
    DropdownMenuItem(
        leadingIcon = { IconoPc(icono, texto) },
        text = { Text(texto, color = if (rojo) MaterialTheme.colorScheme.error else Color.Unspecified) },
        onClick = alPulsar,
    )
}

/**
 * «⋮» de la barra. En el teléfono, `BotonMas` de ui/Components.kt (24 dp en onSurfaceVariant); en el PC, icono y
 * «Opciones», como en la cabecera de un chat (prueba final del 30-11: el canal era el único sin texto).
 */
@Composable
private fun BotonMasCanal(alPulsar: () -> Unit) {
    if (enTelefono) {
        IconButton(onClick = alPulsar) { IconoPc(Res.drawable.ic_mas, stringResource(Res.string.opciones), tamano = 24.dp) }
    } else {
        TextButton(onClick = alPulsar) { IconoYTexto(Res.drawable.ic_mas, stringResource(Res.string.opciones)) }
    }
}

/**
 * El ⋮ del dueño de un canal (§19.8, O114): lo de diario —ver el canal,
 * buscar y el fondo—; lo demás vive en el perfil del canal. Aquí se pintan
 * también los diálogos que el perfil enciende.
 *
 * Las dos de clave --empezar etapa y cortar-- van con su explicacion delante,
 * porque no son lo mismo: una **rota** la clave y deja leer lo viejo a quien ya
 * estaba; la otra **corta**, y con eso deja fuera a todo el mundo.
 */
@Composable
private fun MenuCanalPropio(
    servicios: ServiciosEscritorio,
    canal: CanalPropioUi,
    comunes: AccionesCanal,
    est: EstadoCanalPc,
) {
    var menu by remember { mutableStateOf(false) }
    var emitiendoDirecto by remember(canal.canalId) { mutableStateOf(DirectoCanalDePrueba.cual == "emitir" || DirectoCanalDePrueba.cual == "videoemitir") }
    val ambito = rememberCoroutineScope()
    fun enFondo(bloque: () -> Unit) {
        ambito.launch { withContext(Dispatchers.IO) { runCatching(bloque) } }
    }
    Box {
        BotonMasCanal { menu = true }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            EntradaMenuCanal(Res.drawable.ic_info, stringResource(Res.string.perfil_ver_canal)) { menu = false; est.perfil = true }
            // «Emitir en directo» (fase 5, §14.7). Donde no hay micrófono ni altavoz de llamada, no se ofrece.
            if (servicios.mediosLlamada != null) {
                EntradaMenuCanal(Res.drawable.ic_microfono, stringResource(Res.string.directo_canal_menu)) { menu = false; emitiendoDirecto = true }
            }
            EntradaMenuCanal(Res.drawable.ic_buscar, stringResource(Res.string.chat_search)) { menu = false; comunes.buscar() }
            EntradaMenuCanal(Res.drawable.ic_fondo, stringResource(Res.string.fondo_menu)) { menu = false; comunes.fondo() }
        }
    }
    if (emitiendoDirecto) DialogoEmitirDirectoPc(servicios, canal, alCerrar = { emitiendoDirecto = false })
    if (est.renombrando) {
        DialogoTexto(
            titulo = stringResource(Res.string.canal_renombrar),
            explicacion = stringResource(Res.string.canal_renombrar_explicacion),
            inicial = canal.nombre,
            confirmar = stringResource(Res.string.chat_save),
            alCerrar = { est.renombrando = false },
            alConfirmar = { nombre ->
                enFondo { servicios.canales.renombrarCanal(canal.canalId, nombre, canal.descripcion) }
                est.renombrando = false
            },
        )
    }
    if (est.etapa) {
        DialogoConfirmar(
            titulo = stringResource(Res.string.canal_etapa),
            texto = stringResource(Res.string.canal_etapa_explicacion),
            confirmar = stringResource(Res.string.canal_etapa),
            alCerrar = { est.etapa = false },
            alConfirmar = { enFondo { servicios.canales.empezarEtapa(canal.canalId) }; est.etapa = false },
        )
    }
    if (est.corte) {
        DialogoConfirmar(
            titulo = stringResource(Res.string.canal_corte),
            texto = stringResource(Res.string.canal_corte_explicacion),
            confirmar = stringResource(Res.string.canal_corte),
            alCerrar = { est.corte = false },
            alConfirmar = { enFondo { servicios.canales.cortarCanal(canal.canalId) }; est.corte = false },
        )
    }
    if (est.recorte) {
        DialogoRecortar(
            publicaciones = canal.publicaciones.size,
            alCerrar = { est.recorte = false },
            alConfirmar = { conservar ->
                enFondo { servicios.canales.recortarHistoria(canal.canalId, conservar) }
                est.recorte = false
            },
        )
    }
    if (est.borrando) {
        DialogoConfirmar(
            titulo = stringResource(Res.string.canal_borrar),
            texto = stringResource(Res.string.canal_borrar_texto),
            confirmar = stringResource(Res.string.canal_borrar),
            alCerrar = { est.borrando = false },
            alConfirmar = { enFondo { servicios.canales.borrarCanal(canal.canalId) }; est.borrando = false },
        )
    }
}

/**
 * El ⋮ de quien solo **lee** un canal (§19.8): ver el canal, buscar, el
 * fondo, los mensajes temporales y vaciar; lo demás, en su perfil. El sondeo
 * de fondo no está aquí: es la banda de debajo de la barra, como en Android.
 */
@Composable
private fun MenuCanalSuscrito(servicios: ServiciosEscritorio, sus: SuscripcionUi, comunes: AccionesCanal, est: EstadoCanalPc) {
    var menu by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    fun enFondo(bloque: () -> Unit) {
        ambito.launch { withContext(Dispatchers.IO) { runCatching(bloque) } }
    }
    if (est.denunciando) {
        DialogoDenunciar(
            QueSeDenuncia.CANAL,
            alCerrar = { est.denunciando = false },
            cortar = stringResource(Res.string.canal_borrar_suscripcion),
            alCortar = { est.borrando = true },
        )
    }
    Box {
        BotonMasCanal { menu = true }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            EntradaMenuCanal(Res.drawable.ic_info, stringResource(Res.string.perfil_ver_canal)) { menu = false; est.perfil = true }
            EntradaMenuCanal(Res.drawable.ic_buscar, stringResource(Res.string.chat_search)) { menu = false; comunes.buscar() }
            EntradaMenuCanal(Res.drawable.ic_fondo, stringResource(Res.string.fondo_menu)) { menu = false; comunes.fondo() }
            EntradaMenuCanal(Res.drawable.ic_temporizador, stringResource(Res.string.chat_ephemeral_menu)) { menu = false; est.ttl = true }
            // Traducción de los chats (docs/diseno-traduccion-chats.md §7.3): por canal.
            EntradaTraducirSiempre(Res.string.trad_siempre_canal) { menu = false }
            EntradaMenuCanal(Res.drawable.ic_escoba, stringResource(Res.string.chat_clear)) { menu = false; est.vaciando = true }
        }
    }
    if (est.renombrando) {
        DialogoTexto(
            titulo = stringResource(Res.string.canal_renombrar),
            explicacion = stringResource(Res.string.canal_renombrar_explicacion),
            inicial = sus.nombre,
            confirmar = stringResource(Res.string.chat_save),
            alCerrar = { est.renombrando = false },
            alConfirmar = { nombre ->
                enFondo { servicios.canales.renombrarLocal(sus.canalId, nombre) }
                est.renombrando = false
            },
        )
    }
    if (est.ttl) {
        DialogoTtlCanal(
            actual = sus.ephemeralTtl,
            alCerrar = { est.ttl = false },
            alElegir = { segundos ->
                enFondo { servicios.canales.setEphemeralTtl(sus.canalId, segundos) }
                est.ttl = false
            },
        )
    }
    if (est.vaciando) {
        DialogoConfirmar(
            titulo = stringResource(Res.string.chat_clear_title),
            texto = stringResource(Res.string.canal_vaciar_texto),
            confirmar = stringResource(Res.string.chat_clear_confirm),
            alCerrar = { est.vaciando = false },
            alConfirmar = { enFondo { servicios.canales.vaciarLecturas(sus.canalId) }; est.vaciando = false },
        )
    }
    if (est.borrando) {
        DialogoConfirmar(
            titulo = stringResource(Res.string.canal_borrar_suscripcion),
            texto = stringResource(Res.string.canal_borrar_suscripcion_texto),
            confirmar = stringResource(Res.string.canal_borrar_suscripcion),
            alCerrar = { est.borrando = false },
            alConfirmar = { enFondo { servicios.canales.borrarSuscripcion(sus.canalId) }; est.borrando = false },
        )
    }
}

/**
 * El perfil del canal (§19.8, O114, 16-11), con la forma del del contacto:
 * la foto grande (el dueño la cambia), el nombre con el lápiz (el del dueño
 * viaja; el de quien lee es «solo aquí»), «Canal propio» o «Suscrito» y la
 * descripción; Buscar y lo de cada uno ([botones]); los detalles que antes
 * eran un diálogo; «Este canal» y, en rojo, lo que no se deshace. En el PC,
 * panel a la derecha; en el teléfono, encima. Nada cambia en el cable.
 */
@Composable
private fun PerfilCanal(
    canalId: String,
    nombre: String,
    foto: ByteArray?,
    esPropio: Boolean,
    descripcion: String,
    detalles: List<String>,
    est: EstadoCanalPc,
    comunes: AccionesCanal,
    /** El dueño: tocar la foto la cambia si no hay ninguna que ver. */
    alFoto: (() -> Unit)?,
    modifier: Modifier,
    botones: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
    esteCanal: @Composable () -> Unit,
    rojo: @Composable () -> Unit,
) {
    val cerrar = { est.perfil = false }
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            BarraDelPerfil(cerrar)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                CabeceraConPortada(portada = null, reservarPortada = false) {
                    Box(
                        Modifier.clip(CircleShape)
                            .clickable(enabled = foto != null || alFoto != null) { if (foto != null) est.viendoFoto = true else alFoto?.invoke() }
                            .semantics { contentDescription = "avatar-perfil" },
                    ) {
                        Avatar(nombre = nombre, id = canalId, foto = foto, tamano = TAMANO_FOTO_PERFIL)
                    }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            nombre,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        IconButton(onClick = { est.renombrando = true }) {
                            IconoPc(
                                Res.drawable.ic_renombrar,
                                stringResource(if (esPropio) Res.string.canal_renombrar else Res.string.group_menu_rename),
                                tamano = 20.dp,
                            )
                        }
                    }
                    Text(
                        stringResource(if (esPropio) Res.string.perfil_canal_propio else Res.string.perfil_canal_suscrito),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (esPropio) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (descripcion.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(descripcion, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                    }
                }
                FilaBotonesPerfil {
                    BotonPerfil(Res.drawable.ic_buscar, stringResource(Res.string.buscar), Modifier.weight(1f)) { cerrar(); comunes.buscar() }
                    botones()
                }
                SeccionPerfil(stringResource(Res.string.perfil_detalles)) {
                    SelectionContainer {
                        Column(Modifier.padding(vertical = 6.dp)) {
                            detalles.forEach { linea ->
                                Text(linea, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                }
                SeccionPerfil(stringResource(Res.string.perfil_este_canal)) {
                    FilaPerfil(Res.drawable.ic_fondo, stringResource(Res.string.fondo_menu)) { comunes.fondo() }
                    FilaPerfil(Res.drawable.ic_texto, stringResource(Res.string.nota_menu)) { comunes.nota() }
                    esteCanal()
                }
                SeccionPerfil(null) { rojo() }
            }
        }
    }
}

/** El perfil de un canal propio: invitación y publicar; foto, recortar, etapa y enviar a un contacto; cortar y borrar. */
@Composable
private fun PerfilCanalPropio(
    canal: CanalPropioUi,
    est: EstadoCanalPc,
    comunes: AccionesCanal,
    modifier: Modifier,
    alInvitacion: () -> Unit,
    alPublicar: () -> Unit,
    alFoto: () -> Unit,
    alEnviarAContacto: () -> Unit,
) {
    PerfilCanal(
        canalId = canal.canalId,
        nombre = canal.nombre,
        foto = canal.foto,
        esPropio = true,
        descripcion = canal.descripcion,
        detalles = listOfNotNull(
            horaDe(canal.creadoEn)?.let { stringResource(Res.string.canal_detalles_creado, it) },
            stringResource(Res.string.canal_detalles_id, canal.canalId.take(16)),
            stringResource(Res.string.canal_detalles_publicaciones, canal.publicaciones.size),
            stringResource(Res.string.canal_detalles_sondeos, canal.sondeos),
            stringResource(Res.string.canal_detalles_servido, tamano(canal.bytesServidos)),
            stringResource(Res.string.canal_detalles_etapa, canal.etapa),
        ),
        est = est,
        comunes = comunes,
        alFoto = alFoto,
        modifier = modifier,
        botones = {
            BotonPerfil(Res.drawable.ic_invitacion, stringResource(Res.string.perfil_invitacion), Modifier.weight(1f)) { alInvitacion() }
            BotonPerfil(Res.drawable.ic_enviar, stringResource(Res.string.canal_publicar), Modifier.weight(1f)) { est.perfil = false; alPublicar() }
        },
        esteCanal = {
            FilaPerfil(Res.drawable.ic_galeria, stringResource(Res.string.canal_foto_menu)) { alFoto() }
            FilaPerfil(Res.drawable.ic_compartir, stringResource(Res.string.canal_enviar_contacto)) { alEnviarAContacto() }
            FilaPerfil(Res.drawable.ic_recortar, stringResource(Res.string.canal_recortar)) { est.recorte = true }
            FilaPerfil(Res.drawable.ic_temporizador, stringResource(Res.string.canal_etapa)) { est.etapa = true }
        },
        rojo = {
            val rojo = MaterialTheme.colorScheme.error
            FilaPerfil(Res.drawable.ic_candado, stringResource(Res.string.canal_corte), color = rojo) { est.corte = true }
            FilaPerfil(Res.drawable.ic_borrar, stringResource(Res.string.canal_borrar), color = rojo) { est.borrando = true }
        },
    )
}

/** El perfil de un canal suscrito: mensajes temporales; vaciar, denunciar y borrar la suscripción. */
@Composable
private fun PerfilCanalSuscrito(sus: SuscripcionUi, est: EstadoCanalPc, comunes: AccionesCanal, modifier: Modifier) {
    PerfilCanal(
        canalId = sus.canalId,
        nombre = sus.nombre,
        foto = sus.foto,
        esPropio = false,
        descripcion = sus.descripcion,
        detalles = listOfNotNull(
            horaDe(sus.creadoEn)?.let { stringResource(Res.string.canal_detalles_suscrito, it) },
            stringResource(Res.string.canal_detalles_id, sus.canalId.take(16)),
            stringResource(Res.string.canal_detalles_publicaciones, sus.posts.size),
            stringResource(Res.string.canal_detalles_recibido, tamano(sus.bytesRecibidos)),
        ),
        est = est,
        comunes = comunes,
        alFoto = null,
        modifier = modifier,
        botones = {},
        esteCanal = {
            FilaPerfil(Res.drawable.ic_temporizador, stringResource(Res.string.chat_ephemeral_menu), detalle = etiquetaTtl(sus.ephemeralTtl)) { est.ttl = true }
        },
        rojo = {
            val rojo = MaterialTheme.colorScheme.error
            FilaPerfil(Res.drawable.ic_escoba, stringResource(Res.string.chat_clear), color = rojo) { est.vaciando = true }
            FilaPerfil(Res.drawable.ic_aviso, stringResource(Res.string.denunciar), color = rojo) { est.denunciando = true }
            FilaPerfil(Res.drawable.ic_borrar, stringResource(Res.string.canal_borrar_suscripcion), color = rojo) { est.borrando = true }
        },
    )
}

/** Recortar la hemeroteca: cuantas publicaciones se conservan. */
@Composable
private fun DialogoRecortar(publicaciones: Int, alCerrar: () -> Unit, alConfirmar: (Int) -> Unit) {
    var conservar by remember { mutableStateOf("20") }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.canal_recortar)) },
        text = {
            Column {
                Text(
                    stringResource(Res.string.canal_recortar_explicacion),
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = conservar,
                    onValueChange = { conservar = it.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(Res.string.canal_recortar_conservar, conservar.toIntOrNull() ?: 0)) },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            val n = conservar.toIntOrNull() ?: 0
            TextButton(enabled = n in 1..publicaciones, onClick = { alConfirmar(n) }) {
                Text(stringResource(Res.string.canal_recortar))
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** El autoborrado de lo leido de un canal: los mismos cuatro plazos. */
@Composable
private fun DialogoTtlCanal(actual: Int?, alCerrar: () -> Unit, alElegir: (Int?) -> Unit) {
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.chat_ephemeral_menu)) },
        text = {
            Column {
                Text(stringResource(Res.string.ephemeral_explanation), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                listOf(
                    null to stringResource(Res.string.ephemeral_off),
                    3600 to stringResource(Res.string.ephemeral_1h),
                    86_400 to stringResource(Res.string.ephemeral_24h),
                    604_800 to stringResource(Res.string.ephemeral_7d),
                ).forEach { (segundos, etiqueta) ->
                    TextButton(onClick = { alElegir(segundos) }) {
                        Text(
                            etiqueta,
                            color = if (segundos == actual) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } },
    )
}
