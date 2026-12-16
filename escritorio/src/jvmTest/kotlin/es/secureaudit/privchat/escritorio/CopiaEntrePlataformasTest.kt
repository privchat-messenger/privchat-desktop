package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.storage.SelladoPassphrase
import es.secureaudit.privchat.chat.Restauracion
import es.secureaudit.privchat.copia.ColocadorDeDirectorio
import es.secureaudit.privchat.copia.DestinoCarpeta
import es.secureaudit.privchat.copia.FuentesCopiaDeDirectorio
import es.secureaudit.privchat.copia.GestorCopia
import es.secureaudit.privchat.copia.Restaurador
import es.secureaudit.privchat.copia.ResultadoCopia
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * La misma copia en otra plataforma (docs/diseno-copia-periodica.md §10.5):
 *
 * 1. **PC → PC**: un perfil de escritorio hace su copia con su
 *    `GestorCopia` y se restaura en otro perfil con otra frase de desbloqueo.
 * 2. **Android → PC**: una copia escrita **por la app en un emulador**
 *    (por SAF, con sqlcipher-android y con PIN) se restaura en un perfil de
 *    escritorio. Se pide con `-Dprivchat.copia.android=RUTA` y
 *    `-Dprivchat.copia.frase=…` `-Dprivchat.copia.pin=…`: el fichero sale
 *    del emulador y no se guarda en el arbol.
 */
class CopiaEntrePlataformasTest {

    private lateinit var raiz: File
    private val almacenes = mutableListOf<AutoCloseable>()
    private val FRASE_COPIA = "abeja abril acero agua ala alba alto ambar ancla arbol arena arroz avena"

    @Before
    fun preparar() {
        raiz = Files.createTempDirectory("copia-plataformas").toFile()
    }

    @After
    fun limpiar() {
        for (a in almacenes) runCatching { a.close() }
        raiz.deleteRecursively()
    }

    private fun restaurarEnUnPc(fichero: File, fraseCopia: String, pin: String?, fraseNueva: String): AlmacenEscritorio {
        val dir = File(raiz, "restaurado").also { it.mkdirs() }
        val temporal = File(dir, "copia_tmp")
        val manifiesto = fichero.inputStream().use { Restaurador.extraer(it, fraseCopia, temporal) }
        val sellado = SelladoPassphrase.crear(dir, fraseNueva.toCharArray(), 8 * 1024 * 4, 1)
        ColocadorDeDirectorio.colocar(dir, temporal, manifiesto, sellado, pin, ::abrirAlmacenCifrado)
        if (pin != null) ColocadorDeDirectorio.quitarPinTrasColocar(dir, sellado, pin, ::abrirAlmacenCifrado)
        Restaurador.triturar(temporal)
        return AlmacenEscritorio.abrir(dir, fraseNueva.toCharArray()).also { almacenes.add(it) }
    }

    @Test
    fun unaCopiaDeUnPcSeRestauraEnOtroPcConOtraFrase() {
        val dirA = File(raiz, "a")
        val a = AlmacenEscritorio.estrenar(dirA, "una frase larga de prueba para el perfil a".toCharArray()).also { almacenes.add(it) }
        a.storage.enqueueMessage(msgId = "m1", peerId = a.identity.peerId, direction = "outgoing", ciphertextBlob = ByteArray(1), bucketSize = "TEXT", body = "nota del pc", initialState = "acked")
        File(dirA, "tor_hsid.bin").writeBytes(ByteArray(64) { 9 })
        val publica = es.secureaudit.p2pmsg.storage.Copia.derivar(FRASE_COPIA, ByteArray(16) { 1 }, es.secureaudit.p2pmsg.storage.Copia.ParametrosKdf(8 * 1024, 1, 1)).publica
        val gestor = GestorCopia(
            a.storage,
            FuentesCopiaDeDirectorio(dirA, a.sellado, a.storage, { a.claves }, a.identity.peerId, "escritorio", "prueba", ::abrirAlmacenCifrado),
            File(dirA, "copia_cache"),
        )
        gestor.ajustes.publica = publica
        gestor.ajustes.carpeta = File(raiz, "pendrive").absolutePath
        val carpeta = File(raiz, "pendrive").also { it.mkdirs() }
        val r = gestor.hacer(DestinoCarpeta(carpeta), forzar = true)
        assertTrue("$r", r is ResultadoCopia.Hecha)
        val peerA = a.identity.peerId

        val b = restaurarEnUnPc(File(carpeta, (r as ResultadoCopia.Hecha).nombre), FRASE_COPIA, null, "otra frase larga para el perfil restaurado")
        assertEquals(peerA, b.identity.peerId)
        assertEquals(Restauracion.FASE_COLOCADA, Restauracion.fase(b.storage))
        assertTrue(b.storage.messagesFor(peerA).any { it.body == "nota del pc" })
        assertTrue(File(b.dir, "tor_hsid.bin").readBytes().contentEquals(ByteArray(64) { 9 }))
    }

    /** La copia que hizo la app Android en el emulador, con PIN, abre en un PC (Android → PC). */
    @Test
    fun unaCopiaDeAndroidConPinSeRestauraEnUnPc() {
        val ruta = System.getProperty("privchat.copia.android")
        assumeTrue("solo con -Dprivchat.copia.android=RUTA", !ruta.isNullOrBlank())
        val frase = System.getProperty("privchat.copia.frase")!!
        val pin = System.getProperty("privchat.copia.pin")
        val fichero = File(ruta!!)
        val vista = fichero.inputStream().use { Restaurador.mirar(it, frase) }
        println(">>> manifiesto: plataforma=${vista.manifiesto.plataforma} version=${vista.manifiesto.versionApp} generacion=${vista.manifiesto.generacion} conPin=${vista.manifiesto.conPin} ficheros=${vista.manifiesto.ficheros.map { it.nombre }}")
        assertEquals("android", vista.manifiesto.plataforma)
        val b = restaurarEnUnPc(fichero, frase, pin, "frase del pc para la copia de android")
        println(">>> peer restaurado en el PC: ${b.identity.peerId.take(8)} (manifiesto ${vista.manifiesto.peerId.take(8)}), huella ${b.identity.publicBundle().fingerprint()}")
        assertEquals(vista.manifiesto.peerId, b.identity.peerId)
        val notas = b.storage.messagesFor(b.identity.peerId).map { it.body }
        println(">>> Mis notas en el PC: $notas")
        assertTrue(notas.contains("nota que tiene que volver con la copia"))
        assertEquals(Restauracion.FASE_COLOCADA, Restauracion.fase(b.storage))
        // Y vuelve a abrir tras cerrar: el material quedo en modo sin PIN, protegido por la frase.
        b.close()
        almacenes.remove(b)
        val otra = AlmacenEscritorio.abrir(b.dir, "frase del pc para la copia de android".toCharArray()).also { almacenes.add(it) }
        assertEquals(vista.manifiesto.peerId, otra.identity.peerId)
    }
}
