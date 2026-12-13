package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_bluetooth_pc_apagado
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_bluetooth_pc_texto
import es.secureaudit.privchat.escritorio.app.recursos.en_persona_via_bt
import es.secureaudit.privchat.escritorio.app.recursos.ic_bluetooth
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * Un Bluetooth del PC tal como lo enseña el sistema (docs/diseno-bluetooth-pc.md
 * §5): en Linux, cada adaptador de BlueZ; en macOS, el único del sistema, sin
 * nombre de adaptador (y sin dirección mientras macOS no haya dado permiso).
 */
class BluetoothDelPc(
    /** `hci0`, `hci1`…: cambia al enchufar y desenchufar (vacío en macOS). */
    val nombre: String,
    /** Lo que se guarda al elegirlo: no cambia (puede ir vacía en macOS). */
    val direccion: String,
    val alias: String,
    val encendido: Boolean,
)

/**
 * Si esta plataforma es un PC, con su tarjeta de Bluetooth en «En persona» y
 * su selector en Ajustes → Sin internet: Windows, Linux y macOS. El iPhone no:
 * su Bluetooth es el del sistema y ya sale como medio.
 */
expect val bluetoothDelPcAplica: Boolean

/**
 * Los Bluetooth que «En persona» puede usar en este PC; vacía donde no hay
 * (Windows, un Linux sin adaptador o sin BlueZ, un Mac sin radio o con el
 * Bluetooth denegado a PrivChat). Pregunta al sistema (hasta 3 s): fuera del
 * hilo de la interfaz.
 */
expect fun bluetoothsDelPc(): List<BluetoothDelPc>

/**
 * El que se usa si no se eligió ninguno o el elegido no está enchufado: lo que
 * hace BlueZ (`hci0` si existe; si no, el primero por nombre).
 */
internal fun bluetoothPorDefecto(lista: List<BluetoothDelPc>): BluetoothDelPc? =
    lista.firstOrNull { it.nombre == "hci0" } ?: lista.minByOrNull { it.nombre }

/**
 * «Bluetooth» en Ajustes → Sin internet, solo en el PC (decisión del usuario
 * del 13-11-2026: «puede que tengamos uno en el PC y conectemos otro por USB
 * que queramos usar; debe poderse elegir»). Con varios, se elige; con uno, se
 * ve sin poder cambiarlo (siempre en macOS, que usa el del sistema); sin
 * ninguno (Windows, Linux o Mac sin Bluetooth),
 * «No disponible» apagado y sin explicación (regla del usuario). Lo elegido se
 * guarda en las preferencias por su dirección y se usa la próxima vez que se
 * enciende «En persona». La lista se lee al abrir la página: lo que se acaba
 * de enchufar sale.
 */
@Composable
internal fun TarjetaBluetoothPc(servicios: ServiciosEscritorio) {
    val lista by produceState<List<BluetoothDelPc>?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { bluetoothsDelPc() }.getOrDefault(emptyList()) }
    }
    var guardado by remember { mutableStateOf(servicios.preferencias.bluetoothPc) }
    Tarjeta {
        EtiquetaSeccion(stringResource(Res.string.en_persona_via_bt), Res.drawable.ic_bluetooth)
        val adaptadores = lista
        when {
            adaptadores == null -> {} // leyendo: como mucho 3 s
            adaptadores.isEmpty() -> {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.alpha(0.45f)) {
                    RadioButton(selected = false, onClick = null, enabled = false)
                    Text(stringResource(Res.string.no_disponible), style = MaterialTheme.typography.bodyMedium)
                }
            }
            else -> {
                Spacer(Modifier.height(4.dp))
                Pista(stringResource(Res.string.ajustes_bluetooth_pc_texto))
                val enUso = adaptadores.firstOrNull { it.direccion.equals(guardado, ignoreCase = true) }
                    ?: bluetoothPorDefecto(adaptadores)
                val sePuedeElegir = adaptadores.size > 1
                val apagado = stringResource(Res.string.ajustes_bluetooth_pc_apagado)
                val bluetooth = stringResource(Res.string.en_persona_via_bt)
                for (a in adaptadores) {
                    val elegir: (() -> Unit)? = if (!sePuedeElegir) null else ({
                        guardado = a.direccion
                        servicios.preferencias.bluetoothPc = a.direccion
                    })
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { m -> if (elegir != null) m.clickable(onClick = elegir) else m }
                            .padding(vertical = 2.dp),
                    ) {
                        RadioButton(selected = a == enUso, onClick = elegir)
                        Column(Modifier.weight(1f)) {
                            // macOS no da nombre de adaptador, y sin permiso tampoco su nombre ni su dirección.
                            Text(a.alias.ifBlank { a.nombre }.ifBlank { bluetooth }, style = MaterialTheme.typography.bodyMedium)
                            val detalle = listOfNotNull(a.nombre, a.direccion, apagado.takeIf { !a.encendido })
                                .filter { it.isNotBlank() }
                            if (detalle.isNotEmpty()) {
                                Text(
                                    detalle.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
