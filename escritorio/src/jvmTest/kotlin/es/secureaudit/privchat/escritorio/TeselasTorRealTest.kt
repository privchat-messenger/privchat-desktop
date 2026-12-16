package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.mapa.GestorMapas
import es.secureaudit.p2pmsg.mapa.PlantillaTeselas
import es.secureaudit.p2pmsg.mapa.Proyeccion
import es.secureaudit.p2pmsg.mapa.Tesela
import es.secureaudit.p2pmsg.transport.TorStatus
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/**
 * Las teselas del mapa **por Tor de verdad**, por el mismo camino que la
 * aplicación: `ServiciosEscritorio.mapas` → `TorTransport.torHttpGetBytes` →
 * `nativeTorHttpGet` (docs/diseno-lugar-en-mapa.md §12, fases 0 y 3). Sale a
 * la red y tarda minutos, así que **no corre sola**:
 *
 * ```
 * set PRIVCHAT_TESELAS_TOR=1
 * set PRIVCHAT_TESELAS_PLANTILLA=http://<onion>.onion/{z}/{x}/{y}.png
 * gradlew :escritorio:jvmTest --tests "*TeselasTorRealTest*"
 * ```
 *
 * El servidor es el de la fase 0: `pruebas/teselas-tor` en modo `servir`
 * (un .onion propio en la VM Kali con las 50 teselas sintéticas de
 * `docs/mediciones/lugar-fase0-generar.py`). Pide esas 50 alrededor de la
 * Puerta del Sol de z12 a z18, más una que el servidor no tiene (el 404 se
 * recuerda), y apunta bytes y tiempos. Nada de lo que baja se queda: el
 * perfil es de usar y tirar.
 */
class TeselasTorRealTest {

    private lateinit var dir: File

    @Before fun preparar() { dir = Files.createTempDirectory("privchat-teselas-tor").toFile() }
    @After fun limpiar() { dir.deleteRecursively() }

    /** Las 50 de la fase 0: las mismas cuentas que el generador. */
    private fun lista(): List<Tesela> {
        val l = mutableListOf<Tesela>()
        val vecinos = listOf(0 to 0, 1 to 0, 0 to 1, -1 to 0, 0 to -1, 1 to 1, -1 to -1, 1 to -1)
        for (z in 12..18) {
            val c = Proyeccion.teselaDe(40.4168, -3.7038, z)
            for ((dx, dy) in vecinos.take(if (z < 18) 8 else 2)) l.add(Tesela(z, c.x + dx, c.y + dy))
        }
        return l
    }

    @Test
    fun cincuentaTeselasPorTorReal() {
        assumeTrue("se pide con PRIVCHAT_TESELAS_TOR=1", System.getenv("PRIVCHAT_TESELAS_TOR") == "1")
        val plantilla = System.getenv("PRIVCHAT_TESELAS_PLANTILLA").orEmpty()
        assumeTrue("falta PRIVCHAT_TESELAS_PLANTILLA", plantilla.isNotBlank())
        val minutos = System.getenv("PRIVCHAT_TESELAS_MINUTOS")?.toLongOrNull() ?: 6L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para las teselas".toCharArray())
        val servicios = ServiciosEscritorio(almacen, relleno = false)
        try {
            servicios.arrancar()
            val limite = System.currentTimeMillis() + minutos * 60_000
            while (System.currentTimeMillis() < limite && servicios.tor.status.value !is TorStatus.Online) Thread.sleep(2_000)
            val estado = servicios.tor.status.value
            assertTrue("Tor no publicó en $minutos min: $estado (antivirus que intercepta TLS: M-3)", estado is TorStatus.Online)
            val g = servicios.mapas
            // http:// a clearnet: rechazada antes de salir nada.
            assertTrue(g.guardarPlantilla("http://teselas.ejemplo.org/{z}/{x}/{y}.png") is PlantillaTeselas.Resultado.Invalida)
            assertTrue(g.guardarPlantilla(plantilla) is PlantillaTeselas.Resultado.Valida)
            assertTrue(g.ponerEnLinea(true))
            val teselas = lista()
            val t0 = System.nanoTime()
            val tiempos = runBlocking {
                teselas.map { t ->
                    async {
                        val a = System.nanoTime()
                        val r = g.tesela(t)
                        Triple(t, r, (System.nanoTime() - a) / 1_000_000)
                    }
                }.awaitAll()
            }
            val total = (System.nanoTime() - t0) / 1_000_000
            println("tesela,resultado,bytes,ms (con la espera de turno)")
            for ((t, r, ms) in tiempos) {
                val b = (r as? GestorMapas.Resultado.Lista)?.bytes?.size ?: 0
                println("$t,${if (r is GestorMapas.Resultado.Lista) "ok" else (r as GestorMapas.Resultado.Falta).motivo},$b,$ms")
            }
            val buenas = tiempos.count { it.second is GestorMapas.Resultado.Lista }
            println("# $buenas/${teselas.size} en $total ms; ${g.bytesPorTor.value} bytes por Tor; máximo a la vez ${g.maximoEnVuelo}")
            assertTrue(g.maximoEnVuelo <= GestorMapas.CONCURRENCIA)
            assertTrue("llegaron $buenas de ${teselas.size}", buenas >= teselas.size * 9 / 10)
            // Repetir: todo de la caché cifrada, ni un byte más por Tor.
            val antes = g.bytesPorTor.value
            runBlocking { teselas.forEach { g.tesela(it) } }
            assertEquals(antes, g.bytesPorTor.value)
            // Una que el servidor no tiene: un 404, que no se repite.
            val falta = Tesela(5, 0, 0)
            runBlocking { g.tesela(falta); g.tesela(falta) }
            assertEquals("el 404 no se vuelve a pedir", 1L, g.indice.fuentes().sumOf { f -> if (g.indice.tesela(f.id, falta)?.fichero == null && g.indice.tesela(f.id, falta) != null) 1L else 0L })
        } finally {
            servicios.close()
        }
    }
}
