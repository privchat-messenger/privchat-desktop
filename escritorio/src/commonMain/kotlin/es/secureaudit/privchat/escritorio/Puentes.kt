package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.storage.SecureDelete
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.p2pmsg.transport.PuentesTexto

private const val TAG = "Puentes"

/**
 * Los puentes de Tor del escritorio, sobre `PuentesTexto` del nucleo (la misma
 * regla de lineas que la app). Lo que guarda y lee la base es comun; el
 * binario de transportes conectables y los puentes incorporados los pone
 * cada plataforma ([binarioTransportesPlataforma], [incorporadosPlataforma]):
 * en iOS no hay ni lo uno ni lo otro, y la pantalla lo dice.
 */
object Puentes {
    const val CLAVE = PuentesTexto.CLAVE

    val SOPORTADOS: Set<String> get() = PuentesTexto.SOPORTADOS

    fun normaliza(texto: String): String = PuentesTexto.normaliza(texto)

    fun clasifica(lineas: String): PuentesTexto.Clasificacion = PuentesTexto.clasifica(lineas)

    fun modoDe(guardado: String, incorporados: String): PuentesTexto.Modo =
        PuentesTexto.modoDe(guardado, incorporados)

    /** Los puentes que vienen dentro del paquete, ya normalizados. */
    fun incorporados(): String = incorporadosPlataforma()

    /**
     * Apunte de «al aplicar puentes, tirar guardianes y cache de directorio»:
     * se pone al guardar y se consume en el siguiente arranque de Tor.
     */
    const val AJUSTE_LIMPIAR = "limpiar_estado_arti_v1"

    fun leer(storage: SecureStorage): String =
        PuentesTexto.normaliza(storage.getSetting(CLAVE).orEmpty())

    fun guardar(storage: SecureStorage, lineas: String) {
        storage.setSetting(CLAVE, PuentesTexto.normaliza(lineas))
        storage.setSetting(AJUSTE_LIMPIAR, "1")
    }

    /** La ruta absoluta de lyrebird, o vacio si no hay transportes conectables. */
    fun binarioTransportes(): String = binarioTransportesPlataforma()

    /**
     * Si se guardaron puentes nuevos, tira lo que arti recuerda de la red
     * anterior (guardianes y cache de directorio) para que arranque limpio
     * por los puentes y no por el camino de antes.
     */
    fun limpiarSiSePidio(dir: Fichero, storage: SecureStorage) {
        val pedido = runCatching { storage.getSetting(AJUSTE_LIMPIAR) == "1" }.getOrElse {
            Registro.w(TAG, "No se pudo leer el apunte de limpieza", it)
            false
        }
        if (!pedido) return
        Registro.i(TAG, "Aplicar puentes: se tiran guardianes y cache de directorio")
        SecureDelete.wipe(Fichero(Fichero(dir, "tor_state"), "state/guards.json"))
        val cache = Fichero(dir, "tor_cache")
        for (sufijo in listOf("", "-wal", "-shm", "-journal")) {
            Fichero(cache, "dir.sqlite3$sufijo").delete()
        }
        runCatching { storage.setSetting(AJUSTE_LIMPIAR, "0") }
            .onFailure { Registro.w(TAG, "No se pudo consumir el apunte de limpieza", it) }
    }
}
