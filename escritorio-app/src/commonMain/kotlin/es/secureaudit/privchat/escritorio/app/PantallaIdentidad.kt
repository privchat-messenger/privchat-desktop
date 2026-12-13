package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import es.secureaudit.p2pmsg.protocol.PerfilPayload
import es.secureaudit.privchat.escritorio.Imagenes
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import es.secureaudit.p2pmsg.comun.absolutePath
import es.secureaudit.p2pmsg.protocol.Invitation
import es.secureaudit.privchat.chat.InvitationUi
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
import es.secureaudit.privchat.escritorio.app.recursos.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * La identidad estrenada en esta sesión, por su huella: lo que Android sabe
 * con `identityWasJustCreated` para decir «recién creada» en vez de «ya
 * existente» (O45 de docs/diseno-apariencia.md). Lo marca quien estrena el
 * almacén ([marcar]); al borrarlo todo se olvida. Una identidad abierta, o
 * cualquier otra, no coincide y se dice «existente», como en Android.
 */
internal object IdentidadEstrenada {
    var huella: String? = null

    fun marcar(almacen: AlmacenEscritorio) {
        huella = runCatching { almacen.identity.publicBundle().fingerprint() }.getOrNull()
    }
}

/**
 * **Mi perfil** (§19.1 de docs/diseno-apariencia.md, O109, aprobado el
 * 16-11), antes «Mi identidad»: la forma del perfil de un contacto (§18.2).
 * Arriba la portada con mi foto montada en su borde, mi nombre visible y mi
 * frase (cada uno con su lápiz), «Así te ven tus contactos» y los botones Mi
 * QR · Compartir enlace (Copiar enlace en un PC) · Mis historias; debajo, todo
 * en tarjetas: identidad (ID de peer y huella), invitaciones, mudanza, copia
 * de seguridad y, aparte y en rojo, borrar la identidad.
 *
 * En un PC va en el marco de 640 y no a pantalla completa: la ventana ya
 * enseña la lista y la conversación, y taparlo todo sería perder el sitio.
 * En el teléfono, pantalla completa, como en Android. Lo que se edita (foto,
 * nombre, frase, portada) se guarda en el motor y viaja a los contactos
 * como el perfil de siempre (§19.4); los textos que explican qué viaja y a
 * quién están en el diálogo de cada cosa.
 */
@Composable
fun DialogoIdentidad(
    servicios: ServiciosEscritorio,
    alBorrarTodo: () -> Unit,
    alCerrar: () -> Unit,
    /** En el telefono va a pantalla completa, como en Android. */
    comoPagina: Boolean = false,
    /**
     * «Mis historias», donde lo tiene Android (2.9.3): en el iPhone, que
     * graba, es la puerta para publicar la primera. En un PC, que no graba,
     * el botón sale apagado con «No disponible» (O93).
     */
    alMisHistorias: (() -> Unit)? = null,
    /** «Mi QR»: la invitación sin preguntar a quién, con su QR (§19.1). */
    alMiQr: (() -> Unit)? = null,
    /** Píxeles que bajar al abrir (solo capturas: `--pantalla=identidad@1500`). */
    desplazamientoInicial: Int = 0,
) {
    val portapapeles = LocalClipboardManager.current
    val ambito = rememberCoroutineScope()
    var viendoInvitaciones by remember { mutableStateOf(false) }
    var borrando by remember { mutableStateOf(false) }
    var mensajeCopia by remember { mutableStateOf<String?>(null) }
    var poniendoPinCopia by remember { mutableStateOf(false) }
    // Sube al exportar una mudanza o seguir tras ella: las dos tarjetas releen.
    var versionMudanza by remember { mutableStateOf(0) }
    // «Copiado» como aviso que se va solo, como el snackbar de Android, y no
    // escrito para siempre dentro de la tarjeta.
    val avisos = remember { SnackbarHostState() }
    val textoIdCopiado = stringResource(Res.string.copied, stringResource(Res.string.identity_peer_id))
    val textoEnlaceCopiado = stringResource(Res.string.miperfil_enlace_copiado)
    val fraseEnlace = stringResource(Res.string.invitations_link_share_text, MARCA_ENLACE)

    /**
     * «Compartir enlace» / «Copiar enlace» (el usuario, 17-11): sin abrir el
     * QR, como en Android. En el iPhone, la hoja de compartir con la frase de
     * siempre; en el PC, al portapapeles y un aviso que se va solo.
     */
    fun enlaceDePerfil() {
        ambito.launch {
            val enlace = withContext(Dispatchers.IO) {
                runCatching {
                    val id = servicios.engine.invitacionDePerfil(enlace = true)
                    servicios.engine.invitationLink(id, idiomaDelSistema())
                }.getOrNull()
            } ?: return@launch
            if (enTelefono) {
                compartirTexto(fraseEnlace.replace(MARCA_ENLACE, enlace))
            } else {
                portapapeles.setText(AnnotatedString(enlace))
                avisos.showSnackbar(textoEnlaceCopiado)
            }
        }
    }
    val miHuella = remember { servicios.miHuella() }
    val recienCreada = IdentidadEstrenada.huella == miHuella

    // §19: lo mío que ven los demás, releído del motor tras cada cambio.
    var versionPerfil by remember { mutableStateOf(0) }
    val miFoto = remember(versionPerfil) { runCatching { servicios.engine.miFoto() }.getOrNull() }
    val miNombre = remember(versionPerfil) { runCatching { servicios.engine.miNombre() }.getOrNull() }
    val miFrase = remember(versionPerfil) { runCatching { servicios.engine.miEstado() }.getOrNull() }
    val miPortada = remember(versionPerfil) { runCatching { servicios.engine.miPortada() }.getOrNull() }
    var editandoNombre by remember { mutableStateOf(false) }
    var editandoFrase by remember { mutableStateOf(false) }
    var editandoPortada by remember { mutableStateOf(false) }
    var editandoFoto by remember { mutableStateOf(false) }
    var viendoMiFoto by remember { mutableStateOf(false) }
    var conCamara by remember { mutableStateOf(false) }
    val textoNoVale = stringResource(Res.string.perfil_foto_no_vale)
    val tituloElegir = stringResource(Res.string.perfil_foto_elegir)
    val yo = stringResource(Res.string.identity_me)

    /** Guarda en el motor fuera del hilo que pinta y relee. */
    fun guardar(bloque: () -> Unit) {
        ambito.launch {
            withContext(Dispatchers.IO) { runCatching(bloque) }
            versionPerfil++
        }
    }

    /** Recorta, encoge y pone mi foto (la de las fotos y la de la cámara, igual). */
    fun ponerFoto(leer: () -> ByteArray?) {
        ambito.launch {
            val limpia = withContext(Dispatchers.IO) {
                runCatching { leer()?.let { Imagenes.paraPerfil(it, LADO_MI_FOTO, PerfilPayload.MAX_FOTO_BYTES) } }.getOrNull()
            }
            if (limpia == null) {
                avisos.showSnackbar(textoNoVale)
                return@launch
            }
            withContext(Dispatchers.IO) { runCatching { servicios.engine.ponerMiFoto(limpia.jpeg) } }
            versionPerfil++
        }
    }

    // --- La cabecera: portada, foto, nombre, frase y los tres botones ------
    val fondoCabecera = MaterialTheme.colorScheme.surfaceContainer
    val cabecera: @Composable () -> Unit = {
        CabeceraConPortada(
            portada = miPortada,
            reservarPortada = true,
            adorno = { BotonPortada { editandoPortada = true } },
            colorAro = fondoCabecera,
        ) {
            Box(
                Modifier.clip(CircleShape)
                    .clickable(onClickLabel = stringResource(Res.string.miperfil_cambiar_foto)) { editandoFoto = true }
                    .semantics { contentDescription = "mi-foto" },
            ) {
                Avatar(miNombre ?: yo, servicios.engine.peerId, foto = miFoto, tamano = TAMANO_FOTO_PERFIL)
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(8.dp))
            TextoEditable(
                texto = miNombre ?: stringResource(Res.string.miperfil_sin_nombre),
                vacio = miNombre == null,
                estilo = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                descripcion = stringResource(Res.string.miperfil_editar_nombre),
            ) { editandoNombre = true }
            TextoEditable(
                texto = miFrase ?: stringResource(Res.string.miperfil_sin_frase),
                vacio = miFrase == null,
                estilo = MaterialTheme.typography.bodyMedium,
                descripcion = stringResource(Res.string.miperfil_editar_frase),
            ) { editandoFrase = true }
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(Res.string.miperfil_asi_te_ven),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FilaBotonesPerfil {
            BotonPerfil(Res.drawable.ic_invitacion, stringResource(Res.string.miperfil_mi_qr), Modifier.weight(1f), habilitado = alMiQr != null) { alMiQr?.invoke() }
            // En el iPhone, la hoja de compartir; en un PC no la hay y se copia.
            BotonPerfil(
                if (enTelefono) Res.drawable.ic_compartir else Res.drawable.ic_copiar,
                stringResource(if (enTelefono) Res.string.invitations_share_link else Res.string.invitacion_copiar_enlace),
                Modifier.weight(1f),
            ) { enlaceDePerfil() }
            val historias = alMisHistorias != null && grabarVideoDisponible
            BotonPerfil(
                Res.drawable.ic_video,
                stringResource(Res.string.historias_mias),
                Modifier.weight(1f),
                habilitado = historias,
                detalle = if (historias) null else stringResource(Res.string.no_disponible),
            ) { alMisHistorias?.invoke() }
        }
    }

    // --- Las tarjetas -------------------------------------------------------
    val tarjetas: @Composable () -> Unit = {
        // El ID de peer y la huella, cada uno en su tarjeta con su icono, como
        // estaban antes de Mi perfil (el usuario, 17-11: «antes estaba mejor»).
        Tarjeta {
            EtiquetaSeccion(stringResource(Res.string.identity_peer_id), Res.drawable.ic_identidad)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SelectionContainer(Modifier.weight(1f)) {
                    Text(servicios.engine.peerId, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                }
                TextButton(onClick = {
                    portapapeles.setText(AnnotatedString(servicios.engine.peerId))
                    ambito.launch { avisos.showSnackbar(textoIdCopiado) }
                }) { Text(stringResource(Res.string.identity_copy_id)) }
            }
        }
        EspacioEntreTarjetas()
        // Lo que de verdad faltaba en el PC: sin mi huella no se puede
        // comparar con nadie, y comparar es la única defensa contra que
        // alguien se ponga en medio.
        Tarjeta {
            EtiquetaSeccion(stringResource(Res.string.identity_fingerprint), Res.drawable.ic_verificar)
            Spacer(Modifier.height(6.dp))
            SelectionContainer {
                Text(miHuella, fontFamily = FontFamily.Monospace, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(6.dp))
            Pista(stringResource(Res.string.identity_fingerprint_explanation))
            Spacer(Modifier.height(4.dp))
            Pista(stringResource(if (recienCreada) Res.string.identity_just_created else Res.string.identity_existing))
        }
        EspacioEntreTarjetas()

        // --- Invitaciones -------------------------------------------
        Tarjeta {
            EtiquetaSeccion(stringResource(Res.string.identity_invitations), Res.drawable.ic_invitacion)
            Spacer(Modifier.height(6.dp))
            Pista(stringResource(Res.string.identity_invitations_explanation))
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = { viendoInvitaciones = true }) {
                Text(stringResource(Res.string.identity_see_invitations))
            }
        }

        // Mudarse a otro aparato (O40, MudanzaPc.kt), donde la tiene Android:
        // información que hay que tener ANTES de necesitarla.
        EspacioEntreTarjetas()
        TarjetaMudanzaPc(
            servicios,
            version = versionMudanza,
            alMensaje = { texto -> ambito.launch { avisos.showSnackbar(texto) } },
            alCambio = { versionMudanza++ },
        )

        // La copia de seguridad periodica (docs/diseno-copia-periodica.md §8).
        EspacioEntreTarjetas()
        Tarjeta {
            // (iPhone sin PIN) «Poner un PIN» abre el diálogo aquí mismo, no Ajustes.
            androidx.compose.runtime.key(versionMudanza) {
                TarjetaCopiaPc(servicios, alPonerPin = { poniendoPinCopia = true }, icono = Res.drawable.ic_guardar) { mensajeCopia = it }
            }
            mensajeCopia?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        }

        // «Exportaste esta identidad»: este aparato está parado (§5 de la mudanza).
        TarjetaMudanzaExportada(servicios, versionMudanza) { versionMudanza++ }

        // Lo irreversible, aparte, abajo del todo y en rojo, que es donde y
        // como se pone lo que no se deshace.
        Spacer(Modifier.height(20.dp))
        Tarjeta {
            TextButton(onClick = { borrando = true }, modifier = Modifier.fillMaxWidth()) {
                IconoPc(Res.drawable.ic_borrar, "", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.identity_wipe), color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (comoPagina) {
        PaginaTelefono(stringResource(Res.string.identity_title), alCerrar) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(desplazamientoInicial))) {
                // La cabecera a todo el ancho, como en Android; las tarjetas con su margen.
                Column(Modifier.fillMaxWidth().background(fondoCabecera)) { cabecera() }
                Column(Modifier.fillMaxWidth().padding(16.dp)) { tarjetas() }
            }
        }
    } else {
        MarcoOpcionesPc(stringResource(Res.string.identity_title), alVolver = null, alCerrar = alCerrar, desplazamientoInicial = desplazamientoInicial) {
            // En el marco, la cabecera en su propia tarjeta de esquinas redondas.
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(fondoCabecera)) { cabecera() }
            EspacioEntreTarjetas()
            tarjetas()
        }
    }
    if (viendoInvitaciones) {
        DialogoInvitaciones(servicios) { viendoInvitaciones = false }
    }
    if (borrando) {
        DialogoBorrarIdentidad(servicios, alBorrarTodo) { borrando = false }
    }
    if (poniendoPinCopia) {
        DialogoOfertaPin(servicios) { poniendoPinCopia = false; versionMudanza++ }
    }
    if (editandoNombre) {
        DialogoNombreVisible(miNombre, alCerrar = { editandoNombre = false }) { nuevo ->
            editandoNombre = false
            guardar { servicios.engine.ponerMiNombre(nuevo) }
        }
    }
    if (editandoFrase) {
        DialogoFrase(miFrase, alCerrar = { editandoFrase = false }) { nueva ->
            editandoFrase = false
            guardar { servicios.engine.ponerMiEstado(nueva) }
        }
    }
    if (editandoPortada) {
        DialogoPortada(miPortada, alCerrar = { editandoPortada = false }) { nueva ->
            editandoPortada = false
            guardar { servicios.engine.ponerMiPortada(nueva) }
        }
    }
    if (editandoFoto) {
        DialogoMiFoto(
            tieneFoto = miFoto != null,
            alVer = { editandoFoto = false; viendoMiFoto = true },
            alGaleria = {
                editandoFoto = false
                elegirImagenes(tituloElegir) { lectores ->
                    val leer = lectores.firstOrNull() ?: return@elegirImagenes
                    ponerFoto(leer)
                }
            },
            alCamara = { editandoFoto = false; conCamara = true },
            alQuitar = { editandoFoto = false; guardar { servicios.engine.ponerMiFoto(null) } },
            alCerrar = { editandoFoto = false },
        )
    }
    if (conCamara) {
        DialogoCamaraFoto(
            alFoto = { jpeg ->
                conCamara = false
                ponerFoto { jpeg }
            },
            alCerrar = { conCamara = false },
        )
    }
    if (viendoMiFoto) {
        miFoto?.let { VisorFotoPerfilPc(it, miNombre ?: yo) { viendoMiFoto = false } }
    }
    AvisoBreve(avisos)
}

/** El lado de mi foto: el de la foto de perfil (`PerfilPayload`, 256 px). */
private const val LADO_MI_FOTO = 256

/** Dónde va el enlace en la frase de compartir, que se lee antes de tenerlo. */
private const val MARCA_ENLACE = "{enlace}"

/**
 * **Borrar identidad y empezar de cero.**
 *
 * Se confirma con el texto de la app, que es el que dice la verdad completa: no
 * se borran solo los mensajes, cambian para siempre el peer id y la huella, y
 * los contactos dejan de reconocerte. En un PC se añade lo que en un teléfono
 * no hacía falta decir: **dónde** está la carpeta que se va a borrar, porque
 * puede estar sincronizada con una nube que guarde versiones anteriores.
 */
@Composable
private fun DialogoBorrarIdentidad(
    servicios: ServiciosEscritorio,
    alBorrarTodo: () -> Unit,
    alCerrar: () -> Unit,
) {
    var borrando by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!borrando) alCerrar() },
        title = { Text(stringResource(Res.string.identity_wipe_title)) },
        text = {
            Column {
                Text(stringResource(Res.string.identity_wipe_explanation))
                if (!enTelefono) {
                    Spacer(Modifier.height(10.dp))
                    SelectionContainer {
                        Text(
                            servicios.carpeta.absolutePath,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !borrando,
                onClick = {
                    borrando = true
                    ambito.launch {
                        // Cerrar primero: con Tor vivo y la base abierta,
                        // borrar ficheros deja al programa escribiendo sobre
                        // lo que acaba de triturarse.
                        withContext(NonCancellable + Dispatchers.IO) {
                            val dir = servicios.carpeta
                            runCatching { servicios.close() }
                            runCatching { AlmacenEscritorio.destruir(dir) }; runCatching { Avisos.olvidar() }
                        }
                        IdentidadEstrenada.huella = null
                        alBorrarTodo()
                    }
                },
            ) {
                Text(
                    stringResource(Res.string.identity_wipe_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        // «Cancelar», como en Android.
        dismissButton = {
            TextButton(enabled = !borrando, onClick = alCerrar) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}

/**
 * El snackbar de Android («Identificador copiado») en la común: abajo y en el
 * centro de la ventana, por encima de lo que haya (también del marco de 640
 * del PC, que es un diálogo), y solo mientras hay algo que decir.
 */
@Composable
internal fun AvisoBreve(estado: SnackbarHostState) {
    if (estado.currentSnackbarData == null) return
    Popup(popupPositionProvider = AbajoEnElCentro) {
        SnackbarHost(
            estado,
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(12.dp)
                .widthIn(max = 600.dp),
        )
    }
}

/** Abajo del todo y centrado, mida lo que mida la ventana. */
private object AbajoEnElCentro : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset(
        (windowSize.width - popupContentSize.width) / 2,
        windowSize.height - popupContentSize.height,
    )
}

/**
 * El texto del enlace de invitación con la fecha hasta la que sirve
 * (`invitations_link_explanation` de Android); sin fecha, el de siempre.
 */
@Composable
internal fun textoDelEnlace(caducidadDia: Int): String =
    if (caducidadDia > 0) {
        stringResource(Res.string.invitations_link_explanation, formatearDia(diaDe(caducidadDia * 86_400.0)))
    } else {
        stringResource(Res.string.invitacion_enlace_texto)
    }

/**
 * **Mis invitaciones**: las que he creado, en qué estado están y qué se puede
 * hacer con cada una. Como `InvitationsScreen.kt` de Android (O43): una
 * pantalla con «Nueva» y una tarjeta por invitación; al pulsarla, su código en
 * un diálogo aparte. En el iPhone ocupa la pantalla; en el PC, el marco de 640.
 *
 * Una por persona a propósito: con una invitación por persona, la app puede
 * decir «esta es Ana» en el momento en que Ana escribe.
 *
 * @param crearAlAbrir el diálogo de la invitación nueva ya abierto (Android
 *   `crearAlAbrir`, desde la lista vacía).
 */
@Composable
fun DialogoInvitaciones(servicios: ServiciosEscritorio, crearAlAbrir: Boolean = false, alCerrar: () -> Unit) {
    // Traducido: `:nucleo` pone algun texto en español (ver [traducido]).
    val estadoMotor by servicios.engine.state.collectAsState()
    val estado = traducido(estadoMotor)
    val invitaciones = estado.invitations
    val portapapeles = LocalClipboardManager.current
    val ambito = rememberCoroutineScope()
    val avisos = remember { SnackbarHostState() }
    var creando by remember { mutableStateOf(crearAlAbrir) }
    var viendo by remember { mutableStateOf<String?>(null) }
    val textoCopiado = stringResource(Res.string.copied, stringResource(Res.string.invitations_label))
    val copiar: (String) -> Unit = { valor ->
        portapapeles.setText(AnnotatedString(valor))
        ambito.launch { avisos.showSnackbar(textoCopiado) }
    }
    val botonNueva: @Composable () -> Unit = {
        ExtendedFloatingActionButton(
            onClick = { creando = true },
            text = { Text(stringResource(Res.string.invitations_new)) },
            icon = {},
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        )
    }

    if (enTelefono) {
        PaginaTelefono(stringResource(Res.string.invitations_title), alCerrar) {
            Box(Modifier.fillMaxSize()) {
                if (invitaciones.isEmpty()) {
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) { InvitacionesVacias() }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        // Abajo, sitio para que «Nueva» no tape la última.
                        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(invitaciones, key = { it.inviteId }) { inv ->
                            TarjetaInvitacion(inv) { viendo = inv.inviteId }
                        }
                    }
                }
                // El botón flotante de Android, abajo a la derecha.
                Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) { botonNueva() }
            }
        }
    } else {
        // En el marco no hay botón flotante: «Nueva» queda fijo arriba, a la
        // derecha, fuera de lo que se desplaza.
        MarcoOpcionesPc(
            stringResource(Res.string.invitations_title),
            alVolver = alCerrar,
            alCerrar = alCerrar,
            fijo = { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { botonNueva() } },
        ) {
            if (invitaciones.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    InvitacionesVacias()
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (inv in invitaciones) {
                        key(inv.inviteId) { TarjetaInvitacion(inv) { viendo = inv.inviteId } }
                    }
                }
            }
        }
    }

    if (creando) {
        DialogoNuevaInvitacion(alCerrar = { creando = false }) { etiqueta ->
            creando = false
            ambito.launch {
                withContext(Dispatchers.IO) { runCatching { servicios.engine.createInvitation(etiqueta.trim()) } }
            }
        }
    }

    // Se busca en el estado vivo: si cambia (alguien la usa), el diálogo lo dice.
    val vista = viendo?.let { id -> invitaciones.firstOrNull { it.inviteId == id } }
    if (vista != null) {
        val id = vista.inviteId
        DialogoDetalleInvitacion(
            servicios = servicios,
            inv = vista,
            alCopiar = copiar,
            alRevocar = {
                viendo = null
                ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.engine.revokeInvitation(id) } } }
            },
            alBorrar = {
                viendo = null
                ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.engine.deleteInvitation(id) } } }
            },
            alCerrar = { viendo = null },
        )
    }
    AvisoBreve(avisos)
}

/** La lista vacía de Android: título `titleMedium` y la explicación centrada. */
@Composable
private fun InvitacionesVacias() {
    Text(stringResource(Res.string.invitations_empty_title), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(Res.string.invitations_empty_explanation),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** Una invitación de la lista (Android `InvitationRow`): tarjeta de 16, nombre, ficha y uso. */
@Composable
private fun TarjetaInvitacion(inv: InvitationUi, alPulsar: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = alPulsar)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                inv.label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(8.dp))
            // El mismo orden que en la app: revocada gana a todo, y
            // «consumida» es haberla usado alguien, no cuántas veces.
            when {
                inv.revoked -> FichaEstado(stringResource(Res.string.invitations_chip_revoked), MaterialTheme.colorScheme.error)
                inv.useCount > 0 -> FichaEstado(stringResource(Res.string.invitations_chip_used_up), MaterialTheme.colorScheme.onSurfaceVariant)
                else -> FichaEstado(stringResource(Res.string.invitations_chip_unused), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            when {
                inv.useCount == 0 -> stringResource(Res.string.invitations_nobody_used_it)
                inv.useCount == 1 -> stringResource(
                    Res.string.invitations_used_by,
                    inv.usedByName ?: stringResource(Res.string.invitations_someone),
                )
                else -> stringResource(Res.string.invitations_used_times, inv.useCount)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (inv.useCount > 1) {
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(Res.string.invitations_reused_warning),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/** La invitación nueva (Android `NewInvitationDialog`): para quién, y «Crear» o «Cancelar». */
@Composable
private fun DialogoNuevaInvitacion(alCerrar: () -> Unit, alCrear: (String) -> Unit) {
    var nombre by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = alCerrar,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(stringResource(Res.string.invitations_new)) },
        text = {
            Column {
                Text(
                    stringResource(Res.string.invitations_who_for),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text(stringResource(Res.string.invitations_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { alCrear(nombre) }, enabled = nombre.isNotBlank()) {
                Text(stringResource(Res.string.invitations_create))
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * El código de una invitación (Android `InvitationDetailDialog`): el QR a todo
 * el ancho, el texto en mono debajo, copiar y el enlace, y los avisos en gris
 * y pequeños **debajo**. Una revocada o consumida ya no sirve: se dice por qué
 * y no se ofrece el código. Abajo, «Revocar» mientras no lo esté y «Borrar»
 * cuando ya lo está.
 */
@Composable
private fun DialogoDetalleInvitacion(
    servicios: ServiciosEscritorio,
    inv: InvitationUi,
    alCopiar: (String) -> Unit,
    alRevocar: () -> Unit,
    alBorrar: () -> Unit,
    alCerrar: () -> Unit,
) {
    val consumida = inv.useCount > 0
    val usable = !inv.revoked && !consumida
    AlertDialog(
        onDismissRequest = alCerrar,
        // Sin el ancho por defecto, como en Android: el QR de PQXDH son 155
        // módulos y lo que decide si otro teléfono lo lee es qué fracción del
        // fotograma ocupa.
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = 12.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(inv.label) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!usable) {
                    Text(
                        stringResource(
                            if (inv.revoked) Res.string.invitations_revoked_explanation
                            else Res.string.invitations_used_up_explanation,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (inv.revoked) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val qr = remember(inv.inviteId) {
                        runCatching { servicios.engine.invitationQrPayload(inv.inviteId) }.getOrNull()
                    }
                    // Como Android (O83): mientras se enseña el QR, quien lo escanee a
                    // tiro pide el resto por el enlace cercano (diseno-sin-internet §6.4).
                    androidx.compose.runtime.LaunchedEffect(inv.inviteId) {
                        withContext(Dispatchers.IO) { runCatching { servicios.mostrandoInvitacion(inv.inviteId) } }
                    }
                    // Lo que se copia es **siempre** base64: los bytes crudos del
                    // QR, pegados en un campo de texto, no se pueden reenviar.
                    val texto = remember(inv.inviteId) {
                        runCatching { servicios.engine.invitationText(inv.inviteId) }.getOrNull()
                            ?: qr?.let { Invitation.asPastableText(it) }
                    }
                    // El enlace lleva el idioma de la app de quien invita
                    // (docs/diseno-enlace-invitacion.md §5.1).
                    val enlace = remember(inv.inviteId) {
                        runCatching { servicios.engine.invitationLink(inv.inviteId, idiomaDelSistema()) }.getOrNull()
                    }
                    val caducidad = remember { runCatching { servicios.engine.caducidadInvitacion() }.getOrDefault(0) }
                    if (qr != null) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CodigoQr(qr) }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (texto != null) {
                        Text(
                            texto,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        if (texto != null) {
                            TextButton(onClick = { alCopiar(texto) }) { Text(stringResource(Res.string.invitations_copy_as_text)) }
                        }
                        if (enlace != null) {
                            // En el iPhone, la hoja de compartir con la frase de
                            // Android; en el PC no la hay y se copia el enlace.
                            if (enTelefono) {
                                val frase = stringResource(Res.string.invitations_link_share_text, enlace)
                                TextButton(onClick = { compartirTexto(frase) }) { Text(stringResource(Res.string.invitations_share_link)) }
                            } else {
                                TextButton(onClick = { alCopiar(enlace) }) { Text(stringResource(Res.string.invitacion_copiar_enlace)) }
                            }
                        }
                    }
                    // Lo que es el enlace y lo que deja en el camino, antes de
                    // mandarlo, con la fecha hasta la que sirve.
                    Text(
                        textoDelEnlace(caducidad),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    // La dirección .onion va en claro aquí dentro y no se puede
                    // evitar: es justo lo que la invitación existe para
                    // comunicar. Lo que sí se puede es decirlo.
                    Text(
                        stringResource(Res.string.invitations_qr_warning),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        confirmButton = {
            if (!inv.revoked) {
                TextButton(onClick = alRevocar) {
                    Text(stringResource(Res.string.invitations_revoke), color = MaterialTheme.colorScheme.error)
                }
            } else {
                TextButton(onClick = alBorrar) {
                    Text(stringResource(Res.string.invitations_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } },
    )
}

/** La ficha de estado con las medidas del `Chip` de Android (`Components.kt`). */
@Composable
private fun FichaEstado(texto: String, color: Color) {
    Box(
        Modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(texto, color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}
