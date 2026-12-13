package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Arrangement
import es.secureaudit.privchat.escritorio.app.recursos.llamada_camara_apagada
import es.secureaudit.privchat.escritorio.app.recursos.llamada_camara
import es.secureaudit.privchat.escritorio.app.recursos.llamada_solo_voz
import es.secureaudit.privchat.escritorio.app.recursos.llamada_video_entrante
import es.secureaudit.privchat.escritorio.app.recursos.ic_video_tachado
import es.secureaudit.privchat.escritorio.app.recursos.ic_video
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import es.secureaudit.privchat.escritorio.app.recursos.llamada_microfono
import es.secureaudit.privchat.escritorio.app.recursos.llamada_cifrada
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono_distorsion
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono_tachado
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono
import es.secureaudit.privchat.escritorio.app.recursos.ic_telefono
import es.secureaudit.privchat.escritorio.app.recursos.ic_candado
import es.secureaudit.privchat.escritorio.app.recursos.ic_chat_burbuja
import es.secureaudit.privchat.escritorio.app.recursos.sala_chat
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.DrawableResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.llamada_auriculares
import es.secureaudit.privchat.escritorio.app.recursos.llamada_calidad
import es.secureaudit.privchat.escritorio.app.recursos.directo_subtitulos_poner
import es.secureaudit.privchat.escritorio.app.recursos.ic_subtitulos
import es.secureaudit.privchat.escritorio.app.recursos.directo_subtitulos_falta
import es.secureaudit.privchat.escritorio.app.recursos.directo_subtitulos_atrasado
import es.secureaudit.privchat.escritorio.app.recursos.directo_subtitulos_etiqueta
import es.secureaudit.privchat.escritorio.app.recursos.ic_altavoz
import es.secureaudit.privchat.escritorio.app.recursos.llamada_altavoz
import es.secureaudit.privchat.escritorio.app.recursos.llamada_colgar
import es.secureaudit.privchat.escritorio.app.recursos.llamada_conectando
import es.secureaudit.privchat.escritorio.app.recursos.llamada_contestar
import es.secureaudit.privchat.escritorio.app.recursos.llamada_distorsion
import es.secureaudit.privchat.escritorio.app.recursos.llamada_entrante
import es.secureaudit.privchat.escritorio.app.recursos.llamada_hist_saliente
import es.secureaudit.privchat.escritorio.app.recursos.llamada_hist_video_entrante
import es.secureaudit.privchat.escritorio.app.recursos.llamada_hist_video_saliente
import es.secureaudit.privchat.escritorio.app.recursos.llamada_hist_entrante
import es.secureaudit.privchat.escritorio.app.recursos.llamada_hist_perdida
import es.secureaudit.privchat.escritorio.app.recursos.llamada_hist_rechazada
import es.secureaudit.privchat.escritorio.app.recursos.llamada_hist_sin_respuesta
import es.secureaudit.privchat.escritorio.app.recursos.llamada_hist_ocupado
import es.secureaudit.privchat.escritorio.app.recursos.llamada_hist_cancelada
import es.secureaudit.privchat.escritorio.app.recursos.llamada_hist_fallida
import es.secureaudit.privchat.escritorio.app.recursos.llamada_preparando
import es.secureaudit.privchat.escritorio.app.recursos.llamada_rechazar
import es.secureaudit.privchat.escritorio.app.recursos.llamada_se_ve
import es.secureaudit.privchat.escritorio.app.recursos.llamada_silenciar
import es.secureaudit.privchat.escritorio.app.recursos.llamada_sonando
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_recibir
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_recibir_texto
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_titulo
import es.secureaudit.privchat.escritorio.app.recursos.llamada_hist_no_disponible
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_activar_titulo
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_aviso
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_aviso_invita
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_activar
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_cancelar
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_entendido
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_esperando
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_invita
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_activar_tambien
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_ahora_no
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_desactivar_corto
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_apagadas
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_encender
import es.secureaudit.privchat.llamada.EstadoLlamada
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.privchat.escritorio.app.recursos.ic_cambiar_camara
import es.secureaudit.privchat.escritorio.app.recursos.llamada_cambiar_camara
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_aparatos_texto
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_del_sistema
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_altavoz
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import kotlinx.coroutines.withContext
import androidx.compose.runtime.produceState
import androidx.compose.material3.TextButton

/**
 * La llamada en curso, encima de toda la ventana (docs/diseno-videollamadas.md
 * §15.5), con el mismo aspecto que en Android: degradado oscuro, «Cifrado de
 * extremo a extremo», nombre y tiempo, avatar grande y botones redondos con
 * etiqueta. Tapa la pantalla de debajo (los clics no la atraviesan): una
 * llamada solo se acaba colgando.
 */
@Composable
internal fun CapaLlamada(servicios: ServiciosEscritorio, bloqueada: Boolean = false) {
    var estado by remember { mutableStateOf(servicios.llamadas.estado) }
    DisposableEffect(servicios) {
        servicios.llamadas.alCambiar = { estado = it }
        onDispose { servicios.llamadas.alCambiar = null }
    }
    val e = estado
    // Sin llamada en curso, nada de chat al lado ni de barra (01-12).
    LaunchedEffect(e is EstadoLlamada.EnCurso) { if (e !is EstadoLlamada.EnCurso) LlamadaChatPc.reiniciar() }
    if (e is EstadoLlamada.Libre || e is EstadoLlamada.Terminada) return
    // En curso, con su chat (al lado o recogida en la barra): LlamadaChatPc.kt.
    if (e is EstadoLlamada.EnCurso) {
        LlamadaConSuChatPc(servicios, e, bloqueada)
        return
    }
    CerrarTecladoAlAparecer(Unit)
    PantallaLlamadaPc(servicios, e)
}

/**
 * Al aparecer la pantalla de una llamada en el **teléfono** (O315): el teclado se cierra y el campo de texto que lo
 * tuviera pierde el foco. Si no, se quedaba abierto encima de la llamada y lo tecleado iba al chat de debajo, que no
 * se ve. Cada vez que cambia [clave] (o la pantalla vuelve a aparecer) se cierra otra vez. En el escritorio no hace
 * nada ([enTelefono]): allí no hay teclado que tape nada.
 */
@Composable
internal fun CerrarTecladoAlAparecer(clave: Any?, enUnTelefono: Boolean = enTelefono) {
    if (!enUnTelefono) return
    val foco = androidx.compose.ui.platform.LocalFocusManager.current
    val teclado = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(clave) {
        teclado?.hide()
        foco.clearFocus(force = true)
    }
}

/** Lo que pinta [CapaLlamada] para un estado dado (separado para poder capturarlo en las pruebas). */
@Composable
internal fun PantallaLlamadaPc(
    servicios: ServiciosEscritorio,
    e: EstadoLlamada,
    /** «Chat» (01-12): abre la conversación con el otro sin colgar; null, sin botón (app bloqueada). */
    alChat: (() -> Unit)? = null,
    /** Mensajes del otro llegados durante la llamada y sin ver: el globo de «Chat». */
    sinLeer: Int = 0,
) {
    // Una videollamada se queda en la pantalla de vídeo aunque las dos cámaras
    // estén apagadas: si no, al apagar la propia con la del otro ya apagada
    // (un iPhone del simulador, sin cámara) se pasaba a la de voz, que no tiene
    // botón de cámara, y no había forma de volver a encenderla (08-11).
    if (e is EstadoLlamada.EnCurso && (e.conVideo || e.camara || e.camaraRemota)) {
        PantallaVideollamadaPc(servicios, e, alChat, sinLeer)
        return
    }
    val contactos by servicios.engine.state.collectAsState()
    val peer = when (e) {
        is EstadoLlamada.Saliente -> e.peerId
        is EstadoLlamada.Entrante -> e.peerId
        is EstadoLlamada.Conectando -> e.peerId
        is EstadoLlamada.EnCurso -> e.peerId
        else -> ""
    }
    val contacto = contactos.contacts.firstOrNull { it.peerId == peer }
    val nombre = contacto?.name ?: peer.take(8)
    val ambito = rememberCoroutineScope()
    fun enIo(accion: () -> Unit) {
        ambito.launch(Dispatchers.IO) { runCatching(accion) }
    }
    val g = servicios.llamadas
    val estadoTexto = when (e) {
        is EstadoLlamada.Saliente -> stringResource(if (e.sonando) Res.string.llamada_sonando else Res.string.llamada_preparando)
        is EstadoLlamada.Entrante -> stringResource(if (e.conVideo) Res.string.llamada_video_entrante else Res.string.llamada_entrante)
        is EstadoLlamada.Conectando -> stringResource(Res.string.llamada_conectando)
        is EstadoLlamada.EnCurso -> cronometro(e.desdeMs)
        else -> ""
    }
    // Una sola columna (cabecera, centro que se lleva lo que sobra, pie): así el centro
    // nunca se monta sobre los consejos del pie, por baja que sea la ventana (06-12).
    Column(
        Modifier.fillMaxSize()
            .background(FondoLlamadaPc)
            // Los clics no pasan a la pantalla de debajo.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            // La zona segura del iPhone (la isla tapaba el rótulo); en el PC mide cero.
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconoPc(Res.drawable.ic_candado, "", tamano = 14.dp, color = Color.White.copy(alpha = 0.7f))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(Res.string.llamada_cifrada), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
            }
            Spacer(Modifier.height(14.dp))
            // Las medidas de `LlamadaUi.kt` de Android: nombre en titleLarge, estado en bodyMedium.
            Text(nombre, style = MaterialTheme.typography.titleLarge, color = Color.White)
            Spacer(Modifier.height(4.dp))
            Text(
                estadoTexto,
                style = MaterialTheme.typography.bodyMedium,
                color = if (e is EstadoLlamada.EnCurso) Color(0xFF6EE7A0) else Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
            )
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp).clipToBounds(), contentAlignment = Alignment.Center) {
          val alto = maxHeight
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Con subtítulos el avatar se encoge para dejar sitio a la línea; y si ni así cabe, se quita.
            val conSubtitulos = e is EstadoLlamada.EnCurso && e.subtitulos == es.secureaudit.privchat.chat.SubtitulosVer.ACTIVOS
            val textos = if (conSubtitulos) 140.dp else 70.dp
            val grande = !conSubtitulos && alto >= 164.dp + textos
            val pequeno = !grande && alto >= 68.dp + textos
            if (grande || pequeno) {
                Box(Modifier.size(if (grande) 164.dp else 68.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                    Avatar(nombre = nombre, id = peer, foto = contacto?.foto, tamano = if (grande) 140.dp else 56.dp)
                }
            }
            if (e is EstadoLlamada.EnCurso) {
                Spacer(Modifier.height(if (grande || pequeno) 18.dp else 0.dp))
                Text(
                    stringResource(Res.string.llamada_calidad, e.bufferMs, (e.ocultadasPorMil + 5) / 10, e.caminos),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.55f),
                )
                SubtitulosLlamadaPc(servicios, e)
            }
          }
        }
        // Sin micrófono no hay eco que evitar: el consejo de los auriculares sobra (02-12).
        val hayMicroAqui = remember { MicroDePrueba.hay ?: runCatching { hayMicrofono() }.getOrDefault(true) }
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (e is EstadoLlamada.EnCurso && hayMicroAqui) {
                Text(
                    stringResource(Res.string.llamada_auriculares),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
            }
            // R1, dicho donde se nota: lo que ve la red durante la llamada.
            Text(
                stringResource(Res.string.llamada_se_ve),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
                when (e) {
                    is EstadoLlamada.Entrante -> {
                        BotonLlamadaPc(Res.drawable.ic_telefono, stringResource(Res.string.llamada_rechazar), color = RojoColgarPc, tam = 70.dp, giro = 135f) { enIo { g.rechazar() } }
                        if (e.conVideo && servicios.mediosVideo != null) {
                            BotonLlamadaPc(Res.drawable.ic_telefono, stringResource(Res.string.llamada_solo_voz), color = VerdeContestarPc, tam = 70.dp) { enIo { g.contestar(conVideo = false) } }
                            BotonLlamadaPc(Res.drawable.ic_video, stringResource(Res.string.llamada_contestar), color = VerdeContestarPc, tam = 70.dp) { enIo { g.contestar(conVideo = true) } }
                        } else {
                            BotonLlamadaPc(Res.drawable.ic_telefono, stringResource(Res.string.llamada_contestar), color = VerdeContestarPc, tam = 70.dp) { enIo { g.contestar(conVideo = false) } }
                        }
                    }
                    is EstadoLlamada.EnCurso -> {
                        BotonMicroPc(e) { enIo { g.silenciar(it) } }
                        if (enTelefono) {
                            BotonLlamadaPc(Res.drawable.ic_altavoz, stringResource(Res.string.llamada_altavoz), activo = e.altavoz) { enIo { g.altavoz(!e.altavoz) } }
                        }
                        BotonLlamadaPc(Res.drawable.ic_microfono_distorsion, stringResource(Res.string.llamada_distorsion), activo = e.distorsion) {
                            enIo { g.distorsion(!e.distorsion) }
                        }
                        BotonSubtitulosPc(servicios, e) { enIo(it) }
                        if (alChat != null) {
                            BotonLlamadaPc(Res.drawable.ic_chat_burbuja, stringResource(Res.string.sala_chat), insignia = sinLeer, etiquetaPrueba = "llamada-chat", alPulsar = alChat)
                        }
                        BotonLlamadaPc(Res.drawable.ic_telefono, stringResource(Res.string.llamada_colgar), color = RojoColgarPc, giro = 135f) { enIo { g.colgar() } }
                    }
                    else -> BotonLlamadaPc(Res.drawable.ic_telefono, stringResource(Res.string.llamada_colgar), color = RojoColgarPc, tam = 70.dp, giro = 135f) { enIo { g.colgar() } }
                }
            }
        }
    }
}

/**
 * La videollamada en el PC (§15.7): el otro llenando la ventana, yo en una
 * esquina, cifrado y tiempo arriba, nombre y botones redondos abajo sobre
 * velos oscuros, como en Android.
 */
@Composable
private fun PantallaVideollamadaPc(servicios: ServiciosEscritorio, e: EstadoLlamada.EnCurso, alChat: (() -> Unit)?, sinLeer: Int) {
    val g = servicios.llamadas
    val v = g.mediosVideoActivos() as? VideoPc
    val remota = v?.remota?.collectAsState()?.value
    val propia = v?.propia?.collectAsState()?.value
    val contactos by servicios.engine.state.collectAsState()
    val contacto = contactos.contacts.firstOrNull { it.peerId == e.peerId }
    val nombre = contacto?.name ?: e.peerId.take(8)
    val ambito = rememberCoroutineScope()
    fun enIo(accion: () -> Unit) {
        ambito.launch(Dispatchers.IO) { runCatching(accion) }
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        if (e.camaraRemota && remota != null) {
            Image(remota, nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Column(Modifier.fillMaxSize().background(FondoLlamadaPc), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(Modifier.size(150.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                    Avatar(nombre = nombre, id = e.peerId, foto = contacto?.foto, tamano = 124.dp)
                }
                Spacer(Modifier.height(14.dp))
                Text(stringResource(Res.string.llamada_camara_apagada, nombre), color = Color.White.copy(alpha = 0.8f))
            }
        }
        Column(
            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(top = 20.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconoPc(Res.drawable.ic_candado, "", tamano = 14.dp, color = Color.White.copy(alpha = 0.75f))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(Res.string.llamada_cifrada), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f))
            }
            Spacer(Modifier.height(4.dp))
            Text(cronometro(e.desdeMs), color = Color.White)
        }
        if (e.camara && propia != null) {
            Image(
                propia, "",
                Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .padding(top = 64.dp, end = 20.dp).size(width = 180.dp, height = 135.dp)
                    .clip(RoundedCornerShape(16.dp)).border(1.5.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
            )
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(top = 36.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(nombre, style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text(
                stringResource(Res.string.llamada_calidad, e.bufferMs, (e.ocultadasPorMil + 5) / 10, e.caminos),
                style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f),
            )
            SubtitulosLlamadaPc(servicios, e)
            Spacer(Modifier.height(16.dp))
            // 01-12: también la voz distorsionada (como en la de voz y en la sala) y «Chat». En el teléfono, cuatro por fila.
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                Modifier.widthIn(max = if (enTelefono) 520.dp else 720.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = if (enTelefono) 4 else Int.MAX_VALUE,
            ) {
                BotonMicroPc(e) { enIo { g.silenciar(it) } }
                if (enTelefono) {
                    BotonLlamadaPc(Res.drawable.ic_altavoz, stringResource(Res.string.llamada_altavoz), activo = e.altavoz) { enIo { g.altavoz(!e.altavoz) } }
                }
                BotonLlamadaPc(
                    if (e.camara) Res.drawable.ic_video else Res.drawable.ic_video_tachado,
                    stringResource(Res.string.llamada_camara), activo = !e.camara,
                ) { enIo { g.camara(!e.camara) } }
                // Como en Android: solo con la cámara encendida y si hay otra (el iPhone).
                if (e.camara && v?.puedeCambiarCamara == true) {
                    BotonLlamadaPc(Res.drawable.ic_cambiar_camara, stringResource(Res.string.llamada_cambiar_camara)) { enIo { v.cambiarCamara() } }
                }
                BotonSubtitulosPc(servicios, e) { enIo(it) }
                BotonLlamadaPc(
                    Res.drawable.ic_microfono_distorsion, stringResource(Res.string.llamada_distorsion), activo = e.distorsion,
                    etiquetaPrueba = "llamada-distorsion",
                ) { enIo { g.distorsion(!e.distorsion) } }
                if (alChat != null) {
                    BotonLlamadaPc(Res.drawable.ic_chat_burbuja, stringResource(Res.string.sala_chat), insignia = sinLeer, etiquetaPrueba = "llamada-chat", alPulsar = alChat)
                }
                BotonLlamadaPc(Res.drawable.ic_telefono, stringResource(Res.string.llamada_colgar), color = RojoColgarPc, giro = 135f) { enIo { g.colgar() } }
            }
        }
    }
}

// `internal`: la pantalla de la sala (SalasPc.kt) lleva el mismo fondo y el mismo rojo.
internal val FondoLlamadaPc = Brush.verticalGradient(listOf(Color(0xFF2A1F5C), Color(0xFF1B2C78), Color(0xFF0C1236)))
internal val RojoColgarPc = Color(0xFFE53935)
private val VerdeContestarPc = Color(0xFF2E9E55)

/**
 * El micro: tachado si está silenciado **o si este aparato no tiene micro**
 * (como la cámara, que sale tachada cuando no está, sin más rótulo; decisión
 * del usuario del 08-11). Sin micro no se puede pulsar: la llamada ya manda
 * silencio ([MediosLlamadaJvm], `MediosLlamadaIos`). El otro lado no se entera
 * de que aquí no hay micro: oye silencio, igual que con el micro silenciado.
 */
@Composable
private fun BotonMicroPc(e: EstadoLlamada.EnCurso, alSilenciar: (Boolean) -> Unit) {
    val hayMicro = remember { runCatching { hayMicrofono() }.getOrDefault(true) }
    val tachado = e.silenciado || !hayMicro
    BotonLlamadaPc(
        if (tachado) Res.drawable.ic_microfono_tachado else Res.drawable.ic_microfono,
        stringResource(Res.string.llamada_microfono), activo = tachado, habilitado = hayMicro,
    ) { alSilenciar(!e.silenciado) }
}

/** Un botón redondo con su etiqueta, como en Android. [activo] = interruptor encendido. También lo usa la sala (SalasPc.kt). */
@Composable
internal fun BotonLlamadaPc(
    icono: DrawableResource,
    etiqueta: String,
    activo: Boolean = false,
    color: Color? = null,
    tam: Dp = 62.dp,
    giro: Float = 0f,
    habilitado: Boolean = true,
    /** Un globo rojo con el número (los mensajes sin leer de «Chat», 01-12); 0, sin globo. */
    insignia: Int = 0,
    etiquetaPrueba: String? = null,
    alPulsar: () -> Unit,
) {
    // En el iPhone caben cinco a lo ancho (375 dp el más estrecho).
    val ancho = if (enTelefono) ANCHO_BOTON_LLAMADA_TELEFONO else 100.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(ancho).then(if (etiquetaPrueba != null) Modifier.testTag(etiquetaPrueba) else Modifier)) {
        Box {
            Box(
                Modifier.size(tam).clip(CircleShape)
                    .background(color ?: if (activo) Color.White else Color.White.copy(alpha = 0.16f))
                    .clickable(enabled = habilitado, onClick = alPulsar),
                contentAlignment = Alignment.Center,
            ) {
                IconoPc(
                    icono, etiqueta, modifier = Modifier.rotate(giro), tamano = 28.dp,
                    color = if (activo && color == null) Color(0xFF1B1F3B) else Color.White,
                )
            }
            if (insignia > 0) {
                Text(
                    if (insignia > 99) "99+" else insignia.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).clip(CircleShape).background(RojoColgarPc)
                        .padding(horizontal = 6.dp, vertical = 1.dp).testTag("insignia-chat"),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        EtiquetaBotonLlamadaPc(etiqueta, ancho)
    }
}

/** El ancho de un botón de llamada con su etiqueta en el teléfono. */
internal val ANCHO_BOTON_LLAMADA_TELEFONO = 72.dp

/**
 * La etiqueta de un botón de llamada, en [ancho]. Si una palabra no cabe a lo ancho («distorsionada» en los
 * 72 dp del teléfono, O199) o la etiqueta entera no cabe en dos líneas («Выключить мой микрофон», O332), la
 * letra se achica lo justo; y si ni así, usa más líneas: nunca se parte una palabra ni desaparece texto
 * ([ajusteEtiquetaLlamada]). A las que caben no les cambia nada.
 */
@Composable
internal fun EtiquetaBotonLlamadaPc(etiqueta: String, ancho: Dp, alMedir: ((TextLayoutResult) -> Unit)? = null) {
    val base = MaterialTheme.typography.labelMedium
    val medidor = rememberTextMeasurer()
    val densidad = LocalDensity.current
    val (estilo, lineas) = remember(etiqueta, ancho, base, densidad) {
        ajusteEtiquetaLlamada(etiqueta, base, with(densidad) { ancho.toPx() }.toInt(), medidor)
    }
    Text(
        etiqueta, style = estilo, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center, maxLines = lineas,
        onTextLayout = { alMedir?.invoke(it) },
    )
}

/** mm:ss desde [desdeMs], al segundo. También lo usa la sala (SalasPc.kt). */
@Composable
internal fun cronometro(desdeMs: Long): String {
    var ahora by remember { mutableLongStateOf(ahoraMs()) }
    LaunchedEffect(desdeMs) {
        while (true) {
            ahora = ahoraMs()
            delay(500)
        }
    }
    val s = ((ahora - desdeMs) / 1000).coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/**
 * Ajustes → Privacidad → Llamadas: el ajuste general, que apaga todas; lo que
 * da permiso es activarlas en cada chat.
 */
@Composable
internal fun SeccionLlamadas(servicios: ServiciosEscritorio) {
    var recibir by remember { mutableStateOf(servicios.preferencias.recibirLlamadas) }
    val hayMedios = servicios.mediosLlamada != null
    // La tarjeta de `SeccionLlamadas` en Android (fase 1 de docs/diseno-apariencia.md).
    Tarjeta {
        Text(stringResource(Res.string.llamadas_titulo), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(Res.string.llamadas_recibir_texto),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (hayMedios) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.llamadas_recibir), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = recibir, onCheckedChange = { si ->
                    recibir = si
                    servicios.recibirLlamadas(si)
                })
            }
        } else {
            // Sin medios en este aparato: el interruptor de Android, apagado y
            // «No disponible», sin explicar el motivo (regla del 13-11).
            InterruptorNoDisponible(stringResource(Res.string.llamadas_recibir))
        }
        // Qué micro, altavoz y cámara (solo en el PC, donde puede haber varios).
        // Las listas se leen al abrir Ajustes: lo que se acaba de enchufar sale.
        if (DispositivosLlamada.disponible) {
            val listas by produceState(Triple(emptyList<String>(), emptyList<String>(), emptyList<String>())) {
                value = withContext(Dispatchers.IO) {
                    Triple(DispositivosLlamada.microfonos(), DispositivosLlamada.altavoces(), DispositivosLlamada.camaras())
                }
            }
            val p = servicios.preferencias
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(Res.string.llamadas_aparatos_texto),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilaAparatoPc(stringResource(Res.string.llamada_microfono), listas.first, p.microfonoLlamada) {
                p.microfonoLlamada = it
                DispositivosLlamada.microfono = it
            }
            FilaAparatoPc(stringResource(Res.string.llamadas_altavoz), listas.second, p.altavozLlamada) {
                p.altavozLlamada = it
                DispositivosLlamada.altavoz = it
            }
            FilaAparatoPc(stringResource(Res.string.llamada_camara), listas.third, p.camaraLlamada) {
                p.camaraLlamada = it
                DispositivosLlamada.camara = it
            }
        }
    }
}

/**
 * Una fila de aparato: su nombre y un desplegable con «El del sistema» y los
 * que hay. Si el guardado ya no está enchufado, se enseña igual (es lo que se
 * usará si vuelve) y la llamada cae en el del sistema mientras tanto.
 */
@Composable
private fun FilaAparatoPc(etiqueta: String, opciones: List<String>, inicial: String?, alElegir: (String?) -> Unit) {
    var actual by remember { mutableStateOf(inicial) }
    var abierto by remember { mutableStateOf(false) }
    val delSistema = stringResource(Res.string.llamadas_del_sistema)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(etiqueta, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Box {
            TextButton(onClick = { abierto = true }) {
                Text(actual ?: delSistema, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 260.dp))
            }
            DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
                DropdownMenuItem(text = { Text(delSistema) }, onClick = { actual = null; abierto = false; alElegir(null) })
                for (o in opciones) {
                    DropdownMenuItem(text = { Text(o) }, onClick = { actual = o; abierto = false; alElegir(o) })
                }
            }
        }
    }
}

/** Una llamada del historial: hacia dónde, cómo acabó y cuánto duró. */
@Composable
internal fun FilaLlamadaPc(l: es.secureaudit.privchat.chat.LlamadaUi) {
    val texto = when (l.resultado) {
        "hecha" -> stringResource(
            when {
                l.conVideo && l.saliente -> Res.string.llamada_hist_video_saliente
                l.conVideo -> Res.string.llamada_hist_video_entrante
                l.saliente -> Res.string.llamada_hist_saliente
                else -> Res.string.llamada_hist_entrante
            },
        ) +
            " · ${l.segundos / 60}:${(l.segundos % 60).toString().padStart(2, '0')}"
        "perdida" -> stringResource(Res.string.llamada_hist_perdida)
        "rechazada" -> stringResource(Res.string.llamada_hist_rechazada)
        "no_disponible" -> stringResource(Res.string.llamada_hist_no_disponible)
        "sin_respuesta" -> stringResource(Res.string.llamada_hist_sin_respuesta)
        "ocupado" -> stringResource(Res.string.llamada_hist_ocupado)
        "cancelada" -> stringResource(Res.string.llamada_hist_cancelada)
        else -> stringResource(Res.string.llamada_hist_fallida)
    }
    // Con su icono, como en Android: el teléfono o la cámara.
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconoPc(if (l.conVideo) Res.drawable.ic_video else Res.drawable.ic_telefono, "", tamano = 18.dp)
        Spacer(Modifier.width(8.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Lo que sale al pulsar llamar cuando todavía no se puede: activarlas con el
 * aviso de privacidad (R1–R3), esperar al otro o encenderlas en Ajustes.
 */
@Composable
internal fun DialogoLlamadasChat(
    nombre: String,
    disponibilidad: es.secureaudit.privchat.llamada.DisponibilidadLlamada?,
    alCerrar: () -> Unit,
    alActivar: (Boolean) -> Unit,
    alEncender: () -> Unit,
) {
    when (disponibilidad) {
        es.secureaudit.privchat.llamada.DisponibilidadLlamada.SIN_ACTIVAR,
        es.secureaudit.privchat.llamada.DisponibilidadLlamada.INVITA -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = alCerrar,
            title = { Text(stringResource(Res.string.llamadas_chat_activar_titulo, nombre)) },
            text = { Text(stringResource(if (disponibilidad == es.secureaudit.privchat.llamada.DisponibilidadLlamada.INVITA) Res.string.llamadas_chat_aviso_invita else Res.string.llamadas_chat_aviso, nombre)) },
            confirmButton = { TextButton(onClick = { alActivar(true) }) { Text(stringResource(Res.string.llamadas_chat_activar)) } },
            dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.llamadas_chat_cancelar)) } },
        )
        es.secureaudit.privchat.llamada.DisponibilidadLlamada.ESPERANDO -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = alCerrar,
            text = { Text(stringResource(Res.string.llamadas_chat_esperando, nombre)) },
            confirmButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.llamadas_chat_entendido)) } },
            dismissButton = { TextButton(onClick = { alActivar(false) }) { Text(stringResource(Res.string.llamadas_chat_desactivar_corto)) } },
        )
        es.secureaudit.privchat.llamada.DisponibilidadLlamada.APAGADAS -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = alCerrar,
            text = { Text(stringResource(Res.string.llamadas_chat_apagadas)) },
            confirmButton = { TextButton(onClick = alEncender) { Text(stringResource(Res.string.llamadas_chat_encender)) } },
            dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.llamadas_chat_cancelar)) } },
        )
        else -> LaunchedEffect(Unit) { alCerrar() }
    }
}

/** La banda del chat cuando el otro las ha activado y yo no. */
@Composable
internal fun BandaInvitacionLlamadas(servicios: ServiciosEscritorio, chatId: String, nombre: String) {
    val estadoMotor by servicios.engine.state.collectAsState()
    val version by servicios.engine.versionLlamadas.collectAsState()
    var estado by remember(chatId) { mutableStateOf<es.secureaudit.privchat.llamada.DisponibilidadLlamada?>(null) }
    LaunchedEffect(chatId, estadoMotor, version) {
        estado = withContext(Dispatchers.IO) { runCatching { servicios.engine.disponibilidadLlamada(chatId) }.getOrNull() }
    }
    if (estado != es.secureaudit.privchat.llamada.DisponibilidadLlamada.INVITA) return
    val ambito = rememberCoroutineScope()
    var dialogo by remember(chatId) { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.llamadas_chat_invita, nombre),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = {
            ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.ocultarInvitacionLlamadas(chatId) } }
        }) { Text(stringResource(Res.string.llamadas_chat_ahora_no)) }
        TextButton(onClick = { dialogo = true }) { Text(stringResource(Res.string.llamadas_chat_activar_tambien)) }
    }
    if (dialogo) {
        DialogoLlamadasChat(
            nombre = nombre,
            disponibilidad = estado,
            alCerrar = { dialogo = false },
            alActivar = { si ->
                dialogo = false
                ambito.launch(Dispatchers.IO) { runCatching { servicios.engine.activarLlamadas(chatId, si) } }
            },
            alEncender = { dialogo = false },
        )
    }
}

/**
 * Subtítulos de lo que dice el otro (docs/diseno-traduccion-chats.md §10, F5): la línea que toca y el aviso de que
 * son automáticos (o de por qué no salen). El botón va con los redondos. Se hacen aquí, con la voz que ya suena.
 */
@Composable
private fun SubtitulosLlamadaPc(servicios: ServiciosEscritorio, e: EstadoLlamada.EnCurso) {
    if (!servicios.subtitulosEnLlamadas) return
    val activos = e.subtitulos == es.secureaudit.privchat.chat.SubtitulosVer.ACTIVOS
    Column(Modifier.widthIn(max = 560.dp).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (activos) {
            Spacer(Modifier.height(10.dp))
            // Alto fijo de dos líneas: que el texto que entra y sale no mueva lo demás.
            Box(Modifier.heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
                Text(
                    e.subtitulo,
                    style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center,
                    maxLines = 3, modifier = Modifier.testTag("llamada-subtitulo"),
                )
            }
        }
        val aviso = when (e.subtitulos) {
            es.secureaudit.privchat.chat.SubtitulosVer.ACTIVOS -> stringResource(Res.string.directo_subtitulos_etiqueta)
            es.secureaudit.privchat.chat.SubtitulosVer.FALTA_PAQUETE -> stringResource(Res.string.directo_subtitulos_falta)
            es.secureaudit.privchat.chat.SubtitulosVer.ATRASADO -> stringResource(Res.string.directo_subtitulos_atrasado)
            else -> null
        }
        if (aviso != null) {
            Spacer(Modifier.height(4.dp))
            Text(aviso, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f), textAlign = TextAlign.Center)
        }
    }
}

/** El botón redondo «Subtítulos», con los demás de la llamada. Solo donde la plataforma los tiene. */
@Composable
private fun BotonSubtitulosPc(servicios: ServiciosEscritorio, e: EstadoLlamada.EnCurso, enIo: (() -> Unit) -> Unit) {
    if (!servicios.subtitulosEnLlamadas) return
    val activos = e.subtitulos == es.secureaudit.privchat.chat.SubtitulosVer.ACTIVOS
    BotonLlamadaPc(
        Res.drawable.ic_subtitulos, stringResource(Res.string.directo_subtitulos_poner), activo = activos,
        etiquetaPrueba = "llamada-subtitulos-boton",
    ) { enIo { servicios.llamadas.subtitulos(!activos) } }
}
