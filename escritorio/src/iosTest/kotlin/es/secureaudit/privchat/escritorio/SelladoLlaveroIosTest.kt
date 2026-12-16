package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.storage.VaultUnavailableException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * El sellado del llavero contra el llavero de verdad del simulador. El
 * simulador no tiene Secure Enclave, asi que aqui se ejercita el camino del
 * llavero (tipo 2); el del Enclave (tipo 1) es el mismo codigo con otra
 * rama y solo se puede ver en un iPhone (B3). Lo que se fija: sellar y
 * abrir devuelve lo mismo; un alias no abre lo de otro; destruir deja el
 * blob ilegible y el alias sin clave.
 */
class SelladoLlaveroIosTest {

    private val alias = "prueba_sellado_llavero"
    private val otro = "prueba_sellado_llavero_otro"

    /**
     * El ejecutable de pruebas de Kotlin/Native corre en el simulador sin app
     * anfitriona y el sistema no le da llavero (`errSecNotAvailable`). Se dice
     * y no se finge: lo de verdad se ve con la app instalada (`--estrenar`).
     */
    private fun sinLlavero(): Boolean {
        if (SelladoLlavero.llaveroDisponible()) return false
        println("SelladoLlaveroIosTest: este proceso no tiene llavero (sin app anfitriona); prueba NO ejecutada")
        return true
    }

    @AfterTest
    fun limpiar() {
        SelladoLlavero.destruir(alias)
        SelladoLlavero.destruir(otro)
    }

    @Test
    fun sellar_y_abrir_devuelve_lo_mismo() {
        if (sinLlavero()) return
        val claro = ByteArray(200) { (it * 7).toByte() }
        assertFalse(SelladoLlavero.existe(alias), "antes de sellar no hay clave")
        val sellado = SelladoLlavero.sellar(alias, claro)
        assertTrue(SelladoLlavero.existe(alias), "sellar crea la clave maestra")
        assertContentEquals("PCLL".encodeToByteArray(), sellado.copyOfRange(0, 4))
        assertContentEquals(claro, SelladoLlavero.abrir(alias, sellado))
        // Dos sellados del mismo claro no coinciden: nonce nuevo cada vez.
        assertFalse(sellado.contentEquals(SelladoLlavero.sellar(alias, claro)))
        println("clave maestra en el Enclave: ${SelladoLlavero.enEnclave(alias)} (en el simulador se espera false)")
    }

    @Test
    fun un_alias_no_abre_lo_de_otro() {
        if (sinLlavero()) return
        val sellado = SelladoLlavero.sellar(alias, byteArrayOf(1, 2, 3))
        SelladoLlavero.sellar(otro, byteArrayOf(9))
        try {
            SelladoLlavero.abrir(otro, sellado)
            fail("el alias del material no puede abrir el de la identidad")
        } catch (e: VaultUnavailableException) {
        }
    }

    @Test
    fun destruir_deja_el_blob_ilegible() {
        if (sinLlavero()) return
        val sellado = SelladoLlavero.sellar(alias, byteArrayOf(4, 5, 6))
        SelladoLlavero.destruir(alias)
        assertFalse(SelladoLlavero.existe(alias))
        try {
            SelladoLlavero.abrir(alias, sellado)
            fail("sin clave maestra el blob es ruido")
        } catch (e: VaultUnavailableException) {
        }
    }
}
