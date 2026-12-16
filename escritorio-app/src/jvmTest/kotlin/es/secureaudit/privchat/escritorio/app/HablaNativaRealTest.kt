package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.traduccion.ModelosConocidos
import es.secureaudit.privchat.escritorio.motorHabla
import es.secureaudit.privchat.escritorio.motorVoz
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.sqrt

/**
 * La nativa de «Escuchar la traducción» de **esta plataforma**, de verdad y
 * sin red ni pantalla (docs/diseno-traduccion-chats.md §14.4): el mismo camino
 * que la app — `motorHabla()` busca la biblioteca del paquete y la JNI
 * sintetiza a PCM en memoria.
 *
 * - Windows y macOS: las voces del sistema; no hace falta nada.
 * - Linux: Supertonic-3; hace falta la carpeta del modelo
 *   (`PRIVCHAT_HABLA_MODELO=<sherpa-onnx-supertonic-3-tts-int8-2026-05-11>`).
 *
 * Con `PRIVCHAT_VOZ_MODELOS=<carpeta con los ggml de Whisper>` cierra la
 * vuelta: lo sintetizado se transcribe con la nativa de voz y tiene que decir
 * lo mismo. Es la prueba de que lo que suena se entiende, no solo de que hay
 * muestras.
 */
class HablaNativaRealTest {

    private val enDisco = mapOf(
        ModelosConocidos.HABLA_JSON to "tts.json",
        ModelosConocidos.HABLA_INDICE to "unicode_indexer.bin",
        ModelosConocidos.HABLA_ESTILO to "voice.bin",
        ModelosConocidos.HABLA_DURACION to "duration_predictor.int8.onnx",
        ModelosConocidos.HABLA_TEXTO to "text_encoder.int8.onnx",
        ModelosConocidos.HABLA_VECTOR to "vector_estimator.int8.onnx",
        ModelosConocidos.HABLA_VOCODER to "vocoder.int8.onnx",
    )

    private fun a16k(pcm: FloatArray, frecuencia: Int): FloatArray {
        // Media por tramos: basta para que Whisper entienda una voz limpia.
        val n = (pcm.size.toLong() * 16_000 / frecuencia).toInt()
        return FloatArray(n) { i ->
            val a = (i.toLong() * frecuencia / 16_000).toInt()
            val b = minOf(pcm.size, maxOf(a + 1, ((i + 1).toLong() * frecuencia / 16_000).toInt()))
            var s = 0f
            for (k in a until b) s += pcm[k]
            s / (b - a)
        }
    }

    @Test
    fun loSintetizadoSeEntiende() {
        val motor = motorHabla()
        assumeTrue("no hay nativa de habla para esta plataforma", motor != null)
        motor!!
        if (motor.conPaquete) {
            val carpeta = System.getenv("PRIVCHAT_HABLA_MODELO")
            assumeTrue("con paquete: solo con PRIVCHAT_HABLA_MODELO", !carpeta.isNullOrBlank())
            for (nombre in ModelosConocidos.HABLA_FICHEROS) {
                assertTrue("no se pudo poner $nombre", motor.poner(nombre, File(carpeta, enDisco.getValue(nombre)).readBytes()))
            }
            assertFalse("Supertonic-3 no lee chino", motor.admite("zh"))
        }
        assumeTrue("sin voz en español en este aparato", motor.admite("es"))
        val id = motor.cargar(4)
        assertTrue("el motor no cargó", id != 0L)
        val frases = listOf(
            "es" to "Buenos días. El tren sale a las ocho de la mañana.",
            "en" to "Good morning. The train leaves at eight o'clock.",
            "ru" to "Доброе утро. Поезд отправляется в восемь часов.",
        ).filter { motor.admite(it.first) }
        val audios = try {
            frases.map { (idioma, texto) ->
                val t0 = System.nanoTime()
                val a = motor.sintetizar(id, texto, idioma)
                val ms = (System.nanoTime() - t0) / 1_000_000
                assertNotNull("no sintetizó en $idioma", a)
                val seg = a!!.pcm.size.toDouble() / a.frecuencia
                val rms = sqrt(a.pcm.fold(0.0) { s, x -> s + x * x } / a.pcm.size)
                println(">>> habla [$idioma] ${"%.2f".format(seg)} s a ${a.frecuencia} Hz en $ms ms; rms ${"%.4f".format(rms)}")
                assertTrue("duración rara en $idioma: $seg s", seg in 1.0..15.0)
                assertTrue("silencio en $idioma", rms > 0.01)
                assertTrue("muestras fuera de [-1, 1] en $idioma", a.pcm.all { it in -1.0f..1.0f })
                Triple(idioma, texto, a)
            }
        } finally {
            motor.soltar(id)
        }
        val modelos = System.getenv("PRIVCHAT_VOZ_MODELOS")
        if (modelos.isNullOrBlank()) return
        val voz = assertNotNull("no hay nativa de voz para esta plataforma", motorVoz()).let { motorVoz()!! }
        val v = voz.cargar(File(modelos, "ggml-base-q5_1.bin").readBytes(), File(modelos, "ggml-silero-v5.1.2.bin").readBytes())
        assertTrue("Whisper no cargó", v != 0L)
        // Cualquiera de las dos vale: Whisper base a veces oye otra palabra por «поезд».
        val esperado = mapOf("es" to listOf("tren"), "en" to listOf("train"), "ru" to listOf("поезд", "отправля"))
        try {
            for ((idioma, _, a) in audios) {
                val r = voz.transcribir(v, a16k(a.pcm, a.frecuencia), null, 4)
                assertNotNull("no transcribió lo sintetizado en $idioma", r)
                println(">>> vuelta [$idioma → ${r!!.idioma}] ${r.texto}")
                assertEquals("idioma de lo sintetizado", idioma, r.idioma)
                assertTrue("no se entiende lo sintetizado en $idioma: ${r.texto}", esperado.getValue(idioma).any { it in r.texto.lowercase() })
            }
        } finally {
            voz.soltar(v)
        }
    }
}
