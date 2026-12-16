package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.DisponibilidadLlamada
import es.secureaudit.privchat.llamada.EstadoLlamada
import es.secureaudit.privchat.llamada.MediosLlamada
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * **Una llamada 1:1 de voz por Tor de verdad entre este árbol y los binarios
 * publicados de la 2.31.0**, en los dos sentidos, para
 * la fase 3 de las llamadas en grupo. Si el cable o el comportamiento de una llamada
 * 1:1 hubiera cambiado, aquí no se oirían.
 *
 * Este lado es un [ServiciosEscritorio] entero del árbol (su `GestorLlamadas`,
 * su `CifradoLlamada`, su `llamada.rs`). El otro es `pruebas/interop-231/Llamada231.kt`,
 * en su proceso, con el `nucleo-jvm.jar` y la nativa de arti del zip publicado
 * del bot 2.31.0 —el mismo módulo que llevan Android 2.31.0 y el escritorio
 * 1.22.0—. Los dos «hablan» tramas de 30 bytes con una marca (no hay códec en
 * ese zip, y al gestor le da igual): cada lado cuenta las que le llegan con la
 * marca del otro.
 *
 * ```
 * pruebas/interop-231/compilar.sh <trabajo> Llamada231.kt
 * pruebas/interop-231/correr.sh   <trabajo> <buzón> Llamada231Kt        # en otra consola
 * PRIVCHAT_LLAMADA_231_BUZON=<buzón> gradlew :escritorio-app:jvmTest --tests "*LlamadaInterop231TorRealTest*"
 * ```
 */
class LlamadaInterop231TorRealTest {

    private companion object {
        const val MARCA_VIEJO: Byte = 0x31
        const val MARCA_NUEVO: Byte = 0x4E
    }

    /** Micro: tramas con mi marca. Altavoz: cuenta las que llegan con la del otro. */
    private class MediosMarca : MediosLlamada {
        @Volatile private var vivo = false
        val buenas = AtomicInteger()
        val raras = AtomicInteger()
        val arranques = AtomicInteger()
        override fun empezar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarTrama: () -> ByteArray?) {
            vivo = true
            arranques.incrementAndGet()
            thread(isDaemon = true) {
                var n = 0
                val inicio = System.nanoTime()
                var vueltas = 0L
                while (vivo) {
                    alTrama(ByteArray(30) { i -> if (i == 0) MARCA_NUEVO else (n + i).toByte() })
                    n++
                    val t = sacarTrama()
                    if (t != null) {
                        if (t.size == 30 && t[0] == MARCA_VIEJO) buenas.incrementAndGet() else raras.incrementAndGet()
                    }
                    vueltas++
                    val espera = (inicio + vueltas * 20_000_000L - System.nanoTime()) / 1_000_000L
                    if (espera > 0) Thread.sleep(espera)
                }
            }
        }

        override fun silenciar(si: Boolean) {}
        override fun distorsion(si: Boolean) {}
        override fun parar() { vivo = false }
    }

    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private val metricas = StringBuilder()
    private fun metrica(clave: String, valor: Any) {
        val linea = "$clave = $valor   [t=${s()} s]"
        println(">>> METRICA $linea")
        metricas.appendLine(linea)
    }

    private fun espera(que: String, minutos: Long, cada: Long = 10_000, paso: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimoPaso = 0L
        while (System.currentTimeMillis() - inicio < minutos * 60_000) {
            if (runCatching(condicion).getOrDefault(false)) {
                println(">>> OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que   [t=${s()} s]")
                return true
            }
            if (System.currentTimeMillis() - ultimoPaso > cada) {
                runCatching(paso)
                ultimoPaso = System.currentTimeMillis()
            }
            Thread.sleep(500)
        }
        println(">>> TIEMPO AGOTADO ($minutos min): $que   [t=${s()} s]")
        return runCatching(condicion).getOrDefault(false)
    }

    @Test
    fun unaLlamadaDeVozConLa231PublicadaEnLosDosSentidos() {
        val buzon = System.getenv("PRIVCHAT_LLAMADA_231_BUZON")?.takeIf { it.isNotBlank() }?.let { File(it) }
        assumeTrue("solo con PRIVCHAT_LLAMADA_231_BUZON=<buzón>", buzon != null)
        buzon!!
        val segundos = System.getenv("PRIVCHAT_LLAMADA_231_SEGUNDOS")?.toLongOrNull() ?: 60L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-llamada-231").toFile()
        val informe = File("build/llamada-231").apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(raiz, "una frase larga de prueba para la llamada con la 2.31".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = "nuevo")
        servicios.preferencias.condicionesAceptadas = true
        val medios = MediosMarca()
        servicios.mediosLlamada = { medios }
        servicios.recibirLlamadas(true)
        val estados = CopyOnWriteArrayList<EstadoLlamada>()
        servicios.llamadas.alCambiar = { estados.add(it) }
        val engine = servicios.engine
        val eventosViejo = File(buzon, "viejo-eventos.txt")
        fun lineasViejo() = if (eventosViejo.isFile) eventosViejo.readLines() else emptyList()
        try {
            servicios.arrancar()
            assertTrue("Tor en este lado", espera("Tor", 15) { servicios.tor.status.value is TorStatus.Online })
            val f = File(buzon, "invitacion-viejo.txt")
            assertTrue("la 2.31.0 deja su invitación en el buzón", espera("invitación de la 2.31.0", 15) { f.isFile && f.length() > 0 })
            // Un onion recién nacido tarda en ser alcanzable, y un ACK que falla a la primera no se repite solo
            // (O190): se le dan dos minutos y se insiste con el sobre entero.
            while (s() < 150) Thread.sleep(1000)
            val viejo = engine.addContactFromInvitation(f.readText().trim(), "Viejo 2.31.0")
            engine.sendText(viejo, "hola, soy el árbol nuevo")
            assertTrue(
                "la 2.31.0 confirma el saludo",
                espera("ACK de la 2.31.0", 15, cada = 30_000, paso = { engine.retryNow(viejo, todo = true) }) {
                    engine.state.value.messages(viejo).any { it.outgoing && it.state == MessageState.ACKED }
                },
            )
            metrica("emparejado.segundos", s())

            // El consentimiento de siempre: las llamadas, activadas en los dos lados de este chat.
            engine.activarLlamadas(viejo, true)
            assertTrue(
                "las llamadas quedan listas en los dos lados",
                espera("llamadas listas", 10, paso = { engine.retryNow(viejo) }) { engine.disponibilidadLlamada(viejo) == DisponibilidadLlamada.LISTA },
            )
            metrica("llamadas_listas.segundos", s())

            // ---- 1. Este árbol llama a la 2.31.0, que contesta ----
            estados.clear()
            val tLlama = System.currentTimeMillis()
            assertTrue("marca", servicios.llamadas.llamar(viejo))
            assertTrue("la 2.31.0 contesta y se oye", espera("en curso (yo llamo)", 4) { servicios.llamadas.estado is EstadoLlamada.EnCurso })
            metrica("llamo.segundos_hasta_en_curso", (System.currentTimeMillis() - tLlama) / 1000.0)
            medios.buenas.set(0)
            medios.raras.set(0)
            Thread.sleep(segundos * 1000)
            val e1 = servicios.llamadas.estado
            assertTrue("la llamada sigue en curso a los $segundos s: $e1", e1 is EstadoLlamada.EnCurso)
            e1 as EstadoLlamada.EnCurso
            metrica("llamo.oigo", "${medios.buenas.get()} tramas buenas, ${medios.raras.get()} raras, de unas ${segundos * 50}")
            metrica("llamo.enlace", "búfer ${e1.bufferMs} ms · voz tardía ${e1.ocultadasPorMil / 10.0} % · ${e1.caminos} caminos")
            val oidas1 = medios.buenas.get()
            servicios.llamadas.colgar()
            assertTrue("cuelgo y quedo libre", espera("libre tras colgar", 2) { servicios.llamadas.estado == EstadoLlamada.Libre })
            assertTrue("la 2.31.0 se entera de que he colgado", espera("fin en la 2.31.0", 3) { lineasViejo().count { it.contains("fin de la llamada") } == 1 })
            metrica("llamo.estados", estados.map { it::class.simpleName + ((it as? EstadoLlamada.Terminada)?.resultado?.let { r -> ":$r" } ?: "") }.distinct())
            metrica("llamo.la_231_oye", lineasViejo().last { it.contains("fin de la llamada") }.substringAfter("fin de la llamada: "))

            // ---- 2. La 2.31.0 llama a este árbol, que contesta ----
            estados.clear()
            Thread.sleep(5_000)
            File(buzon, "orden-llamar").writeText("ya")
            val tSuena = System.currentTimeMillis()
            assertTrue("me suena la llamada de la 2.31.0", espera("entrante", 4) { servicios.llamadas.estado is EstadoLlamada.Entrante })
            metrica("me_llaman.segundos_hasta_sonar", (System.currentTimeMillis() - tSuena) / 1000.0)
            servicios.llamadas.contestar()
            assertTrue("contesto y se oye", espera("en curso (me llaman)", 4) { servicios.llamadas.estado is EstadoLlamada.EnCurso })
            medios.buenas.set(0)
            medios.raras.set(0)
            Thread.sleep(segundos * 1000)
            val e2 = servicios.llamadas.estado
            assertTrue("la llamada sigue en curso a los $segundos s: $e2", e2 is EstadoLlamada.EnCurso)
            e2 as EstadoLlamada.EnCurso
            metrica("me_llaman.oigo", "${medios.buenas.get()} tramas buenas, ${medios.raras.get()} raras, de unas ${segundos * 50}")
            metrica("me_llaman.enlace", "búfer ${e2.bufferMs} ms · voz tardía ${e2.ocultadasPorMil / 10.0} % · ${e2.caminos} caminos")
            val oidas2 = medios.buenas.get()
            // Esta vez cuelga la 2.31.0.
            File(buzon, "orden-colgar").writeText("ya")
            assertTrue("la 2.31.0 cuelga y quedo libre", espera("libre tras colgar la 2.31.0", 3) { servicios.llamadas.estado == EstadoLlamada.Libre })
            metrica("me_llaman.estados", estados.map { it::class.simpleName + ((it as? EstadoLlamada.Terminada)?.resultado?.let { r -> ":$r" } ?: "") }.distinct())
            espera("fin en la 2.31.0", 2) { lineasViejo().count { it.contains("fin de la llamada") } == 2 }
            metrica("me_llaman.la_231_oye", lineasViejo().last { it.contains("fin de la llamada") }.substringAfter("fin de la llamada: "))

            // ---- Lo que se exige ----
            // La calidad se apunta; lo que se exige es que la voz pase en los dos sentidos de las dos llamadas,
            // que no llegue ni una trama que no sea del otro, y que ninguno de los dos lados dé un error.
            val minimo = (segundos * 50 / 2).toInt()
            assertTrue("oí a la 2.31.0 en la llamada que hice yo: $oidas1 tramas", oidas1 >= minimo)
            assertTrue("oí a la 2.31.0 en la llamada que hizo ella: $oidas2 tramas", oidas2 >= minimo)
            assertEquals("tramas que no son de la 2.31.0", 0, medios.raras.get())
            val finales = lineasViejo().filter { it.contains("fin de la llamada") }
            assertEquals(2, finales.size)
            for (l in finales) {
                val buenas = Regex("tramas_buenas=(\\d+)").find(l)!!.groupValues[1].toInt()
                val raras = Regex("raras=(\\d+)").find(l)!!.groupValues[1].toInt()
                assertTrue("la 2.31.0 me oyó: $l", buenas >= minimo)
                assertEquals("la 2.31.0 recibió algo que no era mío: $l", 0, raras)
            }
            assertTrue("la 2.31.0 no ha dado ningún error", lineasViejo().none { it.contains("ERROR") })
            // Las dos quedan apuntadas en el historial del chat, como siempre.
            val historial = engine.state.value.messages(viejo).mapNotNull { it.llamada }
            metrica("historial", historial.map { (if (it.saliente) "saliente" else "entrante") + ":" + it.resultado + ":" + it.segundos + "s" })
            assertEquals(listOf(true, false), historial.map { it.saliente })
            assertTrue(historial.all { it.resultado == "hecha" })
            metrica("resultado", "OK")
        } finally {
            File(informe, "metricas.txt").writeText(metricas.toString())
            runCatching { eventosViejo.copyTo(File(informe, "extremo-2.31.0-eventos.txt"), overwrite = true) }
            runCatching { File(buzon, "fin").writeText("fin") }
            runCatching { servicios.llamadas.colgar() }
            runCatching { servicios.close() }
            raiz.deleteRecursively()
        }
    }
}
