@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.comun.SumideroEnMemoria
import es.secureaudit.p2pmsg.comun.abrirEscritura
import es.secureaudit.privchat.chat.AttachmentUi
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cd_play
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_atras
import es.secureaudit.privchat.escritorio.app.recursos.ic_cerrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_reproducir
import es.secureaudit.privchat.escritorio.app.recursos.image_open_external
import es.secureaudit.privchat.escritorio.app.recursos.msg_save
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible
import es.secureaudit.privchat.escritorio.app.recursos.pres_siguiente
import es.secureaudit.privchat.escritorio.app.recursos.video_playback_failed
import es.secureaudit.privchat.escritorio.app.recursos.video_responder
import es.secureaudit.privchat.escritorio.app.recursos.volver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.privchat.escritorio.enPrivChatLive

/*
 * Los videomensajes, como en Android (Videos, GrabarVideoScreen, BurbujaVideo):
 * hasta un minuto en SD, cortado solo al llegar al tope de 7,5 MB, con el
 * nombre `video-yyyyMMdd-HHmmss.mp4`. En la burbuja, el primer fotograma con
 * un ▶ encima; al tocarlo se abre el visor propio (O55), descifrado a memoria.
 */

/** Los topes de Android: un minuto y 7,5 MB (margen bajo el adjunto de 8 MB). */
internal const val VIDEO_LIMITE_MS = 60_000L
internal const val VIDEO_LIMITE_BYTES = 7_500_000L

internal fun nombreVideo(): String = "video-" + marcaDeTiempoLocal() + ".mp4"

private val EXT_VIDEO = setOf("mp4", "mov", "m4v", "3gp")

/** Si un adjunto se ensena como video dentro de la app (solo donde la plataforma sabe reproducirlo). */
internal fun esVideoEnApp(a: AttachmentUi): Boolean =
    reproducirVideoDisponible && !a.unaVez && !a.enCurso && a.sizeBytes <= LIMITE_EN_APP &&
        a.name.substringAfterLast('.', "").lowercase() in EXT_VIDEO

/** Los bytes descifrados de un adjunto, a memoria; null si no se pueden leer. */
private suspend fun bytesDeAdjunto(servicios: ServiciosEscritorio, id: String): ByteArray? = withContext(Dispatchers.IO) {
    runCatching {
        val s = SumideroEnMemoria()
        servicios.engine.copiarAdjuntoA(id, s)
        s.toByteArray()
    }.getOrNull()
}

/**
 * El video en la burbuja: primer fotograma con ▶. Al tocar:
 * - con reproductor integrado ([reproductorIntegradoDisponible]): [alAbrir],
 *   y quien la pinta (la conversacion, tambien desde la galeria) abre su
 *   [VisorVideos] con TODOS los videos del chat empezando por este, como
 *   `viendoVideo` de ui/ChatScreen.kt (O87);
 * - sin el (PC sin JavaFX), el reproductor del sistema, como antes.
 */
@Composable
internal fun BurbujaVideo(
    servicios: ServiciosEscritorio,
    a: AttachmentUi,
    alAbrir: () -> Unit,
    generico: @Composable () -> Unit,
) {
    val ambito = rememberCoroutineScope()
    var fallo by remember(a.id) { mutableStateOf(false) }
    var abriendo by remember(a.id) { mutableStateOf(false) }
    val fotograma by produceState<Any?>(Unit, a.id) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val s = SumideroEnMemoria()
                servicios.engine.copiarAdjuntoA(a.id, s)
                fotogramaDeVideo(s.toByteArray(), a.name)
            }.getOrNull()
        } ?: false
    }
    if (fallo) {
        Column {
            generico()
            Text(
                stringResource(Res.string.video_playback_failed),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        return
    }
    Box(
        Modifier.width(240.dp).height(180.dp).clip(RoundedCornerShape(12.dp))
            .background(Color.Black)
            .clickable(enabled = !abriendo) {
                if (reproductorIntegradoDisponible) {
                    alAbrir()
                    return@clickable
                }
                abriendo = true
                ambito.launch {
                    val bytes = bytesDeAdjunto(servicios, a.id)
                    abriendo = false
                    if (bytes == null || !reproducirVideo(bytes, a.name)) fallo = true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        (fotograma as? ImageBitmap)?.let {
            Image(bitmap = it, contentDescription = a.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (abriendo) {
            CircularProgressIndicator(Modifier.size(28.dp), color = Color.White)
        } else {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                IconoPc(Res.drawable.ic_reproducir, stringResource(Res.string.cd_play), tamano = 28.dp, color = Color.White)
            }
        }
        if (a.pie.isNotBlank()) {
            Text(
                a.pie,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
            )
        }
    }
}

/**
 * Los videos de la conversacion a pantalla entera, pasando de uno a otro con
 * el dedo, como `VisorVideos` de Android (MediaChat.kt, O55): solo suena la
 * pagina que se ve; al pasar, la anterior se calla y la nueva arranca. Un
 * toque pausa o sigue; al acabar se queda quieto y otro toque vuelve a
 * empezar. Abajo, «Guardar», «Abrir en otra app» ([alAbrirFuera]) y
 * «Responder con video» ([alResponder], solo en los recibidos: [propios]
 * son los enviados). Donde no se graban videomensajes
 * ([grabarVideoDisponible]: un PC) el boton sigue, apagado y con «No
 * disponible» debajo.
 *
 * En el PC el video tapa lo que Compose pinte encima ([reproductorDejaVerEncima]),
 * asi que cabecera, barra de progreso y botones van fuera de su rectangulo, y
 * como el arrastre sobre el video no llega al paginador, con varios videos
 * hay flechas. En el iPhone ocupa la pantalla entera y lo que se toca queda
 * fuera de la barra de estado y de la isla.
 *
 * [alGuardar] null: «Guardar» elige destino con el selector de ficheros y
 * copia el adjunto, como en la conversacion.
 */
@Composable
internal fun VisorVideos(
    servicios: ServiciosEscritorio,
    videos: List<AttachmentUi>,
    inicial: Int,
    alCerrar: () -> Unit,
    propios: Set<String> = emptySet(),
    alAbrirFuera: ((ByteArray, String) -> Unit)? = null,
    alResponder: ((AttachmentUi) -> Unit)? = null,
    alGuardar: ((AttachmentUi) -> Unit)? = null,
) {
    if (videos.isEmpty()) {
        LaunchedEffect(Unit) { alCerrar() }
        return
    }
    val ambito = rememberCoroutineScope()
    val tituloGuardar = stringResource(Res.string.msg_save)
    fun guardar(a: AttachmentUi) {
        alGuardar?.let { return it(a) }
        Ficheros.guardar(tituloGuardar, a.name) { destino ->
            if (destino == null) return@guardar
            ambito.launch {
                withContext(Dispatchers.IO) {
                    runCatching { destino.abrirEscritura().use { servicios.engine.copiarAdjuntoA(a.id, it) } }
                }
                Ficheros.terminar(destino)
            }
        }
    }

    fun abrirFueraDe(a: AttachmentUi) {
        val abrir = alAbrirFuera ?: return
        ambito.launch { bytesDeAdjunto(servicios, a.id)?.let { abrir(it, a.name) } }
    }

    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing)) {
            val paginador = rememberPagerState(initialPage = inicial.coerceIn(0, videos.size - 1)) { videos.size }
            val pagina = paginador.currentPage.coerceIn(0, videos.size - 1)
            val actual = videos[pagina]
            // Arriba: «n / total» y cerrar.
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (videos.size > 1) {
                    Text(
                        "${pagina + 1} / ${videos.size}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = alCerrar) {
                    IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.cerrar), color = Color.White)
                }
            }
            HorizontalPager(
                state = paginador,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                // Sin paginas de mas: un reproductor por video visible y ya.
                beyondViewportPageCount = 0,
                key = { videos[it].id },
            ) { p ->
                PaginaVideo(servicios, videos[p], activa = p == paginador.currentPage)
            }
            if (actual.pie.isNotBlank()) {
                Text(
                    actual.pie,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp, top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val flechas = !enTelefono && videos.size > 1
                if (flechas) {
                    IconButton(enabled = pagina > 0, onClick = { ambito.launch { paginador.animateScrollToPage(pagina - 1) } }) {
                        IconoPc(Res.drawable.ic_atras, stringResource(Res.string.volver), color = Color.White.copy(alpha = if (pagina > 0) 1f else 0.35f))
                    }
                }
                TextButton(onClick = { guardar(actual) }) {
                    Text(stringResource(Res.string.msg_save), color = Color.White)
                }
                if (alAbrirFuera != null && enPrivChatLive) {
                    // PrivChat Live no lleva otros programas (P22): el boton, apagado, y lo dice.
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        TextButton(onClick = {}, enabled = false) {
                            Text(stringResource(Res.string.image_open_external), color = Color.White.copy(alpha = 0.38f))
                        }
                        Text(
                            stringResource(Res.string.no_disponible),
                            color = Color.White.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                } else if (alAbrirFuera != null) {
                    TextButton(onClick = { abrirFueraDe(actual) }) {
                        Text(stringResource(Res.string.image_open_external), color = Color.White)
                    }
                }
                if (alResponder != null && actual.id !in propios) {
                    if (grabarVideoDisponible) {
                        TextButton(onClick = { alResponder(actual) }) {
                            Text(stringResource(Res.string.video_responder), color = Color.White)
                        }
                    } else {
                        // Este equipo no graba videomensajes: el boton, apagado, y lo dice.
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            TextButton(onClick = {}, enabled = false) {
                                Text(stringResource(Res.string.video_responder), color = Color.White.copy(alpha = 0.38f))
                            }
                            Text(
                                stringResource(Res.string.no_disponible),
                                color = Color.White.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                if (flechas) {
                    val hay = pagina + 1 < videos.size
                    IconButton(enabled = hay, onClick = { ambito.launch { paginador.animateScrollToPage(pagina + 1) } }) {
                        IconoPc(
                            Res.drawable.ic_atras,
                            stringResource(Res.string.pres_siguiente),
                            modifier = Modifier.rotate(180f),
                            color = Color.White.copy(alpha = if (hay) 1f else 0.35f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Una pagina del visor de videos (`PaginaVideo` de Android): el reproductor
 * de uno, que arranca solo la primera vez que su pagina se ve; al dejar de
 * verse se pausa y al volver sigue pausado hasta que se toque. Debajo, la
 * barra de progreso con «m:ss / m:ss».
 */
@Composable
private fun PaginaVideo(servicios: ServiciosEscritorio, a: AttachmentUi, activa: Boolean) {
    // Los bytes, a null en cuanto cambia el video (fallo 82 de Android).
    var bytes by remember(a.id) { mutableStateOf<ByteArray?>(null) }
    var fallo by remember(a.id) { mutableStateOf(false) }
    var pausado by remember(a.id) { mutableStateOf(false) }
    var arrancado by remember(a.id) { mutableStateOf(false) }
    var posicionMs by remember(a.id) { mutableLongStateOf(0L) }
    var duracionMs by remember(a.id) { mutableLongStateOf(0L) }
    LaunchedEffect(a.id) {
        val datos = bytesDeAdjunto(servicios, a.id)
        if (datos == null) fallo = true else bytes = datos
    }
    LaunchedEffect(activa) {
        if (activa) arrancado = true else if (arrancado) pausado = true
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val datos = bytes
            if (datos != null && !fallo) {
                ReproductorVideo(
                    bytes = datos,
                    nombre = a.name,
                    activa = activa && !pausado,
                    modifier = Modifier.fillMaxSize(),
                    alAcabar = { pausado = true },
                    alProgreso = { p, d ->
                        posicionMs = p
                        duracionMs = d
                    },
                    alFallar = { fallo = true },
                    alTocar = { pausado = !pausado },
                )
            }
            when {
                fallo -> Text(
                    stringResource(Res.string.video_playback_failed),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
                duracionMs <= 0L -> CircularProgressIndicator(color = Color.White)
            }
        }
        if (duracionMs > 0L && !fallo) {
            Column(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LinearProgressIndicator(
                    progress = { (posicionMs.toFloat() / duracionMs).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(0.85f),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.35f),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${tiempo(posicionMs.toInt())} / ${tiempo(duracionMs.toInt())}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
