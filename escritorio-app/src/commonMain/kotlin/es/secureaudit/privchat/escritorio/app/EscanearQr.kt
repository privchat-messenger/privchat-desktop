@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import org.jetbrains.compose.resources.stringResource

/**
 * Escanear un QR como `ScanQrScreen.kt` (revisión 13-11, O44): una pantalla
 * propia con «Cancelar» en la barra, el visor y la pista **debajo**. Antes el
 * visor iba metido en el diálogo de añadir o de suscribirse. En el iPhone
 * ocupa la pantalla; en el PC, el marco de 640 de los demás.
 */
@Composable
internal fun PantallaEscanearQr(titulo: String, pista: String, alCancelar: () -> Unit, alLeer: (String) -> Unit) {
    val cuerpo: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            VisorQr(alLeer = alLeer)
            Spacer(Modifier.height(16.dp))
            Text(
                pista,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
    if (enTelefono) {
        Dialog(onDismissRequest = alCancelar, properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = { Text(titulo, maxLines = 1) },
                        navigationIcon = { TextButton(onClick = alCancelar) { Text(stringResource(Res.string.cancel)) } },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    )
                },
            ) { relleno ->
                Column(Modifier.padding(relleno).fillMaxSize().padding(16.dp)) { cuerpo() }
            }
        }
    } else {
        MarcoOpcionesPc(titulo, alVolver = alCancelar, alCerrar = alCancelar) { cuerpo() }
    }
}
