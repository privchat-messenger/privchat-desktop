package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.TorStatus
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Tor **de verdad**, como [TorRealTest], pero afirmando lo que importa desde
 * el fallo 80: que «publicado» pasa a **alcanzable** solo, sin que nadie
 * pulse nada. `ServiciosEscritorio.arrancar()` lanza la primera autoprueba al
 * ponerse en linea y `TorTransport.alcanzable` tiene que ponerse a `true`
 * con ella; la ventana pinta «publicado; comprobando…» hasta entonces.
 *
 * No corre sola (sale a la red, tarda minutos):
 *
 * ```
 * gradlew :escritorio:jvmTest --tests "*TorAlcanzableRealTest*" -Dprivchat.tor=1
 * ```
 */
class TorAlcanzableRealTest {

    private lateinit var dir: File

    @Before
    fun preparar() {
        dir = Files.createTempDirectory("privchat-tor-alcanzable").toFile()
    }

    @After
    fun limpiar() {
        dir.deleteRecursively()
    }

    @Test
    fun publicadoPasaAAlcanzableSolo() {
        if (System.getProperty("privchat.tor") != "1") {
            println("TorAlcanzableRealTest: saltada (se pide con -Dprivchat.tor=1)")
            return
        }
        val minutos = System.getProperty("privchat.tor.minutos")?.toLongOrNull() ?: 5L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para el escritorio".toCharArray())
        val servicios = ServiciosEscritorio(
            almacen,
            logArti = System.getProperty("privchat.tor.log").orEmpty(),
            relleno = false,
        )
        try {
            // Antes de arrancar no es alcanzable: nadie lo ha comprobado.
            assertTrue(!servicios.torAlcanzable.value)
            servicios.arrancar()
            val limite = System.currentTimeMillis() + minutos * 60_000
            var enLinea: Long? = null
            while (System.currentTimeMillis() < limite) {
                val estado = servicios.estadoTor.value
                if (estado is TorStatus.Online && enLinea == null) {
                    enLinea = System.currentTimeMillis()
                    println("Publicado a los ${(enLinea - (limite - minutos * 60_000)) / 1000} s; alcanzable=${servicios.torAlcanzable.value}")
                }
                if (servicios.torAlcanzable.value) break
                Thread.sleep(2_000)
            }
            val ahora = System.currentTimeMillis()
            println(
                "alcanzable=${servicios.torAlcanzable.value} · estado=${servicios.estadoTor.value::class.simpleName}" +
                    (enLinea?.let { " · ${(ahora - it) / 1000} s desde publicado" } ?: ""),
            )
            assertTrue("el servicio onion no se publico en $minutos min", enLinea != null)
            assertTrue("publicado pero la autoprueba no volvio sola en $minutos min", servicios.torAlcanzable.value)
        } finally {
            servicios.close()
        }
    }
}
