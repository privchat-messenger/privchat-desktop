package es.secureaudit.privchat.escritorio.app

import kotlin.math.abs
import kotlin.math.round

/*
 * Sacar algo de PrivChat a otra app, siempre por un gesto explícito de la
 * persona (docs/diseno-apariencia.md §12: O69, O73, O82). Es la única salida
 * que deja una copia en claro fuera del cofre, así que:
 *
 * - la copia va a un temporal PROPIO de la app (nunca Descargas ni
 *   Documentos), en una subcarpeta por gesto, y se borra en cuanto se puede:
 *   en el iPhone al cerrarse la hoja de compartir; en el PC, que no sabe
 *   cuándo ha terminado el otro programa, al salir de la app y en la limpieza
 *   de lo que pase de una hora ([limpiarTemporalesFuera]);
 * - «Abrir en otra app» de un lugar no escribe nada: es un enlace que el
 *   sistema entrega a la app de mapas, y antes va el aviso de Android (esa
 *   app no es PrivChat ni va por Tor).
 *
 * Se pueden llamar desde cualquier hilo: lo que exige el hilo principal
 * (UIKit) lo lleva allí cada plataforma. En el PC escriben y lanzan procesos
 * en el hilo que llama: mejor desde `Dispatchers.IO`.
 */

/**
 * Abre [bytes] con la app que el sistema tenga para ese tipo de fichero.
 * PC: temporal propio + `Desktop.open` (`xdg-open` en Linux). iPhone: la hoja
 * del sistema (`UIActivityViewController`), que es el «abrir con» de iOS.
 *
 * @return false si no se pudo escribir el temporal o no hay quien lo abra.
 */
expect fun abrirFuera(bytes: ByteArray, nombre: String): Boolean

/**
 * Comparte [bytes] como fichero. iPhone: la hoja de compartir del sistema.
 * PC: no hay hoja de compartir, así que es «Guardar como…» (el diálogo de
 * ficheros de siempre): la persona elige dónde y no queda ningún temporal.
 *
 * @return false si se canceló o no se pudo escribir.
 */
expect fun compartirFichero(bytes: ByteArray, nombre: String): Boolean

/**
 * «Abrir con otra app de mapas» (O82). PC: `geo:` si el sistema tiene quien
 * lo abra; si no, `bingmaps:` en Windows y Apple Maps en macOS; en Linux solo
 * `xdg-open geo:` con un manejador registrado. iPhone: Apple Maps.
 *
 * @return false si no hay ninguna app que lo abra (sin lanzar el diálogo de
 *   «busca una app en la Tienda»): quien llama ofrece entonces el enlace de OSM.
 */
expect fun abrirLugarFuera(lat: Double, lon: Double, nombre: String?): Boolean

/**
 * Borra lo que quede de [abrirFuera] de otras veces. Cada [abrirFuera] ya
 * barre lo viejo (PC: más de una hora; iPhone: más de diez minutos); esta es
 * para llamarla UNA vez AL ARRANCAR (en el iPhone lo borra todo, también una
 * hoja de compartir abierta si se llamara a mitad de sesión).
 */
expect fun limpiarTemporalesFuera()

/** Lo que dura un temporal de «Abrir fuera» en el PC antes de la limpieza. */
internal const val VIDA_TEMPORAL_FUERA_MS = 60L * 60 * 1000

/**
 * Un nombre de fichero que vale en los tres sistemas: sin rutas, sin
 * caracteres prohibidos en Windows ni de control, sin puntos ni espacios al
 * final, y no más largo de lo razonable (conservando la extensión).
 */
internal fun nombreFueraSeguro(nombre: String): String {
    var limpio = nombre.substringAfterLast('/').substringAfterLast('\\')
        .map { c -> if (c < ' ' || c == '\u007f' || c in "<>:\"|?*") '_' else c }
        .joinToString("")
        .trim()
        .trimEnd('.', ' ')
    if (limpio.length > 120) {
        val ext = limpio.substringAfterLast('.', "").take(10)
        limpio = if (ext.isEmpty()) limpio.take(120) else limpio.take(120 - ext.length - 1) + "." + ext
    }
    return if (limpio.isEmpty() || limpio == "." || limpio == "..") "adjunto" else limpio
}

/** Grados con seis decimales como mucho y sin notación científica (`1.0E-5` rompería el enlace). */
internal fun coordenadaFuera(x: Double, tope: Double): String {
    if (x.isNaN() || x.isInfinite()) return "0"
    val v = x.coerceIn(-tope, tope)
    val n = round(abs(v) * 1_000_000.0).toLong()
    val decimales = (n % 1_000_000).toString().padStart(6, '0').trimEnd('0')
    return (if (v < 0 && n != 0L) "-" else "") + (n / 1_000_000) + (if (decimales.isEmpty()) "" else ".$decimales")
}

/** Codificación de URL estricta (UTF-8): solo letras, cifras, `-` y `.` van tal cual. */
internal fun codificarParaUrl(texto: String): String = buildString {
    for (b in texto.encodeToByteArray()) {
        val c = (b.toInt() and 0xFF)
        val ch = c.toChar()
        if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '.') {
            append(ch)
        } else {
            append('%')
            append("0123456789ABCDEF"[c shr 4])
            append("0123456789ABCDEF"[c and 0xF])
        }
    }
}
