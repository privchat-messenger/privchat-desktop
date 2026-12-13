package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.PointerMatcher
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.onClick
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.GrupoUi
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.chat.MiembroGrupoUi
import es.secureaudit.privchat.chat.SalaUi
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.directo_contactos
import es.secureaudit.privchat.escritorio.app.recursos.directo_contactos_aviso
import es.secureaudit.privchat.escritorio.app.recursos.directo_contactos_ninguno
import es.secureaudit.privchat.escritorio.app.recursos.directo_contactos_tope
import es.secureaudit.privchat.escritorio.app.recursos.directo_cortado
import es.secureaudit.privchat.escritorio.app.recursos.directo_escuchando
import es.secureaudit.privchat.escritorio.app.recursos.directo_esperando
import es.secureaudit.privchat.escritorio.app.recursos.directo_ha_terminado
import es.secureaudit.privchat.escritorio.app.recursos.directo_lleno
import es.secureaudit.privchat.escritorio.app.recursos.directo_quitado
import es.secureaudit.privchat.escritorio.app.recursos.directo_quitar
import es.secureaudit.privchat.escritorio.app.recursos.directo_sin_llamadas
import es.secureaudit.privchat.escritorio.app.recursos.directo_sin_micro
import es.secureaudit.privchat.escritorio.app.recursos.directo_terminar
import es.secureaudit.privchat.escritorio.app.recursos.directo_terminar_pregunta
import es.secureaudit.privchat.escritorio.app.recursos.directo_timbre_dentro
import es.secureaudit.privchat.escritorio.app.recursos.directo_titulo
import es.secureaudit.privchat.escritorio.app.recursos.ic_altavoz
import es.secureaudit.privchat.escritorio.app.recursos.ic_candado
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono_distorsion
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono_tachado
import es.secureaudit.privchat.escritorio.app.recursos.ic_telefono
import es.secureaudit.privchat.escritorio.app.recursos.ic_video
import es.secureaudit.privchat.escritorio.app.recursos.ic_video_tachado
import es.secureaudit.privchat.escritorio.app.recursos.llamada_altavoz
import es.secureaudit.privchat.escritorio.app.recursos.llamada_calidad
import es.secureaudit.privchat.escritorio.app.recursos.llamada_camara
import es.secureaudit.privchat.escritorio.app.recursos.llamada_cifrada
import es.secureaudit.privchat.escritorio.app.recursos.llamada_distorsion
import es.secureaudit.privchat.escritorio.app.recursos.llamada_silenciar
import es.secureaudit.privchat.escritorio.app.recursos.miembro_sin_nombre
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible
import es.secureaudit.privchat.escritorio.app.recursos.opciones
import es.secureaudit.privchat.escritorio.app.recursos.sala_activar_boton
import es.secureaudit.privchat.escritorio.app.recursos.sala_activar_texto
import es.secureaudit.privchat.escritorio.app.recursos.sala_activar_titulo
import es.secureaudit.privchat.escritorio.app.recursos.sala_ahora_no
import es.secureaudit.privchat.escritorio.app.recursos.sala_ahora_no_dicho
import es.secureaudit.privchat.escritorio.app.recursos.sala_ajuste
import es.secureaudit.privchat.escritorio.app.recursos.sala_ajuste_desc
import es.secureaudit.privchat.escritorio.app.recursos.sala_auriculares
import es.secureaudit.privchat.escritorio.app.recursos.sala_contador
import es.secureaudit.privchat.escritorio.app.recursos.sala_contador_oyentes
import es.secureaudit.privchat.escritorio.app.recursos.sala_cuelga_primero
import es.secureaudit.privchat.escritorio.app.recursos.sala_dar_palabra
import es.secureaudit.privchat.escritorio.app.recursos.sala_empezar
import es.secureaudit.privchat.escritorio.app.recursos.sala_empezar_directo
import es.secureaudit.privchat.escritorio.app.recursos.sala_empezar_titulo
import es.secureaudit.privchat.escritorio.app.recursos.sala_empezar_voz
import es.secureaudit.privchat.escritorio.app.recursos.sala_sin_camara
import es.secureaudit.privchat.escritorio.app.recursos.close
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_boton
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_dejar
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_compartiendo
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_titulo
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_ventana
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_ventana_sub
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_toda
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_toda_n
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_toda_sub
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_aviso_ventana
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_aviso_toda
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_empezar
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_arrastra
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_de
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_comparte
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_pestana_pantallas
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_pestana_ventanas
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_zona
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_minimizada
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_aviso_ventana_sola
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_pausada
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_lo_que_ven
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_actualizando
import es.secureaudit.privchat.escritorio.app.recursos.sala_mostrar_camaras
import es.secureaudit.privchat.escritorio.app.recursos.sala_ocultar_camaras
import es.secureaudit.privchat.escritorio.app.recursos.sala_personas
import es.secureaudit.privchat.escritorio.app.recursos.sala_vista
import es.secureaudit.privchat.escritorio.app.recursos.sala_vista_automatica
import es.secureaudit.privchat.escritorio.app.recursos.sala_vista_mosaico
import es.secureaudit.privchat.escritorio.app.recursos.sala_vista_habla
import es.secureaudit.privchat.escritorio.app.recursos.sala_toca_ver_camara
import es.secureaudit.privchat.escritorio.app.recursos.sala_camara_llegando
import es.secureaudit.privchat.escritorio.app.recursos.sala_oyente_como_hablar
import es.secureaudit.privchat.escritorio.app.recursos.sala_ayuda_mostrar
import es.secureaudit.privchat.escritorio.app.recursos.sala_ayuda_ocultar
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_ampliar
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_tapada
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_tapada_iphone
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_aviso_iphone
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_deja
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_no_se_pudo
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_tuya
import es.secureaudit.privchat.escritorio.app.recursos.ic_pantalla
import es.secureaudit.privchat.escritorio.app.recursos.sala_camara_no_disponible
import es.secureaudit.privchat.escritorio.app.recursos.sala_camaras_completas
import es.secureaudit.privchat.escritorio.app.recursos.sala_linea_video_terminada
import es.secureaudit.privchat.escritorio.app.recursos.sala_linea_video_mia
import es.secureaudit.privchat.escritorio.app.recursos.sala_linea_video_empezada
import es.secureaudit.privchat.escritorio.app.recursos.sala_empezar_video
import es.secureaudit.privchat.escritorio.app.recursos.sala_entrar
import es.secureaudit.privchat.escritorio.app.recursos.sala_error_conectar
import es.secureaudit.privchat.escritorio.app.recursos.sala_error_cortada
import es.secureaudit.privchat.escritorio.app.recursos.sala_error_fuera
import es.secureaudit.privchat.escritorio.app.recursos.sala_error_preparar
import es.secureaudit.privchat.escritorio.app.recursos.sala_error_quitado
import es.secureaudit.privchat.escritorio.app.recursos.sala_error_sin_micro
import es.secureaudit.privchat.escritorio.app.recursos.sala_error_sin_permiso
import es.secureaudit.privchat.escritorio.app.recursos.sala_error_solo_lectura
import es.secureaudit.privchat.escritorio.app.recursos.sala_esperando
import es.secureaudit.privchat.escritorio.app.recursos.sala_esperando_version
import es.secureaudit.privchat.escritorio.app.recursos.sala_estado_conectando
import es.secureaudit.privchat.escritorio.app.recursos.sala_estado_escuchando
import es.secureaudit.privchat.escritorio.app.recursos.sala_estado_micro_cerrado
import es.secureaudit.privchat.escritorio.app.recursos.sala_estado_pide_palabra
import es.secureaudit.privchat.escritorio.app.recursos.sala_estado_reconectando
import es.secureaudit.privchat.escritorio.app.recursos.sala_estado_sin_sesion
import es.secureaudit.privchat.escritorio.app.recursos.sala_ha_salido
import es.secureaudit.privchat.escritorio.app.recursos.sala_hablar
import es.secureaudit.privchat.escritorio.app.recursos.sala_hay_sitio
import es.secureaudit.privchat.escritorio.app.recursos.sala_linea_directo
import es.secureaudit.privchat.escritorio.app.recursos.sala_linea_directo_mia
import es.secureaudit.privchat.escritorio.app.recursos.sala_linea_directo_terminado
import es.secureaudit.privchat.escritorio.app.recursos.sala_linea_empezada
import es.secureaudit.privchat.escritorio.app.recursos.sala_linea_mia
import es.secureaudit.privchat.escritorio.app.recursos.sala_linea_terminada
import es.secureaudit.privchat.escritorio.app.recursos.sala_llena
import es.secureaudit.privchat.escritorio.app.recursos.sala_mantener
import es.secureaudit.privchat.escritorio.app.recursos.sala_mantener_boton
import es.secureaudit.privchat.escritorio.app.recursos.sala_no_caben_mas
import es.secureaudit.privchat.escritorio.app.recursos.sala_oir_otra_vez
import es.secureaudit.privchat.escritorio.app.recursos.sala_pasar_a_escuchar
import es.secureaudit.privchat.escritorio.app.recursos.sala_pasar_a_escuchar_texto
import es.secureaudit.privchat.escritorio.app.recursos.sala_pedir_palabra
import es.secureaudit.privchat.escritorio.app.recursos.sala_pide_palabra
import es.secureaudit.privchat.escritorio.app.recursos.sala_quitar
import es.secureaudit.privchat.escritorio.app.recursos.sala_quitar_palabra
import es.secureaudit.privchat.escritorio.app.recursos.sala_retirar_peticion
import es.secureaudit.privchat.escritorio.app.recursos.perfil_ver
import es.secureaudit.privchat.escritorio.app.recursos.sala_barra_en_curso
import es.secureaudit.privchat.escritorio.app.recursos.sala_barra_llamada
import es.secureaudit.privchat.escritorio.app.recursos.sala_chat
import es.secureaudit.privchat.escritorio.app.recursos.sala_minimizar
import es.secureaudit.privchat.escritorio.app.recursos.sala_salir
import es.secureaudit.privchat.escritorio.app.recursos.sala_volver
import es.secureaudit.privchat.escritorio.app.recursos.ic_chat_burbuja
import es.secureaudit.privchat.escritorio.app.recursos.ic_reducir
import es.secureaudit.privchat.escritorio.app.recursos.sala_se_ha_unido
import es.secureaudit.privchat.escritorio.app.recursos.sala_se_ve
import es.secureaudit.privchat.escritorio.app.recursos.sala_silenciado_para_mi
import es.secureaudit.privchat.escritorio.app.recursos.sala_silenciar_para_mi
import es.secureaudit.privchat.escritorio.app.recursos.sala_sin_micro_hablar
import es.secureaudit.privchat.escritorio.app.recursos.sala_sin_palabra
import es.secureaudit.privchat.escritorio.app.recursos.sala_sin_sitio
import es.secureaudit.privchat.escritorio.app.recursos.sala_solo
import es.secureaudit.privchat.escritorio.app.recursos.sala_solo_escuchas
import es.secureaudit.privchat.escritorio.app.recursos.sala_solo_puedes_escuchar
import es.secureaudit.privchat.escritorio.app.recursos.sala_tienes_palabra
import es.secureaudit.privchat.escritorio.app.recursos.sala_timbre_dentro
import es.secureaudit.privchat.escritorio.app.recursos.sala_timbre_entrante
import es.secureaudit.privchat.escritorio.app.recursos.sala_timbre_video_dentro
import es.secureaudit.privchat.escritorio.app.recursos.sala_timbre_video_entrante
import es.secureaudit.privchat.escritorio.app.recursos.sala_timbre_resto
import es.secureaudit.privchat.escritorio.app.recursos.sala_timbre_titulo
import es.secureaudit.privchat.escritorio.app.recursos.sala_tu
import es.secureaudit.privchat.escritorio.app.recursos.sala_unirse
import es.secureaudit.privchat.escritorio.app.recursos.sala_ya_terminada
import es.secureaudit.privchat.llamada.ClaseSala
import es.secureaudit.privchat.llamada.CamaraSala
import es.secureaudit.privchat.llamada.FuentePantalla
import es.secureaudit.privchat.llamada.DisponibilidadLlamada
import es.secureaudit.privchat.llamada.EntrarSala
import es.secureaudit.privchat.llamada.EstadoEnlace
import es.secureaudit.privchat.llamada.EstadoSala
import es.secureaudit.privchat.llamada.EventoSala
import es.secureaudit.privchat.llamada.FinSala
import es.secureaudit.privchat.llamada.GestorSala
import es.secureaudit.privchat.llamada.PedirPalabra
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/*
 * La «sala de voz»: la llamada de grupo, y desde la fase 3 sus oyentes, «pedir
 * la palabra» y el directo para un grupo o para contactos
 * (docs/diseno-llamadas-grupo-y-directos.md §10, §14.1–§14.6 y §5.5). Solo voz:
 * el vídeo en sala es de otra fase.
 *
 * Aquí está toda la interfaz, común al PC y al iPhone: la capa que tapa la
 * app mientras se está en una sala, la tarjeta del chat, el botón de la
 * cabecera, la fila de los ajustes del grupo y los diálogos (activar, empezar,
 * timbre y avisos). El núcleo es `GestorSala`; aquí no se decide nada del cable.
 */

/** El aro de quien habla: el verde del tiempo de la llamada 1:1. */
internal val VerdeHablaPc = Color(0xFF6EE7A0)

/** El timbre se retira solo: lo mismo que el gestor espera a que alguien conteste a un «Unirse». */
private const val PLAZO_TIMBRE_MS = 45_000L

/** Lo que dura la línea de «se ha unido», como el aviso del micro del chat. */
private const val LINEA_MS = 4_000L

/**
 * Lo que se espera tras soltar la barra espaciadora antes de cerrar el micro.
 * La repetición de tecla del sistema no es igual en todas partes: Windows
 * repite solo bajadas, pero X11 manda **subida y bajada pegadas** por cada
 * repetición. Con este margen una subida seguida de su bajada no cierra nada;
 * y de paso no se corta la última sílaba.
 */
private const val GRACIA_TECLA_MS = 120L

/** Un aviso de la sala: su cadena y, si lo lleva, lo que va en su hueco. Se resuelve al pintar. */
internal data class AvisoSalaPc(val texto: StringResource, val hueco: String? = null)

/** Un timbre que está sonando: quién llama, a qué sala y de qué grupo. */
internal data class TimbreSalaPc(val groupId: String, val idSala: String, val de: String, val conVideo: Boolean = false)

/** La línea que se va sola; [cuando] hace que dos eventos iguales seguidos vuelvan a contar su tiempo. */
internal data class LineaSalaPc(val evento: EventoSala, val cuando: Long)

/** «Empezar» o «Unirse» pedidos desde la cabecera, la tarjeta o el timbre: lo ejecuta [CapaSala]. */
internal class PeticionSalaPc(val groupId: String, val accion: () -> EntrarSala)

/**
 * Lo que comparten la cabecera del grupo, la tarjeta del chat, los ajustes del
 * grupo y la capa de la sala. Va aparte de todos ellos por tres motivos:
 *
 * - `GestorSala` tiene **un** hueco para quien escucha (`alCambiar`), y el
 *   estado lo necesitan a la vez la capa (para pintarse) y la tarjeta y la
 *   cabecera (para saber si ya estoy dentro).
 * - El gestor publica `Terminada` y, acto seguido, `Libre`: quien solo mire el
 *   último estado no ve nunca el motivo. Por eso el aviso del final se apunta
 *   aquí, dentro de la propia llamada del gestor.
 * - Cada aviso y cada diálogo tiene **un** hueco: pulsar cuatro veces no apila
 *   cuatro diálogos (la persona impaciente).
 *
 * Solo hay una sesión abierta a la vez, y [CapaSala] lo deja como estaba al
 * cerrarse. El gestor llama fuera del hilo de la interfaz: todo lo de aquí es
 * estado observable, que admite escribirse desde cualquier hilo.
 */
internal object SalasPc {
    var estado by mutableStateOf<EstadoSala>(EstadoSala.Libre)

    /** Hay un «Empezar» o un «Unirse» en marcha: los botones se apagan mientras tanto. */
    var entrando by mutableStateOf(false)
    var peticion by mutableStateOf<PeticionSalaPc?>(null)

    var aviso by mutableStateOf<AvisoSalaPc?>(null)

    /** Las llamadas están apagadas en Ajustes: el aviso de siempre, con «Encender». */
    var apagadas by mutableStateOf(false)

    /** El grupo para el que se enseña el aviso de riesgos de §14.1, o null. */
    var consentimiento by mutableStateOf<String?>(null)

    /** El grupo para el que se enseña el diálogo «Empezar» de §14.2, o null. */
    var empezando by mutableStateOf<String?>(null)
    var timbre by mutableStateOf<TimbreSalaPc?>(null)
    var linea by mutableStateOf<LineaSalaPc?>(null)

    /** Se está eligiendo a quién avisar de un directo para contactos (§14.5). */
    var eligiendoDirecto by mutableStateOf(false)

    /**
     * La sala sigue, pero su pantalla está **recogida en una barra** arriba, para usar la app debajo (escribir en el
     * chat del grupo sin colgar). Se despliega con la barra. No se recuerda de una sala a otra.
     */
    var minimizada by mutableStateOf(false)

    /** En una ventana ancha del PC: el chat de la sala abierto **a su lado**, sin recogerla. */
    var conChat by mutableStateOf(false)

    /** «Llevo auriculares» y el silencio a mano de la sala del PC (§5.5): los usan su pantalla y su barra. No pasan de una sala a otra. */
    var auriculares by mutableStateOf(false)
    var silencioAMano by mutableStateOf(false)

    private fun soltarLoDeLaSala() {
        minimizada = false
        conChat = false
        auriculares = false
        silencioAMano = false
    }

    /** Al abrir y al cerrar la sesión: nada de la anterior se queda colgando. */
    fun reiniciar(inicial: EstadoSala) {
        soltarLoDeLaSala()
        estado = inicial
        entrando = false
        peticion = null
        aviso = null
        apagadas = false
        consentimiento = null
        empezando = null
        timbre = null
        linea = null
        eligiendoDirecto = false
    }

    /** Lo llama el gestor, fuera del hilo de la interfaz. */
    fun alCambiar(e: EstadoSala) {
        if (e is EstadoSala.Terminada) {
            // Aquí y no al pintar: detrás de este estado viene `Libre` sin pausa.
            avisoDeFin(e)?.let { aviso = it }
            linea = null
        }
        // Ya dentro de una sala, un timbre que siguiera en pantalla sobra.
        if (e is EstadoSala.Activa) timbre = null
        // Fuera de la sala no queda nada recogido ni abierto a su lado: la siguiente empieza a pantalla entera.
        if (e !is EstadoSala.Activa) soltarLoDeLaSala()
        estado = e
    }

    fun alEvento(ev: EventoSala) {
        linea = LineaSalaPc(ev, ahoraMs())
    }

    fun alTimbre(groupId: String, idSala: String, de: String, conVideo: Boolean = false) {
        timbre = TimbreSalaPc(groupId, idSala, de, conVideo)
    }

    /** Si ahora mismo estoy en la sala [idSala]. */
    fun dentroDe(idSala: String): Boolean {
        val e = estado
        return e is EstadoSala.Activa && e.idSala.equals(idSala, ignoreCase = true)
    }

    /** Pide entrar. Si ya hay una petición en marcha o ya estoy en una sala, no hace nada. */
    fun pedir(groupId: String, accion: () -> EntrarSala) {
        if (entrando || peticion != null || estado is EstadoSala.Activa) return
        entrando = true
        peticion = PeticionSalaPc(groupId, accion)
    }

    /** Lo que contestó el gestor; null si la llamada al gestor reventó. Cada caso, su texto. */
    fun alResultado(groupId: String, r: EntrarSala?) {
        peticion = null
        entrando = false
        when (r) {
            // Dentro: la pantalla de la sala ya se ha abierto sola.
            EntrarSala.HECHO, EntrarSala.YA_DENTRO -> {}
            EntrarSala.EN_OTRA_LLAMADA -> { aviso = AvisoSalaPc(Res.string.sala_cuelga_primero) }
            EntrarSala.SIN_ACTIVAR -> { consentimiento = groupId }
            EntrarSala.SOLO_LECTURA -> { aviso = AvisoSalaPc(Res.string.sala_error_solo_lectura) }
            EntrarSala.FUERA_DEL_GRUPO -> { aviso = AvisoSalaPc(Res.string.sala_error_fuera) }
            EntrarSala.SIN_PERMISO -> { aviso = AvisoSalaPc(Res.string.sala_error_sin_permiso) }
            EntrarSala.SIN_MICRO -> { aviso = AvisoSalaPc(Res.string.directo_sin_micro) }
            EntrarSala.SIN_CONTACTOS -> { aviso = AvisoSalaPc(Res.string.directo_contactos_ninguno) }
            EntrarSala.SIN_LLAMADAS -> { aviso = AvisoSalaPc(Res.string.directo_sin_llamadas) }
            // No se llegó ni a preguntar: es lo que dice «no se ha podido preparar».
            null -> { aviso = AvisoSalaPc(Res.string.sala_error_preparar) }
        }
    }

    /**
     * El teléfono de la cabecera del grupo (§14.2), por orden: las llamadas
     * apagadas en Ajustes, el grupo sin activar, una llamada viva a la que
     * unirse y, si no hay ninguna, «Empezar».
     */
    fun pulsarLlamar(servicios: ServiciosEscritorio, grupo: GrupoUi, salaActiva: SalaUi?) {
        if (entrando || estado is EstadoSala.Activa) return
        val gid = grupo.groupId
        if (!servicios.preferencias.recibirLlamadas) {
            apagadas = true
        } else if (!grupo.llamadasActivas) {
            consentimiento = gid
        } else if (salaActiva != null && !dentroDe(salaActiva.idSala)) {
            val idSala = salaActiva.idSala
            val preguntarA = listOfNotNull(salaActiva.autor)
            // A un directo se entra a escuchar a quien lo emite.
            val directoDe = if (salaActiva.directo) salaActiva.autor else null
            pedir(gid) { servicios.salas.unirse(gid, idSala, preguntarA, directoDe) }
        } else {
            empezando = gid
        }
    }

    private fun avisoDeFin(e: EstadoSala.Terminada): AvisoSalaPc? {
        // Un directo no es «la llamada»: cada final suyo, con su texto.
        val directo = e.clase != ClaseSala.LLAMADA
        return when (e.motivo) {
        FinSala.TERMINADA -> AvisoSalaPc(if (directo) Res.string.directo_ha_terminado else Res.string.sala_ya_terminada)
        FinSala.LLENA -> AvisoSalaPc(if (directo) Res.string.directo_lleno else Res.string.sala_llena, e.tope.toString())
        FinSala.EXPULSADO -> AvisoSalaPc(if (directo) Res.string.directo_quitado else Res.string.sala_error_quitado)
        FinSala.FUERA_DEL_GRUPO -> AvisoSalaPc(Res.string.sala_error_fuera)
        FinSala.SOLO_LECTURA -> AvisoSalaPc(Res.string.sala_error_solo_lectura)
        FinSala.SIN_TOR -> AvisoSalaPc(Res.string.sala_error_preparar)
        FinSala.CORTADA -> AvisoSalaPc(if (directo) Res.string.directo_cortado else Res.string.sala_error_cortada)
        FinSala.SOLO -> AvisoSalaPc(Res.string.sala_solo)
        // He salido yo: no hay nada que contar. (Sin `else` a propósito: un
        // motivo nuevo en el gestor tiene que traer aquí su texto.)
        FinSala.SALIDA -> null
        }
    }
}

/**
 * La última tarjeta de llamada que sigue viva en el chat y a la que se puede
 * entrar: a la que se une el teléfono de la cabecera. Una de otra persona
 * vale siempre (se le pregunta a ella). Una mía, solo si [puedoVolver]: salí
 * dejando a alguien dentro y el gestor recuerda a quién preguntar. Si no, no
 * hay a quién, y una tarjeta mía que se quedó viva (la app se cerró a mitad)
 * no dejaría empezar otra llamada hasta que caducara.
 *
 * Tampoco vale una a la que ya quise unirme y **nadie contestó**
 * ([sinRespuesta], O213): no se sabe si sigue, así que su tarjeta sigue
 * ofreciendo «Unirse», pero el teléfono de la cabecera ofrece empezar otra en
 * vez de volver a meterme en una sala donde no contesta nadie.
 */
internal fun salaAjenaActiva(
    mensajes: List<MessageUi>,
    puedoVolver: (String) -> Boolean = { false },
    sinRespuesta: (String) -> Boolean = { false },
): SalaUi? {
    val ahora = ahoraMs()
    return mensajes.lastOrNull { m ->
        m.sala?.let { (it.autor != null || puedoVolver(it.idSala)) && it.activa(ahora) && !sinRespuesta(it.idSala) } == true
    }?.sala
}

/**
 * El nombre de alguien de un grupo, como en el resto del chat: el local del
 * contacto o el «Miembro xxxx» que ya trae la lista del grupo. No viaja ningún
 * nombre.
 */
@Composable
internal fun nombreEnSala(grupo: GrupoUi?, contactos: List<ContactUi>, peerId: String): String =
    grupo?.miembros?.firstOrNull { it.peerId == peerId }?.nombre
        ?: contactos.firstOrNull { it.peerId == peerId }?.name
        ?: stringResource(Res.string.miembro_sin_nombre, peerId.take(8))

/**
 * La capa de las salas, encima de la app como la de la llamada 1:1
 * ([CapaLlamada]): escucha al gestor, pinta la sala mientras estoy en una y
 * lleva los diálogos que se piden desde la cabecera, la tarjeta y los ajustes.
 *
 * @param bloqueada con la app bloqueada no sale ningún diálogo: van por encima
 *   de todo y enseñarían nombres de personas y de grupos sobre la pantalla del
 *   PIN (§14.3). El timbre sigue contando su plazo y aparece si se desbloquea a tiempo.
 * @param pantallaDePrueba `sala-<cuál>`: la pantalla de la sala con gente de la
 *   demostración, para verla y capturarla sin Tor ni llamada ([salaDeDemo]). Como
 *   las demás pantallas de prueba: solo llega con `--estrenar` en el simulador
 *   (o con el modo de capturas del PC), nunca en una app instalada.
 */
@Composable
internal fun CapaSala(servicios: ServiciosEscritorio, bloqueada: Boolean = false, pantallaDePrueba: String? = null) {
    DisposableEffect(servicios) {
        val g = servicios.salas
        SalasPc.reiniciar(g.estado)
        g.alCambiar = { SalasPc.alCambiar(it) }
        g.alEvento = { SalasPc.alEvento(it) }
        g.alTimbre = { groupId, idSala, de, conVideo -> SalasPc.alTimbre(groupId, idSala, de, conVideo) }
        onDispose {
            g.alCambiar = null
            g.alEvento = null
            g.alTimbre = null
            SalasPc.reiniciar(EstadoSala.Libre)
        }
    }
    // «Empezar» y «Unirse» se ejecutan aquí y no donde se pulsan: la tarjeta
    // del chat puede salir de la pantalla (y su ámbito con ella) antes de que
    // el gestor conteste, y la respuesta trae a veces un aviso que enseñar.
    val peticion = SalasPc.peticion
    LaunchedEffect(peticion) {
        val p = peticion ?: return@LaunchedEffect
        val r = withContext(Dispatchers.IO) { runCatching { p.accion() }.getOrNull() }
        SalasPc.alResultado(p.groupId, r)
    }
    // El timbre se va solo.
    val timbre = SalasPc.timbre
    LaunchedEffect(timbre) {
        if (timbre != null) {
            delay(PLAZO_TIMBRE_MS)
            if (SalasPc.timbre == timbre) SalasPc.timbre = null
        }
    }
    val e = SalasPc.estado
    // Compartir pantalla se corta sola al bloquearse la app (bloque 6, §2.6 de la nota).
    val comparto = (e as? EstadoSala.Activa)?.pantalla == true
    LaunchedEffect(bloqueada, comparto) {
        if (bloqueada && comparto) withContext(Dispatchers.IO) { runCatching { servicios.salas.pantalla(null) } }
    }
    if (e is EstadoSala.Activa) {
        SalaConSuChatPc(servicios, e, bloqueada)
    } else if (pantallaDePrueba == "sala-barra" || pantallaDePrueba == "sala-con-chat" || pantallaDePrueba == "sala-entera") {
        // La sala con su botón «Chat» y sus dos formas nuevas, con la gente de la demostración: entera, recogida en la
        // barra, y con el chat al lado (en el teléfono no cabe al lado: pasa a la barra).
        val contactos = servicios.engine.state.collectAsState().value.contacts.filter { !it.esPropio }.map { it.peerId }
        val grupo by produceState("", contactos.size >= 3) {
            value = withContext(Dispatchers.IO) { runCatching { grupoDeDemoParaLaSala(servicios) }.getOrDefault("") }
        }
        val desde = remember { ahoraMs() - 754_000 }
        if (grupo.isNotEmpty()) {
            salaDeDemo("llamada", servicios.engine.peerId, grupo, contactos, desde)?.let { demo ->
                LaunchedEffect(pantallaDePrueba) {
                    when (pantallaDePrueba) {
                        "sala-barra" -> {
                            ChatPedido.id = grupo
                            SalasPc.minimizada = true
                        }
                        "sala-con-chat" -> SalasPc.conChat = true
                        else -> {}
                    }
                }
                SalaConSuChatPc(servicios, demo, bloqueada)
            }
        }
    } else if (pantallaDePrueba?.startsWith("sala-") == true && !bloqueada) {
        val contactos = servicios.engine.state.collectAsState().value.contacts.filter { !it.esPropio }.map { it.peerId }
        // El grupo de la demostración (se crea si no lo hay): fuera del hilo que pinta, y cuando ya hay contactos.
        val grupo by produceState("", contactos.size >= 3) {
            value = withContext(Dispatchers.IO) { runCatching { grupoDeDemoParaLaSala(servicios) }.getOrDefault("") }
        }
        val desde = remember { ahoraMs() - 754_000 }
        if (grupo.isNotEmpty()) {
            salaDeDemo(pantallaDePrueba.removePrefix("sala-"), servicios.engine.peerId, grupo, contactos, desde)?.let { demo ->
                // Las cámaras de la demostración son dibujos: no hay vídeo que enseñar sin una llamada de verdad.
                val imagenes = remember(demo.idSala) {
                    (listOf(servicios.engine.peerId) + contactos).mapIndexed { i, id -> id to imagenDeDemoVideo(i) }.toMap()
                }
                // Con «Chat» (y «Minimizar» en el PC) como en una sala de verdad (02-12: en las capturas del Mac no salía y en la
                // app de Windows sí). En la demostración no hacen nada.
                PantallaSalaPc(servicios, demo, imagenes, alChat = {}, alMinimizar = if (enTelefono) null else ({}))
            }
        }
    }
    if (bloqueada) return
    val hayDialogo = SalasPc.aviso != null || SalasPc.apagadas || SalasPc.consentimiento != null ||
        SalasPc.empezando != null || SalasPc.timbre != null || SalasPc.eligiendoDirecto
    // Aparte, para no repintar esta capa con cada refresco del motor cuando no hay nada que enseñar.
    if (hayDialogo) DialogosSalaPc(servicios)
}

/**
 * Una sala de mentira con la gente de la demostración, para las pantallas de
 * prueba (`--pantalla=sala-<cuál>`): no hay enlaces ni audio, solo el estado
 * que el gestor publicaría. [cual]: `llamada` (todos hablan), `oyentes` (hablo
 * yo, dos escuchan y uno pide la palabra), `escuchando` (escucho yo),
 * `directo-emisor`, `directo-oyente` (con la palabra dada) y
 * `directo-contacto` (escucho el directo de un contacto: solo se le ve a él).
 */
internal fun salaDeDemo(cual: String, yo: String, grupo: String, contactos: List<String>, desdeMs: Long): EstadoSala.Activa? {
    if (contactos.size < 3) return null
    fun p(
        i: Int, estado: EstadoEnlace = EstadoEnlace.EN_CURSO, habla: Boolean = true, hablando: Boolean = false, pide: Boolean = false,
        camara: Boolean = false, sinVideo: Boolean = false, sinRecibir: Boolean = false,
    ) =
        es.secureaudit.privchat.llamada.ParticipanteSala(
            // Más gente que contactos de la demostración (la sala de nueve): ids inventados, uno por persona.
            if (cual == "nueve") contactos.getOrNull(i) ?: (0x10000000L + i * 0x1234567L).toString(16).padEnd(32, '0') else contactos[i % contactos.size],
            estado, hablando = hablando, silenciadoParaMi = false,
            bufferMs = 360, ocultadasPorMil = 12, caminos = if (estado == EstadoEnlace.EN_CURSO) 2 else 0,
            hablante = habla, pidePalabra = pide, camara = camara, videoNoDisponible = sinVideo, camaraSinRecibir = sinRecibir,
        )
    fun activa(
        gente: List<es.secureaudit.privchat.llamada.ParticipanteSala>, clase: ClaseSala = ClaseSala.LLAMADA, emisor: String? = null,
        hablo: Boolean = true, pido: Boolean = false, tengo: Boolean = false, puedoPedir: Boolean = false, puedoEscuchar: Boolean = false,
    ) = EstadoSala.Activa(
        if (clase == ClaseSala.DIRECTO_CONTACTOS) "" else grupo, "0123456789abcdef0123456789abcdef", desdeMs, esperando = false,
        participantes = gente, silenciado = false, distorsion = false, altavoz = false,
        clase = clase, emisor = emisor, soyEmisor = emisor == yo, hablo = hablo, pidoPalabra = pido, tengoPalabra = tengo,
        puedoPedirPalabra = puedoPedir, puedoPasarAEscuchar = puedoEscuchar,
    )
    return when (cual) {
        "llamada" -> activa(listOf(p(0, hablando = true), p(1), p(2, EstadoEnlace.RECONECTANDO)), puedoEscuchar = true)
        "oyentes" -> activa(listOf(p(0, hablando = true), p(1, habla = false), p(2, habla = false, pide = true)), puedoEscuchar = true)
        "escuchando" -> activa(listOf(p(0, hablando = true), p(1), p(2, EstadoEnlace.ESCUCHA, habla = false)), hablo = false, puedoPedir = true)
        "directo-emisor" -> activa(listOf(p(0, habla = false), p(1, habla = false, pide = true), p(2, hablando = true)), ClaseSala.DIRECTO_GRUPO, emisor = yo)
        "directo-oyente" -> activa(
            listOf(p(0, hablando = true), p(1, EstadoEnlace.ESCUCHA, habla = false), p(2, EstadoEnlace.ESCUCHA, habla = false)),
            ClaseSala.DIRECTO_GRUPO, emisor = contactos[0], hablo = false, tengo = true, puedoPedir = true,
        )
        "directo-contacto" -> activa(listOf(p(0, hablando = true)), ClaseSala.DIRECTO_CONTACTOS, emisor = contactos[0], hablo = false)
        // Fase 4: videollamada con mi cámara y dos más, y alguien sin cámara; y el tope alcanzado con una que este aparato no pinta.
        "video" -> activa(listOf(p(0, hablando = true, camara = true), p(1, camara = true), p(2)), puedoEscuchar = true)
            .copy(conVideo = true, videoDisponible = true, camara = true, camaras = 3)
        "video-lleno" -> activa(
            listOf(p(0, hablando = true, camara = true), p(1, camara = true), p(2, camara = true, sinVideo = true), p(3, camara = true)),
            puedoEscuchar = true,
        ).copy(conVideo = true, videoDisponible = true, camara = false, camaras = 4, puedoEncenderCamara = false)
        // 01-12-2026: nueve en la sala (las capturas de las páginas y del tope por quien mira). Mi cámara y cuatro que recibo;
        // una encendida que no recibo («Toca para ver su cámara»); dos sin cámara; una escuchando.
        "nueve" -> activa(
            listOf(
                p(0, hablando = true, camara = true), p(1, camara = true), p(2, camara = true), p(3, camara = true, sinRecibir = true),
                p(4), p(5, camara = true), p(6, habla = false), p(7),
            ),
            puedoEscuchar = true,
        ).copy(conVideo = true, videoDisponible = true, camara = true, camaras = 6, puedoEncenderCamara = false)
        else -> null
    }
}

/** Los diálogos de las salas, uno por hueco de [SalasPc]. */
@Composable
private fun DialogosSalaPc(servicios: ServiciosEscritorio) {
    val estadoMotor by servicios.engine.state.collectAsState()
    val ambito = rememberCoroutineScope()

    if (SalasPc.apagadas) {
        // El aviso que ya usa el chat 1:1 (`llamadas_chat_apagadas`), con su «Encender».
        DialogoLlamadasChat(
            nombre = "",
            disponibilidad = DisponibilidadLlamada.APAGADAS,
            alCerrar = { SalasPc.apagadas = false },
            alActivar = { SalasPc.apagadas = false },
            alEncender = {
                SalasPc.apagadas = false
                servicios.recibirLlamadas(true)
            },
        )
    }

    SalasPc.consentimiento?.let { gid ->
        // §14.1: el aviso de riesgos. Activar es local y no llama a nadie.
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { SalasPc.consentimiento = null },
            title = { Text(stringResource(Res.string.sala_activar_titulo, estadoMotor.grupo(gid)?.nombre.orEmpty())) },
            text = {
                // El texto es largo: en un teléfono pequeño no cabe sin desplazarse.
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(stringResource(Res.string.sala_activar_texto), style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    SalasPc.consentimiento = null
                    ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.activarLlamadasGrupo(gid, true) } }
                }) { Text(stringResource(Res.string.sala_activar_boton)) }
            },
            dismissButton = { TextButton(onClick = { SalasPc.consentimiento = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }

    SalasPc.empezando?.let { gid ->
        val grupo = estadoMotor.grupo(gid)
        if (grupo == null) {
            // El grupo ha desaparecido con el diálogo abierto: no hay nada que empezar.
            LaunchedEffect(gid) { SalasPc.empezando = null }
        } else {
            DialogoEmpezarSalaPc(
                servicios = servicios,
                grupo = grupo,
                alCerrar = { SalasPc.empezando = null },
                alEmpezar = { elegidos, directo, video ->
                    // Se cierra antes de pedir: un segundo clic ya no tiene dónde caer.
                    SalasPc.empezando = null
                    SalasPc.pedir(gid) { servicios.salas.empezar(gid, elegidos, directo, conVideo = video) }
                },
            )
        }
    }

    SalasPc.timbre?.let { t ->
        // §14.3: dentro de la app sí se dice quién llama y en qué grupo.
        val grupo = estadoMotor.grupo(t.groupId)
        // Si es un directo lo dice su tarjeta, que el timbre deja puesta en el chat.
        val tarjetaDelTimbre = estadoMotor.messages(t.groupId).firstOrNull { it.sala?.idSala.equals(t.idSala, ignoreCase = true) }?.sala
        val esDirecto = tarjetaDelTimbre?.directo == true
        val conVideo = t.conVideo || tarjetaDelTimbre?.conVideo == true
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { SalasPc.timbre = null },
            title = { Text(stringResource(if (conVideo && !esDirecto) Res.string.sala_timbre_video_entrante else Res.string.sala_timbre_entrante)) },
            text = {
                Text(
                    stringResource(
                        when {
                            esDirecto -> Res.string.directo_timbre_dentro
                            conVideo -> Res.string.sala_timbre_video_dentro
                            else -> Res.string.sala_timbre_dentro
                        },
                        nombreEnSala(grupo, estadoMotor.contacts, t.de),
                        grupo?.nombre.orEmpty(),
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !SalasPc.entrando,
                    onClick = {
                        SalasPc.timbre = null
                        SalasPc.pedir(t.groupId) { servicios.salas.unirse(t.groupId, t.idSala, listOf(t.de), if (esDirecto) t.de else null, conVideo = conVideo) }
                    },
                ) { Text(stringResource(if (esDirecto) Res.string.sala_entrar else Res.string.sala_unirse)) }
            },
            dismissButton = { TextButton(onClick = { SalasPc.timbre = null }) { Text(stringResource(Res.string.sala_ahora_no)) } },
        )
    }

    if (SalasPc.eligiendoDirecto) {
        DialogoDirectoContactosPc(
            servicios = servicios,
            contactos = estadoMotor.contacts,
            alCerrar = { SalasPc.eligiendoDirecto = false },
            alEmpezar = { elegidos ->
                SalasPc.eligiendoDirecto = false
                SalasPc.pedir("") { servicios.salas.empezarDirecto(elegidos) }
            },
        )
    }

    SalasPc.aviso?.let { a ->
        val hueco = a.hueco
        DialogoAvisoPc(if (hueco != null) stringResource(a.texto, hueco) else stringResource(a.texto)) { SalasPc.aviso = null }
    }
}

/**
 * «Empezar» (§14.2): llamada de voz, o directo («solo hablo yo»). La
 * videollamada es de otra fase. El timbre es opcional y solo se ofrece
 * para quien ha dicho que entiende las salas (§13.1): a los demás no les
 * sonaría. Al resto le llega la tarjeta en el grupo, sin sonar.
 */
@Composable
private fun DialogoEmpezarSalaPc(
    servicios: ServiciosEscritorio,
    grupo: GrupoUi,
    alCerrar: () -> Unit,
    alEmpezar: (elegidos: List<String>, directo: Boolean, video: Boolean) -> Unit,
) {
    val elegidos = remember(grupo.groupId) { mutableStateListOf<String>() }
    var directo by remember(grupo.groupId) { mutableStateOf(false) }
    // «Videollamada» (§14.2): la misma llamada, anunciada como tal y con mi cámara encendida al entrar el primero.
    var video by remember(grupo.groupId) { mutableStateOf(false) }
    val hayVideo = servicios.mediosVideoSala != null
    // Los demás miembros que están (yo llevo el nombre a null).
    val activos = grupo.miembros.filter { it.estado == "activo" && it.nombre != null }
    // Las capacidades se leen de la base: fuera del hilo que pinta.
    val candidatos by produceState(emptyList<MiembroGrupoUi>(), grupo.groupId, activos) {
        value = withContext(Dispatchers.IO) {
            activos.filter { m -> runCatching { servicios.engine.entiendeSalas(m.peerId) }.getOrDefault(false) }
        }
    }
    val tope = GestorSala.MAX_HABLANTES
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.sala_empezar_titulo)) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth().clickable { directo = false; video = false }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = !directo && !video, onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.sala_empezar_voz), style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(6.dp))
                // Donde no hay vídeo (el snap) la opción se ve, apagada y con «No disponible», sin más explicación.
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = hayVideo) { directo = false; video = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = video, onClick = null, enabled = hayVideo)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            stringResource(Res.string.sala_empezar_video, GestorSala.MAX_CAMARAS.toString()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (hayVideo) Color.Unspecified else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                        )
                        if (!hayVideo) {
                            Text(
                                stringResource(Res.string.no_disponible),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().clickable { directo = true; video = false }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = directo, onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.sala_empezar_directo), style = MaterialTheme.typography.bodyMedium)
                }
                if (candidatos.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(Res.string.sala_timbre_titulo, tope.toString()),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    candidatos.forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = m.peerId in elegidos,
                                // Llegado al tope solo se puede desmarcar.
                                enabled = m.peerId in elegidos || elegidos.size < tope,
                                onCheckedChange = {
                                    if (m.peerId in elegidos) elegidos.remove(m.peerId) else elegidos.add(m.peerId)
                                },
                            )
                            Text(m.nombre.orEmpty(), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(Res.string.sala_timbre_resto),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            // Solo a quien siga en la lista: alguien pudo salir del grupo con el diálogo abierto.
            TextButton(onClick = { alEmpezar(elegidos.filter { id -> candidatos.any { it.peerId == id } }, directo, video && !directo) }) {
                Text(stringResource(Res.string.sala_empezar))
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * «Compartir pantalla» (bloque 6, docs/diseno-compartir-pantalla.md): qué se enseña, con su aviso delante. «Una ventana»
 * va primero y es la recomendada; «Toda la pantalla» (una por monitor) lleva el aviso más serio. Con «Una ventana», al
 * pulsar «Compartir» sale la capa para arrastrar sobre ella.
 */
@Composable
internal fun DialogoCompartirPantallaPc(
    alCerrar: () -> Unit,
    alCompartir: (FuentePantalla) -> Unit,
    /** De dónde salen pantallas, ventanas y miniaturas; las pruebas ponen las suyas (nunca la pantalla de nadie). */
    fuentes: FuentesCompartirPc = FuentesDelSistemaPc,
) {
    // F-D (docs/diseno-vista-llamada.md §3.4): pestañas «Pantallas» y «Ventanas», con miniatura, como Teams o Meet; y
    // «Una zona de la pantalla» aparte (PrivChat se minimiza mientras se arrastra).
    val pantallas = remember { fuentes.pantallas() }
    val ventanas = remember { if (fuentes.ventanasDisponibles) fuentes.ventanas() else emptyList() }
    var pestana by remember { mutableStateOf(0) }
    // La elegida: «p:<n>» una pantalla, «v:<id>» una ventana.
    var eleccion by remember { mutableStateOf(pantallas.firstOrNull()?.let { "p:${it.indice}" }) }
    // La persona impaciente: «Compartir» cuatro veces es una sola vez.
    var pulsado by remember { mutableStateOf(false) }
    val textoArrastra = stringResource(Res.string.sala_pantalla_arrastra)
    // Las miniaturas, fuera del hilo que pinta.
    val miniaturas = remember { mutableStateMapOf<String, ImageBitmap>() }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            for (p in pantallas) runCatching { fuentes.miniaturaPantalla(p, 320, 180) }.getOrNull()?.let { miniaturas["p:${p.indice}"] = it }
            for (v in ventanas) runCatching { fuentes.miniaturaVentana(v, 320, 180) }.getOrNull()?.let { miniaturas["v:${v.id}"] = it }
        }
    }
    @Composable
    fun Tarjeta(clave: String, titulo: String, sub: String?) {
        val elegida = eleccion == clave
        Column(
            Modifier.width(200.dp).clip(RoundedCornerShape(10.dp))
                .border(if (elegida) 2.dp else 1.dp, if (elegida) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                .clickable { eleccion = clave }.padding(6.dp).testTag("opcion-compartir:$clave"),
        ) {
            Box(Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                val m = miniaturas[clave]
                if (m != null) {
                    androidx.compose.foundation.Image(m, titulo, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                } else {
                    IconoPc(Res.drawable.ic_pantalla, "", tamano = 28.dp, color = Color.White.copy(alpha = 0.5f))
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(titulo, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.sala_pantalla_titulo)) },
        text = {
            Column(Modifier.widthIn(min = 440.dp, max = 680.dp)) {
                Row {
                    for ((i, r) in listOf(Res.string.sala_pantalla_pestana_pantallas, Res.string.sala_pantalla_pestana_ventanas).withIndex()) {
                        TextButton(onClick = { pestana = i }, modifier = Modifier.testTag("pestana-compartir:$i")) {
                            Text(
                                stringResource(r),
                                color = if (pestana == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    if (pestana == 0) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            pantallas.forEach { p ->
                                Tarjeta(
                                    "p:${p.indice}",
                                    if (pantallas.size > 1) stringResource(Res.string.sala_pantalla_toda_n, p.indice.toString()) else stringResource(Res.string.sala_pantalla_toda),
                                    "${p.ancho}×${p.alto}",
                                )
                            }
                        }
                    } else if (!fuentes.ventanasDisponibles) {
                        // Donde no se pueden listar ventanas (macOS, Linux sin X11): «No disponible», sin motivos.
                        Text(stringResource(Res.string.no_disponible), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("ventanas-no-disponible"))
                    } else {
                        val textoMinimizada = stringResource(Res.string.sala_pantalla_minimizada)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ventanas.forEach { v -> Tarjeta("v:${v.id}", v.titulo, if (v.minimizada) textoMinimizada else null) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(if (eleccion?.startsWith("v:") == true) Res.string.sala_pantalla_aviso_ventana_sola else Res.string.sala_pantalla_aviso_toda),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // La zona: aparte, y con PrivChat minimizado mientras se arrastra.
                TextButton(
                    enabled = !pulsado,
                    onClick = {
                        if (pulsado) return@TextButton
                        pulsado = true
                        alCerrar()
                        fuentes.elegirZona(textoArrastra) { f -> if (f != null) alCompartir(f) }
                    },
                    modifier = Modifier.testTag("compartir-zona"),
                ) { Text(stringResource(Res.string.sala_pantalla_zona)) }
            }
        },
        confirmButton = {
            TextButton(enabled = !pulsado && eleccion != null, modifier = Modifier.testTag("compartir-empezar"), onClick = {
                if (pulsado) return@TextButton
                val e = eleccion ?: return@TextButton
                val f = if (e.startsWith("p:")) {
                    pantallas.firstOrNull { "p:${it.indice}" == e }?.let { fuentes.fuenteDePantalla(it) }
                } else {
                    ventanas.firstOrNull { "v:${it.id}" == e }?.let { fuentes.fuenteDeVentana(it) }
                } ?: return@TextButton
                pulsado = true
                alCerrar()
                alCompartir(f)
            }) { Text(stringResource(Res.string.sala_pantalla_empezar)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * Compartir la pantalla del iPhone (O333): qué se va a ver, y [alAceptar] abre la hoja del sistema (ReplayKit).
 */
@Composable
internal fun DialogoCompartirConSistemaPc(alCerrar: () -> Unit, alAceptar: () -> Unit) {
    // «Compartir» cuatro veces es una sola vez.
    var pulsado by remember { mutableStateOf(false) }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.sala_pantalla_boton)) },
        text = {
            Text(
                stringResource(Res.string.sala_pantalla_aviso_iphone),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("aviso-compartir-iphone"),
            )
        },
        confirmButton = {
            TextButton(enabled = !pulsado, modifier = Modifier.testTag("compartir-empezar"), onClick = {
                if (pulsado) return@TextButton
                pulsado = true
                alCerrar()
                alAceptar()
            }) { Text(stringResource(Res.string.sala_pantalla_empezar)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * «Directo para contactos» (§10, §14.5): a quién se avisa. Solo se ofrecen los
 * contactos con las llamadas activadas en los dos lados que han dicho que
 * entienden las salas. Al abrirse, a los que aún no lo han dicho les sale mi
 * mapa de capacidades, y la lista se rellena sola según contestan.
 */
@Composable
private fun DialogoDirectoContactosPc(
    servicios: ServiciosEscritorio,
    contactos: List<ContactUi>,
    alCerrar: () -> Unit,
    alEmpezar: (List<String>) -> Unit,
) {
    val elegidos = remember { mutableStateListOf<String>() }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { runCatching { servicios.engine.prepararDirectos() } } }
    // Lo dice la base, fuera del hilo que pinta; y se vuelve a mirar con cada refresco del motor.
    val candidatos by produceState(emptyList<ContactUi>(), contactos) {
        value = withContext(Dispatchers.IO) {
            val pueden = runCatching { servicios.engine.contactosParaDirecto() }.getOrDefault(emptyList()).toSet()
            contactos.filter { it.peerId in pueden }
        }
    }
    val tope = GestorSala.MAX_PERSONAS - 1
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.directo_contactos)) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text(stringResource(Res.string.directo_contactos_aviso), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                if (candidatos.isEmpty()) {
                    Text(
                        stringResource(Res.string.directo_contactos_ninguno),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                candidatos.forEach { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = c.peerId in elegidos || elegidos.size < tope) {
                            if (c.peerId in elegidos) elegidos.remove(c.peerId) else elegidos.add(c.peerId)
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = c.peerId in elegidos,
                            // Llegado al tope solo se puede desmarcar.
                            enabled = c.peerId in elegidos || elegidos.size < tope,
                            onCheckedChange = null,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(c.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (candidatos.size > tope) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(Res.string.directo_contactos_tope, tope.toString()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            // Solo quien siga pudiendo: alguien pudo apagar las llamadas con el diálogo abierto.
            val quienes = elegidos.filter { id -> candidatos.any { it.peerId == id } }
            TextButton(enabled = quienes.isNotEmpty(), onClick = { alEmpezar(quienes) }) {
                Text(stringResource(Res.string.sala_empezar))
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * El teléfono de la cabecera de un grupo (§14.2). Con su nombre en el PC si la
 * ventana da para ello, como «Llamar» en un chat 1:1; solo el icono en el
 * teléfono. Mientras se está entrando no se puede pulsar.
 */
@Composable
internal fun BotonSalaCabeceraPc(
    servicios: ServiciosEscritorio,
    grupo: GrupoUi,
    conTexto: Boolean,
    /** Se mira al pulsar y no antes: una tarjeta caduca sola con el reloj. */
    salaActiva: () -> SalaUi?,
) {
    val etiqueta = stringResource(Res.string.sala_empezar_titulo)
    val libre = !SalasPc.entrando
    val pulsar = { SalasPc.pulsarLlamar(servicios, grupo, salaActiva()) }
    if (conTexto) {
        TextButton(onClick = pulsar, enabled = libre) { IconoYTexto(Res.drawable.ic_telefono, etiqueta, activo = libre) }
    } else {
        IconButton(onClick = pulsar, enabled = libre) {
            IconoPc(Res.drawable.ic_telefono, etiqueta, tamano = 24.dp, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/**
 * «Llamadas en este grupo», en los ajustes del grupo junto a «Voz
 * distorsionada» (§6.3 y §14.1). Encender pasa por el aviso de riesgos; apagar
 * no pregunta. Es local: cada miembro decide en el suyo.
 */
@Composable
internal fun FilaLlamadasGrupoPc(servicios: ServiciosEscritorio, grupo: GrupoUi) {
    val ambito = rememberCoroutineScope()
    // Sin micro ni altavoz en este aparato: «No disponible», apagado y sin motivos.
    val hayMedios = servicios.mediosLlamada != null
    FilaPerfil(
        Res.drawable.ic_telefono,
        stringResource(Res.string.sala_ajuste),
        detalle = stringResource(if (hayMedios) Res.string.sala_ajuste_desc else Res.string.no_disponible),
        habilitada = hayMedios,
        final = { Switch(checked = hayMedios && grupo.llamadasActivas, onCheckedChange = null, enabled = hayMedios) },
    ) {
        if (grupo.llamadasActivas) {
            ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.activarLlamadasGrupo(grupo.groupId, false) } }
        } else {
            SalasPc.consentimiento = grupo.groupId
        }
    }
}

/**
 * La tarjeta de una llamada de grupo en el chat (§14.3): una línea de sistema
 * centrada, con el aspecto del separador de día, y «Unirse» mientras la
 * llamada siga viva y yo no esté ya en ella. Terminada, lo que duró; caducada,
 * la línea sola.
 */
@Composable
internal fun TarjetaSalaPc(
    servicios: ServiciosEscritorio,
    chatId: String,
    grupo: GrupoUi?,
    contactos: List<ContactUi>,
    m: MessageUi,
) {
    val sala = m.sala ?: return
    val autor = sala.autor
    val nombreAutor = if (autor == null) "" else grupo?.miembros?.firstOrNull { it.peerId == autor }?.nombre ?: m.remitenteNombre ?: nombreEnSala(grupo, contactos, autor)
    val texto = if (sala.directo) {
        "🔴 " + when {
            sala.terminada -> stringResource(Res.string.sala_linea_directo_terminado, minutosYSegundos(sala.segundos))
            autor == null -> stringResource(Res.string.sala_linea_directo_mia)
            else -> stringResource(Res.string.sala_linea_directo, nombreAutor)
        }
    } else if (sala.conVideo) {
        "🎥 " + when {
            sala.terminada -> stringResource(Res.string.sala_linea_video_terminada, minutosYSegundos(sala.segundos))
            autor == null -> stringResource(Res.string.sala_linea_video_mia)
            else -> stringResource(Res.string.sala_linea_video_empezada, nombreAutor)
        }
    } else {
        "📞 " + when {
            sala.terminada -> stringResource(Res.string.sala_linea_terminada, minutosYSegundos(sala.segundos))
            autor == null -> stringResource(Res.string.sala_linea_mia)
            else -> stringResource(Res.string.sala_linea_empezada, nombreAutor)
        }
    }
    // La mía (sin autor) solo ofrece volver si salí dejando a alguien dentro: si no, no hay a quién preguntar.
    // A un directo mío no se vuelve: al irme yo, se acabó.
    val unible = sala.activa(ahoraMs()) && !SalasPc.dentroDe(sala.idSala) &&
        (autor != null || (!sala.directo && servicios.salas.puedoVolver(sala.idSala)))
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 12.dp, vertical = if (unible) 0.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                texto,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (unible) {
                Spacer(Modifier.width(4.dp))
                TextButton(
                    // Apagado mientras se entra: pulsarlo cuatro veces no hace nada más.
                    enabled = !SalasPc.entrando,
                    onClick = {
                        SalasPc.pedir(chatId) {
                            when {
                                // En el chat con un contacto: su directo para contactos (§10).
                                grupo == null && autor != null -> servicios.salas.unirseADirecto(autor, sala.idSala)
                                // A un directo del grupo se entra a escuchar a quien lo emite.
                                sala.directo -> servicios.salas.unirse(chatId, sala.idSala, listOfNotNull(autor), autor, conVideo = sala.conVideo)
                                else -> servicios.salas.unirse(chatId, sala.idSala, listOfNotNull(autor), conVideo = sala.conVideo)
                            }
                        }
                    },
                ) { Text(stringResource(if (sala.directo) Res.string.sala_entrar else Res.string.sala_unirse)) }
            }
        }
    }
}

/** mm:ss de una duración en segundos. */
private fun minutosYSegundos(segundos: Long): String {
    val s = segundos.coerceAtLeast(0)
    return "${(s / 60).toString().padStart(2, '0')}:${(s % 60).toString().padStart(2, '0')}"
}

/** La tarea que cierra el micro al soltar la tecla, para poder anularla si la tecla vuelve a bajar. */
private class TareaPendiente {
    var tarea: Job? = null
}

/** Una opción del menú de una fila de la sala. */
private class OpcionSalaPc(val texto: String, val accion: () -> Unit)

/**
 * La pantalla de la sala (§14.4), con el aspecto de la llamada 1:1: arriba el
 * grupo, el cifrado y el tiempo; en medio quién está, con un aro que se
 * enciende cuando se le oye; abajo lo que se ve desde fuera y los botones.
 * Separada de [CapaSala] para poder capturarla en las pruebas.
 *
 * Donde no se cancela el eco (el PC) el micro va cerrado y se habla
 * manteniendo la barra espaciadora o el botón (§5.5): un solo PC con
 * altavoces devolvería a todos la voz de todos.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun PantallaSalaPc(
    servicios: ServiciosEscritorio,
    e: EstadoSala.Activa,
    imagenesDePrueba: Map<String, StateFlow<ImageBitmap?>>? = null,
    /** La sala está recogida en su barra: esta pantalla sigue viva (con su micro y sus cámaras), sin sitio y sin pedir el foco. */
    oculta: Boolean = false,
    /** «Chat»: escribir sin salir de la llamada. Null = sin botón (las pantallas de prueba de siempre). */
    alChat: (() -> Unit)? = null,
    /** «Minimizar» (en el PC): recoger la sala en la barra. */
    alMinimizar: (() -> Unit)? = null,
    /** «Ver perfil» en el menú de un participante que es contacto: recoge la sala y abre su chat con su perfil. */
    alPerfil: ((String) -> Unit)? = null,
    /** Solo capturas: por mil de mi pantalla compartida tapado por PrivChat (en una llamada, lo dice el emisor). */
    tapadoDePrueba: StateFlow<Int>? = null,
    /** Solo capturas: lo que llega a medias de la pantalla de cada uno (F-B, «Actualizando…»). */
    cargandoDePrueba: Map<String, StateFlow<Int>>? = null,
) {
    val estadoMotor by servicios.engine.state.collectAsState()
    val grupo = estadoMotor.grupo(e.groupId)
    val g = servicios.salas
    // Las imágenes de las cámaras (§7): las de la sala en curso; en las capturas, las de mentira.
    val video = remember(e.idSala, e.camaras) { g.mediosVideoActivos() as? MediosVideoSalaPc }
    // Cada pantalla nueva (alguien enciende su cámara) cambia esto, y la rejilla vuelve a preguntar.
    val versionVideo = video?.version?.collectAsState()?.value ?: 0
    var cambiandoCamara by remember(e.idSala) { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    fun enIo(accion: () -> Unit) {
        ambito.launch(Dispatchers.IO) { runCatching(accion) }
    }
    // Compartir pantalla (bloque 6): el diálogo de qué se enseña, y el botón apagado mientras arranca.
    var dialogoPantalla by remember(e.idSala) { mutableStateOf(false) }
    // La pantalla compartida de alguien, ampliada a toda la sala (se pulsa para ampliarla y otra vez para volver).
    var ampliada by remember(e.idSala) { mutableStateOf<String?>(null) }
    var cambiandoPantalla by remember(e.idSala) { mutableStateOf(false) }
    fun compartirPantalla(f: FuentePantalla?) {
        cambiandoPantalla = true
        ambito.launch {
            val r = withContext(Dispatchers.IO) { runCatching { g.pantalla(f) }.getOrNull() }
            when (r) {
                CamaraSala.COMPLETO -> SalasPc.aviso = AvisoSalaPc(Res.string.sala_camaras_completas, GestorSala.MAX_CAMARAS.toString())
                CamaraSala.SIN_CAMARA, null -> SalasPc.aviso = AvisoSalaPc(Res.string.sala_pantalla_no_se_pudo)
                else -> {}
            }
            cambiandoPantalla = false
        }
    }
    // Si mi pantalla compartida se cae sola (el sistema deja de dejar capturarla), la sala deja de compartirla y lo dice.
    // Si la paró la persona desde el sistema (la barra roja del iPhone, O333), solo deja de compartirla.
    DisposableEffect(video) {
        video?.alPantallaCaida = { porLaPersona ->
            runCatching { g.pantalla(null) }
            if (!porLaPersona) SalasPc.aviso = AvisoSalaPc(Res.string.sala_pantalla_no_se_pudo)
        }
        onDispose { video?.alPantallaCaida = null }
    }
    if (dialogoPantalla) {
        if (PantallaCompartidaPc.selectorDelSistema) {
            // El iPhone (O333): el aviso de PrivChat y después la hoja del sistema; la sala comparte cuando la captura arranca.
            DialogoCompartirConSistemaPc(
                alCerrar = { dialogoPantalla = false },
                alAceptar = { PantallaCompartidaPc.abrirSelectorDelSistema { f -> compartirPantalla(f) } },
            )
        } else {
            DialogoCompartirPantallaPc(alCerrar = { dialogoPantalla = false }, alCompartir = { f -> compartirPantalla(f) })
        }
    }
    // Si se cuelga (o se va la sala) con la capa de elegir zona abierta, la capa se cierra y no se comparte nada.
    DisposableEffect(e.idSala) { onDispose { PantallaCompartidaPc.cancelarEleccion() } }
    val miPeerId = remember(servicios) { servicios.engine.peerId }
    val directo = e.clase != ClaseSala.LLAMADA
    val paraContactos = e.clase == ClaseSala.DIRECTO_CONTACTOS
    // Quitar a alguien es del admin y de los moderadores (lo dice la base, fuera del hilo que
    // pinta); en un directo para contactos, de quien emite.
    val moderador by produceState(false, e.groupId) {
        value = !paraContactos && withContext(Dispatchers.IO) {
            runCatching { servicios.engine.puedeModerarGrupo(e.groupId, miPeerId) }.getOrDefault(false)
        }
    }
    val puedoQuitar = if (paraContactos) e.soyEmisor else moderador
    val hayMicro = remember { MicroDePrueba.hay ?: runCatching { hayMicrofono() }.getOrDefault(true) }
    var calidadDe by remember(e.idSala) { mutableStateOf<String?>(null) }
    var menuDe by remember(e.idSala) { mutableStateOf<String?>(null) }
    // «Salir» pulsado: el botón se apaga hasta que la sala se cierre.
    var saliendo by remember(e.idSala) { mutableStateOf(false) }
    // Las dos preguntas de la pantalla, cada una con su hueco: pulsar cuatro veces no apila cuatro.
    var preguntaEscuchar by remember(e.idSala) { mutableStateOf(false) }
    var preguntaTerminar by remember(e.idSala) { mutableStateOf(false) }
    // Pedir, tomar o dejar la palabra está en marcha: su botón se apaga mientras tanto.
    var cambiandoPapel by remember(e.idSala) { mutableStateOf(false) }

    // --- Mantener para hablar (§5.5), solo donde no se cancela el eco ---
    val mantener = remember { !cancelaElEco() }
    // No se recuerda de una sala a otra: entrar con el micro abierto por un
    // interruptor de ayer, ya sin auriculares, sería eco para todos.
    var auriculares by SalasPc::auriculares
    var teclaAbajo by remember(e.idSala) { mutableStateOf(false) }
    var botonAbajo by remember(e.idSala) { mutableStateOf(false) }
    // Con auriculares el micro queda abierto y el botón del micro silencia, como en el teléfono.
    var silencioAMano by SalasPc::silencioAMano
    val soltarTecla = remember(e.idSala) { TareaPendiente() }
    val foco = remember { FocusRequester() }
    if (mantener) {
        // Un solo sitio decide si el micro va abierto, y lo aplica en orden y
        // de uno en uno: lanzar «abrir» y «cerrar» cada uno por su cuenta en
        // segundo plano podría aplicarlos al revés y dejar el micro abierto.
        LaunchedEffect(e.idSala) {
            snapshotFlow { if (auriculares) !silencioAMano else teclaAbajo || botonAbajo }
                .collect { abierto ->
                    withContext(Dispatchers.IO) { runCatching { g.silenciar(!abierto) } }
                }
        }
        // La barra espaciadora solo llega con el foco aquí. Se pide al abrir
        // la sala y al cerrarse un menú, que se lo lleva.
        LaunchedEffect(menuDe, oculta) {
            // Recogida en la barra no pide el foco: lo tiene lo que se esté escribiendo debajo. Al desplegarla, sí.
            if (menuDe == null && !oculta) runCatching { foco.requestFocus() }
        }
    }
    val teclas: Modifier = if (mantener) {
        Modifier
            .focusRequester(foco)
            // Sin foco no llegaría la subida de la tecla: se da por soltada
            // para que el micro no se quede abierto.
            .onFocusChanged { if (!it.hasFocus) teclaAbajo = false }
            .onPreviewKeyEvent { tecla ->
                // Esc cierra lo compartido a pantalla completa (F-B).
                if (tecla.key == Key.Escape && ampliada != null) {
                    if (tecla.type == KeyEventType.KeyDown) ampliada = null
                    return@onPreviewKeyEvent true
                }
                if (tecla.key != Key.Spacebar) return@onPreviewKeyEvent false
                if (tecla.type == KeyEventType.KeyDown) {
                    // Las bajadas repetidas del sistema no conmutan nada: solo
                    // anulan el cierre pendiente (ver GRACIA_TECLA_MS).
                    soltarTecla.tarea?.cancel()
                    soltarTecla.tarea = null
                    if (!auriculares) teclaAbajo = true
                } else if (tecla.type == KeyEventType.KeyUp) {
                    soltarTecla.tarea?.cancel()
                    soltarTecla.tarea = ambito.launch {
                        delay(GRACIA_TECLA_MS)
                        teclaAbajo = false
                    }
                }
                // Siempre consumida: si no, la barra «pulsaría» el botón que tuviera el foco (Salir, por ejemplo).
                true
            }
            .focusable()
    } else {
        Modifier
    }

    val textoSilenciarParaMi = stringResource(Res.string.sala_silenciar_para_mi)
    val textoVerPerfil = stringResource(Res.string.perfil_ver)
    val textoOirOtraVez = stringResource(Res.string.sala_oir_otra_vez)
    val textoQuitar = stringResource(if (paraContactos) Res.string.directo_quitar else Res.string.sala_quitar)
    val textoConectando = stringResource(Res.string.sala_estado_conectando)
    val textoSinSesion = stringResource(Res.string.sala_estado_sin_sesion)
    val textoReconectando = stringResource(Res.string.sala_estado_reconectando)
    val textoSilenciado = stringResource(Res.string.sala_silenciado_para_mi)
    val textoEscuchando = stringResource(Res.string.sala_estado_escuchando)
    val textoPidePalabra = stringResource(Res.string.sala_estado_pide_palabra)
    val textoDarPalabra = stringResource(Res.string.sala_dar_palabra)
    val textoQuitarPalabra = stringResource(Res.string.sala_quitar_palabra)
    val nombreEmisor = e.emisor?.let { nombreEnSala(grupo, estadoMotor.contacts, it) }.orEmpty()

    // Pedir la palabra, tomarla o retirar la petición: lo que conteste el gestor, con su texto.
    fun palabra() {
        if (cambiandoPapel) return
        cambiandoPapel = true
        ambito.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    if (e.pidoPalabra && !e.tengoPalabra) {
                        g.dejarDePedir()
                        null
                    } else {
                        g.pedirPalabra()
                    }
                }.getOrNull()
            }
            when (r) {
                PedirPalabra.SIN_SITIO -> SalasPc.alEvento(EventoSala.SinSitio)
                PedirPalabra.SIN_MICRO -> SalasPc.aviso = AvisoSalaPc(Res.string.sala_sin_micro_hablar)
                // Hablando o pedida: lo dice la propia pantalla. «No se puede» no llega: el botón no está.
                PedirPalabra.HABLANDO, PedirPalabra.PEDIDA, PedirPalabra.NO_SE_PUEDE, null -> {}
            }
            cambiandoPapel = false
        }
    }

    // La ayuda plegada (prueba final del 30-11): con una pantalla compartida delante en una ventana baja, los textos de
    // ayuda se recogen tras «Ayuda y opciones» para que la pantalla tenga el alto; no se quita ninguno.
    var ayudaAbierta by remember(e.idSala) { mutableStateOf(false) }
    val hayPantallaAjena = e.participantes.any { it.pantalla }
    // F-A (docs/diseno-vista-llamada.md §3.1): en una videollamada de grupo, todos los que hablan en un mosaico dinámico
    // (con su cámara o con su avatar) y la lista de la sala en un panel aparte, «Personas». Los directos y las salas de
    // voz siguen como estaban.
    val galeria = e.clase == ClaseSala.LLAMADA && (e.conVideo || e.camara || e.pantalla || e.participantes.any { it.camara || it.pantalla })
    var vistaSala by remember(e.idSala) { mutableStateOf(VistaSalaPc.AUTOMATICA) }
    var fijada by remember(e.idSala) { mutableStateOf<String?>(null) }
    var verPersonas by remember(e.idSala) { mutableStateOf(false) }
    var menuVista by remember(e.idSala) { mutableStateOf(false) }
    // «Quien habla» (01-12): quien habla ahora o, mientras nadie habla, el último que habló (no salta a cada silencio).
    var ultimoQueHabla by remember(e.idSala) { mutableStateOf<String?>(null) }
    val hablaAhora = e.participantes.firstOrNull { it.hablando && it.hablante }?.peerId
    LaunchedEffect(hablaAhora) { if (hablaAhora != null) ultimoQueHabla = hablaAhora }
    // F-B: la tira de cámaras escondida mientras alguien comparte.
    var tiraOculta by remember(e.idSala) { mutableStateOf(false) }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(FondoLlamadaPc)
            .then(teclas)
            // Los clics no pasan a la pantalla de debajo, y devuelven el foco a la sala.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (mantener) runCatching { foco.requestFocus() }
            }
            // La zona segura del iPhone; en el PC mide cero.
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val compacto = (hayPantallaAjena || galeria) && maxHeight < ALTO_SALA_COMPACTA
        val plegada = compacto && !ayudaAbierta
        val anchoSala = maxWidth
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = if (compacto) 12.dp else 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // --- Arriba: cifrado, de quién es, tiempo y cuántos; y a la derecha, «Chat» (y «Minimizar» en el PC) ---
            // Los que ya se oyen (más yo, si hablo) y los que escuchan (más yo, si escucho).
            val hablan = e.participantes.count { it.estado == EstadoEnlace.EN_CURSO && it.hablante } + (if (e.hablo) 1 else 0)
            val escuchan = e.participantes.count { !it.hablante && (it.estado == EstadoEnlace.EN_CURSO || it.estado == EstadoEnlace.ESCUCHA) } +
                (if (e.hablo) 0 else 1)
            val contador = when {
                // Quien escucha un directo para contactos no sabe cuántos más hay: no se le dice nada.
                paraContactos && !e.soyEmisor -> null
                directo && hablan <= 1 -> stringResource(Res.string.directo_escuchando, escuchan.toString())
                escuchan == 0 -> stringResource(Res.string.sala_contador, hablan.toString())
                else -> stringResource(Res.string.sala_contador_oyentes, hablan.toString(), escuchan.toString())
            }
            val titulo = when {
                // Una llamada lleva el nombre del grupo; un directo, quién emite (§14.5, §14.6).
                !directo -> grupo?.nombre.orEmpty()
                e.soyEmisor -> stringResource(Res.string.directo_titulo)
                else -> stringResource(Res.string.sala_linea_directo, nombreEmisor)
            }
            // La cabecera (01-12-2026): el cifrado, de quién es con el tiempo y cuántos, y los botones, sin pisarse en ningún
            // ancho (en el iPhone y en una ventana estrecha se montaban unos encima de otros): una fila si cabe; si no, dos
            // o tres (CabeceraSalaPc).
            CabeceraSalaPc(
                Modifier.fillMaxWidth(),
                izquierdaAlCentro = !compacto,
                izquierda = {
                    Row(Modifier.testTag("cabecera-cifrado"), verticalAlignment = Alignment.CenterVertically) {
                        IconoPc(Res.drawable.ic_candado, "", tamano = 14.dp, color = Color.White.copy(alpha = 0.7f))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(Res.string.llamada_cifrada),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                centro = {
                if (compacto) {
                    // Una sola línea: de quién es, el tiempo y cuántos (lo mismo que, sin pantalla, va en tres).
                    Row(Modifier.testTag("cabecera-centro"), verticalAlignment = Alignment.CenterVertically) {
                        if (directo) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(RojoColgarPc))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            titulo,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text("  ·  ", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.5f))
                        Text(cronometro(e.desdeMs), style = MaterialTheme.typography.bodyMedium, color = VerdeHablaPc)
                        if (contador != null) {
                            Text("  ·  ", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.5f))
                            Text(contador, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                },
                derecha = {
                if (alChat != null || alMinimizar != null || galeria) {
                    // Si ni los botones caben juntos (un teléfono pequeño en ruso), pasan a otra fila en vez de pisarse.
                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    androidx.compose.foundation.layout.FlowRow(Modifier.testTag("cabecera-botones"), horizontalArrangement = Arrangement.End) {
                        if (galeria) {
                            // La lista de la sala (con sus menús y la calidad), en un panel encima del vídeo.
                            TextButton(onClick = { verPersonas = !verPersonas }, modifier = Modifier.testTag("sala-personas")) {
                                Text(stringResource(Res.string.sala_personas, (e.participantes.size + 1).toString()), color = Color.White, maxLines = 1)
                            }
                            Box {
                                TextButton(onClick = { menuVista = true }, modifier = Modifier.testTag("sala-vista")) {
                                    Text(stringResource(Res.string.sala_vista) + "  ▾", color = Color.White, maxLines = 1)
                                }
                                DropdownMenu(expanded = menuVista, onDismissRequest = { menuVista = false }) {
                                    for ((v, r) in listOf(
                                        VistaSalaPc.AUTOMATICA to Res.string.sala_vista_automatica,
                                        VistaSalaPc.MOSAICO to Res.string.sala_vista_mosaico,
                                        VistaSalaPc.HABLA to Res.string.sala_vista_habla,
                                    )) {
                                        DropdownMenuItem(
                                            text = { Text((if (vistaSala == v) "✓  " else "     ") + stringResource(r)) },
                                            onClick = {
                                                vistaSala = v
                                                fijada = null
                                                menuVista = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        if (alChat != null) {
                            val nombreChat = stringResource(Res.string.sala_chat)
                            TextButton(onClick = alChat) {
                                IconoPc(Res.drawable.ic_chat_burbuja, "", tamano = 18.dp, color = Color.White)
                                Spacer(Modifier.width(6.dp))
                                Text(nombreChat, color = Color.White, maxLines = 1)
                            }
                        }
                        if (alMinimizar != null) {
                            IconButton(onClick = alMinimizar) {
                                IconoPc(Res.drawable.ic_reducir, stringResource(Res.string.sala_minimizar), tamano = 20.dp, color = Color.White)
                            }
                        }
                    }
                }
                },
            )
            if (!compacto) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // El punto rojo de «en directo», dibujado: el emoji no se pinta igual en todas partes
                    // (en el iPhone salía un recuadro).
                    if (directo) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(RojoColgarPc))
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        titulo,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (e.clase == ClaseSala.DIRECTO_GRUPO) {
                    Text(
                        grupo?.nombre.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(cronometro(e.desdeMs), style = MaterialTheme.typography.bodyMedium, color = VerdeHablaPc)
                if (e.esperando) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(if (e.soyEmisor) Res.string.directo_esperando else Res.string.sala_esperando),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(Res.string.sala_esperando_version),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (contador != null) {
                    Text(contador, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.height(if (compacto) 8.dp else 12.dp))

            // --- Las cámaras encendidas (§7.1): la mía y hasta cuatro en total ---
            val textoTu = stringResource(Res.string.sala_tu)
            // Se arma en cada repintado (son cuatro como mucho): `versionVideo` lo provoca cuando aparece una pantalla.
            // La lista de la sala: en medio (voz, directos) o en el panel «Personas» (videollamada, F-A).
            val listaSala: @Composable () -> Unit = {
                FilaSalaPc(
                    nombre = stringResource(Res.string.sala_tu),
                    id = miPeerId,
                    foto = null,
                    hablando = false,
                    estado = when {
                        !e.hablo && e.pidoPalabra -> "$textoEscuchando · $textoPidePalabra"
                        // En solo lectura se escucha y no se puede pedir la palabra: se dice por qué.
                        !e.hablo && !e.puedoPedirPalabra && e.clase == ClaseSala.LLAMADA -> stringResource(Res.string.sala_solo_puedes_escuchar)
                        !e.hablo -> textoEscuchando
                        e.silenciado -> stringResource(Res.string.sala_estado_micro_cerrado)
                        else -> null
                    },
                    calidad = null,
                    alPulsar = null,
                    menuAbierto = false,
                    alAbrirMenu = null,
                    alCerrarMenu = {},
                    opciones = emptyList(),
                )
                for (p in e.participantes) {
                    val enlazado = p.estado != EstadoEnlace.ESCUCHA
                    val enlace = when (p.estado) {
                        EstadoEnlace.CONECTANDO -> textoConectando
                        EstadoEnlace.SIN_SESION -> textoSinSesion
                        EstadoEnlace.RECONECTANDO -> textoReconectando
                        EstadoEnlace.ESCUCHA -> textoEscuchando
                        EstadoEnlace.EN_CURSO -> if (p.hablante) null else textoEscuchando
                    }
                    val estado = listOfNotNull(
                        enlace,
                        if (p.pidePalabra) textoPidePalabra else null,
                        if (p.silenciadoParaMi) textoSilenciado else null,
                    ).joinToString(" · ").ifEmpty { null }
                    val opciones = listOfNotNull(
                        // Su perfil, si es contacto mío (de quien solo conozco por el grupo no hay nada que enseñar).
                        if (alPerfil != null && miembroConPerfil(estadoMotor.contacts, p.peerId)) {
                            OpcionSalaPc(textoVerPerfil) { alPerfil(p.peerId) }
                        } else {
                            null
                        },
                        // Local: nadie se entera de que le he silenciado. Solo tiene sentido con quien habla.
                        if (p.hablante && enlazado) {
                            OpcionSalaPc(if (p.silenciadoParaMi) textoOirOtraVez else textoSilenciarParaMi) {
                                enIo { g.silenciarParaMi(p.peerId, !p.silenciadoParaMi) }
                            }
                        } else {
                            null
                        },
                        // Quien emite un directo para el grupo da y retira la palabra (§14.5).
                        if (e.soyEmisor && e.clase == ClaseSala.DIRECTO_GRUPO && p.estado == EstadoEnlace.EN_CURSO) {
                            if (p.hablante) {
                                OpcionSalaPc(textoQuitarPalabra) { enIo { g.quitarPalabra(p.peerId) } }
                            } else {
                                OpcionSalaPc(textoDarPalabra) {
                                    ambito.launch {
                                        val dada = withContext(Dispatchers.IO) { runCatching { g.darPalabra(p.peerId) }.getOrDefault(false) }
                                        if (!dada) SalasPc.aviso = AvisoSalaPc(Res.string.sala_no_caben_mas, GestorSala.MAX_HABLANTES.toString())
                                    }
                                }
                            }
                        } else {
                            null
                        },
                        if (puedoQuitar) OpcionSalaPc(textoQuitar) { enIo { g.quitar(p.peerId) } } else null,
                    )
                    FilaSalaPc(
                        nombre = nombreEnSala(grupo, estadoMotor.contacts, p.peerId),
                        id = p.peerId,
                        foto = estadoMotor.contacts.firstOrNull { it.peerId == p.peerId }?.foto,
                        hablando = p.hablando,
                        estado = estado,
                        // La línea de calidad de la llamada 1:1, por persona y solo al tocar su fila; de quien
                        // escucha no hay voz que medir.
                        calidad = if (calidadDe == p.peerId && p.hablante && enlazado) {
                            stringResource(
                                Res.string.llamada_calidad,
                                p.bufferMs.toString(), ((p.ocultadasPorMil + 5) / 10).toString(), p.caminos.toString(),
                            )
                        } else {
                            null
                        },
                        alPulsar = if (p.hablante && enlazado) ({ calidadDe = if (calidadDe == p.peerId) null else p.peerId }) else null,
                        menuAbierto = menuDe == p.peerId,
                        alAbrirMenu = if (opciones.isEmpty()) null else ({ menuDe = p.peerId }),
                        alCerrarMenu = { menuDe = null },
                        opciones = opciones,
                    )
                }
            }
            val teselas = ArrayList<TeselaVideoPc>(10)
            // Cámara y pantalla, cada una en su tesela (opción B: se pueden llevar las dos a la vez). En la galería (F-A),
            // también quien habla sin cámara, con su avatar, y (01-12) quien escucha, yo también.
            if (versionVideo >= 0 && (e.camara || galeria)) {
                teselas.add(
                    TeselaVideoPc(
                        miPeerId, textoTu, if (e.camara) imagenesDePrueba?.get(miPeerId) ?: video?.propia() else null, avatar = !e.camara,
                        estado = if (galeria && !e.hablo) textoEscuchando else null,
                    ),
                )
            }
            // Mi pantalla compartida: lo que ven los demás, en pequeño (prueba final del 30-11: quien comparte no sabía
            // que su ventana de PrivChat llegaba en negro). Si PrivChat tapa la mayor parte, se dice debajo.
            if (e.pantalla) {
                val tuya = stringResource(Res.string.sala_pantalla_tuya)
                teselas.add(
                    TeselaVideoPc(
                        // F-C: el rótulo dice lo que es: lo que ven los demás.
                        ID_PANTALLA + miPeerId, stringResource(Res.string.sala_pantalla_lo_que_ven),
                        imagenesDePrueba?.get(ID_PANTALLA + miPeerId) ?: video?.miPantallaVista(),
                        texto = tuya, tapado = tapadoDePrueba ?: video?.miPantallaTapada(),
                        textoTapado = stringResource(if (PantallaCompartidaPc.selectorDelSistema) Res.string.sala_pantalla_tapada_iphone else Res.string.sala_pantalla_tapada),
                        pausada = video?.miPantallaPausada(), textoPausada = stringResource(Res.string.sala_pantalla_pausada),
                    ),
                )
            }
            // Quien escucha (01-12-2026): con cinco en la llamada y uno sin micrófono se veían cuatro. Va detrás de quien
            // habla, con su avatar y «Escuchando».
            val oyentes = if (galeria) {
                e.participantes.filter { !it.hablante && !it.camara && !it.pantalla && (it.estado == EstadoEnlace.EN_CURSO || it.estado == EstadoEnlace.ESCUCHA) }
            } else {
                emptyList()
            }
            for (p in e.participantes) {
                val enMosaico = galeria && p.hablante && p.estado != EstadoEnlace.ESCUCHA
                if (!p.camara && !p.pantalla && !enMosaico) continue
                val nombre = nombreEnSala(grupo, estadoMotor.contacts, p.peerId)
                val estadoTesela = when {
                    !galeria -> null
                    p.estado == EstadoEnlace.CONECTANDO -> textoConectando
                    p.estado == EstadoEnlace.SIN_SESION -> textoSinSesion
                    p.estado == EstadoEnlace.RECONECTANDO -> textoReconectando
                    p.silenciadoParaMi -> textoSilenciado
                    else -> null
                }
                if (p.camara || enMosaico) {
                    // Su cámara encendida pero fuera de mis cuatro (01-12): su avatar y «Toca para ver su cámara».
                    val recibo = p.camara && !p.camaraSinRecibir
                    teselas.add(
                        TeselaVideoPc(
                            p.peerId, nombre, if (recibo) imagenesDePrueba?.get(p.peerId) ?: video?.de(p.peerId) else null, p.videoNoDisponible,
                            avatar = !recibo, foto = estadoMotor.contacts.firstOrNull { it.peerId == p.peerId }?.foto,
                            hablando = galeria && p.hablando, estado = estadoTesela,
                            sinRecibir = p.camaraSinRecibir, sinCamara = galeria && !p.camara,
                            textoVerCamara = stringResource(Res.string.sala_toca_ver_camara),
                            textoLlegando = stringResource(Res.string.sala_camara_llegando),
                        ),
                    )
                }
                if (p.pantalla) {
                    teselas.add(
                        TeselaVideoPc(
                            ID_PANTALLA + p.peerId, stringResource(Res.string.sala_pantalla_de, nombre),
                            imagenesDePrueba?.get(ID_PANTALLA + p.peerId) ?: video?.dePantalla(p.peerId), p.pantallaNoDisponible, pantalla = true,
                            cargando = cargandoDePrueba?.get(p.peerId) ?: video?.cargandoDe(p.peerId),
                            textoCargando = stringResource(Res.string.sala_pantalla_actualizando),
                        ),
                    )
                }
            }
            // Todas, también las que escuchan; si no caben, el mosaico va en páginas (01-12).
            for (p in oyentes) {
                teselas.add(
                    TeselaVideoPc(
                        p.peerId, nombreEnSala(grupo, estadoMotor.contacts, p.peerId), null, avatar = true,
                        foto = estadoMotor.contacts.firstOrNull { it.peerId == p.peerId }?.foto, estado = textoEscuchando,
                    ),
                )
            }
            // La tesela fijada que ya no está (se fue, apagó la cámara) no cuenta.
            val fijadaViva = fijada?.takeIf { id -> teselas.any { it.id == id } }
            val enGaleria = galeria && teselas.isNotEmpty()
            if (enGaleria) {
                // F-A: el mosaico se queda con todo el sitio entre la cabecera y los botones; «Personas», encima, a la derecha.
                Box(Modifier.weight(1f).fillMaxWidth().testTag("zona-video")) {
                    RejillaVideoSalaPc(
                        teselas, stringResource(Res.string.sala_camara_no_disponible), Modifier.fillMaxSize(),
                        alAmpliar = { ampliada = it },
                        textoAmpliar = stringResource(Res.string.sala_pantalla_ampliar),
                        vista = vistaSala,
                        fijada = fijadaViva,
                        alFijar = { id -> fijada = if (fijadaViva == id) null else id },
                        miId = miPeerId,
                        quienHabla = ultimoQueHabla,
                        textoMosaico = stringResource(Res.string.sala_vista_mosaico),
                        alSoltar = { fijada = null },
                        // 01-12: tocar a quien tiene la cámara encendida y no la recibo la pide; pasar de página, las de esa página.
                        alVerCamara = { id -> enIo { g.verCamara(id) } },
                        alVerPagina = { ids -> enIo { g.camarasVisibles(ids) } },
                        tiraOculta = tiraOculta,
                        alTira = { tiraOculta = !tiraOculta },
                        textoTira = if (tiraOculta) stringResource(Res.string.sala_mostrar_camaras) else stringResource(Res.string.sala_ocultar_camaras),
                    )
                    if (verPersonas) {
                        Column(
                            Modifier.align(Alignment.TopEnd).width(380.dp).fillMaxHeight()
                                .clip(RoundedCornerShape(14.dp)).background(Color(0xF2121A2C))
                                .padding(8.dp).verticalScroll(rememberScrollState()).testTag("panel-personas"),
                        ) { listaSala() }
                    }
                }
                Spacer(Modifier.height(if (compacto) 6.dp else 10.dp))
            } else if (teselas.isNotEmpty()) {
                // Con una pantalla compartida, la rejilla se agranda: la pantalla, grande y entera; las cámaras, en una tira.
                val conPantalla = teselas.any { it.pantalla }
                RejillaVideoSalaPc(
                    teselas, stringResource(Res.string.sala_camara_no_disponible),
                    // Con pantalla, todo el ancho: lo que sobra al lado de la pantalla es para las cámaras.
                    Modifier.weight(if (conPantalla) 5f else 2.2f).widthIn(max = if (conPantalla) Dp.Infinity else 760.dp).fillMaxWidth(),
                    alAmpliar = { ampliada = it },
                    textoAmpliar = stringResource(Res.string.sala_pantalla_ampliar),
                    tiraOculta = tiraOculta,
                    alTira = { tiraOculta = !tiraOculta },
                    textoTira = if (tiraOculta) stringResource(Res.string.sala_mostrar_camaras) else stringResource(Res.string.sala_ocultar_camaras),
                )
                Spacer(Modifier.height(if (compacto) 6.dp else 10.dp))
            }

            // --- En medio: yo y los demás ---
            // Con una pantalla compartida delante (bloque 6), la lista cede su sitio: una fila entera que se desplaza; y
            // en la sala compacta con la ayuda plegada, va con ella (prueba final del 30-11: asomaba medio avatar).
            val hayPantalla = e.participantes.any { it.pantalla }
            if (!plegada && !enGaleria) Column(
                Modifier.then(if (hayPantalla) Modifier.height(64.dp) else Modifier.weight(1f))
                    .widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
            ) {
                listaSala()
            }

            // --- Abajo: lo que acaba de pasar, cómo hablar, lo que se ve y los botones ---
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(8.dp))
                // A quien emite: alguien pide la palabra (§14.5). De uno en uno; el siguiente sale al contestar este.
                val pide = if (e.soyEmisor) e.participantes.firstOrNull { it.pidePalabra } else null
                if (pide != null) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.14f))
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(Res.string.sala_pide_palabra, nombreEnSala(grupo, estadoMotor.contacts, pide.peerId)),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { enIo { g.ahoraNo(pide.peerId) } }) {
                            Text(stringResource(Res.string.sala_ahora_no), color = Color.White.copy(alpha = 0.8f))
                        }
                        TextButton(onClick = {
                            ambito.launch {
                                val dada = withContext(Dispatchers.IO) { runCatching { g.darPalabra(pide.peerId) }.getOrDefault(false) }
                                if (!dada) SalasPc.aviso = AvisoSalaPc(Res.string.sala_no_caben_mas, GestorSala.MAX_HABLANTES.toString())
                            }
                        }) { Text(stringResource(Res.string.sala_dar_palabra), color = VerdeHablaPc) }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                SalasPc.linea?.let { l ->
                    LaunchedEffect(l) {
                        delay(LINEA_MS)
                        if (SalasPc.linea == l) SalasPc.linea = null
                    }
                    val ev = l.evento
                    val texto = when (ev) {
                        is EventoSala.Entro -> stringResource(Res.string.sala_se_ha_unido, nombreEnSala(grupo, estadoMotor.contacts, ev.peerId))
                        is EventoSala.Salio -> stringResource(Res.string.sala_ha_salido, nombreEnSala(grupo, estadoMotor.contacts, ev.peerId))
                        is EventoSala.SinConectar -> stringResource(Res.string.sala_error_conectar, nombreEnSala(grupo, estadoMotor.contacts, ev.peerId))
                        // Sin `else` a propósito: un evento nuevo en el gestor tiene
                        // que traer aquí su texto, no heredar uno genérico.
                        is EventoSala.SinMicro -> stringResource(Res.string.sala_error_sin_micro)
                        is EventoSala.SinSitio -> stringResource(Res.string.sala_sin_sitio, GestorSala.MAX_HABLANTES.toString())
                        is EventoSala.HaySitio -> stringResource(Res.string.sala_hay_sitio)
                        // Lo de que alguien pide la palabra ya tiene su franja con botones: aquí no se repite.
                        is EventoSala.PidePalabra -> null
                        is EventoSala.TienesPalabra -> stringResource(Res.string.sala_tienes_palabra, nombreEmisor)
                        is EventoSala.SinPalabra -> stringResource(Res.string.sala_sin_palabra, nombreEmisor)
                        is EventoSala.AhoraNo -> stringResource(Res.string.sala_ahora_no_dicho, nombreEmisor)
                        is EventoSala.SoloLectura -> stringResource(Res.string.sala_solo_escuchas)
                        is EventoSala.CamarasCompletas -> stringResource(Res.string.sala_camaras_completas, GestorSala.MAX_CAMARAS.toString())
                        is EventoSala.SinCamara -> stringResource(Res.string.sala_sin_camara)
                        is EventoSala.SinPantalla -> stringResource(Res.string.sala_pantalla_no_se_pudo)
                        is EventoSala.Pantalla -> stringResource(
                            if (ev.comparte) Res.string.sala_pantalla_comparte else Res.string.sala_pantalla_deja,
                            nombreEnSala(grupo, estadoMotor.contacts, ev.peerId),
                        )
                    }
                    if (texto != null) {
                        Text(
                            texto,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
                // Mantener para hablar es de quien habla: quien escucha no tiene micro que abrir. Plegado tras «Ayuda y
                // opciones» cuando la pantalla compartida necesita el alto.
                // Sin micrófono (02-12: el Mac mini de las pruebas) no hay nada que mantener ni auriculares que valgan.
                if (mantener && e.hablo && hayMicro && !plegada) {
                    if (!auriculares) {
                        Text(
                            stringResource(Res.string.sala_mantener),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center,
                        )
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(Res.string.sala_auriculares),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = auriculares,
                            onCheckedChange = { si ->
                                // Al encenderlo el micro queda abierto; al apagarlo vuelve a cerrarse hasta que se mantenga.
                                silencioAMano = false
                                teclaAbajo = false
                                botonAbajo = false
                                auriculares = si
                            },
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }
                // «Pasar a escuchar» (§14.4): solo quien habla y puede dejar de hacerlo.
                if (e.hablo && e.puedoPasarAEscuchar && !plegada) {
                    TextButton(enabled = !cambiandoPapel, onClick = { preguntaEscuchar = true }) {
                        Text(stringResource(Res.string.sala_pasar_a_escuchar), color = Color.White.copy(alpha = 0.9f))
                    }
                }
                // Con el tope de cámaras alcanzado, el botón de la mía está apagado, y se dice por qué (§14.4).
                if (e.hablo && e.videoDisponible && !e.camara && e.camaras >= e.topeCamaras) {
                    Text(
                        stringResource(Res.string.sala_camaras_completas, e.topeCamaras.toString()),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                // Mientras comparto pantalla, una marca que no se quita (§2.6 de la nota).
                if (e.pantalla) {
                    MarcaCompartiendoPc { compartirPantalla(null) }
                    Spacer(Modifier.height(6.dp))
                }
                // Lo que ve la red durante la llamada, dicho donde se nota.
                if (!plegada) {
                    Text(
                        stringResource(Res.string.sala_se_ve),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.5f),
                        textAlign = TextAlign.Center,
                    )
                }
                // Con la pantalla de alguien delante en una ventana baja, la ayuda se pliega aquí (y se despliega).
                if (compacto) {
                    TextButton(onClick = { ayudaAbierta = !ayudaAbierta }, modifier = Modifier.testTag("sala-ayuda")) {
                        Text(
                            stringResource(if (ayudaAbierta) Res.string.sala_ayuda_ocultar else Res.string.sala_ayuda_mostrar) +
                                if (ayudaAbierta) "  ▴" else "  ▾",
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                }
                Spacer(Modifier.height(if (compacto) 4.dp else 18.dp))
                // Quien escucha en una llamada (01-12): que lo sepa y sepa cómo pasar a hablar.
                if (!e.hablo && e.clase == ClaseSala.LLAMADA) {
                    Text(
                        stringResource(if (e.puedoPedirPalabra) Res.string.sala_oyente_como_hablar else Res.string.sala_solo_puedes_escuchar),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("aviso-oyente"),
                    )
                }
                // Con la cámara son cinco botones: en un iPhone estrecho no caben en una fila, y el último baja.
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!e.hablo) {
                        // Quien escucha: su micro está cerrado de verdad. Donde se puede, el botón es pedir la
                        // palabra (o tomarla, si quien emite ya la ha dado: el micro no se abre solo).
                        if (e.puedoPedirPalabra) {
                            BotonLlamadaPc(
                                Res.drawable.ic_microfono,
                                stringResource(
                                    when {
                                        e.tengoPalabra -> Res.string.sala_hablar
                                        e.pidoPalabra -> Res.string.sala_retirar_peticion
                                        else -> Res.string.sala_pedir_palabra
                                    },
                                ),
                                activo = e.tengoPalabra || e.pidoPalabra,
                                // Mientras dura un «Ahora no» recién dicho no se puede volver a pedir (O202): es un momento.
                                habilitado = !cambiandoPapel && !e.palabraNegada,
                            ) { palabra() }
                        }
                    } else if (!hayMicro) {
                        // Hablo sin micrófono (01-12: el Mac mini de las pruebas): el micro, «No disponible», sin pulsar.
                        BotonLlamadaPc(
                            Res.drawable.ic_microfono_tachado, stringResource(Res.string.no_disponible), activo = true, habilitado = false,
                            etiquetaPrueba = "micro-no-disponible",
                        ) {}
                    } else if (mantener && !auriculares) {
                        // El micro del PC sin auriculares: abierto solo mientras se mantiene.
                        BotonMantenerPc(stringResource(Res.string.sala_mantener_boton), abierto = !e.silenciado) { botonAbajo = it }
                    } else {
                        // Tachado si está silenciado o si este aparato no tiene micro (entonces no se pulsa).
                        val tachado = e.silenciado || !hayMicro
                        BotonLlamadaPc(
                            if (tachado) Res.drawable.ic_microfono_tachado else Res.drawable.ic_microfono,
                            stringResource(Res.string.llamada_silenciar), activo = tachado, habilitado = hayMicro,
                        ) {
                            if (mantener) {
                                silencioAMano = !silencioAMano
                            } else {
                                enIo { g.silenciar(!e.silenciado) }
                            }
                        }
                    }
                    // El altavoz solo existe donde se cancela el eco (el iPhone).
                    if (!mantener) {
                        BotonLlamadaPc(Res.drawable.ic_altavoz, stringResource(Res.string.llamada_altavoz), activo = e.altavoz) {
                            enIo { g.altavoz(!e.altavoz) }
                        }
                    }
                    // La cámara es de quien habla (§7.1). Donde no hay vídeo (el snap): «No disponible», apagado.
                    if (e.hablo) {
                        // La cámara, independiente de la pantalla (opción B).
                        val camaraEncendida = e.camara
                        BotonLlamadaPc(
                            if (camaraEncendida) Res.drawable.ic_video else Res.drawable.ic_video_tachado,
                            stringResource(if (e.videoDisponible) Res.string.llamada_camara else Res.string.no_disponible),
                            activo = camaraEncendida,
                            habilitado = !cambiandoCamara && e.videoDisponible && (e.camara || e.puedoEncenderCamara),
                        ) {
                            // Se apaga mientras arranca: pulsarlo cuatro veces no abre cuatro cámaras.
                            cambiandoCamara = true
                            val encender = !camaraEncendida
                            ambito.launch {
                                val r = withContext(Dispatchers.IO) { runCatching { g.camara(encender) }.getOrNull() }
                                when (r) {
                                    CamaraSala.COMPLETO -> SalasPc.aviso = AvisoSalaPc(Res.string.sala_camaras_completas, GestorSala.MAX_CAMARAS.toString())
                                    CamaraSala.SIN_CAMARA, null -> SalasPc.aviso = AvisoSalaPc(Res.string.sala_sin_camara)
                                    else -> {}
                                }
                                cambiandoCamara = false
                            }
                        }
                    }
                    // Compartir pantalla (bloque 6): de quien habla, en la plaza de su cámara. Donde no se puede (macOS,
                    // Wayland, el snap, el iPhone): «No disponible», apagado y sin motivos.
                    if (e.hablo) {
                        val puedePantalla = PantallaCompartidaPc.disponible && e.videoDisponible
                        BotonLlamadaPc(
                            Res.drawable.ic_pantalla,
                            stringResource(
                                when {
                                    !puedePantalla -> Res.string.no_disponible
                                    e.pantalla -> Res.string.sala_pantalla_dejar
                                    else -> Res.string.sala_pantalla_boton
                                },
                            ),
                            activo = e.pantalla,
                            habilitado = puedePantalla && !cambiandoPantalla && (e.pantalla || e.puedoCompartirPantalla),
                        ) {
                            if (e.pantalla) compartirPantalla(null) else dialogoPantalla = true
                        }
                    }
                    // La distorsión es de la voz que sale: quien escucha no tiene nada que distorsionar.
                    if (e.hablo) {
                        BotonLlamadaPc(Res.drawable.ic_microfono_distorsion, stringResource(Res.string.llamada_distorsion), activo = e.distorsion) {
                            enIo { g.distorsion(!e.distorsion) }
                        }
                    }
                    BotonLlamadaPc(
                        Res.drawable.ic_telefono,
                        // Quien emite un directo no «sale»: lo termina, y para todos (§14.5).
                        stringResource(if (e.soyEmisor) Res.string.directo_terminar else Res.string.sala_salir),
                        color = RojoColgarPc, giro = 135f, habilitado = !saliendo,
                    ) {
                        if (e.soyEmisor && !e.esperando) {
                            preguntaTerminar = true
                        } else {
                            saliendo = true
                            enIo { g.salir() }
                        }
                    }
                }
            }
        }
        // La pantalla compartida ampliada (bloque 6): encima de toda la sala, entera; un clic la devuelve a su sitio.
        val deAmpliada = ampliada?.let { id -> e.participantes.firstOrNull { ID_PANTALLA + it.peerId == id && it.pantalla } }
        if (deAmpliada != null) {
            val img = (imagenesDePrueba?.get(ID_PANTALLA + deAmpliada.peerId) ?: video?.dePantalla(deAmpliada.peerId))?.collectAsState()?.value
            Box(
                Modifier.fillMaxSize().background(Color.Black)
                    .pointerInput(Unit) { detectTapGestures(onDoubleTap = { ampliada = null }) }
                    .testTag("pantalla-ampliada"),
                contentAlignment = Alignment.Center,
            ) {
                // Sin tira ni textos; con lupa (la rueda amplía, arrastrar mueve). Esc, doble clic o «Cerrar» vuelven.
                if (img != null) ImagenConLupaPc(img, "", Modifier.fillMaxSize(), "lupa-completa")
                Text(
                    stringResource(Res.string.sala_pantalla_de, nombreEnSala(grupo, estadoMotor.contacts, deAmpliada.peerId)),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 8.dp, vertical = 3.dp),
                )
                TextButton(onClick = { ampliada = null }, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Text(stringResource(Res.string.close), color = Color.White)
                }
            }
        }
    }

    // F-C: mientras comparto, la barra flotante (encima de todo, fuera de la ventana): con ella puedo minimizar PrivChat.
    // Solo con medios de vídeo de verdad (una llamada): en las capturas y pruebas no se abre ninguna ventana.
    BarraCompartiendoPc(visible = e.pantalla && video != null) {
        ContenidoBarraCompartiendoPc(
            microAbierto = !e.silenciado,
            mantenerParaHablar = mantener && !auriculares && hayMicro,
            camara = e.camara,
            puedeCamara = e.videoDisponible && (e.camara || e.puedoEncenderCamara),
            alMicro = { abrir ->
                when {
                    mantener && !auriculares -> botonAbajo = abrir
                    mantener -> silencioAMano = !abrir
                    else -> enIo { g.silenciar(!abrir) }
                }
            },
            alCamara = {
                val encender = !e.camara
                ambito.launch { withContext(Dispatchers.IO) { runCatching { g.camara(encender) } } }
            },
            alDejar = { compartirPantalla(null) },
            alVolver = { volverALaLlamadaPc() },
        )
    }

    if (preguntaEscuchar) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { preguntaEscuchar = false },
            title = { Text(stringResource(Res.string.sala_pasar_a_escuchar)) },
            text = { Text(stringResource(Res.string.sala_pasar_a_escuchar_texto)) },
            confirmButton = {
                TextButton(onClick = {
                    // Se cierra antes de pedir: un segundo clic ya no tiene dónde caer.
                    preguntaEscuchar = false
                    if (!cambiandoPapel) {
                        cambiandoPapel = true
                        ambito.launch {
                            withContext(Dispatchers.IO) { runCatching { g.pasarAEscuchar() } }
                            // El micro ya no es mío: nada de lo de «mantener» se queda puesto.
                            teclaAbajo = false
                            botonAbajo = false
                            auriculares = false
                            silencioAMano = false
                            cambiandoPapel = false
                        }
                    }
                }) { Text(stringResource(Res.string.sala_pasar_a_escuchar)) }
            },
            dismissButton = { TextButton(onClick = { preguntaEscuchar = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
    if (preguntaTerminar) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { preguntaTerminar = false },
            title = { Text(stringResource(Res.string.directo_titulo)) },
            text = { Text(stringResource(Res.string.directo_terminar_pregunta)) },
            confirmButton = {
                TextButton(onClick = {
                    preguntaTerminar = false
                    if (!saliendo) {
                        saliendo = true
                        enIo { g.salir() }
                    }
                }) { Text(stringResource(Res.string.directo_terminar)) }
            },
            dismissButton = { TextButton(onClick = { preguntaTerminar = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

/**
 * Una persona de la sala: su cara dentro del aro, su nombre y, debajo, cómo
 * va su enlace y —si se ha tocado la fila— su línea de calidad. El menú sale
 * con el «⋮» o con el botón derecho.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilaSalaPc(
    nombre: String,
    id: String,
    foto: ByteArray?,
    hablando: Boolean,
    estado: String?,
    calidad: String?,
    alPulsar: (() -> Unit)?,
    menuAbierto: Boolean,
    /** null = sin menú (mi propia fila). */
    alAbrirMenu: (() -> Unit)?,
    alCerrarMenu: () -> Unit,
    opciones: List<OpcionSalaPc>,
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (alAbrirMenu != null) Modifier.onClick(matcher = PointerMatcher.mouse(PointerButton.Secondary), onClick = alAbrirMenu)
                else Modifier,
            )
            .then(if (alPulsar != null) Modifier.clickable(onClick = alPulsar) else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // El aro: se enciende cuando se le oye. Lo calcula este aparato con lo
        // que suena; nadie avisa de que está hablando.
        Box(
            Modifier.size(52.dp).border(3.dp, if (hablando) VerdeHablaPc else Color.White.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Avatar(nombre = nombre, id = id, foto = foto, tamano = 42.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(nombre, style = MaterialTheme.typography.bodyLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (estado != null) {
                Text(estado, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
            }
            if (calidad != null) {
                Text(calidad, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.55f))
            }
        }
        if (alAbrirMenu != null) {
            Box {
                IconButton(onClick = alAbrirMenu) {
                    IconoOpciones(stringResource(Res.string.opciones), color = Color.White.copy(alpha = 0.8f))
                }
                DropdownMenu(expanded = menuAbierto, onDismissRequest = alCerrarMenu) {
                    for (o in opciones) {
                        DropdownMenuItem(
                            text = { Text(o.texto) },
                            onClick = {
                                alCerrarMenu()
                                o.accion()
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * El botón de «mantener para hablar»: redondo como los demás de la llamada,
 * pero no se pulsa, se **mantiene**. Avisa con true al bajar y con false al
 * levantar (o si el gesto se pierde, o si el botón desaparece a mitad).
 */
@Composable
private fun BotonMantenerPc(etiqueta: String, abierto: Boolean, alMantener: (Boolean) -> Unit) {
    val mantenerActual by rememberUpdatedState(alMantener)
    // Si el botón se va con el dedo puesto, el micro no se queda abierto.
    DisposableEffect(Unit) {
        onDispose { mantenerActual(false) }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(if (enTelefono) 72.dp else 100.dp)) {
        Box(
            Modifier.size(62.dp).clip(CircleShape)
                .background(if (abierto) Color.White else Color.White.copy(alpha = 0.16f))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val bajada = awaitFirstDown()
                        mantenerActual(true)
                        // Hasta que ese puntero se levante o deje de llegar.
                        while (true) {
                            val evento = awaitPointerEvent()
                            val cambio = evento.changes.firstOrNull { it.id == bajada.id } ?: break
                            if (!cambio.pressed) break
                        }
                        mantenerActual(false)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            IconoPc(
                if (abierto) Res.drawable.ic_microfono else Res.drawable.ic_microfono_tachado,
                etiqueta, tamano = 28.dp,
                color = if (abierto) Color(0xFF1B1F3B) else Color.White,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center, maxLines = 2)
    }
}
// ---------------- Escribir en el chat sin salir de la llamada (29-11-2026) ----------------

/** Lo que mide la barra de la sala recogida, sin el margen de arriba del teléfono. */
internal val ALTO_BARRA_SALA = 56.dp

/** El ancho del chat abierto al lado de la sala, y la ventana mínima para que quepan los dos. */
internal val ANCHO_CHAT_EN_SALA = 420.dp
internal val ANCHO_MINIMO_SALA_CON_CHAT = 980.dp

/** Un chat que se pide abrir desde fuera de la pantalla principal (el botón «Chat» de la sala). Lo recoge [PantallaPrincipal]. */
internal object ChatPedido {
    var id by mutableStateOf<String?>(null)
}

/**
 * El chat en el que se escribe durante la sala [e]: el del grupo; en un directo para contactos, el 1:1 con quien emite
 * (no hay grupo). Quien emite un directo para contactos no tiene uno solo: null (se recoge la sala y elige él).
 */
internal fun chatDeLaSala(e: EstadoSala.Activa): String? = when {
    e.clase != ClaseSala.DIRECTO_CONTACTOS -> e.groupId.takeIf { it.isNotEmpty() }
    e.soyEmisor -> null
    else -> e.emisor
}

/** Lo que hay que dejarle arriba a la barra de la sala recogida (0 si no hay barra): el margen del teléfono y su alto. */
@Composable
internal fun altoDeLaBarraDeSala(): Dp {
    // También la barra de una llamada 1:1 recogida para escribir en su chat (01-12, LlamadaChatPc.kt).
    val llamada = LlamadaChatPc.activa && LlamadaChatPc.minimizada
    val sala = SalasPc.minimizada && (SalasPc.estado is EstadoSala.Activa || ModoCapturas.activo)
    if (!llamada && !sala) return 0.dp
    return WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding() + ALTO_BARRA_SALA
}

/**
 * La sala en sus tres formas, **sin sacar su pantalla de la composición** (su micro, «mantener para hablar» y sus
 * cámaras siguen como estaban):
 *
 * - a pantalla entera, como siempre;
 * - en el PC, con sitio: con el chat de la sala **a su lado**;
 * - **recogida** en una barra arriba, con la app debajo: en el teléfono es lo que hace «Chat»; en el PC, lo que hace
 *   «Minimizar» o una ventana estrecha.
 *
 * Con la app bloqueada no se abre ningún chat (ni al lado ni debajo se ve nada: está la pantalla del PIN) y la barra no
 * lleva nombres.
 */
@Composable
private fun SalaConSuChatPc(servicios: ServiciosEscritorio, e: EstadoSala.Activa, bloqueada: Boolean) {
    val minimizada = SalasPc.minimizada
    val chat = chatDeLaSala(e)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cabeAlLado = !enTelefono && maxWidth >= ANCHO_MINIMO_SALA_CON_CHAT
        val conChat = SalasPc.conChat && cabeAlLado && !minimizada && !bloqueada && chat != null
        // La ventana se estrecha con el chat al lado: pasa a la barra, con ese chat debajo.
        LaunchedEffect(cabeAlLado) {
            if (!cabeAlLado && SalasPc.conChat) {
                SalasPc.conChat = false
                ChatPedido.id = chat
                SalasPc.minimizada = true
            }
        }
        // A pantalla entera (al entrar, y al volver de la barra), el teclado se cierra en el teléfono (O315). Recogida en
        // la barra no: debajo está el chat, y ahí sí se escribe.
        if (!minimizada) CerrarTecladoAlAparecer(e.idSala)
        Row(if (minimizada) Modifier.requiredSize(0.dp).clipToBounds() else Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight()) {
                // En las capturas, las cámaras son dibujos.
                val imagenes = if (ModoCapturas.activo && e.camaras > 0) {
                    remember(e.idSala) { (listOf(servicios.engine.peerId) + e.participantes.map { it.peerId }).mapIndexed { i, id -> id to imagenDeDemoVideo(i) }.toMap() }
                } else null
                PantallaSalaPc(
                    servicios, e, imagenes,
                    oculta = minimizada,
                    alChat = {
                        when {
                            // Con sitio y sin bloquear, al lado; el mismo botón lo cierra.
                            chat != null && cabeAlLado && !bloqueada -> SalasPc.conChat = !SalasPc.conChat
                            else -> {
                                // En el teléfono (o sin sitio): la sala se recoge y debajo queda ese chat.
                                if (!bloqueada) ChatPedido.id = chat
                                SalasPc.conChat = false
                                SalasPc.minimizada = true
                            }
                        }
                    },
                    alMinimizar = if (enTelefono) null else ({ SalasPc.conChat = false; SalasPc.minimizada = true }),
                    // Con la app bloqueada no se abre nada debajo.
                    alPerfil = if (bloqueada) null else ({ peer ->
                        PerfilAlAbrir.chatId = peer
                        ChatPedido.id = peer
                        SalasPc.conChat = false
                        SalasPc.minimizada = true
                    }),
                )
            }
            if (conChat) {
                Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                Box(Modifier.width(ANCHO_CHAT_EN_SALA).fillMaxHeight()) { ChatDeLaSalaPc(servicios, chat!!) }
            }
        }
        if (minimizada) BarraSalaPc(servicios, e, bloqueada)
    }
}

/** El chat de la sala, a su lado: la conversación de siempre (la misma que se abre desde la lista). */
@Composable
private fun ChatDeLaSalaPc(servicios: ServiciosEscritorio, chatId: String) {
    val estado by servicios.engine.state.collectAsState()
    val grupo = estado.grupo(chatId)
    val contacto = estado.contact(chatId)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
            grupo != null -> Conversacion(
                servicios = servicios, chatId = chatId, esGrupo = true,
                soloLectura = grupo.soloLectura || grupo.caducado || !grupo.enLista,
                mensajes = estado.messages(chatId), grupo = grupo, contactos = estado.contacts,
                // Ir a otro chat (el perfil de un miembro): la sala se recoge y se abre debajo.
                alAbrirChat = { id -> ChatPedido.id = id; SalasPc.conChat = false; SalasPc.minimizada = true },
            )
            contacto != null -> Conversacion(
                servicios = servicios, chatId = chatId, esGrupo = false,
                soloLectura = contacto.caducado || contacto.bloqueado || !contacto.tieneSesion || contacto.pendienteClaves || contacto.sesionRota,
                mensajes = estado.messages(chatId), contacto = contacto, contactos = estado.contacts,
                alAbrirChat = { id -> ChatPedido.id = id; SalasPc.conChat = false; SalasPc.minimizada = true },
            )
        }
    }
}

/**
 * La sala recogida: una barra fija arriba, con la app debajo. Dice de qué llamada es y cuántos hay, y lleva el
 * micrófono, colgar y «Volver» (también se vuelve tocando la barra). **Con la app bloqueada no lleva nombres.** El
 * vídeo no se ve aquí; la cámara propia sigue como estuviera (lo dice su icono).
 */
@Composable
private fun BarraSalaPc(servicios: ServiciosEscritorio, e: EstadoSala.Activa, bloqueada: Boolean) {
    val estadoMotor by servicios.engine.state.collectAsState()
    val g = servicios.salas
    val ambito = rememberCoroutineScope()
    // «Colgar» pulsado: se apaga hasta que la sala se cierre (cuatro pulsaciones, una salida).
    var saliendo by remember(e.idSala) { mutableStateOf(false) }
    val mantener = remember { !cancelaElEco() }
    val volver = { SalasPc.minimizada = false }
    val grupo = estadoMotor.grupo(e.groupId)
    val titulo = when {
        bloqueada -> stringResource(Res.string.sala_barra_en_curso)
        e.clase == ClaseSala.LLAMADA -> stringResource(Res.string.sala_barra_llamada, grupo?.nombre.orEmpty())
        e.soyEmisor -> stringResource(Res.string.directo_titulo)
        else -> stringResource(Res.string.sala_linea_directo, e.emisor?.let { nombreEnSala(grupo, estadoMotor.contacts, it) }.orEmpty())
    }
    val dentro = 1 + e.participantes.count { it.estado == EstadoEnlace.EN_CURSO || it.estado == EstadoEnlace.ESCUCHA }
    Row(
        Modifier.fillMaxWidth()
            .background(FondoLlamadaPc)
            .clickable(onClick = volver)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .height(ALTO_BARRA_SALA)
            .padding(start = 14.dp, end = 4.dp)
            .testTag("barra-de-sala"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (e.clase == ClaseSala.LLAMADA) VerdeHablaPc else RojoColgarPc))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(Res.string.sala_contador, dentro.toString()) + " · " + cronometro(e.desdeMs),
                style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (e.pantalla) {
            // Recogida también se ve que comparto, y se puede dejar de compartir sin volver (§2.6 de la nota).
            MarcaCompartiendoPc(compacta = true) { ambito.launch(Dispatchers.IO) { runCatching { g.pantalla(null) } } }
            Spacer(Modifier.width(6.dp))
        }
        if (e.camara) {
            IconoPc(Res.drawable.ic_video, stringResource(Res.string.llamada_camara), tamano = 18.dp, color = Color.White.copy(alpha = 0.85f))
            Spacer(Modifier.width(6.dp))
        }
        if (e.hablo) {
            val tachado = e.silenciado
            IconButton(onClick = {
                when {
                    // En el PC sin auriculares el micro solo se abre manteniendo: eso está en la pantalla de la llamada.
                    mantener && !SalasPc.auriculares -> volver()
                    mantener -> SalasPc.silencioAMano = !SalasPc.silencioAMano
                    else -> ambito.launch(Dispatchers.IO) { runCatching { g.silenciar(!e.silenciado) } }
                }
            }) {
                IconoPc(
                    if (tachado) Res.drawable.ic_microfono_tachado else Res.drawable.ic_microfono,
                    stringResource(Res.string.llamada_silenciar), tamano = 22.dp, color = Color.White,
                )
            }
        }
        IconButton(
            enabled = !saliendo,
            onClick = {
                // Quien emite un directo lo termina para todos: eso se pregunta, y la pregunta está en su pantalla.
                if (e.soyEmisor && !e.esperando) {
                    volver()
                } else if (!saliendo) {
                    saliendo = true
                    ambito.launch(Dispatchers.IO) { runCatching { g.salir() } }
                }
            },
        ) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(RojoColgarPc), contentAlignment = Alignment.Center) {
                IconoPc(Res.drawable.ic_telefono, stringResource(if (e.soyEmisor) Res.string.directo_terminar else Res.string.sala_salir), modifier = Modifier.rotate(135f), tamano = 18.dp, color = Color.White)
            }
        }
        TextButton(onClick = volver) { Text(stringResource(Res.string.sala_volver), color = Color.White, maxLines = 1) }
    }
}

/** Lo que antecede al `peer_id` en la tesela (y la imagen de prueba) de la pantalla compartida de alguien. */
internal const val ID_PANTALLA = "pantalla:"

/**
 * Por debajo de este alto, con la pantalla compartida de alguien delante, la sala se compacta (prueba final del
 * 30-11): cabecera en una línea y la ayuda plegada, para que la pantalla tenga el alto. Incluye una ventana
 * maximizada de 1920×1080 (sin compactar, ahí la pantalla se quedaba en el 51 % del alto).
 */
internal val ALTO_SALA_COMPACTA = 1100.dp

/** «Compartiendo pantalla · Dejar de compartir»: mientras comparto, en la sala y en su barra recogida (bloque 6). */
@Composable
private fun MarcaCompartiendoPc(compacta: Boolean = false, alDejar: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(RojoColgarPc.copy(alpha = 0.85f))
            .padding(start = 10.dp, end = 2.dp)
            .testTag("compartiendo-pantalla"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconoPc(Res.drawable.ic_pantalla, "", tamano = if (compacta) 14.dp else 16.dp, color = Color.White)
        Spacer(Modifier.width(6.dp))
        if (!compacta) {
            Text(stringResource(Res.string.sala_pantalla_compartiendo), style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
            Text(" · ", style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
        TextButton(onClick = alDejar) {
            Text(stringResource(Res.string.sala_pantalla_dejar), style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
        }
    }
}
