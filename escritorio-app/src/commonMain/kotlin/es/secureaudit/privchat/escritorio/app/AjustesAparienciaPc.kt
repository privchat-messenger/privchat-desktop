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
import androidx.compose.ui.unit.sp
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
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_tema
import es.secureaudit.privchat.escritorio.app.recursos.identity_tema_negro
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_tema_hint
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_letra
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_letra_hint
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_densidad
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_hora
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_hora_12
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_hora_24
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_hora_hint
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_hora_sistema
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_densidad_comoda
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_densidad_compacta
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_burbujas
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_burbuja_redondeada
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_burbuja_suave
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_burbuja_recta
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_burbuja_sin_cola
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_verde
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_azul
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_violeta
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_rosa
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_ambar
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_grafito
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_hint
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_acento
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_acento_hint
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_icono_hint_iphone
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_icono_pendiente
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_icono_hint_pc
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_icono
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_fondo
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_fondo_hint
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_animaciones
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_animaciones_hint
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_previa
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_previa_hint
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_estado_tor
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_estado_tor_hint
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_restablecer
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_muestra_suya
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_muestra_mia
import es.secureaudit.privchat.escritorio.app.recursos.fondo_none
import es.secureaudit.privchat.escritorio.app.recursos.ic_marca
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import es.secureaudit.privchat.apariencia.Acento
import es.secureaudit.privchat.apariencia.Animaciones
import es.secureaudit.privchat.apariencia.Apariencia
import es.secureaudit.privchat.apariencia.ColorBurbuja
import es.secureaudit.privchat.apariencia.Densidad
import es.secureaudit.privchat.apariencia.FormatoHora
import es.secureaudit.privchat.apariencia.FormaBurbuja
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
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_seguridad_pc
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

/**
 * Ajustes → Apariencia (escritorio e iPhone): la copia de
 * `ui/AjustesApariencia.kt` de Android (fase 3 de docs/diseno-apariencia.md,
 * §5). Arriba la muestra en vivo; luego tema, letra, densidad, forma y color de
 * las burbujas, fondo de chat por defecto, animaciones, vista previa y
 * «Restablecer», en el orden de Android. En el PC, además, cómo se dibuja la
 * ventana (ver [Dibujo]; se aplica al volver a abrir el programa).
 *
 * El tema llega por [temaActual]/[alCambiarTema], como antes; el resto se lee
 * de [LocalApariencia] y se guarda con [LocalCambiarApariencia].
 */
@Composable
internal fun AjustesAparienciaPc(temaActual: Preferencias.Tema, alCambiarTema: (Preferencias.Tema) -> Unit) {
    val a = LocalApariencia.current
    val cambiar = LocalCambiarApariencia.current

    // La muestra no va aquí: PantallaAjustes la pinta fija arriba, fuera de lo
    // que se desplaza, para ver el cambio al instante (O35, usuario 13-11).

    // Tema: Oscuro, Claro y Sistema en el orden de Android; Negro detrás.
    Tarjeta {
        TituloTarjeta(stringResource(Res.string.apariencia_tema))
        FichasOpcion(
            listOf(
                Preferencias.Tema.OSCURO to stringResource(Res.string.identity_tema_oscuro),
                Preferencias.Tema.CLARO to stringResource(Res.string.identity_tema_claro),
                Preferencias.Tema.SISTEMA to stringResource(Res.string.identity_tema_sistema),
                Preferencias.Tema.NEGRO to stringResource(Res.string.identity_tema_negro),
            ),
            temaActual,
            alCambiarTema,
        )
        Spacer(Modifier.height(6.dp))
        Pista(stringResource(Res.string.apariencia_tema_hint))
    }
    EspacioEntreTarjetas()

    Tarjeta {
        TituloTarjeta(stringResource(Res.string.apariencia_letra))
        FichasOpcion(Apariencia.LETRAS.map { it to "$it %" }, a.letra) { cambiar(a.copy(letra = it)) }
        Spacer(Modifier.height(6.dp))
        Pista(stringResource(Res.string.apariencia_letra_hint))
    }
    EspacioEntreTarjetas()

    Tarjeta {
        TituloTarjeta(stringResource(Res.string.apariencia_densidad))
        FichasOpcion(
            listOf(
                Densidad.COMODA to stringResource(Res.string.apariencia_densidad_comoda),
                Densidad.COMPACTA to stringResource(Res.string.apariencia_densidad_compacta),
            ),
            a.densidad,
        ) { cambiar(a.copy(densidad = it)) }
    }
    EspacioEntreTarjetas()

    // 24 h o a. m./p. m.: medio mundo usa uno y medio el otro (23-12-2026).
    Tarjeta {
        TituloTarjeta(stringResource(Res.string.apariencia_hora))
        FichasOpcion(
            listOf(
                FormatoHora.SISTEMA to stringResource(Res.string.apariencia_hora_sistema),
                FormatoHora.H24 to stringResource(Res.string.apariencia_hora_24),
                FormatoHora.H12 to stringResource(Res.string.apariencia_hora_12),
            ),
            a.hora,
        ) { cambiar(a.copy(hora = it)) }
        Pista(stringResource(Res.string.apariencia_hora_hint))
    }
    EspacioEntreTarjetas()

    Tarjeta {
        TituloTarjeta(stringResource(Res.string.apariencia_burbujas))
        FichasOpcion(
            listOf(
                FormaBurbuja.REDONDEADA to stringResource(Res.string.apariencia_burbuja_redondeada),
                FormaBurbuja.SUAVE to stringResource(Res.string.apariencia_burbuja_suave),
                FormaBurbuja.RECTA to stringResource(Res.string.apariencia_burbuja_recta),
                FormaBurbuja.SIN_COLA to stringResource(Res.string.apariencia_burbuja_sin_cola),
            ),
            a.burbuja,
        ) { cambiar(a.copy(burbuja = it)) }
    }
    EspacioEntreTarjetas()

    Tarjeta {
        Text(stringResource(Res.string.apariencia_acento), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        val oscuroAcento = MaterialTheme.colorScheme.background.esOscuro()
        FilaFlexible {
            for (c in Acento.entries) {
                MuestraColor(Color(c.color(oscuroAcento)), stringResource(nombreAcento(c)), a.acento == c, aro = MaterialTheme.colorScheme.onSurface, marca = Color(c.sobre(oscuroAcento))) {
                    cambiar(a.copy(acento = c))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Pista(stringResource(Res.string.apariencia_acento_hint))
    }
    EspacioEntreTarjetas()

    // El color del icono (19-11-2026), aparte del de la app. En el PC, la
    // ventana y la barra de tareas; en el iPhone, el icono del sistema.
    Tarjeta {
        Text(stringResource(Res.string.apariencia_icono), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        if (iconoAppDisponible) {
            FilaFlexible {
                for (c in Acento.entries) {
                    MuestraIcono(c, stringResource(nombreAcento(c)), a.icono == c) {
                        // Tocar el que ya está elegido lo vuelve a pedir: es el
                        // «reintentar» cuando iOS no lo dejó poner ([iconoPendiente]).
                        if (a.icono == c) aplicarIconoApp(c) else cambiar(a.copy(icono = c))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Pista(stringResource(if (enTelefono) Res.string.apariencia_icono_hint_iphone else Res.string.apariencia_icono_hint_pc))
            // El iPhone no dejó poner el elegido ([iconoPendiente]).
            if (iconoPendiente.value) {
                Spacer(Modifier.height(4.dp))
                Pista(stringResource(Res.string.apariencia_icono_pendiente))
            }
        } else {
            Pista(stringResource(Res.string.no_disponible))
        }
    }
    EspacioEntreTarjetas()

    Tarjeta {
        Text(stringResource(Res.string.apariencia_color), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        val oscuro = MaterialTheme.colorScheme.background.esOscuro()
        FilaFlexible {
            for (c in ColorBurbuja.entries) {
                MuestraColor(Color(c.colorFondo(oscuro)), stringResource(nombreColor(c)), a.colorPropio == c) {
                    cambiar(a.copy(colorPropio = c))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Pista(stringResource(Res.string.apariencia_color_hint))
    }
    EspacioEntreTarjetas()

    Tarjeta {
        Text(stringResource(Res.string.apariencia_fondo), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        FilaFlexible {
            FondoNinguno(a.fondo == null) { cambiar(a.copy(fondo = null)) }
            for (token in FondosChat.TOKENS) {
                MuestraFondo(token, token == a.fondo, tam = 52.dp) { cambiar(a.copy(fondo = token)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Pista(stringResource(Res.string.apariencia_fondo_hint))
    }
    EspacioEntreTarjetas()

    Tarjeta {
        Interruptor(stringResource(Res.string.apariencia_animaciones), a.animaciones == Animaciones.REDUCIDAS) {
            cambiar(a.copy(animaciones = if (it) Animaciones.REDUCIDAS else Animaciones.NORMALES))
        }
        Spacer(Modifier.height(6.dp))
        Pista(stringResource(Res.string.apariencia_animaciones_hint))
    }
    EspacioEntreTarjetas()

    Tarjeta {
        Interruptor(stringResource(Res.string.apariencia_previa), a.vistaPrevia) {
            cambiar(a.copy(vistaPrevia = it))
        }
        Spacer(Modifier.height(6.dp))
        Pista(stringResource(Res.string.apariencia_previa_hint))
    }
    EspacioEntreTarjetas()

    // O78: la línea del estado de Tor (bajo la barra en el iPhone, en la
    // barra de arriba en el PC).
    Tarjeta {
        Interruptor(stringResource(Res.string.apariencia_estado_tor), a.estadoTor) {
            cambiar(a.copy(estadoTor = it))
        }
        Spacer(Modifier.height(6.dp))
        Pista(stringResource(Res.string.apariencia_estado_tor_hint))
    }
    EspacioEntreTarjetas()

    // Restablecer: todo a lo de antes, tema incluido («Sistema»), como Android.
    TextButton(onClick = { cambiar(Apariencia()) }, enabled = a != Apariencia()) {
        Text(stringResource(Res.string.apariencia_restablecer))
    }

    // Cómo se dibuja la ventana (ver [Dibujo]): solo en el PC, en su propia
    // tarjeta. En el iPhone no hay Direct3D que apagar (§2.3 del diseño).
    if (!enTelefono) {
        EspacioEntreTarjetas()
        TarjetaDibujo()
    }
}

/**
 * La muestra en vivo, como la de Android: dos burbujas, la mía con respuesta,
 * una reacción y la hora, sobre el fondo elegido y con la forma, el color, la
 * densidad y la letra de ahora.
 */
@Composable
internal fun MuestraApariencia() {
    val a = LocalApariencia.current
    Surface(
        color = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .fondoDeChat(a.fondo)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(a.densidad.separacion.dp),
        ) {
            BurbujaMuestra(saliente = false, texto = stringResource(Res.string.apariencia_muestra_suya), hora = LocalApariencia.current.hora.let { es.secureaudit.p2pmsg.comun.FormatoDeHora.deMinutos(10 * 60 + 41) })
            BurbujaMuestra(
                saliente = true,
                texto = stringResource(Res.string.apariencia_muestra_mia),
                hora = LocalApariencia.current.hora.let { es.secureaudit.p2pmsg.comun.FormatoDeHora.deMinutos(10 * 60 + 42) },
                cita = stringResource(Res.string.apariencia_muestra_suya),
                reaccion = "👍",
            )
        }
    }
}

@Composable
private fun BurbujaMuestra(saliente: Boolean, texto: String, hora: String, cita: String? = null, reaccion: String? = null) {
    val densidad = LocalApariencia.current.densidad
    ConColorPropio(saliente) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = if (saliente) Alignment.End else Alignment.Start) {
            Surface(
                color = if (saliente) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = formaBurbuja(saliente),
                modifier = Modifier.widthIn(max = 260.dp),
            ) {
                Column(Modifier.padding(horizontal = densidad.burbujaH.dp, vertical = densidad.burbujaV.dp)) {
                    if (cita != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                cita,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(texto, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        hora,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
            if (reaccion != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    // TextoEmoji: en iOS Skia no encuentra la fuente de emojis y pintaría «?».
                    TextoEmoji(reaccion, 16.sp, Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilaFlexible(contenido: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { contenido() }
}

/** Un círculo del color de la burbuja; el elegido, con un aro y la marca (como Android). */
/** El icono de la app en [color]: el mismo dibujo que la ventana o el iPhone, en un cuadrado redondeado. */
@Composable
private fun MuestraIcono(color: Acento, nombre: String, elegido: Boolean, alPulsar: () -> Unit) {
    // El elegido, con un aro del color de la app SEPARADO del icono: un marco
    // pegado al icono, que es oscuro, no se veía en el tema claro (visto en el
    // simulador del iPhone el 20-11).
    Box(
        Modifier
            .size(56.dp)
            .border(
                width = 2.5.dp,
                color = if (elegido) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                shape = RoundedCornerShape(16.dp),
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = alPulsar)
            .semantics {
                contentDescription = nombre
                role = Role.RadioButton
                selected = elegido
            },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Image(
            painter = org.jetbrains.compose.resources.painterResource(recursoIcono(color)),
            contentDescription = null,
            modifier = Modifier.size(45.dp).clip(RoundedCornerShape(12.dp)),
        )
    }
}

@Composable
private fun MuestraColor(
    color: Color,
    nombre: String,
    elegido: Boolean,
    // En las muestras del color de la app (O4) el aro y la marca no pueden ser
    // `primary`: en la muestra elegida, que ES `primary`, no se verían.
    aro: Color = MaterialTheme.colorScheme.primary,
    marca: Color = MaterialTheme.colorScheme.primary,
    alPulsar: () -> Unit,
) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (elegido) 3.dp else 1.dp,
                color = if (elegido) aro else MaterialTheme.colorScheme.outline,
                shape = CircleShape,
            )
            .clickable(onClick = alPulsar)
            .semantics {
                contentDescription = nombre
                role = Role.RadioButton
                selected = elegido
            },
        contentAlignment = Alignment.Center,
    ) {
        if (elegido) IconoPc(Res.drawable.ic_marca, "", tamano = 20.dp, color = marca)
    }
}

/** «Ninguno»: el fondo del tema, sin nada encima. */
@Composable
private fun FondoNinguno(elegido: Boolean, alPulsar: () -> Unit) {
    val nombre = stringResource(Res.string.fondo_none)
    Box(
        Modifier
            .size(52.dp)
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
            .border(
                width = if (elegido) 2.dp else 1.dp,
                color = if (elegido) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = alPulsar)
            .semantics {
                contentDescription = nombre
                role = Role.RadioButton
                selected = elegido
            },
        contentAlignment = Alignment.Center,
    ) {
        if (elegido) {
            IconoPc(Res.drawable.ic_marca, "", tamano = 20.dp, color = MaterialTheme.colorScheme.primary)
        } else {
            Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** El color de la app (O4) se nombra como los de las burbujas. */
private fun nombreAcento(c: Acento): StringResource = when (c) {
    Acento.VERDE -> Res.string.apariencia_color_verde
    Acento.AZUL -> Res.string.apariencia_color_azul
    Acento.VIOLETA -> Res.string.apariencia_color_violeta
    Acento.ROSA -> Res.string.apariencia_color_rosa
    Acento.AMBAR -> Res.string.apariencia_color_ambar
}

private fun nombreColor(c: ColorBurbuja): StringResource = when (c) {
    ColorBurbuja.VERDE -> Res.string.apariencia_color_verde
    ColorBurbuja.AZUL -> Res.string.apariencia_color_azul
    ColorBurbuja.VIOLETA -> Res.string.apariencia_color_violeta
    ColorBurbuja.ROSA -> Res.string.apariencia_color_rosa
    ColorBurbuja.AMBAR -> Res.string.apariencia_color_ambar
    ColorBurbuja.GRAFITO -> Res.string.apariencia_color_grafito
}

/**
 * «Dibujar sin aceleración gráfica». Se elige al arrancar, así que el cambio
 * se aplica al volver a abrir el programa. La marca vive fuera del almacén
 * (ver [Dibujo]): se lee al abrir Ajustes.
 */
@Composable
private fun TarjetaDibujo() {
    val dibujoDisponible = AjustesDibujo.disponible
    val dibujoAlArrancar = remember { AjustesDibujo.motivo == MotivoDibujo.PEDIDO }
    var dibujoSoftware by remember { mutableStateOf(if (dibujoDisponible) AjustesDibujo.pedido() else false) }
    Tarjeta {
        EtiquetaSeccion(stringResource(Res.string.ajustes_pantalla))
        Spacer(Modifier.height(6.dp))
        Interruptor(stringResource(Res.string.dibujo_software), dibujoSoftware, enabled = dibujoDisponible) { nuevo ->
            dibujoSoftware = nuevo
            AjustesDibujo.pedir(nuevo)
        }
        Spacer(Modifier.height(6.dp))
        Pista(stringResource(Res.string.dibujo_software_hint))
        val notaDibujo = when {
            AjustesDibujo.motivo == MotivoDibujo.DE_FUERA -> Res.string.dibujo_de_fuera
            AjustesDibujo.motivo == MotivoDibujo.MAQUINA_VIRTUAL -> Res.string.dibujo_vm
            dibujoSoftware != dibujoAlArrancar -> Res.string.dibujo_reiniciar
            else -> null
        }
        if (notaDibujo != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(notaDibujo),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
