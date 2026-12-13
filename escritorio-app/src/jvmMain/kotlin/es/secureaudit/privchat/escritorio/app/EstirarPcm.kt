package es.secureaudit.privchat.escritorio.app

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Cambiar la velocidad de una nota de voz SIN cambiar el tono (O72 de
 * docs/diseno-apariencia.md): el `Clip` de javax.sound no tiene velocidad y
 * `FloatControl.Type.SAMPLE_RATE` la sube a costa de la voz de pito. Aqui se
 * estira el PCM en el tiempo con **WSOLA** (Verhelst y Roelands, 1993):
 *
 * - Se trocea la entrada en ventanas de 30 ms (Hann) que se solapan a la mitad
 *   en la salida; en la entrada se avanza `velocidad` veces mas deprisa.
 * - Cada ventana no se toma justo en su sitio nominal sino en el desplazamiento
 *   (±10 ms, mas de un periodo de la voz mas grave) que mejor continua la forma
 *   de onda de la anterior: correlacion cruzada primero sobre la señal reducida
 *   a ~8 kHz y luego afinada muestra a muestra. Asi los periodos encajan y el
 *   tono se conserva; solo se quitan (o repiten) periodos enteros.
 * - La Hann periodica al 50 % suma 1: la amplitud no cambia. La primera media
 *   ventana y la ultima van sin atenuar, para no comerse el principio ni el
 *   final de la nota.
 *
 * Kotlin puro, en flujo (solo media ventana de cola en coma flotante), sin
 * nada nativo. La busqueda se hace sobre la mezcla de los canales y el mismo
 * desplazamiento se aplica a todos.
 */
internal object EstirarPcm {

    /** Longitud de la ventana: 30 ms. */
    private const val VENTANA_S = 0.030

    /** Margen de busqueda a cada lado: 10 ms (cubre periodos de hasta 50 Hz). */
    private const val BUSQUEDA_S = 0.010

    /** Tasa aproximada a la que se reduce la señal para la busqueda gruesa. */
    private const val TASA_BUSQUEDA = 8_000

    /**
     * [pcm] (16 bits, [canales] entrelazados, a [tasa] Hz) a [velocidad]
     * (0,25..4): la salida dura `original / velocidad` y suena al mismo tono.
     * A 1x devuelve una copia.
     */
    fun estirar(pcm: ShortArray, canales: Int, tasa: Int, velocidad: Float): ShortArray {
        require(canales >= 1) { "canales" }
        require(tasa > 0) { "tasa" }
        val v = velocidad.toDouble().coerceIn(0.25, 4.0)
        val tramas = pcm.size / canales
        val tramasSalida = (tramas / v).roundToInt()
        if (kotlin.math.abs(v - 1.0) < 1e-3 || tramas == 0) return pcm.copyOf(tramas * canales)

        val hs = (tasa * VENTANA_S / 2).roundToInt().coerceAtLeast(16)
        val n = 2 * hs
        if (tramas < 2 * n) {
            // Demasiado corto para ventanas (menos de 60 ms): se recorta sin mas.
            return ShortArray(tramasSalida * canales) { if (it < pcm.size) pcm[it] else 0 }
        }
        val ha = hs * v
        val delta = (tasa * BUSQUEDA_S).roundToInt()
        val dec = (tasa / TASA_BUSQUEDA).coerceAtLeast(1)

        // La mezcla de canales en coma flotante, para correlar.
        fun mono(i: Int): Float {
            if (canales == 1) return pcm[i].toFloat()
            var s = 0f
            val base = i * canales
            for (c in 0 until canales) s += pcm[base + c]
            return s / canales
        }

        // La mezcla reducida (media de `dec` muestras) para la busqueda gruesa.
        val largoRed = tramas / dec
        val red = FloatArray(largoRed) { j ->
            var s = 0f
            val desde = j * dec
            for (k in 0 until dec) s += mono(desde + k)
            s / dec
        }
        val hsRed = (hs / dec).coerceAtLeast(1)
        val deltaRed = (delta / dec).coerceAtLeast(1)

        // Hann periodica: w[i] + w[i + hs] = 1.
        val ventana = FloatArray(n) { i -> (0.5 - 0.5 * cos(2.0 * PI * i / n)).toFloat() }

        val salida = ShortArray(tramasSalida * canales)
        val cola = FloatArray(hs * canales)
        var escrito = 0 // tramas ya escritas en la salida
        val ultimaPos = tramas - n
        var anterior = 0
        var k = 0

        fun escribir(valor: Float, trama: Int, canal: Int) {
            if (trama >= tramasSalida) return
            val r = valor.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            salida[trama * canales + canal] = r.toShort()
        }

        while (true) {
            val nominal = (k * ha).roundToInt()
            if (nominal > ultimaPos) break
            val pos = if (k == 0) {
                0
            } else {
                // Lo que seguiria de forma natural a la ventana anterior.
                val objetivo = anterior + hs
                // Gruesa, sobre la señal reducida.
                val objetivoRed = objetivo / dec
                val nominalRed = nominal / dec
                var mejorRed = nominalRed
                var mejorValor = Float.NEGATIVE_INFINITY
                if (objetivoRed + hsRed <= largoRed) {
                    for (d in -deltaRed..deltaRed) {
                        val p = nominalRed + d
                        if (p < 0 || p * dec > ultimaPos || p + hsRed > largoRed) continue
                        var s = 0f
                        for (i in 0 until hsRed) s += red[p + i] * red[objetivoRed + i]
                        if (s > mejorValor) {
                            mejorValor = s
                            mejorRed = p
                        }
                    }
                }
                // Fina, muestra a muestra alrededor de la gruesa.
                val gruesa = (mejorRed * dec).coerceIn(0, ultimaPos)
                var mejor = gruesa
                if (dec > 1 && objetivo + hs <= tramas) {
                    var mejorFino = Float.NEGATIVE_INFINITY
                    for (d in -(dec - 1)..(dec - 1)) {
                        val p = gruesa + d
                        if (p < 0 || p > ultimaPos) continue
                        var s = 0f
                        for (i in 0 until hs) s += mono(p + i) * mono(objetivo + i)
                        if (s > mejorFino) {
                            mejorFino = s
                            mejor = p
                        }
                    }
                }
                mejor
            }
            val ultima = ((k + 1) * ha).roundToInt() > ultimaPos
            val inicioSalida = k * hs
            // Primera mitad: se suma a la cola de la ventana anterior y se escribe.
            for (i in 0 until hs) {
                val w = if (k == 0) 1f else ventana[i]
                for (c in 0 until canales) {
                    val x = pcm[(pos + i) * canales + c] * w
                    escribir(cola[i * canales + c] + x, inicioSalida + i, c)
                }
            }
            escrito = inicioSalida + hs
            // Segunda mitad: queda en la cola para la siguiente (la ultima, sin atenuar).
            for (i in 0 until hs) {
                val w = if (ultima) 1f else ventana[hs + i]
                for (c in 0 until canales) cola[i * canales + c] = pcm[(pos + hs + i) * canales + c] * w
            }
            anterior = pos
            k++
            if (ultima) break
        }
        // La cola de la ultima ventana y, si aun falta, lo que sigue en la entrada tal cual.
        for (i in 0 until hs) for (c in 0 until canales) escribir(cola[i * canales + c], escrito + i, c)
        escrito += hs
        var origen = anterior + n
        while (escrito < tramasSalida && origen < tramas) {
            for (c in 0 until canales) salida[escrito * canales + c] = pcm[origen * canales + c]
            escrito++
            origen++
        }
        return salida
    }
}
