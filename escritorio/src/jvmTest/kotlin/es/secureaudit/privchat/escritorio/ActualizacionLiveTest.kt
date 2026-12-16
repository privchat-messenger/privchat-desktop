package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.transport.TorTransport
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * La descarga de la versión nueva de PrivChat Live (docs/diseno-privchat-live.md
 * §10.5) contra una web de mentira que sirve lo mismo que la de verdad: el
 * `version.json`, `SHA256SUMS`, su firma y la ISO por rangos con un 206. La red
 * de verdad (Tor) se prueba aparte, en la imagen. Cada prueba lleva su control.
 */
class ActualizacionLiveTest {

    private lateinit var dir: File
    private lateinit var almacen: AlmacenEscritorio
    private val fichero = "privchat-live-9.9.9-amd64.iso"

    /** 64 MiB + un trozo a medias: el mínimo que acepta la entrada y un final que no es múltiplo de 1 MiB. */
    private val iso = ByteArray(64 * 1024 * 1024 + 4321).also { b -> for (i in b.indices) b[i] = (i * 31 + i / 4096).toByte() }
    private val suma = hex(MessageDigest.getInstance("SHA-256").digest(iso))
    private val json get() = """{"android":{"version":"1.0.0"},"live":{"bytes":${iso.size},"fichero":"$fichero","sha256":"$suma","version":"9.9.9"}}"""
    private var sumas = "aa".repeat(32) + "  otro.img\n$suma  $fichero\n"

    /** Atómico: la descarga pide tres trozos a la vez y un `++` suelto pierde cuentas (visto el 13-12: 45 de 47). */
    private val contador = java.util.concurrent.atomic.AtomicInteger(0)
    private val pedidas get() = contador.get()
    private var falla: (String) -> Boolean = { false }
    private var estropea = false

    private fun web(ruta: String): TorTransport.RespuestaHttp? {
        contador.incrementAndGet()
        if (falla(ruta)) return null
        val m = Regex("""^/descargas/t/([^/]+)/(\d+)-(\d+)$""").find(ruta)
        return when {
            ruta == "/descargas/version.json" -> TorTransport.RespuestaHttp(200, json.toByteArray())
            ruta == "/descargas/SHA256SUMS" -> TorTransport.RespuestaHttp(200, sumas.toByteArray())
            ruta == "/descargas/SHA256SUMS.asc" -> TorTransport.RespuestaHttp(200, "-----BEGIN PGP SIGNATURE-----\n".toByteArray())
            m != null && m.groupValues[1] == fichero -> {
                val desde = m.groupValues[2].toInt()
                val hasta = m.groupValues[3].toInt()
                val trozo = iso.copyOfRange(desde, hasta + 1)
                if (estropea && desde == 0) trozo[5] = (trozo[5] + 1).toByte()
                TorTransport.RespuestaHttp(206, trozo)
            }
            else -> TorTransport.RespuestaHttp(404, ByteArray(0))
        }
    }

    private fun nueva(enUso: String = "1.27.2", conVolumen: Boolean = true) = ActualizacionLive(
        dir = Fichero(File(dir, ActualizacionLive.CARPETA).absolutePath),
        storage = almacen.storage,
        red = ::web,
        torEnLinea = { true },
        despachador = Dispatchers.IO,
        enUso = enUso,
        conVolumen = conVolumen,
    )

    private fun carpeta() = File(dir, ActualizacionLive.CARPETA)

    private fun esperar(a: ActualizacionLive, segundos: Int = 60, hasta: (ActualizacionLive.Estado) -> Boolean): ActualizacionLive.Estado {
        val fin = System.currentTimeMillis() + segundos * 1000L
        while (System.currentTimeMillis() < fin) {
            val e = a.estado.value
            if (hasta(e)) return e
            Thread.sleep(20)
        }
        throw AssertionError("no llegó: ${a.estado.value}")
    }

    @Before
    fun preparar() {
        dir = Files.createTempDirectory("privchat-live-act").toFile()
        almacen = AlmacenEscritorio.estrenar(Fichero(dir.absolutePath), "una frase de prueba para el live".toCharArray())
    }

    @After
    fun limpiar() {
        runCatching { almacen.close() }
        dir.deleteRecursively()
    }

    @Test
    fun comparaVersionesConRevisionDeLaBase() {
        assertTrue(ActualizacionLive.esMasNueva("1.27.3", "1.27.2"))
        assertTrue(ActualizacionLive.esMasNueva("1.28.0", "1.27.9"))
        assertTrue(ActualizacionLive.esMasNueva("1.27.2-2", "1.27.2"))
        assertTrue(ActualizacionLive.esMasNueva("1.27.3", "1.27.2-5"))
        assertFalse(ActualizacionLive.esMasNueva("1.27.2", "1.27.2"))
        assertFalse(ActualizacionLive.esMasNueva("1.27.2", "1.27.2-2"))
        assertFalse(ActualizacionLive.esMasNueva("1.27.1", "1.27.2"))
        assertFalse(ActualizacionLive.esMasNueva("9.9.9; rm", "1.27.2"))
    }

    @Test
    fun leeLaEntradaLiveDelVersionJsonDeVerdad() {
        // El que se publica (lo genera web/generador/artefactos.py).
        val real = File("../web/descargas/version.json").readText()
        val p = ActualizacionLive.deJson(real)
        assertTrue("$p", p != null && p.fichero.endsWith("-amd64.iso") && p.sha256.length == 64 && p.bytes > 1_000_000_000)
        // Controles: sin entrada, y con una que no es lo que se espera.
        assertNull(ActualizacionLive.deJson("""{"android":{"version":"9.9.9"}}"""))
        assertNull(ActualizacionLive.deJson("""{"live":{"bytes":${iso.size},"fichero":"../../etc/passwd","sha256":"$suma","version":"9.9.9"}}"""))
        assertNull(ActualizacionLive.deJson("""{"live":{"bytes":${iso.size},"fichero":"$fichero","sha256":"zz","version":"9.9.9"}}"""))
        assertNull(ActualizacionLive.deJson("<html>404</html>"))
    }

    @Test
    fun soloAvisaSiLaPublicadaEsMayorQueLaImagen() {
        val igual = nueva(enUso = "9.9.9")
        igual.comprobarSiToca()
        assertEquals(ActualizacionLive.Estado.Nada, igual.estado.value)
        // Borra la marca de «ya comprobado hoy» para que la otra vuelva a mirar.
        almacen.storage.setSetting("live_version_comprobada", "0")
        val vieja = nueva(enUso = "1.27.2")
        vieja.comprobarSiToca()
        assertEquals(ActualizacionLive.Estado.Disponible("9.9.9", true, 0, iso.size.toLong()), vieja.estado.value)
        // Sin volumen se avisa, pero no se puede descargar.
        val sinVolumen = nueva(conVolumen = false)
        sinVolumen.refrescar()
        assertEquals(ActualizacionLive.Estado.Disponible("9.9.9", false, 0, iso.size.toLong()), sinVolumen.estado.value)
        sinVolumen.descargar()
        Thread.sleep(300)
        assertFalse(carpeta().exists())
    }

    @Test
    fun descargaEnteraDejaLosTresFicherosYNadaMas() {
        val a = nueva()
        a.comprobarSiToca()
        a.descargar()
        assertEquals(ActualizacionLive.Estado.Lista("9.9.9"), esperar(a) { it is ActualizacionLive.Estado.Lista || it is ActualizacionLive.Estado.Fallo })
        assertEquals(setOf(fichero, "SHA256SUMS", "SHA256SUMS.asc"), carpeta().list()!!.toSet())
        assertTrue(File(carpeta(), fichero).readBytes().contentEquals(iso))
        assertEquals(sumas, File(carpeta(), "SHA256SUMS").readText())
        // Otra instancia (la app al volver a abrirse) la ve lista sin pedir nada.
        val antes = pedidas
        val b = nueva()
        b.refrescar()
        assertEquals(ActualizacionLive.Estado.Lista("9.9.9"), b.estado.value)
        assertEquals(antes, pedidas)
        // Ya instalada (la imagen pasa a ser la 9.9.9): lo descargado sobra y se borra.
        val c = nueva(enUso = "9.9.9")
        c.refrescar()
        assertEquals(ActualizacionLive.Estado.Nada, c.estado.value)
        assertTrue(carpeta().list()!!.isEmpty())
    }

    @Test
    fun unCorteSeReanudaDondeSeQuedo() {
        // La red se cae a partir del trozo 20: fallo de red, y lo bajado se conserva.
        falla = { r -> Regex("""/t/[^/]+/(\d+)-""").find(r)?.let { it.groupValues[1].toLong() >= 20L * 1024 * 1024 } == true }
        val a = nueva()
        a.comprobarSiToca()
        a.descargar()
        assertEquals(ActualizacionLive.Estado.Fallo("9.9.9", ActualizacionLive.Motivo.RED), esperar(a, 120) { it is ActualizacionLive.Estado.Fallo || it is ActualizacionLive.Estado.Lista })
        val parcial = File(carpeta(), "$fichero.parcial")
        val bajado = parcial.length()
        assertTrue("$bajado", bajado >= 18L * 1024 * 1024 && bajado <= 20L * 1024 * 1024 && bajado % (1024 * 1024) == 0L)
        // Como si el proceso hubiera muerto a mitad de un trozo: sobran 1000 bytes.
        parcial.appendBytes(ByteArray(1000) { 9 })
        falla = { false }
        val b = nueva()
        b.refrescar()
        assertEquals(ActualizacionLive.Estado.Disponible("9.9.9", true, bajado + 1000, iso.size.toLong()), b.estado.value)
        val antes = pedidas
        b.descargar()
        assertEquals(ActualizacionLive.Estado.Lista("9.9.9"), esperar(b) { it is ActualizacionLive.Estado.Lista || it is ActualizacionLive.Estado.Fallo })
        assertTrue(File(carpeta(), fichero).readBytes().contentEquals(iso))
        // Solo se pidió lo que faltaba (más SHA256SUMS y la firma), no todo otra vez. Otro proceso
        // no se fía de la última tanda del anterior y la repite: tres trozos más.
        val trozosQueFaltaban = ((iso.size - bajado + 1024 * 1024 - 1) / (1024 * 1024)).toInt()
        assertEquals(trozosQueFaltaban + ActualizacionLive.PARALELO + 2, pedidas - antes)
    }

    /** Deja una descarga cortada en el trozo 20 y pone a ceros sus últimos [mib], como tras un corte de corriente. */
    private fun cortadaConElFinalACeros(mib: Int): Long {
        falla = { r -> Regex("""/t/[^/]+/(\d+)-""").find(r)?.let { it.groupValues[1].toLong() >= 20L * 1024 * 1024 } == true }
        val a = nueva()
        a.comprobarSiToca()
        a.descargar()
        esperar(a, 120) { it is ActualizacionLive.Estado.Fallo }
        falla = { false }
        val parcial = File(carpeta(), "$fichero.parcial")
        val bajado = parcial.length()
        java.io.RandomAccessFile(parcial, "rw").use { f ->
            f.seek(bajado - mib * 1024L * 1024)
            f.write(ByteArray(mib * 1024 * 1024))
        }
        assertEquals(bajado, parcial.length())
        return bajado
    }

    @Test
    fun trasUnCorteDeCorrienteElFinalACerosNoSeDaPorBueno() {
        // Visto en la imagen el 13-12: tras cortar la corriente, el fichero a medias conserva el
        // tamaño y el final sale a ceros. La app asegura cada tanda (tres trozos), así que lo
        // dudoso es la última: otro proceso la repite y la descarga acaba bien.
        cortadaConElFinalACeros(ActualizacionLive.PARALELO)
        val b = nueva()
        b.refrescar()
        b.descargar()
        assertEquals(ActualizacionLive.Estado.Lista("9.9.9"), esperar(b) { it is ActualizacionLive.Estado.Lista || it is ActualizacionLive.Estado.Fallo })
        assertTrue(File(carpeta(), fichero).readBytes().contentEquals(iso))
    }

    @Test
    fun controlCerosMasAllaDeLaUltimaTandaNoCuadranYSeBorra() {
        // Control de la anterior: si los ceros llegaran más atrás de lo que se repite (lo que
        // pasaría sin asegurar cada tanda), la suma del final lo caza y no queda nada.
        cortadaConElFinalACeros(ActualizacionLive.PARALELO + 1)
        val b = nueva()
        b.refrescar()
        b.descargar()
        assertEquals(ActualizacionLive.Estado.Fallo("9.9.9", ActualizacionLive.Motivo.NO_CUADRA), esperar(b) { it is ActualizacionLive.Estado.Fallo || it is ActualizacionLive.Estado.Lista })
        assertTrue(carpeta().list()!!.isEmpty())
    }

    @Test
    fun unaDescargaQueNoCuadraSeBorra() {
        estropea = true
        val a = nueva()
        a.comprobarSiToca()
        a.descargar()
        assertEquals(ActualizacionLive.Estado.Fallo("9.9.9", ActualizacionLive.Motivo.NO_CUADRA), esperar(a) { it is ActualizacionLive.Estado.Fallo || it is ActualizacionLive.Estado.Lista })
        assertTrue(carpeta().list()!!.isEmpty())
        // Control: la misma descarga sin estropear sí queda lista.
        estropea = false
        a.descargar()
        assertEquals(ActualizacionLive.Estado.Lista("9.9.9"), esperar(a) { it is ActualizacionLive.Estado.Lista })
    }

    @Test
    fun siSha256SumsNoLaNombraTampocoVale() {
        // La web ya publicó otra versión: version.json guardado y SHA256SUMS no casan.
        sumas = "aa".repeat(32) + "  privchat-live-9.9.10-amd64.iso\n"
        val a = nueva()
        a.comprobarSiToca()
        a.descargar()
        assertEquals(ActualizacionLive.Estado.Fallo("9.9.9", ActualizacionLive.Motivo.NO_CUADRA), esperar(a) { it is ActualizacionLive.Estado.Fallo || it is ActualizacionLive.Estado.Lista })
        assertTrue(carpeta().list()!!.isEmpty())
    }

    @Test
    fun pausarConservaYDescartarBorra() {
        val a = nueva()
        a.comprobarSiToca()
        a.descargar()
        esperar(a) { it is ActualizacionLive.Estado.Bajando && it.hechos > 0 || it is ActualizacionLive.Estado.Lista }
        a.pausar()
        val e = esperar(a) { it is ActualizacionLive.Estado.Disponible || it is ActualizacionLive.Estado.Lista }
        if (e is ActualizacionLive.Estado.Disponible) {
            assertTrue(e.hechos > 0 && File(carpeta(), "$fichero.parcial").length() == e.hechos)
        }
        a.descartar()
        esperar(a) { it is ActualizacionLive.Estado.Disponible && it.hechos == 0L }
        assertTrue(carpeta().list()!!.isEmpty())
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
}
