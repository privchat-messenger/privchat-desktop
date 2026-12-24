package es.secureaudit.privchat.escritorio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** «Compartir» del sistema hacia «Mis notas» en el escritorio (docs/diseno-diario-notas.md, J33). */
class CompartirDelSistemaTest {

    @Test
    fun loQueEntregaWindowsSeLeeEntero() {
        val tmp = Files.createTempDirectory("compartir").toFile()
        try {
            val f = File(tmp, "informe final.pdf").apply { writeText("x") }
            val c = CompartirNativo.leer("T\tUna página\nX\thttps://example.org/a\\nsegunda línea con \\\\ barra\nS\t1\nF\t${f.path}\nF\t${File(tmp, "no-existe.png").path}")
            assertEquals("Una página", c.titulo)
            assertEquals("https://example.org/a\nsegunda línea con \\ barra", c.texto)
            assertEquals(listOf(f), c.ficheros)
            // El que no tenía ruta en origen y el que ya no existe.
            assertEquals(2, c.sinRuta)
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun sinTituloNiTextoQuedanANull() {
        val c = CompartirNativo.leer("T\t\nX\t  \nS\t0")
        assertNull(c.titulo)
        assertNull(c.texto)
        assertTrue(c.ficheros.isEmpty())
        assertEquals(0, c.sinRuta)
    }

    @Test
    fun laCarpetaDelGrupoDeMacCuelgaDeLaCasaDeVerdad() {
        val tmp = Files.createTempDirectory("grupo-mac").toFile()
        try {
            val lanzador = File(tmp, "PrivChat.app/Contents/MacOS/PrivChat").apply { parentFile.mkdirs(); writeText("") }
            // Sin la extensión dentro del paquete no hay quien deje nada: no disponible.
            assertNull(carpetaDelGrupoMac(lanzador.path, "/Users/ana"))
            File(tmp, "PrivChat.app/Contents/PlugIns/PrivChatCompartir.appex").mkdirs()
            val esperado = File("/Users/ana", "Library/Group Containers/YOURTEAMID.es.secureaudit.privchat/deposito")
            assertEquals(esperado, carpetaDelGrupoMac(lanzador.path, "/Users/ana"))
            // En el sandbox de la tienda, `user.home` es el contenedor de la app.
            assertEquals(esperado, carpetaDelGrupoMac(lanzador.path, "/Users/ana/Library/Containers/es.secureaudit.privchat/Data"))
            assertNull(carpetaDelGrupoMac(null, "/Users/ana"))
        } finally {
            tmp.deleteRecursively()
        }
    }
}
