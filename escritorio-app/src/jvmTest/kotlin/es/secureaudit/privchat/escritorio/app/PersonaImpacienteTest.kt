package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.storage.OperacionDeClaves
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.p2pmsg.storage.VaultUnavailableException
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

/**
 * La persona impaciente (fallo 124, regla obligatoria desde la 2.24.0): el
 * usuario perdió su base por pulsar «Activar» cuatro veces seguidas. En el
 * escritorio y el iPhone los diálogos del PIN lanzan su trabajo por
 * [GestoDeClaves]; aquí se fija que cuatro clics que llegan antes de que la
 * ventana se repinte con el botón apagado son **un solo** cambio de PIN, sin
 * ningún error que pintar, sobre el almacén de verdad.
 */
class PersonaImpacienteTest {

    /** El sellado del aparato en memoria (el Secure Enclave de las pruebas). */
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

    @Test
    fun cuatroClicsEnActivarSonUnSoloCambioDePinYNingunError() = runBlocking {
        val raiz = Files.createTempDirectory("privchat-impaciente").toFile()
        try {
            val dir = Fichero(raiz.absolutePath)
            val aparato = SelladoEnMemoria()
            AlmacenEscritorio.estrenarConDispositivo(dir, aparato).use { a ->
                a.storage.setSetting("antes", "del pin")
                val gesto = GestoDeClaves()
                val ambito = CoroutineScope(Dispatchers.Default + SupervisorJob())
                val cambios = AtomicInteger()
                val errores = ConcurrentLinkedQueue<Throwable>()
                val activar: suspend () -> Unit = {
                    withContext(Dispatchers.IO) {
                        runCatching { a.ponerPin("2468") }.onSuccess { cambios.incrementAndGet() }.onFailure { errores.add(it) }
                    }
                }
                // Cuatro clics seguidos, en el mismo hilo y sin esperar nada
                // entre ellos: así llegan cuando la ventana aún no ha
                // repintado el botón apagado.
                val trabajos = (1..4).map { gesto.lanzar(ambito, activar) }
                assertEquals("un solo trabajo lanzado", 1, trabajos.count { it != null })
                assertTrue(gesto.ocupado)
                trabajos.filterNotNull().joinAll()
                assertEquals("un solo cambio de PIN", 1, cambios.get())
                assertEquals("ningún error que pintar (ni OperacionEnCurso)", emptyList<Throwable>(), errores.toList())
                assertFalse("el gesto queda libre al terminar", gesto.ocupado)
                assertEquals(null, OperacionDeClaves.enCurso())
                assertTrue(a.comprobarPin("2468"))

                // Libre otra vez: el siguiente gesto (quitar el PIN) sí se lanza.
                gesto.lanzar(ambito) { withContext(Dispatchers.IO) { a.quitarPin() } }!!.join()
                assertFalse(AlmacenEscritorio.pinActivo(dir, aparato))
                assertEquals("del pin", a.storage.getSetting("antes"))

                // Un ámbito ya cancelado (la ventana se cerró) no deja el gesto ocupado para siempre.
                val muerto = CoroutineScope(Job().also { it.cancel() })
                val j = gesto.lanzar(muerto) { error("no debe correr") }
                assertNotNull(j)
                j!!.join()
                assertFalse(gesto.ocupado)
                ambito.cancel()
            }
            AlmacenEscritorio.abrirConDispositivo(dir, aparato, null).use { a -> assertEquals("del pin", a.storage.getSetting("antes")) }
        } finally {
            raiz.deleteRecursively()
        }
    }
}
