package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.TorStatus
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Tor **de verdad** desde el escritorio: sale a la red y tarda minutos, asi
 * que **no corre sola**. Se pide a mano:
 *
 * ```
 * gradlew :escritorio:test --tests "*TorRealTest*" -Dprivchat.tor=1
 * gradlew :escritorio:test --tests "*TorRealTest*" -Dprivchat.tor=1 \
 *     -Dprivchat.tor.log=info,tor_chanmgr=debug,tor_dirmgr=debug \
 *     -Dprivchat.tor.minutos=8
 * ```
 *
 * Los registros de arti **no** van por defecto: dicen con que repetidores se
 * habla, y eso es justo lo que esta aplicacion existe para no filtrar. Se
 * encienden solo cuando alguien esta diagnosticando.
 *
 * Que afirma: que el servicio onion **se publica**, que es lo unico que
 * demuestra que este ordenador es alcanzable. Si no se publica, imprime el
 * ultimo estado y lo que arti dejo en disco, que es lo que hace falta para
 * saber si el problema es de la red, del binario o de algo que filtra en medio.
 */
class TorRealTest {

    private lateinit var dir: File
    private val frase = "una frase larga de prueba para el escritorio".toCharArray()

    @Before
    fun preparar() {
        dir = Files.createTempDirectory("privchat-tor-real").toFile()
    }

    @After
    fun limpiar() {
        dir.deleteRecursively()
    }

    @Test
    fun elServicioOnionSePublica() {
        if (System.getProperty("privchat.tor") != "1") {
            println("TorRealTest: saltada (se pide con -Dprivchat.tor=1)")
            return
        }
        val minutos = System.getProperty("privchat.tor.minutos")?.toLongOrNull() ?: 5L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())

        // Experimento: crear a mano el directorio de blobs del almacen de
        // directorio de arti. En WSL, donde arranca, existe; en Windows no
        // aparece nunca, y el rastro se corta justo cuando tocaria escribir
        // ahi. Si con el creado arranca, el fallo es la creacion de esa
        // carpeta; si no, se descarta y a otra cosa.
        if (System.getProperty("privchat.tor.blobs") == "1") {
            File(dir, "tor_cache/dir_blobs").mkdirs()
            println("Creado a mano tor_cache/dir_blobs")
        }
        val almacen = AlmacenEscritorio.estrenar(dir, frase.copyOf())
        val servicios = ServiciosEscritorio(
            almacen,
            logArti = System.getProperty("privchat.tor.log").orEmpty(),
            // Sin relleno: aqui se mide si publica, no si tapa.
            relleno = false,
        )
        try {
            servicios.arrancar()
            val limite = System.currentTimeMillis() + minutos * 60_000
            var ultimo: TorStatus = servicios.tor.status.value
            while (System.currentTimeMillis() < limite) {
                ultimo = servicios.tor.status.value
                if (ultimo is TorStatus.Online) break
                Thread.sleep(5_000)
                println("  … ${resumen(ultimo)}  (${estadoEnDisco()})")
            }
            if (ultimo !is TorStatus.Online) {
                println("Tor NO publico en $minutos min. Ultimo estado: ${resumen(ultimo)}")
                println("Lo que arti dejo en disco: ${estadoEnDisco()}")
            } else {
                println("Servicio onion publicado: ${(ultimo as TorStatus.Online).onionAddress}")
            }
            assertTrue("el servicio onion no se publico en $minutos min", ultimo is TorStatus.Online)
        } finally {
            servicios.close()
        }
    }

    /**
     * El tamano de la cache de directorio y si hay guardianes. Es el dato que
     * distingue «no llega al consenso» (se queda en 64 KiB) de «no encuentra
     * guardianes»: sin esto, un fallo de red y uno de filtrado se parecen.
     */
    private fun estadoEnDisco(): String {
        val cache = File(dir, "tor_cache/dir.sqlite3")
        val guardias = File(dir, "tor_state/state/guards.json")
        val vanguards = File(dir, "tor_state/state/vanguards.json")
        return "dir.sqlite3 ${if (cache.isFile) cache.length() / 1024 else 0} KiB, " +
            "guardianes ${if (guardias.isFile) "si" else "no"}, " +
            "vanguards ${if (vanguards.isFile) "si" else "no"}"
    }

    private fun resumen(estado: TorStatus): String = when (estado) {
        is TorStatus.Online -> "en linea (${estado.onionAddress})"
        is TorStatus.Bootstrapping -> "arrancando"
        is TorStatus.Stopped -> "parado"
        is TorStatus.Unavailable -> "sin biblioteca nativa"
        is TorStatus.Failed -> "fallo: ${estado.reason}"
    }
}
