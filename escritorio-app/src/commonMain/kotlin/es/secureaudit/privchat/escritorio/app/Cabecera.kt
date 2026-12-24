@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.app.recursos.nota_menu
import es.secureaudit.privchat.escritorio.app.recursos.fondo_menu
import es.secureaudit.privchat.escritorio.app.recursos.chat_galeria
import es.secureaudit.privchat.escritorio.app.recursos.ic_texto
import es.secureaudit.privchat.escritorio.app.recursos.ic_fondo
import es.secureaudit.privchat.escritorio.app.recursos.ic_galeria
import es.secureaudit.privchat.escritorio.app.recursos.ic_buscar
import es.secureaudit.privchat.escritorio.app.recursos.ic_mas
import es.secureaudit.privchat.escritorio.app.recursos.ic_mas
import es.secureaudit.privchat.escritorio.app.recursos.ic_telefono
import es.secureaudit.privchat.escritorio.app.recursos.ic_video
import es.secureaudit.privchat.escritorio.app.recursos.volver
import es.secureaudit.privchat.escritorio.app.recursos.ic_atras
import androidx.compose.material3.IconButton
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import es.secureaudit.privchat.chat.ChatEngine
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.admiteLlamadas
import es.secureaudit.privchat.llamada.DisponibilidadLlamada
import es.secureaudit.privchat.chat.GrupoUi
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_activo
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_enlazado_corto
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_menu
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_menu
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_sin_claves
import es.secureaudit.privchat.escritorio.app.recursos.ic_archivo
import es.secureaudit.privchat.escritorio.app.recursos.ic_red
import es.secureaudit.privchat.escritorio.app.recursos.paquete_error_guardar
import es.secureaudit.privchat.escritorio.app.recursos.paquete_menu_crear
import es.secureaudit.privchat.escritorio.app.recursos.paquete_menu_importar
import es.secureaudit.privchat.escritorio.app.recursos.paquete_nada
import es.secureaudit.privchat.escritorio.app.recursos.paquete_nombre
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.*
import es.secureaudit.privchat.escritorio.app.recursos.bloquear
import es.secureaudit.privchat.escritorio.app.recursos.denunciar
import es.secureaudit.privchat.escritorio.app.recursos.bloquear_confirm_texto
import es.secureaudit.privchat.escritorio.app.recursos.bloquear_confirm_titulo
import es.secureaudit.privchat.escritorio.app.recursos.buscar
import es.secureaudit.privchat.escritorio.app.recursos.llamada_boton
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_desactivar
import es.secureaudit.privchat.escritorio.app.recursos.llamada_video_boton
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.chat_clear
import es.secureaudit.privchat.escritorio.app.recursos.chat_clear_confirm
import es.secureaudit.privchat.escritorio.app.recursos.chat_clear_text
import es.secureaudit.privchat.escritorio.app.recursos.chat_clear_title
import es.secureaudit.privchat.escritorio.app.recursos.chat_delete_confirm
import es.secureaudit.privchat.escritorio.app.recursos.chat_delete_contact
import es.secureaudit.privchat.escritorio.app.recursos.chat_delete_explanation
import es.secureaudit.privchat.escritorio.app.recursos.chat_delete_title
import es.secureaudit.privchat.escritorio.app.recursos.chat_ephemeral_menu
import es.secureaudit.privchat.escritorio.app.recursos.chat_rename
import es.secureaudit.privchat.escritorio.app.recursos.chat_rename_explanation
import es.secureaudit.privchat.escritorio.app.recursos.notas_subtitulo_telefono
import es.secureaudit.privchat.escritorio.app.recursos.group_rename_explanation
import es.secureaudit.privchat.escritorio.app.recursos.chat_rename_title
import es.secureaudit.privchat.escritorio.app.recursos.chat_save
import es.secureaudit.privchat.escritorio.app.recursos.chat_it_does_not_match
import es.secureaudit.privchat.escritorio.app.recursos.chat_it_matches
import es.secureaudit.privchat.escritorio.app.recursos.desbloquear
import es.secureaudit.privchat.escritorio.app.recursos.panico_contacto_menu
import es.secureaudit.privchat.escritorio.app.recursos.panico_contacto_tope
import es.secureaudit.privchat.escritorio.app.recursos.voz_distorsion_menu
import es.secureaudit.privchat.escritorio.app.recursos.voz_distorsion_titulo
import es.secureaudit.privchat.escritorio.app.recursos.voz_distorsion_texto
import es.secureaudit.privchat.escritorio.app.recursos.voz_distorsion_activar
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono_distorsion
import es.secureaudit.privchat.escritorio.app.recursos.ephemeral_1h
import es.secureaudit.privchat.escritorio.app.recursos.ephemeral_24h
import es.secureaudit.privchat.escritorio.app.recursos.ephemeral_7d
import es.secureaudit.privchat.escritorio.app.recursos.ephemeral_explanation
import es.secureaudit.privchat.escritorio.app.recursos.ephemeral_off
import es.secureaudit.privchat.escritorio.app.recursos.encuesta_nueva
import es.secureaudit.privchat.escritorio.app.recursos.group_menu_add
import es.secureaudit.privchat.escritorio.app.recursos.group_menu_members
import es.secureaudit.privchat.escritorio.app.recursos.group_menu_propose
import es.secureaudit.privchat.escritorio.app.recursos.group_menu_leave
import es.secureaudit.privchat.escritorio.app.recursos.group_leave_confirm
import es.secureaudit.privchat.escritorio.app.recursos.group_members_count
import es.secureaudit.privchat.escritorio.app.recursos.group_conectados
import es.secureaudit.privchat.escritorio.app.recursos.opciones
import es.secureaudit.privchat.escritorio.app.recursos.qr_escanear
import es.secureaudit.privchat.escritorio.app.recursos.qr_mi_codigo
import es.secureaudit.privchat.escritorio.app.recursos.verificado
import es.secureaudit.privchat.escritorio.app.recursos.verify_title
import es.secureaudit.privchat.escritorio.app.recursos.ic_anadir_persona
import es.secureaudit.privchat.escritorio.app.recursos.ic_aviso
import es.secureaudit.privchat.escritorio.app.recursos.ic_borrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_candado
import es.secureaudit.privchat.escritorio.app.recursos.ic_escoba
import es.secureaudit.privchat.escritorio.app.recursos.ic_miembros
import es.secureaudit.privchat.escritorio.app.recursos.ic_renombrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_salir
import es.secureaudit.privchat.escritorio.app.recursos.ic_seleccion
import es.secureaudit.privchat.escritorio.app.recursos.ic_temporizador
import es.secureaudit.privchat.escritorio.app.recursos.ic_verificar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.clickable
import es.secureaudit.p2pmsg.comun.escribirBytes
import es.secureaudit.p2pmsg.comun.leerBytes
import es.secureaudit.privchat.escritorio.app.recursos.curacion_arreglando
import es.secureaudit.privchat.escritorio.app.recursos.curacion_menu
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.protocol.Grupo
import es.secureaudit.p2pmsg.protocol.PerfilPayload
import es.secureaudit.privchat.escritorio.Imagenes
import kotlinx.coroutines.CoroutineScope

/**
 * La cabecera de la conversacion: quien es, si esta verificado, y todo lo que
 * se puede hacer con **la conversacion entera** (no con un mensaje suelto).
 *
 * El verde del «verificado» es el mismo verde de la app a proposito: ahi un
 * color significa algo, y no puede significar otra cosa en otra pantalla.
 */
/** Lo que una puerta de prueba (`--pantalla chat-en-persona`) abre encima del chat, una vez. */
internal object PuertaDePrueba {
    var dialogoDelChat: String? = null
    fun tomar(cual: String): Boolean = (dialogoDelChat == cual).also { if (it) dialogoDelChat = null }
}

@Composable
fun CabeceraChat(
    servicios: ServiciosEscritorio,
    chatId: String,
    esGrupo: Boolean,
    contacto: ContactUi?,
    grupo: GrupoUi?,
    /** Mis notas: cuantas citas y tareas por venir se llevaria «vaciar» (§10.1). */
    porVenir: Int = 0,
    /** Mis notas: tocar la foto o el nombre abre «Mi perfil», como en un chat abre el del contacto. */
    alMiPerfil: (() -> Unit)? = null,
    buscando: Boolean,
    alBuscar: () -> Unit,
    contactos: List<ContactUi> = emptyList(),
    /** En el telefono: con «Volver» delante y el fondo de barra, como la de Android. */
    alVolver: (() -> Unit)? = null,
    /** Lo compartido en el chat (Android: «Multimedia del chat»). */
    alGaleria: (() -> Unit)? = null,
    /** El fondo del chat y como cambiarlo (token de `FondosChat`, null = ninguno). */
    fondo: String? = null,
    alCambiarFondo: ((String?) -> Unit)? = null,
    /** La nota privada y como guardarla. */
    nota: String? = null,
    alCambiarNota: ((String) -> Unit)? = null,
    /**
     * 15-11 (§18, O101/O102): las banderas de los diálogos y lo que hace la
     * cabecera, compartidos con el perfil del contacto, que las enciende.
     */
    acciones: AccionesChatPc = rememberAccionesChatPc(chatId),
    /**
     * En un grupo: la llamada viva de otra persona que hay en el chat, si la
     * hay (docs/diseno-llamadas-grupo-y-directos.md §14.2). Se pregunta al
     * pulsar el teléfono, no antes: una tarjeta caduca sola con el reloj.
     */
    salaActiva: (() -> es.secureaudit.privchat.chat.SalaUi?)? = null,
) {
    // Mis notas: ni se verifica, ni se bloquea, ni se borra, ni tiene otro
    // extremo con el que hablar en persona. Lo que no aplica no se enseña.
    val esNotas = contacto?.esPropio == true
    // Llamar (docs/diseno-videollamadas.md, «Disponibilidad por chat»): el icono
    // sale siempre en un chat 1:1, si este aparato tiene micro y altavoz.
    val ofreceLlamar = contacto != null && !esGrupo && servicios.mediosLlamada != null && contacto.admiteLlamadas()
    var disponibilidadLlamada by remember(chatId) { mutableStateOf<DisponibilidadLlamada?>(null) }
    // Lo que se hará al activarlas si el otro ya las tiene: la llamada que se pedía.
    var dialogoLlamadas by remember(chatId) { mutableStateOf<(() -> Unit)?>(null) }
    var eligiendoFondo by acciones::eligiendoFondo
    var editandoNota by acciones::editandoNota
    var menu by remember { mutableStateOf(false) }
    // «En persona» y el paquete (docs/diseno-sin-internet.md §7, §11).
    var enPersonaDialogo by acciones::enPersonaDialogo
    var mallaPropiaDialogo by acciones::mallaPropiaDialogo
    var paqueteDialogo by remember { mutableStateOf(false) }
    // El paquete se sella al guardarlo, no al abrir la pantalla (27-09).
    var paqueteResumen by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    var paqueteCreado by remember { mutableStateOf<es.secureaudit.privchat.chat.ChatEngine.PaqueteCreado?>(null) }
    var paqueteFase by remember { mutableStateOf(FasePaquetePc.PREPARADO) }
    var paqueteOcupado by remember { mutableStateOf(false) }
    var paqueteRecibido by remember { mutableStateOf<Triple<String?, Int, Int>?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    // Contactos de panico y voz distorsionada (docs/diseno-panico-y-voz.md §7.2).
    var vozDialogo by acciones::vozDialogo
    val hayPinPanico = remember { servicios.conDispositivo && runCatching { servicios.hayPinDePanico() }.getOrDefault(false) }
    val textoTopePanico = stringResource(Res.string.panico_contacto_tope)
    val estadoCerca by servicios.cerca.estado.collectAsState()
    val enPersonaHasta = contacto?.address?.let { dir -> estadoCerca.objetivos.firstOrNull { it.direccion == dir && !it.invitacion }?.hastaMs }
    val enPersonaEnlazado = contacto?.address?.let { it in estadoCerca.enlaces } == true
    val tituloGuardar = stringResource(Res.string.paquete_menu_crear)
    val tituloImportar = stringResource(Res.string.paquete_menu_importar)
    val nombreSugerido = stringResource(Res.string.paquete_nombre)
    val textoErrorGuardar = stringResource(Res.string.paquete_error_guardar)
    val nombreEnTextos = contacto?.name ?: grupo?.nombre.orEmpty()
    val textoNada = stringResource(Res.string.paquete_nada, nombreEnTextos)
    val textoSinClaves = stringResource(Res.string.en_persona_sin_claves, nombreEnTextos)
    // Parado por una mudanza (O89): «No disponible», sin motivo (regla O93).
    val textoNoDisponible = stringResource(Res.string.no_disponible)
    var renombrando by acciones::renombrando
    var vaciando by acciones::vaciando
    var borrando by acciones::borrando
    var bloqueando by acciones::bloqueando
    var denunciando by acciones::denunciando
    var ttl by acciones::ttl
    var verificando by acciones::verificando
    // §19.7 (O113): compartidas con el perfil del grupo, que también las enciende.
    var saliendo by acciones::saliendo
    var anadiendo by acciones::anadiendo
    var encuesta by acciones::encuesta
    val ambito = rememberCoroutineScope()

    // O51/O52 (docs/diseno-apariencia.md §12): la foto en grande al tocar el
    // avatar, y lo que Android ofrece en el menú del grupo y aquí faltaba.
    var viendoFoto by acciones::viendoFoto
    var fotoGrupoDialogo by acciones::fotoGrupoDialogo
    var permisosDialogo by acciones::permisosDialogo
    var borrandoGrupo by acciones::borrandoGrupo
    // Un contacto caducado (identidad de 1.x) no tiene claves: ni verificar,
    // ni «En persona», ni malla, ni paquete, ni pánico, ni voz (Android, igual).
    val caducado = contacto?.caducado == true

    val titulo = contacto?.name ?: grupo?.nombre.orEmpty()
    val foto = contacto?.foto ?: grupo?.foto
    // El perfil del contacto (§18): solo un contacto de verdad, ni grupo ni Mis notas.
    // §19.7 (O113): y el del grupo, que se abre igual, tocando la cabecera.
    val miPerfil = alMiPerfil.takeIf { contacto?.esPropio == true }
    val conPerfil = tienePerfil(contacto, esGrupo) || (esGrupo && grupo != null) || miPerfil != null

    // Llamar y videollamar: si el chat aún no las tiene listas, primero su diálogo.
    val hacerVideollamada = { ambito.launch(Dispatchers.IO) { runCatching { servicios.llamadas.llamar(chatId, conVideo = true) } }; Unit }
    val hacerLlamada = { ambito.launch(Dispatchers.IO) { runCatching { servicios.llamadas.llamar(chatId) } }; Unit }
    val videollamar = { if (disponibilidadLlamada == DisponibilidadLlamada.LISTA) hacerVideollamada() else { dialogoLlamadas = hacerVideollamada } }
    val llamar = { if (disponibilidadLlamada == DisponibilidadLlamada.LISTA) hacerLlamada() else { dialogoLlamadas = hacerLlamada } }
    fun crearPaquete() {
        val c = contacto ?: return
        paqueteCreado = null
        paqueteFase = FasePaquetePc.PREPARADO
        paqueteResumen = null
        paqueteOcupado = true
        paqueteDialogo = true
        ambito.launch {
            paqueteResumen = withContext(Dispatchers.IO) {
                runCatching { servicios.engine.resumenPaquete(c.peerId) }.getOrNull()
            }
            paqueteOcupado = false
        }
    }
    fun importarPaquete() {
        ambito.launch(Dispatchers.IO) {
            Ficheros.abrir(tituloImportar) { fichero ->
                // En el iPhone esto vuelve en el hilo principal:
                // abrir el paquete se hace fuera de él.
                if (fichero != null) ambito.launch(Dispatchers.IO) {
                    val resultado = runCatching { servicios.engine.importarPaquete(fichero.leerBytes()) }.getOrNull()
                    Ficheros.terminar(fichero)
                    paqueteRecibido = if (resultado == null) {
                        Triple(null, 0, 0)
                    } else {
                        Triple(nombreEnTextos, resultado.abiertos, resultado.nSobres)
                    }
                }
            }
        }
    }
    fun alternarPanico() {
        val c = contacto ?: return
        val quiere = !c.avisoPanico
        ambito.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { servicios.engine.setAvisoPanico(c.peerId, quiere) }.isSuccess }
            if (!ok) aviso = textoTopePanico
        }
    }
    fun alternarVoz() {
        // El interruptor es por contacto y, desde las notas de voz de grupo
        // (docs/diseno-llamadas-grupo-y-directos.md §8.3), tambien por grupo.
        val encendida = if (esGrupo) grupo?.vozDistorsionada ?: return else contacto?.vozDistorsionada ?: return
        if (encendida) {
            ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.setVozDistorsionada(chatId, false) } }
        } else {
            vozDialogo = true
        }
    }
    acciones.llamar = if (ofreceLlamar) llamar else null
    acciones.videollamar = if (ofreceLlamar && servicios.mediosVideo != null) videollamar else null
    acciones.llamadasActivas = ofreceLlamar &&
        (disponibilidadLlamada == DisponibilidadLlamada.LISTA || disponibilidadLlamada == DisponibilidadLlamada.ESPERANDO)
    acciones.desactivarLlamadas = { ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.activarLlamadas(chatId, false) } } }
    acciones.crearPaquete = ::crearPaquete
    acciones.importarPaquete = ::importarPaquete
    acciones.alternarPanico = ::alternarPanico
    acciones.alternarVoz = ::alternarVoz
    acciones.desbloquear = { ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.setBloqueado(chatId, false) } } }

    var anchoFila by remember { mutableStateOf(Int.MAX_VALUE) }
    // La barra de Android (ui/ChatScreen.kt, TopAppBar): fondo surfaceContainer
    // en el teléfono y en el PC, y sin raya debajo (fase 2 de
    // docs/diseno-apariencia.md, punto 9). En el teléfono, 8 dp arriba y abajo
    // con los botones de 48 dan los 64 dp de la barra de Android.
    Row(
        modifier = Modifier.fillMaxWidth().onSizeChanged { anchoFila = it.width }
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
        // §18.1 (O101, 15-11): foto de 40 dp y, en un contacto, foto y nombre
        // abren su perfil (la foto en grande se ve desde ahí). En un grupo o
        // en Mis notas, tocar la foto la enseña grande, como antes.
        Row(
            modifier = Modifier.weight(1f)
                .then(
                    if (conPerfil) Modifier.clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = stringResource(Res.string.perfil_cd, titulo)) {
                            if (miPerfil != null) miPerfil() else acciones.perfil = !acciones.perfil
                        }
                    else Modifier,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Box(if (!conPerfil && foto != null) Modifier.clip(CircleShape).clickable { viendoFoto = true } else Modifier) {
            Avatar(nombre = titulo, id = chatId, foto = foto, tamano = 40.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            // titleMedium en seminegrita, como el nombre de ui/ChatScreen.kt.
            Text(
                titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val debajo = when {
                // Los que **estan**: la lista trae tambien a los propuestos,
                // los invitados y los que se fueron, y contarlos a todos diria
                // que el grupo es mas grande de lo que es.
                // 2.15 (§5): mientras falte sesion con alguno, se dice.
                grupo != null && grupo.estado == "activo" && grupo.conectados < grupo.companeros -> stringResource(
                    Res.string.group_conectados, grupo.conectados, grupo.companeros,
                )
                grupo != null -> stringResource(
                    Res.string.group_members_count,
                    grupo.miembros.count { it.estado == "activo" },
                )
                esNotas -> stringResource(if (enTelefono) Res.string.notas_subtitulo_telefono else Res.string.notas_subtitulo)
                else -> ""
            }
            // §18.1 (O101): bajo el nombre, UNA línea. En un contacto, solo la
            // confianza con su escudo; los grupos y la procedencia, al perfil.
            // «En persona» encendido no va aquí: es un icono en la barra (O51).
            if (contacto != null && !esNotas && !esGrupo) {
                LineaConfianza(contacto, MaterialTheme.typography.labelSmall)
            } else {
                Text(
                    debajo,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        }
        // «En persona» encendido con este contacto: el icono de Android
        // (`IndicadorEnPersona`, ui/EnPersonaUi.kt), delante de las llamadas;
        // en primary si hay enlace, y tocarlo abre su pantalla. En el PC, con
        // su nombre al lado como Llamar y Buscar (14-11-2026, pedido por el
        // usuario): el nombre es el estado («conectado» o lo que queda), y
        // solo el icono en el teléfono o si la ventana no da para el texto.
        if (contacto != null && enPersonaHasta != null && enPersonaHasta > es.secureaudit.p2pmsg.comun.ahoraMs()) {
            val descripcion = if (enPersonaEnlazado) stringResource(Res.string.en_persona_enlazado_corto)
            else stringResource(Res.string.en_persona_activo, tiempoRestantePc(enPersonaHasta))
            val colorEnPersona = if (enPersonaEnlazado) colorVerificado else MaterialTheme.colorScheme.onSurfaceVariant
            val conTextoEnPersona = alVolver == null && with(LocalDensity.current) { anchoFila.toDp() } >= ANCHO_EN_PERSONA_CON_TEXTO
            if (conTextoEnPersona) {
                TextButton(onClick = { enPersonaDialogo = true }) {
                    IconoPc(Res.drawable.ic_en_persona, "", tamano = 18.dp, color = colorEnPersona)
                    Spacer(Modifier.width(6.dp))
                    Text(descripcion, style = MaterialTheme.typography.labelLarge, color = colorEnPersona)
                }
            } else {
                IconButton(onClick = { enPersonaDialogo = true }) {
                    IconoPc(Res.drawable.ic_en_persona, descripcion, tamano = 24.dp, color = colorEnPersona)
                }
            }
        }
        if (ofreceLlamar) {
            val estadoMotor by servicios.engine.state.collectAsState()
            val versionLlamadas by servicios.engine.versionLlamadas.collectAsState()
            LaunchedEffect(chatId, estadoMotor, versionLlamadas) {
                disponibilidadLlamada = withContext(Dispatchers.IO) { runCatching { servicios.engine.disponibilidadLlamada(chatId) }.getOrNull() }
            }
            run {
                // En el PC, icono y nombre, como Buscar y Opciones a su lado
                // (09-11-2026). Solo icono en el teléfono,
                // como en Android, y si la ventana es tan estrecha que el nombre
                // echaría a «Opciones» fuera.
                val conTexto = alVolver == null && with(LocalDensity.current) { anchoFila.toDp() } >= 680.dp
                if (servicios.mediosVideo != null) {
                    if (conTexto) {
                        TextButton(onClick = videollamar) { IconoYTexto(Res.drawable.ic_video, stringResource(Res.string.llamada_video_boton)) }
                    } else {
                        // El `Icon` de ui/ChatScreen.kt: 24 dp en primary.
                        IconButton(onClick = videollamar) {
                            IconoPc(Res.drawable.ic_video, stringResource(Res.string.llamada_video_boton), tamano = 24.dp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if (conTexto) {
                    TextButton(onClick = llamar) { IconoYTexto(Res.drawable.ic_telefono, stringResource(Res.string.llamada_boton)) }
                } else {
                    IconButton(onClick = llamar) {
                        IconoPc(Res.drawable.ic_telefono, stringResource(Res.string.llamada_boton), tamano = 24.dp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        // La llamada de grupo (docs/diseno-llamadas-grupo-y-directos.md §14.2): un
        // teléfono en la cabecera de un grupo vivo, si este aparato tiene micro
        // y altavoz. Lo que pasa al pulsarlo (activar, unirse o empezar) y sus
        // diálogos viven en SalasPc.kt.
        if (esGrupo && grupo != null && grupo.estado == "activo" && !grupo.caducado && servicios.mediosLlamada != null) {
            BotonSalaCabeceraPc(
                servicios = servicios,
                grupo = grupo,
                // Con su nombre donde lo lleva «Llamar» en un chat 1:1: en el PC y con la ventana ancha.
                conTexto = alVolver == null && with(LocalDensity.current) { anchoFila.toDp() } >= 680.dp,
                salaActiva = { salaActiva?.invoke() },
            )
        }
        dialogoLlamadas?.let { accion ->
            DialogoLlamadasChat(
                nombre = contacto?.name.orEmpty(),
                disponibilidad = disponibilidadLlamada,
                alCerrar = { dialogoLlamadas = null },
                alActivar = { si ->
                    val otroLista = disponibilidadLlamada == DisponibilidadLlamada.INVITA
                    dialogoLlamadas = null
                    ambito.launch(Dispatchers.IO) {
                        runCatching { servicios.engine.activarLlamadas(chatId, si) }
                        if (si && otroLista) accion()
                    }
                },
                alEncender = {
                    dialogoLlamadas = null
                    servicios.recibirLlamadas(true)
                },
            )
        }
        if (alVolver == null) {
            TextButton(onClick = alBuscar) {
                IconoYTexto(Res.drawable.ic_buscar, stringResource(Res.string.buscar))
            }
        }
        Box {
            if (alVolver != null) {
                // Como en Android: el boton «Mas» es un icono y la busqueda esta dentro del menu.
                // `BotonMas` de ui/Components.kt: 24 dp, onSurfaceVariant (el de las acciones de la barra).
                IconButton(onClick = { menu = true }) { IconoPc(Res.drawable.ic_mas, stringResource(Res.string.opciones), tamano = 24.dp) }
            } else {
                TextButton(onClick = { menu = true }) {
                    IconoYTexto(Res.drawable.ic_mas, stringResource(Res.string.opciones))
                }
            }
            // O50/O52: el orden, los textos, los iconos y los colores de los
            // menús de Android (ui/ChatScreen.kt y ui/GrupoChatScreen.kt), sin
            // separadores, que Android no pone. En el PC «Buscar» está en la barra.
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (alVolver != null) {
                    DropdownMenuItem(
                        leadingIcon = { IconoPc(Res.drawable.ic_buscar, stringResource(Res.string.chat_search)) },
                        text = { Text(stringResource(Res.string.chat_search)) },
                        onClick = { menu = false; alBuscar() },
                    )
                }
                if (esGrupo && grupo != null) {
                    // §19.7 (O113, 16-11): el ⋮ del grupo se queda con lo de
                    // diario; miembros, añadir, foto, permisos, encuesta,
                    // renombrar, nota, denunciar, salir y borrar viven en
                    // el perfil del grupo («Ver el grupo»).
                    DropdownMenuItem(
                        leadingIcon = { IconoPc(Res.drawable.ic_info, stringResource(Res.string.perfil_ver_grupo)) },
                        text = { Text(stringResource(Res.string.perfil_ver_grupo)) },
                        onClick = { menu = false; acciones.perfil = true },
                    )
                    if (alGaleria != null) {
                        DropdownMenuItem(
                            leadingIcon = { IconoPc(Res.drawable.ic_galeria, stringResource(Res.string.chat_galeria)) },
                            text = { Text(stringResource(Res.string.chat_galeria)) },
                            onClick = { menu = false; alGaleria() },
                        )
                    }
                    DropdownMenuItem(
                        leadingIcon = { IconoPc(Res.drawable.ic_temporizador, stringResource(Res.string.chat_ephemeral_menu)) },
                        text = { Text(stringResource(Res.string.chat_ephemeral_menu)) },
                        onClick = { menu = false; ttl = true },
                    )
                    // Traducción de los chats (docs/diseno-traduccion-chats.md §7.3): por grupo.
                    EntradaTraducirSiempre(Res.string.trad_siempre_grupo) { menu = false }
                    if (alCambiarFondo != null) {
                        DropdownMenuItem(
                            leadingIcon = { IconoPc(Res.drawable.ic_fondo, stringResource(Res.string.fondo_menu)) },
                            text = { Text(stringResource(Res.string.fondo_menu)) },
                            onClick = { menu = false; eligiendoFondo = true },
                        )
                    }
                    DropdownMenuItem(
                        leadingIcon = { IconoPc(Res.drawable.ic_escoba, stringResource(Res.string.chat_clear)) },
                        text = { Text(stringResource(Res.string.chat_clear)) },
                        onClick = { menu = false; vaciando = true },
                    )
                } else {
                    if (conPerfil) DropdownMenuItem(
                        leadingIcon = { IconoPc(Res.drawable.ic_info, stringResource(Res.string.perfil_ver)) },
                        text = { Text(stringResource(Res.string.perfil_ver)) },
                        onClick = { menu = false; acciones.perfil = true },
                    )
                    if (alGaleria != null) {
                        DropdownMenuItem(
                            leadingIcon = { IconoPc(Res.drawable.ic_galeria, stringResource(Res.string.chat_galeria)) },
                            text = { Text(stringResource(Res.string.chat_galeria)) },
                            onClick = { menu = false; alGaleria() },
                        )
                    }
                    if (!esNotas) DropdownMenuItem(
                        leadingIcon = { IconoPc(Res.drawable.ic_temporizador, stringResource(Res.string.chat_ephemeral_menu)) },
                        text = { Text(stringResource(Res.string.chat_ephemeral_menu)) },
                        onClick = { menu = false; ttl = true },
                    )
                    // Traducción de los chats (docs/diseno-traduccion-chats.md §7.3): por chat. En Mis notas no hay.
                    if (!esNotas) EntradaTraducirSiempre(Res.string.trad_siempre_chat) { menu = false }
                    if (alCambiarFondo != null) {
                        DropdownMenuItem(
                            leadingIcon = { IconoPc(Res.drawable.ic_fondo, stringResource(Res.string.fondo_menu)) },
                            text = { Text(stringResource(Res.string.fondo_menu)) },
                            onClick = { menu = false; eligiendoFondo = true },
                        )
                    }
                    // «Vaciar» sin rojo, como Android: lo rojo es borrar (que vive en el perfil).
                    DropdownMenuItem(
                        leadingIcon = { IconoPc(Res.drawable.ic_escoba, stringResource(Res.string.chat_clear)) },
                        text = { Text(stringResource(Res.string.chat_clear)) },
                        onClick = { menu = false; vaciando = true },
                    )
                }
            }
        }
    }
    // Sin `Divider` debajo: la TopAppBar de Android no lo lleva; la separa su fondo.

    if (renombrando) {
        DialogoTexto(
            titulo = stringResource(Res.string.chat_rename_title),
            // Un grupo dice cómo lo llamó el admin, como Android (O77).
            explicacion = grupo?.let { stringResource(Res.string.group_rename_explanation, it.nombreOficial) }
                ?: stringResource(Res.string.chat_rename_explanation),
            // El nombre guardado, no el pintado: este puede llevar «~» o el grupo.
            inicial = contacto?.nombreLocal ?: titulo,
            confirmar = stringResource(Res.string.chat_save),
            alCerrar = { renombrando = false },
            alConfirmar = { nombre ->
                ambito.launch {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            if (esGrupo) servicios.engine.renameGroupLocal(chatId, nombre)
                            else servicios.engine.renameContact(chatId, nombre)
                        }
                    }
                    renombrando = false
                }
            },
        )
    }
    if (vaciando && esNotas && porVenir > 0) {
        // Con los numeros delante, y marcado lo que no se lleva las citas por venir (§10.1).
        var conservar by remember { mutableStateOf(true) }
        androidx.compose.material3.AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { vaciando = false },
            title = { Text(stringResource(Res.string.chat_clear_title)) },
            text = {
                Column {
                    Text(org.jetbrains.compose.resources.pluralStringResource(Res.plurals.agenda_vaciar_aviso, porVenir, porVenir))
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().clickable { conservar = true }, verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(selected = conservar, onClick = { conservar = true })
                        Text(stringResource(Res.string.agenda_vaciar_notas))
                    }
                    Row(Modifier.fillMaxWidth().clickable { conservar = false }, verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(selected = !conservar, onClick = { conservar = false })
                        Text(stringResource(Res.string.agenda_vaciar_todo))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val quedarse = conservar
                    ambito.launch {
                        withContext(Dispatchers.IO) { runCatching { servicios.engine.clearConversation(chatId, quedarse) } }
                        vaciando = false
                    }
                }) { Text(stringResource(Res.string.chat_clear_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { vaciando = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    } else if (vaciando) {
        DialogoConfirmar(
            titulo = stringResource(Res.string.chat_clear_title),
            texto = stringResource(Res.string.chat_clear_text),
            confirmar = stringResource(Res.string.chat_clear_confirm),
            alCerrar = { vaciando = false },
            alConfirmar = {
                ambito.launch {
                    withContext(Dispatchers.IO) { runCatching { servicios.engine.clearConversation(chatId) } }
                    vaciando = false
                }
            },
        )
    }
    if (borrando) {
        DialogoConfirmar(
            titulo = stringResource(Res.string.chat_delete_title, titulo),
            texto = stringResource(Res.string.chat_delete_explanation),
            confirmar = stringResource(Res.string.chat_delete_confirm),
            alCerrar = { borrando = false },
            alConfirmar = {
                ambito.launch {
                    withContext(Dispatchers.IO) { runCatching { servicios.engine.deleteContact(chatId) } }
                    borrando = false
                }
            },
        )
    }
    if (saliendo) {
        DialogoConfirmar(
            titulo = stringResource(Res.string.group_menu_leave),
            texto = stringResource(Res.string.group_leave_confirm),
            confirmar = stringResource(Res.string.group_menu_leave),
            alCerrar = { saliendo = false },
            alConfirmar = {
                ambito.launch {
                    withContext(Dispatchers.IO) { runCatching { servicios.engine.leaveGroup(chatId) } }
                    saliendo = false
                }
            },
        )
    }
    if (enPersonaDialogo && contacto != null) {
        DialogoEnPersonaPc(
            nombre = titulo,
            hastaMs = enPersonaHasta,
            enlazado = enPersonaEnlazado,
            sinMedio = estadoCerca.sinMedio,
            porDefecto = DuracionEnPersona.de(servicios.preferencias.enPersonaMinutos),
            // Las tarjetas y «Cómo os encontráis» según los medios de este aparato (O36).
            medios = estadoCerca.medios,
            soloMedios = estadoCerca.soloMedios,
            enlazadoPor = contacto.address?.let { estadoCerca.viaDe[it] },
            esSuBuzon = contacto.address?.let { it in estadoCerca.buzones } == true,
            // Encender un medio puede esperar a la radio (Bluetooth del iPhone, hasta 3 s): fuera del hilo de la interfaz.
            alElegirMedios = { m -> ambito.launch(Dispatchers.IO) { runCatching { servicios.cerca.usarSoloMedios(m) } } },
            alEncender = { d ->
                if (!servicios.encenderEnPersona(contacto.peerId, contacto.address, d.minutos)) {
                    aviso = if (servicios.paradoPorMudanza) textoNoDisponible else textoSinClaves
                }
            },
            alApagar = { contacto.address?.let { servicios.apagarEnPersona(it) } },
            alCerrar = { enPersonaDialogo = false },
        )
    }
    if (mallaPropiaDialogo && contacto != null) {
        DialogoMallaPropia(servicios, contacto, alAviso = { aviso = it }, alCerrar = { mallaPropiaDialogo = false })
    }
    if (paqueteDialogo && contacto != null) {
        fun anular() {
            val p = paqueteCreado ?: return
            ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.anularPaquete(p.id) } }
        }
        DialogoPaquetePc(
            nombre = titulo,
            resumen = paqueteResumen,
            fase = paqueteFase,
            ocupado = paqueteOcupado,
            alGuardar = {
                ambito.launch(Dispatchers.IO) {
                    val creado = paqueteCreado
                        ?: runCatching { servicios.engine.crearPaquete(contacto.peerId) }.getOrNull()?.also {
                            paqueteCreado = it
                            if (paqueteFase == FasePaquetePc.PREPARADO) paqueteFase = FasePaquetePc.SELLADO
                        }
                    if (creado == null) {
                        aviso = textoNada
                        return@launch
                    }
                    // Si se cancela el diálogo de guardar, el paquete sigue
                    // sellado y la pantalla abierta; cerrarla sin guardarlo lo anula.
                    Ficheros.guardar(tituloGuardar, nombreSugerido) { fichero ->
                        if (fichero != null) {
                            val ok = runCatching { fichero.escribirBytes(creado.fichero); Ficheros.terminar(fichero) }.isSuccess
                            if (ok) paqueteFase = FasePaquetePc.EN_CAMINO else aviso = textoErrorGuardar
                        }
                    }
                }
            },
            alCompartir = {
                ambito.launch(Dispatchers.IO) {
                    val creado = paqueteCreado
                        ?: runCatching { servicios.engine.crearPaquete(contacto.peerId) }.getOrNull()?.also {
                            paqueteCreado = it
                            if (paqueteFase == FasePaquetePc.PREPARADO) paqueteFase = FasePaquetePc.SELLADO
                        }
                    if (creado == null) {
                        aviso = textoNada
                        return@launch
                    }
                    // La hoja del sistema (O69), como el `ACTION_SEND` de Android:
                    // abierta la hoja, el paquete va de camino.
                    if (compartirFichero(creado.fichero, nombreSugerido)) paqueteFase = FasePaquetePc.EN_CAMINO
                    else aviso = textoErrorGuardar
                }
            },
            alNoLlego = {
                anular()
                paqueteCreado = null
                paqueteDialogo = false
            },
            alCerrar = {
                if (paqueteFase == FasePaquetePc.SELLADO) anular()
                paqueteCreado = null
                paqueteDialogo = false
            },
        )
    }
    paqueteRecibido?.let { (nombre, abiertos, total) ->
        DialogoPaqueteRecibidoPc(nombre, abiertos, total) { paqueteRecibido = null }
    }
    aviso?.let { texto -> DialogoAvisoPc(texto) { aviso = null } }
    if (vozDialogo && (contacto != null || (esGrupo && grupo != null))) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { vozDialogo = false },
            title = { Text(stringResource(Res.string.voz_distorsion_titulo)) },
            text = { Text(stringResource(Res.string.voz_distorsion_texto, nombreEnTextos)) },
            confirmButton = {
                TextButton(onClick = {
                    vozDialogo = false
                    ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.setVozDistorsionada(chatId, true) } }
                }) { Text(stringResource(Res.string.voz_distorsion_activar)) }
            },
            dismissButton = { TextButton(onClick = { vozDialogo = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
    if (denunciando) {
        // Al lado del correo, lo que corta en el acto: salir del grupo o
        // bloquear (a quien ya esta bloqueado no se le ofrece otra vez).
        when {
            esGrupo -> DialogoDenunciar(
                QueSeDenuncia.GRUPO,
                alCerrar = { denunciando = false },
                cortar = stringResource(Res.string.group_menu_leave),
                alCortar = { saliendo = true },
            )
            contacto?.bloqueado == true -> DialogoDenunciar(QueSeDenuncia.CONTACTO, alCerrar = { denunciando = false })
            else -> DialogoDenunciar(
                QueSeDenuncia.CONTACTO,
                alCerrar = { denunciando = false },
                cortar = stringResource(Res.string.bloquear),
                alCortar = { bloqueando = true },
            )
        }
    }
    if (bloqueando) {
        DialogoConfirmar(
            titulo = stringResource(Res.string.bloquear_confirm_titulo, titulo),
            texto = stringResource(Res.string.bloquear_confirm_texto),
            confirmar = stringResource(
                if (contacto?.bloqueado == true) Res.string.desbloquear else Res.string.bloquear,
            ),
            alCerrar = { bloqueando = false },
            alConfirmar = {
                ambito.launch {
                    withContext(Dispatchers.IO) {
                        runCatching { servicios.engine.setBloqueado(chatId, contacto?.bloqueado != true) }
                    }
                    bloqueando = false
                }
            },
        )
    }
    if (ttl) {
        DialogoTtl(
            actual = contacto?.ephemeralTtl ?: grupo?.ephemeralTtl,
            alCerrar = { ttl = false },
            alElegir = { segundos ->
                ambito.launch {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            if (esGrupo) servicios.engine.setGroupEphemeralTtl(chatId, segundos)
                            else servicios.engine.setEphemeralTtl(chatId, segundos)
                        }
                    }
                    ttl = false
                }
            },
        )
    }
    if (verificando && contacto != null) {
        DialogoVerificar(servicios, contacto) { verificando = false }
    }
    if (eligiendoFondo && alCambiarFondo != null) {
        DialogoFondo(actual = fondo, alCerrar = { eligiendoFondo = false }) { elegido ->
            eligiendoFondo = false
            alCambiarFondo(elegido)
        }
    }
    if (editandoNota && alCambiarNota != null) {
        DialogoNota(actual = nota.orEmpty(), alGuardar = alCambiarNota) { editandoNota = false }
    }
    if (anadiendo && grupo != null) {
        DialogoAnadirMiembros(servicios, grupo, contactos) { anadiendo = false }
    }
    if (encuesta && grupo != null) DialogoEncuesta(servicios, grupo.groupId) { encuesta = false }
    if (viendoFoto) {
        foto?.let { VisorFotoPerfilPc(it, titulo) { viendoFoto = false } }
    }
    if (fotoGrupoDialogo && grupo != null) {
        DialogoFotoGrupo(servicios, grupo, ambito, alAviso = { aviso = it }) { fotoGrupoDialogo = false }
    }
    if (permisosDialogo && grupo != null) {
        DialogoPermisosGrupo(
            actual = grupo.permisos,
            alGuardar = { flags ->
                ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.setPermisosGrupo(grupo.groupId, flags) } }
            },
            alCerrar = { permisosDialogo = false },
        )
    }
    if (borrandoGrupo && grupo != null) {
        // Android (GrupoChatScreen): al admin de un grupo vivo se le dice que
        // sin él el grupo se congela para todos; al resto, que es solo aquí.
        DialogoConfirmar(
            titulo = stringResource(Res.string.group_menu_delete),
            texto = stringResource(
                if (grupo.soyAdmin && grupo.estado == "activo") Res.string.group_delete_admin_confirm
                else Res.string.group_delete_confirm,
            ),
            confirmar = stringResource(Res.string.group_menu_delete),
            alCerrar = { borrandoGrupo = false },
            alConfirmar = {
                ambito.launch {
                    withContext(Dispatchers.IO) { runCatching { servicios.engine.deleteGroupLocal(grupo.groupId) } }
                    borrandoGrupo = false
                }
            },
        )
    }
}

/** Lado de la foto del grupo: el de la foto de perfil (`PerfilPayload`, 256 px). */
private const val LADO_FOTO_GRUPO = 256

/**
 * La foto de perfil o del grupo en grande (Android: `VisorFotoPerfil` en
 * ui/Components.kt): negro, cuadrada a todo el ancho, el nombre debajo y
 * «Cerrar» arriba; tocar en cualquier sitio la cierra. La foto la manda otro:
 * se descodifica fuera del hilo que pinta y con tope de lado.
 */
@Composable
internal fun VisorFotoPerfilPc(foto: ByteArray, nombre: String, alCerrar: () -> Unit) {
    val huella = remember(foto) { foto.size to foto.contentHashCode() }
    var imagen by remember(huella) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(huella) {
        imagen = withContext(Dispatchers.Default) { runCatching { decodificarImagenAcotada(foto, LADO_FOTO_GRUPO * 2) }.getOrNull() }
    }
    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).clickable(onClick = alCerrar), contentAlignment = Alignment.Center) {
            imagen?.let {
                Image(
                    bitmap = it,
                    contentDescription = nombre,
                    contentScale = ContentScale.Fit,
                    // Cuadrada y a todo el ancho (en el PC, sin pasar de 512 dp).
                    modifier = Modifier.widthIn(max = 512.dp).fillMaxWidth().padding(horizontal = 16.dp).aspectRatio(1f),
                )
            }
            Text(
                nombre,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
            )
            IconButton(
                onClick = alCerrar,
                modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp),
            ) {
                IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.cerrar), color = Color.White)
            }
        }
    }
}

/**
 * La foto del grupo (solo el admin): elegirla de las fotos, hacerla con la
 * cámara o quitarla, como `FotoOrigenDialog` de Android. La de la cámara
 * vuelve aquí sin pasar por ningún chat ([DialogoCamaraFoto], O74) y lleva el
 * mismo recorte cuadrado al centro que la de las fotos.
 */
@Composable
private fun DialogoFotoGrupo(
    servicios: ServiciosEscritorio,
    grupo: GrupoUi,
    /** El de la cabecera: el diálogo se cierra antes de que el selector vuelva, y su propio ámbito moriría con él. */
    ambito: CoroutineScope,
    alAviso: (String) -> Unit,
    alCerrar: () -> Unit,
) {
    val tituloElegir = stringResource(Res.string.grupo_foto_menu)
    val textoNoVale = stringResource(Res.string.perfil_foto_no_vale)
    // Con la cámara abierta, este diálogo le deja su sitio pero sigue
    // compuesto: si se cerrara, la cámara se iría con él.
    var conCamara by remember { mutableStateOf(false) }

    /** Recorta, encoge y pone la foto, en el ámbito de la cabecera (sobrevive al diálogo). */
    fun ponerFoto(leer: () -> ByteArray?) {
        ambito.launch {
            val limpia = withContext(Dispatchers.IO) {
                runCatching { leer()?.let { Imagenes.paraPerfil(it, LADO_FOTO_GRUPO, PerfilPayload.MAX_FOTO_BYTES) } }.getOrNull()
            }
            if (limpia == null) {
                alAviso(textoNoVale)
                return@launch
            }
            withContext(Dispatchers.IO) { runCatching { servicios.engine.setGroupFoto(grupo.groupId, limpia.jpeg) } }
        }
    }

    if (conCamara) {
        DialogoCamaraFoto(
            alFoto = { jpeg ->
                alCerrar()
                ponerFoto { jpeg }
            },
            alCerrar = alCerrar,
        )
        return
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.grupo_foto_menu)) },
        text = {
            Column {
                TextButton(onClick = {
                    alCerrar()
                    elegirImagenes(tituloElegir) { lectores ->
                        val leer = lectores.firstOrNull() ?: return@elegirImagenes
                        ponerFoto(leer)
                    }
                }) {
                    IconoPc(Res.drawable.ic_galeria, "")
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(Res.string.attach_gallery))
                }
                TextButton(onClick = { conCamara = true }) {
                    IconoPc(Res.drawable.ic_camara, "")
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(Res.string.attach_camera))
                }
                if (grupo.foto != null) {
                    TextButton(onClick = {
                        alCerrar()
                        ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.setGroupFoto(grupo.groupId, null) } }
                    }) {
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
 * Los permisos granulares del grupo (solo el admin), como `PermisosDialog` de
 * Android (ui/Menciones.kt): cuatro conmutadores, cada uno «todos» o «solo
 * admin y moderadores». Lo que sale es la máscara de bits `Grupo.PERMISO_*`
 * (bit puesto = cerrado), que el motor firma y reparte.
 */
@Composable
private fun DialogoPermisosGrupo(actual: Int, alGuardar: (Int) -> Unit, alCerrar: () -> Unit) {
    var flags by remember(actual) { mutableStateOf(actual) }
    val filas = listOf(
        Grupo.PERMISO_ESCRIBIR to Res.string.permisos_escribir,
        Grupo.PERMISO_ENCUESTAS to Res.string.permisos_encuestas,
        Grupo.PERMISO_REACCIONAR to Res.string.permisos_reaccionar,
        Grupo.PERMISO_EDITAR to Res.string.permisos_editar,
        // Empezar llamadas de grupo (docs/diseno-llamadas-grupo-y-directos.md §6.1).
        Grupo.PERMISO_LLAMADAS to Res.string.permisos_llamadas,
    )
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.permisos_titulo)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(Res.string.permisos_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                for ((bit, etiqueta) in filas) {
                    val cerrado = flags and bit != 0
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(etiqueta), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                stringResource(if (cerrado) Res.string.permisos_solo_privilegiados else Res.string.permisos_todos),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = cerrado,
                            onCheckedChange = { flags = if (it) flags or bit else flags and bit.inv() },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(Res.string.permisos_nota_viejos),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { alGuardar(flags); alCerrar() }) { Text(stringResource(Res.string.permisos_guardar)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** Un dialogo de una sola caja de texto: renombrar y poco mas. */
@Composable
fun DialogoTexto(
    titulo: String,
    explicacion: String,
    inicial: String,
    confirmar: String,
    alCerrar: () -> Unit,
    alConfirmar: (String) -> Unit,
) {
    var valor by remember { mutableStateOf(inicial) }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(titulo) },
        text = {
            Column {
                Text(explicacion, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = valor, onValueChange = { valor = it }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(enabled = valor.isNotBlank(), onClick = { alConfirmar(valor.trim()) }) { Text(confirmar) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** Una confirmacion que dice **que** pasa, no «¿seguro?». */
@Composable
fun DialogoConfirmar(
    titulo: String,
    texto: String,
    confirmar: String,
    alCerrar: () -> Unit,
    alConfirmar: () -> Unit,
) {
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(titulo) },
        text = { Text(texto, style = MaterialTheme.typography.bodySmall) },
        confirmButton = {
            TextButton(onClick = alConfirmar) { Text(confirmar, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** El autoborrado: los mismos cuatro plazos que la app, ni uno mas. */
@Composable
internal fun DialogoTtl(actual: Int?, alCerrar: () -> Unit, alElegir: (Int?) -> Unit) {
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

/**
 * Verificar en persona: mi codigo como QR para que lo lea el otro, y el lector
 * para el suyo. Es **la unica** forma de saber que no hay nadie en medio, y por
 * eso no se esconde en ajustes.
 */
@Composable
internal fun DialogoVerificar(servicios: ServiciosEscritorio, contacto: ContactUi, alCerrar: () -> Unit) {
    // La pantalla de verificar en persona de Android (Verificar.kt).
    PantallaVerificar(servicios, contacto, alCerrar)
}

/**
 * Ancho de la cabecera desde el que «En persona» lleva su nombre: el de las
 * llamadas (680 dp) más lo que ocupa «En persona · conectado». Con 880 no
 * salía en una ventana normal (cabecera de ~850 en la Kali, 14-11-2026), y
 * cabía de sobra: el nombre del contacto es lo que se encoge.
 */
private val ANCHO_EN_PERSONA_CON_TEXTO = 800.dp
