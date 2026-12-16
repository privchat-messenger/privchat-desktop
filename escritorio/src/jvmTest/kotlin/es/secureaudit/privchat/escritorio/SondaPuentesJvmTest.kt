package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.p2pmsg.transport.TorTransport
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.security.SecureRandom

/**
 * La sonda de los puentes incorporados (implementacion.md §8.39, fallo 77):
 * cada línea **por separado**, con perfil nuevo, SOLO ese puente y Tor real,
 * y dos preguntas: ¿publica el onion? ¿vuelve la autoprueba? Escribe una
 * tabla en `PRIVCHAT_SONDA_SALIDA` (o junto al fichero de entrada) con la
 * línea, el resultado y los segundos, para dejar solo las que pasan, las
 * más rápidas primero. No corre sola:
 *
 *     PRIVCHAT_SONDA_PUENTES=C:/ruta/candidatos.txt gradlew :escritorio:jvmTest --tests '*SondaPuentes*'
 */
class SondaPuentesJvmTest {

    private data class Resultado(val linea: String, val red: Boolean, val autoprueba: Boolean, val segundos: Long, val nota: String)

    @Test
    fun cadaPuentePorSeparado() {
        val entrada = System.getenv("PRIVCHAT_SONDA_PUENTES")
        assumeTrue("solo con PRIVCHAT_SONDA_PUENTES", entrada != null)
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val lyrebird = binarioTransportesPlataforma()
        assertTrue("hace falta lyrebird (obfs4/webtunnel)", lyrebird.isNotEmpty())
        val lineas = File(entrada!!).readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        val salida = File(System.getenv("PRIVCHAT_SONDA_SALIDA") ?: (File(entrada).parent + File.separator + "sonda-resultados.txt"))
        val plazoRedMs = (System.getenv("PRIVCHAT_SONDA_PLAZO") ?: "150").toLong() * 1000
        println(">>> ${lineas.size} candidatos, lyrebird en $lyrebird, plazo de red ${plazoRedMs / 1000} s")
        val resultados = mutableListOf<Resultado>()
        for ((i, linea) in lineas.withIndex()) {
            val dir = directorioTemporalDePrueba("privchat-sonda-$i")
            try {
                val clave = ByteArray(32).also { SecureRandom().nextBytes(it) }
                val tor = TorTransport(
                    stateDir = File(dir, "tor_state"),
                    cacheDir = File(dir, "tor_cache"),
                    onionKeyVault = File(dir, "tor_hsid.bin"),
                    contentKey = clave,
                    logFilter = "",
                    bridges = { linea },
                    ptBinary = lyrebird,
                )
                val t0 = System.currentTimeMillis()
                var estado: TorStatus? = null
                val hilo = Thread({ estado = runCatching { tor.start() }.getOrNull() }, "sonda-tor-$i").apply { isDaemon = true; start() }
                hilo.join(plazoRedMs)
                val online = estado is TorStatus.Online
                val tRed = (System.currentTimeMillis() - t0) / 1000
                var auto = false
                var tAuto = 0L
                if (online) {
                    // Como la ventana del escritorio (fallo 77): varios intentos, porque el
                    // descriptor recién subido tarda en estar en los directorios.
                    val fin = System.currentTimeMillis() + 180_000
                    while (System.currentTimeMillis() < fin && !auto) {
                        auto = runCatching { tor.selfTest(90_000) }.getOrDefault(false)
                        if (!auto) Thread.sleep(10_000)
                    }
                    tAuto = (System.currentTimeMillis() - t0) / 1000
                }
                val nota = when {
                    !hilo.isAlive && estado == null -> "arranque con error"
                    hilo.isAlive -> "sin red en ${plazoRedMs / 1000} s"
                    estado is TorStatus.Failed -> "fallo: ${(estado as TorStatus.Failed).reason}"
                    !online -> "estado $estado"
                    auto -> "ok"
                    else -> "con red, sin autoprueba"
                }
                val r = Resultado(linea, online, auto, if (auto) tAuto else tRed, nota)
                resultados += r
                println(">>> [${i + 1}/${lineas.size}] ${linea.take(60)}… → ${r.nota} (${r.segundos} s)")
                runCatching { tor.stop() }
                if (hilo.isAlive) hilo.join(5_000)
            } finally {
                runCatching { dir.deleteRecursively() }
            }
        }
        val pasan = resultados.filter { it.autoprueba }.sortedBy { it.segundos }
        salida.printWriter().use { w ->
            w.println("# Sonda de puentes, ${java.time.LocalDate.now()}: ${resultados.size} candidatos, ${pasan.size} pasan (red + autoprueba), ordenados por rapidez")
            w.println("# PASAN")
            pasan.forEach { w.println("${it.segundos}s\t${it.linea}") }
            w.println("# NO PASAN")
            resultados.filter { !it.autoprueba }.forEach { w.println("${it.nota}\t${it.linea}") }
        }
        println(">>> resultados en $salida: ${pasan.size} de ${resultados.size} pasan")
    }
}
