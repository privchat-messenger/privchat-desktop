package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.protocol.AttachmentPayload
import es.secureaudit.p2pmsg.storage.CambioDePin
import es.secureaudit.p2pmsg.storage.ContentVault
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.p2pmsg.storage.VaultUnavailableException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.io.File
import java.security.MessageDigest

/**
 * El sellado del aparato para las pruebas del cambio de PIN (fallo 124): una
 * clave maestra por alias derivada de un secreto que vive en [fichero], fuera
 * del perfil. Como el Secure Enclave o el llavero, sobrevive a que el proceso
 * muera, que es lo que necesita `CambioDePinPcProcesoJvmTest`.
 */
class SelladoDePrueba(private val fichero: File) : Sellado {
    private val maestra: ByteArray =
        if (fichero.exists()) fichero.readBytes() else CryptoPrimitives.randomBytes(32).also { fichero.parentFile?.mkdirs(); fichero.writeBytes(it) }

    private fun clave(alias: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(maestra + alias.encodeToByteArray())

    override fun sellar(alias: String, claro: ByteArray): ByteArray = CryptoPrimitives.aeadEncrypt(clave(alias), alias.encodeToByteArray(), claro)

    override fun abrir(alias: String, sellado: ByteArray): ByteArray = try {
        CryptoPrimitives.aeadDecrypt(clave(alias), alias.encodeToByteArray(), sellado)
    } catch (e: Exception) {
        throw VaultUnavailableException("no abre $alias", e)
    }

    override fun existe(alias: String): Boolean = true

    override fun destruir(alias: String) {}
}

/** Las fases donde un cambio de PIN puede cortarse, con su gancho de `CambioDePin`. */
enum class FaseDeCorte { DIARIO, ADJUNTOS_PREVIOS, IDENTIDAD, PREKEYS, BASES, ANTES_DE_CONMUTAR, TRAS_CONMUTAR, ADJUNTOS;

    /** true si en esta fase el material ya es el del lado nuevo. */
    val conmutado: Boolean get() = this == TRAS_CONMUTAR || this == ADJUNTOS

    companion object {
        /** Las que se alcanzan al poner el PIN (los adjuntos previos son solo de quitarlo). */
        val AL_PONER = entries.filter { it != ADJUNTOS_PREVIOS }
        val AL_QUITAR = entries.toList()
    }
}

/** Ganchos que llaman a [morir] en [fase]: una excepción en las pruebas JVM, `Runtime.halt` en el proceso hijo. */
fun ganchosQueMuerenEn(fase: FaseDeCorte?, morir: (String) -> Unit): CambioDePin.Ganchos = object : CambioDePin.Ganchos {
    override fun trasDiario() { if (fase == FaseDeCorte.DIARIO) morir("trasDiario") }
    override fun trasAdjuntosPrevios() { if (fase == FaseDeCorte.ADJUNTOS_PREVIOS) morir("trasAdjuntosPrevios") }
    override fun trasFicheroCritico(nombre: String) {
        if (fase == FaseDeCorte.IDENTIDAD && nombre == "identity.bin") morir("trasFicheroCritico(identity.bin)")
        if (fase == FaseDeCorte.PREKEYS && nombre == "prekeys.bin") morir("trasFicheroCritico(prekeys.bin)")
    }
    override fun trasBases() { if (fase == FaseDeCorte.BASES) morir("trasBases") }
    override fun antesDeConmutar() { if (fase == FaseDeCorte.ANTES_DE_CONMUTAR) morir("antesDeConmutar") }
    override fun trasConmutar() { if (fase == FaseDeCorte.TRAS_CONMUTAR) morir("trasConmutar") }
    override fun trasAdjuntos() { if (fase == FaseDeCorte.ADJUNTOS) morir("trasAdjuntos") }
}

/**
 * Un perfil con de todo lo que el cambio de PIN tiene que mover: un ajuste
 * en la base, adjuntos de verdad (flujo v2 con nombre, como los guarda el
 * motor), un fichero de canal y una tesela de mapa. Y la comprobación de
 * que, tras lo que sea, todo abre con la clave del material y no queda nada
 * a medias.
 */
object PerfilDePruebaPin {
    const val PIN = "2468"

    fun contenido(i: Int, n: Int): ByteArray {
        val b = ByteArray(n) { ((it * 31 + i * 7) and 0xff).toByte() }
        if (n >= 3) { b[0] = 0xFF.toByte(); b[1] = 0xD8.toByte(); b[2] = 0xFF.toByte() }
        return b
    }

    fun sembrar(a: AlmacenEscritorio, adjuntos: Int, bytesPorAdjunto: Int) {
        a.storage.setSetting("prueba_pin", "vale")
        val dirAdj = File(a.dir, "attachments").also { it.mkdirs() }
        for (i in 0 until adjuntos) {
            val claro = AttachmentPayload.encode("foto-$i.jpg", contenido(i, bytesPorAdjunto))
            ContentVault.escribir(a.contentKey, File(dirAdj, "adj-%04d".format(i)), claro.size.toLong()).use { it.write(claro, 0, claro.size) }
        }
        File(a.dir, "canales").mkdirs()
        File(a.dir, "canales/canal-1.bin").writeBytes(ContentVault.wrap(a.contentKey, "semilla del canal".encodeToByteArray()))
        File(a.dir, "mapas/osm").mkdirs()
        File(a.dir, "mapas/osm/tesela-1").writeBytes(ContentVault.wrap(a.contentKey, "tesela".encodeToByteArray()))
        // El monedero (docs/diseno-monedero-monero.md §16): su clave con la capa de
        // contenido, y un fichero de wallet2 SIN la capa, que nadie debe tocar.
        File(a.dir, "monero").mkdirs()
        File(a.dir, "monero/monedero.clave").writeBytes(ContentVault.wrap(a.contentKey, CLAVE_MONEDERO))
        File(a.dir, "monero/monedero.keys").writeBytes(KEYS_MONEDERO)
    }

    private val CLAVE_MONEDERO = "a1".repeat(32).encodeToByteArray()
    private val KEYS_MONEDERO = ByteArray(1697) { (it * 13).toByte() }

    /** Todo abre con la clave de [a], con su contenido, y no quedan restos de un cambio. */
    fun comprobar(a: AlmacenEscritorio, adjuntos: Int, bytesPorAdjunto: Int) {
        assertEquals("el ajuste de la base sigue ahi", "vale", a.storage.getSetting("prueba_pin"))
        val dirAdj = File(a.dir, "attachments")
        for (i in 0 until adjuntos) {
            val f = File(dirAdj, "adj-%04d".format(i))
            assertTrue("el adjunto $i abre con la clave del material", ContentVault.abreCon(a.contentKey, f))
            val claro = ContentVault.leer(a.contentKey, f).use { it.readBytes() }
            val d = AttachmentPayload.decode(claro)
            assertEquals("foto-$i.jpg", d.name)
            assertTrue("el contenido del adjunto $i es el mismo", d.content.contentEquals(contenido(i, bytesPorAdjunto)))
        }
        assertEquals("semilla del canal", ContentVault.unwrap(a.contentKey, File(a.dir, "canales/canal-1.bin").readBytes()).decodeToString())
        assertEquals("tesela", ContentVault.unwrap(a.contentKey, File(a.dir, "mapas/osm/tesela-1").readBytes()).decodeToString())
        assertTrue("la clave del monedero abre con la clave del material",
            ContentVault.unwrap(a.contentKey, File(a.dir, "monero/monedero.clave").readBytes()).contentEquals(CLAVE_MONEDERO))
        assertTrue("los ficheros de wallet2 no se tocan (no llevan la capa)", File(a.dir, "monero/monedero.keys").readBytes().contentEquals(KEYS_MONEDERO))
        assertSinRestos(a.dir)
    }

    /** El monedero sembrado abre con la clave de [a] y sus ficheros de wallet2 siguen igual. */
    fun comprobarMonedero(a: AlmacenEscritorio) {
        assertTrue("la clave del monedero abre con la clave del material",
            ContentVault.unwrap(a.contentKey, File(a.dir, "monero/monedero.clave").readBytes()).contentEquals(CLAVE_MONEDERO))
        assertTrue("los ficheros de wallet2 no se tocan", File(a.dir, "monero/monedero.keys").readBytes().contentEquals(KEYS_MONEDERO))
    }

    fun assertSinRestos(dir: File) {
        assertFalse("el diario se cierra", File(dir, "pin_cambio.bin").exists())
        val restos = dir.walkTopDown().filter { it.isFile && (it.name.endsWith(".tmp") || it.name.endsWith(".antes") || it.name.endsWith(".rewrap")) }.toList()
        assertEquals("no quedan .tmp/.antes/.rewrap", emptyList<File>(), restos)
    }

    /** Huella de todo el perfil (menos el cerrojo), para fijar que algo NO tocó nada. */
    fun huella(dir: File): Map<String, String> = dir.walkTopDown().filter { it.isFile && it.name != AlmacenEscritorio.CERROJO }
        .associate { f -> f.relativeTo(dir).path to MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) } }
}

/**
 * El proceso hijo de `CambioDePinPcProcesoJvmTest`: abre el perfil, pone o
 * quita el PIN y muere de verdad (`Runtime.halt`: sin `finally`, sin
 * ganchos de cierre, sin cerrar la base) en la fase que se le diga, o cuando
 * el padre lo mate. Argumentos: perfil, fichero del aparato, poner|quitar,
 * fase o NINGUNA.
 */
object HijoCambioDePin {
    @JvmStatic
    fun main(args: Array<String>) {
        val dir = File(args[0])
        val aparato = SelladoDePrueba(File(args[1]))
        val poner = args[2] == "poner"
        val fase = args[3].takeIf { it != "NINGUNA" }?.let { FaseDeCorte.valueOf(it) }
        val a = AlmacenEscritorio.abrirConDispositivo(dir, aparato, if (poner) null else PerfilDePruebaPin.PIN)
        val ganchos = ganchosQueMuerenEn(fase) { donde ->
            println("MUERE $donde")
            System.out.flush()
            Runtime.getRuntime().halt(137)
        }
        println("EMPIEZA")
        System.out.flush()
        val t0 = System.nanoTime()
        if (poner) a.ponerPin(PerfilDePruebaPin.PIN, ganchos = ganchos) else a.quitarPin(ganchos = ganchos)
        println("TERMINADO ${(System.nanoTime() - t0) / 1_000_000} ms")
        System.out.flush()
        // Tampoco se cierra nada al terminar bien: el siguiente arranque no puede depender de un cierre ordenado.
        Runtime.getRuntime().halt(0)
    }
}
