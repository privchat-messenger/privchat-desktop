package es.secureaudit.privchat.escritorio.app

import io.github.jaredmdobson.concentus.OpusDecoder
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine
import kotlin.math.sqrt

/**
 * El micrófono «El del sistema» (ninguno elegido en Ajustes → Privacidad → Llamadas) **se abre de verdad**.
 *
 * Fallo del 28-11-2026, encontrado en una prueba real: en Windows, con «El del sistema», «Emitir en directo»
 * decía «No hay micrófono disponible en este aparato» y las llamadas mandaban silencio. Se pedía la línea con
 * `AudioSystem.getTargetDataLine(FORMATO, null)`, y con `null` Java se la pide al mezclador por defecto, que en
 * Windows es el de salida y no tiene entradas.
 *
 * Con el micrófono de verdad de esta máquina (no hay doble de prueba: lo que falló fue Java Sound con los aparatos
 * de verdad). En una máquina sin ninguna entrada de audio (el Mac, una máquina de integración) no hay nada
 * que comprobar y la prueba se salta.
 */
class MicrofonoDelSistemaPcTest {
    private val formato = AudioFormat(16_000f, 16, 1, true, false)

    @Test
    fun sinMicrofonoElegidoSeAbreElDelSistema() {
        assumeTrue(
            "esta máquina no tiene ninguna entrada de audio a 16 kHz",
            AudioSystem.isLineSupported(DataLine.Info(TargetDataLine::class.java, formato)),
        )
        val elegido = DispositivosLlamada.microfono
        DispositivosLlamada.microfono = null                      // «El del sistema»
        val medios = MediosLlamadaJvm()
        try {
            assertTrue("con «El del sistema», hayMicrofono() tiene que decir que sí", medios.hayMicrofono())
            val tramas = CopyOnWriteArrayList<ByteArray>()
            medios.empezar(false, { tramas.add(it) }, { null })   // como una llamada 1:1
            Thread.sleep(2_000)
            val abierto = medios.microAbierto
            medios.parar()
            // Lo que salió, descodificado: no se exige (un micro silenciado en el sistema da ceros), se apunta.
            val dec = OpusDecoder(16_000, 1)
            val pcm = ShortArray(320)
            var suma = 0.0
            var n = 0L
            for (t in tramas) {
                val k = dec.decode(t, 0, t.size, pcm, 0, 320, false)
                for (i in 0 until k) { suma += pcm[i].toDouble() * pcm[i]; n++ }
            }
            println("METRICA microfono.del_sistema.abierto = $abierto · tramas en 2 s = ${tramas.size} · rms = ${if (n > 0) sqrt(suma / n).toInt() else 0}")
            assertTrue("con «El del sistema» el micrófono tiene que abrirse: si no, la llamada manda silencio", abierto)
            assertTrue("y tienen que salir tramas al paso de 20 ms (salieron ${tramas.size} en 2 s)", tramas.size in 60..110)
        } finally {
            medios.parar()
            DispositivosLlamada.microfono = elegido
        }
    }

    @Test
    fun conElMicrofonoElegidoPorSuNombreSigueAbriendoEse() {
        val micros = DispositivosLlamada.microfonos()
        assumeTrue("esta máquina no tiene ningún micrófono que elegir", micros.isNotEmpty())
        val elegido = DispositivosLlamada.microfono
        DispositivosLlamada.microfono = micros.first()
        val medios = MediosLlamadaJvm()
        try {
            assertTrue(medios.hayMicrofono())
            medios.empezar(false, {}, { null })
            Thread.sleep(700)
            assertTrue("con el micrófono elegido por su nombre se abre, como antes", medios.microAbierto)
        } finally {
            medios.parar()
            DispositivosLlamada.microfono = elegido
        }
    }
}
