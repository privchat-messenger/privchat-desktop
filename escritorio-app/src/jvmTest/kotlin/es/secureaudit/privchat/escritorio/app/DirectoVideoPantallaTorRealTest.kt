package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.DirectosCanal
import es.secureaudit.privchat.chat.EmpezarDirectoCanal
import es.secureaudit.privchat.chat.EstadoDirectoCanal
import es.secureaudit.privchat.chat.FaseVerDirecto
import es.secureaudit.privchat.chat.FinDirectoCanal
import es.secureaudit.privchat.chat.VerDirectoCanal
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.H264Nativo
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.EncuadreVideo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Una «cámara» sin webcam, para **ver** en pantalla el vídeo de un directo: un
 * dibujo que se mueve (un fondo que cambia de color, una pelota que rebota, una
 * onda y un reloj con décimas y el número de fotograma), a 320×240 y 15 por
 * segundo, **codificado con el H.264 de la app** ([H264Nativo], el de las
 * videollamadas). La mitad de entrada —descodificar y dar la imagen— es la de
 * la app tal cual ([MediosVideoJvm]). Así lo que se ve en la pantalla de quien
 * mira ha pasado por el codificador, el segmento, Tor y el descodificador de
 * verdad, sin enseñar la habitación de nadie.
 */
internal class VideoPcDePrueba(private val rotulo: String) : VideoPc {
    private companion object {
        const val ANCHO = 320
        const val ALTO = 240
    }

    private val pantalla = MediosVideoJvm()
    override val remota: StateFlow<ImageBitmap?> get() = pantalla.remota
    private val _propia = MutableStateFlow<ImageBitmap?>(null)
    override val propia: StateFlow<ImageBitmap?> = _propia

    @Volatile private var camaraViva = false
    @Volatile private var forzarClave = false
    @Volatile private var vuelta = 0
    val emitidos = AtomicLong()

    override fun empezarCamara(alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
        check(H264Nativo.puedeCodificar) { "sin codificador H.264" }
        camaraViva = true
        val mia = ++vuelta
        thread(name = "video-de-prueba-camara", isDaemon = true) {
            val cod = H264Nativo.codificadorCrear(ANCHO, ALTO, 15, 140_000)
            if (cod == 0L) {
                camaraViva = false
                return@thread
            }
            val img = BufferedImage(ANCHO, ALTO, BufferedImage.TYPE_INT_RGB)
            val nv12 = ByteArray(ANCHO * ALTO * 3 / 2)
            val rgb = IntArray(ANCHO * ALTO)
            val inicio = System.nanoTime()
            var n = 0L
            try {
                while (camaraViva && vuelta == mia) {
                    dibujar(img, n)
                    img.getRGB(0, 0, ANCHO, ALTO, rgb, 0, ANCHO)
                    aNv12(rgb, nv12)
                    val clave = forzarClave
                    forzarClave = false
                    H264Nativo.codificar(cod, nv12, clave)?.let { r ->
                        if (r.size > 1) {
                            alFotograma(r.copyOfRange(1, r.size), r[0].toInt() != 0, 0)
                            emitidos.incrementAndGet()
                        }
                    }
                    // La imagen propia: una copia (el lienzo se vuelve a pintar).
                    if (n % 2 == 0L) _propia.value = BufferedImage(ANCHO, ALTO, BufferedImage.TYPE_INT_RGB).also { it.setRGB(0, 0, ANCHO, ALTO, rgb, 0, ANCHO) }.toComposeImageBitmap()
                    n++
                    val espera = (inicio + n * 66_666_667L - System.nanoTime()) / 1_000_000L
                    if (espera > 0) Thread.sleep(espera)
                }
            } finally {
                H264Nativo.cerrar(cod)
                _propia.value = null
            }
        }
    }

    /** Lo que «ve» la cámara en el fotograma [n]: todo se mueve, y el reloj dice cuándo se dibujó. */
    private fun dibujar(img: BufferedImage, n: Long) {
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        val t = n / 15.0
        val tono = ((t / 20.0) % 1.0).toFloat()
        g.paint = GradientPaint(0f, 0f, Color.getHSBColor(tono, 0.55f, 0.55f), ANCHO.toFloat(), ALTO.toFloat(), Color.getHSBColor((tono + 0.25f) % 1f, 0.6f, 0.25f))
        g.fillRect(0, 0, ANCHO, ALTO)
        // Una onda que avanza.
        g.color = Color(255, 255, 255, 110)
        g.stroke = BasicStroke(3f)
        var antes = 0
        for (x in 0..ANCHO step 4) {
            val y = (170 + 22 * sin(x / 28.0 + t * 3.0)).toInt()
            if (x > 0) g.drawLine(x - 4, antes, x, y)
            antes = y
        }
        // Una pelota que rebota de lado a lado y arriba y abajo.
        val bx = (abs(((t * 90) % (2 * (ANCHO - 44))) - (ANCHO - 44))).toInt()
        val by = (60 + 50 * abs(sin(t * PI * 0.9))).toInt()
        g.color = Color(255, 214, 64)
        g.fillOval(bx, ALTO - 44 - by, 44, 44)
        g.color = Color(0, 0, 0, 60)
        g.fillOval(bx + 4, ALTO - 12, 36, 8)
        // El reloj del directo y el número de fotograma.
        val total = (t * 10).toLong()
        val reloj = "%d:%02d.%d".format(total / 600, (total / 10) % 60, total % 10)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 44)
        g.color = Color(0, 0, 0, 120)
        g.drawString(reloj, 22, 62)
        g.color = Color.WHITE
        g.drawString(reloj, 20, 60)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 15)
        g.drawString("$rotulo · fotograma $n", 22, 86)
        g.dispose()
    }

    private fun aNv12(rgb: IntArray, nv12: ByteArray) {
        val uv0 = ANCHO * ALTO
        for (y in 0 until ALTO) {
            for (x in 0 until ANCHO) {
                val c = rgb[y * ANCHO + x]
                val r = (c shr 16) and 0xff
                val g = (c shr 8) and 0xff
                val b = c and 0xff
                nv12[y * ANCHO + x] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255).toByte()
                if (y % 2 == 0 && x % 2 == 0) {
                    val o = uv0 + (y / 2) * ANCHO + x
                    nv12[o] = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
                    nv12[o + 1] = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
                }
            }
        }
    }

    override fun pedirClave() {
        forzarClave = true
    }

    override fun pararCamara() {
        camaraViva = false
        vuelta++
    }

    override fun pintar(f: EncuadreVideo.Fotograma) = pantalla.pintar(f)

    override fun parar() {
        pararCamara()
        pantalla.parar()
    }
}

/**
 * **El vídeo de un directo de canal, visto en pantalla y por Tor de verdad**
 * (docs/diseno-llamadas-grupo-y-directos.md §9.9; fase 7): dos escritorios
 * enteros, cada uno con su Tor. Ana tiene un canal y emite con vídeo; Bruno lo
 * sigue, entra y **mira**. Las pantallas son las de la app (`PanelCanalPropio`
 * y `PanelCanalSuscrito`), pintadas sin ventana, y se guardan como las vería
 * cada uno: tres capturas de cada lado, separadas un segundo y medio, para ver
 * que la imagen se mueve. La cámara es [VideoPcDePrueba]; el códec, el
 * transporte, los segmentos, las firmas y el descodificador, los de producción.
 *
 * ```
 * PRIVCHAT_DIRECTO_VIDEO_PANTALLA=<carpeta> gradlew :escritorio-app:jvmTest --tests "*DirectoVideoPantallaTorRealTest*"
 * ```
 */
class DirectoVideoPantallaTorRealTest {

    private val t0 = System.currentTimeMillis()
    private lateinit var carpeta: File

    private fun paso(linea: String) {
        val l = "[t=${(System.currentTimeMillis() - t0) / 1000} s] $linea"
        println(">>> $l")
        runCatching { File(carpeta, "pasos.txt").appendText(l + "\n") }
    }

    private fun espera(que: String, segundos: Long, empujar: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimo = 0L
        while (System.currentTimeMillis() - inicio < segundos * 1000) {
            if (runCatching(condicion).getOrDefault(false)) {
                paso("OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que")
                return true
            }
            if (System.currentTimeMillis() - ultimo > 5_000) {
                runCatching(empujar)
                ultimo = System.currentTimeMillis()
            }
            Thread.sleep(250)
        }
        paso("TIEMPO AGOTADO ($segundos s): $que")
        return false
    }

    private fun nodo(raiz: File, nombre: String, hz: Double): ServiciosEscritorio {
        val almacen = AlmacenEscritorio.estrenar(File(raiz, nombre).apply { mkdirs() }, "una frase larga de prueba para el directo con video".toCharArray())
        val s = ServiciosEscritorio(almacen, displayName = nombre)
        s.preferencias.condicionesAceptadas = true
        s.preferencias.avisoDirectoCanalVisto = true
        val medios = MediosTono(hz)
        s.mediosLlamada = { medios }
        s.mediosVideoSala = { MediosVideoSalaPc({ VideoPcDePrueba(nombre) }) }
        return s
    }

    /** Una pantalla de la app pintada sin ventana, viva: se le pide una captura cuando se quiere. */
    private inner class Pantalla(ancho: Int, alto: Int, contenido: @androidx.compose.runtime.Composable () -> Unit) {
        private val escena = ImageComposeScene(width = ancho, height = alto, density = Density(1f)) {
            // Como en la ventana de la app: el fondo del tema debajo (el fondo de un chat es translúcido) y su color de texto.
            TemaPrivChat {
                androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) { contenido() }
                }
            }
        }
        private var reloj = 0L

        /** Deja pasar [ms] de tiempo real pintando, y devuelve la última imagen. */
        fun captura(nombre: String, ms: Long = 1_500): BufferedImage {
            var png = ByteArray(0)
            val hasta = System.currentTimeMillis() + ms
            while (System.currentTimeMillis() < hasta) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(50)
            }
            File(carpeta, "$nombre.png").writeBytes(png)
            return javax.imageio.ImageIO.read(ByteArrayInputStream(png))
        }

        fun cerrar() = escena.close()
    }

    private fun distintos(a: BufferedImage, b: BufferedImage): Int {
        var n = 0
        for (y in 0 until a.height step 2) for (x in 0 until a.width step 2) if (a.getRGB(x, y) != b.getRGB(x, y)) n++
        return n
    }

    @Test
    fun unEscritorioEmiteConVideoYOtroLoVeEnPantallaPorTor() {
        val destino = System.getenv("PRIVCHAT_DIRECTO_VIDEO_PANTALLA")?.takeIf { it.isNotBlank() }
        assumeTrue("solo con PRIVCHAT_DIRECTO_VIDEO_PANTALLA=<carpeta>", destino != null)
        carpeta = File(destino!!).apply { mkdirs() }
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        assertTrue("hace falta el H.264 del sistema", H264Nativo.puedeCodificar && H264Nativo.puedeVer)
        val raiz = Files.createTempDirectory("privchat-directo-video").toFile()
        val ana = nodo(raiz, "Ana", TONOS_SALA[0])
        val bruno = nodo(raiz, "Bruno", TONOS_SALA[1])
        var pantallaAna: Pantalla? = null
        var pantallaBruno: Pantalla? = null
        try {
            ana.arrancar()
            bruno.arrancar()
            assertTrue(espera("los dos con Tor en línea", 300) { ana.tor.status.value is TorStatus.Online && bruno.tor.status.value is TorStatus.Online })
            val canal = ana.canales.crearCanal("Avisos del tiempo", "El parte, cuando lo hay")
            ana.canales.publicar(canal, "Fin de semana despejado a la vista.")
            ana.canales.publicar(canal, "El lunes vuelve la lluvia.")
            var inv: Canal.Invitacion? = null
            assertTrue(espera("el canal de Ana publicado", 300, { ana.canales.arrancarServicios() }) { ana.canales.invitacionDe(canal)?.also { inv = it } != null })
            val suscrito = bruno.canales.suscribirse(Canal.encodeInvitacion(inv!!))
            assertEquals(canal, suscrito)
            assertTrue(espera("Bruno lee el canal por Tor", 600, { bruno.canales.sondear(canal) }) { (bruno.canales.state.value.suscrito(canal)?.posts?.size ?: 0) >= 2 })

            // Ana emite con vídeo.
            val tEmpezar = System.currentTimeMillis()
            assertEquals(EmpezarDirectoCanal.HECHO, ana.directosCanal.empezar(canal, true, "Directo. Hace falta una versión más nueva de PrivChat para verlo.", conVideo = true))
            assertTrue(espera("el directo de Ana, emitiendo", 300) { (ana.directosCanal.estado.value as? EstadoDirectoCanal.Emitiendo)?.preparando == false })
            paso("METRICA empezar_a_emitir_ms = ${System.currentTimeMillis() - tEmpezar}")
            val emitiendo = ana.directosCanal.estado.value as EstadoDirectoCanal.Emitiendo
            assertTrue("con vídeo y con la cámara encendida", emitiendo.conVideo && emitiendo.camara)
            assertEquals(DirectosCanal.AFORO_VIDEO, emitiendo.aforo)

            // Bruno ve la tarjeta y entra.
            fun registro() = bruno.canales.state.value.suscrito(canal)?.posts?.mapNotNull { DirectosCanal.registroDe(it) }?.lastOrNull { DirectosCanal.enVivo(it, System.currentTimeMillis()) }
            assertTrue(espera("Bruno ve el directo en el canal", 600, { bruno.canales.sondear(canal) }) { registro() != null })
            val r = registro()!!
            assertTrue("el registro dice que lleva vídeo", r.conVideo)
            val tEntrar = System.currentTimeMillis()
            assertEquals(VerDirectoCanal.HECHO, bruno.directosCanal.entrar(canal, r))
            fun viendo() = bruno.directosCanal.estado.value as? EstadoDirectoCanal.Viendo
            fun imagenDeBruno() = (bruno.directosCanal.mediosVideoActivos() as? MediosVideoSalaPc)?.de(DirectosCanal.ID_PANTALLA)?.value
            assertTrue(espera("a Bruno le suena", 600) { viendo()?.fase == FaseVerDirecto.SONANDO })
            paso("METRICA entrar_a_sonar_ms = ${System.currentTimeMillis() - tEntrar}")
            assertTrue(espera("y ve la primera imagen", 60) { imagenDeBruno() != null })
            paso("METRICA entrar_a_primera_imagen_ms = ${System.currentTimeMillis() - tEntrar}")
            assertTrue(viendo()!!.let { it.conVideo && !it.videoNoDisponible })

            // Las dos pantallas de la app, como las ve cada uno.
            pantallaAna = Pantalla(1100, 760) {
                val estado by ana.canales.state.collectAsState()
                estado.propio(canal)?.let { PanelCanalPropio(ana, it) }
            }
            pantallaBruno = Pantalla(1100, 760) {
                val estado by bruno.canales.state.collectAsState()
                estado.suscrito(canal)?.let { PanelCanalSuscrito(bruno, it) }
            }
            val a1 = pantallaAna.captura("quien-emite-1", 2_500)
            val b1 = pantallaBruno.captura("quien-mira-1", 2_500)
            val a2 = pantallaAna.captura("quien-emite-2")
            val b2 = pantallaBruno.captura("quien-mira-2")
            val a3 = pantallaAna.captura("quien-emite-3")
            val b3 = pantallaBruno.captura("quien-mira-3")
            val mueveAna = minOf(distintos(a1, a2), distintos(a2, a3))
            val mueveBruno = minOf(distintos(b1, b2), distintos(b2, b3))
            paso("METRICA pixeles_que_cambian_entre_capturas.quien_emite = $mueveAna")
            paso("METRICA pixeles_que_cambian_entre_capturas.quien_mira = $mueveBruno")
            assertTrue("la imagen propia de quien emite se mueve ($mueveAna)", mueveAna > 300)
            assertTrue("la imagen que ve quien mira se mueve ($mueveBruno)", mueveBruno > 2_000)
            assertEquals("quien emite ve a uno mirando", 1, (ana.directosCanal.estado.value as EstadoDirectoCanal.Emitiendo).mirando)

            // Una reacción, con vídeo: sale con la petición del segmento siguiente y la ven los dos.
            assertTrue(bruno.directosCanal.reaccionar(1))
            assertTrue(espera("la reacción de Bruno, sumada en Ana", 60) { (ana.directosCanal.estado.value as? EstadoDirectoCanal.Emitiendo)?.reacciones == listOf(1, 0, 0, 0) })
            assertTrue(espera("y de vuelta en Bruno", 60) { viendo()?.let { it.reacciones == listOf(1, 0, 0, 0) && it.pendiente == 0 } == true })
            pantallaAna.captura("quien-emite-4-con-una-reaccion", 1_000)
            pantallaBruno.captura("quien-mira-4-con-una-reaccion", 1_000)

            // Medio minuto más, a ver si se sostiene; y termina.
            val antes = (ana.directosCanal.estado.value as EstadoDirectoCanal.Emitiendo).segmentos
            Thread.sleep(30_000)
            val e = ana.directosCanal.estado.value as EstadoDirectoCanal.Emitiendo
            paso("METRICA segmentos_emitidos = ${e.segmentos} (${e.segmentos - antes} en los últimos 30 s)")
            paso("METRICA estado_de_bruno = ${viendo()}")
            assertEquals("Bruno sigue viendo, sin rechazar nada", 0, viendo()!!.rechazados)
            assertEquals(FaseVerDirecto.SONANDO, viendo()!!.fase)
            ana.directosCanal.terminar()
            assertTrue(espera("a Bruno se le dice que ha terminado", 120) { (bruno.directosCanal.estado.value as? EstadoDirectoCanal.Libre)?.fin == FinDirectoCanal.TERMINADO })
            pantallaBruno.captura("quien-mira-5-ha-terminado", 1_000)
            paso("resultado = OK")
        } finally {
            runCatching { pantallaAna?.cerrar() }
            runCatching { pantallaBruno?.cerrar() }
            runCatching { ana.close() }
            runCatching { bruno.close() }
            raiz.deleteRecursively()
        }
    }
}
