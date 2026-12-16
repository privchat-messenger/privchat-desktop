package es.secureaudit.privchat.escritorio.app

import java.awt.Rectangle
import java.awt.image.BufferedImage
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** Bloque 6 (compartir pantalla): las cuentas, sin pantalla de por medio. */
class CuentasPantallaTest {

    private fun lienzo(w: Int, h: Int, color: Int): BufferedImage =
        BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).apply { for (y in 0 until h) for (x in 0 until w) setRGB(x, y, color) }

    private fun negros(img: BufferedImage, r: Rectangle): Int {
        var n = 0
        for (y in r.y until r.y + r.height) for (x in r.x until r.x + r.width) if (img.getRGB(x, y) and 0xffffff == 0) n++
        return n
    }

    @Test
    fun elTamanoCabeEn720pSinAgrandarYEnPares() {
        assertEquals(1280 to 720, CuentasPantalla.tamano(1920, 1080))
        assertEquals(1280 to 720, CuentasPantalla.tamano(2560, 1440))
        assertEquals("no se agranda", 800 to 600, CuentasPantalla.tamano(800, 600))
        assertEquals(1280 to 548, CuentasPantalla.tamano(3440, 1474))
        assertEquals("en pares", 640 to 480, CuentasPantalla.tamano(641, 481))
        // Una ventana alta y estrecha: manda el alto.
        val (w, h) = CuentasPantalla.tamano(900, 1600)
        assertTrue("$w x $h", h == 720 && w == 404)
    }

    @Test
    fun tapaLoQuePisaCadaVentanaConMargenYNuncaDeMenos() {
        // La zona capturada empieza en (100, 50) y mide 400×300 en coordenadas de AWT; a escala 1,5 (Windows al 150 %).
        val zona = Rectangle(100, 50, 400, 300)
        val img = lienzo(600, 450, 0x00ff00)
        val ventana = Rectangle(150, 100, 101, 51) // dentro
        val fuera = Rectangle(900, 900, 50, 50) // no pisa la zona
        val medio = Rectangle(450, 300, 200, 200) // pisa una esquina
        val n = CuentasPantalla.tapar(img, zona, 1.5, 1.5, listOf(ventana, fuera, medio), margen = 2)
        assertEquals(2, n)
        // La ventana: de (50,50)×1,5 = (75,75) a (151,101)×1,5 = (226,5→227, 151,5→152), más 2 de margen.
        assertEquals((227 + 2 - (75 - 2)) * (152 + 2 - (75 - 2)), negros(img, Rectangle(73, 73, 229 - 73, 154 - 73)))
        assertEquals("fuera del margen, sin tocar", 0x00ff00, img.getRGB(72, 72) and 0xffffff)
        // La esquina: hasta el borde de la imagen.
        assertEquals(0, img.getRGB(599, 449) and 0xffffff)
        assertEquals(0, img.getRGB((350 * 1.5).toInt() - 2, (250 * 1.5).toInt() - 2) and 0xffffff)
    }

    @Test
    fun reducirPromediaYConLaMismaMedidaNoToca() {
        val src = IntArray(4 * 2) { if (it % 2 == 0) 0xffffff else 0x000000 }
        val r = CuentasPantalla.reducir(src, 4, 2, 2, 1)
        assertEquals(2, r.size)
        assertTrue(r.joinToString { Integer.toHexString(it) }, r.all { (it shr 16 and 0xff) in 126..128 })
        assertTrue(CuentasPantalla.reducir(src, 4, 2, 4, 2) === src)
    }

    @Test
    fun unCambioGrandeEsMasDelDiezPorCiento() {
        val a = ByteArray(1000) { 50 }
        val poco = a.copyOf().also { for (i in 0 until 90) it[i] = 200.toByte() }
        val mucho = a.copyOf().also { for (i in 0 until 120) it[i] = 200.toByte() }
        val ruido = a.copyOf().also { for (i in it.indices) it[i] = 60 }
        assertFalse(CuentasPantalla.cambioGrande(a, poco))
        assertTrue(CuentasPantalla.cambioGrande(a, mucho))
        assertFalse("diferencias pequeñas (compresión, cursor) no cuentan", CuentasPantalla.cambioGrande(a, ruido))
        assertTrue("el primero, siempre", CuentasPantalla.cambioGrande(null, a))
    }

    @Test
    fun soloWindowsYLinuxConX11FueraDelSnap() {
        fun puede(os: String, vararg env: Pair<String, String>) = PantallaCompartidaPc.puedeCompartir(os) { k -> env.toMap()[k] }
        assertTrue(puede("Windows 11"))
        assertTrue(puede("Linux", "DISPLAY" to ":0", "XDG_SESSION_TYPE" to "x11"))
        assertFalse("Wayland", puede("Linux", "DISPLAY" to ":0", "XDG_SESSION_TYPE" to "wayland"))
        assertFalse("Wayland con XWayland", puede("Linux", "DISPLAY" to ":0", "WAYLAND_DISPLAY" to "wayland-0"))
        assertFalse("el snap", puede("Linux", "DISPLAY" to ":0", "SNAP" to "/snap/privchat/1"))
        assertFalse("sin pantalla", puede("Linux"))
        assertFalse("macOS", puede("Mac OS X"))
    }

    /** Prueba final del 30-11: cuánto de lo compartido tapa PrivChat (y llega en negro), contando los solapes una vez. */
    @Test
    fun loTapadoPorPrivChatSeCuentaPorMilYLosSolapesUnaVez() {
        val zona = Rectangle(100, 50, 1000, 600)
        assertEquals("sin ventanas, nada", 0, CuentasPantalla.tapadoPorMil(zona, emptyList()))
        assertEquals("fuera de la zona, nada", 0, CuentasPantalla.tapadoPorMil(zona, listOf(Rectangle(2000, 2000, 500, 500))))
        assertEquals("maximizada encima, todo", 1000, CuentasPantalla.tapadoPorMil(zona, listOf(Rectangle(0, 0, 1920, 1080))))
        assertEquals("la mitad izquierda", 500, CuentasPantalla.tapadoPorMil(zona, listOf(Rectangle(100, 50, 500, 600))))
        // Dos ventanas que se pisan: la principal y la de la llamada encima. Se cuenta lo que tapan juntas, no la suma.
        val dos = CuentasPantalla.tapadoPorMil(zona, listOf(Rectangle(100, 50, 500, 600), Rectangle(350, 50, 500, 600)))
        assertEquals("solapadas, 750 y no 1000", 750, dos)
        // Media pantalla tapada no es «la mayor parte»; tres cuartos, sí.
        assertFalse(CuentasPantalla.tapadoPorMil(zona, listOf(Rectangle(100, 50, 500, 600))) > AVISO_TAPADO_POR_MIL)
        assertTrue(dos > AVISO_TAPADO_POR_MIL)
    }

    /** Prueba final del 30-11: la pantalla de otro se queda con el alto y las cámaras van al lado o debajo, grandes. */
    @Test
    fun conUnaPantallaGrandeLasCamarasVanAlLadoSiSobraAnchoYSiNoDebajoYNuncaDiminutas() {
        // Un escritorio Linux (hueco de unos 1400×400 dp): sobra ancho, al lado.
        val kali = repartoConPantalla(1400f, 400f, 1)
        assertTrue("al lado: ${kali.alLado}", kali.alLado)
        assertTrue("cámara de al menos 120×90 (antes 60×45): ${kali.anchoCamara}×${kali.altoCamara}", kali.anchoCamara >= 120f && kali.altoCamara >= 90f)
        // Cuatro cámaras al lado en poco alto: caben, sin pasarse del alto.
        val cuatro = repartoConPantalla(1400f, 400f, 4)
        assertTrue("caben las cuatro: ${cuatro.altoCamara}", cuatro.altoCamara * 4 + 8 * 3 <= 400f + 0.5f)
        // Estrecho y alto (una ventana de pie): debajo, en una tira de 90 a 220 dp.
        val dePie = repartoConPantalla(700f, 900f, 2)
        assertFalse(dePie.alLado)
        assertTrue("tira: ${dePie.ladoTira}", dePie.ladoTira in 90f..220f)
        assertTrue("dos cámaras que caben de ancho: ${dePie.anchoCamara}", dePie.anchoCamara * 2 + 8 <= 700f + 0.5f)
        assertEquals("sin cámaras, nada que repartir", 0f, repartoConPantalla(1400f, 400f, 0).ladoTira)
    }

    /**
     * 04-12: un teléfono de pie (576×1280) en el escenario del escritorio (unos 1118×515 dp con la tira fuera): las
     * cámaras, en una columna a la derecha, y lo compartido con todo el alto. Apaisado (1280×576), como antes: debajo.
     */
    @Test
    fun conLoCompartidoDePieLasCamarasVanEnColumnaALaDerecha() {
        val dePie = repartoConPantalla(1118f, 515f, 4, 576f / 1280f, columnaSiempre = true)
        assertTrue("al lado", dePie.alLado)
        assertTrue("caben las cuatro de alto: ${dePie.altoCamara}", dePie.altoCamara * 4 + 8 * 3 <= 515f + 0.5f)
        assertTrue("columna de un tercio como mucho: ${dePie.ladoTira}", dePie.ladoTira <= 1118f / 3f + 0.5f)
        // Con la regla de antes (16:9 fijo) iban debajo: es lo que se ve en escritorio-recibe/01.
        assertFalse(repartoConPantalla(1118f, 515f, 4).alLado)
        // Estrecho y de pie: columna también, de un quinto del ancho, aunque al lado sobre poco.
        val estrecho = repartoConPantalla(500f, 700f, 2, 576f / 1280f, columnaSiempre = true)
        assertTrue(estrecho.alLado)
        assertTrue("columna de al menos un quinto: ${estrecho.ladoTira}", estrecho.ladoTira >= 500f / 5f - 0.5f)
        // Apaisado: la tira, debajo, como hasta ahora.
        assertFalse(repartoConPantalla(1118f, 515f, 4, 1280f / 576f).alLado)
    }

    /** 04-12: los botones del escenario van en la banda libre que deja lo compartido; si no la hay, encima. */
    @Test
    fun losBotonesDelEscenarioVanEnLaBandaLibreYSiNoHayEncima() {
        // Botones medidos a 125 %: columna 172×74, fila 317×34; margen 10.
        fun sitio(ancho: Int, alto: Int, aspecto: Float) = sitioBotones(ancho, alto, aspecto, 172, 74, 317, 34, 10)
        // De pie en un escenario ancho: a la derecha, en la banda.
        assertEquals(SitioBotones.BANDA_LADO, sitio(1180, 640, 576f / 1280f))
        // Girado en el escenario de escritorio-recibe/07 (1398×445 px): banda de 204 px a cada lado, cabe la columna.
        assertEquals(SitioBotones.BANDA_LADO, sitio(1398, 445, 1280f / 576f))
        // Apaisado y ancho en un escenario alto: arriba, en fila.
        assertEquals(SitioBotones.BANDA_ARRIBA, sitio(800, 700, 16f / 9f))
        // Lo compartido llena el escenario: encima (salen al mover el ratón).
        assertEquals(SitioBotones.ENCIMA, sitio(1600, 900, 16f / 9f))
        assertEquals(SitioBotones.ENCIMA, sitio(0, 0, 16f / 9f))
    }

    /** F-C: con «toda la pantalla», el borde rojo va por dentro (por fuera no hay nada que ver). */
    @Test
    fun conTodaLaPantallaElBordeVaPorDentro() {
        val pantalla = Rectangle(0, 0, 1920, 1080)
        val dentro = BordeZona.tirasDentro(pantalla)
        assertEquals(4, dentro.size)
        assertTrue("las cuatro dentro de la pantalla: $dentro", dentro.all { pantalla.contains(it) })
        assertTrue("y de 4 puntos de grueso", dentro.all { minOf(it.width, it.height) == BordeZona.GROSOR })
        // La de una zona, por fuera: ninguna tira pisa la zona.
        val zona = Rectangle(300, 200, 800, 500)
        assertTrue(BordeZona.tiras(zona).none { it.intersects(zona) })
    }
}
