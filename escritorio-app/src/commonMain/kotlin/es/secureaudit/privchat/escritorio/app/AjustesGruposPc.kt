package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.VersionNuevaPc
import es.secureaudit.privchat.escritorio.app.recursos.ic_en_persona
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
import es.secureaudit.privchat.escritorio.app.recursos.disfraz_titulo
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
import es.secureaudit.privchat.escritorio.app.recursos.ic_monedero
import es.secureaudit.privchat.escritorio.app.recursos.monedero_titulo
import es.secureaudit.privchat.escritorio.app.recursos.monedero_ajustes_resumen
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_soporte
import es.secureaudit.privchat.escritorio.app.recursos.identity_privchat_section
import es.secureaudit.privchat.escritorio.app.recursos.volver
import es.secureaudit.privchat.escritorio.app.recursos.ic_candado
import es.secureaudit.privchat.escritorio.app.recursos.ic_escudo
import es.secureaudit.privchat.escritorio.app.recursos.ic_guardar
import es.secureaudit.privchat.escritorio.app.recursos.ic_campana
import es.secureaudit.privchat.escritorio.app.recursos.ic_paleta
import es.secureaudit.privchat.escritorio.app.recursos.ic_red
import es.secureaudit.privchat.escritorio.app.recursos.ic_lugar
import es.secureaudit.privchat.escritorio.app.recursos.ic_aviso
import es.secureaudit.privchat.escritorio.app.recursos.ic_info
import es.secureaudit.privchat.escritorio.app.recursos.ic_atras
import es.secureaudit.privchat.escritorio.app.recursos.*
import es.secureaudit.privchat.escritorio.enPrivChatLive
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_ajuste_texto
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_ajuste_titulo
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible

/**
 * Los grupos de Ajustes del escritorio y del iPhone, los mismos y en el mismo
 * orden que en Android (2.22.0 / 1.14.0, pedido del usuario: «que se
 * encuentren las cosas»). Cada uno con su icono, su nombre y una línea de lo
 * que hay dentro. Mapas, Soporte y PrivChat son una sección cada uno; los
 * demás, su fichero (AjustesAparienciaPc.kt, AjustesConexionPc.kt).
 */
enum class GrupoAjustesPc(val icono: DrawableResource, val titulo: StringResource, val resumen: StringResource) {
    SEGURIDAD(Res.drawable.ic_candado, Res.string.ajustes_grupo_seguridad, Res.string.ajustes_grupo_seguridad_resumen),
    PRIVACIDAD(Res.drawable.ic_escudo, Res.string.ajustes_grupo_privacidad, Res.string.ajustes_grupo_privacidad_resumen),
    COPIA(Res.drawable.ic_guardar, Res.string.ajustes_grupo_copia, Res.string.ajustes_grupo_copia_resumen),
    AVISOS(Res.drawable.ic_campana, Res.string.ajustes_grupo_avisos, Res.string.ajustes_grupo_avisos_resumen),
    APARIENCIA(Res.drawable.ic_paleta, Res.string.ajustes_grupo_apariencia, Res.string.ajustes_grupo_apariencia_resumen_pc),
    /** «Idioma y traducción» (docs/diseno-traduccion-chats.md §7.1, T45): con entrada propia, como en Android. */
    IDIOMA(Res.drawable.ic_texto, Res.string.trad_titulo, Res.string.trad_resumen),
    CONEXION(Res.drawable.ic_red, Res.string.ajustes_grupo_conexion, Res.string.ajustes_grupo_conexion_resumen),
    SIN_INTERNET(Res.drawable.ic_en_persona, Res.string.ajustes_grupo_sin_internet, Res.string.ajustes_grupo_sin_internet_resumen),
    MAPAS(Res.drawable.ic_lugar, Res.string.mapas_titulo, Res.string.ajustes_grupo_mapas_resumen),
    MONEDERO(Res.drawable.ic_monedero, Res.string.monedero_titulo, Res.string.monedero_ajustes_resumen),
    ALMACENAMIENTO(Res.drawable.ic_almacenamiento, Res.string.almacen_titulo, Res.string.ajustes_grupo_almacen_resumen),
    SOPORTE(Res.drawable.ic_aviso, Res.string.ajustes_soporte, Res.string.ajustes_grupo_soporte_resumen),
    PRIVCHAT(Res.drawable.ic_info, Res.string.identity_privchat_section, Res.string.ajustes_grupo_privchat_resumen),
}

/** La lista de grupos: lo primero que se ve al abrir Ajustes. */
@Composable
internal fun ListaGruposPc(ocultos: Set<GrupoAjustesPc> = emptySet(), alElegir: (GrupoAjustesPc) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        GrupoAjustesPc.entries.filter { it !in ocultos }.forEachIndexed { i, g ->
            // Medidas de `ListaGruposAjustes` en Android (AjustesScreen.kt): 16/14 y el icono de 24.
            if (i > 0) HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().clickable { alElegir(g) }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconoPc(g.icono, "", tamano = 24.dp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(g.titulo), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        // En el iPhone no hay «ventana» que dibujar: el resumen de Android (§2.3 del diseño).
                        stringResource(if (enTelefono && g == GrupoAjustesPc.APARIENCIA) Res.string.ajustes_grupo_apariencia_resumen else g.resumen),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * Seguridad en el PC: PIN, bloqueo de la app, pánico y capturas, como en
 * Android, todas «No disponible» y sin poder tocarlas.
 */
@Composable
private fun SeguridadNoDisponiblePc() {
    Tarjeta {
        EtiquetaSeccion(stringResource(Res.string.identity_pin_lock))
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(Res.string.no_disponible),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = {}, enabled = false) { Text(stringResource(Res.string.pin_poner)) }
    }
    EspacioEntreTarjetas()
    TarjetaNoDisponible(stringResource(Res.string.identity_app_lock))
    EspacioEntreTarjetas()
    TarjetaNoDisponible(stringResource(Res.string.identity_panic))
    EspacioEntreTarjetas()
    TarjetaNoDisponible(stringResource(Res.string.disfraz_titulo))
    EspacioEntreTarjetas()
    TarjetaNoDisponible(stringResource(Res.string.identity_screen_lock))
}

/**
 * Las páginas que en el iPhone se abren desde una tarjeta con «Abrir», como en
 * Android (`AjustesSinInternet.kt`): Mi Buzón y la Malla. En el PC van
 * desplegadas dentro de su tarjeta, porque hay sitio.
 */
enum class SubpaginaAjustes(val titulo: StringResource) {
    BUZON(Res.string.buzon_titulo),
    MALLA(Res.string.malla_titulo),
    MAPAS(Res.string.mapas_titulo),
    MONEDERO(Res.string.monedero_titulo),
    ALMACENAMIENTO(Res.string.almacen_titulo),
}

/**
 * Las pantallas propias, como en Android (O37 de docs/diseno-apariencia.md):
 * Mi Buzón, la Malla, Mapas y el Monedero no son una página de grupo sino su
 * pantalla, con el icono en su círculo y «Cerrar». En el iPhone ocupan la
 * pantalla; en el PC, una ventana sobre la de Ajustes.
 */
@Composable
internal fun ContenidoSubpagina(
    subpagina: SubpaginaAjustes,
    servicios: ServiciosEscritorio,
    /** Desde Almacenamiento, «Gestionar» de los mapas abre Mapas. */
    alAbrirSubpagina: (SubpaginaAjustes) -> Unit = {},
    alCerrar: () -> Unit,
) {
    when (subpagina) {
        SubpaginaAjustes.BUZON -> PantallaMiBuzon(servicios, alCerrar)
        SubpaginaAjustes.MALLA -> PantallaMalla(servicios, alCerrar)
        SubpaginaAjustes.MAPAS -> PantallaMapas(servicios, alCerrar)
        SubpaginaAjustes.MONEDERO -> PantallaMonedero(servicios, alCerrar)
        SubpaginaAjustes.ALMACENAMIENTO -> PantallaAlmacenamiento(servicios, alCerrar) { alAbrirSubpagina(SubpaginaAjustes.MAPAS) }
    }
}

/**
 * Lo que va dentro de cada grupo. Lo que pide PIN lo sigue pidiendo: vive en
 * cada sección. Desde la fase 1 de docs/diseno-apariencia.md, cada parte es una
 * tarjeta, en el orden y con los títulos de la pantalla de Android del grupo.
 */
@Composable
internal fun ContenidoGrupoPc(
    grupo: GrupoAjustesPc,
    servicios: ServiciosEscritorio,
    temaActual: Preferencias.Tema,
    alCambiarTema: (Preferencias.Tema) -> Unit,
    alAbrirPuentes: () -> Unit,
    alCerrarSesion: () -> Unit,
    alDonar: () -> Unit,
    alVerPresentacion: () -> Unit,
    /** Para «Poner un PIN» desde la copia: lleva a Seguridad. */
    alIrAGrupo: (GrupoAjustesPc) -> Unit = {},
    /** (Teléfono) Abre Mi Buzón o la Malla en su propia página. */
    alAbrirSubpagina: (SubpaginaAjustes) -> Unit = {},
) {
    when (grupo) {
        GrupoAjustesPc.SEGURIDAD -> {
            // El PIN solo existe en el teléfono (en un PC el almacén se abre con
            // la frase). En el PC, las tarjetas de `AjustesSeguridad.kt` en su
            // orden, pero «No disponible» y apagadas, sin explicar el motivo
            // (regla del usuario, 13-11).
            if (servicios.conDispositivo) {
                SeccionSeguridad(servicios, alCerrarSesion)
            } else {
                SeguridadNoDisponiblePc()
            }
        }
        GrupoAjustesPc.PRIVACIDAD -> {
            // El orden de `AjustesPrivacidad.kt`: llamadas, foto, historias. El
            // nombre visible va tras la foto (aquí vive también la foto, §9 P4).
            SeccionLlamadas(servicios)
            EspacioEntreTarjetas()
            SeccionFotoDePerfil(servicios)
            EspacioEntreTarjetas()
            SeccionNombreVisible(servicios)
            EspacioEntreTarjetas()
            SeccionHistorias(servicios)
            // «Avisarme de versiones nuevas» (O2): solo en una descarga directa.
            if (VersionNuevaPc.disponible()) {
                EspacioEntreTarjetas()
                SeccionVersionNueva(servicios)
            }
        }
        GrupoAjustesPc.COPIA -> {
            var mensajeCopia by remember { mutableStateOf<String?>(null) }
            Pista(stringResource(Res.string.ajustes_copia_aqui))
            EspacioEntreTarjetas()
            Tarjeta {
                TarjetaCopiaPc(servicios, alPonerPin = if (servicios.conDispositivo) ({ alIrAGrupo(GrupoAjustesPc.SEGURIDAD) }) else null) {
                    mensajeCopia = it
                }
                mensajeCopia?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            }
        }
        GrupoAjustesPc.AVISOS -> SeccionNotificaciones(servicios)
        GrupoAjustesPc.APARIENCIA -> {
            AjustesAparienciaPc(temaActual, alCambiarTema)
        }
        GrupoAjustesPc.IDIOMA -> SeccionIdiomaTraduccion(servicios)
        GrupoAjustesPc.CONEXION -> AjustesConexionPc(servicios, alAbrirPuentes)
        GrupoAjustesPc.SIN_INTERNET -> {
            // «En persona» y Mi Buzón, solo donde hay medio cercano.
            if (servicios.cerca.tieneMedios) {
                SeccionEnPersona(servicios.preferencias.enPersonaMinutos) { servicios.preferencias.enPersonaMinutos = it }
                EspacioEntreTarjetas()
                // Qué Bluetooth usa «En persona» en un PC (docs/diseno-bluetooth-pc.md §5).
                if (bluetoothDelPcAplica) {
                    TarjetaBluetoothPc(servicios)
                    EspacioEntreTarjetas()
                }
                // Como `AjustesSinInternet.kt`: una tarjeta con «Abrir» que lleva a
                // su pantalla, también en el PC (O37).
                TarjetaAcceso(
                    stringResource(Res.string.buzon_titulo),
                    stringResource(Res.string.buzon_ajuste_texto),
                    stringResource(Res.string.buzon_abrir),
                ) { alAbrirSubpagina(SubpaginaAjustes.BUZON) }
                EspacioEntreTarjetas()
            } else if (enPrivChatLive) {
                // PrivChat Live sin Bluetooth: no hay red local (P22) y por tanto
                // ningún medio cercano; se ven apagadas y con «No disponible».
                val noDisponible = stringResource(Res.string.no_disponible)
                TarjetaAcceso(
                    stringResource(Res.string.en_persona_ajuste_titulo),
                    stringResource(Res.string.en_persona_ajuste_texto),
                    noDisponible, activa = false,
                ) {}
                EspacioEntreTarjetas()
                TarjetaAcceso(
                    stringResource(Res.string.buzon_titulo),
                    stringResource(Res.string.buzon_ajuste_texto),
                    noDisponible, activa = false,
                ) {}
                EspacioEntreTarjetas()
            }
            TarjetaAcceso(
                stringResource(Res.string.malla_titulo),
                stringResource(Res.string.malla_ajuste_texto),
                stringResource(Res.string.malla_abrir),
            ) { alAbrirSubpagina(SubpaginaAjustes.MALLA) }
        }
        // Mapas y el Monedero abren su pantalla directamente desde la lista
        // (PantallaAjustes), como en Android: no tienen página de grupo.
        GrupoAjustesPc.MAPAS, GrupoAjustesPc.MONEDERO, GrupoAjustesPc.ALMACENAMIENTO -> {}
        GrupoAjustesPc.SOPORTE -> Tarjeta { SeccionSoporte() }
        GrupoAjustesPc.PRIVCHAT -> SeccionPrivChat(alDonar, alVerPresentacion)
    }
}
