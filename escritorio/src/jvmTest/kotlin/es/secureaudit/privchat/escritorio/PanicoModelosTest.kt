package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.traduccion.GestorModelos
import es.secureaudit.p2pmsg.traduccion.IndiceTraduccion
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * El borrado total (y el PIN de pánico, que es el mismo `destruir`) se lleva
 * los idiomas descargados y lo ya traducido (docs/diseno-traduccion-chats.md
 * §11.3; F1, «hecho cuando» 5). Con su control: antes de borrar, todo está y
 * se lee; y un perfil nuevo en la misma carpeta nace sin nada de lo viejo.
 */
class PanicoModelosTest {

    private lateinit var dir: File
    private val frase = "abeja rio nube ancla musgo pluma".toCharArray()

    @Before fun preparar() { dir = Files.createTempDirectory("privchat-panico-modelos").toFile() }
    @After fun limpiar() { dir.deleteRecursively() }

    @Test
    fun elBorradoTotalSeLlevaLosModelosYLasTraducciones() {
        val raiz = Fichero(dir.absolutePath)
        val modelos = File(dir, GestorModelos.CARPETA)
        AlmacenEscritorio.estrenar(raiz, frase.copyOf()).use { a ->
            val indice = IndiceTraduccion(a.storage)
            indice.guardar(IndiceTraduccion.Guardada("m1", IndiceTraduccion.TIPO_TEXTO, "es", "ru", "No vendré mañana", 0, "bergamot"))
            indice.ponerPaquete("texto-ru", "ab".repeat(32), "0123456789abcdef0123456789abcdef", listo = true)
            modelos.mkdirs()
            File(modelos, "0123456789abcdef0123456789abcdef").writeBytes(ByteArray(300_000) { 7 })
            // El control: está todo y se lee.
            assertEquals(1, indice.cuantas())
            assertEquals(1, indice.paquetes().size)
            assertTrue(modelos.isDirectory && modelos.list()!!.size == 1)
        }
        // Control: sin borrar, al volver a abrir sigue todo (no es que no se guardase).
        AlmacenEscritorio.abrir(raiz, frase.copyOf()).use { a ->
            assertEquals(1, IndiceTraduccion(a.storage).cuantas())
            assertEquals(1, IndiceTraduccion(a.storage).paquetes().size)
        }
        assertTrue(modelos.isDirectory)

        AlmacenEscritorio.destruir(raiz)

        assertFalse("la carpeta de modelos sigue ahí", modelos.exists())
        assertFalse(File(dir, AlmacenEscritorio.BASE).exists())
        assertFalse(AlmacenEscritorio.existe(raiz))
        // Un perfil nuevo en la misma carpeta: ni traducciones ni paquetes de antes.
        AlmacenEscritorio.estrenar(raiz, frase.copyOf()).use { a ->
            assertEquals(0, IndiceTraduccion(a.storage).cuantas())
            assertTrue(IndiceTraduccion(a.storage).paquetes().isEmpty())
        }
    }
}
