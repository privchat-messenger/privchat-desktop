package es.secureaudit.privchat.escritorio

import java.io.File

/**
 * «Compartir» de Windows hacia PrivChat (docs/diseno-diario-notas.md, J33),
 * en la misma biblioteca nativa que la cámara (`privchat_camara`,
 * `compartir_win.rs`). Solo la copia de la Microsoft Store sale en la hoja de
 * compartir del sistema (el destino se declara en el paquete .msix), así que
 * solo ella pregunta: en las demás no se carga nada.
 */
object CompartirNativo {

    /** Lo que otra app entregó: el título que le puso, el texto o enlace y los ficheros con ruta. */
    class Compartido(val titulo: String?, val texto: String?, val ficheros: List<File>, val sinRuta: Int)

    /** Líneas `clave \t valor` (T, X, S, F), o null si a este proceso no lo lanzó «Compartir». Solo la primera vez. */
    external fun recibir(): String?

    /** Le dice a Windows que ya está atendido: cierra la hoja y vuelve a la app de origen. */
    external fun terminar()

    /** Lo compartido con este proceso, o null (lo normal: la app se abrió como siempre). */
    fun compartido(): Compartido? {
        if (canalDeLaApp() != CanalDeLaApp.MICROSOFT_STORE) return null
        if (!CamaraNativa.cargar()) return null
        val crudo = try {
            recibir()
        } catch (_: UnsatisfiedLinkError) {
            null
        } ?: return null
        return leer(crudo)
    }

    internal fun leer(crudo: String): Compartido {
        var titulo: String? = null
        var texto: String? = null
        var sinRuta = 0
        val ficheros = ArrayList<File>()
        for (linea in crudo.lineSequence()) {
            val valor = linea.substringAfter('\t', "")
            when (linea.substringBefore('\t')) {
                "T" -> titulo = desescapar(valor).trim().takeIf { it.isNotEmpty() }
                "X" -> texto = desescapar(valor).takeIf { it.isNotBlank() }
                "S" -> sinRuta = valor.toIntOrNull() ?: 0
                "F" -> File(valor).takeIf { it.isFile }?.let { ficheros += it } ?: run { if (valor.isNotEmpty()) sinRuta++ }
            }
        }
        return Compartido(titulo, texto, ficheros, sinRuta)
    }

    private fun desescapar(s: String): String {
        val b = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                b.append(if (s[i + 1] == 'n') '\n' else s[i + 1])
                i += 2
            } else {
                b.append(c)
                i++
            }
        }
        return b.toString()
    }

    fun fin() {
        try {
            terminar()
        } catch (_: UnsatisfiedLinkError) {
        }
    }
}
