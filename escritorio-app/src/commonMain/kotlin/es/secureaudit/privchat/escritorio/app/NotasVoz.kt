package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.SumideroEnMemoria
import es.secureaudit.privchat.chat.AttachmentUi
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.voz_velocidad
import es.secureaudit.privchat.escritorio.app.recursos.cd_hold_record
import es.secureaudit.privchat.escritorio.app.recursos.cd_pause
import es.secureaudit.privchat.escritorio.app.recursos.cd_play
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.enviar
import es.secureaudit.privchat.escritorio.app.recursos.ic_cerrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono
import es.secureaudit.privchat.escritorio.app.recursos.voz_distorsion_chip
import es.secureaudit.privchat.escritorio.app.recursos.cd_microfono_distorsion
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono_distorsion
import es.secureaudit.privchat.escritorio.app.recursos.ic_pausa
import es.secureaudit.privchat.escritorio.app.recursos.ic_reproducir
import es.secureaudit.privchat.escritorio.app.recursos.voice_note
import es.secureaudit.privchat.escritorio.app.recursos.voice_recording
import es.secureaudit.privchat.escritorio.app.recursos.voice_release_cancel
import es.secureaudit.privchat.escritorio.app.recursos.voice_slide_cancel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource

/*
 * Las notas de voz, como en Android (1.11.1): MANTENER el micro graba lo que
 * dure y SOLTAR envia, DESLIZAR a la izquierda cancela, y TOCAR abre la barra
 * de manos libres. Todas las plataformas graban lo mismo que Android: Ogg
 * Opus de 16 kHz mono (`nota-voz-*.opus`); el iPhone con el codificador del
 * sistema y el PC con Concentus. Las AAC antiguas (`nota-voz-*.aac`) se siguen
 * reconociendo. Ningun cambio de cable: una nota es un adjunto con ese nombre.
 */

/** Cuanto hay que mantener el micro para que sea grabar y no tocar (Android). */
private const val UMBRAL_PULSACION_MS = 250L

/** Cuanto hay que deslizar a la izquierda para que soltar cancele (Android). */
private val DESLIZAR_CANCELAR = 96.dp

/** Menos de esto es un roce del boton, no una nota (Android). */
private const val MIN_MS = 500

/** Tope de una nota: diez minutos, como en Android. */
internal const val MAX_SEGUNDOS_NOTA = 10 * 60

/**
 * Las notas de la app: las de ahora (`nota-voz-*.opus`), las AAC
 * (`nota-voz-*.aac`), los clips de la 1.11.0 (`voz-*.opus`) y las **Codec2 de
 * la malla** (`nota-voz-*.c2`, docs/diseno-codec2-voip.md §2).
 */
internal fun esNotaDeVoz(nombre: String): Boolean =
    (nombre.startsWith("nota-voz-") || nombre.startsWith("voz-")) &&
        (nombre.endsWith(".opus") || nombre.endsWith(".aac") || nombre.endsWith(".c2"))

/** Las extensiones de audio de Android (`Multimedia.esAudio`). */
private val EXT_AUDIO_ANDROID = setOf("aac", "m4a", "mp3", "ogg", "opus", "wav", "flac", "c2")

private fun extensionDe(nombre: String) = nombre.substringAfterLast('.', "").lowercase()

/** Si es un audio, con el criterio de Android (`Multimedia.esAudio`): lo que va a la pestaña de notas de la galeria. */
internal fun esAudio(nombre: String): Boolean = extensionDe(nombre) in EXT_AUDIO_ANDROID

/**
 * Si este audio va a la burbuja de audio (play, progreso y velocidad) en esta
 * plataforma (O72): un audio de Android que ademas el [Altavoz] de aqui sabe
 * reproducir. El PC, Ogg Opus y Codec2; el iPhone, ademas aac, m4a, mp3, wav y
 * flac. Los demas siguen como fichero, que se puede guardar o abrir fuera.
 */
internal fun sePuedeOirAqui(nombre: String): Boolean =
    Altavoz.disponible && esAudio(nombre) && extensionDe(nombre) in Altavoz.extensiones

/**
 * Duracion de un audio por su nombre y sus bytes: Ogg Opus por los granulos,
 * `.aac` como ADTS y `.wav` por su cabecera. El resto (mp3, m4a...) 0: la
 * burbuja enseña el tamaño hasta que suena (un mp3 empieza tambien por 0xFFF
 * y contarlo como ADTS daria una duracion falsa).
 */
internal fun duracionAudioMs(nombre: String, bytes: ByteArray): Int = when {
    LectorOgg.esOggOpus(bytes) -> LectorOgg.duracionMs(bytes)
    extensionDe(nombre) == "aac" -> duracionAdtsMs(bytes)
    extensionDe(nombre) == "wav" -> duracionWavMs(bytes)
    else -> 0
}

/** Duracion de un WAV PCM por su cabecera (`fmt ` y `data`); 0 si no se entiende. */
internal fun duracionWavMs(b: ByteArray): Int {
    fun le32(p: Int): Long = if (p + 4 > b.size) -1L else
        (b[p].toLong() and 0xFF) or ((b[p + 1].toLong() and 0xFF) shl 8) or
            ((b[p + 2].toLong() and 0xFF) shl 16) or ((b[p + 3].toLong() and 0xFF) shl 24)
    fun id(p: Int, s: String): Boolean = p + 4 <= b.size && (0 until 4).all { b[p + it] == s[it].code.toByte() }
    if (!id(0, "RIFF") || !id(8, "WAVE")) return 0
    var pos = 12
    var bytesPorSegundo = 0L
    var trozos = 0
    while (pos + 8 <= b.size && trozos < 64) {
        val largo = le32(pos + 4)
        if (largo < 0 || largo > Int.MAX_VALUE - 16) return 0
        if (id(pos, "fmt ")) bytesPorSegundo = le32(pos + 16)
        if (id(pos, "data")) {
            if (bytesPorSegundo <= 0) return 0
            val datos = minOf(largo, (b.size - pos - 8).toLong())
            return (datos * 1000 / bytesPorSegundo).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        }
        val siguiente = pos.toLong() + 8 + largo + (largo and 1L)
        if (siguiente > b.size) return 0
        pos = siguiente.toInt()
        trozos++
    }
    return 0
}

/** `nota-voz-yyyyMMdd-HHmmss.opus`: el nombre de Android. */
internal fun nombreNotaDeVoz(): String = "nota-voz-" + marcaDeTiempoLocal() + ".opus"

/** «m:ss», como `tiempo` de Android. */
internal fun tiempo(ms: Int): String {
    val s = ms / 1000
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/** Duracion en milisegundos de una nota, Ogg Opus o ADTS; 0 si los bytes no se entienden. */
internal fun duracionNotaMs(bytes: ByteArray): Int =
    if (LectorOgg.esOggOpus(bytes)) LectorOgg.duracionMs(bytes) else duracionAdtsMs(bytes)

/** Duracion de un flujo ADTS contando tramas de 1024 muestras (la de Android, en milisegundos). */
internal fun duracionAdtsMs(adts: ByteArray): Int {
    var pos = 0
    var tramas = 0L
    var tasa = 44_100
    val tasas = intArrayOf(96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000, 7350)
    while (pos + 7 <= adts.size) {
        if ((adts[pos].toInt() and 0xFF) != 0xFF || (adts[pos + 1].toInt() and 0xF0) != 0xF0) break
        val indice = (adts[pos + 2].toInt() shr 2) and 0x0F
        if (indice < tasas.size) tasa = tasas[indice]
        val largo = ((adts[pos + 3].toInt() and 0x03) shl 11) or
            ((adts[pos + 4].toInt() and 0xFF) shl 3) or
            ((adts[pos + 5].toInt() and 0xE0) shr 5)
        if (largo < 7) break
        tramas++
        pos += largo
    }
    return (tramas * 1024 * 1000 / tasa).toInt()
}

/**
 * Lo poco que se lee de un Ogg: si es Opus, cuanto dura y sus paquetes. Los
 * bytes vienen del otro extremo del cable: nunca lanza y ante algo que no
 * cuadra devuelve 0 o null. Portado de `LectorOgg` de Android, mas los paquetes.
 */
internal object LectorOgg {
    private const val TASA_GRANULO = 48_000
    private const val MAX_PAGINAS = 1_000_000
    private const val MAX_MUESTRAS = 48_000L * 3600 * 24

    private fun esCaptura(b: ByteArray, pos: Int): Boolean =
        pos + 4 <= b.size && b[pos] == 'O'.code.toByte() && b[pos + 1] == 'g'.code.toByte() &&
            b[pos + 2] == 'g'.code.toByte() && b[pos + 3] == 'S'.code.toByte()

    private fun ascii(b: ByteArray, desde: Int, n: Int): String =
        if (desde + n > b.size) "" else CharArray(n) { (b[desde + it].toInt() and 0xFF).toChar() }.concatToString()

    private fun leLong(b: ByteArray, pos: Int): Long {
        var v = 0L
        for (i in 7 downTo 0) v = (v shl 8) or (b[pos + i].toLong() and 0xFF)
        return v
    }

    fun esOggOpus(b: ByteArray): Boolean {
        if (b.size < 27 + 1 + 19 || !esCaptura(b, 0)) return false
        val segmentos = b[26].toInt() and 0xFF
        val inicio = 27 + segmentos
        if (segmentos < 1 || inicio + 19 > b.size) return false
        return ascii(b, inicio, 8) == "OpusHead"
    }

    fun duracionMs(b: ByteArray): Int {
        var pos = 0
        var preSkip = -1
        var ultimo = 0L
        var paginas = 0
        while (pos + 27 <= b.size && paginas < MAX_PAGINAS) {
            if (!esCaptura(b, pos)) break
            val granulo = leLong(b, pos + 6)
            val segmentos = b[pos + 26].toInt() and 0xFF
            val inicioDatos = pos + 27 + segmentos
            if (inicioDatos > b.size) break
            var datos = 0
            for (i in 0 until segmentos) datos += b[pos + 27 + i].toInt() and 0xFF
            if (inicioDatos + datos > b.size) break
            if (paginas == 0) {
                if (datos < 19 || ascii(b, inicioDatos, 8) != "OpusHead") return 0
                preSkip = ((b[inicioDatos + 11].toInt() and 0xFF) shl 8) or (b[inicioDatos + 10].toInt() and 0xFF)
            }
            if (granulo > ultimo) ultimo = granulo
            paginas++
            pos = inicioDatos + datos
        }
        if (preSkip < 0) return 0
        val muestras = ultimo - preSkip
        if (muestras <= 0 || muestras > MAX_MUESTRAS) return 0
        return (muestras * 1000 / TASA_GRANULO).toInt()
    }

    /** Los paquetes del flujo en orden (el primero es OpusHead, el segundo OpusTags); null si no se entiende. */
    fun paquetes(b: ByteArray): List<ByteArray>? {
        if (!esOggOpus(b)) return null
        val salida = mutableListOf<ByteArray>()
        var actual = SumideroEnMemoria()
        var pos = 0
        var paginas = 0
        while (pos + 27 <= b.size && paginas < MAX_PAGINAS) {
            if (!esCaptura(b, pos)) break
            val segmentos = b[pos + 26].toInt() and 0xFF
            val tabla = pos + 27
            var datos = tabla + segmentos
            if (datos > b.size) return null
            for (i in 0 until segmentos) {
                val largo = b[tabla + i].toInt() and 0xFF
                if (datos + largo > b.size) return null
                actual.write(b, datos, largo)
                datos += largo
                // Un segmento de menos de 255 cierra el paquete; uno de 255 sigue en el siguiente.
                if (largo < 255) {
                    salida.add(actual.toByteArray())
                    actual = SumideroEnMemoria()
                }
            }
            paginas++
            pos = datos
        }
        return salida.takeIf { it.size >= 2 }
    }

    /** Canales y pre-skip de la cabecera OpusHead. */
    fun cabecera(opusHead: ByteArray): Pair<Int, Int>? {
        if (opusHead.size < 19 || ascii(opusHead, 0, 8) != "OpusHead") return null
        val canales = opusHead[9].toInt() and 0xFF
        val preSkip = ((opusHead[11].toInt() and 0xFF) shl 8) or (opusHead[10].toInt() and 0xFF)
        return canales to preSkip
    }

    /** Muestras (a 48 kHz) de un paquete Opus segun su TOC (RFC 6716 §3.1), como `Ogg.muestrasDePaquete` de Android. */
    fun muestrasDePaquete(paquete: ByteArray): Int {
        if (paquete.isEmpty()) return 0
        val toc = paquete[0].toInt() and 0xFF
        val config = toc shr 3
        val duracionUs = when {
            config < 12 -> intArrayOf(10_000, 20_000, 40_000, 60_000)[config and 3]
            config < 16 -> intArrayOf(10_000, 20_000)[config and 1]
            else -> intArrayOf(2_500, 5_000, 10_000, 20_000)[config and 3]
        }
        val tramas = when (toc and 3) {
            0 -> 1
            1, 2 -> 2
            else -> if (paquete.size > 1) paquete[1].toInt() and 0x3F else 1
        }
        return (duracionUs.toLong() * tramas * TASA_GRANULO / 1_000_000).toInt()
    }
}

/**
 * El ciclo de una nota grabada: [empezar], [soltar] (envia) o [cancelar]. El
 * contador lee el microfono por muestreo; al llegar al tope se envia sola.
 *
 * **La persona impaciente** (docs/diseno-llamadas-grupo-y-directos.md §17):
 * arrancar el micro tarda —pide permiso, abre la linea— y mientras tanto la
 * persona puede haber soltado ya, o pulsar otra vez. Por eso el ciclo tiene
 * cuatro fases y en cada una solo vale una orden: un segundo [empezar] no hace
 * nada mientras no se este en reposo, y un [soltar] o un [cancelar] que llegan
 * mientras arranca se guardan y se cumplen en cuanto hay grabacion. Asi no
 * queda nunca un micro abierto sin dedo que lo sujete, ni salen dos notas de
 * una pulsacion. Todo el estado se toca en el hilo de la interfaz ([ambito]
 * es el de la composicion); lo que tarda va a IO.
 */
internal class ControlNotaVoz(
    private val ambito: CoroutineScope,
    private val alNota: (String, ByteArray) -> Unit,
    private val alAviso: (AvisoNota) -> Unit,
    /** Si una nota nueva debe ir en Codec2 por la malla (automático, §2 del diseño). */
    private val porMalla: () -> Boolean = { false },
    /** Envía una nota Codec2 por la malla: (duración ms, tramas). */
    private val alNotaMalla: (Int, ByteArray) -> Unit = { _, _ -> },
    /** Voz distorsionada hacia este contacto (docs/diseno-panico-y-voz.md §4.6): se mira al empezar cada nota. */
    private val distorsion: () -> Boolean = { false },
    /**
     * El tope (ms) de una nota en ESTE chat, o null para el de siempre. Lo
     * pone un grupo (docs/diseno-llamadas-grupo-y-directos.md §8.1 y §14.9):
     * al llegar, la nota se envia sola y, si se sigue manteniendo, empieza
     * otra. Se mira al empezar cada nota, fuera del hilo que pinta.
     */
    private val topeMs: () -> Int? = { null },
    /** Si tras cortar por el tope se puede empezar otra (no, mientras la anterior espera a que se confirme su coste). */
    private val encadenar: () -> Boolean = { true },
) {
    private enum class Fase { REPOSO, ARRANCANDO, GRABANDO, PARANDO }
    private enum class Orden { SOLTAR, CANCELAR }

    private var fase = Fase.REPOSO

    /** Lo que se pidio mientras el micro arrancaba: se cumple al empezar a grabar. */
    private var ordenPendiente: Orden? = null

    /** Si la grabación en curso es Codec2 para la malla (se decide al empezar). */
    private var grabandoMalla = false

    /** Esta grabacion tiene el tope de su chat (un grupo): al llegar, se encadena otra. */
    private var conTopePropio = false

    /** Esta grabacion la empezo el propio tope, no la persona. */
    private var encadenada = false

    /** El dedo sigue en el boton (lo dice [BotonMicrofono]). */
    var manteniendo = false

    var grabando by mutableStateOf(false)
        private set
    var milisegundos by mutableIntStateOf(0)
        private set
    var cancelando by mutableStateOf(false)
        private set

    /** El tope de la nota en curso si es el de su chat (para enseñarlo junto al contador); 0 si es el de siempre. */
    var topeEnCursoMs by mutableIntStateOf(0)
        private set
    private var contador: Job? = null

    fun empezar() = empezar(porTope = false)

    private fun empezar(porTope: Boolean) {
        if (fase != Fase.REPOSO) return
        fase = Fase.ARRANCANDO
        ordenPendiente = null
        encadenada = porTope
        ambito.launch {
            var arrancada = false
            var tope = MAX_SEGUNDOS_NOTA * 1000
            try {
                if (!Microfono.permiso()) {
                    alAviso(AvisoNota.SIN_PERMISO)
                    return@launch
                }
                // Automático: si el contacto va por radio y entiende Codec2, la
                // nota es Codec2 para la malla; si no, Opus como siempre.
                grabandoMalla = porMalla() && Microfono.codec2Disponible
                val distorsionada = distorsion()
                val propio = if (grabandoMalla) null else withContext(Dispatchers.IO) { runCatching { topeMs() }.getOrNull() }
                arrancada = if (grabandoMalla) Microfono.empezarCodec2(distorsionada) else Microfono.empezar(distorsionada)
                if (!arrancada) {
                    alAviso(AvisoNota.FALLO)
                    return@launch
                }
                // Una nota Codec2 por la malla se corta a 30 s (el aire es de
                // todos, §2.1); la de un grupo, al tope del grupo; una Opus
                // 1:1, al tope de siempre.
                conTopePropio = propio != null
                tope = if (grabandoMalla) 30_000 else propio ?: (MAX_SEGUNDOS_NOTA * 1000)
            } finally {
                // Sin micro, o con el chat cerrado a mitad: de vuelta al reposo.
                if (!arrancada) {
                    fase = Fase.REPOSO
                    ordenPendiente = null
                }
            }
            fase = Fase.GRABANDO
            grabando = true
            cancelando = false
            milisegundos = 0
            topeEnCursoMs = if (conTopePropio) tope else 0
            contador = ambito.launch {
                while (isActive) {
                    milisegundos = Microfono.milisegundos()
                    if (milisegundos >= tope) {
                        soltar(porTope = true)
                        break
                    }
                    delay(100)
                }
            }
            // Lo que la persona hizo mientras arrancaba. Si esta nota la
            // empezo el tope y ya solto, no hay nada que mandar: se descarta
            // en vez de avisar de una nota «demasiado corta» que nadie grabo.
            when (ordenPendiente) {
                Orden.SOLTAR -> if (encadenada) cancelar() else soltar()
                Orden.CANCELAR -> cancelar()
                null -> {}
            }
        }
    }

    fun soltar() = soltar(porTope = false)

    private fun soltar(porTope: Boolean) {
        when (fase) {
            Fase.ARRANCANDO -> {
                ordenPendiente = Orden.SOLTAR
                return
            }
            Fase.GRABANDO -> {}
            else -> return
        }
        val malla = grabandoMalla
        val durMs = milisegundos
        val reanudar = porTope && conTopePropio
        parar()
        ambito.launch {
            try {
                if (malla) {
                    // Codec2 por la malla: las tramas y la duración medida.
                    val tramas = withContext(Dispatchers.IO) { Microfono.pararCodec2() }
                    when {
                        tramas == null || tramas.isEmpty() -> alAviso(AvisoNota.FALLO)
                        durMs < MIN_MS -> alAviso(AvisoNota.CORTA)
                        else -> alNotaMalla(durMs, tramas)
                    }
                } else {
                    val bytes = withContext(Dispatchers.IO) { Microfono.parar() }
                    when {
                        bytes == null || bytes.isEmpty() -> alAviso(AvisoNota.FALLO)
                        duracionNotaMs(bytes) < MIN_MS -> alAviso(AvisoNota.CORTA)
                        else -> alNota(nombreNotaDeVoz(), bytes)
                    }
                }
            } finally {
                // Hasta aqui el micro era de esta nota: otra no podia empezar
                // (`Microfono.empezar` cancela lo que haya, y se la llevaria).
                fase = Fase.REPOSO
            }
            // §14.9: cortada por el tope y con el dedo aun puesto, empieza otra.
            if (reanudar && manteniendo && encadenar()) empezar(porTope = true)
        }
    }

    fun cancelar() {
        when (fase) {
            Fase.ARRANCANDO -> {
                ordenPendiente = Orden.CANCELAR
                return
            }
            Fase.GRABANDO -> {}
            else -> return
        }
        parar()
        ambito.launch {
            try {
                withContext(Dispatchers.IO) { Microfono.cancelar() }
            } finally {
                fase = Fase.REPOSO
            }
        }
    }

    fun marcarCancelando(valor: Boolean) {
        cancelando = valor
    }

    private fun parar() {
        contador?.cancel()
        contador = null
        fase = Fase.PARANDO
        grabando = false
        cancelando = false
        topeEnCursoMs = 0
    }
}

internal enum class AvisoNota { SIN_PERMISO, FALLO, CORTA }

/**
 * El boton del micro con los tres gestos de Android. Tocar (soltar antes del
 * umbral) va a [alTocar]; mantener graba; deslizar a la izquierda y soltar cancela.
 */
@Composable
internal fun BotonMicrofono(
    control: ControlNotaVoz,
    alTocar: () -> Unit,
    modifier: Modifier = Modifier,
    /** Voz distorsionada (docs/diseno-panico-y-voz.md §4.6): el icono cambia para saber con que voz sale. */
    distorsionada: Boolean = false,
) {
    val controlActual by rememberUpdatedState(control)
    val tocarActual by rememberUpdatedState(alTocar)
    val descripcion = stringResource(if (distorsionada) Res.string.cd_microfono_distorsion else Res.string.cd_hold_record)
    val ambito = rememberCoroutineScope()
    Box(
        // O97 (14-11): el botón redondo de la barra flotante, con el color de la app.
        modifier
            .size(52.dp)
            .shadow(3.dp, CircleShape)
            .clip(CircleShape)
            .background(if (control.grabando) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            .pointerInput(Unit) {
                val umbral = DESLIZAR_CANCELAR.toPx()
                awaitEachGesture {
                    val bajada = awaitFirstDown()
                    var empezado = false
                    var cancelado = false
                    controlActual.manteniendo = true
                    val arranque = ambito.launch {
                        delay(UMBRAL_PULSACION_MS)
                        empezado = true
                        controlActual.empezar()
                    }
                    while (true) {
                        val evento = awaitPointerEvent()
                        val cambio = evento.changes.firstOrNull { it.id == bajada.id } ?: break
                        val desplazado = bajada.position.x - cambio.position.x > umbral
                        if (empezado && desplazado != cancelado) {
                            cancelado = desplazado
                            controlActual.marcarCancelando(cancelado)
                        }
                        if (!cambio.pressed) break
                    }
                    arranque.cancel()
                    controlActual.manteniendo = false
                    when {
                        empezado && cancelado -> controlActual.cancelar()
                        empezado -> controlActual.soltar()
                        else -> tocarActual()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        IconoPc(
            if (distorsionada) Res.drawable.ic_microfono_distorsion else Res.drawable.ic_microfono,
            descripcion,
            tamano = 24.dp,
            color = if (control.grabando) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** El chip «voz distorsionada» de la barra de grabacion (docs/diseno-panico-y-voz.md §7.3). */
@Composable
internal fun ChipVozDistorsionada() {
    Row(
        Modifier
            .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconoPc(Res.drawable.ic_microfono_distorsion, stringResource(Res.string.voz_distorsion_chip), tamano = 14.dp, color = MaterialTheme.colorScheme.onTertiaryContainer)
        Text(stringResource(Res.string.voz_distorsion_chip), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
    }
}

/** «0:05», o «0:05 / 0:08» cuando la nota tiene el tope de su chat. */
internal fun contadorNota(milisegundos: Int, topeMs: Int): String =
    if (topeMs > 0) "${tiempo(milisegundos)} / ${tiempo(topeMs)}" else tiempo(milisegundos)

/** Punto rojo, contador y la pista de cancelar: lo que se ve mientras se mantiene el micro. */
@Composable
internal fun IndicadorGrabando(
    milisegundos: Int,
    cancelando: Boolean,
    modifier: Modifier = Modifier,
    distorsionada: Boolean = false,
    /** El tope de esta nota si es el de su chat (un grupo): se enseña junto al contador. 0 = el de siempre. */
    topeMs: Int = 0,
) {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            visible = !visible
            delay(500)
        }
    }
    // El chip de la voz distorsionada va ENCIMA de la fila: dentro aplastaba el texto.
    Column(modifier) {
    if (distorsionada) ChipVozDistorsionada()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(10.dp).background(if (visible) MaterialTheme.colorScheme.error else Color.Transparent, CircleShape))
        Text(contadorNota(milisegundos, topeMs), style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
        Column {
            Text(
                stringResource(if (cancelando) Res.string.voice_release_cancel else Res.string.voice_recording),
                style = MaterialTheme.typography.bodySmall,
                color = if (cancelando) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!cancelando) {
                Text(
                    stringResource(Res.string.voice_slide_cancel),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    }
}

/** La barra de manos libres (tocar el micro): punto, contador, descartar y enviar, como `BarraGrabacion` de Android. */
@Composable
internal fun BarraGrabacion(control: ControlNotaVoz, distorsionada: Boolean = false) {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            visible = !visible
            delay(500)
        }
    }
    // 2.22.1, como la barra de Android (§4.125): con la letra del sistema muy
    // grande «Grabando…» se partia por dentro de la palabra («Graban/do…»,
    // dibujado a ancho de iPhone con fontScale 2). El contador, la X y
    // «Enviar» no se parten nunca; lo unico que cede es «Grabando…», con
    // puntos suspensivos. Y con la voz distorsionada, su chip ENCIMA de la
    // fila, como en la de mantener pulsado (antes esta barra no lo enseñaba).
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
    if (distorsionada) ChipVozDistorsionada()
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(10.dp).background(if (visible) MaterialTheme.colorScheme.error else Color.Transparent, CircleShape))
        Text(contadorNota(control.milisegundos, control.topeEnCursoMs), style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
        Text(
            stringResource(Res.string.voice_recording),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { control.cancelar() }) { IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.cerrar)) }
        Button(onClick = { control.soltar() }) { Text(stringResource(Res.string.enviar), maxLines = 1, softWrap = false) }
    }
    }
}

/** Una sola nota suena a la vez en toda la app: la que tiene este id. */
internal object Reproduccion {
    var actual by mutableStateOf<String?>(null)
    var sonando by mutableStateOf(false)
    var posicionMs by mutableIntStateOf(0)
    var duracionMs by mutableIntStateOf(0)

    /** 1x, 1,5x o 2x: se recuerda entre notas, como en Android (quien escucha al doble lo quiere para todas). */
    var velocidad by mutableStateOf(1f)

    private val VELOCIDADES = listOf(1f, 1.5f, 2f)

    /** La siguiente del ciclo 1x → 1,5x → 2x → 1x. */
    fun siguienteVelocidad(): Float {
        val i = VELOCIDADES.indexOfFirst { kotlin.math.abs(it - velocidad) < 0.01f }
        return VELOCIDADES[(i + 1) % VELOCIDADES.size]
    }

    /**
     * Se llama con el id de la nota que acaba de terminar de sonar (no al
     * pausarla). Lo pone el chat de un grupo para que las notas seguidas
     * suenen una detras de otra (docs/diseno-llamadas-grupo-y-directos.md §14.9).
     */
    var alTerminar: ((String) -> Unit)? = null

    /**
     * Carga [bytes] en el altavoz y los hace sonar como la nota [id]. Es lo
     * que hace el boton de la burbuja, aqui para que tambien pueda empezarla
     * el encadenado. false si no se pudo cargar: no suena y no cambia nada.
     */
    suspend fun sonar(id: String, bytes: ByteArray, codec2: Boolean): Boolean {
        val listo = withContext(Dispatchers.IO) {
            runCatching {
                // Codec2 (`.c2`) o las Opus/AAC de siempre.
                val cargar = if (codec2) Altavoz::cargarCodec2 else Altavoz::cargar
                withTimeoutOrNull(20_000) { cargar(bytes) } ?: false
            }.getOrDefault(false)
        }
        if (!listo) return false
        actual = id
        duracionMs = Altavoz.duracionMs()
        posicionMs = 0
        Altavoz.reanudar()
        sonando = true
        return true
    }

    /**
     * Hace sonar PCM ya en memoria como [id]: la voz sintética de «Escuchar
     * la traducción» (docs/diseno-traduccion-chats.md §4.3). Comparte altavoz
     * con las notas: empezarla calla la nota que sonara, y al revés.
     */
    suspend fun sonarPcm(id: String, pcm: FloatArray, frecuencia: Int): Boolean {
        val listo = withContext(Dispatchers.IO) {
            runCatching { Altavoz.cargarPcm(pcm, frecuencia) }.getOrDefault(false)
        }
        if (!listo) return false
        actual = id
        duracionMs = Altavoz.duracionMs()
        posicionMs = 0
        Altavoz.reanudar()
        sonando = true
        return true
    }

    /** Calla lo que suene si es [id] (el «Parar» de la voz sintética). */
    fun parar(id: String) {
        if (actual != id) return
        Altavoz.pausar()
        sonando = false
        actual = null
        posicionMs = 0
    }
}

/**
 * La nota de voz (o cualquier audio) de un adjunto del chat: [BurbujaVoz] con
 * los bytes descifrados a memoria desde el cofre, como las fotos (nada en
 * claro en disco). Las notas propias llevan nombre generado y se ensena la
 * etiqueta traducida; un audio cualquiera, su nombre (O55). Una nota Codec2 de
 * la malla (`.c2`) se descodifica con Codec2 (docs/diseno-codec2-voip.md §2).
 */
@Composable
internal fun BurbujaNotaVoz(servicios: ServiciosEscritorio, a: AttachmentUi) {
    BurbujaVoz(
        id = a.id,
        etiqueta = if (esNotaDeVoz(a.name)) stringResource(Res.string.voice_note) else a.name,
        tamanoBytes = a.sizeBytes,
        codec2 = a.name.endsWith(".c2"),
        duracion = { duracionAudioMs(a.name, it) },
        cargar = {
            val s = SumideroEnMemoria()
            servicios.engine.copiarAdjuntoA(a.id, s)
            s.toByteArray()
        },
    )
}

/**
 * La burbuja de una nota de voz, la UNICA pieza (O90): play/pausa, la
 * [etiqueta], la duracion y, mientras suena, la barra de progreso con
 * «m:ss / m:ss» y la pastilla 1x/1,5x/2x. La usan el chat ([BurbujaNotaVoz],
 * con un adjunto del cofre) y los canales (PantallaCanales.kt, con los bytes
 * que ya trae la publicacion). [cargar] da los bytes, fuera del hilo que
 * pinta; [duracion] los mide. Suena por el [Altavoz] y comparte
 * [Reproduccion]: una sola nota a la vez en toda la app, la que tiene [id].
 */
@Composable
internal fun BurbujaVoz(
    id: String,
    etiqueta: String,
    tamanoBytes: Long,
    codec2: Boolean = false,
    duracion: (ByteArray) -> Int,
    cargar: suspend () -> ByteArray?,
) {
    val ambito = rememberCoroutineScope()
    var cargando by remember(id) { mutableStateOf(false) }
    var noSuena by remember(id) { mutableStateOf(false) }
    val leer by rememberUpdatedState(cargar)
    val medir by rememberUpdatedState(duracion)
    val duracionMs by produceState<Int?>(null, id) {
        value = withContext(Dispatchers.IO) {
            runCatching { leer()?.let { medir(it) } }.getOrNull()
        }
    }
    val esEsta = Reproduccion.actual == id
    LaunchedEffect(esEsta, Reproduccion.sonando) {
        while (esEsta && Reproduccion.sonando) {
            Reproduccion.posicionMs = Altavoz.posicionMs()
            if (!Altavoz.sonando()) {
                Reproduccion.sonando = false
                Reproduccion.posicionMs = 0
                // Ha terminado sola (una pausa no pasa por aqui): si el chat
                // encadena, que suene la siguiente.
                runCatching { Reproduccion.alTerminar?.invoke(id) }
            }
            delay(200)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            enabled = !cargando && Altavoz.disponible,
            onClick = {
                if (esEsta) {
                    if (Reproduccion.sonando) {
                        Altavoz.pausar()
                        Reproduccion.sonando = false
                    } else {
                        Altavoz.reanudar()
                        Reproduccion.sonando = true
                    }
                } else {
                    cargando = true
                    ambito.launch {
                        val bytes = withContext(Dispatchers.IO) { runCatching { leer() }.getOrNull() }
                        val listo = bytes != null && Reproduccion.sonar(id, bytes, codec2)
                        cargando = false
                        noSuena = !listo
                    }
                }
            },
        ) {
            val sonandoAhora = esEsta && Reproduccion.sonando
            IconoPc(
                if (sonandoAhora) Res.drawable.ic_pausa else Res.drawable.ic_reproducir,
                stringResource(if (sonandoAhora) Res.string.cd_pause else Res.string.cd_play),
            )
        }
        Column(Modifier.widthIn(min = 140.dp, max = 200.dp)) {
            Text(text = etiqueta, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            if (esEsta && Reproduccion.duracionMs > 0) {
                LinearProgressIndicator(
                    progress = { (Reproduccion.posicionMs.toFloat() / Reproduccion.duracionMs).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${tiempo(Reproduccion.posicionMs)} / ${tiempo(Reproduccion.duracionMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (Altavoz.velocidadDisponible) {
                        Spacer(Modifier.weight(1f))
                        // La pastilla de Android (O72): solo con una nota cargada,
                        // que fuera de ahi no tendria sobre que actuar.
                        val descVelocidad = stringResource(Res.string.voz_velocidad)
                        Text(
                            text = if (Reproduccion.velocidad == 1f) "1x"
                            else if (Reproduccion.velocidad == 1.5f) "1,5x" else "2x",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val v = Reproduccion.siguienteVelocidad()
                                    Reproduccion.velocidad = v
                                    // El PC estira el PCM: fuera del hilo que pinta.
                                    ambito.launch {
                                        val ok = withContext(Dispatchers.IO) { runCatching { Altavoz.ponerVelocidad(v) }.getOrDefault(false) }
                                        // Si no se pudo, a 1x en vez de mentir (Android hace lo mismo).
                                        if (!ok && Reproduccion.velocidad == v) {
                                            Reproduccion.velocidad = 1f
                                            withContext(Dispatchers.IO) { runCatching { Altavoz.ponerVelocidad(1f) } }
                                        }
                                    }
                                }
                                .semantics { contentDescription = descVelocidad }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            } else {
                Text(
                    duracionMs?.takeIf { it > 0 }?.let { tiempo(it) } ?: tamano(tamanoBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (noSuena) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
