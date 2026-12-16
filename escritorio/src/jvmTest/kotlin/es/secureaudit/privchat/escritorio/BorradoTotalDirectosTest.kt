package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.storage.SelladoPassphrase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.SecureRandom

/**
 * O290, P1 (29-11-2026): «Borrar todo» y el PIN de pánico del escritorio y del iPhone **sobrescriben** lo guardado de
 * los directos de canal. Antes solo lo desenlazaban, y como no lo cifra la clave del aparato sino la de lectura del
 * canal, lo que se recuperase del disco se abría con la invitación.
 *
 * Lo que queda en el disco se mira con un enlace duro hecho antes de borrar: apunta a los mismos bloques.
 */
class BorradoTotalDirectosTest {

    private lateinit var dir: File
    private val frase = "abeja rio nube ancla musgo pluma".toCharArray()
    private val azar = SecureRandom()

    @Before
    fun preparar() {
        dir = Files.createTempDirectory("privchat-borrado-directos").toFile()
    }

    @After
    fun limpiar() {
        dir.deleteRecursively()
    }

    private fun espera(que: String, ms: Long = 60_000, condicion: () -> Boolean) {
        val fin = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < fin) {
            if (condicion()) return
            Thread.sleep(20)
        }
        assertTrue("tiempo agotado esperando: $que", condicion())
    }

    /** Un directo guardado de mentira en [carpeta]: [segmentos] ficheros de [bytes] bytes de ruido, como los cifrados. */
    private fun directo(carpeta: File, segmentos: Int = 6, bytes: Int = 200_000): File {
        carpeta.mkdirs()
        for (n in 0 until segmentos) File(carpeta, "$n.seg").writeBytes(ByteArray(bytes).also { azar.nextBytes(it) })
        return carpeta
    }

    private class Testigo(val enlace: File, val antes: ByteArray) {
        fun sobrescrito(cuando: String) {
            val ahora = enlace.readBytes()
            assertEquals("$cuando: el fichero conserva su tamaño", antes.size, ahora.size)
            val iguales = antes.indices.count { antes[it] == ahora[it] }
            assertTrue("$cuando: en el disco siguen los bytes guardados ($iguales de ${antes.size} iguales); no se ha sobrescrito", iguales < antes.size / 20)
        }
    }

    private var testigos = 0
    private fun testigoDe(f: File): Testigo {
        val enlace = File(dir.parentFile, "${dir.name}-testigo-${testigos++}.bin").also { it.deleteOnExit() }
        Files.createLink(enlace.toPath(), f.toPath())
        return Testigo(enlace, f.readBytes())
    }

    private fun apartadas() = dir.listFiles().orEmpty().filter { it.name.startsWith(AlmacenEscritorio.DIRECTOS_APARTADOS) }

    @Test
    fun elBorradoTotalSobrescribeLoGuardadoDeLosDirectos() {
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).close()
        val id = "0123456789abcdef0123456789abcdef"
        directo(File(dir, "directos/$id"))
        val testigo = testigoDe(File(dir, "directos/$id/3.seg"))

        AlmacenEscritorio.destruir(dir)

        // Al volver, lo de siempre ya está destruido: el sello, la base, y no hay almacén que abrir.
        assertFalse(File(dir, SelladoPassphrase.FICHERO).exists())
        assertFalse(File(dir, AlmacenEscritorio.BASE).exists())
        assertFalse(AlmacenEscritorio.existe(dir))
        // Y `directos/` ya no está con su nombre: el perfil que venga después estrena carpeta.
        assertFalse(File(dir, "directos").exists())
        // Un perfil nuevo en la misma carpeta guarda un directo mientras lo viejo se sobrescribe: no se le toca.
        val nuevo = directo(File(dir, "directos/fedcba9876543210fedcba9876543210"), segmentos = 2, bytes = 50_000)
        val delNuevo = File(nuevo, "0.seg").readBytes()

        espera("lo apartado se sobrescribe y desaparece") { apartadas().isEmpty() }
        testigo.sobrescrito("tras «Borrar todo»")
        assertTrue("lo del perfil nuevo sigue entero", delNuevo.contentEquals(File(nuevo, "0.seg").readBytes()))
        assertEquals(2, nuevo.listFiles()!!.size)
    }

    /** El proceso murió a mitad: lo apartado sigue con su nombre, y lo que la app llama al arrancar lo termina. */
    @Test
    fun siElProcesoMuereAMitadElArranqueSiguienteTermina() {
        val resto = File(dir, AlmacenEscritorio.DIRECTOS_APARTADOS + "1795900000000")
        directo(File(resto, "0123456789abcdef0123456789abcdef"))
        directo(File(resto, "00112233445566778899aabbccddeeff"), segmentos = 3)
        val testigo = testigoDe(File(resto, "00112233445566778899aabbccddeeff/2.seg"))
        // No hay perfil ninguno (se destruyó): da igual, se termina.
        assertFalse(AlmacenEscritorio.existe(dir))

        assertEquals("había una carpeta a medias", 1, AlmacenEscritorio.triturarDirectosApartados(dir, esperar = true))
        assertFalse(resto.exists())
        testigo.sobrescrito("lo que quedó a medias")
        assertEquals("y ya no queda nada que terminar", 0, AlmacenEscritorio.triturarDirectosApartados(dir, esperar = true))
    }

    /** Sin directos guardados, el borrado total es el de siempre y no deja nada apartado. */
    @Test
    fun sinDirectosGuardadosNoQuedaNadaApartado() {
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).close()
        AlmacenEscritorio.destruir(dir)
        assertTrue(apartadas().isEmpty())
        assertEquals(0, AlmacenEscritorio.triturarDirectosApartados(dir, esperar = true))
    }

    /**
     * Una MEDIDA, a petición (`PRIVCHAT_MEDIR_BORRADO=<carpeta>`): con un directo de cuatro horas con vídeo en disco
     * (1440 ficheros, 377 MB), cuánto tarda en volver el borrado total —que es lo que espera quien teclea el PIN de
     * pánico— y cuánto después termina de sobrescribirse lo guardado. Deja `medida-borrado-total.txt`.
     */
    @Test
    fun cuantoTardaElBorradoTotalConUnDirectoDeCuatroHoras() {
        val carpeta = System.getenv("PRIVCHAT_MEDIR_BORRADO")
        assumeTrue("medida a petición: PRIVCHAT_MEDIR_BORRADO=<carpeta>", !carpeta.isNullOrBlank())
        val salida = StringBuilder()
        fun di(linea: String) {
            println(linea)
            salida.append(linea).append('\n')
        }
        di("El borrado total con directos guardados: ${System.getProperty("os.name")}, Java ${System.getProperty("java.version")}")
        for ((nombre, segmentos, bytes) in listOf(Triple("sin directos guardados", 0, 0), Triple("vídeo, 4 h (377 MB)", 1440, 262_144), Triple("solo voz, 4 h (39 MB)", 2400, 16_384))) {
            for (vuelta in 1..2) {
                val d = File(carpeta!!, "perfil").also { it.deleteRecursively(); it.mkdirs() }
                AlmacenEscritorio.estrenar(d, frase.copyOf()).close()
                if (segmentos > 0) directo(File(d, "directos/0123456789abcdef0123456789abcdef"), segmentos, bytes)
                val t0 = System.nanoTime()
                AlmacenEscritorio.destruir(d)
                val vuelve = (System.nanoTime() - t0) / 1_000_000
                val selloFuera = !File(d, SelladoPassphrase.FICHERO).exists() && !File(d, AlmacenEscritorio.BASE).exists()
                while (d.listFiles().orEmpty().any { it.name.startsWith(AlmacenEscritorio.DIRECTOS_APARTADOS) }) Thread.sleep(10)
                val termina = (System.nanoTime() - t0) / 1_000_000
                di("%-26s vuelta %d: el borrado total vuelve a los %5d ms (sello y base destruidos: %s); lo guardado termina de sobrescribirse a los %6d ms".format(
                    nombre, vuelta, vuelve, if (selloFuera) "sí" else "NO", termina))
                d.deleteRecursively()
            }
        }
        File(carpeta!!, "medida-borrado-total.txt").writeText(salida.toString())
    }
}
