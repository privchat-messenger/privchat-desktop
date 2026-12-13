@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.privchat.chat.ChatEngine
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.chat_came_with_invitation
import es.secureaudit.privchat.escritorio.app.recursos.chat_it_does_not_match
import es.secureaudit.privchat.escritorio.app.recursos.chat_it_matches
import es.secureaudit.privchat.escritorio.app.recursos.chat_verify_dialog_explanation
import es.secureaudit.privchat.escritorio.app.recursos.chat_verify_later
import es.secureaudit.privchat.escritorio.app.recursos.chat_verify_now
import es.secureaudit.privchat.escritorio.app.recursos.chat_verify_nudge
import es.secureaudit.privchat.escritorio.app.recursos.chat_via_group
import es.secureaudit.privchat.escritorio.app.recursos.chat_you_added_them
import es.secureaudit.privchat.escritorio.app.recursos.confianza_invitacion
import es.secureaudit.privchat.escritorio.app.recursos.confianza_invitacion_expl
import es.secureaudit.privchat.escritorio.app.recursos.confianza_presentado
import es.secureaudit.privchat.escritorio.app.recursos.confianza_presentado_expl
import es.secureaudit.privchat.escritorio.app.recursos.confianza_titulo
import es.secureaudit.privchat.escritorio.app.recursos.confianza_verificado
import es.secureaudit.privchat.escritorio.app.recursos.confianza_verificado_expl
import es.secureaudit.privchat.escritorio.app.recursos.ic_marca
import es.secureaudit.privchat.escritorio.app.recursos.pq_curacion_activa
import es.secureaudit.privchat.escritorio.app.recursos.pq_curacion_parada
import es.secureaudit.privchat.escritorio.app.recursos.pq_curacion_pendiente
import es.secureaudit.privchat.escritorio.app.recursos.pq_curacion_titulo
import es.secureaudit.privchat.escritorio.app.recursos.verify_code_unreadable
import es.secureaudit.privchat.escritorio.app.recursos.verify_compare_by_hand
import es.secureaudit.privchat.escritorio.app.recursos.verify_no_camera
import es.secureaudit.privchat.escritorio.app.recursos.verify_no_camera_explanation
import es.secureaudit.privchat.escritorio.app.recursos.verify_paste_check
import es.secureaudit.privchat.escritorio.app.recursos.verify_paste_code
import es.secureaudit.privchat.escritorio.app.recursos.verify_paste_field
import es.secureaudit.privchat.escritorio.app.recursos.verify_remove
import es.secureaudit.privchat.escritorio.app.recursos.verify_result_match
import es.secureaudit.privchat.escritorio.app.recursos.verify_result_mismatch
import es.secureaudit.privchat.escritorio.app.recursos.verify_result_other_person
import es.secureaudit.privchat.escritorio.app.recursos.verify_result_own_code
import es.secureaudit.privchat.escritorio.app.recursos.verify_scan_hint
import es.secureaudit.privchat.escritorio.app.recursos.verify_scan_theirs
import es.secureaudit.privchat.escritorio.app.recursos.verify_scan_title
import es.secureaudit.privchat.escritorio.app.recursos.verify_title
import es.secureaudit.privchat.escritorio.app.recursos.verify_your_code
import es.secureaudit.privchat.escritorio.app.recursos.verify_your_code_explanation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/*
 * La verificacion en persona, calcada de la app de Android (VerifyScreen,
 * ChatScreen): los tres niveles de confianza con el actual marcado, mi codigo
 * en QR, escanear el del otro, pegarlo como texto, comparar la huella a mano,
 * la curacion post-cuantica de esta relacion y quitar la verificacion. Y los
 * dos avisos de la conversacion: de donde salio el contacto y el empujon a
 * verificar. Android es la referencia de todo; aqui no se inventa nada.
 */

/** Los tres niveles de confianza de Android (1.14.0). Solo el tercero significa que alguien comprobo la huella. */
internal enum class NivelConfianza(val etiqueta: StringResource, val explicacion: StringResource) {
    PRESENTADO(Res.string.confianza_presentado, Res.string.confianza_presentado_expl),
    INVITACION(Res.string.confianza_invitacion, Res.string.confianza_invitacion_expl),
    VERIFICADO(Res.string.confianza_verificado, Res.string.confianza_verificado_expl),
}

internal fun nivelConfianza(c: ContactUi): NivelConfianza = when {
    c.verified -> NivelConfianza.VERIFICADO
    c.viaGrupo != null -> NivelConfianza.PRESENTADO
    else -> NivelConfianza.INVITACION
}

/**
 * De dónde salió este contacto, en una frase: presentado en un grupo, con
 * una invitación tuya, o le añadiste tú. null si no se sabe. La pinta el
 * perfil del contacto (§18, O102) y, fuera del chat 1:1, la banda de siempre.
 */
@Composable
internal fun textoOrigenContacto(contacto: ContactUi): String? = when {
    contacto.viaGrupo != null -> stringResource(Res.string.chat_via_group, contacto.viaGrupo!!)
    contacto.viaInvitation != null -> stringResource(Res.string.chat_came_with_invitation, contacto.viaInvitation!!)
    contacto.usedTheirInvitation -> stringResource(Res.string.chat_you_added_them)
    else -> null
}

/** Una banda de aviso bajo la cabecera, como `Banner` de Android. */
@Composable
internal fun BandaAviso(texto: String, tinta: Color) {
    Box(
        Modifier.fillMaxWidth().background(tinta.copy(alpha = 0.12f)).padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Text(texto, style = MaterialTheme.typography.bodySmall, color = tinta)
    }
}

/**
 * De donde salio este contacto y el empujon a verificar, bajo la cabecera,
 * como en Android. La procedencia de un presentado va primero: decir «le
 * anadiste tu» a los dos lados de un par que presento el admin de un grupo
 * era mentir dos veces. El empujon se aparta con «Luego» y vuelve en la
 * siguiente apertura mientras siga sin verificar.
 */
@Composable
internal fun AvisosDeContacto(
    servicios: ServiciosEscritorio,
    contacto: ContactUi,
    /** 15-11 (§18, O102): en el chat 1:1 la procedencia ya no va aquí, va al perfil. */
    conOrigen: Boolean = true,
) {
    val origen = textoOrigenContacto(contacto)
    if (conOrigen && origen != null && !contacto.esPropio) BandaAviso(origen, MaterialTheme.colorScheme.onSurfaceVariant)

    var aviso by remember(contacto.peerId) { mutableStateOf(true) }
    var comparando by remember(contacto.peerId) { mutableStateOf(false) }
    if (!contacto.verified && !contacto.caducado && !contacto.esPropio && aviso) {
        Column(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                stringResource(Res.string.chat_verify_nudge),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Row {
                TextButton(onClick = { comparando = true }) { Text(stringResource(Res.string.chat_verify_now)) }
                TextButton(onClick = { aviso = false }) {
                    Text(stringResource(Res.string.chat_verify_later), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (comparando) DialogoCompararAMano(servicios, contacto) { comparando = false }
}

/** Comparar la huella en voz alta o por otro canal: «Coincide» la marca verificada, «No coincide» la desmarca. */
@Composable
internal fun DialogoCompararAMano(servicios: ServiciosEscritorio, contacto: ContactUi, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope()
    fun marcar(si: Boolean) {
        alCerrar()
        ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.engine.setVerified(contacto.peerId, si) } } }
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.verify_title, contacto.name)) },
        text = {
            Column {
                Text(
                    stringResource(Res.string.chat_verify_dialog_explanation),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                SelectionContainer {
                    Text(contacto.fingerprint, fontFamily = FontFamily.Monospace, fontSize = 17.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = { TextButton(onClick = { marcar(true) }) { Text(stringResource(Res.string.chat_it_matches)) } },
        dismissButton = { TextButton(onClick = { marcar(false) }) { Text(stringResource(Res.string.chat_it_does_not_match)) } },
    )
}

/**
 * «Verificar en persona»: la pantalla de Android. Cada uno ensena su codigo y
 * escanea el del otro, y la conversacion queda atada a dos personas que se
 * han visto. El QR de la invitacion solo cierra media puerta.
 */
@Composable
internal fun PantallaVerificar(servicios: ServiciosEscritorio, contacto: ContactUi, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope()
    var miCodigo by remember { mutableStateOf<String?>(null) }
    var curacion by remember { mutableStateOf<ChatEngine.CuracionPq?>(null) }
    var resultado by remember { mutableStateOf<ChatEngine.VerificationResult?>(null) }
    var escaneando by remember { mutableStateOf(false) }
    var pegando by remember { mutableStateOf(false) }
    var codigoPegado by remember { mutableStateOf("") }
    var aMano by remember { mutableStateOf(false) }
    LaunchedEffect(contacto.peerId) {
        withContext(Dispatchers.IO) {
            miCodigo = runCatching { servicios.engine.myVerificationCode() }.getOrNull()
            curacion = runCatching { servicios.engine.curacionPq(contacto.peerId) }.getOrNull()
        }
    }
    fun comprobar(codigo: String) {
        ambito.launch {
            resultado = withContext(Dispatchers.IO) {
                runCatching { servicios.engine.verifyWithScannedCode(contacto.peerId, codigo) }
                    // El motivo no se pinta (la banda dice «no se puede leer»), pero
                    // tampoco se le pasa un `message` en español (§4.125): la clase.
                    .getOrElse { ChatEngine.VerificationResult.CodigoInvalido(nombreDeError(it)) }
            }
        }
    }

    val titulo = stringResource(Res.string.verify_title, contacto.name)
    val tituloEscaneo = stringResource(Res.string.verify_scan_title)
    val cuerpo: @Composable () -> Unit = {
        CuerpoVerificar(
            contacto = contacto,
            miCodigo = miCodigo,
            curacion = curacion,
            resultado = resultado,
            alEscanear = { resultado = null; escaneando = true },
            alPegar = { pegando = true },
            alComparar = { aMano = true },
            alQuitar = {
                resultado = null
                ambito.launch {
                    withContext(Dispatchers.IO) { runCatching { servicios.engine.setVerified(contacto.peerId, false) } }
                }
            },
        )
    }
    val escaneo: @Composable () -> Unit = {
        EscaneoVerificar(alLeer = { leido ->
            escaneando = false
            comprobar(leido)
        })
    }

    if (enTelefono) {
        // Pantalla entera como en Android (VerifyScreen y ScanQrScreen): llega
        // a los bordes y la barra aparta la zona segura (O46, O62).
        Dialog(
            onDismissRequest = { if (escaneando) escaneando = false else alCerrar() },
            properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false),
        ) {
            if (escaneando) {
                PaginaEscanear(tituloEscaneo, alCancelar = { escaneando = false }) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { escaneo() }
                }
            } else {
                PaginaTelefono(titulo, alCerrar) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                        cuerpo()
                    }
                }
            }
        }
    } else {
        // En el PC, el marco de 640 de Ajustes y Mi identidad (O46): esquinas,
        // barra con el titulo y «Cerrar» abajo. Escanear es su segunda pagina,
        // con la flecha para volver.
        val volverDelEscaneo: (() -> Unit)? = if (escaneando) ({ escaneando = false }) else null
        MarcoOpcionesPc(
            titulo = if (escaneando) tituloEscaneo else titulo,
            alVolver = volverDelEscaneo,
            alCerrar = alCerrar,
        ) {
            // 16 del marco y 4 aqui: los 20 de Android a cada lado.
            Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                if (escaneando) escaneo() else cuerpo()
            }
        }
    }

    if (pegando) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { pegando = false },
            title = { Text(stringResource(Res.string.verify_paste_code)) },
            text = {
                OutlinedTextField(
                    value = codigoPegado,
                    onValueChange = { codigoPegado = it },
                    label = { Text(stringResource(Res.string.verify_paste_field)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(enabled = codigoPegado.isNotBlank(), onClick = {
                    val codigo = codigoPegado.trim()
                    pegando = false
                    codigoPegado = ""
                    comprobar(codigo)
                }) { Text(stringResource(Res.string.verify_paste_check)) }
            },
            dismissButton = { TextButton(onClick = { pegando = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
    if (aMano) DialogoCompararAMano(servicios, contacto) { aMano = false }
}

/**
 * Lo de dentro de la pantalla de verificar, igual en el iPhone y en el PC:
 * `VerifyScreen.kt` de Android, centrado y con las etiquetas de seccion de
 * Android (`EtiquetaSeccion`: 1 sp de espaciado), O46.
 */
@Composable
private fun CuerpoVerificar(
    contacto: ContactUi,
    miCodigo: String?,
    curacion: ChatEngine.CuracionPq?,
    resultado: ChatEngine.VerificationResult?,
    alEscanear: () -> Unit,
    alPegar: () -> Unit,
    alComparar: () -> Unit,
    alQuitar: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        resultado?.let {
            Spacer(Modifier.height(16.dp))
            BandaResultado(it, contacto.name)
        }
        Spacer(Modifier.height(20.dp))
        EtiquetaSeccion(stringResource(Res.string.confianza_titulo))
        val nivel = nivelConfianza(contacto)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
        ) {
            for (n in NivelConfianza.entries) {
                Row(verticalAlignment = Alignment.Top) {
                    if (n == nivel) {
                        IconoPc(Res.drawable.ic_marca, stringResource(n.etiqueta), tamano = 18.dp)
                    } else {
                        Spacer(Modifier.width(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            stringResource(n.etiqueta),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (n == nivel) FontWeight.SemiBold else null,
                            color = if (n == nivel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            stringResource(n.explicacion),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (n != NivelConfianza.VERIFICADO) Spacer(Modifier.height(10.dp))
            }
        }

        Spacer(Modifier.height(20.dp))
        EtiquetaSeccion(stringResource(Res.string.verify_your_code))
        Text(
            stringResource(Res.string.verify_your_code_explanation, contacto.name),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            miCodigo?.let { CodigoQr(it, lado = 240.dp) }
        }

        Spacer(Modifier.height(24.dp))
        Button(onClick = alEscanear, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.verify_scan_theirs, contacto.name))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = alPegar, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.verify_paste_code))
        }

        Spacer(Modifier.height(24.dp))
        EtiquetaSeccion(stringResource(Res.string.verify_no_camera))
        Text(
            stringResource(Res.string.verify_no_camera_explanation),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        SelectionContainer {
            Text(
                contacto.fingerprint,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = alComparar, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.verify_compare_by_hand))
        }

        Spacer(Modifier.height(24.dp))
        EtiquetaSeccion(stringResource(Res.string.pq_curacion_titulo))
        Text(
            when {
                curacion == null -> stringResource(Res.string.pq_curacion_pendiente)
                curacion.parada -> stringResource(Res.string.pq_curacion_parada)
                curacion.activaDesde > 0L -> stringResource(Res.string.pq_curacion_activa, formatearDia(diaDe(curacion.activaDesde / 1000.0)))
                else -> stringResource(Res.string.pq_curacion_pendiente)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (contacto.verified) {
            Spacer(Modifier.height(24.dp))
            TextButton(onClick = alQuitar) { Text(stringResource(Res.string.verify_remove)) }
        }
        Spacer(Modifier.height(32.dp))
    }
}

/**
 * Escanear el codigo del otro como `ScanQrScreen.kt` de Android (O44): el
 * visor y la pista **debajo** del visor, centrada, antes de los botones de
 * fichero y portapapeles (O80). El visor es el de cada plataforma.
 */
@Composable
private fun EscaneoVerificar(alLeer: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        VisorQr(alLeer = alLeer) {
            Text(
                stringResource(Res.string.verify_scan_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * La barra de `ScanQrScreen.kt` en el telefono: «Cancelar» a la izquierda en
 * vez de la flecha, el titulo y `surfaceContainer`.
 */
@Composable
private fun PaginaEscanear(titulo: String, alCancelar: () -> Unit, contenido: @Composable () -> Unit) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(titulo, maxLines = 1) },
                navigationIcon = { TextButton(onClick = alCancelar) { Text(stringResource(Res.string.cancel)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
    ) { relleno ->
        Box(Modifier.padding(relleno).fillMaxSize()) { contenido() }
    }
}

/** El resultado de comparar: el acento de la app si coincide, el de error en cualquier otro caso. */
@Composable
private fun BandaResultado(resultado: ChatEngine.VerificationResult, nombre: String) {
    val (texto, bueno) = when (resultado) {
        is ChatEngine.VerificationResult.Coincide -> stringResource(Res.string.verify_result_match, nombre) to true
        is ChatEngine.VerificationResult.EsOtroContacto ->
            stringResource(Res.string.verify_result_other_person, resultado.nombre, nombre) to false
        is ChatEngine.VerificationResult.EsMiPropioCodigo -> stringResource(Res.string.verify_result_own_code, nombre) to false
        is ChatEngine.VerificationResult.NoCoincide -> stringResource(Res.string.verify_result_mismatch) to false
        is ChatEngine.VerificationResult.CodigoInvalido -> stringResource(Res.string.verify_code_unreadable) to false
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (bueno) colorVerificadoContenedor else MaterialTheme.colorScheme.errorContainer)
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            texto,
            style = MaterialTheme.typography.bodyMedium,
            color = if (bueno) colorSobreVerificadoContenedor else MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}
