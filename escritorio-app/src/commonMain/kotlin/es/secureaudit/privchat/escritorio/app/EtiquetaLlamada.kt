package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints

/**
 * Cómo pintar la etiqueta de un botón de llamada en [anchoPx] para que **no se pierda nada** (O332,
 * docs/diseno-llamadas-grupo-y-directos.md §19).
 *
 * Antes la etiqueta iba con `maxLines = 2` y sin más: lo que no cabía en dos líneas desaparecía sin aviso
 * («Выключить мой микрофон» salía «Выключить мой»). Y una palabra más ancha que el botón se partía por la mitad
 * (O199). Ahora:
 * 1. con la letra de [base], si cada palabra cabe a lo ancho y la etiqueta entera cabe en dos líneas, se queda así;
 * 2. si no, la letra se achica de 5 en 5 % hasta [minimo] y se usa el primer tamaño con el que cumple las dos cosas;
 * 3. si ni a [minimo] cabe en dos líneas, se queda a [minimo] y usa **las líneas que pida**: más alto, pero entero.
 *
 * Devuelve el estilo y el tope de líneas que hay que darle al `Text`.
 */
internal fun ajusteEtiquetaLlamada(
    etiqueta: String,
    base: TextStyle,
    anchoPx: Int,
    medidor: TextMeasurer,
    minimo: Float = ETIQUETA_LLAMADA_MINIMO,
): Pair<TextStyle, Int> {
    // En chino (y japonés) se puede partir entre dos caracteres cualesquiera: cada uno cuenta como una palabra.
    val palabras = etiqueta.split(' ').filter { it.isNotEmpty() }.flatMap { w -> if (w.any(::esCjk)) w.map { it.toString() } else listOf(w) }
    fun escalado(f: Float): TextStyle = if (f >= 1f) base else base.copy(
        fontSize = base.fontSize * f,
        letterSpacing = if (base.letterSpacing.isSp) base.letterSpacing * f else base.letterSpacing,
    )
    fun cabe(estilo: TextStyle): Boolean {
        val palabraMasAncha = palabras.maxOfOrNull { medidor.measure(it, estilo, softWrap = false, maxLines = 1).size.width } ?: 0
        if (palabraMasAncha > anchoPx) return false
        val entera = medidor.measure(etiqueta, estilo, maxLines = 2, constraints = Constraints(maxWidth = anchoPx.coerceAtLeast(1)))
        return !entera.hasVisualOverflow
    }
    var f = 1f
    while (f >= minimo - 0.001f) {
        val estilo = escalado(f)
        if (cabe(estilo)) return estilo to 2
        f -= 0.05f
    }
    return escalado(minimo) to Int.MAX_VALUE
}

/** Un carácter de escritura china o japonesa, o de ancho completo: entre dos de ellos se puede partir la línea. */
internal fun esCjk(c: Char): Boolean = c.code in 0x3000..0x9FFF || c.code in 0xFF00..0xFFEF

/** Lo más que se achica la letra de una etiqueta de llamada: de 12 a 9 en el escritorio y el iPhone. */
internal const val ETIQUETA_LLAMADA_MINIMO = 0.75f
