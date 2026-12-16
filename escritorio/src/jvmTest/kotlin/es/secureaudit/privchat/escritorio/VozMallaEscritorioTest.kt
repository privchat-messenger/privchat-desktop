package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.audio.Codec2Nativo
import es.secureaudit.p2pmsg.protocol.AttachmentPayload
import es.secureaudit.p2pmsg.protocol.VozMalla
import es.secureaudit.p2pmsg.transport.LoopbackNetwork
import es.secureaudit.privchat.chat.MessageState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.sin

/**
 * La **nota de voz por la malla con Codec2** (docs/diseno-codec2-voip.md §2,
 * implementacion.md §4.113) con los servicios reales del escritorio y los dos
 * XIAO por USB: la misma cadena que [MallaEscritorioTest] (`GestorMalla` →
 * `TuboSerie` → `TransporteMalla` → `RoutingTransport`), y encima:
 *
 * 1. el cruce de textos por el bus enseña `FLAG_VOZ` a los dos lados
 *    (`soportaVoz`), que es lo que separa versiones;
 * 2. con el «internet» cortado y un texto ya ido por radio, el motor decide
 *    **solo** que la siguiente nota va en Codec2 (`notaDeVozPorMalla`);
 * 3. una nota de 2 s (50 tramas de 7 B, sobre EXACTO sin relleno) sale por
 *    `enviarVozMalla`, se marca «por radio», **llega a Bruno por LoRa** como
 *    adjunto `.c2`, se descodifica con la nativa a PCM coherente, y vuelve el
 *    ACK por radio.
 *
 * No corre sola:
 *
 *     PRIVCHAT_MALLA_SERIE=COM6,COM7 gradlew :escritorio:jvmTest --tests '*VozMallaEscritorio*'
 */
class VozMallaEscritorioTest {

    private val servicios = mutableListOf<ServiciosEscritorio>()
    private val dirs = mutableListOf<File>()

    private fun montar(nombre: String): ServiciosEscritorio {
        val dir = directorioTemporalDePrueba("privchat-voz-malla-$nombre")
        dirs.add(dir)
        val almacen = AlmacenEscritorio.estrenar(dir, "frase de prueba larga para el escritorio $nombre".toCharArray())
        val s = ServiciosEscritorio(almacen, displayName = nombre, relleno = false)
        s.engine.direccionesLocalesPermitidas = true
        s.engine.start()
        servicios.add(s)
        return s
    }

    @After
    fun limpiar() {
        servicios.forEach { runCatching { it.malla.parar() }; runCatching { it.cerca.parar() }; runCatching { it.engine.close() } }
        LoopbackNetwork.unregisterAll()
        dirs.forEach { it.deleteRecursively() }
    }

    private fun espera(descripcion: String, ms: Long, latido: () -> Unit = {}, condicion: () -> Boolean) {
        val limite = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < limite) {
            if (condicion()) return
            latido()
            Thread.sleep(500)
        }
        assertTrue("tiempo agotado esperando: $descripcion", condicion())
    }

    private fun mensajes(s: ServiciosEscritorio, peer: String) = s.engine.state.value.messages(peer)

    /** La nativa de Codec2 del árbol (`nativo/windows-x86_64`), como la carga el escritorio. */
    private fun cargarCodec2(): Boolean {
        if (Codec2Nativo.disponible) return true
        val so = System.getProperty("os.name").lowercase()
        val nombre = when {
            so.startsWith("windows") -> "privchat_codec2.dll"
            so.contains("mac") -> "libprivchat_codec2.dylib"
            else -> "libprivchat_codec2.so"
        }
        val plataforma = when {
            so.startsWith("windows") -> "windows-x86_64"
            so.contains("mac") -> "macos-aarch64"
            else -> "linux-x86_64"
        }
        for (base in listOf("nativo/$plataforma", "../nativo/$plataforma", "codec2-jni/target/release", "../codec2-jni/target/release")) {
            val f = File(base, nombre)
            if (f.isFile) {
                Codec2Nativo.ruta = f.absolutePath
                if (Codec2Nativo.cargar()) return true
            }
        }
        return false
    }

    /** 16 kHz mono LE, [segundos] de un tono suave (lo mismo que graba el micrófono). */
    private fun pcmTono(segundos: Double): ByteArray {
        val n = (16_000 * segundos).toInt()
        val b = ByteArray(n * 2)
        for (i in 0 until n) {
            val v = (sin(i * 0.06) * 8_000).toInt().toShort()
            b[2 * i] = (v.toInt() and 0xFF).toByte()
            b[2 * i + 1] = (v.toInt() shr 8).toByte()
        }
        return b
    }

    @Test
    fun notaDeVozCodec2PorRadioConLosXiaoPorUsb() {
        val puertos = System.getenv("PRIVCHAT_MALLA_SERIE")
        assumeTrue("solo con PRIVCHAT_MALLA_SERIE", puertos != null)
        assumeTrue("codec2 nativo no disponible en esta máquina", cargarCodec2())
        es.secureaudit.p2pmsg.Registro.sumidero = es.secureaudit.p2pmsg.SumideroConsola(es.secureaudit.p2pmsg.Registro.Nivel.INFO)
        val (puertoA, puertoB) = puertos!!.split(",").map { it.trim() }
        val ana = montar("ana")
        val bruno = montar("bruno")

        // 1. Emparejados por el «internet» (el bus). El cruce de textos lleva
        //    FLAG_VOZ en los dos sentidos: cada uno aprende que el otro entiende
        //    la nota de voz por la malla (lo que separa una 2.20 de una anterior).
        bruno.engine.addContactFromInvitation(ana.engine.createInvitation("ana"), "Ana")
        bruno.engine.sendText(ana.engine.peerId, "hola")
        espera("el saludo", 30_000) { mensajes(ana, bruno.engine.peerId).any { it.body == "hola" } }
        ana.engine.sendText(bruno.engine.peerId, "hola a ti")
        espera("la respuesta", 30_000) { mensajes(bruno, ana.engine.peerId).any { it.body == "hola a ti" } }
        espera("claves del par renovadas", 30_000, latido = { ana.engine.sendDummy(bruno.engine.peerId); bruno.engine.sendDummy(ana.engine.peerId) }) {
            ana.engine.clavesCercaRenovadasCon(bruno.engine.peerId) != null && bruno.engine.clavesCercaRenovadasCon(ana.engine.peerId) != null
        }
        assertTrue("Ana aprendió que Bruno entiende la voz por la malla", ana.engine.soportaVoz(bruno.engine.peerId))
        assertTrue("Bruno aprendió que Ana entiende la voz por la malla", bruno.engine.soportaVoz(ana.engine.peerId))
        // Todavía no hay radio: la decisión automática tiene que ser Opus.
        assertTrue("sin radio aún, la nota NO va en Codec2", !ana.engine.notaDeVozPorMalla(bruno.engine.peerId))

        // 2. Cada escritorio con su nodo por USB.
        ana.malla.emparejar(GestorMalla.NodoVisto(puertoA, "USB $puertoA"))
        bruno.malla.emparejar(GestorMalla.NodoVisto(puertoB, "USB $puertoB"))
        ana.malla.encender(true)
        bruno.malla.encender(true)
        // La configuración de un 2.7.26 por el puente serie puede tardar más de
        // un minuto (trae la tabla de nodos entera); el gestor no aborta
        // mientras la espera, así que el tope lo pone la prueba.
        espera("los dos nodos listos por el puente serie", 180_000, latido = { ana.malla.mantenimiento(); bruno.malla.mantenimiento() }) {
            ana.malla.estado.value.conexion == GestorMalla.Conexion.LISTO && bruno.malla.estado.value.conexion == GestorMalla.Conexion.LISTO
        }
        // Agnóstico de red: `cliente` es solo el Meshtastic; con MeshCore es null.
        val redAna = ana.malla.nodoMeshCore?.let { "MeshCore" } ?: ana.malla.cliente?.let { "Meshtastic" } ?: "desconocida"
        val redBruno = bruno.malla.nodoMeshCore?.let { "MeshCore" } ?: bruno.malla.cliente?.let { "Meshtastic" } ?: "desconocida"
        println(">>> nodos listos: Ana por $redAna en $puertoA, Bruno por $redBruno en $puertoB")
        assertTrue(ana.malla.transporte.nodoPuedeEmitir)
        assertTrue(bruno.malla.transporte.nodoPuedeEmitir)

        // 3. Se corta el «internet»: lo que sigue solo puede ir por radio.
        LoopbackNetwork.unregister(ana.engine.address)
        LoopbackNetwork.unregister(bruno.engine.address)
        val latido = {
            ana.engine.processRetryTick(); bruno.engine.processRetryTick()
            ana.malla.mantenimiento(); bruno.malla.mantenimiento()
        }

        // Un texto primero, para que la ruta a Bruno quede «por radio» (eso es
        // lo que mira la decisión automática).
        val t0 = System.currentTimeMillis()
        ana.engine.sendText(bruno.engine.peerId, "aviso por radio")
        espera("el texto se marca «por radio»", 60_000, latido) {
            mensajes(ana, bruno.engine.peerId).any { it.body == "aviso por radio" && it.state == MessageState.POR_RADIO }
        }
        assertTrue("con el último envío por radio, la nota SÍ va en Codec2", ana.engine.notaDeVozPorMalla(bruno.engine.peerId))

        // 4. La nota: 2 s de tono → Codec2 1300 (50 tramas de 7 B) → sobre EXACTO.
        val pcm = pcmTono(2.0)
        val tramas = Codec2Nativo.codificar(pcm, VozMalla.MODO_1300)!!
        assertEquals("2 s @ 1300 = 50 tramas de 7 B", 50 * 7, tramas.size)
        val duracion = Codec2Nativo.duracionMs(tramas.size, VozMalla.MODO_1300)
        assertEquals(2_000, duracion)
        val t1 = System.currentTimeMillis()
        val id = ana.engine.enviarVozMalla(bruno.engine.peerId, VozMalla.MODO_1300, duracion, tramas)
        println(">>> nota de voz $id: ${tramas.size} B de Codec2 + ${VozMalla.CABECERA} B de cabecera, sin relleno")

        espera("la nota se marca «por radio»", 60_000, latido) {
            mensajes(ana, bruno.engine.peerId).any { it.id == id && it.state == MessageState.POR_RADIO }
        }
        val propia = mensajes(ana, bruno.engine.peerId).first { it.id == id }
        assertTrue("el emisor ve su nota como adjunto .c2: ${propia.attachment?.name}", propia.attachment?.name?.endsWith(".c2") == true)

        espera("la nota llega a Bruno por LoRa", 600_000, latido) {
            mensajes(bruno, ana.engine.peerId).any { it.id == id && it.attachment != null }
        }
        println(">>> llegó a Bruno por radio en ${(System.currentTimeMillis() - t1) / 1000} s")
        val recibida = mensajes(bruno, ana.engine.peerId).first { it.id == id }
        assertTrue("llega como .c2: ${recibida.attachment?.name}", recibida.attachment!!.name.endsWith(".c2"))

        // 5. Lo que llegó es la misma nota PCV2 y la nativa la descodifica.
        val adjunto = AttachmentPayload.decode(bruno.engine.readAttachment(id))
        assertTrue(adjunto.name.endsWith(".c2"))
        val nota = VozMalla.decode(adjunto.content)!!
        assertEquals(VozMalla.MODO_1300, nota.modo)
        assertEquals(2_000, nota.duracionMs)
        assertTrue("las tramas llegaron intactas", nota.tramas.contentEquals(tramas))
        val pcm2 = Codec2Nativo.descodificar(nota.tramas, nota.modo)!!
        assertTrue("PCM descodificado coherente con 2 s: ${pcm2.size} B", pcm2.size in (pcm.size - 320 * 2 * 2)..(pcm.size + 320 * 2 * 2))

        // 6. Y vuelve el ACK por radio.
        espera("el ACK de la nota por radio", 600_000, latido) {
            mensajes(ana, bruno.engine.peerId).first { it.id == id }.state == MessageState.ACKED
        }
        println(">>> nota entregada (ACK por radio) en ${(System.currentTimeMillis() - t1) / 1000} s; total desde el primer texto ${(System.currentTimeMillis() - t0) / 1000} s; aire de Ana ${ana.malla.transporte.aire()}")
        assertEquals(MessageState.ACKED, mensajes(ana, bruno.engine.peerId).first { it.id == id }.state)
    }
}
