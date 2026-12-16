package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.borrarRecursivo
import es.secureaudit.p2pmsg.storage.SelladoPassphrase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.fail

/** Un directorio temporal nuevo y vacio para una prueba; quien lo pide lo borra. */
expect fun directorioTemporalDePrueba(nombre: String): Fichero

/**
 * El almacen del motor con el `actual` de cada plataforma: JDBC en la JVM
 * y SQLCipher por Rust en iOS. Lo que `AlmacenEscritorioTest` (JVM) fija
 * sobre frase, sello y base, aqui para que lo cumpla el iPhone: estrenar y
 * reabrir conserva identidad, clave de contenido y base; la frase incorrecta
 * no abre y no toca nada; la frase corta se rechaza sin dejar rastro.
 */
class AlmacenEscritorioComunTest {

    private lateinit var dir: Fichero
    private val frase = "abeja rio nube ancla musgo pluma".toCharArray()
    private val otra = "harina lago cobre viento silla nieve".toCharArray()

    @BeforeTest
    fun preparar() {
        dir = directorioTemporalDePrueba("privchat-escritorio")
    }

    @AfterTest
    fun limpiar() {
        dir.borrarRecursivo()
    }

    @Test
    fun estrenar_y_reabrir_conserva_todo() {
        val peerId: String
        val contenido: ByteArray
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).use { a ->
            peerId = a.identity.peerId
            contenido = a.contentKey.copyOf()
            a.storage.setSetting("prueba", "vale")
        }
        AlmacenEscritorio.abrir(dir, frase.copyOf()).use { a ->
            assertEquals(peerId, a.identity.peerId, "el peerId no puede cambiar al reabrir")
            assertContentEquals(contenido, a.contentKey, "la clave de contenido tampoco")
            assertEquals("vale", a.storage.getSetting("prueba"), "y la base sigue ahi")
        }
    }

    @Test
    fun frase_incorrecta_no_abre() {
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).close()
        try {
            AlmacenEscritorio.abrir(dir, otra.copyOf())
            fail("no puede abrir con otra frase")
        } catch (e: ErrorDeAlmacen.FraseIncorrecta) {
        }
        AlmacenEscritorio.abrir(dir, frase.copyOf()).close()
    }

    @Test
    fun frase_corta_rechazada_y_sin_dejar_rastro() {
        try {
            AlmacenEscritorio.estrenar(dir, "1234".toCharArray())
            fail("un PIN de cuatro cifras no puede valer como frase")
        } catch (e: ErrorDeAlmacen.FraseCorta) {
            assertEquals(SelladoPassphrase.MINIMO_CARACTERES, e.minimo)
        }
        assertFalse(Fichero(dir, SelladoPassphrase.FICHERO).exists(), "no puede quedar un sello a medias")
        assertFalse(Fichero(dir, "db_key.bin").exists(), "ni material de clave")
    }
}
