package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.text.style.TextAlign
import es.secureaudit.privchat.escritorio.app.recursos.pin_attempts_left
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ErrorDeAlmacen
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.load_unavailable_title
import es.secureaudit.privchat.escritorio.app.recursos.load_unavailable_explanation
import es.secureaudit.privchat.escritorio.app.recursos.load_retry
import es.secureaudit.privchat.escritorio.app.recursos.load_wipe_and_start_over
import androidx.compose.material3.Surface
import es.secureaudit.privchat.escritorio.app.recursos.error_keystore
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.identity_pin_lock
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.claves_esperando_transferencia
import es.secureaudit.privchat.escritorio.app.recursos.claves_poniendo
import es.secureaudit.privchat.escritorio.app.recursos.claves_progreso
import es.secureaudit.privchat.escritorio.app.recursos.claves_quitando
import es.secureaudit.privchat.escritorio.app.recursos.entrada_abrir_titulo
import es.secureaudit.privchat.escritorio.app.recursos.entrada_crear
import es.secureaudit.privchat.escritorio.app.recursos.entrada_olvide_pin
import es.secureaudit.privchat.escritorio.app.recursos.entrada_telefono_abriendo
import es.secureaudit.privchat.escritorio.app.recursos.entrada_telefono_texto
import es.secureaudit.privchat.escritorio.app.recursos.entrada_telefono_titulo
import es.secureaudit.privchat.escritorio.app.recursos.panic_pin_explain
import es.secureaudit.privchat.escritorio.app.recursos.panic_pin_label
import es.secureaudit.privchat.escritorio.app.recursos.panic_pin_same_as_normal
import es.secureaudit.privchat.escritorio.app.recursos.panic_pin_title
import es.secureaudit.privchat.escritorio.app.recursos.pin_before_texto
import es.secureaudit.privchat.escritorio.app.recursos.pin_before_title
import es.secureaudit.privchat.escritorio.app.recursos.pin_campo
import es.secureaudit.privchat.escritorio.app.recursos.pin_current
import es.secureaudit.privchat.escritorio.app.recursos.pin_deriving
import es.secureaudit.privchat.escritorio.app.recursos.pin_enable
import es.secureaudit.privchat.escritorio.app.recursos.pin_enclave
import es.secureaudit.privchat.escritorio.app.recursos.pin_enter
import es.secureaudit.privchat.escritorio.app.recursos.pin_estado_con
import es.secureaudit.privchat.escritorio.app.recursos.pin_estado_sin
import es.secureaudit.privchat.escritorio.app.recursos.pin_llavero
import es.secureaudit.privchat.escritorio.app.recursos.pin_mismatch
import es.secureaudit.privchat.escritorio.app.recursos.pin_poner
import es.secureaudit.privchat.escritorio.app.recursos.pin_quitar
import es.secureaudit.privchat.escritorio.app.recursos.pin_remove
import es.secureaudit.privchat.escritorio.app.recursos.pin_remove_explanation
import es.secureaudit.privchat.escritorio.app.recursos.pin_remove_title
import es.secureaudit.privchat.escritorio.app.recursos.pin_repeat
import es.secureaudit.privchat.escritorio.app.recursos.pin_set_explanation
import es.secureaudit.privchat.escritorio.app.recursos.pin_set_title
import es.secureaudit.privchat.escritorio.app.recursos.pin_understood
import es.secureaudit.privchat.escritorio.app.recursos.pin_unlock
import es.secureaudit.privchat.escritorio.app.recursos.pin_wrong
import es.secureaudit.privchat.escritorio.app.recursos.panico_avisar_seccion
import es.secureaudit.privchat.escritorio.app.recursos.panico_avisar_texto
import es.secureaudit.privchat.escritorio.app.recursos.panico_texto_fabrica
import es.secureaudit.privchat.escritorio.app.recursos.panico_texto_pista
import es.secureaudit.privchat.escritorio.app.recursos.panico_texto_guardar
import es.secureaudit.privchat.escritorio.app.recursos.panico_marcados
import es.secureaudit.privchat.escritorio.app.recursos.panico_marcados_ninguno
import es.secureaudit.privchat.escritorio.app.recursos.panico_avisar_nota
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.privchat.escritorio.app.recursos.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.padding

/*
 * El PIN del telefono (docs/diseno-apple.md, B2), calcado del de Android: la
 * clave maestra la custodia el sistema (Secure Enclave o llavero) y el PIN,
 * si se pone, es la segunda mitad. Sin PIN el almacen se abre solo con el
 * telefono desbloqueado; con PIN hacen falta las dos cosas y, como en
 * Android, no hay contador de intentos: el Argon2id de medio segundo por
 * intento y que el secreto no salga del aparato son la defensa. El PIN de
 * panico borra todo al teclearse en el desbloqueo.
 */

private const val PIN_MINIMO = 4
private const val PIN_MAXIMO = 16

@Composable
internal fun CampoPin(valor: String, etiqueta: String, alCambiar: (String) -> Unit, enabled: Boolean = true) {
    OutlinedTextField(
        value = valor,
        onValueChange = { nuevo -> if (nuevo.length <= PIN_MAXIMO && nuevo.all { it.isDigit() }) alCambiar(nuevo) },
        label = { Text(etiqueta) },
        singleLine = true,
        enabled = enabled,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Se ofrece el PIN una sola vez, con la identidad recién creada (O41 de
 * docs/diseno-apariencia.md; `PinOfferDialog.kt` y `MainActivity.kt`
 * `identityWasJustCreated` en Android). Se ofrece, no se impone, y al
 * principio, cuando equivocarse todavía no cuesta nada.
 */
internal object OfertaPin {
    var pendiente by mutableStateOf(false)
}

/** El diálogo de [OfertaPin], con los textos de Android; «Poner un PIN» abre el de siempre. */
@Composable
internal fun DialogoOfertaPin(servicios: ServiciosEscritorio, alTerminar: () -> Unit) {
    var poniendo by remember { mutableStateOf(false) }
    if (poniendo) {
        DialogoPonerPin(servicios, alHecho = { poniendo = false; alTerminar() }) { poniendo = false; alTerminar() }
        return
    }
    AlertDialog(
        onDismissRequest = alTerminar,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(stringResource(Res.string.pin_offer_title)) },
        text = {
            Column {
                Text(stringResource(Res.string.pin_offer_why), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(Res.string.pin_offer_what_it_costs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(Res.string.pin_offer_later_hint), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { poniendo = true }) { Text(stringResource(Res.string.pin_offer_set)) } },
        dismissButton = { TextButton(onClick = alTerminar) { Text(stringResource(Res.string.pin_offer_later)) } },
    )
}

/** La entrada del telefono: sin frase. Estrena, abre sola, o pide el PIN si lo hay. */
@Composable
internal fun EntradaTelefono(dir: Fichero, dispositivo: Sellado, alDemo: (() -> Unit)?, alAbrir: (AlmacenEscritorio) -> Unit, alBorrado: () -> Unit) {
    val existe = remember(dir) { AlmacenEscritorio.existe(dir) }
    if (!existe) EstrenarTelefono(dir, dispositivo, alDemo, alAbrir) else AbrirTelefono(dir, dispositivo, alAbrir, alBorrado)
}

@Composable
private fun EstrenarTelefono(dir: Fichero, dispositivo: Sellado, alDemo: (() -> Unit)?, alAbrir: (AlmacenEscritorio) -> Unit) {
    var trabajando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    val ambito = rememberCoroutineScope()
    ColumnaEntrada {
        Text(stringResource(Res.string.entrada_telefono_titulo), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(Res.string.entrada_telefono_texto), style = MaterialTheme.typography.bodyMedium)
        // Sin la nota de las capturas: en Ajustes → Seguridad su tarjeta sale
        // «No disponible», sin explicar el motivo (regla del usuario, 13-11).
        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(mensajeDeAlmacen(it), color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        if (trabajando) {
            CircularProgressIndicator()
        } else {
            Button(onClick = {
                trabajando = true
                error = null
                ambito.launch {
                    val resultado = withContext(Dispatchers.IO) {
                        runCatching { AlmacenEscritorio.estrenarConDispositivo(dir, dispositivo) }
                    }
                    trabajando = false
                    // Recién creada: se ofrecerá el PIN una vez, como en Android (O41).
                    resultado.onSuccess { IdentidadEstrenada.marcar(it); OfertaPin.pendiente = true; alAbrir(it) }.onFailure { error = it; Registro.w("Entrada", "No se pudo estrenar", it) }
                }
            }) { Text(stringResource(Res.string.entrada_crear)) }
            BotonDemo(alDemo)
            BotonRestaurarCopia(dir, dispositivo, alAbrir)
        }
    }
}

@Composable
private fun AbrirTelefono(dir: Fichero, dispositivo: Sellado, alAbrir: (AlmacenEscritorio) -> Unit, alBorrado: () -> Unit) {
    val pinActivo = remember(dir) { runCatching { AlmacenEscritorio.pinActivo(dir, dispositivo) }.getOrDefault(false) }
    var pin by remember { mutableStateOf("") }
    var trabajando by remember { mutableStateOf(!pinActivo) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var restantes by remember { mutableStateOf(if (pinActivo && Intentos.borrarPorIntentos()) Intentos.restantes() else null) }
    var confirmando by remember { mutableStateOf(false) }
    var borrando by remember { mutableStateOf(false) }
    // El estado roto (fallo 124): el PIN es el bueno y la base no abre.
    var roto by remember { mutableStateOf<ErrorDeAlmacen.BaseIlegible?>(null) }
    var pinUsado by remember { mutableStateOf<String?>(null) }
    // El Llavero ya no abre lo guardado (O63): la pantalla de Android, no un error suelto.
    var sinLlavero by remember { mutableStateOf<Throwable?>(null) }
    val ambito = rememberCoroutineScope()

    fun intentar(conPin: String?) {
        trabajando = true
        error = null
        pinUsado = conPin
        ambito.launch {
            var panico = false
            val resultado = withContext(Dispatchers.IO) {
                if (conPin != null && runCatching { AlmacenEscritorio.esPinDePanico(dir, dispositivo, conPin) }.getOrDefault(false)) {
                    // El PIN de panico: se tritura todo, igual que en Android, y se
                    // vuelve a la pantalla de estrenar como si nunca hubiera habido nada.
                    withContext(NonCancellable) { runCatching { AlmacenEscritorio.destruir(dir) }; runCatching { Avisos.olvidar() } }
                    panico = true
                    Result.failure(ErrorDeAlmacen.NoHayAlmacen(dir))
                } else {
                    runCatching { AlmacenEscritorio.abrirConDispositivo(dir, dispositivo, conPin) }
                }
            }
            trabajando = false
            if (panico) {
                alBorrado()
                return@launch
            }
            resultado.onSuccess { pin = ""; Intentos.acierto(); alAbrir(it) }.onFailure {
                if (it is ErrorDeAlmacen.BaseIlegible) {
                    // El PIN bueno con la base ilegible NO cuenta como fallo
                    // (§1.5.f): no se suma a «borrar tras 10 fallos».
                    Intentos.acierto()
                    roto = it
                    return@launch
                }
                if (it is ErrorDeAlmacen.PinIncorrecto) {
                    // Como en Android: el contador vive fuera del almacen, y con
                    // «borrar todo tras 10 fallos» el decimo tritura todo.
                    if (Intentos.fallo()) {
                        withContext(NonCancellable + Dispatchers.IO) { runCatching { AlmacenEscritorio.destruir(dir) }; runCatching { Avisos.olvidar() } }
                        Intentos.acierto()
                        alBorrado()
                        return@launch
                    }
                    restantes = if (Intentos.borrarPorIntentos()) Intentos.restantes() else null
                } else {
                    Registro.w("Entrada", "No se pudo abrir el almacen", it)
                    // El almacén envuelve el fallo del Llavero en `AlmacenDanado`.
                    if (it is es.secureaudit.p2pmsg.storage.VaultUnavailableException ||
                        (it is ErrorDeAlmacen.AlmacenDanado && it.causa is es.secureaudit.p2pmsg.storage.VaultUnavailableException)
                    ) {
                        // El motivo es el del Llavero, no el genérico de «carpeta dañada».
                        sinLlavero = (it as? ErrorDeAlmacen.AlmacenDanado)?.causa ?: it
                        return@launch
                    }
                }
                error = it
            }
        }
    }

    // Sin PIN el almacen se abre solo: la clave la tiene el sistema.
    if (!pinActivo) LaunchedEffect(Unit) { intentar(null) }

    roto?.let { r ->
        EstadoRotoPc(
            dir = dir,
            conPin = r.conPin,
            pin = pinUsado,
            abrirSellado = { dispositivo },
            alReintentar = {
                roto = null
                intentar(pinUsado)
            },
            alApartadoTodo = {
                roto = null
                alBorrado()
            },
        )
        return
    }

    sinLlavero?.let {
        IdentidadNoAbre(
            // El texto de «la clave del teléfono no responde», no el nombre de la excepción.
            motivo = stringResource(Res.string.error_keystore),
            alReintentar = {
                sinLlavero = null
                intentar(pinUsado)
            },
            alBorrar = { confirmando = true },
        )
        if (confirmando) {
            DialogoEmpezarDeCero(
                trabajando = borrando,
                alConfirmar = {
                    borrando = true
                    ambito.launch {
                        withContext(NonCancellable + Dispatchers.IO) { runCatching { AlmacenEscritorio.destruir(dir) }; runCatching { Avisos.olvidar() } }
                        Intentos.acierto()
                        borrando = false
                        confirmando = false
                        sinLlavero = null
                        alBorrado()
                    }
                },
                alCerrar = { confirmando = false },
            )
        }
        return
    }

    ColumnaPin(conPin = pinActivo) {
        if (pinActivo) {
            CampoPin(pin, stringResource(Res.string.pin_campo), { pin = it; error = null }, enabled = !trabajando)
        }
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(mensajeDeAlmacen(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        }
        restantes?.let {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(Res.string.pin_attempts_left, it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        if (trabajando) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(if (pinActivo) Res.string.pin_deriving else Res.string.entrada_telefono_abriendo),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (pinActivo) {
            Button(enabled = pin.length >= PIN_MINIMO, onClick = { intentar(pin) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.pin_unlock)) }
            // Sin el PIN no hay entrada, pero sí salida (09-10-2026): lo mismo
            // que el PIN de pánico, pero pedido y confirmado.
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = { confirmando = true }) { Text(stringResource(Res.string.entrada_olvide_pin)) }
        }
    }
    if (confirmando) {
        DialogoEmpezarDeCero(
            trabajando = borrando,
            alConfirmar = {
                borrando = true
                ambito.launch {
                    withContext(NonCancellable + Dispatchers.IO) { runCatching { AlmacenEscritorio.destruir(dir) }; runCatching { Avisos.olvidar() } }
                    Intentos.acierto()
                    borrando = false
                    confirmando = false
                    alBorrado()
                }
            },
            alCerrar = { confirmando = false },
        )
    }
}

/**
 * La pantalla del PIN como `PinScreen.kt` (revisión 13-11, O42): todo
 * centrado, «PrivChat» arriba, «Introduce tu PIN…» en gris debajo y el botón a
 * todo el ancho. La usan la entrada del iPhone y el bloqueo de la app.
 */
@Composable
internal fun ColumnaPin(conPin: Boolean = true, contenido: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(Modifier.widthIn(max = 480.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("PrivChat", style = MaterialTheme.typography.headlineMedium)
            if (conPin) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(Res.string.pin_enter),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(24.dp))
            contenido()
        }
    }
}

/**
 * La seccion «Seguridad» de Ajustes en el telefono: el estado del PIN, donde
 * vive la clave maestra (dicho tal cual) y los gestos. Poner o quitar el PIN
 * recifra la base y los adjuntos todo o nada (fallo 124). Desde la 2.24.1 ya
 * no se cierra la sesion despues: las prekeys, el motor y los canales cambian
 * de clave en el punto de no retorno, como en Android.
 */
@Composable
internal fun SeccionSeguridad(servicios: ServiciosEscritorio, alCerrarSesion: () -> Unit) {
    var pinActivo by remember { mutableStateOf(servicios.pinActivo()) }
    var hayPanico by remember { mutableStateOf(pinActivo && servicios.hayPinDePanico()) }
    val enHardware = remember { servicios.claveMaestraEnHardware() }
    var poniendo by remember { mutableStateOf(false) }
    var quitando by remember { mutableStateOf(false) }
    var panico by remember { mutableStateOf(false) }
    var falloPanico by remember { mutableStateOf<Throwable?>(null) }
    val gestoPanico = remember { GestoDeClaves() }
    val ambito = rememberCoroutineScope()
    // Cambiar un PIN de pánico ya puesto o quitarlo debilita: pide el PIN
    // antes, como en Android (`MainActivity.kt`, onSetPanicPin/onClearPanicPin). O39.
    var pidiendoPin by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val txtCambiarPanico = stringResource(Res.string.confirm_change_panic)
    val txtQuitarPanico = stringResource(Res.string.confirm_remove_panic)

    // Fase 1 de docs/diseno-apariencia.md: las tarjetas y el orden de
    // `AjustesSeguridad.kt` (PIN, bloqueo, pánico, capturas). Los textos del
    // PIN se quedan los del iPhone: dicen dónde vive la clave de verdad.
    Tarjeta {
        EtiquetaSeccion(stringResource(Res.string.identity_pin_lock))
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(if (pinActivo) Res.string.pin_estado_con else Res.string.pin_estado_sin),
            style = MaterialTheme.typography.bodyMedium,
            color = if (pinActivo) colorVerificado else MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(if (enHardware) Res.string.pin_enclave else Res.string.pin_llavero),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        if (!pinActivo) {
            TextButton(onClick = { poniendo = true }) { Text(stringResource(Res.string.pin_poner)) }
        } else {
            TextButton(onClick = { quitando = true }) { Text(stringResource(Res.string.pin_quitar)) }
        }
    }
    EspacioEntreTarjetas()

    // Lo que en Android va dentro de la tarjeta de pánico, tras la línea:
    // el PIN de pánico, cambiarlo o quitarlo, y a quién avisar.
    SeccionPrivacidadExtra(servicios, pinActivo) {
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.identity_panic_pin), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                stringResource(if (hayPanico) Res.string.enabled else Res.string.disabled),
                style = MaterialTheme.typography.labelSmall,
                color = if (hayPanico) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(Res.string.identity_panic_pin_explain),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row {
            TextButton(onClick = { if (hayPanico) pidiendoPin = txtCambiarPanico to { panico = true } else panico = true }) {
                Text(stringResource(if (hayPanico) Res.string.identity_panic_pin_change else Res.string.identity_panic_pin_set))
            }
            if (hayPanico) {
                TextButton(onClick = {
                    pidiendoPin = txtQuitarPanico to {
                        gestoPanico.lanzar(ambito) {
                            falloPanico = null
                            withContext(NonCancellable + Dispatchers.IO) { runCatching { servicios.quitarPinDePanico() } }
                                .onSuccess { hayPanico = false }
                                .onFailure { falloPanico = it; Registro.w("Pin", "No se pudo quitar el PIN de panico", it) }
                        }
                    }
                }) { Text(stringResource(Res.string.identity_panic_pin_remove), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        falloPanico?.let {
            Text(textoDeErrorOGenerico(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        // Avisar a contactos (docs/diseno-panico-y-voz.md §7.1): solo con PIN de panico.
        if (hayPanico) {
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            SeccionAvisarContactos(servicios)
        }
    }

    if (poniendo) DialogoPonerPin(servicios, alHecho = { poniendo = false; pinActivo = true }) { poniendo = false }
    if (quitando) DialogoQuitarPin(servicios, alHecho = { quitando = false; pinActivo = false; hayPanico = false }) { quitando = false }
    if (panico) DialogoPinPanico(servicios, alHecho = { panico = false; hayPanico = true }) { panico = false }
    pidiendoPin?.let { (mensaje, accion) ->
        DialogoConfirmarPin(
            servicios,
            mensaje = mensaje,
            alConfirmado = { pidiendoPin = null; accion() },
            alCerrar = { pidiendoPin = null },
        )
    }
}

/**
 * «Poniendo el PIN… No cierres PrivChat.» con el avance (ficheros hechos de
 * un total) y, si toca, que se espera a una transferencia en marcha: lo que
 * `OperacionDeClaves` va contando mientras dura el cambio.
 */
@Composable
private fun ProgresoDeClaves(servicios: ServiciosEscritorio, texto: StringResource) {
    val estado by servicios.estadoClaves.collectAsState()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator()
        Column {
            Text(stringResource(texto), style = MaterialTheme.typography.bodySmall)
            estado?.let { e ->
                if (e.total > 0) Text(stringResource(Res.string.claves_progreso, e.hechos, e.total), style = MaterialTheme.typography.labelSmall)
                if (e.nota?.startsWith("transferencias") == true) {
                    Text(stringResource(Res.string.claves_esperando_transferencia), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun DialogoPonerPin(servicios: ServiciosEscritorio, alHecho: () -> Unit, alCerrar: () -> Unit) {
    var entendido by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var repetido by remember { mutableStateOf("") }
    var trabajando by remember { mutableStateOf(false) }
    // El error con su texto propio (fallo 124): «PIN incorrecto» al poner un
    // PIN nuevo no significaba nada y mandaba a probar otro.
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    val gesto = remember { GestoDeClaves() }
    val ambito = rememberCoroutineScope()
    if (!entendido) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = alCerrar,
            title = { Text(stringResource(Res.string.pin_before_title)) },
            text = { Text(stringResource(Res.string.pin_before_texto), style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton(onClick = { entendido = true }) { Text(stringResource(Res.string.pin_understood)) } },
            dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
        )
        return
    }
    val coinciden = pin == repetido
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!trabajando) alCerrar() },
        title = { Text(stringResource(Res.string.pin_set_title)) },
        text = {
            Column {
                Text(stringResource(Res.string.pin_set_explanation), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                CampoPin(pin, stringResource(Res.string.pin_campo), { pin = it }, enabled = !trabajando)
                Spacer(Modifier.height(6.dp))
                CampoPin(repetido, stringResource(Res.string.pin_repeat), { repetido = it }, enabled = !trabajando)
                if (repetido.isNotEmpty() && !coinciden) {
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(Res.string.pin_mismatch), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                fallo?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(textoDeErrorOGenerico(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (trabajando) {
                    Spacer(Modifier.height(10.dp))
                    ProgresoDeClaves(servicios, Res.string.claves_poniendo)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !trabajando && pin.length >= PIN_MINIMO && coinciden, onClick = {
                val elegido = pin
                // Un gesto a la vez aunque lleguen cuatro clics antes de repintar.
                gesto.lanzar(ambito) {
                    val r = withContext(NonCancellable + Dispatchers.IO) {
                        runCatching { servicios.ponerPin(elegido) }.onFailure { Registro.w("Pin", "No se pudo poner el PIN", it) }
                    }
                    trabajando = false
                    r.onSuccess { alHecho() }.onFailure { fallo = it }
                }?.let {
                    trabajando = true
                    fallo = null
                }
            }) { Text(stringResource(Res.string.pin_enable)) }
        },
        dismissButton = { TextButton(enabled = !trabajando, onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun DialogoQuitarPin(servicios: ServiciosEscritorio, alHecho: () -> Unit, alCerrar: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var trabajando by remember { mutableStateOf(false) }
    var incorrecto by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    val gesto = remember { GestoDeClaves() }
    val ambito = rememberCoroutineScope()
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!trabajando) alCerrar() },
        title = { Text(stringResource(Res.string.pin_remove_title)) },
        text = {
            Column {
                Text(stringResource(Res.string.pin_remove_explanation), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                CampoPin(pin, stringResource(Res.string.pin_current), { pin = it; incorrecto = false; fallo = null }, enabled = !trabajando)
                if (incorrecto) {
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(Res.string.pin_wrong), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                // Solo «PIN incorrecto» cuando el PIN no es el suyo; lo demás, con su texto.
                fallo?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(textoDeErrorOGenerico(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (trabajando) {
                    Spacer(Modifier.height(10.dp))
                    ProgresoDeClaves(servicios, Res.string.claves_quitando)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !trabajando && pin.length >= PIN_MINIMO, onClick = {
                val actual = pin
                gesto.lanzar(ambito) {
                    val r = withContext(NonCancellable + Dispatchers.IO) {
                        runCatching {
                            if (!servicios.comprobarPin(actual)) return@runCatching false
                            servicios.quitarPin()
                            true
                        }.onFailure { Registro.w("Pin", "No se pudo quitar el PIN", it) }
                    }
                    trabajando = false
                    r.onSuccess { ok -> if (ok) alHecho() else incorrecto = true }.onFailure { fallo = it }
                }?.let {
                    trabajando = true
                    incorrecto = false
                    fallo = null
                }
            }) { Text(stringResource(Res.string.pin_remove)) }
        },
        dismissButton = { TextButton(enabled = !trabajando, onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun DialogoPinPanico(servicios: ServiciosEscritorio, alHecho: () -> Unit, alCerrar: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var repetido by remember { mutableStateOf("") }
    var trabajando by remember { mutableStateOf(false) }
    var igualQueElNormal by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    val gesto = remember { GestoDeClaves() }
    val ambito = rememberCoroutineScope()
    val coinciden = pin == repetido
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!trabajando) alCerrar() },
        title = { Text(stringResource(Res.string.panic_pin_title)) },
        text = {
            Column {
                Text(stringResource(Res.string.panic_pin_explain), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                CampoPin(pin, stringResource(Res.string.panic_pin_label), { pin = it; igualQueElNormal = false }, enabled = !trabajando)
                Spacer(Modifier.height(6.dp))
                CampoPin(repetido, stringResource(Res.string.pin_repeat), { repetido = it }, enabled = !trabajando)
                if (repetido.isNotEmpty() && !coinciden) {
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(Res.string.pin_mismatch), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (igualQueElNormal) {
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(Res.string.panic_pin_same_as_normal), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                fallo?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(textoDeErrorOGenerico(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (trabajando) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator()
                        Text(stringResource(Res.string.pin_deriving), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !trabajando && pin.length >= PIN_MINIMO && coinciden, onClick = {
                val elegido = pin
                gesto.lanzar(ambito) {
                    val resultado = withContext(NonCancellable + Dispatchers.IO) {
                        runCatching {
                            // No puede ser el PIN normal: teclearlo abriria la app en vez de borrarla.
                            if (servicios.comprobarPin(elegido)) return@runCatching false
                            servicios.ponerPinDePanico(elegido)
                            true
                        }.onFailure { Registro.w("Pin", "No se pudo poner el PIN de panico", it) }
                    }
                    trabajando = false
                    resultado.onSuccess { ok -> if (ok) alHecho() else igualQueElNormal = true }.onFailure { fallo = it }
                }?.let {
                    trabajando = true
                    igualQueElNormal = false
                    fallo = null
                }
            }) { Text(stringResource(Res.string.pin_enable)) }
        },
        dismissButton = { TextButton(enabled = !trabajando, onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * «Avisar a contactos» (docs/diseno-panico-y-voz.md §7.1), bajo el PIN de
 * panico del telefono: el texto unico (vacio = el de fabrica del idioma), los
 * marcados en «Mas» → «Avisar si uso el PIN de panico», y la nota honesta de
 * cuando sale y cuando no. Cambiar el texto no pide el PIN.
 */
@Composable
private fun SeccionAvisarContactos(servicios: ServiciosEscritorio) {
    val guardado = remember { runCatching { servicios.engine.textoPanico() }.getOrDefault("") }
    var texto by remember { mutableStateOf(guardado) }
    var ultimoGuardado by remember { mutableStateOf(guardado) }
    val estado by servicios.engine.state.collectAsState()
    val marcados = estado.contacts.filter { it.avisoPanico }.map { it.nombreCorto }
    val ambito = rememberCoroutineScope()
    EtiquetaSeccion(stringResource(Res.string.panico_avisar_seccion))
    Spacer(Modifier.height(4.dp))
    Text(stringResource(Res.string.panico_avisar_texto), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value = texto,
        onValueChange = { if (it.length <= es.secureaudit.privchat.chat.MAX_TEXTO_PANICO) texto = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(Res.string.panico_texto_fabrica)) },
        supportingText = { Text(stringResource(Res.string.panico_texto_pista)) },
        minLines = 2,
        maxLines = 5,
    )
    if (texto.trim() != ultimoGuardado) {
        TextButton(onClick = {
            val t = texto
            ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.engine.setTextoPanico(t) } } }
            ultimoGuardado = t.trim()
        }) { Text(stringResource(Res.string.panico_texto_guardar)) }
    }
    Spacer(Modifier.height(4.dp))
    Text(
        if (marcados.isEmpty()) stringResource(Res.string.panico_marcados_ninguno) else stringResource(Res.string.panico_marcados, marcados.joinToString(", ")),
        style = MaterialTheme.typography.bodyMedium,
    )
    Spacer(Modifier.height(4.dp))
    Text(stringResource(Res.string.panico_avisar_nota), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * «No se pudo abrir tu identidad» (O63), la de `LoadScreens.kt` de Android:
 * hay identidad guardada pero el Llavero ya no la descifra (tras restaurar el
 * iPhone, por ejemplo). La app nunca se inventa otra por su cuenta: eso te
 * haría aparecer como otra persona ante todos tus contactos. Dos salidas:
 * reintentar, o borrar todo y empezar de cero (con su confirmación).
 */
@Composable
internal fun IdentidadNoAbre(motivo: String, alReintentar: () -> Unit, alBorrar: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(stringResource(Res.string.load_unavailable_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(motivo, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(Res.string.load_unavailable_explanation), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            androidx.compose.material3.OutlinedButton(onClick = alReintentar) { Text(stringResource(Res.string.load_retry)) }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = alBorrar) {
                Text(stringResource(Res.string.load_wipe_and_start_over), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
