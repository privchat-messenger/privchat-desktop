package es.secureaudit.privchat.escritorio

import es.secureaudit.privchat.escritorio.PerfilDePruebaPin.PIN
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/**
 * La autoprueba del fallo 124 con **muerte real del proceso** (2.24.1): un
 * proceso hijo ([HijoCambioDePin]) abre el perfil y pone o quita el PIN, y
 * muere de verdad a mitad —`Runtime.halt` en cada fase del cambio, o el padre
 * lo mata con `destroyForcibly` (TerminateProcess en Windows, SIGKILL en
 * Linux) en un momento cualquiera del recifrado de los adjuntos—, sin cerrar
 * la base ni soltar nada. Después el padre abre el perfil como la app en un
 * arranque en frío (PIN solo si el material lo pide) y comprueba que todo
 * abre, con su contenido, y que no queda nada a medias.
 *
 * El tamaño de los adjuntos sale de `PRIVCHAT_PINPC_MB` (por defecto 8 MB,
 * para que la suite no tarde); la autoprueba de la entrega se corre con 200.
 * El resultado de cada corte se apunta en `build/reports/pinpc-proceso.txt`.
 */
class CambioDePinPcProcesoJvmTest {

    private lateinit var raiz: File
    private val MB = (System.getenv("PRIVCHAT_PINPC_MB")?.toIntOrNull() ?: 8).coerceAtLeast(1)
    private val BYTES = 1024 * 1024
    private val informe = StringBuilder()

    @Before
    fun preparar() {
        raiz = Files.createTempDirectory("pinpc-proceso").toFile()
    }

    @After
    fun limpiar() {
        raiz.deleteRecursively()
        File("build/reports").mkdirs()
        File("build/reports/pinpc-proceso.txt").writeText(informe.toString())
    }

    private fun copiar(de: File, a: File) {
        a.deleteRecursively()
        de.walkTopDown().forEach { f ->
            val destino = File(a, f.relativeTo(de).path)
            if (f.isDirectory) destino.mkdirs() else Files.copy(f.toPath(), destino.toPath())
        }
    }

    private class Hijo(val salida: String, val codigo: Int, val ms: Long)

    /** Lanza el hijo; si [matarTrasMs] no es null, lo mata ese tiempo despues de «EMPIEZA». */
    private fun hijo(dir: File, aparato: File, poner: Boolean, fase: FaseDeCorte?, matarTrasMs: Long? = null): Hijo {
        val java = File(System.getProperty("java.home"), "bin/java").path
        val pb = ProcessBuilder(
            java, "-cp", System.getProperty("java.class.path"),
            "-Djava.library.path=" + System.getProperty("java.library.path"),
            HijoCambioDePin::class.java.name,
            dir.absolutePath, aparato.absolutePath, if (poner) "poner" else "quitar", fase?.name ?: "NINGUNA",
        ).redirectErrorStream(true)
        val t0 = System.nanoTime()
        val p = pb.start()
        val salida = StringBuilder()
        val lector = Thread {
            p.inputStream.bufferedReader().forEachLine { linea ->
                synchronized(salida) { salida.appendLine(linea) }
            }
        }.also { it.isDaemon = true; it.start() }
        if (matarTrasMs != null) {
            val limite = System.currentTimeMillis() + 120_000
            while (synchronized(salida) { "EMPIEZA" !in salida } && p.isAlive && System.currentTimeMillis() < limite) Thread.sleep(5)
            Thread.sleep(matarTrasMs)
            p.destroyForcibly()
        }
        assertTrue("el hijo no termino", p.waitFor(10, TimeUnit.MINUTES))
        lector.join(5_000)
        return Hijo(synchronized(salida) { salida.toString() }, p.exitValue(), (System.nanoTime() - t0) / 1_000_000)
    }

    @Test
    fun ponerYQuitarElPinMatandoElProcesoEnCadaFase() {
        val aparato = File(raiz, "aparato.key")
        val sellado = SelladoDePrueba(aparato)
        // Las plantillas: sin PIN (para poner) y con PIN (para quitar), con MB adjuntos de 1 MiB.
        val sinPin = File(raiz, "plantilla-sin-pin")
        val peer = AlmacenEscritorio.estrenarConDispositivo(sinPin, sellado).use { a ->
            PerfilDePruebaPin.sembrar(a, MB, BYTES)
            a.identity.peerId
        }
        val conPin = File(raiz, "plantilla-con-pin")
        copiar(sinPin, conPin)
        AlmacenEscritorio.abrirConDispositivo(conPin, sellado, null).use { it.ponerPin(PIN) }
        informe.appendLine("Autoprueba del cambio de PIN con muerte real del proceso: $MB adjuntos de 1 MiB ($MB MiB), ${System.getProperty("os.name")}")

        for (poner in listOf(true, false)) {
            val accion = if (poner) "poner" else "quitar"
            val plantilla = if (poner) sinPin else conPin
            // Primero entero, para medir cuanto dura y elegir los momentos de los cortes al azar.
            val dirEntero = File(raiz, "corrida")
            copiar(plantilla, dirEntero)
            val entero = hijo(dirEntero, aparato, poner, null)
            assertTrue("$accion entero: ${entero.salida}", "TERMINADO" in entero.salida)
            val duracion = Regex("TERMINADO (\\d+) ms").find(entero.salida)!!.groupValues[1].toLong()
            comprobarComoLaApp(dirEntero, sellado, peer, esperaPin = poner, rotulo = "$accion entero")
            informe.appendLine("$accion entero: ${duracion} ms de cambio; abre y todo legible")

            val fases = if (poner) FaseDeCorte.AL_PONER else FaseDeCorte.AL_QUITAR
            for (fase in fases) {
                copiar(plantilla, dirEntero)
                val h = hijo(dirEntero, aparato, poner, fase)
                assertEquals("$accion/$fase murio con halt: ${h.salida}", 137, h.codigo)
                val esperaPin = if (fase.conmutado) poner else !poner
                comprobarComoLaApp(dirEntero, sellado, peer, esperaPin, "$accion/$fase")
                informe.appendLine("$accion, halt en $fase: el arranque abre ${if (esperaPin) "con" else "sin"} PIN; todo legible")
            }
            for (fraccion in listOf(0.15, 0.4, 0.65, 0.9)) {
                copiar(plantilla, dirEntero)
                val ms = (duracion * fraccion).toLong()
                val h = hijo(dirEntero, aparato, poner, null, matarTrasMs = ms)
                val murio = "TERMINADO" !in h.salida
                val pideAhora = AlmacenEscritorio.pinActivo(dirEntero, sellado)
                comprobarComoLaApp(dirEntero, sellado, peer, esperaPin = pideAhora, rotulo = "$accion/kill@$ms")
                informe.appendLine("$accion, destroyForcibly a los $ms ms (${(fraccion * 100).toInt()} %): ${if (murio) "murio a mitad" else "termino antes"}; el arranque abre ${if (pideAhora) "con" else "sin"} PIN; todo legible")
            }
        }
        println(informe)
    }

    private fun comprobarComoLaApp(dir: File, sellado: SelladoDePrueba, peer: String, esperaPin: Boolean, rotulo: String) {
        assertEquals("$rotulo: el material pide PIN", esperaPin, AlmacenEscritorio.pinActivo(dir, sellado))
        AlmacenEscritorio.abrirConDispositivo(dir, sellado, if (esperaPin) PIN else null).use { a ->
            assertEquals("$rotulo: misma identidad", peer, a.identity.peerId)
            PerfilDePruebaPin.comprobar(a, MB, BYTES)
        }
    }
}
