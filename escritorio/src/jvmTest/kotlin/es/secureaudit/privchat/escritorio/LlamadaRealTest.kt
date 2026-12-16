package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.llamada.EstadoLlamada
import es.secureaudit.privchat.llamada.MediosLlamada
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * **Una llamada de verdad por Tor entre dos escritorios** (docs/diseno-videollamadas.md
 * §15, fase 1). Los dos en el mismo proceso, cada uno con su almacén, su arti y
 * su onion; se emparejan con una invitación, se mandan un texto (que lleva
 * `FLAG_LLAMADAS`), y uno llama al otro. Todo lo de la llamada es el código de
 * producción —señalización por el ratchet, onion nuevo por llamada, dos
 * caminos, cifrado por llamada, búfer— salvo el micro y el altavoz: aquí son
 * medios de mentira que producen una trama de 30 B cada 20 ms con la hora
 * dentro, para medir en el otro lado cuánto tarda la voz de boca a oído
 * (menos el códec) y cuánta llega a tiempo.
 *
 * No corre sola (sale a la red, tarda minutos):
 *
 * ```
 * gradlew :escritorio:jvmTest --tests "*LlamadaRealTest*" -Dprivchat.llamada.real=1 [-Dprivchat.llamada.segundos=120]
 * ```
 */
class LlamadaRealTest {

    /** Medios de mentira: tramas con la hora; cuentan lo que suena y cuánto tardó. */
    private class Medios(val nombre: String) : MediosLlamada {
        @Volatile var vivo = false
        val producidas = AtomicInteger()
        val sonadas = AtomicInteger()
        val huecos = AtomicInteger()
        val retrasos = CopyOnWriteArrayList<Long>()
        override fun empezar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarTrama: () -> ByteArray?) {
            vivo = true
            thread(isDaemon = true, name = "medios-$nombre") {
                var proximo = System.currentTimeMillis()
                while (vivo) {
                    alTrama(ByteBuffer.allocate(30).putLong(System.currentTimeMillis()).array())
                    producidas.incrementAndGet()
                    val t = sacarTrama()
                    if (t != null && t.size >= 8) {
                        sonadas.incrementAndGet()
                        retrasos.add(System.currentTimeMillis() - ByteBuffer.wrap(t).long)
                    } else if (sonadas.get() > 0) {
                        huecos.incrementAndGet()
                    }
                    proximo += 20
                    val espera = proximo - System.currentTimeMillis()
                    if (espera > 0) Thread.sleep(espera)
                }
            }
        }
        override fun silenciar(si: Boolean) {}
        override fun distorsion(si: Boolean) {}
        override fun parar() { vivo = false }
    }

    private fun pct(v: List<Long>, p: Int): Long = if (v.isEmpty()) -1 else v.sorted()[(v.size - 1) * p / 100]

    private fun espera(limite: Long, que: () -> Boolean): Boolean {
        while (System.currentTimeMillis() < limite) {
            if (que()) return true
            Thread.sleep(1_000)
        }
        return que()
    }

    @Test
    fun unaLlamadaPorTorDeVerdad() {
        if (System.getProperty("privchat.llamada.real") != "1") {
            println("LlamadaRealTest: saltada (se pide con -Dprivchat.llamada.real=1)")
            return
        }
        val segundos = System.getProperty("privchat.llamada.segundos")?.toLongOrNull() ?: 120L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = File(System.getProperty("java.io.tmpdir"), "privchat-llamada-real-${System.currentTimeMillis()}")
        val frase = "una frase larga de prueba para las llamadas".toCharArray()
        val (ma, mb) = Medios("ana") to Medios("bruno")
        val ana = ServiciosEscritorio(AlmacenEscritorio.estrenar(File(raiz, "ana").also { it.mkdirs() }, frase.copyOf()), displayName = "Ana", relleno = false)
        val bruno = ServiciosEscritorio(AlmacenEscritorio.estrenar(File(raiz, "bruno").also { it.mkdirs() }, frase.copyOf()), displayName = "Bruno", relleno = false)
        try {
            for ((s, m) in listOf(ana to ma, bruno to mb)) {
                s.mediosLlamada = { m }
                s.recibirLlamadas(true)
                s.arrancar()
            }
            val limite = System.currentTimeMillis() + 15 * 60_000
            assertTrue("Tor no arrancó", espera(limite) { ana.tor.status.value is TorStatus.Online && bruno.tor.status.value is TorStatus.Online })
            println("[llamada] Tor en línea en los dos")

            // Emparejar: Ana añade la invitación de Bruno y le escribe; Bruno contesta.
            ana.engine.addContactFromInvitation(bruno.engine.createInvitation("Ana"), "Bruno")
            val pb = ana.engine.state.value.contacts.first().peerId
            ana.engine.sendText(pb, "hola Bruno")
            assertTrue("Bruno no recibió a Ana", espera(limite) { bruno.engine.state.value.contacts.isNotEmpty() })
            val pa = bruno.engine.state.value.contacts.first().peerId
            assertTrue("el texto de Ana no llegó", espera(limite) { bruno.engine.state.value.messages(pa).any { !it.outgoing } })
            bruno.engine.sendText(pa, "hola Ana")
            ana.engine.activarLlamadas(pb, true)
            bruno.engine.activarLlamadas(pa, true)
            assertTrue("Ana no sabe que Bruno acepta llamadas", espera(limite) { ana.engine.soportaLlamadas(pb) })
            println("[llamada] emparejados; Ana sabe que Bruno acepta llamadas")

            // Bruno contesta en cuanto suena.
            val estadosB = CopyOnWriteArrayList<String>()
            bruno.llamadas.alCambiar = { e ->
                estadosB.add(e::class.simpleName ?: "?")
                if (e is EstadoLlamada.Entrante) thread { Thread.sleep(3_000); bruno.llamadas.contestar() }
            }
            val estadosA = CopyOnWriteArrayList<String>()
            val tMarcar = System.currentTimeMillis()
            var tSuena = 0L
            var tEnCurso = 0L
            ana.llamadas.alCambiar = { e ->
                estadosA.add(e::class.simpleName ?: "?")
                if (e is EstadoLlamada.Saliente && e.sonando && tSuena == 0L) tSuena = System.currentTimeMillis()
                if (e is EstadoLlamada.EnCurso && tEnCurso == 0L) tEnCurso = System.currentTimeMillis()
            }
            assertTrue("no se pudo llamar", ana.llamadas.llamar(pb))
            assertTrue("la llamada no llegó a estar en curso: A=$estadosA B=$estadosB",
                espera(System.currentTimeMillis() + 180_000) { ana.llamadas.estado is EstadoLlamada.EnCurso && bruno.llamadas.estado is EstadoLlamada.EnCurso })
            println("[llamada] suena a los ${(tSuena - tMarcar) / 1000.0} s; en curso a los ${(tEnCurso - tMarcar) / 1000.0} s de marcar (Bruno contesta a los 3 s de sonar)")

            Thread.sleep(segundos * 1000)
            val ea = ana.llamadas.estado as? EstadoLlamada.EnCurso
            println("[llamada] estado de Ana: $ea")
            for ((n, m) in listOf("Ana oye a Bruno" to ma, "Bruno oye a Ana" to mb)) {
                val r = m.retrasos.toList()
                val total = m.sonadas.get() + m.huecos.get()
                println("[llamada] $n: ${m.sonadas.get()} tramas sonaron, ${m.huecos.get()} huecos (${if (total > 0) 100.0 * m.huecos.get() / total else 0.0} %); " +
                    "boca-oído sin códec: mediana ${pct(r, 50)} ms, p95 ${pct(r, 95)} ms, máx ${pct(r, 100)} ms")
            }
            assertTrue("Ana no oyó a Bruno", ma.sonadas.get() > segundos * 25)
            assertTrue("Bruno no oyó a Ana", mb.sonadas.get() > segundos * 25)

            ana.llamadas.colgar()
            assertTrue("no colgaron los dos", espera(System.currentTimeMillis() + 30_000) {
                ana.llamadas.estado is EstadoLlamada.Libre && bruno.llamadas.estado is EstadoLlamada.Libre
            })
            assertTrue("micro y altavoz siguen vivos", !ma.vivo && !mb.vivo)
            Thread.sleep(2_000)
            val hist = ana.engine.state.value.messages(pb).mapNotNull { it.llamada }
            println("[llamada] historial de Ana: $hist")
            assertTrue("no quedó en el historial", hist.any { it.resultado == "hecha" && it.saliente })
            println("[llamada] LLAMADA REAL HECHA")
        } finally {
            runCatching { ana.close() }
            runCatching { bruno.close() }
        }
    }

    /** Cámara de mentira que sí usa el H.264 del sistema: un degradado que se mueve. */
    private class VideoSintetico : es.secureaudit.privchat.llamada.MediosVideo {
        @Volatile var camara = false
        @Volatile var vivo = true
        @Volatile var clave = false
        val pintados = AtomicInteger()
        private var dec = 0L
        override fun empezarCamara(alFotograma: (ByteArray, Boolean, Int) -> Unit) {
            camara = true
            thread(isDaemon = true, name = "video-sintetico") {
                val cod = H264Nativo.codificadorCrear(320, 240, 15, 140_000)
                var k = 0
                while (camara && vivo) {
                    val nv12 = ByteArray(320 * 240 * 3 / 2) { 128.toByte() }
                    for (i in 0 until 320 * 240) nv12[i] = ((i % 320 + i / 320 + k * 3) % 256).toByte()
                    val pedida = clave
                    clave = false
                    H264Nativo.codificar(cod, nv12, pedida)?.let { r -> alFotograma(r.copyOfRange(1, r.size), r[0].toInt() != 0, 0) }
                    k++
                    Thread.sleep(66)
                }
                H264Nativo.cerrar(cod)
            }
        }
        override fun pedirClave() { clave = true }
        override fun pararCamara() { camara = false }
        @Synchronized override fun pintar(f: es.secureaudit.privchat.llamada.EncuadreVideo.Fotograma) {
            if (dec == 0L) { if (!f.clave) return; dec = H264Nativo.decodificadorCrear() }
            if (H264Nativo.decodificar(dec, f.datos) != null) pintados.incrementAndGet()
        }
        override fun parar() { vivo = false; camara = false }
    }

    @Test
    fun unaVideollamadaPorTorConElH264DelSistema() {
        if (System.getProperty("privchat.llamada.video") != "1") {
            println("LlamadaRealTest (vídeo): saltada (se pide con -Dprivchat.llamada.video=1)")
            return
        }
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        assertTrue("hace falta el H.264 del sistema", H264Nativo.puedeCodificar && H264Nativo.puedeVer)
        val segundos = System.getProperty("privchat.llamada.segundos")?.toLongOrNull() ?: 60L
        val raiz = File(System.getProperty("java.io.tmpdir"), "privchat-videollamada-real-${System.currentTimeMillis()}")
        val frase = "una frase larga de prueba para las videollamadas".toCharArray()
        val (va, vb) = VideoSintetico() to VideoSintetico()
        val ana = ServiciosEscritorio(AlmacenEscritorio.estrenar(File(raiz, "ana").also { it.mkdirs() }, frase.copyOf()), displayName = "Ana", relleno = false)
        val bruno = ServiciosEscritorio(AlmacenEscritorio.estrenar(File(raiz, "bruno").also { it.mkdirs() }, frase.copyOf()), displayName = "Bruno", relleno = false)
        try {
            for ((s, v) in listOf(ana to va, bruno to vb)) {
                s.mediosLlamada = { Medios(s.toString()) }
                s.mediosVideo = { v }
                s.recibirLlamadas(true)
                s.arrancar()
            }
            val limite = System.currentTimeMillis() + 15 * 60_000
            assertTrue("Tor no arrancó", espera(limite) { ana.tor.status.value is TorStatus.Online && bruno.tor.status.value is TorStatus.Online })
            ana.engine.addContactFromInvitation(bruno.engine.createInvitation("Ana"), "Bruno")
            val pb = ana.engine.state.value.contacts.first().peerId
            ana.engine.sendText(pb, "hola Bruno")
            assertTrue(espera(limite) { bruno.engine.state.value.contacts.isNotEmpty() })
            val pa = bruno.engine.state.value.contacts.first().peerId
            assertTrue(espera(limite) { bruno.engine.state.value.messages(pa).any { !it.outgoing } })
            bruno.engine.sendText(pa, "hola Ana")
            ana.engine.activarLlamadas(pb, true)
            bruno.engine.activarLlamadas(pa, true)
            assertTrue(espera(limite) { ana.engine.soportaLlamadas(pb) })
            bruno.llamadas.alCambiar = { e -> if (e is EstadoLlamada.Entrante) thread { Thread.sleep(2_000); bruno.llamadas.contestar(conVideo = true) } }
            val t0 = System.currentTimeMillis()
            assertTrue(ana.llamadas.llamar(pb, conVideo = true))
            assertTrue("no llegó a haber vídeo", espera(System.currentTimeMillis() + 180_000) {
                (ana.llamadas.estado as? EstadoLlamada.EnCurso)?.camaraRemota == true && (bruno.llamadas.estado as? EstadoLlamada.EnCurso)?.camaraRemota == true
            })
            println("[video] en curso con vídeo a los ${(System.currentTimeMillis() - t0) / 1000.0} s")
            Thread.sleep(segundos * 1000)
            println("[video] fotogramas descodificados: Bruno ve ${vb.pintados.get()}, Ana ve ${va.pintados.get()} en $segundos s (15 fps = ${segundos * 15})")
            println("[video] estado: ${ana.llamadas.estado}")
            assertTrue("Bruno no vio a Ana", vb.pintados.get() > segundos * 5)
            assertTrue("Ana no vio a Bruno", va.pintados.get() > segundos * 5)
            ana.llamadas.colgar()
            assertTrue(espera(System.currentTimeMillis() + 30_000) { ana.llamadas.estado is EstadoLlamada.Libre && bruno.llamadas.estado is EstadoLlamada.Libre })
            println("[video] VIDEOLLAMADA REAL HECHA")
        } finally {
            runCatching { ana.close() }
            runCatching { bruno.close() }
        }
    }
}
