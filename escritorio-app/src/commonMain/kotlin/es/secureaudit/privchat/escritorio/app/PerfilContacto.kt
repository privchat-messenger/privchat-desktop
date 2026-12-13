package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.chat.AttachmentUi
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/**
 * Lo que la cabecera del chat y el perfil del contacto (§18 de
 * docs/diseno-apariencia.md, O101/O102, aprobado el 15-11) hacen con la
 * conversación. Los diálogos siguen viviendo en [CabeceraChat], que está
 * compuesta mientras el chat se ve: el perfil solo enciende sus banderas, y
 * las acciones con lógica propia (paquete, pánico, voz, llamadas) las
 * publica la cabecera en cada composición.
 */
class AccionesChatPc internal constructor(enPersonaInicial: Boolean) {
    var perfil by mutableStateOf(false)
    var renombrando by mutableStateOf(false)
    var vaciando by mutableStateOf(false)
    var borrando by mutableStateOf(false)
    var bloqueando by mutableStateOf(false)
    var denunciando by mutableStateOf(false)
    var ttl by mutableStateOf(false)
    var verificando by mutableStateOf(false)
    var eligiendoFondo by mutableStateOf(false)
    var editandoNota by mutableStateOf(false)
    var enPersonaDialogo by mutableStateOf(enPersonaInicial)
    var mallaPropiaDialogo by mutableStateOf(false)
    var vozDialogo by mutableStateOf(false)
    var viendoFoto by mutableStateOf(false)

    // §19.7 (O113, 16-11): lo del grupo que antes abría el ⋮ y ahora también su perfil.
    var saliendo by mutableStateOf(false)
    var anadiendo by mutableStateOf(false)
    var encuesta by mutableStateOf(false)
    var fotoGrupoDialogo by mutableStateOf(false)
    var permisosDialogo by mutableStateOf(false)
    var borrandoGrupo by mutableStateOf(false)

    // Las publica la cabecera al componerse (no son estado: no repintan nada).
    var llamar: (() -> Unit)? = null
    var videollamar: (() -> Unit)? = null
    var llamadasActivas: Boolean = false
    var desactivarLlamadas: () -> Unit = {}
    var crearPaquete: () -> Unit = {}
    var importarPaquete: () -> Unit = {}
    var alternarPanico: () -> Unit = {}
    var alternarVoz: () -> Unit = {}
    var desbloquear: () -> Unit = {}
}

@Composable
fun rememberAccionesChatPc(chatId: String): AccionesChatPc =
    remember(chatId) {
        AccionesChatPc(PuertaDePrueba.tomar("en-persona")).also {
            // «chat-perfil» (capturas) o un miembro tocado en el perfil de un grupo (§19.7).
            if (PuertaDePrueba.tomar("perfil") || PerfilAlAbrir.tomar(chatId)) it.perfil = true
        }
    }

/**
 * §19.7: tocar en el perfil de un grupo a un miembro que es contacto abre su
 * chat **con su perfil abierto**; el chat nuevo lo recoge al componerse.
 */
internal object PerfilAlAbrir {
    var chatId: String? = null
    fun tomar(id: String): Boolean = (chatId == id).also { if (it) chatId = null }
}

/** Si este chat tiene perfil: un contacto de verdad (ni grupo ni Mis notas). */
internal fun tienePerfil(contacto: ContactUi?, esGrupo: Boolean): Boolean =
    contacto != null && !esGrupo && !contacto.esPropio

/** Cuántas fotos se envían de una vez (§18.3): como mucho 10, las primeras. */
internal const val TOPE_FOTOS = 10

/** El ancho del panel del perfil en el PC, a la derecha del chat. */
internal val ANCHO_PANEL_PERFIL = 360.dp

/**
 * El perfil del contacto, como el de WhatsApp o Telegram (§18.2): la foto en
 * grande, el nombre con el lápiz, la confianza, llamar/vídeo/buscar, lo
 * compartido, y todo lo que antes vivía en el ⋮ de 19 entradas. En el
 * teléfono es pantalla completa con «Volver»; en el PC, panel a la derecha
 * del chat con «Cerrar».
 */
@Composable
internal fun PerfilContacto(
    servicios: ServiciosEscritorio,
    contacto: ContactUi,
    chatId: String,
    acciones: AccionesChatPc,
    mensajes: List<MessageUi>,
    alGaleria: () -> Unit,
    alVerFoto: (AttachmentUi) -> Unit,
    alBuscar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ambito = rememberCoroutineScope()
    val caducado = contacto.caducado
    val hayPinPanico = remember { servicios.conDispositivo && runCatching { servicios.hayPinDePanico() }.getOrDefault(false) }
    val cerrar = { acciones.perfil = false }
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            // La barra: volver en el teléfono, cerrar en el PC.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = cerrar) {
                    if (enTelefono) IconoPc(Res.drawable.ic_atras, stringResource(Res.string.volver), tamano = 24.dp, color = MaterialTheme.colorScheme.onSurface)
                    else IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.cerrar), tamano = 22.dp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                CabeceraPerfil(contacto, chatId, acciones)
                // Llamar · Vídeo · Buscar, como los botones de WhatsApp.
                FilaBotonesPerfil {
                    acciones.llamar?.let { BotonPerfil(Res.drawable.ic_telefono, stringResource(Res.string.llamada_boton), Modifier.weight(1f), alPulsar = it) }
                    acciones.videollamar?.let { BotonPerfil(Res.drawable.ic_video, stringResource(Res.string.llamada_video_boton), Modifier.weight(1f), alPulsar = it) }
                    BotonPerfil(Res.drawable.ic_buscar, stringResource(Res.string.buscar), Modifier.weight(1f)) { cerrar(); alBuscar() }
                }
                SeccionMultimedia(servicios, mensajes, alGaleria, alVerFoto)

                SeccionPerfil(stringResource(Res.string.perfil_seguridad)) {
                    if (!caducado) {
                        FilaPerfil(
                            Res.drawable.ic_verificar,
                            stringResource(Res.string.chat_verify_in_person),
                            detalle = stringResource(nivelConfianza(contacto).etiqueta),
                            colorDetalle = if (contacto.verified) colorVerificado else null,
                        ) { acciones.verificando = true }
                    }
                    if (ofreceArreglarPc(contacto)) {
                        val arreglando = ArreglarConversacionPc.arreglando(contacto.peerId)
                        FilaPerfil(
                            Res.drawable.ic_candado,
                            stringResource(if (arreglando) Res.string.curacion_arreglando else Res.string.curacion_menu),
                            habilitada = !arreglando,
                            final = if (arreglando) { { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) } } else null,
                        ) { ArreglarConversacionPc.arreglar(servicios, ambito, contacto) }
                    }
                }
                textoOrigenContacto(contacto)?.let { origen ->
                    SeccionPerfil(stringResource(Res.string.perfil_conocisteis)) {
                        Text(origen, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 10.dp))
                    }
                }
                SeccionPerfil(stringResource(Res.string.perfil_grupos) + if (contacto.grupos.isEmpty()) "" else " · ${contacto.grupos.size}") {
                    if (contacto.grupos.isEmpty()) {
                        Text(
                            stringResource(Res.string.perfil_sin_grupos),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    } else {
                        contacto.grupos.forEach { g ->
                            FilaPerfil(Res.drawable.ic_grupo, g, alPulsar = null)
                        }
                    }
                }
                SeccionPerfil(stringResource(Res.string.perfil_este_chat)) {
                    FilaPerfil(
                        Res.drawable.ic_temporizador,
                        stringResource(Res.string.chat_ephemeral_menu),
                        detalle = etiquetaTtl(contacto.ephemeralTtl),
                    ) { acciones.ttl = true }
                    FilaPerfil(Res.drawable.ic_fondo, stringResource(Res.string.fondo_menu)) { acciones.eligiendoFondo = true }
                    FilaPerfil(Res.drawable.ic_texto, stringResource(Res.string.nota_menu)) { acciones.editandoNota = true }
                    if (!caducado) {
                        FilaPerfil(
                            Res.drawable.ic_microfono_distorsion,
                            stringResource(Res.string.voz_distorsion_menu),
                            final = { Switch(checked = contacto.vozDistorsionada, onCheckedChange = null) },
                        ) { acciones.alternarVoz() }
                    }
                    if (!caducado && hayPinPanico && contacto.tieneSesion && !contacto.bloqueado) {
                        FilaPerfil(
                            Res.drawable.ic_aviso,
                            stringResource(Res.string.panico_contacto_menu),
                            final = { Switch(checked = contacto.avisoPanico, onCheckedChange = null) },
                        ) { acciones.alternarPanico() }
                    }
                    if (acciones.llamadasActivas) {
                        FilaPerfil(Res.drawable.ic_telefono, stringResource(Res.string.llamadas_chat_desactivar)) { acciones.desactivarLlamadas() }
                    }
                }
                if (!caducado) {
                    SeccionPerfil(stringResource(Res.string.perfil_sin_internet)) {
                        // «En persona» donde hay medio; donde no, o parado por una
                        // mudanza, «No disponible» y apagado, sin motivos (O93).
                        val enPersonaPosible = servicios.cerca.tieneMedios && !servicios.paradoPorMudanza
                        FilaPerfil(
                            Res.drawable.ic_en_persona,
                            stringResource(Res.string.en_persona_menu),
                            detalle = if (enPersonaPosible) null else stringResource(Res.string.no_disponible),
                            habilitada = enPersonaPosible,
                        ) { acciones.enPersonaDialogo = true }
                        FilaPerfil(Res.drawable.ic_red, stringResource(Res.string.malla_propia_menu)) { acciones.mallaPropiaDialogo = true }
                        FilaPerfil(Res.drawable.ic_paquete, stringResource(Res.string.paquete_menu_crear)) { acciones.crearPaquete() }
                        FilaPerfil(Res.drawable.ic_paquete, stringResource(Res.string.paquete_menu_importar)) { acciones.importarPaquete() }
                    }
                }
                SeccionPerfil(null) {
                    val rojo = MaterialTheme.colorScheme.error
                    FilaPerfil(Res.drawable.ic_escoba, stringResource(Res.string.chat_clear), color = rojo) { acciones.vaciando = true }
                    if (contacto.bloqueado) {
                        FilaPerfil(Res.drawable.ic_candado, stringResource(Res.string.desbloquear)) { acciones.desbloquear() }
                    } else {
                        FilaPerfil(Res.drawable.ic_candado, stringResource(Res.string.bloquear), color = rojo) { acciones.bloqueando = true }
                    }
                    FilaPerfil(Res.drawable.ic_aviso, stringResource(Res.string.denunciar), color = rojo) { acciones.denunciando = true }
                    FilaPerfil(Res.drawable.ic_borrar, stringResource(Res.string.chat_delete_contact), color = rojo) { acciones.borrando = true }
                }
            }
        }
    }
}

/**
 * La foto grande (tocarla la abre a pantalla completa), el nombre con el lápiz,
 * su frase y la confianza. §19 (O111/O110, 16-11): con portada, la foto va
 * montada en su borde de abajo; sin ella (o de una versión vieja), como antes.
 */
@Composable
private fun CabeceraPerfil(contacto: ContactUi, chatId: String, acciones: AccionesChatPc) {
    CabeceraConPortada(portada = contacto.portada, reservarPortada = false) {
        Box(
            (if (contacto.foto != null) Modifier.clip(CircleShape).clickable { acciones.viendoFoto = true } else Modifier)
                .semantics { contentDescription = "avatar-perfil" },
        ) {
            Avatar(nombre = contacto.name, id = chatId, foto = contacto.foto, tamano = TAMANO_FOTO_PERFIL)
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                contacto.name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            IconButton(onClick = { acciones.renombrando = true }) {
                IconoPc(Res.drawable.ic_renombrar, stringResource(Res.string.chat_rename), tamano = 20.dp)
            }
        }
        // §19.2 (O110): su frase, bajo el nombre; solo aquí, ni en la cabecera ni en la lista.
        contacto.estado?.takeIf { it.isNotBlank() }?.let { frase ->
            Text(
                frase,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        LineaConfianza(contacto, MaterialTheme.typography.bodyMedium)
    }
}

/** El lado de la foto grande de un perfil (§19.1: 110 dp). */
internal val TAMANO_FOTO_PERFIL = 110.dp

/**
 * La cabecera de un perfil (§19.1/§19.3): la portada de [ALTO_PORTADA] a todo
 * el ancho y la foto montada en su borde de abajo, con un aro del color del
 * fondo para que se separe. Sin portada conocida y con [reservarPortada] a
 * false (el perfil de un contacto, de un grupo o de un canal), la foto sola,
 * como hasta ahora. [adorno] se pinta encima de la portada (el «✎ Portada»
 * de Mi perfil).
 */
@Composable
internal fun CabeceraConPortada(
    portada: String?,
    reservarPortada: Boolean,
    adorno: (@Composable androidx.compose.foundation.layout.BoxScope.() -> Unit)? = null,
    /** El aro de la foto: el color de lo que hay debajo de la cabecera. */
    colorAro: Color = MaterialTheme.colorScheme.surface,
    foto: @Composable () -> Unit,
) {
    val conocida = portadaConocida(portada)
    if (conocida == null && !reservarPortada) {
        Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) { foto() }
        return
    }
    val aro = colorAro
    Box(Modifier.fillMaxWidth().height(ALTO_PORTADA + TAMANO_FOTO_PERFIL / 2 + 4.dp)) {
        Box(
            Modifier.fillMaxWidth().height(ALTO_PORTADA)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .fondoDePortada(conocida)
                .semantics { contentDescription = "portada" },
        ) { adorno?.invoke(this) }
        Box(
            Modifier.align(Alignment.BottomCenter)
                .background(aro, CircleShape)
                .padding(4.dp),
        ) { foto() }
    }
}

/**
 * La confianza en una línea, con el escudo si está verificado en persona: lo
 * único que la cabecera compacta pone bajo el nombre (§18.1, O101).
 */
@Composable
internal fun LineaConfianza(contacto: ContactUi, estilo: androidx.compose.ui.text.TextStyle) {
    val color = if (contacto.verified) colorVerificado else MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (contacto.verified) {
            IconoPc(Res.drawable.ic_escudo, "", tamano = 14.dp, color = color)
            Spacer(Modifier.width(4.dp))
        }
        Text(
            stringResource(nivelConfianza(contacto).etiqueta),
            style = estilo,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** «Fotos, vídeos y archivos · N» con la tira de las últimas fotos; tocar la cabecera abre la galería. */
@Composable
internal fun SeccionMultimedia(
    servicios: ServiciosEscritorio,
    mensajes: List<MessageUi>,
    alGaleria: () -> Unit,
    alVerFoto: (AttachmentUi) -> Unit,
) {
    val adjuntos = remember(mensajes) { mensajes.mapNotNull { it.attachment }.filter { !it.unaVez && it.preparando == null } }
    val fotos = remember(adjuntos) { adjuntos.filter { esFotoEnApp(it) }.takeLast(6).reversed() }
    SeccionPerfil(
        stringResource(Res.string.perfil_multimedia) + if (adjuntos.isEmpty()) "" else " · ${adjuntos.size}  ›",
        alPulsarTitulo = alGaleria,
    ) {
        if (adjuntos.isEmpty()) {
            Text(
                stringResource(Res.string.perfil_multimedia_vacio),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 10.dp),
            )
        } else if (fotos.isNotEmpty()) {
            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                fotos.take(if (enTelefono) 4 else 5).forEach { a ->
                    Box(Modifier.size(64.dp)) {
                        MiniaturaFoto(servicios, a, alVer = { alVerFoto(a) }, generico = {}, compacta = true)
                    }
                }
            }
        }
    }
}

/** Un bloque del perfil: título pequeño en mayúsculas y sus filas, en tarjeta. */
@Composable
internal fun SeccionPerfil(titulo: String?, alPulsarTitulo: (() -> Unit)? = null, contenido: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            if (titulo != null) {
                Text(
                    titulo.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                        .then(if (alPulsarTitulo != null) Modifier.clickable(onClick = alPulsarTitulo) else Modifier)
                        .padding(vertical = 4.dp),
                )
            }
            contenido()
        }
    }
}

/** Una fila del perfil: icono, texto, un detalle opcional debajo y algo al final (un interruptor). */
@Composable
internal fun FilaPerfil(
    icono: DrawableResource,
    texto: String,
    detalle: String? = null,
    colorDetalle: Color? = null,
    color: Color = Color.Unspecified,
    habilitada: Boolean = true,
    final: (@Composable () -> Unit)? = null,
    alPulsar: (() -> Unit)?,
) {
    val tinta = if (color != Color.Unspecified) color else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth()
            .then(if (alPulsar != null) Modifier.clickable(enabled = habilitada, onClick = alPulsar) else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconoPc(icono, "", tamano = 20.dp, color = if (habilitada) tinta.copy(alpha = 0.85f) else tinta.copy(alpha = 0.38f))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(texto, style = MaterialTheme.typography.bodyLarge, color = if (habilitada) tinta else tinta.copy(alpha = 0.38f))
            if (detalle != null) {
                Text(
                    detalle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorDetalle ?: MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        final?.invoke()
    }
}

/**
 * Un botón grande de la fila Llamar · Vídeo · Buscar. Apagado ([habilitado]
 * false) lleva [detalle] debajo: lo que no existe en esta plataforma dice
 * «No disponible» y nada más (O93).
 */
@Composable
internal fun BotonPerfil(
    icono: DrawableResource,
    texto: String,
    modifier: Modifier,
    habilitado: Boolean = true,
    detalle: String? = null,
    alPulsar: () -> Unit,
) {
    val tinta = MaterialTheme.colorScheme.onSurface.copy(alpha = if (habilitado) 1f else 0.38f)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxHeight().clip(RoundedCornerShape(16.dp)).clickable(enabled = habilitado, onClick = alPulsar),
    ) {
        Column(Modifier.padding(vertical = 12.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            IconoPc(icono, texto, tamano = 22.dp, color = if (habilitado) MaterialTheme.colorScheme.primary else tinta)
            Spacer(Modifier.height(4.dp))
            Text(texto, style = MaterialTheme.typography.labelMedium, color = tinta, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            if (detalle != null) {
                Text(detalle, style = MaterialTheme.typography.labelSmall, color = tinta, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** El valor de los mensajes temporales, con los mismos textos que su diálogo. */
@Composable
internal fun etiquetaTtl(segundos: Int?): String = when (segundos) {
    null, 0 -> stringResource(Res.string.ephemeral_off)
    3600 -> stringResource(Res.string.ephemeral_1h)
    86_400 -> stringResource(Res.string.ephemeral_24h)
    604_800 -> stringResource(Res.string.ephemeral_7d)
    else -> stringResource(Res.string.ephemeral_off)
}
