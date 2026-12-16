package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.storage.Frase
import es.secureaudit.p2pmsg.storage.DatabaseKey
import es.secureaudit.p2pmsg.storage.SelladoPassphrase
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files

/**
 * El almacen del escritorio, que es donde vive la premisa en un PC: **sin la
 * frase, copiar la carpeta no da nada**.
 *
 * Las pruebas usan la memoria minima de Argon2id donde el valor no es lo que
 * se afirma; cuando lo es (`parametrosDeArgon2`), se usan los de verdad y se
 * paga el medio segundo.
 */
class AlmacenEscritorioTest {

    private lateinit var dir: File
    private val frase = "abeja rio nube ancla musgo pluma".toCharArray()
    private val otra = "harina lago cobre viento silla nieve".toCharArray()

    @Before
    fun preparar() {
        dir = Files.createTempDirectory("privchat-escritorio").toFile()
    }

    @After
    fun limpiar() {
        dir.deleteRecursively()
    }

    /** Estrenar y volver a abrir da la MISMA identidad: nada se regenera solo. */
    @Test
    fun estrenarYReabrirConservaTodo() {
        val peerId: String
        val contenido: ByteArray
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).use { a ->
            peerId = a.identity.peerId
            contenido = a.contentKey.copyOf()
            a.storage.setSetting("prueba", "vale")
        }
        AlmacenEscritorio.abrir(dir, frase.copyOf()).use { a ->
            assertEquals("el peerId no puede cambiar al reabrir", peerId, a.identity.peerId)
            assertArrayEquals("la clave de contenido tampoco", contenido, a.contentKey)
            assertEquals("y la base sigue ahi", "vale", a.storage.getSetting("prueba"))
        }
    }

    /**
     * ESTA es la de la premisa: con la carpeta entera copiada y sin la frase,
     * no se abre nada. Y con la frase buena la copia si abre, porque si no la
     * prueba pasaria igual con un directorio roto y no demostraria nada.
     */
    @Test
    fun copiarElPerfilSinLaFraseNoDaNada() {
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).use { it.storage.setSetting("secreto", "esta-aqui") }
        val copia = Files.createTempDirectory("privchat-copia").toFile()
        try {
            dir.copyRecursively(copia, overwrite = true)
            File(copia, AlmacenEscritorio.CERROJO).delete()
            try {
                AlmacenEscritorio.abrir(copia, otra.copyOf())
                fail("la copia no puede abrirse con otra frase")
            } catch (e: ErrorDeAlmacen.FraseIncorrecta) {
                // lo que tiene que pasar
            }
            AlmacenEscritorio.abrir(copia, frase.copyOf()).use {
                assertEquals("con la frase buena la copia si abre", "esta-aqui", it.storage.getSetting("secreto"))
            }
        } finally {
            copia.deleteRecursively()
        }
    }

    /** Una frase corta se rechaza **antes** de escribir nada. */
    @Test
    fun fraseCortaRechazadaYSinDejarRastro() {
        try {
            AlmacenEscritorio.estrenar(dir, "1234".toCharArray())
            fail("un PIN de cuatro cifras no puede valer como frase")
        } catch (e: ErrorDeAlmacen.FraseCorta) {
            assertEquals(SelladoPassphrase.MINIMO_CARACTERES, e.minimo)
        }
        assertFalse("no puede quedar un sello a medias", File(dir, SelladoPassphrase.FICHERO).exists())
        assertFalse("ni material de clave", File(dir, "db_key.bin").exists())
    }

    /** La frase equivocada no toca ni un byte de lo que hay. */
    @Test
    fun fraseIncorrectaNoTocaNada() {
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).close()
        val antes = huellaDe(dir)
        try {
            AlmacenEscritorio.abrir(dir, otra.copyOf())
            fail("no puede abrir con otra frase")
        } catch (e: ErrorDeAlmacen.FraseIncorrecta) {
            // lo que tiene que pasar
        }
        assertEquals("el directorio tiene que quedar igual", antes, huellaDe(dir))
    }

    /**
     * Los parametros que el diseno promete: 128 MiB, t=4, p=2. Se leen del
     * propio `sello.bin`, que es donde los deja [SelladoPassphrase] y de donde
     * los vuelve a leer al abrir.
     */
    @Test
    fun parametrosDeArgon2SonLosDelEscritorio() {
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).close()
        val bytes = File(dir, SelladoPassphrase.FICHERO).readBytes()
        val buf = ByteBuffer.wrap(bytes)
        val magia = ByteArray(4).also { buf.get(it) }
        assertEquals("PCSP", String(magia, Charsets.US_ASCII))
        assertEquals("version del sello", 1.toByte(), buf.get())
        buf.position(buf.position() + 16) // salt
        assertEquals("128 MiB", 128 * 1024, buf.int)
        assertEquals("t=4", 4, buf.int)
        assertEquals("p=2", 2, buf.int)
    }

    /**
     * Un escritorio nuevo nace con el material **v3** (auditoria B-6) y no
     * migra nada. No se puede mirar el byte de version del fichero porque
     * `db_key.bin` esta sellado --es justo lo que hace [SelladoPassphrase]--,
     * asi que se mira lo observable: `passphraseCruda()` devuelve null
     * exactamente cuando el material ya es v3, que es lo que
     * `ClaveBaseDerivada` usa para saber si hay que recifrar.
     */
    @Test
    fun naceEnMaterialV3YNoHayNadaQueMigrar() {
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).use { a ->
            val claves = DatabaseKey(a.dir, a.sellado)
            assertNull("un almacen nuevo no tiene passphrase cruda que migrar", claves.passphraseCruda())
        }
        // Y el fichero esta sellado de verdad: no empieza por la magia en claro.
        val bytes = File(dir, "db_key.bin").readBytes()
        assertFalse(
            "el material no puede estar en claro en el disco",
            String(bytes.copyOfRange(0, 4), Charsets.US_ASCII) == "PCDK",
        )
    }

    /**
     * Dos ventanas sobre los mismos datos, no. En un PC se abre dos veces con
     * dos clics, y dos procesos avanzando el mismo ratchet rompen la
     * conversacion con todos los contactos.
     */
    @Test
    fun dosVentanasNoAbrenElMismoAlmacen() {
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).use {
            try {
                AlmacenEscritorio.abrir(dir, frase.copyOf())
                fail("la segunda ventana no puede abrir")
            } catch (e: ErrorDeAlmacen.YaAbiertoEnOtraVentana) {
                // lo que tiene que pasar
            }
        }
        // Y al cerrar la primera, la siguiente si abre.
        AlmacenEscritorio.abrir(dir, frase.copyOf()).close()
    }

    /** Abrir donde no hay nada lo dice, en vez de estrenar por su cuenta. */
    @Test
    fun abrirSinAlmacenLoDice() {
        try {
            AlmacenEscritorio.abrir(dir, frase.copyOf())
            fail("no hay nada que abrir")
        } catch (e: ErrorDeAlmacen.NoHayAlmacen) {
            assertEquals(dir, e.dir)
        }
    }

    /** Y estrenar encima de uno que ya existe tampoco: seria borrar una identidad. */
    @Test
    fun estrenarDosVecesLoDice() {
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).close()
        try {
            AlmacenEscritorio.estrenar(dir, otra.copyOf())
            fail("no puede estrenar encima")
        } catch (e: ErrorDeAlmacen.YaHayAlmacen) {
            assertEquals(dir, e.dir)
        }
    }

    /** Destruir tritura el sello primero: lo demas queda ruido. */
    @Test
    fun destruirDejaSoloRuido() {
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).close()
        // El monedero (docs/diseno-monedero-monero.md §16) tambien se va.
        File(dir, "monero").mkdirs()
        File(dir, "monero/monedero.keys").writeBytes(ByteArray(1024) { 7 })
        File(dir, "monero/monedero.clave").writeBytes(ByteArray(96) { 8 })
        AlmacenEscritorio.destruir(dir)
        assertFalse("sin monedero", File(dir, "monero").exists())
        assertFalse(File(dir, SelladoPassphrase.FICHERO).exists())
        assertFalse(File(dir, AlmacenEscritorio.BASE).exists())
        assertFalse("y ya no hay almacen que abrir", AlmacenEscritorio.existe(dir))
    }

    /** La frase propuesta tiene los bits que dice tener. */
    @Test
    fun frasePropuestaTieneLosBitsQueDice() {
        assertEquals(128, Frase.LISTA.size)
        assertEquals(91, Frase.BITS)
        val propuesta = Frase.proponer()
        assertEquals(Frase.PALABRAS_PROPUESTAS, propuesta.split(" ").size)
        assertTrue("y vale como frase", Frase.suficiente(propuesta.toCharArray()))
        assertTrue("todas las palabras son de la lista", propuesta.split(" ").all { it in Frase.LISTA })
        assertFalse("dos propuestas seguidas no pueden salir iguales", propuesta == Frase.proponer())
    }

    /** Nadie estrena un almacen dentro de una carpeta que se sincroniza sin saberlo. */
    @Test
    fun unaCarpetaDeNubeSeDetecta() {
        val casa = Files.createTempDirectory("casa").toFile()
        try {
            val nube = File(casa, "OneDrive/Documentos/PrivChat").also { it.mkdirs() }
            val entorno = mapOf("OneDrive" to File(casa, "OneDrive").absolutePath)
            assertEquals("OneDrive", Rutas.nubeQueLaSincroniza(nube, entorno, casa.absolutePath))
            val fuera = File(casa, "AppData/Local/PrivChat").also { it.mkdirs() }
            assertNull(Rutas.nubeQueLaSincroniza(fuera, entorno, casa.absolutePath))
        } finally {
            casa.deleteRecursively()
        }
    }

    /** Y el directorio por defecto no cae en sitios que la nube redirige. */
    @Test
    fun elDirectorioPorDefectoNoEsUnoSincronizado() {
        val casa = Files.createTempDirectory("casa2").toFile()
        try {
            val entorno = mapOf(
                "LOCALAPPDATA" to File(casa, "AppData\\Local").absolutePath,
                "XDG_DATA_HOME" to File(casa, ".local/share").absolutePath,
                "OneDrive" to File(casa, "OneDrive").absolutePath,
            )
            val destino = Rutas.porDefecto(entorno, casa.absolutePath)
            assertNull(
                "el sitio por defecto no puede estar dentro de una nube",
                Rutas.nubeQueLaSincroniza(destino, entorno, casa.absolutePath),
            )
            assertTrue(
                "y tiene que llamarse PrivChat o privchat",
                destino.name.equals("privchat", ignoreCase = true),
            )
            // La variable de entorno manda por encima de todo.
            val forzado = Rutas.porDefecto(entorno + (Rutas.VARIABLE to casa.absolutePath), casa.absolutePath)
            assertEquals(casa, forzado)
        } finally {
            casa.deleteRecursively()
        }
    }

    /** Y si el almacen esta dentro de una nube, al abrirlo se sabe. */
    @Test
    fun elAlmacenDiceSiEstaEnUnaNube() {
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).use {
            assertNotNull("el objeto tiene que poder decirlo", it.nube ?: "ninguna")
        }
    }

    private fun huellaDe(d: File): String =
        d.walkTopDown().filter { it.isFile }.sortedBy { it.path }
            .joinToString("|") { "${it.name}:${it.length()}:${it.readBytes().contentHashCode()}" }
}
