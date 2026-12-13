package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.audio.DistorsionVoz
import es.secureaudit.privchat.llamada.DescodificadorVoz
import es.secureaudit.privchat.llamada.MediosLlamada
import io.github.jaredmdobson.concentus.OpusApplication
import io.github.jaredmdobson.concentus.OpusDecoder
import io.github.jaredmdobson.concentus.OpusEncoder
import io.github.jaredmdobson.concentus.OpusSignal
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Mixer
import javax.sound.sampled.SourceDataLine
import javax.sound.sampled.TargetDataLine
import kotlin.concurrent.thread

/**
 * Micro y altavoz de una llamada en el PC (docs/diseno-videollamadas.md §15.4).
 *
 * - **Micro**: `TargetDataLine` a 16 kHz mono, tramas de 20 ms, Opus de
 *   Concentus a **12 kbit/s CBR, sin DTX** (30 B por trama siempre). Con el
 *   micro silenciado se codifican ceros: la tasa no sigue al habla (§15.1).
 *   Si el contacto tiene «Voz distorsionada», la `DistorsionVoz` de las notas
 *   va entre la línea y el códec, con factores al azar para toda la llamada
 *   (§15.6).
 * - **Altavoz**: `SourceDataLine` a 16 kHz; cada 20 ms una trama del búfer o,
 *   si no la hay, la ocultación de pérdidas del propio Opus. La escritura a la
 *   línea es la que marca el paso.
 *
 * Sin cancelación de eco en la v1: la pantalla de llamada recomienda
 * auriculares (§15.4).
 *
 * **Sin micro** (un PC sin entrada de audio, como el Mac alquilado de las
 * pruebas; decisión del usuario del 08-11-2026): se llama igual, como en el
 * iPhone. Se oye y se ve al otro, y en lugar de la voz se mandan tramas de
 * silencio al mismo ritmo de 20 ms, así que por el cable no se distingue de
 * tener el micro silenciado.
 */
class MediosLlamadaJvm : MediosLlamada {
    private companion object {
        const val TAG = "MediosLlamadaJvm"
        const val MUESTRAS = 320
        val FORMATO = AudioFormat(16_000f, 16, 1, true, false)
    }

    @Volatile private var vivo = false
    @Volatile private var silenciado = false
    @Volatile private var filtro: DistorsionVoz? = null
    private var micro: TargetDataLine? = null
    private var altavoz: SourceDataLine? = null

    override fun empezar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarTrama: () -> ByteArray?) {
        arrancar(distorsion, alTrama) {
            // Una llamada: una voz, un descodificador. Sin trama, la ocultación de pérdidas de Opus.
            val dec = descodificador()
            return@arrancar { dec.descodificar(sacarTrama()) }
        }
    }

    /**
     * Una sala (docs/diseno-llamadas-grupo-y-directos.md §5.5): el micro es el
     * mismo; el altavoz pide cada 20 ms el PCM ya mezclado de todas las voces.
     */
    override fun empezarMezcla(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarPcm: () -> ShortArray): Boolean {
        arrancar(distorsion, alTrama) { sacarPcm }
        return true
    }

    /**
     * Una sala **solo para escuchar** (un oyente): el altavoz, igual; el
     * micrófono no se abre y no sale ninguna trama.
     */
    override fun empezarEscucha(sacarPcm: () -> ShortArray): Boolean {
        arrancar(false, {}, conMicro = false) { sacarPcm }
        return true
    }

    /** Si hay un micrófono que abrir (el elegido en Ajustes, o el del sistema). No lo abre. */
    override fun hayMicrofono(): Boolean = runCatching {
        lineaDelMicro(DispositivosLlamada.mezclador(DispositivosLlamada.microfono, TargetDataLine::class.java))
        true
    }.getOrDefault(false)

    /**
     * La línea del micrófono: la del mezclador elegido o, sin ninguno elegido («El del sistema»), **la que dé el
     * sistema**. No vale `getTargetDataLine(FORMATO, null)`: con `null` Java no busca un micrófono, pide la línea al
     * mezclador por defecto, que en Windows es el de SALIDA («Controlador primario de sonido») y no tiene entradas;
     * lanzaba «Line unsupported» y la llamada mandaba silencio (y el directo decía que no había micrófono). Sin
     * mezclador, `getTargetDataLine(FORMATO)` recorre los mezcladores hasta el primero que da la línea: en Linux y en
     * macOS ese es el mismo de antes (el primero ya da entradas).
     */
    private fun lineaDelMicro(entrada: Mixer.Info?): TargetDataLine =
        if (entrada != null) AudioSystem.getTargetDataLine(FORMATO, entrada) else AudioSystem.getTargetDataLine(FORMATO)

    /** Para las pruebas: si el micrófono está abierto ahora mismo (sin él, se manda silencio). */
    internal val microAbierto: Boolean get() = micro != null

    /** El Opus de Concentus para una voz: cada voz de una sala lleva el suyo. */
    override fun descodificador(): DescodificadorVoz = object : DescodificadorVoz {
        private val dec = OpusDecoder(16_000, 1)
        private val pcm = ShortArray(MUESTRAS)
        override fun descodificar(trama: ByteArray?): ShortArray {
            val n = if (trama != null) dec.decode(trama, 0, trama.size, pcm, 0, MUESTRAS, false) else dec.decode(null, 0, 0, pcm, 0, MUESTRAS, false)
            if (n < MUESTRAS) pcm.fill(0, n.coerceAtLeast(0), MUESTRAS)
            return pcm
        }
    }

    /**
     * Abre el micro y el altavoz. [fuente] se llama en el hilo del altavoz y da de dónde saca cada trama de 20 ms.
     * Con [conMicro] a false (quien solo escucha en una sala) el micro ni se abre ni hay hilo que mande tramas.
     */
    private fun arrancar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, conMicro: Boolean = true, fuente: () -> (() -> ShortArray)) {
        // El altavoz y el micro elegidos en Ajustes (null o desaparecidos: los
        // del sistema).
        val salida = DispositivosLlamada.mezclador(DispositivosLlamada.altavoz, SourceDataLine::class.java)
        val entrada = DispositivosLlamada.mezclador(DispositivosLlamada.microfono, TargetDataLine::class.java)
        val a = AudioSystem.getSourceDataLine(FORMATO, salida).apply { open(FORMATO, MUESTRAS * 2 * 8); start() }
        // Sin micro (o sin permiso para abrirlo), silencio: ver la cabecera.
        val m = if (!conMicro) null else runCatching {
            lineaDelMicro(entrada).apply { open(FORMATO, MUESTRAS * 2 * 8); start() }
        }.onFailure { Registro.w(TAG, "Sin micro: la llamada manda silencio", it) }.getOrNull()
        micro = m
        altavoz = a
        filtro = if (distorsion) DistorsionVoz.alAzar() else null
        vivo = true

        if (conMicro) thread(name = "privchat-llamada-micro", isDaemon = true) {
            val cod = OpusEncoder(16_000, 1, OpusApplication.OPUS_APPLICATION_VOIP).apply {
                setBitrate(12_000)
                setUseVBR(false)
                setUseDTX(false)
                setSignalType(OpusSignal.OPUS_SIGNAL_VOICE)
            }
            val bruto = ByteArray(MUESTRAS * 2)
            val muestras = ShortArray(MUESTRAS)
            val salida = ByteArray(256)
            var cola = ByteArray(0)
            // Sin micro, el reloj marca el paso que daría la línea: una trama
            // cada 20 ms contados desde el principio, sin acumular retraso.
            val inicio = System.nanoTime()
            var tramas = 0L
            runCatching {
                while (vivo) {
                    if (m != null) {
                        var leidos = 0
                        while (leidos < bruto.size && vivo) {
                            val n = m.read(bruto, leidos, bruto.size - leidos)
                            if (n <= 0) break
                            leidos += n
                        }
                        if (leidos < bruto.size) break
                    } else {
                        tramas++
                        val espera = (inicio + tramas * 20_000_000L - System.nanoTime()) / 1_000_000L
                        if (espera > 0) Thread.sleep(espera)
                        if (!vivo) break
                        bruto.fill(0)
                    }
                    if (silenciado) bruto.fill(0)
                    val f = filtro
                    cola += f?.empujar(bruto) ?: bruto
                    // El filtro devuelve lo que tenga listo (48 ms de retardo):
                    // se codifican tramas enteras de la cola.
                    while (cola.size >= MUESTRAS * 2) {
                        for (i in 0 until MUESTRAS) {
                            muestras[i] = ((cola[2 * i].toInt() and 0xFF) or (cola[2 * i + 1].toInt() shl 8)).toShort()
                        }
                        cola = cola.copyOfRange(MUESTRAS * 2, cola.size)
                        val n = cod.encode(muestras, 0, MUESTRAS, salida, 0, salida.size)
                        if (n > 0) alTrama(salida.copyOf(n))
                    }
                }
            }.onFailure { Registro.w(TAG, "Micro de la llamada caído", it) }
        }

        thread(name = "privchat-llamada-altavoz", isDaemon = true) {
            val bytes = ByteArray(MUESTRAS * 2)
            runCatching {
                val siguiente = fuente()
                while (vivo) {
                    val pcm = siguiente()
                    for (i in 0 until MUESTRAS) {
                        val s = if (i < pcm.size) pcm[i].toInt() else 0
                        bytes[2 * i] = s.toByte()
                        bytes[2 * i + 1] = (s shr 8).toByte()
                    }
                    a.write(bytes, 0, bytes.size)
                }
            }.onFailure { Registro.w(TAG, "Altavoz de la llamada caído", it) }
        }
    }

    override fun silenciar(si: Boolean) {
        silenciado = si
    }

    override fun distorsion(si: Boolean) {
        filtro = if (si) DistorsionVoz.alAzar() else null
    }

    override fun parar() {
        vivo = false
        runCatching { micro?.stop(); micro?.close() }
        runCatching { altavoz?.stop(); altavoz?.close() }
        micro = null
        altavoz = null
    }
}
