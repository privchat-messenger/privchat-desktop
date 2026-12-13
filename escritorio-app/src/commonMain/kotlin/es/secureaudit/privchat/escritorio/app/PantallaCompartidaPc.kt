package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.graphics.ImageBitmap
import es.secureaudit.privchat.llamada.FuentePantalla
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Compartir pantalla en una sala (bloque 6, docs/diseno-compartir-pantalla.md): lo de cada plataforma.
 *
 * Emiten **Windows y Linux con X11** (decisiones 5 y 8 del 29-11) y, desde O333 (04-12), el **iPhone** con su
 * extensión de difusión: en macOS, Linux con Wayland y el snap el botón dice «No disponible», apagado y sin motivos.
 * Mirar, miran todas.
 */
interface EmisorPantallaPc {
    /**
     * Empieza a capturar [fuente]; cada fotograma codificado sale por [alFotograma]. Lanza si no se puede. Si después
     * se cae sola (la pantalla deja de dejarse capturar), llama a [alCaer] una vez.
     */
    fun empezar(fuente: FuentePantalla, listo: () -> Boolean, alCaer: () -> Unit, alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit)
    fun pedirClave()
    fun parar()

    /**
     * Lo que se manda, en pequeño y **solo aquí** (prueba final del 30-11: quien comparte no sabía que los demás veían
     * negro): sale de los mismos fotogramas ya reducidos que se codifican, sin capturar otra vez. Null hasta el primero.
     */
    val vista: StateFlow<ImageBitmap?> get() = SIN_VISTA

    /** Por mil de lo compartido que tapan ahora las ventanas de PrivChat (eso llega en negro a los demás). */
    val tapadoPorMil: StateFlow<Int> get() = SIN_TAPAR

    /** Compartiendo una ventana (F-D): true mientras está minimizada o se ha cerrado (no se manda nada; se dice). */
    val pausada: StateFlow<Boolean> get() = SIN_PAUSA

    /**
     * Cuando se ha caído ([empezar] `alCaer`): true si la paró la persona desde el sistema (la barra roja del iPhone, O333).
     * Entonces no es un fallo y la sala no dice «No se ha podido compartir».
     */
    val paradaPorLaPersona: Boolean get() = false
}

private val SIN_PAUSA: StateFlow<Boolean> = MutableStateFlow(false)

/** Una ventana del sistema que se puede compartir (F-D, §3.4): su id, su título y su tamaño. */
class VentanaSistemaPc(val id: Long, val titulo: String, val ancho: Int, val alto: Int, val minimizada: Boolean)

/**
 * Lo que ofrece el selector de «Compartir pantalla» (F-D, §3.4): pantallas y ventanas con miniatura, y la zona. Una
 * interfaz para poder probar el selector sin tocar la pantalla de nadie; en la app, [FuentesDelSistemaPc].
 */
internal interface FuentesCompartirPc {
    fun pantallas(): List<OpcionPantallaPc>
    val ventanasDisponibles: Boolean
    fun ventanas(): List<VentanaSistemaPc>
    fun miniaturaPantalla(p: OpcionPantallaPc, ancho: Int, alto: Int): ImageBitmap?
    fun miniaturaVentana(v: VentanaSistemaPc, ancho: Int, alto: Int): ImageBitmap?
    fun fuenteDePantalla(p: OpcionPantallaPc): FuentePantalla?
    fun fuenteDeVentana(v: VentanaSistemaPc): FuentePantalla?
    fun elegirZona(texto: String, alElegir: (FuentePantalla?) -> Unit)
}

internal object FuentesDelSistemaPc : FuentesCompartirPc {
    override fun pantallas() = PantallaCompartidaPc.pantallas()
    override val ventanasDisponibles: Boolean get() = PantallaCompartidaPc.ventanasDisponibles
    override fun ventanas() = PantallaCompartidaPc.ventanas()
    override fun miniaturaPantalla(p: OpcionPantallaPc, ancho: Int, alto: Int) = PantallaCompartidaPc.miniaturaPantalla(p, ancho, alto)
    override fun miniaturaVentana(v: VentanaSistemaPc, ancho: Int, alto: Int) = PantallaCompartidaPc.miniaturaVentana(v, ancho, alto)
    override fun fuenteDePantalla(p: OpcionPantallaPc) = PantallaCompartidaPc.fuenteDePantalla(p)
    override fun fuenteDeVentana(v: VentanaSistemaPc) = PantallaCompartidaPc.fuenteDeVentana(v)
    override fun elegirZona(texto: String, alElegir: (FuentePantalla?) -> Unit) = PantallaCompartidaPc.elegirZona(texto, alElegir)
}

private val SIN_VISTA: StateFlow<ImageBitmap?> = MutableStateFlow(null)
private val SIN_TAPAR: StateFlow<Int> = MutableStateFlow(0)

/** A partir de cuánto tapado (por mil) se avisa: cuando PrivChat tapa la mayor parte de lo que se comparte. */
internal const val AVISO_TAPADO_POR_MIL = 500

/** Una pantalla (monitor) que se puede compartir entera: su número, de 1 en adelante, y su tamaño. */
class OpcionPantallaPc(val indice: Int, val ancho: Int, val alto: Int)

expect object PantallaCompartidaPc {
    /** Si este aparato puede compartir su pantalla (Windows, y Linux con X11 fuera del snap). */
    val disponible: Boolean

    /** Un emisor nuevo por cada vez que se comparte. Null donde no está [disponible]. */
    val emisor: (() -> EmisorPantallaPc)?

    /** Las pantallas que hay conectadas, para «Toda la pantalla». */
    fun pantallas(): List<OpcionPantallaPc>

    /** «Toda la pantalla» [p]. */
    fun fuenteDePantalla(p: OpcionPantallaPc): FuentePantalla?

    /** «Ventanas» (F-D): si aquí se pueden listar y capturar ventanas sueltas. */
    val ventanasDisponibles: Boolean

    /** Las ventanas que se pueden compartir (sin las de PrivChat), de delante a atrás. */
    fun ventanas(): List<VentanaSistemaPc>

    /** Compartir la ventana [v]: se sigue aunque se mueva o la tape otra; minimizada o cerrada, se pausa. */
    fun fuenteDeVentana(v: VentanaSistemaPc): FuentePantalla?

    /** Las miniaturas del selector (solo en este aparato; nada sale de aquí), como mucho de [ancho]×[alto]. */
    fun miniaturaPantalla(p: OpcionPantallaPc, ancho: Int, alto: Int): ImageBitmap?
    fun miniaturaVentana(v: VentanaSistemaPc, ancho: Int, alto: Int): ImageBitmap?

    /**
     * «Una ventana»: una capa transparente encima de cada pantalla, con [texto] arriba; la persona arrastra un
     * rectángulo sobre la ventana que quiere enseñar. [alElegir] recibe la zona, o null si cancela (Esc, o un
     * rectángulo demasiado pequeño). Se llama en el hilo de la interfaz del sistema, no en el de Compose.
     */
    fun elegirZona(texto: String, alElegir: (FuentePantalla?) -> Unit)

    /** Cierra la capa de elegir zona, si está abierta, sin compartir nada (se ha colgado mientras se elegía). */
    fun cancelarEleccion()

    /**
     * El iPhone (O333): no hay qué elegir; tras el aviso de PrivChat, la hoja del sistema ([abrirSelectorDelSistema]).
     * False en los PC (su diálogo de pantallas y ventanas).
     */
    val selectorDelSistema: Boolean

    /** Abre la hoja del sistema para empezar a compartir; [alEmpezar] cuando la captura ha arrancado de verdad. */
    fun abrirSelectorDelSistema(alEmpezar: (FuentePantalla) -> Unit)
}
