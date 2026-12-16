package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.motorVoz
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * La nativa de voz de **esta plataforma** con el modelo de verdad y las notas
 * de verdad, sin red ni pantalla (docs/diseno-traduccion-chats.md §14.3): el
 * mismo camino que la app — `motorVoz()` busca la biblioteca del paquete,
 * `Altavoz.aPcm16k` descodifica el Ogg Opus y la JNI transcribe.
 *
 * No corre sola (hacen falta los 60 MB del modelo):
 *
 * ```
 * PRIVCHAT_VOZ_MODELOS=<carpeta con ggml-base-q5_1.bin y ggml-silero-v5.1.2.bin> \
 * PRIVCHAT_VOZ_NOTAS=<carpeta con los .ogg> gradlew :escritorio-app:jvmTest --tests "*VozNativaRealTest*"
 * ```
 */
class VozNativaRealTest {

    @Test
    fun lasNotasDePruebaConLaNativaDeEstaPlataforma() {
        val modelos = System.getenv("PRIVCHAT_VOZ_MODELOS")
        assumeTrue("solo con PRIVCHAT_VOZ_MODELOS", !modelos.isNullOrBlank())
        val notas = File(System.getenv("PRIVCHAT_VOZ_NOTAS") ?: "").listFiles { f -> f.name.endsWith(".ogg") }?.sortedBy { it.name }.orEmpty()
        assertEquals("hacen falta las cuatro notas en PRIVCHAT_VOZ_NOTAS", 4, notas.size)
        val motor = assertNotNull("no hay nativa de voz para esta plataforma", motorVoz()).let { motorVoz()!! }
        val id = motor.cargar(File(modelos, "ggml-base-q5_1.bin").readBytes(), File(modelos, "ggml-silero-v5.1.2.bin").readBytes())
        assertTrue("el modelo no cargó", id != 0L)
        try {
            val textos = notas.map { f ->
                val pcm = assertNotNull("no se descodificó ${f.name}", Altavoz.aPcm16k(f.readBytes())).let { Altavoz.aPcm16k(f.readBytes())!! }
                val t0 = System.nanoTime()
                val r = motor.transcribir(id, pcm, null, 4)
                val ms = (System.nanoTime() - t0) / 1_000_000
                assertNotNull("falló ${f.name}", r)
                println(">>> ${f.name}: ${pcm.size / 16} ms de audio en $ms ms [${r!!.idioma}] ${r.texto}")
                r
            }
            assertEquals("ru", textos[0].idioma)
            assertTrue("la frase corta, tal cual: ${textos[0].texto}", textos[0].texto.contains("дверной звонок"))
            assertTrue("la larga da texto", textos[1].texto.length > 40)
            assertTrue("la distorsionada da texto", textos[2].texto.isNotBlank())
            assertEquals("el silencio no da texto", "", textos[3].texto.trim())
            // El modo rápido (subtítulos de llamada, §14.8): la frase corta, con la nativa de esta plataforma.
            val corta = Altavoz.aPcm16k(notas[0].readBytes())!!
            val t0 = System.nanoTime()
            val normal = motor.transcribir(id, corta, "ru", 4)
            val t1 = System.nanoTime()
            val rapida = motor.transcribirRapido(id, corta, "ru", 4)
            val t2 = System.nanoTime()
            println(">>> normal ${(t1 - t0) / 1_000_000} ms [${normal?.texto}] · rápido ${(t2 - t1) / 1_000_000} ms [${rapida?.texto}]")
            assertNotNull("el modo rápido falló", rapida)
            assertTrue("el modo rápido da la frase: ${rapida!!.texto}", rapida.texto.contains("дверной звонок"))
            assertTrue("el modo rápido tarda menos (${t2 - t1} frente a ${t1 - t0})", t2 - t1 < t1 - t0)
        } finally {
            motor.soltar(id)
        }
    }
}
