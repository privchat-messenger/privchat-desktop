package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.app.recursos.ajustes_privacidad
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.transport.PuentesTexto
import es.secureaudit.privchat.escritorio.Preferencias
import es.secureaudit.privchat.escritorio.Puentes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_pantalla
import es.secureaudit.privchat.escritorio.app.recursos.dibujo_de_fuera
import es.secureaudit.privchat.escritorio.app.recursos.dibujo_reiniciar
import es.secureaudit.privchat.escritorio.app.recursos.dibujo_software
import es.secureaudit.privchat.escritorio.app.recursos.dibujo_software_hint
import es.secureaudit.privchat.escritorio.app.recursos.dibujo_vm
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_titulo
import es.secureaudit.privchat.escritorio.app.recursos.bridges_card_hint
import es.secureaudit.privchat.escritorio.app.recursos.bridges_configure
import es.secureaudit.privchat.escritorio.app.recursos.bridges_state_broken
import es.secureaudit.privchat.escritorio.app.recursos.bridges_state_builtin
import es.secureaudit.privchat.escritorio.app.recursos.bridges_state_direct
import es.secureaudit.privchat.escritorio.app.recursos.bridges_state_own
import es.secureaudit.privchat.escritorio.app.recursos.bridges_title
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.disabled
import es.secureaudit.privchat.escritorio.app.recursos.enabled
import es.secureaudit.privchat.escritorio.app.recursos.identity_cover_traffic
import es.secureaudit.privchat.escritorio.app.recursos.identity_cover_traffic_counts
import es.secureaudit.privchat.escritorio.app.recursos.identity_cover_traffic_off_explanation
import es.secureaudit.privchat.escritorio.app.recursos.identity_cover_traffic_off_warning
import es.secureaudit.privchat.escritorio.app.recursos.identity_cover_traffic_on_explanation
import es.secureaudit.privchat.escritorio.app.recursos.identity_tema_claro
import es.secureaudit.privchat.escritorio.app.recursos.identity_tema_hint
import es.secureaudit.privchat.escritorio.app.recursos.identity_tema_oscuro
import es.secureaudit.privchat.escritorio.app.recursos.identity_tema_sistema
import es.secureaudit.privchat.escritorio.app.recursos.identity_test_onion
import es.secureaudit.privchat.escritorio.app.recursos.onion_test_failed
import es.secureaudit.privchat.escritorio.app.recursos.onion_test_ok
import es.secureaudit.privchat.escritorio.app.recursos.onion_testing
import es.secureaudit.privchat.escritorio.app.recursos.puentes_titulo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_seguridad
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_seguridad_resumen
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_privacidad
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_privacidad_resumen
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_copia
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_copia_resumen
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_avisos
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_avisos_resumen
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_apariencia
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_apariencia_resumen_pc
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_conexion
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_conexion_resumen
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_sin_internet
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_sin_internet_resumen
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_mapas_resumen
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_soporte_resumen
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_privchat_resumen
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_copia_aqui
import es.secureaudit.privchat.escritorio.app.recursos.mapas_titulo
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_soporte
import es.secureaudit.privchat.escritorio.app.recursos.identity_privchat_section
import es.secureaudit.privchat.escritorio.app.recursos.volver
import es.secureaudit.privchat.escritorio.app.recursos.ic_candado
import es.secureaudit.privchat.escritorio.app.recursos.ic_escudo
import es.secureaudit.privchat.escritorio.app.recursos.ic_guardar
import es.secureaudit.privchat.escritorio.app.recursos.ic_campana
import es.secureaudit.privchat.escritorio.app.recursos.ic_paleta
import es.secureaudit.privchat.escritorio.app.recursos.ic_red
import es.secureaudit.privchat.escritorio.app.recursos.ic_paquete
import es.secureaudit.privchat.escritorio.app.recursos.ic_lugar
import es.secureaudit.privchat.escritorio.app.recursos.ic_aviso
import es.secureaudit.privchat.escritorio.app.recursos.ic_info
import es.secureaudit.privchat.escritorio.app.recursos.ic_atras
import es.secureaudit.p2pmsg.transport.TorStatus
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.AnnotatedString
import es.secureaudit.privchat.escritorio.app.recursos.*

/**
 * Ajustes → Conexión (escritorio e iPhone): el estado de la red, los
 * puentes con la prueba del circuito, y el tráfico de relleno.
 */
@Composable
internal fun AjustesConexionPc(servicios: ServiciosEscritorio, alAbrirPuentes: () -> Unit) {
    val relleno by servicios.engine.dummyTraffic.collectAsState()
    val tor by servicios.estadoTor.collectAsState()
    val torAlcanzable by servicios.torAlcanzable.collectAsState()
    var rellenoActivo by remember { mutableStateOf(servicios.preferencias.relleno) }
    var probando by remember { mutableStateOf(false) }
// Lo de los puentes toca disco y red: fuera del hilo que pinta. Y no una sola
// vez: con clave en el estado de Tor, como `rememberEstadoPuentes` de Android.
// Durante el arranque arti aún no tiene handle y `bridgesInUse` da 0, así que
// una lectura única dejaba «configurado pero no funciona» en rojo para siempre;
// y «Aplicar» en el diálogo de puentes para y arranca Tor, con lo que el estado
// cambia y esto vuelve a leer lo recién guardado (O47, revisión 13-11).
var modoPuentes by remember { mutableStateOf(PuentesTexto.Modo.DIRECTA) }
var enUso by remember { mutableStateOf(0) }
LaunchedEffect(tor, torAlcanzable) {
    withContext(Dispatchers.IO) {
        val guardado = runCatching { Puentes.leer(servicios.ajustes) }.getOrDefault("")
        val traidos = runCatching { Puentes.incorporados() }.getOrDefault("")
        modoPuentes = PuentesTexto.modoDe(guardado, traidos)
        enUso = runCatching { servicios.tor.bridgesInUse() }.getOrDefault(0)
    }
}
var resultadoOnion by remember { mutableStateOf<Boolean?>(null) }
val ambito = rememberCoroutineScope()
    // Fase 1 de docs/diseno-apariencia.md: las cuatro tarjetas de
    // `AjustesConexion.kt` (Red, Puentes, Relleno y, en el iPhone, Segundo
    // plano), en ese orden. Lo que hace cada botón no cambia.
    val ok = resultadoOnion
    Tarjeta {
        EtiquetaSeccion(stringResource(Res.string.identity_network))
        Spacer(Modifier.height(6.dp))
        // «Publicado» no es «alcanzable» (fallo 80): arti dice Online desde la
        // caché sin abrir una conexión. El verde, solo cuando la autoprueba
        // volvió; si la prueba falló, «no responde», en rojo.
        val t = tor
        Text(
            when (t) {
                is TorStatus.Online -> when {
                    torAlcanzable -> stringResource(Res.string.identity_tor_online)
                    ok == false -> stringResource(Res.string.identity_tor_no_responde)
                    else -> stringResource(Res.string.identity_tor_comprobando)
                }
                is TorStatus.Bootstrapping -> stringResource(Res.string.identity_tor_bootstrapping)
                is TorStatus.Stopped -> stringResource(Res.string.identity_tor_stopped)
                is TorStatus.Unavailable -> stringResource(Res.string.identity_tor_unavailable)
                is TorStatus.Failed -> stringResource(Res.string.identity_tor_failed)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = when (t) {
                is TorStatus.Online -> when {
                    torAlcanzable -> colorVerificado
                    ok == false -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                }
                // Como Android: solo el fallo en rojo; «Sin Tor en esta build»
                // va en el color normal.
                is TorStatus.Failed -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
        Spacer(Modifier.height(6.dp))
        // Debajo, la dirección .onion propia (en monoespaciada) o el porqué.
        Text(
            when (t) {
                is TorStatus.Online -> t.onionAddress
                is TorStatus.Bootstrapping -> stringResource(Res.string.identity_tor_bootstrapping_explanation)
                is TorStatus.Stopped -> stringResource(Res.string.identity_tor_stopped_explanation)
                is TorStatus.Unavailable -> stringResource(Res.string.identity_tor_unavailable_explanation)
                is TorStatus.Failed -> t.reason
            },
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (t is TorStatus.Online) FontFamily.Monospace else null,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (t is TorStatus.Online) {
            Spacer(Modifier.height(4.dp))
            // Probar el circuito: sale a la red y tarda, así que el botón se apaga mientras.
            TextButton(
                enabled = !probando,
                onClick = {
                    probando = true
                    resultadoOnion = null
                    ambito.launch {
                        val bien = withContext(Dispatchers.IO) {
                            runCatching { servicios.probarCircuito() }.getOrDefault(false)
                        }
                        resultadoOnion = bien
                        probando = false
                    }
                },
            ) { Text(stringResource(Res.string.identity_test_onion)) }
            if (probando || ok != null) {
                Text(
                    when {
                        probando -> stringResource(Res.string.onion_testing)
                        ok == true -> stringResource(Res.string.onion_test_ok)
                        else -> stringResource(Res.string.onion_test_failed)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ok == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    EspacioEntreTarjetas()
    Tarjeta {
        EtiquetaSeccion(stringResource(Res.string.bridges_title))
        Spacer(Modifier.height(6.dp))
        // **En qué situación estás**, no solo un botón: el caso que más
        // importa —configurados pero sin funcionar, o sea saliendo directo
        // sin saberlo— no se veía en ninguna parte.
        Text(
            estadoPuentes(modoPuentes, enUso),
            style = MaterialTheme.typography.bodyMedium,
            color = if (modoPuentes != PuentesTexto.Modo.DIRECTA && enUso == 0) {
                MaterialTheme.colorScheme.error
            } else {
                colorVerificado
            },
        )
        Spacer(Modifier.height(6.dp))
        Pista(stringResource(Res.string.bridges_card_hint))
        TextButton(onClick = alAbrirPuentes) { Text(stringResource(Res.string.bridges_configure)) }
    }
    EspacioEntreTarjetas()
    Tarjeta {
        EtiquetaSeccion(stringResource(Res.string.identity_cover_traffic))
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (rellenoActivo) Res.string.enabled else Res.string.disabled),
                style = MaterialTheme.typography.bodyMedium,
                color = if (rellenoActivo) colorVerificado else MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = rellenoActivo,
                onCheckedChange = {
                    rellenoActivo = it
                    // El bucle de mantenimiento lo lee en cada vuelta,
                    // así que enciende o para el rellenador él solo.
                    servicios.preferencias.relleno = it
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(Res.string.identity_cover_traffic_counts, relleno.sent, relleno.received),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(6.dp))
        Pista(
            stringResource(
                if (rellenoActivo) Res.string.identity_cover_traffic_on_explanation
                else Res.string.identity_cover_traffic_off_explanation,
            ),
        )
        // Como Android: encendido, lo que cuesta (en gris); apagado, el aviso en
        // rojo. Siempre, también en el PC (O47, revisión 13-11).
        Spacer(Modifier.height(6.dp))
        Salvedad(
            stringResource(if (rellenoActivo) Res.string.identity_cover_traffic_cost else Res.string.identity_cover_traffic_off_warning),
            error = !rellenoActivo,
        )
    }
    if (enTelefono) {
        EspacioEntreTarjetas()
        // En el iPhone no hay servicio (diseno-apple.md §6.2): la tarjeta de
        // Android, «No disponible» y apagada, sin explicar el motivo (13-11).
        TarjetaNoDisponible(stringResource(Res.string.identity_background_service))
    }
}

/**
 * Qué decir del estado de los puentes.
 *
 * El caso que de verdad importa es el cuarto: **configurados y sin funcionar**.
 * Ahí Tor está conectado —así que todo parece bien— pero saliendo directo, que
 * es justo lo que se quería evitar. Decir «conectado» y callarse eso sería
 * verdad y engaño a la vez.
 */
@Composable
private fun estadoPuentes(modo: PuentesTexto.Modo, enUso: Int): AnnotatedString = when {
    modo == PuentesTexto.Modo.DIRECTA -> AnnotatedString(stringResource(Res.string.bridges_state_direct))
    // «no funciona» en negrita, como el `fromHtml` de Android.
    enUso == 0 -> textoConNegritasPuentes(stringResource(Res.string.bridges_state_broken))
    modo == PuentesTexto.Modo.INCORPORADOS -> AnnotatedString(stringResource(Res.string.bridges_state_builtin))
    else -> AnnotatedString(stringResource(Res.string.bridges_state_own, enUso))
}
