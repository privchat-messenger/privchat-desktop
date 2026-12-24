package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.app.recursos.ic_video
import androidx.compose.material3.LocalTextStyle
import es.secureaudit.privchat.escritorio.app.recursos.historias_cita
import es.secureaudit.privchat.escritorio.app.recursos.ic_galeria
import es.secureaudit.privchat.escritorio.app.recursos.attach_video
import es.secureaudit.privchat.escritorio.app.recursos.attach_gallery
import es.secureaudit.privchat.escritorio.app.recursos.voice_too_short
import es.secureaudit.privchat.escritorio.app.recursos.voice_failed
import es.secureaudit.privchat.escritorio.app.recursos.voice_needs_permission
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.msg_forward
import es.secureaudit.privchat.escritorio.app.recursos.msg_delete
import es.secureaudit.privchat.escritorio.app.recursos.delete_msg_text
import es.secureaudit.privchat.escritorio.app.recursos.delete_msg_title
import es.secureaudit.privchat.escritorio.app.recursos.ic_temporizador
import es.secureaudit.privchat.escritorio.app.recursos.ic_adjuntar
import es.secureaudit.privchat.escritorio.app.recursos.programar_cd
import es.secureaudit.privchat.escritorio.app.recursos.cd_attach
import es.secureaudit.privchat.escritorio.app.recursos.chat_seleccionados
import org.jetbrains.compose.resources.pluralStringResource
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.PointerMatcher
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.onClick
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import es.secureaudit.p2pmsg.comun.ImagenAnimada
import es.secureaudit.p2pmsg.traduccion.IndiceTraduccion
import es.secureaudit.privchat.escritorio.app.recursos.expresiones_cd
import es.secureaudit.privchat.escritorio.app.recursos.ic_expresiones
import es.secureaudit.privchat.escritorio.app.recursos.ic_enviar
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import es.secureaudit.privchat.escritorio.app.recursos.lapida_propia
import es.secureaudit.privchat.escritorio.app.recursos.lapida_ajena
import es.secureaudit.privchat.escritorio.app.recursos.lapida_moderador
import es.secureaudit.privchat.escritorio.app.recursos.chat_reply_gone
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.DrawableResource
import es.secureaudit.privchat.chat.admiteLlamadas
import es.secureaudit.privchat.chat.AttachmentUi
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.GrupoUi
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.fusionarOptimistas
import es.secureaudit.privchat.chat.mensajeAdjuntoProvisional
import es.secureaudit.privchat.chat.mensajePropioProvisional
import es.secureaudit.privchat.chat.nuevoIdDeMensaje
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.abrirEscritura
import es.secureaudit.p2pmsg.comun.absolutePath
import es.secureaudit.p2pmsg.comun.borrarRecursivo
import es.secureaudit.p2pmsg.comun.parentFile
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.p2pmsg.comun.formatearDecimales
import es.secureaudit.p2pmsg.comun.leerBytes
import es.secureaudit.p2pmsg.comun.name
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.group_hueco
import es.secureaudit.privchat.escritorio.app.recursos.miembro_sin_perfil
import es.secureaudit.privchat.escritorio.app.recursos.*
import es.secureaudit.privchat.escritorio.app.recursos.adjuntar
import es.secureaudit.privchat.escritorio.app.recursos.adjuntar_archivo
import es.secureaudit.privchat.escritorio.app.recursos.attach_camera
import es.secureaudit.privchat.escritorio.app.recursos.adjunto_continuar
import es.secureaudit.privchat.escritorio.app.recursos.adjunto_en_curso
import es.secureaudit.privchat.escritorio.app.recursos.adjunto_guardar
import es.secureaudit.privchat.escritorio.app.recursos.adjunto_guardado
import es.secureaudit.privchat.escritorio.app.recursos.adjunto_rendida
import es.secureaudit.privchat.escritorio.app.recursos.adjunto_una_vez
import es.secureaudit.privchat.escritorio.app.recursos.buscar
import es.secureaudit.privchat.escritorio.app.recursos.buscar_sin_resultados
import es.secureaudit.privchat.escritorio.app.recursos.campo_mensaje
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.chat_bloqueado_banner
import es.secureaudit.privchat.escritorio.app.recursos.chat_caducado_banner
import es.secureaudit.privchat.escritorio.app.recursos.chat_ephemeral_banner
import es.secureaudit.privchat.escritorio.app.recursos.chat_pendiente_banner
import es.secureaudit.privchat.escritorio.app.recursos.chat_pendiente_rechazada
import es.secureaudit.privchat.escritorio.app.recursos.chat_sin_sesion_banner
import es.secureaudit.privchat.escritorio.app.recursos.cita_suya
import es.secureaudit.privchat.escritorio.app.recursos.cita_tuya
import es.secureaudit.privchat.escritorio.app.recursos.cita_adjunto
import es.secureaudit.privchat.escritorio.app.recursos.chat_no_puedes_escribir
import es.secureaudit.privchat.escritorio.app.recursos.editar_aviso
import es.secureaudit.privchat.escritorio.app.recursos.group_caducado_banner
import es.secureaudit.privchat.escritorio.app.recursos.group_waiting_admin
import es.secureaudit.privchat.escritorio.app.recursos.adjunto_nombre_tamano
import es.secureaudit.privchat.escritorio.app.recursos.cd_fijado
import es.secureaudit.privchat.escritorio.app.recursos.cd_opciones_mensaje
import es.secureaudit.privchat.escritorio.app.recursos.cd_pendiente
import es.secureaudit.privchat.escritorio.app.recursos.editado
import es.secureaudit.privchat.escritorio.app.recursos.editando_etiqueta
import es.secureaudit.privchat.escritorio.app.recursos.enviar
import es.secureaudit.privchat.escritorio.app.recursos.fichero_demasiado_grande
import es.secureaudit.privchat.escritorio.app.recursos.fijados_barra
import es.secureaudit.privchat.escritorio.app.recursos.grupo_escribir_cerrado_banner
import es.secureaudit.privchat.escritorio.app.recursos.grupo_sin_adjuntos
import es.secureaudit.privchat.escritorio.app.recursos.nota_grupo_coste
import es.secureaudit.privchat.escritorio.app.recursos.grupo_solo_lectura
import es.secureaudit.privchat.escritorio.app.recursos.mensaje_opciones
import es.secureaudit.privchat.escritorio.app.recursos.programar_en_1h
import es.secureaudit.privchat.escritorio.app.recursos.programar_esta_noche
import es.secureaudit.privchat.escritorio.app.recursos.programar_manana
import es.secureaudit.privchat.escritorio.app.recursos.programar_titulo
import es.secureaudit.privchat.escritorio.app.recursos.quitar
import es.secureaudit.privchat.escritorio.app.recursos.responder_a
import es.secureaudit.privchat.escritorio.app.recursos.curacion_arreglar_ahora
import es.secureaudit.privchat.escritorio.app.recursos.panico_recibido_banda
import es.secureaudit.privchat.escritorio.app.recursos.panico_recibido_ocultar
import es.secureaudit.privchat.escritorio.app.recursos.panico_recibido_pie
import es.secureaudit.p2pmsg.comun.formatearHoraDeMensaje
import es.secureaudit.privchat.escritorio.app.recursos.ic_archivo
import es.secureaudit.privchat.escritorio.app.recursos.ic_camara
import es.secureaudit.privchat.escritorio.app.recursos.ic_escanear
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.privchat.escritorio.app.recursos.ic_calendario

/**
 * Por encima de esto, un fichero con pinta de imagen deja de tratarse como
 * foto y va por trozos: nadie manda un JPEG de 64 MB, y lo que si puede pasar
 * es que algo enorme lleve esa extension.
 */
private const val TOPE_IMAGEN = 64L * 1024 * 1024

/**
 * Y este es el tope de lo que puede ir **en memoria**, que es el unico camino
 * que hay en un grupo: el abanico cifra una copia por miembro, asi que el
 * fichero entero pasa por el heap. Sin tope, un video de 3 GB acaba en un
 * `OutOfMemoryError` que el `runCatching` se traga y no se envia nada sin que
 * nadie se entere.
 */
private const val TOPE_EN_MEMORIA = 8L * 1024 * 1024

/**
 * El panel de la derecha: una conversacion, sea con una persona o con un grupo.
 *
 * Es **el mismo compositor para los dos** a proposito. La diferencia esta en a
 * quien se le manda y en que opciones tiene la cabecera; fingir que son dos
 * pantallas distintas solo conseguiria que una de las dos se quedara atras.
 */
/** Si el chat encadena las notas de voz seguidas: todos (O172). Antes, solo los grupos. */
internal fun encadenaNotas(@Suppress("UNUSED_PARAMETER") esGrupo: Boolean): Boolean = true

/**
 * La nota que tiene que sonar sola al acabar la del adjunto [terminada]: la del mensaje siguiente, si es otro audio
 * que este aparato puede oír y está entero. Cualquier otro mensaje en medio corta la cadena.
 */
internal fun notaSiguiente(mensajes: List<MessageUi>, terminada: String, sePuedeOir: (String) -> Boolean = ::sePuedeOirAqui): AttachmentUi? {
    val i = mensajes.indexOfFirst { it.attachment?.id == terminada }
    val siguiente = if (i >= 0) mensajes.getOrNull(i + 1)?.attachment else null
    return siguiente?.takeIf { it.preparando == null && !it.enCurso && sePuedeOir(it.name) }
}

@Composable
fun Conversacion(
    servicios: ServiciosEscritorio,
    chatId: String,
    esGrupo: Boolean,
    soloLectura: Boolean,
    mensajes: List<MessageUi>,
    contacto: ContactUi? = null,
    grupo: GrupoUi? = null,
    contactos: List<ContactUi> = emptyList(),
    /** En el telefono: la cabecera lleva «Volver» y hace de barra superior. */
    alVolver: (() -> Unit)? = null,
    /** Historias (2.9.0): el chat se abre para responder en privado a un clip; la cita ya puesta. */
    respuestaInicial: MessageUi? = null,
    /** Desde la agenda de Mis notas: abrir el chat de un recordatorio o de un envio programado. */
    alAbrirChat: (String) -> Unit = {},
    /** Mis notas: abrir «Mi perfil» al tocar la cabecera. */
    alMiPerfil: (() -> Unit)? = null,
    /** §19.9 (O115): abierto desde un resultado de la lista: la búsqueda puesta y ese mensaje como actual. */
    busquedaInicial: BusquedaInicial? = null,
) {
    // La traducción de este chat (docs/diseno-traduccion-chats.md §7): lo ya
    // traducido se carga al abrir y se pinta traducido sin traducir otra vez.
    // Los nombres propios no se traducen (§8.3): el contacto, o los miembros y
    // el grupo, y el mío. En Mis notas no hay nada que traducir.
    val miNombre by androidx.compose.runtime.produceState("", servicios) {
        value = withContext(Dispatchers.IO) { runCatching { servicios.engine.miNombre() }.getOrNull().orEmpty() }
    }
    val nombresPropios = remember(contacto?.name, contacto?.nombreVisible, grupo?.nombre, grupo?.nombreOficial, grupo?.miembros, miNombre) {
        nombresProtegidos(
            contacto?.name, contacto?.nombreVisible, grupo?.nombre, grupo?.nombreOficial, miNombre,
            *(grupo?.miembros?.map { it.nombre }?.toTypedArray() ?: emptyArray()),
        )
    }
    // En Mis notas no se traduce nada, pero las notas de voz se pueden
    // transcribir, al pulsar, para buscarlas (docs/diseno-diario-notas.md §8.1).
    val traduccion = rememberTraduccionDeChat(servicios, chatId, nombresPropios, soloVoz = contacto?.esPropio == true) {
        // Las de los mensajes del chat y, en un grupo, las de las encuestas (su clave es `e:<id>`, no un mensaje).
        if (esGrupo) it.guardadas(chatId) + it.guardadasConPrefijo(IndiceTraduccion.claveEncuesta("")) else it.guardadas(chatId)
    }
    val cuadernos = remember(chatId) { if (contacto?.esPropio == true) CuadernosDeNotas() else null }
    CompositionLocalProvider(LocalTraduccionChat provides traduccion, LocalCuadernos provides cuadernos) {
        DialogoDescargarIdioma(traduccion)
        ConversacionDentro(
            servicios, chatId, esGrupo, soloLectura, mensajes, contacto, grupo, contactos, alVolver, respuestaInicial, alAbrirChat,
            busquedaInicial, alMiPerfil,
        )
    }
}

/** La conversación en sí; [Conversacion] le pone alrededor la traducción del chat. */
@Composable
private fun ConversacionDentro(
    servicios: ServiciosEscritorio,
    chatId: String,
    esGrupo: Boolean,
    soloLectura: Boolean,
    mensajes: List<MessageUi>,
    contacto: ContactUi?,
    grupo: GrupoUi?,
    contactos: List<ContactUi>,
    alVolver: (() -> Unit)?,
    respuestaInicial: MessageUi?,
    alAbrirChat: (String) -> Unit,
    busquedaInicial: BusquedaInicial?,
    alMiPerfil: (() -> Unit)?,
) {
    // Fallo 114 (docs/implementacion.md §4.126): la burbuja propia se pinta al
    // pulsar, con su id definitivo, antes de que el motor cifre y guarde; la
    // fila guardada con ese id la sustituye sin duplicado.
    val optimistas = remember(chatId) { mutableStateListOf<MessageUi>() }
    val guardados = mensajes
    // Todas, con las provisionales. Lo que la lista pinta es [mensajes], mas abajo: estas, o solo las de un dia del diario.
    val todas: List<MessageUi> = remember(guardados, optimistas.toList()) { fusionarOptimistas(guardados, optimistas) }
    LaunchedEffect(guardados) {
        if (optimistas.isNotEmpty()) {
            val ids = guardados.mapTo(HashSet()) { it.id }
            optimistas.removeAll { it.id in ids }
        }
    }
    // §14.9 de las llamadas en grupo: con un chat abierto, las notas de voz
    // seguidas suenan una detras de otra. Al terminar una, si el mensaje
    // siguiente es otra nota que se puede oir aqui, empieza sola; un mensaje
    // de otro tipo corta la cadena, como en Android. Desde O172 (29-11), en
    // cualquier chat y no solo en los grupos: Android lo hace en todos desde
    // el 05-09.
    if (encadenaNotas(esGrupo)) {
        val listaActual by rememberUpdatedState(todas)
        val ambitoCadena = rememberCoroutineScope()
        androidx.compose.runtime.DisposableEffect(chatId) {
            val anterior = Reproduccion.alTerminar
            val propio: (String) -> Unit = { id ->
                val siguiente = notaSiguiente(listaActual, id)
                if (siguiente != null) {
                    ambitoCadena.launch {
                        val bytes = withContext(Dispatchers.IO) {
                            runCatching {
                                val s = es.secureaudit.p2pmsg.comun.SumideroEnMemoria()
                                servicios.engine.copiarAdjuntoA(siguiente.id, s)
                                s.toByteArray()
                            }.getOrNull()
                        }
                        // Solo si nadie ha puesto otra cosa a sonar mientras cargaba.
                        if (bytes != null && !Reproduccion.sonando) Reproduccion.sonar(siguiente.id, bytes, siguiente.name.endsWith(".c2"))
                    }
                }
            }
            Reproduccion.alTerminar = propio
            onDispose { if (Reproduccion.alTerminar === propio) Reproduccion.alTerminar = anterior }
        }
    }
    // El borrador del chat (§4.125): lo escrito y no enviado sigue al volver.
    var texto by remember(chatId) { mutableStateOf(runCatching { servicios.estadoChats.de(chatId).borrador }.getOrDefault("")) }
    GuardarBorradorPc(servicios, chatId, texto)
    var respondiendo by remember(chatId, respuestaInicial) { mutableStateOf(respuestaInicial) }
    var editando by remember(chatId) { mutableStateOf<MessageUi?>(null) }
    var busqueda by remember(chatId) { mutableStateOf(busquedaInicial?.consulta) }
    var menuDe by remember(chatId) { mutableStateOf<String?>(null) }
    // Lo local del chat que tambien tiene Android: fondo (ajuste), nota (EstadoChat) y la galeria.
    // Fondo y nota, de la base FUERA del hilo de la interfaz (2.24.0,
    // diagnóstico §3.4.5): la conversación se pinta en el primer fotograma y
    // estos dos llegan un instante después. Solo se ponen si nadie los ha
    // cambiado mientras tanto.
    var fondo by remember(chatId) { mutableStateOf<String?>(null) }
    var nota by remember(chatId) { mutableStateOf("") }
    LaunchedEffect(chatId) {
        val (f, n) = withContext(Dispatchers.IO) {
            runCatching { FondosChat.leer(servicios.ajustes, chatId) }.getOrNull() to
                runCatching { servicios.ajustes.estadoDeChats()[chatId]?.nota }.getOrNull().orEmpty()
        }
        if (fondo == null) fondo = f
        if (nota.isEmpty()) nota = n
    }
    var galeria by remember(chatId) { mutableStateOf(false) }
    val ambitoLocal = rememberCoroutineScope()
    var eliminando by remember(chatId) { mutableStateOf<Pair<MessageUi, Boolean>?>(null) }
    var recordando by remember(chatId) { mutableStateOf<MessageUi?>(null) }
    // Mis notas (docs/diseno-calendario-notas.md): el chat con uno mismo es
    // tambien la agenda. Todo local: nada de esto sale del equipo.
    val esNotas = contacto?.esPropio == true
    var enAgenda by remember(chatId) { mutableStateOf(esNotas && UltimaPestana.agenda) }
    // El diario de Mis notas (docs/diseno-diario-notas.md §3.1): la pestaña de en medio.
    var enDiario by remember(chatId) { mutableStateOf(esNotas && !UltimaPestana.agenda && UltimaPestana.diario) }
    val estadoDiario = rememberEstadoDiario()
    val irAPestana: (Int) -> Unit = { p ->
        if (p == 1 && !enDiario) estadoDiario.alEntrar()
        enDiario = p == 1
        enAgenda = p == 2
        UltimaPestana.diario = p == 1
        UltimaPestana.agenda = p == 2
    }
    var fechandoBorrador by remember(chatId) { mutableStateOf(false) }
    var fechando by remember(chatId) { mutableStateOf<MessageUi?>(null) }
    var saltarA by remember(chatId) { mutableStateOf<String?>(null) }
    /** Un enlace tocado en un mensaje (O14): pasa siempre por el aviso. */
    var enlaceAbierto by remember(chatId) { mutableStateOf<String?>(null) }
    /** Para «enviando…/enviado» en los primeros minutos (O19). */
    val ahoraSegundos = rememberAhoraSegundosPc()
    val etiquetas = remember(todas, esNotas) {
        if (esNotas) runCatching { servicios.engine.etiquetasAgenda() }.getOrDefault(emptyList()) else emptyList()
    }
    fun enFondoLocal(bloque: () -> Unit) {
        ambitoLocal.launch { withContext(Dispatchers.IO) { runCatching(bloque) } }
    }
    // El diario de Mis notas: lo que guarda aparte de las notas (animo, respuesta, ajustes).
    val diario: DiarioDeNotas? = if (esNotas) {
        val estadoMotor by servicios.engine.state.collectAsState()
        diarioDeNotas(servicios, estadoMotor, chatId) { enFondoLocal(it) }
    } else {
        null
    }
    /**
     * La pagina del dia del diario (§3.2) es esta misma lista con las mismas
     * burbujas y la misma caja de escribir, pero solo con lo guardado ese dia.
     * null = no se esta en ella. [todas] es la lista entera, para la agenda,
     * el año y el mapa de actividad.
     */
    val diaDelDiario: es.secureaudit.privchat.agenda.Fecha? = if (diario != null && enDiario && estadoDiario.vista == 0) estadoDiario.dia else null
    // Los cuadernos (docs/diseno-diario-notas.md §8.2): el filtro de Notas y de
    // la página del día. 0 = todas. Lo que se escribe con uno abierto entra en él.
    var cuaderno by remember(chatId) { mutableStateOf(0) }
    var encuadernando by remember(chatId) { mutableStateOf<MessageUi?>(null) }
    LocalCuadernos.current?.let { c ->
        androidx.compose.runtime.SideEffect {
            c.nombres = etiquetas
            c.alElegir = { encuadernando = it }
        }
    }
    val hayCuadernos = esNotas && (cuaderno != 0 || todas.any { it.etiqueta != 0 })
    val cuadernoVisto = if (esNotas && !enAgenda && (!enDiario || estadoDiario.vista == 0)) cuaderno else 0
    androidx.compose.runtime.DisposableEffect(chatId, cuadernoVisto) {
        servicios.engine.cuadernoAbierto = cuadernoVisto
        onDispose { servicios.engine.cuadernoAbierto = 0 }
    }
    @Suppress("NAME_SHADOWING")
    val mensajes: List<MessageUi> = remember(todas, diaDelDiario, diario?.dias, cuadernoVisto) {
        val base = if (diaDelDiario == null) todas else notasDelDia(todas, diaDelDiario, diario?.dias?.get(diaDelDiario)?.respuesta)
        if (cuadernoVisto == 0) base else base.filter { it.etiqueta == cuadernoVisto }
    }
    var reenviando by remember(chatId) { mutableStateOf<List<MessageUi>?>(null) }
    // El modo de seleccion de Android: varios mensajes marcados para reenviarlos en orden o borrarlos.
    var seleccionados by remember(chatId) { mutableStateOf<Set<String>>(emptySet()) }
    var borrandoSeleccion by remember(chatId) { mutableStateOf(false) }
    var privado by remember(chatId) { mutableStateOf<MessageUi?>(null) }
    // Se pulsó en el chat de un grupo el nombre de alguien que no es contacto: se dice, con el nombre con que sale ahí.
    var miembroSinPerfil by remember(chatId) { mutableStateOf<String?>(null) }
    /** «Reenviar a…» (O52): un mensaje mío del grupo, otra vez cifrado para un solo miembro. */
    var reenviandoCopia by remember(chatId) { mutableStateOf<MessageUi?>(null) }
    // El visor de fotos de Android: todas las de la conversacion, empezando por la tocada.
    var viendoFoto by remember(chatId) { mutableStateOf<String?>(null) }
    // Y el de videos (O87), como `viendoVideo` de ui/ChatScreen.kt: todos los
    // de la conversacion, empezando por el tocado en la burbuja o en la galeria.
    var viendoVideo by remember(chatId) { mutableStateOf<AttachmentUi?>(null) }
    /** «Responder con video» del visor: la grabadora con la camara frontal, como Android. */
    var respondiendoConVideo by remember(chatId) { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    val lista = rememberLazyListState()
    /** Ajustes → Apariencia: sin animaciones si se han reducido (o lo pide el sistema). */
    val reducidas = animacionesReducidas()
    // Los titulos de los dialogos del sistema tambien son interfaz: salen de
    // los recursos, no del codigo.
    val tituloGuardar = stringResource(Res.string.adjunto_guardar)

    // §18.5 (O106, 15-11): buscar ya NO filtra. La conversación entera sigue a
    // la vista y se salta de coincidencia en coincidencia, con contexto, como
    // en Android y WhatsApp. Sin mayúsculas ni tildes; texto, pie y archivo.
    val filtrados = mensajes
    /** Si la lista ya se ha colocado una vez (al abrir no se desplaza desde dos sitios a la vez). */
    val yaPintado = remember(chatId) { booleanArrayOf(false) }
    val consultaBusqueda = remember(busqueda) { normalizarBusqueda(busqueda.orEmpty().trim()) }
    // En Mis notas, lo transcrito de las notas de voz también se busca (docs/diseno-diario-notas.md §8.1).
    val vozDeNotas = LocalTraduccionChat.current?.takeIf { esNotas }
    LaunchedEffect(vozDeNotas, chatId) { vozDeNotas?.cargarTranscritas(chatId) }
    val coincidencias = remember(mensajes, consultaBusqueda, vozDeNotas?.transcritas?.size) {
        if (consultaBusqueda.isEmpty()) emptyList()
        else mensajes.indices.filter { coincideBusqueda(mensajes[it], consultaBusqueda, vozDeNotas?.transcritas?.get(mensajes[it].id)?.texto) }
    }
    // Empieza por la más reciente; ↑ va a la anterior (más antigua). Desde un
    // resultado de la lista (O115), por el mensaje tocado.
    fun indiceDe(b: BusquedaInicial?): Int? = b?.msgId?.let { id -> coincidencias.indexOfFirst { mensajes[it].id == id }.takeIf { it >= 0 } }
    var actualBusqueda by remember(chatId, consultaBusqueda) {
        mutableStateOf(busquedaInicial?.takeIf { normalizarBusqueda(it.consulta.trim()) == consultaBusqueda }.let(::indiceDe) ?: Int.MAX_VALUE)
    }
    LaunchedEffect(busquedaInicial) {
        val b = busquedaInicial ?: return@LaunchedEffect
        if (busqueda != b.consulta) busqueda = b.consulta
        else indiceDe(b)?.let { actualBusqueda = it }
    }
    val actualVisible = if (coincidencias.isEmpty()) 0 else actualBusqueda.coerceIn(0, coincidencias.lastIndex)
    val idActualBusqueda = coincidencias.getOrNull(actualVisible)?.let { mensajes[it].id }
    /** El mensaje que destella un momento al saltar a él (búsqueda, cita o fecha). */
    var destello by remember(chatId) { mutableStateOf<String?>(null) }
    var eligiendoFechaBusqueda by remember(chatId) { mutableStateOf(false) }
    var avisoFechaBusqueda by remember(chatId) { mutableStateOf(false) }
    val fijados = mensajes.filter { it.fijado }
    // «Mensajes nuevos» (punto 10), con la cuenta de ui/ChatScreen.kt: cuantos
    // habia sin leer al abrir, congelado en la primera composicion porque
    // markRead los pone a cero enseguida; el corte va en el primero de ellos.
    val noLeidosAlEntrar = remember(chatId) { contacto?.unread ?: grupo?.unread ?: 0 }
    val primerNoLeido = remember(mensajes, noLeidosAlEntrar) {
        if (noLeidosAlEntrar <= 0) null
        else mensajes.filter { !it.outgoing }.let { entrantes -> entrantes.getOrNull(entrantes.size - noLeidosAlEntrar)?.id }
    }
    // §18.6 (O107, 15-11): fotos seguidas del mismo remitente en una burbuja.
    // Solo pintado: la lista sigue teniendo un elemento por mensaje (los de
    // dentro del álbum, vacíos), y los saltos van al primero del álbum.
    val cabezaAlbum = remember(filtrados, primerNoLeido) { agruparAlbumes(filtrados, setOfNotNull(primerNoLeido)) }
    fun alPrimeroDelAlbum(i: Int): Int = cabezaAlbum.getOrElse(i) { i }

    // Abrir una conversacion la marca leida. Sin esto el globo de sin leer no
    // se apaga **jamas**, y acaba diciendo 47 en una conversacion que se acaba
    // de leer entera.
    LaunchedEffect(chatId, mensajes.size) {
        withContext(Dispatchers.IO) { runCatching { servicios.engine.markRead(chatId) } }
    }

    // Al llegar algo nuevo, abajo. Sin esto hay que arrastrar la barra cada vez,
    // que es el detalle que hace que un chat se sienta roto.
    LaunchedEffect(chatId, mensajes.size) {
        if (diaDelDiario != null && !yaPintado[0]) {
            // Se abre por una pagina del diario: se lee desde arriba.
            yaPintado[0] = true
            return@LaunchedEffect
        }
        yaPintado[0] = true
        if (filtrados.isNotEmpty() && consultaBusqueda.isEmpty()) {
            lista.scrollToItem(filtrados.lastIndex)
            // Los textos de los recursos llegan un fotograma despues y las
            // burbujas crecen: la lista se quedaba unos pixeles corta y el
            // «bajar al final» tapaba el ultimo mensaje nada mas abrir (visto
            // en ChatGestosPcTest). Se vuelve a bajar del todo, hasta el final.
            repeat(3) {
                androidx.compose.runtime.withFrameNanos { }
                lista.scrollToItem(filtrados.lastIndex, Int.MAX_VALUE)
            }
        }
    }
    // Pegado al final. Lo que sale debajo de una burbuja un rato después de
    // pintarla (el chip «Traducir del…», una transcripción, «Escuchar la
    // traducción») hace crecer la lista: quien estaba abajo del todo se quedaba
    // unos renglones corto, con el «bajar al final» encima del último mensaje
    // (ChatGestosPcTest lo veía tres de cada cuatro veces). Si la lista estaba
    // al final y deja de estarlo **sin haberse movido** y sin que cambie el
    // alto de la ventana, es que ha crecido por abajo: se vuelve al final.
    // Subir a mano, buscar o saltar a un mensaje mueven la lista y no cuentan.
    val buscandoAhora by rememberUpdatedState(consultaBusqueda.isNotEmpty())
    LaunchedEffect(chatId) {
        var antes: SitioLista? = null
        snapshotFlow {
            SitioLista(lista.firstVisibleItemIndex, lista.firstVisibleItemScrollOffset, lista.layoutInfo.viewportSize.height, lista.canScrollForward)
        }.collect { ahora ->
            val a = antes
            antes = ahora
            if (a != null && !a.quedaAbajo && ahora.quedaAbajo && !buscandoAhora &&
                a.indice == ahora.indice && a.desplazamiento == ahora.desplazamiento && a.alto == ahora.alto
            ) {
                // Nunca dentro de la pasada de medida que lo ha hecho crecer
                // (reventaba con «performMeasureAndLayout called during measure
                // layout»): al fotograma siguiente, y solo si sigue sin moverse.
                androidx.compose.runtime.withFrameNanos { }
                val n = lista.layoutInfo.totalItemsCount
                if (n > 0 && lista.canScrollForward &&
                    lista.firstVisibleItemIndex == ahora.indice && lista.firstVisibleItemScrollOffset == ahora.desplazamiento
                ) {
                    lista.scrollToItem(n - 1, Int.MAX_VALUE)
                }
            }
        }
    }
    // Otra pagina del diario se lee desde arriba; de vuelta en Notas, lo ultimo (o la nota que se toco, mas abajo).
    val ultimoDiaPintado = remember(chatId) { arrayOfNulls<es.secureaudit.privchat.agenda.Fecha>(1) }
    LaunchedEffect(diaDelDiario) {
        val antes = ultimoDiaPintado[0]
        ultimoDiaPintado[0] = diaDelDiario
        // Al abrir no: la lista aun no se ha medido y ya la coloca el efecto de arriba.
        if (antes == diaDelDiario || !yaPintado[0]) return@LaunchedEffect
        if (diaDelDiario != null) {
            androidx.compose.runtime.withFrameNanos { }
            lista.scrollToItem(0)
        } else if (antes != null && saltarA == null && filtrados.isNotEmpty()) {
            androidx.compose.runtime.withFrameNanos { }
            lista.scrollToItem(filtrados.lastIndex, Int.MAX_VALUE)
        }
    }
    // Desde la agenda, «ir al mensaje»: a esa nota, en la pestaña del chat.
    LaunchedEffect(saltarA, enAgenda, enDiario) {
        val id = saltarA ?: return@LaunchedEffect
        if (enAgenda || enDiario) return@LaunchedEffect
        val i = filtrados.indexOfFirst { it.id == id }.let { if (it >= 0) alPrimeroDelAlbum(it) else it }
        if (i >= 0) {
            lista.irA((i - 1).coerceAtLeast(0), reducidas)
            destello = filtrados[i].id
        }
        saltarA = null
    }
    // §18.5: a cada coincidencia, con un mensaje de contexto encima, y destello.
    LaunchedEffect(idActualBusqueda) {
        val id = idActualBusqueda ?: return@LaunchedEffect
        val i = filtrados.indexOfFirst { it.id == id }.let { if (it >= 0) alPrimeroDelAlbum(it) else it }
        if (i >= 0) {
            lista.irA((i - 1).coerceAtLeast(0), reducidas)
            destello = filtrados[i].id
        }
    }
    LaunchedEffect(destello) {
        if (destello == null) return@LaunchedEffect
        kotlinx.coroutines.delay(1600)
        destello = null
    }

    /**
     * 2.24.0: un adjunto propio con su burbuja provisional en el acto; [envio]
     * corre fuera del hilo de la interfaz con el id de la burbuja. Lo usan el
     * compositor y «Responder con video» del visor (O87).
     */
    /**
     * §18.3 (O103, 15-11): varios adjuntos de una vez, con sus burbujas
     * provisionales en el acto y en el orden elegido; [envio] corre fuera del
     * hilo de la interfaz **de uno en uno y en orden**, para que la
     * conversación los guarde como se eligieron. Uno que falle tiene su
     * «Reintentar» y «Borrar», y no para a los demás.
     */
    fun adjuntarVariosProvisional(
        items: List<Pair<String, Long>>,
        tipo: TipoEnvioPc,
        envio: (indice: Int, id: String) -> Unit,
    ) {
        if (items.isEmpty()) return
        val ids = items.map { nuevoIdDeMensaje() }
        val indice = mensajes.size
        val ahora = es.secureaudit.p2pmsg.comun.ahoraMs() / 1000.0
        items.forEachIndexed { i, (nombre, tamano) ->
            optimistas.add(mensajeAdjuntoProvisional(ids[i], nombre, tamano, "", ahora + i / 1000.0, preparando = -1f))
        }
        if (busqueda.isNullOrBlank()) lista.requestScrollToItem(indice + items.size - 1)
        fun marcar(id: String, estado: MessageState) {
            val i = optimistas.indexOfFirst { it.id == id }
            if (i >= 0) optimistas[i] = optimistas[i].copy(state = estado)
        }
        fun fallo(i: Int, id: String) {
            marcar(id, MessageState.FAILED)
            FallosDeEnvioPc.tipos[id] = tipo
            FallosDeEnvioPc.acciones[id] = Pair(
                {
                    FallosDeEnvioPc.acciones.remove(id); FallosDeEnvioPc.tipos.remove(id); marcar(id, MessageState.PENDING)
                    ambitoLocal.launch {
                        val ok = withContext(Dispatchers.IO) { runCatching { envio(i, id) }.isSuccess }
                        if (!ok) fallo(i, id)
                    }
                },
                { FallosDeEnvioPc.acciones.remove(id); FallosDeEnvioPc.tipos.remove(id); optimistas.removeAll { it.id == id } },
            )
        }
        ambitoLocal.launch {
            ids.forEachIndexed { i, id ->
                val ok = withContext(Dispatchers.IO) { runCatching { envio(i, id) }.isSuccess }
                if (!ok) fallo(i, id)
            }
        }
    }

    fun adjuntarProvisional(nombre: String, tamano: Long, tipo: TipoEnvioPc, envio: (id: String) -> Unit) {
        adjuntarVariosProvisional(listOf(nombre to tamano), tipo) { _, id -> envio(id) }
    }

    // §18 (O101/O102, 15-11): el perfil del contacto. Las banderas de sus
    // diálogos las comparte con la cabecera, que sigue compuesta debajo.
    val acciones = rememberAccionesChatPc(chatId)
    val perfilAbierto = tienePerfil(contacto, esGrupo) && acciones.perfil
    // §19.7 (O113): el perfil del grupo, en el mismo sitio que el del contacto.
    val perfilGrupoAbierto = esGrupo && grupo != null && acciones.perfil
    val abrirMiembro: (String) -> Unit = { peerId -> PerfilAlAbrir.chatId = peerId; alAbrirChat(peerId) }
    // Mis notas (diario, §5.5): arrastrar archivos o texto desde fuera los
    // guarda como notas, con las mismas reglas que adjuntarlos a mano.
    var soltando by remember { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxSize()) {
    Box(
        modifier = Modifier.weight(1f).fillMaxHeight().zonaDeSoltar(
            activa = esNotas && !soloLectura,
            alEncima = { soltando = it },
            alSoltar = { llegado -> ambito.launch { withContext(Dispatchers.IO) { guardarSoltado(servicios, chatId, llegado) } } },
        ),
    ) {
    if (soltando) AvisoDeSoltar()
    Column(modifier = Modifier.fillMaxSize()) {
        if (seleccionados.isNotEmpty()) {
            BarraSeleccion(
                cuantos = seleccionados.size,
                alCancelar = { seleccionados = emptySet() },
                alReenviar = {
                    // En orden de conversacion; la foto de un solo uso no se reenvia.
                    reenviando = mensajes.filter { it.id in seleccionados && it.attachment?.unaVez != true && it.attachment?.enCurso != true }
                },
                alBorrar = { borrandoSeleccion = true },
            )
        } else if (busqueda != null) {
            BarraBusquedaChat(
                consulta = busqueda.orEmpty(),
                alCambiar = { busqueda = it },
                total = coincidencias.size,
                actual = actualVisible,
                alAnterior = { if (coincidencias.isNotEmpty()) actualBusqueda = (actualVisible - 1).coerceAtLeast(0) },
                alSiguiente = { if (coincidencias.isNotEmpty()) actualBusqueda = (actualVisible + 1).coerceAtMost(coincidencias.lastIndex) },
                alCerrar = { busqueda = null },
                alCalendario = { eligiendoFechaBusqueda = true },
            )
        } else {
        CabeceraChat(
            servicios = servicios,
            chatId = chatId,
            esGrupo = esGrupo,
            contacto = contacto,
            grupo = grupo,
            porVenir = if (esNotas) mensajes.count { it.agenda != null && it.agenda?.hecha == null } else 0,
            alMiPerfil = alMiPerfil,
            buscando = busqueda != null,
            alBuscar = { busqueda = if (busqueda == null) "" else null },
            contactos = contactos,
            alVolver = alVolver,
            alGaleria = { galeria = true },
            fondo = fondo,
            alCambiarFondo = { token ->
                fondo = token
                ambitoLocal.launch {
                    withContext(Dispatchers.IO) {
                        runCatching { servicios.ajustes.setSetting(FondosChat.clave(chatId), token.orEmpty()) }
                    }
                }
            },
            nota = nota,
            alCambiarNota = { texto ->
                nota = texto
                ambitoLocal.launch {
                    withContext(Dispatchers.IO) {
                        runCatching { servicios.ajustes.setEstadoChat(chatId) { it.copy(nota = texto) } }
                    }
                }
            },
            acciones = acciones,
            // §14.2: si hay una llamada viva en este grupo a la que se pueda entrar, el teléfono se une a ella.
            salaActiva = if (esGrupo) ({ salaAjenaActiva(mensajes, { servicios.salas.puedoVolver(it) }, { servicios.salas.sinRespuesta(it) }) }) else null,
        )
        }
        if (contacto != null && !esGrupo && servicios.mediosLlamada != null && contacto.admiteLlamadas()) {
            BandaInvitacionLlamadas(servicios, chatId, contacto.name)
        }
        if (esNotas) {
            PestanasDeNotas(if (enDiario) 1 else if (enAgenda) 2 else 0, irAPestana)
        }
        if (diario != null && enDiario) BarraDelDiario(estadoDiario, diario)
        if (hayCuadernos && !enAgenda && (!enDiario || estadoDiario.vista == 0)) {
            FiltroDeCuadernos(cuaderno, etiquetas) { cuaderno = it }
        }
        encuadernando?.let { nota ->
            DialogoCuaderno(
                actual = nota.etiqueta,
                nombres = etiquetas,
                onElegir = { e -> enFondoLocal { servicios.engine.ponerCuaderno(nota.id, e) } },
                onDismiss = { encuadernando = null },
            )
        }
        val sueltosDelDiario = if (diario != null && enDiario) {
            val estadoMotor by servicios.engine.state.collectAsState()
            remember(estadoMotor) { servicios.engine.sueltosDeAgenda() }
        } else {
            emptyList()
        }
        // Una nota tocada en la pagina del dia: a su burbuja, en Notas.
        val irANotaDesdeElDiario: (String) -> Unit = { id ->
            saltarA = id
            irAPestana(0)
        }
        if (diario != null && enDiario && estadoDiario.vista != 0) {
            VistasDelDiario(
                estado = estadoDiario,
                notas = todas,
                sueltos = sueltosDelDiario,
                diario = diario,
                onMesDeAgenda = { mes ->
                    UltimaPestana.mesDeAgenda = mes
                    irAPestana(2)
                },
                modifier = Modifier.weight(1f),
            )
        } else if (esNotas && enAgenda) {
            val estadoMotor by servicios.engine.state.collectAsState()
            PantallaAgenda(
                notas = todas,
                sueltos = remember(estadoMotor) { servicios.engine.sueltosDeAgenda() },
                etiquetas = etiquetas,
                nombreDeChat = { id ->
                    if (id == chatId) contacto?.name.orEmpty()
                    else estadoMotor.contact(id)?.name ?: estadoMotor.grupo(id)?.nombre.orEmpty()
                },
                // En el iPhone el aviso con la app cerrada es generico; en un
                // PC solo hay aviso con la ventana abierta. Se dice (Apendice B).
                conPin = false,
                notaDeCabecera = stringResource(if (enTelefono) Res.string.agenda_iphone_cerrada else Res.string.agenda_solo_abierto),
                onEtiqueta = { i, nombre -> enFondoLocal { servicios.engine.setEtiquetaAgenda(i, nombre) } },
                acciones = AccionesAgenda(
                    onNueva = { t, datos -> enFondoLocal { servicios.engine.guardarNotaConFecha(t, datos) } },
                    onFecha = { id, datos -> enFondoLocal { servicios.engine.ponerFecha(id, datos) } },
                    onQuitarFecha = { id -> enFondoLocal { servicios.engine.quitarFecha(id) } },
                    onHecha = { id, hecha, ocurrencia -> enFondoLocal { servicios.engine.marcarHecha(id, hecha, ocurrencia) } },
                    onSaltar = { id, ocurrencia -> enFondoLocal { servicios.engine.saltarOcurrencia(id, ocurrencia) } },
                    onPosponer = { id, hasta -> enFondoLocal { servicios.engine.posponerAviso(id, hasta) } },
                    onQuitarPendiente = { id -> enFondoLocal { servicios.engine.setMensajePendiente(id, false) } },
                    onQuitarRecordatorio = { id -> enFondoLocal { servicios.engine.setRecordatorio(id, null) } },
                    onBorrar = { id -> enFondoLocal { servicios.engine.deleteMessage(id) } },
                    onIrA = { otro, msgId ->
                        if (otro == null || otro == chatId) {
                            irAPestana(0)
                            saltarA = msgId
                        } else {
                            alAbrirChat(otro)
                        }
                    },
                ),
                modifier = Modifier.weight(1f),
            )
        } else {
        // De donde salio el contacto y el empujon a verificar, como en Android.
        // §18 (O102): la procedencia ya no va aquí, va al perfil; el empujón a verificar, sí.
        if (contacto != null && !esGrupo && !esNotas) AvisosDeContacto(servicios, contacto, conOrigen = false)
        // El orden de ui/ChatScreen.kt (O51): los avisos, la curación en medio,
        // y después la nota y los fijados.
        Avisos(servicios, chatId, contacto, grupo) {
            // 2.24.0 (docs/diseno-recuperacion-invisible.md §6): T2 con T3, T4 y el resultado de T5.
            if (contacto != null && !esGrupo && !esNotas) BandasCuracionPc(servicios, contacto, ambito)
        }
        if (nota.isNotBlank()) BarraNota(nota) { }
        if (fijados.isNotEmpty()) BarraFijados(fijados)
        // El fondo elegido en la cabecera se pinta aqui, detras de la lista,
        // como en Android (fallo 94: el token se guardaba y nadie lo pintaba).
        // O97 (14-11): y también bajo la barra de escribir, que flota sobre él.
        Column(Modifier.weight(1f).fillMaxWidth().fondoDeChatConDefecto(fondo)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        // El ancho de la burbuja (punto 3 y P5 de docs/diseno-apariencia.md):
        // 300 dp en el telefono, como Android; en el PC, el 70 % del panel con
        // un tope de 480 dp.
        val anchoBurbuja = if (enTelefono) 300.dp else (maxWidth * 0.7f).coerceAtMost(480.dp)
        Column(modifier = Modifier.fillMaxSize()) {
            // 16 dp arriba y abajo como el `contentPadding` de ui/ChatScreen.kt,
            // menos los 3 dp que ya lleva cada fila de burbuja.
            LazyColumn(state = lista, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 13.dp)) {
                // La conversacion vacia en tarjeta, como `EmptyConversation`
                // (ui/ChatScreen.kt) y el vacio de ui/GrupoChatScreen.kt.
                if (mensajes.isEmpty() && busqueda.isNullOrBlank()) {
                    item {
                        when {
                            diaDelDiario != null && diario != null ->
                                CabeceraDelDia(estadoDiario, todas, sueltosDelDiario, diario, hayNotas = false, onIrA = irANotaDesdeElDiario)
                            esNotas -> TarjetaVaciaChat(Res.drawable.ic_notas, stringResource(Res.string.notas_vacio))
                            esGrupo -> TarjetaVaciaChat(Res.drawable.ic_grupo, stringResource(Res.string.group_empty))
                            else -> TarjetaVaciaChat(Res.drawable.ic_candado, stringResource(Res.string.chat_empty))
                        }
                    }
                }
                itemsIndexed(filtrados) { i, m ->
                    // §18.6: una foto de dentro de un álbum la pinta el primero.
                    if (alPrimeroDelAlbum(i) != i) return@itemsIndexed
                    var finAlbum = i
                    while (finAlbum + 1 < filtrados.size && cabezaAlbum[finAlbum + 1] == i) finAlbum++
                    val album = if (finAlbum > i) filtrados.subList(i, finAlbum + 1) else emptyList()
                    // El separador de dia va **antes** del primer mensaje de
                    // cada dia: es lo que hace que una conversacion larga se
                    // pueda leer hacia atras.
                    val anterior = filtrados.getOrNull(i - 1)
                    if (diaDelDiario != null && diario != null) {
                        // La pagina del dia: su cabecera en vez del separador, tambien dentro del item.
                        if (i == 0) CabeceraDelDia(estadoDiario, todas, sueltosDelDiario, diario, hayNotas = true, onIrA = irANotaDesdeElDiario)
                    } else if (anterior == null || diaDe(anterior.createdAt) != diaDe(m.createdAt)) {
                        SeparadorFecha(etiquetaDeDia(m.createdAt))
                    }
                    // «Mensajes nuevos» donde lo dejaste, justo despues del dia,
                    // como en ui/ChatScreen.kt. Buscando no: la lista no es la conversacion.
                    if (m.id == primerNoLeido && busqueda.isNullOrBlank()) SeparadorNuevos()
                    // 2.15 (docs/diseno-grupos-200.md §3.4): al llegar faltaba
                    // el anterior de este autor; se va solo cuando llega.
                    if (m.hueco) SeparadorFecha(stringResource(Res.string.group_hueco, m.remitenteNombre ?: "?"))
                    // T1 en su sitio: entre el último mensaje anterior a la restauración y el primero posterior.
                    val restablecidaEn = contacto?.curacion?.restablecidaEn
                    if (!esGrupo && restablecidaEn != null && restablecidaEn <= m.createdAt &&
                        (anterior == null || restablecidaEn > anterior.createdAt)
                    ) {
                        LineaRestablecidaPc()
                    }
                    // La tarjeta de una llamada de grupo (docs/diseno-llamadas-grupo-y-directos.md
                    // §14.3) es una línea de sistema con su «Unirse», no una burbuja:
                    // ni se responde, ni se reenvía, ni se selecciona.
                    if (m.sala != null) {
                        TarjetaSalaPc(servicios, chatId, grupo, contactos, m)
                        return@itemsIndexed
                    }
                    Burbuja(
                        servicios = servicios,
                        m = m,
                        esGrupo = esGrupo,
                        alAutor = if (esGrupo) { { peerId, nombre -> if (miembroConPerfil(contactos, peerId)) abrirMiembro(peerId) else miembroSinPerfil = nombre } } else null,
                        nombreContacto = contacto?.name.orEmpty(),
                        autorCitado = m.cita?.let { c ->
                            mensajes.firstOrNull { it.id == c.id }?.remitenteNombre
                        },
                        chatId = chatId,
                        grupo = grupo,
                        menuAbierto = menuDe == m.id,
                        alAbrirMenu = { menuDe = m.id },
                        alCerrarMenu = { menuDe = null },
                        onResponder = { respondiendo = it },
                        onEnlace = { enlaceAbierto = it },
                        onIrACita = { saltarA = it },
                        onReaccionar = { emoji ->
                            enFondoLocal {
                                if (esGrupo) servicios.engine.reaccionarEnGrupo(chatId, m.id, emoji)
                                else servicios.engine.reaccionar(chatId, m.id, emoji)
                            }
                        },
                        ahoraSegundos = ahoraSegundos,
                        onEditar = { editando = it; texto = it.body },
                        onReenviar = { reenviando = listOf(it) },
                        seleccionActiva = seleccionados.isNotEmpty(),
                        seleccionado = m.id in seleccionados,
                        onAlternarSeleccion = { seleccionados = if (m.id in seleccionados) seleccionados - m.id else seleccionados + m.id },
                        onSeleccionar = { seleccionados = setOf(it.id) },
                        onEliminar = { msg, todos -> eliminando = msg to todos },
                        onRecordatorio = { recordando = it },
                        esNotas = esNotas,
                        onFecha = { fechando = it },
                        onHecha = { id, hecha, ocurrencia -> enFondoLocal { servicios.engine.marcarHecha(id, hecha, ocurrencia) } },
                        onCasilla = { id, linea -> enFondoLocal { servicios.engine.alternarCasilla(id, linea) } },
                        onReenviarCopia = { reenviandoCopia = it },
                        onPrivado = { msg ->
                            // El motor ya sabe hacerlo: se le manda al peer_id
                            // del remitente, no al grupo.
                            privado = msg
                        },
                        onVerFoto = { viendoFoto = it.id },
                        onVerVideo = { viendoVideo = it },
                        anchoMaximo = anchoBurbuja,
                        resaltar = if (consultaBusqueda.isNotEmpty() && (album.ifEmpty { listOf(m) }).any { coincideBusqueda(it, consultaBusqueda) }) consultaBusqueda else "",
                        resaltarFuerte = (album.ifEmpty { listOf(m) }).any { it.id == idActualBusqueda },
                        destello = m.id == destello,
                        album = album,
                        menuDe = menuDe,
                        alAbrirMenuDe = { menuDe = it },
                        alAlternarSeleccionDe = { id -> seleccionados = if (id in seleccionados) seleccionados - id else seleccionados + id },
                        onGuardarAdjunto = { msg ->
                            val a = msg.attachment ?: return@Burbuja
                            Ficheros.guardar(tituloGuardar, a.name) { destino ->
                                if (destino == null) return@guardar
                                ambito.launch {
                                    withContext(Dispatchers.IO) {
                                        runCatching {
                                            destino.abrirEscritura().use { servicios.engine.copiarAdjuntoA(a.id, it) }
                                        }
                                    }
                                    Ficheros.terminar(destino)
                                }
                            }
                        },
                    )
                    // T1 tras el último mensaje: la restauración es lo último que pasó.
                    val ultimaRestauracion = contacto?.curacion?.restablecidaEn
                    if (!esGrupo && finAlbum == filtrados.lastIndex && ultimaRestauracion != null && ultimaRestauracion > filtrados[finAlbum].createdAt) {
                        LineaRestablecidaPc()
                    }
                }
                // Detras de todo, asi no corre los indices de las burbujas.
                if (diaDelDiario != null && diario != null) {
                    item(key = "diario-recuerdos") { RecuerdosDelDia(estadoDiario, todas, diario, onIrA = irANotaDesdeElDiario) }
                }
            }
        }
        }
        // Bajar al final, como en ui/ChatScreen.kt: solo cuando te has ido
        // hacia arriba; ficha secondaryContainer de radio 20 con `ic_bajar`.
        androidx.compose.animation.AnimatedVisibility(
            visible = lista.canScrollForward,
            enter = if (reducidas) androidx.compose.animation.EnterTransition.None else androidx.compose.animation.fadeIn(),
            exit = if (reducidas) androidx.compose.animation.ExitTransition.None else androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 3.dp,
                modifier = Modifier.clickable {
                    ambito.launch { lista.irA(filtrados.lastIndex.coerceAtLeast(0), reducidas) }
                },
            ) {
                Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    IconoPc(Res.drawable.ic_bajar, stringResource(Res.string.cd_bajar_al_final), tamano = 22.dp, color = LocalContentColor.current)
                }
            }
        }
        }
        // Escribir cerrado a admin y moderadores es tan «no puedes escribir»
        // como el solo lectura, y hasta ahora el compositor seguia activo y el
        // mensaje desaparecia en silencio.
        val puedoEscribir = !esGrupo || Permisos.puedeEscribir(grupo)
        // En el diario solo se escribe en la pagina de hoy: el dia de una nota es el dia en que se guardo (§3.2).
        if (diaDelDiario != null && diaDelDiario != FormatoAgenda.hoy()) {
            // Una pagina pasada se lee; no lleva caja de escribir.
        } else if (soloLectura || !puedoEscribir) {
            Text(
                // En un 1:1 no hay ningun grupo del que hablar: el aviso de
                // arriba ya dice si es por bloqueo o por caducidad.
                stringResource(
                    when {
                        !esGrupo -> Res.string.chat_no_puedes_escribir
                        soloLectura -> Res.string.grupo_solo_lectura
                        else -> Res.string.grupo_escribir_cerrado_banner
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            Compositor(
                servicios = servicios,
                chatId = chatId,
                esGrupo = esGrupo,
                grupo = grupo,
                soportaUnaVez = contacto?.soportaUnaVez == true,
                nombreDelOtro = contacto?.name.orEmpty(),
                vozDistorsionada = contacto?.vozDistorsionada == true || grupo?.vozDistorsionada == true,
                texto = texto,
                alEscribir = { texto = it },
                respondiendo = respondiendo,
                alQuitarRespuesta = { respondiendo = null },
                editando = editando,
                alQuitarEdicion = { editando = null; texto = "" },
                alEnviado = { respondiendo = null; editando = null; texto = "" },
                alProvisional = { cuerpo, cita ->
                    val id = nuevoIdDeMensaje()
                    val indice = mensajes.size
                    optimistas.add(mensajePropioProvisional(id, cuerpo, cita, es.secureaudit.p2pmsg.comun.ahoraMs() / 1000.0))
                    if (busqueda.isNullOrBlank()) lista.requestScrollToItem(indice)
                    id
                },
                alRechazado = { id, cuerpo ->
                    optimistas.removeAll { it.id == id }
                    if (texto.isEmpty()) texto = cuerpo
                },
                alAdjunto = { nombre, tamano, tipo, envio -> adjuntarProvisional(nombre, tamano, tipo, envio) },
                alAdjuntos = { items, tipo, envio -> adjuntarVariosProvisional(items, tipo, envio) },
                esNotas = esNotas,
                alFechar = { fechandoBorrador = true },
            )
        }
        }
        }
    }
    // En el teléfono, el perfil tapa el chat entero (como en Android).
    if (perfilAbierto && enTelefono && contacto != null) {
        PerfilContacto(
            servicios, contacto, chatId, acciones, mensajes,
            alGaleria = { galeria = true },
            alVerFoto = { viendoFoto = it.id },
            alBuscar = { busqueda = "" },
            modifier = Modifier.fillMaxSize(),
        )
    }
    if (perfilGrupoAbierto && enTelefono && grupo != null) {
        PerfilGrupo(
            servicios, grupo, contactos, acciones, mensajes,
            alGaleria = { galeria = true },
            alVerFoto = { viendoFoto = it.id },
            alBuscar = { busqueda = "" },
            alAbrirMiembro = abrirMiembro,
            modifier = Modifier.fillMaxSize(),
        )
    }
    }
    // En el PC, panel a la derecha del chat.
    if (perfilAbierto && !enTelefono && contacto != null) {
        Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
        PerfilContacto(
            servicios, contacto, chatId, acciones, mensajes,
            alGaleria = { galeria = true },
            alVerFoto = { viendoFoto = it.id },
            alBuscar = { busqueda = "" },
            modifier = Modifier.width(ANCHO_PANEL_PERFIL).fillMaxHeight(),
        )
    }
    if (perfilGrupoAbierto && !enTelefono && grupo != null) {
        Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
        PerfilGrupo(
            servicios, grupo, contactos, acciones, mensajes,
            alGaleria = { galeria = true },
            alVerFoto = { viendoFoto = it.id },
            alBuscar = { busqueda = "" },
            alAbrirMiembro = abrirMiembro,
            modifier = Modifier.width(ANCHO_PANEL_PERFIL).fillMaxHeight(),
        )
    }
    }

    if (eligiendoFechaBusqueda) {
        DialogoFechaBusqueda(
            alCerrar = { eligiendoFechaBusqueda = false },
            alElegir = { dia ->
                eligiendoFechaBusqueda = false
                val i = primeroDesdeElDia(filtrados, dia)?.let { alPrimeroDelAlbum(it) }
                if (i == null) avisoFechaBusqueda = true
                else ambito.launch {
                    lista.irA((i - 1).coerceAtLeast(0), reducidas)
                    destello = filtrados[i].id
                }
            },
        )
    }
    if (avisoFechaBusqueda) {
        DialogoAvisoPc(stringResource(Res.string.buscar_fecha_nada)) { avisoFechaBusqueda = false }
    }

    // La hoja de fecha: sobre lo que se esta escribiendo, o sobre una nota que ya existe.
    if (fechandoBorrador) {
        HojaFecha(
            inicial = null,
            textoInicial = texto,
            etiquetas = etiquetas,
            onGuardar = { _, datos ->
                val cuerpo = texto
                texto = ""
                respondiendo = null
                enFondoLocal { servicios.engine.guardarNotaConFecha(cuerpo, datos) }
            },
            onDismiss = { fechandoBorrador = false },
        )
    }
    fechando?.let { m ->
        HojaFecha(
            inicial = m.agenda,
            etiquetas = etiquetas,
            onGuardar = { _, datos -> enFondoLocal { servicios.engine.ponerFecha(m.id, datos) } },
            onQuitar = if (m.agenda != null) { { enFondoLocal { servicios.engine.quitarFecha(m.id) } } } else null,
            onDismiss = { fechando = null },
        )
    }

    eliminando?.let { (m, todos) ->
        DialogoEliminar(servicios, m, chatId, todos, esNotas) { eliminando = null }
    }
    recordando?.let { m -> DialogoRecordatorio(servicios, m) { recordando = null } }
    enlaceAbierto?.let { url -> AvisoEnlaceOLugarPc(servicios, url) { enlaceAbierto = null } }
    // «Multimedia del chat»: se marcaba desde el menu y no se pintaba nunca (visto el 19-09).
    if (galeria) {
        DialogoGaleria(
            servicios = servicios,
            mensajes = mensajes,
            alVerFoto = { a -> galeria = false; viendoFoto = a.id },
            alVerVideo = { a -> galeria = false; viendoVideo = a },
            alCerrar = { galeria = false },
        )
    }
    viendoFoto?.let { id ->
        val fotos = mensajes.mapNotNull { m -> m.attachment?.takeIf { esFotoEnApp(it) } }
        VisorFotos(
            servicios = servicios,
            fotos = fotos,
            inicial = fotos.indexOfFirst { it.id == id }.coerceAtLeast(0),
            alGuardar = { a ->
                Ficheros.guardar(tituloGuardar, a.name) { destino ->
                    if (destino == null) return@guardar
                    ambito.launch {
                        withContext(Dispatchers.IO) {
                            runCatching { destino.abrirEscritura().use { servicios.engine.copiarAdjuntoA(a.id, it) } }
                        }
                        Ficheros.terminar(destino)
                    }
                }
            },
            // «Abrir fuera», como Android (O73): una copia temporal que abre la app del sistema.
            alAbrirFuera = { a ->
                ambito.launch(Dispatchers.IO) {
                    val bytes = runCatching {
                        val s = es.secureaudit.p2pmsg.comun.SumideroEnMemoria()
                        servicios.engine.copiarAdjuntoA(a.id, s)
                        s.toByteArray()
                    }.getOrNull() ?: return@launch
                    abrirFuera(bytes, a.name)
                }
            },
            alCerrar = { viendoFoto = null },
        )
    }
    viendoVideo?.let { video ->
        // Todos los videos de la conversacion, en orden (O87), como en
        // ui/ChatScreen.kt; «Responder con video» solo sobre uno recibido.
        val videos = remember(mensajes) { mensajes.mapNotNull { m -> m.attachment?.takeIf { esVideoEnApp(it) } } }
        val propios = remember(mensajes) { mensajes.filter { it.outgoing }.mapNotNull { it.attachment?.id }.toSet() }
        val enVisor = videos.ifEmpty { listOf(video) }
        // En un grupo no hay adjuntos, y donde no se puede escribir tampoco se responde.
        val responder: ((AttachmentUi) -> Unit)? =
            if (!esGrupo && !soloLectura) { { _ -> viendoVideo = null; respondiendoConVideo = true } } else null
        VisorVideos(
            servicios = servicios,
            videos = enVisor,
            inicial = enVisor.indexOfFirst { it.id == video.id }.coerceAtLeast(0),
            alCerrar = { viendoVideo = null },
            propios = propios,
            alAbrirFuera = { b, n -> abrirFuera(b, n) },
            alResponder = responder,
        )
    }
    if (respondiendoConVideo && grabarVideoDisponible) {
        // Como `onResponderVideo` de Android (MainActivity): un videomensaje nuevo, con la frontal.
        PantallaGrabarVideo(
            alVideo = { mp4 ->
                respondiendoConVideo = false
                val nombre = nombreVideo()
                adjuntarProvisional(nombre, mp4.size.toLong(), TipoEnvioPc.VIDEO) { id -> servicios.engine.sendAttachment(chatId, nombre, mp4, msgId = id) }
            },
            alCancelar = { respondiendoConVideo = false },
            frontalInicial = true,
        )
    }
    reenviando?.let { lista -> DialogoReenviar(servicios, lista, contactos) { reenviando = null; seleccionados = emptySet() } }
    if (borrandoSeleccion) {
        DialogoConfirmar(
            titulo = stringResource(Res.string.delete_msg_title),
            texto = stringResource(Res.string.delete_msg_text),
            confirmar = stringResource(Res.string.msg_delete),
            alCerrar = { borrandoSeleccion = false },
            alConfirmar = {
                borrandoSeleccion = false
                val marcados = seleccionados
                seleccionados = emptySet()
                ambito.launch {
                    withContext(Dispatchers.IO) {
                        for (id in marcados) runCatching { servicios.engine.deleteMessage(id) }
                    }
                }
            },
        )
    }
    reenviandoCopia?.let { m ->
        if (grupo != null) DialogoReenviarCopia(servicios, grupo, m) { reenviandoCopia = null }
    }
    privado?.let { m ->
        val destino = m.remitente
        DialogoPrivado(servicios, m, destino, contactos) { privado = null }
    }
    miembroSinPerfil?.let { nombre ->
        androidx.compose.material3.AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { miembroSinPerfil = null },
            // Tocar fuera no lo quita: quien pulsa el nombre varias veces seguidas lo abriría y lo cerraría sin leerlo.
            properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
            text = { Text(stringResource(Res.string.miembro_sin_perfil, nombre)) },
            confirmButton = { TextButton(onClick = { miembroSinPerfil = null }) { Text(stringResource(Res.string.cerrar)) } },
        )
    }
}

/**
 * Si de [peerId], que escribe en un grupo, hay perfil que enseñar: es un contacto mío (y no soy yo). De quien solo se
 * conoce por el grupo no hay nada guardado —ni nombre, ni foto, ni frase— y no se pide nada por la red para pintarlo.
 */
internal fun miembroConPerfil(contactos: List<ContactUi>, peerId: String): Boolean =
    contactos.any { it.peerId == peerId && !it.esPropio }

/**
 * El vacio de una conversacion, un grupo o un canal, en tarjeta: la
 * `TarjetaVacia` de ui/Components.kt con sus medidas (24/32 alrededor, 360 dp
 * como mucho, radio 20, surfaceContainer, icono de 28 dp en primary).
 */
@Composable
internal fun TarjetaVaciaChat(icono: DrawableResource, texto: String, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 360.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconoPc(icono, "", tamano = 28.dp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            Text(
                texto,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** La barra de los mensajes fijados, como en el telefono. */
@Composable
private fun BarraFijados(fijados: List<MessageUi>) {
    // «%1$d de %2$d fijados» tiene que decir la verdad: cual se esta viendo y
    // cuantos hay. Pulsando se pasa al siguiente, como en el telefono.
    var cual by remember(fijados.size) { mutableStateOf(0) }
    val indice = cual.coerceIn(0, fijados.lastIndex)
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable { cual = (indice + 1) % fijados.size }
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.fijados_barra, indice + 1, fijados.size),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            fijados[indice].body.ifBlank { "—" },
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Los avisos del chat. Cada uno **solo cuando es verdad**, y ninguno inventado:
 * son los mismos estados que la app pinta arriba de la conversacion.
 *
 * O51 (docs/diseno-apariencia.md §12): con los colores y el orden de Android.
 * Lo que solo informa (efímero, claves pendientes, esperando al admin) va en
 * la banda de tinte suave al 12 % de `Banner` (ui/ChatScreen.kt), que aquí es
 * [BandaTinte]; el rojo pleno queda para el pánico y el bloqueo, y el
 * caducado es la columna gris con «Añadir de nuevo». [curacion] va entre la
 * cuarentena y el pánico, donde Android pinta `BandasCuracion`.
 */
@Composable
private fun Avisos(
    servicios: ServiciosEscritorio,
    chatId: String,
    contacto: ContactUi?,
    grupo: GrupoUi?,
    curacion: @Composable () -> Unit = {},
) {
    val ambito = rememberCoroutineScope()
    var anadiendo by remember(chatId) { mutableStateOf(false) }
    contacto?.let { c ->
        if (c.ephemeralTtl != null) {
            BandaTinte(stringResource(Res.string.chat_ephemeral_banner), MaterialTheme.colorScheme.secondary)
        }
        // Un contacto de la identidad de 1.x (2.0): se lee, no se escribe, y
        // hay que volver a añadirle. En el teléfono, la cámara ya abierta, como
        // el escáner de Android; en el PC, el diálogo de pegar o escanear.
        if (c.caducado) {
            Column(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    stringResource(Res.string.chat_caducado_banner),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { anadiendo = true }) { Text(stringResource(Res.string.chat_caducado_anadir)) }
            }
        }
        // Un QR compacto recién escaneado (2.0, §4.2): las claves se están pidiendo.
        if (c.pendienteClaves) {
            BandaTinte(
                stringResource(if (c.pendienteRechazada) Res.string.chat_pendiente_rechazada else Res.string.chat_pendiente_banner, c.name),
                if (c.pendienteRechazada) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
            )
        }
        // Sin sesión (§8.24): todavía no ha aceptado la invitación, o la sesión
        // se perdió. Se dice aquí, antes de que el envío falle.
        if (!c.tieneSesion && !c.caducado && !c.pendienteClaves && !c.esPropio && !ModoCapturas.activo) {
            BandaTinte(stringResource(Res.string.chat_sin_sesion_banner), MaterialTheme.colorScheme.error)
        }
        // Restaurado de una copia (docs/diseno-copia-periodica.md §8): se lee,
        // no se escribe, hasta rehacer. La `BandaCuarentena` de ui/CopiaUi.kt.
        if (c.cuarentena) BandaCuarentenaPc(c)
    }
    // 2.24.0: la banda roja de la sesión rota desaparece
    // (docs/diseno-recuperacion-invisible.md §6); la curación va en neutro.
    curacion()
    contacto?.let { c ->
        // Usó su PIN de pánico (docs/diseno-panico-y-voz.md §7.4): su PrivChat
        // se borró. El compositor sigue, pero nada le llegará; «Ocultar» quita la banda.
        c.panicoRecibido?.let { cuando ->
            Row(
                modifier = Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconoPc(Res.drawable.ic_aviso, "", color = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(Res.string.panico_recibido_banda, c.name, formatearHoraDeMensaje(cuando)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.ocultarPanicoRecibido(chatId) } } }) {
                    Text(stringResource(Res.string.panico_recibido_ocultar))
                }
            }
        }
        // Bloqueado (1.14.0): se dice aquí, con «Desbloquear» a mano, y el compositor desaparece.
        if (c.bloqueado) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.chat_bloqueado_banner, c.name),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.setBloqueado(chatId, false) } } }) {
                    Text(stringResource(Res.string.desbloquear))
                }
            }
        }
    }
    // Los del grupo, de uno en uno como en ui/GrupoChatScreen.kt: el del grupo
    // y no el del contacto (un grupo no se añade, lo crea de nuevo el admin).
    grupo?.let { g ->
        when {
            g.caducado -> BandaTinte(stringResource(Res.string.group_caducado_banner), MaterialTheme.colorScheme.onSurfaceVariant, vertical = 8.dp)
            g.estado == "salido" -> BandaTinte(stringResource(Res.string.group_left_banner), MaterialTheme.colorScheme.error, vertical = 8.dp)
            g.estado == "activo" && !g.enLista ->
                BandaTinte(stringResource(Res.string.group_waiting_admin), MaterialTheme.colorScheme.secondary, vertical = 8.dp)
            g.ephemeralTtl != null -> BandaTinte(stringResource(Res.string.chat_ephemeral_banner), MaterialTheme.colorScheme.secondary, vertical = 8.dp)
        }
    }
    if (anadiendo) {
        DialogoAnadir(servicios, escanearAlAbrir = enTelefono) { anadiendo = false }
    }
}

/**
 * La banda de aviso de Android (`Banner` de ui/ChatScreen.kt, `BannerTexto`
 * de ui/GrupoChatScreen.kt): el texto en el color [tinta] sobre ese mismo
 * color al 12 %. 6 dp arriba y abajo en el 1:1, 8 en los grupos.
 */
@Composable
private fun BandaTinte(texto: String, tinta: Color, vertical: Dp = 6.dp) {
    Box(
        Modifier.fillMaxWidth().background(tinta.copy(alpha = 0.12f)).padding(horizontal = 16.dp, vertical = vertical),
    ) {
        Text(texto, style = MaterialTheme.typography.bodySmall, color = tinta)
    }
}

/**
 * La banda de una conversación restaurada de una copia, como `BandaCuarentena`
 * (ui/CopiaUi.kt): secondaryContainer, el título, qué pasa y, si quien tiene
 * que rehacerla es el otro, «Avisarle por otro lado» (copia el texto).
 */
@Composable
private fun BandaCuarentenaPc(c: ContactUi) {
    val portapapeles = androidx.compose.ui.platform.LocalClipboardManager.current
    val texto = stringResource(Res.string.copia_cuarentena_texto)
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            stringResource(Res.string.copia_cuarentena_titulo),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(if (c.puedoRehacerSesion) Res.string.copia_cuarentena_mia else Res.string.copia_cuarentena_suya, c.nombreCorto),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        if (!c.puedoRehacerSesion) {
            TextButton(onClick = { portapapeles.setText(AnnotatedString(texto)) }) {
                Text(stringResource(Res.string.copia_cuarentena_avisar), fontSize = 13.sp)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Burbuja(
    servicios: ServiciosEscritorio,
    m: MessageUi,
    esGrupo: Boolean,
    autorCitado: String?,
    grupo: GrupoUi?,
    chatId: String,
    menuAbierto: Boolean,
    alAbrirMenu: () -> Unit,
    alCerrarMenu: () -> Unit,
    onResponder: (MessageUi) -> Unit,
    onEditar: (MessageUi) -> Unit,
    onReenviar: (MessageUi) -> Unit,
    onEliminar: (MessageUi, Boolean) -> Unit,
    /** Tocar un enlace del texto (O14): la URL va al aviso, nunca directa al navegador. */
    onEnlace: (String) -> Unit = {},
    /** Tocar la cita lleva al mensaje citado (O16), como `onIrACita` de ui/ChatScreen.kt. */
    onIrACita: (String) -> Unit = {},
    /** Tocar una ficha de reaccion (O15): la mia la quita, otra la pone, como en Android. */
    onReaccionar: (String) -> Unit = {},
    ahoraSegundos: Double = Double.MAX_VALUE,
    onRecordatorio: (MessageUi) -> Unit,
    onGuardarAdjunto: (MessageUi) -> Unit,
    onPrivado: (MessageUi) -> Unit,
    /**
     * «Reenviar a…» de Android (ui/GrupoChatScreen.kt), solo en lo mío de un
     * grupo. Falta su entrada en `MenuMensaje` (AccionesMensaje.kt): hasta
     * entonces no se pasa abajo.
     */
    onReenviarCopia: (MessageUi) -> Unit = {},
    onVerFoto: (es.secureaudit.privchat.chat.AttachmentUi) -> Unit = {},
    /** Tocar un video lo abre en el visor de la conversacion (O87). */
    onVerVideo: (AttachmentUi) -> Unit = {},
    seleccionActiva: Boolean = false,
    seleccionado: Boolean = false,
    onAlternarSeleccion: () -> Unit = {},
    onSeleccionar: (MessageUi) -> Unit = {},
    /** En un grupo: se ha pulsado el nombre o la cara de quien escribe (su `peer_id` y el nombre con que sale). */
    alAutor: ((peerId: String, nombre: String) -> Unit)? = null,
    /** Mis notas: poner fecha, dar por hecha y marcar casillas. */
    esNotas: Boolean = false,
    onFecha: (MessageUi) -> Unit = {},
    onHecha: (msgId: String, hecha: Boolean, ocurrencia: es.secureaudit.privchat.agenda.Fecha?) -> Unit = { _, _, _ -> },
    onCasilla: (msgId: String, linea: Int) -> Unit = { _, _ -> },
    /** El nombre del contacto, para el pie de la tarjeta de aviso de panico. */
    nombreContacto: String = "",
    /**
     * El ancho maximo de la burbuja (fase 2 de docs/diseno-apariencia.md,
     * punto 3 y P5): 300 dp en el telefono, como `MessageBubble` de
     * ui/ChatScreen.kt; en el PC, el 70 % del panel con un tope de 480 dp.
     */
    anchoMaximo: Dp = 300.dp,
    /** §18.5 (O106): la búsqueda normalizada a resaltar ("" = nada), y si este es el actual. */
    resaltar: String = "",
    resaltarFuerte: Boolean = false,
    /** §18.5: un destello al saltar a este mensaje (búsqueda, cita o fecha). */
    destello: Boolean = false,
    /** §18.6 (O107): las fotos del álbum que empieza en [m] (vacío = va sola). */
    album: List<MessageUi> = emptyList(),
    /** El mensaje con el menú abierto (para el de cada foto del álbum). */
    menuDe: String? = null,
    alAbrirMenuDe: (String) -> Unit = {},
    alAlternarSeleccionDe: (String) -> Unit = {},
    // Ajustes → Apariencia: en las mías, el color elegido (ver ConColorPropio).
) = ConColorPropio(m.outgoing) {
    val mio = m.outgoing
    val densidad = LocalApariencia.current.densidad
    // §18.4 (O104): una foto va entera y la burbuja toma su ancho; en el
    // teléfono hasta 280 dp de foto (la burbuja crece lo que piden sus
    // márgenes), en el PC lo que deje la burbuja.
    val anchoFoto = if (enTelefono) ANCHO_FOTO_TELEFONO else anchoMaximo - (densidad.burbujaH * 2).dp
    val esFotoEntera = m.attachment?.let { it.preparando == null && esFotoEnApp(it) } == true
    val anchoBurbujaMax = if (esFotoEntera && enTelefono) maxOf(anchoMaximo, ANCHO_FOTO_TELEFONO + (densidad.burbujaH * 2).dp) else anchoMaximo
    // Un aviso de panico recibido (docs/diseno-panico-y-voz.md §7.4) es una
    // tarjeta de aviso, no una burbuja: fondo de error y el pie.
    val tarjetaPanico = m.esPanico && !mio
    // La forma de `MessageBubble` (ui/ChatScreen.kt): radios de 18 y la esquina
    // de 4 del lado de quien habla; se lee de quien es sin mirar el color.
    // Desde la fase 3, la forma elegida en Ajustes → Apariencia (por defecto, 18/4).
    val forma = formaBurbuja(mio)
    // Los colores de Android: los de ui/ChatScreen.kt, y el de «me mencionan»
    // de ui/GrupoChatScreen.kt (secondaryContainer en lo ajeno).
    // O99: una pegatina va sin burbuja (fondo transparente), como en las apps grandes.
    val pegatina = m.attachment?.let { es.secureaudit.p2pmsg.comun.ImagenAnimada.esPegatina(it.name) && !it.unaVez } == true
    val fondoBurbuja = when {
        tarjetaPanico -> MaterialTheme.colorScheme.errorContainer
        pegatina -> Color.Transparent
        esGrupo && m.meMenciona && !mio -> MaterialTheme.colorScheme.secondaryContainer
        mio -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    // El color del contenido lo pone el fondo, como el `Surface` de Android.
    val colorContenido = MaterialTheme.colorScheme.contentColorFor(fondoBurbuja)
    // El «⋯» (punto 5): Android no lo tiene; abre con la pulsacion larga. En el
    // PC sale al pasar el raton (el boton derecho sigue abriendo el menu). En el
    // telefono no (O17): el texto ya no va en un `SelectionContainer`, la
    // pulsacion larga abre el menu como en Android y «Seleccionar texto» esta en el.
    val fuenteEncima = remember { MutableInteractionSource() }
    val encima by fuenteEncima.collectIsHoveredAsState()
    val verOpciones = !seleccionActiva && !enTelefono && (encima || menuAbierto)
    // Las fichas de reaccion se tocan donde el menu deja reaccionar (AccionesMensaje.kt).
    val puedoReaccionar = !m.borradoRemoto && (!esGrupo || Permisos.puedeReaccionar(grupo))
    Row(
        // La mitad de la separación de la densidad arriba y abajo (cómoda: 3 + 3 = 6, como Android).
        modifier = Modifier.fillMaxWidth().hoverable(fuenteEncima).padding(vertical = (densidad.separacion / 2f).dp),
        horizontalArrangement = if (mio) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        // En un grupo, la cara de quien habla al lado de su burbuja en el PC:
        // sin eso, una conversacion de cinco es un muro de frases sin dueno.
        // En el telefono no, como en ui/GrupoChatScreen.kt.
        if (esGrupo && !mio && !enTelefono) {
            val autor = m.remitente
            // Pulsar la cara abre su perfil (con una selección en marcha, no: ahí pulsar marca).
            Box(
                Modifier.clip(CircleShape)
                    .clickable(enabled = alAutor != null && autor != null && !seleccionActiva, onClickLabel = m.remitenteNombre) {
                        if (autor != null) alAutor?.invoke(autor, m.remitenteNombre ?: "?")
                    }
                    .testTag("cara-de-" + (autor ?: "")),
            ) {
                Avatar(nombre = m.remitenteNombre ?: "?", id = m.remitente ?: m.id, tamano = 28.dp)
            }
            Spacer(Modifier.width(6.dp))
        }
        // Lo propio lleva el «⋯» a la izquierda: al aparecer no mueve la burbuja.
        if (mio && verOpciones) BotonOpcionesBurbuja(alAbrirMenu, Modifier.align(Alignment.CenterVertically))
        Column(horizontalAlignment = if (mio) Alignment.End else Alignment.Start) {
        // El menu cuelga de la burbuja, como el `DropdownMenu` de Android.
        Box {
        Column(
            modifier = Modifier
                .widthIn(max = anchoBurbujaMax)
                // El boton derecho sobre la burbuja abre las opciones, que es
                // lo que espera cualquiera en un PC.
                .onClick(matcher = PointerMatcher.mouse(PointerButton.Secondary), onClick = alAbrirMenu)
                // Y en el telefono, la pulsacion larga, como en Android: abre el
                // menu, o marca y desmarca si ya se esta seleccionando.
                .combinedClickable(
                    onClick = { if (seleccionActiva) onAlternarSeleccion() },
                    onLongClick = { if (seleccionActiva) onAlternarSeleccion() else alAbrirMenu() },
                )
                // Deslizar la burbuja responde (O16), como ui/ChatScreen.kt: el
                // mismo umbral de 64 dp y fuera del modo seleccion. Solo en el
                // telefono: en el PC arrastrar con el raton selecciona texto.
                .then(
                    if (enTelefono && !seleccionActiva) Modifier.pointerInput(m.id) {
                        var recorrido = 0f
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (kotlin.math.abs(recorrido) > 64.dp.toPx()) onResponder(m)
                                recorrido = 0f
                            },
                            onDragCancel = { recorrido = 0f },
                        ) { _, delta -> recorrido += delta }
                    } else Modifier,
                )
                .then(if (seleccionado) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, forma) else Modifier)
                .then(if (destello && !seleccionado) Modifier.border(3.dp, RESALTE_FUERTE.background, forma) else Modifier)
                .clip(forma)
                .background(fondoBurbuja)
                // Los margenes de dentro de Android: 14 a los lados y 10 arriba y
                // abajo, o los de la densidad compacta (Ajustes → Apariencia).
                .padding(horizontal = densidad.burbujaH.dp, vertical = densidad.burbujaV.dp),
        ) {
          CompositionLocalProvider(LocalContentColor provides colorContenido) {
            // El autor, solo en lo entrante de un grupo: labelSmall en
            // seminegrita y del tono de su peer_id, como en ui/GrupoChatScreen.kt.
            if (esGrupo && !mio) {
                m.remitenteNombre?.let {
                    val autor = m.remitente
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorDeRemitentePc(m.remitente.orEmpty()),
                        // Pulsar el nombre abre su perfil.
                        modifier = Modifier.clickable(enabled = alAutor != null && autor != null && !seleccionActiva) {
                            if (autor != null) alAutor?.invoke(autor, it)
                        },
                    )
                    Spacer(Modifier.height(2.dp))
                }
            }
            val citado = m.replyTo
            if (citado != null) {
                val cita = m.cita
                // Una cita a una historia (2.9.0): su pie, o «Historia».
                val texto = cita?.let { if (it.historia) "🎬 " + it.texto.ifBlank { stringResource(Res.string.historias_cita) } else it.texto }
                // En un 1:1, el nombre del contacto, como ui/ChatScreen.kt. Sin
                // `cita` el original ya no esta (efimero o nunca llego): se dice.
                Cita(texto, cita?.mia ?: false, autorCitado ?: nombreContacto.takeIf { !esGrupo && it.isNotBlank() }) { onIrACita(citado) }
            }
            // El escudo del aviso de panico va despues de la cita, como en Android.
            if (tarjetaPanico) {
                IconoPc(Res.drawable.ic_aviso, stringResource(Res.string.panico_recibido_pie, nombreContacto), tamano = 20.dp, color = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.height(4.dp))
            }
            if (m.borradoRemoto) {
                // La lapida (O18), como ui/ChatScreen.kt y ui/GrupoChatScreen.kt:
                // el hueco en cursiva, y si lo mio lo quito un moderador, se dice.
                Text(
                    stringResource(
                        when {
                            mio && m.borradoPorOtro -> Res.string.lapida_moderador
                            mio -> Res.string.lapida_propia
                            else -> Res.string.lapida_ajena
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (esNotas && m.attachment == null && es.secureaudit.privchat.agenda.Casillas.tiene(m.body)) {
                // Una lista con casillas: texto plano por debajo (§4.4).
                CuerpoConCasillas(m.body) { linea -> onCasilla(m.id, linea) }
            } else if (esNotas && m.attachment == null && resaltar.isEmpty() && tarjetaEnlaceDe(m.body) != null) {
                // Un enlace guardado en Mis notas (diario, §6): tarjeta con el
                // dominio, hecha solo del texto; nada por la red.
                TarjetaEnlaceNota(tarjetaEnlaceDe(m.body)!!) { onEnlace(it) }
            } else if (m.llamada != null) {
                // Una llamada del historial (docs/diseno-videollamadas.md §15.5).
                FilaLlamadaPc(m.llamada!!)
            } else if (m.pago != null) {
                // Un pago de Monero (docs/diseno-monedero-monero.md §6.1).
                BurbujaPagoPc(m.pago!!, mio, servicios.monedero)
            } else if (m.attachment == null && lugarDe(m.body) != null) {
                // Un mensaje que es solo un lugar (docs/diseno-lugar-en-mapa.md §5.2).
                TarjetaLugar(servicios, lugarDe(m.body)!!)
            } else if (m.body.isNotBlank() && !(m.attachment != null && m.body == m.attachment?.name)) {
                // (El cuerpo de un adjunto es su nombre: no se pinta encima, como en
                // Android; la fila del archivo ya lo dice y una foto o pegatina no lo lleva.)
                // Enlaces y menciones en color (punto 7), como `textoConEnlaces`
                // (ui/TextoMensaje.kt) y `textoConMenciones` (ui/Menciones.kt).
                // Tocar un enlace o un lugar abre su aviso (O14), como en Android.
                val colorEnlace = MaterialTheme.colorScheme.primary
                val tu = stringResource(Res.string.group_you)
                val todos = stringResource(Res.string.mencion_todos)
                val alEnlace by androidx.compose.runtime.rememberUpdatedState(onEnlace)
                val cuerpoSinResaltar = remember(m.body, m.menciones, colorEnlace, tu, todos) {
                    cuerpoConEnlacesYMenciones(m.body, m.menciones, tu, todos, colorEnlace) { alEnlace(it) }
                }
                // §18.5: la palabra buscada, suave en todas y fuerte en la actual.
                val cuerpo = remember(cuerpoSinResaltar, resaltar, resaltarFuerte) {
                    resaltarCoincidencias(cuerpoSinResaltar, resaltar, resaltarFuerte)
                }
                // En el PC se puede seleccionar con el raton; en el telefono no
                // (O17): la pulsacion larga es del menu, que trae «Seleccionar texto».
                // Con traducción (docs/diseno-traduccion-chats.md §7.2), el original
                // va arriba, pequeño y gris; sin ella, como siempre.
                ConTraduccion(m.id, if (m.attachment == null) IndiceTraduccion.TIPO_TEXTO else IndiceTraduccion.TIPO_PIE) { apagado ->
                    val estilo = if (apagado) {
                        MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    }
                    if (enTelefono) {
                        Text(cuerpo, style = estilo)
                    } else {
                        SelectionContainer {
                            Text(cuerpo, style = estilo)
                        }
                    }
                }
            }
            if (tarjetaPanico) {
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(Res.string.panico_recibido_pie, nombreContacto),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            if (album.size > 1) {
                // §18.6: la cuadrícula, y el pie de la primera debajo, con su ancho.
                val anchoAlbum = if (enTelefono) ANCHO_FOTO_TELEFONO else minOf(anchoFoto, 360.dp)
                Column(Modifier.width(anchoAlbum).padding(top = 4.dp)) {
                    CuadriculaAlbum(
                        servicios = servicios,
                        album = album,
                        ancho = anchoAlbum,
                        seleccionActiva = seleccionActiva,
                        alVer = { f -> f.attachment?.let { onVerFoto(it) } },
                        alMenu = { f -> alAbrirMenuDe(f.id) },
                        alAlternarSeleccion = { f -> alAlternarSeleccionDe(f.id) },
                        menuDe = { f ->
                            if (f.id != m.id) MenuMensaje(
                                servicios = servicios, m = f, chatId = chatId, esGrupo = esGrupo, grupo = grupo,
                                expandido = menuDe == f.id, alCerrar = alCerrarMenu,
                                onResponder = onResponder, onEditar = onEditar, onReenviar = onReenviar,
                                onSeleccionar = onSeleccionar, onEliminar = onEliminar, onRecordatorio = onRecordatorio,
                                onGuardarAdjunto = onGuardarAdjunto, onPrivado = onPrivado, esNotas = esNotas,
                                onFecha = onFecha, onReenviarCopia = onReenviarCopia,
                            )
                        },
                    )
                    val pieAlbum = album.first().attachment?.pie.orEmpty()
                    if (pieAlbum.isNotBlank()) {
                        val pie = remember(pieAlbum, resaltar, resaltarFuerte) {
                            resaltarCoincidencias(androidx.compose.ui.text.AnnotatedString(pieAlbum), resaltar, resaltarFuerte)
                        }
                        Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            ConTraduccion(m.id, if (pieDeFotoTraducible(m)) IndiceTraduccion.TIPO_PIE else SIN_TRADUCCION) { apagado ->
                                Text(pie, style = if (apagado) MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant) else MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            } else {
                m.attachment?.let { Adjunto(servicios, it, onGuardarAdjunto, m, onVerFoto, onVerVideo, anchoFoto = anchoFoto, resaltar = resaltar, resaltarFuerte = resaltarFuerte) }
            }
            m.encuesta?.let { Encuesta(servicios, chatId, it, Permisos.puede(grupo, 0), traducible = !mio, remitente = m.remitente) }
            // Una nota con fecha: cuando es y, si es una tarea, su casilla.
            m.agenda?.let { entrada ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    if (entrada.tipo == es.secureaudit.privchat.agenda.Entrada.Tipo.TAREA) {
                        val proxima = remember(entrada) { entrada.siguienteOcurrencia(entrada.cuando?.fecha ?: FormatoAgenda.hoy()) }
                        val hecha = if (entrada.regla == null) entrada.hecha != null else proxima == null
                        androidx.compose.material3.Checkbox(
                            checked = hecha,
                            onCheckedChange = { marcada -> onHecha(m.id, marcada, if (marcada) proxima else entrada.hechaHasta) },
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    LineaDeFecha(entrada)
                }
            }
            Spacer(Modifier.height(2.dp))
            // El pie de `MessageBubble` (ui/ChatScreen.kt, punto 5), en su orden:
            // la hora, las marcas (`MarcasMensaje`), «· editado» y «· estado».
            // §18.6: en un álbum, hora de la última y estado del conjunto.
            val ultima = if (album.size > 1) album.last().copy(state = estadoDeAlbum(album)) else m
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    ultima.time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Iconos de verdad, no caracteres (`guia-iconos.md`), de 12 dp
                // y con los colores de `MarcasMensaje`: la chincheta y el reloj
                // en gris, y «pendiente» con `ic_marca` en primary.
                if (m.fijado) {
                    Spacer(Modifier.width(4.dp))
                    IconoPc(Res.drawable.ic_fijado, stringResource(Res.string.cd_fijado), tamano = 12.dp)
                }
                if (m.pendiente) {
                    Spacer(Modifier.width(4.dp))
                    IconoPc(Res.drawable.ic_marca, stringResource(Res.string.cd_pendiente), tamano = 12.dp, color = MaterialTheme.colorScheme.primary)
                }
                if (m.recordatorio != null) {
                    Spacer(Modifier.width(4.dp))
                    IconoPc(Res.drawable.ic_temporizador, stringResource(Res.string.msg_recordar), tamano = 12.dp)
                }
                if (m.editado) {
                    Text(
                        "  ·  " + stringResource(Res.string.editado),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (esNotas && m.etiqueta != 0) MarcaDeCuaderno(m.etiqueta, Modifier.padding(start = 8.dp))
                // En Mis notas no hay estado de envio, como en Android (esPropio).
                if (mio && !esNotas) {
                    // En un grupo el estado util no es «enviado», es a cuantos
                    // de cuantos ha llegado: el abanico es una copia por
                    // miembro y cada una va por su cuenta.
                    val entrega = ultima.entrega
                    if (esGrupo && entrega != null) {
                        Text(
                            "  ·  " + stringResource(Res.string.group_delivered, entrega.first, entrega.second),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            "  ·  " + textoDeEstado(
                                ultima.state,
                                ultima.attemptCount,
                                horaDe(ultima.programadoPara) ?: ultima.time,
                                enCalma = ahoraSegundos - ultima.createdAt <= es.secureaudit.p2pmsg.protocol.RetryPolicy.CALMA_SECONDS,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorDeEstado(ultima.state),
                        )
                    }
                }
            }
          }
        }
            MenuMensaje(
                servicios = servicios,
                m = m,
                chatId = chatId,
                esGrupo = esGrupo,
                grupo = grupo,
                expandido = menuAbierto,
                alCerrar = alCerrarMenu,
                onResponder = onResponder,
                onEditar = onEditar,
                onReenviar = onReenviar,
                onSeleccionar = onSeleccionar,
                onEliminar = onEliminar,
                onRecordatorio = onRecordatorio,
                onGuardarAdjunto = onGuardarAdjunto,
                onPrivado = onPrivado,
                esNotas = esNotas,
                onFecha = onFecha,
                onReenviarCopia = onReenviarCopia,
            )
        }
        // «Traducir del ruso» (docs/diseno-traduccion-chats.md §7.2): debajo de
        // la burbuja y solo en lo entrante en otro idioma. Con «Traducir
        // siempre», es al pintarse este chip cuando se traduce (§7.3).
        queTraducirDe(m)?.let { (tipo, texto) ->
            ChipTraducir(listOf(TraduccionDeChat.Parte(m.id, tipo, texto)), remitente = m.remitente ?: chatId)
        }
        // Las reacciones, en fichas DEBAJO de la burbuja (punto 6), como en
        // `MessageBubble` (ui/ChatScreen.kt): radio 10, la mia en
        // primaryContainer, el emoji a 13 sp y la cuenta aparte si pasa de uno.
        // Tocar una ficha (O15) es reaccionar con ese emoji: la mia se quita y
        // otra la sustituye, como ui/ChatScreen.kt (y como el menu).
        if (m.reacciones.isNotEmpty()) {
            Row(
                Modifier.padding(top = 2.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                m.reacciones.forEach { r ->
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (r.mia) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                            )
                            .then(if (puedoReaccionar) Modifier.clickable { onReaccionar(r.emoji) } else Modifier)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextoEmoji(r.emoji, 13.sp)
                        if (r.cuantas > 1) {
                            Spacer(Modifier.width(3.dp))
                            Text(
                                r.cuantas.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        }
        if (!mio && verOpciones) BotonOpcionesBurbuja(alAbrirMenu, Modifier.align(Alignment.CenterVertically))
    }
}

/** Un tipo que ninguna traducción lleva: para el texto que aquí no se traduce. */
internal const val SIN_TRADUCCION = ""

/**
 * Lo que se puede traducir de un mensaje (docs/diseno-traduccion-chats.md
 * §7.2): su tipo (`TIPO_TEXTO` o `TIPO_PIE`) y el texto ORIGINAL. Solo lo
 * entrante, y solo lo que la burbuja pinta como texto: el cuerpo, el texto que
 * acompaña a un adjunto o el pie de una foto. Null = nada (lo mío, una lápida,
 * una llamada, un pago, un lugar…).
 */
internal fun queTraducirDe(m: MessageUi): Pair<String, String>? {
    if (m.outgoing || m.borradoRemoto || m.borradoPorOtro || m.llamada != null || m.pago != null || m.sala != null || m.encuesta != null) return null
    val a = m.attachment
    return when {
        a == null -> if (m.body.isNotBlank() && lugarDe(m.body) == null) IndiceTraduccion.TIPO_TEXTO to m.body else null
        m.body.isNotBlank() && m.body != a.name -> IndiceTraduccion.TIPO_PIE to m.body
        a.preparando == null && !a.unaVez && a.pie.isNotBlank() && esFotoEnApp(a) -> IndiceTraduccion.TIPO_PIE to a.pie
        else -> null
    }
}

/** true si lo traducible de [m] es el pie de su foto (y no un texto que la acompañe). */
internal fun pieDeFotoTraducible(m: MessageUi): Boolean {
    val pie = m.attachment?.pie ?: return false
    return queTraducirDe(m)?.let { it.first == IndiceTraduccion.TIPO_PIE && it.second == pie } == true
}

/**
 * El «⋯» de las opciones de un mensaje, fuera de la burbuja. Solo en el PC,
 * al pasar el raton; en el telefono abre la pulsacion larga (O17).
 */
@Composable
private fun BotonOpcionesBurbuja(alAbrirMenu: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(horizontal = 2.dp)
            .clip(CircleShape)
            .clickable(onClick = alAbrirMenu)
            .padding(4.dp),
    ) {
        IconoPc(
            Res.drawable.ic_mas,
            stringResource(Res.string.cd_opciones_mensaje),
            tamano = 18.dp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** El tono del autor en un grupo: el `colorDeRemitente` de ui/GrupoChatScreen.kt. */
private fun colorDeRemitentePc(peerId: String): Color {
    val tono = (peerId.take(6).toIntOrNull(16) ?: 0) % 360
    return Color.hsv(tono.toFloat(), 0.55f, 0.65f)
}

/** Lo que se pinta como enlace: los mismos dos esquemas que ui/TextoMensaje.kt. */
private val ENLACE_PC = Regex("""https?://\S+""")

/** Caracteres de cierre que casi siempre son puntuación pegada, no URL. */
private const val PUNTUACION_FINAL_PC = ".,;:!?)»\"'"

/**
 * Los tramos que Android pinta como enlace (`tramosTocables` de
 * ui/TextoMensaje.kt): las URL y los lugares `geo:` que no caen dentro de una.
 */
private fun tramosDeEnlace(body: String): List<IntRange> {
    val urls = ENLACE_PC.findAll(body).map { m ->
        val url = m.value.trimEnd(*PUNTUACION_FINAL_PC.toCharArray())
        m.range.first until (m.range.first + url.length)
    }.toList()
    if (!body.contains("geo:", ignoreCase = true)) return urls
    val geos = es.secureaudit.p2pmsg.mapa.Lugares.detectar(body)
        .filter { c -> c.textoEn(body).startsWith("geo:", ignoreCase = true) }
        .map { c -> c.inicio until c.fin }
        .filter { r -> urls.none { u -> r.first <= u.last && u.first <= r.last } }
    return (urls + geos).sortedBy { it.first }
}

/**
 * Un trozo de texto con sus enlaces en color y subrayados, como `textoConEnlaces`.
 * Con [alEnlace], cada tramo es tocable y entrega su texto (la URL o el `geo:`).
 */
private fun AnnotatedString.Builder.anadirConEnlaces(texto: String, colorEnlace: Color, alEnlace: ((String) -> Unit)?) {
    var ultimo = 0
    val estilo = SpanStyle(color = colorEnlace, textDecoration = TextDecoration.Underline)
    for (rango in tramosDeEnlace(texto)) {
        append(texto.substring(ultimo, rango.first))
        val tramo = texto.substring(rango.first, rango.last + 1)
        if (alEnlace != null) {
            withLink(LinkAnnotation.Clickable(tramo, TextLinkStyles(estilo)) { alEnlace(tramo) }) { append(tramo) }
        } else {
            withStyle(estilo) { append(tramo) }
        }
        ultimo = rango.last + 1
    }
    append(texto.substring(ultimo))
}

/**
 * El cuerpo como lo pinta Android: cada mencion se sustituye por «@» + el
 * nombre local (o [tu], o la palabra de «@todos») en color y seminegrita
 * (`textoConMenciones`, ui/Menciones.kt), y los enlaces del resto en color.
 */
internal fun cuerpoConEnlacesYMenciones(
    body: String,
    menciones: List<es.secureaudit.privchat.chat.MencionUi>,
    tu: String,
    todos: String,
    color: Color,
    alEnlace: ((String) -> Unit)? = null,
): AnnotatedString = buildAnnotatedString {
    var ultimo = 0
    for (m in menciones.sortedBy { it.inicio }) {
        if (m.inicio < ultimo || m.fin > body.length || m.fin <= m.inicio) continue
        anadirConEnlaces(body.substring(ultimo, m.inicio), color, alEnlace)
        val nombre = when {
            m.esTodos -> todos
            m.soyYo && m.nombre.isBlank() -> tu
            else -> m.nombre
        }
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) { append("@$nombre") }
        ultimo = m.fin
    }
    anadirConEnlaces(body.substring(ultimo), color, alEnlace)
}

/**
 * La cita de a lo que se responde, dentro de la burbuja, como la de
 * `MessageBubble` (ui/ChatScreen.kt): fondo de superficie al 55 %, radio 10,
 * la barra de 3 dp a toda la altura y el texto en dos lineas como mucho.
 */
@Composable
private fun Cita(texto: String?, mia: Boolean, autor: String?, alTocar: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            // Tocar la cita lleva al original (O16); si ya no esta, no hace nada.
            .clickable(onClick = alTocar)
            .height(IntrinsicSize.Min),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            if (texto == null) {
                // El original se borro por efimero, o nunca llego (ui/ChatScreen.kt).
                Text(
                    stringResource(Res.string.chat_reply_gone),
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }
            // El nombre de quien escribio lo citado, como en la app.
            Text(
                if (mia) stringResource(Res.string.cita_tuya)
                else autor ?: stringResource(Res.string.cita_suya),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
            Text(
                texto.ifBlank { stringResource(Res.string.cita_adjunto) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Los adjuntos propios que fallaron antes de llegar a la base (2.24.0, la
 * construcción del fallo 114 para todo, diagnóstico §4.3): por id, qué hacer
 * con «Reintentar» (el mismo envío, el mismo id) y con «Borrar». En memoria.
 */
internal object FallosDeEnvioPc {
    val acciones = mutableStateMapOf<String, Pair<() -> Unit, () -> Unit>>()
    /** Qué era cada uno, para decir «No se pudo enviar la foto» y no un fallo genérico (O51). */
    val tipos = mutableStateMapOf<String, TipoEnvioPc>()
}

/** Una nota de voz de grupo ya grabada, con lo que cuesta mandarla (§14.9 de las llamadas en grupo). */
internal class NotaGrupoPendiente(
    val nombre: String,
    val bytes: ByteArray,
    val duracionMs: Int,
    val coste: es.secureaudit.privchat.chat.CosteNotaVoz?,
)

/** Lo que se envía, como `EnviosProvisionales.Tipo` de Android: cada uno con su texto de fallo. */
internal enum class TipoEnvioPc { FOTO, VOZ, VIDEO, ARCHIVO, PDF }

/** Por el nombre, con las extensiones de `Multimedia` (Android): `tipoDe` de ui/EnviosProvisionales.kt. */
internal fun tipoEnvioDe(nombre: String): TipoEnvioPc = when (nombre.substringAfterLast('.', "").lowercase()) {
    "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif" -> TipoEnvioPc.FOTO
    "aac", "m4a", "mp3", "ogg", "opus", "wav", "flac", "c2" -> TipoEnvioPc.VOZ
    "mp4", "m4v", "webm", "3gp", "mkv", "mov" -> TipoEnvioPc.VIDEO
    "pdf" -> TipoEnvioPc.PDF
    else -> TipoEnvioPc.ARCHIVO
}

/** «No se pudo enviar la foto / la nota de voz / el vídeo / el PDF / el archivo». */
@Composable
internal fun textoFalloEnvio(tipo: TipoEnvioPc?): String = stringResource(
    when (tipo) {
        TipoEnvioPc.FOTO -> Res.string.envio_fallo_foto
        TipoEnvioPc.VOZ -> Res.string.envio_fallo_voz
        TipoEnvioPc.VIDEO -> Res.string.envio_fallo_video
        TipoEnvioPc.PDF -> Res.string.envio_fallo_pdf
        TipoEnvioPc.ARCHIVO -> Res.string.envio_fallo_archivo
        null -> Res.string.envio_fallo
    },
)

@Composable
private fun Adjunto(
    servicios: ServiciosEscritorio,
    a: AttachmentUi,
    onGuardar: (MessageUi) -> Unit,
    m: MessageUi,
    onVerFoto: (es.secureaudit.privchat.chat.AttachmentUi) -> Unit = {},
    onVerVideo: (AttachmentUi) -> Unit = {},
    /** §18.4 (O104): lo más ancha que puede ir una foto en esta burbuja. */
    anchoFoto: Dp = ANCHO_FOTO_TELEFONO,
    /** §18.5 (O106): la búsqueda a resaltar en el pie de foto. */
    resaltar: String = "",
    resaltarFuerte: Boolean = false,
) {
    val ambito = rememberCoroutineScope()
    Column(modifier = Modifier.padding(top = 4.dp)) {
        // 2.24.0: la burbuja provisional de un adjunto propio que aún no está
        // en la base: «Preparando…», o el fallo con «Reintentar» y «Borrar».
        if (a.preparando != null) {
            if (a.name.isNotBlank()) {
                Text(stringResource(Res.string.adjunto_nombre_tamano, a.name, tamano(a.sizeBytes)), style = MaterialTheme.typography.bodySmall)
            }
            val acciones = FallosDeEnvioPc.acciones[m.id]
            if (m.state == MessageState.FAILED && acciones != null) {
                // El fallo dice qué era, como `BurbujaProvisional` (ui/EnviosProvisionales.kt).
                Text(
                    textoFalloEnvio(FallosDeEnvioPc.tipos[m.id] ?: tipoEnvioDe(a.name).takeIf { a.name.isNotBlank() }),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Row {
                    TextButton(onClick = acciones.first) { Text(stringResource(Res.string.envio_reintentar)) }
                    TextButton(onClick = acciones.second) { Text(stringResource(Res.string.envio_borrar)) }
                }
            } else {
                // Con avance (0..1) la barra dice cuánto falta; sin él, la que no para.
                val avance = a.preparando
                if (avance != null && avance in 0f..1f) {
                    LinearProgressIndicator(progress = { avance }, modifier = Modifier.widthIn(max = 240.dp).fillMaxWidth().padding(top = 6.dp))
                } else {
                    LinearProgressIndicator(modifier = Modifier.widthIn(max = 240.dp).fillMaxWidth().padding(top = 6.dp))
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(Res.string.envio_preparando),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Column
        }
        // Una foto se ve dentro de la app, como en Android; si no se puede
        // descodificar, sale el adjunto de siempre.
        if (esFotoEnApp(a)) {
            var fallida by remember(a.id) { mutableStateOf(false) }
            if (!fallida) {
                // §18.4: el pie con el ancho de la foto, no el de la burbuja.
                Column(Modifier.width(IntrinsicSize.Min)) {
                    MiniaturaFoto(servicios, a, alVer = { onVerFoto(a) }, generico = { fallida = true }, anchoMax = anchoFoto)
                    if (a.pie.isNotBlank()) {
                        val pie = remember(a.pie, resaltar, resaltarFuerte) {
                            resaltarCoincidencias(androidx.compose.ui.text.AnnotatedString(a.pie), resaltar, resaltarFuerte)
                        }
                        Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            ConTraduccion(m.id, if (pieDeFotoTraducible(m)) IndiceTraduccion.TIPO_PIE else SIN_TRADUCCION) { apagado ->
                                Text(pie, style = if (apagado) MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant) else MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                return@Column
            }
        }
        if (a.unaVez) {
            // Una foto de un solo uso NO se guarda ni se reenvia.
            Text(stringResource(Res.string.adjunto_una_vez), style = MaterialTheme.typography.bodySmall)
            return@Column
        }
        // Un video se ve dentro de la app, como en Android (donde se sabe reproducir).
        if (esVideoEnApp(a)) {
            // El visor de la conversacion, con todos sus videos (O55, O73, O87).
            BurbujaVideo(servicios, a, alAbrir = { onVerVideo(a) }) {
                Text(stringResource(Res.string.adjunto_nombre_tamano, a.name, tamano(a.sizeBytes)), style = MaterialTheme.typography.bodySmall)
            }
            return@Column
        }
        // Una nota de voz, o un audio con nombre que esta plataforma sabe
        // reproducir (O72, criterio `esAudio` de Android), va a la burbuja de audio.
        if (sePuedeOirAqui(a.name) && !a.enCurso) {
            BurbujaNotaVoz(servicios, a)
            // «Transcribir» (§9): solo la nota recibida en Ogg Opus, y nunca la de ver una vez.
            // En Mis notas (docs/diseno-diario-notas.md §8.1), también las propias: para buscarlas.
            if ((!m.outgoing || LocalTraduccionChat.current?.soloVoz == true) && !a.unaVez && a.name.endsWith(".opus", ignoreCase = true)) {
                TranscripcionNota(m.id, remitente = m.remitente) {
                    val s = es.secureaudit.p2pmsg.comun.SumideroEnMemoria()
                    servicios.engine.copiarAdjuntoA(a.id, s)
                    s.toByteArray()
                }
            }
            return@Column
        }
        Text(
            stringResource(Res.string.adjunto_nombre_tamano, a.name, tamano(a.sizeBytes)),
            style = MaterialTheme.typography.bodySmall,
        )
        val progreso = a.progreso
        if (progreso != null && progreso.second > 0) {
            LinearProgressIndicator(
                progress = { progreso.first.toFloat() / progreso.second },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            )
            Text(
                stringResource(Res.string.adjunto_en_curso, progreso.first, progreso.second),
                style = MaterialTheme.typography.labelSmall,
            )
        }
        if (a.rendida) {
            Text(
                stringResource(Res.string.adjunto_rendida),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = {
                ambito.launch {
                    withContext(Dispatchers.IO) { runCatching { servicios.engine.continuarTransferencia(a.id) } }
                }
            }) { Text(stringResource(Res.string.adjunto_continuar)) }
        }
        if (!a.enCurso) {
            TextButton(onClick = { onGuardar(m) }) { Text(stringResource(Res.string.adjunto_guardar)) }
        }
    }
}

/**
 * La barra de escribir: respuesta o edicion arriba, y despues el campo con
 * adjuntar, programar y enviar.
 */
@Composable
private fun Compositor(
    servicios: ServiciosEscritorio,
    chatId: String,
    esGrupo: Boolean,
    grupo: GrupoUi?,
    soportaUnaVez: Boolean,
    nombreDelOtro: String,
    texto: String,
    alEscribir: (String) -> Unit,
    /** Voz distorsionada hacia este contacto (docs/diseno-panico-y-voz.md §4.6): icono, chip y filtro. */
    vozDistorsionada: Boolean = false,
    respondiendo: MessageUi?,
    alQuitarRespuesta: () -> Unit,
    editando: MessageUi?,
    alQuitarEdicion: () -> Unit,
    alEnviado: () -> Unit,
    /** Fallo 114: pinta la burbuja provisional de un texto propio y devuelve su id. */
    alProvisional: (cuerpo: String, cita: MessageUi?) -> String = { _, _ -> nuevoIdDeMensaje() },
    /** El motor no lo acepto: fuera la provisional y el texto vuelve al campo. */
    alRechazado: (id: String, cuerpo: String) -> Unit = { _, _ -> },
    /**
     * 2.24.0: un adjunto con su burbuja provisional en el acto. [envio] corre
     * fuera del hilo de la interfaz con el id de la burbuja y llama al motor.
     */
    alAdjunto: (nombre: String, tamano: Long, tipo: TipoEnvioPc, envio: (id: String) -> Unit) -> Unit = { _, _, _, envio -> envio(nuevoIdDeMensaje()) },
    /** §18.3 (O103): varios adjuntos de una vez, enviados en orden; ver `adjuntarVariosProvisional`. */
    alAdjuntos: (items: List<Pair<String, Long>>, tipo: TipoEnvioPc, envio: (indice: Int, id: String) -> Unit) -> Unit =
        { items, _, envio -> items.indices.forEach { envio(it, nuevoIdDeMensaje()) } },
    /** Mis notas: el reloj de programar es un calendario, y hay listas con casillas. */
    esNotas: Boolean = false,
    alFechar: () -> Unit = {},
) {
    val ambito = rememberCoroutineScope()
    var programandoConFecha by remember { mutableStateOf(false) }
    var menuAdjuntar by remember { mutableStateOf(false) }
    /** El panel de emojis, GIF y pegatinas del escritorio (O99, 15-11). */
    var expresiones by remember(chatId) { mutableStateOf(false) }
    var menuProgramar by remember { mutableStateOf(false) }
    var camara by remember { mutableStateOf(false) }
    var escaneando by remember { mutableStateOf(false) }
    /** El selector de «Lugar» (docs/diseno-lugar-en-mapa.md §6). */
    var eligiendoLugar by remember { mutableStateOf(false) }
    // «Enviar Monero» (docs/diseno-monedero-monero.md §6.1): solo en un 1:1, con mi
    // monedero encendido aquí y el bit del contacto. La base se mira en IO.
    var enviandoMonero by remember { mutableStateOf(false) }
    val vistaMonedero = servicios.monedero?.vista?.collectAsState()?.value
    val moneroDisponible by androidx.compose.runtime.produceState(false, chatId, esGrupo, vistaMonedero?.encendido, vistaMonedero?.existe, vistaMonedero?.semillaPendiente) {
        value = !esGrupo && vistaMonedero?.encendido == true && vistaMonedero.existe && !vistaMonedero.semillaPendiente &&
            withContext(Dispatchers.IO) { runCatching { servicios.engine.soportaMonero(chatId) }.getOrDefault(false) }
    }
    var noCabe by remember { mutableStateOf(false) }
    /** Un archivo que no salió por otra cosa que el tope: qué era, para decirlo (O51). */
    var falloArchivo by remember { mutableStateOf<TipoEnvioPc?>(null) }
    /** «@todos» en el idioma de quien escribe: viaja como el peer_id de ceros. */
    val palabraTodos = stringResource(Res.string.mencion_todos)
    val tituloAbrir = stringResource(Res.string.adjuntar_archivo)
    // La nota de voz (Android): se manda como un adjunto mas con su nombre de nota.
    var avisoNota by remember { mutableStateOf<AvisoNota?>(null) }
    var grabandoVideo by remember { mutableStateOf(false) }
    var manosLibres by remember { mutableStateOf(false) }
    val adjuntar by rememberUpdatedState(alAdjunto)
    val adjuntarVarios by rememberUpdatedState(alAdjuntos)
    /** §18.3 (O103): las fotos elegidas de la galería, a la espera de su diálogo. */
    var fotosElegidas by remember(chatId) { mutableStateOf<List<ByteArray>>(emptyList()) }
    var fotosRecortadas by remember(chatId) { mutableStateOf(false) }
    // La nota de voz de un grupo (docs/diseno-llamadas-grupo-y-directos.md §8
    // y §14.9): va por el abanico, una copia por miembro. La que cueste mas de
    // 1 MB de datos espera aqui a que la persona lo vea y diga que si.
    var notaPorConfirmar by remember(chatId) { mutableStateOf<NotaGrupoPendiente?>(null) }
    fun enviarNotaGrupo(n: NotaGrupoPendiente) {
        adjuntar(n.nombre, n.bytes.size.toLong(), TipoEnvioPc.VOZ) { id ->
            servicios.engine.enviarNotaVozGrupo(chatId, n.nombre, n.bytes, n.duracionMs, msgId = id)
        }
    }
    val control = remember(chatId) {
        ControlNotaVoz(
            ambito,
            alNota = { nombre, bytes ->
                manosLibres = false
                if (esGrupo) {
                    val coste = runCatching { servicios.engine.costeNotaVozGrupo(chatId, bytes.size) }.getOrNull()
                    val nota = NotaGrupoPendiente(nombre, bytes, duracionNotaMs(bytes), coste)
                    if (coste?.hayQueAvisar == true) notaPorConfirmar = nota else enviarNotaGrupo(nota)
                } else {
                    adjuntar(nombre, bytes.size.toLong(), TipoEnvioPc.VOZ) { id -> servicios.engine.sendAttachment(chatId, nombre, bytes, msgId = id) }
                }
            },
            // En un grupo la nota tiene tope (2 min hasta 16 miembros, 8 s en
            // los mayores): al llegar se envia sola y, con el dedo puesto,
            // empieza otra; salvo que la anterior este esperando su «Enviar».
            topeMs = { if (esGrupo) servicios.engine.topeNotaVozGrupoMs(chatId) else null },
            encadenar = { notaPorConfirmar == null },
            alAviso = { manosLibres = false; avisoNota = it },
            // Automático: una nota de voz a un contacto que va por radio y
            // entiende Codec2 se graba y envía por la malla (docs/diseno-codec2-voip.md §2).
            porMalla = { !esGrupo && runCatching { servicios.engine.notaDeVozPorMalla(chatId) }.getOrDefault(false) },
            distorsion = { runCatching { servicios.engine.vozDistorsionada(chatId) }.getOrDefault(false) },
            alNotaMalla = { durMs, tramas ->
                manosLibres = false
                ambito.launch {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            servicios.engine.enviarVozMalla(chatId, es.secureaudit.p2pmsg.protocol.VozMalla.MODO_1300, durMs, tramas)
                        }
                    }
                }
            },
        )
    }
    LaunchedEffect(control.grabando) { if (!control.grabando) manosLibres = false }
    notaPorConfirmar?.let { n ->
        // §14.9: «Esta nota se envía a N personas: X de tus datos.» El boton
        // no se repite: la primera pulsacion se lleva la nota de aqui.
        androidx.compose.material3.AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { notaPorConfirmar = null },
            text = { Text(stringResource(Res.string.nota_grupo_coste, n.coste?.personas ?: 0, tamano(n.coste?.bytes ?: 0L))) },
            confirmButton = {
                TextButton(onClick = {
                    if (notaPorConfirmar === n) {
                        notaPorConfirmar = null
                        enviarNotaGrupo(n)
                    }
                }) { Text(stringResource(Res.string.enviar)) }
            },
            dismissButton = { TextButton(onClick = { notaPorConfirmar = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }

    // La franja del compositor de Android (`Composer` de ui/ChatScreen.kt, punto
    // 8): todo sobre surfaceContainer de lado a lado; la fila del campo con 12/8.
    // O97 (14-11): sin franja de borde a borde; la barra flota sobre el fondo.
    Column(modifier = Modifier.fillMaxWidth()) {
        // Primero la edicion y despues la respuesta, en el orden de Android.
        editando?.let {
            Row(
                modifier = Modifier.tarjetaSobrePildora().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconoPc(Res.drawable.ic_renombrar, "", tamano = 16.dp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(Res.string.editando_etiqueta),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    // Lo que la app dice y aqui faltaba: quien tenga una
                    // version anterior no aplica la edicion.
                    Text(
                        stringResource(Res.string.editar_aviso),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = alQuitarEdicion) {
                    IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.quitar), tamano = 18.dp, color = LocalContentColor.current)
                }
            }
        }
        // La respuesta en curso como la pinta Android: la barra de 3 dp, quien
        // escribio lo citado y una linea del texto, con la X para quitarla.
        respondiendo?.let { r ->
            Row(
                modifier = Modifier
                    .tarjetaSobrePildora()
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 2.dp)
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary),
                )
                Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Text(
                        when {
                            r.outgoing -> stringResource(Res.string.cita_tuya)
                            esGrupo -> r.remitenteNombre ?: stringResource(Res.string.cita_suya)
                            else -> nombreDelOtro.ifBlank { stringResource(Res.string.cita_suya) }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        (r.attachment?.let { it.pie.ifBlank { it.name } } ?: r.body)
                            .ifBlank { stringResource(Res.string.cita_adjunto) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = alQuitarRespuesta) {
                    IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.quitar), tamano = 18.dp, color = LocalContentColor.current)
                }
            }
        }
        if (esGrupo) {
            Text(
                stringResource(Res.string.grupo_sin_adjuntos),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (noCabe) {
            Text(
                stringResource(Res.string.fichero_demasiado_grande, tamano(TOPE_EN_MEMORIA)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        falloArchivo?.let { tipo ->
            LaunchedEffect(tipo) {
                kotlinx.coroutines.delay(6000)
                falloArchivo = null
            }
            Text(
                textoFalloEnvio(tipo),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        avisoNota?.let { aviso ->
            LaunchedEffect(aviso) {
                kotlinx.coroutines.delay(4000)
                avisoNota = null
            }
            Text(
                stringResource(
                    when (aviso) {
                        AvisoNota.SIN_PERMISO -> Res.string.voice_needs_permission
                        AvisoNota.FALLO -> Res.string.voice_failed
                        AvisoNota.CORTA -> Res.string.voice_too_short
                    },
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                // El aviso del micro de Android va con 16/4 de margen.
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        fun enviar() {
                    val cuerpo = texto
                    val enRespuesta = respondiendo?.id
                    val editado = editando
                    // Las menciones salen del texto tal como quedó (elegidas de
                    // la lista o escritas a mano), como en ui/GrupoChatScreen.kt.
                    // Al editar, sobre el texto ya recortado, que es el que guarda el motor.
                    val menciones = if (esGrupo && grupo != null) {
                        detectarMencionesPc(if (editado != null) cuerpo.trim() else cuerpo, grupo.miembros, palabraTodos)
                    } else {
                        emptyList<es.secureaudit.p2pmsg.protocol.TextPayload.Mencion>()
                    }
                    if (editado == null && cuerpo.isNotBlank()) {
                        // Fallo 114: burbuja, campo vacio y salto al final en el
                        // mismo fotograma; despues el motor, con el id de la burbuja.
                        val id = alProvisional(cuerpo, respondiendo)
                        alEnviado()
                        ambito.launch {
                            val salio = withContext(Dispatchers.IO) {
                                runCatching {
                                    if (esGrupo) servicios.engine.sendGroupText(chatId, cuerpo, replyTo = enRespuesta, menciones = menciones, msgId = id)
                                    else servicios.engine.sendText(chatId, cuerpo, replyTo = enRespuesta, msgId = id)
                                }.isSuccess
                            }
                            // Si no salio, el texto no se pierde: vuelve al campo.
                            if (!salio) alRechazado(id, cuerpo)
                        }
                        return
                    }
                    ambito.launch {
                        // Cifrar y encolar toca la base: fuera del hilo de la
                        // interfaz, como todo lo que no sea pintar.
                        val salio = withContext(Dispatchers.IO) {
                            runCatching {
                                when {
                                    editado != null -> servicios.engine.editarMensaje(chatId, editado.id, if (esGrupo) cuerpo.trim() else cuerpo, menciones)
                                    esGrupo -> servicios.engine.sendGroupText(chatId, cuerpo, replyTo = enRespuesta, menciones = menciones)
                                    else -> servicios.engine.sendText(chatId, cuerpo, replyTo = enRespuesta)
                                }
                            }.isSuccess
                        }
                        // **Solo si ha salido.** Vaciar el campo pasara lo que
                        // pasara destruia el texto que la persona acababa de
                        // escribir cuando el motor lo rechazaba --sin sesion,
                        // por ejemplo--: ni burbuja, ni cola, ni aviso, ni
                        // texto. Si no salio, se queda escrito para reintentar.
                        if (salio) alEnviado()
                    }
        }
        // O99: una imagen del portapapeles (Ctrl+V en el PC, «Pegar imagen» en
        // el iPhone): GIF/WebP animado limpio, pegatina en PNG, o foto normal.
        fun enviarImagenPegada(bytes: ByteArray) {
            val especial = prepararImagenEspecial(bytes, delTeclado = true)
            if (especial != null) {
                adjuntar(especial.first, especial.second.size.toLong(), TipoEnvioPc.FOTO) { id ->
                    servicios.engine.sendAttachment(chatId, especial.first, especial.second, msgId = id)
                }
            } else {
                adjuntar("", bytes.size.toLong(), TipoEnvioPc.FOTO) { id ->
                    val limpia = Imagenes.procesarParaEnvio(bytes)
                    servicios.engine.sendAttachment(chatId, limpia.nombre, limpia.jpeg, msgId = id)
                }
            }
        }
        val menuDeAdjuntar: @Composable () -> Unit = {
                // El orden de Android: archivo, foto de la galeria, camara, grabar un video.
                DropdownMenu(expanded = menuAdjuntar, onDismissRequest = { menuAdjuntar = false }) {
                    DropdownMenuItem(
                                                leadingIcon = { IconoPc(Res.drawable.ic_archivo, stringResource(Res.string.adjuntar_archivo)) },
                        text = { Text(stringResource(Res.string.adjuntar_archivo)) },
                        onClick = {
                            menuAdjuntar = false
                            Ficheros.abrir(tituloAbrir) { f ->
                                if (f == null) return@abrir
                                noCabe = false
                                falloArchivo = null
                                val tipo = tipoEnvioDe(f.name)
                                ambito.launch {
                                    val resultado = withContext(Dispatchers.IO) {
                                        runCatching { enviarFichero(servicios, chatId, esGrupo, f) }
                                    }
                                    Ficheros.terminar(f)
                                    // «No cabe» solo cuando es el tope; si el motor
                                    // lo rechazó, qué era lo que no salió.
                                    noCabe = resultado.getOrNull() == FalloAlAdjuntar.DEMASIADO_GRANDE
                                    falloArchivo = if (resultado.isFailure) tipo else null
                                }
                            }
                        },
                    )
                    // Escanear documento (docs/diseno-escaner-pdf.md): un PDF que
                    // viaja como cualquier archivo. En el PC, «PDF de imagenes».
                    DropdownMenuItem(
                        leadingIcon = { IconoPc(Res.drawable.ic_escanear, textoMenuEscaner()) },
                        text = { Text(textoMenuEscaner()) },
                        onClick = { menuAdjuntar = false; escaneando = true },
                    )
                    DropdownMenuItem(
                        leadingIcon = { IconoPc(Res.drawable.ic_galeria, stringResource(Res.string.attach_gallery)) },
                        text = { Text(stringResource(Res.string.attach_gallery)) },
                        onClick = {
                            menuAdjuntar = false
                            // §18.3 (O103): hasta TOPE_FOTOS de una vez, y antes de
                            // enviar, su diálogo (tira, quitar, pie y un solo uso).
                            SelectorFotos.elegirVarias(tituloAbrir, TOPE_FOTOS) { elegidas ->
                                fotosRecortadas = elegidas.size > TOPE_FOTOS
                                fotosElegidas = elegidas.take(TOPE_FOTOS)
                            }
                        },
                    )
                    DropdownMenuItem(
                        leadingIcon = { IconoPc(Res.drawable.ic_camara, stringResource(Res.string.attach_camera)) },
                        text = { Text(stringResource(Res.string.attach_camera)) },
                        onClick = { menuAdjuntar = false; camara = true },
                    )
                    if (grabarVideoDisponible) {
                        DropdownMenuItem(
                            leadingIcon = { IconoPc(Res.drawable.ic_video, stringResource(Res.string.attach_video)) },
                            text = { Text(stringResource(Res.string.attach_video)) },
                            onClick = { menuAdjuntar = false; grabandoVideo = true },
                        )
                    }
                    // Un lugar, elegido con el dedo o el ratón: sin permiso de ubicación (§6).
                    DropdownMenuItem(
                        leadingIcon = { IconoPc(Res.drawable.ic_lugar, stringResource(Res.string.lugar_adjuntar)) },
                        text = { Text(stringResource(Res.string.lugar_adjuntar)) },
                        onClick = { menuAdjuntar = false; eligiendoLugar = true },
                    )
                    if (moneroDisponible) {
                        DropdownMenuItem(
                            leadingIcon = { IconoPc(Res.drawable.ic_monedero, stringResource(Res.string.monedero_enviar_monero)) },
                            text = { Text(stringResource(Res.string.monedero_enviar_monero)) },
                            onClick = { menuAdjuntar = false; enviandoMonero = true },
                        )
                    }
                }
        }
        val menuDeProgramar: @Composable () -> Unit = {
                DropdownMenu(expanded = menuProgramar, onDismissRequest = { menuProgramar = false }) {
                    val ahora = ahoraMs() / 1000.0
                    listOf(
                        stringResource(Res.string.programar_en_1h) to ahora + 3600,
                        stringResource(Res.string.programar_esta_noche) to hoyALas(21),
                        stringResource(Res.string.programar_manana) to mananaALas(9),
                    ).forEach { (etiqueta, cuando) ->
                        DropdownMenuItem(
                            text = { Text(etiqueta) },
                            onClick = {
                                menuProgramar = false
                                val cuerpo = texto
                                ambito.launch {
                                    withContext(Dispatchers.IO) {
                                        runCatching {
                                            servicios.engine.sendText(chatId, cuerpo, enviarEn = cuando)
                                        }
                                    }
                                    alEnviado()
                                }
                            },
                        )
                    }
                    // Con fecha libre, hasta un año (docs/diseno-calendario-notas.md §11.2).
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.agenda_elegir_fecha)) },
                        onClick = { menuProgramar = false; programandoConFecha = true },
                    )
                }
        }
        if (programandoConFecha) {
            MomentoDialog(
                titulo = stringResource(Res.string.programar_titulo),
                maximoS = es.secureaudit.privchat.chat.PROGRAMADO_MAX_S - 24 * 3600,
                onElegir = { cuando ->
                    val cuerpo = texto
                    ambito.launch {
                        withContext(Dispatchers.IO) { runCatching { servicios.engine.sendText(chatId, cuerpo, enviarEn = cuando) } }
                        alEnviado()
                    }
                },
                onDismiss = { programandoConFecha = false },
            )
        }
        if (manosLibres && control.grabando) {
            // La barra de manos libres, dentro de una píldora como la de escribir.
            Box(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp)) {
                Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 3.dp) {
                    Box(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) { BarraGrabacion(control, distorsionada = vozDistorsionada) }
                }
            }
        } else {
            // O97 (14-11): la barra flota. Una píldora con el campo, y a su
            // derecha el clip y la cámara (en un grupo, «Lugar» a la izquierda
            // y sin adjuntos); con texto, el reloj de programar. Fuera, un
            // botón redondo con el color de la app: el micrófono con el campo
            // vacío, enviar con texto. Igual en el teléfono y en el PC.
            if (esGrupo) {
                // Menciones (1.19.0): al teclear «@», los miembros que empiezan
                // por lo escrito; tocar uno lo inserta (`SugerenciasMencion`).
                grupo?.let { g -> SugerenciasMencionPc(texto, g.miembros, palabraTodos, alEscribir) }
            }
            // (15-11) Sin botón «Pegar imagen» en el iPhone: decisión propia; allí una imagen se manda desde el clip, como siempre.
            // O99 (15-11): en el PC no hay teclado que traiga emojis, GIF ni pegatinas.
            if (expresiones && !enTelefono && !esGrupo) {
                PanelExpresiones(
                    servicios,
                    alEmoji = { alEscribir(texto + it) },
                    alReenviar = { a ->
                        expresiones = false
                        val pegatina = ImagenAnimada.esPegatina(a.name)
                        val extension = a.name.substringAfterLast('.', "gif").lowercase()
                        val nombre = (if (pegatina) ImagenAnimada.PREFIJO_PEGATINA else ImagenAnimada.PREFIJO_GIF) + ahoraMs() + "." + extension
                        adjuntar(nombre, a.sizeBytes, TipoEnvioPc.FOTO) { id ->
                            val s = es.secureaudit.p2pmsg.comun.SumideroEnMemoria()
                            servicios.engine.copiarAdjuntoA(a.id, s)
                            val crudo = s.toByteArray()
                            // Lo recibido de otro se limpia igual que lo propio antes de volver a salir.
                            val limpio = ImagenAnimada.limpiar(crudo)?.second ?: (if (pegatina) pegatinaPng(crudo, 512) else null) ?: crudo
                            servicios.engine.sendAttachment(chatId, nombre, limpio, msgId = id)
                        }
                    },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 3.dp,
                    modifier = Modifier.weight(1f),
                ) {
                Row(
                    modifier = Modifier.heightIn(min = 52.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                if (esGrupo && editando == null) {
                    IconButton(onClick = { eligiendoLugar = true }) {
                        IconoPc(Res.drawable.ic_lugar, stringResource(Res.string.lugar_adjuntar), tamano = 22.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (!enTelefono && !esGrupo && editando == null) {
                    IconButton(onClick = { expresiones = !expresiones }) {
                        IconoPc(Res.drawable.ic_expresiones, stringResource(Res.string.expresiones_cd), tamano = 22.dp,
                            color = if (expresiones) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Spacer(Modifier.width(10.dp))
                }
                if (control.grabando) {
                    IndicadorGrabando(control.milisegundos, control.cancelando, Modifier.weight(1f).padding(horizontal = 8.dp), distorsionada = vozDistorsionada, topeMs = control.topeEnCursoMs)
                } else {
                    val sinBorde = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        disabledBorderColor = Color.Transparent,
                    )
                    OutlinedTextField(
                        value = texto,
                        onValueChange = alEscribir,
                        placeholder = { Text(stringResource(Res.string.campo_mensaje)) },
                        // En el PC, una línea como hasta ahora (Intro no mete
                        // saltos), salvo en Mis notas, donde cabe una lista.
                        singleLine = !enTelefono && !esNotas,
                        maxLines = when {
                            esNotas -> 6
                            enTelefono -> 5
                            else -> 1
                        },
                        colors = sinBorde,
                        modifier = Modifier.weight(1f).onPreviewKeyEvent { e ->
                            // O99: Ctrl+V (Cmd+V) con una imagen en el portapapeles la
                            // manda (GIF animado, pegatina o foto). Sin imagen, pega texto.
                            val pegar = e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                                e.key == androidx.compose.ui.input.key.Key.V && (e.isCtrlPressed || e.isMetaPressed)
                            val copiados = if (pegar && esNotas && editando == null) ficherosPegables() else emptyList()
                            if (copiados.isNotEmpty()) {
                                // Mis notas (diario, §5.5): archivos copiados en el
                                // explorador, no solo imágenes; se guardan todos.
                                ambito.launch { withContext(Dispatchers.IO) { guardarSoltado(servicios, chatId, Soltado(copiados, null)) } }
                                true
                            } else if (pegar && !esGrupo && editando == null) {
                                val gifWeb = gifWebDelPortapapeles()
                                val imagen = imagenPegable()
                                if (gifWeb != null) {
                                    // Fallo 126: el panel Win+. deja la dirección del GIF y un
                                    // fotograma quieto. Se baja por Tor (versión reducida) y,
                                    // si no se puede, sale el fotograma quieto.
                                    ambito.launch {
                                        val animado = withContext(Dispatchers.IO) { runCatching { descargarGifPorTor(servicios.tor, gifWeb) }.getOrNull() }
                                        val bytes = animado ?: imagen
                                        if (bytes != null) enviarImagenPegada(bytes)
                                    }
                                    true
                                } else if (imagen != null) {
                                    enviarImagenPegada(imagen)
                                    true
                                } else {
                                    false
                                }
                            } else {
                                false
                            }
                        },
                    )
                }
                if (texto.isNotBlank() && !esGrupo) {
                    // Iconos sueltos (`IconButton` + `IconoUi` de 22 dp), como en Android.
                    if (esNotas && editando == null) {
                        IconButton(onClick = { alEscribir(es.secureaudit.privchat.agenda.Casillas.empezar(texto)) }) {
                            IconoPc(Res.drawable.ic_lista, stringResource(Res.string.agenda_lista_cd), tamano = 22.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = alFechar) {
                            IconoPc(Res.drawable.ic_calendario, stringResource(Res.string.agenda_poner_fecha), tamano = 22.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else if (editando == null) {
                        Box {
                            IconButton(onClick = { menuProgramar = true }) {
                                IconoPc(Res.drawable.ic_temporizador, stringResource(Res.string.programar_cd), tamano = 22.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            menuDeProgramar()
                        }
                    }
                }
                if (!esGrupo) {
                    Box {
                        IconButton(onClick = { menuAdjuntar = true }) {
                            IconoPc(Res.drawable.ic_adjuntar, stringResource(Res.string.cd_attach), tamano = 22.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        menuDeAdjuntar()
                    }
                    if (texto.isBlank() && !control.grabando) {
                        IconButton(onClick = { camara = true }) {
                            IconoPc(Res.drawable.ic_camara, stringResource(Res.string.attach_camera), tamano = 22.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                }
                }
                Spacer(Modifier.width(6.dp))
                when {
                    // En un grupo tambien desde la fase 1 de las llamadas en grupo (§8).
                    texto.isBlank() && Microfono.disponible && editando == null -> BotonMicrofono(control, alTocar = {
                        manosLibres = true
                        control.empezar()
                    }, distorsionada = vozDistorsionada)
                    // Sin micrófono en este equipo: enviar, apagado.
                    else -> BotonRedondoPc(
                        Res.drawable.ic_enviar,
                        stringResource(Res.string.enviar),
                        habilitado = texto.isNotBlank(),
                    ) { enviar() }
                }
            }
        }
    }
    if (camara) {
        DialogoCamara(servicios, chatId, esGrupo, soportaUnaVez, nombreDelOtro) { camara = false }
    }
    if (fotosElegidas.isNotEmpty()) {
        DialogoVariasFotos(
            fotos = fotosElegidas,
            recortadas = fotosRecortadas,
            // En Mis notas no hay otro extremo: sin «un solo uso», como en un grupo.
            esGrupo = esGrupo || esNotas,
            soportaUnaVez = soportaUnaVez,
            nombreDelOtro = nombreDelOtro,
            alCerrar = { fotosElegidas = emptyList(); fotosRecortadas = false },
            alEnviar = { fotos, pie, unaVez ->
                fotosElegidas = emptyList()
                fotosRecortadas = false
                // La burbuja sale ya; cada foto se limpia después, fuera del hilo
                // de la interfaz, y se envía en orden. Como toda foto: se
                // descodifica y se vuelve a codificar, sin metadatos. El pie va
                // con la primera.
                adjuntarVarios(fotos.map { "" to it.size.toLong() }, TipoEnvioPc.FOTO) { i, id ->
                    val bytes = fotos[i]
                    val pieDeEsta = if (i == 0) pie else ""
                    // O99: un GIF animado sale animado y limpio, no en JPEG.
                    val animada = prepararImagenEspecial(bytes, delTeclado = false)
                    if (animada != null) {
                        servicios.engine.sendAttachment(chatId, animada.first, animada.second, pie = pieDeEsta, unaVez = unaVez, msgId = id)
                    } else {
                        val limpia = Imagenes.procesarParaEnvio(bytes)
                        servicios.engine.sendAttachment(chatId, limpia.nombre, limpia.jpeg, pie = pieDeEsta, unaVez = unaVez, msgId = id)
                    }
                }
            },
        )
    }
    if (escaneando) {
        DialogoEscaner(servicios, chatId) { escaneando = false }
    }
    if (enviandoMonero) {
        DialogoEnviarMoneroAContacto(
            servicios, chatId, servicios.engine.state.value.contact(chatId)?.name ?: chatId.take(8),
        ) { enviandoMonero = false }
    }
    if (eligiendoLugar) {
        // Lo que viaja es un texto normal, con su cita si la había (§6.2).
        val enRespuesta = respondiendo?.id
        SelectorLugarPantalla(
            servicios,
            alEnviar = { texto ->
                eligiendoLugar = false
                ambito.launch {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            if (esGrupo) servicios.engine.sendGroupText(chatId, texto, replyTo = enRespuesta)
                            else servicios.engine.sendText(chatId, texto, replyTo = enRespuesta)
                        }
                    }
                }
            },
            alCerrar = { eligiendoLugar = false },
        )
    }
    if (grabandoVideo) {
        PantallaGrabarVideo(
            alVideo = { mp4 ->
                grabandoVideo = false
                val nombre = nombreVideo()
                adjuntar(nombre, mp4.size.toLong(), TipoEnvioPc.VIDEO) { id -> servicios.engine.sendAttachment(chatId, nombre, mp4, msgId = id) }
            },
            alCancelar = { grabandoVideo = false },
        )
    }
}

/**
 * Manda un fichero. Las fotos pequenas van **en memoria**, como en la app, para
 * que lleguen como foto y no como documento; lo demas va por trozos, que es lo
 * unico que aguanta varios GB y lo unico que se puede reanudar.
 */
/** Lo que puede salir mal al adjuntar, para poder decirlo con una cadena. */
internal enum class FalloAlAdjuntar { NINGUNO, DEMASIADO_GRANDE }

private fun enviarFichero(
    servicios: ServiciosEscritorio,
    chatId: String,
    esGrupo: Boolean,
    f: Fichero,
): FalloAlAdjuntar {
    val extension = f.name.substringAfterLast('.', "").lowercase()
    val pareceImagen = extension in Imagenes.EXTENSIONES && f.length() <= TOPE_IMAGEN

    // **Una imagen NO se manda tal cual.** Lleva dentro el modelo de la camara,
    // la fecha y muchas veces las coordenadas, y el nombre del fichero dice lo
    // suyo. [Imagenes] la descodifica y la vuelve a codificar, que es lo unico
    // que garantiza que no sobreviva nada que no sean pixeles, y le pone un
    // nombre generado. Es lo mismo que hace la app desde siempre.
    if (pareceImagen) {
        // O99: un GIF o WebP animado sale animado y limpio (no en JPEG).
        val animada = runCatching { prepararImagenEspecial(f.leerBytes(), delTeclado = false) }.getOrNull()
        if (animada != null) {
            servicios.engine.sendAttachment(chatId, animada.first, animada.second)
            return FalloAlAdjuntar.NINGUNO
        }
        val limpia = runCatching { Imagenes.procesarParaEnvio(f.leerBytes()) }.getOrNull()
        if (limpia != null) {
            servicios.engine.sendAttachment(chatId, limpia.nombre, limpia.jpeg)
            return FalloAlAdjuntar.NINGUNO
        }
        // Tenia extension de imagen pero no se pudo abrir: sigue como
        // documento, que es mejor que no enviar nada.
    }
    if (esGrupo) {
        // Un grupo va en abanico: una copia cifrada por miembro, y los envios
        // por trozos todavia no van por ahi. Asi que aqui SI hay tope, y se
        // dice: es mejor «no cabe» que un fallo mudo.
        if (f.length() > TOPE_EN_MEMORIA) return FalloAlAdjuntar.DEMASIADO_GRANDE
        servicios.engine.sendAttachment(chatId, f.name, f.leerBytes())
        return FalloAlAdjuntar.NINGUNO
    }
    // El motor lee el origen mientras envia por trozos (minutos u horas, y
    // reanuda tras cerrar la app): tiene que seguir ahi. En el iPhone la copia
    // del selector se muda a una carpeta del perfil; en un PC es el propio fichero.
    val nombre = f.name
    val tamanoFichero = f.length()
    val origen = conservarParaEnvio(f)
    servicios.engine.sendAttachmentStream(chatId, nombre, tamanoFichero, origen.absolutePath)
    // «Mis notas» no envía nada: el motor ya ha copiado el fichero entero al
    // almacén cifrado antes de volver, así que la copia conservada del iPhone
    // sobra y se borra ya, en vez de esperar una semana a la limpieza. En un
    // PC `origen` es el fichero del usuario (el mismo objeto): no se toca.
    if (chatId == servicios.engine.peerId && origen !== f && origen.absolutePath != f.absolutePath) {
        runCatching { origen.parentFile?.borrarRecursivo() }
    }
    return FalloAlAdjuntar.NINGUNO
}

/**
 * Pasa a «Mis notas» lo que otras apps dejaron en el depósito sellado
 * (docs/diseno-diario-notas.md §5.3 B): los ficheros por el camino de
 * siempre (las imágenes se recodifican: fuera metadatos) y el texto como una
 * nota. Devuelve cuántos depósitos recogió. Fuera del hilo de la interfaz.
 */
internal fun recogerDeposito(servicios: ServiciosEscritorio): Int {
    val deposito = servicios.deposito ?: return 0
    val yo = servicios.engine.peerId
    return deposito.recoger { r ->
        for (f in r.ficheros) enviarFichero(servicios, yo, esGrupo = false, f)
        r.texto?.let { servicios.engine.sendText(yo, it) }
    }
}

/**
 * Guarda en «Mis notas» lo soltado o pegado desde fuera (diario, §5.5):
 * hasta [MAX_SOLTADOS] archivos, cada uno por el camino de siempre (las
 * imágenes se recodifican: fuera metadatos), o el texto como una nota.
 * Fuera del hilo de la interfaz.
 */
internal fun guardarSoltado(servicios: ServiciosEscritorio, chatId: String, llegado: Soltado) {
    for (f in llegado.ficheros.take(MAX_SOLTADOS)) {
        runCatching { enviarFichero(servicios, chatId, esGrupo = false, f) }
    }
    if (llegado.ficheros.isEmpty()) {
        llegado.texto?.let { texto -> runCatching { servicios.engine.sendText(chatId, texto) } }
    }
}

/** El velo que dice dónde va a caer lo que se arrastra. Va debajo del contenido: no roba el foco ni el soltar. */
@Composable
private fun AvisoDeSoltar() {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(Res.string.notas_soltar_aqui),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Bytes en algo que se pueda leer de un vistazo. */
internal fun tamano(bytes: Long): String = when {
    // `Locale.getDefault()` y no `ROOT`: en castellano y en ruso el separador
    // decimal es la coma, y «1.5 MB» se lee mal en las dos.
    bytes >= 1L shl 30 -> formatearDecimales(bytes / (1L shl 30).toDouble(), 1) + " GB"
    bytes >= 1L shl 20 -> formatearDecimales(bytes / (1L shl 20).toDouble(), 1) + " MB"
    bytes >= 1024 -> "${bytes / 1024} KB"
    else -> "$bytes B"
}

/** Mis notas: las tres pestañas bajo la cabecera: el chat de siempre, el diario y la agenda. */
@Composable
private fun PestanasDeNotas(pestana: Int, alCambiar: (Int) -> Unit) {
    androidx.compose.material3.TabRow(
        selectedTabIndex = pestana,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        for ((i, texto) in listOf(
            Res.string.agenda_pestana_notas,
            Res.string.diario_pestana,
            Res.string.agenda_pestana_agenda,
        ).withIndex()) {
            androidx.compose.material3.Tab(
                selected = pestana == i,
                onClick = { alCambiar(i) },
                text = { Text(stringResource(texto)) },
            )
        }
    }
}

/**
 * Una nota con casillas (docs/diseno-calendario-notas.md §4.4). Por debajo es
 * texto plano con `[ ]` y `[x]`; aqui cada una de esas lineas se pinta con su
 * casilla, y tocarla reescribe esa linea.
 */
@Composable
private fun CuerpoConCasillas(cuerpo: String, alMarcar: (linea: Int) -> Unit) {
    val lineas = remember(cuerpo) { es.secureaudit.privchat.agenda.Casillas.lineas(cuerpo) }
    Column {
        lineas.forEachIndexed { i, l ->
            if (l.casilla) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(
                        checked = l.hecha,
                        onCheckedChange = { alMarcar(i) },
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        l.texto,
                        style = MaterialTheme.typography.bodyMedium,
                        textDecoration = if (l.hecha) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                        color = if (l.hecha) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            } else if (l.texto.isNotEmpty() || i < lineas.lastIndex) {
                Text(l.texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

/**
 * La barra del modo seleccion, como en Android: cuantos van marcados,
 * cancelar, reenviarlos todos a un contacto (en orden) o borrarlos aqui.
 */
@Composable
private fun BarraSeleccion(cuantos: Int, alCancelar: () -> Unit, alReenviar: () -> Unit, alBorrar: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = alCancelar) { Text(stringResource(Res.string.cancel)) }
        Text(
            pluralStringResource(Res.plurals.chat_seleccionados, cuantos, cuantos),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        TextButton(onClick = alReenviar) { Text(stringResource(Res.string.msg_forward)) }
        TextButton(onClick = alBorrar) { Text(stringResource(Res.string.msg_delete), color = MaterialTheme.colorScheme.error) }
    }
}

/** Dónde está la lista de la conversación, para saber si ha crecido por abajo sin moverse. */
private data class SitioLista(val indice: Int, val desplazamiento: Int, val alto: Int, val quedaAbajo: Boolean)

/** La tarjeta de enlace de una nota, recordada por cuerpo (docs/diseno-diario-notas.md §6). */
@Composable
internal fun tarjetaEnlaceDe(body: String): es.secureaudit.privchat.agenda.TarjetaEnlace? =
    remember(body) { es.secureaudit.privchat.agenda.TarjetasEnlace.de(body) }

/**
 * Un enlace guardado en «Mis notas»: el dominio en grande, el título que
 * vino con él y la nota de la persona. Sin imagen y sin pedir nada a nadie.
 * Tocarla entrega la URL a [alEnlace], que enseña el aviso de siempre.
 */
@Composable
internal fun TarjetaEnlaceNota(tarjeta: es.secureaudit.privchat.agenda.TarjetaEnlace, alEnlace: (String) -> Unit) {
    Column {
        androidx.compose.material3.Surface(
            onClick = { alEnlace(tarjeta.url) },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                if (tarjeta.titulo.isNotEmpty()) {
                    Text(
                        tarjeta.titulo,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        maxLines = 3,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    tarjeta.dominio,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Text(
                    tarjeta.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
        if (tarjeta.nota.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(tarjeta.nota, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
