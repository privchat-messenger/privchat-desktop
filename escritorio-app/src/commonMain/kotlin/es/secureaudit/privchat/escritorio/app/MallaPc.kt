package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.GestorMalla
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ic_bluetooth
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_bt_dar_permiso
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_bt_encender
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_bt_no
import es.secureaudit.privchat.escritorio.app.recursos.malla_permiso_bt
import es.secureaudit.privchat.escritorio.app.recursos.ic_red
import es.secureaudit.privchat.escritorio.app.recursos.malla_fallo_caida
import es.secureaudit.privchat.escritorio.app.recursos.malla_fallo_no_abre
import es.secureaudit.privchat.escritorio.app.recursos.malla_fallo_no_contesta
import es.secureaudit.privchat.escritorio.app.recursos.malla_aire
import es.secureaudit.privchat.escritorio.app.recursos.malla_bateria
import es.secureaudit.privchat.escritorio.app.recursos.malla_buscando
import es.secureaudit.privchat.escritorio.app.recursos.malla_buscar
import es.secureaudit.privchat.escritorio.app.recursos.malla_buscar_puertos
import es.secureaudit.privchat.escritorio.app.recursos.malla_cambio_enviado
import es.secureaudit.privchat.escritorio.app.recursos.malla_cambio_fallo
import es.secureaudit.privchat.escritorio.app.recursos.malla_conectado
import es.secureaudit.privchat.escritorio.app.recursos.malla_conectando
import es.secureaudit.privchat.escritorio.app.recursos.malla_conectar
import es.secureaudit.privchat.escritorio.app.recursos.malla_desconectado
import es.secureaudit.privchat.escritorio.app.recursos.malla_direccion
import es.secureaudit.privchat.escritorio.app.recursos.malla_direccion_ayuda
import es.secureaudit.privchat.escritorio.app.recursos.malla_enchufado
import es.secureaudit.privchat.escritorio.app.recursos.malla_firmware
import es.secureaudit.privchat.escritorio.app.recursos.malla_licenciado
import es.secureaudit.privchat.escritorio.app.recursos.malla_ninguno
import es.secureaudit.privchat.escritorio.app.recursos.malla_nodo_titulo
import es.secureaudit.privchat.escritorio.app.recursos.malla_nombre
import es.secureaudit.privchat.escritorio.app.recursos.malla_nombre_neutro
import es.secureaudit.privchat.escritorio.app.recursos.malla_olvidar
import es.secureaudit.privchat.escritorio.app.recursos.malla_contactos_titulo
import es.secureaudit.privchat.escritorio.app.recursos.malla_contactos_texto
import es.secureaudit.privchat.escritorio.app.recursos.malla_contactos_ninguno
import es.secureaudit.privchat.escritorio.app.recursos.malla_propias_titulo
import es.secureaudit.privchat.escritorio.app.recursos.malla_propias_texto
import es.secureaudit.privchat.escritorio.app.recursos.malla_propias_ninguna
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_aparte_canal
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_privada_canal
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_sin_contactos
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_la_usa
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_sin_noticias
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_sin_respuesta
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_por_todos
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_copiar
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_copiado
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_quitar
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_nodo_pendiente
import es.secureaudit.privchat.escritorio.app.recursos.malla_pin_nota
import es.secureaudit.privchat.escritorio.app.recursos.malla_posicion_apagar
import es.secureaudit.privchat.escritorio.app.recursos.malla_posicion_aviso
import es.secureaudit.privchat.escritorio.app.recursos.malla_puertos_ninguno
import es.secureaudit.privchat.escritorio.app.recursos.malla_que_es
import es.secureaudit.privchat.escritorio.app.recursos.malla_que_ve
import es.secureaudit.privchat.escritorio.app.recursos.malla_region
import es.secureaudit.privchat.escritorio.app.recursos.malla_region_aviso
import es.secureaudit.privchat.escritorio.app.recursos.malla_region_elegir
import es.secureaudit.privchat.escritorio.app.recursos.malla_region_enviada
import es.secureaudit.privchat.escritorio.app.recursos.malla_region_proponer
import es.secureaudit.privchat.escritorio.app.recursos.malla_region_sin_poner
import es.secureaudit.privchat.escritorio.app.recursos.malla_sin_nodo
import es.secureaudit.privchat.escritorio.app.recursos.malla_titulo
import es.secureaudit.privchat.escritorio.app.recursos.malla_ultimo_oido
import es.secureaudit.privchat.escritorio.app.recursos.malla_usar
import es.secureaudit.privchat.escritorio.app.recursos.malla_usar_texto
import es.secureaudit.privchat.escritorio.mallaPorBluetooth
import es.secureaudit.privchat.malla.ClienteMeshCore
import es.secureaudit.privchat.malla.MallasPropias
import es.secureaudit.privchat.escritorio.app.recursos.malla_meshcore_nodo
import es.secureaudit.privchat.escritorio.app.recursos.malla_meshcore_radio
import es.secureaudit.privchat.escritorio.app.recursos.malla_meshcore_texto
import es.secureaudit.privchat.escritorio.app.recursos.malla_ultimo_oido_meshcore
import es.secureaudit.privchat.malla.Meshtastic
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible
import es.secureaudit.privchat.escritorio.enPrivChatLive

/**
 * «Malla (radio LoRa)» en el escritorio y el iPhone (docs/diseno-meshtastic.md
 * §7, §8, §11): la misma pantalla que `MallaPantalla.kt` de Android (O57, O37
 * de docs/diseno-apariencia.md). Encima de [PantallaPropia]: el icono de la
 * red en su círculo (más lleno con el nodo listo), y las cuatro tarjetas de
 * Android en su orden: el interruptor, el nodo (un puerto USB o `host:4403`
 * en el PC, un nodo Bluetooth en el iPhone), con quién y las mallas propias.
 */
@Composable
internal fun PantallaMalla(servicios: ServiciosEscritorio, alCerrar: () -> Unit) {
    val estado by servicios.malla.estado.collectAsState()
    PantallaPropia(
        Res.drawable.ic_red,
        stringResource(Res.string.malla_titulo),
        stringResource(Res.string.malla_que_es),
        alCerrar,
        activo = estado.conexion == GestorMalla.Conexion.LISTO,
    ) {
        ContenidoMalla(servicios)
    }
}

/** Las cuatro tarjetas de [PantallaMalla], sin la cabecera (también para las pruebas de captura). */
@Composable
internal fun ContenidoMalla(servicios: ServiciosEscritorio) {
    val malla = servicios.malla
    val estado by malla.estado.collectAsState()
    var direccion by remember { mutableStateOf(estado.nodo ?: "") }
    var buscado by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<StringResource?>(null) }
    var tic by remember { mutableIntStateOf(0) }

    // Con la pantalla abierta se mantiene la conexión con el nodo aunque el interruptor esté apagado.
    DisposableEffect(Unit) {
        malla.pantallaAbierta = true
        malla.mantenimiento()
        onDispose {
            malla.pantallaAbierta = false
            if (!malla.estado.value.encendido) malla.desconectar()
        }
    }
    // Lo que no avisa solo (el aire usado, la batería): cada dos segundos.
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_000)
            tic++
        }
    }
    val listo = estado.conexion == GestorMalla.Conexion.LISTO

    // ---- El interruptor (decisión 2) ----
    TarjetaPropia(null) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.malla_usar), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(Res.string.malla_usar_texto), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = estado.encendido, onCheckedChange = { malla.encender(it) })
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(Res.string.malla_que_ve), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(12.dp))

    // ---- El nodo (§8) ----
    // Como Android, antes que nada «Dar permiso» y «Bluetooth apagado» (O57,
    // O68): solo en el iPhone, que llega al nodo por Bluetooth; el PC va por
    // USB o wifi y ahí no aplica.
    val radios = recordarEstadoRadios(conBluetooth = mallaPorBluetooth)
    val sinPermisoBt = mallaPorBluetooth && radios.hayPermisoBluetooth == false
    val btApagado = mallaPorBluetooth && !sinPermisoBt && radios.bluetoothEncendido == false
    TarjetaPropia(null) {
        EtiquetaSeccion(stringResource(Res.string.malla_nodo_titulo))
        Spacer(Modifier.height(6.dp))
        if (sinPermisoBt) {
            Text(stringResource(Res.string.malla_permiso_bt), style = MaterialTheme.typography.bodyMedium)
            radios.pedirPermisoBluetooth?.let { pedir ->
                TextButton(onClick = pedir) { Text(stringResource(Res.string.en_persona_bt_dar_permiso)) }
            }
        } else if (btApagado) {
            Text(stringResource(Res.string.en_persona_bt_no), style = MaterialTheme.typography.bodyMedium)
            radios.abrirAjustesBluetooth?.let { encender ->
                TextButton(onClick = encender) { Text(stringResource(Res.string.en_persona_bt_encender)) }
            }
        } else if (estado.nodo == null) {
            Text(stringResource(Res.string.malla_sin_nodo), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            if (!mallaPorBluetooth) {
                // En el PC: el puerto USB o la dirección del nodo con wifi, a mano o de la lista.
                OutlinedTextField(
                    value = direccion,
                    onValueChange = { direccion = it },
                    label = { Text(stringResource(Res.string.malla_direccion)) },
                    // PrivChat Live: el nodo por TCP está en la red local, que el cortafuegos cierra (P22).
                    supportingText = {
                        Text(
                            if (enPrivChatLive) "USB · TCP: " + stringResource(Res.string.no_disponible)
                            else stringResource(Res.string.malla_direccion_ayuda),
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(enabled = direccion.isNotBlank(), onClick = { malla.emparejar(GestorMalla.NodoVisto(direccion.trim(), direccion.trim())) }) {
                        Text(stringResource(Res.string.malla_conectar))
                    }
                    Spacer(Modifier.width(8.dp))
                    if (estado.buscando) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        TextButton(onClick = { buscado = true; malla.buscar() }) { Text(stringResource(Res.string.malla_buscar_puertos)) }
                    }
                }
            } else if (estado.buscando) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(Res.string.malla_buscando), style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Button(onClick = { buscado = true; malla.buscar() }) { Text(stringResource(Res.string.malla_buscar)) }
            }
            for (n in estado.encontrados) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { malla.emparejar(n) }.padding(vertical = 8.dp),
                ) {
                    if (mallaPorBluetooth) {
                        IconoPc(Res.drawable.ic_bluetooth, "", tamano = 20.dp, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(n.nombre, style = MaterialTheme.typography.bodyMedium)
                        if (n.direccion != n.nombre) Text(n.direccion, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (buscado && !estado.buscando && estado.encontrados.isEmpty()) {
                Text(
                    stringResource(if (mallaPorBluetooth) Res.string.malla_ninguno else Res.string.malla_puertos_ninguno),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (mallaPorBluetooth) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(Res.string.malla_pin_nota), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Text(estado.nombreNodo ?: estado.nodo!!, style = MaterialTheme.typography.titleSmall)
            if (estado.nombreNodo != null && estado.nombreNodo != estado.nodo) {
                Text(estado.nodo!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            val conectado = estado.conexion == GestorMalla.Conexion.CONECTADO || listo
            Text(
                when (estado.conexion) {
                    GestorMalla.Conexion.CONECTANDO -> stringResource(Res.string.malla_conectando)
                    GestorMalla.Conexion.CONECTADO, GestorMalla.Conexion.LISTO -> stringResource(Res.string.malla_conectado)
                    else -> stringResource(Res.string.malla_desconectado)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (conectado) colorVerificado else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Antes se pintaba la frase del motor tal cual («no se pudo abrir…», en
            // español en cualquier idioma); ahora el motivo es un tipo (§4.125).
            estado.fallo?.let { f ->
                Text(
                    when (f) {
                        GestorMalla.Fallo.NO_SE_ABRE -> stringResource(Res.string.malla_fallo_no_abre, estado.nombreNodo ?: estado.nodo.orEmpty())
                        GestorMalla.Fallo.NO_CONTESTA -> stringResource(Res.string.malla_fallo_no_contesta)
                        GestorMalla.Fallo.SE_CAYO -> stringResource(Res.string.malla_fallo_caida)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (listo) {
                // MeshCore o Meshtastic: cada red enseña lo suyo (docs/diseno-meshcore.md).
                val mc = malla.nodoMeshCore
                if (mc != null) DetallesMeshCorePc(malla, mc, estado.cambio + tic) else DetallesDelNodoPc(malla, estado.cambio + tic) { mensaje = it }
            }
            mensaje?.let {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = { malla.olvidar(); buscado = false; mensaje = null; direccion = "" }) { Text(stringResource(Res.string.malla_olvidar)) }
        }
    }

    // ---- Con quién (fallo 105): solo a estos contactos salen textos por radio ----
    Spacer(Modifier.height(12.dp))
    TarjetaPropia(null) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(stringResource(Res.string.malla_contactos_titulo).uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(Res.string.malla_contactos_texto), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val contactos = remember(estado.cambio) { malla.contactosParaRadio() }
            if (contactos.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(Res.string.malla_contactos_ninguno), style = MaterialTheme.typography.bodyMedium)
            }
            for ((peerId, nombre) in contactos) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(nombre, style = MaterialTheme.typography.bodyMedium)
                        // Por qué malla va: la de todos o una propia (§21).
                        val canal = remember(estado.cambio, peerId) { malla.propias.canalAsignado(peerId) }
                        if (canal != 0) malla.propias.de(canal)?.let { Text(it.nombre, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                    }
                    Switch(checked = malla.porRadioCon(peerId), onCheckedChange = { malla.ponerPorRadioCon(peerId, it) })
                }
            }
        }
    }

    // ---- Las mallas propias (§21.5): verlas, copiar su enlace, quitarlas ----
    Spacer(Modifier.height(12.dp))
    TarjetaPropia(null) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(stringResource(Res.string.malla_propias_titulo).uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(Res.string.malla_propias_texto), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Cada medio minuto también: el aviso de «no contesta por ella» depende del reloj.
            val propias = remember(estado.cambio, tic / 15) { malla.mallasPropias() }
            val portapapeles = androidx.compose.ui.platform.LocalClipboardManager.current
            if (propias.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(stringResource(Res.string.malla_propias_ninguna), style = MaterialTheme.typography.bodyMedium)
            }
            for (p in propias) {
                Spacer(Modifier.height(10.dp))
                Text(p.malla.nombre, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (p.malla.aparte) stringResource(Res.string.malla_propia_aparte_canal) else stringResource(Res.string.malla_propia_privada_canal, p.indice),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (p.contactos.isEmpty()) {
                    Text(stringResource(Res.string.malla_propia_sin_contactos), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                for (c in p.contactos) UsoMallaPropiaPc(c)
                Row {
                    TextButton(onClick = {
                        portapapeles.setText(androidx.compose.ui.text.AnnotatedString(p.malla.enlace()))
                        mensaje = Res.string.malla_propia_copiado
                    }) { Text(stringResource(Res.string.malla_propia_copiar)) }
                    TextButton(onClick = { malla.quitarMallaPropia(p.indice) { mensaje = if (it) Res.string.malla_cambio_enviado else Res.string.malla_propia_nodo_pendiente } }) {
                        Text(stringResource(Res.string.malla_propia_quitar), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

/** Si un contacto ya usa su malla propia, o el aviso de que no contesta por ella (§21.5). */
@Composable
internal fun UsoMallaPropiaPc(c: GestorMalla.ContactoEnPropia) {
    val (texto, aviso) = when (c.uso) {
        MallasPropias.Uso.LA_USA -> stringResource(Res.string.malla_propia_la_usa, c.nombre) to false
        MallasPropias.Uso.SIN_NOTICIAS -> stringResource(Res.string.malla_propia_sin_noticias, c.nombre) to false
        MallasPropias.Uso.SIN_RESPUESTA -> stringResource(Res.string.malla_propia_sin_respuesta, c.nombre) to true
        MallasPropias.Uso.POR_LA_DE_TODOS -> stringResource(Res.string.malla_propia_por_todos, c.nombre) to true
    }
    Text(
        texto,
        style = MaterialTheme.typography.bodySmall,
        color = when {
            aviso -> MaterialTheme.colorScheme.error
            c.uso == MallasPropias.Uso.LA_USA -> colorVerificado
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
}

/** Una línea en bodySmall, como las de `MallaPantalla.kt` (gris salvo que se diga otro color). */
@Composable
private fun NotaMalla(texto: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(texto, style = MaterialTheme.typography.bodySmall, color = color)
}

/** Un nodo MeshCore: su radio, el aire y lo último oído. No hay región ni nombre que proponer: los pone su dueño. */
@Composable
private fun DetallesMeshCorePc(malla: GestorMalla, c: ClienteMeshCore, cambio: Int) {
    @Suppress("UNUSED_VARIABLE") val repintar = cambio
    Spacer(Modifier.height(8.dp))
    NotaMalla(stringResource(Res.string.malla_meshcore_nodo, c.modelo.ifBlank { c.nombre }), MaterialTheme.colorScheme.primary)
    val mhz = ((c.frecuenciaMhz * 1000).toLong() / 1000.0).toString()
    val khz = ((c.anchoKhz * 10).toLong() / 10.0).toString()
    Text(stringResource(Res.string.malla_meshcore_radio, mhz, khz, c.factorDispersion, c.potenciaDbm), style = MaterialTheme.typography.bodySmall)
    if (c.firmware.isNotBlank()) NotaMalla(stringResource(Res.string.malla_firmware, c.firmware))
    Spacer(Modifier.height(4.dp))
    NotaMalla(stringResource(Res.string.malla_meshcore_texto))
    val (usado, tope) = malla.transporte.aire()
    NotaMalla(stringResource(Res.string.malla_aire, (usado / 1000).toInt(), (tope / 1000).toInt()))
    malla.transporte.ultimoOido?.let { (peer, _, snr) ->
        NotaMalla(stringResource(Res.string.malla_ultimo_oido_meshcore, peer.take(8), ((snr * 10).toInt() / 10.0).toString()))
    }
}

/** Lo que el nodo cuenta de sí y lo que se le propone cambiar (§8), cada cosa con su botón. */
@Composable
private fun DetallesDelNodoPc(malla: GestorMalla, cambio: Int, alMensaje: (StringResource) -> Unit) {
    val c = malla.cliente ?: return
    @Suppress("UNUSED_VARIABLE") val repintar = cambio
    val region = c.lora?.region ?: 0
    var eligiendoRegion by remember { mutableStateOf(false) }
    Spacer(Modifier.height(8.dp))

    // Modo radioaficionado: nada sale.
    if (c.licenciado) {
        NotaMalla(stringResource(Res.string.malla_licenciado), MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(6.dp))
    }

    // Región: sin ella el nodo no emite; se propone la del país y se confirma con un botón.
    if (region == Meshtastic.REGION_SIN_PONER) {
        NotaMalla(stringResource(Res.string.malla_region_sin_poner), MaterialTheme.colorScheme.error)
        NotaMalla(stringResource(Res.string.malla_region_aviso))
    } else {
        Text(stringResource(Res.string.malla_region, Meshtastic.nombreDeRegion(region)), style = MaterialTheme.typography.bodySmall)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        val propuesta = remember { malla.regionPropuesta() }
        if (region == Meshtastic.REGION_SIN_PONER && propuesta != null) {
            Button(onClick = { malla.cambiarRegion(propuesta) { ok -> alMensaje(if (ok) Res.string.malla_region_enviada else Res.string.malla_cambio_fallo) } }) {
                Text(stringResource(Res.string.malla_region_proponer, Meshtastic.nombreDeRegion(propuesta)))
            }
            Spacer(Modifier.width(8.dp))
        }
        Box {
            OutlinedButton(onClick = { eligiendoRegion = true }) { Text(stringResource(Res.string.malla_region_elegir)) }
            DropdownMenu(expanded = eligiendoRegion, onDismissRequest = { eligiendoRegion = false }) {
                for ((codigo, nombre) in Meshtastic.REGIONES) {
                    DropdownMenuItem(
                        text = { Text(nombre) },
                        onClick = {
                            eligiendoRegion = false
                            malla.cambiarRegion(codigo) { ok -> alMensaje(if (ok) Res.string.malla_region_enviada else Res.string.malla_cambio_fallo) }
                        },
                    )
                }
            }
        }
    }

    // Posición: si el GPS está encendido, el nodo anuncia dónde está.
    if (c.posicion?.gps == Meshtastic.GPS_ENCENDIDO) {
        Spacer(Modifier.height(6.dp))
        NotaMalla(stringResource(Res.string.malla_posicion_aviso), MaterialTheme.colorScheme.error)
        OutlinedButton(onClick = { malla.apagarPosicion { ok -> alMensaje(if (ok) Res.string.malla_cambio_enviado else Res.string.malla_cambio_fallo) } }) {
            Text(stringResource(Res.string.malla_posicion_apagar))
        }
    }

    // Nombre: el que anuncia a toda la malla; se ofrece uno neutro.
    Spacer(Modifier.height(6.dp))
    Text(stringResource(Res.string.malla_nombre, c.nombreLargo, c.nombreCorto), style = MaterialTheme.typography.bodySmall)
    val (neutroLargo, _) = malla.nombreNeutro()
    if (c.nombreLargo != neutroLargo) {
        OutlinedButton(onClick = { malla.ponerNombreNeutro { ok -> alMensaje(if (ok) Res.string.malla_cambio_enviado else Res.string.malla_cambio_fallo) } }) {
            Text(stringResource(Res.string.malla_nombre_neutro))
        }
    }

    // Batería, firmware, aire y lo último oído.
    Spacer(Modifier.height(6.dp))
    c.bateria?.let { b ->
        Text(if (b > 100) stringResource(Res.string.malla_enchufado) else stringResource(Res.string.malla_bateria, b), style = MaterialTheme.typography.bodySmall)
    }
    if (c.firmware.isNotBlank()) NotaMalla(stringResource(Res.string.malla_firmware, c.firmware))
    val (usado, tope) = malla.transporte.aire()
    NotaMalla(stringResource(Res.string.malla_aire, (usado / 1000).toInt(), (tope / 1000).toInt()))
    malla.transporte.ultimoOido?.let { (peer, nodo, snr) ->
        NotaMalla(stringResource(Res.string.malla_ultimo_oido, peer.take(8), "!" + nodo.toString(16), ((snr * 10).toInt() / 10.0).toString()))
    }
}
