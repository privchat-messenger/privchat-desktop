package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.privchat.escritorio.H264Nativo
import es.secureaudit.privchat.escritorio.VentanasNativo
import es.secureaudit.privchat.llamada.EncuadreVideo
import es.secureaudit.privchat.llamada.FuentePantalla
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Robot
import java.awt.Window
import java.awt.image.BufferedImage
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.concurrent.thread
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Compartir pantalla en el PC (bloque 6, docs/diseno-compartir-pantalla.md y la medida F0 del 30-11,
 * docs/mediciones/bloque6-2026-11-30/).
 *
 * Se captura con `Robot` **el rectángulo elegido, con lo que haya encima** (no hay nativa nueva); las ventanas de
 * PrivChat que caigan dentro se **tapan en negro** antes de codificar. Lo que F0 midió que hace falta para que se lea y
 * llegue a tiempo por un cable de 22 KB/s, todo aquí y nada en el cable:
 *
 * 1. **Al vaciarse el cable**: no se captura otro fotograma hasta que el anterior ha salido entero por todos los enlaces
 *    (`listo`), y como mucho [FPS_MAX] por segundo. Así un fotograma clave de 100 KB no desborda la cola de 44 KB.
 * 2. **Un clave cuando la pantalla cambia mucho** (más del 10 % de los puntos): si no, una ventana nueva llegaría como
 *    diferencia y el codificador no le daría bytes.
 * 3. **La calidad del codificador** (docs/diseno-vista-llamada.md §3.2 y la medida de legibilidad del 30-11): se le
 *    declaran [FPS_DECLARADOS] fps y el primer [PELDANOS] (tasa y QP acotado); si un fotograma sale de más de
 *    [LIMITE_FOTOGRAMA] bytes, se vuelve a codificar en el peldaño siguiente (el cable no acepta más de 120 000 por fotograma, y uno que
 *    no cabe no llega nunca).
 *
 * El tamaño: el del rectángulo, hasta 1280×720 (reducido promediando, sin agrandar nunca).
 */
class ZonaPantallaJvm(
    /** En las coordenadas de AWT (las lógicas: con la escala de Windows ya quitada). */
    val rect: Rectangle,
    val todaLaPantalla: Boolean,
) : FuentePantalla

/** Una ventana suelta del sistema (F-D, §3.4): se pinta ella sola con la nativa, aunque esté tapada o se mueva. */
class VentanaJvm(val id: Long, val titulo: String) : FuentePantalla

actual object PantallaCompartidaPc {
    actual val disponible: Boolean by lazy { puedeCompartir(System.getProperty("os.name").orEmpty(), System::getenv) && H264Nativo.disponible && H264Nativo.puedeCodificar }

    actual val emisor: (() -> EmisorPantallaPc)? get() = if (disponible) ({ EmisorPantallaJvm() }) else null

    actual fun pantallas(): List<OpcionPantallaPc> = runCatching {
        GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.mapIndexed { i, d ->
            val b = d.defaultConfiguration.bounds
            OpcionPantallaPc(i + 1, b.width, b.height)
        }
    }.getOrDefault(emptyList())

    actual fun fuenteDePantalla(p: OpcionPantallaPc): FuentePantalla? = runCatching {
        val d = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices[p.indice - 1]
        ZonaPantallaJvm(Rectangle(d.defaultConfiguration.bounds), todaLaPantalla = true)
    }.getOrNull()

    /** Ventanas sueltas: donde se comparte (Windows; Linux con X11) y la nativa sabe listarlas. Se prueba una vez. */
    actual val ventanasDisponibles: Boolean by lazy { disponible && VentanasNativo.ventanas().isNotEmpty() }

    actual fun ventanas(): List<VentanaSistemaPc> =
        if (!disponible) emptyList() else VentanasNativo.ventanas().map { VentanaSistemaPc(it.id, it.titulo, it.ancho, it.alto, it.minimizada) }

    actual fun fuenteDeVentana(v: VentanaSistemaPc): FuentePantalla? = if (ventanasDisponibles) VentanaJvm(v.id, v.titulo) else null

    actual fun miniaturaPantalla(p: OpcionPantallaPc, ancho: Int, alto: Int): ImageBitmap? = runCatching {
        val d = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices[p.indice - 1]
        miniatura(capturarTapada(Robot(d), Rectangle(d.defaultConfiguration.bounds)), ancho, alto)
    }.getOrNull()

    actual fun miniaturaVentana(v: VentanaSistemaPc, ancho: Int, alto: Int): ImageBitmap? =
        runCatching { VentanasNativo.imagen(v.id)?.let { miniatura(it, ancho, alto) } }.getOrNull()

    /** [img] reducida (promediando) para caber en [ancho]×[alto]. */
    internal fun miniatura(img: BufferedImage, ancho: Int, alto: Int): ImageBitmap {
        val f = minOf(1.0, ancho.toDouble() / img.width, alto.toDouble() / img.height)
        val w = maxOf(1, (img.width * f).toInt())
        val h = maxOf(1, (img.height * f).toInt())
        val px = CuentasPantalla.reducir(img.getRGB(0, 0, img.width, img.height, null, 0, img.width), img.width, img.height, w, h)
        return BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).also { it.setRGB(0, 0, w, h, px, 0, w) }.toComposeImageBitmap()
    }

    /** Si hay una capa de elegir zona abierta: solo una a la vez (pulsar «Compartir» cuatro veces abre una). */
    private val eligiendo = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile private var capa: CapaElegirZona? = null

    actual fun elegirZona(texto: String, alElegir: (FuentePantalla?) -> Unit) {
        if (!eligiendo.compareAndSet(false, true)) return
        javax.swing.SwingUtilities.invokeLater {
            // F-D: PrivChat se minimiza mientras se dibuja (se elige sobre el escritorio de verdad) y vuelve al acabar.
            val restaurar = minimizarPrivChat()
            val c = CapaElegirZona(texto) { zona ->
                capa = null
                eligiendo.set(false)
                restaurar()
                alElegir(zona)
            }
            capa = c
            abrirCapa(c)
        }
    }

    /** Lo que abre la capa: en las pruebas, nada (no se tapa la pantalla de quien usa el PC). */
    internal var abrirCapa: (CapaElegirZona) -> Unit = { it.abrir() }

    /**
     * Minimiza las ventanas de PrivChat con marco (la principal) y devuelve lo que las vuelve a poner. En las pruebas, se
     * cambia por algo que no toca ninguna ventana.
     */
    internal var minimizarPrivChat: () -> (() -> Unit) = {
        val minimizadas = java.awt.Frame.getFrames().filter { it.isDisplayable && it.isVisible && !it.isUndecorated && (it.extendedState and java.awt.Frame.ICONIFIED) == 0 }
        minimizadas.forEach { it.extendedState = it.extendedState or java.awt.Frame.ICONIFIED }
        val r: () -> Unit = {
            javax.swing.SwingUtilities.invokeLater {
                minimizadas.forEach { f ->
                    f.extendedState = f.extendedState and java.awt.Frame.ICONIFIED.inv()
                    f.toFront()
                }
            }
        }
        r
    }

    actual fun cancelarEleccion() {
        javax.swing.SwingUtilities.invokeLater { capa?.cancelarSinAvisar() }
    }

    /** En los PC se elige en el diálogo de PrivChat (pantallas, ventanas, zona): no hay hoja del sistema. */
    actual val selectorDelSistema: Boolean = false

    actual fun abrirSelectorDelSistema(alEmpezar: (FuentePantalla) -> Unit) {}

    /** Solo para las pruebas: si hay una elección en marcha. */
    internal val hayEleccion: Boolean get() = eligiendo.get()

    /**
     * Windows, o Linux con X11 fuera del snap. En Wayland `Robot` no ve lo de las demás apps; macOS pide el permiso de
     * grabación de pantalla y no está probado; el snap no tiene vídeo. Ahí: «No disponible».
     */
    internal fun puedeCompartir(os: String, entorno: (String) -> String?): Boolean {
        val so = os.lowercase(Locale.ROOT)
        if (so.startsWith("windows")) return true
        if (!so.contains("linux")) return false
        if (!entorno("SNAP").isNullOrBlank()) return false
        if (entorno("XDG_SESSION_TYPE")?.lowercase(Locale.ROOT) == "wayland" || !entorno("WAYLAND_DISPLAY").isNullOrBlank()) return false
        return !entorno("DISPLAY").isNullOrBlank()
    }
}

/** Las cuentas de la pantalla compartida, sin pantalla de por medio (para poder probarlas). */
internal object CuentasPantalla {
    // Lo que no depende de la plataforma vive en :nucleo desde el 03-12-2026 (O333: los teléfonos usarán lo mismo).
    // Aquí se queda con los mismos nombres, para que nada del escritorio cambie.
    const val ANCHO_MAX = es.secureaudit.privchat.llamada.CuentasPantallaComun.ANCHO_MAX
    const val ALTO_MAX = es.secureaudit.privchat.llamada.CuentasPantallaComun.ALTO_MAX
    const val FPS_MAX = es.secureaudit.privchat.llamada.CuentasPantallaComun.FPS_MAX
    const val FPS_DECLARADOS = es.secureaudit.privchat.llamada.CuentasPantallaComun.FPS_DECLARADOS
    val TASAS: IntArray get() = es.secureaudit.privchat.llamada.CuentasPantallaComun.TASAS
    val PELDANOS: List<es.secureaudit.privchat.llamada.CuentasPantallaComun.Peldano> get() = es.secureaudit.privchat.llamada.CuentasPantallaComun.PELDANOS
    const val LIMITE_FOTOGRAMA = es.secureaudit.privchat.llamada.CuentasPantallaComun.LIMITE_FOTOGRAMA
    const val ESPERA_QUIETA_MAX_MS = es.secureaudit.privchat.llamada.CuentasPantallaComun.ESPERA_QUIETA_MAX_MS
    const val VOLVER_A_SUBIR_MS = es.secureaudit.privchat.llamada.CuentasPantallaComun.VOLVER_A_SUBIR_MS
    const val CAMBIO_POR_MIL = es.secureaudit.privchat.llamada.CuentasPantallaComun.CAMBIO_POR_MIL
    const val CAMBIO_MOVIMIENTO_POR_MIL = es.secureaudit.privchat.llamada.CuentasPantallaComun.CAMBIO_MOVIMIENTO_POR_MIL

    /**
     * La zona más pequeña que se puede elegir arrastrando, en puntos de AWT: 200×150 (por debajo no se lee nada útil, y un
     * clic sin arrastrar o un arrastre sin querer no empiezan a emitir). Por encima de 1280×720 se reduce, como en F0.
     */
    const val ZONA_MIN_ANCHO = 200
    const val ZONA_MIN_ALTO = 150

    /** La vista previa de quien comparte (prueba final del 30-11): como mucho esto, sacado del fotograma ya reducido. */
    const val VISTA_ANCHO = 480
    const val VISTA_ALTO = 270

    /**
     * Por mil de [zona] que pisan [ventanas] (las de PrivChat, que salen en negro), contando bien los solapes: una
     * rejilla de 64×36 puntos repartidos por la zona.
     */
    fun tapadoPorMil(zona: Rectangle, ventanas: List<Rectangle>): Int {
        if (zona.isEmpty) return 0
        val dentro = ventanas.map { it.intersection(zona) }.filter { !it.isEmpty }
        if (dentro.isEmpty()) return 0
        val nx = 64
        val ny = 36
        var tapados = 0
        for (j in 0 until ny) {
            val y = zona.y + ((2 * j + 1) * zona.height.toLong() / (2 * ny)).toInt()
            for (i in 0 until nx) {
                val x = zona.x + ((2 * i + 1) * zona.width.toLong() / (2 * nx)).toInt()
                if (dentro.any { it.contains(x, y) }) tapados++
            }
        }
        return (tapados * 1000L / (nx * ny)).toInt()
    }

    /** El tamaño codificado: el de [w]×[h] dentro de 1280×720, sin agrandar y en números pares. */
    fun tamano(w: Int, h: Int): Pair<Int, Int> = es.secureaudit.privchat.llamada.CuentasPantallaComun.tamano(w, h)

    /**
     * Tapa en negro, dentro de [img] (la captura de [zona], a [escala] puntos de pantalla por cada punto de AWT), lo
     * que pisa cada una de [ventanas] (en coordenadas de AWT), con [margen] puntos más por cada lado. **Tapa de más,
     * nunca de menos**: redondea hacia fuera. Devuelve cuántos rectángulos ha pintado.
     */
    fun tapar(img: BufferedImage, zona: Rectangle, escalaX: Double, escalaY: Double, ventanas: List<Rectangle>, margen: Int = 2): Int {
        var n = 0
        val g = img.createGraphics()
        try {
            g.color = java.awt.Color.BLACK
            for (v in ventanas) {
                val i = v.intersection(zona)
                if (i.isEmpty) continue
                val x0 = (floor((i.x - zona.x) * escalaX).toInt() - margen).coerceAtLeast(0)
                val y0 = (floor((i.y - zona.y) * escalaY).toInt() - margen).coerceAtLeast(0)
                val x1 = (ceil((i.x + i.width - zona.x) * escalaX).toInt() + margen).coerceAtMost(img.width)
                val y1 = (ceil((i.y + i.height - zona.y) * escalaY).toInt() + margen).coerceAtMost(img.height)
                if (x1 > x0 && y1 > y0) {
                    g.fillRect(x0, y0, x1 - x0, y1 - y0)
                    n++
                }
            }
        } finally {
            g.dispose()
        }
        return n
    }

    fun reducir(argb: IntArray, w: Int, h: Int, tw: Int, th: Int): IntArray = es.secureaudit.privchat.llamada.CuentasPantallaComun.reducir(argb, w, h, tw, th)
    fun nv12(rgb: IntArray, w: Int, h: Int, nv12: ByteArray) = es.secureaudit.privchat.llamada.CuentasPantallaComun.nv12(rgb, w, h, nv12)
    fun cambioGrande(antes: ByteArray?, ahora: ByteArray): Boolean = es.secureaudit.privchat.llamada.CuentasPantallaComun.cambioGrande(antes, ahora)
    fun cambioPorMil(antes: ByteArray?, ahora: ByteArray): Int = es.secureaudit.privchat.llamada.CuentasPantallaComun.cambioPorMil(antes, ahora)
    fun muestra(nv12: ByteArray, w: Int, h: Int): ByteArray = es.secureaudit.privchat.llamada.CuentasPantallaComun.muestra(nv12, w, h)
}

/** Las ventanas de PrivChat que se ven ahora (la principal, la de la llamada, los diálogos): lo que se tapa. */
internal fun ventanasPropias(): List<Rectangle> = runCatching {
    Window.getWindows().filter { w ->
        w.isShowing && !(w is Frame && (w.extendedState and Frame.ICONIFIED) != 0)
    }.map { Rectangle(it.bounds) }
}.getOrDefault(emptyList())

/**
 * Una captura de [zona] **con las ventanas de PrivChat tapadas**: se miran antes y después de capturar, y se tapan las
 * dos posiciones (por si una se movía justo entonces). A la resolución de la pantalla (con la escala de Windows, más
 * puntos que la zona en coordenadas de AWT). Lo que se devuelve vive solo en memoria.
 */
internal fun capturarTapada(
    robot: Robot,
    zona: Rectangle,
    ventanas: () -> List<Rectangle> = ::ventanasPropias,
    /** Las ventanas que se han tapado (las dos posiciones), para saber cuánto sale en negro. */
    alTapar: (List<Rectangle>) -> Unit = {},
): BufferedImage {
    val antes = ventanas()
    val multi = robot.createMultiResolutionScreenCapture(zona)
    val despues = ventanas()
    val variante = multi.resolutionVariants.maxByOrNull { it.getWidth(null) } ?: error("captura vacía")
    val img = BufferedImage(variante.getWidth(null), variante.getHeight(null), BufferedImage.TYPE_INT_RGB)
    val g = img.createGraphics()
    try {
        g.drawImage(variante, 0, 0, null)
    } finally {
        g.dispose()
    }
    val tapadas = (antes + despues).distinct()
    CuentasPantalla.tapar(img, zona, img.width.toDouble() / zona.width, img.height.toDouble() / zona.height, tapadas)
    alTapar(tapadas)
    return img
}

/**
 * El emisor de pantalla del PC: captura, tapa, reduce y codifica en su propio hilo. [ventanas]: lo que se tapa (las
 * ventanas de PrivChat; en las pruebas, las que hacen de ellas).
 */
class EmisorPantallaJvm(
    private val ventanas: () -> List<Rectangle> = ::ventanasPropias,
    /** Solo en las pruebas con un aparato: una pantalla dibujada en vez de la de verdad (nunca la de quien usa el PC). */
    private val dibujada: ((Rectangle) -> BufferedImage)? = null,
) : EmisorPantallaPc {
    private companion object {
        const val TAG = "PantallaCompartida"
    }

    @Volatile private var vivo = false
    @Volatile private var forzarClave = false

    private val _vista = MutableStateFlow<ImageBitmap?>(null)
    override val vista: StateFlow<ImageBitmap?> = _vista
    private val _tapado = MutableStateFlow(0)
    override val tapadoPorMil: StateFlow<Int> = _tapado
    private val _pausada = MutableStateFlow(false)
    override val pausada: StateFlow<Boolean> = _pausada

    override fun empezar(fuente: FuentePantalla, listo: () -> Boolean, alCaer: () -> Unit, alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
        // Una ventana suelta (F-D): la pinta la nativa, ella sola, aunque esté tapada; sin Robot y sin nada que tapar.
        val ventana = fuente as? VentanaJvm
        val zona = (fuente as? ZonaPantallaJvm)?.rect ?: if (ventana != null) Rectangle(0, 0, 1, 1) else error("fuente de pantalla de otra plataforma")
        check(!zona.isEmpty) { "zona vacía" }
        check(H264Nativo.puedeCodificar) { "sin codificador H.264" }
        if (ventana != null) check(VentanasNativo.imagen(ventana.id) != null) { "la ventana no se deja pintar (¿minimizada o cerrada?)" }
        val robot = if (dibujada == null && ventana == null) Robot() else null
        this.ventana = ventana
        // La primera captura aquí: si el sistema no deja capturar, se sabe ya y el gestor lo dice.
        if (robot != null) capturarTapada(robot, Rectangle(zona.x, zona.y, minOf(zona.width, 8), minOf(zona.height, 8)), ventanas)
        vivo = true
        forzarClave = true
        // Mientras se comparte, un borde rojo dice qué sale: POR FUERA de una zona elegida (no entra en lo capturado), y por
        // dentro del borde de la pantalla con «toda la pantalla» (F-C; como ventana de PrivChat, sale en negro).
        if (robot != null) {
            borde = BordeZona(zona, dentro = (fuente as ZonaPantallaJvm).todaLaPantalla).also { b -> javax.swing.SwingUtilities.invokeLater { if (vivo) b.mostrar() } }
        }
        thread(name = "privchat-pantalla-compartida", isDaemon = true) {
            val bien = bucle(robot, zona, listo, alFotograma)
            quitarBorde()
            if (!bien) runCatching(alCaer)
        }
    }

    @Volatile private var borde: BordeZona? = null
    @Volatile private var ventana: VentanaJvm? = null

    private fun quitarBorde() {
        val b = borde ?: return
        borde = null
        javax.swing.SwingUtilities.invokeLater { b.quitar() }
    }

    override fun pedirClave() {
        forzarClave = true
    }

    /** La vista previa: el fotograma ya reducido ([rgb], de [w]×[h]), reducido otra vez a lo que cabe en la tesela. */
    private fun vistaDe(rgb: IntArray, w: Int, h: Int): ImageBitmap {
        val f = minOf(1.0, CuentasPantalla.VISTA_ANCHO.toDouble() / w, CuentasPantalla.VISTA_ALTO.toDouble() / h)
        val vw = maxOf(1, (w * f).toInt())
        val vh = maxOf(1, (h * f).toInt())
        val px = CuentasPantalla.reducir(rgb, w, h, vw, vh)
        val b = BufferedImage(vw, vh, BufferedImage.TYPE_INT_RGB)
        b.setRGB(0, 0, vw, vh, px, 0, vw)
        return b.toComposeImageBitmap()
    }

    override fun parar() {
        vivo = false
        quitarBorde()
    }

    /** False si se ha caído sola (no porque la pararan). */
    private fun bucle(robot: Robot?, zona: Rectangle, listo: () -> Boolean, alFotograma: (ByteArray, Boolean, Int) -> Unit): Boolean {
        var cod = 0L
        var w = 0
        var h = 0
        var escalon = 0
        var nv12 = ByteArray(0)
        var anterior: ByteArray? = null
        var ultimo = 0L
        // Un cambio grande en curso (desde cuándo) y un clave pendiente para cuando se quede quieta.
        var cambiandoDesde = 0L
        var clavePendiente = false
        var ultimoExceso = 0L
        fun crear(): Long {
            val p = CuentasPantalla.PELDANOS[escalon]
            return H264Nativo.crearPantalla(w, h, CuentasPantalla.FPS_DECLARADOS, p.tasa, p.qpMin, p.qpMax)
        }
        try {
            // La capa de elegir la zona se acaba de cerrar: que no salga en la primera captura.
            Thread.sleep(150)
            while (vivo) {
                Thread.sleep(40)
                if (!vivo) break
                val ahora = System.currentTimeMillis()
                if (ahora - ultimo < 1000L / CuentasPantalla.FPS_MAX || !listo()) continue
                ultimo = ahora
                val v = ventana
                val img = when {
                    v != null -> VentanasNativo.imagen(v.id)
                    robot != null -> capturarTapada(robot, zona, ventanas) { _tapado.value = CuentasPantalla.tapadoPorMil(zona, it) }
                    else -> dibujada!!(zona)
                }
                // La ventana minimizada o cerrada (F-D): en pausa, sin mandar nada; quien mira se queda con lo último.
                _pausada.value = img == null
                if (img == null) continue
                val (tw, th) = CuentasPantalla.tamano(img.width, img.height)
                var nuevo = false
                if (cod == 0L || tw != w || th != h) {
                    if (cod != 0L) H264Nativo.cerrar(cod)
                    w = tw; h = th
                    cod = crear()
                    check(cod != 0L) { "el sistema no da codificador a ${w}x$h" }
                    nv12 = ByteArray(w * h * 3 / 2)
                    forzarClave = true
                    nuevo = true
                }
                val argb = img.getRGB(0, 0, img.width, img.height, null, 0, img.width)
                val reducida = CuentasPantalla.reducir(argb, img.width, img.height, w, h)
                CuentasPantalla.nv12(reducida, w, h, nv12)
                val muestra = CuentasPantalla.muestra(nv12, w, h)
                val cambio = CuentasPantalla.cambioPorMil(anterior, muestra)
                anterior = muestra
                // Se está moviendo (desplazarse, otra ventana): no se manda nada mientras siga, y al quedarse quieta, un
                // clave nítido (prueba del 30-11: mejor eso unos segundos después que una ráfaga de P casi tan grandes
                // como un clave). Quien mira sigue viendo el último fotograma bueno. Como mucho se espera
                // [CuentasPantalla.ESPERA_QUIETA_MAX_MS]: algo que no para (un vídeo) manda un clave cada tanto.
                val moviendose = !nuevo && cambio >= CuentasPantalla.CAMBIO_MOVIMIENTO_POR_MIL
                if (moviendose) {
                    if (cambiandoDesde == 0L) cambiandoDesde = ahora
                    clavePendiente = true
                    if (ahora - cambiandoDesde < CuentasPantalla.ESPERA_QUIETA_MAX_MS) continue
                }
                cambiandoDesde = if (moviendose) ahora else 0L
                val clave = forzarClave || clavePendiente || cambio > CuentasPantalla.CAMBIO_POR_MIL
                forzarClave = false
                clavePendiente = false
                // Tanto rato sin pasarse del tope: el próximo clave, en el peldaño de arriba (más nítido).
                if (clave && !nuevo && escalon > 0 && ahora - ultimoExceso > CuentasPantalla.VOLVER_A_SUBIR_MS) {
                    escalon--
                    H264Nativo.cerrar(cod)
                    cod = crear()
                    check(cod != 0L) { "el sistema no da codificador a ${w}x$h" }
                    nuevo = true
                }
                // Con una nativa sin QP acotado, el primer fotograma de un codificador nuevo no aplica la tasa (medido el
                // 30-11): se tira uno. Con QP acotado no hace falta, pero tampoco estorba.
                if (nuevo) H264Nativo.codificar(cod, nv12, true)
                var r = H264Nativo.codificar(cod, nv12, clave)
                // Demasiado grande: el peldaño siguiente, y el mismo fotograma otra vez, como clave.
                while (r != null && r.size - 1 > CuentasPantalla.LIMITE_FOTOGRAMA && escalon < CuentasPantalla.PELDANOS.lastIndex) {
                    escalon++
                    ultimoExceso = ahora
                    val p = CuentasPantalla.PELDANOS[escalon]
                    Registro.i(TAG, "Fotograma de ${r.size - 1} B: peldaño $escalon (${p.tasa / 1000} kbit/s, QP ${p.qpMin}–${p.qpMax})")
                    H264Nativo.cerrar(cod)
                    cod = crear()
                    check(cod != 0L) { "el sistema no da codificador a ${w}x$h" }
                    H264Nativo.codificar(cod, nv12, true)
                    r = H264Nativo.codificar(cod, nv12, true)
                }
                if (r != null && r.size > 1) {
                    if (r.size - 1 <= EncuadreVideo.MAX_FOTOGRAMA) {
                        alFotograma(r.copyOfRange(1, r.size), r[0].toInt() != 0, 0)
                        // Lo que acaba de salir, en pequeño y solo aquí: quien comparte ve lo que ven los demás.
                        _vista.value = vistaDe(reducida, w, h)
                    } else {
                        // Ni a la tasa más baja cabe: no se manda (no llegaría) y el siguiente es clave.
                        Registro.w(TAG, "Fotograma de ${r.size - 1} B: no cabe en el cable")
                        forzarClave = true
                    }
                }
            }
            return true
        } catch (e: Exception) {
            Registro.w(TAG, "Pantalla compartida caída", e)
            return !vivo
        } finally {
            vivo = false
            if (cod != 0L) H264Nativo.cerrar(cod)
        }
    }
}

/**
 * Elegir una zona arrastrando (decisión del 30-11, opción A), sin ventanas de por medio: lo que hace la capa con el
 * ratón, para poder probarlo. Coordenadas de la pantalla en la que se arrastra; el resultado, en las de AWT.
 */
internal class EleccionZona(private val pantalla: Rectangle) {
    private var desde: java.awt.Point? = null
    private var hasta: java.awt.Point? = null

    /** Lo que se está arrastrando, para pintarlo (en coordenadas de la capa). */
    val actual: Rectangle?
        get() {
            val a = desde ?: return null
            val b = hasta ?: return null
            return Rectangle(minOf(a.x, b.x), minOf(a.y, b.y), kotlin.math.abs(b.x - a.x), kotlin.math.abs(b.y - a.y))
        }

    fun presionar(x: Int, y: Int) {
        desde = java.awt.Point(x, y)
        hasta = java.awt.Point(x, y)
    }

    fun arrastrar(x: Int, y: Int) {
        if (desde != null) hasta = java.awt.Point(x, y)
    }

    /**
     * Al soltar: la zona en coordenadas de AWT, o null si no llega al mínimo (un clic sin arrastre, o un arrastre corto,
     * cancela). Recortada a la pantalla en la que se arrastró.
     */
    fun soltar(x: Int, y: Int): Rectangle? {
        if (desde == null) return null
        hasta = java.awt.Point(x, y)
        val r = actual!!
        desde = null
        hasta = null
        val z = Rectangle(r.x + pantalla.x, r.y + pantalla.y, r.width, r.height).intersection(pantalla)
        return z.takeIf { it.width >= CuentasPantalla.ZONA_MIN_ANCHO && it.height >= CuentasPantalla.ZONA_MIN_ALTO }
    }
}

/**
 * «Una ventana»: una capa casi transparente encima de cada pantalla; se arrastra un rectángulo sobre la ventana que se
 * quiere enseñar. Esc, un clic sin arrastrar o un rectángulo menor que el mínimo cancelan, y entonces no se emite nada.
 * Las capas son ventanas de PrivChat: si alguna siguiera en pantalla al capturar, saldría tapada en negro.
 */
internal class CapaElegirZona(private val texto: String, private val alElegir: (FuentePantalla?) -> Unit) {
    private val capas = ArrayList<javax.swing.JWindow>()
    private var hecho = false

    fun abrir() {
        val pantallas = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
        for (d in pantallas) {
            val b = d.defaultConfiguration.bounds
            val w = javax.swing.JWindow(d.defaultConfiguration)
            w.bounds = b
            w.isAlwaysOnTop = true
            // Translúcida si el sistema la deja; si no, opaca a medias, que también deja ver lo de debajo.
            val porPunto = d.isWindowTranslucencySupported(java.awt.GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT)
            if (porPunto) w.background = java.awt.Color(0, 0, 0, 1) else runCatching { w.opacity = 0.35f }
            w.contentPane = Lienzo(b, porPunto)
            capas += w
        }
        for (w in capas) w.isVisible = true
        capas.firstOrNull()?.let { it.toFront(); it.requestFocus(); (it.contentPane as? javax.swing.JComponent)?.requestFocusInWindow() }
    }

    private fun cerrar(zona: Rectangle?) {
        if (hecho) return
        hecho = true
        for (w in capas) w.dispose()
        capas.clear()
        alElegir(zona?.let { ZonaPantallaJvm(it, todaLaPantalla = false) })
    }

    /** Se ha colgado mientras se elegía: la capa se va y no se comparte nada. */
    fun cancelarSinAvisar() = cerrar(null)

    /** Solo para las pruebas: como si se soltara el ratón con esta zona (o se cancelara, con null). */
    internal fun soltarParaPrueba(zona: Rectangle?) = cerrar(zona)

    private inner class Lienzo(pantalla: Rectangle, private val porPunto: Boolean) : javax.swing.JComponent() {
        private val eleccion = EleccionZona(pantalla)

        init {
            isOpaque = false
            isFocusable = true
            cursor = java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.CROSSHAIR_CURSOR)
            val raton = object : java.awt.event.MouseAdapter() {
                override fun mousePressed(e: java.awt.event.MouseEvent) {
                    eleccion.presionar(e.x, e.y)
                    repaint()
                }

                override fun mouseDragged(e: java.awt.event.MouseEvent) {
                    eleccion.arrastrar(e.x, e.y)
                    repaint()
                }

                override fun mouseReleased(e: java.awt.event.MouseEvent) {
                    cerrar(eleccion.soltar(e.x, e.y))
                }
            }
            addMouseListener(raton)
            addMouseMotionListener(raton)
            addKeyListener(object : java.awt.event.KeyAdapter() {
                override fun keyPressed(e: java.awt.event.KeyEvent) {
                    if (e.keyCode == java.awt.event.KeyEvent.VK_ESCAPE) cerrar(null)
                }
            })
        }

        override fun paintComponent(g0: java.awt.Graphics) {
            val g = g0.create() as java.awt.Graphics2D
            try {
                g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
                if (porPunto) {
                    g.color = java.awt.Color(0, 0, 0, 70)
                    g.fillRect(0, 0, width, height)
                }
                eleccion.actual?.let { r ->
                    if (porPunto) {
                        g.composite = java.awt.AlphaComposite.Clear
                        g.fillRect(r.x, r.y, r.width, r.height)
                        g.composite = java.awt.AlphaComposite.SrcOver
                    }
                    g.color = java.awt.Color(0x4F, 0xC3, 0xF7)
                    g.stroke = java.awt.BasicStroke(3f)
                    g.drawRect(r.x, r.y, r.width, r.height)
                }
                g.font = java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 18)
                val ancho = g.fontMetrics.stringWidth(texto)
                val x = (width - ancho) / 2
                g.color = java.awt.Color(0, 0, 0, 190)
                g.fillRoundRect(x - 16, 24, ancho + 32, 40, 14, 14)
                g.color = java.awt.Color.WHITE
                g.drawString(texto, x, 50)
            } finally {
                g.dispose()
            }
        }
    }
}

/**
 * El borde rojo de la zona que se comparte, en la pantalla de quien la comparte: cuatro tiras de [GROSOR] puntos
 * **por fuera** del rectángulo, así que no entran en lo capturado (y si una lo pisara, es una ventana de PrivChat: saldría
 * tapada). Donde la zona toca el borde de la pantalla, esa tira queda fuera de la pantalla y no se ve.
 */
internal class BordeZona(private val zona: Rectangle, private val dentro: Boolean = false) {
    companion object {
        const val GROSOR = 4

        /** Las cuatro tiras, por fuera de [z] (arriba, abajo, izquierda, derecha). */
        fun tiras(z: Rectangle): List<Rectangle> = listOf(
            Rectangle(z.x - GROSOR, z.y - GROSOR, z.width + 2 * GROSOR, GROSOR),
            Rectangle(z.x - GROSOR, z.y + z.height, z.width + 2 * GROSOR, GROSOR),
            Rectangle(z.x - GROSOR, z.y, GROSOR, z.height),
            Rectangle(z.x + z.width, z.y, GROSOR, z.height),
        )

        /** Las cuatro tiras, por dentro de [z] (toda la pantalla: por fuera no hay nada). */
        fun tirasDentro(z: Rectangle): List<Rectangle> = listOf(
            Rectangle(z.x, z.y, z.width, GROSOR),
            Rectangle(z.x, z.y + z.height - GROSOR, z.width, GROSOR),
            Rectangle(z.x, z.y, GROSOR, z.height),
            Rectangle(z.x + z.width - GROSOR, z.y, GROSOR, z.height),
        )
    }

    private val ventanas = ArrayList<javax.swing.JWindow>()

    fun mostrar() {
        for (t in if (dentro) tirasDentro(zona) else tiras(zona)) {
            val w = javax.swing.JWindow()
            w.bounds = t
            w.isAlwaysOnTop = true
            w.focusableWindowState = false
            w.contentPane.background = java.awt.Color(0xE5, 0x39, 0x35)
            w.isVisible = true
            ventanas += w
        }
    }

    fun quitar() {
        for (w in ventanas) w.dispose()
        ventanas.clear()
    }
}
