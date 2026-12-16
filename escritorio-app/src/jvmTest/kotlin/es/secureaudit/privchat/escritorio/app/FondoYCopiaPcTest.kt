package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.apariencia.Apariencia
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Preferencias
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Lote B de docs/diseno-apariencia.md (14-11), sobre un almacén de verdad:
 *
 * - O24 y la clave del fondo: la común guarda el fondo de un chat con la
 *   clave del motor (`fondo_<id>`, la de Android), migra la vieja de la común
 *   (`fondo:<id>`) sin perderla, y «Sin fondo» es un estado propio que no
 *   deja pasar el de por defecto.
 * - O26: una copia de Android trae la apariencia solo en el JSON del
 *   manifiesto (con el tema en `tema`); el PC la lee al restaurar. Si el
 *   perfil ya tiene la suya (copia de un PC), no se toca.
 */
class FondoYCopiaPcTest {

    private lateinit var dir: File
    private lateinit var almacen: AlmacenEscritorio

    @Before
    fun preparar() {
        dir = Files.createTempDirectory("privchat-lote-b").toFile()
        almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para el lote b".toCharArray())
    }

    @After
    fun limpiar() {
        runCatching { almacen.close() }
        dir.deleteRecursively()
    }

    @Test
    fun elFondoUsaLaClaveDelMotorYMigraLaVieja() {
        val s = almacen.storage
        // Un PC de antes del 14-11: el fondo en la clave vieja de la común.
        s.setSetting("fondo:chat-1", "oceano")
        assertEquals("oceano", FondosChat.leer(s, "chat-1"))
        // Pasado a la clave del motor, la misma que lee Android y la copia.
        assertEquals("oceano", s.getSetting("fondo_chat-1"))
        assertEquals("", s.getSetting("fondo:chat-1"))
        // Leerlo otra vez no cambia nada.
        assertEquals("oceano", FondosChat.leer(s, "chat-1"))
        // Sin nada guardado: null = el de Apariencia.
        assertNull(FondosChat.leer(s, "chat-2"))
        // «Sin fondo» es su propio estado, y se lee tal cual.
        s.setSetting(FondosChat.clave("chat-3"), FondosChat.NINGUNO)
        assertEquals(FondosChat.NINGUNO, FondosChat.leer(s, "chat-3"))
        // Y como no es ningún fondo, no pinta nada ni deja pasar el de por defecto.
        assertNull(FondosChat.brocha(FondosChat.NINGUNO))
        assertNull(FondosChat.patron(FondosChat.NINGUNO))
    }

    @Test
    fun unaCopiaDeAndroidTraeLaApariencia() {
        val prefs = Preferencias(almacen.storage)
        val deAndroid = Apariencia(letra = 130).copy(tema = es.secureaudit.privchat.apariencia.Tema.NEGRO)
        // Lo que escribe `Preferences.exportarJson` de Android (org.json): el
        // tema aparte en `tema` y la apariencia con su clave, escapes incluidos.
        val json = "{\"tema\":\"negro\",\"condiciones\":true,\"apariencia\":\"" + deAndroid.texto().replace("/", "\\/") + "\",\"version_avisar\":1}"
        prefs.importarAparienciaDeCopia(json)
        assertEquals(130, prefs.apariencia.letra)
        assertEquals(es.secureaudit.privchat.apariencia.Tema.NEGRO, prefs.apariencia.tema)
    }

    @Test
    fun unaCopiaDeUnPcNoPisaLaAparienciaQueYaTraeLaBase() {
        val prefs = Preferencias(almacen.storage)
        prefs.apariencia = Apariencia(letra = 85)
        prefs.importarAparienciaDeCopia("{\"tema\":\"claro\",\"apariencia\":\"" + Apariencia(letra = 150).texto() + "\"}")
        assertEquals(85, prefs.apariencia.letra)
    }

    @Test
    fun elJsonDelManifiestoSeLeeConSusEscapes() {
        val json = "{ \"a\" : \"uno \\\"dos\\\" \\u00e1\\/b\", \"n\": 3, \"b\":true, \"vacio\":\"\" }"
        assertEquals("uno \"dos\" á/b", Preferencias.valorDeJson(json, "a"))
        assertNull(Preferencias.valorDeJson(json, "n"))
        assertNull(Preferencias.valorDeJson(json, "b"))
        assertEquals("", Preferencias.valorDeJson(json, "vacio"))
        assertNull(Preferencias.valorDeJson(json, "no-esta"))
        assertNull(Preferencias.valorDeJson("no es json", "a"))
    }
}
