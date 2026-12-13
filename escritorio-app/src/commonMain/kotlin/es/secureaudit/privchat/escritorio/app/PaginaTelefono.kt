@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight

/**
 * Una pantalla entera en el telefono, como las de la app de Android: barra
 * superior con «Volver» y el titulo, y el contenido debajo. Lo que en el PC
 * es un dialogo (identidad, ajustes) aqui ocupa la pantalla.
 */
@Composable
fun PaginaTelefono(titulo: String, alVolver: () -> Unit, contenido: @Composable () -> Unit) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(titulo, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                // `BotonAtras` de Android, la misma pieza que la barra del PC (PiezasAjustes.kt).
                navigationIcon = { BotonAtras(alVolver) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            )
        },
    ) { relleno ->
        Box(modifier = Modifier.padding(relleno).fillMaxSize()) { contenido() }
    }
}
