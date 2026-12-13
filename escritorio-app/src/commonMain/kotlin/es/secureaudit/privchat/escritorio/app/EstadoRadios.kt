package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.Composable

/**
 * El permiso de Bluetooth de este aparato (O68 de docs/diseno-apariencia.md).
 * [NO_APLICA]: el aparato no pide permiso o la app no usa aquí su Bluetooth
 * (el PC, hoy).
 */
enum class PermisoBluetooth { CONCEDIDO, DENEGADO, SIN_PREGUNTAR, NO_APLICA }

/**
 * Lo que la común no sabe por sí misma y Android sí enseña en «Hablar en
 * persona» y en la Malla: si hay wifi y cómo está el Bluetooth. Cada dato es
 * null cuando no se sabe, y entonces la pantalla no dice nada en vez de
 * inventarlo.
 */
class EstadoRadios(
    /** Si este aparato está en una wifi (o en una red local por cable); null = no se sabe todavía. */
    val enUnaWifi: Boolean?,
    /** Si el Bluetooth está encendido; null = no se sabe (sin permiso, sin radio o no aplica). */
    val bluetoothEncendido: Boolean?,
    val permisoBluetooth: PermisoBluetooth,
    /** «Dar permiso»: el diálogo del sistema si nunca se preguntó; si se negó, los ajustes de la app. null = no hay nada que pedir. */
    val pedirPermisoBluetooth: (() -> Unit)?,
    /** «Encender Bluetooth»: lo más cerca que deja el sistema de encenderlo. null = no hay forma. */
    val abrirAjustesBluetooth: (() -> Unit)?,
) {
    /** Para los parámetros `Boolean?` de [DialogoEnPersonaPc]: sin preguntar cuenta como «sin permiso», igual que en Android. */
    val hayPermisoBluetooth: Boolean?
        get() = when (permisoBluetooth) {
            PermisoBluetooth.CONCEDIDO -> true
            PermisoBluetooth.DENEGADO, PermisoBluetooth.SIN_PREGUNTAR -> false
            PermisoBluetooth.NO_APLICA -> null
        }
}

/**
 * Observa la wifi y, si [conBluetooth], el Bluetooth mientras la pantalla que
 * lo llama esté compuesta. Leerlo no pide ningún permiso: en el iPhone el
 * diálogo del Bluetooth solo sale al pulsar «Dar permiso»
 * ([EstadoRadios.pedirPermisoBluetooth]).
 */
@Composable
expect fun recordarEstadoRadios(conBluetooth: Boolean): EstadoRadios
