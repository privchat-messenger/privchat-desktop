package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro
import java.awt.image.BufferedImage

private const val TAG = "Camara"

/**
 * Una webcam abierta (docs/diseno-camara-escritorio.md).
 *
 * Se abre **solo con un gesto explicito** y se cierra al salir de la pantalla:
 * que el piloto de la camara se encienda solo seria, con razon, motivo para
 * desinstalar (decision 9).
 *
 * No es reutilizable: cerrada, se abre otra.
 */
class Camara private constructor(
    private val handle: Long,
    val ancho: Int,
    val alto: Int,
    private val frontera: FronteraCamara,
) : AutoCloseable {

    /**
     * El destino de los cuadros, **uno solo para toda la vida de la camara**.
     * Por eso [Cuadro.rgb] no se puede guardar: el siguiente cuadro lo pisa.
     */
    private val bytes = ByteArray(ancho * alto * 3)
    private val cuadro = Cuadro(bytes, ancho, alto)

    /** Se fue sola: la desenchufaron, o dejo de entregar. */
    @Volatile
    private var muerta = false

    /** La cerramos nosotros. Son dos cosas distintas: una camara que se va
     * **sigue teniendo el identificador cogido** y hay que soltarlo igual. */
    @Volatile
    private var cerrada = false

    /**
     * El ultimo cuadro, o `null` si todavia no hay uno nuevo o la camara se
     * fue. **El objeto devuelto vale hasta la siguiente llamada**: si hace
     * falta conservarlo, [Cuadro.aImagen] hace una copia.
     */
    fun siguiente(): Cuadro? {
        if (muerta || cerrada) return null
        val n = frontera.cuadro(handle, bytes)
        return when {
            n == bytes.size -> cuadro
            // 0 = la camara aun no ha entregado uno nuevo. Es lo normal
            // cuando se pinta mas rapido de lo que captura.
            n == 0 -> null
            else -> {
                Registro.w(TAG, "La camara dejo de dar cuadros ($n)")
                muerta = true
                null
            }
        }
    }

    /** Cerrar dos veces no hace nada la segunda. */
    override fun close() {
        if (cerrada) return
        cerrada = true
        runCatching { frontera.cerrar(handle) }
            .onFailure { Registro.w(TAG, "La camara no cerro limpia", it) }
    }

    /** Por que no se pudo abrir, para que la pantalla diga cual de las cuatro. */
    enum class Fallo {
        /** No hay ninguna camara con ese indice. */
        SIN_CAMARA,

        /** La hay, pero no se abre: permiso denegado, o la tiene otro programa. */
        NO_SE_ABRE,

        /** Se abrio y no arranca el flujo de video. */
        SIN_FLUJO,

        /** No esta la biblioteca nativa: este paquete se construyo sin ella. */
        SIN_NATIVA,
    }

    /** Una camara del equipo, tal como la nombra el sistema. */
    data class Dispositivo(val indice: Int, val nombre: String)

    companion object {

        /**
         * Las camaras del equipo. Lista vacia = este PC no tiene webcam, que
         * **no es un error**: la webcam es un atajo, no un requisito.
         */
        fun disponibles(frontera: FronteraCamara? = null): List<Dispositivo> {
            val f = frontera ?: real() ?: return emptyList()
            return runCatching { f.listar() }
                .onFailure { Registro.w(TAG, "No se pudieron listar las camaras", it) }
                .getOrNull()
                .orEmpty()
                .mapNotNull { linea ->
                    val partes = linea.split('\t', limit = 2)
                    val indice = partes.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                    Dispositivo(indice, partes.getOrNull(1).orEmpty().ifBlank { "#$indice" })
                }
        }

        /** Abre, o dice por que no. */
        fun abrir(indice: Int, frontera: FronteraCamara? = null): Result<Camara> {
            val f = frontera ?: real() ?: return Result.failure(NoHayCamara(Fallo.SIN_NATIVA))
            val handle = runCatching { f.abrir(indice) }.getOrElse {
                Registro.w(TAG, "La camara $indice no abrio", it)
                return Result.failure(NoHayCamara(Fallo.NO_SE_ABRE))
            }
            if (handle <= 0L) {
                return Result.failure(
                    NoHayCamara(
                        when (handle.toInt()) {
                            -1 -> Fallo.SIN_CAMARA
                            -3 -> Fallo.SIN_FLUJO
                            else -> Fallo.NO_SE_ABRE
                        },
                    ),
                )
            }
            val ancho = f.ancho(handle)
            val alto = f.alto(handle)
            if (ancho <= 0 || alto <= 0) {
                runCatching { f.cerrar(handle) }
                return Result.failure(NoHayCamara(Fallo.SIN_FLUJO))
            }
            Registro.i(TAG, "Camara $indice abierta a ${ancho}x$alto")
            return Result.success(Camara(handle, ancho, alto, f))
        }

        /** La nativa, cargada la primera vez que alguien la pide. */
        private fun real(): FronteraCamara? = if (CamaraNativa.cargar()) CamaraNativa else null
    }
}

/** El fallo de [Camara.abrir], con el motivo dentro para poder traducirlo. */
class NoHayCamara(val fallo: Camara.Fallo) : Exception(fallo.name)

/**
 * Un cuadro en RGB24. **Vale hasta el siguiente**: [rgb] es el mismo array
 * reutilizado, y quedarse con el seria quedarse con lo que la camara escriba
 * despues.
 */
class Cuadro(val rgb: ByteArray, val ancho: Int, val alto: Int) {

    /**
     * La luminancia, que es lo unico que mira un lector de QR. Se calcula con
     * los pesos de siempre (Rec. 601) en enteros: en un cuadro de 1280x720
     * son 921 600 pixeles treinta veces por segundo, y ahi los flotantes se
     * notan.
     *
     * @param destino se reutiliza si viene con el tamano justo.
     */
    fun luminancia(destino: ByteArray = ByteArray(ancho * alto)): ByteArray {
        val salida = if (destino.size == ancho * alto) destino else ByteArray(ancho * alto)
        var i = 0
        var j = 0
        while (j < salida.size) {
            val r = rgb[i].toInt() and 0xFF
            val g = rgb[i + 1].toInt() and 0xFF
            val b = rgb[i + 2].toInt() and 0xFF
            salida[j] = ((r * 77 + g * 150 + b * 29) shr 8).toByte()
            i += 3
            j++
        }
        return salida
    }

    /**
     * Los pixeles en ARGB empaquetado, que es lo que quiere tanto
     * `BufferedImage` como Compose para pintar.
     *
     * @param destino se reutiliza si viene con el tamano justo. En un visor a
     *   1280x720 esto son 3,7 MB por cuadro: reservarlos cada vez se nota.
     */
    fun aArgb(destino: IntArray = IntArray(ancho * alto)): IntArray {
        val salida = if (destino.size == ancho * alto) destino else IntArray(ancho * alto)
        var i = 0
        var j = 0
        while (j < salida.size) {
            salida[j] = (0xFF shl 24) or
                ((rgb[i].toInt() and 0xFF) shl 16) or
                ((rgb[i + 1].toInt() and 0xFF) shl 8) or
                (rgb[i + 2].toInt() and 0xFF)
            i += 3
            j++
        }
        return salida
    }

    /**
     * Una copia propia, que si se puede guardar: para enviarla o pintarla.
     *
     * `setRGB` en bloque y no pixel a pixel: con 921 600 llamadas por cuadro,
     * lo segundo no da ni para un visor.
     */
    fun aImagen(): BufferedImage {
        val img = BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB)
        img.setRGB(0, 0, ancho, alto, aArgb(), 0, ancho)
        return img
    }
}
