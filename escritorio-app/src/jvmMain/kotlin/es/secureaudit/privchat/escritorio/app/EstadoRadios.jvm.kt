package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * En el PC: la wifi se deduce de las interfaces de red (no hay aviso de
 * cambios en la JVM, así que se mira cada cinco segundos con la pantalla
 * abierta). El Bluetooth del PC aún no lo usa la app: [PermisoBluetooth.NO_APLICA].
 */
@Composable
actual fun recordarEstadoRadios(conBluetooth: Boolean): EstadoRadios {
    var red by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            // En Windows recorrer las interfaces puede tardar: fuera del hilo de la interfaz.
            red = withContext(Dispatchers.IO) { runCatching { hayRedLocal() }.getOrNull() }
            delay(5_000)
        }
    }
    return EstadoRadios(
        enUnaWifi = red,
        bluetoothEncendido = null,
        permisoBluetooth = PermisoBluetooth.NO_APLICA,
        pedirPermisoBluetooth = null,
        abrirAjustesBluetooth = null,
    )
}

/**
 * Hay una interfaz activa, de verdad (ni de bucle, ni virtual, ni túnel) y con
 * una IPv4 privada (10/8, 172.16/12, 192.168/16): una wifi o un cable de una
 * red local, que es lo que necesita `MedioRedLocal`. Las de máquinas
 * virtuales, contenedores y VPN se descartan por el nombre, porque la JVM no
 * dice si una interfaz es física.
 */
private fun hayRedLocal(): Boolean {
    val interfaces = NetworkInterface.getNetworkInterfaces() ?: return false
    for (ni in interfaces) {
        val vale = runCatching {
            ni.isUp && !ni.isLoopback && !ni.isVirtual && !ni.isPointToPoint && !pareceVirtual(ni) &&
                ni.inetAddresses.toList().any { it is Inet4Address && it.isSiteLocalAddress }
        }.getOrDefault(false)
        if (vale) return true
    }
    return false
}

/** Nombres de adaptadores que no son una red local de verdad (Windows, Linux y macOS). */
private val NOMBRES_VIRTUALES = listOf(
    "virtual", "vmware", "virtualbox", "vbox", "hyper-v", "vethernet", "wsl", "docker", "tap-", "tap ",
    "tunnel", "túnel", "wintun", "wireguard", "openvpn", "tailscale", "zerotier", "loopback", "npcap",
    "km-test", "wi-fi direct", "pseudo",
)
private val PREFIJOS_VIRTUALES = listOf(
    "docker", "br-", "veth", "virbr", "vmnet", "vboxnet", "tun", "tap", "wg", "tailscale", "zt",
    "lxc", "lxdbr", "cni", "flannel", "podman", "utun", "bridge", "awdl", "llw", "vmenet", "anpi", "gif", "stf",
)

private fun pareceVirtual(ni: NetworkInterface): Boolean {
    val nombre = ni.name.orEmpty().lowercase()
    val visible = ni.displayName.orEmpty().lowercase()
    return PREFIJOS_VIRTUALES.any { nombre.startsWith(it) } ||
        NOMBRES_VIRTUALES.any { it in visible || it in nombre }
}
