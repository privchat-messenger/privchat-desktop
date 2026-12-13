package es.secureaudit.privchat.escritorio.app

import io.github.jaredmdobson.concentus.OpusApplication
import io.github.jaredmdobson.concentus.OpusEncoder
import javafx.application.Platform
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.sin
import kotlin.system.exitProcess

/**
 * Comprobacion del paquete ya construido, con SU Java recortado (el de
 * jpackage): que estan los modulos que piden el video y las notas de voz.
 * Las pruebas de Gradle corren con el JDK entero y no lo verian; esto se
 * lanza con el java de runtime/bin del paquete y los jar de app como classpath y un MP4 cualquiera.
 * No lo usa la aplicacion.
 */
object ProbarMedios {
    @JvmStatic
    fun main(args: Array<String>) {
        val mp4 = File(args.firstOrNull() ?: error("uso: ProbarMedios <video.mp4>")).readBytes()
        // Notas de voz: codificar, meter en Ogg, leer y decodificar.
        val codificador = OpusEncoder(16_000, 1, OpusApplication.OPUS_APPLICATION_VOIP)
        val muxer = MuxerOgg()
        val trama = ShortArray(320) { (sin(2 * PI * 440 * it / 16_000.0) * 8_000).toInt().toShort() }
        val salida = ByteArray(1500)
        repeat(50) { muxer.paquete(salida.copyOf(codificador.encode(trama, 0, 320, salida, 0, salida.size))) }
        val nota = muxer.cerrar()
        println("nota de voz: ${duracionNotaMs(nota)} ms, altavoz=${Altavoz.cargar(nota)}")
        // Video: servidor local y JavaFX Media.
        println("javafx=$javaFxListo")
        val (clave, url) = ServidorLocal.publicar(mp4, "prueba.mp4")
        val listo = CountDownLatch(1)
        var resultado = "sin respuesta"
        Platform.runLater {
            val j = MediaPlayer(Media(url))
            j.setOnReady { resultado = "video listo, ${j.media.duration.toMillis().toInt()} ms"; listo.countDown() }
            j.setOnError { resultado = "ERROR ${j.error?.message}"; listo.countDown() }
        }
        listo.await(20, TimeUnit.SECONDS)
        ServidorLocal.retirar(clave)
        println(resultado)
        exitProcess(if (resultado.startsWith("video listo")) 0 else 1)
    }
}
