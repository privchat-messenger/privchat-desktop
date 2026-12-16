package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.mapa.GestorMapas
import es.secureaudit.p2pmsg.mapa.ImportarMapa
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Importa en `build/perfil-pc` (el de [SembrarPerfilPcTest]) el paquete de
 * teselas ETIQUETADAS de `docs/mediciones/teselas-etiquetadas-generar.py`,
 * para mirar el visor en la ventana real (`--pantalla lugar`) con teselas que
 * dicen su z/x/y. Solo corre si se le pasa el fichero:
 *
 * ```
 * set PRIVCHAT_MBTILES_ETIQUETADAS=…\etiquetadas.mbtiles
 * gradlew :escritorio-app:jvmTest --tests "*ImportarEtiquetadasPerfilPcTest*"
 * ```
 */
class ImportarEtiquetadasPerfilPcTest {

    @Test
    fun importaElPaqueteEtiquetadoEnElPerfilDePruebas() {
        val ruta = System.getenv("PRIVCHAT_MBTILES_ETIQUETADAS").orEmpty()
        assumeTrue("solo con PRIVCHAT_MBTILES_ETIQUETADAS", ruta.isNotBlank())
        val dir = File("build/perfil-pc").absoluteFile
        assumeTrue("antes, SembrarPerfilPcTest", AlmacenEscritorio.existe(dir))
        val almacen = AlmacenEscritorio.abrir(dir, "abeja rio nube ancla musgo".toCharArray())
        ServiciosEscritorio(almacen).use { s ->
            if (s.mapas.importados().none { it.nombre.contains("etiquetadas") }) {
                val db = s.abrirMbtilesParaImportar(ruta)
                val r = try {
                    runBlocking { s.mapas.importar(ImportarMapa.mbtiles(db, File(ruta).name)) }
                } finally {
                    runCatching { db.cerrar() }
                }
                assertTrue("$r", r is GestorMapas.ResultadoImportacion.Hecha)
            }
            println("importados: " + s.mapas.importados().joinToString { "${it.nombre} z${it.minzoom}-${it.maxzoom} ${it.teselas}" })
        }
    }
}
