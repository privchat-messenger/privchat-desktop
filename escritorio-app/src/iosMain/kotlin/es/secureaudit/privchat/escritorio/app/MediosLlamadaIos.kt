@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.audio.DistorsionVoz
import es.secureaudit.privchat.escritorio.CodecsLlamadaIos
import es.secureaudit.privchat.escritorio.CodificadorOpusLlamada
import es.secureaudit.privchat.escritorio.DecodificadorOpusLlamada
import es.secureaudit.privchat.llamada.DescodificadorVoz
import es.secureaudit.privchat.llamada.MediosLlamada
import kotlinx.cinterop.get
import kotlinx.cinterop.set
import kotlinx.cinterop.value
import platform.AVFAudio.AVAudioConverter
import platform.AVFAudio.AVAudioConverterInputStatus_HaveData
import platform.AVFAudio.AVAudioConverterInputStatus_NoDataNow
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioFormat
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVAudioPCMFormatInt16
import platform.AVFAudio.AVAudioPlayerNode
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionAllowBluetooth
import platform.AVFAudio.AVAudioSessionPortBuiltInReceiver
import platform.AVFAudio.AVAudioSessionPortBuiltInSpeaker
import platform.AVFAudio.AVAudioSessionPortDescription
import platform.AVFAudio.currentRoute
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionModeVoiceChat
import platform.AVFAudio.AVAudioSessionPortOverrideNone
import platform.AVFAudio.AVAudioSessionPortOverrideSpeaker
import platform.AVFAudio.inputAvailable
import platform.AVFAudio.setActive

/**
 * Micro y altavoz de una llamada en el iPhone (docs/diseno-videollamadas.md §15.4).
 *
 * - `AVAudioSession` en `playAndRecord` / **`voiceChat`** y el nodo de entrada
 *   de `AVAudioEngine` con el **procesado de voz** del sistema (cancelación de
 *   eco, supresión de ruido): lo que en Android hace `VOICE_COMMUNICATION`.
 *   Nada de CallKit: la llamada no entra en el registro de llamadas (§15.1).
 * - **Micro**: lo que dé el aparato, pasado a 16 kHz mono con
 *   `AVAudioConverter`, en tramas de 20 ms, la `DistorsionVoz` si toca, y el
 *   Opus de Apple a 12 kbit/s de **tasa constante** (30 B siempre). Silenciado
 *   codifica ceros: la tasa no sigue al habla.
 * - **Altavoz**: un `AVAudioPlayerNode` con cuatro tramas en cola; cada una que
 *   acaba pide la siguiente al búfer (o silencio si no llegó).
 */
class MediosLlamadaIos : MediosLlamada {
    private companion object {
        const val TAG = "MediosLlamadaIos"
        const val EN_COLA = 4
    }

    private val motor = AVAudioEngine()
    private val jugador = AVAudioPlayerNode()
    private val formatoPcm = AVAudioFormat(commonFormat = AVAudioPCMFormatInt16, sampleRate = 16_000.0, channels = 1u, interleaved = true)
    private val formatoJugador = AVAudioFormat(standardFormatWithSampleRate = 16_000.0, channels = 1u)

    @kotlin.concurrent.Volatile private var vivo = false
    @kotlin.concurrent.Volatile private var silenciado = false
    @kotlin.concurrent.Volatile private var filtro: DistorsionVoz? = null
    private var cod: CodificadorOpusLlamada? = null
    private var dec: DecodificadorOpusLlamada? = null
    private var cola = ByteArray(0)
    @kotlin.concurrent.Volatile private var sinMicro = false

    override fun empezar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarTrama: () -> ByteArray?) {
        // Una llamada: una voz, un descodificador.
        val d = DecodificadorOpusLlamada().also { dec = it }
        arrancar(distorsion, alTrama) { d.descodificar(sacarTrama()) }
    }

    /**
     * Una sala (docs/diseno-llamadas-grupo-y-directos.md §5.5): el micro, con
     * el procesado de voz del sistema, es el mismo; el altavoz pide cada 20 ms
     * el PCM ya mezclado de todas las voces.
     */
    override fun empezarMezcla(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarPcm: () -> ShortArray): Boolean {
        val bytes = ByteArray(CodecsLlamadaIos.MUESTRAS * 2)
        arrancar(distorsion, alTrama) {
            val pcm = sacarPcm()
            for (i in 0 until CodecsLlamadaIos.MUESTRAS) {
                val s = if (i < pcm.size) pcm[i].toInt() else 0
                bytes[2 * i] = s.toByte()
                bytes[2 * i + 1] = (s shr 8).toByte()
            }
            bytes
        }
        return true
    }

    /**
     * Una sala **solo para escuchar** (un oyente): el altavoz, igual; el
     * micrófono no se abre (ni se toca la entrada del motor) y no sale ninguna trama.
     */
    override fun empezarEscucha(sacarPcm: () -> ShortArray): Boolean {
        val bytes = ByteArray(CodecsLlamadaIos.MUESTRAS * 2)
        arrancar(false, {}, conMicro = false) {
            val pcm = sacarPcm()
            for (i in 0 until CodecsLlamadaIos.MUESTRAS) {
                val s = if (i < pcm.size) pcm[i].toInt() else 0
                bytes[2 * i] = s.toByte()
                bytes[2 * i + 1] = (s shr 8).toByte()
            }
            bytes
        }
        return true
    }

    /** Si hay entrada de audio (en el simulador de un Mac sin micro, no). */
    override fun hayMicrofono(): Boolean = runCatching { AVAudioSession.sharedInstance().inputAvailable }.getOrDefault(true)

    /** El Opus de Apple para una voz: cada voz de una sala lleva el suyo. */
    override fun descodificador(): DescodificadorVoz = object : DescodificadorVoz {
        private val d = DecodificadorOpusLlamada()
        private val pcm = ShortArray(CodecsLlamadaIos.MUESTRAS)
        override fun descodificar(trama: ByteArray?): ShortArray {
            val bytes = d.descodificar(trama)
            for (i in 0 until CodecsLlamadaIos.MUESTRAS) {
                pcm[i] = if (2 * i + 1 < bytes.size) ((bytes[2 * i].toInt() and 0xff) or (bytes[2 * i + 1].toInt() shl 8)).toShort() else 0
            }
            return pcm
        }

        override fun cerrar() = d.cerrar()
    }

    /**
     * Abre el micro y el altavoz. [siguientePcm] da los 20 ms que tocan (640 bytes, 16 bits) cada vez que el altavoz los pide.
     * Con [conMicro] a false (quien solo escucha en una sala) no se toca la entrada ni se manda nada.
     */
    private fun arrancar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, conMicro: Boolean = true, siguientePcm: () -> ByteArray) {
        val sesion = AVAudioSession.sharedInstance()
        sesion.setCategory(AVAudioSessionCategoryPlayAndRecord, mode = AVAudioSessionModeVoiceChat, options = AVAudioSessionCategoryOptionAllowBluetooth, error = null)
        sesion.setActive(true, error = null)
        val c = CodificadorOpusLlamada().also { cod = it }
        filtro = if (distorsion) DistorsionVoz.alAzar() else null
        vivo = true

        // Sin entrada de audio (el simulador de un Mac sin micro, u otra app
        // con el micro cogido) instalar el grifo lanza una excepción de
        // Objective-C que tumba la app: se mira antes y, si no hay, se manda
        // silencio a la misma cadencia (la tasa no cambia: §15.1).
        // Ni siquiera se toca `inputNode` si no hay entrada: con solo pedirlo,
        // el motor intenta abrir la entrada al arrancar.
        val hayMicro = conMicro && AVAudioSession.sharedInstance().inputAvailable
        val entrada = if (hayMicro) motor.inputNode else null
        if (entrada != null) runCatching { entrada.setVoiceProcessingEnabled(true, error = null) }
        val formatoEntrada = entrada?.outputFormatForBus(0u)
        if (entrada != null && formatoEntrada != null && formatoEntrada.sampleRate > 0.0 && formatoEntrada.channelCount > 0u) {
            val conversor = AVAudioConverter(fromFormat = formatoEntrada, toFormat = formatoPcm)
            entrada.installTapOnBus(0u, bufferSize = 1024u, format = formatoEntrada) { buf, _ ->
                if (buf == null || !vivo) return@installTapOnBus
                runCatching { alMicro(buf, conversor, formatoEntrada.sampleRate, c, alTrama) }
                    .onFailure { Registro.w(TAG, "Micro de la llamada", it) }
            }
        } else if (!conMicro) {
            // Solo escuchar: ni grifo que quitar al parar, ni silencio que mandar.
            sinMicro = true
        } else {
            Registro.w(TAG, "Sin micro: la llamada manda silencio")
            sinMicro = true
            platform.darwin.dispatch_async(platform.darwin.dispatch_get_global_queue(0, 0u)) {
                val silencio = ByteArray(CodecsLlamadaIos.MUESTRAS * 2)
                val reloj = kotlin.time.TimeSource.Monotonic.markNow()
                var siguienteMs = 0L
                while (vivo) {
                    runCatching { c.codificar(silencio)?.let(alTrama) }
                    siguienteMs += 20
                    val espera = siguienteMs - reloj.elapsedNow().inWholeMilliseconds
                    if (espera > 0) platform.posix.usleep((espera * 1000).toUInt()) else siguienteMs = reloj.elapsedNow().inWholeMilliseconds
                }
            }
        }

        motor.attachNode(jugador)
        motor.connect(jugador, to = motor.mainMixerNode, format = formatoJugador)
        motor.prepare()
        if (!motor.startAndReturnError(null)) {
            Registro.w(TAG, "No arranca el audio de la llamada")
        }
        jugador.play()
        repeat(EN_COLA) { programar(siguientePcm) }
    }

    private fun alMicro(buf: AVAudioPCMBuffer, conversor: AVAudioConverter, tasa: Double, c: CodificadorOpusLlamada, alTrama: (ByteArray) -> Unit) {
        val capacidad = (buf.frameLength.toDouble() * 16_000.0 / tasa).toInt() + 64
        val salida = AVAudioPCMBuffer(pCMFormat = formatoPcm, frameCapacity = capacidad.toUInt()) ?: return
        var dado = false
        conversor.convertToBuffer(salida, error = null) { _, estado ->
            if (dado) {
                estado?.set(0, AVAudioConverterInputStatus_NoDataNow)
                null
            } else {
                dado = true
                estado?.set(0, AVAudioConverterInputStatus_HaveData)
                buf
            }
        }
        val n = salida.frameLength.toInt()
        val muestras = salida.int16ChannelData?.get(0) ?: return
        val bytes = ByteArray(n * 2)
        for (i in 0 until n) {
            val s = if (silenciado) 0 else muestras[i].toInt()
            bytes[2 * i] = s.toByte()
            bytes[2 * i + 1] = (s shr 8).toByte()
        }
        cola += filtro?.empujar(bytes) ?: bytes
        val trama = CodecsLlamadaIos.MUESTRAS * 2
        while (cola.size >= trama) {
            val t = cola.copyOfRange(0, trama)
            cola = cola.copyOfRange(trama, cola.size)
            c.codificar(t)?.let(alTrama)
        }
    }

    /** Los 20 ms que tocan, a la cola del altavoz; al acabar de sonar, los siguientes. */
    private fun programar(siguientePcm: () -> ByteArray) {
        if (!vivo) return
        val pcm = runCatching { siguientePcm() }.getOrNull()?.takeIf { it.size >= CodecsLlamadaIos.MUESTRAS * 2 }
            ?: ByteArray(CodecsLlamadaIos.MUESTRAS * 2)
        val buf = AVAudioPCMBuffer(pCMFormat = formatoJugador, frameCapacity = CodecsLlamadaIos.MUESTRAS.toUInt()) ?: return
        val canal = buf.floatChannelData?.get(0) ?: return
        for (i in 0 until CodecsLlamadaIos.MUESTRAS) {
            val s = ((pcm[2 * i].toInt() and 0xff) or (pcm[2 * i + 1].toInt() shl 8)).toShort()
            canal[i] = s / 32768f
        }
        buf.frameLength = CodecsLlamadaIos.MUESTRAS.toUInt()
        jugador.scheduleBuffer(buf) { if (vivo) programar(siguientePcm) }
    }

    override fun silenciar(si: Boolean) {
        silenciado = si
    }

    override fun distorsion(si: Boolean) {
        filtro = if (si) DistorsionVoz.alAzar() else null
    }

    override fun altavoz(si: Boolean) {
        runCatching {
            AVAudioSession.sharedInstance().overrideOutputAudioPort(
                if (si) AVAudioSessionPortOverrideSpeaker else AVAudioSessionPortOverrideNone, error = null,
            )
        }
    }

    /** Con auriculares (cable o Bluetooth) la ruta no es la del propio teléfono: se respeta. */
    override fun altavozAlEmpezarVideo(): Boolean =
        AVAudioSession.sharedInstance().currentRoute.outputs.all {
            val tipo = (it as AVAudioSessionPortDescription).portType
            tipo == AVAudioSessionPortBuiltInReceiver || tipo == AVAudioSessionPortBuiltInSpeaker
        }

    override fun parar() {
        vivo = false
        if (!sinMicro) runCatching { motor.inputNode.removeTapOnBus(0u) }
        runCatching { jugador.stop() }
        runCatching { motor.stop() }
        altavoz(false) // Si no, la siguiente llamada de voz podría empezar en altavoz.
        runCatching { AVAudioSession.sharedInstance().setActive(false, error = null) }
        cod?.cerrar(); cod = null
        dec?.cerrar(); dec = null
    }
}
