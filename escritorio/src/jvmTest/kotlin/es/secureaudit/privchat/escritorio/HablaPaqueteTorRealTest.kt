package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.traduccion.GestorModelos
import es.secureaudit.p2pmsg.traduccion.ServicioTraduccion
import es.secureaudit.p2pmsg.transport.TorStatus
import java.io.File
import java.nio.file.Files
import kotlin.math.sqrt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * «Escuchar la traducción» con los servicios de verdad y sin pantalla
 * (docs/diseno-traduccion-chats.md §14.4): donde la voz es un paquete (Linux),
 * se baja **por Tor desde privchat.wiki**, se guarda cifrado, se carga desde
 * memoria y sintetiza; donde es la del sistema (Windows, macOS), sintetiza sin
 * bajar nada. En los dos casos sintetizar no deja ni un fichero nuevo en el
 * perfil.
 *
 * ```
 * gradlew :escritorio:jvmTest --tests "*HablaPaqueteTorRealTest*" -Dprivchat.interop=habla
 * ```
 */
class HablaPaqueteTorRealTest {

    private fun ficheros(dir: File) = dir.walkTopDown().filter { it.isFile }.map { it.relativeTo(dir).path }.toSortedSet()

    @Test
    fun elPaqueteBajaPorTorYLaVozSaleDeMemoria() {
        assumeTrue("se pide con -Dprivchat.interop=habla", System.getProperty("privchat.interop") == "habla")
        val minutos = System.getProperty("privchat.interop.minutos")?.toLongOrNull() ?: 40L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val dir = Files.createTempDirectory("privchat-habla").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para la voz".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = "Lectora")
        try {
            val t = servicios.traduccion
            assertTrue("sin motor de habla en esta plataforma", t.hablaDisponible)
            println("[habla] conPaquete=${t.hablaConPaquete}")
            if (t.hablaConPaquete) {
                assertEquals("sin paquete, falta el paquete", ServicioTraduccion.ResultadoHabla.FaltaPaquete, runBlocking { t.sintetizar("hola", "es") })
                assertFalse("Supertonic-3 no lee chino", t.hablaAdmite("zh"))
                servicios.arrancar()
                val limite = System.currentTimeMillis() + minutos * 60_000
                fun espera(que: String, condicion: () -> Boolean) {
                    val t0 = System.currentTimeMillis()
                    while (System.currentTimeMillis() < limite && !condicion()) Thread.sleep(1_000)
                    assertTrue("tiempo agotado: $que", condicion())
                    println("[habla] OK en ${(System.currentTimeMillis() - t0) / 1000} s: $que")
                }
                espera("Tor publicado") { servicios.tor.status.value is TorStatus.Online }
                t.descargarHabla()
                espera("paquete de voz sintética (${ServicioTraduccion.MIB_HABLA} MiB) por Tor") { t.estadoHabla() is GestorModelos.Estado.Listo }
            }
            assumeTrue("sin voz en español en este aparato", t.hablaAdmite("es"))
            val antes = ficheros(dir)
            for ((idioma, texto) in listOf("es" to "Buenos días. El tren sale a las ocho de la mañana.", "en" to "Good morning. The train leaves at eight.")) {
                if (!t.hablaAdmite(idioma)) continue
                val t0 = System.currentTimeMillis()
                val r = runBlocking { t.sintetizar(texto, idioma) }
                assertTrue("no sintetizó en $idioma: $r", r is ServicioTraduccion.ResultadoHabla.Hecha)
                val a = (r as ServicioTraduccion.ResultadoHabla.Hecha).audio
                val rms = sqrt(a.pcm.fold(0.0) { s, x -> s + x * x } / a.pcm.size)
                println("[habla] $idioma: ${a.pcm.size * 1000L / a.frecuencia} ms a ${a.frecuencia} Hz en ${System.currentTimeMillis() - t0} ms; rms ${"%.4f".format(rms)}")
                assertTrue("silencio en $idioma", rms > 0.01)
            }
            assertEquals("sintetizar no deja ficheros nuevos en el perfil", antes, ficheros(dir))
            if (t.hablaConPaquete) {
                runBlocking { t.borrarHabla() }
                assertEquals("borrado, vuelve a faltar", ServicioTraduccion.ResultadoHabla.FaltaPaquete, runBlocking { t.sintetizar("hola", "es") })
            }
        } finally {
            servicios.close()
            dir.deleteRecursively()
        }
    }
}
