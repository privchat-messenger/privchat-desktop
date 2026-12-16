package es.secureaudit.privchat.escritorio

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Donde se busca el codigo nativo, que **es una decision de seguridad**:
 * cargar una biblioteca o lanzar un transporte es meter codigo en el proceso
 * que tiene abiertas la clave de contenido, la identidad y la semilla del
 * onion. Si el candidato pudiera salir del `PATH`, del directorio de trabajo o
 * de una variable de entorno, elegiria ese codigo cualquiera que pudiese
 * escribir un fichero con el nombre correcto.
 */
class NativoYPuentesTest {

    private val propiedad = Nativo.PROPIEDAD

    @After
    fun limpiar() {
        System.clearProperty(propiedad)
        System.clearProperty("compose.application.resources.dir")
    }

    /** El orden: la instalada, lo que diga el programa, y el arbol. En ese orden. */
    @Test
    fun elOrdenDeBusquedaEsElQueDice() {
        System.setProperty("compose.application.resources.dir", "C:/instalada")
        System.setProperty(propiedad, "C:/desarrollo")
        val rutas = Nativo.candidatos().map { it.path.replace('\\', '/') }
        assertTrue("la instalada tiene que ir primera", rutas[0].startsWith("C:/instalada"))
        assertTrue("despues la del programa", rutas[1].startsWith("C:/desarrollo"))
        assertTrue("y por ultimo el arbol", rutas.drop(2).all { it.contains("nativo/") })
    }

    /**
     * Nada sale del entorno ni del directorio de trabajo. Se comprueba con las
     * variables que un atacante tocaria primero: si alguna se colara, aqui
     * apareceria.
     */
    @Test
    fun ningunCandidatoSaleDelEntornoNiDelPath() {
        val rutas = Nativo.candidatos().map { it.path }
        val sospechosas = listOfNotNull(
            System.getenv("PATH"),
            System.getenv("TEMP"),
            System.getenv("LD_LIBRARY_PATH"),
        ).flatMap { it.split(File.pathSeparatorChar) }.filter { it.isNotBlank() }
        for (ruta in rutas) {
            for (s in sospechosas) {
                assertFalse("un candidato sale del entorno: $ruta", ruta.startsWith(s))
            }
        }
    }

    /** Sin biblioteca no se inventa ninguna: se dice que no hay y se acabo. */
    @Test
    fun sinBibliotecaNoSeCargaNada() {
        System.setProperty("compose.application.resources.dir", "C:/no-existe-esto")
        System.setProperty(propiedad, "C:/tampoco-esto")
        val candidatos = Nativo.candidatos()
        assertTrue("los dos primeros no existen", candidatos.take(2).none { it.isFile })
    }

    /**
     * Y lyrebird: si esta compilado para esta plataforma, se encuentra; si no,
     * [Puentes.binarioTransportes] devuelve vacio, que es lo que hace que la
     * pantalla diga que **aqui no hay puentes obfs4**. Lo que no puede es
     * devolver una ruta que no existe.
     */
    @Test
    fun lyrebirdSeEncuentraSoloSiEsta() {
        val ruta = Puentes.binarioTransportes()
        if (ruta.isEmpty()) return
        val f = File(ruta)
        assertTrue("si devuelve ruta, tiene que existir", f.isFile)
        assertEquals("y ser el binario de transportes", Puentes.nombreLyrebird(), f.name)
        assertTrue("y poder ejecutarse", f.canExecute())
    }

    /**
     * Un lyrebird que esta pero no se puede ejecutar —el del .deb es de root, el
     * de la AppImage vive en un sistema de solo lectura— **no se anuncia**: si
     * se devolviera su ruta, la pantalla prometeria obfs4 y arti no podria
     * lanzarlo (2026-09-16).
     */
    @Test
    fun lyrebirdQueNoSePuedeEjecutarNoSeAnuncia() {
        val real = File.createTempFile("lyrebird", "").apply { deleteOnExit() }
        val bloqueado = object : File(real.path) {
            override fun canExecute() = false
            override fun setExecutable(executable: Boolean) = false
        }
        assertEquals("", Puentes.rutaSiEjecutable(bloqueado))
    }

    /** Y uno que si se puede ejecutar se devuelve con su ruta completa. */
    @Test
    fun lyrebirdEjecutableSeDevuelve() {
        val real = File.createTempFile("lyrebird", "").apply { deleteOnExit() }
        val ejecutable = object : File(real.path) {
            override fun canExecute() = true
        }
        assertEquals(real.canonicalFile.absolutePath, Puentes.rutaSiEjecutable(ejecutable))
    }
}
