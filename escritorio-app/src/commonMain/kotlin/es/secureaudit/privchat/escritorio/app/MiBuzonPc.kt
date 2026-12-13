package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.protocol.Invitation
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.buzon_como
import es.secureaudit.privchat.escritorio.app.recursos.buzon_como_titulo
import es.secureaudit.privchat.escritorio.app.recursos.buzon_desemparejar
import es.secureaudit.privchat.escritorio.app.recursos.buzon_descartados
import es.secureaudit.privchat.escritorio.app.recursos.buzon_emparejar
import es.secureaudit.privchat.escritorio.app.recursos.buzon_en_casa
import es.secureaudit.privchat.escritorio.app.recursos.buzon_entendido
import es.secureaudit.privchat.escritorio.app.recursos.buzon_espacio_auto
import es.secureaudit.privchat.escritorio.app.recursos.buzon_espacio_texto
import es.secureaudit.privchat.escritorio.app.recursos.buzon_espacio_titulo
import es.secureaudit.privchat.escritorio.app.recursos.buzon_estado_titulo
import es.secureaudit.privchat.escritorio.app.recursos.buzon_fuera
import es.secureaudit.privchat.escritorio.app.recursos.buzon_internet_texto
import es.secureaudit.privchat.escritorio.app.recursos.buzon_internet_titulo
import es.secureaudit.privchat.escritorio.app.recursos.buzon_invitacion_mala
import es.secureaudit.privchat.escritorio.app.recursos.buzon_pegar
import es.secureaudit.privchat.escritorio.app.recursos.buzon_que_es
import es.secureaudit.privchat.escritorio.app.recursos.buzon_quien
import es.secureaudit.privchat.escritorio.app.recursos.buzon_quien_titulo
import es.secureaudit.privchat.escritorio.app.recursos.buzon_sincronizar
import es.secureaudit.privchat.escritorio.app.recursos.buzon_titulo
import es.secureaudit.privchat.escritorio.app.recursos.buzon_ultima
import es.secureaudit.privchat.escritorio.app.recursos.ic_paquete
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * «Mi Buzón» del escritorio y del iPhone (docs/diseno-buzon.md), con la forma
 * de `MiBuzonPantalla.kt` de Android (O37/O56 de docs/diseno-apariencia.md):
 * emparejar el Buzón de casa pegando su invitación, ver si está al alcance y
 * cuándo se sincronizó, elegir quién puede dejar mensajes y desemparejarlo.
 * Pantalla entera en el iPhone y ventana en el PC ([PantallaPropia]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PantallaMiBuzon(servicios: ServiciosEscritorio, alCerrar: () -> Unit) {
    val scope = rememberCoroutineScope()
    val cliente = servicios.buzon
    val chat by servicios.engine.state.collectAsState()
    val estadoCerca by servicios.cerca.estado.collectAsState()
    var buzonPeer by remember { mutableStateOf(cliente.buzon()) }
    var texto by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var tic by remember { mutableIntStateOf(0) }
    // Lo que no avisa solo (la última sincronización): cada dos segundos con la pantalla abierta.
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_000)
            tic++
        }
    }
    val direccion = buzonPeer?.let { p -> chat.contacts.firstOrNull { it.peerId == p }?.address }
    val enCasa = direccion != null && direccion in estadoCerca.enlaces

    PantallaPropia(
        icono = Res.drawable.ic_paquete,
        titulo = stringResource(Res.string.buzon_titulo),
        resumen = stringResource(Res.string.buzon_que_es),
        alCerrar = alCerrar,
        activo = enCasa,
        pie = {
            if (buzonPeer == null) {
                Button(
                    onClick = {
                        scope.launch {
                            val peer = withContext(Dispatchers.IO) { emparejarMiBuzon(servicios, texto.trim()) }
                            if (peer == null) error = true else buzonPeer = peer
                        }
                    },
                    enabled = texto.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(Res.string.buzon_emparejar)) }
            } else {
                OutlinedButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            cliente.desemparejar()
                            buzonPeer = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(Res.string.buzon_desemparejar)) }
            }
        },
    ) {
        if (buzonPeer == null) {
            // ---- Sin Buzón: cómo se monta y emparejar ----
            TarjetaPropia(stringResource(Res.string.buzon_como_titulo)) {
                Text(stringResource(Res.string.buzon_como), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it; error = false },
                label = { Text(stringResource(Res.string.buzon_pegar)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
            )
            if (error) {
                Text(stringResource(Res.string.buzon_invitacion_mala), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        } else {
            // ---- Emparejado ----
            // 2.21.0: lo que el Buzón descartó por falta de espacio (docs/diseno-purga-buzon-y-reintentos-malla.md §1.5).
            var descartados by remember(tic / 5) { mutableStateOf(cliente.descartados()) }
            descartados?.let { (n, m, _) ->
                TarjetaPropia(stringResource(Res.string.buzon_espacio_titulo)) {
                    Text(
                        stringResource(Res.string.buzon_descartados, n, m),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = {
                        descartados = null
                        scope.launch(Dispatchers.IO) { cliente.descartadosVistos() }
                    }) { Text(stringResource(Res.string.buzon_entendido)) }
                }
                Spacer(Modifier.height(12.dp))
            }
            TarjetaPropia(stringResource(Res.string.buzon_estado_titulo)) {
                Text(
                    stringResource(if (enCasa) Res.string.buzon_en_casa else Res.string.buzon_fuera),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enCasa) colorVerificado else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Leer el tic hace que esto se recomponga: ultimaSincronizacion no avisa.
                val ultima = cliente.ultimaSincronizacion + tic * 0L
                if (ultima > 0) {
                    Text(
                        stringResource(Res.string.buzon_ultima, horaCorta(ultima / 1000.0), cliente.recogidos),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (enCasa) {
                    TextButton(onClick = { scope.launch(Dispatchers.IO) { cliente.sincronizar() } }) {
                        Text(stringResource(Res.string.buzon_sincronizar))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            TarjetaPropia(stringResource(Res.string.buzon_internet_titulo)) {
                var internet by remember { mutableStateOf(cliente.internet()) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(Res.string.buzon_internet_texto),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = internet, onCheckedChange = { v ->
                        internet = v
                        scope.launch(Dispatchers.IO) { cliente.setInternet(v) }
                    })
                }
            }
            Spacer(Modifier.height(12.dp))
            TarjetaPropia(stringResource(Res.string.buzon_espacio_titulo)) {
                Text(
                    stringResource(Res.string.buzon_espacio_texto),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                var tope by remember { mutableStateOf(cliente.tope()) }
                val opciones = listOf(0L, 500L, 1024L, 2048L, 5120L, 10240L)
                // FlowRow y no Row: en el iPhone seis fichas no caben en una fila.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (mb in opciones) {
                        val bytes = mb * 1024 * 1024
                        val etiqueta = when {
                            mb == 0L -> stringResource(Res.string.buzon_espacio_auto)
                            mb < 1024 -> "$mb MB"
                            else -> "${mb / 1024} GB"
                        }
                        FilterChip(
                            selected = tope == bytes,
                            onClick = {
                                tope = bytes
                                scope.launch(Dispatchers.IO) { cliente.setTope(bytes) }
                            },
                            label = { Text(etiqueta) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            TarjetaPropia(stringResource(Res.string.buzon_quien_titulo)) {
                Text(
                    stringResource(Res.string.buzon_quien),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                val contactos = chat.contacts.filter { it.peerId != buzonPeer && !it.esPropio && !it.caducado }
                for (c in contactos) {
                    var si by remember(c.peerId, tic / 5) { mutableStateOf(cliente.permitido(c.peerId)) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = si, onCheckedChange = { v ->
                            si = v
                            scope.launch(Dispatchers.IO) { cliente.setPermitido(c.peerId, v) }
                        })
                    }
                }
            }
        }
    }
}

/**
 * Añade el Buzón como contacto con su invitación, lo marca como mío y manda
 * el primer sobre (con el apretón de sesión) por donde se pueda: por Tor, o
 * por el enlace de la invitación si estamos en su misma wifi sin internet
 * (docs/diseno-sin-internet.md §6.4). El tick repite hasta que el Buzón conteste.
 */
private fun emparejarMiBuzon(servicios: ServiciosEscritorio, t: String): String? = runCatching {
    val cliente = servicios.buzon
    // Nuevo, o el mismo Buzón que se desemparejó (fallo 89): se reutiliza.
    val (p, nuevo) = cliente.contactoDelBuzon(t)
    if (nuevo) {
        val inviteId = Invitation.decode(t).inviteId
        servicios.engine.state.value.contacts.firstOrNull { it.peerId == p }?.address?.let { dir ->
            servicios.cerca.buscarInvitacion(inviteId, dir, es.secureaudit.p2pmsg.comun.ahoraMs() + 10 * 60_000L)
        }
    }
    cliente.emparejar(p)
    servicios.engine.sendDummy(p, porEnlace = true)
    p
}.getOrNull()
