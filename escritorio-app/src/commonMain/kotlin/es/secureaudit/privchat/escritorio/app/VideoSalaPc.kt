package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.Cerrojo
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.p2pmsg.comun.bloqueado
import es.secureaudit.privchat.llamada.EncuadreVideo
import es.secureaudit.privchat.llamada.FuentePantalla
import es.secureaudit.privchat.llamada.GestorSala
import es.secureaudit.privchat.llamada.MediosVideoSala
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ic_video_tachado
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.produceState
import androidx.compose.animation.core.animateFloatAsState

/**
 * Cámara y pantallas de una sala en el PC y en el iPhone
 * (docs/diseno-llamadas-grupo-y-directos.md §7).
 *
 * No hay códec nuevo: cada pieza es un [VideoPc] de los de las videollamadas
 * 1:1, tal cual. Uno hace de **cámara** (se usa su mitad de salida y su imagen
 * propia) y hay **uno por persona** con la cámara encendida, del que solo se
 * usa la mitad de entrada: su descodificador H.264 y su imagen. Así el vídeo
 * de una sala es, fotograma a fotograma, el de una 1:1, y `MediosVideoJvm` /
 * `MediosVideoIos` no se tocan.
 *
 * **«Cámara no disponible»** (§7.1): si ya hay [maxPantallas] descodificadores
 * abiertos, o si el de alguien no da ninguna imagen [SIN_IMAGEN_MS] después de
 * su primer fotograma clave, [pintar] devuelve false; el gestor lo dice en su
 * tesela y la llamada sigue.
 */
class MediosVideoSalaPc(
    private val fabrica: () -> VideoPc,
    private val maxPantallas: Int = GestorSala.MAX_CAMARAS,
    /** Compartir mi pantalla (bloque 6): donde se puede (Windows y Linux con X11). */
    private val fabricaPantalla: (() -> EmisorPantallaPc)? = PantallaCompartidaPc.emisor,
) : MediosVideoSala {
    private companion object {
        /** Lo que se espera a la primera imagen de alguien desde su primer fotograma clave. */
        const val SIN_IMAGEN_MS = 5_000L
    }

    private class Pantalla(val video: VideoPc) {
        var primerClaveMs = 0L
    }

    private val cerrojo = Cerrojo()
    private var camara: VideoPc? = null
    private val pantallas = HashMap<String, Pantalla>()
    private var parado = false

    /** Mi pantalla compartida, mientras dura (bloque 6). */
    private var miPantalla: EmisorPantallaPc? = null

    /** Las pantallas compartidas de los demás (opción B: su segundo flujo), cada una con su descodificador. */
    private val compartidas = HashMap<String, Pantalla>()

    /** Lo que llega a medias de cada pantalla compartida (F-B): bytes del fotograma en curso. */
    private val cargas = HashMap<String, MutableStateFlow<Int>>()

    /** Lo que llega a medias de la pantalla de [peerId], para «Actualizando…». */
    fun cargandoDe(peerId: String): StateFlow<Int> = bloqueado(cerrojo) { cargas.getOrPut(peerId) { MutableStateFlow(0) } }

    override fun cargandoPantalla(peerId: String, bytes: Int) {
        bloqueado(cerrojo) { cargas.getOrPut(peerId) { MutableStateFlow(0) } }.value = bytes
    }

    /** Si mi pantalla compartida se cae sola: la sala deja de compartirla y lo dice (no si la paró la persona desde el sistema). */
    var alPantallaCaida: ((porLaPersona: Boolean) -> Unit)? = null

    /** Si este aparato puede compartir su pantalla. */
    val puedeCompartirPantalla: Boolean get() = fabricaPantalla != null

    /** Lo que mando de mi pantalla, en pequeño (solo aquí), mientras la comparto. */
    fun miPantallaVista(): StateFlow<ImageBitmap?>? = bloqueado(cerrojo) { miPantalla }?.vista

    /** Por mil de mi pantalla compartida que tapan ahora las ventanas de PrivChat (llega en negro). */
    fun miPantallaTapada(): StateFlow<Int>? = bloqueado(cerrojo) { miPantalla }?.tapadoPorMil

    /** Compartiendo una ventana (F-D): si está en pausa (minimizada o cerrada). */
    fun miPantallaPausada(): StateFlow<Boolean>? = bloqueado(cerrojo) { miPantalla }?.pausada

    /** La pantalla compartida de [peerId], si ha llegado algo de ella. */
    fun dePantalla(peerId: String): StateFlow<ImageBitmap?>? = bloqueado(cerrojo) { compartidas[peerId] }?.video?.remota

    private val _version = MutableStateFlow(0)

    /** Cambia cada vez que aparece o desaparece una pantalla o la cámara: la interfaz vuelve a preguntar. */
    val version: StateFlow<Int> = _version

    /** Mi imagen, mientras la cámara está encendida. */
    fun propia(): StateFlow<ImageBitmap?>? = bloqueado(cerrojo) { camara }?.propia

    /** La imagen de [peerId], si ha llegado algo suyo. */
    fun de(peerId: String): StateFlow<ImageBitmap?>? = bloqueado(cerrojo) { pantallas[peerId] }?.video?.remota

    /** Si hay delantera y trasera que alternar (el iPhone). */
    val puedeCambiarCamara: Boolean get() = bloqueado(cerrojo) { camara }?.puedeCambiarCamara == true

    fun cambiarCamara() {
        bloqueado(cerrojo) { camara }?.cambiarCamara()
    }

    override fun empezarCamara(alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
        val c = bloqueado(cerrojo) {
            check(!parado) { "medios de vídeo parados" }
            camara ?: fabrica().also { camara = it }
        }
        // Lanza si no hay webcam, codificador o permiso: el gestor deja la cámara apagada y lo dice.
        c.empezarCamara(alFotograma)
        _version.value++
    }

    override fun pedirClave() {
        bloqueado(cerrojo) { camara }?.pedirClave()
    }

    override fun pedirClavePantalla() {
        bloqueado(cerrojo) { miPantalla }?.pedirClave()
    }

    override fun empezarPantalla(fuente: FuentePantalla, listo: () -> Boolean, alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
        val f = fabricaPantalla ?: throw UnsupportedOperationException("este aparato no comparte pantalla")
        val nuevo = f()
        val viejo = bloqueado(cerrojo) {
            check(!parado) { "medios de vídeo parados" }
            miPantalla.also { miPantalla = nuevo }
        }
        runCatching { viejo?.parar() }
        try {
            nuevo.empezar(fuente, listo, { if (bloqueado(cerrojo) { miPantalla === nuevo }) alPantallaCaida?.invoke(nuevo.paradaPorLaPersona) }, alFotograma)
        } catch (e: Throwable) {
            bloqueado(cerrojo) { if (miPantalla === nuevo) miPantalla = null }
            throw e
        }
        _version.value++
    }

    override fun pararPantalla() {
        bloqueado(cerrojo) { miPantalla.also { miPantalla = null } }?.parar()
        _version.value++
    }

    override fun pararCamara() {
        bloqueado(cerrojo) { camara }?.pararCamara()
        _version.value++
    }

    override fun pintar(peerId: String, f: EncuadreVideo.Fotograma): Boolean = pintarEn(pantallas, peerId, f)

    override fun pintarPantalla(peerId: String, f: EncuadreVideo.Fotograma): Boolean = pintarEn(compartidas, peerId, f)

    override fun soltarPantalla(peerId: String) {
        val p = bloqueado(cerrojo) { cargas.remove(peerId)?.value = 0; compartidas.remove(peerId) } ?: return
        runCatching { p.video.parar() }
        _version.value++
    }

    /** Un fotograma a la pantalla de [peerId] en [donde] (cámaras o pantallas compartidas); el tope cuenta las dos. */
    private fun pintarEn(donde: HashMap<String, Pantalla>, peerId: String, f: EncuadreVideo.Fotograma): Boolean {
        val ahora = ahoraMs()
        var nueva = false
        val p = bloqueado(cerrojo) {
            if (parado) return false
            donde[peerId] ?: run {
                if (pantallas.size + compartidas.size >= maxPantallas) return false
                Pantalla(fabrica()).also {
                    donde[peerId] = it
                    nueva = true
                }
            }
        }
        if (nueva) _version.value++
        if (f.clave && p.primerClaveMs == 0L) p.primerClaveMs = ahora
        p.video.pintar(f)
        // Con un fotograma clave dentro hace rato y ninguna imagen fuera, este aparato no lo descodifica.
        return !(p.primerClaveMs != 0L && ahora - p.primerClaveMs > SIN_IMAGEN_MS && p.video.remota.value == null)
    }

    override fun soltar(peerId: String) {
        val p = bloqueado(cerrojo) { pantallas.remove(peerId) } ?: return
        runCatching { p.video.parar() }
        _version.value++
    }

    override fun parar() {
        val (c, ps) = bloqueado(cerrojo) {
            parado = true
            val ps = pantallas.values.toList() + compartidas.values.toList()
            pantallas.clear()
            compartidas.clear()
            (camara.also { camara = null }) to ps
        }
        bloqueado(cerrojo) { miPantalla.also { miPantalla = null } }?.let { runCatching { it.parar() } }
        for (p in ps) runCatching { p.video.parar() }
        runCatching { c?.parar() }
        _version.value++
    }
}

/** Una tesela de la rejilla de vídeo de la sala: de quién es, su imagen (si ha llegado) y si este aparato no puede pintarla. */
internal class TeselaVideoPc(
    val id: String,
    val nombre: String,
    val imagen: StateFlow<ImageBitmap?>?,
    val noDisponible: Boolean = false,
    /** Lo que se pinta es una pantalla compartida (bloque 6): grande y entera. */
    val pantalla: Boolean = false,
    /** En vez de imagen (mientras no la hay), este texto en medio («Estás compartiendo tu pantalla»). */
    val texto: String? = null,
    /** Mi pantalla compartida: por mil tapado por PrivChat; por encima de [AVISO_TAPADO_POR_MIL] sale [textoTapado]. */
    val tapado: StateFlow<Int>? = null,
    val textoTapado: String? = null,
    /** Sin cámara (F-A): la tesela lleva su avatar, del mismo tamaño que las de cámara. */
    val avatar: Boolean = false,
    val foto: ByteArray? = null,
    /** El aro verde de «se le oye», también alrededor de su cámara. */
    val hablando: Boolean = false,
    /** Conectando, reconectando, silenciado para mí…: junto al nombre. */
    val estado: String? = null,
    /** Pantalla de otro (F-B): bytes del fotograma que llega a medias; con uno grande, [textoCargando] encima. */
    val cargando: StateFlow<Int>? = null,
    val textoCargando: String? = null,
    /** Mi ventana compartida en pausa (F-D): [textoPausada] debajo, como el aviso de lo tapado. */
    val pausada: StateFlow<Boolean>? = null,
    val textoPausada: String? = null,
    /** Tiene la cámara encendida pero no está entre las cuatro que recibo (01-12): «Toca para ver su cámara». */
    val sinRecibir: Boolean = false,
    /** No tiene la cámara encendida: el icono de cámara apagada en una esquina. */
    val sinCamara: Boolean = false,
    val textoVerCamara: String? = null,
    /**
     * La recibo pero aún no ha llegado ninguna imagen (02-12: la tesela salía vacía, sin nada): su avatar y este texto
     * («Esperando su imagen…») hasta la primera.
     */
    val textoLlegando: String? = null,
)

/** Desde qué tamaño de fotograma en curso se dice «Actualizando…» (F-B): uno de 20 KB ya tarda un segundo. */
internal const val CARGANDO_DESDE = 20_000

/**
 * Cómo se ve la sala (F-A, §3.1): automática (mosaico, y con alguien compartiendo, escenario), mosaico siempre, o quien
 * habla (01-12-2026): quien habla (o habló el último) grande y los demás en una tira, también sin pantalla compartida. Con
 * solo las dos primeras, en una videollamada sin pantalla compartida «Vista» no cambiaba nada (lo vio el usuario).
 */
internal enum class VistaSalaPc { AUTOMATICA, MOSAICO, HABLA }

/**
 * Cuántas teselas van en cada página del mosaico (01-12-2026, el usuario: «serían todas las vistas de los participantes;
 * si son muchos, como por ejemplo en los teléfonos, se puede pasar en carrusel»): en el teléfono, 2×2; en el escritorio,
 * hasta 16 (con más, ya no se leen). Todas las personas de la sala salen; las que no caben, en la página siguiente.
 */
internal const val TESELAS_POR_PAGINA_TELEFONO = 4
internal const val TESELAS_POR_PAGINA_PC = 16

/** Lo menos que mide de alto una tesela de la tira de al lado de la grande (01-12); con más, la tira se desplaza. */
internal const val ALTO_MINIMO_TIRA = 72f

/** Las páginas del mosaico: de [porPagina] en [porPagina], en el orden de la sala. */
internal fun <T> paginasDelMosaico(teselas: List<T>, porPagina: Int): List<List<T>> =
    if (teselas.size <= porPagina) listOf(teselas) else teselas.chunked(porPagina)

/** Cómo se colocan las tres partes de la cabecera de la sala (01-12-2026). */
internal enum class FilasCabecera { UNA, LADOS_Y_CENTRO, CADA_UNA }

/**
 * La cabecera de la sala sin que nada se pise (01-12-2026; se veían montados «Cifrado de extremo a extremo», el
 * tiempo, «Personas», el contador y «Vista» en el iPhone y en una ventana estrecha): en una fila si caben las tres partes;
 * si no, arriba los dos lados y debajo el centro (como Android); y si ni los lados caben juntos, cada una en su fila.
 */
internal fun filasCabecera(izquierda: Int, centro: Int, derecha: Int, ancho: Int, hueco: Int): FilasCabecera {
    val lados = izquierda + (if (derecha > 0) hueco + derecha else 0)
    return when {
        lados + (if (centro > 0) hueco + centro else 0) <= ancho -> FilasCabecera.UNA
        lados <= ancho -> FilasCabecera.LADOS_Y_CENTRO
        else -> FilasCabecera.CADA_UNA
    }
}

/**
 * La cabecera: [izquierda] (el cifrado), [centro] (de quién es, el tiempo y cuántos; puede no haber) y [derecha] (los
 * botones; puede no haber). Se mide lo que pide cada una y se reparte con [filasCabecera]. Con [izquierdaAlCentro], si va
 * todo en una fila, la izquierda va centrada (como antes, sin el centro), sin tocar a la derecha.
 */
@Composable
internal fun CabeceraSalaPc(
    modifier: Modifier,
    izquierda: @Composable () -> Unit,
    centro: @Composable () -> Unit,
    derecha: @Composable () -> Unit,
    izquierdaAlCentro: Boolean = false,
) {
    androidx.compose.ui.layout.Layout(
        contents = listOf({ Box { izquierda() } }, { Box { centro() } }, { Box { derecha() } }),
        modifier = modifier.testTag("cabecera-sala"),
    ) { (mi, mc, md), restricciones ->
        val ancho = restricciones.maxWidth
        val hueco = 12.dp.roundToPx()
        val entreFilas = 4.dp.roundToPx()
        val alto = androidx.compose.ui.unit.Constraints.Infinity
        val wi = mi.firstOrNull()?.maxIntrinsicWidth(alto) ?: 0
        val wc = mc.firstOrNull()?.maxIntrinsicWidth(alto) ?: 0
        val wd = md.firstOrNull()?.maxIntrinsicWidth(alto) ?: 0
        val filas = filasCabecera(wi, wc, wd, ancho, hueco)
        fun medir(m: List<androidx.compose.ui.layout.Measurable>, w: Int) =
            m.firstOrNull()?.measure(androidx.compose.ui.unit.Constraints(maxWidth = w.coerceIn(0, ancho)))
        val pi: androidx.compose.ui.layout.Placeable?
        val pc: androidx.compose.ui.layout.Placeable?
        val pd: androidx.compose.ui.layout.Placeable?
        when (filas) {
            FilasCabecera.UNA -> { pi = medir(mi, wi); pd = medir(md, wd); pc = medir(mc, ancho - wi - wd - 2 * hueco) }
            FilasCabecera.LADOS_Y_CENTRO -> { pd = medir(md, wd); pi = medir(mi, ancho - (pd?.width ?: 0) - hueco); pc = medir(mc, ancho) }
            FilasCabecera.CADA_UNA -> { pi = medir(mi, ancho); pd = medir(md, ancho); pc = medir(mc, ancho) }
        }
        val hi = pi?.height ?: 0
        val hc = if (wc > 0) pc?.height ?: 0 else 0
        val hd = if (wd > 0) pd?.height ?: 0 else 0
        val altoTotal = when (filas) {
            FilasCabecera.UNA -> maxOf(hi, hc, hd)
            FilasCabecera.LADOS_Y_CENTRO -> maxOf(hi, hd) + (if (hc > 0) entreFilas + hc else 0)
            FilasCabecera.CADA_UNA -> hi + (if (hd > 0) entreFilas + hd else 0) + (if (hc > 0) entreFilas + hc else 0)
        }
        layout(ancho, altoTotal) {
            when (filas) {
                FilasCabecera.UNA -> {
                    val fila = altoTotal
                    val anchoI = pi?.width ?: 0
                    val anchoD = pd?.width ?: 0
                    val xi = if (izquierdaAlCentro && wc == 0) ((ancho - anchoI) / 2).coerceAtMost(ancho - anchoD - hueco - anchoI).coerceAtLeast(0) else 0
                    pi?.placeRelative(xi, (fila - hi) / 2)
                    pd?.placeRelative(ancho - anchoD, (fila - hd) / 2)
                    if (pc != null && wc > 0) {
                        // El centro, centrado en la cabecera si cabe así; si no, entre los dos lados.
                        val min = anchoI + hueco
                        val max = ancho - anchoD - hueco - pc.width
                        pc.placeRelative(((ancho - pc.width) / 2).coerceIn(min, maxOf(min, max)), (fila - hc) / 2)
                    }
                }
                FilasCabecera.LADOS_Y_CENTRO -> {
                    val fila = maxOf(hi, hd)
                    pi?.placeRelative(0, (fila - hi) / 2)
                    pd?.placeRelative(ancho - (pd.width), (fila - hd) / 2)
                    if (pc != null && hc > 0) pc.placeRelative((ancho - pc.width) / 2, fila + entreFilas)
                }
                FilasCabecera.CADA_UNA -> {
                    pi?.placeRelative(0, 0)
                    var y = hi
                    if (pd != null && hd > 0) {
                        pd.placeRelative(ancho - pd.width, y + entreFilas)
                        y += entreFilas + hd
                    }
                    if (pc != null && hc > 0) pc.placeRelative((ancho - pc.width) / 2, y + entreFilas)
                }
            }
        }
    }
}

/**
 * El mosaico (F-A, §3.1): para [n] imágenes de proporción [aspecto] en [ancho]×[alto] (dp), se prueba cada número de
 * columnas y se queda el que da la tesela más grande. Las teselas tienen la proporción de la imagen: sin franjas.
 */
internal class Mosaico(val columnas: Int, val filas: Int, val ancho: Float, val alto: Float)

internal fun mosaico(n: Int, ancho: Float, alto: Float, aspecto: Float = 4f / 3f, hueco: Float = 8f): Mosaico {
    if (n <= 0 || ancho <= 0f || alto <= 0f) return Mosaico(1, 1, 0f, 0f)
    var mejor = Mosaico(1, 1, 0f, 0f)
    for (c in 1..n) {
        val f = (n + c - 1) / c
        val w = minOf((ancho - hueco * (c - 1)) / c, (alto - hueco * (f - 1)) / f * aspecto)
        if (w > mejor.ancho) mejor = Mosaico(c, f, w, w / aspecto)
    }
    return mejor
}

/** El recuadro flotante del 1:1 (F-A): un 20 % del ancho, entre 120 y 320 dp, 4:3, en una de las cuatro esquinas. */
internal fun anchoRecuadro(anchoArea: Float): Float = (anchoArea * 0.2f).coerceIn(120f, 320f).coerceAtMost(anchoArea / 2f)

/**
 * Las cámaras encendidas de la sala (§7.1): hasta cuatro, y la mía. Una o dos,
 * en una fila; más, en dos. Cada tesela llena su hueco recortando la imagen
 * (como la videollamada 1:1), con el nombre abajo.
 */
@Composable
internal fun RejillaVideoSalaPc(
    teselas: List<TeselaVideoPc>,
    textoNoDisponible: String,
    modifier: Modifier = Modifier,
    /** Pulsar una pantalla compartida la amplía a toda la sala (bloque 6). */
    alAmpliar: ((String) -> Unit)? = null,
    /** «Pulsa para ampliar», encima de la pantalla grande cuando se puede ampliar. */
    textoAmpliar: String? = null,
    /** F-A: la vista (automática o mosaico siempre). */
    vista: VistaSalaPc = VistaSalaPc.AUTOMATICA,
    /** F-A: la tesela fijada (destacada) por quien mira, o null. */
    fijada: String? = null,
    /** F-A: pulsar una tesela de cámara o de avatar la fija o la suelta. */
    alFijar: ((String) -> Unit)? = null,
    /** F-A: mi id; en un 1:1 en vista automática, mi tesela va en un recuadro flotante. */
    miId: String? = null,
    /** F-B: la tira de cámaras escondida (lo compartido se queda con todo). */
    tiraOculta: Boolean = false,
    /** F-B: el botón que la esconde o la enseña; null = sin botón. */
    alTira: (() -> Unit)? = null,
    textoTira: String? = null,
    /** «Quien habla» (01-12): quien habla o habló el último; si no hay, el primero que no soy yo. */
    quienHabla: String? = null,
    /** Con una tesela fijada, un botón encima para volver al mosaico (además de pulsarla otra vez). */
    textoMosaico: String? = null,
    alSoltar: (() -> Unit)? = null,
    /** Tocar una tesela con la cámara encendida que no recibo (01-12): pedirla (entra en mis cuatro). */
    alVerCamara: ((String) -> Unit)? = null,
    /** Las teselas de la página que se ve (01-12): de ellas se querrá recibir el vídeo (dentro del tope de 4). */
    alVerPagina: ((List<String>) -> Unit)? = null,
    /** Las teselas por página; por defecto, según sea teléfono o escritorio. */
    porPagina: Int = if (enTelefono) TESELAS_POR_PAGINA_TELEFONO else TESELAS_POR_PAGINA_PC,
) {
    if (teselas.isEmpty()) return
    // Con una pantalla compartida (bloque 6) o una tesela fijada (F-A): ella, grande y entera, con todo el alto que haya;
    // lo demás, al lado si sobra ancho y, si no, en una tira debajo. En «Mosaico», nada se agranda salvo lo fijado; en
    // «Quien habla», siempre hay una grande.
    val grande = when {
        fijada != null -> teselas.firstOrNull { it.id == fijada }
        vista == VistaSalaPc.AUTOMATICA -> teselas.firstOrNull { it.pantalla }
        vista == VistaSalaPc.HABLA && teselas.size > 1 -> teselas.firstOrNull { it.pantalla }
            ?: teselas.firstOrNull { it.id == quienHabla }
            ?: teselas.firstOrNull { it.id != miId }
        else -> null
    }
    fun pulsar(t: TeselaVideoPc): (() -> Unit)? = when {
        t.sinRecibir && alVerCamara != null -> ({ alVerCamara(t.id) })
        t.pantalla && alAmpliar != null -> ({ alAmpliar(t.id) })
        !t.pantalla && alFijar != null -> ({ alFijar(t.id) })
        else -> null
    }
    if (grande != null) {
        val resto = if (tiraOculta && grande.pantalla) emptyList() else teselas.filter { it !== grande }
        // La proporción de lo compartido, la de verdad (04-12): de pie, las cámaras van en una columna a la derecha y lo
        // compartido se queda con todo el alto. Solo cuando cambia (no a cada fotograma).
        val flujoGrande = grande.imagen
        val aspecto by produceState(if (grande.pantalla) 16f / 9f else 4f / 3f, flujoGrande, grande.pantalla) {
            if (!grande.pantalla || flujoGrande == null) return@produceState
            flujoGrande.collect { i -> if (i != null && i.width > 0 && i.height > 0) value = i.width.toFloat() / i.height }
        }
        BoxWithConstraints(modifier) {
            val hueco = 8.dp
            val reparto = repartoConPantalla(
                maxWidth.value, maxHeight.value, resto.size, aspecto,
                columnaSiempre = grande.pantalla && aspecto < 1f && !enTelefono,
            )
            val pantallaGrande: @Composable (Modifier) -> Unit = { m ->
                key(grande.id) {
                    val accion = pulsar(grande)
                    // Lo compartido: doble clic, a pantalla completa (un clic, y arrastrar, son de la lupa). Una cámara fijada: un clic la suelta.
                    val conGesto = when {
                        accion == null -> m
                        grande.pantalla -> m.pointerInput(grande.id) { detectTapGestures(onDoubleTap = { accion() }) }
                        else -> m.clickable(onClick = accion)
                    }
                    val botones = remember { BotonesEscenario() }
                    Box(if (grande.pantalla) conGesto.vigilarPuntero(botones) else conGesto) {
                        TeselaVideoSalaPc(grande, textoNoDisponible, Modifier.fillMaxSize())
                        val lista: @Composable () -> Unit = {
                            // Esconder o enseñar las cámaras (F-B).
                            if (grande.pantalla && alTira != null && textoTira != null) {
                                BotonEscenarioPc(textoTira, "ocultar-tira", alTira)
                            }
                            // Pantalla completa, con su botón (además del doble clic).
                            if (grande.pantalla && accion != null && textoAmpliar != null) {
                                BotonEscenarioPc("⤢  $textoAmpliar", "pulsa-para-ampliar", accion)
                            }
                            // Fijada: volver al mosaico (también se vuelve pulsándola otra vez).
                            if (grande.id == fijada && textoMosaico != null && alSoltar != null) {
                                BotonEscenarioPc("▦  $textoMosaico", "volver-mosaico", alSoltar)
                            }
                        }
                        if (grande.pantalla) {
                            // 04-12: en la banda libre que deja lo compartido; si lo llena, encima y solo al mover el ratón.
                            BotonesSinTaparPc(aspecto, botones, Modifier.fillMaxSize(), lista)
                        } else {
                            Row(Modifier.align(Alignment.TopEnd).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { lista() }
                        }
                    }
                }
            }
            when {
                resto.isEmpty() -> pantallaGrande(Modifier.fillMaxSize())
                reparto.alLado -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(hueco)) {
                    pantallaGrande(Modifier.weight(1f).fillMaxHeight())
                    // Con muchas (01-12: todas las personas salen), cada una de al menos 72 dp de alto y la columna se desplaza.
                    val alto = maxOf(reparto.altoCamara, ALTO_MINIMO_TIRA)
                    Column(
                        Modifier.width(reparto.ladoTira.dp).fillMaxHeight().verticalScroll(androidx.compose.foundation.rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(hueco, Alignment.CenterVertically),
                    ) {
                        resto.forEach { t ->
                            key(t.id) { TeselaVideoSalaPc(t, textoNoDisponible, Modifier.fillMaxWidth().height(alto.dp).pulsable(pulsar(t))) }
                        }
                    }
                }
                else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(hueco)) {
                    pantallaGrande(Modifier.weight(1f).fillMaxWidth())
                    // Con muchas, cada una de al menos 96 dp de ancho y la tira se desplaza (01-12).
                    val ancho = maxOf(reparto.anchoCamara, ALTO_MINIMO_TIRA * 4f / 3f)
                    Row(
                        Modifier.height(maxOf(reparto.ladoTira, ancho * 3f / 4f).dp).fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(hueco, Alignment.CenterHorizontally),
                    ) {
                        resto.forEach { t ->
                            key(t.id) { TeselaVideoSalaPc(t, textoNoDisponible, Modifier.width(ancho.dp).fillMaxHeight().pulsable(pulsar(t))) }
                        }
                    }
                }
            }
        }
        return
    }
    BoxWithConstraints(modifier) {
        val hueco = 8f
        // 1:1 (F-A): el otro, lo más grande que quepa con su proporción; yo, en un recuadro flotante en una esquina.
        val mia = miId?.let { id -> teselas.firstOrNull { it.id == id } }
        if (vista != VistaSalaPc.MOSAICO && teselas.size == 2 && mia != null) {
            val otro = teselas.first { it !== mia }
            val m = mosaico(1, maxWidth.value, maxHeight.value)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                key(otro.id) { TeselaVideoSalaPc(otro, textoNoDisponible, Modifier.size(m.ancho.dp, m.alto.dp).pulsable(pulsar(otro))) }
            }
            RecuadroFlotantePc(mia, textoNoDisponible, maxWidth.value, maxHeight.value)
            return@BoxWithConstraints
        }
        // El mosaico (F-A): las columnas que den la tesela más grande; cada tesela, 4:3; la última fila, centrada. Con más
        // de las que caben en una página (01-12), en páginas que se pasan (con el dedo, o con las flechas y los puntos),
        // todas del mismo tamaño.
        val paginas = paginasDelMosaico(teselas, porPagina)
        val pintar: @Composable (List<TeselaVideoPc>, Mosaico) -> Unit = { pagina, m ->
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(hueco.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                pagina.chunked(m.columnas).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(hueco.dp, Alignment.CenterHorizontally)) {
                        fila.forEach { t -> key(t.id) { TeselaVideoSalaPc(t, textoNoDisponible, Modifier.size(m.ancho.dp, m.alto.dp).pulsable(pulsar(t))) } }
                    }
                }
            }
        }
        if (paginas.size == 1) {
            LaunchedEffect(teselas.map { it.id }) { alVerPagina?.invoke(teselas.map { it.id }) }
            pintar(teselas, mosaico(teselas.size, maxWidth.value, maxHeight.value, hueco = hueco))
            return@BoxWithConstraints
        }
        val pager = androidx.compose.foundation.pager.rememberPagerState { paginas.size }
        val ambito = androidx.compose.runtime.rememberCoroutineScope()
        val visible = paginas.getOrNull(pager.currentPage) ?: paginas.last()
        LaunchedEffect(visible.map { it.id }) { alVerPagina?.invoke(visible.map { it.id }) }
        val altoPuntos = 28f
        val m = mosaico(porPagina, maxWidth.value, maxHeight.value - altoPuntos, hueco = hueco)
        Column(Modifier.fillMaxSize()) {
            androidx.compose.foundation.pager.HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth().testTag("paginas-sala")) { p ->
                pintar(paginas[p], m)
            }
            Row(
                Modifier.fillMaxWidth().height(altoPuntos.dp).testTag("puntos-pagina"),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                fun ir(p: Int) { ambito.launch { pager.animateScrollToPage(p.coerceIn(0, paginas.size - 1)) } }
                if (!enTelefono) BotonEscenarioPc("‹", "pagina-anterior") { ir(pager.currentPage - 1) }
                for (i in paginas.indices) {
                    Box(
                        Modifier.size(if (i == pager.currentPage) 10.dp else 8.dp).clip(CircleShape)
                            .background(Color.White.copy(alpha = if (i == pager.currentPage) 0.95f else 0.4f))
                            .clickable { ir(i) }.testTag("punto-pagina-$i"),
                    )
                }
                if (!enTelefono) BotonEscenarioPc("›", "pagina-siguiente") { ir(pager.currentPage + 1) }
            }
        }
    }
}

private fun Modifier.pulsable(accion: (() -> Unit)?): Modifier = if (accion != null) clickable(onClick = accion) else this

/** Lo que se esperan los botones encima de lo compartido sin que se mueva el ratón (04-12). */
internal const val BOTONES_ESCENARIO_MS = 3_000L

/** Dónde van los botones del escenario con una pantalla compartida (04-12). */
internal enum class SitioBotones { BANDA_LADO, BANDA_ARRIBA, ENCIMA }

/**
 * Dónde caben los botones sin tapar lo compartido, que se pinta entero ([aspecto], encajado y centrado) en un escenario
 * de [ancho]×[alto]: en la banda de la derecha, uno debajo de otro ([anchoColumna]×[altoColumna]); si no, en la de
 * arriba, en fila ([anchoFila]×[altoFila]); si no hay banda que valga, encima. Todo en píxeles; [margen], a cada lado.
 */
internal fun sitioBotones(
    ancho: Int, alto: Int, aspecto: Float,
    anchoColumna: Int, altoColumna: Int, anchoFila: Int, altoFila: Int, margen: Int,
): SitioBotones {
    if (ancho <= 0 || alto <= 0 || aspecto <= 0f) return SitioBotones.ENCIMA
    val anchoImagen = minOf(ancho.toFloat(), alto * aspecto)
    val altoImagen = minOf(alto.toFloat(), ancho / aspecto)
    val bandaLado = (ancho - anchoImagen) / 2f
    val bandaArriba = (alto - altoImagen) / 2f
    return when {
        bandaLado >= anchoColumna + 2 * margen && altoColumna + 2 * margen <= alto -> SitioBotones.BANDA_LADO
        bandaArriba >= altoFila + 2 * margen && anchoFila + 2 * margen <= ancho -> SitioBotones.BANDA_ARRIBA
        else -> SitioBotones.ENCIMA
    }
}

/** Los botones encima de lo compartido (04-12): se enseñan al mover el ratón (o tocar) y se esconden a los 3 s. */
internal class BotonesEscenario {
    /** Cada movimiento del ratón por el escenario lo sube: vuelve a contar los 3 s. */
    var actividad by mutableStateOf(0)
    var visibles by mutableStateOf(true)
    /** Dónde quedaron los botones (en píxeles del escenario) y dónde está el ratón: encima de ellos no se esconden. */
    var rect = IntArray(4)
    var puntero: Offset? = null
    fun sobreBotones(): Boolean {
        val p = puntero ?: return false
        return p.x >= rect[0] && p.x <= rect[2] && p.y >= rect[1] && p.y <= rect[3]
    }
}

/** Mira el ratón (o el dedo) por encima del escenario sin quitarle nada a la lupa ni al doble clic. */
private fun Modifier.vigilarPuntero(b: BotonesEscenario): Modifier = pointerInput(b) {
    awaitPointerEventScope {
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            when (ev.type) {
                PointerEventType.Exit -> b.puntero = null
                PointerEventType.Move, PointerEventType.Enter, PointerEventType.Press -> {
                    b.puntero = ev.changes.firstOrNull()?.position
                    b.actividad++
                }
                else -> {}
            }
        }
    }
}

/**
 * Los botones del escenario con una pantalla compartida (04-12): que no tapen lo compartido. En la banda libre que deja
 * la imagen (a la derecha, uno debajo de otro; si no, arriba, en fila); si la imagen llena el escenario, encima, arriba
 * a la derecha, y solo mientras se mueve el ratón por él: a los [BOTONES_ESCENARIO_MS] sin moverlo se esconden (con el
 * ratón encima de ellos, no). Cada hijo de [contenido] es un botón.
 */
@Composable
internal fun BotonesSinTaparPc(aspecto: Float, b: BotonesEscenario, modifier: Modifier, contenido: @Composable () -> Unit) {
    LaunchedEffect(b, b.actividad) {
        b.visibles = true
        do { delay(BOTONES_ESCENARIO_MS) } while (b.sobreBotones())
        b.visibles = false
    }
    val alfa by animateFloatAsState(if (b.visibles) 1f else 0f, label = "botones-escenario")
    Layout(contenido, modifier.testTag("botones-escenario")) { medibles, c ->
        val ps = medibles.map { it.measure(Constraints()) }
        val ancho = c.maxWidth
        val alto = c.maxHeight
        if (ps.isEmpty()) return@Layout layout(ancho, alto) {}
        val hueco = 6.dp.roundToPx()
        val margen = 8.dp.roundToPx()
        val anchoColumna = ps.maxOf { it.width }
        val altoColumna = ps.sumOf { it.height } + hueco * (ps.size - 1)
        val anchoFila = ps.sumOf { it.width } + hueco * (ps.size - 1)
        val altoFila = ps.maxOf { it.height }
        val sitio = sitioBotones(ancho, alto, aspecto, anchoColumna, altoColumna, anchoFila, altoFila, margen)
        layout(ancho, alto) {
            when (sitio) {
                SitioBotones.BANDA_LADO -> {
                    var y = margen
                    ps.forEach { it.place(ancho - margen - it.width, y); y += it.height + hueco }
                    b.rect = intArrayOf(ancho - margen - anchoColumna, margen, ancho - margen, margen + altoColumna)
                }
                SitioBotones.BANDA_ARRIBA -> {
                    var x = ancho - margen - anchoFila
                    ps.forEach { it.place(x, margen); x += it.width + hueco }
                    b.rect = intArrayOf(ancho - margen - anchoFila, margen, ancho - margen, margen + altoFila)
                }
                SitioBotones.ENCIMA -> {
                    b.rect = intArrayOf(ancho - margen - anchoFila, margen, ancho - margen, margen + altoFila)
                    // Escondidos no se colocan: ni se ven ni se pueden pulsar sin querer.
                    if (alfa > 0f) {
                        var x = ancho - margen - anchoFila
                        ps.forEach { p -> p.placeWithLayer(x, margen) { alpha = alfa }; x += p.width + hueco }
                    }
                }
            }
        }
    }
}

/** Un botoncito encima de lo compartido (F-B): pantalla completa, esconder la tira, «1:1». */
@Composable
internal fun BotonEscenarioPc(texto: String, etiqueta: String, alPulsar: () -> Unit) {
    Text(
        texto,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White,
        maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = alPulsar).padding(horizontal = 8.dp, vertical = 4.dp).testTag(etiqueta),
    )
}

/**
 * Lo compartido con lupa (F-B, §3.2): la rueda del ratón amplía (de 1× a 5×) alrededor del puntero, arrastrar mueve y
 * «1:1» vuelve. Un escritorio de 1920 reducido a una ventana no se lee: así se puede mirar un trozo de cerca.
 */
@Composable
internal fun ImagenConLupaPc(imagen: ImageBitmap, descripcion: String, modifier: Modifier, etiqueta: String) {
    var escala by remember { mutableStateOf(1f) }
    var desp by remember { mutableStateOf(Offset.Zero) }
    var tam by remember { mutableStateOf(IntSize.Zero) }
    fun acotar(d: Offset, s: Float): Offset {
        val mx = (s - 1f) * tam.width / 2f
        val my = (s - 1f) * tam.height / 2f
        return Offset(d.x.coerceIn(-mx, mx), d.y.coerceIn(-my, my))
    }
    Box(
        modifier.clipToBounds().onSizeChanged { tam = it }.testTag(etiqueta)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        if (ev.type != PointerEventType.Scroll) continue
                        val c = ev.changes.firstOrNull() ?: continue
                        val nueva = (escala * if (c.scrollDelta.y < 0f) 1.25f else 0.8f).coerceIn(1f, 5f)
                        // Lo que hay bajo el puntero se queda bajo el puntero.
                        val centro = Offset(size.width / 2f, size.height / 2f)
                        val p = c.position - centro
                        desp = if (nueva == 1f) Offset.Zero else acotar(p - (p - desp) * (nueva / escala), nueva)
                        escala = nueva
                        ev.changes.forEach { it.consume() }
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { cambio, d ->
                    if (escala > 1f) {
                        cambio.consume()
                        desp = acotar(desp + d, escala)
                    }
                }
            },
    ) {
        Image(
            imagen, descripcion,
            Modifier.fillMaxSize().graphicsLayer(scaleX = escala, scaleY = escala, translationX = desp.x, translationY = desp.y),
            contentScale = ContentScale.Fit,
        )
        if (escala > 1f) {
            Box(Modifier.align(Alignment.BottomEnd).padding(8.dp)) {
                BotonEscenarioPc("1:1 · ${(escala * 100).roundToInt()} %", "$etiqueta:1a1") {
                    escala = 1f
                    desp = Offset.Zero
                }
            }
        }
    }
}

/**
 * Mi tesela en un 1:1 (F-A): pequeña, encima, en una esquina; se arrastra y, al soltarla, va a la esquina más cercana.
 * Abajo a la derecha al empezar.
 */
@Composable
private fun RecuadroFlotantePc(t: TeselaVideoPc, textoNoDisponible: String, anchoArea: Float, altoArea: Float) {
    val ancho = anchoRecuadro(anchoArea)
    val alto = ancho * 3f / 4f
    val margen = 12f
    var esquina by remember { mutableStateOf(3) }
    var arrastre by remember { mutableStateOf(Offset.Zero) }
    val x = if (esquina % 2 == 0) margen else anchoArea - ancho - margen
    val y = if (esquina < 2) margen else altoArea - alto - margen
    Box(
        Modifier
            .offset { IntOffset((x.dp.toPx() + arrastre.x).roundToInt(), (y.dp.toPx() + arrastre.y).roundToInt()) }
            .size(ancho.dp, alto.dp)
            .border(1.5.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .testTag("recuadro-flotante")
            .pointerInput(anchoArea, altoArea) {
                detectDragGestures(
                    onDragEnd = {
                        val cx = x.dp.toPx() + arrastre.x + ancho.dp.toPx() / 2
                        val cy = y.dp.toPx() + arrastre.y + alto.dp.toPx() / 2
                        val derecha = cx > anchoArea.dp.toPx() / 2
                        val abajo = cy > altoArea.dp.toPx() / 2
                        esquina = (if (abajo) 2 else 0) + (if (derecha) 1 else 0)
                        arrastre = Offset.Zero
                    },
                    onDragCancel = { arrastre = Offset.Zero },
                ) { cambio, d ->
                    cambio.consume()
                    arrastre += d
                }
            },
    ) {
        TeselaVideoSalaPc(t, textoNoDisponible, Modifier.fillMaxSize())
    }
}

/**
 * Dónde van las cámaras cuando hay una pantalla compartida grande en un hueco de [ancho]×[alto] (dp), con [camaras]
 * cámaras más. La pantalla (16:9) se queda con todo el alto; si a su lado sobran al menos 160 dp, las cámaras van en
 * una columna ahí ([ladoTira] = su ancho), y si no, en una tira debajo ([ladoTira] = su alto). Cada cámara, 4:3 y
 * tan grande como quepa.
 */
internal class RepartoPantalla(val alLado: Boolean, val ladoTira: Float, val anchoCamara: Float, val altoCamara: Float)

internal fun repartoConPantalla(
    ancho: Float,
    alto: Float,
    camaras: Int,
    aspectoGrande: Float = 16f / 9f,
    /** Lo compartido está de pie (04-12): las cámaras, en una columna a la derecha aunque sobre poco al lado. */
    columnaSiempre: Boolean = false,
): RepartoPantalla {
    val hueco = 8f
    if (camaras <= 0) return RepartoPantalla(false, 0f, 0f, 0f)
    val sobraAlLado = ancho - alto * aspectoGrande - hueco
    // F-B: las cámaras de la tira, de al menos 200×150 en el escritorio: al lado si caben así; si no, debajo.
    if (sobraAlLado >= 200f || columnaSiempre) {
        // Una columna: ni más ancha que lo que sobra ni que un tercio del hueco; cada cámara 4:3, sin pasarse del alto.
        // De pie y con poco sitio al lado, la columna se queda con un quinto del ancho (lo compartido encoge un poco).
        val col = minOf(maxOf(sobraAlLado, if (columnaSiempre) ancho / 5f else 0f), ancho / 3f)
        val alturaCamara = minOf(col * 3f / 4f, (alto - hueco * (camaras - 1)) / camaras)
        return RepartoPantalla(true, minOf(col, alturaCamara * 4f / 3f), alturaCamara * 4f / 3f, alturaCamara)
    }
    // Debajo: una tira de un cuarto del alto (entre 150 y 220 dp); cada cámara 4:3, sin pasarse del ancho.
    val tira = (alto * 0.25f).coerceIn(150f, 220f).coerceAtMost(alto / 2f)
    val anchoCamara = minOf(tira * 4f / 3f, (ancho - hueco * (camaras - 1)) / camaras)
    return RepartoPantalla(false, anchoCamara * 3f / 4f, anchoCamara, anchoCamara * 3f / 4f)
}

@Composable
private fun TeselaVideoSalaPc(t: TeselaVideoPc, textoNoDisponible: String, modifier: Modifier) {
    val imagen = t.imagen?.collectAsState()?.value
    val tapado = (t.tapado?.collectAsState()?.value ?: 0) > AVISO_TAPADO_POR_MIL && t.textoTapado != null
    val pausada = t.pausada?.collectAsState()?.value == true && t.textoPausada != null
    if (tapado || pausada) {
        // Lo que mando sale casi todo en negro (lo tapa PrivChat), o está en pausa (F-D): se dice debajo, en una línea.
        Column(modifier) {
            TeselaVideoSalaPc(t.copiaSinAviso(), textoNoDisponible, Modifier.weight(1f).fillMaxWidth())
            Text(
                if (pausada) t.textoPausada!! else t.textoTapado!!,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFFFD27A),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag("aviso-pantalla-tapada"),
            )
        }
        return
    }
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.45f))
            .then(if (t.hablando) Modifier.border(3.dp, VerdeHablaPc, RoundedCornerShape(14.dp)) else Modifier)
            .testTag("tesela:" + t.id),
        contentAlignment = Alignment.Center,
    ) {
        // Una cámara que recibo y de la que aún no ha llegado nada: como la de quien no tiene cámara, con su avatar.
        val esperaImagen = !t.avatar && !t.pantalla && !t.noDisponible && t.texto == null && imagen == null
        if ((t.avatar || esperaImagen) && imagen == null) {
            // Sin cámara (F-A): su avatar, del tamaño que dé la tesela.
            // Por encima de la franja del nombre (01-12: en una tesela pequeña, «Toca para ver su cámara» pisaba el nombre).
            BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = if (t.nombre.isNotEmpty()) 30.dp else 0.dp), contentAlignment = Alignment.Center) {
                val lado = minOf(maxHeight * (if (t.sinRecibir) 0.35f else 0.45f), maxWidth * 0.45f, 120.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(nombre = t.nombre, id = t.id, foto = t.foto, tamano = lado)
                    // La tiene encendida y no la recibo (01-12): tocar la pide.
                    if (t.sinRecibir && t.textoVerCamara != null) {
                        Text(
                            t.textoVerCamara, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f),
                            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp, start = 8.dp, end = 8.dp).testTag("ver-camara:" + t.id),
                        )
                    } else if (esperaImagen && t.textoLlegando != null) {
                        Text(
                            t.textoLlegando, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp, start = 8.dp, end = 8.dp).testTag("llegando:" + t.id),
                        )
                    }
                }
            }
            // Sin cámara: el icono de cámara apagada, arriba a la derecha (01-12).
            if (t.sinCamara) {
                IconoPc(Res.drawable.ic_video_tachado, "", tamano = 16.dp, color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).testTag("sin-camara:" + t.id))
            }
        } else if (t.noDisponible) {
            // Este aparato no puede abrir otro descodificador: se dice, y la llamada sigue.
            Text(
                textoNoDisponible,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 10.dp),
            )
        } else if (t.texto != null && imagen == null) {
            Text(
                t.texto,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 10.dp),
            )
        } else if (imagen != null && t.pantalla) {
            // Lo compartido, entero y con lupa (F-B): la rueda amplía, arrastrar mueve, «1:1» vuelve.
            ImagenConLupaPc(imagen, t.nombre, Modifier.fillMaxSize(), "lupa:" + t.id)
        } else if (imagen != null) {
            // Entera, con bandas si hace falta: recortada, en una tesela apaisada se quedaba sin cara.
            Image(imagen, t.nombre, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        // Llega un fotograma grande (F-B): el último bueno sigue ahí; encima, discreto, «Actualizando…».
        val cargando = (t.cargando?.collectAsState()?.value ?: 0) >= CARGANDO_DESDE
        if (cargando && t.textoCargando != null && imagen != null) {
            Text(
                t.textoCargando,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 6.dp, vertical = 2.dp).testTag("actualizando:" + t.id),
            )
        }
        if (t.nombre.isNotEmpty()) {
            Text(
                if (t.estado != null) "${t.nombre} · ${t.estado}" else t.nombre,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                    .clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

private fun TeselaVideoPc.copiaSinAviso() = TeselaVideoPc(
    id, nombre, imagen, noDisponible, pantalla, texto, avatar = avatar, foto = foto, hablando = hablando, estado = estado,
    cargando = cargando, textoCargando = textoCargando, textoLlegando = textoLlegando,
)

/**
 * Una «cámara» de mentira para las pantallas de demostración y las capturas
 * (no hay vídeo que enseñar sin una llamada de verdad): un degradado con un
 * óvalo claro, distinto por [n]. No sale de este aparato.
 */
internal fun imagenDeDemoVideo(n: Int): StateFlow<ImageBitmap?> {
    val ancho = 320
    val alto = 240
    val bmp = ImageBitmap(ancho, alto)
    val lienzo = Canvas(bmp)
    val tonos = listOf(
        Color(0xFF2B4C7E) to Color(0xFF567EBB), Color(0xFF5B3A6B) to Color(0xFFB07BAC),
        Color(0xFF2F6B52) to Color(0xFF7BC8A4), Color(0xFF7A4B2A) to Color(0xFFD9A066), Color(0xFF3D3D5C) to Color(0xFF8E8EBF),
    )
    val (oscuro, claro) = tonos[n % tonos.size]
    val fondo = Paint().apply { shader = null; color = oscuro }
    lienzo.drawRect(0f, 0f, ancho.toFloat(), alto.toFloat(), fondo)
    Brush.verticalGradient(listOf(claro, oscuro)).applyTo(Size(ancho.toFloat(), alto.toFloat()), fondo, 1f)
    lienzo.drawRect(0f, 0f, ancho.toFloat(), alto.toFloat(), fondo)
    val figura = Paint().apply { color = Color.White.copy(alpha = 0.82f) }
    // Una cabeza y unos hombros: lo justo para que se lea «aquí hay una persona».
    lienzo.drawCircle(Offset(ancho / 2f, alto * 0.42f), alto * 0.17f, figura)
    lienzo.drawOval(ancho * 0.26f, alto * 0.66f, ancho * 0.74f, alto * 1.25f, figura)
    return MutableStateFlow(bmp)
}
