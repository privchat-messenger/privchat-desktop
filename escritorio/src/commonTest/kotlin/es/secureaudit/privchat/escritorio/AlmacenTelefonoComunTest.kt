package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.borrarRecursivo
import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.p2pmsg.storage.VaultUnavailableException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Un sellado en memoria que hace lo que el Keystore o el Secure Enclave:
 * una clave maestra por alias que no esta en ningun fichero. Vale para
 * probar el almacen del telefono en cualquier plataforma; lo que hace el
 * llavero de verdad se prueba en el simulador con `SelladoLlaveroIosTest`.
 */
private class SelladoEnMemoria : Sellado {
    private val claves = mutableMapOf<String, ByteArray>()
    override fun sellar(alias: String, claro: ByteArray): ByteArray =
        CryptoPrimitives.aeadEncrypt(claves.getOrPut(alias) { CryptoPrimitives.randomBytes(32) }, alias.encodeToByteArray(), claro)
    override fun abrir(alias: String, sellado: ByteArray): ByteArray {
        val clave = claves[alias] ?: throw VaultUnavailableException("sin clave para $alias")
        return try {
            CryptoPrimitives.aeadDecrypt(clave, alias.encodeToByteArray(), sellado)
        } catch (e: Exception) {
            throw VaultUnavailableException("no abre $alias", e)
        }
    }
    override fun existe(alias: String): Boolean = alias in claves
    override fun destruir(alias: String) { claves.remove(alias) }
}

/**
 * El almacen del telefono (docs/diseno-apple.md, B2): sin frase, con la
 * clave maestra custodiada por el aparato y un PIN opcional que es la
 * segunda mitad, como en Android. Lo que se fija aqui: estrenar y reabrir
 * conserva todo; con PIN, sin el no abre y con otro tampoco, y ninguna de
 * las dos cosas toca nada; quitar el PIN devuelve al modo sin PIN; el PIN de
 * panico se reconoce; destruir no deja material.
 */
class AlmacenTelefonoComunTest {

    private lateinit var dir: Fichero
    private val aparato = SelladoEnMemoria()

    @BeforeTest
    fun preparar() {
        dir = directorioTemporalDePrueba("privchat-telefono")
    }

    @AfterTest
    fun limpiar() {
        dir.borrarRecursivo()
    }

    @Test
    fun estrenar_y_reabrir_sin_pin_conserva_todo() {
        val peerId: String
        val contenido: ByteArray
        AlmacenEscritorio.estrenarConDispositivo(dir, aparato).use { a ->
            assertTrue(a.conDispositivo)
            assertFalse(AlmacenEscritorio.conFrase(dir), "el telefono no tiene sello de frase")
            peerId = a.identity.peerId
            contenido = a.contentKey.copyOf()
            a.storage.setSetting("prueba", "vale")
        }
        assertTrue(AlmacenEscritorio.existe(dir))
        assertFalse(AlmacenEscritorio.pinActivo(dir, aparato))
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, pin = null).use { a ->
            assertEquals(peerId, a.identity.peerId, "el peerId no puede cambiar al reabrir")
            assertContentEquals(contenido, a.contentKey, "la clave de contenido tampoco")
            assertEquals("vale", a.storage.getSetting("prueba"), "y la base sigue ahi")
        }
    }

    @Test
    fun con_pin_hacen_falta_las_dos_mitades() {
        val peerId: String
        AlmacenEscritorio.estrenarConDispositivo(dir, aparato).use { a ->
            peerId = a.identity.peerId
            a.storage.setSetting("antes", "del pin")
            val nueva = a.ponerPin("2468")
            assertContentEquals(nueva, a.contentKey, "la clave de contenido devuelta es la que queda en el almacen")
            assertTrue(a.comprobarPin("2468"))
            assertFalse(a.comprobarPin("1111"))
            a.storage.setSetting("despues", "del pin")
        }
        assertTrue(AlmacenEscritorio.pinActivo(dir, aparato))

        try {
            AlmacenEscritorio.abrirConDispositivo(dir, aparato, pin = null)
            fail("con PIN no puede abrir sin el")
        } catch (e: ErrorDeAlmacen.HaceFaltaPin) {
        }
        try {
            AlmacenEscritorio.abrirConDispositivo(dir, aparato, pin = "1111")
            fail("no puede abrir con otro PIN")
        } catch (e: ErrorDeAlmacen.PinIncorrecto) {
        }
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, pin = "2468").use { a ->
            assertEquals(peerId, a.identity.peerId, "misma identidad con el PIN bueno")
            assertEquals("del pin", a.storage.getSetting("antes"), "lo de antes del PIN se recifro")
            assertEquals("del pin", a.storage.getSetting("despues"), "lo de despues tambien esta")
        }
    }

    @Test
    fun pin_de_panico_y_quitar_el_pin() {
        AlmacenEscritorio.estrenarConDispositivo(dir, aparato).use { a ->
            a.ponerPin("2468")
            a.material().setPanicPin("9999")
        }
        assertTrue(AlmacenEscritorio.esPinDePanico(dir, aparato, "9999"))
        assertFalse(AlmacenEscritorio.esPinDePanico(dir, aparato, "2468"), "el normal no es el de panico")
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, pin = "2468").use { a ->
            assertTrue(a.material().hasPanicPin())
            a.quitarPin()
            assertFalse(a.material().hasPanicPin(), "sin PIN normal no hay donde teclear el de panico: se va con el")
        }
        assertFalse(AlmacenEscritorio.pinActivo(dir, aparato))
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, pin = null).close()
    }

    @Test
    fun destruir_no_deja_material() {
        AlmacenEscritorio.estrenarConDispositivo(dir, aparato).close()
        AlmacenEscritorio.destruir(dir)
        assertFalse(AlmacenEscritorio.existe(dir))
        assertFalse(Fichero(dir, AlmacenEscritorio.MATERIAL).exists())
        assertFalse(Fichero(dir, AlmacenEscritorio.BASE).exists())
        assertFalse(Fichero(dir, "identity.bin").exists())
    }
}
