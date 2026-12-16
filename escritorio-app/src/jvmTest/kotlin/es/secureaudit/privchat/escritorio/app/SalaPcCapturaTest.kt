package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.ClaseSala
import es.secureaudit.privchat.llamada.EstadoEnlace
import es.secureaudit.privchat.llamada.EstadoSala
import es.secureaudit.privchat.llamada.ParticipanteSala
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

/**
 * La pantalla de la sala del escritorio (docs/diseno-llamadas-grupo-y-directos.md
 * §14.4), pintada con los servicios de verdad y un grupo de verdad en la base,
 * mirando los píxeles: esperando a que entre alguien, y con gente en cada
 * estado (hablando, conectando, «aún no os oís», reconectando). Deja las
 * capturas en build/capturas-sala para mirarlas a ojo.
 */
class SalaPcCapturaTest {

    private val salida = File("build/capturas-sala").apply { mkdirs() }

    private fun pintar(nombre: String, contenido: @androidx.compose.runtime.Composable () -> Unit): java.awt.image.BufferedImage {
        val escena = ImageComposeScene(width = 1000, height = 720, density = Density(1f)) {
            TemaPrivChat { Box(Modifier.fillMaxSize()) { contenido() } }
        }
        try {
            var reloj = 0L
            var png = ByteArray(0)
            repeat(10) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
            }
            File(salida, "$nombre.png").writeBytes(png)
            return javax.imageio.ImageIO.read(ByteArrayInputStream(png))
        } finally {
            escena.close()
        }
    }

    @Test
    fun laSalaSePintaConSuGenteYSusBotones() {
        val dir = Files.createTempDirectory("privchat-sala-captura").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la sala".toCharArray()))
        try {
            sembrarDemo(s, "es")
            // Un grupo de verdad en la base, con tres contactos de la demo.
            val contactos = s.engine.state.value.contacts.filter { !it.esPropio }.take(3)
            assertTrue("la demo trae al menos tres contactos", contactos.size == 3)
            val gid = s.engine.createGroup("Excursión del domingo", contactos.map { it.peerId })
            assertNotNull(s.engine.state.value.grupo(gid))
            val ahora = es.secureaudit.p2pmsg.comun.ahoraMs()
            val idSala = "0123456789abcdef0123456789abcdef"

            val esperando = pintar("esperando") {
                PantallaSalaPc(s, EstadoSala.Activa(gid, idSala, ahora - 12_000, esperando = true, participantes = emptyList(), silenciado = true, distorsion = false, altavoz = false))
            }
            val conGente = pintar("con-gente") {
                PantallaSalaPc(
                    s,
                    EstadoSala.Activa(
                        gid, idSala, ahora - 754_000, esperando = false,
                        participantes = listOf(
                            ParticipanteSala(contactos[0].peerId, EstadoEnlace.EN_CURSO, hablando = true, silenciadoParaMi = false, bufferMs = 360, ocultadasPorMil = 12, caminos = 2),
                            ParticipanteSala(contactos[1].peerId, EstadoEnlace.SIN_SESION, hablando = false, silenciadoParaMi = false, bufferMs = 300, ocultadasPorMil = 0, caminos = 0),
                            ParticipanteSala(contactos[2].peerId, EstadoEnlace.RECONECTANDO, hablando = false, silenciadoParaMi = false, bufferMs = 480, ocultadasPorMil = 85, caminos = 0),
                        ),
                        silenciado = true, distorsion = false, altavoz = false,
                    ),
                )
            }
            // El fondo es el de las llamadas (el degradado oscuro), no el tema de la app.
            for ((nombre, img) in listOf("esperando" to esperando, "con gente" to conGente)) {
                val arriba = java.awt.Color(img.getRGB(500, 12))
                assertTrue("fondo de llamada en «$nombre»: $arriba", arriba.blue > arriba.green && arriba.red + arriba.green + arriba.blue < 400)
            }
            // «Salir» es el botón rojo de abajo.
            fun hay(img: java.awt.image.BufferedImage, desdeY: Int, hastaY: Int, cond: (java.awt.Color) -> Boolean): Boolean {
                for (y in desdeY until hastaY step 3) for (x in 0 until 1000 step 3) if (cond(java.awt.Color(img.getRGB(x, y)))) return true
                return false
            }
            assertTrue("botón rojo de salir (esperando)", hay(esperando, 480, 720) { it.red > 200 && it.green < 90 && it.blue < 90 })
            assertTrue("botón rojo de salir (con gente)", hay(conGente, 480, 720) { it.red > 200 && it.green < 90 && it.blue < 90 })
            // Con gente hay bastante más pintado en la zona de la lista que esperando.
            fun claros(img: java.awt.image.BufferedImage): Int {
                var n = 0
                for (y in 120 until 460 step 2) for (x in 150 until 850 step 2) {
                    val c = java.awt.Color(img.getRGB(x, y))
                    if (c.red + c.green + c.blue > 450) n++
                }
                return n
            }
            assertTrue("la lista de participantes se pinta: ${claros(conGente)} frente a ${claros(esperando)}", claros(conGente) > claros(esperando) + 300)
        } finally {
            s.close()
        }
    }

    /**
     * Fase 3 (§14.4–§14.6): la misma pantalla con oyentes, con la palabra
     * pedida y dada, y como directo (quien emite y quien escucha, de un grupo
     * y de un contacto). Deja las capturas en build/capturas-sala.
     */
    @Test
    fun losOyentesLaPalabraYElDirectoSePintan() {
        val dir = Files.createTempDirectory("privchat-sala-captura-f3").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para el directo".toCharArray()))
        try {
            sembrarDemo(s, "es")
            val contactos = s.engine.state.value.contacts.filter { !it.esPropio }.take(4)
            assertTrue("la demo trae al menos cuatro contactos", contactos.size == 4)
            val gid = s.engine.createGroup("Excursión del domingo", contactos.map { it.peerId })
            val yo = s.engine.peerId
            val ahora = es.secureaudit.p2pmsg.comun.ahoraMs()
            val idSala = "0123456789abcdef0123456789abcdef"
            fun p(i: Int, estado: EstadoEnlace = EstadoEnlace.EN_CURSO, habla: Boolean = true, hablando: Boolean = false, pide: Boolean = false) =
                ParticipanteSala(
                    contactos[i].peerId, estado, hablando = hablando, silenciadoParaMi = false,
                    bufferMs = 360, ocultadasPorMil = 12, caminos = if (estado == EstadoEnlace.EN_CURSO) 2 else 0,
                    hablante = habla, pidePalabra = pide,
                )
            fun activa(
                gente: List<ParticipanteSala>, clase: ClaseSala = ClaseSala.LLAMADA, emisor: String? = null, hablo: Boolean = true,
                pido: Boolean = false, tengo: Boolean = false, puedoPedir: Boolean = false, puedoEscuchar: Boolean = false, grupo: String = gid,
            ) = EstadoSala.Activa(
                grupo, idSala, ahora - 754_000, esperando = false, participantes = gente,
                silenciado = true, distorsion = false, altavoz = false,
                clase = clase, emisor = emisor, soyEmisor = emisor == yo, hablo = hablo, pidoPalabra = pido, tengoPalabra = tengo,
                puedoPedirPalabra = puedoPedir, puedoPasarAEscuchar = puedoEscuchar,
            )

            // Una llamada con dos que hablan y dos que escuchan (uno pide la palabra): yo hablo y puedo pasar a escuchar.
            val conOyentes = pintar("f3-llamada-con-oyentes") {
                PantallaSalaPc(s, activa(listOf(p(0, hablando = true), p(1), p(2, habla = false), p(3, habla = false, pide = true)), puedoEscuchar = true))
            }
            // La misma, escuchando yo: mi botón es «Pedir la palabra»; al que escucha como yo se le ve sin enlace.
            val escuchando = pintar("f3-llamada-escuchando") {
                PantallaSalaPc(s, activa(listOf(p(0, hablando = true), p(1), p(2, EstadoEnlace.ESCUCHA, habla = false)), hablo = false, puedoPedir = true))
            }
            // Emito un directo para el grupo: tres escuchan, uno pide la palabra (su franja con «Dar la palabra») y otro la tiene.
            val emito = pintar("f3-directo-emisor") {
                PantallaSalaPc(
                    s,
                    activa(listOf(p(0, habla = false), p(1, habla = false, pide = true), p(2, hablando = true), p(3, habla = false)), ClaseSala.DIRECTO_GRUPO, emisor = yo),
                )
            }
            // Escucho el directo de otro en el grupo, y me ha dado la palabra: el botón es «Hablar».
            val escuchoDirecto = pintar("f3-directo-oyente-con-la-palabra") {
                PantallaSalaPc(
                    s,
                    activa(
                        listOf(p(0, hablando = true), p(1, EstadoEnlace.ESCUCHA, habla = false), p(2, EstadoEnlace.ESCUCHA, habla = false)),
                        ClaseSala.DIRECTO_GRUPO, emisor = contactos[0].peerId, hablo = false, tengo = true, puedoPedir = true,
                    ),
                )
            }
            // Escucho el directo de un contacto: solo se le ve a él; ni cuántos más hay, ni pedir la palabra.
            val escuchoContacto = pintar("f3-directo-de-un-contacto") {
                PantallaSalaPc(s, activa(listOf(p(0, hablando = true)), ClaseSala.DIRECTO_CONTACTOS, emisor = contactos[0].peerId, hablo = false, grupo = ""))
            }
            // Emito un directo para contactos: veo quién escucha.
            val emitoContactos = pintar("f3-directo-para-contactos-emisor") {
                PantallaSalaPc(s, activa(listOf(p(0, habla = false), p(1, habla = false), p(2, EstadoEnlace.CONECTANDO, habla = false)), ClaseSala.DIRECTO_CONTACTOS, emisor = yo, grupo = ""))
            }

            fun hay(img: java.awt.image.BufferedImage, x0: Int, x1: Int, y0: Int, y1: Int, cond: (java.awt.Color) -> Boolean): Boolean {
                for (y in y0 until y1 step 2) for (x in x0 until x1 step 2) if (cond(java.awt.Color(img.getRGB(x, y)))) return true
                return false
            }
            val rojo: (java.awt.Color) -> Boolean = { it.red > 200 && it.green < 90 && it.blue < 90 }
            val verde: (java.awt.Color) -> Boolean = { it.green > 200 && it.red in 80..140 && it.blue in 130..190 }
            for ((nombre, img) in listOf("con oyentes" to conOyentes, "escuchando" to escuchando, "emito" to emito, "escucho un directo" to escuchoDirecto, "de un contacto" to escuchoContacto, "para contactos" to emitoContactos)) {
                val arriba = java.awt.Color(img.getRGB(500, 12))
                assertTrue("fondo de llamada en «$nombre»: $arriba", arriba.blue > arriba.green && arriba.red + arriba.green + arriba.blue < 400)
                assertTrue("botón rojo de salir o terminar en «$nombre»", hay(img, 0, 1000, 480, 720, rojo))
            }
            // El aro verde de quien habla se pinta en la lista.
            assertTrue("aro de quien habla", hay(conOyentes, 150, 400, 120, 460, verde))
            // A quien emite: la franja de «pide la palabra» lleva «Dar la palabra» en verde, debajo de la lista.
            assertTrue("«Dar la palabra» en la franja de quien emite", hay(emito, 500, 900, 430, 640, verde))
            assertFalse("sin petición no hay franja", hay(emitoContactos, 500, 900, 430, 640, verde))
        } finally {
            s.close()
        }
    }

    /**
     * Fase 4 (§7.1, §14.4): la sala con cámaras encendidas. Las «cámaras» son
     * los dibujos de la demostración (no hay vídeo que enseñar sin una llamada
     * de verdad); lo que se comprueba es que la rejilla, el botón de la cámara
     * y «Cámara no disponible» se pintan. Deja las capturas en build/capturas-sala.
     */
    @Test
    fun lasCamarasDeUnaVideollamadaSePintan() {
        val dir = Files.createTempDirectory("privchat-sala-captura-f4").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para el vídeo".toCharArray()))
        try {
            sembrarDemo(s, "es")
            val contactos = s.engine.state.value.contacts.filter { !it.esPropio }.take(4)
            assertTrue("la demo trae al menos cuatro contactos", contactos.size == 4)
            val gid = s.engine.createGroup("Excursión del domingo", contactos.map { it.peerId })
            val yo = s.engine.peerId
            val ahora = es.secureaudit.p2pmsg.comun.ahoraMs()
            val imagenes = (listOf(yo) + contactos.map { it.peerId }).mapIndexed { i, id -> id to imagenDeDemoVideo(i) }.toMap()
            fun p(i: Int, camara: Boolean = false, sinVideo: Boolean = false, hablando: Boolean = false, habla: Boolean = true) =
                ParticipanteSala(
                    contactos[i].peerId, EstadoEnlace.EN_CURSO, hablando = hablando, silenciadoParaMi = false,
                    bufferMs = 360, ocultadasPorMil = 12, caminos = 2, hablante = habla, camara = camara, videoNoDisponible = sinVideo,
                )
            fun activa(gente: List<ParticipanteSala>, miCamara: Boolean, hayVideo: Boolean = true, hablo: Boolean = true) = EstadoSala.Activa(
                gid, "0123456789abcdef0123456789abcdef", ahora - 754_000, esperando = false, participantes = gente,
                silenciado = true, distorsion = false, altavoz = false, hablo = hablo, puedoPasarAEscuchar = hablo, puedoPedirPalabra = !hablo,
                conVideo = true, videoDisponible = hayVideo, camara = miCamara,
                camaras = gente.count { it.camara } + (if (miCamara) 1 else 0),
                puedoEncenderCamara = hayVideo && hablo && !miCamara && gente.count { it.camara } < 4,
            )

            // Videollamada con mi cámara y dos más; el cuarto, sin cámara: tres teselas.
            val tres = pintar("f4-videollamada-tres-camaras") {
                PantallaSalaPc(s, activa(listOf(p(0, camara = true, hablando = true), p(1, camara = true), p(2), p(3, habla = false)), miCamara = true), imagenes)
            }
            // El tope: cuatro encendidas (una, este aparato no la puede pintar) y la mía apagada, con su aviso.
            val lleno = pintar("f4-cuatro-camaras-una-no-disponible") {
                PantallaSalaPc(
                    s,
                    activa(listOf(p(0, camara = true, hablando = true), p(1, camara = true), p(2, camara = true, sinVideo = true), p(3, camara = true)), miCamara = false),
                    imagenes,
                )
            }
            // Escucho (no hablo): veo las cámaras y no tengo botón de cámara.
            val escucho = pintar("f4-escuchando-veo-las-camaras") {
                PantallaSalaPc(s, activa(listOf(p(0, camara = true, hablando = true), p(1, camara = true), p(2)), miCamara = false, hablo = false), imagenes)
            }
            // Un aparato sin vídeo (el snap): para él es una llamada de voz, y su botón de cámara dice «No disponible».
            val sinVideo = pintar("f4-aparato-sin-video") {
                PantallaSalaPc(s, activa(listOf(p(0, hablando = true), p(1), p(2)), miCamara = false, hayVideo = false), imagenes)
            }

            fun cuenta(img: java.awt.image.BufferedImage, x0: Int, x1: Int, y0: Int, y1: Int, cond: (java.awt.Color) -> Boolean): Int {
                var n = 0
                for (y in y0 until y1 step 2) for (x in x0 until x1 step 2) if (cond(java.awt.Color(img.getRGB(x, y)))) n++
                return n
            }
            // La figura clara de las «cámaras» de mentira: casi blanca.
            val figura: (java.awt.Color) -> Boolean = { it.red > 190 && it.green > 190 && it.blue > 190 }
            // Las teselas van entre la cabecera y la lista: en esa franja, con cámaras hay mucha más figura que sin ellas.
            val enTres = cuenta(tres, 120, 880, 170, 400, figura)
            val enLleno = cuenta(lleno, 120, 880, 170, 400, figura)
            val enEscucho = cuenta(escucho, 120, 880, 170, 400, figura)
            val enSinVideo = cuenta(sinVideo, 120, 880, 170, 400, figura)
            assertTrue("las tres cámaras se pintan: $enTres frente a $enSinVideo", enTres > enSinVideo + 1_500)
            assertTrue("las cuatro (una, «no disponible») se pintan: $enLleno frente a $enSinVideo", enLleno > enSinVideo + 1_500)
            assertTrue("quien escucha ve las cámaras: $enEscucho frente a $enSinVideo", enEscucho > enSinVideo + 1_000)
            // Y en todas, el botón rojo de salir.
            val rojo: (java.awt.Color) -> Boolean = { it.red > 200 && it.green < 90 && it.blue < 90 }
            for ((nombre, img) in listOf("tres" to tres, "lleno" to lleno, "escucho" to escucho, "sin vídeo" to sinVideo)) {
                assertTrue("botón rojo de salir en «$nombre»", cuenta(img, 0, 1000, 480, 720, rojo) > 0)
            }
        } finally {
            s.close()
        }
    }

    /**
     * Bloque 6: compartir pantalla. La de otro se pinta **grande y entera** (una hoja de 1280×720 dibujada) con
     * «Pantalla de …», y las cámaras en una tira; la mía no se repite (su tesela lo dice) y lleva la marca roja
     * «Compartiendo pantalla · Dejar de compartir». Deja las capturas en build/capturas-sala.
     */
    @Test
    fun laPantallaCompartidaSePintaGrandeYLaMiaLlevaSuMarca() {
        val dir = Files.createTempDirectory("privchat-sala-captura-b6").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la pantalla".toCharArray()))
        try {
            sembrarDemo(s, "es")
            val contactos = s.engine.state.value.contacts.filter { !it.esPropio }.take(3)
            val gid = s.engine.createGroup("Excursión del domingo", contactos.map { it.peerId })
            val ahora = es.secureaudit.p2pmsg.comun.ahoraMs()
            // La «pantalla» de Bruno: una hoja blanca con cifras, de 1280×720.
            val hoja = java.awt.image.BufferedImage(1280, 720, java.awt.image.BufferedImage.TYPE_INT_RGB).apply {
                val g = createGraphics()
                g.color = java.awt.Color.WHITE; g.fillRect(0, 0, 1280, 720)
                g.color = java.awt.Color(40, 40, 40); g.font = java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 14)
                for (f in 0 until 30) for (c in 0 until 10) g.drawString("%,.2f".format((f * 37 + c * 11) * 13.7), 10 + c * 125, 22 + f * 23)
                g.dispose()
            }
            val imagenes = mapOf(
                ID_PANTALLA + contactos[0].peerId to kotlinx.coroutines.flow.MutableStateFlow<androidx.compose.ui.graphics.ImageBitmap?>(hoja.toComposeImageBitmap()),
                contactos[0].peerId to imagenDeDemoVideo(2),
                contactos[1].peerId to imagenDeDemoVideo(1),
                s.engine.peerId to imagenDeDemoVideo(0),
            )
            fun p(i: Int, camara: Boolean = false, pantalla: Boolean = false) = ParticipanteSala(
                contactos[i].peerId, EstadoEnlace.EN_CURSO, hablando = i == 0, silenciadoParaMi = false,
                bufferMs = 360, ocultadasPorMil = 12, caminos = 2, camara = camara, pantalla = pantalla,
            )
            fun activa(gente: List<ParticipanteSala>, miCamara: Boolean, miPantalla: Boolean) = EstadoSala.Activa(
                gid, "0123456789abcdef0123456789abcdef", ahora - 754_000, esperando = false, participantes = gente,
                silenciado = true, distorsion = false, altavoz = false, hablo = true, puedoPasarAEscuchar = true,
                conVideo = true, videoDisponible = true, camara = miCamara, pantalla = miPantalla,
                camaras = gente.sumOf { (if (it.camara) 1 else 0) + (if (it.pantalla) 1 else 0) } + (if (miCamara) 1 else 0) + (if (miPantalla) 1 else 0),
                puedoEncenderCamara = false,
            )
            val deOtro = pintar("b6-pantalla-de-otro") {
                PantallaSalaPc(s, activa(listOf(p(0, camara = true, pantalla = true), p(1, camara = true), p(2)), miCamara = true, miPantalla = false), imagenes)
            }
            val mia = pintar("b6-comparto-mi-pantalla") {
                PantallaSalaPc(s, activa(listOf(p(1, camara = true), p(2)), miCamara = true, miPantalla = true), imagenes)
            }
            fun cuenta(img: java.awt.image.BufferedImage, x0: Int, x1: Int, y0: Int, y1: Int, cond: (java.awt.Color) -> Boolean): Int {
                var n = 0
                for (y in y0 until y1 step 2) for (x in x0 until x1 step 2) if (cond(java.awt.Color(img.getRGB(x, y)))) n++
                return n
            }
            val blanco: (java.awt.Color) -> Boolean = { it.red > 245 && it.green > 245 && it.blue > 245 }
            val marca: (java.awt.Color) -> Boolean = { it.red > 170 && it.green < 80 && it.blue < 80 }
            // La pantalla de otro ocupa la parte de arriba, ancha: mucho blanco ahí.
            val blancoOtro = cuenta(deOtro, 0, 1000, 120, 480, blanco)
            val blancoMia = cuenta(mia, 0, 1000, 120, 480, blanco)
            assertTrue("la pantalla de otro se pinta grande: $blancoOtro frente a $blancoMia", blancoOtro > blancoMia + 8_000)
            // La marca roja, solo cuando comparto (más rojo que el botón de salir solo).
            val rojoOtro = cuenta(deOtro, 0, 1000, 0, 720, marca)
            val rojoMia = cuenta(mia, 0, 1000, 0, 720, marca)
            assertTrue("la marca «Compartiendo pantalla» cuando comparto: $rojoMia frente a $rojoOtro", rojoMia > rojoOtro + 400)
        } finally {
            s.close()
        }
    }
}
