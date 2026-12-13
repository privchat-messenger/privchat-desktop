package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.escritorio.GestorMalla
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_mala
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_usar_desde_mensaje
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_aparte
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_aparte_texto
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_aparte_canal
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_actual
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_cerrar
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_copiado
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_copiar
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_dejada
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_dejar
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_privada_canal
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_reenviado
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_reenviar
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_crear
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_mensaje
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_nodo_pendiente
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_nombre
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_privada
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_privada_texto
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_sin_sitio
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_texto
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_titulo
import es.secureaudit.privchat.escritorio.app.recursos.malla_propia_usada
import es.secureaudit.privchat.malla.MallaPropia
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * «Malla propia con este contacto» en el escritorio y el iPhone
 * (docs/diseno-meshtastic.md §21): nombre y tipo, se guarda, se pone en el
 * nodo si está y se le manda el enlace al contacto como un texto normal.
 */
@Composable
internal fun DialogoMallaPropia(servicios: ServiciosEscritorio, contacto: ContactUi, alAviso: (String) -> Unit, alCerrar: () -> Unit) {
    // Con una malla ya puesta con este contacto se enseña esa (como en «Mallas propias»), no el formulario vacío.
    var tic by remember { mutableIntStateOf(0) }
    LaunchedEffect(contacto.peerId) { while (true) { delay(5_000); tic++ } }
    val actual = remember(contacto.peerId, tic) { runCatching { servicios.malla.mallaPropiaCon(contacto.peerId) }.getOrNull() }
    if (actual != null) MallaPropiaActual(servicios, contacto, actual.first, actual.second, alAviso, alCerrar)
    else CrearMallaPropia(servicios, contacto, alAviso, alCerrar)
}

/** La malla que ya se usa con este contacto: cuál es, si él ya la usa, y reenviar, copiar o dejarla. */
@Composable
private fun MallaPropiaActual(
    servicios: ServiciosEscritorio,
    contacto: ContactUi,
    propia: GestorMalla.PropiaEnPantalla,
    c: GestorMalla.ContactoEnPropia,
    alAviso: (String) -> Unit,
    alCerrar: () -> Unit,
) {
    val portapapeles = LocalClipboardManager.current
    val textoMensaje = stringResource(Res.string.malla_propia_mensaje, "%ENLACE%")
    val textoReenviado = stringResource(Res.string.malla_propia_reenviado, contacto.name)
    val textoCopiado = stringResource(Res.string.malla_propia_copiado)
    val textoDejada = stringResource(Res.string.malla_propia_dejada, contacto.name)
    val textoPendiente = stringResource(Res.string.malla_propia_nodo_pendiente)
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.malla_propia_titulo)) },
        text = {
            Column {
                Text(stringResource(Res.string.malla_propia_actual, propia.malla.nombre), style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (propia.malla.aparte) stringResource(Res.string.malla_propia_aparte_canal) else stringResource(Res.string.malla_propia_privada_canal, propia.indice),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                UsoMallaPropiaPc(c)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = {
                    runCatching { servicios.engine.sendText(contacto.peerId, textoMensaje.replace("%ENLACE%", propia.malla.enlace())) }
                    alAviso(textoReenviado)
                    alCerrar()
                }) { Text(stringResource(Res.string.malla_propia_reenviar)) }
                TextButton(onClick = {
                    portapapeles.setText(AnnotatedString(propia.malla.enlace()))
                    alAviso(textoCopiado)
                }) { Text(stringResource(Res.string.malla_propia_copiar)) }
                TextButton(onClick = {
                    servicios.malla.dejarMallaPropia(contacto.peerId) { enNodo -> if (!enNodo) alAviso(textoPendiente) }
                    alAviso(textoDejada)
                    alCerrar()
                }) { Text(stringResource(Res.string.malla_propia_dejar), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.malla_propia_cerrar)) } },
    )
}

/** El formulario de una malla nueva: nombre y tipo; se le manda el enlace al contacto. */
@Composable
private fun CrearMallaPropia(servicios: ServiciosEscritorio, contacto: ContactUi, alAviso: (String) -> Unit, alCerrar: () -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var aparte by remember { mutableStateOf(false) }
    val textoMensaje = stringResource(Res.string.malla_propia_mensaje, "%ENLACE%")
    val textoUsada = stringResource(Res.string.malla_propia_usada, "%MALLA%", contacto.name)
    val textoSinSitio = stringResource(Res.string.malla_propia_sin_sitio)
    val textoPendiente = stringResource(Res.string.malla_propia_nodo_pendiente)
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.malla_propia_titulo)) },
        text = {
            Column {
                Text(stringResource(Res.string.malla_propia_texto), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { if (it.encodeToByteArray().size <= MallaPropia.NOMBRE_MAX) nombre = it },
                    label = { Text(stringResource(Res.string.malla_propia_nombre)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                for (opcionAparte in listOf(false, true)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { aparte = opcionAparte }.padding(vertical = 2.dp),
                    ) {
                        RadioButton(selected = aparte == opcionAparte, onClick = { aparte = opcionAparte })
                        Column {
                            Text(stringResource(if (opcionAparte) Res.string.malla_propia_aparte else Res.string.malla_propia_privada), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                stringResource(if (opcionAparte) Res.string.malla_propia_aparte_texto else Res.string.malla_propia_privada_texto),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = nombre.isNotBlank(),
                onClick = {
                    val resultado = servicios.malla.propias.crear(nombre, aparte) { enNodo -> if (!enNodo) alAviso(textoPendiente) }
                    if (resultado == null) {
                        alAviso(textoSinSitio)
                    } else {
                        val (indice, malla) = resultado
                        servicios.malla.propias.asignarAlCrear(contacto.peerId, indice)
                        runCatching { servicios.engine.sendText(contacto.peerId, textoMensaje.replace("%ENLACE%", malla.enlace())) }
                        alAviso(textoUsada.replace("%MALLA%", malla.nombre))
                    }
                    alCerrar()
                },
            ) { Text(stringResource(Res.string.malla_propia_crear)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * «Usar la malla de X» desde un mensaje (O57), como `MallaPropiaHost` de
 * Android: antes de tocar el nodo se pregunta, con el nombre de la malla y lo
 * que hace su tipo, y después se dice cómo ha ido (en uso, sin sitio en el
 * nodo, o pendiente de que el nodo se conecte). Un enlace roto lo dice y ya.
 */
@Composable
fun UsarMallaDesdeMensajePc(servicios: ServiciosEscritorio, contacto: ContactUi, enlace: String, alCerrar: () -> Unit) {
    val malla = remember(enlace) { MallaPropia.deEnlace(enlace) }
    var aviso by remember(enlace) { mutableStateOf<String?>(null) }
    var preguntando by remember(enlace) { mutableStateOf(true) }
    val textoMala = stringResource(Res.string.malla_propia_mala)
    val textoSinSitio = stringResource(Res.string.malla_propia_sin_sitio)
    val textoPendiente = stringResource(Res.string.malla_propia_nodo_pendiente)
    val textoUsada = stringResource(Res.string.malla_propia_usada, malla?.nombre.orEmpty(), contacto.name)
    if (malla == null) {
        DialogoAvisoPc(textoMala, alCerrar)
        return
    }
    if (preguntando) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = alCerrar,
            title = { Text(stringResource(Res.string.malla_propia_usar_desde_mensaje, contacto.name)) },
            text = {
                Text(
                    "«${malla.nombre}» · " + stringResource(if (malla.aparte) Res.string.malla_propia_aparte_texto else Res.string.malla_propia_privada_texto),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val resultado = servicios.malla.propias.usar(contacto.peerId, enlace) { enNodo -> if (!enNodo) aviso = textoPendiente }
                    aviso = if (resultado == null) textoSinSitio else textoUsada
                    preguntando = false
                }) { Text(stringResource(Res.string.malla_propia_usar_desde_mensaje, contacto.name)) }
            },
            dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
        )
    } else {
        aviso?.let { DialogoAvisoPc(it, alCerrar) } ?: alCerrar()
    }
}

