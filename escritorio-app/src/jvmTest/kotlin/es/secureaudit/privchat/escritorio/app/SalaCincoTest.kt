package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.sala_estado_escuchando
import es.secureaudit.privchat.escritorio.app.recursos.sala_auriculares
import es.secureaudit.privchat.escritorio.app.recursos.sala_mantener
import es.secureaudit.privchat.escritorio.app.recursos.sala_vista_automatica
import es.secureaudit.privchat.escritorio.app.recursos.sala_vista_habla
import es.secureaudit.privchat.escritorio.app.recursos.sala_vista_mosaico
import es.secureaudit.privchat.llamada.EstadoEnlace
import es.secureaudit.privchat.llamada.EstadoSala
import es.secureaudit.privchat.llamada.ParticipanteSala
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale
import javax.imageio.ImageIO

/**
 * Los cuatro fallos de la videollamada de grupo de cinco del 01-12-2026:
 *
 * 1. La cabecera no se pisa en ningún ancho: del teléfono pequeño (320) al escritorio entero (1920), de pie y tumbado,
 *    en los cuatro idiomas (el ruso, el más largo). Se comprueba en píxeles: las tres partes sin cruzarse y dentro.
 * 2. Pulsar una tesela la amplía y se vuelve al mosaico (con el botón o pulsándola otra vez).
 * 3. Con cinco en la llamada y una escuchando (el Mac no tenía micrófono), se ven las cinco.
 * 4. Cada opción de «Vista» cambia la disposición: «Quien habla» siempre; «Automática» frente a «Mosaico», en el 1:1 y
 *    con una pantalla compartida.
 *
 * Capturas en build/capturas-sala/cinco/.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SalaCincoTest {

    private val salida = File("build/capturas-sala/cinco").apply { mkdirs() }
    private fun t(r: org.jetbrains.compose.resources.StringResource) = runBlocking { getString(r) }

    // ---------------- Las cuentas, sin pantalla ----------------

    @Test
    fun laCabeceraVaEnUnaDosOTresFilasSegunQuepa() {
        assertEquals(FilasCabecera.UNA, filasCabecera(200, 300, 250, 800, 12))
        assertEquals(FilasCabecera.LADOS_Y_CENTRO, filasCabecera(200, 300, 250, 600, 12))
        assertEquals(FilasCabecera.CADA_UNA, filasCabecera(200, 300, 250, 400, 12))
        // Sin centro ni botones, una.
        assertEquals(FilasCabecera.UNA, filasCabecera(200, 0, 0, 220, 12))
        // Justo en el borde: 200 + 12 + 300 + 12 + 250 = 774.
        assertEquals(FilasCabecera.UNA, filasCabecera(200, 300, 250, 774, 12))
        assertEquals(FilasCabecera.LADOS_Y_CENTRO, filasCabecera(200, 300, 250, 773, 12))
    }

    @Test
    fun lasPaginasDelMosaicoLlevanATodosEnOrden() {
        assertEquals(listOf((1..5).toList()), paginasDelMosaico((1..5).toList(), 16))
        assertEquals(listOf(listOf(1, 2, 3, 4), listOf(5, 6, 7, 8), listOf(9)), paginasDelMosaico((1..9).toList(), 4))
        assertEquals(32, paginasDelMosaico((1..32).toList(), 4).flatten().size)
    }

    // ---------------- La sala de verdad ----------------

    private class Sala(val s: ServiciosEscritorio, val gid: String, val otros: List<String>)

    private fun conSala(gente: Int, prueba: (Sala) -> Unit) {
        val dir = Files.createTempDirectory("privchat-sala-cinco").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la sala de cinco".toCharArray()))
        try {
            sembrarDemo(s, "es")
            val contactos = s.engine.state.value.contacts.filter { !it.esPropio }.map { it.peerId }
            val otros = (contactos + (1..40).map { "%032x".format(0x1000000000L + it.toLong() * 7919) }).take(gente - 1)
            val gid = s.engine.createGroup("Pruebas Videollamadas", contactos.take(maxOf(1, minOf(contactos.size, gente - 1))))
            prueba(Sala(s, gid, otros))
        } finally {
            s.close()
        }
    }

    /** Cinco: yo con cámara, tres con cámara (habla el primero) y la última escuchando (sin micrófono, como el Mac). */
    private fun activa(
        sala: Sala,
        escuchan: Int = 1,
        pantallaDe: Int = -1,
        miCamara: Boolean = true,
    ) = EstadoSala.Activa(
        sala.gid, "0123456789abcdef0123456789abcdef", es.secureaudit.p2pmsg.comun.ahoraMs() - 290_000, esperando = false,
        participantes = sala.otros.mapIndexed { i, id ->
            val oyente = i >= sala.otros.size - escuchan
            ParticipanteSala(
                id, EstadoEnlace.EN_CURSO, hablando = i == 0, silenciadoParaMi = false,
                bufferMs = 360, ocultadasPorMil = 12, caminos = 2, hablante = !oyente, camara = !oyente, pantalla = i == pantallaDe,
            )
        },
        silenciado = false, distorsion = false, altavoz = false, hablo = true, puedoPasarAEscuchar = true,
        conVideo = true, videoDisponible = true, camara = miCamara, pantalla = false,
        camaras = sala.otros.size - escuchan + (if (miCamara) 1 else 0), puedoEncenderCamara = false,
    )

    private fun imagenes(sala: Sala): Map<String, StateFlow<ImageBitmap?>> {
        val m = HashMap<String, StateFlow<ImageBitmap?>>()
        m[sala.s.engine.peerId] = imagenDeDemoVideo(0)
        sala.otros.forEachIndexed { i, id ->
            m[id] = imagenDeDemoVideo(i + 1)
            m[ID_PANTALLA + id] = imagenDeDemoVideo(i + 3)
        }
        return m
    }

    private fun ComposeUiTest.limites(tag: String): Rect = onNode(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun ComposeUiTest.hay(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.guardar(nombre: String) = ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))

    private fun Rect.cruza(o: Rect) = left < o.right - 0.5f && o.left < right - 0.5f && top < o.bottom - 0.5f && o.top < bottom - 0.5f

    private val medidas = ArrayList<String>()

    private fun enIdioma(idioma: String, bloque: () -> Unit) {
        val antes = Locale.getDefault()
        try {
            Locale.setDefault(if (idioma == "zh") Locale.SIMPLIFIED_CHINESE else Locale(idioma))
            bloque()
        } finally {
            Locale.setDefault(antes)
        }
    }

    /** Teléfonos (de pie y tumbados) y ventanas del escritorio, en dp. 560 es la sala con el chat al lado (980 − 420). */
    private val tamanos = listOf(
        320 to 568, 375 to 667, 402 to 874, 440 to 956,
        568 to 320, 667 to 375, 874 to 402, 956 to 440,
        480 to 700, 560 to 700, 800 to 600, 1024 to 700, 1180 to 800, 1450 to 630, 1920 to 1080,
    )

    @Test
    fun laCabeceraNoSePisaEnNingunAnchoNiIdioma() {
        val fallos = ArrayList<String>()
        for (idioma in listOf("en", "ru", "es", "zh")) enIdioma(idioma) {
            conSala(5) { sala ->
                val imgs = imagenes(sala)
                for ((ancho, alto) in tamanos) {
                    runDesktopComposeUiTest(width = ancho, height = alto) {
                        setContent { TemaPrivChat { PantallaSalaPc(sala.s, activa(sala), imgs, alChat = {}) } }
                        waitForIdle()
                        val nombre = "cabecera-$idioma-${ancho}x$alto"
                        val partes = listOf("cabecera-cifrado", "cabecera-centro", "cabecera-botones").filter { hay(it) }.associateWith { limites(it) }
                        val lista = partes.entries.toList()
                        for (i in lista.indices) for (j in i + 1 until lista.size) {
                            if (lista[i].value.cruza(lista[j].value)) fallos += "$nombre: ${lista[i].key} ${lista[i].value} pisa ${lista[j].key} ${lista[j].value}"
                        }
                        for ((k, r) in partes) {
                            if (r.left < -0.5f || r.right > ancho + 0.5f || r.width < 1f) fallos += "$nombre: $k se sale o no se ve: $r"
                        }
                        // Cada botón de arriba, entero y sin pisar a otro.
                        val cabecera = limites("cabecera-sala")
                        val filas = when {
                            cabecera.height > 90 -> 3
                            cabecera.height > 50 -> 2
                            else -> 1
                        }
                        medidas += "$nombre: ${filas} fila(s), ${cabecera.height.toInt()} dp de alto"
                        if (idioma in listOf("en", "ru") || ancho in listOf(320, 375, 1180)) guardar(nombre)
                    }
                }
            }
        }
        File(salida, "cabecera-medidas.txt").writeText(medidas.joinToString("\n") + "\n")
        println(medidas.joinToString("\n"))
        assertTrue("se pisan o se salen:\n" + fallos.joinToString("\n"), fallos.isEmpty())
    }

    @Test
    fun conCincoYUnaEscuchandoSeVenLasCinco() = enIdioma("es") {
        conSala(5) { sala ->
            val imgs = imagenes(sala)
            for ((ancho, alto) in listOf(1180 to 800, 402 to 874, 874 to 402)) {
                runDesktopComposeUiTest(width = ancho, height = alto) {
                    setContent { TemaPrivChat { PantallaSalaPc(sala.s, activa(sala), imgs, alChat = {}) } }
                    waitForIdle()
                    val ids = listOf(sala.s.engine.peerId) + sala.otros
                    for (id in ids) assertTrue("se ve a $id (${ancho}x$alto)", hay("tesela:$id"))
                    val oyente = sala.otros.last()
                    val rotulo = onAllNodes(hasText(t(Res.string.sala_estado_escuchando), substring = true), useUnmergedTree = true).fetchSemanticsNodes()
                        .map { it.boundsInRoot }
                    val tesela = limites("tesela:$oyente")
                    assertTrue("la de quien escucha dice «Escuchando» (${ancho}x$alto)", rotulo.any { tesela.contains(it.center) })
                    // Todas del mismo tamaño en el mosaico.
                    val anchos = ids.map { limites("tesela:$it").width }
                    assertTrue("mismo tamaño: $anchos", anchos.max() - anchos.min() < 1.5f)
                    guardar("cinco-una-escuchando-${ancho}x$alto")
                }
            }
        }
    }

    @Test
    fun yoEscuchandoTambienSalgo() = enIdioma("es") {
        conSala(5) { sala ->
            val e = activa(sala, escuchan = 0, miCamara = false).copy(hablo = false)
            runDesktopComposeUiTest(width = 1180, height = 800) {
                setContent { TemaPrivChat { PantallaSalaPc(sala.s, e, imagenes(sala), alChat = {}) } }
                waitForIdle()
                assertTrue("mi tesela, aunque escuche", hay("tesela:" + sala.s.engine.peerId))
                guardar("yo-escuchando-1180x800")
            }
        }
    }

    @Test
    fun conVeinteEstanTodosEnDosPaginasYSePasan() = enIdioma("es") {
        conSala(20) { sala ->
            // Yo y quince con cámara; cuatro escuchando: veinte teselas, dos páginas de dieciséis.
            val e = activa(sala, escuchan = 4)
            val ids = listOf(sala.s.engine.peerId) + sala.otros
            runDesktopComposeUiTest(width = 1450, height = 900) {
                setContent { TemaPrivChat { PantallaSalaPc(sala.s, e, imagenes(sala), alChat = {}) } }
                waitForIdle()
                assertTrue("en páginas", hay("paginas-sala"))
                assertTrue(hay("punto-pagina-0") && hay("punto-pagina-1") && !hay("punto-pagina-2"))
                assertTrue("la primera página, las dieciséis primeras", ids.take(16).all { hay("tesela:$it") })
                guardar("veinte-pagina1-1450x900")
                onNode(hasTestTag("pagina-siguiente"), useUnmergedTree = true).performClick()
                mainClock.advanceTimeBy(1_000)
                waitForIdle()
                assertTrue("la segunda, las cuatro que escuchan", ids.drop(16).all { hay("tesela:$it") })
                guardar("veinte-pagina2-1450x900")
            }
        }
    }

    @Test
    fun enElTelefonoVanDeCuatroEnCuatroYSePasanConElDedo() = enIdioma("es") {
        // Nueve personas en 2×2, como en el teléfono: tres páginas.
        val teselas = (0 until 9).map { i -> TeselaVideoPc("p$i", "Persona $i", imagenDeDemoVideo(i)) }
        runDesktopComposeUiTest(width = 402, height = 600) {
            var vistas = emptyList<String>()
            setContent {
                TemaPrivChat {
                    RejillaVideoSalaPc(
                        teselas, "no disponible", androidx.compose.ui.Modifier.fillMaxSize(),
                        porPagina = TESELAS_POR_PAGINA_TELEFONO, alVerPagina = { vistas = it },
                    )
                }
            }
            waitForIdle()
            assertEquals(listOf("p0", "p1", "p2", "p3"), vistas)
            val r = limites("tesela:p0")
            assertEquals("2×2: 4:3", 4f / 3f, r.width / r.height, 0.02f)
            assertTrue("y grandes, de casi medio ancho: ${r.width}", r.width > 402 / 2f - 20)
            guardar("telefono-2x2-pagina1-402x600")
            onNode(hasTestTag("paginas-sala"), useUnmergedTree = true).performTouchInput { swipeLeft() }
            mainClock.advanceTimeBy(1_000)
            waitForIdle()
            assertEquals("al pasar, la siguiente", listOf("p4", "p5", "p6", "p7"), vistas)
            guardar("telefono-2x2-pagina2-402x600")
        }
    }

    private fun ComposeUiTest.elegirVista(texto: String) {
        onNode(hasTestTag("sala-vista"), useUnmergedTree = true).performClick()
        waitForIdle()
        onNode(hasText(texto, substring = true), useUnmergedTree = true).performClick()
        waitForIdle()
    }

    @Test
    fun cadaVistaCambiaLaDisposicionYPulsarAmpliaYVuelve() = enIdioma("es") {
        conSala(5) { sala ->
            val imgs = imagenes(sala)
            val ids = { listOf(sala.s.engine.peerId) + sala.otros }
            for ((ancho, alto) in listOf(1180 to 800, 402 to 874, 874 to 402)) {
                val n = "${ancho}x$alto"
                runDesktopComposeUiTest(width = ancho, height = alto) {
                    setContent { TemaPrivChat { PantallaSalaPc(sala.s, activa(sala), imgs, alChat = {}) } }
                    waitForIdle()
                    fun anchos() = ids().associateWith { limites("tesela:$it").width }
                    val auto = anchos()
                    assertTrue("Automática, sin pantalla: mosaico ($n) $auto", auto.values.max() - auto.values.min() < 1.5f)
                    guardar("vista-automatica-$n")

                    elegirVista(t(Res.string.sala_vista_habla))
                    val habla = anchos()
                    val quien = sala.otros[0]
                    assertTrue("Quien habla: grande quien habla ($n) $habla", habla.getValue(quien) > habla.filterKeys { it != quien }.values.max() * 1.8f)
                    guardar("vista-quien-habla-$n")

                    elegirVista(t(Res.string.sala_vista_mosaico))
                    val mosaico = anchos()
                    assertTrue("Mosaico: todas iguales ($n) $mosaico", mosaico.values.max() - mosaico.values.min() < 1.5f)

                    // Pulsar una tesela la amplía; «Mosaico» encima vuelve.
                    val otra = sala.otros[2]
                    onNode(hasTestTag("tesela:$otra"), useUnmergedTree = true).performClick()
                    waitForIdle()
                    val fija = anchos()
                    assertTrue("pulsada, grande ($n) $fija", fija.getValue(otra) > fija.filterKeys { it != otra }.values.max() * 1.8f)
                    assertTrue("con el botón de volver", hay("volver-mosaico"))
                    guardar("ampliada-$n")
                    onNode(hasTestTag("volver-mosaico"), useUnmergedTree = true).performClick()
                    waitForIdle()
                    val vuelta = anchos()
                    assertTrue("vuelve al mosaico ($n) $vuelta", vuelta.values.max() - vuelta.values.min() < 1.5f)
                    assertFalse(hay("volver-mosaico"))
                    // Y pulsándola otra vez, también.
                    onNode(hasTestTag("tesela:$otra"), useUnmergedTree = true).performClick()
                    waitForIdle()
                    onNode(hasTestTag("tesela:$otra"), useUnmergedTree = true).performClick()
                    waitForIdle()
                    val otraVez = anchos()
                    assertTrue("pulsarla otra vez vuelve ($n) $otraVez", otraVez.values.max() - otraVez.values.min() < 1.5f)
                }
            }
        }
    }

    @Test
    fun automaticaYMosaicoSeDistinguenConPantallaYEnElUnoAUno() = enIdioma("es") {
        conSala(5) { sala ->
            val imgs = imagenes(sala)
            runDesktopComposeUiTest(width = 1180, height = 800) {
                setContent { TemaPrivChat { PantallaSalaPc(sala.s, activa(sala, pantallaDe = 1), imgs, alChat = {}) } }
                waitForIdle()
                val pant = ID_PANTALLA + sala.otros[1]
                val cam = sala.s.engine.peerId
                assertTrue("Automática: la pantalla, grande", limites("tesela:$pant").width > limites("tesela:$cam").width * 1.8f)
                guardar("pantalla-automatica-1180x800")
                elegirVista(t(Res.string.sala_vista_mosaico))
                assertEquals("Mosaico: la pantalla, como las demás", limites("tesela:$cam").width, limites("tesela:$pant").width, 1.5f)
                guardar("pantalla-mosaico-1180x800")
            }
        }
        conSala(2) { sala ->
            runDesktopComposeUiTest(width = 1180, height = 800) {
                setContent { TemaPrivChat { PantallaSalaPc(sala.s, activa(sala, escuchan = 0), imagenes(sala), alChat = {}) } }
                waitForIdle()
                assertTrue("1:1 en Automática: mi recuadro flotante", hay("recuadro-flotante"))
                elegirVista(t(Res.string.sala_vista_mosaico))
                assertFalse("1:1 en Mosaico: sin recuadro", hay("recuadro-flotante"))
                assertEquals(limites("tesela:" + sala.s.engine.peerId).width, limites("tesela:" + sala.otros[0]).width, 1.5f)
                guardar("uno-a-uno-mosaico-1180x800")
                elegirVista(t(Res.string.sala_vista_automatica))
                assertTrue(hay("recuadro-flotante"))
            }
        }
    }

    /**
     * Punto C (01-12-2026): la tesela de quien tiene la cámara encendida pero no está entre mis cuatro dice «Toca para ver
     * su cámara»; tocarla la pide (y no la amplía); la de quien no tiene cámara lleva el icono de cámara apagada; tocar
     * una que sí recibo la amplía como siempre.
     */
    @Test
    fun laTeselaDeUnaCamaraQueNoReciboDiceTocaParaVerlaYTocarlaLaPide() = enIdioma("es") {
        val teselas = listOf(
            TeselaVideoPc("p0", "Ana", imagenDeDemoVideo(0)),
            TeselaVideoPc("p1", "Bruno", null, avatar = true, sinRecibir = true, textoVerCamara = "Toca para ver su cámara"),
            TeselaVideoPc("p2", "Carla", null, avatar = true, sinCamara = true),
            TeselaVideoPc("p3", "Dani", imagenDeDemoVideo(3)),
        )
        runDesktopComposeUiTest(width = 1180, height = 700) {
            val pedidas = ArrayList<String>()
            var fijada by androidx.compose.runtime.mutableStateOf<String?>(null)
            setContent {
                TemaPrivChat {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(FondoLlamadaPc)) {
                        RejillaVideoSalaPc(
                            teselas, "no disponible", androidx.compose.ui.Modifier.fillMaxSize(),
                            fijada = fijada, alFijar = { fijada = if (fijada == it) null else it }, alVerCamara = { pedidas += it },
                        )
                    }
                }
            }
            waitForIdle()
            assertTrue("«Toca para ver su cámara» en la de Bruno", hay("ver-camara:p1"))
            assertTrue("el icono de cámara apagada en la de Carla", hay("sin-camara:p2"))
            assertFalse(hay("ver-camara:p0") || hay("sin-camara:p0"))
            guardar("toca-para-ver-1180x700")
            onNode(hasTestTag("tesela:p1"), useUnmergedTree = true).performClick()
            waitForIdle()
            assertEquals("tocarla la pide", listOf("p1"), pedidas)
            assertEquals("y no la amplía", null, fijada)
            onNode(hasTestTag("tesela:p3"), useUnmergedTree = true).performClick()
            waitForIdle()
            assertEquals("tocar una que recibo la amplía", "p3", fijada)
            assertEquals(listOf("p1"), pedidas)
        }
    }

    @Test
    fun unaCamaraQueReciboYDeLaQueAunNoHayImagenLlevaSuAvatarYEsperandoSuImagen() = enIdioma("es") {
        // 02-12 (captura del Mac): la tesela de una cámara que recibo salía vacía hasta su primera imagen.
        val deBruno = kotlinx.coroutines.flow.MutableStateFlow<ImageBitmap?>(null)
        val teselas = listOf(
            TeselaVideoPc("p0", "Ana", imagenDeDemoVideo(0)),
            TeselaVideoPc("p1", "Bruno", deBruno, textoLlegando = "Esperando su imagen…"),
            TeselaVideoPc("pantalla:p2", "Pantalla de Carla", kotlinx.coroutines.flow.MutableStateFlow(null), pantalla = true, textoLlegando = "Esperando su imagen…"),
        )
        runDesktopComposeUiTest(width = 1180, height = 700) {
            setContent {
                TemaPrivChat {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(FondoLlamadaPc)) {
                        RejillaVideoSalaPc(teselas, "no disponible", androidx.compose.ui.Modifier.fillMaxSize())
                    }
                }
            }
            waitForIdle()
            assertTrue("Bruno, sin imagen aún: «Esperando su imagen…»", hay("llegando:p1"))
            assertFalse("Ana tiene imagen", hay("llegando:p0"))
            assertFalse("una pantalla no lo dice", hay("llegando:pantalla:p2"))
            guardar("esperando-su-imagen-1180x700")
            deBruno.value = imagenDeDemoVideo(1).value
            waitForIdle()
            assertFalse("con la primera imagen, se va", hay("llegando:p1"))
        }
    }

    @Test
    fun sinMicrofonoNoSaleMantenerNiAuricularesYConMicroSi() = enIdioma("es") {
        // 02-12 (Mac mini sin micrófono): «Mantén la barra espaciadora» y «Llevo auriculares» no pintan nada sin micro.
        val mantener = t(Res.string.sala_mantener)
        val auriculares = t(Res.string.sala_auriculares)
        for (conMicro in listOf(false, true)) {
            MicroDePrueba.hay = conMicro
            try {
                conSala(3) { sala ->
                    // Una llamada de voz (sin cámaras, sin galería) y con alto de sobra: la ayuda no va plegada.
                    val base = activa(sala, escuchan = 0, miCamara = false)
                    val e = base.copy(participantes = base.participantes.map { it.copy(camara = false) }, conVideo = false, camaras = 0)
                    runDesktopComposeUiTest(width = 1180, height = 1200) {
                        setContent { TemaPrivChat { PantallaSalaPc(sala.s, e, alChat = {}) } }
                        waitForIdle()
                        fun texto(s: String) = onAllNodes(hasText(s), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
                        assertEquals("micro «No disponible» (con micro: $conMicro)", !conMicro, hay("micro-no-disponible"))
                        assertEquals("«$mantener» (con micro: $conMicro)", conMicro, texto(mantener))
                        assertEquals("«$auriculares» (con micro: $conMicro)", conMicro, texto(auriculares))
                        guardar("sin-micro-$conMicro-1180x1200")
                    }
                }
            } finally {
                MicroDePrueba.hay = null
            }
        }
    }
}
