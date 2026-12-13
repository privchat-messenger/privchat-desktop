package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.chat_save
import es.secureaudit.privchat.escritorio.app.recursos.nota_menu
import es.secureaudit.privchat.escritorio.app.recursos.nota_placeholder
import org.jetbrains.compose.resources.stringResource

/**
 * La nota privada de una conversacion (lote A, 1.14.0): tuya, local, nunca
 * viaja. Vive en el `EstadoChat` del almacen, como en Android.
 */
@Composable
fun DialogoNota(actual: String, alGuardar: (String) -> Unit, alCerrar: () -> Unit) {
    var texto by remember(actual) { mutableStateOf(actual) }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.nota_menu)) },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { if (it.length <= 2000) texto = it },
                placeholder = { Text(stringResource(Res.string.nota_placeholder)) },
                minLines = 3,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { alCerrar(); alGuardar(texto) }) { Text(stringResource(Res.string.chat_save)) } },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** La nota, bajo la cabecera del chat, como en Android: dos lineas y a tocar para editar. */
@Composable
fun BarraNota(nota: String, alPulsar: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Text(
            nota,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().clickable(onClick = alPulsar),
        )
    }
}
