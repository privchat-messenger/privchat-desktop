package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.storage.Deposito
import es.secureaudit.privchat.escritorio.CompartirNativo
import es.secureaudit.privchat.escritorio.DepositoNotas
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.guardar_notas_apagado
import es.secureaudit.privchat.escritorio.app.recursos.guardar_notas_archivos
import es.secureaudit.privchat.escritorio.app.recursos.guardar_notas_campo
import es.secureaudit.privchat.escritorio.app.recursos.guardar_notas_fallo
import es.secureaudit.privchat.escritorio.app.recursos.guardar_notas_guardar
import es.secureaudit.privchat.escritorio.app.recursos.guardar_notas_lleno
import es.secureaudit.privchat.escritorio.app.recursos.guardar_notas_luego
import es.secureaudit.privchat.escritorio.app.recursos.guardar_notas_nada
import es.secureaudit.privchat.escritorio.app.recursos.guardar_notas_sin_ruta
import es.secureaudit.privchat.escritorio.app.recursos.guardar_notas_titulo
import es.secureaudit.privchat.escritorio.app.recursos.llamadas_chat_entendido
import es.secureaudit.privchat.escritorio.carpetaDeDeposito
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * «Guardar en Mis notas» cuando otra app de Windows comparte con PrivChat
 * (docs/diseno-diario-notas.md, J33). Windows lanza **otro proceso**; este
 * no abre el almacén ni arranca Tor: enseña qué se va a guardar, deja añadir
 * una nota, lo **sella** en el depósito del perfil ([DepositoNotas.dejar]) y
 * se va. Lo recoge la ventana que tenga el almacén abierto, o la próxima que
 * lo abra. Solo hacia «Mis notas»: no hay a quién elegir.
 *
 * Con el ajuste apagado (sin clave pública en el perfil) lo dice y no guarda.
 */
object CompartirPc {
    private const val TAG = "CompartirPc"

    /**
     * Lo que le han compartido a **este** proceso, o null (lo normal). La
     * puerta de prueba `--compartir <texto> [ficheros…]` hace de la otra app
     * y, como todas, exige `--datos`: no toca el perfil real.
     */
    fun deEstaActivacion(args: Array<String>): CompartirNativo.Compartido? {
        val i = args.indexOf("--compartir")
        if (i >= 0 && args.contains("--datos")) {
            val resto = args.drop(i + 1).takeWhile { !it.startsWith("--") }
            val ficheros = resto.drop(1).map { File(it) }.filter { it.isFile }
            return CompartirNativo.Compartido("Compartido de prueba", resto.firstOrNull()?.takeIf { it.isNotBlank() }, ficheros, 0)
        }
        return runCatching { CompartirNativo.compartido() }.onFailure { Registro.w(TAG, "No se pudo leer lo compartido", it) }.getOrNull()
    }

    private enum class Fin { HECHO, APAGADO, LLENO, FALLO }

    private fun sellar(dir: File, c: CompartirNativo.Compartido, nota: String): Fin = try {
        val carpeta = carpetaDeDeposito(dir)
        val dejado = carpeta?.let { DepositoNotas.dejar(it, c.titulo, c.texto, nota, c.ficheros.take(Deposito.MAX_FICHEROS)) }
        if (dejado == null) Fin.APAGADO else Fin.HECHO
    } catch (_: DepositoNotas.DepositoLleno) {
        Fin.LLENO
    } catch (e: Exception) {
        Registro.w(TAG, "No se pudo sellar lo compartido", e)
        Fin.FALLO
    }

    /** Enseña la hoja y no vuelve hasta que la persona guarda o cancela. */
    fun atender(dir: File, c: CompartirNativo.Compartido) {
        val encendido = carpetaDeDeposito(dir)?.let { File(it, Deposito.FICHERO_PUBLICA).isFile } == true
        application(exitProcessOnExit = false) {
            val salir = { CompartirNativo.fin(); exitApplication() }
            Window(
                onCloseRequest = salir,
                state = rememberWindowState(width = 460.dp, height = 380.dp, position = WindowPosition(androidx.compose.ui.Alignment.Center)),
                title = "PrivChat",
                icon = painterResource(recursoIcono(colorIconoVentana.value)),
                resizable = false,
                alwaysOnTop = true,
            ) {
                TemaPrivChat(oscuro = isSystemInDarkTheme()) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) { Hoja(dir, c, encendido, salir) }
                }
            }
        }
    }

    @Composable
    private fun Hoja(dir: File, c: CompartirNativo.Compartido, encendido: Boolean, salir: () -> Unit) {
        val ambito = rememberCoroutineScope()
        var nota by remember { mutableStateOf("") }
        var ocupado by remember { mutableStateOf(false) }
        var fin by remember { mutableStateOf(if (!encendido) Fin.APAGADO else null) }
        val vacio = c.texto.isNullOrBlank() && c.ficheros.isEmpty()
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(Res.string.guardar_notas_titulo), style = MaterialTheme.typography.titleLarge)
            val aviso = when {
                fin == Fin.HECHO -> stringResource(Res.string.guardar_notas_luego)
                fin == Fin.APAGADO -> stringResource(Res.string.guardar_notas_apagado)
                fin == Fin.LLENO -> stringResource(Res.string.guardar_notas_lleno)
                fin == Fin.FALLO -> stringResource(Res.string.guardar_notas_fallo)
                vacio -> stringResource(Res.string.guardar_notas_nada)
                else -> null
            }
            if (aviso != null) {
                Text(aviso, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (vacio && c.sinRuta > 0) Text(stringResource(Res.string.guardar_notas_sin_ruta, c.sinRuta), style = MaterialTheme.typography.bodySmall)
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(onClick = salir) { Text(stringResource(Res.string.llamadas_chat_entendido)) }
                }
                return@Column
            }
            c.titulo?.takeIf { t -> c.texto != null && !c.texto!!.contains(t) }?.let {
                Text(it, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            c.texto?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
            if (c.ficheros.isNotEmpty()) {
                Text(stringResource(Res.string.guardar_notas_archivos, minOf(c.ficheros.size, Deposito.MAX_FICHEROS)), style = MaterialTheme.typography.bodyMedium)
            }
            if (c.sinRuta > 0) {
                Text(stringResource(Res.string.guardar_notas_sin_ruta, c.sinRuta), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedTextField(
                value = nota, onValueChange = { nota = it }, singleLine = true, enabled = !ocupado,
                label = { Text(stringResource(Res.string.guardar_notas_campo)) }, modifier = Modifier.fillMaxWidth(),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End)) {
                TextButton(onClick = salir, enabled = !ocupado) { Text(stringResource(Res.string.cancel)) }
                Button(
                    enabled = !ocupado,
                    onClick = {
                        ocupado = true
                        ambito.launch { fin = withContext(Dispatchers.IO) { sellar(dir, c, nota) } }
                    },
                ) { Text(stringResource(Res.string.guardar_notas_guardar)) }
            }
        }
    }
}
