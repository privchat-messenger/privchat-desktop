package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * **O181 medido por Tor** (docs/diseno-llamadas-grupo-y-directos.md §19): en el bus en memoria, una subida va lentísima
 * mientras el contacto escribe muy rápido (17–18 de 26 fragmentos en 60 s, y termina casi un minuto después de que el
 * contacto calle). Por Tor los tiempos son otros, y esto lo mide: **no arregla nada ni decide nada**.
 *
 * Dos escritorios enteros ([ServiciosEscritorio]: almacén cifrado, su arti, su onion, su tick) emparejados por Tor. Ana
 * le sube a Bruno el mismo archivo varias veces, alternando rondas:
 *
 * - `sola`: Bruno no escribe (el control);
 * - `charla`: Bruno le escribe a Ana un texto cada [CADA_MS] ms desde que empieza la subida hasta que acaba.
 *
 * De cada ronda: cuánto tarda en llegarle entero a Bruno, cuánto en verlo Ana confirmado, cuántos fragmentos llevaba
 * confirmados a los 30, 60, 120… s, y cuántos textos escribió Bruno y cuántos le llegaron a Ana.
 *
 * No corre sola: sale a la red y tarda un cuarto de hora largo.
 *
 * ```
 * PRIVCHAT_O181_TOR=1 gradlew :escritorio-app:jvmTest --tests "*SubidaConCharlaTorRealTest*"
 * ```
 * `PRIVCHAT_O181_MB` (12 por defecto), `PRIVCHAT_O181_RONDAS` (2 de cada, alternadas).
 */
class SubidaConCharlaTorRealTest {

    private companion object {
        const val CADA_MS = 150L
        const val TOPE_RONDA_MIN = 15L
    }

    private class Escritorio(val nombre: String, val servicios: ServiciosEscritorio) {
        val engine get() = servicios.engine
        val peerId: String get() = engine.peerId
    }

    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private val metricas = StringBuilder()
    private fun metrica(clave: String, valor: Any) {
        val linea = "$clave = $valor   [t=${s()} s]"
        println(">>> METRICA $linea")
        metricas.appendLine(linea)
    }

    private fun escritorio(raiz: File, nombre: String): Escritorio {
        val dir = File(raiz, nombre).apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para medir la subida".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = nombre)
        servicios.preferencias.condicionesAceptadas = true
        return Escritorio(nombre, servicios)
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

    private fun mensajes(e: Escritorio, chat: String) = e.engine.state.value.messages(chat)

    @Test
    fun cuantoTardaUnaSubidaPorTorConElContactoEscribiendoYSinEl() {
        assumeTrue("solo con PRIVCHAT_O181_TOR=1", System.getenv("PRIVCHAT_O181_TOR") == "1")
        val megas = System.getenv("PRIVCHAT_O181_MB")?.toIntOrNull() ?: 12
        val rondas = System.getenv("PRIVCHAT_O181_RONDAS")?.toIntOrNull() ?: 2
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-o181-tor").toFile()
        val ana = escritorio(raiz, "ana")
        val bruno = escritorio(raiz, "bruno")
        val informe = File("build/o181-tor").apply { mkdirs() }
        try {
            for (e in listOf(ana, bruno)) e.servicios.arrancar()
            assertTrue("los dos en línea", espera("Tor en los dos", 15) { listOf(ana, bruno).all { it.servicios.tor.status.value is TorStatus.Online } })
            metrica("tor.en_linea.segundos", s())
            bruno.engine.addContactFromInvitation(ana.engine.createInvitation("bruno"), "Ana")
            bruno.engine.sendText(ana.peerId, "hola ana")
            assertTrue(espera("Ana recibe el saludo", 15, paso = { bruno.engine.retryNow(ana.peerId) }) { mensajes(ana, bruno.peerId).any { it.body == "hola ana" } })
            ana.engine.sendText(bruno.peerId, "hola bruno")
            assertTrue(espera("Bruno recibe la respuesta", 15, paso = { ana.engine.retryNow(bruno.peerId) }) { mensajes(bruno, ana.peerId).any { it.body == "hola bruno" } })
            assertTrue(espera("y Ana la ve confirmada", 10, paso = { bruno.engine.retryNow(ana.peerId) }) {
                mensajes(ana, bruno.peerId).any { it.body == "hola bruno" && it.state == MessageState.ACKED }
            })
            metrica("emparejados.segundos", s())

            val contenido = ByteArray(megas * 1024 * 1024) { (it * 31 + it / 977).toByte() }
            var numero = 0
            val orden = (1..rondas).flatMap { listOf("sola", "charla") }
            for (variante in orden) {
                numero++
                val nombre = "medida-$numero-$variante.bin"
                val escritos = AtomicInteger()
                val seguir = AtomicBoolean(true)
                val marca = "r$numero-"
                val llegadosAntes = mensajes(ana, bruno.peerId).count { it.body.startsWith(marca) }
                val inicio = System.currentTimeMillis()
                ana.engine.sendAttachment(bruno.peerId, nombre, contenido)
                val charla = if (variante == "charla") {
                    thread(name = "charla", isDaemon = true) {
                        while (seguir.get()) {
                            runCatching { bruno.engine.sendText(ana.peerId, marca + escritos.incrementAndGet()) }
                            Thread.sleep(CADA_MS)
                        }
                    }
                } else null
                var llego = -1L
                var confirmado = -1L
                var total = 0
                val cortes = listOf(30, 60, 120, 180, 300, 600)
                val enCorte = LinkedHashMap<Int, Int>()
                while (System.currentTimeMillis() - inicio < TOPE_RONDA_MIN * 60_000 && (llego < 0 || confirmado < 0)) {
                    val pasado = (System.currentTimeMillis() - inicio) / 1000
                    val mio = mensajes(ana, bruno.peerId).firstOrNull { it.attachment?.name == nombre }
                    val progreso = mio?.attachment?.progreso
                    if (progreso != null) total = progreso.second
                    for (c in cortes) if (pasado >= c && c !in enCorte) enCorte[c] = progreso?.first ?: (if (mio?.state == MessageState.ACKED) total else 0)
                    if (llego < 0 && mensajes(bruno, ana.peerId).any { it.attachment?.name == nombre && it.attachment?.enCurso != true && it.attachment?.preparando == null }) {
                        llego = System.currentTimeMillis() - inicio
                    }
                    if (confirmado < 0 && mio?.state == MessageState.ACKED) confirmado = System.currentTimeMillis() - inicio
                    Thread.sleep(250)
                }
                seguir.set(false)
                charla?.join(5_000)
                val calla = System.currentTimeMillis() - inicio
                // Lo que le llega a Ana de la charla, dándole un minuto más para que se vacíe la cola de Bruno.
                if (variante == "charla") espera("la charla termina de llegar", 2) { mensajes(ana, bruno.peerId).count { it.body.startsWith(marca) } >= escritos.get() }
                val llegados = mensajes(ana, bruno.peerId).count { it.body.startsWith(marca) } - llegadosAntes
                metrica(
                    "ronda.$numero.$variante",
                    "megas=$megas fragmentos=$total llega_a_bruno_ms=$llego confirmado_en_ana_ms=$confirmado " +
                        "confirmados_a_los_s=$enCorte textos_de_bruno=${escritos.get()} llegados_a_ana=$llegados bruno_calla_ms=${if (variante == "charla") calla else -1}",
                )
                // Entre rondas, que la cola quede en calma.
                Thread.sleep(5_000)
            }
        } finally {
            File(informe, "metricas.txt").writeText(metricas.toString())
            for (e in listOf(ana, bruno)) runCatching { e.servicios.close() }
            runCatching { raiz.deleteRecursively() }
        }
    }
}
