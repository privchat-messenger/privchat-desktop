@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class, org.jetbrains.compose.resources.ExperimentalResourceApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package es.secureaudit.privchat.escritorio.app

import org.jetbrains.compose.resources.ExperimentalResourceApi
import es.secureaudit.privchat.escritorio.app.recursos.ic_pestanas
import es.secureaudit.privchat.escritorio.app.recursos.historias_cita
import es.secureaudit.privchat.escritorio.app.recursos.identity_me
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.pestana_menu
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.foundation.PointerMatcher
import androidx.compose.foundation.onClick
import es.secureaudit.privchat.escritorio.app.recursos.ic_salir
import es.secureaudit.privchat.escritorio.app.recursos.ic_borrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_escoba
import es.secureaudit.privchat.escritorio.app.recursos.ic_archivar
import es.secureaudit.privchat.escritorio.app.recursos.ic_temporizador
import es.secureaudit.privchat.escritorio.app.recursos.ic_verificar
import es.secureaudit.privchat.escritorio.app.recursos.ic_renombrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_silenciado
import es.secureaudit.privchat.escritorio.app.recursos.ic_fijado
import es.secureaudit.privchat.escritorio.app.recursos.group_leave_confirm
import es.secureaudit.privchat.escritorio.app.recursos.chat_delete_confirm
import es.secureaudit.privchat.escritorio.app.recursos.chat_delete_explanation
import es.secureaudit.privchat.escritorio.app.recursos.chat_delete_title
import es.secureaudit.privchat.escritorio.app.recursos.chat_clear_confirm
import es.secureaudit.privchat.escritorio.app.recursos.chat_clear_text
import es.secureaudit.privchat.escritorio.app.recursos.chat_clear_title
import es.secureaudit.privchat.escritorio.app.recursos.chat_save
import es.secureaudit.privchat.escritorio.app.recursos.chat_rename_explanation
import es.secureaudit.privchat.escritorio.app.recursos.chat_rename_title
import es.secureaudit.privchat.escritorio.app.recursos.group_menu_leave
import es.secureaudit.privchat.escritorio.app.recursos.chat_delete_contact
import es.secureaudit.privchat.escritorio.app.recursos.chat_clear
import es.secureaudit.privchat.escritorio.app.recursos.chat_ephemeral_menu
import es.secureaudit.privchat.escritorio.app.recursos.chat_rename
import es.secureaudit.privchat.escritorio.app.recursos.pestana_archivados
import es.secureaudit.privchat.escritorio.app.recursos.chat_verify_in_person
import es.secureaudit.privchat.escritorio.app.recursos.chat_desarchivar
import es.secureaudit.privchat.escritorio.app.recursos.chat_archivar
import es.secureaudit.privchat.escritorio.app.recursos.chat_desilenciar
import es.secureaudit.privchat.escritorio.app.recursos.chat_silenciar
import es.secureaudit.privchat.escritorio.app.recursos.chat_desfijar
import es.secureaudit.privchat.escritorio.app.recursos.chat_fijar
import es.secureaudit.p2pmsg.storage.SecureStorage
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.escritorio.Preferencias
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.notas_subtitulo_telefono
import es.secureaudit.privchat.escritorio.app.recursos.enlace_no_valido
import es.secureaudit.privchat.escritorio.app.recursos.*
import es.secureaudit.privchat.escritorio.app.recursos.app_nombre
import es.secureaudit.privchat.escritorio.app.recursos.aviso_contacto_nuevo
import es.secureaudit.privchat.escritorio.app.recursos.aviso_mencion
import es.secureaudit.privchat.escritorio.app.recursos.aviso_mensaje_nuevo
import es.secureaudit.privchat.escritorio.app.recursos.buzon_descartados
import es.secureaudit.privchat.escritorio.app.recursos.aviso_recordatorio
import es.secureaudit.privchat.escritorio.app.recursos.canales
import es.secureaudit.privchat.escritorio.app.recursos.contactos
import es.secureaudit.privchat.escritorio.app.recursos.elige_una_conversacion
import es.secureaudit.privchat.escritorio.app.recursos.grupos
import es.secureaudit.privchat.escritorio.app.recursos.ocultar_direccion
import es.secureaudit.privchat.escritorio.app.recursos.pestana_sin_leer
import es.secureaudit.privchat.escritorio.app.recursos.pestana_todo
import es.secureaudit.privchat.escritorio.app.recursos.pestana_miembros
import es.secureaudit.privchat.escritorio.app.recursos.puentes_titulo
import es.secureaudit.privchat.escritorio.app.recursos.sin_leer_muchos
import es.secureaudit.privchat.escritorio.app.recursos.tema_claro
import es.secureaudit.privchat.escritorio.app.recursos.ic_ajustes
import es.secureaudit.privchat.escritorio.app.recursos.ic_atras
import es.secureaudit.privchat.escritorio.app.recursos.volver
import androidx.compose.ui.text.font.FontWeight
import es.secureaudit.privchat.escritorio.app.recursos.ic_anadir_persona
import es.secureaudit.privchat.escritorio.app.recursos.ic_canal
import es.secureaudit.privchat.escritorio.app.recursos.ic_grupo
import es.secureaudit.privchat.escritorio.app.recursos.ic_identidad
import es.secureaudit.privchat.escritorio.app.recursos.ic_unirse
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_titulo
import es.secureaudit.privchat.escritorio.app.recursos.contacts_my_identity
import es.secureaudit.privchat.escritorio.app.recursos.tor_arrancando
import es.secureaudit.privchat.escritorio.app.recursos.tor_comprobando
import es.secureaudit.privchat.escritorio.app.recursos.tor_en_linea
import es.secureaudit.privchat.escritorio.app.recursos.tor_fallo
import es.secureaudit.privchat.escritorio.app.recursos.tor_parado
import es.secureaudit.privchat.escritorio.app.recursos.tor_sin_nativa
import es.secureaudit.privchat.escritorio.app.recursos.ver_direccion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.privchat.escritorio.app.recursos.ic_ojo
import es.secureaudit.privchat.escritorio.app.recursos.ic_ojo_tachado
import es.secureaudit.privchat.escritorio.app.recursos.chat_search
import es.secureaudit.privchat.escritorio.app.recursos.contacts_search
import es.secureaudit.privchat.escritorio.app.recursos.ic_cerrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_buscar
import androidx.compose.material3.OutlinedTextField
import es.secureaudit.privchat.escritorio.app.recursos.ic_crear
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.sp

/** Lo que hay abierto a la derecha. Un grupo y un contacto no son lo mismo. */
private sealed interface Abierto {
    data class Persona(val peerId: String) : Abierto
    data class Grupo(val groupId: String) : Abierto

    /** Un canal propio se publica; uno ajeno solo se lee. No son la misma pantalla. */
    data class CanalMio(val canalId: String) : Abierto
    data class CanalAjeno(val canalId: String) : Abierto
}

/** Donde se recuerda la pestana elegida (base cifrada), como en Android. */
private const val CLAVE_PESTANA_ACTIVA = "pestana_activa"

/** Las mismas pestanas que el telefono, y en el mismo orden. */
/** MIEMBROS (2.15, docs/diseno-grupos-200.md §8): conocidos por un grupo y sin conversacion privada. */
internal enum class Pestana { TODO, SIN_LEER, CONTACTOS, GRUPOS, CANALES, ARCHIVADOS, MIEMBROS }

/** Una fila de la lista, venga de donde venga: aqui todo se pinta igual. */
private data class Entrada(
    val clave: Abierto,
    val titulo: String,
    val debajo: String,
    val hora: String,
    val sinLeer: Int,
    val foto: ByteArray?,
    val id: String,
    val pestana: Pestana,
    /** Fijado, silenciado, archivado (local, como en Android). */
    val estado: SecureStorage.EstadoChat = SecureStorage.EstadoChat(),
    /** Las fichas junto al nombre (Verificado, Efímero…), como `ContactRow`/`GrupoRow` de Android. */
    val fichas: List<FichaFila> = emptyList(),
    /** Las que Android pone debajo del último mensaje (sin confirmar, identidad anterior…). */
    val fichasDebajo: List<FichaFila> = emptyList(),
    /** Contacto ya verificado: su menú no ofrece «Verificar» (Android `ContactRow`). */
    val verificado: Boolean = false,
    /** Mis notas: menú justo, sin renombrar, verificar, efímeros ni borrar (Android `propio`). */
    val notasPropias: Boolean = false,
    /** Grupo del que se puede salir (no soy admin y sigue activo); si no, «Borrar grupo» (Android `GrupoRow`). */
    val puedeSalir: Boolean = false,
    /** Un canal que está emitiendo un directo ahora: delante de la línea de debajo va el punto rojo, dibujado. */
    val enDirecto: Boolean = false,
    /**
     * O118 (16-11): la última actividad (epoch s del último mensaje o
     * publicación; sin nada, 0): la lista va de lo más reciente a lo más viejo.
     */
    val actividad: Double = 0.0,
    /** Una invitación a un grupo sin contestar: va arriba, bajo lo fijado (O118). */
    val porContestar: Boolean = false,
)

/**
 * O118 (16-11): el orden de la lista, como WhatsApp y Telegram. Primero lo
 * fijado; después las invitaciones a grupo sin contestar (no tienen mensajes
 * y, por fecha, se hundirían, cuando son justo lo que espera una respuesta);
 * y todo lo demás —contactos, grupos, canales y Mis notas, mezclados— por la
 * última actividad, lo más reciente arriba. Con la misma actividad, el orden
 * de antes (es estable).
 */
private fun ordenarLista(entradas: List<Entrada>): List<Entrada> =
    entradas.sortedWith(
        compareByDescending<Entrada> { it.estado.fijado }
            .thenByDescending { it.porContestar }
            .thenByDescending { it.actividad },
    )

/** Qué color lleva una ficha: los mismos papeles del esquema que usa Android. */
/** VERIFICADO es el verde fijo (O4); PRIMARIO sigue el color de la app. */
private enum class TonoFicha { PRIMARIO, VERIFICADO, ERROR, TERCIARIO, SECUNDARIO, APAGADO }

private data class FichaFila(val texto: String, val tono: TonoFicha)

/** Un mensaje o publicación encontrado al buscar en la lista (O115). */
private data class AciertoLista(
    val entrada: Entrada,
    val remitente: String,
    val fecha: Double,
    val texto: String,
    val msgId: String? = null,
    val seq: Int? = null,
)

/** El `Chip` de Android (ui/Components.kt): fondo del tono al 16 %, esquinas de 6, letra de 11 sp. */
@Composable
private fun FichaDeFila(f: FichaFila) {
    val tinte = when (f.tono) {
        TonoFicha.PRIMARIO -> MaterialTheme.colorScheme.primary
        TonoFicha.VERIFICADO -> colorVerificado
        TonoFicha.ERROR -> MaterialTheme.colorScheme.error
        TonoFicha.TERCIARIO -> MaterialTheme.colorScheme.tertiary
        TonoFicha.SECUNDARIO -> MaterialTheme.colorScheme.secondary
        TonoFicha.APAGADO -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(Modifier.background(tinte.copy(alpha = 0.16f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(f.texto, color = tinte, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/**
 * La ventana con el almacen abierto: estado de Tor arriba, la lista con sus
 * pestanas a la izquierda, conversacion a la derecha.
 *
 * Lo que se pinta sale **entero** del `StateFlow` del motor, igual que en la
 * app: la ventana no guarda una copia propia de la conversacion, asi que no
 * puede quedarse contando algo distinto de lo que hay en la base.
 */
@Composable
fun PantallaPrincipal(
    servicios: ServiciosEscritorio,
    hayNativa: Boolean,
    tema: Preferencias.Tema,
    alCambiarTema: (Preferencias.Tema) -> Unit,
    /** Se ha borrado la identidad entera: hay que volver a la pantalla de entrada. */
    alBorrarTodo: () -> Unit,
    /** (Telefono) La sesion se ha cerrado (PIN puesto o quitado): volver a la entrada sin borrar nada. */
    alCerrarSesion: () -> Unit = {},
    /** Solo pruebas del simulador (`--abrir`): abre la primera conversacion sola. */
    abrirPrimeroDePrueba: Boolean = false,
    /**
     * Solo capturas del simulador (`--pantalla=`, iosApp/capturas.sh): «chat»
     * abre la conversacion de [contactoDePrueba], «invitar» la invitacion,
     * «ajustes» los ajustes y «presentacion» la presentacion.
     */
    pantallaDePrueba: String? = null,
    contactoDePrueba: String? = null,
) {
    // «ajustes-privacidad@1500»: lo de detrás de la @ son píxeles que bajar al
    // abrir (capturas del simulador, que no tiene forma de desplazar desde
    // fuera; docs/diseno-apariencia.md §8). Sin @, nada cambia.
    val desplazarDePrueba = pantallaDePrueba?.substringAfter('@', "")?.toIntOrNull() ?: 0
    @Suppress("NAME_SHADOWING")
    val pantallaDePrueba = pantallaDePrueba?.substringBefore('@')
    // Traducido: `:nucleo` pone algun texto en español (ver [traducido]).
    val estadoMotor by servicios.engine.state.collectAsState()
    val estado = traducido(estadoMotor)
    // Al cambiar el reloj en Ajustes → Apariencia (24 h o a. m./p. m.) se rehacen
    // las horas ya pintadas, que viajan hechas en el estado del motor.
    val reloj = LocalApariencia.current.hora
    var relojPintado by remember { mutableStateOf(reloj) }
    LaunchedEffect(reloj) {
        if (reloj != relojPintado) {
            relojPintado = reloj
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { servicios.engine.refresh() } }
        }
    }
    val canalesEstado by servicios.canales.state.collectAsState()
    val tor by servicios.estadoTor.collectAsState()
    // O2: la versión nueva de una descarga directa, comprobada por Tor.
    ComprobadorVersionNuevaPc(servicios, tor)
    val versionNueva by es.secureaudit.privchat.escritorio.VersionNuevaPc.aviso.collectAsState()
    // En PrivChat Live la tarjeta es otra: descarga la imagen nueva por Tor.
    val live = servicios.actualizacionLive
    val estadoLive = live?.estado?.collectAsState()?.value?.takeIf { it != es.secureaudit.privchat.escritorio.ActualizacionLive.Estado.Nada }
    val torAlcanzable by servicios.torAlcanzable.collectAsState()
    var abierto by remember { mutableStateOf<Abierto?>(null) }
    // El chat que pide el botón «Chat» de la sala (SalasPc.kt): se abre aquí, como si se tocara en la lista.
    val chatPedido = ChatPedido.id
    LaunchedEffect(chatPedido) {
        val id = chatPedido ?: return@LaunchedEffect
        ChatPedido.id = null
        val ahora = servicios.engine.state.value
        val nuevo = when {
            ahora.grupo(id) != null -> Abierto.Grupo(id)
            ahora.contact(id) != null -> Abierto.Persona(id)
            else -> null
        } ?: return@LaunchedEffect
        // Se pide con el perfil abierto y ese chat ya está delante: se vuelve a componer, que es cuando recoge lo del perfil.
        if (nuevo == abierto && PerfilAlAbrir.chatId == id) {
            abierto = null
            androidx.compose.runtime.withFrameNanos { }
        }
        abierto = nuevo
    }
    var pestana by remember { mutableStateOf(Pestana.TODO) }
    var mostrandoInvitacion by remember { mutableStateOf(false) }
    /** «Compartir enlace» de Mi perfil: la invitación que, creada, sale como enlace. */
    var invitacionConEnlace by remember { mutableStateOf(false) }
    /** «Mi QR» o el enlace de Mi perfil: la invitación sin preguntar a quién (§19.1). */
    var invitacionDePerfil by remember { mutableStateOf(false) }
    var mostrandoIdentidad by remember { mutableStateOf(false) }
    var mostrandoAjustes by remember { mutableStateOf(false) }
    var anadiendo by remember { mutableStateOf(false) }
    // «Escanear su código QR» de la lista vacía: el mismo diálogo, con la cámara ya abierta.
    var escanearAlAnadir by remember { mutableStateOf(false) }
    /** Lo que trae un enlace de invitación, ya como la compacta pegable del QR (docs/diseno-enlace-invitacion.md §3.2). */
    var enlaceCompacta by remember { mutableStateOf<String?>(null) }
    var enlaceNoValido by remember { mutableStateOf(false) }
    val enlaceEntrante by EnlaceEntrante.url.collectAsState()
    LaunchedEffect(enlaceEntrante) {
        val url = enlaceEntrante ?: return@LaunchedEffect
        EnlaceEntrante.url.value = null
        val compacta = es.secureaudit.p2pmsg.protocol.Invitation.deEnlace(url)
        if (compacta == null) {
            enlaceNoValido = true
        } else {
            enlaceCompacta = compacta
            anadiendo = true
        }
    }
    val invitacionDePrueba by EnlaceEntrante.invitacionDePrueba.collectAsState()
    LaunchedEffect(invitacionDePrueba) {
        val inv = invitacionDePrueba ?: return@LaunchedEffect
        EnlaceEntrante.invitacionDePrueba.value = null
        enlaceCompacta = inv
        anadiendo = true
    }
    var creandoGrupo by remember { mutableStateOf(false) }
    var restaurandoDesdeVacia by remember { mutableStateOf(false) }
    var creandoCanal by remember { mutableStateOf(false) }
    var suscribiendose by remember { mutableStateOf(false) }
    var puentes by remember { mutableStateOf(false) }
    var mostrandoDonar by remember { mutableStateOf(false) }
    var mostrandoPresentacion by remember { mutableStateOf(false) }
    // «--pantalla lugar»: el visor de un lugar en la Puerta del Sol, para mirarlo en la ventana real.
    var lugarDePrueba by remember { mutableStateOf(false) }
    LaunchedEffect(pantallaDePrueba) { if (pantallaDePrueba?.startsWith("lugar") == true) { delay(3_000); lugarDePrueba = true } }
    // Historias (2.9.0, docs/diseno-reels.md §10): el autor cuyo dialogo esta
    // abierto, y el clip al que se va a responder en privado (abre su chat
    // con la cita ya puesta).
    var historiasDe by remember { mutableStateOf<es.secureaudit.privchat.chat.HistoriasAutorUi?>(null) }
    var respuestaAHistoria by remember { mutableStateOf<es.secureaudit.privchat.chat.MessageUi?>(null) }
    val etiquetaHistoria = stringResource(Res.string.historias_cita)
    // Publicar (solo donde hay camara que grabe: el iPhone): la grabadora con
    // los limites de una historia, el clip a la espera del dialogo, y las mias.
    var grabandoHistoria by remember { mutableStateOf(false) }
    var historiaGrabada by remember { mutableStateOf<ByteArray?>(null) }
    var mostrandoMisHistorias by remember { mutableStateOf(false) }
    var filaHistorias by remember { mutableStateOf(runCatching { servicios.engine.reelsFilaVisible() }.getOrDefault(false)) }
    var avisoHistoria by remember { mutableStateOf<String?>(null) }
    val ambito = rememberCoroutineScope()
    // Pestanas personalizadas (docs/diseno-pestanas.md): locales, en la base
    // cifrada, como en Android. `pestanaPersonal` manda sobre `pestana` cuando
    // no es null. La elegida se recuerda entre aperturas, en los ajustes.
    var versionPestanas by remember { mutableStateOf(0) }
    var pestanaPersonal by remember { mutableStateOf<String?>(null) }
    // Leídas fuera del hilo de la interfaz (2.24.0, diagnóstico §3.4.5): el
    // primer fotograma no espera a la base; hasta que llegan, las de antes.
    val pestanasLeidas by produceState(
        emptyList<SecureStorage.Pestana>() to emptyMap<String, Set<String>>(),
        versionPestanas,
    ) {
        value = withContext(Dispatchers.IO) {
            val lista = runCatching { servicios.ajustes.listPestanas() }.getOrDefault(emptyList())
            lista to lista.associate { it.id to runCatching { servicios.ajustes.chatsDePestana(it.id) }.getOrDefault(emptySet()) }
        }
    }
    val personalizadas = pestanasLeidas.first
    val chatsPorPestana = pestanasLeidas.second
    var pestanaNueva by remember { mutableStateOf(false) }
    var pestanaEditando by remember { mutableStateOf<SecureStorage.Pestana?>(null) }
    LaunchedEffect(Unit) {
        val guardada = withContext(Dispatchers.IO) { runCatching { servicios.ajustes.getSetting(CLAVE_PESTANA_ACTIVA) }.getOrNull() } ?: return@LaunchedEffect
        if (guardada.startsWith("p:")) pestanaPersonal = guardada.removePrefix("p:")
        else Pestana.entries.firstOrNull { it.name == guardada }?.let { pestana = it }
    }
    fun elegirPestana(fija: Pestana?, personal: String?) {
        if (fija != null) pestana = fija
        pestanaPersonal = personal
        val valor = if (personal != null) "p:$personal" else (fija ?: pestana).name
        ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.ajustes.setSetting(CLAVE_PESTANA_ACTIVA, valor) } } }
    }

    // Los avisos del motor, enganchados una vez. Los textos van traducidos
    // desde aqui: en `Avisos` no hay recursos, y ninguna cadena de interfaz
    // puede vivir en el codigo.
    val textosAviso = TextosAviso(
        titulo = stringResource(Res.string.app_nombre),
        mensajeNuevo = stringResource(Res.string.aviso_mensaje_nuevo),
        mencion = stringResource(Res.string.aviso_mencion),
        recordatorio = stringResource(Res.string.aviso_recordatorio),
        contactoNuevo = stringResource(Res.string.aviso_contacto_nuevo),
        recordatorioGenerico = stringResource(Res.string.aviso_recordatorio_generico),
    )
    LaunchedEffect(Unit) {
        // En las capturas del simulador no se conectan los avisos: iOS pediria
        // el permiso y el dialogo del sistema saldria encima de la captura.
        if (pantallaDePrueba != null) return@LaunchedEffect
        val sonido = runCatching { Res.readBytes("files/aviso_dentro.wav") }.getOrNull()
        Avisos.conectar(servicios, textosAviso, sonido)
        vigilarRedMedida(servicios)
    }
    // 2.21.0: el aviso de lo que el Buzón descartó por falta de espacio entra
    // como mensaje en su chat (docs/diseno-purga-buzon-y-reintentos-malla.md
    // §1.5); el texto, traducido desde aquí, con los dos números por rellenar.
    val plantillaDescartados = stringResource(Res.string.buzon_descartados, "\uFFF0", "\uFFF1")
    LaunchedEffect(plantillaDescartados) {
        servicios.buzon.textoDescartados = { n, m ->
            plantillaDescartados.replace("\uFFF0", n.toString()).replace("\uFFF1", m.toString())
        }
    }

    // Abrir un canal lo marca leido, igual que una conversacion.
    LaunchedEffect(abierto, canalesEstado) {
        val id = (abierto as? Abierto.CanalAjeno)?.canalId ?: return@LaunchedEffect
        withContext(Dispatchers.IO) { runCatching { servicios.canales.marcarLeido(id) } }
    }

    var versionEstados by remember { mutableStateOf(0) }
    // Antes se leía de la base en la composición con CADA estado nuevo del
    // motor (cada relleno, cada ACK): ahora en E/S, y se pinta con el último.
    val estadosChat by produceState(emptyMap<String, SecureStorage.EstadoChat>(), estadoMotor, canalesEstado, versionEstados) {
        value = withContext(Dispatchers.IO) { runCatching { servicios.ajustes.estadoDeChats() }.getOrDefault(emptyMap()) }
    }
    fun estadoDe(id: String) = estadosChat[id] ?: SecureStorage.EstadoChat()
    // El borrador manda sobre el último mensaje, como en Android: si dejaste
    // algo a medio escribir, eso es lo que quieres ver desde la lista. Primero
    // el de memoria (se pone en cada tecla, BorradoresPc.kt) y si no, el de la base.
    val enMemoria by servicios.estadoChats.state.collectAsState()
    fun borradorDe(id: String) = enMemoria[id]?.borrador ?: estadoDe(id).borrador
    // Los textos de la vista previa de Android (`ContactRow`, `GrupoRow`, `CanalRow`).
    val txtSinMensajes = stringResource(Res.string.contacts_no_messages)
    val txtCanalVacioPropio = stringResource(Res.string.canal_vacio_propio)
    val txtCanalVacioSuscrito = stringResource(Res.string.canal_vacio_suscrito)
    // Si lo último de un canal es un directo, la fila lo dice (sin esto diría que el canal está vacío).
    // Mientras se emite, eso (el mismo texto que la línea de un directo de grupo), aunque después se haya publicado
    // otra cosa. Deja de estar en directo con su registro de fin o, antes de que el sondeo lo traiga, cuando su onion
    // dice que ha terminado (DirectosCanal.terminados). El punto rojo va DIBUJADO delante (Entrada.enDirecto), no como
    // emoji en el texto: en el iPhone ese emoji sale como un recuadro (igual que en la tarjeta del directo).
    val txtDirectoTerminado = stringResource(Res.string.directo_canal_tarjeta_terminado)
    val directosTerminados by servicios.directosCanal.terminados.collectAsState()
    fun enDirecto(posts: List<es.secureaudit.privchat.chat.PostUi>): Boolean =
        es.secureaudit.privchat.chat.DirectosCanal.enVivoEnMuro(posts, es.secureaudit.p2pmsg.comun.ahoraMs(), directosTerminados) != null
    fun textoDeLista(posts: List<es.secureaudit.privchat.chat.PostUi>): String? {
        if (enDirecto(posts)) return es.secureaudit.privchat.chat.TextosMotor.texto(es.secureaudit.privchat.chat.TextosMotor.Clave.PREVIA_DIRECTO)
        val p = posts.lastOrNull() ?: return null
        es.secureaudit.privchat.chat.DirectosCanal.registroDe(p) ?: return p.texto
        return txtDirectoTerminado
    }
    // Los textos de las fichas de la lista (fase 2 de docs/diseno-apariencia.md).
    val txtVerificado = stringResource(Res.string.chip_verified)
    val txtBloqueado = stringResource(Res.string.chip_bloqueado)
    val txtEfimero = stringResource(Res.string.chip_ephemeral)
    val txtSinConfirmar = stringResource(Res.string.chip_unconfirmed)
    val txtIdentidadAnterior = stringResource(Res.string.chip_identidad_anterior)
    val txtPidiendoClaves = stringResource(Res.string.chip_pendiente_claves)
    val txtClavesRechazadas = stringResource(Res.string.chip_pendiente_rechazada)
    val txtInvitado = stringResource(Res.string.group_invited_chip)
    val txtSalido = stringResource(Res.string.group_left_chip)
    val txtAdmin = stringResource(Res.string.group_admin_chip)
    val txtCanalPropio = stringResource(Res.string.canal_chip_propio)
    val sinOrdenar = buildList {
        for (c in estado.contacts) {
            val ultimo = estado.messages(c.peerId).lastOrNull()
            // 2.15 (§8): un miembro de grupo con el que no hay conversacion ni
            // nombre puesto por mi vive en su pestaña, no entre los contactos.
            val suelto = c.viaGrupo != null && c.lastMessage == null && c.unread == 0 && c.nombreAutomatico
            val borrador = borradorDe(c.peerId)
            add(
                Entrada(
                    clave = Abierto.Persona(c.peerId),
                    titulo = c.name,
                    debajo = if (borrador.isNotEmpty()) stringResource(Res.string.lista_borrador, borrador)
                    else c.lastMessage ?: txtSinMensajes,
                    verificado = c.verified,
                    hora = ultimo?.time.orEmpty(),
                    sinLeer = c.unread,
                    foto = c.foto,
                    id = c.peerId,
                    pestana = if (suelto) Pestana.MIEMBROS else Pestana.CONTACTOS,
                    estado = estadoDe(c.peerId),
                    actividad = ultimo?.createdAt ?: 0.0,
                    fichas = buildList {
                        if (c.verified) add(FichaFila(txtVerificado, TonoFicha.VERIFICADO))
                        if (c.bloqueado) add(FichaFila(txtBloqueado, TonoFicha.ERROR))
                        if (c.pendientes > 0) add(FichaFila(stringResource(Res.string.chip_pendientes, c.pendientes), TonoFicha.TERCIARIO))
                        if (c.ephemeralTtl != null) add(FichaFila(txtEfimero, TonoFicha.SECUNDARIO))
                    },
                    fichasDebajo = buildList {
                        if (c.pending && !c.bloqueado) add(FichaFila(txtSinConfirmar, TonoFicha.ERROR))
                        when {
                            c.caducado -> add(FichaFila(txtIdentidadAnterior, TonoFicha.APAGADO))
                            c.pendienteClaves -> add(
                                if (c.pendienteRechazada) FichaFila(txtClavesRechazadas, TonoFicha.ERROR)
                                else FichaFila(txtPidiendoClaves, TonoFicha.SECUNDARIO),
                            )
                        }
                    },
                ),
            )
        }
        for (g in estado.grupos) {
            val borrador = borradorDe(g.groupId)
            val ultimoGrupo = estado.messages(g.groupId).lastOrNull()
            add(
                Entrada(
                    clave = Abierto.Grupo(g.groupId),
                    titulo = g.nombre,
                    // Sin mensajes, cuántos son (también invitado: es lo que decide si entrar).
                    debajo = if (borrador.isNotEmpty()) stringResource(Res.string.lista_borrador, borrador)
                    else g.lastMessage ?: stringResource(Res.string.group_members_count, g.miembrosActivos),
                    puedeSalir = !g.soyAdmin && g.estado == "activo",
                    hora = "",
                    sinLeer = g.unread,
                    foto = g.foto,
                    id = g.groupId,
                    pestana = Pestana.GRUPOS,
                    estado = estadoDe(g.groupId),
                    actividad = ultimoGrupo?.createdAt ?: 0.0,
                    porContestar = g.pendienteAceptar,
                    fichas = buildList {
                        when {
                            g.pendienteAceptar -> add(FichaFila(txtInvitado, TonoFicha.TERCIARIO))
                            g.estado == "salido" -> add(FichaFila(txtSalido, TonoFicha.ERROR))
                            g.soyAdmin -> add(FichaFila(txtAdmin, TonoFicha.PRIMARIO))
                        }
                        if (g.ephemeralTtl != null) add(FichaFila(txtEfimero, TonoFicha.SECUNDARIO))
                        if (g.pendientes > 0) add(FichaFila(stringResource(Res.string.chip_pendientes, g.pendientes), TonoFicha.TERCIARIO))
                        // Me mencionan y no lo he leído (1.19.0 en Android).
                        if (g.mencionesSinLeer > 0) add(FichaFila("@", TonoFicha.PRIMARIO))
                    },
                ),
            )
        }
        for (c in canalesEstado.propios) {
            val borrador = borradorDe(c.canalId)
            add(
                Entrada(
                    clave = Abierto.CanalMio(c.canalId),
                    titulo = c.nombre,
                    // Lo último publicado, si no la descripción, y si tampoco, el texto de canal vacío.
                    debajo = if (borrador.isNotEmpty()) stringResource(Res.string.lista_borrador, borrador)
                    else (textoDeLista(DirectoCanalDePrueba.enLista(c.canalId, c.publicaciones)) ?: c.descripcion).ifBlank { txtCanalVacioPropio },
                    hora = "",
                    sinLeer = 0,
                    foto = c.foto,
                    id = c.canalId,
                    pestana = Pestana.CANALES,
                    estado = estadoDe(c.canalId),
                    actividad = c.publicaciones.lastOrNull()?.fechaSegundos ?: c.creadoEn,
                    enDirecto = borrador.isEmpty() && enDirecto(DirectoCanalDePrueba.enLista(c.canalId, c.publicaciones)),
                    fichas = listOf(FichaFila(txtCanalPropio, TonoFicha.PRIMARIO)),
                ),
            )
        }
        for (c in canalesEstado.suscritos) {
            val borrador = borradorDe(c.canalId)
            add(
                Entrada(
                    clave = Abierto.CanalAjeno(c.canalId),
                    titulo = c.nombre,
                    debajo = if (borrador.isNotEmpty()) stringResource(Res.string.lista_borrador, borrador)
                    else (textoDeLista(DirectoCanalDePrueba.enLista(c.canalId, c.posts)) ?: c.descripcion).ifBlank { txtCanalVacioSuscrito },
                    hora = "",
                    sinLeer = c.unread,
                    foto = c.foto,
                    id = c.canalId,
                    pestana = Pestana.CANALES,
                    estado = estadoDe(c.canalId),
                    actividad = c.posts.lastOrNull()?.fechaSegundos ?: c.creadoEn,
                    enDirecto = borrador.isEmpty() && enDirecto(DirectoCanalDePrueba.enLista(c.canalId, c.posts)),
                ),
            )
        }
    }
    // Fijados arriba, como en Android, y lo demás por la última actividad
    // (O118); lo archivado solo sale en su pestana.
    val entradas = ordenarLista(sinOrdenar)
    val hayArchivados = entradas.any { it.estado.archivado }
    val hayMiembros = entradas.any { it.pestana == Pestana.MIEMBROS }
    val personalActiva = pestanaPersonal?.takeIf { id -> personalizadas.any { it.id == id } }
    // Mis notas (docs/diseno-chat-propio.md): la fila fija de arriba en «Todo»
    // y en «Contactos», como en Android. Debajo, lo proximo de hoy o de mañana
    // si lo hay (docs/diseno-calendario-notas.md §8.2), y si no la ultima nota.
    val tituloNotas = stringResource(Res.string.notas_titulo)
    val notasUi = estado.notas?.copy(name = tituloNotas)
    val proximoDeNotas = notasUi?.let { n ->
        val ahora = es.secureaudit.p2pmsg.comun.ahoraMs() / 1000
        val notas = estado.messages(n.peerId).filter { it.agenda != null }
            .map { es.secureaudit.privchat.agenda.VistaAgenda.Nota(it.id, it.preview(), it.agenda) }
        es.secureaudit.privchat.agenda.VistaAgenda.proximo(notas, ahora, es.secureaudit.privchat.agenda.ZonasDelSistema)
    }
    val debajoDeNotas = proximoDeNotas?.let { f ->
        val dia = stringResource(
            if (f.seccion == es.secureaudit.privchat.agenda.VistaAgenda.Seccion.HOY) Res.string.fecha_hoy else Res.string.agenda_manana,
        )
        val hora = if (f.entrada?.diaEntero == true) "" else " " + FormatoAgenda.hora(f.momento?.minutos ?: 0)
        "$dia$hora · ${f.texto}"
    } ?: notasUi?.lastMessage.orEmpty()
    // Como Android (`ContactRow` con `propio`): el borrador primero, y sin nada, el subtítulo de Mis notas.
    val borradorNotas = notasUi?.let { borradorDe(it.peerId) }.orEmpty()
    val debajoFilaNotas = if (borradorNotas.isNotEmpty()) stringResource(Res.string.lista_borrador, borradorNotas)
    else debajoDeNotas.ifBlank { stringResource(if (enTelefono) Res.string.notas_subtitulo_telefono else Res.string.notas_subtitulo) }
    fun filaNotas(n: es.secureaudit.privchat.chat.ContactUi) = Entrada(
        clave = Abierto.Persona(n.peerId),
        titulo = tituloNotas,
        debajo = debajoFilaNotas,
        hora = "",
        sinLeer = 0,
        foto = n.foto,
        id = n.peerId,
        pestana = Pestana.CONTACTOS,
        estado = estadoDe(n.peerId),
        notasPropias = true,
        actividad = estado.messages(n.peerId).lastOrNull()?.createdAt ?: 0.0,
    )
    // O118: en «Todo», Mis notas va mezclada con lo demás por su última
    // actividad (fijada, arriba); en «Contactos», la fila fija de arriba, como Android.
    val entradaNotas = notasUi?.takeIf { personalActiva == null && pestana == Pestana.CONTACTOS }?.let { filaNotas(it) }
    val notasEnTodo = notasUi?.takeIf { personalActiva == null && pestana == Pestana.TODO }?.let { filaNotas(it) }
    val visibles = listOfNotNull(entradaNotas) + when {
        personalActiva != null -> {
            val dentro = chatsPorPestana[personalActiva].orEmpty()
            entradas.filter { it.id in dentro && !it.estado.archivado }
        }
        pestana == Pestana.TODO -> ordenarLista(listOfNotNull(notasEnTodo) + entradas.filterNot { it.estado.archivado || it.pestana == Pestana.MIEMBROS })
        pestana == Pestana.SIN_LEER -> entradas.filter { it.sinLeer > 0 && !it.estado.archivado }
        pestana == Pestana.ARCHIVADOS -> entradas.filter { it.estado.archivado }
        else -> entradas.filter { it.pestana == pestana && !it.estado.archivado }
    }
    // Una pestaña que no es «Todo» y no tiene nada (Mis notas no cuenta, como en Android).
    val pestanaVacia = (personalActiva != null || pestana != Pestana.TODO) && visibles.none { it !== entradaNotas && !it.notasPropias }
    // Buscar en la lista (09-11-2026, como el «Buscar en tus chats» de Android):
    // por el nombre o por el texto de los mensajes y publicaciones, en todo lo
    // que hay (también lo archivado), y todo local: recorre lo ya descifrado.
    // Si coincide un mensaje, debajo sale ese trozo, para saber por qué salió.
    // §19.9 (O115, 16-11): la píldora del chat y, sin mayúsculas ni tildes,
    // arriba los chats cuyo nombre casa y debajo «Mensajes» con cada mensaje o
    // publicación que lleva la palabra; tocar uno abre el chat en ese mensaje.
    var buscandoLista by remember { mutableStateOf(false) }
    var consultaLista by remember { mutableStateOf("") }
    val consulta = consultaLista.trim()
    val consultaNorm = remember(consulta) { normalizarBusqueda(consulta) }
    val buscandoAlgo = buscandoLista && consultaNorm.isNotEmpty()
    val todasParaBuscar = listOfNotNull(notasUi?.let { filaNotas(it) }) + entradas
    val mostradas = if (!buscandoAlgo) visibles else ordenarLista(todasParaBuscar.filter { normalizarBusqueda(it.titulo).contains(consultaNorm) })
    val txtTu = stringResource(Res.string.group_you)
    val aciertos = remember(consultaNorm, buscandoAlgo, estado, canalesEstado, todasParaBuscar) {
        if (!buscandoAlgo) emptyList() else buildList {
            for (e in todasParaBuscar) when (e.clave) {
                is Abierto.Persona, is Abierto.Grupo -> for (m in estado.messages(e.id)) {
                    if (!coincideBusqueda(m, consultaNorm)) continue
                    val quien = if (m.outgoing) txtTu else m.remitenteNombre ?: e.titulo
                    add(AciertoLista(e, quien, m.createdAt, textoDelAcierto(m, consultaNorm), msgId = m.id))
                }
                is Abierto.CanalMio -> canalesEstado.propio(e.id)?.publicaciones.orEmpty().forEach { p ->
                    if (normalizarBusqueda(p.texto).contains(consultaNorm)) add(AciertoLista(e, txtTu, p.fechaSegundos, p.texto, seq = p.seq))
                }
                is Abierto.CanalAjeno -> canalesEstado.suscrito(e.id)?.posts.orEmpty().forEach { p ->
                    if (normalizarBusqueda(p.texto).contains(consultaNorm)) add(AciertoLista(e, e.titulo, p.fechaSegundos, p.texto, seq = p.seq))
                }
            }
        }.sortedByDescending { it.fecha }.take(TOPE_ACIERTOS)
    }
    /** El chat abierto desde un resultado: con la búsqueda puesta y en ese mensaje. */
    var desdeBusqueda by remember { mutableStateOf<Pair<String, BusquedaInicial>?>(null) }
    var vecesBusqueda by remember { mutableStateOf(0) }
    fun abrirAcierto(a: AciertoLista) {
        vecesBusqueda++
        desdeBusqueda = a.entrada.id to BusquedaInicial(consulta, a.msgId, a.seq, vecesBusqueda)
        abierto = a.entrada.clave
    }
    fun busquedaPara(id: String): BusquedaInicial? = desdeBusqueda?.takeIf { it.first == id }?.second
    fun cerrarBusqueda() {
        buscandoLista = false
        consultaLista = ""
    }
    // La accion pedida desde el menu de una fila (pulsacion larga o boton derecho).
    var accionFila by remember { mutableStateOf<Pair<Entrada, String>?>(null) }
    fun cambiarEstado(id: String, cambio: (SecureStorage.EstadoChat) -> SecureStorage.EstadoChat) {
        ambito.launch {
            withContext(Dispatchers.IO) { runCatching { servicios.ajustes.setEstadoChat(id, cambio) } }
            versionEstados++
        }
    }

    val tituloAbierto = (entradas + listOfNotNull(entradaNotas, notasEnTodo)).firstOrNull { it.clave == abierto }?.titulo
    LaunchedEffect(entradas.size, pantallaDePrueba) {
        if (abrirPrimeroDePrueba && abierto == null && entradas.isNotEmpty()) abierto = entradas.first().clave
        // «chat-en-persona»: el chat y, encima, «Hablar en persona» (capturas, revisión 13-11).
        // «abrir:<nombre>»: el chat, grupo o canal con ese nombre (capturas de las tiendas, 23-11).
        // «tienda-grupo», «tienda-susc», «tienda-canal»: lo mismo con el nombre en el
        // idioma de la demostración (el iPhone; la @ no vale aquí: separa el desplazamiento).
        val abrirTitulo = pantallaDePrueba?.takeIf { it.startsWith("abrir:") }?.removePrefix("abrir:")
            ?: pantallaDePrueba?.takeIf { it.startsWith("tienda-") }?.let { tituloTienda(it.removePrefix("tienda-")) }
        // «directo-<cuál>» (fase 5 de las llamadas en grupo): el canal de la demostración con un directo de mentira encima.
        val directoDePrueba = pantallaDePrueba?.takeIf { it.startsWith("directo-") }?.removePrefix("directo-")
        DirectoCanalDePrueba.cual = directoDePrueba
        if (directoDePrueba != null) {
            val (mio, ajeno) = withContext(Dispatchers.IO) { canalesDeDemoParaElDirecto(servicios) }
            // «directo-lista»: la lista de chats sin abrir nada, con el canal que se sigue emitiendo (su fila lo dice).
            if (directoDePrueba == "lista") {
                DirectoCanalDePrueba.canal = ajeno
                abierto = null
                return@LaunchedEffect
            }
            val esMio = directoDePrueba in setOf("emisor", "emitir", "videoemisor", "videoemitir", "videoemisorapagado")
            DirectoCanalDePrueba.canal = if (esMio) mio else ajeno
            abierto = if (esMio) mio?.let { Abierto.CanalMio(it) } else ajeno?.let { Abierto.CanalAjeno(it) }
            return@LaunchedEffect
        }
        // «canal-seguido» y «canal-actualizando» (O291): el canal que se sigue; en la segunda, con un sondeo en
        // marcha, que es cuando «Actualizar» se apaga.
        SondeoDePrueba.canal = null
        if (pantallaDePrueba == "canal-seguido" || pantallaDePrueba == "canal-actualizando") {
            val (_, ajeno) = withContext(Dispatchers.IO) { canalesDeDemoParaElDirecto(servicios) }
            if (pantallaDePrueba == "canal-actualizando") SondeoDePrueba.canal = ajeno
            abierto = ajeno?.let { Abierto.CanalAjeno(it) }
            return@LaunchedEffect
        }
        val esChat = pantallaDePrueba == "chat" || pantallaDePrueba?.startsWith("chat-") == true || abrirTitulo != null
        if (esChat) PuertaDePrueba.dialogoDelChat = pantallaDePrueba?.removePrefix("chat-")?.takeIf { it != "chat" && abrirTitulo == null }
        if (!esChat) abierto = null
        if (esChat && abierto == null) {
            (entradas.firstOrNull { it.titulo == (abrirTitulo ?: contactoDePrueba) } ?: entradas.firstOrNull())?.let { abierto = it.clave }
        }
    }
    // El video que pide Apple (revision 2.1): un solo arranque que recorre la
    // app solo, porque en el simulador no hay quien toque la pantalla.
    LaunchedEffect(pantallaDePrueba, entradas.size) {
        if (pantallaDePrueba != "tour" || entradas.isEmpty()) return@LaunchedEffect
        delay(5_000)
        abierto = (entradas.firstOrNull { it.titulo == contactoDePrueba } ?: entradas.first()).clave
        delay(8_000)
        abierto = null
        delay(2_500)
        mostrandoIdentidad = true
        delay(6_000)
        mostrandoIdentidad = false
        delay(1_500)
        mostrandoAjustes = true
        delay(8_000)
        mostrandoAjustes = false
        delay(1_500)
        mostrandoPresentacion = true
        delay(7_000)
        mostrandoPresentacion = false
    }
    LaunchedEffect(pantallaDePrueba) {
        // Capturas: entre una pantalla y la siguiente se cierra lo abierto, o la
        // siguiente («ajustes-almacenamiento» tras «ajustes-apariencia») sale igual.
        if (pantallaDePrueba == null && ModoCapturas.activo) {
            mostrandoAjustes = false; mostrandoIdentidad = false; mostrandoInvitacion = false
        }
        when (pantallaDePrueba) {
            "invitar" -> mostrandoInvitacion = true
            "identidad" -> mostrandoIdentidad = true
            "ajustes" -> mostrandoAjustes = true
            "presentacion" -> mostrandoPresentacion = true
            "donar" -> mostrandoDonar = true
            // «ajustes-mapas», «ajustes-seguridad»…: Ajustes abierto en ese grupo (capturas y pruebas).
            else -> if (pantallaDePrueba?.startsWith("ajustes-") == true) mostrandoAjustes = true
        }
    }
    // La conversacion trae su propia barra (CabeceraChat con «Volver»), como en
    // Android; canales e invitaciones a grupo usan la barra generica.
    val barraPropia = when (val cual = abierto) {
        is Abierto.Persona -> true
        is Abierto.Grupo -> estado.grupo(cual.groupId)?.estado != "invitado"
        // El canal trae su barra de chat como Android (avatar, subtítulo, «⋮»; O53).
        is Abierto.CanalMio, is Abierto.CanalAjeno -> true
        else -> false
    }
    // La misma bienvenida en el teléfono (en la lista) y en el PC (en el
    // panel): cada botón abre lo que ya abría el menú «Nuevo».
    val bienvenida: @Composable () -> Unit = {
        BienvenidaVacia(
            alEscanear = { escanearAlAnadir = true; anadiendo = true },
            alPegar = { escanearAlAnadir = false; anadiendo = true },
            alEnlace = { mostrandoInvitacion = true },
            alCrearCanal = { creandoCanal = true },
            alUnirseCanal = { suscribiendose = true },
            // Restaurar pide un perfil vacío (`restaurarEnLimpio`): este, recién
            // creado y sin nadie, se borra primero (con confirmación) y se vuelve
            // a la entrada, que es donde está «Restaurar de una copia o de una mudanza».
            alRestaurar = { restaurandoDesdeVacia = true },
        )
    }
    val lista: @Composable (Boolean) -> Unit = { enTelefono ->
        if (!enTelefono) {
            // «Nuevo…» y la lupa en la misma línea. La búsqueda no gasta sitio
            // mientras no se usa: al pulsar la lupa, el campo ocupa esta línea
            // y al cerrarlo vuelve «Nuevo…» (como la barra del teléfono).
            if (buscandoLista) {
                PildoraBuscar(
                    consulta = consultaLista,
                    alCambiar = { consultaLista = it },
                    alCerrar = { cerrarBusqueda() },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        MenuNuevo(
                            onAnadir = { anadiendo = true },
                            onGrupo = { creandoGrupo = true },
                            hayContactos = estado.contacts.isNotEmpty(),
                            onCanal = { creandoCanal = true },
                            onSeguirCanal = { suscribiendose = true },
                        )
                    }
                    if (entradas.isNotEmpty()) {
                        IconButton(onClick = { buscandoLista = true }, modifier = Modifier.padding(end = 8.dp)) {
                            IconoPc(Res.drawable.ic_buscar, stringResource(Res.string.contacts_search))
                        }
                    }
                }
            }
        }
        Pestanas(
            actual = if (personalActiva == null) pestana else null,
            hayArchivados = hayArchivados,
            hayMiembros = hayMiembros,
            personalizadas = personalizadas,
            personalActiva = personalActiva,
            alElegir = { elegirPestana(it, null) },
            alElegirPersonal = { elegirPestana(null, it) },
            alNueva = { pestanaNueva = true },
            alEditar = { pestanaEditando = it },
        )
        // Historias (2.9.0): la fila de circulos, solo cuando alguien tiene alguna viva.
        FilaHistorias(
            estado.historias,
            alAbrir = { historiasDe = it },
            misHistorias = HistoriasProvisionalesPc.conLasMias(estado.misHistorias),
            miPeerId = servicios.engine.peerId,
            miNombre = stringResource(Res.string.identity_me),
            miFoto = runCatching { servicios.engine.miFoto() }.getOrNull(),
            filaVisible = filaHistorias,
            alPublicar = { grabandoHistoria = true },
            alVerMias = { mostrandoMisHistorias = true },
        )
        Divider()
        // Restaurado de una copia y sin conversaciones: la tarjeta tambien aqui.
        if (entradas.isEmpty()) estado.restauracion?.let { r -> TarjetaRestauracionPc(r) { servicios.engine.cerrarTarjetaRestauracion() } }
        // La versión nueva también sin conversaciones, como Android: quien acaba
        // de instalar la descarga directa es justo quien más tarde se enteraría.
        if (entradas.isEmpty()) {
            if (live != null) estadoLive?.let { TarjetaActualizacionLive(live, it) }
            else versionNueva?.let { TarjetaVersionNuevaPc(servicios, it) }
        }
        if (entradas.isEmpty()) {
            // La lista vacía (2.22.1): en el teléfono ocupa la lista; en el PC
            // va en el panel de la derecha, que es donde hay sitio, y la
            // columna se queda solo con «Nuevo…» y las pestañas.
            if (enTelefono) bienvenida()
        } else if (buscandoAlgo && mostradas.isEmpty() && aciertos.isEmpty()) {
            // Buscando y sin nada que coincida, como Android.
            TextoListaVacia(stringResource(Res.string.contacts_search_none))
        } else if (!buscandoAlgo && pestanaVacia) {
            // La pestaña elegida no tiene nada que enseñar (en «Todo» no se dice, como en Android).
            TextoListaVacia(
                stringResource(
                    if (personalActiva == null && pestana == Pestana.SIN_LEER) Res.string.pestana_sin_leer_vacia else Res.string.pestana_vacia,
                ),
            )
        } else {
            LazyColumn(
                contentPadding = if (enTelefono) PaddingValues(horizontal = 12.dp, vertical = 8.dp) else PaddingValues(0.dp),
                verticalArrangement = if (enTelefono) Arrangement.spacedBy(LocalApariencia.current.densidad.separacionLista.dp) else Arrangement.Top,
            ) {
                // Restaurado de una copia (docs/diseno-copia-periodica.md §5.1.7).
                estado.restauracion?.let { r ->
                    item { TarjetaRestauracionPc(r) { servicios.engine.cerrarTarjetaRestauracion() } }
                }
                // Hay una versión nueva de esta descarga directa (O2).
                if (live != null) estadoLive?.let { e -> item { TarjetaActualizacionLive(live, e) } }
                else versionNueva?.let { v -> item { TarjetaVersionNuevaPc(servicios, v) } }
                if (buscandoAlgo && mostradas.isNotEmpty()) {
                    item { RotuloResultados(stringResource(Res.string.busqueda_chats), enTelefono) }
                }
                items(mostradas.size) { i ->
                    val e = mostradas[i]
                    // El rótulo «FIJADOS» de Android sobre el primero (Mis notas no cuenta).
                    if (!buscandoAlgo && e.estado.fijado && e !== entradaNotas && mostradas.take(i).none { it.estado.fijado && it !== entradaNotas }) {
                        Box(Modifier.padding(start = if (enTelefono) 4.dp else 12.dp, top = 8.dp, bottom = 4.dp)) {
                            EtiquetaSeccion(stringResource(Res.string.seccion_fijados))
                        }
                    }
                    Fila(
                        e,
                        elegida = abierto == e.clave,
                        tarjeta = enTelefono,
                        // Ajustes → Apariencia → «Vista previa»; al buscar, lo encontrado se ve siempre.
                        previa = consultaLista.isNotBlank() || LocalApariencia.current.vistaPrevia,
                        alPulsar = { abierto = e.clave },
                        alAccion = { accion ->
                            when (accion) {
                                "fijar" -> cambiarEstado(e.id) { it.copy(fijado = !it.fijado) }
                                "silenciar" -> cambiarEstado(e.id) { it.copy(silenciado = !it.silenciado) }
                                // Archivar y fijar a la vez no tiene sentido: archivar suelta el fijado (Android `EstadoChats.archivar`).
                                "archivar" -> cambiarEstado(e.id) { it.copy(archivado = !it.archivado, fijado = if (!it.archivado) false else it.fijado) }
                                else -> accionFila = e to accion
                            }
                        },
                    )
                }
                // O115: los mensajes y publicaciones con la palabra, lo más reciente arriba.
                if (aciertos.isNotEmpty()) {
                    item { RotuloResultados(stringResource(Res.string.busqueda_mensajes), enTelefono) }
                    items(aciertos.size) { i ->
                        val a = aciertos[i]
                        FilaAciertoMensaje(
                            remitente = a.remitente,
                            chat = a.entrada.titulo,
                            fecha = a.fecha,
                            trozo = remember(a.texto, consultaNorm) { trozoConCoincidencia(a.texto, consultaNorm) },
                            tarjeta = enTelefono,
                        ) { abrirAcierto(a) }
                    }
                }
            }
        }
    }
    val detalle: @Composable (alVolver: (() -> Unit)?) -> Unit = { alVolver ->
        when (val cual = abierto) {
            // Sin conversaciones, la bienvenida con lo que se puede hacer; con
            // alguna, explicar que no hay contactos sería mentir: lo que falta
            // es elegir una.
            null -> if (entradas.isEmpty()) {
                bienvenida()
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(Res.string.elige_una_conversacion),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(40.dp),
                    )
                }
            }

            is Abierto.Persona -> Conversacion(
                servicios = servicios,
                alMiPerfil = { mostrandoIdentidad = true },
                chatId = cual.peerId,
                esGrupo = false,
                // En las capturas del simulador los contactos de ejemplo no
                // tienen sesion (son filas locales), y sin ella el compositor
                // no sale: ahi se ensena igual, que es lo que ve quien si la tiene.
                soloLectura = pantallaDePrueba == null && estado.contact(cual.peerId)?.let {
                    // Sin sesion, con claves pendientes o con la sesion
                    // rota, `sendText` **lanza** `SinSesion`. Ofrecer el
                    // compositor ahi era ofrecer lo que el motor iba a
                    // rechazar, y el texto se perdia sin decir nada.
                    it.caducado || it.bloqueado ||
                        !it.tieneSesion || it.pendienteClaves || it.sesionRota
                } ?: false,
                mensajes = estado.messages(cual.peerId),
                contacto = estado.contact(cual.peerId)?.let { if (it.esPropio) notasUi ?: it else it },
                busquedaInicial = busquedaPara(cual.peerId),
                // «Reenviar» → Mis notas es el «guardar para luego», lo primero de la lista.
                contactos = listOfNotNull(notasUi?.takeIf { it.peerId != cual.peerId }) + estado.contacts,
                alVolver = alVolver,
                respuestaInicial = respuestaAHistoria,
                alAbrirChat = { id -> abierto = if (estado.grupo(id) != null) Abierto.Grupo(id) else Abierto.Persona(id) },
            )

            is Abierto.Grupo -> {
                val g = estado.grupo(cual.groupId)
                when {
                    g == null -> Unit
                    // Un grupo al que te acaban de invitar no se abre
                    // solo: primero se dice que si, que es lo que hace
                    // que tu nombre entre en la lista firmada.
                    g.estado == "invitado" -> InvitacionAGrupo(
                        grupo = g,
                        // En el teléfono el nombre ya va en la barra; en el panel del PC no hay barra.
                        conCabecera = alVolver == null,
                        onAceptar = {
                            ambito.launch {
                                withContext(Dispatchers.IO) {
                                    runCatching { servicios.engine.acceptGroupInvitation(cual.groupId) }
                                }
                            }
                        },
                        onRechazar = {
                            ambito.launch {
                                withContext(Dispatchers.IO) {
                                    runCatching { servicios.engine.declineGroupInvitation(cual.groupId) }
                                }
                                abierto = null
                            }
                        },
                    )

                    else -> Conversacion(
                        servicios = servicios,
                        chatId = cual.groupId,
                        esGrupo = true,
                        soloLectura = g.soloLectura || g.caducado || !g.enLista,
                        mensajes = estado.messages(cual.groupId),
                        grupo = g,
                        contactos = estado.contacts,
                        alVolver = alVolver,
                        busquedaInicial = busquedaPara(cual.groupId),
                        // §19.7: tocar a un miembro que es contacto abre su chat con su perfil.
                        alAbrirChat = { id -> abierto = if (estado.grupo(id) != null) Abierto.Grupo(id) else Abierto.Persona(id) },
                    )
                }
            }

            is Abierto.CanalMio -> canalesEstado.propio(cual.canalId)?.let {
                PanelCanalPropio(servicios, it, alVolver = alVolver, busquedaInicial = busquedaPara(cual.canalId))
            }

            is Abierto.CanalAjeno -> canalesEstado.suscrito(cual.canalId)?.let {
                PanelCanalSuscrito(servicios, it, alVolver = alVolver, busquedaInicial = busquedaPara(cual.canalId))
            }
        }
    }

    // Por el ancho y no por la plataforma: un iPad o una ventana grande van
    // en dos paneles; un telefono, en una lista y el chat encima, como Android.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compacto = maxWidth < 700.dp
        if (compacto) {
            PrincipalTelefono(
                tor = tor,
                alcanzable = torAlcanzable,
                hayNativa = hayNativa,
                abierto = abierto != null,
                // Un canal ya pone su nombre en su panel (PantallaCanales.kt): en la
                // barra solo «Volver», para que el nombre salga una vez (O53).
                titulo = tituloAbierto.takeUnless { abierto is Abierto.CanalMio || abierto is Abierto.CanalAjeno },
                onAtras = { abierto = null },
                onIdentidad = { mostrandoIdentidad = true },
                onAjustes = { mostrandoAjustes = true },
                onAnadir = { anadiendo = true },
                onGrupo = { creandoGrupo = true },
                hayContactos = estado.contacts.isNotEmpty(),
                onCanal = { creandoCanal = true },
                onSeguirCanal = { suscribiendose = true },
                barraPropia = barraPropia,
                vacio = entradas.isEmpty(),
                buscando = buscandoLista,
                consulta = consultaLista,
                alConsulta = { consultaLista = it },
                alBuscar = { buscandoLista = true },
                alCerrarBusqueda = { cerrarBusqueda() },
                lista = { lista(true) },
                detalle = { detalle({ abierto = null }) },
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                BarraDeEstado(
                    tor,
                    torAlcanzable,
                    hayNativa,
                    onIdentidad = { mostrandoIdentidad = true },
                    onAjustes = { mostrandoAjustes = true },
                )
                Divider()
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.width(320.dp).fillMaxHeight()) { lista(false) }
                    Divider(modifier = Modifier.fillMaxHeight().width(1.dp))
                    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
                        detalle(null)
                    }
                }
            }
        }
        DialogosDeFila(
            servicios, estado, accionFila,
            alCambiarPestanas = { versionPestanas++ },
            // Borrado lo que estaba abierto a la derecha: el panel vuelve a vacío.
            alBorrado = { clave -> if (abierto == clave) abierto = null },
        ) { accionFila = null }
        if (restaurandoDesdeVacia) {
            DialogoRestaurarDesdeVacia(servicios, alBorrado = { restaurandoDesdeVacia = false; alBorrarTodo() }) { restaurandoDesdeVacia = false }
        }
        if (pestanaNueva) {
            DialogoPestanaNueva(servicios, alCerrar = { pestanaNueva = false }) { id -> versionPestanas++; elegirPestana(null, id) }
        }
        pestanaEditando?.let { p ->
            DialogoEditarPestana(servicios, p, alCerrar = { pestanaEditando = null }) { borrada ->
                versionPestanas++
                if (borrada && pestanaPersonal == p.id) elegirPestana(Pestana.TODO, null)
            }
        }
        if (mostrandoInvitacion) {
            DialogoInvitacion(servicios, enlaceDirecto = invitacionConEnlace, dePerfil = invitacionDePerfil) {
                mostrandoInvitacion = false; invitacionConEnlace = false; invitacionDePerfil = false
            }
        }
        if (grabandoHistoria) {
            PantallaGrabarVideo(
                alVideo = { mp4 ->
                    grabandoHistoria = false
                    historiaGrabada = mp4
                },
                alCancelar = { grabandoHistoria = false },
                limiteMs = es.secureaudit.p2pmsg.protocol.Reels.DURACION_MS,
                limiteBytes = es.secureaudit.p2pmsg.protocol.Reels.LIMITE_BYTES,
                frontalInicial = true,
            )
        }
        historiaGrabada?.let { bytes ->
            DialogoPublicarHistoria(
                servicios = servicios,
                bytes = bytes,
                hayCadena = HistoriasProvisionalesPc.conLasMias(estado.misHistorias).isNotEmpty(),
                ambitoExterno = ambito,
                alEmpezar = { historiaGrabada = null },
                alHecho = { error ->
                    historiaGrabada = null
                    filaHistorias = runCatching { servicios.engine.reelsFilaVisible() }.getOrDefault(true)
                    avisoHistoria = error
                },
                alCancelar = { historiaGrabada = null },
            )
        }
        avisoHistoria?.let { texto ->
            androidx.compose.material3.AlertDialog(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                onDismissRequest = { avisoHistoria = null },
                text = { Text(texto) },
                confirmButton = { TextButton(onClick = { avisoHistoria = null }) { Text(stringResource(Res.string.cerrar)) } },
            )
        }
        if (mostrandoMisHistorias) {
            DialogoMisHistorias(
                servicios = servicios,
                clips = HistoriasProvisionalesPc.conLasMias(estado.misHistorias),
                alPublicar = { mostrandoMisHistorias = false; grabandoHistoria = true },
                alCerrar = { mostrandoMisHistorias = false },
            )
        }
        historiasDe?.let { autor ->
            // Como Android: el visor pasa de un autor al siguiente (O54).
            VisorHistorias(
                servicios = servicios,
                historias = estado.historias,
                inicial = estado.historias.indexOfFirst { it.peerId == autor.peerId }.coerceAtLeast(0),
                alResponder = { autorRespondido, clip ->
                    // La cita apunta al clip, que no esta en la conversacion:
                    // se fabrica aqui, como hace Android (MainActivity).
                    respuestaAHistoria = es.secureaudit.privchat.chat.MessageUi(
                        id = clip.id, outgoing = false,
                        body = clip.pie.ifBlank { etiquetaHistoria },
                        attachment = null, state = es.secureaudit.privchat.chat.MessageState.ACKED,
                        attemptCount = 0, createdAt = clip.publicadoEn / 1000.0, time = clip.hora,
                    )
                    historiasDe = null
                    abierto = Abierto.Persona(autorRespondido.peerId)
                },
                alCerrar = { historiasDe = null },
            )
        }
        if (anadiendo) {
            DialogoAnadir(servicios, inicial = enlaceCompacta.orEmpty(), escanearAlAbrir = escanearAlAnadir) {
                anadiendo = false
                escanearAlAnadir = false
                enlaceCompacta = null
            }
        }
        if (enlaceNoValido) {
            androidx.compose.material3.AlertDialog(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                onDismissRequest = { enlaceNoValido = false },
                text = { Text(stringResource(Res.string.enlace_no_valido)) },
                confirmButton = { TextButton(onClick = { enlaceNoValido = false }) { Text(stringResource(Res.string.cerrar)) } },
            )
        }
        if (creandoGrupo) DialogoGrupo(servicios, estado.contacts) { creandoGrupo = false }
        if (creandoCanal) DialogoCanalNuevo(servicios) { creandoCanal = false }
        if (suscribiendose) DialogoSuscribirse(servicios) { suscribiendose = false }
        if (puentes) DialogoPuentes(servicios) { puentes = false }
        if (mostrandoDonar) PantallaDonar { mostrandoDonar = false }
        if (mostrandoPresentacion) {
            PantallaPresentacion { noVolver ->
                mostrandoPresentacion = false
                if (noVolver) servicios.preferencias.presentacionVista = true
            }
        }
        if (mostrandoIdentidad) {
            DialogoIdentidad(
                servicios = servicios,
                alBorrarTodo = alBorrarTodo,
                comoPagina = compacto,
                alCerrar = { mostrandoIdentidad = false },
                alMisHistorias = { mostrandoIdentidad = false; mostrandoMisHistorias = true },
                // §19.1: «Mi QR» es la invitación sin preguntar a quién, encima de Mi perfil
                // («Compartir enlace» lo resuelve la propia pantalla, sin diálogo).
                alMiQr = { invitacionConEnlace = false; invitacionDePerfil = true; mostrandoInvitacion = true },
                desplazamientoInicial = desplazarDePrueba,
            )
        }
        if (lugarDePrueba) {
            // «lugar» a z15; «lugar-z4», al zoom que se diga (2..19).
            val zoom = pantallaDePrueba?.substringAfter("lugar-z", "15")?.toIntOrNull() ?: 15
            val sol = es.secureaudit.p2pmsg.mapa.Lugares.detectar("geo:40.41690,-3.70350?z=$zoom").first().lugar
            VerOSinMapas(servicios, sol) { lugarDePrueba = false }
        }
        if (mostrandoAjustes) {
            DialogoAjustes(
                servicios = servicios,
                temaActual = tema,
                alCambiarTema = alCambiarTema,
                comoPagina = compacto,
                alAbrirPuentes = { mostrandoAjustes = false; puentes = true },
                alCerrarSesion = alCerrarSesion,
                alDonar = { mostrandoAjustes = false; mostrandoDonar = true },
                alVerPresentacion = { mostrandoAjustes = false; mostrandoPresentacion = true },
                alCerrar = {
                    mostrandoAjustes = false
                    // «Mostrar la fila de historias» se cambia en Ajustes → Privacidad (fase 1).
                    filaHistorias = runCatching { servicios.engine.reelsFilaVisible() }.getOrDefault(false)
                },
                desplazamientoInicial = desplazarDePrueba,
                grupoInicial = pantallaDePrueba?.removePrefix("ajustes-")?.takeIf { pantallaDePrueba.startsWith("ajustes-") }
                    ?.let { n -> GrupoAjustesPc.entries.firstOrNull { it.name.equals(n.replace('-', '_'), ignoreCase = true) } },
                subpaginaInicial = pantallaDePrueba?.removePrefix("ajustes-")?.takeIf { pantallaDePrueba.startsWith("ajustes-") }
                    ?.let { n -> SubpaginaAjustes.entries.firstOrNull { it.name.equals(n, ignoreCase = true) } },
            )
        }
    }

}

/**
 * El menu de «nuevo», que en el telefono es el boton flotante. Uno solo y no
 * cinco botones sueltos: la lista de la izquierda es para las conversaciones,
 * no para los botones.
 */
@Composable
private fun MenuNuevo(
    onAnadir: () -> Unit,
    onGrupo: () -> Unit,
    hayContactos: Boolean,
    onCanal: () -> Unit,
    onSeguirCanal: () -> Unit,
) {
    var abierto by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
        TextButton(onClick = { abierto = true }) {
            IconoYTexto(Res.drawable.ic_crear, stringResource(Res.string.fab_nuevo))
        }
        MenuItemsNuevo(abierto, { abierto = false }, onAnadir, onGrupo, hayContactos, onCanal, onSeguirCanal)
    }
}

/**
 * Los items de «Nuevo», los mismos en el menu del PC y en el boton flotante
 * del telefono, y los del flotante de Android (ContactsScreen.kt): contacto,
 * grupo, canal y unirse, con sus textos y en ese orden. «Mi invitación» no
 * está aquí, como en Android (vive en Mi identidad y en la bienvenida).
 */
@Composable
private fun MenuItemsNuevo(
    abierto: Boolean,
    cerrar: () -> Unit,
    onAnadir: () -> Unit,
    onGrupo: () -> Unit,
    hayContactos: Boolean,
    onCanal: () -> Unit,
    onSeguirCanal: () -> Unit,
) {
        DropdownMenu(expanded = abierto, onDismissRequest = cerrar) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.fab_nuevo_contacto)) },
                leadingIcon = {
                    IconoPc(Res.drawable.ic_anadir_persona, stringResource(Res.string.fab_nuevo_contacto))
                },
                onClick = { cerrar(); onAnadir() },
            )
            // Un grupo sin contactos no se puede crear: oculto, no desactivado, como en Android.
            if (hayContactos) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.fab_nuevo_grupo)) },
                    leadingIcon = {
                        IconoPc(Res.drawable.ic_grupo, stringResource(Res.string.fab_nuevo_grupo))
                    },
                    onClick = { cerrar(); onGrupo() },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.fab_nuevo_canal)) },
                leadingIcon = {
                    IconoPc(Res.drawable.ic_canal, stringResource(Res.string.fab_nuevo_canal))
                },
                onClick = { cerrar(); onCanal() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.fab_unirse_canal)) },
                leadingIcon = {
                    IconoPc(Res.drawable.ic_unirse, stringResource(Res.string.fab_unirse_canal))
                },
                onClick = { cerrar(); onSeguirCanal() },
            )
            // Un directo para contactos (docs/diseno-llamadas-grupo-y-directos.md §10): no es de
            // ningún chat, así que se empieza desde aquí. A quién se puede avisar lo dice su diálogo.
            if (hayContactos) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.directo_contactos)) },
                    leadingIcon = {
                        IconoPc(Res.drawable.ic_microfono, stringResource(Res.string.directo_contactos))
                    },
                    onClick = { cerrar(); SalasPc.eligiendoDirecto = true },
                )
            }
        }
}

/**
 * La pantalla principal en un telefono, con la estructura de la app de
 * Android: barra superior con identidad y ajustes, el estado de Tor debajo,
 * las pestanas, la lista, y el boton flotante «Nuevo»; al abrir algo, el
 * chat ocupa la pantalla con «Volver» en la barra.
 */
@Composable
private fun PrincipalTelefono(
    tor: TorStatus,
    alcanzable: Boolean,
    hayNativa: Boolean,
    abierto: Boolean,
    titulo: String?,
    onAtras: () -> Unit,
    onIdentidad: () -> Unit,
    onAjustes: () -> Unit,
    onAnadir: () -> Unit,
    onGrupo: () -> Unit,
    hayContactos: Boolean,
    onCanal: () -> Unit,
    onSeguirCanal: () -> Unit,
    barraPropia: Boolean,
    /** Sin conversaciones: la bienvenida ya trae sus botones y el flotante «Nuevo» sobra. */
    vacio: Boolean,
    /** Buscar en la lista, como en Android: la lupa cambia la barra por el campo. */
    buscando: Boolean,
    consulta: String,
    alConsulta: (String) -> Unit,
    alBuscar: () -> Unit,
    alCerrarBusqueda: () -> Unit,
    lista: @Composable () -> Unit,
    detalle: @Composable () -> Unit,
) {
    val colores = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (abierto && barraPropia) {
                // Nada: la conversacion pinta su barra (CabeceraChat con «Volver»).
            } else if (abierto) {
                TopAppBar(
                    title = { Text(titulo.orEmpty(), maxLines = 1, fontWeight = FontWeight.SemiBold) },
                    navigationIcon = {
                        IconButton(onClick = onAtras) { IconoPc(Res.drawable.ic_atras, stringResource(Res.string.volver)) }
                    },
                    colors = colores,
                )
            } else if (buscando) {
                // §19.9 (O115): la píldora del chat en lugar de la barra.
                Box(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    PildoraBuscar(consulta = consulta, alCambiar = alConsulta, alCerrar = alCerrarBusqueda, modifier = Modifier.fillMaxWidth())
                }
            } else {
                TopAppBar(
                    title = { Text(stringResource(Res.string.app_nombre), fontWeight = FontWeight.SemiBold) },
                    actions = {
                        // La lupa, la identidad y Ajustes: los tres iconos de Android.
                        if (!vacio) {
                            IconButton(onClick = alBuscar) {
                                IconoPc(Res.drawable.ic_buscar, stringResource(Res.string.chat_search))
                            }
                        }
                        IconButton(onClick = onIdentidad) {
                            IconoPc(Res.drawable.ic_identidad, stringResource(Res.string.contacts_my_identity))
                        }
                        IconButton(onClick = onAjustes) {
                            IconoPc(Res.drawable.ic_ajustes, stringResource(Res.string.ajustes_titulo))
                        }
                    },
                    colors = colores,
                )
            }
        },
        floatingActionButton = {
            if (!abierto && !vacio) {
                Box {
                    var menu by remember { mutableStateOf(false) }
                    ExtendedFloatingActionButton(
                        onClick = { menu = true },
                        text = { Text(stringResource(Res.string.fab_nuevo)) },
                        icon = {},
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                    MenuItemsNuevo(menu, { menu = false }, onAnadir, onGrupo, hayContactos, onCanal, onSeguirCanal)
                }
            }
        },
    ) { relleno ->
        Column(modifier = Modifier.padding(relleno).fillMaxSize()) {
            if (abierto) {
                Box(modifier = Modifier.fillMaxSize()) { detalle() }
            } else {
                // Tambien mientras se comprueba: «publicado» sin autoprueba no
                // es estar en linea (fallo 80). Se apaga en Ajustes →
                // Apariencia, «Mostrar el estado de Tor» (O78).
                if (LocalApariencia.current.estadoTor && (tor !is TorStatus.Online || !alcanzable || !hayNativa)) {
                    EstadoTorTelefono(tor, alcanzable, hayNativa)
                    Divider()
                }
                lista()
            }
        }
    }
}

/** Una linea con el punto y el estado de Tor; al tocarla se ve la direccion. */
@Composable
private fun EstadoTorTelefono(tor: TorStatus, alcanzable: Boolean, hayNativa: Boolean) {
    var verDireccion by remember { mutableStateOf(false) }
    val texto = when (tor) {
        is TorStatus.Online -> when {
            verDireccion -> tor.onionAddress
            alcanzable -> stringResource(Res.string.tor_en_linea)
            else -> stringResource(Res.string.tor_comprobando)
        }
        is TorStatus.Bootstrapping -> stringResource(Res.string.tor_arrancando)
        is TorStatus.Stopped -> stringResource(Res.string.tor_parado)
        is TorStatus.Unavailable -> stringResource(Res.string.tor_sin_nativa)
        is TorStatus.Failed -> stringResource(Res.string.tor_fallo)
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { if (tor is TorStatus.Online) verDireccion = !verDireccion }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(9.dp).clip(CircleShape).background(
                when (tor) {
                    is TorStatus.Online -> if (alcanzable) colorVerificado else MaterialTheme.colorScheme.onSurfaceVariant
                    is TorStatus.Failed, is TorStatus.Unavailable -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            ),
        )
        Spacer(Modifier.width(10.dp))
        SelectionContainer {
            Text(
                if (hayNativa) texto else stringResource(Res.string.tor_sin_nativa),
                style = MaterialTheme.typography.bodySmall,
                color = if (hayNativa) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                maxLines = 2,
            )
        }
    }
}

@Composable
internal fun Pestanas(
    actual: Pestana?,
    hayArchivados: Boolean,
    hayMiembros: Boolean = false,
    personalizadas: List<SecureStorage.Pestana>,
    personalActiva: String?,
    alElegir: (Pestana) -> Unit,
    alElegirPersonal: (String) -> Unit,
    alNueva: () -> Unit,
    alEditar: (SecureStorage.Pestana) -> Unit,
) {
    val etiquetas = listOfNotNull(
        Pestana.TODO to stringResource(Res.string.pestana_todo),
        Pestana.SIN_LEER to stringResource(Res.string.pestana_sin_leer),
        Pestana.CONTACTOS to stringResource(Res.string.contactos),
        Pestana.GRUPOS to stringResource(Res.string.grupos),
        Pestana.CANALES to stringResource(Res.string.canales),
        if (hayArchivados || actual == Pestana.ARCHIVADOS) Pestana.ARCHIVADOS to stringResource(Res.string.pestana_archivados) else null,
        if (hayMiembros || actual == Pestana.MIEMBROS) Pestana.MIEMBROS to stringResource(Res.string.pestana_miembros) else null,
    )
    // Los mismos chips que la app de Android: etiqueta grande, esquinas de
    // 10 dp, el elegido sobre secondaryContainer.
    val chips: @Composable () -> Unit = {
        @Composable
        fun chip(texto: String, elegida: Boolean, alPulsar: () -> Unit, alPulsarLargo: (() -> Unit)? = null) {
            Text(
                texto,
                style = MaterialTheme.typography.labelLarge,
                color = if (elegida) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (elegida) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                    )
                    .combinedClickable(onClick = alPulsar, onLongClick = alPulsarLargo)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        etiquetas.forEach { (p, texto) -> chip(texto, p == actual, { alElegir(p) }) }
        // Las personalizadas, tras las fijas; pulsacion larga: renombrar o eliminar.
        personalizadas.forEach { p -> chip(p.nombre, p.id == personalActiva, { alElegirPersonal(p.id) }) { alEditar(p) } }
        chip("+", false, alNueva)
    }
    if (enTelefono) {
        // En el telefono, la fila desplazable con el dedo, como en Android.
        Row(
            modifier = Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { chips() }
    } else {
        // En el PC no hay dedo que arrastre ni barra que lo diga, y en la
        // columna de 400 px «Canales», «Archivados» y el «+» de las carpetas
        // quedaban fuera de la vista sin forma de llegar (fallo 93): los chips
        // que no caben pasan a la linea siguiente.
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) { chips() }
    }
}

@Composable
private fun Fila(
    e: Entrada,
    elegida: Boolean,
    tarjeta: Boolean = false,
    /** Si se enseña el último mensaje debajo del nombre (Ajustes → Apariencia → «Vista previa»). */
    previa: Boolean = true,
    alPulsar: () -> Unit,
    /** «renombrar», «verificar», «ttl», «fijar», «silenciar», «archivar», «vaciar», «borrar». */
    alAccion: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
    // `tarjeta`: la fila de la app de Android (surfaceContainer, esquinas de
    // 16 dp, 14 dp de margen, sin leer en negrita); sin ella, la fila plana del PC.
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(if (tarjeta) 16.dp else 0.dp))
            // Pulsacion larga (telefono) o boton derecho (PC): las opciones de ese chat, como en Android.
            .onClick(matcher = PointerMatcher.mouse(PointerButton.Secondary), onClick = { menu = true })
            .combinedClickable(onClick = alPulsar, onLongClick = { menu = true })
            .background(
                when {
                    tarjeta -> MaterialTheme.colorScheme.surfaceContainer
                    elegida -> MaterialTheme.colorScheme.surfaceVariant
                    else -> MaterialTheme.colorScheme.surface
                },
            )
            // El relleno de la densidad de Ajustes → Apariencia: cómoda, 14 en
            // tarjeta y 9 en la fila plana del PC, como antes; compacta, menos.
            .padding(
                horizontal = if (tarjeta) 14.dp else 12.dp,
                vertical = LocalApariencia.current.densidad.rellenoFila.let { if (tarjeta) it else it - 5 }.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (tarjeta) 12.dp else 10.dp),
    ) {
        // 44 dp, el de la lista de Android (`PeerAvatar` por defecto).
        Avatar(nombre = e.titulo, id = e.id, foto = e.foto, tamano = 44.dp)
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    e.titulo,
                    style = if (tarjeta) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                // Las fichas de Android junto al nombre: 8 dp tras él y 4 entre ellas.
                e.fichas.forEachIndexed { i, f ->
                    Spacer(Modifier.width(if (i == 0) 8.dp else 4.dp))
                    FichaDeFila(f)
                }
            }
            if (previa && e.debajo.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (e.enDirecto) {
                        Spacer(Modifier.size(9.dp).background(androidx.compose.ui.graphics.Color(0xFFE53935), CircleShape))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        e.debajo,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (tarjeta && e.sinLeer > 0) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (tarjeta && e.sinLeer > 0) FontWeight.SemiBold else null,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            for (f in e.fichasDebajo) {
                Spacer(Modifier.height(4.dp))
                FichaDeFila(f)
            }
        }
        // `MarcasComodidad` de Android: 20 dp y del color del texto secundario
        // (a 14 dp el usuario no las distinguía en el móvil, 06-09-2026).
        if (e.estado.fijado) IconoPc(Res.drawable.ic_fijado, stringResource(Res.string.chat_desfijar), tamano = 20.dp)
        if (e.estado.silenciado) IconoPc(Res.drawable.ic_silenciado, stringResource(Res.string.chat_desilenciar), tamano = 20.dp)
        Column(horizontalAlignment = Alignment.End) {
            if (e.hora.isNotBlank()) {
                Text(
                    e.hora,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (e.sinLeer > 0) {
                // El contador de Android, en el PC también: 24 dp, `labelMedium` en negrita.
                Box(
                    modifier = Modifier.clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (e.sinLeer > 99) stringResource(Res.string.sin_leer_muchos) else "${e.sinLeer}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
    MenuFila(e, menu, { menu = false }, alAccion)
    }
}

/**
 * Las opciones de un chat desde la lista, las de Android y en su orden
 * (`MenuComodidad` y el menu de `ContactRow`, `GrupoRow` y `CanalRow`):
 * Fijar, Silenciar, Archivar, Pestañas y luego lo de cada clase.
 */
@Composable
private fun MenuFila(e: Entrada, abierto: Boolean, cerrar: () -> Unit, alAccion: (String) -> Unit) {
    DropdownMenu(expanded = abierto, onDismissRequest = cerrar) {
        @Composable
        fun item(texto: String, icono: org.jetbrains.compose.resources.DrawableResource, accion: String, error: Boolean = false) {
            DropdownMenuItem(
                leadingIcon = { IconoPc(icono, texto) },
                text = { Text(texto, color = if (error) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color.Unspecified) },
                onClick = { cerrar(); alAccion(accion) },
            )
        }
        item(stringResource(if (e.estado.fijado) Res.string.chat_desfijar else Res.string.chat_fijar), Res.drawable.ic_fijado, "fijar")
        item(stringResource(if (e.estado.silenciado) Res.string.chat_desilenciar else Res.string.chat_silenciar), Res.drawable.ic_silenciado, "silenciar")
        item(stringResource(if (e.estado.archivado) Res.string.chat_desarchivar else Res.string.chat_archivar), Res.drawable.ic_archivar, "archivar")
        item(stringResource(Res.string.pestana_menu), Res.drawable.ic_pestanas, "pestanas")
        when (e.clave) {
            is Abierto.Persona -> {
                if (!e.notasPropias) {
                    item(stringResource(Res.string.chat_rename), Res.drawable.ic_renombrar, "renombrar")
                    if (!e.verificado) item(stringResource(Res.string.chat_verify_in_person), Res.drawable.ic_verificar, "verificar")
                    item(stringResource(Res.string.chat_ephemeral_menu), Res.drawable.ic_temporizador, "ttl")
                }
                item(stringResource(Res.string.chat_clear), Res.drawable.ic_escoba, "vaciar")
                if (!e.notasPropias) item(stringResource(Res.string.chat_delete_contact), Res.drawable.ic_borrar, "borrar", error = true)
            }
            is Abierto.Grupo -> {
                item(stringResource(Res.string.group_menu_rename), Res.drawable.ic_renombrar, "renombrar")
                item(stringResource(Res.string.chat_ephemeral_menu), Res.drawable.ic_temporizador, "ttl")
                item(stringResource(Res.string.chat_clear), Res.drawable.ic_escoba, "vaciar")
                // El admin no sale (sin él, la lista se congela) y el que ya salió
                // tampoco: a esos se les ofrece borrar el grupo, como en Android.
                if (e.puedeSalir) item(stringResource(Res.string.group_menu_leave), Res.drawable.ic_salir, "salir", error = true)
                else item(stringResource(Res.string.group_menu_delete), Res.drawable.ic_borrar, "borrar", error = true)
            }
            // Un canal propio no se renombra, ni caduca, ni se vacía desde aquí (Android `CanalRow`).
            is Abierto.CanalMio -> item(stringResource(Res.string.canal_borrar), Res.drawable.ic_borrar, "borrar", error = true)
            is Abierto.CanalAjeno -> {
                item(stringResource(Res.string.group_menu_rename), Res.drawable.ic_renombrar, "renombrar")
                item(stringResource(Res.string.chat_ephemeral_menu), Res.drawable.ic_temporizador, "ttl")
                item(stringResource(Res.string.chat_clear), Res.drawable.ic_escoba, "vaciar")
                item(stringResource(Res.string.canal_borrar_suscripcion), Res.drawable.ic_borrar, "borrar", error = true)
            }
        }
    }
}

/** El autoborrado desde la lista, con la explicacion de cada clase (contacto, grupo o canal), como `EfimeroDialog` de Android. */
@Composable
private fun DialogoTtlFila(actual: Int?, explicacion: String, alCerrar: () -> Unit, alElegir: (Int?) -> Unit) {
    androidx.compose.material3.AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.chat_ephemeral_menu)) },
        text = {
            Column {
                Text(explicacion, style = MaterialTheme.typography.bodySmall)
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

/** Los dialogos que piden las acciones de [MenuFila]; los mismos que usa la cabecera del chat. */
@Composable
private fun DialogosDeFila(
    servicios: ServiciosEscritorio,
    estado: es.secureaudit.privchat.chat.ChatState,
    pedido: Pair<Entrada, String>?,
    alCambiarPestanas: () -> Unit = {},
    /** Lo de esa fila ya no existe (contacto, grupo o canal borrado). */
    alBorrado: (Abierto) -> Unit = {},
    alCerrar: () -> Unit,
) {
    val (e, accion) = pedido ?: return
    val ambito = rememberCoroutineScope()
    val clave = e.clave
    fun enFondo(bloque: () -> Unit) {
        ambito.launch {
            withContext(Dispatchers.IO) { runCatching(bloque) }
            alCerrar()
        }
    }
    fun borrarEnFondo(bloque: () -> Unit) {
        alBorrado(clave)
        enFondo(bloque)
    }
    // Lo del canal ajeno se lee en el momento: el diálogo es de un solo uso.
    val suscripcion = (clave as? Abierto.CanalAjeno)?.let { servicios.canales.state.value.suscrito(it.canalId) }
    val grupo = (clave as? Abierto.Grupo)?.let { estado.grupo(it.groupId) }
    when (accion) {
        "renombrar" -> DialogoTexto(
            titulo = stringResource(Res.string.chat_rename_title),
            // Un grupo o un canal ajeno: el nombre local solo vale aquí; el oficial, el de su admin (Android).
            explicacion = when {
                grupo != null -> stringResource(Res.string.group_rename_explanation, grupo.nombreOficial)
                suscripcion != null -> stringResource(Res.string.group_rename_explanation, suscripcion.nombreOficial)
                else -> stringResource(Res.string.chat_rename_explanation)
            },
            // El nombre guardado, no el pintado: este puede llevar «~» o el grupo (2.15).
            inicial = (clave as? Abierto.Persona)?.let { k -> estado.contacts.firstOrNull { it.peerId == k.peerId }?.nombreLocal }
                ?: e.titulo,
            confirmar = stringResource(Res.string.chat_save),
            alCerrar = alCerrar,
            alConfirmar = { nombre ->
                enFondo {
                    when (clave) {
                        is Abierto.Grupo -> servicios.engine.renameGroupLocal(e.id, nombre)
                        is Abierto.CanalAjeno -> servicios.canales.renombrarLocal(e.id, nombre)
                        is Abierto.Persona -> servicios.engine.renameContact(e.id, nombre)
                        is Abierto.CanalMio -> Unit
                    }
                }
            },
        )
        "verificar" -> estado.contact(e.id)?.let { DialogoVerificar(servicios, it, alCerrar) } ?: alCerrar()
        "pestanas" -> DialogoPestanasDeChat(servicios, e.id, alCerrar, alCambiarPestanas)
        "ttl" -> DialogoTtlFila(
            actual = when {
                grupo != null -> grupo.ephemeralTtl
                suscripcion != null -> suscripcion.ephemeralTtl
                else -> estado.contact(e.id)?.ephemeralTtl
            },
            explicacion = when {
                grupo != null -> stringResource(Res.string.group_ephemeral_explanation)
                suscripcion != null -> stringResource(Res.string.canal_ephemeral_explicacion)
                else -> stringResource(Res.string.ephemeral_explanation)
            },
            alCerrar = alCerrar,
            alElegir = { segundos ->
                enFondo {
                    when (clave) {
                        is Abierto.Grupo -> servicios.engine.setGroupEphemeralTtl(e.id, segundos)
                        is Abierto.CanalAjeno -> servicios.canales.setEphemeralTtl(e.id, segundos)
                        is Abierto.Persona -> servicios.engine.setEphemeralTtl(e.id, segundos)
                        is Abierto.CanalMio -> Unit
                    }
                }
            },
        )
        "vaciar" -> DialogoConfirmar(
            titulo = stringResource(Res.string.chat_clear_title),
            texto = stringResource(if (suscripcion != null) Res.string.canal_vaciar_texto else Res.string.chat_clear_text),
            confirmar = stringResource(Res.string.chat_clear_confirm),
            alCerrar = alCerrar,
            alConfirmar = {
                enFondo { if (suscripcion != null) servicios.canales.vaciarLecturas(e.id) else servicios.engine.clearConversation(e.id) }
            },
        )
        // Salir de un grupo activo en el que no soy admin: la conversación se queda.
        "salir" -> DialogoConfirmar(
            titulo = stringResource(Res.string.group_menu_leave),
            texto = stringResource(Res.string.group_leave_confirm),
            confirmar = stringResource(Res.string.group_menu_leave),
            alCerrar = alCerrar,
            alConfirmar = { enFondo { servicios.engine.leaveGroup(e.id) } },
        )
        "borrar" -> when (clave) {
            is Abierto.Grupo -> DialogoConfirmar(
                titulo = stringResource(Res.string.group_menu_delete),
                texto = stringResource(
                    if (grupo?.soyAdmin == true && grupo?.estado == "activo") Res.string.group_delete_admin_confirm
                    else Res.string.group_delete_confirm,
                ),
                confirmar = stringResource(Res.string.group_menu_delete),
                alCerrar = alCerrar,
                alConfirmar = { borrarEnFondo { servicios.engine.deleteGroupLocal(e.id) } },
            )
            is Abierto.CanalMio -> DialogoConfirmar(
                titulo = stringResource(Res.string.canal_borrar),
                texto = stringResource(Res.string.canal_borrar_texto),
                confirmar = stringResource(Res.string.canal_borrar),
                alCerrar = alCerrar,
                alConfirmar = { borrarEnFondo { servicios.canales.borrarCanal(e.id) } },
            )
            is Abierto.CanalAjeno -> DialogoConfirmar(
                titulo = stringResource(Res.string.canal_borrar_suscripcion),
                texto = stringResource(Res.string.canal_borrar_suscripcion_texto),
                confirmar = stringResource(Res.string.canal_borrar_suscripcion),
                alCerrar = alCerrar,
                alConfirmar = { borrarEnFondo { servicios.canales.borrarSuscripcion(e.id) } },
            )
            is Abierto.Persona -> DialogoConfirmar(
                titulo = stringResource(Res.string.chat_delete_title, e.titulo),
                texto = stringResource(Res.string.chat_delete_explanation),
                confirmar = stringResource(Res.string.chat_delete_confirm),
                alCerrar = alCerrar,
                alConfirmar = { borrarEnFondo { servicios.engine.deleteContact(e.id) } },
            )
        }
        else -> alCerrar()
    }
}

/**
 * Un grupo al que te han invitado, como en Android (`BannerInvitacion` de
 * ui/GrupoChatScreen.kt, O52): arriba una tarjeta con quién invita, la nota de
 * privacidad, el coste con los números de ESTE grupo y «Entrar» relleno junto
 * a «Rechazar»; debajo, el grupo aún vacío.
 */
@Composable
private fun InvitacionAGrupo(
    grupo: es.secureaudit.privchat.chat.GrupoUi,
    conCabecera: Boolean,
    onAceptar: () -> Unit,
    onRechazar: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        if (conCabecera) {
            // El PC no tiene barra genérica: el nombre del grupo, como lo pone la barra de Android.
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(nombre = grupo.nombre, id = grupo.groupId, foto = grupo.foto, tamano = 34.dp)
                Spacer(Modifier.width(10.dp))
                Text(grupo.nombre, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
                .padding(16.dp),
        ) {
            Text(
                stringResource(Res.string.group_invite_banner, grupo.adminNombre ?: "?"),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(Res.string.group_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // 2.15 (§8): el coste antes de entrar. Un sobre de texto son 1201 B;
            // los que ya están dentro, más yo.
            val miembros = grupo.miembrosActivos
            if (miembros > 1) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(Res.string.group_join_cost, miembros + 1, miembros, (miembros * 1201 + 1023) / 1024),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row {
                Button(onClick = onAceptar) { Text(stringResource(Res.string.group_accept)) }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = onRechazar) { Text(stringResource(Res.string.group_decline)) }
            }
        }
        // Debajo, el grupo sin mensajes, como lo enseña Android.
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            TarjetaVaciaChat(Res.drawable.ic_grupo, stringResource(Res.string.group_empty))
        }
    }
}

/** El texto centrado de una pestaña vacía o de una búsqueda sin resultados, como en Android. */
@Composable
private fun TextoListaVacia(texto: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            texto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(24.dp),
        )
    }
}

/**
 * «Restaurar de una copia o de una mudanza» desde la lista vacía (O49). En la
 * común, restaurar pide un perfil vacío (`restaurarEnLimpio`, CopiaPc.kt): aquí
 * se confirma con el mismo diálogo de «Empezar de cero», se cierra y se borra
 * esta identidad sin nadie, y se vuelve a la entrada, donde está «Restaurar».
 */
@Composable
private fun DialogoRestaurarDesdeVacia(servicios: ServiciosEscritorio, alBorrado: () -> Unit, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope()
    var borrando by remember { mutableStateOf(false) }
    androidx.compose.material3.AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!borrando) alCerrar() },
        title = { Text(stringResource(Res.string.identity_wipe_title)) },
        text = { Text(stringResource(Res.string.identity_wipe_explanation), style = MaterialTheme.typography.bodySmall) },
        confirmButton = {
            TextButton(
                enabled = !borrando,
                onClick = {
                    borrando = true
                    ambito.launch {
                        // Cerrar primero: con Tor vivo y la base abierta, borrar
                        // ficheros deja al programa escribiendo sobre lo triturado
                        // (lo mismo que «Empezar de cero» en Mi identidad).
                        withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                            val dir = servicios.carpeta
                            runCatching { servicios.close() }
                            runCatching { es.secureaudit.privchat.escritorio.AlmacenEscritorio.destruir(dir) }
                            runCatching { Avisos.olvidar() }
                        }
                        alBorrado()
                    }
                },
            ) { Text(stringResource(Res.string.identity_wipe_confirm), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(enabled = !borrando, onClick = alCerrar) { Text(stringResource(Res.string.cancel)) }
        },
    )
}

/**
 * Lo que pasa con Tor, con todas las letras. Un `when` por ramas y nunca por
 * el nombre de la clase, como en el servicio de la app.
 */
@Composable
private fun BarraDeEstado(
    tor: TorStatus,
    alcanzable: Boolean,
    hayNativa: Boolean,
    onIdentidad: () -> Unit,
    onAjustes: () -> Unit,
) {
    // La direccion .onion **no se enseña sola**. Es el identificador permanente
    // de este nodo: en una captura de pantalla o compartiendo pantalla ata a
    // esa persona con todas sus conversaciones. En la app vive en Ajustes,
    // detras de un gesto; aqui, detras de este boton.
    var verDireccion by remember { mutableStateOf(false) }
    val texto = when (tor) {
        is TorStatus.Online ->
            stringResource(if (alcanzable) Res.string.tor_en_linea else Res.string.tor_comprobando) +
                if (verDireccion) " · " + tor.onionAddress else ""

        is TorStatus.Bootstrapping -> stringResource(Res.string.tor_arrancando)
        is TorStatus.Stopped -> stringResource(Res.string.tor_parado)
        is TorStatus.Unavailable -> stringResource(Res.string.tor_sin_nativa)
        // Sin `tor.reason`: lo escribe `:nucleo` en español y para el
        // registro («ver logcat»), y salia tal cual en cualquier idioma. El
        // motivo queda en el registro (ServiciosEscritorio.arrancarTor).
        is TorStatus.Failed -> stringResource(Res.string.tor_fallo)
    }
    // Ajustes → Apariencia, «Mostrar el estado de Tor» (O78): apagado, no se
    // pintan el punto, el estado ni «Ver dirección»; los avisos de abajo
    // (sin biblioteca, sin puentes) y los botones se quedan.
    val mostrarTor = LocalApariencia.current.estadoTor
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mostrarTor) {
            // El punto de color dice de un vistazo si hay red, sin leer.
            Box(
                modifier = Modifier.size(9.dp).clip(CircleShape).background(
                    when (tor) {
                        is TorStatus.Online -> if (alcanzable) colorVerificado else MaterialTheme.colorScheme.onSurfaceVariant
                        is TorStatus.Failed, is TorStatus.Unavailable -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ),
            )
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            if (mostrarTor) SelectionContainer { Text(texto, style = MaterialTheme.typography.bodyMedium) }
            if (!hayNativa) {
                Text(
                    stringResource(Res.string.tor_sin_nativa),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            // Sin lyrebird ya no se explica aquí por qué no hay puentes: en
            // Ajustes → Puentes, «incorporados» sale «No disponible» (13-11).
        }
        if (mostrarTor && tor is TorStatus.Online) {
            TextButton(onClick = { verDireccion = !verDireccion }) {
                // Un ojo: abierto para verla, tachado para ocultarla.
                IconoYTexto(
                    if (verDireccion) Res.drawable.ic_ojo_tachado else Res.drawable.ic_ojo,
                    stringResource(if (verDireccion) Res.string.ocultar_direccion else Res.string.ver_direccion),
                )
            }
        }
        // Dos entradas con nombre, no cuatro botones sueltos. El tema y los
        // puentes viven dentro de Ajustes, que es donde los busca quien viene
        // del telefono.
        TextButton(onClick = onIdentidad) {
            IconoPc(Res.drawable.ic_identidad, stringResource(Res.string.contacts_my_identity))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.contacts_my_identity), style = MaterialTheme.typography.labelLarge)
        }
        TextButton(onClick = onAjustes) {
            IconoPc(Res.drawable.ic_ajustes, stringResource(Res.string.ajustes_titulo))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.ajustes_titulo), style = MaterialTheme.typography.labelLarge)
        }
    }
}
