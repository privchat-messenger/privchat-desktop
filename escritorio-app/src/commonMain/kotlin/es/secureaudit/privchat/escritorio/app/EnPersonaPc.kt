@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.comun.ahoraMs
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_15
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_240
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_60
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_activo
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_apagar
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_buscando
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_bt_dar_permiso
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_bt_encender
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_bt_no
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_bt_nota
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_bt_permiso
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_bt_si
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_duracion
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_en_uso
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_encender
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_enlazado
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_no_aparece
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_pantalla_off
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_por_bt
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_por_buzon
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_por_wifi
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_sin_medio
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_ajuste_titulo
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_ajuste_texto
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_texto
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_texto_bt
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_tiempo_h_min
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_tiempo_min
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_titulo
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_via_auto
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_via_auto_texto
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_via_bt
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_via_titulo
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_via_uno_texto
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_via_wifi
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_wifi_no
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_wifi_nota
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_wifi_si
import es.secureaudit.privchat.escritorio.app.recursos.paquete_nada
import es.secureaudit.privchat.escritorio.app.recursos.paquete_pantalla_titulo
import es.secureaudit.privchat.escritorio.app.recursos.paquete_pantalla_sub
import es.secureaudit.privchat.escritorio.app.recursos.paquete_paso1_t
import es.secureaudit.privchat.escritorio.app.recursos.paquete_paso1_c
import es.secureaudit.privchat.escritorio.app.recursos.paquete_paso1_sin
import es.secureaudit.privchat.escritorio.app.recursos.paquete_paso2_t
import es.secureaudit.privchat.escritorio.app.recursos.paquete_paso2_c
import es.secureaudit.privchat.escritorio.app.recursos.paquete_paso3_t
import es.secureaudit.privchat.escritorio.app.recursos.paquete_paso3_c
import es.secureaudit.privchat.escritorio.app.recursos.paquete_guardar
import es.secureaudit.privchat.escritorio.app.recursos.paquete_compartir
import es.secureaudit.privchat.escritorio.app.recursos.ic_compartir
import androidx.compose.material3.LocalContentColor
import es.secureaudit.privchat.escritorio.app.recursos.paquete_guardar_otra
import es.secureaudit.privchat.escritorio.app.recursos.paquete_hecho_t
import es.secureaudit.privchat.escritorio.app.recursos.paquete_hecho_c
import es.secureaudit.privchat.escritorio.app.recursos.paquete_no_llego
import es.secureaudit.privchat.escritorio.app.recursos.paquete_cerrar
import es.secureaudit.privchat.escritorio.app.recursos.paquete_recibido_t
import es.secureaudit.privchat.escritorio.app.recursos.paquete_no_abierto_t
import es.secureaudit.privchat.escritorio.app.recursos.paquete_no_es
import es.secureaudit.privchat.escritorio.app.recursos.paquete_importado_tarde
import es.secureaudit.privchat.escritorio.app.recursos.paquete_importado
import es.secureaudit.privchat.escritorio.app.recursos.ic_paquete
import es.secureaudit.privchat.escritorio.app.recursos.ic_guardar
import es.secureaudit.privchat.escritorio.app.recursos.ic_verificar
import es.secureaudit.privchat.escritorio.app.recursos.ic_aviso
import es.secureaudit.privchat.escritorio.app.recursos.ic_en_persona
import es.secureaudit.privchat.escritorio.app.recursos.ic_wifi
import es.secureaudit.privchat.escritorio.app.recursos.ic_bluetooth
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.enPrivChatLive

/** Las tres duraciones del modo (docs/diseno-sin-internet.md §7.1): 15 min, 1 h, 4 h. Nunca indefinido. */
enum class DuracionEnPersona(val minutos: Int) {
    CUARTO(15), HORA(60), CUATRO_HORAS(240);

    companion object {
        fun de(minutos: Int): DuracionEnPersona = entries.firstOrNull { it.minutos == minutos } ?: HORA
    }
}

/** Los nombres de los medios de `TransporteCerca` (`MedioCerca.nombre`): la red local y Bluetooth LE. */
internal const val MEDIO_CERCA_RED = "red-local"
internal const val MEDIO_CERCA_BLE = "bluetooth-le"

/**
 * Por dónde buscar al contacto, como `EnPersona.Via` de Android: las dos vías
 * a la vez o solo una. Se pasa al transporte con `usarSoloMedios`.
 */
private enum class ViaEnPersona(val medios: Set<String>?) {
    AUTOMATICA(null), WIFI(setOf(MEDIO_CERCA_RED)), BLUETOOTH(setOf(MEDIO_CERCA_BLE));

    companion object {
        fun de(soloMedios: Set<String>?): ViaEnPersona = entries.firstOrNull { it.medios == soloMedios } ?: AUTOMATICA
    }
}

/**
 * En el iPhone [PantallaPropia] se pinta donde se la llama; desde la cabecera
 * de un chat eso es dentro de la barra, así que allí va en un diálogo a
 * pantalla entera. En el PC [PantallaPropia] ya es su propia ventana.
 */
@Composable
private fun PantallaEnteraDesdeChat(alCerrar: () -> Unit, contenido: @Composable () -> Unit) {
    if (enTelefono) {
        Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)) { contenido() }
    } else {
        contenido()
    }
}

/**
 * «Hablar en persona» como `EnPersonaPantalla.kt` de Android (O36 y O37 de
 * docs/diseno-apariencia.md): el icono en su círculo, «Hablar en persona con
 * X», cómo está, «Cómo os encontráis», una tarjeta por cada medio que tiene
 * este aparato, «Se apaga en» y el botón grande. Pantalla entera en el iPhone
 * y ventana de 640 dp en el PC ([PantallaPropia]).
 *
 * Las tarjetas salen de [medios] (`TransporteCerca.Estado.medios`): en el
 * iPhone, Wi-Fi y Bluetooth; en el PC, hoy solo la red local, y Bluetooth en
 * cuanto `mediosCercanos()` lo dé, sin tocar esto. Si hay wifi, si Bluetooth
 * está encendido y si tiene permiso (O68) los mira [recordarEstadoRadios]
 * cuando quien llama no los pasa; lo que no se sabe sigue llegando como null
 * y no se dice nada en vez de inventarlo.
 */
@Composable
fun DialogoEnPersonaPc(
    nombre: String,
    hastaMs: Long?,
    enlazado: Boolean,
    /** Encendido pero ningún medio arrancó (fallo 83): se dice. */
    sinMedio: Boolean = false,
    /** La duración marcada al abrir: la de Ajustes. */
    porDefecto: DuracionEnPersona = DuracionEnPersona.HORA,
    /** Los medios de este aparato (`Estado.medios`): una tarjeta por cada uno. */
    medios: Set<String> = setOf(MEDIO_CERCA_RED),
    /** A qué medios se limita el modo (`Estado.soloMedios`); null = automático. */
    soloMedios: Set<String>? = null,
    /** Por qué medio va el enlace con este contacto (`Estado.viaDe`); null si aún no os habéis encontrado. */
    enlazadoPor: String? = null,
    /** Lo que hay delante es el Buzón del contacto, no el contacto (docs/diseno-buzon.md §5). */
    esSuBuzon: Boolean = false,
    /** Si este aparato está en una wifi; null = lo mira [recordarEstadoRadios]. */
    enUnaWifi: Boolean? = null,
    /** Si Bluetooth está encendido; null = lo mira [recordarEstadoRadios]. */
    bluetoothEncendido: Boolean? = null,
    /** Si hay permiso de Bluetooth; null = lo mira [recordarEstadoRadios]. */
    permisoBluetooth: Boolean? = null,
    /** Elegir «Automático», «Wi-Fi» o «Bluetooth»: `TransporteCerca.usarSoloMedios`. */
    alElegirMedios: (Set<String>?) -> Unit = {},
    alPermisoBluetooth: (() -> Unit)? = null,
    alEncenderBluetooth: (() -> Unit)? = null,
    alEncender: (DuracionEnPersona) -> Unit,
    alApagar: () -> Unit,
    alCerrar: () -> Unit,
) {
    var duracion by remember { mutableStateOf(porDefecto) }
    // Lo elegido se pinta al momento; cuando el transporte lo publica, manda lo suyo.
    var via by remember(soloMedios) { mutableStateOf(ViaEnPersona.de(soloMedios)) }
    val encendido = hastaMs != null && hastaMs > ahoraMs()
    val conEnlace = enlazado || enlazadoPor != null
    val porWifi = enlazadoPor == MEDIO_CERCA_RED
    val porBluetooth = enlazadoPor == MEDIO_CERCA_BLE
    val tieneRed = MEDIO_CERCA_RED in medios
    val tieneBle = MEDIO_CERCA_BLE in medios
    // Un PC sin Bluetooth de «En persona» (Windows, macOS, Linux sin adaptador):
    // su tarjeta sale igual, apagada y con «No disponible» a secas (docs/diseno-bluetooth-pc.md).
    val bleNoDisponible = !tieneBle && bluetoothDelPcAplica
    // Lo nativo (O68): manda lo que pase quien llama; si no pasa nada, lo de este aparato.
    val radios = recordarEstadoRadios(conBluetooth = tieneBle)
    val hayWifi = enUnaWifi ?: radios.enUnaWifi
    val btEncendido = bluetoothEncendido ?: radios.bluetoothEncendido
    val hayPermisoBt = permisoBluetooth ?: radios.hayPermisoBluetooth
    val pedirPermisoBt = alPermisoBluetooth ?: radios.pedirPermisoBluetooth
    val encenderBt = alEncenderBluetooth ?: radios.abrirAjustesBluetooth
    PantallaEnteraDesdeChat(alCerrar) {
        PantallaPropia(
            icono = Res.drawable.ic_en_persona,
            titulo = stringResource(Res.string.en_persona_titulo, nombre),
            resumen = when {
                !encendido -> stringResource(Res.string.en_persona_pantalla_off)
                esSuBuzon && conEnlace -> stringResource(Res.string.en_persona_por_buzon, nombre)
                porWifi -> stringResource(Res.string.en_persona_por_wifi)
                porBluetooth -> stringResource(Res.string.en_persona_por_bt)
                conEnlace -> stringResource(Res.string.en_persona_enlazado, nombre)
                else -> stringResource(Res.string.en_persona_buscando, nombre)
            },
            alCerrar = alCerrar,
            // El círculo de Android (`Radar`): 104 dp con el icono de 52, más lleno con enlace.
            activo = conEnlace,
            // Como `Radar` de Android (O67): late mientras busca; gris apagado; resumen en primary con enlace.
            latido = if (encendido && !conEnlace) Latido.RADAR else null,
            colorIcono = if (conEnlace || encendido) null else MaterialTheme.colorScheme.onSurfaceVariant,
            colorResumen = if (conEnlace) colorVerificado else null,
            tamCirculo = 104.dp,
            tamIcono = 52.dp,
            pie = {
                if (encendido) {
                    OutlinedButton(onClick = alApagar, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.en_persona_apagar))
                    }
                } else {
                    Button(onClick = { alEncender(duracion) }, modifier = Modifier.fillMaxWidth()) {
                        IconoPc(Res.drawable.ic_en_persona, "", tamano = 18.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.en_persona_encender))
                    }
                }
            },
        ) {
            if (encendido) {
                Text(
                    stringResource(Res.string.en_persona_activo, tiempoRestantePc(hastaMs!!)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (encendido && sinMedio && !conEnlace) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(Res.string.en_persona_sin_medio),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }

            // ---- Por dónde ---- (solo si hay entre qué elegir)
            if (tieneRed && tieneBle) {
                Spacer(Modifier.height(20.dp))
                Text(
                    stringResource(Res.string.en_persona_via_titulo),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (v in ViaEnPersona.entries) {
                        FilterChip(
                            selected = via == v,
                            onClick = {
                                via = v
                                alElegirMedios(v.medios)
                            },
                            label = {
                                Text(
                                    stringResource(
                                        when (v) {
                                            ViaEnPersona.AUTOMATICA -> Res.string.en_persona_via_auto
                                            ViaEnPersona.WIFI -> Res.string.en_persona_via_wifi
                                            ViaEnPersona.BLUETOOTH -> Res.string.en_persona_via_bt
                                        },
                                    ),
                                )
                            },
                        )
                    }
                }
                Text(
                    if (via == ViaEnPersona.AUTOMATICA) stringResource(Res.string.en_persona_via_auto_texto)
                    else stringResource(Res.string.en_persona_via_uno_texto, nombre),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // ---- Wi-Fi ----
            if (tieneRed) {
                Spacer(Modifier.height(12.dp))
                TarjetaViaPc(
                    icono = Res.drawable.ic_wifi,
                    titulo = stringResource(Res.string.en_persona_via_wifi),
                    enUso = porWifi,
                    apagada = tieneBle && via == ViaEnPersona.BLUETOOTH,
                ) {
                    when (hayWifi) {
                        true -> Text(stringResource(Res.string.en_persona_wifi_si, nombre), style = MaterialTheme.typography.bodyMedium)
                        false -> Text(stringResource(Res.string.en_persona_wifi_no), style = MaterialTheme.typography.bodyMedium)
                        null -> {}
                    }
                    if (hayWifi != null) Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(Res.string.en_persona_wifi_nota),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (enPrivChatLive) {
                // PrivChat Live: el cortafuegos cierra la red local (P10, P22). Sale igual, apagada.
                Spacer(Modifier.height(12.dp))
                TarjetaViaPc(
                    icono = Res.drawable.ic_wifi,
                    titulo = stringResource(Res.string.en_persona_via_wifi),
                    enUso = false,
                    apagada = true,
                ) {
                    Text(stringResource(Res.string.no_disponible), style = MaterialTheme.typography.bodyMedium)
                }
            }

            // ---- Bluetooth ----
            if (tieneBle) {
                Spacer(Modifier.height(if (tieneRed) 10.dp else 12.dp))
                TarjetaViaPc(
                    icono = Res.drawable.ic_bluetooth,
                    titulo = stringResource(Res.string.en_persona_via_bt),
                    enUso = porBluetooth,
                    apagada = tieneRed && via == ViaEnPersona.WIFI,
                ) {
                    when {
                        hayPermisoBt == false -> {
                            Text(stringResource(Res.string.en_persona_bt_permiso), style = MaterialTheme.typography.bodyMedium)
                            if (pedirPermisoBt != null) {
                                TextButton(onClick = pedirPermisoBt) { Text(stringResource(Res.string.en_persona_bt_dar_permiso)) }
                            }
                        }
                        btEncendido == false -> {
                            Text(stringResource(Res.string.en_persona_bt_no), style = MaterialTheme.typography.bodyMedium)
                            if (encenderBt != null) {
                                TextButton(onClick = encenderBt) { Text(stringResource(Res.string.en_persona_bt_encender)) }
                            }
                        }
                        btEncendido == true -> Text(stringResource(Res.string.en_persona_bt_si), style = MaterialTheme.typography.bodyMedium)
                        else -> {}
                    }
                    if (hayPermisoBt == false || btEncendido != null) Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(Res.string.en_persona_bt_nota),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (bleNoDisponible) {
                Spacer(Modifier.height(if (tieneRed) 10.dp else 12.dp))
                TarjetaViaPc(
                    icono = Res.drawable.ic_bluetooth,
                    titulo = stringResource(Res.string.en_persona_via_bt),
                    enUso = false,
                    apagada = true,
                ) {
                    Text(stringResource(Res.string.no_disponible), style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (encendido && !conEnlace) {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(Res.string.en_persona_no_aparece, nombre),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (!encendido) {
                // ---- Cuánto ----
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(Res.string.en_persona_duracion),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.fillMaxWidth(),
                )
                for (d in DuracionEnPersona.entries) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { duracion = d }.padding(vertical = 2.dp),
                    ) {
                        RadioButton(selected = duracion == d, onClick = { duracion = d })
                        Text(
                            stringResource(
                                when (d) {
                                    DuracionEnPersona.CUARTO -> Res.string.en_persona_15
                                    DuracionEnPersona.HORA -> Res.string.en_persona_60
                                    DuracionEnPersona.CUATRO_HORAS -> Res.string.en_persona_240
                                },
                            ),
                        )
                    }
                }
                // La nota honesta: qué se ve mientras está encendido. Con
                // Bluetooth lo expuesto es más (un escáner cerca), y se dice.
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(if (tieneBle) Res.string.en_persona_texto_bt else Res.string.en_persona_texto),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Una vía (Wi-Fi o Bluetooth) con su estado; más tenue si la elección la deja fuera. `TarjetaVia` de Android. */
@Composable
private fun TarjetaViaPc(
    icono: DrawableResource,
    titulo: String,
    enUso: Boolean,
    apagada: Boolean,
    contenido: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .alpha(if (apagada) 0.45f else 1f)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoPc(
                icono,
                "",
                tamano = 20.dp,
                color = if (enUso) colorVerificado else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(10.dp))
            Text(titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (enUso) {
                Text(
                    stringResource(Res.string.en_persona_en_uso),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colorVerificado)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        contenido()
    }
}

@Composable
fun tiempoRestantePc(hastaMs: Long): String {
    val minutos = ((hastaMs - ahoraMs()) / 60_000L).coerceAtLeast(0).toInt()
    return if (minutos >= 60) {
        stringResource(Res.string.en_persona_tiempo_h_min, minutos / 60, minutos % 60)
    } else {
        stringResource(Res.string.en_persona_tiempo_min, minutos)
    }
}

/**
 * En qué punto está el paquete que se prepara (docs/diseno-sin-internet.md §11.5):
 * enseñado y sin sellar, sellado pero sin guardar (si se cierra aquí se anula),
 * o guardado y de camino.
 */
enum class FasePaquetePc { PREPARADO, SELLADO, EN_CAMINO }

/**
 * «Transportar mensajes» como `PaqueteUi.kt` de Android (O60 de
 * docs/diseno-apariencia.md): pantalla entera en el iPhone y ventana de
 * 640 dp en el PC ([PantallaPropia]), con el sello, los tres tramos
 * —sellado, mensajero, entrega—, guardarlo y «Compartir por otro canal» (O69):
 * en el iPhone, la hoja de compartir del sistema (`compartirFichero`); en el
 * PC no hay hoja de compartir y sale apagado, «No disponible».
 */
@Composable
fun DialogoPaquetePc(
    nombre: String,
    resumen: Pair<Int, Long>?,
    fase: FasePaquetePc,
    ocupado: Boolean,
    alGuardar: () -> Unit,
    alCompartir: () -> Unit,
    alNoLlego: () -> Unit,
    alCerrar: () -> Unit,
) {
    val enCamino = fase == FasePaquetePc.EN_CAMINO
    val hayPie = ocupado || resumen != null || fase != FasePaquetePc.PREPARADO
    PantallaEnteraDesdeChat(alCerrar) {
        PantallaPropia(
            icono = if (enCamino) Res.drawable.ic_verificar else Res.drawable.ic_paquete,
            titulo = stringResource(if (enCamino) Res.string.paquete_hecho_t else Res.string.paquete_pantalla_titulo, nombre),
            resumen = if (enCamino) stringResource(Res.string.paquete_hecho_c, nombre) else stringResource(Res.string.paquete_pantalla_sub),
            alCerrar = alCerrar,
            // El sello de Android: 112 dp con el icono de 56, siempre a 0,14.
            tamCirculo = 112.dp,
            tamIcono = 56.dp,
            alfa = 0.14f,
            // El sello respira hasta guardarlo, y cerrar lo cancela hasta entonces (O67).
            latido = if (enCamino) null else Latido.SELLO,
            textoCerrar = stringResource(if (enCamino) Res.string.paquete_cerrar else Res.string.cancel),
            // Como en Android, el hueco de abajo está siempre; dentro, lo que toque.
            pie = {
                if (ocupado) {
                    Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                    }
                } else if (hayPie) {
                    Button(onClick = alGuardar, modifier = Modifier.fillMaxWidth()) {
                        IconoPc(Res.drawable.ic_guardar, "", tamano = 18.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(if (enCamino) Res.string.paquete_guardar_otra else Res.string.paquete_guardar))
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = alCompartir, enabled = enTelefono, modifier = Modifier.fillMaxWidth()) {
                        IconoPc(Res.drawable.ic_compartir, "", tamano = 18.dp, color = LocalContentColor.current)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.paquete_compartir))
                    }
                    if (!enTelefono) {
                        Text(
                            stringResource(Res.string.no_disponible),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (enCamino) {
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = alNoLlego, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(Res.string.paquete_no_llego))
                        }
                    }
                }
            },
        ) {
            if (resumen == null && fase == FasePaquetePc.PREPARADO) {
                if (!ocupado) {
                    Text(stringResource(Res.string.paquete_nada, nombre), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                }
            } else {
                TramoPc(
                    1,
                    stringResource(Res.string.paquete_paso1_t, nombre),
                    resumen?.let { stringResource(Res.string.paquete_paso1_c, it.first, tamanoLegiblePc(it.second), nombre) }
                        ?: stringResource(Res.string.paquete_paso1_sin, nombre),
                    hecho = fase != FasePaquetePc.PREPARADO,
                )
                TramoPc(2, stringResource(Res.string.paquete_paso2_t), stringResource(Res.string.paquete_paso2_c), hecho = enCamino)
                TramoPc(3, stringResource(Res.string.paquete_paso3_t), stringResource(Res.string.paquete_paso3_c, nombre), hecho = false)
            }
        }
    }
}

/** Un tramo del viaje: `Tramo` de Android (surfaceContainer, esquinas de 16, número en un círculo de 30). */
@Composable
private fun TramoPc(n: Int, titulo: String, texto: String, hecho: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(14.dp),
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (hecho) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (hecho) "✓" else n.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = if (hecho) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Lo que dice el PC al importar un paquete: «ha llegado» con cuántos se abrieron, o por qué no se abrió nada. */
@Composable
fun DialogoPaqueteRecibidoPc(nombre: String?, abiertos: Int, total: Int, alCerrar: () -> Unit) {
    val llego = nombre != null && abiertos > 0
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        icon = {
            IconoPc(
                if (llego) Res.drawable.ic_paquete else Res.drawable.ic_aviso,
                "",
                tamano = 40.dp,
                color = if (llego) colorVerificado else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        title = { Text(stringResource(if (llego) Res.string.paquete_recibido_t else Res.string.paquete_no_abierto_t)) },
        text = {
            Text(
                when {
                    nombre == null -> stringResource(Res.string.paquete_no_es)
                    abiertos == 0 -> stringResource(Res.string.paquete_importado_tarde)
                    else -> stringResource(Res.string.paquete_importado, nombre, abiertos, total)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.paquete_cerrar)) } },
    )
}

/** Un aviso de una línea con su botón de cerrar: «Paquete guardado», «Ese fichero no es un paquete para ti»… */
@Composable
fun DialogoAvisoPc(texto: String, alCerrar: () -> Unit) {
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        text = { Text(texto, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } },
    )
}

// Sin String.format: es solo de la JVM y el iPhone comparte este fichero (lo
// pilló la compilación de iOS en el Mac, 27-09).
fun tamanoLegiblePc(bytes: Long): String = when {
    bytes >= 1_048_576 -> (bytes * 10 / 1_048_576).let { "${it / 10}.${it % 10} MB" }
    bytes >= 1_024 -> "${bytes / 1_024} KB"
    else -> "$bytes B"
}

/** La sección «En persona» de Ajustes en el PC: qué duración sale marcada al encender el modo. */
@Composable
fun SeccionEnPersona(minutosIniciales: Int, alElegir: (Int) -> Unit) {
    var minutos by remember { mutableStateOf(minutosIniciales) }
    // En su tarjeta, como `AjusteEnPersona` de Android (fase 1 de docs/diseno-apariencia.md).
    Tarjeta {
        EtiquetaSeccion(stringResource(Res.string.en_persona_ajuste_titulo))
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(Res.string.en_persona_ajuste_texto),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        for (d in DuracionEnPersona.entries) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { minutos = d.minutos; alElegir(d.minutos) }.padding(vertical = 2.dp),
            ) {
                RadioButton(selected = minutos == d.minutos, onClick = { minutos = d.minutos; alElegir(d.minutos) })
                Text(
                    stringResource(
                        when (d) {
                            DuracionEnPersona.CUARTO -> Res.string.en_persona_15
                            DuracionEnPersona.HORA -> Res.string.en_persona_60
                            DuracionEnPersona.CUATRO_HORAS -> Res.string.en_persona_240
                        },
                    ),
                )
            }
        }
    }
}
