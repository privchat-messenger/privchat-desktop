package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.app.recursos.ajustes_privacidad
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.IconButton
import es.secureaudit.privchat.escritorio.app.recursos.ic_atras
import es.secureaudit.privchat.escritorio.app.recursos.volver

/**
 * **Ajustes**: una lista de grupos y, al pulsar uno, su contenido (2.22.0 /
 * 1.14.0, los mismos grupos que en Android; ver [GrupoAjustesPc]). En el PC
 * es un diálogo con «Volver» arriba; en el teléfono, una página.
 *
 * Lo que **no** está aquí, y no por olvido, está dicho en
 * `docs/diseno-multiplataforma.md`: en un PC no hay PIN ni bloqueo de la app
 * —no hay Keystore que ate el secreto a la máquina, así que un PIN corto sería
 * un diccionario contra un fichero que se puede copiar—, no hay forma honrada
 * de impedir una captura de pantalla, y no hay servicio en segundo plano que
 * vigilar porque aquí nadie mata el proceso. El grupo «Seguridad» del PC lo
 * dice en vez de quedarse vacío.
 */
@Composable
fun DialogoAjustes(
    servicios: ServiciosEscritorio,
    temaActual: Preferencias.Tema,
    alCambiarTema: (Preferencias.Tema) -> Unit,
    alAbrirPuentes: () -> Unit,
    alCerrar: () -> Unit,
    /** En el telefono va a pantalla completa, como en Android. */
    comoPagina: Boolean = false,
    /** (Telefono) Tras poner o quitar el PIN: el almacen se ha cerrado y hay que volver a entrar. */
    alCerrarSesion: () -> Unit = {},
    alDonar: () -> Unit = {},
    alVerPresentacion: () -> Unit = {},
    /** Para abrir directamente en un grupo (`--pantalla ajustes-<grupo>`, capturas y pruebas). */
    grupoInicial: GrupoAjustesPc? = null,
    /** Para abrir directamente una pantalla propia (`--pantalla ajustes-buzon` o `ajustes-malla`). */
    subpaginaInicial: SubpaginaAjustes? = null,
    /** Píxeles que bajar al abrir (solo capturas: `--pantalla=ajustes-x@1500`). */
    desplazamientoInicial: Int = 0,
) {
    // Mapas y el Monedero no tienen página de grupo: abren su pantalla (O37).
    var grupo by remember {
        mutableStateOf(grupoInicial?.takeIf { it != GrupoAjustesPc.MAPAS && it != GrupoAjustesPc.MONEDERO && it != GrupoAjustesPc.ALMACENAMIENTO })
    }
    // Mi Buzón, la Malla, Mapas o el Monedero abiertos en su pantalla, como en Android.
    var subpagina by remember {
        mutableStateOf(
            when (grupoInicial) {
                GrupoAjustesPc.MAPAS -> SubpaginaAjustes.MAPAS
                GrupoAjustesPc.MONEDERO -> SubpaginaAjustes.MONEDERO
                GrupoAjustesPc.ALMACENAMIENTO -> SubpaginaAjustes.ALMACENAMIENTO
                else -> subpaginaInicial
            },
        )
    }
    val cuerpo: @Composable () -> Unit = {
        val g = grupo
        if (g == null) {
            // El monedero no sale donde no existe (las copias de Apple, D9; o sin su biblioteca).
            ListaGruposPc(if (servicios.monedero == null) setOf(GrupoAjustesPc.MONEDERO) else emptySet()) {
                when (it) {
                    GrupoAjustesPc.MAPAS -> subpagina = SubpaginaAjustes.MAPAS
                    GrupoAjustesPc.MONEDERO -> subpagina = SubpaginaAjustes.MONEDERO
                    GrupoAjustesPc.ALMACENAMIENTO -> subpagina = SubpaginaAjustes.ALMACENAMIENTO
                    else -> grupo = it
                }
            }
        } else {
            ContenidoGrupoPc(
                g, servicios, temaActual, alCambiarTema, alAbrirPuentes, alCerrarSesion, alDonar, alVerPresentacion,
                alIrAGrupo = { grupo = it },
                alAbrirSubpagina = { subpagina = it },
            )
        }
        // El pie de Android (AjustesScreen.kt): 24 dp tras la última tarjeta.
        Spacer(Modifier.height(24.dp))
    }
    val titulo = grupo?.let { stringResource(it.titulo) } ?: stringResource(Res.string.ajustes_titulo)
    val sub = subpagina
    // En Apariencia la muestra se queda fija arriba y solo se desplazan las
    // opciones, como en Android: si bajara con ellas no se vería el cambio (O35).
    val fijo: (@Composable () -> Unit)? = if (grupo == GrupoAjustesPc.APARIENCIA) ({ MuestraApariencia() }) else null
    if (comoPagina && sub != null) {
        // Su pantalla entera, en lugar de la de Ajustes (como Android).
        ContenidoSubpagina(sub, servicios, alAbrirSubpagina = { subpagina = it }) { subpagina = null }
    } else if (comoPagina) {
        PaginaTelefono(titulo, { if (grupo != null) grupo = null else alCerrar() }) {
            Column(Modifier.fillMaxSize()) {
                if (fijo != null) Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) { fijo() }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState(desplazamientoInicial)).padding(16.dp)) { cuerpo() }
            }
        }
    } else {
        // Fase 1 de docs/diseno-apariencia.md: el marco de 640 dp con fondo `background`.
        MarcoOpcionesPc(titulo, alVolver = if (grupo != null) ({ grupo = null }) else null, alCerrar = alCerrar, desplazamientoInicial = desplazamientoInicial, fijo = fijo) { cuerpo() }
        // En el PC, la pantalla propia es una ventana encima de la de Ajustes.
        if (sub != null) ContenidoSubpagina(sub, servicios, alAbrirSubpagina = { subpagina = it }) { subpagina = null }
    }
}

/** El rótulo de una sección: desde la fase 1 es la `SectionLabel` de Android ([EtiquetaSeccion]). */
@Composable
internal fun Rotulo(texto: String) {
    EtiquetaSeccion(texto)
    Spacer(Modifier.height(6.dp))
}
