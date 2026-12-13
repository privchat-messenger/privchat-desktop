package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.transport.PuentesTexto
import java.io.File

private const val TAG = "Puentes"

/*
 * La parte de los puentes que es de un PC: el binario de lyrebird al lado de
 * las nativas y los puentes incorporados como recurso del jar.
 */

/** El nombre del binario de transportes conectables en este sistema. */
fun Puentes.nombreLyrebird(): String = if (Rutas.esWindows()) "lyrebird.exe" else "lyrebird"

actual fun incorporadosPlataforma(): String =
    runCatching {
        Puentes::class.java.getResourceAsStream("/puentes_incorporados.txt")
            ?.bufferedReader()
            ?.use { PuentesTexto.incorporadosDe(it.readText()) }
            .orEmpty()
    }.getOrElse {
        Registro.w(TAG, "no se pudieron leer los puentes incorporados", it)
        ""
    }

/**
 * Busca lyrebird donde viven las nativas: junto a la app empaquetada, donde
 * diga `-Dprivchat.nativo`, o en `nativo/<plataforma>/` del arbol.
 */
actual fun binarioTransportesPlataforma(): String {
    val nombre = Puentes.nombreLyrebird()
    val candidatos = listOfNotNull(
        System.getProperty("compose.application.resources.dir")?.let { File(it, nombre) },
        System.getProperty(Nativo.PROPIEDAD)?.let { File(it, nombre) },
        File("nativo/${Nativo.plataforma()}/$nombre"),
        File("../nativo/${Nativo.plataforma()}/$nombre"),
    )
    val binario = candidatos.firstOrNull { it.isFile } ?: return ""
    return Puentes.rutaSiEjecutable(binario)
}

/**
 * La ruta canonica de [binario] si se puede ejecutar (intentando darle el
 * permiso si no lo tiene: fallo 76), o vacio si no.
 */
internal fun Puentes.rutaSiEjecutable(binario: File): String {
    if (!binario.canExecute()) runCatching { binario.setExecutable(true) }
    if (!binario.canExecute()) {
        Registro.w(TAG, "lyrebird esta en ${binario.path} pero no se puede ejecutar: sin obfs4")
        return ""
    }
    return binario.canonicalFile.absolutePath
}
