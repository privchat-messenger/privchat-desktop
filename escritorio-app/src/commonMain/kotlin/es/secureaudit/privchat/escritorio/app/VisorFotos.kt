@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.comun.SumideroEnMemoria
import es.secureaudit.privchat.chat.AttachmentUi
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.adjunto_guardar
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_cerrar
import es.secureaudit.privchat.escritorio.app.recursos.image_open_external
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible
import es.secureaudit.privchat.escritorio.enPrivChatLive

/*
 * Las fotos dentro de la app, como en Android (MediaChat: MiniaturaImagen y
 * VisorImagenes): la miniatura en la burbuja y el visor a pantalla completa
 * con pase entre fotos, zoom por pellizco y doble toque, y el pie debajo.
 * Todo se descifra del cofre a MEMORIA: nada en claro en disco. «Guardar»
 * queda como salida explicita en el visor, porque ese camino si deja una
 * copia fuera de la proteccion de la app y tiene que ser una decision.
 */

/** Lado mayor de la miniatura de la burbuja y del visor (los de Android). */
private const val LADO_MINIATURA = 512
private const val LADO_VISOR = 2048

/** Por encima de esto no se descifra en la app (Android: LIMITE_EN_APP). */
internal const val LIMITE_EN_APP = 32L * 1024 * 1024

private fun extensionDe(nombre: String) = nombre.substringAfterLast('.', "").lowercase()

/** Si un adjunto se ensena como foto dentro de la app. */
internal fun esFotoEnApp(a: AttachmentUi): Boolean =
    !a.unaVez && !a.enCurso && a.sizeBytes <= LIMITE_EN_APP && extensionDe(a.name) in Imagenes.EXTENSIONES

/** Las miniaturas ya descodificadas, las ultimas cuarenta: volver a una conversacion no las descifra otra vez. */
private object CacheMiniaturas {
    private val mapa = LinkedHashMap<String, ImageBitmap>()
    fun get(id: String): ImageBitmap? = mapa[id]
    fun put(id: String, b: ImageBitmap) {
        mapa.remove(id)
        mapa[id] = b
        while (mapa.size > 40) mapa.remove(mapa.keys.first())
    }
}

private suspend fun descifrar(servicios: ServiciosEscritorio, id: String): ByteArray? = withContext(Dispatchers.IO) {
    runCatching {
        val s = SumideroEnMemoria()
        servicios.engine.copiarAdjuntoA(id, s)
        s.toByteArray()
    }.getOrNull()
}

/** La foto dentro de la burbuja; si no descodifica, se pinta [generico] (el adjunto de siempre). */
@Composable
internal fun MiniaturaFoto(
    servicios: ServiciosEscritorio,
    a: AttachmentUi,
    alVer: () -> Unit,
    generico: @Composable () -> Unit,
    /** Celda de la galeria: cuadrada y recortada, como en Android. */
    compacta: Boolean = false,
    /** §18.4 (O104): lo más ancha que puede ir la foto en la burbuja. */
    anchoMax: Dp = ANCHO_FOTO_TELEFONO,
    /** §18.6 (O107): en una celda de álbum el toque lo lleva la celda (visor, menú, selección). */
    conClic: Boolean = true,
) {
    val clic = if (conClic) Modifier.clickable { alVer() } else Modifier
    // O99: un .gif o .webp puede ser animado (se mira en los bytes; la caché
    // solo guarda fotogramas quietos) y una pegatina va más pequeña y sin recorte.
    val animable = a.name.substringAfterLast('.').lowercase() in setOf("gif", "webp")
    val pegatina = es.secureaudit.p2pmsg.comun.ImagenAnimada.esPegatina(a.name)
    val estado by produceState<Any?>((if (animable) null else CacheMiniaturas.get(a.id)) ?: Unit, a.id) {
        if (value is ImageBitmap) return@produceState
        val bytes = descifrar(servicios, a.id)
        if (bytes != null && animable && es.secureaudit.p2pmsg.comun.ImagenAnimada.esAnimada(bytes)) {
            val fotogramas = withContext(Dispatchers.Default) { fotogramasAnimados(bytes) }
            if (fotogramas != null) {
                value = fotogramas
                return@produceState
            }
        }
        val bitmap = withContext(Dispatchers.Default) {
            bytes?.let { decodificarImagenAcotada(it, LADO_MINIATURA) }
        }
        value = bitmap?.also { CacheMiniaturas.put(a.id, it) } ?: false
    }
    when (val e = estado) {
        is List<*> -> {
            @Suppress("UNCHECKED_CAST")
            val fotogramas = e as List<Pair<ImageBitmap, Int>>
            val reducidas = LocalApariencia.current.animaciones == es.secureaudit.privchat.apariencia.Animaciones.REDUCIDAS
            var actual by remember(a.id) { mutableStateOf(0) }
            LaunchedEffect(a.id, reducidas) {
                if (reducidas) return@LaunchedEffect
                while (true) {
                    kotlinx.coroutines.delay(fotogramas[actual].second.toLong())
                    actual = (actual + 1) % fotogramas.size
                }
            }
            val imagen = fotogramas[actual].first
            val proporcion = imagen.width.toFloat() / imagen.height.toFloat().coerceAtLeast(1f)
            Image(
                bitmap = imagen,
                contentDescription = a.name,
                contentScale = if (compacta) ContentScale.Crop else ContentScale.Fit,
                modifier = (if (compacta) Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)) else tamMiniaturaPc(proporcion, pegatina, anchoMax)).then(clic),
            )
        }
        is ImageBitmap -> if (compacta) {
            Image(
                bitmap = e,
                contentDescription = a.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).then(clic),
            )
        } else {
            val proporcion = e.width.toFloat() / e.height.toFloat().coerceAtLeast(1f)
            Image(
                bitmap = e,
                contentDescription = a.name,
                contentScale = ContentScale.Fit,
                modifier = tamMiniaturaPc(proporcion, pegatina, anchoMax).then(clic),
            )
        }
        false -> generico()
        else -> Box(
            (if (compacta) Modifier.fillMaxSize() else Modifier.size(width = minOf(anchoMax, ANCHO_FOTO_TELEFONO), height = 200.dp)).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) }
    }
}

/** §18.4 (O104, 15-11): el ancho máximo de una foto en el teléfono, como Android. */
internal val ANCHO_FOTO_TELEFONO = 280.dp

/** §18.4: el alto máximo de una foto en la burbuja; más alta, se estrecha (nunca se recorta). */
internal const val ALTO_FOTO_MAX = 440f

/**
 * El tamaño de la imagen en la burbuja (§18.4, O104/O100, 15-11): la foto
 * ENTERA, tan ancha como deje la burbuja ([anchoMax]: 280 dp en el teléfono)
 * y hasta [ALTO_FOTO_MAX] de alto; si fuera más alta, se estrecha. Antes el
 * tope era 240 × 320 dentro de una burbuja de 300, y una foto vertical
 * quedaba pequeña con un hueco al lado. Una pegatina (O99), 160 dp y sin
 * recortar: va sin burbuja, con su transparencia.
 */
internal fun tamMiniaturaPc(proporcion: Float, pegatina: Boolean, anchoMax: Dp = ANCHO_FOTO_TELEFONO): Modifier {
    if (pegatina) {
        val alto = (160f / proporcion).coerceIn(80f, 200f)
        return Modifier.width(minOf(160f, alto * proporcion).dp).height(alto.dp)
    }
    val p = proporcion.coerceAtLeast(0.05f)
    var ancho = anchoMax.value.coerceAtLeast(80f)
    var alto = ancho / p
    if (alto > ALTO_FOTO_MAX) {
        alto = ALTO_FOTO_MAX
        ancho = alto * p
    }
    alto = alto.coerceAtLeast(80f)
    return Modifier.width(ancho.dp).height(alto.dp).clip(RoundedCornerShape(12.dp))
}

/** Todas las fotos de la conversacion a pantalla completa, pasando de una a otra con el dedo. */
@Composable
internal fun VisorFotos(
    servicios: ServiciosEscritorio,
    fotos: List<AttachmentUi>,
    inicial: Int,
    alGuardar: (AttachmentUi) -> Unit,
    alCerrar: () -> Unit,
    /**
     * «Abrir en otra app» (O55/O73), como `onAbrirFuera` de Android: quien
     * llama descifra la foto y la pasa a `abrirFuera(bytes, nombre)`. Null =
     * sin el botón.
     */
    alAbrirFuera: ((AttachmentUi) -> Unit)? = null,
) {
    if (fotos.isEmpty()) return alCerrar()
    // En el iPhone, a pantalla entera de verdad (O55): el negro llega a los
    // bordes y lo que se pulsa queda fuera de la barra de estado y de la isla.
    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).windowInsetsPadding(WindowInsets.safeDrawing)) {
            val paginador = rememberPagerState(initialPage = inicial.coerceIn(0, fotos.size - 1)) { fotos.size }
            HorizontalPager(state = paginador, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { pagina ->
                PaginaFoto(servicios, fotos[pagina])
            }
            val actual = fotos[paginador.currentPage]
            IconButton(onClick = alCerrar, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.cerrar), color = Color.White)
            }
            if (fotos.size > 1) {
                Text(
                    "${paginador.currentPage + 1} / ${fotos.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
                )
            }
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (actual.pie.isNotBlank()) {
                    Text(
                        actual.pie,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { alGuardar(actual) }) { Text(stringResource(Res.string.adjunto_guardar), color = Color.White) }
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
                        TextButton(onClick = { alAbrirFuera(actual) }) { Text(stringResource(Res.string.image_open_external), color = Color.White) }
                    }
                }
            }
        }
    }
}

/** Una pagina del visor: la foto con zoom por pellizco (o rueda y arrastre) y doble toque para volver. */
@Composable
private fun PaginaFoto(servicios: ServiciosEscritorio, a: AttachmentUi) {
    Box(Modifier.fillMaxSize()) {
        val bitmap by produceState<ImageBitmap?>(null, a.id) {
            value = withContext(Dispatchers.Default) { descifrar(servicios, a.id)?.let { decodificarImagenAcotada(it, LADO_VISOR) } }
        }
        val actual = bitmap
        var escala by remember(a.id) { mutableFloatStateOf(1f) }
        var desplazamiento by remember(a.id) { mutableStateOf(Offset.Zero) }
        if (actual != null) {
            Image(
                bitmap = actual,
                contentDescription = a.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 48.dp)
                    .pointerInput(a.id) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val evento = awaitPointerEvent()
                                val zoom = evento.calculateZoom()
                                val arrastre = evento.calculatePan()
                                if (evento.changes.size > 1 || escala > 1f) {
                                    escala = (escala * zoom).coerceIn(1f, 6f)
                                    desplazamiento = if (escala > 1f) desplazamiento + arrastre else Offset.Zero
                                    evento.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } while (evento.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(a.id) {
                        detectTapGestures(onDoubleTap = {
                            escala = if (escala > 1f) 1f else 2.5f
                            desplazamiento = Offset.Zero
                        })
                    }
                    .graphicsLayer {
                        scaleX = escala
                        scaleY = escala
                        translationX = desplazamiento.x
                        translationY = desplazamiento.y
                    },
            )
        } else {
            CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        }
    }
}
