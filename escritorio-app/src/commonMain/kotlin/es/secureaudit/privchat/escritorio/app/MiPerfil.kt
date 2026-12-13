package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.protocol.PerfilPayload
import es.secureaudit.privchat.escritorio.app.recursos.*
import org.jetbrains.compose.resources.stringResource

/*
 * §19 de docs/diseno-apariencia.md (aprobado el 16-11): las piezas de «Mi
 * perfil» que no son la pantalla: la frase de estado (O110), la portada
 * (O111), el nombre visible y la foto, cada uno con su diálogo. Los textos
 * explicativos que antes iban sueltos en la pantalla viven aquí, donde se
 * leen cuando hacen falta.
 */

/** La frase de estado (§19.2): como mucho 70 caracteres… */
internal const val TOPE_FRASE_CARACTERES = 70

/** Cuántos caracteres de verdad lleva [s] (un emoji de dos mitades cuenta uno). */
internal fun contarCaracteres(s: String): Int {
    var n = 0
    var i = 0
    while (i < s.length) {
        i += if (s[i].isHighSurrogate() && i + 1 < s.length && s[i + 1].isLowSurrogate()) 2 else 1
        n++
    }
    return n
}

/** …y 140 bytes UTF-8 en el cable (`PerfilPayload.MAX_ESTADO_BYTES`): tienen que caber las dos cosas. */
internal fun cabeFrase(s: String): Boolean =
    contarCaracteres(s) <= TOPE_FRASE_CARACTERES && s.encodeToByteArray().size <= PerfilPayload.MAX_ESTADO_BYTES

/** Una línea: un salto de línea pegado se queda en espacio, como hace el motor. */
internal fun fraseEnUnaLinea(s: String): String = s.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')

/**
 * «Tu frase» (O110): una línea con su contador «n/70», y Quitar · Cancelar ·
 * Guardar. Guardar es explícito porque cambiarla manda el perfil a cada
 * contacto; vaciarla (o «Quitar») la quita.
 */
@Composable
internal fun DialogoFrase(actual: String?, alCerrar: () -> Unit, alGuardar: (String?) -> Unit) {
    var valor by remember { mutableStateOf(actual.orEmpty()) }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.miperfil_frase_titulo)) },
        text = {
            Column {
                Text(
                    stringResource(Res.string.miperfil_frase_explicacion),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = valor,
                    onValueChange = { nuevo -> fraseEnUnaLinea(nuevo).let { if (cabeFrase(it)) valor = it } },
                    singleLine = true,
                    supportingText = {
                        Text(
                            "${contarCaracteres(valor)}/$TOPE_FRASE_CARACTERES",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Row {
                if (!actual.isNullOrBlank()) {
                    TextButton(onClick = { alGuardar(null) }) {
                        Text(stringResource(Res.string.quitar), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) }
                TextButton(
                    enabled = valor.trim() != actual.orEmpty(),
                    onClick = { alGuardar(valor.trim().ifEmpty { null }) },
                ) { Text(stringResource(Res.string.chat_save)) }
            }
        },
    )
}

/**
 * La portada (O111): «Sin portada» y los 13 fondos del chat en cuatro
 * columnas, y Cancelar · Guardar. Se guarda el nombre del fondo.
 */
@Composable
internal fun DialogoPortada(actual: String?, alCerrar: () -> Unit, alGuardar: (String?) -> Unit) {
    var elegida by remember { mutableStateOf(portadaConocida(actual)) }
    val opciones: List<String?> = listOf<String?>(null) + FondosChat.TOKENS
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.miperfil_portada)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(Res.string.miperfil_portada_explicacion),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                opciones.chunked(4).forEachIndexed { i, fila ->
                    if (i > 0) Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        fila.forEach { token ->
                            MuestraPortada(token, activa = token == elegida, modifier = Modifier.weight(1f).aspectRatio(1.4f)) { elegida = token }
                        }
                        repeat(4 - fila.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = elegida != portadaConocida(actual), onClick = { alGuardar(elegida) }) {
                Text(stringResource(Res.string.chat_save))
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * El nombre visible (2.15): viaja como la foto, a quien sabe leerlo, y en el
 * otro lado se pinta con «~» delante. Vacío, no viaja nada (y Guardar lo quita).
 */
@Composable
internal fun DialogoNombreVisible(actual: String?, alCerrar: () -> Unit, alGuardar: (String) -> Unit) {
    var valor by remember { mutableStateOf(actual.orEmpty()) }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.perfil_nombre_titulo)) },
        text = {
            Column {
                Text(
                    stringResource(Res.string.perfil_nombre_pie),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = valor,
                    onValueChange = { nuevo -> fraseEnUnaLinea(nuevo).let { if (it.encodeToByteArray().size <= PerfilPayload.MAX_NOMBRE_BYTES) valor = it } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valor.trim() != actual.orEmpty(), onClick = { alGuardar(valor.trim()) }) {
                Text(stringResource(Res.string.chat_save))
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * Tocar mi foto (§19.1): verla grande, cambiarla (de las fotos o con la
 * cámara) o quitarla, con lo que hay que saber de ella delante.
 */
@Composable
internal fun DialogoMiFoto(
    tieneFoto: Boolean,
    alVer: () -> Unit,
    alGaleria: () -> Unit,
    alCamara: () -> Unit,
    alQuitar: () -> Unit,
    alCerrar: () -> Unit,
) {
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.perfil_foto_titulo)) },
        text = {
            Column {
                Text(
                    stringResource(Res.string.miperfil_foto_explicacion),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                if (tieneFoto) {
                    TextButton(onClick = alVer) {
                        IconoPc(Res.drawable.ic_ojo, "")
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(Res.string.miperfil_ver_foto))
                    }
                }
                TextButton(onClick = alGaleria) {
                    IconoPc(Res.drawable.ic_galeria, "")
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(Res.string.attach_gallery))
                }
                TextButton(onClick = alCamara) {
                    IconoPc(Res.drawable.ic_camara, "")
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(Res.string.attach_camera))
                }
                if (tieneFoto) {
                    TextButton(onClick = alQuitar) {
                        IconoPc(Res.drawable.ic_borrar, "", color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(Res.string.perfil_foto_quitar), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** El «✎ Portada» de la esquina de la portada (maqueta, sección 1). */
@Composable
internal fun BoxScope.BotonPortada(alPulsar: () -> Unit) {
    Row(
        Modifier.align(Alignment.TopEnd).padding(10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = alPulsar)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconoPc(Res.drawable.ic_renombrar, "", tamano = 14.dp, color = Color.White)
        Spacer(Modifier.width(5.dp))
        Text(stringResource(Res.string.miperfil_portada), style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

/** Un texto con el lápiz al lado, que entero se toca para editar (nombre y frase). */
@Composable
internal fun TextoEditable(
    texto: String,
    vacio: Boolean,
    estilo: androidx.compose.ui.text.TextStyle,
    descripcion: String,
    alPulsar: () -> Unit,
) {
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = descripcion, onClick = alPulsar)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            texto,
            style = estilo,
            color = if (vacio) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(6.dp))
        IconoPc(Res.drawable.ic_renombrar, descripcion, tamano = 16.dp)
    }
}

/** Los tres botones de Mi perfil en fila, con el mismo ancho. */
@Composable
internal fun FilaBotonesPerfil(contenido: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    // Todos del mismo alto, aunque uno lleve «No disponible» debajo.
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = contenido,
    )
}
