package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.escritorio.ActualizacionLive
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.VersionNuevaPc
import es.secureaudit.privchat.escritorio.liveReiniciar
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.live_nueva
import es.secureaudit.privchat.escritorio.app.recursos.live_descargar
import es.secureaudit.privchat.escritorio.app.recursos.live_seguir
import es.secureaudit.privchat.escritorio.app.recursos.live_pausar
import es.secureaudit.privchat.escritorio.app.recursos.live_descartar
import es.secureaudit.privchat.escritorio.app.recursos.live_reintentar
import es.secureaudit.privchat.escritorio.app.recursos.live_bajando
import es.secureaudit.privchat.escritorio.app.recursos.live_esperando
import es.secureaudit.privchat.escritorio.app.recursos.live_en_pausa
import es.secureaudit.privchat.escritorio.app.recursos.live_comprobando
import es.secureaudit.privchat.escritorio.app.recursos.live_lista
import es.secureaudit.privchat.escritorio.app.recursos.live_lista_titulo
import es.secureaudit.privchat.escritorio.app.recursos.live_reiniciar
import es.secureaudit.privchat.escritorio.app.recursos.live_luego
import es.secureaudit.privchat.escritorio.app.recursos.live_fallo_red
import es.secureaudit.privchat.escritorio.app.recursos.live_fallo_cuadra
import es.secureaudit.privchat.escritorio.app.recursos.live_fallo_sitio
import es.secureaudit.privchat.escritorio.app.recursos.version_nueva_ajuste
import es.secureaudit.privchat.escritorio.app.recursos.version_nueva_ajuste_hint
import es.secureaudit.privchat.escritorio.app.recursos.version_nueva_ocultar
import es.secureaudit.privchat.escritorio.app.recursos.version_nueva_tarjeta
import es.secureaudit.privchat.escritorio.app.recursos.version_nueva_url
import es.secureaudit.privchat.escritorio.app.recursos.version_nueva_ver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * Dispara la comprobación de versión nueva de las descargas directas (O2;
 * [VersionNuevaPc]) cuando Tor se publica, como `ComprobadorVersionNueva` de
 * Android: antes no hay circuito y la petición nunca va por la red directa.
 */
@Composable
internal fun ComprobadorVersionNuevaPc(servicios: ServiciosEscritorio, tor: TorStatus) {
    // Lo que ya se sabía (de ayer, por ejemplo) se enseña sin esperar a Tor.
    // En PrivChat Live manda la versión de la imagen, y se descarga desde dentro.
    val live = servicios.actualizacionLive
    if (live != null) {
        LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { live.refrescar() } } }
        LaunchedEffect(tor is TorStatus.Online) {
            if (tor is TorStatus.Online) withContext(Dispatchers.IO) { runCatching { live.comprobarSiToca() } }
        }
        return
    }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { VersionNuevaPc.refrescar(servicios.ajustes) } } }
    LaunchedEffect(tor is TorStatus.Online) {
        if (tor is TorStatus.Online) {
            withContext(Dispatchers.IO) { runCatching { VersionNuevaPc.comprobarSiToca(servicios.ajustes, servicios.tor) } }
        }
    }
}

/**
 * La tarjeta de la versión nueva en PrivChat Live (docs/diseno-privchat-live.md
 * §10.5): en vez de mandar a una web que allí no se puede abrir, la descarga
 * por Tor al volumen cifrado. Instalarla es cosa de la bienvenida, al reiniciar.
 */
@Composable
internal fun TarjetaActualizacionLive(live: ActualizacionLive, estado: ActualizacionLive.Estado) {
    val mb = 1024L * 1024
    // Al terminar la descarga en esta sesión se dice con un cuadro: para seguir hay que reiniciar.
    // Si ya estaba descargada al abrir la app, basta la tarjeta, que lleva el mismo botón.
    var antes by remember { mutableStateOf<ActualizacionLive.Estado?>(null) }
    var avisar by remember { mutableStateOf(false) }
    LaunchedEffect(estado) {
        if (estado is ActualizacionLive.Estado.Lista && (antes is ActualizacionLive.Estado.Comprobando || antes is ActualizacionLive.Estado.Bajando)) avisar = true
        antes = estado
    }
    if (avisar && estado is ActualizacionLive.Estado.Lista) {
        AlertDialog(
            onDismissRequest = { avisar = false },
            title = { Text(stringResource(Res.string.live_lista_titulo)) },
            text = { Text(stringResource(Res.string.live_lista, estado.version)) },
            confirmButton = { TextButton(onClick = { avisar = false; liveReiniciar() }) { Text(stringResource(Res.string.live_reiniciar)) } },
            dismissButton = { TextButton(onClick = { avisar = false }) { Text(stringResource(Res.string.live_luego)) } },
        )
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            val texto = when (estado) {
                is ActualizacionLive.Estado.Disponible -> when {
                    // Sin volumen no hay dónde guardarla: el aviso de siempre.
                    !estado.descargable -> stringResource(Res.string.version_nueva_tarjeta, estado.version)
                    estado.hechos > 0 -> stringResource(Res.string.live_en_pausa, estado.version, (estado.hechos / mb).toInt(), (estado.total / mb).toInt())
                    else -> stringResource(Res.string.live_nueva, estado.version)
                }
                is ActualizacionLive.Estado.Bajando -> stringResource(
                    if (estado.esperando) Res.string.live_esperando else Res.string.live_bajando,
                    estado.version, (estado.hechos / mb).toInt(), (estado.total / mb).toInt(),
                )
                is ActualizacionLive.Estado.Comprobando -> stringResource(Res.string.live_comprobando, estado.version)
                is ActualizacionLive.Estado.Lista -> stringResource(Res.string.live_lista, estado.version)
                is ActualizacionLive.Estado.Fallo -> when (estado.motivo) {
                    ActualizacionLive.Motivo.RED -> stringResource(Res.string.live_fallo_red, estado.version)
                    ActualizacionLive.Motivo.NO_CUADRA -> stringResource(Res.string.live_fallo_cuadra, estado.version)
                    ActualizacionLive.Motivo.SIN_ESPACIO -> stringResource(Res.string.live_fallo_sitio, estado.version, estado.faltanMb.toInt())
                }
                ActualizacionLive.Estado.Nada -> ""
            }
            Text(texto, style = MaterialTheme.typography.bodyMedium)
            when (estado) {
                is ActualizacionLive.Estado.Bajando -> LinearProgressIndicator(
                    progress = { if (estado.total > 0) (estado.hechos.toFloat() / estado.total).coerceIn(0f, 1f) else 0f },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
                is ActualizacionLive.Estado.Comprobando -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
                else -> {}
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                when (estado) {
                    is ActualizacionLive.Estado.Disponible -> {
                        if (estado.hechos > 0) {
                            TextButton(onClick = { live.descartar() }) { Text(stringResource(Res.string.live_descartar)) }
                        } else {
                            TextButton(onClick = { live.ocultar() }) { Text(stringResource(Res.string.version_nueva_ocultar)) }
                        }
                        if (estado.descargable) {
                            TextButton(onClick = { live.descargar() }) {
                                Text(stringResource(if (estado.hechos > 0) Res.string.live_seguir else Res.string.live_descargar))
                            }
                        }
                    }
                    is ActualizacionLive.Estado.Bajando -> TextButton(onClick = { live.pausar() }) { Text(stringResource(Res.string.live_pausar)) }
                    is ActualizacionLive.Estado.Lista -> {
                        TextButton(onClick = { live.descartar() }) { Text(stringResource(Res.string.live_descartar)) }
                        TextButton(onClick = { liveReiniciar() }) { Text(stringResource(Res.string.live_reiniciar)) }
                    }
                    is ActualizacionLive.Estado.Fallo -> {
                        TextButton(onClick = { live.descartar() }) { Text(stringResource(Res.string.live_descartar)) }
                        TextButton(onClick = { live.descargar() }) { Text(stringResource(Res.string.live_reintentar)) }
                    }
                    else -> {}
                }
            }
        }
    }
}

/** La tarjeta de la lista de chats, la de `TarjetaVersionNueva` de Android (ContactsScreen.kt). */
@Composable
internal fun TarjetaVersionNuevaPc(servicios: ServiciosEscritorio, version: String) {
    var abriendo by remember { mutableStateOf(false) }
    val url = stringResource(Res.string.version_nueva_url)
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(stringResource(Res.string.version_nueva_tarjeta, version), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { runCatching { VersionNuevaPc.ocultar(servicios.ajustes) } }) {
                    Text(stringResource(Res.string.version_nueva_ocultar))
                }
                TextButton(onClick = { abriendo = true }) { Text(stringResource(Res.string.version_nueva_ver)) }
            }
        }
    }
    // Como en Android, la página de descargas pasa por el aviso de enlace.
    if (abriendo) AvisoEnlacePc(url) { abriendo = false }
}

/** La tarjeta de Ajustes → Privacidad, la de `AjustesPrivacidad.kt`: solo en una descarga directa. */
@Composable
internal fun SeccionVersionNueva(servicios: ServiciosEscritorio) {
    if (!remember { VersionNuevaPc.disponible() }) return
    var avisar by remember { mutableStateOf(runCatching { VersionNuevaPc.avisar(servicios.ajustes) }.getOrDefault(true)) }
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.version_nueva_ajuste), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = avisar, onCheckedChange = { nuevo ->
                avisar = nuevo
                // Apagarlo retira la tarjeta en el acto; encenderlo la devuelve si había algo.
                runCatching { VersionNuevaPc.setAvisar(servicios.ajustes, nuevo) }
            })
        }
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(Res.string.version_nueva_ajuste_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
