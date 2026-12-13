package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro
import java.io.File

private const val TAG = "CamaraNativa"

/**
 * La frontera con `privchat_camara` (docs/diseno-camara-escritorio.md §2).
 *
 * Es una **interfaz** y no solo un `object` por la misma razon que en
 * `FronteraArti`: asi las pruebas pueden poner una camara de mentira sin
 * ningun aparato delante, y la unica clase con `external` se queda sin logica
 * que probar.
 *
 * `handle` **no es un puntero**: es un identificador de un contador que solo
 * sube, y la propiedad vive en Rust. Llamar con uno ya cerrado devuelve error,
 * nunca memoria de otro (la regla que salio del fallo de la 2.5.0,
 * docs/diseno-frontera-nativa.md).
 */
interface FronteraCamara {

    /**
     * Las camaras del equipo, como `"indice\tnombre"`. Vacio = no hay.
     *
     * **Anulable a proposito**: la nativa devuelve un puntero nulo si no puede
     * construir el array (sin memoria, o la JVM en un estado raro). Declararlo
     * no nulo hacia que ese caso llegara a Kotlin como una excepcion de tipo en
     * plena composicion, o sea llevandose la ventana.
     */
    fun listar(): Array<String>?

    /** El identificador (> 0) o uno de los codigos de [Camara.Fallo]. */
    fun abrir(indice: Int): Long

    fun ancho(handle: Long): Int

    fun alto(handle: Long): Int

    /**
     * Escribe un cuadro RGB24 en [destino]. Devuelve los bytes escritos, **0
     * si todavia no hay uno nuevo**, o negativo si algo va mal.
     */
    fun cuadro(handle: Long, destino: ByteArray): Int

    fun cerrar(handle: Long)
}

/**
 * La de verdad. Se carga **por ruta absoluta y sin respaldo**, igual que la de
 * arti: dejar que `loadLibrary` busque por `PATH` o por el directorio de
 * trabajo seria dejar que elija otro que codigo entra en este proceso.
 *
 * La carga es **perezosa a proposito** (decision 2 del diseno): quien nunca
 * abre la camara no mete este codigo en su proceso.
 */
object CamaraNativa : FronteraCamara {

    /** El nombre del fichero en esta plataforma. */
    fun nombre(): String = when (Rutas.Sistema.actual()) {
        Rutas.Sistema.WINDOWS -> "privchat_camara.dll"
        Rutas.Sistema.MAC -> "libprivchat_camara.dylib"
        Rutas.Sistema.LINUX -> "libprivchat_camara.so"
    }

    @Volatile
    private var estado: Boolean? = null

    /**
     * Carga la biblioteca la primera vez que hace falta.
     *
     * @return false si no esta o no carga. Entonces no hay webcam y la
     *   pantalla lo dice: hay dos salidas de siempre (pegar el texto, o elegir
     *   una imagen del disco) y ninguna de las dos necesita esto.
     */
    @Synchronized
    fun cargar(): Boolean {
        estado?.let { return it }
        val elegida = Nativo.candidatos(nombre()).firstOrNull(File::isFile)
        if (elegida == null) {
            Registro.i(TAG, "No hay ${nombre()} para ${Nativo.plataforma()}: sin webcam")
            estado = false
            return false
        }
        val ok = runCatching { System.load(elegida.canonicalFile.absolutePath) }
            .onFailure { Registro.w(TAG, "No se pudo cargar ${elegida.absolutePath}", it) }
            .isSuccess
        estado = ok
        return ok
    }

    external override fun listar(): Array<String>?

    external override fun abrir(indice: Int): Long

    external override fun ancho(handle: Long): Int

    external override fun alto(handle: Long): Int

    external override fun cuadro(handle: Long, destino: ByteArray): Int

    external override fun cerrar(handle: Long)
}
