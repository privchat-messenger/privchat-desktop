package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.p2pmsg.protocol.DirectoCanal
import es.secureaudit.privchat.chat.CanalPropioUi
import es.secureaudit.privchat.chat.DirectosCanal
import es.secureaudit.privchat.chat.EmpezarDirectoCanal
import es.secureaudit.privchat.chat.EstadoDirectoCanal
import es.secureaudit.privchat.chat.FaseVerDirecto
import es.secureaudit.privchat.chat.FinDirectoCanal
import es.secureaudit.privchat.chat.PostUi
import es.secureaudit.privchat.chat.VerDirectoCanal
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_aviso_antiguos
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_camara_apagada
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_cargando
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_cortado
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_emitiendo
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_emitir_cuantos
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_emitir_texto
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_emitir_titulo
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_emitir_texto_video
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_empezar
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_en_directo
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_entrar
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_guardado_hasta
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_guardado_ocupa
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_guardando
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_guardar
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_lleno
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_lleno_emisor
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_micro_no_arranca
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_no_disponible
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_ocupado
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_preparando
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_reaccion_1
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_reaccion_2
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_reaccion_3
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_reaccion_4
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_reaccion_cuenta
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_reaccionar
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_salir
import es.secureaudit.privchat.escritorio.app.recursos.directo_subtitulos_atrasado
import es.secureaudit.privchat.escritorio.app.recursos.directo_subtitulos_etiqueta
import es.secureaudit.privchat.escritorio.app.recursos.directo_subtitulos_falta
import es.secureaudit.privchat.escritorio.app.recursos.directo_subtitulos_no_disponible
import es.secureaudit.privchat.escritorio.app.recursos.directo_subtitulos_poner
import es.secureaudit.privchat.escritorio.app.recursos.directo_subtitulos_quitar
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_sin_claves
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_sin_micro
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_sin_respuesta
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_sin_tor
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_solo_voz
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_tarjeta_emitiendo
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_tarjeta_terminado
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_terminado
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_terminar
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_tope
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_video_datos
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_ver_guardado
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_ver_texto
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_ver_texto2
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_ver_titulo
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_viendo
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_viendo_video
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_viendo_guardado
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_voz_y_video
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_ya_no_esta
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_ya_no_se_guarda
import es.secureaudit.privchat.escritorio.app.recursos.llamada_camara
import es.secureaudit.privchat.escritorio.app.recursos.llamada_cambiar_camara
import es.secureaudit.privchat.escritorio.app.recursos.sala_sin_camara
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.IconButton
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_ampliar
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_micro_silenciado
import es.secureaudit.privchat.escritorio.app.recursos.directo_canal_reducir
import es.secureaudit.privchat.escritorio.app.recursos.ic_ampliar
import es.secureaudit.privchat.escritorio.app.recursos.ic_cambiar_camara
import es.secureaudit.privchat.escritorio.app.recursos.ic_detener
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono_tachado
import es.secureaudit.privchat.escritorio.app.recursos.ic_reducir
import es.secureaudit.privchat.escritorio.app.recursos.ic_video
import es.secureaudit.privchat.escritorio.app.recursos.ic_video_tachado
import es.secureaudit.privchat.escritorio.app.recursos.llamada_microfono

/*
 * El directo de canal por segmentos en el escritorio y en el iPhone
 * (docs/diseno-llamadas-grupo-y-directos.md §9, §14.7 y §14.8; fase 5): la
 * tarjeta del muro, la banda de arriba mientras se emite o se mira, y los dos
 * diálogos (emitir, y el aviso de la primera vez que se entra). Desde la fase 6
 * (§9.6), en la banda van también las reacciones: cuatro botones con su cuenta
 * para quien mira, y las cuatro cuentas para quien emite. Desde la fase 7
 * (§9.9), el directo puede llevar la cámara de quien emite: se elige al
 * empezar («Solo voz» o «Voz y vídeo») y la imagen va bajo la banda, al paso
 * de la voz. Cámara y pantalla son las de las salas (`MediosVideoSalaPc`).
 */

/**
 * Solo capturas (`--pantalla=directo-<cuál>`, como las de la sala): un directo
 * **de mentira** sobre los canales de la demostración, para enseñar cómo queda
 * cada pantalla sin Tor ni micrófono. `emisor` y `emitir` (el diálogo), en el
 * canal propio; `mirando`, `aviso` (el de la primera vez) y `guardado`, en el
 * que se sigue. `reaccionando` es `mirando` con una reacción recién pulsada,
 * aún sin salir. `videoemisor`, `videoemitir` y `videomirando` son lo mismo
 * con vídeo (la imagen, un dibujo fijo: aquí no hay cámara ni descodificador);
 * `videoampliado`, la vista a ventana entera de quien mira; `videoemisorapagado`,
 * quien emite con la cámara apagada y el micrófono silenciado; `entrando`, la
 * tarjeta mientras el onion del directo aún no ha contestado.
 * Fuera de las capturas es null y no hace nada.
 */
internal object DirectoCanalDePrueba {
    var cual: String? by mutableStateOf(null)
    private val ID = ByteArray(DirectoCanal.ID_BYTES) { 7 }
    private val idHex = ID.joinToString("") { "07" }

    fun estado(canalId: String): EstadoDirectoCanal? = when (cual) {
        "emisor" -> EstadoDirectoCanal.Emitiendo(canalId, idHex, ahoraMs() - 754_000, false, 12, 14, 125, true, false, DirectosCanal.AFORO_VOZ, listOf(23, 9, 2, 14))
        "mirando" -> EstadoDirectoCanal.Viendo(canalId, idHex, FaseVerDirecto.SONANDO, false, 40, -1, 0, listOf(23, 9, 2, 14))
        "reaccionando" -> EstadoDirectoCanal.Viendo(canalId, idHex, FaseVerDirecto.SONANDO, false, 40, -1, 0, listOf(23, 9, 2, 14), 1)
        "videoemisor" -> EstadoDirectoCanal.Emitiendo(
            canalId, idHex, ahoraMs() - 754_000, false, 9, 11, 75, true, false, DirectosCanal.AFORO_VIDEO, listOf(23, 9, 2, 14), conVideo = true, camara = true,
            guardadoBytes = 75L * 190_000,
        )
        "videomirando", "videoampliado" -> EstadoDirectoCanal.Viendo(canalId, idHex, FaseVerDirecto.SONANDO, false, 40, -1, 0, listOf(23, 9, 2, 14), conVideo = true)
        // Quien emite con la cámara apagada y el micrófono silenciado: los dos botones, tachados.
        "videoemisorapagado" -> EstadoDirectoCanal.Emitiendo(
            canalId, idHex, ahoraMs() - 754_000, false, 9, 11, 75, true, true, DirectosCanal.AFORO_VIDEO, listOf(23, 9, 2, 14), conVideo = true, camara = false,
            guardadoBytes = 75L * 190_000,
        )
        // He pulsado «Entrar» y el onion del directo aún no ha contestado: no hay banda, lo dice la tarjeta.
        "entrando" -> EstadoDirectoCanal.Viendo(canalId, idHex, FaseVerDirecto.CARGANDO, false, -1, -1, 0, entrando = true)
        else -> null
    }

    /** Si la pantalla de prueba es de un directo con vídeo. */
    val conVideo: Boolean get() = cual?.startsWith("video") == true

    /**
     * Solo capturas (`--pantalla=ajustes-almacenamiento`): dos directos guardados **de mentira** en el canal propio de
     * la demostración, uno con vídeo y otro de voz, para enseñar su tarjeta de Almacenamiento. Fuera de las capturas, null.
     * Siembra los canales de la demostración si aún no están: escribe en la base, fuera del hilo que pinta.
     */
    fun guardadosDeDemo(servicios: ServiciosEscritorio): List<es.secureaudit.privchat.chat.DirectoGuardado>? {
        if (!ModoCapturas.activo) return null
        val canal = canalesDeDemoParaElDirecto(servicios).first ?: return null
        val ahora = ahoraMs()
        return listOf(
            es.secureaudit.privchat.chat.DirectoGuardado(canal, idHex, ahora - 5_400_000, ahora + 82_800_000, 93_400_000, 320, true, false),
            es.secureaudit.privchat.chat.DirectoGuardado(canal, "08".repeat(16), ahora - 30_000_000, ahora + 58_000_000, 4_915_200, 300, false, false),
        )
    }

    /** El canal de la demostración que lleva el directo de mentira: su fila de la lista de chats también lo dice. */
    var canal: String? by mutableStateOf(null)

    /** Las publicaciones de [canalId] para la fila de la lista: con la tarjeta de mentira detrás, si es el de la demostración. */
    fun enLista(canalId: String, posts: List<PostUi>): List<PostUi> = if (cual != null && canal == canalId) posts + listOfNotNull(post(posts)) else posts

    /** La tarjeta del directo, detrás de la última publicación: en vivo, o terminado y guardado. */
    fun post(posts: List<PostUi>): PostUi? {
        val c = cual?.takeIf { it != "emitir" && it != "videoemitir" } ?: return null
        val ahora = ahoraMs()
        val guardado = c == "guardado"
        val marcas = DirectoCanal.MARCA_VOZ or DirectoCanal.MARCA_SE_GUARDA or (if (guardado) DirectoCanal.MARCA_TERMINADO else 0) or
            (if (conVideo) DirectoCanal.MARCA_VIDEO else 0)
        val segundos = if (conVideo) DirectoCanal.SEGUNDOS_VIDEO else DirectoCanal.SEGUNDOS_VOZ
        val r = DirectoCanal.Registro(ID, marcas, segundos, "d".repeat(56) + ".onion", ahora - (if (guardado) 5_400_000 else 754_000), if (guardado) 320 else 0, -1)
        return PostUi(
            seq = (posts.maxOfOrNull { it.seq } ?: 0) + 1, texto = "",
            fechaSegundos = (ahora - (if (guardado) 3_480_000 else 754_000)) / 1000.0,
            tipoMedia = es.secureaudit.p2pmsg.protocol.Canal.CUERPO_DIRECTO, media = DirectoCanal.encodeRegistro(r),
        )
    }
}

/** Lo que se le dice a quien pulsa y no se puede: cada cosa con su nombre. */
private fun textoDe(r: EmpezarDirectoCanal): StringResource? = when (r) {
    EmpezarDirectoCanal.HECHO -> null
    EmpezarDirectoCanal.SIN_TOR -> Res.string.directo_canal_sin_tor
    EmpezarDirectoCanal.SIN_MICRO -> Res.string.directo_canal_sin_micro
    EmpezarDirectoCanal.OCUPADO -> Res.string.directo_canal_ocupado
    EmpezarDirectoCanal.SIN_CANAL -> Res.string.directo_canal_no_disponible
    EmpezarDirectoCanal.SIN_CAMARA -> Res.string.sala_sin_camara
}

private fun textoDe(r: VerDirectoCanal): StringResource? = when (r) {
    VerDirectoCanal.HECHO -> null
    VerDirectoCanal.SIN_TOR -> Res.string.directo_canal_sin_tor
    VerDirectoCanal.OCUPADO -> Res.string.directo_canal_ocupado
    VerDirectoCanal.SIN_CLAVES -> Res.string.directo_canal_sin_claves
    VerDirectoCanal.NO_DISPONIBLE -> Res.string.directo_canal_no_disponible
}

private fun textoDe(f: FinDirectoCanal): StringResource? = when (f) {
    FinDirectoCanal.PROPIO -> null
    FinDirectoCanal.TERMINADO -> Res.string.directo_canal_terminado
    FinDirectoCanal.CORTADO -> Res.string.directo_canal_cortado
    FinDirectoCanal.SIN_TOR -> Res.string.directo_canal_sin_tor
    FinDirectoCanal.SIN_MICRO -> Res.string.directo_canal_micro_no_arranca
    FinDirectoCanal.SIN_CAMARA -> Res.string.sala_sin_camara
    FinDirectoCanal.TOPE -> Res.string.directo_canal_tope
    FinDirectoCanal.YA_NO_ESTA -> Res.string.directo_canal_ya_no_esta
    FinDirectoCanal.SIN_RESPUESTA -> Res.string.directo_canal_sin_respuesta
}

private fun reloj(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val m = s / 60
    return if (m >= 60) "${m / 60}:${(m % 60).toString().padStart(2, '0')}:${(s % 60).toString().padStart(2, '0')}"
    else "$m:${(s % 60).toString().padStart(2, '0')}"
}

/**
 * La tarjeta de un directo en el muro del canal: una por directo (el registro
 * de fin tapa al de inicio). En vivo, «Entrar»; terminado y guardado, «Ver
 * desde el principio» mientras dure; terminado sin más, solo lo dice.
 */
@Composable
internal fun TarjetaDirectoCanalPc(servicios: ServiciosEscritorio?, canalId: String?, esPropio: Boolean, p: PostUi) {
    val r = remember(p.seq, p.media) { DirectosCanal.registroDe(p) }
    if (r == null || servicios == null || canalId == null) {
        Text("⚠", style = MaterialTheme.typography.bodyMedium)
        return
    }
    val real by servicios.directosCanal.estado.collectAsState()
    val estado = DirectoCanalDePrueba.estado(canalId) ?: real
    var aviso by remember { mutableStateOf<StringResource?>(null) }
    var preguntando by remember { mutableStateOf(DirectoCanalDePrueba.cual == "aviso") }
    // La hora se mira al pintar y cada medio minuto: un directo caduca solo con el reloj.
    var ahora by remember { mutableStateOf(ahoraMs()) }
    LaunchedEffect(r.idHex) {
        while (true) {
            delay(30_000)
            ahora = ahoraMs()
        }
    }
    // Lo que su onion ya ha dicho de este directo (que terminó, y con cuántos segmentos) vale antes de que el sondeo
    // del canal traiga el registro de fin: la tarjeta deja de ofrecer «Entrar» en ese momento.
    val terminados by servicios.directosCanal.terminados.collectAsState()
    val enVivo = DirectosCanal.enVivo(r, ahora, terminados)
    val hasta = DirectosCanal.guardadoHasta(r, p.fechaSegundos, terminados)?.takeIf { it > ahora }
    val viendoEste = (estado as? EstadoDirectoCanal.Viendo)?.idHex == r.idHex
    // He pulsado «Entrar» y su onion aún no ha contestado: se dice aquí, en la tarjeta (la banda de «mirando» no sale
    // hasta que conteste; si lo primero que dice es que ha terminado, no llega a salir).
    val entrandoEste = (estado as? EstadoDirectoCanal.Viendo)?.let { it.idHex == r.idHex && it.entrando } == true
    val emitiendoEste = (estado as? EstadoDirectoCanal.Emitiendo)?.idHex == r.idHex
    // Mientras hay algo en marcha en este aparato (este directo u otro), los botones no se repiten.
    val libre = estado is EstadoDirectoCanal.Libre

    fun ver(guardado: Boolean) {
        val res = if (guardado) servicios.directosCanal.verGuardado(canalId, r) else servicios.directosCanal.entrar(canalId, r)
        aviso = textoDe(res)
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (enVivo) PuntoRojo()
            Text(
                stringResource(if (enVivo) Res.string.directo_canal_en_directo else Res.string.directo_canal_tarjeta_terminado),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enVivo) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
        when {
            esPropio && emitiendoEste ->
                Text(stringResource(Res.string.directo_canal_tarjeta_emitiendo), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            !esPropio && enVivo && !viendoEste ->
                Button(enabled = libre, onClick = {
                    // El aviso de §14.8, antes de entrar la primera vez.
                    if (servicios.preferencias.avisoDirectoCanalVisto) ver(false) else preguntando = true
                }) { Text(stringResource(Res.string.directo_canal_entrar), maxLines = 1) }
            !esPropio && entrandoEste ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(Res.string.directo_canal_cargando),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(onClick = { servicios.directosCanal.salir() }) { Text(stringResource(Res.string.directo_canal_salir), maxLines = 1) }
                }
        }
        if (hasta != null) {
            Text(
                stringResource(Res.string.directo_canal_guardado_hasta, horaDe(hasta / 1000.0).orEmpty()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!esPropio && !viendoEste) {
                OutlinedButton(enabled = libre, onClick = { ver(true) }) { Text(stringResource(Res.string.directo_canal_ver_guardado), maxLines = 1) }
            }
            // Quien lo emitió ve lo que le ocupa en este aparato: no tiene tope, y se borra solo cuando caduca.
            // Se pregunta fuera del hilo de la pantalla (el motor tiene su cerrojo) y cada vez que cambia la hora.
            if (esPropio) {
                var ocupa by remember(r.idHex) { mutableStateOf<Long?>(null) }
                LaunchedEffect(r.idHex, ahora) {
                    ocupa = withContext(Dispatchers.IO) { runCatching { servicios.directosCanal.ocupaGuardado(r.idHex) }.getOrNull() }
                }
                ocupa?.let {
                    Text(
                        stringResource(Res.string.directo_canal_guardado_ocupa, tamano(it)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        // Con vídeo, lo que gasta quien mira (también quien lo oye en un aparato que no puede pintarlo: baja lo mismo).
        if (!esPropio && r.conVideo && (enVivo || hasta != null)) {
            Text(stringResource(Res.string.directo_canal_video_datos), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        aviso?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
    if (preguntando) {
        DialogoVerDirectoPc(
            alCerrar = { preguntando = false },
            alEntrar = {
                preguntando = false
                servicios.preferencias.avisoDirectoCanalVisto = true
                ver(false)
            },
        )
    }
}

/** «Ver un directo»: lo que ve quien emite y lo que ve la red, antes de entrar la primera vez (§14.8; G6 y G7). */
@Composable
private fun DialogoVerDirectoPc(alCerrar: () -> Unit, alEntrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.directo_canal_ver_titulo)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(Res.string.directo_canal_ver_texto), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(Res.string.directo_canal_ver_texto2), style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { Button(onClick = alEntrar) { Text(stringResource(Res.string.directo_canal_entrar)) } },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** «Emitir en directo» (§14.7): lo que cuesta, lo que se ve, si se guarda, y si va con vídeo. */
@Composable
internal fun DialogoEmitirDirectoPc(servicios: ServiciosEscritorio, canal: CanalPropioUi, alCerrar: () -> Unit) {
    var guardar by remember { mutableStateOf(true) }
    // Sin vídeo en este aparato (el paquete snap): la opción está, apagada, y dice «No disponible».
    val hayVideo = servicios.mediosVideoSala != null
    var conVideo by remember { mutableStateOf(hayVideo && DirectoCanalDePrueba.cual == "videoemitir") }
    var aviso by remember { mutableStateOf<StringResource?>(null) }
    var empezando by remember { mutableStateOf(false) }
    // Empezar abre el micrófono y pregunta al almacén: fuera del hilo que pinta. El botón no se repite mientras tanto.
    LaunchedEffect(empezando) {
        if (!empezando) return@LaunchedEffect
        val textoAviso = getString(Res.string.directo_canal_aviso_antiguos)
        val r = withContext(Dispatchers.IO) {
            runCatching { servicios.directosCanal.empezar(canal.canalId, guardar, textoAviso, conVideo) }.getOrDefault(EmpezarDirectoCanal.SIN_TOR)
        }
        empezando = false
        if (r == EmpezarDirectoCanal.HECHO) alCerrar() else aviso = textoDe(r)
    }
    AlertDialog(
        onDismissRequest = { if (!empezando) alCerrar() },
        title = { Text(stringResource(Res.string.directo_canal_emitir_titulo, canal.nombre)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // El párrafo es el de lo que está marcado: con vídeo son otro retraso, otro gasto por persona y, con el aforo
                // lleno, lo que sube la conexión de quien emite (hay que saberlo antes de pulsar «Empezar»).
                Text(
                    if (conVideo) {
                        stringResource(Res.string.directo_canal_emitir_texto_video, DirectosCanal.AFORO_VIDEO.toString(), DirectosCanal.GB_HORA_VIDEO_LLENO.toString())
                    } else {
                        stringResource(Res.string.directo_canal_emitir_texto, DirectosCanal.AFORO_VOZ.toString())
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(stringResource(Res.string.directo_canal_emitir_cuantos), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !empezando) { guardar = !guardar },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = guardar, onCheckedChange = { guardar = it }, enabled = !empezando)
                    Text(stringResource(Res.string.directo_canal_guardar), style = MaterialTheme.typography.bodyMedium)
                }
                // Solo voz o voz y vídeo: se elige aquí y no cambia a mitad (el segmento y el aforo son otros).
                Column {
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = !empezando) { conVideo = false },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = !conVideo, onClick = { conVideo = false }, enabled = !empezando)
                        Text(stringResource(Res.string.directo_canal_solo_voz), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = hayVideo && !empezando) { conVideo = true },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = conVideo, onClick = { conVideo = true }, enabled = hayVideo && !empezando)
                        Text(
                            stringResource(Res.string.directo_canal_voz_y_video),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (hayVideo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                        )
                        if (!hayVideo) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(Res.string.directo_canal_no_disponible),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                            )
                        }
                    }
                }
                aviso?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = !empezando, onClick = { aviso = null; empezando = true }) {
                Text(stringResource(if (empezando) Res.string.directo_canal_preparando else Res.string.directo_canal_empezar), maxLines = 1)
            }
        },
        dismissButton = { TextButton(enabled = !empezando, onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * El fondo de todo lo que es un directo en marcha: oscuro con el tema claro y con el oscuro, como la pantalla de una
 * llamada. El vídeo manda (prueba real, 28-11-2026): nada de bandas de color con la imagen pequeña en medio.
 */
private val FondoDirecto = Color(0xFF12141A)
private val TintaDirecto = Color.White

/** Si quien mira ha pedido verlo ampliado: a ventana entera en el escritorio, a pantalla entera en el iPhone ([CapaDirectoCanal]). */
internal object DirectoCanalAmpliado {
    var activo: Boolean by mutableStateOf(false)
}

/** El alto de la ventana (o de la pantalla, en el iPhone), para que el vídeo no se coma el canal entero. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun altoDeVentana(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }

/**
 * La banda de arriba del canal mientras en este aparato se emite o se mira un
 * directo **de este canal**, y un momento después para decir cómo acabó.
 */
@Composable
internal fun BandaDirectoCanalPc(servicios: ServiciosEscritorio, canalId: String) {
    val real by servicios.directosCanal.estado.collectAsState()
    val e = DirectoCanalDePrueba.estado(canalId) ?: real
    when {
        e is EstadoDirectoCanal.Emitiendo && e.canalId == canalId -> BandaEmitiendoPc(servicios, e)
        // Mientras se entra (su onion aún no ha contestado) no hay banda: lo dice la tarjeta.
        e is EstadoDirectoCanal.Viendo && e.canalId == canalId && !e.entrando -> BandaMirandoPc(servicios, e, ampliado = false)
        e is EstadoDirectoCanal.Libre && e.canalId == canalId -> {
            val texto = e.fin?.let { textoDe(it) } ?: return
            // Se dice y se quita solo a los ocho segundos (o al tocarlo).
            LaunchedEffect(e) {
                delay(8_000)
                servicios.directosCanal.olvidarFin()
            }
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { servicios.directosCanal.olvidarFin() }.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(texto), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/**
 * El escenario: negro y a todo el ancho, con la imagen **en su proporción y tan grande como quepa** —todo el ancho, o
 * hasta [fraccionAlto] del alto de la ventana—. La de un teléfono llega de pie: se pinta de pie, sin deformar. Donde
 * no hay imagen (cámara apagada, no disponible) se dice en su sitio, con el mismo tamaño, para que nada salte.
 */
@Composable
private fun EscenarioDirecto(imagen: ImageBitmap?, texto: String?, fraccionAlto: Float, modifier: Modifier = Modifier) {
    val tope = altoDeVentana() * fraccionAlto
    BoxWithConstraints(modifier.fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) {
        val proporcion = if (texto == null && imagen != null && imagen.height > 0) imagen.width.toFloat() / imagen.height else 4f / 3f
        val ancho = if (maxWidth < tope * proporcion) maxWidth else tope * proporcion
        Box(Modifier.width(ancho).aspectRatio(proporcion), contentAlignment = Alignment.Center) { ImagenOTexto(imagen, texto) }
    }
}

@Composable
private fun ImagenOTexto(imagen: ImageBitmap?, texto: String?) {
    if (texto != null) {
        Text(
            texto,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    } else if (imagen != null) {
        Image(imagen, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}

/** La imagen de quien emite tal como la entrega el motor, o lo que hay que decir en su sitio. */
@Composable
private fun imagenQueMiro(servicios: ServiciosEscritorio, e: EstadoDirectoCanal.Viendo): Pair<ImageBitmap?, String?> {
    val dePrueba = DirectoCanalDePrueba.cual != null
    val video = remember(e.idHex) { if (dePrueba) null else servicios.directosCanal.mediosVideoActivos() as? MediosVideoSalaPc }
    // La pantalla aparece con el primer fotograma: entonces cambia la versión y se vuelve a preguntar por su imagen.
    val version = video?.version?.collectAsState()?.value
    val imagen = (if (dePrueba) remember { imagenDeDemoVideo(2) } else remember(video, version) { video?.de(DirectosCanal.ID_PANTALLA) })?.collectAsState()?.value
    val texto = when {
        e.videoNoDisponible -> stringResource(Res.string.directo_canal_no_disponible)
        e.camaraApagada -> stringResource(Res.string.directo_canal_camara_apagada)
        else -> null
    }
    return imagen.takeIf { texto == null } to texto
}

/**
 * Quien mira. El vídeo arriba, grande; debajo, sobre el mismo fondo oscuro y **sin taparlo**, el estado, «Salir» y las
 * reacciones. [ampliado]: a ventana entera ([CapaDirectoCanal]); entonces el vídeo ocupa todo lo que dejan libre los
 * controles, que siguen debajo. Sin vídeo (un directo de voz) son solo las dos líneas de abajo.
 */
@Composable
private fun BandaMirandoPc(servicios: ServiciosEscritorio, e: EstadoDirectoCanal.Viendo, ampliado: Boolean, modifier: Modifier = Modifier) {
    // Reaccionar es de quien mira en vivo: en lo guardado no hay, y con el aforo lleno aún no se ha entrado.
    val conReacciones = !e.guardado && e.fase != FaseVerDirecto.LLENO
    val conVideo = e.conVideo && e.fase != FaseVerDirecto.LLENO
    Column(modifier.fillMaxWidth().background(FondoDirecto)) {
        if (conVideo) {
            val (imagen, texto) = imagenQueMiro(servicios, e)
            if (ampliado) {
                Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) { ImagenOTexto(imagen, texto) }
            } else {
                EscenarioDirecto(imagen, texto, fraccionAlto = 0.62f)
            }
        } else if (ampliado) {
            Spacer(Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (e.fase == FaseVerDirecto.SONANDO && !e.guardado) PuntoRojo()
            Text(
                stringResource(
                    when {
                        e.fase == FaseVerDirecto.LLENO -> Res.string.directo_canal_lleno
                        e.fase == FaseVerDirecto.CARGANDO -> Res.string.directo_canal_cargando
                        e.guardado -> Res.string.directo_canal_viendo_guardado
                        // Con vídeo el margen del búfer es de segmento y medio: 25 s de retraso, no 20.
                        e.conVideo -> Res.string.directo_canal_viendo_video
                        else -> Res.string.directo_canal_viendo
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = TintaDirecto,
                modifier = Modifier.weight(1f),
            )
            if (conVideo) {
                // Ampliar y volver: el mismo botón, con su nombre para quien no ve el icono.
                val nombre = stringResource(if (ampliado) Res.string.directo_canal_reducir else Res.string.directo_canal_ampliar)
                IconButton(onClick = { DirectoCanalAmpliado.activo = !ampliado }) {
                    IconoPc(if (ampliado) Res.drawable.ic_reducir else Res.drawable.ic_ampliar, nombre, tamano = 22.dp, color = TintaDirecto)
                }
                Spacer(Modifier.width(4.dp))
            } else {
                Spacer(Modifier.width(12.dp))
            }
            Button(onClick = { servicios.directosCanal.salir() }) { Text(stringResource(Res.string.directo_canal_salir), maxLines = 1) }
        }
        SubtitulosDirectoPc(e, alCambiar = { servicios.directosCanal.subtitulos(it) })
        if (conReacciones) {
            Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
                FilaReaccionesPc(e.reacciones, e.pendiente, TintaDirecto) { servicios.directosCanal.reaccionar(it) }
            }
        }
    }
}

/**
 * Los subtítulos de lo que miro (docs/diseno-traduccion-chats.md §10, F4): la línea que toca con lo que suena, su
 * etiqueta fija («automáticos, pueden contener errores») y el botón que los pone y los quita. Se hacen en este
 * aparato con la voz que ya llega; nunca se ponen solos. Lo que no se puede, se dice con sus palabras.
 */
@Composable
private fun SubtitulosDirectoPc(e: EstadoDirectoCanal.Viendo, alCambiar: (Boolean) -> Unit) {
    if (e.fase == FaseVerDirecto.LLENO) return
    val activos = e.subtitulos == es.secureaudit.privchat.chat.SubtitulosVer.ACTIVOS
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        if (activos && e.subtitulo.isNotEmpty()) {
            Text(
                e.subtitulo,
                style = MaterialTheme.typography.titleMedium,
                color = TintaDirecto,
                maxLines = 4,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).semantics { testTag = "directo-subtitulo" },
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val aviso = when (e.subtitulos) {
                es.secureaudit.privchat.chat.SubtitulosVer.ACTIVOS -> Res.string.directo_subtitulos_etiqueta
                es.secureaudit.privchat.chat.SubtitulosVer.FALTA_PAQUETE -> Res.string.directo_subtitulos_falta
                es.secureaudit.privchat.chat.SubtitulosVer.NO_DISPONIBLE -> Res.string.directo_subtitulos_no_disponible
                es.secureaudit.privchat.chat.SubtitulosVer.ATRASADO -> Res.string.directo_subtitulos_atrasado
                es.secureaudit.privchat.chat.SubtitulosVer.APAGADOS -> null
            }
            Text(
                aviso?.let { stringResource(it) }.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = TintaDirecto.copy(alpha = 0.8f),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { alCambiar(!activos) }, enabled = e.subtitulos != es.secureaudit.privchat.chat.SubtitulosVer.NO_DISPONIBLE) {
                Text(
                    stringResource(if (activos) Res.string.directo_subtitulos_quitar else Res.string.directo_subtitulos_poner),
                    color = if (e.subtitulos != es.secureaudit.privchat.chat.SubtitulosVer.NO_DISPONIBLE) TintaDirecto else TintaDirecto.copy(alpha = 0.5f),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * La vista ampliada de quien mira un directo con vídeo: encima de todo, a ventana entera (en el iPhone, a pantalla
 * entera), con el vídeo en lo que dejan los controles, que van debajo y no lo tapan. Se sale con el mismo botón, con
 * Escape, o sola cuando el directo se acaba. Va en la raíz, junto a la capa de las llamadas.
 */
@Composable
internal fun CapaDirectoCanal(servicios: ServiciosEscritorio) {
    val real by servicios.directosCanal.estado.collectAsState()
    val dePrueba = DirectoCanalDePrueba.cual == "videoampliado"
    val e = (if (dePrueba) DirectoCanalDePrueba.estado("") else real) as? EstadoDirectoCanal.Viendo
    val sePuede = e != null && !e.entrando && e.conVideo && e.fase != FaseVerDirecto.LLENO
    // Acabado el directo (o al salir), la próxima vez se empieza en pequeño.
    LaunchedEffect(sePuede) { if (!sePuede && !dePrueba) DirectoCanalAmpliado.activo = false }
    if (e == null || !sePuede || !(DirectoCanalAmpliado.activo || dePrueba)) return
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            // Los clics no pasan a lo de debajo.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .onPreviewKeyEvent { if (it.key == Key.Escape && it.type == KeyEventType.KeyUp) { DirectoCanalAmpliado.activo = false; true } else false }
            .focusRequester(foco).focusable()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        BandaMirandoPc(servicios, e, ampliado = true, modifier = Modifier.fillMaxSize())
    }
}

/**
 * Quien emite. Con vídeo, su propia imagen en el escenario (más pequeño que el de quien mira: es para encuadrarse);
 * debajo el estado y **los controles, redondos y con su estado a la vista**, como en una llamada: el micrófono
 * (tachado y en blanco si está silenciado), la cámara (tachada si está apagada; se apaga y se enciende sin terminar el
 * directo, y quien mira sigue oyendo), girar la cámara donde hay dos (el iPhone) y terminar, en rojo. Al final, las
 * cuatro cuentas de reacciones: cuántas, nunca de quién.
 */
@Composable
private fun BandaEmitiendoPc(servicios: ServiciosEscritorio, e: EstadoDirectoCanal.Emitiendo) {
    val dePrueba = DirectoCanalDePrueba.cual != null
    // El cronómetro: una vuelta por segundo mientras la banda está a la vista.
    var ahora by remember { mutableStateOf(ahoraMs()) }
    LaunchedEffect(e.idHex) {
        while (true) {
            delay(1_000)
            ahora = ahoraMs()
        }
    }
    val video = remember(e.idHex, e.camara) { if (dePrueba || !e.conVideo) null else servicios.directosCanal.mediosVideoActivos() as? MediosVideoSalaPc }
    // Encender o apagar la cámara tarda: mientras cambia, el botón no se repite.
    var quiero by remember(e.idHex) { mutableStateOf<Boolean?>(null) }
    var noArranca by remember(e.idHex) { mutableStateOf(false) }
    LaunchedEffect(quiero) {
        val q = quiero ?: return@LaunchedEffect
        val bien = withContext(Dispatchers.IO) { runCatching { servicios.directosCanal.camara(q) }.getOrDefault(false) }
        noArranca = q && !bien
        quiero = null
    }
    var terminando by remember(e.idHex) { mutableStateOf(false) }
    LaunchedEffect(terminando) {
        if (terminando) withContext(Dispatchers.IO) { runCatching { servicios.directosCanal.terminar() } }
    }
    Column(Modifier.fillMaxWidth().background(FondoDirecto)) {
        if (e.conVideo && !e.preparando) {
            val version = video?.version?.collectAsState()?.value
            val imagen = (if (dePrueba) remember { imagenDeDemoVideo(1) } else remember(video, version) { video?.propia() })?.collectAsState()?.value
            EscenarioDirecto(imagen.takeIf { e.camara }, if (e.camara) null else stringResource(Res.string.directo_canal_camara_apagada), fraccionAlto = 0.42f)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!e.preparando) PuntoRojo()
            Column(Modifier.weight(1f)) {
                Text(
                    if (e.preparando) stringResource(Res.string.directo_canal_preparando)
                    else stringResource(Res.string.directo_canal_emitiendo, reloj(ahora - e.desdeMs), e.mirando.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TintaDirecto,
                )
                val nota = TintaDirecto.copy(alpha = 0.75f)
                if (e.mirando >= e.aforo) {
                    Text(stringResource(Res.string.directo_canal_lleno_emisor, e.aforo.toString()), style = MaterialTheme.typography.bodySmall, color = nota)
                }
                if (e.seGuarda && e.guardadoBytes > 0) {
                    // Lo guardado no tiene tope: se dice cuánto ocupa ya, y que se borra solo.
                    Text(stringResource(Res.string.directo_canal_guardando, tamano(e.guardadoBytes)), style = MaterialTheme.typography.bodySmall, color = nota)
                }
                if (e.guardadoLleno) {
                    // Al disco le queda poco (o falló una escritura): el directo sigue, deja de guardarse, y se dice.
                    Text(stringResource(Res.string.directo_canal_ya_no_se_guarda), style = MaterialTheme.typography.bodySmall, color = nota)
                }
                if (noArranca) {
                    Text(stringResource(Res.string.sala_sin_camara), style = MaterialTheme.typography.bodySmall, color = nota)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Top,
        ) {
            if (!e.preparando) {
                BotonLlamadaPc(
                    if (e.silenciado) Res.drawable.ic_microfono_tachado else Res.drawable.ic_microfono,
                    stringResource(if (e.silenciado) Res.string.directo_canal_micro_silenciado else Res.string.llamada_microfono),
                    activo = e.silenciado, tam = 52.dp,
                ) { if (!dePrueba) servicios.directosCanal.silenciar(!e.silenciado) }
                if (e.conVideo) {
                    BotonLlamadaPc(
                        if (e.camara) Res.drawable.ic_video else Res.drawable.ic_video_tachado,
                        stringResource(if (e.camara) Res.string.llamada_camara else Res.string.directo_canal_camara_apagada),
                        activo = !e.camara, tam = 52.dp, habilitado = quiero == null,
                    ) { if (!dePrueba) quiero = !e.camara }
                    if (e.camara && video?.puedeCambiarCamara == true) {
                        BotonLlamadaPc(Res.drawable.ic_cambiar_camara, stringResource(Res.string.llamada_cambiar_camara), tam = 52.dp) { video.cambiarCamara() }
                    }
                }
            }
            BotonLlamadaPc(
                Res.drawable.ic_detener, stringResource(Res.string.directo_canal_terminar),
                color = RojoColgarPc, tam = 52.dp, habilitado = !terminando,
            ) { if (!dePrueba) terminando = true }
        }
        if (!e.preparando) {
            // Las cuatro cuentas: cuántas, nunca de quién.
            Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp)) {
                FilaReaccionesPc(e.reacciones, DirectoCanal.SIN_REACCION, TintaDirecto, null)
            }
        }
    }
}

/**
 * El punto rojo de «en directo», dibujado: en la interfaz compartida no va como
 * emoji en el texto, porque en el iPhone ese emoji sale como un recuadro.
 */
@Composable
private fun PuntoRojo() {
    Spacer(Modifier.size(10.dp).background(androidx.compose.ui.graphics.Color(0xFFE53935), CircleShape))
    Spacer(Modifier.width(8.dp))
}

/** Los cuatro del §9.6, en el orden del cable (1..4): corazón, pulgar arriba, sorpresa y aplauso. */
private val EMOJIS_REACCION = listOf("\u2764\uFE0F", "\uD83D\uDC4D", "\uD83D\uDE2E", "\uD83D\uDC4F")
private val NOMBRES_REACCION = listOf(
    Res.string.directo_canal_reaccion_1, Res.string.directo_canal_reaccion_2,
    Res.string.directo_canal_reaccion_3, Res.string.directo_canal_reaccion_4,
)

/** Una cuenta, corta: hasta 9 999 tal cual; después, en miles; en el tope del cable (65 535), «65k+». */
internal fun cuentaCorta(n: Int): String = when {
    n >= DirectoCanal.MAX_CONTADOR -> "65k+"
    n >= 10_000 -> "${n / 1000}k"
    else -> n.toString()
}

/**
 * Las cuatro reacciones con su cuenta. Con [alPulsar], son botones (quien
 * mira); sin él, solo se leen (quien emite). [pendiente]: la que se ha pulsado
 * y aún no ha salido, resaltada. Las cuatro se reparten el ancho a partes
 * iguales: en un teléfono estrecho no se corta ninguna.
 */
@Composable
private fun FilaReaccionesPc(cuentas: List<Int>, pendiente: Int, tinta: androidx.compose.ui.graphics.Color, alPulsar: ((Int) -> Unit)?) {
    // En un teléfono ocupan el ancho; en una ventana ancha no se estiran más allá de lo que piden cuatro botones.
    Row(Modifier.widthIn(max = 440.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 0 until DirectoCanal.REACCIONES) {
            val cual = i + 1
            val nombre = stringResource(NOMBRES_REACCION[i])
            val cuenta = cuentas.getOrElse(i) { 0 }
            val suCuenta = stringResource(Res.string.directo_canal_reaccion_cuenta, nombre, cuenta.toString())
            val leyenda = if (alPulsar != null) stringResource(Res.string.directo_canal_reaccionar, nombre) + ". " + suCuenta else suCuenta
            Row(
                // En el iPhone, 44 pt de alto como mínimo (lo que pide Apple para lo que se toca); en el escritorio, con ratón, como estaba.
                Modifier.weight(1f).then(if (enTelefono) Modifier.heightIn(min = 44.dp) else Modifier).clip(RoundedCornerShape(50))
                    .background(if (pendiente == cual) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f))
                    .then(if (alPulsar != null) Modifier.clickable(role = Role.Button) { alPulsar(cual) } else Modifier)
                    .semantics(mergeDescendants = true) { contentDescription = leyenda }
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                TextoEmoji(EMOJIS_REACCION[i], 16.sp)
                Spacer(Modifier.width(5.dp))
                Text(cuentaCorta(cuenta), style = MaterialTheme.typography.labelLarge, color = tinta, maxLines = 1, softWrap = false)
            }
        }
    }
}
