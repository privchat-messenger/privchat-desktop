package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.app.recursos.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Antes de enviar varias fotos (§18.3 de docs/diseno-apariencia.md, O103,
 * 15-11): la tira de miniaturas con una × para quitar cualquiera, un pie que
 * va con la primera y «Una sola visualización» para todas (en un 1:1 y solo
 * si el otro sabe abrirlas; si no, se dice por qué, como en la cámara).
 * Hasta hoy el PC y el iPhone enviaban la foto elegida sin preguntar nada.
 */
@Composable
internal fun DialogoVariasFotos(
    fotos: List<ByteArray>,
    /** Se eligieron más de [TOPE_FOTOS]: se dice que solo van las primeras. */
    recortadas: Boolean,
    esGrupo: Boolean,
    soportaUnaVez: Boolean,
    nombreDelOtro: String,
    alCerrar: () -> Unit,
    alEnviar: (fotos: List<ByteArray>, pie: String, unaVez: Boolean) -> Unit,
) {
    var quedan by remember(fotos) { mutableStateOf(fotos) }
    var pie by remember { mutableStateOf("") }
    var unaVez by remember { mutableStateOf(false) }
    if (quedan.isEmpty()) {
        // Se quitaron todas: como cancelar.
        androidx.compose.runtime.LaunchedEffect(Unit) { alCerrar() }
        return
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(pluralStringResource(Res.plurals.fotos_enviar, quedan.size, quedan.size)) },
        text = {
            Column {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quedan.forEachIndexed { i, bytes ->
                        MiniaturaElegida(bytes, quitar = stringResource(Res.string.quitar)) {
                            quedan = quedan.filterIndexed { j, _ -> j != i }
                        }
                    }
                }
                if (recortadas) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(Res.string.fotos_tope, TOPE_FOTOS),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = pie,
                    onValueChange = { pie = it },
                    label = { Text(stringResource(if (quedan.size > 1) Res.string.fotos_pie_primera else Res.string.pie_de_foto)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                // Un solo uso: no existe en grupos; en 1:1 solo si el otro sabe abrirlo.
                if (!esGrupo) {
                    Spacer(Modifier.height(6.dp))
                    if (soportaUnaVez) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { unaVez = !unaVez }) {
                            Checkbox(checked = unaVez, onCheckedChange = { unaVez = it })
                            Column {
                                Text(stringResource(Res.string.una_vez_interruptor), style = MaterialTheme.typography.bodySmall)
                                Text(
                                    stringResource(Res.string.una_vez_explicacion),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        Text(
                            stringResource(Res.string.una_vez_no_soportado, nombreDelOtro),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { alEnviar(quedan, pie.trim(), unaVez && soportaUnaVez && !esGrupo) }) {
                Text(stringResource(Res.string.enviar))
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** Una foto elegida, cuadrada y recortada, con su × para quitarla. Se descodifica fuera del hilo que pinta. */
@Composable
private fun MiniaturaElegida(bytes: ByteArray, quitar: String, alQuitar: () -> Unit) {
    val imagen by produceState<ImageBitmap?>(null, bytes) {
        value = withContext(Dispatchers.Default) { runCatching { decodificarImagenAcotada(bytes, 256) }.getOrNull() }
    }
    Box(Modifier.size(76.dp)) {
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val i = imagen
            if (i != null) {
                Image(bitmap = i, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            }
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.6f)).clickable(onClickLabel = quitar, onClick = alQuitar),
            contentAlignment = Alignment.Center,
        ) {
            IconoPc(Res.drawable.ic_cerrar, quitar, tamano = 14.dp, color = Color.White)
        }
    }
}
