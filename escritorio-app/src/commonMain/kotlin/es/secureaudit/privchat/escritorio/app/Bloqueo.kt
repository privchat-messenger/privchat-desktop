@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.entrada_abrir_titulo
import es.secureaudit.privchat.escritorio.app.recursos.pin_attempts_left
import es.secureaudit.privchat.escritorio.app.recursos.pin_campo
import es.secureaudit.privchat.escritorio.app.recursos.pin_deriving
import es.secureaudit.privchat.escritorio.app.recursos.pin_enter
import es.secureaudit.privchat.escritorio.app.recursos.pin_unlock
import es.secureaudit.privchat.escritorio.app.recursos.entrada_olvide_pin
import es.secureaudit.privchat.escritorio.app.recursos.pin_wrong
import es.secureaudit.privchat.escritorio.app.recursos.panico_texto_fabrica
import es.secureaudit.privchat.chat.TOPE_PANICO_MS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

// Cuanto puede estar la app en el fondo antes de volver a pedir el PIN lo
// elige la persona desde el lote de endurecimiento (punto 3): ver
// `Preferencias.bloqueoAlCabo` y su uso en `Raiz.kt`. Antes era una constante
// de 60 s para todo el mundo.

/**
 * El bloqueo de la app al volver del fondo (Android: `AppLock`): **de la
 * interfaz, no un recifrado**. Las claves siguen en memoria y el almacen
 * abierto; esto detiene a quien coge el telefono desbloqueado. Se comprueba
 * el PIN contra la sesion abierta (Argon2id, medio segundo) y se cuentan los
 * fallos fuera del almacen; con «borrar todo tras 10 fallos» encendido, el
 * decimo tritura todo. Y el **PIN de panico** tritura aqui igual que en el
 * camino frio y que en Android (docs/diseno-panico-y-voz.md §3.6, hallazgo 1:
 * hasta la 1.13 aqui contaba como PIN incorrecto), con el aviso a los
 * contactos de panico delante, con tope.
 */
@Composable
internal fun PantallaBloqueo(servicios: ServiciosEscritorio, alDesbloquear: () -> Unit, alBorrado: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var trabajando by remember { mutableStateOf(false) }
    var incorrecto by remember { mutableStateOf(false) }
    var restantes by remember { mutableStateOf(if (Intentos.borrarPorIntentos()) Intentos.restantes() else null) }
    var confirmando by remember { mutableStateOf(false) }
    var borrando by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    val textoFabrica = stringResource(Res.string.panico_texto_fabrica)

    fun borrarTodo() {
        borrando = true
        ambito.launch {
            withContext(NonCancellable + Dispatchers.IO) {
                val dir = servicios.carpeta
                runCatching { servicios.close() }
                runCatching { AlmacenEscritorio.destruir(dir) }; runCatching { Avisos.olvidar() }
            }
            Intentos.acierto()
            borrando = false
            confirmando = false
            alBorrado()
        }
    }

    fun intentar() {
        if (trabajando || pin.length < 4) return
        trabajando = true
        incorrecto = false
        val tecleado = pin
        ambito.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { servicios.comprobarPin(tecleado) }.getOrDefault(false) }
            if (ok) {
                Intentos.acierto()
                pin = ""
                trabajando = false
                alDesbloquear()
                return@launch
            }
            // El PIN de panico con la app viva (docs/diseno-panico-y-voz.md
            // §3.2): se comprueba solo cuando el normal falla (asi el
            // desbloqueo normal no paga un segundo Argon2id). Antes de triturar,
            // el aviso a los contactos marcados: tope de 10 s, 0 sin via viva,
            // y se traga cualquier fallo. Nada retrasa mas que el tope ni impide
            // el borrado; la pantalla sigue en «comprobando», como en cualquier
            // desbloqueo.
            val panico = withContext(Dispatchers.IO) { runCatching { servicios.esPinDePanico(tecleado) }.getOrDefault(false) }
            if (panico) {
                withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { servicios.engine.avisarPanico(TOPE_PANICO_MS, textoFabrica) }
                    val dir = servicios.carpeta
                    runCatching { servicios.close() }
                    runCatching { AlmacenEscritorio.destruir(dir) }; runCatching { Avisos.olvidar() }
                }
                Intentos.acierto()
                alBorrado()
                return@launch
            }
            val borrar = Intentos.fallo()
            if (borrar) {
                withContext(NonCancellable + Dispatchers.IO) {
                    val dir = servicios.carpeta
                    runCatching { servicios.close() }
                    runCatching { AlmacenEscritorio.destruir(dir) }; runCatching { Avisos.olvidar() }
                }
                Intentos.acierto()
                alBorrado()
                return@launch
            }
            restantes = if (Intentos.borrarPorIntentos()) Intentos.restantes() else null
            incorrecto = true
            pin = ""
            trabajando = false
        }
    }

    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, usePlatformInsets = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            // Como `PinScreen.kt` (revisión 13-11, O42): ver ColumnaPin.
            ColumnaPin {
                CampoPin(pin, stringResource(Res.string.pin_campo), { pin = it; incorrecto = false }, enabled = !trabajando)
                if (incorrecto) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(Res.string.pin_wrong), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                restantes?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(Res.string.pin_attempts_left, it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(20.dp))
                if (trabajando) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(Res.string.pin_deriving), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Button(enabled = pin.length >= 4, onClick = { intentar() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.pin_unlock)) }
                    // Quien no recuerda el PIN tampoco se queda encerrado aquí (09-10-2026).
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = { confirmando = true }) { Text(stringResource(Res.string.entrada_olvide_pin)) }
                }
            }
        }
    }
    if (confirmando) {
        DialogoEmpezarDeCero(trabajando = borrando, alConfirmar = { borrarTodo() }, alCerrar = { confirmando = false })
    }
}
