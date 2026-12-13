@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerDelegateProtocol
import platform.CoreBluetooth.CBCentralManagerOptionShowPowerAlertKey
import platform.CoreBluetooth.CBManager
import platform.CoreBluetooth.CBManagerAuthorizationAllowedAlways
import platform.CoreBluetooth.CBManagerAuthorizationDenied
import platform.CoreBluetooth.CBManagerAuthorizationNotDetermined
import platform.CoreBluetooth.CBManagerAuthorizationRestricted
import platform.CoreBluetooth.CBManagerState
import platform.CoreBluetooth.CBManagerStatePoweredOff
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Network.nw_interface_type_wifi
import platform.Network.nw_interface_type_wired
import platform.Network.nw_path_get_status
import platform.Network.nw_path_is_constrained
import platform.Network.nw_path_is_expensive
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_t
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create_with_type
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.darwin.NSObject
import platform.darwin.dispatch_get_main_queue

/**
 * En el iPhone: la wifi con `NWPathMonitor` (la API en C de Network.framework,
 * un monitor atado a la wifi y otro al cable; «satisfecho» quiere decir que
 * hay red local aunque no tenga internet), y el Bluetooth con CoreBluetooth.
 *
 * El permiso se lee de `CBManager.authorization`, que no pregunta nada. Un
 * `CBCentralManager` sí dispara el diálogo del permiso la primera vez, así que
 * solo se crea si el permiso ya está dado (para saber si está encendido) o
 * cuando se pulsa «Dar permiso». Se crea sin la alerta de «Activa el
 * Bluetooth»: esa sale solo al pulsar «Encender Bluetooth».
 * **Sin probar en un aparato**: el simulador no tiene Bluetooth.
 */
@Composable
actual fun recordarEstadoRadios(conBluetooth: Boolean): EstadoRadios {
    var wifi by remember { mutableStateOf<Boolean?>(null) }
    var cable by remember { mutableStateOf<Boolean?>(null) }
    DisposableEffect(Unit) {
        val porWifi = nw_path_monitor_create_with_type(nw_interface_type_wifi)
        val porCable = nw_path_monitor_create_with_type(nw_interface_type_wired)
        nw_path_monitor_set_update_handler(porWifi) { camino -> wifi = nw_path_get_status(camino) == nw_path_status_satisfied }
        nw_path_monitor_set_update_handler(porCable) { camino -> cable = nw_path_get_status(camino) == nw_path_status_satisfied }
        nw_path_monitor_set_queue(porWifi, dispatch_get_main_queue())
        nw_path_monitor_set_queue(porCable, dispatch_get_main_queue())
        nw_path_monitor_start(porWifi)
        nw_path_monitor_start(porCable)
        onDispose {
            nw_path_monitor_cancel(porWifi)
            nw_path_monitor_cancel(porCable)
        }
    }
    val enUnaWifi = if (wifi == null && cable == null) null else wifi == true || cable == true

    // El permiso puede cambiar fuera (el diálogo del sistema, Ajustes, o
    // «En persona» al encenderse): se relee cada segundo con la pantalla abierta.
    LaunchedEffect(conBluetooth) {
        if (!conBluetooth) return@LaunchedEffect
        while (true) {
            VigiaBluetooth.releer()
            delay(1_000)
        }
    }
    val permiso by VigiaBluetooth.permiso.collectAsState()
    val estado by VigiaBluetooth.estado.collectAsState()

    return if (!conBluetooth) {
        EstadoRadios(enUnaWifi, null, PermisoBluetooth.NO_APLICA, null, null)
    } else {
        EstadoRadios(
            enUnaWifi = enUnaWifi,
            bluetoothEncendido = if (permiso != PermisoBluetooth.CONCEDIDO) null else when (estado) {
                CBManagerStatePoweredOn -> true
                CBManagerStatePoweredOff -> false
                else -> null // desconocido, reiniciándose o sin radio (simulador)
            },
            permisoBluetooth = permiso,
            pedirPermisoBluetooth = { VigiaBluetooth.pedirPermiso() },
            abrirAjustesBluetooth = { VigiaBluetooth.pedirEncender() },
        )
    }
}

actual val redMedidaDisponible: Boolean = true

/**
 * O1: «¿la red de ahora es de pago?» para «Publicar solo con Wi-Fi». Un
 * monitor de todas las interfaces, vivo mientras viva la app: cara
 * (`isExpensive`: datos móviles, o la wifi de un teléfono compartiendo) o
 * limitada (`isConstrained`: el modo de datos reducidos), lo mismo que cuenta
 * `isActiveNetworkMetered` en Android.
 */
actual fun vigilarRedMedida(servicios: es.secureaudit.privchat.escritorio.ServiciosEscritorio) {
    RedMedida.empezar()
    servicios.engine.redMedida = { RedMedida.medida }
}

private object RedMedida {
    @kotlin.concurrent.Volatile
    var medida: Boolean = false
    private var monitor: nw_path_monitor_t = null

    fun empezar() {
        if (monitor != null) return
        val m = nw_path_monitor_create()
        nw_path_monitor_set_update_handler(m) { camino -> medida = nw_path_is_expensive(camino) || nw_path_is_constrained(camino) }
        nw_path_monitor_set_queue(m, dispatch_get_main_queue())
        nw_path_monitor_start(m)
        monitor = m
    }
}

/** Un solo gestor central para mirar el estado, en el hilo principal. */
private object VigiaBluetooth {
    val permiso = MutableStateFlow(permisoActual())
    val estado = MutableStateFlow<CBManagerState?>(null)

    private var central: CBCentralManager? = null
    /** El que enseña la alerta del sistema de «Activa el Bluetooth»; se sujeta hasta el siguiente. */
    private var centralConAviso: CBCentralManager? = null

    // CoreBluetooth sujeta el delegado con una referencia débil: vive aquí.
    private val delegado = object : NSObject(), CBCentralManagerDelegateProtocol {
        override fun centralManagerDidUpdateState(central: CBCentralManager) {
            estado.value = central.state
            permiso.value = permisoActual()
        }
    }

    private fun permisoActual(): PermisoBluetooth = when (CBManager.authorization) {
        CBManagerAuthorizationAllowedAlways -> PermisoBluetooth.CONCEDIDO
        CBManagerAuthorizationDenied, CBManagerAuthorizationRestricted -> PermisoBluetooth.DENEGADO
        CBManagerAuthorizationNotDetermined -> PermisoBluetooth.SIN_PREGUNTAR
        else -> PermisoBluetooth.NO_APLICA
    }

    private fun sinAlerta(): Map<Any?, Any?> = mapOf(CBCentralManagerOptionShowPowerAlertKey to NSNumber(bool = false))

    /** Crea el gestor si no lo hay. Con el permiso sin preguntar, esto es lo que saca el diálogo del sistema. */
    private fun crearCentral() {
        if (central == null) central = CBCentralManager(delegado, dispatch_get_main_queue(), sinAlerta())
    }

    fun releer() {
        val p = permisoActual()
        permiso.value = p
        // Con permiso, crearlo no pregunta nada y dice si está encendido.
        if (p == PermisoBluetooth.CONCEDIDO) crearCentral()
        central?.let { estado.value = it.state }
    }

    /** «Dar permiso»: el diálogo del sistema si nunca se preguntó; si se negó, iOS no deja volver a preguntar y se abren los ajustes de la app. */
    fun pedirPermiso() {
        when (permisoActual()) {
            PermisoBluetooth.SIN_PREGUNTAR, PermisoBluetooth.CONCEDIDO -> crearCentral()
            else -> abrirAjustesDeLaApp()
        }
    }

    /**
     * «Encender Bluetooth»: iOS no deja a una app encenderlo ni abrir los
     * ajustes del Bluetooth (solo los de la propia app). Lo más cercano es la
     * alerta del sistema «Activa el Bluetooth…», con su botón «Ajustes», que
     * sale al crear un gestor con el Bluetooth apagado.
     */
    fun pedirEncender() {
        if (permisoActual() != PermisoBluetooth.CONCEDIDO) {
            abrirAjustesDeLaApp()
            return
        }
        centralConAviso = CBCentralManager(
            delegado,
            dispatch_get_main_queue(),
            mapOf<Any?, Any?>(CBCentralManagerOptionShowPowerAlertKey to NSNumber(bool = true)),
        )
    }

    private fun abrirAjustesDeLaApp() {
        val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
    }
}
