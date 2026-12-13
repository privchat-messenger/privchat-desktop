package es.secureaudit.privchat.escritorio

import kotlin.concurrent.thread

/**
 * El H.264 del sistema para las videollamadas del escritorio
 * (docs/diseno-videollamadas.md §15.7), en la misma biblioteca nativa que la
 * cámara (`privchat_camara`). El mismo códec que los videomensajes de Android
 * y del iPhone, pero el del sistema, no uno propio:
 *
 * - **Windows**: el codificador y el decodificador de Media Foundation.
 * - **Linux**: el GStreamer de la distribución, cargado al vuelo (x264,
 *   OpenH264, libav o el de la tarjeta por VA-API, el primero que funcione).
 *   Un Linux sin GStreamer o sin H.264 —el snap, por ejemplo, que no lo trae—
 *   sigue llamando solo con voz.
 * - **macOS**: por ahora no hay (0 / null).
 *
 * Puede haber solo una mitad (un decodificador y ningún codificador): entonces
 * se ve al otro y la cámara propia queda apagada, como sin webcam.
 */
object H264Nativo {

    /** Si el sistema da un codificador H.264 (se prueba una vez: crea uno y lo suelta). */
    val puedeCodificar: Boolean by lazy {
        CamaraNativa.cargar() && runCatching {
            val h = codificadorCrear(320, 240, 15, 140_000)
            if (h != 0L) cerrar(h)
            h != 0L
        }.getOrDefault(false)
    }

    /** Si el sistema da un decodificador H.264 (se prueba una vez). */
    val puedeVer: Boolean by lazy {
        CamaraNativa.cargar() && runCatching {
            val h = decodificadorCrear()
            if (h != 0L) cerrar(h)
            h != 0L
        }.getOrDefault(false)
    }

    /** Hay videollamadas si al menos se puede ver al otro. */
    val disponible: Boolean get() = puedeVer

    /**
     * Hace las dos pruebas en segundo plano. En Linux la primera vez GStreamer
     * repasa sus complementos (puede tardar segundos): mejor que ocurra
     * mientras se teclea el PIN que al abrir la sesión.
     */
    fun precalentar() {
        thread(name = "privchat-h264-prueba", isDaemon = true) {
            runCatching { puedeVer; puedeCodificar }
        }
    }

    /** NV12 de [ancho]×[alto] → H.264 Baseline a [fps] y [tasa] bit/s. 0 si no hay. */
    external fun codificadorCrear(ancho: Int, alto: Int, fps: Int, tasa: Int): Long

    /**
     * El codificador de la pantalla compartida (docs/diseno-vista-llamada.md §3.2): en Windows, con el QP acotado entre
     * [qpMin] y [qpMax] (el mínimo frena el clave; el máximo, los bloques). En Linux y macOS, el de siempre.
     */
    external fun codificadorCrearPantalla(ancho: Int, alto: Int, fps: Int, tasa: Int, qpMin: Int, qpMax: Int): Long

    /** Cambia la tasa de [handle] en marcha. False donde no se puede. */
    external fun codificadorTasa(handle: Long, tasa: Int): Boolean

    /** [codificadorCrearPantalla] si la nativa lo tiene (una anterior no), y si no, el de siempre. */
    fun crearPantalla(ancho: Int, alto: Int, fps: Int, tasa: Int, qpMin: Int, qpMax: Int): Long =
        try {
            codificadorCrearPantalla(ancho, alto, fps, tasa, qpMin, qpMax)
        } catch (_: UnsatisfiedLinkError) {
            codificadorCrear(ancho, alto, fps, tasa)
        }

    /** [codificadorTasa], o false si la nativa no lo tiene. */
    fun cambiarTasa(handle: Long, tasa: Int): Boolean =
        try {
            codificadorTasa(handle, tasa)
        } catch (_: UnsatisfiedLinkError) {
            false
        }

    /** `clave(1) | H.264 Annex-B` del fotograma que salga, o null. */
    external fun codificar(handle: Long, nv12: ByteArray, clave: Boolean): ByteArray?

    external fun decodificadorCrear(): Long

    /** `ancho(4) | alto(4) | RGBA`, o null si aún no sale un fotograma. */
    external fun decodificar(handle: Long, datos: ByteArray): ByteArray?

    external fun cerrar(handle: Long)
}
