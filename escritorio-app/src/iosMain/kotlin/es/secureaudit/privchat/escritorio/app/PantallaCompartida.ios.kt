@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.privchat.llamada.FuentePantalla
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.QuartzCore.CACurrentMediaTime
import platform.ReplayKit.RPSystemBroadcastPickerView
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationState
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIButton
import platform.UIKit.UIControlEventTouchUpInside
import platform.UIKit.UIWindow
import platform.posix.memcpy
import kotlin.concurrent.Volatile

private const val TAG = "PantallaIos"

/**
 * Compartir la pantalla del iPhone en una sala (O333, docs/diseno-compartir-pantalla.md §8): la captura la hace la
 * **extensión de difusión** de ReplayKit (`iosApp/Pantalla`, otro proceso), que la reduce, la codifica con VideoToolbox
 * y deja cada fotograma en un buzón del App Group; aquí se recoge y se manda por `VIDEO_PANTALLA` como cualquier otro.
 *
 * - Se empieza con «Compartir pantalla» en la sala: el aviso de PrivChat y después la hoja del sistema
 *   (`RPSystemBroadcastPickerView`). Cuando la extensión arranca, la sala empieza a compartir.
 * - **Tapado**: mientras PrivChat está en la pantalla (desde que vuelve hasta un segundo después de irse al fondo), lo
 *   capturado va en negro: lo dice el fichero `delante`, que la extensión lee, y además aquí se tira lo que llegue
 *   capturado en ese rato sin ennegrecer (por si la extensión no lo vio a tiempo). Los avisos de PrivChat van sin
 *   nombre ni texto mientras se comparte (`textoDeAviso`, común).
 * - Se deja de compartir desde la sala, desde la barra roja del sistema, al bloquearse PrivChat con el PIN (lo hace la
 *   sala, común) o al salir de la llamada.
 */
actual object PantallaCompartidaPc {
    /** Solo si la app lleva la extensión y el sistema le da el App Group (sin ellos, «No disponible»). */
    actual val disponible: Boolean by lazy {
        val plugins = NSBundle.mainBundle.builtInPlugInsPath
        val conExtension = plugins != null && NSFileManager.defaultManager.fileExistsAtPath("$plugins/PrivChatPantalla.appex")
        conExtension && BuzonPantallaIos.dir != null
    }
    actual val emisor: (() -> EmisorPantallaPc)? get() = if (disponible) ({ EmisorPantallaIos() }) else null
    actual fun pantallas(): List<OpcionPantallaPc> = emptyList()
    actual fun fuenteDePantalla(p: OpcionPantallaPc): FuentePantalla? = null
    actual val ventanasDisponibles: Boolean = false
    actual fun ventanas(): List<VentanaSistemaPc> = emptyList()
    actual fun fuenteDeVentana(v: VentanaSistemaPc): FuentePantalla? = null
    actual fun miniaturaPantalla(p: OpcionPantallaPc, ancho: Int, alto: Int): ImageBitmap? = null
    actual fun miniaturaVentana(v: VentanaSistemaPc, ancho: Int, alto: Int): ImageBitmap? = null
    actual fun elegirZona(texto: String, alElegir: (FuentePantalla?) -> Unit) = alElegir(null)
    actual fun cancelarEleccion() {
        selector?.let { enHiloPrincipal { it.removeFromSuperview() } }
        selector = null
        esperando = false
    }

    actual val selectorDelSistema: Boolean = true

    private var selector: RPSystemBroadcastPickerView? = null

    @Volatile private var esperando = false

    /** Lo que se espera a que la persona confirme en la hoja del sistema (y a la cuenta atrás de tres segundos). */
    private const val ESPERA_SISTEMA_S = 120.0

    /**
     * La hoja del sistema para empezar la difusión, con la extensión de PrivChat ya elegida. Cuando la extensión
     * arranca, [alEmpezar] (en el hilo principal); si la persona cancela, no pasa nada.
     */
    actual fun abrirSelectorDelSistema(alEmpezar: (FuentePantalla) -> Unit) = enHiloPrincipal {
        val app = UIApplication.sharedApplication
        val ventana = app.keyWindow ?: app.windows.firstOrNull() as? UIWindow ?: return@enHiloPrincipal
        BuzonPantallaIos.prepararArranque()
        DelanteIos.vigilar()
        selector?.removeFromSuperview()
        // Fuera de la vista: el botón de PrivChat es el de la sala; este solo abre la hoja.
        val p = RPSystemBroadcastPickerView(frame = CGRectMake(-200.0, -200.0, 44.0, 44.0))
        p.preferredExtension = (NSBundle.mainBundle.bundleIdentifier ?: "es.secureaudit.privchat") + ".pantalla"
        p.showsMicrophoneButton = false
        ventana.addSubview(p)
        selector = p
        val boton = p.subviews.firstOrNull { it is UIButton } as? UIButton
        if (boton == null) {
            Registro.w(TAG, "La hoja de difusión no tiene botón")
            return@enHiloPrincipal
        }
        boton.sendActionsForControlEvents(UIControlEventTouchUpInside)
        esperando = true
        val desde = CACurrentMediaTime()
        CoroutineScope(Dispatchers.Default).launch {
            while (esperando && CACurrentMediaTime() - desde < ESPERA_SISTEMA_S) {
                if (extensionViva()) {
                    esperando = false
                    enHiloPrincipal {
                        selector?.removeFromSuperview()
                        selector = null
                        alEmpezar(FuentePantallaIphone)
                    }
                    return@launch
                }
                delay(250)
            }
            esperando = false
            enHiloPrincipal { selector?.removeFromSuperview(); selector = null }
        }
    }

    /** Si la extensión está viva (ha latido hace poco). */
    internal fun extensionViva(): Boolean {
        val t = BuzonPantallaIos.numeros("latido").firstOrNull() ?: return false
        return !BuzonPantallaIos.existe("fin") && CACurrentMediaTime() - t < 3.0
    }
}

/** La pantalla entera del iPhone (la única que da ReplayKit). */
internal object FuentePantallaIphone : FuentePantalla

/** El buzón que comparte la app con la extensión (`<App Group>/pantalla/`; los nombres, en `iosApp/Pantalla/Motor.swift`). */
internal object BuzonPantallaIos {
    private const val GRUPO = "group.es.secureaudit.privchat"

    val dir: String? by lazy {
        val base = NSFileManager.defaultManager.containerURLForSecurityApplicationGroupIdentifier(GRUPO)?.path ?: return@lazy null
        val d = "$base/pantalla"
        NSFileManager.defaultManager.createDirectoryAtPath(d, withIntermediateDirectories = true, attributes = null, error = null)
        d
    }

    fun existe(n: String): Boolean = dir?.let { NSFileManager.defaultManager.fileExistsAtPath("$it/$n") } == true

    fun borrar(n: String) {
        dir?.let { NSFileManager.defaultManager.removeItemAtPath("$it/$n", error = null) }
    }

    fun leer(n: String): ByteArray? {
        val d = dir ?: return null
        val datos = NSData.dataWithContentsOfFile("$d/$n") ?: return null
        val largo = datos.length.toInt()
        if (largo == 0) return ByteArray(0)
        val b = ByteArray(largo)
        b.usePinned { memcpy(it.addressOf(0), datos.bytes, datos.length) }
        return b
    }

    /** Entero o nada (el sistema escribe al lado y renombra). */
    fun escribir(n: String, b: ByteArray) {
        val d = dir ?: return
        val datos = if (b.isEmpty()) NSData() else b.usePinned { NSData.create(bytes = it.addressOf(0), length = b.size.toULong()) }
        datos.writeToFile("$d/$n", atomically = true)
    }

    fun numeros(n: String): List<Double> = leer(n)?.decodeToString()?.split(' ', '\n')?.mapNotNull { it.trim().toDoubleOrNull() } ?: emptyList()

    /** Antes de abrir la hoja: nada de una vez anterior. */
    fun prepararArranque() {
        for (n in listOf("fin", "latido", "parar", "fotograma", "vista", "pide", "clave")) borrar(n)
    }
}

/**
 * Cuándo se ve PrivChat en la pantalla (lo que la extensión manda en negro): desde que vuelve
 * (`willEnterForeground`/`didBecomeActive`) hasta que se va al fondo (`didEnterBackground`) y un segundo más (la
 * animación de irse). El Centro de control o la hoja de la difusión encima no cuentan como irse: PrivChat sigue debajo.
 */
internal object DelanteIos {
    /** Antes de que PrivChat se apunte delante, lo capturado se toma como tapado este rato. */
    const val MARGEN_ANTES_S = 0.5
    const val MARGEN_DESPUES_S = 1.0

    private class Intervalo(val desde: Double, var hasta: Double)

    private val intervalos = ArrayList<Intervalo>()
    private var vigilando = false
    private val _porMil = MutableStateFlow(0)

    /** 1000 mientras PrivChat está delante y se comparte: lo que ven los demás es negro (lo dice la sala). */
    val porMil: StateFlow<Int> = _porMil

    @Volatile var compartiendo = false
        set(v) {
            field = v
            enHiloPrincipal { escribir() }
        }

    fun vigilar() = enHiloPrincipal {
        if (vigilando) return@enHiloPrincipal
        vigilando = true
        val c = NSNotificationCenter.defaultCenter
        val q = NSOperationQueue.mainQueue
        c.addObserverForName(UIApplicationWillEnterForegroundNotification, null, q) { abrir() }
        c.addObserverForName(UIApplicationDidBecomeActiveNotification, null, q) { abrir() }
        c.addObserverForName(UIApplicationDidEnterBackgroundNotification, null, q) { cerrar() }
        if (UIApplication.sharedApplication.applicationState != UIApplicationState.UIApplicationStateBackground) abrir()
    }

    private fun abrir() {
        val ultimo = intervalos.lastOrNull()
        if (ultimo == null || ultimo.hasta != 0.0) {
            intervalos.add(Intervalo(CACurrentMediaTime(), 0.0))
            while (intervalos.size > 8) intervalos.removeAt(0)
        }
        escribir()
    }

    private fun cerrar() {
        intervalos.lastOrNull()?.takeIf { it.hasta == 0.0 }?.hasta = CACurrentMediaTime()
        escribir()
    }

    private fun escribir() {
        val u = intervalos.lastOrNull()
        _porMil.value = if (compartiendo && u != null && u.hasta == 0.0) 1000 else 0
        if (u == null) BuzonPantallaIos.borrar("delante") else BuzonPantallaIos.escribir("delante", "${u.desde} ${u.hasta}".encodeToByteArray())
    }

    /** Si lo capturado a [t] (CACurrentMediaTime) pudo llevar PrivChat delante. */
    fun tapado(t: Double): Boolean = enHiloPrincipalValor {
        intervalos.any { t >= it.desde - MARGEN_ANTES_S && (it.hasta == 0.0 || t <= it.hasta + MARGEN_DESPUES_S) }
    }

    private fun <T> enHiloPrincipalValor(f: () -> T): T {
        if (platform.Foundation.NSThread.isMainThread) return f()
        var r: T? = null
        platform.darwin.dispatch_sync(platform.darwin.dispatch_get_main_queue()) { r = f() }
        @Suppress("UNCHECKED_CAST")
        return r as T
    }
}

/**
 * Una vez que se comparte: recoge del buzón lo que codifica la extensión y se lo da a la sala. Pide un fotograma solo
 * con el cable libre ([empezar] `listo`), como los PC; deja de compartir si la extensión se acaba.
 */
internal class EmisorPantallaIos : EmisorPantallaPc {
    private val _vista = MutableStateFlow<ImageBitmap?>(null)
    override val vista: StateFlow<ImageBitmap?> = _vista
    override val tapadoPorMil: StateFlow<Int> = DelanteIos.porMil

    @Volatile private var vivo = false

    @Volatile override var paradaPorLaPersona = false
        private set

    override fun empezar(fuente: FuentePantalla, listo: () -> Boolean, alCaer: () -> Unit, alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
        check(fuente === FuentePantallaIphone) { "en el iPhone solo se comparte la pantalla entera" }
        check(PantallaCompartidaPc.extensionViva()) { "la extensión de difusión no está" }
        vivo = true
        DelanteIos.vigilar()
        DelanteIos.compartiendo = true
        BuzonPantallaIos.borrar("pide")
        BuzonPantallaIos.escribir("clave", ByteArray(0))
        CoroutineScope(Dispatchers.Default).launch {
            var ultimoLatido = 0.0
            while (vivo) {
                val t = CACurrentMediaTime()
                if (t - ultimoLatido >= 0.5) {
                    BuzonPantallaIos.escribir("latido-app", "$t".encodeToByteArray())
                    ultimoLatido = t
                }
                if (!PantallaCompartidaPc.extensionViva()) {
                    // Se acabó desde el sistema (la barra roja, o el sistema la echó): no es un fallo de PrivChat.
                    paradaPorLaPersona = BuzonPantallaIos.existe("fin")
                    if (vivo) {
                        vivo = false
                        DelanteIos.compartiendo = false
                        runCatching { alCaer() }
                    }
                    break
                }
                BuzonPantallaIos.leer("fotograma")?.let { f ->
                    BuzonPantallaIos.borrar("fotograma")
                    recoger(f, alFotograma)
                }
                if (!BuzonPantallaIos.existe("pide") && !BuzonPantallaIos.existe("fotograma") && runCatching(listo).getOrDefault(false)) {
                    BuzonPantallaIos.escribir("pide", ByteArray(0))
                }
                delay(50)
            }
        }
    }

    private fun recoger(f: ByteArray, alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
        if (f.size < 18 || f.decodeToString(0, 4) != "PCF1") return
        val clave = f[4].toInt() and 1 != 0
        var bits = 0L
        for (i in 0 until 8) bits = bits or ((f[9 + i].toLong() and 0xff) shl (8 * i))
        val captura = Double.fromBits(bits)
        val negro = f[4].toInt() and 2 != 0
        if (!negro && DelanteIos.tapado(captura)) {
            // Capturado con PrivChat delante y la extensión no lo supo a tiempo: no sale. El siguiente, clave.
            Registro.i(TAG, "Fotograma capturado con PrivChat delante: no se manda")
            BuzonPantallaIos.escribir("clave", ByteArray(0))
            return
        }
        runCatching { alFotograma(f.copyOfRange(17, f.size), clave, 0) }
        BuzonPantallaIos.leer("vista")?.let { v -> _vista.value = imagenDeVista(v) }
    }

    private fun imagenDeVista(v: ByteArray): ImageBitmap? {
        if (v.size < 4) return null
        val w = (v[0].toInt() and 0xff) or ((v[1].toInt() and 0xff) shl 8)
        val h = (v[2].toInt() and 0xff) or ((v[3].toInt() and 0xff) shl 8)
        if (w <= 0 || h <= 0 || v.size < 4 + w * h * 4) return null
        return runCatching {
            Image.makeRaster(ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.OPAQUE), v.copyOfRange(4, 4 + w * h * 4), w * 4).toComposeImageBitmap()
        }.getOrNull()
    }

    override fun pedirClave() {
        BuzonPantallaIos.escribir("clave", ByteArray(0))
    }

    override fun parar() {
        vivo = false
        DelanteIos.compartiendo = false
        BuzonPantallaIos.escribir("parar", ByteArray(0))
        BuzonPantallaIos.borrar("pide")
    }
}

/** En el iPhone no hay barra flotante (F-C): la barra roja del sistema ya dice que se comparte. */
@androidx.compose.runtime.Composable
internal actual fun BarraCompartiendoPc(visible: Boolean, contenido: @androidx.compose.runtime.Composable () -> Unit) {}

internal actual fun volverALaLlamadaPc() {}
