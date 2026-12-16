package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import io.github.jaredmdobson.concentus.OpusApplication
import io.github.jaredmdobson.concentus.OpusEncoder
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * O172 (docs/diseno-llamadas-grupo-y-directos.md): en un chat que no es de grupo, las notas de voz seguidas suenan una
 * detrás de otra, como en Android. Con la pantalla de verdad del escritorio (la que comparte con el iPhone), los
 * servicios de verdad —almacén cifrado estrenado, motor— y el altavoz de verdad: las notas son de silencio, para no
 * sonar en el equipo donde corre. El chat es «Mis notas», que es un chat 1:1 conmigo y no necesita red.
 *
 * Control: con `estropea.py o172 poner` (la condición «solo en grupos» de antes) tiene que salir roja.
 */
class NotasEncadenadasPcTest {

    private fun servicios(nombre: String): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-$nombre").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para la captura real".toCharArray())
        val s = ServiciosEscritorio(almacen)
        s.preferencias.condicionesAceptadas = true
        return s
    }

    /** Una nota de voz de [decimas] décimas de segundo, en silencio. */
    private fun nota(decimas: Int): ByteArray {
        val codificador = OpusEncoder(16_000, 1, OpusApplication.OPUS_APPLICATION_VOIP).apply { setBitrate(12_000) }
        val muxer = MuxerOgg(canales = 1, tasaEntrada = 16_000)
        val trama = ShortArray(320)
        val bufer = ByteArray(1500)
        repeat(decimas * 5) {
            val n = codificador.encode(trama, 0, trama.size, bufer, 0, bufer.size)
            muxer.paquete(bufer.copyOf(n))
        }
        return muxer.cerrar()
    }

    @Test
    fun laQueSigueSeEligeBien() {
        fun adjunto(id: String, nombre: String) = es.secureaudit.privchat.chat.AttachmentUi(id = id, name = nombre, sizeBytes = 10)
        fun m(id: String, a: es.secureaudit.privchat.chat.AttachmentUi?) =
            es.secureaudit.privchat.chat.MessageUi(
                id = id, outgoing = false, body = if (a == null) "hola" else "", attachment = a,
                state = es.secureaudit.privchat.chat.MessageState.PENDING, attemptCount = 0, createdAt = 0.0, time = "",
            )
        val oye: (String) -> Boolean = { it.endsWith(".ogg") }
        val lista = listOf(m("1", adjunto("a", "voz-1.ogg")), m("2", adjunto("b", "voz-2.ogg")), m("3", null), m("4", adjunto("c", "voz-3.ogg")), m("5", adjunto("d", "foto.jpg")))
        assertEquals("b", notaSiguiente(lista, "a", oye)?.id)
        assertEquals("un texto en medio corta la cadena", null, notaSiguiente(lista, "b", oye))
        assertEquals("lo que no es audio no suena", null, notaSiguiente(lista, "c", oye))
        assertEquals(null, notaSiguiente(lista, "no-esta", oye))
        assertTrue("en un 1:1 también se encadena", encadenaNotas(esGrupo = false))
        assertTrue(encadenaNotas(esGrupo = true))
    }

    @Test
    fun enUnChatQueNoEsDeGrupoLaSegundaNotaSuenaSolaAlAcabarLaPrimera() {
        assumeTrue("sin altavoz en este equipo no hay nada que oír", Altavoz.disponible)
        val s = servicios("notas-encadenadas")
        val escenas = ArrayList<ImageComposeScene>()
        try {
            sembrarDemo(s, "es")
            s.engine.refresh()
            val yo = s.engine.peerId
            // Dos notas seguidas y, después, un texto: lo que hace el compositor al soltar el micrófono.
            s.engine.sendAttachment(yo, nombreNotaDeVoz(), nota(12))
            Thread.sleep(1100)
            s.engine.sendAttachment(yo, nombreNotaDeVoz(), nota(12))
            s.engine.refresh()
            fun mensajes() = s.engine.state.value.messages(yo)
            val notas = mensajes().mapNotNull { it.attachment }.filter { sePuedeOirAqui(it.name) }
            assertEquals("las dos notas están en el chat: ${mensajes().map { it.attachment?.name ?: it.body }}", 2, notas.size)
            val contacto = s.engine.state.value.contacts.firstOrNull { it.peerId == yo }
            val escena = ImageComposeScene(width = 900, height = 700, density = Density(1f)) {
                TemaPrivChat {
                    Box(Modifier.fillMaxSize()) {
                        Conversacion(s, yo, esGrupo = false, soloLectura = false, mensajes = mensajes(), contacto = contacto, contactos = s.engine.state.value.contacts)
                    }
                }
            }
            escenas.add(escena)
            var reloj = 0L
            var png = ByteArray(0)
            fun pintar(veces: Int) = repeat(veces) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(50)
            }
            pintar(20)
            // Se pulsa la primera (lo mismo que hace el botón de su burbuja).
            val primera = notas[0]
            val bytes = es.secureaudit.p2pmsg.comun.SumideroEnMemoria().also { s.engine.copiarAdjuntoA(primera.id, it) }.toByteArray()
            assertTrue("la primera nota se carga y suena", runBlocking { Reproduccion.sonar(primera.id, bytes, false) })
            assertEquals(primera.id, Reproduccion.actual)
            // Dura 1,2 s. Al acabar, la segunda tiene que empezar sola.
            var empezo = false
            val limite = System.currentTimeMillis() + 8_000
            while (System.currentTimeMillis() < limite && !empezo) {
                pintar(2)
                empezo = Reproduccion.actual == notas[1].id && Reproduccion.sonando
            }
            File("build/capturas-real").mkdirs()
            File("build/capturas-real/notas-encadenadas-mis-notas.png").writeBytes(png)
            assertTrue("al acabar la primera nota, la segunda suena sola (actual=${Reproduccion.actual}, sonando=${Reproduccion.sonando})", empezo)
            // Y después de la segunda no hay más: se para.
            val fin = System.currentTimeMillis() + 8_000
            while (System.currentTimeMillis() < fin && Reproduccion.sonando) pintar(2)
            assertFalse("acabada la segunda, no suena nada", Reproduccion.sonando)
        } finally {
            runCatching { Altavoz.pausar() }
            Reproduccion.sonando = false
            Reproduccion.actual = null
            escenas.forEach { runCatching { it.close() } }
            s.close()
        }
    }
}
