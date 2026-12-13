package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import org.jetbrains.compose.resources.ExperimentalResourceApi
import es.secureaudit.privchat.escritorio.app.recursos.acerca_mundo
import es.secureaudit.privchat.escritorio.app.recursos.identity_privchat_section
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.leerBytes
import es.secureaudit.p2pmsg.protocol.PerfilPayload
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.escritorio.AjustesEnClaro
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.disfraz_titulo
import es.secureaudit.privchat.escritorio.app.recursos.adjuntar_archivo
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_perfil_solo_verificados
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_perfil_solo_verificados_hint
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_ver_presentacion
import es.secureaudit.privchat.escritorio.app.recursos.disabled
import es.secureaudit.privchat.escritorio.app.recursos.enabled
import es.secureaudit.privchat.escritorio.app.recursos.identity_app_lock
import es.secureaudit.privchat.escritorio.app.recursos.identity_app_lock_caveat
import es.secureaudit.privchat.escritorio.app.recursos.identity_app_lock_needs_pin
import es.secureaudit.privchat.escritorio.app.recursos.identity_app_lock_off
import es.secureaudit.privchat.escritorio.app.recursos.identity_app_lock_on
import es.secureaudit.privchat.escritorio.app.recursos.app_lock_delay_title
import es.secureaudit.privchat.escritorio.app.recursos.app_lock_delay_hint
import es.secureaudit.privchat.escritorio.app.recursos.app_lock_delay_instant
import es.secureaudit.privchat.escritorio.app.recursos.app_lock_delay_30s
import es.secureaudit.privchat.escritorio.app.recursos.app_lock_delay_1m
import es.secureaudit.privchat.escritorio.app.recursos.app_lock_delay_5m
import es.secureaudit.privchat.escritorio.app.recursos.confirm_app_lock_delay
import es.secureaudit.privchat.escritorio.app.recursos.confirm_pin_title
import es.secureaudit.privchat.escritorio.app.recursos.confirm_pin_ok
import es.secureaudit.privchat.escritorio.app.recursos.pin_current
import es.secureaudit.privchat.escritorio.app.recursos.pin_wrong
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.Preferencias
import es.secureaudit.privchat.escritorio.app.recursos.identity_background_service
import es.secureaudit.privchat.escritorio.app.recursos.identity_donate
import es.secureaudit.privchat.escritorio.app.recursos.identity_me
import es.secureaudit.privchat.escritorio.app.recursos.identity_network
import es.secureaudit.privchat.escritorio.app.recursos.identity_notif_caveat_pc
import es.secureaudit.privchat.escritorio.app.recursos.identity_notif_caveat_telefono
import es.secureaudit.privchat.escritorio.app.recursos.identity_notif_explanation
import es.secureaudit.privchat.escritorio.app.recursos.identity_notif_sender
import es.secureaudit.privchat.escritorio.app.recursos.identity_notif_sender_off
import es.secureaudit.privchat.escritorio.app.recursos.identity_notif_sender_on
import es.secureaudit.privchat.escritorio.app.recursos.identity_notif_text
import es.secureaudit.privchat.escritorio.app.recursos.identity_notif_text_off
import es.secureaudit.privchat.escritorio.app.recursos.identity_notif_text_on
import es.secureaudit.privchat.escritorio.app.recursos.identity_panic
import es.secureaudit.privchat.escritorio.app.recursos.identity_panic_caveat
import es.secureaudit.privchat.escritorio.app.recursos.identity_panic_off
import es.secureaudit.privchat.escritorio.app.recursos.identity_panic_on
import es.secureaudit.privchat.escritorio.app.recursos.identity_screen_lock
import es.secureaudit.privchat.escritorio.app.recursos.identity_share
import es.secureaudit.privchat.escritorio.app.recursos.identity_sonido_dentro
import es.secureaudit.privchat.escritorio.app.recursos.identity_sonido_dentro_explanation
import es.secureaudit.privchat.escritorio.app.recursos.identity_spread_explanation
import es.secureaudit.privchat.escritorio.app.recursos.identity_tor_bootstrapping
import es.secureaudit.privchat.escritorio.app.recursos.identity_tor_bootstrapping_explanation
import es.secureaudit.privchat.escritorio.app.recursos.identity_tor_failed
import es.secureaudit.privchat.escritorio.app.recursos.identity_tor_comprobando
import es.secureaudit.privchat.escritorio.app.recursos.identity_tor_online
import es.secureaudit.privchat.escritorio.app.recursos.identity_tor_stopped
import es.secureaudit.privchat.escritorio.app.recursos.identity_tor_stopped_explanation
import es.secureaudit.privchat.escritorio.app.recursos.identity_tor_unavailable
import es.secureaudit.privchat.escritorio.app.recursos.identity_tor_unavailable_explanation
import es.secureaudit.privchat.escritorio.app.recursos.perfil_foto_elegir
import es.secureaudit.privchat.escritorio.app.recursos.perfil_foto_no_vale
import es.secureaudit.privchat.escritorio.app.recursos.perfil_foto_quitar
import es.secureaudit.privchat.escritorio.app.recursos.perfil_foto_titulo
import es.secureaudit.privchat.escritorio.app.recursos.perfil_nombre_titulo
import es.secureaudit.privchat.escritorio.app.recursos.perfil_nombre_pie
import es.secureaudit.privchat.escritorio.app.recursos.perfil_nombre_guardar
import es.secureaudit.privchat.escritorio.app.recursos.share_text
import es.secureaudit.privchat.escritorio.app.recursos.web_privchat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import es.secureaudit.privchat.escritorio.CanalDeLaApp
import es.secureaudit.privchat.escritorio.canalDeLaApp
import es.secureaudit.privchat.escritorio.compilacionDeLaApp
import es.secureaudit.privchat.escritorio.sistemaDeLaApp
import es.secureaudit.privchat.escritorio.versionDeLaApp
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_version_linea
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_version_copiar
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_version_copiada
import es.secureaudit.privchat.escritorio.app.recursos.canal_msi
import es.secureaudit.privchat.escritorio.app.recursos.canal_microsoft_store
import es.secureaudit.privchat.escritorio.app.recursos.canal_deb
import es.secureaudit.privchat.escritorio.app.recursos.canal_appimage
import es.secureaudit.privchat.escritorio.app.recursos.canal_snap
import es.secureaudit.privchat.escritorio.app.recursos.canal_mac_directa
import es.secureaudit.privchat.escritorio.app.recursos.canal_mac_app_store
import es.secureaudit.privchat.escritorio.app.recursos.canal_app_store
import es.secureaudit.privchat.escritorio.app.recursos.canal_testflight
import es.secureaudit.privchat.escritorio.app.recursos.canal_sin_empaquetar
import es.secureaudit.privchat.escritorio.app.recursos.*
import androidx.compose.foundation.layout.ColumnScope

/*
 * Lo que le faltaba a Ajustes frente al de Android (19-09): «volver a pedir
 * el PIN», «borrar todo tras 10 PIN fallidos», la nota sobre las capturas,
 * la foto de perfil, los avisos (de quien es, el texto, el sonido dentro),
 * el estado de la red con su explicacion, el servicio en segundo plano
 * dicho tal cual, y el grupo «PrivChat» (compartir, donar, presentacion).
 * Cada pieza es una seccion que `DialogoAjustes` pone en su sitio; las que
 * solo tienen sentido con PIN o en el telefono lo comprueban ellas.
 */

/** El lado de la foto de perfil, el de Android (docs/diseno-foto-perfil.md). */
private const val LADO_FOTO_PERFIL = 256

/** Limite de intentos de PIN cuando el borrado por intentos esta encendido, como en Android. */
internal const val INTENTOS_MAXIMOS = 10

/** Lo que vive fuera del almacen porque hace falta antes de abrirlo: el contador y si se borra. */
internal object Intentos {
    private const val CLAVE_FALLIDOS = "pin_intentos_fallidos"
    private const val CLAVE_BORRAR = "pin_borrar_por_intentos"

    fun fallidos(): Int = AjustesEnClaro.leer(CLAVE_FALLIDOS)?.toIntOrNull() ?: 0
    fun restantes(): Int = (INTENTOS_MAXIMOS - fallidos()).coerceAtLeast(0)
    fun borrarPorIntentos(): Boolean = AjustesEnClaro.leer(CLAVE_BORRAR) == "1"
    fun setBorrarPorIntentos(si: Boolean) = AjustesEnClaro.escribir(CLAVE_BORRAR, if (si) "1" else "0")
    fun acierto() = AjustesEnClaro.escribir(CLAVE_FALLIDOS, "0")

    /** Registra un fallo; true si toca borrarlo todo. */
    fun fallo(): Boolean {
        val n = fallidos() + 1
        AjustesEnClaro.escribir(CLAVE_FALLIDOS, n.toString())
        return borrarPorIntentos() && n >= INTENTOS_MAXIMOS
    }
}

@Composable
internal fun Interruptor(titulo: String, activo: Boolean, enabled: Boolean = true, alCambiar: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(titulo, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = activo, enabled = enabled, onCheckedChange = alCambiar)
    }
}

@Composable
internal fun Explicacion(texto: String, error: Boolean = false) {
    Spacer(Modifier.height(4.dp))
    Text(
        texto,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * (Telefono, tras el PIN) Volver a pedir el PIN al volver del fondo, borrar
 * todo tras 10 fallos, y la tarjeta de las capturas, que en un iPhone sale
 * como en Android pero «No disponible» y apagada.
 */
@Composable
internal fun SeccionPrivacidadExtra(
    servicios: ServiciosEscritorio,
    pinActivo: Boolean,
    /** Lo del PIN de pánico, que vive en `Pin.kt`: va al final de la tarjeta de pánico, como en Android. */
    pinDePanico: @Composable ColumnScope.() -> Unit = {},
) {
    var bloqueoApp by remember { mutableStateOf(servicios.preferencias.bloqueoApp) }
    var borrarPorIntentos by remember { mutableStateOf(Intentos.borrarPorIntentos()) }
    // Activar una defensa es libre; apagarla exige el PIN, como en Android
    // (`MainActivity.kt`, onSetAppLock/onSetWipeOnFailed). Sin esto, quien
    // tenga el teléfono desbloqueado las desarmaba sin saber el PIN (O39).
    var pidiendoPin by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val txtApagarBloqueo = stringResource(Res.string.confirm_disable_app_lock)
    val txtApagarBorrado = stringResource(Res.string.confirm_disable_wipe)
    pidiendoPin?.let { (mensaje, accion) ->
        DialogoConfirmarPin(
            servicios,
            mensaje = mensaje,
            alConfirmado = { pidiendoPin = null; accion() },
            alCerrar = { pidiendoPin = null },
        )
    }

    // Las tarjetas «Bloqueo de la app», «Pánico» y «Capturas» de `AjustesSeguridad.kt`.
    Tarjeta {
        EtiquetaSeccion(stringResource(Res.string.identity_app_lock))
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (bloqueoApp && pinActivo) Res.string.enabled else Res.string.disabled),
                style = MaterialTheme.typography.bodyMedium,
                color = if (bloqueoApp && pinActivo) colorVerificado else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = bloqueoApp && pinActivo, enabled = pinActivo, onCheckedChange = { nuevo ->
                if (nuevo || !pinActivo) {
                    bloqueoApp = nuevo
                    servicios.preferencias.bloqueoApp = nuevo
                } else {
                    pidiendoPin = txtApagarBloqueo to { bloqueoApp = false; servicios.preferencias.bloqueoApp = false }
                }
            })
        }
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(
                when {
                    !pinActivo -> Res.string.identity_app_lock_needs_pin
                    bloqueoApp -> Res.string.identity_app_lock_on
                    else -> Res.string.identity_app_lock_off
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Salvedad(stringResource(Res.string.identity_app_lock_caveat))
        // «Bloquear al cabo de» (lote de endurecimiento, punto 3), como en Android:
        // solo con el bloqueo encendido; acortar es libre, alargar pide el PIN.
        if (bloqueoApp && pinActivo) {
            BloqueoAlCabo(servicios)
        }
    }

    if (pinActivo) {
        EspacioEntreTarjetas()
        Tarjeta {
            EtiquetaSeccion(stringResource(Res.string.identity_panic))
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (borrarPorIntentos) Res.string.enabled else Res.string.disabled),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (borrarPorIntentos) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = borrarPorIntentos, onCheckedChange = { nuevo ->
                    if (nuevo) {
                        borrarPorIntentos = true
                        Intentos.setBorrarPorIntentos(true)
                    } else {
                        pidiendoPin = txtApagarBorrado to { borrarPorIntentos = false; Intentos.setBorrarPorIntentos(false) }
                    }
                })
            }
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(if (borrarPorIntentos) Res.string.identity_panic_on else Res.string.identity_panic_off),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Siempre, como en Android: avisa antes de encenderlo, no después.
            Spacer(Modifier.height(6.dp))
            Salvedad(stringResource(Res.string.identity_panic_caveat), error = true)
            pinDePanico()
        }
    }

    EspacioEntreTarjetas()
    // El disfraz de calculadora de Android, en su sitio y apagado (regla del 13-11).
    TarjetaNoDisponible(stringResource(Res.string.disfraz_titulo))
    EspacioEntreTarjetas()
    // La tarjeta de Android, apagada: aquí no hay con qué impedir capturas (regla del 13-11).
    TarjetaNoDisponible(stringResource(Res.string.identity_screen_lock))
}

/*
 * Lo que esta plataforma no tiene se pinta como en Android —la misma tarjeta,
 * el mismo título, el mismo control— pero apagado, con «No disponible» y sin
 * poder elegirlo. Sin texto que explique el motivo (regla del usuario, 13-11).
 */

/** La fila de estado de una tarjeta de Android («Activado» + interruptor), en «No disponible». */
@Composable
internal fun EstadoNoDisponible() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(Res.string.no_disponible),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = false, enabled = false, onCheckedChange = null)
    }
}

/** Una tarjeta de Android con su rótulo y la fila de estado en «No disponible». */
@Composable
internal fun TarjetaNoDisponible(titulo: String) {
    Tarjeta {
        EtiquetaSeccion(titulo)
        Spacer(Modifier.height(6.dp))
        EstadoNoDisponible()
    }
}

/** Una fila «título + interruptor» ([Interruptor]) que aquí no existe: apagada y «No disponible» debajo. */
@Composable
internal fun InterruptorNoDisponible(titulo: String) {
    Interruptor(titulo, activo = false, enabled = false) {}
    Pista(stringResource(Res.string.no_disponible))
}

/** «Bloquear al cabo de», dentro de la tarjeta del bloqueo: acortar es libre, alargar pide el PIN. */
@Composable
private fun BloqueoAlCabo(servicios: ServiciosEscritorio) {
    run {
        var plazo by remember { mutableStateOf(servicios.preferencias.bloqueoAlCabo) }
        var pendiente by remember { mutableStateOf<Int?>(null) }
        Spacer(Modifier.height(10.dp))
        Text(stringResource(Res.string.app_lock_delay_title), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(2.dp))
        PlazosBloqueo(plazo) { nuevo ->
            if (nuevo <= plazo) {
                plazo = nuevo
                servicios.preferencias.bloqueoAlCabo = nuevo
            } else {
                pendiente = nuevo
            }
        }
        Salvedad(stringResource(Res.string.app_lock_delay_hint))
        pendiente?.let { nuevo ->
            DialogoConfirmarPin(
                servicios,
                mensaje = stringResource(Res.string.confirm_app_lock_delay),
                alConfirmado = {
                    plazo = nuevo
                    servicios.preferencias.bloqueoAlCabo = nuevo
                    pendiente = null
                },
                alCerrar = { pendiente = null },
            )
        }
    }
}

/** La foto de perfil (1.13.0): viaja a los contactos que saben recibirla; el nombre sigue siendo local. */
@Composable
internal fun SeccionFotoDePerfil(servicios: ServiciosEscritorio) {
    var version by remember { mutableStateOf(0) }
    val foto = remember(version) { runCatching { servicios.engine.miFoto() }.getOrNull() }
    var soloVerificados by remember { mutableStateOf(runCatching { servicios.engine.perfilSoloVerificados() }.getOrDefault(false)) }
    var noVale by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    val tituloAbrir = stringResource(Res.string.adjuntar_archivo)

    // La tarjeta «Foto de perfil» de `AjustesPrivacidad.kt`, con la foto y elegirla (en Android, en Mi identidad).
    Tarjeta {
        TituloTarjeta(stringResource(Res.string.perfil_foto_titulo))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(stringResource(Res.string.identity_me), servicios.engine.peerId, foto = foto, tamano = 48.dp)
            Spacer(Modifier.width(10.dp))
            TextButton(onClick = {
                Ficheros.abrir(tituloAbrir) { f ->
                    if (f == null) return@abrir
                    noVale = false
                    ambito.launch {
                        val limpia = withContext(Dispatchers.IO) {
                            runCatching { Imagenes.paraPerfil(f.leerBytes(), LADO_FOTO_PERFIL, PerfilPayload.MAX_FOTO_BYTES) }.getOrNull()
                        }
                        Ficheros.terminar(f)
                        if (limpia == null) {
                            noVale = true
                            return@launch
                        }
                        withContext(Dispatchers.IO) { runCatching { servicios.engine.ponerMiFoto(limpia.jpeg) } }
                        version++
                    }
                }
            }) { Text(stringResource(Res.string.perfil_foto_elegir)) }
            if (foto != null) {
                TextButton(onClick = {
                    ambito.launch {
                        withContext(Dispatchers.IO) { runCatching { servicios.engine.ponerMiFoto(null) } }
                        version++
                    }
                }) { Text(stringResource(Res.string.perfil_foto_quitar)) }
            }
        }
        if (noVale) Explicacion(stringResource(Res.string.perfil_foto_no_vale), error = true)
        Spacer(Modifier.height(6.dp))
        Interruptor(stringResource(Res.string.ajustes_perfil_solo_verificados), soloVerificados) { nuevo ->
            soloVerificados = nuevo
            ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.engine.setPerfilSoloVerificados(nuevo) } } }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(Res.string.ajustes_perfil_solo_verificados_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * El nombre visible (2.15, docs/diseno-grupos-200.md §7): viaja como la foto,
 * a quien sabe leerlo, y en el otro lado se pinta con «~» delante. Vacio, no
 * viaja nada.
 */
@Composable
internal fun SeccionNombreVisible(servicios: ServiciosEscritorio) {
    var guardado by remember { mutableStateOf(runCatching { servicios.engine.miNombre() }.getOrNull().orEmpty()) }
    var nombre by remember { mutableStateOf(guardado) }
    val ambito = rememberCoroutineScope()
    Tarjeta {
        TituloTarjeta(stringResource(Res.string.perfil_nombre_titulo))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = nombre,
                onValueChange = { if (it.encodeToByteArray().size <= 48) nombre = it },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            TextButton(
                enabled = nombre.trim() != guardado,
                onClick = {
                    val nuevo = nombre.trim()
                    ambito.launch {
                        withContext(Dispatchers.IO) { runCatching { servicios.engine.ponerMiNombre(nuevo) } }
                        guardado = nuevo
                    }
                },
            ) { Text(stringResource(Res.string.perfil_nombre_guardar)) }
        }
        Explicacion(stringResource(Res.string.perfil_nombre_pie))
    }
}

/** Los avisos: de quien es, el texto, y el sonido dentro de la app. Lo leen [Avisos] en cada aviso. */
@Composable
internal fun SeccionNotificaciones(servicios: ServiciosEscritorio) {
    var remitente by remember { mutableStateOf(servicios.preferencias.avisosRemitente) }
    var texto by remember { mutableStateOf(servicios.preferencias.avisosTexto) }
    var sonido by remember { mutableStateOf(servicios.preferencias.sonidoDentro) }

    // La tarjeta de `AjustesAvisos.kt`: sin rótulo (el grupo ya se llama «Avisos»), explicación, tres filas.
    Tarjeta {
        Text(
            stringResource(Res.string.identity_notif_explanation),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Interruptor(stringResource(Res.string.identity_notif_sender), remitente) { remitente = it; servicios.preferencias.avisosRemitente = it }
        Pista(stringResource(if (remitente) Res.string.identity_notif_sender_on else Res.string.identity_notif_sender_off))
        Spacer(Modifier.height(10.dp))
        Interruptor(stringResource(Res.string.identity_notif_text), texto) { texto = it; servicios.preferencias.avisosTexto = it }
        Pista(stringResource(if (texto) Res.string.identity_notif_text_on else Res.string.identity_notif_text_off))
        Spacer(Modifier.height(10.dp))
        Interruptor(stringResource(Res.string.identity_sonido_dentro), sonido) { sonido = it; servicios.preferencias.sonidoDentro = it }
        Pista(stringResource(Res.string.identity_sonido_dentro_explanation))
        // La salvedad, siempre, como Android (`identity_notif_caveat`); cada
        // sistema con la suya, porque quien pinta el aviso no es el mismo.
        Spacer(Modifier.height(8.dp))
        Salvedad(stringResource(if (enTelefono) Res.string.identity_notif_caveat_telefono else Res.string.identity_notif_caveat_pc))
    }
}

/** El grupo «PrivChat»: compartir, donar y ver la presentacion. Valorar llegara con la tienda. */
@Composable
internal fun SeccionPrivChat(alDonar: () -> Unit, alVerPresentacion: () -> Unit) {
    var licencias by remember { mutableStateOf(false) }
    val texto = stringResource(Res.string.share_text)
    val web = stringResource(Res.string.web_privchat)
    // La tarjeta de `AjustesPrivChat.kt` («Valorar» llegará con la tienda).
    Tarjeta {
        Pista(stringResource(Res.string.identity_spread_explanation))
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = { compartirTexto("$texto\n\n$web") }) { Text(stringResource(Res.string.identity_share)) }
        if (donarDisponible) TextButton(onClick = alDonar) { Text(stringResource(Res.string.identity_donate)) }
        TextButton(onClick = alVerPresentacion) { Text(stringResource(Res.string.ajustes_ver_presentacion)) }
        // O9: las licencias de lo que PrivChat lleva de otros (herramientas/licencias/).
        TextButton(onClick = { licencias = true }) { Text(stringResource(Res.string.ajustes_licencias)) }
        Spacer(Modifier.height(6.dp))
        Salvedad(stringResource(Res.string.acerca_mundo))
        Spacer(Modifier.height(10.dp))
        LineaVersion()
    }
    if (licencias) PantallaLicencias { licencias = false }
}

/**
 * «Licencias de terceros» (O9 de docs/diseno-apariencia.md): el fichero que
 * compone `herramientas/licencias/componer.py`, entero. Son unas 30 000
 * líneas, así que va línea a línea en una lista perezosa y se lee fuera del
 * hilo que pinta. Pantalla entera, en el PC y en el iPhone.
 */
@OptIn(ExperimentalResourceApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun PantallaLicencias(alCerrar: () -> Unit) {
    var lineas by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(Unit) {
        lineas = withContext(Dispatchers.Default) {
            runCatching { Res.readBytes("files/licencias-de-terceros.txt").decodeToString().lines() }.getOrDefault(emptyList())
        }
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = alCerrar,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false),
    ) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.safeDrawing)) {
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = alCerrar) { IconoPc(Res.drawable.ic_atras, stringResource(Res.string.cancel)) }
                    Text(stringResource(Res.string.ajustes_licencias), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                }
                val l = lineas
                if (l == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        items(l.size) { i ->
                            Text(l[i], style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}

/**
 * «Versión 1.14.2 · Microsoft Store» en el PC, «Versión 1.0.0 (32) · App Store»
 * en el iPhone (docs/implementacion.md §4.126). Al tocarla se copia con el
 * sistema para pegarla al pedir ayuda; nada que identifique a nadie.
 */
@Composable
private fun LineaVersion() {
    val portapapeles = LocalClipboardManager.current
    val canal = stringResource(
        when (canalDeLaApp()) {
            CanalDeLaApp.MSI -> Res.string.canal_msi
            CanalDeLaApp.MICROSOFT_STORE -> Res.string.canal_microsoft_store
            CanalDeLaApp.DEB -> Res.string.canal_deb
            CanalDeLaApp.APPIMAGE -> Res.string.canal_appimage
            CanalDeLaApp.SNAP -> Res.string.canal_snap
            CanalDeLaApp.MAC_DIRECTA -> Res.string.canal_mac_directa
            CanalDeLaApp.MAC_APP_STORE -> Res.string.canal_mac_app_store
            CanalDeLaApp.APP_STORE -> Res.string.canal_app_store
            CanalDeLaApp.TESTFLIGHT -> Res.string.canal_testflight
            CanalDeLaApp.SIN_EMPAQUETAR -> Res.string.canal_sin_empaquetar
        },
    )
    val version = versionDeLaApp() + (compilacionDeLaApp()?.let { " ($it)" } ?: "")
    val linea = stringResource(Res.string.ajustes_version_linea, version, canal)
    var copiada by remember { mutableStateOf(false) }
    TextButton(onClick = {
        portapapeles.setText(AnnotatedString("PrivChat $version · $canal · ${sistemaDeLaApp()}"))
        copiada = true
    }) { Text(linea, fontFamily = FontFamily.Monospace) }
    Salvedad(stringResource(if (copiada) Res.string.ajustes_version_copiada else Res.string.ajustes_version_copiar))
}

/**
 * El titulo y el texto de un aviso segun las preferencias: con «de quien es»
 * apagado el titulo es el de la app; con «el texto» apagado se dice solo
 * «mensaje nuevo». Lo usan los [Avisos] de cada plataforma.
 */
internal fun textoDeAviso(
    servicios: ServiciosEscritorio,
    textos: TextosAviso,
    chatId: String?,
    cuerpo: String?,
    porDefecto: String,
): Pair<String, String> {
    val prefs = servicios.preferencias
    // Mientras comparto pantalla (bloque 6), los avisos de PrivChat van sin nombre y sin texto: saldrían en lo que se
    // enseña. Los de las demás apps no son nuestros: eso lo dice el aviso de antes de compartir.
    if ((servicios.salas.estado as? es.secureaudit.privchat.llamada.EstadoSala.Activa)?.pantalla == true) return textos.titulo to porDefecto
    val estado = servicios.engine.state.value
    val nombre = chatId?.let { id -> estado.contact(id)?.name ?: estado.grupo(id)?.nombre }
    val titulo = if (prefs.avisosRemitente && !nombre.isNullOrBlank()) nombre else textos.titulo
    val texto = if (prefs.avisosTexto && !cuerpo.isNullOrBlank()) cuerpo else porDefecto
    return titulo to texto
}

/** Las cuatro opciones de «Bloquear al cabo de» (Preferencias.PLAZOS_BLOQUEO), como chips. */
@Composable
private fun PlazosBloqueo(actual: Int, alElegir: (Int) -> Unit) {
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (plazo in Preferencias.PLAZOS_BLOQUEO) {
            androidx.compose.material3.FilterChip(
                selected = plazo == actual,
                onClick = { if (plazo != actual) alElegir(plazo) },
                label = {
                    Text(
                        stringResource(
                            when (plazo) {
                                0 -> Res.string.app_lock_delay_instant
                                30 -> Res.string.app_lock_delay_30s
                                60 -> Res.string.app_lock_delay_1m
                                else -> Res.string.app_lock_delay_5m
                            },
                        ),
                    )
                },
            )
        }
    }
}

/**
 * «Confirma con tu PIN» antes de rebajar una proteccion (decision 26 de
 * Android, `ConfirmarConPinDialog`): aqui, alargar el plazo del bloqueo.
 * Comprueba el PIN contra la sesion abierta (Argon2id, medio segundo, en IO).
 */
@Composable
internal fun DialogoConfirmarPin(servicios: ServiciosEscritorio, mensaje: String, alConfirmado: () -> Unit, alCerrar: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var trabajando by remember { mutableStateOf(false) }
    var incorrecto by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    androidx.compose.material3.AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!trabajando) alCerrar() },
        title = { Text(stringResource(Res.string.confirm_pin_title)) },
        text = {
            Column {
                Text(mensaje, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                CampoPin(pin, stringResource(Res.string.pin_current), { pin = it; incorrecto = false }, enabled = !trabajando)
                if (incorrecto) {
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(Res.string.pin_wrong), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !trabajando && pin.isNotEmpty(), onClick = {
                trabajando = true
                val tecleado = pin
                ambito.launch {
                    val ok = withContext(Dispatchers.IO) { runCatching { servicios.comprobarPin(tecleado) }.getOrDefault(false) }
                    trabajando = false
                    if (ok) alConfirmado() else incorrecto = true
                }
            }) { Text(stringResource(Res.string.confirm_pin_ok)) }
        },
        dismissButton = { TextButton(enabled = !trabajando, onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}
