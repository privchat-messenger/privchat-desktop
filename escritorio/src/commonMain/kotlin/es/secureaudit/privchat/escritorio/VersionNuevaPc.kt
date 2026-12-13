package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro as Log
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.p2pmsg.transport.TorTransport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * «Avisarme de versiones nuevas» en las descargas directas del PC (O2 de
 * docs/diseno-apariencia.md), como `VersionNueva` de Android para el APK de la
 * web: quien instala el .msi, el .deb, la AppImage o el .zip de Mac no se
 * entera de las versiones nuevas (las tiendas sí avisan a los suyos). Esto lee,
 * **por Tor** y como mucho **una vez al día**, el mismo
 * `https://privchat.wiki/descargas/version.json` que lee Android (lo genera
 * `web/generador/artefactos.py`, con la versión de cada paquete del escritorio
 * en `escritorio`), y si la del paquete de esta copia es mayor, la lista de
 * chats lo dice. **Solo avisa**: descargar e instalar sigue en manos de la
 * persona.
 *
 * Lo que ve el servidor: un GET desde un nodo de salida de Tor por un fichero
 * estático, sin User-Agent, sin cookies, sin ningún identificador.
 *
 * En una tienda (Microsoft Store, snap, Mac App Store, App Store) ni se
 * comprueba ni se enseña el interruptor: la actualiza la tienda.
 */
object VersionNuevaPc {
    private const val TAG = "VersionNueva"
    const val HOST = "privchat.wiki"
    const val RUTA = "/descargas/version.json"
    private const val UN_DIA_MS = 24L * 60 * 60 * 1000

    private const val CLAVE_AVISAR = "escritorio_version_avisar"
    private const val CLAVE_COMPROBADA = "escritorio_version_comprobada"
    private const val CLAVE_NUEVA = "escritorio_version_nueva"
    private const val CLAVE_OCULTADA = "escritorio_version_ocultada"

    private val _aviso = MutableStateFlow<String?>(null)

    /** La versión nueva que hay que enseñar en la lista, o null. */
    val aviso: StateFlow<String?> = _aviso

    /** La clave del paquete de esta copia en `version.json`, o null si la actualiza una tienda. */
    fun paqueteDe(canal: CanalDeLaApp): String? = when (canal) {
        CanalDeLaApp.MSI -> "msi"
        CanalDeLaApp.DEB -> "deb"
        CanalDeLaApp.APPIMAGE -> "appimage"
        CanalDeLaApp.MAC_DIRECTA -> "mac"
        else -> null
    }

    /** true si esta copia es una descarga directa de la web: solo entonces existe el ajuste. */
    fun disponible(canal: CanalDeLaApp = canalDeLaApp()): Boolean = paqueteDe(canal) != null

    /** Por defecto sí, como en Android: quien acaba de instalar es justo quien más tarde se enteraría. */
    fun avisar(storage: SecureStorage): Boolean = runCatching { storage.getSetting(CLAVE_AVISAR) }.getOrNull() != "0"

    fun setAvisar(storage: SecureStorage, avisar: Boolean, actual: String = versionDeLaApp()) {
        runCatching { storage.setSetting(CLAVE_AVISAR, if (avisar) "1" else "0") }
        refrescar(storage, actual = actual)
    }

    /** Recalcula [aviso] con lo guardado (el ajuste, lo que dijo la web, lo ocultado). */
    fun refrescar(storage: SecureStorage, canal: CanalDeLaApp = canalDeLaApp(), actual: String = versionDeLaApp()) {
        val nueva = runCatching { storage.getSetting(CLAVE_NUEVA) }.getOrNull()?.takeIf { it.isNotBlank() }
        _aviso.value = when {
            !disponible(canal) -> null
            !avisar(storage) -> null
            nueva == null -> null
            !esMasNueva(nueva, actual) -> null
            nueva == runCatching { storage.getSetting(CLAVE_OCULTADA) }.getOrNull() -> null
            else -> nueva
        }
    }

    /** La persona no quiere seguir viendo esta versión (una más nueva volverá a salir). */
    fun ocultar(storage: SecureStorage) {
        _aviso.value?.let { runCatching { storage.setSetting(CLAVE_OCULTADA, it) } }
        refrescar(storage)
    }

    /**
     * Si toca (descarga directa, ajuste encendido, más de un día desde la
     * última vez), pregunta a la web por Tor. Bloquea (red): desde IO. Un
     * fallo de red no cuenta como comprobación: se reintenta la próxima vez
     * que Tor se publique.
     */
    fun comprobarSiToca(storage: SecureStorage, tor: TorTransport, canal: CanalDeLaApp = canalDeLaApp(), actual: String = versionDeLaApp()) {
        val paquete = paqueteDe(canal) ?: return
        if (!avisar(storage)) return
        refrescar(storage, canal, actual)
        val ultima = runCatching { storage.getSetting(CLAVE_COMPROBADA) }.getOrNull()?.toLongOrNull() ?: 0L
        if (ultima > 0 && ahoraMs() - ultima < UN_DIA_MS) return
        val cuerpo = tor.torHttpGet(HOST, 443, true, RUTA) ?: run {
            Log.i(TAG, "La web no contestó por Tor; se probará más tarde")
            return
        }
        procesarRespuesta(storage, cuerpo, paquete, canal, actual)
    }

    /**
     * Interpreta `version.json` y guarda el resultado. Separado de la red para
     * probarlo sin ella. Un JSON ilegible (un 404 con HTML) no cuenta como
     * comprobación ni borra lo que se sabía.
     */
    fun procesarRespuesta(storage: SecureStorage, cuerpo: String, paquete: String, canal: CanalDeLaApp = canalDeLaApp(), actual: String = versionDeLaApp()): Boolean {
        val version = versionDelPaquete(cuerpo, paquete) ?: run {
            Log.w(TAG, "version.json ilegible o sin «$paquete»")
            return false
        }
        runCatching {
            storage.setSetting(CLAVE_COMPROBADA, ahoraMs().toString())
            storage.setSetting(CLAVE_NUEVA, if (esMasNueva(version, actual)) version else "")
        }
        refrescar(storage, canal, actual)
        return true
    }

    /** La versión de `escritorio.<paquete>.version` de `version.json`, o null. */
    fun versionDelPaquete(json: String, paquete: String): String? {
        val escritorio = json.indexOf("\"escritorio\"").takeIf { it >= 0 } ?: return null
        val inicio = json.indexOf("\"$paquete\"", escritorio).takeIf { it >= 0 } ?: return null
        val abre = json.indexOf('{', inicio).takeIf { it >= 0 } ?: return null
        val cierra = json.indexOf('}', abre).takeIf { it >= 0 } ?: return null
        return Preferencias.valorDeJson(json.substring(abre, cierra + 1), "version")
            ?.takeIf { v -> v.isNotBlank() && v.split('.').all { it.toIntOrNull() != null } }
    }

    /** true si [nueva] es mayor que [actual], número a número («1.10.0» > «1.9.3»). Sin empaquetar, nunca. */
    fun esMasNueva(nueva: String, actual: String): Boolean {
        val a = actual.split('.').map { it.toIntOrNull() ?: return false }
        val n = nueva.split('.').map { it.toIntOrNull() ?: return false }
        for (i in 0 until maxOf(a.size, n.size)) {
            val x = n.getOrElse(i) { 0 }
            val y = a.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
