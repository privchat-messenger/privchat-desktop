package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import es.secureaudit.privchat.chat.MessageUi

/**
 * La búsqueda dentro del chat (§18.5 de docs/diseno-apariencia.md, O106,
 * 15-11): sin distinguir mayúsculas ni tildes («holi» encuentra «Holí»), en
 * el texto, el pie de foto y el nombre del archivo. Con tabla propia y no
 * con `java.text.Normalizer`, que en el iPhone no existe: el mismo código en
 * los dos sitios. Solo local, como siempre: nada sale del equipo.
 */

/** Un texto ya normalizado y, para cada carácter suyo, de qué posición del original viene. */
internal class TextoNormalizado(val texto: String, val origen: IntArray)

/** Las letras con tilde, diéresis, cedilla o virgulilla y su letra base (en minúscula). */
private val SIN_TILDE: Map<Char, Char> = buildMap {
    fun pon(base: Char, conMarca: String) { for (c in conMarca) put(c, base) }
    pon('a', "àáâãäåāăąǎȁȃạảấầẩẫậắằẳẵặ")
    pon('c', "çćĉċč")
    pon('d', "ďđ")
    pon('e', "èéêëēĕėęěȅȇẹẻẽếềểễệ")
    pon('g', "ĝğġģ")
    pon('h', "ĥħ")
    pon('i', "ìíîïĩīĭįıǐȉȋịỉ")
    pon('j', "ĵ")
    pon('k', "ķ")
    pon('l', "ĺļľŀł")
    pon('n', "ñńņňŉ")
    pon('o', "òóôõöøōŏőǒȍȏọỏốồổỗộớờởỡợơ")
    pon('r', "ŕŗř")
    pon('s', "śŝşšș")
    pon('t', "ţťŧț")
    pon('u', "ùúûüũūŭůűųǔȕȗụủứừửữựư")
    pon('w', "ŵ")
    pon('y', "ýÿŷỳỵỷỹ")
    pon('z', "źżž")
    // Ruso: «ё» se escribe a menudo «е», y «й» es «и» con breve.
    put('ё', 'е'); put('й', 'и')
}

/** Las marcas que se escriben aparte (tilde suelta tras la letra): no cuentan. */
private fun esMarcaSuelta(c: Char): Boolean = c.code in 0x0300..0x036F

/** [s] sin mayúsculas ni tildes, con el mapa de posiciones al original. */
internal fun normalizarConMapa(s: String): TextoNormalizado {
    val sb = StringBuilder(s.length)
    val origen = IntArray(s.length)
    var n = 0
    for ((i, c) in s.withIndex()) {
        if (esMarcaSuelta(c)) continue
        val minuscula = c.lowercaseChar()
        sb.append(SIN_TILDE[minuscula] ?: minuscula)
        origen[n++] = i
    }
    return TextoNormalizado(sb.toString(), origen.copyOf(n))
}

/** [s] sin mayúsculas ni tildes. */
internal fun normalizarBusqueda(s: String): String = normalizarConMapa(s).texto

/** Dónde aparece [consultaNormalizada] en [original], en posiciones del original (todas, sin solaparse). */
internal fun rangosCoincidencia(original: String, consultaNormalizada: String): List<IntRange> {
    if (consultaNormalizada.isEmpty()) return emptyList()
    val n = normalizarConMapa(original)
    val rangos = ArrayList<IntRange>()
    var desde = 0
    while (true) {
        val i = n.texto.indexOf(consultaNormalizada, desde)
        if (i < 0) break
        val fin = i + consultaNormalizada.length - 1
        var finOriginal = n.origen[fin]
        // Las marcas sueltas que siguen a la última letra van con ella.
        while (finOriginal + 1 < original.length && esMarcaSuelta(original[finOriginal + 1])) finOriginal++
        rangos += n.origen[i]..finOriginal
        desde = i + consultaNormalizada.length
    }
    return rangos
}

/** Si un mensaje casa con la búsqueda: su texto, el pie de su foto o el nombre de su archivo. */
internal fun coincideBusqueda(m: MessageUi, consultaNormalizada: String, voz: String? = null): Boolean {
    if (consultaNormalizada.isEmpty() || m.borradoRemoto) return false
    if (normalizarBusqueda(m.body).contains(consultaNormalizada)) return true
    // Mis notas: lo transcrito de una nota de voz también se busca (docs/diseno-diario-notas.md §8.1).
    if (voz != null && normalizarBusqueda(voz).contains(consultaNormalizada)) return true
    val a = m.attachment ?: return false
    return normalizarBusqueda(a.pie).contains(consultaNormalizada) ||
        (!a.unaVez && normalizarBusqueda(a.name).contains(consultaNormalizada))
}

/** El resaltado de una coincidencia: amarillo suave en todas, fuerte en la actual (como WhatsApp). */
internal val RESALTE_SUAVE = SpanStyle(background = Color(0x66FFD54F))
internal val RESALTE_FUERTE = SpanStyle(background = Color(0xFFFFC107), color = Color.Black)

/** [texto] con sus coincidencias resaltadas (conserva enlaces y menciones). */
internal fun resaltarCoincidencias(texto: AnnotatedString, consultaNormalizada: String, fuerte: Boolean): AnnotatedString {
    val rangos = rangosCoincidencia(texto.text, consultaNormalizada)
    if (rangos.isEmpty()) return texto
    return buildAnnotatedString {
        append(texto)
        for (r in rangos) addStyle(if (fuerte) RESALTE_FUERTE else RESALTE_SUAVE, r.first, r.last + 1)
    }
}

/** Días desde el 1-1-1970 de una fecha civil (algoritmo de Howard Hinnant): sin zona, sin java.time. */
internal fun diasDesdeEpoca(anio: Int, mes: Int, dia: Int): Long {
    val y = if (mes <= 2) anio - 1 else anio
    val era = (if (y >= 0) y else y - 399) / 400
    val yoe = y - era * 400
    val mp = (mes + 9) % 12
    val doy = (153 * mp + 2) / 5 + dia - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146097L + doe - 719468
}

/** La fecha civil de un día contado desde el 1-1-1970 (lo contrario de [diasDesdeEpoca]). */
internal fun fechaDeDias(dias: Long): DiaLocal {
    val z = dias + 719468
    val era = (if (z >= 0) z else z - 146096) / 146097
    val doe = z - era * 146097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
    val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
    val y = (yoe + era * 400).toInt() + if (m <= 2) 1 else 0
    return DiaLocal(y, m, d)
}

/** El primer mensaje de [dia] o, si ese día no hay, el siguiente que haya; null si no hay ninguno después. */
internal fun primeroDesdeElDia(mensajes: List<MessageUi>, dia: DiaLocal): Int? {
    val buscado = diasDesdeEpoca(dia.anio, dia.mes, dia.dia)
    return mensajes.indexOfFirst { val d = diaDe(it.createdAt); diasDesdeEpoca(d.anio, d.mes, d.dia) >= buscado }.takeIf { it >= 0 }
}
