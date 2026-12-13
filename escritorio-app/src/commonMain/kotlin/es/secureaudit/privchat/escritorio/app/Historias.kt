@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.key
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.comun.abrirEscritura
import es.secureaudit.p2pmsg.comun.formatearHoraDeMensaje
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.SumideroEnMemoria
import es.secureaudit.privchat.chat.ClipUi
import es.secureaudit.privchat.chat.HistoriasAutorUi
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cd_play
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.historias_ajustes_audiencia
import es.secureaudit.privchat.escritorio.app.recursos.historias_ajustes_verificados
import es.secureaudit.privchat.escritorio.app.recursos.historias_anadir
import es.secureaudit.privchat.escritorio.app.recursos.historias_audiencia_hint
import es.secureaudit.privchat.escritorio.app.recursos.historias_audiencia_nadie
import es.secureaudit.privchat.escritorio.app.recursos.historias_audiencia_titulo
import es.secureaudit.privchat.escritorio.app.recursos.historias_caduca
import es.secureaudit.privchat.escritorio.app.recursos.historias_coste
import es.secureaudit.privchat.escritorio.app.recursos.historias_coste_nadie
import es.secureaudit.privchat.escritorio.app.recursos.historias_demasiados
import es.secureaudit.privchat.escritorio.app.recursos.error_generico
import es.secureaudit.privchat.escritorio.app.recursos.historias_entrega
import es.secureaudit.privchat.escritorio.app.recursos.historias_mias
import es.secureaudit.privchat.escritorio.app.recursos.historias_mias_corto
import es.secureaudit.privchat.escritorio.app.recursos.historias_pie
import es.secureaudit.privchat.escritorio.app.recursos.historias_publicar
import es.secureaudit.privchat.escritorio.app.recursos.historias_quitar
import es.secureaudit.privchat.escritorio.app.recursos.historias_quitar_confirmar
import es.secureaudit.privchat.escritorio.app.recursos.historias_respuestas
import es.secureaudit.privchat.escritorio.app.recursos.historias_tras_texto
import es.secureaudit.privchat.escritorio.app.recursos.historias_vacio_mias
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import es.secureaudit.p2pmsg.protocol.Reels
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.escritorio.app.recursos.historias_clip_numero
import es.secureaudit.privchat.escritorio.app.recursos.historias_mostrar
import es.secureaudit.privchat.escritorio.app.recursos.historias_nadie_sabe
import es.secureaudit.privchat.escritorio.app.recursos.historias_ninguna_oculta
import es.secureaudit.privchat.escritorio.app.recursos.historias_ocultar
import es.secureaudit.privchat.escritorio.app.recursos.denunciar
import es.secureaudit.privchat.escritorio.app.recursos.historias_ocultar_hint
import es.secureaudit.privchat.escritorio.app.recursos.historias_ocultas
import es.secureaudit.privchat.escritorio.app.recursos.historias_publicada
import es.secureaudit.privchat.escritorio.app.recursos.historias_reproducir
import es.secureaudit.privchat.escritorio.app.recursos.historias_responder
import es.secureaudit.privchat.escritorio.app.recursos.historias_titulo
import es.secureaudit.privchat.escritorio.app.recursos.ic_reproducir
import es.secureaudit.privchat.escritorio.app.recursos.video_playback_failed
import kotlinx.coroutines.Dispatchers
import es.secureaudit.privchat.escritorio.app.recursos.historias_ajustes_wifi_hint
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.OutlinedButton
import es.secureaudit.privchat.escritorio.app.recursos.*

/*
 * Historias del perfil en el escritorio y en el iPhone (2.9.0 de Android,
 * docs/diseno-reels.md §10, fase 2): la fila de circulos encima de la lista,
 * el visor negro a pantalla entera (O54), «Mis historias», y el rincon de Ajustes.
 *
 * El motor es el mismo que en Android (`:nucleo`): recibir, caducar, citar,
 * reaccionar y ocultar ya estan hechos alli. Aqui solo se pinta. Un PC no
 * graba video, asi que desde aqui se VEN historias, se responde y se
 * reacciona; publicar es cosa del telefono. Quien ha visto que no viaja.
 */

private val EMOJIS_HISTORIA = listOf("👍", "❤️", "😂", "😮", "😢", "🔥")

/**
 * La fila de circulos: un autor por circulo, los que tienen algo sin ver por
 * delante y con el anillo de color; gris, ya visto. Sin historias vivas, nada.
 */
@Composable
internal fun FilaHistorias(
    historias: List<HistoriasAutorUi>,
    alAbrir: (HistoriasAutorUi) -> Unit,
    /** Lo mio (iPhone, que graba): mis clips vivos, mi circulo y publicar. En un PC no sale. */
    misHistorias: List<ClipUi> = emptyList(),
    miPeerId: String = "",
    miNombre: String = "",
    miFoto: ByteArray? = null,
    filaVisible: Boolean = false,
    alPublicar: () -> Unit = {},
    alVerMias: () -> Unit = {},
) {
    val conMio = grabarVideoDisponible
    if (historias.isEmpty() && misHistorias.isEmpty() && !(conMio && filaVisible)) return
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (conMio) {
            item(key = "historias-mias") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(64.dp).clickable { if (misHistorias.isEmpty()) alPublicar() else alVerMias() },
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Box(
                            Modifier.size(56.dp)
                                .border(2.dp, if (misHistorias.isEmpty()) Color.Transparent else MaterialTheme.colorScheme.primary, CircleShape)
                                .padding(4.dp),
                            contentAlignment = Alignment.Center,
                        ) { Avatar(miNombre, miPeerId, foto = miFoto, tamano = 46.dp) }
                        Box(
                            Modifier.size(20.dp).background(MaterialTheme.colorScheme.primary, CircleShape)
                                .border(2.dp, MaterialTheme.colorScheme.background, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Text("+", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelMedium) }
                    }
                    Text(stringResource(Res.string.historias_mias_corto), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
        items(historias.size, key = { historias[it].peerId }) { i ->
            val h = historias[i]
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(64.dp).clickable { alAbrir(h) },
            ) {
                Box(
                    Modifier
                        .size(56.dp)
                        .border(2.dp, if (h.sinVer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Avatar(h.nombre, h.peerId, foto = h.foto, tamano = 46.dp)
                }
                Text(
                    h.nombre,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (h.sinVer) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

/**
 * El visor de historias, como `VisorHistorias` de Android (O54 de
 * docs/diseno-apariencia.md): negro y a pantalla entera, un autor por pagina
 * del paginador, sus clips uno tras otro con la barra de segmentos arriba, la
 * cabecera (foto, nombre, hora y «⋮» con «No ver sus historias» y
 * «Denunciar») y abajo el pie, las reacciones y «Responder». Toque a la
 * derecha, el clip siguiente (tras el ultimo, el autor siguiente; tras el
 * ultimo autor se cierra); a la izquierda, el anterior. Ver un clip lo marca
 * como visto, que es local y no le dice nada a nadie.
 *
 * Cada clip suena DENTRO de la pantalla con `ReproductorVideo` (O71): arranca
 * solo, al acabar pasa al siguiente, mantener pulsado lo para y su segmento se
 * llena con el avance. En el PC el video tapa lo que se pinte encima, asi que
 * cabecera y acciones van arriba y abajo, fuera de el. Sin reproductor
 * integrado (PC sin JavaFX) se queda como antes: primer fotograma y ▶ que lo
 * abre en el de la plataforma. No hay FLAG_SECURE.
 *
 * En el iPhone ocupa la pantalla entera y lo que se toca queda fuera de la
 * barra de estado; en el PC, la ventana entera de la app.
 */
@Composable
internal fun VisorHistorias(
    servicios: ServiciosEscritorio,
    historias: List<HistoriasAutorUi>,
    inicial: Int,
    alResponder: (HistoriasAutorUi, ClipUi) -> Unit,
    alCerrar: () -> Unit,
    /** El clip por el que se empieza en la primera pagina (Mis historias); null: el primero sin ver. */
    clipInicial: String? = null,
) {
    // El orden de los autores se fija al abrir: marcar un clip como visto
    // reordena la fila (lo que queda sin ver va delante) y el paginador
    // saltaria de autor. Cada pagina busca a su autor, vivo, por su id.
    val orden = remember { historias.map { it.peerId } }
    if (orden.isEmpty()) {
        LaunchedEffect(Unit) { alCerrar() }
        return
    }
    val ambito = rememberCoroutineScope()
    Dialog(
        onDismissRequest = alCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false),
    ) {
        val paginador = rememberPagerState(initialPage = inicial.coerceIn(0, orden.size - 1)) { orden.size }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(state = paginador, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 0) { pagina ->
                val activa = pagina == paginador.currentPage
                val alFin: () -> Unit = {
                    if (pagina + 1 < orden.size) {
                        ambito.launch { paginador.animateScrollToPage(pagina + 1) }
                    } else {
                        alCerrar()
                    }
                }
                val alAntes: () -> Unit = {
                    if (pagina > 0) ambito.launch { paginador.animateScrollToPage(pagina - 1) }
                }
                val autor = historias.firstOrNull { it.peerId == orden[pagina] }
                if (autor == null) {
                    // Ya no tiene historias vivas (caducaron o se ocultaron): se pasa.
                    LaunchedEffect(activa) { if (activa) alFin() }
                } else {
                    PaginaAutor(
                        servicios = servicios,
                        autor = autor,
                        activa = activa,
                        clipInicial = if (pagina == inicial) clipInicial else null,
                        alResponder = { alResponder(autor, it) },
                        alOcultar = {
                            ambito.launch {
                                withContext(Dispatchers.IO) { runCatching { servicios.engine.setReelsOcultos(autor.peerId, true) } }
                            }
                            alCerrar()
                        },
                        alFinDelAutor = alFin,
                        alAntesDelAutor = alAntes,
                    )
                }
            }
            IconButton(
                onClick = alCerrar,
                modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 22.dp, end = 4.dp),
            ) {
                IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.cerrar), tamano = 24.dp, color = Color.White)
            }
        }
    }
}

/**
 * Las historias de UN autor, como antes (la fila de `PantallaPrincipal`):
 * ahora es el visor de [VisorHistorias] con una sola pagina. Para pasar de un
 * autor a otro como en Android, llamar a [VisorHistorias] con todos.
 */
@Composable
internal fun DialogoHistorias(
    servicios: ServiciosEscritorio,
    autor: HistoriasAutorUi,
    alResponder: (ClipUi) -> Unit,
    alCerrar: () -> Unit,
) {
    VisorHistorias(
        servicios = servicios,
        historias = listOf(autor),
        inicial = 0,
        alResponder = { _, clip -> alResponder(clip) },
        alCerrar = alCerrar,
    )
}

/**
 * Una pagina del visor: los clips de un autor, uno a uno (`PaginaAutor` de Android).
 *
 * Con reproductor integrado ([reproductorIntegradoDisponible]) cada clip
 * suena dentro, arranca solo, pasa al siguiente al acabar, se para mientras
 * se mantiene pulsado y llena su segmento con el avance. En el iPhone la
 * cabecera y las acciones van encima del video, como en Android; en el PC
 * ([reproductorDejaVerEncima] false) van arriba y abajo, fuera de el, y los
 * toques llegan por el propio reproductor. Sin reproductor integrado, como
 * antes: primer fotograma y ▶ que abre el del sistema.
 */
@Composable
private fun PaginaAutor(
    servicios: ServiciosEscritorio,
    autor: HistoriasAutorUi,
    activa: Boolean,
    clipInicial: String?,
    alResponder: (ClipUi) -> Unit,
    alOcultar: () -> Unit,
    alFinDelAutor: () -> Unit,
    alAntesDelAutor: () -> Unit,
) {
    val clips = autor.clips
    if (clips.isEmpty()) {
        LaunchedEffect(activa) { if (activa) alFinDelAutor() }
        return
    }
    // Se empieza por el pedido; si no, por el primero sin ver; si estan todos vistos, por el primero.
    var indice by remember(autor.peerId) {
        mutableIntStateOf(
            clips.indexOfFirst { it.id == clipInicial }.takeIf { it >= 0 }
                ?: clips.indexOfFirst { !it.visto }.coerceAtLeast(0),
        )
    }
    val actual = indice.coerceIn(0, clips.size - 1)
    val clip = clips[actual]
    val ambito = rememberCoroutineScope()
    val integrado = reproductorIntegradoDisponible
    // Todo encima del video: en el iPhone, y sin reproductor integrado (fotograma y ▶).
    val encima = reproductorDejaVerEncima || !integrado
    // Pausa: mientras se mantiene pulsado y mientras se lee «Denunciar», como en Android.
    var pausado by remember { mutableStateOf(false) }
    var progreso by remember(clip.id) { mutableFloatStateOf(0f) }
    var menu by remember { mutableStateOf(false) }
    var denunciando by remember { mutableStateOf(false) }
    if (denunciando) {
        DialogoDenunciar(
            QueSeDenuncia.HISTORIA,
            alCerrar = {
                denunciando = false
                pausado = false
            },
            cortar = stringResource(Res.string.historias_ocultar),
            alCortar = alOcultar,
        )
    }
    // En el PC el video taparia el menu «⋮» y el dialogo de denunciar: mientras
    // estan abiertos se encoge a nada (sin destruirlo) y se calla.
    val tapado = !encima && (menu || denunciando)
    // Los bytes y el fotograma, a cero en cuanto cambia el clip (fallo 82 de
    // Android): nunca se reproduce lo del clip anterior.
    var bytes by remember(clip.id) { mutableStateOf<ByteArray?>(null) }
    var fotograma by remember(clip.id) { mutableStateOf<ImageBitmap?>(null) }
    var cargando by remember(clip.id) { mutableStateOf(true) }
    var fallo by remember(clip.id) { mutableStateOf(false) }
    var reproducido by remember(clip.id) { mutableStateOf(false) }
    LaunchedEffect(clip.id) {
        val (datos, imagen) = withContext(Dispatchers.IO) {
            val leidos = runCatching {
                val s = SumideroEnMemoria()
                servicios.engine.copiarAdjuntoA(clip.id, s)
                s.toByteArray()
            }.getOrNull()
            // El fotograma solo hace falta sin reproductor integrado.
            leidos to if (integrado) null else leidos?.let { runCatching { fotogramaDeVideo(it, "historia.mp4") }.getOrNull() }
        }
        bytes = datos
        fotograma = imagen
        cargando = false
        if (datos == null) fallo = true
    }
    LaunchedEffect(clip.id, activa) {
        if (activa && !clip.visto && !clip.propio) {
            withContext(Dispatchers.IO) { runCatching { servicios.engine.marcarReelVisto(clip.id) } }
        }
    }

    fun siguiente() {
        if (actual + 1 < clips.size) indice = actual + 1 else alFinDelAutor()
    }

    fun anterior() {
        if (actual > 0) indice = actual - 1 else alAntesDelAutor()
    }

    fun reproducir() {
        val datos = bytes ?: return
        if (reproducirVideo(datos, "historia-${clip.indice + 1}.mp4")) reproducido = true else fallo = true
    }

    // El video (o, sin reproductor integrado, su primer fotograma).
    val video: @Composable () -> Unit = {
        val datos = bytes
        if (integrado) {
            if (datos != null && !fallo) {
                key(clip.id) {
                    ReproductorVideo(
                        bytes = datos,
                        nombre = "historia-${clip.indice + 1}.mp4",
                        activa = activa && !pausado && !tapado,
                        modifier = if (tapado) Modifier.size(0.dp) else Modifier.fillMaxSize(),
                        alAcabar = { siguiente() },
                        alProgreso = { p, d -> if (d > 0) progreso = (p.toFloat() / d).coerceIn(0f, 1f) },
                        alFallar = { fallo = true },
                        // En el iPhone toca la zona de Compose de encima; en el PC, el propio video.
                        alTocar = if (encima) null else { x -> if (x < 1f / 3f) anterior() else siguiente() },
                        alMantener = if (encima) null else { p -> pausado = p },
                    )
                }
            }
        } else {
            fotograma?.let {
                Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            }
        }
    }
    // Zonas de toque: el tercio izquierdo, atras; el resto, adelante; mantener, pausa.
    // En el PC queda debajo del video y solo recibe donde no lo hay (cargando, fallo).
    val zonas: @Composable () -> Unit = {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(clip.id, clips.size, activa) {
                    detectTapGestures(
                        onTap = { pos -> if (pos.x < size.width / 3f) anterior() else siguiente() },
                        onPress = {
                            pausado = true
                            try {
                                tryAwaitRelease()
                            } finally {
                                pausado = false
                            }
                        },
                    )
                },
        )
    }
    // En medio: cargando, por que no, o ▶ (el reproductor de la plataforma, sin el integrado).
    val centro: @Composable () -> Unit = {
        when {
            cargando -> CircularProgressIndicator(color = Color.White)
            fallo || !reproducirVideoDisponible -> Text(
                stringResource(Res.string.video_playback_failed),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp),
            )
            !integrado -> Box(
                Modifier.size(72.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).clickable { reproducir() },
                contentAlignment = Alignment.Center,
            ) {
                IconoPc(Res.drawable.ic_reproducir, stringResource(Res.string.cd_play), tamano = 40.dp, color = Color.White)
            }
        }
    }
    // Segmentos y cabecera.
    val cabecera: @Composable (Modifier) -> Unit = { m ->
        Column(m.fillMaxWidth().padding(start = 8.dp, end = 48.dp, top = 12.dp, bottom = if (encima) 0.dp else 8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                clips.forEachIndexed { i, _ ->
                    LinearProgressIndicator(
                        progress = {
                            when {
                                i < actual -> 1f
                                i == actual && integrado -> progreso
                                i == actual && reproducido -> 1f
                                else -> 0f
                            }
                        },
                        modifier = Modifier.weight(1f).height(3.dp),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.35f),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(autor.nombre, autor.peerId, foto = autor.foto, tamano = 36.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(autor.nombre, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(clip.hora, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                }
                if (!clip.propio) {
                    Box {
                        IconButton(onClick = { menu = true }) {
                            IconoPc(Res.drawable.ic_mas, stringResource(Res.string.lugar_mas), tamano = 24.dp, color = Color.White)
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.historias_ocultar)) },
                                onClick = { menu = false; alOcultar() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(Res.string.denunciar)) },
                                onClick = { menu = false; pausado = true; denunciando = true },
                            )
                        }
                    }
                }
            }
        }
    }
    // La traducción de los pies de este autor: en memoria y sin «Traducir siempre» (no hay chat del que colgarlo).
    val nombresPropios = remember(autor.nombre) { nombresProtegidos(autor.nombre) }
    val traduccionPie = rememberTraduccionDeChat(servicios, chat = null, nombres = nombresPropios, guardar = false) { emptyMap() }
    DialogoDescargarIdioma(traduccionPie)
    // Pie y acciones.
    val acciones: @Composable (Modifier) -> Unit = { m ->
        Column(m.fillMaxWidth().padding(horizontal = 12.dp, vertical = 20.dp)) {
            if (clip.pie.isNotBlank()) {
                // El pie de una historia ajena se puede traducir (docs/diseno-traduccion-chats.md §7), pero no
                // se guarda: la historia caduca. Mientras se vea, con su etiqueta y «Ver original».
                val apagadoHistoria = Color.White.copy(alpha = 0.7f)
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalTraduccionChat provides traduccionPie.takeIf { !clip.propio },
                    androidx.compose.material3.LocalContentColor provides Color.White,
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                    ) {
                        ConTraduccion(
                            clip.id, es.secureaudit.p2pmsg.traduccion.IndiceTraduccion.TIPO_PIE,
                            colorApagado = apagadoHistoria, colorEnlace = Color.White, colorAviso = Color.White,
                        ) { apagado ->
                            Text(
                                clip.pie,
                                color = if (apagado) apagadoHistoria else Color.White,
                                style = if (apagado) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                            )
                        }
                        ChipTraducir(
                            listOf(TraduccionDeChat.Parte(clip.id, es.secureaudit.p2pmsg.traduccion.IndiceTraduccion.TIPO_PIE, clip.pie)),
                            remitente = autor.peerId,
                            colorApagado = apagadoHistoria,
                            colorEnlace = Color.White,
                            colorFondo = Color.White.copy(alpha = 0.18f),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            if (clip.propio) {
                // Lo mio: lo que me ha llegado, nunca un «visto».
                val entrega = clip.entrega
                Text(
                    buildString {
                        if (entrega != null) append(stringResource(Res.string.historias_entrega, entrega.first, entrega.second))
                        if (clip.reacciones.isNotEmpty()) {
                            if (isNotEmpty()) append(" · ")
                            append(clip.reacciones.joinToString(" ") { it.emoji })
                        }
                        if (clip.respuestas > 0) {
                            if (isNotEmpty()) append(" · ")
                            append(stringResource(Res.string.historias_respuestas, clip.respuestas))
                        }
                    },
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelMedium,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    // Los emojis se reparten el ancho que sobra; «Responder» no se parte.
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                        for (emoji in EMOJIS_HISTORIA) {
                            TextoEmoji(
                                emoji,
                                MaterialTheme.typography.titleMedium.fontSize,
                                Modifier
                                    .clickable {
                                        ambito.launch {
                                            withContext(Dispatchers.IO) { runCatching { servicios.engine.reaccionar(autor.peerId, clip.id, emoji) } }
                                        }
                                    }
                                    .padding(6.dp),
                            )
                        }
                    }
                    TextButton(onClick = { alResponder(clip) }) {
                        Text(stringResource(Res.string.historias_responder), color = Color.White, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }

    if (encima) {
        // iPhone (y el PC sin reproductor integrado): todo encima del video, como Android.
        Box(Modifier.fillMaxSize()) {
            video()
            zonas()
            Box(Modifier.align(Alignment.Center)) { centro() }
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                cabecera(Modifier.align(Alignment.TopStart))
                acciones(Modifier.align(Alignment.BottomCenter))
            }
        }
    } else {
        // PC: cabecera arriba, video en medio, acciones abajo; nada pisa el video.
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            cabecera(Modifier)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                zonas()
                video()
                centro()
            }
            acciones(Modifier)
        }
    }
}

/**
 * Antes de publicar (iPhone): la vista previa, el pie, y el coste en cifras
 * —a cuantos contactos va y cuantos MB— como en Android. Publica y cierra.
 */
@Composable
internal fun DialogoPublicarHistoria(
    servicios: ServiciosEscritorio,
    bytes: ByteArray,
    hayCadena: Boolean,
    alHecho: (String?) -> Unit,
    alCancelar: () -> Unit,
    /**
     * 2.24.1: el ámbito de quien abre el diálogo. Con él, «Publicar» cierra el
     * diálogo en el acto ([alEmpezar]), el clip sale ya en la fila y la
     * publicación sigue aunque el diálogo ya no esté. Sin él, como antes.
     */
    ambitoExterno: kotlinx.coroutines.CoroutineScope? = null,
    alEmpezar: () -> Unit = {},
) {
    var pie by remember { mutableStateOf("") }
    var publicando by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    val coste by produceState<Pair<Int, Long>?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { servicios.engine.costeReel() }.getOrNull() ?: (0 to 0L) }
    }
    val fotograma by produceState<Any?>(Unit, bytes) {
        value = withContext(Dispatchers.IO) { runCatching { fotogramaDeVideo(bytes, "historia.mp4") }.getOrNull() } ?: false
    }
    val demasiados = stringResource(Res.string.historias_demasiados, Reels.MAX_CLIPS)
    // El resto de errores, por su tipo (Errores.kt): su `message` está en
    // español y salía tal cual en cualquier idioma (§4.125).
    val traducirError = traductorDeErrores()
    val generico = stringResource(Res.string.error_generico, huecoMotor(0))
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!publicando) alCancelar() },
        title = { Text(stringResource(if (hayCadena) Res.string.historias_anadir else Res.string.historias_publicar)) },
        text = {
            Column {
                (fotograma as? ImageBitmap)?.let {
                    Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)))
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = pie,
                    onValueChange = { if (it.length <= 200) pie = it },
                    label = { Text(stringResource(Res.string.historias_pie)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                val c = coste
                Text(
                    when {
                        c == null -> ""
                        c.first == 0 -> stringResource(Res.string.historias_coste_nadie)
                        else -> stringResource(Res.string.historias_coste, c.first, tamano(c.second))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(enabled = !publicando, onClick = {
                publicando = true
                // 2.24.1: el clip sale en el acto, con el id que tendrá su fila.
                val clipId = es.secureaudit.privchat.chat.nuevoIdDeMensaje()
                val pieAhora = pie
                HistoriasProvisionalesPc.clips.add(
                    es.secureaudit.privchat.chat.clipProvisional(
                        clipId, servicios.engine.peerId, pieAhora, es.secureaudit.p2pmsg.comun.ahoraMs(),
                    ),
                )
                if (ambitoExterno != null) alEmpezar()
                (ambitoExterno ?: ambito).launch {
                    val error = withContext(Dispatchers.IO) {
                        runCatching {
                            servicios.engine.publicarReel("reel-" + marcaDeTiempoLocal() + ".mp4", bytes, pieAhora, clipId = clipId)
                        }.exceptionOrNull()
                    }
                    // Publicado (su fila ya está en el estado) o rechazado: la provisional sobra.
                    HistoriasProvisionalesPc.quitar(clipId)
                    alHecho(
                        when (error) {
                            null -> null
                            is es.secureaudit.privchat.chat.ChatEngine.DemasiadosClips -> demasiados
                            else -> traducirError(error) ?: generico.replace(huecoMotor(0), nombreDeError(error))
                        },
                    )
                }
            }) {
                if (publicando) CircularProgressIndicator(Modifier.size(16.dp)) else Text(stringResource(if (hayCadena) Res.string.historias_anadir else Res.string.historias_publicar))
            }
        },
        dismissButton = { TextButton(enabled = !publicando, onClick = alCancelar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * Mis historias (iPhone), como `MisHistoriasScreen` de Android (O54): una
 * pantalla con su barra y «Atrás», lo que es en dos frases, publicar o
 * añadir, y una tarjeta por clip vivo con su hora, cuándo caduca, a cuántos
 * ha llegado y lo que han contestado; «Guardar fuera» (con el aviso de
 * Android delante) y «Quitar». Tocar la miniatura lo abre en el visor.
 *
 * En el iPhone ocupa la pantalla entera; en el PC (que no publica y no llega
 * aquí) sería una ventana del tamaño de las pantallas propias.
 */
@Composable
internal fun DialogoMisHistorias(
    servicios: ServiciosEscritorio,
    clips: List<ClipUi>,
    alPublicar: () -> Unit,
    alCerrar: () -> Unit,
    /** Mi foto, para la cabecera del visor (Android la pone). */
    miFoto: ByteArray? = null,
) {
    val ambito = rememberCoroutineScope()
    var quitando by remember { mutableStateOf<ClipUi?>(null) }
    // «Guardar fuera» pasa antes por el aviso de Android (save_warning_*).
    var avisoGuardar by remember { mutableStateOf<ClipUi?>(null) }
    var viendo by remember { mutableStateOf<String?>(null) }
    val tituloGuardar = stringResource(Res.string.historias_guardar_fuera)

    fun guardarFuera(clip: ClipUi) {
        Ficheros.guardar(tituloGuardar, "historia-${clip.indice + 1}.mp4") { destino ->
            if (destino == null) return@guardar
            ambito.launch {
                withContext(Dispatchers.IO) {
                    runCatching { destino.abrirEscritura().use { servicios.engine.copiarAdjuntoA(clip.id, it) } }
                }
                Ficheros.terminar(destino)
            }
        }
    }

    val pagina: @Composable () -> Unit = {
        PaginaTelefono(stringResource(Res.string.historias_mias), alCerrar) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Text(
                    stringResource(Res.string.historias_pie_mias),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(Res.string.historias_nadie_sabe),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = alPublicar, enabled = clips.size < Reels.MAX_CLIPS) {
                    Text(stringResource(if (clips.isEmpty()) Res.string.historias_publicar else Res.string.historias_anadir))
                }
                if (clips.size >= Reels.MAX_CLIPS) {
                    Text(
                        stringResource(Res.string.historias_demasiados, Reels.MAX_CLIPS),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (clips.isEmpty()) {
                    Text(
                        stringResource(Res.string.historias_vacio_mias),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(clips.size, key = { clips[it].id }) { i ->
                            val clip = clips[i]
                            FilaMiClip(
                                servicios,
                                clip,
                                alVer = { viendo = clip.id },
                                alQuitar = { quitando = clip },
                                alGuardarFuera = { avisoGuardar = clip },
                            )
                        }
                    }
                }
            }
        }
    }
    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)) {
        if (enTelefono) {
            pagina()
        } else {
            Surface(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .heightIn(max = 760.dp)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.background,
            ) { pagina() }
        }
    }
    quitando?.let { clip ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { quitando = null },
            title = { Text(stringResource(Res.string.historias_quitar)) },
            text = { Text(stringResource(Res.string.historias_quitar_confirmar)) },
            confirmButton = {
                TextButton(onClick = {
                    quitando = null
                    ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.engine.quitarReel(clip.id) } } }
                }) { Text(stringResource(Res.string.historias_quitar)) }
            },
            dismissButton = { TextButton(onClick = { quitando = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
    avisoGuardar?.let { clip ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { avisoGuardar = null },
            title = { Text(stringResource(Res.string.save_warning_title)) },
            text = { Text(stringResource(Res.string.save_warning_body)) },
            confirmButton = {
                TextButton(onClick = {
                    avisoGuardar = null
                    guardarFuera(clip)
                }) { Text(stringResource(Res.string.save_continue)) }
            },
            dismissButton = { TextButton(onClick = { avisoGuardar = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
    viendo?.let { id ->
        // Como Android: mis clips en el visor, con lo que me ha llegado en vez de reacciones.
        VisorHistorias(
            servicios = servicios,
            historias = if (clips.isEmpty()) {
                emptyList()
            } else {
                listOf(HistoriasAutorUi(servicios.engine.peerId, stringResource(Res.string.identity_me), miFoto, clips, sinVer = false))
            },
            inicial = 0,
            alResponder = { _, _ -> },
            alCerrar = { viendo = null },
            clipInicial = id,
        )
    }
}

/** Un clip mío en «Mis historias» (`FilaMiClip` de Android). */
@Composable
private fun FilaMiClip(
    servicios: ServiciosEscritorio,
    clip: ClipUi,
    alVer: () -> Unit,
    alQuitar: () -> Unit,
    alGuardarFuera: () -> Unit,
) {
    val fotograma by produceState<ImageBitmap?>(null, clip.id) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val s = SumideroEnMemoria()
                servicios.engine.copiarAdjuntoA(clip.id, s)
                fotogramaDeVideo(s.toByteArray(), "historia.mp4")
            }.getOrNull()
        }
    }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(width = 64.dp, height = 88.dp).clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = alVer),
                contentAlignment = Alignment.Center,
            ) {
                fotograma?.let {
                    Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } ?: IconoPc(Res.drawable.ic_video, stringResource(Res.string.historias_titulo))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    clip.pie.ifBlank { stringResource(Res.string.historias_clip_numero, clip.indice + 1) },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(Res.string.historias_caduca, formatearHoraDeMensaje(clip.caducaEn / 1000.0)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val entrega = clip.entrega
                Text(
                    if (entrega != null) stringResource(Res.string.historias_entrega, entrega.first, entrega.second) else stringResource(Res.string.historias_tras_texto),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (clip.reacciones.isNotEmpty() || clip.respuestas > 0) {
                    Text(
                        buildString {
                            append(clip.reacciones.joinToString(" ") { "${it.emoji} ${it.nombre}" })
                            if (clip.respuestas > 0) {
                                if (isNotEmpty()) append(" · ")
                                append(stringResource(Res.string.historias_respuestas, clip.respuestas))
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = alGuardarFuera) { Text(stringResource(Res.string.historias_guardar_fuera)) }
            OutlinedButton(onClick = alQuitar) { Text(stringResource(Res.string.historias_quitar)) }
        }
    }
}

/** «Quien puede verlas» (iPhone): todos los que saben recibirlas menos los que se desmarquen. Local. */
@Composable
internal fun DialogoAudienciaHistorias(servicios: ServiciosEscritorio, contactos: List<ContactUi>, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope()
    val capaces = contactos.filter { it.soportaReels && !it.caducado && !it.esPropio }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.historias_audiencia_titulo)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(Res.string.historias_audiencia_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                if (capaces.isEmpty()) Text(stringResource(Res.string.historias_audiencia_nadie), style = MaterialTheme.typography.bodyMedium)
                for (c in capaces) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = !c.reelsExcluido, onCheckedChange = { marcado ->
                            ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.engine.setReelsExcluido(c.peerId, !marcado) } } }
                        })
                        Avatar(c.name, c.peerId, foto = c.foto, tamano = 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(c.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } },
    )
}

/**
 * El rincon de Ajustes: la tarjeta de Android y los contactos cuyas historias
 * se han ocultado, para volver a verlas. Lo del que publica (solo a
 * verificados y la audiencia) funciona en el iPhone; en el PC sale apagado.
 */
@Composable
internal fun SeccionHistorias(servicios: ServiciosEscritorio) {
    val estado by servicios.engine.state.collectAsState()
    val ambito = rememberCoroutineScope()
    val ocultos = estado.contacts.filter { it.reelsOcultos }
    var soloVerificados by remember { mutableStateOf(runCatching { servicios.engine.reelsSoloVerificados() }.getOrDefault(false)) }
    var audiencia by remember { mutableStateOf(false) }
    var fila by remember { mutableStateOf(runCatching { servicios.engine.reelsFilaVisible() }.getOrDefault(false)) }
    var soloWifi by remember { mutableStateOf(runCatching { servicios.engine.reelsSoloWifi() }.getOrDefault(false)) }
    // La tarjeta «Historias» de `AjustesPrivacidad.kt` (fase 1 de docs/diseno-apariencia.md),
    // con sus mismas filas. Lo que aquí no existe sale apagado y «No disponible»,
    // sin explicar el motivo (regla del usuario, 13-11): en el PC, que no
    // publica, «Publicar solo con Wi-Fi», «solo verificados» y la audiencia.
    // En el iPhone, «solo con Wi-Fi» funciona desde el 14-11 (O1): la red de
    // pago la dice `NWPathMonitor` (`vigilarRedMedida`).
    Tarjeta {
        Text(stringResource(Res.string.historias_ajustes_titulo), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            // El texto de Android (en la común se llama `_telefono`).
            stringResource(Res.string.historias_ajustes_hint_telefono),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        if (grabarVideoDisponible) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.historias_ajustes_verificados), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = soloVerificados, onCheckedChange = { nuevo ->
                    soloVerificados = nuevo
                    ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.engine.setReelsSoloVerificados(nuevo) } } }
                })
            }
        } else {
            InterruptorNoDisponible(stringResource(Res.string.historias_ajustes_verificados))
        }
        if (redMedidaDisponible) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.historias_ajustes_wifi), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = soloWifi, onCheckedChange = { nuevo ->
                    soloWifi = nuevo
                    ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.engine.setReelsSoloWifi(nuevo) } } }
                })
            }
            // El aviso de Android debajo (ui/AjustesPrivacidad.kt).
            Text(
                stringResource(Res.string.historias_ajustes_wifi_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            InterruptorNoDisponible(stringResource(Res.string.historias_ajustes_wifi))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.historias_ajustes_fila), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = fila, onCheckedChange = { nuevo ->
                fila = nuevo
                ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.engine.setReelsFilaVisible(nuevo) } } }
            })
        }
        Spacer(Modifier.height(4.dp))
        if (grabarVideoDisponible) {
            OutlinedButton(onClick = { audiencia = true }) { Text(stringResource(Res.string.historias_ajustes_audiencia)) }
            if (audiencia) DialogoAudienciaHistorias(servicios, estado.contacts) { audiencia = false }
        } else {
            OutlinedButton(onClick = {}, enabled = false) { Text(stringResource(Res.string.historias_ajustes_audiencia)) }
            Pista(stringResource(Res.string.no_disponible))
        }
        // Lo de quien mira: las historias que he ocultado (solo en la común, §9 P4).
        Spacer(Modifier.height(10.dp))
        Text(stringResource(Res.string.historias_ocultas), style = MaterialTheme.typography.labelMedium)
        if (ocultos.isEmpty()) {
            Text(
                stringResource(Res.string.historias_ninguna_oculta),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            for (c in ocultos) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(c.name, c.peerId, foto = c.foto, tamano = 28.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(c.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = {
                        ambito.launch { withContext(Dispatchers.IO) { runCatching { servicios.engine.setReelsOcultos(c.peerId, false) } } }
                    }) { Text(stringResource(Res.string.historias_mostrar)) }
                }
            }
        }
    }
}

/**
 * Los clips provisionales de mis historias en el escritorio y el iPhone
 * (2.24.1, como en Android): «Publicar» los pinta en el acto y la pantalla los
 * fusiona con `misHistorias` hasta que el motor publica la fila con el mismo id.
 */
internal object HistoriasProvisionalesPc {
    val clips = androidx.compose.runtime.mutableStateListOf<ClipUi>()

    fun conLasMias(guardadas: List<ClipUi>): List<ClipUi> = es.secureaudit.privchat.chat.fusionarClips(guardadas, clips.toList())

    fun quitar(id: String) {
        clips.removeAll { it.id == id }
    }
}
