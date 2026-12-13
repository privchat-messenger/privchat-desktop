package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.BleNative

/**
 * El Bluetooth del PC para «En persona» (docs/diseno-bluetooth-pc.md, opción
 * A), con `libprivchat_ble` y el mismo medio (`MedioBleLinux`) que el Buzón
 * del bot:
 *
 * - **Linux**: BlueZ por D-Bus; se puede elegir el adaptador.
 * - **macOS**: CoreBluetooth; el adaptador es el del sistema (no se puede
 *   elegir) y el anuncio sale como el del iPhone. La lista no pregunta nunca
 *   a la persona: macOS pregunta al encender «En persona» por primera vez.
 *
 * Windows no tiene canal L2CAP CoC público: su tarjeta dice «No disponible».
 */
object BluetoothPc {

    /** El fichero en `nativo/<plataforma>/` y en los recursos del paquete. */
    val biblioteca: String
        get() = if (Rutas.Sistema.actual() == Rutas.Sistema.MAC) "libprivchat_ble.dylib" else "libprivchat_ble.so"

    /** Si esta plataforma puede tener el Bluetooth de «En persona» (Linux y macOS). */
    val aplica: Boolean
        get() = Rutas.Sistema.actual().let { it == Rutas.Sistema.LINUX || it == Rutas.Sistema.MAC }

    /**
     * Carga la biblioteca **solo desde el paquete** o el árbol de desarrollo
     * (`Nativo.candidatos`), nunca por `PATH` ni `java.library.path`: la misma
     * regla que el resto de nativas del escritorio.
     */
    fun cargar(): Boolean {
        if (!aplica) return false
        if (BleNative.ruta == null) {
            val f = Nativo.candidatos(biblioteca).firstOrNull { it.isFile } ?: return false
            BleNative.ruta = f.canonicalFile.absolutePath
        }
        return BleNative.cargar()
    }

    /**
     * Los adaptadores: en Linux, los que ve BlueZ; en macOS, el del sistema si
     * hay radio y el Bluetooth no está denegado a PrivChat (uno o ninguno).
     * Vacía en Windows, sin la biblioteca o sin adaptador. Pregunta al sistema
     * (hasta 3 s): fuera del hilo de la interfaz.
     */
    fun adaptadores(): List<BleNative.Adaptador> =
        if (cargar()) runCatching { BleNative.adaptadores() }.getOrDefault(emptyList()) else emptyList()
}
