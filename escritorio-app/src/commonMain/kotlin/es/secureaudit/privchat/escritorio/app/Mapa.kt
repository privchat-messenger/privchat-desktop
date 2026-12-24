@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.app.recursos.lugar_google_aviso
import es.secureaudit.privchat.escritorio.app.recursos.lugar_abrir_google
import es.secureaudit.privchat.escritorio.app.recursos.lugar_mundo_ir
import es.secureaudit.privchat.escritorio.app.recursos.lugar_mundo_franja
import es.secureaudit.p2pmsg.mapa.MundoDeSerie
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.mapa.GestorMapas
import es.secureaudit.p2pmsg.mapa.Lugar
import es.secureaudit.p2pmsg.mapa.Lugares
import es.secureaudit.p2pmsg.mapa.Proyeccion
import es.secureaudit.p2pmsg.mapa.Tesela
import es.secureaudit.p2pmsg.mapa.VistaTeselas
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.privchat.escritorio.enPrivChatLive
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible
import es.secureaudit.privchat.escritorio.app.recursos.live_enlace_titulo
import es.secureaudit.privchat.escritorio.app.recursos.live_enlace_qr
import es.secureaudit.privchat.escritorio.app.recursos.live_enlace_largo

/*
 * Un lugar en el mapa, sin permiso de ubicación (docs/diseno-lugar-en-mapa.md).
 *
 * La copia del PC y del iPhone del visor; la de Android está en
 * `app/…/ui/MapaUi.kt`, con la misma forma y los mismos nombres (§4). Sin
 * lógica: qué teselas, de dónde y cuándo lo decide el núcleo. Lo que cambia
 * aquí: la rueda del ratón hace zoom, «Abrir fuera» pasa por [AvisoEnlacePc]
 * (el aviso de enlace que el escritorio no tenía), y «Abrir con otra app de
 * mapas» (O82, decisión propia del 13-11) no es un `geo:` a secas, que
 * Windows y el iPhone no saben abrir: [abrirLugarFuera] usa `geo:` donde hay
 * quien lo abra y si no la app de mapas del sistema (Mapas de Windows, Apple
 * Maps); si no hay ninguna, se ofrece el enlace de OSM con su aviso.
 */

private sealed interface EstadoTesela {
    data object Cargando : EstadoTesela
    class Lista(val imagen: ImageBitmap) : EstadoTesela
    data class Falta(val motivo: GestorMapas.Motivo) : EstadoTesela

    /** Del mundo de serie: la imagen de [desde] (su trozo, ampliado, si es de menos zoom) y por qué no hubo otra. */
    class Mundo(val imagen: ImageBitmap, val desde: Tesela, val motivo: GestorMapas.Motivo) : EstadoTesela
}

/** El motivo de una tesela que no vino de una fuente de verdad (falta o mundo de serie). */
private val EstadoTesela.motivoFalta: GestorMapas.Motivo?
    get() = when (this) {
        is EstadoTesela.Falta -> motivo
        is EstadoTesela.Mundo -> motivo
        else -> null
    }

/**
 * Pinta en la celda de [t] el trozo que le toca de la tesela del mundo
 * [desde] (la misma si es de su zoom, su antepasada si no): se escala la
 * imagen entera y se recorta a la celda (igual que en Android).
 */
private fun DrawScope.pintarMundo(imagen: ImageBitmap, desde: Tesela, t: Tesela, izq: Float, arr: Float, lado: Float) {
    val dz = t.z - desde.z
    val partes = 1 shl dz
    val dst = IntSize(lado.roundToInt() + 1, lado.roundToInt() + 1)
    val dstOff = IntOffset(izq.roundToInt(), arr.roundToInt())
    if (dz <= 8) {
        // Hasta un píxel de la antepasada por celda: el trozo exacto, como el
        // «nivel anterior escalado» de las teselas de verdad. Con un recorte y
        // una escala de la imagen entera, el muestreo bilineal mezclaba el
        // borde de la imagen con lo transparente y salía una línea gris en cada
        // junta (visto en el emulador el 25-10).
        val sub = Proyeccion.TESELA / partes
        val sx = (t.x - desde.x * partes) * sub
        val sy = (t.y - desde.y * partes) * sub
        drawImage(imagen, srcOffset = IntOffset(sx, sy), srcSize = IntSize(sub, sub), dstOffset = dstOff, dstSize = dst)
    } else {
        // Menos de un píxel de la antepasada por celda (z14 o más sobre z5):
        // un solo color, el del píxel que la cubre.
        val px = (((t.x - desde.x * partes).toLong() * Proyeccion.TESELA) / partes).toInt()
        val py = (((t.y - desde.y * partes).toLong() * Proyeccion.TESELA) / partes).toInt()
        drawImage(imagen, srcOffset = IntOffset(px, py), srcSize = IntSize(1, 1), dstOffset = dstOff, dstSize = dst)
    }
}

/** Centro y zoom del visor en píxeles del mundo (= dp). */
class EstadoVisor(lat: Double, lon: Double, z: Int) {
    var z by mutableIntStateOf(z.coerceIn(0, Proyeccion.ZOOM_TESELA_MAX))
        private set
    var cx by mutableStateOf(Proyeccion.aPixel(lat, lon, this.z).first)
        private set
    var cy by mutableStateOf(Proyeccion.aPixel(lat, lon, this.z).second)
        private set
    var escala by mutableStateOf(1f)

    val centro: Pair<Double, Double> get() = Proyeccion.aLatLon(cx, cy, z)

    fun mover(dxDp: Float, dyDp: Float) {
        cx = Proyeccion.envolverX(cx - dxDp / escala, z)
        cy = (cy - dyDp / escala).coerceIn(0.0, Proyeccion.ladoMundo(z))
    }

    fun ponerZoom(nuevo: Int) {
        val n = nuevo.coerceIn(0, Proyeccion.ZOOM_TESELA_MAX)
        if (n == z) return
        var f = 1.0
        repeat(kotlin.math.abs(n - z)) { f *= 2.0 }
        if (n < z) f = 1.0 / f
        cx = Proyeccion.envolverX(cx * f, n)
        cy = (cy * f).coerceIn(0.0, Proyeccion.ladoMundo(n))
        z = n
    }

    fun centrar(lat: Double, lon: Double, zoom: Int) {
        z = zoom.coerceIn(0, Proyeccion.ZOOM_TESELA_MAX)
        val (x, y) = Proyeccion.aPixel(lat, lon, z)
        cx = x
        cy = y
    }

    fun escalar(factor: Float) {
        escala *= factor
        while (escala >= 1.5f && z < Proyeccion.ZOOM_TESELA_MAX) { ponerZoom(z + 1); escala /= 2f }
        while (escala <= 0.67f && z > 0) { ponerZoom(z - 1); escala *= 2f }
        escala = escala.coerceIn(0.5f, 2f)
    }
}

@Composable
fun VisorMapa(
    estado: EstadoVisor,
    gestor: GestorMapas,
    punto: Pair<Double, Double>?,
    descripcion: String,
    modifier: Modifier = Modifier,
    /** Para abrir Ajustes → Mapas desde la franja del mundo de serie. */
    servicios: ServiciosEscritorio? = null,
) {
    val fondo = MaterialTheme.colorScheme.surfaceVariant
    val rejilla = MaterialTheme.colorScheme.outlineVariant
    val marcador = MaterialTheme.colorScheme.primary
    val teselas = remember { mutableStateMapOf<Tesela, EstadoTesela>() }
    val trabajos = remember { HashMap<Tesela, Job>() }
    val memoria = remember { LinkedHashMap<Tesela, ImageBitmap>() }
    val ambito = rememberCoroutineScope()
    var tamano by remember { mutableStateOf(IntSize.Zero) }
    val densidad = androidx.compose.ui.platform.LocalDensity.current.density
    val cambios by gestor.cambios.collectAsState()
    // Las teselas del mundo de serie ya decodificadas, por la que cubre (z0..z5).
    val memoriaMundo = remember { HashMap<Tesela, ImageBitmap>() }
    var ajustesMapas by remember { mutableStateOf(false) }

    val anchoDp = tamano.width / densidad
    val altoDp = tamano.height / densidad
    val necesarias = if (tamano == IntSize.Zero) emptyList() else
        VistaTeselas.conAnillo(estado.cx, estado.cy, estado.z, anchoDp / estado.escala.toDouble(), altoDp / estado.escala.toDouble())

    // Lo que falló (un descriptor que no bajó, un plazo vencido) se vuelve a
    // pedir mientras se esté mirando, cada 30 s; el núcleo no repite un 404 ni
    // un fallo de hace menos de un minuto (GestorMapas.ESPERA_TRAS_FALLO_MS).
    var reintento by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000)
            if (teselas.values.any { val m = it.motivoFalta; m != null && m != GestorMapas.Motivo.FUERA_DEL_IMPORTADO && m != GestorMapas.Motivo.SIN_MAPAS }) reintento++
        }
    }
    LaunchedEffect(necesarias, cambios, reintento) {
        val quiero = necesarias.toSet()
        for ((t, j) in trabajos.entries.toList()) if (t !in quiero) { j.cancel(); trabajos.remove(t); teselas.remove(t) }
        for (t in teselas.keys.toList()) if (t !in quiero) teselas.remove(t)
        for (t in necesarias) {
            if (teselas[t] is EstadoTesela.Lista || trabajos[t]?.isActive == true) continue
            memoria[t]?.let { teselas[t] = EstadoTesela.Lista(it); continue }
            if (teselas[t] == null) teselas[t] = EstadoTesela.Cargando
            trabajos[t] = ambito.launch {
                val r = gestor.tesela(t)
                teselas[t] = when (r) {
                    is GestorMapas.Resultado.Lista -> withContext(Dispatchers.Default) { decodificarImagen(r.bytes) }
                        ?.also { img ->
                            memoria[t] = img
                            // 64 imágenes en memoria (§12): fuera la más vieja.
                            while (memoria.size > 64) memoria.remove(memoria.keys.first())
                        }?.let { EstadoTesela.Lista(it) } ?: EstadoTesela.Falta(GestorMapas.Motivo.NO_DISPONIBLE)
                    is GestorMapas.Resultado.Falta -> EstadoTesela.Falta(r.motivo)
                    is GestorMapas.Resultado.Mundo -> (memoriaMundo[r.desde] ?: withContext(Dispatchers.Default) { decodificarImagen(r.bytes) }?.also { memoriaMundo[r.desde] = it })
                        ?.let { EstadoTesela.Mundo(it, r.desde, r.motivo) } ?: EstadoTesela.Falta(r.motivo)
                }
                trabajos.remove(t)
            }
        }
    }
    DisposableEffect(Unit) { onDispose { trabajos.values.forEach { it.cancel() } } }

    // «Fuera del mapa importado» (§9.2): lo que el paquete no tiene, dicho, no una pantalla rota.
    val fuera = teselas.values.any { it.motivoFalta == GestorMapas.Motivo.FUERA_DEL_IMPORTADO }
    // Por encima del mundo de serie y sin mapas propios: decirlo, con el camino (decisión del 25-10).
    val soloMundo = gestor.mundo?.let { estado.z > it.maxZoom } == true && !gestor.hayMapas()
    Box(modifier) {
    Canvas(
        Modifier.fillMaxSize()
            // Sin recorte, la rejilla y las teselas del anillo se pintaban encima de la barra y del pie.
            .clipToBounds()
            .background(fondo)
            .semantics { contentDescription = descripcion }
            .pointerInput(estado) {
                detectTransformGestures { _, pan, zoom, _ ->
                    estado.mover(pan.x / densidad, pan.y / densidad)
                    if (zoom != 1f) estado.escalar(zoom)
                }
            }
            .pointerInput(estado) {
                detectTapGestures(onDoubleTap = { estado.ponerZoom(estado.z + 1) })
            }
            // La rueda del ratón: un nivel por golpe.
            .pointerInput(estado) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.type == PointerEventType.Scroll) {
                            val d = e.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (d < 0f) estado.ponerZoom(estado.z + 1) else if (d > 0f) estado.ponerZoom(estado.z - 1)
                            e.changes.forEach { it.consume() }
                        }
                    }
                }
            },
    ) {
        tamano = IntSize(size.width.toInt(), size.height.toInt())
        val lado = Proyeccion.TESELA * densidad * estado.escala
        val n = 1 shl estado.z
        val mundo = n * Proyeccion.TESELA.toDouble()
        for (t in necesarias) {
            var dx = t.x * Proyeccion.TESELA - estado.cx
            if (dx > mundo / 2) dx -= mundo
            if (dx < -mundo / 2) dx += mundo
            val izq = (size.width / 2 + dx * densidad * estado.escala).toFloat()
            val arr = (size.height / 2 + (t.y * Proyeccion.TESELA - estado.cy) * densidad * estado.escala).toFloat()
            val e = teselas[t]
            if (e is EstadoTesela.Lista) {
                drawImage(e.imagen, dstOffset = IntOffset(izq.roundToInt(), arr.roundToInt()), dstSize = IntSize(lado.roundToInt() + 1, lado.roundToInt() + 1))
            } else if (e is EstadoTesela.Mundo) {
                pintarMundo(e.imagen, e.desde, t, izq, arr, lado.toFloat())
            } else {
                val padre = if (t.z > 0) memoria[Tesela(t.z - 1, t.x / 2, t.y / 2)] else null
                if (padre != null) {
                    drawImage(padre, srcOffset = IntOffset((t.x % 2) * 128, (t.y % 2) * 128), srcSize = IntSize(128, 128),
                        dstOffset = IntOffset(izq.roundToInt(), arr.roundToInt()), dstSize = IntSize(lado.roundToInt() + 1, lado.roundToInt() + 1))
                } else {
                    celdaVacia(izq, arr, lado, rejilla, e)
                }
            }
        }
        val (mx, my) = if (punto == null) size.width / 2 to size.height / 2 else {
            val (px, py) = Proyeccion.aPixel(punto.first, punto.second, estado.z)
            var dx = px - estado.cx
            if (dx > mundo / 2) dx -= mundo
            if (dx < -mundo / 2) dx += mundo
            (size.width / 2 + dx * densidad * estado.escala).toFloat() to (size.height / 2 + (py - estado.cy) * densidad * estado.escala).toFloat()
        }
        pintarMarcador(Offset(mx, my), marcador, densidad)
    }
    if (soloMundo) Column(
        Modifier.align(Alignment.TopCenter).fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)).padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(stringResource(Res.string.lugar_mundo_franja), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { ajustesMapas = true }) { Text(stringResource(Res.string.lugar_mundo_ir)) }
    } else if (fuera) Text(
        stringResource(Res.string.lugar_fuera_del_mapa),
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.align(Alignment.TopCenter).padding(8.dp)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)).padding(horizontal = 8.dp, vertical = 4.dp),
    )
    }
    if (ajustesMapas) servicios?.let { DialogoMapas(it) { ajustesMapas = false } }
}

private fun DrawScope.celdaVacia(izq: Float, arr: Float, lado: Float, rejilla: Color, e: EstadoTesela?) {
    drawRect(rejilla.copy(alpha = 0.35f), topLeft = Offset(izq, arr), size = Size(lado, lado), style = Stroke(1f))
    if (e == null || e is EstadoTesela.Cargando) drawCircle(rejilla, radius = lado / 40, center = Offset(izq + lado / 2, arr + lado / 2))
}

private fun DrawScope.pintarMarcador(punta: Offset, color: Color, d: Float) {
    val r = 11f * d
    val c = Offset(punta.x, punta.y - r * 2.1f)
    val camino = androidx.compose.ui.graphics.Path().apply {
        moveTo(punta.x, punta.y)
        cubicTo(punta.x - r * 1.05f, c.y + r * 0.9f, c.x - r, c.y + r * 0.2f, c.x - r, c.y)
        arcTo(androidx.compose.ui.geometry.Rect(c.x - r, c.y - r, c.x + r, c.y + r), 180f, 180f, false)
        cubicTo(c.x + r, c.y + r * 0.2f, punta.x + r * 1.05f, c.y + r * 0.9f, punta.x, punta.y)
        close()
    }
    drawPath(camino, Color.White.copy(alpha = 0.9f), style = Stroke(3f * d))
    drawPath(camino, color)
    drawCircle(Color.White, radius = r * 0.38f, center = c)
}

private fun coordenadas(lat: Double, lon: Double, z: Int): String {
    val d = Proyeccion.decimales(z)
    return "${Proyeccion.formatear(lat, d)}, ${Proyeccion.formatear(lon, d)}"
}

fun tamanoLegible(b: Long): String = when {
    b < 1024 -> "$b B"
    b < 1024 * 1024 -> "${b / 1024} KB"
    else -> "${Proyeccion.formatear(b / (1024.0 * 1024.0), 1).replace('.', ',')} MB"
}

@Composable
private fun BotonesZoom(estado: EstadoVisor, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val mas = stringResource(Res.string.cd_lugar_acercar)
        val menos = stringResource(Res.string.cd_lugar_alejar)
        FilledTonalButton(onClick = { estado.ponerZoom(estado.z + 1) }, modifier = Modifier.semantics { contentDescription = mas }) { Text("+") }
        FilledTonalButton(onClick = { estado.ponerZoom(estado.z - 1) }, modifier = Modifier.semantics { contentDescription = menos }) { Text("−") }
    }
}

@Composable
private fun PieMapa(gestor: GestorMapas, base: Long, modifier: Modifier = Modifier) {
    val bytes by gestor.bytesPorTor.collectAsState()
    val atrib = remember(gestor.cambios.value) { gestor.atribucion() }
    Row(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)).padding(horizontal = 8.dp, vertical = 2.dp)) {
        val texto = when {
            !gestor.hayMapas() && gestor.mundo != null -> MundoDeSerie.ATRIBUCION
            gestor.mundo != null -> (atrib ?: stringResource(Res.string.lugar_atribucion_osm)) + " · " + MundoDeSerie.ATRIBUCION
            else -> atrib ?: stringResource(Res.string.lugar_atribucion_osm)
        }
        Text(texto, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (gestor.enLineaActivo()) Text(stringResource(Res.string.lugar_bytes_sesion, tamanoLegible(bytes - base)), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun FranjaSinTor(servicios: ServiciosEscritorio) {
    val tor by servicios.tor.status.collectAsState()
    if (servicios.mapas.enLineaActivo() && tor !is TorStatus.Online) {
        Text(
            stringResource(Res.string.lugar_sin_tor),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer).padding(8.dp),
        )
    }
}

// ---------------- El aviso de enlace (§5.4: el escritorio no lo tenía) ----------------

/** El lado del QR de un enlace en PrivChat Live: cabe con su texto en una pantalla de 768 de alto. */
private val QR_ENLACE_LADO = 260.dp

/**
 * Hasta cuántos caracteres de dirección se pinta el QR. Medido el 22-12-2026
 * leyendo la captura del cuadro a tamaño real con un lector: hasta 300 se lee
 * siempre (unos 4 píxeles por módulo); a 350 y 450 ya falla sin ampliar. Más
 * largo, solo «Copiar».
 */
internal const val QR_ENLACE_TOPE = 300

/**
 * El texto que se le da al pintor del QR para un enlace, o null si es
 * demasiado largo. El pintor declara Latin-1 (está pensado para la invitación
 * binaria) y un teléfono leería mal «ñ» o «中»: lo que no es ASCII va en su
 * forma `%XX` (UTF-8), que es la misma dirección y no depende de cómo
 * interprete los bytes el lector. Una dirección ASCII no cambia.
 */
internal fun enlaceParaQr(url: String): String? {
    val sb = StringBuilder()
    for (b in url.encodeToByteArray()) {
        val v = b.toInt() and 0xFF
        if (v in 0x21..0x7E) sb.append(v.toChar())
        else sb.append('%').append("0123456789ABCDEF"[v shr 4]).append("0123456789ABCDEF"[v and 15])
    }
    return sb.toString().takeIf { it.isNotEmpty() && it.length <= QR_ENLACE_TOPE }
}

/**
 * La advertencia antes de abrir un enlace fuera de PrivChat, calcada de
 * `AvisoEnlaceDialog` de Android: la URL entera en monoespaciada, que abrir
 * enseña la IP salvo con Tor Browser, abrir o copiar.
 *
 * En PrivChat Live ([enLive]) no hay navegador ni lo habrá (diseño del live,
 * L51 y §14): en vez de «Abrir», la dirección sale como código QR para
 * abrirla con el teléfono. Así un enlace sigue sin poder hacer nada dentro
 * del Live.
 */
@Composable
fun AvisoEnlacePc(url: String, aviso: String? = null, enLive: Boolean = enPrivChatLive, alCerrar: () -> Unit) {
    val portapapeles = LocalClipboardManager.current
    if (enLive) {
        val paraQr = remember(url) { enlaceParaQr(url) }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = alCerrar,
            title = { Text(stringResource(Res.string.live_enlace_titulo)) },
            text = {
                Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    Text(url, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    if (aviso != null) {
                        Text(aviso, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                    }
                    if (paraQr != null) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CodigoQr(paraQr, lado = QR_ENLACE_LADO) }
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(Res.string.live_enlace_qr), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(stringResource(Res.string.live_enlace_largo), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { portapapeles.setText(AnnotatedString(url)); alCerrar() }) { Text(stringResource(Res.string.link_dialog_copy)) }
            },
            dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
        )
        return
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.link_dialog_title)) },
        text = {
            Column {
                Text(url, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                Text(aviso ?: stringResource(Res.string.link_dialog_warning), style = if (aviso != null) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(Res.string.link_dialog_ip_notice), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = { alCerrar(); abrirEnlace(url) }) { Text(stringResource(Res.string.link_dialog_open)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { portapapeles.setText(AnnotatedString(url)); alCerrar() }) { Text(stringResource(Res.string.link_dialog_copy)) }
                TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) }
            }
        },
    )
}

// ---------------- Ver un lugar (§5.3, §9.2) ----------------

@Composable
fun VerLugarPantalla(servicios: ServiciosEscritorio, lugar: Lugar, alCerrar: () -> Unit) {
    val g = servicios.mapas
    val portapapeles = LocalClipboardManager.current
    val estado = remember(lugar) { EstadoVisor(lugar.lat, lugar.lon, lugar.zoomOPorDefecto) }
    val base = remember { g.bytesPorTor.value }
    var menu by remember { mutableStateOf(false) }
    var fuera by remember { mutableStateOf(false) }
    var otraApp by remember { mutableStateOf(false) }
    var google by remember { mutableStateOf(false) }
    // El `Toast` de Android («Coordenadas copiadas»): el menú se cierra al copiar.
    var copiado by remember { mutableStateOf(false) }
    LaunchedEffect(copiado) {
        if (copiado) {
            kotlinx.coroutines.delay(2_000)
            copiado = false
        }
    }
    val titulo = lugar.etiqueta ?: stringResource(Res.string.lugar_tarjeta_sin_etiqueta)
    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = alCerrar) { IconoPc(Res.drawable.ic_atras, stringResource(Res.string.cd_lugar_cerrar)) }
                    Text(titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box {
                        TextButton(onClick = { menu = true }) { IconoOpciones(stringResource(Res.string.lugar_mas)) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(stringResource(Res.string.lugar_copiar)) }, onClick = {
                                menu = false
                                portapapeles.setText(AnnotatedString(Lugares.geoUri(lugar)))
                                copiado = true
                            })
                            DropdownMenuItem(text = { Text(stringResource(Res.string.lugar_abrir_fuera)) }, onClick = { menu = false; fuera = true })
                            DropdownMenuItem(text = { Text(stringResource(Res.string.lugar_abrir_otra_app)) }, onClick = { menu = false; otraApp = true })
                            DropdownMenuItem(text = { Text(stringResource(Res.string.lugar_abrir_google)) }, onClick = { menu = false; google = true })
                        }
                    }
                }
                FranjaSinTor(servicios)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    VisorMapa(estado, g, punto = lugar.lat to lugar.lon, descripcion = "$titulo: ${lugar.textoLat}, ${lugar.textoLon}", modifier = Modifier.fillMaxSize(), servicios = servicios)
                    BotonesZoom(estado, Modifier.align(Alignment.CenterEnd).padding(12.dp))
                    PieMapa(g, base, Modifier.align(Alignment.BottomStart))
                    if (copiado) AvisoCopiado(Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp))
                }
                Text(
                    "${lugar.textoLat}, ${lugar.textoLon} · z${estado.z}" + (lugar.incertidumbreM?.let { " · " + stringResource(Res.string.lugar_incertidumbre, it) } ?: ""),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                )
            }
        }
    }
    if (fuera) AvisoEnlacePc(Lugares.enlaceOsm(lugar)) { fuera = false }
    if (otraApp) OtraAppPc(lugar) { otraApp = false }
    if (google) AvisoGooglePc(lugar) { google = false }
}

/** «Coordenadas copiadas», breve y abajo, como el `Toast` de Android. */
@Composable
private fun AvisoCopiado(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    ) {
        Text(
            stringResource(Res.string.lugar_copiado),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

/**
 * «Abrir en Google Maps» (decisión propia del 25-10-2026): por el aviso de
 * enlace del PC con su texto propio; nunca solo ni al recibir.
 */
@Composable
fun AvisoGooglePc(lugar: Lugar, alCerrar: () -> Unit) {
    AvisoEnlacePc(Lugares.enlaceGoogle(lugar), aviso = stringResource(Res.string.lugar_google_aviso), alCerrar = alCerrar)
}

/**
 * «Abrir con otra app de mapas» (O82), calcado de `OtraAppDialog` de Android:
 * el `geo:` en monoespaciada y el mismo aviso —esa app no es PrivChat ni va
 * por Tor, y verá el lugar— antes de abrir nada. [abrirLugarFuera] va fuera
 * del hilo que pinta (en el PC mira el registro o pregunta al sistema); si no
 * hay app que lo abra, en vez del diálogo de la Tienda se ofrece el enlace de
 * OSM con el aviso de enlace de siempre.
 */
@Composable
fun OtraAppPc(lugar: Lugar, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope()
    var abriendo by remember(lugar) { mutableStateOf(false) }
    var sinApp by remember(lugar) { mutableStateOf(false) }
    // PrivChat Live no lleva otra app de mapas ni navegador (P22): el enlace del mapa, como QR (L51).
    if (sinApp || enPrivChatLive) {
        AvisoEnlacePc(Lugares.enlaceOsm(lugar), alCerrar = alCerrar)
        return
    }
    val geo = Lugares.geoUri(lugar)
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.lugar_abrir_otra_app)) },
        text = {
            Column {
                Text(geo, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(Res.string.link_dialog_warning), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(Res.string.link_dialog_ip_notice), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(enabled = !abriendo, onClick = {
                abriendo = true
                ambito.launch {
                    val abierto = withContext(Dispatchers.IO) { abrirLugarFuera(lugar.lat, lugar.lon, lugar.etiqueta) }
                    abriendo = false
                    if (abierto) alCerrar() else sinApp = true
                }
            }) { Text(stringResource(Res.string.link_dialog_open)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
fun SinMapasDialog(servicios: ServiciosEscritorio, lugar: Lugar, alCerrar: () -> Unit) {
    val portapapeles = LocalClipboardManager.current
    var fuera by remember { mutableStateOf(false) }
    var otraApp by remember { mutableStateOf(false) }
    var ajustes by remember { mutableStateOf(false) }
    var google by remember { mutableStateOf(false) }
    var copiado by remember { mutableStateOf(false) }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(lugar.etiqueta ?: stringResource(Res.string.lugar_tarjeta_sin_etiqueta)) },
        text = {
            Column {
                Text("${lugar.textoLat}, ${lugar.textoLon}", fontFamily = FontFamily.Monospace)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(Res.string.lugar_sin_mapas_titulo), fontWeight = FontWeight.SemiBold)
                Text(stringResource(Res.string.lugar_sin_mapas_texto), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { fuera = true }) { Text(stringResource(Res.string.lugar_abrir_fuera)) }
                TextButton(onClick = { otraApp = true }) { Text(stringResource(Res.string.lugar_abrir_otra_app)) }
                TextButton(onClick = { google = true }) { Text(stringResource(Res.string.lugar_abrir_google)) }
                // El aviso de Android (`Toast`) dicho en el propio botón: el diálogo sigue abierto.
                TextButton(onClick = { portapapeles.setText(AnnotatedString(Lugares.geoUri(lugar))); copiado = true }) {
                    Text(stringResource(if (copiado) Res.string.lugar_copiado else Res.string.lugar_copiar))
                }
            }
        },
        confirmButton = { TextButton(onClick = { ajustes = true }) { Text(stringResource(Res.string.lugar_anadir_mapas)) } },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
    if (fuera) AvisoEnlacePc(Lugares.enlaceOsm(lugar)) { fuera = false }
    if (otraApp) OtraAppPc(lugar) { otraApp = false }
    if (google) AvisoGooglePc(lugar) { google = false }
    if (ajustes) DialogoMapas(servicios) { ajustes = false; alCerrar() }
}

@Composable
fun VerOSinMapas(servicios: ServiciosEscritorio, lugar: Lugar, alCerrar: () -> Unit) {
    val hay = remember(lugar) { runCatching { servicios.mapas.hayAlgoQueVer() }.getOrDefault(false) }
    if (hay) VerLugarPantalla(servicios, lugar, alCerrar) else SinMapasDialog(servicios, lugar, alCerrar)
}

/** La tarjeta de un mensaje que es solo un lugar (§5.2): sin miniatura, nunca. */
@Composable
fun TarjetaLugar(servicios: ServiciosEscritorio, lugar: Lugar) {
    var ver by remember { mutableStateOf(false) }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoPc(Res.drawable.ic_lugar, "", color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(lugar.etiqueta ?: stringResource(Res.string.lugar_tarjeta_sin_etiqueta), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(
            "${lugar.textoLat}, ${lugar.textoLon}" + (lugar.incertidumbreM?.let { "  ± $it m" } ?: ""),
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 28.dp, top = 2.dp),
        )
        Spacer(Modifier.height(6.dp))
        FilledTonalButton(onClick = { ver = true }, modifier = Modifier.padding(start = 20.dp)) { Text(stringResource(Res.string.lugar_ver_en_mapa)) }
    }
    if (ver) VerOSinMapas(servicios, lugar) { ver = false }
}

/**
 * El menú de un lugar tocado en un texto, como el de `AvisoEnlaceOLugar`
 * (ui/MapaUi.kt): ver en el mapa, copiar, abrir fuera, con otra app o en
 * Google Maps, cada uno con su aviso.
 */
@Composable
fun MenuLugarPc(servicios: ServiciosEscritorio, l: Lugar, alCerrar: () -> Unit) {
    var accion by remember(l) { mutableStateOf(0) }
    val portapapeles = LocalClipboardManager.current
    when (accion) {
        1 -> VerOSinMapas(servicios, l, alCerrar)
        2 -> AvisoEnlacePc(Lugares.enlaceOsm(l), alCerrar = alCerrar)
        3 -> OtraAppPc(l, alCerrar)
        4 -> AvisoGooglePc(l, alCerrar)
        else -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = alCerrar,
            title = { Text(l.etiqueta ?: stringResource(Res.string.lugar_tarjeta_sin_etiqueta)) },
            text = {
                Column {
                    Text("${l.textoLat}, ${l.textoLon}", fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { accion = 1 }) { Text(stringResource(Res.string.lugar_ver_en_mapa)) }
                    TextButton(onClick = { portapapeles.setText(AnnotatedString(Lugares.geoUri(l))); alCerrar() }) { Text(stringResource(Res.string.lugar_copiar)) }
                    TextButton(onClick = { accion = 2 }) { Text(stringResource(Res.string.lugar_abrir_fuera)) }
                    TextButton(onClick = { accion = 3 }) { Text(stringResource(Res.string.lugar_abrir_otra_app)) }
                    TextButton(onClick = { accion = 4 }) { Text(stringResource(Res.string.lugar_abrir_google)) }
                }
            },
            confirmButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

/**
 * Un enlace tocado en un mensaje (O14), como `AvisoEnlaceOLugar` de Android:
 * si el enlace entero es un lugar (`geo:` o un enlace de OSM), su menú; si
 * no, la advertencia de siempre antes de abrir nada fuera.
 */
@Composable
fun AvisoEnlaceOLugarPc(servicios: ServiciosEscritorio, url: String, alCerrar: () -> Unit) {
    val lugar = remember(url) { Lugares.detectar(url).singleOrNull()?.takeIf { it.inicio == 0 && it.fin == url.length }?.lugar }
    if (lugar == null) AvisoEnlacePc(url, alCerrar = alCerrar) else MenuLugarPc(servicios, lugar, alCerrar)
}

/** El lugar de un cuerpo que es solo un lugar, o null. */
fun lugarDe(body: String): Lugar? = if (body.contains("geo:", ignoreCase = true)) Lugares.soloLugar(body) else null

// ---------------- Mandar (§6, §9.3) ----------------

@Composable
fun SelectorLugarPantalla(servicios: ServiciosEscritorio, alEnviar: (String) -> Unit, alCerrar: () -> Unit) {
    val g = servicios.mapas
    val inicial = remember { g.ultimoCentro() ?: g.centroDeImportados() ?: Triple(20.0, 0.0, Proyeccion.ZOOM_LUGAR_MIN) }
    val estado = remember { EstadoVisor(inicial.first, inicial.second, inicial.third.coerceAtLeast(Proyeccion.ZOOM_LUGAR_MIN)) }
    var etiqueta by remember { mutableStateOf("") }
    var notaCerrada by remember { mutableStateOf(g.notaSinGpsCerrada) }
    val hayMapas = remember { g.hayMapas() }
    val base = remember { g.bytesPorTor.value }
    LaunchedEffect(estado.z) { if (estado.z < Proyeccion.ZOOM_LUGAR_MIN) estado.ponerZoom(Proyeccion.ZOOM_LUGAR_MIN) }
    val (lat, lon) = estado.centro
    val z = estado.z.coerceIn(Proyeccion.ZOOM_LUGAR_MIN, Proyeccion.ZOOM_LUGAR_MAX)
    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = alCerrar) { IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.cd_lugar_cerrar)) }
                    Text(stringResource(Res.string.lugar_adjuntar), style = MaterialTheme.typography.titleMedium)
                }
                OutlinedTextField(
                    value = etiqueta,
                    onValueChange = { nuevo ->
                        val pegado = Lugares.detectar(nuevo).firstOrNull()?.lugar ?: coordenadasSueltas(nuevo)
                        // Solo lo PEGADO (llega de golpe): tecleando a mano, «40.4,-3» ya se
                        // reconocía a medias, centraba y vaciaba el campo, y el resto
                        // de lo tecleado acababa de etiqueta (visto en el emulador, 25-10).
                        val deGolpe = nuevo.length - etiqueta.length >= 3
                        if (deGolpe && pegado != null && pegado.etiqueta == null && nuevo.trim().length > 6) {
                            estado.centrar(pegado.lat, pegado.lon, pegado.zoom ?: maxOf(estado.z, 15))
                            etiqueta = ""
                        } else {
                            etiqueta = nuevo.replace('\n', ' ').take(Lugares.ETIQUETA_MAX)
                        }
                    },
                    label = { Text(stringResource(Res.string.lugar_etiqueta)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                )
                FranjaSinTor(servicios)
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)) {
                    VisorMapa(estado, g, punto = null, descripcion = coordenadas(lat, lon, z), modifier = Modifier.fillMaxSize(), servicios = servicios)
                    BotonesZoom(estado, Modifier.align(Alignment.CenterEnd).padding(12.dp))
                    PieMapa(g, base, Modifier.align(Alignment.BottomStart))
                    if (!hayMapas) Text(
                        stringResource(Res.string.lugar_sin_mapas_texto),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.align(Alignment.TopCenter).padding(12.dp).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)).padding(8.dp),
                    )
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        "${coordenadas(lat, lon, z)} · ${stringResource(Res.string.lugar_zoom_escala, z, Proyeccion.escalaTexto(lat, z))}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (!notaCerrada) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(Res.string.lugar_nota_sin_gps), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = { notaCerrada = true; g.notaSinGpsCerrada = true }) { Text(stringResource(Res.string.close)) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(onClick = {
                            g.guardarUltimoCentro(lat, lon, z)
                            alEnviar(Lugares.componer(lat, lon, z, etiqueta))
                        }) { Text(stringResource(Res.string.lugar_enviar)) }
                    }
                }
            }
        }
    }
}

private fun coordenadasSueltas(s: String): Lugar? {
    val p = s.trim().split(',', ';', ' ').filter { it.isNotBlank() }
    if (p.size != 2) return null
    val la = p[0].trim().toDoubleOrNull() ?: return null
    val lo = p[1].trim().toDoubleOrNull() ?: return null
    if (la !in -90.0..90.0 || lo !in -180.0..180.0 || !la.isFinite() || !lo.isFinite()) return null
    return Lugar(la, lo, null, null, null, p[0].trim(), p[1].trim())
}
