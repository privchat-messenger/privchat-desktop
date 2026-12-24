package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.storage.Deposito
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/**
 * El depósito de «Guardar desde otras apps» con un almacén de verdad
 * (docs/diseno-diario-notas.md §5.3 B; fase 3): apagado de fábrica, quien
 * deja no puede leer, la recogida vacía la carpeta y el pánico se la lleva.
 */
class DepositoNotasTest {

    private lateinit var dir: File
    private val frase = "abeja rio nube ancla musgo pluma".toCharArray()

    @Before fun preparar() {
        dir = Files.createTempDirectory("privchat-deposito").toFile()
        System.setProperty("privchat.deposito", "1")
    }

    @After fun limpiar() {
        System.clearProperty("privchat.deposito")
        dir.deleteRecursively()
    }

    private val carpeta get() = File(dir, DepositoNotas.CARPETA)

    private fun deposito(a: AlmacenEscritorio) = DepositoNotas(carpeta, File(dir, DepositoNotas.TEMPORAL), a.storage)

    @Test
    fun apagadoDeFabricaYNadiePuedeDejarNada() {
        AlmacenEscritorio.estrenar(Fichero(dir.absolutePath), frase.copyOf()).use { a ->
            val d = deposito(a)
            assertFalse(d.encendido())
            d.asegurar()
            assertFalse("apagado no crea la carpeta", carpeta.exists())
            assertNull(DepositoNotas.dejar(carpeta, "t", "x", null, emptyList()))
        }
    }

    @Test
    fun loDejadoConLaBaseCerradaSeRecogeAlAbrirla() {
        val raiz = Fichero(dir.absolutePath)
        AlmacenEscritorio.estrenar(raiz, frase.copyOf()).use { a -> deposito(a).poner(true) }
        assertTrue(File(carpeta, Deposito.FICHERO_PUBLICA).isFile)

        // Con la base cerrada: solo está la pública. Se dejan un texto y dos ficheros.
        val foto = File(dir, "origen.bin").apply { writeBytes(ByteArray(300_000) { (it % 251).toByte() }) }
        val raro = File(dir, "..raro: nombre?.txt".replace(":", "").replace("?", "")).apply { writeText("hola") }
        val dejado = DepositoNotas.dejar(carpeta, "Un título", "https://example.org/", "mi nota", listOf(foto, raro))!!
        assertEquals(0L, dejado.length() % Deposito.MULTIPLO)
        assertFalse(String(dejado.readBytes(), Charsets.ISO_8859_1).contains("example.org"))
        assertNull("no queda parcial", carpeta.listFiles()!!.firstOrNull { it.name.endsWith(".tmp") })

        AlmacenEscritorio.abrir(raiz, frase.copyOf()).use { a ->
            val d = deposito(a)
            assertTrue(d.encendido())
            val vistos = ArrayList<Pair<String?, List<ByteArray>>>()
            val n = d.recoger { r -> vistos += r.texto to r.ficheros.map { it.readBytes() } }
            assertEquals(1, n)
            assertEquals("Un título\nhttps://example.org/\nmi nota", vistos[0].first)
            assertArrayEquals(foto.readBytes(), vistos[0].second[0])
            assertEquals("hola", String(vistos[0].second[1]))
            assertFalse("el depósito recogido se borra", dejado.exists())
            assertFalse("lo descifrado de paso no se queda", File(dir, DepositoNotas.TEMPORAL).listFiles().orEmpty().isNotEmpty())
            assertEquals(0, d.recoger { fail("no quedaba nada") })
        }
    }

    @Test
    fun unDepositoRotoSeDescartaYUnoQueFallaAlEntregarSeQueda() {
        val raiz = Fichero(dir.absolutePath)
        AlmacenEscritorio.estrenar(raiz, frase.copyOf()).use { a ->
            val d = deposito(a)
            d.poner(true)
            val bueno = DepositoNotas.dejar(carpeta, null, "uno", null, emptyList())!!
            val roto = File(carpeta, Deposito.nombreAlAzar()).apply { writeBytes(bueno.readBytes().copyOf(2000)) }
            File(carpeta, "ajeno.txt").writeText("no es un depósito")
            assertEquals(0, d.recoger { throw IllegalStateException("la base se cerró a mitad") })
            assertTrue("el que falló al entregarse sigue ahí", bueno.exists())
            assertFalse("el roto se descarta", roto.exists())
            val textos = ArrayList<String?>()
            assertEquals(1, d.recoger { textos += it.texto })
            assertEquals(listOf<String?>("uno"), textos)
            assertTrue("lo que no es un depósito no se toca", File(carpeta, "ajeno.txt").exists())
        }
    }

    @Test
    fun apagarYElPanicoSeLlevanLaCarpeta() {
        val raiz = Fichero(dir.absolutePath)
        AlmacenEscritorio.estrenar(raiz, frase.copyOf()).use { a ->
            val d = deposito(a)
            d.poner(true)
            DepositoNotas.dejar(carpeta, null, "pendiente", null, emptyList())!!
            d.poner(false)
            assertFalse(d.encendido())
            assertFalse(carpeta.exists())
            // Encender otra vez da un par nuevo: lo de antes no se abriría.
            d.poner(true)
            DepositoNotas.dejar(carpeta, null, "otro", null, emptyList())!!
        }
        assertTrue(carpeta.isDirectory)
        AlmacenEscritorio.destruir(raiz)
        assertFalse("el pánico se lleva la carpeta del depósito", carpeta.exists())
    }

    @Test
    fun llenoNoGuarda() {
        AlmacenEscritorio.estrenar(Fichero(dir.absolutePath), frase.copyOf()).use { a ->
            deposito(a).poner(true)
            repeat(Deposito.MAX_DEPOSITOS) { DepositoNotas.dejar(carpeta, null, "n$it", null, emptyList())!! }
            try {
                DepositoNotas.dejar(carpeta, null, "sobra", null, emptyList())
                fail("guardó con el depósito lleno")
            } catch (_: DepositoNotas.DepositoLleno) {
            }
        }
    }

    @Test
    fun elNombreDeOtraAppNoSaleDeSuCarpeta() {
        assertEquals("foto.jpg", DepositoNotas.nombreSeguro("../../foto.jpg"))
        assertEquals("a_b.txt", DepositoNotas.nombreSeguro("C:\\x\\a?b.txt"))
        assertEquals("archivo", DepositoNotas.nombreSeguro(".."))
    }
}
